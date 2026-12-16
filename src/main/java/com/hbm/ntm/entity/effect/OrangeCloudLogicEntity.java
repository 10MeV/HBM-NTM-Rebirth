package com.hbm.ntm.entity.effect;

import com.hbm.ntm.entity.logic.ExplosionChunkLoading;
import com.hbm.ntm.explosion.ExplosionChaos;
import com.hbm.ntm.explosion.ExplosionNukeGeneric;
import com.hbm.ntm.registry.ModEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

/** Server half of EntityOrangeFX; the existing ChaosCloudParticle owns its visual half. */
public final class OrangeCloudLogicEntity extends Entity {
    private int age;
    private int maxAge;

    public OrangeCloudLogicEntity(EntityType<? extends OrangeCloudLogicEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public OrangeCloudLogicEntity(Level level, double x, double y, double z, Vec3 motion) {
        this(ModEntityTypes.ORANGE_CLOUD_LOGIC.get(), level);
        setPos(x, y, z);
        setDeltaMovement(motion);
    }

    @Override
    public void onAddedToWorld() {
        super.onAddedToWorld();
        ExplosionChunkLoading.keepEntityChunkLoaded(this);
    }

    @Override
    public void tick() {
        if (level().isClientSide() || isRemoved()) return;
        xo = getX();
        yo = getY();
        zo = getZ();
        if (maxAge < 900) maxAge = 900 + random.nextInt(301);
        if (random.nextInt(50) == 0) {
            ExplosionChaos.poison(level(), (int) getX(), (int) getY(), (int) getZ(), 2);
        }
        if (++age >= maxAge) discard();
        Vec3 motion = getDeltaMovement().scale(0.86D).add(0.0D, -0.1D, 0.0D);
        setDeltaMovement(motion);
        for (int step = 0; step < 4; step++) {
            setPos(position().add(motion.scale(0.25D)));
            BlockPos pos = new BlockPos((int) getX(), (int) getY(), (int) getZ());
            // Source checks material, including non-solid plants and liquids.
            if (!level().getBlockState(pos).isAir()) {
                discard();
                for (BlockPos cell : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
                    if (level().isOutsideBuildHeight(cell)) continue;
                    if (level().getBlockState(cell).is(Blocks.GRASS_BLOCK)) {
                        level().setBlock(cell, Blocks.COARSE_DIRT.defaultBlockState(), 3);
                    } else {
                        ExplosionNukeGeneric.solinium(level(), cell.getX(), cell.getY(), cell.getZ());
                    }
                }
            }
        }
        ExplosionChunkLoading.keepEntityChunkLoaded(this);
    }

    @Override
    public void remove(RemovalReason reason) {
        ExplosionChunkLoading.releaseEntityChunk(this);
        super.remove(reason);
    }

    @Override protected void defineSynchedData() { }
    @Override protected void readAdditionalSaveData(CompoundTag tag) { discard(); }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
