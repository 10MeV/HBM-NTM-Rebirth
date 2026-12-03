package com.hbm.ntm.entity.projectile;

import com.hbm.ntm.util.HbmModelRenderDistances;
import com.hbm.ntm.util.TrackerUtil;
import com.hbm.ntm.util.RayTraceUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import java.util.List;
import java.util.UUID;

public abstract class LegacyThrowableEntity extends Entity {
    protected int ticksInAir;
    protected int ticksInGround;
    protected boolean inGround;
    private UUID ownerUuid;
    private BlockPos stuckBlockPos;
    private Block stuckBlock = Blocks.AIR;

    protected LegacyThrowableEntity(EntityType<?> type, Level level) {
        super(type, level);
        setNoGravity(false);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return HbmModelRenderDistances.shouldRenderAtSqrDistance(distance);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide() && clientUsesServerInterpolationOnly()) {
            tickClientServerInterpolationOnly();
            return;
        }
        if (inGround) {
            if (stuckBlockPos != null && !level().getBlockState(stuckBlockPos).is(stuckBlock)) {
                Vec3 motion = getDeltaMovement();
                inGround = false;
                setDeltaMovement(motion.x * (double) (random.nextFloat() * 0.2F),
                        motion.y * (double) (random.nextFloat() * 0.2F),
                        motion.z * (double) (random.nextFloat() * 0.2F));
                ticksInGround = 0;
                ticksInAir = 0;
                return;
            }
            ticksInGround++;
            if (groundDespawn() > 0 && ticksInGround == groundDespawn()) {
                discard();
            }
            return;
        }

        ticksInAir++;
        Vec3 start = position();
        Vec3 motion = getDeltaMovement();
        Vec3 end = start.add(motion.scale(motionMultiplier()));
        HitResult hit = level().clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (hit.getType() != HitResult.Type.MISS) {
            end = hit.getLocation();
        }

        if (!level().isClientSide() && impactsEntities()) {
            EntityHitResult entityHit = findEntityHit(start, end);
            if (entityHit != null) {
                hit = entityHit;
            }
        }

        if (hit.getType() != HitResult.Type.MISS) {
            if (hit instanceof BlockHitResult blockHit
                    && level().getBlockState(blockHit.getBlockPos()).is(Blocks.NETHER_PORTAL)) {
                handleInsidePortal(blockHit.getBlockPos());
            } else {
                onImpact(hit);
            }
        }

        Vec3 afterImpact = getDeltaMovement();
        if (!onGround()) {
            updateLegacyRotation(afterImpact);
        }
        // The source ray endpoint only limits collision selection. Movement uses
        // the position and motion left by onImpact, including bounce/stick callbacks.
        Vec3 next = position().add(afterImpact.scale(motionMultiplier()));
        setPos(next.x, next.y, next.z);
        boolean water = isInWater();
        if (water) {
            for (int i = 0; i < 4; i++) {
                level().addParticle(ParticleTypes.BUBBLE,
                        getX() - afterImpact.x * 0.25D, getY() - afterImpact.y * 0.25D,
                        getZ() - afterImpact.z * 0.25D, afterImpact.x, afterImpact.y, afterImpact.z);
            }
        }
        Vec3 nextMotion = afterImpact.scale(water ? getWaterDrag() : getAirDrag()).add(0.0D, -getGravityVelocity(), 0.0D);
        setDeltaMovement(nextMotion);
    }

    private void updateLegacyRotation(Vec3 motion) {
        float horizontal = (float) Math.sqrt(motion.x * motion.x + motion.z * motion.z);
        float yaw = (float) (Math.atan2(motion.x, motion.z) * 180.0D / Math.PI);
        float pitch = (float) (Math.atan2(motion.y, (double) horizontal) * 180.0D / Math.PI);
        while (pitch - xRotO < -180.0F) xRotO -= 360.0F;
        while (pitch - xRotO >= 180.0F) xRotO += 360.0F;
        while (yaw - yRotO < -180.0F) yRotO -= 360.0F;
        while (yaw - yRotO >= 180.0F) yRotO += 360.0F;
        setXRot(xRotO + (pitch - xRotO) * 0.2F);
        setYRot(yRotO + (yaw - yRotO) * 0.2F);
    }

    private EntityHitResult findEntityHit(Vec3 start, Vec3 end) {
        AABB sweep = getBoundingBox().expandTowards(getDeltaMovement().scale(motionMultiplier())).inflate(1.0D);
        List<Entity> entities = level().getEntities(this, sweep, entity -> entity.isAlive() && entity.isPickable());
        Entity closest = null;
        Vec3 closestHit = null;
        double closestDistance = 0.0D;
        for (Entity entity : entities) {
            if (entity == getOwner() && ticksInAir < selfDamageDelay()) {
                continue;
            }
            AABB bounds = entity.getBoundingBox().inflate((double) 0.3F);
            Vec3 hit = RayTraceUtil.clipLegacyEntityBounds(bounds, start, end);
            if (hit == null) {
                continue;
            }
            double distance = RayTraceUtil.legacyEntityHitDistance(start.distanceToSqr(hit));
            if (distance < closestDistance || closestDistance == 0.0D) {
                closest = entity;
                closestHit = hit;
                closestDistance = distance;
            }
        }
        return closest == null ? null : new EntityHitResult(closest, closestHit);
    }

    protected Entity getOwner() {
        if (ownerUuid == null || !(level() instanceof ServerLevel serverLevel)) {
            return null;
        }
        return serverLevel.getEntity(ownerUuid);
    }

    protected void setStuckBlock(BlockPos pos) {
        stuckBlockPos = pos.immutable();
        stuckBlock = level().getBlockState(pos).getBlock();
        inGround = true;
        setDeltaMovement(Vec3.ZERO);
        TrackerUtil.sendTeleport(level(), this);
    }

    public void setOwner(Entity owner) {
        ownerUuid = owner == null ? null : owner.getUUID();
    }

    protected boolean impactsEntities() {
        return true;
    }

    protected int selfDamageDelay() {
        return 5;
    }

    protected double motionMultiplier() {
        return 1.0D;
    }

    protected float getAirDrag() {
        return 0.99F;
    }

    protected float getWaterDrag() {
        return 0.8F;
    }

    protected double getGravityVelocity() {
        return 0.03D;
    }

    protected int groundDespawn() {
        return 1200;
    }

    protected boolean clientUsesServerInterpolationOnly() {
        return false;
    }

    protected void tickClientServerInterpolationOnly() {
    }

    protected abstract void onImpact(HitResult hit);

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        ticksInAir = tag.getInt("ticksInAir");
        ticksInGround = tag.getInt("ticksInGround");
        inGround = tag.getBoolean("inGround");
        ownerUuid = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        if (tag.contains("xTile")) {
            stuckBlockPos = new BlockPos(tag.getInt("xTile"), tag.getInt("yTile"), tag.getInt("zTile"));
            ResourceLocation id = ResourceLocation.tryParse(tag.getString("stuckBlock"));
            stuckBlock = id == null ? Blocks.AIR : BuiltInRegistries.BLOCK.getOptional(id).orElse(Blocks.AIR);
        } else {
            stuckBlockPos = null;
            stuckBlock = Blocks.AIR;
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("ticksInAir", ticksInAir);
        tag.putInt("ticksInGround", ticksInGround);
        tag.putBoolean("inGround", inGround);
        if (ownerUuid != null) {
            tag.putUUID("Owner", ownerUuid);
        }
        if (stuckBlockPos != null) {
            tag.putInt("xTile", stuckBlockPos.getX());
            tag.putInt("yTile", stuckBlockPos.getY());
            tag.putInt("zTile", stuckBlockPos.getZ());
            tag.putString("stuckBlock", BuiltInRegistries.BLOCK.getKey(stuckBlock).toString());
        }
    }

    protected static int hitBlockX(HitResult hit) {
        return hit instanceof BlockHitResult blockHit ? blockHit.getBlockPos().getX() : (int) Math.floor(hit.getLocation().x);
    }

    protected static int hitBlockY(HitResult hit) {
        return hit instanceof BlockHitResult blockHit ? blockHit.getBlockPos().getY() : (int) Math.floor(hit.getLocation().y);
    }

    protected static int hitBlockZ(HitResult hit) {
        return hit instanceof BlockHitResult blockHit ? blockHit.getBlockPos().getZ() : (int) Math.floor(hit.getLocation().z);
    }
}
