package com.hbm.ntm.block;

import com.hbm.ntm.util.HbmRegistryUtil;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.redstone.NeighborUpdater;
import net.minecraftforge.event.ForgeEventFactory;
import org.jetbrains.annotations.Nullable;

/** Connection refreshes must not reopen a chunk while its machines are detaching. */
public final class NetworkBlockUpdates {
    private static final Direction[] SIGNAL_ORDER = Direction.values();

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

    /** Preserve the usual Forge notification and vanilla order, excluding missing neighbours. */
    public static void notifyLoadedNeighbors(Level level, BlockPos pos, BlockState state) {
        if (level.isClientSide || flags(level, pos) == Block.UPDATE_ALL) {
            level.updateNeighborsAt(pos, state.getBlock());
            return;
        }
        EnumSet<Direction> sides = EnumSet.noneOf(Direction.class);
        for (Direction side : NeighborUpdater.UPDATE_ORDER) {
            if (HbmRegistryUtil.isBlockLoaded(level, pos.relative(side))) sides.add(side);
        }
        if (ForgeEventFactory.onNeighborNotify(level, pos, state, sides, false).isCanceled()) return;
        for (Direction side : NeighborUpdater.UPDATE_ORDER) {
            if (sides.contains(side)) level.neighborChanged(pos.relative(side), state.getBlock(), pos);
        }
    }

    private static boolean signalAreaLoaded(Level level, BlockPos pos) {
        int x = pos.getX(), z = pos.getZ();
        int localX = x & 15, localZ = z & 15;
        return level.isClientSide || (localX >= 2 && localX < 14 && localZ >= 2 && localZ < 14)
                || level.hasChunksAt(x - 2, z - 2, x + 2, z + 2);
    }

    /** Preserve BlockEntity#setChanged for fluid inventory, type, paint and gauge updates. */
    public static void markChanged(BlockEntity tile) {
        Level level = tile.getLevel();
        if (level == null) return;
        BlockPos pos = tile.getBlockPos();
        level.blockEntityChanged(pos);
        BlockState state = tile.getBlockState();
        if (!state.isAir()) updateOutputSignal(level, pos, state.getBlock());
    }

    /** Forge Level#updateNeighbourForOutputSignal checks only the first block for chunk residency. */
    public static void updateOutputSignal(Level level, BlockPos pos, Block block) {
        if (!(level instanceof ServerLevel server) || !server.getServer().isSameThread()) {
            level.updateNeighbourForOutputSignal(pos, block);
            return;
        }
        // Keep the current chunk local to this notification. A tank can change
        // several times per tick and all six neighbours usually share it.
        LevelChunk home = server.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (home == null) return;
        for (Direction side : SIGNAL_ORDER) {
            BlockPos neighbor = pos.relative(side);
            BlockState state = signalState(server, home, neighbor);
            if (state == null) continue;
            state.onNeighborChange(level, neighbor, pos);
            if (!state.isRedstoneConductor(level, neighbor)) continue;
            BlockPos behind = neighbor.relative(side);
            BlockState other = signalState(server, home, behind);
            if (other != null && other.getWeakChanges(level, behind)) {
                level.neighborChanged(other, behind, block, pos, false);
            }
        }
    }

    @Nullable
    private static BlockState signalState(ServerLevel level, LevelChunk home, BlockPos pos) {
        if (level.isOutsideBuildHeight(pos)) return null;
        int x = pos.getX() >> 4, z = pos.getZ() >> 4;
        LevelChunk chunk = home.getPos().x == x && home.getPos().z == z
                ? home : level.getChunkSource().getChunkNow(x, z);
        return chunk == null ? null : chunk.getBlockState(pos);
    }

    public static boolean hasNeighborSignal(Level level, BlockPos pos) {
        if (signalAreaLoaded(level, pos)) {
            return level.hasNeighborSignal(pos);
        }
        // Forge SignalGetter also checks direct power one block behind a conductor.
        for (Direction side : SIGNAL_ORDER) {
            var neighbor = pos.relative(side);
            if (!HbmRegistryUtil.isBlockLoaded(level, neighbor)) continue;
            var state = level.getBlockState(neighbor);
            if (state.getSignal(level, neighbor, side) > 0) return true;
            if (!state.shouldCheckWeakPower(level, neighbor, side)) continue;
            for (Direction face : SIGNAL_ORDER) {
                var input = neighbor.relative(face);
                if (HbmRegistryUtil.isBlockLoaded(level, input) && level.getDirectSignal(input, face) > 0) return true;
            }
        }
        return false;
    }
}
