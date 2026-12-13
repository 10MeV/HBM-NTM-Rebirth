package com.hbm.ntm.room;

import com.hbm.ntm.blockentity.AirPurifierBlockEntity;
import com.hbm.ntm.cleanroom.CleanroomEnvironment.CycleSample;
import com.hbm.ntm.cleanroom.CleanroomState;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.function.BiPredicate;
import java.util.concurrent.FutureTask;
import java.util.concurrent.ExecutionException;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;

/** Server-authoritative shared topology, with chunk-indexed invalidation. */
public final class SealedRoomManager {
    // AtmosphereBlob's legacy radius. Additional limits bound modern tick cost.
    public static final int DEFAULT_RADIUS = 256;
    public static final int DEFAULT_MAX_NODES = 262_144;
    private static final int TICK_BUDGET = 4096;
    private static final int SLICE_BUDGET = 256;
    private static final Map<ServerLevel, SealedRoomManager> LEVELS = new IdentityHashMap<>();
    private final ServerLevel level;
    private CleanroomSavedData savedAir;

    private final List<Room> rooms = new ArrayList<>();
    private final Long2ObjectMap<Set<Room>> byChunk = new Long2ObjectOpenHashMap<>();
    private final Long2ObjectMap<Set<Room>> historicalByChunk = new Long2ObjectOpenHashMap<>();
    // Only roots awaiting their first seal lack historical membership. Index their own chunk
    // immediately, even before the capture budget reaches the first tile.
    private final Long2ObjectMap<Set<Room>> unverifiedByRootChunk = new Long2ObjectOpenHashMap<>();
    private final LongSet unavailableChunks = new LongOpenHashSet();
    private int nextRoom;
    private boolean unloaded;

    private SealedRoomManager(ServerLevel level) { this.level = level; }

    public static synchronized SealedRoomManager get(ServerLevel level) {
        return LEVELS.computeIfAbsent(level, SealedRoomManager::new);
    }

    /** A dismantled controller cannot pass an unclaimed snapshot to its replacement. */
    public synchronized void purifierRemoved(BlockPos root) {
        if (savedAir == null) savedAir = CleanroomSavedData.get(level);
        savedAir.remove(root);
    }

    public static synchronized void unload(ServerLevel level) {
        SealedRoomManager manager = LEVELS.remove(level);
        if (manager != null) synchronized (manager) {
            manager.unloaded = true;
            for (Room room : manager.rooms) room.invalidate();
            manager.rooms.clear();
            manager.byChunk.clear();
            manager.historicalByChunk.clear();
            manager.unverifiedByRootChunk.clear();
        }
        if (LEVELS.isEmpty()) SealedRoomWorkers.shutdown();
    }

    /** Coremod entry point; it does not load chunks or create managers. */
    public static synchronized void blockChanging(LevelChunk chunk, BlockPos pos, net.minecraft.world.level.block.state.BlockState nextState) {
        if (chunk.getLevel() instanceof ServerLevel server) {
            SealedRoomManager manager = LEVELS.get(server);
            if (manager == null || manager.byChunk.isEmpty()) return;
            var oldState = chunk.getBlockState(pos);
            if (oldState != nextState) manager.invalidate(pos, oldState, nextState);
        }
    }

    public static synchronized void boundaryChanged(Level level, BlockPos pos) {
        if (level instanceof ServerLevel server) {
            SealedRoomManager manager = LEVELS.get(server);
            // Scans index the core as a dependency when they encounter any
            // door dummy; unrelated rooms in the same chunk stay untouched.
            if (manager != null) manager.invalidateDoor(pos);
        }
    }

    /** Ownership is assigned after the dummy block is placed, so classify that final state too. */
    public static synchronized void interiorChanged(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server)) return;
        SealedRoomManager manager = LEVELS.get(server);
        if (manager == null) return;
        synchronized (manager) {
            for (Room room : manager.byChunk.getOrDefault(ChunkPos.asLong(pos), Set.of())) {
                if (room.policy != CleanroomBoundary.INSTANCE || !room.affected(pos)) continue;
                if (room.lastSealed != null) room.updateInterior(pos, server.getBlockState(pos));
                // Ownership can introduce a core dependency outside membership. Rebuild that index too.
                room.invalidate(false);
            }
        }
    }

    public static synchronized void chunkChanged(ServerLevel level, ChunkPos chunk) {
        SealedRoomManager manager = LEVELS.get(level);
        if (manager != null) {
            synchronized (manager) {
                for (Room room : manager.byChunk.getOrDefault(chunk.toLong(), Set.of())) room.invalidate();
            }
        }
    }

    public static synchronized void chunkUnloaded(ServerLevel level, ChunkPos chunk) {
        SealedRoomManager manager = LEVELS.get(level);
        if (manager == null) return;
        synchronized (manager) {
            // History survives a partial rescan, so missing old chunks cannot
            // turn a previously full room into an apparently smaller enclosure.
            Set<Room> affected = new HashSet<>(manager.byChunk.getOrDefault(chunk.toLong(), Set.of()));
            affected.addAll(manager.historicalByChunk.getOrDefault(chunk.toLong(), Set.of()));
            if (affected.isEmpty()) return;
            manager.unavailableChunks.add(chunk.toLong());
            for (Room room : affected) {
                // A pending snapshot can have prefetched a neighbour outside
                // the actual enclosure. Retry without waiting on that neighbour.
                if (room.status == RoomStatus.SCANNING && !room.historicalChunks.contains(chunk.toLong())
                        && chunk.toLong() != ChunkPos.asLong(room.root)) room.invalidate(false);
                else room.suspend(chunk.toLong());
            }
        }
    }

    public static synchronized void chunkLoaded(ServerLevel level, ChunkPos chunk) {
        SealedRoomManager manager = LEVELS.get(level);
        if (manager == null) return;
        synchronized (manager) {
            manager.unavailableChunks.remove(chunk.toLong());
            Set<Room> affected = new HashSet<>(manager.byChunk.getOrDefault(chunk.toLong(), Set.of()));
            affected.addAll(manager.historicalByChunk.getOrDefault(chunk.toLong(), Set.of()));
            for (Room room : affected) {
                if (room.missingChunks.remove(chunk.toLong()) && room.missingChunks.isEmpty()) room.invalidate(false);
                else if (room.status == RoomStatus.OPEN && room.scan != null && room.scan.status() == RoomStatus.UNLOADED
                        && ChunkPos.asLong(room.scan.failure()) == chunk.toLong()) room.invalidate(false);
            }
        }
    }

    public static synchronized void invalidateAll() {
        for (SealedRoomManager manager : LEVELS.values()) {
            synchronized (manager) {
                // A tag reload requires a new proof. Only a failed proof establishes a leak.
                for (Room room : manager.rooms) room.invalidate(room.policy != CleanroomBoundary.INSTANCE);
            }
        }
    }

    public synchronized Handle register(BlockPos root, RoomBoundaryPolicy policy) {
        if (unloaded) throw new IllegalStateException("Room manager has been unloaded");
        // Identical roots share work. Separate roots must be able to split when
        // a partition is installed or another provider is removed.
        for (Room room : rooms) {
            if (room.policy == policy && room.root.equals(root)) {
                room.retained = false;
                if (room.providers == 0 && room.missingChunks.isEmpty()) room.invalidate(false);
                return new Handle(room);
            }
        }
        if (policy == CleanroomBoundary.INSTANCE && savedAir == null) savedAir = CleanroomSavedData.get(level);
        Room room = new Room(root.immutable(), policy);
        rooms.add(room);
        if (policy == CleanroomBoundary.INSTANCE) {
            var pending = savedAir.pending(root);
            if (pending != null) {
                // Restore the displayed inventory before any machine tick. It cannot authorize a
                // recipe until a fresh scan publishes membership and a purifier pays for operation.
                room.cleanliness = new CleanroomState(pending.state().concentration(level.getGameTime()), level.getGameTime(), false);
                room.cleanliness.suspend(level.getGameTime());
                room.recoveryPending = true;
                room.awaitingFirstOperation = true;
            }
        }
        // A newly placed/reloaded provider inside a suspended verified room
        // inherits its uncertainty. It cannot scan only the loaded half and fill.
        for (Room previous : rooms) {
            if (previous != room && previous.policy == policy && previous.cleanliness.suspended()
                    && previous.lastSealed != null && previous.lastSealed.contains(root)) {
                room.cleanliness = previous.cleanliness;
                room.lastSealed = previous.lastSealed;
                room.lastVolume = previous.lastVolume;
                room.effectiveVolume = previous.effectiveVolume;
                room.doorCores.addAll(previous.doorCores);
                room.verifiedBefore = true;
                room.missingChunks.addAll(previous.missingChunks);
                room.historicalChunks.addAll(previous.historicalChunks);
                for (long chunk : room.historicalChunks)
                    historicalByChunk.computeIfAbsent(chunk, ignored -> new HashSet<>()).add(room);
                room.recoveryPending = previous.recoveryPending;
                room.awaitingFirstOperation = previous.awaitingFirstOperation;
                room.status = room.missingChunks.isEmpty() ? RoomStatus.INVALIDATED : RoomStatus.UNLOADED;
                break;
            }
        }
        if (policy == CleanroomBoundary.INSTANCE && !room.verifiedBefore)
            unverifiedByRootChunk.computeIfAbsent(ChunkPos.asLong(root), ignored -> new HashSet<>()).add(room);
        return new Handle(room);
    }

    public synchronized List<Handle> at(BlockPos pos, RoomBoundaryPolicy policy) {
        List<Handle> result = new ArrayList<>();
        for (Room room : byChunk.getOrDefault(ChunkPos.asLong(pos), Set.of())) {
            if (room.policy == policy && room.contains(pos)) result.add(new Handle(room, false));
        }
        return List.copyOf(result);
    }

    /** Includes last verified membership only for reporting a decaying value.
     * Such handles retain their current nonsealed status and cannot authorize. */
    public synchronized List<Handle> samplesAt(BlockPos pos, RoomBoundaryPolicy policy) {
        List<Handle> result = new ArrayList<>();
        for (Room room : historicalByChunk.getOrDefault(ChunkPos.asLong(pos), Set.of())) {
            if (room.policy == policy && (room.contains(pos) || room.status != RoomStatus.SEALED
                    && room.lastSealed != null && room.lastSealed.contains(pos)))
                result.add(new Handle(room, false));
        }
        return result;
    }

    /** Same selection as public detailed samples, without a list, handles or per-provider records. */
    public synchronized com.hbm.ntm.cleanroom.CleanroomEnvironment.Sample cleanroomSampleAt(BlockPos pos) {
        Room best = null;
        boolean bestSealed = false, bestPowered = false;
        double bestPercent = 0;
        for (Room room : historicalByChunk.getOrDefault(ChunkPos.asLong(pos), Set.of())) {
            if (room.policy != CleanroomBoundary.INSTANCE || !(room.contains(pos) || room.status != RoomStatus.SEALED
                    && room.lastSealed != null && room.lastSealed.contains(pos))) continue;
            if (!level.hasChunkAt(room.root) || !(level.getBlockEntity(room.root) instanceof com.hbm.ntm.blockentity.AirPurifierBlockEntity purifier)) continue;
            room.checkAvailability();
            boolean sealed = room.status == RoomStatus.SEALED && !room.cleanliness.leaking() && !room.cleanliness.suspended();
            boolean powered = purifier.isEnvironmentPowered();
            double percent = room.cleanliness.concentration(level.getGameTime()) * 100;
            if (sealed && !bestSealed || sealed == bestSealed
                    && (percent > bestPercent || percent == bestPercent && powered)) {
                best = room; bestSealed = sealed; bestPowered = powered; bestPercent = percent;
            }
        }
        return best == null ? com.hbm.ntm.cleanroom.CleanroomEnvironment.Sample.NONE
                : new com.hbm.ntm.cleanroom.CleanroomEnvironment.Sample(bestSealed, bestPowered, best.lastVolume, bestPercent);
    }

    /** Scalar sample without per-provider records for one minimum update on an actually advancing recipe tick. */
    public synchronized double verifiedCleanlinessFractionAt(BlockPos pos, BiPredicate<ServerLevel, BlockPos> powered) {
        double best = Double.NaN;
        for (Room room : byChunk.getOrDefault(ChunkPos.asLong(pos), Set.of())) {
            room.checkAvailability();
            if (room.policy != CleanroomBoundary.INSTANCE || !room.contains(pos) || room.effectiveVolume <= 0
                    || room.cleanliness.leaking() || room.cleanliness.suspended()) continue;
            double value = room.cleanliness.cycleFraction(level.getGameTime());
            // Once a paid provider is known, peers sharing its scalar cannot improve the reading.
            if (value <= best || !powered.test(level, room.root)) continue;
            if (value >= 1) return 1;
            best = value;
        }
        return best;
    }

    /** Query only indexed providers. History and a saved root can justify waiting, never a reading. */
    public synchronized CycleSample cycleSampleAt(BlockPos pos, @Nullable BlockPos previousProvider) {
        if (unloaded || !level.getServer().isSameThread()) return CycleSample.WAITING;
        long now = level.getGameTime();
        BlockPos best = null;
        CleanroomState sampled = null;
        double fraction = -1;
        boolean pending = false, previousKnown = false, breached = false;
        Room established = null;
        for (Room room : historicalByChunk.getOrDefault(ChunkPos.asLong(pos), Set.of())) {
            if (room.policy != CleanroomBoundary.INSTANCE || room.lastSealed == null || !room.lastSealed.contains(pos)) continue;
            previousKnown |= room.root.equals(previousProvider);
            room.checkAvailability();
            // A verified, paid peer already supplied this exact atmosphere in this call.
            // Distinct states after a partition still compete for the best verified reading.
            if (room.cleanliness == sampled) continue;
            if (room.cleanliness.leaking() || room.status == RoomStatus.OPEN || room.status == RoomStatus.TOO_LARGE) {
                breached = true;
                continue;
            }
            // An established geometry that cannot serve the machine is terminal
            // for this root, even if its buffers could pay for another tick.
            if (room.status == RoomStatus.SEALED && (room.effectiveVolume <= 0 || !room.contains(pos))) continue;
            if (room.cleanliness.suspended() || room.status == RoomStatus.UNLOADED || !level.hasChunkAt(room.root)) {
                pending = true;
                continue;
            }
            if (room.awaitingFirstOperation || room.recoveryPending && room.status != RoomStatus.SEALED) {
                pending = true;
                continue;
            }
            if (room.status == RoomStatus.SEALED) established = room;
            if (!(level.getBlockEntity(room.root) instanceof AirPurifierBlockEntity unit)) continue;
            if (room.status == RoomStatus.SEALED && unit.isEnvironmentPowered()) {
                double current = room.cleanliness.cycleFraction(now);
                if (current > fraction) {
                    best = room.root;
                    sampled = room.cleanliness;
                    fraction = current;
                    if (fraction >= 1) break;
                }
            } else if (room.lastVolume > 0 && unit.hasCycleSupply(room.cleanliness.maintenanceAt(now))) {
                pending = true;
            }
        }
        if (best != null) return new CycleSample(false, fraction, best);
        if (pending) return CycleSample.WAITING;
        // The saved provider can finish first with empty buffers. A still-scanning peer
        // in the proven compartment may defer that failure, never authorize a tick.
        if (previousProvider != null && established != null && !unverifiedByRootChunk.isEmpty()
                && established.awaitingSuppliedPeer(now)) return CycleSample.WAITING;
        if (breached || previousKnown || previousProvider == null) return CycleSample.FAILED;

        // A cold start may have no history for the saved provider, even when
        // an unpowered peer has finished scanning. Never load its chunk here.
        long key = ChunkPos.asLong(previousProvider);
        if (unavailableChunks.contains(key) || !level.hasChunkAt(previousProvider)
                || level.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key)) == null)
            return CycleSample.WAITING;
        if (!(level.getBlockEntity(previousProvider) instanceof AirPurifierBlockEntity))
            return level.getBlockState(previousProvider).is(com.hbm.ntm.registry.ModBlocks.AIR_PURIFIER.get())
                    ? CycleSample.WAITING : CycleSample.FAILED;
        for (Room room : byChunk.getOrDefault(key, Set.of())) {
            if (room.policy != CleanroomBoundary.INSTANCE || !room.root.equals(previousProvider)) continue;
            // Initial scans report an unloaded frontier as OPEN until that chunk returns.
            if (!room.verifiedBefore && room.scan != null && room.scan.status() == RoomStatus.UNLOADED)
                return CycleSample.WAITING;
            if (room.status == RoomStatus.SEALED || room.status == RoomStatus.OPEN || room.status == RoomStatus.TOO_LARGE
                    || room.verifiedBefore && room.cleanliness.leaking()) return CycleSample.FAILED;
        }
        return CycleSample.WAITING;
    }

    /** Boolean query over live matching roots, without allocating snapshot handles.
     * The predicate must only observe roots; callers needing a list retain at(). */
    public synchronized boolean anyAt(BlockPos pos, RoomBoundaryPolicy policy, BiPredicate<ServerLevel, BlockPos> predicate) {
        for (Room room : byChunk.getOrDefault(ChunkPos.asLong(pos), Set.of())) {
            if (room.policy == policy && room.contains(pos) && predicate.test(level, room.root)) return true;
        }
        return false;
    }

    /** Threshold query shares the current chunk index, with no per-provider snapshots. */
    public synchronized boolean meetsAt(BlockPos pos, RoomBoundaryPolicy policy, double minimumPercent,
            BiPredicate<ServerLevel, BlockPos> powered) {
        for (Room room : byChunk.getOrDefault(ChunkPos.asLong(pos), Set.of())) {
            if (room.policy == policy && room.contains(pos) && !room.cleanliness.leaking() && !room.cleanliness.suspended()
                    && room.effectiveVolume > 0 && room.cleanliness.concentration(level.getGameTime()) * 100 >= minimumPercent
                    && powered.test(level, room.root)) return true;
        }
        return false;
    }

    private synchronized void invalidate(BlockPos pos) {
        // invalidate() only changes status/revision; it never mutates this set.
        for (Room room : byChunk.getOrDefault(ChunkPos.asLong(pos), Set.of())) {
            if (room.affected(pos)) room.invalidate();
        }
    }

    private synchronized void invalidateDoor(BlockPos pos) {
        BlockPos core = RoomDoors.core(level, pos);
        boolean allowed = core != null && level.getBlockState(core).is(RoomDoors.DOORS);
        for (Room room : byChunk.getOrDefault(ChunkPos.asLong(pos), Set.of())) {
            if (room.affected(pos)) {
                if (allowed && room.policy == CleanroomBoundary.INSTANCE) room.revalidateDoor(); else room.invalidate(true, pos);
            }
        }
    }

    /** Unknown door topology never authorizes processing, but is not confirmed contamination. */
    public synchronized boolean revalidatingDoorAt(BlockPos pos, BiPredicate<ServerLevel, BlockPos> powered) {
        return revalidatingAt(pos, powered, true);
    }

    /** Historical membership can defer loss, never grant processing permission. */
    public synchronized boolean revalidatingAt(BlockPos pos, BiPredicate<ServerLevel, BlockPos> supplied, boolean doorsOnly) {
        boolean pending = false;
        for (Room room : historicalByChunk.getOrDefault(ChunkPos.asLong(pos), Set.of())) {
            if (room.policy != CleanroomBoundary.INSTANCE || room.lastSealed == null || !room.lastSealed.contains(pos)) continue;
            room.checkAvailability();
            if (room.cleanliness.leaking() || room.cleanliness.concentration(level.getGameTime()) < 1) {
                if (room.contains(pos)) return false;
                continue;
            }
            if (doorsOnly && room.cleanliness.suspended()) continue;
            if (room.doorRecheckSince < 0 && !room.doorResumePending && (doorsOnly || !room.recoveryPending)) continue;
            if (!doorsOnly && room.cleanliness.suspended() && room.retained && room.providers == 0) pending = true;
            else if (!pending && supplied.test(level, room.root)) pending = true;
        }
        return pending;
    }

    private synchronized void invalidate(BlockPos pos, net.minecraft.world.level.block.state.BlockState oldState,
            net.minecraft.world.level.block.state.BlockState nextState) {
        for (Room room : byChunk.getOrDefault(ChunkPos.asLong(pos), Set.of())) {
            if (!room.affected(pos)) continue;
            if (room.retained && room.root.equals(pos) && oldState.getBlock() != nextState.getBlock()) room.retained = false;
            BlockPos door = RoomDoors.core(level, pos);
            boolean movingDoorCell = door != null && !pos.equals(door) && level.getBlockState(door).is(RoomDoors.DOORS)
                    && nextState.isAir() && com.hbm.ntm.blockentity.BlastDoorBlockEntity.isClearingDummies()
                    && level.getBlockEntity(door) instanceof com.hbm.ntm.blockentity.BlastDoorBlockEntity blast
                    && blast.state() == com.hbm.ntm.blockentity.BlastDoorBlockEntity.STATE_MOVING;
            if (!movingDoorCell && oldState.isAir() && nextState.is(com.hbm.ntm.registry.ModBlocks.BLAST_DOOR_DUMMY.get())) {
                for (long known : room.doorCores) {
                    BlockPos owner = BlockPos.of(known);
                    if (owner.getX() == pos.getX() && owner.getZ() == pos.getZ() && pos.getY() > owner.getY()
                            && pos.getY() < owner.getY() + 6 && level.hasChunkAt(owner)
                            && level.getBlockState(owner).is(RoomDoors.DOORS)
                            && level.getBlockEntity(owner) instanceof com.hbm.ntm.blockentity.BlastDoorBlockEntity blast
                            && blast.state() == com.hbm.ntm.blockentity.BlastDoorBlockEntity.STATE_MOVING) {
                        movingDoorCell = true; break;
                    }
                }
            }
            if (movingDoorCell && room.policy == CleanroomBoundary.INSTANCE) { room.revalidateDoor(); continue; }
            if (room.policy == CleanroomBoundary.INSTANCE && door == null
                    && CleanroomBoundary.solidBoundary(level, pos, nextState)) {
                // An airtight replacement has identical topology. Adding a solid
                // boundary can partition a room or repair it, never open it.
                if (!CleanroomBoundary.solidBoundary(level, pos, oldState)) {
                    if (room.lastSealed != null && room.lastSealed.contains(pos)) room.updateInterior(pos, nextState);
                    room.invalidate(false);
                }
                continue;
            }
            if (room.policy == CleanroomBoundary.INSTANCE && room.lastSealed != null && room.lastSealed.contains(pos)
                    && !oldState.is(CleanroomBoundary.WALLS) && !nextState.is(CleanroomBoundary.WALLS)
                    && !oldState.is(CleanroomBoundary.SEALED_CONNECTIONS) && !nextState.is(CleanroomBoundary.SEALED_CONNECTIONS)
                    && RoomDoors.core(level, pos) == null && !nextState.is(RoomDoors.DOORS)) {
                room.updateInterior(pos, nextState);
                if (CleanroomBoundary.airVolume(oldState) != CleanroomBoundary.airVolume(nextState) || room.status == RoomStatus.SCANNING
                        || oldState.getBlock() != nextState.getBlock() && (oldState.getBlock() instanceof com.hbm.ntm.multiblock.MultiblockCoreBlock
                        || nextState.getBlock() instanceof com.hbm.ntm.multiblock.MultiblockCoreBlock)) room.invalidate(false);
                continue;
            }
            if (room.policy == CleanroomBoundary.INSTANCE && (room.status == RoomStatus.OPEN || room.status == RoomStatus.TOO_LARGE)
                    && !oldState.is(CleanroomBoundary.WALLS) && !nextState.is(CleanroomBoundary.WALLS)
                    && !oldState.is(CleanroomBoundary.SEALED_CONNECTIONS) && !nextState.is(CleanroomBoundary.SEALED_CONNECTIONS)
                    && RoomDoors.core(level, pos) == null && !nextState.is(RoomDoors.DOORS)) continue;
            // Ordinary machine animations and powered lamps change state without
            // changing cleanroom topology or its effective air volume.
            if (room.policy == CleanroomBoundary.INSTANCE && oldState.getBlock() == nextState.getBlock()
                    && !oldState.is(CleanroomBoundary.WALLS) && RoomDoors.core(level, pos) == null) {
                if (!oldState.is(CleanroomBoundary.SEALED_CONNECTIONS)
                        || net.minecraft.world.level.block.Block.isShapeFullBlock(oldState.getCollisionShape(level, pos))
                        == net.minecraft.world.level.block.Block.isShapeFullBlock(nextState.getCollisionShape(level, pos))) continue;
            }
            room.invalidate(true, pos);
        }
    }

    public synchronized void tick() {
        if (!level.getServer().isSameThread()) throw new IllegalStateException("Room snapshots require the server thread");
        if (unloaded) return;
        rooms.removeIf(room -> {
            if (room.providers != 0 || room.retained) return false;
            room.clearIndex(); room.clearHistory(); room.forgetUnverifiedRoot(); return true;
        });
        int budget = TICK_BUDGET;
        int idle = 0;
        while (!rooms.isEmpty() && budget > 0 && idle < rooms.size()) {
            if (nextRoom >= rooms.size()) nextRoom = 0;
            Room room = rooms.get(nextRoom++);
            room.checkAvailability();
            if (room.providers == 0 || !room.missingChunks.isEmpty()) { idle++; continue; }
            if (room.status == RoomStatus.INVALIDATED) room.start();
            if (room.status != RoomStatus.SCANNING) { idle++; continue; }
            int used = room.advance(Math.min(SLICE_BUDGET, budget));
            if (used == 0) idle++; else idle = 0;
            budget -= used;
        }
    }

    private final class Room {
        final BlockPos root;
        final RoomBoundaryPolicy policy;
        final LongSet chunks = new LongOpenHashSet();
        final LongSet historicalChunks = new LongOpenHashSet();
        final LongSet missingChunks = new LongOpenHashSet();
        boolean retained;
        long availabilityTick = Long.MIN_VALUE;
        final LongSet dependencies = new LongOpenHashSet();
        final Long2ObjectMap<LongSet> dependencySources = new Long2ObjectOpenHashMap<>();
        final LongSet capturedTiles = new LongOpenHashSet();
        SealedRoomScan scan;
        SealedRoomScan lastSealed;
        final LongSet doorCores = new LongOpenHashSet();
        int effectiveVolume;
        int lastVolume;
        long doorRecheckSince = -1;
        boolean doorResumePending;
        boolean recoveryPending;
        boolean awaitingFirstOperation;
        CleanroomState cleanliness = new CleanroomState(0, level.getGameTime(), true);
        boolean verifiedBefore;
        SealedRoomWork work;
        FutureTask<LongArrayList> task;
        LongArrayList requested = new LongArrayList();
        long workRevision;
        RoomStatus status = RoomStatus.INVALIDATED;
        long revision;
        int providers;

        Room(BlockPos root, RoomBoundaryPolicy policy) { this.root = root; this.policy = policy; }
        boolean contains(BlockPos pos) { return status == RoomStatus.SEALED && scan.contains(pos); }
        void forgetUnverifiedRoot() {
            if (verifiedBefore || policy != CleanroomBoundary.INSTANCE) return;
            long key = ChunkPos.asLong(root);
            var roots = unverifiedByRootChunk.get(key);
            if (roots != null && roots.remove(this) && roots.isEmpty()) unverifiedByRootChunk.remove(key);
        }
        boolean awaitingSuppliedPeer(long now) {
            for (long key : historicalChunks) {
                var roots = unverifiedByRootChunk.get(key);
                if (roots == null) continue;
                for (Room peer : roots) {
                    if (peer.providers == 0 || peer.status != RoomStatus.INVALIDATED && peer.status != RoomStatus.SCANNING
                            || !contains(peer.root) || !level.hasChunkAt(peer.root)) continue;
                    if (level.getBlockEntity(peer.root) instanceof AirPurifierBlockEntity unit
                            && unit.hasCycleSupply(cleanliness.maintenanceAt(now))) return true;
                }
            }
            return false;
        }
        void updateInterior(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
            lastSealed.updateContaminant(pos, !com.hbm.ntm.cleanroom.CleanroomInterior.allowed(level, pos, state));
            cleanliness.setContaminated(!lastSealed.contaminatingMembers().isEmpty(), level.getGameTime());
        }
        void invalidate() {
            invalidate(true);
        }
        void invalidate(boolean leak) {
            invalidate(leak, null);
        }
        void invalidate(boolean leak, BlockPos notifiedPosition) {
            // An unknown frontier outside the last verified enclosure must not
            // prevent a real wall repair from starting a fresh proof. Chunks
            // belonging to the known room still block the whole component.
            if (!missingChunks.isEmpty()) missingChunks.removeIf((long chunk) ->
                    !historicalChunks.contains(chunk) && chunk != ChunkPos.asLong(root));
            boolean firstLeak = !cleanliness.leaking();
            if (leak) {
                if (doorRecheckSince >= 0) cleanliness.confirmLeak(doorRecheckSince, level.getGameTime());
                else cleanliness.leak(level.getGameTime());
                doorRecheckSince = -1;
                doorResumePending = false;
                recoveryPending = false;
            } else if (verifiedBefore && !cleanliness.leaking()) recoveryPending = true;
            invalidateLocal();
            if (leak && firstLeak) for (Room peer : rooms) {
                // A position notification already visits every directly affected root.
                // Do not bump their revisions twice depending on HashSet iteration order.
                if (peer != this && peer.cleanliness == cleanliness && peer.status == RoomStatus.SEALED
                        && (notifiedPosition == null || !peer.affected(notifiedPosition)))
                    peer.invalidateLocal();
            }
        }
        void revalidateDoor() {
            if (!verifiedBefore || cleanliness.leaking() || cleanliness.suspended()) { invalidate(false); return; }
            // The first affected provider already revoked every peer sharing the scalar.
            if (status == RoomStatus.INVALIDATED && doorRecheckSince >= 0) return;
            long since = doorRecheckSince >= 0 ? doorRecheckSince : cleanliness.activeTime(level.getGameTime());
            for (Room peer : rooms) if (peer.cleanliness == cleanliness) {
                if (peer.doorRecheckSince < 0) peer.doorRecheckSince = since;
                peer.invalidateLocal();
            }
        }
        void suspend(long chunk) {
            if (cleanliness.suspended() && missingChunks.contains(chunk)) return;
            CleanroomState state = cleanliness;
            state.suspend(level.getGameTime());
            for (Room peer : rooms) if (peer.cleanliness == state) {
                peer.missingChunks.add(chunk);
                peer.recoveryPending = peer.verifiedBefore && !state.leaking();
                peer.awaitingFirstOperation |= peer.recoveryPending;
                peer.invalidateLocal();
                peer.status = RoomStatus.UNLOADED;
            }
        }
        void invalidateLocal() {
            availabilityTick = Long.MIN_VALUE;
            status = missingChunks.isEmpty() ? RoomStatus.INVALIDATED : RoomStatus.UNLOADED;
            revision++;
            if (work != null) work.cancelled = true;
            SealedRoomWorkers.cancel(task);
            task = null;
            work = null;
            requested.clear();
        }
        void checkAvailability() {
            if (policy != CleanroomBoundary.INSTANCE || availabilityTick == level.getGameTime()) return;
            availabilityTick = level.getGameTime();
            if (status == RoomStatus.SEALED) {
                for (long key : historicalChunks) if (!available(key)) { suspend(key); break; }
            } else if (!missingChunks.isEmpty()) {
                missingChunks.removeIf((long key) -> available(key));
                if (missingChunks.isEmpty()) invalidate(false);
            }
        }
        boolean available(long key) {
            int x = ChunkPos.getX(key), z = ChunkPos.getZ(key);
            return !unavailableChunks.contains(key) && level.getChunkSource().hasChunk(x, z)
                    && level.getChunkSource().getChunkNow(x, z) != null;
        }
        boolean affected(BlockPos pos) {
            return dependencies.contains(pos.asLong()) || scan == null && capturedTiles.contains(SealedRoomWork.tile(pos))
                    || scan != null && scan.inspected(pos);
        }
        void depend(BlockPos dependency, BlockPos source) {
            watch(dependency);
            dependencies.add(dependency.asLong());
            dependencySources.computeIfAbsent(dependency.asLong(), ignored -> new LongOpenHashSet()).add(source.asLong());
        }
        void watch(BlockPos pos) {
            long chunk = ChunkPos.asLong(pos);
            if (chunks.add(chunk)) byChunk.computeIfAbsent(chunk, ignored -> new HashSet<>()).add(this);
        }
        void clearIndex() {
            for (var iterator = chunks.iterator(); iterator.hasNext();) {
                long chunk = iterator.nextLong();
                Set<Room> indexed = byChunk.get(chunk);
                if (indexed != null) { indexed.remove(this); if (indexed.isEmpty()) byChunk.remove(chunk); }
            }
            chunks.clear();
            dependencies.clear();
            dependencySources.clear();
            capturedTiles.clear();
        }
        void start() {
            clearIndex();
            scan = null;
            workRevision = revision;
            work = new SealedRoomWork(root, level.getMinBuildHeight(), level.getMaxBuildHeight());
            requested = new LongArrayList();
            if (policy == CleanroomBoundary.INSTANCE && (!verifiedBefore || recoveryPending))
                savedAir.prefetch(root, requested);
            requested.add(SealedRoomWork.tile(root));
            status = RoomStatus.SCANNING;
        }

        void clearHistory() {
            for (long chunk : historicalChunks) {
                Set<Room> indexed = historicalByChunk.get(chunk);
                if (indexed != null) {
                    indexed.remove(this);
                    if (indexed.isEmpty()) historicalByChunk.remove(chunk);
                }
            }
            historicalChunks.clear();
        }

        int advance(int budget) {
            if (task != null) {
                if (!task.isDone()) return 0;
                try {
                    LongArrayList missing = task.get();
                    task = null;
                    if (work == null || work.cancelled || workRevision != revision || providers == 0 || unloaded) return 0;
                    if (work.scan.status() != RoomStatus.SCANNING) {
                        scan = work.scan;
                        // Prefetched cells never become permanent room dependencies.
                        // Retain only door dependencies reached by the real DFS.
                        dependencies.removeIf((long dependency) -> {
                            for (long source : dependencySources.get(dependency))
                                if (scan.inspected(BlockPos.of(source))) return false;
                            return true;
                        });
                        for (long dependency : dependencies) work.visitedChunks.add(ChunkPos.asLong(BlockPos.of(dependency)));
                        for (var iterator = chunks.iterator(); iterator.hasNext();) {
                            long chunk = iterator.nextLong();
                            if (!work.visitedChunks.contains(chunk)) {
                                Set<Room> indexed = byChunk.get(chunk);
                                indexed.remove(this);
                                if (indexed.isEmpty()) byChunk.remove(chunk);
                                iterator.remove();
                            }
                        }
                        dependencySources.clear();
                        capturedTiles.clear();
                        scan.releaseView();
                        status = scan.status();
                        if (status == RoomStatus.UNLOADED) {
                            long failedChunk = ChunkPos.asLong(scan.failure());
                            // A load notification can precede publication of a worker's
                            // missing-cell result. Never park on that obsolete snapshot.
                            if (available(failedChunk)) { invalidate(false); return 0; }
                            // No previously proven room exists to preserve. This
                            // is a finite failed enclosure, not an endless scan.
                            if (!verifiedBefore) {
                                status = RoomStatus.OPEN;
                                work = null;
                                return 0;
                            }
                            if (!historicalChunks.contains(failedChunk)
                                    && historicalChunks.longStream().allMatch(this::available)) {
                                // All of the old enclosure remains loaded. This
                                // is a path out beyond it, not half of that room
                                // unloading. Preserve physical leak semantics.
                                status = RoomStatus.OPEN;
                                cleanliness.resume(level.getGameTime());
                                confirmDoorLeak();
                                work = null;
                                return 0;
                            }
                            suspend(failedChunk);
                            return 0;
                        }
                        if (status != RoomStatus.SEALED) {
                            if (!verifiedBefore && policy == CleanroomBoundary.INSTANCE) savedAir.remove(root);
                            cleanliness.resume(level.getGameTime());
                            confirmDoorLeak();
                        }
                        if (status == RoomStatus.SEALED) {
                            effectiveVolume = stableDoorVolume();
                            bindCleanliness();
                            lastSealed = scan;
                            lastVolume = effectiveVolume;
                            if (policy == CleanroomBoundary.INSTANCE && level.getBlockState(root).is(com.hbm.ntm.registry.ModBlocks.AIR_PURIFIER.get())) {
                                savedAir.bind(root, cleanliness, lastVolume);
                                savedAir.rememberTiles(cleanliness, work.tiles.keySet());
                            }
                            cleanliness.setContaminated(!scan.contaminatingMembers().isEmpty(), level.getGameTime());
                            doorResumePending |= doorRecheckSince >= 0;
                            doorRecheckSince = -1;
                            clearHistory();
                            historicalChunks.addAll(chunks);
                            for (long chunk : historicalChunks)
                                historicalByChunk.computeIfAbsent(chunk, ignored -> new HashSet<>()).add(this);
                            forgetUnverifiedRoot();
                            verifiedBefore = true;
                        }
                        work = null;
                        return 0;
                    }
                    requested = missing;
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    invalidate();
                    return 0;
                } catch (ExecutionException failed) {
                    com.hbm.ntm.HbmNtm.LOGGER.error("Room worker failed at {}", root, failed.getCause());
                    invalidate();
                    return 0;
                }
            }
            int used = 0;
            while (!requested.isEmpty() && budget - used >= SealedRoomWork.TILE_CELLS) {
                long tile = requested.removeLong(requested.size() - 1);
                capture(tile);
                used += SealedRoomWork.TILE_CELLS;
                // Loading an existing door BE can notify boundaryChanged during
                // classification. Reentrant invalidation wins over this batch.
                if (status != RoomStatus.SCANNING || work == null) return used;
            }
            if (requested.isEmpty()) {
                // Capture the standalone work object, never this Room/manager/Level.
                SealedRoomWork ready = work;
                task = SealedRoomWorkers.submit(ready::advance);
            }
            return used;
        }

        void capture(long key) {
            SealedRoomWork capturing = work;
            BlockPos tile = BlockPos.of(key);
            byte[] values = new byte[SealedRoomWork.TILE_CELLS];
            // Register before reading, so every snapshot dependency is watched
            // while a worker owns the topology, including not-yet-visited cells.
            capturedTiles.add(key);
            BlockPos origin = new BlockPos(tile.getX() << 2, tile.getY() << 2, tile.getZ() << 2);
            watch(origin);
            int chunkX = tile.getX() >> 2, chunkZ = tile.getZ() >> 2;
            boolean loaded = !unavailableChunks.contains(ChunkPos.asLong(chunkX, chunkZ)) && level.getChunkSource().hasChunk(chunkX, chunkZ);
            var chunk = loaded ? level.getChunkSource().getChunkNow(chunkX, chunkZ) : null;
            // Preserve the existing loaded-chunk contract if a FULL chunk is
            // available through the ordinary accessor but not the fast cache.
            if (loaded && chunk == null) chunk = level.getChunk(chunkX, chunkZ);
            // Tiles align within a 16^3 section. hasOnlyAir proves every cell
            // would take the existing cleanroom AIR branch, without callbacks.
            if (chunk != null && policy == CleanroomBoundary.INSTANCE
                    && !level.isOutsideBuildHeight(origin) && !level.isOutsideBuildHeight(origin.above(3))
                    && chunk.getSection(level.getSectionIndex(origin.getY())).hasOnlyAir()) {
                java.util.Arrays.fill(values, SealedRoomWork.AIR);
                capturing.supply(key, values);
                return;
            }
            BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
            for (int x = 0; x < 4; x++) for (int y = 0; y < 4; y++) for (int z = 0; z < 4; z++) {
                cursor.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
                if (!loaded || level.isOutsideBuildHeight(cursor)) continue;
                var cellState = chunk.getBlockState(cursor);
                if (policy == CleanroomBoundary.INSTANCE && cellState.isAir()) {
                    values[SealedRoomWork.index(cursor)] = SealedRoomWork.AIR;
                    continue;
                }
                // World-dependent/custom policies retain an independent immutable
                // coordinate exactly as before. Only the private AIR probe reuses it.
                BlockPos pos = cursor.immutable();
                BlockPos door = cellState.hasBlockEntity() || cellState.getBlock() instanceof com.hbm.ntm.block.LegacyModDoorBlock
                        ? RoomDoors.core(level, pos) : null;
                if (door != null) {
                    if (level.hasChunkAt(door) && level.getBlockState(door).is(RoomDoors.DOORS)) doorCores.add(door.asLong());
                    depend(door, pos);
                    if (level.hasChunkAt(door) && level.getBlockState(door).getBlock() instanceof com.hbm.ntm.block.GenericDoorBlock block) {
                        // A closed core alone is insufficient: a command or
                        // unloaded structural cell may have broken the door.
                        var state = level.getBlockState(door);
                        var layout = block.getMultiblockLayout(state, level, door);
                        if (layout != null) for (BlockPos offset : layout.offsets()) {
                            BlockPos cell = door.offset(offset);
                            depend(cell, pos);
                        }
                    }
                }
                if (policy == CleanroomBoundary.INSTANCE && cellState.hasBlockEntity()) {
                    var owner = com.hbm.ntm.multiblock.MultiblockHelper.findCore(level, pos);
                    if (owner != null && !owner.pos().equals(pos)) depend(owner.pos(), pos);
                }
                RoomBoundaryPolicy.Cell cell = policy.classify(level, pos, cellState);
                values[SealedRoomWork.index(pos)] = cell.sealed() ? SealedRoomWork.WALL
                        : cell.airVolume() ? SealedRoomWork.AIR : cell.contaminating() ? SealedRoomWork.CONTAMINATING : SealedRoomWork.INTERIOR;
                if (work != capturing || capturing.cancelled) return;
            }
            capturing.supply(key, values);
        }

        void bindCleanliness() {
            long now = level.getGameTime();
            // Every successful scan represents this same connected component.
            // Adopt its already evaluated state; a late provider must not dilute
            // the same expansion again or discard intervening contributions.
            for (Room candidate : rooms) {
                if (candidate != this && candidate.policy == policy && candidate.status == RoomStatus.SEALED
                        && candidate.effectiveVolume == effectiveVolume && candidate.contains(root) && scan.contains(candidate.root)
                        && !candidate.cleanliness.leaking() && !candidate.cleanliness.suspended()) {
                    cleanliness = candidate.cleanliness;
                    return;
                }
            }
            Set<CleanroomState> seen = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
            double cleanAmount = 0;
            long knownVolume = 0;
            for (Room previous : rooms) {
                if (previous.policy != policy || !previous.verifiedBefore
                        || previous != this && !scan.contains(previous.root)
                        && (verifiedBefore || !previous.lastSealed.contains(root))
                        || !seen.add(previous.cleanliness)) continue;
                int oldVolume = previous.lastVolume;
                cleanAmount += previous.cleanliness.concentration(now) * oldVolume;
                knownVolume += oldVolume;
            }
            Long2ObjectMap<CleanroomSavedData.Air> recovered = null;
            if (policy == CleanroomBoundary.INSTANCE && savedAir.hasPending()) {
                recovered = savedAir.restore(chunks, scan,
                        pos -> level.getBlockState(pos).is(com.hbm.ntm.registry.ModBlocks.AIR_PURIFIER.get()));
                for (var air : recovered.values()) {
                    if (!seen.add(air.state())) continue;
                    cleanAmount += air.state().concentration(now) * air.volume();
                    knownVolume += air.volume();
                }
            }
            // Expansion introduces dirty air; known joined components contribute
            // their own concentration weighted by volume. Shrinking/splitting
            // retains concentration rather than manufacturing a higher value.
            long denominator = Math.max(knownVolume, effectiveVolume);
            double remaining = denominator > 0 ? cleanAmount / denominator : 0;
            if (seen.size() == 1 && knownVolume >= effectiveVolume && recovered != null && !recovered.isEmpty())
                remaining = recovered.values().iterator().next().state().concentration(now);
            cleanliness = new CleanroomState(remaining, now, false);
            // Persist even the slower peers if the world saves between two worker completions.
            if (recovered != null) for (long key : recovered.keySet())
                savedAir.bind(BlockPos.of(key), cleanliness, effectiveVolume);
            // One complete proof establishes the physical mixture for every
            // known root it contains. A second partition can arrive before
            // another worker commits. Keep its geometry and payment independent.
            if (policy == CleanroomBoundary.INSTANCE) for (Room peer : rooms) {
                if (peer == this || peer.policy != policy || !peer.verifiedBefore || !scan.contains(peer.root)
                        || !peer.missingChunks.isEmpty()
                        || peer.status != RoomStatus.INVALIDATED && peer.status != RoomStatus.SCANNING) continue;
                peer.cleanliness = cleanliness;
                peer.lastVolume = effectiveVolume;
                if (level.getBlockState(peer.root).is(com.hbm.ntm.registry.ModBlocks.AIR_PURIFIER.get()))
                    savedAir.bind(peer.root, cleanliness, effectiveVolume);
                if (peer.doorRecheckSince >= 0) peer.doorRecheckSince = now;
            }
        }

        void confirmDoorLeak() {
            if (doorRecheckSince >= 0) cleanliness.confirmLeak(doorRecheckSince, level.getGameTime());
            else cleanliness.leak(level.getGameTime());
            doorRecheckSince = -1;
        }

        int stableDoorVolume() {
            int result = scan.volume();
            if (policy != CleanroomBoundary.INSTANCE) return result;
            // Generic door cells persist as INTERIOR. The original BlastDoor physically
            // removes five dummies; exclude that fixed aperture even while it is air.
            for (var iterator = doorCores.iterator(); iterator.hasNext();) {
                BlockPos core = BlockPos.of(iterator.nextLong());
                if (!level.hasChunkAt(core) || !level.getBlockState(core).is(RoomDoors.DOORS)) { iterator.remove(); continue; }
                if (level.getBlockEntity(core) instanceof com.hbm.ntm.blockentity.BlastDoorBlockEntity) {
                    for (int y = 1; y <= 5; y++) {
                        BlockPos cell = core.above(y);
                        if (scan.contains(cell) && level.getBlockState(cell).isAir()) result--;
                    }
                }
            }
            return Math.max(0, result);
        }

    }

    public final class Handle implements AutoCloseable {
        private final Room room;
        private final boolean provider;
        private boolean closed;
        private Handle(Room room) { this(room, true); }
        private Handle(Room room, boolean provider) { this.room = room; this.provider = provider; if (provider) room.providers++; }
        public RoomStatus status() { synchronized (SealedRoomManager.this) { return closed ? RoomStatus.INVALIDATED : room.status; } }
        public long revision() { synchronized (SealedRoomManager.this) { return room.revision; } }
        public int volume() { synchronized (SealedRoomManager.this) { return status() == RoomStatus.SEALED ? room.effectiveVolume : 0; } }
        public int lastVolume() { synchronized (SealedRoomManager.this) { return room.lastSealed == null ? 0 : room.lastVolume; } }
        public double cleanlinessPercent() { synchronized (SealedRoomManager.this) {
            return closed ? 0 : room.cleanliness.concentration(level.getGameTime()) * 100;
        } }
        public boolean maintenanceTick() { synchronized (SealedRoomManager.this) {
            return !closed && room.cleanliness.maintenanceAt(level.getGameTime());
        } }
        public boolean environmentVerified() { synchronized (SealedRoomManager.this) {
            room.checkAvailability();
            return !closed && room.status == RoomStatus.SEALED && !room.cleanliness.leaking() && !room.cleanliness.suspended();
        } }
        public double purify(double gain) { synchronized (SealedRoomManager.this) {
            return environmentVerified() ? room.cleanliness.add(gain, level.getGameTime()) : 0;
        } }
        /** A restored provider must actually tick in the verified room before a supply failure
         * is authoritative. A stalled worker or a chunk not ticking yet cannot spend this barrier. */
        public void finishOperation(boolean paid) { synchronized (SealedRoomManager.this) {
            room.awaitingFirstOperation = false;
            if (paid) {
                room.doorResumePending = false;
                room.recoveryPending = false;
            }
        } }
        public BlockPos failure() { synchronized (SealedRoomManager.this) { return room.scan == null ? null : room.scan.failure(); } }
        public BlockPos root() { return room.root; }
        public boolean contains(BlockPos pos) { synchronized (SealedRoomManager.this) { return !closed && room.contains(pos); } }
        public boolean sameRoom(Handle other) { return other != null && room == other.room; }
        public void requestRescan() { synchronized (SealedRoomManager.this) { if (!closed) room.invalidate(); } }
        /** Chunk lifecycle only: keep the verified scalar and root until re-registration. */
        public void suspendProvider() { synchronized (SealedRoomManager.this) {
            if (!closed) { room.retained = true; room.suspend(ChunkPos.asLong(room.root)); }
        } }
        @Override public void close() {
            synchronized (SealedRoomManager.this) {
                if (closed) return;
                closed = true;
                if (provider && --room.providers == 0) {
                    if (room.retained) return;
                    // Unregistering a provider is not a physical boundary change.
                    room.invalidate(false); room.clearIndex(); room.clearHistory(); room.forgetUnverifiedRoot(); rooms.remove(room);
                }
            }
        }
    }
}
