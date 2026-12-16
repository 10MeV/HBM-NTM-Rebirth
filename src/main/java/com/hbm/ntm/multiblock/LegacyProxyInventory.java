package com.hbm.ntm.multiblock;

import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;

/** External inventory for an unsided dummy query when no position-specific delegate applies. */
public interface LegacyProxyInventory {
    LazyOptional<IItemHandler> getProxyInventory();
}
