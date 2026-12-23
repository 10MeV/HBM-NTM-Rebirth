package com.hbm.ntm.compat.jei;

import com.hbm.ntm.recipe.RecipeDisplayStacks;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.ingredient.ICraftingGridHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.extensions.vanilla.crafting.ICraftingCategoryExtension;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.ShapedRecipe;

/** Isolates JEI tooltips and renderers from vanilla recipes' shared result and ingredient stacks. */
final class HbmCraftingCategoryExtension implements ICraftingCategoryExtension {
    private final CraftingRecipe recipe;

    HbmCraftingCategoryExtension(CraftingRecipe recipe) {
        this.recipe = recipe;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, ICraftingGridHelper grid, IFocusGroup focuses) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        grid.createAndSetOutputs(builder, List.of(RecipeDisplayStacks.result(recipe, level.registryAccess())));
        grid.createAndSetInputs(builder, RecipeDisplayStacks.inputs(recipe), getWidth(), getHeight());
    }

    @Override
    public ResourceLocation getRegistryName() { return recipe.getId(); }

    @Override
    public int getWidth() { return recipe instanceof ShapedRecipe shaped ? shaped.getWidth() : 0; }

    @Override
    public int getHeight() { return recipe instanceof ShapedRecipe shaped ? shaped.getHeight() : 0; }
}
