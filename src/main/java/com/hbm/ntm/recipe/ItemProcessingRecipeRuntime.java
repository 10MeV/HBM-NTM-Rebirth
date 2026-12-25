package com.hbm.ntm.recipe;

import com.hbm.ntm.fluid.FluidType;
import java.util.Comparator;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public final class ItemProcessingRecipeRuntime {
    private static final Comparator<ItemProcessingRecipe> ORDER =
            Comparator.comparingInt(ItemProcessingRecipe::sourceOrder)
                    .thenComparing(recipe -> recipe.getId().toString());

    private static final Comparator<ItemProcessingRecipe> MATCH_ORDER =
            Comparator.comparingInt(ItemProcessingRecipeRuntime::matchPriority).thenComparing(ORDER);
    private static final RecipeSnapshot<java.util.Map<ItemProcessingRecipe.Machine, List<ItemProcessingRecipe>>> RECIPES =
            new RecipeSnapshot<>(manager -> new java.util.concurrent.ConcurrentHashMap<>());
    private static final java.util.Map<ItemProcessingRecipe.Machine, StackRecipeCache<List<ItemProcessingRecipe>>> MATCHES =
            new java.util.EnumMap<>(ItemProcessingRecipe.Machine.class);

    static {
        for (var machine : ItemProcessingRecipe.Machine.values()) {
            // Capacity, fluid and random output belong to the current operation, not the input lookup.
            MATCHES.put(machine, new StackRecipeCache<>(machine::type, (level, stack) -> recipes(level, machine).stream()
                    .filter(recipe -> recipe.getClass() != ItemProcessingRecipe.class || recipe.matches(stack))
                    .sorted(MATCH_ORDER).toList()));
        }
    }

    public static List<ItemProcessingRecipe> recipes(Level level, ItemProcessingRecipe.Machine machine) {
        var manager = level.getRecipeManager();
        return RECIPES.get(manager).computeIfAbsent(machine, key -> manager.getAllRecipesFor(key.type()).stream()
                .filter(recipe -> recipe.machine() == key).sorted(ORDER).toList());
    }

    @Nullable
    public static ItemProcessingRecipe find(Level level, ItemProcessingRecipe.Machine machine, ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        for (var recipe : MATCHES.get(machine).get(level, stack)) {
            if (recipe.getClass() == ItemProcessingRecipe.class || recipe.matches(stack)) return recipe;
        }
        return null;
    }

    @Nullable
    public static ItemProcessingRecipe find(Level level, ItemProcessingRecipe.Machine machine, ItemStack stack,
            FluidType fluidType) {
        if (stack.isEmpty()) {
            return null;
        }
        for (var recipe : MATCHES.get(machine).get(level, stack)) {
            if (matchesFluid(recipe, stack, fluidType)) return recipe;
        }
        return null;
    }

    /** Match a batch that fits the production slot or the amount supplied by a miner. */
    @Nullable
    public static ItemProcessingRecipe findForSlot(Level level, ItemProcessingRecipe.Machine machine,
            ItemStack stack, @Nullable FluidType fluidType, int capacity) {
        if (stack.isEmpty()) return null;
        for (var recipe : MATCHES.get(machine).get(level, stack)) {
            if (recipe.input().count() > capacity) continue;
            if (fluidType == null) {
                if (recipe.getClass() == ItemProcessingRecipe.class || recipe.matches(stack)) return recipe;
            } else if (recipe.fluidInput().isPresent() && matchesFluid(recipe, stack, fluidType)) {
                return recipe;
            }
        }
        return null;
    }

    private static boolean matchesFluid(ItemProcessingRecipe recipe, ItemStack input, FluidType fluid) {
        // The base item predicate already passed. Extensions own their combined predicate.
        if (recipe.getClass() != ItemProcessingRecipe.class) return recipe.matches(input, fluid);
        return recipe.fluidInput().isEmpty() || recipe.fluidInput().get().type() == fluid;
    }

    public static int inputAmount(Level level, ItemProcessingRecipe.Machine machine, ItemStack stack) {
        ItemProcessingRecipe recipe = find(level, machine, stack);
        return recipe == null ? 0 : Math.max(1, recipe.input().count());
    }

    private static int matchPriority(ItemProcessingRecipe recipe) {
        HbmIngredient input = recipe.input();
        if (input.legacyWildcard()) {
            return 2;
        }
        if (input.legacyOreName() != null || input.isTagIngredient()) {
            return 1;
        }
        return 0;
    }

    private ItemProcessingRecipeRuntime() {
    }
}
