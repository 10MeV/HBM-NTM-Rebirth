package com.hbm.ntm.fluid;

import com.hbm.ntm.util.HbmRegistryUtil;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Shared lifetime and save notification for native machine fluid transfers. */
public interface MachineFluidHost {
    void onMachineFluidTransfer();

    default boolean canAccessMachineFluids() {
        return this instanceof BlockEntity host && !host.isRemoved()
                && (!host.hasLevel() || HbmRegistryUtil.isCurrentBlockEntity(host));
    }
}
