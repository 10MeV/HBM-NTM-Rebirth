package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.LegacyNtmFlowerBlock;
import com.hbm.ntm.block.LegacyTallPlantBlock;
import com.hbm.ntm.block.LegacyDeadPlantBlock;
import com.hbm.ntm.block.GlowingMushBlock;
import com.hbm.ntm.blockentity.LegacyReedsBlockEntity;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.placement.BiomeFilter;
import net.minecraft.world.level.levelgen.placement.HeightmapPlacement;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Regression coverage for the source-backed 1.7.10 surface flower and reed contracts. */
@PrefixGameTestTemplate(false)
public final class LegacySurfacePlantGameTests {
    private static final String[] CONFIGURED_FEATURES = {
            "legacy_flower_foxglove", "legacy_flower_nightshade", "legacy_flower_tobacco",
            "legacy_flower_weed", "legacy_reeds_river", "legacy_reeds_beach"
    };

    private LegacySurfacePlantGameTests() {
    }

    public static void register(RegisterGameTestsEvent event) {
        event.register(LegacySurfacePlantGameTests.class);
    }

    /**
     * 1.7.10 {@code HbmWorldGen} delegates these plants to surface-height placement.  This asserts the
     * datapack registration and the blocks' source-specific survival rules in a modern negative-Y world.
     */
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "legacySurfacePlants")
    public static void configuredFeaturesAndWaterSurfaceSurvivalKeepLegacyContracts(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        assertTrue(level.getMinBuildHeight() < 0,
                "the GameTest dimension must retain modern negative build height; do not regress surface features to y=0");

        Registry<ConfiguredFeature<?, ?>> configuredFeatures = level.registryAccess()
                .registryOrThrow(Registries.CONFIGURED_FEATURE);
        for (String id : CONFIGURED_FEATURES) {
            assertTrue(configuredFeatures.get(new ResourceLocation(HbmNtm.MOD_ID, id)) != null,
                    "legacy surface-plant configured feature must load from the shipped datapack: " + id);
        }

        BlockPos flowerPos = helper.absolutePos(new BlockPos(3, 5, 3));
        level.setBlock(flowerPos.below(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
        assertTrue(ModBlocks.PLANT_FLOWER_FOXGLOVE.get().defaultBlockState().canSurvive(level, flowerPos),
                "foxglove must retain the legacy dirt/grass/farmland soil contract");
        level.setBlock(flowerPos, ModBlocks.PLANT_FLOWER_FOXGLOVE.get().defaultBlockState(), Block.UPDATE_ALL);
        assertTrue(level.getBlockState(flowerPos).is(ModBlocks.PLANT_FLOWER_FOXGLOVE.get()),
                "a valid legacy flower surface accepts its generated flower");

        BlockPos reedsPos = helper.absolutePos(new BlockPos(7, 5, 3));
        level.setBlock(reedsPos.below(), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
        assertTrue(ModBlocks.PLANT_REEDS.get().defaultBlockState().canSurvive(level, reedsPos),
                "reeds must survive directly above both modern still and flowing water states");
        level.setBlock(reedsPos, ModBlocks.PLANT_REEDS.get().defaultBlockState(), Block.UPDATE_ALL);
        assertTrue(level.getBlockState(reedsPos).is(ModBlocks.PLANT_REEDS.get()),
                "a valid water surface accepts legacy reeds");
        assertTrue(!level.getBlockState(reedsPos).isRandomlyTicking(), "reeds have no random regrowth");
        level.setBlock(reedsPos.below(), Blocks.WATER.defaultBlockState()
                .setValue(net.minecraft.world.level.block.LiquidBlock.LEVEL, 3), Block.UPDATE_ALL);
        assertTrue(level.getBlockState(reedsPos).is(ModBlocks.PLANT_REEDS.get()), "flowing water is valid support");
        level.setBlock(reedsPos.below(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        assertTrue(level.getBlockState(reedsPos).isAir(),
                "legacy reeds must clear without a support block instead of surviving on stone, deepslate, or y=0 assumptions");
        assertTrue(level.getBlockEntity(reedsPos) == null, "drained reeds must release their renderer");
        assertNoReedLoot(level, reedsPos);
        for (int flags : new int[]{Block.UPDATE_CLIENTS, Block.UPDATE_ALL | Block.UPDATE_KNOWN_SHAPE}) {
            level.setBlock(reedsPos.below(), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
            assertTrue(level.getBlockState(reedsPos).isAir(), "refilling water cannot respawn reeds");
            level.setBlock(reedsPos, ModBlocks.PLANT_REEDS.get().defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(reedsPos.below(), Blocks.OAK_SLAB.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED, true), flags);
            assertTrue(level.getBlockState(reedsPos).isAir(), "waterlogged block cannot support reeds, flags=" + flags);
            assertNoReedLoot(level, reedsPos);
        }

        helper.succeed();
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "legacySurfacePlants")
    public static void everyFlowerTallAndDeadVariantKeepsExactSoils(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 5, 3));
        Block[] soils = {Blocks.DIRT, Blocks.GRASS_BLOCK, Blocks.FARMLAND,
                ModBlocks.legacyBlock("dirt_dead").get(), ModBlocks.legacyBlock("dirt_oily").get(),
                ModBlocks.WASTE_EARTH.get(), Blocks.STONE, Blocks.PODZOL, Blocks.ROOTED_DIRT};
        for (int i = 0; i < soils.length; i++) {
            level.setBlock(pos.below(), soils[i].defaultBlockState(), Block.UPDATE_ALL);
            for (var flower : ModBlocks.PLANT_FLOWER_BLOCKS) {
                assertTrue(flower.get().defaultBlockState().canSurvive(level, pos) == (i < 5),
                        "flower soil mismatch: " + flower.getId() + " on " + soils[i]);
            }
            for (var tall : ModBlocks.PLANT_TALL_BLOCKS) {
                assertTrue(tall.get().defaultBlockState().canSurvive(level, pos) == (i < 5),
                        "tall soil mismatch: " + tall.getId() + " on " + soils[i]);
            }
            var dead = (LegacyDeadPlantBlock) ModBlocks.PLANT_DEAD_BIGFLOWER.get();
            for (var type : LegacyDeadPlantBlock.Type.values()) {
                assertTrue(dead.stateFor(type).canSurvive(level, pos) == (i < 6 && i != 2),
                        "dead plant soil mismatch: " + type + " on " + soils[i]);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "legacySurfacePlants")
    public static void hempAndWillowCompleteGrowthAndSoilConsumption(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 5, 3));
        var weed = (LegacyNtmFlowerBlock) ModBlocks.PLANT_FLOWER_WEED.get();
        level.setBlock(pos.below(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(pos, weed.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(pos.above(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        assertTrue(!weed.isValidBonemealTarget(level, pos, weed.defaultBlockState(), false), "hemp requires air above");
        level.removeBlock(pos.above(), false);
        weed.performBonemeal(level, level.random, pos, weed.defaultBlockState());
        requirePair(level, pos, ModBlocks.PLANT_TALL_WEED.get());
        level.removeBlock(pos.above(), false);
        assertTrue(level.getBlockState(pos).is(weed), "cut hemp must retain its seedling");
        for (String soil : new String[] {"dirt_dead", "dirt_oily"}) {
            level.setBlock(pos.below(), ModBlocks.legacyBlock(soil).get().defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(pos, weed.defaultBlockState(), Block.UPDATE_ALL);
            weed.performBonemeal(level, level.random, pos, weed.defaultBlockState());
            assertTrue(level.getBlockState(pos).getValue(LegacyDeadPlantBlock.TYPE) == LegacyDeadPlantBlock.Type.GENERIC,
                    "short hemp on contaminated soil becomes GENERIC");
            LegacyTallPlantBlock.placePair(level, pos, ModBlocks.PLANT_TALL_WEED.get());
            level.getBlockState(pos).randomTick(level, pos, RandomSource.create(1));
            assertTrue(level.getBlockState(pos).getValue(LegacyDeadPlantBlock.TYPE) == LegacyDeadPlantBlock.Type.BIGFLOWER
                    && level.isEmptyBlock(pos.above()), "tall hemp dies without dropping its orphaned top");
        }
        level.setBlock(pos.below(), ModBlocks.legacyBlock("dirt_oily").get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(pos, ModBlocks.PLANT_FLOWER_CD0.get().defaultBlockState(), Block.UPDATE_ALL);
        for (Block block : new Block[] {ModBlocks.PLANT_FLOWER_CD0.get(), ModBlocks.PLANT_FLOWER_CD1.get()}) {
            var flower = (LegacyNtmFlowerBlock) block;
            assertTrue(!flower.isValidBonemealTarget(level, pos, flower.defaultBlockState(), false), "willow requires water");
        }
        level.setBlock(pos.below().east(), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
        for (Block block : new Block[] {ModBlocks.PLANT_FLOWER_CD0.get(), ModBlocks.PLANT_FLOWER_CD1.get()}) {
            var flower = (LegacyNtmFlowerBlock) block;
            assertTrue(flower.isValidBonemealTarget(level, pos, flower.defaultBlockState(), false), "water permits willow growth");
            flower.performBonemeal(level, level.random, pos, flower.defaultBlockState());
        }
        requirePair(level, pos, ModBlocks.PLANT_TALL_CD2.get());
        var cd2 = (LegacyTallPlantBlock) ModBlocks.PLANT_TALL_CD2.get();
        cd2.performBonemeal(level, level.random, pos.above(), level.getBlockState(pos.above()));
        requirePair(level, pos, ModBlocks.PLANT_TALL_CD3.get());
        var cd3 = (LegacyTallPlantBlock) ModBlocks.PLANT_TALL_CD3.get();
        level.setBlock(pos.below(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
        assertTrue(!cd3.isValidBonemealTarget(level, pos, level.getBlockState(pos), false), "CD3 needs contaminated soil");
        level.setBlock(pos.below(), ModBlocks.legacyBlock("dirt_dead").get().defaultBlockState(), Block.UPDATE_ALL);
        assertTrue(cd3.isValidBonemealTarget(level, pos.above(), level.getBlockState(pos.above()), false), "upper CD3 shares root soil");
        cd3.performBonemeal(level, level.random, pos.above(), level.getBlockState(pos.above()));
        requirePair(level, pos, ModBlocks.PLANT_TALL_CD4.get());
        assertTrue(level.getBlockState(pos.below()).is(Blocks.DIRT), "mature willow consumes contaminated soil");
        assertTrue(!((LegacyTallPlantBlock) ModBlocks.PLANT_TALL_CD4.get())
                .isValidBonemealTarget(level, pos, level.getBlockState(pos), false), "CD4 is terminal");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "legacySurfacePlants")
    public static void everyTallHarvestKeepsSeedlingsAndBothHalfLoot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 5, 3));
        level.setBlock(pos.below(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
        for (var entry : ModBlocks.PLANT_TALL_BLOCKS) {
            var plant = (LegacyTallPlantBlock) entry.get();
            Block flower = plant.kind() == LegacyTallPlantBlock.Kind.WEED
                    ? ModBlocks.PLANT_FLOWER_WEED.get() : ModBlocks.PLANT_FLOWER_CD0.get();
            for (DoubleBlockHalf half : DoubleBlockHalf.values()) {
                BlockState state = plant.defaultBlockState().setValue(LegacyTallPlantBlock.HALF, half);
                List<ItemStack> loot = Block.getDrops(state, level, pos, null);
                assertTrue(count(loot, flower.asItem()) == 1, "each half yields one source flower: " + entry.getId());
                int leaves = count(loot, ModItems.legacyItem("plant_item_mustardwillow").get());
                boolean matureTop = plant.kind() == LegacyTallPlantBlock.Kind.CD4 && half == DoubleBlockHalf.UPPER;
                assertTrue(matureTop ? leaves >= 3 && leaves <= 6 : leaves == 0, "only mature top yields 3-6 leaves");
            }
            LegacyTallPlantBlock.placePair(level, pos, plant);
            level.destroyBlock(pos.above(), true);
            assertTrue(level.getBlockState(pos).is(flower), "automated top harvest retains source seedling");
            LegacyTallPlantBlock.placePair(level, pos, plant);
            var creative = helper.makeMockPlayer();
            plant.playerWillDestroy(level, pos.above(), level.getBlockState(pos.above()), creative);
            level.removeBlock(pos.above(), false);
            assertTrue(level.getBlockState(pos).is(flower), "creative top cuts also retain source seedling");
            for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2))) item.discard();
            LegacyTallPlantBlock.placePair(level, pos, plant);
            BlockState lower = level.getBlockState(pos);
            var survival = helper.makeMockSurvivalPlayer();
            plant.playerWillDestroy(level, pos, lower, survival);
            level.removeBlock(pos, false);
            plant.playerDestroy(level, survival, pos, lower, null, ItemStack.EMPTY);
            List<ItemStack> actual = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2))
                    .stream().map(ItemEntity::getItem).toList();
            assertTrue(count(actual, flower.asItem()) == 2, "whole-plant player harvest yields both source flowers exactly once");
            assertTrue(level.isEmptyBlock(pos) && level.isEmptyBlock(pos.above()), "whole harvest leaves no orphan");
            for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2))) item.discard();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "legacySurfacePlants")
    public static void glowingMushroomCaveSurvivalAndHugeGeometry(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(7, 6, 7));
        var mush = (GlowingMushBlock) ModBlocks.MUSH.get();
        for (Block soil : new Block[] {Blocks.STONE, Blocks.DIRT, ModBlocks.WASTE_EARTH.get(), ModBlocks.WASTE_MYCELIUM.get(),
                ModBlocks.WASTE_TRINITITE.get(), ModBlocks.WASTE_TRINITITE_RED.get(), ModBlocks.legacyBlock("block_waste").get(),
                ModBlocks.legacyBlock("block_waste_painted").get(), ModBlocks.legacyBlock("block_waste_vitrified").get()}) {
            level.setBlock(pos.below(), soil.defaultBlockState(), Block.UPDATE_ALL);
            assertTrue(mush.defaultBlockState().canSurvive(level, pos), "Cave mushroom supports source substrate: " + soil);
        }
        level.setBlock(pos.below(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        assertTrue(!mush.defaultBlockState().canSurvive(level, pos), "mushroom cannot float");
        level.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(pos, mush.defaultBlockState(), Block.UPDATE_ALL);
        mush.performBonemeal(level, level.random, pos, mush.defaultBlockState());
        int caps = 0;
        int stems = 0;
        for (BlockPos scan : BlockPos.betweenClosed(pos.offset(-4, 0, -4), pos.offset(4, 10, 4))) {
            if (level.getBlockState(scan).is(ModBlocks.MUSH_BLOCK.get())) caps++;
            if (level.getBlockState(scan).is(ModBlocks.MUSH_BLOCK_STEM.get())) stems++;
        }
        assertTrue(caps == 339 && stems == 8, "source huge mushroom has 339 cap cells and 8 overwritten stem cells");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "legacySurfacePlants")
    public static void deepReedBoundsFollowWaterAndDropStick(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 45, 3));
        for (int depth = 1; depth <= 35; depth++) level.setBlock(pos.below(depth), Blocks.WATER.defaultBlockState(), 2);
        level.setBlock(pos, ModBlocks.PLANT_REEDS.get().defaultBlockState(), Block.UPDATE_ALL);
        var reeds = (LegacyReedsBlockEntity) level.getBlockEntity(pos);
        assertTrue(reeds != null && reeds.waterDepth() == 35, "water reeds must span section boundaries");
        assertTrue(reeds.getRenderBoundingBox().minY == pos.getY() - 35 && reeds.getRenderBoundingBox().maxY == pos.getY() + 1,
                "finite render bounds include the entire source water stem");
        List<ItemStack> drops = Block.getDrops(level.getBlockState(pos), level, pos, reeds);
        assertTrue(count(drops, net.minecraft.world.item.Items.STICK) == 1, "ordinary reeds harvest one stick");
        level.setBlock(pos.below(12), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        assertTrue(reeds.waterDepth() == 11 && reeds.getRenderBoundingBox().minY == pos.getY() - 11,
                "render bounds track changed water depth");
        level.setBlock(pos.below(12), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
        assertTrue(reeds.crossesSection() && reeds.waterDepth() == 35, "restored stem crosses section");
        BlockPos flowingPos = pos.below(17);
        var flowing = Blocks.WATER.defaultBlockState().setValue(net.minecraft.world.level.block.LiquidBlock.LEVEL, 5);
        level.setBlock(flowingPos, flowing, Block.UPDATE_CLIENTS);
        assertTrue(reeds.waterDepth() == 35 && reeds.waterStateForLight(flowingPos) == flowing,
                "flowing water keeps its own light state and does not interrupt the stem");
        level.setBlock(flowingPos, Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
        assertTrue(reeds.waterStateForLight(flowingPos) == Blocks.WATER.defaultBlockState(),
                "water state must follow a change even if the column length stays fixed");
        int boundary = (pos.getY() & 15) + 1;
        if (boundary > 1) {
            level.setBlock(pos.below(boundary), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            assertTrue(!reeds.crossesSection() && reeds.waterDepth() == boundary - 1,
                    "a stem ending at the section floor remains local");
            level.setBlock(pos.below(boundary), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
            assertTrue(reeds.crossesSection(), "water across the first border restores global membership");
        }
        helper.succeed();
    }

    private static void assertNoReedLoot(ServerLevel level, BlockPos pos) {
        assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(0.5D),
                item -> item.getItem().is(net.minecraft.world.item.Items.STICK)).isEmpty(),
                "loss of reed support must not harvest a stick");
    }

    private static int count(List<ItemStack> drops, net.minecraft.world.item.Item item) {
        return drops.stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "legacySurfacePlants")
    public static void naturalGrowthKeepsBothRandomGatesAndBonemealContracts(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 5, 3));
        level.setBlock(pos.below(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
        var weed = (LegacyNtmFlowerBlock) ModBlocks.PLANT_FLOWER_WEED.get();
        for (int seed : new int[] {0, 4098, 4096}) {
            level.removeBlock(pos.above(), false);
            level.setBlock(pos, weed.defaultBlockState(), Block.UPDATE_ALL);
            weed.randomTick(weed.defaultBlockState(), level, pos, RandomSource.create(seed));
            // Independent java.util.Random source values: 0=.73096776; 4098=.09807205/nextInt(3)=2;
            // 4096=.09789288/nextInt(3)=0. Neither the float gate nor the extra tick gate may disappear.
            if (seed == 4096) requirePair(level, pos, ModBlocks.PLANT_TALL_WEED.get());
            else assertTrue(level.getBlockState(pos).is(weed), "natural growth retains both source RNG gates");
        }
        level.removeBlock(pos.above(), false);
        for (var entry : ModBlocks.PLANT_FLOWER_BLOCKS.subList(0, 3)) {
            var flower = (LegacyNtmFlowerBlock) entry.get();
            level.setBlock(pos, flower.defaultBlockState(), Block.UPDATE_ALL);
            flower.randomTick(flower.defaultBlockState(), level, pos, RandomSource.create(4096));
            assertTrue(level.getBlockState(pos).is(flower), "non-growing flowers do not multiply on random ticks");
            assertTrue(flower.isValidBonemealTarget(level, pos, flower.defaultBlockState(), false)
                    && flower.isBonemealSuccess(level, RandomSource.create(0), pos, flower.defaultBlockState()),
                    "non-growing flowers accept bonemeal with source 100% success");
            flower.performBonemeal(level, level.random, pos, flower.defaultBlockState());
            var actual = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2)).stream().map(ItemEntity::getItem).toList();
            assertTrue(count(actual, flower.asItem()) == 1 && level.getBlockState(pos).is(flower),
                    "bonemeal duplicates one source flower while retaining the planted block");
            for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2))) item.discard();
        }
        var cd0 = (LegacyNtmFlowerBlock) ModBlocks.PLANT_FLOWER_CD0.get();
        level.setBlock(pos, cd0.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(pos.below().east(), Blocks.OAK_SLAB.defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED, true), Block.UPDATE_ALL);
        assertTrue(!cd0.isValidBonemealTarget(level, pos, cd0.defaultBlockState(), false),
                "waterlogged wood is not legacy Material.water");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "legacySurfacePlants")
    public static void shippedPlantFeaturesPlaceOnSurfaceAndRespectImpact(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var registry = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE);
        var data = com.hbm.ntm.world.saveddata.TomImpactSavedData.forWorld(level);
        boolean previous = data.impact;
        BlockPos origin = helper.absolutePos(new BlockPos(1, 0, 1)).atY(level.getMaxBuildHeight() - 16);
        // Source offsets (+8..23 then +/-7) fit this flat surface above the empty-template barrier.
        try {
            for (String id : CONFIGURED_FEATURES) {
                boolean reeds = id.contains("reeds");
                for (BlockPos cell : BlockPos.betweenClosed(origin.offset(0, -1, 0), origin.offset(39, -1, 39))) {
                    level.setBlock(cell, (reeds ? Blocks.WATER : Blocks.DIRT).defaultBlockState(), 2);
                    level.setBlock(cell.above(), Blocks.AIR.defaultBlockState(), 2);
                }
                var key = new ResourceLocation(HbmNtm.MOD_ID, id);
                var feature = registry.get(key);
                var placed = level.registryAccess().registryOrThrow(Registries.PLACED_FEATURE).get(key);
                assertTrue(placed != null && placed.feature().value() == feature && placed.placement().size() == 2
                                && placed.placement().get(0) instanceof HeightmapPlacement
                                && placed.placement().get(1) instanceof BiomeFilter,
                        "biome must be checked at the surface before legacy scatter: " + id);
                var context = new PlacementContext(level, level.getChunkSource().getGenerator(), java.util.Optional.of(placed));
                var random = RandomSource.create(41L);
                var surface = placed.placement().get(0).getPositions(context, random,
                        origin.atY(level.getMinBuildHeight())).toList();
                assertTrue(surface.equals(List.of(origin)) && random.nextLong() == RandomSource.create(41L).nextLong(),
                        "surface biome lookup preserves origin X/Z and random stream: " + id);
                if (reeds) {
                    var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
                    boolean river = id.endsWith("_river");
                    for (var biome : List.of(Biomes.RIVER,
                            Biomes.FROZEN_RIVER, Biomes.BEACH,
                            Biomes.SNOWY_BEACH, Biomes.PLAINS)) {
                        boolean eligible = river
                                ? biome == Biomes.RIVER || biome == Biomes.FROZEN_RIVER
                                : biome == Biomes.BEACH || biome == Biomes.SNOWY_BEACH;
                        assertTrue(biomes.getOrThrow(biome).getGenerationSettings().hasFeature(placed) == eligible,
                                "registered reed biome membership " + id + " / " + biome.location());
                    }
                }
                int chance = switch (id) {
                    case "legacy_flower_foxglove" -> 16;
                    case "legacy_flower_weed" -> 64;
                    case "legacy_reeds_river" -> 4;
                    default -> 8;
                };
                long seed = 0;
                while (RandomSource.create(seed).nextInt(chance) != 0) seed++;
                data.impact = true;
                assertTrue(!feature.place(level, level.getChunkSource().getGenerator(), RandomSource.create(seed), origin),
                        "TOM impact suppresses shipped surface feature " + id);
                data.impact = false;
                if (reeds) {
                    assertTrue(!feature.place(level, level.getChunkSource().getGenerator(), RandomSource.create(0L), origin),
                            "failed river/beach chance must not plant reeds");
                    var config = (com.hbm.ntm.worldgen.LegacyReedPatchFeature.Configuration) feature.config();
                    assertTrue(config.chance() == chance, "reed chance denominator " + id);
                }
                var scatter = RandomSource.create(seed);
                assertTrue(feature.place(level, level.getChunkSource().getGenerator(), scatter, origin),
                        "shipped configured feature really places a surface plant: " + id);
                if (reeds) {
                    java.util.Random reference = new java.util.Random(seed);
                    reference.nextInt(chance);
                    reference.nextInt(16);
                    reference.nextInt(16);
                    for (int attempt = 0; attempt < 64; attempt++) {
                        reference.nextInt(8); reference.nextInt(8);
                        reference.nextInt(4); reference.nextInt(4);
                        reference.nextInt(8); reference.nextInt(8);
                    }
                    assertTrue(scatter.nextLong() == reference.nextLong(), "legacy reed patch runs 64 scatter attempts");
                }
                int planted = 0;
                for (BlockPos cell : BlockPos.betweenClosed(origin, origin.offset(39, 0, 39))) {
                    BlockState state = level.getBlockState(cell);
                    if (state.getBlock() instanceof LegacyNtmFlowerBlock || state.is(ModBlocks.PLANT_REEDS.get())) planted++;
                }
                assertTrue(planted > 0 && planted <= 64, "source 64 attempts remain bounded and use surface Y");
            }
        } finally {
            data.impact = previous;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "legacySurfaceHeight")
    public static void plantFeaturesIgnoreTransparentRoofAndStaleGenerationHeight(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var registry = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE);
        var data = com.hbm.ntm.world.saveddata.TomImpactSavedData.forWorld(level);
        boolean previous = data.impact;
        BlockPos origin = helper.absolutePos(new BlockPos(1, 0, 1)).atY(level.getMaxBuildHeight() - 16);
        try {
            data.impact = false;
            for (String id : CONFIGURED_FEATURES) {
                boolean reeds = id.contains("reeds");
                // Prime the generation-only heightmap before modifying the live surface.
                for (int x = 0; x < 40; x++) for (int z = 0; z < 40; z++)
                    level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG,
                            origin.getX() + x, origin.getZ() + z);
                for (BlockPos cell : BlockPos.betweenClosed(origin, origin.offset(39, 0, 39))) {
                    level.setBlock(cell.below(), (reeds ? Blocks.WATER : Blocks.DIRT).defaultBlockState(), 2);
                    for (int y = 0; y <= 8; y++) level.setBlock(cell.above(y), Blocks.AIR.defaultBlockState(), 2);
                    level.setBlock(cell.above(8), Blocks.GLASS.defaultBlockState(), 2);
                }
                BlockPos sample = origin.offset(16, 0, 16);
                helper.assertTrue(level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,
                        sample.getX(), sample.getZ()) > sample.getY(), "Modern surface sees the transparent roof");
                helper.assertTrue(com.hbm.ntm.world.WorldUtil.legacyGetHeightValue(
                        (net.minecraft.world.level.LevelReader) level, sample.getX(), sample.getZ()) == sample.getY(),
                        "Legacy opacity height sees soil/water under glass");
                int chance = switch (id) {
                    case "legacy_flower_foxglove" -> 16;
                    case "legacy_flower_weed" -> 64;
                    case "legacy_reeds_river" -> 4;
                    default -> 8;
                };
                long seed = 0;
                while (RandomSource.create(seed).nextInt(chance) != 0) seed++;
                helper.assertTrue(registry.get(new ResourceLocation(HbmNtm.MOD_ID, id)).place(level,
                        level.getChunkSource().getGenerator(), RandomSource.create(seed), origin),
                        "Source feature uses opacity height under a transparent roof: " + id);
            }
        } finally { data.impact = previous; }
        helper.succeed();
    }

    private static void requirePair(ServerLevel level, BlockPos pos, Block plant) {
        BlockState lower = level.getBlockState(pos);
        BlockState upper = level.getBlockState(pos.above());
        assertTrue(lower.is(plant) && upper.is(plant) && lower.getValue(LegacyTallPlantBlock.HALF) == DoubleBlockHalf.LOWER
                && upper.getValue(LegacyTallPlantBlock.HALF) == DoubleBlockHalf.UPPER,
                "growth must install a matching pair without neighbor-update losses: " + plant);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "legacySurfacePlants")
    public static void autosawHarvestsAllPlantsAndSkipsOnlyImmatureWillowTops(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 5, 3));
        var saw = new com.hbm.ntm.blockentity.AutosawBlockEntity(pos.east(4), ModBlocks.MACHINE_AUTOSAW.get().defaultBlockState());
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2))) item.discard();
        var cut = saw.getClass().getDeclaredMethod("tryCutBlock", net.minecraft.world.level.Level.class, BlockPos.class);
        var target = saw.getClass().getDeclaredMethod("isSawTarget", BlockState.class);
        cut.setAccessible(true);
        target.setAccessible(true);
        level.setBlock(pos.below(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
        for (var entry : ModBlocks.PLANT_TALL_BLOCKS) {
            var plant = (LegacyTallPlantBlock) entry.get();
            LegacyTallPlantBlock.placePair(level, pos, plant);
            BlockState top = level.getBlockState(pos.above());
            boolean harvest = plant.kind() == LegacyTallPlantBlock.Kind.WEED || plant.kind() == LegacyTallPlantBlock.Kind.CD4;
            assertTrue((boolean) target.invoke(saw, top) == harvest && (boolean) cut.invoke(saw, level, pos.above()) == harvest,
                    "autosaw detection and blade agree on willow maturity");
            if (harvest) assertTrue(level.getBlockState(pos).is(plant.kind() == LegacyTallPlantBlock.Kind.WEED
                    ? ModBlocks.PLANT_FLOWER_WEED.get() : ModBlocks.PLANT_FLOWER_CD0.get()), "autosaw retains root seedling");
            else requirePair(level, pos, plant);
            assertTrue((boolean) target.invoke(saw, plant.defaultBlockState()), "legacy lower halves are not in the upper-only ignore list");
        }
        level.removeBlock(pos.above(), false);
        for (var entry : ModBlocks.PLANT_FLOWER_BLOCKS) {
            level.setBlock(pos, entry.get().defaultBlockState(), Block.UPDATE_ALL);
            assertTrue((boolean) target.invoke(saw, level.getBlockState(pos)) && (boolean) cut.invoke(saw, level, pos),
                    "autosaw harvests every short flower");
        }
        level.setBlock(pos, ModBlocks.MUSH.get().defaultBlockState(), Block.UPDATE_ALL);
        assertTrue((boolean) cut.invoke(saw, level, pos), "autosaw harvests glowing mushrooms");
        for (Block giantPart : new Block[] {ModBlocks.MUSH_BLOCK.get(), ModBlocks.MUSH_BLOCK_STEM.get()}) {
            level.setBlock(pos, giantPart.defaultBlockState(), Block.UPDATE_ALL);
            assertTrue((boolean) target.invoke(saw, level.getBlockState(pos)) && (boolean) cut.invoke(saw, level, pos)
                    && level.isEmptyBlock(pos), "huge mushroom parts retain legacy Material.plants crop harvesting");
        }
        assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2)).isEmpty(),
                "autosaw plant harvests enter the internal inventory without world drops");
        saw.getDrops();
        level.setBlock(pos.below(), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(pos, ModBlocks.PLANT_REEDS.get().defaultBlockState(), Block.UPDATE_ALL);
        assertTrue((boolean) target.invoke(saw, level.getBlockState(pos)) && (boolean) cut.invoke(saw, level, pos),
                "renderer-only reed block entity must not hide legacy plant material from the autosaw");
        var drops = java.util.stream.IntStream.range(0, saw.getItems().getSlots())
                .mapToObj(slot -> saw.getItems().getStackInSlot(slot)).toList();
        assertTrue(level.isEmptyBlock(pos) && count(drops, net.minecraft.world.item.Items.STICK) == 1, "autosaw reeds yield exactly one stick");
        assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2)).isEmpty(),
                "autosaw reed output stays inside the machine");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "legacySurfacePlants")
    public static void autosawNearTargetsRequireBladeReachAndYawWrapsSmoothly(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        BlockPos machinePos = helper.absolutePos(new BlockPos(3, 20, 3));
        var saw = new com.hbm.ntm.blockentity.AutosawBlockEntity(machinePos,
                ModBlocks.MACHINE_AUTOSAW.get().defaultBlockState());
        var yaw = saw.getClass().getDeclaredField("yaw");
        var previousYaw = saw.getClass().getDeclaredField("lastYaw");
        var reachable = saw.getClass().getDeclaredMethod("canBladeReach", BlockPos.class, BlockPos.class);
        var findTarget = saw.getClass().getDeclaredMethod("findTargetInSweep", net.minecraft.world.level.Level.class, BlockPos.class);
        yaw.setAccessible(true);
        previousYaw.setAccessible(true);
        reachable.setAccessible(true);
        findTarget.setAccessible(true);
        for (BlockPos cell : BlockPos.betweenClosed(machinePos.offset(-9, 1, -9), machinePos.offset(9, 1, 9))) {
            level.setBlock(cell, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        // At the inner edge, the angular search cone alone can see a target before the blade can touch it.
        int[][] cases = {{116, 2, 1, 0}, {118, 2, 1, 1}, {135, 2, 2, 1}, {0, 0, -3, 1}};
        for (int[] sample : cases) {
            BlockPos target = machinePos.offset(sample[1], 1, sample[2]);
            level.setBlock(target, Blocks.OAK_LOG.defaultBlockState(), Block.UPDATE_CLIENTS);
            yaw.setFloat(saw, sample[0]);
            boolean expected = sample[3] != 0;
            assertTrue((boolean) reachable.invoke(saw, machinePos, target) == expected,
                    "near target must match the actual blade footprint at yaw=" + sample[0]);
            assertTrue((boolean) findTarget.invoke(saw, level, machinePos) == expected,
                    "search must reject unreachable inner targets at yaw=" + sample[0]);
            level.setBlock(target, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        previousYaw.setFloat(saw, 359.0F);
        yaw.setFloat(saw, 0.0F);
        assertTrue(Math.abs(saw.getYaw(0.5F) - 359.5F) < 0.0001F,
                "359 to 0 interpolates forward through the nearby wrap boundary");
        previousYaw.setFloat(saw, 0.0F);
        yaw.setFloat(saw, 359.0F);
        assertTrue(Math.abs(saw.getYaw(0.5F) + 0.5F) < 0.0001F,
                "0 to 359 interpolates backward through the nearby wrap boundary");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "legacySurfacePlants")
    public static void autosawTreeHarvestPreservesExactLootAndReplantsWithoutOverflowLoss(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        BlockPos machinePos = helper.absolutePos(new BlockPos(3, 20, 3));
        BlockPos root = machinePos.east(5);
        AABB harvestArea = new AABB(root).inflate(3.0D);
        var manager = level.getServer().getLootData();
        var tablesField = java.util.Arrays.stream(net.minecraft.world.level.storage.loot.LootDataManager.class.getDeclaredFields())
                .filter(field -> java.util.Map.class.isAssignableFrom(field.getType())
                        && field.getGenericType().getTypeName().contains("LootDataId"))
                .findFirst().orElseThrow();
        tablesField.setAccessible(true);
        @SuppressWarnings("unchecked")
        var previousTables = (java.util.Map<net.minecraft.world.level.storage.loot.LootDataId<?>, Object>) tablesField.get(manager);
        var leavesKey = new net.minecraft.world.level.storage.loot.LootDataId<>(
                net.minecraft.world.level.storage.loot.LootDataType.TABLE, Blocks.OAK_LEAVES.getLootTable());
        var exactLeaves = net.minecraft.world.level.storage.loot.LootTable.lootTable()
                .withPool(net.minecraft.world.level.storage.loot.LootPool.lootPool().add(
                        net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(net.minecraft.world.item.Items.DIAMOND)
                                .apply(net.minecraft.world.level.storage.loot.functions.SetItemCountFunction.setCount(
                                        net.minecraft.world.level.storage.loot.providers.number.ConstantValue.exactly(3)))))
                .withPool(net.minecraft.world.level.storage.loot.LootPool.lootPool().add(
                        net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(net.minecraft.world.item.Items.OAK_SAPLING)
                                .apply(net.minecraft.world.level.storage.loot.functions.SetItemCountFunction.setCount(
                                        net.minecraft.world.level.storage.loot.providers.number.ConstantValue.exactly(2)))))
                .build();
        var changedTables = new java.util.HashMap<>(previousTables);
        changedTables.put(leavesKey, exactLeaves);
        try {
            for (int overflow = 0; overflow < 2; overflow++) {
                tablesField.set(manager, java.util.Collections.unmodifiableMap(changedTables));
                for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, harvestArea)) item.discard();
                for (BlockPos cell : BlockPos.betweenClosed(root.offset(-1, 0, -1), root.offset(1, 4, 1))) {
                    level.setBlock(cell, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                level.setBlock(root.below(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
                for (int y = 0; y < 3; y++) level.setBlock(root.above(y), Blocks.OAK_LOG.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(root.above(3), Blocks.OAK_LEAVES.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true), Block.UPDATE_ALL);
                level.setBlock(machinePos, ModBlocks.MACHINE_AUTOSAW.get().defaultBlockState(), Block.UPDATE_ALL);
                var saw = (com.hbm.ntm.blockentity.AutosawBlockEntity) level.getBlockEntity(machinePos);
                assertTrue(saw != null, "tree test uses a placed automatic saw");
                var expected = new java.util.ArrayList<ItemStack>();
                for (int y = 0; y < 4; y++) {
                    BlockPos cell = root.above(y);
                    expected.addAll(Block.getDrops(level.getBlockState(cell), level, cell, level.getBlockEntity(cell)));
                }
                assertTrue(count(expected, Blocks.OAK_LOG.asItem()) == 3
                        && count(expected, net.minecraft.world.item.Items.DIAMOND) == 3
                        && count(expected, net.minecraft.world.item.Items.OAK_SAPLING) == 2,
                        "current tree loot oracle contains all three logs and the exact leaf output");
                if (overflow != 0) {
                    for (int slot = 0; slot < 23; slot++) saw.getItems().setStackInSlot(slot, new ItemStack(Blocks.DIRT, 64));
                    saw.getItems().setStackInSlot(23, new ItemStack(Blocks.OAK_LOG, 63));
                }
                var fell = saw.getClass().getDeclaredMethod("fellTree", net.minecraft.world.level.Level.class, BlockPos.class);
                fell.setAccessible(true);
                fell.invoke(saw, level, root.above());
                var replant = saw.getClass().getDeclaredMethod("replant", net.minecraft.world.level.Level.class);
                replant.setAccessible(true);
                for (int tick = 0; tick < 160; tick++) replant.invoke(saw, level);
                assertTrue(level.getBlockState(root).is(Blocks.OAK_SAPLING),
                        "harvesting the second trunk block replants the root using one actual leaf drop");
                for (int y = 1; y < 4; y++) assertTrue(level.isEmptyBlock(root.above(y)), "the complete selected tree is harvested");
                assertTrue(level.getEntitiesOfClass(ItemEntity.class, harvestArea).isEmpty(), "tree loot never spills into the world");
                var saved = saw.saveWithoutMetadata();
                if (overflow != 0) {
                    var pending = saved.getList("HarvestPending", net.minecraft.nbt.Tag.TAG_COMPOUND);
                    int pendingCount = 0;
                    for (int index = 0; index < pending.size(); index++) pendingCount += ItemStack.of(pending.getCompound(index)).getCount();
                    assertTrue(pendingCount == 6, "one spare log space retains two logs, three leaf items and one excess sapling as persistent overflow");
                    // A later loot reload cannot change items already harvested and awaiting output space.
                    var afterHarvestTables = new java.util.HashMap<>(changedTables);
                    afterHarvestTables.put(leavesKey, net.minecraft.world.level.storage.loot.LootTable.EMPTY);
                    tablesField.set(manager, java.util.Collections.unmodifiableMap(afterHarvestTables));
                    saw.load(saved);
                }
                var bottom = saw.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER,
                        net.minecraft.core.Direction.DOWN).orElseThrow(IllegalStateException::new);
                var exported = new java.util.ArrayList<ItemStack>();
                for (int pass = 0; pass < 4; pass++) {
                    for (int slot = 0; slot < bottom.getSlots(); slot++) {
                        ItemStack stack = bottom.extractItem(slot, 64, false);
                        if (!stack.isEmpty()) exported.add(stack);
                    }
                }
                assertTrue(count(exported, Blocks.OAK_LOG.asItem()) == 3 + (overflow != 0 ? 63 : 0),
                        "all three harvested logs survive storage and export exactly once");
                assertTrue(count(exported, net.minecraft.world.item.Items.DIAMOND) == 3,
                        "leaf loot survives overflow, save/load and a later loot-table change without rerolling");
                assertTrue(count(exported, Blocks.DIRT.asItem()) == (overflow != 0 ? 23 * 64 : 0), "existing inventory is conserved");
                assertTrue(count(exported, Blocks.OAK_SAPLING.asItem()) == 1
                        && exported.stream().mapToInt(ItemStack::getCount).sum() == 7 + (overflow != 0 ? 23 * 64 + 63 : 0),
                        "one of the two harvested saplings is planted and only the excess becomes output");
                assertTrue(saw.getDrops().isEmpty(), "export drains both the 24 slots and saved overflow without duplicate leftovers");
                assertTrue(level.getEntitiesOfClass(ItemEntity.class, harvestArea).isEmpty(), "overflow export creates no world items");
                level.removeBlock(machinePos, false);
            }
        } finally {
            tablesField.set(manager, previousTables);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "legacySurfacePlants")
    public static void mushroomSpreadRetainsSourceAxesAndThreePlantDensityCap(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // This source intentionally swaps world Y/Z. The full-suite layout's Z can
        // exceed build height, so keep both axes in range without altering production.
        BlockPos root = new BlockPos(helper.absolutePos(new BlockPos(3, 0, 3)).getX(),
                level.getMaxBuildHeight() - 16, level.getMaxBuildHeight() - 48);
        var mush = (GlowingMushBlock) ModBlocks.MUSH.get();
        level.setBlock(root.below(), Blocks.STONE.defaultBlockState(), 2);
        level.setBlock(root, mush.defaultBlockState(), 2);
        // BlockMush's actual source reads candidate Y from z and candidate Z from y.
        // Independent source seed 60: nextInt(25)=0, four walks end at (x-2,z,y+3).
        BlockPos plane = new BlockPos(root.getX(), root.getZ(), root.getY());
        for (BlockPos cell : BlockPos.betweenClosed(plane.offset(-8, 0, -8), plane.offset(8, 0, 8))) {
            level.setBlock(cell.below(), ModBlocks.WASTE_TRINITITE.get().defaultBlockState(), 2);
            level.setBlock(cell, Blocks.AIR.defaultBlockState(), 2);
        }
        BlockPos expected = plane.offset(-2, 0, 3);
        mush.randomTick(mush.defaultBlockState(), level, root, RandomSource.create(60));
        assertTrue(level.getBlockState(expected).is(mush), "source mushroom spread retains actual coordinate and random-call order");
        level.removeBlock(expected, false);
        for (int delta : new int[] {-3, 0, 3}) level.setBlock(plane.offset(delta, 0, delta), mush.defaultBlockState(), 2);
        mush.randomTick(mush.defaultBlockState(), level, root, RandomSource.create(60));
        assertTrue(level.isEmptyBlock(expected), "three mushrooms in the source density scan suppress further spread");
        helper.succeed();
    }
}
