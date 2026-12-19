package com.hbm.ntm.fluid;

import net.minecraft.core.Direction;

public interface HbmFluidConnector {
    /** A live conductor may temporarily block external output without breaking its native node. */
    default boolean canSupplyExternalInput(FluidType type, Direction side) {
        return canConnectFluid(type, side);
    }

    default boolean canConnectFluid(FluidType type, Direction side) {
        return side != null;
    }
}
