package com.hbm.ntm.api.tile;

import com.hbm.ntm.item.ItemMachineUpgrade.UpgradeType;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** Forwards contextual item tooltips to the machine represented by a menu. */
public interface LegacyUpgradeInfoMenu extends LegacyUpgradeInfoProvider {
    @Nullable
    LegacyUpgradeInfoProvider getUpgradeInfoProvider();

    @Override
    default boolean canProvideInfo(UpgradeType type, int level, boolean extendedInfo) {
        LegacyUpgradeInfoProvider provider = getUpgradeInfoProvider();
        return provider != null && provider.canProvideInfo(type, level, extendedInfo);
    }

    @Override
    default void provideInfo(UpgradeType type, int level, List<Component> info, boolean extendedInfo) {
        LegacyUpgradeInfoProvider provider = getUpgradeInfoProvider();
        if (provider != null && provider.canProvideInfo(type, level, extendedInfo)) {
            provider.provideInfo(type, level, info, extendedInfo);
        }
    }

    @Override
    default Map<UpgradeType, Integer> getValidUpgrades() {
        LegacyUpgradeInfoProvider provider = getUpgradeInfoProvider();
        return provider == null ? Map.of() : provider.getValidUpgrades();
    }
}
