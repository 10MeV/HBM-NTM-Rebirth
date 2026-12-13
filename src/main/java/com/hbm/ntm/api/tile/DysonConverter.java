package com.hbm.ntm.api.tile;

import net.minecraft.core.BlockPos;

/** Source IDysonConverter: accept the beam only at the receiver's actual hit position. */
public interface DysonConverter {
    boolean provideEnergy(BlockPos hit, long energy);
    long maximumEnergy();
}
