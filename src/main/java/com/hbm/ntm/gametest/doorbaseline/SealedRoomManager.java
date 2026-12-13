package com.hbm.ntm.gametest.doorbaseline;

import com.hbm.ntm.room.*;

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

/** Server-authoritative shared topology, with chunk-indexed invalidation. */
public final class SealedRoomManager {
    // AtmosphereBlob's legacy radius. Additional limits bound modern tick cost.
    public static final int DEFAULT_RADIUS = 256;
    public static final int DEFAULT_MAX_NODES = 262_144;
    private static final int TICK_BUDGET = 4096;
    private static final int SLICE_BUDGET = 256;
    private static final Map<ServerLevel, SealedRoomManager> LEVELS = new IdentityHashMap<>();
    private final ServerLevel level;
    private final List<Room> rooms = new ArrayList<>();
    private final Long2ObjectMap<Set<Room>> byChunk = new Long2ObjectOpenHashMap<>();
    private int nextRoom;
    private boolean unloaded;

    private SealedRoomManager(ServerLevel level) { this.level = level; }

    public static synchronized SealedRoomManager get(ServerLevel level) {
        return LEVELS.computeIfAbsent(level, SealedRoomManager::new);
    }

    public static synchronized void unload(ServerLevel level) {
        SealedRoomManager manager = LEVELS.remove(level);
        if (manager != null) synchronized (manager) {
            manager.unloaded = true;
            for (Room room : manager.rooms) room.invalidate();
            manager.rooms.clear();
            manager.byChunk.clear();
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
            if (manager != null) manager.invalidate(pos);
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

    public static synchronized void invalidateAll() {
        for (SealedRoomManager manager : LEVELS.values()) {
            synchronized (manager) {
                for (Room room : manager.rooms) room.invalidate();
            }
        }
    }

    public synchronized Handle register(BlockPos root, RoomBoundaryPolicy policy) {
        if (unloaded) throw new IllegalStateException("Room manager has been unloaded");
        // Identical roots share work. Separate roots must be able to split when
        // a partition is installed or another provider is removed.
        for (Room room : rooms) {
            if (room.policy == policy && room.root.equals(root)) return new Handle(room);
        }
        Room room = new Room(root.immutable(), policy);
        rooms.add(room);
        return new Handle(room);
    }

    public synchronized List<Handle> at(BlockPos pos, RoomBoundaryPolicy policy) {
        List<Handle> result = new ArrayList<>();
        for (Room room : byChunk.getOrDefault(ChunkPos.asLong(pos), Set.of())) {
            if (room.policy == policy && room.contains(pos)) result.add(new Handle(room, false));
        }
        return List.copyOf(result);
    }

    /** Boolean query over live matching roots, without allocating snapshot handles.
     * The predicate must only observe roots; callers needing a list retain at(). */
    public synchronized boolean anyAt(BlockPos pos, RoomBoundaryPolicy policy, BiPredicate<ServerLevel, BlockPos> predicate) {
        for (Room room : byChunk.getOrDefault(ChunkPos.asLong(pos), Set.of())) {
            if (room.policy == policy && room.contains(pos) && predicate.test(level, room.root)) return true;
        }
        return false;
    }

    private synchronized void invalidate(BlockPos pos) {
        // invalidate() only changes status/revision; it never mutates this set.
        for (Room room : byChunk.getOrDefault(ChunkPos.asLong(pos), Set.of())) {
            if (room.affected(pos)) room.invalidate();
        }
    }

    private synchronized void invalidate(BlockPos pos, net.minecraft.world.level.block.state.BlockState oldState,
            net.minecraft.world.level.block.state.BlockState nextState) {
        for (Room room : byChunk.getOrDefault(ChunkPos.asLong(pos), Set.of())) {
            if (!room.affected(pos)) continue;
            // Ordinary machine animations and powered lamps change state without
            // changing cleanroom topology or its effective air volume.
            if (room.policy == CleanroomBoundary.INSTANCE && oldState.getBlock() == nextState.getBlock()
                    && !oldState.is(CleanroomBoundary.WALLS) && RoomDoors.core(level, pos) == null) {
                if (!oldState.is(CleanroomBoundary.SEALED_CONNECTIONS)
                        || net.minecraft.world.level.block.Block.isShapeFullBlock(oldState.getCollisionShape(level, pos))
                        == net.minecraft.world.level.block.Block.isShapeFullBlock(nextState.getCollisionShape(level, pos))) continue;
            }
            room.invalidate();
        }
    }

    public synchronized void tick() {
        if (!level.getServer().isSameThread()) throw new IllegalStateException("Room snapshots require the server thread");
        if (unloaded) return;
        int budget = TICK_BUDGET;
        int idle = 0;
        while (!rooms.isEmpty() && budget > 0 && idle < rooms.size()) {
            if (nextRoom >= rooms.size()) nextRoom = 0;
            Room room = rooms.get(nextRoom++);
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
        final LongSet dependencies = new LongOpenHashSet();
        final Long2ObjectMap<LongSet> dependencySources = new Long2ObjectOpenHashMap<>();
        final LongSet capturedTiles = new LongOpenHashSet();
        SealedRoomScan scan;
        SealedRoomWork work;
        FutureTask<LongArrayList> task;
        LongArrayList requested = new LongArrayList();
        long workRevision;
        RoomStatus status = RoomStatus.INVALIDATED;
        long revision;
        int providers;

        Room(BlockPos root, RoomBoundaryPolicy policy) { this.root = root; this.policy = policy; }
        boolean contains(BlockPos pos) { return status == RoomStatus.SEALED && scan.contains(pos); }
        void invalidate() {
            status = RoomStatus.INVALIDATED;
            revision++;
            if (work != null) work.cancelled = true;
            SealedRoomWorkers.cancel(task);
            task = null;
            work = null;
            requested.clear();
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
            requested.add(SealedRoomWork.tile(root));
            status = RoomStatus.SCANNING;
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
            watch(new BlockPos(tile.getX() << 2, tile.getY() << 2, tile.getZ() << 2));
            boolean loaded = level.getChunkSource().hasChunk(tile.getX() >> 2, tile.getZ() >> 2);
            for (int x = 0; x < 4; x++) for (int y = 0; y < 4; y++) for (int z = 0; z < 4; z++) {
                BlockPos pos = new BlockPos((tile.getX() << 2) + x, (tile.getY() << 2) + y, (tile.getZ() << 2) + z);
                if (!loaded || level.isOutsideBuildHeight(pos)) continue;
                var cellState = level.getBlockState(pos);
                if (policy == CleanroomBoundary.INSTANCE && cellState.isAir()) {
                    values[SealedRoomWork.index(pos)] = SealedRoomWork.AIR;
                    continue;
                }
                BlockPos door = cellState.hasBlockEntity() || cellState.getBlock() instanceof com.hbm.ntm.block.LegacyModDoorBlock
                        ? RoomDoors.core(level, pos) : null;
                if (door != null) {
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
                RoomBoundaryPolicy.Cell cell = policy.classify(level, pos, cellState);
                values[SealedRoomWork.index(pos)] = cell.sealed() ? SealedRoomWork.WALL
                        : cell.airVolume() ? SealedRoomWork.AIR : SealedRoomWork.INTERIOR;
                if (work != capturing || capturing.cancelled) return;
            }
            capturing.supply(key, values);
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
        public int volume() { synchronized (SealedRoomManager.this) { return status() == RoomStatus.SEALED ? room.scan.volume() : 0; } }
        public BlockPos failure() { synchronized (SealedRoomManager.this) { return room.scan == null ? null : room.scan.failure(); } }
        public BlockPos root() { return room.root; }
        public boolean contains(BlockPos pos) { synchronized (SealedRoomManager.this) { return !closed && room.contains(pos); } }
        public boolean sameRoom(Handle other) { return other != null && room == other.room; }
        public void requestRescan() { synchronized (SealedRoomManager.this) { if (!closed) room.invalidate(); } }
        @Override public void close() {
            synchronized (SealedRoomManager.this) {
                if (closed) return;
                closed = true;
                if (provider && --room.providers == 0) { room.invalidate(); room.clearIndex(); rooms.remove(room); }
            }
        }
    }
}
