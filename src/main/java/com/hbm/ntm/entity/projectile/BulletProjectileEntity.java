package com.hbm.ntm.entity.projectile;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.entity.RadarContext;
import com.hbm.ntm.api.entity.RadarDetectable;
import com.hbm.ntm.bullet.BulletBehaviorTag;
import com.hbm.ntm.bullet.BulletCollisionUtil;
import com.hbm.ntm.bullet.BulletConfig;
import com.hbm.ntm.bullet.BulletConfigSyncRegistry;
import com.hbm.ntm.bullet.BulletDamageUtil;
import com.hbm.ntm.bullet.BulletFlightVisualUtil;
import com.hbm.ntm.bullet.BulletHomingStateUtil;
import com.hbm.ntm.bullet.BulletKinematicsUtil;
import com.hbm.ntm.bullet.BulletLaunchUtil;
import com.hbm.ntm.bullet.BulletPersistenceUtil;
import com.hbm.ntm.bullet.BulletPlink;
import com.hbm.ntm.bullet.BulletProjectileHitUtil;
import com.hbm.ntm.bullet.BulletProjectileTickUtil;
import com.hbm.ntm.bullet.BulletSpecialSpawnUtil;
import com.hbm.ntm.bullet.BulletStuckStateUtil;
import com.hbm.ntm.bullet.BulletSyncedState;
import com.hbm.ntm.bullet.BulletTauTrailUtil;
import com.hbm.ntm.bullet.BulletUpdateBehaviorUtil;
import com.hbm.ntm.bullet.Ni4NiCoinRicochetUtil;
import com.hbm.ntm.registry.ModEntityTypes;
import com.hbm.ntm.sound.LegacySoundPlayer;
import com.hbm.ntm.util.TrackerUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.world.ForgeChunkManager;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.entity.IEntityAdditionalSpawnData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

public class BulletProjectileEntity extends Entity implements RadarDetectable, IEntityAdditionalSpawnData {
    private static final EntityDataAccessor<Integer> CONFIG_ID =
            SynchedEntityData.defineId(BulletProjectileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> STYLE =
            SynchedEntityData.defineId(BulletProjectileEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> TRAIL =
            SynchedEntityData.defineId(BulletProjectileEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> HOMING_TARGET =
            SynchedEntityData.defineId(BulletProjectileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> STUCK_IN =
            SynchedEntityData.defineId(BulletProjectileEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> IN_GROUND =
            SynchedEntityData.defineId(BulletProjectileEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Long> BEAM_LENGTH =
            SynchedEntityData.defineId(BulletProjectileEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> OWNER_ID =
            SynchedEntityData.defineId(BulletProjectileEntity.class, EntityDataSerializers.INT);

    private BulletConfig config;
    private UUID ownerUuid;
    @Nullable private Entity sednaLockonTarget;
    private int ticksInAir;
    private int ticksInGround;
    public int throwableShake;
    private BlockPos stuckBlockPos;
    private BlockState stuckBlockState;
    private boolean hasTauTrailNodes;
    private boolean enteredPortal;
    private int ricochets;
    private double acceleration;
    private final List<BulletTauTrailUtil.TauTrailNode> tauTrailNodes = new ArrayList<>();
    private double prevTauRenderX;
    private double prevTauRenderY;
    private double prevTauRenderZ;
    private boolean hasTauRenderPosition;
    private int turnProgress;
    private boolean clientTeleportInterpolation;
    @Nullable private Vec3 terminalTracerPosition;
    private double syncPosX;
    private double syncPosY;
    private double syncPosZ;
    private double syncYaw;
    private double syncPitch;
    private double velocityX;
    private double velocityY;
    private double velocityZ;
    private double previousClientVisualSpeed;
    private double clientVisualSpeed;
    private double legacyMovementSpeed;
    private long forcedChunk = Long.MIN_VALUE;
    private boolean remoteChunkLoading;
    private int visualOnlyBeamTicks;
    private boolean beamInitialized;
    private Vec3 beamMovement;
    @Nullable private Vec3 beamMuzzleOffset;
    @Nullable private net.minecraft.world.item.Item beamEmitterItem;
    private int beamEmitterConfigIndex;
    @Nullable private net.minecraft.util.RandomSource launchRandom;
    public float overrideDamage;

    public BulletProjectileEntity(EntityType<? extends BulletProjectileEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public BulletProjectileEntity(Level level) {
        this(ModEntityTypes.BULLET_PROJECTILE.get(), level);
    }

    public static BulletProjectileEntity fromLaunchPlan(Level level, BulletLaunchUtil.LaunchPlan plan,
            @Nullable Entity shooter) {
        BulletProjectileEntity bullet = new BulletProjectileEntity(level);
        bullet.applyLaunchPlan(plan);
        bullet.setOwner(shooter);
        return bullet;
    }

    /** Final damage must be assigned before the legacy beam constructor's immediate hitscan. */
    public static BulletProjectileEntity fromLaunchPlan(Level level, BulletLaunchUtil.LaunchPlan plan,
            @Nullable Entity shooter, float damage) {
        BulletProjectileEntity bullet = fromLaunchPlan(level, plan, shooter);
        bullet.overrideDamage = damage;
        bullet.initializeBeamAtSpawn();
        return bullet;
    }

    public boolean beamInitialized() {
        return beamInitialized;
    }

    @Nullable
    public Vec3 beamMovement() {
        return beamMovement;
    }

    @Nullable
    public net.minecraft.world.item.Item beamEmitterItem() {
        return beamEmitterItem;
    }

    public int beamEmitterConfigIndex() {
        return beamEmitterConfigIndex;
    }

    public BulletProjectileEntity withBeamEmitter(net.minecraft.world.item.Item item, int configIndex) {
        if (beamMuzzleOffset != null) {
            beamEmitterItem = item;
            beamEmitterConfigIndex = configIndex;
        }
        return this;
    }

    /** User-requested visual binding; the server's original hitscan stays fixed. */
    @Nullable
    public Vec3 beamVisualOrigin(float partialTick) {
        if (beamMuzzleOffset == null || !(getOwner() instanceof LivingEntity owner) || owner.isRemoved()) {
            return null;
        }
        return BulletLaunchUtil.sednaMuzzlePosition(owner.getEyePosition(partialTick),
                owner.getViewYRot(partialTick), owner.getViewXRot(partialTick),
                beamMuzzleOffset.x, beamMuzzleOffset.y, beamMuzzleOffset.z);
    }

    private void initializeBeamAtSpawn() {
        BulletConfig currentConfig = config();
        if (beamInitialized || level().isClientSide() || currentConfig == null
                || currentConfig.plink() != BulletPlink.ENERGY || visualOnlyBeamTicks > 0) {
            return;
        }
        beamInitialized = true;
        BulletProjectileTickUtil.TickResult result = BulletProjectileTickUtil.initializeBeamAtSpawn(
                currentConfig, this, getOwner(), projectileRandom(), overrideDamage);
        setBeamLength(result.beamLength());
        applyPortalState(result);
        applyEntityHitState(result.hit());
        spawnRequestedProjectiles(result);
        Ni4NiCoinRicochetUtil.apply(this, currentConfig, result, overrideDamage);
    }

    public static boolean spawn(Level level, BulletSpecialSpawnUtil.SpawnRequest request) {
        if (level == null || request == null || level.isClientSide()) {
            return false;
        }
        BulletLaunchUtil.LaunchPlan plan = request.launchPlan();
        if (plan == null || !plan.valid()) {
            return false;
        }
        BulletProjectileEntity bullet = fromLaunchPlan(level, plan, request.shooter(), request.overrideDamage());
        return level.addFreshEntity(bullet);
    }

    public static int spawnAll(Level level, List<BulletSpecialSpawnUtil.SpawnRequest> requests) {
        if (level == null || requests == null || requests.isEmpty() || level.isClientSide()) {
            return 0;
        }
        int spawned = 0;
        for (BulletSpecialSpawnUtil.SpawnRequest request : requests) {
            if (spawn(level, request)) {
                spawned++;
            }
        }
        return spawned;
    }

    public static boolean spawnVisualOnlyBeam(Level level, BulletLaunchUtil.LaunchPlan plan, double beamLength) {
        if (level == null || plan == null || !plan.valid() || level.isClientSide()) {
            return false;
        }
        BulletConfig config = plan.config();
        if (config == null || config.plink() != BulletPlink.ENERGY) {
            return false;
        }
        BulletProjectileEntity bullet = fromLaunchPlan(level, plan, null);
        bullet.visualOnlyBeamTicks = Math.max(1, config.maxAge() + 2);
        bullet.setBeamLength(beamLength);
        return level.addFreshEntity(bullet);
    }

    public void applyLaunchPlan(BulletLaunchUtil.LaunchPlan plan) {
        if (plan == null || !plan.valid()) {
            discard();
            return;
        }
        setConfig(plan.config());
        launchRandom = plan.projectileRandom();
        beamMovement = plan.beamMovement();
        beamMuzzleOffset = plan.beamMuzzleOffset();
        setPos(plan.position().x, plan.position().y, plan.position().z);
        setDeltaMovement(plan.motion());
        if (plan.config() != null && plan.config().plink() == BulletPlink.ENERGY) {
            setBeamLength(BulletProjectileTickUtil.LEGACY_BEAM_RANGE);
        }
        setYRot(plan.yaw());
        setXRot(plan.pitch());
        yRotO = plan.yaw();
        xRotO = plan.pitch();
    }

    /** Only remote parent payloads opt in; shared ammunition configuration remains unchanged. */
    public void enableRemoteChunkLoading() {
        remoteChunkLoading = true;
    }

    public boolean keepsChunkLoaded() {
        BulletConfig currentConfig = config();
        return remoteChunkLoading || currentConfig != null && currentConfig.chunkloads();
    }

    @Override
    public void onAddedToWorld() {
        super.onAddedToWorld();
        forceCurrentChunkIfConfigured(config());
    }

    @Override
    public void tick() {
        Vec3 previousPosition = position();
        BulletConfig currentConfig = config();
        if (currentConfig == null) {
            discardWithLegacyTeleport();
            return;
        }

        // NT checks before its superclass; MK4 checks after the completed throwable tick.
        if (!level().isClientSide() && !currentConfig.hasBehavior(BulletBehaviorTag.SEDNA_PROJECTILE)
                && visualOnlyBeamTicks <= 0) {
            if (currentConfig.maxAge() == 0) {
                BulletUpdateBehaviorUtil.KnownUpdateResult update =
                        BulletUpdateBehaviorUtil.applyKnownPreMoveUpdate(currentConfig, this, getOwner(),
                                getDeltaMovement(), homingTarget(), previousPosition, acceleration, overrideDamage);
                setDeltaMovement(update.motion());
                setHomingTarget(update.homingTarget());
                acceleration = update.acceleration();
                discard();
                return;
            }
            if (tickCount > currentConfig.maxAge()) discard();
        }
        super.tick();

        if (throwableShake > 0) {
            throwableShake--;
        }
        if (level().isClientSide()) {
            tickClientServerInterpolationOnly(currentConfig, previousPosition);
            return;
        }
        if (visualOnlyBeamTicks > 0) {
            visualOnlyBeamTicks--;
            if (visualOnlyBeamTicks <= 0) {
                discardWithLegacyTeleport();
            }
            return;
        }
        if (inGround()) {
            if (BulletStuckStateUtil.sameLegacyStuckBlock(level(), stuckBlockPos, stuckBlockState)) {
                ticksInGround++;
                forceCurrentChunkIfConfigured(currentConfig);
                if (BulletStuckStateUtil.shouldDespawnInGround(ticksInGround)) {
                    applyLegacyExplosionDeath();
                }
                if (usesCompletedTickExpiry(currentConfig) && tickCount > currentConfig.maxAge()) {
                    applyLegacyExplosionDeath();
                }
                applyCompletedTickUpdates(currentConfig, previousPosition);
                return;
            }
            releaseFromGround();
            BulletUpdateBehaviorUtil.KnownPostMoveResult releasedLockOn =
                    BulletUpdateBehaviorUtil.applyKnownPostMoveUpdate(currentConfig, this, getOwner(),
                            homingTarget(), position(), getDeltaMovement(), acceleration);
            setDeltaMovement(releasedLockOn.motion());
            syncLegacyLockOnRotation(currentConfig, releasedLockOn.homingTarget());
            if (usesCompletedTickExpiry(currentConfig) && tickCount > currentConfig.maxAge()) {
                applyLegacyExplosionDeath();
            }
            applyCompletedTickUpdates(currentConfig, previousPosition);
            return;
        }

        int activeTicksInAir = ticksInAir + 1;
        BulletProjectileTickUtil.TickResult result = BulletProjectileTickUtil.applyEntityTick(currentConfig, this,
                getOwner(), homingTarget(), tickCount, activeTicksInAir, hasTauTrailNodes, previousPosition,
                projectileRandom(), overrideDamage, inGround(), acceleration, beamLength());
        ticksInAir = activeTicksInAir;
        acceleration = result.acceleration();
        if (currentConfig.plink() == BulletPlink.ENERGY) {
            setBeamLength(result.beamLength());
        }

        setPos(result.nextPosition().x, result.nextPosition().y, result.nextPosition().z);
        setDeltaMovement(result.nextMotion());
        updateRotationFromMovement(position().subtract(previousPosition));
        forceCurrentChunkIfConfigured(currentConfig);
        if (result.hit().blockHit().ricocheted()
                && !currentConfig.hasBehavior(BulletBehaviorTag.SHREDDER_RICOCHET)
                && !currentConfig.hasBehavior(BulletBehaviorTag.STANDARD_RICOCHET)) {
            TrackerUtil.sendTeleport(this);
        }
        setHomingTarget(result.homingTarget());
        syncLegacyLockOnRotation(currentConfig, result.homingTarget());
        hasTauTrailNodes = hasTauTrailNodes || result.tauTrail().appended();
        appendTauTrailNode(result.tauTrail());
        enteredPortal |= result.enteredPortal();
        applyPortalState(result);
        applyEntityHitState(result.hit());
        boolean exceededRicochetLimit = applyRicochetState(currentConfig, result.hit());
        if (exceededRicochetLimit && result.hit().scan().blockHit() != null) {
            Vec3 hitPosition = result.hit().scan().blockHit().location();
            setPos(hitPosition.x, hitPosition.y, hitPosition.z);
        }
        spawnRequestedProjectiles(result);
        if (!beamInitialized && currentConfig.plink() == BulletPlink.ENERGY) {
            beamInitialized = true;
            Ni4NiCoinRicochetUtil.apply(this, currentConfig, result, overrideDamage);
        }

        if (usesCompletedTickExpiry(currentConfig) && tickCount > currentConfig.maxAge()) {
            applyLegacyExplosionDeath();
        } else if ((result.discardProjectile() || exceededRicochetLimit) && !isRemoved()) {
            discardWithLegacyTeleport();
        }
        applyCompletedTickUpdates(currentConfig, previousPosition);
    }

    private static boolean usesCompletedTickExpiry(BulletConfig config) {
        return config.hasBehavior(BulletBehaviorTag.SEDNA_PROJECTILE);
    }

    private void applyCompletedTickUpdates(BulletConfig config, Vec3 previousPosition) {
        legacyMovementSpeed = position().subtract(previousPosition).length();
        if (config.hasBehavior(BulletBehaviorTag.ROCKET_ACCELERATE)
                || config.hasBehavior(BulletBehaviorTag.ROCKET_STEER)) {
            BulletUpdateBehaviorUtil.KnownPostMoveResult rocket =
                    BulletUpdateBehaviorUtil.applyRocketUpdate(config, this, getOwner(), acceleration);
            acceleration = rocket.acceleration();
            setDeltaMovement(rocket.motion());
        }
        BulletUpdateBehaviorUtil.applyCoilBreakInPath(config, level(), previousPosition, position());
        BulletUpdateBehaviorUtil.applyFireExtinguisherWaterUpdate(config, this);
        BulletUpdateBehaviorUtil.applyChargeHookUpdate(config, this, getOwner());
        BulletUpdateBehaviorUtil.applyAirdropFlare(config, this, getOwner());
    }

    private void syncLegacyLockOnRotation(BulletConfig config, @Nullable Entity target) {
        if (!level().isClientSide() && config.hasBehavior(BulletBehaviorTag.SEDNA_PROJECTILE)
                && config.plink() != BulletPlink.ENERGY && !inGround()
                && target != null && !target.isRemoved()) {
            // The legacy tracker forced its next rotation update by changing lastYaw.
            TrackerUtil.sendTeleport(this);
        }
    }

    private void tickClientServerInterpolationOnly(BulletConfig currentConfig, Vec3 previousPosition) {
        Vec3 motion = getDeltaMovement();
        BulletTauTrailUtil.TauTrailAppend tauTrail =
                BulletTauTrailUtil.appendClientNode(currentConfig, true, hasTauTrailNodes, motion);
        hasTauTrailNodes = hasTauTrailNodes || tauTrail.appended();
        appendTauTrailNode(tauTrail);
        interpolateClientPosition(previousPosition, currentConfig);

        Vec3 currentPosition = position();
        BulletFlightVisualUtil.spawnFlamethrowerTrail(currentConfig, level(), currentPosition);
        BulletFlightVisualUtil.spawnFireExtinguisherTrail(currentConfig, level(), currentPosition, motion, projectileRandom());
        BulletFlightVisualUtil.spawnVanillaTrail(currentConfig, level(), previousPosition, currentPosition);
        applyCompletedTickUpdates(currentConfig, previousPosition);
    }

    private void interpolateClientPosition(Vec3 previousPosition, BulletConfig currentConfig) {
        if (turnProgress > 0) {
            double interpX = getX() + (syncPosX - getX()) / (double) turnProgress;
            double interpY = getY() + (syncPosY - getY()) / (double) turnProgress;
            double interpZ = getZ() + (syncPosZ - getZ()) / (double) turnProgress;
            double deltaYaw = Mth.wrapDegrees(syncYaw - (double) getYRot());
            setYRot((float) ((double) getYRot() + deltaYaw / (double) turnProgress));
            setXRot((float) ((double) getXRot() + (syncPitch - (double) getXRot()) / (double) turnProgress));
            turnProgress--;
            setPos(interpX, interpY, interpZ);
        } else {
            setPos(getX(), getY(), getZ());
        }

        Vec3 currentPosition = position();
        Vec3 movement = currentPosition.subtract(previousPosition);
        previousClientVisualSpeed = clientVisualSpeed;
        clientVisualSpeed = movement.length();
        legacyMovementSpeed = clientVisualSpeed;
        if (currentConfig.hasBehavior(BulletBehaviorTag.SEDNA_MOVEMENT_ROTATION)) {
            updateRotationFromMovement(movement);
        }
    }

    /** A terminal teleport may be followed by removal before even one client tick. */
    public boolean hasPendingLegacyTerminalTracer() {
        BulletConfig currentConfig = config();
        return level().isClientSide() && hasLegacyBulletTracer(currentConfig)
                && clientTeleportInterpolation && turnProgress > 0
                && position().distanceToSqr(syncPosX, syncPosY, syncPosZ) > 1.0E-14D;
    }

    private boolean hasLegacyBulletTracer(@Nullable BulletConfig currentConfig) {
        int trail = Byte.toUnsignedInt(trailId());
        return currentConfig != null
                && currentConfig.hasBehavior(BulletBehaviorTag.SEDNA_PROJECTILE)
                && currentConfig.plink() != BulletPlink.ENERGY && styleId() == 0
                && trail >= com.hbm.ntm.bullet.LegacySednaBulletAppearance.STANDARD
                && trail <= com.hbm.ntm.bullet.LegacySednaBulletAppearance.FLECHETTE;
    }

    /** Visual-only continuation after removal: no entity tick, impacts, particles or world updates. */
    public boolean advanceLegacyTerminalTracer() {
        if (!level().isClientSide() || turnProgress <= 0 || config() == null) return false;
        setOldPosAndRot();
        interpolateClientPosition(position(), config());
        return true;
    }

    @Nullable
    public BulletConfig config() {
        if (config == null) {
            config = BulletConfigSyncRegistry.pullConfig(configId()).orElse(null);
            // setConfig runs on the server; the client resolves CONFIG_ID lazily, so apply render flags here too.
            if (config != null && (config.plink() == BulletPlink.ENERGY
                    || config.hasBehavior(BulletBehaviorTag.CHARGE_HOOK_STICK))) {
                noCulling = true;
            }
        }
        return config;
    }

    public int configId() {
        return entityData.get(CONFIG_ID);
    }

    public byte styleId() {
        return entityData.get(STYLE);
    }

    public byte trailId() {
        return entityData.get(TRAIL);
    }

    public boolean enteredPortal() {
        return enteredPortal;
    }

    public boolean inGround() {
        return entityData.get(IN_GROUND);
    }

    public int getStuckIn() {
        return entityData.get(STUCK_IN);
    }

    public double beamLength() {
        return Double.longBitsToDouble(entityData.get(BEAM_LENGTH));
    }

    private void setBeamLength(double beamLength) {
        entityData.set(BEAM_LENGTH, Double.doubleToRawLongBits(beamLength));
    }

    public void setStuckIn(int side) {
        entityData.set(STUCK_IN, (byte) side);
    }

    public void getStuck(BlockPos pos, @Nullable Direction side) {
        if (pos == null) {
            return;
        }
        stuckBlockPos = pos.immutable();
        stuckBlockState = level().getBlockState(stuckBlockPos);
        entityData.set(IN_GROUND, true);
        setDeltaMovement(Vec3.ZERO);
        setStuckIn(BulletStuckStateUtil.legacySide(side));
        TrackerUtil.sendTeleport(this);
    }

    public void getStuck(int x, int y, int z, int side) {
        getStuck(new BlockPos(x, y, z), Direction.from3DDataValue(side));
    }

    public List<BulletTauTrailUtil.TauTrailNode> tauTrailNodes() {
        return Collections.unmodifiableList(tauTrailNodes);
    }

    public void updateTauTrailRenderPosition(double x, double y, double z) {
        if (!hasTauRenderPosition) {
            prevTauRenderX = x;
            prevTauRenderY = y;
            prevTauRenderZ = z;
            hasTauRenderPosition = true;
            return;
        }
        double deltaX = prevTauRenderX - x;
        double deltaY = prevTauRenderY - y;
        double deltaZ = prevTauRenderZ - z;
        if (deltaX != 0.0D || deltaY != 0.0D || deltaZ != 0.0D) {
            for (int i = 0; i < tauTrailNodes.size(); i++) {
                BulletTauTrailUtil.TauTrailNode node = tauTrailNodes.get(i);
                tauTrailNodes.set(i, new BulletTauTrailUtil.TauTrailNode(
                        node.offset().add(deltaX, deltaY, deltaZ), node.weight()));
            }
        }
        prevTauRenderX = x;
        prevTauRenderY = y;
        prevTauRenderZ = z;
    }

    public void setConfig(@Nullable BulletConfig config) {
        this.config = config;
        BulletSyncedState state = BulletConfigSyncRegistry.syncedState(config);
        entityData.set(CONFIG_ID, state.configId());
        entityData.set(STYLE, state.styleByte());
        entityData.set(TRAIL, state.trailByte());
        if (config != null && (config.plink() == BulletPlink.ENERGY
                || config.hasBehavior(BulletBehaviorTag.CHARGE_HOOK_STICK))) {
            noCulling = true;
        }
    }

    @Nullable
    public Entity getOwner() {
        if (level() instanceof ServerLevel serverLevel) {
            return ownerUuid == null ? null : serverLevel.getEntity(ownerUuid);
        }
        int ownerId = entityData.get(OWNER_ID);
        return ownerId < 0 ? null : level().getEntity(ownerId);
    }

    public void setOwner(@Nullable Entity owner) {
        ownerUuid = owner == null ? null : owner.getUUID();
        entityData.set(OWNER_ID, owner == null ? -1 : owner.getId());
    }

    @Override
    public String getRadarName() {
        return "radar.target.artillery";
    }

    @Override
    public int getBlipLevel() {
        return RadarDetectable.ARTY;
    }

    @Override
    public boolean canBeSeenBy(RadarContext radar) {
        BulletConfig currentConfig = config();
        return currentConfig != null && currentConfig.hasBehavior(BulletBehaviorTag.ARTILLERY_RADAR_TARGET);
    }

    @Override
    public boolean paramsApplicable(RadarScanParams params) {
        return params.scanShells();
    }

    @Override
    public boolean suppliesRedstone(RadarScanParams params) {
        return getDeltaMovement().y < 0.0D;
    }

    @Nullable
    private Entity homingTarget() {
        // MK4 stored an Entity reference, independently of NT's integer tag/zero sentinel.
        if (config() != null && config().hasBehavior(BulletBehaviorTag.SEDNA_PROJECTILE)) {
            return sednaLockonTarget;
        }
        int targetId = entityData.get(HOMING_TARGET);
        if (targetId == BulletHomingStateUtil.NO_TARGET_ID || !(level() instanceof ServerLevel serverLevel)) {
            return null;
        }
        Entity target = serverLevel.getEntity(targetId);
        return target != null && (config().hasBehavior(BulletBehaviorTag.SEDNA_PROJECTILE)
                ? !target.isRemoved() : target.isAlive()) ? target : null;
    }

    private void setHomingTarget(@Nullable Entity target) {
        sednaLockonTarget = target;
        entityData.set(HOMING_TARGET, BulletHomingStateUtil.targetId(target));
    }

    /** JetpackGuns.fireRocket starts the ML motor at the legacy accel value 4. */
    public void launchFromJetpack(@Nullable Entity target) {
        acceleration = 4;
        if (target != null) setHomingTargetEntity(target);
    }

    public void setHomingTargetEntity(@Nullable Entity target) {
        setHomingTarget(target);
    }

    private void applyEntityHitState(BulletProjectileHitUtil.HitApplication hit) {
        if (hit == null || hit.entityHits().isEmpty()) {
            return;
        }
        if (hit.overrideDamageChanged()) {
            overrideDamage = hit.nextOverrideDamage();
        }
        for (BulletProjectileHitUtil.EntityHitApplication entityHit : hit.entityHits()) {
            BulletDamageUtil.EntityHitResult result = entityHit.result();
            if (result.resetHomingTarget()) {
                entityData.set(HOMING_TARGET, BulletHomingStateUtil.NO_TARGET_ID);
            }
        }
    }

    private boolean applyRicochetState(BulletConfig currentConfig, BulletProjectileHitUtil.HitApplication hit) {
        if (currentConfig == null || hit == null || !hit.blockHit().ricocheted()) {
            return false;
        }
        if (currentConfig.hasBehavior(BulletBehaviorTag.SHREDDER_RICOCHET)
                || currentConfig.hasBehavior(BulletBehaviorTag.STANDARD_RICOCHET)) return false;
        ricochets++;
        return currentConfig.maxRicochetCount() > 0 && ricochets > currentConfig.maxRicochetCount();
    }

    /** XFactory12ga performs its count/death/reflect/teleport inside the callback, before remaining movement. */
    public void applyLegacyShredderRicochetState(BulletConfig currentConfig, Vec3 hitPosition,
            Vec3 reflectedMotion, boolean reflected) {
        if (reflected) ricochets++;
        if (!reflected || ricochets > currentConfig.maxRicochetCount()) {
            setPos(hitPosition.x, hitPosition.y, hitPosition.z);
            discard();
            TrackerUtil.sendTeleport(this);
        }
        if (reflected) {
            setDeltaMovement(reflectedMotion);
            setPos(hitPosition.x, hitPosition.y, hitPosition.z);
            TrackerUtil.sendTeleport(this);
        }
    }

    /** Standard MK4 plays its ricochet sound after reflection, before moving to the hit. */
    public void applyLegacyStandardRicochetState(BulletConfig currentConfig, Vec3 hitPosition,
            Vec3 reflectedMotion, boolean reflected) {
        if (reflected) ricochets++;
        if (!reflected || ricochets > currentConfig.maxRicochetCount()) {
            setPos(hitPosition.x, hitPosition.y, hitPosition.z);
            discard();
            TrackerUtil.sendTeleport(this);
        }
        if (reflected) {
            setDeltaMovement(reflectedMotion);
            LegacySoundPlayer.playSoundAtEntity(this, "hbm:weapon.ricochet", SoundSource.PLAYERS, 0.25F, 1.0F);
            setPos(hitPosition.x, hitPosition.y, hitPosition.z);
            TrackerUtil.sendTeleport(this);
        }
    }

    /** Source standard hit changes bullet.damage before setDead and death effects. */
    public void applyLegacyStandardEntityHitState(@Nullable Vec3 hitPosition, float damage, boolean terminate) {
        overrideDamage = damage;
        if (terminate) {
            if (hitPosition != null) setPos(hitPosition.x, hitPosition.y, hitPosition.z);
            discard();
            TrackerUtil.sendTeleport(this);
        }
    }

    /** Lego explosions call setDead without first moving the projectile to the hit. */
    public void applyLegacyExplosionDeath() {
        discard();
        TrackerUtil.sendTeleport(this);
    }

    /** Explosive bullets keep their source death position; only their tracer reaches the known impact. */
    public void applyLegacyExplosionDeath(Vec3 hitPosition) {
        if (hasLegacyBulletTracer(config())) terminalTracerPosition = hitPosition;
        applyLegacyExplosionDeath();
    }

    private void applyPortalState(BulletProjectileTickUtil.TickResult result) {
        if (result == null || !result.enteredPortal() || result.hit().scan().blockHit() == null) {
            return;
        }
        handleInsidePortal(result.hit().scan().blockHit().blockPos());
    }

    private void spawnRequestedProjectiles(BulletProjectileTickUtil.TickResult result) {
        if (level().isClientSide() || result == null || result.spawnRequests().isEmpty()) {
            return;
        }
        spawnAll(level(), result.spawnRequests());
    }

    private void releaseFromGround() {
        entityData.set(IN_GROUND, false);
        setDeltaMovement(BulletStuckStateUtil.releasedMotion(getDeltaMovement(), projectileRandom()));
        ticksInGround = 0;
        ticksInAir = 0;
    }

    /** Continues the constructor's random stream after a staged Sedna launch plan. */
    public net.minecraft.util.RandomSource projectileRandom() {
        return launchRandom == null ? random : launchRandom;
    }

    private void updateRotationFromMovement(Vec3 movement) {
        boolean sedna = config().hasBehavior(BulletBehaviorTag.SEDNA_PROJECTILE);
        if (movement == null || (sedna ? !(movement.lengthSqr() > 0.0D) : movement.lengthSqr() <= 1.0E-7D)
                || inGround() || onGround()) {
            return;
        }
        if (sedna) {
            float horizontal = (float) Math.sqrt(movement.x * movement.x + movement.z * movement.z);
            setYRot((float) (Math.atan2(movement.x, movement.z) * 180.0D / Math.PI));
            setXRot((float) (Math.atan2(movement.y, (double) horizontal) * 180.0D / Math.PI));
        } else {
            double horizontal = Math.sqrt(movement.x * movement.x + movement.z * movement.z);
            setYRot((float) (Mth.atan2(movement.x, movement.z) * Mth.RAD_TO_DEG));
            setXRot((float) (Mth.atan2(movement.y, horizontal) * Mth.RAD_TO_DEG));
        }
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

    private void appendTauTrailNode(BulletTauTrailUtil.TauTrailAppend tauTrail) {
        if (tauTrail == null || tauTrail.node() == null) {
            return;
        }
        tauTrailNodes.add(tauTrail.node());
        if (tauTrail.requestIgnoreFrustum()) {
            noCulling = true;
        }
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(CONFIG_ID, BulletSyncedState.EMPTY.configId());
        entityData.define(STYLE, BulletSyncedState.EMPTY.styleByte());
        entityData.define(TRAIL, BulletSyncedState.EMPTY.trailByte());
        entityData.define(HOMING_TARGET, BulletHomingStateUtil.NO_TARGET_ID);
        entityData.define(STUCK_IN, (byte) BulletStuckStateUtil.LEGACY_DEFAULT_STUCK_SIDE);
        entityData.define(IN_GROUND, false);
        entityData.define(BEAM_LENGTH, Double.doubleToRawLongBits(0.0D));
        entityData.define(OWNER_ID, -1);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        discard();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public void remove(RemovalReason reason) {
        // Modern removal drops the tracker synchronously. MK4's terminal
        // teleport must reach its viewers before that happens, for every
        // callback (including those that call discard directly).
        if (!level().isClientSide() && !isRemoved() && reason.shouldDestroy()
                && config() != null && config().hasBehavior(BulletBehaviorTag.SEDNA_PROJECTILE)) {
            if (terminalTracerPosition != null) TrackerUtil.sendTeleport(this, terminalTracerPosition);
            else TrackerUtil.sendTeleport(this);
        }
        clearForcedChunk();
        super.remove(reason);
    }

    @Override
    public boolean shouldBeSaved() {
        return BulletPersistenceUtil.shouldSaveProjectile(config());
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return com.hbm.ntm.util.HbmModelRenderDistances.shouldRenderAtSqrDistance(distance);
    }

    /**
     * {@code EntityBulletBaseMK4#setDead()} forced a tracker teleport before
     * removal so one-tick projectiles could render their terminal position.
     */
    private void discardWithLegacyTeleport() {
        if (!level().isClientSide() && !isRemoved()
                && (config() == null || !config().hasBehavior(BulletBehaviorTag.SEDNA_PROJECTILE))) {
            TrackerUtil.sendTeleport(this);
        }
        discard();
    }

    /** Source EntityBulletBaseMK4 tracer-speed interpolation, maintained only by the client movement path. */
    public double legacyInterpolatedClientVisualSpeed(float partialTick) {
        return Mth.lerp(Mth.clamp(partialTick, 0.0F, 1.0F), previousClientVisualSpeed, clientVisualSpeed);
    }

    public double legacyMovementSpeed() {
        return legacyMovementSpeed;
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
        clientTeleportInterpolation = teleport;
        setDeltaMovement(velocityX, velocityY, velocityZ);
    }

    @Override
    public double getPassengersRidingOffset() {
        return BulletKinematicsUtil.ENTITY_SIZE * 0.5D;
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public void writeSpawnData(FriendlyByteBuf buffer) {
        boolean beam = config() != null && config().plink() == BulletPlink.ENERGY;
        buffer.writeBoolean(beam);
        if (beam) {
            buffer.writeDouble(beamLength());
            buffer.writeFloat(getYRot());
            buffer.writeFloat(getXRot());
            Vec3 heading = beamMovement != null ? beamMovement : getDeltaMovement();
            buffer.writeDouble(heading.x);
            buffer.writeDouble(heading.y);
            buffer.writeDouble(heading.z);
            buffer.writeBoolean(beamMuzzleOffset != null);
            if (beamMuzzleOffset != null) {
                buffer.writeDouble(beamMuzzleOffset.x);
                buffer.writeDouble(beamMuzzleOffset.y);
                buffer.writeDouble(beamMuzzleOffset.z);
                buffer.writeVarInt(beamEmitterItem == null ? 0 : net.minecraft.world.item.Item.getId(beamEmitterItem));
                buffer.writeVarInt(beamEmitterConfigIndex);
            }
        }
    }

    @Override
    public void readSpawnData(FriendlyByteBuf buffer) {
        beamMuzzleOffset = null;
        beamEmitterItem = null;
        beamEmitterConfigIndex = 0;
        if (buffer.readBoolean()) {
            setBeamLength(buffer.readDouble());
            setYRot(buffer.readFloat());
            setXRot(buffer.readFloat());
            yRotO = getYRot();
            xRotO = getXRot();
            beamMovement = new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
            if (buffer.readBoolean()) {
                beamMuzzleOffset = new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
                int emitterId = buffer.readVarInt();
                if (emitterId != 0) beamEmitterItem = net.minecraft.world.item.Item.byId(emitterId);
                beamEmitterConfigIndex = buffer.readVarInt();
            }
            noCulling = true;
        }
    }

    private void forceCurrentChunk() {
        if (isRemoved() || !(level() instanceof ServerLevel serverLevel)) {
            return;
        }
        ChunkPos chunk = chunkPosition();
        long packed = chunk.toLong();
        if (forcedChunk == packed) {
            return;
        }
        clearForcedChunk();
        ForgeChunkManager.forceChunk(serverLevel, HbmNtm.MOD_ID, this, chunk.x, chunk.z, true, true);
        forcedChunk = packed;
    }

    private void forceCurrentChunkIfConfigured(BulletConfig currentConfig) {
        if (remoteChunkLoading || currentConfig != null && currentConfig.chunkloads()) {
            forceCurrentChunk();
        }
    }

    private void clearForcedChunk() {
        if (forcedChunk == Long.MIN_VALUE || !(level() instanceof ServerLevel serverLevel)) {
            forcedChunk = Long.MIN_VALUE;
            return;
        }
        ChunkPos chunk = new ChunkPos(forcedChunk);
        ForgeChunkManager.forceChunk(serverLevel, HbmNtm.MOD_ID, this, chunk.x, chunk.z, false, true);
        forcedChunk = Long.MIN_VALUE;
    }
}
