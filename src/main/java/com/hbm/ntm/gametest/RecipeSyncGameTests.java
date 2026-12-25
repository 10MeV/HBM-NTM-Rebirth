package com.hbm.ntm.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.util.HbmRegistryUtil;
import com.hbm.ntm.recipe.RecipeIngredientSync;
import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundUpdateRecipesPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.TagsUpdatedEvent;

@GameTestHolder(HbmNtm.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RecipeSyncGameTests {
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty")
    public static void legacyFurnaceSourceContractsLoadAndSync(GameTestHelper helper) {
        var level = helper.getLevel();
        int checked = 0;
        for (var entry : JsonParser.parseString(SmeltingSourceFixtures.JSON).getAsJsonArray()) {
            var expected = entry.getAsJsonObject();
            var input = new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation(
                    expected.getAsJsonObject("input").get("item").getAsString())));
            check(!input.isEmpty(), "source furnace input registered: " + entry);
            var container = new net.minecraft.world.SimpleContainer(input);
            var candidates = level.getRecipeManager().getRecipesFor(
                    net.minecraft.world.item.crafting.RecipeType.SMELTING, container, level);
            check(!candidates.isEmpty(), "source input has ordinary furnace recipe: " + input);
            for (var recipe : candidates) {
                var output = expected.getAsJsonObject("output");
                var expectedItem = BuiltInRegistries.ITEM.get(new ResourceLocation(output.get("item").getAsString()));
                for (var current : List.of(recipe, roundTrip(recipe))) {
                    var result = current.assemble(container, level.registryAccess());
                    check(result.is(expectedItem) && result.getCount() == output.get("count").getAsInt(),
                            "source furnace output and wire count " + recipe.getId());
                    check(current.getCookingTime() == 200
                                    && current.getExperience() == expected.get("experience").getAsFloat(),
                            "source furnace time and XP " + recipe.getId());
                    check(current.getType() == net.minecraft.world.item.crafting.RecipeType.SMELTING,
                            "ordinary furnace and JEI type " + recipe.getId());
                    check(com.hbm.ntm.recipe.RecipeDisplayStacks.hasResolvedInputs(current),
                            "JEI retains resolved input " + recipe.getId());
                    if (output.has("hot") && com.hbm.ntm.item.HotItem.isHotItem(result)) {
                        check(com.hbm.ntm.item.HotItem.heatRatio(result) == 1.0D,
                                "source full heat retained " + recipe.getId());
                    }
                }
            }
            checked++;
        }
        check(checked == 138, "complete in-scope source table, including ten steel-dusted variants");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty")
    public static void rpaAndBlueprintDatagenMatchesPublishedDefaults(GameTestHelper helper) throws Exception {
        var generated = new HashMap<ResourceLocation, net.minecraft.data.recipes.FinishedRecipe>();
        java.util.function.Consumer<net.minecraft.data.recipes.FinishedRecipe> sink = r -> generated.put(r.getId(), r);
        var wrap = Class.forName("com.hbm.ntm.datagen.CommonRecipeIngredientTags")
                .getDeclaredMethod("wrap", java.util.function.Consumer.class);
        wrap.setAccessible(true);
        var method = com.hbm.ntm.datagen.HbmRecipeProvider.class.getDeclaredMethod(
                "precassRecipes", java.util.function.Consumer.class);
        method.setAccessible(true);
        method.invoke(null, wrap.invoke(null, sink));
        for (String name : List.of("blueprints", "beigeprints", "rpahelmet", "rpaplate", "rpalegs", "rpaboots")) {
            String path = "precass/" + name;
            var actual = generated.get(id(path)).serializeRecipe();
            check(actual.equals(json(path)), "datagen differs from published " + path + " generated=" + actual);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty")
    public static void furnaceCountDatagenMatchesPublishedDefaults(GameTestHelper helper) throws Exception {
        var generated = new HashMap<ResourceLocation, net.minecraft.data.recipes.FinishedRecipe>();
        java.util.function.Consumer<net.minecraft.data.recipes.FinishedRecipe> sink = r -> generated.put(r.getId(), r);
        var normalizer = Class.forName("com.hbm.ntm.datagen.CommonRecipeIngredientTags")
                .getDeclaredMethod("wrap", java.util.function.Consumer.class);
        normalizer.setAccessible(true);
        var wrapped = normalizer.invoke(null, sink);
        for (String name : List.of("legacySmeltingRecipes", "hotSmeltingRecipes")) {
            var method = com.hbm.ntm.datagen.HbmRecipeProvider.class.getDeclaredMethod(
                    name, java.util.function.Consumer.class);
            method.setAccessible(true);
            method.invoke(null, wrapped);
        }
        int checked = 0;
        for (var entry : generated.entrySet()) {
            var recipe = entry.getValue();
            var json = recipe.serializeRecipe();
            var output = json.get("result");
            boolean counted = output.isJsonObject() && output.getAsJsonObject().has("count")
                    && output.getAsJsonObject().get("count").getAsInt() > 1;
            var path = entry.getKey().getPath();
            if (!counted && !path.endsWith("plant_flower_tobacco_to_plant_item_tobacco")
                    && !path.endsWith("hot_meteorite_sword")) continue;
            // Compare the JSON that datagen writes. Gson's in-memory Float 0.1F
            // promotes differently from a parsed decimal 0.1 during equals().
            check(JsonParser.parseString(json.toString()).equals(json(path)),
                    "datagen equals shipped count/ingredient/XP defaults: " + path + " generated=" + json);
            if (counted) check(recipe.serializeAdvancement() != null, "recipe-book unlock retained " + path);
            checked++;
        }
        check(checked == 31, "all 31 restored defaults checked against datagen");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", timeoutTicks = 20)
    public static void ordinaryFurnaceSmeltsFullCountsAndWaitsForCapacity(GameTestHelper helper) {
        var level = helper.getLevel();
        int index = 0;
        for (String path : List.of("crystal_iron", "crystal_redstone", "crystal_trixite", "ore_meteor_copper")) {
            var pos = helper.absolutePos(new net.minecraft.core.BlockPos(index++ * 2, 2, 0));
            var state = net.minecraft.world.level.block.Blocks.FURNACE.defaultBlockState();
            level.setBlockAndUpdate(pos, state);
            var furnace = (net.minecraft.world.level.block.entity.FurnaceBlockEntity) level.getBlockEntity(pos);
            var input = new ItemStack(item(path), 3);
            var recipe = level.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.SMELTING,
                    new net.minecraft.world.SimpleContainer(input), level).orElseThrow();
            var result = recipe.getResultItem(level.registryAccess());
            int count = result.getCount();
            furnace.setItem(0, input);
            furnace.setItem(1, new ItemStack(Items.COAL));
            furnace.setItem(2, result.copyWithCount(64 - count + 1));
            for (int tick = 0; tick < 220; tick++) {
                net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity.serverTick(level, pos, state, furnace);
            }
            check(furnace.getItem(0).getCount() == 3 && furnace.getItem(2).getCount() == 64 - count + 1,
                    "insufficient output capacity consumes no input " + path);
            furnace.setItem(2, result.copyWithCount(64 - count));
            for (int tick = 0; tick < 200; tick++) {
                net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity.serverTick(level, pos, state, furnace);
            }
            check(furnace.getItem(0).getCount() == 2 && furnace.getItem(2).getCount() == 64,
                    "one input produces complete stack at exact capacity " + path);
            furnace.setItem(2, ItemStack.EMPTY);
            for (int tick = 0; tick < 400; tick++) {
                net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity.serverTick(level, pos, state, furnace);
            }
            check(furnace.getItem(0).isEmpty() && furnace.getItem(2).getCount() == count * 2,
                    "empty and existing outputs both receive full counts " + path);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty")
    public static void acidizerCompatRequiresDustAndResolvedDisplayInputs(GameTestHelper helper) {
        var registry = BuiltInRegistries.ITEM;
        var original = tags();
        var serializer = new com.hbm.ntm.recipe.ItemProcessingRecipe.Serializer(
                com.hbm.ntm.recipe.ItemProcessingRecipe.Machine.CRYSTALLIZER);
        try {
            for (String name : List.of("white_phosphorus_dust", "cinnabar_dust")) {
                String path = "crystallizer/" + name;
                var json = json(path);
                var tagId = new ResourceLocation(json.getAsJsonObject("input")
                        .getAsJsonObject("ingredient").get("tag").getAsString());
                var tag = TagKey.create(net.minecraft.core.registries.Registries.ITEM, tagId);
                var empty = new HashMap<>(original);
                empty.put(tag, List.of());
                registry.bindTags(empty);
                Ingredient.invalidateAll();
                check(!net.minecraftforge.common.crafting.CraftingHelper.processConditions(json, "conditions",
                        net.minecraftforge.common.crafting.conditions.ICondition.IContext.EMPTY),
                        "missing compat dust disables recipe " + path);
                check(helper.getLevel().getRecipeManager().byKey(id(path)).isEmpty(),
                        "default datapack does not publish fluid-only compat recipe " + path);
                var recipe = serializer.fromJson(id(path), json);
                check(!com.hbm.ntm.recipe.RecipeDisplayStacks.hasResolvedInputs(recipe),
                        "JEI rejects unresolved compat input " + path);
                check(!recipe.matches(ItemStack.EMPTY) && !recipe.matches(new ItemStack(Items.BARRIER))
                        && !recipe.matches(new ItemStack(Items.DIRT)), "missing dust cannot match " + path);
                var populated = new HashMap<>(empty);
                populated.put(tag, List.of(registry.wrapAsHolder(Items.GOLD_INGOT)));
                registry.bindTags(populated);
                Ingredient.invalidateAll();
                var context = new net.minecraftforge.common.crafting.conditions.ICondition.IContext() {
                    @Override
                    @SuppressWarnings("unchecked")
                    public <T> Map<ResourceLocation, java.util.Collection<Holder<T>>> getAllTags(
                            net.minecraft.resources.ResourceKey<? extends net.minecraft.core.Registry<T>> key) {
                        return key.equals(net.minecraft.core.registries.Registries.ITEM)
                                ? Map.of(tagId, List.of((Holder<T>) registry.wrapAsHolder(Items.GOLD_INGOT)))
                                : Map.of();
                    }
                };
                check(net.minecraftforge.common.crafting.CraftingHelper.processConditions(json, "conditions", context),
                        "current reload with dust enables recipe " + path);
                var copy = roundTrip(recipe);
                for (var current : List.of(recipe, copy)) {
                    check(com.hbm.ntm.recipe.RecipeDisplayStacks.hasResolvedInputs(current),
                            "real compat input remains visible locally and remotely " + path);
                    var fluid = current.fluidInput().orElseThrow();
                    check(current.matches(new ItemStack(Items.GOLD_INGOT), fluid.type()), "real dust matches " + path);
                    check(!current.matches(new ItemStack(Items.GOLD_INGOT), com.hbm.ntm.fluid.HbmFluids.WATER),
                            "wrong fluid rejected " + path);
                    check(fluid.amount() == 50 && current.duration() == 100, "source processing values " + path);
                }
                var union = com.hbm.ntm.recipe.HbmIngredient.of(Ingredient.fromJson(JsonParser.parseString(
                        "[{\"tag\":\"hbm_ntm_rebirth:absent_compat_dust\"},{\"item\":\"minecraft:gold_ingot\"}]")), 1);
                check(union.hasDisplayStacks() && union.test(new ItemStack(Items.GOLD_INGOT)),
                        "empty OR alternative does not invalidate real input");
            }
        } finally {
            registry.bindTags(original);
            Ingredient.invalidateAll();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty")
    public static void auditLoadedMachineRecipesForUnresolvedInputs(GameTestHelper helper) {
        var counts = new java.util.TreeMap<String, Integer>();
        for (Recipe<?> recipe : helper.getLevel().getRecipeManager().getRecipes()) {
            if (!recipe.getId().getNamespace().equals(HbmNtm.MOD_ID)) continue;
            if (recipe.getType() == net.minecraft.world.item.crafting.RecipeType.CRAFTING) continue;
            if (com.hbm.ntm.recipe.RecipeDisplayStacks.hasResolvedInputs(recipe)) continue;
            counts.merge(recipe.getId().getPath().split("/")[0], 1, Integer::sum);
            HbmNtm.LOGGER.info("Unresolved recipe input audit: {}", recipe.getId());
        }
        HbmNtm.LOGGER.info("Unresolved recipe input audit totals: {}", counts);
        int fluidOnly = 0;
        for (Recipe<?> recipe : helper.getLevel().getRecipeManager().getRecipes()) {
            if ((recipe instanceof com.hbm.ntm.recipe.MixerRecipe
                    || recipe instanceof com.hbm.ntm.recipe.PyroOvenRecipe)
                    && recipe.getIngredients().isEmpty()) {
                check(com.hbm.ntm.recipe.RecipeDisplayStacks.hasResolvedInputs(recipe),
                        "real fluid-only processing remains visible " + recipe.getId());
                fluidOnly++;
            }
        }
        check(fluidOnly > 0, "audit covers existing fluid-only processing recipes");
        var crystal = com.hbm.ntm.recipe.ItemProcessingRecipe.Machine.CRYSTALLIZER;
        for (var recipe : helper.getLevel().getRecipeManager().getAllRecipesFor(crystal.type())) {
            check(com.hbm.ntm.recipe.RecipeDisplayStacks.hasResolvedInputs(recipe),
                    "every shipped acidizer recipe has a real item input: " + recipe.getId());
            check(!recipe.matches(ItemStack.EMPTY), "acidizer never works with fluid alone " + recipe.getId());
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty")
    public static void forgeSyncEventRefreshesWorkbenchPacketAfterTagBinding(GameTestHelper helper) {
        var registry = BuiltInRegistries.ITEM;
        var original = tags();
        var server = helper.getLevel().getServer();
        var recipes = server.getRecipeManager().getRecipes();
        try {
            var empty = new HashMap<>(original);
            empty.replaceAll((tag, members) -> List.of());
            registry.bindTags(empty);
            MinecraftForge.EVENT_BUS.post(new TagsUpdatedEvent(server.registryAccess(), false, false));
            for (Recipe<?> recipe : recipes) {
                for (Ingredient input : recipe.getIngredients()) {
                    RecipeIngredientSync.refresh(input);
                    input.getItems();
                }
            }
            registry.bindTags(original);
            MinecraftForge.EVENT_BUS.post(new TagsUpdatedEvent(server.registryAccess(), false, false));
            MinecraftForge.EVENT_BUS.post(new OnDatapackSyncEvent(server.getPlayerList(), null));
            FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
            try {
                new ClientboundUpdateRecipesPacket(recipes).write(buffer);
                var packet = new ClientboundUpdateRecipesPacket(buffer);
                check(buffer.readableBytes() == 0, "native recipe packet is consumed completely");
                check(packet.getRecipes().size() == recipes.size(), "native packet retains every recipe");
                for (String path : List.of("rbmk/rbmk_rod_mod", "rbmk/rbmk_rod_reasim_mod", "rbmk/rbmk_moderator")) {
                    var received = packet.getRecipes().stream().filter(recipe -> recipe.getId().equals(id(path)))
                            .findFirst().orElseThrow();
                    check(received.getIngredients().stream().anyMatch(input ->
                            input.test(new ItemStack(item("block_graphite")))), "Forge event refreshes graphite " + path);
                }
            } finally {
                buffer.release();
            }
        } finally {
            registry.bindTags(original);
            MinecraftForge.EVENT_BUS.post(new TagsUpdatedEvent(server.registryAccess(), false, false));
            RecipeIngredientSync.prepare(recipes);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty")
    public static void graphiteWorkbenchRecipesRecoverAfterTagBinding(GameTestHelper helper) {
        for (String path : List.of("rbmk/rbmk_rod_mod", "rbmk/rbmk_rod_reasim_mod", "rbmk/rbmk_moderator")) {
            ShapedRecipe recipe = primedBeforeTags(() -> RecipeSerializer.SHAPED_RECIPE.fromJson(id(path), json(path)));
            ShapedRecipe copy = roundTrip(recipe);
            check(copy.getIngredients().size() == recipe.getIngredients().size(), "grid dimensions " + path);
            check(copy.getResultItem(helper.getLevel().registryAccess()).is(item(path.substring(path.lastIndexOf('/') + 1))),
                    "workbench output " + path);
            check(copy.getIngredients().stream().anyMatch(input -> input.test(new ItemStack(item("block_graphite")))),
                    "remote workbench includes real graphite " + path);
            assertInputs(recipe, copy, path);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty")
    public static void uraniumProcessingRecipesRecoverAfterTagBinding(GameTestHelper helper) {
        for (String path : List.of("centrifuge/uranium_ore", "crystallizer/uranium_ore", "shredder/uranium_ore",
                "crucible_smelting/ore_uranium", "arc_furnace/custom_smeltable/ore_uranium",
                "smelting/ore_uranium_to_ingot_uranium")) {
            Recipe<?> loaded = helper.getLevel().getRecipeManager().byKey(id(path)).orElseThrow();
            Recipe<?> recipe = primedBeforeTags(() -> loaded.getSerializer().fromJson(id(path), json(path)));
            Recipe<?> copy = roundTrip(recipe);
            assertInputs(recipe, copy, path);
            check(inputs(copy).stream().anyMatch(input -> input.test(new ItemStack(item("ore_uranium")))),
                    "remote processing accepts uranium ore " + path);
            check(ItemStack.matches(loaded.getResultItem(helper.getLevel().registryAccess()),
                    copy.getResultItem(helper.getLevel().registryAccess())), "processing output " + path);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty")
    public static void ingredientItemExpansionRefreshesOnlyAfterInvalidation(GameTestHelper helper) {
        var registry = BuiltInRegistries.ITEM;
        var original = tags();
        var tag = TagKey.create(net.minecraft.core.registries.Registries.ITEM, id("recipe_sync_member"));
        try {
            var first = new HashMap<>(original);
            first.put(tag, List.of(registry.wrapAsHolder(Items.GOLD_INGOT)));
            registry.bindTags(first);
            Ingredient.invalidateAll();
            Ingredient input = Ingredient.of(tag);
            RecipeIngredientSync.refresh(input);
            ItemStack[] initial = input.getItems();
            check(initial.length == 1 && initial[0].is(Items.GOLD_INGOT), "initial member");
            check(initial == input.getItems(), "unchanged generation keeps cached array");
            var second = new HashMap<>(first);
            second.put(tag, List.of(registry.wrapAsHolder(Items.COPPER_INGOT)));
            registry.bindTags(second);
            Ingredient.invalidateAll();
            RecipeIngredientSync.refresh(input);
            ItemStack[] refreshed = input.getItems();
            check(refreshed.length == 1 && refreshed[0].is(Items.COPPER_INGOT), "new member replaces stale member");
            check(refreshed == input.getItems(), "new generation stabilizes without repeated rebuilding");
            check(!input.test(new ItemStack(Items.GOLD_INGOT)), "old member no longer matches");
        } finally {
            registry.bindTags(original);
            Ingredient.invalidateAll();
        }
        helper.succeed();
    }

    private static <T extends Recipe<?>> T primedBeforeTags(Supplier<T> factory) {
        var registry = BuiltInRegistries.ITEM;
        var original = tags();
        T recipe;
        try {
            var empty = new HashMap<>(original);
            empty.replaceAll((tag, members) -> List.of());
            registry.bindTags(empty);
            Ingredient.invalidateAll();
            recipe = factory.get();
            inputs(recipe).forEach(Ingredient::getItems);
        } finally {
            registry.bindTags(original);
            Ingredient.invalidateAll();
        }
        RecipeIngredientSync.prepare(List.of(recipe));
        return recipe;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static <T extends Recipe<?>> T roundTrip(T recipe) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            RecipeSerializer serializer = recipe.getSerializer();
            serializer.toNetwork(buffer, recipe);
            T copy = (T) serializer.fromNetwork(recipe.getId(), buffer);
            check(copy != null && buffer.readableBytes() == 0, "complete recipe wire format " + recipe.getId());
            return copy;
        } finally {
            buffer.release();
        }
    }

    private static void assertInputs(Recipe<?> recipe, Recipe<?> copy, String path) {
        check(inputs(copy).size() == inputs(recipe).size(), "ingredient count " + path);
        for (int slot = 0; slot < inputs(recipe).size(); slot++) {
            Ingredient source = inputs(recipe).get(slot);
            Ingredient received = inputs(copy).get(slot);
            for (ItemStack stack : source.getItems()) {
                check(!stack.is(Items.BARRIER), "server retains no empty-tag placeholder " + path);
                check(received.test(stack), "remote ingredient retains " + stack + " in " + path);
            }
            for (ItemStack stack : received.getItems()) check(!stack.is(Items.BARRIER), "remote placeholder " + path);
        }
    }

    private static List<Ingredient> inputs(Recipe<?> recipe) {
        return recipe instanceof com.hbm.ntm.recipe.CrucibleSmeltingRecipe crucible
                ? List.of(crucible.input().ingredient()) : recipe.getIngredients();
    }

    private static Map<TagKey<Item>, List<Holder<Item>>> tags() {
        return BuiltInRegistries.ITEM.getTags().collect(Collectors.toMap(pair -> pair.getFirst(),
                pair -> pair.getSecond().stream().toList()));
    }

    private static JsonObject json(String path) {
        try (var stream = RecipeSyncGameTests.class.getResourceAsStream(
                "/data/" + HbmNtm.MOD_ID + "/recipes/" + path + ".json")) {
            check(stream != null, "published recipe " + path);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException exception) {
            throw new AssertionError(exception);
        }
    }

    private static ResourceLocation id(String path) { return new ResourceLocation(HbmNtm.MOD_ID, path); }
    private static Item item(String path) { return HbmRegistryUtil.item(id(path)).orElseThrow(); }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
