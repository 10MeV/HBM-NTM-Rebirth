package com.hbm.ntm.client.screen;

import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.recipe.GenericMachineRecipeRuntime;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import java.util.List;
import java.util.function.Consumer;

/** Generic recipe adapter preserving each machine's tooltip and highlight policy. */
public abstract class GenericMachineRecipeSelectorScreen extends LegacyRecipeSelectorScreen<GenericMachineRecipe> {
    private final boolean shiftTooltip;

    protected GenericMachineRecipeSelectorScreen(Component title, Screen previousScreen, String selection,
            List<GenericMachineRecipe> recipes, boolean shiftTooltip, boolean highlightHelp,
            Consumer<String> submitSelection) {
        super(title, previousScreen, selection, recipes, GenericMachineRecipeRuntime.NULL_RECIPE,
                highlightHelp, submitSelection);
        this.shiftTooltip = shiftTooltip;
    }

    @Override
    protected String recipeName(GenericMachineRecipe recipe) { return recipe.getInternalName(); }

    @Override
    protected ItemStack recipeIcon(GenericMachineRecipe recipe) { return recipe.getIcon(); }

    @Override
    protected List<Component> recipeTooltip(GenericMachineRecipe recipe) {
        return shiftTooltip ? recipe.getDisplayLines(hasShiftDown()) : recipe.getDisplayLines();
    }

    @Override
    protected boolean matchesSearch(GenericMachineRecipe recipe, String filter) { return recipe.matchesSearch(filter); }
}
