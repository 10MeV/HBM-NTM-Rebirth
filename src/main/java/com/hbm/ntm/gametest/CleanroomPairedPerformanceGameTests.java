package com.hbm.ntm.gametest;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.cleanroom.CleanroomEnvironment;
import com.hbm.ntm.blockentity.AirPurifierBlockEntity;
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

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "cleanroomInteriorPerformance", timeoutTicks = 1000000)
    public static void interiorAndRecipeMinimumSamplingMeasureWithoutRoomRescans(GameTestHelper helper) throws Exception {
        if (!THREADS.isThreadAllocatedMemoryEnabled()) THREADS.setThreadAllocatedMemoryEnabled(true);
        var level=helper.getLevel(); long beforeTime=level.getGameTime();
        var manager=SealedRoomManager.get(level); JsonArray metrics=new JsonArray();
        try {
            for(int side:new int[]{16,32}) {
                BlockPos c=helper.absolutePos(new BlockPos(2048+side*8,150,2048));
                for(int x=0;x<side+2;x++)for(int y=0;y<side+2;y++)for(int z=0;z<side+2;z++) {
                    boolean wall=x==0||y==0||z==0||x==side+1||y==side+1||z==side+1;
                    level.setBlock(c.offset(x,y,z),wall?ModBlocks.CONCRETE.get().defaultBlockState():Blocks.AIR.defaultBlockState(),2);
                }
                var units=new ArrayList<AirPurifierBlockEntity>();var handles=new ArrayList<SealedRoomManager.Handle>();
                BlockPos query=c.offset(side/2,3,side/2);
                level.setBlock(query,ModBlocks.MACHINE_PRECASS.get().defaultBlockState(),2);
                var machine=level.getBlockEntity(query);
                try {
                    for(int count:new int[]{1,16,64}) {
                        for(int i=units.size();i<count;i++) {
                            BlockPos p=c.offset(1+i%16,2,1+i/16);
                            level.setBlock(p,ModBlocks.AIR_PURIFIER.get().defaultBlockState(),2);
                            units.add((AirPurifierBlockEntity)level.getBlockEntity(p));handles.add(manager.register(p,CleanroomBoundary.INSTANCE));
                        }
                        long scanBytes=THREADS.getThreadAllocatedBytes(Thread.currentThread().getId());
                        var tickTimes=new ArrayList<Long>();
                        long scanStart=System.nanoTime();
                        long deadline=scanStart+15_000_000_000L;
                        while(handles.stream().anyMatch(h->h.status()==RoomStatus.INVALIDATED||h.status()==RoomStatus.SCANNING)) {
                            long tickStart=System.nanoTime();manager.tick();tickTimes.add(System.nanoTime()-tickStart);
                            require(System.nanoTime()<deadline,"bounded scan completes");
                            java.util.concurrent.locks.LockSupport.parkNanos(50_000);
                        }
                        JsonObject scan=new JsonObject();scan.addProperty("name","scan_wall_time_"+side+"_"+count);
                        scan.addProperty("wall_ns",System.nanoTime()-scanStart);
                        scan.addProperty("server_allocated_bytes",THREADS.getThreadAllocatedBytes(Thread.currentThread().getId())-scanBytes);
                        scan.addProperty("air_volume",handles.get(0).volume());metrics.add(scan);
                        tickTimes.sort(Long::compareTo);
                        scan.addProperty("manager_calls",tickTimes.size());
                        scan.addProperty("manager_p50_ns",tickTimes.get(tickTimes.size()/2));
                        scan.addProperty("manager_p95_ns",tickTimes.get((tickTimes.size()-1)*95/100));
                        scan.addProperty("manager_max_ns",tickTimes.get(tickTimes.size()-1));
                        require(handles.get(0).volume()==side*side*side-count-1,"exact performance volume");
                        handles.get(0).purify(1);
                        for(var u:units) { u.setPower(u.getMaxPower()); CleanroomAsyncTestSupport.supplyAir(u); }
                        CleanroomAsyncTestSupport.tick(level,units.toArray(AirPurifierBlockEntity[]::new));
                        pair(metrics,"sample_"+side+"_"+count,128,
                                ()->sampleChecksum(legacySample(level,query)),()->sampleChecksum(CleanroomEnvironment.at(level,query)));
                        pair(metrics,"minimum_"+side+"_"+count,128,
                                ()->Double.doubleToLongBits(Math.min(.75,legacySample(level,query).percent()/100)),
                                ()->Double.doubleToLongBits(Math.min(.75,CleanroomEnvironment.verifiedCleanlinessFraction(machine))));
                        pair(metrics,"cycle_"+side+"_"+count,128,
                                ()->Double.doubleToLongBits(CleanroomEnvironment.verifiedCleanlinessFraction(machine)),
                                ()->Double.doubleToLongBits(CleanroomEnvironment.cycleSample(machine,null).fraction()));
                        var minimum=new com.hbm.ntm.cleanroom.CleanroomCycleMinimum();
                        require(minimum.begin(machine),"minimum starts only at100");
                        BlockPos dirty=c.offset(side/2,4,side/2);
                        level.setBlock(dirty,Blocks.STONE.defaultBlockState(),2);CleanroomAsyncTestSupport.finish(manager,handles);
                        handles.get(0).purify(1);
                        for(var u:units) { u.setPower(u.getMaxPower()); CleanroomAsyncTestSupport.supplyAir(u); }
                        CleanroomAsyncTestSupport.tick(level,units.toArray(AirPurifierBlockEntity[]::new));
                        long revision=handles.get(0).revision();
                        pair(metrics,"permission_swap_"+side+"_"+count,128,
                                ()->{level.setBlock(dirty,ModBlocks.CRATE_IRON.get().defaultBlockState(),2);level.setBlock(dirty,Blocks.STONE.defaultBlockState(),2);return handles.get(0).revision();},
                                ()->{level.setBlock(dirty,ModBlocks.CRATE_IRON.get().defaultBlockState(),2);level.setBlock(dirty,Blocks.STONE.defaultBlockState(),2);return handles.get(0).revision();});
                        require(handles.get(0).revision()==revision,"same topology swaps never start a rescan");
                        double start=handles.get(0).cleanlinessPercent();
                        CleanroomAsyncTestSupport.advance(level,1);
                        require(minimum.recordProgress(machine),"minimum reads current powered room");
                        double observed=minimum.minimumFraction();
                        require(Math.abs(observed-(start-.1)/100)<1E-8,"minimum records sub-tick exact scalar");
                        require(Math.abs(legacySample(level,query).percent()/100
                                -CleanroomEnvironment.verifiedCleanlinessFraction(machine))<1E-12,"dirty sample equivalence");
                        pair(metrics,"minimum_dirty_"+side+"_"+count,128,
                                ()->Math.round(legacySample(level,query).percent()/100*1E12),
                                ()->Math.round(CleanroomEnvironment.verifiedCleanlinessFraction(machine)*1E12));
                        pair(metrics,"cycle_dirty_"+side+"_"+count,128,
                                ()->Double.doubleToLongBits(CleanroomEnvironment.verifiedCleanlinessFraction(machine)),
                                ()->Double.doubleToLongBits(CleanroomEnvironment.cycleSample(machine,null).fraction()));
                        handles.get(0).purify(1);
                        require(minimum.recordProgress(machine)&&minimum.minimumFraction()==observed,"recovery never erases cycle low");
                        var restored=new com.hbm.ntm.cleanroom.CleanroomCycleMinimum();restored.load(minimum.save());
                        require(restored.active()&&restored.minimumFraction()==observed,"minimum save preserves in-flight low");
                        for(var u:units)u.setPower(0);
                        require(!minimum.recordProgress(machine)&&minimum.minimumFraction()==observed,"unavailable is not sampled as zero");
                        minimum.reset();require(!minimum.active()&&minimum.minimumFraction()==1,"next cycle independent");
                        level.setBlock(dirty,Blocks.AIR.defaultBlockState(),2);
                        CleanroomAsyncTestSupport.finish(manager,handles);
                        // All optimized samples match the old selection during known loss/power failure too.
                        require(legacySample(level,query).equals(CleanroomEnvironment.at(level,query)),"outage sample equivalence");
                        handles.get(0).purify(1);
                        measurePurifierAirTicks(metrics,level,units,handles,"purifier_air_"+side+"_"+count);
                    }
                } finally { handles.forEach(SealedRoomManager.Handle::close);for(var u:units)level.removeBlock(u.getBlockPos(),false); }
            }
            JsonObject report=new JsonObject();report.add("metrics",metrics);report.addProperty("java",System.getProperty("java.runtime.version"));
            report.addProperty("note","cycle rows compare scalar and machine samples. scan is complete async wall time, not a single tick; permission swaps are identical controls, not before/after optimization");
            Files.writeString(Path.of("cleanroom-interior-performance.json"),new GsonBuilder().setPrettyPrinting().create().toJson(report));
            helper.succeed();
        } finally { ((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(beforeTime); }
    }

    private static CleanroomEnvironment.Sample legacySample(net.minecraft.server.level.ServerLevel level,BlockPos pos) {
        CleanroomEnvironment.Sample best=CleanroomEnvironment.Sample.NONE;
        for(var room:SealedRoomManager.get(level).samplesAt(pos,CleanroomBoundary.INSTANCE)) {
            if(!level.hasChunkAt(room.root())||!(level.getBlockEntity(room.root()) instanceof AirPurifierBlockEntity purifier))continue;
            var sample=new CleanroomEnvironment.Sample(room.environmentVerified(),purifier.isEnvironmentPowered(),room.lastVolume(),room.cleanlinessPercent());
            if(sample.sealed()&&!best.sealed()||sample.sealed()==best.sealed()
                    &&(sample.percent()>best.percent()||sample.percent()==best.percent()&&sample.powered()))best=sample;
        }
        return best;
    }
    private static long sampleChecksum(CleanroomEnvironment.Sample sample) {
        return Double.doubleToLongBits(sample.percent())^sample.volume()^(sample.sealed()?1:0)^(sample.powered()?2:0);
    }

    private static void measurePurifierAirTicks(JsonArray rows,net.minecraft.server.level.ServerLevel level,
            List<AirPurifierBlockEntity> units,List<SealedRoomManager.Handle> handles,String name) {
        long revision=handles.get(0).revision(),tid=Thread.currentThread().getId();
        long[] nanos=new long[31],bytes=new long[31];
        for(int round=-30;round<31;round++) {
            for(var u:units) { u.setPower(u.getMaxPower());CleanroomAsyncTestSupport.supplyAir(u); }
            long elapsed=0,allocated=0;
            for(int tick=0;tick<20;tick++) {
                CleanroomAsyncTestSupport.advance(level,1);
                long beforeBytes=THREADS.getThreadAllocatedBytes(tid),start=System.nanoTime();
                for(int i=0;i<units.size();i++) {
                    var u=units.get(i);AirPurifierBlockEntity.serverTick(level,u.getBlockPos(),u.getBlockState(),u);
                }
                elapsed+=System.nanoTime()-start;allocated+=THREADS.getThreadAllocatedBytes(tid)-beforeBytes;
            }
            for(var u:units)require(u.getPower()==u.getMaxPower()-100&&u.getCompressedAirTank().getFill()==7000,
                    "performance run pays exact maintenance100HE/1000mB per second per device");
            require(handles.get(0).revision()==revision,"supply and operation never rescan room");
            if(round>=0) { nanos[round]=elapsed;bytes[round]=allocated; }
        }
        Arrays.sort(nanos);Arrays.sort(bytes);
        JsonObject row=new JsonObject();row.addProperty("name",name);
        row.addProperty("devices",units.size());
        row.addProperty("all_devices_tick_p50_ns",nanos[15]/20.0);
        row.addProperty("all_devices_tick_p95_ns",nanos[29]/20.0);
        row.addProperty("all_devices_tick_max_ns",nanos[30]/20.0);
        row.addProperty("bytes_per_device_tick",bytes[15]/(20.0*units.size()));
        row.addProperty("note","production ticks, includes room query/network subscriptions/normal state packets; input replenishment and clock advancement excluded; no before-after speedup claim");
        rows.add(row);HbmNtm.LOGGER.info("CLEANROOM_AIR_TICK {}",row);
    }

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
        row.addProperty("before_p95_ns", (double) oldNanos[29] / ops); row.addProperty("after_p95_ns", (double) newNanos[29] / ops);
        row.addProperty("before_max_ns", (double) oldNanos[30] / ops); row.addProperty("after_max_ns", (double) newNanos[30] / ops);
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
