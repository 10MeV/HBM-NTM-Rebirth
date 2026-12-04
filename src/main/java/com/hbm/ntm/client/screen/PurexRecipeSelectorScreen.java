package com.hbm.ntm.client.screen;

import com.hbm.ntm.blockentity.LegacyGenericSelectorMachineBlockEntity;
import com.hbm.ntm.network.ModMessages;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.recipe.GenericMachineRecipeSelector;
import net.minecraft.network.chat.Component;

public class PurexRecipeSelectorScreen extends GenericMachineRecipeSelectorScreen {
    protected PurexRecipeSelectorScreen(PurexScreen previousScreen) {
        super(Component.translatable("container.machinePUREX"), previousScreen,
                previousScreen.getMenu().getBlockEntity().getSelectedRecipeName(),
                GenericMachineRecipeSelector.recipes(
                previousScreen.getMenu().getBlockEntity().getLevel(),
                GenericMachineRecipe.Machine.PUREX,
                previousScreen.getMenu().getBlockEntity().getItems().getStackInSlot(1)),
                true, true, selection -> ModMessages.sendTileControl(previousScreen.getMenu().getBlockEntity().getBlockPos(),
                LegacyGenericSelectorMachineBlockEntity.recipeSelectionTag(selection)));
    }
}
