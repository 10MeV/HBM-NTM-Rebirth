package com.hbm.util;

import com.hbm.ntm.util.HbmInventoryUtil;
import net.minecraft.core.Direction;
import net.minecraft.world.WorldlyContainer;

/** Retained legacy-package compatibility entry point; implementation is shared. */
@Deprecated(forRemoval = false)
public final class InventoryUtil extends com.hbm.ntm.util.LegacyInventoryUtilFacade {
    private InventoryUtil() {
    }

    public static int[] masquerade(WorldlyContainer sided, int side) {
        return HbmInventoryUtil.masquerade(sided, side);
    }

    public static int[] masquerade(WorldlyContainer sided, Direction side) {
        return HbmInventoryUtil.masquerade(sided, side);
    }
}
