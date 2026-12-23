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
