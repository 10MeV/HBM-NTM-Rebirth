package com.hbm.ntm.datagen;

import com.hbm.items.machine.ItemBreedingRod.BreedingRodType;
import com.hbm.items.machine.ItemBreedingRod.RodFamily;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import java.util.function.Consumer;
import net.minecraft.data.recipes.FinishedRecipe;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;

/** Missing ordinary defaults from RodRecipes, MineralRecipes and WeaponRecipes. */
public final class LegacyRecipeChainRepairs {
    private LegacyRecipeChainRepairs() { }

    public static void generate(Consumer<FinishedRecipe> consumer) {
        // MineralRecipes.java:35-36, 73-79, 91, omitted from the original modern provider.
        for (String[] pair : new String[][] {
                {"dust", "dust_tiny"}, {"powder_coal", "powder_coal_tiny"},
                {"powder_boron", "powder_boron_tiny"}, {"powder_sr90", "powder_sr90_tiny"},
                {"powder_xe135", "powder_xe135_tiny"}, {"powder_cs137", "powder_cs137_tiny"},
                {"powder_i131", "powder_i131_tiny"}, {"ingot_technetium", "nugget_technetium"},
                {"ingot_am_mix", "nugget_am_mix"}}) {
            ShapedRecipeBuilder.shaped(RecipeCategory.MISC, item(pair[0]))
                    .pattern("###").pattern("###").pattern("###").define('#', item(pair[1]))
                    .unlockedBy("has_ingredient", net.minecraft.advancements.critereon.InventoryChangeTrigger.TriggerInstance.hasItems(item(pair[1])))
                    .save(consumer, id("parts/" + pair[0] + "_compact"));
            ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, item(pair[1]), 9).requires(item(pair[0]))
                    .unlockedBy("has_ingredient", net.minecraft.advancements.critereon.InventoryChangeTrigger.TriggerInstance.hasItems(item(pair[0])))
                    .save(consumer, id("parts/" + pair[1] + "_unpack"));
        }
        // RodRecipes.java:64-66. Rod items supply the corresponding empty rod remainder.
        for (RodFamily family : RodFamily.values()) {
            int count = switch (family) { case SINGLE -> 1; case DUAL -> 2; case QUAD -> 4; };
            String rod = family.registryName(BreedingRodType.TRITIUM);
            ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, item("cell_tritium"), count)
                    .requires(item(rod)).requires(item("cell_empty"), count)
                    .unlockedBy("has_tritium_rod", net.minecraft.advancements.critereon.InventoryChangeTrigger.TriggerInstance.hasItems(item(rod)))
                    .save(consumer, id("parts/cell_tritium_from_" + rod));
        }
        // MineralRecipes.java:107, the ordinary fallout dust-to-layer workbench recipe.
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.FALLOUT.get(), 2)
                .pattern("##").define('#', item("fallout"))
                .unlockedBy("has_fallout", net.minecraft.advancements.critereon.InventoryChangeTrigger.TriggerInstance.hasItems(item("fallout")))
                .save(consumer, id("parts/fallout_layers"));
        // WeaponRecipes.java:221. This is ammunition assembly content, not boss content.
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, item("assembly_nuke"))
                .pattern(" WP").pattern("SEP").pattern(" WP")
                .define('W', ItemTags.create(new ResourceLocation("forge", "wires/gold")))
                .define('P', ItemTags.create(new ResourceLocation("forge", "plates/weapon_steel")))
                .define('S', ItemTags.create(new ResourceLocation("forge", "shells/weapon_steel")))
                .define('E', item("ball_tatb"))
                .unlockedBy("has_tatb", net.minecraft.advancements.critereon.InventoryChangeTrigger.TriggerInstance.hasItems(item("ball_tatb")))
                .save(consumer, id("parts/assembly_nuke"));
    }

    private static Item item(String name) {
        var item = ModItems.legacyItem(name);
        if (item == null) throw new IllegalStateException("Missing recipe item " + name);
        return item.get();
    }

    private static ResourceLocation id(String path) { return new ResourceLocation(HbmNtm.MOD_ID, path); }
}
