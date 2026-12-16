package com.hbm.ntm.menu;

import com.hbm.ntm.block.SemiconductorMachineKind;
import com.hbm.ntm.blockentity.EuvLithographyBlockEntity;
import com.hbm.ntm.network.HbmNetworkActions;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.recipe.HbmIngredient;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/** Counted grower charges and variable lithography inputs. The server resolves the recipe and every slot. */
public interface SemiconductorRecipeTransfer extends RecipeTransferMenu {
    @Override
    default ResourceLocation transferAction() {
        return HbmNetworkActions.SEMICONDUCTOR_TRANSFER;
    }

    @Override
    default Result fillRecipe(Player player, CompoundTag data, boolean commit) {
        if (!(this instanceof AbstractContainerMenu menu)
                || !(RecipeTransferMenu.currentRecipe(player, data) instanceof GenericMachineRecipe recipe))
            return Result.UNAVAILABLE;
        return fill(menu, recipe, player, data.getBoolean("Max"), commit);
    }

    static Result preview(AbstractContainerMenu menu, GenericMachineRecipe recipe, Player player, boolean max) {
        return fill(menu, recipe, player, max, false);
    }

    private static Result fill(AbstractContainerMenu menu, GenericMachineRecipe recipe, Player player,
                               boolean max, boolean commit) {
        if (recipe == null || !recipe.getPools().isEmpty() || player.isSpectator()) return Result.UNAVAILABLE;
        List<HbmIngredient> inputs = recipe.getItemInputs();
        int[] slots;
        if (menu instanceof SemiconductorMachineMenu grower
                && grower.machine().kind() == SemiconductorMachineKind.SILICON_CRYSTAL_GROWER
                && recipe.getMachine() == GenericMachineRecipe.Machine.SILICON_CRYSTAL_GROWER
                && !grower.machine().hasRecipeCycle() && !inputs.isEmpty() && inputs.size() <= 4) {
            return CountedRecipeTransfer.fillGroups(menu, player, max, commit,
                    new CountedRecipeTransfer.Group(0, 4, inputs));
        } else if (menu instanceof EuvLithographyMenu euv && !euv.machine().hasRecipeCycle()
                && recipe.getMachine() == GenericMachineRecipe.Machine.EUV_LITHOGRAPHY
                && euv.machine().hasRequiredLight(recipe) && euv.machine().selectedRecipe() == recipe && inputs.size() == 2) {
            int wafer = EuvLithographyBlockEntity.WAFER_INPUT_SLOT;
            int auxiliary = -1;
            for (int i = wafer + 1; i < EuvLithographyBlockEntity.BATTERY_SLOT; i++) {
                ItemStack stack = menu.getSlot(i).getItem();
                if (stack.isEmpty()) {
                    if (auxiliary < 0) auxiliary = i;
                } else if (inputs.get(1).test(stack, true)) {
                    auxiliary = i;
                    break;
                }
            }
            if (auxiliary < 0) return Result.OCCUPIED;
            slots = new int[] {wafer, auxiliary};
        } else return Result.UNAVAILABLE;

        return CountedRecipeTransfer.fill(menu, inputs, slots, player, max, commit);
    }
}
