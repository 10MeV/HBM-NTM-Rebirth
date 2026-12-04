package com.hbm.ntm.client.screen;

import com.hbm.ntm.blockentity.FusionTorusBlockEntity;
import com.hbm.ntm.network.ModMessages;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.recipe.GenericMachineRecipeSelector;
import net.minecraft.network.chat.Component;

public class FusionTorusRecipeSelectorScreen extends GenericMachineRecipeSelectorScreen {
    protected FusionTorusRecipeSelectorScreen(FusionTorusScreen previousScreen) {
        super(Component.translatable("container.fusionTorus"), previousScreen,
                previousScreen.getMenu().getBlockEntity().getSelectedRecipeName(),
                GenericMachineRecipeSelector.recipes(previousScreen.getMenu().getBlockEntity().getLevel(),
                GenericMachineRecipe.Machine.FUSION_REACTOR,
                previousScreen.getMenu().getBlockEntity().getItems().getStackInSlot(FusionTorusBlockEntity.SLOT_BLUEPRINT)),
                false, false, selection -> ModMessages.sendTileControl(previousScreen.getMenu().getBlockEntity().getBlockPos(),
                FusionTorusBlockEntity.recipeSelectionTag(selection)));
    }
}
