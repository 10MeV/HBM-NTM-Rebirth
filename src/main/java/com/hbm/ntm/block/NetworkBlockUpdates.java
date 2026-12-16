package com.hbm.ntm.block;

import com.hbm.ntm.util.HbmRegistryUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** Connection refreshes must not reopen a chunk while its machines are detaching. */
final class NetworkBlockUpdates {
    private NetworkBlockUpdates() {}

    static int flags(Level level, BlockPos pos) {
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            if (!HbmRegistryUtil.isBlockLoaded(level, pos.relative(direction))) {
                // Vanilla neighbour and shape notifications both cross chunk boundaries.
                // The cable/duct graph explicitly refreshes the remaining loaded neighbours.
                return Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
            }
        }
        return Block.UPDATE_ALL;
    }

    static boolean hasNeighborSignal(Level level, BlockPos pos) {
        int x = pos.getX(), z = pos.getZ();
        if (level.isClientSide || level.hasChunksAt(x - 2, z - 2, x + 2, z + 2)) {
            return level.hasNeighborSignal(pos);
        }
        // Forge SignalGetter also checks direct power one block behind a conductor.
        for (Direction side : Direction.values()) {
            var neighbor = pos.relative(side);
            if (!HbmRegistryUtil.isBlockLoaded(level, neighbor)) continue;
            var state = level.getBlockState(neighbor);
            if (state.getSignal(level, neighbor, side) > 0) return true;
            if (!state.shouldCheckWeakPower(level, neighbor, side)) continue;
            for (Direction face : Direction.values()) {
                var input = neighbor.relative(face);
                if (HbmRegistryUtil.isBlockLoaded(level, input) && level.getDirectSignal(input, face) > 0) return true;
            }
        }
        return false;
    }
}
