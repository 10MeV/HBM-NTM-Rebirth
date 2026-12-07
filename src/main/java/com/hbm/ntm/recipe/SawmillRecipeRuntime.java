package com.hbm.ntm.recipe;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

public final class SawmillRecipeRuntime {
    public record Result(SawmillRecipe recipe, ItemStack output) {}

    public static List<SawmillRecipe> recipes(Level level) {
        return level.getRecipeManager().getAllRecipesFor(ModRecipes.SAWMILL.type().get()).stream()
                .sorted(Comparator.comparingInt(SawmillRecipe::sourceOrder).thenComparing(SawmillRecipe::getId)).toList();
    }

    public static Optional<Result> find(Level level, ItemStack input) {
        if (level == null || input.isEmpty()) return Optional.empty();
        for (var recipe : recipes(level)) {
            if (!recipe.input().test(input, true)) continue;
            ItemStack output = output(level, recipe, input);
            if (!output.isEmpty()) return Optional.of(new Result(recipe, output));
        }
        return Optional.empty();
    }

    public static ItemStack output(Level level, SawmillRecipe recipe, ItemStack input) {
        if (recipe.output() != null) return recipe.output().representativeStack();
        var crafting = new TransientCraftingContainer(new OneSlotMenu(), 1, 1);
        crafting.setItem(0, input.copy());
        // getRecipeFor stops at a matching recipe even when it assembles EMPTY. The source
        // continued to the next current recipe until one actually returned a result.
        for (var candidate : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            if (!candidate.matches(crafting, level)) continue;
            ItemStack assembled = candidate.assemble(crafting, level.registryAccess());
            if (assembled.isEmpty()) continue;
            ItemStack result = assembled.copy();
            result.setCount(Math.toIntExact((long) result.getCount() * recipe.craftingNumerator() / recipe.craftingDenominator()));
            return result;
        }
        return ItemStack.EMPTY;
    }

    private static final class OneSlotMenu extends AbstractContainerMenu {
        private OneSlotMenu() { super(null, -1); }
        @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
        @Override public boolean stillValid(Player player) { return false; }
    }

    private SawmillRecipeRuntime() {}
}
