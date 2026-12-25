package com.hbm.ntm.util;

import com.hbm.ntm.energy.HbmEnergyReceiver;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidConnector;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluidTankSet.TankTransferReport;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.HbmStandardFluidTransceiver;
import java.util.List;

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
public final class MachineCapabilityDelegate implements ICapabilityProvider, HbmEnergyReceiver,
        HbmStandardFluidTransceiver, HbmFluidConnector {
    private final HbmEnergyReceiver nativeEnergy;
    private final HbmStandardFluidTransceiver nativeFluid;
    private final LazyOptional<IEnergyStorage> energyHandler;
    @Nullable
    private final IItemHandler itemHandler;
    private final MachineFluidCapability fluidCapability;

    public MachineCapabilityDelegate(HbmEnergyReceiver nativeEnergy, HbmStandardFluidTransceiver nativeFluid,
            LazyOptional<IEnergyStorage> energyHandler, @Nullable IItemHandler itemHandler, IFluidHandler fluidHandler) {
        this(nativeEnergy, nativeFluid, energyHandler, itemHandler,
                new MachineFluidCapability(() -> true, ignored -> fluidHandler));
    }

    public MachineCapabilityDelegate(HbmEnergyReceiver nativeEnergy, HbmStandardFluidTransceiver nativeFluid,
            LazyOptional<IEnergyStorage> energyHandler, @Nullable IItemHandler itemHandler,
            MachineFluidCapability fluidCapability) {
        this.nativeEnergy = nativeEnergy;
        this.nativeFluid = nativeFluid;
        this.energyHandler = energyHandler;
        this.itemHandler = itemHandler;
        this.fluidCapability = fluidCapability;
        this.itemCapability = itemHandler == null ? LazyOptional.empty() : MachineItemCapability.create(() -> itemHandler);
    }

    private final LazyOptional<IItemHandler> itemCapability;

    public void invalidate() {
        itemCapability.invalidate();
        fluidCapability.invalidate();
    }

    @Override
    public long getPower() { return nativeEnergy.getPower(); }

    @Override
    public void setPower(long power) { nativeEnergy.setPower(power); }

    @Override
    public long getMaxPower() { return nativeEnergy.getMaxPower(); }

    @Override
    public long transferPower(long power) { return nativeEnergy.transferPower(power); }

    @Override
    public boolean canConnectEnergy(@Nullable Direction side) { return nativeEnergy.canConnectEnergy(side); }

    @Override
    public boolean allowDirectProvision() { return nativeEnergy.allowDirectProvision(); }

    @Override
    public boolean canConnectFluid(FluidType type, Direction side) {
        return type != null && type != HbmFluids.NONE && side != null;
    }

    @Override
    public List<HbmFluidTank> getAllTanks() { return nativeFluid.getAllTanks(); }

    @Override
    public List<HbmFluidTank> getReceivingTanks() { return nativeFluid.getReceivingTanks(); }

    @Override
    public List<HbmFluidTank> getSendingTanks() { return nativeFluid.getSendingTanks(); }

    @Override
    public long transferFluid(FluidType type, int pressure, long amount) {
        return nativeFluid.transferFluid(type, pressure, amount);
    }

    @Override
    public void useUpFluid(FluidType type, int pressure, long amount) { nativeFluid.useUpFluid(type, pressure, amount); }

    @Override
    public long getDemand(FluidType type, int pressure) { return nativeFluid.getDemand(type, pressure); }

    @Override
    public long getFluidAvailable(FluidType type, int pressure) { return nativeFluid.getFluidAvailable(type, pressure); }

    @Override
    public TankTransferReport previewTransferFluid(FluidType type, int pressure, long amount) {
        return nativeFluid.previewTransferFluid(type, pressure, amount);
    }

    @Override
    public TankTransferReport transferFluidReport(FluidType type, int pressure, long amount) {
        return nativeFluid.transferFluidReport(type, pressure, amount);
    }

    @Override
    public TankTransferReport previewUseUpFluid(FluidType type, int pressure, long amount) {
        return nativeFluid.previewUseUpFluid(type, pressure, amount);
    }

    @Override
    public TankTransferReport useUpFluidReport(FluidType type, int pressure, long amount) {
        return nativeFluid.useUpFluidReport(type, pressure, amount);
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
            return fluidCapability.view().cast();
        }
        return LazyOptional.empty();
    }
}
