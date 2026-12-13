package com.hbm.ntm.blockentity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;

/** The server samples real work; the client interpolates the same source clock between updates. */
final class SemiconductorAnimation {
    private final int durationMillis;
    private int elapsedTicks;
    private long sampleTick;
    private boolean playing;
    private boolean active;
    private boolean interrupted;
    private int reservedMask;
    private double progress;

    SemiconductorAnimation(int durationMillis) { this.durationMillis = durationMillis; }
    boolean active() { return active; }
    boolean playing() { return playing; }
    boolean interrupted() { return interrupted; }
    boolean locked(int slot) { return slot >= 0 && slot < 32 && (reservedMask & (1 << slot)) != 0; }
    double progress() { return progress; }
    void sample(long now) { sampleTick = now; }

    /** Urgent transitions bypass the periodic storage update throttle. */
    boolean advance(SemiconductorCycle cycle, SemiconductorCycle.Step step, long now) {
        sampleTick = now;
        switch (step) {
            case IDLE -> {
                if (playing && !active) elapsedTicks = (elapsedTicks + 1) % (durationMillis / 50);
                return false;
            }
            case START, RUN -> {
                boolean changed = !playing || step == SemiconductorCycle.Step.START;
                active = true;
                interrupted = false;
                playing = true;
                elapsedTicks = (cycle.ticks() - 1) % (durationMillis / 50);
                progress = (double) cycle.ticks() / cycle.duration();
                reservedMask = cycle.reservedMask();
                return changed;
            }
            case WAIT -> {
                boolean changed = playing;
                playing = false;
                return changed;
            }
            case INTERRUPT, FINISH -> {
                active = playing = false;
                interrupted = step == SemiconductorCycle.Step.INTERRUPT && cycle.hasFaultLamp();
                reservedMask = elapsedTicks = 0;
                progress = 0;
                return true;
            }
        }
        return false;
    }

    void restore(SemiconductorCycle cycle, boolean faultLamp) {
        active = cycle.duration() > 0;
        reservedMask = cycle.reservedMask();
        interrupted &= faultLamp && !active;
        if (active) {
            progress = (double) cycle.ticks() / cycle.duration();
            elapsedTicks = (cycle.ticks() - 1) % (durationMillis / 50);
            // Do not extrapolate while the saved room and supplies are awaiting proof.
            playing = false;
        }
        if (interrupted) { playing = false; elapsedTicks = 0; progress = 0; }
    }

    boolean preview(boolean restart) {
        if (active || interrupted) return false;
        if (restart) {
            elapsedTicks = 0;
            progress = 0;
        }
        playing = durationMillis > 0 && (restart || !playing);
        return true;
    }

    boolean progress(double next) {
        if (active || interrupted) return false;
        next = Double.isFinite(next) ? Math.max(0, Math.min(1, next)) : 0;
        if (progress == next) return false;
        progress = next;
        return true;
    }

    double millis(Level level, float partialTick) {
        if (durationMillis == 0 || interrupted) return 0;
        double ticks = elapsedTicks;
        if (playing && level != null) ticks += Math.max(0, level.getGameTime() - sampleTick) + partialTick;
        return ticks * 50.0 % durationMillis;
    }

    void write(CompoundTag tag) {
        tag.putBoolean("Playing", playing);
        tag.putInt("ElapsedTicks", elapsedTicks);
        tag.putLong("SampleTick", sampleTick);
        tag.putDouble("RecipeProgress", progress);
        tag.putBoolean("RecipeActive", active);
        tag.putInt("RecipeLocks", reservedMask);
        tag.putBoolean("Interrupted", interrupted);
    }

    void read(CompoundTag tag) {
        interrupted = tag.getBoolean("Interrupted");
        active = tag.getBoolean("RecipeActive");
        reservedMask = active ? tag.getInt("RecipeLocks") : 0;
        playing = durationMillis > 0 && !interrupted && tag.getBoolean("Playing");
        elapsedTicks = durationMillis == 0 ? 0 : Math.floorMod(tag.getInt("ElapsedTicks"), durationMillis / 50);
        sampleTick = tag.getLong("SampleTick");
        double saved = tag.getDouble("RecipeProgress");
        progress = Double.isFinite(saved) ? Math.max(0, Math.min(1, saved)) : 0;
    }
}
