package com.hbm.ntm.gametest;

import com.hbm.config.GeneralConfig;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.blockentity.BedrockOreDepositBlockEntity;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModFeatures;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.worldgen.ColtanDepositUtil;
import com.hbm.ntm.worldgen.LegacyOreSetFeature;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Executes both coltan host entries and the real bottom node/BlockEntity path. */
@PrefixGameTestTemplate(false)
public final class ColtanWorldgenGameTests {
    private ColtanWorldgenGameTests() { }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "coltanWorldgen")
    public static void coltanCentersAndRingsPreserveLegacyResultsUnderConcurrentLoad(GameTestHelper helper) throws Exception {
        var seeds = new ArrayList<Long>();
        for (long seed : new long[] {0, 1, -1, 42, Long.MIN_VALUE, Long.MAX_VALUE, Long.MAX_VALUE - 4, Long.MIN_VALUE + 4})
            seeds.add(seed);
        Random samples = new Random(0xC017A);
        for (int i = 0; i < 256; i++) seeds.add(samples.nextLong());
        int comparisons = 0;
        // Includes eviction/reload and seed+5 overflow, with an independent copy
        // of the original formula as the oracle rather than the cached method.
        for (int pass = 0; pass < 2; pass++) for (long seed : seeds) {
            Random legacy = new Random(seed + 5L);
            int cx = (int) (legacy.nextGaussian() * 1500.0D);
            int cz = (int) (legacy.nextGaussian() * 1500.0D);
            BlockPos expected = new BlockPos(cx, 0, cz);
            check(ColtanDepositUtil.center(seed).equals(expected), "center preserves original Gaussian sequence for " + seed);
            for (int ring : new int[] {Integer.MIN_VALUE, -1, 0, 1, 2, 3, 4, 5, 750, 751, Integer.MAX_VALUE}) {
                int range = 750 / Math.max(1, ring);
                for (int[] point : new int[][] {
                        {cx, cz}, {cx - range, cz - range}, {cx + range, cz + range},
                        {cx - range - 1, cz}, {cx + range + 1, cz},
                        {cx, cz - range - 1}, {cx, cz + range + 1},
                        {Integer.MIN_VALUE, Integer.MAX_VALUE}, {Integer.MAX_VALUE, Integer.MIN_VALUE}}) {
                    int x = point[0], z = point[1];
                    boolean inside = x <= cx + range && x >= cx - range && z <= cz + range && z >= cz - range;
                    check(ColtanDepositUtil.isInsideDepositRing(seed, x, z, ring) == inside,
                            "ring keeps inclusive source bounds for seed=" + seed + " ring=" + ring);
                    if (ring == 1) check(ColtanDepositUtil.isInsideDeposit(seed, x, z) == inside, "default ring stays identical");
                    comparisons++;
                }
            }
        }
        var workers = Executors.newFixedThreadPool(8);
        try {
            var jobs = new ArrayList<Callable<Integer>>();
            for (int worker = 0; worker < 8; worker++) {
                final long seed = seeds.get(worker);
                Random legacy = new Random(seed + 5L);
                final BlockPos expected = new BlockPos((int) (legacy.nextGaussian() * 1500.0D), 0,
                        (int) (legacy.nextGaussian() * 1500.0D));
                jobs.add(() -> {
                    for (int i = 0; i < 100000; i++) {
                        check(ColtanDepositUtil.center(seed).equals(expected), "parallel lookup does not mix seeds");
                        int ring = i % 5 + 1, range = 750 / ring;
                        check(ColtanDepositUtil.isInsideDepositRing(seed, expected.getX() + range, expected.getZ(), ring),
                                "parallel ring includes boundary");
                        check(!ColtanDepositUtil.isInsideDepositRing(seed, expected.getX() + range + 1, expected.getZ(), ring),
                                "parallel ring excludes next block");
                    }
                    return 100000;
                });
            }
            int lookups = 0;
            for (var result : workers.invokeAll(jobs, 30, TimeUnit.SECONDS)) lookups += result.get();
            HbmNtm.LOGGER.info("COLTAN_CENTER_PARITY={} CONCURRENT_ITERATIONS={} JAVA={}", comparisons, lookups,
                    System.getProperty("java.runtime.version"));
        } finally {
            workers.shutdownNow();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "coltanWorldgen")
    public static void coltanDepositGeneratesBothHostsAndRespectsLocationAndDisable(GameTestHelper helper) throws Exception {
        Map<String, Object> saved = saveConfig();
        try {
            GeneralConfig.enableColtanDepsoit = GeneralConfig.enableColtanDeposit = GeneralConfig.enable528ColtanDeposit = true;
            GeneralConfig.enableColtanSpawning = GeneralConfig.enable528ColtanSpawn = false;
            var feature = (LegacyOreSetFeature) ModFeatures.LEGACY_ORE_SET.get();
            var place = LegacyOreSetFeature.class.getDeclaredMethod("placeColtanOres", FeaturePlaceContext.class);
            place.setAccessible(true);
            long worldSeed = 42;
            BlockPos center = ColtanDepositUtil.center(worldSeed);
            BlockPos origin = new BlockPos(Math.floorDiv(center.getX(), 16) * 16, 0, Math.floorDiv(center.getZ(), 16) * 16);
            for (boolean deep : new boolean[] {false, true}) {
                var writes = new HashMap<BlockPos, BlockState>();
                BlockState host = (deep ? Blocks.DEEPSLATE : Blocks.STONE).defaultBlockState();
                WorldGenLevel level = controlled(worldSeed, host, writes);
                for (int seed = 0; seed < 32; seed++) {
                    place.invoke(feature, new FeaturePlaceContext<>(Optional.empty(), level,
                            helper.getLevel().getChunkSource().getGenerator(), RandomSource.create(seed), origin,
                            new LegacyOreSetFeature.Configuration("overworld")));
                }
                Block expected = ModBlocks.legacyBlock(deep ? "deepslate_ore_coltan" : "ore_coltan").get();
                check(!writes.isEmpty() && writes.values().stream().allMatch(state -> state.is(expected)),
                        "actual deposit entry generates only the matching stone/deepslate host");
                check(writes.keySet().stream().allMatch(pos -> pos.getY() >= -23 && pos.getY() <= 55),
                        "coltan remains in its mapped source mineral band, never the bottom-only depth deposit");
                HbmNtm.LOGGER.info("COLTAN_HOST={} BLOCKS={}", deep ? "deepslate" : "stone", writes.size());
                writes.clear();
                place.invoke(feature, new FeaturePlaceContext<>(Optional.empty(), level,
                        helper.getLevel().getChunkSource().getGenerator(), RandomSource.create(7), origin.offset(4096, 0, 4096),
                        new LegacyOreSetFeature.Configuration("overworld")));
                check(writes.isEmpty(), "deposit-only default does not generate outside its source geographic region");
            }
            GeneralConfig.enableColtanDepsoit = GeneralConfig.enableColtanDeposit = GeneralConfig.enable528ColtanDeposit = false;
            var writes = new HashMap<BlockPos, BlockState>();
            place.invoke(feature, new FeaturePlaceContext<>(Optional.empty(), controlled(worldSeed, Blocks.DEEPSLATE.defaultBlockState(), writes),
                    helper.getLevel().getChunkSource().getGenerator(), RandomSource.create(7), origin,
                    new LegacyOreSetFeature.Configuration("overworld")));
            check(writes.isEmpty(), "disabling both configured coltan paths suppresses generation");
        } finally { restore(saved); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "coltanWorldgen")
    public static void bedrockColtanGeneratesOnlyAtWorldBottomWithConfiguredResource(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        Map<String, Object> saved = saveConfig();
        BlockPos origin = helper.absolutePos(new BlockPos(256, 0, 256));
        int minY = level.getMinBuildHeight();
        var cells = new ArrayList<BlockPos>();
        var previous = new ArrayList<BlockState>();
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(origin.getX() + 4, minY, origin.getZ() + 4),
                new BlockPos(origin.getX() + 13, minY + 7, origin.getZ() + 13))) {
            cells.add(pos.immutable()); previous.add(level.getBlockState(pos));
        }
        try {
            GeneralConfig.enableBedrockDepsoit = false;
            GeneralConfig.enableBedrockSpawning = true;
            GeneralConfig.bedrockColtanFrequency = 50;
            for (BlockPos cell : cells) level.setBlock(cell,
                    (cell.getY() <= minY + 4 ? Blocks.BEDROCK : Blocks.DEEPSLATE).defaultBlockState(), Block.UPDATE_NONE);
            var feature = ModFeatures.LEGACY_ORE_SET.get();
            var place = LegacyOreSetFeature.class.getDeclaredMethod("placeBedrockColtanOres", FeaturePlaceContext.class);
            place.setAccessible(true);
            int successfulSeed = -1;
            for (int seed = 0; seed < 10000; seed++) {
                var random = RandomSource.create(seed); random.nextInt(2); random.nextInt(2);
                if (random.nextInt(50) == 0) { successfulSeed = seed; break; }
            }
            check(successfulSeed >= 0, "fixed search finds actual configured 1/50 branch without changing its rate");
            check((boolean) place.invoke(feature, new FeaturePlaceContext<>(Optional.empty(), level,
                    level.getChunkSource().getGenerator(), RandomSource.create(successfulSeed), origin,
                    new LegacyOreSetFeature.Configuration("overworld"))), "actual bedrock coltan entry generates nodes");
            var node = ModBlocks.legacyBlock("ore_bedrock_coltan").get(); int nodes = 0;
            for (BlockPos cell : cells) if (level.getBlockState(cell).is(node)) {
                nodes++;
                check(cell.getY() == minY, "bedrock coltan never generates above the actual dimension floor");
                check(level.getBlockEntity(cell) instanceof BedrockOreDepositBlockEntity, "node has its real registered deposit BE");
                var deposit = (BedrockOreDepositBlockEntity) level.getBlockEntity(cell);
                check(deposit.getResource().is(ModItems.legacyItem("fragment_coltan").get())
                                && deposit.getTier() == 1 && deposit.getRequiredFluid() == HbmFluids.NONE
                                && deposit.getRequiredFluidAmount() == 0,
                        "generated resource/tier/fluid contract is usable by existing excavators");
            }
            check(nodes > 0 && nodes <= 9, "bottom 3x3 includes at least the mandatory center node");
            check(cells.stream().anyMatch(cell -> cell.getY() > minY && level.getBlockState(cell).is(ModBlocks.legacyBlock("stone_depth").get())),
                    "source bottom node protective depth-rock cap is generated");
            HbmNtm.LOGGER.info("BEDROCK_COLTAN_BOTTOM={} NODES={} RATE=50", minY, nodes);
        } finally {
            restore(saved);
            for (int i = 0; i < cells.size(); i++) level.setBlock(cells.get(i), previous.get(i), Block.UPDATE_NONE);
        }
        helper.succeed();
    }

    private static WorldGenLevel controlled(long seed, BlockState host, Map<BlockPos, BlockState> writes) {
        return (WorldGenLevel) Proxy.newProxyInstance(WorldGenLevel.class.getClassLoader(), new Class<?>[] {WorldGenLevel.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getSeed" -> seed;
                    case "getMinBuildHeight" -> -64;
                    case "getMaxBuildHeight" -> 320;
                    case "getHeight" -> 384;
                    case "isOutsideBuildHeight" -> { int y = args[0] instanceof BlockPos p ? p.getY() : (int) args[0]; yield y < -64 || y >= 320; }
                    case "getBlockState" -> writes.getOrDefault((BlockPos) args[0], host);
                    case "setBlock" -> { writes.put(((BlockPos) args[0]).immutable(), (BlockState) args[1]); yield true; }
                    case "toString" -> "ColtanHostContract";
                    default -> throw new AssertionError("Unexpected coltan world access: " + method);
                });
    }
    private static Map<String, Object> saveConfig() throws Exception {
        var saved = new LinkedHashMap<String, Object>();
        for (String name : new String[] {"enableColtanDepsoit", "enableColtanDeposit", "enable528ColtanDeposit",
                "enableColtanSpawning", "enable528ColtanSpawn", "enableBedrockDepsoit", "enableBedrockSpawning", "bedrockColtanFrequency"})
            saved.put(name, GeneralConfig.class.getField(name).get(null));
        return saved;
    }
    private static void restore(Map<String, Object> saved) throws Exception {
        for (var entry : saved.entrySet()) GeneralConfig.class.getField(entry.getKey()).set(null, entry.getValue());
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
