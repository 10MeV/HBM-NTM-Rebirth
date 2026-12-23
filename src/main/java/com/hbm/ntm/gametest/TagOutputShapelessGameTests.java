package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.recipe.TagOutputShapelessRecipe;
import com.hbm.ntm.util.HbmRegistryUtil;
import io.netty.buffer.Unpooled;
import java.util.HashMap;
import java.util.List;
import java.util.stream.Collectors;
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

@GameTestHolder(HbmNtm.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TagOutputShapelessGameTests {
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty")
    public static void nickelRecyclingRemainsOrdinaryAndTracksRemoteOutputTags(GameTestHelper helper) {
        var registry = BuiltInRegistries.ITEM;
        var original = registry.getTags().collect(Collectors.toMap(pair -> pair.getFirst(),
                pair -> pair.getSecond().stream().toList()));
        TagKey<Item> nickel = TagKey.create(Registries.ITEM, new ResourceLocation("forge", "ingots/nickel"));
        var recipe = (TagOutputShapelessRecipe) helper.getLevel().getRecipeManager().byKey(
                new ResourceLocation(HbmNtm.MOD_ID, "parts/rtg_depleted_nickel_recycling")).orElseThrow();
        TagOutputShapelessRecipe remote = roundTrip(recipe);
        try {
            check(!recipe.isSpecial() && !remote.isSpecial(), "ordinary recipes use JEI's vanilla crafting extension");
            ItemStack input = new ItemStack(HbmRegistryUtil.item(new ResourceLocation(HbmNtm.MOD_ID,
                    "pellet_rtg_depleted_nickel")).orElseThrow());
            check(remote.getIngredients().size() == 1 && remote.getIngredients().get(0).test(input),
                    "remote recipe retains depleted nickel input");

            var changed = new HashMap<>(original);
            changed.put(nickel, List.of());
            registry.bindTags(changed);
            Ingredient.invalidateAll();
            assertOutput(helper, recipe, remote, ItemStack.EMPTY);

            changed.put(nickel, List.of(registry.wrapAsHolder(Items.GOLD_INGOT)));
            registry.bindTags(changed);
            Ingredient.invalidateAll();
            assertOutput(helper, recipe, remote, new ItemStack(Items.GOLD_INGOT, 2));

            changed.put(nickel, List.of(registry.wrapAsHolder(Items.COPPER_INGOT)));
            registry.bindTags(changed);
            Ingredient.invalidateAll();
            assertOutput(helper, recipe, remote, new ItemStack(Items.COPPER_INGOT, 2));

            changed.put(nickel, List.of());
            registry.bindTags(changed);
            Ingredient.invalidateAll();
            assertOutput(helper, recipe, remote, ItemStack.EMPTY);
        } finally {
            registry.bindTags(original);
            Ingredient.invalidateAll();
        }
        helper.succeed();
    }

    private static void assertOutput(GameTestHelper helper, TagOutputShapelessRecipe recipe,
            TagOutputShapelessRecipe remote, ItemStack expected) {
        check(ItemStack.matches(recipe.getResultItem(helper.getLevel().registryAccess()), expected),
                "server resolves current output tag");
        check(ItemStack.matches(remote.getResultItem(helper.getLevel().registryAccess()), expected),
                "remote resolves current output tag");
    }

    private static TagOutputShapelessRecipe roundTrip(TagOutputShapelessRecipe recipe) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            var serializer = new TagOutputShapelessRecipe.Serializer();
            serializer.toNetwork(buffer, recipe);
            TagOutputShapelessRecipe copy = serializer.fromNetwork(recipe.getId(), buffer);
            check(copy != null && buffer.readableBytes() == 0, "complete recipe network roundtrip");
            return copy;
        } finally {
            buffer.release();
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
