package com.hbm.ntm.client.screen;

import com.hbm.ntm.blockentity.AssemblyMachineBlockEntity;
import com.hbm.ntm.network.ModMessages;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.recipe.GenericMachineRecipeSelector;
import net.minecraft.network.chat.Component;

public class AssemblyRecipeSelectorScreen extends GenericMachineRecipeSelectorScreen {
    protected AssemblyRecipeSelectorScreen(AssemblyMachineScreen previousScreen) {
        super(Component.translatable("container.machineAssemblyMachine"), previousScreen,
                previousScreen.getMenu().getBlockEntity().getSelectedRecipeName(),
                GenericMachineRecipeSelector.recipes(
                previousScreen.getMenu().getBlockEntity().getLevel(),
                GenericMachineRecipe.Machine.ASSEMBLY_MACHINE,
                previousScreen.getMenu().getBlockEntity().getItems()
                        .getStackInSlot(AssemblyMachineBlockEntity.SLOT_BLUEPRINT)),
                false, true, selection -> ModMessages.sendTileControl(previousScreen.getMenu().getBlockEntity().getBlockPos(),
                AssemblyMachineBlockEntity.recipeSelectionTag(selection)));
    }
}
