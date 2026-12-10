package com.hbm.ntm.gametest;

import com.hbm.config.WorldConfig;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModFeatures;
import com.hbm.ntm.worldgen.LegacyOreSetFeature;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Exercises registered Nether feature entry points against the real Nether terrain generator. */
@PrefixGameTestTemplate(false)
public final class NetherDepthGameTests {
    private NetherDepthGameTests() { }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "netherDepth")
    public static void overworldDepthOnlyOresStayInBottomBand(GameTestHelper helper) throws Exception {
        var feature = (LegacyOreSetFeature) ModFeatures.LEGACY_ORE_SET.get();
        ChunkGenerator generator = helper.getLevel().getChunkSource().getGenerator();
        Map<String, Integer> expectedChances = Map.of(
                "cluster_depth_iron", 24, "cluster_depth_titanium", 32, "cluster_depth_tungsten", 32,
                "ore_depth_cinnebar", 16, "ore_depth_zirconium", 16, "ore_depth_borax", 16);
        var entriesField = LegacyOreSetFeature.class.getDeclaredField("OVERWORLD_DEPTH_DEPOSITS");
        entriesField.setAccessible(true);
        List<?> entries = (List<?>) entriesField.get(null);
        check(entries.size() == expectedChances.size(), "all six source-backed exclusive Overworld depth entries");
        for (String table : List.of("OVERWORLD", "GNEISS_ORES", "NETHER", "END")) {
            var field = LegacyOreSetFeature.class.getDeclaredField(table);
            field.setAccessible(true);
            for (Object entry : (List<?>) field.get(null)) {
                String name = (String) method(entry.getClass(), "blockName").invoke(entry);
                check(!expectedChances.containsKey(name), "exclusive depth resource must not appear in ordinary ore table " + table);
            }
        }
        int verifiedHosts = 0;
        for (Object entry : entries) {
            Class<?> entryType = entry.getClass();
            String name = (String) method(entryType, "blockName").invoke(entry);
            check(expectedChances.containsKey(name), "unexpected Overworld depth entry: " + name);
            double expectedFill = name.startsWith("cluster_") ? 0.6D : 0.8D;
            check((int) method(entryType, "chance").invoke(entry) == expectedChances.get(name)
                            && (int) method(entryType, "size").invoke(entry) == 5
                            && (double) method(entryType, "fill").invoke(entry) == expectedFill
                            && (int) method(entryType, "oldMinY").invoke(entry) == 0
                            && (int) method(entryType, "oldYDev").invoke(entry) == 3
                            && !(boolean) method(entryType, "fromTop").invoke(entry)
                            && "stone_depth".equals(method(entryType, "fillerBlockName").invoke(entry)),
                    "preserve each source depth resource's chance, size, fill and bottom-relative center: " + name);
            Method place = method(LegacyOreSetFeature.class, "placeDepthDeposit",
                    FeaturePlaceContext.class, entryType, boolean.class);
            var ore = ModBlocks.legacyBlock(name).get();
            var filler = ModBlocks.legacyBlock("stone_depth").get();
            for (BlockState host : new BlockState[] {Blocks.STONE.defaultBlockState(), Blocks.DEEPSLATE.defaultBlockState()}) {
                int oreCount = 0, fillerCount = 0;
                boolean reachedBottomLayer = false;
                for (long seed = 0; seed < 96; seed++) {
                    Map<BlockPos, BlockState> cells = new HashMap<>();
                    List<BlockPos> writes = new ArrayList<>();
                    WorldGenLevel level = controlledOverworldLevel(seed, host, cells, writes);
                    var context = new FeaturePlaceContext<>(Optional.empty(), level, generator, RandomSource.create(63),
                            BlockPos.ZERO, new LegacyOreSetFeature.Configuration("overworld"));
                    boolean result = (boolean) place.invoke(feature, context, entry, true);
                    check(result == !writes.isEmpty(), "actual depth result matches writes for " + name);
                    for (BlockPos pos : writes) {
                        check(pos.getY() >= -63 && pos.getY() <= -56,
                                "exclusive depth resource escaped minY+1..minY+8 or replaced bottom bedrock: " + name + " " + pos);
                        check(pos.getX() >= 0 && pos.getX() < 16 && pos.getZ() >= 0 && pos.getZ() < 16,
                                "depth deposit writes stay inside the actual target chunk slice: " + pos);
                        check(cells.get(pos).is(ore) || cells.get(pos).is(filler),
                                "depth entry writes only its source ore and stone_depth filler");
                        reachedBottomLayer |= pos.getY() == -63;
                    }
                    oreCount += (int) cells.values().stream().filter(state -> state.is(ore)).count();
                    fillerCount += (int) cells.values().stream().filter(state -> state.is(filler)).count();
                }
                check(oreCount > 0 && fillerCount > 0 && reachedBottomLayer,
                        "source chance actually generates each exclusive resource and filler in both modern hosts: " + name + " " + host);
                verifiedHosts++;
            }
            for (BlockState wrongHost : new BlockState[] {Blocks.AIR.defaultBlockState(), Blocks.NETHERRACK.defaultBlockState()}) {
                Map<BlockPos, BlockState> cells = new HashMap<>();
                List<BlockPos> writes = new ArrayList<>();
                for (long seed = 0; seed < 32; seed++) {
                    WorldGenLevel level = controlledOverworldLevel(seed, wrongHost, cells, writes);
                    var context = new FeaturePlaceContext<>(Optional.empty(), level, generator, RandomSource.create(63),
                            BlockPos.ZERO, new LegacyOreSetFeature.Configuration("overworld"));
                    check(!(boolean) place.invoke(feature, context, entry, true), "wrong host must reject " + name);
                }
                check(writes.isEmpty(), "air or Nether host cannot create an exclusive Overworld depth resource");
            }
        }
        HbmNtm.LOGGER.info("OVERWORLD_EXCLUSIVE_DEPTH_VALIDATED ENTRIES={} HOST_CASES={} Y=-63..-56",
                entries.size(), verifiedHosts);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "netherDepth")
    public static void neodymiumDepthDepositsStayInsideBothNetherTerrainBoundaries(GameTestHelper helper)
            throws Exception {
        ChunkGenerator generator = netherGenerator(helper);
        var feature = (LegacyOreSetFeature) ModFeatures.LEGACY_ORE_SET.get();
        var entriesField = LegacyOreSetFeature.class.getDeclaredField("NETHER_DEPTH_DEPOSITS");
        entriesField.setAccessible(true);
        List<?> entries = (List<?>) entriesField.get(null);
        check(entries.size() == 2, "source Nether neodymium has bottom and ceiling entries");
        var ore = ModBlocks.legacyBlock("ore_depth_nether_neodymium").get();
        var filler = ModBlocks.legacyBlock("stone_depth_nether").get();
        int bottomOre = 0, ceilingOre = 0;
        for (int index = 0; index < entries.size(); index++) {
            Object entry = entries.get(index);
            Class<?> entryType = entry.getClass();
            check((int) method(entryType, "size").invoke(entry) == 7
                            && (int) method(entryType, "chance").invoke(entry) == 16
                            && (double) method(entryType, "fill").invoke(entry) == 0.6D
                            && (int) method(entryType, "oldMinY").invoke(entry) == (index == 0 ? 0 : 125)
                            && (int) method(entryType, "oldYDev").invoke(entry) == 3
                            && (boolean) method(entryType, "fromTop").invoke(entry) == (index == 1),
                    "source neodymium size/rate/fill and bottom/ceiling sampling parameters");
            Method place = method(LegacyOreSetFeature.class, "placeDepthDeposit",
                    FeaturePlaceContext.class, entryType, boolean.class);
            int oreCount = 0, fillerCount = 0;
            boolean touchedInnerBoundary = false;
            for (long seed = 0; seed < 96; seed++) {
                Map<BlockPos, BlockState> cells = new HashMap<>();
                List<BlockPos> writes = new ArrayList<>();
                WorldGenLevel level = controlledLevel(seed, Blocks.NETHERRACK.defaultBlockState(), cells, writes);
                boolean result = (boolean) place.invoke(feature, context(level, generator, RandomSource.create(63)), entry, false);
                check(result == !writes.isEmpty(), "depth entry result agrees with its actual writes");
                for (BlockPos pos : writes) {
                    check(pos.getY() >= 1 && pos.getY() <= 126,
                            "depth deposits must never replace absolute bottom or ceiling bedrock, nor generate above terrain: " + pos);
                    check(index == 0 ? pos.getY() <= 10 : pos.getY() >= 118,
                            "depth deposit remains at its own terrain boundary: " + pos);
                    touchedInnerBoundary |= pos.getY() == (index == 0 ? 1 : 126);
                }
                oreCount += (int) cells.values().stream().filter(state -> state.is(ore)).count();
                fillerCount += (int) cells.values().stream().filter(state -> state.is(filler)).count();
            }
            check(oreCount > 0 && fillerCount > 0 && touchedInnerBoundary,
                    "actual source-chance entry generates ore, depth filler and inner boundary layer on side " + index);
            Map<BlockPos, BlockState> rejected = new HashMap<>();
            List<BlockPos> rejectedWrites = new ArrayList<>();
            for (long seed = 0; seed < 32; seed++) {
                WorldGenLevel stoneLevel = controlledLevel(seed, Blocks.STONE.defaultBlockState(), rejected, rejectedWrites);
                check(!(boolean) place.invoke(feature, context(stoneLevel, generator, RandomSource.create(63)), entry, false),
                        "Nether neodymium does not replace a non-Nether stone host");
            }
            check(rejectedWrites.isEmpty(), "wrong host produces no depth writes");
            if (index == 0) bottomOre = oreCount;
            else ceilingOre = oreCount;
        }
        HbmNtm.LOGGER.info("NETHER_DEPTH_BOUNDARIES_VALIDATED BOTTOM_ORE={} CEILING_ORE={} TERRAIN_HEIGHT={}",
                bottomOre, ceilingOre, generator.getGenDepth());
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "netherDepth")
    public static void netherWallFeaturesKeepThirtyPlusOneAttemptsAndSixBlockScanWhenOresDisabled(GameTestHelper helper)
            throws Exception {
        ChunkGenerator generator = netherGenerator(helper);
        var feature = (LegacyOreSetFeature) ModFeatures.LEGACY_ORE_SET.get();
        var smoldering = ModBlocks.legacyBlock("ore_nether_smoldering").get();
        var geysir = ModBlocks.GEYSIR_NETHER.get();
        boolean savedNether = WorldConfig.netherOre;
        try {
            WorldConfig.netherOre = false;
            RandomSource oracle = RandomSource.create(63);
            Map<BlockPos, BlockState> targetCells = new HashMap<>();
            Map<BlockPos, BlockState> outsideScanCells = new HashMap<>();
            List<BlockPos> expectedSmoldering = new ArrayList<>();
            List<BlockPos> expectedGeysir = new ArrayList<>();
            for (int attempt = 0; attempt < 31; attempt++) {
                int x = oracle.nextInt(16), z = oracle.nextInt(16);
                int oldY = 16 + oracle.nextInt(96);
                // Standard Nether noise terrain is 0..127 despite a 0..255 dimension.
                BlockPos target = new BlockPos(x, oldY - 5, z);
                targetCells.put(target, Blocks.NETHERRACK.defaultBlockState());
                outsideScanCells.put(target.below(), Blocks.NETHERRACK.defaultBlockState());
                (attempt < 30 ? expectedSmoldering : expectedGeysir).add(target);
            }
            check(expectedSmoldering.stream().distinct().count() == 30
                            && !expectedSmoldering.contains(expectedGeysir.get(0)),
                    "independent fixture provides one distinct exposed target for every source attempt");
            List<BlockPos> writes = new ArrayList<>();
            WorldGenLevel level = controlledLevel(0, Blocks.AIR.defaultBlockState(), targetCells, writes);
            RandomSource random = RandomSource.create(63);
            check(feature.place(context(level, generator, random)),
                    "actual registered Nether feature still runs cave-wall features with ordinary ores disabled");
            for (BlockPos pos : expectedSmoldering) {
                check(targetCells.get(pos).is(smoldering), "all 30 smoldering attempts reach bottom of six-block scan: " + pos);
            }
            check(targetCells.get(expectedGeysir.get(0)).is(geysir), "the one Nether geysir attempt uses the same terrain mapping");
            check(writes.size() == 31 && random.nextLong() == oracle.nextLong(),
                    "exact source 30+1 attempts and three bounded random draws per attempt");
            check(writes.stream().allMatch(pos -> pos.getY() >= 11 && pos.getY() <= 106),
                    "wall features stay inside the old 16..111 terrain sampling band");
            List<BlockPos> excludedWrites = new ArrayList<>();
            WorldGenLevel tooLow = controlledLevel(0, Blocks.AIR.defaultBlockState(), outsideScanCells, excludedWrites);
            check(!feature.place(context(tooLow, generator, RandomSource.create(63))) && excludedWrites.isEmpty(),
                    "a netherrack target seven blocks below the sampled top is outside the six-block scan");
        } finally {
            WorldConfig.netherOre = savedNether;
        }
        helper.succeed();
    }

    private static ChunkGenerator netherGenerator(GameTestHelper helper) {
        var nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        check(nether != null, "server Nether is available");
        ChunkGenerator generator = nether.getChunkSource().getGenerator();
        check(generator.getMinY() == 0 && generator.getGenDepth() == 128
                        && nether.getMinBuildHeight() == 0 && nether.getMaxBuildHeight() == 256,
                "fixture uses the real 128-block Nether terrain inside its 256-block dimension");
        return generator;
    }

    private static FeaturePlaceContext<LegacyOreSetFeature.Configuration> context(
            WorldGenLevel level, ChunkGenerator generator, RandomSource random) {
        return new FeaturePlaceContext<>(Optional.empty(), level, generator, random, BlockPos.ZERO,
                new LegacyOreSetFeature.Configuration("nether"));
    }

    private static WorldGenLevel controlledLevel(long seed, BlockState host, Map<BlockPos, BlockState> cells,
                                                List<BlockPos> writes) {
        return controlledLevel(seed, host, cells, writes, 0, 256, 127);
    }

    private static WorldGenLevel controlledOverworldLevel(long seed, BlockState host, Map<BlockPos, BlockState> cells,
                                                         List<BlockPos> writes) {
        return controlledLevel(seed, host, cells, writes, -64, 320, 319);
    }

    private static WorldGenLevel controlledLevel(long seed, BlockState host, Map<BlockPos, BlockState> cells,
                                                List<BlockPos> writes, int minY, int maxY, int protectedRoofY) {
        return (WorldGenLevel) Proxy.newProxyInstance(WorldGenLevel.class.getClassLoader(),
                new Class<?>[] {WorldGenLevel.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "getSeed" -> seed;
                    case "getMinBuildHeight" -> minY;
                    case "getMaxBuildHeight" -> maxY;
                    case "getHeight" -> maxY - minY;
                    case "isOutsideBuildHeight" -> {
                        int y = args[0] instanceof BlockPos pos ? pos.getY() : (int) args[0];
                        yield y < minY || y >= maxY;
                    }
                    case "getBlockState" -> {
                        BlockPos pos = (BlockPos) args[0];
                        // Exercise unreplaceable exterior bedrock in the real depth entry.
                        yield cells.getOrDefault(pos, !host.isAir() && (pos.getY() == minY || pos.getY() == protectedRoofY)
                                ? Blocks.BEDROCK.defaultBlockState() : host);
                    }
                    case "setBlock" -> {
                        BlockPos pos = ((BlockPos) args[0]).immutable();
                        BlockState state = (BlockState) args[1];
                        BlockState previous = cells.getOrDefault(pos, host);
                        cells.put(pos, state);
                        writes.add(pos);
                        yield previous != state;
                    }
                    case "toString" -> "ControlledNetherTerrainLevel";
                    default -> throw new AssertionError("Unexpected world access: " + method);
                });
    }

    private static Method method(Class<?> type, String name, Class<?>... parameters) throws Exception {
        Method method = type.getDeclaredMethod(name, parameters);
        method.setAccessible(true);
        return method;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
