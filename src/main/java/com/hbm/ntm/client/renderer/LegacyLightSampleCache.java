package com.hbm.ntm.client.renderer;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.Arrays;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public final class LegacyLightSampleCache {
    private static final int SOLID_SAMPLE_SENTINEL = Integer.MIN_VALUE;
    private static final long PRUNE_EVERY_FRAMES = 600L;
    private static final long STALE_AFTER_FRAMES = 600L;
    private static final Long2ObjectOpenHashMap<CachedLight> CACHE = new Long2ObjectOpenHashMap<>();
    private static long membershipGeneration;
    private static int cachedLightPositions;
    private static int cachedNonSolidPositions;
    private static final ThreadLocal<BlockPos.MutableBlockPos> SAMPLE_POS =
            ThreadLocal.withInitial(BlockPos.MutableBlockPos::new);
    private static volatile SamplePositionSlot samplePositionSlot;
    private static final Direction[] NON_SOLID_NEIGHBORS = {
            Direction.UP,
            Direction.NORTH,
            Direction.SOUTH,
            Direction.WEST,
            Direction.EAST,
            Direction.DOWN
    };
    private static boolean lastSampleValid;
    private static int lastSampleX;
    private static int lastSampleY;
    private static int lastSampleZ;
    private static int lastSampleLight;
    private static long lastSampleFrame = -1L;
    private static boolean lastNonSolidValid;
    private static int lastNonSolidX;
    private static int lastNonSolidY;
    private static int lastNonSolidZ;
    private static CachedLight lastNonSolidEntry;
    private static long lastNonSolidFrame = -1L;
    private static long frameGeneration;
    private static long samples;
    private static long hits;
    private static long misses;
    private static long clears;
    private static long currentFrameSamples;
    private static long currentFrameHits;
    private static long currentFrameMisses;
    private static long lastFrameSamples;
    private static long lastFrameHits;
    private static long lastFrameMisses;

    private LegacyLightSampleCache() {
    }

    public static void beginFrame() {
        bindSamplePosition();
        lastFrameSamples = currentFrameSamples;
        lastFrameHits = currentFrameHits;
        lastFrameMisses = currentFrameMisses;
        currentFrameSamples = 0L;
        currentFrameHits = 0L;
        currentFrameMisses = 0L;
        frameGeneration++;
        invalidateFastSlots();
        if (frameGeneration % PRUNE_EVERY_FRAMES == 0L) {
            pruneStale(frameGeneration);
        }
    }

    public static void endBlockEntityPass() {
        frameGeneration++;
        invalidateFastSlots();
        if (frameGeneration % PRUNE_EVERY_FRAMES == 0L) {
            pruneStale(frameGeneration);
        }
    }

    public static void clear() {
        CACHE.clear();
        membershipGeneration++;
        cachedLightPositions = 0;
        cachedNonSolidPositions = 0;
        samplePositionSlot = null;
        invalidateFastSlots();
        clears++;
    }

    public static int sample(Level level, BlockPos pos) {
        return sample(level, pos.getX(), pos.getY(), pos.getZ());
    }

    public static int sample(Level level, double x, double y, double z) {
        return sample(level, Mth.floor(x), Mth.floor(y), Mth.floor(z));
    }

    public static int sample(Level level, int x, int y, int z) {
        samples++;
        currentFrameSamples++;
        long frame = frameGeneration;
        if (lastSampleValid && lastSampleFrame == frame
                && lastSampleX == x && lastSampleY == y && lastSampleZ == z) {
            hits++;
            currentFrameHits++;
            return lastSampleLight;
        }
        long key = BlockPos.asLong(x, y, z);
        CachedLight cached = CACHE.get(key);
        if (cached != null && cached.lightPresent && cached.frame() == frame) {
            promoteSampleSlot(x, y, z, cached.packedLight(), frame);
            hits++;
            currentFrameHits++;
            return cached.packedLight();
        }
        BlockPos.MutableBlockPos pos = samplePosition();
        pos.set(x, y, z);
        int light = LevelRenderer.getLightColor(level, pos);
        cacheLight(key, cached, x, y, z, light, frame);
        misses++;
        currentFrameMisses++;
        return light;
    }

    public static int sampleNonSolid(Level level, BlockPos pos, int packedLightFallback) {
        return sampleNonSolid(level, pos.getX(), pos.getY(), pos.getZ(), packedLightFallback);
    }

    public static int sampleNonSolid(Level level, double x, double y, double z, int packedLightFallback) {
        return sampleNonSolid(level, Mth.floor(x), Mth.floor(y), Mth.floor(z), packedLightFallback);
    }

    public static int sampleNonSolid(Level level, int x, int y, int z, int packedLightFallback) {
        return sampleNonSolid(level, x, y, z, packedLightFallback, null);
    }

    static int sampleNonSolid(Level level, double x, double y, double z, int packedLightFallback,
            SampleSequence sequence) {
        return sampleNonSolid(level, Mth.floor(x), Mth.floor(y), Mth.floor(z), packedLightFallback, sequence);
    }

    static int sampleNonSolid(Level level, int x, int y, int z, int packedLightFallback,
            SampleSequence sequence) {
        int sequenceIndex = sequence == null ? -1 : sequence.next();
        samples++;
        currentFrameSamples++;
        long frame = frameGeneration;
        if (lastNonSolidValid && lastNonSolidFrame == frame
                && lastNonSolidX == x && lastNonSolidY == y && lastNonSolidZ == z
                && lastNonSolidEntry != null && lastNonSolidEntry.nonSolidPresent
                && lastNonSolidEntry.nonSolidFrame() == frame) {
            hits++;
            currentFrameHits++;
            return lastNonSolidEntry.resolve(packedLightFallback);
        }
        long key = BlockPos.asLong(x, y, z);
        CachedLight cached = sequence == null ? CACHE.get(key) : sequence.entry(key, sequenceIndex);
        if (cached != null && cached.nonSolidPresent && cached.nonSolidFrame() == frame) {
            promoteNonSolidSlot(x, y, z, cached, frame);
            hits++;
            currentFrameHits++;
            return cached.resolve(packedLightFallback);
        }
        return sampleNonSolidMiss(level, x, y, z, packedLightFallback, key, cached, frame);
    }

    private static int sampleNonSolidMiss(Level level, int x, int y, int z, int packedLightFallback,
            long key, CachedLight cached, long frame) {
        BlockPos.MutableBlockPos pos = samplePosition();
        pos.set(x, y, z);
        BlockState state;
        try {
            state = level.getBlockState(pos);
            if (state.isSolidRender(level, pos)) {
                int neighborLight = brightestNonSolidNeighbor(level, x, y, z, pos);
                if (neighborLight != SOLID_SAMPLE_SENTINEL) {
                    cacheNonSolidLight(key, cached, x, y, z, neighborLight, true, frame);
                    misses++;
                    currentFrameMisses++;
                    return brightest(packedLightFallback, neighborLight);
                }
                cacheSolidSample(key, cached, x, y, z, frame);
                misses++;
                currentFrameMisses++;
                return packedLightFallback;
            }
        } catch (RuntimeException ignored) {
            cacheSolidSample(key, cached, x, y, z, frame);
            misses++;
            currentFrameMisses++;
            return packedLightFallback;
        }
        int light = LevelRenderer.getLightColor(level, state, pos);
        cached = cacheLight(key, cached, x, y, z, light, frame);
        cacheNonSolidLight(key, cached, x, y, z, light, false, frame);
        misses++;
        currentFrameMisses++;
        return light;
    }

    private static int brightestNonSolidNeighbor(Level level, int x, int y, int z,
            BlockPos.MutableBlockPos samplePos) {
        int resolved = SOLID_SAMPLE_SENTINEL;
        resolved = sampleNeighbor(level, x, y + 1, z, samplePos, resolved);
        resolved = sampleNeighbor(level, x, y, z - 1, samplePos, resolved);
        resolved = sampleNeighbor(level, x, y, z + 1, samplePos, resolved);
        resolved = sampleNeighbor(level, x - 1, y, z, samplePos, resolved);
        resolved = sampleNeighbor(level, x + 1, y, z, samplePos, resolved);
        return sampleNeighbor(level, x, y - 1, z, samplePos, resolved);
    }

    private static int sampleNeighbor(Level level, int x, int y, int z,
            BlockPos.MutableBlockPos samplePos, int resolved) {
        samplePos.set(x, y, z);
        try {
            BlockState state = level.getBlockState(samplePos);
            if (state.isSolidRender(level, samplePos)) {
                return resolved;
            }
            int light = LevelRenderer.getLightColor(level, state, samplePos);
            cacheLight(BlockPos.asLong(x, y, z), x, y, z, light, frameGeneration);
            return resolved == SOLID_SAMPLE_SENTINEL ? light : brightest(resolved, light);
        } catch (RuntimeException ignored) {
            return resolved;
        }
    }

    private static void bindSamplePosition() {
        Thread thread = Thread.currentThread();
        SamplePositionSlot slot = samplePositionSlot;
        if (slot == null || slot.owner() != thread) {
            samplePositionSlot = new SamplePositionSlot(thread, SAMPLE_POS.get());
        }
    }

    private static BlockPos.MutableBlockPos samplePosition() {
        SamplePositionSlot slot = samplePositionSlot;
        return slot != null && slot.owner() == Thread.currentThread() ? slot.position() : SAMPLE_POS.get();
    }

    private record SamplePositionSlot(Thread owner, BlockPos.MutableBlockPos position) {
    }

    /** Caller-owned entry addresses; frame validity and world sampling remain authoritative. */
    static final class SampleSequence {
        private final long[] keys;
        private final CachedLight[] entries;
        private long generation = -1L;
        private int cursor;

        SampleSequence(int capacity) {
            keys = new long[capacity];
            entries = new CachedLight[capacity];
        }

        void reset() {
            cursor = 0;
            refreshGeneration();
        }

        private void refreshGeneration() {
            if (generation != membershipGeneration) {
                Arrays.fill(entries, null);
                generation = membershipGeneration;
            }
        }

        private int next() {
            return cursor++;
        }

        private CachedLight entry(long key, int index) {
            refreshGeneration();
            if (index < 0 || index >= entries.length) {
                return CACHE.get(key);
            }
            CachedLight cached = entries[index];
            if (cached != null && keys[index] == key) {
                return cached;
            }
            cached = CACHE.get(key);
            entries[index] = cached;
            keys[index] = key;
            return cached;
        }
    }

    private static void cacheLight(long key, int x, int y, int z, int packedLight, long frame) {
        cacheLight(key, CACHE.get(key), x, y, z, packedLight, frame);
    }

    private static CachedLight cacheLight(long key, CachedLight cached, int x, int y, int z,
            int packedLight, long frame) {
        if (cached == null) {
            cached = new CachedLight();
            CACHE.put(key, cached);
        }
        if (!cached.lightPresent) {
            cached.lightPresent = true;
            cachedLightPositions++;
        }
        cached.update(packedLight, frame);
        promoteSampleSlot(x, y, z, packedLight, frame);
        return cached;
    }

    private static void cacheNonSolidLight(long key, CachedLight cached, int x, int y, int z,
            int packedLight, boolean fallbackFloor, long frame) {
        if (cached == null) {
            cached = CACHE.get(key);
            if (cached == null) {
                cached = new CachedLight();
                CACHE.put(key, cached);
            }
        }
        if (!cached.nonSolidPresent) {
            cached.nonSolidPresent = true;
            cachedNonSolidPositions++;
        }
        cached.updateNonSolid(packedLight, fallbackFloor, frame);
        promoteNonSolidSlot(x, y, z, cached, frame);
    }

    private static void cacheSolidSample(long key, CachedLight cached, int x, int y, int z,
            long frame) {
        cacheNonSolidLight(key, cached, x, y, z, SOLID_SAMPLE_SENTINEL, false, frame);
    }

    private static void promoteSampleSlot(int x, int y, int z, int packedLight, long frame) {
        lastSampleValid = true;
        lastSampleX = x;
        lastSampleY = y;
        lastSampleZ = z;
        lastSampleLight = packedLight;
        lastSampleFrame = frame;
    }

    private static void promoteNonSolidSlot(int x, int y, int z, CachedLight cached, long frame) {
        lastNonSolidValid = true;
        lastNonSolidX = x;
        lastNonSolidY = y;
        lastNonSolidZ = z;
        lastNonSolidEntry = cached;
        lastNonSolidFrame = frame;
    }

    private static void invalidateFastSlots() {
        lastSampleValid = false;
        lastSampleFrame = -1L;
        lastNonSolidValid = false;
        lastNonSolidEntry = null;
        lastNonSolidFrame = -1L;
    }

    private static int brightest(int first, int second) {
        return LightTexture.pack(
                Math.max(LightTexture.block(first), LightTexture.block(second)),
                Math.max(LightTexture.sky(first), LightTexture.sky(second)));
    }

    private static void pruneStale(long frame) {
        membershipGeneration++;
        var entries = CACHE.long2ObjectEntrySet().fastIterator();
        while (entries.hasNext()) {
            CachedLight cached = entries.next().getValue();
            if (cached.lightPresent && frame - cached.frame() > STALE_AFTER_FRAMES) {
                cached.lightPresent = false;
                cachedLightPositions--;
            }
            if (cached.nonSolidPresent && frame - cached.nonSolidFrame() > STALE_AFTER_FRAMES) {
                cached.nonSolidPresent = false;
                cachedNonSolidPositions--;
            }
            if (!cached.lightPresent && !cached.nonSolidPresent) {
                entries.remove();
            }
        }
        clears++;
    }

    public static Snapshot snapshot() {
        return new Snapshot(
                frameGeneration,
                cachedLightPositions + cachedNonSolidPositions,
                samples,
                hits,
                misses,
                clears,
                currentFrameSamples,
                currentFrameHits,
                currentFrameMisses,
                lastFrameSamples,
                lastFrameHits,
                lastFrameMisses);
    }

    public record Snapshot(
            long frameGeneration,
            int cachedPositions,
            long samples,
            long hits,
            long misses,
            long clears,
            long currentFrameSamples,
            long currentFrameHits,
            long currentFrameMisses,
            long lastFrameSamples,
            long lastFrameHits,
            long lastFrameMisses) {
    }

    private static final class CachedLight {
        private boolean lightPresent;
        private int packedLight;
        private long frame;
        private boolean nonSolidPresent;
        private int nonSolidLight;
        private boolean fallbackFloor;
        private long nonSolidFrame;

        private void update(int packedLight, long frame) {
            this.packedLight = packedLight;
            this.frame = frame;
        }

        private int packedLight() {
            return packedLight;
        }

        private long frame() {
            return frame;
        }

        private void updateNonSolid(int packedLight, boolean fallbackFloor, long frame) {
            this.nonSolidLight = packedLight;
            this.fallbackFloor = fallbackFloor;
            this.nonSolidFrame = frame;
        }

        private long nonSolidFrame() {
            return nonSolidFrame;
        }

        private int resolve(int packedLightFallback) {
            if (nonSolidLight == SOLID_SAMPLE_SENTINEL) {
                return packedLightFallback;
            }
            return fallbackFloor ? brightest(packedLightFallback, nonSolidLight) : nonSolidLight;
        }
    }
}
