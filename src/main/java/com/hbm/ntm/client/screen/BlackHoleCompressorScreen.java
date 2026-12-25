package com.hbm.ntm.client.screen;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.blockentity.BlackHoleCompressorBlockEntity;
import com.hbm.ntm.menu.BlackHoleCompressorMenu;
import com.hbm.ntm.util.HbmTextUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.TooltipFlag;

/** The user's 256x256 sheet is kept unchanged; only its authored gauge regions animate. */
public final class BlackHoleCompressorScreen extends AbstractContainerScreen<BlackHoleCompressorMenu> {
    public static final ResourceLocation TEXTURE = new ResourceLocation(HbmNtm.MOD_ID,
            "textures/gui/processing/gui_bh.png");
    private static final String KEY = "gui.hbm_ntm_rebirth.black_hole_compressor.";

    public BlackHoleCompressorScreen(BlackHoleCompressorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 212;
        imageHeight = 208;
    }

    @Override protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.enableBlend();
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        var machine = menu.machine();
        int energy = scaled(machine.getPower(), machine.getMaxPower(), 62);
        if (energy > 0) {
            // The original swatch is 61px high; the recess has 62 inner pixels.
            int sourceHeight = Math.max(1, scaled(energy, 62, 61));
            graphics.blit(TEXTURE, leftPos + 8, topPos + 18 + 62 - energy, 16, energy,
                    212, 61 - sourceHeight, 16, sourceHeight, 256, 256);
        }
        int mass = scaledFraction(machine.getBlackHoleMass(partialTick), 81);
        if (mass > 0) graphics.blit(TEXTURE, leftPos + 188, topPos + 17 + 81 - mass,
                229, 81 - mass, 16, mass);
        int progress = scaled(machine.getProgressMillis(), machine.getProcessMillis(), 99);
        if (progress > 0) graphics.blit(TEXTURE, leftPos + 46, topPos + 82, 0, 243, progress, 13);
        RenderSystem.disableBlend();
    }

    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        // The artwork deliberately reserves no machine-title or inventory-label strip.
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 300);
        for (int slot = 0; slot < 2; slot++) {
            int total = menu.inputCount(slot);
            var shown = menu.getSlot(slot).getItem();
            if (shown.isEmpty() || total <= shown.getMaxStackSize() || shown.getCount() != 1) continue;
            int x = menu.getSlot(slot).x, y = menu.getSlot(slot).y;
            String amount = Integer.toString(total);
            float scale = font.width(amount) > 16 ? 0.5F : 1.0F;
            graphics.pose().pushPose();
            graphics.pose().translate(x + 16 - font.width(amount) * scale, y + (scale < 1 ? 12 : 9), 0);
            graphics.pose().scale(scale, scale, 1);
            graphics.drawString(font, amount, 0, 0, 0xFFFFFF, true);
            graphics.pose().popPose();
        }
        graphics.pose().popPose();
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        var machine = menu.machine();
        if ((isHovering(44, 23, 16, 16, mouseX, mouseY) || isHovering(44, 41, 16, 16, mouseX, mouseY))
                && menu.getCarried().isEmpty()) {
            int input = isHovering(44, 23, 16, 16, mouseX, mouseY) ? 0 : 1;
            var tooltip = new java.util.ArrayList<Component>();
            if (!menu.getSlot(input).getItem().isEmpty()) tooltip.addAll(menu.getSlot(input).getItem().getTooltipLines(
                    minecraft.player, minecraft.options.advancedItemTooltips ? TooltipFlag.Default.ADVANCED : TooltipFlag.Default.NORMAL));
            tooltip.add(Component.translatable(KEY + "stored", menu.inputCount(input), BlackHoleCompressorBlockEntity.INPUT_CAPACITY));
            tooltip.add(Component.translatable(KEY + (machine.isInputExtractionEnabled() ? "unlocked" : "locked")));
            graphics.renderComponentTooltip(font, tooltip, mouseX, mouseY);
            return;
        }
        if (isHovering(8, 18, 16, 62, mouseX, mouseY)) {
            var tooltip = new java.util.ArrayList<Component>();
            tooltip.add(Component.literal(HbmTextUtil.shortNumber(machine.getPower()) + "/"
                    + HbmTextUtil.shortNumber(machine.getMaxPower()) + " HE"));
            tooltip.add(Component.translatable(KEY + "power", HbmTextUtil.formatEnergyPerSecond(machine.getPowerRequirement())));
            if (!machine.isEnabled()) tooltip.add(Component.translatable(KEY + "disabled"));
            if (!machine.isBatchEnabled()) tooltip.add(Component.translatable(KEY + "batch_disabled"));
            LegacyGuiElements.renderTooltip(graphics, font, tooltip, mouseX, mouseY);
        } else if (isHovering(188, 17, 16, 81, mouseX, mouseY)) {
            LegacyGuiElements.renderTooltip(graphics, font, List.of(
                    Component.translatable(KEY + "mass", String.format(Locale.ROOT, "%.1f", machine.getBlackHoleMass() * 100)),
                    Component.translatable(KEY + "lifetime", seconds(machine.getRemainingMillis()))), mouseX, mouseY);
        } else if (isHovering(45, 81, 117, 15, mouseX, mouseY) && machine.getProcessMillis() > 0) {
            LegacyGuiElements.renderTooltip(graphics, font, List.of(
                    Component.translatable(KEY + "progress", seconds(machine.getProgressMillis()), seconds(machine.getProcessMillis())),
                    Component.translatable(KEY + "speed", String.format(Locale.ROOT, "%.3f", machine.getLockedSpeed()))),
                    mouseX, mouseY);
        } else if (!menu.getSlot(2).hasItem() && isHovering(91, 33, 16, 16, mouseX, mouseY)) {
            LegacyGuiElements.renderTooltip(graphics, font, List.of(
                    Component.translatable("item.hbm_ntm_rebirth.particle_digamma"),
                    Component.translatable(KEY + "particle")), mouseX, mouseY);
        }
        renderTooltip(graphics, mouseX, mouseY);
    }

    private static String seconds(long millis) { return BigDecimal.valueOf(Math.max(0, millis), 3).toPlainString(); }
    private static int scaled(long value, long capacity, int pixels) {
        return capacity <= 0 ? 0 : scaledFraction((double) value / capacity, pixels);
    }
    private static int scaledFraction(double fraction, int pixels) {
        return !Double.isFinite(fraction) ? 0 : (int) (Math.max(0, Math.min(1, fraction)) * pixels);
    }
}
