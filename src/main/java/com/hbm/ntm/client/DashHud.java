package com.hbm.ntm.client;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.client.renderer.LegacyScreenQuadRenderer;
import com.hbm.ntm.config.HudPanel;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

public final class DashHud {
    private static final ResourceLocation OVERLAY_MISC = new ResourceLocation(HbmNtm.MOD_ID, "textures/gui/overlay_misc.png");
    private static final int BAR_WIDTH = 30;
    private static final int BAR_HEIGHT = 10;
    private static final int FADE_TRIGGER_STAMINA = 27;
    private static final int FADE_ADVANCE_STAMINA = 25;
    private static float fadeOut;

    public static void render(GuiGraphics graphics, int screenHeight) {
        int dashes = ClientHbmPlayerProperties.getDashCount();
        if (dashes <= 0) {
            fadeOut = 0.0F;
            return;
        }

        draw(graphics, graphics.guiWidth(), screenHeight, dashes, Math.max(0, ClientHbmPlayerProperties.getStamina()), false);
    }

    static void draw(GuiGraphics graphics, int screenWidth, int screenHeight, int dashes, int stamina, boolean preview) {
        LegacyScreenQuadRenderer.DashLayout layout = LegacyScreenQuadRenderer.dashLayout(screenHeight);
        int rows = (dashes - 1) / 3;
        int columns = Math.min(3, dashes);
        int width = 10 + columns * (layout.barWidth() + layout.gap()) - layout.gap();
        int height = rows * layout.rowHeight() + BAR_HEIGHT;
        HudLayout.Box box = HudLayout.place(HudPanel.DASH, screenWidth, screenHeight, layout.x() - 10,
                layout.y() - rows * layout.rowHeight(), width, height);
        int left = box.x() + 10;
        int bottomRow = box.y() + height - BAR_HEIGHT;
        int staminaDiv = stamina / layout.barWidth();
        int staminaMod = stamina % layout.barWidth();

        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        graphics.blit(OVERLAY_MISC, left - 10, bottomRow, 107, 18, 7, BAR_HEIGHT);

        for (int barId = 0; barId < dashes; barId++) {
            int x = left + (layout.barWidth() + layout.gap()) * (barId % 3);
            int y = bottomRow - layout.rowHeight() * (barId / 3);
            int status = 1;
            int fillWidth = layout.barWidth();
            if (staminaDiv < barId) {
                status = 3;
            } else if (staminaDiv == barId) {
                status = barId == 0 ? 0 : 2;
                fillWidth = (int) (staminaMod * (layout.barWidth() / 30.0F));
            }

            graphics.blit(OVERLAY_MISC, x, y, 76, 48, BAR_WIDTH, BAR_HEIGHT);
            fillWidth = Math.max(0, Math.min(layout.barWidth(), fillWidth));
            if (fillWidth > 0) {
                graphics.blit(OVERLAY_MISC, x, y, 76, 18 + BAR_HEIGHT * status, fillWidth, BAR_HEIGHT);
            }

            if (!preview && staminaDiv == barId && staminaMod >= FADE_TRIGGER_STAMINA) {
                fadeOut = 1.0F;
            }
        }
        if (!preview && fadeOut > 0.0F) {
            renderFade(graphics, layout, left, bottomRow, staminaDiv, staminaMod, dashes);
        }

        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private static void renderFade(GuiGraphics graphics, LegacyScreenQuadRenderer.DashLayout layout,
            int left, int bottomRow, int staminaDiv, int staminaMod, int dashes) {
        int previousBar = staminaDiv - 1;
        if (previousBar < 0) {
            fadeOut = Math.max(0.0F, fadeOut - 0.04F);
            return;
        }
        int fadeBar = staminaMod >= FADE_ADVANCE_STAMINA ? previousBar + 1 : previousBar;
        if (fadeBar < 0 || fadeBar >= dashes) {
            fadeOut = Math.max(0.0F, fadeOut - 0.04F);
            return;
        }
        int x = left + (layout.barWidth() + layout.gap()) * (fadeBar % 3);
        int y = bottomRow - layout.rowHeight() * (fadeBar / 3);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, fadeOut);
        graphics.blit(OVERLAY_MISC, x, y, 76, 58, BAR_WIDTH, BAR_HEIGHT);
        fadeOut = Math.max(0.0F, fadeOut - 0.04F);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private DashHud() {
    }
}
