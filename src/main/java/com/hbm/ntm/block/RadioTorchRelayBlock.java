package com.hbm.ntm.block;

import com.hbm.ntm.blockentity.RadioTorchRelayBlockEntity;
import com.hbm.ntm.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class RadioTorchRelayBlock extends RadioTorchBlock {
    public RadioTorchRelayBlock(Properties properties) { super(properties); }

    @Override public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        BlockPos attached = pos.relative(facing.getOpposite());
        BlockState support = level.getBlockState(attached);
        return support.isFaceSturdy(level, attached, facing) || support.isSolidRender(level, attached);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RadioTorchRelayBlockEntity(pos, state);
    }

    @Nullable @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, ModBlockEntities.RADIO_TORCH_RELAY.get(),
                RadioTorchRelayBlockEntity::serverTick);
    }
}
