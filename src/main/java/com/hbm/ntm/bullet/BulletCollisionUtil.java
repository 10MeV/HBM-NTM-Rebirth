package com.hbm.ntm.bullet;

import com.hbm.ntm.util.RayTraceUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Iterator;
import java.util.NoSuchElementException;

public final class BulletCollisionUtil {
    public static final double ENTITY_SEARCH_INFLATE = 1.0D;
    public static final double ENTITY_HITBOX_INFLATE = (double) 0.3F;

    public static CollisionScan scan(BulletConfig config, Level level, @Nullable Entity projectile,
            @Nullable Entity shooter, Vec3 position, Vec3 motion, int ticksInAir) {
        return scan(config, level, projectile, shooter, position, motion, ticksInAir, 0.0F);
    }

    public static CollisionScan scan(BulletConfig config, Level level, @Nullable Entity projectile,
            @Nullable Entity shooter, Vec3 position, Vec3 motion, int ticksInAir, double acceleration) {
        AABB bounds = projectile == null ? defaultBounds(position) : projectile.getBoundingBox();
        return scan(config, level, projectile, shooter, bounds, position, motion, ticksInAir, acceleration);
    }

    public static CollisionScan scan(BulletConfig config, Level level, @Nullable Entity projectile,
            @Nullable Entity shooter, AABB projectileBounds, Vec3 position, Vec3 motion, int ticksInAir) {
        return scan(config, level, projectile, shooter, projectileBounds, position, motion, ticksInAir, 0.0F);
    }

    public static CollisionScan scan(BulletConfig config, Level level, @Nullable Entity projectile,
            @Nullable Entity shooter, AABB projectileBounds, Vec3 position, Vec3 motion, int ticksInAir,
            double acceleration) {
        if (config == null || level == null || position == null || motion == null) {
            return CollisionScan.NONE;
        }

        Vec3 movement = BulletKinematicsUtil.movementDelta(config, motion, acceleration);
        return scanMovement(config, level, projectile, shooter, projectileBounds, position, movement,
                ticksInAir, config.selfDamageDelay());
    }

    /** Beam heading already contains its source range, independently of bullet velocity. */
    public static CollisionScan scanBeam(BulletConfig config, Level level, @Nullable Entity projectile,
            @Nullable Entity shooter, AABB projectileBounds, Vec3 position, Vec3 movement) {
        AABB bounds = projectileBounds == null ? defaultBounds(position) : projectileBounds;
        Vec3 end = position.add(movement);
        BlockCollision block = config.spectral() ? null : findBlockHit(level, projectile, position, end);
        Vec3 rayEnd = block == null ? end : block.location();
        AABB search = bounds.expandTowards(movement).inflate(ENTITY_SEARCH_INFLATE);
        List<Entity> candidates = level.isClientSide() || !config.impactsEntities() ? List.of()
                : new ArrayList<>(projectile == null ? level.getEntitiesOfClass(Entity.class, search)
                        : level.getEntities(projectile, search, entity -> true));
        Ni4NiCoinRicochetUtil.CoinHit coin = Ni4NiCoinRicochetUtil.findBeamCoinHit(candidates, position, rayEnd);
        List<EntityCollision> hits = new ArrayList<>();
        if (!config.penetrates()) {
            for (Entity candidate : candidates) {
                EntityCollision hit = intersectBeamCandidate(candidate, shooter, position, rayEnd);
                if (hit != null) hits.add(hit);
            }
        }
        EntityCollision nearest = config.penetrates() ? null : nearest(hits);
        PrimaryHit primary = nearest != null ? PrimaryHit.ENTITY : block != null ? PrimaryHit.BLOCK : PrimaryHit.MISS;
        return new CollisionScan(position, end, rayEnd, movement, block, Collections.unmodifiableList(hits), nearest,
                primary, nearest != null ? nearest.location() : block == null ? null : block.location(),
                Collections.unmodifiableList(candidates), rayEnd, coin);
    }

    /** Source checks each candidate only after the preceding onImpact (and nested beams) returns. */
    public static Iterable<EntityCollision> beamEntityHits(CollisionScan scan, @Nullable Entity shooter) {
        if (scan.beamCandidates() == null) return scan.entityHits();
        return () -> new Iterator<>() {
            private int index;
            private EntityCollision next;

            @Override
            public boolean hasNext() {
                while (next == null && index < scan.beamCandidates().size()) {
                    Entity candidate = scan.beamCandidates().get(index++);
                    EntityCollision hit = intersectBeamCandidate(candidate, shooter, scan.start(), scan.beamRayEnd());
                    if (hit != null && (scan.beamCoinHit() == null
                            || RayTraceUtil.legacyEntityHitDistance(hit.distanceSqr())
                            < RayTraceUtil.legacyEntityHitDistance(scan.beamCoinHit().distanceSqr()))) {
                        next = hit;
                    }
                }
                return next != null;
            }

            @Override
            public EntityCollision next() {
                if (!hasNext()) throw new NoSuchElementException();
                EntityCollision result = next;
                next = null;
                return result;
            }
        };
    }

    @Nullable
    private static EntityCollision intersectBeamCandidate(Entity entity, @Nullable Entity shooter,
            Vec3 start, Vec3 end) {
        if (entity == shooter || !entity.isPickable() || !entity.isAlive()) return null;
        Vec3 point = RayTraceUtil.clipLegacyEntityBounds(entity.getBoundingBox().inflate(ENTITY_HITBOX_INFLATE), start, end);
        return point == null ? null : new EntityCollision(entity, point, start.distanceToSqr(point));
    }

    /** ThrowableNT freezes the candidate list and ray, but reads each entity after the preceding impact. */
    public static Iterable<EntityCollision> projectileEntityHits(CollisionScan scan, @Nullable Entity shooter) {
        ProjectileCandidates candidates = scan.projectileCandidates();
        if (candidates == null) return scan.entityHits();
        return () -> new Iterator<>() {
            private int index;
            private EntityCollision next;

            @Override
            public boolean hasNext() {
                while (next == null && index < candidates.entities().size()) {
                    Entity entity = candidates.entities().get(index++);
                    if (canHit(entity, null, shooter, candidates.ticksInAir(), candidates.selfDamageDelay())) {
                        Vec3 point = RayTraceUtil.clipLegacyEntityBounds(
                                entity.getBoundingBox().inflate(ENTITY_HITBOX_INFLATE), scan.start(), scan.clippedEnd());
                        if (point != null) next = new EntityCollision(entity, point, scan.start().distanceToSqr(point));
                    }
                }
                return next != null;
            }

            @Override
            public EntityCollision next() {
                if (!hasNext()) throw new NoSuchElementException();
                EntityCollision result = next;
                next = null;
                return result;
            }
        };
    }

    private static CollisionScan scanMovement(BulletConfig config, Level level, @Nullable Entity projectile,
            @Nullable Entity shooter, AABB projectileBounds, Vec3 position, Vec3 movement, int ticksInAir,
            int selfDamageDelay) {
        AABB bounds = projectileBounds == null ? defaultBounds(position) : projectileBounds;
        Vec3 end = position.add(movement);
        BlockCollision blockHit = config.spectral() ? null : findBlockHit(level, projectile, position, end);
        Vec3 clippedEnd = blockHit == null ? end : blockHit.location();
        boolean entities = !level.isClientSide() && config.impactsEntities();
        ProjectileCandidates candidates = entities && config.penetrates()
                ? new ProjectileCandidates(findEntityCandidates(level, projectile, bounds, movement), ticksInAir,
                        selfDamageDelay) : null;
        List<EntityCollision> entityHits = !entities || config.penetrates() ? Collections.emptyList()
                : findEntityHits(level, projectile, shooter, bounds, position, clippedEnd, movement, ticksInAir,
                        selfDamageDelay);
        EntityCollision nearest = config.penetrates() ? null : nearest(entityHits);
        PrimaryHit primary = nearest != null ? PrimaryHit.ENTITY : blockHit != null ? PrimaryHit.BLOCK : PrimaryHit.MISS;
        Vec3 primaryLocation = nearest != null ? nearest.location() : blockHit != null ? blockHit.location() : null;
        return new CollisionScan(position, end, clippedEnd, movement, blockHit,
                Collections.unmodifiableList(entityHits), nearest, primary, primaryLocation,
                null, null, null, candidates);
    }

    @Nullable
    public static BlockCollision findBlockHit(Level level, @Nullable Entity projectile, Vec3 start, Vec3 end) {
        if (level == null || start == null || end == null) {
            return null;
        }

        BlockHitResult hit = level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, projectile));
        if (hit.getType() == HitResult.Type.MISS) {
            return null;
        }

        boolean portal = level.getBlockState(hit.getBlockPos()).is(Blocks.NETHER_PORTAL);
        return new BlockCollision(hit, hit.getLocation(), hit.getBlockPos(), hit.getDirection(), portal);
    }

    public static List<EntityCollision> findEntityHits(Level level, @Nullable Entity projectile,
            @Nullable Entity shooter, AABB projectileBounds, Vec3 start, Vec3 end, Vec3 movement, int ticksInAir,
            int selfDamageDelay) {
        if (level == null || projectileBounds == null || start == null || end == null || movement == null) {
            return Collections.emptyList();
        }

        List<Entity> candidates = findEntityCandidates(level, projectile, projectileBounds, movement);
        List<EntityCollision> hits = new ArrayList<>();
        for (Entity entity : candidates) {
            if (!canHit(entity, projectile, shooter, ticksInAir, selfDamageDelay)) continue;
            Vec3 hit = RayTraceUtil.clipLegacyEntityBounds(entity.getBoundingBox().inflate(ENTITY_HITBOX_INFLATE), start, end);
            if (hit != null) {
                hits.add(new EntityCollision(entity, hit, start.distanceToSqr(hit)));
            }
        }
        return hits.isEmpty() ? Collections.emptyList() : Collections.unmodifiableList(hits);
    }

    private static List<Entity> findEntityCandidates(Level level, @Nullable Entity projectile, AABB bounds,
            Vec3 movement) {
        AABB search = bounds.expandTowards(movement).inflate(ENTITY_SEARCH_INFLATE);
        return Collections.unmodifiableList(new ArrayList<>(projectile == null
                ? level.getEntitiesOfClass(Entity.class, search, entity -> true)
                : level.getEntities(projectile, search, entity -> true)));
    }

    private static boolean canHit(Entity entity, @Nullable Entity projectile, @Nullable Entity shooter,
            int ticksInAir, int selfDamageDelay) {
        return entity != null
                && entity != projectile
                && entity.isPickable()
                && (entity != shooter || ticksInAir >= selfDamageDelay)
                && entity.isAlive();
    }

    @Nullable
    private static EntityCollision nearest(List<EntityCollision> hits) {
        EntityCollision nearest = null;
        double nearestDistance = 0.0D;
        for (EntityCollision hit : hits) {
            double distance = RayTraceUtil.legacyEntityHitDistance(hit.distanceSqr());
            if (distance < nearestDistance || nearestDistance == 0.0D) {
                nearest = hit;
                nearestDistance = distance;
            }
        }
        return nearest;
    }

    private static AABB defaultBounds(Vec3 position) {
        double half = BulletKinematicsUtil.ENTITY_SIZE * 0.5D;
        return new AABB(position.x - half, position.y - half, position.z - half,
                position.x + half, position.y + half, position.z + half);
    }

    public enum PrimaryHit {
        MISS,
        BLOCK,
        ENTITY
    }

    public record CollisionScan(Vec3 start, Vec3 end, Vec3 clippedEnd, Vec3 movement, @Nullable BlockCollision blockHit,
            List<EntityCollision> entityHits, @Nullable EntityCollision nearestEntityHit, PrimaryHit primaryHit,
            @Nullable Vec3 primaryLocation, @Nullable List<Entity> beamCandidates,
            @Nullable Vec3 beamRayEnd, @Nullable Ni4NiCoinRicochetUtil.CoinHit beamCoinHit,
            @Nullable ProjectileCandidates projectileCandidates) {
        public CollisionScan(Vec3 start, Vec3 end, Vec3 clippedEnd, Vec3 movement, @Nullable BlockCollision blockHit,
                List<EntityCollision> entityHits, @Nullable EntityCollision nearestEntityHit, PrimaryHit primaryHit,
                @Nullable Vec3 primaryLocation, @Nullable List<Entity> beamCandidates,
                @Nullable Vec3 beamRayEnd, @Nullable Ni4NiCoinRicochetUtil.CoinHit beamCoinHit) {
            this(start, end, clippedEnd, movement, blockHit, entityHits, nearestEntityHit, primaryHit, primaryLocation,
                    beamCandidates, beamRayEnd, beamCoinHit, null);
        }
        public CollisionScan(Vec3 start, Vec3 end, Vec3 clippedEnd, Vec3 movement, @Nullable BlockCollision blockHit,
                List<EntityCollision> entityHits, @Nullable EntityCollision nearestEntityHit, PrimaryHit primaryHit,
                @Nullable Vec3 primaryLocation) {
            this(start, end, clippedEnd, movement, blockHit, entityHits, nearestEntityHit, primaryHit, primaryLocation,
                    null, null, null);
        }
        public static final CollisionScan NONE = new CollisionScan(Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, Vec3.ZERO,
                null, Collections.emptyList(), null, PrimaryHit.MISS, null);
    }

    public record ProjectileCandidates(List<Entity> entities, int ticksInAir, int selfDamageDelay) {
    }

    public record BlockCollision(BlockHitResult hit, Vec3 location, net.minecraft.core.BlockPos blockPos,
            net.minecraft.core.Direction side, boolean portal) {
    }

    public record EntityCollision(Entity entity, Vec3 location, double distanceSqr) {
    }

    private BulletCollisionUtil() {
    }
}
