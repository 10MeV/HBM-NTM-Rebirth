package com.hbm.ntm.client.screen;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.blockentity.SolderingStationBlockEntity;
import com.hbm.ntm.menu.SolderingStationMenu;
import com.hbm.ntm.network.ModMessages;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public class SolderingStationScreen extends AbstractContainerScreen<SolderingStationMenu> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(HbmNtm.MOD_ID, "textures/gui/processing/gui_soldering_station.png");

    public SolderingStationScreen(SolderingStationMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 204;
        titleLabelX = 70;
        titleLabelY = 6;
        inventoryLabelY = imageHeight - 96 + 2;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        if (menu.isCollisionPrevention()) {
            graphics.blit(TEXTURE, leftPos + 5, topPos + 66, 192, 14, 10, 10);
        }
        int power = menu.getPowerBarHeight(52);
        if (power > 0) {
            graphics.blit(TEXTURE, leftPos + 152, topPos + 70 - power, 176, 52 - power, 16, power);
        }
        int progress = menu.getProgressWidth(33);
        if (progress > 0) {
            graphics.blit(TEXTURE, leftPos + 72, topPos + 28, 192, 0, progress, 14);
        }
        if (menu.getPower() >= menu.getConsumption()) {
            graphics.blit(TEXTURE, leftPos + 156, topPos + 4, 176, 52, 9, 12);
        }
        LegacyGuiElements.renderInfoPanel(graphics, leftPos + 78, topPos + 67, 8);
        LegacyFluidGuiRenderer.renderHorizontalTank(graphics, leftPos + 35, topPos + 79, 34, 16, menu.getTank());
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        int titleX = 70 - font.width(title) / 2;
        graphics.drawString(font, title, titleX, titleLabelY, 0x404040, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0x404040, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        if (LegacyGuiElements.checkClick(mouseX, mouseY, leftPos, topPos, 152, 18, 16, 52)) {
            LegacyGuiElements.renderElectricityTooltip(graphics, font, mouseX, mouseY,
                    leftPos + 152, topPos + 18, 16, 52, menu.getPower(), menu.getMaxPower());
        } else if (LegacyGuiElements.checkClick(mouseX, mouseY, leftPos, topPos, 35, 63, 34, 16)) {
            LegacyGuiElements.renderFluidTooltip(graphics, font, menu.getTank(),
                    menu.tankTooltip(hasShiftDown()), mouseX, mouseY);
        } else if (LegacyGuiElements.checkClick(mouseX, mouseY, leftPos, topPos, 5, 66, 10, 10)) {
            graphics.renderComponentTooltip(font, List.of(
                    Component.translatable("text.hbm_ntm_rebirth.0e01e99d2345")
                            .append((menu.isCollisionPrevention() ? Component.translatable("text.hbm_ntm_rebirth.e8a01133b135") : Component.translatable("text.hbm_ntm_rebirth.38cca6bea010"))
                                    .withStyle(menu.isCollisionPrevention()
                                            ? ChatFormatting.GREEN : ChatFormatting.RED)),
                    Component.translatable("text.hbm_ntm_rebirth.6f5e333c6ccd"),
                    Component.translatable("text.hbm_ntm_rebirth.8ef2b20baf34")), mouseX, mouseY);
        } else {
            LegacyGuiElements.renderCustomInfoTooltip(graphics, font, mouseX, mouseY,
                    leftPos + 78, topPos + 67, 8, 8, leftPos + 78, topPos + 67,
                    LegacyGuiElements.getUpgradeInfo(menu.getBlockEntity()));
        }
        LegacyGuiElements.renderCleanroomWarning(graphics, font, leftPos, topPos, mouseX, mouseY, menu.cleanroomWarning());
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        boolean handled = super.mouseClicked(mouseX, mouseY, button);
        if (LegacyGuiElements.checkClick(mouseX, mouseY, leftPos, topPos, 5, 66, 10, 10)) {
            ModMessages.sendLegacyButton(menu.getBlockEntity().getBlockPos(), 0,
                    SolderingStationBlockEntity.CONTROL_COLLISION_PREVENTION);
            LegacyGuiElements.playClickSound();
            return true;
        }
        return handled;
    }
}
