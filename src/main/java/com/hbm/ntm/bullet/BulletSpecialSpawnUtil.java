package com.hbm.ntm.bullet;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import com.hbm.ntm.entity.projectile.BulletProjectileEntity;

public final class BulletSpecialSpawnUtil {
    public static final double LEGACY_GRENADE_PROJECTILE_Y_OFFSET = 0.05D;
    public static final double LEGACY_GRENADE_LASER_Y_OFFSET = 0.125D;
    public static final float LEGACY_GRENADE_FRAGMENT_DAMAGE = 10.0F;
    public static final float LEGACY_GRENADE_PELLET_DAMAGE = 15.0F;
    public static final float LEGACY_GRENADE_HEAVY_PELLET_DAMAGE = 30.0F;
    public static final float LEGACY_GRENADE_LASER_DAMAGE = 30.0F;
    public static final double LEGACY_GRENADE_LASER_RANGE = 15.0D;
    public static final double LIGHTNING_SPLIT_RANGE = 20.0D;
    public static final float SHREDDER_SUBMUNITION_GUN_SPREAD = 0.2F;
    public static final double SHREDDER_BLOCK_SIDE_OFFSET = 0.1D;

    public static List<SpawnRequest> collectLegacyGrenadeFragmentation(Level level, @Nullable Entity thrower,
            Vec3 position, float fragments, boolean fragShell, @Nullable RandomSource random) {
        if (level == null || position == null || level.isClientSide()) {
            return Collections.emptyList();
        }
        float count = fragShell ? fragments * 1.5F : fragments;
        int fragmentCount = Math.max(0, (int) Math.ceil(count));
        if (fragmentCount <= 0) {
            return Collections.emptyList();
        }
        RandomSource roll = random == null ? level.random : random;
        Vec3 origin = position.add(0.0D, LEGACY_GRENADE_PROJECTILE_Y_OFFSET, 0.0D);
        List<SpawnRequest> requests = new ArrayList<>(fragmentCount);
        for (int i = 0; i < fragmentCount; i++) {
            float yaw = roll.nextFloat() * Mth.PI * 2.0F;
            float pitch = (roll.nextFloat() - 0.5F) * 2.0F * Mth.PI;
            BulletLaunchUtil.LaunchPlan plan = legacyYawPitchLaunchPlan(
                    LegacySednaRuntimeBulletConfigs.GRENADE_FRAGMENTATION, origin, yaw, pitch, roll);
            requests.add(new SpawnRequest(SpawnType.GRENADE_FRAGMENTATION,
                    LegacySednaRuntimeBulletConfigs.GRENADE_FRAGMENTATION, plan, thrower, null, position,
                    LEGACY_GRENADE_FRAGMENT_DAMAGE));
        }
        return Collections.unmodifiableList(requests);
    }

    public static List<SpawnRequest> collectLegacyGrenadeClusterPellets(Level level, @Nullable Entity thrower,
            Vec3 position, boolean heavy, boolean fragShell, @Nullable RandomSource random) {
        if (level == null || position == null || level.isClientSide()) {
            return Collections.emptyList();
        }
        float count = heavy ? 15.0F : 30.0F;
        if (!heavy && fragShell) {
            count *= 1.25F;
        }
        int pelletCount = Math.max(0, (int) Math.ceil(count));
        if (pelletCount <= 0) {
            return Collections.emptyList();
        }
        RandomSource roll = random == null ? level.random : random;
        Vec3 origin = position.add(0.0D, LEGACY_GRENADE_PROJECTILE_Y_OFFSET, 0.0D);
        BulletConfig pelletConfig = heavy ? LegacySednaRuntimeBulletConfigs.GRENADE_PELLETS_HEAVY
                : LegacySednaRuntimeBulletConfigs.GRENADE_PELLETS;
        SpawnType spawnType = heavy ? SpawnType.GRENADE_CLUSTER_HEAVY_PELLET : SpawnType.GRENADE_CLUSTER_PELLET;
        float damage = heavy ? LEGACY_GRENADE_HEAVY_PELLET_DAMAGE : LEGACY_GRENADE_PELLET_DAMAGE;
        double yScale = heavy ? 1.25D : 0.75D;
        List<SpawnRequest> requests = new ArrayList<>(pelletCount);
        for (int i = 0; i < pelletCount; i++) {
            float yaw = roll.nextFloat() * Mth.PI * 2.0F;
            float pitch = (roll.nextFloat() * 0.5F + 0.5F) * Mth.PI;
            BulletLaunchUtil.LaunchPlan plan = legacyYawPitchLaunchPlan(pelletConfig, origin, yaw, pitch, roll);
            plan = BulletLaunchUtil.withMotion(plan,
                    new Vec3(plan.motion().x * 0.5D, plan.motion().y * yScale, plan.motion().z * 0.5D));
            requests.add(new SpawnRequest(spawnType, pelletConfig, plan, thrower, null, position, damage));
        }
        return Collections.unmodifiableList(requests);
    }

    public static List<SpawnRequest> collectLegacyGrenadeLaserBeams(Level level, @Nullable Entity thrower,
            Vec3 position, @Nullable RandomSource random) {
        if (level == null || position == null || level.isClientSide()) {
            return Collections.emptyList();
        }
        Vec3 origin = position.add(0.0D, LEGACY_GRENADE_LASER_Y_OFFSET, 0.0D);
        AABB area = new AABB(origin, origin).inflate(LEGACY_GRENADE_LASER_RANGE);
        List<LivingEntity> potentialTargets = new ArrayList<>(level.getEntitiesOfClass(LivingEntity.class, area));
        Collections.shuffle(potentialTargets);
        List<SpawnRequest> requests = new ArrayList<>(potentialTargets.size());
        for (LivingEntity target : potentialTargets) {
            if (target == thrower) {
                continue;
            }
            double deltaX = target.getX() - origin.x;
            double deltaY = target.getY() + target.getBbHeight() / 2.0F - origin.y;
            double deltaZ = target.getZ() - origin.z;
            double deltaSqr = deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ;
            double range = com.hbm.ntm.util.RayTraceUtil.legacyEntityHitDistance(deltaSqr);
            if (range > LEGACY_GRENADE_LASER_RANGE) {
                continue;
            }
            Vec3 delta = new Vec3(deltaX, deltaY, deltaZ);
            BulletLaunchUtil.LaunchPlan plan = BulletLaunchUtil.directedBeamLaunchPlan(
                    LegacySednaRuntimeBulletConfigs.GRENADE_LASER, origin, delta, range);
            requests.add(new SpawnRequest(SpawnType.GRENADE_LASER_BEAM,
                    LegacySednaRuntimeBulletConfigs.GRENADE_LASER, plan, thrower, target, position,
                    LEGACY_GRENADE_LASER_DAMAGE * LegacySednaRuntimeBulletConfigs.GRENADE_LASER.damageMin()));
        }
        return Collections.unmodifiableList(requests);
    }

    public static List<SpawnRequest> collectLightningSplitSubBeams(BulletConfig config, Level level,
            @Nullable Entity shooter, Entity hitEntity, Vec3 impactPosition, @Nullable RandomSource random,
            float impactDamage) {
        List<SpawnRequest> requests = new ArrayList<>();
        visitLightningSplitSubBeams(config, level, shooter, hitEntity, impactPosition, impactDamage, requests::add);
        return Collections.unmodifiableList(requests);
    }

    public static void spawnLightningSplitSubBeams(BulletConfig config, Level level,
            @Nullable Entity shooter, Entity hitEntity, Vec3 impactPosition, float impactDamage) {
        visitLightningSplitSubBeams(config, level, shooter, hitEntity, impactPosition, impactDamage,
                request -> BulletProjectileEntity.spawn(level, request));
    }

    private static void visitLightningSplitSubBeams(BulletConfig config, Level level,
            @Nullable Entity shooter, Entity hitEntity, Vec3 impactPosition, float impactDamage,
            Consumer<SpawnRequest> accept) {
        if (config == null || level == null || impactPosition == null || hitEntity == null
                || level.isClientSide() || !config.hasBehavior(BulletBehaviorTag.LIGHTNING_BEAM_SPLIT)) {
            return;
        }
        AABB area = new AABB(impactPosition, impactPosition).inflate(LIGHTNING_SPLIT_RANGE);
        List<LivingEntity> potentialTargets = new ArrayList<>(level.getEntitiesOfClass(LivingEntity.class, area));
        Collections.shuffle(potentialTargets);

        BulletConfig subBeam = LegacySednaRuntimeBulletConfigs.ENERGY_TESLA_IR_SUB;
        float damage = impactDamage * subBeam.damageMin();
        for (LivingEntity target : potentialTargets) {
            if (target == shooter || target == hitEntity) {
                continue;
            }
            double deltaX = target.getX() - impactPosition.x;
            double deltaY = target.getY() + target.getBbHeight() / 2.0F - impactPosition.y;
            double deltaZ = target.getZ() - impactPosition.z;
            double deltaSqr = deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ;
            double range = com.hbm.ntm.util.RayTraceUtil.legacyEntityHitDistance(deltaSqr);
            if (range > LIGHTNING_SPLIT_RANGE) {
                continue;
            }
            Vec3 delta = new Vec3(deltaX, deltaY, deltaZ);
            BulletLaunchUtil.LaunchPlan plan = BulletLaunchUtil.directedBeamLaunchPlan(subBeam, impactPosition,
                    delta, range);
            accept.accept(new SpawnRequest(SpawnType.LIGHTNING_SPLIT_SUB_BEAM, subBeam, plan, shooter, target,
                    impactPosition, damage));
        }
    }

    public static List<SpawnRequest> collectImpactSpawnRequests(BulletConfig config, Level level,
            @Nullable Entity shooter, Vec3 impactPosition, @Nullable RandomSource random) {
        return collectImpactSpawnRequests(config, level, shooter, impactPosition, random, null, 0.0F);
    }

    public static List<SpawnRequest> collectImpactSpawnRequests(BulletConfig config, Level level,
            @Nullable Entity shooter, Vec3 impactPosition, @Nullable RandomSource random,
            @Nullable Direction blockSide, float impactDamage) {
        return collectImpactSpawnRequests(config, level, shooter, impactPosition, random, blockSide, impactDamage,
                false);
    }

    static List<SpawnRequest> collectImpactSpawnRequests(BulletConfig config, Level level,
            @Nullable Entity shooter, Vec3 impactPosition, @Nullable RandomSource random,
            @Nullable Direction blockSide, float impactDamage, boolean positionResolved) {
        if (config == null || level == null || impactPosition == null || level.isClientSide()
                || !config.hasBehavior(BulletBehaviorTag.SHREDDER_BEAM_SPLIT)) {
            return Collections.emptyList();
        }

        Vec3 resolvedPosition = positionResolved ? impactPosition
                : BulletImpactUtil.legacyBeamBlockImpactPosition(config, impactPosition, blockSide);
        return collectShredderSubmunitions(config, level, shooter, resolvedPosition, random, blockSide,
                impactDamage);
    }

    private static List<SpawnRequest> collectShredderSubmunitions(BulletConfig config, Level level,
            @Nullable Entity shooter, Vec3 impactPosition, @Nullable RandomSource random,
            @Nullable Direction blockSide, float impactDamage) {
        BulletConfig submunition = shredderSubmunition(config);
        if (submunition == null) {
            return Collections.emptyList();
        }

        RandomSource roll = random == null ? level.random : random;
        int projectiles = BulletLaunchUtil.rollProjectileCount(submunition, roll);
        List<SpawnRequest> requests = new ArrayList<>();
        visitShredderSubmunitions(submunition, level, shooter, impactPosition, roll, blockSide, impactDamage,
                projectiles, requests::add);
        return Collections.unmodifiableList(requests);
    }

    static void spawnShredderSubmunitions(BulletConfig submunition, Level level, @Nullable Entity shooter,
            Vec3 impactPosition, @Nullable Direction blockSide, float impactDamage, int projectiles) {
        visitShredderSubmunitions(submunition, level, shooter, impactPosition, level.random, blockSide,
                impactDamage, projectiles, request -> BulletProjectileEntity.spawn(level, request));
    }

    private static void visitShredderSubmunitions(BulletConfig submunition, Level level, @Nullable Entity shooter,
            Vec3 impactPosition, RandomSource roll, @Nullable Direction blockSide, float impactDamage,
            int projectiles, Consumer<SpawnRequest> accept) {
        float damage = SednaDamageScaling.projectileDamage(impactDamage, submunition.damageMax(), projectiles);
        for (int i = 0; i < projectiles; i++) {
            Vec3 heading = blockSide == null ? randomUnitVector(roll)
                    : new Vec3(blockSide.getStepX(), blockSide.getStepY(), blockSide.getStepZ());
            BulletLaunchUtil.LaunchPlan plan = BulletLaunchUtil.mk4SubmunitionLaunchPlan(submunition, impactPosition,
                    heading, SHREDDER_SUBMUNITION_GUN_SPREAD, RandomSource.create());
            accept.accept(new SpawnRequest(SpawnType.SHREDDER_SUBMUNITION, submunition, plan, shooter, null,
                    impactPosition, damage));
        }
    }

    @Nullable
    static BulletConfig shredderSubmunition(BulletConfig config) {
        return switch (config.legacyName()) {
            case "g12_shredder" -> LegacySednaRuntimeBulletConfigs.G12_SUB;
            case "g12_shredder_slug" -> LegacySednaRuntimeBulletConfigs.G12_SUB_SLUG;
            case "g12_shredder_flechette" -> LegacySednaRuntimeBulletConfigs.G12_SUB_FLECHETTE;
            case "g12_shredder_magnum" -> LegacySednaRuntimeBulletConfigs.G12_SUB_MAGNUM;
            case "g12_shredder_explosive" -> LegacySednaRuntimeBulletConfigs.G12_SUB_EXPLOSIVE;
            case "g12_shredder_phosphorus" -> LegacySednaRuntimeBulletConfigs.G12_SUB_PHOSPHORUS;
            default -> null;
        };
    }

    private static BulletLaunchUtil.LaunchPlan legacyYawPitchLaunchPlan(BulletConfig config, Vec3 origin,
            float yaw, float pitch, RandomSource random) {
        Vec3 heading = new Vec3(-Mth.sin(yaw) * Mth.cos(pitch),
                Mth.sin(pitch),
                Mth.cos(yaw) * Mth.cos(pitch));
        return BulletLaunchUtil.directedMk4LaunchPlan(config, origin, heading, 1.0F, 0.0F, random);
    }

    private static Vec3 randomUnitVector(RandomSource random) {
        Vec3 vector = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian());
        double length = (double) (float) Math.sqrt(vector.lengthSqr());
        return vector.scale(length < 1.0E-4D ? 0.0D : 1.0D / length);
    }

    public enum SpawnType {
        SHREDDER_SUBMUNITION,
        LIGHTNING_SPLIT_SUB_BEAM,
        GRENADE_FRAGMENTATION,
        GRENADE_CLUSTER_PELLET,
        GRENADE_CLUSTER_HEAVY_PELLET,
        GRENADE_LASER_BEAM
    }

    public record SpawnRequest(SpawnType type, BulletConfig config, BulletLaunchUtil.LaunchPlan launchPlan,
            @Nullable Entity shooter, @Nullable Entity target, Vec3 triggerPosition, float overrideDamage) {
        public SpawnRequest(SpawnType type, BulletConfig config, BulletLaunchUtil.LaunchPlan launchPlan,
                @Nullable Entity shooter, @Nullable Entity target, Vec3 triggerPosition) {
            this(type, config, launchPlan, shooter, target, triggerPosition, 0.0F);
        }
    }

    private BulletSpecialSpawnUtil() {
    }
}
