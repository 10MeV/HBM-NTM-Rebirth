package com.hbm.ntm.entity.missile;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.entity.LegacyMissileRadarDetectable;
import com.hbm.ntm.api.entity.LegacyMissileRadarProfile;
import com.hbm.ntm.api.entity.RadarScanner;
import com.hbm.ntm.explosion.ExplosionLarge;
import com.hbm.ntm.particle.ParticleUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.common.world.ForgeChunkManager;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;

public class AntiBallisticMissileEntity extends Entity implements LegacyMissileRadarDetectable {
    private static final double BASE_SPEED = 1.5D;
    private static final double MAX_VELOCITY = 6.0D;
    private static final double TARGET_RANGE = 1_000.0D;
    private static final int ACTIVATION_TICKS = 40;
    private static final int MAX_NO_TARGET_AGE = 600;
    private static final int LEGACY_VOID_HEIGHT = 2_000;

    @Nullable
    private Entity tracking;
    private double velocity;
    private int activationTimer;
    private int turnProgress;
    private double syncPosX, syncPosY, syncPosZ, syncYaw, syncPitch;
    private double velocityX, velocityY, velocityZ;
    private final Set<Long> forcedChunks = new HashSet<>();

    public AntiBallisticMissileEntity(EntityType<? extends AntiBallisticMissileEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noCulling = true;
        setDeltaMovement(0.0D, BASE_SPEED, 0.0D);
    }

    public void configureLaunch(double x, double y, double z) {
        setPos(x, y, z);
        setDeltaMovement(0.0D, BASE_SPEED, 0.0D);
        loadNeighboringChunks();
    }

    public void setTrackingTarget(@Nullable Entity target) {
        tracking = target;
    }

    @Override
    public void onAddedToWorld() {
        super.onAddedToWorld();
        loadNeighboringChunks();
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            // EntityThrowableInterp advances the network position before the ABM trail.
            xo = xOld = getX();
            yo = yOld = getY();
            zo = zOld = getZ();
            tickClientInterpolation();
            spawnContrail();
            updateRotationFromMotion(getDeltaMovement());
            return;
        }

        Vec3 move = getDeltaMovement().scale(velocity);
        HitResult hit = traceBlockHit(move);
        if (hit.getType() != HitResult.Type.MISS) {
            // EntityThrowableNT calls onImpact before its normal movement and does
            // not move onto mop.hitVec.  Before activation the legacy ABM ignores
            // block impacts entirely; once active it explodes at its pre-move pos.
            if (hit instanceof BlockHitResult blockHit
                    && level().getBlockState(blockHit.getBlockPos()).is(Blocks.NETHER_PORTAL)) {
                handleInsidePortal(blockHit.getBlockPos());
            } else if (activationTimer >= ACTIVATION_TICKS) {
                explode(20.0F);
                return;
            }
        }
        setPos(getX() + move.x, getY() + move.y, getZ() + move.z);
        tickServerGuidance();
        // The source height expiry also runs before activation has completed.
        if (getY() > LEGACY_VOID_HEIGHT && (tracking == null || tracking.isRemoved())) {
            discard();
        }
        if (!isRemoved()) {
            loadNeighboringChunks();
        }
        updateRotationFromMotion(getDeltaMovement());
    }

    private HitResult traceBlockHit(Vec3 move) {
        Vec3 start = position();
        Vec3 end = start.add(move);
        return level().clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
    }

    private void tickServerGuidance() {
        if (velocity < MAX_VELOCITY) {
            // Preserve the legacy guard-before-add form.  It may step just above
            // six, which affects both the trace length and predictive intercept.
            velocity += 0.1D;
        }

        if (activationTimer < ACTIVATION_TICKS) {
            activationTimer++;
            // After NBT reload the source resets activation, but only overwrites Y.
            setDeltaMovement(getDeltaMovement().x, BASE_SPEED, getDeltaMovement().z);
            return;
        }

        Entity previous = tracking;
        if (tracking == null || tracking.isRemoved()) {
            targetMissile();
        }
        if (previous == null && tracking != null) {
            ExplosionLarge.spawnShock(level(), getX(), getY(), getZ(), 24, 3.0F);
        }

        if (tracking != null && !tracking.isRemoved()) {
            aimAtTarget();
        } else if (tickCount > MAX_NO_TARGET_AGE) {
            discard();
        }
    }

    private void targetMissile() {
        Entity selected = null;
        // EntityMissileAntiBallistic#targetMissile keeps its legacy initial distance
        // threshold but never writes a newly accepted target's distance back.  As a
        // result, the last eligible radar-cache missile within 1,000 blocks wins;
        // do not substitute a nearest-target search or an unloaded-cache fallback.
        double legacyDistanceThresholdSq = TARGET_RANGE * TARGET_RANGE;
        for (Entity entity : RadarScanner.matchingEntitiesSnapshot()) {
            double distanceSq = entity.distanceToSqr(this);
            if (isRadarCacheMissileTarget(entity) && distanceSq < legacyDistanceThresholdSq) {
                selected = entity;
            }
        }
        tracking = selected;
    }

    private boolean isRadarCacheMissileTarget(@Nullable Entity entity) {
        return entity instanceof MissileEntity missile
                && entity.isAlive()
                && entity.level() == level()
                && missile.radarProfile().canBeSeenBy(null);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return com.hbm.ntm.util.HbmModelRenderDistances.shouldRenderAtSqrDistance(distance);
    }

    private void aimAtTarget() {
        if (tracking == null) {
            return;
        }
        Vec3 delta = tracking.position().subtract(position());
        double distance = delta.length();
        if (distance < 10.0D) {
            explode(15.0F);
            return;
        }

        double intercept = distance / (BASE_SPEED * Math.max(velocity, 0.1D));
        Vec3 targetMotion = new Vec3(tracking.getX() - tracking.xo, tracking.getY() - tracking.yo,
                tracking.getZ() - tracking.zo);
        Vec3 predicted = tracking.position().add(targetMotion.scale(intercept));
        Vec3 motion = predicted.subtract(position());
        if (motion.lengthSqr() > 1.0E-7D) {
            setDeltaMovement(motion.normalize().scale(BASE_SPEED));
        }
    }

    private void explode(float strength) {
        ExplosionLarge.explode(level(), getX(), getY(), getZ(), strength, true, false, false, this);
        discard();
    }

    /**
     * EntityMissileAntiBallistic owns a ticket for the current chunk and all eight
     * neighbours.  It replaces the set on each server tick so guidance, the long
     * ray trace and the target missile never cross into an unloaded edge chunk.
     */
    private void loadNeighboringChunks() {
        if (!(level() instanceof ServerLevel serverLevel)) {
            return;
        }
        clearChunkLoader();
        int centerX = Mth.floor(getX() / 16.0D);
        int centerZ = Mth.floor(getZ() / 16.0D);
        for (int offsetX = -1; offsetX <= 1; offsetX++) {
            for (int offsetZ = -1; offsetZ <= 1; offsetZ++) {
                ChunkPos chunk = new ChunkPos(centerX + offsetX, centerZ + offsetZ);
                ForgeChunkManager.forceChunk(serverLevel, HbmNtm.MOD_ID, this, chunk.x, chunk.z, true, true);
                forcedChunks.add(chunk.toLong());
            }
        }
    }

    private void clearChunkLoader() {
        if (!(level() instanceof ServerLevel serverLevel)) {
            forcedChunks.clear();
            return;
        }
        for (long packed : forcedChunks) {
            ChunkPos chunk = new ChunkPos(packed);
            ForgeChunkManager.forceChunk(serverLevel, HbmNtm.MOD_ID, this, chunk.x, chunk.z, false, true);
        }
        forcedChunks.clear();
    }

    private void spawnContrail() {
        Vec3 motion = getDeltaMovement();
        Vec3 offset = motion.lengthSqr() > 1.0E-7D ? motion.normalize() : Vec3.ZERO;
        ParticleUtil.spawnAbmContrail(level(), getX() - offset.x, getY() - offset.y, getZ() - offset.z);
    }

    @Override
    public void lerpMotion(double x, double y, double z) {
        velocityX = x;
        velocityY = y;
        velocityZ = z;
        setDeltaMovement(x, y, z);
    }

    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
        syncPosX = x;
        syncPosY = y;
        syncPosZ = z;
        syncYaw = yaw;
        syncPitch = pitch;
        turnProgress = steps;
        setDeltaMovement(velocityX, velocityY, velocityZ);
    }

    private void tickClientInterpolation() {
        if (turnProgress <= 0) return;
        double x = getX() + (syncPosX - getX()) / turnProgress;
        double y = getY() + (syncPosY - getY()) / turnProgress;
        double z = getZ() + (syncPosZ - getZ()) / turnProgress;
        setYRot((float) (getYRot() + Mth.wrapDegrees(syncYaw - getYRot()) / turnProgress));
        setXRot((float) (getXRot() + (syncPitch - getXRot()) / turnProgress));
        turnProgress--;
        setPos(x, y, z);
    }

    private void updateRotationFromMotion(Vec3 motion) {
        double horizontal = Math.sqrt(motion.x * motion.x + motion.z * motion.z);
        setYRot((float) Math.toDegrees(Math.atan2(motion.x, motion.z)));
        setXRot((float) Math.toDegrees(Math.atan2(motion.y, horizontal)) - 90.0F);
        while (getXRot() - xRotO < -180.0F) {
            xRotO -= 360.0F;
        }
        while (getXRot() - xRotO >= 180.0F) {
            xRotO += 360.0F;
        }
        while (getYRot() - yRotO < -180.0F) {
            yRotO -= 360.0F;
        }
        while (getYRot() - yRotO >= 180.0F) {
            yRotO += 360.0F;
        }
    }

    @Override
    public LegacyMissileRadarProfile radarProfile() {
        return LegacyMissileRadarProfile.ANTI_BALLISTIC;
    }

    @Override
    public double radarVerticalMotion() {
        return getDeltaMovement().y * velocity;
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        velocity = tag.getDouble("veloc");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putDouble("veloc", velocity);
    }

    @Override
    public void remove(RemovalReason reason) {
        clearChunkLoader();
        super.remove(reason);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
