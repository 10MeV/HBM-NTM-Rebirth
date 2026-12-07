package com.hbm.ntm.energy;

import net.minecraft.nbt.CompoundTag;

/** Source transient generators: output capacity and rate equal the remaining generated HE. */
public final class HbmGeneratedEnergyStorage extends HbmEnergyStorage {
    private long power;

    public HbmGeneratedEnergyStorage() {
        super(0L, 0L, 0L);
    }

    @Override
    public long getPower() {
        return power;
    }

    @Override
    public void setPower(long power) {
        this.power = power;
    }

    @Override
    public long getMaxPower() {
        return power;
    }

    @Override
    public long getProviderSpeed() {
        return power;
    }

    @Override
    public long usePower(long requested) {
        if (requested <= 0L || power <= 0L) return 0L;
        long used = Math.min(requested, power);
        power -= used;
        return used;
    }

    @Override
    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();
        tag.putLong(DEFAULT_POWER_TAG, power);
        return tag;
    }

    @Override
    public void deserializeNBT(CompoundTag tag) {
        power = tag.getLong(DEFAULT_POWER_TAG);
    }
}
