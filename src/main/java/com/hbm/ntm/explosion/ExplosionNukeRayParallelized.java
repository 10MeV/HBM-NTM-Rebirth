package com.hbm.ntm.explosion;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.config.BombConfig;
import com.hbm.ntm.util.HbmBlockStateUtil;
import com.hbm.ntm.util.HbmConcurrentBitSet;
import com.hbm.ntm.world.SubChunkKey;
import com.hbm.ntm.world.SubChunkSnapshot;
import com.hbm.ntm.world.WorldUtil;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.concurrent.atomic.DoubleAdder;
import java.util.function.BiConsumer;

/**
 * Threaded DDA ray tracer used by MK5 explosion algorithms 1 and 2.
 *
 * <p>World and chunk access stays on the server thread. The server thread
 * creates immutable section snapshots and caches block resistance values;
 * workers only read those snapshots and build a destruction bit map. Actual
 * block mutation is performed later on the server thread under the MK5 time
 * budget.</p>
 */
public class ExplosionNukeRayParallelized extends ExplosionNukeRayBatched {
    private static final int PARALLEL_NBT_VERSION = 1;
    private static final int PHASE_RESTART_TRACE = 0;
    private static final int PHASE_DESTROY = 1;
    private static final int PHASE_COMPLETE = 2;
    private static final int RAY_CLAIM_SIZE = 64;
    private static final float NUKE_RESISTANCE_CUTOFF = 2_000_000.0F;
    private static final float INITIAL_ENERGY_FACTOR = 0.3F;
    private static final double RESOLUTION_FACTOR = 1.0D;
    private static final double RAY_DIRECTION_EPSILON = 1.0E-6D;
    private static final double PROCESSING_EPSILON = 1.0E-9D;
    private static final float MIN_EFFECTIVE_DISTANCE = 0.01F;
    private static final AtomicInteger POOL_SEQUENCE = new AtomicInteger();

    private final Level ddaLevel;
    private final double explosionX;
    private final double explosionY;
    private final double explosionZ;
    private final int originX;
    private final int originY;
    private final int originZ;
    private final int strength;
    private final int radius;
    private final int algorithm;
    private final int minBuildHeight;
    private final int maxBuildHeight;
    private final int bitSetSize;
    private final int rayCount;
    private final BiConsumer<Integer, Integer> chunkLoader;
    private final List<SubChunkKey> cacheKeys;
    // Populated on the server thread, published by executor submission, then
    // read-only until the last worker releases it. No boxed keys in the DDA loop.
    private final Long2ObjectOpenHashMap<ResistanceSnapshot> snapshots;
    private final Map<BlockState, Float> resistanceCache = new HashMap<>();
    private final ConcurrentMap<ChunkPos, HbmConcurrentBitSet> destructionMap;
    private final ConcurrentMap<ChunkPos, ChunkDamage> damageMap;
    private final ArrayDeque<ChunkPos> orderedChunks = new ArrayDeque<>();
    private final AtomicInteger nextRay = new AtomicInteger();
    private final AtomicInteger activeWorkers = new AtomicInteger();
    private final AtomicReference<Throwable> workerFailure = new AtomicReference<>();

    private int cacheCursor;
    private int nextDestructionBit;
    private volatile boolean cacheComplete;
    private volatile boolean workersStarted;
    private volatile boolean traceComplete;
    private volatile boolean consolidationComplete;
    private volatile boolean destructionOrderBuilt;
    private volatile boolean destroyComplete;
    private volatile boolean cancelled;
    private boolean failureReported;
    private boolean batchedSaveFallback;
    private ExecutorService executor;
    private int workerCount;
    private int workerThreadLimit;

    public ExplosionNukeRayParallelized(Level level, double x, double y, double z, int strength, int speed, int radius) {
        this(level, x, y, z, strength, speed, radius, (chunkX, chunkZ) -> {
        });
    }

    public ExplosionNukeRayParallelized(Level level, double x, double y, double z, int strength, int speed, int radius,
            BiConsumer<Integer, Integer> chunkLoader) {
        super(level, (int) x, (int) y, (int) z, strength, speed, radius, chunkLoader);
        this.ddaLevel = level;
        this.explosionX = x;
        this.explosionY = y;
        this.explosionZ = z;
        this.originX = (int) Math.floor(x);
        this.originY = (int) Math.floor(y);
        this.originZ = (int) Math.floor(z);
        this.strength = strength;
        this.radius = Math.max(0, radius);
        this.algorithm = BombConfig.explosionAlgorithm() == 1 ? 1 : 2;
        this.minBuildHeight = level.getMinBuildHeight();
        this.maxBuildHeight = level.getMaxBuildHeight();
        this.bitSetSize = Math.max(0, maxBuildHeight - minBuildHeight) * 16 * 16;
        this.rayCount = Math.max(0, (int) (2.5D * Math.PI * (double) strength * (double) strength
                * RESOLUTION_FACTOR));
        this.chunkLoader = chunkLoader;
        this.cacheKeys = SubChunkKey.aroundSphere(level, new BlockPos(originX, originY, originZ), this.radius, 14);
        this.snapshots = new Long2ObjectOpenHashMap<>(Math.max(16, cacheKeys.size()));
        int chunkCapacity = Math.max(16, (int) cacheKeys.stream().map(SubChunkKey::chunkLong).distinct().count());
        this.destructionMap = new ConcurrentHashMap<>(chunkCapacity);
        this.damageMap = new ConcurrentHashMap<>(chunkCapacity);
    }

    /** Restricts concurrency for an explicitly small payload without changing its rays or world work. */
    public ExplosionNukeRayParallelized withWorkerThreadLimit(int limit) {
        if (workersStarted) {
            throw new IllegalStateException("MK5 worker limit must be set before tracing starts");
        }
        workerThreadLimit = Math.max(0, limit);
        return this;
    }

    @Override
    public void cacheChunksTick(int processTimeMs) {
        if (batchedSaveFallback) {
            super.cacheChunksTick(processTimeMs);
            return;
        }
        if (cancelled || destroyComplete || workersStarted || ddaLevel.isClientSide()) {
            return;
        }

        long deadline = deadline(processTimeMs);
        while (cacheCursor < cacheKeys.size() && System.nanoTime() < deadline) {
            if (!cacheSection(cacheKeys.get(cacheCursor))) {
                break;
            }
            cacheCursor++;
        }
        if (cacheCursor >= cacheKeys.size()) {
            cacheComplete = true;
            startWorkers();
        }
    }

    private boolean cacheSection(SubChunkKey key) {
        if (BombConfig.chunkLoadingEnabled() && ddaLevel instanceof ServerLevel serverLevel
                && !WorldUtil.prepareWorkArea(serverLevel, key.getChunkXPos(), key.getChunkZPos(), 0)) {
            return false;
        }
        chunkLoader.accept(key.getChunkXPos(), key.getChunkZPos());
        SubChunkSnapshot snapshot = SubChunkSnapshot.getSnapshot(ddaLevel, key, BombConfig.chunkLoadingEnabled());
        if (!snapshot.isEmpty()) {
            List<BlockState> palette = snapshot.paletteSnapshot();
            float[] resistances = new float[palette.size()];
            boolean hasSharedDummy = false;
            for (int i = 1; i < palette.size(); i++) {
                BlockState state = palette.get(i);
                hasSharedDummy |= isSharedDummy(state);
                if (!state.isAir()) {
                    resistances[i] = resistanceCache.computeIfAbsent(state,
                            ExplosionNukeRayParallelized::readNukeResistance);
                }
            }
            short[] data = snapshot.dataCopy();
            if (hasSharedDummy) {
                // Resolve position-dependent ownership on the server before publishing immutable arrays.
                // The same shared dummy state can represent several differently resistant machines.
                List<Float> values = new ArrayList<>();
                for (float resistance : resistances) values.add(resistance);
                Map<Float, Short> sourceIndexes = new HashMap<>();
                BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
                for (int cell = 0; cell < data.length; cell++) {
                    BlockState state = palette.get(data[cell] & 0xFFFF);
                    if (!isSharedDummy(state)) continue;
                    cursor.set((key.getChunkXPos() << 4) + (cell & 15),
                            (key.getSectionY() << 4) + (cell >>> 8),
                            (key.getChunkZPos() << 4) + ((cell >>> 4) & 15));
                    float resistance = HbmBlockStateUtil.rawExplosionResistance(state, ddaLevel, cursor);
                    Short index = sourceIndexes.get(resistance);
                    if (index == null) {
                        index = (short) values.size();
                        sourceIndexes.put(resistance, index);
                        values.add(resistance);
                    }
                    data[cell] = index;
                }
                resistances = new float[values.size()];
                for (int i = 0; i < values.size(); i++) resistances[i] = values.get(i);
            }
            snapshots.put(key.sectionLong(), new ResistanceSnapshot(data, resistances));
        }
        return true;
    }

    private static boolean isSharedDummy(BlockState state) {
        return state.getBlock() instanceof com.hbm.ntm.multiblock.DummyBlock
                && !(state.getBlock() instanceof com.hbm.ntm.multiblock.LegacyIndependentDummyBlock);
    }

    private synchronized void startWorkers() {
        if (workersStarted || cancelled || !cacheComplete) {
            return;
        }
        workersStarted = true;
        if (rayCount == 0 || radius == 0 || bitSetSize == 0) {
            traceComplete = true;
            consolidationComplete = true;
            snapshots.clear();
            resistanceCache.clear();
            return;
        }

        resistanceCache.clear();
        int configuredThreads = BombConfig.mk5WorkerThreads();
        int threadLimit = configuredThreads > 0 ? configuredThreads
                : Math.max(1, Runtime.getRuntime().availableProcessors() - 1);
        if (workerThreadLimit > 0) {
            threadLimit = Math.min(threadLimit, workerThreadLimit);
        }
        workerCount = Math.min((rayCount - 1) / RAY_CLAIM_SIZE + 1, threadLimit);
        int poolId = POOL_SEQUENCE.incrementAndGet();
        AtomicInteger threadSequence = new AtomicInteger();
        ThreadFactory threadFactory = runnable -> {
            Thread thread = new Thread(runnable,
                    "HBM-MK5-DDA-" + poolId + "-" + threadSequence.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        };
        executor = Executors.newFixedThreadPool(workerCount, threadFactory);
        submitWorkers(workerCount, this::traceWorker, this::finishTracing);
    }

    private void submitWorkers(int count, Runnable worker, Runnable phaseFinished) {
        activeWorkers.set(count);
        for (int i = 0; i < count; i++) {
            try {
                executor.execute(worker);
            } catch (Throwable throwable) {
                workerFailure.compareAndSet(null, throwable);
                cancelled = true;
                // Rejected/unsubmitted tasks have no finally block to count
                // them down. Already accepted tasks still own their cleanup.
                if (activeWorkers.addAndGet(-(count - i)) == 0) {
                    phaseFinished.run();
                }
                return;
            }
        }
    }

    private void traceWorker() {
        try {
            while (!cancelled && !Thread.currentThread().isInterrupted()) {
                int firstRay = nextRay.getAndAdd(RAY_CLAIM_SIZE);
                if (firstRay >= rayCount) {
                    break;
                }
                int endRay = firstRay + Math.min(RAY_CLAIM_SIZE, rayCount - firstRay);
                for (int ray = firstRay; ray < endRay && !cancelled; ray++) {
                    traceRay(ray);
                }
            }
        } catch (Throwable throwable) {
            workerFailure.compareAndSet(null, throwable);
            cancelled = true;
        } finally {
            if (activeWorkers.decrementAndGet() == 0) {
                finishTracing();
            }
        }
    }

    private synchronized void finishTracing() {
        traceComplete = true;
        if (!cancelled && workerFailure.get() == null && algorithm == 2) {
            // All adders are quiescent now. Disjoint page ranges give a voxel
            // exactly one reader without changing sums or per-block tests.
            List<Map.Entry<ChunkPos, ChunkDamage>> chunks =
                    new ArrayList<>(damageMap.entrySet());
            if (!chunks.isEmpty()) {
                if (chunks.size() >= workerCount) {
                    AtomicInteger nextChunk = new AtomicInteger();
                    submitWorkers(workerCount, () -> consolidateWorker(chunks, nextChunk), this::finishConsolidation);
                    return;
                }
                ConsolidationPlan plan = new ConsolidationPlan(chunks, bitSetSize >>> ChunkDamage.PAGE_SHIFT,
                        workerCount);
                AtomicInteger nextTask = new AtomicInteger();
                submitWorkers(Math.min(workerCount, plan.taskCount()),
                        () -> consolidateWorker(plan, nextTask), this::finishConsolidation);
                return;
            }
        }
        finishConsolidation();
    }

    private void consolidateWorker(List<Map.Entry<ChunkPos, ChunkDamage>> chunks, AtomicInteger nextChunk) {
        try {
            int index;
            while (!cancelled && !Thread.currentThread().isInterrupted()
                    && (index = nextChunk.getAndIncrement()) < chunks.size()) {
                consolidateChunk(chunks.get(index));
            }
        } catch (Throwable throwable) {
            workerFailure.compareAndSet(null, throwable);
            cancelled = true;
        } finally {
            if (activeWorkers.decrementAndGet() == 0) {
                finishConsolidation();
            }
        }
    }

    private void consolidateWorker(ConsolidationPlan plan, AtomicInteger nextTask) {
        try {
            int index;
            while (!cancelled && !Thread.currentThread().isInterrupted()
                    && (index = nextTask.getAndIncrement()) < plan.taskCount()) {
                int slice = index % plan.slicesPerChunk;
                int firstPage = slice * plan.pagesPerTask;
                consolidatePages(plan.chunks.get(index / plan.slicesPerChunk), firstPage,
                        Math.min(firstPage + plan.pagesPerTask, plan.pageCount));
            }
        } catch (Throwable throwable) {
            workerFailure.compareAndSet(null, throwable);
            cancelled = true;
        } finally {
            if (activeWorkers.decrementAndGet() == 0) {
                finishConsolidation();
            }
        }
    }

    private synchronized void finishConsolidation() {
        damageMap.clear();
        snapshots.clear();
        if (cancelled) {
            destructionMap.clear();
        }
        ExecutorService currentExecutor = executor;
        if (currentExecutor != null) {
            currentExecutor.shutdown();
        }
        // Publish only after every worker has stopped accessing the snapshots.
        consolidationComplete = true;
    }

    private void traceRay(int rayIndex) {
        Direction direction = directionFor(rayIndex, rayCount);
        double directionX = direction.x;
        double directionY = direction.y;
        double directionZ = direction.z;
        int x = originX;
        int y = originY;
        int z = originZ;
        int stepX = step(directionX);
        int stepY = step(directionY);
        int stepZ = step(directionZ);
        double tDeltaX = delta(directionX, stepX);
        double tDeltaY = delta(directionY, stepY);
        double tDeltaZ = delta(directionZ, stepZ);
        double tMaxX = firstBoundary(explosionX, x, stepX, tDeltaX);
        double tMaxY = firstBoundary(explosionY, y, stepY, tDeltaY);
        double tMaxZ = firstBoundary(explosionZ, z, stepZ, tDeltaZ);
        double currentRayPosition = 0.0D;
        float energy = strength * INITIAL_ENERGY_FACTOR;
        long previousSection = SectionPos.asLong(originX >> 4, originY >> 4, originZ >> 4);
        ResistanceSnapshot snapshot = snapshots.get(previousSection);
        int previousChunkX = Integer.MIN_VALUE;
        int previousChunkZ = Integer.MIN_VALUE;
        ChunkDamage chunkDamage = null;
        HbmConcurrentBitSet chunkDestruction = null;

        while (energy > 0.0F && !cancelled && !Thread.currentThread().isInterrupted()) {
            if (y < minBuildHeight || y >= maxBuildHeight || currentRayPosition >= radius - PROCESSING_EPSILON) {
                break;
            }

            double voxelExit = Math.min(tMaxX, Math.min(tMaxY, tMaxZ));
            double segmentLength = voxelExit - currentRayPosition;
            boolean stopAfterSegment = false;
            if (currentRayPosition + segmentLength > radius - PROCESSING_EPSILON) {
                segmentLength = Math.max(0.0D, radius - currentRayPosition);
                stopAfterSegment = true;
            }

            if (segmentLength > PROCESSING_EPSILON) {
                long section = SectionPos.asLong(x >> 4, y >> 4, z >> 4);
                if (section != previousSection) {
                    previousSection = section;
                    snapshot = snapshots.get(section);
                }
                if (snapshot != null) {
                    int paletteIndex = snapshot.paletteIndex(x, y, z);
                    if (paletteIndex != 0) {
                        float resistance = snapshot.resistances[paletteIndex];
                        if (resistance >= NUKE_RESISTANCE_CUTOFF) {
                            energy = 0.0F;
                        } else {
                            float damage = (float) (energyLoss(resistance, currentRayPosition) * segmentLength);
                            energy -= damage;
                            if (damage > 0.0F) {
                                int bitIndex = bitIndex(x, y, z);
                                int chunkX = x >> 4;
                                int chunkZ = z >> 4;
                                if (chunkX != previousChunkX || chunkZ != previousChunkZ) {
                                    previousChunkX = chunkX;
                                    previousChunkZ = chunkZ;
                                    chunkDamage = null;
                                    chunkDestruction = null;
                                }
                                if (algorithm == 2) {
                                    if (chunkDamage == null) {
                                        chunkDamage = damageMap.computeIfAbsent(new ChunkPos(chunkX, chunkZ),
                                                ignored -> new ChunkDamage(bitSetSize));
                                    }
                                    chunkDamage.getOrCreate(bitIndex).add(damage);
                                } else if (energy > 0.0F) {
                                    if (chunkDestruction == null) {
                                        chunkDestruction = destructionMap.computeIfAbsent(new ChunkPos(chunkX, chunkZ),
                                                ignored -> new HbmConcurrentBitSet(bitSetSize));
                                    }
                                    chunkDestruction.set(bitIndex);
                                }
                            }
                        }
                    }
                }
            }

            currentRayPosition = voxelExit;
            if (energy <= 0.0F || stopAfterSegment) {
                break;
            }
            if (tMaxX < tMaxY) {
                if (tMaxX < tMaxZ) {
                    x += stepX;
                    tMaxX += tDeltaX;
                } else {
                    z += stepZ;
                    tMaxZ += tDeltaZ;
                }
            } else if (tMaxY < tMaxZ) {
                y += stepY;
                tMaxY += tDeltaY;
            } else {
                z += stepZ;
                tMaxZ += tDeltaZ;
            }
        }
    }

    private void consolidateChunk(Map.Entry<ChunkPos, ChunkDamage> chunkEntry) {
        consolidatePages(chunkEntry, 0, chunkEntry.getValue().pages.length());
    }

    private void consolidatePages(Map.Entry<ChunkPos, ChunkDamage> chunkEntry, int firstPage, int endPage) {
        ChunkPos chunkPos = chunkEntry.getKey();
        ChunkDamage chunkDamage = chunkEntry.getValue();
        HbmConcurrentBitSet destructionBits = null;
        for (int pageIndex = firstPage; pageIndex < endPage; pageIndex++) {
            if (cancelled || Thread.currentThread().isInterrupted()) {
                return;
            }
            AtomicReferenceArray<DoubleAdder> page = chunkDamage.pages.get(pageIndex);
            if (page == null) {
                continue;
            }
            int y = minBuildHeight + pageIndex;
            ResistanceSnapshot snapshot = snapshots.get(SectionPos.asLong(chunkPos.x, y >> 4, chunkPos.z));
            if (snapshot == null) {
                continue;
            }
            for (int offset = 0; offset < ChunkDamage.PAGE_SIZE; offset++) {
                DoubleAdder adder = page.get(offset);
                if (adder == null) {
                    continue;
                }
                float accumulatedDamage = (float) adder.sum();
                if (accumulatedDamage <= 0.0F) {
                    continue;
                }
                int paletteIndex = snapshot.paletteIndex(offset >>> 4, y, offset & 15);
                if (paletteIndex == 0
                        || accumulatedDamage < snapshot.resistances[paletteIndex] * RESOLUTION_FACTOR) {
                    continue;
                }
                if (destructionBits == null) {
                    destructionBits = destructionMap.computeIfAbsent(chunkPos,
                            ignored -> new HbmConcurrentBitSet(bitSetSize));
                }
                destructionBits.set((pageIndex << ChunkDamage.PAGE_SHIFT) | offset);
            }
        }
    }

    @Override
    public void destructionTick(int processTimeMs) {
        if (batchedSaveFallback) {
            super.destructionTick(processTimeMs);
            return;
        }
        if (destroyComplete || !traceComplete || !consolidationComplete) {
            return;
        }
        Throwable failure = workerFailure.get();
        if (failure != null) {
            if (!failureReported) {
                failureReported = true;
                HbmNtm.LOGGER.error("MK5 parallel DDA worker failed; falling back to the batched worker", failure);
            }
            cancelDda(false);
            batchedSaveFallback = true;
            super.cacheChunksTick(processTimeMs);
            super.destructionTick(processTimeMs);
            return;
        }
        if (!destructionOrderBuilt) {
            List<ChunkPos> chunks = new ArrayList<>(destructionMap.keySet());
            chunks.sort(Comparator.comparingInt(this::chunkDistance));
            orderedChunks.addAll(chunks);
            destructionOrderBuilt = true;
        }

        long deadline = deadline(processTimeMs);
        while (!orderedChunks.isEmpty() && System.nanoTime() < deadline) {
            ChunkPos chunkPos = orderedChunks.peekFirst();
            HbmConcurrentBitSet bits = destructionMap.get(chunkPos);
            if (bits == null || bits.isEmpty()) {
                destructionMap.remove(chunkPos);
                orderedChunks.removeFirst();
                nextDestructionBit = 0;
                continue;
            }
            // Keep the head and its remaining bits intact until direct neighbor
            // updates and liquid cleanup can read across every chunk edge.
            if (BombConfig.chunkLoadingEnabled() && ddaLevel instanceof ServerLevel serverLevel
                    && !WorldUtil.prepareWorkArea(serverLevel, chunkPos.x, chunkPos.z, 1)) {
                return;
            }
            chunkLoader.accept(chunkPos.x, chunkPos.z);
            ddaLevel.getChunk(chunkPos.x, chunkPos.z);
            int bit = bits.nextSetBit(nextDestructionBit);
            while (bit >= 0 && System.nanoTime() < deadline) {
                clearBit(chunkPos, bit);
                bits.clear(bit);
                nextDestructionBit = bit + 1;
                bit = bits.nextSetBit(nextDestructionBit);
            }
            if (bits.isEmpty()) {
                destructionMap.remove(chunkPos);
                orderedChunks.removeFirst();
                nextDestructionBit = 0;
            }
        }
        if (orderedChunks.isEmpty() && destructionMap.isEmpty()) {
            destroyComplete = true;
        }
    }

    private void clearBit(ChunkPos chunkPos, int bitIndex) {
        int y = minBuildHeight + (bitIndex >>> 8);
        if (y < minBuildHeight || y >= maxBuildHeight) {
            return;
        }
        int x = (chunkPos.x << 4) | ((bitIndex >>> 4) & 15);
        int z = (chunkPos.z << 4) | (bitIndex & 15);
        BlockPos pos = new BlockPos(x, y, z);
        // The bit records the original ray hit, not the current state after nearby clears.
        LegacyExplosionFluidCleanup.clearRayHitAndLiquidNeighborhood(ddaLevel, pos, Block.UPDATE_ALL);
    }

    @Override
    public boolean isComplete() {
        return batchedSaveFallback ? super.isComplete() : destroyComplete;
    }

    @Override
    public void cancel() {
        if (batchedSaveFallback) {
            super.cancel();
            return;
        }
        cancelDda(true);
    }

    private synchronized void cancelDda(boolean complete) {
        cancelled = true;
        ExecutorService currentExecutor = executor;
        if (currentExecutor != null) {
            // Let already queued tasks enter their finally blocks and decrement
            // activeWorkers. shutdownNow would discard queued tasks outright.
            currentExecutor.shutdown();
        }
        // Never join workers on the server thread. The last worker owns cleanup
        // while any task is still using the immutable snapshots.
        if (activeWorkers.get() == 0) {
            snapshots.clear();
            resistanceCache.clear();
        }
        damageMap.clear();
        destructionMap.clear();
        orderedChunks.clear();
        nextDestructionBit = 0;
        if (complete) {
            destroyComplete = true;
        }
    }

    @Override
    public void saveToNbt(CompoundTag tag, String name) {
        if (batchedSaveFallback) {
            super.saveToNbt(tag, name);
            return;
        }
        tag.putInt(name + "parallelVersion", PARALLEL_NBT_VERSION);
        if (destroyComplete) {
            tag.putInt(name + "parallelPhase", PHASE_COMPLETE);
            return;
        }
        if (!consolidationComplete) {
            // No world mutation happens before consolidation, so restarting the
            // trace after a load is lossless and avoids serializing live workers.
            tag.putInt(name + "parallelPhase", PHASE_RESTART_TRACE);
            return;
        }

        tag.putInt(name + "parallelPhase", PHASE_DESTROY);
        ListTag chunks = new ListTag();
        for (Map.Entry<ChunkPos, HbmConcurrentBitSet> entry : destructionMap.entrySet()) {
            HbmConcurrentBitSet bits = entry.getValue();
            int[] packedBits = new int[(int) Math.min(Integer.MAX_VALUE, bits.cardinality())];
            int index = 0;
            for (int bit = bits.nextSetBit(0); bit >= 0 && index < packedBits.length;
                    bit = bits.nextSetBit(bit + 1)) {
                packedBits[index++] = bit;
            }
            if (index != packedBits.length) {
                packedBits = java.util.Arrays.copyOf(packedBits, index);
            }
            CompoundTag chunkTag = new CompoundTag();
            chunkTag.putInt("x", entry.getKey().x);
            chunkTag.putInt("z", entry.getKey().z);
            chunkTag.putIntArray("bits", packedBits);
            chunks.add(chunkTag);
        }
        tag.put(name + "parallelChunks", chunks);
    }

    @Override
    public void readFromNbt(CompoundTag tag, String name) {
        if (!tag.contains(name + "parallelVersion")) {
            batchedSaveFallback = true;
            cancelDda(false);
            super.readFromNbt(tag, name);
            return;
        }

        int phase = tag.getInt(name + "parallelPhase");
        if (phase == PHASE_COMPLETE) {
            cacheComplete = true;
            workersStarted = true;
            traceComplete = true;
            consolidationComplete = true;
            destructionOrderBuilt = true;
            destroyComplete = true;
            return;
        }
        if (phase != PHASE_DESTROY) {
            return;
        }

        ListTag chunks = tag.getList(name + "parallelChunks", 10);
        for (int i = 0; i < chunks.size(); i++) {
            CompoundTag chunkTag = chunks.getCompound(i);
            ChunkPos chunkPos = new ChunkPos(chunkTag.getInt("x"), chunkTag.getInt("z"));
            HbmConcurrentBitSet bits = new HbmConcurrentBitSet(bitSetSize);
            for (int bit : chunkTag.getIntArray("bits")) {
                bits.set(bit);
            }
            if (!bits.isEmpty()) {
                destructionMap.put(chunkPos, bits);
            }
        }
        cacheCursor = cacheKeys.size();
        cacheComplete = true;
        workersStarted = true;
        traceComplete = true;
        consolidationComplete = true;
    }

    private int bitIndex(int x, int y, int z) {
        return ((y - minBuildHeight) << 8) | ((x & 15) << 4) | (z & 15);
    }

    private int chunkDistance(ChunkPos chunkPos) {
        return Math.abs((originX >> 4) - chunkPos.x) + Math.abs((originZ >> 4) - chunkPos.z);
    }

    private static float readNukeResistance(BlockState state) {
        if (LegacyExplosionFluidCleanup.isLegacyLiquidBlock(state)) {
            return 0.1F;
        }
        return masqueradeResistance(state);
    }

    private double energyLoss(float resistance, double currentRayPosition) {
        double effectiveDistance = Math.max(currentRayPosition, MIN_EFFECTIVE_DISTANCE);
        return Math.pow(resistance + 1.0D, 3.0D * (effectiveDistance / radius)) - 1.0D;
    }

    private static int step(double direction) {
        if (Math.abs(direction) < RAY_DIRECTION_EPSILON) {
            return 0;
        }
        return direction > 0.0D ? 1 : -1;
    }

    private static double delta(double direction, int step) {
        return step == 0 ? Double.POSITIVE_INFINITY : 1.0D / Math.abs(direction);
    }

    private static double firstBoundary(double position, int block, int step, double delta) {
        if (step == 0) {
            return Double.POSITIVE_INFINITY;
        }
        return (step > 0 ? block + 1.0D - position : position - block) * delta;
    }

    private static Direction directionFor(int index, int count) {
        if (count <= 1) {
            return new Direction(1.0D, 0.0D, 0.0D);
        }
        double phi = Math.PI * (3.0D - Math.sqrt(5.0D));
        double y = 1.0D - (index / (double) (count - 1)) * 2.0D;
        double horizontal = Math.sqrt(Math.max(0.0D, 1.0D - y * y));
        double angle = phi * index;
        return new Direction(Math.cos(angle) * horizontal, y, Math.sin(angle) * horizontal);
    }

    private static long deadline(int processTimeMs) {
        return System.nanoTime() + Math.max(1L, processTimeMs) * 1_000_000L;
    }

    private record Direction(double x, double y, double z) {
    }

    /** Split only when whole chunks cannot keep the available workers busy. */
    private static final class ConsolidationPlan {
        private final List<Map.Entry<ChunkPos, ChunkDamage>> chunks;
        private final int pageCount;
        private final int pagesPerTask;
        private final int slicesPerChunk;

        private ConsolidationPlan(List<Map.Entry<ChunkPos, ChunkDamage>> chunks, int pageCount, int workers) {
            this.chunks = chunks;
            this.pageCount = pageCount;
            int targetTasks = workers * 4;
            int desiredSlices = chunks.size() >= workers ? 1
                    : Math.min(pageCount, Math.max(1, (targetTasks - 1) / chunks.size() + 1));
            pagesPerTask = (pageCount - 1) / desiredSlices + 1;
            slicesPerChunk = (pageCount - 1) / pagesPerTask + 1;
        }

        private int taskCount() {
            return chunks.size() * slicesPerChunk;
        }
    }

    /** Sparse Y planes; only publication needs CAS, accumulation stays DoubleAdder. */
    private static final class ChunkDamage {
        private static final int PAGE_SHIFT = 8;
        private static final int PAGE_SIZE = 1 << PAGE_SHIFT;
        private final AtomicReferenceArray<AtomicReferenceArray<DoubleAdder>> pages;

        private ChunkDamage(int bitCount) {
            pages = new AtomicReferenceArray<>(bitCount >>> PAGE_SHIFT);
        }

        private DoubleAdder getOrCreate(int bitIndex) {
            int pageIndex = bitIndex >>> PAGE_SHIFT;
            AtomicReferenceArray<DoubleAdder> page = pages.get(pageIndex);
            if (page == null) {
                AtomicReferenceArray<DoubleAdder> candidate = new AtomicReferenceArray<>(PAGE_SIZE);
                AtomicReferenceArray<DoubleAdder> existing = pages.compareAndExchange(pageIndex, null, candidate);
                page = existing == null ? candidate : existing;
            }
            int offset = bitIndex & (PAGE_SIZE - 1);
            DoubleAdder adder = page.get(offset);
            if (adder == null) {
                DoubleAdder candidate = new DoubleAdder();
                DoubleAdder existing = page.compareAndExchange(offset, null, candidate);
                adder = existing == null ? candidate : existing;
            }
            return adder;
        }
    }

    private record ResistanceSnapshot(short[] data, float[] resistances) {
        private int paletteIndex(int x, int y, int z) {
            return data[((y & 15) << 8) | ((z & 15) << 4) | (x & 15)];
        }
    }
}
