package com.hbm.ntm.config;

import net.minecraftforge.common.ForgeConfigSpec;

/** Fluid storage configuration; energy capacity is determined by the installed light source. */
public final class EuvLithographyConfig {
    private static ForgeConfigSpec.IntValue tankCapacity;
    static void define(ForgeConfigSpec.Builder builder) {
        builder.push("machines").push("euvLithography");
        tankCapacity = builder.defineInRange("tankCapacityMb", 16_000, 1, Integer.MAX_VALUE);
        builder.pop().pop();
    }
    public static int tankCapacity() {
        try { return tankCapacity == null ? 16_000 : tankCapacity.get(); }
        catch (IllegalStateException ignored) { return 16_000; }
    }
    private EuvLithographyConfig() { }
}
