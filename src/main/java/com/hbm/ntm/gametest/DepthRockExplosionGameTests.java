package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.explosion.ExplosionNT;
import com.hbm.ntm.block.FissureBombBlock;
import com.hbm.ntm.block.LegacyFissureBlock;
import com.hbm.ntm.blockentity.LegacyFissureBlockEntity;
import com.hbm.ntm.blockentity.HephaestusBlockEntity;
import com.hbm.ntm.entity.item.LegacyPrimedExplosiveEntity;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.trait.HeatableFluidTrait;
import com.hbm.ntm.itempool.HbmItemPoolRegistry;
import com.hbm.ntm.radiation.CraterBiomeUtil;
import com.hbm.ntm.radiation.CraterRadiationData;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.world.WorldUtil;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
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

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fissureBomb", timeoutTicks = 200)
    public static void fissureBombPrimedPayloadConvertsModernDepositsAtNegativeWorldBottom(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // A fractional negative center catches truncation and the old y=0 world-bottom assumption.
        Vec3 origin = new Vec3(-40000.25D, level.getMinBuildHeight() + 1.25D, -40000.25D);
        verifyFissurePayload(level, origin, false, true);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fissureBomb", timeoutTicks = 200)
    public static void fissureBombUsesAllThreeCraterBiomesAndClipsWorldCeiling(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int index = 0;
        for (var zone : List.of(CraterRadiationData.CraterZone.OUTER,
                CraterRadiationData.CraterZone.CRATER, CraterRadiationData.CraterZone.INNER)) {
            Vec3 origin = new Vec3(40000.5D + index++ * 128, level.getMaxBuildHeight() - 2.5D, 40000.5D);
            BlockPos center = BlockPos.containing(origin);
            Map<BlockPos, Holder<Biome>> previousBiomes = new LinkedHashMap<>();
            try {
                // getBiome uses the modern biome zoomer's neighboring quart samples.
                // Install the whole sample footprint instead of only one quart column.
                for (int x = -8; x <= 8; x += 4) for (int z = -8; z <= 8; z += 4) {
                    BlockPos column = center.offset(x, 0, z);
                    previousBiomes.put(column, level.getNoiseBiome(column.getX() >> 2, column.getY() >> 2,
                            column.getZ() >> 2));
                    if (!CraterBiomeUtil.setCraterBiome(level, column.getX(), column.getZ(), zone)) {
                        throw new AssertionError("crater fixture could not install biome " + zone);
                    }
                }
                var expectedBiome = zone == CraterRadiationData.CraterZone.OUTER ? CraterBiomeUtil.CRATER_OUTER
                        : zone == CraterRadiationData.CraterZone.INNER ? CraterBiomeUtil.CRATER_INNER : CraterBiomeUtil.CRATER;
                if (!level.getBiome(center).is(expectedBiome)) {
                    throw new AssertionError("crater fixture samples the wrong biome before detonation");
                }
                verifyFissurePayload(level, origin, true, false);
            } finally {
                previousBiomes.forEach((column, biome) -> WorldUtil.setBiome(level, column.getX(), column.getZ(), biome));
            }
        }
        helper.succeed();
    }

    private static void verifyFissurePayload(ServerLevel level, Vec3 origin, boolean radioactive, boolean primed) {
        BlockPos center = BlockPos.containing(origin);
        Map<BlockPos, BlockState> fixtures = new LinkedHashMap<>();
        // The source uses a cube, including its corners, rather than a spherical distance check.
        BlockPos corner = center.offset(-5, radioactive ? -5 : 5, -5);
        for (BlockPos pos : List.of(center, center.east(5), center.west(5), center.north(5),
                center.south(5), corner, center.east(6), center.west(6), center.north(6), center.south(6),
                center.offset(0, radioactive ? -6 : 6, 0))) {
            fixtures.put(pos, ModBlocks.ORE_BEDROCK.get().defaultBlockState());
        }
        fixtures.put(new BlockPos(center.getX() + 2,
                radioactive ? level.getMaxBuildHeight() - 1 : level.getMinBuildHeight(), center.getZ()),
                ModBlocks.ORE_BEDROCK.get().defaultBlockState());
        fixtures.put(center.east(), ModBlocks.ORE_BEDROCK_OIL.get().defaultBlockState());
        fixtures.put(center.west(), Blocks.BEDROCK.defaultBlockState());
        fixtures.put(center.north(), ModBlocks.ORE_BEDROCK_COLTAN.get().defaultBlockState());
        fixtures.put(center.south(), ModBlocks.ORE_VOLCANO.get().defaultBlockState()
                .setValue(LegacyFissureBlock.RADIOACTIVE, !radioactive));
        Map<BlockPos, BlockState> previous = new LinkedHashMap<>();
        AABB region = new AABB(center).inflate(80);
        try {
            fixtures.forEach((pos, state) -> {
                level.getChunkAt(pos);
                previous.put(pos, level.getBlockState(pos));
                level.setBlock(pos, state, Block.UPDATE_ALL);
            });
            if (primed) {
                var entity = LegacyPrimedExplosiveEntity.createFixedFuse(level, origin.x, origin.y, origin.z,
                        ModBlocks.FISSURE_BOMB.get(), 0, false);
                entity.setDeltaMovement(0, 0.04D, 0); // Cancel this tick's gravity; keep the exact blast center.
                level.addFreshEntity(entity);
                entity.tick();
                if (!entity.isRemoved()) throw new AssertionError("primed fissure bomb did not detonate");
            } else {
                ((FissureBombBlock) ModBlocks.FISSURE_BOMB.get()).explodeEntity(level, origin, null);
            }
            fixtures.forEach((pos, initial) -> {
                boolean inside = Math.abs(pos.getX() - center.getX()) <= 5
                        && Math.abs(pos.getY() - center.getY()) <= 5 && Math.abs(pos.getZ() - center.getZ()) <= 5;
                BlockState expected = inside && initial.is(ModBlocks.ORE_BEDROCK.get())
                        ? ModBlocks.ORE_VOLCANO.get().defaultBlockState().setValue(LegacyFissureBlock.RADIOACTIVE, radioactive)
                        : inside && initial.is(ModBlocks.ORE_BEDROCK_OIL.get()) ? Blocks.BEDROCK.defaultBlockState() : initial;
                if (!level.getBlockState(pos).equals(expected)) {
                    throw new AssertionError("fissure conversion at " + pos + " expected=" + expected
                            + " actual=" + level.getBlockState(pos));
                }
                if (inside && initial.is(ModBlocks.ORE_BEDROCK.get())
                        && !(level.getBlockEntity(pos) instanceof LegacyFissureBlockEntity)) {
                    throw new AssertionError("converted deposit retained its old block entity at " + pos);
                }
                if (initial.is(ModBlocks.ORE_BEDROCK_OIL.get()) && level.getBlockEntity(pos) != null) {
                    throw new AssertionError("converted oil deposit retained its block entity");
                }
            });
        } finally {
            level.getEntitiesOfClass(Entity.class, region, entity -> !(entity instanceof net.minecraft.world.entity.player.Player))
                    .forEach(Entity::discard);
            previous.forEach((pos, state) -> level.setBlock(pos, state, Block.UPDATE_ALL));
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fissureHeatExchange", timeoutTicks = 200)
    public static void bombCreatedFissureHeatsOilWithBothLavaVariantsAndSourceScanBounds(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos core = new BlockPos(-42000, level.getMinBuildHeight() + 12, -42000);
        long oldTime = level.getGameTime();
        Map<BlockPos, BlockState> previous = new LinkedHashMap<>();
        // Include the first excluded row/layer to test the 15x15x10 boundary too.
        for (BlockPos pos : BlockPos.betweenClosed(core.offset(-8, -11, -8), core.offset(8, 0, 8))) {
            previous.put(pos.immutable(), level.getBlockState(pos));
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
        try {
            BlockPos fissure = core.below();
            level.setBlock(fissure, ModBlocks.ORE_BEDROCK.get().defaultBlockState(), 2);
            ((FissureBombBlock) ModBlocks.FISSURE_BOMB.get()).explodeEntity(level, Vec3.atCenterOf(fissure), null);
            if (!level.getBlockState(fissure).is(ModBlocks.ORE_VOLCANO.get())) {
                throw new AssertionError("real bomb payload failed to create the heat source");
            }
            level.setBlock(core, ModBlocks.MACHINE_HEPHAESTUS.get().defaultBlockState(), 2);
            var machine = (HephaestusBlockEntity) level.getBlockEntity(core);
            var time = (net.minecraft.world.level.storage.ServerLevelData) level.getLevelData();
            // Each source occupies a different scan layer; include the far corner on the last layer.
            List<BlockState> sources = List.of(Blocks.LAVA.defaultBlockState(),
                    Blocks.LAVA.defaultBlockState().setValue(LiquidBlock.LEVEL, 5),
                    ModBlocks.VOLCANIC_LAVA_BLOCK.get().defaultBlockState(),
                    ModBlocks.VOLCANIC_LAVA_BLOCK.get().defaultBlockState().setValue(LiquidBlock.LEVEL, 5),
                    ModBlocks.RAD_LAVA_BLOCK.get().defaultBlockState(),
                    ModBlocks.RAD_LAVA_BLOCK.get().defaultBlockState().setValue(LiquidBlock.LEVEL, 5));
            int[] heat = {5, 5, 150, 150, 150, 150};
            int total = 300;
            for (int i = 0; i < sources.size(); i++) {
                BlockPos target = i == sources.size() - 1 ? core.offset(7, -10, 7) : core.offset(3, -2 - i, 3);
                level.setBlock(target, sources.get(i), 2);
                total += heat[i];
            }
            level.setBlock(core.offset(8, -1, 0), ModBlocks.ORE_VOLCANO.get().defaultBlockState(), 2);
            level.setBlock(core.below(11), ModBlocks.ORE_VOLCANO.get().defaultBlockState(), 2);
            var step = HbmFluids.OIL.getTrait(HeatableFluidTrait.class).getFirstStep();
            machine.getInputTank().setFill(24000);
            int expectedInput = 24000;
            int expectedOutput = 0;
            int sampledHeat = 0;
            for (int layer = 0; layer < 10; layer++) {
                time.setGameTime(30000L + layer);
                sampledHeat += layer == 0 ? 300 : layer >= 1 && layer <= 5 ? heat[layer - 1]
                        : layer == 9 ? heat[5] : 0;
                int operations = Math.min(expectedInput / step.amountRequired(),
                        Math.min((24000 - expectedOutput) / step.amountProduced(), sampledHeat * 3 / step.heatRequired()));
                expectedInput -= operations * step.amountRequired();
                expectedOutput += operations * step.amountProduced();
                HephaestusBlockEntity.serverTick(level, core, machine.getBlockState(), machine);
                if (machine.getTotalHeat() != sampledHeat * 3 || machine.getInputTank().getFill() != expectedInput
                        || machine.getOutputTank().getFill() != expectedOutput
                        || machine.getOutputTank().getTankType() != HbmFluids.HOTOIL) {
                    throw new AssertionError("bomb-to-exchanger heat/fluid mismatch at layer " + layer
                            + " heat=" + machine.getTotalHeat() + "/" + sampledHeat * 3
                            + " input=" + machine.getInputTank().getFill() + "/" + expectedInput
                            + " output=" + machine.getOutputTank().getFill() + "/" + expectedOutput);
                }
            }
            if (machine.getTotalHeat() != total * 3 || expectedOutput <= 0) {
                throw new AssertionError("mixed heat sources did not produce hot oil at negative height");
            }
            machine.getOutputTank().setFill(24000);
            int inputBefore = machine.getInputTank().getFill();
            HephaestusBlockEntity.serverTick(level, core, machine.getBlockState(), machine);
            if (machine.getInputTank().getFill() != inputBefore) {
                throw new AssertionError("full hot-oil tank consumed cold oil");
            }
        } finally {
            level.getEntitiesOfClass(Entity.class, new AABB(core).inflate(80),
                    entity -> !(entity instanceof net.minecraft.world.entity.player.Player)).forEach(Entity::discard);
            previous.forEach((pos, state) -> level.setBlock(pos, state, 2));
            ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(oldTime);
        }
        helper.succeed();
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
