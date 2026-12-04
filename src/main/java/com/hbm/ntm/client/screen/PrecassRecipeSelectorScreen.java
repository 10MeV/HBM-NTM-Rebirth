package com.hbm.ntm.client.screen;

import com.hbm.ntm.blockentity.LegacyGenericSelectorMachineBlockEntity;
import com.hbm.ntm.network.ModMessages;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.recipe.GenericMachineRecipeSelector;
import net.minecraft.network.chat.Component;

public class PrecassRecipeSelectorScreen extends GenericMachineRecipeSelectorScreen {
    protected PrecassRecipeSelectorScreen(PrecassScreen previousScreen) {
        super(Component.translatable("container.machinePrecAss"), previousScreen,
                previousScreen.getMenu().getBlockEntity().getSelectedRecipeName(),
                GenericMachineRecipeSelector.recipes(
                previousScreen.getMenu().getBlockEntity().getLevel(),
                GenericMachineRecipe.Machine.PRECASS,
                previousScreen.getMenu().getBlockEntity().getItems().getStackInSlot(1)),
                true, true, selection -> ModMessages.sendTileControl(previousScreen.getMenu().getBlockEntity().getBlockPos(),
                LegacyGenericSelectorMachineBlockEntity.recipeSelectionTag(selection)));
    }
}
