package com.hbm.ntm.recipe;

import net.minecraftforge.common.crafting.conditions.ICondition;

import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import com.hbm.ntm.registry.ModBlocks;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** Fixed results or the source's current 1x1 crafting result with an integer scale. */
public record SawmillRecipe(ResourceLocation id, HbmIngredient input, @Nullable HbmItemOutput output,
        int craftingNumerator, int craftingDenominator, @Nullable ResourceLocation byproductTable, int sourceOrder)
        implements Recipe<Container> {
    public SawmillRecipe {
        if (input == null || input.count() != 1 || craftingDenominator < 1 || craftingNumerator < 0
                || (output == null) != (craftingNumerator > 0)) {
            throw new IllegalArgumentException("Sawmill needs one input and either a fixed result or positive crafting scale");
        }
        if (output != null && (output.oneOf() || output.entries().size() != 1
                || output.entries().get(0).chance() != 1.0F || output.representativeStack().isEmpty())) {
            throw new IllegalArgumentException("Sawmill main result must be deterministic; use the byproduct loot table for chance");
        }
    }

    @Override public ResourceLocation getId() { return id; }
    @Override public RecipeSerializer<?> getSerializer() { return ModRecipes.SAWMILL.serializer().get(); }
    @Override public RecipeType<?> getType() { return ModRecipes.SAWMILL.type().get(); }
    @Override public boolean matches(Container container, Level level) { return input.test(container.getItem(0), true); }
    @Override public ItemStack assemble(Container container, RegistryAccess access) { return getResultItem(access); }
    @Override public ItemStack getResultItem(RegistryAccess access) { return output == null ? ItemStack.EMPTY : output.representativeStack(); }
    @Override public NonNullList<Ingredient> getIngredients() { return NonNullList.of(Ingredient.EMPTY, input.ingredient()); }
    @Override public boolean canCraftInDimensions(int width, int height) { return true; }
    @Override public boolean isSpecial() { return true; }
    @Override public ItemStack getToastSymbol() { return new ItemStack(ModBlocks.MACHINE_SAWMILL.get()); }

    public static final class Serializer implements RecipeSerializer<SawmillRecipe> {
        @Override
        public SawmillRecipe fromJson(ResourceLocation id, JsonObject json) {
            return fromJson(id, json, null);
        }

        @Override
        public SawmillRecipe fromJson(ResourceLocation id, JsonObject json, @Nullable ICondition.IContext context) {
            try {
                boolean fixed = json.has("output");
                if (fixed == json.has("crafting_result")) throw new IllegalArgumentException("Choose one output mode");
                JsonObject scale = fixed ? new JsonObject() : GsonHelper.getAsJsonObject(json, "crafting_result");
                return new SawmillRecipe(id, HbmIngredient.fromJson(GsonHelper.getAsJsonObject(json, "input")),
                        fixed ? HbmItemOutput.fromJson(GsonHelper.getAsJsonObject(json, "output"), context) : null,
                        fixed ? 0 : GsonHelper.getAsInt(scale, "numerator"),
                        fixed ? 1 : GsonHelper.getAsInt(scale, "denominator"),
                        json.has("byproduct_table") ? new ResourceLocation(GsonHelper.getAsString(json, "byproduct_table")) : null,
                        GsonHelper.getAsInt(json, "source_order", Integer.MAX_VALUE));
            } catch (IllegalArgumentException exception) {
                throw new JsonSyntaxException("Invalid sawmill recipe " + id, exception);
            }
        }

        @Override
        public SawmillRecipe fromNetwork(ResourceLocation id, FriendlyByteBuf buffer) {
            return new SawmillRecipe(id, HbmIngredient.fromNetwork(buffer),
                    buffer.readBoolean() ? HbmItemOutput.fromNetwork(buffer) : null,
                    buffer.readVarInt(), buffer.readVarInt(), buffer.readNullable(FriendlyByteBuf::readResourceLocation),
                    buffer.readInt());
        }

        @Override
        public void toNetwork(FriendlyByteBuf buffer, SawmillRecipe recipe) {
            recipe.input.toNetwork(buffer);
            buffer.writeBoolean(recipe.output != null);
            if (recipe.output != null) recipe.output.toNetwork(buffer);
            buffer.writeVarInt(recipe.craftingNumerator);
            buffer.writeVarInt(recipe.craftingDenominator);
            buffer.writeNullable(recipe.byproductTable, FriendlyByteBuf::writeResourceLocation);
            buffer.writeInt(recipe.sourceOrder);
        }
    }
}
