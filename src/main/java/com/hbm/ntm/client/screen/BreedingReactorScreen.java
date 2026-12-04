package com.hbm.ntm.client.screen;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.menu.BreedingReactorMenu;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public class BreedingReactorScreen extends AbstractContainerScreen<BreedingReactorMenu> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(HbmNtm.MOD_ID, "textures/gui/processing/gui_breeder.png");

    public BreedingReactorScreen(BreedingReactorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 166;
        inventoryLabelY = imageHeight - 96 + 2;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        int width = menu.getProgressWidth(70);
        graphics.blit(TEXTURE, leftPos + 53, topPos + 32, 176, 0, width, 20);
        LegacyGuiElements.renderInfoPanel(graphics, leftPos - 16, topPos + 16, 3);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, imageWidth / 2 - font.width(title) / 2, 6, 0x404040, false);
        graphics.drawString(font, playerInventoryTitle, 8, inventoryLabelY, 0x404040, false);
        String flux = Integer.toString(menu.getFlux());
        graphics.drawString(font, flux, 88 - font.width(flux) / 2, 21, 0x08FF00, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        if (LegacyGuiElements.checkClick(mouseX, mouseY, leftPos, topPos, -16, 16, 16, 16)) {
            LegacyGuiElements.renderCustomInfoTooltip(graphics, font, mouseX, mouseY,
                    leftPos - 16, topPos + 16, 16, 16, leftPos - 8, topPos + 32, List.of(
                    Component.translatable("text.hbm_ntm_rebirth.1a83ad706b62"),
                    Component.translatable("text.hbm_ntm_rebirth.b0ca13af6bd3"),
                    Component.translatable("text.hbm_ntm_rebirth.bbaee12891fd")));
        }
        renderTooltip(graphics, mouseX, mouseY);
    }
}
