package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.item.LegacyStateBlockItem;
import com.hbm.ntm.itempool.HbmItemPoolRegistry;
import com.hbm.ntm.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Ordinary harvest contracts, distinct from the direct falling-block getItemDropped fixtures. */
@PrefixGameTestTemplate(false)
public final class AllBlockLootGameTests {
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "allBlockDefaultSelfLootAudit", timeoutTicks = 400)
    public static void allSourceDefaultSelfBlocksKeepOrdinarySilkAndFortuneIdentity(GameTestHelper helper) {
        int blocks = 0, states = 0, cases = 0, unbreakable = 0;
        var errors = new ArrayList<String>();
        var pos = helper.absolutePos(new BlockPos(3, 4, 3));
        for (String name : AllBlockDefaultSelfLootFixtures.IDS) {
            Block block = ModBlocks.legacyBlock(name).get();
            if (block.defaultBlockState().getDestroySpeed(helper.getLevel(), pos) < 0) { unbreakable++; continue; }
            check(block.asItem() != Items.AIR, "source ordinary self block has a real item: " + name);
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                // BlockSellafieldSlaked does not implement IBlockMulti; ordinary damageDropped and silk both reset tint metadata.
                ItemStack expected = block.asItem() instanceof LegacyStateBlockItem item
                        ? name.equals("sellafield_slaked") ? LegacyStateBlockItem.createStack(item, 0) : item.stackForState(state)
                        : new ItemStack(block);
                for (ItemStack tool : List.of(tool(0, false), tool(3, false), tool(0, true))) {
                    var drops = roll(helper, state, tool, RandomSource.create(19));
                    boolean identity = drops.size() == 1 && total(drops) == 1 && drops.get(0).is(expected.getItem());
                    if (identity && block.asItem() instanceof LegacyStateBlockItem item)
                        identity = item.getVariant(drops.get(0)) == item.getVariant(expected);
                    if (!identity)
                        errors.add(state + " tool=" + tool.getEnchantmentTags() + " expected=" + expected + " actual=" + drops);
                    cases++;
                }
                states++;
            }
            blocks++;
        }
        HbmNtm.LOGGER.info("ALL_BLOCK_LOOT_DEFAULT_SELF_BLOCKS={} STATES={} CASES={} UNBREAKABLE_EXCLUDED={} ERRORS={}",
                blocks, states, cases, unbreakable, errors);
        check(errors.isEmpty(), "source default self loot mismatches: " + errors);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "allBlockSpecialSelfLootAudit", timeoutTicks = 400)
    public static void sourceSpecialSelfAndMetadataSplitsKeepAllWorldStateIdentity(GameTestHelper helper) {
        int states = 0, cases = 0;
        var errors = new ArrayList<String>();
        for (String name : AllBlockSpecialSelfLootFixtures.IDS) {
            Block block = ModBlocks.legacyBlock(name).get();
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                // BlockSellafieldOre implements IBlockMultiPass, not IBlockMulti: its legacy item has no subtypes.
                ItemStack expected = block.asItem() instanceof LegacyStateBlockItem item
                        ? name.startsWith("ore_sellafield_") ? LegacyStateBlockItem.createStack(item, 0) : item.stackForState(state)
                        : new ItemStack(block);
                for (ItemStack tool : List.of(tool(0, false), tool(3, false), tool(0, true))) {
                    var drops = roll(helper, state, tool, RandomSource.create(19));
                    // Source variant zero may be serialized explicitly or represented by the default item.
                    boolean identity = drops.size() == 1 && total(drops) == 1 && drops.get(0).is(expected.getItem());
                    if (identity && block.asItem() instanceof LegacyStateBlockItem item)
                        identity = item.getVariant(drops.get(0)) == item.getVariant(expected);
                    if (!identity) errors.add(state + " tool=" + tool.getEnchantmentTags() + " expected=" + expected + " actual=" + drops);
                    cases++;
                }
                states++;
            }
        }
        HbmNtm.LOGGER.info("ALL_BLOCK_LOOT_SPECIAL_SELF_BLOCKS={} STATES={} CASES={} ERRORS={}",
                AllBlockSpecialSelfLootFixtures.IDS.length, states, cases, errors);
        check(errors.isEmpty(), "source special self/metadata loot mismatches: " + errors);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "allBlockEmptyLootAudit", timeoutTicks = 400)
    public static void sourceNonopaqueNullAndFluidTablesStayEmptyForEveryTool(GameTestHelper helper) {
        int states = 0, cases = 0;
        for (String name : AllBlockEmptyLootFixtures.IDS) {
            Block block = ModBlocks.legacyBlock(name).get();
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                for (ItemStack tool : List.of(tool(0, false), tool(3, false), tool(0, true))) {
                    check(roll(helper, state, tool, RandomSource.create(19)).isEmpty(), "source nonopaque/null/fluid no ordinary item: " + state);
                    cases++;
                }
                states++;
            }
        }
        HbmNtm.LOGGER.info("ALL_BLOCK_LOOT_EMPTY_BLOCKS={} STATES={} CASES={}", AllBlockEmptyLootFixtures.IDS.length, states, cases);
        helper.succeed();
    }

    private static final List<String> REPAIRED_SILK = List.of(
            "block_cap_nuka", "block_cap_quantum", "block_cap_sparkle", "block_cap_rad", "block_cap_korl", "block_cap_fritz",
            "waste_earth", "waste_mycelium", "burning_earth", "frozen_grass", "impact_dirt", "frozen_dirt",
            "waste_log", "frozen_log", "mush_block", "mush_block_stem", "waste_trinitite", "waste_trinitite_red",
            "block_meteor_molten", "oil_pipe", "barricade", "ore_nether_coal", "block_meteor_treasure", "glyphid_base");

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "allBlockSilkAudit")
    public static void ordinaryFullBlockSilkBypassesNormalDropsAndKeepsVariants(GameTestHelper helper) {
        ItemStack tool = tool(0, true);
        int checks = 0;
        for (String name : REPAIRED_SILK) {
            Block block = ModBlocks.legacyBlock(name).get();
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                ItemStack expected = block.asItem() instanceof LegacyStateBlockItem item
                        ? item.stackForState(state) : new ItemStack(block);
                // A silk branch is deterministic and must bypass ordinary item/pool RNG.
                for (long seed = 1; seed <= 16; seed++) {
                    RandomSource actual = RandomSource.create(seed);
                    RandomSource untouched = RandomSource.create(seed);
                    List<ItemStack> drops = roll(helper, state, tool, actual);
                    check(drops.size() == 1 && total(drops) == 1 && ItemStack.isSameItemSameTags(drops.get(0), expected),
                            "source default silk self/metadata: " + state + " drops=" + drops);
                    check(actual.nextLong() == untouched.nextLong(), "silk must not consume ordinary random draws: " + state);
                    checks++;
                }
            }
        }
        HbmNtm.LOGGER.info("ALL_BLOCK_LOOT_SILK_CASES={}", checks);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "allBlockFortuneAudit")
    public static void repairedOreFortuneMatchesLegacyCountAndRandomStream(GameTestHelper helper) {
        String[] names = {"frozen_dirt", "ore_nether_coal", "ore_sellafield_diamond", "ore_sellafield_emerald", "ore_sellafield_radgem"};
        String[] outputs = {"minecraft:snowball", "hbm_ntm_rebirth:coal_infernal", "minecraft:diamond", "minecraft:emerald", "hbm_ntm_rebirth:gem_rad"};
        int checks = 0;
        for (int i = 0; i < names.length; i++) {
            Block block = ModBlocks.legacyBlock(names[i]).get(); Item output = item(outputs[i]);
            for (int fortune = 0; fortune <= 5; fortune++) {
                for (long seed = 1; seed <= 256; seed++) {
                    long stream = seed * 0x9E3779B97F4A7C15L;
                    RandomSource actual = RandomSource.create(stream), source = RandomSource.create(stream);
                    int expected = fortune == 0 ? 1 : Math.max(source.nextInt(fortune + 2) - 1, 0) + 1;
                    List<ItemStack> drops = roll(helper, block.defaultBlockState(), tool(fortune, false), actual);
                    check(drops.size() == 1 && drops.get(0).is(output) && total(drops) == expected,
                            "source ore fortune: " + names[i] + " fortune=" + fortune + " seed=" + seed + " expected=" + expected + " actual=" + drops);
                    check(actual.nextLong() == source.nextLong(), "source ore fortune RNG: " + names[i]);
                    checks++;
                }
                List<ItemStack> silk = roll(helper, block.defaultBlockState(), tool(fortune, true), RandomSource.create(19));
                check(silk.size() == 1 && total(silk) == 1 && silk.get(0).is(block.asItem()), "silk takes priority over fortune: " + names[i]);
            }
        }
        HbmNtm.LOGGER.info("ALL_BLOCK_LOOT_FORTUNE_CASES={}", checks);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "allBlockMalachiteLootAudit")
    public static void malachiteResourceStoneKeepsAdditiveFortuneAndExactIntegerDraw(GameTestHelper helper) {
        Block block = ModBlocks.legacyBlock("stone_resource_malachite").get();
        Item output = item("hbm_ntm_rebirth:chunk_ore_malachite");
        int checks = 0;
        for (int fortune = 0; fortune <= 8; fortune++) {
            for (long seed = 1; seed <= 256; seed++) {
                RandomSource actual = RandomSource.create(seed), source = RandomSource.create(seed);
                int expected = 3 + fortune + source.nextInt(fortune + 2);
                List<ItemStack> drops = roll(helper, block.defaultBlockState(), tool(fortune, false), actual);
                check(drops.size() == 1 && drops.get(0).is(output) && total(drops) == expected,
                        "source additive malachite fortune: fortune=" + fortune + " seed=" + seed + " expected=" + expected + " actual=" + drops);
                check(actual.nextLong() == source.nextLong(), "source malachite uses exactly one nextInt(fortune+2)"); checks++;
            }
            List<ItemStack> drops = roll(helper, block.defaultBlockState(), tool(fortune, true), RandomSource.create(1));
            check(drops.size() == 1 && drops.get(0).is(block.asItem()) && total(drops) == 1, "source malachite silk bypasses additive resource count");
        }
        HbmNtm.LOGGER.info("ALL_BLOCK_LOOT_MALACHITE_CASES={}", checks);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "allBlockNetherFireLootAudit")
    public static void netherFireFortuneKeepsIndependentMixedItemsAndDiscardedSourceDraw(GameTestHelper helper) {
        Block block = ModBlocks.legacyBlock("ore_nether_fire").get();
        Item phosphorus = item("hbm_ntm_rebirth:ingot_phosphorus"), powder = item("hbm_ntm_rebirth:powder_fire");
        int cases = 0, mixed = 0;
        for (int fortune = 0; fortune <= 8; fortune++) {
            for (long seed = 1; seed <= 512; seed++) {
                long stream = seed * 0x9E3779B97F4A7C15L;
                RandomSource actual = RandomSource.create(stream), source = RandomSource.create(stream);
                int count = 1;
                if (fortune > 0) {
                    source.nextInt(10); // quantityDroppedWithBonus compares a random getItemDropped result first.
                    count = Math.max(source.nextInt(fortune + 2) - 1, 0) + 1;
                }
                var expected = new ArrayList<Item>();
                for (int i = 0; i < count; i++) expected.add(source.nextInt(10) == 0 ? phosphorus : powder);
                var drops = roll(helper, block.defaultBlockState(), tool(fortune, false), actual);
                var items = new ArrayList<Item>();
                for (ItemStack stack : drops) for (int i = 0; i < stack.getCount(); i++) items.add(stack.getItem());
                check(items.equals(expected), "source independent nether fire items: fortune=" + fortune + " seed=" + seed
                        + " expected=" + expected + " actual=" + items);
                check(actual.nextLong() == source.nextLong(), "source nether fire draw order includes comparison, multiplier, each item");
                if (items.contains(phosphorus) && items.contains(powder)) mixed++;
                cases++;
            }
            var actual = RandomSource.create(19); var untouched = RandomSource.create(19);
            var drops = roll(helper, block.defaultBlockState(), tool(fortune, true), actual);
            check(drops.size() == 1 && total(drops) == 1 && drops.get(0).is(block.asItem()), "source nether fire silk bypasses all normal draws");
            check(actual.nextLong() == untouched.nextLong(), "source silk nether fire RNG untouched");
        }
        check(mixed > 0, "seed matrix exercises mixed phosphorus and powder from the same ore");
        HbmNtm.LOGGER.info("ALL_BLOCK_LOOT_NETHER_FIRE_CASES={} MIXED_CASES={}", cases, mixed);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "allBlockOrdinaryOreMatrix", timeoutTicks = 400)
    public static void allSourceOrdinaryOreFamiliesKeepItemsCountsSilkAndOrderedRandom(GameTestHelper helper) {
        String[] names = ("block_meteor_broken block_meteor_cobble cluster_aluminium cluster_copper cluster_depth_iron "
                + "cluster_depth_titanium cluster_depth_tungsten cluster_iron cluster_titanium deepslate_cluster_aluminium "
                + "deepslate_cluster_copper deepslate_cluster_iron deepslate_cluster_titanium deepslate_ore_alexandrite "
                + "deepslate_ore_asbestos deepslate_ore_cinnebar deepslate_ore_cobalt deepslate_ore_coltan deepslate_ore_fluorite "
                + "deepslate_ore_lignite deepslate_ore_niter deepslate_ore_rare deepslate_ore_sulfur frozen_planks ore_alexandrite "
                + "ore_asbestos ore_basalt ore_cinnebar ore_cobalt ore_coltan ore_depth_borax ore_depth_cinnebar "
                + "ore_depth_nether_neodymium ore_depth_zirconium ore_fluorite ore_gneiss_asbestos ore_gneiss_rare ore_lignite "
                + "ore_nether_cobalt ore_nether_smoldering ore_nether_sulfur ore_niter ore_oil ore_rare ore_sulfur waste_planks").split(" ");
        int cases = 0, stateCount = 0;
        for (String name : names) {
            String sourceName = name.startsWith("deepslate_") ? name.substring("deepslate_".length()) : name;
            Block block = ModBlocks.legacyBlock(name).get();
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                for (int fortune = 0; fortune <= 5; fortune++) {
                    for (long seed = 1; seed <= 128; seed++) {
                        long stream = seed * 0x9E3779B97F4A7C15L;
                        RandomSource actual = RandomSource.create(stream), source = RandomSource.create(stream);
                        String output = ordinaryOreOutput(sourceName, state);
                        boolean depth = sourceName.startsWith("ore_depth_") || sourceName.startsWith("cluster_depth_") || sourceName.equals("ore_alexandrite");
                        boolean bonus = depth || fortune > 0 && !sourceName.startsWith("cluster_")
                                && !sourceName.startsWith("block_meteor_") && !sourceName.equals("ore_basalt") && !sourceName.equals("ore_nether_smoldering");
                        int multiplier = bonus && !depth ? Math.max(source.nextInt(fortune + 2) - 1, 0) + 1 : 1;
                        int min = 1, max = 1;
                        if (List.of("ore_fluorite", "ore_niter", "ore_sulfur", "ore_nether_sulfur", "ore_depth_cinnebar").contains(sourceName)) { min = 2; max = 4; }
                        if (sourceName.equals("ore_cobalt")) { min = 4; max = 9; }
                        if (sourceName.equals("ore_nether_cobalt")) { min = 5; max = 12; }
                        if (sourceName.equals("ore_depth_zirconium") || sourceName.equals("ore_depth_nether_neodymium")) { min = 2; max = 3; }
                        if (sourceName.equals("block_meteor_broken")) { min = 1; max = 3; }
                        int baseCount = min == max ? min : min + source.nextInt(max - min + 1);
                        if (depth) multiplier = Math.max(source.nextInt(fortune + 2) - 1, 0) + 1;
                        int expected = multiplier * baseCount;
                        if (sourceName.equals("ore_alexandrite")) expected = Math.min(expected, 2);
                        var drops = roll(helper, state, tool(fortune, false), actual);
                        check(total(drops) == expected && drops.stream().allMatch(stack -> stack.is(item(output))),
                                "source ordinary ore " + state + " fortune=" + fortune + " seed=" + seed + " expected=" + expected + " " + output + " actual=" + drops);
                        check(actual.nextLong() == source.nextLong(), "source ordinary ore multiplier/base draw order: " + state + " fortune=" + fortune);
                        cases++;
                    }
                }
                var silk = roll(helper, state, tool(3, true), RandomSource.create(19));
                if (sourceName.equals("ore_oil")) {
                    check(!silk.isEmpty() && silk.stream().allMatch(stack -> stack.is(item("hbm_ntm_rebirth:oil_tar_crude"))), "oil explicitly rejects silk self");
                } else {
                    check(silk.size() == 1 && total(silk) == 1 && silk.get(0).is(block.asItem()), "source ore silk self: " + state);
                    if (block.asItem() instanceof LegacyStateBlockItem item)
                        check(item.getVariant(silk.get(0)) == item.getVariant(item.stackForState(state)), "source ore silk material metadata");
                }
                stateCount++;
            }
        }
        HbmNtm.LOGGER.info("ALL_BLOCK_LOOT_ORE_BLOCKS={} STATES={} ORDERED_RANDOM_CASES={}", names.length, stateCount, cases);
        helper.succeed();
    }

    private static String ordinaryOreOutput(String source, BlockState state) {
        if (source.startsWith("block_meteor_")) return "hbm_ntm_rebirth:fragment_meteorite";
        if (source.startsWith("cluster_depth_")) return "hbm_ntm_rebirth:crystal_" + source.substring("cluster_depth_".length());
        if (source.startsWith("cluster_")) return "hbm_ntm_rebirth:crystal_" + source.substring("cluster_".length());
        return switch (source) {
            case "ore_alexandrite" -> "hbm_ntm_rebirth:gem_alexandrite";
            case "ore_asbestos", "ore_gneiss_asbestos" -> "hbm_ntm_rebirth:ingot_asbestos";
            case "ore_cinnebar", "ore_depth_cinnebar" -> "hbm_ntm_rebirth:cinnebar";
            case "ore_cobalt", "ore_nether_cobalt" -> "hbm_ntm_rebirth:fragment_cobalt";
            case "ore_coltan" -> "hbm_ntm_rebirth:fragment_coltan";
            case "ore_depth_borax" -> "hbm_ntm_rebirth:powder_borax";
            case "ore_depth_nether_neodymium" -> "hbm_ntm_rebirth:fragment_neodymium";
            case "ore_depth_zirconium" -> "hbm_ntm_rebirth:nugget_zirconium";
            case "ore_fluorite" -> "hbm_ntm_rebirth:fluorite";
            case "ore_lignite" -> "hbm_ntm_rebirth:lignite";
            case "ore_niter" -> "hbm_ntm_rebirth:niter";
            case "ore_rare", "ore_gneiss_rare" -> "hbm_ntm_rebirth:chunk_ore_rare";
            case "ore_sulfur", "ore_nether_sulfur" -> "hbm_ntm_rebirth:sulfur";
            case "ore_oil" -> "hbm_ntm_rebirth:oil_tar_crude";
            case "ore_nether_smoldering" -> "hbm_ntm_rebirth:powder_fire";
            case "waste_planks" -> "minecraft:charcoal";
            case "frozen_planks" -> "minecraft:snowball";
            case "ore_basalt" -> "hbm_ntm_rebirth:" + new String[] {"sulfur", "fluorite", "ingot_asbestos", "gem_volcanic", "powder_molysite"}[
                    ((LegacyStateBlockItem) state.getBlock().asItem()).getVariant(((LegacyStateBlockItem) state.getBlock().asItem()).stackForState(state))];
            default -> throw new AssertionError("Missing independent source ore output " + source);
        };
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "allBlockRemainingFiniteLoot", timeoutTicks = 400)
    public static void remainingSourceGlassLampSpikePlantDoorRailAndSlabContractsHold(GameTestHelper helper) {
        var errors = new ArrayList<String>(); int states = 0, cases = 0;
        var names = new ArrayList<String>();
        names.addAll(List.of("glass_ash", "glass_boron", "glass_lead", "glass_polarized", "glass_polonium", "glass_trinitite", "glass_uranium", "reinforced_glass", "reinforced_glass_pane"));
        names.addAll(List.of("reinforced_lamp_off", "reinforced_lamp_on", "lamp_tritium_blue_off", "lamp_tritium_blue_on", "lamp_tritium_green_off", "lamp_tritium_green_on"));
        names.addAll(List.of("conveyor", "conveyor_chute", "conveyor_double", "conveyor_express", "conveyor_lift", "conveyor_triple"));
        names.addAll(List.of("door_bunker", "door_metal", "door_office", "door_red", "fallout", "plant_reeds", "block_slag_broken", "stone_porous", "deco_toaster", "concrete_colored"));
        names.addAll(List.of("ladder_copper", "ladder_gold", "ladder_steel", "ladder_sturdy", "ladder_titanium", "trapdoor_steel", "tnt_ntm",
                "rail_booster", "rail_highspeed", "rail_narrow", "rail_wood", "rail_large_buffer", "rail_large_curve", "rail_large_curve_7", "rail_large_curve_9", "rail_large_ramp", "rail_large_straight", "rail_large_straight_short", "rail_narrow_curve", "rail_narrow_straight"));
        names.addAll(List.of("plant_flower_cd0", "plant_flower_cd1", "plant_flower_foxglove", "plant_flower_nightshade", "plant_flower_tobacco", "plant_flower_weed"));
        names.addAll(List.of("brick_double_slab", "brick_slab", "concrete_brick_double_slab", "concrete_brick_slab", "concrete_double_slab", "concrete_slab", "stones_double_slab", "stones_slab"));
        for (String family : List.of("stalactite", "stalagmite")) for (String material : List.of("sulfur", "asbestos", "ice", "snow")) names.add(family + "_" + material);
        for (String name : names) {
            Block block = ModBlocks.legacyBlock(name).get();
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                if (block instanceof com.hbm.ntm.block.LegacyMultiSlabBlock slab
                        && (state.getValue(com.hbm.ntm.block.LegacyMultiSlabBlock.VARIANT) >= slab.variants()
                        || name.contains("double_slab") && state.getValue(net.minecraft.world.level.block.SlabBlock.TYPE)
                                != net.minecraft.world.level.block.state.properties.SlabType.DOUBLE)) continue;
                for (boolean silk : List.of(false, true)) {
                    ItemStack expected = block.asItem() instanceof LegacyStateBlockItem item ? item.stackForState(state) : new ItemStack(block);
                    int count = 1; Item target = expected.getItem();
                    if (name.startsWith("glass_") || name.equals("reinforced_glass") || name.equals("reinforced_glass_pane")) count = silk ? 1 : 0;
                    else if (name.startsWith("reinforced_lamp_") || name.startsWith("lamp_tritium_")) target = ModBlocks.legacyBlock(name.replace("_on", "_off")).get().asItem();
                    else if (name.startsWith("door_")) count = state.getValue(net.minecraft.world.level.block.DoorBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER ? 1 : 0;
                    else if (name.equals("fallout")) target = item("hbm_ntm_rebirth:fallout");
                    else if (name.equals("plant_reeds")) target = Items.STICK;
                    else if (name.equals("plant_flower_cd1")) target = ModBlocks.legacyBlock("plant_flower_cd0").get().asItem();
                    else if (name.equals("block_slag_broken")) target = ModBlocks.legacyBlock("block_slag").get().asItem();
                    else if (name.equals("stone_porous")) target = silk ? net.minecraft.world.level.block.Blocks.STONE.asItem() : net.minecraft.world.level.block.Blocks.COBBLESTONE.asItem();
                    else if (name.startsWith("stalactite_") || name.startsWith("stalagmite_")) {
                        String material = name.split("_", 2)[1]; target = material.equals("snow") ? Items.SNOWBALL : item("hbm_ntm_rebirth:" + (material.equals("asbestos") ? "powder_asbestos" : material.equals("ice") ? "powder_ice" : "sulfur"));
                    } else if (name.contains("slab")) {
                        String single = name.replace("double_slab", "slab");
                        target = ModBlocks.legacyBlock(single).get().asItem();
                        expected = LegacyStateBlockItem.createStack((LegacyStateBlockItem) target, state.getValue(com.hbm.ntm.block.LegacyMultiSlabBlock.VARIANT));
                        count = state.getValue(net.minecraft.world.level.block.SlabBlock.TYPE) == net.minecraft.world.level.block.state.properties.SlabType.DOUBLE ? 2 : 1;
                    } else if (name.startsWith("conveyor")) {
                        target = item("hbm_ntm_rebirth:conveyor_wand");
                        expected = new ItemStack(target);
                        expected.getOrCreateTag().putString("Type", switch (name) { case "conveyor_double" -> "DOUBLE"; case "conveyor_triple" -> "TRIPLE"; case "conveyor_express" -> "EXPRESS"; default -> "REGULAR"; });
                    }
                    var drops = roll(helper, state, tool(silk ? 0 : 3, silk), RandomSource.create(17));
                    boolean okay = total(drops) == count;
                    if (count > 0) {
                        okay &= drops.size() == 1 && drops.get(0).is(target);
                        if (okay && target == expected.getItem() && target instanceof LegacyStateBlockItem item)
                            okay = item.getVariant(drops.get(0)) == item.getVariant(expected);
                        if (okay && name.startsWith("conveyor")) okay = ItemStack.isSameItemSameTags(drops.get(0), expected);
                    }
                    if (!okay) errors.add(state + " silk=" + silk + " expected=" + count + " " + target + " actual=" + drops);
                    cases++;
                }
                states++;
            }
        }
        HbmNtm.LOGGER.info("ALL_BLOCK_LOOT_REMAINING_BLOCKS={} STATES={} CASES={} ERRORS={}", names.size(), states, cases, errors);
        check(errors.isEmpty(), "remaining source finite loot contracts: " + errors);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "allBlockOrdinaryLootAudit")
    public static void repairedNormalDropsKeepCountsRareBarkAndMushroomRandom(GameTestHelper helper) {
        int checks = 0;
        for (String color : List.of("nuka", "quantum", "sparkle", "rad", "korl", "fritz")) {
            Block block = ModBlocks.legacyBlock("block_cap_" + color).get(); Item cap = item("hbm_ntm_rebirth:cap_" + color);
            for (int fortune : new int[] {0, 3}) {
                List<ItemStack> drops = roll(helper, block.defaultBlockState(), tool(fortune, false), RandomSource.create(13));
                check(total(drops) == 128 && drops.stream().allMatch(stack -> stack.is(cap) && stack.getCount() <= stack.getMaxStackSize()),
                        "source 128 caps survive native output splitting: " + color + " " + drops); checks++;
            }
        }
        for (String name : List.of("waste_earth", "waste_mycelium", "burning_earth", "impact_dirt", "frozen_grass", "waste_trinitite", "waste_trinitite_red")) {
            Item expected = name.equals("frozen_grass") ? Items.SNOWBALL : name.startsWith("waste_trinitite")
                    ? item("hbm_ntm_rebirth:trinitite") : Items.DIRT;
            Block block = ModBlocks.legacyBlock(name).get();
            for (int fortune : new int[] {0, 5}) {
                List<ItemStack> drops = roll(helper, block.defaultBlockState(), tool(fortune, false), RandomSource.create(5));
                check(drops.size() == 1 && total(drops) == 1 && drops.get(0).is(expected), "source fixed non-fortune drop: " + name); checks++;
            }
        }
        for (String name : List.of("block_meteor_molten", "oil_pipe", "barricade", "glyphid_base")) {
            Block block = ModBlocks.legacyBlock(name).get();
            check(roll(helper, block.defaultBlockState(), tool(5, false), RandomSource.create(7)).isEmpty(), "source normal null drop: " + name); checks++;
        }
        int rareBark = 0;
        for (long seed = 1; seed <= 4096; seed++) {
            long stream = seed * 0x9E3779B97F4A7C15L;
            RandomSource actual = RandomSource.create(stream), source = RandomSource.create(stream);
            boolean bark = source.nextInt(1000) == 0;
            int expected = bark ? 1 : 2 + source.nextInt(3);
            List<ItemStack> drops = roll(helper, ModBlocks.WASTE_LOG.get().defaultBlockState(), tool(3, false), actual);
            check(drops.size() == 1 && total(drops) == expected && drops.get(0).is(bark ? item("hbm_ntm_rebirth:burnt_bark") : Items.CHARCOAL),
                    "source waste log integer rare draw then quantity: seed=" + seed + " " + drops);
            check(actual.nextLong() == source.nextLong(), "source waste log RNG draw order");
            if (bark) rareBark++; checks++;
        }
        check(rareBark > 0, "seed matrix actually covers rare bark branch");
        for (String name : List.of("mush_block", "mush_block_stem", "frozen_log")) {
            for (long seed = 1; seed <= 256; seed++) {
                RandomSource actual = RandomSource.create(seed), source = RandomSource.create(seed);
                boolean frozen = name.equals("frozen_log"); int expected = frozen ? 2 + source.nextInt(3) : Math.max(source.nextInt(10) - 7, 0);
                List<ItemStack> drops = roll(helper, ModBlocks.legacyBlock(name).get().defaultBlockState(), tool(3, false), actual);
                Item expectedItem = frozen ? Items.SNOWBALL : ModBlocks.MUSH.get().asItem();
                long actualNext = actual.nextLong(), sourceNext = source.nextLong();
                String context = name + " seed=" + seed + " expectedCount=" + expected + " actualCount=" + total(drops)
                        + " expectedItem=" + BuiltInRegistries.ITEM.getKey(expectedItem) + " drops=" + drops
                        + " actualNext=" + actualNext + " sourceNext=" + sourceNext;
                check(total(drops) == expected && drops.stream().allMatch(stack -> stack.is(expectedItem)),
                        "source ordinary log/mushroom integer count " + context);
                check(expected != 0 || drops.isEmpty(), "Zero-count rolls have no delivered stack: " + context);
                check(actualNext == sourceNext, "source ordinary log/mushroom RNG " + context); checks++;
            }
        }
        HbmNtm.LOGGER.info("ALL_BLOCK_LOOT_NORMAL_CASES={} RARE_BARK_BRANCHES={}", checks, rareBark);
        helper.succeed();
    }

    private static List<ItemStack> roll(GameTestHelper helper, BlockState state, ItemStack tool, RandomSource random) {
        LootParams params = new LootParams.Builder(helper.getLevel())
                .withParameter(LootContextParams.BLOCK_STATE, state)
                .withParameter(LootContextParams.TOOL, tool)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 4, 3))))
                .create(LootContextParamSets.BLOCK);
        return HbmItemPoolRegistry.rollTable(helper.getLevel(), state.getBlock().getLootTable(), params, random);
    }

    private static ItemStack tool(int fortune, boolean silk) {
        ItemStack tool = new ItemStack(Items.DIAMOND_PICKAXE);
        if (fortune > 0) tool.enchant(Enchantments.BLOCK_FORTUNE, fortune);
        if (silk) tool.enchant(Enchantments.SILK_TOUCH, 1);
        return tool;
    }

    private static Item item(String id) { return BuiltInRegistries.ITEM.get(new ResourceLocation(id)); }
    private static int total(List<ItemStack> stacks) { return stacks.stream().mapToInt(ItemStack::getCount).sum(); }
    private static void check(boolean okay, String message) { if (!okay) throw new AssertionError(message); }
}
