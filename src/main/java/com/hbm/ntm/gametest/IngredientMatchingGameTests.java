package com.hbm.ntm.gametest;

import com.google.gson.JsonElement;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.recipe.HbmIngredient;
import io.netty.buffer.Unpooled;
import java.util.HashMap;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.common.crafting.IntersectionIngredient;
import net.minecraftforge.common.crafting.StrictNBTIngredient;

@GameTestHolder(HbmNtm.MOD_ID)
@PrefixGameTestTemplate(false)
public final class IngredientMatchingGameTests {
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty")
    public static void ordinaryMatchingDoesNotSerializeIngredients(GameTestHelper helper) {
        CountingIngredient ingredient = new CountingIngredient(new Ingredient.ItemValue(new ItemStack(Items.GOLD_INGOT)));
        HbmIngredient input = HbmIngredient.of(ingredient, 2);
        ItemStack accepted = new ItemStack(Items.GOLD_INGOT, 2);
        ItemStack rejected = new ItemStack(Items.COPPER_INGOT, 2);
        check(input.test(accepted), "first matching call prepares the current cache generation");
        ItemStack[] cached = ingredient.getItems();
        for (int iteration = 0; iteration < 256; iteration++) {
            check(input.test(accepted), "ordinary input still matches");
            check(!input.test(rejected), "different item is rejected");
        }
        check(ingredient.serializations == 0, "matching performs no ingredient JSON serialization");
        check(cached == ingredient.getItems(), "matching reuses expanded candidates");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty")
    public static void tagMatchingRefreshesWithoutSerializing(GameTestHelper helper) {
        var registry = BuiltInRegistries.ITEM;
        var original = registry.getTags().collect(Collectors.toMap(pair -> pair.getFirst(),
                pair -> pair.getSecond().stream().toList()));
        TagKey<Item> tag = tag("matching_member");
        try {
            var current = new HashMap<>(original);
            current.put(tag, List.of());
            registry.bindTags(current);
            Ingredient.invalidateAll();
            CountingIngredient ingredient = new CountingIngredient(new Ingredient.TagValue(tag));
            HbmIngredient input = HbmIngredient.of(ingredient, 1);
            ItemStack gold = new ItemStack(Items.GOLD_INGOT);
            ItemStack copper = new ItemStack(Items.COPPER_INGOT);
            check(!input.test(gold), "unbound tag rejects item");
            current.put(tag, List.of(registry.wrapAsHolder(Items.GOLD_INGOT)));
            registry.bindTags(current);
            Ingredient.invalidateAll();
            check(input.test(gold), "bound tag recovers from empty cached expansion");
            ItemStack[] cached = ingredient.getItems();
            for (int iteration = 0; iteration < 256; iteration++) {
                check(input.test(gold) && !input.test(copper), "tag members remain stable");
            }
            check(cached == ingredient.getItems(), "tag matching reuses expanded candidates");
            current.put(tag, List.of(registry.wrapAsHolder(Items.COPPER_INGOT)));
            registry.bindTags(current);
            Ingredient.invalidateAll();
            check(!input.test(gold) && input.test(copper), "reload replaces previous tag membership");
            check(ingredient.serializations == 0, "tag matching performs no ingredient JSON serialization");
        } finally {
            registry.bindTags(original);
            Ingredient.invalidateAll();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty")
    public static void emptyTagBarrierIsOnlyADisplayPlaceholder(GameTestHelper helper) {
        var registry = BuiltInRegistries.ITEM;
        var original = registry.getTags().collect(Collectors.toMap(pair -> pair.getFirst(),
                pair -> pair.getSecond().stream().toList()));
        TagKey<Item> tag = tag("matching_empty");
        try {
            var current = new HashMap<>(original);
            current.put(tag, List.of());
            registry.bindTags(current);
            Ingredient.invalidateAll();
            ItemStack barrier = new ItemStack(Items.BARRIER);
            HbmIngredient empty = HbmIngredient.of(tag, 1);
            check(!empty.test(barrier), "empty tag does not accept synthetic barrier");
            check(HbmIngredient.of(Items.BARRIER, 1).test(barrier), "explicit barrier item remains valid");
            HbmIngredient union = HbmIngredient.of(Ingredient.fromValues(Stream.of(
                    new Ingredient.TagValue(tag), new Ingredient.ItemValue(barrier))), 1);
            check(union.test(barrier), "explicit barrier alternative remains valid");
            current.put(tag, List.of(registry.wrapAsHolder(Items.BARRIER)));
            registry.bindTags(current);
            Ingredient.invalidateAll();
            check(empty.test(barrier), "explicit barrier tag member remains valid");
        } finally {
            registry.bindTags(original);
            Ingredient.invalidateAll();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty")
    public static void customIngredientPredicatesSurviveNetworkSync(GameTestHelper helper) {
        ItemStack exact = new ItemStack(Items.GOLD_INGOT);
        exact.getOrCreateTag().putInt("grade", 2);
        HbmIngredient input = HbmIngredient.of(IntersectionIngredient.of(
                Ingredient.of(Items.GOLD_INGOT), StrictNBTIngredient.of(exact)), 1);
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            input.toNetwork(buffer);
            HbmIngredient received = HbmIngredient.fromNetwork(buffer);
            check(buffer.readableBytes() == 0, "custom ingredient consumes its complete wire format");
            for (HbmIngredient candidate : List.of(input, received)) {
                check(candidate.test(exact), "intersection accepts matching item and NBT");
                check(!candidate.test(new ItemStack(Items.GOLD_INGOT)), "custom predicate still requires NBT");
                ItemStack additionalNbt = exact.copy();
                additionalNbt.getOrCreateTag().putBoolean("extra", true);
                check(!candidate.test(additionalNbt), "strict NBT remains exact rather than partial");
                check(!candidate.test(new ItemStack(Items.COPPER_INGOT)), "intersection is not rewritten into OR");
            }
        } finally {
            buffer.release();
        }
        helper.succeed();
    }

    private static TagKey<Item> tag(String path) {
        return TagKey.create(Registries.ITEM, new ResourceLocation(HbmNtm.MOD_ID, path));
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final class CountingIngredient extends Ingredient {
        private int serializations;

        private CountingIngredient(Ingredient.Value value) {
            super(Stream.of(value));
        }

        @Override
        public JsonElement toJson() {
            serializations++;
            return super.toJson();
        }
    }
}
