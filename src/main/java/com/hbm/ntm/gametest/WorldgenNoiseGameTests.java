package com.hbm.ntm.gametest;

import com.hbm.config.WorldConfig;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModFeatures;
import com.hbm.ntm.worldgen.LegacyOreSetFeature;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Tests the real legacy noise and cave feature without changing worldgen rates. */
@PrefixGameTestTemplate(false)
public final class WorldgenNoiseGameTests {
    private WorldgenNoiseGameTests() { }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "worldgenNoise", timeoutTicks = 400)
    public static void ordinaryDensityDoesNotReplaceOrPreemptVanillaIron(GameTestHelper helper) throws Exception {
        var registries = helper.getLevel().registryAccess();
        var placed = registries.registryOrThrow(Registries.PLACED_FEATURE);
        var hbm = placed.get(new ResourceLocation(HbmNtm.MOD_ID, "legacy_overworld_ores"));
        check(hbm != null, "real HBM placed feature is loaded");
        var generator = helper.getLevel().getChunkSource().getGenerator();
        var biomeSet = List.copyOf(generator.getBiomeSource().possibleBiomes());
        var globalSteps = net.minecraft.world.level.biome.FeatureSorter.buildFeaturesPerStep(biomeSet,
                holder -> holder.value().getGenerationSettings().features(), true);
        var ordered = globalSteps.get(net.minecraft.world.level.levelgen.GenerationStep.Decoration.UNDERGROUND_ORES.ordinal()).features();
        int hbmIndex = ordered.indexOf(hbm);
        check(hbmIndex >= 0, "HBM ore feature appears in the actual generator biome feature graph");
        int ironKinds = 0, biomeCases = 0;
        for (String id : List.of("ore_iron_upper", "ore_iron_middle", "ore_iron_small")) {
            var iron = placed.get(new ResourceLocation("minecraft", id));
            check(iron != null, "vanilla iron placed feature remains loaded " + id);
            int ironIndex = ordered.indexOf(iron);
            check(ironIndex >= 0 && ironIndex < hbmIndex, "vanilla iron is globally placed before HBM: " + id);
            for (var holder : biomeSet) {
                var steps = holder.value().getGenerationSettings().features();
                int stage = net.minecraft.world.level.levelgen.GenerationStep.Decoration.UNDERGROUND_ORES.ordinal();
                if (steps.size() <= stage) continue;
                var local = steps.get(stage).stream().map(net.minecraft.core.Holder::value).toList();
                if (local.contains(iron) && local.contains(hbm)) {
                    check(local.indexOf(iron) < local.indexOf(hbm), "iron precedes HBM in biome " + holder.unwrapKey());
                    biomeCases++;
                }
            }
            HbmNtm.LOGGER.info("VANILLA_IRON_ORDER feature={} index={} hbmIndex={}", id, ironIndex, hbmIndex);
            ironKinds++;
        }
        var field = LegacyOreSetFeature.class.getDeclaredField("OVERWORLD"); field.setAccessible(true);
        List<?> entries = (List<?>) field.get(null);
        var place = method(LegacyOreSetFeature.class, "placeEntry", FeaturePlaceContext.class, entries.get(0).getClass());
        int protectedCases = 0;
        for (var host : List.of(Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE, Blocks.RAW_IRON_BLOCK)) {
            var state = host.defaultBlockState();
            check(!state.is(net.minecraft.tags.BlockTags.STONE_ORE_REPLACEABLES)
                            && !state.is(net.minecraft.tags.BlockTags.DEEPSLATE_ORE_REPLACEABLES)
                            && !state.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD),
                    "live tags exclude vanilla iron and large iron vein output " + host);
            Map<BlockPos, BlockState> cells = new HashMap<>();
            var level = controlledLevel(state, cells);
            for (Object entry : entries) {
                for (long seed = 0; seed < 32; seed++) {
                    check(!(boolean) place.invoke(ModFeatures.LEGACY_ORE_SET.get(), new FeaturePlaceContext<>(Optional.empty(),
                                    level, generator, RandomSource.create(seed), BlockPos.ZERO,
                                    new LegacyOreSetFeature.Configuration("overworld")), entry) && cells.isEmpty(),
                            "real ordinary and limestone entries cannot replace existing vanilla iron " + host);
                    protectedCases++;
                }
            }
        }
        check(biomeCases > 0, "loaded overworld biome graph contains vanilla iron and HBM");
        // Global feature order is per decorated source chunk, not a whole-world
        // barrier. The legacy +8 vein origin can already write into its neighbor.
        var middle = placed.get(new ResourceLocation("minecraft", "ore_iron_middle"));
        var ironConfig = (net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration) middle.feature().value().config();
        int crossBoundaryCandidates = 0;
        for (long seed = 0; seed < 32; seed++) {
            Map<BlockPos, BlockState> cells = new HashMap<>();
            var level = controlledLevel(Blocks.STONE.defaultBlockState(), cells);
            var random = RandomSource.create(seed);
            for (Object entry : entries) {
                place.invoke(ModFeatures.LEGACY_ORE_SET.get(), new FeaturePlaceContext<>(Optional.empty(), level, generator,
                        random, new BlockPos(-16, 0, -16), new LegacyOreSetFeature.Configuration("overworld")), entry);
            }
            for (var cell : cells.entrySet()) {
                var pos = cell.getKey();
                if (pos.getX() < 0 || pos.getX() >= 16 || pos.getZ() < 0 || pos.getZ() >= 16
                        || pos.getY() < -24 || pos.getY() > 56) continue;
                boolean stoneEligible = false, hbmEligible = false;
                for (var target : ironConfig.targetStates) {
                    stoneEligible |= target.target.test(Blocks.STONE.defaultBlockState(), RandomSource.create(0));
                    hbmEligible |= target.target.test(cell.getValue(), RandomSource.create(0));
                }
                check(stoneEligible && !hbmEligible, "HBM crossing a source-chunk boundary can remove a later iron host");
                crossBoundaryCandidates++;
            }
        }
        check(crossBoundaryCandidates > 0, "source +8 veins really cross into a neighboring iron-height region");
        HbmNtm.LOGGER.info("VANILLA_IRON_CROSS_CHUNK_HOSTS seeds=32 neighbor=0,0 source=-1,-1 y=-24..56 blockedHostCandidates={}",
                crossBoundaryCandidates);
        HbmNtm.LOGGER.info("VANILLA_IRON_DENSITY_PROTECTION ironFeatures={} biomeOrderCases={} protectedPlacementCases={}",
                ironKinds, biomeCases, protectedCases);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "worldgenNoise", timeoutTicks = 400)
    public static void ordinaryOverworldDensityTriplesAttemptsAndKeepsModernHostsAndHeight(GameTestHelper helper)
            throws Exception {
        String[] names = {"ore_uranium", "ore_thorium", "ore_titanium", "ore_sulfur", "ore_aluminium",
                "ore_fluorite", "ore_niter", "ore_tungsten", "ore_lead", "ore_beryllium", "ore_rare",
                "ore_lignite", "ore_asbestos", "ore_cinnebar", "ore_cobalt", "cluster_iron",
                "cluster_titanium", "cluster_aluminium", "cluster_copper"};
        String[] configs = {"uraniumSpawn", "thoriumSpawn", "titaniumSpawn", "sulfurSpawn", "aluminiumSpawn",
                "fluoriteSpawn", "niterSpawn", "tungstenSpawn", "leadSpawn", "berylliumSpawn", "rareSpawn",
                "ligniteSpawn", "asbestosSpawn", "cinnebarSpawn", "cobaltSpawn", "ironClusterSpawn",
                "titaniumClusterSpawn", "aluminiumClusterSpawn", "copperClusterSpawn"};
        // Source table tuples: count, WorldGenMinable size, old minimum, variance.
        int[][] tuples = {{6,5,5,20}, {7,5,5,25}, {8,6,5,30}, {5,8,5,30}, {7,6,5,40},
                {6,4,5,45}, {6,6,5,30}, {10,8,5,30}, {6,9,5,30}, {6,4,5,30}, {6,5,5,20},
                {2,24,35,25}, {4,4,16,16}, {1,4,8,16}, {2,4,4,8}, {4,6,15,45},
                {2,6,15,30}, {3,6,15,35}, {4,6,15,20}};
        var field = LegacyOreSetFeature.class.getDeclaredField("OVERWORLD"); field.setAccessible(true);
        List<?> entries = (List<?>) field.get(null);
        Class<?> type = entries.get(0).getClass();
        Method name = method(type, "blockName");
        Method place = method(LegacyOreSetFeature.class, "placeEntry", FeaturePlaceContext.class, type);
        Method count = method(LegacyOreSetFeature.class, "densityAdjustedVeinCount", type);
        Method geometry = method(AlexandriteWorldgenGameTests.class, "legacyMinableCells", Random.class,
                BlockPos.class, int.class);
        int cases = 0;
        long baselineBlocks = 0, compensatedBlocks = 0;
        for (int index = 0; index < names.length; index++) {
            Object entry = null;
            for (Object candidate : entries) if (names[index].equals(name.invoke(candidate))) entry = candidate;
            check(entry != null, "missing ordinary ore " + names[index]);
            int[] tuple = tuples[index];
            check((int) method(type, "size").invoke(entry) == tuple[1]
                            && (int) method(type, "oldMinY").invoke(entry) == tuple[2]
                            && (int) method(type, "oldVariance").invoke(entry) == tuple[3],
                    "source size and recorded height band remain intact for " + names[index]);
            var config = WorldConfig.class.getField(configs[index]); int saved = config.getInt(null);
            try {
                config.setInt(null, tuple[0]);
                check((int) count.invoke(null, entry) == tuple[0] * 3, "exact triple ordinary attempts");
                for (BlockState host : new BlockState[] {Blocks.STONE.defaultBlockState(),
                        Blocks.DEEPSLATE.defaultBlockState(), Blocks.BEDROCK.defaultBlockState()}) {
                    for (long seed = 0; seed < 32; seed++) {
                        Map<BlockPos, BlockState> cells = new HashMap<>();
                        WorldGenLevel level = controlledLevel(host, cells);
                        Random oracle = new Random(seed);
                        Set<BlockPos> expected = new HashSet<>();
                        int baseline = 0;
                        for (int attempt = 0; attempt < tuple[0] * 3; attempt++) {
                            int x = oracle.nextInt(16);
                            int oldY = tuple[2] + oracle.nextInt(tuple[3]);
                            int z = oracle.nextInt(16);
                            int y = -64 + (int) Math.floor(oldY / 127.0D * 383.0D);
                            @SuppressWarnings("unchecked") Set<BlockPos> vein = (Set<BlockPos>) geometry.invoke(null,
                                    oracle, new BlockPos(x, y, z), tuple[1]);
                            expected.addAll(vein);
                            if (attempt + 1 == tuple[0]) baseline = expected.size();
                        }
                        if (host.is(Blocks.BEDROCK)) expected.clear();
                        RandomSource random = RandomSource.create(seed);
                        boolean generated = (boolean) place.invoke(ModFeatures.LEGACY_ORE_SET.get(),
                                new FeaturePlaceContext<>(Optional.empty(), level, helper.getLevel().getChunkSource().getGenerator(),
                                        random, BlockPos.ZERO, new LegacyOreSetFeature.Configuration("overworld")), entry);
                        check(cells.keySet().equals(expected) && generated == !expected.isEmpty(),
                                "actual tripled coordinate set and host exclusion " + names[index] + " seed=" + seed + " host=" + host);
                        check(random.nextLong() == oracle.nextLong(), "exact tripled source random stream " + names[index]);
                        String result = host.is(Blocks.DEEPSLATE) && !names[index].equals("ore_lignite")
                                ? "deepslate_" + names[index] : names[index];
                        var ore = ModBlocks.legacyBlock(result).get();
                        check(cells.values().stream().allMatch(state -> state.is(ore)), "modern host variant " + result);
                        if (host.is(Blocks.STONE)) { baselineBlocks += baseline; compensatedBlocks += cells.size(); }
                        cases++;
                    }
                }
                for (int live : new int[] {1, 3, 0, -1}) {
                    config.setInt(null, live);
                    check((int) count.invoke(null, entry) == (live > 0 ? live * 3 : live), "live count compensation");
                    if (live <= 0) {
                        RandomSource random = RandomSource.create(74), oracle = RandomSource.create(74);
                        Map<BlockPos, BlockState> cells = new HashMap<>();
                        check(!(boolean) place.invoke(ModFeatures.LEGACY_ORE_SET.get(), new FeaturePlaceContext<>(Optional.empty(),
                                        controlledLevel(Blocks.STONE.defaultBlockState(), cells), helper.getLevel().getChunkSource().getGenerator(),
                                        random, BlockPos.ZERO, new LegacyOreSetFeature.Configuration("overworld")), entry)
                                        && cells.isEmpty() && random.nextLong() == oracle.nextLong(), "disabled ore has no writes or random draws");
                    }
                }
            } finally { config.setInt(null, saved); }
        }
        // Guard the scope through the production consumer, including unchanged special-gate entries.
        for (String table : List.of("OVERWORLD", "NETHER", "END")) {
            var tableField = LegacyOreSetFeature.class.getDeclaredField(table); tableField.setAccessible(true);
            for (Object entry : (List<?>) tableField.get(null)) {
                String id = (String) name.invoke(entry);
                int raw = (int) method(LegacyOreSetFeature.class, "configuredVeinCount", type).invoke(null, entry);
                boolean compensated = List.of(names).contains(id) || id.equals("stone_resource_limestone");
                check((int) count.invoke(null, entry) == (compensated ? raw * 3 : raw),
                        "compensation is limited to nineteen ordinary entries and the requested limestone: " + id);
            }
        }
        var gneiss = LegacyOreSetFeature.class.getDeclaredField("GNEISS_ORES"); gneiss.setAccessible(true);
        for (Object entry : (List<?>) gneiss.get(null)) {
            String id = (String) method(entry.getClass(), "blockName").invoke(entry);
            int expected = switch (id) {
                case "ore_gneiss_iron" -> 25; case "ore_gneiss_gold" -> 10;
                case "ore_gneiss_uranium" -> WorldConfig.uraniumSpawn * 3;
                case "ore_gneiss_asbestos" -> WorldConfig.asbestosSpawn * 3;
                case "ore_gneiss_lithium" -> WorldConfig.lithiumSpawn;
                case "ore_gneiss_rare" -> WorldConfig.rareSpawn;
                case "ore_gneiss_gas" -> WorldConfig.gassshaleSpawn * 3;
                default -> throw new AssertionError("Unexpected gneiss entry " + id);
            };
            check((int) method(LegacyOreSetFeature.class, "configuredGneissVeinCount", entry.getClass()).invoke(null, entry)
                    == expected, "shared source counts do not multiply gneiss twice " + id);
        }
        check(compensatedBlocks > baselineBlocks * 2.5 && compensatedBlocks < baselineBlocks * 3.5,
                "controlled source geometry gives approximately three times the aggregate blocks");
        HbmNtm.LOGGER.info("ORDINARY_ORE_DENSITY entries=19 seeds=32 hosts=3 cases={} mappedBaselineBlocks={} compensatedBlocks={}",
                cases, baselineBlocks, compensatedBlocks);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "worldgenNoise", timeoutTicks = 400)
    public static void limestoneDensityTriplesWithModernRangeAndBaseStoneHosts(GameTestHelper helper) throws Exception {
        var field = LegacyOreSetFeature.class.getDeclaredField("OVERWORLD"); field.setAccessible(true);
        Object entry = null;
        for (Object candidate : (List<?>) field.get(null)) {
            if (method(candidate.getClass(), "blockName").invoke(candidate).equals("stone_resource_limestone")) entry = candidate;
        }
        check(entry != null, "limestone remains in the real overworld entry table");
        Class<?> type = entry.getClass();
        check((boolean) method(type, "baseStoneTarget").invoke(entry)
                        && (boolean) method(type, "limestoneDeepExtension").invoke(entry)
                        && (int) method(type, "size").invoke(entry) == 16,
                "limestone retains its modern extended range, full base-stone host and source size");
        Method place = method(LegacyOreSetFeature.class, "placeEntry", FeaturePlaceContext.class, type);
        Method count = method(LegacyOreSetFeature.class, "densityAdjustedVeinCount", type);
        Method geometry = method(AlexandriteWorldgenGameTests.class, "legacyMinableCells", Random.class, BlockPos.class, int.class);
        int saved = WorldConfig.limestoneSpawn, cases = 0;
        long baselineBlocks = 0, compensatedBlocks = 0;
        try {
            check(saved == 5 && (int) count.invoke(null, entry) == 15, "five baseline attempts become fifteen actual attempts");
            for (int configured : new int[] {1, 3, 5}) {
                WorldConfig.limestoneSpawn = configured;
                for (var host : List.of(Blocks.STONE, Blocks.DEEPSLATE, Blocks.GRANITE, Blocks.AIR, Blocks.BEDROCK)) {
                    for (long seed = 0; seed < 32; seed++) {
                        Map<BlockPos, BlockState> cells = new HashMap<>();
                        WorldGenLevel level = controlledLevel(host.defaultBlockState(), cells);
                        Random oracle = new Random(seed);
                        Set<BlockPos> expected = new HashSet<>();
                        int baseline = 0;
                        for (int attempt = 0; attempt < configured * 3; attempt++) {
                            int x = oracle.nextInt(16);
                            oracle.nextInt(30); // Existing oldY draw precedes the modern limestone height draw.
                            int z = oracle.nextInt(16);
                            int y = -40 + oracle.nextInt(139); // Recorded inclusive modern origin range -40..98.
                            @SuppressWarnings("unchecked") Set<BlockPos> vein = (Set<BlockPos>) geometry.invoke(null,
                                    oracle, new BlockPos(x, y, z), 16);
                            expected.addAll(vein);
                            if (attempt + 1 == configured) baseline = expected.size();
                        }
                        if (host == Blocks.AIR || host == Blocks.BEDROCK) expected.clear();
                        RandomSource random = RandomSource.create(seed);
                        boolean generated = (boolean) place.invoke(ModFeatures.LEGACY_ORE_SET.get(), new FeaturePlaceContext<>(Optional.empty(),
                                level, helper.getLevel().getChunkSource().getGenerator(), random, BlockPos.ZERO,
                                new LegacyOreSetFeature.Configuration("overworld")), entry);
                        check(cells.keySet().equals(expected) && generated == !expected.isEmpty(),
                                "real limestone coordinates match source geometry in modern range, count=" + configured + " host=" + host + " seed=" + seed);
                        check(random.nextLong() == oracle.nextLong(), "exact limestone attempt count and random stream");
                        var limestone = ModBlocks.legacyBlock("stone_resource_limestone").get();
                        check(cells.values().stream().allMatch(state -> state.is(limestone)), "all eligible hosts use the same limestone block");
                        if (configured == 5 && host == Blocks.STONE) { baselineBlocks += baseline; compensatedBlocks += cells.size(); }
                        cases++;
                    }
                }
            }
            for (int disabled : new int[] {0, -1}) {
                WorldConfig.limestoneSpawn = disabled;
                check((int) count.invoke(null, entry) == disabled, "nonpositive limestone counts remain disabled");
            }
        } finally { WorldConfig.limestoneSpawn = saved; }
        check(compensatedBlocks > baselineBlocks * 2.5 && compensatedBlocks < baselineBlocks * 3.5,
                "controlled limestone total increases approximately threefold");
        HbmNtm.LOGGER.info("LIMESTONE_DENSITY cases={} seeds=32 hosts=5 baselineBlocks={} compensatedBlocks={}",
                cases, baselineBlocks, compensatedBlocks);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "worldgenNoise", timeoutTicks = 600)
    public static void tikiteGeneratesOnlyOnEndMainIsland(GameTestHelper helper) {
        var end = helper.getLevel().getServer().getLevel(Level.END);
        check(end != null, "Missing End dimension");
        var registries = end.registryAccess();
        var feature = registries.registryOrThrow(Registries.PLACED_FEATURE)
                .get(new ResourceLocation(HbmNtm.MOD_ID, "legacy_end_ores"));
        check(feature != null, "Missing placed feature legacy_end_ores");
        var biomes = registries.registryOrThrow(Registries.BIOME);
        for (var biome : biomes.entrySet()) {
            boolean injected = biome.getValue().getGenerationSettings().hasFeature(feature);
            check(injected == biome.getKey().equals(Biomes.THE_END), "Wrong Tikite injection in " + biome.getKey());
        }

        // Read freshly decorated chunks without placing the feature or changing its spawn rate.
        var ore = ModBlocks.legacyBlock("ore_tikite").get();
        int[] count = {0};
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                end.getChunk(x, z).findBlocks(state -> state.is(ore), (pos, state) -> count[0]++);
            }
        }
        check(count[0] > 0, "No natural Tikite in 25 central End chunks");
        HbmNtm.LOGGER.info("Natural Tikite in 25 central End chunks: {}", count[0]);
        helper.succeed();
    }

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
