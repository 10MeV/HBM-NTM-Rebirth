package com.hbm.ntm.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.recipe.HbmItemOutput;
import com.hbm.ntm.recipe.ItemProcessingRecipe;
import com.hbm.ntm.recipe.SilexRecipe;
import com.hbm.ntm.recipe.CrucibleRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import io.netty.buffer.Unpooled;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.common.crafting.conditions.ICondition;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(HbmNtm.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RecipeOutputContextGameTests {
    private static final ResourceLocation OUTPUT_TAG = new ResourceLocation("forge", "nuggets/naquadria");

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty")
    public static void tagOutputsUseCurrentReloadContextAndSurviveNetwork(GameTestHelper helper) throws Exception {
        var id = new ResourceLocation(HbmNtm.MOD_ID, "purex/watznaqadah");
        JsonObject json;
        try (var stream = RecipeOutputContextGameTests.class.getResourceAsStream(
                "/data/" + HbmNtm.MOD_ID + "/recipes/purex/watznaqadah.json")) {
            check(stream != null, "published conditional PUREX recipe");
            json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
        var serializer = new GenericMachineRecipe.Serializer(GenericMachineRecipe.Machine.PUREX);
        // The new reload context is authoritative; registry-bound tags may still be from the previous reload.
        for (Item member : List.of(Items.GOLD_NUGGET, Items.IRON_NUGGET)) {
            var context = context(member);
            check(CraftingHelper.processConditions(json, "conditions", context), "same reload satisfies tag condition");
            var recipe = serializer.fromJson(id, json, context);
            var output = recipe.getItemOutputs().get(0);
            check(output.is(member) && output.getCount() == 12, "current reload chooses first output tag member");
            var buffer = new FriendlyByteBuf(Unpooled.buffer());
            try {
                serializer.toNetwork(buffer, recipe);
                var remote = serializer.fromNetwork(id, buffer);
                var received = remote.getItemOutputs().get(0);
                check(received.is(member) && received.getCount() == 12, "remote retains resolved tag output");
                check(buffer.readableBytes() == 0, "complete wire format");
            } finally { buffer.release(); }
        }
        check(!CraftingHelper.processConditions(json, "conditions", ICondition.IContext.EMPTY),
                "empty new tag disables recipe even if an old registry tag exists");
        try {
            serializer.fromJson(id, json, ICondition.IContext.EMPTY);
            throw new AssertionError("empty new output tag must not fall back to stale registry members");
        } catch (JsonSyntaxException expected) { }

        var weighted = JsonParser.parseString("{\"type\":\"one_of\",\"entries\":[{\"tag\":\"forge:nuggets/naquadria\",\"count\":2,\"weight\":3}]}").getAsJsonObject();
        var entry = HbmItemOutput.fromJson(weighted, context(Items.GOLD_NUGGET)).entries().get(0);
        check(entry.stack().is(Items.GOLD_NUGGET) && entry.stack().getCount() == 2 && entry.weight() == 3,
                "weighted tag outputs use the same context");
        var withIcon = json.deepCopy();
        withIcon.add("icon", JsonParser.parseString("{\"tag\":\"forge:nuggets/naquadria\"}"));
        check(serializer.fromJson(id, withIcon, context(Items.IRON_NUGGET)).getIcon().is(Items.IRON_NUGGET),
                "tag icon uses the same context");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty")
    public static void nonGenericSerializersUseCurrentOutputTagContext(GameTestHelper helper) throws Exception {
        var shredder = resource("shredder/uranium_ore");
        var tagOutput = JsonParser.parseString("{\"tag\":\"forge:nuggets/naquadria\",\"count\":2}").getAsJsonObject();
        shredder.add("output", tagOutput);
        var shredderSerializer = new ItemProcessingRecipe.Serializer(ItemProcessingRecipe.Machine.SHREDDER);
        var silex = resource("silex/dust_uranium");
        var weighted = tagOutput.deepCopy(); weighted.addProperty("weight", 5);
        var outputs = new com.google.gson.JsonArray(); outputs.add(weighted); silex.add("outputs", outputs);
        var silexSerializer = new SilexRecipe.Serializer();
        var crucible = resource("crucible/abronze"); crucible.add("icon", tagOutput.deepCopy());
        var crucibleSerializer = new CrucibleRecipe.Serializer();
        for (Item member : List.of(Items.GOLD_NUGGET, Items.IRON_NUGGET)) {
            var context = context(member);
            var processing = shredderSerializer.fromJson(id("context_shredder"), shredder, context);
            var remoteProcessing = roundTrip(shredderSerializer, processing);
            check(remoteProcessing.outputs().get(0).representativeStack().is(member)
                    && remoteProcessing.outputs().get(0).representativeStack().getCount() == 2,
                    "item processing helper uses context and retains output on wire");
            var weightedRecipe = silexSerializer.fromJson(id("context_silex"), silex, context);
            var remoteWeighted = roundTrip(silexSerializer, weightedRecipe);
            check(remoteWeighted.outputs().get(0).stack().is(member)
                    && remoteWeighted.outputs().get(0).weight() == 5,
                    "SILEX helper uses context and retains weighted output on wire");
            var iconRecipe = crucibleSerializer.fromJson(id("context_crucible"), crucible, context);
            check(roundTrip(crucibleSerializer, iconRecipe).icon().is(member),
                    "non-generic icon uses context and retains it on wire");
        }
        helper.succeed();
    }

    private static JsonObject resource(String path) throws Exception {
        try (var stream = RecipeOutputContextGameTests.class.getResourceAsStream(
                "/data/" + HbmNtm.MOD_ID + "/recipes/" + path + ".json")) {
            check(stream != null, "published recipe " + path);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static ResourceLocation id(String path) { return new ResourceLocation(HbmNtm.MOD_ID, path); }

    private static <T extends Recipe<?>> T roundTrip(RecipeSerializer<T> serializer, T recipe) {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            serializer.toNetwork(buffer, recipe);
            T remote = serializer.fromNetwork(recipe.getId(), buffer);
            check(remote != null && buffer.readableBytes() == 0, "complete non-generic wire format");
            return remote;
        } finally { buffer.release(); }
    }

    private static ICondition.IContext context(Item first) {
        return new ICondition.IContext() {
            @Override
            @SuppressWarnings("unchecked")
            public <T> Map<ResourceLocation, Collection<Holder<T>>> getAllTags(ResourceKey<? extends Registry<T>> registry) {
                if (!registry.equals(Registries.ITEM)) return Map.of();
                return Map.of(OUTPUT_TAG, List.of((Holder<T>) BuiltInRegistries.ITEM.wrapAsHolder(first),
                        (Holder<T>) BuiltInRegistries.ITEM.wrapAsHolder(Items.COPPER_INGOT)));
            }
        };
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
