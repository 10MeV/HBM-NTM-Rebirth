package com.hbm.ntm.client;

/** One-second dose-rate samples, independent of HUD visibility and frame rate. */
public final class RadiationRateSampler {
    private static final long SAMPLE_NANOS = 1_000_000_000L;
    private Object owner;
    private long lastSurvey;
    private float baseline;
    private float previous;
    private float rate;

    public float sample(Object owner, float radiation, long nowNanos) {
        if (owner == null || !Float.isFinite(radiation) || radiation < 0F) {
            reset();
            return 0F;
        }
        long elapsed = nowNanos - lastSurvey;
        if (this.owner != owner || elapsed < 0L || radiation < previous) {
            this.owner = owner;
            lastSurvey = nowNanos;
            baseline = radiation;
            rate = 0F;
        } else if (elapsed >= SAMPLE_NANOS) {
            rate = (float) ((radiation - baseline) * (double) SAMPLE_NANOS / elapsed);
            lastSurvey = nowNanos;
            baseline = radiation;
        }
        previous = radiation;
        return rate;
    }

    public float rate() {
        return rate;
    }

    public void reset() {
        owner = null;
        lastSurvey = 0L;
        baseline = 0F;
        previous = 0F;
        rate = 0F;
    }
}
