package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.blockentity.DroneCrateBlockEntity;
import com.hbm.ntm.blockentity.DroneLogisticsBlockEntity;
import com.hbm.ntm.blockentity.FluidPipeBlockEntity;
import com.hbm.ntm.blockentity.FluidTankBlockEntity;
import com.hbm.ntm.drone.DroneFilter;
import com.hbm.ntm.entity.item.DeliveryDroneEntity;
import com.hbm.ntm.entity.item.RequestDroneEntity;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.item.DroneItem;
import com.hbm.ntm.item.FluidIdentifierItem;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModEntityTypes;
import com.hbm.ntm.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * Server-side regression coverage for the source-backed drone logistics contracts.  These
 * tests exercise actual block-entity ticks and entities; they are deliberately not a
 * replacement for the client OBJ/particle/GUI acceptance pass.
 */
@PrefixGameTestTemplate(false)
public final class DroneLogisticsGameTests {
    private DroneLogisticsGameTests() {
    }

    public static void register(RegisterGameTestsEvent event) {
        event.register(DroneLogisticsGameTests.class);
    }

    /** TileEntityDroneCrate loads every cargo slot, flies to its linked point, then unloads. */
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_logistics", batch = "dronePatrol")
    public static void patrolDroneTransfersCargoBetweenLinkedCrates(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos sourcePos = helper.absolutePos(new BlockPos(2, 2, 2));
        BlockPos destinationPos = helper.absolutePos(new BlockPos(8, 2, 2));
        level.setBlock(sourcePos, ModBlocks.DRONE_CRATE.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(destinationPos, ModBlocks.DRONE_CRATE.get().defaultBlockState(), Block.UPDATE_ALL);
        if (!(level.getBlockEntity(sourcePos) instanceof DroneCrateBlockEntity source)
                || !(level.getBlockEntity(destinationPos) instanceof DroneCrateBlockEntity destination)) {
            throw new AssertionError("Drone crate fixture did not create both block entities");
        }

        source.items().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 12));
        source.handleLegacyButton(null, 0, DroneCrateBlockEntity.CONTROL_TOGGLE_MODE);
        source.setNextDroneTarget(destination.dronePoint());
        // The receiving crate requires a linked target before its legacy per-tick dock AABB
        // can unload the arriving drone.  Its own empty cargo means it cannot reload it.
        destination.setNextDroneTarget(source.dronePoint());

        DeliveryDroneEntity drone = new DeliveryDroneEntity(ModEntityTypes.DELIVERY_DRONE.get(), level);
        drone.moveTo(source.dronePoint().getX() + 0.5D, source.dronePoint().getY(),
                source.dronePoint().getZ() + 0.5D, 0.0F, 0.0F);
        level.addFreshEntity(drone);

        helper.startSequence()
                .thenIdle(50)
                .thenExecute(() -> {
                    assertEmpty(source.items().getStackInSlot(0), "source crate cargo was loaded into patrol drone");
                    ItemStack received = destination.items().getStackInSlot(0);
                    assertTrue(received.is(Items.IRON_INGOT) && received.getCount() == 12,
                            "destination crate received the complete patrol cargo");
                    assertTrue(drone.appearance() == 0, "unloaded patrol drone returned to empty appearance");
                })
                .thenSucceed();
    }

    /** EntityRequestDrone executes provider pickup, requester unload and dock return in order. */
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_logistics", batch = "droneDirectRequest", timeoutTicks = 120)
    public static void requestDronePicksUnloadsAndReturnsToDock(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos providerPos = helper.absolutePos(new BlockPos(2, 2, 8));
        BlockPos requesterPos = helper.absolutePos(new BlockPos(7, 2, 8));
        BlockPos dockPos = helper.absolutePos(new BlockPos(12, 2, 8));
        level.setBlock(providerPos, ModBlocks.DRONE_CRATE_PROVIDER.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(requesterPos, ModBlocks.DRONE_CRATE_REQUESTER.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(dockPos, ModBlocks.DRONE_DOCK.get().defaultBlockState(), Block.UPDATE_ALL);
        if (!(level.getBlockEntity(providerPos) instanceof DroneLogisticsBlockEntity provider)
                || !(level.getBlockEntity(requesterPos) instanceof DroneLogisticsBlockEntity requester)
                || !(level.getBlockEntity(dockPos) instanceof DroneLogisticsBlockEntity dock)) {
            throw new AssertionError("Request-drone fixture did not create provider/requester/dock block entities");
        }

        provider.items().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 12));
        requester.setFilter(0, new ItemStack(Items.IRON_INGOT));
        RequestDroneEntity drone = new RequestDroneEntity(ModEntityTypes.REQUEST_DRONE.get(), level);
        BlockPos providerPoint = providerPos.above();
        BlockPos requesterPoint = requesterPos.above();
        BlockPos dockPoint = dockPos.above();
        drone.moveTo(providerPoint.getX() + 0.5D, providerPoint.getY() + 1.0D,
                providerPoint.getZ() + 0.5D, 0.0F, 0.0F);
        DroneFilter requestedIron = new DroneFilter(new ItemStack(Items.IRON_INGOT), null);
        drone.addPickup(requestedIron);
        drone.addPosition(requesterPoint);
        drone.addUnload();
        drone.addPosition(dockPoint);
        drone.addDock();
        level.addFreshEntity(drone);

        helper.startSequence()
                // EntityRequestDrone keeps the legacy fixed five-tick pickup and unload
                // pauses, plus a zero-motion tick before every following program action.
                // Allow its complete two-station return to finish without making timing a
                // modern gameplay constraint of the test itself.
                .thenIdle(90)
                .thenExecute(() -> {
                    require(helper, provider.items().getStackInSlot(0).isEmpty(),
                            "provider cargo was picked up by request drone");
                    ItemStack delivered = requester.items().getStackInSlot(9);
                    require(helper, delivered.is(Items.IRON_INGOT) && delivered.getCount() == 12,
                            "requester received the complete requested stack");
                    ItemStack returnedDrone = dock.items().getStackInSlot(0);
                    require(helper, returnedDrone.is(ModItems.DRONE.get())
                                    && DroneItem.typeOf(returnedDrone) == DroneItem.DroneType.REQUEST,
                            "request drone was returned to the dock inventory");
                    require(helper, drone.isRemoved(), "returning request drone was discarded only after dock handoff");
                })
                .thenSucceed();
    }

    /**
     * TileEntityDroneDock's own 20-tick announcement/dispatch path must consume a request
     * drone only after it has discovered the full waypoint-mediated route, then completes
     * pickup, delivery and the return to dock through that actual discovered route.
     */
    // GameTest packs templates into 15x15 cells; the request-network fixture itself
    // uses an isolated forced lane so its legacy discovery budget is deterministic.
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_logistics", batch = "droneDockDispatch", timeoutTicks = 400)
    public static void dockDispatchesAcrossRequestWaypointAndRecoversDrone(GameTestHelper helper) throws ReflectiveOperationException {
        ServerLevel level = helper.getLevel();
        // RequestNetwork discovers only five new local nodes per announcement.  Its
        // source contract must not be changed to compensate for unrelated tests
        // publishing nodes in the packed GameTest cells, so use an isolated chunk lane.
        // The template may start at -60. A relative height of 124 still cuts
        // through terrain and falling gravel can occupy a station's LOS point.
        BlockPos fixtureBase = helper.absolutePos(new BlockPos(0, 0, 280_000))
                .atY(level.getMaxBuildHeight() - 24);
        // The route remains the same three stations linked only through the waypoint.
        BlockPos dockPos = fixtureBase.offset(2, 0, 2);
        BlockPos providerPos = fixtureBase.offset(7, 0, 2);
        BlockPos requesterPos = fixtureBase.offset(12, 0, 2);
        BlockPos waypointPos = fixtureBase.offset(7, 0, 6);
        var fixturePositions = java.util.List.of(dockPos, providerPos, requesterPos, waypointPos);
        var priorForced = new java.util.HashMap<Long, Boolean>();
        for (var pos : fixturePositions) {
            long chunk = new net.minecraft.world.level.ChunkPos(pos).toLong();
            priorForced.putIfAbsent(chunk, level.getForcedChunks().contains(chunk));
        }
        // GameTestServer does not restore ordinary server forced-chunk tickets from
        // the persisted flag. Reacquire even when a prior failed run saved true.
        for (long chunk : priorForced.keySet()) {
            var chunkPos = new net.minecraft.world.level.ChunkPos(chunk);
            level.setChunkForced(chunkPos.x, chunkPos.z, false);
            level.setChunkForced(chunkPos.x, chunkPos.z, true);
        }
        var fixtureCleaned = new boolean[1];
        Runnable cleanup = () -> {
            if (fixtureCleaned[0]) return;
            fixtureCleaned[0] = true;
            try {
                for (var pos : fixturePositions) {
                    var host = level.getBlockEntity(pos);
                    if (host instanceof DroneLogisticsBlockEntity machine)
                        for (int slot = 0; slot < machine.items().getSlots(); slot++) machine.items().setStackInSlot(slot, ItemStack.EMPTY);
                    level.removeBlock(pos, false);
                    level.removeBlock(pos.below(), false);
                }
            } finally {
                for (var entry : priorForced.entrySet()) {
                    var chunkPos = new net.minecraft.world.level.ChunkPos(entry.getKey());
                    level.setChunkForced(chunkPos.x, chunkPos.z, entry.getValue());
                }
            }
        };
        // Test-only listener guarantees ticket restoration on assertion failure or
        // timeout too; the helper does not expose its GameTestInfo publicly.
        var infoField = GameTestHelper.class.getDeclaredField("testInfo");
        infoField.setAccessible(true);
        ((net.minecraft.gametest.framework.GameTestInfo) infoField.get(helper)).addListener(new net.minecraft.gametest.framework.GameTestListener() {
            @Override public void testStructureLoaded(net.minecraft.gametest.framework.GameTestInfo info) { }
            @Override public void testPassed(net.minecraft.gametest.framework.GameTestInfo info) { cleanup.run(); }
            @Override public void testFailed(net.minecraft.gametest.framework.GameTestInfo info) { cleanup.run(); }
        });
        clearDispatchFixtureAir(level, fixtureBase);
        level.setBlock(dockPos.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(providerPos.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(requesterPos.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(dockPos, ModBlocks.DRONE_DOCK.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(providerPos, ModBlocks.DRONE_CRATE_PROVIDER.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(requesterPos, ModBlocks.DRONE_CRATE_REQUESTER.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(waypointPos.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(waypointPos, ModBlocks.DRONE_WAYPOINT_REQUEST.get().defaultBlockState(), Block.UPDATE_ALL);
        // Placement through the actual block state and BE path matches the legacy
        // support/survival contract without relying on a synthetic structure BE tag.
        if (!(level.getBlockEntity(dockPos) instanceof DroneLogisticsBlockEntity dock)
                || !(level.getBlockEntity(providerPos) instanceof DroneLogisticsBlockEntity provider)
                || !(level.getBlockEntity(requesterPos) instanceof DroneLogisticsBlockEntity requester)) {
            throw new AssertionError("Dock dispatch fixture did not create all logistics block entities");
        }

        dock.items().setStackInSlot(0, DroneItem.withType(new ItemStack(ModItems.DRONE.get()),
                DroneItem.DroneType.REQUEST));
        provider.items().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 12));
        requester.setFilter(0, new ItemStack(Items.IRON_INGOT));

        helper.startSequence()
                // A node's legacy PathNode copied the owner tile's prior reachable set.
                // With four hosts, the first announcement only publishes nodes, the
                // second can give endpoint nodes their waypoint edge. GameTest runs its
                // sequence before the BlockEntity phase of the matching tick, so retain
                // one more source-shaped 20-tick announcement for the dock to observe
                // that converged three-leg snapshot and embark the drone.
                // GameTest sequences execute before that tick's block-entity phase.
                // Wait through the following 20-tick dock cadence as well, so this
                // assertion observes the source-backed dispatch rather than the
                // already-converged route one tick before the dock consumes a drone.
                .thenIdle(99)
                .thenExecute(() -> {
                    for (var pos : fixturePositions)
                        require(helper, level.shouldTickBlocksAt(new net.minecraft.world.level.ChunkPos(pos).toLong()),
                                "request-network fixture has an actual block-ticking ticket: " + pos);
                    require(helper, hasFixtureHosts(level, dockPos, providerPos, requesterPos, waypointPos),
                            "request-network fixture host was cleared before its third announcement; "
                                    + dispatchDiagnostics(level, dockPos, providerPos, requesterPos, waypointPos));
                    require(helper, hasFixtureNodes(level, dockPos, providerPos, requesterPos, waypointPos),
                            "request-network fixture hosts propagated all three legacy 20-tick cadences; "
                                    + dispatchDiagnostics(level, dockPos, providerPos, requesterPos, waypointPos));
                })
                // The final peer may publish after the dock in a block-entity phase.
                // A complete route snapshot therefore becomes dispatchable on the next
                // 20-tick dock announcement. Observe that actual source tick, rather
                // than assuming the fixed warm-up ended after the dock's own phase.
                .thenWaitUntil(() -> {
                    require(helper, hasFixtureHosts(level, dockPos, providerPos, requesterPos, waypointPos),
                            "request-network fixture host was cleared before dock dispatch; "
                                    + dispatchDiagnostics(level, dockPos, providerPos, requesterPos, waypointPos));
                    // The hosts intentionally sit above the template's ground-level
                    // barrier, so query the actual fixture volume instead of the
                    // template's y=0..16 cell.
                    net.minecraft.world.phys.AABB fixtureBounds = new net.minecraft.world.phys.AABB(
                            dockPos.offset(-2, -2, -2), requesterPos.offset(2, 8, 8));
                    require(helper, dock.items().getStackInSlot(0).isEmpty(),
                            "dock consumed its request drone only after discovering the route; "
                                    + dispatchDiagnostics(level, dockPos, providerPos, requesterPos, waypointPos));
                    require(helper, level.getEntitiesOfClass(RequestDroneEntity.class, fixtureBounds).stream()
                                    .anyMatch(entity -> !entity.isRemoved()),
                            "dock spawned a request drone for the discovered waypoint route; "
                                    + dispatchDiagnostics(level, dockPos, providerPos, requesterPos, waypointPos));
                })
                .thenWaitUntil(() -> {
                    require(helper, requester.items().getStackInSlot(9).getCount() == 12,
                            "dispatched drone delivered its full cargo to the requester");
                    require(helper, provider.items().getStackInSlot(0).isEmpty(), "provider handed off its cargo");
                    ItemStack returned = dock.items().getStackInSlot(0);
                    require(helper, returned.is(ModItems.DRONE.get())
                                    && DroneItem.typeOf(returned) == DroneItem.DroneType.REQUEST,
                            "dispatched drone completed the waypoint route and returned to dock");
                    require(helper, level.getEntitiesOfClass(RequestDroneEntity.class,
                            new net.minecraft.world.phys.AABB(dockPos.offset(-2, -2, -2),
                                    requesterPos.offset(2, 8, 8))).isEmpty(), "no dispatched drone remained in flight");
                })
                .thenExecute(() -> {
                    cleanup.run();
                })
                .thenSucceed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_logistics", batch = "dronePatrolWaypoint", timeoutTicks = 160)
    public static void expressPatrolTransfersAllSlotsThroughWaypoint(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos sourcePos = helper.absolutePos(new BlockPos(2, 2, 2));
        BlockPos waypointPos = helper.absolutePos(new BlockPos(6, 2, 2));
        BlockPos sinkPos = helper.absolutePos(new BlockPos(11, 2, 2));
        level.setBlock(sourcePos, ModBlocks.DRONE_CRATE.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(sinkPos, ModBlocks.DRONE_CRATE.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(waypointPos.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(waypointPos, ModBlocks.DRONE_WAYPOINT.get().defaultBlockState(), Block.UPDATE_ALL);
        var source = (DroneCrateBlockEntity) level.getBlockEntity(sourcePos);
        var sink = (DroneCrateBlockEntity) level.getBlockEntity(sinkPos);
        var waypoint = (com.hbm.ntm.blockentity.DroneWaypointBlockEntity) level.getBlockEntity(waypointPos);
        source.handleLegacyButton(null, 0, DroneCrateBlockEntity.CONTROL_TOGGLE_MODE);
        source.setNextDroneTarget(waypoint.dronePoint());
        waypoint.setNextDroneTarget(sink.dronePoint());
        sink.setNextDroneTarget(source.dronePoint());
        for (int slot = 0; slot < 18; slot++) source.items().setStackInSlot(slot, new ItemStack(Items.IRON_INGOT, slot + 1));
        DeliveryDroneEntity drone = new DeliveryDroneEntity(ModEntityTypes.DELIVERY_DRONE.get(), level);
        drone.setExpress(true);
        drone.moveTo(atDronePoint(source.dronePoint()));
        level.addFreshEntity(drone);
        helper.startSequence().thenWaitUntil(() -> {
            for (int slot = 0; slot < 18; slot++) {
                require(helper, sink.items().getStackInSlot(slot).getCount() == slot + 1, "waypoint route delivered cargo slot " + slot);
                require(helper, source.items().getStackInSlot(slot).isEmpty() && drone.getCargo(slot).isEmpty(), "cargo was transferred exactly once");
            }
            require(helper, drone.appearance() == 0, "all-slot unload cleared the payload appearance");
        }).thenSucceed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "droneFluidRoute", timeoutTicks = 230)
    public static void droneCrateNaturalDuctFlightAndUnloadingConserveFluid(GameTestHelper helper) {
        var level = helper.getLevel();
        var a = helper.absolutePos(new BlockPos(4, 4, 8));
        var b = a.east(8);
        for (var p : java.util.List.of(a, b)) {
            level.setBlock(p, ModBlocks.DRONE_CRATE.get().defaultBlockState(), Block.UPDATE_ALL);
            var crate = (DroneCrateBlockEntity) level.getBlockEntity(p);
            var card = new ItemStack(ModItems.FLUID_IDENTIFIER_MULTI.get());
            FluidIdentifierItem.setType(card, HbmFluids.WATER, true);
            crate.items().setStackInSlot(DroneCrateBlockEntity.FLUID_IDENTIFIER_SLOT, card);
            level.setBlock(p.north(), ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState(), Block.UPDATE_ALL);
            ((FluidPipeBlockEntity) level.getBlockEntity(p.north())).setFluidType(HbmFluids.WATER);
            level.setBlock(p.north(2), ModBlocks.BARREL_STEEL.get().defaultBlockState(), Block.UPDATE_ALL);
            ((FluidTankBlockEntity) level.getBlockEntity(p.north(2))).setIdentifiedType(HbmFluids.WATER);
        }
        var source = (FluidTankBlockEntity) level.getBlockEntity(a.north(2));
        var sink = (FluidTankBlockEntity) level.getBlockEntity(b.north(2));
        source.setMode(FluidTankBlockEntity.MODE_OUTPUT);
        sink.setMode(FluidTankBlockEntity.MODE_INPUT);
        var loading = (DroneCrateBlockEntity) level.getBlockEntity(a);
        var unloading = (DroneCrateBlockEntity) level.getBlockEntity(b);
        loading.handleLegacyButton(null, 0, DroneCrateBlockEntity.CONTROL_TOGGLE_TYPE);
        loading.handleLegacyButton(null, 0, DroneCrateBlockEntity.CONTROL_TOGGLE_MODE);
        unloading.handleLegacyButton(null, 0, DroneCrateBlockEntity.CONTROL_TOGGLE_TYPE);
        loading.setNextDroneTarget(unloading.dronePoint());
        unloading.setNextDroneTarget(loading.dronePoint());
        int shipment = 731;
        source.getTank().setFill(shipment);
        var drone = new DeliveryDroneEntity(ModEntityTypes.DELIVERY_DRONE.get(), level);
        drone.setExpress(true);
        drone.moveTo(atDronePoint(loading.dronePoint()));
        // No manual network or machine ticks. The two isolated circuits are bridged only by this drone.
        helper.startSequence().thenWaitUntil(() -> {
            require(helper, !loading.itemType() && loading.tank().getFill() == shipment && source.getTank().getFill() == 0,
                    "the fluid loading crate fills through its own duct before the drone departs");
            require(helper, unloading.tank().getFill() == 0 && sink.getTank().getFill() == 0
                            && loading.getFluidNet() != null && unloading.getFluidNet() != null
                            && loading.getFluidNet() != unloading.getFluidNet()
                            && loading.getFluidNet().isSubscribed(loading) && unloading.getFluidNet().isProvider(unloading),
                    "separate sending and receiving networks include the initially empty provider");
        }).thenExecute(() -> {
            require(helper, level.addFreshEntity(drone), "spawn the actual delivery drone");
        }).thenWaitUntil(() -> {
            require(helper, drone.appearance() == 2 && drone.fluid().getAmount() == shipment
                            && loading.tank().isEmpty() && unloading.tank().isEmpty() && sink.getTank().isEmpty(),
                    "a single full load leaves the sending crate");
        }).thenWaitUntil(() -> {
            require(helper, sink.getTank().getFill() == shipment && unloading.tank().isEmpty() && drone.fluid().isEmpty()
                            && drone.appearance() == 0, "the receiving crate feeds the remote barrel through its duct");
        }).thenIdle(25).thenExecute(() -> {
            require(helper, source.getTank().isEmpty() && loading.tank().isEmpty() && drone.fluid().isEmpty()
                            && unloading.tank().isEmpty() && sink.getTank().getFill() == shipment,
                    "no additional transfer or retry can duplicate the liquid");
            drone.discard();
            for (var pos : java.util.List.of(a, b)) {
                ((DroneCrateBlockEntity) level.getBlockEntity(pos)).items()
                        .setStackInSlot(DroneCrateBlockEntity.FLUID_IDENTIFIER_SLOT, ItemStack.EMPTY);
                for (int i = 0; i <= 2; i++) level.removeBlock(pos.north(i), false);
            }
        }).thenSucceed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_logistics", batch = "droneFluid")
    public static void patrolFluidTransferKeepsOverflowOnDrone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos sourcePos = helper.absolutePos(new BlockPos(2, 2, 2));
        BlockPos sinkPos = helper.absolutePos(new BlockPos(8, 2, 2));
        level.setBlock(sourcePos, ModBlocks.DRONE_CRATE.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(sinkPos, ModBlocks.DRONE_CRATE.get().defaultBlockState(), Block.UPDATE_ALL);
        var source = (DroneCrateBlockEntity) level.getBlockEntity(sourcePos);
        var sink = (DroneCrateBlockEntity) level.getBlockEntity(sinkPos);
        source.handleLegacyButton(null, 0, DroneCrateBlockEntity.CONTROL_TOGGLE_TYPE);
        source.handleLegacyButton(null, 0, DroneCrateBlockEntity.CONTROL_TOGGLE_MODE);
        sink.handleLegacyButton(null, 0, DroneCrateBlockEntity.CONTROL_TOGGLE_TYPE);
        source.tank().setTankType(com.hbm.ntm.fluid.HbmFluids.WATER);
        sink.tank().setTankType(com.hbm.ntm.fluid.HbmFluids.WATER);
        source.tank().setFill(64_000);
        sink.tank().setFill(60_000);
        source.setNextDroneTarget(sink.dronePoint());
        sink.setNextDroneTarget(source.dronePoint());
        DeliveryDroneEntity drone = new DeliveryDroneEntity(ModEntityTypes.DELIVERY_DRONE.get(), level);
        drone.moveTo(atDronePoint(source.dronePoint()));
        level.addFreshEntity(drone);
        helper.startSequence().thenWaitUntil(() -> {
            require(helper, source.tank().getFill() == 0 && sink.tank().getFill() == 64_000,
                    "fluid sender emptied and receiver accepted only its remaining capacity");
            require(helper, drone.appearance() == 2 && drone.fluid().getAmount() == 60_000,
                    "partial barrel unload preserved all overflow on the drone");
        }).thenSucceed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_logistics", batch = "droneVariants", timeoutTicks = 150)
    public static void requestDronePreservesVariantCargoAcrossReload(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos providerPos = helper.absolutePos(new BlockPos(2, 2, 8));
        BlockPos requesterPos = helper.absolutePos(new BlockPos(7, 2, 8));
        BlockPos dockPos = helper.absolutePos(new BlockPos(12, 2, 8));
        level.setBlock(providerPos, ModBlocks.DRONE_CRATE_PROVIDER.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(requesterPos, ModBlocks.DRONE_CRATE_REQUESTER.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(dockPos, ModBlocks.DRONE_DOCK.get().defaultBlockState(), Block.UPDATE_ALL);
        var provider = (DroneLogisticsBlockEntity) level.getBlockEntity(providerPos);
        var requester = (DroneLogisticsBlockEntity) level.getBlockEntity(requesterPos);
        var dock = (DroneLogisticsBlockEntity) level.getBlockEntity(dockPos);
        ItemStack patrol = DroneItem.withType(new ItemStack(ModItems.DRONE.get(), 3), DroneItem.DroneType.PATROL);
        ItemStack express = DroneItem.withType(new ItemStack(ModItems.DRONE.get(), 12), DroneItem.DroneType.PATROL_EXPRESS);
        provider.items().setStackInSlot(0, patrol.copy());
        provider.items().setStackInSlot(1, express.copy());
        requester.items().setStackInSlot(9, patrol.copy());
        DroneFilter filter = new DroneFilter(express, null);
        require(helper, DroneFilter.EXACT.equals(filter.mode()) && !filter.matches(patrol) && filter.matches(express),
                "drone filters distinguish the five legacy metadata variants by default");
        RequestDroneEntity initial = new RequestDroneEntity(ModEntityTypes.REQUEST_DRONE.get(), level);
        initial.moveTo(atDronePoint(providerPos.above(2)));
        initial.addPickup(filter);
        initial.addPosition(requesterPos.above());
        initial.addUnload();
        initial.addPosition(dockPos.above());
        initial.addDock();
        // Run the normal first program action, then serialize cargo and the remaining route.
        initial.tick();
        net.minecraft.nbt.CompoundTag saved = initial.saveWithoutId(new net.minecraft.nbt.CompoundTag());
        RequestDroneEntity restored = new RequestDroneEntity(ModEntityTypes.REQUEST_DRONE.get(), level);
        restored.load(saved);
        level.addFreshEntity(restored);
        helper.startSequence().thenWaitUntil(() -> {
            require(helper, restored.isRemoved() && dock.items().getStackInSlot(0).is(ModItems.DRONE.get()), "reloaded drone completed delivery and dock return");
            require(helper, provider.items().getStackInSlot(0).getCount() == 3 && provider.items().getStackInSlot(1).isEmpty(), "only requested express cargo was picked up");
            require(helper, requester.items().getStackInSlot(9).getCount() == 3, "unload did not merge express cargo into patrol stock");
            ItemStack received = requester.items().getStackInSlot(10);
            require(helper, received.getCount() == 12 && DroneItem.typeOf(received) == DroneItem.DroneType.PATROL_EXPRESS,
                    "cargo variant and count survived entity NBT reload and unloading");
        }).thenSucceed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "drone_logistics", batch = "droneDamage")
    public static void dronesIgnoreDamageAndReturnCargoOnceOnPlayerHit(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
        var zombie = new net.minecraft.world.entity.monster.Zombie(level);
        var arrow = new net.minecraft.world.entity.projectile.Arrow(level, player);
        var bounds = new net.minecraft.world.phys.AABB(helper.absolutePos(BlockPos.ZERO), helper.absolutePos(new BlockPos(16, 8, 16)));
        int initialItems = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, bounds).size();
        for (int variant = 0; variant < 5; variant++) {
            com.hbm.ntm.entity.item.DroneBaseEntity drone;
            if (variant == 4) {
                RequestDroneEntity request = new RequestDroneEntity(ModEntityTypes.REQUEST_DRONE.get(), level);
                net.minecraft.nbt.CompoundTag tag = request.saveWithoutId(new net.minecraft.nbt.CompoundTag());
                tag.put("held", new ItemStack(Items.IRON_INGOT, 7).save(new net.minecraft.nbt.CompoundTag()));
                request.load(tag);
                drone = request;
            } else {
                DeliveryDroneEntity delivery = new DeliveryDroneEntity(ModEntityTypes.DELIVERY_DRONE.get(), level);
                delivery.setExpress(variant >= 2);
                delivery.setChunkLoading(variant % 2 == 1);
                delivery.setCargo(0, new ItemStack(Items.IRON_INGOT, 7));
                drone = delivery;
            }
            drone.moveTo(atDronePoint(helper.absolutePos(new BlockPos(2 + variant * 2, 3, 2))));
            level.addFreshEntity(drone);
            for (var source : java.util.List.of(level.damageSources().generic(), level.damageSources().lava(),
                    level.damageSources().inWall(), level.damageSources().fall(), level.damageSources().mobAttack(zombie),
                    level.damageSources().arrow(arrow, player), level.damageSources().explosion(player, player))) {
                drone.hurt(source, 1000);
                require(helper, !drone.isRemoved(), "non-melee damage did not destroy variant " + variant);
            }
            drone.skipAttackInteraction(zombie);
            require(helper, !drone.isRemoved(), "mob interaction did not dismantle drone");
            player.attack(drone);
            require(helper, drone.isRemoved(), "direct player hit dismantled variant " + variant);
            player.attack(drone);
        }
        var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, bounds);
        require(helper, drops.size() == initialItems + 10, "each drone and cargo dropped exactly once");
        for (DroneItem.DroneType type : DroneItem.DroneType.values()) {
            require(helper, drops.stream().filter(drop -> drop.getItem().is(ModItems.DRONE.get())
                    && DroneItem.typeOf(drop.getItem()) == type).mapToInt(drop -> drop.getItem().getCount()).sum() == 1,
                    "datapack returned exactly one " + type.serializedName());
        }
        helper.succeed();
    }

    private static net.minecraft.world.phys.Vec3 atDronePoint(BlockPos point) {
        return new net.minecraft.world.phys.Vec3(point.getX() + 0.5D, point.getY(), point.getZ() + 0.5D);
    }

    /** Generated terrain must not become an unintentional obstruction for legacy bidirectional LOS. */
    private static void clearDispatchFixtureAir(ServerLevel level, BlockPos fixtureBase) {
        for (BlockPos pos : BlockPos.betweenClosed(fixtureBase.offset(-2, -2, -2), fixtureBase.offset(16, 12, 10))) {
            level.removeBlock(pos, false);
        }
    }

    /** Keeps failures inside Forge's GameTest reporting path rather than crashing the server tick loop. */
    private static void require(GameTestHelper helper, boolean condition, String message) {
        if (!condition) helper.fail(message);
    }

    private static void assertEmpty(ItemStack stack, String message) {
        assertTrue(stack.isEmpty(), message);
    }

    /** Failure-only snapshot for the source-backed dock announcement and three-leg BFS state. */
    private static String dispatchDiagnostics(ServerLevel level, BlockPos dockPos, BlockPos providerPos,
            BlockPos requesterPos, BlockPos waypointPos) {
        var network = com.hbm.ntm.drone.DroneLogisticsNetwork.forLevel(level);
        var dock = network.node(dockPos.above());
        var provider = network.node(providerPos.above());
        var requester = network.node(requesterPos.above());
        java.util.Set<Long> snapshot = new java.util.HashSet<>();
        for (var node : network.localNodes(dockPos, 5)) snapshot.add(node.pos().asLong());
        String paths = dock == null || provider == null || requester == null ? "unavailable"
                : "dockToOffer=" + network.findPath(dock, provider, snapshot)
                + ", offerToRequest=" + network.findPath(provider, requester, snapshot)
                + ", requestToDock=" + network.findPath(requester, dock, snapshot);
        return "gameTime=" + level.getGameTime() + " nodes={dock=" + describeNode(network.node(dockPos.above()))
                + ", provider=" + describeNode(network.node(providerPos.above()))
                + ", requester=" + describeNode(network.node(requesterPos.above()))
                + ", waypoint=" + describeNode(network.node(waypointPos.above(5))) + "} hosts={dock="
                + describeHost(level, dockPos) + ", provider=" + describeHost(level, providerPos)
                + ", requester=" + describeHost(level, requesterPos) + ", waypoint="
                + describeHost(level, waypointPos) + "} dockStack=" + dockStack(dockPos, level) + " paths={" + paths + "}";
    }

    private static String dockStack(BlockPos dockPos, ServerLevel level) {
        if (level.getBlockEntity(dockPos) instanceof DroneLogisticsBlockEntity dock) {
            ItemStack stack = dock.items().getStackInSlot(0);
            return stack + "/" + DroneItem.typeOf(stack);
        }
        return "missing";
    }

    private static boolean hasFixtureNodes(ServerLevel level, BlockPos dockPos, BlockPos providerPos,
            BlockPos requesterPos, BlockPos waypointPos) {
        var network = com.hbm.ntm.drone.DroneLogisticsNetwork.forLevel(level);
        return network.node(dockPos.above()) != null
                && network.node(providerPos.above()) != null
                && network.node(requesterPos.above()) != null
                && network.node(waypointPos.above(5)) != null;
    }

    private static boolean hasFixtureHosts(ServerLevel level, BlockPos dockPos, BlockPos providerPos,
            BlockPos requesterPos, BlockPos waypointPos) {
        return level.getBlockEntity(dockPos) instanceof DroneLogisticsBlockEntity dock
                && dock.kind() == DroneLogisticsBlockEntity.Kind.DOCK
                && level.getBlockEntity(providerPos) instanceof DroneLogisticsBlockEntity provider
                && provider.kind() == DroneLogisticsBlockEntity.Kind.PROVIDER
                && level.getBlockEntity(requesterPos) instanceof DroneLogisticsBlockEntity requester
                && requester.kind() == DroneLogisticsBlockEntity.Kind.REQUESTER
                && level.getBlockEntity(waypointPos) instanceof com.hbm.ntm.blockentity.DroneRequestWaypointBlockEntity;
    }

    private static String describeNode(com.hbm.ntm.drone.DroneLogisticsNetwork.Node node) {
        return node == null ? "missing" : node.kind() + " active=" + node.active()
                + " offers=" + node.offer().size() + " requests=" + node.request().size()
                + " reachable=" + node.reachable();
    }

    private static String describeHost(ServerLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        var blockEntity = level.getBlockEntity(pos);
        return state.getBlock() + "/" + (blockEntity == null ? "missing" : blockEntity.getClass().getSimpleName())
                + " loaded=" + level.hasChunkAt(pos);
    }

    private static void assertTrue(boolean value, String message) {
        if (!value) {
            throw new AssertionError(message);
        }
    }
}
