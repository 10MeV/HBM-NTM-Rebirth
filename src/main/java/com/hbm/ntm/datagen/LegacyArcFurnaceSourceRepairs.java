package com.hbm.ntm.datagen;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.recipe.ModRecipes;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;
import net.minecraft.data.recipes.FinishedRecipe;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeSerializer;

/** Source FurnaceRecipes rules inherited by the canonical Arc furnace solid channel. */
public final class LegacyArcFurnaceSourceRepairs {
    private LegacyArcFurnaceSourceRepairs() { }

    public static void generate(Consumer<FinishedRecipe> consumer) {
        Path directory = CommonRecipeIngredientTags.projectRoot().resolve("src/main/resources/data")
                .resolve(HbmNtm.MOD_ID).resolve("recipes/arc_furnace/furnace_smeltable");
        try (var paths = Files.list(directory)) {
            for (Path path : paths.filter(p -> p.getFileName().toString().startsWith("source_"))
                    .filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                JsonObject payload = JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject();
                if (!(HbmNtm.MOD_ID + ":arc_furnace").equals(payload.get("type").getAsString())) {
                    throw new IllegalStateException("Unexpected Arc source recipe type: " + path);
                }
                payload.remove("type");
                ResourceLocation id = new ResourceLocation(HbmNtm.MOD_ID,
                        "arc_furnace/furnace_smeltable/" + path.getFileName().toString().replaceFirst("\\.json$", ""));
                consumer.accept(new FinishedRecipe() {
                    @Override public void serializeRecipeData(JsonObject json) {
                        payload.entrySet().forEach(entry -> json.add(entry.getKey(), entry.getValue().deepCopy()));
                    }
                    @Override public ResourceLocation getId() { return id; }
                    @Override public RecipeSerializer<?> getType() { return ModRecipes.ARC_FURNACE.serializer().get(); }
                    @Override public JsonObject serializeAdvancement() { return null; }
                    @Override public ResourceLocation getAdvancementId() { return null; }
                });
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to read canonical Arc source default repairs", exception);
        }
    }
}
