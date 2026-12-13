package com.hbm.ntm.config;

import com.hbm.ntm.block.SemiconductorMachineKind;
import java.util.EnumMap;
import java.util.Map;
import net.minecraftforge.common.ForgeConfigSpec;

/** User-defined storage limits. Manufacturing recipes remain datapack data. */
public final class SemiconductorMachineConfig {
    private static final Map<SemiconductorMachineKind, ForgeConfigSpec.LongValue> ENERGY =
            new EnumMap<>(SemiconductorMachineKind.class);
    private static final Map<SemiconductorMachineKind, ForgeConfigSpec.IntValue> TANK =
            new EnumMap<>(SemiconductorMachineKind.class);

    public static void register(ForgeConfigSpec.Builder builder) {
        builder.push("machines");
        for (SemiconductorMachineKind kind : SemiconductorMachineKind.values()) {
            builder.push(kind.id());
            ENERGY.put(kind, builder.defineInRange("energyCapacityHe", 4_000_000L, 1L, Long.MAX_VALUE));
            TANK.put(kind, builder.defineInRange("tankCapacityMb", 16_000, 1, Integer.MAX_VALUE));
            builder.pop();
        }
        builder.pop();
    }

    public static long energyCapacity(SemiconductorMachineKind kind) {
        try { return ENERGY.containsKey(kind) ? ENERGY.get(kind).get() : 4_000_000L; }
        catch (IllegalStateException ignored) { return 4_000_000L; }
    }

    public static int tankCapacity(SemiconductorMachineKind kind) {
        try { return TANK.containsKey(kind) ? TANK.get(kind).get() : 16_000; }
        catch (IllegalStateException ignored) { return 16_000; }
    }

    private SemiconductorMachineConfig() { }
}
