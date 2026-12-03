package com.hbm.ntm.bullet;

import com.hbm.ntm.entity.projectile.BulletProjectileEntity;
import com.hbm.ntm.entity.projectile.CoinEntity;
import com.hbm.ntm.particle.ParticleUtil;
import com.hbm.ntm.util.RayTraceUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class Ni4NiCoinRicochetUtil {
    private static final double COIN_HITBOX_INFLATE = (double) 0.3F;
    private static final double TARGET_RANGE = 50.0D;
    private static final double REDIRECT_RANGE = 250.0D;
    private static final float DAMAGE_MULTIPLIER = 1.25F;

    public static boolean apply(BulletProjectileEntity bullet, BulletConfig config,
            BulletProjectileTickUtil.TickResult tickResult, float overrideDamage) {
        if (bullet == null || config == null || tickResult == null || bullet.level().isClientSide()
                || !isLegacyBeamCoinRedirect(config) || !config.impactsEntities()) {
            return false;
        }
        BulletCollisionUtil.CollisionScan scan = tickResult.hit().scan();
        if (scan == null) {
            return false;
        }

        CoinHit coinHit = findCoinHit(bullet.level(), bullet, scan);
        if (coinHit == null) {
            return false;
        }

        CoinEntity coin = coinHit.coin();
        Entity owner = coin.getOwner();
        coin.discard();
        Entity target = chooseTarget(bullet.level(), coin, bullet.getOwner(), coinHit.location());
        Vec3 direction = redirectDirection(bullet.level(), target, coinHit.location());
        BulletLaunchUtil.LaunchPlan plan = BulletLaunchUtil.directedBeamLaunchPlan(config,
                coinHit.location(), direction, REDIRECT_RANGE);

        BulletProjectileEntity redirected = BulletProjectileEntity.fromLaunchPlan(bullet.level(), plan,
                owner == null ? bullet.getOwner() : owner, redirectedDamage(config, bullet.level(), overrideDamage));
        bullet.level().addFreshEntity(redirected);
        if (bullet.level() instanceof ServerLevel serverLevel) {
            ParticleUtil.spawnVanillaExtLargeExplode(serverLevel, coinHit.location().x,
                    coinHit.location().y, coinHit.location().z, 1.5F, 1);
        }
        return true;
    }

    private static boolean isLegacyBeamCoinRedirect(BulletConfig config) {
        return config != null && config.plink() == BulletPlink.ENERGY;
    }

    private static float redirectedDamage(BulletConfig config, Level level, float overrideDamage) {
        // Sedna's runtime damageMin stores BulletConfig.damageMult. The redirected
        // beam constructor multiplies its supplied parent damage by it again.
        return BulletRuntimeUtil.rollBaseDamage(config, level.random, overrideDamage)
                * DAMAGE_MULTIPLIER * config.damageMin();
    }

    public static boolean interceptsBeforePrimary(Level level, Entity projectile,
            BulletCollisionUtil.CollisionScan scan) {
        if (level == null || projectile == null || scan == null) {
            return false;
        }
        CoinHit coinHit = findCoinHit(level, projectile, scan);
        if (coinHit == null) {
            return false;
        }
        Vec3 primary = scan.primaryLocation();
        return primary == null || coinHit.distanceSqr() < scan.start().distanceToSqr(primary);
    }

    public static boolean interceptsBeam(Level level, Entity projectile, BulletCollisionUtil.CollisionScan scan) {
        if (level == null || projectile == null || scan == null) {
            return false;
        }
        return findCoinHit(level, projectile, scan) != null;
    }

    @Nullable
    public static CoinHit findLegacyBeamCoinHit(Level level, @Nullable Entity projectile,
            BulletCollisionUtil.CollisionScan scan) {
        if (level == null || level.isClientSide() || scan == null) {
            return null;
        }
        return findCoinHit(level, projectile, scan);
    }

    @Nullable
    private static CoinHit findCoinHit(Level level, @Nullable Entity projectile,
            BulletCollisionUtil.CollisionScan scan) {
        if (level == null || scan == null) {
            return null;
        }
        if (scan.beamCandidates() != null) return scan.beamCoinHit();
        Vec3 start = scan.start();
        Vec3 end = scan.clippedEnd();
        AABB bounds = projectile == null ? new AABB(start, start).inflate(BulletKinematicsUtil.ENTITY_SIZE / 2.0D)
                : projectile.getBoundingBox();
        AABB search = bounds.expandTowards(scan.movement()).inflate(1.0D);
        List<CoinEntity> coins = level.getEntitiesOfClass(CoinEntity.class, search,
                coin -> coin != projectile && !coin.isRemoved());
        return findBeamCoinHit(coins, start, end);
    }

    @Nullable
    public static CoinHit findBeamCoinHit(List<? extends Entity> candidates, Vec3 start, Vec3 end) {
        CoinHit nearest = null;
        double closestDistance = 0.0D;
        for (Entity candidate : candidates) {
            if (!(candidate instanceof CoinEntity coin) || coin.isRemoved()) continue;
            Vec3 hit = RayTraceUtil.clipLegacyEntityBounds(coin.getBoundingBox().inflate(COIN_HITBOX_INFLATE), start, end);
            if (hit == null) {
                continue;
            }
            double distanceSqr = start.distanceToSqr(hit);
            double distance = RayTraceUtil.legacyEntityHitDistance(distanceSqr);
            if (distance < closestDistance || closestDistance == 0.0D) {
                nearest = new CoinHit(coin, hit, distanceSqr);
                closestDistance = distance;
            }
        }
        return nearest;
    }

    @Nullable
    private static Entity chooseTarget(Level level, CoinEntity coin, @Nullable Entity owner, Vec3 origin) {
        AABB search = new AABB(origin, origin).inflate(TARGET_RANGE);
        Entity[] nearest = new Entity[4];
        double[] distances = new double[4];
        for (Entity candidate : level.getEntitiesOfClass(Entity.class, search)) {
            if (candidate == owner || candidate.isRemoved()) {
                continue;
            }
            float dx = (float) (candidate.getX() - coin.getX());
            float dy = (float) (candidate.getY() - coin.getY());
            float dz = (float) (candidate.getZ() - coin.getZ());
            double distance = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (distance > TARGET_RANGE) {
                continue;
            }
            int category = candidate instanceof CoinEntity ? 0 : candidate instanceof Player ? 1
                    : candidate instanceof Monster ? 2 : candidate instanceof LivingEntity ? 3 : -1;
            if (category >= 0 && (distances[category] == 0.0D || distance < distances[category])) {
                nearest[category] = candidate;
                distances[category] = distance;
            }
        }
        for (Entity target : nearest) {
            if (target != null) return target;
        }
        return null;
    }

    private static Vec3 redirectDirection(Level level, @Nullable Entity target, Vec3 origin) {
        if (target != null) {
            return new Vec3(target.getX() - origin.x,
                    target.getY() + target.getBbHeight() / 2.0D - origin.y, target.getZ() - origin.z);
        }
        return new Vec3(level.random.nextGaussian() * 0.5D, -1.0D,
                level.random.nextGaussian() * 0.5D);
    }

    public record CoinHit(CoinEntity coin, Vec3 location, double distanceSqr) {
    }

    private Ni4NiCoinRicochetUtil() {
    }
}
