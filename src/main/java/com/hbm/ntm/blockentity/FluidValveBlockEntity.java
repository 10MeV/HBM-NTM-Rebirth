package com.hbm.ntm.blockentity;

import com.hbm.ntm.block.FluidValveBlock;
import com.hbm.ntm.block.HbmFluidNodeBlock;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class FluidValveBlockEntity extends FluidPipeBlockEntity {
    public FluidValveBlockEntity(BlockPos pos, BlockState state) {
        this(ModBlockEntities.FLUID_VALVE.get(), pos, state);
    }

    protected FluidValveBlockEntity(BlockEntityType<?> blockEntityType, BlockPos pos, BlockState state) {
        super(blockEntityType, pos, state);
    }

    @Override
    public boolean canActivateFluidNode() {
        // TileEntityFluidValve#shouldCreateNode gates conduction, not physical connections.
        return super.canActivateFluidNode() && isOpen();
    }

    public boolean isOpen() {
        BlockState state = getBlockState();
        return !state.hasProperty(FluidValveBlock.OPEN) || state.getValue(FluidValveBlock.OPEN);
    }

    @Override
    public void setBlockState(BlockState state) {
        boolean open = isOpen();
        super.setBlockState(state);
        // Other mods can set OPEN directly without calling FluidValveBlock#setOpen.
        if (open != isOpen() && !isRemoved() && getFluidType() != HbmFluids.NONE) {
            refreshFluidNode();
        }
    }

    public void onValveStateChanged() {
        if (level == null || level.isClientSide) {
            return;
        }
        if (getBlockState().getBlock() instanceof HbmFluidNodeBlock nodeBlock) {
            nodeBlock.updateFluidConnectionGraph(level, worldPosition);
        } else {
            refreshFluidNode();
        }
    }
}
