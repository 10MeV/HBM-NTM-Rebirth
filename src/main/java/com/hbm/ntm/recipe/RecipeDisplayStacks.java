package com.hbm.ntm.recipe;

import java.util.Arrays;
import java.util.List;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;

/** Display consumers may initialize item NBT; never lend them recipe-owned stacks. */
public final class RecipeDisplayStacks {
    private RecipeDisplayStacks() { }

    public static ItemStack result(Recipe<?> recipe, RegistryAccess access) {
        return recipe.getResultItem(access).copy();
    }

    public static List<List<ItemStack>> inputs(Recipe<?> recipe) {
        return recipe.getIngredients().stream()
                .map(ingredient -> Arrays.stream(ingredient.getItems()).map(ItemStack::copy).toList())
                .toList();
    }

    /** Every declared item slot needs a real member; fluid-only recipes declare no item slots. */
    public static boolean hasResolvedInputs(Recipe<?> recipe) {
        return recipe.getIngredients().stream().allMatch(ingredient ->
                HbmIngredient.of(ingredient, 1).hasDisplayStacks());
    }
}
