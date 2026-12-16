package com.hbm.ntm.blockentity;

import com.hbm.ntm.damage.EntityDamageUtil;
import com.hbm.ntm.particle.ParticleUtil;
import com.hbm.ntm.radiation.HazardType;
import com.hbm.ntm.radiation.RadiationUtil;
import com.hbm.ntm.radiation.RadiationUtil.ContaminationType;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.util.HbmBlockStateUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public class ZirnoxDestroyedBlockEntity extends BlockEntity {
    private static final double RADIATION_RANGE = 100.0D;
    private static final float BURNING_RADIATION = 500_000.0F;
    private static final float COOLED_RADIATION = 75_000.0F;
    private static final double FIRE_DAMAGE_RANGE = 5.0D;

    private boolean onFire = true;

    public ZirnoxDestroyedBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ZIRNOX_DESTROYED.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ZirnoxDestroyedBlockEntity core) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        core.radiate(serverLevel, pos);

        RandomSource random = serverLevel.random;
        if (random.nextInt(5000) == 0) {
            core.setOnFire(false);
        }
        if (core.onFire && serverLevel.getGameTime() % 50L == 0L) {
            spawnFlame(serverLevel, pos, random);
        }
    }

    public static void spawnFlame(ServerLevel level, BlockPos pos, RandomSource random) {
        ParticleUtil.spawnRbmkFlame(level,
                pos.getX() + 0.25D + random.nextDouble() * 0.5D,
                pos.getY() + 1.75D,
                pos.getZ() + 0.25D + random.nextDouble() * 0.5D,
                90);
        level.playSound(null, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS,
                1.0F + random.nextFloat(), random.nextFloat() * 0.7F + 0.3F);
    }

    public boolean isOnFire() {
        return onFire;
    }

    public void setOnFire(boolean onFire) {
        if (this.onFire != onFire) {
            this.onFire = onFire;
            setChanged();
            if (level != null && !level.isClientSide) {
                BlockState state = getBlockState();
                level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putBoolean("onFire", onFire);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("fire")) {
            onFire = tag.getBoolean("fire");
        } else if (tag.contains("onFire")) {
            onFire = tag.getBoolean("onFire");
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket packet) {
        CompoundTag tag = packet.getTag();
        if (tag != null) {
            load(tag);
        }
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        load(tag);
    }

    private AABB cachedRenderBounds;

    @Override
    public AABB getRenderBoundingBox() {
        if (cachedRenderBounds == null) {
            cachedRenderBounds = new AABB(worldPosition.offset(-3, 0, -3), worldPosition.offset(4, 3, 4));
        }
        return cachedRenderBounds;
    }

    private void radiate(ServerLevel level, BlockPos pos) {
        double centerX = pos.getX() + 0.5D;
        double centerY = pos.getY() + 0.5D;
        double centerZ = pos.getZ() + 0.5D;
        AABB area = new AABB(centerX, centerY, centerZ, centerX, centerY, centerZ).inflate(RADIATION_RANGE);
        var entities = level.getEntitiesOfClass(LivingEntity.class, area);
        if (entities.isEmpty()) {
            return;
        }
        var chunks = level.getChunkSource();
        var origin = chunks.getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (origin == null) {
            return;
        }
        float baseRads = onFire ? BURNING_RADIATION : COOLED_RADIATION;
        BlockPos.MutableBlockPos sample = new BlockPos.MutableBlockPos();

        targets:
        for (LivingEntity entity : entities) {
            double deltaX = entity.getX() - centerX;
            double deltaY = entity.getEyeY() - centerY;
            double deltaZ = entity.getZ() - centerZ;
            double lengthSqr = deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ;
            double length = Math.sqrt(lengthSqr);
            if (length <= 0.0D) {
                continue;
            }

            double normalX = deltaX / length;
            double normalY = deltaY / length;
            double normalZ = deltaZ / length;
            float resistance = 0.0F;
            var chunk = origin;
            for (int i = 1; i < length; i++) {
                sample.set(
                        Mth.floor(centerX + normalX * i),
                        Mth.floor(centerY + normalY * i),
                        Mth.floor(centerZ + normalZ * i));
                int chunkX = sample.getX() >> 4;
                int chunkZ = sample.getZ() >> 4;
                if (chunkX != chunk.getPos().x || chunkZ != chunk.getPos().z) {
                    // Reuse the loaded chunk along the ray. Missing shielding must not be treated as air.
                    chunk = chunks.getChunkNow(chunkX, chunkZ);
                    if (chunk == null) {
                        continue targets;
                    }
                }
                resistance += HbmBlockStateUtil.rawExplosionResistance(chunk.getBlockState(sample), level, sample);
            }
            if (resistance < 1.0F) {
                resistance = 1.0F;
            }

            float exposure = baseRads / resistance / (float) lengthSqr;
            RadiationUtil.contaminate(entity, HazardType.RADIATION, ContaminationType.CREATIVE, exposure);
            if (onFire && length < FIRE_DAMAGE_RANGE) {
                EntityDamageUtil.attackEntityFromNt(entity, level.damageSources().inFire(), 2.0F);
            }
        }
    }
}
