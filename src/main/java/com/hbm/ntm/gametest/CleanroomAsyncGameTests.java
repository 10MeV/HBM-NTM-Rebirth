package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.GenericDoorBlock;
import com.hbm.ntm.blockentity.AirPurifierBlockEntity;
import com.hbm.ntm.blockentity.GenericDoorBlockEntity;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.room.*;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class CleanroomAsyncGameTests {
    private CleanroomAsyncGameTests() { }
    private static void require(boolean ok, String message) { if (!ok) throw new AssertionError(message); }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroomAsyncLoadRace", timeoutTicks = 1200)
    public static void returningChunkWinsAgainstLateMissingSnapshot(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var manager = SealedRoomManager.get(level);
        var anchor = helper.absolutePos(new BlockPos(64, 150, 64));
        var corner = new BlockPos((anchor.getX() & ~15) + 10, anchor.getY(), (anchor.getZ() & ~15) + 6);
        shell(level, corner, 5);
        BlockPos root = corner.offset(2, 2, 2);
        var chunk = new ChunkPos(root);
        var outside = new ChunkPos(chunk.x + 1, chunk.z);
        try (var handle = manager.register(root, CleanroomBoundary.INSTANCE)) {
            // Hold the worker result until after the load notification.
            ((it.unimi.dsi.fastutil.longs.LongSet)field(manager, "unavailableChunks")).add(chunk.toLong());
            awaitUncommittedTerminal(manager, handle);
            SealedRoomManager.chunkLoaded(level, chunk);
            CleanroomAsyncTestSupport.finish(manager, List.of(handle));
            require(handle.volume() == 27, "a stale missing cell must retry without another load event");
            handle.requestRescan();
            awaitUncommittedTerminal(manager, handle);
            var internal = field(handle, "room");
            require(((it.unimi.dsi.fastutil.longs.LongSet)field(internal, "chunks")).contains(outside.toLong()),
                    "the halo actually prefetched outside the shell");
            SealedRoomManager.chunkUnloaded(level, outside);
            CleanroomAsyncTestSupport.finish(manager, List.of(handle));
            require(handle.environmentVerified() && handle.volume() == 27, "prefetch-only unload cannot strand a sealed room");
        } finally {
            SealedRoomManager.chunkLoaded(level, chunk);
            SealedRoomManager.chunkLoaded(level, outside);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "cleanroomAsyncOracle", timeoutTicks = 1200)
    public static void backgroundSnapshotsMatchFrozenOracleAcrossTilesAndHeights(GameTestHelper helper) throws Exception {
        long testStartTime = helper.getLevel().getGameTime();
        try {

        Class<?> type = Class.forName("com.hbm.ntm.room.SealedRoomWork");
        var constructor = type.getDeclaredConstructor(BlockPos.class, int.class, int.class, int.class, int.class); constructor.setAccessible(true);
        Field sideField = type.getDeclaredField("TILE_SIDE"); sideField.setAccessible(true);
        int tileSide = sideField.getInt(null), tileBits = Integer.numberOfTrailingZeros(tileSide);
        Method supply = type.getDeclaredMethod("supply", long.class, byte[].class); supply.setAccessible(true);
        Method advance = type.getDeclaredMethod("advance"); advance.setAccessible(true);
        long fingerprint = 1;
        for (int scenario = 0; scenario < 129; scenario++) {
            int mode = scenario % 8, side = scenario == 128 ? 40 : 2 + scenario % 9;
            BlockPos root = new BlockPos(scenario % 2 == 0 ? -101 : 109, scenario == 128 ? -30 : scenario % 3 == 0 ? -63 : 310, -99 + scenario);
            int maxNodes = mode == 7 ? 15 : 262_144;
            SealedRoomScan.View view = oracleView(root, side, mode);
            CleanroomScanReference reference = new CleanroomScanReference(root, 256, maxNodes, new CleanroomScanReference.View() {
                public boolean inBuildHeight(BlockPos pos) { return view.inBuildHeight(pos); }
                public boolean loaded(BlockPos pos) { return view.loaded(pos); }
                public RoomBoundaryPolicy.Cell cell(BlockPos pos) { return view.cell(pos); }
            });
            while (reference.status() == RoomStatus.SCANNING) reference.step(8192);
            Object work = constructor.newInstance(root, -64, 320, 256, maxNodes);
            LongArrayList missing = new LongArrayList();
            missing.add(BlockPos.asLong(root.getX() >> tileBits, root.getY() >> tileBits, root.getZ() >> tileBits));
            SealedRoomScan actual = (SealedRoomScan) field(work, "scan");
            var uniqueTiles = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
            int batches = 0;
            while (actual.status() == RoomStatus.SCANNING) {
                for (long tileKey : missing) {
                    uniqueTiles.add(tileKey);
                    BlockPos tile = BlockPos.of(tileKey);
                    byte[] bytes = new byte[tileSide * tileSide * tileSide];
                    for (int x = 0; x < tileSide; x++) for (int y = 0; y < tileSide; y++) for (int z = 0; z < tileSide; z++) {
                        BlockPos pos = new BlockPos((tile.getX() << tileBits) + x, (tile.getY() << tileBits) + y, (tile.getZ() << tileBits) + z);
                        if (!view.loaded(pos)) continue;
                        var cell = view.cell(pos);
                        bytes[x << (2 * tileBits) | y << tileBits | z] = (byte) (cell.sealed() ? 1 : cell.airVolume() ? 2 : 3);
                    }
                    supply.invoke(work, tileKey, bytes);
                }
                FutureTask<LongArrayList> task = submit(() -> {
                    require(Thread.currentThread().getName().startsWith("hbm-room-scan-"), "topology executes in shared workers");
                    return (LongArrayList) advance.invoke(work);
                });
                require(task != null, "oracle task admitted");
                missing = task.get(10, TimeUnit.SECONDS);
                require(++batches < 1000, "bounded snapshot progress");
            }
            require(actual.status() == reference.status() && actual.volume() == reference.volume()
                    && Objects.equals(actual.failure(), reference.failure()), "snapshot result matches frozen oracle: " + scenario);
            if (scenario == 128) {
                Field cap = type.getDeclaredField("CACHED_TILES"); cap.setAccessible(true);
                int capacity = cap.getInt(null);
                require(uniqueTiles.size() > capacity && ((java.util.Map<?, ?>) field(work, "tiles")).size() == capacity,
                        "large scenario really evicted snapshot tiles and retained bounded cache");
            }
            for (int x = -2; x <= side + 2; x++) for (int y = -2; y <= side + 2; y++) for (int z = -2; z <= side + 2; z++) {
                BlockPos probe = root.offset(x, y, z);
                require(actual.contains(probe) == reference.contains(probe) && actual.inspected(probe) == reference.inspected(probe),
                        "snapshot full membership/DFS footprint: " + scenario + " " + probe);
            }
            fingerprint = fingerprint * 31 + actual.volume() * 7L + actual.status().ordinal();
        }
        HbmNtm.LOGGER.info("CLEANROOM_ASYNC_ORACLE scenarios=129 (including cache eviction) fingerprint={}", fingerprint);
        helper.succeed();

        } finally { ((net.minecraft.world.level.storage.ServerLevelData)helper.getLevel().getLevelData()).setGameTime(testStartTime); }
    }

    private static SealedRoomScan.View oracleView(BlockPos root, int side, int mode) {
        return new SealedRoomScan.View() {
            public boolean inBuildHeight(BlockPos pos) { return pos.getY() >= -64 && pos.getY() < 320; }
            public boolean loaded(BlockPos pos) { return mode != 2 || pos.getX() >> 4 == root.getX() >> 4; }
            public RoomBoundaryPolicy.Cell cell(BlockPos pos) {
                if (mode == 3) return RoomBoundaryPolicy.Cell.AIR;
                if (mode == 4 && pos.equals(root)) return RoomBoundaryPolicy.Cell.WALL;
                int x = pos.getX() - root.getX(), y = pos.getY() - root.getY(), z = pos.getZ() - root.getZ();
                if (x < 0 || y < 0 || z < 0 || x >= side || y >= side || z >= side) return RoomBoundaryPolicy.Cell.WALL;
                if (mode == 5 && x == 1 && y == 1) return RoomBoundaryPolicy.Cell.WALL;
                return mode == 6 && (x + y + z) % 3 == 0 ? RoomBoundaryPolicy.Cell.INTERIOR : RoomBoundaryPolicy.Cell.AIR;
            }
        };
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroomAsyncRaces", timeoutTicks = 1200)
    public static void lateWorkerResultsNeverSurviveMutationReloadOrProviderRemoval(GameTestHelper helper) throws Exception {
        long testStartTime = helper.getLevel().getGameTime();
        try {

        var level = helper.getLevel();
        BlockPos corner = helper.absolutePos(new BlockPos(2, 2, 2)), root = corner.offset(2, 2, 2), wall = corner.offset(0, 2, 2);
        shell(level, corner, 5);
        var manager = SealedRoomManager.get(level);
        AtomicInteger captured = new AtomicInteger();
        RoomBoundaryPolicy policy = (l, p, state) -> {
            require(l.getServer().isSameThread(), "every policy/world classification stays on server thread");
            captured.incrementAndGet();
            return CleanroomBoundary.INSTANCE.classify(l, p, state);
        };
        var room = manager.register(root, policy);
        try {
            for (int mutation = 0; mutation < 6; mutation++) {
                room.requestRescan();
                FutureTask<?> late = awaitUncommittedTerminal(manager, room);
                long before = room.revision();
                switch (mutation) {
                    case 0 -> level.setBlock(wall, Blocks.AIR.defaultBlockState(), 2);
                    case 1 -> SealedRoomManager.chunkChanged(level, new ChunkPos(root));
                    case 2 -> SealedRoomManager.invalidateAll();
                    case 3 -> SealedRoomManager.boundaryChanged(level, root);
                    case 4 -> room.requestRescan();
                    default -> room.close();
                }
                require(room.status() == RoomStatus.INVALIDATED && room.revision() > before, "immediate authority revocation: " + mutation);
                require(late.isDone(), "race held an actually completed background result");
                if (mutation == 5) {
                    for (int i = 0; i < 10; i++) manager.tick();
                    require(manager.at(root, policy).isEmpty(), "removed provider cannot publish late topology");
                    break;
                }
                CleanroomAsyncTestSupport.finish(manager, List.of(room));
                require(mutation != 0 || room.status() != RoomStatus.SEALED, "old sealed snapshot cannot survive a native wall mutation");
                if (mutation == 0) level.setBlock(wall, ModBlocks.CONCRETE.get().defaultBlockState(), 2);
                CleanroomAsyncTestSupport.finish(manager, List.of(room));
                require(room.status() == RoomStatus.SEALED && room.volume() == 27, "current revision recovers exact geometry");
            }
            require(captured.get() > 0, "real world snapshots exercised");
        } finally { room.close(); }
        helper.succeed();

        } finally { ((net.minecraft.world.level.storage.ServerLevelData)helper.getLevel().getLevelData()).setGameTime(testStartTime); }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "cleanroomAsyncSaturation", timeoutTicks = 1200)
    public static void saturatedWorkersDeferWithoutBlockingAndUnloadCancelsEverything(GameTestHelper helper) throws Exception {
        long testStartTime = helper.getLevel().getGameTime();
        try {

        var level = helper.getLevel();
        var manager = SealedRoomManager.get(level);
        CountDownLatch release = new CountDownLatch(1);
        List<FutureTask<?>> blocked = new ArrayList<>();
        List<SealedRoomManager.Handle> rooms = new ArrayList<>();
        AtomicInteger captured = new AtomicInteger();
        try {
            // Create the pool before obtaining its actual configured size.
            submit(() -> null).get(10, TimeUnit.SECONDS);
            Class<?> workers = Class.forName("com.hbm.ntm.room.SealedRoomWorkers");
            var poolField = workers.getDeclaredField("pool"); poolField.setAccessible(true);
            ThreadPoolExecutor pool = (ThreadPoolExecutor) poolField.get(null);
            CountDownLatch entered = new CountDownLatch(pool.getCorePoolSize());
            for (int i = 0; i < pool.getCorePoolSize(); i++) blocked.add(submit(() -> {
                entered.countDown();
                require(release.await(10, TimeUnit.SECONDS), "test releases blocked workers");
                return null;
            }));
            require(entered.await(5, TimeUnit.SECONDS), "all shared workers held");
            for (int i = 0; i < 32; i++) blocked.add(submit(() -> null));
            require(blocked.stream().allMatch(Objects::nonNull), "bounded queue filled exactly");
            BlockPos anchor = helper.absolutePos(new BlockPos(2, 2, 2));
            for (int i = 0; i < 20; i++) {
                BlockPos root = anchor.offset(i % 4, i / 4, 0);
                rooms.add(manager.register(root, (l, p, state) -> {
                    require(l.getServer().isSameThread(), "saturation never moves world reads to workers");
                    captured.incrementAndGet();
                    return p.equals(root) ? RoomBoundaryPolicy.Cell.AIR : RoomBoundaryPolicy.Cell.WALL;
                }));
            }
            long start = System.nanoTime();
            manager.tick();
            require(System.nanoTime() - start < 1_000_000_000L, "full queue must not block the server thread");
            require(captured.get() <= 4096 && rooms.stream().allMatch(room -> room.status() == RoomStatus.SCANNING),
                    "snapshot budget retained; rejection leaves every root pending");
            for (var task : blocked) task.cancel(false);
            pool.purge(); release.countDown();
            CleanroomAsyncTestSupport.finish(manager, rooms);
            require(rooms.stream().allMatch(room -> room.status() == RoomStatus.SEALED && room.volume() == 1), "deferred roots all recover");
            rooms.forEach(SealedRoomManager.Handle::requestRescan);
            manager.tick();
            SealedRoomManager.unload(level);
            int readsAtUnload = captured.get();
            for (int i = 0; i < 10; i++) manager.tick();
            require(captured.get() == readsAtUnload && rooms.stream().allMatch(room -> room.status() == RoomStatus.INVALIDATED),
                    "unloaded manager cannot snapshot or accept late results");
            require(SealedRoomManager.get(level) != manager, "new lifecycle gets independent manager");
        } finally {
            release.countDown();
            blocked.forEach(task -> { if (task != null) task.cancel(false); });
            rooms.forEach(SealedRoomManager.Handle::close);
        }
        helper.succeed();

        } finally { ((net.minecraft.world.level.storage.ServerLevelData)helper.getLevel().getLevelData()).setGameTime(testStartTime); }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroomAsyncBoundaries", timeoutTicks = 1200)
    public static void concreteColorsSealedNetworksAndRestrictedDoorsFormCleanroomBoundaries(GameTestHelper helper) throws Exception {
        long testStartTime = helper.getLevel().getGameTime();
        try {

        var level = helper.getLevel();
        BlockPos corner = helper.absolutePos(new BlockPos(2, 2, 2));
        shell(level, corner, 5);
        BlockPos root = corner.offset(2, 2, 2), cable = corner.offset(0, 2, 1), pipe = corner.offset(0, 2, 3);
        level.setBlock(root, ModBlocks.AIR_PURIFIER.get().defaultBlockState(), 2);
        var purifier = (AirPurifierBlockEntity) level.getBlockEntity(root);
        var manager = SealedRoomManager.get(level);
        var room = manager.register(root, CleanroomBoundary.INSTANCE);
        try {
            for (Block concrete : new Block[] {ModBlocks.CONCRETE.get(), ModBlocks.CONCRETE_SMOOTH.get(),
                    net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID, "concrete_colored")), ModBlocks.CONCRETE_COLORED_EXT.get(), ModBlocks.BRICK_CONCRETE.get()}) {
                for (var state : concrete.getStateDefinition().getPossibleStates())
                    require(CleanroomBoundary.INSTANCE.classify(level, cable, state).sealed(), "HBM concrete state " + state);
            }
            for (var color : net.minecraft.world.item.DyeColor.values()) {
                Block concrete = net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(
                        new net.minecraft.resources.ResourceLocation("minecraft", color.getName() + "_concrete"));
                require(concrete != null && !CleanroomBoundary.INSTANCE.classify(level, cable, concrete.defaultBlockState()).sealed(),
                        "vanilla concrete is excluded: " + color);
            }
            for (Block block : new Block[] {Blocks.GLASS, Blocks.STONE, Blocks.WHITE_CONCRETE_POWDER,
                    ModBlocks.RED_CABLE.get(), ModBlocks.RED_CABLE_BOX.get(), ModBlocks.FLUID_DUCT_NEO.get(),
                    ModBlocks.FLUID_DUCT_BOX.get(), ModBlocks.FLUID_DUCT_PAINTABLE_BLOCK_EXHAUST.get(),
                    ModBlocks.BRICK_CONCRETE_MOSSY.get(), ModBlocks.BRICK_CONCRETE_CRACKED.get(), ModBlocks.BRICK_CONCRETE_BROKEN.get(),
                    ModBlocks.legacyBlock("brick_concrete_marked").get(), ModBlocks.BRICK_CONCRETE_STAIRS.get(), ModBlocks.CONCRETE_BRICK_SLAB.get()}) {
                require(!CleanroomBoundary.INSTANCE.classify(level, cable, block.defaultBlockState()).sealed(), "ordinary boundary excluded: " + block);
            }
            for (Block block : new Block[] {ModBlocks.DOOR_METAL.get(), ModBlocks.DOOR_OFFICE.get(), ModBlocks.DOOR_BUNKER.get(),
                    ModBlocks.FIRE_DOOR.get(), ModBlocks.WATER_DOOR.get(), ModBlocks.CARGO_DOOR.get(), ModBlocks.VAULT_DOOR.get()}) {
                level.setBlock(cable, block.defaultBlockState(), 2);
                require(!RoomDoors.closed(level, cable), "unlisted door cannot seal: " + block);
            }
            for (Block block : new Block[] {ModBlocks.BLAST_DOOR.get(), ModBlocks.SLIDING_BLAST_DOOR.get(),
                    ModBlocks.ROUND_AIRLOCK_DOOR.get(), ModBlocks.SLIDING_SEAL_DOOR.get(), ModBlocks.TRANSITION_SEAL.get()}) {
                level.setBlock(cable, block.defaultBlockState(), 2);
                require(RoomDoors.closed(level, cable), "allowlisted closed door seals: " + block);
                if (level.getBlockEntity(cable) instanceof GenericDoorBlockEntity door) {
                    door.open();
                    require(!RoomDoors.closed(level, cable), "moving door loses seal immediately");
                }
            }
            // Real network paths cross the wall via the two full-cube conduits.
            for (int dx = -1; dx <= 1; dx++) {
                level.setBlock(cable.offset(dx, 0, 0), ModBlocks.RED_CABLE_PAINTABLE.get().defaultBlockState(), 2);
                level.setBlock(pipe.offset(dx, 0, 0), ModBlocks.FLUID_DUCT_PAINTABLE.get().defaultBlockState(), 2);
            }
            for (int dx = -1; dx <= 1; dx++) {
                var energy = (com.hbm.ntm.blockentity.RedCablePaintableBlockEntity) level.getBlockEntity(cable.offset(dx, 0, 0));
                energy.refreshEnergyNode();
                var fluid = (com.hbm.ntm.blockentity.FluidDuctPaintableBlockEntity) level.getBlockEntity(pipe.offset(dx, 0, 0));
                fluid.setFluidType(com.hbm.ntm.fluid.HbmFluids.WATER);
                com.hbm.ntm.blockentity.FluidPipeBlockEntity.serverTick(level, fluid.getBlockPos(), fluid.getBlockState(), fluid);
            }
            com.hbm.ntm.energy.HbmEnergyNodespace.tick(level);
            com.hbm.ntm.fluid.HbmFluidNodespace.tick(level);
            var insideEnergy = (com.hbm.ntm.blockentity.RedCablePaintableBlockEntity) level.getBlockEntity(cable.east());
            var outsideEnergy = (com.hbm.ntm.blockentity.RedCablePaintableBlockEntity) level.getBlockEntity(cable.west());
            require(insideEnergy.getEnergyNode().getNet() != null
                    && insideEnergy.getEnergyNode().getNet() == outsideEnergy.getEnergyNode().getNet(), "Energy MK2 crosses sealed wall");
            var insideFluid = (com.hbm.ntm.blockentity.FluidDuctPaintableBlockEntity) level.getBlockEntity(pipe.east());
            var outsideFluid = (com.hbm.ntm.blockentity.FluidDuctPaintableBlockEntity) level.getBlockEntity(pipe.west());
            require(insideFluid.getFluidNode().getNet() != null
                    && insideFluid.getFluidNode().getNet() == outsideFluid.getFluidNode().getNet(), "Fluid MK2 crosses sealed wall");
            level.setBlock(cable.east(), Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(pipe.east(), Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(cable.west(), Blocks.AIR.defaultBlockState(), 2);
            level.setBlock(pipe.west(), Blocks.AIR.defaultBlockState(), 2);
            CleanroomAsyncTestSupport.finish(manager, List.of(room));
            require(room.status() == RoomStatus.SEALED && room.volume() == 26, "two sealed penetrations preserve room geometry");
            CleanroomAsyncTestSupport.purify(level, purifier);
            require(purifier.isRoomClean(), "sealed network room purifies normally");
            level.setBlock(cable, ModBlocks.RED_CABLE.get().defaultBlockState(), 2);
            require(!purifier.isRoomClean(), "ordinary replacement cable immediately removes clean authority");
            CleanroomAsyncTestSupport.finish(manager, List.of(room));
            require(room.status() != RoomStatus.SEALED, "ordinary cable is an actual leak");
        } finally { room.close(); level.removeBlock(root, false); }
        helper.succeed();

        } finally { ((net.minecraft.world.level.storage.ServerLevelData)helper.getLevel().getLevelData()).setGameTime(testStartTime); }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_empty", batch = "cleanroomAsyncNaturalTicks", timeoutTicks = 1200)
    public static void naturalServerTicksPurifyThenRevokeOnDoorOpening(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos corner = helper.absolutePos(new BlockPos(2, 2, 2));
        shell(level, corner, 5);
        BlockPos root = corner.offset(2, 2, 2), doorPos = corner.offset(0, 1, 2);
        level.setBlock(root, ModBlocks.AIR_PURIFIER.get().defaultBlockState(), 2);
        var doorState = ModBlocks.SLIDING_SEAL_DOOR.get().defaultBlockState().setValue(GenericDoorBlock.FACING, Direction.EAST);
        level.setBlock(doorPos, doorState, 2);
        var block = (GenericDoorBlock) doorState.getBlock();
        com.hbm.ntm.multiblock.MultiblockHelper.fillOffsets(level, doorPos, block.getMultiblockLayout(doorState, level, doorPos).offsets());
        var purifier = (AirPurifierBlockEntity) level.getBlockEntity(root);
        var door = (GenericDoorBlockEntity) level.getBlockEntity(doorPos);
        AtomicInteger stage = new AtomicInteger(), ticks = new AtomicInteger();
        helper.onEachTick(() -> {
            ticks.incrementAndGet();
            purifier.setPower(10_000); CleanroomAsyncTestSupport.supplyAir(purifier);
            if (stage.get() == 0 && purifier.isRoomClean()) {
                door.open();
                require(!purifier.isRoomClean(), "natural tick opening immediately revokes authority");
                stage.set(1);
            } else if (stage.get() == 1) {
                require(!purifier.isRoomClean(), "late results cannot revive natural tick open room");
                if (!RoomDoors.closed(level, doorPos) && ticks.get() > 80) {
                    level.removeBlock(root, false);
                    helper.succeed();
                }
            }
        });
    }

    static void commitOne(SealedRoomManager manager, SealedRoomManager.Handle handle) throws Exception {
        awaitUncommittedTerminal(manager, handle);
        Object room = field(handle, "room");
        Method advance = room.getClass().getDeclaredMethod("advance", int.class);
        advance.setAccessible(true);
        advance.invoke(room, 512);
    }

    private static FutureTask<?> awaitUncommittedTerminal(SealedRoomManager manager, SealedRoomManager.Handle handle) throws Exception {
        long deadline = System.nanoTime() + 10_000_000_000L;
        Object room = field(handle, "room");
        Method start = room.getClass().getDeclaredMethod("start"); start.setAccessible(true);
        Method advance = room.getClass().getDeclaredMethod("advance", int.class); advance.setAccessible(true);
        start.invoke(room);
        while (System.nanoTime() < deadline) {
            FutureTask<?> task = (FutureTask<?>) field(room, "task");
            Object work = field(room, "work");
            if (task != null && task.isDone() && work != null) {
                task.get(); // establishes visibility before inspecting worker-owned state
                if (((SealedRoomScan) field(work, "scan")).status() != RoomStatus.SCANNING) return task;
            }
            if (task == null || task.isDone()) advance.invoke(room, 512);
            LockSupport.parkNanos(100_000);
        }
        throw new AssertionError("No terminal result was held before commit");
    }

    private static Object field(Object owner, String name) throws Exception {
        Field field = owner.getClass().getDeclaredField(name); field.setAccessible(true); return field.get(owner);
    }
    @SuppressWarnings("unchecked")
    private static <T> FutureTask<T> submit(Callable<T> operation) throws Exception {
        Method method = Class.forName("com.hbm.ntm.room.SealedRoomWorkers").getDeclaredMethod("submit", Callable.class);
        method.setAccessible(true); return (FutureTask<T>) method.invoke(null, operation);
    }
    private static void shell(ServerLevel level, BlockPos corner, int side) {
        for (int x = 0; x < side; x++) for (int y = 0; y < side; y++) for (int z = 0; z < side; z++) {
            boolean wall = x == 0 || y == 0 || z == 0 || x == side - 1 || y == side - 1 || z == side - 1;
            level.setBlock(corner.offset(x, y, z), wall ? ModBlocks.CONCRETE.get().defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
        }
    }
}
