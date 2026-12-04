package com.hbm.ntm.util;

import com.hbm.ntm.radiation.RadiationUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;


/** Shared stateless operations; namespace-specific immunity state stays in the entry points. */
@Deprecated(forRemoval = false)
public abstract class LegacyContaminationFacade {
    protected LegacyContaminationFacade() {
    }

    public static float calculateRadiationMod(LivingEntity entity) {
        return RadiationUtil.calculateRadiationMod(entity);
    }

    public static float getRads(Entity entity) {
        return entity instanceof LivingEntity living ? RadiationUtil.getRads(living) : 0.0F;
    }

    @SuppressWarnings("rawtypes")
    public static void registerRadImmune(Class type) {
        RadiationUtil.registerRadImmune(type);
    }

    public static boolean isRegisteredRadImmune(Entity entity) {
        return RadiationUtil.isRegisteredRadImmune(entity);
    }

    public static boolean isRadiationImmuneMarker(Entity entity) {
        return RadiationUtil.isRadiationImmuneMarker(entity);
    }

    public static void applyAsbestos(Entity entity, int amount) {
        if (entity instanceof LivingEntity living) {
            RadiationUtil.applyAsbestosExposure(living, amount, amount);
        }
    }

    public static void applyDigammaData(Entity entity, float amount) {
        if (entity instanceof LivingEntity living) {
            RadiationUtil.applyDigammaData(living, amount);
        }
    }

    public static void applyDigammaDirect(Entity entity, float amount) {
        if (entity instanceof LivingEntity living) {
            RadiationUtil.applyDigammaDirect(living, amount);
        }
    }

    public static float getDigamma(Entity entity) {
        return entity instanceof LivingEntity living ? RadiationUtil.getDigamma(living) : 0.0F;
    }

    public static void printGeigerData(Player player) {
        RadiationUtil.printGeigerData(player);
    }

    public static void printDosimeterData(Player player) {
        RadiationUtil.printDosimeterData(player);
    }

    public static String getPreffixFromRad(double rads) {
        ChatFormatting format = RadiationUtil.getPreffixFromRad(rads);
        return format.toString();
    }

    public static void printDiagnosticData(Player player) {
        RadiationUtil.printDiagnosticData(player);
    }

}
