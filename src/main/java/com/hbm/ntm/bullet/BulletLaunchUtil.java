package com.hbm.ntm.bullet;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import com.hbm.ntm.util.RayTraceUtil;
import org.jetbrains.annotations.Nullable;

public final class BulletLaunchUtil {
    public static final double AIMED_SHOT_Y_OFFSET = 0.10000000149011612D;
    public static final double AIMED_SHOT_MIN_HORIZONTAL_DISTANCE = 1.0E-7D;

    public static int rollProjectileCount(BulletConfig config, RandomSource random) {
        if (config == null) {
            return 0;
        }
        int lower = Math.min(config.bulletsMin(), config.bulletsMax());
        int upper = Math.max(config.bulletsMin(), config.bulletsMax());
        if (upper <= 0) {
            return 0;
        }
        if (lower < 0) {
            lower = 0;
        }
        if (upper <= lower) {
            return upper;
        }
        RandomSource roll = random == null ? RandomSource.create() : random;
        return lower + roll.nextInt(upper - lower + 1);
    }

    public static LaunchBatch shooterBatch(BulletConfig config, LivingEntity shooter, RandomSource random,
            boolean accuracyBoost) {
        int count = rollProjectileCount(config, random);
        LaunchPlan[] plans = new LaunchPlan[count];
        for (int i = 0; i < count; i++) {
            plans[i] = shooterLaunchPlan(config, shooter, random, accuracyBoost);
        }
        return new LaunchBatch(plans);
    }

    public static LaunchBatch shooterBatchWithLegacyCasing(BulletConfig config, LivingEntity shooter,
            RandomSource random, boolean accuracyBoost, int ejectorId) {
        LaunchBatch batch = shooterBatch(config, shooter, random, accuracyBoost);
        if (config == null || shooter == null || config.spentCasingName().isBlank()) {
            return batch;
        }
        return batch.withCasingRequest(BulletCasingEjectUtil.legacyEjectorFromShooter(shooter, ejectorId,
                config.spentCasingName()));
    }

    public static LaunchPlan shooterLaunchPlan(BulletConfig config, LivingEntity shooter, RandomSource random,
            boolean accuracyBoost) {
        if (config == null || shooter == null) {
            return LaunchPlan.INVALID;
        }
        Vec3 position = BulletKinematicsUtil.shooterSpawnPosition(shooter, true);
        Vec3 direction = BulletKinematicsUtil.directionFromRotation(shooter.getYRot(), shooter.getXRot());
        float spread = config.spread() * (accuracyBoost ? 0.25F : 1.0F);
        Vec3 motion = BulletKinematicsUtil.shootWithSpread(direction, BulletKinematicsUtil.DEFAULT_THROW_FORCE,
                spread, random);
        Rotation rotation = rotationFromMotion(motion);
        return launchPlan(config, position, motion, rotation.yaw(), rotation.pitch(), true);
    }

    public static LaunchPlan aimedLaunchPlan(BulletConfig config, LivingEntity shooter, LivingEntity target,
            float throwForce, float deviation, RandomSource random) {
        if (config == null || shooter == null || target == null) {
            return LaunchPlan.INVALID;
        }

        double y = shooter.getY() + shooter.getEyeHeight() - AIMED_SHOT_Y_OFFSET;
        double dx = target.getX() - shooter.getX();
        double dy = target.getBoundingBox().minY + target.getBbHeight() / 3.0D - y;
        double dz = target.getZ() - shooter.getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        if (horizontal < AIMED_SHOT_MIN_HORIZONTAL_DISTANCE) {
            return LaunchPlan.INVALID;
        }

        double x = shooter.getX() + dx / horizontal;
        double z = shooter.getZ() + dz / horizontal;
        float yaw = (float) (Math.atan2(dz, dx) * 180.0D / Math.PI) - 90.0F;
        float pitch = (float) (-(Math.atan2(dy, horizontal) * 180.0D / Math.PI));
        Vec3 motion = BulletKinematicsUtil.shootWithSpread(new Vec3(dx, dy, dz), throwForce, deviation, random);
        Rotation rotation = rotationFromMotion(motion);
        return launchPlan(config, new Vec3(x, y, z), motion, rotation.yaw(), rotation.pitch(), true);
    }

    /** Legacy angular spread, with the user-requested fixed muzzle origin before the immediate hitscan. */
    public static LaunchPlan sednaBeamLaunchPlan(BulletConfig config, Vec3 eyePosition, float shooterYaw,
            float shooterPitch, float spread, double side, double up, double front, RandomSource random) {
        float yaw = shooterYaw + (float) random.nextGaussian() * spread;
        float pitch = shooterPitch + (float) random.nextGaussian() * spread;
        Vec3 position = sednaMuzzlePosition(eyePosition, shooterYaw, shooterPitch, side, up, front);
        return beamLaunchPlan(config, position, yaw, pitch, 250.0D).withProjectileRandom(random)
                .withBeamMuzzleOffset(new Vec3(side, up, front));
    }

    /** Receiver-local muzzle position, independent of projectile spread. */
    public static Vec3 sednaMuzzlePosition(Vec3 eyePosition, float yaw, float pitch,
            double side, double up, double front) {
        return eyePosition.add(new Vec3(side, up, front)
                .xRot(-pitch / 180.0F * (float) Math.PI)
                .yRot(-yaw / 180.0F * (float) Math.PI));
    }

    /** EntityBulletBaseMK4's standard-gun constructor; spread already includes the ammo contribution. */
    public static LaunchPlan sednaBulletLaunchPlan(BulletConfig config, Vec3 eyePosition, float yaw, float pitch,
            float spread, double side, double up, double front, RandomSource random) {
        float yawRadians = yaw / 180.0F * (float) Math.PI;
        float pitchRadians = pitch / 180.0F * (float) Math.PI;
        Vec3 position = sednaMuzzlePosition(eyePosition, yaw, pitch, side, up, front);
        Vec3 direction = new Vec3(-Mth.sin(yawRadians) * Mth.cos(pitchRadians),
                -Mth.sin(pitchRadians), Mth.cos(yawRadians) * Mth.cos(pitchRadians));
        Vec3 motion = BulletKinematicsUtil.shootWithMk4Spread(direction, 1.0F, spread, random);
        double horizontal = (double) (float) Math.sqrt(motion.x * motion.x + motion.z * motion.z);
        float initialYaw = (float) (Math.atan2(motion.x, motion.z) * 180.0D / Math.PI);
        float initialPitch = (float) (Math.atan2(motion.y, horizontal) * 180.0D / Math.PI);
        return launchPlan(config, position, motion, initialYaw, initialPitch, true)
                .withProjectileRandom(random);
    }

    /** Source setRotationsFromVector followed by performHitscanExternal(range). */
    public static LaunchPlan directedBeamLaunchPlan(BulletConfig config, Vec3 position, Vec3 delta, double range) {
        double length = RayTraceUtil.legacyEntityHitDistance(delta.lengthSqr());
        float pitch = (float) (-Math.asin(delta.y / length) * 180.0D / Math.PI);
        float yaw = (float) (-Math.atan2(delta.x, delta.z) * 180.0D / Math.PI);
        return beamLaunchPlan(config, position, yaw, pitch, range);
    }

    private static LaunchPlan beamLaunchPlan(BulletConfig config, Vec3 position, float yaw, float pitch, double range) {
        float yawRadians = yaw / 180.0F * (float) Math.PI;
        float pitchRadians = pitch / 180.0F * (float) Math.PI;
        Vec3 heading = new Vec3(-Mth.sin(yawRadians) * Mth.cos(pitchRadians),
                -Mth.sin(pitchRadians), Mth.cos(yawRadians) * Mth.cos(pitchRadians));
        // Modern projectile/render angles use the opposite signs to the old beam entity.
        return new LaunchPlan(config, BulletConfigSyncRegistry.syncedState(config), position, heading,
                -yaw, -pitch, BulletKinematicsUtil.ENTITY_SIZE, BulletKinematicsUtil.RENDER_DISTANCE_WEIGHT,
                true, heading.scale(range));
    }

    public static LaunchPlan directedLaunchPlan(BulletConfig config, Vec3 position, Vec3 heading, float throwForce,
            float deviation, RandomSource random) {
        return directedLaunchPlan(config, position, heading, throwForce, deviation, random,
                BulletKinematicsUtil.HEADING_FORCE_MULTIPLIER);
    }

    public static LaunchPlan directedMk4LaunchPlan(BulletConfig config, Vec3 position, Vec3 heading, float throwForce,
            float deviation, RandomSource random) {
        return directedLaunchPlan(config, position, heading, throwForce, deviation, random,
                BulletKinematicsUtil.MK4_HEADING_FORCE_MULTIPLIER);
    }

    static LaunchPlan mk4SubmunitionLaunchPlan(BulletConfig config, Vec3 position, Vec3 heading,
            float gunSpread, RandomSource random) {
        Vec3 motion = BulletKinematicsUtil.shootLegacyMk4Submunition(heading, 1.0F,
                config.spread() + gunSpread, random);
        double horizontal = (double) (float) Math.sqrt(motion.x * motion.x + motion.z * motion.z);
        float yaw = (float) (Math.atan2(motion.x, motion.z) * 180.0D / Math.PI);
        float pitch = (float) (Math.atan2(motion.y, horizontal) * 180.0D / Math.PI);
        return launchPlan(config, position, motion, yaw, pitch, true).withProjectileRandom(random);
    }

    private static LaunchPlan directedLaunchPlan(BulletConfig config, Vec3 position, Vec3 heading, float throwForce,
            float deviation, RandomSource random, double headingForceMultiplier) {
        if (config == null || position == null || heading == null || heading.lengthSqr() <= 1.0E-7D) {
            return LaunchPlan.INVALID;
        }
        Vec3 motion = BulletKinematicsUtil.shootWithSpread(heading, throwForce, deviation, random,
                headingForceMultiplier);
        Rotation rotation = rotationFromMotion(motion);
        return launchPlan(config, position, motion, rotation.yaw(), rotation.pitch(), true);
    }

    public static LaunchPlan withMotion(LaunchPlan plan, Vec3 motion) {
        if (plan == null || !plan.valid() || motion == null) {
            return LaunchPlan.INVALID;
        }
        Rotation rotation = rotationFromMotion(motion);
        return launchPlan(plan.config(), plan.position(), motion, rotation.yaw(), rotation.pitch(), true)
                .withProjectileRandom(plan.projectileRandom());
    }

    public static LaunchPlan offsetMotion(LaunchPlan plan, Vec3 delta) {
        if (plan == null || !plan.valid() || delta == null) {
            return LaunchPlan.INVALID;
        }
        return withMotion(plan, plan.motion().add(delta));
    }

    private static LaunchPlan launchPlan(BulletConfig config, Vec3 position, Vec3 motion, float yaw, float pitch,
            boolean valid) {
        return new LaunchPlan(config, BulletConfigSyncRegistry.syncedState(config), position, motion, yaw, pitch,
                BulletKinematicsUtil.ENTITY_SIZE, BulletKinematicsUtil.RENDER_DISTANCE_WEIGHT, valid);
    }

    public static Rotation rotationFromMotion(Vec3 motion) {
        if (motion == null || motion.lengthSqr() <= 1.0E-7D) {
            return new Rotation(0.0F, 0.0F);
        }
        double horizontal = Math.sqrt(motion.x * motion.x + motion.z * motion.z);
        float yaw = (float) (Math.atan2(motion.x, motion.z) * 180.0D / Math.PI);
        float pitch = (float) (Math.atan2(motion.y, horizontal) * 180.0D / Math.PI);
        return new Rotation(Mth.wrapDegrees(yaw), Mth.wrapDegrees(pitch));
    }

    public record LaunchBatch(LaunchPlan[] plans, BulletCasingEjectUtil.CasingRequest casingRequest) {
        public LaunchBatch(LaunchPlan[] plans) {
            this(plans, BulletCasingEjectUtil.CasingRequest.NONE);
        }

        public LaunchBatch {
            plans = plans == null ? new LaunchPlan[0] : plans;
            casingRequest = casingRequest == null ? BulletCasingEjectUtil.CasingRequest.NONE : casingRequest;
        }

        public int count() {
            return plans.length;
        }

        public boolean hasCasingRequest() {
            return casingRequest.valid();
        }

        public LaunchBatch withCasingRequest(BulletCasingEjectUtil.CasingRequest request) {
            return new LaunchBatch(plans, request);
        }

        public boolean executeCasing(Level level) {
            return BulletCasingEjectUtil.execute(level, casingRequest);
        }
    }

    public record LaunchPlan(@Nullable BulletConfig config, BulletSyncedState syncedState, Vec3 position, Vec3 motion,
            float yaw, float pitch, float entitySize, double renderDistanceWeight, boolean valid,
            @Nullable Vec3 beamMovement, @Nullable RandomSource projectileRandom, @Nullable Vec3 beamMuzzleOffset) {
        public LaunchPlan(@Nullable BulletConfig config, BulletSyncedState syncedState, Vec3 position, Vec3 motion,
                float yaw, float pitch, float entitySize, double renderDistanceWeight, boolean valid,
                @Nullable Vec3 beamMovement, @Nullable RandomSource projectileRandom) {
            this(config, syncedState, position, motion, yaw, pitch, entitySize, renderDistanceWeight, valid,
                    beamMovement, projectileRandom, null);
        }
        public LaunchPlan(@Nullable BulletConfig config, BulletSyncedState syncedState, Vec3 position, Vec3 motion,
                float yaw, float pitch, float entitySize, double renderDistanceWeight, boolean valid,
                @Nullable Vec3 beamMovement) {
            this(config, syncedState, position, motion, yaw, pitch, entitySize, renderDistanceWeight, valid,
                    beamMovement, null);
        }
        public LaunchPlan(@Nullable BulletConfig config, BulletSyncedState syncedState, Vec3 position, Vec3 motion,
                float yaw, float pitch, float entitySize, double renderDistanceWeight, boolean valid) {
            this(config, syncedState, position, motion, yaw, pitch, entitySize, renderDistanceWeight, valid, null);
        }
        public static final LaunchPlan INVALID = new LaunchPlan(null, BulletSyncedState.EMPTY, Vec3.ZERO, Vec3.ZERO,
                0.0F, 0.0F, BulletKinematicsUtil.ENTITY_SIZE, BulletKinematicsUtil.RENDER_DISTANCE_WEIGHT, false);

        public LaunchPlan withProjectileRandom(@Nullable RandomSource random) {
            return new LaunchPlan(config, syncedState, position, motion, yaw, pitch, entitySize, renderDistanceWeight,
                    valid, beamMovement, random, beamMuzzleOffset);
        }

        public LaunchPlan withBeamMuzzleOffset(Vec3 offset) {
            return new LaunchPlan(config, syncedState, position, motion, yaw, pitch, entitySize, renderDistanceWeight,
                    valid, beamMovement, projectileRandom, offset);
        }
    }

    public record Rotation(float yaw, float pitch) {
    }

    private BulletLaunchUtil() {
    }
}
