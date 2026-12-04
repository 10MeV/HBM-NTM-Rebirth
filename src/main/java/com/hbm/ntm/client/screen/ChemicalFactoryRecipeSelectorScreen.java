package com.hbm.ntm.client.screen;

import com.hbm.ntm.blockentity.ChemicalFactoryBlockEntity;
import com.hbm.ntm.network.ModMessages;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.recipe.GenericMachineRecipeSelector;
import net.minecraft.network.chat.Component;

public class ChemicalFactoryRecipeSelectorScreen extends GenericMachineRecipeSelectorScreen {
    protected ChemicalFactoryRecipeSelectorScreen(ChemicalFactoryScreen previousScreen, int module) {
        super(Component.translatable("container.machineChemicalFactory"), previousScreen,
                previousScreen.getMenu().getBlockEntity().getSelectedRecipeName(module),
                GenericMachineRecipeSelector.recipes(
                previousScreen.getMenu().getBlockEntity().getLevel(),
                GenericMachineRecipe.Machine.CHEMICAL_PLANT,
                previousScreen.getMenu().getBlockEntity().getItems()
                        .getStackInSlot(ChemicalFactoryBlockEntity.blueprintSlot(module))),
                false, true, selection -> ModMessages.sendTileControl(previousScreen.getMenu().getBlockEntity().getBlockPos(),
                ChemicalFactoryBlockEntity.recipeSelectionTag(module, selection)));
    }
}
