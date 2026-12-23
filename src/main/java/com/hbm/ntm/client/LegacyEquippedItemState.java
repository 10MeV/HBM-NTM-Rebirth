package com.hbm.ntm.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

/** ItemRenderer 1.7.10 equip interpolation, independent of modern attack cooldown. */
public final class LegacyEquippedItemState {
    private static LocalPlayer owner;
    private static ItemStack renderedStack = ItemStack.EMPTY;
    private static int renderedSlot = -1;
    private static float previousHeight;
    private static float height;

    public static void tick(Minecraft minecraft) {
        LocalPlayer player = minecraft.player;
        if (owner != player || player == null) {
            owner = player;
            renderedStack = ItemStack.EMPTY;
            renderedSlot = -1;
            previousHeight = height = 0.0F;
        }
        if (player == null || minecraft.isPaused()) return;

        previousHeight = height;
        ItemStack current = player.getMainHandItem();
        boolean same = renderedSlot == player.getInventory().selected && current == renderedStack;
        if (current.isEmpty() && renderedStack.isEmpty()) same = true;
        // The old renderer refreshes the stack without lowering when only NBT,
        // count or the stack instance changes; fuel changes must not dip the saw.
        if (!current.isEmpty() && !renderedStack.isEmpty() && current != renderedStack
                && current.is(renderedStack.getItem()) && current.getDamageValue() == renderedStack.getDamageValue()) {
            renderedStack = current;
            same = true;
        }
        height += Mth.clamp((same ? 1.0F : 0.0F) - height, -0.4F, 0.4F);
        if (height < 0.1F) {
            renderedStack = current;
            renderedSlot = player.getInventory().selected;
        }
    }

    public static float lowering(LocalPlayer player, HumanoidArm arm, float partialTick, float fallback) {
        return owner == player && arm == player.getMainArm()
                ? 1.0F - Mth.lerp(partialTick, previousHeight, height) : fallback;
    }

    public static boolean fullyRaised(LocalPlayer player, HumanoidArm arm) {
        return owner == player && arm == player.getMainArm() && previousHeight == 1.0F && height == 1.0F;
    }

    /** ItemRenderCrucible snaps the old equip fields after the caller has consumed them. */
    public static void snapCrucibleEquip(LocalPlayer player, HumanoidArm arm) {
        if (owner == player && arm == player.getMainArm() && previousHeight != height) {
            previousHeight = height = height < previousHeight ? 0.0F : 1.0F;
        }
    }

    private LegacyEquippedItemState() { }
}
