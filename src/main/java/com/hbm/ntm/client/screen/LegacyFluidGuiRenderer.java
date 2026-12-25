package com.hbm.ntm.client.screen;

import com.hbm.ntm.fluid.HbmFluidGuiHelper;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

final class LegacyFluidGuiRenderer {
    private static final int TILE_SIZE = 16;

    private LegacyFluidGuiRenderer() {
    }

    static void renderMoltenLayer(GuiGraphics graphics, ResourceLocation texture, int x, int y,
            int u, int v, int width, int height, int color) {
        if (height <= 0) {
            return;
        }
        try {
            RenderSystem.disableBlend();
            graphics.setColor(((color >> 16) & 255) / 255.0F, ((color >> 8) & 255) / 255.0F,
                    (color & 255) / 255.0F, 1.0F);
            graphics.blit(texture, x, y, u, v, width, height);

            // GUICrucible and GUIMachineArcFurnaceLarge add the highlight without dimming the base.
            RenderSystem.enableBlend();
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            graphics.setColor(1.0F, 1.0F, 1.0F, 0.3F);
            graphics.blit(texture, x, y, u, v, width, height);
        } finally {
            RenderSystem.disableBlend();
            RenderSystem.defaultBlendFunc();
            graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    static void renderVerticalTank(GuiGraphics graphics, int left, int bottom, int width, int height,
            HbmFluidGuiHelper.TankData tank) {
        if (tank == null || tank.isEmpty()) {
            return;
        }
        int fill = tank.scaledFill(height);
        if (fill <= 0) {
            return;
        }
        renderTank(graphics, tank, left, bottom - fill, width, fill, true);
    }

    static void renderHorizontalTank(GuiGraphics graphics, int left, int bottom, int width, int height,
            HbmFluidGuiHelper.TankData tank) {
        if (tank == null || tank.isEmpty()) {
            return;
        }
        int fill = tank.scaledFill(width);
        if (fill <= 0) {
            return;
        }
        renderTank(graphics, tank, left, bottom - height, fill, height, false);
    }

    private static void renderTank(GuiGraphics graphics, HbmFluidGuiHelper.TankData tank, int x, int y,
            int width, int height, boolean bottomAligned) {
        ResourceLocation texture = tank.type().getTexture();
        int tint = tank.guiTint();
        float red = ((tint >> 16) & 0xFF) / 255.0F;
        float green = ((tint >> 8) & 0xFF) / 255.0F;
        float blue = (tint & 0xFF) / 255.0F;

        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(red, green, blue, 1.0F);
        for (int dx = 0; dx < width; dx += TILE_SIZE) {
            int tileWidth = Math.min(TILE_SIZE, width - dx);
            for (int dy = 0; dy < height; dy += TILE_SIZE) {
                int tileHeight = Math.min(TILE_SIZE, height - dy);
                int drawY = bottomAligned ? y + height - dy - tileHeight : y + dy;
                int v = bottomAligned ? TILE_SIZE - tileHeight : 0;
                graphics.blit(texture, x + dx, drawY, 0, v, tileWidth, tileHeight, TILE_SIZE, TILE_SIZE);
            }
        }
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableBlend();
    }
}
