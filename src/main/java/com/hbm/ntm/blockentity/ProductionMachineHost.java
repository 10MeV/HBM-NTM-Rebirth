package com.hbm.ntm.blockentity;

import com.hbm.ntm.network.HbmLegacyLoadedTile;
import com.hbm.ntm.util.HbmRegistryUtil;
import net.minecraft.world.level.block.entity.BlockEntity;

/** A cached automation handler must still belong to the machine installed at its position. */
interface ProductionMachineHost extends HbmLegacyLoadedTile {
    @Override
    default boolean isLoaded() {
        return this instanceof BlockEntity host && HbmRegistryUtil.isCurrentBlockEntity(host);
    }
}
