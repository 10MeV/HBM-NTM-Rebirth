package com.hbm.ntm.gametest;

import com.hbm.ntm.room.*;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.function.BiPredicate;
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
public final class CleanroomAsyncManagerBaseline {
    // AtmosphereBlob's legacy radius. Additional limits bound modern tick cost.
    public static final int DEFAULT_RADIUS = 256;
    public static final int DEFAULT_MAX_NODES = 262_144;
    private static final int TICK_BUDGET = 4096;
    private static final int SLICE_BUDGET = 256;
    private static final Map<ServerLevel, CleanroomAsyncManagerBaseline> LEVELS = new IdentityHashMap<>();
    private final ServerLevel level;
    private final List<Room> rooms = new ArrayList<>();
    private final Long2ObjectMap<Set<Room>> byChunk = new Long2ObjectOpenHashMap<>();
    private int nextRoom;

    private CleanroomAsyncManagerBaseline(ServerLevel level) { this.level = level; }

    public static synchronized CleanroomAsyncManagerBaseline get(ServerLevel level) {
        return LEVELS.computeIfAbsent(level, CleanroomAsyncManagerBaseline::new);
    }

    public static synchronized void unload(ServerLevel level) {
        CleanroomAsyncManagerBaseline manager = LEVELS.remove(level);
        if (manager != null) synchronized (manager) {
            for (Room room : manager.rooms) room.invalidate();
            manager.rooms.clear();
            manager.byChunk.clear();
        }
    }

    /** Coremod entry point; it does not load chunks or create managers. */
    public static synchronized void blockChanging(LevelChunk chunk, BlockPos pos, net.minecraft.world.level.block.state.BlockState nextState) {
        if (chunk.getLevel() instanceof ServerLevel server) {
            CleanroomAsyncManagerBaseline manager = LEVELS.get(server);
            if (manager == null || manager.byChunk.isEmpty()) return;
            var oldState = chunk.getBlockState(pos);
            if (oldState != nextState) manager.invalidate(pos, oldState, nextState);
        }
    }

    public static synchronized void boundaryChanged(Level level, BlockPos pos) {
        if (level instanceof ServerLevel server) {
            CleanroomAsyncManagerBaseline manager = LEVELS.get(server);
            // Scans index the core as a dependency when they encounter any
            // door dummy; unrelated rooms in the same chunk stay untouched.
            if (manager != null) manager.invalidate(pos);
        }
    }

    public static synchronized void chunkChanged(ServerLevel level, ChunkPos chunk) {
        CleanroomAsyncManagerBaseline manager = LEVELS.get(level);
        if (manager != null) {
            synchronized (manager) {
                for (Room room : manager.byChunk.getOrDefault(chunk.toLong(), Set.of())) room.invalidate();
            }
        }
    }

    public static synchronized void invalidateAll() {
        for (CleanroomAsyncManagerBaseline manager : LEVELS.values()) {
            synchronized (manager) {
                for (Room room : manager.rooms) room.invalidate();
            }
        }
    }

    public synchronized Handle register(BlockPos root, RoomBoundaryPolicy policy) {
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
            if (room.scan == null || room.scan.inspected(pos) || room.dependencies.contains(pos.asLong())) room.invalidate();
        }
    }

    private synchronized void invalidate(BlockPos pos, net.minecraft.world.level.block.state.BlockState oldState,
            net.minecraft.world.level.block.state.BlockState nextState) {
        for (Room room : byChunk.getOrDefault(ChunkPos.asLong(pos), Set.of())) {
            if (room.scan != null && !room.scan.inspected(pos) && !room.dependencies.contains(pos.asLong())) continue;
            // Ordinary machine animations and powered lamps change state without
            // changing cleanroom topology or its effective air volume.
            if (room.policy == CleanroomBoundary.INSTANCE && oldState.getBlock() == nextState.getBlock()
                    && !oldState.is(CleanroomBoundary.WALLS) && RoomDoors.core(level, pos) == null) continue;
            room.invalidate();
        }
    }

    public synchronized void tick() {
        int budget = TICK_BUDGET;
        int idle = 0;
        while (!rooms.isEmpty() && budget > 0 && idle < rooms.size()) {
            if (nextRoom >= rooms.size()) nextRoom = 0;
            Room room = rooms.get(nextRoom++);
            if (room.status == RoomStatus.INVALIDATED) room.start();
            if (room.status != RoomStatus.SCANNING) { idle++; continue; }
            idle = 0;
            budget -= room.scan.step(Math.min(SLICE_BUDGET, budget));
            room.status = room.scan.status();
        }
    }

    private final class Room {
        final BlockPos root;
        final RoomBoundaryPolicy policy;
        final LongSet chunks = new LongOpenHashSet();
        final LongSet dependencies = new LongOpenHashSet();
        CleanroomAsyncScanBaseline scan;
        RoomStatus status = RoomStatus.INVALIDATED;
        long revision;
        int providers;

        Room(BlockPos root, RoomBoundaryPolicy policy) { this.root = root; this.policy = policy; }
        boolean contains(BlockPos pos) { return status == RoomStatus.SEALED && scan.contains(pos); }
        void invalidate() { status = RoomStatus.INVALIDATED; revision++; }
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
        }
        void start() {
            clearIndex();
            scan = new CleanroomAsyncScanBaseline(root, DEFAULT_RADIUS, DEFAULT_MAX_NODES, new CleanroomAsyncScanBaseline.View() {
                public boolean inBuildHeight(BlockPos pos) { return !level.isOutsideBuildHeight(pos); }
                public boolean loaded(BlockPos pos) {
                    watch(pos);
                    return level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4);
                }
                public RoomBoundaryPolicy.Cell cell(BlockPos pos) {
                    BlockPos door = RoomDoors.core(level, pos);
                    if (door != null) {
                        watch(door);
                        dependencies.add(door.asLong());
                        if (level.hasChunkAt(door) && level.getBlockState(door).getBlock() instanceof com.hbm.ntm.block.GenericDoorBlock block) {
                            // A closed core alone is insufficient: a command or
                            // unloaded structural cell may have broken the door.
                            var state = level.getBlockState(door);
                            var layout = block.getMultiblockLayout(state, level, door);
                            if (layout != null) for (BlockPos offset : layout.offsets()) {
                                BlockPos cell = door.offset(offset);
                                watch(cell);
                                dependencies.add(cell.asLong());
                            }
                        }
                    }
                    return policy.classify(level, pos, level.getBlockState(pos));
                }
            });
            status = RoomStatus.SCANNING;
        }
    }

    public final class Handle implements AutoCloseable {
        private final Room room;
        private final boolean provider;
        private boolean closed;
        private Handle(Room room) { this(room, true); }
        private Handle(Room room, boolean provider) { this.room = room; this.provider = provider; if (provider) room.providers++; }
        public RoomStatus status() { synchronized (CleanroomAsyncManagerBaseline.this) { return closed ? RoomStatus.INVALIDATED : room.status; } }
        public long revision() { synchronized (CleanroomAsyncManagerBaseline.this) { return room.revision; } }
        public int volume() { synchronized (CleanroomAsyncManagerBaseline.this) { return status() == RoomStatus.SEALED ? room.scan.volume() : 0; } }
        public BlockPos failure() { synchronized (CleanroomAsyncManagerBaseline.this) { return room.scan == null ? null : room.scan.failure(); } }
        public BlockPos root() { return room.root; }
        public boolean contains(BlockPos pos) { synchronized (CleanroomAsyncManagerBaseline.this) { return !closed && room.contains(pos); } }
        public boolean sameRoom(Handle other) { return other != null && room == other.room; }
        public void requestRescan() { synchronized (CleanroomAsyncManagerBaseline.this) { if (!closed) room.invalidate(); } }
        @Override public void close() {
            synchronized (CleanroomAsyncManagerBaseline.this) {
                if (closed) return;
                closed = true;
                if (provider && --room.providers == 0) { room.invalidate(); room.clearIndex(); rooms.remove(room); }
            }
        }
    }
}
