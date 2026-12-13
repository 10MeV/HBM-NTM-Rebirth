package com.hbm.ntm.compat.jei;

import com.hbm.ntm.menu.SemiconductorRecipeTransfer;
import com.hbm.ntm.network.HbmNetworkActions;
import com.hbm.ntm.network.ModMessages;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import java.util.Optional;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;

/** JEI's one-item-per-slot transfer cannot express these counted or interchangeable inputs. */
record SemiconductorRecipeTransferHandler<C extends AbstractContainerMenu & SemiconductorRecipeTransfer>(
        Class<C> menuClass, MenuType<C> menuType, RecipeType<GenericMachineRecipe> type,
        IRecipeTransferHandlerHelper helper) implements IRecipeTransferHandler<C, GenericMachineRecipe> {
    @Override public Class<C> getContainerClass() { return menuClass; }
    @Override public Optional<MenuType<C>> getMenuType() { return Optional.of(menuType); }
    @Override public RecipeType<GenericMachineRecipe> getRecipeType() { return type; }

    @Override
    public IRecipeTransferError transferRecipe(C menu, GenericMachineRecipe recipe, IRecipeSlotsView view,
                                               Player player, boolean max, boolean transfer) {
        return switch (SemiconductorRecipeTransfer.preview(menu, recipe, player, max)) {
            case UNAVAILABLE -> helper.createInternalError();
            case OCCUPIED -> helper.createUserErrorWithTooltip(
                    Component.translatable("jei.tooltip.error.recipe.transfer.inventory.full"));
            case MISSING -> helper.createUserErrorWithTooltip(
                    Component.translatable("jei.tooltip.error.recipe.transfer.missing"));
            case READY -> {
                if (transfer) {
                    CompoundTag data = new CompoundTag();
                    data.putString("Recipe", recipe.getId().toString());
                    data.putBoolean("Max", max);
                    ModMessages.sendTypedMenuAction(HbmNetworkActions.SEMICONDUCTOR_TRANSFER, menu.containerId, data);
                }
                yield null;
            }
        };
    }
}
