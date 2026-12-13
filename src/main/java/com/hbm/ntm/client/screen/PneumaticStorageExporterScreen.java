package com.hbm.ntm.client.screen;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.blockentity.PneumaticStorageExporterBlockEntity;
import com.hbm.ntm.menu.PneumaticStorageExporterMenu;
import com.hbm.ntm.network.ModMessages;
import com.hbm.ntm.network.packet.TileControlPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import java.util.ArrayList;
import java.util.List;

public class PneumaticStorageExporterScreen extends AbstractContainerScreen<PneumaticStorageExporterMenu> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(HbmNtm.MOD_ID, "textures/gui/storage/gui_pneumatic_exporter.png");
    public PneumaticStorageExporterScreen(PneumaticStorageExporterMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); imageWidth = 176; imageHeight = 185; inventoryLabelY = 91; }
    @Override protected void renderBg(GuiGraphics graphics, float partial, int mouseX, int mouseY) { graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight); if (menu.isRorConfigured()) { graphics.blit(TEXTURE, leftPos + 142, topPos + 52, 176, 18, 18, 18); graphics.blit(TEXTURE, leftPos + 14, topPos + 14, 77, 14, 58, 58); } if (!menu.isContinuous()) graphics.blit(TEXTURE, leftPos + 142, topPos + 16, 176, 0, 18, 18); if (menu.getRequestMode() == 1) graphics.blit(TEXTURE, leftPos + 142, topPos + 34, 194, 0, 18, 18); if (menu.getRequestMode() == 2) graphics.blit(TEXTURE, leftPos + 142, topPos + 34, 194, 18, 18, 18); }
    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) { graphics.drawString(font, title, imageWidth / 2 - font.width(title) / 2, 5, 0x404040, false); graphics.drawString(font, playerInventoryTitle, 8, inventoryLabelY, 0x404040, false); }

    private int controlAt(double mouseX, double mouseY) {
        if (LegacyGuiElements.checkClick(mouseX, mouseY, leftPos, topPos, 142, 16, 18, 18)) {
            return PneumaticStorageExporterBlockEntity.CONTROL_CONTINUOUS;
        }
        if (LegacyGuiElements.checkClick(mouseX, mouseY, leftPos, topPos, 142, 34, 18, 18)) {
            return PneumaticStorageExporterBlockEntity.CONTROL_REQUEST_MODE;
        }
        if (LegacyGuiElements.checkClick(mouseX, mouseY, leftPos, topPos, 142, 52, 18, 18)) {
            return PneumaticStorageExporterBlockEntity.CONTROL_ROR_FILTERS;
        }
        return -1;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        boolean handled = super.mouseClicked(mouseX, mouseY, button);
        int control = controlAt(mouseX, mouseY);
        if (control < 0) {
            return handled;
        }
        send(control);
        return true;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partial);
        switch (controlAt(mouseX, mouseY)) {
            case PneumaticStorageExporterBlockEntity.CONTROL_CONTINUOUS -> graphics.renderTooltip(font,
                    menu.isContinuous() ? Component.translatable("text.hbm_ntm_rebirth.32daa46349db")
                            : Component.translatable("text.hbm_ntm_rebirth.f7ad102a69c4"), mouseX, mouseY);
            case PneumaticStorageExporterBlockEntity.CONTROL_REQUEST_MODE -> graphics.renderTooltip(font,
                    switch (menu.getRequestMode()) {
                        case 1 -> Component.translatable("text.hbm_ntm_rebirth.d6ee3708d884");
                        case 2 -> Component.translatable("text.hbm_ntm_rebirth.2ea564039323");
                        default -> Component.translatable("text.hbm_ntm_rebirth.e3ae5bba2ed0");
                    }, mouseX, mouseY);
            case PneumaticStorageExporterBlockEntity.CONTROL_ROR_FILTERS -> graphics.renderComponentTooltip(font,
                    rorTooltip(), mouseX, mouseY);
            default -> renderTooltip(graphics, mouseX, mouseY);
        }
    }

    private List<Component> rorTooltip() { List<Component> lines = new ArrayList<>(); lines.add(Component.translatable("text.hbm_ntm_rebirth.ff22189cfd12", (menu.isRorConfigured() ? net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.5b83689d85e4").getString() : net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.550c0aa5f46d").getString()))); if (menu.isRorConfigured()) for (int i = 0; i < PneumaticStorageExporterBlockEntity.FILTER_SLOT_COUNT; i++) { var filter = menu.getBlockEntity().getRorFilter(i); lines.add(Component.translatable("text.hbm_ntm_rebirth.5352a9c3d5c8", (i + 1), (filter.isEmpty() ? net.minecraft.network.chat.Component.translatable("item.missile.part.size.none").getString() : (net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.c14b2e674d7a").getString() + net.minecraft.core.registries.BuiltInRegistries.ITEM.getId(filter.getItem()) + net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.069083e0f8c5").getString() + filter.getDamageValue() + " x" + filter.getCount())))); } return lines; }
    private void send(int control) { LegacyGuiElements.playClickSound(); ModMessages.sendToServer(new TileControlPacket(menu.getBlockEntity().getBlockPos(), PneumaticStorageExporterBlockEntity.controlTag(control))); }
}
