package com.hbm.ntm.recipe;

import java.util.Comparator;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;

public final class ParticleAcceleratorRecipeRegistry {
    private static final Comparator<ParticleAcceleratorRecipe> RECIPE_ORDER = Comparator
            .comparingInt(ParticleAcceleratorRecipe::sourceOrder)
            .thenComparing(recipe -> recipe.getId().toString());

    private static final RecipeSnapshot<List<ParticleAcceleratorRecipe>> ORDERED_PARTICLE_ACCELERATOR = RecipeSnapshot.ordered(
            () -> ModRecipes.PARTICLE_ACCELERATOR.type().get(), RECIPE_ORDER);

    private ParticleAcceleratorRecipeRegistry() {
    }

    public static List<Recipe> recipes() {
        return recipes((RecipeManager) null);
    }

    public static List<Recipe> recipes(@Nullable Level level) {
        return recipes(level == null ? null : level.getRecipeManager());
    }

    public static List<Recipe> recipes(@Nullable RecipeManager recipeManager) {
        var manager = currentManager(recipeManager);
        if (manager == null) return List.of();
        return ORDERED_PARTICLE_ACCELERATOR.get(manager).stream()
                .map(Recipe::fromDatapack)
                .toList();
    }

    @Nullable
    private static RecipeManager currentManager(@Nullable RecipeManager manager) {
        if (manager != null) return manager;
        var server = ServerLifecycleHooks.getCurrentServer();
        return server == null ? null : server.getRecipeManager();
    }

    @Nullable
    public static Recipe getOutput(@Nullable Level level, ItemStack input1, ItemStack input2) {
        var manager = currentManager(level == null ? null : level.getRecipeManager());
        if (manager == null) return null;
        // Test ingredients in priority order so an early hit skips the remaining predicates.
        // Read the live manager on every lookup and copy only the winner.
        return ORDERED_PARTICLE_ACCELERATOR.get(manager).stream()
                .filter(recipe -> recipe.matches(input1, input2))
                .findFirst()
                .map(Recipe::fromDatapack)
                .orElse(null);
    }

    @Nullable
    public static Recipe getOutput(ItemStack input1, ItemStack input2) {
        return getOutput(null, input1, input2);
    }

    public record Recipe(HbmIngredient input1, HbmIngredient input2, int momentum, ItemStack output1,
                         ItemStack output2, int sourceOrder, ResourceLocation id) {
        public Recipe {
            if (input1 == null || input2 == null) {
                throw new IllegalArgumentException("Particle accelerator display recipe requires two inputs");
            }
            output1 = output1 == null ? ItemStack.EMPTY : output1.copy();
            if (output1.isEmpty()) {
                throw new IllegalArgumentException("Particle accelerator display recipe requires a primary output");
            }
            output2 = output2 == null ? ItemStack.EMPTY : output2.copy();
            momentum = Math.max(0, momentum);
        }

        public static Recipe fromDatapack(ParticleAcceleratorRecipe recipe) {
            return new Recipe(recipe.input1(), recipe.input2(), recipe.momentum(), recipe.output1(),
                    recipe.output2(), recipe.sourceOrder(), recipe.getId());
        }

        public boolean matches(ItemStack first, ItemStack second) {
            return matchesOrdered(first, second) || matchesOrdered(second, first);
        }

        private boolean matchesOrdered(ItemStack first, ItemStack second) {
            return first != null && second != null && !first.isEmpty() && !second.isEmpty()
                    && input1.test(first, true) && input2.test(second, true);
        }

        public ItemStack output1Stack() {
            return output1.copy();
        }

        public ItemStack output2Stack() {
            return output2.copy();
        }
    }
}
