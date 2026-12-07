package com.hbm.ntm.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Exact WorldProviderNTM color/brightness formulas applied to vanilla return values. */
public final class ClientTomImpactEnvironment {
    public static Vec3 sky(Vec3 original, ClientLevel level) {
        float dust = ClientTomImpactData.getDustForClient(level);
        float fire = ClientTomImpactData.getFireForClient(level);
        if (dust == 0.0F && fire == 0.0F) return original;
        float red, green, blue;
        if (fire > 0.0F) {
            red = (float) (original.x * 1.3F);
            green = (float) original.y * Math.max(1.0F - dust * 1.4F, 0.0F);
            blue = (float) original.z * Math.max(1.0F - dust * 4, 0.0F);
        } else {
            red = (float) original.x;
            green = (float) original.y * (1.0F - dust * 0.5F);
            blue = (float) original.z * (1.0F - dust);
        }
        float factor = fire + (1.0F - dust);
        return new Vec3((double) red * factor, (double) green * factor, (double) blue * factor);
    }

    public static Vec3 clouds(Vec3 original, ClientLevel level) {
        float dust = ClientTomImpactData.getDustForClient(level);
        if (dust == 0.0F) return original;
        float factor = 1.0F - dust;
        return new Vec3((double) (float) original.x * factor,
                (double) (float) original.y * factor, (double) (float) original.z * factor);
    }

    public static float brightness(float original, ClientLevel level) {
        return original * (1.0F - ClientTomImpactData.getDustForClient(level));
    }

    public static float[] sunrise(float[] original, DimensionSpecialEffects effects) {
        ClientLevel level = overworld(effects);
        if (original == null || level == null) return original;
        float dust = ClientTomImpactData.getDustForClient(level);
        if (dust == 0.0F) return original;
        // Vanilla refills its array on every query, as did WorldProviderNTM.
        float factor = 1.0F - dust;
        for (int i = 0; i < 4; i++) original[i] *= factor;
        return original;
    }

    public static Vec3 fog(Vec3 original, DimensionSpecialEffects effects) {
        ClientLevel level = overworld(effects);
        if (level == null) return original;
        float dust = ClientTomImpactData.getDustForClient(level);
        float fire = ClientTomImpactData.getFireForClient(level);
        if (dust == 0.0F && fire == 0.0F) return original;
        float red = (float) original.x;
        float green = (float) original.y * (1.0F - dust * 0.5F);
        float blue = (float) original.z * (1.0F - dust);
        float factor = fire > 0.0F ? Math.max(1.0F - dust * 2, 0.0F) : 1.0F - dust;
        return new Vec3((double) red * factor, (double) green * factor, (double) blue * factor);
    }

    private static ClientLevel overworld(DimensionSpecialEffects effects) {
        ClientLevel level = Minecraft.getInstance().level;
        return level != null && level.dimension() == Level.OVERWORLD && level.effects() == effects ? level : null;
    }

    private ClientTomImpactEnvironment() { }
}
