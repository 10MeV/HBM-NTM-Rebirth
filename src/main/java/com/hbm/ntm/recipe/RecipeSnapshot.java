package com.hbm.ntm.recipe;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import net.minecraft.world.Container;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;

/** A derived, read-only view of the current datapack. Never retain the manager in the value. */
public final class RecipeSnapshot<T> {
    // Weak keys use identity. Minecraft replaces this map in both apply and replaceRecipes,
    // even when the manager, IDs and game time are unchanged. Never hash or modify the map.
    private final Cache<Object, T> views = CacheBuilder.newBuilder().weakKeys().maximumSize(4).build();
    private final Function<RecipeManager, T> build;

    public RecipeSnapshot(Function<RecipeManager, T> build) {
        this.build = build;
    }

    public T get(RecipeManager manager) {
        Object table = manager.recipes;
        T cached = views.getIfPresent(table);
        if (cached != null) return cached;
        T result = build.apply(manager);
        views.put(table, result);
        return result;
    }

    public static <C extends Container, R extends Recipe<C>> RecipeSnapshot<List<R>> ordered(
            java.util.function.Supplier<RecipeType<R>> type, Comparator<R> order) {
        return new RecipeSnapshot<>(manager -> manager.getAllRecipesFor(type.get()).stream().sorted(order).toList());
    }
}
