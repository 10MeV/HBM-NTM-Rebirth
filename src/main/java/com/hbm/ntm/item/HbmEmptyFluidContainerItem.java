package com.hbm.ntm.item;

import com.hbm.ntm.fluid.HbmFluidContainerItemCapabilityProvider;
import com.hbm.ntm.fluid.HbmFluidContainerRules.ContainerKind;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import org.jetbrains.annotations.Nullable;

/** Empty shell of a discrete HBM container. Only the filled item stores fluid. */
public final class HbmEmptyFluidContainerItem extends Item {
    private final ContainerKind kind;

    public HbmEmptyFluidContainerItem(ContainerKind kind) {
        super(new Properties());
        this.kind = kind;
    }

    @Override
    public ICapabilityProvider initCapabilities(ItemStack stack, @Nullable CompoundTag nbt) {
        return new HbmFluidContainerItemCapabilityProvider(stack, kind);
    }
}
