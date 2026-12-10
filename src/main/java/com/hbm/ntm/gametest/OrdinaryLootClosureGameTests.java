package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.item.LegacyStateBlockItem;
import com.hbm.ntm.registry.ModBlocks;
import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Source-derived ordinary output assertions, distinct from forced Silk and falling tables. */
@PrefixGameTestTemplate(false)
public final class OrdinaryLootClosureGameTests {
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "ordinaryLootCoverageClosure", timeoutTicks = 1600)
    public static void remainingRegisteredOrdinaryContractsKeepSourceOutputsForEveryStateAndTool(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 5, 4));
        var errors = new ArrayList<String>(); int states = 0, cases = 0, gated = 0;
        for (String contract : OrdinaryLootClosureFixtures.CONTRACTS) {
            String[] pair = contract.split("="); String name = pair[0], kind = pair[1];
            var blockId = new ResourceLocation(HbmNtm.MOD_ID, name);
            helper.assertTrue(BuiltInRegistries.BLOCK.containsKey(blockId), "Closure ID is actually registered: " + blockId);
            Block block = BuiltInRegistries.BLOCK.get(blockId);
            for (var state : block.getStateDefinition().getPossibleStates()) {
                states++;
                if (kind.equals("unharvestable")) {
                    float hardness = state.getDestroySpeed(level, pos);
                    if (!(hardness < 0 || !Float.isFinite(hardness))) errors.add("Source unharvestable gate lost: " + state + " hardness=" + hardness);
                    gated++; continue;
                }
                if (kind.equals("depth_tool_self")) {
                    helper.assertTrue(block instanceof com.hbm.ntm.block.LegacyDepthBlock,
                            "Source BlockDepth uses the dedicated tool bridge: " + name);
                }
                for (int fortune : new int[] {0, 3, 5}) for (boolean silk : new boolean[] {false, true}) {
                    var tool = new ItemStack(Items.DIAMOND_PICKAXE);
                    if (fortune > 0) tool.enchant(Enchantments.BLOCK_FORTUNE, fortune);
                    if (silk) tool.enchant(Enchantments.SILK_TOUCH, 1);
                    // Actual ordinary engine entrypoint, not a forced action table or a JSON-derived oracle.
                    var entity = block instanceof net.minecraft.world.level.block.EntityBlock entityBlock
                            ? entityBlock.newBlockEntity(pos, state) : null;
                    if (entity != null) entity.setLevel(level);
                    var drops = Block.getDrops(state, level, pos, entity, null, tool).stream().filter(stack -> !stack.isEmpty()).toList();
                    boolean okay;
                    if (kind.equals("empty") || kind.equals("packed_manual")) okay = drops.isEmpty();
                    else if (kind.equals("tall_plant")) {
                        var seedling = ModBlocks.legacyBlock(name.equals("plant_tall_weed") ? "plant_flower_weed" : "plant_flower_cd0").get().asItem();
                        boolean upperCd4 = name.equals("plant_tall_cd4") && state.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER;
                        var mustard = BuiltInRegistries.ITEM.get(new ResourceLocation(HbmNtm.MOD_ID, "plant_item_mustardwillow"));
                        int seedCount = drops.stream().filter(stack -> stack.is(seedling)).mapToInt(ItemStack::getCount).sum();
                        int mustardCount = drops.stream().filter(stack -> stack.is(mustard)).mapToInt(ItemStack::getCount).sum();
                        okay = seedCount == 1 && (upperCd4 ? mustardCount >= 3 && mustardCount <= 6 : mustardCount == 0)
                                && drops.stream().allMatch(stack -> stack.is(seedling) || upperCd4 && stack.is(mustard));
                    } else {
                        String target = kind.equals("spotlight_on") && name.endsWith("_off") ? name.substring(0, name.length() - 4) : name;
                        var targetId = new ResourceLocation(HbmNtm.MOD_ID, target);
                        helper.assertTrue(BuiltInRegistries.BLOCK.containsKey(targetId), "Source output block is registered: " + targetId);
                        var item = BuiltInRegistries.BLOCK.get(targetId).asItem();
                        okay = drops.size() == 1 && drops.get(0).is(item) && drops.get(0).getCount() == 1;
                        if (okay && item instanceof LegacyStateBlockItem variantItem)
                            okay = variantItem.getVariant(drops.get(0)) == variantItem.getVariant(variantItem.stackForState(state));
                        if (okay && item instanceof com.hbm.ntm.item.FluidDuctVariantBlockItem duct)
                            okay = duct.getLegacyMetadata(drops.get(0)) == state.getValue(com.hbm.ntm.block.FluidDuctBoxBlock.LEGACY_METADATA);
                    }
                    if (!okay) errors.add(state + " source=" + kind + " fortune=" + fortune + " silk=" + silk + " drops=" + drops);
                    cases++;
                }
            }
        }
        HbmNtm.LOGGER.info("ORDINARY_CLOSURE_BLOCKS={} STATES={} CASES={} UNHARVESTABLE_STATE_GATES={} ERRORS={}",
                OrdinaryLootClosureFixtures.CONTRACTS.length, states, cases, gated, errors);
        helper.assertTrue(errors.isEmpty(), "Remaining source ordinary contracts: " + errors);
        helper.succeed();
    }
}
