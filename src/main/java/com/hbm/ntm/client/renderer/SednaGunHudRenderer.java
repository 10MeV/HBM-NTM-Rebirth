package com.hbm.ntm.client.renderer;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.bullet.LegacySednaGunConfigs;
import com.hbm.ntm.bullet.SednaGunConfig;
import com.hbm.ntm.bullet.SednaWeaponModEvaluator;
import com.hbm.ntm.client.HudLayout;
import com.hbm.ntm.client.LegacySednaAimProgress;
import com.hbm.ntm.config.HudPanel;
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
    private static final int INNER_OFFSET = 98;
    private static final int BAR_WIDTH = 52;
    public static final int HOTBAR_EXTENT = INNER_OFFSET + BAR_WIDTH;
    private static final ResourceLocation OVERLAY_MISC_TEXTURE =
            new ResourceLocation(HbmNtm.MOD_ID, "textures/gui/overlay_misc.png");
    private static final SednaGunItem.LegacyHudAmmoScratch AMMO_SCRATCH =
            new SednaGunItem.LegacyHudAmmoScratch();
    private static final SednaGunItem.LegacyHudAmmoScratch SECONDARY_SCRATCH =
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
                renderMode(graphics, screenWidth, screenHeight, player, stack, gun, mode, componentNames);
            }
        } finally {
            AMMO_SCRATCH.clear();
            SECONDARY_SCRATCH.clear();
        }
    }

    private static void renderMode(GuiGraphics graphics, int width, int height, Player player, ItemStack stack,
                                   SednaGunItem gun, SednaGunConfig.GunModeConfig mode, List<String> components) {
        HudPanel panel = isMirror(components.get(0)) ? HudPanel.AMMO_LEFT : HudPanel.AMMO;
        int x = originX(width, panel);
        int bottom = height;
        boolean moved = HudLayout.needsLayout(panel);
        boolean first = false;
        boolean second = false;
        if (moved) {
            // Measure both receivers without repeating an inventory or ammo-bag search in the drawing pass.
            int panelWidth = BAR_WIDTH;
            int panelHeight = 1;
            for (int i = 0; i < components.size(); i++) {
                String name = components.get(i);
                panelHeight += componentHeight(name);
                if (!isAmmo(name)) continue;
                boolean alt = LegacySednaGunConfigs.HUD_COMPONENT_AMMO_SECOND.equals(name);
                var scratch = alt ? SECONDARY_SCRATCH : AMMO_SCRATCH;
                boolean present = gun.fillLegacyHudAmmo(stack, player, mode, alt ? 1 : 0, scratch);
                if (alt) second = present;
                else first = present;
                if (present && !LegacySednaGunConfigs.HUD_COMPONENT_AMMO_NOCOUNTER.equals(name)) {
                    panelWidth = Math.max(panelWidth, 16 + Minecraft.getInstance().font.width(scratch.ammoText()));
                }
            }
            HudLayout.Box box = HudLayout.place(panel, width, height, x, height - panelHeight, panelWidth, panelHeight);
            x = box.x();
            bottom = box.y() + box.height();
        }
        int offset = 0;
        for (int i = 0; i < components.size(); i++) {
            String name = components.get(i);
            if (isDurability(name)) {
                renderDurability(graphics, x, bottom, gun.legacyHudDurabilityLoss(stack, mode));
            } else if (isAmmo(name)) {
                boolean alt = LegacySednaGunConfigs.HUD_COMPONENT_AMMO_SECOND.equals(name);
                var scratch = alt ? SECONDARY_SCRATCH : AMMO_SCRATCH;
                if (moved ? (alt ? second : first) : gun.fillLegacyHudAmmo(stack, player, mode, alt ? 1 : 0, scratch)) {
                    renderAmmo(graphics, x, bottom, name, offset, scratch.ammoIcon(), scratch.ammoText());
                }
            }
            offset += componentHeight(name);
        }
    }

    private static int originX(int width, HudPanel panel) {
        return width / 2 + (panel == HudPanel.AMMO_LEFT ? -HOTBAR_EXTENT : INNER_OFFSET);
    }

    /** The Geiger overlay runs before the gun pass. Only inspect immutable mode declarations here. */
    public static boolean hasPanel(ItemStack stack, boolean left) {
        if (!(stack.getItem() instanceof SednaGunItem gun)) return false;
        var modes = gun.gunConfig().configs();
        for (int i = 0; i < modes.size(); i++) {
            var components = modes.get(i).hudComponentNames();
            if (!components.isEmpty() && isMirror(components.get(0)) == left) return true;
        }
        return false;
    }

    public static void preview(GuiGraphics graphics, int width, int height, HudPanel panel, ItemStack icon) {
        HudLayout.Box box = HudLayout.place(panel, width, height, originX(width, panel), height - 23, BAR_WIDTH, 23);
        int bottom = box.y() + box.height();
        renderDurability(graphics, box.x(), bottom, 8);
        renderAmmo(graphics, box.x(), bottom, LegacySednaGunConfigs.HUD_COMPONENT_AMMO, 5, icon, "24/30");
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

    private static void renderDurability(GuiGraphics graphics, int x, int bottom, int durabilityLoss) {
        int y = bottom - 21;
        int progress = Mth.clamp(50 - durabilityLoss, 0, 50);
        LegacyScreenQuadRenderer.blit(OVERLAY_MISC_TEXTURE, graphics, x, y + 16, 94, 0, BAR_WIDTH, 3);
        if (progress > 0) {
            LegacyScreenQuadRenderer.blit(OVERLAY_MISC_TEXTURE, graphics, x + 1, y + 16, 95, 3, progress, 3);
        }
    }

    private static void renderAmmo(GuiGraphics graphics, int left, int bottom,
            String componentName, int bottomOffset, ItemStack ammoIcon, String ammoText) {
        boolean noCounter = LegacySednaGunConfigs.HUD_COMPONENT_AMMO_NOCOUNTER.equals(componentName);
        int x = left + (noCounter ? 14 : 0);
        int y = bottom - bottomOffset - 18;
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
