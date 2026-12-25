package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Independent original-constructor oracle; does not derive expectations from modern tags/providers. */
@PrefixGameTestTemplate(false)
public final class AllBlockHarvestGameTests {
    private static final String SOURCE_CONTRACTS =
            "acid_block:none:0:100.0 air_purifier:pickaxe:1:5.0 ancient_scrap:pickaxe:1:100.0 anvil_arsenic_bronze:pickaxe:1:5.0 anvil_bismuth_bronze:pickaxe:1:5.0 " +
            "anvil_desh:pickaxe:1:5.0 anvil_dnt:pickaxe:1:5.0 anvil_ferrouranium:pickaxe:1:5.0 anvil_iron:pickaxe:1:5.0 anvil_lead:pickaxe:1:5.0 " +
            "anvil_murky:pickaxe:1:5.0 anvil_osmiridium:pickaxe:1:5.0 anvil_saturnite:pickaxe:1:5.0 anvil_schrabidate:pickaxe:1:5.0 anvil_steel:pickaxe:1:5.0 " +
            "ash_digamma:none:0:0.5 asphalt:pickaxe:1:15.0 asphalt_light:pickaxe:1:15.0 asphalt_stairs:pickaxe:1:15.0 balefire:none:0:0.0 " +
            "barbed_wire:pickaxe:1:5.0 barbed_wire_acid:pickaxe:1:5.0 barbed_wire_fire:pickaxe:1:5.0 barbed_wire_poison:pickaxe:1:5.0 barbed_wire_ultradeath:pickaxe:1:5.0 " +
            "barbed_wire_wither:pickaxe:1:5.0 barrel_antimatter:pickaxe:1:2.0 barrel_corroded:pickaxe:1:2.0 barrel_plastic:pickaxe:1:2.0 barrel_steel:pickaxe:1:2.0 " +
            "barrel_tcalloy:pickaxe:1:2.0 barricade:none:0:1.0 basalt:pickaxe:1:5.0 basalt_brick:pickaxe:1:5.0 basalt_polished:pickaxe:1:5.0 " +
            "basalt_smooth:pickaxe:1:5.0 basalt_tiles:pickaxe:1:5.0 blast_door:pickaxe:1:10.0 block_actinium:pickaxe:1:5.0 block_aluminium:pickaxe:1:5.0 " +
            "block_asbestos:none:0:5.0 block_australium:pickaxe:1:5.0 block_bakelite:pickaxe:1:3.0 block_beryllium:pickaxe:1:5.0 block_bismuth:pickaxe:1:5.0 " +
            "block_boron:pickaxe:1:5.0 block_c4:none:0:2.0 block_cadmium:pickaxe:1:5.0 block_cap_fritz:pickaxe:1:5.0 block_cap_korl:pickaxe:1:5.0 " +
            "block_cap_nuka:pickaxe:1:5.0 block_cap_quantum:pickaxe:1:5.0 block_cap_rad:pickaxe:1:5.0 block_cap_sparkle:pickaxe:1:5.0 block_cdalloy:pickaxe:1:5.0 " +
            "block_cobalt:pickaxe:1:5.0 block_coke:pickaxe:1:5.0 block_coltan:pickaxe:1:5.0 block_combine_steel:pickaxe:1:5.0 " +
            "block_corium:pickaxe:1:100.0 block_corium_cobble:pickaxe:1:100.0 block_desh:pickaxe:1:5.0 block_dineutronium:pickaxe:1:5.0 block_dura_steel:pickaxe:1:5.0 " +
            "block_electrical_scrap:pickaxe:1:2.5 block_euphemium:pickaxe:1:5.0 block_euphemium_cluster:pickaxe:1:5.0 block_fallout:none:0:0.2 block_fiberglass:none:0:5.0 " +
            "block_fluorite:pickaxe:1:5.0 block_foam:none:1:0.5 block_graphite:pickaxe:1:5.0 block_insulator:none:0:5.0 block_lanthanium:pickaxe:1:5.0 " +
            "block_lead:pickaxe:1:5.0 block_lithium:pickaxe:1:5.0 block_magnetized_tungsten:pickaxe:1:5.0 block_meteor:pickaxe:1:15.0 block_meteor_broken:pickaxe:1:15.0 " +
            "block_meteor_cobble:pickaxe:1:15.0 block_meteor_molten:pickaxe:1:15.0 block_meteor_treasure:pickaxe:1:15.0 block_mox_fuel:pickaxe:1:5.0 block_neptunium:pickaxe:1:5.0 " +
            "block_niobium:pickaxe:1:5.0 block_niter:pickaxe:1:5.0 block_plutonium:pickaxe:1:5.0 block_plutonium_fuel:pickaxe:1:5.0 block_polonium:pickaxe:1:5.0 " +
            "block_polymer:pickaxe:1:3.0 block_pu238:pickaxe:1:5.0 block_pu239:pickaxe:1:5.0 block_pu240:pickaxe:1:5.0 block_pu_mix:pickaxe:1:5.0 " +
            "block_ra226:pickaxe:1:5.0 block_red_copper:pickaxe:1:5.0 block_red_phosphorus:none:0:5.0 block_rubber:pickaxe:1:3.0 block_schrabidate:pickaxe:1:5.0 " +
            "block_schrabidium:pickaxe:1:5.0 block_schrabidium_cluster:pickaxe:1:5.0 block_schrabidium_fuel:pickaxe:1:5.0 block_schraranium:pickaxe:1:5.0 block_scrap:none:0:2.5 " +
            "block_semtex:none:0:2.0 block_slag:pickaxe:1:2.0 block_slag_broken:pickaxe:1:2.0 block_smore:pickaxe:1:15.0 block_solinium:pickaxe:1:5.0 " +
            "block_starmetal:pickaxe:1:5.0 block_steel:pickaxe:1:5.0 block_sulfur:pickaxe:1:5.0 block_tantalium:pickaxe:1:5.0 block_tcalloy:pickaxe:1:5.0 " +
            "block_thorium:pickaxe:1:5.0 block_thorium_fuel:pickaxe:1:5.0 block_titanium:pickaxe:1:5.0 block_trinitite:pickaxe:1:5.0 block_tritium:none:0:3.0 " +
            "block_tungsten:pickaxe:1:5.0 block_u233:pickaxe:1:5.0 block_u235:pickaxe:1:5.0 block_u238:pickaxe:1:5.0 block_uranium:pickaxe:1:5.0 " +
            "block_uranium_fuel:pickaxe:1:5.0 block_waste:pickaxe:1:5.0 block_waste_painted:pickaxe:1:5.0 block_waste_vitrified:pickaxe:1:5.0 block_white_phosphorus:pickaxe:1:5.0 " +
            "block_yellowcake:none:0:5.0 block_zirconium:pickaxe:1:5.0 bobblehead:pickaxe:1:0.0 bomb_multi:pickaxe:1:0.0 boxcar:pickaxe:1:10.0 " +
            "brick_asbestos:pickaxe:1:5.0 brick_asbestos_stairs:pickaxe:1:5.0 brick_compound:pickaxe:1:15.0 brick_compound_stairs:pickaxe:1:15.0 brick_concrete:pickaxe:1:15.0 " +
            "brick_concrete_broken:pickaxe:1:15.0 brick_concrete_broken_stairs:pickaxe:1:15.0 brick_concrete_cracked:pickaxe:1:15.0 brick_concrete_cracked_stairs:pickaxe:1:15.0 brick_concrete_marked:pickaxe:1:15.0 " +
            "brick_concrete_mossy:pickaxe:1:15.0 brick_concrete_mossy_stairs:pickaxe:1:15.0 brick_concrete_stairs:pickaxe:1:15.0 brick_double_slab:pickaxe:1:dynamic brick_ducrete:pickaxe:1:15.0 " +
            "brick_ducrete_stairs:pickaxe:1:15.0 brick_fire:pickaxe:1:5.0 brick_fire_stairs:pickaxe:1:5.0 brick_light:pickaxe:1:5.0 brick_light_stairs:pickaxe:1:5.0 " +
            "brick_obsidian:pickaxe:1:15.0 brick_obsidian_stairs:pickaxe:1:15.0 brick_slab:pickaxe:1:dynamic broadcaster_pc:pickaxe:1:5.0 burning_earth:none:0:0.6 " +
            "c4:none:0:0.0 cable_detector:pickaxe:1:5.0 cable_diode:pickaxe:1:5.0 cable_switch:pickaxe:1:5.0 capacitor_bus:pickaxe:1:5.0 " +
            "capacitor_copper:pickaxe:1:5.0 capacitor_gold:pickaxe:1:5.0 capacitor_niobium:pickaxe:1:5.0 capacitor_schrabidate:pickaxe:1:5.0 capacitor_tantalium:pickaxe:1:5.0 " +
            "cargo_door:pickaxe:1:5.0 cargo_elevator:pickaxe:1:5.0 chain:pickaxe:1:0.25 charge_c4:none:0:0.0 charge_dynamite:none:0:0.0 " +
            "charge_miner:none:0:0.0 charge_semtex:none:0:0.0 charger:pickaxe:1:5.0 chimney_brick:pickaxe:1:5.0 chimney_industrial:pickaxe:1:5.0 " +
            "chlorine_gas:none:0:0.0 cluster_aluminium:pickaxe:1:5.0 cluster_copper:pickaxe:1:5.0 cluster_depth_iron:pickaxe:1:-1.0 cluster_depth_titanium:pickaxe:1:-1.0 " +
            "cluster_depth_tungsten:pickaxe:1:-1.0 cluster_iron:pickaxe:1:5.0 cluster_titanium:pickaxe:1:5.0 cmb_brick:pickaxe:1:25.0 cmb_brick_reinforced:pickaxe:1:25.0 " +
            "compact_launcher:pickaxe:1:5.0 concrete:pickaxe:1:15.0 concrete_asbestos:pickaxe:1:15.0 concrete_asbestos_stairs:pickaxe:1:15.0 concrete_brick_double_slab:pickaxe:1:dynamic " +
            "concrete_brick_slab:pickaxe:1:dynamic concrete_colored:pickaxe:1:15.0 concrete_colored_ext:pickaxe:1:15.0 concrete_double_slab:pickaxe:1:dynamic concrete_pillar:pickaxe:1:15.0 " +
            "concrete_rebar:pickaxe:1:50.0 concrete_slab:pickaxe:1:dynamic concrete_smooth:pickaxe:1:15.0 concrete_smooth_stairs:pickaxe:1:15.0 concrete_stairs:pickaxe:1:15.0 " +
            "concrete_super:pickaxe:1:150.0 concrete_super_broken:pickaxe:1:10.0 conveyor:pickaxe:1:2.0 conveyor_chute:pickaxe:1:2.0 conveyor_double:pickaxe:1:2.0 " +
            "conveyor_express:pickaxe:1:2.0 conveyor_lift:pickaxe:1:2.0 conveyor_triple:pickaxe:1:2.0 corium_block:none:0:100.0 crane_boxer:pickaxe:1:5.0 " +
            "crane_extractor:pickaxe:1:5.0 crane_grabber:pickaxe:1:5.0 crane_inserter:pickaxe:1:5.0 crane_partitioner:pickaxe:1:5.0 crane_router:pickaxe:1:5.0 " +
            "crane_splitter:pickaxe:1:5.0 crane_unboxer:pickaxe:1:5.0 crashed_bomb:pickaxe:1:-1.0 crate_desh:pickaxe:1:5.0 crate_iron:pickaxe:1:5.0 " +
            "crate_steel:pickaxe:1:5.0 crate_supply:axe:0:1.0 crate_tungsten:pickaxe:1:7.5 crystal_hardened:pickaxe:1:15.0 crystal_pulsar:pickaxe:1:15.0 " +
            "crystal_virus:pickaxe:1:15.0 deco_aluminium:pickaxe:1:5.0 deco_asbestos:none:0:5.0 deco_beryllium:pickaxe:1:5.0 deco_computer:pickaxe:1:5.0 " +
            "deco_crt:pickaxe:1:5.0 deco_emitter:pickaxe:1:5.0 deco_lead:pickaxe:1:5.0 deco_rbmk:pickaxe:1:5.0 deco_rbmk_smooth:pickaxe:1:5.0 " +
            "deco_red_copper:pickaxe:1:5.0 deco_rusty_steel:pickaxe:1:5.0 deco_steel:pickaxe:1:5.0 deco_titanium:pickaxe:1:5.0 deco_toaster:pickaxe:1:5.0 " +
            "deco_tungsten:pickaxe:1:5.0 decon:pickaxe:1:5.0 deepslate_cluster_aluminium:pickaxe:1:5.0 deepslate_cluster_copper:pickaxe:1:5.0 deepslate_cluster_iron:pickaxe:1:5.0 " +
            "deepslate_cluster_titanium:pickaxe:1:5.0 deepslate_ore_alexandrite:pickaxe:1:-1.0 deepslate_ore_aluminium:pickaxe:1:5.0 deepslate_ore_asbestos:pickaxe:1:5.0 deepslate_ore_beryllium:pickaxe:1:5.0 " +
            "deepslate_ore_cinnebar:pickaxe:1:5.0 deepslate_ore_cobalt:pickaxe:1:5.0 deepslate_ore_coltan:pickaxe:1:15.0 deepslate_ore_fluorite:pickaxe:1:5.0 deepslate_ore_lead:pickaxe:1:5.0 " +
            "deepslate_ore_lignite:pickaxe:1:5.0 deepslate_ore_niter:pickaxe:1:5.0 deepslate_ore_rare:pickaxe:1:5.0 deepslate_ore_sulfur:pickaxe:1:5.0 deepslate_ore_thorium:pickaxe:1:5.0 " +
            "deepslate_ore_titanium:pickaxe:1:5.0 deepslate_ore_tungsten:pickaxe:1:5.0 deepslate_ore_uranium:pickaxe:1:5.0 depth_brick:pickaxe:1:-1.0 depth_dnt:pickaxe:1:-1.0 " +
            "depth_nether_brick:pickaxe:1:-1.0 depth_nether_tiles:pickaxe:1:-1.0 depth_tiles:pickaxe:1:-1.0 det_charge:pickaxe:1:0.1 det_cord:pickaxe:1:0.1 " +
            "det_miner:pickaxe:1:0.1 det_nuke:pickaxe:1:0.1 dfc_core:pickaxe:1:5.0 dfc_emitter:pickaxe:1:5.0 dfc_injector:pickaxe:1:5.0 " +
            "dfc_receiver:pickaxe:1:5.0 dfc_stabilizer:pickaxe:1:5.0 dirt_dead:none:0:0.5 dirt_oily:none:0:0.5 door_bunker:pickaxe:1:10.0 " +
            "door_metal:pickaxe:1:5.0 door_office:pickaxe:1:10.0 door_red:pickaxe:1:10.0 drone_crate:pickaxe:1:0.1 drone_crate_provider:pickaxe:1:0.1 " +
            "drone_crate_requester:pickaxe:1:0.1 drone_dock:pickaxe:1:0.1 drone_waypoint:none:0:0.1 drone_waypoint_request:none:0:0.1 ducrete:pickaxe:1:20.0 " +
            "ducrete_smooth:pickaxe:1:20.0 ducrete_smooth_stairs:pickaxe:1:20.0 ducrete_stairs:pickaxe:1:20.0 dummy_block:pickaxe:1:5.0 dummy_block_blast:pickaxe:1:10.0 " +
            "dummy_plate_cargo:pickaxe:1:5.0 dummy_plate_compact_launcher:pickaxe:1:5.0 dummy_plate_launch_table:pickaxe:1:5.0 dummy_port_compact_launcher:pickaxe:1:5.0 dummy_port_launch_table:pickaxe:1:5.0 " +
            "dynamite:none:0:0.0 emp_bomb:pickaxe:1:5.0 fallout:none:0:0.1 fence_metal:pickaxe:1:15.0 field_disturber:pickaxe:1:5.0 " +
            "filing_cabinet:pickaxe:1:10.0 fire_digamma:none:0:0.0 fire_door:pickaxe:1:10.0 fireworks:pickaxe:1:0.0 fissure_bomb:none:0:0.0 " +
            "float_bomb:pickaxe:1:5.0 floodlight:pickaxe:1:5.0 floodlight_beam:none:0:-1.0 fluid_counter_valve:pickaxe:1:5.0 fluid_duct_box:pickaxe:1:5.0 " +
            "fluid_duct_exhaust:pickaxe:1:5.0 fluid_duct_gauge:pickaxe:1:5.0 fluid_duct_neo:pickaxe:1:5.0 fluid_duct_paintable:pickaxe:1:5.0 fluid_duct_paintable_block_exhaust:pickaxe:1:5.0 " +
            "fluid_pump:pickaxe:1:5.0 fluid_switch:pickaxe:1:5.0 fluid_valve:pickaxe:1:5.0 foam_layer:none:1:0.1 foundry_basin:pickaxe:1:5.0 " +
            "foundry_channel:pickaxe:1:5.0 foundry_mold:pickaxe:1:5.0 foundry_outlet:pickaxe:1:5.0 foundry_slagtap:pickaxe:1:5.0 foundry_tank:pickaxe:1:5.0 " +
            "fraction_spacer:pickaxe:1:5.0 frozen_dirt:none:0:0.5 frozen_grass:none:0:0.5 frozen_log:axe:0:0.5 frozen_planks:axe:0:0.5 " +
            "furnace_combination:pickaxe:1:5.0 furnace_iron:pickaxe:1:5.0 furnace_steel:pickaxe:1:5.0 fusion_boiler:pickaxe:1:5.0 fusion_breeder:pickaxe:1:5.0 " +
            "fusion_collector:pickaxe:1:5.0 fusion_component_blanket:pickaxe:1:5.0 fusion_component_bscco:pickaxe:1:5.0 fusion_component_bscco_welded:pickaxe:1:5.0 fusion_component_motor:pickaxe:1:5.0 " +
            "fusion_coupler:pickaxe:1:5.0 fusion_klystron:pickaxe:1:5.0 fusion_klystron_creative:pickaxe:1:5.0 fusion_mhdt:pickaxe:1:5.0 fusion_plasma_forge:pickaxe:1:5.0 " +
            "fusion_torus:pickaxe:1:5.0 gas_asbestos:none:0:0.0 gas_coal:none:0:0.0 gas_explosive:none:0:0.0 gas_flammable:none:0:0.0 " +
            "gas_meltdown:none:0:0.0 gas_monoxide:none:0:0.0 gas_radon:none:0:0.0 gas_radon_dense:none:0:0.0 gas_radon_tomb:none:0:0.0 " +
            "geiger:pickaxe:1:15.0 geysir_chlorine:pickaxe:1:5.0 geysir_nether:pickaxe:1:2.0 glass_ash:none:0:3.0 glass_boron:none:0:0.3 " +
            "glass_lead:none:0:0.3 glass_polarized:none:0:0.3 glass_polonium:none:0:0.3 glass_quartz:none:0:1.0 glass_trinitite:none:0:0.3 " +
            "glass_uranium:none:0:0.3 glyphid_base:none:0:0.5 glyphid_spawner:none:0:0.5 gneiss_brick:pickaxe:1:1.5 gneiss_chiseled:pickaxe:1:1.5 " +
            "gneiss_tile:pickaxe:1:1.5 gravel_diamond:none:0:0.6 gravel_obsidian:pickaxe:1:5.0 heater_electric:pickaxe:1:5.0 heater_firebox:pickaxe:1:5.0 " +
            "heater_heatex:pickaxe:1:5.0 heater_oilburner:pickaxe:1:5.0 heater_oven:pickaxe:1:5.0 hev_battery:pickaxe:1:0.5 icf:pickaxe:1:5.0 " +
            "icf_block:pickaxe:1:5.0 icf_component_scaffold:pickaxe:1:5.0 icf_component_structure:pickaxe:1:5.0 icf_component_structure_bolted:pickaxe:1:5.0 icf_component_vessel:pickaxe:1:5.0 " +
            "icf_component_vessel_welded:pickaxe:1:5.0 icf_controller:pickaxe:1:5.0 icf_laser_capacitor:pickaxe:1:5.0 icf_laser_casing:pickaxe:1:5.0 icf_laser_cell:pickaxe:1:5.0 " +
            "icf_laser_emitter:pickaxe:1:5.0 icf_laser_port:pickaxe:1:5.0 icf_laser_turbo:pickaxe:1:5.0 impact_dirt:none:0:0.5 ladder_copper:none:0:0.25 " +
            "ladder_gold:none:0:0.25 ladder_steel:none:0:0.25 ladder_sturdy:none:0:0.25 ladder_titanium:none:0:0.25 lamp_demon:pickaxe:1:3.0 " +
            "lamp_tritium_blue_off:none:0:3.0 lamp_tritium_blue_on:none:0:3.0 lamp_tritium_green_off:none:0:3.0 lamp_tritium_green_on:none:0:3.0 lantern:pickaxe:1:3.0 " +
            "lantern_behemoth:pickaxe:1:3.0 large_vehicle_door:pickaxe:1:10.0 launch_pad:pickaxe:1:5.0 launch_pad_large:pickaxe:1:5.0 launch_pad_rusted:pickaxe:1:5.0 " +
            "launch_table:pickaxe:1:5.0 leaves_layer:none:0:0.1 lightstone:pickaxe:1:2.0 lightstone_bricks_stairs:pickaxe:1:2.0 lightstone_tile_stairs:pickaxe:1:2.0 " +
            "lox_barrel:pickaxe:1:0.5 machine_ammo_press:pickaxe:1:5.0 machine_annihilator:pickaxe:1:5.0 machine_arc_furnace:pickaxe:1:5.0 machine_arc_welder:pickaxe:1:5.0 " +
            "machine_armor_table:pickaxe:1:5.0 machine_ashpit:pickaxe:1:5.0 machine_assembly_factory:pickaxe:1:5.0 machine_assembly_machine:pickaxe:1:5.0 machine_autocrafter:pickaxe:1:10.0 " +
            "machine_autosaw:pickaxe:1:5.0 machine_bat9000:pickaxe:1:5.0 machine_battery:pickaxe:1:5.0 machine_battery_potato:pickaxe:1:5.0 machine_battery_redd:pickaxe:1:5.0 " +
            "machine_battery_socket:pickaxe:1:5.0 machine_bigasstank:pickaxe:1:5.0 machine_blast_furnace:pickaxe:1:5.0 machine_boiler:pickaxe:1:5.0 machine_boiler_off:pickaxe:1:5.0 " +
            "machine_catalytic_cracker:pickaxe:1:5.0 machine_catalytic_reformer:pickaxe:1:5.0 machine_centrifuge:pickaxe:1:5.0 machine_chemical_factory:pickaxe:1:5.0 machine_chemical_plant:pickaxe:1:5.0 " +
            "machine_chungus:pickaxe:1:5.0 machine_coker:pickaxe:1:5.0 machine_combustion_engine:pickaxe:1:5.0 machine_compressor:pickaxe:1:10.0 machine_compressor_compact:pickaxe:1:10.0 " +
            "machine_condenser:pickaxe:1:5.0 machine_condenser_powered:pickaxe:1:5.0 machine_controller:pickaxe:1:5.0 machine_conveyor_press:pickaxe:1:5.0 machine_crucible:pickaxe:1:5.0 " +
            "machine_crystallizer:pickaxe:1:5.0 machine_cyclotron:pickaxe:1:5.0 machine_detector:pickaxe:1:5.0 machine_deuterium_extractor:pickaxe:1:5.0 machine_deuterium_tower:pickaxe:1:10.0 " +
            "machine_diesel:pickaxe:1:5.0 machine_dineutronium_battery:pickaxe:1:5.0 machine_drain:pickaxe:1:5.0 machine_electric_furnace_off:pickaxe:1:5.0 machine_electric_furnace_on:pickaxe:1:5.0 " +
            "machine_electrolyser:pickaxe:1:10.0 machine_epress:pickaxe:1:5.0 machine_excavator:pickaxe:1:5.0 machine_exposure_chamber:pickaxe:1:5.0 machine_fel:pickaxe:1:5.0 " +
            "machine_fensu:pickaxe:1:5.0 machine_flare:pickaxe:1:5.0 machine_fluidtank:pickaxe:1:5.0 machine_forcefield:pickaxe:1:5.0 machine_fracking_tower:pickaxe:1:5.0 " +
            "machine_fraction_tower:pickaxe:1:5.0 machine_funnel:pickaxe:1:10.0 machine_furnace_brick_off:pickaxe:1:5.0 machine_gascent:pickaxe:1:5.0 machine_hephaestus:pickaxe:1:10.0 " +
            "machine_hydrotreater:pickaxe:1:5.0 machine_icf_press:pickaxe:1:5.0 machine_industrial_boiler:pickaxe:1:5.0 machine_industrial_generator:pickaxe:1:5.0 machine_industrial_turbine:pickaxe:1:5.0 " +
            "machine_intake:pickaxe:1:10.0 machine_keyforge:pickaxe:1:5.0 machine_large_turbine:pickaxe:1:5.0 machine_liquefactor:pickaxe:1:10.0 machine_lpw2:pickaxe:1:5.0 " +
            "machine_microwave:pickaxe:1:5.0 machine_mining_laser:pickaxe:1:5.0 machine_missile_assembly:pickaxe:1:5.0 machine_mixer:pickaxe:1:5.0 machine_orbus:pickaxe:1:5.0 " +
            "machine_ore_slopper:pickaxe:1:5.0 machine_precass:pickaxe:1:5.0 machine_press:pickaxe:1:5.0 machine_puf6_tank:pickaxe:1:5.0 machine_pumpjack:pickaxe:1:5.0 " +
            "machine_purex:pickaxe:1:5.0 machine_pyrooven:pickaxe:1:5.0 machine_radar:pickaxe:1:5.0 machine_radar_large:pickaxe:1:5.0 machine_radgen:pickaxe:1:5.0 " +
            "machine_radiolysis:pickaxe:1:10.0 machine_reactor_breeding:pickaxe:1:5.0 machine_refinery:pickaxe:1:5.0 machine_rotary_furnace:pickaxe:1:5.0 machine_rtg_grey:pickaxe:1:5.0 " +
            "machine_satlink:pickaxe:1:5.0 machine_satlinker:pickaxe:1:5.0 machine_sawmill:pickaxe:1:5.0 machine_shredder:pickaxe:1:5.0 machine_silex:pickaxe:1:5.0 " +
            "machine_siren:pickaxe:1:5.0 machine_solar_boiler:pickaxe:1:5.0 machine_soldering_station:pickaxe:1:5.0 machine_solidifier:pickaxe:1:10.0 machine_steam_engine:pickaxe:1:5.0 " +
            "machine_stirling:pickaxe:1:5.0 machine_stirling_creative:pickaxe:1:5.0 machine_stirling_steel:pickaxe:1:5.0 machine_storage_drum:pickaxe:1:5.0 machine_strand_caster:pickaxe:1:5.0 " +
            "machine_teleporter:pickaxe:1:5.0 machine_thresher:pickaxe:1:5.0 machine_tower_large:pickaxe:1:5.0 machine_tower_small:pickaxe:1:5.0 machine_transformer:pickaxe:1:5.0 " +
            "machine_turbine:pickaxe:1:5.0 machine_turbinegas:pickaxe:1:5.0 machine_turbofan:pickaxe:1:5.0 machine_uf6_tank:pickaxe:1:5.0 machine_vacuum_distill:pickaxe:1:5.0 " +
            "machine_waste_drum:pickaxe:1:5.0 machine_weapon_table:pickaxe:1:5.0 machine_well:pickaxe:1:5.0 machine_wood_burner:pickaxe:1:5.0 mass_storage:pickaxe:1:5.0 " +
            "meteor_battery:pickaxe:1:15.0 meteor_brick:pickaxe:1:15.0 meteor_brick_cracked:pickaxe:1:15.0 meteor_brick_mossy:pickaxe:1:15.0 meteor_pillar:pickaxe:1:15.0 " +
            "meteor_polished:pickaxe:1:15.0 mine_ap:pickaxe:1:1.0 mine_fat:pickaxe:1:1.0 mine_he:pickaxe:1:1.0 mine_naval:pickaxe:1:1.0 " +
            "mine_shrap:pickaxe:1:1.0 moon_turf:none:0:0.5 mud_block:none:0:100.0 mush:axe:0:0.0 mush_block:axe:0:0.2 " +
            "mush_block_stem:axe:0:0.2 nuke_boy:pickaxe:1:5.0 nuke_custom:pickaxe:1:5.0 nuke_fleija:pickaxe:1:5.0 nuke_fstbmb:pickaxe:1:5.0 " +
            "nuke_gadget:pickaxe:1:5.0 nuke_man:pickaxe:1:5.0 nuke_mike:pickaxe:1:5.0 nuke_n2:pickaxe:1:5.0 nuke_prototype:pickaxe:1:5.0 " +
            "nuke_solinium:pickaxe:1:5.0 nuke_tsar:pickaxe:1:5.0 oil_pipe:pickaxe:1:5.0 oil_spill:none:0:0.1 ore_alexandrite:pickaxe:1:-1.0 " +
            "ore_aluminium:pickaxe:1:5.0 ore_asbestos:pickaxe:1:5.0 ore_australium:pickaxe:1:5.0 ore_basalt:pickaxe:1:5.0 ore_bedrock:pickaxe:1:-1.0 " +
            "ore_bedrock_coltan:pickaxe:1:-1.0 ore_bedrock_oil:pickaxe:1:-1.0 ore_beryllium:pickaxe:1:5.0 ore_cinnebar:pickaxe:1:5.0 ore_cobalt:pickaxe:1:5.0 " +
            "ore_coltan:pickaxe:1:15.0 ore_depth_borax:pickaxe:1:-1.0 ore_depth_cinnebar:pickaxe:1:-1.0 ore_depth_nether_neodymium:pickaxe:1:-1.0 ore_depth_zirconium:pickaxe:1:-1.0 " +
            "ore_fluorite:pickaxe:1:5.0 ore_gneiss_asbestos:pickaxe:1:1.5 ore_gneiss_copper:pickaxe:1:1.5 ore_gneiss_gas:pickaxe:1:1.5 ore_gneiss_gold:pickaxe:1:1.5 " +
            "ore_gneiss_iron:pickaxe:1:1.5 ore_gneiss_lithium:pickaxe:1:1.5 ore_gneiss_rare:pickaxe:1:1.5 ore_gneiss_schrabidium:pickaxe:1:1.5 ore_gneiss_uranium:pickaxe:1:1.5 " +
            "ore_gneiss_uranium_scorched:pickaxe:1:1.5 ore_lead:pickaxe:1:5.0 ore_lignite:pickaxe:1:5.0 ore_meteor_aluminium:pickaxe:1:5.0 ore_meteor_cobalt:pickaxe:1:5.0 " +
            "ore_meteor_copper:pickaxe:1:5.0 ore_meteor_iron:pickaxe:1:5.0 ore_meteor_rareearth:pickaxe:1:5.0 ore_nether_coal:pickaxe:1:0.4 ore_nether_cobalt:pickaxe:1:0.4 " +
            "ore_nether_fire:pickaxe:1:0.4 ore_nether_plutonium:pickaxe:1:0.4 ore_nether_schrabidium:pickaxe:1:15.0 ore_nether_smoldering:pickaxe:1:0.4 ore_nether_sulfur:pickaxe:1:0.4 " +
            "ore_nether_tungsten:pickaxe:1:0.4 ore_nether_uranium:pickaxe:1:0.4 ore_nether_uranium_scorched:pickaxe:1:0.4 ore_niter:pickaxe:1:5.0 ore_oil:pickaxe:1:5.0 " +
            "ore_oil_empty:pickaxe:1:5.0 ore_oil_sand:none:0:0.5 ore_rare:pickaxe:1:5.0 ore_schrabidium:pickaxe:1:15.0 ore_sellafield_diamond:pickaxe:1:5.0 " +
            "ore_sellafield_emerald:pickaxe:1:5.0 ore_sellafield_radgem:pickaxe:1:5.0 ore_sellafield_schrabidium:pickaxe:1:5.0 ore_sellafield_uranium_scorched:pickaxe:1:5.0 ore_sulfur:pickaxe:1:5.0 " +
            "ore_tektite_osmiridium:none:0:0.5 ore_thorium:pickaxe:1:5.0 ore_tikite:pickaxe:1:5.0 ore_titanium:pickaxe:1:5.0 ore_tungsten:pickaxe:1:5.0 " +
            "ore_uranium:pickaxe:1:5.0 ore_uranium_scorched:pickaxe:1:5.0 ore_volcano:pickaxe:1:-1.0 pa_beamline:pickaxe:1:5.0 pa_detector:pickaxe:1:5.0 " +
            "pa_dipole:pickaxe:1:5.0 pa_quadrupole:pickaxe:1:5.0 pa_rfc:pickaxe:1:5.0 pa_source:pickaxe:1:5.0 part_emitter:pickaxe:1:5.0 " +
            "pedestal:pickaxe:1:2.0 pile_block:pickaxe:1:15.0 pile_brick:pickaxe:1:5.0 pile_device:pickaxe:1:5.0 pink_barrel:pickaxe:1:0.5 " +
            "pipe_anchor:pickaxe:1:5.0 pipe_anchor_pneumatic:pickaxe:1:5.0 plant_dead_bigflower:axe:0:0.0 plant_flower_cd0:axe:0:0.0 plant_flower_cd1:axe:0:0.0 " +
            "plant_flower_foxglove:axe:0:0.0 plant_flower_nightshade:axe:0:0.0 plant_flower_tobacco:axe:0:0.0 plant_flower_weed:axe:0:0.0 plant_reeds:axe:0:0.0 " +
            "plant_tall_cd2:axe:0:0.0 plant_tall_cd3:axe:0:0.0 plant_tall_cd4:axe:0:0.0 plant_tall_weed:axe:0:0.0 platemetal:pickaxe:1:5.0 " +
            "plushie:none:0:0.0 pneumatic_storage_access:pickaxe:1:5.0 pneumatic_storage_clutter:pickaxe:1:5.0 pneumatic_storage_exporter:pickaxe:1:5.0 pneumatic_storage_importer:pickaxe:1:5.0 " +
            "pneumatic_storage_mono:pickaxe:1:5.0 pneumatic_tube:pickaxe:1:2.0 pneumatic_tube_paintable:pickaxe:1:5.0 pole_satellite_receiver:pickaxe:1:5.0 pole_top:pickaxe:1:5.0 " +
            "press_preheater:pickaxe:1:5.0 pribris:pickaxe:1:50.0 pribris_burning:pickaxe:1:50.0 pribris_digamma:pickaxe:1:50.0 pribris_radiating:pickaxe:1:50.0 " +
            "pump_electric:pickaxe:1:5.0 pump_steam:pickaxe:1:5.0 pwr_block:pickaxe:1:15.0 pwr_casing:pickaxe:1:5.0 pwr_channel:pickaxe:1:5.0 " +
            "pwr_control:pickaxe:1:5.0 pwr_controller:pickaxe:1:5.0 pwr_fuel:pickaxe:1:5.0 pwr_heatex:pickaxe:1:5.0 pwr_heatsink:pickaxe:1:5.0 " +
            "pwr_neutron_source:pickaxe:1:5.0 pwr_port:pickaxe:1:5.0 pwr_reflector:pickaxe:1:5.0 qe_containment:pickaxe:1:10.0 qe_sliding_door:pickaxe:1:10.0 " +
            "rad_absorber:pickaxe:1:5.0 rad_lava_block:none:0:100.0 radar_screen:pickaxe:1:5.0 radio_autocal:pickaxe:1:3.0 radio_telex:axe:0:3.0 " +
            "radio_torch_controller:none:0:0.1 radio_torch_counter:none:0:0.1 radio_torch_logic:none:0:0.1 radio_torch_reader:none:0:0.1 radio_torch_receiver:none:0:0.1 radio_torch_relay:none:0:0.1 " +
            "radio_torch_sender:none:0:0.1 radiobox:pickaxe:1:5.0 radiorec:pickaxe:1:5.0 rail_booster:pickaxe:0:5.0 rail_dummy:pickaxe:1:5.0 " +
            "rail_highspeed:pickaxe:0:5.0 rail_large_buffer:pickaxe:1:5.0 rail_large_curve:pickaxe:1:5.0 rail_large_curve_7:pickaxe:1:5.0 rail_large_curve_9:pickaxe:1:5.0 " +
            "rail_large_ramp:pickaxe:1:5.0 rail_large_straight:pickaxe:1:5.0 rail_large_straight_short:pickaxe:1:5.0 rail_large_switch:pickaxe:1:5.0 rail_large_switch_flipped:pickaxe:1:5.0 " +
            "rail_narrow:pickaxe:0:5.0 rail_narrow_curve:pickaxe:1:5.0 rail_narrow_dummy:pickaxe:1:5.0 rail_narrow_straight:pickaxe:1:5.0 rail_wood:axe:0:5.0 " +
            "rbmk_absorber:pickaxe:1:3.0 rbmk_autoloader:pickaxe:1:50.0 rbmk_blank:pickaxe:1:3.0 rbmk_boiler:pickaxe:1:3.0 rbmk_console:pickaxe:1:3.0 " +
            "rbmk_control:pickaxe:1:3.0 rbmk_control_auto:pickaxe:1:3.0 rbmk_control_mod:pickaxe:1:3.0 rbmk_control_reasim:pickaxe:1:3.0 rbmk_control_reasim_auto:pickaxe:1:3.0 " +
            "rbmk_cooler:pickaxe:1:3.0 rbmk_crane_console:pickaxe:1:3.0 rbmk_display:pickaxe:1:3.0 rbmk_display_blank:pickaxe:1:3.0 rbmk_gauge:pickaxe:1:3.0 " +
            "rbmk_graph:pickaxe:1:3.0 rbmk_heater:pickaxe:1:3.0 rbmk_indicator:pickaxe:1:3.0 rbmk_key_pad:pickaxe:1:3.0 rbmk_lever:pickaxe:1:3.0 " +
            "rbmk_loader:pickaxe:1:50.0 rbmk_moderator:pickaxe:1:3.0 rbmk_numitron:pickaxe:1:3.0 rbmk_outgasser:pickaxe:1:3.0 rbmk_reflector:pickaxe:1:3.0 " +
            "rbmk_rod:pickaxe:1:3.0 rbmk_rod_mod:pickaxe:1:3.0 rbmk_rod_reasim:pickaxe:1:3.0 rbmk_rod_reasim_mod:pickaxe:1:3.0 rbmk_steam_inlet:pickaxe:1:50.0 " +
            "rbmk_steam_outlet:pickaxe:1:50.0 rbmk_storage:pickaxe:1:3.0 rbmk_terminal:pickaxe:1:3.0 reactor_research:pickaxe:1:5.0 reactor_zirnox:pickaxe:1:5.0 " +
            "rebar:pickaxe:1:15.0 red_barrel:pickaxe:1:0.5 red_cable:pickaxe:1:5.0 red_cable_box:pickaxe:1:5.0 red_cable_classic:pickaxe:1:5.0 " +
            "red_cable_gauge:pickaxe:1:5.0 red_cable_paintable:pickaxe:1:5.0 red_connector:pickaxe:1:5.0 red_connector_super:pickaxe:1:5.0 red_pylon:pickaxe:1:5.0 " +
            "red_pylon_large:pickaxe:1:5.0 red_pylon_medium_steel:pickaxe:1:5.0 red_pylon_medium_steel_transformer:pickaxe:1:5.0 red_pylon_medium_wood:axe:0:5.0 red_pylon_medium_wood_transformer:axe:0:5.0 " +
            "red_pylon_steel:pickaxe:1:5.0 red_wire_coated:pickaxe:1:5.0 refueler:pickaxe:1:5.0 reinforced_brick:pickaxe:1:15.0 reinforced_brick_stairs:pickaxe:1:15.0 " +
            "reinforced_ducrete:pickaxe:1:20.0 reinforced_glass:pickaxe:1:2.0 reinforced_glass_pane:pickaxe:1:2.0 reinforced_laminate:pickaxe:1:15.0 reinforced_laminate_pane:pickaxe:1:15.0 " +
            "reinforced_lamp_off:pickaxe:1:15.0 reinforced_lamp_on:pickaxe:1:15.0 reinforced_light:pickaxe:1:15.0 reinforced_sand:pickaxe:1:15.0 reinforced_stone:pickaxe:1:15.0 " +
            "reinforced_stone_stairs:pickaxe:1:15.0 round_airlock_door:pickaxe:1:10.0 safe:pickaxe:1:7.5 sand_boron:none:0:0.5 sand_boron_layer:none:0:0.1 " +
            "sand_dirty:none:0:0.5 sand_dirty_red:none:0:0.5 sand_lead:none:0:0.5 sand_polonium:none:0:0.5 sand_quartz:none:0:0.5 " +
            "sand_uranium:none:0:0.5 sandbags:none:0:5.0 sat_dock:pickaxe:1:5.0 schrabidic_block:none:0:100.0 seal_controller:pickaxe:1:10.0 " +
            "seal_frame:pickaxe:1:10.0 seal_hatch:pickaxe:1:Infinity secure_access_door:pickaxe:1:20.0 sellafield:pickaxe:1:5.0 sellafield_bedrock:pickaxe:1:-1.0 " +
            "sellafield_slaked:pickaxe:1:5.0 semtex:none:0:0.0 silo_hatch:pickaxe:1:10.0 silo_hatch_large:pickaxe:1:10.0 slag:pickaxe:1:5.0 " +
            "sliding_blast_door:pickaxe:1:10.0 sliding_seal_door:pickaxe:1:10.0 snowglobe:none:0:0.0 solar_mirror:pickaxe:1:5.0 soyuz_capsule:pickaxe:1:5.0 " +
            "soyuz_launcher:pickaxe:1:5.0 spikes:pickaxe:1:2.5 spotlight_beam:none:0:-1.0 spotlight_fluoro:pickaxe:1:0.5 spotlight_fluoro_off:pickaxe:1:0.5 " +
            "spotlight_halogen:pickaxe:1:0.5 spotlight_halogen_off:pickaxe:1:0.5 spotlight_incandescent:pickaxe:1:0.5 spotlight_incandescent_off:pickaxe:1:0.5 stalactite_asbestos:pickaxe:1:0.5 " +
            "stalactite_glyphid1:pickaxe:1:0.5 stalactite_glyphid2:pickaxe:1:0.5 stalactite_glyphid3:pickaxe:1:0.5 stalactite_ice:pickaxe:1:0.5 stalactite_snow:pickaxe:1:0.5 " +
            "stalactite_sulfur:pickaxe:1:0.5 stalagmite_asbestos:pickaxe:1:0.5 stalagmite_glyphid1:pickaxe:1:0.5 stalagmite_glyphid2:pickaxe:1:0.5 stalagmite_glyphid3:pickaxe:1:0.5 " +
            "stalagmite_ice:pickaxe:1:0.5 stalagmite_snow:pickaxe:1:0.5 stalagmite_sulfur:pickaxe:1:0.5 steel_beam:pickaxe:1:5.0 steel_corner:pickaxe:1:15.0 " +
            "steel_grate:pickaxe:1:2.0 steel_grate_wide:pickaxe:1:2.0 steel_poles:pickaxe:1:5.0 steel_roof:pickaxe:1:5.0 steel_scaffold:pickaxe:1:5.0 " +
            "steel_wall:pickaxe:1:5.0 stone_biome:pickaxe:1:5.0 stone_cracked:pickaxe:1:5.0 stone_depth:pickaxe:1:-1.0 stone_depth_nether:pickaxe:1:-1.0 " +
            "stone_gneiss:pickaxe:1:1.5 stone_porous:pickaxe:1:1.5 stone_resource_asbestos:pickaxe:1:5.0 stone_resource_bauxite:pickaxe:1:5.0 stone_resource_hematite:pickaxe:1:5.0 " +
            "stone_resource_limestone:pickaxe:1:5.0 stone_resource_malachite:pickaxe:1:5.0 stone_resource_sulfur:pickaxe:1:5.0 stones_double_slab:pickaxe:1:dynamic stones_slab:pickaxe:1:dynamic " +
            "struct_icf_core:pickaxe:1:5.0 struct_launcher:pickaxe:1:5.0 struct_launcher_core:pickaxe:1:5.0 struct_launcher_core_large:pickaxe:1:5.0 struct_scaffold:pickaxe:1:5.0 " +
            "struct_soyuz_core:pickaxe:1:5.0 struct_torus_core:pickaxe:1:5.0 struct_watz_core:pickaxe:1:5.0 substation:pickaxe:1:5.0 sulfuric_acid_block:none:0:100.0 " +
            "taint:pickaxe:1:15.0 taint_barrel:pickaxe:1:0.5 tape_recorder:pickaxe:1:5.0 tektite:none:0:0.5 teleanchor:pickaxe:1:5.0 " +
            "tesla:pickaxe:1:5.0 therm_endo:pickaxe:1:5.0 therm_exo:pickaxe:1:5.0 tile_lab:pickaxe:1:1.0 tile_lab_broken:pickaxe:1:1.0 " +
            "tile_lab_cracked:pickaxe:1:1.0 tnt_ntm:none:0:0.0 toxic_block:none:0:100.0 transition_seal:pickaxe:1:10.0 trapdoor_steel:pickaxe:1:3.0 " +
            "turret_arty:pickaxe:1:5.0 turret_chekhov:pickaxe:1:5.0 turret_friendly:pickaxe:1:5.0 turret_fritz:pickaxe:1:5.0 turret_himars:pickaxe:1:5.0 " +
            "turret_howard:pickaxe:1:5.0 turret_howard_damaged:pickaxe:1:5.0 turret_jeremy:pickaxe:1:5.0 turret_maxwell:pickaxe:1:5.0 turret_richard:pickaxe:1:5.0 " +
            "turret_sentry:pickaxe:1:5.0 turret_sentry_damaged:pickaxe:1:5.0 turret_tauon:pickaxe:1:5.0 vault_door:pickaxe:1:10.0 vending_machine:pickaxe:1:5.0 " +
            "vent_chlorine:pickaxe:1:5.0 vent_chlorine_seal:pickaxe:1:5.0 vent_cloud:pickaxe:1:5.0 vent_pink_cloud:pickaxe:1:5.0 vine_phosphor:none:0:0.5 " +
            "vinyl_tile:pickaxe:1:10.0 vitrified_barrel:pickaxe:1:0.5 volcanic_lava_block:none:0:100.0 volcano_core:pickaxe:1:-1.0 volcano_rad_core:pickaxe:1:-1.0 " +
            "waste_earth:none:0:0.6 waste_leaves:none:0:0.1 waste_log:axe:0:5.0 waste_mycelium:none:0:0.6 waste_planks:axe:0:0.5 " +
            "waste_trinitite:none:0:0.5 waste_trinitite_red:none:0:0.5 water_door:pickaxe:1:5.0 watz:pickaxe:1:5.0 watz_cooler:pickaxe:1:5.0 " +
            "watz_element:pickaxe:1:5.0 watz_end:pickaxe:1:5.0 watz_pump:pickaxe:1:5.0 wood_barrier:axe:0:5.0 wood_structure:axe:0:5.0 " +
            "yellow_barrel:pickaxe:1:0.5 zirnox_destroyed:pickaxe:1:100.0";

    // These modern machines have no 1.7.10 constructor. Keep their approved metal
    // tool and hardness contracts separate from the source material inventory.
    private static final String MODERN_CONTRACTS =
            "machine_black_hole_compressor:pickaxe:1:5.0:iron " +
            "dyson_launcher:pickaxe:1:10.0:iron dyson_receiver:pickaxe:1:10.0:iron dyson_converter_he:pickaxe:1:10.0:iron dyson_converter_tu:pickaxe:1:10.0:iron " +
            "euv_lithography:pickaxe:1:5.0:iron silicon_crystal_grower:pickaxe:1:5.0:iron wafer_dicer:pickaxe:1:5.0:iron wafer_saw:pickaxe:1:5.0:iron ultrapure_water_machine:pickaxe:1:5.0:iron";

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "allBlockHarvestTools", timeoutTicks = 1000)
    public static void allRegisteredBlockToolContractsMatchSourceMaterials(GameTestHelper helper) {
        Map<String, String[]> expected = new HashMap<>();
        for (String row : (SOURCE_CONTRACTS + " " + MODERN_CONTRACTS).split(" ")) {
            var parts = row.split(":");
            expected.put(parts[0], parts);
        }
        var errors = new ArrayList<String>();
        int blocks = 0, states = 0, toolCases = 0;
        List<Item> tools = List.of(Items.WOODEN_PICKAXE, Items.STONE_PICKAXE, Items.IRON_PICKAXE,
                Items.DIAMOND_PICKAXE, Items.NETHERITE_PICKAXE, Items.WOODEN_AXE, Items.IRON_AXE,
                Items.WOODEN_SHOVEL, Items.IRON_SHOVEL, Items.WOODEN_HOE, Items.AIR);
        for (var id : new TreeSet<>(BuiltInRegistries.BLOCK.keySet())) {
            if (!id.getNamespace().equals(HbmNtm.MOD_ID)) continue;
            String[] contract = expected.remove(id.getPath());
            if (contract == null) { errors.add("No source oracle for registered block " + id); continue; }
            var block = BuiltInRegistries.BLOCK.get(id);
            boolean requires = contract[2].equals("1");
            boolean needsIron = contract.length == 5 && contract[4].equals("iron");
            for (var state : block.getStateDefinition().getPossibleStates()) {
                if (!contract[3].equals("dynamic")) {
                    float sourceHardness = Float.parseFloat(contract[3]);
                    float hardness = com.hbm.ntm.util.HbmBlockStateUtil.destroySpeed(state, helper.getLevel(), helper.absolutePos(new net.minecraft.core.BlockPos(3, 4, 3)));
                    if (hardness != sourceHardness) addError(errors, state + " source hardness=" + sourceHardness + " actual=" + hardness);
                } else {
                    float[] materials = switch (id.getPath()) {
                        case "concrete_slab", "concrete_double_slab" -> new float[] {15, 15, 15, 20, 20, 15};
                        case "concrete_brick_slab", "concrete_brick_double_slab" -> new float[] {15, 15, 15, 15, 15};
                        case "brick_slab", "brick_double_slab" -> new float[] {15, 15, 15, 5, 15, 5, 5};
                        case "stones_slab", "stones_double_slab" -> new float[] {2, 2};
                        default -> throw new IllegalStateException("Unknown source slab " + id);
                    };
                    int variant = state.getValue(com.hbm.ntm.block.LegacyMultiSlabBlock.VARIANT);
                    float actual = com.hbm.ntm.util.HbmBlockStateUtil.destroySpeed(state, helper.getLevel(), helper.absolutePos(new net.minecraft.core.BlockPos(3, 4, 3)));
                    // Source BlockMultiSlab normalizes its full metadata domain with (meta & 7) % materialCount.
                    float sourceHardness = materials[(variant & 7) % materials.length];
                    if (actual != sourceHardness) addError(errors, state + " source material hardness=" + sourceHardness + " actual=" + actual);
                }
                if (state.requiresCorrectToolForDrops() != requires)
                    addError(errors, state + " requires_correct_tool expected=" + requires);
                boolean pick = contract[1].equals("pickaxe"), axe = contract[1].equals("axe");
                if (state.is(BlockTags.MINEABLE_WITH_PICKAXE) != pick || state.is(BlockTags.MINEABLE_WITH_AXE) != axe
                        || state.is(BlockTags.MINEABLE_WITH_SHOVEL) || state.is(BlockTags.MINEABLE_WITH_HOE))
                    addError(errors, state + " effective tool expected=" + contract[1]);
                if (state.is(BlockTags.NEEDS_STONE_TOOL) || state.is(BlockTags.NEEDS_IRON_TOOL) != needsIron || state.is(BlockTags.NEEDS_DIAMOND_TOOL))
                    addError(errors, state + " expected iron tool requirement=" + needsIron);
                for (Item tool : tools) {
                    var stack = new ItemStack(tool);
                    boolean toolPick = tools.indexOf(tool) < 5;
                    boolean toolAxe = tool == Items.WOODEN_AXE || tool == Items.IRON_AXE;
                    boolean effective = toolPick && pick || toolAxe && axe;
                    boolean tierSufficient = !needsIron || tool == Items.IRON_PICKAXE || tool == Items.DIAMOND_PICKAXE
                            || tool == Items.NETHERITE_PICKAXE;
                    boolean correct = !requires || effective && tierSufficient;
                    boolean actualCorrect = !state.requiresCorrectToolForDrops() || stack.isCorrectToolForDrops(state);
                    if (actualCorrect != correct) addError(errors, state + " tool=" + tool + " expected harvest gate=" + correct);
                    float speed = !effective ? 1 : tool == Items.STONE_PICKAXE ? 4
                            : tool == Items.IRON_PICKAXE || tool == Items.IRON_AXE ? 6
                            : tool == Items.DIAMOND_PICKAXE ? 8 : tool == Items.NETHERITE_PICKAXE ? 9 : 2;
                    if (stack.getDestroySpeed(state) != speed) addError(errors, state + " tool=" + tool + " expected speed=" + speed
                            + " actual=" + stack.getDestroySpeed(state));
                    toolCases++;
                }
                states++;
            }
            blocks++;
        }
        if (!expected.isEmpty()) errors.add("Source oracle no longer registered: " + expected.keySet());
        HbmNtm.LOGGER.info("ALL_BLOCK_HARVEST_TOOLS blocks={} states={} tool_cases={} errors={}", blocks, states, toolCases, errors);
        helper.assertTrue(errors.isEmpty(), "All registered source tool contracts: " + errors);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "allBlockAutosawMaterials", timeoutTicks = 300)
    public static void autosawBladeUsesSourceMaterialsAndOnlyIgnoresSourceWillows(GameTestHelper helper) {
        var level = helper.getLevel();
        var sawPos = helper.absolutePos(new net.minecraft.core.BlockPos(190000, 200, 190000));
        var target = sawPos.offset(0, 1, -9);
        level.getChunkAt(sawPos); level.getChunkAt(target);
        level.setBlock(sawPos, com.hbm.ntm.registry.ModBlocks.MACHINE_AUTOSAW.get().defaultBlockState(), 2);
        var saw = (com.hbm.ntm.blockentity.AutosawBlockEntity) level.getBlockEntity(sawPos);
        var cases = new java.util.LinkedHashMap<net.minecraft.world.level.block.state.BlockState, String>();
        for (String name : List.of("frozen_log", "frozen_planks", "waste_log", "waste_planks", "wood_barrier", "wood_structure"))
            cases.put(com.hbm.ntm.registry.ModBlocks.legacyBlock(name).get().defaultBlockState(), "wood");
        for (String name : List.of("waste_leaves", "leaves_layer", "mush", "mush_block", "mush_block_stem", "plant_dead_bigflower",
                "plant_flower_cd0", "plant_flower_cd1", "plant_flower_foxglove", "plant_flower_nightshade", "plant_flower_tobacco",
                "plant_flower_weed", "plant_reeds", "plant_tall_cd2", "plant_tall_cd3", "plant_tall_cd4", "plant_tall_weed"))
            cases.put(com.hbm.ntm.registry.ModBlocks.legacyBlock(name).get().defaultBlockState(), "cut");
        for (var block : List.of(net.minecraft.world.level.block.Blocks.OAK_LOG, net.minecraft.world.level.block.Blocks.OAK_PLANKS,
                net.minecraft.world.level.block.Blocks.CRAFTING_TABLE)) cases.put(block.defaultBlockState(), "wood");
        cases.put(net.minecraft.world.level.block.Blocks.OAK_SAPLING.defaultBlockState(), "ignore");
        for (var block : List.of(net.minecraft.world.level.block.Blocks.DANDELION,
                net.minecraft.world.level.block.Blocks.OAK_LEAVES)) cases.put(block.defaultBlockState(), "cut");
        for (var block : List.of(net.minecraft.world.level.block.Blocks.GLASS, net.minecraft.world.level.block.Blocks.VINE,
                net.minecraft.world.level.block.Blocks.CACTUS)) cases.put(block.defaultBlockState(), "ignore");
        for (String name : List.of("plant_tall_cd2", "plant_tall_cd3")) cases.put(com.hbm.ntm.registry.ModBlocks.legacyBlock(name)
                .get().defaultBlockState().setValue(net.minecraft.world.level.block.DoublePlantBlock.HALF,
                        net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), "ignore");
        try {
            for (var entry : cases.entrySet()) {
                var input = entry.getKey();
                level.setBlock(target.below(), net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState(), 2);
                if (input.getBlock() instanceof com.hbm.ntm.block.LegacyTallPlantBlock
                        && input.getValue(net.minecraft.world.level.block.DoublePlantBlock.HALF)
                        == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER) {
                    level.setBlock(target.below(2), net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState(), 2);
                    com.hbm.ntm.block.LegacyTallPlantBlock.placePair(level, target.below(), input.getBlock());
                } else if (input.getBlock() instanceof com.hbm.ntm.block.LegacyTallPlantBlock) {
                    com.hbm.ntm.block.LegacyTallPlantBlock.placePair(level, target, input.getBlock());
                }
                level.setBlock(target, input, 2);
                if (entry.getValue().equals("wood")) level.setBlock(target.above(),
                        com.hbm.ntm.registry.ModBlocks.WASTE_LEAVES.get().defaultBlockState(), 2);
                var nbt = saw.saveWithoutMetadata();
                nbt.putBoolean("isOn", true); nbt.putBoolean("isSuspended", false);
                nbt.putFloat("yaw", 0); nbt.putFloat("pitch", 55); nbt.putInt("state", 1);
                saw.load(nbt); saw.getTank().setFill(100);
                com.hbm.ntm.blockentity.AutosawBlockEntity.serverTick(level, sawPos, saw.getBlockState(), saw);
                var result = level.getBlockState(target);
                helper.assertTrue(entry.getValue().equals("wood") ? result.isAir()
                        : entry.getValue().equals("cut") ? result.isAir() : result.equals(input),
                        "Actual blade source material " + input + " expected=" + entry.getValue() + " actual=" + result);
                if (entry.getValue().equals("wood")) helper.assertTrue(level.getBlockState(target.above()).isAir(),
                        "source leaf material participates in actual felling traversal");
                com.hbm.ntm.multiblock.MultiblockHelper.withClearing(level, target, () -> {
                    for (int y = -2; y <= 2; y++) level.removeBlock(target.offset(0, y, 0), false);
                });
                for (var item : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        new net.minecraft.world.phys.AABB(target).inflate(3))) item.discard();
                saw.getDrops();
            }
        } finally {
            saw.getTank().setFill(0);
            level.removeBlock(sawPos, false);
        }
        HbmNtm.LOGGER.info("ALL_BLOCK_AUTOSAW_MATERIALS actual_blade_cases={}", cases.size());
        helper.succeed();
    }

    private static void addError(List<String> errors, String message) {
        if (errors.size() < 150) errors.add(message);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "allBlockSpecialToolSpeed", timeoutTicks = 200)
    public static void sourceLeavesShearsUseLegacySpeedAndWoodDummiesUseCoreProgress(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new net.minecraft.core.BlockPos(3, 5, 3));
        var player = new net.minecraftforge.common.util.FakePlayer(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "SourceShears"));
        player.setPos(net.minecraft.world.phys.Vec3.atCenterOf(pos).add(3, 0, 3));
        player.setOnGround(true);
        var shears = new ItemStack(Items.SHEARS);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, shears);
        for (String name : List.of("waste_leaves", "leaves_layer")) {
            var block = com.hbm.ntm.registry.ModBlocks.legacyBlock(name).get();
            for (var state : block.getStateDefinition().getPossibleStates()) {
                helper.assertTrue(!state.is(BlockTags.LEAVES), "Speed repair must not expand the vanilla leaves tag");
                helper.assertTrue(com.hbm.ntm.item.LegacyShearsMiningSpeed.isSourceLeaves(state), "existing audited source leaf material");
                helper.assertTrue(player.getDigSpeed(state, pos) == 15.0F, "source raw shears speed15: " + state);
                shears.enchant(net.minecraft.world.item.enchantment.Enchantments.BLOCK_EFFICIENCY, 3);
                helper.assertTrue(player.getDigSpeed(state, pos) == 25.0F, "raw>1 source efficiency3 adds10");
                player.setOnGround(false);
                helper.assertTrue(player.getDigSpeed(state, pos) == 5.0F, "efficiency preserved under vanilla airborne /5");
                player.setOnGround(true);
                player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DIG_SPEED, 100, 0));
                helper.assertTrue(Math.abs(player.getDigSpeed(state, pos) - 30.0F) < 0.0001F, "source shears keeps haste multiplier");
                player.removeAllEffects();
                shears.removeTagKey("Enchantments");
            }
        }
        for (String name : List.of("block_insulator", "block_fiberglass", "block_asbestos", "deco_asbestos", "plushie", "snowglobe")) {
            var state = com.hbm.ntm.registry.ModBlocks.legacyBlock(name).get().defaultBlockState();
            helper.assertTrue(player.getDigSpeed(state, pos) == 1.0F, "cloth/glass is not vanilla wool identity: " + name);
        }
        helper.assertTrue(shears.getDamageValue() == 0 && !shears.isEnchanted(), "speed query never consumes or mutates shears");
        for (Item item : List.of(com.hbm.ntm.registry.ModItems.ELEC_AXE.get(), com.hbm.ntm.registry.ModItems.CHAINSAW.get())) {
            var abilityStack = new ItemStack(item);
            if (item instanceof com.hbm.ntm.item.HbmPoweredAbilityToolItem powered) powered.setCharge(abilityStack, 500000);
            if (item instanceof com.hbm.ntm.item.HbmFueledAbilityToolItem fueled) fueled.setFill(abilityStack, 5000);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, abilityStack);
            for (var state : List.of(com.hbm.ntm.registry.ModBlocks.WASTE_LEAVES.get().defaultBlockState(),
                    com.hbm.ntm.registry.ModBlocks.LEAVES_LAYER.get().defaultBlockState(),
                    com.hbm.ntm.registry.ModBlocks.legacyBlock("block_insulator").get().defaultBlockState(),
                    com.hbm.ntm.registry.ModBlocks.legacyBlock("vine_phosphor").get().defaultBlockState(),
                    net.minecraft.world.level.block.Blocks.OAK_LEAVES.defaultBlockState(),
                    net.minecraft.world.level.block.Blocks.WHITE_WOOL.defaultBlockState(),
                    net.minecraft.world.level.block.Blocks.COBWEB.defaultBlockState())) {
                helper.assertTrue(abilityStack.getDestroySpeed(state) == 1.0F && player.getDigSpeed(state, pos) == 1.0F,
                        "source ability setShears changes shear drops, not AXE material speed: " + item + "/" + state);
            }
            for (var state : List.of(net.minecraft.world.level.block.Blocks.VINE.defaultBlockState())) {
                float sourceSpeed = item == com.hbm.ntm.registry.ModItems.CHAINSAW.get() ? 50.0F : 30.0F;
                helper.assertTrue(abilityStack.getDestroySpeed(state) == sourceSpeed && player.getDigSpeed(state, pos) == sourceSpeed,
                        "source ability AXE keeps own material efficiency on vine: " + item);
            }
        }
        int cells = 0;
        for (String name : List.of("radio_telex", "red_pylon_medium_wood", "red_pylon_medium_wood_transformer")) {
            var block = com.hbm.ntm.registry.ModBlocks.legacyBlock(name).get();
            var corePos = helper.absolutePos(new net.minecraft.core.BlockPos(195000 + cells * 16, 200, 195000));
            var state = block.defaultBlockState();
            level.getChunkAt(corePos);
            level.setBlock(corePos, state, net.minecraft.world.level.block.Block.UPDATE_NONE);
            var core = (com.hbm.ntm.multiblock.MultiblockCoreBlock) block;
            var layout = core.getMultiblockLayout(state, level, corePos);
            if (layout != null) {
                for (var offset : layout.offsets()) {
                    var cellPos = corePos.offset(offset); level.getChunkAt(cellPos);
                    if (!offset.equals(net.minecraft.core.BlockPos.ZERO)) level.setBlock(cellPos,
                            net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                }
            }
            helper.assertTrue(layout != null && com.hbm.ntm.multiblock.MultiblockHelper.fillOffsetsWithProxyModes(
                    level, corePos, layout.offsets(), com.hbm.ntm.registry.ModBlocks.DUMMY_BLOCK.get().defaultBlockState(), layout::proxyMode),
                    "source wooden structure layout filled: " + name);
            for (var offset : layout.offsets()) {
                if (offset.equals(net.minecraft.core.BlockPos.ZERO)) continue;
                var dummyPos = corePos.offset(offset); var dummyState = level.getBlockState(dummyPos);
                helper.assertTrue(dummyState.getBlock() instanceof com.hbm.ntm.api.multiblock.DummyPart, "actual source wood dummy cell");
                for (Item tool : List.of(Items.WOODEN_AXE, Items.IRON_AXE, Items.WOODEN_PICKAXE, Items.AIR)) {
                    player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(tool));
                    helper.assertTrue(dummyState.getDestroyProgress(player, level, dummyPos) == state.getDestroyProgress(player, level, corePos),
                            "source wood dummy mining progress delegates to core material: " + name + "/" + tool);
                }
                cells++;
            }
            com.hbm.ntm.multiblock.MultiblockHelper.withClearing(level, corePos, () -> {
                for (var offset : layout.offsets()) level.removeBlock(corePos.offset(offset), false);
            });
        }
        HbmNtm.LOGGER.info("ALL_BLOCK_SOURCE_SHEARS leaf_families=2 wood_dummy_cells={}", cells);
        helper.succeed();
    }
}
