package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.itempool.HbmItemPoolRegistry;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Preserves the already supported 1.20.1 domain without extending the 1.7.10 anchor rules. */
@PrefixGameTestTemplate(false)
public final class ModernVanillaMiningLootGameTests {
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "modernVanillaMiningLoot", timeoutTicks = 1600)
    public static void allModernVanillaStatesKeepFallingIdentityAndOrdinarySilkTableContract(GameTestHelper helper) {
        Set<String> legacy = Arrays.stream(ExcavatorVanillaSilkFixtures.CONTRACTS)
                .map(line -> line.split("=")[0]).collect(Collectors.toSet());
        int blocks = 0, states = 0, cases = 0; var errors = new ArrayList<String>();
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(3, 4, 3));
        ItemStack silk = new ItemStack(Items.DIAMOND_PICKAXE); silk.enchant(Enchantments.SILK_TOUCH, 1);
        for (var id : new TreeSet<>(BuiltInRegistries.BLOCK.keySet())) {
            if (!id.getNamespace().equals("minecraft") || legacy.contains(id.getPath())) continue;
            var block = BuiltInRegistries.BLOCK.get(id);
            var falling = new ResourceLocation(HbmNtm.MOD_ID, "blocks/falling/minecraft/" + id.getPath());
            var forced = new ResourceLocation(HbmNtm.MOD_ID, "blocks/actions/excavator_silk/minecraft/" + id.getPath());
            helper.assertTrue(HbmItemPoolRegistry.hasTable(level, falling), "Modern falling table " + id);
            helper.assertTrue(HbmItemPoolRegistry.hasTable(level, forced), "Modern forced table " + id);
            for (var state : block.getStateDefinition().getPossibleStates()) {
                var paramsBuilder = new LootParams.Builder(level).withParameter(LootContextParams.BLOCK_STATE, state)
                        .withParameter(LootContextParams.TOOL, silk)
                        .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos));
                // Match both calls with the same fresh modern BE so vanilla copy_nbt pools are exercised.
                if (block instanceof EntityBlock entityBlock) {
                    var entity = entityBlock.newBlockEntity(pos, state);
                    if (entity != null) { entity.setLevel(level); paramsBuilder.withParameter(LootContextParams.BLOCK_ENTITY, entity); }
                }
                var params = paramsBuilder.create(LootContextParamSets.BLOCK);
                for (long seed : new long[] {1L, 19L, 31071L}) {
                    var random = RandomSource.create(seed); var unchanged = RandomSource.create(seed);
                    var drops = HbmItemPoolRegistry.rollTable(level, falling, params, random);
                    ItemStack expectedSelf = new ItemStack(block.asItem());
                    boolean identity = expectedSelf.isEmpty() ? drops.isEmpty()
                            : drops.size() == 1 && drops.get(0).is(expectedSelf.getItem()) && drops.get(0).getCount() == 1;
                    if (!identity) errors.add("Modern falling " + state + " seed=" + seed + " drops=" + drops + " expected=" + expectedSelf);
                    if (random.nextLong() != unchanged.nextLong()) errors.add("Modern falling introduced RNG " + state);
                    var actualRandom = RandomSource.create(seed); var sourceRandom = RandomSource.create(seed);
                    var actual = HbmItemPoolRegistry.rollTable(level, forced, params, actualRandom);
                    var source = block.getLootTable().equals(BuiltInLootTables.EMPTY) ? List.<ItemStack>of()
                            : HbmItemPoolRegistry.rollTable(level, block.getLootTable(), params, sourceRandom);
                    if (!same(actual, source)) errors.add("Modern ordinary Silk " + state + " seed=" + seed + " actual=" + actual + " source=" + source);
                    if (actualRandom.nextLong() != sourceRandom.nextLong()) errors.add("Modern ordinary Silk RNG " + state + " seed=" + seed);
                    cases++;
                }
                states++;
            }
            blocks++;
        }
        HbmNtm.LOGGER.info("MODERN_VANILLA_MINING_BLOCKS={} STATES={} SEEDED_CASES={} ERRORS={}", blocks, states, cases, errors);
        helper.assertTrue(blocks == 674, "Actual modern vanilla registry domain excludes precisely 329 source anchors");
        helper.assertTrue(errors.isEmpty(), "Modern vanilla consumer regression: " + errors);
        helper.succeed();
    }

    private static boolean same(List<ItemStack> left, List<ItemStack> right) {
        if (left.size() != right.size()) return false;
        for (int i = 0; i < left.size(); i++) if (left.get(i).getCount() != right.get(i).getCount()
                || !ItemStack.isSameItemSameTags(left.get(i), right.get(i))) return false;
        return true;
    }
}
