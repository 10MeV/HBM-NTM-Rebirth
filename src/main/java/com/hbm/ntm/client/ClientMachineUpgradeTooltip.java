package com.hbm.ntm.client;

import com.hbm.ntm.api.tile.LegacyUpgradeInfoProvider;
import com.hbm.ntm.item.ItemMachineUpgrade;
import com.hbm.ntm.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

public final class ClientMachineUpgradeTooltip {
    private ClientMachineUpgradeTooltip() {
    }

    public static boolean appendContextualInfo(ItemMachineUpgrade upgrade, List<Component> tooltip,
            boolean extendedInfo) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!(minecraft.screen instanceof AbstractContainerScreen<?> screen)) {
            return false;
        }
        LegacyUpgradeInfoProvider provider = upgradeProvider(screen.getMenu());
        if (provider == null || !provider.canProvideInfo(upgrade.getUpgradeType(), upgrade.getTier(), extendedInfo)) {
            return false;
        }
        List<Component> contextualInfo = new ArrayList<>();
        provider.provideInfo(upgrade.getUpgradeType(), upgrade.getTier(), contextualInfo, extendedInfo);
        tooltip.addAll(contextualInfo);
        return !contextualInfo.isEmpty();
    }

    /** Forcefield cards remain ordinary stackable items, unlike machine upgrade cards. */
    public static void appendForcefieldInfo(ItemStack stack, List<Component> tooltip) {
        if (stack.is(ModItems.UPGRADE_RADIUS.get())) {
            tooltip.add(Component.literal("Forcefield Range Upgrade").withStyle(ChatFormatting.RED));
            tooltip.add(Component.literal("Radius +16 / Consumption +500"));
            tooltip.add(Component.literal("Stacks to 16"));
        } else if (stack.is(ModItems.UPGRADE_HEALTH.get())) {
            tooltip.add(Component.literal("Forcefield Health Upgrade").withStyle(ChatFormatting.RED));
            tooltip.add(Component.literal("Max. Health +50 / Consumption +250"));
            tooltip.add(Component.literal("Stacks to 16"));
        }
    }

    private static LegacyUpgradeInfoProvider upgradeProvider(AbstractContainerMenu menu) {
        if (menu instanceof LegacyUpgradeInfoProvider provider) {
            return provider;
        }
        return null;
    }
}
