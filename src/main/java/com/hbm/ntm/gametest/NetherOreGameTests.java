package com.hbm.ntm.gametest;

import com.hbm.config.GeneralConfig;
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
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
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

/** Source ore entries on controlled hosts and real Nether noise terrain, including its empty roof airspace. */
@PrefixGameTestTemplate(false)
public final class NetherOreGameTests {
    private NetherOreGameTests() { }
    private static final String[] IDS = {"uranium", "tungsten", "sulfur", "fire", "coal", "cobalt", "plutonium"};
    private static final String[] CONFIG = {"netherUraniumuSpawn", "netherTungstenSpawn", "netherSulfurSpawn",
            "netherPhosphorusSpawn", "netherCoalSpawn", "netherCobaltSpawn", "netherPlutoniumSpawn"};
    private static final int[] COUNTS = {8, 10, 26, 24, 8, 2, 8};
    private static final int[] SIZES = {6, 10, 12, 6, 32, 6, 4};
    private static final int[] MIN = {0, 0, 0, 0, 16, 100, 0};
    private static final int[] VARIANCE = {127, 127, 127, 127, 96, 26, 127};

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "netherOre")
    public static void netherOreEntriesUseTerrainHeightAndKeepSourceConfiguration(GameTestHelper helper) throws Exception {
        var id = new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID, "legacy_nether_ores");
        var registries = helper.getLevel().registryAccess();
        var configured = registries.registryOrThrow(Registries.CONFIGURED_FEATURE).get(id);
        var placed = registries.registryOrThrow(Registries.PLACED_FEATURE).get(id);
        check(configured != null && configured.feature() == ModFeatures.LEGACY_ORE_SET.get()
                        && placed != null && placed.feature().value() == configured,
                "shipped configured/placed chain resolves to real registered Nether runtime");
        int biomeCount = 0;
        for (var biome : registries.registryOrThrow(Registries.BIOME).getTagOrEmpty(net.minecraft.tags.BiomeTags.IS_NETHER)) {
            var steps = biome.value().getGenerationSettings().features();
            int stage = net.minecraft.world.level.levelgen.GenerationStep.Decoration.UNDERGROUND_ORES.ordinal();
            check(steps.size() > stage && steps.get(stage).stream().filter(holder -> holder.value() == placed).count() == 1,
                    "exactly one actual Nether biome injection: " + biome.unwrapKey());
            biomeCount++;
        }
        check(biomeCount > 0, "Nether biome tag is populated");
        HbmNtm.LOGGER.info("NETHER_LIVE_BIOMES={}", biomeCount);
        var generator = generator(helper, true);
        check(generator.getMinY() == 0 && generator.getGenDepth() == 128, "actual vanilla Nether generator uses 128 terrain layers");
        var writes = new HashMap<BlockPos, BlockState>();
        WorldGenLevel level = adapter(helper, LevelHeightAccessor.create(0, 256), writes,
                p -> p.getY() >= 0 && p.getY() < 128 ? Blocks.NETHERRACK.defaultBlockState() : Blocks.AIR.defaultBlockState());
        Method map = method(LegacyOreSetFeature.class, "mapLegacyNetherY", WorldGenLevel.class, ChunkGenerator.class, int.class);
        for (int y = 0; y < 128; y++) check((int) map.invoke(null, level, generator, y) == y,
                "standard Nether preserves source terrain layer " + y);
        WorldGenLevel clipped = adapter(helper, LevelHeightAccessor.create(32, 64), new HashMap<>(), p -> Blocks.AIR.defaultBlockState());
        check((int) map.invoke(null, clipped, generator, 0) == 32 && (int) map.invoke(null, clipped, generator, 127) == 95,
                "generator range is intersected with actual level bounds");
        var tall = generator(helper, false);
        WorldGenLevel modern = adapter(helper, LevelHeightAccessor.create(-64, 384), new HashMap<>(), p -> Blocks.AIR.defaultBlockState());
        check((int) map.invoke(null, modern, tall, 0) == -64 && (int) map.invoke(null, modern, tall, 127) == 319,
                "mapping follows alternate generator minY and depth rather than a hardcoded Nether128");
        List<?> entries = entries();
        check(entries.size() == IDS.length, "exact seven source ordinary Nether ore entries");
        boolean savedPlutonium = GeneralConfig.enablePlutoniumOre;
        try {
            GeneralConfig.enablePlutoniumOre = true;
            for (int index = 0; index < IDS.length; index++) {
                Object entry = entries.get(index); Class<?> type = entry.getClass();
                String name = "ore_nether_" + IDS[index];
                check(method(type, "blockName").invoke(entry).equals(name)
                                && (int) method(type, "size").invoke(entry) == SIZES[index]
                                && (int) method(type, "oldMinY").invoke(entry) == MIN[index]
                                && (int) method(type, "oldVariance").invoke(entry) == VARIANCE[index], "source table tuple " + name);
                var config = WorldConfig.class.getField(CONFIG[index]); int saved = config.getInt(null);
                try {
                    config.setInt(null, COUNTS[index]);
                    check((int) method(LegacyOreSetFeature.class, "configuredVeinCount", type).invoke(null, entry) == COUNTS[index],
                            "source config count consumer " + name);
                    writes.clear();
                    for (long seed = 0; seed < 8; seed++) place(level, generator, entry, seed, BlockPos.ZERO);
                    check(writes.values().stream().anyMatch(state -> state.is(ModBlocks.legacyBlock(name).get())),
                            "actual ordinary entry generates on its natural 128-layer host, including cobalt " + name);
                    check(writes.keySet().stream().noneMatch(p -> p.getY() >= 128), "no ore is generated into empty roof space " + name);
                    for (int disabled : new int[] {0, -1}) {
                        config.setInt(null, disabled); var random = RandomSource.create(74); var oracle = RandomSource.create(74);
                        check(!place(level, generator, entry, random, BlockPos.ZERO), "nonpositive config disables actual entry " + name);
                        check(random.nextLong() == oracle.nextLong(), "disabled entry consumes no random draws " + name);
                    }
                } finally { config.setInt(null, saved); }
            }
            GeneralConfig.enablePlutoniumOre = false;
            var random = RandomSource.create(74); var oracle = RandomSource.create(74);
            check(!place(level, generator, entries.get(6), random, BlockPos.ZERO) && random.nextLong() == oracle.nextLong(),
                    "source optional plutonium gate still disables without random consumption");
        } finally { GeneralConfig.enablePlutoniumOre = savedPlutonium; }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "netherOre", timeoutTicks = 1200)
    public static void naturalNetherNoiseProducesAllSevenOreKindsBelowItsRoof(GameTestHelper helper) throws Exception {
        var registries = helper.getLevel().registryAccess();
        var settings = registries.registryOrThrow(Registries.NOISE_SETTINGS).getHolderOrThrow(NoiseGeneratorSettings.NETHER);
        var generator = generator(helper, true);
        var buildHeight = LevelHeightAccessor.create(0, 256);
        var structures = new StructureManager(helper.getLevel(), helper.getLevel().getServer().getWorldData().worldGenOptions(), null) {
            @Override public List<StructureStart> startsForStructure(ChunkPos pos, Predicate<Structure> predicate) { return List.of(); }
        };
        List<?> entries = entries();
        long[] totals = new long[7]; long[] oldTotals = new long[7]; int[] next = {0};
        long[] seeds = {42, 90210, 42, 90210};
        int[][] points = {{0, 0}, {0, 0}, {128, -192}, {128, -192}};
        helper.onEachTick(() -> {
            if (next[0] >= seeds.length) return;
            boolean savedPlutonium = GeneralConfig.enablePlutoniumOre;
            try {
                int index = next[0]++; long seed = seeds[index]; int cx = points[index][0], cz = points[index][1];
                var randomState = RandomState.create(settings.value(), registries.lookupOrThrow(Registries.NOISE), seed);
                var chunks = new HashMap<Long, ProtoChunk>();
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                    var pos = new ChunkPos(cx + dx, cz + dz);
                    var chunk = new ProtoChunk(pos, UpgradeData.EMPTY, buildHeight, registries.registryOrThrow(Registries.BIOME), null);
                    generator.fillFromNoise(Runnable::run, Blender.empty(), randomState, structures, chunk).join();
                    chunks.put(pos.toLong(), chunk);
                }
                var writes = new HashMap<BlockPos, BlockState>();
                WorldGenLevel natural = adapter(helper, buildHeight, writes, p -> {
                    ProtoChunk chunk = chunks.get(ChunkPos.asLong(p.getX() >> 4, p.getZ() >> 4));
                    if (chunk == null) throw new AssertionError("outside generated Nether neighborhood " + p);
                    return chunk.getBlockState(p);
                });
                check(natural.getBlockState(new BlockPos(cx * 16 + 8, 200, cz * 16 + 8)).isAir(),
                        "actual noise terrain has no cobalt host at formerly mapped y200");
                GeneralConfig.enablePlutoniumOre = true;
                for (int kind = 0; kind < entries.size(); kind++) {
                    Object entry = entries.get(kind);
                    writes.clear();
                    for (int attemptSeed = 0; attemptSeed < 16; attemptSeed++)
                        place(natural, generator, entry, seed + attemptSeed, new BlockPos(cx * 16, 0, cz * 16));
                    totals[kind] += writes.size();
                    check(writes.keySet().stream().noneMatch(p -> p.getY() >= 128), "actual natural ores stay in generated terrain");
                    writes.clear();
                    for (int attemptSeed = 0; attemptSeed < 16; attemptSeed++)
                        oldMappedEntry(natural, entry, seed + attemptSeed, new BlockPos(cx * 16, 0, cz * 16), kind);
                    oldTotals[kind] += writes.size();
                }
                if (next[0] == seeds.length) {
                    for (int kind = 0; kind < IDS.length; kind++) check(totals[kind] > 0,
                            "source-rate attempts place this ore in fixed real Nether noise samples " + IDS[kind]);
                    check(oldTotals[5] == 0 && totals[5] > 0, "old 256-height cobalt placement fails; actual terrain-height placement succeeds");
                    HbmNtm.LOGGER.info("NETHER_REAL_NOISE_4_SAMPLES_16_REPEATS ids={} oldBuildHeightCounts={} terrainHeightCounts={}",
                            java.util.Arrays.toString(IDS), java.util.Arrays.toString(oldTotals), java.util.Arrays.toString(totals));
                    helper.succeed();
                }
            } catch (Exception exception) { throw new RuntimeException(exception); }
            finally { GeneralConfig.enablePlutoniumOre = savedPlutonium; }
        });
    }

    private static void oldMappedEntry(WorldGenLevel level, Object entry, long seed, BlockPos origin, int index) throws Exception {
        var type = Class.forName(LegacyOreSetFeature.class.getName() + "$LegacyOreTarget");
        var factory = method(type, "rule", net.minecraft.world.level.levelgen.structure.templatesystem.RuleTest.class, BlockState.class);
        Object target = factory.invoke(null, new net.minecraft.world.level.levelgen.structure.templatesystem.BlockMatchTest(Blocks.NETHERRACK),
                ModBlocks.legacyBlock("ore_nether_" + IDS[index]).get().defaultBlockState());
        var minable = method(LegacyOreSetFeature.class, "placeLegacyMinable", WorldGenLevel.class, RandomSource.class,
                BlockPos.class, List.class, int.class);
        var random = RandomSource.create(seed);
        for (int attempt = 0; attempt < COUNTS[index]; attempt++) {
            int x = origin.getX() + random.nextInt(16);
            int y = (int) Math.floor((MIN[index] + random.nextInt(VARIANCE[index])) / 127.0D * 255.0D);
            int z = origin.getZ() + random.nextInt(16);
            minable.invoke(null, level, random, new BlockPos(x, y, z), List.of(target), SIZES[index]);
        }
    }

    private static NoiseBasedChunkGenerator generator(GameTestHelper helper, boolean nether) {
        var registries = helper.getLevel().registryAccess();
        var settings = registries.registryOrThrow(Registries.NOISE_SETTINGS)
                .getHolderOrThrow(nether ? NoiseGeneratorSettings.NETHER : NoiseGeneratorSettings.OVERWORLD);
        var biomes = MultiNoiseBiomeSource.createFromPreset(registries.registryOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                .getHolderOrThrow(nether ? MultiNoiseBiomeSourceParameterLists.NETHER : MultiNoiseBiomeSourceParameterLists.OVERWORLD));
        return new NoiseBasedChunkGenerator(biomes, settings);
    }
    private static boolean place(WorldGenLevel level, ChunkGenerator generator, Object entry, long seed, BlockPos origin) throws Exception {
        return place(level, generator, entry, RandomSource.create(seed), origin);
    }
    private static boolean place(WorldGenLevel level, ChunkGenerator generator, Object entry, RandomSource random, BlockPos origin) throws Exception {
        return (boolean) method(LegacyOreSetFeature.class, "placeEntry", FeaturePlaceContext.class, entry.getClass())
                .invoke(ModFeatures.LEGACY_ORE_SET.get(), new FeaturePlaceContext<>(Optional.empty(), level, generator, random, origin,
                        new LegacyOreSetFeature.Configuration("nether")), entry);
    }
    private static List<?> entries() throws Exception {
        var field = LegacyOreSetFeature.class.getDeclaredField("NETHER"); field.setAccessible(true); return (List<?>) field.get(null);
    }
    private static WorldGenLevel adapter(GameTestHelper helper, LevelHeightAccessor height, Map<BlockPos, BlockState> writes,
                                         Function<BlockPos, BlockState> base) {
        return (WorldGenLevel) Proxy.newProxyInstance(WorldGenLevel.class.getClassLoader(), new Class<?>[] {WorldGenLevel.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getMinBuildHeight" -> height.getMinBuildHeight();
                    case "getMaxBuildHeight" -> height.getMaxBuildHeight();
                    case "getHeight" -> height.getHeight();
                    case "isOutsideBuildHeight" -> height.isOutsideBuildHeight(args[0] instanceof BlockPos p ? p.getY() : (int) args[0]);
                    case "getBlockState" -> {
                        BlockPos p = (BlockPos) args[0]; var state = writes.get(p); yield state == null ? base.apply(p) : state;
                    }
                    case "setBlock" -> { writes.put(((BlockPos) args[0]).immutable(), (BlockState) args[1]); yield true; }
                    case "getBlockEntity" -> null;
                    case "registryAccess" -> helper.getLevel().registryAccess();
                    case "getLevel" -> helper.getLevel();
                    case "isClientSide" -> false;
                    case "toString" -> "NetherTerrainSnapshot";
                    default -> throw new UnsupportedOperationException("unhandled Nether adapter call " + method);
                });
    }
    private static Method method(Class<?> type, String name, Class<?>... parameters) throws NoSuchMethodException {
        var method = type.getDeclaredMethod(name, parameters); method.setAccessible(true); return method;
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
