package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.room.RoomBoundaryPolicy;
import com.hbm.ntm.room.RoomStatus;
import com.hbm.ntm.room.SealedRoomScan;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class CleanroomOptimizationGameTests {
    private CleanroomOptimizationGameTests() { }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "cleanroomEquivalence", timeoutTicks = 1000000)
    public static void optimizedScanKeepsEveryBaselineStepAndVisit(GameTestHelper helper) {
        long testStartTime = helper.getLevel().getGameTime();
        try {

        Random random = new Random(0x6C45414E524F4F4DL);
        long fingerprint = 1;
        for (int scenario = 0; scenario < 512; scenario++) {
            int mode = scenario % 8;
            BlockPos root = new BlockPos(scenario % 2 == 0 ? -30_000_000 : 29_999_990,
                    scenario % 3 == 0 ? -63 : 310, scenario % 2 == 0 ? 29_999_990 : -30_000_000);
            int side = 2 + random.nextInt(6), radius = 1 + random.nextInt(12), limit = 1 + random.nextInt(350);
            List<Long> expectedTrace = new ArrayList<>(), actualTrace = new ArrayList<>();
            SealedRoomScan.View actualView = view(root, side, mode, actualTrace);
            SealedRoomScan.View expectedView = view(root, side, mode, expectedTrace);
            CleanroomScanReference expected = new CleanroomScanReference(root, radius, limit, new CleanroomScanReference.View() {
                public boolean inBuildHeight(BlockPos pos) { return expectedView.inBuildHeight(pos); }
                public boolean loaded(BlockPos pos) { return expectedView.loaded(pos); }
                public RoomBoundaryPolicy.Cell cell(BlockPos pos) { return expectedView.cell(pos); }
            });
            SealedRoomScan actual = new SealedRoomScan(root, radius, limit, actualView);
            int steps = 0;
            while (expected.status() == RoomStatus.SCANNING) {
                int budget = steps++ % 5 == 0 ? 0 : 1 + random.nextInt(37);
                int oldUsed = expected.step(budget), newUsed = actual.step(budget);
                require(oldUsed == newUsed && expected.status() == actual.status() && expected.volume() == actual.volume()
                        && Objects.equals(expected.failure(), actual.failure()), "step/state/volume/failure " + scenario);
                require(expectedTrace.equals(actualTrace), "exact DFS visit and callback order " + scenario);
                BlockPos probe = root.offset(random.nextInt(12) - 2, random.nextInt(12) - 2, random.nextInt(12) - 2);
                require(expected.contains(probe) == actual.contains(probe) && expected.inspected(probe) == actual.inspected(probe),
                        "partial membership and inspected set " + scenario);
                if (steps > 1000) throw new AssertionError("unbounded test scan");
            }
            for (int x = -2; x <= side + 2; x++) for (int y = -2; y <= side + 2; y++) for (int z = -2; z <= side + 2; z++) {
                BlockPos probe = root.offset(x, y, z);
                require(expected.contains(probe) == actual.contains(probe) && expected.inspected(probe) == actual.inspected(probe),
                        "final membership " + scenario + " " + probe);
            }
            require(actual.step(100) == expected.step(100), "terminal calls stay inert");
            fingerprint = fingerprint * 31 + actualTrace.hashCode();
        }
        HbmNtm.LOGGER.info("CLEANROOM_EQUIVALENCE 512 seeded scenarios preserve every budget step, visit order, failure and membership; fingerprint={}", fingerprint);
        helper.succeed();

        } finally { ((net.minecraft.world.level.storage.ServerLevelData)helper.getLevel().getLevelData()).setGameTime(testStartTime); }
    }

    private static SealedRoomScan.View view(BlockPos root, int side, int mode, List<Long> trace) {
        return new SealedRoomScan.View() {
            public boolean inBuildHeight(BlockPos pos) {
                trace.add(pos.asLong() * 3);
                return mode != 1 || pos.getY() >= -64 && pos.getY() < 320;
            }
            public boolean loaded(BlockPos pos) {
                trace.add(pos.asLong() * 3 + 1);
                return mode != 2 || pos.getX() >> 4 == root.getX() >> 4;
            }
            public RoomBoundaryPolicy.Cell cell(BlockPos pos) {
                trace.add(pos.asLong() * 3 + 2);
                int x = pos.getX() - root.getX(), y = pos.getY() - root.getY(), z = pos.getZ() - root.getZ();
                if (mode == 3) return RoomBoundaryPolicy.Cell.AIR;
                if (mode == 4 && pos.equals(root)) return RoomBoundaryPolicy.Cell.WALL;
                if (x < 0 || y < 0 || z < 0 || x >= side || y >= side || z >= side) return RoomBoundaryPolicy.Cell.WALL;
                if (mode == 5 && x == 1 && y == 1) return RoomBoundaryPolicy.Cell.WALL;
                return mode == 6 && (x + y + z) % 3 == 0 ? RoomBoundaryPolicy.Cell.INTERIOR : RoomBoundaryPolicy.Cell.AIR;
            }
        };
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroomEquivalence", timeoutTicks = 1000000)
    public static void booleanCleanQueriesMatchDetailedSamplesThroughEveryTransition(GameTestHelper helper) {
        long testStartTime = helper.getLevel().getGameTime();
        try {

        var level = helper.getLevel();
        BlockPos corner = helper.absolutePos(new BlockPos(1, 2, 1));
        for (int x = 0; x < 7; x++) for (int y = 0; y < 5; y++) for (int z = 0; z < 5; z++) {
            boolean wall = x == 0 || x == 6 || y == 0 || y == 4 || z == 0 || z == 4;
            level.setBlock(corner.offset(x, y, z), wall ? com.hbm.ntm.registry.ModBlocks.CONCRETE.get().defaultBlockState()
                    : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
        }
        var manager = com.hbm.ntm.room.SealedRoomManager.get(level);
        var units = new ArrayList<com.hbm.ntm.blockentity.AirPurifierBlockEntity>();
        var rooms = new ArrayList<com.hbm.ntm.room.SealedRoomManager.Handle>();
        for (int x : new int[] {1, 5}) {
            BlockPos pos = corner.offset(x, 2, 2);
            level.setBlock(pos, com.hbm.ntm.registry.ModBlocks.AIR_PURIFIER.get().defaultBlockState(), 2);
            units.add((com.hbm.ntm.blockentity.AirPurifierBlockEntity) level.getBlockEntity(pos));
            rooms.add(manager.register(pos, com.hbm.ntm.room.CleanroomBoundary.INSTANCE));
        }
        for (int transition = 0; transition < 12; transition++) {
            if (transition == 3) level.setBlock(corner.offset(0, 2, 2), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            if (transition == 4) level.setBlock(corner.offset(0, 2, 2), com.hbm.ntm.registry.ModBlocks.CONCRETE.get().defaultBlockState(), 2);
            if (transition == 7) com.hbm.ntm.room.SealedRoomManager.invalidateAll();
            CleanroomAsyncTestSupport.finish(manager, rooms);
            if (transition == 2 || transition == 6 || transition == 9) rooms.get(0).purify(1);
            CleanroomAsyncTestSupport.advance(level, 1);
            for (int u = 0; u < units.size(); u++) {
                var unit = units.get(u);
                unit.setPower((transition + u) % 3 == 0 ? 0 : 10_000); CleanroomAsyncTestSupport.supplyAir(unit);
                if (transition != 7) for (int i = 0; i < 4; i++) {
                    com.hbm.ntm.blockentity.AirPurifierBlockEntity.serverTick(level, unit.getBlockPos(), unit.getBlockState(), unit);
                }
            }
            for (int x = -1; x <= 7; x++) for (int y = 0; y <= 5; y++) for (int z = -1; z <= 5; z++) {
                BlockPos pos = corner.offset(x, y, z);
                require(com.hbm.ntm.cleanroom.CleanroomEnvironment.isClean(level, pos)
                        == com.hbm.ntm.cleanroom.CleanroomEnvironment.at(level, pos).clean(), "boolean/sample mismatch at " + transition + " " + pos);
            }
        }
        for (var room : rooms) room.close();
        for (var unit : units) level.removeBlock(unit.getBlockPos(), false);
        helper.succeed();

        } finally { ((net.minecraft.world.level.storage.ServerLevelData)helper.getLevel().getLevelData()).setGameTime(testStartTime); }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "cleanroomEquivalence", timeoutTicks = 1000000)
    public static void indexedRequirementsMatchOriginalRuleUnionAndTransactionalReload(GameTestHelper helper) throws Exception {
        long testStartTime = helper.getLevel().getGameTime();
        try {

        var type = com.hbm.ntm.cleanroom.CleanroomRecipeRules.class;
        var field = type.getDeclaredField("rules"); field.setAccessible(true);
        Object before = field.get(null);
        var apply = type.getDeclaredMethod("apply", java.util.Map.class,
                net.minecraft.server.packs.resources.ResourceManager.class, net.minecraft.util.profiling.ProfilerFiller.class);
        apply.setAccessible(true);
        var manager = helper.getLevel().getServer().getResourceManager();
        var profiler = net.minecraft.util.profiling.InactiveProfiler.INSTANCE;
        var states = new net.minecraft.world.level.block.state.BlockState[] {
                com.hbm.ntm.registry.ModBlocks.MACHINE_ASSEMBLY_MACHINE.get().defaultBlockState(),
                com.hbm.ntm.registry.ModBlocks.MACHINE_CHEMICAL_PLANT.get().defaultBlockState(),
                com.hbm.ntm.registry.ModBlocks.MACHINE_PRECASS.get().defaultBlockState(),
                net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), null };
        var data = new java.util.LinkedHashMap<net.minecraft.resources.ResourceLocation, com.google.gson.JsonElement>();
        var oracle = new ArrayList<com.hbm.ntm.cleanroom.CleanroomRecipeRules.Rule>();
        Random random = new Random(68217);
        for (int i = 0; i < 1024; i++) {
            var json = new com.google.gson.JsonObject(); var ids = new com.google.gson.JsonArray();
            ids.add("hbm_ntm_rebirth:equivalence/r" + random.nextInt(64)); json.add("recipes", ids);
            if (i % 5 != 0) {
                var machines = new com.google.gson.JsonArray();
                machines.add(net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(states[i % 4].getBlock()).toString());
                json.add("machines", machines);
            }
            data.put(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID, "equivalence/rule" + i), json);
            oracle.add(com.hbm.ntm.cleanroom.CleanroomRecipeRules.parse(json));
        }
        var serializer = new com.hbm.ntm.recipe.GenericMachineRecipe.Serializer(com.hbm.ntm.recipe.GenericMachineRecipe.Machine.ASSEMBLY_MACHINE);
        try {
            apply.invoke(new com.hbm.ntm.cleanroom.CleanroomRecipeRules(), data, manager, profiler);
            for (int i = 0; i < 96; i++) for (var state : states) for (boolean intrinsic : new boolean[] {false, true}) {
                var id = new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID, "equivalence/r" + i);
                var json = new com.google.gson.JsonObject(); json.addProperty("requires_cleanroom", intrinsic);
                var recipe = serializer.fromJson(id, json);
                var machineId = state == null ? null : net.minecraftforge.registries.ForgeRegistries.BLOCKS.getKey(state.getBlock());
                boolean expected = intrinsic || oracle.stream().anyMatch(rule -> rule.recipes().contains(id)
                        && (machineId == null || rule.matches(id, machineId)));
                require(expected == com.hbm.ntm.cleanroom.CleanroomRecipeRules.required(recipe, state), "requirement union " + i + " " + machineId);
            }
            Object valid = field.get(null);
            for (String malformed : java.util.List.of("{\"recipes\":[true]}", "{\"recipes\":[42]}",
                    "{\"recipes\":[\"\"]}", "{\"recipes\":[\"hbm_ntm_rebirth:\"]}",
                    "{\"recipes\":[\"test:valid\"],\"machines\":[false]}")) {
                try {
                    apply.invoke(new com.hbm.ntm.cleanroom.CleanroomRecipeRules(), java.util.Map.of(
                            new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID, "bad_id"),
                            com.google.gson.JsonParser.parseString(malformed)), manager, profiler);
                    throw new AssertionError("malformed ID must not silently replace the rule index: " + malformed);
                } catch (java.lang.reflect.InvocationTargetException expected) {
                    require(expected.getCause() instanceof com.google.gson.JsonSyntaxException && field.get(null) == valid,
                            "malformed IDs preserve the current rules");
                }
            }
            try {
                apply.invoke(new com.hbm.ntm.cleanroom.CleanroomRecipeRules(), java.util.Map.of(
                        new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID, "invalid"), new com.google.gson.JsonObject()), manager, profiler);
                throw new AssertionError("invalid reload must reject");
            } catch (java.lang.reflect.InvocationTargetException expected) {
                require(expected.getCause() instanceof com.google.gson.JsonSyntaxException && field.get(null) == valid,
                        "failed reload preserves the complete previously published snapshot");
            }
            apply.invoke(new com.hbm.ntm.cleanroom.CleanroomRecipeRules(), java.util.Map.of(), manager, profiler);
            require(field.get(null) != valid, "empty reload publishes a new rule snapshot");
        } finally { field.set(null, before); }
        helper.succeed();

        } finally { ((net.minecraft.world.level.storage.ServerLevelData)helper.getLevel().getLevelData()).setGameTime(testStartTime); }
    }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
