package com.hbm.ntm.blockentity;

import api.hbm.block.ILaserable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Only the tungsten member of the shared crate type accepts native laser callbacks. */
public final class TungstenCrateBlockEntity extends StorageCrateBlockEntity implements ILaserable,
        com.hbm.ntm.api.tile.DysonConverter {
    public TungstenCrateBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state);
    }

    @Override public boolean provideEnergy(BlockPos hit, long energy) {
        addEnergy(level, hit, energy / 5000, net.minecraft.core.Direction.NORTH);
        return true;
    }

    @Override public long maximumEnergy() { return Long.MAX_VALUE; }
}
