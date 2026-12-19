package com.hbm.ntm.client;

import com.hbm.ntm.armor.jetpack.JetpackGuns;
import com.hbm.ntm.armor.jetpack.JetpackMode;
import com.hbm.ntm.armor.jetpack.JetpackPart;
import com.hbm.ntm.armor.jetpack.ModularJetpackItem;
import com.hbm.ntm.bullet.SednaMagazineConfig;
import com.hbm.ntm.config.HbmClientConfig;
import com.hbm.ntm.config.HudPanel;
import com.hbm.ntm.item.HbmFluidContainerItem;
import com.hbm.ntm.item.SednaGunItem;
import com.hbm.ntm.network.HbmKeybind;
import com.hbm.ntm.player.HbmPlayerProperties;
import com.hbm.ntm.registry.ModItems;
import java.util.EnumMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** RenderScreenOverlay#renderJetpackHUD, with text widths measured after translation and rebinding. */
final class ModularJetpackHud {
    private static final int GRAY = 0xFFB0B0B0;
    private static final int BLACK = 0xFF000000;
    private static final int GREEN = 0xFF00FF00;
    private static final int RED = 0xFFFF0000;
    private static final int YELLOW = 0xFFFFFF00;
    private static final int WHITE = 0xFFFFFFFF;
    private static final Component ENABLED = Component.translatable("jetpack.hud.enabled");
    private static final Component DISABLED = Component.translatable("jetpack.hud.disabled");
    private static final Component SPEED = Component.translatable("jetpack.hud.speed");
    private static final Component MODES = Component.translatable("jetpack.hud.modes");
    private static final EnumMap<JetpackPart, ItemStack> CANISTERS = new EnumMap<>(JetpackPart.class);
    private static final Component[] MODE_NAMES = JetpackMode.ALL.stream()
            .map(mode -> Component.translatable(mode.translation)).toArray(Component[]::new);

    // Inventory searches for belt ammo run at most once per player tick, independent of display FPS.
    private static int lastPlayer, lastTick = -1;
    private static Language lastLanguage;
    private static SednaMagazineConfig lastMagazine;
    private static SednaGunItem.MagazineDisplay ammo;
    private static Component velocity, fuelLabel;
    private static int lastPercent = -1;
    private static String toggle, down, up, cycle;

    private static String label(HbmKeybind key) {
        return "[" + HbmClientKeybinds.label(key).getString() + "]";
    }

    private static void update(Player player, ItemStack pack, SednaMagazineConfig magazine) {
        // A resource reload can change key labels and panel width while single-player is paused.
        Language language = Language.getInstance();
        if (lastTick == player.tickCount && lastPlayer == player.getId() && lastMagazine == magazine
                && lastLanguage == language) return;
        lastLanguage = language;
        lastTick = player.tickCount;
        lastPlayer = player.getId();
        lastMagazine = magazine;
        ammo = magazine == null ? null : SednaGunItem.magazineDisplay(pack, player, magazine);
        double dx = player.getX() - player.xo, dy = player.getY() - player.yo, dz = player.getZ() - player.zo;
        long speed = Math.round(Math.sqrt(dx * dx + dy * dy + dz * dz) * 2000);
        velocity = Component.translatable("jetpack.hud.velocity",
                (speed / 100) + "." + (speed / 10 % 10) + (speed % 10));
        toggle = label(HbmKeybind.TOGGLE_JETPACK);
        down = label(HbmKeybind.THROTTLE_DOWN_JETPACK);
        up = label(HbmKeybind.THROTTLE_UP_JETPACK);
        cycle = label(HbmKeybind.CYCLE_JETPACK);
    }

    static void render(GuiGraphics g, int screenWidth, int screenHeight, Player player, ItemStack pack) {
        Minecraft client = Minecraft.getInstance();
        Font font = client.font;
        // The editor can request a sample without constructing or equipping an item.
        boolean sample = pack.isEmpty();
        JetpackPart tank = sample ? JetpackPart.TANK_JETFUEL : JetpackPart.in(pack, JetpackPart.Slot.TANK);
        JetpackMode current = sample ? JetpackMode.STABILIZER_HOVER : ModularJetpackItem.mode(pack);
        update(player, pack, JetpackGuns.magazine(pack));
        boolean enabled = sample || HbmPlayerProperties.isBackpackEnabled(player);
        Component status = enabled ? ENABLED : DISABLED;
        int width = Math.max(120, font.width(toggle) + font.width(status) + 12);
        width = Math.max(width, font.width(down) + font.width(up) + 56);
        width = Math.max(width, font.width(SPEED) + font.width(velocity) + 12);
        width = Math.max(width, font.width(cycle) + font.width(MODES) + 12);
        if (ammo != null) width = Math.max(width, 30 + font.width(ammo.text()));
        int available = 0;
        for (JetpackMode mode : JetpackMode.ALL) {
            if (sample ? mode.winged() : !mode.supported(pack)) continue;
            available |= 1 << mode.ordinal();
            width = Math.max(width, font.width(MODE_NAMES[mode.ordinal()]) + 10);
        }
        int height = 50 + 10 * Integer.bitCount(available) + (ammo == null ? 0 : 20) + (tank == null ? 0 : 20);
        float scale = HbmClientConfig.JETPACK_HUD_SCALE.get().floatValue();
        int x = HbmClientConfig.JETPACK_HUD_OFFSET_HORIZONTAL.get();
        int y = HbmClientConfig.JETPACK_HUD_OFFSET_VERTICAL.get();
        boolean defaultOffsets = x == 5 && y == 5;
        if (HbmClientConfig.JETPACK_HUD_MIRROR_HORIZONTALLY.get()) x = (int) (screenWidth / scale) - width - x;
        if (HbmClientConfig.JETPACK_HUD_MIRROR_VERTICALLY.get()) {
            y = (int) (screenHeight / scale) - height - y;
            if (defaultOffsets && HudLayout.coversHotbar(HudPanel.JETPACK, screenWidth, x * scale, (x + width) * scale)) {
                y = Math.max(0, y - (int) Math.ceil(ArmorModuleHud.STACK_HEIGHT / scale));
            }
        }
        g.pose().pushPose();
        try {
            if (HudLayout.needsLayout(HudPanel.JETPACK)) {
                int left = Math.round(x * scale);
                int top = Math.round(y * scale);
                HudLayout.Box box = HudLayout.place(HudPanel.JETPACK, screenWidth, screenHeight,
                        left, top, (int) Math.ceil(width * scale), (int) Math.ceil(height * scale));
                // Keep the old fractional origin on automatic axes, including hotbar avoidance.
                g.pose().translate(box.x() == left ? x * scale : box.x(), box.y() == top ? y * scale : box.y(), 0);
            } else {
                g.pose().translate(x * scale, y * scale, 0);
            }
            g.pose().scale(scale, scale, 1);
            g.fill(0, 0, width, height, 0xFF404040);
            g.renderOutline(1, 1, width - 2, height - 2, BLACK);
            g.drawString(font, toggle, 4, 4, GRAY);
            g.drawString(font, status, 8 + font.width(toggle), 4, enabled ? GREEN : RED);
            g.drawString(font, down, 4, 14, GRAY);
            int start = 8 + font.width(down);
            int opening = sample ? 30 : (int) Math.round(ModularJetpackItem.throttle(pack) * 40);
            g.fill(start, 14, start + 40, 21, BLACK);
            if (opening > 0) g.fill(start, 14, start + opening, 21, WHITE);
            g.drawString(font, up, start + 44, 14, GRAY);
            g.drawString(font, SPEED, 4, 24, GRAY);
            g.drawString(font, velocity, width - 4 - font.width(velocity), 24, WHITE);
            int line = 36;
            g.fill(1, line - 2, width - 1, line - 1, BLACK);
            if (ammo != null) {
                g.renderItem(ammo.icon(), 4, line);
                g.drawString(font, ammo.text(), 26, line + 5, ammo.amount() > 0 ? WHITE : RED);
                line += 20;
                g.fill(1, line - 3, width - 1, line - 2, BLACK);
            }
            if (tank != null) {
                g.renderItem(CANISTERS.computeIfAbsent(tank,
                        t -> ((HbmFluidContainerItem) ModItems.CANISTER_FULL.get()).createFilledStack(t.fuel)), 4, line - 1);
                int percent = sample ? 75 : (int) Math.round(ModularJetpackItem.getFuel(pack) * 100D / ModularJetpackItem.maxFuel(pack));
                if (percent != lastPercent) {
                    lastPercent = percent;
                    fuelLabel = Component.translatable("jetpack.hud.percent", percent);
                }
                g.drawString(font, fuelLabel, 26, line + 4,
                        percent > 25 ? GREEN : percent > 10 ? YELLOW : RED);
                line += 20;
                g.fill(1, line - 3, width - 1, line - 2, BLACK);
            }
            g.drawString(font, cycle, 4, line, GRAY);
            g.drawString(font, MODES, 8 + font.width(cycle), line, 0xFFFF8000);
            for (JetpackMode mode : JetpackMode.ALL) {
                if ((available & 1 << mode.ordinal()) == 0) continue;
                line += 10;
                g.drawString(font, MODE_NAMES[mode.ordinal()], 4, line, mode == current ? YELLOW : WHITE);
            }
        } finally {
            g.pose().popPose();
        }
    }

    private ModularJetpackHud() {}
}
