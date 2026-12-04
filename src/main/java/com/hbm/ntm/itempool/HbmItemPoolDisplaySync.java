package com.hbm.ntm.itempool;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.network.ModMessages;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.satellite.SatelliteItem;
import com.hbm.ntm.satellite.Satellite;
import com.hbm.ntm.util.HbmRegistryUtil;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.Deserializers;
import net.minecraft.world.level.storage.loot.LootDataId;
import net.minecraft.world.level.storage.loot.LootDataType;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Server-authoritative, read-only projections of the two legacy mining-satellite pools. */
@Mod.EventBusSubscriber(modid = HbmNtm.MOD_ID)
public final class HbmItemPoolDisplaySync {
    public static final ResourceLocation PANEL = new ResourceLocation(HbmNtm.MOD_ID, "satellite_cargo_recipes");
    private static final Gson LOOT_GSON = Deserializers.createLootTableSerializer().create();

    @SubscribeEvent
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        CompoundTag snapshot = snapshot(event.getPlayerList().getServer());
        if (event.getPlayer() != null) {
            ModMessages.syncClientPanelData(event.getPlayer(), PANEL, 0, snapshot);
        } else {
            event.getPlayerList().getPlayers().forEach(player ->
                    ModMessages.syncClientPanelData(player, PANEL, 0, snapshot));
        }
    }

    public static CompoundTag snapshot(MinecraftServer server) {
        CompoundTag snapshot = new CompoundTag();
        ListTag recipes = new ListTag();
        for (SatelliteItem.Variant variant : SatelliteItem.Variant.values()) {
            ItemStack satellite = SatelliteItem.stack(ModItems.SATELLITE.get(), variant);
            Satellite.getCargoPoolFromStack(satellite).ifPresent(pool -> addPool(server, recipes, pool, satellite));
        }
        snapshot.put("recipes", recipes);
        return snapshot;
    }

    private static void addPool(MinecraftServer server, ListTag recipes, String pool, ItemStack satellite) {
        ResourceLocation id = HbmItemPoolRegistry.lootTableId(pool);
        LootTable table = server.getLootData().getElement(new LootDataId<>(LootDataType.TABLE, id));
        if (table == null) {
            HbmNtm.LOGGER.warn("Satellite cargo display omitted missing loot table {}", id);
            return;
        }
        try {
            ListTag entries = project(LOOT_GSON.toJsonTree(table).getAsJsonObject());
            if (entries.isEmpty()) {
                return;
            }
            CompoundTag recipe = new CompoundTag();
            ListTag satellites = new ListTag();
            satellites.add(satellite.save(new CompoundTag()));
            recipe.put("satellites", satellites);
            recipe.putString("table", id.toString());
            recipe.put("outputs", entries);
            recipes.add(recipe);
        } catch (RuntimeException exception) {
            // A context-sensitive loot table cannot honestly be called a fixed recipe.
            // Never substitute a shipped/default table or sample random rolls for it.
            HbmNtm.LOGGER.warn("Satellite cargo display omitted {}: {}", id, exception.getMessage());
        }
    }

    /** Exact projection of legacy weighted item pools, including datapack count/NBT overrides. */
    public static ListTag project(JsonObject table) {
        requireEmpty(table, "functions");
        JsonArray pools = table.getAsJsonArray("pools");
        require(pools != null && !pools.isEmpty(), "empty loot table invokes the runtime backup pool");
        require(pools.size() == 1, "multiple independent loot pools");
        JsonObject pool = pools.get(0).getAsJsonObject();
        requireEmpty(pool, "conditions");
        requireEmpty(pool, "functions");
        require(constant(pool.get("rolls"), 1) == 1, "non-unit loot rolls");
        require(constant(pool.get("bonus_rolls"), 0) == 0, "luck-dependent bonus rolls");
        JsonArray entries = pool.getAsJsonArray("entries");
        require(entries != null && entries.size() <= 512, "missing or oversized loot entries");
        long totalWeight = 0;
        for (JsonElement element : entries) {
            JsonObject entry = element.getAsJsonObject();
            requireEmpty(entry, "conditions");
            require(integer(entry, "quality", 0) == 0, "luck-dependent entry quality");
            int weight = integer(entry, "weight", 1);
            require(weight >= 0, "negative entry weight");
            totalWeight += weight;
        }
        ListTag outputs = new ListTag();
        require(totalWeight > 0, "zero total loot weight invokes the runtime backup pool");
        for (JsonElement element : entries) {
            JsonObject entry = element.getAsJsonObject();
            String type = entry.get("type").getAsString();
            if (type.equals("minecraft:empty")) {
                require(integer(entry, "weight", 1) == 0, "empty loot entry invokes the runtime backup pool");
                continue;
            }
            require(type.equals("minecraft:item"), "non-item loot entry " + type);
            int weight = integer(entry, "weight", 1);
            if (weight == 0) {
                continue;
            }
            ResourceLocation id = new ResourceLocation(entry.get("name").getAsString());
            ItemStack stack = HbmRegistryUtil.item(id).map(ItemStack::new)
                    .orElseThrow(() -> new IllegalArgumentException("unknown loot item " + id));
            int min = 1;
            int max = 1;
            if (entry.has("functions")) {
                for (JsonElement functionElement : entry.getAsJsonArray("functions")) {
                    JsonObject function = functionElement.getAsJsonObject();
                    requireEmpty(function, "conditions");
                    String name = function.get("function").getAsString();
                    if (name.equals("minecraft:set_count")) {
                        int[] range = countRange(function.get("count"));
                        boolean add = function.has("add") && function.get("add").getAsBoolean();
                        min = Math.addExact(add ? min : 0, range[0]);
                        max = Math.addExact(add ? max : 0, range[1]);
                        min = Math.max(0, Math.min(min, stack.getMaxStackSize()));
                        max = Math.max(0, Math.min(max, stack.getMaxStackSize()));
                    } else if (name.equals("minecraft:set_nbt")) {
                        try {
                            stack.getOrCreateTag().merge(TagParser.parseTag(function.get("tag").getAsString()));
                        } catch (CommandSyntaxException exception) {
                            throw new IllegalArgumentException("invalid item NBT", exception);
                        }
                    } else {
                        throw new UnsupportedOperationException("context-dependent loot function " + name);
                    }
                }
            }
            require(min > 0 && max >= min, "zero-count loot invokes the runtime backup pool");
            require(!stack.isEmpty(), "empty item invokes the runtime backup pool");
            // Store identity and count separately: ItemStack's NBT Count is a signed byte.
            CompoundTag output = new CompoundTag();
            output.put("stack", stack.save(new CompoundTag()));
            output.putInt("min", min);
            output.putInt("max", max);
            output.putDouble("chance", (double) weight / totalWeight);
            outputs.add(output);
        }
        return outputs;
    }

    private static int[] countRange(JsonElement count) {
        if (count.isJsonPrimitive()) {
            int value = (int) Math.floor(count.getAsDouble());
            return new int[] {value, value};
        }
        JsonObject number = count.getAsJsonObject();
        String type = number.get("type").getAsString();
        if (type.equals("minecraft:constant")) {
            int value = (int) Math.floor(number.get("value").getAsDouble());
            return new int[] {value, value};
        }
        require(type.equals("minecraft:uniform"), "non-uniform item count");
        return new int[] {(int) constant(number.get("min"), 0), (int) constant(number.get("max"), 0)};
    }

    private static double constant(JsonElement element, double fallback) {
        if (element == null) {
            return fallback;
        }
        if (element.isJsonPrimitive()) {
            return element.getAsDouble();
        }
        JsonObject number = element.getAsJsonObject();
        require(number.get("type").getAsString().equals("minecraft:constant"), "non-constant number provider");
        return number.get("value").getAsDouble();
    }

    private static int integer(JsonObject object, String key, int fallback) {
        return object.has(key) ? object.get(key).getAsInt() : fallback;
    }

    private static void requireEmpty(JsonObject object, String field) {
        require(!object.has(field) || object.getAsJsonArray(field).isEmpty(), "conditional or transformed " + field);
    }

    private static void require(boolean condition, String reason) {
        if (!condition) {
            throw new UnsupportedOperationException(reason);
        }
    }

    private HbmItemPoolDisplaySync() {
    }
}
