package com.hbm.ntm.client.screen;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.blockentity.CustomNukeBlockEntity.CustomNukeStats;
import com.hbm.ntm.explosion.CustomNukeExplosion;
import com.hbm.ntm.menu.CustomNukeMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;

public class CustomNukeScreen extends AbstractContainerScreen<CustomNukeMenu> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(HbmNtm.MOD_ID, "textures/gui/weapon/gun_bomb_schematic.png");

    public CustomNukeScreen(CustomNukeMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = CustomNukeMenu.IMAGE_WIDTH;
        imageHeight = CustomNukeMenu.IMAGE_HEIGHT;
        inventoryLabelX = CustomNukeMenu.PLAYER_INV_X;
        inventoryLabelY = imageHeight - 94;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight, 256, 256);
        renderStageIcons(graphics);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        String name = title.getString();
        graphics.drawString(font, name, imageWidth / 2 - font.width(name) / 2, 6, 0x404040, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0x404040, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        renderStageTooltip(graphics, mouseX, mouseY);
    }

    private void renderStageIcons(GuiGraphics graphics) {
        CustomNukeStats stats = menu.stats();
        if (stats.euph() > 0.0F) {
            blitIcon(graphics, 142, 89, 108);
        } else if (stats.schrab() > 0.0F) {
            blitIcon(graphics, 106, 89, 90);
        } else if (stats.amat() > 0.0F) {
            blitIcon(graphics, 70, 89, 54);
        } else if (stats.hydro() > 0.0F) {
            blitIcon(graphics, 52, 89, 36);
        } else if (stats.nuke() > 0.0F) {
            blitIcon(graphics, 34, 89, 18);
        } else if (stats.tnt() > 0.0F) {
            blitIcon(graphics, 16, 89, 0);
        }

        if (menu.hasDirtyOverlay()) {
            blitIcon(graphics, 88, 89, 72);
        }
    }

    private void renderStageTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        int localX = mouseX - leftPos;
        int localY = mouseY - topPos;
        if (localY < 89 || localY >= 107) {
            return;
        }

        CustomNukeStats stats = menu.stats();
        List<Component> lines = null;
        if (inside(localX, 16)) {
            lines = List.of(
                    line(net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.4f1a2ae26786").getString(), stats.tnt(), Math.min(stats.tnt(), CustomNukeExplosion.MAX_TNT), ChatFormatting.YELLOW),
                    Component.translatable("text.hbm_ntm_rebirth.3888b3a05c14", CustomNukeExplosion.MAX_TNT),
                    Component.translatable("text.hbm_ntm_rebirth.da9b9b270760"),
                    Component.translatable("text.hbm_ntm_rebirth.a3fb987745b0").withStyle(ChatFormatting.ITALIC));
        } else if (inside(localX, 34)) {
            lines = List.of(
                    line(net.minecraft.network.chat.Component.translatable("item.warhead.desc.nuclear").getString(), stats.nuke(), stats.adjustedNuke(), ChatFormatting.YELLOW),
                    Component.translatable("text.hbm_ntm_rebirth.89c63d67ccd3"),
                    Component.translatable("text.hbm_ntm_rebirth.3888b3a05c14", CustomNukeExplosion.MAX_NUKE),
                    Component.translatable("text.hbm_ntm_rebirth.0f5fda51f250"),
                    Component.translatable("text.hbm_ntm_rebirth.126090fecaed")
                            .withStyle(ChatFormatting.ITALIC));
        } else if (inside(localX, 52)) {
            lines = List.of(
                    line(net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.baaed10d1877").getString(), stats.hydro(), stats.adjustedHydro(), ChatFormatting.YELLOW),
                    Component.translatable("text.hbm_ntm_rebirth.3550962eafdf"),
                    Component.translatable("text.hbm_ntm_rebirth.3888b3a05c14", CustomNukeExplosion.MAX_HYDRO),
                    Component.translatable("text.hbm_ntm_rebirth.5417413fe445"),
                    Component.translatable("text.hbm_ntm_rebirth.a7a100c45051")
                            .withStyle(ChatFormatting.ITALIC),
                    Component.translatable("text.hbm_ntm_rebirth.2c72e53f13ed")
                            .withStyle(ChatFormatting.ITALIC));
        } else if (inside(localX, 70)) {
            lines = List.of(
                    line(net.minecraft.network.chat.Component.translatable("hbmfluid.amat").getString(), stats.amat(), stats.adjustedAmat(), ChatFormatting.YELLOW),
                    Component.translatable("text.hbm_ntm_rebirth.f89be3946168"),
                    Component.translatable("text.hbm_ntm_rebirth.3888b3a05c14", CustomNukeExplosion.MAX_AMAT),
                    Component.translatable("text.hbm_ntm_rebirth.ad5d08d536d3")
                            .withStyle(ChatFormatting.ITALIC));
        } else if (inside(localX, 88)) {
            lines = List.of(
                    line(net.minecraft.network.chat.Component.translatable("text.hbm_ntm_rebirth.0c2d6179e1dc").getString(), stats.dirty(), Math.min(stats.dirty(), 100.0F), ChatFormatting.YELLOW),
                    Component.translatable("text.hbm_ntm_rebirth.4fd8eeebfedd"),
                    Component.translatable("text.hbm_ntm_rebirth.f7fa02b5f1d5"),
                    Component.translatable("text.hbm_ntm_rebirth.df3556960939"),
                    Component.translatable("text.hbm_ntm_rebirth.cb2f0ec9ee07")
                            .withStyle(ChatFormatting.ITALIC));
        } else if (inside(localX, 106)) {
            lines = List.of(
                    line(net.minecraft.network.chat.Component.translatable("hbmmat.schrabidium").getString(), stats.schrab(), stats.adjustedSchrab(), ChatFormatting.YELLOW),
                    Component.translatable("text.hbm_ntm_rebirth.f89be3946168"),
                    Component.translatable("text.hbm_ntm_rebirth.3888b3a05c14", CustomNukeExplosion.MAX_SCHRAB),
                    Component.translatable("text.hbm_ntm_rebirth.422900013f36")
                            .withStyle(ChatFormatting.ITALIC),
                    Component.translatable("text.hbm_ntm_rebirth.fcbdef498c8a")
                            .withStyle(ChatFormatting.ITALIC));
        } else if (inside(localX, 142)) {
            lines = List.of(
                    Component.translatable("text.hbm_ntm_rebirth.5cc54de2e0ab").withStyle(ChatFormatting.YELLOW),
                    Component.translatable("text.hbm_ntm_rebirth.6bcdf7ed907f").withStyle(ChatFormatting.ITALIC));
        }

        if (lines != null) {
            LegacyGuiElements.renderTooltip(graphics, font, lines, mouseX, mouseY);
        }
    }

    private static boolean inside(int localX, int left) {
        return localX >= left && localX < left + 18;
    }

    private static Component line(String name, float raw, float adjusted, ChatFormatting color) {
        return Component.translatable("text.hbm_ntm_rebirth.f53cf87501f0", (name), fmt(raw), fmt(adjusted)).withStyle(color);
    }

    private static String fmt(float value) {
        return Float.toString(value);
    }

    private void blitIcon(GuiGraphics graphics, int x, int y, int v) {
        graphics.blit(TEXTURE, leftPos + x, topPos + y, 176, v, 18, 18, 256, 256);
    }
}
