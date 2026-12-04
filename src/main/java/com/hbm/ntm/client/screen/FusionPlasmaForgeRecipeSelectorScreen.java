package com.hbm.ntm.client.screen;

import com.hbm.ntm.blockentity.FusionPlasmaForgeBlockEntity;
import com.hbm.ntm.network.ModMessages;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.recipe.GenericMachineRecipeSelector;
import net.minecraft.network.chat.Component;

public class FusionPlasmaForgeRecipeSelectorScreen extends GenericMachineRecipeSelectorScreen {
    protected FusionPlasmaForgeRecipeSelectorScreen(FusionPlasmaForgeScreen previousScreen) {
        super(Component.translatable("container.machinePlasmaForge"), previousScreen,
                previousScreen.getMenu().getBlockEntity().getSelectedRecipeName(),
                GenericMachineRecipeSelector.recipes(previousScreen.getMenu().getBlockEntity().getLevel(),
                GenericMachineRecipe.Machine.PLASMA_FORGE,
                previousScreen.getMenu().getBlockEntity().getItems().getStackInSlot(FusionPlasmaForgeBlockEntity.SLOT_BLUEPRINT)),
                false, false, selection -> ModMessages.sendTileControl(previousScreen.getMenu().getBlockEntity().getBlockPos(),
                FusionPlasmaForgeBlockEntity.recipeSelectionTag(selection)));
    }
}
