package com.hbm.ntm.client.screen;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.fluid.HbmFluidGuiHelper;
import com.hbm.ntm.menu.ZirnoxReactorMenu;
import com.hbm.ntm.network.ModMessages;
import com.hbm.ntm.network.packet.TileControlPacket;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public class ZirnoxReactorScreen extends AbstractContainerScreen<ZirnoxReactorMenu> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(HbmNtm.MOD_ID, "textures/gui/reactors/gui_zirnox.png");

    public ZirnoxReactorScreen(ZirnoxReactorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 230;
        imageHeight = 251;
        inventoryLabelX = 35;
        inventoryLabelY = imageHeight - 96 + 2;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        LegacyGuiElements.drawSmoothGauge(graphics, leftPos + 162, topPos + 112,
                menu.getCarbonDioxideTank().fill() / (double) menu.getCarbonDioxideTank().capacity(),
                5.0D, 2.0D, 1.0D, 0x7F0000);
        LegacyGuiElements.drawSmoothGauge(graphics, leftPos + 198, topPos + 14,
                menu.getHeat() / 100_000.0D, 5.0D, 2.0D, 1.0D, 0x7F0000);
        LegacyGuiElements.drawSmoothGauge(graphics, leftPos + 198, topPos + 34,
                menu.getPressure() / 100_000.0D, 5.0D, 2.0D, 1.0D, 0x7F0000);
        RenderSystem.enableBlend();
        if (menu.isOn()) {
            for (int x = 0; x < 4; x++) {
                for (int y = 0; y < 4; y++) {
                    graphics.blit(TEXTURE, leftPos + 9 + 36 * x, topPos + 9 + 36 * y, 230, 16, 18, 18);
                }
            }
            for (int x = 0; x < 3; x++) {
                for (int y = 0; y < 3; y++) {
                    graphics.blit(TEXTURE, leftPos + 27 + 36 * x, topPos + 27 + 36 * y, 230, 16, 18, 18);
                }
            }
            graphics.blit(TEXTURE, leftPos + 156, topPos + 6, 230, 34, 18, 18);
            graphics.blit(TEXTURE, leftPos + 157, topPos + 26, 230, 0, 16, 16);
        }
        LegacyGuiElements.renderInfoPanel(graphics, leftPos - 16, topPos + 36, 2);
        LegacyGuiElements.renderInfoPanel(graphics, leftPos - 16, topPos + 52, 3);
        if (menu.getWaterTank().fill() <= 0) {
            LegacyGuiElements.renderInfoPanel(graphics, leftPos - 16, topPos + 68, 6);
        }
        if (menu.getCarbonDioxideTank().fill() <= 4000) {
            LegacyGuiElements.renderInfoPanel(graphics, leftPos - 16, topPos + 84, 6);
        }
        LegacyFluidGuiRenderer.renderHorizontalTank(graphics, leftPos + 154, topPos + 72,
                52, 16, menu.getSteamTank());
        LegacyFluidGuiRenderer.renderHorizontalTank(graphics, leftPos + 154, topPos + 90,
                52, 16, menu.getWaterTank());
        RenderSystem.disableBlend();
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0x404040, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTankTooltip(graphics, mouseX, mouseY, menu.getSteamTank(), 154, 56, 52, 16);
        renderTankTooltip(graphics, mouseX, mouseY, menu.getCarbonDioxideTank(), 153, 103, 18, 18);
        renderTankTooltip(graphics, mouseX, mouseY, menu.getWaterTank(), 154, 74, 52, 16);
        if (LegacyGuiElements.checkClick(mouseX, mouseY, leftPos, topPos, 189, 5, 18, 18)) {
            LegacyGuiElements.renderTooltip(graphics, font, List.of(
                    Component.translatable("text.hbm_ntm_rebirth.44bd0a9d177a"),
                    Component.literal("   " + menu.getTemperatureDisplay() + "\u00b0C")), mouseX, mouseY);
        } else if (LegacyGuiElements.checkClick(mouseX, mouseY, leftPos, topPos, 189, 25, 18, 18)) {
            LegacyGuiElements.renderTooltip(graphics, font, List.of(
                    Component.translatable("text.hbm_ntm_rebirth.606f3b4c4e1d"),
                    Component.translatable("text.hbm_ntm_rebirth.5cdf11f9af55", menu.getPressureDisplay())), mouseX, mouseY);
        } else if (LegacyGuiElements.isMouseOver(mouseX, mouseY, leftPos - 16, topPos + 36, 16, 16)) {
            LegacyGuiElements.renderCustomInfoTooltip(graphics, font, mouseX, mouseY,
                    leftPos - 16, topPos + 36, 16, 16, leftPos - 8, topPos + 52,
                    splitLegacyInfo(Component.translatable("desc.gui.zirnox.coolant")));
        } else if (LegacyGuiElements.isMouseOver(mouseX, mouseY, leftPos - 16, topPos + 52, 16, 16)) {
            LegacyGuiElements.renderCustomInfoTooltip(graphics, font, mouseX, mouseY,
                    leftPos - 16, topPos + 52, 16, 16, leftPos - 8, topPos + 68,
                    splitLegacyInfo(Component.translatable("desc.gui.zirnox.pressure")));
        } else if (menu.getWaterTank().fill() <= 0
                && LegacyGuiElements.isMouseOver(mouseX, mouseY, leftPos - 16, topPos + 68, 16, 16)) {
            LegacyGuiElements.renderCustomInfoTooltip(graphics, font, mouseX, mouseY,
                    leftPos - 16, topPos + 68, 16, 16, leftPos - 8, topPos + 84,
                    splitLegacyInfo(Component.translatable("desc.gui.zirnox.warning1")));
        } else if (menu.getCarbonDioxideTank().fill() < 4000
                && LegacyGuiElements.isMouseOver(mouseX, mouseY, leftPos - 16, topPos + 84, 16, 16)) {
            LegacyGuiElements.renderCustomInfoTooltip(graphics, font, mouseX, mouseY,
                    leftPos - 16, topPos + 84, 16, 16, leftPos - 8, topPos + 100,
                    splitLegacyInfo(Component.translatable("desc.gui.zirnox.warning2")));
        }
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        boolean handled = super.mouseClicked(mouseX, mouseY, button);
        if (LegacyGuiElements.checkClick(mouseX, mouseY, leftPos, topPos, 157, 26, 16, 16)) {
            CompoundTag tag = new CompoundTag();
            tag.putBoolean("control", true);
            ModMessages.sendToServer(new TileControlPacket(menu.getBlockEntity().getBlockPos(), tag));
            playClick(menu.isOn() ? 0.75F : 1.0F);
            return true;
        }
        if (LegacyGuiElements.checkClick(mouseX, mouseY, leftPos, topPos, 189, 103, 36, 36)) {
            CompoundTag tag = new CompoundTag();
            tag.putBoolean("vent", true);
            ModMessages.sendToServer(new TileControlPacket(menu.getBlockEntity().getBlockPos(), tag));
            playClick(0.5F);
            return true;
        }
        return handled;
    }

    private void renderTankTooltip(GuiGraphics graphics, int mouseX, int mouseY, HbmFluidGuiHelper.TankData tank,
            int x, int y, int width, int height) {
        if (LegacyGuiElements.checkClick(mouseX, mouseY, leftPos, topPos, x, y, width, height)) {
            LegacyGuiElements.renderFluidTooltip(graphics, font, tank,
                    tank.tooltip(HbmFluidGuiHelper.showHiddenFluidInfo()), mouseX, mouseY);
        }
    }

    private void playClick(float pitch) {
        if (minecraft != null) {
            com.hbm.ntm.sound.LegacySoundPlayer.playUiClient("hbm:block.rbmk_az5_cover", pitch);
        }
    }

    private static List<Component> splitLegacyInfo(Component text) {
        return Arrays.stream(text.getString().split("\\$"))
                .map(line -> (Component) Component.literal(line))
                .toList();
    }
}
