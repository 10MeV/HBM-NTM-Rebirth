package com.hbm.ntm.blockentity;

import api.hbm.block.ILaserable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Only the tungsten member of the shared crate type accepts native laser callbacks. */
public final class TungstenCrateBlockEntity extends StorageCrateBlockEntity implements ILaserable {
    public TungstenCrateBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state);
    }
}
