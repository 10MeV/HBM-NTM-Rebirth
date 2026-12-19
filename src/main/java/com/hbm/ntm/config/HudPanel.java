package com.hbm.ntm.config;

import java.util.Locale;
import net.minecraftforge.common.ForgeConfigSpec;

/** Configuration names are independent of the order in the editor. No client classes on the server. */
public enum HudPanel {
    JETPACK, ARMOR, GEIGER, DASH, HEV, AMMO, AMMO_LEFT, TOOL, NOTICES, LOOK, BLOCK_STATE;

    public final String id = name().toLowerCase(Locale.ROOT);
    private ForgeConfigSpec.DoubleValue x;
    private ForgeConfigSpec.DoubleValue y;
    private HudPosition cached = HudPosition.AUTO;

    static void define(ForgeConfigSpec.Builder builder) {
        builder.comment("HUD editor positions relative to the available space. -1 uses the original layout on that axis.")
                .push("layout");
        for (HudPanel panel : values()) {
            panel.x = builder.defineInRange(panel.id + "_x", -1D, -1D, 1D);
            panel.y = builder.defineInRange(panel.id + "_y", -1D, -1D, 1D);
        }
        builder.pop();
    }

    public HudPosition position() {
        if (x == null || !HbmClientConfig.SPEC.isLoaded()) return HudPosition.AUTO;
        double left = x.get();
        double top = y.get();
        if (left != cached.horizontal() || top != cached.vertical()) {
            cached = new HudPosition(left, top);
        }
        return cached;
    }

    boolean set(HudPosition next) {
        HudPosition old = position();
        if (old.equals(next)) return false;
        if (old.horizontal() != next.horizontal()) x.set(next.horizontal());
        if (old.vertical() != next.vertical()) y.set(next.vertical());
        return true;
    }
}
