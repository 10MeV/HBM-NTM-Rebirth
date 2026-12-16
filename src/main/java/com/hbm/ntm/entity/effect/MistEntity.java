package com.hbm.ntm.entity.effect;

import com.hbm.handler.radiation.ChunkRadiationManager;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.trait.FlammableFluidTrait;
import com.hbm.ntm.fluid.trait.SimpleFluidTraits;
import com.hbm.ntm.fluid.trait.VentRadiationFluidTrait;
import com.hbm.ntm.particle.ParticleUtil;
import com.hbm.ntm.registry.ModEntityTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import java.util.List;

public class MistEntity extends Entity {
    private boolean remoteChunkLoading;
    private static final EntityDataAccessor<Integer> FLUID_ID =
            SynchedEntityData.defineId(MistEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> AREA_WIDTH =
            SynchedEntityData.defineId(MistEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> AREA_HEIGHT =
            SynchedEntityData.defineId(MistEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> MAX_AGE =
            SynchedEntityData.defineId(MistEntity.class, EntityDataSerializers.INT);

    public MistEntity(EntityType<? extends MistEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        noCulling = true;
        setNoGravity(true);
    }

    public MistEntity(Level level) {
        this(ModEntityTypes.MIST.get(), level);
    }

    public static MistEntity create(Level level, double x, double y, double z, FluidType fluid,
            float width, float height, int duration) {
        MistEntity entity = new MistEntity(level);
        entity.setPos(x, y, z);
        entity.setFluidType(fluid);
        entity.setArea(width, height);
        entity.setDuration(duration);
        return entity;
    }

    @Override
    public void onAddedToWorld() {
        super.onAddedToWorld();
        if (remoteChunkLoading) com.hbm.ntm.entity.logic.ExplosionChunkLoading.keepEntityChunkLoaded(this);
    }

    public MistEntity enableRemoteChunkLoading() {
        remoteChunkLoading = true;
        return this;
    }

    public boolean isRemoteChunkLoading() {
        return remoteChunkLoading;
    }

    @Override
    public void remove(RemovalReason reason) {
        com.hbm.ntm.entity.logic.ExplosionChunkLoading.releaseEntityChunk(this);
        super.remove(reason);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            spawnClientParticles();
            return;
        }
        if (tickCount >= getMaxAge()) discard();
        if (remoteChunkLoading) com.hbm.ntm.entity.logic.ExplosionChunkLoading.keepEntityChunkLoaded(this);

        FluidType type = getFluidType();
        releaseVentRadiation(type);

        double intensity = 1.0D - (double) tickCount / (double) getMaxAge();
        if (type.hasTrait(FlammableFluidTrait.class) && isOnFire()) {
            level().explode(this, getX(), getY() + getAreaHeight() / 2.0D, getZ(), (float) intensity * 15.0F,
                    true, Level.ExplosionInteraction.BLOCK);
            discard();
            return;
        }

        List<Entity> affected = level().getEntities(this, area());
        for (Entity entity : affected) {
            affect(type, entity, intensity);
        }
    }

    public MistEntity setFluidType(FluidType fluid) {
        entityData.set(FLUID_ID, fluid == null ? HbmFluids.NONE.getId() : fluid.getId());
        return this;
    }

    public FluidType getFluidType() {
        return HbmFluids.fromId(entityData.get(FLUID_ID));
    }

    public MistEntity setArea(float width, float height) {
        entityData.set(AREA_WIDTH, Math.max(0.0F, width));
        entityData.set(AREA_HEIGHT, Math.max(0.0F, height));
        refreshDimensions();
        return this;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return EntityDimensions.scalable(getAreaWidth(), getAreaHeight());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (AREA_WIDTH.equals(key) || AREA_HEIGHT.equals(key)) refreshDimensions();
    }

    public float getAreaWidth() {
        return entityData.get(AREA_WIDTH);
    }

    public float getAreaHeight() {
        return entityData.get(AREA_HEIGHT);
    }

    public MistEntity setDuration(int duration) {
        entityData.set(MAX_AGE, Math.max(1, duration));
        return this;
    }

    public int getMaxAge() {
        return entityData.get(MAX_AGE);
    }

    public AABB area() {
        float width = getAreaWidth();
        float height = getAreaHeight();
        return new AABB(getX() - width, getY(), getZ() - width,
                getX(), getY() + height, getZ());
    }

    private void releaseVentRadiation(FluidType type) {
        VentRadiationFluidTrait trait = type.getTrait(VentRadiationFluidTrait.class);
        if (trait != null) {
            ChunkRadiationManager.proxy.incrementRad(level(), blockPosition(), trait.getRadiationPerMb() * 2.0F);
        }
    }

    private void affect(FluidType type, Entity entity, double intensity) {
        com.hbm.ntm.fluid.HbmFluidContactEffects.affectMist(type, entity, intensity);
        if (type == HbmFluids.ENDERJUICE && entity instanceof LivingEntity living) {
            teleportRandomly(living);
        }
    }

    @Override
    public void move(MoverType type, Vec3 movement) {
    }

    @Override
    public void push(double x, double y, double z) {
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean displayFireAnimation() {
        return false;
    }

    private void teleportRandomly(LivingEntity living) {
        com.hbm.ntm.fluid.HbmFluidTeleportEffects.teleportRandomly(living, getX(), getY(), getZ(), random);
    }

    private void spawnClientParticles() {
        FluidType type = getFluidType();
        if (type == HbmFluids.NONE) {
            return;
        }

        AABB area = area();
        for (int i = 0; i < 2; i++) {
            double x = area.minX + random.nextDouble() * area.getXsize();
            double y = area.minY + random.nextDouble() * area.getYsize();
            double z = area.minZ + random.nextDouble() * area.getZsize();
            ParticleUtil.spawnFluidMist(level(), x, y, z, 50 + level().random.nextInt(10), type.getColor());
        }
    }

    public static SprayStyle getStyleFromType(FluidType type) {
        if (type == null) {
            return SprayStyle.NULL;
        }
        if (type.hasTrait(SimpleFluidTraits.Viscous.class)) {
            return SprayStyle.NULL;
        }
        if (type.hasTrait(SimpleFluidTraits.Gaseous.class)
                || type.hasTrait(SimpleFluidTraits.GaseousAtRoomTemperature.class)) {
            return SprayStyle.GAS;
        }
        if (type.hasTrait(SimpleFluidTraits.Liquid.class)) {
            return SprayStyle.MIST;
        }
        return SprayStyle.NULL;
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(FLUID_ID, HbmFluids.NONE.getId());
        entityData.define(AREA_WIDTH, 0.0F);
        entityData.define(AREA_HEIGHT, 0.0F);
        entityData.define(MAX_AGE, 150);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return com.hbm.ntm.util.HbmModelRenderDistances.shouldRenderAtSqrDistance(distance);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        remoteChunkLoading = tag.getBoolean("remoteChunkLoading");
        setFluidType(HbmFluids.fromId(tag.getInt("type")));
        setArea(tag.getFloat("width"), tag.getFloat("height"));
        if (tag.contains("maxAge")) {
            setDuration(tag.getInt("maxAge"));
        }
        tickCount = tag.getInt("age");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (remoteChunkLoading) tag.putBoolean("remoteChunkLoading", true);
        tag.putInt("type", getFluidType().getId());
        tag.putFloat("width", getAreaWidth());
        tag.putFloat("height", getAreaHeight());
        tag.putInt("maxAge", getMaxAge());
        tag.putInt("age", tickCount);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    public enum SprayStyle {
        MIST,
        GAS,
        NULL
    }
}
