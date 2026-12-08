package com.hbm.ntm.client.screen;

import com.hbm.inventory.material.Mats;
import com.hbm.inventory.material.NTMMaterial;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.menu.FoundryTankMenu;
import com.hbm.ntm.menu.FoundryTankLayout;
import java.util.ArrayList;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public class FoundryTankScreen extends AbstractContainerScreen<FoundryTankMenu> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(HbmNtm.MOD_ID,
            "textures/gui/processing/gui_foundry_tank.png");
    public FoundryTankScreen(FoundryTankMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title); imageWidth = 176; imageHeight = 214;
        titleLabelY = 104; inventoryLabelX = 8; inventoryLabelY = 120;
    }
    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, (imageWidth - font.width(title)) / 2, titleLabelY, 0xFFFFFF, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0x404040, false);
    }
    @Override protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        int x = leftPos + FoundryTankLayout.X, y = topPos + FoundryTankLayout.Y;
        graphics.enableScissor(x, y, x + FoundryTankLayout.WIDTH, y + FoundryTankLayout.HEIGHT);
        try {
            long previous = 0;
            for (var stack : menu.getMaterials()) {
                int bottom = FoundryTankLayout.height(previous, menu.capacity());
                previous += stack.amount;
                int top = FoundryTankLayout.height(previous, menu.capacity());
                if (top <= bottom) continue;
                int color = stack.material.moltenColor;
                graphics.setColor(((color >> 16) & 255) / 255F, ((color >> 8) & 255) / 255F, (color & 255) / 255F, 1);
                int u = stack.material.smeltable == NTMMaterial.SmeltingBehavior.ADDITIVE ? 210 : 176;
                graphics.blit(TEXTURE, x, y + FoundryTankLayout.HEIGHT - top, u, 89 - top,
                        FoundryTankLayout.WIDTH, top - bottom);
            }
        } finally { graphics.setColor(1, 1, 1, 1); graphics.disableScissor(); }
    }
    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics); super.render(graphics, mouseX, mouseY, partialTick);
        if (isHovering(FoundryTankLayout.X, FoundryTankLayout.Y, FoundryTankLayout.WIDTH, FoundryTankLayout.HEIGHT, mouseX, mouseY)) {
            var lines = new ArrayList<Component>(); long total = 0;
            for (var stack : menu.getMaterials()) {
                total += stack.amount;
                lines.add(Component.translatable(stack.material.getUnlocalizedName()).append(": ")
                        .append(Mats.formatAmountComponent(stack.amount, hasShiftDown())));
            }
            lines.add(Component.literal(Mats.formatAmount((int) total, hasShiftDown()) + " / "
                    + Mats.formatAmount(menu.capacity(), hasShiftDown())));
            graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
        }
        renderTooltip(graphics, mouseX, mouseY);
    }
}
