package com.hbm.ntm.bullet;

import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import com.hbm.ntm.entity.projectile.BulletProjectileEntity;

public final class BulletProjectileHitUtil {
    public static HitApplication applyScannedHits(BulletConfig config, Entity projectile, @Nullable Entity shooter,
            Vec3 motion, int ticksInAir, @Nullable RandomSource random, float overrideDamage, boolean inGround) {
        if (projectile == null) {
            return HitApplication.NONE;
        }
        BulletCollisionUtil.CollisionScan scan =
                BulletCollisionUtil.scan(config, projectile.level(), projectile, shooter,
                        projectile.position(), motion, ticksInAir);
        return applyScannedHits(config, projectile.level(), projectile, shooter, motion, scan, random,
                overrideDamage, inGround, ticksInAir);
    }

    public static HitApplication applyScannedHits(BulletConfig config, Level level, Entity projectile,
            @Nullable Entity shooter, Vec3 motion, BulletCollisionUtil.CollisionScan scan,
            @Nullable RandomSource random, float overrideDamage, boolean inGround) {
        return applyScannedHits(config, level, projectile, shooter, motion, scan, random, overrideDamage, inGround,
                Integer.MAX_VALUE);
    }

    public static HitApplication applyScannedHits(BulletConfig config, Level level, Entity projectile,
            @Nullable Entity shooter, Vec3 motion, BulletCollisionUtil.CollisionScan scan,
            @Nullable RandomSource random, float overrideDamage, boolean inGround, int ticksInAir) {
        if (config == null || level == null || projectile == null || motion == null || scan == null) {
            return HitApplication.NONE;
        }
        RandomSource roll = random == null ? level.random : random;
        Vec3 resultingMotion = motion;
        boolean discardProjectile = false;
        boolean enteredPortal = false;
        boolean overrideDamageChanged = false;
        float currentOverrideDamage = overrideDamage;
        List<EntityHitApplication> entityHits = new ArrayList<>();
        List<BulletSpecialSpawnUtil.SpawnRequest> spawnRequests = new ArrayList<>();
        BulletRicochetUtil.BlockHitResult blockHit = BulletRicochetUtil.BlockHitResult.NONE;

        if (config.penetrates()) {
            Iterable<BulletCollisionUtil.EntityCollision> candidates = config.plink() == BulletPlink.ENERGY
                    ? BulletCollisionUtil.beamEntityHits(scan, shooter)
                    : BulletCollisionUtil.projectileEntityHits(scan, shooter);
            for (BulletCollisionUtil.EntityCollision entityHit : candidates) {
                BulletDamageUtil.EntityHitResult result = BulletDamageUtil.applyEntityHit(config, projectile, shooter,
                        entityHit.entity(), entityHit.location(), roll, currentOverrideDamage, ticksInAir);
                entityHits.add(new EntityHitApplication(entityHit, result));
                collectOrSpawnRequests(config, level, spawnRequests, result.blockImpact().spawnRequests());
                discardProjectile |= result.discardProjectile();
                if (result.overrideDamageChanged()) {
                    currentOverrideDamage = result.nextOverrideDamage();
                    overrideDamageChanged = true;
                }
            }
            BlockApplication block = applyBlockHit(config, level, shooter, motion, scan.blockHit(), roll, inGround,
                    currentOverrideDamage, projectile);
            blockHit = block.result();
            resultingMotion = block.resultingMotion();
            discardProjectile |= blockHit.blockImpact().discardProjectile();
            collectOrSpawnRequests(config, level, spawnRequests, blockHit.blockImpact().spawnRequests());
            enteredPortal = block.enteredPortal();
        } else if (scan.primaryHit() == BulletCollisionUtil.PrimaryHit.ENTITY && scan.nearestEntityHit() != null) {
            BulletCollisionUtil.EntityCollision entityHit = scan.nearestEntityHit();
            BulletDamageUtil.EntityHitResult result = BulletDamageUtil.applyEntityHit(config, projectile, shooter,
                    entityHit.entity(), entityHit.location(), roll, currentOverrideDamage, ticksInAir);
            entityHits.add(new EntityHitApplication(entityHit, result));
            collectOrSpawnRequests(config, level, spawnRequests, result.blockImpact().spawnRequests());
            discardProjectile |= result.discardProjectile();
            if (result.overrideDamageChanged()) {
                currentOverrideDamage = result.nextOverrideDamage();
                overrideDamageChanged = true;
            }
        } else if (scan.primaryHit() == BulletCollisionUtil.PrimaryHit.BLOCK) {
            BlockApplication block = applyBlockHit(config, level, shooter, motion, scan.blockHit(), roll, inGround,
                    overrideDamage, projectile);
            blockHit = block.result();
            resultingMotion = block.resultingMotion();
            discardProjectile |= blockHit.blockImpact().discardProjectile();
            collectOrSpawnRequests(config, level, spawnRequests, blockHit.blockImpact().spawnRequests());
            enteredPortal = block.enteredPortal();
        }

        if ((scan.beamCandidates() != null || scan.projectileCandidates() != null) && config.penetrates()) {
            List<BulletCollisionUtil.EntityCollision> actualHits = new ArrayList<>(entityHits.size());
            for (EntityHitApplication hit : entityHits) actualHits.add(hit.collision());
            scan = new BulletCollisionUtil.CollisionScan(scan.start(), scan.end(), scan.clippedEnd(), scan.movement(),
                    scan.blockHit(), Collections.unmodifiableList(actualHits), scan.nearestEntityHit(), scan.primaryHit(),
                    scan.primaryLocation(), scan.beamCandidates(), scan.beamRayEnd(), scan.beamCoinHit(),
                    scan.projectileCandidates());
        }
        return new HitApplication(scan, Collections.unmodifiableList(entityHits), blockHit, resultingMotion,
                discardProjectile, enteredPortal, Collections.unmodifiableList(spawnRequests),
                currentOverrideDamage, overrideDamageChanged);
    }

    private static void collectOrSpawnRequests(BulletConfig config, Level level,
            List<BulletSpecialSpawnUtil.SpawnRequest> pending, List<BulletSpecialSpawnUtil.SpawnRequest> requests) {
        if (config.plink() == BulletPlink.ENERGY) {
            BulletProjectileEntity.spawnAll(level, requests);
        } else {
            pending.addAll(requests);
        }
    }

    private static BlockApplication applyBlockHit(BulletConfig config, Level level, @Nullable Entity shooter,
            Vec3 motion, @Nullable BulletCollisionUtil.BlockCollision blockHit, RandomSource random,
            boolean inGround) {
        return applyBlockHit(config, level, shooter, motion, blockHit, random, inGround, 0.0F, null);
    }

    private static BlockApplication applyBlockHit(BulletConfig config, Level level, @Nullable Entity shooter,
            Vec3 motion, @Nullable BulletCollisionUtil.BlockCollision blockHit, RandomSource random,
            boolean inGround, float impactDamage, @Nullable Entity projectile) {
        if (blockHit == null) {
            return new BlockApplication(BulletRicochetUtil.BlockHitResult.NONE, motion, false);
        }
        if (blockHit.portal()) {
            return new BlockApplication(BulletRicochetUtil.BlockHitResult.NONE, motion, true);
        }

        BulletRicochetUtil.BlockHitResult result = BulletRicochetUtil.applyBlockHit(config, level,
                blockHit.location(), motion, blockHit.side(), random, shooter, blockHit.blockPos(), inGround,
                impactDamage, projectile);
        return new BlockApplication(result, result.motion(), false);
    }

    public record HitApplication(BulletCollisionUtil.CollisionScan scan, List<EntityHitApplication> entityHits,
            BulletRicochetUtil.BlockHitResult blockHit, Vec3 resultingMotion, boolean discardProjectile,
            boolean enteredPortal, List<BulletSpecialSpawnUtil.SpawnRequest> spawnRequests,
            float nextOverrideDamage, boolean overrideDamageChanged) {
        public static final HitApplication NONE = new HitApplication(BulletCollisionUtil.CollisionScan.NONE,
                Collections.emptyList(), BulletRicochetUtil.BlockHitResult.NONE, Vec3.ZERO, false, false,
                Collections.emptyList(), 0.0F, false);
    }

    public record EntityHitApplication(BulletCollisionUtil.EntityCollision collision,
            BulletDamageUtil.EntityHitResult result) {
    }

    private record BlockApplication(BulletRicochetUtil.BlockHitResult result, Vec3 resultingMotion,
            boolean enteredPortal) {
    }

    private BulletProjectileHitUtil() {
    }
}
