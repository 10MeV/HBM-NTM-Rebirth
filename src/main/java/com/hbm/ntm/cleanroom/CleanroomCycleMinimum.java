package com.hbm.ntm.cleanroom;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Per-module scalar recorder for recipe adapters. It never scans blocks or stores room-wide history. */
public final class CleanroomCycleMinimum {
    private boolean active;
    private double minimum = 1;

    public boolean begin(BlockEntity machine) {
        return !active && begin(CleanroomEnvironment.verifiedCleanlinessFraction(machine));
    }

    public boolean begin(double current) {
        if (active || current != 1.0) return false;
        active = true;
        minimum = 1;
        return true;
    }

    /** Invoke only after the adapter has proved this tick will actually advance. Unknown is not zero. */
    public boolean recordProgress(BlockEntity machine) {
        return active && recordProgress(CleanroomEnvironment.verifiedCleanlinessFraction(machine));
    }

    public boolean recordProgress(double current) {
        if (!active || !Double.isFinite(current) || current < 0 || current > 1) return false;
        minimum = Math.min(minimum, current);
        return true;
    }

    public boolean active() { return active; }
    public double minimumFraction() { return minimum; }
    public void reset() { active = false; minimum = 1; }
    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("Active", active); tag.putDouble("Minimum", minimum);
        return tag;
    }
    public void load(CompoundTag tag) {
        double saved = tag.getDouble("Minimum");
        // Corrupt or partial records cannot establish an active 100% cycle.
        active = tag.getBoolean("Active") && tag.contains("Minimum", net.minecraft.nbt.Tag.TAG_ANY_NUMERIC)
                && Double.isFinite(saved) && saved >= 0 && saved <= 1;
        minimum = active ? saved : 1;
    }
}
