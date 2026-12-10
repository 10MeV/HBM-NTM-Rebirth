package com.hbm.ntm.gametest;

/** Independent source ModBlocks setters plus explicitly traced constructor defaults.
 * Scope and exact source lines: decoration-source-properties.json engineering report.
 * Slabs/stairs retain dynamic material contracts and are deliberately not assigned zero defaults. */
final class DecorationSourcePropertyFixtures {
    private DecorationSourcePropertyFixtures() { }
    static final String HARDNESS =
            "stone_gneiss:1.5 gneiss_brick:1.5 gneiss_tile:1.5 gneiss_chiseled:1.5 stone_depth:-1 depth_brick:-1 " +
            "depth_tiles:-1 depth_nether_brick:-1 depth_nether_tiles:-1 depth_dnt:-1 stone_depth_nether:-1 basalt:5.0 " +
            "basalt_smooth:5.0 basalt_brick:5.0 basalt_polished:5.0 basalt_tiles:5.0 deco_titanium:5.0 deco_red_copper:5.0 " +
            "deco_tungsten:5.0 deco_aluminium:5.0 deco_steel:5.0 deco_rusty_steel:5.0 deco_lead:5.0 deco_beryllium:5.0 " +
            "platemetal:5.0 deco_asbestos:5.0 deco_rbmk:5.0 deco_rbmk_smooth:5.0 deco_emitter:5.0 part_emitter:5.0 " +
            "pedestal:2.0 bobblehead:0.0 snowglobe:0.0 plushie:0.0 vending_machine:5.0 gravel_obsidian:5.0 " +
            "gravel_diamond:0.6 asphalt:15.0 asphalt_light:15.0 sandbags:5.0 wood_barrier:5.0 wood_structure:5.0 " +
            "reinforced_brick:15.0 reinforced_glass:2.0 reinforced_glass_pane:2.0 reinforced_light:15.0 reinforced_sand:15.0 reinforced_lamp_off:15.0 " +
            "reinforced_lamp_on:15.0 reinforced_laminate:15.0 reinforced_laminate_pane:15.0 lamp_tritium_green_off:3.0 lamp_tritium_green_on:3.0 lamp_tritium_blue_off:3.0 " +
            "lamp_tritium_blue_on:3.0 lamp_demon:3.0 lantern:3.0 lantern_behemoth:3.0 spotlight_incandescent:0.5 spotlight_incandescent_off:0.5 " +
            "spotlight_fluoro:0.5 spotlight_fluoro_off:0.5 spotlight_halogen:0.5 spotlight_halogen_off:0.5 spotlight_beam:-1 floodlight:5.0 " +
            "floodlight_beam:-1 rebar:15.0 reinforced_stone:15.0 concrete_smooth:15.0 concrete_colored:15.0 concrete_colored_ext:15.0 " +
            "concrete:15.0 concrete_asbestos:15.0 concrete_rebar:50.0 concrete_super:150.0 concrete_super_broken:10.0 concrete_pillar:15.0 " +
            "brick_concrete:15.0 brick_concrete_mossy:15.0 brick_concrete_cracked:15.0 brick_concrete_broken:15.0 brick_concrete_marked:15.0 brick_obsidian:15.0 " +
            "brick_light:5.0 brick_compound:15.0 cmb_brick:25.0 cmb_brick_reinforced:25.0 brick_asbestos:5.0 brick_fire:5.0 " +
            "ducrete_smooth:20.0 ducrete:20.0 brick_ducrete:15.0 reinforced_ducrete:20.0 lightstone:2 vinyl_tile:10.0 " +
            "tile_lab:1.0 tile_lab_cracked:1.0 tile_lab_broken:1.0 block_meteor:15.0 block_meteor_cobble:15.0 block_meteor_broken:15.0 " +
            "block_meteor_molten:15.0 block_meteor_treasure:15.0 meteor_polished:15.0 meteor_brick:15.0 meteor_brick_mossy:15.0 meteor_brick_cracked:15.0 " +
            "meteor_pillar:15.0 meteor_battery:15.0 moon_turf:0.5 deco_computer:5.0 deco_crt:5.0 deco_toaster:5.0 " +
            "filing_cabinet:10.0 tape_recorder:5.0 steel_poles:5.0 pole_top:5.0 pole_satellite_receiver:5.0 steel_wall:5.0 " +
            "steel_corner:15.0 steel_roof:5.0 steel_beam:5.0 steel_scaffold:5.0 steel_grate:2.0 steel_grate_wide:2.0 " +
            "broadcaster_pc:5.0 geiger:15.0 hev_battery:0.5 fence_metal:15.0 ash_digamma:0.5 sand_boron:0.5 " +
            "sand_lead:0.5 sand_uranium:0.5 sand_polonium:0.5 sand_quartz:0.5 glass_boron:0.3 glass_lead:0.3 " +
            "glass_uranium:0.3 glass_trinitite:0.3 glass_polonium:0.3 glass_ash:3 glass_quartz:1.0 glass_polarized:0.3 " +
            "waste_planks:0.5 frozen_planks:0.5 chain:0.25 ladder_sturdy:0.25 ladder_gold:0.25 ladder_copper:0.25 " +
            "ladder_titanium:0.25 ladder_steel:0.25 trapdoor_steel:3 barbed_wire:5.0 barbed_wire_fire:5.0 barbed_wire_poison:5.0 " +
            "barbed_wire_acid:5.0 barbed_wire_wither:5.0 barbed_wire_ultradeath:5.0 spikes:2.5 boxcar:10.0";
    static final String LIGHT =
            "asphalt_light:15 reinforced_light:15 lamp_demon:15 lantern:15 block_meteor_molten:11 hev_battery:10 " +
            "glass_uranium:5 glass_trinitite:5 glass_polonium:5";
    static final String EXPLICIT_OPACITY =
            "reinforced_glass:0 reinforced_glass_pane:1 reinforced_laminate:0 reinforced_laminate_pane:1 brick_obsidian:15";
    static final String STAIRS =
            "concrete_smooth_stairs:concrete_smooth concrete_stairs:concrete concrete_asbestos_stairs:concrete_asbestos ducrete_smooth_stairs:ducrete_smooth ducrete_stairs:ducrete brick_concrete_stairs:brick_concrete brick_concrete_mossy_stairs:brick_concrete_mossy brick_concrete_cracked_stairs:brick_concrete_cracked brick_concrete_broken_stairs:brick_concrete_broken brick_ducrete_stairs:brick_ducrete reinforced_stone_stairs:reinforced_stone reinforced_brick_stairs:reinforced_brick brick_obsidian_stairs:brick_obsidian brick_light_stairs:brick_light brick_compound_stairs:brick_compound brick_asbestos_stairs:brick_asbestos brick_fire_stairs:brick_fire asphalt_stairs:asphalt lightstone_tile_stairs:lightstone lightstone_bricks_stairs:lightstone";
}
