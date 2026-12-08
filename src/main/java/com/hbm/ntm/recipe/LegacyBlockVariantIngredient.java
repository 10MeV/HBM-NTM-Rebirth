package com.hbm.ntm.recipe;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.item.LegacyStateBlockItem;
import java.util.stream.Stream;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.common.crafting.AbstractIngredient;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.common.crafting.IIngredientSerializer;
import net.minecraftforge.registries.ForgeRegistries;

/** Exact legacy block metadata, including untagged modern stacks of variant zero. */
public final class LegacyBlockVariantIngredient extends AbstractIngredient {
    public static final ResourceLocation ID = new ResourceLocation(HbmNtm.MOD_ID, "legacy_block_variant");
    public static final Serializer SERIALIZER = new Serializer();
    private final LegacyStateBlockItem item;
    private final int variant;

    private LegacyBlockVariantIngredient(LegacyStateBlockItem item, int variant) {
        super(Stream.empty());
        if (variant < 0 || variant >= item.getVariants()) {
            throw new IllegalArgumentException("Invalid legacy block variant " + variant);
        }
        this.item = item;
        this.variant = variant;
    }

    public static Ingredient of(LegacyStateBlockItem item, int variant) {
        return new LegacyBlockVariantIngredient(item, variant);
    }

    public static void register() { CraftingHelper.register(ID, SERIALIZER); }
    @Override public boolean test(ItemStack stack) { return stack != null && stack.is(item) && item.getVariant(stack) == variant; }
    @Override public ItemStack[] getItems() { return new ItemStack[] {LegacyStateBlockItem.createStack(item, variant)}; }
    @Override public boolean isSimple() { return false; }
    @Override public boolean isEmpty() { return false; }
    @Override public IIngredientSerializer<? extends Ingredient> getSerializer() { return SERIALIZER; }
    @Override public JsonElement toJson() {
        JsonObject json = new JsonObject();
        json.addProperty("type", ID.toString());
        json.addProperty("item", ForgeRegistries.ITEMS.getKey(item).toString());
        json.addProperty("variant", variant);
        return json;
    }

    public static final class Serializer implements IIngredientSerializer<LegacyBlockVariantIngredient> {
        @Override public LegacyBlockVariantIngredient parse(FriendlyByteBuf buffer) {
            return create(buffer.readResourceLocation(), buffer.readVarInt());
        }
        @Override public LegacyBlockVariantIngredient parse(JsonObject json) {
            return create(new ResourceLocation(GsonHelper.getAsString(json, "item")), GsonHelper.getAsInt(json, "variant"));
        }
        private LegacyBlockVariantIngredient create(ResourceLocation id, int variant) {
            if (!(ForgeRegistries.ITEMS.getValue(id) instanceof LegacyStateBlockItem blockItem)) {
                throw new IllegalArgumentException("Not a legacy state block item: " + id);
            }
            return new LegacyBlockVariantIngredient(blockItem, variant);
        }
        @Override public void write(FriendlyByteBuf buffer, LegacyBlockVariantIngredient ingredient) {
            buffer.writeResourceLocation(ForgeRegistries.ITEMS.getKey(ingredient.item));
            buffer.writeVarInt(ingredient.variant);
        }
    }
}
