package com.hbm.ntm.gametest;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.room.*;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.locks.LockSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Same-JVM frozen optimized synchronous manager vs production async, including snapshots/commit. */
@PrefixGameTestTemplate(false)
public final class CleanroomAsyncPerformanceGameTests {
    private static final com.sun.management.ThreadMXBean THREADS = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    private CleanroomAsyncPerformanceGameTests() { }
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroomAsyncPerformance", timeoutTicks = 1200)
    public static void asyncScanningMeasuresTotalServerCostAndEndToEndLatency(GameTestHelper helper) throws Exception {
        THREADS.setThreadAllocatedMemoryEnabled(true);
        THREADS.setThreadCpuTimeEnabled(true);
        var level = helper.getLevel();
        JsonObject report = new JsonObject();
        report.addProperty("java", System.getProperty("java.runtime.version"));
        report.addProperty("processors", Runtime.getRuntime().availableProcessors());
        report.addProperty("note", "main_ns includes every snapshot/commit tick; latency includes workers and test driver parks, not natural game ticks");
        JsonArray rows = new JsonArray(); report.add("scenarios", rows);
        for (int providers : new int[] {1, 16}) {
            int side = providers == 1 ? 34 : 18;
            BlockPos anchor = helper.absolutePos(new BlockPos(1024 + providers * 64, 0, 1024));
            BlockPos corner = new BlockPos(anchor.getX(), level.getMaxBuildHeight() - 40, anchor.getZ());
            for (int x = corner.getX() >> 4; x <= (corner.getX() + side) >> 4; x++)
                for (int z = corner.getZ() >> 4; z <= (corner.getZ() + side) >> 4; z++) level.getChunk(x, z);
            for (int x = 0; x < side; x++) for (int y = 0; y < side; y++) for (int z = 0; z < side; z++) {
                boolean wall = x == 0 || y == 0 || z == 0 || x == side - 1 || y == side - 1 || z == side - 1;
                level.setBlock(corner.offset(x, y, z), wall ? ModBlocks.CONCRETE.get().defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
            }
            var baseline = CleanroomAsyncManagerBaseline.get(level);
            var actual = SealedRoomManager.get(level);
            var oldRooms = new ArrayList<CleanroomAsyncManagerBaseline.Handle>();
            var newRooms = new ArrayList<SealedRoomManager.Handle>();
            for (int i = 0; i < providers; i++) {
                BlockPos root = corner.offset(i + 1, 2, 2);
                oldRooms.add(baseline.register(root, CleanroomBoundary.INSTANCE));
                newRooms.add(actual.register(root, CleanroomBoundary.INSTANCE));
            }
            JsonArray before = new JsonArray(), after = new JsonArray();
            try {
                for (int round = -20; round < 15; round++) {
                    JsonObject b, a;
                    if ((round & 1) == 0) { b = sampleOld(baseline, oldRooms); a = sampleNew(actual, newRooms); }
                    else { a = sampleNew(actual, newRooms); b = sampleOld(baseline, oldRooms); }
                    int volume = (side - 2) * (side - 2) * (side - 2);
                    for (int i = 0; i < providers; i++) {
                        require(oldRooms.get(i).status() == RoomStatus.SEALED && newRooms.get(i).status() == RoomStatus.SEALED
                                && oldRooms.get(i).volume() == volume && newRooms.get(i).volume() == volume, "same measured room volume");
                        for (int x = -1; x <= side; x++) for (int y = -1; y <= side; y++) for (int z = -1; z <= side; z++) {
                            BlockPos probe = corner.offset(x, y, z);
                            require(oldRooms.get(i).contains(probe) == newRooms.get(i).contains(probe), "same measured full membership");
                        }
                    }
                    if (round >= 0) { before.add(b); after.add(a); }
                }
                JsonObject row = new JsonObject(); row.addProperty("providers", providers); row.addProperty("air_volume", (side - 2) * (side - 2) * (side - 2));
                row.add("sync_samples", before); row.add("async_samples", after);
                row.add("sync_medians", medians(before)); row.add("async_medians", medians(after)); rows.add(row);
                HbmNtm.LOGGER.info("CLEANROOM_ASYNC_PERF providers={} sync={} async={}", providers, row.get("sync_medians"), row.get("async_medians"));
            } finally {
                oldRooms.forEach(CleanroomAsyncManagerBaseline.Handle::close);
                newRooms.forEach(SealedRoomManager.Handle::close);
                CleanroomAsyncManagerBaseline.unload(level);
            }
        }
        Files.writeString(Path.of("cleanroom-async-performance.json"), new GsonBuilder().setPrettyPrinting().create().toJson(report));
        helper.succeed();
    }
    private static JsonObject sampleOld(CleanroomAsyncManagerBaseline manager, List<CleanroomAsyncManagerBaseline.Handle> rooms) {
        rooms.forEach(CleanroomAsyncManagerBaseline.Handle::requestRescan);
        return measure(() -> rooms.stream().anyMatch(room -> pending(room.status())), manager::tick, false);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroomAsyncNaturalLarge", timeoutTicks = 1000)
    public static void largeRoomCompletesOnNaturalServerTicks(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos anchor = helper.absolutePos(new BlockPos(2048, 0, 2048));
        BlockPos corner = new BlockPos(anchor.getX(), level.getMaxBuildHeight() - 40, anchor.getZ());
        var heldChunks = new ArrayList<net.minecraft.world.level.ChunkPos>();
        for (int x = corner.getX() >> 4; x <= (corner.getX() + 34) >> 4; x++)
            for (int z = corner.getZ() >> 4; z <= (corner.getZ() + 34) >> 4; z++) {
                var chunk = new net.minecraft.world.level.ChunkPos(x, z);
                if (!level.getForcedChunks().contains(chunk.toLong())) { level.setChunkForced(x, z, true); heldChunks.add(chunk); }
                level.getChunk(x, z);
            }
        for (int x = 0; x < 34; x++) for (int y = 0; y < 34; y++) for (int z = 0; z < 34; z++) {
            boolean wall = x == 0 || y == 0 || z == 0 || x == 33 || y == 33 || z == 33;
            level.setBlock(corner.offset(x, y, z), wall ? ModBlocks.CONCRETE.get().defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
        }
        var baseline = CleanroomAsyncManagerBaseline.get(level);
        var sync = baseline.register(corner.offset(2, 2, 2), CleanroomBoundary.INSTANCE);
        var async = SealedRoomManager.get(level).register(corner.offset(2, 2, 2), CleanroomBoundary.INSTANCE);
        int[] ticks = {0}, completed = {0, 0};
        long started = System.nanoTime();
        helper.onEachTick(() -> {
            ticks[0]++;
            baseline.tick(); // production async manager advances via its real LevelTick event
            if (completed[0] == 0 && !pending(sync.status())) completed[0] = ticks[0];
            if (completed[1] == 0 && !pending(async.status())) completed[1] = ticks[0];
            if (completed[0] != 0 && completed[1] != 0) {
                require(sync.volume() == 32768 && async.volume() == 32768, "natural large room exact volume: sync="
                        + sync.status() + "/" + sync.volume() + " async=" + async.status() + "/" + async.volume());
                JsonObject report = new JsonObject(); report.addProperty("sync_game_ticks", completed[0]);
                report.addProperty("async_game_ticks", completed[1]); report.addProperty("elapsed_wall_ns", System.nanoTime() - started);
                try { Files.writeString(Path.of("cleanroom-async-natural-ticks.json"), report.toString()); }
                catch (java.io.IOException failure) { throw new RuntimeException(failure); }
                HbmNtm.LOGGER.info("CLEANROOM_ASYNC_NATURAL_TICKS {}", report);
                sync.close(); async.close(); CleanroomAsyncManagerBaseline.unload(level);
                for (var chunk : heldChunks) level.setChunkForced(chunk.x, chunk.z, false);
                helper.succeed();
            }
        });
    }
    private static JsonObject sampleNew(SealedRoomManager manager, List<SealedRoomManager.Handle> rooms) {
        rooms.forEach(SealedRoomManager.Handle::requestRescan);
        return measure(() -> rooms.stream().anyMatch(room -> pending(room.status())), manager::tick, true);
    }
    private static boolean pending(RoomStatus status) { return status == RoomStatus.SCANNING || status == RoomStatus.INVALIDATED; }
    private static JsonObject measure(java.util.function.BooleanSupplier pending, Runnable tick, boolean async) {
        long start = System.nanoTime(), main = 0, cpu = 0, allocated = 0, maxTick = 0;
        int calls = 0;
        while (pending.getAsBoolean()) {
            long b = THREADS.getCurrentThreadAllocatedBytes(), c = THREADS.getCurrentThreadCpuTime(), t = System.nanoTime();
            tick.run();
            long elapsed = System.nanoTime() - t;
            cpu += THREADS.getCurrentThreadCpuTime() - c;
            allocated += THREADS.getCurrentThreadAllocatedBytes() - b;
            main += elapsed; maxTick = Math.max(maxTick, elapsed); calls++;
            if (async) LockSupport.parkNanos(50_000);
            require(System.nanoTime() - start < 15_000_000_000L, "bounded measured scan");
        }
        JsonObject row = new JsonObject(); row.addProperty("main_ns", main); row.addProperty("main_cpu_ns", cpu);
        row.addProperty("main_allocated_bytes", allocated); row.addProperty("max_tick_ns", maxTick);
        row.addProperty("latency_ns", System.nanoTime() - start); row.addProperty("driver_tick_calls", calls); return row;
    }
    private static JsonObject medians(JsonArray rows) {
        JsonObject result = new JsonObject();
        for (String key : List.of("main_ns", "main_cpu_ns", "main_allocated_bytes", "max_tick_ns", "latency_ns", "driver_tick_calls")) {
            long[] values = new long[rows.size()];
            for (int i = 0; i < values.length; i++) values[i] = rows.get(i).getAsJsonObject().get(key).getAsLong();
            Arrays.sort(values); result.addProperty(key, values[values.length / 2]);
        }
        return result;
    }
    private static void require(boolean ok, String message) { if (!ok) throw new AssertionError(message); }
}
