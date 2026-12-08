package com.hbm.ntm.datagen;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import com.hbm.inventory.material.Mats;
import com.hbm.inventory.material.Mats.MaterialStack;
import com.hbm.inventory.material.NTMMaterial;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.compat.CompatRecipeRegistry;
import com.hbm.ntm.fluid.HbmFluidJsonUtil;
import com.hbm.ntm.fluid.HbmFluidStack;
import com.hbm.ntm.recipe.HbmIngredient;
import com.hbm.ntm.recipe.LegacyGenericRecipeFormat;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;

public final class LegacyRotaryFurnaceRecipeImportProvider implements DataProvider {
    private static final String LEGACY_FILE = "hbmRotaryFurnace.json";
    private static final String LEGACY_CLASS = "RotaryFurnaceRecipes";
    private static final String OUTPUT_FOLDER = "rotary_furnace";

    private final PackOutput.PathProvider recipePathProvider;
    private final Path reportPath;
    private final Path legacyRecipeDir;

    public LegacyRotaryFurnaceRecipeImportProvider(PackOutput output, Path projectRoot) {
        this.recipePathProvider = output.createPathProvider(PackOutput.Target.DATA_PACK, "recipes");
        this.reportPath = projectRoot.resolve("reports").resolve("legacy_rotary_furnace_recipe_import_report.json");
        this.legacyRecipeDir = projectRoot.resolve("legacy_recipes");
    }

    @Override
    public CompletableFuture<?> run(CachedOutput output) {
        List<CompletableFuture<?>> saves = new ArrayList<>();
        JsonObject root = new JsonObject();
        root.addProperty("legacy_recipe_dir", reportPath(legacyRecipeDir));
        root.addProperty("legacy_file", LEGACY_FILE);
        root.addProperty("legacy_class", LEGACY_CLASS);
        root.addProperty("modern_recipe_type", OUTPUT_FOLDER);

        Path source = resolveLegacyFile();
        if (source == null) {
            root.addProperty("status", "missing_template");
            root.addProperty("source_recipe_count", 0);
            root.addProperty("imported_recipe_count", 0);
            root.addProperty("skipped_recipe_count", 0);
            saves.add(DataProvider.saveStable(output, root, reportPath));
            HbmNtm.LOGGER.info("No legacy rotary furnace recipe template found in {}; skipping import.",
                    legacyRecipeDir);
            return CompletableFuture.allOf(saves.toArray(CompletableFuture[]::new));
        }

        root.addProperty("source", reportPath(source));
        ImportReport report = readLenient(source);
        root.addProperty("status", report.failures().isEmpty() ? "imported" : "imported_with_skips");
        root.addProperty("source_recipe_count", report.sourceRecipeCount());
        root.addProperty("imported_recipe_count", report.imported().size());
        root.addProperty("skipped_recipe_count", report.failures().size());
        JsonArray failures = new JsonArray();
        root.add("failures", failures);
        for (ImportFailure failure : report.failures()) {
            JsonObject failureReport = new JsonObject();
            failureReport.addProperty("source_index", failure.sourceIndex());
            failureReport.addProperty("requested_id", failure.requestedId().toString());
            failureReport.addProperty("message", failure.message());
            failures.add(failureReport);
            HbmNtm.LOGGER.warn("Skipped legacy rotary furnace recipe #{}: {}",
                    failure.sourceIndex(), failure.message());
        }
        for (ImportedRecipe recipe : report.imported()) {
            saves.add(DataProvider.saveStable(output, CommonRecipeIngredientTags.normalize(recipe.json()), recipePathProvider.json(recipe.id())));
        }
        saves.add(DataProvider.saveStable(output, root, reportPath));
        HbmNtm.LOGGER.info("Imported {}/{} legacy rotary furnace recipes from {} into {}",
                report.imported().size(), report.sourceRecipeCount(), source, OUTPUT_FOLDER);
        return CompletableFuture.allOf(saves.toArray(CompletableFuture[]::new));
    }

    @Override
    public String getName() {
        return "HBM legacy rotary furnace recipe import";
    }

    private ImportReport readLenient(Path source) {
        try (Reader reader = Files.newBufferedReader(source)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            JsonArray recipes = root.getAsJsonArray("recipes");
            if (recipes == null) {
                throw new JsonSyntaxException("Legacy rotary furnace recipe file is missing recipes array");
            }
            List<ImportedRecipe> imported = new ArrayList<>();
            List<ImportFailure> failures = new ArrayList<>();
            Map<ResourceLocation, Integer> usedIds = new LinkedHashMap<>();
            for (int sourceIndex = 0; sourceIndex < recipes.size(); sourceIndex++) {
                JsonElement element = recipes.get(sourceIndex);
                if (element == null || element.isJsonNull()) {
                    continue;
                }
                JsonObject legacy = element.getAsJsonObject();
                ResourceLocation requestedId = id(OUTPUT_FOLDER + "/" + recipeName(legacy, sourceIndex));
                try {
                    ResourceLocation importedId = uniqueId(requestedId, usedIds);
                    JsonObject modern = rotaryFurnaceJson(legacy, sourceIndex);
                    imported.add(new ImportedRecipe(importedId, modern));
                } catch (RuntimeException exception) {
                    failures.add(new ImportFailure(sourceIndex, requestedId, exception.getMessage()));
                }
            }
            return new ImportReport(recipes.size(), List.copyOf(imported), List.copyOf(failures));
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to import legacy rotary furnace recipe file " + source,
                    exception);
        }
    }

    private static JsonObject rotaryFurnaceJson(JsonObject legacy, int sourceIndex) {
        MaterialStack output = materialStack(legacy.getAsJsonArray("output"), "output");
        HbmFluidStack fluid = legacy.has("fluid") ? fluidStack(legacy.getAsJsonArray("fluid")) : null;
        List<HbmIngredient> inputs = inputs(legacy.getAsJsonArray("inputs"));
        int duration = legacy.get("duration").getAsInt();
        int steam = legacy.get("steam").getAsInt();
        return CompatRecipeRegistry.createRotaryFurnace(output, duration, steam, fluid, inputs, sourceIndex);
    }

    private static List<HbmIngredient> inputs(JsonArray legacyInputs) {
        if (legacyInputs == null) {
            return List.of();
        }
        List<HbmIngredient> inputs = new ArrayList<>();
        for (JsonElement element : legacyInputs) {
            inputs.add(LegacyGenericRecipeFormat.readLegacyRecipeAStack(element.getAsJsonArray()));
        }
        return List.copyOf(inputs);
    }

    private static HbmFluidStack fluidStack(JsonArray legacy) {
        if (legacy == null || legacy.size() < 2) {
            throw new JsonSyntaxException("Legacy rotary furnace fluid stack needs fluid and amount: " + legacy);
        }
        JsonObject object = new JsonObject();
        object.add("fluid", legacy.get(0).deepCopy());
        object.add("amount", legacy.get(1).deepCopy());
        if (legacy.size() > 2) {
            object.add("pressure", legacy.get(2).deepCopy());
        }
        return HbmFluidJsonUtil.readFluidStack(object, "legacy rotary furnace fluid");
    }

    private static MaterialStack materialStack(JsonArray legacy, String name) {
        if (legacy == null || legacy.size() < 2) {
            throw new JsonSyntaxException("Legacy rotary furnace material stack for " + name
                    + " needs material and amount: " + legacy);
        }
        String materialName = legacy.get(0).getAsString();
        NTMMaterial material = materialByName(materialName);
        if (material == null) {
            throw new JsonSyntaxException("Unknown rotary furnace material '" + materialName + "' in " + name);
        }
        int amount = legacy.get(1).getAsInt();
        if (amount <= 0) {
            throw new JsonSyntaxException("Invalid rotary furnace material amount " + amount + " in " + name);
        }
        return new MaterialStack(material, amount);
    }

    private static NTMMaterial materialByName(String name) {
        NTMMaterial material = Mats.matByName.get(name);
        if (material != null) {
            return material;
        }
        for (NTMMaterial candidate : Mats.orderedList) {
            for (String candidateName : candidate.names) {
                if (candidateName.equalsIgnoreCase(name)) {
                    return candidate;
                }
            }
        }
        return null;
    }

    private Path resolveLegacyFile() {
        Path direct = legacyRecipeDir.resolve(LEGACY_FILE);
        if (Files.isRegularFile(direct)) {
            return direct;
        }
        Path template = legacyRecipeDir.resolve("_" + LEGACY_FILE);
        if (Files.isRegularFile(template)) {
            return template;
        }
        return null;
    }

    private static String recipeName(JsonObject legacy, int sourceIndex) {
        String output = legacy.has("output") ? materialName(legacy.getAsJsonArray("output")) : "output";
        String fluid = legacy.has("fluid") ? "_fluid_" + fluidName(legacy.getAsJsonArray("fluid")) : "";
        String input = legacy.has("inputs") ? inputsName(legacy.getAsJsonArray("inputs")) : "no_items";
        String name = sanitizeName(output + fluid + "_from_" + input);
        return name.isBlank() ? "legacy_import_" + sourceIndex : name;
    }

    private static String inputsName(JsonArray inputs) {
        if (inputs == null || inputs.size() == 0) {
            return "no_items";
        }
        List<String> names = new ArrayList<>();
        for (JsonElement element : inputs) {
            names.add(legacyAStackName(element.getAsJsonArray()));
        }
        return String.join("_", names);
    }

    private static String legacyAStackName(JsonArray array) {
        if (array.size() < 2) {
            return "legacy_stack";
        }
        String type = array.get(0).getAsString();
        String id = array.get(1).getAsString();
        String count = array.size() > 2 && array.get(2).getAsInt() != 1 ? "_x" + array.get(2).getAsInt() : "";
        String meta = array.size() > 3 ? "_m" + array.get(3).getAsInt() : "";
        return type + "_" + id + count + meta;
    }

    private static String materialName(JsonArray array) {
        if (array.size() < 2) {
            return "material";
        }
        return "mat_" + array.get(0).getAsString() + "_a" + array.get(1).getAsInt();
    }

    private static String fluidName(JsonArray array) {
        if (array.size() < 2) {
            return "fluid";
        }
        String pressure = array.size() > 2 ? "_p" + array.get(2).getAsInt() : "";
        return array.get(0).getAsString() + "_m" + array.get(1).getAsInt() + pressure;
    }

    private static String sanitizeName(String raw) {
        return raw.toLowerCase(Locale.ROOT)
                .replace(':', '_')
                .replaceAll("[^a-z0-9_./-]", "_")
                .replaceAll("/+", "/");
    }

    private static ResourceLocation uniqueId(ResourceLocation baseId, Map<ResourceLocation, Integer> usedIds) {
        Integer previous = usedIds.putIfAbsent(baseId, 1);
        if (previous == null) {
            return baseId;
        }
        int next = previous + 1;
        ResourceLocation candidate;
        do {
            candidate = new ResourceLocation(baseId.getNamespace(), baseId.getPath() + "_" + next++);
        } while (usedIds.containsKey(candidate));
        usedIds.put(candidate, 1);
        return candidate;
    }

    private static ResourceLocation id(String path) {
        return new ResourceLocation(HbmNtm.MOD_ID, path);
    }

    private static String reportPath(Path path) {
        return path.toString().replace('\\', '/');
    }

    private record ImportReport(int sourceRecipeCount, List<ImportedRecipe> imported, List<ImportFailure> failures) {
    }

    private record ImportedRecipe(ResourceLocation id, JsonObject json) {
    }

    private record ImportFailure(int sourceIndex, ResourceLocation requestedId, String message) {
    }
}
