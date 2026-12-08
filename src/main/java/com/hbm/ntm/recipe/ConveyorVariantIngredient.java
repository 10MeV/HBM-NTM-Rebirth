package com.hbm.ntm.recipe;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.conveyor.ConveyorRoutePlanner.ConveyorWandType;
import com.hbm.ntm.item.ConveyorWandItem;
import com.hbm.ntm.registry.ModItems;
import java.util.stream.Stream;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.common.crafting.AbstractIngredient;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.common.crafting.IIngredientSerializer;

/** Exact legacy conveyor metadata, independent of the wand's current route selection. */
public final class ConveyorVariantIngredient extends AbstractIngredient {
    public static final ResourceLocation ID = new ResourceLocation(HbmNtm.MOD_ID, "conveyor_variant");
    public static final Serializer SERIALIZER = new Serializer();
    private final ConveyorWandType variant;
    private ConveyorVariantIngredient(ConveyorWandType variant) { super(Stream.empty()); this.variant = variant; }
    public static Ingredient of(ConveyorWandType variant) { return new ConveyorVariantIngredient(variant); }
    public static void register() { CraftingHelper.register(ID, SERIALIZER); }
    @Override public boolean test(ItemStack stack) { return stack != null && stack.is(ModItems.CONVEYOR_WAND.get()) && ConveyorWandItem.getType(stack) == variant; }
    @Override public ItemStack[] getItems() { return new ItemStack[] {ConveyorWandItem.createStack(ModItems.CONVEYOR_WAND.get(), variant, 1)}; }
    @Override public boolean isSimple() { return false; }
    @Override public boolean isEmpty() { return false; }
    @Override public IIngredientSerializer<? extends Ingredient> getSerializer() { return SERIALIZER; }
    @Override public JsonElement toJson() { JsonObject json = new JsonObject(); json.addProperty("type", ID.toString()); json.addProperty("variant", variant.name()); return json; }
    public static final class Serializer implements IIngredientSerializer<ConveyorVariantIngredient> {
        @Override public ConveyorVariantIngredient parse(FriendlyByteBuf buffer) { return new ConveyorVariantIngredient(ConveyorWandType.valueOf(buffer.readUtf())); }
        @Override public ConveyorVariantIngredient parse(JsonObject json) { return new ConveyorVariantIngredient(ConveyorWandType.valueOf(GsonHelper.getAsString(json, "variant"))); }
        @Override public void write(FriendlyByteBuf buffer, ConveyorVariantIngredient ingredient) { buffer.writeUtf(ingredient.variant.name()); }
    }
}
