package com.hbm.ntm.datagen;

import java.util.List;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.fluid.HbmFluidContainerRegistry;
import com.hbm.ntm.recipe.LegacyOreDictionaryMappings;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.data.ExistingFileHelper;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

public class HbmItemTagsProvider extends ItemTagsProvider {
    private final Map<TagKey<Item>, Set<ResourceLocation>> addedLegacyTagItems = new HashMap<>();

    public HbmItemTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider, CompletableFuture<TagLookup<Block>> blockTags, ExistingFileHelper existingFileHelper) {
        super(output, lookupProvider, blockTags, HbmNtm.MOD_ID, existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        addLithographyMaterialTags();
        copy(HbmBlockTagsProvider.forgeBlockTag("ores"), forgeItemTag("ores"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/iron"), forgeItemTag("ores/iron"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/gold"), forgeItemTag("ores/gold"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/copper"), forgeItemTag("ores/copper"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/redstone"), forgeItemTag("ores/redstone"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/lapis"), forgeItemTag("ores/lapis"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/quartz"), forgeItemTag("ores/quartz"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/nether/quartz"), forgeItemTag("ores/nether/quartz"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/diamond"), forgeItemTag("ores/diamond"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/emerald"), forgeItemTag("ores/emerald"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/uranium"), forgeItemTag("ores/uranium"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/thorium"), forgeItemTag("ores/thorium"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/thorium232"), forgeItemTag("ores/thorium232"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/th232"), forgeItemTag("ores/th232"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/plutonium"), forgeItemTag("ores/plutonium"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/nether/plutonium"), forgeItemTag("ores/nether/plutonium"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/lithium"), forgeItemTag("ores/lithium"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/titanium"), forgeItemTag("ores/titanium"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/sulfur"), forgeItemTag("ores/sulfur"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/aluminium"), forgeItemTag("ores/aluminium"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/fluorite"), forgeItemTag("ores/fluorite"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/niter"), forgeItemTag("ores/niter"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/tungsten"), forgeItemTag("ores/tungsten"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/lead"), forgeItemTag("ores/lead"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/beryllium"), forgeItemTag("ores/beryllium"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/rare_earth"), forgeItemTag("ores/rare_earth"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/schrabidium"), forgeItemTag("ores/schrabidium"));
        tag(forgeItemTag("ores/nether/schrabidium")).add(ModBlocks.legacyBlock("ore_nether_schrabidium").get().asItem());
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/lignite"), forgeItemTag("ores/lignite"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/asbestos"), forgeItemTag("ores/asbestos"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/cinnabar"), forgeItemTag("ores/cinnabar"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/cinnebar"), forgeItemTag("ores/cinnebar"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/borax"), forgeItemTag("ores/borax"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/zirconium"), forgeItemTag("ores/zirconium"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/neodymium"), forgeItemTag("ores/neodymium"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/nether/neodymium"), forgeItemTag("ores/nether/neodymium"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/coltan"), forgeItemTag("ores/coltan"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/cobalt"), forgeItemTag("ores/cobalt"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/alexandrite"), forgeItemTag("ores/alexandrite"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/australium"), forgeItemTag("ores/australium"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/coal"), forgeItemTag("ores/coal"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/bauxite"), forgeItemTag("ores/bauxite"));
        copy(HbmBlockTagsProvider.forgeBlockTag("ores/limestone"), forgeItemTag("ores/limestone"));
        copy(HbmBlockTagsProvider.forgeBlockTag("glass"), forgeItemTag("glass"));

        // Exact source ore-shape aliases; metadata carriers such as ore_basalt
        // and block_coke stay out of material tags shared by several variants.
        addLegacyForgeTag("gems/bauxite", ModBlocks.legacyBlock("stone_resource_bauxite").get().asItem());
        addLegacyForgeTag("crystals/cryolite", "chunk_ore_cryolite");
        addLegacyForgeTag("storage_blocks/saltpeter", ModBlocks.legacyBlock("block_niter").get().asItem());
        addLegacyForgeTag("gems/latex", "ball_resin");
        addLegacyForgeTag("ingots/watz_mud", "ingot_mud");
        addLegacyForgeTag("ores/nether/sulfur", ModBlocks.legacyBlock("ore_nether_sulfur").get().asItem());
        addLegacyForgeTag("ores/nether/uranium", ModBlocks.legacyBlock("ore_nether_uranium").get().asItem(),
                ModBlocks.legacyBlock("ore_nether_uranium_scorched").get().asItem());
        addLegacyForgeTag("ores/nether/tungsten", ModBlocks.legacyBlock("ore_nether_tungsten").get().asItem());

        addLegacyForgeTag("dusts/spark_mix", "powder_spark_mix");
        addLegacyForgeTag("dusts", "powder_spark_mix");
        addLegacyForgeTag("ingots/tantalium", "ingot_tantalium");
        addLegacyForgeTag("dusts/tantalium", "powder_tantalium");
        addLegacyForgeTag("gems/tantalium", "gem_tantalium");
        addLegacyForgeTag("nuggets/tantalium", "nugget_tantalium");
        addLegacyForgeTag("ingots/pc", "ingot_pc");
        addLegacyForgeTag("ingots/gold", net.minecraft.world.item.Items.GOLD_INGOT);
        addLegacyForgeTag("nuggets/gold", net.minecraft.world.item.Items.GOLD_NUGGET);
        addLegacyForgeTag("ingots/iron", net.minecraft.world.item.Items.IRON_INGOT);
        addLegacyForgeTag("dusts/redstone", net.minecraft.world.item.Items.REDSTONE);
        addLegacyForgeTag("dusts/glowstone", net.minecraft.world.item.Items.GLOWSTONE_DUST);
        addLegacyForgeTag("dusts/magnetized_tungsten", "powder_magnetized_tungsten");
        addLegacyForgeTag("dusts/workers_alloy", "powder_desh");
        addLegacyForgeTag("dusts/limestone", "powder_limestone");
        addLegacyForgeTag("billets/bismuth", "billet_bismuth");
        addLegacyForgeTag("storage_blocks/mingrade", "block_red_copper");
        addLegacyForgeTag("storage_blocks/aluminium", "block_aluminium");
        addLegacyForgeTag("storage_blocks/tc_alloy", "block_tcalloy");
        addLegacyForgeTag("storage_blocks/boron", "block_boron");
        addLegacyForgeTag("storage_blocks/magnetized_tungsten", "block_magnetized_tungsten");
        addLegacyForgeTag("storage_blocks/workers_alloy", "block_desh");
        addLegacyForgeTag("storage_blocks/euphemium", "block_euphemium");
        addLegacyForgeTag("storage_blocks/dineutronium", "block_dineutronium");
        addLegacyForgeTag("storage_blocks/red_phosphorus", "block_red_phosphorus");
        addLegacyForgeTag("storage_blocks/australium", "block_australium");
        addLegacyForgeTag("storage_blocks/lanthanum", "block_lanthanium");
        addLegacyForgeTag("storage_blocks/zirconium", "block_zirconium");
        addLegacyForgeTag("dusts/any_plastic", "powder_polymer", "powder_bakelite");
        addLegacyForgeTag("dusts/any_smokeless", "ballistite", "cordite");
        addLegacyForgeTag("ingots/any_plastic", "ingot_polymer", "ingot_bakelite");
        addLegacyForgeTag("ingots/plastic", "ingot_polymer", "ingot_bakelite");
        addLegacyForgeTag("ingots/any_hardplastic", "ingot_pc", "ingot_pvc");
        addLegacyForgeTag("ingots/any_hard_plastic", "ingot_pc", "ingot_pvc");
        addLegacyForgeTag("ingots/hard_plastic", "ingot_pc", "ingot_pvc");
        addLegacyForgeTag("ingots/any_rubber", "ingot_biorubber", "ingot_rubber");
        addLegacyForgeTag("ingots/any_plastic_explosive", "ingot_c4");
        addLegacyForgeTag("ingots/any_high_explosive", "ball_tnt", "ball_tatb");
        addLegacyForgeTag("foods/glyphid_meat", "glyphid_meat", "glyphid_meat_grilled");
        addLegacyForgeTag("tools/screwdrivers", "screwdriver");
        addLegacyForgeTag("tools/hand_drills", "hand_drill");
        addLegacyForgeTag("tools/torches", "blowtorch", "acetylene_torch");
        addLegacyForgeTag("tools/chemistry_sets", "chemistry_set", "chemistry_set_boron");
        addLegacyForgeTag("rods/wooden", Items.STICK);
        addLegacyForgeTag("sand", net.minecraft.world.level.block.Blocks.SAND.asItem(), net.minecraft.world.level.block.Blocks.RED_SAND.asItem());
        addLegacyForgeTag("stone", Items.STONE);
        addLegacyForgeTag("cobblestone", Items.COBBLESTONE);
        addLegacyForgeTag("glass/colorless", Items.GLASS);
        addLegacyCrucibleSmeltingOreTags();
        addLegacyGlassPaneTags();
        addLegacyMaterialTags();
        addLegacyForgeTag("circuits/vacuum_tube", "circuit_vacuum_tube");
        addLegacyForgeTag("circuits/capacitor", "circuit_capacitor");
        addLegacyForgeTag("circuits/capacitor_tantalium", "circuit_capacitor_tantalium");
        addLegacyForgeTag("circuits/pcb", "circuit_pcb");
        addLegacyForgeTag("circuits/chip", "circuit_chip");
        addLegacyForgeTag("circuits/chip_bismoid", "high_performance_cpu");
        addLegacyForgeTag("circuits/analog", "circuit_analog");
        addLegacyForgeTag("circuits/basic", "circuit_basic");
        addLegacyForgeTag("circuits/advanced", "circuit_advanced");
        addLegacyForgeTag("circuits/capacitor_board", "circuit_capacitor_board");
        addLegacyForgeTag("circuits/bismoid", "circuit_bismoid");
        addLegacyForgeTag("circuits/controller_chassis", "circuit_controller_chassis");
        addLegacyForgeTag("circuits/controller", "circuit_controller");
        addLegacyForgeTag("circuits/controller_advanced", "circuit_controller_advanced");
        addLegacyForgeTag("circuits/quantum", "circuit_quantum");
        addLegacyForgeTag("circuits/chip_quantum", "quantum_computing_unit");
        addLegacyForgeTag("circuits/controller_quantum", "circuit_controller_quantum");
        addLegacyForgeTag("circuits/atomic_clock", "circuit_atomic_clock");
        addLegacyForgeTag("circuits/numitron", "circuit_numitron");
        tag(forgeItemTag("circuits")).add(ModItems.legacyItem("high_performance_cpu").get(),
                ModItems.legacyItem("quantum_computing_unit").get()).add(ModItems.CIRCUIT_ITEMS.stream()
                .map(RegistryObject::get)
                .toArray(Item[]::new));
        // OreDictManager.COAL.gem(Items.coal) registers metadata zero only.
        addLegacyForgeTag("gems/coal", net.minecraft.world.item.Items.COAL);
        addLegacyForgeTag("gems/diamond", net.minecraft.world.item.Items.DIAMOND);
        addLegacyForgeTag("gems/emerald", net.minecraft.world.item.Items.EMERALD);
        addLegacyForgeTag("gems/lignite", "lignite", "coal_infernal");
        copy(HbmBlockTagsProvider.forgeBlockTag("storage_blocks/lead"), forgeItemTag("storage_blocks/lead"));
        copy(HbmBlockTagsProvider.forgeBlockTag("storage_blocks/niobium"), forgeItemTag("storage_blocks/niobium"));

        addLegacyTarTags();
        addLegacyDyeTags();
        addLegacyCokeBriquetteAshTags();
        addLegacyEnumMultiBridgeTags();
        addLegacyFluidContainerTags();
        addReviewedCommonMaterialTags();
    }

    private void addReviewedCommonMaterialTags() {
        CommonMaterialTagEntries.forEach((tagId, itemId) -> {
            if (!ForgeRegistries.ITEMS.containsKey(itemId)) {
                throw new IllegalStateException("Common material tag references unregistered item: " + itemId);
            }
            TagKey<Item> key = ItemTags.create(tagId);
            if (markLegacyTagItem(key, itemId)) {
                tag(key).add(ForgeRegistries.ITEMS.getValue(itemId));
            }
            int separator = tagId.getPath().indexOf('/');
            if (separator > 0) {
                TagKey<Item> aggregate = ItemTags.create(new ResourceLocation(tagId.getNamespace(),
                        tagId.getPath().substring(0, separator)));
                if (markLegacyTagItem(aggregate, itemId)) {
                    tag(aggregate).add(ForgeRegistries.ITEMS.getValue(itemId));
                }
            }
        });
    }

    private void addLegacyTarTags() {
        addLegacyForgeTag("tar", "oil_tar_crude", "oil_tar_crack", "oil_tar_coal", "oil_tar_wood", "oil_tar_wax", "oil_tar_paraffin");
        addLegacyForgeTag("any/tar", "oil_tar_crude", "oil_tar_crack", "oil_tar_coal", "oil_tar_wood", "oil_tar_wax", "oil_tar_paraffin");
        addLegacyForgeTag("tar/oil", "oil_tar_crude");
        addLegacyForgeTag("tar/crack", "oil_tar_crack");
        addLegacyForgeTag("tar/coal", "oil_tar_coal");
        addLegacyForgeTag("tar/wood", "oil_tar_wood");

        addLegacyForgeTag("dyes", "oil_tar_crude", "oil_tar_crack", "oil_tar_coal", "oil_tar_wood", "oil_tar_wax", "oil_tar_paraffin");
        addLegacyForgeTag("dyes/black", "oil_tar_crude", "oil_tar_crack");
        addLegacyForgeTag("dyes/gray", "oil_tar_coal");
        addLegacyForgeTag("dyes/brown", "oil_tar_wood");
        addLegacyForgeTag("dyes/cyan", "oil_tar_wax");
        addLegacyForgeTag("dyes/white", "oil_tar_paraffin");
    }

    private void addLegacyDyeTags() {
        addLegacyForgeTag("dyes", "cinnebar", "sulfur", "powder_coal", "powder_lignite", "powder_titanium",
                "fluorite", "powder_cadmium");
        addLegacyForgeTag("dyes/black", Items.BLACK_DYE);
        addLegacyForgeTag("dyes/blue", Items.BLUE_DYE);
        addLegacyForgeTag("dyes/red", "cinnebar");
        addLegacyForgeTag("dyes/green", Items.GREEN_DYE);
        addLegacyForgeTag("dyes/gray", Items.GRAY_DYE);
        addLegacyForgeTag("dyes/yellow", "sulfur");
        addLegacyForgeTag("dyes/yellow", Items.YELLOW_DYE);
        addLegacyForgeTag("dyes/black", "powder_coal");
        addLegacyForgeTag("dyes/brown", "powder_lignite");
        addLegacyForgeTag("dyes/light_gray", "powder_titanium");
        addLegacyForgeTag("dyes/light_gray", Items.LIGHT_GRAY_DYE);
        addLegacyForgeTag("dyes/white", "fluorite");
        addLegacyForgeTag("dyes/white", Items.WHITE_DYE);
        addLegacyForgeTag("dyes/orange", "powder_cadmium");
        addLegacyForgeTag("dyes",
                "chemical_dye_black", "chemical_dye_red", "chemical_dye_green", "chemical_dye_brown",
                "chemical_dye_blue", "chemical_dye_purple", "chemical_dye_cyan", "chemical_dye_silver",
                "chemical_dye_gray", "chemical_dye_pink", "chemical_dye_lime", "chemical_dye_yellow",
                "chemical_dye_lightblue", "chemical_dye_magenta", "chemical_dye_orange", "chemical_dye_white");
        addLegacyForgeTag("dyes/black", "chemical_dye_black");
        addLegacyForgeTag("dyes/red", "chemical_dye_red");
        addLegacyForgeTag("dyes/green", "chemical_dye_green");
        addLegacyForgeTag("dyes/brown", "chemical_dye_brown");
        addLegacyForgeTag("dyes/blue", "chemical_dye_blue");
        addLegacyForgeTag("dyes/purple", "chemical_dye_purple");
        addLegacyForgeTag("dyes/cyan", "chemical_dye_cyan");
        addLegacyForgeTag("dyes/light_gray", "chemical_dye_silver");
        addLegacyForgeTag("dyes/gray", "chemical_dye_gray");
        addLegacyForgeTag("dyes/pink", "chemical_dye_pink");
        addLegacyForgeTag("dyes/lime", "chemical_dye_lime");
        addLegacyForgeTag("dyes/yellow", "chemical_dye_yellow");
        addLegacyForgeTag("dyes/light_blue", "chemical_dye_lightblue");
        addLegacyForgeTag("dyes/magenta", "chemical_dye_magenta");
        addLegacyForgeTag("dyes/orange", "chemical_dye_orange");
        addLegacyForgeTag("dyes/white", "chemical_dye_white");
        // ItemCrayon was registered under every matching legacy dye entry.
        // The modern registry splits its metadata variants, so preserve both
        // the aggregate dye tag and the colour-specific entries.
        addLegacyForgeTag("dyes",
                "crayon_black", "crayon_red", "crayon_green", "crayon_brown", "crayon_blue",
                "crayon_purple", "crayon_cyan", "crayon_silver", "crayon_gray", "crayon_pink",
                "crayon_lime", "crayon_yellow", "crayon_lightblue", "crayon_magenta", "crayon_orange",
                "crayon_white");
        addLegacyForgeTag("dyes/black", "crayon_black");
        addLegacyForgeTag("dyes/red", "crayon_red");
        addLegacyForgeTag("dyes/green", "crayon_green");
        addLegacyForgeTag("dyes/brown", "crayon_brown");
        addLegacyForgeTag("dyes/blue", "crayon_blue");
        addLegacyForgeTag("dyes/purple", "crayon_purple");
        addLegacyForgeTag("dyes/cyan", "crayon_cyan");
        addLegacyForgeTag("dyes/light_gray", "crayon_silver");
        addLegacyForgeTag("dyes/gray", "crayon_gray");
        addLegacyForgeTag("dyes/pink", "crayon_pink");
        addLegacyForgeTag("dyes/lime", "crayon_lime");
        addLegacyForgeTag("dyes/yellow", "crayon_yellow");
        addLegacyForgeTag("dyes/light_blue", "crayon_lightblue");
        addLegacyForgeTag("dyes/magenta", "crayon_magenta");
        addLegacyForgeTag("dyes/orange", "crayon_orange");
        addLegacyForgeTag("dyes/white", "crayon_white");
        addLegacyForgeTag("gems", "cinnebar");
        addLegacyForgeTag("gems/cinnabar", "cinnebar");
    }

    private void addLegacyCokeBriquetteAshTags() {
        addLegacyForgeTag("gems", "coke_coal", "coke_lignite", "coke_petroleum");
        addLegacyForgeTag("gems/coke", "coke_coal", "coke_lignite", "coke_petroleum");
        addLegacyForgeTag("gems/any_coke", "coke_coal", "coke_lignite", "coke_petroleum");
        addLegacyForgeTag("gems/coal_coke", "coke_coal");
        addLegacyForgeTag("gems/lignite_coke", "coke_lignite");
        addLegacyForgeTag("gems/pet_coke", "coke_petroleum");

        addLegacyForgeTag("briquettes", "briquette_coal", "briquette_lignite", "briquette_wood");
        addLegacyForgeTag("briquettes/coal", "briquette_coal");
        addLegacyForgeTag("briquettes/lignite", "briquette_lignite");
        addLegacyForgeTag("briquettes/wood", "briquette_wood");

        addLegacyForgeTag("any/ash", "powder_ash_wood", "powder_ash_coal", "powder_ash_misc", "powder_ash_fly", "powder_ash_soot");
        addLegacyForgeTag("dyes", "powder_ash_wood", "powder_ash_coal", "powder_ash_misc", "powder_ash_fly", "powder_ash_soot", "powder_ash_fullerene");
        addLegacyForgeTag("dyes/light_gray", "powder_ash_wood");
        addLegacyForgeTag("dyes/black", "powder_ash_coal", "powder_ash_soot");
        addLegacyForgeTag("dyes/gray", "powder_ash_misc");
        addLegacyForgeTag("dyes/brown", "powder_ash_fly");
        addLegacyForgeTag("dyes/magenta", "powder_ash_fullerene");
    }

    private void addLegacyGlassPaneTags() {
        addLegacyForgeTag("glass_panes",
                Items.GLASS_PANE,
                Items.WHITE_STAINED_GLASS_PANE,
                Items.LIGHT_GRAY_STAINED_GLASS_PANE,
                Items.GRAY_STAINED_GLASS_PANE,
                Items.BLACK_STAINED_GLASS_PANE,
                Items.BROWN_STAINED_GLASS_PANE,
                Items.RED_STAINED_GLASS_PANE,
                Items.ORANGE_STAINED_GLASS_PANE,
                Items.YELLOW_STAINED_GLASS_PANE,
                Items.LIME_STAINED_GLASS_PANE,
                Items.GREEN_STAINED_GLASS_PANE,
                Items.CYAN_STAINED_GLASS_PANE,
                Items.LIGHT_BLUE_STAINED_GLASS_PANE,
                Items.BLUE_STAINED_GLASS_PANE,
                Items.PURPLE_STAINED_GLASS_PANE,
                Items.MAGENTA_STAINED_GLASS_PANE,
                Items.PINK_STAINED_GLASS_PANE);
        addLegacyForgeTag("glass_panes", "reinforced_glass_pane");
        addLegacyForgeTag("glass_panes", "reinforced_laminate_pane");
        addLegacyForgeTag("glass_panes/colorless", Items.GLASS_PANE);
    }

    private void addLegacyEnumMultiBridgeTags() {
        addLegacyForgeTag("ingots/rare_earth", "chunk_ore_rare");
        addLegacyForgeTag("ingots/malachite", "chunk_ore_malachite");
        addLegacyForgeTag("crystals/cryolite", "chunk_ore_cryolite");
        addLegacyForgeTag("ingots", "chunk_ore_rare", "chunk_ore_malachite");
        addLegacyForgeTag("crystals", "chunk_ore_cryolite");

    }

    private void addLegacyCrucibleSmeltingOreTags() {
        addLegacyForgeTag("ores/hematite", ModBlocks.legacyBlock("stone_resource_hematite").get().asItem());
        addLegacyForgeTag("ores/malachite", ModBlocks.legacyBlock("stone_resource_malachite").get().asItem());
    }

    private void addLegacyMaterialTags() {
        addLegacyMaterialAliases("ingot", "ingots", "ingot_uranium", "Uranium");
        addLegacyBareIngotAliases("ingot_uranium", "Uranium");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_u233", "Uranium233", "U233");
        addLegacyBareIngotAliases("ingot_u233", "Uranium233", "U233");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_u235", "Uranium235", "U235");
        addLegacyBareIngotAliases("ingot_u235", "Uranium235", "U235");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_u238", "Uranium238", "U238");
        addLegacyBareIngotAliases("ingot_u238", "Uranium238", "U238");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_th232", "Thorium232", "Th232", "Thorium");
        addLegacyBareIngotAliases("ingot_th232", "Thorium232", "Th232", "Thorium");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_plutonium", "Plutonium");
        addLegacyBareIngotAliases("ingot_plutonium", "Plutonium");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_pu238", "Plutonium238", "Pu238");
        addLegacyBareIngotAliases("ingot_pu238", "Plutonium238", "Pu238");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_pu239", "Plutonium239", "Pu239");
        addLegacyBareIngotAliases("ingot_pu239", "Plutonium239", "Pu239");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_pu240", "Plutonium240", "Pu240");
        addLegacyBareIngotAliases("ingot_pu240", "Plutonium240", "Pu240");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_pu241", "Plutonium241", "Pu241");
        addLegacyBareIngotAliases("ingot_pu241", "Plutonium241", "Pu241");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_pu_mix", "PlutoniumRG");
        addLegacyBareIngotAliases("ingot_pu_mix", "PlutoniumRG");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_am241", "Americium241", "Am241");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_am242", "Americium242", "Am242");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_am_mix", "AmericiumRG");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_neptunium", "Neptunium237", "Np237", "Neptunium");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_polonium", "Polonium210", "Po210", "Polonium");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_technetium", "Technetium99", "Tc99");
        addLegacyBareIngotAliases("ingot_am241", "Americium241", "Am241");
        addLegacyBareIngotAliases("ingot_am242", "Americium242", "Am242");
        addLegacyBareIngotAliases("ingot_am_mix", "AmericiumRG");
        addLegacyBareIngotAliases("ingot_neptunium", "Neptunium237", "Np237", "Neptunium");
        addLegacyBareIngotAliases("ingot_polonium", "Polonium210", "Po210", "Polonium");
        addLegacyBareIngotAliases("ingot_technetium", "Technetium99", "Tc99");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_sr90", "Strontium90", "Sr90");
        addLegacyBareIngotAliases("ingot_sr90", "Strontium90", "Sr90");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_ra226", "Radium226", "Ra226");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_actinium", "Actinium227", "Ac227");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_co60", "Cobalt60", "Co60");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_au198", "Gold198", "Au198");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_pb209", "Lead209", "Pb209");
        addLegacyBareIngotAliases("ingot_ra226", "Radium226", "Ra226");
        addLegacyBareIngotAliases("ingot_actinium", "Actinium227", "Ac227");
        addLegacyBareIngotAliases("ingot_co60", "Cobalt60", "Co60");
        addLegacyBareIngotAliases("ingot_au198", "Gold198", "Au198");
        addLegacyBareIngotAliases("ingot_pb209", "Lead209", "Pb209");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_euphemium", "Euphemium");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_osmiridium", "Osmiridium");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_mercury", "Mercury");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_gh336", "Ghiorsium336", "Gh336");
        addLegacyBareIngotAliases("ingot_gh336", "Ghiorsium336", "Gh336");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_starmetal", "Starmetal");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_schrabidium", "Schrabidium");
        addLegacyBareIngotAliases("ingot_schrabidium", "Schrabidium");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_schrabidate", "Schrabidate");
        addLegacyBareIngotAliases("ingot_schrabidate", "Schrabidate");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_schraranium", "Schraranium");
        addLegacyBareIngotAliases("ingot_schraranium", "Schraranium");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_solinium", "Solinium");
        addLegacyBareIngotAliases("ingot_solinium", "Solinium");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_mud", "WatzMud");
        addLegacyBareIngotAliases("ingot_mud", "WatzMud");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_phosphorus", "WhitePhosphorus");
        addLegacyBareIngotAliases("ingot_phosphorus", "WhitePhosphorus");

        addLegacyMaterialAliases("ingot", "ingots", "ingot_titanium", "Titanium");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_red_copper", "Mingrade");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_redstone", "Redstone");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_neodymium", "Neodymium");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_borax", "Borax");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_sodium", "Sodium");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_strontium", "Strontium");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_slag", "Slag");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_tungsten", "Tungsten");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_aluminium", "Aluminum");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_steel", "Steel");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_tcalloy", "TcAlloy");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_cdalloy", "CdAlloy");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_bismuth_bronze", "BismuthBronze");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_arsenic_bronze", "ArsenicBronze");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_bscco", "BSCCO");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_lead", "Lead");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_bismuth", "Bismuth", "AnyBismoid");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_arsenic", "Arsenic", "AnyBismoid");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_calcium", "Calcium");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_cadmium", "Cadmium");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_tantalium", "Tantalum");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_niobium", "Niobium");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_lanthanium", "Lanthanium", "Lanthanum");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_beryllium", "Beryllium");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_silicon", "Silicon");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_ferrouranium", "Ferrouranium");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_asbestos", "Asbestos");
        addLegacyBareIngotAliases("ingot_asbestos", "Asbestos");
        addLegacyBareIngotAliases("lithium", "Lithium");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_cobalt", "Cobalt");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_boron", "Boron");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_fiberglass", "Fiberglass");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_graphite", "Graphite", "Carbon");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_tungsten_carbide", "TungstenCarbide");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_polymer", "Polymer");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_bakelite", "Bakelite");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_biorubber", "Latex");
        addLegacyForgeTag("ingots/biorubber", "ingot_biorubber");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_rubber", "Rubber");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_pc", "Polycarbonate");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_pvc", "PVC");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_magnetized_tungsten", "MagnetizedTungsten");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_desh", "WorkersAlloy");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_gunmetal", "GunMetal");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_weaponsteel", "WeaponSteel");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_dura_steel", "DuraSteel");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_combine_steel", "CMBSteel");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_saturnite", "Saturnite");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_meteorite", "Meteorite");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_dineutronium", "Dineutronium");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_electronium", "Electronium");
        addLegacyMaterialAliases("ingot", "ingots", "ingot_cft", "CFT");
        addLegacyMaterialAliases("bedrockorefragment", "bedrock_ore_fragments", "fragment_iron", "Iron");
        addLegacyMaterialAliases("ingot", "ingots", "fragment_coltan", "Coltan");
        addLegacyMaterialAliases("gem", "gems", "gem_tantalium", "Tantalum");
        addLegacyMaterialAliases("gem", "gems", "gem_sodalite", "Sodalite");
        addLegacyMaterialAliases("gem", "gems", "gem_volcanic", "Volcanic");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_tantalium", "Tantalum");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_osmiridium", "Osmiridium");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_desh", "WorkersAlloy");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_dineutronium", "Dineutronium");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_niobium", "Niobium");

        addLegacyMaterialAliases("dust", "dusts", "powder_uranium", "Uranium");
        addLegacyMaterialAliases("dust", "dusts", "powder_plutonium", "Plutonium");
        addLegacyMaterialAliases("dust", "dusts", "powder_thorium", "Thorium232", "Th232", "Thorium");
        addLegacyMaterialAliases("dust", "dusts", "powder_titanium", "Titanium");
        addLegacyMaterialAliases("dust", "dusts", "powder_tungsten", "Tungsten");
        addLegacyMaterialAliases("dust", "dusts", "powder_copper", "Copper");
        addLegacyMaterialAliases("dust", "dusts", "powder_iron", "Iron");
        addLegacyMaterialAliases("dust", "dusts", "powder_steel", "Steel");
        addLegacyMaterialAliases("dustTiny", "tiny_dusts", "powder_steel_tiny", "Steel");
        addLegacyMaterialAliases("dust", "dusts", "powder_boron", "Boron");
        addLegacyMaterialAliases("dustTiny", "tiny_dusts", "powder_boron_tiny", "Boron");
        addLegacyMaterialAliases("dust", "dusts", "powder_lead", "Lead");
        addLegacyMaterialAliases("dust", "dusts", "powder_lithium", "Lithium");
        addLegacyMaterialAliases("dustTiny", "tiny_dusts", "powder_lithium_tiny", "Lithium");
        addLegacyMaterialAliases("dust", "dusts", "powder_cobalt", "Cobalt");
        addLegacyMaterialAliases("dustTiny", "tiny_dusts", "powder_cobalt_tiny", "Cobalt");
        addLegacyMaterialAliases("dust", "dusts", "powder_neptunium", "Neptunium237", "Np237", "Neptunium");
        addLegacyMaterialAliases("dust", "dusts", "powder_sodium", "Sodium");
        addLegacyMaterialAliases("dust", "dusts", "powder_schrabidium", "Schrabidium");
        addLegacyMaterialAliases("dust", "dusts", "powder_schrabidate", "Schrabidate");
        addLegacyMaterialAliases("dust", "dusts", "powder_dura_steel", "DuraSteel");
        addLegacyMaterialAliases("dust", "dusts", "powder_combine_steel", "CMBSteel");
        addLegacyMaterialAliases("dust", "dusts", "powder_calcium", "Calcium");
        addLegacyMaterialAliases("dust", "dusts", "powder_cadmium", "Cadmium");
        addLegacyMaterialAliases("dust", "dusts", "powder_bismuth", "Bismuth");
        addLegacyMaterialAliases("dust", "dusts", "powder_beryllium", "Beryllium");
        addLegacyMaterialAliases("dust", "dusts", "powder_gold", "Gold");
        addLegacyMaterialAliases("dust", "dusts", "powder_niobium", "Niobium");
        addLegacyMaterialAliases("dustTiny", "tiny_dusts", "powder_niobium_tiny", "Niobium");
        addLegacyMaterialAliases("dust", "dusts", "powder_neodymium", "Neodymium");
        addLegacyMaterialAliases("dustTiny", "tiny_dusts", "powder_neodymium_tiny", "Neodymium");
        addLegacyMaterialAliases("dust", "dusts", "powder_cerium", "Cerium");
        addLegacyMaterialAliases("dustTiny", "tiny_dusts", "powder_cerium_tiny", "Cerium");
        addLegacyMaterialAliases("dust", "dusts", "powder_lanthanium", "Lanthanium", "Lanthanum");
        addLegacyMaterialAliases("dustTiny", "tiny_dusts", "powder_lanthanium_tiny", "Lanthanium", "Lanthanum");
        addLegacyMaterialAliases("dust", "dusts", "powder_zirconium", "Zirconium");
        addLegacyMaterialAliases("dust", "dusts", "powder_bromine", "Bromine");
        addLegacyMaterialAliases("dust", "dusts", "powder_asbestos", "Asbestos");
        addLegacyMaterialAliases("dust", "dusts", "powder_molysite", "Molysite");
        addLegacyMaterialAliases("dust", "dusts", "powder_astatine", "Astatine");
        addLegacyMaterialAliases("dust", "dusts", "powder_ferrouranium", "Ferrouranium");
        addLegacyMaterialAliases("dust", "dusts", "powder_iodine", "Iodine");
        addLegacyMaterialAliases("dust", "dusts", "powder_strontium", "Strontium");
        addLegacyMaterialAliases("dust", "dusts", "powder_polonium", "Polonium210", "Po210", "Polonium");
        addLegacyMaterialAliases("dust", "dusts", "powder_ra226", "Radium226", "Ra226");
        addLegacyMaterialAliases("dust", "dusts", "powder_co60", "Cobalt60", "Co60");
        addLegacyMaterialAliases("dust", "dusts", "powder_actinium", "Actinium", "Actinium227", "Ac227");
        addLegacyMaterialAliases("dustTiny", "tiny_dusts", "powder_actinium_tiny", "Actinium", "Actinium227", "Ac227");
        addLegacyMaterialAliases("dust", "dusts", "powder_sr90", "Strontium90", "Sr90");
        addLegacyMaterialAliases("dustTiny", "tiny_dusts", "powder_sr90_tiny", "Strontium90", "Sr90");
        addLegacyMaterialAliases("dust", "dusts", "powder_i131", "Iodine131", "I131");
        addLegacyMaterialAliases("dustTiny", "tiny_dusts", "powder_i131_tiny", "Iodine131", "I131");
        addLegacyMaterialAliases("dust", "dusts", "powder_xe135", "Xenon135", "Xe135");
        addLegacyMaterialAliases("dustTiny", "tiny_dusts", "powder_xe135_tiny", "Xenon135", "Xe135");
        addLegacyMaterialAliases("dust", "dusts", "powder_cs137", "Caesium137", "Cs137");
        addLegacyMaterialAliases("dustTiny", "tiny_dusts", "powder_cs137_tiny", "Caesium137", "Cs137");
        addLegacyMaterialAliases("dust", "dusts", "powder_au198", "Gold198", "Au198");
        addLegacyMaterialAliases("dust", "dusts", "powder_at209", "Astatine209", "At209");
        addLegacyMaterialAliases("dust", "dusts", "powder_euphemium", "Euphemium");
        addLegacyMaterialAliases("dust", "dusts", "powder_caesium", "Caesium");
        addLegacyMaterialAliases("dust", "dusts", "powder_coltan_ore", "Coltan");
        addLegacyMaterialAliases("dust", "dusts", "powder_tantalium", "Tantalum");
        addLegacyMaterialAliases("dust", "dusts", "powder_coal", "Coal");
        addLegacyMaterialAliases("dustTiny", "tiny_dusts", "powder_coal_tiny", "Coal");
        addLegacyMaterialAliases("dust", "dusts", "powder_lignite", "Lignite");
        addLegacyMaterialAliases("dust", "dusts", "powder_quartz", "NetherQuartz", "Quartz");
        addLegacyMaterialAliases("dust", "dusts", "powder_lapis", "Lapis");
        addLegacyMaterialAliases("dust", "dusts", "powder_diamond", "Diamond");
        addLegacyMaterialAliases("dust", "dusts", "powder_emerald", "Emerald");
        addLegacyMaterialAliases("dust", "dusts", "powder_limestone", "Limestone");
        addLegacyMaterialAliases("dust", "dusts", "powder_fire", "RedPhosphorus");
        addLegacyMaterialAliases("dust", "dusts", "sulfur", "Sulfur");
        addLegacyMaterialAliases("dust", "dusts", "niter", "Saltpeter", "Niter");
        addLegacyMaterialAliases("dust", "dusts", "fluorite", "Fluorite");
        addLegacyMaterialAliases("dust", "dusts", "powder_chlorocalcite", "Chlorocalcite");

        addLegacyMaterialAliases("plate", "plates", "plate_iron", "Iron");
        addLegacyMaterialAliases("plate", "plates", "plate_gold", "Gold");
        addLegacyMaterialAliases("plate", "plates", "plate_steel", "Steel");
        addLegacyMaterialAliases("plate", "plates", "plate_copper", "Copper");
        addLegacyMaterialAliases("plate", "plates", "plate_lead", "Lead");
        addLegacyMaterialAliases("plate", "plates", "plate_titanium", "Titanium");
        addLegacyMaterialAliases("plate", "plates", "plate_aluminium", "Aluminum");
        addLegacyMaterialAliases("plate", "plates", "plate_dura_steel", "DuraSteel");
        addLegacyMaterialAliases("plate", "plates", "plate_gunmetal", "GunMetal");
        addLegacyMaterialAliases("plate", "plates", "plate_weaponsteel", "WeaponSteel");
        addLegacyMaterialAliases("plate", "plates", "plate_schrabidium", "Schrabidium");
        addLegacyMaterialAliases("plate", "plates", "plate_combine_steel", "CMBSteel");
        addLegacyMaterialAliases("plate", "plates", "plate_saturnite", "Saturnite");

        addLegacyMaterialAliases("nugget", "nuggets", "nugget_uranium", "Uranium");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_u233", "Uranium233", "U233");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_u235", "Uranium235", "U235");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_u238", "Uranium238", "U238");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_th232", "Thorium232", "Th232", "Thorium");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_plutonium", "Plutonium");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_pu238", "Plutonium238", "Pu238");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_pu239", "Plutonium239", "Pu239");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_pu240", "Plutonium240", "Pu240");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_pu241", "Plutonium241", "Pu241");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_pu_mix", "PlutoniumRG");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_am241", "Americium241", "Am241");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_am242", "Americium242", "Am242");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_am_mix", "AmericiumRG");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_neptunium", "Neptunium237", "Np237", "Neptunium");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_schrabidium", "Schrabidium");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_zirconium", "Zirconium");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_beryllium", "Beryllium");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_polonium", "Polonium210", "Po210", "Polonium");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_technetium", "Technetium99", "Tc99");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_cobalt", "Cobalt");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_co60", "Cobalt60", "Co60");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_sr90", "Strontium90", "Sr90");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_au198", "Gold198", "Au198");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_pb209", "Lead209", "Pb209");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_euphemium", "Euphemium");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_lead", "Lead");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_gh336", "Ghiorsium336", "Gh336");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_ra226", "Radium226", "Ra226");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_actinium", "Actinium227", "Ac227");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_solinium", "Solinium");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_bismuth", "Bismuth", "AnyBismoid");
        addLegacyMaterialAliases("nugget", "nuggets", "nugget_arsenic", "Arsenic", "AnyBismoid");
        addLegacyMaterialAliases("nugget", "nuggets", "fragment_niobium", "Niobium");
        addLegacyMaterialAliases("nugget", "nuggets", "fragment_cobalt", "Cobalt");
        addLegacyMaterialAliases("nugget", "nuggets", "fragment_boron", "Boron");
        addLegacyMaterialAliases("nugget", "nuggets", "fragment_lanthanium", "Lanthanium", "Lanthanum");
        addLegacyMaterialAliases("nugget", "nuggets", "fragment_neodymium", "Neodymium");

        addLegacyMaterialAliases("billet", "billets", "billet_uranium", "Uranium");
        addLegacyMaterialAliases("billet", "billets", "billet_u233", "Uranium233", "U233");
        addLegacyMaterialAliases("billet", "billets", "billet_u235", "Uranium235", "U235");
        addLegacyMaterialAliases("billet", "billets", "billet_u238", "Uranium238", "U238");
        addLegacyMaterialAliases("billet", "billets", "billet_th232", "Thorium232", "Th232", "Thorium");
        addLegacyMaterialAliases("billet", "billets", "billet_plutonium", "Plutonium");
        addLegacyMaterialAliases("billet", "billets", "billet_pu238", "Plutonium238", "Pu238");
        addLegacyMaterialAliases("billet", "billets", "billet_pu239", "Plutonium239", "Pu239");
        addLegacyMaterialAliases("billet", "billets", "billet_pu240", "Plutonium240", "Pu240");
        addLegacyMaterialAliases("billet", "billets", "billet_pu241", "Plutonium241", "Pu241");
        addLegacyMaterialAliases("billet", "billets", "billet_pu_mix", "PlutoniumRG");
        addLegacyMaterialAliases("billet", "billets", "billet_am241", "Americium241", "Am241");
        addLegacyMaterialAliases("billet", "billets", "billet_am242", "Americium242", "Am242");
        addLegacyMaterialAliases("billet", "billets", "billet_am_mix", "AmericiumRG");
        addLegacyMaterialAliases("billet", "billets", "billet_neptunium", "Neptunium237", "Np237", "Neptunium");
        addLegacyMaterialAliases("billet", "billets", "billet_polonium", "Polonium210", "Po210", "Polonium");
        addLegacyMaterialAliases("billet", "billets", "billet_technetium", "Technetium99", "Tc99");
        addLegacyMaterialAliases("billet", "billets", "billet_cobalt", "Cobalt");
        addLegacyMaterialAliases("billet", "billets", "billet_co60", "Cobalt60", "Co60");
        addLegacyMaterialAliases("billet", "billets", "billet_sr90", "Strontium90", "Sr90");
        addLegacyMaterialAliases("billet", "billets", "billet_au198", "Gold198", "Au198");
        addLegacyMaterialAliases("billet", "billets", "billet_pb209", "Lead209", "Pb209");
        addLegacyMaterialAliases("billet", "billets", "billet_ra226", "Radium226", "Ra226");
        addLegacyMaterialAliases("billet", "billets", "billet_actinium", "Actinium227", "Ac227");
        addLegacyMaterialAliases("billet", "billets", "billet_solinium", "Solinium");
        addLegacyMaterialAliases("billet", "billets", "billet_beryllium", "Beryllium");
        addLegacyMaterialAliases("billet", "billets", "billet_schrabidium", "Schrabidium");
        addLegacyMaterialAliases("billet", "billets", "billet_bismuth", "Bismuth");
        addLegacyMaterialAliases("billet", "billets", "billet_silicon", "Silicon");
        addLegacyMaterialAliases("billet", "billets", "billet_zirconium", "Zirconium");
        addLegacyMaterialAliases("billet", "billets", "billet_gh336", "Ghiorsium336", "Gh336");

        addLegacyMaterialAliases("bolt", "bolts", "bolt_steel", "Steel");
        addLegacyMaterialAliases("bolt", "bolts", "bolt_tungsten", "Tungsten");
        addLegacyMaterialAliases("bolt", "bolts", "bolt_dura_steel", "DuraSteel");
        addLegacyMaterialAliases("shell", "shells", "shell_aluminium", "Aluminum", "Aluminium");
        addLegacyMaterialAliases("shell", "shells", "shell_copper", "Copper");
        addLegacyMaterialAliases("shell", "shells", "shell_steel", "Steel");
        addLegacyMaterialAliases("shell", "shells", "shell_titanium", "Titanium");
        addLegacyMaterialAliases("shell", "shells", "shell_weaponsteel", "WeaponSteel");
        addLegacyMaterialAliases("shell", "shells", "shell_saturnite", "Saturnite");
        addLegacyMaterialAliases("gunMechanism", "gun_mechanisms", "mechanism_gunmetal", "GunMetal");
        addLegacyMaterialAliases("gunMechanism", "gun_mechanisms", "mechanism_weaponsteel", "WeaponSteel");
        addLegacyMaterialAliases("gunMechanism", "gun_mechanisms", "mechanism_saturnite", "Saturnite");
        addLegacyMaterialAliases("barrelLight", "light_barrels", "barrel_light_steel", "Steel");
        addLegacyMaterialAliases("barrelLight", "light_barrels", "barrel_light_gunmetal", "GunMetal");
        addLegacyMaterialAliases("barrelLight", "light_barrels", "barrel_light_dura_steel", "DuraSteel");
        addLegacyMaterialAliases("barrelLight", "light_barrels", "barrel_light_desh", "WorkersAlloy");
        addLegacyMaterialAliases("barrelLight", "light_barrels", "barrel_light_weaponsteel", "WeaponSteel");
        addLegacyMaterialAliases("barrelLight", "light_barrels", "barrel_light_saturnite", "Saturnite");
        addLegacyMaterialAliases("barrelLight", "light_barrels", "barrel_light_bismuth_bronze", "BismuthBronze");
        addLegacyMaterialAliases("barrelLight", "light_barrels", "barrel_light_arsenic_bronze", "ArsenicBronze");
        addLegacyMaterialAliases("barrelLight", "light_barrels", "barrel_light_tcalloy", "TcAlloy");
        addLegacyMaterialAliases("barrelLight", "light_barrels", "barrel_light_cdalloy", "CdAlloy");
        addLegacyMaterialAliases("barrelHeavy", "heavy_barrels", "barrel_heavy_steel", "Steel");
        addLegacyMaterialAliases("barrelHeavy", "heavy_barrels", "barrel_heavy_gunmetal", "GunMetal");
        addLegacyMaterialAliases("barrelHeavy", "heavy_barrels", "barrel_heavy_dura_steel", "DuraSteel");
        addLegacyMaterialAliases("barrelHeavy", "heavy_barrels", "barrel_heavy_desh", "WorkersAlloy");
        addLegacyMaterialAliases("barrelHeavy", "heavy_barrels", "barrel_heavy_weaponsteel", "WeaponSteel");
        addLegacyMaterialAliases("barrelHeavy", "heavy_barrels", "barrel_heavy_saturnite", "Saturnite");
        addLegacyMaterialAliases("barrelHeavy", "heavy_barrels", "barrel_heavy_ferrouranium", "Ferrouranium");
        addLegacyMaterialAliases("barrelHeavy", "heavy_barrels", "barrel_heavy_tcalloy", "TcAlloy");
        addLegacyMaterialAliases("barrelHeavy", "heavy_barrels", "barrel_heavy_cdalloy", "CdAlloy");
        addLegacyMaterialAliases("receiverLight", "light_receivers", "receiver_light_steel", "Steel");
        addLegacyMaterialAliases("receiverLight", "light_receivers", "receiver_light_gunmetal", "GunMetal");
        addLegacyMaterialAliases("receiverLight", "light_receivers", "receiver_light_dura_steel", "DuraSteel");
        addLegacyMaterialAliases("receiverLight", "light_receivers", "receiver_light_desh", "WorkersAlloy");
        addLegacyMaterialAliases("receiverLight", "light_receivers", "receiver_light_weaponsteel", "WeaponSteel");
        addLegacyMaterialAliases("receiverLight", "light_receivers", "receiver_light_saturnite", "Saturnite");
        addLegacyMaterialAliases("receiverLight", "light_receivers", "receiver_light_bismuth_bronze", "BismuthBronze");
        addLegacyMaterialAliases("receiverLight", "light_receivers", "receiver_light_arsenic_bronze", "ArsenicBronze");
        addLegacyMaterialAliases("receiverLight", "light_receivers", "receiver_light_tcalloy", "TcAlloy");
        addLegacyMaterialAliases("receiverLight", "light_receivers", "receiver_light_cdalloy", "CdAlloy");
        addLegacyMaterialAliases("receiverHeavy", "heavy_receivers", "receiver_heavy_dura_steel", "DuraSteel");
        addLegacyMaterialAliases("receiverHeavy", "heavy_receivers", "receiver_heavy_gunmetal", "GunMetal");
        addLegacyMaterialAliases("receiverHeavy", "heavy_receivers", "receiver_heavy_weaponsteel", "WeaponSteel");
        addLegacyMaterialAliases("receiverHeavy", "heavy_receivers", "receiver_heavy_saturnite", "Saturnite");
        addLegacyMaterialAliases("receiverHeavy", "heavy_receivers", "receiver_heavy_ferrouranium", "Ferrouranium");
        addLegacyMaterialAliases("receiverHeavy", "heavy_receivers", "receiver_heavy_tcalloy", "TcAlloy");
        addLegacyMaterialAliases("receiverHeavy", "heavy_receivers", "receiver_heavy_cdalloy", "CdAlloy");
        addLegacyMaterialAliases("receiverHeavy", "heavy_receivers", "receiver_heavy_bismuth_bronze", "BismuthBronze");
        addLegacyMaterialAliases("receiverHeavy", "heavy_receivers", "receiver_heavy_arsenic_bronze", "ArsenicBronze");
        addLegacyMaterialAliases("stock", "stocks", "stock_wood", "Wood");
        addLegacyMaterialAliases("stock", "stocks", "stock_polymer", "Polymer");
        addLegacyMaterialAliases("stock", "stocks", "stock_bakelite", "Bakelite");
        addLegacyMaterialAliases("stock", "stocks", "stock_pc", "Polycarbonate");
        addLegacyMaterialAliases("stock", "stocks", "stock_pvc", "PVC");
        addLegacyMaterialAliases("stock", "stocks", "stock_desh", "WorkersAlloy");
        addLegacyMaterialAliases("stock", "stocks", "stock_gunmetal", "GunMetal");
        addLegacyMaterialAliases("stock", "stocks", "stock_weaponsteel", "WeaponSteel");
        addLegacyMaterialAliases("stock", "stocks", "stock_saturnite", "Saturnite");
        addLegacyMaterialAliases("grip", "grips", "grip_wood", "Wood");
        addLegacyMaterialAliases("grip", "grips", "grip_ivory", "Bone");
        addLegacyMaterialAliases("grip", "grips", "grip_steel", "Steel");
        addLegacyMaterialAliases("grip", "grips", "grip_dura_steel", "DuraSteel");
        addLegacyMaterialAliases("grip", "grips", "grip_desh", "WorkersAlloy");
        addLegacyMaterialAliases("grip", "grips", "grip_gunmetal", "GunMetal");
        addLegacyMaterialAliases("grip", "grips", "grip_weaponsteel", "WeaponSteel");
        addLegacyMaterialAliases("grip", "grips", "grip_saturnite", "Saturnite");
        addLegacyMaterialAliases("grip", "grips", "grip_polymer", "Polymer");
        addLegacyMaterialAliases("grip", "grips", "grip_bakelite", "Bakelite");
        addLegacyMaterialAliases("grip", "grips", "grip_pc", "Polycarbonate");
        addLegacyMaterialAliases("grip", "grips", "grip_pvc", "PVC");
        addLegacyMaterialAliases("grip", "grips", "grip_rubber", "Rubber");
        addLegacyMaterialAliases("wireFine", "wires", "wire_fine_carbon", "Carbon");
        addLegacyMaterialAliases("wireFine", "wires", "wire_gold", "Gold");
        addLegacyMaterialAliases("wireFine", "wires", "wire_fine_aluminium", "Aluminum", "Aluminium");
        addLegacyMaterialAliases("wireFine", "wires", "wire_fine_copper", "Copper");
        addLegacyMaterialAliases("wireFine", "wires", "wire_fine_mingrade", "Mingrade");
        addLegacyMaterialAliases("wireFine", "wires", "wire_fine_tungsten", "Tungsten");
        addLegacyMaterialAliases("wireFine", "wires", "wire_fine_schrabidium", "Schrabidium");
        addLegacyMaterialAliases("wireFine", "wires", "wire_fine_magnetized_tungsten", "MagnetizedTungsten");
        addLegacyMaterialAliases("wireFine", "wires", "wire_fine_lead", "Lead");
        addLegacyMaterialAliases("wireFine", "wires", "wire_fine_zirconium", "Zirconium");
        addLegacyMaterialAliases("wireFine", "wires", "wire_fine_steel", "Steel");
        addLegacyMaterialAliases("wireDense", "dense_wires", "wire_dense_gold", "Gold");
        addLegacyMaterialAliases("wireDense", "dense_wires", "wire_dense_copper", "Copper");
        addLegacyMaterialAliases("wireDense", "dense_wires", "wire_dense_titanium", "Titanium");
        addLegacyMaterialAliases("wireDense", "dense_wires", "wire_dense_niobium", "Niobium");
        addLegacyMaterialAliases("wireDense", "dense_wires", "wire_dense_mingrade", "Mingrade");
        addLegacyMaterialAliases("wireDense", "dense_wires", "wire_dense_bscco", "BSCCO");
        addLegacyMaterialAliases("wireDense", "dense_wires", "wire_dense_neodymium", "Neodymium");
        addLegacyMaterialAliases("wireDense", "dense_wires", "wire_dense_schrabidium", "Schrabidium", "SA326");
        addLegacyMaterialAliases("wireDense", "dense_wires", "wire_dense_schrabidate", "Schrabidate");
        addLegacyMaterialAliases("wireDense", "dense_wires", "wire_dense_tungsten", "Tungsten");
        addLegacyMaterialAliases("wireDense", "dense_wires", "wire_dense_dineutronium", "Dineutronium");
        addLegacyMaterialAliases("plate", "plates", "plate_dineutronium", "Dineutronium");
        addLegacyMaterialAliases("wireDense", "dense_wires", "wire_dense_magnetized_tungsten", "MagnetizedTungsten");
        addLegacyMaterialAliases("wireDense", "dense_wires", "wire_dense_starmetal", "Starmetal", "Star");
        addLegacyMaterialAliases("ntmpipe", "pipes", "pipes_steel", "Steel");
        addLegacyMaterialAliases("ntmpipe", "pipes", "pipes_aluminium", "Aluminum", "Aluminium");
        addLegacyMaterialAliases("ntmpipe", "pipes", "pipes_iron", "Iron");
        addLegacyMaterialAliases("ntmpipe", "pipes", "pipes_copper", "Copper");
        addLegacyMaterialAliases("ntmpipe", "pipes", "pipes_rubber", "Rubber");
        addLegacyMaterialAliases("ntmpipe", "pipes", "pipes_dura_steel", "DuraSteel");
        addLegacyMaterialAliases("ntmpipe", "pipes", "pipes_lead", "Lead");

        addLegacyMaterialAliases("plateTriple", "cast_plates", "plate_cast_iron", "Iron");
        addLegacyMaterialAliases("plateCast", "cast_plates", "plate_cast_iron", "Iron");
        addLegacyMaterialAliases("plateTriple", "cast_plates", "plate_cast_gold", "Gold");
        addLegacyMaterialAliases("plateCast", "cast_plates", "plate_cast_gold", "Gold");
        addLegacyMaterialAliases("plateTriple", "cast_plates", "plate_cast_steel", "Steel");
        addLegacyMaterialAliases("plateCast", "cast_plates", "plate_cast_steel", "Steel");
        addLegacyMaterialAliases("plateTriple", "cast_plates", "plate_cast_lead", "Lead");
        addLegacyMaterialAliases("plateCast", "cast_plates", "plate_cast_lead", "Lead");
        addLegacyMaterialAliases("plateTriple", "cast_plates", "plate_cast_copper", "Copper");
        addLegacyMaterialAliases("plateCast", "cast_plates", "plate_cast_copper", "Copper");
        addLegacyMaterialAliases("plateTriple", "cast_plates", "plate_cast_titanium", "Titanium");
        addLegacyMaterialAliases("plateCast", "cast_plates", "plate_cast_titanium", "Titanium");
        addLegacyMaterialAliases("plateTriple", "cast_plates", "plate_cast_aluminium", "Aluminum");
        addLegacyMaterialAliases("plateCast", "cast_plates", "plate_cast_aluminium", "Aluminum");
        addLegacyMaterialAliases("plateTriple", "cast_plates", "plate_cast_dura_steel", "DuraSteel");
        addLegacyMaterialAliases("plateCast", "cast_plates", "plate_cast_dura_steel", "DuraSteel");
        addLegacyMaterialAliases("plateTriple", "cast_plates", "plate_cast_bismuth_bronze", "BismuthBronze");
        addLegacyMaterialAliases("plateCast", "cast_plates", "plate_cast_bismuth_bronze", "BismuthBronze");
        addLegacyMaterialAliases("plateTriple", "cast_plates", "plate_cast_arsenic_bronze", "ArsenicBronze");
        addLegacyMaterialAliases("plateCast", "cast_plates", "plate_cast_arsenic_bronze", "ArsenicBronze");
        addLegacyMaterialAliases("plateTriple", "cast_plates", "plate_cast_combine_steel", "CMBSteel");
        addLegacyMaterialAliases("plateCast", "cast_plates", "plate_cast_combine_steel", "CMBSteel");
        addLegacyMaterialAliases("plateTriple", "cast_plates", "plate_cast_ferrouranium", "Ferrouranium");
        addLegacyMaterialAliases("plateCast", "cast_plates", "plate_cast_ferrouranium", "Ferrouranium");
        addLegacyMaterialAliases("plateTriple", "cast_plates", "plate_cast_tungsten", "Tungsten");
        addLegacyMaterialAliases("plateCast", "cast_plates", "plate_cast_tungsten", "Tungsten");
        addLegacyMaterialAliases("plateTriple", "cast_plates", "plate_cast_zirconium", "Zirconium");
        addLegacyMaterialAliases("plateCast", "cast_plates", "plate_cast_zirconium", "Zirconium");
        addLegacyMaterialAliases("plateCast", "cast_plates", "plate_cast_starmetal", "Starmetal", "Star");
        addLegacyMaterialAliases("plateTriple", "cast_plates", "plate_cast_osmiridium", "Osmiridium");
        addLegacyMaterialAliases("plateCast", "cast_plates", "plate_cast_osmiridium", "Osmiridium");
        addLegacyMaterialAliases("plateTriple", "cast_plates", "plate_cast_schrabidium", "Schrabidium");
        addLegacyMaterialAliases("plateCast", "cast_plates", "plate_cast_schrabidium", "Schrabidium");
        addLegacyMaterialAliases("plateTriple", "cast_plates", "plate_cast_schrabidate", "Schrabidate");
        addLegacyMaterialAliases("plateCast", "cast_plates", "plate_cast_schrabidate", "Schrabidate");
        addLegacyMaterialAliases("plateTriple", "cast_plates", "plate_cast_bismuth", "Bismuth");
        addLegacyMaterialAliases("plateCast", "cast_plates", "plate_cast_bismuth", "Bismuth");
        addLegacyMaterialAliases("plateCast", "cast_plates", "plate_cast_desh", "WorkersAlloy");
        addLegacyMaterialAliases("plateCast", "cast_plates", "plate_cast_weaponsteel", "WeaponSteel");
        addLegacyMaterialAliases("plateCast", "cast_plates", "plate_cast_saturnite", "Saturnite");
        addLegacyMaterialAliases("plateCast", "cast_plates", "plate_cast_tcalloy", "TcAlloy");
        addLegacyMaterialAliases("plateCast", "cast_plates", "plate_cast_cdalloy", "CdAlloy");
        addLegacyMaterialAliases("plateSextuple", "welded_plates", "plate_welded_iron", "Iron");
        addLegacyMaterialAliases("plateSextuple", "welded_plates", "plate_welded_steel", "Steel");
        addLegacyMaterialAliases("plateSextuple", "welded_plates", "plate_welded_copper", "Copper");
        addLegacyMaterialAliases("plateSextuple", "welded_plates", "plate_welded_titanium", "Titanium");
        addLegacyMaterialAliases("plateSextuple", "welded_plates", "plate_welded_zirconium", "Zirconium");
        addLegacyMaterialAliases("plateSextuple", "welded_plates", "plate_welded_aluminium", "Aluminum", "Aluminium");
        addLegacyMaterialAliases("plateSextuple", "welded_plates", "plate_welded_tcalloy", "TcAlloy");
        addLegacyMaterialAliases("plateSextuple", "welded_plates", "plate_welded_cdalloy", "CdAlloy");
        addLegacyMaterialAliases("plateSextuple", "welded_plates", "plate_welded_tungsten", "Tungsten");
        addLegacyMaterialAliases("plateSextuple", "welded_plates", "plate_welded_combine_steel", "CMBSteel", "CombineSteel");
        addLegacyMaterialAliases("plateWelded", "welded_plates", "plate_welded_combine_steel", "CMBSteel", "CombineSteel");
        addLegacyMaterialAliases("plateWelded", "welded_plates", "plate_welded_osmiridium", "Osmiridium");
        addLegacyForgeTag("ingots/any_bismoid_bronze", "ingot_bismuth_bronze", "ingot_arsenic_bronze");
        addLegacyForgeTag("cast_plates/any_bismoid_bronze", "plate_cast_bismuth_bronze", "plate_cast_arsenic_bronze");
        addLegacyForgeTag("ingots/any_resistant_alloy", "ingot_tcalloy", "ingot_cdalloy");
        addLegacyForgeTag("cast_plates/any_resistant_alloy", "plate_cast_tcalloy", "plate_cast_cdalloy");
        addLegacyForgeTag("welded_plates/any_resistant_alloy", "plate_welded_tcalloy", "plate_welded_cdalloy");
        addLegacyForgeTag("light_barrels/any_resistant_alloy", "barrel_light_tcalloy", "barrel_light_cdalloy");
        addLegacyForgeTag("heavy_barrels/any_resistant_alloy", "barrel_heavy_tcalloy", "barrel_heavy_cdalloy");
        addLegacyForgeTag("light_receivers/any_resistant_alloy", "receiver_light_tcalloy", "receiver_light_cdalloy");
        addLegacyForgeTag("heavy_receivers/any_resistant_alloy", "receiver_heavy_tcalloy", "receiver_heavy_cdalloy");
        addLegacyForgeTag("light_barrels/any_bismoid_bronze", "barrel_light_bismuth_bronze", "barrel_light_arsenic_bronze");
        addLegacyForgeTag("light_receivers/any_bismoid_bronze", "receiver_light_bismuth_bronze", "receiver_light_arsenic_bronze");
        addLegacyForgeTag("heavy_receivers/any_bismoid_bronze", "receiver_heavy_bismuth_bronze", "receiver_heavy_arsenic_bronze");
        addLegacyForgeTag("stocks/any_plastic", "stock_polymer", "stock_bakelite");
        addLegacyForgeTag("grips/any_plastic", "grip_polymer", "grip_bakelite");
        addLegacyForgeTag("stocks/any_hardplastic", "stock_pc", "stock_pvc");
        addLegacyForgeTag("grips/any_hardplastic", "grip_pc", "grip_pvc");
        addLegacyForgeTag("welded_plates/zirconium", "plate_welded_zirconium");
        addLegacyForgeTag("welded_plates/cmb_steel", "plate_welded_combine_steel");
        addLegacyForgeTag("plates/welded_copper", "plate_welded_copper");
        addLegacyForgeTag("plates/welded_zirconium", "plate_welded_zirconium");
        addLegacyForgeTag("ingots/chainsteel", "ingot_chainsteel");
        tag(forgeItemTag("storage_blocks/fiberglass")).add(ModBlocks.legacyBlock("block_fiberglass").get().asItem());
        tag(forgeItemTag("storage_blocks/asbestos")).add(ModBlocks.legacyBlock("block_asbestos").get().asItem());
        tag(forgeItemTag("storage_blocks/whitephosphorus")).add(ModBlocks.legacyBlock("block_white_phosphorus").get().asItem());
        tag(forgeItemTag("storage_blocks/uranium")).add(ModBlocks.legacyBlock("block_uranium").get().asItem());
        tag(forgeItemTag("storage_blocks/uranium233")).add(ModBlocks.legacyBlock("block_u233").get().asItem());
        tag(forgeItemTag("storage_blocks/u233")).add(ModBlocks.legacyBlock("block_u233").get().asItem());
        tag(forgeItemTag("storage_blocks/uranium235")).add(ModBlocks.legacyBlock("block_u235").get().asItem());
        tag(forgeItemTag("storage_blocks/u235")).add(ModBlocks.legacyBlock("block_u235").get().asItem());
        tag(forgeItemTag("storage_blocks/uranium238")).add(ModBlocks.legacyBlock("block_u238").get().asItem());
        tag(forgeItemTag("storage_blocks/u238")).add(ModBlocks.legacyBlock("block_u238").get().asItem());
        tag(forgeItemTag("storage_blocks/thorium232")).add(ModBlocks.legacyBlock("block_thorium").get().asItem());
        tag(forgeItemTag("storage_blocks/th232")).add(ModBlocks.legacyBlock("block_thorium").get().asItem());
        tag(forgeItemTag("storage_blocks/thorium")).add(ModBlocks.legacyBlock("block_thorium").get().asItem());
        tag(forgeItemTag("storage_blocks/plutonium")).add(ModBlocks.legacyBlock("block_plutonium").get().asItem());
        tag(forgeItemTag("storage_blocks/plutonium238")).add(ModBlocks.legacyBlock("block_pu238").get().asItem());
        tag(forgeItemTag("storage_blocks/pu238")).add(ModBlocks.legacyBlock("block_pu238").get().asItem());
        tag(forgeItemTag("storage_blocks/plutonium239")).add(ModBlocks.legacyBlock("block_pu239").get().asItem());
        tag(forgeItemTag("storage_blocks/pu239")).add(ModBlocks.legacyBlock("block_pu239").get().asItem());
        tag(forgeItemTag("storage_blocks/plutonium240")).add(ModBlocks.legacyBlock("block_pu240").get().asItem());
        tag(forgeItemTag("storage_blocks/pu240")).add(ModBlocks.legacyBlock("block_pu240").get().asItem());
        tag(forgeItemTag("storage_blocks/plutonium_rg")).add(ModBlocks.legacyBlock("block_pu_mix").get().asItem());
        tag(forgeItemTag("storage_blocks/neptunium237")).add(ModBlocks.legacyBlock("block_neptunium").get().asItem());
        tag(forgeItemTag("storage_blocks/np237")).add(ModBlocks.legacyBlock("block_neptunium").get().asItem());
        tag(forgeItemTag("storage_blocks/neptunium")).add(ModBlocks.legacyBlock("block_neptunium").get().asItem());
        tag(forgeItemTag("storage_blocks/polonium210")).add(ModBlocks.legacyBlock("block_polonium").get().asItem());
        tag(forgeItemTag("storage_blocks/po210")).add(ModBlocks.legacyBlock("block_polonium").get().asItem());
        tag(forgeItemTag("storage_blocks/polonium")).add(ModBlocks.legacyBlock("block_polonium").get().asItem());
        tag(forgeItemTag("storage_blocks/radium226")).add(ModBlocks.legacyBlock("block_ra226").get().asItem());
        tag(forgeItemTag("storage_blocks/ra226")).add(ModBlocks.legacyBlock("block_ra226").get().asItem());
        tag(forgeItemTag("storage_blocks/actinium227")).add(ModBlocks.legacyBlock("block_actinium").get().asItem());
        tag(forgeItemTag("storage_blocks/ac227")).add(ModBlocks.legacyBlock("block_actinium").get().asItem());
        tag(forgeItemTag("storage_blocks/solinium")).add(ModBlocks.legacyBlock("block_solinium").get().asItem());
        tag(forgeItemTag("storage_blocks/schrabidium")).add(ModBlocks.legacyBlock("block_schrabidium").get().asItem());
        tag(forgeItemTag("storage_blocks/schrabidate")).add(ModBlocks.legacyBlock("block_schrabidate").get().asItem());
        tag(forgeItemTag("storage_blocks/schraranium")).add(ModBlocks.legacyBlock("block_schraranium").get().asItem());
        // OreDictManager.ANY_CONCRETE: five base concretes plus all metadata
        // of the two colored families. Cobblestone was never a member.
        for (String blockName : List.of("concrete", "concrete_smooth", "concrete_asbestos", "ducrete",
                "ducrete_smooth", "concrete_colored", "concrete_colored_ext")) {
            Item concrete = ModBlocks.legacyBlock(blockName).get().asItem();
            addLegacyForgeTag("any/concrete", concrete);
            addLegacyForgeTag("storage_blocks/any_concrete", concrete);
        }
    }

    private void addLithographyMaterialTags() {
        for (String type : List.of("near_uv", "duv", "euv")) {
            tag(ItemTags.create(new ResourceLocation(HbmNtm.MOD_ID, "light_sources/" + type)))
                    .add(ModItems.legacyItem("light_source_" + type).get());
            tag(ItemTags.create(new ResourceLocation(HbmNtm.MOD_ID, "light_sources")))
                    .addTag(ItemTags.create(new ResourceLocation(HbmNtm.MOD_ID, "light_sources/" + type)));
        }
        tag(ItemTags.create(new ResourceLocation(HbmNtm.MOD_ID, "wafers"))).add(
                ModItems.legacyItem("silicon_wafer").get(),
                ModItems.legacyItem("silicon_wafer_phosphorus_doped").get(),
                ModItems.legacyItem("wafer_sa326_doped").get());
        tag(ItemTags.create(new ResourceLocation(HbmNtm.MOD_ID, "lithographed_wafers"))).add(
                ModItems.legacyItem("wafer_cpu").get(),
                ModItems.legacyItem("wafer_nand").get(),
                ModItems.legacyItem("wafer_ram").get(),
                ModItems.legacyItem("wafer_soc").get(),
                ModItems.legacyItem("wafer_quantum_processor").get(),
                ModItems.legacyItem("silicon_wafer_high_performance_cpu").get());
        tag(ItemTags.create(new ResourceLocation(HbmNtm.MOD_ID, "silicon_chips"))).add(
                ModItems.legacyItem("silicon_chip_cpu").get(),
                ModItems.legacyItem("silicon_chip_nand").get(),
                ModItems.legacyItem("silicon_chip_ram").get(),
                ModItems.legacyItem("silicon_chip_soc").get(),
                ModItems.legacyItem("silicon_chip_quantum_processor").get(),
                ModItems.legacyItem("silicon_chip_high_performance_cpu").get());
    }

    private void addLegacyMaterialAliases(String legacyPrefix, String aggregatePath, String itemName, String... legacyMaterials) {
        for (String legacyMaterial : legacyMaterials) {
            addLegacyForgeTag(LegacyOreDictionaryMappings.itemTagPath(legacyPrefix + legacyMaterial), itemName);
        }
        addLegacyForgeTag(aggregatePath, itemName);
    }

    private void addLegacyBareIngotAliases(String itemName, String... legacyMaterials) {
        for (String legacyMaterial : legacyMaterials) {
            addLegacyForgeTag(LegacyOreDictionaryMappings.itemTagPath(legacyMaterial), itemName);
        }
    }

    private void addLegacyFluidContainerTags() {
        for (HbmFluidContainerRegistry.ContainerEntry entry : HbmFluidContainerRegistry.getAllContainers()) {
            if (!entry.supportsItemTag()) {
                continue;
            }
            Item item = entry.fullContainer().getItem();
            tag(forgeItemTag(entry.legacyOreDictionaryName())).add(item);
            tag(forgeItemTag(entry.legacyCompatOreDictionaryName())).add(item);
        }
    }

    private void addLegacyForgeTag(String path, String... itemNames) {
        TagKey<Item> tag = forgeItemTag(path);
        for (String itemName : itemNames) {
            RegistryObject<Item> item = ModItems.legacyItem(itemName);
            if (item != null && markLegacyTagItem(tag, item.getId())) {
                tag(tag).add(item.get());
            }
        }
    }

    private void addLegacyForgeTag(String path, Item... items) {
        TagKey<Item> tag = forgeItemTag(path);
        for (Item item : items) {
            ResourceLocation itemId = ForgeRegistries.ITEMS.getKey(item);
            if (itemId != null && markLegacyTagItem(tag, itemId)) {
                tag(tag).add(item);
            }
        }
    }

    private boolean markLegacyTagItem(TagKey<Item> tag, ResourceLocation itemId) {
        return addedLegacyTagItems.computeIfAbsent(tag, ignored -> new HashSet<>()).add(itemId);
    }

    public static TagKey<Item> forgeItemTag(String path) {
        return ItemTags.create(new ResourceLocation("forge", path));
    }

    public static TagKey<Item> legacyOreItemTag(String legacyOreName) {
        return LegacyOreDictionaryMappings.itemTag(legacyOreName);
    }
}
