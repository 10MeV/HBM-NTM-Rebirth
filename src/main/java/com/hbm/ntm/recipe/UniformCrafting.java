package com.hbm.ntm.recipe;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/** Single-material grids used by the combinator funnel and sawmill. */
public final class UniformCrafting {
    private record Entry(CraftingRecipe recipe, boolean fixed) {}

    private static final RecipeSnapshot<List<Entry>> RECIPES = new RecipeSnapshot<>(manager ->
            manager.getAllRecipesFor(RecipeType.CRAFTING).stream()
                    // Map extending requires both paper and a filled map.
                    .filter(recipe -> recipe.getClass() != net.minecraft.world.item.crafting.MapExtendingRecipe.class)
                    .map(recipe -> new Entry(recipe, StackRecipeCache.isInputOnly(recipe))).toList());
    private static final StackRecipeCache<Plan> NINE = cache(3);
    private static final StackRecipeCache<Plan> FOUR = cache(2);
    private static final StackRecipeCache<Plan> ONE = cache(1);

    private UniformCrafting() {}

    private static StackRecipeCache<Plan> cache(int size) {
        return new StackRecipeCache<>(size != 1, (level, input) -> {
            CraftingContainer grid = grid(input, size);
            List<CraftingRecipe> dynamic = new ArrayList<>();
            for (Entry entry : RECIPES.get(level.getRecipeManager())) {
                CraftingRecipe recipe = entry.recipe();
                // Unknown predicates can read the world. Preserve their place before the first fixed match.
                if (!entry.fixed()) {
                    dynamic.add(recipe);
                } else if (recipe.matches(grid, level)) {
                    ItemStack result = recipe.assemble(grid, level.registryAccess());
                    // The sawmill skips empty results. The funnel stops at the first matching recipe.
                    if (size != 1 || !result.isEmpty()) return new Plan(List.copyOf(dynamic), result.copy());
                }
            }
            return new Plan(List.copyOf(dynamic), ItemStack.EMPTY);
        });
    }

    /** The result is a read-only prototype. Copy it before insertion or scaling. */
    public static ItemStack result(Level level, ItemStack input, int size) {
        Plan plan = switch (size) {
            case 3 -> NINE.get(level, input);
            case 2 -> FOUR.get(level, input);
            case 1 -> ONE.get(level, input);
            default -> throw new IllegalArgumentException("Unsupported crafting grid size " + size);
        };
        if (!plan.dynamic.isEmpty()) {
            CraftingContainer grid = grid(input, size);
            for (CraftingRecipe recipe : plan.dynamic) {
                if (!recipe.matches(grid, level)) continue;
                ItemStack result = recipe.assemble(grid, level.registryAccess());
                if (size != 1 || !result.isEmpty()) return result;
            }
        }
        return plan.fallback;
    }

    private static CraftingContainer grid(ItemStack input, int size) {
        var grid = new TransientCraftingContainer(new EmptyMenu(), size, size);
        for (int i = 0; i < size * size; i++) grid.setItem(i, size == 1 ? input.copy() : input.copyWithCount(1));
        return grid;
    }

    private record Plan(List<CraftingRecipe> dynamic, ItemStack fallback) {}

    private static final class EmptyMenu extends AbstractContainerMenu {
        private EmptyMenu() { super(null, -1); }
        @Override public boolean stillValid(Player player) { return false; }
        @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
    }
}
