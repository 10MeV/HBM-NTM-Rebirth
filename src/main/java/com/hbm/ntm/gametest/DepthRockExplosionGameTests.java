package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.explosion.ExplosionNT;
import com.hbm.ntm.itempool.HbmItemPoolRegistry;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Negative player hardness does not grant source BlockDepth explosion immunity. */
@PrefixGameTestTemplate(false)
public final class DepthRockExplosionGameTests {
    private static final List<String> NORMAL_DEPTH = List.of("stone_depth", "ore_depth_cinnebar",
            "ore_depth_zirconium", "ore_depth_borax", "cluster_depth_iron", "cluster_depth_titanium",
            "cluster_depth_tungsten", "ore_alexandrite", "depth_brick", "depth_tiles", "depth_nether_brick",
            "depth_nether_tiles", "stone_depth_nether", "ore_depth_nether_neodymium", "deepslate_ore_alexandrite");

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "depthExplosion")
    public static void ordinaryAndNtExplosionsBreakDepthButRespectResistanceControls(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = helper.absolutePos(new BlockPos(12, 12, 12));
        AABB region = new AABB(center).inflate(10);
        Map<BlockPos, BlockState> previous = new LinkedHashMap<>();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-9, -9, -9), center.offset(9, 9, 9))) {
            previous.put(pos.immutable(), level.getBlockState(pos));
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
        try {
            for (boolean nt : new boolean[] {false, true}) {
                for (String id : NORMAL_DEPTH) {
                    verifyExplosion(level, center, ModBlocks.legacyBlock(id).get(), 6.0F, true, nt);
                    level.getEntitiesOfClass(ItemEntity.class, region).forEach(ItemEntity::discard);
                }
                verifyExplosion(level, center, ModBlocks.legacyBlock("depth_dnt").get(), 36_000.0F, false, nt);
                verifyExplosion(level, center, Blocks.BEDROCK, 3_600_000.0F, false, nt);
            }
        } finally {
            level.getEntitiesOfClass(ItemEntity.class, region).forEach(ItemEntity::discard);
            previous.forEach((pos, state) -> level.setBlock(pos, state, 2));
        }
        helper.succeed();
    }

    private static void verifyExplosion(ServerLevel level, BlockPos center, Block block, float resistance,
                                         boolean destroyed, boolean nt) {
        level.setBlock(center, block.defaultBlockState(), 2);
        if (block.getExplosionResistance() != resistance) {
            throw new AssertionError("source effective depth resistance " + block + " expected=" + resistance
                    + " actual=" + block.getExplosionResistance());
        }
        level.random.setSeed(0xD3E570L);
        if (nt) {
            new ExplosionNT(level, center.getX() + 0.5D, center.getY() + 0.5D, center.getZ() + 0.5D, 4.0F)
                    .addAttrib(ExplosionNT.ExAttrib.NOHURT, ExplosionNT.ExAttrib.NOSOUND, ExplosionNT.ExAttrib.NOPARTICLE)
                    .explode();
        } else {
            Explosion explosion = new Explosion(level, null, center.getX() + 0.5D, center.getY() + 0.5D,
                    center.getZ() + 0.5D, 4.0F, false, Explosion.BlockInteraction.DESTROY);
            explosion.explode();
            explosion.finalizeExplosion(false);
        }
        if (level.getBlockState(center).isAir() != destroyed) {
            throw new AssertionError("depth explosion contract differs nt=" + nt + " block=" + block
                    + " expectedDestroyed=" + destroyed + " actual=" + level.getBlockState(center));
        }
        level.setBlock(center, Blocks.AIR.defaultBlockState(), 2);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "depthAlexandriteLoot")
    public static void alexandriteLootRetainsSourceFortuneCapSilkAndRandomStream(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 origin = Vec3.atCenterOf(helper.absolutePos(new BlockPos(6, 6, 6)));
        for (String id : List.of("ore_alexandrite", "deepslate_ore_alexandrite")) {
            Block block = ModBlocks.legacyBlock(id).get();
            for (int fortune : new int[] {0, 1, 3, 9}) {
                for (long seed = 0; seed < 32; seed++) {
                    ItemStack tool = new ItemStack(Items.DIAMOND_PICKAXE);
                    if (fortune > 0) tool.enchant(Enchantments.BLOCK_FORTUNE, fortune);
                    RandomSource actualRandom = RandomSource.create(seed);
                    RandomSource sourceRandom = RandomSource.create(seed);
                    // Source count always draws; native apply_bonus skips its no-op Fortune 0 draw.
                    int expected = Math.min(Math.max(sourceRandom.nextInt(fortune + 2) - 1, 0) + 1, 2);
                    var params = new LootParams.Builder(level)
                            .withParameter(LootContextParams.ORIGIN, origin)
                            .withParameter(LootContextParams.BLOCK_STATE, block.defaultBlockState())
                            .withParameter(LootContextParams.TOOL, tool).create(LootContextParamSets.BLOCK);
                    List<ItemStack> result = HbmItemPoolRegistry.rollTable(level, block.getLootTable(), params, actualRandom);
                    int count = result.stream().mapToInt(ItemStack::getCount).sum();
                    if (count != expected || result.stream().anyMatch(stack -> !stack.is(ModItems.legacyItem("gem_alexandrite").get()))
                            || fortune > 0 && actualRandom.nextLong() != sourceRandom.nextLong()) {
                        throw new AssertionError("source alexandrite fortune/count/RNG id=" + id + " fortune=" + fortune
                                + " seed=" + seed + " expected=" + expected + " drops=" + result);
                    }
                }
            }
            ItemStack silk = new ItemStack(Items.DIAMOND_PICKAXE); silk.enchant(Enchantments.SILK_TOUCH, 1);
            RandomSource actualRandom = RandomSource.create(123L);
            RandomSource sourceRandom = RandomSource.create(123L);
            var params = new LootParams.Builder(level)
                    .withParameter(LootContextParams.ORIGIN, origin)
                    .withParameter(LootContextParams.BLOCK_STATE, block.defaultBlockState())
                    .withParameter(LootContextParams.TOOL, silk).create(LootContextParamSets.BLOCK);
            List<ItemStack> result = HbmItemPoolRegistry.rollTable(level, block.getLootTable(), params, actualRandom);
            if (result.size() != 1 || !result.get(0).is(block.asItem()) || result.get(0).getCount() != 1
                    || actualRandom.nextLong() != sourceRandom.nextLong()) {
                throw new AssertionError("source alexandrite SILK is one matching block without fortune RNG: " + id + " " + result);
            }
        }
        helper.succeed();
    }

    private DepthRockExplosionGameTests() { }
}
