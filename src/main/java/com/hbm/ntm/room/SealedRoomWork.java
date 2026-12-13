package com.hbm.ntm.room;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.core.BlockPos;

/** Ownership transfers through Future completion/submission. No world or manager references. */
final class SealedRoomWork {
    static final int TILE_SIDE = 4;
    static final int TILE_CELLS = 64;
    static final byte UNLOADED = 0, WALL = 1, AIR = 2, INTERIOR = 3, CONTAMINATING = 4;
    private static final int SEARCH_BUDGET = 8192;
    private static final int PREFETCH_TILES = 16;
    private static final int CACHED_TILES = 1024;
    final Long2ObjectLinkedOpenHashMap<byte[]> tiles = new Long2ObjectLinkedOpenHashMap<>();
    final SealedRoomScan scan;
    final LongOpenHashSet visitedChunks = new LongOpenHashSet();
    volatile boolean cancelled;

    SealedRoomWork(BlockPos root, int minY, int maxY) {
        this(root, minY, maxY, SealedRoomManager.DEFAULT_RADIUS, SealedRoomManager.DEFAULT_MAX_NODES);
    }

    SealedRoomWork(BlockPos root, int minY, int maxY, int radius, int maxNodes) {
        scan = new SealedRoomScan(root, radius, maxNodes,
                new SealedRoomScan.View() {
                    public boolean available(BlockPos pos) {
                        return !cancelled && (!inBuildHeight(pos) || tiles.containsKey(tile(pos)));
                    }
                    public boolean inBuildHeight(BlockPos pos) { return pos.getY() >= minY && pos.getY() < maxY; }
                    public boolean loaded(BlockPos pos) {
                        visitedChunks.add(ChunkPos.asLong(pos));
                        return value(pos) != UNLOADED;
                    }
                    public RoomBoundaryPolicy.Cell cell(BlockPos pos) {
                        return switch (value(pos)) {
                            case WALL -> RoomBoundaryPolicy.Cell.WALL;
                            case AIR -> RoomBoundaryPolicy.Cell.AIR;
                            case CONTAMINATING -> RoomBoundaryPolicy.Cell.CONTAMINATING;
                            default -> RoomBoundaryPolicy.Cell.INTERIOR;
                        };
                    }
                    private byte value(BlockPos pos) { return tiles.getAndMoveToLast(tile(pos))[index(pos)]; }
                });
    }

    LongArrayList advance() {
        if (cancelled) return new LongArrayList();
        scan.step(SEARCH_BUDGET);
        return cancelled || scan.status() != RoomStatus.SCANNING ? new LongArrayList() : scan.missingTiles(PREFETCH_TILES);
    }

    void supply(long key, byte[] values) {
        tiles.putAndMoveToLast(key, values);
        if (tiles.size() > CACHED_TILES) tiles.removeFirst();
    }

    static long tile(BlockPos pos) { return BlockPos.asLong(pos.getX() >> 2, pos.getY() >> 2, pos.getZ() >> 2); }
    static int index(BlockPos pos) { return (pos.getX() & 3) << 4 | (pos.getY() & 3) << 2 | pos.getZ() & 3; }
}
