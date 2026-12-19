package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.LegacyMultiSlabBlock;
import com.hbm.ntm.item.LegacyStateBlockItem;
import com.hbm.ntm.item.Mk2PileDeviceBlockItem;
import com.hbm.ntm.block.Mk2PileDeviceBlock;
import com.hbm.ntm.itempool.HbmItemPoolRegistry;
import com.hbm.ntm.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Independent source createStackedBlock families; never derives expected results from ordinary loot. */
@PrefixGameTestTemplate(false)
public final class ExcavatorSilkLootGameTests {
    private static final Set<String> EMPTY = Set.of("acid_block", "corium_block", "mud_block", "rad_lava_block",
            "schrabidic_block", "sulfuric_acid_block", "toxic_block", "volcanic_lava_block", "dummy_block_blast",
            "floodlight_beam", "spotlight_beam", "ore_bedrock", "ore_bedrock_coltan", "ore_bedrock_oil", "seal_hatch",
            // TileEntityMachineExcavator#breakSingleBlock clears the barricade result even under forced silk.
            "rail_dummy", "rail_narrow_dummy", "barricade");

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "excavatorForcedSilk", timeoutTicks = 1200)
    public static void everyHbmForcedSilkTableKeepsSourceSelfOverridesAndModernVariants(GameTestHelper helper) {
        int blocks = 0, states = 0; var errors = new ArrayList<String>();
        for (var id : new TreeSet<>(BuiltInRegistries.BLOCK.keySet())) {
            if (!id.getNamespace().equals(HbmNtm.MOD_ID)) continue;
            String name = id.getPath(); Block block = BuiltInRegistries.BLOCK.get(id);
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                ItemStack expected = expected(name, state);
                RandomSource actual = RandomSource.create(23), untouched = RandomSource.create(23);
                var drops = roll(helper, id, state, actual);
                int count = drops.stream().mapToInt(ItemStack::getCount).sum();
                boolean okay = expected.isEmpty() ? drops.isEmpty() : count == expected.getCount()
                        && drops.size() == 1 && drops.get(0).is(expected.getItem());
                if (okay && !expected.isEmpty() && expected.getItem() instanceof LegacyStateBlockItem item)
                    okay = item.getVariant(drops.get(0)) == item.getVariant(expected);
                if (okay && name.equals("pile_device"))
                    okay = Mk2PileDeviceBlockItem.kind(drops.get(0)) == state.getValue(Mk2PileDeviceBlock.KIND);
                if (okay && name.equals("plant_dead_bigflower"))
                    okay = drops.get(0).getOrCreateTag().getCompound("BlockStateTag").getString("type")
                            .equals(state.getValue(com.hbm.ntm.block.LegacyDeadPlantBlock.TYPE).getSerializedName());
                if (!okay) errors.add(state + " expected=" + expected + " actual=" + drops);
                if (actual.nextLong() != untouched.nextLong()) errors.add("Forced Silk consumed random: " + state);
                states++;
            }
            blocks++;
        }
        HbmNtm.LOGGER.info("EXCAVATOR_FORCED_SILK_BLOCKS={} STATES={} ERRORS={}", blocks, states, errors);
        helper.assertTrue(errors.isEmpty(), "Forced source createStackedBlock mismatches: " + errors);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "excavatorVanillaForcedSilk", timeoutTicks = 1200)
    public static void allLegacyVanillaAnchorsKeepForcedSilkItemsAndTechnicalCarriers(GameTestHelper helper) {
        int states = 0, technicalCarriers = 0; var errors = new ArrayList<String>();
        for (String contract : ExcavatorVanillaSilkFixtures.CONTRACTS) {
            String[] pair = contract.split("="); var id = new ResourceLocation("minecraft", pair[0]);
            Block block = BuiltInRegistries.BLOCK.get(id);
            var expected = pair[1].equals("-") ? Items.AIR : BuiltInRegistries.ITEM.get(
                    new ResourceLocation(pair[1].contains(":") ? pair[1] : "minecraft:" + pair[1]));
            if (Set.of("farmland", "cocoa", "carrots", "potatoes").contains(pair[0])) {
                technicalCarriers++;
                helper.assertTrue(expected instanceof net.minecraft.world.item.BlockItem item && item.getBlock() == block,
                        "Source technical carrier must place the corresponding block: " + pair[0]);
            }
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                RandomSource actual = RandomSource.create(23), untouched = RandomSource.create(23);
                var drops = roll(helper, id, state, actual);
                // Old unlit_redstone_torch was excluded from ItemBlock registration; redstone ore has a source override.
                boolean noItem = expected == Items.AIR
                        || (pair[0].equals("redstone_torch") || pair[0].equals("redstone_wall_torch"))
                        && !state.getValue(net.minecraft.world.level.block.RedstoneTorchBlock.LIT);
                boolean okay = noItem ? drops.isEmpty() : drops.size() == 1
                        && drops.get(0).is(expected) && drops.get(0).getCount() == (pair[0].endsWith("_slab")
                        || Set.of("smooth_stone", "smooth_sandstone", "smooth_quartz").contains(pair[0]) ? 2 : 1);
                if (!okay) errors.add(state + " expected=" + expected + " actual=" + drops);
                if (actual.nextLong() != untouched.nextLong()) errors.add("Vanilla forced Silk consumed random: " + state);
                states++;
            }
        }
        HbmNtm.LOGGER.info("EXCAVATOR_VANILLA_FORCED_SILK_BLOCKS={} STATES={} RESTORED_TECHNICAL_ITEM_CARRIERS={} ERRORS={}",
                ExcavatorVanillaSilkFixtures.CONTRACTS.length, states, technicalCarriers, errors);
        helper.assertTrue(errors.isEmpty(), "Vanilla forced createStackedBlock contracts: " + errors);
        helper.succeed();
    }

    private static ItemStack expected(String name, BlockState state) {
        if (EMPTY.contains(name)) return ItemStack.EMPTY;
        String target = name;
        if (name.equals("stone_porous")) return new ItemStack(Items.STONE);
        if (name.equals("block_slag_broken")) target = "block_slag";
        if (name.equals("reinforced_lamp_on")) target = "reinforced_lamp_off";
        if (name.startsWith("lamp_tritium_") && name.endsWith("_on")) target = name.substring(0, name.length() - 3) + "_off";
        if (name.startsWith("spotlight_") && name.endsWith("_off")) target = name.substring(0, name.length() - 4);
        if (state.getBlock() instanceof LegacyMultiSlabBlock slab) {
            target = name.replace("_double_slab", "_slab");
            var item = (LegacyStateBlockItem) ModBlocks.legacyBlock(target).get().asItem();
            ItemStack stack = LegacyStateBlockItem.createStack(item, slab.normalizeVariant(state.getValue(LegacyMultiSlabBlock.VARIANT)));
            stack.setCount(2); return stack;
        }
        Block block = ModBlocks.legacyBlock(target).get();
        // Source ItemBlockBase only enables subtypes for IBlockMulti, not IBlockMultiPass.
        if (block.asItem() instanceof LegacyStateBlockItem item)
            return name.equals("sellafield_slaked") || name.equals("sellafield_bedrock") || name.startsWith("ore_sellafield_")
                    ? LegacyStateBlockItem.createStack(item, 0) : item.stackForState(state);
        return new ItemStack(block);
    }

    private static List<ItemStack> roll(GameTestHelper helper, ResourceLocation block, BlockState state, RandomSource random) {
        var table = new ResourceLocation(HbmNtm.MOD_ID, "blocks/actions/excavator_silk/"
                + (block.getNamespace().equals(HbmNtm.MOD_ID) ? "" : block.getNamespace() + "/") + block.getPath());
        helper.assertTrue(HbmItemPoolRegistry.hasTable(helper.getLevel(), table), "Published forced table: " + table);
        var params = new LootParams.Builder(helper.getLevel()).withParameter(LootContextParams.BLOCK_STATE, state)
                .withParameter(LootContextParams.TOOL, ItemStack.EMPTY)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(helper.absolutePos(new BlockPos(3, 4, 3))))
                .create(LootContextParamSets.BLOCK);
        return HbmItemPoolRegistry.rollTable(helper.getLevel(), table, params, random);
    }
}
