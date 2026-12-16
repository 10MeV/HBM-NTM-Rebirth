package com.hbm.ntm.menu;

import com.hbm.ntm.network.HbmTypedMenuActionReceiver;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.crafting.Recipe;
import org.jetbrains.annotations.Nullable;

/** A JEI request names an input or recipe. Only the open server menu chooses stacks and slots. */
public interface RecipeTransferMenu extends HbmTypedMenuActionReceiver {
    enum Result { READY, UNAVAILABLE, OCCUPIED, MISSING }

    ResourceLocation transferAction();

    Result fillRecipe(Player player, CompoundTag request, boolean commit);

    default boolean hasTransferKey(CompoundTag request) {
        return request.contains("Recipe", Tag.TAG_STRING);
    }

    @Override
    default boolean canReceiveTypedMenuAction(ServerPlayer player, ResourceLocation action, int id, CompoundTag data) {
        return transferAction().equals(action) && player.containerMenu == this && !player.isSpectator()
                && id == player.containerMenu.containerId && player.containerMenu.stillValid(player)
                && hasTransferKey(data);
    }

    @Override
    default void handleTypedMenuAction(ServerPlayer player, ResourceLocation action, int id, CompoundTag data) {
        if (canReceiveTypedMenuAction(player, action, id, data)) fillRecipe(player, data, true);
    }

    static CompoundTag request(Recipe<?> recipe) {
        return request(recipe.getId());
    }

    static CompoundTag request(ResourceLocation id) {
        var data = new CompoundTag();
        data.putString("Recipe", id.toString());
        return data;
    }

    @Nullable
    static Recipe<?> currentRecipe(Player player, CompoundTag data) {
        if (!data.contains("Recipe", Tag.TAG_STRING)) return null;
        var key = ResourceLocation.tryParse(data.getString("Recipe"));
        return key == null ? null : player.level().getRecipeManager().byKey(key).orElse(null);
    }
}
