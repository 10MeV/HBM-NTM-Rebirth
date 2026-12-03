package com.hbm.ntm.client.renderer;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.bullet.LegacySednaGunConfigs;
import com.hbm.ntm.bullet.SednaGunConfig;
import com.hbm.ntm.bullet.SednaWeaponModEvaluator;
import com.hbm.ntm.client.LegacySednaAimProgress;
import com.hbm.ntm.item.SednaGunItem;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public final class SednaGunHudRenderer {
    private static final ResourceLocation OVERLAY_MISC_TEXTURE =
            new ResourceLocation(HbmNtm.MOD_ID, "textures/gui/overlay_misc.png");
    private static final SednaGunItem.LegacyHudAmmoScratch AMMO_SCRATCH =
            new SednaGunItem.LegacyHudAmmoScratch();

    public static void render(GuiGraphics graphics, int screenWidth, int screenHeight, Player player) {
        if (player == null) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof SednaGunItem gun)) {
            return;
        }
        renderScope(graphics, screenWidth, screenHeight, stack);
        try {
            List<SednaGunConfig.GunModeConfig> modes = gun.gunConfig().configs();
            for (int modeIndex = 0; modeIndex < modes.size(); modeIndex++) {
                SednaGunConfig.GunModeConfig mode = modes.get(modeIndex);
                List<String> componentNames = mode.hudComponentNames();
                if (componentNames.isEmpty()) {
                    continue;
                }
                int bottomOffset = 0;
                for (int componentIndex = 0; componentIndex < componentNames.size(); componentIndex++) {
                    String componentName = componentNames.get(componentIndex);
                    if (isDurability(componentName)) {
                        renderDurability(graphics, screenWidth, screenHeight, componentName,
                                gun.legacyHudDurabilityLoss(stack, mode));
                    } else if (isAmmo(componentName)) {
                        int receiverIndex = LegacySednaGunConfigs.HUD_COMPONENT_AMMO_SECOND.equals(componentName)
                                ? 1
                                : 0;
                        if (gun.fillLegacyHudAmmo(stack, player, mode, receiverIndex, AMMO_SCRATCH)) {
                            renderAmmo(graphics, screenWidth, screenHeight, componentName, bottomOffset,
                                    AMMO_SCRATCH.ammoIcon(), AMMO_SCRATCH.ammoText());
                        }
                    }
                    bottomOffset += componentHeight(componentName);
                }
            }
        } finally {
            AMMO_SCRATCH.clear();
        }
    }

    /** ModEventHandlerClient's HOTBAR scope pass, paired with the source model-hide predicate. */
    private static void renderScope(GuiGraphics graphics, int screenWidth, int screenHeight, ItemStack stack) {
        ResourceLocation texture = scopeTexture(stack);
        if (texture == null) {
            return;
        }
        graphics.flush();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        try {
            LegacyScreenQuadRenderer.scope16x9(texture, graphics, screenWidth, screenHeight);
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
        }
    }

    private static ResourceLocation scopeTexture(ItemStack stack) {
        if (!LegacySednaAimProgress.settledFullyAimed() || !(stack.getItem() instanceof SednaGunItem gun)) {
            return null;
        }
        for (SednaGunConfig.GunModeConfig mode : gun.gunConfig().configs()) {
            if (mode.configIndex() != 0) {
                continue;
            }
            String path = SednaWeaponModEvaluator.effectiveMode(stack, gun.gunConfig().legacyName(), mode)
                    .scopeTexture();
            if (path.isEmpty()) {
                return null;
            }
            ResourceLocation texture = ResourceLocation.tryParse(path);
            if (texture == null) {
                return null;
            }
            return "hbm".equals(texture.getNamespace())
                    ? new ResourceLocation(HbmNtm.MOD_ID, texture.getPath()) : texture;
        }
        return null;
    }

    private static void renderDurability(GuiGraphics graphics, int screenWidth, int screenHeight,
            String componentName, int durabilityLoss) {
        int x = screenWidth / 2 + (isMirror(componentName) ? -(62 + 36 + 52) : (62 + 36));
        int y = screenHeight - 21;
        int progress = Mth.clamp(50 - durabilityLoss, 0, 50);
        LegacyScreenQuadRenderer.blit(OVERLAY_MISC_TEXTURE, graphics, x, y + 16, 94, 0, 52, 3);
        if (progress > 0) {
            LegacyScreenQuadRenderer.blit(OVERLAY_MISC_TEXTURE, graphics, x + 1, y + 16, 95, 3, progress, 3);
        }
    }

    private static void renderAmmo(GuiGraphics graphics, int screenWidth, int screenHeight,
            String componentName, int bottomOffset, ItemStack ammoIcon, String ammoText) {
        boolean noCounter = LegacySednaGunConfigs.HUD_COMPONENT_AMMO_NOCOUNTER.equals(componentName);
        int x = screenWidth / 2 + (isMirror(componentName) ? -(62 + 36 + 52) : (62 + 36))
                + (noCounter ? 14 : 0);
        int y = screenHeight - bottomOffset - 18;
        if (!noCounter) {
            graphics.drawString(Minecraft.getInstance().font, ammoText, x + 16, y + 6, 0xFFFFFF, false);
        }
        if (!ammoIcon.isEmpty()) {
            graphics.renderItem(ammoIcon, x, y);
        }
    }

    private static boolean isDurability(String componentName) {
        return LegacySednaGunConfigs.HUD_COMPONENT_DURABILITY.equals(componentName)
                || LegacySednaGunConfigs.HUD_COMPONENT_DURABILITY_MIRROR.equals(componentName);
    }

    private static boolean isAmmo(String componentName) {
        return LegacySednaGunConfigs.HUD_COMPONENT_AMMO.equals(componentName)
                || LegacySednaGunConfigs.HUD_COMPONENT_AMMO_MIRROR.equals(componentName)
                || LegacySednaGunConfigs.HUD_COMPONENT_AMMO_NOCOUNTER.equals(componentName)
                || LegacySednaGunConfigs.HUD_COMPONENT_AMMO_SECOND.equals(componentName);
    }

    private static int componentHeight(String componentName) {
        if (isAmmo(componentName)) {
            return 17;
        }
        if (isDurability(componentName)) {
            return 5;
        }
        return 0;
    }

    private static boolean isMirror(String componentName) {
        return LegacySednaGunConfigs.HUD_COMPONENT_DURABILITY_MIRROR.equals(componentName)
                || LegacySednaGunConfigs.HUD_COMPONENT_AMMO_MIRROR.equals(componentName);
    }

    private SednaGunHudRenderer() {
    }
}
