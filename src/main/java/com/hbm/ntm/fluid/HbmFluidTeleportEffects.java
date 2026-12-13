package com.hbm.ntm.fluid;

import com.hbm.ntm.particle.ParticleUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/** The identical ender-juice teleport contract in legacy EntityChemical and EntityMist. */
public final class HbmFluidTeleportEffects {
    public static void teleportRandomly(Entity entity, double originX, double originY, double originZ,
            RandomSource random) {
        double x = originX + (random.nextDouble() - 0.5D) * 64.0D;
        double y = originY + (double) (random.nextInt(64) - 32);
        double z = originZ + (random.nextDouble() - 0.5D) * 64.0D;
        teleportTo(entity, x, y, z, random);
    }

    public static boolean teleportTo(Entity entity, double x, double y, double z, RandomSource random) {
        double startX = entity.getX();
        double startY = entity.getY();
        double startZ = entity.getZ();
        Level targetLevel = entity.level();
        double targetY = y;
        boolean valid = false;
        BlockPos cursor = BlockPos.containing(x, y, z);
        if (!targetLevel.isOutsideBuildHeight(cursor) && targetLevel.isLoaded(cursor)) {
            while (cursor.getY() > targetLevel.getMinBuildHeight()) {
                BlockPos below = cursor.below();
                if (targetLevel.getBlockState(below).blocksMotion()) {
                    valid = true;
                    break;
                }
                targetY -= 1.0D;
                cursor = cursor.below();
            }
            if (valid) {
                entity.setPos(x, targetY, z);
                if (!targetLevel.noCollision(entity) || targetLevel.containsAnyLiquid(entity.getBoundingBox())) {
                    valid = false;
                }
            }
        }
        if (!valid) {
            entity.setPos(startX, startY, startZ);
            return false;
        }
        if (targetLevel instanceof ServerLevel serverLevel) {
            for (int i = 0; i < 128; i++) {
                double progress = i / 127.0D;
                float motionX = (random.nextFloat() - 0.5F) * 0.2F;
                float motionY = (random.nextFloat() - 0.5F) * 0.2F;
                float motionZ = (random.nextFloat() - 0.5F) * 0.2F;
                double px = Mth.lerp(progress, startX, entity.getX())
                        + (random.nextDouble() - 0.5D) * entity.getBbWidth() * 2.0D;
                double py = Mth.lerp(progress, startY, entity.getY()) + random.nextDouble() * entity.getBbHeight();
                double pz = Mth.lerp(progress, startZ, entity.getZ())
                        + (random.nextDouble() - 0.5D) * entity.getBbWidth() * 2.0D;
                ParticleUtil.spawnPortalParticle(serverLevel, px, py, pz, motionX, motionY, motionZ);
            }
        }
        targetLevel.playSound(null, startX, startY, startZ, SoundEvents.ENDERMAN_TELEPORT,
                SoundSource.HOSTILE, 1.0F, 1.0F);
        entity.playSound(SoundEvents.ENDERMAN_TELEPORT, 1.0F, 1.0F);
        return true;
    }

    private HbmFluidTeleportEffects() {
    }
}
