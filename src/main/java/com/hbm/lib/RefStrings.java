package com.hbm.lib;

import com.hbm.ntm.HbmNtm;
import net.minecraftforge.fml.ModList;

/**
 * Legacy 1.7.10 package bridge for mod identity constants.
 */
@Deprecated(forRemoval = false)
public final class RefStrings {
    public static final String LEGACY_MODID = "hbm";
    public static final String MODID = HbmNtm.MOD_ID;
    public static final String NAME = "HBM-NTM: Rebirth";
    // Use the same Gradle-expanded Forge metadata as the world-entry message.
    public static final String VERSION = ModList.get().getModContainerById(MODID)
            .map(container -> container.getModInfo().getVersion().toString())
            .orElse("unknown");
    public static final String CLIENTSIDE = "com.hbm.main.ClientProxy";
    public static final String SERVERSIDE = "com.hbm.main.ServerProxy";

    private RefStrings() {
    }
}
