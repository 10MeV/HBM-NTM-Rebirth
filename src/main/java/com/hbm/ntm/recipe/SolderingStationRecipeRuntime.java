package com.hbm.ntm.recipe;

import java.util.Comparator;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class SolderingStationRecipeRuntime {
    private static final RecipeSnapshot<List<SolderingStationRecipe>> ORDERED_SOLDERING_STATION = RecipeSnapshot.ordered(
            () -> ModRecipes.SOLDERING_STATION.type().get(), Comparator.comparingInt(SolderingStationRecipe::sourceOrder)
                    .thenComparing(recipe -> recipe.getId().toString()));

    private SolderingStationRecipeRuntime() {
    }

    public static SolderingStationRecipe find(Level level, ItemStack[] toppings, ItemStack[] pcb, ItemStack solder) {
        if (level == null) {
            return null;
        }
        return recipes(level).stream()
                .filter(recipe -> recipe.matches(toppings, pcb, solder))
                .findFirst()
                .orElse(null);
    }

    public static boolean matchesGroup(ItemStack[] stacks, List<HbmIngredient> ingredients) {
        List<HbmIngredient> safeIngredients = ingredients == null ? List.of() : ingredients;
        ItemStack[] safeStacks = stacks == null ? new ItemStack[0] : stacks;
        return HbmIngredient.matchesUnordered(safeIngredients, safeStacks);
    }

    public static boolean isTopping(Level level, ItemStack stack) {
        return !stack.isEmpty() && recipes(level).stream()
                .flatMap(recipe -> recipe.toppings().stream())
                .anyMatch(input -> input.canAccumulateInSlot(stack));
    }

    public static boolean isPcb(Level level, ItemStack stack) {
        return !stack.isEmpty() && recipes(level).stream()
                .flatMap(recipe -> recipe.pcb().stream())
                .anyMatch(input -> input.canAccumulateInSlot(stack));
    }

    public static boolean isSolder(Level level, ItemStack stack) {
        return !stack.isEmpty() && recipes(level).stream()
                .flatMap(recipe -> recipe.solder().stream())
                .anyMatch(input -> input.canAccumulateInSlot(stack));
    }

    public static List<SolderingStationRecipe> recipes(Level level) {
        if (level == null) {
            return List.of();
        }
        return ORDERED_SOLDERING_STATION.get(level.getRecipeManager());
    }
}
