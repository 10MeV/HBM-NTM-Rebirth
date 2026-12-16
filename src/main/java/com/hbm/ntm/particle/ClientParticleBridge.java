package com.hbm.ntm.particle;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

public final class ClientParticleBridge {
    public static void handleAux(CompoundTag data) {
        if (com.hbm.ntm.sound.BlockBreakSoundBatch.TYPE.equals(data.getString("type"))) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    com.hbm.ntm.client.sound.BlockBreakSoundBatchClient.handle(data));
            return;
        }
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                com.hbm.ntm.client.particle.HbmParticleEffects.handleAux(data));
    }

    /** Local gas visuals carry no network payload; keep the legacy aux decoder for actual packets. */
    public static void spawnLegacyColoredGasCloud(double x, double y, double z, float red, float green, float blue) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                com.hbm.ntm.client.particle.HbmParticleEffects.spawnLegacyColoredGasCloud(x, y, z, red, green, blue));
    }

    public static void spawnVanilla(String mode, double x, double y, double z) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                com.hbm.ntm.client.particle.HbmParticleEffects.spawnVanilla(mode, x, y, z));
    }

    public static void burst(BlockPos pos, BlockState state) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                com.hbm.ntm.client.particle.HbmParticleEffects.burst(pos, state));
    }

    public static boolean isLocalPlayerWithin(double x, double y, double z, double range) {
        return DistExecutor.unsafeRunForDist(
                () -> () -> com.hbm.ntm.client.particle.HbmParticleEffects.isLocalPlayerWithin(x, y, z, range),
                () -> () -> false);
    }

    /** Inclusive distance gate used by legacy callers whose source contract is {@code distance <= range}. */
    public static boolean isLocalPlayerWithinInclusive(double x, double y, double z, double range) {
        return DistExecutor.unsafeRunForDist(
                () -> () -> com.hbm.ntm.client.particle.HbmParticleEffects
                        .isLocalPlayerWithinInclusive(x, y, z, range),
                () -> () -> false);
    }

    public static boolean isDistanceWithinInclusive(double distanceSquared, double range) {
        return distanceSquared <= range * range;
    }

    public static boolean isLocalPlayerWearing(Item item, EquipmentSlot slot) {
        return DistExecutor.unsafeRunForDist(
                () -> () -> com.hbm.ntm.client.particle.HbmParticleEffects.isLocalPlayerWearing(item, slot),
                () -> () -> false);
    }

    private ClientParticleBridge() {
    }
}
