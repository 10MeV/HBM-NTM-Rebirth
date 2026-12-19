package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.FluidValveBlock;
import com.hbm.ntm.block.HbmEnergyNodeBlock;
import com.hbm.ntm.block.HbmFluidNodeBlock;
import com.hbm.ntm.block.HorizontalMachineBlock;
import com.hbm.ntm.block.PoweredRedCableBlock;
import com.hbm.ntm.blockentity.ArcWelderBlockEntity;
import com.hbm.ntm.blockentity.FluidPipeBlockEntity;
import com.hbm.ntm.blockentity.MultiblockDummyBlockEntity;
import com.hbm.ntm.blockentity.RedCableBlockEntity;
import com.hbm.ntm.energy.HbmEnergyNodespace;
import com.hbm.ntm.energy.HbmEnergyStorage;
import com.hbm.ntm.energy.HbmPowerNet;
import com.hbm.ntm.fluid.HbmFluidCopiable;
import com.hbm.ntm.fluid.HbmFluidForgeMappings;
import com.hbm.ntm.fluid.HbmFluidNodespace;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.HbmStandardFluidSender;
import com.hbm.ntm.multiblock.LegacyMultiblockPlaceable;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.IItemHandlerModifiable;

@PrefixGameTestTemplate(false)
public final class ArcWelderLifecycleGameTests {
    private ArcWelderLifecycleGameTests() {
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "welderSettings")
    public static void arcWelderSettingsToolCopiesAndPastesThroughCoreAndDummies(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FakePlayer player = FakePlayerFactory.getMinecraft(level);
        ItemStack previous = player.getMainHandItem();
        boolean sneaking = player.isShiftKeyDown();
        var menu = player.containerMenu;
        BlockPos source = helper.absolutePos(new BlockPos(4, 3, 5));
        BlockPos destination = source.east(6);
        try {
            var from = placeWelder(level, source);
            var to = placeWelder(level, destination);
            var tank = to.getInputTank();
            tank.setTankType(HbmFluids.WATER);
            tank.setFill(170);
            from.getInputTank().setTankType(HbmFluids.OXYGEN);
            from.getInputTank().setFill(51);
            var tool = new ItemStack(ModItems.SETTINGS_TOOL.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, tool);
            for (BlockPos offset : List.of(BlockPos.ZERO, BlockPos.ZERO.east(), BlockPos.ZERO.west().above())) {
                tool.setTag(null);
                useTool(helper, player, source.offset(offset), true);
                helper.assertTrue(tool.hasTag() && Arrays.equals(
                        tool.getTag().getIntArray(HbmFluidCopiable.TAG_FLUID_IDS), new int[]{HbmFluids.OXYGEN.getId()}),
                        "copy the single input type through " + offset);
                var chunk = level.getChunkAt(destination);
                chunk.setUnsaved(false);
                useTool(helper, player, destination.offset(offset), false);
                helper.assertTrue(tank.getTankType() == HbmFluids.OXYGEN && tank.getFill() == 0 && chunk.isUnsaved(),
                        "changing type clears the old contents and marks the core for saving");
                tank.setFill(29);
                useTool(helper, player, destination.offset(offset), false);
                helper.assertTrue(tank.getFill() == 29 && from.getInputTank().getFill() == 51,
                        "pasting the same setting keeps both amounts intact");
                tool.getOrCreateTag().putInt("copyIndex", 1);
                tank.setTankType(HbmFluids.WATER);
                tank.setFill(170);
                useTool(helper, player, destination.offset(offset), false);
                helper.assertTrue(tank.getTankType() == HbmFluids.WATER && tank.getFill() == 170,
                        "out-of-range copy index cannot reset the tank");
                helper.assertTrue(player.containerMenu == menu, "settings tool must precede menu activation");
            }
        } finally {
            player.setItemInHand(InteractionHand.MAIN_HAND, previous);
            player.setShiftKeyDown(sneaking);
            level.removeBlock(source, false);
            level.removeBlock(destination, false);
        }
        helper.succeed();
    }

    private static void useTool(GameTestHelper helper, FakePlayer player, BlockPos pos, boolean copy) {
        player.setShiftKeyDown(copy);
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        helper.assertTrue(player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(),
                InteractionHand.MAIN_HAND, hit).consumesAction(), "settings tool interaction at " + pos);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "welderPortRotation")
    public static void arcWelderRotationAndUnloadReleaseOnlyOwnedNetworks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(7, 3, 6));
        BlockPos oldCable = pos.south(2);
        BlockPos newCable = pos.north(2);
        BlockPos oldPipe = pos.west(2).south();
        BlockPos newPipe = pos.west(2).north();
        BlockPos grid = oldCable.south(3);
        var cables = List.of(oldCable, oldCable.east(), newCable, grid, grid.south(), grid.south(2));
        helper.startSequence().thenIdle(20 - (int) (level.getGameTime() % 20L)).thenExecute(() -> {
            try {
                // Rotate the core in isolation. An in-place flip of a complete 3x2 structure
                // would orphan its rear row and physically tear down the adjacent cable nodes.
                var state = ModBlocks.MACHINE_ARC_WELDER.get().defaultBlockState()
                        .setValue(HorizontalMachineBlock.FACING, Direction.NORTH);
                level.setBlock(pos, state, Block.UPDATE_ALL);
                var host = (ArcWelderBlockEntity) level.getBlockEntity(pos);
                host.getInputTank().setTankType(HbmFluids.WATER);
                for (BlockPos cable : cables) placeCable(level, cable);
                placePipe(level, oldPipe);
                placePipe(level, newPipe);
                HbmEnergyNodespace.tick(level);
                HbmFluidNodespace.tick(level);
                ArcWelderBlockEntity.serverTick(level, pos, state, host);
                var old = network(level, oldCable);
                helper.assertTrue(old.isSubscribed(host) && old.getReceiverCount() == 1
                        && old == network(level, oldCable.east()), "two ports share one receiver");
                helper.assertTrue(hasWaterReceiver(level, oldPipe, host), "original pipe feeds the old orientation");
                var other = new HbmEnergyStorage(100);
                var larger = network(level, grid);
                larger.addReceiver(other);
                // Use the same join as UNINOS. Placing a new cable would rebuild both neighbor nodes.
                larger.joinNetworks(old);
                var merged = network(level, oldCable);
                helper.assertTrue(merged != old && merged.isSubscribed(host) && merged.isSubscribed(other),
                        "the larger grid absorbed the welder and retained the adjacent receiver");
                level.setBlock(pos, state.setValue(HorizontalMachineBlock.FACING, Direction.SOUTH), Block.UPDATE_CLIENTS);
                helper.assertTrue(level.getBlockEntity(pos) == host && !merged.isSubscribed(host)
                        && !hasWaterReceiver(level, oldPipe, host), "rotation immediately releases old endpoints");
                helper.assertTrue(merged.isValid() && merged == network(level, oldCable) && merged.isSubscribed(other),
                        "unchanged grid and independent receiver survive the facing change");
                var provider = new HbmEnergyStorage(100);
                provider.setPower(31);
                merged.addProvider(provider);
                long transferred = merged.update();
                helper.assertTrue(transferred == 31 && other.getPower() == 31 && provider.getPower() == 0
                        && host.getPower() == 0, "old grid powers only the remaining receiver, transferred="
                        + transferred + ", other=" + other.getPower() + ", source=" + provider.getPower()
                        + ", welder=" + host.getPower());
                ArcWelderBlockEntity.serverTick(level, pos, host.getBlockState(), host);
                var current = network(level, newCable);
                helper.assertTrue(current.isSubscribed(host) && hasWaterReceiver(level, newPipe, host),
                        "new orientation accepts both networks on the connection pass");
                host.onChunkUnloaded();
                helper.assertTrue(!current.isSubscribed(host) && !hasWaterReceiver(level, newPipe, host)
                        && merged.isSubscribed(other), "unload releases only this machine");
                host.onLoad();
                ArcWelderBlockEntity.serverTick(level, pos, host.getBlockState(), host);
                helper.assertTrue(current.isSubscribed(host) && hasWaterReceiver(level, newPipe, host),
                        "reloading the same instance restores both subscriptions");
                level.setBlock(pos, state, Block.UPDATE_CLIENTS);
                ArcWelderBlockEntity.serverTick(level, pos, state, host);
                helper.assertTrue(merged.isSubscribed(host), "original orientation resubscribed before removal");
                // Check before block removal also destroys the adjacent cable nodes.
                host.setRemoved();
                helper.assertTrue(!merged.isSubscribed(host) && merged.isSubscribed(other)
                        && !hasWaterReceiver(level, oldPipe, host), "removal leaves the other receiver alone");
            } finally {
                level.removeBlock(pos, false);
                for (BlockPos cable : cables) level.removeBlock(cable, false);
                level.removeBlock(oldPipe, false);
                level.removeBlock(newPipe, false);
            }
        }).thenSucceed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "welderInputLifetime")
    public static void arcWelderSameInstanceReloadRetiresOldInputs(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(7, 3, 6));
        var host = placeWelder(level, pos);
        var proxy = (MultiblockDummyBlockEntity) level.getBlockEntity(pos.east());
        var offered = new ItemStack(Items.IRON_INGOT);
        var water = HbmFluidForgeMappings.toForge(HbmFluids.WATER, 11);
        host.getInputTank().setTankType(HbmFluids.WATER);
        try {
            for (BlockEntity target : List.of(host, proxy)) {
                var full = (IItemHandlerModifiable) host.getCapability(ForgeCapabilities.ITEM_HANDLER, null)
                        .orElseThrow(AssertionError::new);
                var items = target.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).orElseThrow(AssertionError::new);
                var power = target.getCapability(ForgeCapabilities.ENERGY, Direction.UP).orElseThrow(AssertionError::new);
                var fluid = target.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.UP).orElseThrow(AssertionError::new);
                helper.assertTrue(items.insertItem(0, offered.copy(), true).isEmpty()
                        && power.receiveEnergy(7, true) == 7 && fluid.fill(water, FluidAction.SIMULATE) == 11,
                        "current capabilities accept the exact offers");
                var saved = host.saveWithoutMetadata();
                host.onChunkUnloaded();
                helper.assertTrue(!host.isLoaded() && host.transferPower(7) == 7
                        && proxy.transferPower(7) == 7 && proxy.transferFluid(HbmFluids.WATER, 0, 11) == 11
                        && host.getEnergyStorage().transferPower(7) == 7 && host.transferFluid(HbmFluids.WATER, 0, 11) == 11,
                        "native access stops during unload before removal from the chunk");
                host.onLoad();
                full.setStackInSlot(2, offered.copy());
                helper.assertTrue(!full.insertItem(2, offered.copy(), false).isEmpty()
                        && !items.insertItem(0, offered.copy(), false).isEmpty()
                        && power.receiveEnergy(7, false) == 0 && fluid.fill(water, FluidAction.EXECUTE) == 0
                        && saved.equals(host.saveWithoutMetadata()), "retired handles stay retired after reload");
                int slot = target == host ? ArcWelderBlockEntity.SLOT_INPUT_1 : ArcWelderBlockEntity.SLOT_INPUT_0;
                helper.assertTrue(target.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP)
                        .orElseThrow(AssertionError::new).insertItem(0, offered.copy(), false).isEmpty()
                        && host.getItems().getStackInSlot(slot).is(Items.IRON_INGOT), "new color input works");
                helper.assertTrue(target.getCapability(ForgeCapabilities.ENERGY, Direction.UP)
                        .orElseThrow(AssertionError::new).receiveEnergy(7, false) == 7
                        && target.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.UP)
                        .orElseThrow(AssertionError::new).fill(water, FluidAction.EXECUTE) == 11,
                        "new FE and fluid handles work");
            }
            helper.assertTrue(host.getPower() == 14 && host.getInputTank().getFill() == 22, "only fresh views credited");
        } finally {
            host.getItems().setStackInSlot(0, ItemStack.EMPTY);
            host.getItems().setStackInSlot(1, ItemStack.EMPTY);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "welderColdReload", timeoutTicks = 1600)
    public static void arcWelderAcrossChunkBoundaryResumesAfterNaturalUnload(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // Remote border fixtures are outside the cleared GameTest area. Keep them above generated terrain.
        var anchor = helper.absolutePos(new BlockPos(375200, 0, 145600));
        var pos = new BlockPos((anchor.getX() & ~15) + 14, level.getMaxBuildHeight() - 32, (anchor.getZ() & ~15) + 8);
        var chunk = new ChunkPos(pos);
        var cable = pos.east(2);
        var pipe = pos.south(2);
        level.setChunkForced(chunk.x, chunk.z, true);
        level.getChunkAt(pos);
        level.getChunkAt(cable);
        var old = placeWelder(level, pos);
        old.getInputTank().setTankType(HbmFluids.WATER);
        placeCable(level, cable);
        placePipe(level, pipe);
        var retained = old.getCapability(ForgeCapabilities.ENERGY, Direction.NORTH).orElseThrow(AssertionError::new);
        int[] phase = {0};
        Runnable release = () -> level.setChunkForced(chunk.x, chunk.z, false);
        helper.runAfterDelay(1550, () -> {
            if (phase[0] == 3) return;
            release.run();
            helper.fail("natural welder reload stalled at phase " + phase[0]);
        });
        helper.onEachTick(() -> {
            try {
                if (phase[0] == 0) {
                    if (!level.areEntitiesLoaded(chunk.toLong()) || !hasWaterReceiver(level, pipe, old)
                            || !HbmEnergyNodespace.hasValidNetwork(level, cable)
                            || !network(level, cable).isSubscribed(old)) return;
                    supplyBoth(helper, old, cable, pipe);
                    level.setChunkForced(chunk.x, chunk.z, false);
                    phase[0] = 1;
                } else if (phase[0] == 1) {
                    if (level.getChunkSource().getChunkNow(chunk.x, chunk.z) != null || !old.isRemoved()) return;
                    helper.assertTrue(!HbmEnergyNodespace.hasValidNetwork(level, cable)
                            || !network(level, cable).isSubscribed(old), "old cable released the unloaded core");
                    helper.assertTrue(retained.receiveEnergy(5, false) == 0 && old.transferFluid(HbmFluids.WATER, 0, 3) == 3
                            && level.getChunkSource().getChunkNow(chunk.x, chunk.z) == null,
                            "retired accesses cannot reopen the unloaded chunk");
                    level.setChunkForced(chunk.x, chunk.z, true);
                    level.getChunkAt(pos);
                    phase[0] = 2;
                } else if (phase[0] == 2) {
                    if (!level.areEntitiesLoaded(chunk.toLong())) return;
                    var fresh = (ArcWelderBlockEntity) level.getBlockEntity(pos);
                    if (fresh == null || !hasWaterReceiver(level, pipe, fresh)
                            || !HbmEnergyNodespace.hasValidNetwork(level, cable)
                            || !network(level, cable).isSubscribed(fresh)) return;
                    helper.assertTrue(fresh != old && MultiblockHelper.isCoreLayoutComplete(level, pos)
                            && !network(level, cable).isSubscribed(old) && !hasWaterReceiver(level, pipe, old)
                            && fresh.getPower() == 31 && fresh.getInputTank().getFill() == 43,
                            "fresh complete structure restores both resources with a single receiver");
                    supplyBoth(helper, fresh, cable, pipe);
                    helper.assertTrue(fresh.getPower() == 62 && fresh.getInputTank().getFill() == 86
                            && retained.receiveEnergy(5, false) == 0, "new subscriptions deliver once after cold reload");
                    level.removeBlock(pos, false);
                    level.removeBlock(cable, false);
                    level.removeBlock(pipe, false);
                    release.run();
                    phase[0] = 3;
                    helper.succeed();
                }
            } catch (RuntimeException | AssertionError failure) {
                release.run();
                helper.fail(failure.toString());
            }
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "welderBorderDetach", timeoutTicks = 700)
    public static void arcWelderFluidDetachAtLoadedBorderNeverRequestsMissingChunk(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var anchor = helper.absolutePos(new BlockPos(376224, 0, 145600));
        var pos = new BlockPos((anchor.getX() & ~15) + 14, level.getMaxBuildHeight() - 32, (anchor.getZ() & ~15) + 8);
        var chunk = new ChunkPos(pos);
        var pipe = pos.east(2);
        var cable = pos.east(2).south();
        // Force the pipe at level 33, leaving the core at level 34 after the first ticket expires.
        level.setChunkForced(chunk.x + 3, chunk.z, true);
        level.setChunkForced(chunk.x, chunk.z, true);
        level.getChunkAt(pos);
        level.getChunkAt(pipe);
        var host = placeWelder(level, pos);
        host.getInputTank().setTankType(HbmFluids.WATER);
        placePipe(level, pipe);
        placePipe(level, pipe.east());
        placeCable(level, cable);
        placeCable(level, cable.east());
        int[] phase = {0};
        Runnable release = () -> {
            level.setChunkForced(chunk.x, chunk.z, false);
            level.setChunkForced(chunk.x + 3, chunk.z, false);
        };
        helper.runAfterDelay(650, () -> {
            if (phase[0] == 2) return;
            release.run();
            helper.fail("border detach stalled at phase " + phase[0]);
        });
        helper.onEachTick(() -> {
            try {
                if (phase[0] == 0) {
                    if (!level.areEntitiesLoaded(chunk.toLong()) || !hasWaterReceiver(level, pipe, host)
                            || !HbmEnergyNodespace.hasValidNetwork(level, cable)
                            || !network(level, cable).isSubscribed(host)) return;
                    level.setChunkForced(chunk.x, chunk.z, false);
                    phase[0] = 1;
                } else if (phase[0] == 1) {
                    if (level.getChunkSource().getChunkNow(chunk.x, chunk.z) != null) return;
                    helper.assertTrue(level.getChunkSource().getChunkNow(chunk.x + 1, chunk.z) != null,
                            "the neighboring pipe and cable remain loaded");
                    var grid = network(level, cable);
                    host.onChunkUnloaded();
                    helper.assertTrue(level.getChunkSource().getChunkNow(chunk.x, chunk.z) == null,
                            "detaching an adjacent duct must not load the retiring welder chunk");
                    helper.assertTrue(!grid.isSubscribed(host) && !hasWaterReceiver(level, pipe, host),
                            "owner detached from the live neighboring grids");
                    helper.assertTrue(level.getBlockState(pipe).getValue(HbmFluidNodeBlock.EAST)
                            && level.getBlockState(pipe.east()).getValue(HbmFluidNodeBlock.WEST)
                            && !level.getBlockState(pipe).getValue(HbmFluidNodeBlock.WEST),
                            "loaded pipe pair remains connected while the missing side closes");
                    var line = (HbmEnergyNodeBlock) level.getBlockState(cable).getBlock();
                    line.updateEnergyConnectionGraph(level, cable);
                    helper.assertTrue(level.getChunkSource().getChunkNow(chunk.x, chunk.z) == null,
                            "refreshing the loaded cable must not load the retiring welder chunk");
                    helper.assertTrue(level.getBlockState(cable).getValue(HbmEnergyNodeBlock.EAST)
                            && level.getBlockState(cable.east()).getValue(HbmEnergyNodeBlock.WEST)
                            && !level.getBlockState(cable).getValue(HbmEnergyNodeBlock.WEST),
                            "loaded cable pair remains connected while the missing side closes");
                    level.removeBlock(cable.east(), false);
                    helper.assertTrue(level.getChunkSource().getChunkNow(chunk.x, chunk.z) == null
                            && !level.getBlockState(cable).getValue(HbmEnergyNodeBlock.EAST),
                            "removing the inner cable only updates the loaded side");
                    level.setChunkForced(chunk.x, chunk.z, true);
                    level.removeBlock(pos, false);
                    level.removeBlock(pipe, false);
                    level.removeBlock(pipe.east(), false);
                    level.removeBlock(cable, false);
                    release.run();
                    phase[0] = 2;
                    helper.succeed();
                }
            } catch (RuntimeException | AssertionError failure) {
                release.run();
                helper.fail(failure.toString());
            }
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "welderProxyBorder", timeoutTicks = 700)
    public static void arcWelderEnergyProxyRefreshSkipsMissingExterior(GameTestHelper helper) {
        checkProxyBorder(helper, true);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "welderProxyBorder", timeoutTicks = 700)
    public static void arcWelderFluidProxyRefreshSkipsMissingExterior(GameTestHelper helper) {
        checkProxyBorder(helper, false);
    }

    private static void checkProxyBorder(GameTestHelper helper, boolean energy) {
        withWestBorder(helper, energy ? 377248 : 378272, null, edge -> {
            var proxy = (MultiblockDummyBlockEntity) helper.getLevel().getBlockEntity(edge.south());
            helper.assertTrue(proxy.getProxyMode().allows(energy ? ForgeCapabilities.ENERGY : ForgeCapabilities.FLUID_HANDLER),
                    "active resource proxy on the outer edge");
            if (energy) proxy.refreshAdjacentEnergyConnections();
            else proxy.refreshAdjacentFluidConnections();
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "welderProxyBorder", timeoutTicks = 700)
    public static void arcWelderWireConnectorUpdatesOnlyLoadedNeighbors(GameTestHelper helper) {
        withWestBorder(helper, 379296, ModBlocks.RED_CONNECTOR.get(), edge -> {
            var level = helper.getLevel();
            level.setBlock(edge.east(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            helper.assertTrue(HbmEnergyNodespace.getNode(level, edge) != null, "wire connector retains its node");
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "welderProxyBorder", timeoutTicks = 700)
    public static void arcWelderDetectorUpdatesAtLoadedBorder(GameTestHelper helper) {
        checkSwitchedBorder(helper, true);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "welderProxyBorder", timeoutTicks = 700)
    public static void arcWelderFluidSwitchUpdatesAtLoadedBorder(GameTestHelper helper) {
        checkSwitchedBorder(helper, false);
    }

    private static void checkSwitchedBorder(GameTestHelper helper, boolean energy) {
        var device = energy ? ModBlocks.CABLE_DETECTOR.get() : ModBlocks.FLUID_SWITCH.get();
        withWestBorder(helper, energy ? 380320 : 381344, device, edge -> {
            var level = helper.getLevel();
            var property = energy ? PoweredRedCableBlock.ACTIVE : FluidValveBlock.OPEN;
            for (boolean on : new boolean[] {true, false}) {
                level.setBlock(edge.east(), (on ? Blocks.REDSTONE_BLOCK : Blocks.AIR).defaultBlockState(), Block.UPDATE_ALL);
                helper.assertTrue(level.getBlockState(edge).getValue(property) == on,
                        device + " responds to a signal on its loaded side");
                helper.assertTrue((energy ? HbmEnergyNodespace.getNode(level, edge) != null
                        : HbmFluidNodespace.getNode(level, edge, HbmFluids.WATER) != null) == on,
                        device + " updates its node on each signal change");
            }
            level.setBlock(edge.east(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            var lever = Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.WALL)
                    .setValue(LeverBlock.FACING, Direction.EAST).setValue(LeverBlock.POWERED, true);
            level.setBlock(edge.east(2), lever, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            level.updateNeighborsAt(edge.east(), Blocks.STONE);
            helper.assertTrue(level.getBlockState(edge).getValue(property), device + " accepts indirect power");
            level.removeBlock(edge.east(2), false);
            level.updateNeighborsAt(edge.east(), Blocks.STONE);
            helper.assertTrue(!level.getBlockState(edge).getValue(property), device + " clears indirect power");
        });
    }

    private static void withWestBorder(GameTestHelper helper, int x, Block device, Consumer<BlockPos> check) {
        var level = helper.getLevel();
        var anchor = helper.absolutePos(new BlockPos(x, 0, 145600));
        var pos = new BlockPos((anchor.getX() & ~15) + 1, level.getMaxBuildHeight() - 32, (anchor.getZ() & ~15) + 8);
        var edge = pos.west().north();
        var chunk = new ChunkPos(pos);
        // Keep the entire machine just inside the loaded area. Its west side faces a missing chunk.
        level.setChunkForced(chunk.x + 2, chunk.z, true);
        level.getChunkAt(pos);
        level.getChunkAt(pos.west(2));
        var host = placeWelder(level, pos);
        var proxy = (MultiblockDummyBlockEntity) level.getBlockEntity(pos.west());
        if (device != null) {
            level.setBlock(edge, device.defaultBlockState(), Block.UPDATE_ALL);
            if (level.getBlockEntity(edge) instanceof FluidPipeBlockEntity pipe) pipe.setFluidType(HbmFluids.WATER);
        }
        Runnable release = () -> level.setChunkForced(chunk.x + 2, chunk.z, false);
        helper.runAfterDelay(650, () -> {
            release.run();
            helper.fail("welder exterior did not unload");
        });
        helper.onEachTick(() -> {
            if (level.getChunkSource().getChunkNow(chunk.x - 1, chunk.z) != null) return;
            try {
                helper.assertTrue(level.getChunkSource().getChunkNow(chunk.x, chunk.z) != null
                        && host != null && proxy != null
                        && level.getBlockEntity(pos) == host && level.getBlockEntity(pos.west()) == proxy,
                        "the complete welder remains on the loaded side");
                check.accept(edge);
                helper.assertTrue(level.getChunkSource().getChunkNow(chunk.x - 1, chunk.z) == null,
                        "refreshing the welder or its supply line must not load a missing outer chunk");
            } finally {
                if (device != null) {
                    level.removeBlock(edge.east(2), false);
                    level.removeBlock(edge.east(), false);
                    level.removeBlock(edge, false);
                }
                level.removeBlock(pos, false);
                release.run();
            }
            helper.succeed();
        });
    }

    private static void supplyBoth(GameTestHelper helper, ArcWelderBlockEntity host, BlockPos cable, BlockPos pipe) {
        var level = helper.getLevel();
        var energy = new HbmEnergyStorage(31);
        energy.setPower(31);
        var grid = network(level, cable);
        var tank = new HbmFluidTank(HbmFluids.WATER, 43);
        tank.setFill(43);
        var sender = new HbmStandardFluidSender() {
            @Override public List<HbmFluidTank> getAllTanks() { return List.of(tank); }
            @Override public List<HbmFluidTank> getSendingTanks() { return getAllTanks(); }
        };
        var duct = HbmFluidNodespace.getNode(level, pipe, HbmFluids.WATER).getFluidNet();
        grid.addProvider(energy);
        duct.addProvider(sender);
        long before = host.getPower();
        int fill = host.getInputTank().getFill();
        try {
            helper.assertTrue(grid.update() == 31 && energy.getPower() == 0 && host.getPower() == before + 31,
                    "exact HE delivery across the chunk boundary");
            helper.assertTrue(duct.update() == 43 && tank.getFill() == 0 && host.getInputTank().getFill() == fill + 43,
                    "exact fluid delivery through the duct");
        } finally {
            grid.removeProvider(energy);
            duct.removeProvider(sender);
        }
    }

    private static ArcWelderBlockEntity placeWelder(ServerLevel level, BlockPos pos) {
        var block = ModBlocks.MACHINE_ARC_WELDER.get();
        var state = block.defaultBlockState().setValue(HorizontalMachineBlock.FACING, Direction.NORTH);
        level.setBlock(pos, state, Block.UPDATE_ALL);
        ((LegacyMultiblockPlaceable) block).completeDirectMultiblockPlacement(level, pos, state, null, new ItemStack(block));
        return (ArcWelderBlockEntity) level.getBlockEntity(pos);
    }

    private static void placeCable(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, ModBlocks.RED_CABLE.get().defaultBlockState(), Block.UPDATE_ALL);
        ((RedCableBlockEntity) level.getBlockEntity(pos)).refreshEnergyNode();
    }

    private static HbmPowerNet network(ServerLevel level, BlockPos pos) {
        return HbmEnergyNodespace.getNode(level, pos).getPowerNet();
    }

    private static void placePipe(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState(), Block.UPDATE_ALL);
        var pipe = (FluidPipeBlockEntity) level.getBlockEntity(pos);
        pipe.setFluidType(HbmFluids.WATER);
        pipe.refreshFluidNode();
    }

    private static boolean hasWaterReceiver(ServerLevel level, BlockPos pos, ArcWelderBlockEntity host) {
        var node = HbmFluidNodespace.getNode(level, pos, HbmFluids.WATER);
        return node != null && node.getFluidNet() != null && node.getFluidNet().isSubscribed(host);
    }
}
