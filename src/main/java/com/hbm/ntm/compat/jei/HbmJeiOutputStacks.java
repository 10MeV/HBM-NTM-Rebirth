package com.hbm.ntm.compat.jei;

import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.recipe.HbmItemOutput;
import com.hbm.ntm.recipe.ItemProcessingRecipe;
import com.hbm.ntm.recipe.RecipeDisplayStacks;
import com.hbm.ntm.util.HbmItemStackUtil;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.world.item.ItemStack;

/** Display-only copies: retain the effective weighted chance from the recipe model. */
final class HbmJeiOutputStacks {
    private HbmJeiOutputStacks() {
    }

    static boolean isRealOutput(ItemStack stack) {
        return !stack.isEmpty() && !stack.is(net.minecraft.world.item.Items.BARRIER)
                && !stack.is(com.hbm.ntm.registry.ModItems.NOTHING.get());
    }

    // Show all valid recipes, including secret pools. Empty tags and sentinels cannot be crafted.
    static boolean hasResolvedItems(GenericMachineRecipe recipe) {
        return recipe.getItemInputs().stream().allMatch(input -> input.displayStacks().stream()
                        .anyMatch(HbmJeiOutputStacks::isRealOutput))
                && recipe.getItemOutputEntries().stream().allMatch(output ->
                        output.displayOptions().stream().noneMatch(option -> option.chance() > 0.0F)
                                || !of(output).isEmpty());
    }

    static boolean hasResolvedItems(ItemProcessingRecipe recipe) {
        return RecipeDisplayStacks.hasResolvedInputs(recipe)
                && recipe.outputs().stream().allMatch(output ->
                        output.displayOptions().stream().noneMatch(option -> option.chance() > 0.0F)
                                || !of(output).isEmpty());
    }

    static List<ItemStack> of(HbmItemOutput output) {
        return output.displayOptions().stream().filter(option -> option.chance() > 0.0F).map(option -> {
            ItemStack stack = option.stack().copy();
            if (option.chance() < 1.0F && !stack.isEmpty()) {
                HbmItemStackUtil.addTooltipToStack(stack, ChatFormatting.RED
                        + String.format(Locale.ROOT, "%.1f%%", option.chance() * 100.0F));
            }
            return stack;
        }).filter(HbmJeiOutputStacks::isRealOutput).toList();
    }
}
