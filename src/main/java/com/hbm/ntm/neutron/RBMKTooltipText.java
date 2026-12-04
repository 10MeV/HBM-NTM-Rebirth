package com.hbm.ntm.neutron;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Localizes planner display values without changing the numeric plans or legacy field contracts. */
public final class RBMKTooltipText {
    private static final String PREFIX = "display.hbm_ntm_rebirth.rbmk.";
    private static final Map<String, String> DISPLAY_KEYS = displayKeys();

    private RBMKTooltipText() {
    }

    public static MutableComponent component(RBMKItemPlanner.TooltipLine line) {
        if (!line.literal().isEmpty()) {
            return displayValue(line.literal());
        }
        if (!line.argumentTranslationKey().isEmpty()) {
            return Component.translatable(line.translationKey(), Component.translatable(line.argumentTranslationKey()));
        }
        if (!line.argument().isEmpty()) {
            return Component.translatable(line.translationKey(), displayValue(line.argument()));
        }
        return Component.translatable(line.translationKey());
    }

    public static MutableComponent displayValue(String value) {
        String key = DISPLAY_KEYS.get(value);
        return key == null ? Component.literal(value) : Component.translatable(key);
    }

    private static Map<String, String> displayKeys() {
        Map<String, String> keys = new HashMap<>();
        for (RBMKFuelRodRegistry.Entry entry : RBMKFuelRodRegistry.all()) {
            keys.put(entry.fullName(), PREFIX + "fuel." + entry.legacyRodId());
        }
        for (RBMKFuelRodRuntime.BurnFunction function : RBMKFuelRodRuntime.BurnFunction.values()) {
            keys.put(RBMKItemPlanner.burnFunctionTitle(function), PREFIX + "function." + function.name().toLowerCase(Locale.ROOT));
        }
        keys.put(RBMKItemPlanner.PELLET_RECYCLING_LITERAL, PREFIX + "recycling");
        keys.put(RBMKItemPlanner.PELLET_HIGH_XENON_LITERAL, PREFIX + "xenon");
        for (int depletion = 0; depletion < 5; depletion++) {
            // The depletion caption is the third planner line for a xenon-free pellet.
            String caption = RBMKItemPlanner.pelletTooltip("", depletion, false).lines().get(2).literal();
            keys.put(caption, PREFIX + "depletion." + depletion);
        }
        return Map.copyOf(keys);
    }
}
