package com.hbm.ntm.datagen;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.hbm.inventory.material.MaterialShapes;
import com.hbm.inventory.material.Mats;
import com.hbm.inventory.material.Mats.MaterialStack;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.item.FoundryScrapsItem;
import com.hbm.ntm.recipe.HbmFluidContainerIngredient;
import com.hbm.ntm.recipe.ModRecipes;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.util.HbmRegistryUtil;
import java.util.function.Consumer;
import net.minecraft.data.recipes.FinishedRecipe;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.block.Blocks;
import org.jetbrains.annotations.Nullable;

/** Unconditional 1.7.10 PowderRecipes and MineralRecipes defaults missing from the workbench table. */
public final class LegacyPowderAndFuelRecipes {
    private LegacyPowderAndFuelRecipes() { }

    public static void generate(Consumer<FinishedRecipe> consumer) {
        // PowderRecipes.java:28
        mix(consumer, "ballistite", new ItemStack(item("ballistite"), 3),
                Ingredient.of(Items.GUNPOWDER), tag("dusts/saltpeter"), Ingredient.of(Items.SUGAR));
        // PowderRecipes.java:29
        mix(consumer, "ball_dynamite", new ItemStack(item("ball_dynamite"), 2),
                tag("dusts/saltpeter"), Ingredient.of(Items.SUGAR), Ingredient.of(Blocks.SAND), tag("tools/chemistry_sets"));
        // PowderRecipes.java:30
        mix(consumer, "ball_tnt", new ItemStack(item("ball_tnt"), 4),
                HbmFluidContainerIngredient.of(HbmFluids.AROMATICS, 1000), tag("dusts/saltpeter"), tag("tools/chemistry_sets"));
        // PowderRecipes.java:31
        mix(consumer, "ingot_c4", new ItemStack(item("ingot_c4"), 4),
                HbmFluidContainerIngredient.of(HbmFluids.UNSATURATEDS, 1000), tag("dusts/saltpeter"), tag("tools/chemistry_sets"));
        // PowderRecipes.java:32
        mix(consumer, "powder_semtex_mix_from_cordite", new ItemStack(item("powder_semtex_mix"), 3),
                Ingredient.of(item("solid_fuel")), Ingredient.of(item("cordite")), tag("dusts/saltpeter"));
        // PowderRecipes.java:33
        mix(consumer, "powder_semtex_mix_from_ballistite", new ItemStack(item("powder_semtex_mix"), 1),
                Ingredient.of(item("solid_fuel")), Ingredient.of(item("ballistite")), tag("dusts/saltpeter"));
        // PowderRecipes.java:34
        mix(consumer, "clay_ball_from_dust", new ItemStack(Items.CLAY_BALL, 4),
                tag("sand"), Ingredient.of(item("dust")), Ingredient.of(item("dust")), HbmFluidContainerIngredient.of(HbmFluids.WATER, 1000));
        // PowderRecipes.java:35
        mix(consumer, "clay_ball_from_clay", new ItemStack(Items.CLAY_BALL, 4),
                Ingredient.of(Blocks.CLAY));
        // PowderRecipes.java:36
        mix(consumer, "powder_cement", new ItemStack(item("powder_cement"), 4),
                tag("dusts/limestone"), Ingredient.of(Items.CLAY_BALL), Ingredient.of(Items.CLAY_BALL), Ingredient.of(Items.CLAY_BALL));
        // PowderRecipes.java:40
        mix(consumer, "powder_bakelite", new ItemStack(item("powder_bakelite"), 2),
                HbmFluidContainerIngredient.of(HbmFluids.AROMATICS, 1000), HbmFluidContainerIngredient.of(HbmFluids.PETROLEUM, 1000), tag("tools/chemistry_sets"));
        // PowderRecipes.java:43
        mix(consumer, "gunpowder_from_coal", new ItemStack(Items.GUNPOWDER, 3),
                tag("dusts/sulfur"), tag("dusts/saltpeter"), tag("gems/coal"));
        // PowderRecipes.java:44
        mix(consumer, "gunpowder_from_charcoal", new ItemStack(Items.GUNPOWDER, 3),
                tag("dusts/sulfur"), tag("dusts/saltpeter"), Ingredient.of(Items.CHARCOAL));
        // PowderRecipes.java:49
        mix(consumer, "powder_power", new ItemStack(item("powder_power"), 3),
                tag("dusts/glowstone"), tag("dusts/diamond"), tag("dusts/magnetized_tungsten"));
        // PowderRecipes.java:50
        mix(consumer, "powder_nitan_mix_from_neptunium", new ItemStack(item("powder_nitan_mix"), 6),
                tag("dusts/neptunium237"), tag("dusts/iodine"), tag("dusts/thorium232"), tag("dusts/astatine"), tag("dusts/neodymium"), tag("dusts/caesium"));
        // PowderRecipes.java:51
        mix(consumer, "powder_nitan_mix_from_strontium", new ItemStack(item("powder_nitan_mix"), 6),
                tag("dusts/strontium"), tag("dusts/cobalt"), tag("dusts/bromine"), tag("dusts/tennessine"), tag("dusts/niobium"), tag("dusts/cerium"));
        // PowderRecipes.java:52
        mix(consumer, "powder_spark_mix", new ItemStack(item("powder_spark_mix"), 3),
                tag("dusts/workers_alloy"), tag("dusts/euphemium"), Ingredient.of(item("powder_power")));
        // PowderRecipes.java:53
        mix(consumer, "powder_meteorite_from_dusts", new ItemStack(item("powder_meteorite"), 4),
                tag("dusts/iron"), tag("dusts/copper"), tag("dusts/lithium"), tag("dusts/quartz"));
        // PowderRecipes.java:56
        mix(consumer, "powder_desh_mix_from_tiny_dusts", new ItemStack(item("powder_desh_mix"), 1),
                tag("tiny_dusts/boron"), tag("tiny_dusts/boron"), tag("tiny_dusts/lanthanum"), tag("tiny_dusts/lanthanum"), tag("tiny_dusts/cerium"), tag("tiny_dusts/cobalt"), tag("tiny_dusts/lithium"), tag("tiny_dusts/neodymium"), tag("tiny_dusts/niobium"));
        // PowderRecipes.java:57
        mix(consumer, "powder_desh_mix_from_dusts", new ItemStack(item("powder_desh_mix"), 9),
                tag("dusts/boron"), tag("dusts/boron"), tag("dusts/lanthanum"), tag("dusts/lanthanum"), tag("dusts/cerium"), tag("dusts/cobalt"), tag("dusts/lithium"), tag("dusts/neodymium"), tag("dusts/niobium"));
        // PowderRecipes.java:61
        mix(consumer, "scraps_mingrade_from_dusts", FoundryScrapsItem.create(new MaterialStack(Mats.MAT_MINGRADE, MaterialShapes.INGOT.q(2))),
                tag("dusts/copper"), tag("dusts/redstone"));
        // PowderRecipes.java:62
        mix(consumer, "scraps_magnetized_tungsten", FoundryScrapsItem.create(new MaterialStack(Mats.MAT_MAGTUNG, MaterialShapes.INGOT.q(1))),
                tag("dusts/tungsten"), tag("nuggets/schrabidium"));
        // PowderRecipes.java:63
        mix(consumer, "scraps_tcalloy", FoundryScrapsItem.create(new MaterialStack(Mats.MAT_TCALLOY, MaterialShapes.INGOT.q(1))),
                tag("dusts/steel"), tag("nuggets/technetium99"));
        // PowderRecipes.java:64
        mix(consumer, "scraps_steel", FoundryScrapsItem.create(new MaterialStack(Mats.MAT_STEEL, MaterialShapes.INGOT.q(1))),
                tag("dusts/iron"), tag("dusts/coal"));
        // PowderRecipes.java:65
        mix(consumer, "scraps_steel_batch", FoundryScrapsItem.create(new MaterialStack(Mats.MAT_STEEL, MaterialShapes.INGOT.q(4))),
                tag("dusts/iron"), tag("dusts/iron"), tag("dusts/iron"), tag("dusts/iron"), tag("dusts/coal"), tag("dusts/coal"), tag("dusts/coal"), tag("dusts/coal"));
        // PowderRecipes.java:67
        mix(consumer, "powder_flux_from_charcoal", new ItemStack(item("powder_flux"), 1),
                Ingredient.of(Items.CHARCOAL), tag("sand"));
        // PowderRecipes.java:68
        mix(consumer, "powder_flux_from_coal", new ItemStack(item("powder_flux"), 2),
                tag("dusts/coal"), tag("sand"));
        // PowderRecipes.java:69
        mix(consumer, "powder_flux_from_fluorite", new ItemStack(item("powder_flux"), 4),
                tag("dusts/fluorite"), tag("sand"));
        // PowderRecipes.java:70
        mix(consumer, "powder_flux_from_lead_sulfur", new ItemStack(item("powder_flux"), 8),
                tag("dusts/lead"), tag("dusts/sulfur"), tag("sand"));
        // PowderRecipes.java:71
        mix(consumer, "powder_flux_from_limestone", new ItemStack(item("powder_flux"), 12),
                tag("dusts/limestone"), tag("sand"));
        // PowderRecipes.java:72
        mix(consumer, "powder_flux_from_calcium", new ItemStack(item("powder_flux"), 12),
                tag("dusts/calcium"), tag("sand"));
        // PowderRecipes.java:73
        mix(consumer, "powder_flux_from_borax", new ItemStack(item("powder_flux"), 16),
                tag("dusts/borax"), tag("sand"));
        // PowderRecipes.java:88
        mix(consumer, "chemical_dye_gray_mix", new ItemStack(item("chemical_dye_gray"), 2),
                Ingredient.of(item("chemical_dye_black")), Ingredient.of(item("chemical_dye_white")));
        // PowderRecipes.java:89
        mix(consumer, "chemical_dye_silver_mix", new ItemStack(item("chemical_dye_silver"), 2),
                Ingredient.of(item("chemical_dye_gray")), Ingredient.of(item("chemical_dye_white")));
        // PowderRecipes.java:90
        mix(consumer, "chemical_dye_orange_mix", new ItemStack(item("chemical_dye_orange"), 2),
                Ingredient.of(item("chemical_dye_red")), Ingredient.of(item("chemical_dye_yellow")));
        // PowderRecipes.java:91
        mix(consumer, "chemical_dye_lime_mix", new ItemStack(item("chemical_dye_lime"), 2),
                Ingredient.of(item("chemical_dye_green")), Ingredient.of(item("chemical_dye_white")));
        // PowderRecipes.java:92
        mix(consumer, "chemical_dye_cyan_mix", new ItemStack(item("chemical_dye_cyan"), 2),
                Ingredient.of(item("chemical_dye_blue")), Ingredient.of(item("chemical_dye_green")));
        // PowderRecipes.java:93
        mix(consumer, "chemical_dye_purple_mix", new ItemStack(item("chemical_dye_purple"), 2),
                Ingredient.of(item("chemical_dye_red")), Ingredient.of(item("chemical_dye_blue")));
        // PowderRecipes.java:94
        mix(consumer, "chemical_dye_brown_mix", new ItemStack(item("chemical_dye_brown"), 2),
                Ingredient.of(item("chemical_dye_orange")), Ingredient.of(item("chemical_dye_black")));
        // PowderRecipes.java:95
        mix(consumer, "chemical_dye_magenta_mix", new ItemStack(item("chemical_dye_magenta"), 2),
                Ingredient.of(item("chemical_dye_pink")), Ingredient.of(item("chemical_dye_purple")));
        // PowderRecipes.java:96
        mix(consumer, "chemical_dye_lightblue_mix", new ItemStack(item("chemical_dye_lightblue"), 2),
                Ingredient.of(item("chemical_dye_blue")), Ingredient.of(item("chemical_dye_white")));
        // PowderRecipes.java:97
        mix(consumer, "chemical_dye_pink_mix", new ItemStack(item("chemical_dye_pink"), 2),
                Ingredient.of(item("chemical_dye_red")), Ingredient.of(item("chemical_dye_white")));
        // PowderRecipes.java:98
        mix(consumer, "chemical_dye_green_mix", new ItemStack(item("chemical_dye_green"), 2),
                Ingredient.of(item("chemical_dye_blue")), Ingredient.of(item("chemical_dye_yellow")));
        // MineralRecipes.java:168
        mix(consumer, "billet_americium_fuel_from_billets", new ItemStack(item("billet_americium_fuel"), 3),
                Ingredient.of(item("billet_u238")), Ingredient.of(item("billet_u238")), Ingredient.of(item("billet_am_mix")));
        // MineralRecipes.java:169
        mix(consumer, "billet_americium_fuel_from_nuggets", new ItemStack(item("billet_americium_fuel"), 1),
                Ingredient.of(item("nugget_am_mix")), Ingredient.of(item("nugget_am_mix")), tag("nuggets/uranium238"), tag("nuggets/uranium238"), tag("nuggets/uranium238"), tag("nuggets/uranium238"));
        // MineralRecipes.java:183
        mix(consumer, "billet_po210be_from_nuggets", new ItemStack(item("billet_po210be"), 1),
                tag("nuggets/polonium210"), tag("nuggets/polonium210"), tag("nuggets/polonium210"), Ingredient.of(item("nugget_beryllium")), Ingredient.of(item("nugget_beryllium")), Ingredient.of(item("nugget_beryllium")));
        // MineralRecipes.java:184
        mix(consumer, "billet_pu238be_from_nuggets", new ItemStack(item("billet_pu238be"), 1),
                tag("nuggets/plutonium238"), tag("nuggets/plutonium238"), tag("nuggets/plutonium238"), Ingredient.of(item("nugget_beryllium")), Ingredient.of(item("nugget_beryllium")), Ingredient.of(item("nugget_beryllium")));
        // MineralRecipes.java:185
        mix(consumer, "billet_ra226be_from_nuggets", new ItemStack(item("billet_ra226be"), 1),
                tag("nuggets/radium226"), tag("nuggets/radium226"), tag("nuggets/radium226"), Ingredient.of(item("nugget_beryllium")), Ingredient.of(item("nugget_beryllium")), Ingredient.of(item("nugget_beryllium")));
        // MineralRecipes.java:186
        mix(consumer, "billet_po210be_from_billets", new ItemStack(item("billet_po210be"), 2),
                Ingredient.of(item("billet_polonium")), Ingredient.of(item("billet_beryllium")));
        // MineralRecipes.java:187
        mix(consumer, "billet_pu238be_from_billets", new ItemStack(item("billet_pu238be"), 2),
                Ingredient.of(item("billet_pu238")), Ingredient.of(item("billet_beryllium")));
        // MineralRecipes.java:188
        mix(consumer, "billet_ra226be_from_billets", new ItemStack(item("billet_ra226be"), 2),
                Ingredient.of(item("billet_ra226")), Ingredient.of(item("billet_beryllium")));
        // MineralRecipes.java:189
        mix(consumer, "billet_po210be_from_billets_batch", new ItemStack(item("billet_po210be"), 6),
                Ingredient.of(item("billet_polonium")), Ingredient.of(item("billet_polonium")), Ingredient.of(item("billet_polonium")), Ingredient.of(item("billet_beryllium")), Ingredient.of(item("billet_beryllium")), Ingredient.of(item("billet_beryllium")));
        // MineralRecipes.java:190
        mix(consumer, "billet_pu238be_from_billets_batch", new ItemStack(item("billet_pu238be"), 6),
                Ingredient.of(item("billet_pu238")), Ingredient.of(item("billet_pu238")), Ingredient.of(item("billet_pu238")), Ingredient.of(item("billet_beryllium")), Ingredient.of(item("billet_beryllium")), Ingredient.of(item("billet_beryllium")));
        // MineralRecipes.java:191
        mix(consumer, "billet_ra226be_from_billets_batch", new ItemStack(item("billet_ra226be"), 6),
                Ingredient.of(item("billet_ra226")), Ingredient.of(item("billet_ra226")), Ingredient.of(item("billet_ra226")), Ingredient.of(item("billet_beryllium")), Ingredient.of(item("billet_beryllium")), Ingredient.of(item("billet_beryllium")));
        // MineralRecipes.java:193
        mix(consumer, "billet_zfb_bismuth_from_nuggets", new ItemStack(item("billet_zfb_bismuth"), 1),
                tag("nuggets/zirconium"), tag("nuggets/zirconium"), tag("nuggets/zirconium"), tag("nuggets/uranium"), tag("nuggets/plutonium241"), tag("nuggets/bismuth"));
        // MineralRecipes.java:194
        mix(consumer, "billet_zfb_pu241_from_nuggets", new ItemStack(item("billet_zfb_pu241"), 1),
                tag("nuggets/zirconium"), tag("nuggets/zirconium"), tag("nuggets/zirconium"), tag("nuggets/uranium235"), tag("nuggets/plutonium240"), tag("nuggets/plutonium241"));
        // MineralRecipes.java:195
        mix(consumer, "billet_zfb_am_mix_from_nuggets", new ItemStack(item("billet_zfb_am_mix"), 1),
                tag("nuggets/zirconium"), tag("nuggets/zirconium"), tag("nuggets/zirconium"), tag("nuggets/plutonium241"), tag("nuggets/plutonium241"), tag("nuggets/americium_rg"));
        // MineralRecipes.java:196
        mix(consumer, "billet_zfb_bismuth_from_billets", new ItemStack(item("billet_zfb_bismuth"), 6),
                tag("billets/zirconium"), tag("billets/zirconium"), tag("billets/zirconium"), tag("billets/uranium"), tag("billets/plutonium241"), tag("billets/bismuth"));
        // MineralRecipes.java:197
        mix(consumer, "billet_zfb_pu241_from_billets", new ItemStack(item("billet_zfb_pu241"), 6),
                tag("billets/zirconium"), tag("billets/zirconium"), tag("billets/zirconium"), tag("billets/uranium235"), tag("billets/plutonium240"), tag("billets/plutonium241"));
        // MineralRecipes.java:198
        mix(consumer, "billet_zfb_am_mix_from_billets", new ItemStack(item("billet_zfb_am_mix"), 6),
                tag("billets/zirconium"), tag("billets/zirconium"), tag("billets/zirconium"), tag("billets/plutonium241"), tag("billets/plutonium241"), tag("billets/americium_rg"));
    }

    private static Item item(String name) {
        var item = ModItems.legacyItem(name);
        if (item == null) throw new IllegalStateException("Missing legacy workbench ingredient: " + name);
        return item.get();
    }

    private static Ingredient tag(String path) {
        return Ingredient.of(ItemTags.create(new ResourceLocation("forge", path)));
    }

    private static void mix(Consumer<FinishedRecipe> consumer, String name, ItemStack output,
            Ingredient... inputs) {
        consumer.accept(new FinishedRecipe() {
            @Override
            public void serializeRecipeData(JsonObject json) {
                json.addProperty("category", "misc");
                JsonArray ingredients = new JsonArray();
                for (Ingredient input : inputs) ingredients.add(input.toJson());
                json.add("ingredients", ingredients);
                JsonObject result = new JsonObject();
                result.addProperty("item", HbmRegistryUtil.itemKey(output.getItem()).toString());
                result.addProperty("count", output.getCount());
                if (output.hasTag()) result.addProperty("nbt", output.getTag().toString());
                json.add("result", result);
            }

            @Override
            public ResourceLocation getId() {
                return new ResourceLocation(HbmNtm.MOD_ID, "parts/" + name);
            }

            @Override
            public RecipeSerializer<?> getType() {
                return output.hasTag() ? ModRecipes.LEGACY_NBT_SHAPELESS.get() : RecipeSerializer.SHAPELESS_RECIPE;
            }

            @Nullable
            @Override
            public JsonObject serializeAdvancement() { return null; }

            @Nullable
            @Override
            public ResourceLocation getAdvancementId() { return null; }
        });
    }
}
