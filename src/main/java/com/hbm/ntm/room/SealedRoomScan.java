package com.hbm.ntm.room;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * The space fork's AtmosphereBlob six-neighbour, non-recursive flood fill,
 * separated from its gas effects and direct threaded world access. Each step
 * inspects at most its budget; incomplete/unloaded/oversize scans never seal.
 */
public final class SealedRoomScan {
    public interface View {
        /** Snapshot-backed views can pause before consuming an unavailable cell. */
        default boolean available(BlockPos pos) { return true; }
        boolean inBuildHeight(BlockPos pos);
        boolean loaded(BlockPos pos);
        RoomBoundaryPolicy.Cell cell(BlockPos pos);
    }

    private final BlockPos root;
    private final int radius;
    private final int maxNodes;
    private View view;
    private final LongArrayList pending = new LongArrayList();
    private final LongSet inspected = new LongOpenHashSet();
    private final LongSet members = new LongOpenHashSet();
    private final LongSet contaminants = new LongOpenHashSet();
    // Keep Direction.values() order exactly: stack order determines the first
    // failure position and when a budget slice completes.
    private static final Direction[] SEARCH_DIRECTIONS = Direction.values();
    private RoomStatus status = RoomStatus.SCANNING;
    private BlockPos failure;
    private int volume;

    public SealedRoomScan(BlockPos root, int radius, int maxNodes, View view) {
        if (radius < 1 || maxNodes < 1) throw new IllegalArgumentException("Positive room limits required");
        this.root = root.immutable();
        this.radius = radius;
        this.maxNodes = maxNodes;
        this.view = view;
        enqueue(root.asLong());
    }

    private void enqueue(long pos) {
        if (inspected.add(pos)) pending.add(pos);
    }

    public int step(int budget) {
        int used = 0;
        while (status == RoomStatus.SCANNING && !pending.isEmpty() && used < budget) {
            BlockPos pos = BlockPos.of(pending.getLong(pending.size() - 1));
            if (!view.available(pos)) break;
            pending.removeLong(pending.size() - 1);
            used++;
            if (!view.inBuildHeight(pos)) { fail(RoomStatus.OPEN, pos); break; }
            if (!view.loaded(pos)) { fail(RoomStatus.UNLOADED, pos); break; }
            RoomBoundaryPolicy.Cell cell = view.cell(pos);
            if (cell.sealed()) {
                if (pos.equals(root)) fail(RoomStatus.OPEN, pos);
                continue;
            }
            if (pos.distSqr(root) > (double) radius * radius) { fail(RoomStatus.OPEN, pos); break; }
            if (members.size() >= maxNodes) { fail(RoomStatus.TOO_LARGE, pos); break; }
            members.add(pos.asLong());
            if (cell.contaminating()) contaminants.add(pos.asLong());
            if (cell.airVolume()) volume++;
            for (Direction direction : SEARCH_DIRECTIONS) {
                enqueue(BlockPos.asLong(pos.getX() + direction.getStepX(), pos.getY() + direction.getStepY(),
                        pos.getZ() + direction.getStepZ()));
            }
        }
        if (status == RoomStatus.SCANNING && pending.isEmpty()) status = RoomStatus.SEALED;
        return used;
    }

    private void fail(RoomStatus status, BlockPos pos) {
        this.status = status;
        failure = pos.immutable();
        pending.clear();
    }

    public RoomStatus status() { return status; }
    public BlockPos failure() { return failure; }
    public int volume() { return volume; }
    public LongSet contaminatingMembers() { return it.unimi.dsi.fastutil.longs.LongSets.unmodifiable(contaminants); }
    void updateContaminant(BlockPos pos, boolean value) {
        if (!members.contains(pos.asLong())) return;
        if (value) contaminants.add(pos.asLong()); else contaminants.remove(pos.asLong());
    }
    public boolean contains(BlockPos pos) { return status == RoomStatus.SEALED && members.contains(pos.asLong()); }
    public boolean inspected(BlockPos pos) { return inspected.contains(pos.asLong()); }

    void releaseView() {
        if (status == RoomStatus.SCANNING) throw new IllegalStateException("Active scan needs its view");
        view = null;
    }

    /** Prefetch only tiles on the actual DFS frontier; never changes stack order. */
    LongArrayList missingTiles(int limit) {
        LongArrayList result = new LongArrayList();
        LongSet unique = new LongOpenHashSet();
        for (int i = pending.size() - 1; i >= 0 && result.size() < limit; i--) {
            BlockPos pos = BlockPos.of(pending.getLong(i));
            if (!view.available(pos)) {
                long tile = SealedRoomWork.tile(pos);
                if (unique.add(tile)) result.add(tile);
            }
        }
        // A one-tile halo reduces server/worker round trips in long DFS runs.
        // It is only prefetch: the search still pauses at its exact stack top.
        int frontier = result.size();
        for (int i = 0; i < frontier && result.size() < limit; i++) {
            BlockPos tile = BlockPos.of(result.getLong(i));
            for (Direction direction : SEARCH_DIRECTIONS) {
                BlockPos neighbour = tile.relative(direction);
                long key = neighbour.asLong();
                if (result.size() < limit && !unique.contains(key)
                        && !view.available(new BlockPos(neighbour.getX() << 2, neighbour.getY() << 2, neighbour.getZ() << 2))) {
                    unique.add(key);
                    result.add(key);
                }
            }
        }
        return result;
    }
}
