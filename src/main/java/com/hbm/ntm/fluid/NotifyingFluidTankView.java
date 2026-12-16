package com.hbm.ntm.fluid;

import java.util.List;

/** A live tank-list view; successful transfer notifications keep their original timing. */
public final class NotifyingFluidTankView implements MachineFluidTransceiver {
    private final java.util.function.Supplier<List<HbmFluidTank>> all;
    private final java.util.function.Supplier<List<HbmFluidTank>> receiving;
    private final java.util.function.Supplier<List<HbmFluidTank>> sending;
    private final Runnable changed;
    private final java.util.function.BooleanSupplier active;

    public NotifyingFluidTankView(java.util.function.Supplier<List<HbmFluidTank>> all,
            java.util.function.Supplier<List<HbmFluidTank>> receiving,
            java.util.function.Supplier<List<HbmFluidTank>> sending, Runnable changed) {
        this(all, receiving, sending, changed, () -> true);
    }

    public NotifyingFluidTankView(java.util.function.Supplier<List<HbmFluidTank>> all,
            java.util.function.Supplier<List<HbmFluidTank>> receiving,
            java.util.function.Supplier<List<HbmFluidTank>> sending, Runnable changed,
            java.util.function.BooleanSupplier active) {
        this.all = all;
        this.receiving = receiving;
        this.sending = sending;
        this.changed = changed;
        this.active = active;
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
    public boolean canAccessMachineFluids() {
        return active.getAsBoolean();
    }

    @Override
    public void onMachineFluidTransfer() {
        changed.run();
    }
}
