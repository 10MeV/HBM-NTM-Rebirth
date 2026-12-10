package com.hbm.ntm.gametest;

import com.hbm.config.WorldConfig;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModFeatures;
import com.hbm.ntm.worldgen.LegacyOreSetFeature;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Tests the real legacy noise and cave feature without changing worldgen rates. */
@PrefixGameTestTemplate(false)
public final class WorldgenNoiseGameTests {
    private WorldgenNoiseGameTests() { }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "worldgenNoise")
    public static void legacyPointNoiseMatchesSourceGoldenValues(GameTestHelper helper) throws Exception {
        // Independent 1.7.10 NoiseGeneratorPerlin.func_151601_a / Simplex.func_151605_a results.
        long[] seeds = {0, 42, -90210};
        double[][][] expected = {
                {{0, -0.8829655688291204, 1.0302269137517854, 1.8479694255611283},
                 {0, 1.0166316417741252, -5.242861553880273, 3.8175827262442175}},
                {{0, -0.7458585071428339, 0.44936541847413236, -0.09028031661245751},
                 {0, -3.6990581513614416, -2.1905838466779093, 3.530620443744477}},
                {{0, -0.4003030313695156, 0.5217653475590556, 0.08335571846769954},
                 {0, 4.0993189208681216, -4.391866649320331, 2.5419798622337164}}
        };
        double[][] points = {{0, 0}, {12.34, -56.78}, {-100, 0}, {64.125, 32.5}};
        Class<?> type = Class.forName(LegacyOreSetFeature.class.getName() + "$LegacyPerlinNoise2D");
        var constructor = type.getDeclaredConstructor(long.class, int.class);
        constructor.setAccessible(true);
        Method sample = method(type, "getValue", double.class, double.class);
        for (int s = 0; s < seeds.length; s++) {
            for (int octave = 0; octave < 2; octave++) {
                Object noise = constructor.newInstance(seeds[s], octave == 0 ? 2 : 4);
                for (int p = 0; p < points.length; p++) {
                    double actual = (double) sample.invoke(noise, points[p][0], points[p][1]);
                    check(Math.abs(actual - expected[s][octave][p]) < 1.0E-12,
                            "source noise mismatch seed=" + seeds[s] + " octave=" + octave + " point=" + p);
                }
            }
        }
        Class<?> simplex = Class.forName(LegacyOreSetFeature.class.getName() + "$LegacySimplexNoise2D");
        Method floor = method(simplex, "fastFloor", double.class);
        check((int) floor.invoke(null, 0.0D) == -1 && (int) floor.invoke(null, -1.0D) == -2
                        && (int) floor.invoke(null, -0.5D) == -1 && (int) floor.invoke(null, 1.0D) == 1,
                "source fast-floor boundary convention");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "worldgenNoise")
    public static void oreCavesKeepThresholdsAndGenerateExposedStoneAndDeepslateWalls(GameTestHelper helper)
            throws Exception {
        var feature = (LegacyOreSetFeature) ModFeatures.LEGACY_ORE_SET.get();
        var entriesField = LegacyOreSetFeature.class.getDeclaredField("ORE_CAVES");
        entriesField.setAccessible(true);
        List<?> entries = (List<?>) entriesField.get(null);
        check(entries.size() == 2, "only the two source-backed cave entries are present");
        Method noiseFactory = method(LegacyOreSetFeature.class, "oreCaveNoise", long.class, int.class);
        boolean savedSulfur = WorldConfig.enableSulfurCave;
        boolean savedAsbestos = WorldConfig.enableAsbestosCave;
        try {
            WorldConfig.enableSulfurCave = WorldConfig.enableAsbestosCave = true;
            for (int index = 0; index < entries.size(); index++) {
                Object entry = entries.get(index);
                Class<?> entryType = entry.getClass();
                int oldY = (int) method(entryType, "yLevel").invoke(entry);
                double threshold = (double) method(entryType, "threshold").invoke(entry);
                check(threshold == (index == 0 ? 1.35D : 1.65D)
                                && (int) method(entryType, "rangeMult").invoke(entry) == 20
                                && (int) method(entryType, "maxRange").invoke(entry) == 20,
                        "requested modern thresholds and source physical cave thickness rules");
                Object noise = noiseFactory.invoke(feature, 0L, oldY);
                Method sample = method(noise.getClass(), "getValue", double.class, double.class);
                BlockPos candidate = null;
                for (int x = -1024; x <= 1024 && candidate == null; x += 8) {
                    for (int z = -1024; z <= 1024; z += 8) {
                        if ((double) sample.invoke(noise, x * 0.01D, z * 0.01D) > threshold + 0.1D) {
                            candidate = new BlockPos(x, -64 + (int) Math.floor(oldY / 127.0D * 383), z);
                            break;
                        }
                    }
                }
                check(candidate != null, "source noise has an eligible cave wall column");
                // Pick an origin whose old decoration window contains the candidate.
                BlockPos origin = new BlockPos(Math.floorDiv(candidate.getX() - 8, 16) * 16, 0,
                        Math.floorDiv(candidate.getZ() - 8, 16) * 16);
                Method place = method(LegacyOreSetFeature.class, "placeOreCave", FeaturePlaceContext.class, entryType);
                String resourceName = (String) method(entryType, "blockName").invoke(entry);
                BlockState expected = ModBlocks.legacyBlock(resourceName).get().defaultBlockState();
                for (BlockState host : new BlockState[] {Blocks.STONE.defaultBlockState(), Blocks.DEEPSLATE.defaultBlockState()}) {
                    Map<BlockPos, BlockState> cells = new HashMap<>();
                    WorldGenLevel level = controlledLevel(host, cells);
                    RandomSource random = RandomSource.create(63);
                    var context = new FeaturePlaceContext<>(Optional.empty(), level,
                            helper.getLevel().getChunkSource().getGenerator(), random, origin,
                            new LegacyOreSetFeature.Configuration("overworld"));
                    check(!(boolean) place.invoke(feature, context, entry) && cells.isEmpty(),
                            "solid rock without exposed cave air is not filled with cave resources");
                    RandomSource oracle = RandomSource.create(63);
                    for (int x = origin.getX() + 8; x < origin.getX() + 24; x++) {
                        for (int z = origin.getZ() + 8; z < origin.getZ() + 24; z++) {
                            double n = (double) sample.invoke(noise, x * .01D, z * .01D);
                            if (n <= threshold) continue;
                            int range = (int) ((n - threshold) * 20);
                            if (range > 20) range = 40 - range;
                            if (range < 0) continue;
                            for (int y = 0; y < range * 2 + 1; y++) oracle.nextBoolean();
                        }
                    }
                    check(random.nextLong() == oracle.nextLong(), "both cave variants consume the source wall coin draws");
                    cells.put(candidate.above(), Blocks.CAVE_AIR.defaultBlockState());
                    check((boolean) place.invoke(feature, context, entry)
                                    && cells.values().stream().anyMatch(state -> state.is(expected.getBlock())),
                            resourceName + " generates actual exposed walls in " + host);
                    cells.clear();
                    cells.put(candidate.above(), Blocks.CAVE_AIR.defaultBlockState());
                    if (index == 0) WorldConfig.enableSulfurCave = false;
                    else WorldConfig.enableAsbestosCave = false;
                    Map<BlockPos, BlockState> previous = Map.copyOf(cells);
                    check(!(boolean) place.invoke(feature, context, entry) && cells.equals(previous),
                            "disabled cave entry makes no placement");
                    WorldConfig.enableSulfurCave = WorldConfig.enableAsbestosCave = true;
                }
            }
        } finally {
            WorldConfig.enableSulfurCave = savedSulfur;
            WorldConfig.enableAsbestosCave = savedAsbestos;
        }
        helper.succeed();
    }

    private static WorldGenLevel controlledLevel(BlockState host, Map<BlockPos, BlockState> cells) {
        return (WorldGenLevel) Proxy.newProxyInstance(WorldGenLevel.class.getClassLoader(),
                new Class<?>[] {WorldGenLevel.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "getSeed" -> 0L;
                    case "getMinBuildHeight" -> -64;
                    case "getMaxBuildHeight" -> 320;
                    case "getHeight" -> 384;
                    case "isOutsideBuildHeight" -> {
                        int y = args[0] instanceof BlockPos pos ? pos.getY() : (int) args[0];
                        yield y < -64 || y >= 320;
                    }
                    case "getBlockState" -> cells.getOrDefault((BlockPos) args[0], host);
                    case "getFluidState" -> cells.getOrDefault((BlockPos) args[0], host).getFluidState();
                    case "setBlock" -> {
                        BlockPos pos = ((BlockPos) args[0]).immutable();
                        BlockState state = (BlockState) args[1];
                        BlockState before = cells.getOrDefault(pos, host);
                        cells.put(pos, state);
                        yield before != state;
                    }
                    case "toString" -> "ControlledOreCaveLevel";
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
