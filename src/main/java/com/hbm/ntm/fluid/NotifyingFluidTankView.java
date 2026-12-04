package com.hbm.ntm.fluid;

import java.util.List;

/** A live tank-list view; successful transfer notifications keep their original timing. */
public final class NotifyingFluidTankView implements HbmStandardFluidTransceiver {
    private final java.util.function.Supplier<List<HbmFluidTank>> all;
    private final java.util.function.Supplier<List<HbmFluidTank>> receiving;
    private final java.util.function.Supplier<List<HbmFluidTank>> sending;
    private final Runnable changed;

    public NotifyingFluidTankView(java.util.function.Supplier<List<HbmFluidTank>> all,
            java.util.function.Supplier<List<HbmFluidTank>> receiving,
            java.util.function.Supplier<List<HbmFluidTank>> sending, Runnable changed) {
        this.all = all;
        this.receiving = receiving;
        this.sending = sending;
        this.changed = changed;
    }

    @Override
    public List<HbmFluidTank> getAllTanks() {
        return all.get();
    }

    @Override
    public List<HbmFluidTank> getReceivingTanks() {
        return receiving.get();
    }

    @Override
    public List<HbmFluidTank> getSendingTanks() {
        return sending.get();
    }

    @Override
    public long transferFluid(FluidType type, int pressure, long amount) {
        long leftover = HbmStandardFluidTransceiver.super.transferFluid(type, pressure, amount);
        if (leftover != amount) {
            changed.run();
        }
        return leftover;
    }

    @Override
    public void useUpFluid(FluidType type, int pressure, long amount) {
        HbmStandardFluidTransceiver.super.useUpFluid(type, pressure, amount);
        if (amount > 0L) {
            changed.run();
        }
    }
}
