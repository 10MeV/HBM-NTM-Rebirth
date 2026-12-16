package com.hbm.ntm.compat.jei;

import com.hbm.ntm.menu.RecipeTransferMenu;
import com.hbm.ntm.network.ModMessages;
import java.util.Optional;
import java.util.function.Function;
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

/** Transfer for counted inputs and independent slots that must never be cleared by JEI. */
record MenuRecipeTransferHandler<C extends AbstractContainerMenu & RecipeTransferMenu, R>(
        Class<C> menuClass, MenuType<C> menuType, RecipeType<R> type,
        IRecipeTransferHandlerHelper helper, Function<R, CompoundTag> request) implements IRecipeTransferHandler<C, R> {
    @Override public Class<C> getContainerClass() { return menuClass; }
    @Override public Optional<MenuType<C>> getMenuType() { return Optional.of(menuType); }
    @Override public RecipeType<R> getRecipeType() { return type; }

    @Override
    public IRecipeTransferError transferRecipe(C menu, R recipe, IRecipeSlotsView view,
                                               Player player, boolean max, boolean transfer) {
        CompoundTag data = request.apply(recipe);
        data.putBoolean("Max", max);
        return switch (menu.fillRecipe(player, data, false)) {
            case UNAVAILABLE -> helper.createInternalError();
            case OCCUPIED -> helper.createUserErrorWithTooltip(
                    Component.translatable("jei.tooltip.error.recipe.transfer.inventory.full"));
            case MISSING -> helper.createUserErrorWithTooltip(
                    Component.translatable("jei.tooltip.error.recipe.transfer.missing"));
            case READY -> {
                if (transfer) ModMessages.sendTypedMenuAction(menu.transferAction(), menu.containerId, data);
                yield null;
            }
        };
    }
}
