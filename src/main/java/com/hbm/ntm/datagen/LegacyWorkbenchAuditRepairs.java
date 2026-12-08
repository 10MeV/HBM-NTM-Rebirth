package com.hbm.ntm.datagen;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.recipe.HbmFluidContainerIngredient;
import com.hbm.ntm.recipe.ModRecipes;
import com.hbm.ntm.recipe.LegacyItemDamageIngredient;
import com.google.gson.JsonObject;
import java.util.function.Consumer;
import net.minecraft.advancements.critereon.InventoryChangeTrigger;
import net.minecraft.data.recipes.FinishedRecipe;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.ItemLike;

/** Defaults independently recovered from the skill's original CraftingManager. */
final class LegacyWorkbenchAuditRepairs {
    private LegacyWorkbenchAuditRepairs() { }

    static void generate(Consumer<FinishedRecipe> consumer) {
        wastePacking(consumer);
        // CraftingManager.java:100, 290, 337-338, 543, 797: normal defaults,
        // including damage-wildcard blade refurbishment and AnyRubber inputs.
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, item("plate_cast_iron"))
                .pattern("BPB").pattern("BPB").pattern("BPB")
                .define('B', ItemTags.create(new ResourceLocation("forge", "bolts/steel")))
                .define('P', ItemTags.create(new ResourceLocation("forge", "plates/iron")))
                .unlockedBy("has_iron_plate", InventoryChangeTrigger.TriggerInstance.hasItems(item("plate_iron")))
                .save(consumer, id("parts/plate_cast_iron_workbench"));
        for (String material : new String[] {"steel", "titanium"}) {
            ShapedRecipeBuilder.shaped(RecipeCategory.MISC, item("blades_" + material))
                    .pattern("PIP")
                    .define('P', ItemTags.create(new ResourceLocation("forge", "plates/" + material)))
                    .define('I', item("blades_" + material))
                    .unlockedBy("has_blades", InventoryChangeTrigger.TriggerInstance.hasItems(item("blades_" + material)))
                    .save(consumer, id("parts/blades_" + material + "_repair"));
        }
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.legacyBlock("machine_siren").get())
                .pattern("SIS").pattern("ICI").pattern("SRS")
                .define('S', ItemTags.create(new ResourceLocation("forge", "plates/steel")))
                .define('I', ItemTags.create(new ResourceLocation("forge", "ingots/any_rubber")))
                .define('C', item("circuit_vacuum_tube"))
                .define('R', ItemTags.create(new ResourceLocation("forge", "dusts/redstone")))
                .unlockedBy("has_circuit", InventoryChangeTrigger.TriggerInstance.hasItems(item("circuit_vacuum_tube")))
                .save(consumer, id("machines/machine_siren"));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.TOOLS, item("gun_kit_1"))
                .requires(ItemTags.create(new ResourceLocation("forge", "ingots/any_rubber")))
                .requires(HbmFluidContainerIngredient.of(HbmFluids.WOODOIL, 1000))
                .requires(ItemTags.create(new ResourceLocation("forge", "ingots/iron")))
                .unlockedBy("has_rubber", InventoryChangeTrigger.TriggerInstance.hasItems(item("ingot_rubber")))
                .save(consumer, id("weapon/gun_kit_1"));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.REDSTONE, ModBlocks.legacyBlock("trapdoor_steel").get())
                .requires(ItemTags.WOODEN_TRAPDOORS)
                .requires(ItemTags.create(new ResourceLocation("forge", "ingots/steel")))
                .unlockedBy("has_trapdoor", InventoryChangeTrigger.TriggerInstance.hasItems(Items.OAK_TRAPDOOR))
                .save(consumer, id("blocks/trapdoor_steel"));

        // CraftingManager.java:138-145: fine-wire recovery is distinct from nugget packing.
        String[] wireMaterials = {"aluminium", "copper", "tungsten", "mingrade", "gold", "schrabidium", "magnetized_tungsten", "carbon"};
        String[] ingots = {"ingot_aluminium", "minecraft:copper_ingot", "ingot_tungsten", "ingot_red_copper", "minecraft:gold_ingot", "ingot_schrabidium", "ingot_magnetized_tungsten", "ingot_graphite"};
        for (int i = 0; i < wireMaterials.length; i++) {
            ItemLike result = switch (ingots[i]) {
                case "minecraft:copper_ingot" -> Items.COPPER_INGOT;
                case "minecraft:gold_ingot" -> Items.GOLD_INGOT;
                default -> item(ingots[i]);
            };
            ShapedRecipeBuilder.shaped(RecipeCategory.MISC, result)
                    .pattern("###").pattern("###").pattern("###")
                    .define('#', ItemTags.create(new ResourceLocation("forge", "wires/" + wireMaterials[i])))
                    .unlockedBy("has_wire", InventoryChangeTrigger.TriggerInstance.hasItems(result))
                    .save(consumer, id("parts/" + wireMaterials[i] + "_ingot_from_fine_wires"));
        }

        // CraftingManager.java:147-159; every repeated input is a separate consumed slot.
        biomass(consumer, "sawdust", item("powder_sawdust"), 5, 0);
        biomass(consumer, "apple", Items.APPLE, 3, 2);
        biomass(consumer, "sugar_cane", Items.SUGAR_CANE, 3, 2);
        biomass(consumer, "rotten_flesh", Items.ROTTEN_FLESH, 3, 2);
        biomass(consumer, "carrot", Items.CARROT, 6, 2);
        biomass(consumer, "potato", Items.POTATO, 6, 2);
        biomassTag(consumer, "saplings", "minecraft:saplings");
        biomassTag(consumer, "leaves", "minecraft:leaves");
        biomass(consumer, "pumpkin", Items.PUMPKIN, 1, 2);
        biomass(consumer, "melon", Items.MELON, 1, 2);
        biomass(consumer, "cactus", Items.CACTUS, 3, 2);
        biomass(consumer, "wheat", Items.WHEAT, 6, 2);
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, item("biomass"), 4)
                .requires(ModBlocks.legacyBlock("plant_flower_weed").get(), 6)
                .unlockedBy("has_weed", InventoryChangeTrigger.TriggerInstance.hasItems(ModBlocks.legacyBlock("plant_flower_weed").get()))
                .save(consumer, id("parts/biomass_from_weed"));

        // CraftingManager.java:506-507 and :908.
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, item("powder_ice"), 4)
                .requires(Items.SNOWBALL).requires(ItemTags.create(new ResourceLocation("forge", "dusts/saltpeter")))
                .requires(ItemTags.create(new ResourceLocation("forge", "dusts/redstone")))
                .unlockedBy("has_snowball", InventoryChangeTrigger.TriggerInstance.hasItems(Items.SNOWBALL))
                .save(consumer, id("parts/powder_ice"));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, item("powder_poison"), 4)
                .requires(Items.SPIDER_EYE).requires(ItemTags.create(new ResourceLocation("forge", "dusts/redstone")))
                .requires(ItemTags.create(new ResourceLocation("forge", "gems/quartz")))
                .unlockedBy("has_spider_eye", InventoryChangeTrigger.TriggerInstance.hasItems(Items.SPIDER_EYE))
                .save(consumer, id("parts/powder_poison"));
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, item("ball_resin"))
                .pattern("DD").pattern("DD").define('D', Items.DANDELION)
                .unlockedBy("has_dandelion", InventoryChangeTrigger.TriggerInstance.hasItems(Items.DANDELION))
                .save(consumer, id("parts/ball_resin_from_dandelions"));

        // CraftingManager.java:199, 202-205: plant and paper alternatives.
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, item("powder_poison"))
                .requires(ModBlocks.legacyBlock("plant_flower_nightshade").get())
                .unlockedBy("has_nightshade", InventoryChangeTrigger.TriggerInstance.hasItems(ModBlocks.legacyBlock("plant_flower_nightshade").get()))
                .save(consumer, id("parts/powder_poison_from_nightshade"));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, item("plant_item_rope"))
                .requires(Items.STRING, 3)
                .unlockedBy("has_string", InventoryChangeTrigger.TriggerInstance.hasItems(Items.STRING))
                .save(consumer, id("parts/plant_item_rope_from_string"));
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, item("plant_item_rope"), 4)
                .pattern("W").pattern("W").pattern("W").define('W', ModBlocks.legacyBlock("plant_flower_weed").get())
                .unlockedBy("has_weed", InventoryChangeTrigger.TriggerInstance.hasItems(ModBlocks.legacyBlock("plant_flower_weed").get()))
                .save(consumer, id("parts/plant_item_rope_from_weed"));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, Items.STRING, 3)
                .requires(ModBlocks.legacyBlock("plant_flower_weed").get())
                .unlockedBy("has_weed", InventoryChangeTrigger.TriggerInstance.hasItems(ModBlocks.legacyBlock("plant_flower_weed").get()))
                .save(consumer, id("parts/string_from_weed"));
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, Items.PAPER, 3)
                .pattern("SSS").define('S', item("powder_sawdust"))
                .unlockedBy("has_sawdust", InventoryChangeTrigger.TriggerInstance.hasItems(item("powder_sawdust")))
                .save(consumer, id("parts/paper_from_sawdust"));

        // CraftingManager.java:665-666 and 834-836, ordinary vanilla-output alternatives.
        for (String material : new String[] {"lignite", "any_coke"}) {
            ShapedRecipeBuilder.shaped(RecipeCategory.MISC, Items.TORCH, material.equals("lignite") ? 3 : 8)
                    .pattern("L").pattern("S")
                    .define('L', ItemTags.create(new ResourceLocation("forge", "gems/" + material)))
                    .define('S', ItemTags.create(new ResourceLocation("forge", "rods/wooden")))
                    .unlockedBy("has_stick", InventoryChangeTrigger.TriggerInstance.hasItems(Items.STICK))
                    .save(consumer, id("parts/torch_from_" + material));
        }
        for (String binder : new String[] {"slimeballs", "any/tar"}) {
            ShapedRecipeBuilder.shaped(RecipeCategory.MISC, Items.NAME_TAG)
                    .pattern("SB ").pattern("BPB").pattern(" BP")
                    .define('S', Items.STRING).define('P', Items.PAPER)
                    .define('B', ItemTags.create(new ResourceLocation("forge", binder)))
                    .unlockedBy("has_paper", InventoryChangeTrigger.TriggerInstance.hasItems(Items.PAPER))
                    .save(consumer, id("parts/name_tag_from_" + (binder.equals("slimeballs") ? "slime" : "tar")));
        }
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, Items.LEAD, 4)
                .pattern("RSR").define('R', item("plant_item_rope"))
                .define('S', ItemTags.create(new ResourceLocation("forge", "slimeballs")))
                .unlockedBy("has_rope", InventoryChangeTrigger.TriggerInstance.hasItems(item("plant_item_rope")))
                .save(consumer, id("parts/lead_from_rope"));

        fuelMixes(consumer);
        parts(consumer);
        rods(consumer);
        // ConsumableRecipes.java:127-128 coexist with :130-131's bismuth/bromine variants.
        ShapelessRecipeBuilder.shapeless(RecipeCategory.FOOD, item("siox"), 8)
                .requires(ItemTags.create(new ResourceLocation("forge", "dusts/coal")))
                .requires(ItemTags.create(new ResourceLocation("forge", "dusts/asbestos")))
                .requires(ItemTags.create(new ResourceLocation("forge", "nuggets/gold")))
                .unlockedBy("has_gold", InventoryChangeTrigger.TriggerInstance.hasItems(Items.GOLD_NUGGET))
                .save(consumer, id("consumables/siox_from_gold"));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.FOOD, item("xanax"))
                .requires(ItemTags.create(new ResourceLocation("forge", "dusts/coal")))
                .requires(ItemTags.create(new ResourceLocation("forge", "dusts/saltpeter")))
                .requires(ItemTags.create(new ResourceLocation("forge", "dusts/quartz")))
                .unlockedBy("has_quartz", InventoryChangeTrigger.TriggerInstance.hasItems(Items.QUARTZ))
                .save(consumer, id("consumables/xanax_from_quartz"));
        // CraftingManager.java:200, in addition to ConsumableRecipes' nitra/nether-wart variants.
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.SYRINGE_METAL_STIMPAK.get())
                .requires(ModItems.SYRINGE_METAL_EMPTY.get()).requires(Items.CARROT)
                .requires(ModBlocks.legacyBlock("plant_flower_foxglove").get())
                .unlockedBy("has_foxglove", InventoryChangeTrigger.TriggerInstance.hasItems(ModBlocks.legacyBlock("plant_flower_foxglove").get()))
                .save(consumer, id("consumables/syringe_metal_stimpak_herbal"));
        // CraftingManager.java:839, 16 buckets of heating oil yield three solid fuel.
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, item("solid_fuel"), 3)
                .requires(HbmFluidContainerIngredient.of(HbmFluids.HEATINGOIL, 16000))
                .requires(ItemTags.create(new ResourceLocation("forge", "tools/chemistry_sets")))
                .unlockedBy("has_chemistry", InventoryChangeTrigger.TriggerInstance.hasItems(ModItems.CHEMISTRY_SET.get()))
                .save(consumer, id("parts/solid_fuel_from_heatingoil_workbench"));
        // MineralRecipes.java:58, MAT_SLAG raw ingot metadata now has its own precise item.
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModBlocks.legacyBlock("block_slag").get())
                .pattern("###").pattern("###").pattern("###").define('#', item("ingot_slag"))
                .unlockedBy("has_slag", InventoryChangeTrigger.TriggerInstance.hasItems(item("ingot_slag")))
                .save(consumer, id("parts/block_slag"));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, item("ingot_slag"), 9)
                .requires(ModBlocks.legacyBlock("block_slag").get())
                .unlockedBy("has_slag_block", InventoryChangeTrigger.TriggerInstance.hasItems(ModBlocks.legacyBlock("block_slag").get()))
                .save(consumer, id("parts/ingot_slag_from_block_slag"));

        // CraftingManager.java:285-286.
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, Items.HOPPER)
                .pattern("S S").pattern("S S").pattern(" S ")
                .define('S', ItemTags.create(new ResourceLocation("forge", "ingots/steel")))
                .unlockedBy("has_steel", InventoryChangeTrigger.TriggerInstance.hasItems(item("ingot_steel")))
                .save(consumer, id("parts/hopper_from_steel"));
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, Items.BUCKET)
                .pattern("S S").pattern(" S ")
                .define('S', ItemTags.create(new ResourceLocation("forge", "ingots/steel")))
                .unlockedBy("has_steel", InventoryChangeTrigger.TriggerInstance.hasItems(item("ingot_steel")))
                .save(consumer, id("parts/bucket_from_steel"));

        // WeaponRecipes.java:113 and :298; generic cobblestone and U-238 blocks.
        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, ModItems.AMMO_STANDARD_STONE.get(), 6)
                .pattern("C").pattern("P").pattern("G")
                .define('C', ItemTags.create(new ResourceLocation("forge", "cobblestone")))
                .define('P', Items.PAPER).define('G', Items.GUNPOWDER)
                .unlockedBy("has_gunpowder", InventoryChangeTrigger.TriggerInstance.hasItems(Items.GUNPOWDER))
                .save(consumer, id("weapon/ammo_standard_stone"));
        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, ModBlocks.FISSURE_BOMB.get())
                .pattern("SUS").pattern("RPR").pattern("SUS")
                .define('S', ModBlocks.legacyBlock("semtex").get())
                .define('U', ItemTags.create(new ResourceLocation("forge", "storage_blocks/uranium238")))
                .define('R', ItemTags.create(new ResourceLocation("forge", "ingots/tantalium")))
                .define('P', ItemTags.create(new ResourceLocation("forge", "billets/plutonium239")))
                .unlockedBy("has_semtex", InventoryChangeTrigger.TriggerInstance.hasItems(ModBlocks.legacyBlock("semtex").get()))
                .save(consumer, id("weapon/fissure_bomb"));

        // CraftingManager.java:221, 920-923, previously static-only publication.
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.RADIO_AUTOCAL.get())
                .pattern("TAR").pattern("PAP").pattern("PAP")
                .define('T', ModBlocks.RADIO_TORCH_SENDER.get()).define('R', ModBlocks.RADIO_TORCH_RECEIVER.get())
                .define('A', ItemTags.create(new ResourceLocation("forge", "circuits/analog")))
                .define('P', ItemTags.create(new ResourceLocation("forge", "cast_plates/copper")))
                .unlockedBy("has_sender", InventoryChangeTrigger.TriggerInstance.hasItems(ModBlocks.RADIO_TORCH_SENDER.get()))
                .save(consumer, id("redstone_over_radio/radio_autocal"));
        for (String foundry : new String[] {"basin", "mold", "channel", "tank"}) {
            var recipe = ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE,
                    ModBlocks.legacyBlock("foundry_" + foundry).get(), foundry.equals("channel") ? 4 : 1);
            switch (foundry) {
                case "basin" -> recipe.pattern("B B").pattern("B B").pattern("BSB");
                case "mold" -> recipe.pattern("B B").pattern("BSB");
                case "channel" -> recipe.pattern("B B").pattern(" S ");
                default -> recipe.pattern("B B").pattern("I I").pattern("BSB")
                        .define('I', ItemTags.create(new ResourceLocation("forge", "ingots/steel")));
            }
            recipe.define('B', ItemTags.create(new ResourceLocation("forge", "ingots/firebrick")))
                    .define('S', Items.SMOOTH_STONE_SLAB)
                    .unlockedBy("has_firebrick", InventoryChangeTrigger.TriggerInstance.hasItems(item("ingot_firebrick")))
                    .save(consumer, id("machines/foundry_" + foundry));
        }
    }

    private static void rods(Consumer<FinishedRecipe> consumer) {
        // RodRecipes.java:68-80,87 -> addBreedingRodLoad/Unload, all three families.
        String[][] materials = {{"co", "cobalt"}, {"co60", "co60"}, {"ra226", "ra226"},
                {"ac227", "actinium"}, {"th232", "th232"}, {"thf", "thorium_fuel"},
                {"u235", "u235"}, {"np237", "neptunium"}, {"u238", "u238"},
                {"pu238", "pu238"}, {"pu239", "pu239"}, {"rgp", "pu_mix"},
                {"waste", "nuclear_waste"}, {"uranium", "uranium"}};
        for (String[] material : materials) {
            for (String family : new String[] {"rod", "rod_dual", "rod_quad"}) {
                int amount = family.equals("rod") ? 1 : family.equals("rod_dual") ? 2 : 4;
                String filled = family + "_" + material[0];
                mix(consumer, filled, "billets", 1, family + "_empty", 1, "billet_" + material[1], amount);
                mix(consumer, "billet_" + material[1], family + "_" + material[0] + "_unload", amount, filled, 1);
            }
        }
        // RodRecipes.java:58/60/62 and :81-86. Filled rods return their empty-family container.
        for (String family : new String[] {"rod", "rod_dual", "rod_quad"}) {
            int amount = family.equals("rod") ? 1 : family.equals("rod_dual") ? 2 : 4;
            mix(consumer, "lithium", family + "_unload", amount, family + "_lithium", 1);
            mix(consumer, "nugget_lead", family + "_unload", amount * 6, family + "_lead", 1);
            var recipe = ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, item(family + "_lead"))
                    .requires(item(family + "_empty"));
            int ingots = amount == 1 ? 0 : amount == 2 ? 1 : 2;
            int nuggets = amount == 1 ? 6 : amount == 2 ? 3 : 6;
            if (ingots > 0) recipe.requires(Ingredient.of(ItemTags.create(new ResourceLocation("forge", "ingots/lead"))), ingots);
            recipe.requires(Ingredient.of(ItemTags.create(new ResourceLocation("forge", "nuggets/lead"))), nuggets)
                    .unlockedBy("has_empty_rod", InventoryChangeTrigger.TriggerInstance.hasItems(item(family + "_empty")))
                    .save(consumer, id("parts/" + family + "_lead"));
        }
        // RodRecipes.java:146-147 use pure isotopes, not enriched HES fuel mixture.
        for (String fuel : new String[] {"hes326", "hes327"}) {
            ShapedRecipeBuilder.shaped(RecipeCategory.MISC, item("pwr_fuel_" + fuel))
                    .pattern("F").pattern("I").pattern("F")
                    .define('F', ItemTags.create(new ResourceLocation("forge", fuel.equals("hes326") ? "billets/schrabidium" : "billets/solinium")))
                    .define('I', ItemTags.create(new ResourceLocation("forge", "plates/polymer")))
                    .unlockedBy("has_polymer", InventoryChangeTrigger.TriggerInstance.hasItems(item("plate_polymer")))
                    .save(consumer, id("pwr_fuel/" + fuel));
        }
        // MineralRecipes.java:319 allows recovery from the yellow-painted waste block as well.
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, item("nuclear_waste"), 9)
                .requires(ModBlocks.legacyBlock("block_waste_painted").get())
                .unlockedBy("has_painted_waste", InventoryChangeTrigger.TriggerInstance.hasItems(ModBlocks.legacyBlock("block_waste_painted").get()))
                .save(consumer, id("parts/nuclear_waste_from_painted_block"));
    }

    private static void parts(Consumer<FinishedRecipe> consumer) {
        // CraftingManager.java:308-313; these are independent of bulk chemplant electrode recipes.
        String[][] electrodes = {
                {"graphite", "ingots/graphite", "bolts/steel", "graphite"},
                {"graphite", "gems/pet_coke", "any/tar", "petcoke"},
                {"lanthanium", "ingots/lanthanium", "ingots/brick", "lanthanium"},
                {"desh", "ingots/desh", "ingots/titanium", "desh_titanium"},
                {"desh", "ingots/desh", "ingots/tungsten", "desh_tungsten"},
                {"saturnite", "ingots/saturnite", "ingots/niobium", "saturnite"}};
        for (String[] electrode : electrodes) {
            ShapedRecipeBuilder.shaped(RecipeCategory.MISC, item("arc_electrode_" + electrode[0]))
                    .pattern("C").pattern("T").pattern("C")
                    .define('C', ItemTags.create(new ResourceLocation("forge", electrode[1])))
                    .define('T', ItemTags.create(new ResourceLocation("forge", electrode[2])))
                    .unlockedBy("has_material", InventoryChangeTrigger.TriggerInstance.hasItems(item("ingot_steel")))
                    .save(consumer, id("parts/arc_electrode_" + electrode[3] + "_workbench"));
        }
        // CraftingManager.java:860-862, exact four-part yields.
        for (String type : new String[] {"pneumatic", "hydraulic", "electric"}) {
            var recipe = ShapedRecipeBuilder.shaped(RecipeCategory.MISC, item("part_generic_piston_" + type), 4)
                    .pattern(" I ").pattern("CPC").pattern(" I ");
            switch (type) {
                case "pneumatic" -> recipe
                        .define('I', ItemTags.create(new ResourceLocation("forge", "ingots/iron")))
                        .define('C', ItemTags.create(new ResourceLocation("forge", "ingots/copper")))
                        .define('P', ItemTags.create(new ResourceLocation("forge", "plates/iron")));
                case "hydraulic" -> recipe
                        .define('I', ItemTags.create(new ResourceLocation("forge", "ingots/steel")))
                        .define('C', ItemTags.create(new ResourceLocation("forge", "ingots/titanium")))
                        .define('P', HbmFluidContainerIngredient.of(HbmFluids.LUBRICANT, 1000));
                default -> recipe
                        .define('I', ItemTags.create(new ResourceLocation("forge", "ingots/any_resistant_alloy")))
                        .define('C', ItemTags.create(new ResourceLocation("forge", "ingots/any_plastic")))
                        .define('P', item("motor"));
            }
            recipe.unlockedBy("has_iron", InventoryChangeTrigger.TriggerInstance.hasItems(Items.IRON_INGOT))
                    .save(consumer, id("parts/piston_" + type + "_workbench"));
        }
        // CraftingManager.java:910-914, ordinary craftable legendary parts; no reward inputs.
        mix(consumer, "parts_legendary_tier1", "materials", 1, "ingot_chainsteel", 1, "ingot_asbestos", 1, "gem_alexandrite", 1);
        mix(consumer, "parts_legendary_tier1", "tier2", 3, "parts_legendary_tier2", 1);
        mix(consumer, "parts_legendary_tier2", "materials", 1, "ingot_chainsteel", 1, "ingot_bismuth", 1, "gem_alexandrite", 2);
        mix(consumer, "parts_legendary_tier2", "tier3", 3, "parts_legendary_tier3", 1);
        mix(consumer, "parts_legendary_tier3", "materials", 1, "ingot_chainsteel", 1, "ingot_smore", 1, "gem_alexandrite", 3);
    }

    private static void fuelMixes(Consumer<FinishedRecipe> consumer) {
        // MineralRecipes.java:156-181; isotope aliases collapse to the same physical material.
        mix(consumer, "billet_thorium_fuel", "billet_mix", 6, "billet_th232", 5, "billet_u233", 1);
        mix(consumer, "billet_thorium_fuel", "nugget_mix", 1, "nugget_th232", 5, "nugget_u233", 1);
        mix(consumer, "billet_uranium_fuel", "billet_mix", 6, "billet_u238", 5, "billet_u235", 1);
        mix(consumer, "billet_uranium_fuel", "nugget_mix", 1, "nugget_u238", 5, "nugget_u235", 1);
        mix(consumer, "billet_plutonium_fuel", "billet_mix", 3, "billet_u238", 2, "billet_pu_mix", 1);
        mix(consumer, "billet_plutonium_fuel", "nugget_mix", 1, "nugget_u238", 4, "nugget_pu_mix", 2);
        mix(consumer, "billet_pu_mix", "billet_mix", 3, "billet_pu239", 2, "billet_pu240", 1);
        mix(consumer, "billet_pu_mix", "nugget_mix", 1, "nugget_pu239", 4, "nugget_pu240", 2);
        mix(consumer, "billet_am_mix", "billet_mix", 3, "billet_am241", 1, "billet_am242", 2);
        mix(consumer, "billet_am_mix", "nugget_mix", 1, "nugget_am241", 2, "nugget_am242", 4);
        mix(consumer, "billet_neptunium_fuel", "billet_mix", 3, "billet_u238", 2, "billet_neptunium", 1);
        mix(consumer, "billet_neptunium_fuel", "nugget_mix", 1, "nugget_u238", 4, "nugget_neptunium", 2);
        mix(consumer, "billet_mox_fuel", "billet_mix", 3, "billet_uranium_fuel", 2, "billet_pu239", 1);
        mix(consumer, "billet_mox_fuel", "nugget_mix", 1, "nugget_uranium_fuel", 4, "nugget_pu239", 2);
        mix(consumer, "billet_schrabidium_fuel", "billet_mix", 3,
                "billet_schrabidium", 1, "billet_neptunium", 1, "billet_beryllium", 1);
        mix(consumer, "billet_schrabidium_fuel", "nugget_mix", 1,
                "nugget_schrabidium", 2, "nugget_neptunium", 2, "nugget_beryllium", 2);
        // MineralRecipes.java:201-203, ordinary uranium down-blending alternatives.
        mix(consumer, "billet_uranium", "fuel_dilution", 2, "billet_uranium_fuel", 1, "billet_u238", 1);
        mix(consumer, "billet_uranium", "nugget_dilution", 2, "billet_u238", 1, "nugget_u238", 5, "nugget_u235", 1);
    }

    private static void wastePacking(Consumer<FinishedRecipe> consumer) {
        // MineralRecipes.java:96-103: every isotope and depleted state is distinct.
        for (String family : new String[] {"long", "short"}) {
            int variants = family.equals("long") ? 5 : 8;
            for (String state : new String[] {"", "_depleted"}) {
                String bulk = "nuclear_waste_" + family + state;
                String tiny = bulk + "_tiny";
                for (int meta = 0; meta < variants; meta++) {
                    final int isotope = meta;
                    Consumer<FinishedRecipe> withState = recipe -> consumer.accept(new FinishedRecipe() {
                        @Override public void serializeRecipeData(JsonObject json) {
                            recipe.serializeRecipeData(json);
                            json.getAsJsonObject("result").addProperty("nbt", "{Damage:" + isotope + "}");
                        }
                        @Override public ResourceLocation getId() { return recipe.getId(); }
                        @Override public RecipeSerializer<?> getType() {
                            return recipe.getType() == net.minecraft.world.item.crafting.RecipeSerializer.SHAPED_RECIPE
                                    ? ModRecipes.LEGACY_NBT_SHAPED.get() : ModRecipes.LEGACY_NBT_SHAPELESS.get();
                        }
                        @Override public JsonObject serializeAdvancement() { return null; }
                        @Override public ResourceLocation getAdvancementId() { return null; }
                    });
                    ShapedRecipeBuilder.shaped(RecipeCategory.MISC, item(bulk))
                            .pattern("###").pattern("###").pattern("###")
                            .define('#', LegacyItemDamageIngredient.of(item(tiny), meta))
                            .unlockedBy("has_waste", InventoryChangeTrigger.TriggerInstance.hasItems(item(tiny)))
                            .save(withState, id("parts/" + bulk + "_" + meta + "_from_tiny"));
                    ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, item(tiny), 9)
                            .requires(LegacyItemDamageIngredient.of(item(bulk), meta))
                            .unlockedBy("has_waste", InventoryChangeTrigger.TriggerInstance.hasItems(item(bulk)))
                            .save(withState, id("parts/" + tiny + "_" + meta + "_from_bulk"));
                }
            }
        }
    }

    private static void mix(Consumer<FinishedRecipe> consumer, String result, String suffix, int count,
            Object... materials) {
        ShapelessRecipeBuilder recipe = ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, item(result), count);
        for (int i = 0; i < materials.length; i += 2) {
            recipe.requires(item((String) materials[i]), (Integer) materials[i + 1]);
        }
        recipe.unlockedBy("has_material", InventoryChangeTrigger.TriggerInstance.hasItems(item((String) materials[0])))
                .save(consumer, id("parts/" + result + "_from_" + suffix));
    }

    private static void biomass(Consumer<FinishedRecipe> consumer, String suffix, ItemLike ingredient,
            int count, int sawdust) {
        ShapelessRecipeBuilder recipe = ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, item("biomass"), 4)
                .requires(Items.SUGAR).requires(ingredient, count);
        if (sawdust > 0) recipe.requires(item("powder_sawdust"), sawdust);
        recipe.unlockedBy("has_ingredient", InventoryChangeTrigger.TriggerInstance.hasItems(ingredient))
                .save(consumer, id("parts/biomass_from_" + suffix));
    }

    private static void biomassTag(Consumer<FinishedRecipe> consumer, String suffix, String tag) {
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, item("biomass"), 4)
                .requires(Items.SUGAR).requires(item("powder_sawdust"), 2)
                .requires(Ingredient.of(ItemTags.create(new ResourceLocation(tag))), 6)
                .unlockedBy("has_sawdust", InventoryChangeTrigger.TriggerInstance.hasItems(item("powder_sawdust")))
                .save(consumer, id("parts/biomass_from_" + suffix));
    }

    private static Item item(String path) {
        var item = ModItems.legacyItem(path);
        if (item == null) throw new IllegalStateException("Missing recovered workbench item " + path);
        return item.get();
    }

    private static ResourceLocation id(String path) { return new ResourceLocation(HbmNtm.MOD_ID, path); }
}
