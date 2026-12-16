package com.hbm.ntm.fluid;

import com.hbm.ntm.fluid.HbmFluidTankSet.TankTransferReport;

/** Native output with the same lifetime and save notifications as the machine's Forge handler. */
public interface MachineFluidSender extends HbmStandardFluidSender, MachineFluidHost {
    @Override
    default long getFluidAvailable(FluidType type, int pressure) {
        return canAccessMachineFluids() ? HbmStandardFluidSender.super.getFluidAvailable(type, pressure) : 0L;
    }

    @Override
    default void useUpFluid(FluidType type, int pressure, long amount) {
        if (canAccessMachineFluids() && HbmFluidTankSet.drainAmount(getSendingTanks(), type, pressure, amount) > 0L) {
            onMachineFluidTransfer();
        }
    }

    @Override
    default TankTransferReport previewUseUpFluid(FluidType type, int pressure, long amount) {
        return canAccessMachineFluids() ? HbmStandardFluidSender.super.previewUseUpFluid(type, pressure, amount)
                : TankTransferReport.empty(type, pressure, amount, true);
    }

    @Override
    default TankTransferReport useUpFluidReport(FluidType type, int pressure, long amount) {
        if (!canAccessMachineFluids()) return TankTransferReport.empty(type, pressure, amount, false);
        var report = HbmStandardFluidSender.super.useUpFluidReport(type, pressure, amount);
        if (report.moved()) onMachineFluidTransfer();
        return report;
    }
}
