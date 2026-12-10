package com.hbm.ntm.gametest;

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
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Actual overworld noise/aquifer terrain; excludes surface rules, carvers, structures and other decoration. */
@PrefixGameTestTemplate(false)
public final class NaturalOreCaveGameTests {
    private NaturalOreCaveGameTests() { }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "naturalOreCaves", timeoutTicks = 1200)
    public static void naturalNoiseCavesExposeWallsAndCompareOldAndNewThresholds(GameTestHelper helper) throws Exception {
        var registries = helper.getLevel().registryAccess();
        var settings = registries.registryOrThrow(Registries.NOISE_SETTINGS).getHolderOrThrow(NoiseGeneratorSettings.OVERWORLD);
        var source = MultiNoiseBiomeSource.createFromPreset(registries.registryOrThrow(
                Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST).getHolderOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD));
        var generator = new NoiseBasedChunkGenerator(source, settings);
        var height = LevelHeightAccessor.create(settings.value().noiseSettings().minY(), settings.value().noiseSettings().height());
        // No structure starts or references are created for these independent ProtoChunks.
        var structures = new StructureManager(helper.getLevel(), helper.getLevel().getServer().getWorldData().worldGenOptions(), null) {
            @Override public List<StructureStart> startsForStructure(ChunkPos pos, Predicate<Structure> predicate) {
                return List.of();
            }
        };
        var feature = (LegacyOreSetFeature) ModFeatures.LEGACY_ORE_SET.get();
        var field = LegacyOreSetFeature.class.getDeclaredField("ORE_CAVES"); field.setAccessible(true);
        List<?> entries = (List<?>) field.get(null);
        List<Sample> samples = new ArrayList<>();
        for (long seed : new long[] {42L, 90210L}) {
            for (int[] point : new int[][] {{0, 0}, {128, -192}, {-320, 256}, {640, 768}}) {
                samples.add(new Sample(seed, point[0], point[1], "fixed"));
            }
            for (int kind = 0; kind < entries.size(); kind++) {
                Object entry = entries.get(kind);
                int oldY = (int) method(entry.getClass(), "yLevel").invoke(entry);
                Object noise = method(LegacyOreSetFeature.class, "oreCaveNoise", long.class, int.class).invoke(feature, seed, oldY);
                Method noiseSample = method(noise.getClass(), "getValue", double.class, double.class);
                double oldThreshold = kind == 0 ? 1.5D : 1.75D;
                double newThreshold = (double) method(entry.getClass(), "threshold").invoke(entry);
                for (boolean added : new boolean[] {false, true}) {
                    // Geographically separated noise-only selection; never select positions using terrain/ore outcomes.
                    for (int[] region : new int[][] {{-512, -512}, {512, -512}, {-512, 512}, {512, 512}, {0, 1024}, {1024, 0}}) {
                        boolean found = false;
                        for (int cx = region[0] - 64; cx <= region[0] + 64 && !found; cx += 2) {
                            for (int cz = region[1] - 64; cz <= region[1] + 64; cz += 2) {
                                double n = (double) noiseSample.invoke(noise, (cx * 16 + 16) * .01D, (cz * 16 + 16) * .01D);
                                if (added ? n > newThreshold && n <= oldThreshold : n > oldThreshold + .15D) {
                                    samples.add(new Sample(seed, cx, cz, (kind == 0 ? "sulfur" : "asbestos") + (added ? "_added_candidate" : "_old_candidate")));
                                    found = true; break;
                                }
                            }
                        }
                        check(found, "fixed separated search finds conditional noise candidate");
                    }
                }
            }
        }
        int[] next = {0};
        long[] totals = new long[6]; // air, water, dry exposed rock, wet exposed rock, old resources, new resources
        long[][] oreTotals = new long[2][2];
        helper.onEachTick(() -> {
            if (next[0] >= samples.size()) return;
            try {
                Sample sample = samples.get(next[0]++);
                var random = RandomState.create(settings.value(), registries.lookupOrThrow(Registries.NOISE), sample.seed());
                Map<Long, ProtoChunk> chunks = new HashMap<>();
                for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++) {
                    var pos = new ChunkPos(sample.chunkX() + dx, sample.chunkZ() + dz);
                    var chunk = new ProtoChunk(pos, UpgradeData.EMPTY, height, registries.registryOrThrow(Registries.BIOME), null);
                    generator.fillFromNoise(Runnable::run, Blender.empty(), random, structures, chunk).join();
                    chunks.put(pos.toLong(), chunk);
                }
                BlockPos origin = new BlockPos(sample.chunkX() * 16, 0, sample.chunkZ() * 16);
                for (int kind = 0; kind < entries.size(); kind++) {
                    Object entry = entries.get(kind);
                    Class<?> type = entry.getClass();
                    String name = (String) method(type, "blockName").invoke(entry);
                    int centerY = (int) method(LegacyOreSetFeature.class, "mapLegacyOreY", WorldGenLevel.class, int.class)
                            .invoke(null, terrainLevel(helper, sample, chunks, new HashMap<>(), height), (int) method(type, "yLevel").invoke(entry));
                    Map<BlockPos, BlockState> initial = new HashMap<>();
                    WorldGenLevel natural = terrainLevel(helper, sample, chunks, initial, height);
                    long[] counts = new long[7]; // air, water, stone, deepslate, dry wall, wet wall, submerged-only wall
                    long[][] band = new long[2][5]; // actual active voxels, air, water, dry rock walls, wet-only rock walls
                    Object noise = method(LegacyOreSetFeature.class, "oreCaveNoise", long.class, int.class)
                            .invoke(feature, sample.seed(), (int) method(type, "yLevel").invoke(entry));
                    Method noiseSample = method(noise.getClass(), "getValue", double.class, double.class);
                    double newThreshold = (double) method(type, "threshold").invoke(entry);
                    for (int x = origin.getX() + 8; x < origin.getX() + 24; x++) {
                        for (int z = origin.getZ() + 8; z < origin.getZ() + 24; z++) {
                            double n = (double) noiseSample.invoke(noise, x * .01D, z * .01D);
                            int[] ranges = {activeRange(n, kind == 0 ? 1.5D : 1.75D), activeRange(n, newThreshold)};
                            for (int y = centerY - 20; y <= centerY + 20; y++) {
                                BlockPos p = new BlockPos(x, y, z); BlockState state = natural.getBlockState(p);
                                if (state.isAir()) counts[0]++;
                                if (state.getFluidState().is(FluidTags.WATER)) counts[1]++;
                                if (state.is(Blocks.STONE)) counts[2]++;
                                if (state.is(Blocks.DEEPSLATE)) counts[3]++;
                                boolean rock = state.is(BlockTags.BASE_STONE_OVERWORLD);
                                boolean dry = false, wet = false;
                                for (Direction direction : rock ? Direction.values() : new Direction[0]) {
                                    BlockState neighbor = natural.getBlockState(p.relative(direction));
                                    dry |= neighbor.isAir(); wet |= neighbor.getFluidState().is(FluidTags.WATER);
                                }
                                if (dry) counts[4]++;
                                if (wet) counts[5]++;
                                if (wet && !dry) counts[6]++;
                                for (int pass = 0; pass < 2; pass++) {
                                    if (ranges[pass] < 0 || Math.abs(y - centerY) > ranges[pass]) continue;
                                    band[pass][0]++;
                                    if (state.isAir()) band[pass][1]++;
                                    if (state.getFluidState().is(FluidTags.WATER)) band[pass][2]++;
                                    if (dry) band[pass][3]++;
                                    if (wet && !dry) band[pass][4]++;
                                }
                            }
                        }
                    }
                    // Existing registered ordering: schist precedes both cave passes. Use identical base snapshot for both thresholds.
                    var context = new FeaturePlaceContext<>(Optional.empty(), natural, generator, RandomSource.create(sample.seed()), origin,
                            new LegacyOreSetFeature.Configuration("overworld"));
                    method(LegacyOreSetFeature.class, "placeSchistStratum", FeaturePlaceContext.class).invoke(feature, context);
                    long[] resources = new long[2];
                    for (int pass = 0; pass < 2; pass++) {
                        var cells = new HashMap<>(initial);
                        WorldGenLevel level = terrainLevel(helper, sample, chunks, cells, height);
                        Object used = pass == 1 ? entry : oldEntry(entry, kind == 0 ? 1.5D : 1.75D);
                        var actual = new FeaturePlaceContext<>(Optional.empty(), level, generator, RandomSource.create(sample.seed() + 17), origin,
                                new LegacyOreSetFeature.Configuration("overworld"));
                        method(LegacyOreSetFeature.class, "placeOreCave", FeaturePlaceContext.class, type).invoke(feature, actual, used);
                        var block = ModBlocks.legacyBlock(name).get();
                        resources[pass] = cells.values().stream().filter(state -> state.is(block)).count();
                    }
                    HbmNtm.LOGGER.info("NATURAL_NOISE_CAVE seed={} chunk={},{} selection={} ore={} y={} air={} water={} stone={} deepslate={} dryWalls={} wetWalls={} wetOnlyWalls={} oldBlocks={} newBlocks={}",
                            sample.seed(), sample.chunkX(), sample.chunkZ(), sample.selection(), name, centerY,
                            counts[0], counts[1], counts[2], counts[3], counts[4], counts[5], counts[6], resources[0], resources[1]);
                    HbmNtm.LOGGER.info("NATURAL_NOISE_CAVE_ACTIVE seed={} chunk={},{} ore={} oldVoxels={} oldAir={} oldWater={} oldDryWalls={} oldWetOnlyWalls={} newVoxels={} newAir={} newWater={} newDryWalls={} newWetOnlyWalls={} dryWallsOutsideNewRange={}",
                            sample.seed(), sample.chunkX(), sample.chunkZ(), name,
                            band[0][0], band[0][1], band[0][2], band[0][3], band[0][4],
                            band[1][0], band[1][1], band[1][2], band[1][3], band[1][4], counts[4] - band[1][3]);
                    totals[0] += counts[0]; totals[1] += counts[1]; totals[2] += counts[4]; totals[3] += counts[5];
                    totals[4] += resources[0]; totals[5] += resources[1];
                    oreTotals[kind][0] += resources[0]; oreTotals[kind][1] += resources[1];
                }
                if (next[0] == samples.size()) {
                    check(totals[0] > 0 && totals[2] > 0, "actual noise terrain contains air and exposed rock walls");
                    check(totals[5] > 0, "actual registered cave placement generates resource blocks on natural noise cave walls");
                    for (int kind = 0; kind < oreTotals.length; kind++) {
                        HbmNtm.LOGGER.info("NATURAL_NOISE_CAVE_ORE_TOTAL kind={} oldBlocks={} newBlocks={}",
                                kind == 0 ? "sulfur" : "asbestos", oreTotals[kind][0], oreTotals[kind][1]);
                    }
                    HbmNtm.LOGGER.info("NATURAL_NOISE_CAVE_TOTAL samples={} seedCount=2 chunkFills={} air={} water={} dryWalls={} wetWalls={} oldBlocks={} newBlocks={} excludes=carvers,structures,surfaceRules,otherDecoration conditionalSamples=48 fixedSamples=8",
                            samples.size(), samples.size() * 4, totals[0], totals[1], totals[2], totals[3], totals[4], totals[5]);
                    check(oreTotals[0][1] > 0 && oreTotals[1][1] > 0,
                            "both cave ores must actually generate on naturally generated noise cave walls");
                    helper.succeed();
                }
            } catch (Exception | AssertionError failure) {
                helper.fail("natural noise cave audit failed: " + failure);
            }
        });
    }

    private static int activeRange(double n, double threshold) {
        if (n <= threshold) return -1;
        int range = (int) ((n - threshold) * 20);
        return range > 20 ? 40 - range : range;
    }

    private static Object oldEntry(Object entry, double threshold) throws Exception {
        var constructor = entry.getClass().getDeclaredConstructors()[0]; constructor.setAccessible(true);
        return constructor.newInstance(method(entry.getClass(), "blockName").invoke(entry),
                method(entry.getClass(), "stalactiteBlockName").invoke(entry), method(entry.getClass(), "stalagmiteBlockName").invoke(entry),
                threshold, 20, 20, method(entry.getClass(), "yLevel").invoke(entry), method(entry.getClass(), "hasFluid").invoke(entry));
    }

    private static WorldGenLevel terrainLevel(GameTestHelper helper, Sample sample, Map<Long, ProtoChunk> chunks,
                                               Map<BlockPos, BlockState> changed, LevelHeightAccessor height) {
        return (WorldGenLevel) Proxy.newProxyInstance(WorldGenLevel.class.getClassLoader(), new Class<?>[] {WorldGenLevel.class},
                (proxy, method, args) -> {
                    return switch (method.getName()) {
                        case "getSeed" -> sample.seed();
                        case "getMinBuildHeight" -> height.getMinBuildHeight();
                        case "getMaxBuildHeight" -> height.getMaxBuildHeight();
                        case "getHeight" -> height.getHeight();
                        case "isOutsideBuildHeight" -> height.isOutsideBuildHeight(args[0] instanceof BlockPos p ? p.getY() : (int) args[0]);
                        case "getBlockState", "getFluidState", "isEmptyBlock" -> {
                            BlockPos p = (BlockPos) args[0];
                            BlockState state = changed.get(p);
                            if (state == null) {
                                ProtoChunk chunk = chunks.get(ChunkPos.asLong(p.getX() >> 4, p.getZ() >> 4));
                                if (chunk == null) throw new AssertionError("read outside generated terrain neighborhood: " + p);
                                state = chunk.getBlockState(p);
                            }
                            yield method.getName().equals("getFluidState") ? state.getFluidState()
                                    : method.getName().equals("isEmptyBlock") ? state.isAir() : state;
                        }
                        case "setBlock" -> { changed.put(((BlockPos) args[0]).immutable(), (BlockState) args[1]); yield true; }
                        case "getBlockEntity" -> null;
                        case "registryAccess" -> helper.getLevel().registryAccess();
                        case "getLevel" -> helper.getLevel();
                        case "isClientSide" -> false;
                        case "toString" -> "NaturalNoiseProtoChunkSnapshot";
                        default -> throw new UnsupportedOperationException("unhandled terrain adapter call: " + method);
                    };
                });
    }

    private static Method method(Class<?> type, String name, Class<?>... parameters) throws NoSuchMethodException {
        Method method = type.getDeclaredMethod(name, parameters); method.setAccessible(true); return method;
    }
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
    private record Sample(long seed, int chunkX, int chunkZ, String selection) { }
}
