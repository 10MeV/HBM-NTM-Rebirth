package com.hbm.ntm.datagen;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.registry.ModItems;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.recipes.FinishedRecipe;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;

/** Bounded x5896 ItemAutogen NUGGET migration; all defaults are shipped as datapack JSON. */
final class X5896NuggetRecipes {
    private X5896NuggetRecipes() {
    }

    static void addRecipes(Consumer<FinishedRecipe> consumer) {
        for (String material : List.of("titanium", "copper", "tungsten", "aluminium", "boron",
                "sodium", "strontium", "lithium")) {
            ItemLike ingot = material.equals("copper") ? Items.COPPER_INGOT
                    : item(material.equals("lithium") ? "lithium" : "ingot_" + material);
            pair(consumer, material, ingot, "ingot_" + material + "_from_nuggets");
        }
        // Existing explicit nugget families also need the complete 9:1 cycle requested by the user.
        pair(consumer, "desh", item("ingot_desh"), "ingot_desh_from_nuggets");
        pair(consumer, "cobalt", item("ingot_cobalt"), "ingot_cobalt_from_nuggets");
        pair(consumer, "pu_mix", item("ingot_pu_mix"), "ingot_pu_mix_compact");

        // MineralRecipes.addBillet, preserving the 6 nuggets / 1 billet / 2/3 ingot units.
        billet(consumer, "americium_fuel", "billet_americium_fuel_from_fuel_nuggets");
        billet(consumer, "australium_lesser", "billet_australium_lesser_from_nuggets");
        billet(consumer, "australium_greater", "billet_australium_greater_from_nuggets");
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, item("billet_americium_fuel"), 3)
                .pattern("##").define('#', tag("ingots/americium_fuel"))
                .unlockedBy("has_americium_fuel_ingot", has(tag("ingots/americium_fuel")))
                .save(consumer, id("billet_americium_fuel_from_ingots"));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, item("ingot_americium_fuel"), 2)
                .requires(Ingredient.of(tag("billets/americium_fuel")), 3)
                .unlockedBy("has_americium_fuel_billet", has(tag("billets/americium_fuel")))
                .save(consumer, id("ingot_americium_fuel_from_billets"));
    }

    private static void pair(Consumer<FinishedRecipe> consumer, String material, ItemLike ingot, String compactId) {
        String tagMaterial = material.equals("pu_mix") ? "plutonium_rg" : material;
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ingot)
                .pattern("###").pattern("###").pattern("###")
                .define('#', tag("nuggets/" + tagMaterial))
                .unlockedBy("has_" + material + "_nugget", has(tag("nuggets/" + tagMaterial)))
                .save(consumer, id(compactId));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, item("nugget_" + material), 9)
                .requires(tag("ingots/" + tagMaterial))
                .unlockedBy("has_" + material + "_ingot", has(tag("ingots/" + tagMaterial)))
                .save(consumer, id("nugget_" + material + "_from_ingot"));
    }

    private static void billet(Consumer<FinishedRecipe> consumer, String material, String compactId) {
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, item("billet_" + material))
                .pattern("###").pattern("###").define('#', tag("nuggets/" + material))
                .unlockedBy("has_" + material + "_nugget", has(tag("nuggets/" + material)))
                .save(consumer, id(compactId));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, item("nugget_" + material), 6)
                .requires(tag("billets/" + material))
                .unlockedBy("has_" + material + "_billet", has(tag("billets/" + material)))
                .save(consumer, id("nugget_" + material + "_from_billet"));
    }

    private static Item item(String name) {
        return ModItems.legacyItem(name).get();
    }

    private static net.minecraft.advancements.critereon.InventoryChangeTrigger.TriggerInstance has(TagKey<Item> tag) {
        return net.minecraft.advancements.critereon.InventoryChangeTrigger.TriggerInstance.hasItems(
                net.minecraft.advancements.critereon.ItemPredicate.Builder.item().of(tag).build());
    }

    private static TagKey<Item> tag(String path) {
        return TagKey.create(Registries.ITEM, new ResourceLocation("forge", path));
    }

    private static ResourceLocation id(String path) {
        return new ResourceLocation(HbmNtm.MOD_ID, "parts/" + path);
    }
}
