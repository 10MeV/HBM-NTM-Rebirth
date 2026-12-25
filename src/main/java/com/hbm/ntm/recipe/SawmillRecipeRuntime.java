package com.hbm.ntm.recipe;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class SawmillRecipeRuntime {
    public record Result(SawmillRecipe recipe, ItemStack output) {}

    private static final StackRecipeCache<List<SawmillRecipe>> INPUTS = new StackRecipeCache<>(
            () -> ModRecipes.SAWMILL.type().get(), (level, stack) -> recipes(level).stream()
                    .filter(recipe -> recipe.input().test(stack, true)).toList());

    public static List<SawmillRecipe> recipes(Level level) {
        return ORDERED_SAWMILL.get(level.getRecipeManager());
    }

    public static Optional<Result> find(Level level, ItemStack input) {
        if (level == null || input.isEmpty()) return Optional.empty();
        for (var recipe : INPUTS.get(level, input)) {
            ItemStack output = output(level, recipe, input);
            if (!output.isEmpty()) return Optional.of(new Result(recipe, output));
        }
        return Optional.empty();
    }

    public static ItemStack output(Level level, SawmillRecipe recipe, ItemStack input) {
        if (recipe.output() != null) return recipe.output().representativeStack();
        ItemStack result = UniformCrafting.result(level, input, 1).copy();
        if (result.isEmpty()) return ItemStack.EMPTY;
        result.setCount(Math.toIntExact((long) result.getCount() * recipe.craftingNumerator() / recipe.craftingDenominator()));
        return result;
    }

    private static final RecipeSnapshot<List<SawmillRecipe>> ORDERED_SAWMILL = RecipeSnapshot.ordered(
            () -> ModRecipes.SAWMILL.type().get(), Comparator.comparingInt(SawmillRecipe::sourceOrder)
                    .thenComparing(SawmillRecipe::getId));

    private SawmillRecipeRuntime() {}
}
