package com.hbm.ntm.gametest;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.blockentity.AirPurifierBlockEntity;
import com.hbm.ntm.cleanroom.CleanroomEnvironment;
import com.hbm.ntm.cleanroom.CleanroomRecipeRules;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.room.CleanroomBoundary;
import com.hbm.ntm.room.RoomBoundaryPolicy;
import com.hbm.ntm.room.RoomStatus;
import com.hbm.ntm.room.SealedRoomManager;
import com.hbm.ntm.room.SealedRoomScan;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.IntToLongFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.profiling.InactiveProfiler;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Opt-in performance measurements; excluded from production jars with all GameTests. */
@PrefixGameTestTemplate(false)
public final class CleanroomPerformanceGameTests {
    private static volatile long sink;
    private static final com.sun.management.ThreadMXBean THREADS =
            (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static final int SAMPLES = 15;
    private CleanroomPerformanceGameTests() { }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroomPerformance", timeoutTicks = 1200)
    public static void cleanroomProductionPerformanceBaseline(GameTestHelper helper) throws Exception {
        long testStartTime = helper.getLevel().getGameTime();
        try {

        if (!THREADS.isThreadAllocatedMemoryEnabled()) THREADS.setThreadAllocatedMemoryEnabled(true);
        if (!THREADS.isThreadCpuTimeEnabled()) THREADS.setThreadCpuTimeEnabled(true);
        JsonObject report = new JsonObject();
        report.addProperty("java", System.getProperty("java.runtime.version"));
        report.addProperty("os", System.getProperty("os.name"));
        report.addProperty("processors", Runtime.getRuntime().availableProcessors());
        report.addProperty("thread", Thread.currentThread().getName());
        report.addProperty("samples", SAMPLES);
        report.addProperty("timestamp", java.time.Instant.now().toString());
        JsonArray metrics = new JsonArray();
        report.add("metrics", metrics);
        try (var recording = new jdk.jfr.Recording(jdk.jfr.Configuration.getConfiguration("profile"))) {
            recording.enable("jdk.ExecutionSample").withPeriod(Duration.ofMillis(2));
            recording.enable("jdk.ObjectAllocationSample");
            recording.start();
            for (int size : new int[] {8, 16, 32}) {
                measure(metrics, "geometry_" + size + "_cubed", 3, 1, ignored -> geometry(size));
            }
            BlockPos anchor = helper.absolutePos(new BlockPos(1024, 0, 1024));
            realRooms(helper.getLevel(), new BlockPos(anchor.getX(), helper.getLevel().getMaxBuildHeight() - 40, anchor.getZ()), metrics);
            rules(helper.getLevel(), metrics);
            recording.stop();
            recording.dump(Path.of("cleanroom-performance.jfr"));
        }
        report.addProperty("sink", sink);
        Files.writeString(Path.of("cleanroom-performance.json"), new GsonBuilder().setPrettyPrinting().create().toJson(report));
        helper.succeed();

        } finally { ((net.minecraft.world.level.storage.ServerLevelData)helper.getLevel().getLevelData()).setGameTime(testStartTime); }
    }

    private static long geometry(int side) {
        BlockPos root = new BlockPos(-31, -32, 17);
        SealedRoomScan scan = new SealedRoomScan(root, 256, 262_144, new SealedRoomScan.View() {
            public boolean inBuildHeight(BlockPos pos) { return pos.getY() >= -64 && pos.getY() < 320; }
            public boolean loaded(BlockPos pos) { return true; }
            public RoomBoundaryPolicy.Cell cell(BlockPos pos) {
                int x = pos.getX() - root.getX(), y = pos.getY() - root.getY(), z = pos.getZ() - root.getZ();
                return x >= 0 && y >= 0 && z >= 0 && x < side && y < side && z < side
                        ? RoomBoundaryPolicy.Cell.AIR : RoomBoundaryPolicy.Cell.WALL;
            }
        });
        int steps = 0;
        while (scan.status() == RoomStatus.SCANNING) steps += scan.step(256);
        require(scan.status() == RoomStatus.SEALED && scan.volume() == side * side * side, "geometry volume");
        return ((long) steps << 32) | scan.volume();
    }

    private static void realRooms(ServerLevel level, BlockPos corner, JsonArray metrics) {
        // Setup explicitly loads test-owned chunks; the timed production scanner never loads any.
        for (int x = corner.getX() >> 4; x <= (corner.getX() + 34) >> 4; x++) {
            for (int z = corner.getZ() >> 4; z <= (corner.getZ() + 34) >> 4; z++) level.getChunk(x, z);
        }
        shell(level, corner, 34);
        BlockPos root = corner.offset(2, 2, 2);
        level.setBlock(root, ModBlocks.AIR_PURIFIER.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        AirPurifierBlockEntity purifier = (AirPurifierBlockEntity) level.getBlockEntity(root);
        SealedRoomManager manager = SealedRoomManager.get(level);
        var handle = manager.register(root, CleanroomBoundary.INSTANCE);
        finish(manager, List.of(handle));
        require(handle.volume() == 32767, "deterministic world fixture must contain exactly 32767 air cells and one purifier: " + handle.volume());
        measure(metrics, "world_scan_32768_single_provider", 3, 1, ignored -> {
            handle.requestRescan();
            return finish(manager, List.of(handle));
        });
        List<BlockPos> queries = new ArrayList<>();
        for (int i = 0; i < 256; i++) queries.add(corner.offset(1 + (i & 15), 2 + ((i >> 4) & 3), 1 + ((i >> 6) & 3)));
        handle.purify(1);
        purifier.setPower(purifier.getMaxPower()); CleanroomAsyncTestSupport.supplyAir(purifier);
        CleanroomAsyncTestSupport.tick(level, purifier);
        require(CleanroomEnvironment.isClean(level, queries.get(0)), "warm clean room");
        measure(metrics, "clean_query_single_provider", 8, 8192, i -> CleanroomEnvironment.isClean(level, queries.get(i & 255)) ? 1 : 0);
        measure(metrics, "sample_query_single_provider", 5, 4096, i -> {
            var sample = CleanroomEnvironment.at(level, queries.get(i & 255));
            return sample.volume() + (sample.clean() ? 1 : 0);
        });
        BlockPos outside = corner.offset(34, 0, 34);
        measure(metrics, "clean_query_outside", 8, 8192, i -> CleanroomEnvironment.isClean(level, outside) ? 1 : 0);
        BlockPos quiet = corner.offset(1, 1, 1);
        var chunk = level.getChunkAt(quiet);
        measure(metrics, "unrelated_same_chunk_invalidation", 5, 4096, i -> {
            SealedRoomManager.blockChanging(chunk, outside, Blocks.GLASS.defaultBlockState());
            return handle.revision();
        });
        // The currently allowed sliding seal door uses its actual multiblock carrier.
        BlockPos door = corner.offset(0, 2, 2);
        setDoor(level, door, false);
        finish(manager, List.of(handle));
        measure(metrics, "door_open_close_rescan", 2, 1, ignored -> {
            setDoor(level, door, true);
            require(!purifier.isRoomClean(), "opening immediately denies clean environment");
            int openTicks = finish(manager, List.of(handle));
            require(handle.status() != RoomStatus.SEALED, "open door reaches exterior");
            setDoor(level, door, false);
            int closeTicks = finish(manager, List.of(handle));
            require(handle.status() == RoomStatus.SEALED && !purifier.isRoomClean(), "reseal must not restore old clean authority");
            return ((long) openTicks << 32) | closeTicks;
        });
        level.removeBlock(root, false);
        handle.close();
        // Smaller room, 16 independent source roots in the same volume.
        shell(level, corner, 18);
        List<SealedRoomManager.Handle> handles = new ArrayList<>();
        List<AirPurifierBlockEntity> purifiers = new ArrayList<>();
        for (int i = 0; i < 16; i++) {
            BlockPos pos = corner.offset(1 + i, 2, 2);
            level.setBlock(pos, ModBlocks.AIR_PURIFIER.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            handles.add(manager.register(pos, CleanroomBoundary.INSTANCE));
            purifiers.add((AirPurifierBlockEntity) level.getBlockEntity(pos));
        }
        finish(manager, handles);
        require(handles.stream().allMatch(room -> room.volume() == 4080), "16-provider fixture must contain exactly 4080 air cells");
        measure(metrics, "world_scan_4096_16_providers", 2, 1, ignored -> {
            for (var room : handles) room.requestRescan();
            return finish(manager, handles);
        });
        handles.get(0).purify(1);
        for (var unit : purifiers) { unit.setPower(unit.getMaxPower()); CleanroomAsyncTestSupport.supplyAir(unit); }
        CleanroomAsyncTestSupport.tick(level, purifiers.toArray(AirPurifierBlockEntity[]::new));
        measure(metrics, "clean_query_16_providers", 8, 8192, i -> CleanroomEnvironment.isClean(level, queries.get(i & 255)) ? 1 : 0);
        measure(metrics, "purifier_tick_16", 5, 64, i -> {
            long total = 0;
            CleanroomAsyncTestSupport.advance(level, 1);
            for (var unit : purifiers) {
                unit.setPower(unit.getMaxPower()); CleanroomAsyncTestSupport.supplyAir(unit);
                AirPurifierBlockEntity.serverTick(level, unit.getBlockPos(), unit.getBlockState(), unit);
                total += unit.getPower();
            }
            return total;
        });
        measure(metrics, "boundary_invalidate_16_providers", 5, 2048, i -> {
            SealedRoomManager.boundaryChanged(level, corner.offset(0, 2, 2));
            return handles.get(0).revision();
        });
        for (var unit : purifiers) level.removeBlock(unit.getBlockPos(), false);
        for (var room : handles) room.close();
    }

    private static void rules(ServerLevel level, JsonArray metrics) throws Exception {
        var field = CleanroomRecipeRules.class.getDeclaredField("rules");
        field.setAccessible(true);
        Object before = field.get(null);
        var apply = CleanroomRecipeRules.class.getDeclaredMethod("apply", Map.class,
                net.minecraft.server.packs.resources.ResourceManager.class, net.minecraft.util.profiling.ProfilerFiller.class);
        apply.setAccessible(true);
        var serializer = new GenericMachineRecipe.Serializer(GenericMachineRecipe.Machine.ASSEMBLY_MACHINE);
        JsonObject body = new JsonObject(); body.addProperty("duration", 20); body.addProperty("power", 10);
        var miss = serializer.fromJson(new ResourceLocation(HbmNtm.MOD_ID, "perf/not_listed"), body);
        BlockState reader = ModBlocks.MACHINE_ASSEMBLY_MACHINE.get().defaultBlockState();
        try {
            for (int count : new int[] {0, 1024}) {
                Map<ResourceLocation, com.google.gson.JsonElement> data = new java.util.LinkedHashMap<>();
                for (int i = 0; i < count; i++) {
                    JsonObject rule = new JsonObject(); JsonArray names = new JsonArray();
                    names.add(HbmNtm.MOD_ID + ":perf/recipe_" + i); rule.add("recipes", names);
                    data.put(new ResourceLocation(HbmNtm.MOD_ID, "perf/" + i), rule);
                }
                apply.invoke(new CleanroomRecipeRules(), data, level.getServer().getResourceManager(), InactiveProfiler.INSTANCE);
                measure(metrics, "recipe_requirement_miss_" + count + "_rules", 8, 4096,
                        i -> CleanroomRecipeRules.required(miss, reader) ? 1 : 0);
                if (count > 0) {
                    var hit = serializer.fromJson(new ResourceLocation(HbmNtm.MOD_ID, "perf/recipe_1023"), body);
                    measure(metrics, "recipe_requirement_hit_1024_rules", 8, 4096,
                            i -> CleanroomRecipeRules.required(hit, reader) ? 1 : 0);
                }
            }
        } finally { field.set(null, before); }
    }

    private static void measure(JsonArray metrics, String name, int warmup, int ops, IntToLongFunction operation) {
        for (int j = 0; j < Math.max(warmup, 20); j++) for (int i = 0; i < ops; i++) sink ^= operation.applyAsLong(i);
        long[] wall = new long[SAMPLES], cpu = new long[SAMPLES], allocations = new long[SAMPLES];
        long tid = Thread.currentThread().getId();
        long checksum = 0;
        for (int j = 0; j < SAMPLES; j++) {
            long allocated = THREADS.getThreadAllocatedBytes(tid), cpuStart = THREADS.getCurrentThreadCpuTime(), start = System.nanoTime();
            for (int i = 0; i < ops; i++) checksum += operation.applyAsLong(i);
            wall[j] = System.nanoTime() - start;
            cpu[j] = THREADS.getCurrentThreadCpuTime() - cpuStart;
            allocations[j] = THREADS.getThreadAllocatedBytes(tid) - allocated;
        }
        sink ^= checksum;
        JsonObject result = new JsonObject(); result.addProperty("name", name); result.addProperty("operations_per_sample", ops);
        result.addProperty("checksum", checksum); result.add("wall_ns", array(wall)); result.add("cpu_ns", array(cpu));
        result.add("allocated_bytes", array(allocations));
        Arrays.sort(wall); Arrays.sort(allocations);
        result.addProperty("median_ns_per_op", (double) wall[SAMPLES / 2] / ops);
        result.addProperty("p95_ns_per_op", (double) wall[SAMPLES - 1] / ops);
        result.addProperty("median_allocated_bytes_per_op", (double) allocations[SAMPLES / 2] / ops);
        metrics.add(result);
        HbmNtm.LOGGER.info("CLEANROOM_PERF {} median={}ns alloc={}B/op checksum={}", name,
                result.get("median_ns_per_op"), result.get("median_allocated_bytes_per_op"), checksum);
    }

    private static JsonArray array(long[] values) { JsonArray array = new JsonArray(); for (long value : values) array.add(value); return array; }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
    private static int finish(SealedRoomManager manager, List<SealedRoomManager.Handle> rooms) {
        int ticks = 0;
        long deadline = System.nanoTime() + 15_000_000_000L;
        while (rooms.stream().anyMatch(room -> room.status() == RoomStatus.INVALIDATED || room.status() == RoomStatus.SCANNING)) {
            manager.tick();
            ticks++;
            java.util.concurrent.locks.LockSupport.parkNanos(50_000);
            if (System.nanoTime() > deadline) throw new AssertionError("scan did not finish");
        }
        return ticks;
    }
    private static void shell(ServerLevel level, BlockPos corner, int side) {
        for (int x = 0; x < side; x++) for (int y = 0; y < side; y++) for (int z = 0; z < side; z++) {
            boolean wall = x == 0 || y == 0 || z == 0 || x == side - 1 || y == side - 1 || z == side - 1;
            level.setBlock(corner.offset(x, y, z), wall ? ModBlocks.CONCRETE.get().defaultBlockState()
                    : Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }
    private static void setDoor(ServerLevel level, BlockPos pos, boolean open) {
        if (!level.getBlockState(pos).is(ModBlocks.SLIDING_SEAL_DOOR.get())) {
            BlockState state = ModBlocks.SLIDING_SEAL_DOOR.get().defaultBlockState().setValue(com.hbm.ntm.block.GenericDoorBlock.FACING, Direction.EAST);
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
            var block = (com.hbm.ntm.block.GenericDoorBlock) state.getBlock();
            com.hbm.ntm.multiblock.MultiblockHelper.fillOffsets(level, pos, block.getMultiblockLayout(state, level, pos).offsets());
        }
        var door = (com.hbm.ntm.blockentity.GenericDoorBlockEntity) level.getBlockEntity(pos);
        var tag = door.saveWithoutMetadata(); tag.putByte("state", (byte) (open ? 1 : 0)); door.load(tag);
    }
}
