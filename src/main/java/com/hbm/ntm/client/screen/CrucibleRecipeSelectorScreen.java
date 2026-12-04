package com.hbm.ntm.client.screen;

import com.hbm.ntm.blockentity.CrucibleBlockEntity;
import com.hbm.ntm.network.ModMessages;
import com.hbm.ntm.recipe.CrucibleRecipeRuntime;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import java.util.List;

public class CrucibleRecipeSelectorScreen extends LegacyRecipeSelectorScreen<CrucibleRecipeRuntime.Recipe> {
    private final CrucibleScreen previousScreen;

    protected CrucibleRecipeSelectorScreen(CrucibleScreen previousScreen) {
        super(Component.translatable("container.machineCrucible"), previousScreen,
                previousScreen.getMenu().getBlockEntity().getSelectedRecipeName(),
                CrucibleRecipeRuntime.recipes(previousScreen.getMenu().getBlockEntity().getLevel()),
                CrucibleRecipeRuntime.NULL_RECIPE, true,
                selection -> ModMessages.sendTileControl(previousScreen.getMenu().getBlockEntity().getBlockPos(),
                        CrucibleBlockEntity.recipeSelectionTag(selection)));
        this.previousScreen = previousScreen;
    }

    @Override
    protected String recipeName(CrucibleRecipeRuntime.Recipe recipe) { return recipe.internalName(); }

    @Override
    protected ItemStack recipeIcon(CrucibleRecipeRuntime.Recipe recipe) { return recipe.icon(); }

    @Override
    protected List<Component> recipeTooltip(CrucibleRecipeRuntime.Recipe recipe) {
        return CrucibleRecipeRuntime.displayLines(recipe);
    }

    @Override
    protected boolean matchesSearch(CrucibleRecipeRuntime.Recipe recipe, String filter) {
        return CrucibleRecipeRuntime.matchesSearch(recipe, filter);
    }

    @Override
    protected CrucibleRecipeRuntime.Recipe selectedRecipe() {
        return CrucibleRecipeRuntime.find(previousScreen.getMenu().getBlockEntity().getLevel(), currentSelection());
    }
}
