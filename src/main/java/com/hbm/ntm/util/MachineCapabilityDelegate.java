package com.hbm.ntm.util;

import net.minecraft.core.Direction;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Shared module capability routing; energy ownership and invalidation stay with the machine. */
public final class MachineCapabilityDelegate implements ICapabilityProvider {
    private final LazyOptional<IEnergyStorage> energyHandler;
    @Nullable
    private final IItemHandler itemHandler;
    private final IFluidHandler fluidHandler;

    public MachineCapabilityDelegate(LazyOptional<IEnergyStorage> energyHandler, @Nullable IItemHandler itemHandler, IFluidHandler fluidHandler) {
        this.energyHandler = energyHandler;
        this.itemHandler = itemHandler;
        this.fluidHandler = fluidHandler;
        this.itemCapability = itemHandler == null ? LazyOptional.empty() : LazyOptional.of(() -> itemHandler);
        this.fluidCapability = LazyOptional.of(() -> fluidHandler);
    }

    private final LazyOptional<IItemHandler> itemCapability;
    private final LazyOptional<IFluidHandler> fluidCapability;

    public void invalidate() {
        itemCapability.invalidate();
        fluidCapability.invalidate();
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.ITEM_HANDLER && itemHandler != null) {
            return itemCapability.cast();
        }
        if (capability == ForgeCapabilities.ENERGY) {
            return energyHandler.cast();
        }
        if (capability == ForgeCapabilities.FLUID_HANDLER) {
            return fluidCapability.cast();
        }
        return LazyOptional.empty();
    }
}
