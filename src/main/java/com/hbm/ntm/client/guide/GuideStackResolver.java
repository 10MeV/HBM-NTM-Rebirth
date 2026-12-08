package com.hbm.ntm.client.guide;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.hbm.inventory.material.Mats;
import com.hbm.ntm.item.FoundryMoldItem;
import com.hbm.ntm.item.FoundryScrapsItem;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.Mk2PileDeviceBlock;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.item.FluidIconItem;
import com.hbm.ntm.item.FluidIdentifierItem;
import com.hbm.ntm.item.Mk2PileDeviceBlockItem;
import com.hbm.ntm.recipe.LegacyGenericRecipeFormat;
import com.hbm.ntm.recipe.LegacyMetaItemMappings;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.satellite.SatelliteItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Adapts legacy guide identities to the port's existing split-item and NBT carriers. */
public final class GuideStackResolver {
    private GuideStackResolver() { }

    public static ItemStack resolve(JsonObject source) {
        String id = source.get("id").getAsString();
        int meta = source.has("meta") ? source.get("meta").getAsInt() : 0;
        int count = source.has("count") ? source.get("count").getAsInt() : 1;
        ItemStack stack;
        if (id.equals("hbm:mold")) stack = FoundryMoldItem.stackForId(meta);
        else if (id.equals("hbm:scraps") && source.has("material")) {
            JsonObject material = source.getAsJsonObject("material");
            // Mats' canonical names retain their source capitalization.
            var type = Mats.matByName.entrySet().stream().filter(e -> e.getKey().equalsIgnoreCase(material.get("type").getAsString()))
                    .map(java.util.Map.Entry::getValue).findFirst().orElseThrow();
            stack = FoundryScrapsItem.create(new Mats.MaterialStack(type, material.get("amount").getAsInt()));
        } else {
            JsonArray array = new JsonArray(); array.add(id); array.add(Math.max(1, count)); array.add(meta);
            stack = resolve(array);
        }
        // Zero-sized source stacks mark installed molds; modern rendering requires a nonempty carrier.
        stack.setCount(Math.max(1, count));
        return stack;
    }

    public static ResourceLocation legacyId(String text) {
        ResourceLocation id = new ResourceLocation(text.contains(":") ? text : "hbm:" + text);
        if (id.getNamespace().equals("hbm") || id.getNamespace().equals(HbmNtm.MOD_ID)) {
            return new ResourceLocation("hbm", id.getPath().replaceFirst("^(?:item|tile)\\.", ""));
        }
        return id;
    }

    public static ItemStack resolve(JsonArray source) {
        JsonArray array = source.deepCopy();
        ResourceLocation id = legacyId(array.get(0).getAsString());
        array.set(0, new com.google.gson.JsonPrimitive(id.toString()));
        int meta = array.size() > 2 ? array.get(2).getAsInt() : 0;
        int count = array.size() > 1 ? array.get(1).getAsInt() : 1;
        if (id.getNamespace().equals("hbm")) {
            switch (id.getPath()) {
                case "fluid_icon": return FluidIconItem.make(HbmFluids.fromId(meta), 0);
                case "satellite": return SatelliteItem.stack(ModItems.SATELLITE.get(), SatelliteItem.Variant.byOrdinal(meta));
                case "fluid_identifier_multi": {
                    ItemStack stack = new ItemStack(ModItems.FLUID_IDENTIFIER_MULTI.get(), count);
                    if (meta > 0 && meta != 32767) FluidIdentifierItem.setType(stack, HbmFluids.fromId(meta), true);
                    return stack;
                }
                case "pile_device": {
                    Item item = com.hbm.ntm.registry.ModBlocks.PILE_DEVICE.get().asItem();
                    return Mk2PileDeviceBlockItem.stack((Mk2PileDeviceBlockItem) item,
                            Mk2PileDeviceBlock.Kind.values()[Math.max(0, Math.min(meta, 2))]);
                }
                default: break;
            }
        }
        return LegacyGenericRecipeFormat.readLegacyRecipeItemStack(array);
    }

    public static Key key(ItemStack stack) {
        if (stack.getItem() instanceof com.hbm.ntm.item.Mk2PileRodItem) return new Key(stack.getItem(),
                com.hbm.ntm.item.Mk2PileRodItem.type(stack).ordinal());
        if (stack.getItem() instanceof FluidIconItem) return new Key(stack.getItem(), FluidIconItem.getFluidType(stack).getId());
        if (stack.getItem() instanceof SatelliteItem) return new Key(stack.getItem(), SatelliteItem.variantOf(stack).ordinal());
        if (stack.getItem() instanceof Mk2PileDeviceBlockItem) return new Key(stack.getItem(), Mk2PileDeviceBlockItem.kind(stack).ordinal());
        int meta = LegacyMetaItemMappings.legacyIdentity(stack)
                .map(LegacyMetaItemMappings.LegacyStackIdentity::legacyMeta).orElse(0);
        return new Key(stack.getItem(), meta);
    }

    public record Key(Item item, int meta) { }
}
