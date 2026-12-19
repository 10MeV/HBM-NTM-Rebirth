package com.hbm.ntm.armor.jetpack;

import java.util.Locale;
import net.minecraft.world.item.ItemStack;

public enum JetpackMode {
    TILT_CONTROLS,
    TILT_HOVER,
    STABILIZER_HOVER,
    STABILIZER,
    POWERED_GLIDER,
    GLIDE;

    public static final java.util.List<JetpackMode> ALL = java.util.List.of(values());
    public final String translation = "jetpack." + name().toLowerCase(Locale.ROOT);

    public boolean winged() {
        return this == POWERED_GLIDER || this == GLIDE;
    }

    public boolean stabilized() {
        return this == STABILIZER || this == STABILIZER_HOVER;
    }

    public boolean supported(ItemStack pack) {
        if (this != GLIDE && (JetpackPart.in(pack, JetpackPart.Slot.TANK) == null
                || JetpackPart.in(pack, JetpackPart.Slot.ENGINE) == null)) return false;
        JetpackPart control = JetpackPart.in(pack, JetpackPart.Slot.FLIGHT);
        if (stabilized()) return control == JetpackPart.STABILIZER;
        return !winged() || (control != null && control.isWings());
    }
}
