package com.hbm.ntm.recipe;

import com.hbm.ntm.fluid.FluidType;
import java.util.Comparator;
import java.util.List;
import net.minecraft.world.level.Level;

public final class MixerRecipeRuntime {
    private static final RecipeSnapshot<List<MixerRecipe>> ORDERED_MIXER = RecipeSnapshot.ordered(
            () -> ModRecipes.MIXER.type().get(), Comparator.comparingInt(MixerRecipe::sourceOrder)
                    .thenComparing(recipe -> recipe.getId().toString()));

    private MixerRecipeRuntime() {
    }

    public static List<MixerRecipe> recipesForOutput(Level level, FluidType output) {
        if (level == null || output == null) {
            return List.of();
        }
        return ORDERED_MIXER.get(level.getRecipeManager()).stream()
                .filter(recipe -> recipe.output().type() == output)
                .toList();
    }

    public static MixerRecipe recipeForOutput(Level level, FluidType output, int index) {
        List<MixerRecipe> recipes = recipesForOutput(level, output);
        if (recipes.isEmpty()) {
            return null;
        }
        int selected = Math.floorMod(index, recipes.size());
        return recipes.get(selected);
    }
}
