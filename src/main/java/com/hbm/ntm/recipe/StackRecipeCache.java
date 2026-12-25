package com.hbm.ntm.recipe;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.crafting.CompoundIngredient;
import net.minecraftforge.common.crafting.PartialNBTIngredient;
import net.minecraftforge.common.crafting.StrictNBTIngredient;

/** Bounded per-level lookups, including misses. Values are private prototypes, never inventory stacks. */
public final class StackRecipeCache<T> {
    private static final RecipeSnapshot<List<SmeltingRecipe>> SMELTING_RECIPES =
            new RecipeSnapshot<>(manager -> manager.getAllRecipesFor(RecipeType.SMELTING));
    private static final StackRecipeCache<SmeltingPlan> SMELTING = new StackRecipeCache<>(false, StackRecipeCache::plan);
    private static final StackRecipeCache<SmeltingPlan> SINGLE_SMELTING = new StackRecipeCache<>(true, StackRecipeCache::plan);

    public static Optional<SmeltingRecipe> smelting(Level level, ItemStack stack) {
        return SMELTING.get(level, stack).resolve(level, stack, false);
    }

    public static Optional<SmeltingRecipe> singleSmelting(Level level, ItemStack stack) {
        return SINGLE_SMELTING.get(level, stack).resolve(level, stack, true);
    }

    private static SmeltingPlan plan(Level level, ItemStack stack) {
        List<SmeltingRecipe> dynamic = new ArrayList<>();
        var container = new SimpleContainer(stack);
        for (var recipe : SMELTING_RECIPES.get(level.getRecipeManager())) {
            if (!isInputOnly(recipe)) dynamic.add(recipe);
            else if (recipe.matches(container, level)) return new SmeltingPlan(List.copyOf(dynamic), Optional.of(recipe));
        }
        return new SmeltingPlan(List.copyOf(dynamic), Optional.empty());
    }

    private record SmeltingPlan(List<SmeltingRecipe> dynamic, Optional<SmeltingRecipe> fallback) {
        Optional<SmeltingRecipe> resolve(Level level, ItemStack stack, boolean single) {
            if (dynamic.isEmpty()) return fallback;
            var container = new SimpleContainer(single ? stack.copyWithCount(1) : stack);
            for (var recipe : dynamic) if (recipe.matches(container, level)) return Optional.of(recipe);
            return fallback;
        }
    }

    // Vanilla map extending reads saved map data. Unknown recipes and ingredients can also
    // depend on world state, so only memoize known input-based implementations.
    public static boolean isInputOnly(Recipe<?> recipe) {
        if (recipe instanceof net.minecraft.world.item.crafting.MapExtendingRecipe || !known(recipe)) return false;
        for (var ingredient : recipe.getIngredients()) if (!knownIngredient(ingredient)) return false;
        return true;
    }

    private static boolean knownIngredient(Ingredient ingredient) {
        if (ingredient.getClass() == CompoundIngredient.class) {
            for (var child : ((CompoundIngredient) ingredient).getChildren()) {
                if (!knownIngredient(child)) return false;
            }
            return true;
        }
        return known(ingredient) || ingredient.getClass() == StrictNBTIngredient.class
                || ingredient.getClass() == PartialNBTIngredient.class;
    }

    private static boolean known(Object implementation) {
        String name = implementation.getClass().getPackageName();
        return name.equals("net.minecraft.world.item.crafting") || name.equals("com.hbm.ntm.recipe");
    }

    private final Cache<Level, Entries<T>> levels = CacheBuilder.newBuilder().weakKeys().build();
    private final boolean single;
    private final BiFunction<Level, ItemStack, T> lookup;

    private final RecipeSnapshot<Boolean> cacheable;

    /** If an extension supplies a dynamic predicate, keep evaluating this family against live inputs. */
    public <R extends Recipe<Container>> StackRecipeCache(Supplier<RecipeType<R>> type,
            BiFunction<Level, ItemStack, T> lookup) {
        this.single = false;
        this.lookup = lookup;
        this.cacheable = new RecipeSnapshot<>(manager -> manager.getAllRecipesFor(type.get()).stream()
                .allMatch(StackRecipeCache::isInputOnly));
    }

    StackRecipeCache(boolean single, BiFunction<Level, ItemStack, T> lookup) {
        this.cacheable = null;
        this.single = single;
        this.lookup = lookup;
    }

    public T get(Level level, ItemStack input) {
        if (cacheable != null && !cacheable.get(level.getRecipeManager())) return lookup.apply(level, input);
        Entries<T> entries = levels.getIfPresent(level);
        if (entries == null) {
            entries = new Entries<>();
            levels.put(level, entries);
        }
        Object table = level.getRecipeManager().recipes;
        long revision = RecipeIngredientSync.matchRevision();
        int count = single ? 1 : input.getCount();
        synchronized (entries) {
            if (entries.table != table || entries.revision != revision) {
                entries.clear();
                entries.table = table;
                entries.revision = revision;
            }
            T hit = entries.get(new Key(input, count));
            if (hit != null) return hit;
        }
        // Stack counts and NBT can change in place. Never store the incoming reference.
        ItemStack snapshot = input.copyWithCount(count);
        T value = lookup.apply(level, snapshot);
        synchronized (entries) {
            if (entries.table == table && entries.revision == revision) {
                entries.put(new Key(snapshot, count), value);
            }
        }
        return value;
    }

    private record Key(ItemStack stack, int count) {
        @Override public int hashCode() {
            return 31 * (31 * stack.getItem().hashCode() + count) + Objects.hashCode(stack.getTag());
        }

        @Override public boolean equals(Object other) {
            return other instanceof Key key && count == key.count && ItemStack.isSameItemSameTags(stack, key.stack);
        }
    }

    private static final class Entries<T> extends LinkedHashMap<Key, T> {
        private Object table;
        private long revision;

        private Entries() {
            super(16, 0.75F, true);
        }

        @Override protected boolean removeEldestEntry(Map.Entry<Key, T> eldest) {
            return size() > 256;
        }
    }
}
