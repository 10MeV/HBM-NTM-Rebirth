package com.hbm.ntm.gametest;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.GenericDoorBlock;
import com.hbm.ntm.blockentity.AirPurifierBlockEntity;
import com.hbm.ntm.blockentity.GenericDoorBlockEntity;
import com.hbm.ntm.cleanroom.CleanroomEnvironment;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.room.*;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.LockSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Opt-in real-world stress measurement, excluded from release jars. */
@PrefixGameTestTemplate(false)
public final class CleanroomDoorStressGameTests {
    private static final com.sun.management.ThreadMXBean THREADS = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    private CleanroomDoorStressGameTests() { }
    private static void require(boolean ok, String message) { if (!ok) throw new AssertionError(message); }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroomDoorStress", timeoutTicks = 12000)
    public static void largeCleanroomsOpeningDoorsKeepAuthorityAndBoundedServerCost(GameTestHelper helper) throws Exception {
        long testStartTime = helper.getLevel().getGameTime();
        try {

        THREADS.setThreadAllocatedMemoryEnabled(true);
        JsonObject report = new JsonObject();
        report.addProperty("java", System.getProperty("java.runtime.version"));
        report.addProperty("processors", Runtime.getRuntime().availableProcessors());
        report.addProperty("scope", "component driver with 50us parks; excludes fixture construction and initial purification; not natural MSPT");
        JsonArray scenarios = new JsonArray(); report.add("scenarios", scenarios);
        try (var recording = new jdk.jfr.Recording(jdk.jfr.Configuration.getConfiguration("profile"))) {
            recording.enable("jdk.ExecutionSample").withPeriod(java.time.Duration.ofMillis(2));
            recording.start();
            for (int[] config : new int[][] {{16,1},{16,16},{16,64},{32,1},{32,16},{62,1},{62,16}}) {
                JsonObject row = scenario(helper, config[0], config[1]);
                scenarios.add(row);
                Files.writeString(Path.of("cleanroom-door-stress.json"), new GsonBuilder().setPrettyPrinting().create().toJson(report));
            }
            recording.stop(); recording.dump(Path.of("cleanroom-door-stress.jfr"));
        }
        helper.succeed();

        } finally { ((net.minecraft.world.level.storage.ServerLevelData)helper.getLevel().getLevelData()).setGameTime(testStartTime); }
    }

    private static JsonObject scenario(GameTestHelper helper, int inner, int providers) throws Exception {
        return scenario(helper, inner, providers, false);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroomLargeDoorStress", timeoutTicks = 12000)
    public static void largeTransitionSealChecksFullMultiblockDoorCost(GameTestHelper helper) throws Exception {
        long testStartTime = helper.getLevel().getGameTime();
        try {

        THREADS.setThreadAllocatedMemoryEnabled(true);
        JsonArray report = new JsonArray();
        for (int providers : new int[] {1,16}) {
            report.add(scenario(helper, 32, providers, true));
            Files.writeString(Path.of("cleanroom-large-door-stress.json"), new GsonBuilder().setPrettyPrinting().create().toJson(report));
        }
        helper.succeed();

        } finally { ((net.minecraft.world.level.storage.ServerLevelData)helper.getLevel().getLevelData()).setGameTime(testStartTime); }
    }

    private static JsonObject scenario(GameTestHelper helper, int inner, int providers, boolean largeDoor) throws Exception {
        ServerLevel level = helper.getLevel();
        int side = inner + 2;
        BlockPos anchor = helper.absolutePos(new BlockPos(1024 + providers * 128 + inner * 16, 0, 2048));
        BlockPos corner = new BlockPos(anchor.getX(), level.getMaxBuildHeight() - side - 8, anchor.getZ());
        for (int x = corner.getX() >> 4; x <= (corner.getX() + side + 16) >> 4; x++)
            for (int z = corner.getZ() >> 4; z <= (corner.getZ() + side + 16) >> 4; z++) level.getChunk(x, z);
        for (int x = 0; x < side; x++) for (int y = 0; y < side; y++) for (int z = 0; z < side; z++) {
            boolean wall = x == 0 || y == 0 || z == 0 || x == side - 1 || y == side - 1 || z == side - 1;
            level.setBlock(corner.offset(x, y, z), wall ? ModBlocks.BRICK_CONCRETE.get().defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
        }
        BlockPos doorPos = corner.offset(side - 1, 1, inner / 2);
        var doorState = (largeDoor ? ModBlocks.TRANSITION_SEAL : ModBlocks.SLIDING_SEAL_DOOR).get()
                .defaultBlockState().setValue(GenericDoorBlock.FACING, Direction.EAST);
        level.setBlock(doorPos, doorState, 2);
        var block = (GenericDoorBlock) doorState.getBlock();
        com.hbm.ntm.multiblock.MultiblockHelper.fillOffsets(level, doorPos, block.getMultiblockLayout(doorState, level, doorPos).offsets());
        var door = (GenericDoorBlockEntity) level.getBlockEntity(doorPos);
        var manager = SealedRoomManager.get(level);
        var units = new ArrayList<AirPurifierBlockEntity>();
        var handles = new ArrayList<SealedRoomManager.Handle>();
        Stats initial = new Stats(), doorCalls = new Stats(), scan = new Stats(), purifier = new Stats(), queries = new Stats();
        Stats churnDoor = new Stats(), churnScan = new Stats();
        JsonObject row = new JsonObject();
        row.addProperty("interior_cells", inner * inner * inner); row.addProperty("providers", providers);
        row.addProperty("door", largeDoor ? "transition_seal" : "sliding_seal_door");
        long gcStart = gcMillis(), heapBefore = usedHeap();
        try {
            for (int i = 0; i < providers; i++) {
                BlockPos pos = corner.offset(1 + i % inner, 2 + i / inner, inner / 2);
                level.setBlock(pos, ModBlocks.AIR_PURIFIER.get().defaultBlockState(), 2);
                units.add((AirPurifierBlockEntity) level.getBlockEntity(pos));
                handles.add(manager.register(pos, CleanroomBoundary.INSTANCE));
            }
            finish(manager, handles, initial);
            int expected = inner * inner * inner - providers;
            require(handles.stream().allMatch(h -> h.status() == RoomStatus.SEALED && h.volume() == expected), "exact stress fixture volume");
            purify(level, units, expected);
            require(units.stream().allMatch(AirPurifierBlockEntity::isRoomClean), "all providers start actually clean");
            long cyclesStarted = System.nanoTime();
            for (int cycle = 0; cycle < 3; cycle++) {
                doorCalls.measure(door::open);
                require(units.stream().noneMatch(AirPurifierBlockEntity::isRoomClean), "opening immediately revokes every provider");
                for (int i = 0; i < 4; i++) {
                    scan.measure(manager::tick);
                    purifier.measure(() -> tickUnits(level, units));
                    queries.measure(() -> queryAll(level, units, false));
                    LockSupport.parkNanos(50_000);
                }
                if (cycle == 0) {
                    finish(manager, handles, scan);
                    require(handles.stream().noneMatch(h -> h.status() == RoomStatus.SEALED), "actual outside leak cannot seal");
                }
                CleanroomAsyncTestSupport.advance(level, 40);
                closeInstantly(door);
                finish(manager, handles, scan);
                require(handles.stream().allMatch(h -> h.status() == RoomStatus.SEALED && h.volume() == expected), "resealed exact stress fixture");
                require(units.stream().noneMatch(AirPurifierBlockEntity::isRoomClean), "reseal never reuses old purification");
                purify(level, units, expected);
                queries.measure(() -> queryAll(level, units, true));
            }
            row.addProperty("cycles_wall_ns", System.nanoTime() - cyclesStarted);
            // Cancel partially captured work repeatedly, including full 64-root queue pressure.
            for (int i = 0; i < 128; i++) {
                churnDoor.measure(door::open);
                require(units.stream().noneMatch(AirPurifierBlockEntity::isRoomClean), "churn always fails closed");
                churnScan.measure(manager::tick);
                closeInstantly(door);
                churnScan.measure(manager::tick);
                LockSupport.parkNanos(50_000);
            }
            finish(manager, handles, scan);
            require(handles.stream().allMatch(h -> h.status() == RoomStatus.SEALED && h.volume() == expected), "all roots recover after churn");
            row.add("initial_scan_ticks", initial.json()); row.add("door_open", doorCalls.json());
            row.add("scan_ticks", scan.json()); row.add("purifier_ticks", purifier.json()); row.add("query_batches", queries.json());
            row.add("churn_door", churnDoor.json()); row.add("churn_scan", churnScan.json());
            row.addProperty("gc_ms", gcMillis() - gcStart); row.addProperty("heap_before", heapBefore); row.addProperty("heap_after", usedHeap());
            HbmNtm.LOGGER.info("CLEANROOM_DOOR_STRESS interior={} providers={} doorMaxNs={} scanP99Ns={} scanMaxNs={} churnMaxNs={}",
                    inner * inner * inner, providers, row.getAsJsonObject("door_open").get("max_ns"),
                    row.getAsJsonObject("scan_ticks").get("p99_ns"), row.getAsJsonObject("scan_ticks").get("max_ns"),
                    row.getAsJsonObject("churn_scan").get("max_ns"));
        } finally {
            handles.forEach(SealedRoomManager.Handle::close);
            for (var unit : units) level.removeBlock(unit.getBlockPos(), false);
            level.removeBlock(doorPos, false);
        }
        return row;
    }

    private static void closeInstantly(GenericDoorBlockEntity door) {
        // Development driver skips animation time via the real load invalidation
        // path; natural-animation performance is measured separately.
        var tag = door.saveWithoutMetadata(); tag.putByte("state", GenericDoorBlockEntity.STATE_CLOSED); tag.putInt("openTicks", 0); door.load(tag);
    }
    private static void finish(SealedRoomManager manager, List<SealedRoomManager.Handle> handles, Stats stats) {
        long deadline = System.nanoTime() + 90_000_000_000L;
        while (handles.stream().anyMatch(h -> h.status() == RoomStatus.SCANNING || h.status() == RoomStatus.INVALIDATED)) {
            stats.measure(manager::tick);
            LockSupport.parkNanos(50_000);
            require(System.nanoTime() < deadline, "bounded stress scan completion");
        }
    }
    private static void purify(ServerLevel level, List<AirPurifierBlockEntity> units, int volume) {
        // Geometry stress excludes filling time: seed the public room scalar,
        // then run real paid maintenance ticks. Rate/energy are verified separately.
        for (var handle : SealedRoomManager.get(level).at(units.get(0).getBlockPos(), CleanroomBoundary.INSTANCE)) handle.purify(1);
        tickUnits(level, units);
    }
    private static void tickUnits(ServerLevel level, List<AirPurifierBlockEntity> units) {
        CleanroomAsyncTestSupport.advance(level, 1);
        for (var unit : units) {
            unit.setPower(unit.getMaxPower()); CleanroomAsyncTestSupport.supplyAir(unit);
            AirPurifierBlockEntity.serverTick(level, unit.getBlockPos(), unit.getBlockState(), unit);
        }
    }
    private static void queryAll(ServerLevel level, List<AirPurifierBlockEntity> units, boolean expected) {
        for (var unit : units) require(CleanroomEnvironment.isClean(level, unit.getBlockPos()) == expected, "authoritative clean query");
    }
    private static long usedHeap() { return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed(); }
    private static long gcMillis() { return ManagementFactory.getGarbageCollectorMXBeans().stream().mapToLong(b -> Math.max(0, b.getCollectionTime())).sum(); }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroomDoorPaired", timeoutTicks = 12000)
    public static void pairedCaptureOptimizationPreservesGeometryAndMeasuresSameJvm(GameTestHelper helper) throws Exception {
        long testStartTime = helper.getLevel().getGameTime();
        try {

        THREADS.setThreadAllocatedMemoryEnabled(true);
        var level = helper.getLevel(); JsonArray report = new JsonArray();
        for (int[] config : new int[][] {{32,1},{32,16},{62,1},{62,16}}) {
            int inner=config[0], count=config[1], side=inner+2;
            BlockPos anchor = helper.absolutePos(new BlockPos(16384+inner*128+count*128,0,16384));
            BlockPos corner = new BlockPos(anchor.getX(),level.getMaxBuildHeight()-side-8,anchor.getZ());
            for(int x=corner.getX()>>4;x<=(corner.getX()+side)>>4;x++)
                for(int z=corner.getZ()>>4;z<=(corner.getZ()+side)>>4;z++)level.getChunk(x,z);
            for(int x=0;x<side;x++)for(int y=0;y<side;y++)for(int z=0;z<side;z++) {
                boolean wall=x==0||y==0||z==0||x==side-1||y==side-1||z==side-1;
                level.setBlock(corner.offset(x,y,z),wall?ModBlocks.BRICK_CONCRETE.get().defaultBlockState():Blocks.AIR.defaultBlockState(),2);
            }
            var before=com.hbm.ntm.gametest.doorbaseline.SealedRoomManager.get(level);
            var after=SealedRoomManager.get(level);
            var oldRooms=new ArrayList<com.hbm.ntm.gametest.doorbaseline.SealedRoomManager.Handle>();
            var newRooms=new ArrayList<SealedRoomManager.Handle>();
            Stats oldStats=new Stats(),newStats=new Stats();
            try {
                for(int i=0;i<count;i++) {
                    BlockPos root=corner.offset(i+1,2,2);
                    oldRooms.add(before.register(root,CleanroomBoundary.INSTANCE));newRooms.add(after.register(root,CleanroomBoundary.INSTANCE));
                }
                for(int round=-5;round<9;round++) {
                    Stats b=new Stats(),a=new Stats();
                    oldRooms.forEach(com.hbm.ntm.gametest.doorbaseline.SealedRoomManager.Handle::requestRescan);
                    newRooms.forEach(SealedRoomManager.Handle::requestRescan);
                    Runnable runOld=()->{
                        long deadline=System.nanoTime()+90_000_000_000L;
                        while(oldRooms.stream().anyMatch(h->h.status()==RoomStatus.SCANNING||h.status()==RoomStatus.INVALIDATED)) {
                            b.measure(before::tick);LockSupport.parkNanos(50_000);
                            require(System.nanoTime()<deadline,"paired baseline completion");
                        }
                    };
                    Runnable runNew=()->finish(after,newRooms,a);
                    if((round&1)==0){runOld.run();runNew.run();}else{runNew.run();runOld.run();}
                    require(oldRooms.stream().allMatch(h->h.status()==RoomStatus.SEALED&&h.volume()==inner*inner*inner)
                            &&newRooms.stream().allMatch(h->h.status()==RoomStatus.SEALED&&h.volume()==inner*inner*inner),"paired exact full volume");
                    for(int i=0;i<count;i++)for(int x=-1;x<=side;x++)for(int y=-1;y<=side;y++)for(int z=-1;z<=side;z++) {
                        BlockPos p=corner.offset(x,y,z);require(oldRooms.get(i).contains(p)==newRooms.get(i).contains(p),"paired full membership");
                    }
                    if(round>=0){oldStats.ns.add(b.ns.longStream().sum());newStats.ns.add(a.ns.longStream().sum());oldStats.allocated+=b.allocated;newStats.allocated+=a.allocated;}
                }
                JsonObject row=new JsonObject();row.addProperty("volume",inner*inner*inner);row.addProperty("providers",count);
                row.add("baseline_complete_scan",oldStats.json());row.add("optimized_complete_scan",newStats.json());report.add(row);
                Files.writeString(Path.of("cleanroom-door-paired.json"),new GsonBuilder().setPrettyPrinting().create().toJson(report));
                HbmNtm.LOGGER.info("CLEANROOM_DOOR_PAIRED volume={} providers={} beforeMedianNs={} afterMedianNs={} beforeAllocated={} afterAllocated={}",
                        inner*inner*inner,count,oldStats.json().get("p50_ns"),newStats.json().get("p50_ns"),oldStats.allocated,newStats.allocated);
            }finally{oldRooms.forEach(com.hbm.ntm.gametest.doorbaseline.SealedRoomManager.Handle::close);newRooms.forEach(SealedRoomManager.Handle::close);com.hbm.ntm.gametest.doorbaseline.SealedRoomManager.unload(level);}
        }
        helper.succeed();

        } finally { ((net.minecraft.world.level.storage.ServerLevelData)helper.getLevel().getLevelData()).setGameTime(testStartTime); }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroomStressLimits", timeoutTicks = 12000)
    public static void roomOverNodeLimitNeverGrantsCleanAuthority(GameTestHelper helper) {
        long testStartTime = helper.getLevel().getGameTime();
        try {

        var level = helper.getLevel(); var manager = SealedRoomManager.get(level);
        BlockPos anchor = helper.absolutePos(new BlockPos(8192, 0, 8192));
        BlockPos corner = new BlockPos(anchor.getX(), level.getMaxBuildHeight() - 80, anchor.getZ());
        for (int x = corner.getX() >> 4; x <= (corner.getX() + 68) >> 4; x++)
            for (int z = corner.getZ() >> 4; z <= (corner.getZ() + 68) >> 4; z++) level.getChunk(x, z);
        for (int x = 0; x < 68; x++) for (int y = 0; y < 68; y++) for (int z = 0; z < 68; z++) {
            boolean wall = x == 0 || y == 0 || z == 0 || x == 67 || y == 67 || z == 67;
            level.setBlock(corner.offset(x, y, z), wall ? ModBlocks.BRICK_CONCRETE.get().defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
        }
        BlockPos root = corner.offset(2, 2, 2);
        level.setBlock(root, ModBlocks.AIR_PURIFIER.get().defaultBlockState(), 2);
        var unit = (AirPurifierBlockEntity) level.getBlockEntity(root);
        var handle = manager.register(root, CleanroomBoundary.INSTANCE);
        Stats stats = new Stats();
        try {
            finish(manager, List.of(handle), stats);
            require(handle.status() == RoomStatus.TOO_LARGE && !unit.isRoomClean(), "66^3 room hits exact node cap and never seals");
            JsonObject result = stats.json(); result.addProperty("status", handle.status().name());
            try { Files.writeString(Path.of("cleanroom-door-oversize.json"), result.toString()); }
            catch (java.io.IOException failure) { throw new RuntimeException(failure); }
        } finally { handle.close(); level.removeBlock(root, false); }
        helper.succeed();

        } finally { ((net.minecraft.world.level.storage.ServerLevelData)helper.getLevel().getLevelData()).setGameTime(testStartTime); }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroomSnapshotEquivalence", timeoutTicks = 1200)
    public static void airSectionFastPathMatchesPerCellWorldReadsAndCustomPolicies(GameTestHelper helper) {
        long testStartTime = helper.getLevel().getGameTime();
        try {

        var level = helper.getLevel();
        BlockPos anchor = helper.absolutePos(new BlockPos(12288, 0, 12288));
        BlockPos corner = new BlockPos(anchor.getX() & ~15, level.getMaxBuildHeight() - 64, anchor.getZ() & ~15);
        for (int x = corner.getX() >> 4; x <= (corner.getX() + 34) >> 4; x++)
            for (int z = corner.getZ() >> 4; z <= (corner.getZ() + 34) >> 4; z++) level.getChunk(x, z);
        for (int x = 0; x < 34; x++) for (int y = 0; y < 34; y++) for (int z = 0; z < 34; z++) {
            boolean wall = x == 0 || y == 0 || z == 0 || x == 33 || y == 33 || z == 33;
            level.setBlock(corner.offset(x, y, z), wall ? ModBlocks.BRICK_CONCRETE.get().defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
        }
        BlockPos root = corner.offset(2, 2, 2), mutation = corner.offset(18, 18, 18);
        var manager = SealedRoomManager.get(level);
        int[] callbacks = {0};
        var fast = manager.register(root, CleanroomBoundary.INSTANCE);
        RoomBoundaryPolicy custom = (l, p, state) -> { callbacks[0]++; require(l.getServer().isSameThread(), "custom callback stays on main thread"); return CleanroomBoundary.INSTANCE.classify(l,p,state); };
        var exact = manager.register(root, custom);
        try {
            for (var state : List.of(Blocks.AIR.defaultBlockState(), ModBlocks.MACHINE_ASSEMBLY_MACHINE.get().defaultBlockState(),
                    ModBlocks.BRICK_CONCRETE.get().defaultBlockState(), Blocks.CAVE_AIR.defaultBlockState())) {
                level.setBlock(mutation, state, 2);
                finish(manager, List.of(fast,exact), new Stats());
                require(fast.status() == RoomStatus.SEALED && exact.status() == RoomStatus.SEALED && fast.volume() == exact.volume(), "air section and per-cell custom view same volume");
                for (int x = 0; x < 34; x++) for (int y = 0; y < 34; y++) for (int z = 0; z < 34; z++) {
                    BlockPos pos = corner.offset(x,y,z);
                    require(fast.contains(pos) == exact.contains(pos), "air section and custom callback full membership");
                }
            }
            require(callbacks[0] > 32768, "custom policies never use cleanroom air shortcut");
        } finally { fast.close(); exact.close(); }
        helper.succeed();

        } finally { ((net.minecraft.world.level.storage.ServerLevelData)helper.getLevel().getLevelData()).setGameTime(testStartTime); }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroomDoorNaturalStress", timeoutTicks = 18000)
    public static void simultaneousNaturalDoorAnimationsMeasureWholeServerTicks(GameTestHelper helper) {
        var level = helper.getLevel();
        var manager = SealedRoomManager.get(level);
        var chunks = new ArrayList<net.minecraft.world.level.ChunkPos>();
        var units = new ArrayList<AirPurifierBlockEntity>();
        var doors = new ArrayList<GenericDoorBlockEntity>();
        var handles = new ArrayList<SealedRoomManager.Handle>();
        // Four independent 4096-cell rooms, 16 real providers each.
        for (int room = 0; room < 4; room++) {
            BlockPos anchor = helper.absolutePos(new BlockPos(4096 + room * 64, 0, 4096));
            BlockPos corner = new BlockPos(anchor.getX(), level.getMaxBuildHeight() - 32, anchor.getZ());
            for (int x = (corner.getX() - 16) >> 4; x <= (corner.getX() + 34) >> 4; x++)
                for (int z = (corner.getZ() - 16) >> 4; z <= (corner.getZ() + 34) >> 4; z++) {
                    var chunk = new net.minecraft.world.level.ChunkPos(x, z);
                    if (!level.getForcedChunks().contains(chunk.toLong())) { level.setChunkForced(x, z, true); chunks.add(chunk); }
                    level.getChunk(x, z);
                }
            for (int x = 0; x < 18; x++) for (int y = 0; y < 18; y++) for (int z = 0; z < 18; z++) {
                boolean wall = x == 0 || y == 0 || z == 0 || x == 17 || y == 17 || z == 17;
                level.setBlock(corner.offset(x, y, z), wall ? ModBlocks.BRICK_CONCRETE.get().defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
            }
            BlockPos doorPos = corner.offset(17, 1, 8);
            var state = ModBlocks.SLIDING_SEAL_DOOR.get().defaultBlockState().setValue(GenericDoorBlock.FACING, Direction.EAST);
            level.setBlock(doorPos, state, 2);
            var block = (GenericDoorBlock) state.getBlock();
            com.hbm.ntm.multiblock.MultiblockHelper.fillOffsets(level, doorPos, block.getMultiblockLayout(state, level, doorPos).offsets());
            doors.add((GenericDoorBlockEntity) level.getBlockEntity(doorPos));
            for (int i = 0; i < 16; i++) {
                BlockPos pos = corner.offset(i + 1, 2, 8);
                level.setBlock(pos, ModBlocks.AIR_PURIFIER.get().defaultBlockState(), 2);
                units.add((AirPurifierBlockEntity) level.getBlockEntity(pos));
                handles.add(manager.register(pos, CleanroomBoundary.INSTANCE));
            }
        }
        int[] stage = {0}, ticks = {0}, since = {0};
        jdk.jfr.Recording naturalRecording;
        try {
            naturalRecording = new jdk.jfr.Recording(jdk.jfr.Configuration.getConfiguration("profile"));
            naturalRecording.enable("hbm.CleanroomServerTick").withThreshold(java.time.Duration.ZERO);
            naturalRecording.enable("jdk.ExecutionSample").withPeriod(java.time.Duration.ofMillis(1));
            naturalRecording.enable("jdk.SafepointBegin").withThreshold(java.time.Duration.ZERO);
            naturalRecording.enable("jdk.SafepointEnd").withThreshold(java.time.Duration.ZERO);
            naturalRecording.start();
        } catch (Exception failure) { throw new RuntimeException(failure); }
        long[] recoveryGcStart = {0};
        var spikeProbe = new CleanroomSpikeProbe();
        Stats steady = new Stats(), open = new Stats(), recovery = new Stats(), calls = new Stats();
        JsonObject report = new JsonObject();
        report.addProperty("rooms", 4); report.addProperty("providers", 64); report.addProperty("volume_per_room", 4080);
        helper.onEachTick(() -> {
            ticks[0]++;
            spikeProbe.stage = stage[0];
            // Previous complete server tick, including natural door ticker,
            // all providers, scheduler, world and entity work. Fixture setup excluded.
            long previous = level.getServer().tickTimes[Math.floorMod(level.getServer().getTickCount() - 1, 100)];
            if (stage[0] == 1) steady.ns.add(previous);
            if (stage[0] == 2) open.ns.add(previous);
            if (stage[0] == 3) recovery.ns.add(previous);
            for (var unit : units) { unit.setPower(unit.getMaxPower()); CleanroomAsyncTestSupport.supplyAir(unit); }
            if (stage[0] == 0 && units.stream().allMatch(AirPurifierBlockEntity::isRoomClean)) {
                require(handles.stream().allMatch(h -> h.volume() == 4080), "independent rooms exact volume");
                stage[0] = 1; since[0] = ticks[0];
            } else if (stage[0] == 1 && ticks[0] - since[0] >= 120) {
                calls.measure(() -> doors.forEach(GenericDoorBlockEntity::open));
                require(units.stream().noneMatch(AirPurifierBlockEntity::isRoomClean), "four natural doors immediately revoke64 providers");
                stage[0] = 2; since[0] = ticks[0];
            } else if (stage[0] == 2) {
                require(units.stream().noneMatch(AirPurifierBlockEntity::isRoomClean), "open animation/outside never restores authority");
                if (ticks[0] - since[0] >= 160 && doors.stream().allMatch(d -> d.state() == GenericDoorBlockEntity.STATE_OPEN)) {
                    calls.measure(() -> doors.forEach(GenericDoorBlockEntity::close));
                    stage[0] = 3; since[0] = ticks[0];
                    recoveryGcStart[0] = gcMillis();
                }
            } else if (stage[0] == 3 && units.stream().allMatch(AirPurifierBlockEntity::isRoomClean)) {
                report.addProperty("recovery_game_ticks", ticks[0] - since[0]);
                report.addProperty("recovery_gc_ms", gcMillis() - recoveryGcStart[0]);
                report.add("spike_windows", spikeProbe.spikes());
                spikeProbe.close();
                try {
                    naturalRecording.stop(); naturalRecording.dump(Path.of("cleanroom-door-natural-stress.jfr")); naturalRecording.close();
                } catch (java.io.IOException failure) { throw new RuntimeException(failure); }
                report.add("steady_server_tick", steady.json()); report.add("open_server_tick", open.json());
                report.add("recovery_server_tick", recovery.json()); report.add("four_door_calls", calls.json());
                require(handles.stream().allMatch(h -> h.status() == RoomStatus.SEALED && h.volume() == 4080), "all independent roots recover");
                try { Files.writeString(Path.of("cleanroom-door-natural-stress.json"), new GsonBuilder().setPrettyPrinting().create().toJson(report)); }
                catch (java.io.IOException failure) { throw new RuntimeException(failure); }
                HbmNtm.LOGGER.info("CLEANROOM_DOOR_NATURAL steadyMax={} openMax={} recoverMax={} recoveryTicks={}",
                        steady.json().get("max_ns"), open.json().get("max_ns"), recovery.json().get("max_ns"), ticks[0] - since[0]);
                handles.forEach(SealedRoomManager.Handle::close);
                for (var unit : units) level.removeBlock(unit.getBlockPos(), false);
                for (var door : doors) level.removeBlock(door.getBlockPos(), false);
                for (var chunk : chunks) level.setChunkForced(chunk.x, chunk.z, false);
                helper.succeed();
            }
        });
    }
    private static final class Stats {
        final it.unimi.dsi.fastutil.longs.LongArrayList ns = new it.unimi.dsi.fastutil.longs.LongArrayList();
        long allocated;
        void measure(Runnable run) {
            long a = THREADS.getCurrentThreadAllocatedBytes(), t = System.nanoTime();
            run.run(); long elapsed = System.nanoTime() - t;
            allocated += THREADS.getCurrentThreadAllocatedBytes() - a; ns.add(elapsed);
        }
        JsonObject json() {
            long[] sorted = ns.toLongArray(); java.util.Arrays.sort(sorted);
            JsonObject out = new JsonObject(); out.addProperty("samples", sorted.length);
            out.addProperty("total_ns", ns.longStream().sum()); out.addProperty("allocated_bytes", allocated);
            if (sorted.length > 0) {
                out.addProperty("p50_ns", sorted[sorted.length / 2]); out.addProperty("p95_ns", sorted[(sorted.length - 1) * 95 / 100]);
                out.addProperty("p99_ns", sorted[(sorted.length - 1) * 99 / 100]); out.addProperty("max_ns", sorted[sorted.length - 1]);
            }
            JsonArray raw = new JsonArray(); for (long value : ns) raw.add(value); out.add("raw_ns", raw); return out;
        }
    }
}
