package com.hbm.ntm.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Legacy BlockDecoCT: steel and rusty steel share a connection family. */
public final class LegacyDecoCtBlock extends Block {
    private final String connectionFamily;

    public LegacyDecoCtBlock(Properties properties, String connectionFamily) {
        super(properties);
        this.connectionFamily = connectionFamily;
    }

    public boolean connectsTo(BlockState other) {
        return other.getBlock() instanceof LegacyDecoCtBlock deco
                && connectionFamily.equals(deco.connectionFamily);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
        super.onPlace(state, level, pos, oldState, moved);
        if (!state.is(oldState.getBlock())) refresh(level, pos);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        super.onRemove(state, level, pos, newState, moved);
        if (!state.is(newState.getBlock())) refresh(level, pos);
    }

    private static void refresh(Level level, BlockPos center) {
        if (!level.isClientSide) return;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, -1, -1), center.offset(1, 1, 1))) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof LegacyDecoCtBlock) {
                level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS | Block.UPDATE_IMMEDIATE);
            }
        }
    }
}
