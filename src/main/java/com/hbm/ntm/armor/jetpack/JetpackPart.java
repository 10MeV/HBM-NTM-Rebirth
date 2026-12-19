package com.hbm.ntm.armor.jetpack;

import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.registry.ModItems;
import java.util.List;
import java.util.Locale;
import net.minecraft.world.item.ItemStack;

/** Order is the legacy part metadata and the index of each pN bit on the pack. */
public enum JetpackPart {
    TANK_COALGAS(HbmFluids.COALGAS, 2_000_000, 0.75),
    TANK_KEROSENE(HbmFluids.KEROSENE, 4_000_000, 1),
    TANK_JETFUEL(HbmFluids.KEROSENE_REFORM, 8_000_000, 1.25),
    EXTENSION_TANKS(Slot.EXTENSION, null, 12_000_000, 0, 0),
    THRUSTERS(Slot.ENGINE, null, 0, 0.1, 500),
    THRUSTER_LARGE(Slot.ENGINE, null, 0, 0.3, 2500),
    STABILIZER,
    WINGS,
    WINGS_LMG,
    WINGS_HMG,
    WINGS_LASER,
    WINGS_ROCKET,
    WINGS_BOMB;

    public enum Slot { TANK, EXTENSION, ENGINE, FLIGHT }

    public static final List<JetpackPart> ALL = List.of(values());
    // Match JetpackModular's lookup order, including packs with conflicting flags.
    private static final JetpackPart[] TANKS = {TANK_JETFUEL, TANK_KEROSENE, TANK_COALGAS};
    private static final JetpackPart[] EXTENSIONS = {EXTENSION_TANKS};
    private static final JetpackPart[] ENGINES = {THRUSTER_LARGE, THRUSTERS};
    private static final JetpackPart[] CONTROLS = {
            STABILIZER, WINGS, WINGS_LMG, WINGS_HMG, WINGS_LASER, WINGS_ROCKET, WINGS_BOMB
    };
    public final Slot slot;
    public final FluidType fuel;
    /** Both capacity and full-throttle consumption are measured in µB. */
    public final int capacity;
    public final double velocity;
    public final int consumption;
    final String key = "p" + ordinal();
    private final String id = "jetpack_part_" + name().toLowerCase(Locale.ROOT);

    JetpackPart() {
        this(Slot.FLIGHT, null, 0, 0, 0);
    }

    JetpackPart(FluidType fuel, int capacity, double velocity) {
        this(Slot.TANK, fuel, capacity, velocity, 0);
    }

    JetpackPart(Slot slot, FluidType fuel, int capacity, double velocity, int consumption) {
        this.slot = slot;
        this.fuel = fuel;
        this.capacity = capacity;
        this.velocity = velocity;
        this.consumption = consumption;
    }

    public String id() {
        return id;
    }

    public ItemStack stack() {
        return new ItemStack(ModItems.JETPACK_PARTS.get(ordinal()).get());
    }

    public boolean isWings() {
        return slot == Slot.FLIGHT && this != STABILIZER;
    }

    public boolean installed(ItemStack pack) {
        return pack.hasTag() && pack.getTag().getBoolean(key);
    }

    public static JetpackPart in(ItemStack pack, Slot slot) {
        var tag = pack.getTag();
        if (tag == null) return null;
        JetpackPart[] candidates = switch (slot) {
            case TANK -> TANKS;
            case EXTENSION -> EXTENSIONS;
            case ENGINE -> ENGINES;
            case FLIGHT -> CONTROLS;
        };
        for (JetpackPart part : candidates) {
            if (tag.getBoolean(part.key)) return part;
        }
        return null;
    }
}
