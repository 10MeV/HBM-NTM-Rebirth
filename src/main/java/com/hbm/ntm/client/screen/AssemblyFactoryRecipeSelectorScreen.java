package com.hbm.ntm.client.screen;

import com.hbm.ntm.blockentity.AssemblyFactoryBlockEntity;
import com.hbm.ntm.network.ModMessages;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.recipe.GenericMachineRecipeSelector;
import net.minecraft.network.chat.Component;

public class AssemblyFactoryRecipeSelectorScreen extends GenericMachineRecipeSelectorScreen {
    protected AssemblyFactoryRecipeSelectorScreen(AssemblyFactoryScreen previousScreen, int module) {
        super(Component.translatable("container.machineAssemblyFactory"), previousScreen,
                previousScreen.getMenu().getBlockEntity().getSelectedRecipeName(module),
                GenericMachineRecipeSelector.recipes(
                previousScreen.getMenu().getBlockEntity().getLevel(),
                GenericMachineRecipe.Machine.ASSEMBLY_MACHINE,
                previousScreen.getMenu().getBlockEntity().getItems()
                        .getStackInSlot(AssemblyFactoryBlockEntity.blueprintSlot(module))),
                false, true, selection -> ModMessages.sendTileControl(previousScreen.getMenu().getBlockEntity().getBlockPos(),
                AssemblyFactoryBlockEntity.recipeSelectionTag(module, selection)));
    }
}
