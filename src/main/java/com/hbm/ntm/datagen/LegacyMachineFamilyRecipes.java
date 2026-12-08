package com.hbm.ntm.datagen;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.recipe.ModRecipes;
import net.minecraft.data.recipes.FinishedRecipe;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeSerializer;
import org.jetbrains.annotations.Nullable;
import java.util.function.Consumer;

/** Source CraftingManager scaffold dyeing and REGULAR-wand crane alternatives. */
public final class LegacyMachineFamilyRecipes {
    private LegacyMachineFamilyRecipes() { }

    public static void generate(Consumer<FinishedRecipe> output) {
        JsonObject asbestos = new JsonObject();
        asbestos.add("S", tag("string")); asbestos.add("C", namedTag("minecraft:wool")); asbestos.add("P", tag("dusts/bromine"));
        JsonObject asbestosResult = item("asbestos_cloth"); asbestosResult.addProperty("count", 8);
        emit(output, "parts/asbestos_cloth", new String[] {"SCS", "CPC", "SCS"}, asbestos, asbestosResult);
        JsonObject woodStorage = new JsonObject();
        woodStorage.add("P", namedTag("minecraft:planks")); woodStorage.add("I", tag("plates/iron"));
        JsonObject woodStorageResult = item("mass_storage");
        woodStorageResult.addProperty("nbt", "{hbmLegacyVariant:3}");
        emit(output, "blocks/mass_storage_wood", new String[] {"PPP", "PIP", "PPP"}, woodStorage, woodStorageResult);
        String[] colors = {"gray", "red", "white", "yellow"};
        for (int variant = 0; variant < colors.length; variant++) {
            JsonObject key = new JsonObject();
            JsonObject scaffold = new JsonObject();
            scaffold.addProperty("type", HbmNtm.MOD_ID + ":legacy_block_variant");
            scaffold.addProperty("item", HbmNtm.MOD_ID + ":steel_scaffold");
            scaffold.addProperty("variant", 0);
            key.add("S", scaffold);
            key.add("D", tag("dyes/" + colors[variant]));
            JsonObject result = item("steel_scaffold");
            result.addProperty("count", 8);
            result.addProperty("nbt", "{hbmLegacyVariant:" + variant + "}");
            emit(output, "blocks/steel_scaffold_" + colors[variant], new String[] {"SSS", "SDS", "SSS"}, key, result);
        }
        String[] materials = {"stone", "iron", "steel"};
        int[] counts = {1, 2, 4};
        for (int i = 0; i < materials.length; i++) {
            for (String machine : new String[] {"inserter", "extractor", "grabber"}) {
                JsonObject key = new JsonObject();
                key.add("C", tag(i == 0 ? "stone_bricks/normal" : "ingots/" + materials[i]));
                JsonObject wand = new JsonObject();
                wand.addProperty("type", HbmNtm.MOD_ID + ":conveyor_variant");
                wand.addProperty("variant", "REGULAR");
                key.add("B", wand);
                if (!machine.equals("inserter")) key.add("P", item("part_generic_piston_pneumatic"));
                String[] pattern = switch (machine) {
                    case "inserter" -> new String[] {"CCC", "C C", "CBC"};
                    case "extractor" -> new String[] {"CCC", "CPC", "CBC"};
                    default -> new String[] {"C C", "P P", "CBC"};
                };
                JsonObject result = item("crane_" + machine);
                result.addProperty("count", counts[i]);
                emit(output, "machines/crane_" + machine + "_" + materials[i] + "_from_wand", pattern, key, result);
            }
        }
        for (String machine : new String[] {"boxer", "unboxer", "partitioner"}) {
            JsonObject key = new JsonObject();
            JsonObject wand = new JsonObject();
            wand.addProperty("type", HbmNtm.MOD_ID + ":conveyor_variant");
            wand.addProperty("variant", "REGULAR");
            String[] pattern;
            if (machine.equals("partitioner")) {
                pattern = new String[] {" M ", "BCB"};
                key.add("B", wand); key.add("C", item("crate_steel")); key.add("M", tag("circuits/chip"));
            } else {
                pattern = new String[] {"WWW", "WPW", "CCC"};
                key.add("C", wand);
                key.add("W", machine.equals("boxer") ? namedTag("minecraft:planks") : tag("rods/wooden"));
                key.add("P", machine.equals("boxer") ? item("part_generic_piston_pneumatic") : namedItem("minecraft:shears"));
            }
            emit(output, "machines/crane_" + machine + "_from_wand", pattern, key, item("crane_" + machine));
        }
        for (String color : new String[] {"green", "blue"}) {
            JsonArray ingredients = new JsonArray();
            ingredients.add(tag("glass")); ingredients.add(tag("dusts/red_phosphorus"));
            JsonObject tritium = new JsonObject();
            tritium.addProperty("type", HbmNtm.MOD_ID + ":fluid_container");
            tritium.addProperty("fluid", HbmNtm.MOD_ID + ":tritium"); tritium.addProperty("amount", 1000);
            ingredients.add(tritium); ingredients.add(tag(color.equals("green") ? "dusts/sulfur" : "dusts/aluminium"));
            JsonObject result = item("lamp_tritium_" + color + "_off");
            output.accept(new FinishedRecipe() {
                @Override public void serializeRecipeData(JsonObject json) {
                    json.addProperty("category", "building"); json.add("ingredients", ingredients.deepCopy()); json.add("result", result.deepCopy());
                }
                @Override public ResourceLocation getId() { return new ResourceLocation(HbmNtm.MOD_ID, "blocks/lamp_tritium_" + color); }
                @Override public RecipeSerializer<?> getType() { return RecipeSerializer.SHAPELESS_RECIPE; }
                @Override @Nullable public JsonObject serializeAdvancement() { return null; }
                @Override @Nullable public ResourceLocation getAdvancementId() { return null; }
            });
        }
    }

    private static JsonObject item(String name) {
        JsonObject value = new JsonObject(); value.addProperty("item", HbmNtm.MOD_ID + ":" + name); return value;
    }
    private static JsonObject tag(String path) {
        JsonObject value = new JsonObject(); value.addProperty("tag", "forge:" + path); return value;
    }
    private static JsonObject namedTag(String id) {
        JsonObject value = new JsonObject(); value.addProperty("tag", id); return value;
    }
    private static JsonObject namedItem(String id) {
        JsonObject value = new JsonObject(); value.addProperty("item", id); return value;
    }
    private static void emit(Consumer<FinishedRecipe> output, String path, String[] pattern, JsonObject key, JsonObject result) {
        output.accept(new FinishedRecipe() {
            @Override public void serializeRecipeData(JsonObject json) {
                json.addProperty("category", "misc");
                JsonArray rows = new JsonArray(); for (String row : pattern) rows.add(row);
                json.add("pattern", rows); json.add("key", key.deepCopy()); json.add("result", result.deepCopy());
                json.addProperty("show_notification", true);
            }
            @Override public ResourceLocation getId() { return new ResourceLocation(HbmNtm.MOD_ID, path); }
            @Override public RecipeSerializer<?> getType() { return ModRecipes.LEGACY_NBT_SHAPED.get(); }
            @Override @Nullable public JsonObject serializeAdvancement() { return null; }
            @Override @Nullable public ResourceLocation getAdvancementId() { return null; }
        });
    }
}
