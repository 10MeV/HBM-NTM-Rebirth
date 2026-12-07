package com.hbm.ntm.gametest;

/** Test-only source-backed candidate inventories; never runtime fallbacks or release tables. */
final class FallingDropMappingFixtures {
    static final String DIRECT_ITEMS = """
[{"source_item":"Items.coal","source_damage":1,"disposition":"isolated_mapping_candidate","modern_item":"minecraft:charcoal","modern_nbt":{},"source_count":1,"mapping":"native_vanilla_metadata_split","modern_item_literal_line":null,"runtime_item_verified":false,"published":false},{"source_item":"Items.diamond","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"minecraft:diamond","modern_nbt":{},"source_count":1,"mapping":"same_vanilla_item_keep_nonsemantic_source_damage_payload","modern_item_literal_line":null,"runtime_item_verified":false,"published":false},{"source_item":"Items.emerald","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"minecraft:emerald","modern_nbt":{},"source_count":1,"mapping":"same_vanilla_item_keep_nonsemantic_source_damage_payload","modern_item_literal_line":null,"runtime_item_verified":false,"published":false},{"source_item":"Items.snowball","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"minecraft:snowball","modern_nbt":{},"source_count":1,"mapping":"same_vanilla_item_keep_nonsemantic_source_damage_payload","modern_item_literal_line":null,"runtime_item_verified":false,"published":false},{"source_item":"Items.snowball","source_damage":1,"disposition":"isolated_mapping_candidate","modern_item":"minecraft:snowball","modern_nbt":{"Damage":1},"source_count":1,"mapping":"same_vanilla_item_keep_nonsemantic_source_damage_payload","modern_item_literal_line":null,"runtime_item_verified":false,"published":false},{"source_item":"Items.snowball","source_damage":3,"disposition":"isolated_mapping_candidate","modern_item":"minecraft:snowball","modern_nbt":{"Damage":3},"source_count":1,"mapping":"same_vanilla_item_keep_nonsemantic_source_damage_payload","modern_item_literal_line":null,"runtime_item_verified":false,"published":false},{"source_item":"Items.stick","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"minecraft:stick","modern_nbt":{},"source_count":1,"mapping":"same_vanilla_item_keep_nonsemantic_source_damage_payload","modern_item_literal_line":null,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.cap_fritz","source_damage":5,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:cap_fritz","modern_nbt":{"Damage":5},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":1119,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.cap_korl","source_damage":4,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:cap_korl","modern_nbt":{"Damage":4},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":1117,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.cap_nuka","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:cap_nuka","modern_nbt":{},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":1109,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.cap_quantum","source_damage":1,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:cap_quantum","modern_nbt":{"Damage":1},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":1111,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.cap_rad","source_damage":3,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:cap_rad","modern_nbt":{"Damage":3},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":1115,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.cap_sparkle","source_damage":2,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:cap_sparkle","modern_nbt":{"Damage":2},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":1113,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.chunk_ore","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:chunk_ore_rare","modern_nbt":{},"source_count":1,"mapping":"explicit_existing_meta_item_mapping","modern_item_literal_line":3518,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.cinnebar","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:cinnebar","modern_nbt":{},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":3543,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.coal_infernal","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:coal_infernal","modern_nbt":{},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":3542,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.conveyor_wand","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:conveyor_wand","modern_nbt":{"Type":"REGULAR"},"source_count":1,"mapping":"existing_type_string_item_carrier","modern_item_literal_line":1856,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.conveyor_wand","source_damage":1,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:conveyor_wand","modern_nbt":{"Type":"EXPRESS"},"source_count":1,"mapping":"existing_type_string_item_carrier","modern_item_literal_line":1856,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.conveyor_wand","source_damage":2,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:conveyor_wand","modern_nbt":{"Type":"DOUBLE"},"source_count":1,"mapping":"existing_type_string_item_carrier","modern_item_literal_line":1856,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.conveyor_wand","source_damage":3,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:conveyor_wand","modern_nbt":{"Type":"TRIPLE"},"source_count":1,"mapping":"existing_type_string_item_carrier","modern_item_literal_line":1856,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.crystal_aluminium","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:crystal_aluminium","modern_nbt":{},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":3472,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.crystal_copper","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:crystal_copper","modern_nbt":{},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":3469,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.crystal_iron","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:crystal_iron","modern_nbt":{},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":3460,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.crystal_titanium","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:crystal_titanium","modern_nbt":{},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":3470,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.crystal_tungsten","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:crystal_tungsten","modern_nbt":{},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":3471,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.door_bunker","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:door_bunker","modern_nbt":{},"source_count":1,"mapping":"actual_same_id_double_high_item_registered_by_block_factory_not_ModItems_literal","modern_item_literal_line":null,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.door_metal","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:door_metal","modern_nbt":{},"source_count":1,"mapping":"actual_same_id_double_high_item_registered_by_block_factory_not_ModItems_literal","modern_item_literal_line":null,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.door_office","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:door_office","modern_nbt":{},"source_count":1,"mapping":"actual_same_id_double_high_item_registered_by_block_factory_not_ModItems_literal","modern_item_literal_line":null,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.door_red","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:door_red","modern_nbt":{},"source_count":1,"mapping":"actual_same_id_double_high_item_registered_by_block_factory_not_ModItems_literal","modern_item_literal_line":null,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.egg_glyphid","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:egg_glyphid","modern_nbt":{},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":1329,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.fallout","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:fallout","modern_nbt":{},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":3424,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.fluorite","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:fluorite","modern_nbt":{},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":3072,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.fluorite","source_damage":1,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:fluorite","modern_nbt":{"Damage":1},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":3072,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.fragment_cobalt","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:fragment_cobalt","modern_nbt":{},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":3413,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.fragment_coltan","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:fragment_coltan","modern_nbt":{},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":3390,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.fragment_meteorite","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:fragment_meteorite","modern_nbt":{},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":3419,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.fragment_neodymium","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:fragment_neodymium","modern_nbt":{},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":3412,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.gem_alexandrite","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:gem_alexandrite","modern_nbt":{},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":3147,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.gem_rad","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:gem_rad","modern_nbt":{},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":3458,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.gem_volcanic","source_damage":3,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:gem_volcanic","modern_nbt":{"Damage":3},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":3409,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.ingot_asbestos","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:ingot_asbestos","modern_nbt":{},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":3057,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.ingot_asbestos","source_damage":2,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:ingot_asbestos","modern_nbt":{"Damage":2},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":3057,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.ingot_phosphorus","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:ingot_phosphorus","modern_nbt":{},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":3151,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.lignite","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:lignite","modern_nbt":{},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":3497,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.niter","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:niter","modern_nbt":{},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":3007,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.nugget_zirconium","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:nugget_zirconium","modern_nbt":{},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":3571,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.oil_tar","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:oil_tar_crude","modern_nbt":{},"source_count":1,"mapping":"explicit_existing_meta_item_mapping","modern_item_literal_line":3506,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.powder_asbestos","source_damage":1,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:powder_asbestos","modern_nbt":{"Damage":1},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":3108,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.powder_borax","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:powder_borax","modern_nbt":{},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":3402,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.powder_fire","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:powder_fire","modern_nbt":{},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":3146,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.powder_ice","source_damage":2,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:powder_ice","modern_nbt":{"Damage":2},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":3085,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.powder_molysite","source_damage":4,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:powder_molysite","modern_nbt":{"Damage":4},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":3109,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.sulfur","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:sulfur","modern_nbt":{},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":3006,"runtime_item_verified":false,"published":false},{"source_item":"ModItems.trinitite","source_damage":0,"disposition":"isolated_mapping_candidate","modern_item":"hbm_ntm_rebirth:trinitite","modern_nbt":{},"source_count":1,"mapping":"same_literal_item_anchor_keep_source_damage_pending_runtime_identity_check","modern_item_literal_line":3456,"runtime_item_verified":false,"published":false}]

            """;
    static final String DEFAULT_BLOCKS = """
[
  {
    "block": "ore_titanium",
    "item": "ore_titanium"
  },
  {
    "block": "ore_thorium",
    "item": "ore_thorium"
  },
  {
    "block": "ore_tungsten",
    "item": "ore_tungsten"
  },
  {
    "block": "ore_aluminium",
    "item": "ore_aluminium"
  },
  {
    "block": "ore_lead",
    "item": "ore_lead"
  },
  {
    "block": "ore_beryllium",
    "item": "ore_beryllium"
  },
  {
    "block": "ore_nether_plutonium",
    "item": "ore_nether_plutonium"
  },
  {
    "block": "ore_nether_tungsten",
    "item": "ore_nether_tungsten"
  },
  {
    "block": "ore_nether_schrabidium",
    "item": "ore_nether_schrabidium"
  },
  {
    "block": "stone_gneiss",
    "item": "stone_gneiss"
  },
  {
    "block": "gneiss_brick",
    "item": "gneiss_brick"
  },
  {
    "block": "gneiss_tile",
    "item": "gneiss_tile"
  },
  {
    "block": "gneiss_chiseled",
    "item": "gneiss_chiseled"
  },
  {
    "block": "stone_depth",
    "item": "stone_depth"
  },
  {
    "block": "ore_volcano",
    "item": "ore_volcano"
  },
  {
    "block": "depth_brick",
    "item": "depth_brick"
  },
  {
    "block": "depth_tiles",
    "item": "depth_tiles"
  },
  {
    "block": "depth_nether_brick",
    "item": "depth_nether_brick"
  },
  {
    "block": "depth_nether_tiles",
    "item": "depth_nether_tiles"
  },
  {
    "block": "depth_dnt",
    "item": "depth_dnt"
  },
  {
    "block": "stone_depth_nether",
    "item": "stone_depth_nether"
  },
  {
    "block": "stone_biome",
    "item": "stone_biome"
  },
  {
    "block": "basalt",
    "item": "basalt"
  },
  {
    "block": "basalt_smooth",
    "item": "basalt_smooth"
  },
  {
    "block": "basalt_brick",
    "item": "basalt_brick"
  },
  {
    "block": "basalt_polished",
    "item": "basalt_polished"
  },
  {
    "block": "basalt_tiles",
    "item": "basalt_tiles"
  },
  {
    "block": "ore_australium",
    "item": "ore_australium"
  },
  {
    "block": "ore_oil_empty",
    "item": "ore_oil_empty"
  },
  {
    "block": "ore_oil_sand",
    "item": "ore_oil_sand"
  },
  {
    "block": "ore_bedrock_oil",
    "item": null
  },
  {
    "block": "ore_tikite",
    "item": "ore_tikite"
  },
  {
    "block": "block_uranium",
    "item": "block_uranium"
  },
  {
    "block": "block_u233",
    "item": "block_u233"
  },
  {
    "block": "block_u235",
    "item": "block_u235"
  },
  {
    "block": "block_u238",
    "item": "block_u238"
  },
  {
    "block": "block_uranium_fuel",
    "item": "block_uranium_fuel"
  },
  {
    "block": "block_thorium",
    "item": "block_thorium"
  },
  {
    "block": "block_thorium_fuel",
    "item": "block_thorium_fuel"
  },
  {
    "block": "block_neptunium",
    "item": "block_neptunium"
  },
  {
    "block": "block_polonium",
    "item": "block_polonium"
  },
  {
    "block": "block_mox_fuel",
    "item": "block_mox_fuel"
  },
  {
    "block": "block_plutonium",
    "item": "block_plutonium"
  },
  {
    "block": "block_pu238",
    "item": "block_pu238"
  },
  {
    "block": "block_pu239",
    "item": "block_pu239"
  },
  {
    "block": "block_pu240",
    "item": "block_pu240"
  },
  {
    "block": "block_pu_mix",
    "item": "block_pu_mix"
  },
  {
    "block": "block_plutonium_fuel",
    "item": "block_plutonium_fuel"
  },
  {
    "block": "block_titanium",
    "item": "block_titanium"
  },
  {
    "block": "block_sulfur",
    "item": "block_sulfur"
  },
  {
    "block": "block_niter",
    "item": "block_niter"
  },
  {
    "block": "block_copper",
    "item": "block_copper"
  },
  {
    "block": "block_red_copper",
    "item": "block_red_copper"
  },
  {
    "block": "block_tungsten",
    "item": "block_tungsten"
  },
  {
    "block": "block_aluminium",
    "item": "block_aluminium"
  },
  {
    "block": "block_fluorite",
    "item": "block_fluorite"
  },
  {
    "block": "block_steel",
    "item": "block_steel"
  },
  {
    "block": "block_tcalloy",
    "item": "block_tcalloy"
  },
  {
    "block": "block_cdalloy",
    "item": "block_cdalloy"
  },
  {
    "block": "block_lead",
    "item": "block_lead"
  },
  {
    "block": "block_bismuth",
    "item": "block_bismuth"
  },
  {
    "block": "block_cadmium",
    "item": "block_cadmium"
  },
  {
    "block": "block_coltan",
    "item": "block_coltan"
  },
  {
    "block": "block_tantalium",
    "item": "block_tantalium"
  },
  {
    "block": "block_niobium",
    "item": "block_niobium"
  },
  {
    "block": "block_trinitite",
    "item": "block_trinitite"
  },
  {
    "block": "block_waste",
    "item": "block_waste"
  },
  {
    "block": "block_waste_painted",
    "item": "block_waste_painted"
  },
  {
    "block": "block_waste_vitrified",
    "item": "block_waste_vitrified"
  },
  {
    "block": "block_corium",
    "item": "block_corium"
  },
  {
    "block": "block_scrap",
    "item": "block_scrap"
  },
  {
    "block": "block_electrical_scrap",
    "item": "block_electrical_scrap"
  },
  {
    "block": "block_beryllium",
    "item": "block_beryllium"
  },
  {
    "block": "block_schraranium",
    "item": "block_schraranium"
  },
  {
    "block": "block_schrabidium",
    "item": "block_schrabidium"
  },
  {
    "block": "block_schrabidate",
    "item": "block_schrabidate"
  },
  {
    "block": "block_solinium",
    "item": "block_solinium"
  },
  {
    "block": "block_schrabidium_fuel",
    "item": "block_schrabidium_fuel"
  },
  {
    "block": "block_euphemium",
    "item": "block_euphemium"
  },
  {
    "block": "block_dineutronium",
    "item": "block_dineutronium"
  },
  {
    "block": "block_schrabidium_cluster",
    "item": "block_schrabidium_cluster"
  },
  {
    "block": "block_euphemium_cluster",
    "item": "block_euphemium_cluster"
  },
  {
    "block": "block_magnetized_tungsten",
    "item": "block_magnetized_tungsten"
  },
  {
    "block": "block_combine_steel",
    "item": "block_combine_steel"
  },
  {
    "block": "block_desh",
    "item": "block_desh"
  },
  {
    "block": "block_dura_steel",
    "item": "block_dura_steel"
  },
  {
    "block": "block_starmetal",
    "item": "block_starmetal"
  },
  {
    "block": "block_polymer",
    "item": "block_polymer"
  },
  {
    "block": "block_bakelite",
    "item": "block_bakelite"
  },
  {
    "block": "block_rubber",
    "item": "block_rubber"
  },
  {
    "block": "block_yellowcake",
    "item": "block_yellowcake"
  },
  {
    "block": "block_insulator",
    "item": "block_insulator"
  },
  {
    "block": "block_fiberglass",
    "item": "block_fiberglass"
  },
  {
    "block": "block_cobalt",
    "item": "block_cobalt"
  },
  {
    "block": "block_lithium",
    "item": "block_lithium"
  },
  {
    "block": "block_zirconium",
    "item": "block_zirconium"
  },
  {
    "block": "block_white_phosphorus",
    "item": "block_white_phosphorus"
  },
  {
    "block": "block_red_phosphorus",
    "item": "block_red_phosphorus"
  },
  {
    "block": "block_fallout",
    "item": "block_fallout"
  },
  {
    "block": "block_foam",
    "item": "block_foam"
  },
  {
    "block": "block_coke",
    "item": "block_coke"
  },
  {
    "block": "block_graphite",
    "item": "block_graphite"
  },
  {
    "block": "block_boron",
    "item": "block_boron"
  },
  {
    "block": "block_lanthanium",
    "item": "block_lanthanium"
  },
  {
    "block": "block_ra226",
    "item": "block_ra226"
  },
  {
    "block": "block_actinium",
    "item": "block_actinium"
  },
  {
    "block": "block_tritium",
    "item": "block_tritium"
  },
  {
    "block": "block_semtex",
    "item": "block_semtex"
  },
  {
    "block": "block_c4",
    "item": "block_c4"
  },
  {
    "block": "block_smore",
    "item": "block_smore"
  },
  {
    "block": "block_slag",
    "item": "block_slag"
  },
  {
    "block": "block_australium",
    "item": "block_australium"
  },
  {
    "block": "platemetal",
    "item": "platemetal"
  },
  {
    "block": "deco_rbmk",
    "item": "deco_rbmk"
  },
  {
    "block": "deco_rbmk_smooth",
    "item": "deco_rbmk_smooth"
  },
  {
    "block": "deco_emitter",
    "item": "deco_emitter"
  },
  {
    "block": "part_emitter",
    "item": "part_emitter"
  },
  {
    "block": "pedestal",
    "item": "pedestal"
  },
  {
    "block": "vending_machine",
    "item": "vending_machine"
  },
  {
    "block": "gravel_obsidian",
    "item": "gravel_obsidian"
  },
  {
    "block": "gravel_diamond",
    "item": "gravel_diamond"
  },
  {
    "block": "asphalt",
    "item": "asphalt"
  },
  {
    "block": "asphalt_light",
    "item": "asphalt_light"
  },
  {
    "block": "sandbags",
    "item": "sandbags"
  },
  {
    "block": "wood_barrier",
    "item": "wood_barrier"
  },
  {
    "block": "wood_structure",
    "item": "wood_structure"
  },
  {
    "block": "reinforced_brick",
    "item": "reinforced_brick"
  },
  {
    "block": "reinforced_glass",
    "item": "reinforced_glass"
  },
  {
    "block": "reinforced_light",
    "item": "reinforced_light"
  },
  {
    "block": "reinforced_sand",
    "item": "reinforced_sand"
  },
  {
    "block": "reinforced_laminate",
    "item": "reinforced_laminate"
  },
  {
    "block": "lamp_demon",
    "item": "lamp_demon"
  },
  {
    "block": "lantern",
    "item": "lantern"
  },
  {
    "block": "floodlight",
    "item": "floodlight"
  },
  {
    "block": "rebar",
    "item": "rebar"
  },
  {
    "block": "reinforced_stone",
    "item": "reinforced_stone"
  },
  {
    "block": "concrete_smooth",
    "item": "concrete_smooth"
  },
  {
    "block": "concrete_colored",
    "item": "concrete_colored"
  },
  {
    "block": "concrete_colored_ext",
    "item": "concrete_colored_ext"
  },
  {
    "block": "concrete",
    "item": "concrete"
  },
  {
    "block": "concrete_asbestos",
    "item": "concrete_asbestos"
  },
  {
    "block": "concrete_rebar",
    "item": "concrete_rebar"
  },
  {
    "block": "concrete_super",
    "item": "concrete_super"
  },
  {
    "block": "concrete_super_broken",
    "item": "concrete_super_broken"
  },
  {
    "block": "concrete_pillar",
    "item": "concrete_pillar"
  },
  {
    "block": "brick_concrete",
    "item": "brick_concrete"
  },
  {
    "block": "brick_concrete_mossy",
    "item": "brick_concrete_mossy"
  },
  {
    "block": "brick_concrete_cracked",
    "item": "brick_concrete_cracked"
  },
  {
    "block": "brick_concrete_broken",
    "item": "brick_concrete_broken"
  },
  {
    "block": "brick_concrete_marked",
    "item": "brick_concrete_marked"
  },
  {
    "block": "brick_obsidian",
    "item": "brick_obsidian"
  },
  {
    "block": "brick_light",
    "item": "brick_light"
  },
  {
    "block": "brick_compound",
    "item": "brick_compound"
  },
  {
    "block": "cmb_brick",
    "item": "cmb_brick"
  },
  {
    "block": "cmb_brick_reinforced",
    "item": "cmb_brick_reinforced"
  },
  {
    "block": "brick_fire",
    "item": "brick_fire"
  },
  {
    "block": "ducrete_smooth",
    "item": "ducrete_smooth"
  },
  {
    "block": "ducrete",
    "item": "ducrete"
  },
  {
    "block": "brick_ducrete",
    "item": "brick_ducrete"
  },
  {
    "block": "reinforced_ducrete",
    "item": "reinforced_ducrete"
  },
  {
    "block": "lightstone",
    "item": "lightstone"
  },
  {
    "block": "concrete_smooth_stairs",
    "item": "concrete_smooth_stairs"
  },
  {
    "block": "concrete_stairs",
    "item": "concrete_stairs"
  },
  {
    "block": "concrete_asbestos_stairs",
    "item": "concrete_asbestos_stairs"
  },
  {
    "block": "ducrete_smooth_stairs",
    "item": "ducrete_smooth_stairs"
  },
  {
    "block": "ducrete_stairs",
    "item": "ducrete_stairs"
  },
  {
    "block": "brick_concrete_stairs",
    "item": "brick_concrete_stairs"
  },
  {
    "block": "brick_concrete_mossy_stairs",
    "item": "brick_concrete_mossy_stairs"
  },
  {
    "block": "brick_concrete_cracked_stairs",
    "item": "brick_concrete_cracked_stairs"
  },
  {
    "block": "brick_concrete_broken_stairs",
    "item": "brick_concrete_broken_stairs"
  },
  {
    "block": "brick_ducrete_stairs",
    "item": "brick_ducrete_stairs"
  },
  {
    "block": "reinforced_stone_stairs",
    "item": "reinforced_stone_stairs"
  },
  {
    "block": "reinforced_brick_stairs",
    "item": "reinforced_brick_stairs"
  },
  {
    "block": "brick_obsidian_stairs",
    "item": "brick_obsidian_stairs"
  },
  {
    "block": "brick_light_stairs",
    "item": "brick_light_stairs"
  },
  {
    "block": "brick_compound_stairs",
    "item": "brick_compound_stairs"
  },
  {
    "block": "brick_asbestos_stairs",
    "item": "brick_asbestos_stairs"
  },
  {
    "block": "brick_fire_stairs",
    "item": "brick_fire_stairs"
  },
  {
    "block": "asphalt_stairs",
    "item": "asphalt_stairs"
  },
  {
    "block": "lightstone_tile_stairs",
    "item": "lightstone_tile_stairs"
  },
  {
    "block": "lightstone_bricks_stairs",
    "item": "lightstone_bricks_stairs"
  },
  {
    "block": "vinyl_tile",
    "item": "vinyl_tile"
  },
  {
    "block": "block_meteor_treasure",
    "item": "block_meteor_treasure"
  },
  {
    "block": "meteor_polished",
    "item": "meteor_polished"
  },
  {
    "block": "meteor_brick",
    "item": "meteor_brick"
  },
  {
    "block": "meteor_brick_mossy",
    "item": "meteor_brick_mossy"
  },
  {
    "block": "meteor_brick_cracked",
    "item": "meteor_brick_cracked"
  },
  {
    "block": "meteor_pillar",
    "item": "meteor_pillar"
  },
  {
    "block": "meteor_battery",
    "item": "meteor_battery"
  },
  {
    "block": "moon_turf",
    "item": "moon_turf"
  },
  {
    "block": "deco_computer",
    "item": "deco_computer"
  },
  {
    "block": "deco_crt",
    "item": "deco_crt"
  },
  {
    "block": "deco_toaster",
    "item": "deco_toaster"
  },
  {
    "block": "filing_cabinet",
    "item": "filing_cabinet"
  },
  {
    "block": "tape_recorder",
    "item": "tape_recorder"
  },
  {
    "block": "steel_poles",
    "item": "steel_poles"
  },
  {
    "block": "pole_top",
    "item": "pole_top"
  },
  {
    "block": "pole_satellite_receiver",
    "item": "pole_satellite_receiver"
  },
  {
    "block": "steel_scaffold",
    "item": "steel_scaffold"
  },
  {
    "block": "steel_grate",
    "item": "steel_grate"
  },
  {
    "block": "steel_grate_wide",
    "item": "steel_grate_wide"
  },
  {
    "block": "broadcaster_pc",
    "item": "broadcaster_pc"
  },
  {
    "block": "geiger",
    "item": "geiger"
  },
  {
    "block": "hev_battery",
    "item": "hev_battery_block"
  },
  {
    "block": "fence_metal",
    "item": "fence_metal"
  },
  {
    "block": "ash_digamma",
    "item": "ash_digamma"
  },
  {
    "block": "glass_boron",
    "item": "glass_boron"
  },
  {
    "block": "glass_lead",
    "item": "glass_lead"
  },
  {
    "block": "glass_uranium",
    "item": "glass_uranium"
  },
  {
    "block": "glass_trinitite",
    "item": "glass_trinitite"
  },
  {
    "block": "glass_polonium",
    "item": "glass_polonium"
  },
  {
    "block": "glass_ash",
    "item": "glass_ash"
  },
  {
    "block": "glass_quartz",
    "item": "glass_quartz"
  },
  {
    "block": "glass_polarized",
    "item": "glass_polarized"
  },
  {
    "block": "mush",
    "item": "mush"
  },
  {
    "block": "vine_phosphor",
    "item": "vine_phosphor"
  },
  {
    "block": "tektite",
    "item": "tektite"
  },
  {
    "block": "ore_tektite_osmiridium",
    "item": "ore_tektite_osmiridium"
  },
  {
    "block": "dirt_dead",
    "item": "dirt_dead"
  },
  {
    "block": "dirt_oily",
    "item": "dirt_oily"
  },
  {
    "block": "sand_dirty",
    "item": "sand_dirty"
  },
  {
    "block": "sand_dirty_red",
    "item": "sand_dirty_red"
  },
  {
    "block": "stone_cracked",
    "item": "stone_cracked"
  },
  {
    "block": "sellafield_slaked",
    "item": "sellafield_slaked"
  },
  {
    "block": "sellafield_bedrock",
    "item": "sellafield_bedrock"
  },
  {
    "block": "sellafield",
    "item": "sellafield"
  },
  {
    "block": "nuke_fstbmb",
    "item": "nuke_fstbmb"
  },
  {
    "block": "float_bomb",
    "item": "float_bomb"
  },
  {
    "block": "emp_bomb",
    "item": "emp_bomb"
  },
  {
    "block": "det_cord",
    "item": "det_cord"
  },
  {
    "block": "det_charge",
    "item": "det_charge"
  },
  {
    "block": "det_nuke",
    "item": "det_nuke"
  },
  {
    "block": "red_barrel",
    "item": "red_barrel"
  },
  {
    "block": "pink_barrel",
    "item": "pink_barrel"
  },
  {
    "block": "yellow_barrel",
    "item": "yellow_barrel"
  },
  {
    "block": "vitrified_barrel",
    "item": "vitrified_barrel"
  },
  {
    "block": "lox_barrel",
    "item": "lox_barrel"
  },
  {
    "block": "taint_barrel",
    "item": "taint_barrel"
  },
  {
    "block": "fireworks",
    "item": "fireworks"
  },
  {
    "block": "dynamite",
    "item": "dynamite"
  },
  {
    "block": "semtex",
    "item": "semtex"
  },
  {
    "block": "c4",
    "item": "c4"
  },
  {
    "block": "fissure_bomb",
    "item": "fissure_bomb"
  },
  {
    "block": "pump_steam",
    "item": "pump_steam"
  },
  {
    "block": "pump_electric",
    "item": "pump_electric"
  },
  {
    "block": "heater_firebox",
    "item": "heater_firebox"
  },
  {
    "block": "heater_oven",
    "item": "heater_oven"
  },
  {
    "block": "heater_oilburner",
    "item": "heater_oilburner"
  },
  {
    "block": "heater_electric",
    "item": "heater_electric"
  },
  {
    "block": "heater_heatex",
    "item": "heater_heatex"
  },
  {
    "block": "machine_ashpit",
    "item": "machine_ashpit"
  },
  {
    "block": "furnace_iron",
    "item": "furnace_iron"
  },
  {
    "block": "furnace_steel",
    "item": "furnace_steel"
  },
  {
    "block": "furnace_combination",
    "item": "furnace_combination"
  },
  {
    "block": "machine_stirling",
    "item": "machine_stirling"
  },
  {
    "block": "machine_stirling_steel",
    "item": "machine_stirling_steel"
  },
  {
    "block": "machine_stirling_creative",
    "item": "machine_stirling_creative"
  },
  {
    "block": "machine_sawmill",
    "item": "machine_sawmill"
  },
  {
    "block": "machine_strand_caster",
    "item": "machine_strand_caster"
  },
  {
    "block": "machine_crucible",
    "item": "machine_crucible"
  },
  {
    "block": "machine_boiler",
    "item": "machine_boiler"
  },
  {
    "block": "machine_industrial_boiler",
    "item": "machine_industrial_boiler"
  },
  {
    "block": "foundry_mold",
    "item": "foundry_mold"
  },
  {
    "block": "foundry_basin",
    "item": "foundry_basin"
  },
  {
    "block": "foundry_channel",
    "item": "foundry_channel"
  },
  {
    "block": "foundry_tank",
    "item": "foundry_tank"
  },
  {
    "block": "foundry_outlet",
    "item": "foundry_outlet"
  },
  {
    "block": "foundry_slagtap",
    "item": "foundry_slagtap"
  },
  {
    "block": "slag",
    "item": "slag"
  },
  {
    "block": "machine_blast_furnace",
    "item": "machine_blast_furnace"
  },
  {
    "block": "machine_centrifuge",
    "item": "machine_centrifuge"
  },
  {
    "block": "machine_gascent",
    "item": "machine_gascent"
  },
  {
    "block": "machine_fel",
    "item": "machine_fel"
  },
  {
    "block": "machine_silex",
    "item": "machine_silex"
  },
  {
    "block": "machine_rotary_furnace",
    "item": "machine_rotary_furnace"
  },
  {
    "block": "machine_crystallizer",
    "item": "machine_crystallizer"
  },
  {
    "block": "machine_reactor_breeding",
    "item": "machine_reactor_breeding"
  },
  {
    "block": "machine_furnace_brick_off",
    "item": "machine_furnace_brick_off"
  },
  {
    "block": "machine_industrial_generator",
    "item": "machine_industrial_generator"
  },
  {
    "block": "machine_cyclotron",
    "item": "machine_cyclotron"
  },
  {
    "block": "machine_exposure_chamber",
    "item": "machine_exposure_chamber"
  },
  {
    "block": "machine_radgen",
    "item": "machine_radgen"
  },
  {
    "block": "pa_source",
    "item": "pa_source"
  },
  {
    "block": "pa_beamline",
    "item": "pa_beamline"
  },
  {
    "block": "pa_rfc",
    "item": "pa_rfc"
  },
  {
    "block": "pa_quadrupole",
    "item": "pa_quadrupole"
  },
  {
    "block": "pa_dipole",
    "item": "pa_dipole"
  },
  {
    "block": "pa_detector",
    "item": "pa_detector"
  },
  {
    "block": "machine_arc_furnace",
    "item": "machine_arc_furnace"
  },
  {
    "block": "machine_microwave",
    "item": "machine_microwave"
  },
  {
    "block": "machine_battery_socket",
    "item": "machine_battery_socket"
  },
  {
    "block": "machine_battery_redd",
    "item": "machine_battery_redd"
  },
  {
    "block": "machine_fensu",
    "item": "machine_fensu"
  },
  {
    "block": "capacitor_bus",
    "item": "capacitor_bus"
  },
  {
    "block": "capacitor_copper",
    "item": "capacitor_copper_block"
  },
  {
    "block": "capacitor_gold",
    "item": "capacitor_gold_block"
  },
  {
    "block": "capacitor_niobium",
    "item": "capacitor_niobium_block"
  },
  {
    "block": "capacitor_tantalium",
    "item": "capacitor_tantalium_block"
  },
  {
    "block": "capacitor_schrabidate",
    "item": "capacitor_schrabidate_block"
  },
  {
    "block": "machine_wood_burner",
    "item": "machine_wood_burner"
  },
  {
    "block": "machine_diesel",
    "item": "machine_diesel"
  },
  {
    "block": "machine_combustion_engine",
    "item": "machine_combustion_engine"
  },
  {
    "block": "machine_teleporter",
    "item": "machine_teleporter"
  },
  {
    "block": "teleanchor",
    "item": "teleanchor"
  },
  {
    "block": "field_disturber",
    "item": "field_disturber"
  },
  {
    "block": "machine_radiolysis",
    "item": "machine_radiolysis"
  },
  {
    "block": "machine_hephaestus",
    "item": "machine_hephaestus"
  },
  {
    "block": "red_wire_coated",
    "item": "red_wire_coated"
  },
  {
    "block": "red_cable",
    "item": "red_cable"
  },
  {
    "block": "red_cable_classic",
    "item": "red_cable_classic"
  },
  {
    "block": "red_cable_paintable",
    "item": "red_cable_paintable"
  },
  {
    "block": "red_cable_gauge",
    "item": "red_cable_gauge"
  },
  {
    "block": "red_cable_box",
    "item": "red_cable_box"
  },
  {
    "block": "red_connector",
    "item": "red_connector"
  },
  {
    "block": "red_connector_super",
    "item": "red_connector_super"
  },
  {
    "block": "red_pylon",
    "item": "red_pylon"
  },
  {
    "block": "red_pylon_steel",
    "item": "red_pylon_steel"
  },
  {
    "block": "red_pylon_medium_wood",
    "item": "red_pylon_medium_wood"
  },
  {
    "block": "red_pylon_medium_wood_transformer",
    "item": "red_pylon_medium_wood_transformer"
  },
  {
    "block": "red_pylon_medium_steel",
    "item": "red_pylon_medium_steel"
  },
  {
    "block": "red_pylon_medium_steel_transformer",
    "item": "red_pylon_medium_steel_transformer"
  },
  {
    "block": "red_pylon_large",
    "item": "red_pylon_large"
  },
  {
    "block": "substation",
    "item": "substation"
  },
  {
    "block": "cable_switch",
    "item": "cable_switch"
  },
  {
    "block": "cable_detector",
    "item": "cable_detector"
  },
  {
    "block": "cable_diode",
    "item": "cable_diode"
  },
  {
    "block": "machine_detector",
    "item": "machine_detector"
  },
  {
    "block": "fluid_duct_neo",
    "item": "fluid_duct_neo"
  },
  {
    "block": "fluid_duct_box",
    "item": "fluid_duct_box"
  },
  {
    "block": "fluid_duct_exhaust",
    "item": "fluid_duct_exhaust"
  },
  {
    "block": "fluid_duct_paintable_block_exhaust",
    "item": "fluid_duct_paintable_block_exhaust"
  },
  {
    "block": "pipe_anchor",
    "item": "pipe_anchor"
  },
  {
    "block": "fluid_duct_paintable",
    "item": "fluid_duct_paintable"
  },
  {
    "block": "fluid_duct_gauge",
    "item": "fluid_duct_gauge"
  },
  {
    "block": "fluid_valve",
    "item": "fluid_valve"
  },
  {
    "block": "fluid_switch",
    "item": "fluid_switch"
  },
  {
    "block": "fluid_counter_valve",
    "item": "fluid_counter_valve"
  },
  {
    "block": "fluid_pump",
    "item": "fluid_pump"
  },
  {
    "block": "machine_drain",
    "item": "machine_drain"
  },
  {
    "block": "radio_torch_sender",
    "item": "radio_torch_sender"
  },
  {
    "block": "radio_torch_receiver",
    "item": "radio_torch_receiver"
  },
  {
    "block": "radio_torch_counter",
    "item": "radio_torch_counter"
  },
  {
    "block": "radio_torch_logic",
    "item": "radio_torch_logic"
  },
  {
    "block": "radio_torch_reader",
    "item": "radio_torch_reader"
  },
  {
    "block": "radio_torch_controller",
    "item": "radio_torch_controller"
  },
  {
    "block": "radio_telex",
    "item": "radio_telex"
  },
  {
    "block": "radio_autocal",
    "item": "radio_autocal"
  },
  {
    "block": "crane_extractor",
    "item": "crane_extractor"
  },
  {
    "block": "crane_inserter",
    "item": "crane_inserter"
  },
  {
    "block": "crane_grabber",
    "item": "crane_grabber"
  },
  {
    "block": "crane_router",
    "item": "crane_router"
  },
  {
    "block": "crane_boxer",
    "item": "crane_boxer"
  },
  {
    "block": "crane_unboxer",
    "item": "crane_unboxer"
  },
  {
    "block": "crane_splitter",
    "item": "crane_splitter"
  },
  {
    "block": "crane_partitioner",
    "item": "crane_partitioner"
  },
  {
    "block": "piston_inserter",
    "item": "piston_inserter"
  },
  {
    "block": "drone_waypoint",
    "item": "drone_waypoint"
  },
  {
    "block": "drone_crate",
    "item": "drone_crate"
  },
  {
    "block": "drone_waypoint_request",
    "item": "drone_waypoint_request"
  },
  {
    "block": "drone_dock",
    "item": "drone_dock"
  },
  {
    "block": "drone_crate_provider",
    "item": "drone_crate_provider"
  },
  {
    "block": "drone_crate_requester",
    "item": "drone_crate_requester"
  },
  {
    "block": "pneumatic_tube",
    "item": "pneumatic_tube"
  },
  {
    "block": "pneumatic_tube_paintable",
    "item": "pneumatic_tube_paintable"
  },
  {
    "block": "pneumatic_storage_access",
    "item": "pneumatic_storage_access"
  },
  {
    "block": "pneumatic_storage_mono",
    "item": "pneumatic_storage_mono"
  },
  {
    "block": "pneumatic_storage_importer",
    "item": "pneumatic_storage_importer"
  },
  {
    "block": "pneumatic_storage_exporter",
    "item": "pneumatic_storage_exporter"
  },
  {
    "block": "chain",
    "item": "chain"
  },
  {
    "block": "ladder_sturdy",
    "item": "ladder_sturdy"
  },
  {
    "block": "ladder_gold",
    "item": "ladder_gold"
  },
  {
    "block": "ladder_copper",
    "item": "ladder_copper"
  },
  {
    "block": "ladder_titanium",
    "item": "ladder_titanium"
  },
  {
    "block": "ladder_steel",
    "item": "ladder_steel"
  },
  {
    "block": "trapdoor_steel",
    "item": "trapdoor_steel"
  },
  {
    "block": "barrel_plastic",
    "item": "barrel_plastic"
  },
  {
    "block": "barrel_corroded",
    "item": "barrel_corroded"
  },
  {
    "block": "barrel_steel",
    "item": "barrel_steel"
  },
  {
    "block": "barrel_tcalloy",
    "item": "barrel_tcalloy"
  },
  {
    "block": "barrel_antimatter",
    "item": "barrel_antimatter"
  },
  {
    "block": "machine_transformer",
    "item": "machine_transformer"
  },
  {
    "block": "machine_satlinker",
    "item": "machine_satlinker"
  },
  {
    "block": "machine_satlink",
    "item": "machine_satlink"
  },
  {
    "block": "machine_keyforge",
    "item": "machine_keyforge"
  },
  {
    "block": "machine_armor_table",
    "item": "machine_armor_table"
  },
  {
    "block": "machine_weapon_table",
    "item": "machine_weapon_table"
  },
  {
    "block": "machine_solar_boiler",
    "item": "machine_solar_boiler"
  },
  {
    "block": "solar_mirror",
    "item": "solar_mirror"
  },
  {
    "block": "struct_launcher",
    "item": "struct_launcher"
  },
  {
    "block": "struct_scaffold",
    "item": "struct_scaffold"
  },
  {
    "block": "struct_launcher_core",
    "item": "struct_launcher_core"
  },
  {
    "block": "struct_launcher_core_large",
    "item": "struct_launcher_core_large"
  },
  {
    "block": "struct_soyuz_core",
    "item": "struct_soyuz_core"
  },
  {
    "block": "struct_torus_core",
    "item": "struct_torus_core"
  },
  {
    "block": "struct_watz_core",
    "item": "struct_watz_core"
  },
  {
    "block": "struct_icf_core",
    "item": "struct_icf_core"
  },
  {
    "block": "pile_brick",
    "item": "pile_brick"
  },
  {
    "block": "pile_device",
    "item": "pile_device"
  },
  {
    "block": "pwr_fuel",
    "item": "pwr_fuel"
  },
  {
    "block": "pwr_control",
    "item": "pwr_control"
  },
  {
    "block": "pwr_channel",
    "item": "pwr_channel"
  },
  {
    "block": "pwr_heatex",
    "item": "pwr_heatex"
  },
  {
    "block": "pwr_heatsink",
    "item": "pwr_heatsink"
  },
  {
    "block": "pwr_neutron_source",
    "item": "pwr_neutron_source"
  },
  {
    "block": "pwr_reflector",
    "item": "pwr_reflector"
  },
  {
    "block": "pwr_casing",
    "item": "pwr_casing"
  },
  {
    "block": "pwr_port",
    "item": "pwr_port"
  },
  {
    "block": "pwr_controller",
    "item": "pwr_controller"
  },
  {
    "block": "fusion_torus",
    "item": "fusion_torus"
  },
  {
    "block": "fusion_klystron",
    "item": "fusion_klystron"
  },
  {
    "block": "fusion_klystron_creative",
    "item": "fusion_klystron_creative"
  },
  {
    "block": "fusion_breeder",
    "item": "fusion_breeder"
  },
  {
    "block": "fusion_collector",
    "item": "fusion_collector"
  },
  {
    "block": "fusion_boiler",
    "item": "fusion_boiler"
  },
  {
    "block": "fusion_mhdt",
    "item": "fusion_mhdt"
  },
  {
    "block": "fusion_coupler",
    "item": "fusion_coupler"
  },
  {
    "block": "fusion_plasma_forge",
    "item": "fusion_plasma_forge"
  },
  {
    "block": "machine_icf_press",
    "item": "machine_icf_press"
  },
  {
    "block": "icf",
    "item": "icf"
  },
  {
    "block": "icf_controller",
    "item": "icf_controller"
  },
  {
    "block": "watz_element",
    "item": "watz_element"
  },
  {
    "block": "watz_cooler",
    "item": "watz_cooler"
  },
  {
    "block": "watz_end",
    "item": "watz_end"
  },
  {
    "block": "watz_pump",
    "item": "watz_pump"
  },
  {
    "block": "balefire",
    "item": null
  },
  {
    "block": "dfc_emitter",
    "item": "dfc_emitter"
  },
  {
    "block": "dfc_injector",
    "item": "dfc_injector"
  },
  {
    "block": "dfc_receiver",
    "item": "dfc_receiver"
  },
  {
    "block": "dfc_stabilizer",
    "item": "dfc_stabilizer"
  },
  {
    "block": "dfc_core",
    "item": "dfc_core"
  },
  {
    "block": "seal_frame",
    "item": "seal_frame"
  },
  {
    "block": "seal_hatch",
    "item": null
  },
  {
    "block": "cargo_elevator",
    "item": "cargo_elevator"
  },
  {
    "block": "vault_door",
    "item": "vault_door"
  },
  {
    "block": "blast_door",
    "item": "blast_door"
  },
  {
    "block": "sliding_blast_door",
    "item": "sliding_blast_door"
  },
  {
    "block": "fire_door",
    "item": "fire_door"
  },
  {
    "block": "transition_seal",
    "item": "transition_seal"
  },
  {
    "block": "silo_hatch",
    "item": "silo_hatch"
  },
  {
    "block": "silo_hatch_large",
    "item": "silo_hatch_large"
  },
  {
    "block": "secure_access_door",
    "item": "secure_access_door"
  },
  {
    "block": "large_vehicle_door",
    "item": "large_vehicle_door"
  },
  {
    "block": "qe_containment",
    "item": "qe_containment"
  },
  {
    "block": "qe_sliding_door",
    "item": "qe_sliding_door"
  },
  {
    "block": "round_airlock_door",
    "item": "round_airlock_door"
  },
  {
    "block": "sliding_seal_door",
    "item": "sliding_seal_door"
  },
  {
    "block": "water_door",
    "item": "water_door"
  },
  {
    "block": "cargo_door",
    "item": "cargo_door"
  },
  {
    "block": "barbed_wire",
    "item": "barbed_wire"
  },
  {
    "block": "barbed_wire_fire",
    "item": "barbed_wire_fire"
  },
  {
    "block": "barbed_wire_poison",
    "item": "barbed_wire_poison"
  },
  {
    "block": "barbed_wire_acid",
    "item": "barbed_wire_acid"
  },
  {
    "block": "barbed_wire_wither",
    "item": "barbed_wire_wither"
  },
  {
    "block": "barbed_wire_ultradeath",
    "item": "barbed_wire_ultradeath"
  },
  {
    "block": "spikes",
    "item": "spikes"
  },
  {
    "block": "charger",
    "item": "charger"
  },
  {
    "block": "refueler",
    "item": "refueler"
  },
  {
    "block": "tesla",
    "item": "tesla"
  },
  {
    "block": "launch_pad",
    "item": "launch_pad"
  },
  {
    "block": "launch_pad_large",
    "item": "launch_pad_large"
  },
  {
    "block": "machine_radar",
    "item": "machine_radar"
  },
  {
    "block": "machine_radar_large",
    "item": "machine_radar_large"
  },
  {
    "block": "radar_screen",
    "item": "radar_screen"
  },
  {
    "block": "machine_missile_assembly",
    "item": "machine_missile_assembly"
  },
  {
    "block": "sat_dock",
    "item": "sat_dock"
  },
  {
    "block": "soyuz_capsule",
    "item": "soyuz_capsule"
  },
  {
    "block": "turret_chekhov",
    "item": "turret_chekhov"
  },
  {
    "block": "turret_friendly",
    "item": "turret_friendly"
  },
  {
    "block": "turret_jeremy",
    "item": "turret_jeremy"
  },
  {
    "block": "turret_tauon",
    "item": "turret_tauon"
  },
  {
    "block": "turret_richard",
    "item": "turret_richard"
  },
  {
    "block": "turret_howard",
    "item": "turret_howard"
  },
  {
    "block": "turret_maxwell",
    "item": "turret_maxwell"
  },
  {
    "block": "turret_fritz",
    "item": "turret_fritz"
  },
  {
    "block": "turret_arty",
    "item": "turret_arty"
  },
  {
    "block": "turret_himars",
    "item": "turret_himars"
  },
  {
    "block": "turret_sentry",
    "item": "turret_sentry"
  },
  {
    "block": "rbmk_rod",
    "item": "rbmk_rod"
  },
  {
    "block": "rbmk_rod_mod",
    "item": "rbmk_rod_mod"
  },
  {
    "block": "rbmk_rod_reasim",
    "item": "rbmk_rod_reasim"
  },
  {
    "block": "rbmk_rod_reasim_mod",
    "item": "rbmk_rod_reasim_mod"
  },
  {
    "block": "rbmk_control",
    "item": "rbmk_control"
  },
  {
    "block": "rbmk_control_mod",
    "item": "rbmk_control_mod"
  },
  {
    "block": "rbmk_control_auto",
    "item": "rbmk_control_auto"
  },
  {
    "block": "rbmk_control_reasim",
    "item": "rbmk_control_reasim"
  },
  {
    "block": "rbmk_control_reasim_auto",
    "item": "rbmk_control_reasim_auto"
  },
  {
    "block": "rbmk_blank",
    "item": "rbmk_blank"
  },
  {
    "block": "rbmk_boiler",
    "item": "rbmk_boiler"
  },
  {
    "block": "rbmk_reflector",
    "item": "rbmk_reflector"
  },
  {
    "block": "rbmk_absorber",
    "item": "rbmk_absorber"
  },
  {
    "block": "rbmk_moderator",
    "item": "rbmk_moderator"
  },
  {
    "block": "rbmk_outgasser",
    "item": "rbmk_outgasser"
  },
  {
    "block": "rbmk_storage",
    "item": "rbmk_storage"
  },
  {
    "block": "rbmk_cooler",
    "item": "rbmk_cooler"
  },
  {
    "block": "rbmk_heater",
    "item": "rbmk_heater"
  },
  {
    "block": "rbmk_console",
    "item": "rbmk_console"
  },
  {
    "block": "rbmk_crane_console",
    "item": "rbmk_crane_console"
  },
  {
    "block": "rbmk_display_blank",
    "item": "rbmk_display_blank"
  },
  {
    "block": "rbmk_display",
    "item": "rbmk_display"
  },
  {
    "block": "rbmk_key_pad",
    "item": "rbmk_key_pad"
  },
  {
    "block": "rbmk_gauge",
    "item": "rbmk_gauge"
  },
  {
    "block": "rbmk_numitron",
    "item": "rbmk_numitron"
  },
  {
    "block": "rbmk_graph",
    "item": "rbmk_graph"
  },
  {
    "block": "rbmk_lever",
    "item": "rbmk_lever"
  },
  {
    "block": "rbmk_indicator",
    "item": "rbmk_indicator"
  },
  {
    "block": "rbmk_terminal",
    "item": "rbmk_terminal"
  },
  {
    "block": "rbmk_autoloader",
    "item": "rbmk_autoloader"
  },
  {
    "block": "rbmk_loader",
    "item": "rbmk_loader"
  },
  {
    "block": "rbmk_steam_inlet",
    "item": "rbmk_steam_inlet"
  },
  {
    "block": "rbmk_steam_outlet",
    "item": "rbmk_steam_outlet"
  },
  {
    "block": "pribris",
    "item": "pribris"
  },
  {
    "block": "pribris_burning",
    "item": "pribris_burning"
  },
  {
    "block": "pribris_radiating",
    "item": "pribris_radiating"
  },
  {
    "block": "pribris_digamma",
    "item": "pribris_digamma"
  },
  {
    "block": "rail_wood",
    "item": "rail_wood"
  },
  {
    "block": "rail_narrow",
    "item": "rail_narrow"
  },
  {
    "block": "rail_highspeed",
    "item": "rail_highspeed"
  },
  {
    "block": "rail_booster",
    "item": "rail_booster"
  },
  {
    "block": "rail_narrow_straight",
    "item": "rail_narrow_straight"
  },
  {
    "block": "rail_narrow_curve",
    "item": "rail_narrow_curve"
  },
  {
    "block": "rail_large_straight",
    "item": "rail_large_straight"
  },
  {
    "block": "rail_large_straight_short",
    "item": "rail_large_straight_short"
  },
  {
    "block": "rail_large_curve",
    "item": "rail_large_curve"
  },
  {
    "block": "rail_large_curve_7",
    "item": "rail_large_curve_7"
  },
  {
    "block": "rail_large_curve_9",
    "item": "rail_large_curve_9"
  },
  {
    "block": "rail_large_ramp",
    "item": "rail_large_ramp"
  },
  {
    "block": "rail_large_buffer",
    "item": "rail_large_buffer"
  },
  {
    "block": "rail_large_switch",
    "item": "rail_large_switch"
  },
  {
    "block": "rail_large_switch_flipped",
    "item": "rail_large_switch_flipped"
  },
  {
    "block": "machine_well",
    "item": "machine_well"
  },
  {
    "block": "machine_pumpjack",
    "item": "machine_pumpjack"
  },
  {
    "block": "machine_fracking_tower",
    "item": "machine_fracking_tower"
  },
  {
    "block": "machine_flare",
    "item": "machine_flare"
  },
  {
    "block": "chimney_brick",
    "item": "chimney_brick"
  },
  {
    "block": "chimney_industrial",
    "item": "chimney_industrial"
  },
  {
    "block": "machine_refinery",
    "item": "machine_refinery"
  },
  {
    "block": "machine_vacuum_distill",
    "item": "machine_vacuum_distill"
  },
  {
    "block": "machine_fraction_tower",
    "item": "machine_fraction_tower"
  },
  {
    "block": "fraction_spacer",
    "item": "fraction_spacer"
  },
  {
    "block": "machine_catalytic_cracker",
    "item": "machine_catalytic_cracker"
  },
  {
    "block": "machine_catalytic_reformer",
    "item": "machine_catalytic_reformer"
  },
  {
    "block": "machine_hydrotreater",
    "item": "machine_hydrotreater"
  },
  {
    "block": "machine_coker",
    "item": "machine_coker"
  },
  {
    "block": "machine_pyrooven",
    "item": "machine_pyrooven"
  },
  {
    "block": "machine_autosaw",
    "item": "machine_autosaw"
  },
  {
    "block": "machine_thresher",
    "item": "machine_thresher"
  },
  {
    "block": "machine_excavator",
    "item": "machine_excavator"
  },
  {
    "block": "machine_ore_slopper",
    "item": "machine_ore_slopper"
  },
  {
    "block": "machine_annihilator",
    "item": "machine_annihilator"
  },
  {
    "block": "machine_mining_laser",
    "item": "machine_mining_laser"
  },
  {
    "block": "machine_assembly_machine",
    "item": "machine_assembly_machine"
  },
  {
    "block": "machine_assembly_factory",
    "item": "machine_assembly_factory"
  },
  {
    "block": "machine_precass",
    "item": "machine_precass"
  },
  {
    "block": "machine_arc_welder",
    "item": "machine_arc_welder"
  },
  {
    "block": "machine_soldering_station",
    "item": "machine_soldering_station"
  },
  {
    "block": "machine_chemical_plant",
    "item": "machine_chemical_plant"
  },
  {
    "block": "machine_chemical_factory",
    "item": "machine_chemical_factory"
  },
  {
    "block": "machine_purex",
    "item": "machine_purex"
  },
  {
    "block": "machine_mixer",
    "item": "machine_mixer"
  },
  {
    "block": "machine_fluidtank",
    "item": "machine_fluidtank"
  },
  {
    "block": "machine_bat9000",
    "item": "machine_bat9000"
  },
  {
    "block": "machine_bigasstank",
    "item": "machine_bigasstank"
  },
  {
    "block": "machine_orbus",
    "item": "machine_orbus"
  },
  {
    "block": "machine_turbofan",
    "item": "machine_turbofan"
  },
  {
    "block": "machine_turbinegas",
    "item": "machine_turbinegas"
  },
  {
    "block": "machine_lpw2",
    "item": "machine_lpw2"
  },
  {
    "block": "press_preheater",
    "item": "press_preheater"
  },
  {
    "block": "machine_press",
    "item": "machine_press"
  },
  {
    "block": "machine_epress",
    "item": "machine_epress"
  },
  {
    "block": "machine_conveyor_press",
    "item": "machine_conveyor_press"
  },
  {
    "block": "machine_ammo_press",
    "item": "machine_ammo_press"
  },
  {
    "block": "reactor_research",
    "item": "reactor_research"
  },
  {
    "block": "reactor_zirnox",
    "item": "reactor_zirnox"
  },
  {
    "block": "machine_boiler_off",
    "item": "machine_boiler_off"
  },
  {
    "block": "machine_steam_engine",
    "item": "machine_steam_engine"
  },
  {
    "block": "machine_turbine",
    "item": "machine_turbine"
  },
  {
    "block": "machine_large_turbine",
    "item": "machine_large_turbine"
  },
  {
    "block": "machine_industrial_turbine",
    "item": "machine_industrial_turbine"
  },
  {
    "block": "machine_chungus",
    "item": "machine_chungus"
  },
  {
    "block": "machine_condenser",
    "item": "machine_condenser"
  },
  {
    "block": "machine_tower_small",
    "item": "machine_tower_small"
  },
  {
    "block": "machine_tower_large",
    "item": "machine_tower_large"
  },
  {
    "block": "machine_condenser_powered",
    "item": "machine_condenser_powered"
  },
  {
    "block": "machine_deuterium_extractor",
    "item": "machine_deuterium_extractor"
  },
  {
    "block": "machine_deuterium_tower",
    "item": "machine_deuterium_tower"
  },
  {
    "block": "machine_liquefactor",
    "item": "machine_liquefactor"
  },
  {
    "block": "machine_solidifier",
    "item": "machine_solidifier"
  },
  {
    "block": "machine_intake",
    "item": "machine_intake"
  },
  {
    "block": "machine_compressor",
    "item": "machine_compressor"
  },
  {
    "block": "machine_compressor_compact",
    "item": "machine_compressor_compact"
  },
  {
    "block": "machine_electrolyser",
    "item": "machine_electrolyser"
  },
  {
    "block": "machine_autocrafter",
    "item": "machine_autocrafter"
  },
  {
    "block": "machine_funnel",
    "item": "machine_funnel"
  },
  {
    "block": "anvil_iron",
    "item": "anvil_iron"
  },
  {
    "block": "anvil_lead",
    "item": "anvil_lead"
  },
  {
    "block": "anvil_steel",
    "item": "anvil_steel"
  },
  {
    "block": "anvil_desh",
    "item": "anvil_desh"
  },
  {
    "block": "anvil_ferrouranium",
    "item": "anvil_ferrouranium"
  },
  {
    "block": "anvil_saturnite",
    "item": "anvil_saturnite"
  },
  {
    "block": "anvil_bismuth_bronze",
    "item": "anvil_bismuth_bronze"
  },
  {
    "block": "anvil_arsenic_bronze",
    "item": "anvil_arsenic_bronze"
  },
  {
    "block": "anvil_schrabidate",
    "item": "anvil_schrabidate"
  },
  {
    "block": "anvil_dnt",
    "item": "anvil_dnt"
  },
  {
    "block": "anvil_osmiridium",
    "item": "anvil_osmiridium"
  },
  {
    "block": "anvil_murky",
    "item": "anvil_murky"
  },
  {
    "block": "machine_waste_drum",
    "item": "machine_waste_drum"
  },
  {
    "block": "machine_storage_drum",
    "item": "machine_storage_drum"
  },
  {
    "block": "machine_siren",
    "item": "machine_siren"
  },
  {
    "block": "radiobox",
    "item": "radiobox"
  },
  {
    "block": "radiorec",
    "item": "radiorec"
  },
  {
    "block": "machine_forcefield",
    "item": "machine_forcefield"
  },
  {
    "block": "crystal_virus",
    "item": "crystal_virus"
  },
  {
    "block": "crystal_hardened",
    "item": "crystal_hardened"
  },
  {
    "block": "crystal_pulsar",
    "item": "crystal_pulsar"
  },
  {
    "block": "vent_chlorine_seal",
    "item": "vent_chlorine_seal"
  },
  {
    "block": "rad_absorber",
    "item": "rad_absorber"
  },
  {
    "block": "decon",
    "item": "decon"
  },
  {
    "block": "volcano_core",
    "item": "volcano_core"
  },
  {
    "block": "volcano_rad_core",
    "item": "volcano_rad_core"
  }
]
            """;
    static final String STATE_TABLES = """
[{"block":"block_coke","property":"variant","variants":3,"candidate":"build-codex-parity-satellite-height/falling-drop-state-candidates/block_coke.json","expected_hash":"64ff2533e4498d7550da9c5d52549a43a265d69cef8bb2cd20b3da084f76644e","table":{"type":"minecraft:block","pools":[{"rolls":1,"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:block_coke","properties":{"variant":"0"}}],"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:block_coke","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:0}"}]}]},{"rolls":1,"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:block_coke","properties":{"variant":"1"}}],"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:block_coke","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:1}"}]}]},{"rolls":1,"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:block_coke","properties":{"variant":"2"}}],"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:block_coke","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:2}"}]}]}]},"values":["0","1","2"]},{"block":"concrete_colored_ext","property":"variant","variants":8,"candidate":"build-codex-parity-satellite-height/falling-drop-state-candidates/concrete_colored_ext.json","expected_hash":"4c917875757a940ae7e2db6adb698fc78871ea26f2ef64f72ecbe87ae3652043","table":{"type":"minecraft:block","pools":[{"rolls":1,"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:concrete_colored_ext","properties":{"variant":"0"}}],"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:concrete_colored_ext","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:0}"}]}]},{"rolls":1,"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:concrete_colored_ext","properties":{"variant":"1"}}],"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:concrete_colored_ext","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:1}"}]}]},{"rolls":1,"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:concrete_colored_ext","properties":{"variant":"2"}}],"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:concrete_colored_ext","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:2}"}]}]},{"rolls":1,"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:concrete_colored_ext","properties":{"variant":"3"}}],"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:concrete_colored_ext","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:3}"}]}]},{"rolls":1,"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:concrete_colored_ext","properties":{"variant":"4"}}],"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:concrete_colored_ext","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:4}"}]}]},{"rolls":1,"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:concrete_colored_ext","properties":{"variant":"5"}}],"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:concrete_colored_ext","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:5}"}]}]},{"rolls":1,"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:concrete_colored_ext","properties":{"variant":"6"}}],"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:concrete_colored_ext","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:6}"}]}]},{"rolls":1,"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:concrete_colored_ext","properties":{"variant":"7"}}],"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:concrete_colored_ext","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:7}"}]}]}]},"values":["0","1","2","3","4","5","6","7"]},{"block":"wood_structure","property":"variant","variants":3,"candidate":"build-codex-parity-satellite-height/falling-drop-state-candidates/wood_structure.json","expected_hash":"407cce34463e3b51f01d743acfad58c528036a65307b558be9e9a3488b3eebd0","table":{"type":"minecraft:block","pools":[{"rolls":1,"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:wood_structure","properties":{"variant":"0"}}],"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:wood_structure","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:0}"}]}]},{"rolls":1,"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:wood_structure","properties":{"variant":"1"}}],"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:wood_structure","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:1}"}]}]},{"rolls":1,"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:wood_structure","properties":{"variant":"2"}}],"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:wood_structure","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:2}"}]}]}]},"values":["0","1","2"]},{"block":"stone_biome","property":"variant","variants":2,"candidate":"build-codex-parity-satellite-height/falling-drop-state-candidates/stone_biome.json","expected_hash":"515de963ee84892021b44117231cc980fd795875321cdea1753665183392842c","table":{"type":"minecraft:block","pools":[{"rolls":1,"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:stone_biome","properties":{"variant":"0"}}],"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:stone_biome","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:0}"}]}]},{"rolls":1,"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:stone_biome","properties":{"variant":"1"}}],"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:stone_biome","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:1}"}]}]}]},"values":["0","1"]},{"block":"platemetal","property":"variant","variants":15,"candidate":"build-codex-parity-satellite-height/falling-drop-state-candidates/platemetal.json","expected_hash":"d401cde0113e9f0683d5d8fdc58d5868051ac77ac02d539362a99dc18ee066ba","table":{"type":"minecraft:block","pools":[{"rolls":1,"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:platemetal","properties":{"variant":"0"}}],"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:platemetal","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:0}"}]}]},{"rolls":1,"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:platemetal","properties":{"variant":"1"}}],"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:platemetal","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:1}"}]}]},{"rolls":1,"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:platemetal","properties":{"variant":"2"}}],"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:platemetal","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:2}"}]}]},{"rolls":1,"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:platemetal","properties":{"variant":"3"}}],"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:platemetal","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:3}"}]}]},{"rolls":1,"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:platemetal","properties":{"variant":"4"}}],"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:platemetal","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:4}"}]}]},{"rolls":1,"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:platemetal","properties":{"variant":"5"}}],"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:platemetal","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:5}"}]}]},{"rolls":1,"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:platemetal","properties":{"variant":"6"}}],"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:platemetal","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:6}"}]}]},{"rolls":1,"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:platemetal","properties":{"variant":"7"}}],"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:platemetal","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:7}"}]}]},{"rolls":1,"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:platemetal","properties":{"variant":"8"}}],"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:platemetal","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:8}"}]}]},{"rolls":1,"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:platemetal","properties":{"variant":"9"}}],"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:platemetal","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:9}"}]}]},{"rolls":1,"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:platemetal","properties":{"variant":"10"}}],"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:platemetal","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:10}"}]}]},{"rolls":1,"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:platemetal","properties":{"variant":"11"}}],"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:platemetal","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:11}"}]}]},{"rolls":1,"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:platemetal","properties":{"variant":"12"}}],"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:platemetal","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:12}"}]}]},{"rolls":1,"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:platemetal","properties":{"variant":"13"}}],"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:platemetal","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:13}"}]}]},{"rolls":1,"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:platemetal","properties":{"variant":"14"}}],"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:platemetal","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:14}"}]}]}]},"values":["0","1","2","3","4","5","6","7","8","9","10","11","12","13","14"]},{"block":"concrete_colored","property":"variant","variants":16,"candidate":"build-codex-parity-satellite-height/falling-drop-small-state-candidates/concrete_colored.json","expected_hash":"2de4cb1ba4aad11a313d40b67aa52b777ca9252d699a8056d0393b41108a5031","table":{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:concrete_colored","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:0}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:concrete_colored","properties":{"variant":"0"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:concrete_colored","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:1}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:concrete_colored","properties":{"variant":"1"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:concrete_colored","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:2}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:concrete_colored","properties":{"variant":"2"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:concrete_colored","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:3}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:concrete_colored","properties":{"variant":"3"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:concrete_colored","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:4}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:concrete_colored","properties":{"variant":"4"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:concrete_colored","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:5}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:concrete_colored","properties":{"variant":"5"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:concrete_colored","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:6}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:concrete_colored","properties":{"variant":"6"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:concrete_colored","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:7}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:concrete_colored","properties":{"variant":"7"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:concrete_colored","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:8}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:concrete_colored","properties":{"variant":"8"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:concrete_colored","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:9}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:concrete_colored","properties":{"variant":"9"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:concrete_colored","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:10}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:concrete_colored","properties":{"variant":"10"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:concrete_colored","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:11}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:concrete_colored","properties":{"variant":"11"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:concrete_colored","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:12}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:concrete_colored","properties":{"variant":"12"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:concrete_colored","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:13}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:concrete_colored","properties":{"variant":"13"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:concrete_colored","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:14}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:concrete_colored","properties":{"variant":"14"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:concrete_colored","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:15}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:concrete_colored","properties":{"variant":"15"}}]}]},"values":["0","1","2","3","4","5","6","7","8","9","10","11","12","13","14","15"]},{"block":"deco_computer","property":null,"variants":1,"candidate":"build-codex-parity-satellite-height/falling-drop-small-state-candidates/deco_computer.json","expected_hash":"a38f77957af10b464e47fc7bc4164b81064692e6bd290caf60911143dc43ab5d","table":{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:deco_computer"}]}]},"values":[null]},{"block":"deco_crt","property":"variant","variants":4,"candidate":"build-codex-parity-satellite-height/falling-drop-small-state-candidates/deco_crt.json","expected_hash":"b9a3a84fa9f1d29e8c1cc09d257680263bd0b8a1d1ff4c682b8e99ace5164764","table":{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:deco_crt","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:0}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:deco_crt","properties":{"variant":"0"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:deco_crt","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:1}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:deco_crt","properties":{"variant":"1"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:deco_crt","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:2}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:deco_crt","properties":{"variant":"2"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:deco_crt","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:3}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:deco_crt","properties":{"variant":"3"}}]}]},"values":["0","1","2","3"]},{"block":"deco_toaster","property":"variant","variants":3,"candidate":"build-codex-parity-satellite-height/falling-drop-small-state-candidates/deco_toaster.json","expected_hash":"8f5407caca04bc142823f2ba845873b549476f205cb05fdc8eccc2826b0842f3","table":{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:deco_toaster","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:0}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:deco_toaster","properties":{"variant":"0"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:deco_toaster","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:1}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:deco_toaster","properties":{"variant":"1"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:deco_toaster","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:2}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:deco_toaster","properties":{"variant":"2"}}]}]},"values":["0","1","2"]},{"block":"filing_cabinet","property":"variant","variants":2,"candidate":"build-codex-parity-satellite-height/falling-drop-small-state-candidates/filing_cabinet.json","expected_hash":"6e338d1f2929d5e95aaffda9dfbd8a44f171c82c05ebaf7fbbd2c2300657d5d5","table":{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:filing_cabinet","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:0}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:filing_cabinet","properties":{"variant":"0"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:filing_cabinet","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:1}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:filing_cabinet","properties":{"variant":"1"}}]}]},"values":["0","1"]},{"block":"steel_scaffold","property":"variant","variants":4,"candidate":"build-codex-parity-satellite-height/falling-drop-small-state-candidates/steel_scaffold.json","expected_hash":"0aa57bc3db66d5e0db2ed9490edadefcb09b47ba296b7771cd8c37607ebe9dfa","table":{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:steel_scaffold","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:0}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:steel_scaffold","properties":{"variant":"0"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:steel_scaffold","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:1}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:steel_scaffold","properties":{"variant":"1"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:steel_scaffold","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:2}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:steel_scaffold","properties":{"variant":"2"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:steel_scaffold","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:3}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:steel_scaffold","properties":{"variant":"3"}}]}]},"values":["0","1","2","3"]},{"block":"fence_metal","property":"force_post","variants":2,"candidate":"build-codex-parity-satellite-height/falling-drop-small-state-candidates/fence_metal.json","expected_hash":"a4e9103b5f4f02f1c301171655ee5514d52611f19ccada79cd62f15271ff5773","table":{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:fence_metal","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:0}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:fence_metal","properties":{"force_post":"false"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:fence_metal","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:1}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:fence_metal","properties":{"force_post":"true"}}]}]},"values":["false","true"]},{"block":"sellafield","property":"level","variants":6,"candidate":"build-codex-parity-satellite-height/falling-drop-small-state-candidates/sellafield.json","expected_hash":"1c75ceda459319cf32216df98debf179eb5d95b5cdb5c2cdad1fde112184f317","table":{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:sellafield","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:0}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:sellafield","properties":{"level":"0"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:sellafield","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:1}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:sellafield","properties":{"level":"1"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:sellafield","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:2}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:sellafield","properties":{"level":"2"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:sellafield","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:3}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:sellafield","properties":{"level":"3"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:sellafield","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:4}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:sellafield","properties":{"level":"4"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:sellafield","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:5}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:sellafield","properties":{"level":"5"}}]}]},"values":["0","1","2","3","4","5"]},{"block":"red_cable_box","property":"size","variants":5,"candidate":"build-codex-parity-satellite-height/falling-drop-small-state-candidates/red_cable_box.json","expected_hash":"573537e33ffd3bd1a344799203a204767cfb6e6023dd9ad4d17e2cc2d7c95e4c","table":{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:red_cable_box","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:0}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:red_cable_box","properties":{"size":"0"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:red_cable_box","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:1}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:red_cable_box","properties":{"size":"1"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:red_cable_box","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:2}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:red_cable_box","properties":{"size":"2"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:red_cable_box","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:3}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:red_cable_box","properties":{"size":"3"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:red_cable_box","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:4}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:red_cable_box","properties":{"size":"4"}}]}]},"values":["0","1","2","3","4"]},{"block":"fluid_duct_neo","property":"legacy_style","variants":3,"candidate":"build-codex-parity-satellite-height/falling-drop-small-state-candidates/fluid_duct_neo.json","expected_hash":"527ae8cff9b5002551723acf06745da59cf57ca4fbbba4938dd74c58b7ea24d0","table":{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:fluid_duct_neo","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:0}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:fluid_duct_neo","properties":{"legacy_style":"0"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:fluid_duct_neo","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:1}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:fluid_duct_neo","properties":{"legacy_style":"1"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:fluid_duct_neo","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:2}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:fluid_duct_neo","properties":{"legacy_style":"2"}}]}]},"values":["0","1","2"]},{"block":"fluid_duct_box","property":"legacy_metadata","variants":15,"candidate":"build-codex-parity-satellite-height/falling-drop-small-state-candidates/fluid_duct_box.json","expected_hash":"87ef12692a8bb75255e5fbd8e2b82b0ae44d978b14f0d1345741ee73304badda","table":{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:fluid_duct_box","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:0}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:fluid_duct_box","properties":{"legacy_metadata":"0"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:fluid_duct_box","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:1}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:fluid_duct_box","properties":{"legacy_metadata":"1"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:fluid_duct_box","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:2}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:fluid_duct_box","properties":{"legacy_metadata":"2"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:fluid_duct_box","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:3}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:fluid_duct_box","properties":{"legacy_metadata":"3"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:fluid_duct_box","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:4}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:fluid_duct_box","properties":{"legacy_metadata":"4"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:fluid_duct_box","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:5}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:fluid_duct_box","properties":{"legacy_metadata":"5"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:fluid_duct_box","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:6}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:fluid_duct_box","properties":{"legacy_metadata":"6"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:fluid_duct_box","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:7}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:fluid_duct_box","properties":{"legacy_metadata":"7"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:fluid_duct_box","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:8}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:fluid_duct_box","properties":{"legacy_metadata":"8"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:fluid_duct_box","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:9}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:fluid_duct_box","properties":{"legacy_metadata":"9"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:fluid_duct_box","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:10}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:fluid_duct_box","properties":{"legacy_metadata":"10"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:fluid_duct_box","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:11}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:fluid_duct_box","properties":{"legacy_metadata":"11"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:fluid_duct_box","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:12}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:fluid_duct_box","properties":{"legacy_metadata":"12"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:fluid_duct_box","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:13}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:fluid_duct_box","properties":{"legacy_metadata":"13"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:fluid_duct_box","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:14}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:fluid_duct_box","properties":{"legacy_metadata":"14"}}]}]},"values":["0","1","2","3","4","5","6","7","8","9","10","11","12","13","14"]},{"block":"fluid_duct_exhaust","property":"legacy_metadata","variants":15,"candidate":"build-codex-parity-satellite-height/falling-drop-small-state-candidates/fluid_duct_exhaust.json","expected_hash":"6c52b8b5fc01cab0e6a3929db596bf4d8291b8b2286613091dd72f8fa13eb5d9","table":{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:fluid_duct_exhaust","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:0}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:fluid_duct_exhaust","properties":{"legacy_metadata":"0"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:fluid_duct_exhaust","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:1}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:fluid_duct_exhaust","properties":{"legacy_metadata":"1"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:fluid_duct_exhaust","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:2}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:fluid_duct_exhaust","properties":{"legacy_metadata":"2"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:fluid_duct_exhaust","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:3}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:fluid_duct_exhaust","properties":{"legacy_metadata":"3"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:fluid_duct_exhaust","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:4}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:fluid_duct_exhaust","properties":{"legacy_metadata":"4"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:fluid_duct_exhaust","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:5}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:fluid_duct_exhaust","properties":{"legacy_metadata":"5"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:fluid_duct_exhaust","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:6}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:fluid_duct_exhaust","properties":{"legacy_metadata":"6"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:fluid_duct_exhaust","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:7}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:fluid_duct_exhaust","properties":{"legacy_metadata":"7"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:fluid_duct_exhaust","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:8}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:fluid_duct_exhaust","properties":{"legacy_metadata":"8"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:fluid_duct_exhaust","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:9}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:fluid_duct_exhaust","properties":{"legacy_metadata":"9"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:fluid_duct_exhaust","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:10}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:fluid_duct_exhaust","properties":{"legacy_metadata":"10"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:fluid_duct_exhaust","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:11}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:fluid_duct_exhaust","properties":{"legacy_metadata":"11"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:fluid_duct_exhaust","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:12}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:fluid_duct_exhaust","properties":{"legacy_metadata":"12"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:fluid_duct_exhaust","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:13}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:fluid_duct_exhaust","properties":{"legacy_metadata":"13"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:fluid_duct_exhaust","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:14}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:fluid_duct_exhaust","properties":{"legacy_metadata":"14"}}]}]},"values":["0","1","2","3","4","5","6","7","8","9","10","11","12","13","14"]},{"block":"pile_device","property":"kind","variants":3,"candidate":"build-codex-parity-satellite-height/falling-drop-small-state-candidates/pile_device.json","expected_hash":"b094dadb4cce37e08382987d39143ef52a116f2396f925cd8f56bf5105b85b2c","table":{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:pile_device","functions":[{"function":"minecraft:set_nbt","tag":"{hbmPileDeviceKind:\\"loader\\"}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:pile_device","properties":{"kind":"loader"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:pile_device","functions":[{"function":"minecraft:set_nbt","tag":"{hbmPileDeviceKind:\\"vent\\"}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:pile_device","properties":{"kind":"vent"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:pile_device","functions":[{"function":"minecraft:set_nbt","tag":"{hbmPileDeviceKind:\\"control\\"}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:pile_device","properties":{"kind":"control"}}]}]},"values":["loader","vent","control"]},{"block":"lightstone","property":"variant","variants":5,"candidate":"build-codex-parity-satellite-height/falling-drop-multi-split-candidates/lightstone.json","expected_hash":"a5b76c5934646eee1ebd17107d6192982922c3beb0433e4b1e0be2e42755b95d","table":{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:lightstone","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:0}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:lightstone","properties":{"variant":"0"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:lightstone","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:1}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:lightstone","properties":{"variant":"1"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:lightstone","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:2}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:lightstone","properties":{"variant":"2"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:lightstone","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:3}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:lightstone","properties":{"variant":"3"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:lightstone","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:4}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:lightstone","properties":{"variant":"4"}}]}]},"values":["0","1","2","3","4"]},{"block":"vinyl_tile","property":"variant","variants":2,"candidate":"build-codex-parity-satellite-height/falling-drop-multi-split-candidates/vinyl_tile.json","expected_hash":"44b1c7ad18245339e361bfd43e1af7166e6045b6fb4cd8e8a5dd4cc39a2ff0c1","table":{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:vinyl_tile","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:0}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:vinyl_tile","properties":{"variant":"0"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:vinyl_tile","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:1}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:vinyl_tile","properties":{"variant":"1"}}]}]},"values":["0","1"]},{"block":"rad_absorber","property":"tier","variants":4,"candidate":"build-codex-parity-satellite-height/falling-drop-multi-split-candidates/rad_absorber.json","expected_hash":"46fdf1046254e39bba3a9bbf0464db8b6f3c853512a7955507ceb7377f616a3c","table":{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:rad_absorber","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:0}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:rad_absorber","properties":{"tier":"0"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:rad_absorber","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:1}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:rad_absorber","properties":{"tier":"1"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:rad_absorber","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:2}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:rad_absorber","properties":{"tier":"2"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:rad_absorber","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:3}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:rad_absorber","properties":{"tier":"3"}}]}]},"values":["0","1","2","3"]},{"block":"watz_end","property":"riveted","variants":2,"candidate":"build-codex-parity-satellite-height/falling-drop-state-candidates/watz_end.json","expected_hash":"9a270a693e7d87a561f1b19e84c2345afe276f55bb3a40502df08ac848527831","table":{"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:watz_end","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:0}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:watz_end","properties":{"riveted":"false"}}]},{"rolls":1,"entries":[{"type":"minecraft:item","name":"hbm_ntm_rebirth:watz_end","functions":[{"function":"minecraft:set_nbt","tag":"{hbmLegacyVariant:1}"}]}],"conditions":[{"condition":"minecraft:block_state_property","block":"hbm_ntm_rebirth:watz_end","properties":{"riveted":"true"}}]}]},"values":["false","true"]}]
            """;
    private FallingDropMappingFixtures() { }
}
