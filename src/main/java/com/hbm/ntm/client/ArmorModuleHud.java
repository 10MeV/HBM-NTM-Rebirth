package com.hbm.ntm.client;

import com.hbm.ntm.armor.ArmorModHandler;
import com.hbm.ntm.armor.ArmorModItems;
import com.hbm.ntm.armor.jetpack.ModularJetpackItem;
import com.hbm.ntm.armor.jetpack.JetpackPart;
import com.hbm.ntm.armor.FsbPoweredArmor;
import com.hbm.ntm.config.HudPanel;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class ArmorModuleHud {
    private static final int BAR_WIDTH = 81;
    private static final int ROW_HEIGHT = 4;
    private static final int ROW_Y_FROM_BOTTOM = 61;
    private static final EquipmentSlot[] LEGACY_ORDER = {
            EquipmentSlot.FEET,
            EquipmentSlot.LEGS,
            EquipmentSlot.CHEST,
            EquipmentSlot.HEAD
    };
    static final int STACK_HEIGHT = ROW_Y_FROM_BOTTOM + LEGACY_ORDER.length * ROW_HEIGHT;
    private static final int MAX_BARS_PER_ROW = (ArmorModHandler.MOD_SLOTS + 1) * 2;
    private static final float[] BAR_FRACTIONS = new float[MAX_BARS_PER_ROW];
    private static final int[] BAR_COLORS = new int[MAX_BARS_PER_ROW];

    public static void render(GuiGraphics graphics, int screenWidth, int screenHeight, Player player) {
        if (player == null) {
            return;
        }

        // All four rows share the same complete-set check, even when a chestpiece has a fuel module.
        boolean poweredSet = FsbPoweredArmor.hasFullPoweredSetIgnoreCharge(player);
        HudLayout.Box box = null;
        int row = 0;
        for (EquipmentSlot slot : LEGACY_ORDER) {
            ItemStack armor = player.getItemBySlot(slot);
            int barCount = addBars(armor, poweredSet, 0);
            ItemStack pack = armor;
            if (ArmorModHandler.hasMods(armor)) {
                for (int index = 0; index < ArmorModHandler.MOD_SLOTS; index++) {
                    ItemStack mod = ArmorModHandler.pryMod(armor, index);
                    barCount = addBars(mod, poweredSet, barCount);
                    if (index == ArmorModHandler.plate_only && mod.getItem() instanceof ModularJetpackItem) pack = mod;
                }
            }
            // Both displays can use the same decoded module.
            if (slot == EquipmentSlot.CHEST && pack.getItem() instanceof ModularJetpackItem) {
                ModularJetpackHud.render(graphics, screenWidth, screenHeight, player, pack);
            }
            if (barCount == 0) {
                continue;
            }
            if (box == null) box = bounds(screenWidth, screenHeight);
            drawRow(graphics, box.x(), box.y() + box.height() - 2 - row * ROW_HEIGHT, barCount);
            row++;
        }
    }

    private static HudLayout.Box bounds(int width, int height) {
        // The stack grows up from its bottom row. Switching equipment must not shift that row.
        int rows = LEGACY_ORDER.length * ROW_HEIGHT - 1;
        return HudLayout.place(HudPanel.ARMOR, width, height, width / 2 - 91,
                height - ROW_Y_FROM_BOTTOM + 2 - rows, BAR_WIDTH, rows);
    }

    static void preview(GuiGraphics graphics, int width, int height) {
        HudLayout.Box box = bounds(width, height);
        for (int i = 0; i < LEGACY_ORDER.length; i++) {
            boolean chest = LEGACY_ORDER[i] == EquipmentSlot.CHEST;
            BAR_FRACTIONS[0] = 0.55F + i * 0.1F;
            BAR_COLORS[0] = 0x00FF00;
            if (chest) {
                BAR_FRACTIONS[1] = 0.75F;
                BAR_COLORS[1] = JetpackPart.TANK_JETFUEL.fuel.getColor();
            }
            drawRow(graphics, box.x(), box.y() + box.height() - 2 - i * ROW_HEIGHT, chest ? 2 : 1);
        }
    }

    private static int addBars(ItemStack stack, boolean poweredSet, int count) {
        if (stack.isEmpty()) {
            return count;
        }
        if (poweredSet && stack.getItem() instanceof FsbPoweredArmor powered) {
            long max = powered.getMaxCharge(stack);
            if (max > 0L && count < MAX_BARS_PER_ROW) {
                BAR_FRACTIONS[count] = Mth.clamp((float) powered.getCharge(stack) / (float) max, 0.0F, 1.0F);
                BAR_COLORS[count] = 0x00FF00;
                count++;
            }
        }
        if (stack.getItem() instanceof ModularJetpackItem && count < MAX_BARS_PER_ROW) {
            JetpackPart tank = JetpackPart.in(stack, JetpackPart.Slot.TANK);
            if (tank != null) {
                BAR_FRACTIONS[count] = (float) ModularJetpackItem.getFuel(stack) / ModularJetpackItem.maxFuel(stack);
                BAR_COLORS[count++] = tank.fuel.getColor();
            }
        }
        if (stack.getItem() instanceof ArmorModItems.Jetpack jetpack && count < MAX_BARS_PER_ROW) {
            BAR_FRACTIONS[count] = jetpack.getFuelFraction(stack);
            BAR_COLORS[count] = jetpack.getFuelColor();
            count++;
        }
        return count;
    }

    private static void drawRow(GuiGraphics graphics, int left, int top, int barCount) {
        for (int i = 0; i < barCount; i++) {
            int start;
            int end;
            if (i == 0) {
                start = left;
                end = start + (barCount == 1 ? BAR_WIDTH : 40);
            } else {
                int splitWidth = (int) Math.ceil(40.0F / (barCount - 1));
                start = left + 41 + splitWidth * (i - 1);
                end = i == barCount - 1 ? left + BAR_WIDTH : start + splitWidth;
                if (i != 1) {
                    start++;
                }
            }
            drawBar(graphics, start, end, top, BAR_FRACTIONS[i], BAR_COLORS[i]);
        }
    }

    private static void drawBar(GuiGraphics graphics, int start, int end, int top, float fraction, int color) {
        if (end <= start) {
            return;
        }
        graphics.fill(start, top - 1, end, top + 2, 0xFF404040);
        int fillEnd = start + 1 + Mth.floor(Math.max(0.0F, Math.min(1.0F, fraction)) * (end - start - 1));
        if (fillEnd > start + 1) {
            graphics.fill(start + 1, top, Math.min(fillEnd, end), top + 1, 0xFF000000 | color);
        }
    }

    private ArmorModuleHud() {
    }
}
