package com.hbm.ntm.fluid;

import java.util.List;

public interface HbmStandardFluidReceiver extends HbmFluidReceiver {
    List<HbmFluidTank> getReceivingTanks();

    /** Automation can be narrower than the physical inputs accessible to a hand siphon. */
    default List<HbmFluidTank> getFillableTanks() {
        return getReceivingTanks();
    }

    @Override
    default long getDemand(FluidType type, int pressure) {
        return HbmFluidTankSet.demand(getFillableTanks(), type, pressure);
    }

    @Override
    default long transferFluid(FluidType type, int pressure, long amount) {
        return HbmFluidTankSet.receive(getFillableTanks(), type, pressure, amount);
    }

    @Override
    default int[] getReceivingPressureRange(FluidType type) {
        return HbmFluidTankSet.pressureRange(getFillableTanks(), type);
    }

    default HbmFluidTankSet.TankSetInspection inspectReceivingTanks(FluidType type, int pressure) {
        return HbmFluidTankSet.inspectReceivingTanks(getFillableTanks(), type, pressure);
    }

    default HbmFluidTankSet.TankTransferReport previewTransferFluid(FluidType type, int pressure, long amount) {
        return HbmFluidTankSet.previewReceive(getFillableTanks(), type, pressure, amount);
    }

    default HbmFluidTankSet.TankTransferReport transferFluidReport(FluidType type, int pressure, long amount) {
        return HbmFluidTankSet.receive(getFillableTanks(), type, pressure, amount, false);
    }
}
