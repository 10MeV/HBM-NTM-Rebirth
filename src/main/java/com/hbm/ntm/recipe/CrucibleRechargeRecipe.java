package com.hbm.ntm.recipe;

import com.google.gson.JsonObject;
import com.hbm.ntm.registry.ModItems;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import org.jetbrains.annotations.Nullable;

/** Ingredient metadata limits charging to spent blades. Keep the player's original sword data. */
public final class CrucibleRechargeRecipe extends ShapelessRecipe {
    private CrucibleRechargeRecipe(ShapelessRecipe base) {
        super(base.getId(), base.getGroup(), base.category(),
                base.getResultItem(RegistryAccess.EMPTY), base.getIngredients());
    }

    @Override
    public ItemStack assemble(CraftingContainer grid, RegistryAccess access) {
        for (int slot = 0; slot < grid.getContainerSize(); slot++) {
            ItemStack input = grid.getItem(slot);
            if (input.is(ModItems.CRUCIBLE.get()) && input.getDamageValue() > 0) {
                ItemStack charged = input.copyWithCount(1);
                charged.setDamageValue(0);
                return charged;
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess access) {
        return super.getResultItem(access).copy();
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.CRUCIBLE_RECHARGE.get();
    }

    public static final class Serializer implements RecipeSerializer<CrucibleRechargeRecipe> {
        @Override
        public CrucibleRechargeRecipe fromJson(ResourceLocation id, JsonObject json) {
            return new CrucibleRechargeRecipe(RecipeSerializer.SHAPELESS_RECIPE.fromJson(id, json));
        }

        @Nullable
        @Override
        public CrucibleRechargeRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) {
            ShapelessRecipe base = RecipeSerializer.SHAPELESS_RECIPE.fromNetwork(id, buffer);
            return base == null ? null : new CrucibleRechargeRecipe(base);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buffer, CrucibleRechargeRecipe recipe) {
            RecipeSerializer.SHAPELESS_RECIPE.toNetwork(buffer, recipe);
        }
    }
}
