package com.hbm.ntm.client.screen;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.FormattedCharSequence;

/** Wrapped help shared by the radio configuration screens and their overlays. */
final class RadioTooltips {
    private static final long DELAY_MS = 500L;
    private static Screen owner;
    private static String target = "";
    private static long enteredAt;
    private static int anchorX, anchorY;
    private static boolean offered;

    private RadioTooltips() { }

    static void beginFrame(Screen screen) {
        if (owner != screen || !offered) target = "";
        owner = screen;
        offered = false;
    }

    static Component text(String key, Object... args) {
        return Component.translatable("tooltip.hbm_ntm_rebirth.radio." + key, args);
    }

    static void show(GuiGraphics graphics, Font font, int x, int y, Component... lines) {
        if (lines.length == 0) return;
        offered = true;
        StringBuilder identity = new StringBuilder(lines[0].getString());
        // Adjacent controls can share a heading (e.g. "Element 1"). Include
        // their help keys, while excluding live reading/history text.
        for (Component line : lines) {
            if (line.getContents() instanceof TranslatableContents translated)
                identity.append('|').append(translated.getKey()).append(Arrays.toString(translated.getArgs()));
        }
        String next = identity.toString();
        long now = Util.getMillis();
        if (!next.equals(target) || Math.abs(x - anchorX) > 3 || Math.abs(y - anchorY) > 3) {
            target = next;
            anchorX = x;
            anchorY = y;
            enteredAt = now;
        }
        if (now - enteredAt < DELAY_MS) return;
        int width = Math.max(40, Math.min(300, Minecraft.getInstance().getWindow().getGuiScaledWidth() - 24));
        List<FormattedCharSequence> wrapped = new ArrayList<>();
        for (Component line : lines) wrapped.addAll(font.split(line, width));
        graphics.renderTooltip(font, wrapped, x, y);
    }
}
