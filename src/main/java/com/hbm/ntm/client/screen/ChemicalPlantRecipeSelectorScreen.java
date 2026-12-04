package com.hbm.ntm.client.screen;

import com.hbm.ntm.blockentity.ChemicalPlantBlockEntity;
import com.hbm.ntm.network.ModMessages;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.recipe.GenericMachineRecipeSelector;
import net.minecraft.network.chat.Component;

public class ChemicalPlantRecipeSelectorScreen extends GenericMachineRecipeSelectorScreen {
    protected ChemicalPlantRecipeSelectorScreen(ChemicalPlantScreen previousScreen) {
        super(Component.translatable("container.machineChemicalPlant"), previousScreen,
                previousScreen.getMenu().getBlockEntity().getSelectedRecipeName(),
                GenericMachineRecipeSelector.recipes(
                previousScreen.getMenu().getBlockEntity().getLevel(),
                GenericMachineRecipe.Machine.CHEMICAL_PLANT,
                previousScreen.getMenu().getBlockEntity().getItems()
                        .getStackInSlot(ChemicalPlantBlockEntity.SLOT_BLUEPRINT)),
                true, true, selection -> ModMessages.sendTileControl(previousScreen.getMenu().getBlockEntity().getBlockPos(),
                ChemicalPlantBlockEntity.recipeSelectionTag(selection)));
    }
}
