package com.hbm.ntm.datagen;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.registry.ModItems;
import net.minecraft.data.recipes.FinishedRecipe;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;

import java.util.function.Consumer;

/** Direct WeaponRecipes 57-59 material defaults missing from the old import. */
public final class LegacyWeaponMaterialRecipes extends RecipeProvider {
    private LegacyWeaponMaterialRecipes() {
        super(null);
    }

    @Override
    protected void buildRecipes(Consumer<FinishedRecipe> output) {
        generate(output);
    }

    public static void generate(Consumer<FinishedRecipe> output) {
        casing(output, "casing_shotshell", "plates/gun_metal", "casing_large");
        casing(output, "casing_buckshot", "ingots/any_plastic", "casing_large");
        casing(output, "casing_buckshot_advanced", "ingots/any_plastic", "casing_large_steel");
    }

    private static void casing(Consumer<FinishedRecipe> output, String result, String material, String base) {
        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, item(result), 2)
                .pattern("P")
                .pattern("C")
                .define('P', ItemTags.create(new ResourceLocation("forge", material)))
                .define('C', item(base))
                .unlockedBy("has_casing", has(item(base)))
                .save(output, id("weapon/" + result));
    }

    private static Item item(String name) {
        return ModItems.legacyItem(name).get();
    }

    private static ResourceLocation id(String path) {
        return new ResourceLocation(HbmNtm.MOD_ID, path);
    }
}
