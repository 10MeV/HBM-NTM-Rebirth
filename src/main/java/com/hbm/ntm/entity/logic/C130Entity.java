package com.hbm.ntm.entity.logic;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.entity.item.ParachuteCrateEntity;
import com.hbm.ntm.explosion.vnt.ExplosionVnt;
import com.hbm.ntm.itempool.HbmItemPoolIds;
import com.hbm.ntm.itempool.HbmItemPoolRegistry;
import com.hbm.ntm.particle.LegacyParticleCreators;
import com.hbm.ntm.particle.ParticleUtil;
import com.hbm.ntm.radiation.ModDamageSources;
import com.hbm.ntm.registry.ModEntityTypes;
import com.hbm.ntm.sound.LegacySoundPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.world.ForgeChunkManager;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkHooks;

/** Source-backed EntityC130 / EntityPlaneBase transport plane for 26mm airdrop flares. */
public class C130Entity extends Entity {
    public static final int LIFETIME = 200;
    private static final EntityDataAccessor<Float> HEALTH =
            SynchedEntityData.defineId(C130Entity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Byte> PAYLOAD =
            SynchedEntityData.defineId(C130Entity.class, EntityDataSerializers.BYTE);
    private int flightTicks;
    private long forcedChunk = Long.MIN_VALUE;
    private float health = 50.0F;
    private int turnProgress;
    private double syncPosX, syncPosY, syncPosZ, syncYaw, syncPitch;
    private double velocityX, velocityY, velocityZ;

    public C130Entity(EntityType<? extends C130Entity> type, Level level) {
        super(type, level);
        noCulling = true;
    }

    public C130Entity(Level level) {
        this(ModEntityTypes.C130.get(), level);
    }

    public static C130Entity create(Level level, double targetX, double targetY, double targetZ, Payload payload) {
        C130Entity plane = new C130Entity(level);
        plane.configureAirdrop(targetX, targetY, targetZ, payload);
        return plane;
    }

    /** EntityC130.fac: initial ticket uses the target chunk before assigning motion. */
    public void configureAirdrop(double targetX, double targetY, double targetZ, Payload payload) {
        Vec3 direction = new com.hbm.ntm.util.Vec3NT(level().random.nextDouble() - 0.5D, 0.0D,
                level().random.nextDouble() - 0.5D).normalize().scale(2.0D);
        setPayload(payload);
        moveTo(targetX - direction.x * 100.0D, targetY + 100.0D, targetZ - direction.z * 100.0D, 0.0F, 0.0F);
        forceChunkAt((int) (targetX / 16.0D), (int) (targetZ / 16.0D));
        setDeltaMovement(direction.x, 0.0D, direction.z);
        updateRotationFromMotion();
    }

    @Override
    public void tick() {
        if (level().isClientSide()) health = entityData.get(HEALTH);
        else entityData.set(HEALTH, health);
        xo = xOld = getX();
        yo = yOld = getY();
        zo = zOld = getZ();
        if (level().isClientSide()) {
            if (turnProgress > 0) {
                double x = getX() + (syncPosX - getX()) / (double) turnProgress;
                double y = getY() + (syncPosY - getY()) / (double) turnProgress;
                double z = getZ() + (syncPosZ - getZ()) / (double) turnProgress;
                double yaw = Mth.wrapDegrees(syncYaw - (double) getYRot());
                setYRot((float) ((double) getYRot() + yaw / (double) turnProgress));
                setXRot((float) ((double) getXRot() + (syncPitch - (double) getXRot()) / (double) turnProgress));
                turnProgress--;
                setPos(x, y, z);
            } else {
                setPos(getX(), getY(), getZ());
            }
            startClientLoopSound();
            return;
        }

        flightTicks++;

        Vec3 motion = getDeltaMovement();
        setPos(getX() + motion.x, getY() + motion.y, getZ() + motion.z);
        updateRotationFromMotion();
        if (health() <= 0.0F) {
            if (tickCrash()) return;
        } else {
            setDeltaMovement(getDeltaMovement().x, 0.0D, getDeltaMovement().z);
        }
        if (flightTicks > LIFETIME) {
            discard();
        }
        forceCurrentChunk();
        if (flightTicks == LIFETIME / 2 && health() > 0.0F) {
            dropPayload();
        }
    }

    private void dropPayload() {
        if (!(level() instanceof ServerLevel serverLevel)) {
            return;
        }
        ParachuteCrateEntity crate = new ParachuteCrateEntity(serverLevel);
        Vec3 motion = getDeltaMovement();
        crate.setPos(getX() - motion.x * 7.0D, getY() - 10.0D, getZ() - motion.z * 7.0D);
        Vec3 origin = crate.position();
        if (payload() == Payload.SUPPLIES) {
            for (int i = 0; i < 5; i++) {
                crate.addItem(HbmItemPoolRegistry.getStack(serverLevel, HbmItemPoolIds.POOL_SUPPLIES, origin));
            }
        } else if (payload() == Payload.WEAPONS) {
            for (int i = 0, amount = 1 + random.nextInt(2); i < amount; i++) {
                crate.addItem(HbmItemPoolRegistry.getStack(serverLevel, HbmItemPoolIds.POOL_WEAPONS, origin));
            }
            for (int i = 0; i < 6; i++) {
                crate.addItem(HbmItemPoolRegistry.getStack(serverLevel, HbmItemPoolIds.POOL_AMMO, origin));
            }
        }
        level().addFreshEntity(crate);
    }

    private boolean tickCrash() {
        Vec3 motion = getDeltaMovement().add(0.0D, -0.025D, 0.0D);
        setDeltaMovement(motion);
        for (int i = 0; i < 10; i++) {
            ParticleUtil.spawnGasFlame(level(), getX() + random.nextGaussian() * 0.5D - motion.x * 2.0D,
                    getY() + random.nextGaussian() * 0.5D - motion.y * 2.0D,
                    getZ() + random.nextGaussian() * 0.5D - motion.z * 2.0D, 0.0D, 0.1D, 0.0D);
        }
        BlockPos pos = new BlockPos((int) getX(), (int) getY(), (int) getZ());
        if (!level().getBlockState(pos).isAir() || getY() < level().getMinBuildHeight()) {
            discard();
            new ExplosionVnt(level(), getX(), getY(), getZ(), 15.0F).makeStandard().explode();
            LegacySoundPlayer.playSoundEffect(level(), getX(), getY(), getZ(), "hbm:entity.planeCrash",
                    SoundSource.BLOCKS, 25.0F, 1.0F);
            return true;
        }
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(ModDamageSources.NUCLEAR_BLAST) || isInvulnerable()) {
            return false;
        }
        if (!isRemoved() && !level().isClientSide() && health > 0.0F) {
            health -= amount;
            if (health <= 0.0F) {
                LegacyParticleCreators.composeSmallExplosion(level(), getX(), getY(), getZ(), 25, 3.5F, 2.0F);
                LegacySoundPlayer.playSoundEffect(level(), getX(), getY(), getZ(), "hbm:entity.planeShotDown",
                        SoundSource.BLOCKS, 25.0F, 1.0F);
            }
        }
        return true;
    }

    @Override
    public boolean isPickable() {
        return health() > 0.0F;
    }

    private void startClientLoopSound() {
        if (health() > 0.0F) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                com.hbm.ntm.client.sound.LegacyMovingEntitySound.startForEntity(
                        com.hbm.ntm.sound.LegacySoundIds.resolveLocation("hbm:entity.bomberLoop"), this, "c130",
                        SoundSource.HOSTILE, 2.0F, 1.0F,
                        entity -> entity instanceof C130Entity plane && plane.health() > 0.0F));
        } else {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    com.hbm.ntm.client.sound.LegacyMovingEntitySound.stop(this, "c130"));
        }
    }

    private void updateRotationFromMotion() {
        Vec3 motion = getDeltaMovement();
        float horizontal = (float) Math.sqrt(motion.x * motion.x + motion.z * motion.z);
        setYRot((float) (Math.atan2(motion.x, motion.z) * 180.0D / Math.PI));
        setXRot((float) (Math.atan2(motion.y, (double) horizontal) * 180.0D / Math.PI) - 90.0F);
        while (getXRot() - xRotO < -180.0F) {
            xRotO -= 360.0F;
        }
        while (getXRot() - xRotO >= 180.0F) xRotO += 360.0F;
        while (getYRot() - yRotO < -180.0F) yRotO -= 360.0F;
        while (getYRot() - yRotO >= 180.0F) yRotO += 360.0F;
    }

    private void forceCurrentChunk() {
        if (isRemoved()) return;
        int chunkX = Mth.floor(getX() / 16.0D);
        int chunkZ = Mth.floor(getZ() / 16.0D);
        forceChunkAt(chunkX, chunkZ);
    }

    private void forceChunkAt(int chunkX, int chunkZ) {
        if (!(level() instanceof ServerLevel serverLevel)) return;
        long packed = ChunkPos.asLong(chunkX, chunkZ);
        if (forcedChunk == packed) return;
        clearForcedChunk();
        ForgeChunkManager.forceChunk(serverLevel, HbmNtm.MOD_ID, this, chunkX, chunkZ, true, true);
        forcedChunk = packed;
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

    public float health() { return health; }
    public Payload payload() { return Payload.byId(entityData.get(PAYLOAD)); }
    public void setPayload(Payload payload) { entityData.set(PAYLOAD, (byte) payload.ordinal()); }

    @Override protected void defineSynchedData() {
        entityData.define(HEALTH, 50.0F);
        entityData.define(PAYLOAD, (byte) Payload.SUPPLIES.ordinal());
    }
    @Override public boolean shouldRenderAtSqrDistance(double distance) {
        return com.hbm.ntm.util.HbmModelRenderDistances.shouldRenderAtSqrDistance(distance);
    }
    @Override public void remove(RemovalReason reason) { super.remove(reason); clearForcedChunk(); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        health = tag.getFloat("health");
        entityData.set(HEALTH, health);
        entityData.set(PAYLOAD, tag.getByte("payload"));
        flightTicks = tag.getInt("flightTicks");
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putFloat("health", health());
        tag.putByte("payload", (byte) payload().ordinal());
        tag.putInt("flightTicks", flightTicks);
    }
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override public void lerpMotion(double x, double y, double z) {
        velocityX = x;
        velocityY = y;
        velocityZ = z;
        setDeltaMovement(x, y, z);
    }

    @Override public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
        syncPosX = x;
        syncPosY = y;
        syncPosZ = z;
        syncYaw = yaw;
        syncPitch = pitch;
        turnProgress = steps;
        setDeltaMovement(velocityX, velocityY, velocityZ);
    }

    public enum Payload {
        SUPPLIES, WEAPONS, A_FUCKING_FUEL_TRUCK;
        static Payload byId(byte id) { return id >= 0 && id < values().length ? values()[id] : SUPPLIES; }
    }
}
