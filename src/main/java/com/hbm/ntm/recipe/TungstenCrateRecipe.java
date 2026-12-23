package com.hbm.ntm.recipe;

import net.minecraftforge.common.crafting.conditions.ICondition;
import org.jetbrains.annotations.Nullable;

import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import com.hbm.ntm.registry.ModBlocks;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/** Whole-stack laser transformations from TileEntityCrateTungsten.addEnergy. */
public record TungstenCrateRecipe(ResourceLocation id, HbmIngredient input, HbmItemOutput output,
        long minimumEnergy, int minimumDamage, int sourceOrder) implements Recipe<Container> {
    public TungstenCrateRecipe {
        if (input == null || output == null || output.oneOf() || output.entries().size() != 1
                || output.entries().get(0).chance() != 1.0F || output.representativeStack().isEmpty()) {
            throw new IllegalArgumentException("Tungsten crate recipe requires one deterministic output");
        }
        if (minimumEnergy < 0L || minimumDamage < 0) {
            throw new IllegalArgumentException("Tungsten crate energy and damage thresholds must be nonnegative");
        }
    }

    public boolean matchesInput(ItemStack stack) {
        return !stack.isEmpty() && input.test(stack, true) && stack.getDamageValue() >= minimumDamage;
    }

    public boolean accepts(ItemStack stack, long energy) {
        return energy >= minimumEnergy && matchesInput(stack);
    }

    @Override public ResourceLocation getId() { return id; }
    @Override public RecipeSerializer<?> getSerializer() { return ModRecipes.TUNGSTEN_CRATE.serializer().get(); }
    @Override public RecipeType<?> getType() { return ModRecipes.TUNGSTEN_CRATE.type().get(); }
    @Override public boolean matches(Container container, Level level) { return false; }
    @Override public ItemStack assemble(Container container, RegistryAccess access) { return output.representativeStack().copy(); }
    @Override public ItemStack getResultItem(RegistryAccess access) { return output.representativeStack().copy(); }
    @Override public boolean canCraftInDimensions(int width, int height) { return true; }
    @Override public boolean isSpecial() { return true; }
    @Override public ItemStack getToastSymbol() { return new ItemStack(ModBlocks.CRATE_TUNGSTEN.get()); }

    public static final class Serializer implements RecipeSerializer<TungstenCrateRecipe> {
        @Override
        public TungstenCrateRecipe fromJson(ResourceLocation id, JsonObject json) {
            return fromJson(id, json, null);
        }

        @Override
        public TungstenCrateRecipe fromJson(ResourceLocation id, JsonObject json, @Nullable ICondition.IContext context) {
            try {
                return new TungstenCrateRecipe(id, HbmIngredient.fromJson(GsonHelper.getAsJsonObject(json, "input")),
                        HbmItemOutput.fromJson(GsonHelper.getAsJsonObject(json, "output"), context),
                        GsonHelper.getAsLong(json, "minimum_energy", 0L), GsonHelper.getAsInt(json, "minimum_damage", 0),
                        GsonHelper.getAsInt(json, "source_order", Integer.MAX_VALUE));
            } catch (IllegalArgumentException exception) {
                throw new JsonSyntaxException("Invalid tungsten crate recipe " + id, exception);
            }
        }

        @Override
        public TungstenCrateRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) {
            return new TungstenCrateRecipe(id, HbmIngredient.fromNetwork(buffer), HbmItemOutput.fromNetwork(buffer),
                    buffer.readVarLong(), buffer.readVarInt(), buffer.readInt());
        }

        @Override
        public void toNetwork(FriendlyByteBuf buffer, TungstenCrateRecipe recipe) {
            recipe.input.toNetwork(buffer);
            recipe.output.toNetwork(buffer);
            buffer.writeVarLong(recipe.minimumEnergy);
            buffer.writeVarInt(recipe.minimumDamage);
            buffer.writeInt(recipe.sourceOrder);
        }
    }
}
