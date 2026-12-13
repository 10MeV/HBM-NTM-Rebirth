package com.hbm.ntm.cleanroom;

/** Server-thread room concentration. No blocks, particles, sounds or world access. */
public final class CleanroomState {
    public static final double LEAK_PER_TICK = 0.5D / 20D;
    public static final double INTERIOR_LOSS_PER_TICK = 0.02D / 20D;
    private double concentration;
    private double savedFraction = Double.NaN;
    public double savedFraction() { return savedFraction; }
    public void markSaved(double value) { savedFraction = value; }
    private double roundingError;
    private long rateTick = Long.MIN_VALUE;
    private double beforePurification;
    private long evaluatedAt;
    private long frozenTicks;
    private boolean leaking;
    private boolean suspended;
    private boolean contaminated;

    public CleanroomState(double concentration, long now, boolean leaking) {
        this.concentration = clamp(concentration);
        this.evaluatedAt = now;
        this.leaking = leaking;
    }

    public double concentration(long now) {
        if (now > evaluatedAt) {
            if (suspended) frozenTicks += now - evaluatedAt;
            if (!suspended && (leaking || contaminated)) adjust(-(now - evaluatedAt)
                    * ((leaking ? LEAK_PER_TICK : 0) + (contaminated ? INTERIOR_LOSS_PER_TICK : 0)));
            evaluatedAt = now;
        }
        return concentration;
    }

    public void leak(long now) { concentration(now); leaking = true; }
    /** Time in this room excludes intervals with unavailable chunks. */
    public long activeTime(long now) {
        concentration(now);
        return now - frozenTicks;
    }
    /** The opening timestamp is measured on the same active clock. */
    public void confirmLeak(long since, long now) {
        long elapsed = activeTime(now) - since;
        if (!leaking && elapsed > 0) adjust(-elapsed * LEAK_PER_TICK);
        leaking = true;
    }
    public void suspend(long now) { concentration(now); suspended = true; }
    public void resume(long now) { concentration(now); suspended = false; }
    public boolean suspended() { return suspended; }
    public boolean leaking() { return leaking; }
    public boolean contaminated() { return contaminated; }
    /** All providers in this component pay the same rate for a given tick,
     * after passive losses and before the first contribution. */
    public boolean maintenanceAt(long now) {
        if (rateTick != now) {
            beforePurification = concentration(now);
            rateTick = now;
        }
        return beforePurification >= 1;
    }
    /** A paid contribution can raise the display immediately, but must not erase this tick's
     * low for a machine ticking after the purifier. Supply and geometry are checked separately. */
    public double cycleFraction(long now) {
        double current = concentration(now);
        return rateTick == now ? Math.min(current, beforePurification) : current;
    }
    public void setContaminated(boolean value, long now) { concentration(now); contaminated = value; }
    public double add(double gain, long now) {
        double before = concentration(now);
        if (!leaking && !suspended && Double.isFinite(gain) && gain > 0) {
            adjust(gain);
        }
        return concentration - before;
    }
    // Compensated summation keeps millions of tiny contributions from costing
    // another purification tick. Never round a genuinely sub-full room up for display.
    private void adjust(double delta) {
        double corrected = delta - roundingError;
        double next = concentration + corrected;
        roundingError = (next - concentration) - corrected;
        concentration = clamp(next);
        if (concentration == 0 || concentration == 1) roundingError = 0;
    }
    private static double clamp(double value) { return Double.isFinite(value) ? Math.max(0, Math.min(1, value)) : 0; }
}
