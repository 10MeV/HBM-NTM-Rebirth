package com.hbm.ntm.recipe;

import net.minecraftforge.common.crafting.conditions.ICondition;
import org.jetbrains.annotations.Nullable;

import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import com.hbm.items.machine.ItemZirnoxRod;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/** One exact input item, independent of its changing lifetime tag, and one guaranteed replacement. */
public record ZirnoxRecipe(ResourceLocation id, Item input, HbmItemOutput output) implements Recipe<Container> {
    public ZirnoxRecipe {
        if (!(input instanceof ItemZirnoxRod) && input != ModItems.METEORITE_SWORD_BRED.get()) {
            throw new JsonSyntaxException("Invalid Zirnox input in " + id);
        }
        if (output.oneOf() || output.entries().size() != 1 || output.entries().get(0).chance() != 1.0F
                || output.representativeStack().getCount() != 1) {
            throw new JsonSyntaxException("Zirnox recipe " + id + " requires one guaranteed output");
        }
    }

    @Override
    public boolean matches(Container container, Level level) {
        return container.getContainerSize() == 1 && container.getItem(0).is(input);
    }

    @Override
    public ItemStack assemble(Container container, RegistryAccess registries) {
        return output.representativeStack();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width > 0 && height > 0;
    }

    @Override
    public ItemStack getResultItem(RegistryAccess registries) {
        return output.representativeStack();
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        return NonNullList.of(Ingredient.EMPTY, Ingredient.of(input));
    }

    @Override
    public ItemStack getToastSymbol() {
        return new ItemStack(ModBlocks.REACTOR_ZIRNOX.get());
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.ZIRNOX.serializer().get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipes.ZIRNOX.type().get();
    }

    public static class Serializer implements RecipeSerializer<ZirnoxRecipe> {
        @Override
        public ZirnoxRecipe fromJson(ResourceLocation id, JsonObject json) {
            return fromJson(id, json, null);
        }

        @Override
        public ZirnoxRecipe fromJson(ResourceLocation id, JsonObject json, @Nullable ICondition.IContext context) {
            return new ZirnoxRecipe(id, GsonHelper.getAsItem(json, "input"),
                    HbmItemOutput.fromJson(GsonHelper.getAsJsonObject(json, "output"), context));
        }

        @Override
        public ZirnoxRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) {
            return new ZirnoxRecipe(id, buffer.readById(BuiltInRegistries.ITEM), HbmItemOutput.fromNetwork(buffer));
        }

        @Override
        public void toNetwork(FriendlyByteBuf buffer, ZirnoxRecipe recipe) {
            buffer.writeId(BuiltInRegistries.ITEM, recipe.input());
            recipe.output().toNetwork(buffer);
        }
    }
}
