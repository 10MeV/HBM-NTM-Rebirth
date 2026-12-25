package com.hbm.ntm.datagen;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.registry.ModBlocks;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.data.BlockTagsProvider;
import net.minecraftforge.common.data.ExistingFileHelper;
import net.minecraftforge.registries.RegistryObject;

import java.util.concurrent.CompletableFuture;

public class HbmBlockTagsProvider extends BlockTagsProvider {
    public HbmBlockTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider, String modId, ExistingFileHelper existingFileHelper) {
        super(output, lookupProvider, modId, existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        addSourceHarvestToolTags();
        addSourceHarvestMaterialTags();
        // User-supplied modern machines retain their published tool requirements;
        // these are separate from the audited legacy harvest-tier list below.
        Block[] modernMachines = {ModBlocks.BLACK_HOLE_COMPRESSOR.get(),
                ModBlocks.SILICON_CRYSTAL_GROWER.get(), ModBlocks.WAFER_SAW.get(),
                ModBlocks.WAFER_DICER.get(), ModBlocks.ULTRAPURE_WATER_MACHINE.get()};
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(modernMachines);
        tag(BlockTags.NEEDS_IRON_TOOL).add(modernMachines);
        // Vanilla pickaxe recursively includes #rails; source wooden rail declares only axe.
        tag(BlockTags.MINEABLE_WITH_PICKAXE).remove(ModBlocks.RAIL_WOOD.get());
        tag(BlockTags.RAILS).add(ModBlocks.RAIL_WOOD.get(), ModBlocks.RAIL_NARROW.get(),
                ModBlocks.RAIL_HIGHSPEED.get(), ModBlocks.RAIL_BOOSTER.get());
        addLegacyMineable(BlockTags.STONE_ORE_REPLACEABLES, "stone_porous");
        tag(BlockTags.DOORS).add(ModBlocks.DOOR_METAL.get(), ModBlocks.DOOR_OFFICE.get(),
                ModBlocks.DOOR_BUNKER.get(), ModBlocks.DOOR_RED.get());
        tag(BlockTags.TRAPDOORS).add(ModBlocks.TRAPDOOR_STEEL.get());
        // Forge's default isLadder checks this tag, including for LadderBlock subclasses.
        tag(BlockTags.CLIMBABLE).add(ModBlocks.LADDER_STURDY.get(), ModBlocks.LADDER_GOLD.get(),
                ModBlocks.LADDER_COPPER.get(), ModBlocks.LADDER_TITANIUM.get(), ModBlocks.LADDER_STEEL.get());
        tag(forgeBlockTag("glass")).add(Blocks.GLASS, Blocks.WHITE_STAINED_GLASS,
                Blocks.ORANGE_STAINED_GLASS, Blocks.MAGENTA_STAINED_GLASS, Blocks.LIGHT_BLUE_STAINED_GLASS,
                Blocks.YELLOW_STAINED_GLASS, Blocks.LIME_STAINED_GLASS, Blocks.PINK_STAINED_GLASS,
                Blocks.GRAY_STAINED_GLASS, Blocks.LIGHT_GRAY_STAINED_GLASS, Blocks.CYAN_STAINED_GLASS,
                Blocks.PURPLE_STAINED_GLASS, Blocks.BLUE_STAINED_GLASS, Blocks.BROWN_STAINED_GLASS,
                Blocks.GREEN_STAINED_GLASS, Blocks.RED_STAINED_GLASS, Blocks.BLACK_STAINED_GLASS,
                ModBlocks.GLASS_BORON.get(), ModBlocks.GLASS_LEAD.get(), ModBlocks.GLASS_URANIUM.get(),
                ModBlocks.GLASS_POLONIUM.get(), ModBlocks.GLASS_POLARIZED.get(), ModBlocks.GLASS_QUARTZ.get(),
                ModBlocks.GLASS_TRINITITE.get(),
                ModBlocks.REINFORCED_GLASS.get(), ModBlocks.REINFORCED_LAMINATE.get());
        tag(forgeBlockTag("glass_panes")).add(Blocks.GLASS_PANE, Blocks.WHITE_STAINED_GLASS_PANE,
                Blocks.ORANGE_STAINED_GLASS_PANE, Blocks.MAGENTA_STAINED_GLASS_PANE,
                Blocks.LIGHT_BLUE_STAINED_GLASS_PANE, Blocks.YELLOW_STAINED_GLASS_PANE,
                Blocks.LIME_STAINED_GLASS_PANE, Blocks.PINK_STAINED_GLASS_PANE,
                Blocks.GRAY_STAINED_GLASS_PANE, Blocks.LIGHT_GRAY_STAINED_GLASS_PANE,
                Blocks.CYAN_STAINED_GLASS_PANE, Blocks.PURPLE_STAINED_GLASS_PANE,
                Blocks.BLUE_STAINED_GLASS_PANE, Blocks.BROWN_STAINED_GLASS_PANE,
                Blocks.GREEN_STAINED_GLASS_PANE, Blocks.RED_STAINED_GLASS_PANE,
                Blocks.BLACK_STAINED_GLASS_PANE, ModBlocks.REINFORCED_GLASS_PANE.get(),
                ModBlocks.REINFORCED_LAMINATE_PANE.get());
        tag(hbmBlockTag("non_occluding"))
                .addTag(forgeBlockTag("glass"))
                .addTag(forgeBlockTag("glass_panes"))
                .addTag(BlockTags.FENCES)
                .addTag(BlockTags.FENCE_GATES)
                .addTag(BlockTags.WALLS)
                .addTag(BlockTags.DOORS)
                .addTag(BlockTags.TRAPDOORS)
                .addTag(BlockTags.BUTTONS)
                .addTag(BlockTags.PRESSURE_PLATES)
                .addTag(BlockTags.RAILS)
                .addTag(BlockTags.STAIRS)
                .addTag(BlockTags.SLABS)
                .addTag(BlockTags.CORAL_PLANTS)
                .addTag(BlockTags.LEAVES)
                .addTag(BlockTags.SAPLINGS)
                .addTag(BlockTags.FLOWERS)
                .addTag(BlockTags.SIGNS)
                .addTag(BlockTags.BANNERS)
                .addTag(BlockTags.CANDLES)
                .addTag(BlockTags.CLIMBABLE)
                .add(Blocks.IRON_BARS, Blocks.CHAIN, Blocks.LANTERN, Blocks.SOUL_LANTERN,
                        Blocks.TORCH, Blocks.SOUL_TORCH, Blocks.REDSTONE_TORCH, Blocks.BREWING_STAND,
                        Blocks.ENCHANTING_TABLE, Blocks.END_ROD, Blocks.LIGHTNING_ROD, Blocks.HOPPER,
                        Blocks.COBWEB, Blocks.SCAFFOLDING, Blocks.LEVER, Blocks.TRIPWIRE,
                        Blocks.TRIPWIRE_HOOK, Blocks.CAMPFIRE);

        addLegacyForgeOreTag("uranium", "ore_uranium", "deepslate_ore_uranium", "ore_uranium_scorched",
                "ore_nether_uranium", "ore_nether_uranium_scorched", "ore_gneiss_uranium",
                "ore_gneiss_uranium_scorched", "ore_sellafield_uranium_scorched");
        addLegacyForgeOreTag("thorium", "ore_thorium", "deepslate_ore_thorium");
        addLegacyForgeOreAliasTag("thorium232", "ore_thorium", "deepslate_ore_thorium");
        addLegacyForgeOreAliasTag("th232", "ore_thorium", "deepslate_ore_thorium");
        addLegacyForgeOreTag("plutonium", "ore_nether_plutonium");
        addLegacyForgeOreAliasTag("nether/plutonium", "ore_nether_plutonium");
        addForgeOreTag("iron", new Block[] { Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE }, "ore_gneiss_iron");
        addForgeOreTag("gold", new Block[] { Blocks.GOLD_ORE, Blocks.DEEPSLATE_GOLD_ORE }, "ore_gneiss_gold");
        addForgeOreTag("copper", new Block[] { Blocks.COPPER_ORE, Blocks.DEEPSLATE_COPPER_ORE });
        addForgeOreTag("redstone", new Block[] { Blocks.REDSTONE_ORE, Blocks.DEEPSLATE_REDSTONE_ORE });
        addForgeOreTag("lapis", new Block[] { Blocks.LAPIS_ORE, Blocks.DEEPSLATE_LAPIS_ORE });
        addForgeOreTag("quartz", new Block[] { Blocks.NETHER_QUARTZ_ORE });
        addForgeOreTag("nether/quartz", new Block[] { Blocks.NETHER_QUARTZ_ORE });
        // Processed diamond gravel must not match the ore-to-two-gravel shredder recipe.
        addForgeOreTag("diamond", new Block[] { Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE },
                "ore_sellafield_diamond");
        addForgeOreTag("emerald", new Block[] { Blocks.EMERALD_ORE, Blocks.DEEPSLATE_EMERALD_ORE },
                "ore_sellafield_emerald");
        addLegacyForgeOreTag("lithium", "ore_gneiss_lithium");
        addLegacyForgeOreTag("titanium", "ore_titanium", "deepslate_ore_titanium");
        addLegacyForgeOreTag("sulfur", "ore_sulfur", "deepslate_ore_sulfur", "ore_nether_sulfur", "stone_resource_sulfur");
        addLegacyForgeOreTag("aluminium", "ore_aluminium", "deepslate_ore_aluminium");
        addLegacyForgeOreTag("fluorite", "ore_fluorite", "deepslate_ore_fluorite");
        addLegacyForgeOreTag("niter", "ore_niter", "deepslate_ore_niter");
        addLegacyForgeOreTag("tungsten", "ore_tungsten", "deepslate_ore_tungsten", "ore_nether_tungsten");
        addLegacyForgeOreTag("lead", "ore_lead", "deepslate_ore_lead");
        addLegacyForgeOreTag("beryllium", "ore_beryllium", "deepslate_ore_beryllium");
        addLegacyForgeOreTag("rare_earth", "ore_rare", "deepslate_ore_rare", "ore_gneiss_rare");
        addLegacyForgeOreTag("schrabidium", "ore_schrabidium", "ore_nether_schrabidium", "ore_gneiss_schrabidium",
                "ore_sellafield_schrabidium");
        addLegacyForgeOreTag("lignite", "ore_lignite");
        addLegacyForgeOreTag("asbestos", "ore_asbestos", "deepslate_ore_asbestos", "ore_gneiss_asbestos", "stone_resource_asbestos");
        addLegacyForgeOreTag("cinnabar", "ore_cinnebar", "deepslate_ore_cinnebar", "ore_depth_cinnebar");
        addLegacyForgeOreTag("cinnebar", "ore_cinnebar", "deepslate_ore_cinnebar", "ore_depth_cinnebar");
        addLegacyForgeOreTag("borax", "ore_depth_borax");
        addLegacyForgeOreTag("zirconium", "ore_depth_zirconium");
        addLegacyForgeOreTag("neodymium", "ore_depth_nether_neodymium");
        addLegacyForgeOreAliasTag("nether/neodymium", "ore_depth_nether_neodymium");
        addLegacyForgeOreTag("coltan", "ore_coltan", "deepslate_ore_coltan");
        addLegacyForgeOreTag("cobalt", "ore_cobalt", "deepslate_ore_cobalt", "ore_nether_cobalt");
        addLegacyForgeOreTag("alexandrite", "ore_alexandrite", "deepslate_ore_alexandrite");
        addLegacyForgeOreTag("australium", "ore_australium");
        addLegacyForgeOreTag("hematite", "stone_resource_hematite");
        addLegacyForgeOreTag("malachite", "stone_resource_malachite");
        addLegacyForgeOreTag("limestone", "stone_resource_limestone");
        addLegacyForgeOreTag("bauxite", "stone_resource_bauxite");
        addLegacyForgeOreTag("coal", "ore_nether_coal");
        addLegacyForgeTag("storage_blocks/lead", "block_lead");
        addLegacyForgeTag("storage_blocks/niobium", "block_niobium");
    }

    /** Shared audited material tags, including non-building source carriers. */
    private void addSourceHarvestMaterialTags() {
        addLegacyMineable(BlockTags.create(new ResourceLocation(HbmNtm.MOD_ID, "fallout_material/wood")),
                "crate_supply", "frozen_log", "frozen_planks", "radio_telex", "red_pylon_medium_wood", "red_pylon_medium_wood_transformer", "waste_log", "waste_planks", "wood_barrier", "wood_structure");
        addLegacyMineable(BlockTags.create(new ResourceLocation(HbmNtm.MOD_ID, "fallout_material/leaves")),
                "leaves_layer", "waste_leaves");
        addLegacyMineable(BlockTags.create(new ResourceLocation(HbmNtm.MOD_ID, "fallout_material/plants")),
                "mush", "mush_block", "mush_block_stem", "plant_dead_bigflower", "plant_flower_cd0", "plant_flower_cd1", "plant_flower_foxglove", "plant_flower_nightshade", "plant_flower_tobacco", "plant_flower_weed", "plant_reeds", "plant_tall_cd2", "plant_tall_cd3", "plant_tall_cd4", "plant_tall_weed");
    }

    /** Exact legacy constructor materials and four explicit RailGeneric level-0 declarations. */
    private void addSourceHarvestToolTags() {
        addLegacyMineable(BlockTags.MINEABLE_WITH_PICKAXE,
                "air_purifier", "ancient_scrap", "anvil_arsenic_bronze", "anvil_bismuth_bronze", "anvil_desh",
                "anvil_dnt", "anvil_ferrouranium", "anvil_iron", "anvil_lead", "anvil_murky",
                "anvil_osmiridium", "anvil_saturnite", "anvil_schrabidate", "anvil_steel", "asphalt",
                "asphalt_light", "asphalt_stairs", "barbed_wire", "barbed_wire_acid", "barbed_wire_fire",
                "barbed_wire_poison", "barbed_wire_ultradeath", "barbed_wire_wither", "barrel_antimatter", "barrel_corroded",
                "barrel_plastic", "barrel_steel", "barrel_tcalloy", "basalt", "basalt_brick",
                "basalt_polished", "basalt_smooth", "basalt_tiles", "blast_door", "block_actinium",
                "block_aluminium", "block_australium", "block_bakelite", "block_beryllium", "block_bismuth",
                "block_boron", "block_cadmium", "block_cap_fritz", "block_cap_korl", "block_cap_nuka",
                "block_cap_quantum", "block_cap_rad", "block_cap_sparkle", "block_cdalloy", "block_cobalt",
                "block_coke", "block_coltan", "block_combine_steel", "block_corium",
                "block_corium_cobble", "block_desh", "block_dineutronium", "block_dura_steel", "block_electrical_scrap",
                "block_euphemium", "block_euphemium_cluster", "block_fluorite", "block_graphite", "block_lanthanium",
                "block_lead", "block_lithium", "block_magnetized_tungsten", "block_meteor", "block_meteor_broken",
                "block_meteor_cobble", "block_meteor_molten", "block_meteor_treasure", "block_mox_fuel", "block_neptunium",
                "block_niobium", "block_niter", "block_plutonium", "block_plutonium_fuel", "block_polonium",
                "block_polymer", "block_pu238", "block_pu239", "block_pu240", "block_pu_mix",
                "block_ra226", "block_red_copper", "block_rubber", "block_schrabidate", "block_schrabidium",
                "block_schrabidium_cluster", "block_schrabidium_fuel", "block_schraranium", "block_slag", "block_slag_broken",
                "block_smore", "block_solinium", "block_starmetal", "block_steel", "block_sulfur",
                "block_tantalium", "block_tcalloy", "block_thorium", "block_thorium_fuel", "block_titanium",
                "block_trinitite", "block_tungsten", "block_u233", "block_u235", "block_u238",
                "block_uranium", "block_uranium_fuel", "block_waste", "block_waste_painted", "block_waste_vitrified",
                "block_white_phosphorus", "block_zirconium", "bobblehead", "bomb_multi", "boxcar",
                "brick_asbestos", "brick_asbestos_stairs", "brick_compound", "brick_compound_stairs", "brick_concrete",
                "brick_concrete_broken", "brick_concrete_broken_stairs", "brick_concrete_cracked", "brick_concrete_cracked_stairs", "brick_concrete_marked",
                "brick_concrete_mossy", "brick_concrete_mossy_stairs", "brick_concrete_stairs", "brick_double_slab", "brick_ducrete",
                "brick_ducrete_stairs", "brick_fire", "brick_fire_stairs", "brick_light", "brick_light_stairs",
                "brick_obsidian", "brick_obsidian_stairs", "brick_slab", "broadcaster_pc", "cable_detector",
                "cable_diode", "network_separator", "flow_control_pump", "cable_switch", "capacitor_bus", "capacitor_copper", "capacitor_gold",
                "capacitor_niobium", "capacitor_schrabidate", "capacitor_tantalium", "cargo_door", "cargo_elevator",
                "chain", "charger", "chimney_brick", "chimney_industrial", "cluster_aluminium",
                "cluster_copper", "cluster_depth_iron", "cluster_depth_titanium", "cluster_depth_tungsten", "cluster_iron",
                "cluster_titanium", "cmb_brick", "cmb_brick_reinforced", "compact_launcher", "concrete",
                "concrete_asbestos", "concrete_asbestos_stairs", "concrete_brick_double_slab", "concrete_brick_slab", "concrete_colored",
                "concrete_colored_ext", "concrete_double_slab", "concrete_pillar", "concrete_rebar", "concrete_slab",
                "concrete_smooth", "concrete_smooth_stairs", "concrete_stairs", "concrete_super", "concrete_super_broken",
                "conveyor", "conveyor_chute", "conveyor_double", "conveyor_express", "conveyor_lift",
                "conveyor_triple", "crane_boxer", "crane_extractor", "crane_grabber", "crane_inserter",
                "crane_partitioner", "crane_router", "crane_splitter", "crane_unboxer", "crashed_bomb",
                "crate_desh", "crate_iron", "crate_steel", "crate_tungsten", "crystal_hardened",
                "crystal_pulsar", "crystal_virus", "deco_aluminium", "deco_beryllium", "deco_computer",
                "deco_crt", "deco_emitter", "deco_lead", "deco_rbmk", "deco_rbmk_smooth",
                "deco_red_copper", "deco_rusty_steel", "deco_steel", "deco_titanium", "deco_toaster",
                "deco_tungsten", "decon", "deepslate_cluster_aluminium", "deepslate_cluster_copper", "deepslate_cluster_iron",
                "deepslate_cluster_titanium", "deepslate_ore_alexandrite", "deepslate_ore_aluminium", "deepslate_ore_asbestos", "deepslate_ore_beryllium",
                "deepslate_ore_cinnebar", "deepslate_ore_cobalt", "deepslate_ore_coltan", "deepslate_ore_fluorite", "deepslate_ore_lead",
                "deepslate_ore_lignite", "deepslate_ore_niter", "deepslate_ore_rare", "deepslate_ore_sulfur", "deepslate_ore_thorium",
                "deepslate_ore_titanium", "deepslate_ore_tungsten", "deepslate_ore_uranium", "depth_brick", "depth_dnt",
                "depth_nether_brick", "depth_nether_tiles", "depth_tiles", "det_charge", "det_cord",
                "det_miner", "det_nuke", "dfc_core", "dfc_emitter", "dfc_injector",
                "dfc_receiver", "dfc_stabilizer", "door_bunker", "door_metal", "door_office",
                "door_red", "drone_crate", "drone_crate_provider", "drone_crate_requester", "drone_dock",
                "ducrete", "ducrete_smooth", "ducrete_smooth_stairs", "ducrete_stairs", "dummy_block",
                "dummy_block_blast", "dummy_plate_cargo", "dummy_plate_compact_launcher", "dummy_plate_launch_table", "dummy_port_compact_launcher",
                "dummy_port_launch_table", "emp_bomb", "fence_metal", "field_disturber", "filing_cabinet",
                "fire_door", "fireworks", "float_bomb", "floodlight", "fluid_counter_valve",
                "fluid_duct_box", "fluid_duct_exhaust", "fluid_duct_gauge", "fluid_duct_neo", "fluid_duct_paintable",
                "fluid_duct_paintable_block_exhaust", "fluid_pump", "fluid_switch", "fluid_valve", "foundry_basin",
                "foundry_channel", "foundry_mold", "foundry_outlet", "foundry_slagtap", "foundry_tank",
                "fraction_spacer", "furnace_combination", "furnace_iron", "furnace_steel", "fusion_boiler",
                "fusion_breeder", "fusion_collector", "fusion_component_blanket", "fusion_component_bscco", "fusion_component_bscco_welded",
                "fusion_component_motor", "fusion_coupler", "fusion_klystron", "fusion_klystron_creative", "fusion_mhdt",
                "fusion_plasma_forge", "fusion_torus", "geiger", "geysir_chlorine", "geysir_nether",
                "gneiss_brick", "gneiss_chiseled", "gneiss_tile", "gravel_obsidian", "heater_electric",
                "heater_firebox", "heater_heatex", "heater_oilburner", "heater_oven", "hev_battery",
                "icf", "icf_block", "icf_component_scaffold", "icf_component_structure", "icf_component_structure_bolted",
                "icf_component_vessel", "icf_component_vessel_welded", "icf_controller", "icf_laser_capacitor", "icf_laser_casing",
                "icf_laser_cell", "icf_laser_emitter", "icf_laser_port", "icf_laser_turbo", "lamp_demon",
                "lantern", "lantern_behemoth", "large_vehicle_door", "launch_pad", "launch_pad_large",
                "launch_pad_rusted", "launch_table", "lightstone", "lightstone_bricks_stairs", "lightstone_tile_stairs",
                "lox_barrel", "machine_ammo_press", "machine_annihilator", "machine_arc_furnace", "machine_arc_welder",
                "machine_armor_table", "machine_ashpit", "machine_assembly_factory", "machine_assembly_machine", "machine_autocrafter",
                "machine_autosaw", "machine_bat9000", "machine_battery", "machine_battery_potato", "machine_battery_redd",
                "machine_battery_socket", "machine_bigasstank", "machine_blast_furnace", "machine_boiler", "machine_boiler_off",
                "machine_catalytic_cracker", "machine_catalytic_reformer", "machine_centrifuge", "machine_chemical_factory", "machine_chemical_plant",
                "machine_chungus", "machine_coker", "machine_combustion_engine", "machine_compressor", "machine_compressor_compact",
                "machine_condenser", "machine_condenser_powered", "machine_controller", "machine_conveyor_press", "machine_crucible",
                "machine_crystallizer", "machine_cyclotron", "machine_detector", "machine_deuterium_extractor", "machine_deuterium_tower",
                "machine_diesel", "machine_dineutronium_battery", "machine_drain", "machine_electric_furnace_off", "machine_electric_furnace_on",
                "machine_electrolyser", "machine_epress", "machine_excavator", "machine_exposure_chamber", "machine_fel",
                "machine_fensu", "machine_flare", "machine_fluidtank", "machine_forcefield", "machine_fracking_tower",
                "machine_fraction_tower", "machine_funnel", "machine_furnace_brick_off", "machine_gascent", "machine_hephaestus",
                "machine_hydrotreater", "machine_icf_press", "machine_industrial_boiler", "machine_industrial_generator", "machine_industrial_turbine",
                "machine_intake", "machine_keyforge", "machine_large_turbine", "machine_liquefactor", "machine_lpw2",
                "machine_microwave", "machine_mining_laser", "machine_missile_assembly", "machine_mixer", "machine_orbus",
                "machine_ore_slopper", "machine_precass", "machine_press", "machine_puf6_tank", "machine_pumpjack",
                "machine_purex", "machine_pyrooven", "machine_radar", "machine_radar_large", "machine_radgen",
                "machine_radiolysis", "machine_reactor_breeding", "machine_refinery", "machine_rotary_furnace", "machine_rtg_grey",
                "machine_satlink", "machine_satlinker", "machine_sawmill", "machine_shredder", "machine_silex",
                "machine_siren", "machine_solar_boiler", "machine_soldering_station", "machine_solidifier", "machine_steam_engine",
                "machine_stirling", "machine_stirling_creative", "machine_stirling_steel", "machine_storage_drum", "machine_strand_caster",
                "machine_teleporter", "machine_thresher", "machine_tower_large", "machine_tower_small", "machine_transformer",
                "machine_turbine", "machine_turbinegas", "machine_turbofan", "machine_uf6_tank", "machine_vacuum_distill",
                "machine_waste_drum", "machine_weapon_table", "machine_well", "machine_wood_burner", "mass_storage",
                "meteor_battery", "meteor_brick", "meteor_brick_cracked", "meteor_brick_mossy", "meteor_pillar",
                "meteor_polished", "mine_ap", "mine_fat", "mine_he", "mine_naval",
                "mine_shrap", "nuke_boy", "nuke_custom", "nuke_fleija", "nuke_fstbmb",
                "nuke_gadget", "nuke_man", "nuke_mike", "nuke_n2", "nuke_prototype",
                "nuke_solinium", "nuke_tsar", "oil_pipe", "ore_alexandrite", "ore_aluminium",
                "ore_asbestos", "ore_australium", "ore_basalt", "ore_bedrock", "ore_bedrock_coltan",
                "ore_bedrock_oil", "ore_beryllium", "ore_cinnebar", "ore_cobalt", "ore_coltan",
                "ore_depth_borax", "ore_depth_cinnebar", "ore_depth_nether_neodymium", "ore_depth_zirconium", "ore_fluorite",
                "ore_gneiss_asbestos", "ore_gneiss_copper", "ore_gneiss_gas", "ore_gneiss_gold", "ore_gneiss_iron",
                "ore_gneiss_lithium", "ore_gneiss_rare", "ore_gneiss_schrabidium", "ore_gneiss_uranium", "ore_gneiss_uranium_scorched",
                "ore_lead", "ore_lignite", "ore_meteor_aluminium", "ore_meteor_cobalt", "ore_meteor_copper",
                "ore_meteor_iron", "ore_meteor_rareearth", "ore_nether_coal", "ore_nether_cobalt", "ore_nether_fire",
                "ore_nether_plutonium", "ore_nether_schrabidium", "ore_nether_smoldering", "ore_nether_sulfur", "ore_nether_tungsten",
                "ore_nether_uranium", "ore_nether_uranium_scorched", "ore_niter", "ore_oil", "ore_oil_empty",
                "ore_rare", "ore_schrabidium", "ore_sellafield_diamond", "ore_sellafield_emerald", "ore_sellafield_radgem",
                "ore_sellafield_schrabidium", "ore_sellafield_uranium_scorched", "ore_sulfur", "ore_thorium", "ore_tikite",
                "ore_titanium", "ore_tungsten", "ore_uranium", "ore_uranium_scorched", "ore_volcano",
                "pa_beamline", "pa_detector", "pa_dipole", "pa_quadrupole", "pa_rfc",
                "pa_source", "part_emitter", "pedestal", "pile_block", "pile_brick",
                "pile_device", "pink_barrel", "pipe_anchor", "pipe_anchor_pneumatic", "platemetal",
                "pneumatic_storage_access", "pneumatic_storage_clutter", "pneumatic_storage_exporter", "pneumatic_storage_importer", "pneumatic_storage_mono",
                "pneumatic_tube", "pneumatic_tube_paintable", "pole_satellite_receiver", "pole_top", "press_preheater",
                "pribris", "pribris_burning", "pribris_digamma", "pribris_radiating", "pump_electric",
                "pump_steam", "pwr_block", "pwr_casing", "pwr_channel", "pwr_control",
                "pwr_controller", "pwr_fuel", "pwr_heatex", "pwr_heatsink", "pwr_neutron_source",
                "pwr_port", "pwr_reflector", "qe_containment", "qe_sliding_door", "rad_absorber",
                "radar_screen", "radio_autocal", "radiobox", "radiorec", "rail_booster",
                "rail_dummy", "rail_highspeed", "rail_large_buffer", "rail_large_curve", "rail_large_curve_7",
                "rail_large_curve_9", "rail_large_ramp", "rail_large_straight", "rail_large_straight_short", "rail_large_switch",
                "rail_large_switch_flipped", "rail_narrow", "rail_narrow_curve", "rail_narrow_dummy", "rail_narrow_straight",
                "rbmk_absorber", "rbmk_autoloader", "rbmk_blank", "rbmk_boiler", "rbmk_console",
                "rbmk_control", "rbmk_control_auto", "rbmk_control_mod", "rbmk_control_reasim", "rbmk_control_reasim_auto",
                "rbmk_cooler", "rbmk_crane_console", "rbmk_display", "rbmk_display_blank", "rbmk_gauge",
                "rbmk_graph", "rbmk_heater", "rbmk_indicator", "rbmk_key_pad", "rbmk_lever",
                "rbmk_loader", "rbmk_moderator", "rbmk_numitron", "rbmk_outgasser", "rbmk_reflector",
                "rbmk_rod", "rbmk_rod_mod", "rbmk_rod_reasim", "rbmk_rod_reasim_mod", "rbmk_steam_inlet",
                "rbmk_steam_outlet", "rbmk_storage", "rbmk_terminal", "reactor_research", "reactor_zirnox",
                "rebar", "red_barrel", "red_cable", "red_cable_box", "red_cable_classic",
                "red_cable_gauge", "red_cable_paintable", "red_connector", "red_connector_super", "red_pylon",
                "red_pylon_large", "red_pylon_medium_steel", "red_pylon_medium_steel_transformer", "red_pylon_steel", "red_wire_coated",
                "refueler", "reinforced_brick", "reinforced_brick_stairs", "reinforced_ducrete", "reinforced_glass",
                "reinforced_glass_pane", "reinforced_laminate", "reinforced_laminate_pane", "reinforced_lamp_off", "reinforced_lamp_on",
                "reinforced_light", "reinforced_sand", "reinforced_stone", "reinforced_stone_stairs", "round_airlock_door",
                "safe", "sat_dock", "seal_controller", "seal_frame", "seal_hatch",
                "secure_access_door", "sellafield", "sellafield_bedrock", "sellafield_slaked", "silo_hatch",
                "silo_hatch_large", "slag", "sliding_blast_door", "sliding_seal_door", "solar_mirror",
                "soyuz_capsule", "soyuz_launcher", "spikes", "spotlight_fluoro", "spotlight_fluoro_off",
                "spotlight_halogen", "spotlight_halogen_off", "spotlight_incandescent", "spotlight_incandescent_off", "stalactite_asbestos",
                "stalactite_glyphid1", "stalactite_glyphid2", "stalactite_glyphid3", "stalactite_ice", "stalactite_snow",
                "stalactite_sulfur", "stalagmite_asbestos", "stalagmite_glyphid1", "stalagmite_glyphid2", "stalagmite_glyphid3",
                "stalagmite_ice", "stalagmite_snow", "stalagmite_sulfur", "steel_beam", "steel_corner",
                "steel_grate", "steel_grate_wide", "steel_poles", "steel_roof", "steel_scaffold",
                "steel_wall", "stone_biome", "stone_cracked", "stone_depth", "stone_depth_nether",
                "stone_gneiss", "stone_porous", "stone_resource_asbestos", "stone_resource_bauxite", "stone_resource_hematite",
                "stone_resource_limestone", "stone_resource_malachite", "stone_resource_sulfur", "stones_double_slab", "stones_slab",
                "struct_icf_core", "struct_launcher", "struct_launcher_core", "struct_launcher_core_large", "struct_scaffold",
                "struct_soyuz_core", "struct_torus_core", "struct_watz_core", "substation", "taint",
                "taint_barrel", "tape_recorder", "teleanchor", "tesla", "therm_endo",
                "therm_exo", "tile_lab", "tile_lab_broken", "tile_lab_cracked", "transition_seal",
                "trapdoor_steel", "turret_arty", "turret_chekhov", "turret_friendly", "turret_fritz",
                "turret_himars", "turret_howard", "turret_howard_damaged", "turret_jeremy", "turret_maxwell",
                "turret_richard", "turret_sentry", "turret_sentry_damaged", "turret_tauon", "vault_door",
                "vending_machine", "vent_chlorine", "vent_chlorine_seal", "vent_cloud", "vent_pink_cloud",
                "vinyl_tile", "vitrified_barrel", "volcano_core", "volcano_rad_core", "water_door",
                "watz", "watz_cooler", "watz_element", "watz_end", "watz_pump",
                "yellow_barrel", "zirnox_destroyed");
        addLegacyMineable(BlockTags.MINEABLE_WITH_AXE,
                "crate_supply", "frozen_log", "frozen_planks", "mush", "mush_block",
                "mush_block_stem", "plant_dead_bigflower", "plant_flower_cd0", "plant_flower_cd1", "plant_flower_foxglove",
                "plant_flower_nightshade", "plant_flower_tobacco", "plant_flower_weed", "plant_reeds", "plant_tall_cd2",
                "plant_tall_cd3", "plant_tall_cd4", "plant_tall_weed", "radio_telex", "rail_wood",
                "red_pylon_medium_wood", "red_pylon_medium_wood_transformer", "waste_log", "waste_planks", "wood_barrier",
                "wood_structure");
        // No HBM block declares a nonzero harvest tier. Do not invent iron/diamond gates.
        // Vanilla shovels use a specific vanilla block set, not all mod sand/ground materials.
    }

    private void addLegacyForgeOreTag(String material, String... blockNames) {
        addForgeOreTag(material, new Block[0], blockNames);
    }

    private void addForgeOreTag(String material, Block[] blocks, String... blockNames) {
        TagKey<Block> materialTag = forgeBlockTag("ores/" + material);
        if (blocks.length > 0) {
            tag(materialTag).add(blocks);
            tag(forgeBlockTag("ores")).add(blocks);
        }
        for (String blockName : blockNames) {
            RegistryObject<? extends Block> block = ModBlocks.legacyBlock(blockName);
            if (block != null) {
                tag(materialTag).add(block.get());
                tag(forgeBlockTag("ores")).add(block.get());
            }
        }
    }

    private void addLegacyForgeOreAliasTag(String material, String... blockNames) {
        TagKey<Block> materialTag = forgeBlockTag("ores/" + material);
        for (String blockName : blockNames) {
            RegistryObject<? extends Block> block = ModBlocks.legacyBlock(blockName);
            if (block != null) {
                tag(materialTag).add(block.get());
            }
        }
    }

    private void addLegacyForgeTag(String path, String... blockNames) {
        TagKey<Block> tag = forgeBlockTag(path);
        for (String blockName : blockNames) {
            RegistryObject<? extends Block> block = ModBlocks.legacyBlock(blockName);
            if (block != null) {
                tag(tag).add(block.get());
            }
        }
    }

    private void addLegacyMineable(TagKey<Block> tagKey, String... blockNames) {
        for (String blockName : blockNames) {
            RegistryObject<? extends Block> block = ModBlocks.legacyBlock(blockName);
            if (block != null) {
                tag(tagKey).add(block.get());
            }
        }
    }

    static TagKey<Block> forgeBlockTag(String path) {
        return BlockTags.create(new ResourceLocation("forge", path));
    }

    private static TagKey<Block> hbmBlockTag(String path) {
        return TagKey.create(Registries.BLOCK, new ResourceLocation(HbmNtm.MOD_ID, path));
    }
}
