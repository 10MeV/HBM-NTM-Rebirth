package com.hbm.ntm.client.screen;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.menu.RBMKControlAutoMenu;
import com.hbm.ntm.network.ModMessages;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

public class RBMKControlAutoScreen extends AbstractContainerScreen<RBMKControlAutoMenu> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(HbmNtm.MOD_ID, "textures/gui/reactors/gui_rbmk_control_auto.png");
    private final EditBox[] fields = new EditBox[4];
    private final int[] displayedSettings = new int[4];

    public RBMKControlAutoScreen(RBMKControlAutoMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 186;
        inventoryLabelY = imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();
        for (int i = 0; i < fields.length; i++) {
            if (fields[i] == null) displayedSettings[i] = setting(i);
            String value = fields[i] == null ? Integer.toString(displayedSettings[i]) : fields[i].getValue();
            fields[i] = LegacyGuiElements.createLegacyTextField(font, leftPos + 30, topPos + 27 + 11 * i,
                    26, 8, i < 2 ? 3 : 4, value, 0xFFFFFF);
            addRenderableWidget(fields[i]);
        }
    }

    private int setting(int index) {
        return switch (index) {
            case 0 -> menu.getLevelUpper();
            case 1 -> menu.getLevelLower();
            case 2 -> menu.getHeatUpper();
            default -> menu.getHeatLower();
        };
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        for (int i = 0; i < fields.length; i++) {
            int value = setting(i);
            if (value == displayedSettings[i]) continue;
            // Late menu packets may correct a stale column snapshot. Keep any
            // edits the player has already made, including an empty field.
            if (fields[i].getValue().equals(Integer.toString(displayedSettings[i]))) {
                fields[i].setValue(Integer.toString(value));
            }
            displayedSettings[i] = value;
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        return LegacyGuiElements.handleTextFieldKey(getFocused(), keyCode, scanCode, modifiers)
                || super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        int height = menu.getLevelHeight();
        if (height > 0) {
            graphics.blit(TEXTURE, leftPos + 124, topPos + 29, 176, 56 - height, 8, height);
        }
        int function = Mth.clamp(menu.getFunction(), 0, 2);
        graphics.blit(TEXTURE, leftPos + 59, topPos + 27, 184, function * 19, 26, 19);
        if (menu.isPoweredControlRod()) {
            graphics.blit(TEXTURE, leftPos + 136, topPos + 21, 210, menu.hasPower() ? 16 : 0, 16, 16);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, imageWidth / 2 - font.width(title) / 2, 6, 0x404040, false);
        graphics.drawString(font, playerInventoryTitle, 8, inventoryLabelY, 0x404040, false);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        LegacyGuiElements.unfocusTextFieldOutside(this, mouseX, mouseY);
        boolean handled = super.mouseClicked(mouseX, mouseY, button);
        if (LegacyGuiElements.checkClick(mouseX, mouseY, leftPos, topPos, 28, 70, 30, 10)) {
            saveFields();
            return true;
        }
        for (int k = 0; k < 3; k++) {
            if (LegacyGuiElements.checkClick(mouseX, mouseY, leftPos, topPos, 61, 48 + k * 11, 22, 10)) {
                CompoundTag tag = new CompoundTag();
                tag.putInt(RBMKColumnKeys.FUNCTION, k);
                send(tag);
                return true;
            }
        }
        return handled;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        // The legacy power icon overlaps the right edge of the level hitbox by four pixels.
        if (menu.isPoweredControlRod()
                && LegacyGuiElements.checkClick(mouseX, mouseY, leftPos, topPos, 136, 21, 16, 16)) {
            LegacyGuiElements.renderElectricityTooltip(graphics, font, mouseX, mouseY,
                    leftPos + 136, topPos + 21, 16, 16, menu.getPower(), menu.getMaxPower());
        } else if (LegacyGuiElements.checkClick(mouseX, mouseY, leftPos, topPos, 124, 29, 16, 56)) {
            LegacyGuiElements.renderTextTooltip(graphics, font, mouseX, mouseY, menu.getLevelPercent() + "%");
        }
        renderLegacyTooltips(graphics, mouseX, mouseY);
        renderTooltip(graphics, mouseX, mouseY);
    }

    private void renderLegacyTooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        String function = switch (Mth.clamp(menu.getFunction(), 0, 2)) {
            case 1 -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.9713b9652105").getString();
            case 2 -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.df6d3471411b").getString();
            default -> net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.63f4fd67bdda").getString();
        };
        LegacyGuiElements.renderInfoTextTooltip(graphics, font, mouseX, mouseY,
                leftPos + 58, topPos + 26, 28, 19, function);
        LegacyGuiElements.renderInfoTextTooltip(graphics, font, mouseX, mouseY,
                leftPos + 61, topPos + 48, 22, 10, net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.513ec7459283").getString());
        LegacyGuiElements.renderInfoTextTooltip(graphics, font, mouseX, mouseY,
                leftPos + 61, topPos + 59, 22, 10, net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.a89f79b1235a").getString());
        LegacyGuiElements.renderInfoTextTooltip(graphics, font, mouseX, mouseY,
                leftPos + 61, topPos + 70, 22, 10, net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.446d589fff08").getString());
        LegacyGuiElements.renderInfoTextTooltip(graphics, font, mouseX, mouseY,
                leftPos + 28, topPos + 26, 30, 10, net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.f6d591b0f8c5").getString(),
                net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.65c395844149").getString());
        LegacyGuiElements.renderInfoTextTooltip(graphics, font, mouseX, mouseY,
                leftPos + 28, topPos + 37, 30, 10, net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.0429383363be").getString(),
                net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.6f8cc4101198").getString());
        LegacyGuiElements.renderInfoTextTooltip(graphics, font, mouseX, mouseY,
                leftPos + 28, topPos + 48, 30, 10, net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.01b583c66bd9").getString(), net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.a7fd23d3509a").getString());
        LegacyGuiElements.renderInfoTextTooltip(graphics, font, mouseX, mouseY,
                leftPos + 28, topPos + 59, 30, 10, net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.9889a5d272fc").getString(), net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.4a3d85142b99").getString());
        LegacyGuiElements.renderInfoTextTooltip(graphics, font, mouseX, mouseY,
                leftPos + 28, topPos + 70, 30, 10, net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.4c61eb3b06e7").getString());
    }

    private void saveFields() {
        CompoundTag tag = new CompoundTag();
        tag.putDouble(RBMKColumnKeys.LEVEL_UPPER, parseClamped(fields[0], 100));
        tag.putDouble(RBMKColumnKeys.LEVEL_LOWER, parseClamped(fields[1], 100));
        tag.putDouble(RBMKColumnKeys.HEAT_UPPER, parseClamped(fields[2], 9999));
        tag.putDouble(RBMKColumnKeys.HEAT_LOWER, parseClamped(fields[3], 9999));
        send(tag);
    }

    private int parseClamped(EditBox box, int max) {
        int value;
        try {
            value = (int) Double.parseDouble(box.getValue().trim());
        } catch (NumberFormatException ignored) {
            value = 0;
        }
        value = Mth.clamp(value, 0, max);
        box.setValue(Integer.toString(value));
        return value;
    }

    private void send(CompoundTag tag) {
        LegacyGuiElements.playClickSound();
        ModMessages.sendTileControl(menu.getBlockEntity().getBlockPos(), tag);
    }
}
