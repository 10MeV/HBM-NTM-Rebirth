package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.client.RadiationRateSampler;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Deterministic sampling checks without relying on HUD render frequency or wall-clock waits. */
@GameTestHolder(HbmNtm.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RadiationHudGameTests {
    private static final long SECOND = 1_000_000_000L;

    private RadiationHudGameTests() { }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "radiationHud")
    public static void radiationRateFirstSampleOnlySetsBaseline(GameTestHelper helper) {
        RadiationRateSampler sampler = new RadiationRateSampler();
        Object owner = new Object();
        close(0F, sampler.rate(), "new sampler has no historical rate");
        close(0F, sampler.sample(owner, 400F, 10 * SECOND), "existing dose is not a new exposure");
        close(0F, sampler.sample(owner, 409F, 11 * SECOND - 1), "less than one second does not publish a rate");
        close(10F, sampler.sample(owner, 410F, 11 * SECOND), "one complete second publishes its dose increase");
        close(10F, sampler.rate(), "the published value is available between sampling calls");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "radiationHud")
    public static void radiationRateNormalizesActualElapsedTime(GameTestHelper helper) {
        RadiationRateSampler sampler = new RadiationRateSampler();
        Object owner = new Object();
        sampler.sample(owner, 100F, 0L);
        close(10F, sampler.sample(owner, 125F, 5 * SECOND / 2),
                "a delayed sample reports RAD/s rather than accumulated dose");
        close(10F, sampler.sample(owner, 125F, 3 * SECOND), "the previous completed window remains visible");
        close(4F, sampler.sample(owner, 129F, 7 * SECOND / 2),
                "the next window begins at the actual previous publication time");
        close(0F, sampler.sample(owner, 129F, 9 * SECOND / 2), "a complete stable window clears a stale rate");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "radiationHud")
    public static void radiationRateDoseDecreaseClearsImmediately(GameTestHelper helper) {
        RadiationRateSampler sampler = new RadiationRateSampler();
        Object owner = new Object();
        sampler.sample(owner, 100F, 0L);
        close(20F, sampler.sample(owner, 120F, SECOND), "precondition publishes a positive rate");
        close(0F, sampler.sample(owner, 5F, SECOND + SECOND / 4),
                "decontamination immediately clears the previous exposure rate");
        close(0F, sampler.rate(), "decreased dose never leaves an old positive display");
        close(0F, sampler.sample(owner, 10F, 2 * SECOND), "the decrease restarts the full sampling window");
        close(8F, sampler.sample(owner, 13F, 2 * SECOND + SECOND / 4),
                "fresh exposure is measured from the reduced-dose baseline");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "radiationHud")
    public static void radiationRateOwnerIdentityAndResetDiscardHistory(GameTestHelper helper) {
        RadiationRateSampler sampler = new RadiationRateSampler();
        Object first = new String("same identity label");
        Object replacement = new String("same identity label");
        check(first.equals(replacement) && first != replacement, "fixture has equal values but different owners");
        sampler.sample(first, 10F, 0L);
        close(10F, sampler.sample(first, 20F, SECOND), "first owner has a positive rate");
        close(0F, sampler.sample(replacement, 1_000F, 2 * SECOND),
                "a new owner uses reference identity and discards the prior world's rate");
        close(5F, sampler.sample(replacement, 1_005F, 3 * SECOND), "replacement owner receives its own rate");
        sampler.reset();
        close(0F, sampler.rate(), "explicit reset clears the displayed rate immediately");
        close(0F, sampler.sample(replacement, 1_020F, 4 * SECOND), "reset also discards the previous baseline");
        close(3F, sampler.sample(replacement, 1_023F, 5 * SECOND), "sampling resumes from the new baseline");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "radiationHud")
    public static void radiationRateInvalidSamplesAndClockRollbackResetSafely(GameTestHelper helper) {
        RadiationRateSampler sampler = new RadiationRateSampler();
        Object owner = new Object();
        sampler.sample(owner, 10F, 10 * SECOND);
        close(10F, sampler.sample(owner, 20F, 11 * SECOND), "precondition publishes a rate");
        close(0F, sampler.sample(owner, 25F, 5 * SECOND), "a clock rollback immediately clears old history");
        close(2F, sampler.sample(owner, 27F, 6 * SECOND), "rollback creates a fresh time baseline");
        for (float invalid : new float[] {Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, -1F}) {
            close(0F, sampler.sample(owner, invalid, 7 * SECOND), "invalid dose resets the current display");
            close(0F, sampler.rate(), "invalid dose never publishes a nonfinite rate");
            close(0F, sampler.sample(owner, 100F, 8 * SECOND), "the first valid dose after invalid input sets a baseline");
            close(7F, sampler.sample(owner, 107F, 9 * SECOND), "valid samples recover after invalid input");
        }
        close(0F, sampler.sample(null, 110F, 10 * SECOND), "a missing world/player owner resets the sampler");
        close(0F, sampler.sample(owner, 110F, 11 * SECOND), "returning from a missing owner sets a fresh baseline");
        close(3F, sampler.sample(owner, 113F, 12 * SECOND), "the returning owner resumes normal sampling");
        helper.succeed();
    }

    private static void close(float expected, float actual, String message) {
        check(Float.isFinite(actual) && Math.abs(expected - actual) < .00001F,
                message + ": expected " + expected + ", got " + actual);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
