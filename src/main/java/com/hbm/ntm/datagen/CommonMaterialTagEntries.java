package com.hbm.ntm.datagen;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.BiConsumer;

/** The reviewed input catalogue also owns the material tags emitted by datagen. */
final class CommonMaterialTagEntries {
    private CommonMaterialTagEntries() {
    }

    static void forEach(BiConsumer<ResourceLocation, ResourceLocation> output) {
        Path catalogue = CommonRecipeIngredientTags.projectRoot()
                .resolve("scripts/data/common_recipe_material_tags.json");
        try (Reader reader = Files.newBufferedReader(catalogue, StandardCharsets.UTF_8)) {
            JsonObject items = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("items");
            for (var entry : items.entrySet()) {
                ResourceLocation item = new ResourceLocation(entry.getKey());
                for (JsonElement value : entry.getValue().getAsJsonArray()) {
                    output.accept(new ResourceLocation(value.getAsString()), item);
                }
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot read reviewed common-material catalogue: " + catalogue, exception);
        }
    }
}
