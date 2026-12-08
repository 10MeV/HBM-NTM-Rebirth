package com.hbm.ntm.recipe;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.hbm.ntm.HbmNtm;
import java.util.stream.Stream;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.common.crafting.AbstractIngredient;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.common.crafting.IIngredientSerializer;
import net.minecraftforge.registries.ForgeRegistries;

/** Legacy ComparableStack identity: exact item/metadata, independent of other NBT. */
public final class LegacyItemDamageIngredient extends AbstractIngredient {
    public static final ResourceLocation ID = new ResourceLocation(HbmNtm.MOD_ID, "legacy_item_damage");
    public static final Serializer SERIALIZER = new Serializer();
    private final Item item;
    private final int damage;

    private LegacyItemDamageIngredient(Item item, int damage) {
        super(Stream.empty());
        if (item == null || damage < 0) throw new IllegalArgumentException("Invalid legacy item/metadata");
        this.item = item;
        this.damage = damage;
    }
    public static Ingredient of(Item item, int damage) { return new LegacyItemDamageIngredient(item, damage); }
    public static void register() { CraftingHelper.register(ID, SERIALIZER); }
    @Override public boolean test(ItemStack stack) { return stack != null && stack.is(item) && stack.getDamageValue() == damage; }
    @Override public ItemStack[] getItems() {
        ItemStack stack = new ItemStack(item);
        stack.setDamageValue(damage);
        return new ItemStack[] {stack};
    }
    @Override public boolean isSimple() { return false; }
    @Override public boolean isEmpty() { return false; }
    @Override public IIngredientSerializer<? extends Ingredient> getSerializer() { return SERIALIZER; }
    @Override public JsonElement toJson() {
        JsonObject json = new JsonObject();
        json.addProperty("type", ID.toString());
        json.addProperty("item", ForgeRegistries.ITEMS.getKey(item).toString());
        json.addProperty("damage", damage);
        return json;
    }
    public static final class Serializer implements IIngredientSerializer<LegacyItemDamageIngredient> {
        @Override public LegacyItemDamageIngredient parse(FriendlyByteBuf buffer) {
            return new LegacyItemDamageIngredient(ForgeRegistries.ITEMS.getValue(buffer.readResourceLocation()), buffer.readVarInt());
        }
        @Override public LegacyItemDamageIngredient parse(JsonObject json) {
            return new LegacyItemDamageIngredient(ForgeRegistries.ITEMS.getValue(new ResourceLocation(GsonHelper.getAsString(json, "item"))), GsonHelper.getAsInt(json, "damage"));
        }
        @Override public void write(FriendlyByteBuf buffer, LegacyItemDamageIngredient ingredient) {
            buffer.writeResourceLocation(ForgeRegistries.ITEMS.getKey(ingredient.item));
            buffer.writeVarInt(ingredient.damage);
        }
    }
}
