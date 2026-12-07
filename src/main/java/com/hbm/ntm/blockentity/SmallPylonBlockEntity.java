package com.hbm.ntm.blockentity;

import com.hbm.ntm.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class SmallPylonBlockEntity extends HbmLegacyPylonBlockEntity {
    public SmallPylonBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.RED_PYLON.get(), pos, state);
    }

    @Override
    public boolean canConnectEnergy(@Nullable Direction side) {
        return side != null && side != Direction.DOWN;
    }
}
