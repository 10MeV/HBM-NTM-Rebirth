package com.hbm.ntm.blockentity;

import com.hbm.ntm.energy.HbmEnergyReceiver;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** The powered floodlight alone has the legacy IEnergyReceiverMK2 identity. */
public final class FloodlightBlockEntity extends LegacyLightBlockEntity implements HbmEnergyReceiver {
    public FloodlightBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state);
    }
}
