package com.hbm.ntm.client.screen;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.SemiconductorMachineKind;
import com.hbm.ntm.fluid.HbmFluidGuiHelper;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.menu.SemiconductorMachineMenu;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/** The supplied GUI is drawn at its native pixel size, using vanilla GUI scaling. */
public final class SemiconductorMachineScreen extends AbstractContainerScreen<SemiconductorMachineMenu> {
    private static final int[] WATER_TANK_X = {9, 97, 115};
    private final ResourceLocation texture;
    private final boolean water;
    private final boolean grower;
    public SemiconductorMachineScreen(SemiconductorMachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        water = menu.machine().kind() == SemiconductorMachineKind.ULTRAPURE_WATER_MACHINE;
        grower = menu.machine().kind() == SemiconductorMachineKind.SILICON_CRYSTAL_GROWER;
        texture = new ResourceLocation(HbmNtm.MOD_ID,
                "textures/gui/processing/gui_" + menu.machine().kind().id() + ".png");
        imageWidth = 176;
        imageHeight = water || grower ? 202 : 166;
        inventoryLabelY = water || grower ? 110 : 72;
    }

    @Override protected void renderBg(GuiGraphics graphics, float partial, int mouseX, int mouseY) {
        RenderSystem.setShaderColor(1, 1, 1, 1);
        graphics.blit(texture, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        int x = grower ? 134 : water ? 152 : 147, y = water || grower ? 18 : 17;
        int width = 16, height = water || grower ? 52 : 34;
        int sourceY = grower ? 0 : water ? 12 : menu.machine().kind() == SemiconductorMachineKind.WAFER_SAW ? 19 : 24;
        int fill = EuvLithographyScreen.scaled(menu.machine().getPower(), menu.machine().getMaxPower(), height);
        if (fill > 0) graphics.blit(texture, leftPos + x, topPos + y + height - fill,
                176, sourceY + height - fill, width, fill);
        for (int i = 0; i < menu.machine().getAllTanks().size(); i++) {
            int tankX = grower ? 100 : water ? WATER_TANK_X[i] : 13;
            renderTank(graphics, menu.machine().getAllTanks().get(i), tankX, grower ? 7 : water ? 20 : 17, 16, 52);
        }
        // Source progress artwork is driven only by the actual manufacturing state.
        double progress = menu.machine().getRecipeProgress();
        if (grower) {
            int pixels = EuvLithographyScreen.scaled((long) (progress * 1_000_000), 1_000_000, 35);
            if (pixels > 0) graphics.blit(texture, leftPos + 64, topPos + 27 + 35 - pixels,
                    192, 35 - pixels, 11, pixels);
        } else {
            int progressWidth = water ? 18 : menu.machine().kind() == SemiconductorMachineKind.WAFER_SAW ? 24 : 23;
            int progressHeight = water ? 12 : menu.machine().kind() == SemiconductorMachineKind.WAFER_SAW ? 19 : 24;
            int progressY = water ? 57 : menu.machine().kind() == SemiconductorMachineKind.WAFER_SAW ? 33 : 31;
            int pixels = EuvLithographyScreen.scaled((long) (progress * 1_000_000), 1_000_000, progressWidth);
            if (pixels > 0) graphics.blit(texture, leftPos + (water ? 52 : 64), topPos + progressY,
                    176, 0, pixels, progressHeight);
        }
    }

    private void renderTank(GuiGraphics graphics, HbmFluidTank tank, int x, int y, int width, int height) {
        int fill = EuvLithographyScreen.scaled(tank.getFill(), tank.getMaxFill(), height);
        if (fill == 0 || tank.isEmpty()) return;
        int tint = tank.getTankType().getGuiTint();
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(((tint >>> 16) & 255) / 255F, ((tint >>> 8) & 255) / 255F, (tint & 255) / 255F, 1);
        for (int dy = 0; dy < fill; dy += 16) {
            int tile = Math.min(16, fill - dy);
            graphics.blit(tank.getTankType().getTexture(), leftPos + x, topPos + y + height - dy - tile,
                    0, 16 - tile, width, tile, 16, 16);
        }
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
    }

    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, playerInventoryTitle, 8, inventoryLabelY, 0x404040, false);
    }
    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partial);
        int energyX = grower ? 134 : water ? 152 : 147, energyY = water || grower ? 18 : 17;
        int height = water || grower ? 52 : 34, width = 16;
        if (isHovering(energyX, energyY, width, height, mouseX, mouseY))
            LegacyGuiElements.renderElectricityTooltip(graphics, font, mouseX, mouseY,
                    leftPos + energyX, topPos + energyY, width, height, menu.machine().getPower(), menu.machine().getMaxPower());
        else for (int i = 0; i < menu.machine().getAllTanks().size(); i++) {
            int tankX = grower ? 100 : water ? WATER_TANK_X[i] : 13;
            if (!isHovering(tankX, grower ? 7 : water ? 20 : 17, 16, 52, mouseX, mouseY)) continue;
            var tank = HbmFluidGuiHelper.snapshot(menu.machine().getAllTanks().get(i));
            LegacyGuiElements.renderFluidTooltip(graphics, font, tank, tank.tooltip(hasShiftDown()), mouseX, mouseY);
        }
        LegacyGuiElements.renderCleanroomWarning(graphics, font, leftPos, topPos, mouseX, mouseY, menu.cleanroomWarning());
        renderTooltip(graphics, mouseX, mouseY);
    }
}
