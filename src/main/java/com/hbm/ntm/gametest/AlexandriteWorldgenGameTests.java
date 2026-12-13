package com.hbm.ntm.gametest;

import com.hbm.config.WorldConfig;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModFeatures;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.worldgen.LegacyOreSetFeature;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockMatchTest;
import net.minecraft.world.level.levelgen.structure.templatesystem.RuleTest;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Checks the shipped worldgen chain and calls the actual rare ore entry, without increasing its gameplay rate. */
@PrefixGameTestTemplate(false)
public final class AlexandriteWorldgenGameTests {
    private AlexandriteWorldgenGameTests() { }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "alexandriteWorldgen")
    public static void alexandriteHasLiveBiomeFeatureAndGeneratesBothHostVariants(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var id = new ResourceLocation(HbmNtm.MOD_ID, "legacy_overworld_ores");
        var configured = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).get(id);
        var placed = level.registryAccess().registryOrThrow(Registries.PLACED_FEATURE).get(id);
        check(configured != null && configured.feature() == ModFeatures.LEGACY_ORE_SET.get(),
                "shipped configured feature resolves to registered ore runtime");
        check(placed != null && placed.feature().value() == configured, "shipped placed feature points to configured ore set");
        int biomes = 0;
        for (var biome : level.registryAccess().registryOrThrow(Registries.BIOME).getTagOrEmpty(BiomeTags.IS_OVERWORLD)) {
            var steps = biome.value().getGenerationSettings().features();
            int stage = GenerationStep.Decoration.UNDERGROUND_ORES.ordinal();
            check(steps.size() > stage && steps.get(stage).stream().anyMatch(holder -> holder.value() == placed),
                    "actual biome modifier injects underground ore feature: " + biome.unwrapKey());
            biomes++;
        }
        check(biomes > 0, "overworld biome tag is loaded");
        Class<?> type = LegacyOreSetFeature.class;
        var entriesField = type.getDeclaredField("OVERWORLD"); entriesField.setAccessible(true);
        Object entry = null;
        for (Object candidate : (List<?>) entriesField.get(null)) {
            var name = candidate.getClass().getDeclaredMethod("blockName"); name.setAccessible(true);
            if ("ore_alexandrite".equals(name.invoke(candidate))) entry = candidate;
        }
        check(entry != null, "alexandrite participates in actual overworld ore entry list");
        var method = type.getDeclaredMethod("placeEntry", FeaturePlaceContext.class, entry.getClass()); method.setAccessible(true);
        var mapY = type.getDeclaredMethod("mapLegacyOreY", WorldGenLevel.class, int.class); mapY.setAccessible(true);
        for (int oldY = 10; oldY < 15; oldY++) {
            int expected = level.getMinBuildHeight() + (int) Math.floor(oldY / 127.0D * (level.getHeight() - 1));
            check((int) mapY.invoke(null, level, oldY) == expected, "recorded modern vertical mapping includes negative height");
        }
        var feature = (LegacyOreSetFeature) ModFeatures.LEGACY_ORE_SET.get();
        var config = new LegacyOreSetFeature.Configuration("overworld");
        BlockPos origin = helper.absolutePos(new BlockPos(96, 0, 96));
        int minY = (int) mapY.invoke(null, level, 10) - 4;
        int maxY = (int) mapY.invoke(null, level, 14) + 2;
        List<BlockPos> cells = new ArrayList<>();
        List<BlockState> previous = new ArrayList<>();
        for (BlockPos cell : BlockPos.betweenClosed(new BlockPos(origin.getX() + 5, minY, origin.getZ() + 5),
                new BlockPos(origin.getX() + 26, maxY, origin.getZ() + 26))) {
            BlockPos copy = cell.immutable(); cells.add(copy); previous.add(level.getBlockState(copy));
        }
        int savedRarity = WorldConfig.alexandriteSpawn;
        int veins = 0;
        try {
            WorldConfig.alexandriteSpawn = 100;
            for (boolean deepslate : new boolean[] {false, true}) {
                BlockState host = (deepslate ? Blocks.DEEPSLATE : Blocks.STONE).defaultBlockState();
                Block expected = ModBlocks.legacyBlock(deepslate ? "deepslate_ore_alexandrite" : "ore_alexandrite").get();
                cells.forEach(cell -> level.setBlock(cell, host, Block.UPDATE_NONE));
                int attempts = 0, generated = 0;
                for (long seed = 0; attempts < 16 && seed < 20000; seed++) {
                    if (RandomSource.create(seed).nextInt(100) != 0) continue;
                    attempts++;
                    var context = new FeaturePlaceContext<>(Optional.of(configured), level,
                            level.getChunkSource().getGenerator(), RandomSource.create(seed), origin, config);
                    boolean result = (boolean) method.invoke(feature, context, entry);
                    int count = 0;
                    for (BlockPos cell : cells) if (level.getBlockState(cell).is(expected)) {
                        count++; level.setBlock(cell, host, Block.UPDATE_NONE);
                    }
                    check(result == (count > 0), "actual feature result agrees with placed host-specific ore blocks");
                    if (result) generated++;
                }
                check(attempts == 16 && generated > 0, "default 1/100 rare entry really generates " + expected);
                veins += generated;
            }
            for (int disabled : new int[] {0, -1}) {
                WorldConfig.alexandriteSpawn = disabled;
                var random = RandomSource.create(74); var oracle = RandomSource.create(74);
                check(!(boolean) method.invoke(feature, new FeaturePlaceContext<>(Optional.of(configured), level,
                        level.getChunkSource().getGenerator(), random, origin, config), entry), "nonpositive source rarity disables generation");
                check(random.nextLong() == oracle.nextLong(), "disabled generation consumes no rarity random draw");
            }
        } finally {
            WorldConfig.alexandriteSpawn = savedRarity;
            for (int index = 0; index < cells.size(); index++) level.setBlock(cells.get(index), previous.get(index), Block.UPDATE_NONE);
        }
        HbmNtm.LOGGER.info("ALEXANDRITE_LIVE_OVERWORLD_BIOMES={} HOSTS=2 SUCCESSFUL_VEINS={}", biomes, veins);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "alexandriteWorldgen", timeoutTicks = 400)
    public static void ordinaryMinableMatchesLegacyCoordinatesAndRandomStream(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var targetType = Class.forName(LegacyOreSetFeature.class.getName() + "$LegacyOreTarget");
        var targetFactory = targetType.getDeclaredMethod("rule", RuleTest.class, BlockState.class);
        targetFactory.setAccessible(true);
        var minable = LegacyOreSetFeature.class.getDeclaredMethod("placeLegacyMinable", WorldGenLevel.class,
                RandomSource.class, BlockPos.class, List.class, int.class);
        minable.setAccessible(true);
        BlockPos origin = helper.absolutePos(new BlockPos(96, 0, 96)).atY(-20);
        List<BlockPos> cells = new ArrayList<>();
        List<BlockState> previous = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-4, -12, -4), origin.offset(20, 12, 20))) {
            cells.add(pos.immutable()); previous.add(level.getBlockState(pos));
        }
        int cases = 0;
        try {
            for (Block host : new Block[] {Blocks.STONE, Blocks.DEEPSLATE, Blocks.NETHERRACK, Blocks.AIR}) {
                for (BlockPos cell : cells) level.setBlock(cell,
                        (protectedCell(cell) ? Blocks.BEDROCK : host).defaultBlockState(), Block.UPDATE_NONE);
                Object target = targetFactory.invoke(null, new BlockMatchTest(host == Blocks.AIR ? Blocks.STONE : host),
                        Blocks.DIAMOND_ORE.defaultBlockState());
                for (int size : new int[] {3, 4, 5, 6, 16, 24, 32, 50}) {
                    for (long seed : new long[] {0, 1, 7, 31, 74, 999}) {
                        var sourceRandom = new Random(seed);
                        Set<BlockPos> expected = legacyMinableCells(sourceRandom, origin, size);
                        expected.removeIf(pos -> protectedCell(pos) || host == Blocks.AIR);
                        var random = RandomSource.create(seed);
                        boolean placed = (boolean) minable.invoke(null, level, random, origin, List.of(target), size);
                        Set<BlockPos> actual = new HashSet<>();
                        for (BlockPos cell : cells) if (level.getBlockState(cell).is(Blocks.DIAMOND_ORE)) actual.add(cell);
                        String label = "host=" + host + " size=" + size + " seed=" + seed;
                        check(actual.equals(expected), "1.7.10 coordinate oracle " + label + " expected=" + expected + " actual=" + actual);
                        check(placed == !expected.isEmpty(), "minable placement result " + label);
                        check(random.nextLong() == sourceRandom.nextLong(), "terminal ellipsoid preserves following RNG " + label);
                        for (BlockPos cell : actual) level.setBlock(cell, host.defaultBlockState(), Block.UPDATE_NONE);
                        cases++;
                    }
                }
            }
        } finally {
            for (int i = 0; i < cells.size(); i++) level.setBlock(cells.get(i), previous.get(i), Block.UPDATE_NONE);
        }
        HbmNtm.LOGGER.info("LEGACY_MINABLE_COORDINATE_AND_RNG_CASES={}", cases);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "alexandriteWorldgen", timeoutTicks = 400)
    public static void ordinaryClustersSelectDeepslateVariantsAndLigniteKeepsOriginalBlock(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var entriesField = LegacyOreSetFeature.class.getDeclaredField("OVERWORLD"); entriesField.setAccessible(true);
        var feature = (LegacyOreSetFeature) ModFeatures.LEGACY_ORE_SET.get();
        var config = new LegacyOreSetFeature.Configuration("overworld");
        var mapY = LegacyOreSetFeature.class.getDeclaredMethod("mapLegacyOreY", WorldGenLevel.class, int.class);
        mapY.setAccessible(true);
        BlockPos origin = helper.absolutePos(new BlockPos(160, 0, 160));
        for (Object entry : (List<?>) entriesField.get(null)) {
            var nameMethod = entry.getClass().getDeclaredMethod("blockName"); nameMethod.setAccessible(true);
            String name = (String) nameMethod.invoke(entry);
            if (!name.startsWith("cluster_") && !name.equals("ore_lignite")) continue;
            var minMethod = entry.getClass().getDeclaredMethod("oldMinY"); minMethod.setAccessible(true);
            var varianceMethod = entry.getClass().getDeclaredMethod("oldVariance"); varianceMethod.setAccessible(true);
            int oldMin = (int) minMethod.invoke(entry), variance = (int) varianceMethod.invoke(entry);
            int minY = (int) mapY.invoke(null, level, oldMin) - 7;
            int maxY = (int) mapY.invoke(null, level, oldMin + variance - 1) + 5;
            List<BlockPos> cells = new ArrayList<>(); List<BlockState> previous = new ArrayList<>();
            for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(origin.getX() + 2, minY, origin.getZ() + 2),
                    new BlockPos(origin.getX() + 30, maxY, origin.getZ() + 30))) {
                cells.add(pos.immutable()); previous.add(level.getBlockState(pos));
            }
            try {
                cells.forEach(pos -> level.setBlock(pos, Blocks.DEEPSLATE.defaultBlockState(), Block.UPDATE_NONE));
                var placeEntry = LegacyOreSetFeature.class.getDeclaredMethod("placeEntry", FeaturePlaceContext.class, entry.getClass());
                placeEntry.setAccessible(true);
                boolean generated = false;
                for (long seed = 0; seed < 8; seed++) generated |= (boolean) placeEntry.invoke(feature,
                        new FeaturePlaceContext<>(Optional.empty(), level, level.getChunkSource().getGenerator(),
                                RandomSource.create(seed), origin, config), entry);
                Block ore = ModBlocks.legacyBlock(name.startsWith("cluster_") ? "deepslate_" + name : name).get();
                check(generated && cells.stream().anyMatch(pos -> level.getBlockState(pos).is(ore)),
                        "authorized deepslate host contract for " + name);
            } finally {
                for (int i = 0; i < cells.size(); i++) level.setBlock(cells.get(i), previous.get(i), Block.UPDATE_NONE);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "alexandriteWorldgen")
    public static void limestoneUsesRecordedDefaultAndLiveVeinCount(GameTestHelper helper) throws Exception {
        var entriesField = LegacyOreSetFeature.class.getDeclaredField("OVERWORLD"); entriesField.setAccessible(true);
        Object entry = null;
        for (Object candidate : (List<?>) entriesField.get(null)) {
            var name = candidate.getClass().getDeclaredMethod("blockName"); name.setAccessible(true);
            if ("stone_resource_limestone".equals(name.invoke(candidate))) entry = candidate;
        }
        check(entry != null && WorldConfig.limestoneSpawn == 5, "recorded modern baseline is five limestone attempts before compensation");
        var count = LegacyOreSetFeature.class.getDeclaredMethod("configuredVeinCount", entry.getClass());
        count.setAccessible(true);
        var actualCount = LegacyOreSetFeature.class.getDeclaredMethod("densityAdjustedVeinCount", entry.getClass());
        actualCount.setAccessible(true);
        var place = LegacyOreSetFeature.class.getDeclaredMethod("placeEntry", FeaturePlaceContext.class, entry.getClass());
        place.setAccessible(true);
        int previous = WorldConfig.limestoneSpawn;
        try {
            for (int value : new int[] {1, 3, 5, 0, -1}) {
                WorldConfig.limestoneSpawn = value;
                check((int) count.invoke(null, entry) == value, "limestone consumer reads live facade count=" + value);
                check((int) actualCount.invoke(null, entry) == (value > 0 ? value * 3 : value),
                        "limestone actual count applies compensation once to the live baseline=" + value);
                if (value <= 0) {
                    var random = RandomSource.create(74); var oracle = new Random(74);
                    var level = helper.getLevel();
                    check(!(boolean) place.invoke(ModFeatures.LEGACY_ORE_SET.get(), new FeaturePlaceContext<>(Optional.empty(),
                            level, level.getChunkSource().getGenerator(), random, helper.absolutePos(BlockPos.ZERO),
                            new LegacyOreSetFeature.Configuration("overworld")), entry), "nonpositive limestone count disables actual entry");
                    check(random.nextLong() == oracle.nextLong(), "disabled limestone entry consumes no random draws");
                }
            }
        } finally {
            WorldConfig.limestoneSpawn = previous;
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "alexandriteWorldgen")
    public static void deepslateClustersPreserveRegisteredPropertiesAndReloadableSourceLoot(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(2, 2, 2));
        var plain = new ItemStack(Items.IRON_PICKAXE);
        var fortune = plain.copy(); fortune.enchant(Enchantments.BLOCK_FORTUNE, 3);
        var silk = plain.copy(); silk.enchant(Enchantments.SILK_TOUCH, 1);
        var manager = level.getServer().getLootData();
        var lootField = java.util.Arrays.stream(manager.getClass().getDeclaredFields())
                .filter(field -> field.getType() == java.util.Map.class)
                .filter(field -> {
                    field.setAccessible(true);
                    try { return ((java.util.Map<?, ?>) field.get(manager)).keySet().stream()
                            .anyMatch(key -> key instanceof net.minecraft.world.level.storage.loot.LootDataId<?>); }
                    catch (IllegalAccessException ignored) { return false; }
                }).findFirst().orElseThrow();
        Object oldLoot = lootField.get(manager);
        @SuppressWarnings("unchecked") var modified = new java.util.HashMap<>(
                (java.util.Map<net.minecraft.world.level.storage.loot.LootDataId<?>, Object>) oldLoot);
        try {
            for (String metal : List.of("iron", "titanium", "aluminium", "copper")) {
                var original = ModBlocks.legacyBlock("cluster_" + metal).get();
                var variant = ModBlocks.legacyBlock("deepslate_cluster_" + metal).get();
                var state = variant.defaultBlockState();
                check(original.getClass() == variant.getClass() && variant.asItem() != Items.AIR,
                        "new cluster preserves carrier behavior and has registered block item: " + metal);
                check(state.getDestroySpeed(level, pos) == original.defaultBlockState().getDestroySpeed(level, pos)
                                && variant.getExplosionResistance() == original.getExplosionResistance()
                                && state.getSoundType() == original.defaultBlockState().getSoundType(),
                        "cluster hardness, blast resistance and sound match original " + metal);
                check(state.is(BlockTags.MINEABLE_WITH_PICKAXE) && state.is(BlockTags.NEEDS_IRON_TOOL)
                                && plain.isCorrectToolForDrops(state) && !new ItemStack(Items.STONE_PICKAXE).isCorrectToolForDrops(state),
                        "new cluster keeps native iron-pick harvesting classification " + metal);
                check(state.is(TagKey.create(Registries.BLOCK, new ResourceLocation(HbmNtm.MOD_ID, "fallout_material/rock")))
                                && state.is(TagKey.create(Registries.BLOCK, new ResourceLocation(HbmNtm.MOD_ID, "legacy_full_block/full"))),
                        "new cluster publishes same rock/full-block classifications " + metal);
                for (var tool : List.of(plain, fortune)) {
                    var drops = Block.getDrops(state, level, pos, null, null, tool);
                    check(drops.size() == 1 && drops.get(0).getCount() == 1
                                    && drops.get(0).is(ModItems.legacyItem("crystal_" + metal).get()),
                            "source cluster loot remains exactly one crystal regardless of fortune " + metal);
                }
                var drops = Block.getDrops(state, level, pos, null, null, silk);
                check(drops.size() == 1 && drops.get(0).is(variant.asItem()) && drops.get(0).getCount() == 1,
                        "silk returns matching new deepslate host " + metal);
                var key = new net.minecraft.world.level.storage.loot.LootDataId<>(
                        net.minecraft.world.level.storage.loot.LootDataType.TABLE, variant.getLootTable());
                modified.put(key, net.minecraft.world.level.storage.loot.LootTable.EMPTY);
                lootField.set(manager, java.util.Map.copyOf(modified));
                check(Block.getDrops(state, level, pos, null, null, plain).isEmpty()
                                && Block.getDrops(state, level, pos, null, null, silk).isEmpty(),
                        "current datapack empty table suppresses ordinary and silk drops without Java fallback " + metal);
                lootField.set(manager, oldLoot);
            }
        } finally { lootField.set(manager, oldLoot); }
        helper.succeed();
    }

    private static boolean protectedCell(BlockPos pos) {
        return Math.floorMod(pos.getX() + pos.getY() + pos.getZ(), 5) == 0;
    }

    // Independent 1.7.10 WorldGenMinable geometry oracle: original float endpoints,
    // inclusive ellipsoid loop, double interpolation and legacy MathHelper lookup table.
    private static Set<BlockPos> legacyMinableCells(Random random, BlockPos origin, int size) {
        float angle = random.nextFloat() * (float) Math.PI;
        double x0 = (float) (origin.getX() + 8) + legacyTrig(angle, false) * (float) size / 8.0F;
        double x1 = (float) (origin.getX() + 8) - legacyTrig(angle, false) * (float) size / 8.0F;
        double z0 = (float) (origin.getZ() + 8) + legacyTrig(angle, true) * (float) size / 8.0F;
        double z1 = (float) (origin.getZ() + 8) - legacyTrig(angle, true) * (float) size / 8.0F;
        double y0 = origin.getY() + random.nextInt(3) - 2;
        double y1 = origin.getY() + random.nextInt(3) - 2;
        Set<BlockPos> result = new HashSet<>();
        for (int step = 0; step <= size; step++) {
            double x = x0 + (x1 - x0) * (double) step / (double) size;
            double y = y0 + (y1 - y0) * (double) step / (double) size;
            double z = z0 + (z1 - z0) * (double) step / (double) size;
            double r = random.nextDouble() * size / 16.0D;
            r = ((double) (legacyTrig((float) step * (float) Math.PI / (float) size, false) + 1.0F) * r + 1.0D) / 2.0D;
            for (int bx = (int) Math.floor(x - r); bx <= (int) Math.floor(x + r); bx++)
                for (int by = (int) Math.floor(y - r); by <= (int) Math.floor(y + r); by++)
                    for (int bz = (int) Math.floor(z - r); bz <= (int) Math.floor(z + r); bz++) {
                        double dx = (bx + 0.5D - x) / r, dy = (by + 0.5D - y) / r, dz = (bz + 0.5D - z) / r;
                        if (dx * dx + dy * dy + dz * dz < 1.0D) result.add(new BlockPos(bx, by, bz));
                    }
        }
        return result;
    }

    private static float legacyTrig(float angle, boolean cosine) {
        int index = (int) (angle * 10430.378F + (cosine ? 16384.0F : 0.0F)) & 65535;
        return (float) Math.sin((double) index * Math.PI * 2.0D / 65536.0D);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
