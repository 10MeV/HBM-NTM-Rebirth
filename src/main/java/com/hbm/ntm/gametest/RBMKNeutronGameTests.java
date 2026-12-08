package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.RBMKColumnBlock;
import com.hbm.ntm.blockentity.RBMKColumnBlockEntity;
import com.hbm.ntm.neutron.NeutronNodeWorld;
import com.hbm.ntm.neutron.RBMKFluxReceiver;
import com.hbm.ntm.neutron.RBMKNeutronHandler;
import com.hbm.ntm.neutron.RBMKStructureDimensions;
import com.hbm.ntm.registry.ModBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.RegistryObject;

/** Regression coverage for source-backed RBMK neutron-stream interactions. */
@PrefixGameTestTemplate(false)
public final class RBMKNeutronGameTests {
    private static final double TEST_FLUX = 100.0D;
    private static final double TEST_CONTROL_LEVEL = 0.25D;

    private RBMKNeutronGameTests() {
    }

    public static void register(RegisterGameTestsEvent event) {
        event.register(RBMKNeutronGameTests.class);
        event.register(RBMKFluidGameTests.class);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkShielding")
    public static void shieldingSegmentsUseOpacityAndLinearHeightLeakage(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var previous = RBMKNeutronHandler.settings(); double[] leaked = {0D};
        NeutronNodeWorld.unloadLevel(level);
        try {
            RBMKNeutronHandler.setSettings(new com.hbm.ntm.neutron.RBMKNeutronSettings(previous.moderatorEfficiency(), previous.reflectorEfficiency(),
                    previous.absorberEfficiency(), previous.absorberHeatConversion(), previous.columnHeight(), previous.fluxRange(),
                    previous.reasimRange(), (world, where, amount) -> leaked[0] += amount));
            var root = helper.absolutePos(new BlockPos(1, 4, 1)); clearStreamCorridor(level, root);
            var origin = placeColumn(level, root, ModBlocks.RBMK_BLANK); var world = NeutronNodeWorld.getOrAddWorld(level);
            var node = RBMKNeutronHandler.makeNode(world, origin); world.addNode(node);
            var stream = new RBMKNeutronHandler.RBMKNeutronStream(node, new Vec3(1D, 0D, 0D), 100D, 1D);
            var sample = root.east(2); int height = previous.columnHeight();
            for (var material : List.of(ModBlocks.legacyBlock("block_lead").get().defaultBlockState(),
                    ModBlocks.legacyBlock("block_steel").get().defaultBlockState(), ModBlocks.GLASS_LEAD.get().defaultBlockState(), Blocks.WATER.defaultBlockState())) {
                for (int h = 0; h < height; h++) level.setBlock(sample.above(h), material, Block.UPDATE_NONE);
                int expected = material.is(ModBlocks.GLASS_LEAD.get()) || material.is(Blocks.WATER) ? 0 : height;
                assertTrue(stream.getHits(level, sample) == expected, "source RBMK barrier uses opacity, not a lead-material bonus: " + material);
            }
            var leak = stream.getClass().getDeclaredMethod("leakFromFlux", net.minecraft.world.level.Level.class, BlockPos.class, int.class); leak.setAccessible(true);
            for (int hits = 0; hits <= height; hits++) {
                for (int h = 0; h < height; h++) level.setBlock(sample.above(h), h < hits ? ModBlocks.legacyBlock("block_lead").get().defaultBlockState() : Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
                int actual = stream.getHits(level, sample); assertTrue(actual == hits, "each opaque vertical segment contributes exactly one hit");
                leaked[0] = 0D; leak.invoke(stream, level, sample, actual);
                float expected = (float) (5D * (1D - (double) hits / height));
                assertEquals(expected, leaked[0], "partial shielding linearly reduces source leakage by covered height");
            }
        } finally { RBMKNeutronHandler.setSettings(previous); NeutronNodeWorld.unloadLevel(level); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkPerformance")
    public static void cachedColumnLayoutStillRejectsChangedOrMissingDummy(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(0, 5, 0));
        RBMKColumnBlockEntity column = placeColumn(level, pos, ModBlocks.RBMK_CONTROL);
        RBMKColumnBlock block = (RBMKColumnBlock) column.getBlockState().getBlock();
        var layout = block.getMultiblockLayout(column.getBlockState(), level, pos);
        assertTrue(layout == block.getMultiblockLayout(column.getBlockState(), level, pos),
                "immutable column layout is reused");
        assertTrue(layout.checkOffsets() == layout.checkOffsets(), "immutable check union is reused");
        assertTrue(column.hasOperationalLayout(), "complete cached layout must operate");
        BlockPos top = pos.above(RBMKStructureDimensions.columnHeightAboveCore());
        var dummy = (com.hbm.ntm.blockentity.MultiblockDummyBlockEntity) level.getBlockEntity(top);
        dummy.configure(pos, com.hbm.ntm.multiblock.LegacyProxyMode.passive().withFluid(true), true);
        assertTrue(!column.hasOperationalLayout(), "cached descriptor must reject wrong live proxy mode");
        assertTrue(com.hbm.ntm.multiblock.MultiblockHelper.ensureOperationalCoreLayoutComplete(level, pos),
                "normal repair must reconfigure a mismatched live proxy");
        assertTrue(column.hasOperationalLayout(), "reconfigured proxy must work immediately");
        level.removeBlockEntity(top);
        assertTrue(!column.hasOperationalLayout(), "cached descriptor must reject missing live dummy BE");
        var restored = new com.hbm.ntm.blockentity.MultiblockDummyBlockEntity(top, level.getBlockState(top));
        level.setBlockEntity(restored);
        restored.configure(pos, layout.proxyMode(top.subtract(pos)), true);
        assertTrue(column.hasOperationalLayout(), "reloaded dummy must be checked live rather than cached invalid");
        assertTrue(column.getReceivingTanks().isEmpty() && column.getSendingTanks().isEmpty(),
                "legacy control column has no fluid tank ports");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkPerformance")
    public static void cachedDialsObserveSameTickGameRuleChanges(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        var field = com.hbm.ntm.neutron.RBMKDialRuntime.class.getDeclaredField("RULES");
        field.setAccessible(true);
        @SuppressWarnings("unchecked")
        var keys = (java.util.Map<com.hbm.ntm.neutron.RBMKDialPlanner.DialKey,
                net.minecraft.world.level.GameRules.Key<?>>) field.get(null);
        @SuppressWarnings("unchecked")
        var speedKey = (net.minecraft.world.level.GameRules.Key<net.minecraft.world.level.GameRules.IntegerValue>)
                keys.get(com.hbm.ntm.neutron.RBMKDialPlanner.DialKey.CONTROL_SPEED_MOD);
        @SuppressWarnings("unchecked")
        var boolKey = (net.minecraft.world.level.GameRules.Key<net.minecraft.world.level.GameRules.BooleanValue>)
                keys.get(com.hbm.ntm.neutron.RBMKDialPlanner.DialKey.REASIM_BOILERS);
        int originalSpeed = level.getGameRules().getInt(speedKey);
        boolean originalBoilers = level.getGameRules().getBoolean(boolKey);
        try {
            var first = com.hbm.ntm.neutron.RBMKDialRuntime.settings(level);
            assertTrue(first == com.hbm.ntm.neutron.RBMKDialRuntime.settings(level),
                    "unchanged raw rules reuse parsed dials");
            level.getGameRules().getRule(speedKey).set(2_000_000, level.getServer());
            level.getGameRules().getRule(boolKey).set(!originalBoilers, level.getServer());
            var changed = com.hbm.ntm.neutron.RBMKDialRuntime.settings(level);
            assertEquals(2.0D, changed.toRuntimeSettings().controlSpeedModifier(),
                    "scaled numeric gamerule change is visible in the same tick");
            assertTrue(changed.toRuntimeSettings().reasimBoilers() != originalBoilers,
                    "boolean gamerule change is visible in the same tick");
            assertTrue(changed == com.hbm.ntm.neutron.RBMKDialRuntime.settings(level),
                    "updated raw rules establish the new cache entry");
        } finally {
            level.getGameRules().getRule(speedKey).set(originalSpeed, level.getServer());
            level.getGameRules().getRule(boolKey).set(originalBoilers, level.getServer());
        }
        assertEquals(Math.max(0.0D, originalSpeed / 1_000_000.0D),
                com.hbm.ntm.neutron.RBMKDialRuntime.settings(level).toRuntimeSettings().controlSpeedModifier(),
                "restoring gamerule invalidates cached numeric settings immediately");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkLidRadiation")
    public static void cachedNeutronNodesFollowStandardAndGlassLidState(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var previous = RBMKNeutronHandler.settings();
        double[] leaked = {0.0D};
        NeutronNodeWorld.unloadLevel(level);
        try {
            RBMKNeutronHandler.setSettings(new com.hbm.ntm.neutron.RBMKNeutronSettings(
                    previous.moderatorEfficiency(), previous.reflectorEfficiency(), 1.0D,
                    previous.absorberHeatConversion(), previous.columnHeight(), previous.fluxRange(),
                    previous.reasimRange(), (world, pos, radiation) -> leaked[0] += radiation));
            BlockPos originPos = helper.absolutePos(new BlockPos(0, 5, 0));
            clearStreamCorridor(level, originPos);
            RBMKColumnBlockEntity origin = placeColumn(level, originPos, ModBlocks.RBMK_BLANK);
            BlockPos targetPos = originPos.east();
            RBMKColumnBlockEntity target = placeColumn(level, targetPos, ModBlocks.RBMK_ABSORBER);
            var world = NeutronNodeWorld.getOrAddWorld(level);
            var originNode = RBMKNeutronHandler.makeNode(world, origin);
            world.addNode(originNode);
            var targetNode = RBMKNeutronHandler.makeNode(world, target);
            world.addNode(targetNode);
            runLidStream(level, world, originNode);
            assertEquals(TEST_FLUX * 0.05D, leaked[0], "uncovered absorbing column leaks once before absorption");
            for (var lid : List.of(RBMKColumnBlock.LidType.STANDARD, RBMKColumnBlock.LidType.GLASS)) {
                level.setBlock(targetPos, target.getBlockState().setValue(RBMKColumnBlock.LID, lid),
                        Block.UPDATE_ALL);
                assertTrue(target.hasRBMKLid(), "core state has installed " + lid);
                leaked[0] = 0.0D;
                runLidStream(level, world, originNode);
                assertEquals(0.0D, leaked[0], "cached stream node must respect installed " + lid);
                level.setBlock(targetPos, target.getBlockState().setValue(RBMKColumnBlock.LID,
                        RBMKColumnBlock.LidType.NONE), Block.UPDATE_ALL);
                leaked[0] = 0.0D;
                runLidStream(level, world, originNode);
                assertEquals(TEST_FLUX * 0.05D, leaked[0], "removing " + lid + " restores leakage immediately");
            }
            // A newly loaded core at the same position must never inherit the old tile's lid snapshot.
            level.setBlock(targetPos, target.getBlockState().setValue(RBMKColumnBlock.LID,
                    RBMKColumnBlock.LidType.GLASS), Block.UPDATE_ALL);
            var replacement = RBMKColumnBlockEntity.create(targetPos, level.getBlockState(targetPos));
            level.removeBlockEntity(targetPos);
            level.setBlockEntity(replacement);
            var refreshed = RBMKNeutronHandler.makeNode(world, replacement);
            assertTrue(refreshed.getBlockEntity() == replacement && refreshed.hasLid(),
                    "node reuse must follow the current loaded core and its glass lid");
        } finally {
            RBMKNeutronHandler.setSettings(previous);
            NeutronNodeWorld.unloadLevel(level);
        }
        helper.succeed();
    }

    private static void runLidStream(ServerLevel level, NeutronNodeWorld.StreamWorld world,
            RBMKNeutronHandler.RBMKNeutronNode origin) {
        new RBMKNeutronHandler.RBMKNeutronStream(origin, new Vec3(1.0D, 0.0D, 0.0D), TEST_FLUX, 1.0D)
                .runStreamInteraction(level, world);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkLidRadiation")
    public static void topDummyLidsStopFuelColumnLeakWithoutStoppingEscapedFlux(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var previous = RBMKNeutronHandler.settings();
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
        ItemStack originalHeld = player.getMainHandItem().copy();
        double[] leaked = {0.0D};
        NeutronNodeWorld.unloadLevel(level);
        try {
            RBMKNeutronHandler.setSettings(new com.hbm.ntm.neutron.RBMKNeutronSettings(
                    previous.moderatorEfficiency(), previous.reflectorEfficiency(), previous.absorberEfficiency(),
                    previous.absorberHeatConversion(), previous.columnHeight(), previous.fluxRange(),
                    previous.reasimRange(), (world, pos, radiation) -> leaked[0] += radiation));
            BlockPos pos = helper.absolutePos(new BlockPos(0, 5, 0));
            clearStreamCorridor(level, pos);
            var column = placeColumn(level, pos, ModBlocks.RBMK_ROD);
            var fuel = new ItemStack(com.hbm.ntm.registry.ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get());
            var tag = new net.minecraft.nbt.CompoundTag();
            tag.put("rod", fuel.save(new net.minecraft.nbt.CompoundTag()));
            tag.putBoolean("hasRod", true);
            tag.putDouble("heat", 20.0D);
            column.load(tag);
            var world = NeutronNodeWorld.getOrAddWorld(level);
            var node = RBMKNeutronHandler.makeNode(world, column);
            world.addNode(node);
            var block = (RBMKColumnBlock) column.getBlockState().getBlock();
            BlockPos top = pos.above(RBMKStructureDimensions.columnHeightAboveCore());
            for (var lid : List.of(RBMKColumnBlock.LidType.STANDARD, RBMKColumnBlock.LidType.GLASS)) {
                column.receiveFlux(new RBMKNeutronHandler.RBMKNeutronStream(node, new Vec3(1, 0, 0),
                        TEST_FLUX, 1.0D));
                leaked[0] = 0.0D;
                RBMKColumnBlockEntity.serverTick(level, pos, column.getBlockState(), column);
                assertEquals(TEST_FLUX * 0.05D, leaked[0], "uncovered fuel tick uses legacy 5% leak");
                world.removeAllStreams();
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(
                        lid == RBMKColumnBlock.LidType.GLASS ? com.hbm.ntm.registry.ModItems.RBMK_LID_GLASS.get()
                                : com.hbm.ntm.registry.ModItems.RBMK_LID.get()));
                var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(top),
                        net.minecraft.core.Direction.UP, top, false);
                assertTrue(level.getBlockState(top).use(level, player,
                        net.minecraft.world.InteractionHand.MAIN_HAND, hit).consumesAction(),
                        "install " + lid + " through the real top dummy interaction");
                assertTrue(column.hasRBMKLid() && node.hasLid(), "installed lid updates core and cached node");
                column.receiveFlux(new RBMKNeutronHandler.RBMKNeutronStream(node, new Vec3(1, 0, 0),
                        TEST_FLUX, 1.0D));
                leaked[0] = 0.0D;
                RBMKColumnBlockEntity.serverTick(level, pos, column.getBlockState(), column);
                assertEquals(0.0D, leaked[0], "covered fuel tick stops local leakage for " + lid);
                world.removeAllStreams();
                runLidStream(level, world, node);
                assertTrue(leaked[0] > 0.0D, "lid must not mute unshielded horizontal escaped flux");
                assertTrue(block.onToolUse(level, player, top, net.minecraft.core.Direction.UP,
                        Vec3.atCenterOf(top), com.hbm.ntm.api.block.Toolable.ToolType.SCREWDRIVER),
                        "remove " + lid + " through top tool forwarding");
                assertTrue(!column.hasRBMKLid() && !node.hasLid(), "removal restores open core and cached node");
            }
        } finally {
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, originalHeld);
            RBMKNeutronHandler.setSettings(previous);
            NeutronNodeWorld.unloadLevel(level);
        }
        helper.succeed();
    }

    /** Legacy control tiles were not flux receivers; type wins over the shared modern interface. */
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkNeutron")
    public static void everyControlColumnAttenuatesFluxDespiteSharedReceiverInterface(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NeutronNodeWorld.unloadLevel(level);
        List<RegistryObject<Block>> controlBlocks = List.of(
                ModBlocks.RBMK_CONTROL,
                ModBlocks.RBMK_CONTROL_MOD,
                ModBlocks.RBMK_CONTROL_AUTO,
                ModBlocks.RBMK_CONTROL_REASIM,
                ModBlocks.RBMK_CONTROL_REASIM_AUTO);

        for (int index = 0; index < controlBlocks.size(); index++) {
            BlockPos originPos = helper.absolutePos(new BlockPos(2, 2, 2 + index * 2));
            BlockPos controlPos = originPos.east();
            clearStreamCorridor(level, originPos);
            RBMKColumnBlockEntity origin = placeColumn(level, originPos, ModBlocks.RBMK_BLANK);
            RBMKColumnBlockEntity control = placeColumn(level, controlPos, controlBlocks.get(index));
            control.controlState().setLevel(TEST_CONTROL_LEVEL);

            assertTrue(control instanceof RBMKFluxReceiver,
                    "fixture must retain the shared modern flux-receiver interface overlap");
            assertTrue(control.controlLevel() == TEST_CONTROL_LEVEL,
                    "control layout and level must be operational before the stream test");

            NeutronNodeWorld.StreamWorld streamWorld = NeutronNodeWorld.getOrAddWorld(level);
            RBMKNeutronHandler.RBMKNeutronNode originNode = RBMKNeutronHandler.makeNode(streamWorld, origin);
            streamWorld.addNode(originNode);
            RBMKNeutronHandler.RBMKNeutronStream stream = new RBMKNeutronHandler.RBMKNeutronStream(
                    originNode, new Vec3(1.0D, 0.0D, 0.0D), TEST_FLUX, 1.0D);

            stream.runStreamInteraction(level, streamWorld);
            assertEquals(TEST_FLUX * TEST_CONTROL_LEVEL, stream.getFluxQuantity(),
                    "control column " + control.kind() + " must apply its legacy extraction multiplier");
        }

        NeutronNodeWorld.unloadLevel(level);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkNumerics")
    public static void nonFuelColumnsDoNotEvictActiveNeutronCache(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NeutronNodeWorld.unloadLevel(level);
        try {
            BlockPos pos = helper.absolutePos(new BlockPos(0, 5, 0));
            RBMKColumnBlockEntity rod = placeColumn(level, pos, ModBlocks.RBMK_ROD);
            assertTrue(rod.loadFuelRod(new ItemStack(com.hbm.ntm.registry.ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get())),
                    "load the source-backed fuel rod");
            var world = NeutronNodeWorld.getOrAddWorld(level);
            var source = RBMKNeutronHandler.makeNode(world, rod);
            world.addNode(source);
            rod.receiveFlux(new RBMKNeutronHandler.RBMKNeutronStream(source, new Vec3(1, 0, 0), 100, 1));
            RBMKColumnBlockEntity.serverTick(level, pos, rod.getBlockState(), rod);
            world.removeAllStreams();
            assertEquals(100, rod.lastFluxQuantity(), "source must be active before cleanup");
            for (var block : List.of(ModBlocks.RBMK_CONTROL, ModBlocks.RBMK_CONTROL_AUTO,
                    ModBlocks.RBMK_MODERATOR, ModBlocks.RBMK_REFLECTOR, ModBlocks.RBMK_ABSORBER,
                    ModBlocks.RBMK_BLANK, ModBlocks.RBMK_BOILER)) {
                RBMKColumnBlockEntity neighbor = placeColumn(level, pos.east(), block);
                var node = RBMKNeutronHandler.makeNode(world, neighbor);
                world.addNode(node);
                for (int cleanup = 0; cleanup < 3; cleanup++) {
                    world.cleanNodes();
                    assertTrue(world.getNode(pos) == source,
                            neighbor.kind() + " must not invalidate the active fuel node");
                    assertTrue(world.getNode(pos.east()) == node,
                            neighbor.kind() + " must retain its cache near active fuel");
                }
            }
            // An actually inactive ordinary rod still clears only its straight paths.
            rod.manualUnloadFuelRod();
            var diagonalColumn = placeColumn(level, pos.offset(1, 0, 1), ModBlocks.RBMK_BLANK);
            var diagonal = RBMKNeutronHandler.makeNode(world, diagonalColumn);
            world.addNode(diagonal);
            List<BlockPos> stale = source.collectStaleNodePositions(world);
            assertTrue(stale.contains(pos.east()), "inactive ordinary rod clears cardinal neighbors");
            assertTrue(!stale.contains(diagonal.getPos()), "ordinary rod must not use ReaSim disk invalidation");
        } finally {
            NeutronNodeWorld.unloadLevel(level);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkNumerics")
    public static void fuelHeatAndBinarySnapshotsFollowLegacyTickOrder(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(0, 5, 0));
        RBMKColumnBlockEntity rod = placeColumn(level, pos, ModBlocks.RBMK_ROD);
        var data = new net.minecraft.nbt.CompoundTag();
        data.putDouble(RBMKColumnBlockEntity.TAG_HEAT, 300);
        rod.load(data);
        var fuel = new ItemStack(com.hbm.ntm.registry.ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get());
        var item = (com.hbm.ntm.item.RBMKFuelRodItem) fuel.getItem();
        var state = item.getState(fuel);
        state.setCoreHeat(500);
        state.setHullHeat(500);
        item.setState(fuel, state);
        assertTrue(rod.loadFuelRod(fuel), "load heated test rod");
        rod.setCraneIndicator(10);
        // Hand-evaluated from 1.7.10: provision = (hull-column)/2 * .2;
        // diffusion = (core-hull)/2 * .02; then isolated passive cooling = 2.5.
        double[] columnTrace = {317.5, 331.27, 342.07187};
        double[] hullTrace = {480, 463.93, 450.98683};
        var sync = new com.hbm.ntm.network.HbmTileBinarySyncState();
        var receiver = RBMKColumnBlockEntity.create(pos, rod.getBlockState());
        double expectedCore = 500;
        double expectedHull = 500;
        double expectedColumn = 300;
        for (int tick = 0; tick < 120; tick++) {
            double transfer = Math.max(0, (expectedCore - expectedHull) / 2) * 0.02;
            expectedCore -= transfer;
            expectedHull += transfer;
            double provision = Math.max(0, (expectedHull - expectedColumn) / 2) * 0.2;
            expectedHull -= provision;
            expectedColumn = Math.max(20, expectedColumn + provision - 2.5);
            if (tick < columnTrace.length) {
                assertNear(columnTrace[tick], expectedColumn, "hand-evaluated source column trace");
                assertNear(hullTrace[tick], expectedHull, "hand-evaluated source hull trace");
            }
            RBMKColumnBlockEntity.serverTick(level, pos, rod.getBlockState(), rod);
            assertNear(expectedColumn, rod.heat(), "source column heat at tick " + tick);
            assertNear(expectedHull, item.getState(rod.rodMenuItems().getStackInSlot(0)).hullHeat(),
                    "source hull heat at tick " + tick);
            assertEquals(Math.max(0, 9 - tick), rod.craneIndicator(), "thermal callback must preserve crane countdown");
            var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            try {
                rod.serializeLegacyBufPacket(buffer);
                byte[] bytes = new byte[buffer.readableBytes()];
                buffer.getBytes(buffer.readerIndex(), bytes);
                assertTrue(sync.shouldSend(bytes, tick), "changed numerical snapshots send every tick");
                receiver.deserializeLegacyBufPacket(buffer);
                assertNear(expectedColumn, receiver.heat(), "binary snapshot carries current column heat");
                assertTrue(buffer.readableBytes() == 0, "fuel snapshot consumes the full packet");
                // Inspect the decoded state without requiring an operational
                // world layout on this unattached client-side packet receiver.
                var saved = receiver.saveWithoutMetadata();
                var syncedFuel = ItemStack.of(saved.getCompound(RBMKColumnBlockEntity.TAG_FUEL_ROD));
                assertTrue(syncedFuel.getItem() == item, "fuel identity must survive binary state sync");
                assertNear(expectedHull, item.getState(syncedFuel).hullHeat(),
                        "fuel hull values must update without reopening a menu or reloading the chunk");
                assertNear(expectedCore, item.getState(syncedFuel).coreHeat(), "synced fuel core heat at tick " + tick);
            } finally {
                buffer.release();
            }
        }
        NeutronNodeWorld.unloadLevel(level);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkNumerics")
    public static void fuelColumnCoolsBeforeCheckingMeltdown(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(0, 5, 0));
        RBMKColumnBlockEntity rod = placeColumn(level, pos, ModBlocks.RBMK_ROD);
        RBMKColumnBlockEntity neighbor = placeColumn(level, pos.east(), ModBlocks.RBMK_BLANK);
        var data = new net.minecraft.nbt.CompoundTag();
        data.putDouble(RBMKColumnBlockEntity.TAG_HEAT, 1499);
        rod.load(data);
        var fuel = new ItemStack(com.hbm.ntm.registry.ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get());
        var item = (com.hbm.ntm.item.RBMKFuelRodItem) fuel.getItem();
        var state = item.getState(fuel);
        state.setCoreHeat(2000);
        state.setHullHeat(2000);
        item.setState(fuel, state);
        assertTrue(rod.loadFuelRod(fuel), "load boundary test rod");
        RBMKColumnBlockEntity.serverTick(level, pos, rod.getBlockState(), rod);
        assertTrue(level.getBlockEntity(pos) == rod && rod.hasFuelRod(), "source thermal step prevents premature meltdown");
        assertNear(1394.29, rod.heat(), "1549.1 after provision, 1396.19 after diffusion, 1394.29 after cooling");
        assertNear(172.91, neighbor.heat(), "neighbor receives heat provided in this same tick");
        NeutronNodeWorld.unloadLevel(level);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkNumerics")
    public static void boilerAndAutomaticControlRunBeforeBaseCooling(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(0, 5, 0));
        RBMKColumnBlockEntity boiler = placeColumn(level, pos, ModBlocks.RBMK_BOILER);
        var data = new net.minecraft.nbt.CompoundTag();
        data.putDouble(RBMKColumnBlockEntity.TAG_HEAT, 120);
        boiler.load(data);
        boiler.boilerFeedTank().setFill(1000);
        RBMKColumnBlockEntity.serverTick(level, pos, boiler.getBlockState(), boiler);
        assertEquals(800, boiler.boilerFeedTank().getFill(), "boil at 120C before base cooling");
        assertEquals(20000, boiler.boilerSteamTank().getFill(), "legacy steam output at 120C");
        assertNear(97.5, boiler.heat(), "boiler then passively cools from 100C");
        var control = placeColumn(level, pos.offset(3, 0, 0), ModBlocks.RBMK_CONTROL_AUTO);
        data = new net.minecraft.nbt.CompoundTag();
        data.putDouble(RBMKColumnBlockEntity.TAG_HEAT, 400);
        data.putDouble(RBMKColumnBlockEntity.TAG_HEAT_LOWER, 100);
        data.putDouble(RBMKColumnBlockEntity.TAG_HEAT_UPPER, 500);
        data.putDouble(RBMKColumnBlockEntity.TAG_LEVEL_LOWER, 0);
        data.putDouble(RBMKColumnBlockEntity.TAG_LEVEL_UPPER, 100);
        data.putInt(RBMKColumnBlockEntity.TAG_FUNCTION, 0);
        control.load(data);
        RBMKColumnBlockEntity.serverTick(level, control.getBlockPos(), control.getBlockState(), control);
        assertNear(0.75, control.controlState().targetLevel(), "automatic control samples heat before cooling");
        assertNear(397.5, control.heat(), "control still receives base cooling");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkNumerics")
    public static void reasimCoolingPrecedesBoiling(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        var field = com.hbm.ntm.neutron.RBMKDialRuntime.class.getDeclaredField("RULES");
        field.setAccessible(true);
        @SuppressWarnings("unchecked")
        var keys = (java.util.Map<com.hbm.ntm.neutron.RBMKDialPlanner.DialKey,
                net.minecraft.world.level.GameRules.Key<?>>) field.get(null);
        @SuppressWarnings("unchecked")
        var key = (net.minecraft.world.level.GameRules.Key<net.minecraft.world.level.GameRules.BooleanValue>)
                keys.get(com.hbm.ntm.neutron.RBMKDialPlanner.DialKey.REASIM_BOILERS);
        boolean original = level.getGameRules().getBoolean(key);
        try {
            level.getGameRules().getRule(key).set(true, level.getServer());
            BlockPos pos = helper.absolutePos(new BlockPos(0, 5, 0));
            var column = placeColumn(level, pos, ModBlocks.RBMK_BLANK);
            var data = new net.minecraft.nbt.CompoundTag();
            data.putDouble(RBMKColumnBlockEntity.TAG_HEAT, 102);
            data.putInt(RBMKColumnBlockEntity.TAG_REASIM_WATER, 100);
            column.load(data);
            RBMKColumnBlockEntity.serverTick(level, pos, column.getBlockState(), column);
            assertNear(99.5, column.heat(), "cooling crosses boiling threshold first");
            assertEquals(100, column.reasimWater(), "no boiling below 100C after passive cooling");
            assertEquals(0, column.reasimSteam(), "no steam generated below cooled threshold");
        } finally {
            level.getGameRules().getRule(key).set(original, level.getServer());
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkNumerics")
    public static void fullBoilerVentsBeforeCapacityClamp(GameTestHelper helper) {
        var settings = com.hbm.ntm.neutron.RBMKRuntimeSettings.legacyDefaults();
        var thermal = new com.hbm.ntm.neutron.RBMKThermalState();
        thermal.setHeat(120);
        var boiler = new com.hbm.ntm.neutron.RBMKBoilerState();
        boiler.setFeedFill(1000);
        boiler.setSteamFill(boiler.steamMax());
        var tick = com.hbm.ntm.neutron.RBMKBoilerRuntime.tickBoiler(settings, thermal, boiler, () -> 23);
        assertTrue(tick.vented(), "full boiler must vent produced excess steam");
        assertEquals(boiler.steamMax(), boiler.steamFill(), "steam remains at capacity");
        assertEquals(23, boiler.ventDelay(), "legacy vent cooldown is scheduled");
        thermal.setHeat(120);
        assertTrue(!com.hbm.ntm.neutron.RBMKBoilerRuntime.tickBoiler(settings, thermal, boiler, () -> 29).vented(),
                "full boiler respects vent cooldown");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkNumerics")
    public static void neutronStreamsRunAtServerStartForAllTypes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NeutronNodeWorld.unloadLevel(level);
        try {
            BlockPos pos = helper.absolutePos(new BlockPos(0, 5, 0));
            var column = placeColumn(level, pos, ModBlocks.RBMK_BLANK);
            int[] interactions = {0};
            for (var type : List.of(com.hbm.ntm.neutron.NeutronType.RBMK, com.hbm.ntm.neutron.NeutronType.PILE)) {
                var node = new com.hbm.ntm.neutron.NeutronNode(column, type) {};
                new com.hbm.ntm.neutron.NeutronStream(node, new Vec3(1, 0, 0), 1, 1, type) {
                    @Override
                    public void runStreamInteraction(net.minecraft.world.level.Level world,
                            NeutronNodeWorld.StreamWorld streams) {
                        interactions[0]++;
                    }
                };
            }
            var event = new net.minecraftforge.event.TickEvent.ServerTickEvent(
                    net.minecraftforge.event.TickEvent.Phase.START, () -> true, level.getServer());
            com.hbm.ntm.event.CommonForgeEvents.onServerTick(event);
            assertEquals(2, interactions[0], "RBMK and PILE queued streams are consumed before column ticks");
            assertEquals(0, NeutronNodeWorld.getDiagnostics(level).streams(), "consumed streams are cleared");
        } finally {
            NeutronNodeWorld.unloadLevel(level);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkNumerics")
    public static void previousTickFluxUsesControlBeforeItsNextMovement(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NeutronNodeWorld.unloadLevel(level);
        try {
            BlockPos pos = helper.absolutePos(new BlockPos(0, 5, 0));
            clearStreamCorridor(level, pos);
            var origin = placeColumn(level, pos, ModBlocks.RBMK_ROD);
            var control = placeColumn(level, pos.east(), ModBlocks.RBMK_CONTROL);
            var target = placeColumn(level, pos.east(2), ModBlocks.RBMK_ROD);
            assertTrue(origin.loadFuelRod(new ItemStack(com.hbm.ntm.registry.ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get())),
                    "origin has fuel");
            assertTrue(target.loadFuelRod(new ItemStack(com.hbm.ntm.registry.ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get())),
                    "target has fuel");
            control.controlState().setLevel(0.25);
            control.controlState().setTargetLevel(1);
            var world = NeutronNodeWorld.getOrAddWorld(level);
            var source = RBMKNeutronHandler.makeNode(world, origin);
            world.addNode(source);
            new RBMKNeutronHandler.RBMKNeutronStream(source, new Vec3(1, 0, 0), 100, 1);
            com.hbm.ntm.event.CommonForgeEvents.onServerTick(new net.minecraftforge.event.TickEvent.ServerTickEvent(
                    net.minecraftforge.event.TickEvent.Phase.START, () -> true, level.getServer()));
            RBMKColumnBlockEntity.serverTick(level, control.getBlockPos(), control.getBlockState(), control);
            assertTrue(control.controlLevel() > 0.25, "control has moved during this tick");
            RBMKColumnBlockEntity.serverTick(level, target.getBlockPos(), target.getBlockState(), target);
            assertEquals(25, target.lastFluxQuantity(), "fuel consumes previous tick's flux before control movement");
        } finally {
            NeutronNodeWorld.unloadLevel(level);
        }
        helper.succeed();
    }

    private static void assertNear(double expected, double actual, String message) {
        if (Math.abs(expected - actual) > 1.0E-8 || !Double.isFinite(actual)) {
            throw new AssertionError(message + ": expected " + expected + ", got " + actual);
        }
    }

    private static RBMKColumnBlockEntity placeColumn(ServerLevel level, BlockPos pos,
            RegistryObject<Block> blockObject) {
        Block block = blockObject.get();
        assertTrue(block instanceof RBMKColumnBlock, "RBMK column registry object must use RBMKColumnBlock");
        RBMKColumnBlock columnBlock = (RBMKColumnBlock) block;
        // The empty GameTest template sits in generated terrain. Give the
        // source-backed vertical column the same replaceable space as an
        // ordinary player placement before asking setPlacedBy to fill it.
        for (int height = 0; height <= RBMKStructureDimensions.columnHeightAboveCore(); height++) {
            level.setBlock(pos.above(height), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        BlockState state = block.defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        columnBlock.setPlacedBy(level, pos, state, null, ItemStack.EMPTY);
        assertTrue(level.getBlockEntity(pos) instanceof RBMKColumnBlockEntity,
                "RBMK column placement must create its shared block entity at " + pos + ", got "
                        + level.getBlockState(pos));
        return (RBMKColumnBlockEntity) level.getBlockEntity(pos);
    }

    private static void clearStreamCorridor(ServerLevel level, BlockPos originPos) {
        for (int distance = 0; distance <= RBMKNeutronHandler.settings().fluxRange(); distance++) {
            BlockPos base = originPos.east(distance);
            for (int height = 0; height < RBMKStructureDimensions.neutronScanSegments(); height++) {
                level.setBlock(base.above(height), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }

    private static void assertEquals(double expected, double actual, String message) {
        if (Double.compare(expected, actual) != 0) {
            throw new AssertionError(message + ": expected " + expected + ", got " + actual);
        }
    }

    private static void assertTrue(boolean value, String message) {
        if (!value) {
            throw new AssertionError(message);
        }
    }
}
