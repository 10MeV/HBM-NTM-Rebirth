package com.hbm.ntm.datagen;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.data.recipes.FinishedRecipe;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeSerializer;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/** Normalizes shipped default recipe inputs during datagen, never datapack loading. */
final class CommonRecipeIngredientTags {
    // These fields are the item input surfaces of the shipped recipe serializers.
    // Nested item stacks in results, icons, fluids and conditions are never visited.
    private static final Set<String> INPUT_FIELDS = Set.of(
            "key", "ingredients", "ingredient", "input", "inputs", "input_items", "input_item",
            "input1", "input2", "solid_input", "left", "right", "source", "toppings", "pcb", "solder", "particle");
    private static final Set<String> EXACT_FIELDS = Set.of(
            "exact_stack", "partial_nbt", "fluid_container", "nbt", "damage", "data");

    private CommonRecipeIngredientTags() {
    }

    static Consumer<FinishedRecipe> wrap(Consumer<FinishedRecipe> output) {
        return recipe -> output.accept(new FinishedRecipe() {
            @Override
            public void serializeRecipeData(JsonObject json) {
                recipe.serializeRecipeData(json);
                normalizeInPlace(json);
            }

            @Override
            public ResourceLocation getId() {
                return recipe.getId();
            }

            @Override
            public RecipeSerializer<?> getType() {
                return recipe.getType();
            }

            @Override
            @Nullable
            public JsonObject serializeAdvancement() {
                return recipe.serializeAdvancement();
            }

            @Override
            @Nullable
            public ResourceLocation getAdvancementId() {
                return recipe.getAdvancementId();
            }
        });
    }

    static JsonObject normalize(JsonObject recipe) {
        JsonObject normalized = recipe.deepCopy();
        normalizeInPlace(normalized);
        return normalized;
    }

    private static void normalizeInPlace(JsonObject recipe) {
        for (String field : INPUT_FIELDS) {
            if (recipe.has(field)) {
                if ("key".equals(field) && recipe.get(field).isJsonObject()) {
                    JsonObject key = recipe.getAsJsonObject(field);
                    for (String symbol : new ArrayList<>(key.keySet())) {
                        key.add(symbol, normalizeInput(key.get(symbol), true));
                    }
                } else {
                    recipe.add(field, normalizeInput(recipe.get(field), "ingredient".equals(field)));
                }
            }
        }
    }

    private static JsonElement normalizeInput(JsonElement input, boolean ingredientAlternatives) {
        if (input.isJsonArray()) {
            JsonArray normalized = new JsonArray();
            for (JsonElement child : input.getAsJsonArray()) {
                JsonElement converted = normalizeInput(child, ingredientAlternatives || child.isJsonArray());
                // Ingredient alternatives are OR; flatten converted OR arrays.
                if (ingredientAlternatives && child.isJsonObject() && (child.getAsJsonObject().has("item")
                        || child.getAsJsonObject().has("tag")) && converted.isJsonArray()) {
                    converted.getAsJsonArray().forEach(normalized::add);
                } else {
                    normalized.add(converted);
                }
            }
            boolean alternativesOnly = ingredientAlternatives && !normalized.isEmpty();
            for (JsonElement child : normalized) {
                alternativesOnly &= child.isJsonObject() && child.getAsJsonObject().size() == 1
                        && (child.getAsJsonObject().has("tag") || child.getAsJsonObject().has("item"));
            }
            if (alternativesOnly) {
                JsonArray unique = new JsonArray();
                Set<JsonElement> seen = new LinkedHashSet<>();
                for (JsonElement alternative : normalized) {
                    if (seen.add(alternative)) {
                        unique.add(alternative);
                    }
                }
                return unique;
            }
            return normalized;
        }
        if (!input.isJsonObject()) {
            return input;
        }
        JsonObject object = input.getAsJsonObject();
        if (object.has("type") || EXACT_FIELDS.stream().anyMatch(object::has)) {
            return input;
        }
        if (object.size() == 1 && (object.has("item") || object.has("tag"))) {
            String key = object.has("item") ? "item" : "tag";
            if (!object.get(key).isJsonPrimitive() || !object.get(key).getAsJsonPrimitive().isString()) {
                if ("item".equals(key) && object.get(key).isJsonObject()) {
                    object.add(key, normalizeInput(object.get(key), false));
                }
                return input;
            }
            JsonElement tags = ("item".equals(key) ? Catalog.ITEMS : Catalog.ALIASES)
                    .get(object.get(key).getAsString());
            if (tags != null) {
                JsonArray alternatives = new JsonArray();
                for (JsonElement tag : tags.getAsJsonArray()) {
                    JsonObject alternative = new JsonObject();
                    alternative.addProperty("tag", tag.getAsString());
                    alternatives.add(alternative);
                }
                JsonElement replacement = alternatives.size() == 1 ? alternatives.get(0) : alternatives;
                return object.equals(replacement) ? input : replacement;
            }
            return input;
        }
        if (object.has("ingredient")) {
            JsonElement before = object.get("ingredient");
            JsonElement after = normalizeInput(before, true);
            if (!before.equals(after)) {
                object.add("ingredient", after);
                // HBM legacy item provenance validates and displays a single item.
                // A generalized material input must no longer carry that constraint.
                object.remove("legacy_id");
                object.remove("legacy_meta");
                object.remove("legacy_wildcard");
            }
            return object;
        }
        List<String> keys = new ArrayList<>(object.keySet());
        for (String key : keys) {
            object.add(key, normalizeInput(object.get(key), false));
        }
        return object;
    }

    private static final class Catalog {
        private static final JsonObject ROOT = read();
        private static final JsonObject ITEMS = ROOT.getAsJsonObject("items");
        private static final JsonObject ALIASES = ROOT.has("tag_aliases")
                ? ROOT.getAsJsonObject("tag_aliases") : new JsonObject();

        private static JsonObject read() {
            Path path = projectRoot().resolve("scripts/data/common_recipe_material_tags.json");
            try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                JsonObject catalog = JsonParser.parseReader(reader).getAsJsonObject();
                JsonObject items = catalog.getAsJsonObject("items");
                if (items == null) {
                    throw new IllegalStateException("Common material tag catalog has no items: " + path);
                }
                for (var entry : items.entrySet()) {
                    new ResourceLocation(entry.getKey());
                    if (!entry.getValue().isJsonArray() || entry.getValue().getAsJsonArray().isEmpty()) {
                        throw new IllegalStateException("Empty common material tag alternatives: " + entry.getKey());
                    }
                    for (JsonElement tag : entry.getValue().getAsJsonArray()) {
                        new ResourceLocation(tag.getAsString());
                    }
                }
                return catalog;
            } catch (IOException exception) {
                throw new IllegalStateException("Cannot read common material tag catalog " + path, exception);
            }
        }
    }

    static Path projectRoot() {
        Path current = Path.of(System.getProperty("user.dir")).toAbsolutePath().normalize();
        for (Path candidate = current; candidate != null; candidate = candidate.getParent()) {
            if (Files.isRegularFile(candidate.resolve("scripts/data/common_recipe_material_tags.json"))
                    && Files.isDirectory(candidate.resolve("src/main/resources"))) {
                return candidate;
            }
        }
        throw new IllegalStateException("Cannot locate default recipe project from " + current);
    }
}
