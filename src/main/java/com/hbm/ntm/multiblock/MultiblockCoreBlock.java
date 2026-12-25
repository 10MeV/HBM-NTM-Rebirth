package com.hbm.ntm.multiblock;

import com.hbm.ntm.blockentity.MultiblockDummyBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Marker for blocks that own dummy blocks placed by {@link MultiblockHelper}.
 */
public interface MultiblockCoreBlock {
    /** A cell-specific port needs the queried position, which the core block's getSignal would lose. */
    interface RedstonePorts {
        boolean canConnectAt(BlockState state, BlockPos offset, Direction side);

        int signalAt(BlockState state, BlockGetter level, BlockPos corePos, BlockPos offset, Direction side);
    }

    /** Only owners whose legacy blocks scheduled individual cells opt in. Ordinary dummies never tick. */
    interface ScheduledCells {
        void onCellPlaced(ServerLevel level, BlockPos pos);

        void tickCell(ServerLevel level, BlockPos pos, RandomSource random);
    }

    /** Native carrier for a cell; shared placement and repair must use the same source contract. */
    default BlockState getMultiblockDummyState(BlockState coreState, BlockPos offset) {
        return com.hbm.ntm.registry.ModBlocks.DUMMY_BLOCK.get().defaultBlockState();
    }

    /** Opt-in native-cell neighbour behaviour, as on a legacy BlockDummyable subclass. */
    default void onMultiblockDummyNeighborChanged(BlockState state, Level level, BlockPos corePos,
            BlockPos dummyPos, net.minecraft.world.level.block.Block changedBlock, BlockPos fromPos, boolean moving) {
    }

    default boolean isMultiblockDummyPathfindable(BlockState state, BlockGetter level, BlockPos corePos,
            BlockPos dummyPos, net.minecraft.world.level.pathfinder.PathComputationType type) {
        return false;
    }

    @Nullable
    default LegacyMultiblockLayout getMultiblockLayout(BlockState state, BlockGetter level, BlockPos corePos) {
        return null;
    }

    default boolean ownsMultiblockDummy(BlockState state, BlockGetter level, BlockPos corePos, BlockPos dummyPos) {
        if (!(level.getBlockEntity(dummyPos) instanceof MultiblockDummyBlockEntity dummy)
                || !corePos.equals(dummy.getCorePos())) {
            return false;
        }
        LegacyMultiblockLayout layout = getMultiblockLayout(state, level, corePos);
        if (layout != null) {
            return layout.containsOffset(dummyPos.subtract(corePos));
        }
        return true;
    }

    default VoxelShape getMultiblockShape(BlockState state, BlockGetter level, BlockPos corePos, CollisionContext context) {
        return Shapes.block();
    }

    default VoxelShape getMultiblockCollisionShape(BlockState state, BlockGetter level, BlockPos corePos,
            CollisionContext context) {
        return getMultiblockShape(state, level, corePos, context);
    }

    default VoxelShape getMultiblockDummyShape(BlockState state, BlockGetter level, BlockPos corePos,
            BlockPos dummyPos, CollisionContext context) {
        VoxelShape translated = getMultiblockShape(state, level, corePos, context).move(
                corePos.getX() - dummyPos.getX(),
                corePos.getY() - dummyPos.getY(),
                corePos.getZ() - dummyPos.getZ());
        return Shapes.joinUnoptimized(translated, Shapes.block(), net.minecraft.world.phys.shapes.BooleanOp.AND).optimize();
    }

    default VoxelShape getMultiblockDummyCollisionShape(BlockState state, BlockGetter level, BlockPos corePos,
            BlockPos dummyPos, CollisionContext context) {
        VoxelShape translated = getMultiblockCollisionShape(state, level, corePos, context).move(
                corePos.getX() - dummyPos.getX(),
                corePos.getY() - dummyPos.getY(),
                corePos.getZ() - dummyPos.getZ());
        return Shapes.joinUnoptimized(translated, Shapes.block(), net.minecraft.world.phys.shapes.BooleanOp.AND).optimize();
    }

    default boolean usesForwardedDummyShape(BlockState state, BlockGetter level, BlockPos corePos) {
        return false;
    }

    default boolean usesForwardedDummyCollisionShape(BlockState state, BlockGetter level, BlockPos corePos) {
        return false;
    }

    default boolean usesLocalDummyShape(BlockState state, BlockGetter level, BlockPos corePos) {
        return usesForwardedDummyShape(state, level, corePos);
    }

    default boolean usesLocalDummyCollisionShape(BlockState state, BlockGetter level, BlockPos corePos) {
        return usesForwardedDummyCollisionShape(state, level, corePos);
    }

    default boolean usesMultiblockHighlightShape(BlockState state, BlockGetter level, BlockPos corePos) {
        return false;
    }

    default boolean requiresCompleteOperationalLayout(BlockState state, BlockGetter level, BlockPos corePos) {
        return false;
    }

    default boolean usesMultiblockDummySupportShapeOverride(BlockState state, BlockGetter level, BlockPos corePos) {
        return false;
    }

    default VoxelShape getMultiblockDummySupportShape(BlockState state, BlockGetter level, BlockPos corePos,
            BlockPos dummyPos) {
        return Shapes.block();
    }

    default BlockState multiblockParticleState(BlockState state, BlockGetter level, BlockPos corePos) {
        return MultiblockHelper.steelParticleState();
    }

    /**
     * Invoked immediately before a destroyed dummy removes its core.  Return
     * {@code true} when the hook has deliberately replaced the core and the
     * generic dummy path must leave that replacement intact.
     */
    default boolean beforeMultiblockDummyDestroysCore(Level level, BlockPos corePos, BlockState coreState,
            BlockPos dummyPos, boolean drop) {
        return false;
    }
}
