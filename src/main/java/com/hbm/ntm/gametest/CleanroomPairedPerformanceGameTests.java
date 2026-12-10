package com.hbm.ntm.gametest;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.room.CleanroomBoundary;
import com.hbm.ntm.room.RoomStatus;
import com.hbm.ntm.room.SealedRoomManager;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.LongSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Paired control for short operations whose cross-fork JIT profiles differ. */
@PrefixGameTestTemplate(false)
public final class CleanroomPairedPerformanceGameTests {
    private static volatile long sink;
    private static final com.sun.management.ThreadMXBean THREADS = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    private CleanroomPairedPerformanceGameTests() { }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroomPairedPerformance", timeoutTicks = 1200)
    public static void pairedRoomQueriesAndInvalidationMeasureSameJvm(GameTestHelper helper) throws Exception {
        if (!THREADS.isThreadAllocatedMemoryEnabled()) THREADS.setThreadAllocatedMemoryEnabled(true);
        var level = helper.getLevel();
        BlockPos anchor = helper.absolutePos(new BlockPos(1024, 0, 1024));
        BlockPos corner = new BlockPos(anchor.getX(), level.getMaxBuildHeight() - 30, anchor.getZ());
        for (int x = corner.getX() >> 4; x <= (corner.getX() + 18) >> 4; x++) {
            for (int z = corner.getZ() >> 4; z <= (corner.getZ() + 18) >> 4; z++) level.getChunk(x, z);
        }
        for (int x = 0; x < 18; x++) for (int y = 0; y < 18; y++) for (int z = 0; z < 18; z++) {
            boolean wall = x == 0 || y == 0 || z == 0 || x == 17 || y == 17 || z == 17;
            level.setBlock(corner.offset(x, y, z), wall ? ModBlocks.CONCRETE.get().defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
        }
        var baseline = CleanroomManagerReference.get(level);
        var optimized = SealedRoomManager.get(level);
        var before = new ArrayList<CleanroomManagerReference.Handle>();
        var after = new ArrayList<SealedRoomManager.Handle>();
        JsonArray results = new JsonArray();
        BlockPos query = corner.offset(8, 8, 8);
        for (int count : new int[] {1, 16}) {
            for (int i = before.size(); i < count; i++) {
                BlockPos root = corner.offset(i + 1, 2, 2);
                before.add(baseline.register(root, CleanroomBoundary.INSTANCE));
                after.add(optimized.register(root, CleanroomBoundary.INSTANCE));
            }
            for (int tick = 0; tick < 100; tick++) { baseline.tick(); optimized.tick(); }
            CleanroomAsyncTestSupport.finish(optimized, after);
            require(before.stream().allMatch(room -> room.status() == RoomStatus.SEALED && room.volume() == 4096)
                    && after.stream().allMatch(room -> room.status() == RoomStatus.SEALED && room.volume() == 4096), "identical paired topology");
            pair(results, "detailed_at_" + count + "_providers", 4096,
                    () -> { long sum = 0; for (var room : baseline.at(query, CleanroomBoundary.INSTANCE)) sum += room.volume(); return sum; },
                    () -> { long sum = 0; for (var room : optimized.at(query, CleanroomBoundary.INSTANCE)) sum += room.volume(); return sum; });
            BlockPos irrelevant = corner.below(2);
            pair(results, "irrelevant_boundary_" + count + "_providers", 4096,
                    () -> { CleanroomManagerReference.boundaryChanged(level, irrelevant); return before.get(0).revision(); },
                    () -> { SealedRoomManager.boundaryChanged(level, irrelevant); return after.get(0).revision(); });
            BlockPos wall = corner.offset(0, 2, 2);
            pair(results, "affected_boundary_" + count + "_providers", 4096,
                    () -> { CleanroomManagerReference.boundaryChanged(level, wall); return before.get(0).revision(); },
                    () -> { SealedRoomManager.boundaryChanged(level, wall); return after.get(0).revision(); });
            before.forEach(CleanroomManagerReference.Handle::requestRescan);
            after.forEach(SealedRoomManager.Handle::requestRescan);
        }
        for (var room : before) room.close();
        for (var room : after) room.close();
        CleanroomManagerReference.unload(level);
        JsonObject report = new JsonObject(); report.add("metrics", results); report.addProperty("sink", sink);
        Files.writeString(Path.of("cleanroom-paired-performance.json"), new GsonBuilder().setPrettyPrinting().create().toJson(report));
        helper.succeed();
    }

    private static void pair(JsonArray rows, String name, int ops, LongSupplier before, LongSupplier after) {
        for (int warm = 0; warm < 150; warm++) {
            if ((warm & 1) == 0) { run(ops, before); run(ops, after); }
            else { run(ops, after); run(ops, before); }
        }
        long[] oldNanos = new long[31], newNanos = new long[31], oldBytes = new long[31], newBytes = new long[31];
        for (int round = 0; round < 31; round++) {
            long[] b, a;
            if ((round & 1) == 0) { b = sample(ops, before); a = sample(ops, after); }
            else { a = sample(ops, after); b = sample(ops, before); }
            oldNanos[round] = b[0]; newNanos[round] = a[0]; oldBytes[round] = b[1]; newBytes[round] = a[1];
            require(a[2] == b[2], "paired behavior checksum " + name);
        }
        Arrays.sort(oldNanos); Arrays.sort(newNanos); Arrays.sort(oldBytes); Arrays.sort(newBytes);
        JsonObject row = new JsonObject(); row.addProperty("name", name);
        row.addProperty("before_ns", (double) oldNanos[15] / ops); row.addProperty("after_ns", (double) newNanos[15] / ops);
        row.addProperty("before_bytes", (double) oldBytes[15] / ops); row.addProperty("after_bytes", (double) newBytes[15] / ops);
        rows.add(row); HbmNtm.LOGGER.info("CLEANROOM_PAIRED {}", row);
    }
    private static long[] sample(int ops, LongSupplier operation) {
        long tid = Thread.currentThread().getId(), bytes = THREADS.getThreadAllocatedBytes(tid), start = System.nanoTime();
        long result = run(ops, operation);
        return new long[] {System.nanoTime() - start, THREADS.getThreadAllocatedBytes(tid) - bytes, result};
    }
    private static long run(int ops, LongSupplier operation) {
        long result = 0; for (int i = 0; i < ops; i++) result += operation.getAsLong(); sink ^= result; return result;
    }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
