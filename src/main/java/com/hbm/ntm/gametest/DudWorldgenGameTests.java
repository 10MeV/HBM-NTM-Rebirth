package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.CrashedBombBlock;
import com.hbm.ntm.block.CrashedBombType;
import com.hbm.ntm.config.WorldgenConfig;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModFeatures;
import com.hbm.ntm.worldgen.LegacySurfaceFixturesFeature;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class DudWorldgenGameTests {
    private DudWorldgenGameTests() { }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "dudWorldgen")
    public static void dudShippedBiomeChainAndFourTypesKeepLegacyRandomOrder(GameTestHelper helper) {
        var real = helper.getLevel();
        var id = new ResourceLocation(HbmNtm.MOD_ID, "legacy_surface_fixtures");
        var configured = real.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).get(id);
        var placed = real.registryAccess().registryOrThrow(Registries.PLACED_FEATURE).get(id);
        check(configured != null && configured.feature() == ModFeatures.LEGACY_SURFACE_FIXTURES.get(), "registered feature");
        check(placed != null && placed.feature().value() == configured && placed.placement().size() == 1,
                "shipped placement has one biome filter, without a second rarity/height roll");
        int biomes = 0;
        for (var biome : real.registryAccess().registryOrThrow(Registries.BIOME).getTagOrEmpty(BiomeTags.IS_OVERWORLD)) {
            var steps = biome.value().getGenerationSettings().features();
            int stage = GenerationStep.Decoration.VEGETAL_DECORATION.ordinal();
            check(steps.size() > stage && steps.get(stage).stream().anyMatch(holder -> holder.value() == placed),
                    "live biome modifier connects surface fixtures: " + biome.unwrapKey());
            biomes++;
        }
        check(biomes > 0, "overworld biome tag");
        int mode = WorldgenConfig.legacySurfaceFixtureMapFeaturesMode();
        int rarity = WorldgenConfig.dudSpawnChunks();
        int broadcaster = WorldgenConfig.broadcasterSpawnChunks();
        int mines = WorldgenConfig.landmineSpawnChunks();
        int chlorine = WorldgenConfig.chlorineGeyserSpawnChunks();
        var seen = EnumSet.noneOf(CrashedBombType.class);
        int attempts = 0;
        try {
            WorldgenConfig.LEGACY_SURFACE_FIXTURE_MAP_FEATURES_MODE.set(1);
            WorldgenConfig.DUD_SPAWN_CHUNKS.set(500);
            WorldgenConfig.BROADCASTER_SPAWN_CHUNKS.set(0);
            WorldgenConfig.LANDMINE_SPAWN_CHUNKS.set(0);
            WorldgenConfig.CHLORINE_GEYSER_SPAWN_CHUNKS.set(0);
            BlockPos origin = new BlockPos(-32, 0, -48);
            for (long seed = 0; seed < 100000 && attempts < 64; seed++) {
                RandomSource oracle = RandomSource.create(seed);
                if (oracle.nextInt(500) != 0) continue;
                int x = origin.getX() + 8 + oracle.nextInt(16);
                int z = origin.getZ() + 8 + oracle.nextInt(16);
                oracle.nextInt(1);
                var type = CrashedBombType.byLegacyOrdinal(oracle.nextInt(4));
                if (oracle.nextInt(2000) == 0) continue; // The unrelated lantern is covered by its own suite.
                var cells = new HashMap<BlockPos, BlockState>();
                var level = controlledLevel(real, cells, -20);
                var random = RandomSource.create(seed);
                check(ModFeatures.LEGACY_SURFACE_FIXTURES.get().place(context(level, random, origin)), "wild dud placed");
                check(cells.size() == 1 && cells.get(new BlockPos(x, -19, z)) == ModBlocks.CRASHED_BOMB.get()
                        .defaultBlockState().setValue(CrashedBombBlock.TYPE, type), "exact offset, negative surface and type");
                check(random.nextLong() == oracle.nextLong(), "source draw order including nextInt(1) and following fixtures");
                seen.add(type);
                attempts++;
            }
            check(attempts == 64 && seen.size() == 4, "all four source ordinals occur in real surface entry");
        } finally {
            WorldgenConfig.LEGACY_SURFACE_FIXTURE_MAP_FEATURES_MODE.set(mode);
            WorldgenConfig.DUD_SPAWN_CHUNKS.set(rarity);
            WorldgenConfig.BROADCASTER_SPAWN_CHUNKS.set(broadcaster);
            WorldgenConfig.LANDMINE_SPAWN_CHUNKS.set(mines);
            WorldgenConfig.CHLORINE_GEYSER_SPAWN_CHUNKS.set(chlorine);
        }
        HbmNtm.LOGGER.info("DUD_WORLDGEN biomes={} attempts={} types={}", biomes, attempts, seen);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "dudWorldgen")
    public static void dudGroundSnowPlantAndBuildHeightMatchSource(GameTestHelper helper) throws Exception {
        Method valid = method("isDudLocationValid", WorldGenLevel.class, BlockPos.class);
        BlockPos pos = new BlockPos(0, -20, 0);
        var cells = new HashMap<BlockPos, BlockState>();
        var level = controlledLevel(helper.getLevel(), cells, -64);
        for (Block ground : new Block[] {Blocks.GRASS_BLOCK, Blocks.DIRT, Blocks.COARSE_DIRT, Blocks.PODZOL,
                Blocks.STONE, Blocks.SAND, Blocks.RED_SAND, Blocks.SANDSTONE}) {
            cells.clear();
            cells.put(pos.below(), ground.defaultBlockState());
            check((boolean) valid.invoke(null, level, pos), "source ground " + ground);
            for (Block covering : new Block[] {Blocks.SNOW, Blocks.DANDELION, Blocks.OAK_SAPLING,
                    ModBlocks.legacyBlock("mush_block").get()}) {
                cells.put(pos.below(2), ground.defaultBlockState());
                cells.put(pos.below(), covering.defaultBlockState());
                check((boolean) valid.invoke(null, level, pos), "one source snow/plant layer " + covering);
            }
        }
        for (Block rejected : new Block[] {Blocks.GRAVEL, Blocks.COBBLESTONE, Blocks.DEEPSLATE, Blocks.WATER,
                Blocks.SNOW_BLOCK, Blocks.GRASS, Blocks.FERN, Blocks.DEAD_BUSH, Blocks.VINE}) {
            cells.put(pos.below(), rejected.defaultBlockState());
            cells.put(pos.below(2), Blocks.STONE.defaultBlockState());
            check(!(boolean) valid.invoke(null, level, pos), "reject non-list ground or old non-plants material " + rejected);
        }
        cells.put(pos.below(), Blocks.SNOW.defaultBlockState());
        cells.put(pos.below(2), Blocks.SNOW.defaultBlockState());
        check(!(boolean) valid.invoke(null, level, pos), "two covering blocks do not count as one layer");
        cells.put(pos.below(), Blocks.DANDELION.defaultBlockState());
        cells.put(pos.below(2), Blocks.GRAVEL.defaultBlockState());
        check(!(boolean) valid.invoke(null, level, pos), "plants require source-listed ground below");
        cells.put(pos.below(), Blocks.STONE.defaultBlockState());
        for (Block occupied : new Block[] {Blocks.WATER, Blocks.GRASS, Blocks.SNOW, Blocks.CAVE_AIR, Blocks.VOID_AIR}) {
            cells.put(pos, occupied.defaultBlockState());
            check(!(boolean) valid.invoke(null, level, pos), "target must equal old Blocks.air " + occupied);
        }
        cells.clear();
        check(!(boolean) valid.invoke(null, level, new BlockPos(0, -64, 0)), "no support below world minimum");
        cells.put(new BlockPos(0, 319, 0), Blocks.STONE.defaultBlockState());
        check(!(boolean) valid.invoke(null, level, new BlockPos(0, 320, 0)), "no target above world maximum");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "dudWorldgen")
    public static void dudDisabledFailedSitesAndDimensionGateDoNotRollVariant(GameTestHelper helper) throws Exception {
        Method place = method("placeDud", WorldGenLevel.class, RandomSource.class, BlockPos.class);
        int rarity = WorldgenConfig.dudSpawnChunks();
        int mode = WorldgenConfig.legacySurfaceFixtureMapFeaturesMode();
        var cells = new HashMap<BlockPos, BlockState>();
        var level = controlledLevel(helper.getLevel(), cells, -20);
        try {
            for (int frequency : new int[] {0, Integer.MAX_VALUE, 1}) {
                WorldgenConfig.DUD_SPAWN_CHUNKS.set(frequency);
                RandomSource random = RandomSource.create(0), oracle = RandomSource.create(0);
                if (frequency > 0 && oracle.nextInt(frequency) == 0) {
                    int x = 8 + oracle.nextInt(16), z = 8 + oracle.nextInt(16);
                    cells.put(new BlockPos(x, -19, z), Blocks.GRASS.defaultBlockState());
                    oracle.nextInt(1);
                }
                check(!(boolean) place.invoke(null, level, random, BlockPos.ZERO), "disabled/missed/occupied site");
                check(random.nextLong() == oracle.nextLong(), "failure consumes no variant roll");
                check(cells.values().stream().noneMatch(state -> state.is(ModBlocks.CRASHED_BOMB.get())), "failure places no bomb");
                cells.clear();
            }
            WorldgenConfig.DUD_SPAWN_CHUNKS.set(1);
            WorldgenConfig.LEGACY_SURFACE_FIXTURE_MAP_FEATURES_MODE.set(0);
            check(!ModFeatures.LEGACY_SURFACE_FIXTURES.get().place(context(level, RandomSource.create(0), BlockPos.ZERO))
                    && cells.isEmpty(), "shared false gate suppresses wild dud");
            WorldgenConfig.LEGACY_SURFACE_FIXTURE_MAP_FEATURES_MODE.set(2);
            boolean structures = ((net.minecraft.world.level.storage.PrimaryLevelData) helper.getLevel().getServer()
                    .getWorldData()).worldGenOptions().generateStructures();
            check((boolean) method("surfaceFixturesEnabled", WorldGenLevel.class).invoke(null, level) == structures,
                    "flag mode follows actual world Generate Structures option");
            WorldgenConfig.LEGACY_SURFACE_FIXTURE_MAP_FEATURES_MODE.set(1);
            var nether = helper.getLevel().getServer().getLevel(Level.NETHER);
            check(nether != null && !ModFeatures.LEGACY_SURFACE_FIXTURES.get().place(context(
                    controlledLevel(nether, cells, -20), RandomSource.create(0), BlockPos.ZERO)) && cells.isEmpty(),
                    "forced map-features mode still rejects other dimensions");
            for (int surface : new int[] {-65, 319}) {
                check(!(boolean) place.invoke(null, controlledLevel(helper.getLevel(), cells, surface),
                        RandomSource.create(0), BlockPos.ZERO) && cells.isEmpty(), "empty/top column does not write outside height");
            }
        } finally {
            WorldgenConfig.DUD_SPAWN_CHUNKS.set(rarity);
            WorldgenConfig.LEGACY_SURFACE_FIXTURE_MAP_FEATURES_MODE.set(mode);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "dudWorldgen")
    public static void dudRemoteDetonationCreatesExactNuclearEntitiesBeforeTheirFirstTick(GameTestHelper helper) {
        var level = helper.getLevel();
        var block = (CrashedBombBlock) ModBlocks.CRASHED_BOMB.get();
        BlockPos pos = helper.absolutePos(new BlockPos(3, 5, 3));
        var bounds = new net.minecraft.world.phys.AABB(pos).inflate(2);
        for (var type : new CrashedBombType[] {CrashedBombType.BALEFIRE, CrashedBombType.NUKE, CrashedBombType.SALTED}) {
            try {
                level.setBlock(pos, block.defaultBlockState().setValue(CrashedBombBlock.TYPE, type), Block.UPDATE_ALL);
                var remote = com.hbm.ntm.block.RemoteDetonatableBlock.find(level, pos);
                check(remote != null && remote.detonateFromRemote(level, pos)
                        == com.hbm.ntm.block.RemoteDetonatableBlock.BombReturnCode.DETONATED, "actual remote entry " + type);
                check(level.getBlockState(pos).isAir() && level.getBlockEntity(pos) == null, "detonation removes block and BE");
                if (type == CrashedBombType.BALEFIRE) {
                    var entities = level.getEntitiesOfClass(com.hbm.ntm.entity.logic.BalefireExplosionEntity.class, bounds);
                    check(entities.size() == 1, "one balefire explosion");
                    var entity = entities.get(0);
                    var tag = entity.saveWithoutId(new net.minecraft.nbt.CompoundTag());
                    check(entity.position().equals(net.minecraft.world.phys.Vec3.atLowerCornerOf(pos))
                            && tag.getInt("destructionRange") == (int) (com.hbm.ntm.config.BombConfig.fatmanRadius() * 1.25D),
                            "source balefire integer origin and scaled radius");
                } else {
                    var entities = level.getEntitiesOfClass(com.hbm.ntm.entity.logic.NukeExplosionMk5Entity.class, bounds);
                    check(entities.size() == 1, "one MK5 explosion");
                    var entity = entities.get(0);
                    var tag = entity.saveWithoutId(new net.minecraft.nbt.CompoundTag());
                    int radius = type == CrashedBombType.NUKE ? 35 : 25;
                    check(entity.position().equals(net.minecraft.world.phys.Vec3.atCenterOf(pos))
                            && tag.getInt("strength") == radius * 2 && tag.getInt("length") == radius
                            && tag.getInt("falloutAdd") == (type == CrashedBombType.SALTED ? 25 : 0)
                            && tag.getBoolean("fallout") && !tag.getBoolean("initialized"), "source MK5/fallout factory contract");
                }
                check(block.detonateFromRemote(level, pos)
                        == com.hbm.ntm.block.RemoteDetonatableBlock.BombReturnCode.UNDEFINED, "removed dud cannot detonate twice");
            } finally {
                level.getEntitiesOfClass(com.hbm.ntm.entity.logic.BalefireExplosionEntity.class, bounds)
                        .forEach(net.minecraft.world.entity.Entity::discard);
                level.getEntitiesOfClass(com.hbm.ntm.entity.logic.NukeExplosionMk5Entity.class, bounds)
                        .forEach(net.minecraft.world.entity.Entity::discard);
                level.removeBlock(pos, false);
            }
        }
        helper.succeed();
    }

    private static FeaturePlaceContext<NoneFeatureConfiguration> context(WorldGenLevel level, RandomSource random,
            BlockPos origin) {
        return new FeaturePlaceContext<>(Optional.empty(), level, level.getLevel().getChunkSource().getGenerator(),
                random, origin, NoneFeatureConfiguration.INSTANCE);
    }

    private static WorldGenLevel controlledLevel(ServerLevel real, Map<BlockPos, BlockState> cells, int groundY) {
        return (WorldGenLevel) Proxy.newProxyInstance(WorldGenLevel.class.getClassLoader(),
                new Class<?>[] {WorldGenLevel.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "getLevel" -> real;
                    case "getMinBuildHeight" -> -64;
                    case "getMaxBuildHeight" -> 320;
                    case "getHeight" -> 384;
                    case "getSeaLevel" -> 63;
                    case "isOutsideBuildHeight" -> {
                        int y = args[0] instanceof BlockPos p ? p.getY() : (int) args[0];
                        yield y < -64 || y >= 320;
                    }
                    case "getBlockState" -> {
                        BlockPos p = (BlockPos) args[0];
                        check(p.getY() >= -64 && p.getY() < 320, "no out-of-height reads");
                        yield cells.getOrDefault(p, (p.getY() <= groundY ? Blocks.STONE : Blocks.AIR).defaultBlockState());
                    }
                    case "setBlock" -> {
                        BlockPos p = ((BlockPos) args[0]).immutable();
                        check(p.getY() >= -64 && p.getY() < 320 && (int) args[2] == Block.UPDATE_ALL,
                                "bounded source update flags");
                        cells.put(p, (BlockState) args[1]);
                        yield true;
                    }
                    default -> throw new AssertionError("Unexpected world access: " + method);
                });
    }

    private static Method method(String name, Class<?>... types) throws Exception {
        var method = LegacySurfaceFixturesFeature.class.getDeclaredMethod(name, types);
        method.setAccessible(true);
        return method;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
