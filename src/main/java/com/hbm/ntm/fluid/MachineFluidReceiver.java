package com.hbm.ntm.fluid;

import com.hbm.ntm.fluid.HbmFluidTankSet.TankTransferReport;

/** Native input with the same lifetime and save notifications as the machine's Forge handler. */
public interface MachineFluidReceiver extends HbmStandardFluidReceiver, MachineFluidHost {
    @Override
    default long getDemand(FluidType type, int pressure) {
        return canAccessMachineFluids() ? HbmStandardFluidReceiver.super.getDemand(type, pressure) : 0L;
    }

    @Override
    default long transferFluid(FluidType type, int pressure, long amount) {
        if (!canAccessMachineFluids()) return Math.max(0L, amount);
        long remainder = HbmStandardFluidReceiver.super.transferFluid(type, pressure, amount);
        if (remainder < amount) onMachineFluidTransfer();
        return remainder;
    }

    @Override
    default TankTransferReport previewTransferFluid(FluidType type, int pressure, long amount) {
        return canAccessMachineFluids() ? HbmStandardFluidReceiver.super.previewTransferFluid(type, pressure, amount)
                : TankTransferReport.empty(type, pressure, amount, true);
    }

    @Override
    default TankTransferReport transferFluidReport(FluidType type, int pressure, long amount) {
        if (!canAccessMachineFluids()) return TankTransferReport.empty(type, pressure, amount, false);
        var report = HbmStandardFluidReceiver.super.transferFluidReport(type, pressure, amount);
        if (report.moved()) onMachineFluidTransfer();
        return report;
    }
}
