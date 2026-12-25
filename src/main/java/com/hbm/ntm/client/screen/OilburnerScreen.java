package com.hbm.ntm.client.screen;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.blockentity.OilburnerBlockEntity;
import com.hbm.ntm.fluid.trait.FlammableFluidTrait;
import com.hbm.ntm.menu.OilburnerMenu;
import com.hbm.ntm.network.ModMessages;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

public class OilburnerScreen extends AbstractContainerScreen<OilburnerMenu> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(HbmNtm.MOD_ID, "textures/gui/machine/gui_oilburner.png");
    private static final NumberFormat NUMBER_FORMAT = NumberFormat.getIntegerInstance(Locale.US);
    private boolean usingSlider;
    private int burnRate;

    public OilburnerScreen(OilburnerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 203;
        titleLabelY = 6;
        inventoryLabelX = 8;
        inventoryLabelY = imageHeight - 96 + 2;
        burnRate = Math.max(1, menu.getSetting());
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        int heat = Mth.clamp(menu.heatBarHeight(), 0, 52);
        if (heat > 0) {
            graphics.blit(TEXTURE, leftPos + 116, topPos + 69 - heat, 194, 52 - heat, 16, heat);
        }
        int slider = (burnRate - 1) * 32 / Math.max(1, menu.getMaxBurnRate() - 1);
        graphics.blit(TEXTURE, leftPos + 71 + Mth.clamp(slider, 0, 32), topPos + 23, 210, 14, 4, 8);
        if (menu.isOn()) {
            graphics.blit(TEXTURE, leftPos + 70, topPos + 54, 210, 0, 35, 14);
            if (menu.getTankData() != null
                    && !menu.getTankData().isEmpty()
                    && menu.getTankData().type().hasTrait(FlammableFluidTrait.class)) {
                graphics.blit(TEXTURE, leftPos + 79, topPos + 34, 176, 0, 18, 18);
            }
        }
        LegacyFluidGuiRenderer.renderVerticalTank(graphics, leftPos + 44, topPos + 69, 16, 52,
                menu.getTankData());
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, imageWidth / 2 - font.width(title) / 2, 6, 0x404040, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0x404040, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (usingSlider) {
            updateBurnRate(mouseX);
        } else {
            burnRate = Mth.clamp(menu.getSetting(), 1, menu.getMaxBurnRate());
        }
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        if (usingSlider || isSliderHovered(mouseX, mouseY)) {
            graphics.renderTooltip(font, Component.literal(burnRate + " mB/t"), mouseX, mouseY);
        } else if (LegacyGuiElements.checkClick(mouseX, mouseY, leftPos, topPos, 116, 17, 16, 52)) {
            graphics.renderTooltip(font, split(List.of(Component.literal(NUMBER_FORMAT.format(
                    menu.getHeatEnergy())
                    + " / " + NUMBER_FORMAT.format(menu.getMaxHeatEnergy()) + " TU"))), mouseX, mouseY);
        } else if (LegacyGuiElements.checkClick(mouseX, mouseY, leftPos, topPos, 79, 34, 18, 18)
                && menu.getTankData() != null
                && menu.getTankData().type().hasTrait(FlammableFluidTrait.class)) {
            graphics.renderTooltip(font, split(List.of(
                    Component.literal(burnRate + " mB/t"),
                    Component.literal(NUMBER_FORMAT.format(legacyHeatOutputPerTick()) + " TU/t"))),
                    mouseX, mouseY);
        } else if (LegacyGuiElements.checkClick(mouseX, mouseY, leftPos, topPos, 44, 17, 16, 52)) {
            LegacyGuiElements.renderFluidTooltip(graphics, font, menu.getTankData(),
                    menu.getTankTooltip(hasShiftDown()), mouseX, mouseY);
        } else if (!LegacyGuiElements.hasItemTooltip(hoveredSlot, menu.getCarried())
                && LegacyGuiElements.checkClick(mouseX, mouseY, leftPos, topPos, 80, 73, 16, 16)) {
            LegacyGuiElements.renderUpgradeInfoTooltip(graphics, font, mouseX, mouseY,
                    leftPos + 80, topPos + 73, 16, 16, menu);
        }
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        boolean handled = super.mouseClicked(mouseX, mouseY, button);
        if ((button == 0 || button == 1) && isSliderHovered(mouseX, mouseY)) {
            usingSlider = true;
            updateBurnRate(mouseX);
            LegacyGuiElements.playClickSound();
            return true;
        }
        if (LegacyGuiElements.checkClick(mouseX, mouseY, leftPos, topPos, 80, 54, 16, 14)) {
            ModMessages.sendLegacyButton(menu.getBlockEntity().getBlockPos(), 0, OilburnerBlockEntity.CONTROL_TOGGLE);
            LegacyGuiElements.playClickSound();
            return true;
        }
        return handled;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (usingSlider && (button == 0 || button == 1)) {
            updateBurnRate(mouseX);
            usingSlider = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private boolean isSliderHovered(double mouseX, double mouseY) {
        return mouseX >= leftPos + 70 && mouseX < leftPos + 106
                && mouseY > topPos + 23 && mouseY <= topPos + 31;
    }

    private void updateBurnRate(double mouseX) {
        int selected = Mth.clamp((int) ((mouseX - leftPos - 70) * menu.getMaxBurnRate() / 32),
                1, menu.getMaxBurnRate());
        if (selected != burnRate) {
            burnRate = selected;
            ModMessages.sendLegacyButton(menu.getBlockEntity().getBlockPos(), burnRate,
                    OilburnerBlockEntity.CONTROL_BURN_RATE);
        }
    }

    private int legacyHeatOutputPerTick() {
        FlammableFluidTrait flammable = menu.getTankData().type().getTrait(FlammableFluidTrait.class);
        return flammable == null ? 0
                : (int) (flammable.getHeatEnergyPerBucket() / 1_000L) * burnRate;
    }

    private static List<net.minecraft.util.FormattedCharSequence> split(List<Component> tooltip) {
        return tooltip.stream().map(Component::getVisualOrderText).toList();
    }
}
