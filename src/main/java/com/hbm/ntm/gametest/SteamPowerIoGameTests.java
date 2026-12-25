package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.HorizontalMachineBlock;
import com.hbm.ntm.blockentity.*;
import com.hbm.ntm.config.BoilerConfig;
import com.hbm.ntm.fluid.*;
import com.hbm.ntm.fluid.trait.HeatableFluidTrait;
import com.hbm.ntm.fluid.trait.HeatableFluidTrait.HeatingType;
import com.hbm.ntm.item.FluidIdentifierItem;
import com.hbm.ntm.menu.HeaterHeatexMenu;
import com.hbm.ntm.menu.WatzReactorMenu;
import com.hbm.ntm.multiblock.LegacyMultiblockPlaceable;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.recipe.FuelPoolRecipes;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.recipe.HbmItemOutput;
import com.hbm.ntm.recipe.ModRecipes;
import com.hbm.ntm.recipe.ZirnoxFuelRuntime;
import com.hbm.ntm.recipe.ZirnoxRecipe;
import com.hbm.ntm.radiation.HazardRegistry;
import com.hbm.ntm.radiation.HazardType;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import com.hbm.saveddata.satellites.SatelliteRayScan;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class SteamPowerIoGameTests {
    private SteamPowerIoGameTests() { }

    /** Resource capability absence only; source manual interactions and visual behavior are separate. */
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "remainingStateCarrierIo")
    public static void registeredStateCarriersKeepEveryBlockStateWithoutResourceCapabilities(GameTestHelper helper) {
        Object[][] carriers = {
                {ModBlocks.MACHINE_UF6_TANK.get(), HexafluorideTankBlockEntity.class},
                {ModBlocks.MACHINE_PUF6_TANK.get(), HexafluorideTankBlockEntity.class},
                {ModBlocks.MACHINE_INDUSTRIAL_GENERATOR.get(), IndustrialGeneratorBlockEntity.class},
                {ModBlocks.MACHINE_LPW2.get(), MachineLpw2BlockEntity.class},
                {ModBlocks.WATZ_PUMP.get(), WatzPumpBlockEntity.class},
                {ModBlocks.FRACTION_SPACER.get(), FractionSpacerBlockEntity.class},
                {ModBlocks.legacyBlock("bobblehead").get(), TrinketBlockEntity.class},
                {ModBlocks.legacyBlock("snowglobe").get(), TrinketBlockEntity.class},
                {ModBlocks.legacyBlock("plushie").get(), TrinketBlockEntity.class},
                {ModBlocks.BOXCAR.get(), BoxcarBlockEntity.class},
                {ModBlocks.DECO_CRT.get(), DecoCrtBlockEntity.class},
                {ModBlocks.DECO_COMPUTER.get(), DecoComputerBlockEntity.class},
                {ModBlocks.VINE_PHOSPHOR.get(), PhosphorVineBlockEntity.class},
                {ModBlocks.PLANT_REEDS.get(), LegacyReedsBlockEntity.class},
                {ModBlocks.PLATEMETAL.get(), PlatemetalBlockEntity.class}
        };
        var level = helper.getLevel();
        var pos = zirnoxTestPos(helper, 479000, 149000);
        level.getChunkAt(pos);
        for (Object[] carrier : carriers) {
            Block block = (Block) carrier[0];
            Class<?> expected = (Class<?>) carrier[1];
            for (var state : block.getStateDefinition().getPossibleStates()) {
                if (block == ModBlocks.VINE_PHOSPHOR.get()) {
                    level.setBlock(pos.above(), Blocks.STONE.defaultBlockState(),
                            Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
                if (block == ModBlocks.PLANT_REEDS.get()) {
                    level.setBlock(pos.below(), Blocks.WATER.defaultBlockState(),
                            Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
                level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                try {
                    check(state.canSurvive(level, pos), "supported carrier state " + state);
                    var entity = level.getBlockEntity(pos);
                    check(expected.isInstance(entity), "actual registered carrier " + state);
                    check(entity.getType().isValid(state), "registered type accepts carrier state " + state);
                    for (Direction side : Direction.values()) {
                        check(!entity.getCapability(ForgeCapabilities.ITEM_HANDLER, side).isPresent(),
                                "state carrier has no item port " + state + " " + side);
                        check(!entity.getCapability(ForgeCapabilities.FLUID_HANDLER, side).isPresent(),
                                "state carrier has no fluid port " + state + " " + side);
                        check(!entity.getCapability(ForgeCapabilities.ENERGY, side).isPresent(),
                                "state carrier has no FE port " + state + " " + side);
                    }
                    check(!entity.getCapability(ForgeCapabilities.ITEM_HANDLER).isPresent()
                                    && !entity.getCapability(ForgeCapabilities.FLUID_HANDLER).isPresent()
                                    && !entity.getCapability(ForgeCapabilities.ENERGY).isPresent(),
                            "state carrier has no unsided resource facade " + state);
                } finally {
                    level.removeBlock(pos, false);
                    level.removeBlock(pos.above(), false);
                    level.removeBlock(pos.below(), false);
                }
            }
        }
        helper.succeed();
    }

    private static BlockPos zirnoxTestPos(GameTestHelper helper, int x, int z) {
        return helper.absolutePos(new BlockPos(x, 0, z)).atY(helper.getLevel().getMaxBuildHeight() - 32);
    }

    private static void placeZirnoxStructure(ServerLevel level, BlockPos pos, Block block, Direction facing) {
        for (int x : new int[] {-4, 4}) for (int z : new int[] {-4, 4}) {
            level.getChunkAt(pos.offset(x, 0, z));
        }
        var state = block.defaultBlockState().setValue(HorizontalMachineBlock.FACING, facing);
        level.setBlock(pos, state, Block.UPDATE_ALL);
        ((LegacyMultiblockPlaceable) block).completeDirectMultiblockPlacement(level, pos, state, null, new ItemStack(block));
        check(MultiblockHelper.isCoreLayoutComplete(level, pos),
                "complete Zirnox structure " + facing + " " + MultiblockHelper.findCoreLayoutProblems(level, pos));
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "zirnoxShell")
    public static void zirnoxShellControlsSurviveReloadAndRespectFallingEdges(GameTestHelper helper) {
        var level = helper.getLevel();
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            var pos = zirnoxTestPos(helper, 286400 + facing.ordinal() * 16, 130000);
            var side = pos.relative(facing, 3).above();
            var top = pos.above(5);
            placeZirnoxStructure(level, pos, ModBlocks.REACTOR_ZIRNOX.get(), facing);
            var reactor = (ZirnoxReactorBlockEntity) level.getBlockEntity(pos);
            try {
                level.setBlock(side, Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                check(reactor.isRedstonePowered(), "side dummy must relay redstone to core " + facing);
                ZirnoxReactorBlockEntity.serverTick(level, pos, reactor.getBlockState(), reactor);
                check(reactor.isOn(), "redstone forces operation");
                level.setBlock(top, Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                level.removeBlock(side, false);
                check(reactor.isRedstonePowered() && reactor.isOn(), "top extra still supplies power");
                var poweredSave = reactor.saveWithoutMetadata();
                reactor.load(poweredSave);
                ZirnoxReactorBlockEntity.serverTick(level, pos, reactor.getBlockState(), reactor);
                reactor.toggle();
                check(reactor.isRedstonePowered() && reactor.isOn(), "reloaded powered reactor ignores manual controls");
                level.removeBlock(top, false);
                check(!reactor.isRedstonePowered() && !reactor.isOn(), "last source removed at top stops reactor");
                reactor.load(poweredSave);
                ZirnoxReactorBlockEntity.serverTick(level, pos, reactor.getBlockState(), reactor);
                check(!reactor.isRedstonePowered() && !reactor.isOn(), "offline power loss must not latch manual mode");
                reactor.toggle();
                reactor.load(reactor.saveWithoutMetadata());
                ZirnoxReactorBlockEntity.serverTick(level, pos, reactor.getBlockState(), reactor);
                check(!reactor.isRedstonePowered() && reactor.isOn(), "manual running state survives reload");
                level.setBlock(side, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                check(reactor.isOn(), "ordinary neighbor change is not a falling edge");
                var lever = Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.WALL)
                        .setValue(LeverBlock.FACING, facing).setValue(LeverBlock.POWERED, true);
                level.setBlock(side.relative(facing), lever, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                level.updateNeighborsAt(side, Blocks.STONE);
                check(reactor.isRedstonePowered(), "powered conductor reaches shell from four blocks away " + facing);
                level.removeBlock(side.relative(facing), false);
                level.updateNeighborsAt(side, Blocks.STONE);
                check(!reactor.isRedstonePowered() && !reactor.isOn(), "indirect input falling edge " + facing);
            } finally {
                level.removeBlock(side.relative(facing), false);
                level.removeBlock(side, false);
                level.removeBlock(top, false);
                level.removeBlock(pos, false);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "zirnoxRedstoneBoundary")
    public static void zirnoxDefersIncompleteSignalScanWithoutLoadingChunks(GameTestHelper helper) {
        var level = helper.getLevel();
        var anchor = zirnoxTestPos(helper, 289472, 130048);
        var pos = new BlockPos((anchor.getX() & ~15) + 12, anchor.getY(), (anchor.getZ() & ~15) + 8);
        var source = pos.west(3).above();
        var missing = pos.east(4);
        level.getChunkAt(pos);
        check(!com.hbm.ntm.util.HbmRegistryUtil.isBlockLoaded(level, missing), "fixture requires an unloaded edge");
        var state = ModBlocks.REACTOR_ZIRNOX.get().defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        try {
            ((LegacyMultiblockPlaceable) state.getBlock()).completeDirectMultiblockPlacement(
                    level, pos, state, null, new ItemStack(state.getBlock()));
            var reactor = (ZirnoxReactorBlockEntity) level.getBlockEntity(pos);
            level.setBlock(source, Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            ZirnoxReactorBlockEntity.serverTick(level, pos, state, reactor);
            check(!reactor.isRedstonePowered() && !com.hbm.ntm.util.HbmRegistryUtil.isBlockLoaded(level, missing),
                    "no partial sample or chunk request on neighbor change or retry");
            level.getChunkAt(missing);
            ZirnoxReactorBlockEntity.serverTick(level, pos, state, reactor);
            check(reactor.isRedstonePowered() && reactor.isOn(), "first complete sample resumes without a new event");
        } finally {
            level.removeBlock(source, false);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "zirnoxRemoteDucts")
    public static void zirnoxDuctReplacementResubscribesOnWorldBoundary(GameTestHelper helper) {
        var level = helper.getLevel();
        var data = (ServerLevelData) level.getLevelData();
        long time = level.getGameTime();
        var pos = zirnoxTestPos(helper, 286600, 130000);
        if (pos.hashCode() % 20 == 0) pos = pos.east();
        var water = pos.east(3).above();
        var gas = pos.east(3).above(3);
        placeZirnoxStructure(level, pos, ModBlocks.REACTOR_ZIRNOX.get(), Direction.NORTH);
        var reactor = (ZirnoxReactorBlockEntity) level.getBlockEntity(pos);
        try {
            for (int pass = 0; pass < 2; pass++) {
                data.setGameTime(1999 + pass * 20);
                pipe(level, water, HbmFluids.WATER);
                pipe(level, gas, HbmFluids.CARBONDIOXIDE);
                ZirnoxReactorBlockEntity.serverTick(level, pos, reactor.getBlockState(), reactor);
                equal(0, HbmFluidNodespace.getNetworkReceiverCount(level, water, HbmFluids.WATER), "no early input");
                data.setGameTime(2000 + pass * 20);
                ZirnoxReactorBlockEntity.serverTick(level, pos, reactor.getBlockState(), reactor);
                equal(1, HbmFluidNodespace.getNetworkReceiverCount(level, water, HbmFluids.WATER), "water pass " + pass);
                equal(1, HbmFluidNodespace.getNetworkReceiverCount(level, gas, HbmFluids.CARBONDIOXIDE), "CO2 pass " + pass);
                level.removeBlock(water, false);
                level.removeBlock(gas, false);
                HbmFluidNodespace.rebuildChanged(level);
            }
        } finally {
            data.setGameTime(time);
            level.removeBlock(water, false);
            level.removeBlock(gas, false);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "zirnoxStablePorts")
    public static void zirnoxSingleOutputStillRenewsAndRetiresChangedPorts(GameTestHelper helper) {
        var level = helper.getLevel();
        var origin = zirnoxTestPos(helper, 286780, 130024);
        var east = origin.east(3).above();
        var west = origin.west(3).above();
        var steam = HbmFluids.SUPERHOTSTEAM;
        var tank = new HbmFluidTank(steam, 8000);
        var sender = new Tanks(tank);
        var tracker = new HbmFluidPortSubscriptionTracker();
        var offset = new BlockPos.MutableBlockPos(3, 1, 0);
        var ports = new ArrayList<>(List.of(new HbmFluidUtil.FluidPort(offset, Direction.EAST)));
        try {
            pipe(level, east, steam);
            pipe(level, west, steam);
            tank.setFill(400);
            tracker.refreshProviderAfterDirectTransfer(level, origin, ports, tank, sender);
            tracker.refreshProviderAfterDirectTransfer(level, origin, ports, tank, sender);
            equal(1, HbmFluidNodespace.getNetworkProviderCount(level, east, steam), "stable output has one owner");
            level.removeBlock(east, false);
            pipe(level, east, steam);
            tracker.refreshProviderAfterDirectTransfer(level, origin, ports, tank, sender);
            equal(1, HbmFluidNodespace.getNetworkProviderCount(level, east, steam), "new pipe at same position");
            tank.withPressure(1).setFill(400);
            tracker.refreshProviderAfterDirectTransfer(level, origin, ports, tank, sender);
            check(tracker.getTrackedProviderKeys().equals(java.util.Set.of(
                    new HbmFluidPortSubscriptionTracker.ProviderKey(steam, 1))), "pressure snapshot changes");
            offset.set(-3, 1, 0);
            check(tracker.getTrackedProviderPorts().get(0).connectorPos(origin).equals(east), "immutable old offset");
            ports.set(0, new HbmFluidUtil.FluidPort(offset, Direction.WEST));
            tracker.refreshProviderAfterDirectTransfer(level, origin, ports, tank, sender);
            equal(0, HbmFluidNodespace.getNetworkProviderCount(level, east, steam), "old facing detached");
            equal(1, HbmFluidNodespace.getNetworkProviderCount(level, west, steam), "new facing attached");
            tank.setTankType(HbmFluids.WATER);
            tank.setFill(50);
            tracker.refreshProviderAfterDirectTransfer(level, origin, ports, tank, sender);
            equal(0, HbmFluidNodespace.getNetworkProviderCount(level, west, steam), "changed type detached steam");
            tank.setTankType(steam);
            tank.setFill(400);
            tracker.refreshProviderAfterDirectTransfer(level, origin, ports, tank, sender);
            tank.setFill(0);
            tracker.refreshProviderAfterDirectTransfer(level, origin, ports, tank, sender);
            tracker.refreshProviderAfterDirectTransfer(level, origin, ports, tank, sender);
            equal(0, HbmFluidNodespace.getNetworkProviderCount(level, west, steam), "empty tank stays detached");
            tank.setFill(400);
            tracker.refreshProviderAfterDirectTransfer(level, origin, ports, tank, sender);
            tracker.refreshProviderAfterDirectTransfer(level, origin, ports, tank, sender);
            equal(1, HbmFluidNodespace.getNetworkProviderCount(level, west, steam), "refilled tank reattaches");
            tracker.detachAllTracked(level, origin, null, sender);
            equal(0, HbmFluidNodespace.getNetworkProviderCount(level, west, steam), "unload uses latest ports");
        } finally {
            tracker.detachAllTracked(level, origin, null, sender);
            level.removeBlock(east, false);
            level.removeBlock(west, false);
            HbmFluidNodespace.rebuildChanged(level);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "zirnoxStablePorts")
    public static void zirnoxInputTrackingRetiresChangedTanksAndOffsets(GameTestHelper helper) {
        var level = helper.getLevel();
        var origin = zirnoxTestPos(helper, 286820, 130024);
        var east = origin.east(3).above();
        var west = origin.west(3).above();
        var tank = new HbmFluidTank(HbmFluids.WATER, 8000);
        var receiver = new Tanks(tank);
        var tanks = receiver.getReceivingTanks();
        var tracker = new HbmFluidPortSubscriptionTracker();
        var offset = new BlockPos.MutableBlockPos(3, 1, 0);
        var ports = new ArrayList<>(List.of(new HbmFluidUtil.FluidPort(offset, Direction.EAST)));
        try {
            pipe(level, east, HbmFluids.WATER);
            pipe(level, west, HbmFluids.WATER);
            tracker.refreshReceiverNoReport(level, origin, ports, tanks, receiver);
            tracker.refreshReceiverNoReport(level, origin, ports, tanks, receiver);
            equal(1, HbmFluidNodespace.getNetworkReceiverCount(level, east, HbmFluids.WATER), "single receiver");
            offset.set(-3, 1, 0);
            ports.set(0, new HbmFluidUtil.FluidPort(offset, Direction.WEST));
            tracker.refreshReceiverNoReport(level, origin, ports, tanks, receiver);
            equal(0, HbmFluidNodespace.getNetworkReceiverCount(level, east, HbmFluids.WATER), "old input detached");
            equal(1, HbmFluidNodespace.getNetworkReceiverCount(level, west, HbmFluids.WATER), "new input joined");
            tank.setTankType(HbmFluids.CARBONDIOXIDE);
            tracker.refreshReceiverNoReport(level, origin, ports, tanks, receiver);
            equal(0, HbmFluidNodespace.getNetworkReceiverCount(level, west, HbmFluids.WATER), "changed input type");
            level.removeBlock(west, false);
            pipe(level, west, HbmFluids.CARBONDIOXIDE);
            tracker.refreshReceiverNoReport(level, origin, ports, tanks, receiver);
            equal(1, HbmFluidNodespace.getNetworkReceiverCount(level, west, HbmFluids.CARBONDIOXIDE), "new gas pipe");
            ports.clear();
            tracker.refreshReceiverNoReport(level, origin, ports, tanks, receiver);
            equal(0, HbmFluidNodespace.getNetworkReceiverCount(level, west, HbmFluids.CARBONDIOXIDE), "no ports");
            check(tracker.getTrackedReceiverPorts().isEmpty(), "no stale input offsets");
        } finally {
            tracker.detachAllTracked(level, origin, receiver, null);
            level.removeBlock(east, false);
            level.removeBlock(west, false);
            HbmFluidNodespace.rebuildChanged(level);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "zirnoxSteamRemainder")
    public static void zirnoxDirectSteamKeepsOrderAndPublishesOnlyTheRemainder(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = zirnoxTestPos(helper, 286862, 130024);
        var duct = pos.east(3).above();
        var first = pos.east(3).above(3);
        var second = pos.west(3).above();
        var steam = HbmFluids.SUPERHOTSTEAM;
        placeZirnoxStructure(level, pos, ModBlocks.REACTOR_ZIRNOX.get(), Direction.NORTH);
        var host = (ZirnoxReactorBlockEntity) level.getBlockEntity(pos);
        try {
            pipe(level, duct, steam);
            for (var p : List.of(first, second)) {
                level.setBlock(p, ModBlocks.BARREL_STEEL.get().defaultBlockState(), Block.UPDATE_ALL);
                var barrel = (FluidBarrelBlockEntity) level.getBlockEntity(p);
                barrel.setIdentifiedType(steam);
                barrel.setMode(FluidTankBlockEntity.MODE_INPUT);
            }
            var a = (FluidBarrelBlockEntity) level.getBlockEntity(first);
            var b = (FluidBarrelBlockEntity) level.getBlockEntity(second);
            var supply = host.getSteamTank();
            // Barrels have no speed limit. Leave a known amount of headroom in each.
            int capacity = a.getTank().getMaxFill();
            a.getTank().setFill(capacity - 37);
            supply.setFill(44);
            ZirnoxReactorBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            equal(capacity, a.getTank().getFill(), "first eligible receiver has priority");
            equal(7, b.getTank().getFill(), "second receives remainder");
            equal(0, supply.getFill(), "empty after direct delivery");
            equal(0, HbmFluidNodespace.getNetworkProviderCount(level, duct, steam), "no transient provider retained");
            var idleNetwork = HbmFluidNodespace.getNode(level, duct, steam).getFluidNet();
            a.getTank().setFill(0);
            for (int tick = 0; tick < 4; tick++) {
                supply.setFill(17);
                ZirnoxReactorBlockEntity.serverTick(level, pos, host.getBlockState(), host);
                check(HbmFluidNodespace.getNode(level, duct, steam).getFluidNet() == idleNetwork,
                        "direct-only output must not rebuild the idle duct");
                equal(0, supply.getFill(), "repeated delivery debits once");
            }
            equal(68, a.getTank().getFill(), "four small deliveries reached the first barrel");
            equal(7, b.getTank().getFill(), "no duplicate delivery to the second barrel");
            a.getTank().setFill(capacity - 37);
            b.getTank().setFill(capacity - 52);
            supply.setFill(120);
            ZirnoxReactorBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            equal(capacity, a.getTank().getFill(), "first receiver full");
            equal(capacity, b.getTank().getFill(), "second receiver full");
            equal(31, supply.getFill(), "only unaccepted steam remains for the duct");
            equal(1, HbmFluidNodespace.getNetworkProviderCount(level, duct, steam), "remainder offered immediately");
            var sink = new HbmFluidTank(steam, 1000);
            var receiver = new Tanks(sink);
            var network = HbmFluidNodespace.getNode(level, duct, steam).getFluidNet();
            network.addReceiver(receiver);
            try {
                equal(31, network.update(), "only the remaining steam transfers through the network");
                equal(31, sink.getFill(), "duct delivery matched");
            } finally {
                network.removeReceiver(receiver);
            }
            ZirnoxReactorBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            equal(0, HbmFluidNodespace.getNetworkProviderCount(level, duct, steam), "network drain retires provider");
        } finally {
            for (var p : List.of(first, second)) {
                if (level.getBlockEntity(p) instanceof FluidBarrelBlockEntity barrel) barrel.getTank().setFill(0);
                level.removeBlock(p, false);
            }
            level.removeBlock(duct, false);
            level.removeBlock(pos, false);
            HbmFluidNodespace.rebuildChanged(level);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "zirnoxSatellite")
    public static void zirnoxHotBranchOwnsRayScanEvent(GameTestHelper helper) {
        var level = helper.getLevel();
        var data = (ServerLevelData) level.getLevelData();
        long time = level.getGameTime();
        var pos = zirnoxTestPos(helper, 286900, 130000);
        level.getChunkAt(pos);
        var state = ModBlocks.REACTOR_ZIRNOX.get().defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        var reactor = (ZirnoxReactorBlockEntity) level.getBlockEntity(pos);
        var scan = new SatelliteRayScan();
        scan.targetX = pos.getX();
        scan.targetZ = pos.getZ();
        try {
            data.setGameTime(time - time % 100);
            scan.onCommandImpl(level, "survey");
            scan.onCommandImpl(level, "count");
            int initial = Integer.parseInt(scan.tx);
            reactor.toggle();
            ZirnoxReactorBlockEntity.serverTick(level, pos, state, reactor);
            scan.onCommandImpl(level, "survey");
            scan.onCommandImpl(level, "count");
            equal(initial, Integer.parseInt(scan.tx), "cold empty powered reactor has no ray event");
            var disk = reactor.saveWithoutMetadata();
            disk.putBoolean("isOn", false);
            disk.putInt("heat", 10);
            reactor.load(disk);
            ZirnoxReactorBlockEntity.serverTick(level, pos, state, reactor);
            equal(0, reactor.getHeat(), "final residual heat dissipated");
            scan.onCommandImpl(level, "survey");
            scan.onCommandImpl(level, "count");
            equal(initial + 1, Integer.parseInt(scan.tx), "hot branch reports even when turned off");
            scan.onCommandImpl(level, "getinfo", Integer.toString(initial + 1));
            check(SatelliteRayScan.RayEvent.INFO_NUCLEAR.equals(scan.tx), "source emission type");
        } finally {
            data.setGameTime(time);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "zirnoxRemnant")
    public static void zirnoxDestroyedCellsScheduleLocalGasAndAcceptFoam(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = zirnoxTestPos(helper, 287000, 130000);
        placeZirnoxStructure(level, pos, ModBlocks.ZIRNOX_DESTROYED.get(), Direction.NORTH);
        var core = (ZirnoxDestroyedBlockEntity) level.getBlockEntity(pos);
        var surface = pos.east(2).above();
        var above = surface.above();
        try {
            for (BlockPos p : BlockPos.betweenClosed(pos.offset(-2, 0, -2), pos.offset(2, 1, 2))) {
                check(level.getBlockTicks().hasScheduledTick(p, level.getBlockState(p).getBlock()),
                        "remnant cell lacks its own scheduled update at " + p.subtract(pos));
            }
            var cell = level.getBlockState(surface);
            // First 1/10 draw misses and the second succeeds with this seed.
            cell.tick(level, surface, RandomSource.create(3L));
            check(level.getBlockState(above).is(ModBlocks.GAS_MELTDOWN.get()), "second gas draw above surface");
            for (var foam : List.of(ModBlocks.FOAM_LAYER.get(), ModBlocks.BLOCK_FOAM.get())) {
                check(foam.defaultBlockState().canSurvive(level, above), "foam can rest on owned remnant dummy");
                level.setBlock(above, foam.defaultBlockState(), Block.UPDATE_ALL);
                core.setOnFire(true);
                cell.tick(level, surface, RandomSource.create(18L));
                check(!core.isOnFire(), "foam on surface must extinguish owning core");
                check(level.getBlockState(above).is(foam), "foam remains intact");
            }
        } finally {
            level.removeBlock(above, false);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "zirnoxBurnup")
    public static void zirnoxRodLifetimePersistsAtEquilibriumAndCannotBeRepaired(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = zirnoxTestPos(helper, 287100, 130000);
        var chunk = level.getChunkAt(pos);
        var state = ModBlocks.REACTOR_ZIRNOX.get().defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        var reactor = (ZirnoxReactorBlockEntity) level.getBlockEntity(pos);
        var rod = new ItemStack(ModItems.ZIRNOX_ROD_ITEMS.get(0).get());
        try {
            var disk = reactor.saveWithoutMetadata();
            disk.putBoolean("isOn", true);
            disk.putInt("heat", 890);
            disk.putInt("pressure", 32920);
            reactor.load(disk);
            reactor.getCarbonDioxideTank().setFill(16000);
            reactor.getWaterTank().setFill(1000);
            reactor.getItems().setStackInSlot(0, rod);
            chunk.setUnsaved(false);
            ZirnoxReactorBlockEntity.serverTick(level, pos, state, reactor);
            equal(890, reactor.getHeat(), "heat produced and removed cancel");
            equal(32920, reactor.getPressure(), "pressure is unchanged");
            equal(1, com.hbm.items.machine.ItemZirnoxRod.getLifeTime(rod), "lifetime advanced in place");
            check(chunk.isUnsaved(), "in-place fuel burnup must dirty an otherwise steady chunk");
            var fresh = new ZirnoxReactorBlockEntity(pos, state);
            fresh.load(reactor.saveWithoutMetadata());
            equal(1, com.hbm.items.machine.ItemZirnoxRod.getLifeTime(fresh.getItems().getStackInSlot(0)), "saved burnup");
            check(!rod.getItem().isRepairable(rod), "fuel burnup cannot be undone by crafting repair");
            check(rod.isBarVisible() && rod.getDamageValue() == 1, "burnup indicator survives disabled repairs");
            var crafting = new CraftingMenu(0, FakePlayerFactory.getMinecraft(level).getInventory());
            var grid = (CraftingContainer) crafting.getSlot(1).container;
            grid.setItem(0, rod.copy());
            grid.setItem(1, rod.copy());
            var repair = (CraftingRecipe) level.getRecipeManager().byKey(new ResourceLocation("minecraft", "repair_item"))
                    .orElseThrow();
            check(!repair.matches(grid, level), "two used rods must not produce a fresh one");
            var stone = new net.minecraft.world.inventory.GrindstoneMenu(0,
                    FakePlayerFactory.getMinecraft(level).getInventory());
            check(!stone.getSlot(0).mayPlace(rod), "grindstone cannot erase lifetime");
            var invalid = rod.copy();
            invalid.getOrCreateTag().putInt("life", -1);
            check(Float.isFinite(HazardRegistry.getHazardLevel(invalid, HazardType.RADIATION)),
                    "invalid negative lifetime must not poison the radiation calculation");
            equal(1, com.hbm.items.machine.ItemZirnoxRod.getLifeTime(invalid), "fall back to mirrored damage");
            invalid.getOrCreateTag().putInt("life", Integer.MAX_VALUE);
            com.hbm.items.machine.ItemZirnoxRod.incrementLifeTime(invalid);
            equal(Integer.MAX_VALUE, com.hbm.items.machine.ItemZirnoxRod.getLifeTime(invalid), "no lifetime wraparound");
        } finally {
            reactor.getItems().setStackInSlot(0, ItemStack.EMPTY);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "zirnoxRecipeSync")
    public static void zirnoxRecipeReloadAndWirePreserveActiveProducts(GameTestHelper helper) {
        var level = helper.getLevel();
        var manager = level.getRecipeManager();
        var recipes = manager.getAllRecipesFor(ModRecipes.ZIRNOX.type().get());
        equal(12, recipes.size(), "eleven rods and one immediate action");
        var serializer = ModRecipes.ZIRNOX.serializer().get();
        var wire = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
            for (var recipe : recipes) {
                serializer.toNetwork(wire, recipe);
                var other = serializer.fromNetwork(recipe.id(), wire);
                check(other != null && other.input() == recipe.input()
                        && ItemStack.isSameItemSameTags(recipe.output().representativeStack(),
                        other.output().representativeStack()), "Zirnox recipe sync " + recipe.id());
                equal(0, wire.readableBytes(), "no extra recipe bytes");
            }
        } finally {
            wire.release();
        }

        var pos = zirnoxTestPos(helper, 287200, 130000);
        var state = ModBlocks.REACTOR_ZIRNOX.get().defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        var host = (ZirnoxReactorBlockEntity) level.getBlockEntity(pos);
        var old = List.copyOf(manager.getRecipes());
        var rod = new ItemStack(ModItems.ZIRNOX_ROD_ITEMS.get(0).get());
        var breeder = new ItemStack(ModItems.ZIRNOX_ROD_ITEMS.get(2).get());
        var map = ZirnoxFuelRuntime.recipes(manager);
        try {
            check(map == ZirnoxFuelRuntime.recipes(manager), "unchanged recipes share a read-only index");
            var original = map.get(rod.getItem());
            var firstChoice = new ZirnoxRecipe(new ResourceLocation(HbmNtm.MOD_ID, "001_zirnox_override"),
                    rod.getItem(), HbmItemOutput.of(new ItemStack(Items.DIAMOND)));
            manager.replaceRecipes(List.of(original, firstChoice));
            check(ZirnoxFuelRuntime.recipes(manager).get(rod.getItem()) == firstChoice,
                    "additional lower ID wins even when the old recipe still exists");
            var sameId = new ZirnoxRecipe(firstChoice.id(), rod.getItem(), HbmItemOutput.of(new ItemStack(Items.GOLD_INGOT)));
            manager.replaceRecipes(List.of(original, sameId));
            check(ZirnoxFuelRuntime.recipes(manager).get(rod.getItem()) == sameId,
                    "same manager, tick, IDs and count can carry a new product");
            manager.replaceRecipes(List.of());
            check(ZirnoxFuelRuntime.recipes(manager).isEmpty(), "removing every mapping clears the index");
            manager.replaceRecipes(List.of(map.get(breeder.getItem())));
            host.getItems().setStackInSlot(0, rod);
            host.getItems().setStackInSlot(1, breeder);
            host.getItems().setStackInSlot(2, new ItemStack(ModItems.METEORITE_SWORD_BRED.get()));
            host.toggle();
            ZirnoxReactorBlockEntity.serverTick(level, pos, state, host);
            equal(0, host.getHeat(), "no recipe means no heat");
            equal(0, com.hbm.items.machine.ItemZirnoxRod.getLifeTime(rod), "unmapped rod untouched");
            equal(0, com.hbm.items.machine.ItemZirnoxRod.getLifeTime(breeder), "unmapped neighbour is inert");
            check(host.getItems().getStackInSlot(2).is(ModItems.METEORITE_SWORD_BRED.get()), "no irradiation fallback");
            var replacement = new ItemStack(Items.EMERALD);
            replacement.getOrCreateTag().putInt("fixture", 42);
            manager.replaceRecipes(List.of(new ZirnoxRecipe(map.get(rod.getItem()).id(), rod.getItem(),
                    HbmItemOutput.of(replacement))));
            var display = ZirnoxFuelRuntime.displayRods(manager);
            equal(1, display.size(), "display follows current recipe set");
            check(ItemStack.isSameItemSameTags(replacement, display.get(0).product()), "display replacement");
            display.get(0).product().shrink(1);
            com.hbm.items.machine.ItemZirnoxRod.setLifeTime(rod, rod.getMaxDamage());
            ZirnoxReactorBlockEntity.serverTick(level, pos, state, host);
            check(ItemStack.isSameItemSameTags(replacement, host.getItems().getStackInSlot(0)), "live replacement");
        } finally {
            manager.replaceRecipes(old);
            for (int i = 0; i < 3; i++) host.getItems().setStackInSlot(i, ItemStack.EMPTY);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    private static ItemStack craftZirnox(ServerLevel level, CraftingContainer grid, String name) {
        var recipe = (CraftingRecipe) level.getRecipeManager()
                .byKey(new ResourceLocation(HbmNtm.MOD_ID, "zirnox/" + name)).orElseThrow();
        grid.clearContent();
        for (int i = 0; i < recipe.getIngredients().size(); i++) {
            var ingredient = recipe.getIngredients().get(i);
            if (!ingredient.isEmpty()) {
                var alternatives = ingredient.getItems();
                check(alternatives.length > 0 && !alternatives[0].is(Items.BARRIER), "unresolved " + name + " slot " + i);
                grid.setItem(i, alternatives[0].copy());
            }
        }
        check(recipe.matches(grid, level), "working crafting recipe " + name);
        return recipe.assemble(grid, level.registryAccess());
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "zirnoxCrafting")
    public static void zirnoxAssemblyRodsCraftAndRecycleThroughFuelPool(GameTestHelper helper) {
        var level = helper.getLevel();
        var manager = level.getRecipeManager();
        var assembly = (GenericMachineRecipe) manager
                .byKey(new ResourceLocation(HbmNtm.MOD_ID, "assembly_machine/zirnox_reactor")).orElseThrow();
        equal(600, assembly.getDuration(), "assembly ticks");
        equal(100, assembly.getPower(), "assembly HE per tick");
        var input = new net.minecraft.world.SimpleContainer(7);
        int[] amounts = {4, 8, 8, 16, 16, 16, 4};
        for (int i = 0; i < amounts.length; i++) {
            var options = assembly.getItemInputs().get(i).displayStacks();
            check(!options.isEmpty() && !options.get(0).is(Items.BARRIER), "assembly input " + i);
            equal(amounts[i], options.get(0).getCount(), "assembly material count " + i);
            input.setItem(i, options.get(0));
        }
        check(assembly.matchesItemInputs(input) && assembly.getItemOutputs().get(0)
                .is(ModBlocks.REACTOR_ZIRNOX.get().asItem()), "reactor assembly");
        var menu = new CraftingMenu(0, FakePlayerFactory.getMinecraft(level).getInventory());
        var grid = (CraftingContainer) menu.getSlot(1).container;
        var empty = craftZirnox(level, grid, "rod_zirnox_empty");
        check(empty.is(ModItems.legacyItem("rod_zirnox_empty").get()) && empty.getCount() == 4, "four empty rods");
        equal(64, empty.getMaxStackSize(), "empty stack size");
        var products = ZirnoxFuelRuntime.recipes(manager);
        String[] names = {"natural_uranium_fuel", "uranium_fuel", "th232", "thorium_fuel", "mox_fuel",
                "plutonium_fuel", "u233_fuel", "u235_fuel", "les_fuel", "lithium", "zfb_mox"};
        String[] wastes = {"natural_uranium", "uranium", "", "thorium", "mox", "plutonium",
                "u233", "u235", "schrabidium", "", "zfb_mox"};
        for (int i = 0; i < names.length; i++) {
            String name = "rod_zirnox_" + names[i];
            var stack = craftZirnox(level, grid, name);
            check(stack.is(ModItems.ZIRNOX_ROD_ITEMS.get(i).get()) && stack.getCount() == 1, name);
            equal(1, stack.getMaxStackSize(), "loaded rod " + name);
            var product = products.get(stack.getItem()).output().representativeStack();
            if (names[i].equals("th232")) {
                check(product.is(ModItems.legacyItem("rod_zirnox_thorium_fuel").get()), "thorium breeding");
                continue;
            }
            check(product.getCraftingRemainingItem().is(empty.getItem()), "empty casing " + name);
            if (names[i].equals("lithium")) {
                check(product.is(ModItems.legacyItem("rod_zirnox_tritium").get()), "tritium breeding");
                equal(1, product.getMaxStackSize(), "tritium stack size");
                continue;
            }
            check(product.is(ModItems.legacyItem(name + "_depleted").get()), "depleted " + name);
            equal(64, product.getMaxStackSize(), "depleted stack size " + name);
            String waste = "waste_" + wastes[i];
            var recipe = (CraftingRecipe) manager.byKey(new ResourceLocation(HbmNtm.MOD_ID,
                    "zirnox/" + waste + "_from_depleted_rod")).orElseThrow();
            grid.clearContent();
            grid.setItem(0, product.copyWithCount(2));
            check(recipe.matches(grid, level), "recycling " + name);
            var remains = recipe.getRemainingItems(grid).get(0);
            check(remains.is(empty.getItem()) && remains.getCount() == 1, "one casing per craft " + name);
            var hot = recipe.assemble(grid, level.registryAccess());
            check(hot.is(ModItems.legacyItem(waste).get()) && hot.getCount() == 2, "two waste " + name);
            equal(1, hot.getDamageValue(), "fresh waste must be hot " + name);
            var cold = FuelPoolRecipes.cool(level, hot);
            check(cold.is(hot.getItem()) && cold.getDamageValue() == 0
                    && !FuelPoolRecipes.isInput(level, cold), "one cooling step " + name);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "zirnoxPurex")
    public static void zirnoxPurexAcceptsOnlyColdWasteIncludingRenamedStacks(GameTestHelper helper) {
        var manager = helper.getLevel().getRecipeManager();
        for (String name : List.of("zirnoxnu", "zirnoxmeu", "zirnoxthmeu", "zirnoxmox", "zirnoxmep",
                "zirnoxheu233", "zirnoxheu235", "zirnoxles", "zirnoxzfbmox", "schrabzirnox")) {
            var recipe = (GenericMachineRecipe) manager.byKey(new ResourceLocation(HbmNtm.MOD_ID,
                    "purex/" + name)).orElseThrow();
            var waste = new ItemStack(recipe.getItemInputs().get(0).displayStacks().get(0).getItem());
            check(recipe.matchesItemInputs(new net.minecraft.world.SimpleContainer(waste)), "untagged cold " + name);
            waste.setHoverName(net.minecraft.network.chat.Component.literal("fixture"));
            waste.setDamageValue(1);
            check(!recipe.matchesItemInputs(new net.minecraft.world.SimpleContainer(waste)), "hot rejected " + name);
            var cold = FuelPoolRecipes.cool(helper.getLevel(), waste);
            check(cold.is(waste.getItem()) && cold.getDamageValue() == 0, "cooled " + name);
            cold.setHoverName(net.minecraft.network.chat.Component.literal("fixture"));
            check(recipe.matchesItemInputs(new net.minecraft.world.SimpleContainer(cold)), "renamed cold " + name);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "zirnoxFoundation")
    public static void zirnoxUpdatedContainerLayoutPreservesOldItemsAndRejectsWaterShift(GameTestHelper helper) {
        var player = FakePlayerFactory.getMinecraft(helper.getLevel());
        var pos = helper.absolutePos(new BlockPos(0, 5, 0));
        var state = ModBlocks.REACTOR_ZIRNOX.get().defaultBlockState();
        var oldHost = new ZirnoxReactorBlockEntity(pos, state);
        var water = new ItemStack(Items.WATER_BUCKET);
        water.getOrCreateTag().putString("layout", "water-input");
        var output = new ItemStack(Items.BUCKET, 3);
        output.getOrCreateTag().putString("layout", "co2-output");
        oldHost.getItems().setStackInSlot(25, water.copy());
        oldHost.getItems().setStackInSlot(26, output.copy());
        oldHost.getItems().setStackInSlot(27, new ItemStack(Items.BUCKET, 2));
        var oldTag = oldHost.saveWithFullMetadata();
        oldTag.remove("containerLayout");
        var host = new ZirnoxReactorBlockEntity(pos, state);
        host.load(oldTag);
        check(ItemStack.matches(output, host.getItems().getStackInSlot(25)), "old CO2 output remaps with count and NBT");
        check(ItemStack.matches(water, host.getItems().getStackInSlot(26)), "old water input retained for recovery");
        var reloaded = new ZirnoxReactorBlockEntity(pos, state);
        reloaded.load(host.saveWithFullMetadata());
        check(ItemStack.matches(output, reloaded.getItems().getStackInSlot(25)), "new layout does not remap twice");
        player.getInventory().clearContent();
        try {
            var menu = (com.hbm.ntm.menu.ZirnoxReactorMenu) reloaded.createMenu(1, player.getInventory(), player);
            equal(62, menu.slots.size(), "26 machine slots plus player inventory");
            check(reloaded.getItems().getStackInSlot(26).isEmpty() && reloaded.getItems().getStackInSlot(27).isEmpty(),
                    "retired container slots cleared after recovery");
            equal(1, player.getInventory().countItem(Items.WATER_BUCKET), "water input returned once");
            equal(2, player.getInventory().countItem(Items.BUCKET), "water output returned once");
            check(ItemStack.matches(output, menu.getSlot(25).getItem()), "CO2 return stays in visible output");
            check(!menu.getSlot(25).mayPlace(water), "CO2 output is take-only");
            player.getInventory().clearContent();
            player.getInventory().setItem(9, water.copy());
            check(menu.quickMoveStack(player, 26).isEmpty(), "water bucket Shift no longer targets machine");
            check(ItemStack.matches(water, player.getInventory().getItem(9)), "rejected Shift preserves bucket NBT");
            var rod = new ItemStack(ModItems.ZIRNOX_ROD_ITEMS.get(0).get());
            player.getInventory().setItem(9, rod.copy());
            menu.quickMoveStack(player, 26);
            check(ItemStack.matches(rod, reloaded.getItems().getStackInSlot(23)), "rod Shift still fills last rod slot first");
            menu.quickMoveStack(player, 25);
            check(reloaded.getItems().getStackInSlot(25).isEmpty(), "CO2 output Shift returns to player inventory");
            equal(3, player.getInventory().countItem(Items.BUCKET), "all CO2 return containers recovered");
        } finally {
            player.getInventory().clearContent();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "zirnoxFoundation")
    public static void zirnoxFoundationDisconnectsPortsButKeepsContainerSlots(GameTestHelper helper) {
        var level = helper.getLevel();
        var data = (ServerLevelData) level.getLevelData();
        long oldTime = level.getGameTime();
        var gravity = com.hbm.ntm.config.HbmCommonConfig.ENABLE_MACHINE_GRAVITY;
        boolean oldGravity = gravity.get();
        var pos = zirnoxTestPos(helper, 287308, 130008);
        int identity = (pos.getY() + pos.getZ() * 27_644_437) * 27_644_437 + pos.getX();
        // The test origin depends on batch placement. Keep foundation sampling off the fluid boundary.
        if (identity % 20 == 0) {
            pos = pos.east();
            identity++;
        }
        long first = 4000 + Math.floorMod(-(long) identity, 20);
        placeZirnoxStructure(level, pos, ModBlocks.REACTOR_ZIRNOX.get(), Direction.NORTH);
        var host = (ZirnoxReactorBlockEntity) level.getBlockEntity(pos);
        var proxy = level.getBlockEntity(pos.east(2).above());
        var port = pos.east(3).above();
        var steamPort = pos.west(3).above();
        try {
            gravity.set(true);
            for (int i = 0; i < 9; i++) {
                level.setBlock(host.getFloorPosFromIndex(i), (i == 1 ? Blocks.DIRT : Blocks.STONE).defaultBlockState(),
                        Block.UPDATE_ALL);
            }
            pipe(level, port, HbmFluids.WATER);
            pipe(level, steamPort, HbmFluids.SUPERHOTSTEAM);
            data.setGameTime(4000);
            ZirnoxReactorBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            equal(1, HbmFluidNodespace.getNetworkReceiverCount(level, port, HbmFluids.WATER), "connected");
            var capability = proxy.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.EAST);
            var cached = capability.orElseThrow(AssertionError::new);
            var offer = HbmFluidForgeMappings.toForge(HbmFluids.WATER, 17);
            equal(17, cached.fill(offer, FluidAction.SIMULATE), "initial water input");
            for (int i = 0; i < 10; i++) {
                data.setGameTime(first + i * 20);
                if (i == 8) host.getSteamTank().setFill(50);
                ZirnoxReactorBlockEntity.serverTick(level, pos, host.getBlockState(), host);
                check(host.isTilted() == (i == 9), "tilt boundary at sample " + i);
                if (i == 8) equal(1, HbmFluidNodespace.getNetworkProviderCount(level, steamPort, HbmFluids.SUPERHOTSTEAM),
                        "first steam between receiver refreshes is offered immediately");
            }
            check(host.getBlockState().getValue(com.hbm.ntm.block.ZirnoxReactorBlock.TILTED), "tilt render state");
            equal(0, HbmFluidNodespace.getNetworkReceiverCount(level, port, HbmFluids.WATER), "immediate disconnect");
            equal(0, HbmFluidNodespace.getNetworkProviderCount(level, steamPort, HbmFluids.SUPERHOTSTEAM),
                    "off-boundary steam provider must disconnect on tilt");
            equal(0, cached.fill(offer, FluidAction.EXECUTE), "cached proxy cannot bypass tilt");
            check(cached.drain(10, FluidAction.EXECUTE).isEmpty(), "no tilted steam drain");
            check(!proxy.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.EAST).isPresent(), "tilted proxy closed");
            // TileEntityProxyCombo still passes adjacent, direct MK2 pushes through to the receiving tanks.
            var nativeInput = (HbmFluidReceiver) proxy;
            equal(32000, nativeInput.getDemand(HbmFluids.WATER, 0), "direct native input remains distinct from ducts");
            equal(0, nativeInput.transferFluid(HbmFluids.WATER, 0, 17), "adjacent MK2 push remains accepted");
            equal(17, host.getWaterTank().getFill(), "native transfer credits core once");

            var gas = HbmFluidContainerRegistry.getContainers(HbmFluids.CARBONDIOXIDE).stream()
                    .filter(entry -> !entry.emptyContainer().isEmpty() && entry.content() <= 16000)
                    .findFirst().orElseThrow();
            host.getItems().setStackInSlot(24, gas.copyFullContainer());
            host.getItems().setStackInSlot(25, new ItemStack(Items.WATER_BUCKET));
            host.getItems().setStackInSlot(26, new ItemStack(Items.WATER_BUCKET));
            data.setGameTime(first + 181);
            ZirnoxReactorBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            equal(0, host.getCarbonDioxideTank().getFill(), "blocked CO2 return forbids debit");
            equal(17, host.getWaterTank().getFill(), "water supplied through ports only");
            check(host.getItems().getStackInSlot(25).is(Items.WATER_BUCKET), "CO2 output does not consume water bucket");
            check(host.getItems().getStackInSlot(26).is(Items.WATER_BUCKET), "unused backing slot is not processed");
            host.getItems().setStackInSlot(25, ItemStack.EMPTY);
            data.setGameTime(first + 182);
            ZirnoxReactorBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            equal(gas.content(), host.getCarbonDioxideTank().getFill(), "CO2 slot while tilted");
            check(host.getItems().getStackInSlot(25).is(gas.emptyContainer().getItem()), "CO2 container returned");

            level.setBlock(host.getFloorPosFromIndex(1), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            for (int i = 10; i <= 18; i++) {
                data.setGameTime(first + i * 20);
                ZirnoxReactorBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            }
            check(!host.isTilted(), "nine valid samples restore reactor");
            equal(0, HbmFluidNodespace.getNetworkReceiverCount(level, port, HbmFluids.WATER), "no early renewal");
            equal(1, HbmFluidNodespace.getNetworkProviderCount(level, steamPort, HbmFluids.SUPERHOTSTEAM),
                    "steam provider resumes independently of receiver clock");
            data.setGameTime(4380);
            ZirnoxReactorBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            equal(1, HbmFluidNodespace.getNetworkReceiverCount(level, port, HbmFluids.WATER), "world-clock renewal");
            var fresh = proxy.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.EAST).orElseThrow(AssertionError::new);
            equal(17, fresh.fill(offer, FluidAction.EXECUTE), "proxy fills again after repair");
            var outlet = pos.west(3).above(3);
            level.setBlock(outlet, ModBlocks.BARREL_STEEL.get().defaultBlockState(), Block.UPDATE_ALL);
            try {
                var barrel = (FluidBarrelBlockEntity) level.getBlockEntity(outlet);
                barrel.setIdentifiedType(HbmFluids.SUPERHOTSTEAM);
                barrel.setMode(FluidTankBlockEntity.MODE_INPUT);
                data.setGameTime(4381);
                ZirnoxReactorBlockEntity.serverTick(level, pos, host.getBlockState(), host);
                equal(50, barrel.getTank().getFill(), "direct outlet receives steam once");
                equal(0, host.getSteamTank().getFill(), "direct transfer debits the core");
                equal(0, HbmFluidNodespace.getNetworkProviderCount(level, steamPort, HbmFluids.SUPERHOTSTEAM),
                        "empty direct output retires its duct provider immediately");
                barrel.getTank().setFill(0);
            } finally {
                level.removeBlock(outlet, false);
            }
            host.getSteamTank().setFill(50);
            data.setGameTime(4382);
            ZirnoxReactorBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            equal(1, HbmFluidNodespace.getNetworkProviderCount(level, steamPort, HbmFluids.SUPERHOTSTEAM),
                    "refilled output reattaches");
            for (int i = 24; i < 28; i++) host.getItems().setStackInSlot(i, ItemStack.EMPTY);
            level.removeBlock(pos, false);
            equal(0, HbmFluidNodespace.getNetworkProviderCount(level, steamPort, HbmFluids.SUPERHOTSTEAM),
                    "removal also detaches off-boundary steam");
            equal(0, HbmFluidNodespace.getNetworkReceiverCount(level, port, HbmFluids.WATER), "removal detaches water");
        } finally {
            gravity.set(oldGravity);
            data.setGameTime(oldTime);
            for (int i = 24; i < 28; i++) host.getItems().setStackInSlot(i, ItemStack.EMPTY);
            for (int i = 0; i < 9; i++) level.removeBlock(host.getFloorPosFromIndex(i), false);
            level.removeBlock(port, false);
            level.removeBlock(steamPort, false);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "zirnoxRemnantClock", timeoutTicks = 180)
    public static void zirnoxRemnantUpdatesExpireAndDoNotRepeat(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = zirnoxTestPos(helper, 5, 5);
        placeZirnoxStructure(level, pos, ModBlocks.ZIRNOX_DESTROYED.get(), Direction.EAST);
        helper.runAfterDelay(125, () -> {
            try {
                check(MultiblockHelper.isCoreLayoutComplete(level, pos), "remnant stays assembled");
                MultiblockHelper.fillLayout(level, pos, ModBlocks.zirnoxDestroyedLayout(Direction.EAST));
                for (BlockPos cell : BlockPos.betweenClosed(pos.offset(-2, 0, -2), pos.offset(2, 1, 2))) {
                    check(!level.getBlockTicks().hasScheduledTick(cell, level.getBlockState(cell).getBlock()),
                            "one-shot update must not repeat or restart on relink " + cell.subtract(pos));
                }
                helper.succeed();
            } catch (AssertionError failure) {
                helper.fail(failure.getMessage());
            } finally {
                level.removeBlock(pos, false);
                for (BlockPos gas : BlockPos.betweenClosed(pos.offset(-3, 2, -3), pos.offset(3, 6, 3))) {
                    if (level.getBlockState(gas).is(ModBlocks.GAS_MELTDOWN.get())) level.removeBlock(gas, false);
                }
            }
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "zirnoxCompleteFailure")
    public static void zirnoxCompleteMeltdownOwnsEverySurvivingCellAndDrop(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = zirnoxTestPos(helper, 287608, 130008);
        var facing = Direction.WEST;
        placeZirnoxStructure(level, pos, ModBlocks.REACTOR_ZIRNOX.get(), facing);
        var reactor = (ZirnoxReactorBlockEntity) level.getBlockEntity(pos);
        var area = new net.minecraft.world.phys.AABB(pos).inflate(10);
        try {
            reactor.getItems().setStackInSlot(3, new ItemStack(ModItems.ZIRNOX_ROD_ITEMS.get(1).get()));
            reactor.getWaterTank().setFill(30);
            reactor.setLegacyMeltdownHeat();
            ZirnoxReactorBlockEntity.serverTick(level, pos, reactor.getBlockState(), reactor);
            check(reactor.isRemoved() && reactor.getItems().getStackInSlot(3).isEmpty(), "old core retired empty");
            check(level.getBlockEntity(pos) instanceof ZirnoxDestroyedBlockEntity remnant && remnant.isOnFire(),
                    "burning remnant survives");
            var state = level.getBlockState(pos);
            check(state.getValue(HorizontalMachineBlock.FACING) == facing, "facing kept");
            check(MultiblockHelper.isCoreLayoutComplete(level, pos), "new layout complete");
            for (var offset : ModBlocks.zirnoxLayout(facing).offsets()) {
                var cell = pos.offset(offset);
                if (offset.getY() > 1) {
                    check(!(level.getBlockEntity(cell) instanceof MultiblockDummyBlockEntity), "old tower removed");
                } else {
                    check(pos.equals(MultiblockHelper.resolveCorePos(level, cell)), "ownership " + offset);
                    check(level.getBlockTicks().hasScheduledTick(cell, level.getBlockState(cell).getBlock()),
                            "remnant placement scheduled " + offset);
                }
                check(!level.getBlockState(cell).is(Blocks.FIRE), "legacy explosion does not ignite cells");
            }
            check(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area).stream()
                    .noneMatch(entity -> ZirnoxFuelRuntime.isRod(entity.getItem())), "no duplicated fuel drops");
            var debris = level.getEntitiesOfClass(com.hbm.ntm.entity.projectile.ZirnoxDebrisEntity.class, area);
            int[] counts = new int[6];
            for (var entity : debris) counts[entity.getDebrisType().ordinal()]++;
            check(java.util.Arrays.equals(counts, new int[] {20, 10, 10, 10, 20, 2}), "all source debris types");
            var totals = new java.util.HashMap<String, Integer>();
            for (var drop : Block.getDrops(state, level, pos, level.getBlockEntity(pos), null,
                    new ItemStack(Items.DIAMOND_PICKAXE))) {
                totals.merge(com.hbm.ntm.util.HbmRegistryUtil.itemKey(drop.getItem()).getPath(), drop.getCount(), Integer::sum);
            }
            check(totals.equals(java.util.Map.of("concrete_smooth", 6, "pipes_steel", 4, "steel_grate", 2,
                    "debris_metal", 6, "debris_graphite", 2, "fallout", 4)), "remnant drops " + totals);
        } finally {
            for (var debris : level.getEntitiesOfClass(com.hbm.ntm.entity.projectile.ZirnoxDebrisEntity.class, area)) {
                debris.discard();
            }
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "zirnoxAllNeighbours")
    public static void zirnoxPhysicalBurnupAndAllNeighboursMatchLegacy(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = zirnoxTestPos(helper, 287808, 130008);
        var state = ModBlocks.REACTOR_ZIRNOX.get().defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        var host = (ZirnoxReactorBlockEntity) level.getBlockEntity(pos);
        try {
            int[] life = {250000, 200000, 20000, 200000, 165000, 175000, 150000, 165000, 150000, 20000, 50000};
            int[] heats = {30, 50, 0, 40, 75, 65, 100, 85, 150, 0, 35};
            var rods = ZirnoxFuelRuntime.displayRods(level.getRecipeManager());
            for (int i = 0; i < rods.size(); i++) {
                var entry = rods.get(i);
                var stack = entry.input();
                equal(life[i], stack.getMaxDamage(), "lifetime " + i);
                equal(heats[i], entry.heat(), "heat " + i);
                check(entry.breeding() == (i == 2 || i == 9), "breeder " + i);
                float base = HazardRegistry.getHazardLevel(stack, HazardType.RADIATION);
                float product = HazardRegistry.getHazardLevel(entry.product(), HazardType.RADIATION);
                check(product > 0.0F, "product radiation " + i);
                com.hbm.items.machine.ItemZirnoxRod.setLifeTime(stack, life[i] / 2);
                double expected = base + (product - base) * Math.pow(0.5D, 0.4D);
                check(Math.abs(HazardRegistry.getHazardLevel(stack, HazardType.RADIATION) - expected) < 0.001D,
                        "half-life dose " + i);
                com.hbm.items.machine.ItemZirnoxRod.setLifeTime(stack, life[i]);
                check(Math.abs(HazardRegistry.getHazardLevel(stack, HazardType.RADIATION) - product) < 0.001F,
                        "full burnup dose " + i);
            }
            // Legacy slot numbers interleave rows from the staggered 3x4 and 4x3 grids.
            int[] expected = {3,4,3,3,4,4,3, 4,5,4,4,5,5,4, 4,5,4,3,4,4,3, 3,4,3};
            int heat = 0;
            for (int i = 0; i < 24; i++) {
                host.getItems().setStackInSlot(i, new ItemStack(ModItems.ZIRNOX_ROD_ITEMS.get(0).get()));
                heat += expected[i] * 30;
            }
            host.toggle();
            ZirnoxReactorBlockEntity.serverTick(level, pos, state, host);
            equal(heat - 10, host.getHeat(), "all 24 contributions then passive cooling");
            for (int i = 0; i < 24; i++) {
                equal(expected[i], com.hbm.items.machine.ItemZirnoxRod.getLifeTime(host.getItems().getStackInSlot(i)),
                        "neighbour count " + i);
            }
            var first = host.getItems().getStackInSlot(0);
            com.hbm.items.machine.ItemZirnoxRod.setLifeTime(first, first.getMaxDamage());
            ZirnoxReactorBlockEntity.serverTick(level, pos, state, host);
            equal(7, com.hbm.items.machine.ItemZirnoxRod.getLifeTime(host.getItems().getStackInSlot(1)),
                    "later slot observes replacement of earlier rod within same tick");
            // The first rod burns for one step rather than three. Slots 1 and 7 lose one neighbour each.
            equal(2 * (heat - 10) - 4 * 30, host.getHeat(), "no surplus heat from the exhausted rod");
            equal(first.getMaxDamage() + 1, com.hbm.items.machine.ItemZirnoxRod.getLifeTime(first),
                    "retired stack records exactly the first step beyond its lifetime");
            for (int i = 0; i < 24; i++) host.getItems().setStackInSlot(i, ItemStack.EMPTY);
            int previous = host.getHeat();
            var almost = new ItemStack(ModItems.ZIRNOX_ROD_ITEMS.get(0).get());
            com.hbm.items.machine.ItemZirnoxRod.setLifeTime(almost, almost.getMaxDamage() - 1);
            host.getItems().setStackInSlot(0, almost);
            host.getItems().setStackInSlot(1, new ItemStack(almost.getItem()));
            host.getItems().setStackInSlot(7, new ItemStack(almost.getItem()));
            ZirnoxReactorBlockEntity.serverTick(level, pos, state, host);
            equal(previous + 4 * 30 - 10, host.getHeat(), "two steps before conversion, followed by two lone rods");
            equal(almost.getMaxDamage() + 1, com.hbm.items.machine.ItemZirnoxRod.getLifeTime(almost),
                    "multi-step conversion stops at max plus one");
            var corrupt = new ItemStack(almost.getItem());
            com.hbm.items.machine.ItemZirnoxRod.setLifeTime(corrupt, Integer.MAX_VALUE);
            host.getItems().setStackInSlot(0, corrupt);
            previous = host.getHeat();
            ZirnoxReactorBlockEntity.serverTick(level, pos, state, host);
            equal(previous + 3 * 30 - 10, host.getHeat(), "overdue rod takes only one final step");
            equal(Integer.MAX_VALUE, com.hbm.items.machine.ItemZirnoxRod.getLifeTime(corrupt), "no overflow");
            check(!ZirnoxFuelRuntime.isRod(host.getItems().getStackInSlot(0)), "overdue rod replaced");
        } finally {
            for (int i = 0; i < 24; i++) host.getItems().setStackInSlot(i, ItemStack.EMPTY);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "zirnoxDisk", timeoutTicks = 1200)
    public static void zirnoxFullStructuresResumeManualAndPoweredBurnupAfterChunkReload(GameTestHelper helper) {
        var level = helper.getLevel();
        var anchor = zirnoxTestPos(helper, 288128, 130000);
        var pos = new BlockPos((anchor.getX() & ~15) + 8, anchor.getY(), (anchor.getZ() & ~15) + 8);
        var manualPos = pos.above(16);
        var source = pos.east(3).above();
        var chunk = new net.minecraft.world.level.ChunkPos(pos);
        level.setChunkForced(chunk.x, chunk.z, true);
        placeZirnoxStructure(level, pos, ModBlocks.REACTOR_ZIRNOX.get(), Direction.NORTH);
        placeZirnoxStructure(level, manualPos, ModBlocks.REACTOR_ZIRNOX.get(), Direction.WEST);
        var powered = (ZirnoxReactorBlockEntity) level.getBlockEntity(pos);
        var manual = (ZirnoxReactorBlockEntity) level.getBlockEntity(manualPos);
        for (var host : List.of(powered, manual)) {
            host.getItems().setStackInSlot(0, new ItemStack(ModItems.ZIRNOX_ROD_ITEMS.get(0).get()));
        }
        level.setBlock(source, Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        manual.toggle();

        int[] phase = {0};
        helper.runAfterDelay(1150, () -> {
            level.setChunkForced(chunk.x, chunk.z, false);
            helper.fail("Zirnox natural reload stalled at phase " + phase[0]);
        });
        helper.onEachTick(() -> {
            try {
                if (phase[0] == 0) {
                    if (!level.areEntitiesLoaded(chunk.toLong()) || powered.getHeat() == 0 || manual.getHeat() == 0) return;
                    check(powered.isOn() && powered.isRedstonePowered(), "actual powered tick before unload");
                    check(manual.isOn() && !manual.isRedstonePowered(), "actual manual tick before unload");
                    level.setChunkForced(chunk.x, chunk.z, false);
                    phase[0] = 1;
                } else if (phase[0] == 1) {
                    if (level.getChunkSource().hasChunk(chunk.x, chunk.z) || !powered.isRemoved() || !manual.isRemoved()) return;
                    level.setChunkForced(chunk.x, chunk.z, true);
                    level.getChunkAt(pos);
                    phase[0] = 2;
                } else if (phase[0] == 2) {
                    if (!level.areEntitiesLoaded(chunk.toLong())) return;
                    var a = (ZirnoxReactorBlockEntity) level.getBlockEntity(pos);
                    var b = (ZirnoxReactorBlockEntity) level.getBlockEntity(manualPos);
                    if (a == null || b == null || a.getHeat() <= powered.getHeat() || b.getHeat() <= manual.getHeat()) return;
                    check(a != powered && b != manual && MultiblockHelper.isCoreLayoutComplete(level, pos)
                            && MultiblockHelper.isCoreLayoutComplete(level, manualPos), "two complete fresh cores");
                    check(a.isOn() && a.isRedstonePowered() && b.isOn() && !b.isRedstonePowered(), "independent control modes");
                    for (var host : List.of(a, b)) {
                        var stack = host.getItems().getStackInSlot(0);
                        check(stack.is(ModItems.ZIRNOX_ROD_ITEMS.get(0).get()), "saved fuel identity");
                        equal(host.getHeat(), 20 * com.hbm.items.machine.ItemZirnoxRod.getLifeTime(stack),
                                "30 heat per burn minus 10 cooling, no lost lifetime on disk");
                        host.getItems().setStackInSlot(0, ItemStack.EMPTY);
                    }
                    level.removeBlock(source, false);
                    check(!a.isOn() && !a.isRedstonePowered() && b.isOn(), "only the powered core stops");
                    level.removeBlock(pos, false);
                    level.removeBlock(manualPos, false);
                    level.setChunkForced(chunk.x, chunk.z, false);
                    phase[0] = 3;
                    helper.succeed();
                }
            } catch (RuntimeException | AssertionError failure) {
                level.setChunkForced(chunk.x, chunk.z, false);
                helper.fail(failure.toString());
            }
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "zirnoxNormalSourceAlgorithms")
    public static void zirnoxAllElevenRodsKeepStrictLifetimeNeighborsSteamClampsAndActualControlsAndMenu(GameTestHelper helper) {
        var level = helper.getLevel(); var player = FakePlayerFactory.getMinecraft(level); var pos = helper.absolutePos(new BlockPos(284000, 150, 130000)); level.getChunkAt(pos); level.setBlock(pos, ModBlocks.REACTOR_ZIRNOX.get().defaultBlockState(), Block.UPDATE_ALL); var host = (ZirnoxReactorBlockEntity) level.getBlockEntity(pos); boolean gravity = com.hbm.ntm.config.HbmCommonConfig.ENABLE_MACHINE_GRAVITY.get(); com.hbm.ntm.config.HbmCommonConfig.ENABLE_MACHINE_GRAVITY.set(false);
        try {
            var rods = ZirnoxFuelRuntime.displayRods(level.getRecipeManager());
            equal(11, rods.size(), "source finite eleven rod/product mappings");
            for (var rod : rods) {
                for (int slot = 0; slot < 24; slot++) host.getItems().setStackInSlot(slot, ItemStack.EMPTY); var disk = host.saveWithoutMetadata(); disk.putInt("heat", 0); disk.putBoolean("isOn", true); host.load(disk); var stack = rod.input().copy(); host.getItems().setStackInSlot(0, stack); ZirnoxReactorBlockEntity.serverTick(level, pos, host.getBlockState(), host); equal(rod.breeding() ? 0 : 1, com.hbm.items.machine.ItemZirnoxRod.getLifeTime(stack), "source lone breeder cannot decay while ordinary fuel decays once"); equal(rod.breeding() ? 0 : Math.max(rod.heat() - 10, 0), host.getHeat(), "source rod heat follows actual decay then passive ten cooling");
                if (rod.breeding()) host.getItems().setStackInSlot(1, new ItemStack(ModItems.ZIRNOX_ROD_ITEMS.get(0).get())); com.hbm.items.machine.ItemZirnoxRod.setLifeTime(stack, stack.getMaxDamage() - 1); ZirnoxReactorBlockEntity.serverTick(level, pos, host.getBlockState(), host); check(host.getItems().getStackInSlot(0).getItem() == stack.getItem(), "source equality maxLife keeps exact rod"); equal(stack.getMaxDamage(), com.hbm.items.machine.ItemZirnoxRod.getLifeTime(stack), "source maxLife equality exact"); ZirnoxReactorBlockEntity.serverTick(level, pos, host.getBlockState(), host); check(ItemStack.isSameItemSameTags(rod.product(), host.getItems().getStackInSlot(0)), "source strictly greater life converts exact finite product");
            }
            for (int slot = 0; slot < 24; slot++) host.getItems().setStackInSlot(slot, ItemStack.EMPTY); var seed = host.saveWithoutMetadata(); seed.putInt("heat", 0); seed.putBoolean("isOn", true); host.load(seed); var center = new ItemStack(ModItems.ZIRNOX_ROD_ITEMS.get(0).get()); host.getItems().setStackInSlot(0, center); host.getItems().setStackInSlot(1, new ItemStack(ModItems.ZIRNOX_ROD_ITEMS.get(2).get())); host.getItems().setStackInSlot(7, new ItemStack(ModItems.ZIRNOX_ROD_ITEMS.get(0).get())); host.getItems().setStackInSlot(23, new ItemStack(ModItems.legacyItem("meteorite_sword_bred").get())); ZirnoxReactorBlockEntity.serverTick(level, pos, host.getBlockState(), host); equal(2, com.hbm.items.machine.ItemZirnoxRod.getLifeTime(center), "source neighbors1/7 count fuel only and add own decay"); check(host.getItems().getStackInSlot(23).is(ModItems.legacyItem("meteorite_sword_irradiated").get()), "source active reactor irradiates bred sword");
            for (int slot = 0; slot < 24; slot++) host.getItems().setStackInSlot(slot, ItemStack.EMPTY); seed = host.saveWithoutMetadata(); seed.putInt("heat", 50000); seed.putBoolean("isOn", false); host.load(seed); host.getCarbonDioxideTank().setFill(14000); host.getWaterTank().setFill(1); host.getSteamTank().setFill(host.getSteamTank().getMaxFill() - 1); int cycle = (int) (((50000 - 10256F) / 100000F) * 25F * 7.5F); ZirnoxReactorBlockEntity.serverTick(level, pos, host.getBlockState(), host); equal(cycle, host.getOutput(), "source steam reports full thermal cycle before clamping scant water and output space"); equal(0, host.getWaterTank().getFill(), "source water clamps after full cycle"); equal(host.getSteamTank().getMaxFill(), host.getSteamTank().getFill(), "source steam clamps after cycle rather than conserving scarce water");
            var control = new CompoundTag(); control.putBoolean("control", true); host.receiveControl(player, control); check(host.isOn(), "source actual GUI control toggles on"); host.setRedstonePowered(true); host.receiveControl(player, control); check(host.isOn(), "source redstone prevents manual disabling"); com.hbm.ntm.api.redstoneoverradio.ROR.run(host, "setState!0"); check(host.isOn(), "source redstone prevents ROR disabling"); host.setRedstonePowered(false); check(!host.isOn(), "source falling redstone stops reactor"); host.getCarbonDioxideTank().setFill(1500); var vent = new CompoundTag(); vent.putBoolean("vent", true); host.receiveControl(player, vent); equal(500, host.getCarbonDioxideTank().getFill(), "source actual vent1000"); com.hbm.ntm.api.redstoneoverradio.ROR.run(host, "ventCO2"); equal(0, host.getCarbonDioxideTank().getFill(), "source ROR vent clamp0");
            host.setRedstonePowered(true); seed = host.getClientSyncTag(); seed.putInt("heat", 65537); seed.putInt("pressure", 99999); host.handleClientSyncTag(seed); var client = new ZirnoxReactorBlockEntity(pos, host.getBlockState()); client.handleUpdateTag(host.getUpdateTag()); equal(host.getHeat(), client.getHeat(), "source reactor initial snapshot real heat"); var wire = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer()); host.serializeLegacyBufPacket(wire); client.deserializeLegacyBufPacket(wire); equal(0, wire.readableBytes(), "source Zirnox packet consumed"); wire.release(); equal(99999, client.getPressure(), "source reactor binary pressure"); var serverMenu = new com.hbm.ntm.menu.ZirnoxReactorMenu(1, player.getInventory(), host); var clientMenu = new com.hbm.ntm.menu.ZirnoxReactorMenu(1, player.getInventory(), client); bridgeActualMenuWords(serverMenu, clientMenu); equal(65537, clientMenu.getHeat(), "source reactor actual signedshort menu heat"); equal(99999, clientMenu.getPressure(), "source reactor actual signedshort menu pressure"); check(clientMenu.isRedstonePowered(), "source reactor actual menu redstone indicator"); equal(host.getSteamTank().getFill(), clientMenu.getSteamTank().fill(), "source actual menu fullsteam");
        } finally { com.hbm.ntm.config.HbmCommonConfig.ENABLE_MACHINE_GRAVITY.set(gravity); for (int slot = 0; slot < 28; slot++) host.getItems().setStackInSlot(slot, ItemStack.EMPTY); for (var tank : host.getAllTanks()) tank.setFill(0); level.removeBlock(pos, false); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "icfNormalSourceAlgorithms")
    public static void icfActualPelletFusionAndFirstHeatingStepKeepExactResourcesIdentifierAndMenuWords(GameTestHelper helper) {
        var level = helper.getLevel(); var player = FakePlayerFactory.getMinecraft(level); var pos = helper.absolutePos(new BlockPos(286000, 150, 130000)); level.getChunkAt(pos); level.setBlock(pos, ModBlocks.ICF.get().defaultBlockState(), Block.UPDATE_ALL); var host = (ICFReactorBlockEntity) level.getBlockEntity(pos);
        try {
            var pellet = com.hbm.ntm.item.ICFPelletItem.setup(com.hbm.ntm.item.ICFPelletItem.FuelType.DEUTERIUM, com.hbm.ntm.item.ICFPelletItem.FuelType.TRITIUM, false); host.getItems().setStackInSlot(0, pellet); host.receiveLaser(10500000, 10500000); ICFReactorBlockEntity.serverTick(level, pos, host.getBlockState(), host); equal(10500000, com.hbm.ntm.item.ICFPelletItem.getDepletion(host.getItems().getStackInSlot(5)), "source threshold laser fuses fresh pellet same insertion tick"); equal(19687500, host.getHeatup(), "source DT multiplier1.25*1.5 exact heatup"); equal((long) (19687500 * .999D), host.getHeat(), "source whole reaction then decay .999"); equal(1, host.getStellarFluxTank().getFill(), "source stellarflux ceil positive heat ratio"); equal(0, host.getLaser(), "source actual laser pulse clears endtick");
            var active = host.getItems().getStackInSlot(5); active.getOrCreateTag().putLong("depletion", com.hbm.ntm.item.ICFPelletItem.getMaxDepletion(active) - 10500000); host.receiveLaser(10500000, 10500000); ICFReactorBlockEntity.serverTick(level, pos, host.getBlockState(), host); check(host.getItems().getStackInSlot(5).is(ModItems.ICF_PELLET_DEPLETED.get()), "source equality depletion marks spent pellet in active slot"); ICFReactorBlockEntity.serverTick(level, pos, host.getBlockState(), host); check(host.getItems().getStackInSlot(6).is(ModItems.ICF_PELLET_DEPLETED.get()) && host.getItems().getStackInSlot(5).isEmpty(), "source nexttick ejection first output slot");
            for (var type : List.of(HbmFluids.WATER, HbmFluids.COOLANT)) {
                var disk = host.saveWithoutMetadata(); disk.putLong("heat", 100000000); host.load(disk); var id = new ItemStack(ModItems.FLUID_IDENTIFIER_MULTI.get()); FluidIdentifierItem.setType(id, type, true); host.getItems().setStackInSlot(11, id); ICFReactorBlockEntity.serverTick(level, pos, host.getBlockState(), host); check(host.getCoolantTank().getTankType() == type, "source actual identifier determines coolant before network subscription"); host.getCoolantTank().setFill(7); host.getHotCoolantTank().setFill(0); disk = host.saveWithoutMetadata(); disk.putLong("heat", 100000000); host.load(disk); var trait = type.getTrait(HeatableFluidTrait.class); var step = trait.getFirstStep(); int cycles = Math.min(7 / step.amountRequired(), Math.min(host.getHotCoolantTank().getMaxFill() / step.amountProduced(), (int) Math.min(100000000 / 4.0D / step.heatRequired() * trait.getEfficiency(HeatingType.ICF), 100000000 / (double) step.heatRequired()))); ICFReactorBlockEntity.serverTick(level, pos, host.getBlockState(), host); equal(7 - cycles * step.amountRequired(), host.getCoolantTank().getFill(), "source ICF exact first heating step coolant debit"); equal(cycles * step.amountProduced(), host.getHotCoolantTank().getFill(), "source ICF exact hot ratio"); equal((long) ((100000000L - cycles * step.heatRequired()) * .999D), host.getHeat(), "source ICF25percent heat cooling before decay");
            }
            var disk = host.saveWithoutMetadata(); disk.putLong("heat", 4294967313L); host.load(disk); host.receiveLaser(4294967313L, 8000000000L); var client = new ICFReactorBlockEntity(pos, host.getBlockState()); client.handleUpdateTag(host.getUpdateTag()); equal(host.getHeat(), client.getHeat(), "source ICF initial snapshot real heat long"); var wire = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer()); host.serializeLegacyBufPacket(wire); client.deserializeLegacyBufPacket(wire); equal(0, wire.readableBytes(), "source ICF binary all fields consumed"); wire.release(); equal(host.getHeat(), client.getHeat(), "source ICF binary heat long"); var serverMenu = new com.hbm.ntm.menu.ICFReactorMenu(1, player.getInventory(), host); var clientMenu = new com.hbm.ntm.menu.ICFReactorMenu(1, player.getInventory(), client); bridgeActualMenuWords(serverMenu, clientMenu); equal(4294967313L, clientMenu.getHeat(), "source actual ICF menu heat beyond unsignedint"); equal(4294967313L, clientMenu.getLaser(), "source actual ICF menu laser beyond unsignedint"); equal(8000000000L, clientMenu.getMaxLaser(), "source actual ICF menu maxlaser long");
        } finally { for (int slot = 0; slot < 12; slot++) host.getItems().setStackInSlot(slot, ItemStack.EMPTY); for (var tank : host.getAllTanks()) tank.setFill(0); level.removeBlock(pos, false); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "watzNormalSourceAlgorithms")
    public static void watzAllTwelvePelletsKeepSourceFluxYieldMudCoolingLockControlAndActualMenu(GameTestHelper helper) {
        var level = helper.getLevel(); var player = FakePlayerFactory.getMinecraft(level); var pos = helper.absolutePos(new BlockPos(288000, 150, 130000)); level.getChunkAt(pos); level.setBlock(pos, ModBlocks.WATZ.get().defaultBlockState(), Block.UPDATE_ALL); var host = (WatzReactorBlockEntity) level.getBlockEntity(pos); level.setBlock(pos.above(3), ModBlocks.WATZ_PUMP.get().defaultBlockState(), Block.UPDATE_ALL); level.setBlock(pos.above(5), net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        try {
            double[] passive = {2000,1750,1500,1250,0,0,0,0,0,0,2000,2500}; double[] heatRate = {20,20,15,15,10,10,15,0,0,0,20,30}; double[] mudRate = {.005,.0025,.00125,.000625,.00025,.00025,.00025,.00125,.00125,.00125,.005,.005};
            for (int i = 0; i < 12; i++) {
                for (int slot = 0; slot < 24; slot++) host.getItems().setStackInSlot(slot, ItemStack.EMPTY); for (var tank : host.getAllTanks()) tank.setFill(0); var seed = host.saveWithoutMetadata(); seed.putInt("heat",0); seed.putDouble("lastFluxB",0); seed.putDouble("lastFluxR",0); host.load(seed); var pellet = new ItemStack(ModItems.WATZ_PELLET_ITEMS.get(i).get()); com.hbm.ntm.item.WatzPelletItem.setYield(pellet, 500000000); host.getItems().setStackInSlot(0, pellet); double flux = passive[i]; double burn = switch(i) { case 0,11 -> flux*1.5; case 1 -> flux*1.25; case 2 -> flux*1.15; case 3 -> flux; case 4 -> sourceWatzSquirt(flux)*100; case 5 -> sourceWatzSquirt(flux)*75; case 6 -> sourceWatzSquirt(flux)*150; case 10 -> flux*2; default -> 0; }; double div = switch(i) { case 0,4 -> sourceWatzSquirt(100)/10; case 1,2 -> sourceWatzSquirt(225)/15; case 3 -> sourceWatzSquirt(400)/20; case 5,6 -> sourceWatzSquirt(100)/10; case 10,11 -> sourceWatzSquirt(625)/25; default -> 1; }; burn /= div; double absorb = switch(i) { case 7 -> sourceWatzSquirt(flux)*10; case 8 -> flux*10; case 9 -> (flux/100)*(flux/100)+1; default -> 0; }; WatzReactorBlockEntity.serverTick(level,pos,host.getBlockState(),host); check(host.isOn(), "source actual Watz pump/redstone enables reaction"); check(Math.abs(com.hbm.ntm.item.WatzPelletItem.getYield(pellet)-(500000000-burn-absorb))<.000001,"source exact finite pellet yield debit " + i + " expected="+(500000000-burn-absorb)+" actual="+com.hbm.ntm.item.WatzPelletItem.getYield(pellet)); equal((int)((int)(heatRate[i]*burn+absorb)*.99D),host.getHeat(),"source Watz heat uses source burn/absorb then .99 decay " + i); equal(Math.round(mudRate[i]*(burn+absorb)),host.getMudTank().getFill(),"source Watz per-pellet mud round then actual distribution " + i); check(Math.abs(host.getFluxDisplay()-(flux+burn))<.000001,"source Watz display base+reaction flux " + i);
            }
            level.removeBlock(pos.above(5),false); for (int slot=0;slot<24;slot++) host.getItems().setStackInSlot(slot,ItemStack.EMPTY); for(var tank:host.getAllTanks()) tank.setFill(0); var seed=host.saveWithoutMetadata();seed.putInt("heat",100000);host.load(seed);host.getCoolantTank().setFill(7);var step=HbmFluids.COOLANT.getTrait(HeatableFluidTrait.class).getFirstStep();int cycles=Math.min(7/step.amountRequired(),20000/step.heatRequired());WatzReactorBlockEntity.serverTick(level,pos,host.getBlockState(),host);check(!host.isOn(),"source actual redstone removal disables fuel reaction while cooling continues");equal(7-cycles*step.amountRequired(),host.getCoolantTank().getFill(),"source Watz20percent cooling exact debit");equal(cycles*step.amountProduced(),host.getHotCoolantTank().getFill(),"source Watz source first hot ratio");equal((int)((100000-cycles*step.heatRequired())*.99D),host.getHeat(),"source Watz cooling precedes decay");
            var lock = new CompoundTag();lock.putBoolean("lock",true);host.getItems().setStackInSlot(0,new ItemStack(ModItems.WATZ_PELLET_ITEMS.get(0).get()));host.receiveControl(player,lock);check(host.isLocked(),"source actual lock button captures existing pellet identity");check(host.getItems().isItemValid(0,new ItemStack(ModItems.WATZ_PELLET_ITEMS.get(0).get())),"source locked exact pellet accepted");check(!host.getItems().isItemValid(0,new ItemStack(ModItems.WATZ_PELLET_ITEMS.get(1).get())),"source locked different pellet refused");host.receiveControl(player,lock);check(!host.isLocked()&&host.getItems().isItemValid(0,new ItemStack(ModItems.WATZ_PELLET_ITEMS.get(1).get())),"source unlock clears captured slot restrictions");host.receiveControl(player,lock);
            var runtime=host.getClientSyncTag();runtime.putInt("heat",65537);runtime.putDouble("fluxDisplay",123456.3125D);host.handleClientSyncTag(runtime);var client=new WatzReactorBlockEntity(pos,host.getBlockState());client.handleUpdateTag(host.getUpdateTag());equal(65537,client.getHeat(),"source Watz initial snapshot heat");var wire=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());host.serializeLegacyBufPacket(wire);client.deserializeLegacyBufPacket(wire);equal(0,wire.readableBytes(),"source Watz binary full payload");wire.release();check(client.getFluxDisplay()==123456.3125D&&client.isLocked(),"source Watz binary flux double and lock");var serverMenu=new com.hbm.ntm.menu.WatzReactorMenu(1,player.getInventory(),host);var clientMenu=new com.hbm.ntm.menu.WatzReactorMenu(1,player.getInventory(),client);bridgeActualMenuWords(serverMenu,clientMenu);equal(65537,clientMenu.getHeat(),"source Watz actual signedshort menu heat");check(clientMenu.getFluxDisplay()==123456.3125D&&clientMenu.isLocked(),"source Watz actual menu double flux and lock");
        } finally {for(int slot=0;slot<24;slot++)host.getItems().setStackInSlot(slot,ItemStack.EMPTY);for(var tank:host.getAllTanks())tank.setFill(0);level.removeBlock(pos.above(5),false);level.removeBlock(pos.above(3),false);level.removeBlock(pos,false);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "steamEngineExactRuntime")
    public static void steamEngineWholeOperationsPreInputPacketAndAccelerationKeepSourceBlockedRecovery(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(290000,150,130000));level.getChunkAt(pos);level.setBlock(pos,ModBlocks.MACHINE_STEAM_ENGINE.get().defaultBlockState(),Block.UPDATE_ALL);var host=(SteamEngineBlockEntity)level.getBlockEntity(pos);
        try {host.getSteamTank().setFill(300);host.getSpentSteamTank().setFill(0);var trait=HbmFluids.STEAM.getTrait(com.hbm.ntm.fluid.trait.CoolableFluidTrait.class);int req=trait.getAmountRequired(),out=trait.getAmountProduced();int ops=Math.min(300/req,host.getSpentSteamTank().getMaxFill()/out);SteamEngineBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(300-ops*req,host.getSteamTank().getFill(),"source engine all available whole operations");equal(ops*out,host.getSpentSteamTank().getFill(),"source engine exact spent ratio");check(host.getAcceleration()==.1F,"source active engine adds .1 acceleration");var client=new SteamEngineBlockEntity(pos,host.getBlockState());client.handleUpdateTag(host.getUpdateTag());var wire=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());host.serializeLegacyBufPacket(wire);client.deserializeLegacyBufPacket(wire);equal(0,wire.readableBytes(),"source engine packet consumed");wire.release();equal(300,client.getSteamTank().getFill(),"source engine binary samples steam before consumption");equal(ops*out,client.getSpentSteamTank().getFill(),"source engine binary samples spent after consumption before send");equal(host.getLastPowerProduced(),client.getPower(),"source engine binary exact generatedHE");host.getSteamTank().setFill(req*3);host.getSpentSteamTank().setFill(host.getSpentSteamTank().getMaxFill());SteamEngineBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(req*3,host.getSteamTank().getFill(),"source full engine spent blocks consumption");equal(0,host.getPower(),"source generated budget clears when blocked");check(host.getAcceleration()==0F,"source idle engine decelerates .1");host.getSpentSteamTank().setFill(0);SteamEngineBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(0,host.getSteamTank().getFill(),"source output release resumes exact three whole ops");equal(out*3,host.getSpentSteamTank().getFill(),"source recovered spent exact");check(host.getAcceleration()==.1F,"source recovered engine acceleration restarts");}
        finally {for(var tank:host.getAllTanks())tank.setFill(0);level.removeBlock(pos,false);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "generatorActualMenuWords")
    public static void fiveGeneratorFamiliesTransferCurrentRuntimeThroughActualMenuSignedShortWords(GameTestHelper helper) {
        var level=helper.getLevel();var player=FakePlayerFactory.getMinecraft(level);int index=0;
        for(var block:List.of(ModBlocks.MACHINE_COMBUSTION_ENGINE.get(),ModBlocks.MACHINE_DIESEL.get(),ModBlocks.MACHINE_GASFLARE.get(),ModBlocks.MACHINE_TURBOFAN.get(),ModBlocks.MACHINE_TURBINEGAS.get())) {
            var pos=helper.absolutePos(new BlockPos(292000+index++*64,150,130000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=level.getBlockEntity(pos);
            try {
                if(host instanceof CombustionEngineBlockEntity engine) {engine.setPower(65537);engine.setThrottle(30);var tag=engine.getClientSyncTag();tag.putInt("fuelUsedTenths",60);tag.putLong("lastPowerProduced",65537);engine.handleClientSyncTag(tag);var client=new CombustionEngineBlockEntity(pos,engine.getBlockState());client.handleUpdateTag(engine.getUpdateTag());var data=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());engine.serializeLegacyBufPacket(data);client.deserializeLegacyBufPacket(data);equal(0,data.readableBytes(),"source combustion binary consumed");data.release();equal(engine.getPower(),client.getPower(),"source combustion binaryHE");var server=new com.hbm.ntm.menu.CombustionEngineMenu(1,player.getInventory(),engine);var menu=new com.hbm.ntm.menu.CombustionEngineMenu(1,player.getInventory(),client);bridgeActualMenuWords(server,menu);equal(65537,menu.getPower(),"source actual combustionHE words");equal(30,menu.getThrottle(),"source actual combustion throttle");equal(60,menu.getFuelUsedTenths(),"source actual combustion fractional display");equal(65537,menu.getLastPowerProduced(),"source actual combustion productionHE");}
                else if(host instanceof DieselGeneratorBlockEntity diesel) {diesel.getTank().setTankType(HbmFluids.NITAN);DieselGeneratorBlockEntity.serverTick(level,pos,diesel.getBlockState(),diesel);diesel.setPower(65537);var tag=diesel.getClientSyncTag();tag.putLong("lastPowerProduced",65537);diesel.handleClientSyncTag(tag);var client=new DieselGeneratorBlockEntity(pos,diesel.getBlockState());client.handleUpdateTag(diesel.getUpdateTag());var data=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());diesel.serializeLegacyBufPacket(data);client.deserializeLegacyBufPacket(data);equal(0,data.readableBytes(),"source diesel binary consumed");data.release();equal(65537,client.getPower(),"source diesel binaryHE");var server=new com.hbm.ntm.menu.DieselGeneratorMenu(1,player.getInventory(),diesel);var menu=new com.hbm.ntm.menu.DieselGeneratorMenu(1,player.getInventory(),client);bridgeActualMenuWords(server,menu);equal(65537,menu.getPower(),"source actual dieselHE words");equal(500000,menu.getMaxPower(),"source actual diesel dynamicNITAN cap words");equal(65537,menu.getOutput(),"source actual diesel output words");}
                else if(host instanceof GasFlareBlockEntity flare) {flare.setPower(65537);var tag=flare.getClientSyncTag();tag.putInt("fluidUsed",40);tag.putInt("output",65537);flare.handleClientSyncTag(tag);var client=new GasFlareBlockEntity(pos,flare.getBlockState());client.handleUpdateTag(flare.getUpdateTag());var data=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());flare.serializeLegacyBufPacket(data);client.deserializeLegacyBufPacket(data);equal(0,data.readableBytes(),"source flare binary consumed");data.release();var server=new com.hbm.ntm.menu.GasFlareMenu(1,player.getInventory(),flare);var menu=new com.hbm.ntm.menu.GasFlareMenu(1,player.getInventory(),client);bridgeActualMenuWords(server,menu);equal(65537,menu.getPower(),"source actual flareHE words");equal(65537,menu.getOutput(),"source actual flare output words");equal(40,menu.getFluidUsed(),"source actual flare consumption words");check(menu.isOn()==flare.isOn()&&menu.doesBurn()==flare.doesBurn(),"source actual flare independent controls");}
                else if(host instanceof TurbofanBlockEntity fan) {fan.setPower(65537);var tag=fan.getClientSyncTag();tag.putInt("afterburner",3);tag.putBoolean("showBlood",true);tag.putInt("output",65537);tag.putInt("consumption",65537);fan.handleClientSyncTag(tag);var client=new TurbofanBlockEntity(pos,fan.getBlockState());client.handleUpdateTag(fan.getUpdateTag());var server=new com.hbm.ntm.menu.TurbofanMenu(1,player.getInventory(),fan);var menu=new com.hbm.ntm.menu.TurbofanMenu(1,player.getInventory(),client);bridgeActualMenuWords(server,menu);equal(65537,menu.getPower(),"source actual fanHE words");equal(3,menu.getAfterburner(),"source legitimate afterburner menu3");equal(65537,menu.getOutput(),"source actual fan output words");equal(65537,menu.getConsumption(),"source actual fan consumption words");}
                else if(host instanceof TurbineGasBlockEntity turbine) {var tag=turbine.getClientSyncTag();tag.putLong("power",4294967313L);tag.putInt("rpm",65537);tag.putInt("temperature",65537);tag.putInt("state",1);tag.putInt("instPwr",65537);tag.putBoolean("automode",true);tag.putInt("throttle",200);tag.putInt("slidPos",199);turbine.handleClientSyncTag(tag);var client=new TurbineGasBlockEntity(pos,turbine.getBlockState());client.handleUpdateTag(turbine.getUpdateTag());equal(4294967313L,client.getClientDisplayPower(),"source gasTurbine snapshot pre-networkHE long");var data=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());turbine.serializeLegacyBufPacket(data);client.deserializeLegacyBufPacket(data);equal(0,data.readableBytes(),"source gasTurbine online binary consumed");data.release();equal(65537,client.getInstantPowerOutput(),"source online binary instPwr branch");var server=new com.hbm.ntm.menu.TurbineGasMenu(1,player.getInventory(),turbine);var menu=new com.hbm.ntm.menu.TurbineGasMenu(1,player.getInventory(),client);bridgeActualMenuWords(server,menu);equal(4294967313L,menu.getPower(),"source actual gasTurbineHE long words");equal(65537,menu.getRpm(),"source actual gasTurbineRPM words");equal(65537,menu.getTemperature(),"source actual gasTurbineTemp words");equal(65537,menu.getInstantPowerOutput(),"source actual gasTurbine output words");check(menu.isAutoMode()&&menu.getThrottle()==200&&menu.getSliderPos()==199,"source actual auto/throttle/slider menu");tag.putInt("state",2);tag.putInt("counter",225);turbine.handleClientSyncTag(tag);data=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());turbine.serializeLegacyBufPacket(data);client.deserializeLegacyBufPacket(data);data.release();equal(225,client.getCounter(),"source shutdown binary usescounter branch");}
            } finally {if(host instanceof HbmFluidBlockEntity fluid)for(var tank:fluid.getAllTanks())tank.setFill(0);level.removeBlock(pos,false);}
        }helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "counterValveActualRor")
    public static void counterValveActualLowercaseRorCommandsReachSourceValveState(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(294000,150,130000));level.getChunkAt(pos);level.setBlock(pos,ModBlocks.FLUID_COUNTER_VALVE.get().defaultBlockState(),Block.UPDATE_ALL);var host=(FluidCounterValveBlockEntity)level.getBlockEntity(pos);
        try {com.hbm.ntm.api.redstoneoverradio.ROR.run(host,"setState!0");check(!host.isOpen(),"source actual ROR normal command closes valve");com.hbm.ntm.api.redstoneoverradio.ROR.run(host,"setState!1");check(host.isOpen(),"source actual ROR normal command opens valve");}finally{level.removeBlock(pos,false);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "waterPumpGroundRuntime")
    public static void bothWaterPumpsRecheckSourceGroundHeightAndBlockedOutputThenSyncRuntimeResources(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;
        for(var block:List.of(ModBlocks.PUMP_STEAM.get(),ModBlocks.PUMP_ELECTRIC.get())) {
            var pos=helper.absolutePos(new BlockPos(296000+index++*64,0,130000));pos=new BlockPos(pos.getX(),70,pos.getZ());level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=(WaterPumpBlockEntity)level.getBlockEntity(pos);
            try {for(int x=-1;x<=1;x++)for(int y=-1;y>=-4;y--)for(int z=-1;z<=1;z++)level.setBlock(pos.offset(x,y,z),net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState(),Block.UPDATE_ALL);if(host.isElectric())host.setPower(1000);else host.getSteamTank().setFill(100);WaterPumpBlockEntity.serverTick(level,pos,host.getBlockState(),host);check(host.isActive()&&host.isOnGround(),"source valid full top3x3/dirt majority at70 pumps");equal(host.isElectric()?10000:1000,host.getWaterTank().getFill(),"source real groundwater speed");if(host.isElectric())equal(0,host.getPower(),"source electric1000HE exact debit");else {equal(0,host.getSteamTank().getFill(),"source steam100mB exact debit");equal(1,host.getSpentSteamTank().getFill(),"source pump produces1spent");}
                host.getWaterTank().setFill(host.getWaterTank().getMaxFill());if(host.isElectric())host.setPower(1000);else host.getSteamTank().setFill(100);WaterPumpBlockEntity.serverTick(level,pos,host.getBlockState(),host);check(!host.isActive(),"source full groundwater output stops machine");equal(host.isElectric()?1000:100,host.isElectric()?host.getPower():host.getSteamTank().getFill(),"source blocked output preserves exact workinput");host.getWaterTank().setFill(0);level.setBlock(pos.below(),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL);WaterPumpBlockEntity.serverTick(level,pos,host.getBlockState(),host);check(!host.isOnGround()&&!host.isActive(),"source one missing top support invalidates entire ground immediately");level.setBlock(pos.below(),net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState(),Block.UPDATE_ALL);WaterPumpBlockEntity.serverTick(level,pos,host.getBlockState(),host);check(host.isOnGround()&&host.isActive(),"source restored foundation resumes same inputs");var client=new WaterPumpBlockEntity(pos,host.getBlockState());client.handleUpdateTag(host.getUpdateTag());check(client.isActive()&&client.isOnGround(),"source pump snapshot actual flags");equal(host.getWaterTank().getFill(),client.getWaterTank().getFill(),"source pump snapshot actual water");var data=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());host.serializeLegacyBufPacket(data);client.deserializeLegacyBufPacket(data);equal(0,data.readableBytes(),"source pump binary fields consumed");data.release();equal(host.getPower(),client.getPower(),"source pump binary actual electricHE");
                var high=pos.above();level.setBlock(high,block.defaultBlockState(),Block.UPDATE_ALL);var altitude=(WaterPumpBlockEntity)level.getBlockEntity(high);var seed=altitude.saveWithoutMetadata();seed.putBoolean("onGround",true);seed.putInt("groundCheckDelay",20);altitude.load(seed);if(altitude.isElectric())altitude.setPower(1000);else altitude.getSteamTank().setFill(100);WaterPumpBlockEntity.serverTick(level,high,altitude.getBlockState(),altitude);check(!altitude.isActive()&&altitude.getWaterTank().getFill()==0,"source altitude71 blocks with valid cached ground and supplies");for(var tank:altitude.getAllTanks())tank.setFill(0);level.removeBlock(high,false);
            }finally{for(var tank:host.getAllTanks())tank.setFill(0);level.removeBlock(pos,false);for(int x=-1;x<=1;x++)for(int y=-1;y>=-4;y--)for(int z=-1;z<=1;z++)level.removeBlock(pos.offset(x,y,z),false);}
        }helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "realTurbineWorldLever")
    public static void chungusAndIndustrialUseActualDummyLeversOnlyWhenStoppedAndKeepRuntimePacket(GameTestHelper helper) {
        var level=helper.getLevel();var player=FakePlayerFactory.getMinecraft(level);int index=0;
        for(var block:List.of(ModBlocks.MACHINE_CHUNGUS.get(),ModBlocks.MACHINE_INDUSTRIAL_TURBINE.get())) {
            var pos=helper.absolutePos(new BlockPos(298000+index++*96,150,130000));level.getChunkAt(pos);var placeable=(com.hbm.ntm.multiblock.LegacyMultiblockPlaceable)block;var state=block.defaultBlockState().setValue(HorizontalMachineBlock.FACING,Direction.NORTH);var layout=((com.hbm.ntm.multiblock.MultiblockCoreBlock)block).getMultiblockLayout(state,level,pos);for(var offset:layout.checkOffsets())level.setBlock(pos.offset(offset),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL);level.setBlock(pos,state,Block.UPDATE_ALL);placeable.completeDirectMultiblockPlacement(level,pos,state,null,new ItemStack(block));var host=level.getBlockEntity(pos);var lever=block==ModBlocks.MACHINE_CHUNGUS.get()?pos.north().west(2):pos.north(3).above();
            try {for(int grade=0;grade<4;grade++){var input=host instanceof ChungusBlockEntity c?c.getInputTank():((IndustrialSteamTurbineBlockEntity)host).getInputTank();var output=host instanceof ChungusBlockEntity c?c.getOutputTank():((IndustrialSteamTurbineBlockEntity)host).getOutputTank();var before=input.getTankType();input.setFill(7);output.setFill(7);player.setShiftKeyDown(true);level.getBlockState(lever).use(level,player,net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(lever),Direction.UP,lever,false));check(input.getTankType()==before,"source sneaking actual lever leaves grade");player.setShiftKeyDown(false);level.getBlockState(lever).use(level,player,net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(lever),Direction.UP,lever,false));var expected=List.of(HbmFluids.HOTSTEAM,HbmFluids.SUPERHOTSTEAM,HbmFluids.ULTRAHOTSTEAM,HbmFluids.STEAM).get(grade);check(input.getTankType()==expected,"source actual dummy lever cycles four steamgrades");equal(0,input.getFill()+output.getFill(),"source grade switch clears incompatible pools");}
                if(host instanceof ChungusBlockEntity chungus){chungus.getInputTank().setFill(1000);chungus.getOutputTank().setFill(0);ChungusBlockEntity.serverTick(level,pos,chungus.getBlockState(),chungus);var type=chungus.getInputTank().getTankType();level.getBlockState(lever).use(level,player,net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(lever),Direction.UP,lever,false));check(chungus.getInputTank().getTankType()==type,"source running chungus rejects lever switching");var client=new ChungusBlockEntity(pos,chungus.getBlockState());client.handleUpdateTag(chungus.getUpdateTag());var data=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());chungus.serializeLegacyBufPacket(data);client.deserializeLegacyBufPacket(data);equal(0,data.readableBytes(),"source chungus runtime packet consumed");data.release();equal(chungus.getInputTank().getFill(),client.getInputTank().getFill(),"source chungus currentsteam packet");equal(chungus.getPower(),client.getPower(),"source chungus generated budget packet");}
                else {var turbine=(IndustrialSteamTurbineBlockEntity)host;turbine.getInputTank().setFill(turbine.getInputTank().getMaxFill());IndustrialSteamTurbineBlockEntity.serverTick(level,pos,turbine.getBlockState(),turbine);var type=turbine.getInputTank().getTankType();level.getBlockState(lever).use(level,player,net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(lever),Direction.UP,lever,false));check(turbine.getInputTank().getTankType()==type,"source running industrial rejects lever switching");var client=new IndustrialSteamTurbineBlockEntity(pos,turbine.getBlockState());client.handleUpdateTag(turbine.getUpdateTag());var data=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());turbine.serializeLegacyBufPacket(data);client.deserializeLegacyBufPacket(data);equal(0,data.readableBytes(),"source industrial packet consumed");data.release();equal(turbine.getLastPowerTarget(),client.getLastPowerTarget(),"source industrial preoutputtarget packet");check(turbine.getSpin()==client.getSpin(),"source industrial exact spin double packet");}
            }finally{player.setShiftKeyDown(false);if(host instanceof HbmFluidBlockEntity fluid)for(var tank:fluid.getAllTanks())tank.setFill(0);for(var offset:layout.checkOffsets())level.removeBlock(pos.offset(offset),false);level.removeBlock(pos,false);}
        }helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "supportFinalControlsAndGauge")
    public static void twoConnectorDyesAndTurbineIdentifierControlsKeepSourceRulesAndGaugeWindowClosesBeforeAdd(GameTestHelper helper) throws Exception {
        var level=helper.getLevel();var player=FakePlayerFactory.getMinecraft(level);int index=0;
        for(var block:List.of(ModBlocks.RED_CONNECTOR.get(),ModBlocks.RED_CONNECTOR_SUPER.get())) {var pos=helper.absolutePos(new BlockPos(300000+index++*64,150,130000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=(HbmLegacyWireNodeBlockEntity)level.getBlockEntity(pos);try{player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.RED_DYE,3));var hit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),Direction.UP,pos,false);level.getBlockState(pos).use(level,player,net.minecraft.world.InteractionHand.MAIN_HAND,hit);equal(2,player.getMainHandItem().getCount(),"source actual connector new dye consumes1");level.getBlockState(pos).use(level,player,net.minecraft.world.InteractionHand.MAIN_HAND,hit);equal(2,player.getMainHandItem().getCount(),"source same connector dye no consume");player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new ItemStack(Items.DIRT,3));level.getBlockState(pos).use(level,player,net.minecraft.world.InteractionHand.MAIN_HAND,hit);equal(3,player.getMainHandItem().getCount(),"source invalid connector tool no consume");}finally{player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,ItemStack.EMPTY);level.removeBlock(pos,false);}}
        for(var block:List.of(ModBlocks.MACHINE_TURBINE.get(),ModBlocks.MACHINE_LARGE_TURBINE.get())){var pos=helper.absolutePos(new BlockPos(302000+index++*64,150,130000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=level.getBlockEntity(pos);try{var items=host instanceof SteamTurbineBlockEntity small?small.getItems():((LegacyLargeTurbineBlockEntity)host).getItems();var input=host instanceof SteamTurbineBlockEntity small?small.getInputTank():((LegacyLargeTurbineBlockEntity)host).getInputTank();var id=new ItemStack(ModItems.FLUID_IDENTIFIER_MULTI.get());FluidIdentifierItem.setType(id,HbmFluids.SUPERHOTSTEAM,true);items.setStackInSlot(0,id);if(host instanceof SteamTurbineBlockEntity small)SteamTurbineBlockEntity.serverTick(level,pos,small.getBlockState(),small);else LegacyLargeTurbineBlockEntity.serverTick(level,pos,host.getBlockState(),(LegacyLargeTurbineBlockEntity)host);check(input.getTankType()==HbmFluids.SUPERHOTSTEAM,"source ordinary identifier changes input grade before processing");check(items.getStackInSlot(0).isEmpty()&&!items.getStackInSlot(1).isEmpty(),"source actual identifier moves through0to1 once");}finally{if(host instanceof SteamTurbineBlockEntity small)for(int slot=0;slot<7;slot++)small.getItems().setStackInSlot(slot,ItemStack.EMPTY);if(host instanceof LegacyLargeTurbineBlockEntity large)for(int slot=0;slot<7;slot++)large.getItems().setStackInSlot(slot,ItemStack.EMPTY);if(host instanceof HbmFluidBlockEntity fluid)for(var tank:fluid.getAllTanks())tank.setFill(0);level.removeBlock(pos,false);}}
        var pos=helper.absolutePos(new BlockPos(304000,150,130000));level.getChunkAt(pos);level.setBlock(pos,ModBlocks.FLUID_DUCT_GAUGE.get().defaultBlockState(),Block.UPDATE_ALL);var gauge=(FluidDuctGaugeBlockEntity)level.getBlockEntity(pos);long savedTime=level.getGameTime();
        try{gauge.setFluidType(HbmFluids.WATER);FluidPipeBlockEntity.serverTick(level,pos,gauge.getBlockState(),gauge);HbmFluidNodespace.rebuildChanged(level);var net=gauge.getFluidNet();check(net!=null,"gauge source actual graph rebuilt before observing tracker");var tracker=HbmFluidNet.class.getDeclaredField("fluidTracker");tracker.setAccessible(true);var second=FluidDuctGaugeBlockEntity.class.getDeclaredField("deltaSecond");second.setAccessible(true);second.setLong(gauge,33);tracker.setLong(net,7);((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(400);FluidDuctGaugeBlockEntity.serverTick(level,pos,gauge.getBlockState(),gauge);equal(33,gauge.getDeltaLastSecond(),"source closes previous20tick window before adding current7");equal(7,gauge.getDeltaTick(),"source actual current tracker reading");equal(7,second.getLong(gauge),"source newwindow starts at current7");gauge.setFluidType(HbmFluids.NONE);tracker.setLong(net,0);((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(420);FluidDuctGaugeBlockEntity.serverTick(level,pos,gauge.getBlockState(),gauge);equal(33,gauge.getDeltaLastSecond(),"source disconnected untyped gauge retains previous display instead of clearing");equal(7,gauge.getDeltaTick(),"source disconnected current display retained");}finally{((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(savedTime);level.removeBlock(pos,false);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "drainActualIdentifierNaturalDisk", timeoutTicks = 2000)
    public static void drainActualIdentifierAndNaturalDiskResumeOnlyTheSavedFluidOwner(GameTestHelper helper) {
        var level=helper.getLevel();var player=FakePlayerFactory.getMinecraft(level);var anchor=helper.absolutePos(new BlockPos(306000,150,130000));var pos=new BlockPos((anchor.getX()&~15)+8,anchor.getY(),(anchor.getZ()&~15)+8);var chunk=new net.minecraft.world.level.ChunkPos(pos);level.setChunkForced(chunk.x,chunk.z,true);level.setBlock(pos,ModBlocks.MACHINE_DRAIN.get().defaultBlockState(),Block.UPDATE_ALL);var old=(DrainBlockEntity)level.getBlockEntity(pos);var id=new ItemStack(ModItems.FLUID_IDENTIFIER_MULTI.get());FluidIdentifierItem.setType(id,HbmFluids.WATER,true);player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,id);level.getBlockState(pos).use(level,player,net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),Direction.UP,pos,false));check(old.getTank().getTankType()==HbmFluids.WATER,"source actual drain identifier selects receiver type");equal(1,player.getMainHandItem().getCount(),"source drain identifier not consumed");player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,ItemStack.EMPTY);int[] phase={0},remaining={0};helper.runAfterDelay(1900,()->{if(phase[0]!=3){level.setChunkForced(chunk.x,chunk.z,false);helper.fail("drain naturaldisk phase="+phase[0]);}});
        helper.onEachTick(()->{try{if(phase[0]==0){if(!level.areEntitiesLoaded(chunk.toLong()))return;old.getTank().setFill(2000);old.setChanged();level.setChunkForced(chunk.x,chunk.z,false);phase[0]=1;}else if(phase[0]==1){if(level.getChunkSource().hasChunk(chunk.x,chunk.z)||!old.isRemoved())return;remaining[0]=old.getTank().getFill();level.setChunkForced(chunk.x,chunk.z,true);level.getChunkAt(pos);phase[0]=2;}else if(phase[0]==2){if(!level.areEntitiesLoaded(chunk.toLong()))return;var fresh=(DrainBlockEntity)level.getBlockEntity(pos);check(fresh!=old,"source drain actual disk fresh authority");check(fresh.getTank().getTankType()==HbmFluids.WATER,"source drain actual disk saves typedtank");equal(remaining[0],fresh.getTank().getFill(),"source drain actual disk exact last pool");int before=fresh.getTank().getFill();DrainBlockEntity.serverTick(level,pos,fresh.getBlockState(),fresh);equal(Math.max(0,before-Math.max(before/2,1)),fresh.getTank().getFill(),"source fresh drain resumes half/min1 exactly once");equal(remaining[0],old.getTank().getFill(),"source fresh drain does not spill retiredowner again");fresh.getTank().setFill(0);level.removeBlock(pos,false);level.setChunkForced(chunk.x,chunk.z,false);phase[0]=3;helper.succeed();}}catch(RuntimeException|AssertionError failure){level.setChunkForced(chunk.x,chunk.z,false);helper.fail(failure.getMessage());}});
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "zirnoxPressureStrictFault")
    public static void zirnoxPressureEqualityStaysSafeAndNextUnitMeltsAfterSourcePressureSampling(GameTestHelper helper){var level=helper.getLevel();boolean gravity=com.hbm.ntm.config.HbmCommonConfig.ENABLE_MACHINE_GRAVITY.get();com.hbm.ntm.config.HbmCommonConfig.ENABLE_MACHINE_GRAVITY.set(false);var pos=helper.absolutePos(new BlockPos(308000,150,130000));level.getChunkAt(pos);level.setBlock(pos,ModBlocks.REACTOR_ZIRNOX.get().defaultBlockState(),Block.UPDATE_ALL);var host=(ZirnoxReactorBlockEntity)level.getBlockEntity(pos);try{host.getCarbonDioxideTank().setFill(host.getCarbonDioxideTank().getMaxFill());var disk=host.saveWithoutMetadata();int heat=100000-host.getCarbonDioxideTank().getFill()*2;disk.putInt("heat",heat);disk.putBoolean("isOn",false);host.load(disk);ZirnoxReactorBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(100000,host.getPressure(),"source fullCO2 samples pressure equality100k before passivecool");check(!host.isRemoved(),"source pressure equality max does not meltdown");disk=host.saveWithoutMetadata();disk.putInt("heat",heat+1);host.load(disk);ZirnoxReactorBlockEntity.serverTick(level,pos,host.getBlockState(),host);check(host.isRemoved(),"source sampled pressure max+1 melts despite later passivecool ten");}finally{com.hbm.ntm.config.HbmCommonConfig.ENABLE_MACHINE_GRAVITY.set(gravity);for(var entity:level.getEntitiesOfClass(com.hbm.ntm.entity.projectile.ZirnoxDebrisEntity.class,new net.minecraft.world.phys.AABB(pos).inflate(16)))entity.discard();level.removeBlock(pos,false);}helper.succeed();}

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "dieselDynamicBufferDisk")
    public static void dieselNitanHighBufferFreshDiskAndInitialBinaryPreserveSourceDynamicCapacity(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(310000,150,130000));level.getChunkAt(pos);level.setBlock(pos,ModBlocks.MACHINE_DIESEL.get().defaultBlockState(),Block.UPDATE_ALL);var host=(DieselGeneratorBlockEntity)level.getBlockEntity(pos);
        try {host.getTank().setTankType(HbmFluids.NITAN);host.getTank().setFill(7);if(host.isOn())host.toggleOn();DieselGeneratorBlockEntity.serverTick(level,pos,host.getBlockState(),host);host.setPower(400001);equal(400001,host.getPower(),"source normal NITAN storage holds more than old50k");var disk=host.saveWithoutMetadata();var fresh=new DieselGeneratorBlockEntity(pos,host.getBlockState());fresh.load(disk);equal(400001,fresh.getPower(),"source fresh disk loads dynamic capacity before HE to avoid silent truncation");equal(500000,fresh.getMaxPower(),"source fresh disk restores dynamic500k cap");var client=new DieselGeneratorBlockEntity(pos,host.getBlockState());var data=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());host.serializeLegacyBufPacket(data);client.deserializeLegacyBufPacket(data);data.release();equal(400001,client.getPower(),"source initial binary needs no preceding snapshot to preserve highNITANHE");equal(500000,client.getMaxPower(),"source initial binary dynamic cap");client=new DieselGeneratorBlockEntity(pos,host.getBlockState());client.handleUpdateTag(host.getUpdateTag());equal(400001,client.getPower(),"source initial snapshot setscapacity before inheritedHE read");host.getTank().setTankType(HbmFluids.DIESEL);DieselGeneratorBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(50000,host.getMaxPower(),"source ordinary fuel shrinks500k back50k");equal(50000,host.getPower(),"source ordinary fuel shrink clampsstoredHE");equal(0,host.getTank().getFill(),"source type change clears incompatible fuel and off transition does not burn");}finally{host.getTank().setFill(0);level.removeBlock(pos,false);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "reassignedSourceSessionAudit")
    public static void reassignedPyroWelderResearchKeepSessionFieldsOffDiskWhileRuntimeViewsStayCurrent(GameTestHelper helper) throws Exception {
        var level=helper.getLevel();var failures=new ArrayList<String>();int index=0;
        for(var block:List.of(ModBlocks.MACHINE_PYROOVEN.get(),ModBlocks.MACHINE_ARC_WELDER.get(),ModBlocks.REACTOR_RESEARCH.get())){var pos=helper.absolutePos(new BlockPos(312000+index++*64,150,130000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=level.getBlockEntity(pos);try{
            if(host instanceof PyroOvenBlockEntity pyro){for(var name:List.of("usage","speedLevel","powerLevel","overdriveLevel")){var field=PyroOvenBlockEntity.class.getDeclaredField(name);field.setAccessible(true);field.setInt(pyro,3);}var field=PyroOvenBlockEntity.class.getDeclaredField("lastRecipeId");field.setAccessible(true);field.set(pyro,new net.minecraft.resources.ResourceLocation("hbm_ntm_rebirth","session_only"));var disk=pyro.saveWithoutMetadata();for(var key:List.of("usage","speedLevel","powerLevel","overdriveLevel","lastRecipe"))if(disk.contains(key))failures.add("Pyro session disk:"+key);var fresh=new PyroOvenBlockEntity(pos,pyro.getBlockState());fresh.load(disk);if(fresh.getSpeedLevel()!=0)failures.add("Pyro upgradecache restored");}
            else if(host instanceof ArcWelderBlockEntity welder){var field=ArcWelderBlockEntity.class.getDeclaredField("didProcess");field.setAccessible(true);field.setBoolean(welder,true);var disk=welder.saveWithoutMetadata();if(disk.contains("DidProcess"))failures.add("Welder visual didProcess disk");var fresh=new ArcWelderBlockEntity(pos,welder.getBlockState());fresh.load(disk);if(fresh.isProcessing())failures.add("Welder visual state restored");var client=new ArcWelderBlockEntity(pos,welder.getBlockState());client.handleClientSyncTag(welder.getClientSyncTag());check(client.isProcessing(),"welder session snapshot still delivers current visualflag");}
            else if(host instanceof ResearchReactorBlockEntity research){var tag=research.getClientSyncTag();tag.putIntArray("slotFlux",new int[]{7,11,0,0,0,0,0,0,0,0,0,0});tag.putInt("totalFlux",18);research.handleClientSyncTag(tag);var disk=research.saveWithoutMetadata();if(disk.contains("slotFlux")||disk.contains("totalFlux"))failures.add("Research source transient flux arrays stored");var fresh=new ResearchReactorBlockEntity(pos,research.getBlockState());fresh.load(disk);if(fresh.getTotalFlux()!=0)failures.add("Research totalflux restored");var client=new ResearchReactorBlockEntity(pos,research.getBlockState());client.handleClientSyncTag(research.getClientSyncTag());equal(18,client.getTotalFlux(),"research current flux remains snapshot-only");}
        }finally{level.removeBlock(pos,false);}}
        check(failures.isEmpty(),"reassigned source persistent/session differences:"+failures);helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "researchExactFractionalCooling")
    public static void researchWaterCoolingKeepsSourceCompoundAssignmentRoundingAtLowAndNormalHeat(GameTestHelper helper){var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(314000,150,130000));level.getChunkAt(pos);level.setBlock(pos,ModBlocks.REACTOR_RESEARCH.get().defaultBlockState(),Block.UPDATE_ALL);var host=(ResearchReactorBlockEntity)level.getBlockEntity(pos);try{level.setBlock(pos.east(),net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(),Block.UPDATE_ALL);for(int heat:List.of(1,17,1001)){var disk=host.saveWithoutMetadata();disk.putInt("heat",heat);disk.putDouble("level",0);disk.putDouble("targetLevel",0);host.load(disk);ResearchReactorBlockEntity.tick(level,pos,host.getBlockState(),host);equal((int)(heat-heat*.07F/12),host.getHeat(),"source int compound assignment casts final cooling result at heat="+heat);}}finally{level.removeBlock(pos.east(),false);level.removeBlock(pos,false);}helper.succeed();}

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "petroSevenExactAlgorithms")
    public static void sevenPetroAlgorithmsKeepExactSourceDebitsOutputsCadenceBlockedRecoveryAndCurrentViews(GameTestHelper helper) {
        var level=helper.getLevel();var player=FakePlayerFactory.getMinecraft(level);long time=level.getGameTime();int index=0;
        for(var block:List.of(ModBlocks.MACHINE_REFINERY.get(),ModBlocks.MACHINE_CATALYTIC_REFORMER.get(),ModBlocks.MACHINE_VACUUM_DISTILL.get(),ModBlocks.MACHINE_HYDROTREATER.get(),ModBlocks.MACHINE_CATALYTIC_CRACKER.get(),ModBlocks.MACHINE_FRACTION_TOWER.get(),ModBlocks.MACHINE_COKER.get())) {
            var pos=helper.absolutePos(new BlockPos(316000+index++*96,150,130000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=(HbmEnergyAndFluidBlockEntity)level.getBlockEntity(pos);var tanks=host.getAllTanks();int profile=index-1;var input=tanks.get(0);net.minecraftforge.items.ItemStackHandler items=host instanceof RefineryBlockEntity ref?ref.getItems():((LegacyRemoteFluidMachineBlockEntity)host).getItems();
            try {((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(400);FluidType type=switch(profile){case 0->HbmFluids.HOTOIL;case 1->HbmFluids.NAPHTHA;case 5->HbmFluids.HEAVYOIL;case 6->HbmFluids.BITUMEN;default->HbmFluids.OIL;};input.setTankType(type);if(profile==2)input.withPressure(1);input.setFill(profile==6?16000:300);if(profile==3){tanks.get(1).setTankType(HbmFluids.HYDROGEN);tanks.get(1).withPressure(1);tanks.get(1).setFill(5);}if(profile==4){tanks.get(1).setTankType(HbmFluids.STEAM);tanks.get(1).setFill(600);}if(profile==1||profile==3)items.setStackInSlot(10,new ItemStack(ModItems.CATALYTIC_CONVERTER.get()));host.setPower(profile==0?10:profile>=4?0:60000);if(profile==6){var disk=host.saveWithoutMetadata();disk.putInt("heat",100000);disk.putInt("prog",19000);host.load(disk);}tickPetro(level,pos,host);int used=profile==4?200:profile==6?16000:100;equal((profile==6?16000:300)-used,input.getFill(),"source exact petro input consumption profile"+profile);long cost=profile==0?5:profile==1||profile==3?20000:profile==2?10000:0;equal((profile==0?10:profile>=4?0:60000)-cost,host.getPower(),"source exact petro HE debit profile"+profile);int[] expected=switch(profile){case 0->new int[]{50,25,15,10};case 1->new int[]{50,15,10};case 2->new int[]{40,25,20,15};case 3->new int[]{90,15};case 4->new int[]{160,40,4};case 5->new int[]{30,70};default->new int[]{1600};};int outputStart=profile==3||profile==4?2:1;for(int j=0;j<expected.length;j++)equal(expected[j],tanks.get(outputStart+j).getFill(),"source exact petro fluid product profile"+profile+" output"+j);if(profile==3)equal(0,tanks.get(1).getFill(),"source pressurehydrogen exact5mB consumed");if(profile==4)equal(200,tanks.get(1).getFill(),"source crack twoops consumes400steam");if(profile==6){equal(0,((CokerBlockEntity)host).getProgress(),"source coker19k+1000 exactly20000 completes once");equal(99000,((CokerBlockEntity)host).getHeat(),"source coker heat100k no ambientloss before1000work");check(items.getStackInSlot(1).is(ModItems.legacyItem("coke_petroleum").get()),"source coker exact solid coproduct");}
                if(profile!=6){input.setFill(300);if(profile==3)tanks.get(1).setFill(5);if(profile==4)tanks.get(1).setFill(600);var output=tanks.get(outputStart);output.setFill(output.getMaxFill());long power=host.getPower();tickPetro(level,pos,host);equal(300,input.getFill(),"source full petrooutput blocks allinput");equal(power,host.getPower(),"source full petrooutput blocksHE");output.setFill(0);tickPetro(level,pos,host);equal(300-used,input.getFill(),"source released petrooutput resumesexact");}
                var fresh=(HbmEnergyAndFluidBlockEntity)host.getType().create(pos,host.getBlockState());fresh.load(host.saveWithoutMetadata());equal(host.getPower(),fresh.getPower(),"source petro freshdisk realHE");for(int j=0;j<tanks.size();j++){equal(tanks.get(j).getFill(),fresh.getAllTanks().get(j).getFill(),"source petro freshdisk exactfluid");check(tanks.get(j).getTankType()==fresh.getAllTanks().get(j).getTankType(),"source petro freshdisk exacttype");}var client=(HbmEnergyAndFluidBlockEntity)host.getType().create(pos,host.getBlockState());client.handleUpdateTag(host.getUpdateTag());var data=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());((com.hbm.ntm.network.HbmLegacyBufPacketReceiver)host).serializeLegacyBufPacket(data);((com.hbm.ntm.network.HbmLegacyBufPacketReceiver)client).deserializeLegacyBufPacket(data);equal(0,data.readableBytes(),"source petro binary completepayload");data.release();for(int j=0;j<tanks.size();j++)equal(tanks.get(j).getFill(),client.getAllTanks().get(j).getFill(),"source petro binary currentfluid");if(items!=null){var server=((net.minecraft.world.MenuProvider)host).createMenu(1,player.getInventory(),player);var menu=((net.minecraft.world.MenuProvider)client).createMenu(1,player.getInventory(),player);bridgeActualMenuWords(server,menu);if(menu instanceof com.hbm.ntm.menu.RemoteFluidMachineMenu remote){equal(host.getPower(),remote.getPower(),"source remote petro actualmenuHE");for(int j=0;j<tanks.size();j++)equal(tanks.get(j).getFill(),remote.getTank(j).fill(),"source remote petro actualmenu currenttank");}}
            }finally{if(items!=null)for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);for(var tank:tanks)tank.setFill(0);level.removeBlock(pos,false);}
        }((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(time);helper.succeed();
    }

    private static void tickPetro(ServerLevel level,BlockPos pos,HbmEnergyAndFluidBlockEntity host){if(host instanceof RefineryBlockEntity ref)RefineryBlockEntity.serverTick(level,pos,ref.getBlockState(),ref);else LegacyRemoteFluidMachineBlockEntity.serverTick(level,pos,host.getBlockState(),(LegacyRemoteFluidMachineBlockEntity)host);}

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "petroNamedOutputSourceMerge")
    public static void refineryCokerAndPyroMergeSourceItemMetadataWithoutRejectingExistingOrdinaryNbt(GameTestHelper helper){var level=helper.getLevel();var manager=level.getRecipeManager();var saved=List.copyOf(manager.getRecipes());var recipes=new ArrayList<net.minecraft.world.item.crafting.Recipe<?>>(saved);recipes.add(new com.hbm.ntm.recipe.PyroOvenRecipe(new net.minecraft.resources.ResourceLocation("hbm_ntm_rebirth","audit_pyro_named"),java.util.Optional.of(com.hbm.ntm.recipe.HbmIngredient.of(Items.DIRT,1)),java.util.Optional.empty(),java.util.Optional.of(com.hbm.ntm.recipe.HbmItemOutput.of(new ItemStack(Items.STONE))),java.util.Optional.empty(),1,-1));manager.replaceRecipes(recipes);var failures=new ArrayList<String>();int index=0;try{for(var block:List.of(ModBlocks.MACHINE_REFINERY.get(),ModBlocks.MACHINE_COKER.get(),ModBlocks.MACHINE_PYROOVEN.get())){var pos=helper.absolutePos(new BlockPos(318000+index++*64,150,130000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=level.getBlockEntity(pos);try{if(host instanceof RefineryBlockEntity ref){var out=new ItemStack(ModItems.legacyItem("sulfur").get());out.getOrCreateTag().putString("owner","source");ref.getItems().setStackInSlot(11,out);ref.getAllTanks().get(0).setTankType(HbmFluids.HOTOIL);ref.getAllTanks().get(0).setFill(100);ref.setPower(5);var disk=ref.saveWithoutMetadata();disk.putInt("sulfur",9);ref.load(disk);RefineryBlockEntity.serverTick(level,pos,ref.getBlockState(),ref);if(ref.getItems().getStackInSlot(11).getCount()!=2)failures.add("refinery sulfur matchingnamedNBT lost");}
                else if(host instanceof CokerBlockEntity coker){var out=new ItemStack(ModItems.legacyItem("coke_petroleum").get());out.getOrCreateTag().putString("owner","source");coker.getItems().setStackInSlot(1,out);coker.getAllTanks().get(0).setTankType(HbmFluids.BITUMEN);coker.getAllTanks().get(0).setFill(16000);var disk=coker.saveWithoutMetadata();disk.putInt("heat",100000);disk.putInt("prog",19000);coker.load(disk);LegacyRemoteFluidMachineBlockEntity.serverTick(level,pos,coker.getBlockState(),coker);if(coker.getItems().getStackInSlot(1).getCount()!=2)failures.add("coker namedNBT refuses source work");}
                else {var pyro=(PyroOvenBlockEntity)host;var out=new ItemStack(Items.STONE);out.getOrCreateTag().putString("owner","source");pyro.getItems().setStackInSlot(2,out);pyro.getItems().setStackInSlot(1,new ItemStack(Items.DIRT));pyro.setPower(pyro.getMaxPower());PyroOvenBlockEntity.serverTick(level,pos,pyro.getBlockState(),pyro);if(pyro.getItems().getStackInSlot(2).getCount()!=2)failures.add("pyro namedNBT refuses source work");}
            }finally{level.removeBlock(pos,false);}}}finally{manager.replaceRecipes(saved);}check(failures.isEmpty(),"source petro item+meta ignores ordinaryNBT merge differences:"+failures);helper.succeed();}

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "compressorFiniteRecipeAndUpgrades")
    public static void bothCompressorsKeepStrictEnergyGateExactPressureRecipeUpgradeMathAndActualMenu(GameTestHelper helper){var level=helper.getLevel();var player=FakePlayerFactory.getMinecraft(level);int index=0;for(var block:List.of(ModBlocks.MACHINE_COMPRESSOR.get(),ModBlocks.MACHINE_COMPRESSOR_COMPACT.get())){var pos=helper.absolutePos(new BlockPos(320000+index++*64,150,130000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=(CompressorBlockEntity)level.getBlockEntity(pos);try{host.getInputTank().setTankType(HbmFluids.PETROLEUM);host.getInputTank().withPressure(0);host.getInputTank().setFill(2000);host.setPower(2500);CompressorBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(0,host.getProgress(),"source exact requirement2500 is insufficient because gate is strictlygreater");equal(2500,host.getPower(),"source failed strictgate preservesHE");host.setPower(100000);for(int tick=0;tick<20;tick++)CompressorBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(50000,host.getPower(),"source20ticks2500HE exact");equal(0,host.getInputTank().getFill(),"source explicitpetroleum recipe consumes2000");equal(2000,host.getOutputTank().getFill(),"source explicitrecipe produces2000pressure1petroleum");equal(1,host.getOutputTank().getPressure(),"source outputpressure1 exact");host.getInputTank().setFill(2000);host.getOutputTank().setFill(host.getOutputTank().getMaxFill());CompressorBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(0,host.getProgress(),"source fulloutput resets partialprogress");equal(50000,host.getPower(),"source fulloutput neverdebitsHE");host.getOutputTank().setFill(0);host.getItems().setStackInSlot(2,new ItemStack(ModItems.UPGRADE_SPEED_3.get()));host.getItems().setStackInSlot(3,new ItemStack(ModItems.UPGRADE_POWER_3.get()));CompressorBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(5,host.getProcessTime(),"source explicitrecipe speed3 divides20by4");equal(625,host.getPowerRequirement(),"source power3 divides2500by4");equal(49375,host.getPower(),"source upgraded singlework exactHE");var fresh=new CompressorBlockEntity(pos,host.getBlockState());fresh.load(host.saveWithoutMetadata());equal(1,fresh.getProgress(),"source persistent compressionprogress");var client=new CompressorBlockEntity(pos,host.getBlockState());client.handleUpdateTag(host.getUpdateTag());var data=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());host.serializeLegacyBufPacket(data);client.deserializeLegacyBufPacket(data);data.release();equal(1,client.getProgress(),"source compressionbinary progress");equal(5,client.getProcessTime(),"source compressionbinary duration");var serverMenu=new com.hbm.ntm.menu.CompressorMenu(1,player.getInventory(),host);var clientMenu=new com.hbm.ntm.menu.CompressorMenu(1,player.getInventory(),client);bridgeActualMenuWords(serverMenu,clientMenu);equal(host.getPower(),clientMenu.getPower(),"actual compressor menuHE words");equal(625,clientMenu.getPowerRequirement(),"actual compressor upgraded menuconsumption");equal(2000,clientMenu.getInputTankData().fill(),"actual compressor menuinput");host.getItems().setStackInSlot(2,ItemStack.EMPTY);host.getItems().setStackInSlot(3,new ItemStack(ModItems.UPGRADE_OVERDRIVE_3.get()));CompressorBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(5,host.getProcessTime(),"source overdrive3 divides20by4");equal(17500,host.getPowerRequirement(),"source overdrive3 multiplies2500by7");}finally{for(int slot=0;slot<4;slot++)host.getItems().setStackInSlot(slot,ItemStack.EMPTY);for(var tank:host.getAllTanks())tank.setFill(0);level.removeBlock(pos,false);}}helper.succeed();}

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "researchFiniteFuelsAndControls")
    public static void researchSevenFuelFunctionsSequentialNeighborsRodMotionAndControllerCurvesKeepSourceMenu(GameTestHelper helper){var level=helper.getLevel();var player=FakePlayerFactory.getMinecraft(level);var pos=helper.absolutePos(new BlockPos(322000,150,130000));level.getChunkAt(pos);level.setBlock(pos,ModBlocks.REACTOR_RESEARCH.get().defaultBlockState(),Block.UPDATE_ALL);var host=(ResearchReactorBlockEntity)level.getBlockEntity(pos);var controlPos=pos.east(8);level.setBlock(controlPos,ModBlocks.MACHINE_CONTROLLER.get().defaultBlockState(),Block.UPDATE_ALL);var controller=(ReactorControlBlockEntity)level.getBlockEntity(controlPos);try{var fuels=com.hbm.ntm.recipe.ResearchReactorFuelRuntime.displayFuels();equal(7,fuels.size(),"source seven fuelplate functions");for(var entry:fuels){for(int slot=0;slot<12;slot++)host.getItems().setStackInSlot(slot,ItemStack.EMPTY);var tag=host.getClientSyncTag();tag.putInt("heat",0);tag.putDouble("level",.5);tag.putDouble("targetLevel",.5);tag.putIntArray("slotFlux",new int[]{1000,0,0,0,0,0,0,0,0,0,0,0});host.handleClientSyncTag(tag);var fuel=entry.input().copy();host.getItems().setStackInSlot(0,fuel);var spec=entry.spec();int out=switch(spec.function()){case LOGARITHM->(int)(Math.log10(1001)*.5*spec.reactivity());case SQUARE_ROOT->(int)(Math.sqrt(1000)*spec.reactivity()/10D);case NEGATIVE_QUADRATIC->(int)Math.max((1000-1000*1000/10000D)/100*spec.reactivity(),0);case LINEAR->(int)(10*spec.reactivity());case PASSIVE->spec.reactivity();};ResearchReactorBlockEntity.tick(level,pos,host.getBlockState(),host);equal(out,host.getTotalFlux(),"source exact fuel plateoutflux "+spec.function());equal(Math.max(0,out*2-1),host.getHeat(),"source fuelplate heat2x then drycool1");equal(spec.function()==com.hbm.ntm.recipe.ResearchReactorFuelRuntime.Function.PASSIVE?spec.reactivity():1000,com.hbm.ntm.recipe.ResearchReactorFuelRuntime.getLife(fuel),"source exactfuel life increment");}
            for(int slot=0;slot<12;slot++)host.getItems().setStackInSlot(slot,ItemStack.EMPTY);var tag=host.getClientSyncTag();tag.putInt("heat",0);tag.putDouble("level",0);tag.putDouble("targetLevel",0);tag.putIntArray("slotFlux",new int[12]);host.handleClientSyncTag(tag);var command=new CompoundTag();command.putDouble("level",.1);host.receiveControl(player,command);ResearchReactorBlockEntity.tick(level,pos,host.getBlockState(),host);check(host.getLevelValue()==.04D,"source actual control rod advances .04");ResearchReactorBlockEntity.tick(level,pos,host.getBlockState(),host);ResearchReactorBlockEntity.tick(level,pos,host.getBlockState(),host);check(host.getLevelValue()==.1D,"source rod clamps final target withoutovershoot");host.getItems().setStackInSlot(11,new ItemStack(ModItems.legacyItem("meteorite_sword_bred").get()));ResearchReactorBlockEntity.tick(level,pos,host.getBlockState(),host);check(host.getItems().getStackInSlot(11).is(ModItems.legacyItem("meteorite_sword_irradiated").get()),"source research active irradiatessword");
            var sensor=new ItemStack(ModItems.REACTOR_SENSOR.get());sensor.getOrCreateTag().putInt("x",pos.getX());sensor.getOrCreateTag().putInt("y",pos.getY());sensor.getOrCreateTag().putInt("z",pos.getZ());controller.getItems().setStackInSlot(0,sensor);var settings=new CompoundTag();settings.putDouble("levelLower",20);settings.putDouble("levelUpper",80);settings.putDouble("heatLower",1000);settings.putDouble("heatUpper",5000);controller.receiveControl(player,settings);double[] expected={.35,.2375,.4625};for(int f=0;f<3;f++){var mode=new CompoundTag();mode.putInt("function",f);controller.receiveControl(player,mode);tag=host.getClientSyncTag();tag.putInt("heat",2000);tag.putDouble("level",.5);tag.putInt("totalFlux",65537);host.handleClientSyncTag(tag);ReactorControlBlockEntity.serverTick(level,controlPos,controller.getBlockState(),controller);check(Math.abs(host.getTargetLevel()-expected[f])<.000001,"source actualcontroller curve "+f);check(controller.isLinked(),"source sensor establishesrealcore link");}var client=new ReactorControlBlockEntity(controlPos,controller.getBlockState());client.handleUpdateTag(controller.getUpdateTag());var wire=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());controller.serializeLegacyBufPacket(wire);client.deserializeLegacyBufPacket(wire);wire.release();equal(65537,client.getFlux(),"source controller binary fluxcrosses16bits");var serverMenu=new com.hbm.ntm.menu.ReactorControlMenu(1,player.getInventory(),controller);var clientMenu=new com.hbm.ntm.menu.ReactorControlMenu(1,player.getInventory(),client);bridgeActualMenuWords(serverMenu,clientMenu);equal(65537,clientMenu.getFlux(),"source actual controller menu fluxwords");equal(2,clientMenu.getFunction(),"source actual controller menu curve");var reactorClient=new ResearchReactorBlockEntity(pos,host.getBlockState());reactorClient.handleUpdateTag(host.getUpdateTag());var serverResearchMenu=new com.hbm.ntm.menu.ResearchReactorMenu(1,player.getInventory(),host);var clientResearchMenu=new com.hbm.ntm.menu.ResearchReactorMenu(1,player.getInventory(),reactorClient);bridgeActualMenuWords(serverResearchMenu,clientResearchMenu);equal(65537,clientResearchMenu.getTotalFlux(),"source actual research menu fluxwords");}finally{for(int slot=0;slot<12;slot++)host.getItems().setStackInSlot(slot,ItemStack.EMPTY);controller.getItems().setStackInSlot(0,ItemStack.EMPTY);level.removeBlock(controlPos,false);level.removeBlock(pos,false);}helper.succeed();}

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "reassignedThirteenStructures")
    public static void reassignedThirteenVariantsKeepFourYawSourceGeometryTeardownAndFreshRebuild(GameTestHelper helper){var level=helper.getLevel();int index=0;for(var block:reassignedMachineVariants())for(var facing:Direction.Plane.HORIZONTAL){var pos=helper.absolutePos(new BlockPos(324000+index++*96,150,130000));level.getChunkAt(pos);var state=block.defaultBlockState();if(state.hasProperty(HorizontalMachineBlock.FACING))state=state.setValue(HorizontalMachineBlock.FACING,facing);var layout=block instanceof com.hbm.ntm.multiblock.MultiblockCoreBlock core?core.getMultiblockLayout(state,level,pos):null;if(layout!=null)for(var offset:layout.checkOffsets())level.setBlock(pos.offset(offset),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL);level.setBlock(pos,state,Block.UPDATE_ALL);if(block instanceof com.hbm.ntm.multiblock.LegacyMultiblockPlaceable placeable)placeable.completeDirectMultiblockPlacement(level,pos,state,null,new ItemStack(block));var old=level.getBlockEntity(pos);try{check(old!=null,"source reassigned variant actual blockentity");if(layout!=null){check(com.hbm.ntm.multiblock.MultiblockHelper.isLayoutComplete(level,pos,layout),"source reassigned completeyawlayout"+block);var offset=layout.checkOffsets().stream().filter(o->level.getBlockEntity(pos.offset(o)) instanceof MultiblockDummyBlockEntity).findFirst().orElseThrow();level.removeBlock(pos.offset(offset),false);check(old.isRemoved()&&level.getBlockEntity(pos)==null,"source actualdummy break retires oldcore"+block);for(var other:layout.checkOffsets())check(!(level.getBlockEntity(pos.offset(other)) instanceof MultiblockDummyBlockEntity),"source teardown clears alloldpartners"+block);}else{level.removeBlock(pos,false);check(old.isRemoved(),"source singlecore actual removal retiresowner");}level.setBlock(pos,state,Block.UPDATE_ALL);if(block instanceof com.hbm.ntm.multiblock.LegacyMultiblockPlaceable placeable)placeable.completeDirectMultiblockPlacement(level,pos,state,null,new ItemStack(block));var fresh=level.getBlockEntity(pos);check(fresh!=null&&fresh!=old&&!fresh.isRemoved(),"source reassigned actualreplacement createsfreshowner");if(layout!=null)check(com.hbm.ntm.multiblock.MultiblockHelper.isLayoutComplete(level,pos,layout),"source reassigned freshgeometry"+block);}finally{if(layout!=null)for(var offset:layout.checkOffsets())level.removeBlock(pos.offset(offset),false);level.removeBlock(pos,false);}}helper.succeed();}

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "reassignedNaturalDiskResources", timeoutTicks = 2000)
    public static void reassignedThirteenVariantsNaturalDiskPreserveEachResourcePoolAndOrdinaryCargoOwner(GameTestHelper helper){var level=helper.getLevel();var blocks=reassignedMachineVariants();var positions=new ArrayList<BlockPos>();var olds=new ArrayList<net.minecraft.world.level.block.entity.BlockEntity>();var pools=new ArrayList<List<Integer>>();var types=new ArrayList<List<FluidType>>();var energies=new ArrayList<Long>();int[] phases=new int[blocks.size()];
        for(int i=0;i<blocks.size();i++){var anchor=helper.absolutePos(new BlockPos(330000+i*96,150,130000));var pos=new BlockPos((anchor.getX()&~15)+8,anchor.getY(),(anchor.getZ()&~15)+8);positions.add(pos);var chunk=new net.minecraft.world.level.ChunkPos(pos);level.setChunkForced(chunk.x,chunk.z,true);level.setBlock(pos,blocks.get(i).defaultBlockState(),Block.UPDATE_ALL);var host=level.getBlockEntity(pos);olds.add(host);pools.add(List.of());types.add(List.of());energies.add(0L);for(var tank:reassignedTanks(host))tank.setFill(17);if(host instanceof HbmEnergyAndFluidBlockEntity energy)energy.setPower(17);if(host instanceof ArcWelderBlockEntity welder)welder.setPower(17);var items=reassignedItems(host);if(items!=null){var cargo=new ItemStack(Items.DIRT,7);cargo.getOrCreateTag().putInt("savedowner",i);items.setStackInSlot(0,cargo);}host.setChanged();}
        helper.runAfterDelay(1900,()->{if(java.util.Arrays.stream(phases).anyMatch(p->p!=3)){for(var pos:positions){var chunk=new net.minecraft.world.level.ChunkPos(pos);level.setChunkForced(chunk.x,chunk.z,false);}helper.fail("reassigned naturaldisk phases="+java.util.Arrays.toString(phases));}});helper.onEachTick(()->{try{for(int i=0;i<blocks.size();i++){var pos=positions.get(i);var old=olds.get(i);var chunk=new net.minecraft.world.level.ChunkPos(pos);if(phases[i]==0){if(!level.areEntitiesLoaded(chunk.toLong()))continue;level.setChunkForced(chunk.x,chunk.z,false);phases[i]=1;}else if(phases[i]==1){if(level.getChunkSource().hasChunk(chunk.x,chunk.z)||!old.isRemoved())continue;pools.set(i,reassignedTanks(old).stream().map(HbmFluidTank::getFill).toList());types.set(i,reassignedTanks(old).stream().map(HbmFluidTank::getTankType).toList());energies.set(i,old instanceof HbmEnergyAndFluidBlockEntity e?e.getPower():old instanceof ArcWelderBlockEntity w?w.getPower():0L);level.setChunkForced(chunk.x,chunk.z,true);level.getChunkAt(pos);phases[i]=2;}else if(phases[i]==2){if(!level.areEntitiesLoaded(chunk.toLong()))continue;var fresh=level.getBlockEntity(pos);check(fresh!=old&&fresh!=null&&!fresh.isRemoved(),"source reassigned naturaldisk restores freshowner"+blocks.get(i));check(pools.get(i).equals(reassignedTanks(fresh).stream().map(HbmFluidTank::getFill).toList()),"source reassigned naturaltypedfluid pools exact"+blocks.get(i));check(types.get(i).equals(reassignedTanks(fresh).stream().map(HbmFluidTank::getTankType).toList()),"source reassigned naturaltypes exact"+blocks.get(i));equal(energies.get(i),fresh instanceof HbmEnergyAndFluidBlockEntity e?e.getPower():fresh instanceof ArcWelderBlockEntity w?w.getPower():0L,"source reassigned naturalHE exact"+blocks.get(i));var items=reassignedItems(fresh);if(items!=null){equal(7,items.getStackInSlot(0).getCount(),"source reassigned naturalordinarycargo count");equal(i,items.getStackInSlot(0).getTag().getInt("savedowner"),"source reassigned naturalcargoNBT owner");for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);}for(var tank:reassignedTanks(fresh))tank.setFill(0);level.removeBlock(pos,false);level.setChunkForced(chunk.x,chunk.z,false);phases[i]=3;}}if(java.util.Arrays.stream(phases).allMatch(p->p==3))helper.succeed();}catch(RuntimeException|AssertionError failure){for(var pos:positions){var chunk=new net.minecraft.world.level.ChunkPos(pos);level.setChunkForced(chunk.x,chunk.z,false);}helper.fail(failure.getMessage());}});
    }

    private static List<net.minecraft.world.level.block.Block> reassignedMachineVariants(){return List.of(ModBlocks.MACHINE_REFINERY.get(),ModBlocks.MACHINE_CATALYTIC_REFORMER.get(),ModBlocks.MACHINE_VACUUM_DISTILL.get(),ModBlocks.MACHINE_HYDROTREATER.get(),ModBlocks.MACHINE_CATALYTIC_CRACKER.get(),ModBlocks.MACHINE_FRACTION_TOWER.get(),ModBlocks.MACHINE_COKER.get(),ModBlocks.MACHINE_PYROOVEN.get(),ModBlocks.MACHINE_COMPRESSOR.get(),ModBlocks.MACHINE_COMPRESSOR_COMPACT.get(),ModBlocks.MACHINE_ARC_WELDER.get(),ModBlocks.REACTOR_RESEARCH.get(),ModBlocks.MACHINE_CONTROLLER.get());}
    private static List<HbmFluidTank> reassignedTanks(net.minecraft.world.level.block.entity.BlockEntity host){return host instanceof HbmFluidBlockEntity fluid?fluid.getAllTanks():host instanceof ArcWelderBlockEntity welder?List.of(welder.getInputTank()):List.of();}
    private static net.minecraftforge.items.ItemStackHandler reassignedItems(net.minecraft.world.level.block.entity.BlockEntity host){return host instanceof RefineryBlockEntity ref?ref.getItems():host instanceof LegacyRemoteFluidMachineBlockEntity remote?remote.getItems():host instanceof PyroOvenBlockEntity pyro?pyro.getItems():host instanceof CompressorBlockEntity compressor?compressor.getItems():host instanceof ArcWelderBlockEntity welder?welder.getItems():host instanceof ResearchReactorBlockEntity research?research.getItems():host instanceof ReactorControlBlockEntity control?control.getItems():null;}

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pyroFluidCapacity")
    public static void pyroOvenRetainsBlockedLiquidAndDebitsTheCompleteSavedItemBatch(GameTestHelper helper) {
        var level = helper.getLevel();
        var manager = level.getRecipeManager();
        var saved = List.copyOf(manager.getRecipes());
        var pos = helper.absolutePos(new BlockPos(2, 4, 2));
        var state = ModBlocks.MACHINE_PYROOVEN.get().defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        var oven = (PyroOvenBlockEntity) level.getBlockEntity(pos);
        var tank = oven.getOutputTank();
        var items = oven.getItems();
        var feed = new ItemStack(Items.ENDER_PEARL, 18);
        feed.getOrCreateTag().putString("io", "saved");
        try {
            items.setStackInSlot(PyroOvenBlockEntity.SLOT_INPUT, feed.copy());
            oven.setPower(30_000L);
            oven.load(oven.saveWithoutMetadata());
            var serializer = new com.hbm.ntm.recipe.PyroOvenRecipe.Serializer();
            var id = new ResourceLocation(HbmNtm.MOD_ID, "audit_pyro_fluid");
            for (int amount : new int[] { Integer.MAX_VALUE, 9 }) {
                manager.replaceRecipes(List.of(serializer.fromJson(id, com.google.gson.JsonParser.parseString("""
                        {"duration":1,"input_item":{"ingredient":{"item":"minecraft:ender_pearl"},"count":17},
                         "output_fluid":{"fluid":"WATER","amount":%d,"pressure":1}}
                        """.formatted(amount)).getAsJsonObject())));
                for (var held : List.of(new HbmFluidStack(HbmFluids.OIL, 1, 1),
                        new HbmFluidStack(HbmFluids.WATER, 1, 0),
                        new HbmFluidStack(HbmFluids.WATER, tank.getMaxFill() - 8, 1))) {
                    tank.conform(held);
                    tank.setFill(held.amount());
                    PyroOvenBlockEntity.serverTick(level, pos, state, oven);
                    check(held.equals(tank.getFluidStack()) && oven.getPower() == 30_000L
                            && ItemStack.matches(items.getStackInSlot(PyroOvenBlockEntity.SLOT_INPUT), feed),
                            "wrong fluid, wrong pressure or insufficient space keeps all resources");
                }
                tank.resetTank();
                PyroOvenBlockEntity.serverTick(level, pos, state, oven);
                if (amount == Integer.MAX_VALUE) {
                    check(tank.getFill() == 0 && oven.getPower() == 30_000L
                            && ItemStack.matches(items.getStackInSlot(PyroOvenBlockEntity.SLOT_INPUT), feed),
                            "an oversized output is blocked even when the tank is empty");
                }
            }
            check(tank.getFluidStack().equals(new HbmFluidStack(HbmFluids.WATER, 9, 1)) && oven.getPower() == 20_000L
                    && ItemStack.matches(items.getStackInSlot(PyroOvenBlockEntity.SLOT_INPUT), feed.copyWithCount(1)),
                    "an empty tank accepts the whole pressurized batch and exactly one tagged pearl remains");
        } finally {
            manager.replaceRecipes(saved);
            items.setStackInSlot(PyroOvenBlockEntity.SLOT_INPUT, ItemStack.EMPTY);
            tank.resetTank();
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pyroWeightedOutputs")
    public static void pyroOvenChecksEveryWeightedOutputTogetherWithContainerReturns(GameTestHelper helper) {
        var level = helper.getLevel();
        var manager = level.getRecipeManager();
        var saved = List.copyOf(manager.getRecipes());
        var serializer = new com.hbm.ntm.recipe.PyroOvenRecipe.Serializer();
        var weighted = serializer.fromJson(new ResourceLocation(HbmNtm.MOD_ID, "audit_pyro_weighted"),
                com.google.gson.JsonParser.parseString("""
                        {"duration":1, "input_item":{"ingredient":{"item":"minecraft:dirt"},"count":2},
                         "input_fluid":{"fluid":"WATER","amount":7},
                         "output_item":{"type":"one_of","entries":[
                             {"item":"minecraft:stone","weight":0},
                             {"item":"minecraft:emerald","weight":1,"count":2}]}}
                        """).getAsJsonObject());
        var uniform = serializer.fromJson(new ResourceLocation(HbmNtm.MOD_ID, "audit_pyro_uniform"),
                com.google.gson.JsonParser.parseString("""
                        {"duration":1, "input_item":{"ingredient":{"item":"minecraft:gravel"}},
                         "output_item":{"type":"one_of","entries":[
                             {"item":"minecraft:stone"},{"item":"minecraft:emerald"}]}}
                        """).getAsJsonObject());
        var containers = serializer.fromJson(new ResourceLocation(HbmNtm.MOD_ID, "audit_pyro_containers"),
                com.google.gson.JsonParser.parseString("""
                        {"duration":1, "input_item":{"ingredient":{"item":"minecraft:water_bucket"}},
                         "output_item":{"type":"one_of","entries":[
                             {"item":"minecraft:bucket","weight":0},
                             {"item":"minecraft:bucket","weight":1,"count":2}]}}
                        """).getAsJsonObject());
        var pos = helper.absolutePos(new BlockPos(2, 4, 2));
        var state = ModBlocks.MACHINE_PYROOVEN.get().defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        var oven = (PyroOvenBlockEntity) level.getBlockEntity(pos);
        var items = oven.getItems();
        int input = PyroOvenBlockEntity.SLOT_INPUT;
        int output = PyroOvenBlockEntity.SLOT_OUTPUT;
        try {
            manager.replaceRecipes(List.of(weighted, uniform, containers));
            oven.setPower(100_000);
            oven.getInputTank().setTankType(HbmFluids.WATER);
            oven.getInputTank().setFill(14);
            items.setStackInSlot(input, new ItemStack(Items.DIRT, 4));
            for (var blocked : List.of(new ItemStack(Items.STONE), new ItemStack(Items.EMERALD, 63))) {
                items.setStackInSlot(output, blocked.copy());
                PyroOvenBlockEntity.serverTick(level, pos, state, oven);
                equal(100_000, oven.getPower(), "blocked weighted product takes no power");
                equal(14, oven.getInputTank().getFill(), "blocked weighted product keeps fluid");
                equal(4, items.getStackInSlot(input).getCount(), "blocked weighted product keeps both batches");
                check(ItemStack.matches(blocked, items.getStackInSlot(output)), "existing product remains untouched");
            }
            var named = new ItemStack(Items.EMERALD, 62);
            named.getOrCreateTag().putString("io", "existing");
            items.setStackInSlot(output, named.copy());
            PyroOvenBlockEntity.serverTick(level, pos, state, oven);
            check(ItemStack.matches(named.copyWithCount(64), items.getStackInSlot(output)),
                    "only the positive-weight choice must fit and existing NBT survives");
            equal(2, items.getStackInSlot(input).getCount(), "one item batch consumed");
            equal(7, oven.getInputTank().getFill(), "one fluid batch consumed");
            equal(90_000, oven.getPower(), "one work tick charged");

            items.setStackInSlot(input, new ItemStack(Items.GRAVEL));
            items.setStackInSlot(output, new ItemStack(Items.STONE));
            PyroOvenBlockEntity.serverTick(level, pos, state, oven);
            check(items.getStackInSlot(input).is(Items.GRAVEL), "all-zero weights make both products possible");
            equal(90_000, oven.getPower(), "uniform choice blocked before charging");

            items.setStackInSlot(input, new ItemStack(Items.WATER_BUCKET));
            items.setStackInSlot(output, new ItemStack(Items.BUCKET, 14));
            PyroOvenBlockEntity.serverTick(level, pos, state, oven);
            equal(90_000, oven.getPower(), "two products plus one returned bucket would overflow");
            check(items.getStackInSlot(input).is(Items.WATER_BUCKET), "blocked return keeps filled bucket");
            equal(14, items.getStackInSlot(output).getCount(), "no partial output before the return fits");
            items.setStackInSlot(output, new ItemStack(Items.BUCKET, 13));
            PyroOvenBlockEntity.serverTick(level, pos, state, oven);
            check(items.getStackInSlot(input).isEmpty(), "one filled bucket consumed");
            check(ItemStack.matches(new ItemStack(Items.BUCKET, 16), items.getStackInSlot(output)),
                    "two weighted products and one returned bucket fit exactly");
            equal(80_000, oven.getPower(), "exact fit consumes one more work tick");
        } finally {
            manager.replaceRecipes(saved);
            items.setStackInSlot(input, ItemStack.EMPTY);
            items.setStackInSlot(output, ItemStack.EMPTY);
            oven.getInputTank().setFill(0);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pyroWelderPartialProduction")
    public static void pyroAndWelderNormalPartialDiskResumeExactRecipeProductsUpgradeMathAndRealMenus(GameTestHelper helper){var level=helper.getLevel();var player=FakePlayerFactory.getMinecraft(level);var manager=level.getRecipeManager();var saved=List.copyOf(manager.getRecipes());var recipes=new ArrayList<net.minecraft.world.item.crafting.Recipe<?>>(saved);recipes.add(new com.hbm.ntm.recipe.PyroOvenRecipe(new net.minecraft.resources.ResourceLocation("hbm_ntm_rebirth","audit_pyro_partial"),java.util.Optional.of(com.hbm.ntm.recipe.HbmIngredient.of(Items.DIRT,1)),java.util.Optional.of(new HbmFluidStack(HbmFluids.WATER,7)),java.util.Optional.of(com.hbm.ntm.recipe.HbmItemOutput.of(new ItemStack(Items.STONE))),java.util.Optional.of(new HbmFluidStack(HbmFluids.OIL,11)),4,-1));recipes.add(new com.hbm.ntm.recipe.GenericMachineRecipe(new net.minecraft.resources.ResourceLocation("hbm_ntm_rebirth","audit_welder_partial"),com.hbm.ntm.recipe.GenericMachineRecipe.Machine.ARC_WELDER,"audit_welder_partial",4,100,List.of(com.hbm.ntm.recipe.HbmIngredient.of(Items.DIRT,1)),List.of(new HbmFluidStack(HbmFluids.WATER,7)),List.of(com.hbm.ntm.recipe.HbmItemOutput.of(new ItemStack(Items.STONE))),List.of(),List.of(),ItemStack.EMPTY,false,com.hbm.ntm.recipe.GenericMachineRecipeExtraData.EMPTY,null,null));manager.replaceRecipes(recipes);int index=0;try{for(var block:List.of(ModBlocks.MACHINE_PYROOVEN.get(),ModBlocks.MACHINE_ARC_WELDER.get())){var pos=helper.absolutePos(new BlockPos(332000+index++*64,150,130000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var old=level.getBlockEntity(pos);try{if(old instanceof PyroOvenBlockEntity pyro){pyro.getInputTank().setTankType(HbmFluids.WATER);pyro.getInputTank().setFill(7);pyro.getItems().setStackInSlot(1,new ItemStack(Items.DIRT));pyro.setPower(1000000);for(int tick=0;tick<2;tick++)PyroOvenBlockEntity.serverTick(level,pos,pyro.getBlockState(),pyro);check(pyro.getProgressFraction()==.5F,"source pyro twoquarters partialprogress");equal(980000,pyro.getPower(),"source pyro two10kHE exact");var fresh=new PyroOvenBlockEntity(pos,pyro.getBlockState());fresh.load(pyro.saveWithoutMetadata());level.removeBlockEntity(pos);level.setBlockEntity(fresh);for(int tick=0;tick<2;tick++)PyroOvenBlockEntity.serverTick(level,pos,fresh.getBlockState(),fresh);equal(960000,fresh.getPower(),"source pyro savedhalf resumes onlyremainingtwoHEticks");check(fresh.getItems().getStackInSlot(1).isEmpty()&&fresh.getItems().getStackInSlot(2).is(Items.STONE),"source pyro exactlyoneinput/output acrossdisk");equal(0,fresh.getInputTank().getFill(),"source pyro completiondebits7water once");equal(11,fresh.getOutputTank().getFill(),"source pyro completionproduces11oil once");for(var upgrade:List.of(ModItems.UPGRADE_SPEED_3.get(),ModItems.UPGRADE_POWER_3.get(),ModItems.UPGRADE_OVERDRIVE_3.get())){fresh.getItems().setStackInSlot(1,new ItemStack(Items.DIRT));fresh.getInputTank().setFill(7);fresh.getOutputTank().setFill(0);fresh.getItems().setStackInSlot(4,new ItemStack(upgrade));fresh.setPower(1000000);PyroOvenBlockEntity.serverTick(level,pos,fresh.getBlockState(),fresh);int usage=upgrade==ModItems.UPGRADE_SPEED_3.get()?160000:upgrade==ModItems.UPGRADE_POWER_3.get()?2500:490000;equal(usage,fresh.getUsage(),"source pyro independentupgrade consumptionformula");equal(1000000-usage,fresh.getPower(),"source pyro actualupgradedHE debit");}fresh.getItems().setStackInSlot(1,new ItemStack(Items.DIRT));fresh.getInputTank().setFill(7);fresh.getOutputTank().setFill(0);fresh.getItems().setStackInSlot(4,new ItemStack(ModItems.UPGRADE_OVERDRIVE_3.get()));fresh.setPower(10000);PyroOvenBlockEntity.serverTick(level,pos,fresh.getBlockState(),fresh);equal(-480000,fresh.getPower(),"source pyro qualifiesonbase10k thenoverdrive3spends490k keepingnegativeHEdebt");var debtFresh=new PyroOvenBlockEntity(pos,fresh.getBlockState());debtFresh.load(fresh.saveWithoutMetadata());equal(-480000,debtFresh.getPower(),"source pyro negativeHEdebt persists exactfreshdisk");var client=new PyroOvenBlockEntity(pos,fresh.getBlockState());client.handleUpdateTag(fresh.getUpdateTag());var data=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());fresh.serializeLegacyBufPacket(data);client.deserializeLegacyBufPacket(data);data.release();var serverMenu=new com.hbm.ntm.menu.PyroOvenMenu(1,player.getInventory(),fresh);var clientMenu=new com.hbm.ntm.menu.PyroOvenMenu(1,player.getInventory(),client);bridgeActualMenuWords(serverMenu,clientMenu);equal(fresh.getPower(),clientMenu.getPower(),"source actualpyromenuHE words");equal(fresh.getUsage(),clientMenu.getUsage(),"source actualpyromenu currentusage");equal(0,fresh.transferPower(240000),"source nativeinput firstrepays240kofnegativeHEdebt");equal(-240000,fresh.getPower(),"source remainingnativeHEdebt exact");var energy=fresh.getCapability(ForgeCapabilities.ENERGY,Direction.NORTH).orElseThrow(AssertionError::new);equal(240001,energy.receiveEnergy(240001,false),"source Forge input repaysremainingdebt beforepositiveHE");equal(1,fresh.getPower(),"source debtpaid only1HE remainsavailable");fresh.getItems().setStackInSlot(1,new ItemStack(Items.DIRT));fresh.getInputTank().setFill(7);fresh.getItems().setStackInSlot(2,new ItemStack(Items.STONE,64));fresh.setPower(1000000);var runtime=fresh.getClientSyncTag();runtime.putFloat("prog",.5F);fresh.handleClientSyncTag(runtime);PyroOvenBlockEntity.serverTick(level,pos,fresh.getBlockState(),fresh);equal(1000000,fresh.getPower(),"source fullpyrooutput neverdebitsHE evenoverdrive");equal(7,fresh.getInputTank().getFill(),"source fullpyrooutput retainsinputfluid");check(fresh.getProgressFraction()==0F,"source blockedpyro resetsfloatingprogress");}
                else {var welder=(ArcWelderBlockEntity)old;welder.getInputTank().setTankType(HbmFluids.WATER);welder.getInputTank().setFill(7);welder.getItems().setStackInSlot(0,new ItemStack(Items.DIRT));welder.setPower(1000);for(int tick=0;tick<2;tick++)ArcWelderBlockEntity.serverTick(level,pos,welder.getBlockState(),welder);equal(2,welder.getProgress(),"source welderpartial2of4");equal(800,welder.getPower(),"source welderpartial exactHE");var fresh=new ArcWelderBlockEntity(pos,welder.getBlockState());fresh.load(welder.saveWithoutMetadata());level.removeBlockEntity(pos);level.setBlockEntity(fresh);for(int tick=0;tick<2;tick++)ArcWelderBlockEntity.serverTick(level,pos,fresh.getBlockState(),fresh);equal(600,fresh.getPower(),"source welderfreshpartial resumes remainingtwoHEticks");check(fresh.getItems().getStackInSlot(0).isEmpty()&&fresh.getItems().getStackInSlot(3).is(Items.STONE),"source welderexactoneinput/output acrossdisk");equal(0,fresh.getInputTank().getFill(),"source weldercompletion7water exactonce");for(var upgrade:List.of(ModItems.UPGRADE_SPEED_3.get(),ModItems.UPGRADE_POWER_3.get(),ModItems.UPGRADE_OVERDRIVE_3.get())){fresh.getItems().setStackInSlot(0,new ItemStack(Items.DIRT));fresh.getInputTank().setFill(7);fresh.getItems().setStackInSlot(6,new ItemStack(upgrade));var state=fresh.saveWithoutMetadata();state.putInt("progress",0);fresh.load(state);fresh.setPower(1000);ArcWelderBlockEntity.serverTick(level,pos,fresh.getBlockState(),fresh);int duration=upgrade==ModItems.UPGRADE_SPEED_3.get()?2:upgrade==ModItems.UPGRADE_POWER_3.get()?8:4;int cost=upgrade==ModItems.UPGRADE_SPEED_3.get()?400:upgrade==ModItems.UPGRADE_POWER_3.get()?50:800;equal(duration,fresh.getProcessTime(),"source welder exactupgrade duration");equal(cost,fresh.getConsumption(),"source welder exactupgradeHE formula");equal(1000-cost,fresh.getPower(),"source welder actualupgrade debit");}var client=new ArcWelderBlockEntity(pos,fresh.getBlockState());client.handleUpdateTag(fresh.getUpdateTag());var data=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());fresh.serializeLegacyBufPacket(data);client.deserializeLegacyBufPacket(data);data.release();var serverMenu=new com.hbm.ntm.menu.ArcWelderMenu(1,player.getInventory(),fresh);var clientMenu=new com.hbm.ntm.menu.ArcWelderMenu(1,player.getInventory(),client);bridgeActualMenuWords(serverMenu,clientMenu);equal(fresh.getPower(),clientMenu.getPower(),"source actualweldermenuHE words");equal(fresh.getConsumption(),clientMenu.getConsumption(),"source actualweldermenuconsumption");}
            }finally{var current=level.getBlockEntity(pos);var items=reassignedItems(current);if(items!=null)for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);for(var tank:reassignedTanks(current))tank.setFill(0);level.removeBlock(pos,false);}}}finally{manager.replaceRecipes(saved);}helper.succeed();}

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "researchRefineryFiniteFaults")
    public static void researchDryCoolingStrictFailureAndRefineryLiquidFireUseSourceExplosionFlagsAndRecovery(GameTestHelper helper) throws Exception {var level=helper.getLevel();var failures=new ArrayList<String>();var seen=new java.util.concurrent.atomic.AtomicReference<net.minecraft.world.level.Explosion>();java.util.function.Consumer<net.minecraftforge.event.level.ExplosionEvent.Start> observe=e->{if(e.getLevel()==level){seen.set(e.getExplosion());e.setCanceled(true);}};net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(observe);var fire=net.minecraft.world.level.Explosion.class.getDeclaredField("fire");fire.setAccessible(true);var radius=net.minecraft.world.level.Explosion.class.getDeclaredField("radius");radius.setAccessible(true);var pos=helper.absolutePos(new BlockPos(334000,150,130000));level.getChunkAt(pos);level.setBlock(pos,ModBlocks.REACTOR_RESEARCH.get().defaultBlockState(),Block.UPDATE_ALL);var host=(ResearchReactorBlockEntity)level.getBlockEntity(pos);try{var disk=host.saveWithoutMetadata();disk.putInt("heat",50001);host.load(disk);ResearchReactorBlockEntity.tick(level,pos,host.getBlockState(),host);equal(50000,host.getHeat(),"source research cools dry1 before strictmaxfailure gate");check(!host.isRemoved()&&seen.get()==null,"source equalityaftercool stayssafe");host.getItems().setStackInSlot(0,new ItemStack(Items.DIRT,7));disk=host.saveWithoutMetadata();disk.putInt("heat",50002);host.load(disk);ResearchReactorBlockEntity.tick(level,pos,host.getBlockState(),host);check(host.isRemoved()&&seen.get()!=null,"source max+1aftercool triggersactualfault");check(radius.getFloat(seen.get())==18F,"source researchfault radius18");if(fire.getBoolean(seen.get()))failures.add("Research createExplosion18 smoking-only wrongly startsfire");check(level.getBlockState(pos.above()).is(ModBlocks.CORIUM_BLOCK.get()),"source researchfault leavescorium middle");for(int slot=0;slot<12;slot++)check(host.getItems().getStackInSlot(slot).isEmpty(),"source researchfault clears12owneditems");level.setBlock(pos,ModBlocks.REACTOR_RESEARCH.get().defaultBlockState(),Block.UPDATE_ALL);var fresh=(ResearchReactorBlockEntity)level.getBlockEntity(pos);check(fresh!=host&&fresh.getHeat()==0,"source researchactualnewmachine recoversfreshheat");}finally{level.removeBlock(pos,false);level.removeBlock(pos.above(),false);level.removeBlock(pos.above(2),false);}
        var refPos=pos.east(64);level.getChunkAt(refPos);level.setBlock(refPos,ModBlocks.MACHINE_REFINERY.get().defaultBlockState(),Block.UPDATE_ALL);var refinery=(RefineryBlockEntity)level.getBlockEntity(refPos);try{for(var tank:refinery.getAllTanks())tank.setFill(100);refinery.explode();var cow=net.minecraft.world.entity.EntityType.COW.create(level);cow.setPos(refPos.getX()+.5,refPos.getY()+2,refPos.getZ()+.5);level.addFreshEntity(cow);RefineryBlockEntity.serverTick(level,refPos,refinery.getBlockState(),refinery);for(var tank:refinery.getAllTanks())equal(90,tank.getFill(),"source damagedrefinery burns10ofeachremainingpool");check(cow.isOnFire(),"source damagedrefinery ignitesactualnearbycow");cow.discard();var fresh=new RefineryBlockEntity(refPos,refinery.getBlockState());fresh.load(refinery.saveWithoutMetadata());check(fresh.isExploded()&&fresh.isOnFire(),"source refinery damagedfire flags survivefreshdisk");var initialClient=new RefineryBlockEntity(refPos,refinery.getBlockState());initialClient.handleUpdateTag(refinery.getUpdateTag());if(!initialClient.isExploded()||!initialClient.isOnFire())failures.add("Refinery initialsnapshot omitsdamage/fire flags");seen.set(null);refinery.tryExtinguish(HbmExtinguishType.WATER);check(seen.get()!=null&&radius.getFloat(seen.get())==5F,"source wateronburningrefinery liquid triggers5blast");if(!fire.getBoolean(seen.get()))failures.add("Refinery waterliquid newExplosion5 firetrue lost");refinery.tryExtinguish(HbmExtinguishType.FOAM);check(!refinery.isOnFire(),"source foam stopsresidualfire");RefineryBlockEntity.serverTick(level,refPos,refinery.getBlockState(),refinery);for(var tank:refinery.getAllTanks())equal(90,tank.getFill(),"source extinguishedrefinery retainsremainingfuel");refinery.repair();check(!refinery.isExploded(),"source repair clearsdamage");}finally{for(var tank:refinery.getAllTanks())tank.setFill(0);level.removeBlock(refPos,false);net.minecraftforge.common.MinecraftForge.EVENT_BUS.unregister(observe);}check(failures.isEmpty(),"source finitefault explosion differences:"+failures);helper.succeed();}

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "petroFiniteControlsAndCadence")
    public static void petroCatalystsEnergyIdentifierAndCrackFractionHydroCadenceKeepSourceFiniteControls(GameTestHelper helper){var level=helper.getLevel();var player=FakePlayerFactory.getMinecraft(level);long time=level.getGameTime();int index=0;try{for(var block:List.of(ModBlocks.MACHINE_REFINERY.get(),ModBlocks.MACHINE_CATALYTIC_REFORMER.get(),ModBlocks.MACHINE_VACUUM_DISTILL.get(),ModBlocks.MACHINE_HYDROTREATER.get(),ModBlocks.MACHINE_CATALYTIC_CRACKER.get(),ModBlocks.MACHINE_FRACTION_TOWER.get())){var pos=helper.absolutePos(new BlockPos(336000+index++*64,150,130000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=(HbmEnergyAndFluidBlockEntity)level.getBlockEntity(pos);var tanks=host.getAllTanks();int profile=index-1;var input=tanks.get(0);try{var type=profile==0?HbmFluids.HOTOIL:profile==1?HbmFluids.NAPHTHA:profile==5?HbmFluids.HEAVYOIL:HbmFluids.OIL;if(host instanceof RefineryBlockEntity ref){var id=new ItemStack(ModItems.FLUID_IDENTIFIER_MULTI.get());FluidIdentifierItem.setType(id,type,true);ref.getItems().setStackInSlot(12,id);}else{var remote=(LegacyRemoteFluidMachineBlockEntity)host;if(remote.getItems()!=null){int slot=profile==2?11:9;var id=new ItemStack(ModItems.FLUID_IDENTIFIER_MULTI.get());FluidIdentifierItem.setType(id,type,true);remote.getItems().setStackInSlot(slot,id);}else remote.setInputTypeFromIdentifier(type);}((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(401);tickPetro(level,pos,host);check(input.getTankType()==type,"source identifier selected before recipe/network");input.setFill(300);host.setPower(19999);if(profile==3){tanks.get(1).setFill(5);}if(profile==4)tanks.get(1).setFill(600);((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(402);if(profile==1||profile==3){tickPetro(level,pos,host);equal(300,input.getFill(),"source missingcatalyst stops refinerybranch");var remote=(LegacyRemoteFluidMachineBlockEntity)host;remote.getItems().setStackInSlot(10,new ItemStack(ModItems.CATALYTIC_CONVERTER.get()));tickPetro(level,pos,host);equal(300,input.getFill(),"source19999HE strict20kcostgate");host.setPower(20000);tickPetro(level,pos,host);equal(200,input.getFill(),"source20k/catalyst ready resumes");equal(1,remote.getItems().getStackInSlot(10).getCount(),"source catalystneverconsumed");}
                    if(profile==4){tickPetro(level,pos,host);equal(300,input.getFill(),"source crack skipsnonmultiple5");((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(405);tickPetro(level,pos,host);equal(100,input.getFill(),"source crack fifthtick performs2wholeops");}if(profile==5){tickPetro(level,pos,host);equal(300,input.getFill(),"source fraction skipsnonmultiple10");((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(410);tickPetro(level,pos,host);equal(200,input.getFill(),"source fraction tenthtick exactly1op");}if(profile==3){input.setFill(300);tanks.get(1).setFill(5);host.setPower(20000);((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(403);tickPetro(level,pos,host);equal(300,input.getFill(),"source hydro skipsoddtick");}
                }finally{var items=reassignedItems(host);if(items!=null)for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);for(var tank:tanks)tank.setFill(0);level.removeBlock(pos,false);}}}finally{((net.minecraft.world.level.storage.ServerLevelData)level.getLevelData()).setGameTime(time);}helper.succeed();}

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "cokerSourceHeatAuthority")
    public static void cokerPullsOnlyPositiveHeatDifferenceKeepsEqualHeatAndCapThenPausesBlockedProducts(GameTestHelper helper){var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(338000,150,130000));level.getChunkAt(pos);level.setBlock(pos,ModBlocks.MACHINE_COKER.get().defaultBlockState(),Block.UPDATE_ALL);level.setBlock(pos.below(),ModBlocks.HEATER_HEATEX.get().defaultBlockState(),Block.UPDATE_ALL);var host=(CokerBlockEntity)level.getBlockEntity(pos);var source=(HeaterHeatexBlockEntity)level.getBlockEntity(pos.below());try{var disk=host.saveWithoutMetadata();disk.putInt("heat",50000);host.load(disk);var heat=source.saveWithoutMetadata();heat.putInt("heatEnergy",100000);source.load(heat);LegacyRemoteFluidMachineBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(62500,host.getHeat(),"source coker exactceilpositive50000difference*.25");equal(87500,source.getHeatStored(),"source belowheatauthority debitedexact12500 once");heat=source.saveWithoutMetadata();heat.putInt("heatEnergy",62500);source.load(heat);LegacyRemoteFluidMachineBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(62500,host.getHeat(),"source equalheats do notpassivecool");heat.putInt("heatEnergy",62000);source.load(heat);LegacyRemoteFluidMachineBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(62438,host.getHeat(),"source belowcoolersource passivecool=max(heat/1000,1)");disk=host.saveWithoutMetadata();disk.putInt("heat",100000);disk.putInt("prog",19000);host.load(disk);heat.putInt("heatEnergy",200000);source.load(heat);host.getAllTanks().get(0).setTankType(HbmFluids.BITUMEN);host.getAllTanks().get(0).setFill(16000);host.getItems().setStackInSlot(1,new ItemStack(ModItems.legacyItem("coke_petroleum").get(),64));LegacyRemoteFluidMachineBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(100000,host.getHeat(),"source fullheat stops pullingandblockedoutput preservesheat");equal(200000,source.getHeatStored(),"source fullheat neverdebitsbelowheat");equal(19000,host.getProgress(),"source blockedcoker keepspartialprogress");host.getItems().setStackInSlot(1,ItemStack.EMPTY);LegacyRemoteFluidMachineBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(0,host.getProgress(),"source releasedcoker output finishesone20koperation");equal(0,host.getAllTanks().get(0).getFill(),"source recovery consumesexact16B once");var id=new ItemStack(ModItems.FLUID_IDENTIFIER_MULTI.get());FluidIdentifierItem.setType(id,HbmFluids.SOURGAS,true);host.getItems().setStackInSlot(0,id);LegacyRemoteFluidMachineBlockEntity.serverTick(level,pos,host.getBlockState(),host);check(host.getAllTanks().get(0).getTankType()==HbmFluids.SOURGAS,"source cokeractualordinaryidentifier switchesrecipeinput");}finally{for(var tank:host.getAllTanks())tank.setFill(0);host.getItems().setStackInSlot(0,ItemStack.EMPTY);host.getItems().setStackInSlot(1,ItemStack.EMPTY);level.removeBlock(pos,false);level.removeBlock(pos.below(),false);}helper.succeed();}

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "selectorDynamicReaderAudit")
    public static void bothSelectorVariantsRestoreDynamicLongHeBeforeFreshDiskSnapshotAndStandaloneBinary(GameTestHelper helper){var level=helper.getLevel();var failures=new ArrayList<String>();int index=0;for(var block:List.of(ModBlocks.MACHINE_PRECASS.get(),ModBlocks.MACHINE_PUREX.get())){var pos=helper.absolutePos(new BlockPos(340000+index++*64,150,130000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=(LegacyGenericSelectorMachineBlockEntity)level.getBlockEntity(pos);try{var disk=host.saveWithoutMetadata();disk.putLong("power",4294967313L);disk.putLong("maxPower",8000000000L);disk.remove("Energy");host.load(disk);if(host.getPower()!=4294967313L)failures.add(block+" freshdisk HE="+host.getPower());var field=LegacyGenericSelectorMachineBlockEntity.class.getDeclaredField("energy");field.setAccessible(true);var storage=(com.hbm.ntm.energy.HbmEnergyStorage)field.get(host);storage.setMaxPower(8000000000L);storage.setPower(4294967313L);var client=(LegacyGenericSelectorMachineBlockEntity)host.getType().create(pos,host.getBlockState());client.handleUpdateTag(host.getUpdateTag());if(client.getPower()!=4294967313L||client.getMaxPower()!=8000000000L)failures.add(block+" initialsnapshotHE/cap="+client.getPower()+"/"+client.getMaxPower());client=(LegacyGenericSelectorMachineBlockEntity)host.getType().create(pos,host.getBlockState());var data=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());host.serializeLegacyBufPacket(data);client.deserializeLegacyBufPacket(data);data.release();if(client.getPower()!=4294967313L)failures.add(block+" initialbinaryHE="+client.getPower());}catch(ReflectiveOperationException failure){throw new AssertionError(failure);}finally{level.removeBlock(pos,false);}}check(failures.isEmpty(),"source selector rawdynamic reader differences:"+failures);helper.succeed();}

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "autocrafterRemainderAndActualMenu")
    public static void autocrafterReturnsContainerOnlyAfterLastIngredientAndGhostControlsReachActualMenu(GameTestHelper helper){var level=helper.getLevel();var player=FakePlayerFactory.getMinecraft(level);var manager=level.getRecipeManager();var saved=List.copyOf(manager.getRecipes());var recipes=new ArrayList<net.minecraft.world.item.crafting.Recipe<?>>(saved);recipes.add(new net.minecraft.world.item.crafting.ShapelessRecipe(new net.minecraft.resources.ResourceLocation("hbm_ntm_rebirth","audit_autocraft_bucket"),"",net.minecraft.world.item.crafting.CraftingBookCategory.MISC,new ItemStack(Items.DIAMOND),net.minecraft.core.NonNullList.of(net.minecraft.world.item.crafting.Ingredient.EMPTY,net.minecraft.world.item.crafting.Ingredient.of(Items.WATER_BUCKET))));manager.replaceRecipes(recipes);var pos=helper.absolutePos(new BlockPos(342000,150,130000));level.getChunkAt(pos);level.setBlock(pos,ModBlocks.MACHINE_AUTOCRAFTER.get().defaultBlockState(),Block.UPDATE_ALL);var host=(AutocrafterBlockEntity)level.getBlockEntity(pos);try{host.getItems().setStackInSlot(0,new ItemStack(Items.WATER_BUCKET));host.updatePatternSlot(0,host.getItems().getStackInSlot(0));host.getItems().setStackInSlot(10,new ItemStack(Items.WATER_BUCKET));host.setPower(10000);AutocrafterBlockEntity.serverTick(level,pos,host.getBlockState(),host);check(host.getItems().getStackInSlot(10).is(Items.BUCKET),"source lastcontainer ingredient returns bucket tosameinputslot");equal(9900,host.getPower(),"source containercraft spends100HE");equal(1,host.getItems().getStackInSlot(19).getCount(),"source exactlyonecontainercraft output");var view=host.getCapability(ForgeCapabilities.ITEM_HANDLER,Direction.NORTH).orElseThrow(AssertionError::new);check(view.extractItem(0,1,false).is(Items.BUCKET),"source mismatchingcraftremainder automatableout");host.getItems().setStackInSlot(10,new ItemStack(Items.WATER_BUCKET,2));AutocrafterBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(1,host.getItems().getStackInSlot(10).getCount(),"source overstackedcontainer input consumesone");check(host.getItems().getStackInSlot(10).is(Items.WATER_BUCKET),"source remainderonlyplacedwheninputempty");var serverMenu=new com.hbm.ntm.menu.AutocrafterMenu(1,player.getInventory(),host);player.getInventory().setItem(0,new ItemStack(Items.DIRT,7));serverMenu.setCarried(new ItemStack(Items.DIRT,7));serverMenu.clicked(1,0,ClickType.PICKUP,player);equal(7,serverMenu.getCarried().getCount(),"source ghosttemplate doesn'tconsume carriedstack");check(host.getItems().getStackInSlot(1).is(Items.DIRT),"source ghosttemplate actualslotcontrol");serverMenu.setCarried(ItemStack.EMPTY);host.getItems().setStackInSlot(1,ItemStack.EMPTY);host.updatePatternSlot(1,ItemStack.EMPTY);host.nextMode(0);var client=new AutocrafterBlockEntity(pos,host.getBlockState());client.handleUpdateTag(host.getUpdateTag());equal(host.getPower(),client.getPower(),"source autocrafter initialsnapshot realHE");var wire=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());host.serializeLegacyBufPacket(wire);client.deserializeLegacyBufPacket(wire);equal(0,wire.readableBytes(),"source autocrafter binary complete");wire.release();equal(host.getRecipeCount(),client.getRecipeCount(),"source autocrafter binary recipeCount");equal(host.getRecipeIndex(),client.getRecipeIndex(),"source autocrafter binary recipeIndex");for(int slot=0;slot<9;slot++){client.getItems().setStackInSlot(slot,host.getItems().getStackInSlot(slot).copy());equal(host.getModeIndex(slot),client.getModeIndex(slot),"source all9 nullable matcher modes plus inventoryslot channel roundtrip");}var clientMenu=new com.hbm.ntm.menu.AutocrafterMenu(1,player.getInventory(),client);bridgeActualMenuWords(new com.hbm.ntm.menu.AutocrafterMenu(1,player.getInventory(),host),clientMenu);equal(host.getPower(),clientMenu.getPower(),"source autocrafter actualmenuHE");}finally{for(int slot=0;slot<21;slot++)host.getItems().setStackInSlot(slot,ItemStack.EMPTY);player.getInventory().clearContent();level.removeBlock(pos,false);manager.replaceRecipes(saved);}helper.succeed();}

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "annihilatorFinitePoolAndMenu")
    public static void annihilatorBurnsWholeTrashAndFluidBeforeOneRequestKeepsStrictPayoutNbtAndBigIntegerMenu(GameTestHelper helper){var level=helper.getLevel();var player=FakePlayerFactory.getMinecraft(level);var manager=level.getRecipeManager();var saved=List.copyOf(manager.getRecipes());var recipes=new ArrayList<net.minecraft.world.item.crafting.Recipe<?>>(saved);recipes.add(new com.hbm.ntm.recipe.AnnihilatorRecipe(new net.minecraft.resources.ResourceLocation("hbm_ntm_rebirth","audit_annihilator_dirt"),com.hbm.ntm.world.saveddata.AnnihilatorSavedData.PoolKey.item(Items.DIRT),List.of(new com.hbm.ntm.recipe.AnnihilatorRecipe.Milestone(java.math.BigInteger.valueOf(7),new ItemStack(Items.DIAMOND)))));manager.replaceRecipes(recipes);var pos=helper.absolutePos(new BlockPos(344000,150,130000));level.getChunkAt(pos);level.setBlock(pos,ModBlocks.MACHINE_ANNIHILATOR.get().defaultBlockState(),Block.UPDATE_ALL);var host=(AnnihilatorBlockEntity)level.getBlockEntity(pos);var data=com.hbm.ntm.world.saveddata.AnnihilatorSavedData.getData(level);String name="audit_"+pos.getX();var poolControl=new CompoundTag();poolControl.putString("pool",name);host.receiveControl(player,poolControl);try{host.getItems().setStackInSlot(0,new ItemStack(Items.DIRT,7));host.getItems().setStackInSlot(8,new ItemStack(Items.DIRT));host.getItems().setStackInSlot(9,new ItemStack(Items.DIRT,2));host.getTank().setTankType(HbmFluids.WATER);host.getTank().setFill(17);AnnihilatorBlockEntity.serverTick(level,pos,host.getBlockState(),host);check(host.getItems().getStackInSlot(0).isEmpty(),"source annihilator burns entiretrash7 beforemonitor/request");equal(0,host.getTank().getFill(),"source annihilator burns entire17mB");check(data.getLegacyAmount(name,new com.hbm.inventory.RecipesCommon.ComparableStack(new ItemStack(Items.DIRT)).makeSingular()).equals(java.math.BigInteger.valueOf(8)),"source pool credits7trash+1request exactly");check(data.getLegacyAmount(name,HbmFluids.WATER).equals(java.math.BigInteger.valueOf(17)),"source fluidpool credits17exact");check(host.getMonitorBigInt().equals(java.math.BigInteger.valueOf(7)),"source monitor sampledaftertrash before one request");equal(1,host.getItems().getStackInSlot(9).getCount(),"source only1request processedper tick");check(host.getItems().getStackInSlot(2).is(Items.DIAMOND)&&host.getItems().getStackInSlot(10).is(Items.DIAMOND),"source trashmilestone and forcedrequest payouts exact");var named=new ItemStack(Items.DIAMOND,1);named.getOrCreateTag().putString("owner","strict");host.getItems().setStackInSlot(10,named.copy());AnnihilatorBlockEntity.serverTick(level,pos,host.getBlockState(),host);check(host.getItems().getStackInSlot(9).isEmpty(),"source mismatchedrequest output stillconsumesrequest");check(ItemStack.matches(named,host.getItems().getStackInSlot(10)),"source request payoutstrictNBT rejectsmerging andlosespayout");for(int slot=2;slot<=7;slot++)host.getItems().setStackInSlot(slot,new ItemStack(Items.STONE,64));String fullName=name+"_full";poolControl.putString("pool",fullName);host.receiveControl(player,poolControl);host.getItems().setStackInSlot(0,new ItemStack(Items.DIRT,7));AnnihilatorBlockEntity.serverTick(level,pos,host.getBlockState(),host);check(host.getItems().getStackInSlot(0).isEmpty(),"source fullpayoutslots do notblocktrash destruction");for(int slot=2;slot<=7;slot++)check(host.getItems().getStackInSlot(slot).is(Items.STONE)&&host.getItems().getStackInSlot(slot).getCount()==64,"source payoutlost when6slots full preservesexistingNBTauthority");var big=new java.math.BigInteger("1234567890123456789012345678901234567890");data.setAmount(fullName,com.hbm.ntm.world.saveddata.AnnihilatorSavedData.PoolKey.itemMeta(new ItemStack(Items.DIRT),0),big);AnnihilatorBlockEntity.serverTick(level,pos,host.getBlockState(),host);check(host.getMonitorBigInt().equals(big),"source monitor arbitraryprecision pool exact");var client=new AnnihilatorBlockEntity(pos,host.getBlockState());client.handleUpdateTag(host.getUpdateTag());check(client.getMonitorBigInt().equals(big)&&client.getPool().equals(fullName),"source initialsnapshot BigInteger/text exact");var wire=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());host.serializeLegacyBufPacket(wire);client.deserializeLegacyBufPacket(wire);equal(0,wire.readableBytes(),"source UTF8pool+intlengthBigInteger packet consumed");wire.release();var menu=new com.hbm.ntm.menu.AnnihilatorMenu(1,player.getInventory(),client);check(menu.getMonitorBigInt().equals(big)&&menu.getPool().equals(fullName),"source actual annihilator menu readsarbitraryprecision runtime");var disk=host.saveWithoutMetadata();check(!disk.contains("monitorBigInt"),"source monitor neverworldpersistent");var fresh=new AnnihilatorBlockEntity(pos,host.getBlockState());fresh.load(disk);check(fresh.getMonitorBigInt().signum()==0&&fresh.getPool().equals(fullName),"source pool persists while monitorreset freshdisk");poolControl.putString("pool","");host.receiveControl(player,poolControl);check(host.getPool().equals(fullName),"source emptypoolcontrol rejected");}finally{for(int slot=0;slot<11;slot++)host.getItems().setStackInSlot(slot,ItemStack.EMPTY);host.getTank().setFill(0);data.pools.remove(name);data.pools.remove(name+"_full");level.removeBlock(pos,false);manager.replaceRecipes(saved);}helper.succeed();}

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "selectorsTwoProductionAlgorithms")
    public static void precassAndPurexRunSelectedRecipesThroughPartialDiskAndSourceUpgradeBounds(GameTestHelper helper){var level=helper.getLevel();var player=FakePlayerFactory.getMinecraft(level);var manager=level.getRecipeManager();var saved=List.copyOf(manager.getRecipes());var recipes=new ArrayList<net.minecraft.world.item.crafting.Recipe<?>>(saved);for(var kind:List.of(com.hbm.ntm.recipe.GenericMachineRecipe.Machine.PRECASS,com.hbm.ntm.recipe.GenericMachineRecipe.Machine.PUREX))recipes.add(new com.hbm.ntm.recipe.GenericMachineRecipe(new net.minecraft.resources.ResourceLocation("hbm_ntm_rebirth","audit_selector_"+kind.name().toLowerCase(java.util.Locale.ROOT)),kind,"audit_selector_"+kind.name().toLowerCase(java.util.Locale.ROOT),4,20000,List.of(com.hbm.ntm.recipe.HbmIngredient.of(Items.DIRT,1)),List.of(new HbmFluidStack(HbmFluids.WATER,7)),List.of(com.hbm.ntm.recipe.HbmItemOutput.of(new ItemStack(Items.STONE))),List.of(new HbmFluidStack(HbmFluids.OIL,11)),List.of(),ItemStack.EMPTY,false,com.hbm.ntm.recipe.GenericMachineRecipeExtraData.EMPTY,null,null));manager.replaceRecipes(recipes);int index=0;try{for(var block:List.of(ModBlocks.MACHINE_PRECASS.get(),ModBlocks.MACHINE_PUREX.get())){var pos=helper.absolutePos(new BlockPos(346000+index++*64,150,130000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var old=(LegacyGenericSelectorMachineBlockEntity)level.getBlockEntity(pos);boolean purex=block==ModBlocks.MACHINE_PUREX.get();String recipe="audit_selector_"+(purex?"purex":"precass");try{check(old.selectRecipe(recipe),"source normal selector accepts available publicrecipe");old.getItems().setStackInSlot(4,new ItemStack(Items.DIRT));old.getInputTank(0).setFill(7);old.setPower(2000000);for(int slot=purex?7:13;slot<(purex?13:22);slot++)old.getItems().setStackInSlot(slot,new ItemStack(Items.STONE,64));LegacyGenericSelectorMachineBlockEntity.serverTick(level,pos,old.getBlockState(),old);equal(2000000,old.getPower(),"source fulloutput selectors consume noHE");equal(1,old.getItems().getStackInSlot(4).getCount(),"source fulloutput selectors retain feed");equal(7,old.getInputTank(0).getFill(),"source fulloutput selectors retain fluid");for(int slot=purex?7:13;slot<(purex?13:22);slot++)old.getItems().setStackInSlot(slot,ItemStack.EMPTY);for(int tick=0;tick<2;tick++)LegacyGenericSelectorMachineBlockEntity.serverTick(level,pos,old.getBlockState(),old);check(old.getProgress()==.5D,"source bothselectors process normallyindependentclientarm");equal(1960000,old.getPower(),"source bothselectors exact2*20kHE");var fresh=(LegacyGenericSelectorMachineBlockEntity)old.getType().create(pos,old.getBlockState());fresh.load(old.saveWithoutMetadata());level.removeBlockEntity(pos);level.setBlockEntity(fresh);for(int tick=0;tick<2;tick++)LegacyGenericSelectorMachineBlockEntity.serverTick(level,pos,fresh.getBlockState(),fresh);equal(1920000,fresh.getPower(),"source partialdisk selectors resume onlyremainingtwoHEticks");equal(0,fresh.getInputTank(0).getFill(),"source selectorwater7 consumedonce");equal(11,fresh.getOutputTank(0).getFill(),"source selectoroil11 producedonce");int output=purex?7:13;check(fresh.getItems().getStackInSlot(4).isEmpty()&&fresh.getItems().getStackInSlot(output).is(Items.STONE),"source selectoroneinput/output exact");var client=(LegacyGenericSelectorMachineBlockEntity)fresh.getType().create(pos,fresh.getBlockState());client.handleUpdateTag(fresh.getUpdateTag());var serverMenu=fresh.createMenu(1,player.getInventory(),player);var clientMenu=client.createMenu(1,player.getInventory(),player);bridgeActualMenuWords(serverMenu,clientMenu);equal(fresh.getPower(),purex?((com.hbm.ntm.menu.PurexMenu)clientMenu).getPower():((com.hbm.ntm.menu.PrecassMenu)clientMenu).getPower(),"source actualselector menuHE words");for(var upgrade:List.of(ModItems.UPGRADE_SPEED_3.get(),ModItems.UPGRADE_POWER_3.get(),ModItems.UPGRADE_OVERDRIVE_3.get())){fresh.getItems().setStackInSlot(4,new ItemStack(Items.DIRT));fresh.getInputTank(0).setFill(7);fresh.getOutputTank(0).setFill(0);fresh.getItems().setStackInSlot(2,new ItemStack(upgrade));fresh.setPower(2000000);LegacyGenericSelectorMachineBlockEntity.serverTick(level,pos,fresh.getBlockState(),fresh);long cost=upgrade==ModItems.UPGRADE_SPEED_3.get()?80000:upgrade==ModItems.UPGRADE_POWER_3.get()?5000:220000;equal(2000000-cost,fresh.getPower(),"source selector speed/power/overdrive exactHE");}check(!fresh.selectRecipe("audit_nonexistent"),"source selection rejects unknownrecipe");}finally{var current=level.getBlockEntity(pos);var items=((LegacyGenericSelectorMachineBlockEntity)current).getItems();for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);for(var tank:((LegacyGenericSelectorMachineBlockEntity)current).getAllTanks())tank.setFill(0);level.removeBlock(pos,false);}}}finally{manager.replaceRecipes(saved);}helper.succeed();}

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "lastThreeNaturalDisk", timeoutTicks = 2000)
    public static void autocrafterTwoSelectorsAndAnnihilatorNaturalDiskKeepFreshOwnersAndOnlySourceResources(GameTestHelper helper){var level=helper.getLevel();var blocks=List.of(ModBlocks.MACHINE_AUTOCRAFTER.get(),ModBlocks.MACHINE_PRECASS.get(),ModBlocks.MACHINE_PUREX.get(),ModBlocks.MACHINE_ANNIHILATOR.get());var positions=new ArrayList<BlockPos>();var olds=new ArrayList<net.minecraft.world.level.block.entity.BlockEntity>();int[] phase=new int[4];for(int i=0;i<4;i++){var anchor=helper.absolutePos(new BlockPos(348000+i*96,150,130000));var pos=new BlockPos((anchor.getX()&~15)+8,anchor.getY(),(anchor.getZ()&~15)+8);positions.add(pos);var chunk=new net.minecraft.world.level.ChunkPos(pos);level.setChunkForced(chunk.x,chunk.z,true);level.setBlock(pos,blocks.get(i).defaultBlockState(),Block.UPDATE_ALL);var host=level.getBlockEntity(pos);olds.add(host);if(host instanceof AutocrafterBlockEntity auto){auto.setPower(9999);auto.getItems().setStackInSlot(10,new ItemStack(Items.DIRT,3));}else if(host instanceof LegacyGenericSelectorMachineBlockEntity selector){selector.setPower(9999);selector.getItems().setStackInSlot(4,new ItemStack(Items.DIRT,3));selector.getInputTank(0).setTankType(HbmFluids.WATER);selector.getInputTank(0).setFill(17);}else{var annihilator=(AnnihilatorBlockEntity)host;var seed=annihilator.saveWithoutMetadata();seed.putString("pool","");annihilator.load(seed);annihilator.getTank().setTankType(HbmFluids.WATER);annihilator.getTank().setFill(17);annihilator.getItems().setStackInSlot(0,new ItemStack(Items.DIRT,3));}host.setChanged();}helper.runAfterDelay(1900,()->{if(java.util.Arrays.stream(phase).anyMatch(p->p!=3)){for(var pos:positions){var chunk=new net.minecraft.world.level.ChunkPos(pos);level.setChunkForced(chunk.x,chunk.z,false);}helper.fail("last3naturaldisk "+java.util.Arrays.toString(phase));}});helper.onEachTick(()->{try{for(int i=0;i<4;i++){var pos=positions.get(i);var old=olds.get(i);var chunk=new net.minecraft.world.level.ChunkPos(pos);if(phase[i]==0){if(!level.areEntitiesLoaded(chunk.toLong()))continue;level.setChunkForced(chunk.x,chunk.z,false);phase[i]=1;}else if(phase[i]==1){if(level.getChunkSource().hasChunk(chunk.x,chunk.z)||!old.isRemoved())continue;level.setChunkForced(chunk.x,chunk.z,true);level.getChunkAt(pos);phase[i]=2;}else if(phase[i]==2){if(!level.areEntitiesLoaded(chunk.toLong()))continue;var fresh=level.getBlockEntity(pos);check(fresh!=old&&fresh!=null&&!fresh.isRemoved(),"source last3natural ownerfresh "+blocks.get(i));if(fresh instanceof AutocrafterBlockEntity auto){equal(9999,auto.getPower(),"source autocrafter naturalHE exact");equal(3,auto.getItems().getStackInSlot(10).getCount(),"source autocrafter naturalcargo3");auto.getItems().setStackInSlot(10,ItemStack.EMPTY);}else if(fresh instanceof LegacyGenericSelectorMachineBlockEntity selector){equal(9999,selector.getPower(),"source selectornaturalHE exact");equal(17,selector.getInputTank(0).getFill(),"source selector naturalfluid17");equal(3,selector.getItems().getStackInSlot(4).getCount(),"source selector naturalcargo3");selector.getItems().setStackInSlot(4,ItemStack.EMPTY);selector.getInputTank(0).setFill(0);}else{var annihilator=(AnnihilatorBlockEntity)fresh;equal(17,annihilator.getTank().getFill(),"source emptypool blocksburn naturalfluid17");equal(3,annihilator.getItems().getStackInSlot(0).getCount(),"source emptypool blocksburn naturaltrash3");check(annihilator.getPool().isEmpty()&&annihilator.getMonitorBigInt().signum()==0,"source diskkeepspool andresetsmonitor");annihilator.getTank().setFill(0);annihilator.getItems().setStackInSlot(0,ItemStack.EMPTY);}level.removeBlock(pos,false);level.setChunkForced(chunk.x,chunk.z,false);phase[i]=3;}}if(java.util.Arrays.stream(phase).allMatch(p->p==3))helper.succeed();}catch(RuntimeException|AssertionError failure){for(var pos:positions){var chunk=new net.minecraft.world.level.ChunkPos(pos);level.setChunkForced(chunk.x,chunk.z,false);}helper.fail(failure.getMessage());}});}

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "annihilatorRadiationSourceAction")
    public static void annihilatorActualRadioactiveTrashAndSingleRequestApplySourceOffsetAndClampedRadiation(GameTestHelper helper){var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(350000,150,130000));level.getChunkAt(pos);level.setBlock(pos,ModBlocks.MACHINE_ANNIHILATOR.get().defaultBlockState().setValue(HorizontalMachineBlock.FACING,Direction.NORTH),Block.UPDATE_ALL);var host=(AnnihilatorBlockEntity)level.getBlockEntity(pos);var radPos=pos.south(3).above(9);var player=FakePlayerFactory.getMinecraft(level);String pool="rad_audit_"+pos.getX();var control=new CompoundTag();control.putString("pool",pool);host.receiveControl(player,control);try{ItemStack fuel=ItemStack.EMPTY;for(var candidate:ModItems.ZIRNOX_ROD_ITEMS){var stack=new ItemStack(candidate.get());if(com.hbm.hazard.HazardSystem.getHazardLevelFromStack(stack,com.hbm.hazard.HazardRegistry.RADIATION)>0){fuel=stack;break;}}check(!fuel.isEmpty(),"source existingregisteredradioactive rod available");float rad=com.hbm.hazard.HazardSystem.getHazardLevelFromStack(fuel,com.hbm.hazard.HazardRegistry.RADIATION);com.hbm.handler.radiation.ChunkRadiationManager.setRadiation(level,radPos,0);host.getItems().setStackInSlot(0,fuel.copy());AnnihilatorBlockEntity.serverTick(level,pos,host.getBlockState(),host);check(Math.abs(com.hbm.handler.radiation.ChunkRadiationManager.getRadiation(level,radPos)-Math.min(rad*5F,1000F))<.001,"source wholetrash radiation appliesatback3/y9 with1000cap");float before=com.hbm.handler.radiation.ChunkRadiationManager.getRadiation(level,radPos);host.getItems().setStackInSlot(9,fuel.copyWithCount(2));AnnihilatorBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(1,host.getItems().getStackInSlot(9).getCount(),"source radiationrequest burnsoneperactualtick");check(Math.abs(com.hbm.handler.radiation.ChunkRadiationManager.getRadiation(level,radPos)-before-Math.min(rad*5F,1000F))<.001,"source single request invokesradiationonce");}finally{com.hbm.handler.radiation.ChunkRadiationManager.setRadiation(level,radPos,0);com.hbm.ntm.world.saveddata.AnnihilatorSavedData.getData(level).pools.remove(pool);for(int slot=0;slot<11;slot++)host.getItems().setStackInSlot(slot,ItemStack.EMPTY);level.removeBlock(pos,false);}helper.succeed();}

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkCraneRuntimeDiskBoundary")
    public static void rbmkAllEighteenKindsKeepCraneIndicatorRuntimeOnlyWhileBaseResourcesPersist(GameTestHelper helper) {
        var level=helper.getLevel(); int index=0; var failures=new ArrayList<String>();
        for(var registry:List.of(ModBlocks.RBMK_BLANK,ModBlocks.RBMK_MODERATOR,ModBlocks.RBMK_REFLECTOR,ModBlocks.RBMK_ABSORBER,ModBlocks.RBMK_ROD,ModBlocks.RBMK_ROD_MOD,ModBlocks.RBMK_ROD_REASIM,ModBlocks.RBMK_ROD_REASIM_MOD,ModBlocks.RBMK_BOILER,ModBlocks.RBMK_HEATER,ModBlocks.RBMK_COOLER,ModBlocks.RBMK_OUTGASSER,ModBlocks.RBMK_STORAGE,ModBlocks.RBMK_CONTROL,ModBlocks.RBMK_CONTROL_MOD,ModBlocks.RBMK_CONTROL_AUTO,ModBlocks.RBMK_CONTROL_REASIM,ModBlocks.RBMK_CONTROL_REASIM_AUTO)) {
            var pos=helper.absolutePos(new BlockPos(352000+index++*64,160,130000));level.getChunkAt(pos);var host=RBMKFluidGameTests.placeColumn(level,pos,registry);
            try {var initial=host.saveWithoutMetadata();initial.putDouble("heat",137.5);initial.putInt("reasimWater",17);initial.putInt("reasimSteam",23);host.load(initial);host.setCraneIndicator(11);
                var disk=host.saveWithoutMetadata();if(disk.contains("craneIndicator"))failures.add(host.kind()+" world persists craneIndicator");var fresh=RBMKColumnBlockEntity.create(pos,host.getBlockState());fresh.load(disk);if(fresh.craneIndicator()!=0)failures.add(host.kind()+" freshdisk crane="+fresh.craneIndicator());check(fresh.saveWithoutMetadata().getDouble("heat")==137.5,"source eachkind base heat persists");equal(17,fresh.saveWithoutMetadata().getInt("reasimWater"),"source eachkind REAwater persists");equal(23,fresh.saveWithoutMetadata().getInt("reasimSteam"),"source eachkind REAsteam persists");
                var client=RBMKColumnBlockEntity.create(pos,host.getBlockState());client.handleUpdateTag(host.getUpdateTag());equal(11,client.craneIndicator(),"source eachkind runtime snapshot crane");var buf=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());host.serializeLegacyBufPacket(buf);client.deserializeLegacyBufPacket(buf);equal(0,buf.readableBytes(),"source eachkind exact packet consumed");buf.release();equal(11,client.craneIndicator(),"source eachkind binary crane remains11");
            } finally {level.removeBlock(pos,false);}
        }
        equal(18,index,"source finite18column variants");check(failures.isEmpty(),"source runtime crane must notworldpersist:"+failures);helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkAutoloaderPartialDiskActualExchange")
    public static void rbmkAutoloaderPartialDiskResumesOnlyRemainingStrokeAndSyncsSourceRuntimeToActualMenu(GameTestHelper helper) {
        var level=helper.getLevel();var core=helper.absolutePos(new BlockPos(354000,160,130000));level.getChunkAt(core);var column=RBMKFluidGameTests.placeColumn(level,core,ModBlocks.RBMK_ROD);var pos=core.above(com.hbm.ntm.neutron.RBMKStructureDimensions.columnHeightAboveCore()+1);var block=ModBlocks.RBMK_AUTOLOADER.get();var state=block.defaultBlockState();level.setBlock(pos,state,Block.UPDATE_ALL);((com.hbm.ntm.multiblock.LegacyMultiblockPlaceable)block).completeDirectMultiblockPlacement(level,pos,state,null,new ItemStack(block));var old=(RBMKAutoloaderBlockEntity)level.getBlockEntity(pos);var player=FakePlayerFactory.getMinecraft(level);RBMKAutoloaderBlockEntity fresh=null;
        var rod=new ItemStack(ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get());var item=(com.hbm.ntm.item.RBMKFuelRodItem)rod.getItem();item.setLegacyDefaultState(rod);rod.getOrCreateTag().putString("disk_owner","new");var spent=rod.copy();spent.getOrCreateTag().putString("disk_owner","old");var fuelState=item.getState(spent);fuelState.setRemainingYield(item.getSpec().totalYield()*.49D);item.setState(spent,fuelState);
        var snapshotPos = pos.east();
        try {check(column.autoloaderLoadFuelRod(spent),"source seed oldtargetrod");((net.minecraftforge.items.IItemHandlerModifiable)old.items()).setStackInSlot(0,rod.copy());var disk=old.saveWithoutMetadata();disk.putDouble("piston",.98);disk.putBoolean("ret",false);disk.putInt("delay",0);disk.putInt("cycle",65);old.load(disk);for(int tick=0;tick<2;tick++)RBMKAutoloaderBlockEntity.serverTick(level,pos,state,old);check(Math.abs(old.piston()-.99)<.000001,"source partialstroke .98 advances .005 pertick");disk=old.saveWithoutMetadata();fresh=new RBMKAutoloaderBlockEntity(pos,state);fresh.load(disk);level.removeBlockEntity(pos);level.setBlockEntity(fresh);check(fresh.hasCompleteLayout(),"source freshdisk loader retains actual layout authority");equal(65,fresh.cycle(),"source disk cycle65");check(Math.abs(fresh.piston()-.99)<.000001,"source disk .99stroke exact");
            // Use another installed host to receive the snapshot. A detached host at pos would be stale.
            level.setBlock(snapshotPos, state, Block.UPDATE_ALL);
            ((com.hbm.ntm.multiblock.LegacyMultiblockPlaceable) block).completeDirectMultiblockPlacement(
                    level, snapshotPos, state, null, new ItemStack(block));
            var client = (RBMKAutoloaderBlockEntity) level.getBlockEntity(snapshotPos);
            check(client != null && client.hasCompleteLayout(), "separate snapshot receiver is fully formed");
            ((net.minecraftforge.items.IItemHandlerModifiable)client.items()).setStackInSlot(8,new ItemStack(Items.DIRT,7));
            client.handleUpdateTag(fresh.getUpdateTag());
            equal(7,client.items().getStackInSlot(8).getCount(),"source narrow autoloader initialsnapshot preserves separate menu cargo");
            client.onDataPacket(null,fresh.getUpdatePacket());
            equal(7,client.items().getStackInSlot(8).getCount(),"source narrow autoloader BEpacket preserves separate menu cargo");
            check(Math.abs(client.renderPiston()-.99)<.000001,"source initialsnapshot piston independentinventory");
            var buf=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            fresh.serializeLegacyBufPacket(buf);
            client.deserializeLegacyBufPacket(buf);
            equal(0,buf.readableBytes(),"source loadedbase doublepiston intcycle packet exact");
            buf.release();
            var serverMenu=new com.hbm.ntm.menu.RBMKAutoloaderMenu(1,player.getInventory(),fresh);
            var clientMenu=new com.hbm.ntm.menu.RBMKAutoloaderMenu(1,player.getInventory(),client);
            bridgeActualMenuWords(serverMenu,clientMenu);
            equal(65,clientMenu.getCycle(),"source actualmenu cycle signedshort bridge");
            for(int tick=0;tick<2;tick++)RBMKAutoloaderBlockEntity.serverTick(level,pos,state,fresh);check(ItemStack.matches(rod,column.fuelRod()),"source fresh partialdisk only2moreticks installs newrod");check(fresh.items().getStackInSlot(0).isEmpty()&&ItemStack.matches(spent,fresh.items().getStackInSlot(9)),"source oldrod firstoutput9 exact owner once");check(Math.abs(old.saveWithoutMetadata().getDouble("piston")-.99)<.000001,"source oldhost notadvanced byfresh resume");var after=fresh.saveWithoutMetadata();equal(40,after.getInt("delay"),"source exchange restores40delay");check(after.getBoolean("ret"),"source exchange entersretraction");RBMKAutoloaderBlockEntity.serverTick(level,pos,state,fresh);equal(39,fresh.saveWithoutMetadata().getInt("delay"),"source nexttick delays beforemotion");check(ItemStack.matches(spent,fresh.items().getStackInSlot(9))&&ItemStack.matches(rod,column.fuelRod()),"source nosecondexchange duringretraction");
        } finally {
            if (level.getBlockEntity(snapshotPos) instanceof RBMKAutoloaderBlockEntity receiver) {
                receiver.removeItemsForDrop();
            }
            level.removeBlock(snapshotPos, false);
            var current=fresh==null?old:fresh;((net.minecraftforge.items.IItemHandlerModifiable)current.items()).setStackInSlot(0,ItemStack.EMPTY);((net.minecraftforge.items.IItemHandlerModifiable)current.items()).setStackInSlot(9,ItemStack.EMPTY);column.rodMenuItems().setStackInSlot(0,ItemStack.EMPTY);level.removeBlock(pos,false);level.removeBlock(core,false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkOutgasserSourceOutputAndPartialDisk")
    public static void rbmkOutgasserStrictFluxThresholdPartialDiskNamedMetadataOutputAndBlockedRecoveryKeepSourceAccounting(GameTestHelper helper) {
        var level=helper.getLevel();var player=FakePlayerFactory.getMinecraft(level);var manager=level.getRecipeManager();var saved=List.copyOf(manager.getRecipes());var recipes=new ArrayList<net.minecraft.world.item.crafting.Recipe<?>>(saved);var product=new ItemStack(Items.IRON_INGOT);product.setDamageValue(5);recipes.add(new com.hbm.ntm.recipe.OutgasserRecipe(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID,"audit_rbmk_outgasser"),com.hbm.ntm.recipe.HbmIngredient.of(Items.DIRT,1),java.util.Optional.of(product),java.util.Optional.of(new HbmFluidStack(HbmFluids.TRITIUM,7)),false,-100));manager.replaceRecipes(recipes);var pos=helper.absolutePos(new BlockPos(356000,160,130000));level.getChunkAt(pos);var old=RBMKFluidGameTests.placeColumn(level,pos,ModBlocks.RBMK_OUTGASSER);RBMKColumnBlockEntity fresh=null;
        try {old.outgasserItems().setStackInSlot(0,new ItemStack(Items.DIRT,3));var named=product.copy();named.getOrCreateTag().putString("ordinary","preserve");old.outgasserItems().setStackInSlot(1,named);var node=new com.hbm.ntm.neutron.RBMKNeutronHandler.RBMKNeutronNode(old,old);old.receiveFlux(new com.hbm.ntm.neutron.RBMKNeutronHandler.RBMKNeutronStream(node,new net.minecraft.world.phys.Vec3(1,0,0),5000,0));check(old.outgasserProgress()==5000,"source slowflux contributes5000 to nameditem/meta output");fresh=RBMKColumnBlockEntity.create(pos,old.getBlockState());fresh.load(old.saveWithoutMetadata());level.removeBlockEntity(pos);level.setBlockEntity(fresh);check(fresh.hasOperationalLayout()&&fresh.outgasserProgress()==5000,"source partialdisk outgasser preserves5000");node=new com.hbm.ntm.neutron.RBMKNeutronHandler.RBMKNeutronNode(fresh,fresh);fresh.receiveFlux(new com.hbm.ntm.neutron.RBMKNeutronHandler.RBMKNeutronStream(node,new net.minecraft.world.phys.Vec3(1,0,0),5000,0));check(fresh.outgasserProgress()==10000&&fresh.outgasserItems().getStackInSlot(0).getCount()==3,"source equality10000 doesnotprocess");var client=RBMKColumnBlockEntity.create(pos,fresh.getBlockState());client.handleUpdateTag(fresh.getUpdateTag());var wire=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());fresh.serializeLegacyBufPacket(wire);client.deserializeLegacyBufPacket(wire);equal(0,wire.readableBytes(),"source outgasser runtime packet complete");wire.release();var menu=new com.hbm.ntm.menu.RBMKOutgasserMenu(1,player.getInventory(),client);bridgeActualMenuWords(new com.hbm.ntm.menu.RBMKOutgasserMenu(1,player.getInventory(),fresh),menu);check(menu.getProgress()==10000,"source actual outgasser doubleprogress menu exact");fresh.receiveFlux(new com.hbm.ntm.neutron.RBMKNeutronHandler.RBMKNeutronStream(node,new net.minecraft.world.phys.Vec3(1,0,0),1,0));equal(2,fresh.outgasserItems().getStackInSlot(0).getCount(),"source flux>10000 consumes onefeed");equal(2,fresh.outgasserItems().getStackInSlot(1).getCount(),"source item/meta output merges namedordinaryNBT");check("preserve".equals(fresh.outgasserItems().getStackInSlot(1).getTag().getString("ordinary")),"source output existingNBT preserved");equal(7,fresh.outgasserGasTank().getFill(),"source gas7 producedonce");check(fresh.outgasserProgress()==0,"source progress resets0 rather than carryoverflow");fresh.outgasserItems().setStackInSlot(1,product.copyWithCount(64));fresh.receiveFlux(new com.hbm.ntm.neutron.RBMKNeutronHandler.RBMKNeutronStream(node,new net.minecraft.world.phys.Vec3(1,0,0),10001,0));equal(2,fresh.outgasserItems().getStackInSlot(0).getCount(),"source fulloutput blocks feeddebit");equal(7,fresh.outgasserGasTank().getFill(),"source fulloutput blocks gascredit");fresh.outgasserItems().setStackInSlot(1,product.copy());fresh.outgasserItems().getStackInSlot(1).setDamageValue(6);check(!fresh.canProcessFlux(),"source differentmetadata stillblocks");fresh.outgasserItems().setStackInSlot(1,ItemStack.EMPTY);fresh.receiveFlux(new com.hbm.ntm.neutron.RBMKNeutronHandler.RBMKNeutronStream(node,new net.minecraft.world.phys.Vec3(1,0,0),10001,0));equal(1,fresh.outgasserItems().getStackInSlot(0).getCount(),"source unblocked sourceprocess consumesone");equal(14,fresh.outgasserGasTank().getFill(),"source unblocked secondgas7 exact");check(old.saveWithoutMetadata().getDouble("progress")==5000,"source oldowner notadvanced byfreshhost");
        } finally {var current=fresh==null?old:fresh;current.outgasserItems().setStackInSlot(0,ItemStack.EMPTY);current.outgasserItems().setStackInSlot(1,ItemStack.EMPTY);current.outgasserGasTank().setFill(0);level.removeBlock(pos,false);manager.replaceRecipes(saved);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkHeaterIdentifierAndConverter")
    public static void rbmkHeaterActualIdentifierSelectsBeforeHeatingKeepsItemAndExactBlockedConversion(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(358000,160,130000));level.getChunkAt(pos);var host=RBMKFluidGameTests.placeColumn(level,pos,ModBlocks.RBMK_HEATER);var player=FakePlayerFactory.getMinecraft(level);
        try {var id=new ItemStack(ModItems.FLUID_IDENTIFIER_MULTI.get());FluidIdentifierItem.setType(id,HbmFluids.WATER,true);host.heaterItems().setStackInSlot(0,id.copy());host.heaterFeedTank().setTankType(HbmFluids.COOLANT);host.heaterFeedTank().setFill(17);RBMKColumnBlockEntity.serverTick(level,pos,host.getBlockState(),host);check(host.heaterFeedTank().getTankType()==HbmFluids.WATER&&host.heaterFeedTank().getFill()==0,"source heater same-slot identifier selects WATER and clears oldfluid");check(ItemStack.matches(id,host.heaterItems().getStackInSlot(0)),"source heater identifier not consumed");host.heaterFeedTank().setFill(17);RBMKColumnBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(17,host.heaterFeedTank().getFill(),"source sameidentifier retains samefluid remainder");var trait=HbmFluids.WATER.getTrait(HeatableFluidTrait.class);var step=trait.getFirstStep();host.heaterFeedTank().setFill(step.amountRequired()*3);host.heaterOutputTank().setFill(host.heaterOutputTank().getMaxFill());var disk=host.saveWithoutMetadata();disk.putDouble("heat",step.producedType().getTemperature()+1000);host.load(disk);int before=host.heaterFeedTank().getFill();RBMKColumnBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(before,host.heaterFeedTank().getFill(),"source heater fulloutput pausesinput");host.heaterOutputTank().setFill(0);disk=host.saveWithoutMetadata();disk.putDouble("heat",step.producedType().getTemperature()+1000);host.load(disk);RBMKColumnBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(0,host.heaterFeedTank().getFill(),"source heater clearedoutput consumes exactly3wholeops");equal(step.amountProduced()*3,host.heaterOutputTank().getFill(),"source heater wholeops product exact");var client=RBMKColumnBlockEntity.create(pos,host.getBlockState());client.handleUpdateTag(host.getUpdateTag());var buf=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());host.serializeLegacyBufPacket(buf);client.deserializeLegacyBufPacket(buf);equal(0,buf.readableBytes(),"source heater packet complete");buf.release();var fresh=RBMKColumnBlockEntity.create(pos,host.getBlockState());fresh.load(host.saveWithoutMetadata());equal(step.amountProduced()*3,fresh.heaterOutputTank().getFill(),"source heater product disk owned byfreshhost");check(ItemStack.matches(id,fresh.heaterItems().getStackInSlot(0)),"source heater ordinary identifier survivesdisk");
        } finally {host.heaterItems().setStackInSlot(0,ItemStack.EMPTY);host.heaterFeedTank().setFill(0);host.heaterOutputTank().setFill(0);level.removeBlock(pos,false);}
        helper.succeed();
    }

    @GameTest(templateNamespace=HbmNtm.MOD_ID,template="empty",batch="noncoreTeslaWorldAndActualZap")
    public static void noncoreTeslaWorldResetsSourcePowerButRuntimeTargetsKeepCurrentClientAndActualZapSpecials(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(362000,300,130000));for(int chunkX=-1;chunkX<=1;chunkX++)for(int chunkZ=-1;chunkZ<=1;chunkZ++)level.getChunkAt(pos.offset(chunkX*16,0,chunkZ*16));var host=new TeslaBlockEntity(pos,ModBlocks.TESLA.get().defaultBlockState());host.setLevel(level);host.setPower(12345);var disk=host.saveWithoutMetadata();check(!disk.contains("power")&&!disk.contains("Energy"),"source Tesla has no worldpersistent HE field including inherited Energy");var fresh=new TeslaBlockEntity(pos,host.getBlockState());fresh.load(disk);equal(0,fresh.getPower(),"source Tesla freshworld HE0");var origin=host.sourcePosition();var cow=new net.minecraft.world.entity.animal.Cow(net.minecraft.world.entity.EntityType.COW,level);cow.moveTo(origin.x+2,origin.y-.7,origin.z,0,0);cow.setNoAi(true);level.addFreshEntity(cow);var creeper=new net.minecraft.world.entity.monster.Creeper(net.minecraft.world.entity.EntityType.CREEPER,level);creeper.moveTo(origin.x-2,origin.y-.8,origin.z,0,0);creeper.setNoAi(true);level.addFreshEntity(creeper);var cat=new net.minecraft.world.entity.animal.Ocelot(net.minecraft.world.entity.EntityType.OCELOT,level);cat.moveTo(origin.x,origin.y-.3,origin.z+2,0,0);cat.setNoAi(true);level.addFreshEntity(cat);
        try {TeslaBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(7345,host.getPower(),"source Tesla tick spends5000");check(creeper.isPowered(),"source Tesla actual creeper charged; beams="+host.getTargets()+" accessor="+noncoreReadField(host,"CREEPER_POWERED"));check(cow.getHealth()<cow.getMaxHealth(),"source Tesla actual ordinary target harmed");equal(2,host.getTargets().size(),"source Tesla excludes ocelot while two actualtargets retained");var client=new TeslaBlockEntity(pos,host.getBlockState());client.handleUpdateTag(host.getUpdateTag());equal(7345,client.getPower(),"modern Tesla initialsnapshot currentHE bridge");equal(2,client.getTargets().size(),"source Tesla firsttracking snapshot targetbeam2");client.onDataPacket(null,host.getUpdatePacket());equal(2,client.getTargets().size(),"source Tesla BEpacket targetbeam2");var wire=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());host.serializeLegacyBufPacket(wire);client.deserializeLegacyBufPacket(wire);equal(0,wire.readableBytes(),"modern Tesla wire allfields consumed");wire.release();equal(2,client.getTargets().size(),"source Tesla runtimewire targetbeam2");equal(7345,client.getPower(),"modern Tesla wireHE bridge retained");} finally {cow.discard();creeper.discard();cat.discard();}
        helper.succeed();
    }

    @GameTest(templateNamespace=HbmNtm.MOD_ID,template="empty",batch="noncoreAllTurretFiniteStateMatrix")
    public static void noncoreThirteenTurretsSourceRorControlsDiskRuntimeAndActualMenusKeepIndependentOwners(GameTestHelper helper) {
        var level=helper.getLevel();var player=FakePlayerFactory.getMinecraft(level);var failures=new ArrayList<String>();int index=0;
        for(var registry:List.of(ModBlocks.TURRET_CHEKHOV,ModBlocks.TURRET_FRIENDLY,ModBlocks.TURRET_JEREMY,ModBlocks.TURRET_RICHARD,ModBlocks.TURRET_TAUON,ModBlocks.TURRET_HOWARD,ModBlocks.TURRET_SENTRY,ModBlocks.TURRET_HOWARD_DAMAGED,ModBlocks.TURRET_SENTRY_DAMAGED,ModBlocks.TURRET_MAXWELL,ModBlocks.TURRET_ARTY,ModBlocks.TURRET_HIMARS,ModBlocks.TURRET_FRITZ)) {
            var pos=helper.absolutePos(new BlockPos(364000+index++*64,160,130000));level.getChunkAt(pos);var state=registry.get().defaultBlockState();var host=(com.hbm.ntm.turret.TurretBlockEntityBase)((net.minecraft.world.level.block.EntityBlock)registry.get()).newBlockEntity(pos,state);host.setLevel(level);boolean damaged=host instanceof com.hbm.ntm.turret.DamagedTurretBlockEntityBase;
            host.getItems().setStackInSlot(0,new ItemStack(ModItems.TURRET_CHIP.get()));host.getItems().setStackInSlot(1,new ItemStack(Items.DIRT,7));host.setPower(65537);var disk=host.saveWithoutMetadata();disk.putBoolean("isOn",false);disk.putInt("stattrak",65537);disk.putInt("loaded",17);disk.putShort("mode",(short)1);disk.putShort("type",(short)0);disk.putInt("ammo",7);host.load(disk);if(host instanceof com.hbm.ntm.turret.TurretFritzBlockEntity fritz){fritz.getTank().setTankType(HbmFluids.DIESEL);fritz.getTank().setFill(17);}
            com.hbm.ntm.api.redstoneoverradio.ROR.run(host,"setActive!1");com.hbm.ntm.api.redstoneoverradio.ROR.run(host,"targetPlayers!1");com.hbm.ntm.api.redstoneoverradio.ROR.run(host,"targetAnimals!1");com.hbm.ntm.api.redstoneoverradio.ROR.run(host,"targetMobs!0");com.hbm.ntm.api.redstoneoverradio.ROR.run(host,"targetMachines!0");com.hbm.ntm.api.redstoneoverradio.ROR.run(host,"addWhitelist!audit_owner");if(!host.targetPlayers()||!host.targetFriendly()||host.targetHostile()||host.targetMachines()||!host.getWhitelist().contains("audit_owner")||!host.isOn())failures.add(registry.getId()+" source7ROR入口未生效");
            var fresh=(com.hbm.ntm.turret.TurretBlockEntityBase)((net.minecraft.world.level.block.EntityBlock)registry.get()).newBlockEntity(pos,state);fresh.load(host.saveWithoutMetadata());equal(host.getPower(),fresh.getPower(),"eachTurret saved HE exact variantcap");equal(7,fresh.getItems().getStackInSlot(1).getCount(),"eachTurret ordinarycargo7 saved");equal(65537,fresh.getStattrak(),"eachTurret source stattrakint persists");if(fresh instanceof com.hbm.ntm.turret.TurretHowardBlockEntity machine)equal(17,machine.getLoaded(),"source Howardloaded17 persists");if(fresh instanceof com.hbm.ntm.turret.TurretRichardBlockEntity machine)equal(17,machine.getLoaded(),"source Richardloaded17 persists");if(fresh instanceof com.hbm.ntm.turret.TurretArtyBlockEntity machine)equal(1,machine.getMode(),"source Artymode1 persists");if(fresh instanceof com.hbm.ntm.turret.TurretHimarsBlockEntity machine){equal(1,machine.getMode(),"source HIMARSmode1 persists");equal(0,machine.getTypeLoaded(),"source HIMARStype0 persists");equal(7,machine.getAmmoLoaded(),"source HIMARSammo7 persists");}if(fresh instanceof com.hbm.ntm.turret.TurretFritzBlockEntity machine)equal(17,machine.getTank().getFill(),"source Fritzdisk17fuel");var client=(com.hbm.ntm.turret.TurretBlockEntityBase)((net.minecraft.world.level.block.EntityBlock)registry.get()).newBlockEntity(pos,state);client.getItems().setStackInSlot(1,new ItemStack(Items.STONE,3));client.handleUpdateTag(host.getUpdateTag());equal(3,client.getItems().getStackInSlot(1).getCount(),"eachTurret initialsnapshot doesn't overwrite menuinventory");var wire=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());host.serializeLegacyBufPacket(wire);client.deserializeLegacyBufPacket(wire);equal(0,wire.readableBytes(),"eachTurret modernwire allsourcefields consumed");wire.release();equal(host.getPower(),client.getPower(),"eachTurret clientHE exactvariantcap");equal(65537,client.getStattrak(),"eachTurret clientstatcount exact");if(!damaged){var menu=new com.hbm.ntm.menu.TurretMenu(1,player.getInventory(),client);bridgeActualMenuWords(new com.hbm.ntm.menu.TurretMenu(1,player.getInventory(),host),menu);equal(host.getPower(),menu.getPower(),"11actualTurretmenu signedshort HE");equal(65537,menu.getStattrak(),"11actualTurretmenu stattrakint");}else check(host.createMenu(1,player.getInventory(),player)==null,"2damaged retain noGUI");
            com.hbm.ntm.api.redstoneoverradio.ROR.run(host,"removeWhitelist!audit_owner");if(!host.getWhitelist().isEmpty())failures.add(registry.getId()+" removeWhitelist未生效");for(int slot=0;slot<11;slot++)host.getItems().setStackInSlot(slot,ItemStack.EMPTY);
        }equal(13,index,"finite13turretrows");check(failures.isEmpty(),failures.toString());helper.succeed();
    }

    @GameTest(templateNamespace=HbmNtm.MOD_ID,template="empty",batch="noncoreRadarScreenPackBeforeReset")
    public static void noncoreRadarScreenSendsLastLinkedSnapshotBeforeResetAndNeverPersistsScanPayload(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(366000,160,130000));level.getChunkAt(pos);var sent=new ArrayList<Boolean>();var screen=new RadarScreenBlockEntity(pos,ModBlocks.MACHINE_RADAR_SCREEN.get().defaultBlockState()){@Override public boolean networkPackNT(int range){sent.add(isLinked());return true;}};screen.setLevel(level);screen.receiveRadarSnapshot(com.hbm.ntm.api.entity.RadarScreenSnapshot.linked(pos.west(5),1000,List.of()));sent.clear();RadarScreenBlockEntity.serverTick(level,pos,screen.getBlockState(),screen);check(sent.size()==1&&sent.get(0),"source screen serializes linked payload BEFORE clearing this tick");check(!screen.isLinked()&&screen.getScanResultSnapshot().entries().isEmpty(),"source screen ends tick cleared awaiting next radarupdate");var disk=screen.saveWithoutMetadata();var fresh=new RadarScreenBlockEntity(pos,screen.getBlockState());fresh.load(disk);check(!fresh.isLinked(),"source screen link neverworldpersisted");helper.succeed();
    }

    @GameTest(templateNamespace=HbmNtm.MOD_ID,template="empty",batch="noncoreTurretFiniteFireAlgorithms")
    public static void noncoreThirteenTurretFiringAlgorithmsConsumeOneSourceOperationAndKeepBlockedResources(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;
        for(var registry:List.of(ModBlocks.TURRET_CHEKHOV,ModBlocks.TURRET_FRIENDLY,ModBlocks.TURRET_JEREMY,ModBlocks.TURRET_RICHARD,ModBlocks.TURRET_TAUON,ModBlocks.TURRET_HOWARD,ModBlocks.TURRET_SENTRY,ModBlocks.TURRET_HOWARD_DAMAGED,ModBlocks.TURRET_SENTRY_DAMAGED,ModBlocks.TURRET_MAXWELL,ModBlocks.TURRET_ARTY,ModBlocks.TURRET_HIMARS,ModBlocks.TURRET_FRITZ)) {
            var pos=helper.absolutePos(new BlockPos(368000+index++*64,160,130000));level.getChunkAt(pos);var state=registry.get().defaultBlockState();var host=(com.hbm.ntm.turret.TurretBlockEntityBase)((net.minecraft.world.level.block.EntityBlock)registry.get()).newBlockEntity(pos,state);host.setLevel(level);var victim=new net.minecraft.world.entity.animal.Cow(net.minecraft.world.entity.EntityType.COW,level);victim.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);victim.setHealth(1000);victim.setNoAi(true);victim.moveTo(pos.getX()+20,pos.getY()+2,pos.getZ(),0,0);level.addFreshEntity(victim);noncoreField(host,"target",victim);noncoreField(host,"targetPos",victim.position());host.setPower(host.getMaxPower());
            try {
                boolean damaged=host instanceof com.hbm.ntm.turret.DamagedTurretBlockEntityBase;boolean howard=host instanceof com.hbm.ntm.turret.TurretHowardBlockEntity;boolean howardDamaged=host instanceof com.hbm.ntm.turret.TurretHowardDamagedBlockEntity;boolean sentryDamaged=host instanceof com.hbm.ntm.turret.TurretSentryDamagedBlockEntity;
                if(host instanceof com.hbm.ntm.turret.TurretMaxwellBlockEntity) {
                    host.getItems().setStackInSlot(1,new ItemStack(ModItems.UPGRADE_POWER_3.get()));host.getItems().setStackInSlot(2,new ItemStack(ModItems.UPGRADE_POWER_3.get()));host.getItems().setStackInSlot(3,new ItemStack(ModItems.UPGRADE_SPEED_3.get()));host.getItems().setStackInSlot(4,new ItemStack(ModItems.UPGRADE_OVERDRIVE_3.get()));noncoreInvoke(host,"updateServerTick");equal(8200,((Number)noncoreInvoke(host,"getConsumption")).longValue(),"source Maxwell two power3 slots sum6 not max3");long before=host.getPower();float health=victim.getHealth();noncoreInvoke(host,"updateFiringTick");equal(before-82000,host.getPower(),"source Maxwell shot spends10xconsumption");check(Math.abs(health-victim.getHealth()-9.25F)<.001,"balanced Maxwell base1 plus speed3*.25 plus overdrive3*2.5");host.setPower(81999);health=victim.getHealth();noncoreInvoke(host,"updateFiringTick");equal(81999,host.getPower(),"source Maxwell belowshot demand noHEdebit");check(victim.getHealth()==health,"source Maxwell blocked shot nohurt");
                } else if(host instanceof com.hbm.ntm.turret.TurretFritzBlockEntity fritz) {
                    fritz.getTank().setTankType(HbmFluids.DIESEL);fritz.getTank().setFill(1);noncoreInvoke(host,"updateFiringTick");equal(1,fritz.getTank().getFill(),"source Fritz below2mB doesn'tfire");fritz.getTank().setFill(3);noncoreInvoke(host,"updateFiringTick");equal(1,fritz.getTank().getFill(),"source Fritz exact2mB shotdebit");
                } else if(host instanceof com.hbm.ntm.turret.TurretArtyBlockEntity) {
                    host.getItems().setStackInSlot(1,com.hbm.ntm.artillery.LegacyArtilleryAmmoCatalog.artyDisplayStacks().get(0).copyWithCount(3));noncoreField(host,"mode",1);noncoreField(host,"timer",38);noncoreInvoke(host,"updateFiringTick");equal(3,host.getItems().getStackInSlot(1).getCount(),"source Arty39notfire");noncoreInvoke(host,"updateFiringTick");equal(2,host.getItems().getStackInSlot(1).getCount(),"source Arty cannon40 consumes1shell");
                } else if(host instanceof com.hbm.ntm.turret.TurretHimarsBlockEntity himars) {
                    noncoreField(host,"typeLoaded",0);noncoreField(host,"ammo",3);noncoreField(host,"timer",38);noncoreInvoke(host,"updateFiringTick");equal(3,himars.getAmmoLoaded(),"source HIMARS39notfire");noncoreInvoke(host,"updateFiringTick");equal(2,himars.getAmmoLoaded(),"source HIMARS40consumes1loadedrocket");
                } else if(howardDamaged||sentryDamaged) {
                    if(sentryDamaged) {noncoreField(host,"shotSide",true);noncoreField(host,"timer",9);}else noncoreField(host,"timer",3);noncoreInvoke(host,"updateFiringTick");equal(0,host.getPower(),"source damaged firing noenergy");check(host.getItems().getStackInSlot(1).isEmpty(),"source damaged unlimited shot noammoitemdebit");
                } else {
                    @SuppressWarnings("unchecked") var configs=(List<com.hbm.ntm.bullet.BulletConfig>)noncoreInvoke(host,"getAmmoConfigs");check(!configs.isEmpty(),"source finiteammo familyavailable");var ammoItem=net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(configs.get(0).ammo().itemId());host.getItems().setStackInSlot(1,new ItemStack(ammoItem,3));
                    if(howard) {noncoreInvoke(host,"updateServerTick");equal(2,host.getItems().getStackInSlot(1).getCount(),"source Howard consumes1to load200");equal(200,((com.hbm.ntm.turret.TurretHowardBlockEntity)host).getLoaded(),"source Howard exact200rounds");noncoreField(host,"timer",1);noncoreInvoke(host,"updateFiringTick");equal(199,((com.hbm.ntm.turret.TurretHowardBlockEntity)host).getLoaded(),"source Howard even tick spends1loaded");}
                    else {int timer=host instanceof com.hbm.ntm.turret.TurretFriendlyBlockEntity?24:host instanceof com.hbm.ntm.turret.TurretChekhovBlockEntity?21:host instanceof com.hbm.ntm.turret.TurretJeremyBlockEntity?39:host instanceof com.hbm.ntm.turret.TurretTauonBlockEntity?4:9;noncoreField(host,"timer",timer);if(host instanceof com.hbm.ntm.turret.TurretRichardBlockEntity)noncoreField(host,"loaded",3);noncoreInvoke(host,"updateFiringTick");equal(2,host.getItems().getStackInSlot(1).getCount(),"source "+registry.getId()+" exact1ammo atsourcecadence");host.getItems().setStackInSlot(1,ItemStack.EMPTY);noncoreInvoke(host,"updateFiringTick");check(host.getItems().getStackInSlot(1).isEmpty(),"source absentammo doesn'tinventitem");}
                }
                if(!damaged) {noncoreField(host,"isOn",true);noncoreField(host,"target",null);noncoreField(host,"targetPos",null);host.setPower(host.getMaxPower());long before=host.getPower();long cost=((Number)noncoreInvoke(host,"getConsumption")).longValue();noncoreInvoke(host,"tickTargeting");equal(before-cost,host.getPower(),"source "+registry.getId()+" idleactive exactHEtick");noncoreField(host,"isOn",false);before=host.getPower();noncoreInvoke(host,"tickTargeting");equal(before,host.getPower(),"source disabled skipsactiveHEdebit");}
            }finally {for(var entity:level.getEntities((net.minecraft.world.entity.Entity)null,new net.minecraft.world.phys.AABB(pos).inflate(40),e->e!=victim&&!(e instanceof net.minecraft.world.entity.player.Player)))entity.discard();victim.discard();for(int slot=0;slot<11;slot++)host.getItems().setStackInSlot(slot,ItemStack.EMPTY);}
        }
        equal(13,index,"finite13distinct sourcefire algorithms");helper.succeed();
    }

    @GameTest(templateNamespace=HbmNtm.MOD_ID,template="empty",batch="noncoreBothRadarDurableMapAndRuntime")
    public static void noncoreBothRadarsKeepAltitudePowerClearMapControlsDiskAndActualMenuSourceContracts(GameTestHelper helper) {
        var level=helper.getLevel();var player=FakePlayerFactory.getMinecraft(level);int index=0;
        for(var registry:List.of(ModBlocks.MACHINE_RADAR,ModBlocks.MACHINE_RADAR_LARGE)) {var pos=helper.absolutePos(new BlockPos(370000+index++*64,160,130000));level.getChunkAt(pos);var host=(RadarBlockEntity)((net.minecraft.world.level.block.EntityBlock)registry.get()).newBlockEntity(pos,registry.get().defaultBlockState());host.setLevel(level);host.setMuffled(true);noncoreField(host,"pingTimer",17);host.setPower(500);RadarBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(17,((Number)noncoreReadField(host,"pingTimer")).longValue(),"source muffled radar pauses sonar timer");host.setMuffled(false);equal(0,host.getPower(),"source eachradar equality500 doesonescan");host.setPower(499);RadarBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(0,host.getPower(),"source eachradar belowcost drainsremaining to0");var low=(RadarBlockEntity)((net.minecraft.world.level.block.EntityBlock)registry.get()).newBlockEntity(pos.atY(54),host.getBlockState());low.setLevel(level);low.setPower(499);RadarBlockEntity.serverTick(level,low.getBlockPos(),low.getBlockState(),low);equal(499,low.getPower(),"source altitude54 pauseswithout drainingHE");for(var control:List.of(RadarBlockEntity.CONTROL_SCAN_MISSILES,RadarBlockEntity.CONTROL_SCAN_SHELLS,RadarBlockEntity.CONTROL_SCAN_PLAYERS,RadarBlockEntity.CONTROL_SMART_MODE,RadarBlockEntity.CONTROL_RED_MODE))host.handleClientControl(player,RadarBlockEntity.controlTag(control));host.getMap()[12345]=(byte)93;host.getItems().setStackInSlot(3,new ItemStack(Items.DIRT,7));host.setPower(65537);var fresh=(RadarBlockEntity)((net.minecraft.world.level.block.EntityBlock)registry.get()).newBlockEntity(pos,host.getBlockState());fresh.load(host.saveWithoutMetadata());equal(65537,fresh.getPower(),"source radar HE disk");equal(93,fresh.getMap()[12345],"source radar full40000map persisted");equal(7,fresh.getItems().getStackInSlot(3).getCount(),"source radar ordinaryslotcargo persisted");check(!fresh.isScanMissiles()&&!fresh.isScanShells()&&!fresh.isScanPlayers()&&!fresh.isSmartMode()&&!fresh.isRedMode(),"source radar all5controls durable");var client=(RadarBlockEntity)((net.minecraft.world.level.block.EntityBlock)registry.get()).newBlockEntity(pos,host.getBlockState());client.handleUpdateTag(host.getUpdateTag());var menu=new com.hbm.ntm.menu.RadarMenu(1,player.getInventory(),client);noncoreInitialMenuBridge(new com.hbm.ntm.menu.RadarMenu(1,player.getInventory(),host),menu);equal(65537,menu.getPower(),"source radar actualsignedshort menuHE");check(!menu.scanMissiles()&&!menu.scanShells()&&!menu.scanPlayers()&&!menu.smartMode()&&!menu.redMode(),"source radar realmenuflags");var wire=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());host.serializeLegacyBufPacket(wire);client.deserializeLegacyBufPacket(wire);equal(0,wire.readableBytes(),"source radar both runtimepacket fullyconsumed");wire.release();host.handleClientControl(player,RadarBlockEntity.controlTag(RadarBlockEntity.CONTROL_CLEAR_MAP));RadarBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(0,host.getMap()[12345],"source clearmap control nexttick clears40000map");}
        helper.succeed();
    }

    private static void noncoreInitialMenuBridge(net.minecraft.world.inventory.AbstractContainerMenu server,net.minecraft.world.inventory.AbstractContainerMenu client) {
        server.setSynchronizer(new net.minecraft.world.inventory.ContainerSynchronizer(){
            @Override public void sendInitialData(net.minecraft.world.inventory.AbstractContainerMenu menu,net.minecraft.core.NonNullList<ItemStack> items,ItemStack carried,int[] data){for(int slot=0;slot<data.length;slot++)client.setData(slot,(short)data[slot]);}
            @Override public void sendSlotChange(net.minecraft.world.inventory.AbstractContainerMenu menu,int slot,ItemStack stack){}
            @Override public void sendCarriedChange(net.minecraft.world.inventory.AbstractContainerMenu menu,ItemStack stack){}
            @Override public void sendDataChange(net.minecraft.world.inventory.AbstractContainerMenu menu,int slot,int value){client.setData(slot,(short)value);}
        });server.broadcastChanges();
    }
    private static Object noncoreInvoke(Object target,String name) {try {for(Class<?> type=target.getClass();type!=null;type=type.getSuperclass()){try {var method=type.getDeclaredMethod(name);method.setAccessible(true);return method.invoke(target);}catch(NoSuchMethodException ignored){}}throw new AssertionError("missing reviewed source method "+name);}catch(ReflectiveOperationException failure){throw new AssertionError(failure);}}
    private static Object noncoreReadField(Object target,String name) {try {for(Class<?> type=target.getClass();type!=null;type=type.getSuperclass()){try {var field=type.getDeclaredField(name);field.setAccessible(true);return field.get(target);}catch(NoSuchFieldException ignored){}}throw new AssertionError("missing reviewed source field "+name);}catch(ReflectiveOperationException failure){throw new AssertionError(failure);}}
    private static void noncoreField(Object target,String name,Object value) {try {for(Class<?> type=target.getClass();type!=null;type=type.getSuperclass()){try {var field=type.getDeclaredField(name);field.setAccessible(true);field.set(target,value);return;}catch(NoSuchFieldException ignored){}}throw new AssertionError("missing reviewed source field "+name);}catch(ReflectiveOperationException failure){throw new AssertionError(failure);}}

    @GameTest(templateNamespace=HbmNtm.MOD_ID,template="empty",batch="noncoreHowardDamagedInheritedLoad")
    public static void noncoreDamagedHowardPreservesInheritedOneTimeAmmoLoadAndDiskCounterWithoutRequiringShotAmmo(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(372000,200,130000));level.getChunkAt(pos);var state=ModBlocks.TURRET_HOWARD_DAMAGED.get().defaultBlockState();var host=new com.hbm.ntm.turret.TurretHowardDamagedBlockEntity(pos,state);host.setLevel(level);var config=com.hbm.ntm.bullet.LegacySednaRuntimeBulletConfigs.DGK_NORMAL;host.getItems().setStackInSlot(1,new ItemStack(net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(config.ammo().itemId()),2));com.hbm.ntm.turret.TurretBlockEntityBase.serverTick(level,pos,state,host);equal(1,host.getItems().getStackInSlot(1).getCount(),"source damagedHoward stillinherits oneDGK autoload");equal(200,host.saveWithoutMetadata().getInt("loaded"),"source damagedHoward inherited loaded200 persists");var fresh=new com.hbm.ntm.turret.TurretHowardDamagedBlockEntity(pos,state);fresh.load(host.saveWithoutMetadata());fresh.setLevel(level);com.hbm.ntm.turret.TurretBlockEntityBase.serverTick(level,pos,state,fresh);equal(1,fresh.getItems().getStackInSlot(1).getCount(),"source damagedHoward freshdisk loadedcounter prevents secondammo debit");equal(200,fresh.saveWithoutMetadata().getInt("loaded"),"source damagedHoward shotroutine doesn'tspend inheritedmagazine");equal(0,fresh.getPower(),"protected damagedHoward needs noHE");helper.succeed();
    }

    @GameTest(templateNamespace=HbmNtm.MOD_ID,template="empty",batch="classifiedBlastTopLockAndDisk")
    public static void classifiedBlastDoorTopRedstoneKeepsSourceLockBypassAndPartialDiskResumesOnlyRemainingStroke(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(374000,240,130000));level.getChunkAt(pos);var state=ModBlocks.BLAST_DOOR.get().defaultBlockState();level.setBlock(pos,state,Block.UPDATE_ALL);var host=(BlastDoorBlockEntity)level.getBlockEntity(pos);host.createInitialFrameOrRemoveCore();var disk=host.saveWithoutMetadata();disk.putBoolean("isLocked",true);disk.putInt("lock",123);host.load(disk);check(!host.tryToggle(null),"source locked blast stillrefuses ordinarynullplayercontrol");level.setBlock(pos.east(),net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState(),Block.UPDATE_ALL);BlastDoorBlockEntity.tick(level,pos,state,host);equal(0,host.state(),"source locked blast corepower refused");level.removeBlock(pos.east(),false);BlastDoorBlockEntity.tick(level,pos,state,host);level.setBlock(pos.above(6).east(),net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState(),Block.UPDATE_ALL);BlastDoorBlockEntity.tick(level,pos,state,host);equal(1,host.state(),"source blast top-powered override bypasses lock");check(host.isOpening(),"source blast topedge opens");for(int tick=1;tick<50;tick++)BlastDoorBlockEntity.tick(level,pos,state,host);var fresh=new BlastDoorBlockEntity(pos,state);fresh.load(host.saveWithoutMetadata());level.removeBlockEntity(pos);level.setBlockEntity(fresh);check(fresh.isLocked()&&fresh.saveWithoutMetadata().getInt("timer")==50,"source blast lock andpartial50tick disk persist");for(int tick=0;tick<50;tick++)BlastDoorBlockEntity.tick(level,pos,state,fresh);equal(2,fresh.state(),"source blast remaining50ticks finish once");for(int y=1;y<=5;y++)check(level.isEmptyBlock(pos.above(y)),"source blast fivepassagecells removed");check(level.getBlockState(pos.above(6)).is(ModBlocks.BLAST_DOOR_DUMMY.get()),"source blast permanenttop remains");var client=new BlastDoorBlockEntity(pos,state);client.handleUpdateTag(fresh.getUpdateTag());equal(2,client.state(),"source blast snapshot actualterminalstate");level.removeBlock(pos.above(6).east(),false);level.removeBlock(pos,false);helper.succeed();
    }

    @GameTest(templateNamespace=HbmNtm.MOD_ID,template="empty",batch="classifiedLanternOnlyOwnStateAndActualGlyphid")
    public static void classifiedOrdinaryLanternKeepsNoBehemothWorldFieldsAndAppliesExactSourceGlyphidBlindness(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(376000,240,130000));for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)level.getChunkAt(pos.offset(x*16,0,z*16));var block=ModBlocks.legacyBlock("lantern").get();level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=(LegacyLanternBlockEntity)level.getBlockEntity(pos);check(level.getBlockState(pos.above(4)).is(block),"source lantern fourdummysegments");host.setBroken(true);host.setComTimer(17);var disk=host.saveWithoutMetadata();check(!disk.contains("isBroken")&&!disk.contains("comTimer"),"source ordinarylantern neverworldpersists Behemothstate");var fresh=new LegacyLanternBlockEntity(pos,host.getBlockState());fresh.load(disk);check(!fresh.isBroken()&&fresh.getComTimer()==-1,"source ordinarylantern fresh defaults independent Behemothcarrier");var behemoth=new LanternBehemothBlockEntity(pos,ModBlocks.LANTERN_BEHEMOTH.get().defaultBlockState());behemoth.setBroken(true);behemoth.setComTimer(17);var behemothFresh=new LanternBehemothBlockEntity(pos,behemoth.getBlockState());behemothFresh.load(behemoth.saveWithoutMetadata());check(behemothFresh.isBroken()&&behemothFresh.getComTimer()==17,"source actualBehemoth ownfields remainpersistent");var behemothEmpty=new LanternBehemothBlockEntity(pos,behemoth.getBlockState());behemothEmpty.load(new CompoundTag());equal(0,behemothEmpty.getComTimer(),"source Behemoth missingtimer keeps originalNBT zero default");var glyphid=new com.hbm.entity.mob.glyphid.EntityGlyphid(level);glyphid.moveTo(pos.getX()+2.5,pos.getY()+5.5,pos.getZ()+.5,0,0);glyphid.setNoAi(true);level.addFreshEntity(glyphid);try{var data=(net.minecraft.world.level.storage.ServerLevelData)level.getLevelData();long time=level.getGameTime();data.setGameTime(time-time%20);LegacyLanternBlockEntity.serverTick(level,pos,host.getBlockState(),host);var effect=glyphid.getEffect(net.minecraft.world.effect.MobEffects.BLINDNESS);check(effect!=null&&effect.getDuration()==100&&effect.getAmplifier()==0,"source lantern actualGlyphid100tickblindness atlightheight5.5");data.setGameTime(time);level.removeBlock(pos.above(2),false);check(level.isEmptyBlock(pos)&&level.isEmptyBlock(pos.above(4)),"source lantern segmentremoval clearscore+siblings");}finally{glyphid.discard();for(int y=0;y<=4;y++)level.removeBlock(pos.above(y),false);}helper.succeed();
    }

    @GameTest(templateNamespace=HbmNtm.MOD_ID,template="empty",batch="classifiedTwoBeamOwnersAndSealPointer")
    public static void classifiedBeamMarkersKeepDirectionalMaskDiskIndependentSourceAndSealControllerPointerLifecycle(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(378000,240,130000));for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)level.getChunkAt(pos.offset(x*16,0,z*16));var a=pos.west(4);var b=pos.north(4);com.hbm.ntm.block.LegacySpotlightBlock.propagateBeam(level,a,Direction.EAST,9);com.hbm.ntm.block.LegacySpotlightBlock.propagateBeam(level,b,Direction.SOUTH,9);var beam=(SpotlightBeamBlockEntity)level.getBlockEntity(pos);check(beam.directions().containsAll(List.of(Direction.EAST,Direction.SOUTH)),"source crossing beams keep2independentbits");var fresh=new SpotlightBeamBlockEntity(pos,beam.getBlockState());fresh.load(beam.saveWithoutMetadata());check(fresh.directions().containsAll(List.of(Direction.EAST,Direction.SOUTH)),"source spotlight6bitmask disk");com.hbm.ntm.block.LegacySpotlightBlock.unpropagateBeam(level,a,Direction.EAST);check(level.getBlockState(pos).is(ModBlocks.SPOTLIGHT_BEAM.get())&&((SpotlightBeamBlockEntity)level.getBlockEntity(pos)).directions().equals(List.of(Direction.SOUTH)),"source removingone light retainscrossingowner");com.hbm.ntm.block.LegacySpotlightBlock.unpropagateBeam(level,b,Direction.SOUTH);check(level.isEmptyBlock(pos),"source finaldirection removesbeam");var sourcePos=pos.east(8);var source=new FloodlightBlockEntity(sourcePos,ModBlocks.legacyBlock("floodlight").get().defaultBlockState());source.setLevel(level);noncoreField(source,"on",true);var ends=(BlockPos[])noncoreReadField(source,"lightPos");ends[0]=pos;level.setBlock(pos,ModBlocks.FLOODLIGHT_BEAM.get().defaultBlockState(),Block.UPDATE_ALL);var flood=(FloodlightBeamBlockEntity)level.getBlockEntity(pos);flood.setSource(source,0);var fd=flood.saveWithoutMetadata();equal(sourcePos.getX(),fd.getInt("sourceX"),"source floodpointer disk");var timeData=(net.minecraft.world.level.storage.ServerLevelData)level.getLevelData();long time=level.getGameTime();timeData.setGameTime(time-time%5);FloodlightBeamBlockEntity.tick(level,pos,flood.getBlockState(),flood);check(level.getBlockState(pos).is(ModBlocks.FLOODLIGHT_BEAM.get()),"source floodvalidcurrentindex remains");noncoreField(source,"on",false);FloodlightBeamBlockEntity.tick(level,pos,flood.getBlockState(),flood);check(level.isEmptyBlock(pos),"source floodoff removesownmarker");timeData.setGameTime(time);var hatchPos=pos.above(2);level.setBlock(hatchPos,ModBlocks.SEAL_HATCH.get().defaultBlockState(),Block.UPDATE_ALL);var hatch=(SealHatchBlockEntity)level.getBlockEntity(hatchPos);hatch.setControllerPos(pos.east(2));var hd=hatch.saveWithoutMetadata();var hatchFresh=new SealHatchBlockEntity(hatchPos,hatch.getBlockState());hatchFresh.load(hd);equal(pos.getX()+2,hatchFresh.saveWithoutMetadata().getInt("x1"),"source seal controllerpointer freshdisk");SealHatchBlockEntity.serverTick(level,hatchPos,hatch.getBlockState(),hatch);check(level.isEmptyBlock(hatchPos),"source sealhatch orphan no controllerremovescell");for(int i=-5;i<=5;i++){level.removeBlock(pos.offset(i,0,0),false);level.removeBlock(pos.offset(0,0,i),false);}helper.succeed();
    }

    @GameTest(templateNamespace=HbmNtm.MOD_ID,template="empty",batch="classifiedDemonLampSourceFalloff")
    public static void classifiedDemonLampUsesActualSourceDistanceResistanceAndNearFireThroughExistingHazardLibrary(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(380000,240,130000));for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)level.getChunkAt(pos.offset(x*16,0,z*16));var host=new LegacyDemonLampBlockEntity(pos,ModBlocks.legacyBlock("lamp_demon").get().defaultBlockState());host.setLevel(level);var cow=new net.minecraft.world.entity.animal.Cow(net.minecraft.world.entity.EntityType.COW,level);cow.moveTo(pos.getX()+10.5,pos.getY()+.5-cow.getEyeHeight(),pos.getZ()+.5,0,0);cow.setNoAi(true);level.addFreshEntity(cow);try {com.hbm.ntm.radiation.RadiationData.setRadiation(cow,0);LegacyDemonLampBlockEntity.tick(level,pos,host.getBlockState(),host);check(Math.abs(com.hbm.ntm.radiation.RadiationData.getRadiation(cow)-1000F)<.05,"source demon100000/r2 at10 exact1000rads");var barrier=pos.east(5);level.setBlock(barrier,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),Block.UPDATE_ALL);com.hbm.ntm.radiation.RadiationData.setRadiation(cow,0);LegacyDemonLampBlockEntity.tick(level,pos,host.getBlockState(),host);check(com.hbm.ntm.radiation.RadiationData.getRadiation(cow)<1000F,"source demon sampledexplosionresistance shieldsrad");level.removeBlock(barrier,false);cow.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000);cow.setHealth(1000);cow.moveTo(pos.getX()+1.5,pos.getY()+.5-cow.getEyeHeight(),pos.getZ()+.5,0,0);float before=cow.getHealth();LegacyDemonLampBlockEntity.tick(level,pos,host.getBlockState(),host);check(cow.getHealth()<=before-100F,"source demon len<2 triggers100inFiredamage");}finally{cow.discard();}helper.succeed();
    }

    @GameTest(templateNamespace=HbmNtm.MOD_ID,template="empty",batch="classifiedGenericDoorAllPartialDisk")
    public static void classifiedFourteenGenericDoorsKeepSourcePartialDiskLockCellsAndRuntimeSnapshotsIndependent(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;for(var registry:List.of(ModBlocks.VAULT_DOOR,ModBlocks.FIRE_DOOR,ModBlocks.TRANSITION_SEAL,ModBlocks.SLIDING_BLAST_DOOR,ModBlocks.SLIDING_SEAL_DOOR,ModBlocks.SECURE_ACCESS_DOOR,ModBlocks.ROUND_AIRLOCK_DOOR,ModBlocks.QE_SLIDING_DOOR,ModBlocks.QE_CONTAINMENT,ModBlocks.WATER_DOOR,ModBlocks.SILO_HATCH,ModBlocks.SILO_HATCH_LARGE,ModBlocks.LARGE_VEHICLE_DOOR,ModBlocks.CARGO_DOOR)) {
            var pos=helper.absolutePos(new BlockPos(382000+index++*64,240,130000));level.getChunkAt(pos);var state=registry.get().defaultBlockState();var host=(GenericDoorBlockEntity)((net.minecraft.world.level.block.EntityBlock)registry.get()).newBlockEntity(pos,state);host.setLevel(level);host.open();int half=host.definition().timeToOpen()/2;for(int tick=0;tick<half;tick++)GenericDoorBlockEntity.serverTick(level,pos,state,host);host.lockState().setPins(123);host.lockState().lock(new com.hbm.ntm.util.LegacyLockState.Hooks(){@Override public void stateChanged(){}@Override public void playSound(net.minecraft.world.entity.player.Player player,String sound,float volume,float pitch){}});host.updateRedstonePower(pos.above(),true);var disk=host.saveWithoutMetadata();var fresh=(GenericDoorBlockEntity)((net.minecraft.world.level.block.EntityBlock)registry.get()).newBlockEntity(pos,state);fresh.load(disk);fresh.setLevel(level);equal(half,fresh.openTicks(),"source each14door partialdisk progress");check(fresh.lockState().isLocked()&&fresh.lockState().pins()==123&&fresh.activatedRedstoneCells().contains(pos.above()),"source each14door lock+activatedcells persist");for(int tick=half;tick<host.definition().timeToOpen();tick++)GenericDoorBlockEntity.serverTick(level,pos,state,fresh);equal(GenericDoorBlockEntity.STATE_OPEN,fresh.state(),"source each14door diskremainingticks exactterminal");equal(half,host.openTicks(),"source each14door oldowner notadvanced");var client=(GenericDoorBlockEntity)((net.minecraft.world.level.block.EntityBlock)registry.get()).newBlockEntity(pos,state);client.load(disk);client.handleUpdateTag(fresh.getUpdateTag());equal(GenericDoorBlockEntity.STATE_OPEN,client.state(),"source each14door initialsnapshot terminal");check(client.lockState().isLocked()&&client.activatedRedstoneCells().contains(pos.above()),"source each14door narrowsnapshot retains persistent lock/cells");fresh.updateRedstonePower(pos.above(),false);check(fresh.redstonePower()==-1,"source each14door fallingedge sentinel");check(!fresh.tryToggle((net.minecraft.world.entity.player.Player)null),"source each14door lockedmanualnull refused");}
        equal(14,index,"source all14declarations boundedpartialdisk");helper.succeed();
    }

    private static double sourceWatzSquirt(double value) { return Math.sqrt(value + 1.0D / ((value + 2.0D) * (value + 2.0D))) - 1.0D / (value + 2.0D); }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "icfPulseDisplay")
    public static void icfMenuDisplaysTheSettledPulseIndependentlyOfControllerTickOrder(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        var pos = helper.absolutePos(new BlockPos(286080, 150, 130000));
        level.getChunkAt(pos);
        level.setBlock(pos, ModBlocks.ICF.get().defaultBlockState(), Block.UPDATE_ALL);
        var reactor = (ICFReactorBlockEntity) level.getBlockEntity(pos);
        try {
            var client = new ICFReactorBlockEntity(pos, reactor.getBlockState());
            var menu = new com.hbm.ntm.menu.ICFReactorMenu(1, player.getInventory(), reactor);
            var display = new com.hbm.ntm.menu.ICFReactorMenu(1, player.getInventory(), client);
            bridgeActualMenuWords(menu, display);
            reactor.receiveLaser(4_294_967_297L, 6_000_000_000L);
            reactor.receiveLaser(16L, 2_000_000_000L);
            ICFReactorBlockEntity.serverTick(level, pos, reactor.getBlockState(), reactor);
            menu.broadcastChanges();
            equal(0, reactor.getLaser(), "settled input is no longer available to react");
            equal(4_294_967_313L, display.getLaser(), "menu keeps both settled pulses after the accumulator clears");
            equal(8_000_000_000L, display.getMaxLaser(), "menu uses both matching denominators");
            reactor.receiveLaser(7, 11);
            menu.broadcastChanges();
            equal(4_294_967_313L, display.getLaser(), "a later controller cannot overwrite the settled sample");
            ICFReactorBlockEntity.serverTick(level, pos, reactor.getBlockState(), reactor);
            menu.broadcastChanges();
            equal(7, display.getLaser(), "next tick displays only the late pulse");
            equal(11, display.getMaxLaser(), "next tick displays its own maximum");
            ICFReactorBlockEntity.serverTick(level, pos, reactor.getBlockState(), reactor);
            menu.broadcastChanges();
            equal(0, display.getLaser(), "first idle tick clears the gauge");
            equal(0, display.getMaxLaser(), "first idle tick returns to offline");
        } finally {
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    static void bridgeActualMenuWords(net.minecraft.world.inventory.AbstractContainerMenu server, net.minecraft.world.inventory.AbstractContainerMenu client) {
        server.addSlotListener(new net.minecraft.world.inventory.ContainerListener() {
            @Override public void slotChanged(net.minecraft.world.inventory.AbstractContainerMenu menu, int slot, ItemStack stack) { }
            @Override public void dataChanged(net.minecraft.world.inventory.AbstractContainerMenu menu, int slot, int value) { client.setData(slot, (short) value); }
        }); server.broadcastChanges();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "solarHeatexExactRuntimeAndMenu")
    public static void solarPulseLimitsAndHeatexLiveHeatSettingsReachSnapshotsBinaryAndActualMenuWords(GameTestHelper helper) {
        var level = helper.getLevel(); var player = FakePlayerFactory.getMinecraft(level); var pos = helper.absolutePos(new BlockPos(282000, 150, 130000)); level.getChunkAt(pos); level.setBlock(pos, ModBlocks.MACHINE_SOLAR_BOILER.get().defaultBlockState(), Block.UPDATE_ALL); var solar = (SolarBoilerBlockEntity) level.getBlockEntity(pos);
        try {
            solar.getWaterTank().setFill(3); solar.getSteamTank().setFill(solar.getSteamTank().getMaxFill() - 100); solar.addHeat(2500); solar.addHeat(2500); SolarBoilerBlockEntity.serverTick(level, pos, solar.getBlockState(), solar); equal(100, solar.getDisplay(), "source solar display keeps summed mirror pulse heat/50 before output/input limit"); equal(2, solar.getWaterTank().getFill(), "source solar output100mB space permits exactly1water"); equal(solar.getSteamTank().getMaxFill(), solar.getSteamTank().getFill(), "source solar creates exact100steam"); equal(0, solar.getHeat(), "source solar consumes whole pulse each tick including unused heat");
            solar.getSteamTank().drain(100, false); SolarBoilerBlockEntity.serverTick(level, pos, solar.getBlockState(), solar); equal(2, solar.getWaterTank().getFill(), "source without next mirror pulse cannot reuse previous excess heat"); equal(0, solar.getDisplay(), "source next empty pulse clears display"); solar.addHeat(5000); SolarBoilerBlockEntity.serverTick(level, pos, solar.getBlockState(), solar);
            var client = new SolarBoilerBlockEntity(pos, solar.getBlockState()); client.handleUpdateTag(solar.getUpdateTag()); equal(100, client.getDisplay(), "source unclamped pulse display reaches initial snapshot"); var wire = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer()); solar.serializeLegacyBufPacket(wire); client.deserializeLegacyBufPacket(wire); wire.release(); equal(solar.getWaterTank().getFill(), client.getWaterTank().getFill(), "source solar current tank reaches binary"); equal(solar.getDisplay(), client.getDisplay(), "source solar current display reaches binary"); var disk = solar.saveWithoutMetadata(); var fresh = new SolarBoilerBlockEntity(pos, solar.getBlockState()); fresh.load(disk); equal(0, fresh.getDisplay(), "source solar display remains session-only despite persistent tanks"); equal(solar.getSteamTank().getFill(), fresh.getSteamTank().getFill(), "source solar typed steam remains persistent");
        } finally { for (var tank : solar.getAllTanks()) tank.setFill(0); level.removeBlock(pos, false); }
        var heatPos = pos.east(64); level.getChunkAt(heatPos); level.setBlock(heatPos, ModBlocks.HEATER_HEATEX.get().defaultBlockState(), Block.UPDATE_ALL); var host = (HeaterHeatexBlockEntity) level.getBlockEntity(heatPos);
        try {
            var config = new CompoundTag(); config.putInt("toCool", 2); config.putInt("delay", 1); host.receiveControl(config); host.getInputTank().setTankType(HbmFluids.HOTOIL); host.getInputTank().setFill(7); host.getOutputTank().setTankType(HbmFluids.OIL); host.getOutputTank().setFill(0); HeaterHeatexBlockEntity.serverTick(level, heatPos, host.getBlockState(), host); equal(5, host.getInputTank().getFill(), "source heatex normal2mB debit"); equal(2, host.getOutputTank().getFill(), "source heatex actual cooled2mB credit"); check(host.getHeatEnergy() > 0, "source heatex normal cooling generates real heat"); config.putInt("delay", 65537); host.receiveControl(config);
            var client = new HeaterHeatexBlockEntity(heatPos, host.getBlockState()); client.handleUpdateTag(host.getUpdateTag()); equal(host.getHeatEnergy(), client.getHeatEnergy(), "source heatex real heat reaches initial snapshot without waiting next runtime packet"); equal(65537, client.getTickDelay(), "source heatex actual delay setting reaches initial snapshot"); equal(2, client.getAmountToCool(), "source heatex actualtoCool reaches snapshot");
            var wire = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer()); host.serializeLegacyBufPacket(wire); client.deserializeLegacyBufPacket(wire); equal(0, wire.readableBytes(), "source heatex full buffered-input/output?heat/settings payload consumed"); wire.release(); equal(7, client.getInputTank().getFill(), "source binary deliberately captures hotinput before conversion"); equal(2, client.getOutputTank().getFill(), "source binary captures coldoutput after conversion"); equal(host.getHeatEnergy(), client.getHeatEnergy(), "source binary current heat exact");
            var serverMenu = new HeaterHeatexMenu(1, player.getInventory(), host); var clientMenu = new HeaterHeatexMenu(1, player.getInventory(), client); serverMenu.addSlotListener(new net.minecraft.world.inventory.ContainerListener() {
                @Override public void slotChanged(net.minecraft.world.inventory.AbstractContainerMenu menu, int slot, ItemStack stack) { }
                @Override public void dataChanged(net.minecraft.world.inventory.AbstractContainerMenu menu, int slot, int value) { clientMenu.setData(slot, (short) value); }
            }); serverMenu.broadcastChanges(); equal(65537, clientMenu.getTickDelay(), "source heatex current delay crosses actual signed-short menu words"); equal(host.getHeatEnergy(), clientMenu.getHeatEnergy(), "source heatex generatedheat crosses actual menu words");
        } finally { host.getItems().setStackInSlot(0, ItemStack.EMPTY); for (var tank : host.getAllTanks()) tank.setFill(0); level.removeBlock(heatPos, false); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rtgNaturalSourcePelletAndMenu", timeoutTicks = 2000)
    public static void rtgNormalGenerationNaturalDiskPreservesPelletOwnerHeatNameAndExactMenuWords(GameTestHelper helper) {
        var level = helper.getLevel(); var player = FakePlayerFactory.getMinecraft(level); boolean decay = com.hbm.ntm.config.RtgConfig.DO_RTGS_DECAY.get(); com.hbm.ntm.config.RtgConfig.DO_RTGS_DECAY.set(false); var anchor = helper.absolutePos(new BlockPos(280000, 150, 130000)); var pos = new BlockPos((anchor.getX() & ~15) + 8, anchor.getY(), (anchor.getZ() & ~15) + 8); var chunk = new net.minecraft.world.level.ChunkPos(pos); level.setChunkForced(chunk.x, chunk.z, true); level.setBlock(pos, ModBlocks.MACHINE_RTG_GREY.get().defaultBlockState(), Block.UPDATE_ALL); var old = (RtgBlockEntity) level.getBlockEntity(pos); var seed = old.saveWithoutMetadata(); seed.putString("name", "source RTG"); old.load(seed); var pellet = new ItemStack(ModItems.legacyItem("pellet_rtg").get()); pellet.getOrCreateTag().putLong(com.hbm.ntm.util.RtgPelletRuntime.TAG_PELLET_DEPLETION, 12345); pellet.getOrCreateTag().putString("owner", "natural RTG"); old.getItems().setStackInSlot(0, pellet); int[] phase = {0}, heat = {0};
        helper.runAfterDelay(1900, () -> { if (phase[0] != 4) { com.hbm.ntm.config.RtgConfig.DO_RTGS_DECAY.set(decay); level.setChunkForced(chunk.x, chunk.z, false); helper.fail("RTG natural disk phase=" + phase[0]); } });
        helper.onEachTick(() -> {
            try {
                if (phase[0] == 0) {
                    if (!level.areEntitiesLoaded(chunk.toLong()) || old.getPower() <= 0) return; heat[0] = old.getHeat(); equal(heat[0] * 5L, old.getProduction(), "source normal15slot pellet algorithm reports heat*5"); old.setPower(old.getMaxPower()); var server = new com.hbm.ntm.menu.RtgMenu(1, player.getInventory(), old); var clientHost = new RtgBlockEntity(pos, old.getBlockState()); var client = new com.hbm.ntm.menu.RtgMenu(1, player.getInventory(), clientHost); server.addSlotListener(new net.minecraft.world.inventory.ContainerListener() {
                        @Override public void slotChanged(net.minecraft.world.inventory.AbstractContainerMenu menu, int slot, ItemStack stack) { }
                        @Override public void dataChanged(net.minecraft.world.inventory.AbstractContainerMenu menu, int slot, int value) { client.setData(slot, (short) value); }
                    }); server.broadcastChanges(); equal(100000, client.getPower(), "actual RTG DataSlots signed-short words preserve100kHE"); equal(heat[0], client.getHeat(), "actual RTG menu heat synchronized"); clientHost.handleUpdateTag(old.getUpdateTag()); equal(100000, clientHost.getPower(), "source RTG snapshot currentHE"); var wire = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer()); old.serializeLegacyBufPacket(wire); clientHost.deserializeLegacyBufPacket(wire); wire.release(); equal(100000, clientHost.getPower(), "source RTG binary currentHE");
                    level.setChunkForced(chunk.x, chunk.z, false); phase[0] = 1;
                } else if (phase[0] == 1) {
                    if (level.getChunkSource().hasChunk(chunk.x, chunk.z) || !old.isRemoved()) return; equal(100000, old.getPower(), "source fullRTG cap holds generatedHE through actual unload"); level.setChunkForced(chunk.x, chunk.z, true); level.getChunkAt(pos); phase[0] = 2;
                } else if (phase[0] == 2) {
                    if (!level.areEntitiesLoaded(chunk.toLong())) return; var fresh = (RtgBlockEntity) level.getBlockEntity(pos); check(fresh != old && !fresh.isRemoved(), "source natural RTG disk creates fresh owner"); check(ItemStack.matches(pellet, fresh.getItems().getStackInSlot(0)), "source exact pellet quantity/depletion/NBT survives natural disk"); equal(100000, fresh.getPower(), "sourceRTG savedHE exact"); equal(heat[0], fresh.getHeat(), "sourceRTG unlike Stirling persists real heat"); check("source RTG".equals(fresh.getDisplayName().getString()), "source customName survives actual disk"); fresh.setPower(0); phase[0] = 3;
                } else if (phase[0] == 3) {
                    var fresh = (RtgBlockEntity) level.getBlockEntity(pos); if (fresh.getPower() == 0) return; equal(heat[0] * 5L, fresh.getPower(), "fresh normal RTG nexttick regenerates exact source pelletHE once"); check(ItemStack.matches(pellet, old.getItems().getStackInSlot(0)), "fresh generation never mutates retired pellet owner"); fresh.getItems().setStackInSlot(0, ItemStack.EMPTY); level.removeBlock(pos, false); level.setChunkForced(chunk.x, chunk.z, false); com.hbm.ntm.config.RtgConfig.DO_RTGS_DECAY.set(decay); phase[0] = 4; helper.succeed();
                }
            } catch (RuntimeException | AssertionError failure) { com.hbm.ntm.config.RtgConfig.DO_RTGS_DECAY.set(decay); level.setChunkForced(chunk.x, chunk.z, false); helper.fail(failure.getMessage()); }
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fuelGeneratorFiniteGradeAlgorithms")
    public static void combustionAllPistonGradesFractionalFuelAndDieselGradesKeepExactSourceProductionAndControls(GameTestHelper helper) {
        var level = helper.getLevel(); var player = FakePlayerFactory.getMinecraft(level); var fuels = new ArrayList<FluidType>();
        for (var grade : com.hbm.ntm.fluid.trait.CombustibleFluidTrait.FuelGrade.values()) { var fuel = HbmFluids.all().stream().filter(type -> type.hasTrait(com.hbm.ntm.fluid.trait.CombustibleFluidTrait.class) && type.getTrait(com.hbm.ntm.fluid.trait.CombustibleFluidTrait.class).getGrade() == grade).findFirst().orElseThrow(); fuels.add(fuel); }
        double[][] efficiencies = {{1, .75, .25, 0, 0}, {.5, 1, .9, .5, 0}, {0, .5, 1, .75, 0}, {.5, .75, 1, .9, .5}};
        var pos = helper.absolutePos(new BlockPos(278000, 150, 130000)); level.getChunkAt(pos); level.setBlock(pos, ModBlocks.MACHINE_COMBUSTION_ENGINE.get().defaultBlockState(), Block.UPDATE_ALL); var host = (CombustionEngineBlockEntity) level.getBlockEntity(pos);
        try {
            for (int piston = 0; piston < 4; piston++) for (int grade = 0; grade < 5; grade++) {
                var seed = host.saveWithoutMetadata(); seed.putInt("tenth", 0); host.load(seed); host.getItems().setStackInSlot(2, new ItemStack(ModItems.PISTON_SET_VARIANTS.get(piston).get())); host.getTank().setTankType(fuels.get(grade)); host.getTank().setFill(7); host.setPower(0); host.setThrottle(3); if (!host.isOn()) host.toggleOn(); CombustionEngineBlockEntity.serverTick(level, pos, host.getBlockState(), host); double efficiency = efficiencies[piston][grade]; long expected = efficiency <= 0 ? 0 : Math.round(6 * (fuels.get(grade).getTrait(com.hbm.ntm.fluid.trait.CombustibleFluidTrait.class).getCombustionEnergyPerBucket() / 10000.0D) * efficiency); equal(Math.min(host.getMaxPower(), expected), host.getPower(), "source exact piston/grade production matrix " + piston + "/" + grade); equal(efficiency > 0 ? 6 : 7, host.getTank().getFill(), "source whole mB quotient after fractional debit"); equal(efficiency > 0 ? 4 : 0, host.saveWithoutMetadata().getInt("tenth"), "source remaining tenths exact"); equal(efficiency > 0 ? 6 : 0, host.getFuelUsedTenths(), "zero-efficiency source pair never consumes fuel");
            }
            var seed = host.saveWithoutMetadata(); seed.putInt("tenth", 0); host.load(seed); host.getItems().setStackInSlot(2, new ItemStack(ModItems.PISTON_SET_STEEL.get())); host.getTank().setTankType(HbmFluids.DIESEL); host.getTank().setFill(1); host.setThrottle(1); host.setPower(0); CombustionEngineBlockEntity.serverTick(level, pos, host.getBlockState(), host); equal(0, host.getTank().getFill(), "source one mB minus two tenths stores quotient0"); equal(8, host.saveWithoutMetadata().getInt("tenth"), "source remainder8 tenths persists"); long first = host.getPower(); CombustionEngineBlockEntity.serverTick(level, pos, host.getBlockState(), host); equal(first, host.getPower(), "source empty tank gate deliberately pauses stranded tenths until new whole fuel arrives"); equal(8, host.saveWithoutMetadata().getInt("tenth"), "source empty tank cannot silently consume stranded remainder"); host.getTank().setFill(1); CombustionEngineBlockEntity.serverTick(level, pos, host.getBlockState(), host); equal(1, host.getTank().getFill(), "source new fuel joins8tenths then uses2 keeping quotient1"); equal(6, host.saveWithoutMetadata().getInt("tenth"), "source replenished remainder exact6");
            com.hbm.ntm.api.redstoneoverradio.ROR.run(host, "setThrottle!100"); equal(30, host.getThrottle(), "source exposed throttle max30"); com.hbm.ntm.api.redstoneoverradio.ROR.run(host, "setThrottle!-1"); equal(0, host.getThrottle(), "source exposed throttle min0"); com.hbm.ntm.api.redstoneoverradio.ROR.run(host, "setThrottle!invalid"); equal(0, host.getThrottle(), "malformed throttle cannot change control"); host.handleLegacyButton(player, 3, CombustionEngineBlockEntity.CONTROL_THROTTLE); equal(3, host.getThrottle(), "actual source button reaches throttle"); com.hbm.ntm.api.redstoneoverradio.ROR.run(host, "setState!0"); check(!host.isOn(), "source ROR can switch off"); int before = host.getTank().getFill(); CombustionEngineBlockEntity.serverTick(level, pos, host.getBlockState(), host); equal(before, host.getTank().getFill(), "off combustion keeps passive stored fuel");
        } finally { for (int slot = 0; slot < 5; slot++) host.getItems().setStackInSlot(slot, ItemStack.EMPTY); host.getTank().setFill(0); level.removeBlock(pos, false); }
        var dieselPos = pos.east(64); level.getChunkAt(dieselPos); level.setBlock(dieselPos, ModBlocks.MACHINE_DIESEL.get().defaultBlockState(), Block.UPDATE_ALL); var diesel = (DieselGeneratorBlockEntity) level.getBlockEntity(dieselPos);
        try {
            var all = new ArrayList<FluidType>(fuels); all.add(HbmFluids.NITAN);
            for (var type : all) { diesel.getTank().setTankType(type); diesel.getTank().setFill(7); diesel.setPower(0); if (!diesel.isOn()) diesel.toggleOn(); DieselGeneratorBlockEntity.serverTick(level, dieselPos, diesel.getBlockState(), diesel); var trait = type.getTrait(com.hbm.ntm.fluid.trait.CombustibleFluidTrait.class); double eff = switch (trait.getGrade()) { case MEDIUM -> .5; case HIGH -> .75; case AERO -> .1; default -> 0; }; long expected = (long) (trait.getCombustionEnergyPerBucket() / 1000L * eff); equal(Math.min(diesel.getMaxPower(), expected), diesel.getPower(), "source diesel grade table integer energy " + type); equal(expected > 0 ? 6 : 7, diesel.getTank().getFill(), "source diesel consumes exactly1mB only for usable grade"); equal(type == HbmFluids.NITAN ? 500000 : 50000, diesel.getMaxPower(), "source NITAN alone increases buffer10x"); }
            diesel.getTank().setTankType(HbmFluids.DIESEL); diesel.getTank().setFill(7); level.setBlock(dieselPos.above(), net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL); DieselGeneratorBlockEntity.serverTick(level, dieselPos, diesel.getBlockState(), diesel); equal(7, diesel.getTank().getFill(), "source actual redstone suppresses diesel burn"); level.removeBlock(dieselPos.above(), false); diesel.handleLegacyButton(player, 0, DieselGeneratorBlockEntity.CONTROL_TOGGLE); check(!diesel.isOn(), "actual source button disables diesel independently from redstone"); DieselGeneratorBlockEntity.serverTick(level, dieselPos, diesel.getBlockState(), diesel); equal(7, diesel.getTank().getFill(), "source off preserves diesel fuel");
        } finally { diesel.getTank().setFill(0); level.removeBlock(dieselPos.above(), false); level.removeBlock(dieselPos, false); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "sourceSessionFieldsSeparatedFromDisk")
    public static void fiveProductionFamiliesKeepOnlySourcePersistentFieldsAndProtectedChungusTimer(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var player = FakePlayerFactory.getMinecraft(level); var failures = new ArrayList<String>(); int index = 0;
        for (var block : List.of(ModBlocks.MACHINE_COMBUSTION_ENGINE.get(), ModBlocks.MACHINE_GASFLARE.get(), ModBlocks.MACHINE_CHUNGUS.get(), ModBlocks.REACTOR_ZIRNOX.get(), ModBlocks.MACHINE_TURBINEGAS.get())) {
            var pos = helper.absolutePos(new BlockPos(276000 + index++ * 64, 150, 130000)); level.getChunkAt(pos); level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL); var host = level.getBlockEntity(pos);
            try {
                if (host instanceof CombustionEngineBlockEntity engine) {
                    engine.getItems().setStackInSlot(2, new ItemStack(ModItems.PISTON_SET_STEEL.get())); engine.getTank().setFill(3); engine.setThrottle(1); if (!engine.isOn()) engine.toggleOn(); CombustionEngineBlockEntity.serverTick(level, pos, engine.getBlockState(), engine); check(engine.wasOn() && engine.getLastPowerProduced() > 0, "actual source combustion runtime before persistence split"); var menu = engine.createMenu(1, player.getInventory(), player); check(engine.getPlayersUsing() > 0, "actual source menu viewer exists before save"); var field = CombustionEngineBlockEntity.class.getDeclaredField("doorAngle"); field.setAccessible(true); field.setFloat(engine, 90); var disk = engine.saveWithoutMetadata(); var fresh = new CombustionEngineBlockEntity(pos, engine.getBlockState()); fresh.load(disk); if (fresh.wasOn() || fresh.getPlayersUsing() != 0 || fresh.getDoorAngle(1) != 0 || fresh.getLastPowerProduced() != 0) failures.add("Combustion session running/viewers/door/production restored"); for (var key : List.of("wasOn", "playersUsing", "doorAngle", "prevDoorAngle", "fuelUsedTenths", "lastPowerProduced")) if (disk.contains(key)) failures.add("Combustion disk key " + key); equal(engine.getPower(), fresh.getPower(), "source persistent combustionHE remains"); equal(engine.getTank().getFill(), fresh.getTank().getFill(), "source persistent combustionfuel remains"); var client = new CombustionEngineBlockEntity(pos, engine.getBlockState()); client.handleUpdateTag(engine.getUpdateTag()); check(client.wasOn() && client.getPlayersUsing() > 0, "runtime snapshot must retain combustion running and viewers"); engine.closeMenu(player);
                } else if (host instanceof GasFlareBlockEntity flare) {
                    var runtime = flare.getClientSyncTag(); runtime.putInt("fluidUsed", 40); runtime.putInt("output", 123); flare.handleClientSyncTag(runtime); var speed = GasFlareBlockEntity.class.getDeclaredField("speedLevel"); speed.setAccessible(true); speed.setInt(flare, 3); var effect = GasFlareBlockEntity.class.getDeclaredField("effectLevel"); effect.setAccessible(true); effect.setInt(flare, 3); var disk = flare.saveWithoutMetadata(); var fresh = new GasFlareBlockEntity(pos, flare.getBlockState()); fresh.load(disk); if (fresh.getFluidUsed() != 0 || fresh.getLastOutput() != 0) failures.add("Flare session used/output restored"); for (var key : List.of("fluidUsed", "output", "speedLevel", "effectLevel")) if (disk.contains(key)) failures.add("Flare disk key " + key); var client = new GasFlareBlockEntity(pos, flare.getBlockState()); client.handleUpdateTag(flare.getUpdateTag()); equal(40, client.getFluidUsed(), "runtime flare snapshot retains used sample"); equal(123, client.getLastOutput(), "runtime flare snapshot retains output sample");
                } else if (host instanceof ChungusBlockEntity chungus) {
                    var runtime = chungus.getClientSyncTag(); runtime.putInt("turnTimer", 7); chungus.handleClientSyncTag(runtime); for (var name : List.of("rotor", "lastRotor", "fanAcceleration")) { var field = ChungusBlockEntity.class.getDeclaredField(name); field.setAccessible(true); field.setFloat(chungus, 12); } var disk = chungus.saveWithoutMetadata(); var fresh = new ChungusBlockEntity(pos, chungus.getBlockState()); fresh.load(disk); for (var key : List.of("rotor", "lastRotor", "fanAcceleration")) if (disk.contains(key)) failures.add("Chungus client-only disk key " + key); if (fresh.getRotor(1) != 0 || fresh.getFanAcceleration() != 0) failures.add("Chungus client-only rotation restored"); equal(7, disk.getInt("turnTimer"), "protected modern compatibility turnTimer must remain persistent"); equal(7, fresh.getClientSyncTag().getInt("turnTimer"), "protected compatibility turnTimer survives fresh disk");
                } else if (host instanceof ZirnoxReactorBlockEntity zirnox) {
                    zirnox.setRedstonePowered(true); var disk = zirnox.saveWithoutMetadata(); var fresh = new ZirnoxReactorBlockEntity(pos, zirnox.getBlockState()); fresh.load(disk); if (disk.contains("redstonePowered") || fresh.isRedstonePowered()) failures.add("Zirnox sampled redstone persisted"); var client = new ZirnoxReactorBlockEntity(pos, zirnox.getBlockState()); client.handleUpdateTag(zirnox.getUpdateTag()); check(client.isRedstonePowered(), "runtime Zirnox redstone still synchronizes to client");
                } else if (host instanceof TurbineGasBlockEntity turbine) {
                    com.hbm.ntm.api.redstoneoverradio.ROR.run(turbine, "setauto!1"); var fraction = TurbineGasBlockEntity.class.getDeclaredField("fuelToConsume"); fraction.setAccessible(true); fraction.setDouble(turbine, 0.75D); var disk = turbine.saveWithoutMetadata(); var fresh = new TurbineGasBlockEntity(pos, turbine.getBlockState()); fresh.load(disk); if (!"1".equals(fresh.provideRORValue("VAL:automode"))) failures.add("GasTurbine source persistent automode lost while offline"); if (disk.contains("fuelToConsume") || fraction.getDouble(fresh) != 0) failures.add("GasTurbine source transient fractional fuel persisted");
                }
            } finally { if (host instanceof HbmFluidBlockEntity fluid) for (var tank : fluid.getAllTanks()) tank.setFill(0); level.removeBlock(pos, false); }
        }
        check(failures.isEmpty(), "source persistent/session finite differences: " + failures); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "flareFiniteBurnVentAndTilt")
    public static void gasFlareFiniteBurnVentUpgradeAndTiltRulesKeepSourceDebitsAndEntityDamage(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(274000, 150, 130000)); level.getChunkAt(pos); level.setBlock(pos, ModBlocks.MACHINE_GASFLARE.get().defaultBlockState(), Block.UPDATE_ALL); var host = (GasFlareBlockEntity) level.getBlockEntity(pos); var player = FakePlayerFactory.getMinecraft(level); boolean gravity = com.hbm.ntm.config.HbmCommonConfig.ENABLE_MACHINE_GRAVITY.get(); com.hbm.ntm.config.HbmCommonConfig.ENABLE_MACHINE_GRAVITY.set(false);
        try {
            if (!host.isOn()) host.toggleOn(); if (!host.doesBurn()) host.toggleBurn();
            for (var type : List.of(HbmFluids.GAS, HbmFluids.DIESEL)) {
                host.getTank().setTankType(type); host.getTank().setFill(100); host.setPower(0); GasFlareBlockEntity.serverTick(level, pos, host.getBlockState(), host); equal(90, host.getTank().getFill(), "source unupgraded flare burns10mB for gas or liquid"); long expected = type.getTrait(com.hbm.ntm.fluid.trait.FlammableFluidTrait.class).getHeatEnergyPerBucket() * 10 / 1000 / (type == HbmFluids.GAS ? 5 : 10); equal(expected, host.getPower(), "source gas/liquid power penalty differs5 versus10");
                host.getItems().setStackInSlot(4, new ItemStack(ModItems.UPGRADE_SPEED_3.get())); host.getItems().setStackInSlot(5, new ItemStack(ModItems.UPGRADE_EFFECT_3.get())); host.getTank().setFill(100); host.setPower(0); GasFlareBlockEntity.serverTick(level, pos, host.getBlockState(), host); equal(60, host.getTank().getFill(), "source SPEED3 burns40mB"); expected = type.getTrait(com.hbm.ntm.fluid.trait.FlammableFluidTrait.class).getHeatEnergyPerBucket() * 40 / 1000 / (type == HbmFluids.GAS ? 5 : 10); expected += expected * 3 / 3; equal(Math.min(host.getMaxPower(), expected), host.getPower(), "source EFFECT3 adds integer100percent after penalty"); host.getItems().setStackInSlot(4, ItemStack.EMPTY); host.getItems().setStackInSlot(5, ItemStack.EMPTY);
            }
            host.getTank().setTankType(HbmFluids.GAS); host.getTank().setFill(100); host.setPower(host.getMaxPower()); var pig = net.minecraft.world.entity.EntityType.PIG.create(level); pig.setPos(pos.getX() + 0.5, pos.getY() + 13, pos.getZ() + 0.5); level.addFreshEntity(pig); GasFlareBlockEntity.serverTick(level, pos, host.getBlockState(), host); equal(90, host.getTank().getFill(), "source fullHE buffer does not pause flare burn"); check(pig.isOnFire() && pig.getHealth() == 5.0F, "source normal burn fires five seconds and deals5 damage within flare box"); pig.discard();
            host.handleLegacyButton(player, 0, GasFlareBlockEntity.CONTROL_BURN); check(!host.doesBurn(), "source burn button flips independent combustion mode"); host.getTank().setTankType(HbmFluids.DIESEL); host.getTank().setFill(100); GasFlareBlockEntity.serverTick(level, pos, host.getBlockState(), host); equal(100, host.getTank().getFill(), "source vent mode refuses nongaseous liquid"); host.getTank().setTankType(HbmFluids.OXYGEN); host.getTank().setFill(100); GasFlareBlockEntity.serverTick(level, pos, host.getBlockState(), host); equal(50, host.getTank().getFill(), "source vent mode ejects50mB nonflammable gas");
            com.hbm.ntm.config.HbmCommonConfig.ENABLE_MACHINE_GRAVITY.set(true); host.setTilted(true); host.getTank().setFill(100); GasFlareBlockEntity.serverTick(level, pos, host.getBlockState(), host); equal(100, host.getTank().getFill(), "source tilt blocks vent as well as burn because outer gate covers both"); com.hbm.ntm.config.HbmCommonConfig.ENABLE_MACHINE_GRAVITY.set(false); host.setTilted(false); host.handleLegacyButton(player, 0, GasFlareBlockEntity.CONTROL_VALVE); check(!host.isOn(), "source valve button stops both modes"); GasFlareBlockEntity.serverTick(level, pos, host.getBlockState(), host); equal(100, host.getTank().getFill(), "source off valve retains fuel");
            var client = new GasFlareBlockEntity(pos, host.getBlockState()); client.handleUpdateTag(host.getUpdateTag()); var wire = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer()); host.serializeLegacyBufPacket(wire); client.deserializeLegacyBufPacket(wire); equal(0, wire.readableBytes(), "source flare packet fully consumed"); wire.release(); equal(host.getPower(), client.getPower(), "source flareHE reaches snapshot and binary"); equal(host.getTank().getFill(), client.getTank().getFill(), "source actual remaining fuel reaches binary"); check(!client.isOn() && !client.doesBurn(), "source two controls reach fresh client independently");
        } finally { com.hbm.ntm.config.HbmCommonConfig.ENABLE_MACHINE_GRAVITY.set(gravity); for (int slot = 0; slot < 6; slot++) host.getItems().setStackInSlot(slot, ItemStack.EMPTY); host.getTank().setFill(0); level.removeBlock(pos, false); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "steamOwnedFamiliesNaturalDiskPools", timeoutTicks = 2000)
    public static void steamProductionFamiliesNaturalDiskKeepExactResourcePoolsAndFreshCapabilityOwnership(GameTestHelper helper) {
        var level = helper.getLevel();
        var blocks = List.of(ModBlocks.MACHINE_BOILER.get(), ModBlocks.MACHINE_INDUSTRIAL_BOILER.get(), ModBlocks.MACHINE_TURBINE.get(), ModBlocks.MACHINE_LARGE_TURBINE.get(), ModBlocks.MACHINE_INDUSTRIAL_TURBINE.get(), ModBlocks.MACHINE_CHUNGUS.get(), ModBlocks.MACHINE_STEAM_ENGINE.get(), ModBlocks.MACHINE_GASFLARE.get(), ModBlocks.MACHINE_COMBUSTION_ENGINE.get(), ModBlocks.MACHINE_DIESEL.get(), ModBlocks.MACHINE_SOLAR_BOILER.get(), ModBlocks.HEATER_HEATEX.get(), ModBlocks.PUMP_STEAM.get(), ModBlocks.PUMP_ELECTRIC.get(), ModBlocks.MACHINE_INTAKE.get(), ModBlocks.MACHINE_TURBOFAN.get(), ModBlocks.MACHINE_TURBINEGAS.get(), ModBlocks.REACTOR_ZIRNOX.get(), ModBlocks.WATZ.get(), ModBlocks.ICF.get());
        var positions = new ArrayList<BlockPos>(); var olds = new ArrayList<HbmFluidBlockEntity>(); var diskPools = new ArrayList<List<Integer>>(); var diskTypes = new ArrayList<List<FluidType>>(); var energies = new ArrayList<Long>(); var cached = new ArrayList<net.minecraftforge.fluids.capability.IFluidHandler>(); int[] phases = new int[blocks.size()];
        for (int i = 0; i < blocks.size(); i++) {
            var anchor = helper.absolutePos(new BlockPos(270000 + i * 64, 150, 130000)); var pos = new BlockPos((anchor.getX() & ~15) + 8, anchor.getY(), (anchor.getZ() & ~15) + 8); positions.add(pos); var chunk = new net.minecraft.world.level.ChunkPos(pos); level.setChunkForced(chunk.x, chunk.z, true); level.setBlock(pos, blocks.get(i).defaultBlockState(), Block.UPDATE_ALL); var host = (HbmFluidBlockEntity) level.getBlockEntity(pos); olds.add(host); diskPools.add(List.of()); diskTypes.add(List.of()); energies.add(0L);
            if (host instanceof GasFlareBlockEntity flare && flare.isOn()) flare.toggleOn(); if (host instanceof CombustionEngineBlockEntity engine && engine.isOn()) engine.toggleOn(); if (host instanceof DieselGeneratorBlockEntity diesel && diesel.isOn()) diesel.toggleOn();
            int n = 0; for (var tank : host.getAllTanks()) tank.setFill(17 + n++ * 3); if (host instanceof HbmStandardFluidSender sender) for (var tank : sender.getSendingTanks()) tank.setFill(tank.getMaxFill()); if (host instanceof HbmEnergyAndFluidBlockEntity energy) energy.setPower(0); host.setChanged(); cached.add(host.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.NORTH).orElse(null));
        }
        helper.runAfterDelay(1900, () -> { if (java.util.Arrays.stream(phases).anyMatch(value -> value != 3)) { for (var pos : positions) { var chunk = new net.minecraft.world.level.ChunkPos(pos); level.setChunkForced(chunk.x, chunk.z, false); } helper.fail("steam family natural source disk phases=" + java.util.Arrays.toString(phases)); } });
        helper.onEachTick(() -> {
            try {
                for (int i = 0; i < positions.size(); i++) {
                    var pos = positions.get(i); var chunk = new net.minecraft.world.level.ChunkPos(pos); var old = olds.get(i);
                    if (phases[i] == 0) {
                        if (!level.areEntitiesLoaded(chunk.toLong())) continue; level.setChunkForced(chunk.x, chunk.z, false); phases[i] = 1;
                    } else if (phases[i] == 1) {
                        if (level.getChunkSource().hasChunk(chunk.x, chunk.z) || !old.isRemoved()) continue; var pools = old.getAllTanks().stream().map(HbmFluidTank::getFill).toList(); diskPools.set(i, pools); diskTypes.set(i, old.getAllTanks().stream().map(HbmFluidTank::getTankType).toList()); if (old instanceof HbmEnergyAndFluidBlockEntity energy) energies.set(i, energy.getPower());
                        var handler = cached.get(i); if (handler != null) { check(handler.drain(7, FluidAction.EXECUTE).isEmpty(), "cached unloaded source fluid output cannot mutate retired authority: " + blocks.get(i)); for (var tank : old.getAllTanks()) if (tank.getTankType() != HbmFluids.NONE) equal(0, handler.fill(HbmFluidForgeMappings.toForge(tank.getTankType(), 7), FluidAction.EXECUTE), "cached retired native input stays closed"); } check(pools.equals(old.getAllTanks().stream().map(HbmFluidTank::getFill).toList()), "all retired tank pools remain exact after blocked cached operations");
                        level.setChunkForced(chunk.x, chunk.z, true); level.getChunkAt(pos); phases[i] = 2;
                    } else if (phases[i] == 2) {
                        if (!level.areEntitiesLoaded(chunk.toLong())) continue; var fresh = (HbmFluidBlockEntity) level.getBlockEntity(pos); check(fresh != old && !fresh.isRemoved(), "actual source family fresh disk authority: " + blocks.get(i)); check(diskPools.get(i).equals(fresh.getAllTanks().stream().map(HbmFluidTank::getFill).toList()), "actual source family exact fluid pools survive disk: " + blocks.get(i) + " old=" + diskPools.get(i) + " fresh=" + fresh.getAllTanks().stream().map(HbmFluidTank::getFill).toList()); check(diskTypes.get(i).equals(fresh.getAllTanks().stream().map(HbmFluidTank::getTankType).toList()), "actual source family fluid identity survives disk: " + blocks.get(i)); if (fresh instanceof HbmEnergyAndFluidBlockEntity energy) equal(energies.get(i), energy.getPower(), "source persistent/transient power boundary reloaded as current exact state: " + blocks.get(i));
                        if (fresh instanceof HbmStandardFluidReceiver receiver) for (var tank : receiver.getReceivingTanks()) { if (tank.getTankType() == HbmFluids.NONE) continue; int fill = tank.getFill(), expected = Math.min(7, tank.getSpace()); long left = receiver.transferFluid(tank.getTankType(), tank.getPressure(), 7); equal(7 - expected, left, "fresh source native resource input resumes exact accepted amount: " + blocks.get(i)); equal(fill + expected, tank.getFill(), "fresh source resource input credits one owner"); }
                        if (fresh instanceof HbmStandardFluidSender sender) for (var tank : sender.getSendingTanks()) { if (tank.getFill() < 7 || tank.getTankType() == HbmFluids.NONE) continue; int fill = tank.getFill(); sender.useUpFluid(tank.getTankType(), tank.getPressure(), 7); equal(fill - 7, tank.getFill(), "fresh source native output resumes exact debit without touching retired pool: " + blocks.get(i)); }
                        check(diskPools.get(i).equals(old.getAllTanks().stream().map(HbmFluidTank::getFill).toList()), "fresh transactions cannot mutate retired source family pools"); for (var tank : fresh.getAllTanks()) tank.setFill(0); level.removeBlock(pos, false); level.setChunkForced(chunk.x, chunk.z, false); phases[i] = 3;
                    }
                }
                if (java.util.Arrays.stream(phases).allMatch(value -> value == 3)) helper.succeed();
            } catch (RuntimeException | AssertionError failure) { for (var pos : positions) { var chunk = new net.minecraft.world.level.ChunkPos(pos); level.setChunkForced(chunk.x, chunk.z, false); } helper.fail(failure.getMessage()); }
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "twoInventoryTurbineFiniteAlgorithms")
    public static void ordinaryAndLargeTurbinesUseEverySteamGradeWholeOperationCapAndResumeBlockedOutput(GameTestHelper helper) {
        var level = helper.getLevel(); int index = 0;
        for (var block : List.of(ModBlocks.MACHINE_TURBINE.get(), ModBlocks.MACHINE_LARGE_TURBINE.get())) {
            var pos = helper.absolutePos(new BlockPos(264000 + index++ * 64, 150, 130000)); level.getChunkAt(pos); level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL); var host = (HbmEnergyAndFluidBlockEntity) level.getBlockEntity(pos); boolean large = host instanceof LegacyLargeTurbineBlockEntity; var items = large ? ((LegacyLargeTurbineBlockEntity) host).getItems() : ((SteamTurbineBlockEntity) host).getItems();
            try {
                for (var type : List.of(HbmFluids.STEAM, HbmFluids.HOTSTEAM, HbmFluids.SUPERHOTSTEAM, HbmFluids.ULTRAHOTSTEAM)) {
                    var id = new ItemStack(ModItems.FLUID_IDENTIFIER_MULTI.get()); FluidIdentifierItem.setType(id, type, true); items.setStackInSlot(0, id); var input = host.getAllTanks().get(0); var output = host.getAllTanks().get(1); input.setTankType(type); var trait = type.getTrait(com.hbm.ntm.fluid.trait.CoolableFluidTrait.class); int req = trait.getAmountRequired(), out = trait.getAmountProduced(); output.setTankType(trait.getCoolsTo()); input.setFill(req * 17 + (req > 1 ? 1 : 0)); output.setFill(output.getMaxFill()); host.setPower(0);
                    if (large) LegacyLargeTurbineBlockEntity.serverTick(level, pos, host.getBlockState(), (LegacyLargeTurbineBlockEntity) host); else SteamTurbineBlockEntity.serverTick(level, pos, host.getBlockState(), (SteamTurbineBlockEntity) host);
                    equal(req * 17 + (req > 1 ? 1 : 0), input.getFill(), "source full output prevents any whole-operation fuel debit"); equal(0, host.getPower(), "source full output produces noHE"); output.setFill(0); int operations = large ? (int) Math.ceil(17 / 5.0F) : Math.min(17, com.hbm.ntm.config.SteamTurbineConfig.steamTurbineMaxSteamPerTick() / req); operations = Math.min(operations, output.getMaxFill() / out);
                    if (large) LegacyLargeTurbineBlockEntity.serverTick(level, pos, host.getBlockState(), (LegacyLargeTurbineBlockEntity) host); else SteamTurbineBlockEntity.serverTick(level, pos, host.getBlockState(), (SteamTurbineBlockEntity) host);
                    equal(req * 17 + (req > 1 ? 1 : 0) - operations * req, input.getFill(), "source cap uses whole input operations before large20percent ceil"); equal(operations * out, output.getFill(), "source cooling credit exact whole-operation ratio"); double efficiency = large ? com.hbm.ntm.config.SteamTurbineConfig.largeTurbineEfficiency() : com.hbm.ntm.config.SteamTurbineConfig.steamTurbineEfficiency(); long generated = (long) (operations * trait.getHeatEnergy() * trait.getEfficiency(com.hbm.ntm.fluid.trait.CoolableFluidTrait.CoolingType.TURBINE) * efficiency); equal(Math.min(host.getMaxPower(), generated), host.getPower(), "source configured efficiency andHEcap applied after exact fluid cycle");
                    var client = (HbmEnergyAndFluidBlockEntity) host.getType().create(pos, host.getBlockState()); client.handleUpdateTag(host.getUpdateTag()); var wire = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer()); host.serializeLegacyBufPacket(wire); client.deserializeLegacyBufPacket(wire); equal(0, wire.readableBytes(), "source per-profile turbine packet fully consumed"); wire.release(); equal(host.getPower(), client.getPower(), "source turbine actualHE reaches fresh client binary"); equal(input.getFill(), client.getAllTanks().get(0).getFill(), "source remaining typed input reaches binary"); equal(output.getFill(), client.getAllTanks().get(1).getFill(), "source produced typed output reaches binary");
                    var fresh = (HbmEnergyAndFluidBlockEntity) host.getType().create(pos, host.getBlockState()); fresh.load(host.saveWithoutMetadata()); equal(input.getFill(), fresh.getAllTanks().get(0).getFill(), "source per-profile tank input persistent"); equal(output.getFill(), fresh.getAllTanks().get(1).getFill(), "source per-profile output persistent"); equal(host.getPower(), fresh.getPower(), "source per-profile storedHE persistent");
                }
            } finally { for (int slot = 0; slot < 7; slot++) items.setStackInSlot(slot, ItemStack.EMPTY); for (var tank : host.getAllTanks()) tank.setFill(0); level.removeBlock(pos, false); }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "steamAllRegisteredStructureTeardown", timeoutTicks = 600)
    public static void allSteamLaneRegisteredVariantsKeepFourYawSourceLayoutsTeardownAndReplacementAuthorities(GameTestHelper helper) {
        var level = helper.getLevel(); int index = 0, assemblies = 0;
        for (var block : List.of(ModBlocks.MACHINE_BOILER.get(),
                ModBlocks.MACHINE_INDUSTRIAL_BOILER.get(),
                ModBlocks.MACHINE_CONDENSER.get(),
                ModBlocks.MACHINE_TURBINE.get(),
                ModBlocks.MACHINE_INDUSTRIAL_TURBINE.get(),
                ModBlocks.MACHINE_LARGE_TURBINE.get(),
                ModBlocks.CABLE_DIODE.get(),
                ModBlocks.MACHINE_DETECTOR.get(),
                ModBlocks.RED_CONNECTOR.get(),
                ModBlocks.RED_CONNECTOR_SUPER.get(),
                ModBlocks.RED_PYLON.get(),
                ModBlocks.RED_PYLON_STEEL.get(),
                ModBlocks.RED_PYLON_MEDIUM_WOOD.get(),
                ModBlocks.RED_PYLON_MEDIUM_WOOD_TRANSFORMER.get(),
                ModBlocks.RED_PYLON_MEDIUM_STEEL.get(),
                ModBlocks.RED_PYLON_MEDIUM_STEEL_TRANSFORMER.get(),
                ModBlocks.RED_PYLON_LARGE.get(),
                ModBlocks.FLUID_DUCT_NEO.get(),
                ModBlocks.FLUID_VALVE.get(),
                ModBlocks.FLUID_SWITCH.get(),
                ModBlocks.FLUID_COUNTER_VALVE.get(),
                ModBlocks.FLUID_PUMP.get(),
                ModBlocks.FLUID_DUCT_BOX.get(),
                ModBlocks.FLUID_DUCT_GAUGE.get(),
                ModBlocks.FLUID_DUCT_EXHAUST.get(),
                ModBlocks.FLUID_DUCT_PAINTABLE.get(),
                ModBlocks.FLUID_DUCT_PAINTABLE_BLOCK_EXHAUST.get(),
                ModBlocks.PIPE_ANCHOR.get(),
                ModBlocks.MACHINE_GASFLARE.get(),
                ModBlocks.CHIMNEY_BRICK.get(),
                ModBlocks.CHIMNEY_INDUSTRIAL.get(),
                ModBlocks.MACHINE_COMBUSTION_ENGINE.get(),
                ModBlocks.MACHINE_DIESEL.get(),
                ModBlocks.REACTOR_ZIRNOX.get(),
                ModBlocks.WATZ.get(),
                ModBlocks.ICF.get(),
                ModBlocks.MACHINE_STEAM_ENGINE.get(),
                ModBlocks.MACHINE_SOLAR_BOILER.get(),
                ModBlocks.HEATER_HEATEX.get(),
                ModBlocks.PUMP_STEAM.get(),
                ModBlocks.PUMP_ELECTRIC.get(),
                ModBlocks.MACHINE_CONDENSER_POWERED.get(),
                ModBlocks.MACHINE_TOWER_SMALL.get(),
                ModBlocks.MACHINE_TOWER_LARGE.get(),
                ModBlocks.MACHINE_INTAKE.get(),
                ModBlocks.MACHINE_DRAIN.get(),
                ModBlocks.MACHINE_STIRLING.get(),
                ModBlocks.MACHINE_STIRLING_STEEL.get(),
                ModBlocks.MACHINE_STIRLING_CREATIVE.get(),
                ModBlocks.MACHINE_RADGEN.get(),
                ModBlocks.MACHINE_WOOD_BURNER.get(),
                ModBlocks.MACHINE_RTG_GREY.get(),
                ModBlocks.MACHINE_CHUNGUS.get(),
                ModBlocks.MACHINE_TURBOFAN.get(),
                ModBlocks.MACHINE_TURBINEGAS.get())) {
            if (!(block instanceof com.hbm.ntm.multiblock.MultiblockCoreBlock core) || !(block instanceof com.hbm.ntm.multiblock.LegacyMultiblockPlaceable placeable)) continue;
            var pos = helper.absolutePos(new BlockPos(260000 + index++ * 64, 150, 130000)); for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.getChunkAt(pos.offset(x * 16, 0, z * 16));
            for (var yaw : Direction.Plane.HORIZONTAL) {
                var state = block.defaultBlockState(); if (state.hasProperty(HorizontalMachineBlock.FACING)) state = state.setValue(HorizontalMachineBlock.FACING, yaw);
                var layout = core.getMultiblockLayout(state, level, pos); if (layout == null) continue;
                for (var clear : layout.checkOffsets()) level.setBlock(pos.offset(clear), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL); level.setBlock(pos, state, Block.UPDATE_ALL); placeable.completeDirectMultiblockPlacement(level, pos, state, null, new ItemStack(block)); var old = level.getBlockEntity(pos); check(old != null, "registered source core created: " + block);
                try {
                    check(com.hbm.ntm.multiblock.MultiblockHelper.isLayoutComplete(level, pos, layout), "registered source4yaw complete geometry: " + block + " " + yaw + " " + com.hbm.ntm.multiblock.MultiblockHelper.findLayoutProblems(level, pos, layout));
                    BlockPos removed = null; int owned = 0;
                    for (var offset : layout.checkOffsets()) { var at = pos.offset(offset); if (level.getBlockEntity(at) instanceof MultiblockDummyBlockEntity dummy) { check(pos.equals(dummy.getCorePos()), "every real source dummy owns exact registered core"); owned++; if (removed == null) removed = at; } }
                    if (removed == null) { level.removeBlock(pos, false); check(old.isRemoved(), "single-core profile removal retires authority"); }
                    else {
                        check(owned > 0, "actual source layout includes owned placeholders"); level.removeBlock(removed, false); check(old.isRemoved() && level.getBlockEntity(pos) != old, "source dummy ordinary removal tears down original core: " + block + " " + yaw);
                        for (var offset : layout.checkOffsets()) { var at = pos.offset(offset); if (level.getBlockEntity(at) instanceof MultiblockDummyBlockEntity dummy) check(!pos.equals(dummy.getCorePos()), "source teardown clears every partner dummy of old core"); }
                    }
                    level.setBlock(pos, state, Block.UPDATE_ALL); placeable.completeDirectMultiblockPlacement(level, pos, state, null, new ItemStack(block)); var fresh = level.getBlockEntity(pos); check(fresh != null && fresh != old && !fresh.isRemoved(), "source full replacement receives fresh live authority: " + block); check(com.hbm.ntm.multiblock.MultiblockHelper.isLayoutComplete(level, pos, layout), "replacement rebuilds source complete4yaw geometry: " + block + " " + yaw); assemblies++;
                } finally { level.removeBlock(pos, false); for (var offset : layout.checkOffsets()) level.removeBlock(pos.offset(offset), false); }
            }
        }
        check(assemblies > 80, "finite source4yaw structure families were actually exercised: " + assemblies); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "typedPipeActualIdentifierControls")
    public static void typedPipeVariantsUseActualIdentifierRecursiveAndSampleControlsWithoutInventingMenus(GameTestHelper helper) {
        var level = helper.getLevel(); var player = FakePlayerFactory.getMinecraft(level); int index = 0;
        for (var block : List.of(ModBlocks.FLUID_DUCT_NEO.get(), ModBlocks.FLUID_VALVE.get(), ModBlocks.FLUID_SWITCH.get(), ModBlocks.FLUID_COUNTER_VALVE.get(), ModBlocks.FLUID_DUCT_BOX.get(), ModBlocks.FLUID_DUCT_GAUGE.get(), ModBlocks.FLUID_DUCT_PAINTABLE.get(), ModBlocks.PIPE_ANCHOR.get())) {
            var pos = helper.absolutePos(new BlockPos(257000 + index++ * 64, 150, 130000)); level.getChunkAt(pos); var state = block.defaultBlockState(); if (block == ModBlocks.PIPE_ANCHOR.get()) state = state.setValue(com.hbm.ntm.block.FluidPipeAnchorBlock.FACING, Direction.WEST); level.setBlock(pos, state, Block.UPDATE_ALL); level.setBlock(pos.east(), ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState(), Block.UPDATE_ALL); var host = (FluidPipeBlockEntity) level.getBlockEntity(pos); var buddy = (FluidPipeBlockEntity) level.getBlockEntity(pos.east()); host.setFluidType(HbmFluids.WATER); buddy.setFluidType(HbmFluids.WATER); var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), Direction.UP, pos, false); var id = new ItemStack(ModItems.FLUID_IDENTIFIER_MULTI.get()); FluidIdentifierItem.setType(id, HbmFluids.GAS, true); player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, id);
            try {
                player.setShiftKeyDown(false); block.use(host.getBlockState(), level, pos, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit); check(host.getFluidType() == HbmFluids.GAS && buddy.getFluidType() == HbmFluids.WATER, "normal source identifier changes clicked pipe only: " + block);
                host.setFluidType(HbmFluids.WATER); player.setShiftKeyDown(true); block.use(host.getBlockState(), level, pos, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit); check(host.getFluidType() == HbmFluids.GAS && buddy.getFluidType() == HbmFluids.GAS, "source sneak identifier traverses connected old fluid group: " + block);
                player.setShiftKeyDown(false); FluidIdentifierItem.setType(id, HbmFluids.WATER, true); com.hbm.ntm.network.HbmServerKeybinds.setPressed(player, com.hbm.ntm.network.HbmKeybind.TOOL_ALT, true); block.use(host.getBlockState(), level, pos, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit); check(host.getFluidType() == HbmFluids.GAS && FluidIdentifierItem.getType(id, true) == HbmFluids.GAS, "source ALT samples present pipe type into identifier instead of modifying pipe"); com.hbm.ntm.network.HbmServerKeybinds.setPressed(player, com.hbm.ntm.network.HbmKeybind.TOOL_ALT, false);
                check(!(host instanceof net.minecraft.world.MenuProvider), "source typed pipe controls do not create physical inventory menus");
                if (host instanceof FluidCounterValveBlockEntity counter) {
                    // ROR.run parses the user's command and lowercases the dispatched function name.
                    com.hbm.ntm.api.redstoneoverradio.ROR.run(counter, "setState!1");
                    check(counter.isOpen() && counter.getFluidNode() != null, "source actual ROR valve toggle active");
                    com.hbm.ntm.api.redstoneoverradio.ROR.run(counter, "reset");
                    equal(0, counter.getCounter(), "source actual ROR reset");
                }
                if (host instanceof PaintableDuctBlockEntity paint) {
                    paint.setPaintedState(net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3); var settings = host.getFluidSettings(); var copy = new FluidDuctPaintableBlockEntity(pos, host.getBlockState()); check(copy.pasteFluidSettings(settings, 0, player, false), "source copy settings carries paint plus selected fluid"); equal(3, copy.getPaintedMeta(), "source copied paint meta"); check(copy.getFluidType() == HbmFluids.GAS && copy.getPaintedState().is(net.minecraft.world.level.block.Blocks.STONE), "source copied type and paint independent");
                }
            } finally { com.hbm.ntm.network.HbmServerKeybinds.clear(player); player.setShiftKeyDown(false); level.removeBlock(pos, false); level.removeBlock(pos.east(), false); }
        }
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "intakeSessionFanSourceDisk")
    public static void intakeFanInterpolationNeverBecomesPersistentMachineState(GameTestHelper helper) throws Exception {
        var pos = helper.absolutePos(new BlockPos(256000, 150, 130000)); var state = ModBlocks.MACHINE_INTAKE.get().defaultBlockState(); var host = new IntakeBlockEntity(pos, state); var fan = IntakeBlockEntity.class.getDeclaredField("fan"); fan.setAccessible(true); fan.setFloat(host, 90.0F); var previous = IntakeBlockEntity.class.getDeclaredField("previousFan"); previous.setAccessible(true); previous.setFloat(host, 45.0F); host.setPower(123); host.getCompressedAirTank().setFill(77);
        var disk = host.saveWithoutMetadata(); var fresh = new IntakeBlockEntity(pos, state); fresh.load(disk); equal(0, (long) fresh.getFanSpin(1), "source fresh disk must reset client-only fan angle"); check(!disk.contains("fan") && !disk.contains("prevFan"), "source write only power/compair excludes fan interpolation"); equal(123, fresh.getPower(), "source real HE persists independently from client animation"); equal(77, fresh.getCompressedAirTank().getFill(), "source real compressedAIR persists independently");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "stirlingAllProfilesLongSnapshots")
    public static void threeStirlingProfilesKeepSourceLongOutputAndTransientHeatAcrossBothClientPayloads(GameTestHelper helper) {
        var level = helper.getLevel(); int index = 0;
        for (var block : List.of(ModBlocks.MACHINE_STIRLING.get(), ModBlocks.MACHINE_STIRLING_STEEL.get(), ModBlocks.MACHINE_STIRLING_CREATIVE.get())) {
            var pos = helper.absolutePos(new BlockPos(254000 + index++ * 64, 150, 130000)); level.getChunkAt(pos); level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL); level.setBlock(pos.below(), ModBlocks.HEATER_FIREBOX.get().defaultBlockState(), Block.UPDATE_ALL); var host = (StirlingBlockEntity) level.getBlockEntity(pos); var source = (FireboxHeaterBlockEntity) level.getBlockEntity(pos.below()); var heatTag = source.saveWithoutMetadata(); heatTag.putInt("heatEnergy", 1000); source.load(heatTag); StirlingBlockEntity.serverTick(level, pos, host.getBlockState(), host); equal(0, host.heat(), "source end tick clears borrowed heat after capturing visual fields"); long generated = block == ModBlocks.MACHINE_STIRLING_CREATIVE.get() ? 100 : 50; equal(generated, host.getPower(), "source actual below heat produces profile output");
            try {
                var client = new StirlingBlockEntity(pos, host.getBlockState()); client.handleUpdateTag(host.getUpdateTag()); equal(100, client.heat(), "source runtime heat snapshot retains preclear100 in all3profiles"); check(client.hasCog() == host.hasCog(), "source cog flag reaches current snapshot"); equal(generated, client.getPower(), "source snapshot retains preconsumer generated budget");
                var wire = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer()); host.serializeLegacyBufPacket(wire); client.deserializeLegacyBufPacket(wire); equal(0, wire.readableBytes(), "source complete Stirling binary consumed"); wire.release(); equal(generated, client.getPower(), "source binary retains generated budget"); equal(100, client.heat(), "source binary captures heat before endtick clear");
                var display = new StirlingBlockEntity(pos, host.getBlockState()); display.setPower(4_294_967_313L); client.handleUpdateTag(display.getUpdateTag()); equal(4_294_967_313L, client.getPower(), "unbuffered full long source field survives snapshot without int truncation"); wire = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer()); display.serializeLegacyBufPacket(wire); client.deserializeLegacyBufPacket(wire); wire.release(); equal(4_294_967_313L, client.getPower(), "unbuffered full long field survives binary"); host.setPower(4_294_967_313L);
                var disk = host.saveWithoutMetadata(); var fresh = new StirlingBlockEntity(pos, host.getBlockState()); fresh.load(disk); equal(4_294_967_313L, fresh.getPower(), "source dynamic budget survives disk even above integer max"); equal(0, fresh.heat(), "source runtime heat resets separately from persistent budget"); check(!disk.contains("heat") && !disk.contains("spin") && !disk.contains("lastSpin"), "source disk excludes all visual/borrowed transient heat fields"); check(!(host instanceof net.minecraft.world.MenuProvider), "source Stirling has no physical inventory menu");
            } finally { level.removeBlock(pos, false); level.removeBlock(pos.below(), false); }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "intakeExactOverwriteAndPackets")
    public static void intakeActualTickUsesOneHundredHeToReplaceAirAndPacketsKeepBothResources(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(255000, 150, 130000)); level.getChunkAt(pos); level.setBlock(pos, ModBlocks.MACHINE_INTAKE.get().defaultBlockState(), Block.UPDATE_ALL); var host = (IntakeBlockEntity) level.getBlockEntity(pos);
        try {
            host.setPower(99); host.getCompressedAirTank().setFill(17); IntakeBlockEntity.serverTick(level, pos, host.getBlockState(), host); equal(99, host.getPower(), "source below100HE threshold never debits partial budget"); equal(17, host.getCompressedAirTank().getFill(), "source insufficientHE retains old AIR pool");
            host.setPower(100); IntakeBlockEntity.serverTick(level, pos, host.getBlockState(), host); equal(0, host.getPower(), "source exact100HE threshold debits once"); equal(1000, host.getCompressedAirTank().getFill(), "source production replaces oldAIR fill with1000 instead of adding1000");
            host.setPower(200); IntakeBlockEntity.serverTick(level, pos, host.getBlockState(), host); equal(100, host.getPower(), "source still charges100HE even if AIR already full"); equal(1000, host.getCompressedAirTank().getFill(), "full source AIR remains1000 after overwrite");
            var client = new IntakeBlockEntity(pos, host.getBlockState()); client.handleUpdateTag(host.getUpdateTag()); equal(100, client.getPower(), "source power reaches snapshot"); equal(1000, client.getCompressedAirTank().getFill(), "source AIR reaches snapshot"); var wire = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer()); host.serializeLegacyBufPacket(wire); client.deserializeLegacyBufPacket(wire); equal(0, wire.readableBytes(), "source intake loaded?HE?AIR packet completely read"); wire.release(); equal(100, client.getPower(), "source HE packet not stale"); equal(1000, client.getCompressedAirTank().getFill(), "source actual AIR output retained by binary");
            var disk = host.saveWithoutMetadata(); var fresh = new IntakeBlockEntity(pos, host.getBlockState()); fresh.load(disk); equal(100, fresh.getPower(), "source HE disk exact"); equal(1000, fresh.getCompressedAirTank().getFill(), "source AIR disk exact"); check(!(host instanceof net.minecraft.world.MenuProvider), "source intake has no physical inventory/menu");
        } finally { host.getCompressedAirTank().setFill(0); level.removeBlock(pos, false); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "chimneyBothNaturalSessionAndAsh", timeoutTicks = 2000)
    public static void bothChimneysNaturalDiskResetOnlySessionAndResumeRemoteSmokeIntoSameAshOwner(GameTestHelper helper) {
        var level = helper.getLevel(); var positions = new ArrayList<BlockPos>(); var olds = new ArrayList<ChimneyBlockEntity>(); var supplies = new ArrayList<HbmFluidTank>(); var sources = new ArrayList<Tanks>(); int[] phases = new int[2];
        for (int i = 0; i < 2; i++) {
            var anchor = helper.absolutePos(new BlockPos(252000 + i * 64, 150, 130000)); var pos = new BlockPos((anchor.getX() & ~15) + 8, anchor.getY(), (anchor.getZ() & ~15) + 8); positions.add(pos); var chunk = new net.minecraft.world.level.ChunkPos(pos); level.setChunkForced(chunk.x, chunk.z, true); level.setBlock(pos.below(), ModBlocks.MACHINE_ASHPIT.get().defaultBlockState(), Block.UPDATE_ALL); level.setBlock(pos, (i == 0 ? ModBlocks.CHIMNEY_BRICK : ModBlocks.CHIMNEY_INDUSTRIAL).get().defaultBlockState(), Block.UPDATE_ALL); var host = (ChimneyBlockEntity) level.getBlockEntity(pos); olds.add(host); pipe(level, pos.east(2), HbmFluids.SMOKE); var supply = new HbmFluidTank(HbmFluids.SMOKE, 7); supply.setFill(7); supplies.add(supply); var source = new Tanks(supply); sources.add(source); ((FluidPipeBlockEntity) level.getBlockEntity(pos.east(2))).getFluidNet().addProvider(source);
        }
        helper.runAfterDelay(1900, () -> { if (java.util.Arrays.stream(phases).anyMatch(value -> value != 4)) { for (var pos : positions) { var chunk = new net.minecraft.world.level.ChunkPos(pos); level.setChunkForced(chunk.x, chunk.z, false); } helper.fail("chimney source natural phases=" + java.util.Arrays.toString(phases)); } });
        helper.onEachTick(() -> {
            try {
                for (int i = 0; i < 2; i++) {
                    var pos = positions.get(i); var chunk = new net.minecraft.world.level.ChunkPos(pos); var old = olds.get(i);
                    if (phases[i] == 0) {
                        if (!level.areEntitiesLoaded(chunk.toLong())) continue; var liveDuct = (FluidPipeBlockEntity) level.getBlockEntity(pos.east(2)); if (liveDuct.getFluidNet() != null) liveDuct.getFluidNet().addProvider(sources.get(i)); if (supplies.get(i).getFill() != 0) continue; var ashpit = (AshpitBlockEntity) level.getBlockEntity(pos.below()); var stored = ashpit.saveWithoutMetadata(); if (stored.getInt("ashLevelFly") != 7) continue; equal(i == 0 ? 0 : 7, stored.getInt("ashLevelSoot"), "normal actual smoke network flushes industrial-only soot");
                        var client = new ChimneyBlockEntity(pos, old.getBlockState()); client.handleUpdateTag(old.getUpdateTag()); equal(old.getOnTicks(), client.getOnTicks(), "source session activity reaches snapshot"); var packet = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer()); old.serializeLegacyBufPacket(packet); client.deserializeLegacyBufPacket(packet); equal(0, packet.readableBytes(), "source chimney packet is precisely current onTicks int"); packet.release(); equal(old.getOnTicks(), client.getOnTicks(), "source session activity reaches binary");
                        ((FluidPipeBlockEntity) level.getBlockEntity(pos.east(2))).getFluidNet().removeProvider(sources.get(i)); level.setChunkForced(chunk.x, chunk.z, false); phases[i] = 1;
                    } else if (phases[i] == 1) {
                        if (level.getChunkSource().hasChunk(chunk.x, chunk.z) || !old.isRemoved()) continue; level.setChunkForced(chunk.x, chunk.z, true); level.getChunkAt(pos); phases[i] = 2;
                    } else if (phases[i] == 2) {
                        if (!level.areEntitiesLoaded(chunk.toLong())) continue; var fresh = (ChimneyBlockEntity) level.getBlockEntity(pos); check(fresh != old && !fresh.isRemoved(), "source actual disk creates fresh chimney authority"); equal(0, fresh.getOnTicks(), "chimney source activity is session-only on actual fresh disk"); var stored = ((AshpitBlockEntity) level.getBlockEntity(pos.below())).saveWithoutMetadata(); equal(7, stored.getInt("ashLevelFly"), "actual source ash owner retains previously flushed7 across disk"); equal(i == 0 ? 0 : 7, stored.getInt("ashLevelSoot"), "actual source ashpit preserves industrial soot independently");
                        var duct = (FluidPipeBlockEntity) level.getBlockEntity(pos.east(2)); duct.refreshFluidNode(); HbmFluidNodespace.rebuildChanged(level); supplies.get(i).setFill(7); duct.getFluidNet().addProvider(sources.get(i)); phases[i] = 3;
                    } else if (phases[i] == 3) {
                        var liveDuct = (FluidPipeBlockEntity) level.getBlockEntity(pos.east(2)); if (liveDuct.getFluidNet() != null) liveDuct.getFluidNet().addProvider(sources.get(i)); if (supplies.get(i).getFill() != 0) continue; var stored = ((AshpitBlockEntity) level.getBlockEntity(pos.below())).saveWithoutMetadata(); if (stored.getInt("ashLevelFly") != 14) continue; equal(i == 0 ? 0 : 14, stored.getInt("ashLevelSoot"), "fresh source keepalive resumes smoke?same ash owner once with no repeated old7");
                        ((FluidPipeBlockEntity) level.getBlockEntity(pos.east(2))).getFluidNet().removeProvider(sources.get(i)); level.removeBlock(pos, false); level.removeBlock(pos.below(), false); level.removeBlock(pos.east(2), false); level.setChunkForced(chunk.x, chunk.z, false); phases[i] = 4;
                    }
                }
                if (java.util.Arrays.stream(phases).allMatch(value -> value == 4)) helper.succeed();
            } catch (RuntimeException | AssertionError failure) { for (var pos : positions) { var chunk = new net.minecraft.world.level.ChunkPos(pos); level.setChunkForced(chunk.x, chunk.z, false); } helper.fail(failure.getMessage()); }
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "boilerActualIdentifierAndPacketOrder")
    public static void bothHeatBoilerProfilesUseActualIdentifierAndSourcePreConversionPacketFields(GameTestHelper helper) {
        var level = helper.getLevel(); var player = FakePlayerFactory.getMinecraft(level); int index = 0;
        try (var config = new CommonConfigScope()) {
            BoilerConfig.CAN_EXPLODE.set(false);
            check(!BoilerConfig.canExplode(), "packet test disables bursting in its in-memory config");
            for (var block : List.of(ModBlocks.MACHINE_BOILER.get(), ModBlocks.MACHINE_INDUSTRIAL_BOILER.get())) {
                var pos = helper.absolutePos(new BlockPos(250000 + index++ * 64, 150, 130000)); level.getChunkAt(pos); level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL); var host = (BoilerBlockEntity) level.getBlockEntity(pos); var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), Direction.UP, pos, false);
                var identifier = new ItemStack(ModItems.FLUID_IDENTIFIER_MULTI.get()); FluidIdentifierItem.setType(identifier, HbmFluids.OIL, true); player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, identifier); player.setShiftKeyDown(false); check(block.use(host.getBlockState(), level, pos, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit).consumesAction(), "source actual identifier use selects boiler feed"); check(host.getFeedTank().getTankType() == HbmFluids.OIL, "actual oil identifier reaches core selected feed");
                FluidIdentifierItem.setType(identifier, HbmFluids.DIESEL, true); block.use(host.getBlockState(), level, pos, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit); check(host.getFeedTank().getTankType() == HbmFluids.OIL, "actual non-heatable identifier consumes click but preserves valid feed");
                FluidIdentifierItem.setType(identifier, HbmFluids.WATER, true); player.setShiftKeyDown(true); block.use(host.getBlockState(), level, pos, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit); check(host.getFeedTank().getTankType() == HbmFluids.OIL, "source sneaking consumes action without changing feed"); player.setShiftKeyDown(false); block.use(host.getBlockState(), level, pos, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit); check(host.getFeedTank().getTankType() == HbmFluids.WATER, "source actual nonsneaking identifier restores water feed");
                host.getFeedTank().setFill(3); host.getSteamTank().setFill(0); host.addHeat(1_000_000); BoilerBlockEntity.serverTick(level, pos, host.getBlockState(), host); equal(0, host.getFeedTank().getFill(), "server source normal operation consumes3water"); equal(300, host.getSteamTank().getFill(), "server source normal operation produces300steam");
                var client = new BoilerBlockEntity(pos, host.getBlockState()); client.handleUpdateTag(host.getUpdateTag()); equal(0, client.getFeedTank().getFill(), "modern current-state snapshot is distinct from source buffered packet phase"); var wire = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer()); host.serializeLegacyBufPacket(wire); client.deserializeLegacyBufPacket(wire); equal(0, wire.readableBytes(), "source packet fully consumed in exact per-profile order"); wire.release(); equal(3, client.getFeedTank().getFill(), "source binary captures feed before conversion"); equal(300, client.getSteamTank().getFill(), "source binary captures steam after conversion"); check(!client.hasExploded(), "ordinary source packet preserves healthy state");
                check("0".equals(host.provideRORValue(com.hbm.ntm.api.redstoneoverradio.ROR.value("input"))) && "300".equals(host.provideRORValue(com.hbm.ntm.api.redstoneoverradio.ROR.value("output"))), "source ROR reads current authoritative tanks independently from visual packet phase");
                for (var tank : host.getAllTanks()) tank.setFill(0); level.removeBlock(pos, false);
            }
        } finally { player.setShiftKeyDown(false); player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "woodNormalBurnNaturalDisk", timeoutTicks = 2000)
    public static void woodBurnerNormalProductionPausesThenRestoresExactFuelBurnAndPowerFromNaturalDisk(GameTestHelper helper) {
        var level = helper.getLevel(); var player = FakePlayerFactory.getMinecraft(level); var anchor = helper.absolutePos(new BlockPos(249000, 150, 130000)); var pos = new BlockPos((anchor.getX() & ~15) + 8, anchor.getY(), (anchor.getZ() & ~15) + 8); var chunk = new net.minecraft.world.level.ChunkPos(pos); level.setChunkForced(chunk.x, chunk.z, true); level.setBlock(pos, ModBlocks.MACHINE_WOOD_BURNER.get().defaultBlockState(), Block.UPDATE_ALL); var old = (WoodBurnerBlockEntity) level.getBlockEntity(pos); old.getItems().setStackInSlot(0, new ItemStack(Items.COAL, 2)); old.handleLegacyButton(player, 0, WoodBurnerBlockEntity.CONTROL_TOGGLE); int[] phase = {0}; int[] burn = {0}; long[] power = {0};
        helper.runAfterDelay(1900, () -> { if (phase[0] != 4) { level.setChunkForced(chunk.x, chunk.z, false); helper.fail("wood natural source disk phase=" + phase[0]); } });
        helper.onEachTick(() -> {
            try {
                if (phase[0] == 0) {
                    if (!level.areEntitiesLoaded(chunk.toLong()) || old.getPower() < 300) return;
                    equal(1, old.getItems().getStackInSlot(0).getCount(), "source normal ticker refuels only one coal before unload"); old.handleLegacyButton(player, 0, WoodBurnerBlockEntity.CONTROL_TOGGLE); burn[0] = old.getBurnTime(); power[0] = old.getPower(); level.setChunkForced(chunk.x, chunk.z, false); phase[0] = 1;
                } else if (phase[0] == 1) {
                    if (level.getChunkSource().hasChunk(chunk.x, chunk.z) || !old.isRemoved()) return;
                    equal(burn[0], old.getBurnTime(), "source off state pauses remaining burn until actual unload"); equal(power[0], old.getPower(), "source off state preserves accumulated generated HE while unloading"); level.setChunkForced(chunk.x, chunk.z, true); level.getChunkAt(pos); phase[0] = 2;
                } else if (phase[0] == 2) {
                    if (!level.areEntitiesLoaded(chunk.toLong())) return; var fresh = (WoodBurnerBlockEntity) level.getBlockEntity(pos); check(fresh != old && !fresh.isRemoved(), "natural disk restores new burner authority"); equal(burn[0], fresh.getBurnTime(), "actual source countdown saved exactly"); equal(power[0], fresh.getPower(), "actual source stored power saved exactly"); equal(1, fresh.getItems().getStackInSlot(0).getCount(), "actual disk preserves unconsumed second coal"); check(!fresh.isOn() && !fresh.isLiquidBurn(), "source independent control states persist"); equal(0, fresh.getPowerGen(), "source current generation sample resets naturally after disk"); fresh.handleLegacyButton(player, 0, WoodBurnerBlockEntity.CONTROL_TOGGLE); phase[0] = 3;
                } else if (phase[0] == 3) {
                    var fresh = (WoodBurnerBlockEntity) level.getBlockEntity(pos); if (fresh.getBurnTime() == burn[0]) return; equal(burn[0] - 1, fresh.getBurnTime(), "source resumed normal ticker consumes next saved burn exactly once"); equal(power[0] + 100, fresh.getPower(), "source resumed normal ticker credits next100HE exactly once"); equal(1, fresh.getItems().getStackInSlot(0).getCount(), "continuation does not refuel or double consume pending coal"); for (int slot = 0; slot < 6; slot++) fresh.getItems().setStackInSlot(slot, ItemStack.EMPTY); level.removeBlock(pos, false); level.setChunkForced(chunk.x, chunk.z, false); phase[0] = 4; helper.succeed();
                }
            } catch (RuntimeException | AssertionError failure) { level.setChunkForced(chunk.x, chunk.z, false); helper.fail(failure.getMessage()); }
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "drainFiniteSpillAndAntimatter")
    public static void drainOilThresholdActualSurfaceAndAntimatterEarlyReturnKeepSourceDamageAndRecovery(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(248000, 150, 130000)); for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.getChunkAt(pos.offset(x * 16, 0, z * 16));
        for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) level.setBlock(pos.offset(x, -5, z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(pos, ModBlocks.MACHINE_DRAIN.get().defaultBlockState(), Block.UPDATE_ALL); var host = (DrainBlockEntity) level.getBlockEntity(pos); host.setTankType(HbmFluids.OIL);
        long seed = 0; double dx = 0, dz = 0;
        for (; seed < 10000; seed++) { var rng = net.minecraft.util.RandomSource.create(seed); if (rng.nextInt(20) != 0) continue; dx = rng.nextGaussian() * 5; dz = rng.nextGaussian() * 5; if (Math.abs(dx) < 5 && Math.abs(dz) < 5) break; }
        check(seed < 10000, "finite deterministic source oil spill chance"); var facing = host.getBlockState().getValue(HorizontalMachineBlock.FACING); var start = net.minecraft.world.phys.Vec3.atCenterOf(pos).add(-facing.getStepX() * 3, 0, -facing.getStepZ() * 3); var hit = level.clip(new net.minecraft.world.level.ClipContext(start, start.add(dx, -25, dz), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, null)); var spillPos = hit.getBlockPos().above();
        host.getTank().setFill(198); level.random.setSeed(seed); DrainBlockEntity.serverTick(level, pos, host.getBlockState(), host); equal(99, host.getTank().getFill(), "source oil spill below100 threshold still debits half"); check(level.getBlockState(spillPos).isAir(), "source99 spilled mB cannot place oil surface even with winning random seed");
        host.getTank().setFill(200); level.random.setSeed(seed); DrainBlockEntity.serverTick(level, pos, host.getBlockState(), host); equal(100, host.getTank().getFill(), "source threshold200 stored spills exactly100mB"); check(level.getBlockState(spillPos).is(ModBlocks.OIL_SPILL.get()), "source winning chance plus viscous flammable liquid creates actual oil spill on UP surface");
        var snapshot = new DrainBlockEntity(pos, host.getBlockState()); snapshot.handleUpdateTag(host.getUpdateTag()); equal(100, snapshot.getTank().getFill(), "drain snapshot keeps source remaining fluid"); var fresh = new DrainBlockEntity(pos, host.getBlockState()); fresh.load(host.saveWithoutMetadata()); equal(100, fresh.getTank().getFill(), "source drain tank persists selected fluid and remainder"); check(fresh.getTank().getTankType() == HbmFluids.OIL, "source drain selected type persists");
        host.getTank().setFill(0); level.removeBlock(pos, false); level.removeBlock(spillPos, false);
        var amatPos = pos.east(128); for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.getChunkAt(amatPos.offset(x * 16, 0, z * 16)); level.setBlock(amatPos, ModBlocks.MACHINE_DRAIN.get().defaultBlockState(), Block.UPDATE_ALL); var antimatter = (DrainBlockEntity) level.getBlockEntity(amatPos); antimatter.setTankType(HbmFluids.AMAT); antimatter.getTank().setFill(7); DrainBlockEntity.serverTick(level, amatPos, antimatter.getBlockState(), antimatter); equal(7, antimatter.getTank().getFill(), "source antimatter branch explodes and returns before ordinary half debit"); check(antimatter.isRemoved(), "actual antimatter explosion destroys old drain authority"); level.setBlock(amatPos, ModBlocks.MACHINE_DRAIN.get().defaultBlockState(), Block.UPDATE_ALL); var replaced = (DrainBlockEntity) level.getBlockEntity(amatPos); check(replaced != antimatter && replaced.getTank().getFill() == 0, "source replacement recovers fresh empty drain after explosion"); replaced.setTankType(HbmFluids.WATER); replaced.getTank().setFill(7); DrainBlockEntity.serverTick(level, amatPos, replaced.getBlockState(), replaced); equal(4, replaced.getTank().getFill(), "replacement resumes ordinary source half spill"); replaced.getTank().setFill(0); level.removeBlock(amatPos, false);
        for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) level.removeBlock(pos.offset(x, -5, z), false);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "boilerFiniteBurstPersistenceAndRecovery")
    public static void boilerBurstRemovesOnlyNineteenSourceCellsKeepsCoreAndPersistsDamageUntilReplacement(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(247000, 150, 130000)); for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.getChunkAt(pos.offset(x * 16, 0, z * 16)); var block = ModBlocks.MACHINE_BOILER.get(); var state = block.defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL); ((com.hbm.ntm.multiblock.LegacyMultiblockPlaceable) block).completeDirectMultiblockPlacement(level, pos, state, null, new ItemStack(block)); var host = (BoilerBlockEntity) level.getBlockEntity(pos); var layout = ((com.hbm.ntm.multiblock.MultiblockCoreBlock) block).getMultiblockLayout(state, level, pos); check(com.hbm.ntm.multiblock.MultiblockHelper.isLayoutComplete(level, pos, layout), "source complete boiler before blocked-output burst"); var outside = pos.offset(2, 2, 0); level.setBlock(outside, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        try (var config = new CommonConfigScope()) {
            host.getFeedTank().setFill(1); host.getSteamTank().setFill(host.getSteamTank().getMaxFill() - 99); BoilerConfig.CAN_EXPLODE.set(true); BoilerBlockEntity.serverTick(level, pos, host.getBlockState(), host); check(host.hasExploded() && level.getBlockEntity(pos) == host && !host.isRemoved(), "source burst retains live original core to render damaged state"); check(level.getBlockState(pos.above()).isAir(), "source axial cell above is explicitly removed"); for (int x = -1; x <= 1; x++) for (int y = 2; y <= 3; y++) for (int z = -1; z <= 1; z++) check(level.getBlockState(pos.offset(x, y, z)).isAir(), "source exact3x2x3 upper cells removed"); check(level.getBlockState(outside).is(net.minecraft.world.level.block.Blocks.STONE), "source entity-only VNT has no allocator and does not destroy outside listed cells");
            int feed = host.getFeedTank().getFill(), steam = host.getSteamTank().getFill(), heat = host.getHeat(); BoilerBlockEntity.serverTick(level, pos, host.getBlockState(), host); equal(feed, host.getFeedTank().getFill(), "damaged next source tick cannot process remaining feed"); equal(steam, host.getSteamTank().getFill(), "damaged next tick cannot export or manufacture steam"); equal(heat, host.getHeat(), "damaged next tick does not pull heat");
            var client = new BoilerBlockEntity(pos, host.getBlockState()); client.handleUpdateTag(host.getUpdateTag()); check(client.hasExploded(), "damaged chunk snapshot reaches fresh client"); var wire = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer()); host.serializeLegacyBufPacket(wire); equal(1, wire.readableBytes(), "damaged legacy packet has exactly exploded guard byte without stale normal payload"); client.deserializeLegacyBufPacket(wire); wire.release(); check(client.hasExploded(), "damaged binary guard reaches client");
            var fresh = new BoilerBlockEntity(pos, host.getBlockState()); fresh.load(host.saveWithoutMetadata()); check(fresh.hasExploded(), "source damage survives fresh disk and cannot be cured by reload"); equal(feed, fresh.getFeedTank().getFill(), "damage disk preserves source stored feed"); equal(steam, fresh.getSteamTank().getFill(), "damage disk preserves source stored steam");
            level.removeBlock(pos, false); level.setBlock(pos, state, Block.UPDATE_ALL); ((com.hbm.ntm.multiblock.LegacyMultiblockPlaceable) block).completeDirectMultiblockPlacement(level, pos, state, null, new ItemStack(block)); var renewed = (BoilerBlockEntity) level.getBlockEntity(pos); check(renewed != host && !renewed.hasExploded(), "actual replacement recovers source clean boiler instead of reviving old authority"); check(com.hbm.ntm.multiblock.MultiblockHelper.isLayoutComplete(level, pos, layout), "actual replacement reconstructs complete source boiler"); renewed.getFeedTank().setFill(1); renewed.addHeat(10000); BoilerBlockEntity.serverTick(level, pos, renewed.getBlockState(), renewed); check(renewed.getSteamTank().getFill() > 0 && renewed.getFeedTank().getFill() == 0, "replacement resumes normal exact water boiling");
        } finally { if (level.getBlockEntity(pos) instanceof BoilerBlockEntity live) for (var tank : live.getAllTanks()) tank.setFill(0); level.removeBlock(pos, false); level.removeBlock(outside, false); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fluidPumpFiniteControlAndSessionDisk")
    public static void fluidPumpSourceControlsMenuWordsAndDiskKeepSettingsButResampleWorldRedstone(GameTestHelper helper) {
        var level = helper.getLevel(); var player = FakePlayerFactory.getMinecraft(level); var pos = helper.absolutePos(new BlockPos(246000, 150, 130000)); level.getChunkAt(pos); level.setBlock(pos, ModBlocks.FLUID_PUMP.get().defaultBlockState(), Block.UPDATE_ALL); var host = (FluidPumpBlockEntity) level.getBlockEntity(pos);
        try {
            var control = new CompoundTag(); control.putInt("capacity", 10_001); control.putByte("pressure", (byte) 7); control.putByte("priority", (byte) com.hbm.ntm.energy.HbmEnergyReceiver.ConnectionPriority.HIGH.ordinal()); host.receiveControl(control); equal(10_000, host.getBufferSize(), "source control upper buffer clamps10000"); equal(5, host.getPressure(), "source pressure clamps5"); check(host.getPriority() == com.hbm.ntm.energy.HbmEnergyReceiver.ConnectionPriority.HIGH, "source priority control resolves enum");
            host.setIdentifiedType(HbmFluids.WATER); host.getTank().setFill(77); control.putInt("capacity", -1); control.remove("pressure"); control.putByte("priority", (byte) -1); host.receiveControl(control); equal(0, host.getBufferSize(), "source negative buffer clamps0"); equal(77, host.getTank().getFill(), "source capacity decrease preserves buffered fluid"); check(host.getReceivingTanks().isEmpty(), "source shrink-below-fill blocks further native receiving"); control.putByte("pressure", (byte) -1); host.receiveControl(control); equal(0, host.getPressure(), "negative pressure clamps0"); equal(0, host.getTank().getFill(), "source explicit pressure change discards old pressure fluid"); host.getTank().setFill(77);
            level.setBlock(pos.above(), net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL); FluidPumpBlockEntity.serverTick(level, pos, host.getBlockState(), host); check(host.isRedstoneBlocked() && host.getSendingTanks().isEmpty(), "actual world redstone suppresses sending without deleting77mB");
            var server = new com.hbm.ntm.menu.FluidPumpMenu(1, player.getInventory(), host); var clientHost = new FluidPumpBlockEntity(pos, host.getBlockState()); var client = new com.hbm.ntm.menu.FluidPumpMenu(1, player.getInventory(), clientHost); server.addSlotListener(new net.minecraft.world.inventory.ContainerListener() {
                @Override public void slotChanged(net.minecraft.world.inventory.AbstractContainerMenu menu, int slot, ItemStack stack) { }
                @Override public void dataChanged(net.minecraft.world.inventory.AbstractContainerMenu menu, int slot, int value) { client.setData(slot, (short) value); }
            }); server.broadcastChanges(); equal(77, client.getFill(), "actual signed-short DataSlots retain buffered fluid"); equal(0, client.getBufferSize(), "actual menu reports configured0 independently from larger physical tank"); check(client.isRedstoneBlocked() && server.slots.isEmpty() && server.quickMoveStack(player, 0).isEmpty(), "source pump control menu has no physical item slots");
            clientHost.handleUpdateTag(host.getUpdateTag()); equal(77, clientHost.getTank().getFill(), "narrow snapshot preserves actual source buffer"); check(clientHost.isRedstoneBlocked(), "live snapshot keeps present world blocking indication");
            var disk = host.saveWithoutMetadata(); var fresh = new FluidPumpBlockEntity(pos, host.getBlockState()); fresh.load(disk); equal(77, fresh.getTank().getFill(), "source disk preserves buffered fluid despite zero configured limit"); equal(0, fresh.getBufferSize(), "source configured limit persistent"); check(!fresh.isRedstoneBlocked(), "fresh source disk must resample world redstone rather than persist last session indication"); check(!disk.contains("redstone"), "source disk keys t/p/buffer exclude sampled redstone");
            level.removeBlock(pos.above(), false); FluidPumpBlockEntity.serverTick(level, pos, host.getBlockState(), host); check(!host.isRedstoneBlocked() && !host.getSendingTanks().isEmpty(), "world redstone removal resumes native output authority");
        } finally { host.getTank().setFill(0); level.removeBlock(pos.above(), false); level.removeBlock(pos, false); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "condenserNaturalPersistentCycles", timeoutTicks = 2000)
    public static void fourCondenserProfilesKeepWholeConversionsGateAndFreshDiskResourceRecovery(GameTestHelper helper) {
        var level = helper.getLevel(); var blocks = List.of(ModBlocks.MACHINE_CONDENSER.get(), ModBlocks.MACHINE_CONDENSER_POWERED.get(), ModBlocks.MACHINE_TOWER_SMALL.get(), ModBlocks.MACHINE_TOWER_LARGE.get());
        var positions = new ArrayList<BlockPos>(); var olds = new ArrayList<HbmFluidBlockEntity>(); int[] phases = new int[4]; long[] savedPower = new long[4];
        for (int i = 0; i < 4; i++) {
            var anchor = helper.absolutePos(new BlockPos(245000 + i * 64, 150, 130000)); var pos = new BlockPos((anchor.getX() & ~15) + 8, anchor.getY(), (anchor.getZ() & ~15) + 8); positions.add(pos); var chunk = new net.minecraft.world.level.ChunkPos(pos); level.setChunkForced(chunk.x, chunk.z, true); level.setBlock(pos, blocks.get(i).defaultBlockState(), Block.UPDATE_ALL); var host = (HbmFluidBlockEntity) level.getBlockEntity(pos); olds.add(host);
            var input = host.getAllTanks().get(0); var output = host.getAllTanks().get(1); input.setFill(11); output.setFill(output.getMaxFill() - 1);
            if (host instanceof PoweredCondenserBlockEntity powered) powered.setPower(0);
        }
        helper.runAfterDelay(1900, () -> { if (java.util.Arrays.stream(phases).anyMatch(value -> value != 4)) { for (var pos : positions) { var chunk = new net.minecraft.world.level.ChunkPos(pos); level.setChunkForced(chunk.x, chunk.z, false); } helper.fail("condenser natural disk phases=" + java.util.Arrays.toString(phases)); } });
        helper.onEachTick(() -> {
            try {
                for (int i = 0; i < 4; i++) {
                    var pos = positions.get(i); var chunk = new net.minecraft.world.level.ChunkPos(pos); var old = olds.get(i);
                    if (phases[i] == 0) {
                        if (!level.areEntitiesLoaded(chunk.toLong())) continue;
                        var input = old.getAllTanks().get(0); var output = old.getAllTanks().get(1);
                        if (old instanceof PoweredCondenserBlockEntity powered) {
                            equal(11, input.getFill(), "powered source missing whole convert*10 gate retains all input"); equal(output.getMaxFill() - 1, output.getFill(), "missing HE gate cannot credit water"); powered.setPower(10_000);
                            PoweredCondenserBlockEntity.serverTick(level, pos, powered.getBlockState(), powered);
                        }
                        if (input.getFill() != 10) continue;
                        equal(output.getMaxFill(), output.getFill(), "source1mB output space limits whole1:1 conversion");
                        if (old instanceof HbmEnergyAndFluidBlockEntity energy) savedPower[i] = energy.getPower();
                        var client = (HbmFluidBlockEntity) old.getType().create(pos, old.getBlockState()); client.handleUpdateTag(old.getUpdateTag()); var wire = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer()); old.serializeLegacyBufPacket(wire); client.deserializeLegacyBufPacket(wire); wire.release(); equal(input.getFill(), client.getAllTanks().get(0).getFill(), "source conversion input reaches fresh snapshot and binary client"); equal(output.getFill(), client.getAllTanks().get(1).getFill(), "source output reaches fresh binary client");
                        level.setChunkForced(chunk.x, chunk.z, false); phases[i] = 1;
                    } else if (phases[i] == 1) {
                        if (level.getChunkSource().hasChunk(chunk.x, chunk.z) || !old.isRemoved()) continue;
                        equal(10, old.getAllTanks().get(0).getFill(), "full output source blocker keeps remaining input stable until actual unload"); level.setChunkForced(chunk.x, chunk.z, true); level.getChunkAt(pos); phases[i] = 2;
                    } else if (phases[i] == 2) {
                        if (!level.areEntitiesLoaded(chunk.toLong())) continue; var fresh = (HbmFluidBlockEntity) level.getBlockEntity(pos); check(fresh != old && !fresh.isRemoved(), "fresh condenser disk authority differs from unloaded object"); equal(10, fresh.getAllTanks().get(0).getFill(), "source input remainder survives disk exact"); var output = fresh.getAllTanks().get(1); equal(output.getMaxFill(), output.getFill(), "source filled output survives disk exact"); if (fresh instanceof HbmEnergyAndFluidBlockEntity energy) equal(savedPower[i], energy.getPower(), "source powered condenser retained HE exact");
                        output.drain(7, false); fresh.setChanged(); phases[i] = 3;
                    } else if (phases[i] == 3) {
                        var fresh = (HbmFluidBlockEntity) level.getBlockEntity(pos); if (fresh.getAllTanks().get(0).getFill() != 3) continue; var output = fresh.getAllTanks().get(1); equal(output.getMaxFill(), output.getFill(), "source normal resumed ticker refills exactly opened7mB output"); if (fresh instanceof HbmEnergyAndFluidBlockEntity energy) equal(Math.max(0, savedPower[i] - 7L * com.hbm.ntm.config.PoweredCondenserConfig.powerConsumption()), energy.getPower(), "resumed source conversion debits configured HE exactly");
                        for (var tank : fresh.getAllTanks()) tank.setFill(0); level.removeBlock(pos, false); level.setChunkForced(chunk.x, chunk.z, false); phases[i] = 4;
                    }
                }
                if (java.util.Arrays.stream(phases).allMatch(value -> value == 4)) helper.succeed();
            } catch (RuntimeException | AssertionError failure) { for (var pos : positions) { var chunk = new net.minecraft.world.level.ChunkPos(pos); level.setChunkForced(chunk.x, chunk.z, false); } helper.fail(failure.getMessage()); }
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "woodSessionDiskReading")
    public static void woodBurnerCurrentPowerGenerationIsPacketOnlyWhileStoredFuelAndPowerPersist(GameTestHelper helper) {
        var level = helper.getLevel(); var player = FakePlayerFactory.getMinecraft(level); var pos = helper.absolutePos(new BlockPos(244000, 150, 130000)); level.getChunkAt(pos); level.setBlock(pos, ModBlocks.MACHINE_WOOD_BURNER.get().defaultBlockState(), Block.UPDATE_ALL); var host = (WoodBurnerBlockEntity) level.getBlockEntity(pos);
        try {
            host.getItems().setStackInSlot(0, new ItemStack(Items.COAL, 2)); WoodBurnerBlockEntity.serverTick(level, pos, host.getBlockState(), host); host.handleLegacyButton(player, 0, WoodBurnerBlockEntity.CONTROL_TOGGLE); WoodBurnerBlockEntity.serverTick(level, pos, host.getBlockState(), host); equal(100, host.getPowerGen(), "actual normal solid tick has current source100 HE production sample");
            var client = new WoodBurnerBlockEntity(pos, host.getBlockState()); client.handleUpdateTag(host.getUpdateTag()); equal(100, client.getPowerGen(), "runtime snapshot must retain currently operating source production for particles");
            var disk = host.saveWithoutMetadata(); var fresh = new WoodBurnerBlockEntity(pos, host.getBlockState()); fresh.load(disk); equal(host.getPower(), fresh.getPower(), "persistent stored energy survives separately from per-tick display"); equal(host.getBurnTime(), fresh.getBurnTime(), "persistent countdown survives source disk"); equal(host.getItems().getStackInSlot(0).getCount(), fresh.getItems().getStackInSlot(0).getCount(), "source fuel inventory survives disk"); equal(0, fresh.getPowerGen(), "fresh source disk resets per-tick generation sample"); check(!disk.contains("powerGen"), "source writeToNBT excludes instantaneous generation");
        } finally { for (int slot = 0; slot < 6; slot++) host.getItems().setStackInSlot(slot, ItemStack.EMPTY); level.removeBlock(pos, false); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "reactorFiniteFailureAndRecovery")
    public static void zirnoxStrictMeltdownWatzPostDistributionOverflowAndIcfHeatClampKeepSourceRecovery(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(243000, 150, 130000));
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) level.getChunkAt(pos.offset(x * 16, 0, z * 16));
        level.setBlock(pos, ModBlocks.REACTOR_ZIRNOX.get().defaultBlockState(), Block.UPDATE_ALL); var zircon = (ZirnoxReactorBlockEntity) level.getBlockEntity(pos);
        var seed = zircon.saveWithoutMetadata(); seed.putInt("heat", ZirnoxReactorBlockEntity.MAX_HEAT); zircon.load(seed); ZirnoxReactorBlockEntity.serverTick(level, pos, zircon.getBlockState(), zircon); check(level.getBlockEntity(pos) == zircon && !zircon.isRemoved(), "source equality at max heat does not trigger strict meltdown"); equal(ZirnoxReactorBlockEntity.MAX_HEAT, zircon.getHeat(), "source exact heat boundary neither cools nor melts");
        zircon.getItems().setStackInSlot(0, new ItemStack(Items.DIRT, 7)); seed = zircon.saveWithoutMetadata(); seed.putInt("heat", ZirnoxReactorBlockEntity.MAX_HEAT + 1); zircon.load(seed); ZirnoxReactorBlockEntity.serverTick(level, pos, zircon.getBlockState(), zircon);
        check(zircon.isRemoved() && level.getBlockEntity(pos) != zircon, "strict heat over limit replaces original reactor authority"); for (int slot = 0; slot < 28; slot++) check(zircon.getItems().getStackInSlot(slot).isEmpty(), "source meltdown clears each inventory before world replacement");
        long debris = level.getEntitiesOfClass(com.hbm.ntm.entity.projectile.ZirnoxDebrisEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(8)).size(); equal(72, debris, "source meltdown connects all72 dedicated debris spawns after explosion");
        level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL); level.setBlock(pos, ModBlocks.REACTOR_ZIRNOX.get().defaultBlockState(), Block.UPDATE_ALL); var fresh = (ZirnoxReactorBlockEntity) level.getBlockEntity(pos); check(fresh != zircon && fresh.getHeat() == 0, "replacement reactor recovers as new source state without previous damage"); level.removeBlock(pos, false);
        var watzPos = pos.east(128); level.getChunkAt(watzPos); level.setBlock(watzPos, ModBlocks.WATZ.get().defaultBlockState(), Block.UPDATE_ALL); var watz = (WatzReactorBlockEntity) level.getBlockEntity(watzPos); watz.getMudTank().setFill(watz.getMudTank().getMaxFill());
        WatzReactorBlockEntity.serverTick(level, watzPos, watz.getBlockState(), watz); check(level.getBlockEntity(watzPos) == watz && !watz.isRemoved(), "source just-full mud redistributes without overflow accident");
        level.setBlock(watzPos.above(3), ModBlocks.WATZ_PUMP.get().defaultBlockState(), Block.UPDATE_ALL); level.setBlock(watzPos.above(5), net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        var pellet = new ItemStack(ModItems.WATZ_PELLET_ITEMS.get(0).get()); com.hbm.ntm.item.WatzPelletItem.setYield(pellet, com.hbm.ntm.recipe.WatzFuelRuntime.INITIAL_YIELD); watz.getItems().setStackInSlot(0, pellet);
        WatzReactorBlockEntity.serverTick(level, watzPos, watz.getBlockState(), watz); check(watz.isRemoved() && level.getBlockState(watzPos).is(ModBlocks.MUD_BLOCK.get()), "normal source reaction overflows full shared mud after redistribution and converts core"); check(level.getBlockState(watzPos.above(3)).isAir() && level.getBlockState(watzPos.above(5)).isAir(), "source overflow removes upper3..5 including pump and powering block");
        level.setBlock(watzPos, ModBlocks.WATZ.get().defaultBlockState(), Block.UPDATE_ALL); var renewed = (WatzReactorBlockEntity) level.getBlockEntity(watzPos); check(renewed != watz && renewed.getMudTank().getFill() == 0, "new Watz segment resumes with fresh tanks after source failure"); WatzReactorBlockEntity.serverTick(level, watzPos, renewed.getBlockState(), renewed); check(!renewed.isRemoved(), "replacement safe empty segment executes normally"); level.removeBlock(watzPos, false);
        var icfPos = pos.east(256); level.getChunkAt(icfPos); level.setBlock(icfPos, ModBlocks.ICF.get().defaultBlockState(), Block.UPDATE_ALL); var icf = (ICFReactorBlockEntity) level.getBlockEntity(icfPos); var disk = icf.saveWithoutMetadata(); disk.putLong("heat", 1_000_000_000_000L); icf.load(disk); icf.receiveLaser(8_000_000_000L, 9_000_000_000L); ICFReactorBlockEntity.serverTick(level, icfPos, icf.getBlockState(), icf);
        equal(1_000_000_000_000L, icf.getHeat(), "source ICF cold laser quarter heat followed by0.999 cooling clamps at1e12 instead of inventing explosion"); equal(0, icf.getLaser(), "source laser pulse clears after production and packet"); equal(0, icf.getMaxLaser(), "source max laser pulse clears each tick"); check(!icf.isRemoved(), "ICF source high heat does not destroy machine"); var client = new ICFReactorBlockEntity(icfPos, icf.getBlockState()); var data = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer()); icf.serializeLegacyBufPacket(data); client.deserializeLegacyBufPacket(data); data.release(); equal(icf.getHeat(), client.getHeat(), "source ICF full long heat survives wire without int truncation"); level.removeBlock(icfPos, false);
        for (var entity : level.getEntitiesOfClass(com.hbm.ntm.entity.projectile.ZirnoxDebrisEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(16))) entity.discard();
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "radgenTwelveNaturalProcessing", timeoutTicks = 2000)
    public static void radgenTwelveNormalQueuesKeepExactPowerProductsSnapshotsAndProgressAcrossNaturalDisk(GameTestHelper helper) {
        var level = helper.getLevel(); var manager = level.getRecipeManager(); var saved = List.copyOf(manager.getRecipes());
        var recipes = new ArrayList<net.minecraft.world.item.crafting.Recipe<?>>(saved); var fuel = new ItemStack(ModItems.legacyItem("nuclear_waste_short").get());
        recipes.add(new com.hbm.ntm.recipe.RadGenRecipe(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID, "logic_radgen_twelve_disk"), com.hbm.ntm.recipe.HbmIngredient.of(fuel.getItem(), 1), 7, 500, new ItemStack(Items.STONE, 2), -100)); manager.replaceRecipes(recipes);
        var anchor = helper.absolutePos(new BlockPos(241000, 150, 130000)); var pos = new BlockPos((anchor.getX() & ~15) + 8, anchor.getY(), (anchor.getZ() & ~15) + 8); var chunk = new net.minecraft.world.level.ChunkPos(pos); level.setChunkForced(chunk.x, chunk.z, true); level.setBlock(pos, ModBlocks.MACHINE_RADGEN.get().defaultBlockState(), Block.UPDATE_ALL); var old = (RadGenBlockEntity) level.getBlockEntity(pos);
        for (int lane = 0; lane < 12; lane++) old.getItems().setStackInSlot(lane, fuel.copy()); int[] phase = {0};
        helper.runAfterDelay(1900, () -> { if (phase[0] != 4) { manager.replaceRecipes(saved); level.setChunkForced(chunk.x, chunk.z, false); helper.fail("radgen twelve natural phase=" + phase[0]); } });
        helper.onEachTick(() -> {
            try {
                if (phase[0] == 0) {
                    if (!level.areEntitiesLoaded(chunk.toLong()) || old.getProgress(0) < 3) return;
                    equal(84L * old.getProgress(0), old.getPower(), "twelve normal lanes generate source 12*7 HE each tick");
                    var client = new RadGenBlockEntity(pos, old.getBlockState()); client.handleUpdateTag(old.getUpdateTag());
                    var data = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer()); old.serializeLegacyBufPacket(data); client.deserializeLegacyBufPacket(data); data.release();
                    for (int lane = 0; lane < 12; lane++) { check(old.getItems().getStackInSlot(lane).isEmpty() && old.isProcessing(lane), "normal source ticker moved exactly one fuel to every active queue"); equal(old.getProgress(lane), client.getProgress(lane), "all12 source progress arrays cross snapshot and binary"); equal(500, client.getMaxProgress(lane), "all12 source duration array values cross binary"); equal(7, client.getProduction(lane), "all12 source production array values cross binary"); check(!client.isProcessing(lane), "source active item ownership is disk-only and never injected into visual client"); }
                    equal(old.getPower(), client.getPower(), "source actual12lane power crosses wire"); check(client.isOn(), "source running state reaches fresh client"); level.setChunkForced(chunk.x, chunk.z, false); phase[0] = 1;
                } else if (phase[0] == 1) {
                    if (level.getChunkSource().hasChunk(chunk.x, chunk.z) || !old.isRemoved()) return;
                    check(old.getProgress(0) > 0 && old.getProgress(0) < 500, "actual unload stopped source queues mid operation"); level.setChunkForced(chunk.x, chunk.z, true); level.getChunkAt(pos); phase[0] = 2;
                } else if (phase[0] == 2) {
                    if (!level.areEntitiesLoaded(chunk.toLong())) return; var fresh = (RadGenBlockEntity) level.getBlockEntity(pos); check(fresh != old && !fresh.isRemoved(), "disk restores fresh processing authority");
                    for (int lane = 0; lane < 12; lane++) { check(fresh.isProcessing(lane), "all12 disk-only processing stacks retained"); equal(old.getProgress(lane), fresh.getProgress(lane), "source midrecipe progress disk exact before next normal ticker"); equal(500, fresh.getMaxProgress(lane), "source saved durations retained"); equal(7, fresh.getProduction(lane), "source saved production retained"); check(fresh.getItems().getStackInSlot(lane).isEmpty() && fresh.getItems().getStackInSlot(lane + 12).isEmpty(), "fuel already owned by queues and no premature product"); }
                    equal(old.getPower(), fresh.getPower(), "saved accumulated power disk exact"); phase[0] = 3;
                } else if (phase[0] == 3) {
                    var fresh = (RadGenBlockEntity) level.getBlockEntity(pos); if (fresh.isProcessing(0)) return;
                    for (int lane = 0; lane < 12; lane++) { check(!fresh.isProcessing(lane), "all12 resumed recipes complete"); check(fresh.getItems().getStackInSlot(lane + 12).is(Items.STONE), "source resumed output identity"); equal(2, fresh.getItems().getStackInSlot(lane + 12).getCount(), "source resumed exact2 products once per lane"); equal(0, fresh.getProgress(lane), "source completion resets each progress"); }
                    equal(42_000, fresh.getPower(), "500 source ticks12 lanes7HE total preserved exactly across disk");
                    for (int slot = 0; slot < 24; slot++) fresh.getItems().setStackInSlot(slot, ItemStack.EMPTY); level.removeBlock(pos, false); level.setChunkForced(chunk.x, chunk.z, false); manager.replaceRecipes(saved); phase[0] = 4; helper.succeed();
                }
            } catch (RuntimeException | AssertionError failure) { manager.replaceRecipes(saved); level.setChunkForced(chunk.x, chunk.z, false); helper.fail(failure.getMessage()); }
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "supportFiniteControls")
    public static void wireDyesPaintToolsAndDiodeControlsReachSourceBoundariesAndActualMenuDataSlots(GameTestHelper helper) {
        var level = helper.getLevel(); var player = FakePlayerFactory.getMinecraft(level); int index = 0; player.setShiftKeyDown(false);
        for (var block : List.of(ModBlocks.RED_PYLON.get(), ModBlocks.RED_PYLON_STEEL.get(), ModBlocks.RED_PYLON_MEDIUM_WOOD.get(), ModBlocks.RED_PYLON_MEDIUM_WOOD_TRANSFORMER.get(), ModBlocks.RED_PYLON_MEDIUM_STEEL.get(), ModBlocks.RED_PYLON_MEDIUM_STEEL_TRANSFORMER.get(), ModBlocks.RED_PYLON_LARGE.get())) {
            var pos = helper.absolutePos(new BlockPos(237000 + index++ * 64, 150, 130000)); level.getChunkAt(pos); level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL); var host = (HbmLegacyWireNodeBlockEntity) level.getBlockEntity(pos);
            try {
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.RED_DYE, 3)); var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), Direction.UP, pos, false);
                check(block.use(host.getBlockState(), level, pos, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit).consumesAction(), "source actual pylon dye interaction"); equal(2, player.getMainHandItem().getCount(), "source changed color consumes one dye"); check(host.getWireConnections().color() != 0, "source dye color selected");
                block.use(host.getBlockState(), level, pos, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit); equal(2, player.getMainHandItem().getCount(), "same color consumes no further dye");
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.DIRT, 3)); block.use(host.getBlockState(), level, pos, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit); equal(3, player.getMainHandItem().getCount(), "non-dye consumes nothing");
            } finally { level.removeBlock(pos, false); }
        }
        for (var block : List.of(ModBlocks.FLUID_DUCT_PAINTABLE.get(), ModBlocks.FLUID_DUCT_PAINTABLE_BLOCK_EXHAUST.get())) {
            var pos = helper.absolutePos(new BlockPos(238000 + index++ * 64, 150, 130000)); level.getChunkAt(pos); level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL); var host = (PaintableDuctBlockEntity) level.getBlockEntity(pos); var actual = (com.hbm.ntm.block.FluidDuctPaintableBlock) block; var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), Direction.UP, pos, false);
            try {
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.STONE, 3)); check(block.use(level.getBlockState(pos), level, pos, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit).consumesAction(), "source ordinary block paints duct"); check(host.getPaintedState().is(net.minecraft.world.level.block.Blocks.STONE), "actual paint stores selected solid block"); equal(3, player.getMainHandItem().getCount(), "source paint does not consume block");
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.OAK_LOG, 3)); block.use(level.getBlockState(pos), level, pos, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit); check(host.getPaintedState().is(net.minecraft.world.level.block.Blocks.STONE), "source existing paint cannot be overwritten before screwdriver clears");
                check(actual.onToolUse(level, player, pos, Direction.UP, hit.getLocation(), com.hbm.ntm.api.block.Toolable.ToolType.SCREWDRIVER), "actual source screwdriver clears paint"); check(host.getPaintedState() == null, "actual paint removed");
                boolean before = level.getBlockState(pos).getValue(com.hbm.ntm.block.FluidDuctPaintableBlock.OVERLAY); actual.onToolUse(level, player, pos, Direction.UP, hit.getLocation(), com.hbm.ntm.api.block.Toolable.ToolType.DEFUSER); check(level.getBlockState(pos).getValue(com.hbm.ntm.block.FluidDuctPaintableBlock.OVERLAY) != before, "source defuser toggles overlay independently");
                check(!com.hbm.ntm.block.FluidDuctPaintableBlock.canPaintWith(level, pos, block, block) && !com.hbm.ntm.block.FluidDuctPaintableBlock.canPaintWith(level, pos, net.minecraft.world.level.block.Blocks.GRASS_BLOCK, block), "source paint excludes self and biome-colored grass");
            } finally { level.removeBlock(pos, false); }
        }
        var pos = helper.absolutePos(new BlockPos(239000, 150, 130000)); level.getChunkAt(pos); level.setBlock(pos, ModBlocks.CABLE_DIODE.get().defaultBlockState(), Block.UPDATE_ALL); var host = (CableDiodeBlockEntity) level.getBlockEntity(pos);
        try {
            var server = new com.hbm.ntm.menu.CableDiodeMenu(1, player.getInventory(), host); var clientHost = new CableDiodeBlockEntity(pos, host.getBlockState()); var client = new com.hbm.ntm.menu.CableDiodeMenu(1, player.getInventory(), clientHost);
            check(server.slots.isEmpty() && server.quickMoveStack(player, 0).isEmpty(), "source diode control menu creates no physical inventory");
            player.setPos(net.minecraft.world.phys.Vec3.atCenterOf(pos)); player.containerMenu = server;
            var control = new CompoundTag(); control.putLong(CableDiodeBlockEntity.CONTROL_LIMIT, 4_294_967_313L); control.putInt(CableDiodeBlockEntity.CONTROL_PRIORITY, 2); check(host.canReceiveClientControl(player, control), "actual near open diode menu accepts its controls"); host.handleClientControl(player, control);
            server.addSlotListener(new net.minecraft.world.inventory.ContainerListener() {
                @Override public void slotChanged(net.minecraft.world.inventory.AbstractContainerMenu menu, int slot, ItemStack stack) { }
                @Override public void dataChanged(net.minecraft.world.inventory.AbstractContainerMenu menu, int slot, int value) { client.setData(slot, (short) value); }
            }); server.broadcastChanges(); equal(4_294_967_313L, client.getThroughputLimit(), "server DataSlots through signed-short wire reach full long client menu"); equal(2, client.getPriorityOrdinal(), "source priority crosses actual menu slots");
            control.putLong(CableDiodeBlockEntity.CONTROL_LIMIT, Long.MAX_VALUE); control.putInt(CableDiodeBlockEntity.CONTROL_PRIORITY, -1); host.handleClientControl(player, control); server.broadcastChanges(); equal(10_000_000_000L, host.getThroughputLimit(), "source upper throughput cap"); equal(host.getThroughputLimit(), client.getThroughputLimit(), "changed long cap reaches existing client"); check(host.getConfiguredPriority() == com.hbm.ntm.energy.HbmEnergyReceiver.ConnectionPriority.NORMAL, "invalid priority safely uses source enum default");
            control.putLong(CableDiodeBlockEntity.CONTROL_LIMIT, -1); host.handleClientControl(player, control); server.broadcastChanges(); equal(0, client.getThroughputLimit(), "negative limit clamps to source zero without stale high long words");
            player.setPos(net.minecraft.world.phys.Vec3.atCenterOf(pos.east(20))); check(!host.canReceiveClientControl(player, control) && !server.stillValid(player), "far control and menu invalidity close together"); player.setPos(net.minecraft.world.phys.Vec3.atCenterOf(pos)); player.containerMenu = player.inventoryMenu; check(!host.canReceiveClientControl(player, control), "closed menu rejects diode control"); level.removeBlock(pos, false); check(!server.stillValid(player), "removed diode menu becomes invalid");
        } finally { player.containerMenu = player.inventoryMenu; player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY); player.setShiftKeyDown(false); level.removeBlock(pos, false); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "woodSourceProduction")
    public static void woodBurnerSourceRefuelAshMergesNamedMetadataAndLiquidCyclesKeepExactDebits(GameTestHelper helper) {
        var level = helper.getLevel(); var player = FakePlayerFactory.getMinecraft(level);
        var pos = helper.absolutePos(new BlockPos(236000, 150, 130000)); level.getChunkAt(pos); level.setBlock(pos, ModBlocks.MACHINE_WOOD_BURNER.get().defaultBlockState(), Block.UPDATE_ALL);
        var host = (WoodBurnerBlockEntity) level.getBlockEntity(pos);
        try {
            var ash = new ItemStack(ModItems.legacyItem("powder_ash_coal").get()); ash.getOrCreateTag().putString("source_ash", "retained"); host.getItems().setStackInSlot(1, ash.copy());
            host.getItems().setStackInSlot(0, new ItemStack(Items.COAL_BLOCK, 2));
            int burn = com.hbm.ntm.recipe.WoodBurnerRecipeRuntime.burnModule().getBurnTime(new ItemStack(Items.COAL_BLOCK)); check(burn >= 2000, "representative coal block reaches source ash threshold");
            WoodBurnerBlockEntity.serverTick(level, pos, host.getBlockState(), host);
            equal(1 + burn / 2000, host.getItems().getStackInSlot(1).getCount(), "source coal ash merge compares item and metadata without rejecting ordinary NBT");
            check(ItemStack.isSameItemSameTags(ash, host.getItems().getStackInSlot(1)), "source growing ash stack preserves existing NBT"); equal(1, host.getItems().getStackInSlot(0).getCount(), "refuel consumes exactly one solid source fuel even while off");
            equal(burn, host.getBurnTime(), "first refuel tick seeds full burn without immediate countdown"); equal(0, host.getPower(), "off refuel tick generates no power");
            host.handleLegacyButton(player, 0, WoodBurnerBlockEntity.CONTROL_TOGGLE); WoodBurnerBlockEntity.serverTick(level, pos, host.getBlockState(), host); equal(burn - 1, host.getBurnTime(), "on solid tick consumes one burn"); equal(100, host.getPower(), "solid tick generates exact source 100 HE");
            host.setPower(host.getMaxPower()); WoodBurnerBlockEntity.serverTick(level, pos, host.getBlockState(), host); equal(burn - 1, host.getBurnTime(), "full output pauses solid burning without losing fuel");
            host.setPower(0); host.handleLegacyButton(player, 0, WoodBurnerBlockEntity.CONTROL_SWITCH); host.getTank().setTankType(HbmFluids.DIESEL); host.getTank().setFill(3);
            long heat = HbmFluids.DIESEL.getTrait(com.hbm.ntm.fluid.trait.FlammableFluidTrait.class).getHeatEnergyPerBucket();
            WoodBurnerBlockEntity.serverTick(level, pos, host.getBlockState(), host); equal(1, host.getTank().getFill(), "liquid normal tick consumes exactly two mB"); equal(heat / 1000, host.getPower(), "liquid normal tick applies source integer energy formula"); equal(burn - 1, host.getBurnTime(), "liquid mode leaves paused solid countdown intact");
            host.setPower(0); WoodBurnerBlockEntity.serverTick(level, pos, host.getBlockState(), host); equal(0, host.getTank().getFill(), "liquid remainder consumes final one mB"); equal(heat / 2000, host.getPower(), "one mB remainder retains source integer fraction");
            var client = new WoodBurnerBlockEntity(pos, host.getBlockState()); client.handleUpdateTag(host.getUpdateTag()); equal(host.getPower(), client.getPower(), "snapshot retains actual generated power"); equal(host.getBurnTime(), client.getBurnTime(), "snapshot retains paused solid countdown"); check(client.isOn() && client.isLiquidBurn(), "snapshot retains both independent controls");
            var data = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer()); host.serializeLegacyBufPacket(data); client.deserializeLegacyBufPacket(data); data.release(); equal(host.getPowerGen(), client.getPowerGen(), "source binary packet carries current one mB production"); equal(host.getTank().getFill(), client.getTank().getFill(), "source binary carries actual tank result");
            host.handleLegacyButton(player, 0, WoodBurnerBlockEntity.CONTROL_TOGGLE); host.getTank().setFill(3); WoodBurnerBlockEntity.serverTick(level, pos, host.getBlockState(), host); equal(3, host.getTank().getFill(), "off liquid mode preserves stored fuel");
        } finally { for (int slot = 0; slot < 6; slot++) host.getItems().setStackInSlot(slot, ItemStack.EMPTY); host.getTank().setFill(0); level.removeBlock(pos, false); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "supportNetworkNaturalDisk", timeoutTicks = 2000)
    public static void typedCounterPaintAnchorSmokeAndWireNetworksResumeFreshDiskAuthorities(GameTestHelper helper) {
        var level = helper.getLevel();
        var blocks = List.of(ModBlocks.FLUID_DUCT_NEO.get(), ModBlocks.FLUID_COUNTER_VALVE.get(), ModBlocks.FLUID_DUCT_GAUGE.get(),
                ModBlocks.FLUID_DUCT_PAINTABLE.get(), ModBlocks.PIPE_ANCHOR.get(), ModBlocks.FLUID_DUCT_EXHAUST.get(),
                ModBlocks.FLUID_DUCT_PAINTABLE_BLOCK_EXHAUST.get(), ModBlocks.RED_CONNECTOR.get(), ModBlocks.RED_PYLON.get(),
                ModBlocks.RED_PYLON_MEDIUM_WOOD.get(), ModBlocks.RED_PYLON_LARGE.get());
        var positions = new ArrayList<BlockPos>(); var olds = new ArrayList<net.minecraft.world.level.block.entity.BlockEntity>(); int[] phases = new int[blocks.size()];
        for (int i = 0; i < blocks.size(); i++) {
            var anchor = helper.absolutePos(new BlockPos(230000 + i * 64, 150, 130000));
            var pos = new BlockPos((anchor.getX() & ~15) + 6, anchor.getY(), (anchor.getZ() & ~15) + 8); positions.add(pos);
            var chunk = new net.minecraft.world.level.ChunkPos(pos); level.setChunkForced(chunk.x, chunk.z, true);
            var block = blocks.get(i); var state = block.defaultBlockState();
            if (state.hasProperty(com.hbm.ntm.block.FluidValveBlock.OPEN)) state = state.setValue(com.hbm.ntm.block.FluidValveBlock.OPEN, true);
            level.setBlock(pos, state, Block.UPDATE_ALL); level.setBlock(pos.east(), state, Block.UPDATE_ALL);
            var host = level.getBlockEntity(pos); var buddy = level.getBlockEntity(pos.east()); olds.add(host);
            if (host instanceof FluidPipeBlockEntity pipe) { pipe.setFluidType(HbmFluids.WATER); ((FluidPipeBlockEntity) buddy).setFluidType(HbmFluids.WATER); }
            if (host instanceof PaintableDuctBlockEntity paint) paint.setPaintedState(net.minecraft.world.level.block.Blocks.OAK_LOG.defaultBlockState(), 5);
            if (host instanceof FluidCounterValveBlockEntity counter) { var data = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer()); data.writeLong(4_294_967_313L); counter.deserializeLegacyBufPacket(data); data.release(); counter.setChanged(); }
            if (host instanceof FluidPipeAnchorBlockEntity pipe) check(pipe.linkTo((FluidPipeAnchorBlockEntity) buddy) == FluidPipeAnchorBlockEntity.LinkResult.CONNECTED, "native anchor reciprocal link before unload");
            if (host instanceof HbmLegacyWireNodeBlockEntity wire) { check(wire.connectWireTo((HbmLegacyWireNodeBlockEntity) buddy) == com.hbm.ntm.energy.HbmLegacyPowerNodeShapes.WireConnectionResult.OK, "native wire reciprocal link before unload"); wire.getWireConnections().setColor(0x123456); wire.setChanged(); }
        }
        helper.runAfterDelay(1900, () -> {
            if (java.util.Arrays.stream(phases).anyMatch(value -> value != 3)) { for (var pos : positions) { var chunk = new net.minecraft.world.level.ChunkPos(pos); level.setChunkForced(chunk.x, chunk.z, false); } helper.fail("support natural disk phases=" + java.util.Arrays.toString(phases)); }
        });
        helper.onEachTick(() -> {
            try {
                for (int i = 0; i < positions.size(); i++) {
                    var pos = positions.get(i); var chunk = new net.minecraft.world.level.ChunkPos(pos); var old = olds.get(i);
                    if (phases[i] == 0) {
                        if (!level.areEntitiesLoaded(chunk.toLong())) continue;
                        check(!old.isRemoved(), "loaded source support host is live before normal unload");
                        level.setChunkForced(chunk.x, chunk.z, false); phases[i] = 1;
                    } else if (phases[i] == 1) {
                        if (level.getChunkSource().hasChunk(chunk.x, chunk.z) || !old.isRemoved()) continue;
                        level.setChunkForced(chunk.x, chunk.z, true); level.getChunkAt(pos); phases[i] = 2;
                    } else if (phases[i] == 2) {
                        if (!level.areEntitiesLoaded(chunk.toLong())) continue;
                        var fresh = level.getBlockEntity(pos); var buddy = level.getBlockEntity(pos.east()); check(fresh != old && !fresh.isRemoved(), "actual disk creates fresh support authority");
                        if (fresh instanceof FluidPipeBlockEntity pipe) check(pipe.getFluidType() == HbmFluids.WATER, "source selected type retained through disk");
                        if (fresh instanceof PaintableDuctBlockEntity paint) { check(paint.getPaintedState() != null && paint.getPaintedState().is(net.minecraft.world.level.block.Blocks.OAK_LOG), "own paint disk state restored"); equal(5, paint.getPaintedMeta(), "own paint disk metadata restored"); }
                        if (fresh instanceof FluidCounterValveBlockEntity counter) { equal(4_294_967_313L, counter.getCounter(), "actual counter disk retains full long without flow"); check(counter.isOpen(), "valve source open metadata survives chunk disk"); }
                        if (fresh instanceof FluidDuctGaugeBlockEntity gauge) { equal(0, gauge.getDeltaTick(), "fresh gauge samples reset before renewed transfer"); equal(0, gauge.getDeltaLastSecond(), "fresh gauge previous window reset"); }
                        if (fresh instanceof HbmLegacyWireNodeBlockEntity wire) {
                            check(wire.getWireConnections().contains(pos.east()) && ((HbmLegacyWireNodeBlockEntity) buddy).getWireConnections().contains(pos), "reciprocal remote wire disk endpoints retained"); equal(0x123456, wire.getWireConnections().color(), "wire source tint restored");
                            HbmLegacyWireNodeBlockEntity.serverTick(level, pos, fresh.getBlockState(), wire); HbmLegacyWireNodeBlockEntity.serverTick(level, pos.east(), buddy.getBlockState(), (HbmLegacyWireNodeBlockEntity) buddy); com.hbm.ntm.energy.HbmEnergyNodespace.tick(level);
                            var net = wire.getEnergyNode().getPowerNet(); check(net != null && net == ((HbmLegacyWireNodeBlockEntity) buddy).getEnergyNode().getPowerNet(), "source remote wire graph recovers after fresh disk");
                            var source = new com.hbm.ntm.energy.HbmEnergyStorage(7); source.setPower(7); var sink = new com.hbm.ntm.energy.HbmEnergyStorage(7); net.addProvider(source); net.addReceiver(sink); equal(7, net.update(), "fresh remote network resumes exact HE transfer"); equal(0, source.getPower(), "fresh wire exact debit"); equal(7, sink.getPower(), "fresh wire exact credit"); net.removeProvider(source); net.removeReceiver(sink);
                        } else {
                            if (fresh instanceof FluidPipeAnchorBlockEntity pipe) check(pipe.hasRemoteConnection(pos.east()) && ((FluidPipeAnchorBlockEntity) buddy).hasRemoteConnection(pos), "anchor reciprocal endpoints restored from disk");
                            ((HbmFluidNodeHost) fresh).refreshFluidNode(); ((HbmFluidNodeHost) buddy).refreshFluidNode(); HbmFluidNodespace.rebuildChanged(level);
                            var net = ((HbmFluidNodeHost) fresh).getFluidNode().getFluidNet(); check(net != null && net == ((HbmFluidNodeHost) buddy).getFluidNode().getFluidNet(), "source typed/smoke/remote fluid graph recovers after fresh disk");
                            var type = fresh instanceof FluidDuctExhaustBlockEntity || fresh instanceof FluidDuctPaintableExhaustBlockEntity ? com.hbm.ntm.fluid.HbmFluids.SMOKE : HbmFluids.WATER;
                            var supply = new HbmFluidTank(type, 7); supply.setFill(7); var receive = new HbmFluidTank(type, 7); var source = new Tanks(supply); var sink = new Tanks(receive); net.addProvider(source); net.addReceiver(sink); equal(7, net.update(), "fresh native fluid graph resumes exact transfer"); equal(0, supply.getFill(), "fresh fluid exact debit"); equal(7, receive.getFill(), "fresh fluid exact credit"); net.removeProvider(source); net.removeReceiver(sink);
                            if (fresh instanceof FluidCounterValveBlockEntity counter) { FluidCounterValveBlockEntity.serverTick(level, pos, fresh.getBlockState(), counter); equal(4_294_967_320L, counter.getCounter(), "restored source counter resumes on exact new transfer"); }
                        }
                        level.removeBlock(pos, false); level.removeBlock(pos.east(), false); level.setChunkForced(chunk.x, chunk.z, false); phases[i] = 3;
                    }
                }
                if (java.util.Arrays.stream(phases).allMatch(value -> value == 3)) helper.succeed();
            } catch (RuntimeException | AssertionError failure) { for (var pos : positions) { var chunk = new net.minecraft.world.level.ChunkPos(pos); level.setChunkForced(chunk.x, chunk.z, false); } helper.fail(failure.getMessage()); }
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "supportNetworkSettingsDiskAndPackets")
    public static void supportNetworkVariantsKeepPersistentSettingsAndNarrowClientPayloads(GameTestHelper helper) {
        var level = helper.getLevel(); int index = 0;
        var blocks = List.of(ModBlocks.FLUID_DUCT_NEO.get(), ModBlocks.FLUID_VALVE.get(), ModBlocks.FLUID_SWITCH.get(),
                ModBlocks.FLUID_COUNTER_VALVE.get(), ModBlocks.FLUID_DUCT_BOX.get(), ModBlocks.FLUID_DUCT_GAUGE.get(),
                ModBlocks.FLUID_DUCT_PAINTABLE.get(), ModBlocks.PIPE_ANCHOR.get(), ModBlocks.FLUID_DUCT_EXHAUST.get(),
                ModBlocks.FLUID_DUCT_PAINTABLE_BLOCK_EXHAUST.get(), ModBlocks.RED_CONNECTOR.get(), ModBlocks.RED_CONNECTOR_SUPER.get(),
                ModBlocks.RED_PYLON.get(), ModBlocks.RED_PYLON_STEEL.get(), ModBlocks.RED_PYLON_MEDIUM_WOOD.get(),
                ModBlocks.RED_PYLON_MEDIUM_WOOD_TRANSFORMER.get(), ModBlocks.RED_PYLON_MEDIUM_STEEL.get(),
                ModBlocks.RED_PYLON_MEDIUM_STEEL_TRANSFORMER.get(), ModBlocks.RED_PYLON_LARGE.get(), ModBlocks.CABLE_DIODE.get(), ModBlocks.MACHINE_DETECTOR.get());
        for (var block : blocks) {
            var pos = helper.absolutePos(new BlockPos(226000 + index++ * 64, 150, 130000)); level.getChunkAt(pos);
            level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL); var host = level.getBlockEntity(pos);
            var remote = pos.east(4);
            try {
                if (host instanceof FluidPipeBlockEntity pipe) pipe.setFluidType(HbmFluids.WATER);
                if (host instanceof PaintableDuctBlockEntity paint) paint.setPaintedState(net.minecraft.world.level.block.Blocks.OAK_LOG.defaultBlockState(), 5);
                if (host instanceof FluidCounterValveBlockEntity counter) {
                    var data = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer()); data.writeLong(4_294_967_313L);
                    counter.deserializeLegacyBufPacket(data); data.release();
                }
                if (host instanceof FluidPipeAnchorBlockEntity anchor) {
                    level.setBlock(remote, block.defaultBlockState(), Block.UPDATE_ALL); var other = (FluidPipeAnchorBlockEntity) level.getBlockEntity(remote);
                    other.setFluidType(HbmFluids.WATER); check(anchor.linkTo(other) == FluidPipeAnchorBlockEntity.LinkResult.CONNECTED, "actual reciprocal anchor link for persisted topology");
                }
                if (host instanceof HbmLegacyWireNodeBlockEntity wire) {
                    level.setBlock(remote, block.defaultBlockState(), Block.UPDATE_ALL); var other = (HbmLegacyWireNodeBlockEntity) level.getBlockEntity(remote);
                    check(wire.connectWireTo(other) == com.hbm.ntm.energy.HbmLegacyPowerNodeShapes.WireConnectionResult.OK, "actual reciprocal wire link before settings save");
                    wire.getWireConnections().setColor(0x123456); wire.setChanged();
                }
                if (host instanceof CableDiodeBlockEntity diode) { diode.applyConfiguration(4_294_967_313L, com.hbm.ntm.energy.HbmEnergyReceiver.ConnectionPriority.HIGH.ordinal()); diode.setPower(17); }
                if (host instanceof PowerDetectorBlockEntity detector) detector.setPower(5);
                var disk = host.saveWithoutMetadata(); var fresh = host.getType().create(pos, host.getBlockState()); fresh.load(disk);
                var client = host.getType().create(pos, host.getBlockState()); client.handleUpdateTag(host.getUpdateTag());
                var packet = host.getUpdatePacket(); if (packet instanceof net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket update) client.onDataPacket(null, update);
                for (var copy : List.of(fresh, client)) {
                    if (copy instanceof FluidPipeBlockEntity pipe) check(pipe.getFluidType() == HbmFluids.WATER, "source pipe type survives disk and actual snapshot paths: " + block);
                    if (copy instanceof PaintableDuctBlockEntity paint) { check(paint.getPaintedState() != null && paint.getPaintedState().is(net.minecraft.world.level.block.Blocks.OAK_LOG), "paint registry identity survives both payload paths"); equal(5, paint.getPaintedMeta(), "legacy paint metadata preserved"); }
                    if (copy instanceof FluidCounterValveBlockEntity counter) equal(4_294_967_313L, counter.getCounter(), "persistent and packet counter remains full long");
                    if (copy instanceof FluidPipeAnchorBlockEntity anchor) check(anchor.hasRemoteConnection(remote), "anchor remote endpoints survive both narrow payloads");
                    if (copy instanceof HbmLegacyWireNodeBlockEntity wire) { check(wire.getWireConnections().contains(remote), "source remote wire survives both payloads"); equal(0x123456, wire.getWireConnections().color(), "source wire tint survives both payloads"); }
                    if (copy instanceof CableDiodeBlockEntity diode) { equal(4_294_967_313L, diode.getThroughputLimit(), "precise long diode rate survives both payloads"); check(diode.getConfiguredPriority() == com.hbm.ntm.energy.HbmEnergyReceiver.ConnectionPriority.HIGH, "source diode priority preserved"); equal(0, diode.getPower(), "per-tick throughput is never persisted or sent as stored power"); }
                    if (copy instanceof PowerDetectorBlockEntity detector) equal(0, detector.getPower(), "source detector countdown is transient");
                }
                check(!disk.contains("node") && !disk.contains("net") && !host.getUpdateTag().contains("node"), "server-only network authority never serialized");
                if (host instanceof FluidCounterValveBlockEntity counter) {
                    check("4294967313".equals(counter.provideRORValue(com.hbm.ntm.api.redstoneoverradio.ROR.value("value"))), "source ROR counter exposes exact long");
                    com.hbm.ntm.api.redstoneoverradio.ROR.run(counter, "reset");
                    equal(0, counter.getCounter(), "source ROR reset clears persistent counter");
                    com.hbm.ntm.api.redstoneoverradio.ROR.run(counter, "setState!1");
                    check(counter.isOpen() && counter.getFluidNode() != null, "source ROR opens native node");
                    com.hbm.ntm.api.redstoneoverradio.ROR.run(counter, "setState!0");
                    check(!counter.isOpen() && counter.getFluidNode() == null, "source ROR close releases node");
                }
                if (host instanceof PaintableDuctBlockEntity paint) {
                    paint.setPaintedState(null, 0); client.handleUpdateTag(host.getUpdateTag());
                    check(((PaintableDuctBlockEntity) client).getPaintedState() == null, "paint reset snapshot clears stale client appearance");
                }
            } finally { level.removeBlock(pos, false); level.removeBlock(remote, false); }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "logicGaugeSessionReadings")
    public static void fluidGaugeLiveLongReadingsReachSnapshotsButNeverPersistAcrossFreshWorldLoad(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(225000,150,130000));level.getChunkAt(pos);level.setBlock(pos,ModBlocks.FLUID_DUCT_GAUGE.get().defaultBlockState(),Block.UPDATE_ALL);var gauge=(FluidDuctGaugeBlockEntity)level.getBlockEntity(pos);gauge.setFluidType(HbmFluids.WATER);HbmFluidNodespace.rebuildChanged(level);
        try {
            var net=gauge.getFluidNet();var supply=new HbmFluidTank(HbmFluids.WATER,7);supply.setFill(7);var receive=new HbmFluidTank(HbmFluids.WATER,7);var provider=new Tanks(supply);var receiver=new Tanks(receive);net.addProvider(provider);net.addReceiver(receiver);equal(7,net.update(),"actual network produces source gauge reading");FluidDuctGaugeBlockEntity.serverTick(level,pos,gauge.getBlockState(),gauge);equal(7,gauge.getDeltaTick(),"source tick observes live transfer tracker");net.removeProvider(provider);net.removeReceiver(receiver);
            var wire=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());wire.writeLong(4_294_967_313L);wire.writeLong(8_589_934_627L);gauge.deserialize(wire);wire.release();
            var client=new FluidDuctGaugeBlockEntity(pos,gauge.getBlockState());client.handleUpdateTag(gauge.getUpdateTag());equal(4_294_967_313L,client.getDeltaTick(),"initial snapshot preserves long per-tick display without int truncation");equal(8_589_934_627L,client.getDeltaLastSecond(),"initial snapshot preserves long previous-second display");client.onDataPacket(null,gauge.getUpdatePacket());equal(4_294_967_313L,client.getDeltaTick(),"block-update packet keeps current long reading");
            var disk=gauge.saveWithoutMetadata();var restored=new FluidDuctGaugeBlockEntity(pos,gauge.getBlockState());restored.load(disk);check(restored.getFluidType()==HbmFluids.WATER,"fresh saved pipe retains selected source fluid type");equal(0,restored.getDeltaTick(),"source gauge display is session-only after fresh world load");equal(0,restored.getDeltaLastSecond(),"source previous-second display does not survive world load");check(!disk.contains("deltaTick")&&!disk.contains("deltaSecond")&&!disk.contains("deltaLastSecond"),"source disk must not contain runtime gauge samples");
        }finally{level.removeBlock(pos,false);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fritzSourceCanisters")
    public static void fritzNormalTickLoadsOneCanisterPerSourceSlotAndStopsAtWholeBucketCapacity(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(211200,150,130000));level.getChunkAt(pos);level.setBlock(pos,ModBlocks.TURRET_FRITZ.get().defaultBlockState(),Block.UPDATE_ALL);var host=(com.hbm.ntm.turret.TurretFritzBlockEntity)level.getBlockEntity(pos);var can=new ItemStack(ModItems.AMMO_STANDARD_FLAME_DIESEL.get(),3);can.getOrCreateTag().putString("fritz_canister","preserve");
        try {
            host.getItems().setStackInSlot(1,can.copy());host.getItems().setStackInSlot(2,can.copy());com.hbm.ntm.turret.TurretBlockEntityBase.serverTick(level,pos,host.getBlockState(),host);equal(2000,host.getTank().getFill(),"source normal tick consumes one1000mB canister per occupied lane");equal(2,host.getItems().getStackInSlot(1).getCount(),"first lane decremented once");equal(2,host.getItems().getStackInSlot(2).getCount(),"second lane decremented once");check(ItemStack.isSameItemSameTags(can,host.getItems().getStackInSlot(1)),"remaining ammo NBT preserved");host.getTank().setFill(15001);com.hbm.ntm.turret.TurretBlockEntityBase.serverTick(level,pos,host.getBlockState(),host);equal(15001,host.getTank().getFill(),"source whole bucket rule does not consume into999mB free space");equal(2,host.getItems().getStackInSlot(1).getCount(),"blocked tank preserves canister");host.getTank().setFill(15000);com.hbm.ntm.turret.TurretBlockEntityBase.serverTick(level,pos,host.getBlockState(),host);equal(16000,host.getTank().getFill(),"first eligible source lane fills last whole bucket");equal(1,host.getItems().getStackInSlot(1).getCount(),"only first source lane consumed");equal(2,host.getItems().getStackInSlot(2).getCount(),"later lane blocked by full tank without debit");
        }finally{for(int slot=0;slot<11;slot++)host.getItems().setStackInSlot(slot,ItemStack.EMPTY);host.getTank().setFill(0);level.removeBlock(pos,false);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "teslaRadarResourceIo")
    public static void teslaAndBothRadarsKeepSourceConsumptionManualSlotsAndScreenHasNoResourceIo(GameTestHelper helper) {
        var level=helper.getLevel();var player=FakePlayerFactory.getMinecraft(level);int index=0;
        for(var block:List.of(ModBlocks.TESLA.get(),ModBlocks.MACHINE_RADAR.get(),ModBlocks.MACHINE_RADAR_LARGE.get())){
            var pos=helper.absolutePos(new BlockPos(220000+index++*64,200,130000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=(HbmEnergyBlockEntity)level.getBlockEntity(pos);var energy=new ArrayList<net.minecraftforge.energy.IEnergyStorage>();
            try {
                for(var face:Direction.values()){check(!host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).isPresent()&&!host.getCapability(ForgeCapabilities.FLUID_HANDLER,face).isPresent(),"source Tesla/radars have no external item or fluid IO");energy.add(host.getCapability(ForgeCapabilities.ENERGY,face).orElseThrow(AssertionError::new));}
                if(host instanceof TeslaBlockEntity tesla){check(!(host instanceof net.minecraft.world.MenuProvider),"source Tesla has no inventory GUI");tesla.setPower(9999);TeslaBlockEntity.serverTick(level,pos,host.getBlockState(),tesla);equal(4999,tesla.getPower(),"Tesla spends exactly source5000 even with empty target set");TeslaBlockEntity.serverTick(level,pos,host.getBlockState(),tesla);equal(4999,tesla.getPower(),"Tesla below source operating budget cannot spend");}
                else {var radar=(RadarBlockEntity)host;var items=radar.getItems();var menu=new com.hbm.ntm.menu.RadarMenu(1,player.getInventory(),radar);var marker=new ItemStack(Items.DIRT,7);marker.getOrCreateTag().putString("radar_io","manual");for(int slot=0;slot<10;slot++){menu.setCarried(marker.copy());menu.clicked(slot,0,ClickType.PICKUP,player);check(ItemStack.matches(marker,items.getStackInSlot(slot)),"all ten source radar GUI slots are ordinary manual slots");menu.clicked(slot,0,ClickType.PICKUP,player);check(ItemStack.matches(marker,menu.getCarried()),"radar ordinary manual retrieval exact");menu.setCarried(ItemStack.EMPTY);}
                    var linker=new ItemStack(ModItems.RADAR_LINKER.get());assertShift(player,menu,10,items,linker,8);items.setStackInSlot(8,new ItemStack(Items.STONE,64));assertShift(player,menu,10,items,linker,0);items.setStackInSlot(0,ItemStack.EMPTY);items.setStackInSlot(8,ItemStack.EMPTY);assertShift(player,menu,10,items,new ItemStack(ModItems.SAT_RELAY.get()),0);items.setStackInSlot(0,ItemStack.EMPTY);assertShift(player,menu,10,items,new ItemStack(ModItems.BATTERY_REDSTONE.get()),9);items.setStackInSlot(9,ItemStack.EMPTY);
                    player.getInventory().clearContent();player.getInventory().setItem(9,marker.copy());menu.quickMoveStack(player,10);check(ItemStack.matches(marker,player.getInventory().getItem(9)),"source radar ordinary arbitrary Shift rejects without inventing route");player.getInventory().clearContent();
                    var a=new ItemStack(ModItems.BATTERY_REDSTONE.get());var b=a.copy();var chargeable=(com.hbm.ntm.energy.HbmChargeableItem)a.getItem();chargeable.setCharge(a,7);chargeable.setCharge(b,11);items.setStackInSlot(0,a);items.setStackInSlot(9,b);long consumption=com.hbm.ntm.config.RadarConfig.consumption();radar.setPower(consumption*2);RadarBlockEntity.serverTick(level,pos,host.getBlockState(),radar);equal(consumption*2+18-(pos.getY()>=com.hbm.ntm.config.RadarConfig.radarAltitude()?consumption:0),radar.getPower(),"both source battery slots charge before current scan consumption");equal(0,chargeable.getCharge(a)+chargeable.getCharge(b),"radar spends both battery charges exactly once");for(int slot=0;slot<10;slot++)items.setStackInSlot(slot,ItemStack.EMPTY);menu.setCarried(ItemStack.EMPTY);
                }
                host.setPower(7);host.setRemoved();for(var view:energy){equal(0,view.receiveEnergy(7,true),"retired Tesla/radar FE preview rejects");equal(0,view.receiveEnergy(7,false),"retired Tesla/radar FE input rejects");}equal(7,host.getPower(),"retired Tesla/radar core energy stable");
            }finally{if(host instanceof RadarBlockEntity radar)for(int slot=0;slot<10;slot++)radar.getItems().setStackInSlot(slot,ItemStack.EMPTY);player.getInventory().clearContent();level.removeBlock(pos,false);}
        }
        var pos=helper.absolutePos(new BlockPos(220250,200,130000));level.getChunkAt(pos);level.setBlock(pos,ModBlocks.MACHINE_RADAR_SCREEN.get().defaultBlockState(),Block.UPDATE_ALL);var screen=(RadarScreenBlockEntity)level.getBlockEntity(pos);for(var face:Direction.values())check(!screen.getCapability(ForgeCapabilities.ITEM_HANDLER,face).isPresent()&&!screen.getCapability(ForgeCapabilities.FLUID_HANDLER,face).isPresent()&&!screen.getCapability(ForgeCapabilities.ENERGY,face).isPresent(),"source linked radar screen is display-only with no resource IO");check(!(screen instanceof net.minecraft.world.MenuProvider),"source radar screen has no inventory menu");level.removeBlock(pos,false);helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "thirteenTurretFourYawWorldIo", timeoutTicks = 300)
    public static void thirteenTurretFamiliesKeepActualFourYawCoreAndProxyResourceRoles(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;
        for(var block:turretBlocks())for(var facing:Direction.Plane.HORIZONTAL){
            var pos=helper.absolutePos(new BlockPos(215000+index++*64,150,130000));for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)level.getChunkAt(pos.offset(x*16,0,z*16));var state=block.defaultBlockState();if(state.hasProperty(HorizontalMachineBlock.FACING))state=state.setValue(HorizontalMachineBlock.FACING,facing);com.hbm.ntm.multiblock.LegacyMultiblockLayout layout=block instanceof com.hbm.ntm.multiblock.MultiblockCoreBlock core?core.getMultiblockLayout(state,level,pos):null;if(layout!=null)for(var offset:layout.checkOffsets())level.setBlock(pos.offset(offset),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL);level.setBlock(pos,state,Block.UPDATE_ALL);if(block instanceof com.hbm.ntm.multiblock.LegacyMultiblockPlaceable placeable)placeable.completeDirectMultiblockPlacement(level,pos,state,null,new ItemStack(block));var host=(com.hbm.ntm.turret.TurretBlockEntityBase)level.getBlockEntity(pos);if(layout!=null)check(com.hbm.ntm.multiblock.MultiblockHelper.isLayoutComplete(level,pos,layout),"turret source complete layout "+block+" "+facing+" "+com.hbm.ntm.multiblock.MultiblockHelper.findLayoutProblems(level,pos,layout));
            var targets=new ArrayList<net.minecraft.world.level.block.entity.BlockEntity>();targets.add(host);if(layout!=null)for(var offset:layout.checkOffsets())if(!offset.equals(BlockPos.ZERO)&&level.getBlockEntity(pos.offset(offset)) instanceof MultiblockDummyBlockEntity dummy&&(dummy.getProxyMode().inventory()||dummy.getProxyMode().power()||dummy.getProxyMode().fluid()))targets.add(dummy);boolean damaged=host instanceof com.hbm.ntm.turret.DamagedTurretBlockEntityBase;
            try {
                for(var target:targets)for(var face:Direction.values()){
                    boolean itemPort=target==host||((MultiblockDummyBlockEntity)target).getProxyMode().inventory();var itemCap=target.getCapability(ForgeCapabilities.ITEM_HANDLER,face);check(itemCap.isPresent()==itemPort,"actual source turret inventory proxy role");if(itemPort){var view=itemCap.orElseThrow(AssertionError::new);equal(host instanceof com.hbm.ntm.turret.TurretFritzBlockEntity?8:9,view.getSlots(),"source external ammo slot count");var marker=new ItemStack(Items.DIRT,7);host.getItems().setStackInSlot(1,ItemStack.EMPTY);check(view.insertItem(0,marker,false).isEmpty(),"live actual inventory proxy inserts ammo into core");equal(7,host.getItems().getStackInSlot(1).getCount(),"proxy ammo core authority credit");check(view.extractItem(0,1,false).isEmpty(),"actual source inventory proxy never extracts ammo");host.getItems().setStackInSlot(1,ItemStack.EMPTY);}
                    boolean energyPort=!damaged&&(target==host||((MultiblockDummyBlockEntity)target).getProxyMode().power());var fe=target.getCapability(ForgeCapabilities.ENERGY,face);check(fe.isPresent()==energyPort,"actual source turret energy proxy role");if(energyPort){var view=fe.orElseThrow(AssertionError::new);host.setPower(0);equal(7,view.receiveEnergy(7,true),"source turret FE preview");equal(0,host.getPower(),"preview preserves core");equal(7,view.receiveEnergy(7,false),"source turret actual FE credit");equal(7,host.getPower(),"proxy shares native energy authority");equal(0,view.extractEnergy(7,false),"source receiver cannot supply power");host.setPower(host.getMaxPower()-3);equal(3,view.receiveEnergy(7,false),"source full-capacity boundary through actual proxy");equal(host.getMaxPower(),host.getPower(),"core never exceeds source capacity");}
                    boolean fluidPort=host instanceof com.hbm.ntm.turret.TurretFritzBlockEntity&&face.getAxis().isHorizontal()&&(target==host||((MultiblockDummyBlockEntity)target).getProxyMode().fluid());var fluidCap=target.getCapability(ForgeCapabilities.FLUID_HANDLER,face);check(fluidCap.isPresent()==fluidPort,"only Fritz source horizontal fluid proxies exist");if(fluidPort){var fritz=(com.hbm.ntm.turret.TurretFritzBlockEntity)host;var view=fluidCap.orElseThrow(AssertionError::new);fritz.getTank().setFill(0);equal(7,view.fill(HbmFluidForgeMappings.toForge(HbmFluids.DIESEL,7),FluidAction.EXECUTE),"actual Fritz fluid proxy credits core");equal(0,view.fill(HbmFluidForgeMappings.toForge(HbmFluids.WATER,7),FluidAction.EXECUTE),"actual Fritz fluid proxy rejects unselected type");check(view.drain(7,FluidAction.EXECUTE).isEmpty(),"Fritz source tank never outputs");fritz.getTank().setFill(0);}
                }
            }finally{for(int slot=0;slot<11;slot++)host.getItems().setStackInSlot(slot,ItemStack.EMPTY);if(host instanceof com.hbm.ntm.turret.TurretFritzBlockEntity fritz)fritz.getTank().setFill(0);level.removeBlock(pos,false);if(layout!=null)for(var offset:layout.checkOffsets())level.removeBlock(pos.offset(offset),false);}
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fritzSourceStandardIntake")
    public static void fritzStandardFluidRateAndNativeHorizontalGateStayIndependentOfDemand(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(211000,150,130000));level.getChunkAt(pos);level.setBlock(pos,ModBlocks.TURRET_FRITZ.get().defaultBlockState(),Block.UPDATE_ALL);var host=(com.hbm.ntm.turret.TurretFritzBlockEntity)level.getBlockEntity(pos);var failures=new ArrayList<String>();
        try {
            for(int fill:new int[]{0,15995,16000}){host.getTank().setFill(fill);for(int pressure=0;pressure<6;pressure++)if(host.getReceiverSpeed(HbmFluids.DIESEL,pressure)!=1_000_000_000L)failures.add("standard-rate fill="+fill+" p="+pressure);equal(16000-fill,host.getDemand(HbmFluids.DIESEL,0),"source demand separately tracks exact remaining fluid capacity");equal(0,host.getDemand(HbmFluids.DIESEL,1),"wrong pressure rejected by demand");equal(0,host.getDemand(HbmFluids.WATER,0),"wrong type rejected by demand");}
            for(var face:Direction.values()){boolean expected=face.getAxis().isHorizontal();if(HbmFluidUtil.inspectEndpoint(level,pos,face,HbmFluids.DIESEL).connectable()!=expected)failures.add("source-native-face "+face);host.getTank().setFill(15995);var tank=new HbmFluidTank(HbmFluids.DIESEL,7);tank.setFill(7);var source=new Tanks(tank);var report=HbmFluidUtil.tryProvideToPortsReport(level,pos,List.of(HbmFluidUtil.FluidPort.of(0,0,0,face.getOpposite())),HbmFluids.DIESEL,0,source);if(report.transferredMb()!=(expected?5:0))failures.add("native-direct-face "+face);equal(7-report.transferredMb(),tank.getFill(),"actual native source debit matches transfer report");}
        }finally{host.getTank().setFill(0);level.removeBlock(pos,false);}check(failures.isEmpty(),"Fritz source standard rate/native gates: "+failures);helper.succeed();
    }

    private static List<net.minecraft.world.level.block.Block> turretBlocks(){return List.of(ModBlocks.TURRET_CHEKHOV.get(),ModBlocks.TURRET_FRIENDLY.get(),ModBlocks.TURRET_JEREMY.get(),ModBlocks.TURRET_RICHARD.get(),ModBlocks.TURRET_TAUON.get(),ModBlocks.TURRET_HOWARD.get(),ModBlocks.TURRET_SENTRY.get(),ModBlocks.TURRET_HOWARD_DAMAGED.get(),ModBlocks.TURRET_SENTRY_DAMAGED.get(),ModBlocks.TURRET_MAXWELL.get(),ModBlocks.TURRET_ARTY.get(),ModBlocks.TURRET_HIMARS.get(),ModBlocks.TURRET_FRITZ.get());}

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "thirteenTurretRetiredResources")
    public static void thirteenTurretsKeepLiveAmmoFacesButRejectRetiredItemPowerAndFritzFluidViews(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;var failures=new ArrayList<String>();
        for(var block:turretBlocks()){
            var pos=helper.absolutePos(new BlockPos(210000+index++*64,150,130000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=(com.hbm.ntm.turret.TurretBlockEntityBase)level.getBlockEntity(pos);var items=host.getItems();var marker=new ItemStack(Items.DIRT,7);marker.getOrCreateTag().putString("turret_io","exact");var views=new ArrayList<net.minecraftforge.items.IItemHandler>();var energy=new ArrayList<net.minecraftforge.energy.IEnergyStorage>();
            for(var face:Direction.values()){
                var view=host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).orElseThrow(AssertionError::new);views.add(view);items.setStackInSlot(1,ItemStack.EMPTY);check(view.isItemValid(0,marker)&&view.insertItem(0,marker.copy(),false).isEmpty(),"source turret six ammo faces accept ordinary stack");check(ItemStack.matches(marker,items.getStackInSlot(1)),"source ammo actual credit exact NBT");check(view.extractItem(0,7,false).isEmpty(),"source turret external ammo is insert-only");host.getCapability(ForgeCapabilities.ENERGY,face).ifPresent(energy::add);
            }
            boolean damaged=host instanceof com.hbm.ntm.turret.DamagedTurretBlockEntityBase;check(energy.isEmpty()==damaged,"damaged source turrets retain no-energy policy");if(!energy.isEmpty()){host.setPower(0);equal(7,energy.get(0).receiveEnergy(7,false),"live turret FE credits native receiver");}
            var fluids=new ArrayList<net.minecraftforge.fluids.capability.IFluidHandler>();if(host instanceof com.hbm.ntm.turret.TurretFritzBlockEntity fritz){for(var face:Direction.Plane.HORIZONTAL){var view=fritz.getCapability(ForgeCapabilities.FLUID_HANDLER,face).orElseThrow(AssertionError::new);fluids.add(view);equal(7,view.fill(HbmFluidForgeMappings.toForge(HbmFluids.DIESEL,7),FluidAction.EXECUTE),"live Fritz source typed liquid intake");check(view.drain(7,FluidAction.EXECUTE).isEmpty(),"Fritz fuel is input-only");}}
            var before=items.serializeNBT().copy();long powerBefore=host.getPower();int fluidBefore=host instanceof com.hbm.ntm.turret.TurretFritzBlockEntity fritz?fritz.getTank().getFill():0;host.setRemoved();boolean bad=false;
            for(var view:views)for(int slot=0;slot<view.getSlots();slot++){bad|=view.isItemValid(slot,marker);bad|=!ItemStack.matches(marker,view.insertItem(slot,marker.copy(),true));bad|=!ItemStack.matches(marker,view.insertItem(slot,marker.copy(),false));}
            for(var view:energy){bad|=view.receiveEnergy(7,true)!=0;bad|=view.receiveEnergy(7,false)!=0;}
            for(var view:fluids){bad|=view.fill(HbmFluidForgeMappings.toForge(HbmFluids.DIESEL,7),FluidAction.SIMULATE)!=0;bad|=view.fill(HbmFluidForgeMappings.toForge(HbmFluids.DIESEL,7),FluidAction.EXECUTE)!=0;}
            bad|=!before.equals(items.serializeNBT())||powerBefore!=host.getPower();if(host instanceof com.hbm.ntm.turret.TurretFritzBlockEntity fritz)bad|=fluidBefore!=fritz.getTank().getFill();if(bad)failures.add(block.toString());for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);if(host instanceof com.hbm.ntm.turret.TurretFritzBlockEntity fritz)fritz.getTank().setFill(0);level.removeBlock(pos,false);
        }
        check(failures.isEmpty(),"retired turret external authorities unchanged: "+failures);helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "powerDetectorSixRealInputs")
    public static void powerDetectorSixRealNetworksKeepFiveHeCapacityDecaySignalAndRemovedSubscriber(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(205000,150,130000));for(var face:Direction.values())level.getChunkAt(pos.relative(face));level.setBlock(pos,ModBlocks.MACHINE_DETECTOR.get().defaultBlockState(),Block.UPDATE_ALL);var host=(PowerDetectorBlockEntity)level.getBlockEntity(pos);var nets=new ArrayList<com.hbm.ntm.energy.HbmPowerNet>();
        try {
            for(var face:Direction.values())level.setBlock(pos.relative(face),ModBlocks.RED_CABLE.get().defaultBlockState(),Block.UPDATE_ALL);com.hbm.ntm.energy.HbmEnergyNodespace.tick(level);PowerDetectorBlockEntity.serverTick(level,pos,host.getBlockState(),host);
            check(host.getPriority()==com.hbm.ntm.energy.HbmEnergyReceiver.ConnectionPriority.HIGH,"source detector is HIGH receiver");equal(5,host.getMaxPower(),"source detector capacity five HE");
            for(var face:Direction.values()){
                check(host.canConnectEnergy(face),"source detector receives all six physical faces");check(!host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).isPresent()&&!host.getCapability(ForgeCapabilities.FLUID_HANDLER,face).isPresent(),"source detector has no item or fluid slot");host.setPower(0);var net=com.hbm.ntm.energy.HbmEnergyNodespace.getNode(level,pos.relative(face)).getPowerNet();nets.add(net);var source=new com.hbm.ntm.energy.HbmEnergyStorage(7);source.setPower(7);net.addProvider(source);equal(5,net.update(),"each real adjacent network respects source remaining five HE capacity");equal(2,source.getPower(),"source debit exact");equal(5,host.getPower(),"native detector credited once");net.removeProvider(source);
            }
            for(int tick=0;tick<5;tick++){PowerDetectorBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(4-tick,host.getPower(),"source detector spends one HE per active tick");for(var face:Direction.values())equal(15,host.getBlockState().getSignal(level,pos,face),"active detector outputs redstone15 on every face");}PowerDetectorBlockEntity.serverTick(level,pos,host.getBlockState(),host);for(var face:Direction.values())equal(0,host.getBlockState().getSignal(level,pos,face),"following empty tick clears source signal");
            host.setRemoved();for(var net:nets){var source=new com.hbm.ntm.energy.HbmEnergyStorage(7);source.setPower(7);net.addProvider(source);equal(0,net.update(),"removed detector pruned from cached real networks");equal(7,source.getPower(),"removed receiver cannot consume source HE");net.removeProvider(source);}equal(0,host.getPower(),"retired receiver authority unchanged");
        }finally{for(var face:Direction.values())level.removeBlock(pos.relative(face),false);level.removeBlock(pos,false);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "nineWireFamiliesSourceIo", timeoutTicks = 300)
    public static void nineWireVariantsKeepSourceConnectorFacesRemoteTypeLengthAndExactNetworkDebit(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;var gateFailures=new ArrayList<String>();
        for(var block:List.of(ModBlocks.RED_CONNECTOR.get(),ModBlocks.RED_CONNECTOR_SUPER.get(),ModBlocks.RED_PYLON.get(),ModBlocks.RED_PYLON_STEEL.get(),ModBlocks.RED_PYLON_MEDIUM_WOOD.get(),ModBlocks.RED_PYLON_MEDIUM_WOOD_TRANSFORMER.get(),ModBlocks.RED_PYLON_MEDIUM_STEEL.get(),ModBlocks.RED_PYLON_MEDIUM_STEEL_TRANSFORMER.get(),ModBlocks.RED_PYLON_LARGE.get())){
            var pos=helper.absolutePos(new BlockPos(200000+index++*256,150,130000));level.getChunkAt(pos);var state=block.defaultBlockState();var facing=Direction.NORTH;if(state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING))state=state.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING,facing);else if(state.hasProperty(HorizontalMachineBlock.FACING))state=state.setValue(HorizontalMachineBlock.FACING,facing);level.setBlock(pos,state,Block.UPDATE_ALL);var host=(HbmLegacyWireNodeBlockEntity)level.getBlockEntity(pos);boolean connector=host instanceof ConnectorBlockEntity,small=host instanceof SmallPylonBlockEntity,medium=host instanceof MediumPylonBlockEntity;boolean transformer=block==ModBlocks.RED_PYLON_MEDIUM_WOOD_TRANSFORMER.get()||block==ModBlocks.RED_PYLON_MEDIUM_STEEL_TRANSFORMER.get();double max=connector?(block==ModBlocks.RED_CONNECTOR_SUPER.get()?100:10):small?25:medium?45:100;equal((long)max,(long)host.getMaxWireLength(),"source wire length by family");
            var buddyPos=pos.east(connector?6:16);var farPos=pos.south((int)max+1);level.getChunkAt(buddyPos);level.getChunkAt(farPos);level.setBlock(buddyPos,state,Block.UPDATE_ALL);level.setBlock(farPos,state,Block.UPDATE_ALL);var buddy=(HbmLegacyWireNodeBlockEntity)level.getBlockEntity(buddyPos);var far=(HbmLegacyWireNodeBlockEntity)level.getBlockEntity(farPos);
            try {
                for(var face:Direction.values()){boolean expected=connector?face==facing.getOpposite():small?face!=Direction.DOWN:medium?transformer&&face==facing.getOpposite():true;if(host.canConnectEnergy(face)!=expected)gateFailures.add(block+" "+face);check(!host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).isPresent()&&!host.getCapability(ForgeCapabilities.FLUID_HANDLER,face).isPresent()&&!host.getCapability(ForgeCapabilities.ENERGY,face).isPresent(),"source wire node has no inventory/fluid/FE storage facade");}
                check(host.connectWireTo(buddy)==com.hbm.ntm.energy.HbmLegacyPowerNodeShapes.WireConnectionResult.OK,"source same-family wire accepts matching remote");check(host.canConnectWireTo(far)==com.hbm.ntm.energy.HbmLegacyPowerNodeShapes.WireConnectionResult.TOO_FAR,"source physical mount distance bounds remote wire");com.hbm.ntm.energy.HbmEnergyNodespace.tick(level);var net=host.getEnergyNode().getPowerNet();check(net!=null&&net==buddy.getEnergyNode().getPowerNet(),"reciprocal wire endpoints form actual shared native network");
                var supply=new com.hbm.ntm.energy.HbmEnergyStorage(7);supply.setPower(7);var receive=new com.hbm.ntm.energy.HbmEnergyStorage(7);net.addProvider(supply);net.addReceiver(receive);equal(7,net.update(),"real remote wire network transfers exact HE");equal(0,supply.getPower(),"wire source debited once");equal(7,receive.getPower(),"wire receiver credited once");net.removeProvider(supply);net.removeReceiver(receive);level.removeBlock(pos,false);com.hbm.ntm.energy.HbmEnergyNodespace.tick(level);check(!buddy.getWireConnections().contains(pos),"actual wire-host removal clears reciprocal partner");check(com.hbm.ntm.energy.HbmEnergyNodespace.getNode(level,pos)==null,"actual removal destroys source wire node");
            }finally{level.removeBlock(pos,false);level.removeBlock(buddyPos,false);level.removeBlock(farPos,false);}
        }
        check(gateFailures.isEmpty(),"source connector face contracts: "+gateFailures);helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "diodeDirectSourceBudget")
    public static void diodeDirectReceiverKeepsSourcePulseLimitWithoutCountingNetworkThroughput(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;var failures=new ArrayList<String>();
        for(var facing:Direction.values()){
            var pos=helper.absolutePos(new BlockPos(99000+index++*64,200,110000));level.getChunkAt(pos);level.setBlock(pos,ModBlocks.CABLE_DIODE.get().defaultBlockState().setValue(com.hbm.ntm.block.CableDiodeBlock.FACING,facing),Block.UPDATE_ALL);var host=(CableDiodeBlockEntity)level.getBlockEntity(pos);host.applyConfiguration(7,2);var target=pos.relative(facing.getOpposite());level.getChunkAt(target);level.setBlock(target,ModBlocks.MACHINE_DETECTOR.get().defaultBlockState(),Block.UPDATE_ALL);var receiver=(PowerDetectorBlockEntity)level.getBlockEntity(target);boolean mismatch=false;
            try {
                for(int pulse=0;pulse<10;pulse++){receiver.setPower(0);mismatch|=host.transferPower(5)!=0||receiver.getPower()!=5||host.getPower()!=0;}
                receiver.setPower(0);mismatch|=host.transferPower(5)!=5||receiver.getPower()!=0;
                CableDiodeBlockEntity.serverTick(level,pos,host.getBlockState(),host);receiver.setPower(0);mismatch|=host.transferPower(5)!=0||receiver.getPower()!=5||host.getPower()!=0;
                if(mismatch)failures.add(facing.getName());
                var player=FakePlayerFactory.getMinecraft(level);var menu=new com.hbm.ntm.menu.CableDiodeMenu(1,player.getInventory(),host);check(menu.slots.isEmpty()&&menu.quickMoveStack(player,0).isEmpty(),"source diode configuration UI has no inventory or Shift route");host.applyConfiguration(-1,-1);equal(0,host.getThroughputLimit(),"source minimum configured throughput");host.applyConfiguration(Long.MAX_VALUE,999);equal(10_000_000_000L,host.getThroughputLimit(),"source maximum configured throughput");check(host.getConfiguredPriority()==com.hbm.ntm.energy.HbmEnergyReceiver.ConnectionPriority.NORMAL,"invalid priority retains existing NORMAL fallback");
            }finally{level.removeBlock(target,false);level.removeBlock(pos,false);}
        }
        check(failures.isEmpty(),"source direct receiver does not consume cable-network budget; ten pulses then reject: "+failures);helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "watzMenuFilters")
    public static void watzLockedSlotsFollowSavedTypesOnBothSidesOfMenu(GameTestHelper helper) {
        var player = FakePlayerFactory.getMinecraft(helper.getLevel());
        var state = ModBlocks.WATZ.get().defaultBlockState();
        var host = new WatzReactorBlockEntity(BlockPos.ZERO, state);
        var lock = new CompoundTag();
        lock.putBoolean("lock", true);
        for (int i = 0; i < 12; i++) {
            var stack = new ItemStack(ModItems.WATZ_PELLET_ITEMS.get(i).get());
            com.hbm.ntm.item.WatzPelletItem.setYield(stack, 5000 + i);
            host.getItems().setStackInSlot(i, stack);
        }
        host.getItems().setStackInSlot(23, new ItemStack(ModItems.WATZ_PELLET_DEPLETED_ITEMS.get(0).get()));
        host.receiveControl(player, lock);
        for (int i = 0; i < 24; i++) host.getItems().setStackInSlot(i, ItemStack.EMPTY);
        var loaded = new WatzReactorBlockEntity(BlockPos.ZERO, state);
        loaded.load(host.saveWithoutMetadata());
        equal(7, loaded.createLockData().getCount(), "one flag and six signed 16-bit words for 24 pellet filters");
        var client = new WatzReactorBlockEntity(BlockPos.ZERO, state);
        client.handleUpdateTag(loaded.getUpdateTag());
        var serverMenu = new WatzReactorMenu(1, new net.minecraft.world.entity.player.Inventory(player), loaded);
        var clientMenu = new WatzReactorMenu(1, new net.minecraft.world.entity.player.Inventory(player), client);
        bridgeActualMenuWords(serverMenu, clientMenu);
        for (int slot = 0; slot < 24; slot++) {
            for (int type = 0; type < 12; type++) {
                var fresh = new ItemStack(ModItems.WATZ_PELLET_ITEMS.get(type).get());
                check(serverMenu.getSlot(slot).mayPlace(fresh) == (slot == type), "saved Watz lock " + slot);
                check(clientMenu.getSlot(slot).mayPlace(fresh) == (slot == type), "client Watz lock " + slot);
            }
        }
        var last = new ItemStack(ModItems.WATZ_PELLET_ITEMS.get(11).get());
        loaded.receiveControl(player, lock);
        serverMenu.broadcastChanges();
        check(!clientMenu.isLocked() && clientMenu.getSlot(23).mayPlace(last), "unlock reopens empty slots");
        loaded.getItems().setStackInSlot(23, last);
        loaded.receiveControl(player, lock);
        loaded.getItems().setStackInSlot(23, ItemStack.EMPTY);
        serverMenu.broadcastChanges();
        check(clientMenu.isLocked() && clientMenu.getSlot(23).mayPlace(last)
                && !clientMenu.getSlot(0).mayPlace(last), "relock uses new snapshot including final slot");
        for (var menu : List.of(serverMenu, clientMenu)) {
            var playerSlot = menu.getSlot(24);
            playerSlot.set(new ItemStack(ModItems.WATZ_PELLET_ITEMS.get(0).get()));
            check(menu.quickMoveStack(player, 24).isEmpty() && playerSlot.hasItem(),
                    "shift-click leaves a mismatched pellet in the inventory");
            var pair = last.copyWithCount(2);
            com.hbm.ntm.item.WatzPelletItem.setYield(pair, 4321);
            playerSlot.set(pair);
            check(!menu.quickMoveStack(player, 24).isEmpty(), "shift-click finds final matching slot");
            equal(1, playerSlot.getItem().getCount(), "only one pellet moves");
            check(menu.getSlot(23).getItem().is(last.getItem())
                    && com.hbm.ntm.item.WatzPelletItem.getYield(menu.getSlot(23).getItem()) == 4321,
                    "shift-click preserves fuel type and yield");
            check(menu.quickMoveStack(player, 24).isEmpty(), "no spillover into locked empty cells");
            check(!menu.quickMoveStack(player, 23).isEmpty() && !menu.getSlot(23).hasItem(),
                    "player can take a locked pellet back");
            check(menu.getSlot(23).mayPlace(last), "taking fuel never mutates the saved lock");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "watzDisplay")
    public static void watzSharedDisplayPrecedesCoolingAndLocalDiskRedistribution(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        var base = helper.absolutePos(new BlockPos(98400, 160, 110000));
        var state = ModBlocks.WATZ.get().defaultBlockState();
        level.setBlock(base, state, Block.UPDATE_ALL);
        level.setBlock(base.above(3), state, Block.UPDATE_ALL);
        var bottom = (WatzReactorBlockEntity) level.getBlockEntity(base);
        var top = (WatzReactorBlockEntity) level.getBlockEntity(base.above(3));
        try {
            var seed = top.saveWithoutMetadata();
            seed.putInt("heat", 123456);
            top.load(seed);
            bottom.getMudTank().setFill(42000);
            top.getMudTank().setFill(31000);
            bottom.getHotCoolantTank().setFill(38500);
            top.getHotCoolantTank().setFill(53500);
            WatzReactorBlockEntity.serverTick(level, top.getBlockPos(), state, top);
            equal((int) (123456 * 0.99D), top.getHeat(), "passive cooling affects stored heat");
            equal(top.getHeat(), top.saveWithoutMetadata().getInt("heat"), "disk stores cooled heat");
            for (var segment : List.of(top, bottom)) {
                var saved = segment.saveWithoutMetadata();
                equal(segment == top ? 9000 : 64000, saved.getInt("t2"), "disk stores only local mud");
                equal(segment == top ? 28000 : 64000, saved.getInt("t1"), "disk stores only local hot coolant");
                var client = new WatzReactorBlockEntity(segment.getBlockPos(), state);
                client.handleUpdateTag(segment.getUpdateTag());
                equal(73000, client.getMudDisplayTank().getFill(), "late watcher sees shared mud");
                equal(92000, client.getHotCoolantDisplayTank().getFill(), "late watcher sees shared hot coolant");
                equal(128000, client.getCoolantDisplayTank().getMaxFill(), "late watcher sees shared capacity");
                var update = segment.getUpdatePacket();
                check(update.getTag() != null && !update.getTag().contains("shared0")
                                && !update.getTag().contains("shared1") && !update.getTag().contains("shared2"),
                        "frequent local updates do not duplicate the column snapshot");
                client.getMudTank().setFill(0);
                client.onDataPacket(null, update);
                equal(segment.getMudTank().getFill(), client.getMudTank().getFill(), "ordinary packet refreshes local tank");
                equal(73000, client.getMudDisplayTank().getFill(), "local update preserves the shared display");
                var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
                try {
                    segment.serializeLegacyBufPacket(buffer);
                    equal(58, buffer.readableBytes(), "legacy display payload stays fixed with three shared tanks");
                    client.deserializeLegacyBufPacket(buffer);
                    equal(0, buffer.readableBytes(), "Watz original packet fully consumed");
                } finally {
                    buffer.release();
                }
                equal(segment == top ? 123456 : 0, client.getHeat(), "binary captures heat before 1 percent decay");
                var serverMenu = new WatzReactorMenu(1, player.getInventory(), segment);
                var clientMenu = new WatzReactorMenu(1, player.getInventory(), client);
                bridgeActualMenuWords(serverMenu, clientMenu);
                equal(client.getHeat(), clientMenu.getHeat(), "same display heat in binary and menu");
                equal(73000, clientMenu.getMudTank().fill(), "menu carries shared fill above 65535");
                equal(128000, clientMenu.getMudTank().capacity(), "menu carries shared capacity above 65535");
            }
            level.removeBlock(base.above(3), false);
            WatzReactorBlockEntity.serverTick(level, base, state, bottom);
            equal(64000, bottom.getMudDisplayTank().getMaxFill(), "split restores local display capacity");
            equal(64000, bottom.getMudDisplayTank().getFill(), "split never duplicates upper fluid");
        } finally {
            level.removeBlock(base.above(3), false);
            level.removeBlock(base, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "watzPumpCycle")
    public static void watzReloadAndPumpCyclePersistOnlyChangedSegmentsBelowZero(GameTestHelper helper) {
        var level = helper.getLevel();
        var base = new BlockPos(98600, -32, 110000);
        var state = ModBlocks.WATZ.get().defaultBlockState();
        var positions = List.of(base, base.above(3), base.above(6));
        var pump = base.above(9);
        var power = base.above(11);
        var chunk = level.getChunkAt(base);
        for (var pos : positions) level.setBlock(pos, state, Block.UPDATE_ALL);
        var bottom = (WatzReactorBlockEntity) level.getBlockEntity(base);
        var top = (WatzReactorBlockEntity) level.getBlockEntity(base.above(6));
        try {
            var saved = bottom.saveWithoutMetadata();
            saved.putDouble("lastFluxB", 120.5D);
            saved.putDouble("lastFluxR", 10.25D);
            bottom.load(saved);
            chunk.setUnsaved(false);
            WatzReactorBlockEntity.serverTick(level, top.getBlockPos(), state, top);
            check(bottom.getFluxDisplay() == 0 && chunk.isUnsaved(), "restart without pump persists cleared flux");
            chunk.setUnsaved(false);
            WatzReactorBlockEntity.serverTick(level, top.getBlockPos(), state, top);
            check(!chunk.isUnsaved(), "stable stopped stack stays clean");
            var fuel = new ItemStack(ModItems.WATZ_PELLET_ITEMS.get(0).get());
            com.hbm.ntm.item.WatzPelletItem.setYield(fuel, 500000);
            bottom.getItems().setStackInSlot(0, fuel);
            level.setBlock(power, net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            WatzReactorBlockEntity.serverTick(level, top.getBlockPos(), state, top);
            check(!bottom.isOn() && bottom.getHeat() == 0, "power alone cannot start a column");
            level.removeBlock(power, false);
            var pumpBlock = (com.hbm.ntm.block.WatzPumpBlock) ModBlocks.WATZ_PUMP.get();
            var pumpState = pumpBlock.defaultBlockState();
            // The negative-height fixture starts underground. Leave space for the pump's upper cell.
            level.removeBlock(pump.above(), false);
            level.setBlock(pump, pumpState, Block.UPDATE_ALL);
            pumpBlock.completeDirectMultiblockPlacement(level, pump, pumpState, null, new ItemStack(pumpBlock));
            check(MultiblockHelper.isCoreLayoutComplete(level, pump),
                    "two-block Watz pump is complete " + MultiblockHelper.findCoreLayoutProblems(level, pump));
            var lever = Blocks.LEVER.defaultBlockState().setValue(net.minecraft.world.level.block.LeverBlock.FACE,
                    net.minecraft.world.level.block.state.properties.AttachFace.FLOOR);
            check(lever.canSurvive(level, power), "floor lever can sit on pump's top dummy");
            level.setBlock(power, lever, Block.UPDATE_ALL);
            WatzReactorBlockEntity.serverTick(level, top.getBlockPos(), state, top);
            check(!bottom.isOn() && bottom.getHeat() == 0, "unpowered pump leaves fuel idle");
            var player = FakePlayerFactory.getMinecraft(level);
            var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(power),
                    Direction.UP, power, false);
            lever.use(level, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
            chunk.setUnsaved(false);
            WatzReactorBlockEntity.serverTick(level, top.getBlockPos(), state, top);
            check(bottom.getHeat() > 0 && chunk.isUnsaved(), "running bottom burns and persists fuel");
            for (var pos : positions) {
                var segment = (WatzReactorBlockEntity) level.getBlockEntity(pos);
                check(segment.isOn(), "one top pump enables every segment");
                equal(192000, segment.getCoolantDisplayTank().getMaxFill(), "three linked segments below zero");
            }
            double remaining = com.hbm.ntm.item.WatzPelletItem.getYield(fuel);
            int heat = bottom.getHeat();
            level.getBlockState(power).use(level, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
            chunk.setUnsaved(false);
            WatzReactorBlockEntity.serverTick(level, top.getBlockPos(), state, top);
            check(!bottom.isOn() && bottom.getFluxDisplay() == 0 && chunk.isUnsaved(), "signal loss stops the column");
            check(remaining == com.hbm.ntm.item.WatzPelletItem.getYield(fuel), "no fuel burn while stopped");
            equal((int) (heat * 0.99D), bottom.getHeat(), "stopped bottom still cools");
        } finally {
            level.removeBlock(power, false);
            level.removeBlock(pump, false);
            for (var pos : positions) level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "watzDirectPorts")
    public static void watzBottomDirectReceiversGetOnlyTheirOwnFluidOnce(GameTestHelper helper) {
        var level = helper.getLevel();
        var base = helper.absolutePos(new BlockPos(98500, 160, 110000));
        var state = ModBlocks.WATZ.get().defaultBlockState();
        var hotPos = base.below();
        var mudPos = hotPos.east(2);
        var pipePos = hotPos.west(2);
        level.setBlock(pipePos, ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState(), Block.UPDATE_ALL);
        var pipe = (FluidPipeBlockEntity) level.getBlockEntity(pipePos);
        pipe.setFluidType(HbmFluids.WATZ);
        pipe.refreshFluidNode();
        for (var pos : List.of(hotPos, mudPos)) {
            check(com.hbm.ntm.network.LoadedTileAccessCache.getBlockEntity(level, pos) == null,
                    "empty port is observed before the barrel is placed");
            level.setBlock(pos, ModBlocks.BARREL_STEEL.get().defaultBlockState(), Block.UPDATE_ALL);
            var barrel = (FluidBarrelBlockEntity) level.getBlockEntity(pos);
            barrel.setIdentifiedType(pos.equals(hotPos) ? HbmFluids.COOLANT_HOT : HbmFluids.WATZ);
            barrel.setMode(FluidTankBlockEntity.MODE_INPUT);
        }
        level.setBlock(base, state, Block.UPDATE_ALL);
        level.setBlock(base.above(3), state, Block.UPDATE_ALL);
        var bottom = (WatzReactorBlockEntity) level.getBlockEntity(base);
        var top = (WatzReactorBlockEntity) level.getBlockEntity(base.above(3));
        try {
            top.getHotCoolantTank().setFill(40);
            top.getMudTank().setFill(21);
            WatzReactorBlockEntity.serverTick(level, base, state, bottom);
            WatzReactorBlockEntity.serverTick(level, top.getBlockPos(), state, top);
            WatzReactorBlockEntity.serverTick(level, base, state, bottom);
            equal(40, ((FluidBarrelBlockEntity) level.getBlockEntity(hotPos)).getTank().getFill(), "center hot output");
            equal(21, ((FluidBarrelBlockEntity) level.getBlockEntity(mudPos)).getTank().getFill(), "offset mud output");
            equal(0, HbmFluidNodespace.getNetworkProviderCount(level, pipePos, HbmFluids.WATZ),
                    "directly emptied bottom has no leftover provider on a different port");
            for (var segment : List.of(bottom, top)) {
                equal(0, segment.getHotCoolantTank().getFill() + segment.getMudTank().getFill(), "no mirrored fluid");
                equal(21, segment.getMudDisplayTank().getFill(), "display snapshot precedes direct transfer");
            }
        } finally {
            for (var pos : List.of(base.above(3), base, hotPos, mudPos, pipePos)) level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "watzStackPorts")
    public static void watzStackTracksOnlyActiveEndPortsAndRetiresEmptyOutputs(GameTestHelper helper) {
        var level = helper.getLevel();
        var base = helper.absolutePos(new BlockPos(98200, 180, 110000));
        var pipePos = base.below();
        var state = ModBlocks.WATZ.get().defaultBlockState();
        level.getChunkAt(base);
        level.setBlock(pipePos, ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState(), Block.UPDATE_ALL);
        var pipe = (FluidPipeBlockEntity) level.getBlockEntity(pipePos);
        pipe.setFluidType(HbmFluids.WATZ);
        pipe.refreshFluidNode();
        level.setBlock(base, state, Block.UPDATE_ALL);
        level.setBlock(base.above(3), state, Block.UPDATE_ALL);
        var bottom = (WatzReactorBlockEntity) level.getBlockEntity(base);
        var top = (WatzReactorBlockEntity) level.getBlockEntity(base.above(3));
        try {
            top.getMudTank().setFill(20);
            WatzReactorBlockEntity.serverTick(level, top.getBlockPos(), state, top);
            WatzReactorBlockEntity.serverTick(level, base, state, bottom);
            // A changed visual connection can rebuild the net. Always inspect the pipe's current network.
            var network = HbmFluidNodespace.getNode(level, pipePos, HbmFluids.WATZ).getFluidNet();
            check(network.isProvider(bottom) && !network.isProvider(top), "only bottom supplies the mud pipe");
            bottom.getHotCoolantTank().setFill(10);
            WatzReactorBlockEntity.serverTick(level, top.getBlockPos(), state, top);
            check(network.isValid() && network == HbmFluidNodespace.getNode(level, pipePos, HbmFluids.WATZ).getFluidNet(),
                    "empty ports and a mismatched hot coolant port must not rebuild a stable mud network");
            var data = (ServerLevelData) level.getLevelData();
            long time = data.getGameTime();
            try {
                // Cross the generic 40-tick node keepalive three times. A WATZ column has no core node.
                for (int tick = 1; tick <= 120; tick++) {
                    data.setGameTime(time + tick);
                    WatzReactorBlockEntity.serverTick(level, base, state, bottom);
                    WatzReactorBlockEntity.serverTick(level, top.getBlockPos(), state, top);
                    check(network.isValid() && network.isProvider(bottom)
                                    && HbmFluidNodespace.getNode(level, pipePos, HbmFluids.WATZ).getFluidNet() == network,
                            "steady column must not detach and rebuild its pipe at tick " + tick);
                }
            } finally {
                data.setGameTime(time);
            }
            bottom.getHotCoolantTank().setFill(0);
            bottom.getMudTank().setFill(0);
            WatzReactorBlockEntity.serverTick(level, base, state, bottom);
            WatzReactorBlockEntity.serverTick(level, top.getBlockPos(), state, top);
            equal(0, HbmFluidNodespace.getNetworkProviderCount(level, pipePos, HbmFluids.WATZ),
                    "empty stacked output leaves the actual pipe network immediately");
            top.getMudTank().setFill(7);
            WatzReactorBlockEntity.serverTick(level, top.getBlockPos(), state, top);
            check(HbmFluidNodespace.getNode(level, pipePos, HbmFluids.WATZ).getFluidNet().isProvider(bottom),
                    "refilled bottom resubscribes");
            bottom.onChunkUnloaded();
            equal(0, HbmFluidNodespace.getNetworkProviderCount(level, pipePos, HbmFluids.WATZ),
                    "unloaded Watz releases its tracked pipe role before block removal");
            check(!HbmFluidUtil.hasRemoteVisualPortConnection(level, pipePos, HbmFluids.WATZ, Direction.UP),
                    "unloaded Watz leaves no remote visual owner");
            bottom.onLoad();
            WatzReactorBlockEntity.serverTick(level, top.getBlockPos(), state, top);
            check(HbmFluidNodespace.getNode(level, pipePos, HbmFluids.WATZ).getFluidNet().isProvider(bottom),
                    "reloaded lower segment resumes its own output");
            level.removeBlock(base, false);
            equal(0, HbmFluidNodespace.getNetworkProviderCount(level, pipePos, HbmFluids.WATZ),
                    "retired lower segment releases its remote output");
        } finally {
            level.removeBlock(base.above(3), false);
            level.removeBlock(base, false);
            level.removeBlock(pipePos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "watzDiskPorts", timeoutTicks = 1200)
    public static void watzColdReloadKeepsOneOwnerPerPipeAndSavedLockAfterPelletRemoval(GameTestHelper helper) {
        var level = helper.getLevel();
        var base = new BlockPos(310008, 210, 310008);
        var chunk = new net.minecraft.world.level.ChunkPos(base);
        var mudPipe = base.below();
        var coolantPipe = base.above(3).east(2);
        level.setChunkForced(chunk.x, chunk.z, true);
        level.getChunkAt(base);
        var state = ModBlocks.WATZ.get().defaultBlockState();
        level.setBlock(base, state, Block.UPDATE_ALL);
        ((LegacyMultiblockPlaceable) state.getBlock()).completeDirectMultiblockPlacement(level, base, state, null,
                new ItemStack(state.getBlock()));
        var original = (WatzReactorBlockEntity) level.getBlockEntity(base);
        var pellet = new ItemStack(ModItems.WATZ_PELLET_ITEMS.get(1).get());
        original.getItems().setStackInSlot(7, pellet);
        var lock = new CompoundTag();
        lock.putBoolean("lock", true);
        original.receiveControl(FakePlayerFactory.getMinecraft(level), lock);
        original.getItems().setStackInSlot(7, ItemStack.EMPTY);
        original.getMudTank().setFill(4321);
        for (var pipePos : List.of(coolantPipe, mudPipe)) {
            level.setBlock(pipePos, ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState(), Block.UPDATE_ALL);
            var pipe = (FluidPipeBlockEntity) level.getBlockEntity(pipePos);
            pipe.setFluidType(pipePos.equals(mudPipe) ? HbmFluids.WATZ : HbmFluids.COOLANT);
            pipe.refreshFluidNode();
        }
        int[] phase = {0};
        helper.runAfterDelay(1100, () -> {
            if (phase[0] != 3) {
                level.setChunkForced(chunk.x, chunk.z, false);
                helper.fail("Watz natural unload and reload phase " + phase[0]);
            }
        });
        helper.onEachTick(() -> {
            try {
                if (phase[0] == 0) {
                    if (!level.areEntitiesLoaded(chunk.toLong())) return;
                    WatzReactorBlockEntity.serverTick(level, base, state, original);
                    check(HbmFluidUtil.hasRemoteVisualPortConnection(level, mudPipe, HbmFluids.WATZ, Direction.UP)
                            && HbmFluidUtil.hasRemoteVisualPortConnection(level, coolantPipe, HbmFluids.COOLANT, Direction.DOWN),
                            "both Watz endpoints registered before disk unload");
                    level.setChunkForced(chunk.x, chunk.z, false);
                    phase[0] = 1;
                } else if (phase[0] == 1) {
                    if (level.getChunkSource().hasChunk(chunk.x, chunk.z) || !original.isRemoved()) return;
                    check(!HbmFluidUtil.hasRemoteVisualPortConnection(level, mudPipe, HbmFluids.WATZ, Direction.UP),
                            "cold unload releases the mud provider without reopening its chunk");
                    check(!HbmFluidUtil.hasRemoteVisualPortConnection(level, coolantPipe, HbmFluids.COOLANT, Direction.DOWN),
                            "cold unload releases the coolant receiver");
                    level.setChunkForced(chunk.x, chunk.z, true);
                    level.getChunkAt(base);
                    phase[0] = 2;
                } else if (phase[0] == 2) {
                    if (!level.areEntitiesLoaded(chunk.toLong())) return;
                    var fresh = (WatzReactorBlockEntity) level.getBlockEntity(base);
                    check(fresh != null && fresh != original && MultiblockHelper.isCoreLayoutComplete(level, base),
                            "real disk reload keeps formed Watz");
                    check(fresh.isLocked() && fresh.getItems().getStackInSlot(7).isEmpty()
                            && fresh.getItems().isItemValid(7, pellet) && !fresh.getItems().isItemValid(8, pellet),
                            "empty slot keeps saved fuel filter across reload");
                    WatzReactorBlockEntity.serverTick(level, base, state, fresh);
                    equal(4321, fresh.getMudTank().getFill(), "no fluid loss across cold reload");
                    equal(1, HbmFluidNodespace.getNetworkProviderCount(level, mudPipe, HbmFluids.WATZ), "one new bottom owner");
                    equal(1, HbmFluidNodespace.getNetworkReceiverCount(level, coolantPipe, HbmFluids.COOLANT), "one new top owner");
                    level.removeBlock(base, false);
                    for (var pos : List.of(coolantPipe, mudPipe)) level.removeBlock(pos, false);
                    level.setChunkForced(chunk.x, chunk.z, false);
                    phase[0] = 3;
                    helper.succeed();
                }
            } catch (RuntimeException | AssertionError ex) {
                level.setChunkForced(chunk.x, chunk.z, false);
                helper.fail(ex.toString());
            }
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "watzInterruptedAssembly")
    public static void watzInterruptedAssemblyRestoresMaterialsAndDoesNotDropASecondStructure(GameTestHelper helper) {
        var level = helper.getLevel();
        var base = new BlockPos(98712, 170, 110008);
        var data = (ServerLevelData) level.getLevelData();
        long time = data.getGameTime();
        var reactor = (com.hbm.ntm.block.WatzReactorBlock) ModBlocks.WATZ.get();
        var state = reactor.defaultBlockState().setValue(HorizontalMachineBlock.FACING, Direction.NORTH);
        var layout = reactor.getMultiblockLayout(state, level, base);
        var originals = new java.util.LinkedHashMap<BlockPos, net.minecraft.world.level.block.state.BlockState>();
        for (var offset : layout.offsets()) {
            int x = Math.abs(offset.getX()), z = Math.abs(offset.getZ());
            if (offset.equals(BlockPos.ZERO)) continue;
            var material = x + z <= 2 && x + z != 0 ? ModBlocks.WATZ_ELEMENT.get()
                    : x == 0 && z == 0 || x + z == 3 && x < 3 && z < 3
                    ? ModBlocks.WATZ_COOLER.get() : ModBlocks.WATZ_END.get();
            var component = material == ModBlocks.WATZ_END.get() ? material.defaultBlockState()
                    .setValue(com.hbm.ntm.block.WatzEndBlock.RIVETED, true) : material.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, Direction.Axis.X);
            originals.put(base.offset(offset), component);
        }
        var ordered = new ArrayList<>(originals.keySet());
        var obstruction = ordered.get(ordered.size() - 1);
        var area = new net.minecraft.world.phys.AABB(base).inflate(5);
        var eventBus = net.minecraftforge.common.MinecraftForge.EVENT_BUS;
        boolean[] changed = {false};
        java.util.function.Consumer<net.minecraftforge.event.level.BlockEvent.NeighborNotifyEvent> callback = event -> {
            if (!changed[0] && event.getLevel() == level && event.getPos().equals(ordered.get(50))
                    && event.getState().is(ModBlocks.DUMMY_BLOCK.get())) {
                changed[0] = true;
                level.setBlock(obstruction, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            }
        };
        try {
            data.setGameTime(20);
            var pending = ModBlocks.STRUCT_WATZ_CORE.get().defaultBlockState();
            level.setBlock(base, pending, Block.UPDATE_ALL);
            originals.forEach((pos, component) -> level.setBlock(pos, component, Block.UPDATE_ALL));
            eventBus.addListener(callback);
            try {
                WatzStructCoreBlockEntity.serverTick(level, base, pending, (WatzStructCoreBlockEntity) level.getBlockEntity(base));
            } finally {
                eventBus.unregister(callback);
            }
            check(changed[0], "real neighbor event changed the final cell during fill");
            check(level.getBlockState(obstruction).is(Blocks.STONE), "preserve intervening obstruction");
            check(level.getBlockEntity(base) instanceof WatzStructCoreBlockEntity, "failed assembly leaves a waiting core");
            originals.forEach((pos, component) -> check(pos.equals(obstruction) || level.getBlockState(pos) == component,
                    "restore exact original orientation and rivets at " + pos));
            check(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area).isEmpty(),
                    "failed assembly must not roll disassembly loot");
            level.setBlock(obstruction, originals.get(obstruction), Block.UPDATE_ALL);
            java.util.function.Consumer<net.minecraftforge.event.level.BlockEvent.NeighborNotifyEvent> replaceCore = event -> {
                if (event.getLevel() == level && event.getPos().equals(ordered.get(50))
                        && event.getState().is(ModBlocks.DUMMY_BLOCK.get())) {
                    level.setBlock(base, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                }
            };
            eventBus.addListener(replaceCore);
            try {
                WatzStructCoreBlockEntity.serverTick(level, base, pending, (WatzStructCoreBlockEntity) level.getBlockEntity(base));
            } finally {
                eventBus.unregister(replaceCore);
            }
            check(level.getBlockState(base).is(Blocks.STONE), "keep a replacement of the temporary core");
            originals.forEach((pos, component) -> check(level.getBlockState(pos) == component,
                    "interruption at core preserves materials at " + pos));
            check(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area).isEmpty(),
                    "temporary core replacement emits no structure loot");
            level.setBlock(base, pending, Block.UPDATE_ALL);
            WatzStructCoreBlockEntity.serverTick(level, base, pending, (WatzStructCoreBlockEntity) level.getBlockEntity(base));
            check(level.getBlockState(base) == state && MultiblockHelper.isCoreLayoutComplete(level, base),
                    "repaired structure forms on retry");
            int proxies = 0;
            for (var pos : ordered) {
                var dummy = (MultiblockDummyBlockEntity) level.getBlockEntity(pos);
                check(base.equals(dummy.getCorePos()), "all cells belong to one core");
                if (dummy.isProxy()) {
                    check(dummy.getProxyMode().inventory() && dummy.getProxyMode().fluid(), "inventory and fluid proxy");
                    proxies++;
                }
            }
            equal(110, ordered.size(), "complete Watz footprint");
            equal(9, proxies, "Watz extra proxy count");
            level.removeBlock(ordered.get(0), false);
            check(level.isEmptyBlock(base) && ordered.stream().allMatch(level::isEmptyBlock),
                    "breaking one cell retires all 110 dummies and core");
        } finally {
            data.setGameTime(time);
            level.removeBlock(base, false);
            for (var pos : ordered) level.removeBlock(pos, false);
            level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area)
                    .forEach(net.minecraft.world.entity.Entity::discard);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "watzWaiting")
    public static void watzStructureWaitsForUnloadedNeighborsAndRejectsRetiredCores(GameTestHelper helper) {
        var level = helper.getLevel();
        var base = new BlockPos(1_856_015, 200, 1_200_008);
        var state = ModBlocks.STRUCT_WATZ_CORE.get().defaultBlockState();
        var data = (net.minecraft.world.level.storage.ServerLevelData) level.getLevelData();
        long time = data.getGameTime();
        try {
            data.setGameTime(20);
            // Avoid unrelated neighbor callbacks when setting up the edge of a single loaded chunk.
            var chunk = level.getChunkAt(base);
            check(!com.hbm.ntm.util.HbmRegistryUtil.isBlockLoaded(level, base.east()), "only fixture chunk loaded");
            chunk.setBlockState(base, state, false);
            chunk.setBlockState(base.above(), ModBlocks.WATZ_COOLER.get().defaultBlockState(), false);
            chunk.setBlockState(base.above(2), ModBlocks.WATZ_COOLER.get().defaultBlockState(), false);
            var core = (WatzStructCoreBlockEntity) level.getBlockEntity(base);
            check(!com.hbm.ntm.util.HbmRegistryUtil.isBlockLoaded(level, base.east()), "neighbor initially absent");
            WatzStructCoreBlockEntity.serverTick(level, base, state, core);
            check(!com.hbm.ntm.util.HbmRegistryUtil.isBlockLoaded(level, base.east()), "assembly scan must not load a missing chunk");
            check(level.getBlockEntity(base) == core && level.getBlockState(base.above()).is(ModBlocks.WATZ_COOLER.get()),
                    "waiting core keeps all materials");
            chunk.setBlockState(base, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), false);
            WatzStructCoreBlockEntity.serverTick(level, base, state, core);
            check(level.isEmptyBlock(base) && !com.hbm.ntm.util.HbmRegistryUtil.isBlockLoaded(level, base.east()),
                    "retired structure core cannot scan");
        } finally {
            data.setGameTime(time);
            level.removeBlock(base.above(2), false);
            level.removeBlock(base.above(), false);
            level.removeBlock(base, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "watzSourceStackResources")
    public static void watzTwoSegmentsShareExactFluidsAndMoveOrSwapPelletsWithoutDuplication(GameTestHelper helper) {
        var level=helper.getLevel();var bottomPos=helper.absolutePos(new BlockPos(98300,200,110000));level.getChunkAt(bottomPos);var topPos=bottomPos.above(3);level.setBlock(bottomPos,ModBlocks.WATZ.get().defaultBlockState(),Block.UPDATE_ALL);level.setBlock(topPos,ModBlocks.WATZ.get().defaultBlockState(),Block.UPDATE_ALL);var bottom=(WatzReactorBlockEntity)level.getBlockEntity(bottomPos);var top=(WatzReactorBlockEntity)level.getBlockEntity(topPos);
        var fuel=new ItemStack(ModItems.WATZ_PELLET_ITEMS.get(0).get());com.hbm.ntm.item.WatzPelletItem.setYield(fuel,com.hbm.ntm.recipe.WatzFuelRuntime.INITIAL_YIELD);fuel.getOrCreateTag().putString("stack","fresh");var spent=new ItemStack(ModItems.WATZ_PELLET_DEPLETED_ITEMS.get(0).get());spent.getOrCreateTag().putString("stack","spent");
        try {
            top.getItems().setStackInSlot(0,fuel.copy());bottom.getCoolantTank().setFill(200);top.getCoolantTank().setFill(100);bottom.getHotCoolantTank().setFill(20);top.getHotCoolantTank().setFill(10);bottom.getMudTank().setFill(2);top.getMudTank().setFill(1);
            WatzReactorBlockEntity.serverTick(level,topPos,top.getBlockState(),top);check(top.getItems().getStackInSlot(0).isEmpty()&&ItemStack.matches(fuel,bottom.getItems().getStackInSlot(0)),"whole named pellet falls from above into exact lane once");equal(300,bottom.getCoolantTank().getFill(),"shared cold fluid fills bottom first");equal(30,bottom.getHotCoolantTank().getFill(),"shared hot fluid conserved");equal(3,bottom.getMudTank().getFill(),"shared mud conserved");equal(0,top.getCoolantTank().getFill()+top.getHotCoolantTank().getFill()+top.getMudTank().getFill(),"upper local tanks do not mirror shared resource authority");
            top.getItems().setStackInSlot(0,spent.copy());WatzReactorBlockEntity.serverTick(level,topPos,top.getBlockState(),top);check(ItemStack.matches(spent,bottom.getItems().getStackInSlot(0))&&ItemStack.matches(fuel,top.getItems().getStackInSlot(0)),"source spent-above and active-below swap exact stacks without copy duplication");equal(300,bottom.getCoolantTank().getFill()+top.getCoolantTank().getFill(),"second pass cannot duplicate coolant");
        }finally{for(var host:List.of(bottom,top)){for(int slot=0;slot<24;slot++)host.getItems().setStackInSlot(slot,ItemStack.EMPTY);for(var tank:host.getAllTanks())tank.setFill(0);}level.removeBlock(topPos,false);level.removeBlock(bottomPos,false);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "threeReactorFourYawPorts", timeoutTicks = 300)
    public static void threeFluidReactorsKeepCompleteFourYawProxyRolesAndRetiredTankAuthority(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;
        for(var block:List.of(ModBlocks.REACTOR_ZIRNOX.get(),ModBlocks.WATZ.get(),ModBlocks.ICF.get()))for(var facing:Direction.Plane.HORIZONTAL){
            // These positions are outside the cleared test structure. Keep the full layout above generated terrain.
            var pos = helper.absolutePos(new BlockPos(97300 + index++ * 64, 0, 110000)).atY(level.getMaxBuildHeight() - 32);
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    level.getChunkAt(pos.offset(x * 16, 0, z * 16));
                }
            }
            var state = block.defaultBlockState();
            if (state.hasProperty(HorizontalMachineBlock.FACING)) {
                state = state.setValue(HorizontalMachineBlock.FACING, facing);
            }
            level.setBlock(pos, state, Block.UPDATE_ALL);
            ((com.hbm.ntm.multiblock.LegacyMultiblockPlaceable) block)
                    .completeDirectMultiblockPlacement(level, pos, state, null, new ItemStack(block));
            var host=(HbmFluidBlockEntity)level.getBlockEntity(pos);var layout=((com.hbm.ntm.multiblock.MultiblockCoreBlock)block).getMultiblockLayout(state,level,pos);check(com.hbm.ntm.multiblock.MultiblockHelper.isLayoutComplete(level,pos,layout),"actual complete source reactor layout: "+block+" facing="+facing+" problems="+com.hbm.ntm.multiblock.MultiblockHelper.findLayoutProblems(level,pos,layout));var targets=new ArrayList<net.minecraft.world.level.block.entity.BlockEntity>();targets.add(host);for(var offset:layout.checkOffsets())if(level.getBlockEntity(pos.offset(offset)) instanceof MultiblockDummyBlockEntity proxy&&proxy.getProxyMode().fluid())targets.add(proxy);check(targets.size()>1,"source reactor exposes actual fluid proxies");
            var receiver=(HbmStandardFluidReceiver)host;var sender=(HbmStandardFluidSender)host;var cached=new ArrayList<net.minecraftforge.fluids.capability.IFluidHandler>();
            try {
                for(var target:targets)for(var face:Direction.values()){
                    check(!target.getCapability(ForgeCapabilities.ENERGY,face).isPresent(),"fluid reactors have no invented direct HE facade");var view=target.getCapability(ForgeCapabilities.FLUID_HANDLER,face).orElseThrow(AssertionError::new);cached.add(view);boolean watz=host instanceof WatzReactorBlockEntity;
                    for(var input:receiver.getReceivingTanks()){input.setFill(0);var offer=HbmFluidForgeMappings.toForge(input.getTankType(),7);equal(watz&&face==Direction.DOWN?0:7,view.fill(offer,FluidAction.SIMULATE),"source sided input simulation");equal(0,input.getFill(),"fluid simulation preserves input");equal(watz&&face==Direction.DOWN?0:7,view.fill(offer,FluidAction.EXECUTE),"source sided real input");check(view.drain(offer,FluidAction.EXECUTE).isEmpty(),"input never externally drains");input.setFill(0);}
                    for(var output:sender.getSendingTanks()){output.setFill(7);var offered=HbmFluidForgeMappings.toForge(output.getTankType(),7);equal(0,view.fill(offered,FluidAction.EXECUTE),"source output cannot be filled");equal(!watz||face==Direction.DOWN?7:0,view.drain(offered,FluidAction.EXECUTE).getAmount(),"source sided output exact native debit");output.setFill(0);}
                }
                for(var tank:host.getAllTanks())tank.setFill(7);var before=host.getAllTanks().stream().map(HbmFluidTank::getFill).toList();host.setRemoved();for(var view:cached){check(view.drain(7,FluidAction.EXECUTE).isEmpty(),"removed core invalidates every cached proxy fluid output");for(var tank:receiver.getReceivingTanks())equal(0,view.fill(HbmFluidForgeMappings.toForge(tank.getTankType(),7),FluidAction.EXECUTE),"removed core rejects every cached proxy input");}check(before.equals(host.getAllTanks().stream().map(HbmFluidTank::getFill).toList()),"retired reactor tank snapshot stable");
            } finally {for(var tank:host.getAllTanks())tank.setFill(0);for(var offset:layout.checkOffsets())level.removeBlock(pos.offset(offset),false);level.removeBlock(pos,false);}
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "icfSourceQueue")
    public static void icfMovesOneWholePelletAndBlocksDepletedQueueWithoutDuplicatingStacks(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(98150,200,110000));level.getChunkAt(pos);level.setBlock(pos,ModBlocks.ICF.get().defaultBlockState(),Block.UPDATE_ALL);var host=(ICFReactorBlockEntity)level.getBlockEntity(pos);var spent=new ItemStack(ModItems.ICF_PELLET_DEPLETED.get());spent.getOrCreateTag().putString("queue","preserve");var fuel=new ItemStack(ModItems.ICF_PELLET.get());fuel.getOrCreateTag().putString("queue","fresh");
        try {
            for(int slot=6;slot<11;slot++)host.getItems().setStackInSlot(slot,spent.copy());host.getItems().setStackInSlot(5,spent.copy());host.getItems().setStackInSlot(0,fuel.copy());ICFReactorBlockEntity.serverTick(level,pos,host.getBlockState(),host);check(ItemStack.matches(spent,host.getItems().getStackInSlot(5))&&ItemStack.matches(fuel,host.getItems().getStackInSlot(0)),"full output queue retains spent active and pending fresh pellet");host.getItems().setStackInSlot(8,ItemStack.EMPTY);ICFReactorBlockEntity.serverTick(level,pos,host.getBlockState(),host);check(ItemStack.matches(spent,host.getItems().getStackInSlot(8))&&ItemStack.matches(fuel,host.getItems().getStackInSlot(5))&&host.getItems().getStackInSlot(0).isEmpty(),"source first empty output receives spent once, then first input enters active whole");
        }finally{for(int slot=0;slot<12;slot++)host.getItems().setStackInSlot(slot,ItemStack.EMPTY);level.removeBlock(pos,false);}helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "threeReactorSourceMenus")
    public static void zirnoxReverseRodShiftAndIcfFirstSuccessfulRangeKeepSourceMenuOrder(GameTestHelper helper) {
        var level=helper.getLevel();var player=FakePlayerFactory.getMinecraft(level);int index=0;var failures=new ArrayList<String>();
        for(var block:List.of(ModBlocks.REACTOR_ZIRNOX.get(),ModBlocks.WATZ.get(),ModBlocks.ICF.get())){
            var pos=helper.absolutePos(new BlockPos(96800+index++*64,200,110000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=level.getBlockEntity(pos);boolean zirnox=host instanceof ZirnoxReactorBlockEntity,watz=host instanceof WatzReactorBlockEntity;
            var items=zirnox?((ZirnoxReactorBlockEntity)host).getItems():watz?((WatzReactorBlockEntity)host).getItems():((ICFReactorBlockEntity)host).getItems();var menu=((net.minecraft.world.MenuProvider)host).createMenu(1,player.getInventory(),player);int count=menu.slots.size()-36;var marker=new ItemStack(Items.DIRT,7);marker.getOrCreateTag().putString("reactor_menu","exact");
            try{
                for(int slot=0;slot<count;slot++){boolean takeOnly=zirnox?slot==25:!watz&&slot>=6&&slot<11;boolean accepts=!takeOnly&&!watz;check(menu.slots.get(slot).mayPlace(marker)==accepts,"source reactor manual-slot filter");if(accepts){menu.setCarried(marker.copy());menu.clicked(slot,0,ClickType.PICKUP,player);check(ItemStack.matches(marker,menu.slots.get(slot).getItem()),"source ordinary GUI manual credit exact");menu.clicked(slot,0,ClickType.PICKUP,player);check(ItemStack.matches(marker,menu.getCarried()),"source manual retrieval exact NBT");menu.setCarried(ItemStack.EMPTY);}}
                if(zirnox){var rod=new ItemStack(ModItems.ZIRNOX_ROD_ITEMS.get(0).get());player.getInventory().clearContent();player.getInventory().setItem(9,rod.copy());menu.quickMoveStack(player,count);if(!ItemStack.matches(rod,items.getStackInSlot(23))||!items.getStackInSlot(0).isEmpty())failures.add("Zirnox rod source reverse Shift must fill23 first");}
                else if(watz){var fuel=new ItemStack(ModItems.WATZ_PELLET_ITEMS.get(0).get());assertShift(player,menu,count,items,fuel,0);check(!menu.slots.get(1).mayPlace(marker),"Watz SlotNonRetarded enforces pellet filter");var control=new CompoundTag();control.putBoolean("lock",true);((WatzReactorBlockEntity)host).receiveControl(player,control);check(menu.slots.get(0).mayPlace(fuel)&&!menu.slots.get(1).mayPlace(fuel),"source lock preserves exact occupied fuel type and rejects locked-empty lanes");((WatzReactorBlockEntity)host).receiveControl(player,control);check(menu.slots.get(1).mayPlace(fuel),"unlock reopens empty pellet lane");}
                else {items.setStackInSlot(5,marker.copyWithCount(63));player.getInventory().clearContent();player.getInventory().setItem(9,marker.copy());menu.quickMoveStack(player,count);if(items.getStackInSlot(5).getCount()!=64||player.getInventory().getItem(9).getCount()!=6||!items.getStackInSlot(0).isEmpty())failures.add("ICF source first successful partial active range stops before reserve");}
            }finally{for(int slot=0;slot<count;slot++)items.setStackInSlot(slot,ItemStack.EMPTY);menu.setCarried(ItemStack.EMPTY);player.getInventory().clearContent();level.removeBlock(pos,false);}
        }
        check(failures.isEmpty(),"source reactor Shift contracts: "+failures);helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "threeReactorRetiredItems")
    public static void zirnoxWatzAndIcfExternalItemViewsKeepSourceRolesAndRetireTheirAuthorities(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;var failures=new ArrayList<String>();
        for(var block:List.of(ModBlocks.REACTOR_ZIRNOX.get(),ModBlocks.WATZ.get(),ModBlocks.ICF.get())){
            var pos=helper.absolutePos(new BlockPos(96500+index++*64,200,110000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=level.getBlockEntity(pos);boolean zirnox=host instanceof ZirnoxReactorBlockEntity,watz=host instanceof WatzReactorBlockEntity;
            var items=zirnox?((ZirnoxReactorBlockEntity)host).getItems():watz?((WatzReactorBlockEntity)host).getItems():((ICFReactorBlockEntity)host).getItems();var fuel=new ItemStack(zirnox?ModItems.ZIRNOX_ROD_ITEMS.get(0).get():watz?ModItems.WATZ_PELLET_ITEMS.get(0).get():ModItems.ICF_PELLET.get());var product=new ItemStack(Items.DIRT);product.getOrCreateTag().putString("reactor_io","exact");int output=watz||zirnox?0:6,externalOutput=watz||zirnox?0:5;
            var views=new ArrayList<net.minecraftforge.items.IItemHandler>();
            for(var face:Direction.values()){
                var view=host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).orElseThrow(AssertionError::new);views.add(view);items.setStackInSlot(0,ItemStack.EMPTY);check(view.isItemValid(0,fuel)&&view.insertItem(0,fuel.copy(),false).isEmpty(),"source reactor fuel automation accepts exact fuel");check(view.extractItem(0,1,false).isEmpty(),"live reactor fuel is protected from extraction");items.setStackInSlot(0,ItemStack.EMPTY);items.setStackInSlot(output,product.copy());check(ItemStack.matches(product,view.extractItem(externalOutput,1,false)),"source nonfuel/product output exact NBT");check(items.getStackInSlot(output).isEmpty(),"source output debited once");
            }
            items.setStackInSlot(output,product.copy());var before=items.serializeNBT().copy();host.setRemoved();boolean changed=false;
            for(var view:views)for(int slot=0;slot<view.getSlots();slot++){changed|=view.isItemValid(slot,fuel);changed|=!ItemStack.matches(fuel,view.insertItem(slot,fuel.copy(),true));changed|=!ItemStack.matches(fuel,view.insertItem(slot,fuel.copy(),false));changed|=!view.extractItem(slot,1,true).isEmpty();changed|=!view.extractItem(slot,1,false).isEmpty();}
            if(changed||!before.equals(items.serializeNBT()))failures.add(block.toString());for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);level.removeBlock(pos,false);
        }
        check(failures.isEmpty(),"retired reactor external views cannot spend authority: "+failures);helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fluidSevenPipeVariants")
    public static void sevenTypedPipeVariantsKeepSixRealNetworkFacesAndTypeReplacement(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;
        for(var block:List.of(ModBlocks.FLUID_DUCT_NEO.get(),ModBlocks.FLUID_VALVE.get(),ModBlocks.FLUID_COUNTER_VALVE.get(),ModBlocks.FLUID_DUCT_BOX.get(),ModBlocks.FLUID_DUCT_GAUGE.get(),ModBlocks.FLUID_DUCT_PAINTABLE.get())){
            var pos=helper.absolutePos(new BlockPos(95600+index++*64,200,110000));level.getChunkAt(pos);var state=block.defaultBlockState();if(state.hasProperty(com.hbm.ntm.block.FluidValveBlock.OPEN))state=state.setValue(com.hbm.ntm.block.FluidValveBlock.OPEN,true);level.setBlock(pos,state,Block.UPDATE_ALL);var host=(FluidPipeBlockEntity)level.getBlockEntity(pos);host.setFluidType(HbmFluids.WATER);
            try {
                for(var face:Direction.values()){
                    check(host.canConnectFluid(HbmFluids.WATER,face)&&!host.canConnectFluid(HbmFluids.GAS,face),"typed pipe connector retains exact type on six faces");check(!host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).isPresent()&&!host.getCapability(ForgeCapabilities.ENERGY,face).isPresent()&&!host.getCapability(ForgeCapabilities.FLUID_HANDLER,face).isPresent(),"source pipe has network only, no inventory or standard fluid tank");
                    var adjacent=pos.relative(face);pipe(level,adjacent,HbmFluids.WATER);HbmFluidNodespace.rebuildChanged(level);var net=host.getFluidNet();check(net!=null&&net==((FluidPipeBlockEntity)level.getBlockEntity(adjacent)).getFluidNet(),"each real physical pipe endpoint joins reciprocal network: "+block+" face="+face+" open="+host.getBlockState());
                    var supply=new HbmFluidTank(HbmFluids.WATER,7);supply.setFill(7);var receive=new HbmFluidTank(HbmFluids.WATER,7);var provider=new Tanks(supply);var receiver=new Tanks(receive);net.addProvider(provider);net.addReceiver(receiver);equal(7,net.update(),"real typed network moves exact seven");equal(0,supply.getFill(),"real source debit once");equal(7,receive.getFill(),"real destination credit once");
                    if(host instanceof FluidDuctGaugeBlockEntity gauge){FluidDuctGaugeBlockEntity.serverTick(level,pos,host.getBlockState(),gauge);equal(7,gauge.getDeltaTick(),"source gauge reports actual network tracker");}
                    net.removeProvider(provider);net.removeReceiver(receiver);level.removeBlock(adjacent,false);
                }
                host.setFluidType(HbmFluids.GAS);HbmFluidNodespace.rebuildChanged(level);check(HbmFluidNodespace.getNode(level,pos,HbmFluids.WATER)==null,"type replacement destroys previous provider node");check(HbmFluidNodespace.getNode(level,pos,HbmFluids.GAS)!=null,"type replacement advertises only new fluid");level.removeBlock(pos,false);check(HbmFluidNodespace.getNode(level,pos,HbmFluids.GAS)==null,"actual block removal destroys typed node");
            }finally{for(var face:Direction.values())level.removeBlock(pos.relative(face),false);level.removeBlock(pos,false);}
        }
        var switchPos=helper.absolutePos(new BlockPos(96100,200,110000));level.getChunkAt(switchPos);level.setBlock(switchPos,ModBlocks.FLUID_SWITCH.get().defaultBlockState(),Block.UPDATE_ALL);var fluidSwitch=(FluidPipeBlockEntity)level.getBlockEntity(switchPos);fluidSwitch.setFluidType(HbmFluids.WATER);
        try {
            pipe(level,switchPos.east(),HbmFluids.WATER);check(fluidSwitch.getFluidNode()==null,"unpowered source switch has no node");level.setBlock(switchPos.above(),net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState(),Block.UPDATE_ALL);HbmFluidNodespace.rebuildChanged(level);check(fluidSwitch.getFluidNet()!=null&&fluidSwitch.getFluidNet()==((FluidPipeBlockEntity)level.getBlockEntity(switchPos.east())).getFluidNet(),"actual redstone opens source switch network");level.removeBlock(switchPos.above(),false);HbmFluidNodespace.rebuildChanged(level);check(fluidSwitch.getFluidNode()==null,"redstone removal closes source switch network");
        }finally{level.removeBlock(switchPos.above(),false);level.removeBlock(switchPos.east(),false);level.removeBlock(switchPos,false);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "otherGeneratorSourceMenus")
    public static void woodTurbofanAndGasMenusKeepOrdinarySlotsAndExactSourceShiftRoutes(GameTestHelper helper) {
        var level=helper.getLevel();var player=FakePlayerFactory.getMinecraft(level);int index=0;
        for(var block:List.of(ModBlocks.MACHINE_WOOD_BURNER.get(),ModBlocks.MACHINE_TURBOFAN.get(),ModBlocks.MACHINE_TURBINEGAS.get())){
            var pos=helper.absolutePos(new BlockPos(95100+index++*64,200,110000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=level.getBlockEntity(pos);
            var items=host instanceof WoodBurnerBlockEntity m?m.getItems():host instanceof TurbofanBlockEntity m?m.getItems():((TurbineGasBlockEntity)host).getItems();var menu=((net.minecraft.world.MenuProvider)host).createMenu(1,player.getInventory(),player);int count=items.getSlots();boolean wood=host instanceof WoodBurnerBlockEntity,gas=host instanceof TurbineGasBlockEntity;
            var marker=new ItemStack(Items.DIRT,7);marker.getOrCreateTag().putString("source_menu","exact");
            try {
                equal(count+36,menu.slots.size(),"exact source GUI slot count");
                for(int slot=0;slot<count;slot++){boolean takeOnly=wood?(slot==1||slot==4):!gas&&slot==1;check(menu.slots.get(slot).mayPlace(marker)!=takeOnly,"source ordinary versus take-only GUI slots");if(!takeOnly){menu.setCarried(marker.copy());menu.clicked(slot,0,ClickType.PICKUP,player);check(ItemStack.matches(marker,items.getStackInSlot(slot)),"manual ordinary stack credit exact");menu.clicked(slot,0,ClickType.PICKUP,player);check(ItemStack.matches(marker,menu.getCarried()),"manual retrieval exact NBT");menu.setCarried(ItemStack.EMPTY);}}
                var battery=new ItemStack(ModItems.BATTERY_REDSTONE.get());int batterySlot=wood?5:gas?0:3;assertShift(player,menu,count,items,battery,batterySlot);items.setStackInSlot(batterySlot,ItemStack.EMPTY);
                var id=new ItemStack(ModItems.FLUID_IDENTIFIER_MULTI.get());((FluidIdentifierItem)id.getItem()).setIdentifiedFluid(id,HbmFluids.GAS,true);int idSlot=wood?2:gas?1:4;assertShift(player,menu,count,items,id,idSlot);items.setStackInSlot(idSlot,ItemStack.EMPTY);
                if(gas){player.getInventory().clearContent();player.getInventory().setItem(9,marker.copy());menu.quickMoveStack(player,count);check(ItemStack.matches(marker,player.getInventory().getItem(9)),"source gas turbine rejects arbitrary Shift");((FluidIdentifierItem)id.getItem()).setIdentifiedFluid(id,HbmFluids.WATER,true);player.getInventory().setItem(9,id.copy());menu.quickMoveStack(player,count);check(ItemStack.matches(id,player.getInventory().getItem(9))&&items.getStackInSlot(1).isEmpty(),"gas grade identifier restriction keeps player stack");}
                else {assertShift(player,menu,count,items,marker,wood?3:0);if(wood)assertShift(player,menu,count,items,new ItemStack(Items.COAL),0);else assertShift(player,menu,count,items,new ItemStack(ModItems.UPGRADE_AFTERBURN_1.get()),2);}
            }finally{for(int slot=0;slot<count;slot++)items.setStackInSlot(slot,ItemStack.EMPTY);menu.setCarried(ItemStack.EMPTY);player.getInventory().clearContent();level.removeBlock(pos,false);}
        }
        helper.succeed();
    }

    private static void assertShift(net.minecraft.world.entity.player.Player player,net.minecraft.world.inventory.AbstractContainerMenu menu,int count,net.minecraftforge.items.ItemStackHandler items,ItemStack stack,int target){player.getInventory().clearContent();player.getInventory().setItem(9,stack.copy());menu.quickMoveStack(player,count);check(ItemStack.matches(stack,items.getStackInSlot(target)),"source typed Shift route exact slot "+target);check(player.getInventory().getItem(9).isEmpty(),"source typed Shift debits once");}

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "waterPumpRetiredEnergy")
    public static void electricWaterPumpCachedEnergyCannotChargeAfterRemoval(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(94000,200,110000));level.getChunkAt(pos);level.setBlock(pos,ModBlocks.PUMP_ELECTRIC.get().defaultBlockState(),Block.UPDATE_ALL);
        var host=(WaterPumpBlockEntity)level.getBlockEntity(pos);var views=new ArrayList<net.minecraftforge.energy.IEnergyStorage>();
        for(var face:Direction.values()){var view=host.getCapability(ForgeCapabilities.ENERGY,face).orElseThrow(AssertionError::new);views.add(view);equal(7,view.receiveEnergy(7,false),"live electric pump credits actual native authority");equal(0,view.extractEnergy(7,false),"source electric pump is receiver only");}
        equal(42,host.getPower(),"six actual credits share one native store");host.setRemoved();
        for(var view:views){equal(0,view.receiveEnergy(7,true),"retired pump simulation rejects");equal(0,view.receiveEnergy(7,false),"retired pump actual charge rejects");check(!view.canReceive(),"retired pump does not advertise reception");}
        equal(42,host.getPower(),"removed pump energy is conserved");level.removeBlock(pos,false);helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "drainAllRealPorts")
    public static void drainAllFourFacingsSubscribeThreeRealPortsAndSpillHalfWithMinimumOne(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;
        for(var facing:List.of(Direction.NORTH,Direction.SOUTH,Direction.WEST,Direction.EAST)){
            var pos=helper.absolutePos(new BlockPos(94200+index++*64,200,110000));level.getChunkAt(pos);level.setBlock(pos,ModBlocks.MACHINE_DRAIN.get().defaultBlockState().setValue(com.hbm.ntm.block.LegacyVisibleMultiblockMachineBlock.FACING,facing),Block.UPDATE_ALL);
            var host=(DrainBlockEntity)level.getBlockEntity(pos);host.setTankType(HbmFluids.WATER);var ports=List.of(pos.relative(facing),pos.relative(facing.getClockWise()),pos.relative(facing.getCounterClockWise()));
            try {
                for(var port:ports)pipe(level,port,HbmFluids.WATER);DrainBlockEntity.serverTick(level,pos,host.getBlockState(),host);
                equal(0,HbmFluidNodespace.getNetworkReceiverCount(level,pos,HbmFluids.WATER),"no invented drain core fluid node");
                for(var port:ports){host.getTank().setFill(0);var net=HbmFluidNodespace.getNode(level,port,HbmFluids.WATER).getFluidNet();var source=new HbmFluidTank(HbmFluids.WATER,7);source.setFill(7);net.addProvider(new Tanks(source));equal(7,net.update(),"each real source drain port accepts exact credit");equal(0,source.getFill(),"source debited once");equal(7,host.getTank().getFill(),"drain intake authority exact");}
                DrainBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(4,host.getTank().getFill(),"source odd fill spills floor half");DrainBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(2,host.getTank().getFill(),"source spills next half");DrainBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(1,host.getTank().getFill(),"source half boundary");DrainBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(0,host.getTank().getFill(),"minimum one drains final unit");
                host.setRemoved();for(var port:ports)equal(0,HbmFluidNodespace.getNetworkReceiverCount(level,port,HbmFluids.WATER),"retired drain detaches every actual remote port");
            }finally{host.getTank().setFill(0);for(var port:ports)level.removeBlock(port,false);level.removeBlock(pos,false);}
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pumpsRetiredFluid")
    public static void sixPumpAndReleaseVariantsRetireAllCachedFluidViews(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;
        for(var block:List.of(ModBlocks.FLUID_PUMP.get(),ModBlocks.PUMP_ELECTRIC.get(),ModBlocks.PUMP_STEAM.get(),ModBlocks.MACHINE_INTAKE.get(),ModBlocks.MACHINE_DRAIN.get(),ModBlocks.MACHINE_GASFLARE.get())){
            var pos=helper.absolutePos(new BlockPos(94600+index++*64,200,110000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=(HbmFluidBlockEntity)level.getBlockEntity(pos);
            if(host instanceof FluidPumpBlockEntity pump)pump.setIdentifiedType(HbmFluids.WATER);if(host instanceof DrainBlockEntity drain)drain.setTankType(HbmFluids.WATER);
            var views=new ArrayList<net.minecraftforge.fluids.capability.IFluidHandler>();for(var face:Direction.values())host.getCapability(ForgeCapabilities.FLUID_HANDLER,face).ifPresent(views::add);check(!views.isEmpty(),"source world fluid facades exist");
            for(var tank:host.getAllTanks())tank.setFill(7);var before=host.getAllTanks().stream().map(HbmFluidTank::getFill).toList();host.setRemoved();
            for(var view:views){for(var type:List.of(HbmFluids.WATER,HbmFluids.AIR,HbmFluids.STEAM,HbmFluids.GAS)){var offered=HbmFluidForgeMappings.toForge(type,7);equal(0,view.fill(offered,FluidAction.SIMULATE),"retired fluid simulation rejects");equal(0,view.fill(offered,FluidAction.EXECUTE),"retired fluid input rejects");check(view.drain(offered,FluidAction.EXECUTE).isEmpty(),"retired typed output rejects");}check(view.drain(7,FluidAction.SIMULATE).isEmpty()&&view.drain(7,FluidAction.EXECUTE).isEmpty(),"retired amount output rejects");}
            check(before.equals(host.getAllTanks().stream().map(HbmFluidTank::getFill).toList()),"entire retired tank authority unchanged");for(var tank:host.getAllTanks())tank.setFill(0);level.removeBlock(pos,false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rtgActualDepletion")
    public static void rtgActualPelletDepletionKeepsPreDecayHeatAndSpentPelletManualOnly(GameTestHelper helper) {
        var level=helper.getLevel();var pos=helper.absolutePos(new BlockPos(93700,200,110000));level.getChunkAt(pos);level.setBlock(pos,ModBlocks.MACHINE_RTG_GREY.get().defaultBlockState(),Block.UPDATE_ALL);
        var rtg=(RtgBlockEntity)level.getBlockEntity(pos);boolean originalDecay=com.hbm.ntm.config.RtgConfig.doRtgsDecay();boolean originalScale=com.hbm.ntm.config.RtgConfig.scaleRtgPower();
        try {
            com.hbm.ntm.config.RtgConfig.DO_RTGS_DECAY.set(true);com.hbm.ntm.config.RtgConfig.SCALE_RTG_POWER.set(false);
            var pellet=new ItemStack(ModItems.legacyItem("pellet_rtg").get());pellet.getOrCreateTag().putLong(com.hbm.ntm.util.RtgPelletRuntime.TAG_PELLET_DEPLETION,1L);rtg.getItems().setStackInSlot(0,pellet);
            int expectedHeat=com.hbm.ntm.util.RtgPelletRuntime.heat(pellet);RtgBlockEntity.serverTick(level,pos,rtg.getBlockState(),rtg);
            equal(0,rtg.getItems().getStackInSlot(0).getOrCreateTag().getLong(com.hbm.ntm.util.RtgPelletRuntime.TAG_PELLET_DEPLETION),"actual pass ages pellet once");equal(expectedHeat*5L,rtg.getPower(),"first pass credits source pre-decay heat");
            RtgBlockEntity.serverTick(level,pos,rtg.getBlockState(),rtg);check(rtg.getItems().getStackInSlot(0).is(ModItems.legacyItem("pellet_rtg_depleted_lead").get()),"expired pellet becomes exact source decay item");
            equal(expectedHeat*10L,rtg.getPower(),"expiry pass still credits pre-replacement heat");
            RtgBlockEntity.serverTick(level,pos,rtg.getBlockState(),rtg);equal(expectedHeat*10L,rtg.getPower(),"spent pellet produces no additional energy");
            for(var face:Direction.values())check(rtg.getCapability(ForgeCapabilities.ITEM_HANDLER,face).orElseThrow(AssertionError::new).extractItem(0,1,false).isEmpty(),"spent pellet remains manual-only");
            var player=FakePlayerFactory.getMinecraft(level);var menu=new com.hbm.ntm.menu.RtgMenu(1,player.getInventory(),rtg);menu.setCarried(ItemStack.EMPTY);menu.clicked(0,0,ClickType.PICKUP,player);
            check(menu.getCarried().is(ModItems.legacyItem("pellet_rtg_depleted_lead").get())&&rtg.getItems().getStackInSlot(0).isEmpty(),"source ordinary GUI retrieves spent pellet once");menu.setCarried(ItemStack.EMPTY);player.getInventory().clearContent();
        } finally {com.hbm.ntm.config.RtgConfig.DO_RTGS_DECAY.set(originalDecay);com.hbm.ntm.config.RtgConfig.SCALE_RTG_POWER.set(originalScale);for(int slot=0;slot<15;slot++)rtg.getItems().setStackInSlot(slot,ItemStack.EMPTY);level.removeBlock(pos,false);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "otherGeneratorRetiredAuthority")
    public static void sixOtherGeneratorFamiliesRetireCachedPowerAndTankAuthorities(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;
        for(var block:List.of(ModBlocks.MACHINE_CHUNGUS.get(),ModBlocks.MACHINE_RADGEN.get(),ModBlocks.MACHINE_RTG_GREY.get(),
                ModBlocks.MACHINE_WOOD_BURNER.get(),ModBlocks.MACHINE_TURBOFAN.get(),ModBlocks.MACHINE_TURBINEGAS.get())) {
            var pos=helper.absolutePos(new BlockPos(93300+index++*64,200,110000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);
            var host=level.getBlockEntity(pos);var energy=(com.hbm.ntm.energy.HbmEnergyHandler)host;energy.setPower(100);
            var powerViews=new ArrayList<net.minecraftforge.energy.IEnergyStorage>();var fluidViews=new ArrayList<net.minecraftforge.fluids.capability.IFluidHandler>();
            for(var face:Direction.values()){host.getCapability(ForgeCapabilities.ENERGY,face).ifPresent(powerViews::add);host.getCapability(ForgeCapabilities.FLUID_HANDLER,face).ifPresent(fluidViews::add);}
            check(!powerViews.isEmpty(),"source generator has output energy view");var power=powerViews.get(0);equal(0,power.receiveEnergy(7,false),"source generator receive denied");equal(7,power.extractEnergy(7,false),"live output spends once");equal(93,energy.getPower(),"same authoritative buffer");
            var tanks=host instanceof HbmFluidUser fluid?fluid.getAllTanks():List.<HbmFluidTank>of();for(var tank:tanks)tank.setFill(7);var fills=tanks.stream().map(HbmFluidTank::getFill).toList();
            var receiving=host instanceof HbmStandardFluidReceiver receiver?receiver.getReceivingTanks():List.<HbmFluidTank>of();var offered=receiving.isEmpty()?net.minecraftforge.fluids.FluidStack.EMPTY:HbmFluidForgeMappings.toForge(receiving.get(0).getTankType(),7);
            host.setRemoved();for(var view:powerViews){equal(0,view.extractEnergy(7,true),"retired power simulation rejects");equal(0,view.extractEnergy(7,false),"retired power rejects");}equal(93,energy.getPower(),"retired energy authority stable");
            for(var view:fluidViews){if(!offered.isEmpty())equal(0,view.fill(offered,FluidAction.EXECUTE),"retired fluid input rejects");check(view.drain(7,FluidAction.EXECUTE).isEmpty(),"retired fluid output rejects");}
            check(fills.equals(tanks.stream().map(HbmFluidTank::getFill).toList()),"retired complete tank snapshot stable");for(var tank:tanks)tank.setFill(0);level.removeBlock(pos,false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "otherGeneratorRetiredItems")
    public static void rtgRadgenAndWoodBurnerKeepLiveFiltersButRejectRetiredItemViews(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;var failures=new ArrayList<String>();
        for(var block:List.of(ModBlocks.MACHINE_RTG_GREY.get(),ModBlocks.MACHINE_RADGEN.get(),ModBlocks.MACHINE_WOOD_BURNER.get())) {
            var pos=helper.absolutePos(new BlockPos(93000+index++*64,200,110000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=level.getBlockEntity(pos);
            boolean rtg=host instanceof RtgBlockEntity;boolean rad=host instanceof RadGenBlockEntity;
            var items=rtg?((RtgBlockEntity)host).getItems():rad?((RadGenBlockEntity)host).getItems():((WoodBurnerBlockEntity)host).getItems();
            var offer=rtg?new ItemStack(ModItems.legacyItem("pellet_rtg_lead").get()):rad?new ItemStack(ModItems.legacyItem("scrap_nuclear").get()):new ItemStack(Items.COAL);
            int outputSlot=rtg?-1:rad?12:1;var product=new ItemStack(Items.IRON_INGOT,17);product.getOrCreateTag().putString("generator_items","preserve");
            var views=new ArrayList<net.minecraftforge.items.IItemHandler>();
            for(var face:Direction.values()) {
                var view=host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).orElseThrow(AssertionError::new);views.add(view);items.setStackInSlot(0,ItemStack.EMPTY);
                check(view.isItemValid(0,offer)&&view.insertItem(0,offer.copy(),false).isEmpty(),"live source fuel filter accepts proper offer");check(ItemStack.matches(offer,items.getStackInSlot(0)),"fuel credit exact");
                check(view.extractItem(0,1,false).isEmpty(),"source fuel cannot be extracted");check(!view.isItemValid(0,new ItemStack(Items.BARRIER)),"non-fuel automation rejected");
                if(outputSlot>=0){items.setStackInSlot(outputSlot,product.copy());check(ItemStack.matches(product.copyWithCount(1),view.extractItem(outputSlot,1,false)),"source product extraction exact NBT");equal(16,items.getStackInSlot(outputSlot).getCount(),"source product debit once");}
            }
            var snapshot=items.serializeNBT().copy();host.setRemoved();boolean bad=false;
            for(var view:views)for(int slot=0;slot<view.getSlots();slot++){
                bad|=view.isItemValid(slot,offer);bad|=!ItemStack.matches(offer,view.insertItem(slot,offer.copy(),true));bad|=!ItemStack.matches(offer,view.insertItem(slot,offer.copy(),false));
                bad|=!view.extractItem(slot,1,true).isEmpty();bad|=!view.extractItem(slot,1,false).isEmpty();
            }
            if(bad||!snapshot.equals(items.serializeNBT()))failures.add(block.toString());for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);level.removeBlock(pos,false);
        }
        check(failures.isEmpty(),"retired RTG/RadGen/Wood inventory authority unchanged: "+failures);helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "steamGeneratorMenus")
    public static void turbineAndDieselMenusKeepSourceSingleSuccessfulShiftRanges(GameTestHelper helper) {
        var level=helper.getLevel();var player=FakePlayerFactory.getMinecraft(level);int index=0;
        for(var block:List.of(ModBlocks.MACHINE_TURBINE.get(),ModBlocks.MACHINE_LARGE_TURBINE.get(),ModBlocks.MACHINE_DIESEL.get())) {
            var pos=helper.absolutePos(new BlockPos(92500+index++*64,200,110000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);var host=level.getBlockEntity(pos);
            var items=host instanceof SteamTurbineBlockEntity m?m.getItems():host instanceof LegacyLargeTurbineBlockEntity m?m.getItems():((DieselGeneratorBlockEntity)host).getItems();
            var menu=((net.minecraft.world.MenuProvider)host).createMenu(1,player.getInventory(),player);int count=items.getSlots();boolean diesel=host instanceof DieselGeneratorBlockEntity;
            var cargo=new ItemStack(Items.DIRT,7);cargo.getOrCreateTag().putString("generator_shift","preserve");int first=diesel?0:4;int second=2;
            try {
                equal(count+36,menu.slots.size(),"source generator slot count");
                player.getInventory().clearContent();player.getInventory().setItem(9,cargo.copy());menu.clicked(count,0,ClickType.QUICK_MOVE,player);
                check(ItemStack.matches(cargo,items.getStackInSlot(first)),"source ordinary first Shift range accepts arbitrary stack");check(player.getInventory().getItem(9).isEmpty(),"source Shift debits once");
                items.setStackInSlot(first,cargo.copyWithCount(63));player.getInventory().setItem(9,cargo.copy());menu.quickMoveStack(player,count);
                equal(64,items.getStackInSlot(first).getCount(),"source first range fills only one free space");equal(6,player.getInventory().getItem(9).getCount(),"first successful partial range stops");check(items.getStackInSlot(second).isEmpty(),"partial successful range does not spill");
                items.setStackInSlot(first,new ItemStack(Items.STONE,64));player.getInventory().setItem(9,cargo.copy());menu.quickMoveStack(player,count);
                check(ItemStack.matches(cargo,items.getStackInSlot(second)),"failed first range falls back to next source ordinary range");
                for(int slot=0;slot<count;slot++)items.setStackInSlot(slot,ItemStack.EMPTY);player.getInventory().clearContent();items.setStackInSlot(first,cargo.copy());
                menu.clicked(first,0,ClickType.QUICK_MOVE,player);check(items.getStackInSlot(first).isEmpty(),"machine Shift recovers source ordinary contents");
                equal(7,player.getInventory().items.stream().filter(s->ItemStack.isSameItemSameTags(s,cargo)).mapToInt(ItemStack::getCount).sum(),"output to player preserves exact NBT/count");
            }finally{for(int slot=0;slot<count;slot++)items.setStackInSlot(slot,ItemStack.EMPTY);player.getInventory().clearContent();menu.setCarried(ItemStack.EMPTY);level.removeBlock(pos,false);}
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "steamGeneratorRetiredItems")
    public static void steamTurbineAndDieselSidedBatteryViewsCannotModifyRetiredInventories(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;var failures=new ArrayList<String>();
        for(var block:List.of(ModBlocks.MACHINE_TURBINE.get(),ModBlocks.MACHINE_DIESEL.get())) {
            var pos=helper.absolutePos(new BlockPos(91800+index++*64,200,110000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);
            var host=level.getBlockEntity(pos);boolean diesel=host instanceof DieselGeneratorBlockEntity;
            var items=diesel?((DieselGeneratorBlockEntity)host).getItems():((SteamTurbineBlockEntity)host).getItems();int batterySlot=diesel?2:4;
            var battery=new ItemStack(ModItems.BATTERY_REDSTONE.get());var chargeable=(com.hbm.ntm.energy.HbmChargeableItem)battery.getItem();chargeable.setCharge(battery,1L);
            var views=new ArrayList<net.minecraftforge.items.IItemHandler>();
            for(var face:Direction.values()) {
                var view=host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).orElseThrow(AssertionError::new);views.add(view);
                boolean accepts=diesel?face!=Direction.UP:face!=Direction.DOWN;int slot=diesel&&face==Direction.DOWN?1:0;items.setStackInSlot(batterySlot,ItemStack.EMPTY);
                check(view.isItemValid(slot,battery)==accepts,"source battery face legality");
                check(view.insertItem(slot,battery.copy(),false).isEmpty()==accepts,"source actual battery insertion");
                if(accepts)check(ItemStack.matches(battery,items.getStackInSlot(batterySlot)),"exact battery credit");
                check(view.extractItem(slot,1,false).isEmpty(),"partially charged battery cannot be extracted");
            }
            var full=battery.copy();chargeable.setCharge(full,chargeable.getMaxCharge(full));items.setStackInSlot(batterySlot,full);
            if(diesel){var bottom=views.get(Direction.DOWN.ordinal());equal(1,bottom.extractItem(1,1,true).getCount(),"diesel permits full battery extraction");}
            var snapshot=items.serializeNBT().copy();host.setRemoved();boolean bad=false;
            for(var view:views)for(int slot=0;slot<view.getSlots();slot++){
                bad|=view.isItemValid(slot,battery);bad|=!ItemStack.matches(battery,view.insertItem(slot,battery.copy(),true));bad|=!ItemStack.matches(battery,view.insertItem(slot,battery.copy(),false));
                bad|=!view.extractItem(slot,1,true).isEmpty();bad|=!view.extractItem(slot,1,false).isEmpty();
            }
            if(bad||!snapshot.equals(items.serializeNBT()))failures.add(block.toString());
            for(int slot=0;slot<items.getSlots();slot++)items.setStackInSlot(slot,ItemStack.EMPTY);level.removeBlock(pos,false);
        }
        check(failures.isEmpty(),"generator retired battery authority unchanged: "+failures);helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "steamGeneratorRetiredEnergy")
    public static void sevenGeneratorFamiliesCachedEnergyAndFluidUseOnlyLiveAuthority(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;
        for(var block:List.of(ModBlocks.MACHINE_TURBINE.get(),ModBlocks.MACHINE_INDUSTRIAL_TURBINE.get(),ModBlocks.MACHINE_LARGE_TURBINE.get(),
                ModBlocks.MACHINE_STEAM_ENGINE.get(),ModBlocks.MACHINE_STIRLING.get(),ModBlocks.MACHINE_COMBUSTION_ENGINE.get(),ModBlocks.MACHINE_DIESEL.get())) {
            var pos=helper.absolutePos(new BlockPos(92000+index++*64,200,110000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);
            var host=level.getBlockEntity(pos);var energy=(com.hbm.ntm.energy.HbmEnergyHandler)host;energy.setPower(100);
            var fe=host.getCapability(ForgeCapabilities.ENERGY,Direction.NORTH).orElseThrow(AssertionError::new);
            equal(0,fe.receiveEnergy(17,false),"source generator cannot receive FE");equal(7,fe.extractEnergy(7,true),"live generator output simulation");equal(100,energy.getPower(),"simulation read only");
            equal(7,fe.extractEnergy(7,false),"actual generator output");equal(93,energy.getPower(),"output shares native authority");
            var fluidViews=new ArrayList<net.minecraftforge.fluids.capability.IFluidHandler>();
            HbmFluidTank input=null;HbmFluidTank output=null;
            if(host instanceof HbmStandardFluidReceiver receiver){input=receiver.getReceivingTanks().get(0);input.setFill(0);}
            if(host instanceof HbmStandardFluidSender sender){output=sender.getSendingTanks().get(0);output.setFill(31);}
            for(var face:Direction.values())host.getCapability(ForgeCapabilities.FLUID_HANDLER,face).ifPresent(fluidViews::add);
            int outputBefore=output==null?0:output.getFill();
            var offered=input==null?net.minecraftforge.fluids.FluidStack.EMPTY:HbmFluidForgeMappings.toForge(input.getTankType(),17);
            host.setRemoved();equal(0,fe.extractEnergy(7,true),"retired generator simulation rejects");equal(0,fe.extractEnergy(7,false),"retired generator output rejects");equal(93,energy.getPower(),"retired HE unchanged");
            for(var view:fluidViews){if(!offered.isEmpty())equal(0,view.fill(offered,FluidAction.EXECUTE),"retired fuel input rejects");check(view.drain(7,FluidAction.EXECUTE).isEmpty(),"retired fluid output rejects");}
            if(input!=null)equal(0,input.getFill(),"retired fuel/input unchanged");if(output!=null){equal(outputBefore,output.getFill(),"retired output unchanged");output.setFill(0);}
            level.removeBlock(pos,false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "steamHeatexOrdering")
    public static void heatexSelectsIdentifierBeforeAllFourRemoteReceiverSubscriptions(GameTestHelper helper) {
        var level = helper.getLevel(); int index = 0;
        for (var facing : Direction.Plane.HORIZONTAL) {
            var pos = helper.absolutePos(new BlockPos(90000 + index++ * 64, 200, 110000));
            level.getChunkAt(pos); level.setBlock(pos, ModBlocks.HEATER_HEATEX.get().defaultBlockState().setValue(HorizontalMachineBlock.FACING, facing), Block.UPDATE_ALL);
            var host = (HeaterHeatexBlockEntity) level.getBlockEntity(pos);
            var rot = facing.getClockWise(); var ports = new ArrayList<BlockPos>();
            for (int forward : new int[]{-2,2}) for (int side : new int[]{-1,1}) ports.add(pos.relative(facing,forward).relative(rot,side));
            try {
                for (var type : List.of(HbmFluids.HOTOIL, HbmFluids.COOLANT_HOT)) {
                    for (var port : ports) { level.removeBlock(port,false); pipe(level,port,type); }
                    var id = new ItemStack(ModItems.FLUID_IDENTIFIER_MULTI.get()); FluidIdentifierItem.setType(id,type,true); host.getItems().setStackInSlot(0,id);
                    HeaterHeatexBlockEntity.serverTick(level,pos,host.getBlockState(),host);
                    check(host.getInputTank().getTankType()==type,"actual identifier selects new input");
                    for(var port:ports) {
                        var net=HbmFluidNodespace.getNode(level,port,type).getFluidNet();
                        check(net!=null && net.isSubscribed(host),"new identifier type is subscribed at every source port on the same tick");
                        int before=host.getInputTank().getFill(); var source=new HbmFluidTank(type,7);source.setFill(7);
                        net.addProvider(new Tanks(source)); equal(7,net.update(),"actual selected network transfers immediately");
                        equal(before+7,host.getInputTank().getFill(),"input credit exactly once");equal(0,source.getFill(),"source debit exactly once");
                    }
                    host.getInputTank().setFill(0);
                    var cooled=host.getOutputTank().getTankType();
                    for(var port:ports){level.removeBlock(port,false);pipe(level,port,cooled);}
                    for(var port:ports){
                        host.getOutputTank().setFill(7);HeaterHeatexBlockEntity.serverTick(level,pos,host.getBlockState(),host);
                        var net=HbmFluidNodespace.getNode(level,port,cooled).getFluidNet();var sink=new HbmFluidTank(cooled,7);
                        net.addReceiver(new Tanks(sink));equal(7,net.update(),"source actively provides cooled output from every remote port");
                        equal(7,sink.getFill(),"real output sink credit");equal(0,host.getOutputTank().getFill(),"real output authority debit");
                    }
                }
            } finally { host.getItems().setStackInSlot(0,ItemStack.EMPTY); for(var port:ports)level.removeBlock(port,false);level.removeBlock(pos,false); }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "steamRetainedViews")
    public static void steamEightHostsKeepSourceFluidRolesAndRejectRetiredCachedViews(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;
        for(var block:List.of(ModBlocks.MACHINE_BOILER.get(),ModBlocks.MACHINE_INDUSTRIAL_BOILER.get(),ModBlocks.MACHINE_CONDENSER.get(),
                ModBlocks.MACHINE_CONDENSER_POWERED.get(),ModBlocks.MACHINE_TOWER_SMALL.get(),ModBlocks.MACHINE_TOWER_LARGE.get(),ModBlocks.MACHINE_SOLAR_BOILER.get(),ModBlocks.HEATER_HEATEX.get())) {
            var pos=helper.absolutePos(new BlockPos(90600+index++*64,200,110000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);
            var host=(HbmFluidBlockEntity)level.getBlockEntity(pos);var receiver=(HbmStandardFluidReceiver)host;var sender=(HbmStandardFluidSender)host;
            var in=receiver.getReceivingTanks().get(0);var out=sender.getSendingTanks().get(0);in.setFill(0);out.setFill(31);
            var input=HbmFluidForgeMappings.toForge(in.getTankType(),17);var output=HbmFluidForgeMappings.toForge(out.getTankType(),7);
            var views=new ArrayList<net.minecraftforge.fluids.capability.IFluidHandler>();
            for(var face:Direction.values()) {
                check(!host.getCapability(ForgeCapabilities.ITEM_HANDLER,face).isPresent(),"source has no external item inventory");
                var cap=host.getCapability(ForgeCapabilities.FLUID_HANDLER,face);if(!cap.isPresent())continue;
                var view=cap.orElseThrow(AssertionError::new);views.add(view);
                equal(17,view.fill(input,FluidAction.SIMULATE),"live source input simulation");equal(0,in.getFill(),"simulation preserves input");
                equal(17,view.fill(input,FluidAction.EXECUTE),"live input actual credit");equal(17,in.getFill(),"same input authority");
                check(view.drain(input,FluidAction.EXECUTE).isEmpty(),"input never drains");
                equal(7,view.drain(output,FluidAction.SIMULATE).getAmount(),"live source output simulation");equal(31,out.getFill(),"simulation preserves output");
                equal(0,view.fill(output,FluidAction.EXECUTE),"output cannot be externally filled");in.setFill(0);
            }
            check(!views.isEmpty(),"source fluid view exists");
            net.minecraftforge.energy.IEnergyStorage fe=null;
            if(host instanceof PoweredCondenserBlockEntity powered){fe=host.getCapability(ForgeCapabilities.ENERGY,Direction.NORTH).orElseThrow(AssertionError::new);equal(17,fe.receiveEnergy(17,false),"powered condenser retains real FE input");equal(17,powered.getPower(),"FE credits native store");}
            else check(!host.getCapability(ForgeCapabilities.ENERGY,Direction.NORTH).isPresent(),"no invented power role");
            host.setRemoved();
            for(var view:views){equal(0,view.fill(input,FluidAction.SIMULATE),"retired fill simulation rejected");equal(0,view.fill(input,FluidAction.EXECUTE),"retired fill rejected");
                check(view.drain(output,FluidAction.EXECUTE).isEmpty() && view.drain(7,FluidAction.SIMULATE).isEmpty() && view.drain(7,FluidAction.EXECUTE).isEmpty(),"retired output rejected");}
            if(fe!=null){equal(0,fe.receiveEnergy(17,false),"retired powered condenser FE rejected");equal(17,((PoweredCondenserBlockEntity)host).getPower(),"retired HE unchanged");}
            equal(0,in.getFill(),"retired input unchanged");equal(31,out.getFill(),"retired output unchanged");in.setFill(0);out.setFill(0);level.removeBlock(pos,false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "heatexMenuControl")
    public static void heatexOrdinaryIdentifierSlotAndControlLimitsKeepSourceConversionAndHeat(GameTestHelper helper) {
        var level=helper.getLevel();var player=FakePlayerFactory.getMinecraft(level);var pos=helper.absolutePos(new BlockPos(91200,200,110000));
        level.getChunkAt(pos);level.setBlock(pos,ModBlocks.HEATER_HEATEX.get().defaultBlockState(),Block.UPDATE_ALL);var host=(HeaterHeatexBlockEntity)level.getBlockEntity(pos);
        var menu=new HeaterHeatexMenu(1,player.getInventory(),host);var cargo=new ItemStack(Items.DIRT,7);cargo.getOrCreateTag().putString("heatex","ordinary");
        try {
            menu.setCarried(cargo.copy());menu.clicked(0,0,ClickType.PICKUP,player);check(ItemStack.matches(cargo,host.getItems().getStackInSlot(0)),"ordinary source slot accepts arbitrary item");
            menu.clicked(0,0,ClickType.PICKUP,player);check(ItemStack.matches(cargo,menu.getCarried()),"manual retrieval exact");menu.setCarried(ItemStack.EMPTY);
            player.getInventory().clearContent();player.getInventory().setItem(9,cargo.copy());menu.clicked(1,0,ClickType.QUICK_MOVE,player);
            check(ItemStack.matches(cargo,host.getItems().getStackInSlot(0))&&player.getInventory().getItem(9).isEmpty(),"source Shift puts ordinary item in slot0");
            menu.quickMoveStack(player,0);check(host.getItems().getStackInSlot(0).isEmpty(),"source Shift recovers slot0");player.getInventory().clearContent();
            var config=new CompoundTag();config.putInt("toCool",0);config.putInt("delay",0);host.receiveControl(config);equal(1,host.getAmountToCool(),"source minimum cycle operations");equal(1,host.getTickDelay(),"source minimum delay");
            config.putInt("toCool",Integer.MAX_VALUE);host.receiveControl(config);equal(24000,host.getAmountToCool(),"cycle operation upper source bound");
            config.putInt("toCool",2);host.receiveControl(config);host.getInputTank().setTankType(HbmFluids.HOTOIL);host.getInputTank().setFill(7);host.getOutputTank().setTankType(HbmFluids.OIL);host.getOutputTank().setFill(0);
            HeaterHeatexBlockEntity.serverTick(level,pos,host.getBlockState(),host);equal(5,host.getInputTank().getFill(),"cycle cap consumes exactly2");equal(2,host.getOutputTank().getFill(),"conversion credits exactly2");equal(20,host.getHeatStored(),"source hot oil conversion produces20TU");
            host.useUpHeat(7);equal(13,host.getHeatStored(),"real heat consumer debits once");
            host.getInputTank().setFill(7);host.getOutputTank().setFill(23999);HeaterHeatexBlockEntity.serverTick(level,pos,host.getBlockState(),host);
            equal(6,host.getInputTank().getFill(),"output space further limits cycle");equal(24000,host.getOutputTank().getFill(),"output capacity respected");
        }finally{host.getItems().setStackInSlot(0,ItemStack.EMPTY);menu.setCarried(ItemStack.EMPTY);player.getInventory().clearContent();level.removeBlock(pos,false);}
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "steamBoilerFeedBounds")
    public static void heatBoilersKeepFirstHeatingStepFeedChangesAndSourceBlockedOutputBurstBoundary(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;
        try (var config = new CommonConfigScope()) {
            for(var block:List.of(ModBlocks.MACHINE_BOILER.get(),ModBlocks.MACHINE_INDUSTRIAL_BOILER.get())) {
                var pos=helper.absolutePos(new BlockPos(91400+index++*64,200,110000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);
                var host=(BoilerBlockEntity)level.getBlockEntity(pos);boolean industrial=block==ModBlocks.MACHINE_INDUSTRIAL_BOILER.get();
                for(var type:List.of(HbmFluids.WATER,HbmFluids.OIL,HbmFluids.AIR)) {
                    host.getFeedTank().setFill(17);host.getSteamTank().setFill(31);var before=host.getFeedTank().getTankType();host.setFeedTankType(type);
                    var trait=type.getTrait(HeatableFluidTrait.class);var step=trait.getFirstStep();
                    check(host.getFeedTank().getTankType()==type&&host.getSteamTank().getTankType()==step.producedType(),"feed selection follows first boiler heating step");
                    equal(host.getFeedTank().getMaxFill()*step.amountProduced()/step.amountRequired(),host.getSteamTank().getMaxFill(),"source output capacity scales by recipe ratio");
                    if(before!=type)equal(0,host.getFeedTank().getFill(),"changing source feed discards incompatible old fill");
                    host.getFeedTank().setFill(step.amountRequired()*3);host.getSteamTank().setFill(0);int heat=(int)Math.max(step.heatRequired()/trait.getEfficiency(HeatingType.BOILER),1)*3;
                    host.addHeat(heat);int storedHeat=host.getHeat();var preview=host.tryBoil(heat,true);
                    equal(step.amountRequired()*3,host.getFeedTank().getFill(),"boiling simulation preserves feed");equal(0,host.getSteamTank().getFill(),"simulation preserves output");equal(storedHeat,host.getHeat(),"simulation preserves heat");
                    var actual=host.tryBoil(heat,false);equal(preview.inputUsed(),actual.inputUsed(),"actual source conversion matches preview");equal(step.amountProduced()*3,host.getSteamTank().getFill(),"exact first-step output credit");
                    equal(0,host.getFeedTank().getFill(),"exact input debit");
                    host.setFeedTankType(HbmFluids.DIESEL);check(host.getFeedTank().getTankType()==type,"non-boiler identifier is rejected");
                }
                host.setFeedTankType(HbmFluids.WATER);host.getFeedTank().setFill(1);host.getSteamTank().setFill(host.getSteamTank().getMaxFill()-99);
                BoilerConfig.CAN_EXPLODE.set(false);
                check(!BoilerConfig.canExplode(),"blocked-output test disables bursting in its in-memory config");
                BoilerBlockEntity.serverTick(level,pos,host.getBlockState(),host);
                check(!host.hasExploded(),"disabled burst preserves basic boiler at sub-step output space");equal(1,host.getFeedTank().getFill(),"blocked output does not spend feed");
                BoilerConfig.CAN_EXPLODE.set(true);
                check(BoilerConfig.canExplode(),"blocked-output test enables bursting in its in-memory config");
                BoilerBlockEntity.serverTick(level,pos,host.getBlockState(),host);
                check(host.hasExploded()!=industrial,"only basic source boiler bursts when less than one output step fits");
                host.getFeedTank().setFill(0);host.getSteamTank().setFill(0);level.removeBlock(pos,false);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "steamBoilerHeatBounds")
    public static void heatBoilersAtCapacityDoNotCoolWhenTheirBelowSourceIsHotter(GameTestHelper helper) {
        var level=helper.getLevel();int index=0;
        for(var block:List.of(ModBlocks.MACHINE_BOILER.get(),ModBlocks.MACHINE_INDUSTRIAL_BOILER.get())) {
            var pos=helper.absolutePos(new BlockPos(91600+index++*64,200,110000));level.getChunkAt(pos);level.setBlock(pos,block.defaultBlockState(),Block.UPDATE_ALL);
            level.setBlock(pos.below(),ModBlocks.HEATER_FIREBOX.get().defaultBlockState(),Block.UPDATE_ALL);
            var host=(BoilerBlockEntity)level.getBlockEntity(pos);var source=(FireboxHeaterBlockEntity)level.getBlockEntity(pos.below());
            int maximum=BoilerConfig.maxHeat(block==ModBlocks.MACHINE_INDUSTRIAL_BOILER.get());host.addHeat(maximum);
            var tag=source.saveWithoutMetadata();tag.putInt("heatEnergy",maximum+10);source.load(tag);
            BoilerBlockEntity.serverTick(level,pos,host.getBlockState(),host);
            equal(maximum,host.getHeat(),"source positive-difference branch returns even when capacity leaves zero transfer");
            equal(maximum+10,source.getHeatStored(),"full receiver cannot debit below source");
            host.useUpHeat(7);tag.putInt("heatEnergy",maximum+10);source.load(tag);
            BoilerBlockEntity.serverTick(level,pos,host.getBlockState(),host);
            int pulled=(int)Math.ceil(17*BoilerConfig.diffusion());equal(maximum-7+pulled,host.getHeat(),"partial capacity borrows source diffusion once");
            equal(maximum+10-pulled,source.getHeatStored(),"actual heat transfer debits source exactly");
            level.removeBlock(pos,false);level.removeBlock(pos.below(),false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fluidDisplaySync")
    public static void fluidMachinesPublishFinalTanksAfterLateTransfersWithoutOverlayRollback(GameTestHelper helper) {
        var level = helper.getLevel();
        var blocks = List.of(ModBlocks.MACHINE_TOWER_SMALL.get(), ModBlocks.MACHINE_TOWER_LARGE.get(),
                ModBlocks.MACHINE_CONDENSER.get(), ModBlocks.MACHINE_CONDENSER_POWERED.get(),
                ModBlocks.MACHINE_TURBINE.get(), ModBlocks.MACHINE_INDUSTRIAL_TURBINE.get(), ModBlocks.MACHINE_LARGE_TURBINE.get(),
                ModBlocks.MACHINE_STEAM_ENGINE.get(), ModBlocks.MACHINE_BOILER.get(),
                ModBlocks.MACHINE_INDUSTRIAL_BOILER.get(), ModBlocks.PUMP_STEAM.get(), ModBlocks.PUMP_ELECTRIC.get());
        int index = 0;
        for (var block : blocks) {
            var pos = helper.absolutePos(new BlockPos(382000 + index++ * 32, 160, 130000));
            level.getChunkAt(pos);
            level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
            var host = (HbmFluidBlockEntity) level.getBlockEntity(pos);
            var client = (HbmFluidBlockEntity) host.getType().create(pos, host.getBlockState());
            try {
                host.getAllTanks().get(0).setFill(1000);
                if (host instanceof SmallCoolingTowerBlockEntity tower) SmallCoolingTowerBlockEntity.serverTick(level, pos, host.getBlockState(), tower);
                else if (host instanceof LargeCoolingTowerBlockEntity tower) LargeCoolingTowerBlockEntity.serverTick(level, pos, host.getBlockState(), tower);
                else if (host instanceof CondenserBlockEntity condenser) CondenserBlockEntity.serverTick(level, pos, host.getBlockState(), condenser);
                else if (host instanceof PoweredCondenserBlockEntity condenser) PoweredCondenserBlockEntity.serverTick(level, pos, host.getBlockState(), condenser);
                else if (host instanceof IndustrialSteamTurbineBlockEntity turbine) IndustrialSteamTurbineBlockEntity.serverTick(level, pos, host.getBlockState(), turbine);
                else if (host instanceof LegacyLargeTurbineBlockEntity turbine) LegacyLargeTurbineBlockEntity.serverTick(level, pos, host.getBlockState(), turbine);
                else if (host instanceof SteamTurbineBlockEntity turbine) SteamTurbineBlockEntity.serverTick(level, pos, host.getBlockState(), turbine);
                else if (host instanceof SteamEngineBlockEntity engine) SteamEngineBlockEntity.serverTick(level, pos, host.getBlockState(), engine);
                else if (host instanceof BoilerBlockEntity boiler) { boiler.addHeat(10000); BoilerBlockEntity.serverTick(level, pos, host.getBlockState(), boiler); }
                else if (host instanceof WaterPumpBlockEntity pump) WaterPumpBlockEntity.serverTick(level, pos, host.getBlockState(), pump);

                // Another machine transfers fluid after this host's own ticker.
                var state = new com.hbm.ntm.network.HbmTileBinarySyncState();
                var channel = host.getClientTileBinarySyncChannel();
                com.hbm.ntm.network.HbmFluidTileSync.schedule(host, channel, 150, state);
                for (int transfer = 0; transfer < 12; transfer++) {
                    for (var tank : host.getAllTanks()) {
                        tank.setFill(Math.min(tank.getMaxFill(), 70001 + transfer));
                    }
                    com.hbm.ntm.network.HbmFluidTileSync.schedule(host, channel, 150, state);
                }
                var frozenRuntime = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
                byte[] runtime;
                try {
                    host.serializeLegacyBufPacket(frozenRuntime);
                    runtime = new byte[frozenRuntime.readableBytes()];
                    frozenRuntime.readBytes(runtime);
                } finally {
                    frozenRuntime.release();
                }
                // No further networkPackNT call: the queued packet must still
                // include another producer's final transfer after our ticker.
                for (var tank : host.getAllTanks()) tank.setFill(Math.min(tank.getMaxFill(), 80003));
                equal(0, state.totalSent(), "fluid snapshot must wait until all late transfers finish " + block);
                com.hbm.ntm.network.HbmFluidTileSync.flush(level);
                equal(1, state.totalSent(), "many same-tick transfers publish one snapshot " + block);

                var wire = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
                try {
                    host.writeClientTileBinaryData(wire, runtime);
                    byte[] expected = new byte[wire.readableBytes()];
                    wire.getBytes(wire.readerIndex(), expected);
                    check(!state.shouldSend(expected, level.getGameTime(), 0),
                            "published payload must contain the final late-transfer tanks " + block);
                    client.handleUpdateTag(host.getUpdateTag());
                    var expectedTanks = client.inspectFluidTankSnapshot();
                    client.handleClientTileBinaryData(channel, wire);
                    equal(0, wire.readableBytes(), "fluid runtime envelope fully consumed " + block);
                    check(expectedTanks.equals(client.inspectFluidTankSnapshot()),
                            "legacy runtime packet must not roll back current tanks " + block);
                    client.handleUpdateTag(host.getUpdateTag());
                    check(expectedTanks.equals(client.inspectFluidTankSnapshot()),
                            "reversing vanilla and binary delivery must keep identical tank values " + block);
                } finally {
                    wire.release();
                }

                com.hbm.ntm.network.HbmFluidTileSync.schedule(host, channel, 150, state);
                level.removeBlock(pos, false);
                com.hbm.ntm.network.HbmFluidTileSync.flush(level);
                equal(1, state.totalSent(), "removed machines must discard queued snapshots " + block);
            } finally {
                level.removeBlock(pos, false);
                com.hbm.ntm.network.HbmFluidTileSync.flush(level);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fluidDisplaySync")
    public static void fullSpeedIndustrialTurbineAndCoolingTowerKeepFinalDisplayAndExactFluidConservation(GameTestHelper helper) {
        var level = helper.getLevel();
        var turbinePos = helper.absolutePos(new BlockPos(383000, 160, 130000));
        var towerPos = turbinePos.east(32);
        level.getChunkAt(turbinePos);
        level.getChunkAt(towerPos);
        level.setBlock(turbinePos, ModBlocks.MACHINE_INDUSTRIAL_TURBINE.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(towerPos, ModBlocks.MACHINE_TOWER_LARGE.get().defaultBlockState(), Block.UPDATE_ALL);
        var turbine = (IndustrialSteamTurbineBlockEntity) level.getBlockEntity(turbinePos);
        var tower = (LargeCoolingTowerBlockEntity) level.getBlockEntity(towerPos);
        var client = new LargeCoolingTowerBlockEntity(towerPos, tower.getBlockState());
        var trait = HbmFluids.STEAM.getTrait(com.hbm.ntm.fluid.trait.CoolableFluidTrait.class);
        long produced = 0, condensed = 0;
        try {
            for (int tick = 0; tick < 1600; tick++) {
                turbine.getInputTank().setFill(turbine.getInputTank().getMaxFill());
                // The tower runs before its steam supplier. This is precisely
                // the old empty binary sample followed by a nonempty update tag.
                LargeCoolingTowerBlockEntity.serverTick(level, towerPos, tower.getBlockState(), tower);
                condensed += tower.getThroughput();
                var runtime = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
                byte[] captured;
                try {
                    tower.serializeLegacyBufPacket(runtime);
                    captured = new byte[runtime.readableBytes()];
                    runtime.readBytes(captured);
                } finally { runtime.release(); }
                IndustrialSteamTurbineBlockEntity.serverTick(level, turbinePos, turbine.getBlockState(), turbine);
                int spent = turbine.getOutputTank().getFill();
                produced += turbine.getLastOutputProduced();
                equal(0, tower.transferFluid(HbmFluids.SPENTSTEAM, 0, spent), "tower accepts all actual turbine exhaust");
                turbine.useUpFluid(HbmFluids.SPENTSTEAM, 0, spent);
                tower.useUpFluid(HbmFluids.WATER, 0, tower.getOutputTank().getFill());
                var wire = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
                try {
                    tower.writeClientTileBinaryData(wire, captured);
                    client.handleUpdateTag(tower.getUpdateTag());
                    client.handleClientTileBinaryData(tower.getClientTileBinarySyncChannel(), wire);
                    equal(tower.getInputTank().getFill(), client.getInputTank().getFill(),
                            "late exhaust must survive the tower's older empty runtime sample at tick " + tick);
                    equal(tower.getOutputTank().getFill(), client.getOutputTank().getFill(), "drained water stays drained");
                } finally { wire.release(); }
                equal(produced, condensed + tower.getInputTank().getFill(), "exact exhaust/water conservation each tick");
                equal(turbine.getLastInputUsed() / trait.getAmountRequired() * trait.getAmountProduced(),
                        turbine.getLastOutputProduced(), "steam conversion ratio remains exact at full speed");
            }
            check(turbine.getSpin() > 0.999D, "exercise the reported full-speed operating point");
        } finally {
            level.removeBlock(turbinePos, false);
            level.removeBlock(towerPos, false);
            com.hbm.ntm.network.HbmFluidTileSync.flush(level);
        }
        helper.succeed();
    }

    /** Keep synchronous boiler overrides off the auto-saving file/watcher path. */
    private static final class CommonConfigScope implements AutoCloseable {
        private final com.electronwill.nightconfig.core.CommentedConfig previous;

        private CommonConfigScope() {
            var spec = com.hbm.ntm.config.HbmCommonConfig.SPEC;
            try {
                var field = net.minecraftforge.common.ForgeConfigSpec.class.getDeclaredField("childConfig");
                field.setAccessible(true);
                previous = (com.electronwill.nightconfig.core.CommentedConfig) field.get(spec);
            } catch (ReflectiveOperationException exception) {
                throw new AssertionError(exception);
            }
            spec.setConfig(copyConfig(previous));
        }

        @Override
        public void close() {
            com.hbm.ntm.config.HbmCommonConfig.SPEC.setConfig(previous);
        }
    }

    private static com.electronwill.nightconfig.core.CommentedConfig copyConfig(
            com.electronwill.nightconfig.core.UnmodifiableConfig source) {
        var copy = com.electronwill.nightconfig.core.CommentedConfig.inMemory();
        source.valueMap().forEach((key, value) -> copy.valueMap().put(key,
                value instanceof com.electronwill.nightconfig.core.UnmodifiableConfig nested ? copyConfig(nested) : value));
        return copy;
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fluidPortGeometry", timeoutTicks = 300)
    public static void correctedPetroAndBlastPortsTransferInAllHorizontalFacings(GameTestHelper helper) {
        boolean[] started = {false};
        helper.onEachTick(() -> {
            if (started[0] || helper.getLevel().getGameTime() % 20L != 0L) return;
            started[0] = true;
            try {
                auditCorrectedPetroAndBlastPorts(helper);
                helper.succeed();
            } catch (ReflectiveOperationException exception) {
                throw new AssertionError(exception);
            }
        });
    }

    private static void auditCorrectedPetroAndBlastPorts(GameTestHelper helper) throws ReflectiveOperationException {
        var level = helper.getLevel();
        var anchor = zirnoxTestPos(helper, 384000, 130000);
        var portsMethod = HbmFluidBlockEntity.class.getDeclaredMethod("getFluidPorts");
        portsMethod.setAccessible(true);
        int count = 0;
        for (var block : List.of(ModBlocks.MACHINE_BLAST_FURNACE.get(), ModBlocks.MACHINE_CATALYTIC_CRACKER.get(),
                ModBlocks.MACHINE_CATALYTIC_REFORMER.get())) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                var pos = anchor.offset(count++ * 40, 0, 0);
                for (int x = -16; x <= 16; x += 16) for (int z = -16; z <= 16; z += 16) level.getChunkAt(pos.offset(x, 0, z));
                for (BlockPos clear : BlockPos.betweenClosed(pos.offset(-8, -1, -8), pos.offset(8, 16, 8))) level.removeBlock(clear, false);
                var state = block.defaultBlockState().setValue(HorizontalMachineBlock.FACING, facing);
                level.setBlock(pos, state, Block.UPDATE_ALL);
                ((LegacyMultiblockPlaceable) block).completeDirectMultiblockPlacement(level, pos, state, null, ItemStack.EMPTY);
                var host = (HbmFluidBlockEntity) level.getBlockEntity(pos);
                var expected = correctedMachinePorts(host, facing);
                var actual = new java.util.HashSet<HbmFluidUtil.FluidPort>();
                for (var port : (Iterable<HbmFluidUtil.FluidPort>) portsMethod.invoke(host)) actual.add(port);
                check(actual.equals(new java.util.HashSet<>(expected)), "complete independent source port set " + block + " " + facing);
                var layout = ((com.hbm.ntm.block.LegacyVisibleMultiblockMachineBlock) block).definition().layout(state);
                try {
                    for (var port : expected) {
                        var pipePos = port.connectorPos(pos);
                        var proxyPos = pipePos.relative(port.direction().getOpposite());
                        check(!layout.containsOffset(port.offset()) && level.isEmptyBlock(pipePos), "pipe outside complete structure " + block + " " + facing + " " + port);
                        check(level.getBlockEntity(proxyPos) instanceof MultiblockDummyBlockEntity, "real fluid proxy exists " + proxyPos);
                        check(MultiblockHelper.resolveCoreBlockEntity(level, proxyPos) == host, "real proxy resolves to live core " + proxyPos);
                        var receiver = (HbmStandardFluidReceiver) host;
                        for (var input : receiver.getReceivingTanks()) {
                            for (int replacement = 0; replacement < 2; replacement++) {
                                pipe(level, pipePos, input.getTankType());
                                HbmFluidNodespace.tick(level);
                                tickCorrectedPortHost(level, host);
                                input.setFill(0);
                                var sourceTank = new HbmFluidTank(input.getTankType(), 37).withPressure(input.getPressure());
                                sourceTank.setFill(37);
                                var source = new Tanks(sourceTank);
                                var net = HbmFluidNodespace.getNode(level, pipePos, input.getTankType()).getFluidNet();
                                check(net != null && net.isValid(), "real input network " + port);
                                net.addProvider(source);
                                net.update();
                                equal(37, input.getFill(), "typed input through complete " + block + " " + facing + " " + port + " replaced=" + replacement);
                                equal(0, sourceTank.getFill(), "exact input debit");
                                net.removeProvider(source);
                                input.setFill(0);
                                level.removeBlock(pipePos, false);
                                HbmFluidNodespace.rebuildChanged(level);
                            }
                        }
                        check(MultiblockHelper.resolveCoreBlockEntity(level, proxyPos) == host, "pipe replacement preserves the structure");
                    }
                } finally {
                    for (var tank : host.getAllTanks()) tank.setFill(0);
                    for (BlockPos clear : BlockPos.betweenClosed(pos.offset(-8, -1, -8), pos.offset(8, 16, 8))) level.removeBlock(clear, false);
                }
            }
        }
    }

    private static void tickCorrectedPortHost(ServerLevel level, HbmFluidBlockEntity host) {
        if (host instanceof BlastFurnaceBlockEntity blast) BlastFurnaceBlockEntity.serverTick(level, host.getBlockPos(), host.getBlockState(), blast);
        else LegacyRemoteFluidMachineBlockEntity.serverTick(level, host.getBlockPos(), host.getBlockState(), (LegacyRemoteFluidMachineBlockEntity) host);
    }

    private static List<HbmFluidUtil.FluidPort> correctedMachinePorts(HbmFluidBlockEntity host, Direction facing) {
        // Independently translated from each old TileEntity#getPorts, including PortDef's outward step.
        if (host instanceof BlastFurnaceBlockEntity) return List.of(
                HbmFluidUtil.FluidPort.of(2, 0, 0, Direction.EAST), HbmFluidUtil.FluidPort.of(-2, 0, 0, Direction.WEST),
                HbmFluidUtil.FluidPort.of(0, 0, 2, Direction.SOUTH), HbmFluidUtil.FluidPort.of(0, 0, -2, Direction.NORTH),
                new HbmFluidUtil.FluidPort(new BlockPos(facing.getStepX() * 2, 3, facing.getStepZ() * 2), facing),
                new HbmFluidUtil.FluidPort(new BlockPos(facing.getStepX() * 2, 5, facing.getStepZ() * 2), facing),
                HbmFluidUtil.FluidPort.of(0, 7, 0, Direction.UP));
        var side = facing.getClockWise();
        int[][] positions = host instanceof CatalyticCrackerBlockEntity
                ? new int[][] {{4,1,0},{4,-2,0},{-4,1,1},{-4,-2,1},{2,3,2},{2,-4,3},{-2,3,2},{-2,-4,3}}
                : new int[][] {{2,1,0},{2,-1,0},{-2,1,1},{-2,-1,1},{0,3,2},{0,-3,3}};
        var result = new ArrayList<HbmFluidUtil.FluidPort>();
        for (int[] point : positions) {
            var direction = switch (point[2]) { case 0 -> facing; case 1 -> facing.getOpposite(); case 2 -> side; default -> side.getOpposite(); };
            result.add(new HbmFluidUtil.FluidPort(com.hbm.ntm.multiblock.LegacyMultiblockOffsets.relative(facing, side, point[0], point[1], 0), direction));
        }
        return result;
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fluidPortGeometry", timeoutTicks = 300)
    public static void paSourceAllTenPortsMatchAssembledStructureInEveryFacing(GameTestHelper helper) {
        var level = helper.getLevel();
        var block = ModBlocks.PA_SOURCE.get();
        var anchor = zirnoxTestPos(helper, 385000, 130000);
        int index = 0;
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            var pos = anchor.offset(index++ * 40, 0, 0);
            for (int x = -16; x <= 16; x += 16) for (int z = -16; z <= 16; z += 16) level.getChunkAt(pos.offset(x, 0, z));
            for (BlockPos clear : BlockPos.betweenClosed(pos.offset(-7, -3, -7), pos.offset(7, 3, 7))) level.removeBlock(clear, false);
            var state = block.defaultBlockState().setValue(HorizontalMachineBlock.FACING, facing);
            level.setBlock(pos, state, Block.UPDATE_ALL);
            ((LegacyMultiblockPlaceable) block).completeDirectMultiblockPlacement(level, pos, state, null, ItemStack.EMPTY);
            var host = (PASourceBlockEntity) level.getBlockEntity(pos);
            equal(10, host.fluidPorts().size(), "source has seven side and three bottom coolant ports");
            check(host.energyPorts().stream().map(p -> new HbmFluidUtil.FluidPort(p.offset(), p.direction())).toList().equals(host.fluidPorts()), "HE and coolant share the exact source geometry");
            equal(3, host.fluidPorts().stream().filter(p -> p.direction() == Direction.DOWN).count(), "three bottom ports point down in every horizontal facing");
            try {
                for (var port : host.fluidPorts()) {
                    var pipePos = port.connectorPos(pos);
                    var proxyPos = pipePos.relative(port.direction().getOpposite());
                    check(level.isEmptyBlock(pipePos), "source coolant connector remains outside full structure " + facing + " " + port);
                    check(level.getBlockEntity(proxyPos) instanceof MultiblockDummyBlockEntity, "source coolant port has a real proxy " + facing + " " + port);
                    check(MultiblockHelper.resolveCoreBlockEntity(level, proxyPos) == host, "source proxy resolves to its complete core");
                    var input = host.getColdCoolant();
                    for (int replacement = 0; replacement < 2; replacement++) {
                        pipe(level, pipePos, input.getTankType());
                        HbmFluidNodespace.tick(level);
                        host.serverTick();
                        input.setFill(0);
                        var sourceTank = new HbmFluidTank(input.getTankType(), 37).withPressure(input.getPressure());
                        sourceTank.setFill(37);
                        var provider = new Tanks(sourceTank);
                        var net = HbmFluidNodespace.getNode(level, pipePos, input.getTankType()).getFluidNet();
                        check(net != null && net.isValid(), "source live coolant pipe network");
                        net.addProvider(provider);
                        net.update();
                        equal(37, input.getFill(), "source real coolant received at " + facing + " " + port + " replacement=" + replacement);
                        equal(0, sourceTank.getFill(), "source exact coolant debit");
                        net.removeProvider(provider);
                        input.setFill(0);
                        level.removeBlock(pipePos, false);
                        HbmFluidNodespace.rebuildChanged(level);
                    }
                    check(MultiblockHelper.resolveCoreBlockEntity(level, proxyPos) == host, "source structure survives both pipe removals");
                }
            } finally {
                for (var tank : host.getAllTanks()) tank.setFill(0);
                for (BlockPos clear : BlockPos.betweenClosed(pos.offset(-7, -3, -7), pos.offset(7, 3, 7))) level.removeBlock(clear, false);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "remainingDysonIo", timeoutTicks = 600)
    public static void dysonFourVariantsKeepAllFacingSourceMaterialAndEnergyIo(GameTestHelper helper) {
        var level = helper.getLevel();
        var base = helper.absolutePos(new BlockPos(386000, 0, 130000)).atY(level.getMaxBuildHeight() - 56);
        int index = 0;
        for (var block : List.of(ModBlocks.DYSON_LAUNCHER.get(), ModBlocks.DYSON_RECEIVER.get(),
                ModBlocks.DYSON_CONVERTER_HE.get(), ModBlocks.DYSON_CONVERTER_TU.get())) {
            for (var facing : Direction.Plane.HORIZONTAL) {
                var pos = base.offset(index++ * 64, 0, 0);
                for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) level.getChunkAt(pos.offset(x * 16, 0, z * 16));
                for (var at : BlockPos.betweenClosed(pos.offset(-18, -3, -18), pos.offset(18, 24, 18))) level.removeBlock(at, false);
                var state = block.defaultBlockState().setValue(HorizontalMachineBlock.FACING, facing);
                var layout = block.getMultiblockLayout(state, level, pos);
                level.setBlock(pos, state, Block.UPDATE_ALL);
                block.completeDirectMultiblockPlacement(level, pos, state, null, ItemStack.EMPTY);
                var host = (com.hbm.ntm.dyson.DysonMachineBlockEntity) level.getBlockEntity(pos);
                check(host != null && MultiblockHelper.isLayoutComplete(level, pos, layout), "Dyson complete source structure " + block + " " + facing);
                var cachedItems = new ArrayList<net.minecraftforge.items.IItemHandler>();
                var cachedEnergy = new ArrayList<net.minecraftforge.energy.IEnergyStorage>();
                try {
                    for (var face : Direction.values()) {
                        check(!host.getCapability(ForgeCapabilities.FLUID_HANDLER, face).isPresent(), "no invented Dyson fluid inventory");
                        var item = host.getCapability(ForgeCapabilities.ITEM_HANDLER, face);
                        var energy = host.getCapability(ForgeCapabilities.ENERGY, face);
                        boolean launcher = block == ModBlocks.DYSON_LAUNCHER.get();
                        boolean he = block == ModBlocks.DYSON_CONVERTER_HE.get();
                        check(item.isPresent() == launcher, "only source launcher has member item automation");
                        check(energy.isPresent() == (launcher || he), "only source launcher and HE converter have electric resource IO");
                        item.ifPresent(view -> {
                            cachedItems.add(view);
                            equal(1, view.getSlots(), "source automation hides manual satellite chip");
                            equal(4, view.getSlotLimit(0), "source maximum four members per launch");
                            var offered = new ItemStack(ModItems.SWARM_MEMBER.get(), 7);
                            offered.getOrCreateTag().putString("dyson_io", "preserve");
                            host.inventory().setStackInSlot(0, ItemStack.EMPTY);
                            equal(3, view.insertItem(0, offered.copy(), true).getCount(), "source member simulation admits exactly four");
                            check(host.inventory().getStackInSlot(0).isEmpty(), "member simulation does not mutate");
                            equal(3, view.insertItem(0, offered.copy(), false).getCount(), "source member actual capacity four");
                            equal(4, host.inventory().getStackInSlot(0).getCount(), "source member count credited once");
                            check(ItemStack.isSameItemSameTags(offered, host.inventory().getStackInSlot(0)), "member NBT survives insertion");
                            var wrong = new ItemStack(Items.DIRT, 7);
                            check(ItemStack.matches(wrong, view.insertItem(0, wrong.copy(), false)), "source member filter refuses unrelated material");
                            equal(1, view.extractItem(0, 1, true).getCount(), "source member extraction simulation");
                            equal(4, host.inventory().getStackInSlot(0).getCount(), "source extraction simulation read only");
                            equal(1, view.extractItem(0, 1, false).getCount(), "source real extraction one");
                            equal(3, host.inventory().getStackInSlot(0).getCount(), "source extraction exact debit");
                            host.inventory().setStackInSlot(0, ItemStack.EMPTY);
                        });
                        energy.ifPresent(view -> {
                            cachedEnergy.add(view);
                            if (launcher) {
                                host.setPower(0);
                                equal(7, view.receiveEnergy(7, true), "launcher HE simulation admits native capacity");
                                equal(0, host.getPower(), "launcher simulation cannot charge");
                                equal(7, view.receiveEnergy(7, false), "launcher actual HE credit");
                                equal(7, host.getPower(), "launcher native/Forge authority identical");
                                equal(0, view.extractEnergy(7, false), "source launcher is input only");
                            } else {
                                host.setPower(100);
                                equal(0, view.receiveEnergy(7, false), "source HE converter is output only");
                                equal(7, view.extractEnergy(7, true), "HE converter output simulation");
                                equal(100, host.getPower(), "HE output simulation read only");
                                equal(7, view.extractEnergy(7, false), "HE converter actual output");
                                equal(93, host.getPower(), "HE converter exact native debit");
                            }
                        });
                    }
                    if (block == ModBlocks.DYSON_LAUNCHER.get() || block == ModBlocks.DYSON_CONVERTER_HE.get()) {
                        boolean launcher = block == ModBlocks.DYSON_LAUNCHER.get();
                        var side = facing.getClockWise();
                        int portCount = launcher ? 5 : 1;
                        for (int portIndex = 0; portIndex < portCount; portIndex++) {
                            var connector = launcher ? pos.relative(facing, -portIndex).relative(side, -3) : pos.relative(facing, -5);
                            var outward = launcher ? side.getOpposite() : facing.getOpposite();
                            var proxy = connector.relative(outward.getOpposite());
                            check(!layout.containsOffset(connector.subtract(pos)) && level.isEmptyBlock(connector), "source electric connector is outside actual Dyson structure");
                            check(level.getBlockEntity(proxy) instanceof MultiblockDummyBlockEntity && MultiblockHelper.resolveCoreBlockEntity(level, proxy) == host, "source electric connector has a live power proxy");
                            for (int replacement = 0; replacement < 2; replacement++) {
                                level.setBlock(connector, ModBlocks.RED_CABLE.get().defaultBlockState(), Block.UPDATE_ALL);
                                ((com.hbm.ntm.energy.HbmEnergyNodeHost) level.getBlockEntity(connector)).refreshEnergyNode();
                                com.hbm.ntm.energy.HbmEnergyNodespace.tick(level);
                                host.setPower(launcher ? 0 : 503); host.tick();
                                var net = com.hbm.ntm.energy.HbmEnergyUtil.getPowerNet(level, connector);
                                check(net != null && net.isValid(), "source actual Dyson cable network exists after replacement");
                                var endpoint = new com.hbm.ntm.energy.HbmEnergyStorage(1000);
                                if (launcher) { endpoint.setPower(503); net.addProvider(endpoint); }
                                else net.addReceiver(endpoint);
                                equal(503, net.update(), "source actual Dyson cable transfers exact native amount " + block + " " + facing + " replacement=" + replacement);
                                equal(launcher ? 503 : 0, host.getPower(), "Dyson real cable debit/credit owns one buffer");
                                equal(launcher ? 0 : 503, endpoint.getPower(), "real adjacent endpoint exact opposite debit/credit");
                                if (launcher) net.removeProvider(endpoint); else net.removeReceiver(endpoint);
                                level.removeBlock(connector, false);
                                com.hbm.ntm.energy.HbmEnergyNodespace.tick(level);
                            }
                        }
                    }
                    if (block == ModBlocks.DYSON_LAUNCHER.get()) {
                        var rear = pos.relative(facing, -9);
                        check(!layout.containsOffset(rear.subtract(pos)), "source rear item pull is outside launcher structure");
                        level.setBlock(rear, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
                        var source = (net.minecraft.world.level.block.entity.ChestBlockEntity) level.getBlockEntity(rear);
                        var members = new ItemStack(ModItems.SWARM_MEMBER.get(), 5);
                        members.getOrCreateTag().putString("dyson_pull", "preserve");
                        source.setItem(0, new ItemStack(Items.DIRT, 5)); source.setItem(1, members.copy());
                        host.inventory().setStackInSlot(0, ItemStack.EMPTY); host.setPower(0);
                        for (int tick = 0; tick < 4; tick++) {
                            host.tick();
                            equal(tick + 1, host.inventory().getStackInSlot(0).getCount(), "source rear pull transfers one member per tick");
                            equal(4 - tick, source.getItem(1).getCount(), "source rear inventory debited once per member");
                        }
                        host.tick(); equal(4, host.inventory().getStackInSlot(0).getCount(), "full four-member launcher stops pulling");
                        equal(1, source.getItem(1).getCount(), "blocked rear pull preserves remaining source member");
                        equal(5, source.getItem(0).getCount(), "unrelated source inventory unchanged");
                        check(ItemStack.isSameItemSameTags(members, host.inventory().getStackInSlot(0)), "rear pull preserves source member NBT");
                        level.removeBlock(rear, false);
                    }
                    if (block == ModBlocks.DYSON_CONVERTER_HE.get() || block == ModBlocks.DYSON_CONVERTER_TU.get()) {
                        int intake = block == ModBlocks.DYSON_CONVERTER_HE.get() ? 4 : 6;
                        check(!host.provideEnergy(pos.above(), 503), "source beam rejects wrong intake cell");
                        check(host.provideEnergy(pos.relative(facing, intake).above(), 503), "source beam accepts correct facing-relative intake");
                        if (intake == 4) equal(503, host.getPower(), "source HE beam credits transient authority");
                        else { equal(503, host.getHeatStored(), "source TU beam credits thermal authority"); host.useUpHeat(7); equal(496, host.getHeatStored(), "source thermal consumer exact debit"); }
                    }
                    var itemBefore = host.inventory().serializeNBT().copy(); long heBefore = host.getPower();
                    host.setRemoved();
                    for (var view : cachedItems) {
                        var offered = new ItemStack(ModItems.SWARM_MEMBER.get(), 1);
                        check(ItemStack.matches(offered, view.insertItem(0, offered.copy(), true)) && ItemStack.matches(offered, view.insertItem(0, offered.copy(), false)), "retired launcher cached material input refuses");
                        check(view.extractItem(0, 1, true).isEmpty() && view.extractItem(0, 1, false).isEmpty(), "retired launcher cached output refuses");
                    }
                    for (var view : cachedEnergy) {
                        equal(0, view.receiveEnergy(7, true), "retired Dyson FE input simulation refuses");
                        equal(0, view.receiveEnergy(7, false), "retired Dyson FE input refuses");
                        equal(0, view.extractEnergy(7, true), "retired Dyson FE output simulation refuses");
                        equal(0, view.extractEnergy(7, false), "retired Dyson FE output refuses");
                    }
                    check(itemBefore.equals(host.inventory().serializeNBT()), "retired Dyson inventory authority unchanged");
                    equal(heBefore, host.getPower(), "retired Dyson electric authority unchanged");
                } finally {
                    for (var offset : layout.offsets()) level.removeBlock(pos.offset(offset), false);
                    level.removeBlock(pos, false);
                }
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "remainingSteamCapabilityRevival", timeoutTicks = 400)
    public static void remainingSteamExternalViewsRetireOldObjectsAndReopenAfterRevival(GameTestHelper helper) {
        var level = helper.getLevel(); int index = 0; var failures = new ArrayList<String>();
        for (var block : List.of(ModBlocks.MACHINE_TURBINE.get(), ModBlocks.MACHINE_REFINERY.get(),
                ModBlocks.MACHINE_COKER.get(), ModBlocks.MACHINE_PYROOVEN.get(), ModBlocks.MACHINE_DIESEL.get(),
                ModBlocks.REACTOR_RESEARCH.get(), ModBlocks.REACTOR_ZIRNOX.get(), ModBlocks.WATZ.get(), ModBlocks.ICF.get(),
                ModBlocks.MACHINE_AUTOCRAFTER.get(), ModBlocks.MACHINE_RADGEN.get(), ModBlocks.MACHINE_WOOD_BURNER.get(),
                ModBlocks.MACHINE_RTG_GREY.get(), ModBlocks.MACHINE_ANNIHILATOR.get(), ModBlocks.MACHINE_PRECASS.get(),
                ModBlocks.MACHINE_PUREX.get(), ModBlocks.DYSON_LAUNCHER.get(), ModBlocks.PUMP_ELECTRIC.get(),
                ModBlocks.MACHINE_STIRLING.get(), ModBlocks.MACHINE_STIRLING_STEEL.get(), ModBlocks.MACHINE_STIRLING_CREATIVE.get(),
                ModBlocks.MACHINE_GASFLARE.get(), ModBlocks.MACHINE_COMBUSTION_ENGINE.get(),
                ModBlocks.RBMK_STORAGE.get(), ModBlocks.RBMK_OUTGASSER.get(), ModBlocks.RBMK_CONTROL.get(), ModBlocks.RBMK_AUTOLOADER.get(),
                ModBlocks.MACHINE_LARGE_TURBINE.get(), ModBlocks.MACHINE_HYDROTREATER.get(),
                ModBlocks.MACHINE_COMPRESSOR.get(), ModBlocks.MACHINE_COMPRESSOR_COMPACT.get(),
                ModBlocks.MACHINE_CONTROLLER.get(), ModBlocks.HEATER_HEATEX.get(),
                ModBlocks.MACHINE_TURBOFAN.get(), ModBlocks.MACHINE_TURBINEGAS.get())) {
            var pos = helper.absolutePos(new BlockPos(388000 + index++ * 32, 0, 130000)).atY(level.getMaxBuildHeight() - 48);
            for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.getChunkAt(pos.offset(x * 16, 0, z * 16));
            level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
            if (block instanceof LegacyMultiblockPlaceable placeable) placeable.completeDirectMultiblockPlacement(level, pos, level.getBlockState(pos), null, ItemStack.EMPTY);
            var host = level.getBlockEntity(pos);
            var itemViews = new ArrayList<net.minecraftforge.items.IItemHandler>();
            var itemFaces = new ArrayList<Direction>();
            var powerViews = new ArrayList<net.minecraftforge.energy.IEnergyStorage>();
            var powerFaces = new ArrayList<Direction>();
            for (var face : Direction.values()) {
                host.getCapability(ForgeCapabilities.ITEM_HANDLER, face).ifPresent(view -> { itemViews.add(view); itemFaces.add(face); });
                host.getCapability(ForgeCapabilities.ENERGY, face).ifPresent(view -> { powerViews.add(view); powerFaces.add(face); });
            }
            int internalSlots = host.getCapability(ForgeCapabilities.ITEM_HANDLER, null)
                    .map(net.minecraftforge.items.IItemHandler::getSlots).orElse(-1);
            try {
                host.invalidateCaps();
                var cargoBefore = host.saveWithoutMetadata();
                for (var view : itemViews) {
                    for (int slot = 0; slot < view.getSlots(); slot++) {
                        var cargo = new ItemStack(Items.DIRT, 7);
                        if (!ItemStack.matches(cargo, view.insertItem(slot, cargo.copy(), true))
                                || !ItemStack.matches(cargo, view.insertItem(slot, cargo.copy(), false))
                                || !view.extractItem(slot, 7, true).isEmpty() || !view.extractItem(slot, 7, false).isEmpty()) {
                            failures.add(block + " cached item still usable after invalidate slot=" + slot); break;
                        }
                    }
                }
                for (var view : powerViews) if (view.receiveEnergy(7, true) != 0 || view.extractEnergy(7, true) != 0)
                    failures.add(block + " cached FE still usable after invalidate");
                if (!cargoBefore.equals(host.saveWithoutMetadata())) failures.add(block + " invalidated view changed resources");
                host.reviveCaps();
                if (internalSlots >= 0 && host.getCapability(ForgeCapabilities.ITEM_HANDLER, null)
                        .map(net.minecraftforge.items.IItemHandler::getSlots).orElse(-1) != internalSlots)
                    failures.add(block + " internal/menu publication did not reopen with its original slots");
                for (var face : itemFaces) if (!host.getCapability(ForgeCapabilities.ITEM_HANDLER, face).isPresent())
                    failures.add(block + " item capability not republished on " + face);
                for (var face : powerFaces) if (!host.getCapability(ForgeCapabilities.ENERGY, face).isPresent())
                    failures.add(block + " FE capability not republished on " + face);
                var afterRevival = host.saveWithoutMetadata();
                for (var view : itemViews) for (int slot = 0; slot < view.getSlots(); slot++) {
                    var cargo = new ItemStack(Items.DIRT, 7);
                    if (!ItemStack.matches(cargo, view.insertItem(slot, cargo.copy(), false))
                            || !view.extractItem(slot, 7, false).isEmpty()) {
                        failures.add(block + " original item view revived with its owner slot=" + slot); break;
                    }
                }
                for (var view : powerViews) if (view.receiveEnergy(7, true) != 0 || view.extractEnergy(7, true) != 0)
                    failures.add(block + " original FE view revived with its owner");
                if (!afterRevival.equals(host.saveWithoutMetadata())) failures.add(block + " old revived view changed resources");
            } finally { level.removeBlock(pos, false); }
        }
        check(failures.isEmpty(), "Steam lane external capability lifecycle: " + failures);
        helper.succeed();
    }

    private static void pipe(ServerLevel level,BlockPos pos,FluidType type){level.getChunkAt(pos);level.setBlock(pos,ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState(),Block.UPDATE_ALL);((FluidPipeBlockEntity)level.getBlockEntity(pos)).setFluidType(type);HbmFluidNodespace.rebuildChanged(level);}
    private static final class Tanks implements HbmStandardFluidSender,HbmStandardFluidReceiver {private final List<HbmFluidTank> tanks;private Tanks(HbmFluidTank tank){tanks=List.of(tank);}public List<HbmFluidTank> getSendingTanks(){return tanks;}public List<HbmFluidTank> getReceivingTanks(){return tanks;}public List<HbmFluidTank> getAllTanks(){return tanks;}}
    private static void equal(long expected,long actual,String message){if(expected!=actual)throw new AssertionError(message+": expected "+expected+", got "+actual);}
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
}
