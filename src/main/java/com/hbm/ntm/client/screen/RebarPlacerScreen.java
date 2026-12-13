package com.hbm.ntm.client.screen;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.item.RebarPlacerItem;
import com.hbm.ntm.menu.RebarPlacerMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public class RebarPlacerScreen extends AbstractContainerScreen<RebarPlacerMenu> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(HbmNtm.MOD_ID,
            "textures/gui/gui_rebar.png");

    public RebarPlacerScreen(RebarPlacerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 182;
        inventoryLabelY = imageHeight - 96 + 2;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        if (!RebarPlacerItem.isValidConcrete(menu.getSlot(0).getItem())) {
            graphics.blit(TEXTURE, leftPos + 87, topPos + 17, 176, 0, 56, 56, 256, 256);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, imageWidth / 2 - font.width(title) / 2, 6, 0x404040, false);
        graphics.drawString(font, playerInventoryTitle, 8, inventoryLabelY, 0x404040, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderConcreteTooltip(graphics, mouseX, mouseY);
        renderTooltip(graphics, mouseX, mouseY);
    }

    private void renderConcreteTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!LegacyGuiElements.isMouseOverSlot(menu.getSlot(0), leftPos, topPos, mouseX, mouseY)
                || menu.getSlot(0).hasItem()) {
            return;
        }
        LegacyGuiElements.renderStackChoices(graphics, font, null,
                RebarPlacerItem.acceptableConcreteStacks(), mouseX, mouseY);
    }
}
