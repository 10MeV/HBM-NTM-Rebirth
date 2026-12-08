package com.hbm.ntm.client.screen;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.menu.MiningLaserMenu;
import com.hbm.ntm.network.ModMessages;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public class MiningLaserScreen extends AbstractContainerScreen<MiningLaserMenu> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(HbmNtm.MOD_ID, "textures/gui/machine/gui_laser_miner.png");

    public MiningLaserScreen(MiningLaserMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 222;
        titleLabelY = 4;
        inventoryLabelY = imageHeight - 96 + 2;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        if (menu.isOn()) {
            graphics.blit(TEXTURE, leftPos + 61, topPos + 17, 200, 0, 18, 18);
        }
        int power = menu.getPowerBarHeight(88);
        if (power > 0) {
            graphics.blit(TEXTURE, leftPos + 8, topPos + 106 - power, 176, 88 - power, 16, power);
        }
        int progress = menu.getProgressBarHeight(34);
        if (progress > 0) {
            graphics.blit(TEXTURE, leftPos + 66, topPos + 36, 192, 0, 8, progress);
        }
        LegacyFluidGuiRenderer.renderVerticalTank(graphics, leftPos + 35, topPos + 124, 7, 52, menu.getOilTank());
        LegacyGuiElements.renderInfoPanel(graphics, leftPos + 87, topPos + 31, 8);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, imageWidth / 2 - font.width(title) / 2, titleLabelY, 0x404040, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0x404040, false);
        String width = Integer.toString(menu.getWidth());
        graphics.drawString(font, width, 43 - font.width(width) / 2, 26, 0xFFFFFF, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        if (isLegacyHovering(8, 18, 16, 88, mouseX, mouseY)) {
            LegacyGuiElements.renderElectricityTooltip(graphics, font, mouseX, mouseY,
                    leftPos + 8, topPos + 18, 16, 88, menu.getPower(), menu.getMaxPower());
        } else if (isLegacyHovering(35, 72, 7, 52, mouseX, mouseY)) {
            LegacyGuiElements.renderFluidTooltip(graphics, font, menu.getOilTank(),
                    menu.oilTooltip(false), mouseX, mouseY);
        } else if (isLegacyHovering(87, 31, 8, 8, mouseX, mouseY)) {
            LegacyGuiElements.renderCustomInfoTooltip(graphics, font, mouseX, mouseY,
                    leftPos + 87, topPos + 31, 8, 8, leftPos + 141, topPos + 55, List.of(
                    Component.translatable("text.hbm_ntm_rebirth.a73ed5dde47c"),
                    Component.translatable("text.hbm_ntm_rebirth.4b2da36c351f"),
                    Component.translatable("text.hbm_ntm_rebirth.45fff7ba03d0"),
                    Component.translatable("text.hbm_ntm_rebirth.8a5e3b5a1fe1"),
                    Component.translatable("text.hbm_ntm_rebirth.e6b2bebc68dc"),
                    Component.translatable("text.hbm_ntm_rebirth.146b8a162beb"),
                    Component.translatable("text.hbm_ntm_rebirth.95723b7e8906"),
                    Component.translatable("text.hbm_ntm_rebirth.19ceffb548f2"),
                    Component.translatable("text.hbm_ntm_rebirth.634266397508"),
                    Component.translatable("text.hbm_ntm_rebirth.0319561d1301")));
        }
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && isLegacyHovering(61, 17, 18, 18, mouseX, mouseY)) {
            ModMessages.sendLegacyButton(menu.getBlockEntity().getBlockPos(), 0, 0);
            LegacyGuiElements.playClickSound();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private boolean isLegacyHovering(int x, int y, int width, int height, double mouseX, double mouseY) {
        return LegacyGuiElements.checkClick(mouseX, mouseY, leftPos, topPos, x, y, width, height);
    }
}
