package com.hbm.ntm.recipe;

import com.hbm.items.machine.ItemZirnoxRod;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;

public final class ZirnoxFuelRuntime {
    private static final RecipeSnapshot<Map<Item, ZirnoxRecipe>> INDEX = new RecipeSnapshot<>(ZirnoxFuelRuntime::index);

    private ZirnoxFuelRuntime() {
    }

    public static boolean isRod(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof ItemZirnoxRod;
    }

    public static boolean isFuelRod(ItemStack stack) {
        return stack.getItem() instanceof ItemZirnoxRod rod && !rod.breeding();
    }

    /** A manager can replace its recipes twice in the same tick, even under the same IDs. */
    public static Map<Item, ZirnoxRecipe> recipes(RecipeManager manager) {
        return INDEX.get(manager);
    }

    private static Map<Item, ZirnoxRecipe> index(RecipeManager manager) {
        List<ZirnoxRecipe> recipes = manager.getAllRecipesFor(ModRecipes.ZIRNOX.type().get());
        Map<Item, ZirnoxRecipe> byInput = new IdentityHashMap<>(recipes.size());
        for (ZirnoxRecipe recipe : recipes) {
            byInput.merge(recipe.input(), recipe,
                    (a, b) -> a.id().compareTo(b.id()) <= 0 ? a : b);
        }
        return Collections.unmodifiableMap(byInput);
    }

    public static List<DisplayRod> displayRods(RecipeManager manager) {
        // The legacy fuel list excludes the separate immediate irradiation action.
        return recipes(manager).values().stream()
                .filter(recipe -> recipe.input() instanceof ItemZirnoxRod)
                .sorted(Comparator.comparingInt(recipe -> ((ItemZirnoxRod) recipe.input()).legacyType().ordinal()))
                .map(recipe -> {
                    ItemZirnoxRod rod = (ItemZirnoxRod) recipe.input();
                    return new DisplayRod(new ItemStack(rod), recipe.output().representativeStack(),
                            rod.heat(), rod.breeding());
                })
                .toList();
    }

    public record DisplayRod(ItemStack input, ItemStack product, int heat, boolean breeding) {
    }
}
