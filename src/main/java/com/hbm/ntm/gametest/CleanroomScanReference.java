package com.hbm.ntm.gametest;

import com.hbm.ntm.room.RoomStatus;
import com.hbm.ntm.room.RoomBoundaryPolicy;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * Frozen 2026-12-10 pre-optimization oracle; never runs in production.
 * The space fork's AtmosphereBlob six-neighbour, non-recursive flood fill,
 * separated from its gas effects and direct threaded world access. Each step
 * inspects at most its budget; incomplete/unloaded/oversize scans never seal.
 */
final class CleanroomScanReference {
    public interface View {
        boolean inBuildHeight(BlockPos pos);
        boolean loaded(BlockPos pos);
        RoomBoundaryPolicy.Cell cell(BlockPos pos);
    }

    private final BlockPos root;
    private final int radius;
    private final int maxNodes;
    private final View view;
    private final LongArrayList pending = new LongArrayList();
    private final LongSet inspected = new LongOpenHashSet();
    private final LongSet members = new LongOpenHashSet();
    private RoomStatus status = RoomStatus.SCANNING;
    private BlockPos failure;
    private int volume;

    public CleanroomScanReference(BlockPos root, int radius, int maxNodes, View view) {
        if (radius < 1 || maxNodes < 1) throw new IllegalArgumentException("Positive room limits required");
        this.root = root.immutable();
        this.radius = radius;
        this.maxNodes = maxNodes;
        this.view = view;
        enqueue(root);
    }

    private void enqueue(BlockPos pos) {
        if (inspected.add(pos.asLong())) pending.add(pos.asLong());
    }

    public int step(int budget) {
        int used = 0;
        while (status == RoomStatus.SCANNING && !pending.isEmpty() && used < budget) {
            BlockPos pos = BlockPos.of(pending.removeLong(pending.size() - 1));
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
            if (cell.airVolume()) volume++;
            for (Direction direction : Direction.values()) enqueue(pos.relative(direction));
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
    public boolean contains(BlockPos pos) { return status == RoomStatus.SEALED && members.contains(pos.asLong()); }
    public boolean inspected(BlockPos pos) { return inspected.contains(pos.asLong()); }
}
