package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.HbmEnergyNodeBlock;
import com.hbm.ntm.block.HorizontalMachineBlock;
import com.hbm.ntm.block.LegacyConnectorBlock;
import com.hbm.ntm.block.MachineBatterySocketBlock;
import com.hbm.ntm.block.PoweredRedCableBlock;
import com.hbm.ntm.blockentity.BatteryReddBlockEntity;
import com.hbm.ntm.blockentity.HbmEnergyNodeBlockEntity;
import com.hbm.ntm.blockentity.MachineBatteryBlockEntity;
import com.hbm.ntm.blockentity.MachineBatterySocketBlockEntity;
import com.hbm.ntm.energy.HbmChargeableItem;
import com.hbm.ntm.energy.HbmEnergyNodespace;
import com.hbm.ntm.energy.HbmEnergyNode;
import com.hbm.ntm.energy.HbmEnergyConnector;
import com.hbm.ntm.energy.HbmEnergyStorage;
import com.hbm.ntm.energy.HbmEnergyUtil;
import com.hbm.ntm.energy.HbmPowerNet;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.ChunkPos;
import com.hbm.ntm.uninos.HbmNetworkNode.NodeConnection;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.EnergyStorage;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;

@PrefixGameTestTemplate(false)
public final class ForgeEnergyCableGameTests {
    private static final int RATE = 37;

    private ForgeEnergyCableGameTests() {
    }

    public static void register(RegisterGameTestsEvent event) {
        event.register(ForgeEnergyCableGameTests.class);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "feCables")
    public static void forgeEnergyCableVariantsFeedSidedInputs(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(6, 4, 6));
        Sink sink = install(level, pos.east(), Direction.WEST);
        Sink wrongFace = install(level, pos.north(), Direction.NORTH);
        Sink outputOnly = install(level, pos.south(), Direction.NORTH);
        outputOnly.storage.makeOutputOnly();
        for (Block block : List.of(ModBlocks.RED_CABLE.get(), ModBlocks.RED_CABLE_CLASSIC.get(),
                ModBlocks.RED_CABLE_BOX.get(), ModBlocks.RED_CABLE_PAINTABLE.get(), ModBlocks.RED_CABLE_GAUGE.get(),
                ModBlocks.RED_WIRE_COATED.get(), ModBlocks.CABLE_SWITCH.get(), ModBlocks.CABLE_DETECTOR.get())) {
            BlockState state = block.defaultBlockState();
            if (block instanceof PoweredRedCableBlock) {
                level.setBlock(pos, state, Block.UPDATE_ALL);
                var closed = (HbmEnergyNodeBlockEntity) level.getBlockEntity(pos);
                HbmEnergyNodeBlockEntity.serverTick(level, pos, state, closed);
                check(closed.getEnergyNode() == null, "inactive conductor " + block);
                check(!closed.getCapability(ForgeCapabilities.ENERGY, Direction.SOUTH).isPresent(),
                        "inactive conductor has no Forge inlet " + block);
                level.removeBlock(pos, false);
                state = state.setValue(PoweredRedCableBlock.ACTIVE, true);
            }
            int before = sink.stored();
            HbmPowerNet net = attach(level, pos, state);
            if (!(block instanceof PoweredRedCableBlock)) {
                check(level.getBlockState(pos).getValue(HbmEnergyNodeBlock.EAST), "input arm " + block);
                check(!level.getBlockState(pos).getValue(HbmEnergyNodeBlock.NORTH), "wrong face arm " + block);
                check(level.getBlockState(pos).getValue(HbmEnergyNodeBlock.SOUTH), "output-only arm " + block);
            }
            check(net.getReceiverCount() == 1, "only the sided input joins " + block);
            check(net.getProviderCount() == 0 && net.update() == 0, "no extraction without native demand " + block);
            HbmEnergyStorage source = new HbmEnergyStorage(100);
            source.setPower(100);
            net.addProvider(source);
            check(net.update() == RATE && net.getEnergyTracker() == RATE, "tracked transfer " + block);
            check(source.getPower() == 100 - RATE && sink.stored() == before + RATE, "exact debit " + block);
            check(wrongFace.stored() == 0, "wrong face " + block);
            check(outputOnly.stored() == 100 && outputOnly.storage.writes == 0, "output-only storage untouched " + block);
            net.removeProvider(source);
            HbmEnergyStorage load = new HbmEnergyStorage(100, RATE, 0);
            net.addReceiver(load);
            check(net.update() == RATE && load.getPower() == RATE && outputOnly.stored() == 100 - RATE
                    && sink.stored() == before + RATE, "external supply serves only native demand " + block);
            outputOnly.storage.setStored(100);
            level.removeBlock(pos, false);
            check(!net.isValid() && net.update() == 0, "removed conductor " + block);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "feCables")
    public static void forgeEnergyPushSharesNativeDemandAcrossCableFaces(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        HbmPowerNet net = attach(level, pos, ModBlocks.RED_CABLE.get().defaultBlockState());
        var cable = (HbmEnergyNodeBlockEntity) level.getBlockEntity(pos);
        var eastCap = cable.getCapability(ForgeCapabilities.ENERGY, Direction.EAST);
        IEnergyStorage east = eastCap.orElseThrow(AssertionError::new);
        IEnergyStorage west = cable.getCapability(ForgeCapabilities.ENERGY, Direction.WEST)
                .orElseThrow(AssertionError::new);
        check(east.canReceive() && !east.canExtract() && east.extractEnergy(100, false) == 0
                && east.receiveEnergy(100, false) == 0, "a cable does not store power");
        HbmEnergyStorage load = new HbmEnergyStorage(RATE + 7, RATE, 0);
        net.addReceiver(load);
        HbmEnergyStorage provider = new HbmEnergyStorage(100);
        provider.setPower(100);
        check(HbmEnergyUtil.pushToNeighbor(level, pos.east(), Direction.WEST, provider, RATE) == 0
                && provider.getPower() == 100, "native helpers cannot inject through a cable's Forge view");
        check(east.receiveEnergy(100, true) == RATE && west.receiveEnergy(100, true) == RATE
                && load.getPower() == 0 && net.getEnergyTracker() == 0, "simulation reserves no power");
        check(east.receiveEnergy(9, false) == 9 && west.receiveEnergy(100, false) == RATE - 9
                && east.receiveEnergy(1, false) == 0 && load.getPower() == RATE,
                "all inputs share the receiver's rate");
        check(net.update() == 0 && west.receiveEnergy(100, false) == 7 && east.receiveEnergy(100, true) == 0
                && net.getEnergyTracker() == RATE + 7 && load.getPower() == RATE + 7, "the final gap limits input");
        load.setPower(0);
        level.removeBlock(pos, false);
        check(!eastCap.isPresent() && !east.canReceive() && west.receiveEnergy(100, false) == 0
                && load.getPower() == 0, "removed cable cannot receive through cached views");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "feCables")
    public static void forgeEnergyPullStopsAtNativeDemand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink source = install(level, pos.east(), Direction.WEST);
        source.storage.makeOutputOnly();
        Sink external = install(level, pos.west(), Direction.EAST);
        HbmPowerNet net = attach(level, pos, ModBlocks.RED_CABLE.get().defaultBlockState());
        HbmEnergyStorage buffer = new HbmEnergyStorage(100);
        net.addReceiver(buffer);
        net.addProvider(buffer);
        check(net.update() == 0 && source.storage.probes == 0 && external.stored() == 0 && buffer.getPower() == 0,
                "neither external sinks nor native providers trigger an import");
        HbmEnergyStorage load = new HbmEnergyStorage(RATE + 7, RATE, 0);
        net.addReceiver(load);
        int queries = source.queries;
        check(net.update() == RATE && load.getPower() == RATE && source.stored() == 100 - RATE,
                "output-only source supplies native demand");
        check(net.update() == 7 && load.getPower() == RATE + 7 && source.stored() == 100 - RATE - 7,
                "the cable extracts only the remaining gap");
        int probes = source.storage.probes;
        for (int i = 0; i < 64; i++) check(net.update() == 0, "full network is idle");
        check(source.queries == queries && source.storage.probes == probes && source.storage.extractions == 2
                && external.stored() == 0 && buffer.getPower() == 0, "no repeated probes or writes at capacity");
        load.setPower(0);
        source.storage.executionLimit = 5;
        check(net.update() == 5 && load.getPower() == 5 && source.stored() == 100 - RATE - 12
                && net.getEnergyTracker() == RATE + 12, "short execution credits only the extracted amount");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "feCables")
    public static void forgeEnergyBidirectionalFacePrefersNativeSupply(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink store = install(level, pos.east(), Direction.WEST);
        store.storage.makeBidirectional();
        HbmPowerNet net = attach(level, pos, ModBlocks.RED_CABLE.get().defaultBlockState());
        HbmEnergyStorage nativeSource = new HbmEnergyStorage(20);
        HbmEnergyStorage load = new HbmEnergyStorage(100, RATE, 0);
        nativeSource.setPower(20);
        net.addProvider(nativeSource);
        net.addReceiver(load);
        check(net.receiveFromCable(100, false) == 0, "native supply wins before the first settlement");
        check(net.update() == 20 && nativeSource.getPower() == 0 && store.stored() == 110
                && load.getPower() == 10 && store.storage.probes == 0,
                "even partial native supply sends power to the bidirectional input");
        check(net.update() == RATE && load.getPower() == 10 + RATE && store.stored() == 110 - RATE
                && store.storage.writes == 1 && store.storage.extractions == 1,
                "an empty native provider allows demand-driven import");
        check(net.receiveFromCable(100, false) == 0, "push cannot exceed the rate already filled by pull");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "feCables")
    public static void forgeEnergyMultipleSourcesShareOneNativeBudget(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink east = install(level, pos.east(), Direction.WEST);
        Sink west = install(level, pos.west(), Direction.EAST);
        east.storage.makeOutputOnly();
        west.storage.makeOutputOnly();
        HbmPowerNet net = attach(level, pos, ModBlocks.RED_CABLE.get().defaultBlockState());
        HbmEnergyStorage high = new HbmEnergyStorage(10) {
            @Override public ConnectionPriority getPriority() { return ConnectionPriority.HIGH; }
        };
        HbmEnergyStorage first = new HbmEnergyStorage(100);
        HbmEnergyStorage second = new HbmEnergyStorage(100);
        net.addReceiver(high);
        net.addReceiver(first);
        net.addReceiver(second);
        check(net.update() == 74 && high.getPower() == 10 && first.getPower() == 32 && second.getPower() == 32
                && east.stored() == 63 && west.stored() == 63, "two inputs share one priority settlement");
        east.storage.setStored(0);
        west.storage.setStored(1);
        check(net.update() == 1 && first.getPower() + second.getPower() == 65 && west.stored() == 0
                && net.getEnergyTracker() == 75, "one FE survives proportional rounding");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "feCables")
    public static void forgeEnergyPullRechecksCallbacks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink store = install(level, pos.east(), Direction.WEST);
        store.storage.makeBidirectional();
        HbmPowerNet net = attach(level, pos, ModBlocks.RED_CABLE.get().defaultBlockState());
        HbmEnergyStorage load = new HbmEnergyStorage(100, RATE, 0);
        net.addReceiver(load);
        store.storage.onProbe = () -> net.removeReceiver(load);
        check(net.update() == 0 && store.storage.extractions == 0, "retired demand cancels extraction");
        net.addReceiver(load);
        store.storage.onProbe = null;
        store.storage.onExtract = () -> {
            check(net.update() == 0 && net.receiveFromCable(RATE, false) == 0, "nested settlement blocked");
            net.removeReceiver(load);
        };
        check(net.update() == 0 && store.stored() == 100 && store.storage.extractions == 1
                && load.getPower() == 0 && net.getEnergyTracker() == 0, "interrupted bidirectional transfer refunded");
        net.addReceiver(load);
        store.storage.onExtract = null;
        store.storage.makeOutputOnly();
        store.storage.onExtract = () -> net.removeReceiver(load);
        check(net.update() == 0 && net.update() == 0 && store.stored() == 100 - RATE, "one interrupted debit");
        store.storage.onExtract = null;
        net.addReceiver(load);
        check(net.update() == RATE && load.getPower() == RATE && store.storage.extractions == 2
                && net.getEnergyTracker() == RATE, "a refused refund is retried before any further extraction");
        store.storage.onProbe = store.cap::invalidate;
        check(net.update() == 0 && store.storage.extractions == 2 && store.stored() == 100 - RATE && load.getPower() == RATE,
                "retiring a source during simulation cancels the debit");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "feCables")
    public static void forgeEnergyDisplayUpdatesPreserveCableNetwork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink east = install(level, pos.east(), Direction.WEST);
        Sink west = install(level, pos.west(), Direction.EAST);
        HbmPowerNet net = attach(level, pos, ModBlocks.RED_CABLE.get().defaultBlockState());
        var cable = (HbmEnergyNodeBlockEntity) level.getBlockEntity(pos);
        HbmEnergyStorage source = new HbmEnergyStorage(4 * RATE);
        source.setPower(4 * RATE);
        net.addProvider(source);
        for (Sink sink : List.of(east, west)) {
            sink.storage.onReceive = () -> level.setBlockAndUpdate(sink.getBlockPos(),
                    sink.getBlockState().cycle(BlockStateProperties.OPEN));
        }
        for (int pass = 1; pass <= 2; pass++) {
            check(net.update() == 2 * RATE && east.stored() == pass * RATE && west.stored() == pass * RATE
                    && source.getPower() == (4 - 2 * pass) * RATE, "both FE displays can change during receipt");
            HbmEnergyNodeBlockEntity.serverTick(level, pos, cable.getBlockState(), cable);
            check(net.isValid() && cable.getEnergyNode().getPowerNet() == net && net.getReceiverCount() == 2
                    && net.isProvider(source), "FE display changes must not destroy cable subscriptions");
        }
        level.removeBlock(pos.east(), false);
        check(!net.isValid(), "actual removal still refreshes the cable graph");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "feCables")
    public static void forgeEnergySimulationCanRetireCableInputs(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (int mode = 0; mode < 3; mode++) {
            BlockPos pos = helper.absolutePos(new BlockPos(5 + mode * 4, 4, 6));
            Sink east = install(level, pos.east(), Direction.WEST);
            Sink west = install(level, pos.west(), Direction.EAST);
            HbmPowerNet net = attach(level, pos, ModBlocks.RED_CABLE.get().defaultBlockState());
            HbmEnergyStorage source = new HbmEnergyStorage(100);
            source.setPower(100);
            net.addProvider(source);
            // A simulated input may synchronously close or remove its conductor.
            // Either entry can be visited first in the subscriber HashMap.
            east.storage.onSimulate = west.storage.onSimulate = () -> level.removeBlock(pos, false);
            // Diagnostics use the same live receiver objects and must tolerate
            // the exact callback without traversing a mutating HashMap.
            long moved;
            if (mode == 2) {
                net.createDebugSnapshot();
                moved = 0;
            } else {
                moved = mode == 1 ? 100 - net.sendPowerDiode(100) : net.update();
            }
            check(moved == 0 && source.getPower() == 100 && east.stored() == 0 && west.stored() == 0
                    && east.storage.writes == 0 && west.storage.writes == 0,
                    "retired FE inputs cannot commit a stale simulation or break subscriber iteration");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "feRemoteOrigin", timeoutTicks = 700)
    public static void forgeEnergyRemoteInputWaitsForItsOriginChunk(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos anchor = helper.absolutePos(new BlockPos(385472, 0, 145600));
        BlockPos target = new BlockPos((anchor.getX() & ~15) + 15, level.getMaxBuildHeight() - 32,
                (anchor.getZ() & ~15) + 8);
        BlockPos origin = target.east().south(3);
        ChunkPos chunk = new ChunkPos(target);
        HbmEnergyNode node = HbmEnergyNode.withConnectionPoints(Set.of(origin),
                Set.of(new NodeConnection(target, Direction.EAST)));
        HbmEnergyConnector host = new HbmEnergyConnector() {};
        HbmPowerNet net = new HbmPowerNet(0);
        net.joinLink(node);
        HbmEnergyStorage source = new HbmEnergyStorage(200);
        source.setPower(200);
        net.addProvider(source);
        level.setChunkForced(chunk.x - 2, chunk.z, true);
        Runnable release = () -> {
            level.setChunkForced(chunk.x - 2, chunk.z, false);
            level.setChunkForced(chunk.x + 1, chunk.z, false);
        };
        level.getChunkAt(target);
        level.getChunkAt(origin);
        Sink sink = install(level, target, Direction.WEST);
        node.refreshExternalInputs(level, host, true, false);
        check(net.update() == RATE && sink.stored() == RATE, "complete remote FE input receives initially");
        class Border { int missing; long restored; }
        Border border = new Border();
        helper.runAfterDelay(650, () -> { release.run(); helper.fail("remote FE origin did not unload"); });
        helper.onEachTick(() -> {
            try {
                if (border.restored == 0L) {
                    if (level.getChunkSource().getChunkNow(chunk.x + 1, chunk.z) != null) return;
                    node.refreshExternalInputs(level, host, true, false);
                    check(net.update() == 0 && source.getPower() == 200 - RATE && sink.stored() == RATE,
                            "loaded FE target cannot receive from an unavailable remote origin");
                    check(level.getChunkSource().getChunkNow(chunk.x + 1, chunk.z) == null,
                            "remote FE checks do not load the origin chunk");
                    if (++border.missing < 23) return;
                    level.setChunkForced(chunk.x + 1, chunk.z, true);
                    level.getChunkAt(origin);
                    border.restored = level.getGameTime();
                    return;
                }
                node.refreshExternalInputs(level, host, true, false);
                if (net.getReceiverCount() == 0) {
                    check(level.getGameTime() - border.restored <= 20, "origin reload restores the FE input promptly");
                    return;
                }
                check(net.update() == RATE && sink.stored() == 2 * RATE && source.getPower() == 200 - 2 * RATE,
                        "remote FE connection resumes exactly once");
                net.destroy();
                level.removeBlock(target, false);
                release.run();
                helper.succeed();
            } catch (RuntimeException | AssertionError failure) {
                release.run();
                throw failure;
            }
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "feCables")
    public static void forgeEnergyDirectSimulationRetiresItsOffer(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink east = install(level, pos.east(), Direction.WEST);
        HbmEnergyStorage source = new HbmEnergyStorage(RATE);
        source.setPower(RATE);
        east.storage.onSimulate = east.cap::invalidate;
        check(HbmEnergyUtil.tryProvideToNeighbor(level, pos, Direction.EAST, source) == 0
                && source.getPower() == RATE && east.stored() == 0 && east.storage.writes == 0,
                "invalidating a direct FE capability during simulation cancels its pending write");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "feCables")
    public static void forgeEnergyCallbacksCannotSpendPendingSupplyTwice(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink east = install(level, pos.east(), Direction.WEST);
        Sink north = install(level, pos.north(), Direction.SOUTH);
        HbmEnergyStorage source = new HbmEnergyStorage(RATE);
        source.setPower(RATE);
        east.storage.onReceive = () -> check(
                HbmEnergyUtil.tryProvideToNeighbor(level, pos, Direction.NORTH, source) == 0,
                "nested direct output cannot reuse the outer output's pending debit");
        check(HbmEnergyUtil.tryProvideToNeighbor(level, pos, Direction.EAST, source) == RATE
                && source.getPower() == 0 && east.stored() == RATE && north.stored() == 0,
                "one source inventory funds only one committed transfer");
        east.storage.onReceive = null;
        source.setPower(RATE);
        check(HbmEnergyUtil.tryProvideToNeighbor(level, pos, Direction.NORTH, source) == RATE
                && north.stored() == RATE && source.getPower() == 0,
                "the same source is available again once the outer debit completes");
        for (boolean remote : List.of(false, true)) {
            source.setPower(RATE);
            east.storage.onReceive = () -> check(
                    HbmEnergyUtil.tryProvideToNeighbor(level, pos, Direction.NORTH, source) == 0,
                    "explicit Forge output also holds the same pending source");
            long sent = remote ? HbmEnergyUtil.pushForgeEnergyToPort(level, pos,
                    HbmEnergyUtil.EnergyPort.of(1, 0, 0, Direction.EAST), source, RATE)
                    : HbmEnergyUtil.pushToNeighbor(level, pos, Direction.EAST, source, RATE);
            check(sent == RATE && source.getPower() == 0 && north.stored() == RATE,
                    "explicit direct and port Forge output share the same debit guard");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "feCables")
    public static void forgeEnergyNetworkCallbacksShareThePendingDebit(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink east = install(level, pos.east(), Direction.WEST);
        HbmPowerNet net = attach(level, pos, ModBlocks.RED_CABLE.get().defaultBlockState());
        // The second target is a direct machine port, not a subscriber to this cable.
        BlockPos origin = pos.south(4);
        Sink direct = install(level, origin.east(), Direction.WEST);
        HbmEnergyStorage source = new HbmEnergyStorage(RATE);
        source.setPower(RATE);
        net.addProvider(source);
        east.storage.onReceive = () -> {
            check(net.update() == 0, "the receiving network cannot settle its pending offer again");
            check(HbmEnergyUtil.tryProvideToNeighbor(level, origin, Direction.EAST, source) == 0,
                    "a direct port cannot spend a network's pending supply");
        };
        check(net.update() == RATE && east.stored() == RATE && direct.stored() == 0 && source.getPower() == 0,
                "one network delivery produces one source debit");
        east.storage.onReceive = null;
        source.setPower(RATE);
        east.storage.onSimulate = () -> source.setPower(5);
        check(net.update() == 5 && east.stored() == RATE + 5 && source.getPower() == 0,
                "a simulation that reduces inventory cannot deliver the original larger offer");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "feCables")
    public static void forgeEnergyPendingBatteryCannotBeExtractedThroughAnotherView(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink east = install(level, pos.east(), Direction.WEST);
        MachineBatteryBlockEntity source = battery(level, pos);
        source.cycleRedLowMode();
        source.cycleRedLowMode();
        source.setPower(RATE);
        IEnergyStorage other = source.getCapability(ForgeCapabilities.ENERGY, Direction.UP)
                .orElseThrow(AssertionError::new);
        HbmEnergyStorage nativeTarget = new HbmEnergyStorage(100);
        east.storage.onReceive = () -> {
            check(other.extractEnergy(RATE, true) == 0 && other.extractEnergy(RATE, false) == 0,
                    "a cached passive Forge view cannot extract the machine's pending debit");
            check(HbmEnergyUtil.movePower(source.getEnergyStorage(), nativeTarget, RATE) == 0,
                    "a native store alias cannot bypass the machine's pending debit");
        };
        check(HbmEnergyUtil.tryProvideToNeighbor(level, pos, Direction.EAST, source) == RATE
                && source.getPower() == 0 && east.stored() == RATE && nativeTarget.getPower() == 0,
                "machine and store views share one physical inventory");
        source.setPower(RATE);
        check(other.extractEnergy(RATE, false) == RATE && source.getPower() == 0,
                "passive extraction resumes immediately after settlement");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "feCables")
    public static void forgeEnergyCableSharesPowerWithNativeReceivers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink east = install(level, pos.east(), Direction.WEST);
        Sink below = install(level, pos.below(), Direction.UP);
        HbmPowerNet net = attach(level, pos, ModBlocks.RED_CABLE.get().defaultBlockState());
        HbmEnergyStorage source = new HbmEnergyStorage(1_000);
        HbmEnergyStorage nativeInput = new HbmEnergyStorage(1_000, RATE, 0);
        source.setPower(90);
        net.addProvider(source);
        net.addReceiver(nativeInput);
        check(net.getReceiverCount() == 3, "two sided FE inputs and one native receiver");
        check(net.update() == 90 && source.getPower() == 0, "settles the total demand-weighted transfer");
        check(east.stored() == 30 && below.stored() == 30 && nativeInput.getPower() == 30,
                "equal HE and FE demand shares limited power equally");

        east.cap.invalidate();
        source.setPower(100);
        check(net.update() == 2 * RATE && source.getPower() == 100 - 2 * RATE, "retired capability takes no share");
        check(east.stored() == 30 && below.stored() == 30 + RATE && nativeInput.getPower() == 30 + RATE,
                "remaining receivers keep their own transfer limits");
        check(net.getReceiverCount() == 2 && net.getEnergyTracker() == 90 + 2 * RATE, "only accepted HE is tracked");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "feCables")
    public static void forgeEnergyFullInputsStopWritesAndResume(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(7, 4, 7));
        Sink sink = install(level, pos.east(), Direction.WEST);
        HbmEnergyStorage source = new HbmEnergyStorage(10_000);
        source.setPower(10_000);
        sink.storage.setStored(999_993);
        var net = attach(level, pos, ModBlocks.RED_CABLE.get().defaultBlockState());
        net.addProvider(source);
        check(net.update() == 7 && sink.stored() == 1_000_000, "only the last seven FE fit");
        int writes = sink.storage.writes;
        for (int i = 0; i < 64; ++i) {
            check(net.update() == 0, "no power spent on a full input");
        }
        check(sink.storage.writes == writes && net.getReceiverCount() == 1, "a full input stays connected without writes");
        HbmEnergyStorage other = new HbmEnergyStorage(100, RATE, 0);
        net.addReceiver(other);
        check(net.update() == RATE && other.getPower() == RATE, "a full FE input takes no share from HE");
        net.removeReceiver(other);
        sink.storage.setStored(999_987);
        check(net.update() == 13 && sink.stored() == 1_000_000, "refill immediately when demand returns");
        check(source.getPower() == 10_000 - 7 - RATE - 13, "charge only accepted power");

        level.removeBlock(pos, false);
        writes = sink.storage.writes;
        int queries = sink.queries;
        for (int i = 0; i < 41; ++i) {
            check(HbmEnergyUtil.tryProvideToNeighbor(level, pos, Direction.EAST, source) == 0,
                    "direct output stops at full");
        }
        check(sink.queries == queries + 1 && sink.storage.writes == writes, "direct output reuses the full FE view");
        sink.storage.setStored(999_989);
        check(HbmEnergyUtil.tryProvideToNeighbor(level, pos, Direction.EAST, source) == 11,
                "direct output fills the new gap");
        check(source.getPower() == 10_000 - 7 - RATE - 13 - 11 && sink.stored() == 1_000_000, "direct refill balance");

        // 13 / 23 * 23 rounds down to 12 in double arithmetic.
        Sink second = install(level, pos.north(), Direction.SOUTH);
        sink.storage.setStored(999_987);
        second.storage.setStored(999_990);
        net = attach(level, pos, ModBlocks.RED_CABLE.get().defaultBlockState());
        net.addProvider(source);
        check(net.update() == 23 && second.stored() == 1_000_000 && sink.stored() == 1_000_000,
                "sufficient supply fills both last gaps without rounding away an FE");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "feCache", timeoutTicks = 140)
    public static void forgeEnergyCableCachesAndRetiresInputs(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink sink = install(level, pos.east(), Direction.WEST);
        level.setBlock(pos, ModBlocks.RED_CABLE.get().defaultBlockState(), Block.UPDATE_ALL);
        MachineBatteryBlockEntity battery = battery(level, pos.west());
        battery.cycleRedLowMode();
        battery.cycleRedLowMode();
        // Exercise real server ticks, including the START settlement and capability rechecks.
        class Samples {
            int initial;
            int queries;
            int retired;
            int disconnected;
            Sink replacement;
        }
        Samples samples = new Samples();
        helper.startSequence().thenExecuteAfter(6, () -> {
            samples.initial = sink.stored();
            samples.queries = sink.queries;
            check(samples.initial > 0, "output battery supplies a real cable");
        }).thenExecuteAfter(41, () -> {
            check(sink.stored() - samples.initial == 41 * RATE, "one transfer per tick");
            check(sink.queries == samples.queries, "stable input queried " + (sink.queries - samples.queries) + " times");
            check(100_000 - battery.getPower() == sink.stored(), "HE to FE has no losses");
            sink.cap.invalidate();
            samples.retired = sink.stored();
        }).thenExecuteAfter(4, () -> {
            check(sink.stored() == samples.retired, "invalidated input ignored immediately");
            level.removeBlock(pos.east(), false);
            samples.replacement = install(level, pos.east(), Direction.WEST);
            level.updateNeighborsAt(pos.east(), Blocks.BARREL);
        }).thenExecuteAfter(24, () -> {
            check(samples.replacement.stored() > 0 && sink.stored() == samples.retired, "replacement gets all new power");
            level.removeBlock(pos, false);
            samples.disconnected = samples.replacement.stored();
        }).thenExecuteAfter(4, () -> {
            check(samples.replacement.stored() == samples.disconnected, "cable removal stops settlement");
            level.setBlock(pos, ModBlocks.RED_CABLE.get().defaultBlockState(), Block.UPDATE_ALL);
        }).thenExecuteAfter(6, () -> {
            check(samples.replacement.stored() > samples.disconnected, "same-position rebuild restores output");
            check(100_000 - battery.getPower() == samples.retired + samples.replacement.stored(), "balanced after rebuild");
        }).thenSucceed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "feCables")
    public static void forgeEnergyStorageNodesRespectOutputModes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink adjacent = install(level, pos.east(), Direction.WEST);
        MachineBatteryBlockEntity battery = battery(level, pos);
        battery.cycleRedLowMode();
        MachineBatteryBlockEntity.serverTick(level, pos, battery.getBlockState(), battery);
        HbmEnergyNodespace.tick(level);
        MachineBatteryBlockEntity.serverTick(level, pos, battery.getBlockState(), battery);
        battery.getPowerNet().update();
        check(adjacent.stored() == RATE && battery.getPower() == 100_000 - RATE, "buffer mode supplies FE once");

        BlockPos socketPos = pos.east(12);
        Sink remote = install(level, socketPos.north(2), Direction.SOUTH);
        level.setBlock(socketPos, ModBlocks.MACHINE_BATTERY_SOCKET.get().defaultBlockState()
                .setValue(MachineBatterySocketBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        var socket = (MachineBatterySocketBlockEntity) level.getBlockEntity(socketPos);
        ItemStack stack = new ItemStack(ModItems.BATTERY_REDSTONE.get());
        ((HbmChargeableItem) stack.getItem()).setCharge(stack, 100_000);
        socket.getItems().setStackInSlot(MachineBatterySocketBlockEntity.SLOT_BATTERY, stack);
        Runnable tickSocket = () -> MachineBatterySocketBlockEntity.serverTick(level, socketPos, socket.getBlockState(), socket);
        tickSocket.run();
        HbmEnergyNodespace.tick(level);
        tickSocket.run();
        check(socket.getPowerNet().update() == 0 && remote.stored() == 0, "input socket cannot supply FE");
        socket.cycleRedLowMode();
        socket.cycleRedLowMode();
        tickSocket.run();
        socket.getPowerNet().update();
        check(remote.stored() == RATE && socket.getPower() == 100_000 - RATE, "socket remote output debits battery");
        socket.cycleRedLowMode();
        tickSocket.run();
        check(socket.getPowerNet().getReceiverCount() == 0, "disabled socket retires FE input");

        BlockPos reddPos = pos.east(32);
        Sink reddInput = install(level, reddPos.west(5), Direction.EAST);
        level.setBlock(reddPos, ModBlocks.MACHINE_BATTERY_REDD.get().defaultBlockState()
                .setValue(HorizontalMachineBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        var redd = (BatteryReddBlockEntity) level.getBlockEntity(reddPos);
        redd.transferPower(100_000);
        for (int i = 0; i < 2; ++i) {
            redd.receiveControl(null, BatteryReddBlockEntity.controlTag(BatteryReddBlockEntity.CONTROL_RED_LOW));
        }
        BatteryReddBlockEntity.serverTick(level, reddPos, redd.getBlockState(), redd);
        HbmEnergyNodespace.tick(level);
        BatteryReddBlockEntity.serverTick(level, reddPos, redd.getBlockState(), redd);
        redd.getPowerNet().update();
        check(reddInput.stored() == RATE && redd.getPower() == 100_000 - RATE, "REDD output debits its real store");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "feCables")
    public static void forgeEnergyWireHostsRespectPhysicalPorts(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink east = install(level, pos.east(), Direction.WEST);
        Sink bottom = install(level, pos.below(), Direction.UP);
        for (Block block : List.of(ModBlocks.RED_CONNECTOR.get(), ModBlocks.RED_CONNECTOR_SUPER.get(),
                ModBlocks.RED_PYLON.get(), ModBlocks.RED_PYLON_STEEL.get(), ModBlocks.RED_PYLON_MEDIUM_WOOD_TRANSFORMER.get(),
                ModBlocks.RED_PYLON_MEDIUM_STEEL_TRANSFORMER.get(), ModBlocks.RED_PYLON_MEDIUM_WOOD.get(),
                ModBlocks.RED_PYLON_MEDIUM_STEEL.get(), ModBlocks.RED_PYLON_LARGE.get())) {
            BlockState state = block.defaultBlockState();
            if (state.hasProperty(LegacyConnectorBlock.FACING)) {
                state = state.setValue(LegacyConnectorBlock.FACING, Direction.WEST);
            } else if (state.hasProperty(HorizontalMachineBlock.FACING)) {
                state = state.setValue(HorizontalMachineBlock.FACING, Direction.WEST);
            }
            boolean remoteOnly = block == ModBlocks.RED_PYLON_LARGE.get() || block == ModBlocks.RED_PYLON_MEDIUM_WOOD.get()
                    || block == ModBlocks.RED_PYLON_MEDIUM_STEEL.get();
            int before = east.stored();
            HbmPowerNet net = attach(level, pos, state);
            net.sendPowerDiode(RATE);
            check(east.stored() == before + (remoteOnly ? 0 : RATE), "physical output " + block);
            check(bottom.stored() == 0, "no bottom connection " + block);
            level.removeBlock(pos, false);
        }
        BlockPos station = pos.east(10);
        Sink corner = install(level, station.offset(2, 0, 1), Direction.WEST);
        HbmPowerNet net = attach(level, station, ModBlocks.SUBSTATION.get().defaultBlockState());
        check(net.sendPowerDiode(RATE) == 0 && corner.stored() == RATE, "substation corner port");
        helper.succeed();
    }

    private static HbmPowerNet attach(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, Block.UPDATE_ALL);
        var host = (HbmEnergyNodeBlockEntity) level.getBlockEntity(pos);
        host.refreshEnergyNode();
        HbmEnergyNodespace.tick(level);
        HbmEnergyNodeBlockEntity.serverTick(level, pos, host.getBlockState(), host);
        return host.getEnergyNode().getPowerNet();
    }

    private static MachineBatteryBlockEntity battery(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, ModBlocks.MACHINE_BATTERY.get().defaultBlockState(), Block.UPDATE_ALL);
        var battery = (MachineBatteryBlockEntity) level.getBlockEntity(pos);
        battery.setPower(100_000);
        return battery;
    }

    private static Sink install(ServerLevel level, BlockPos pos, Direction inputSide) {
        level.setBlock(pos, Blocks.BARREL.defaultBlockState(), Block.UPDATE_ALL);
        level.removeBlockEntity(pos);
        Sink sink = new Sink(pos, level.getBlockState(pos), inputSide);
        level.setBlockEntity(sink);
        return sink;
    }

    private static final class MeteredStorage extends EnergyStorage {
        int writes;
        int probes;
        int extractions;
        int executionLimit = RATE;
        Runnable onProbe;
        Runnable onExtract;
        Runnable onReceive;
        Runnable onSimulate;

        MeteredStorage() {
            super(1_000_000, RATE, 0);
        }

        void makeOutputOnly() {
            makeBidirectional();
            maxReceive = 0;
        }

        void makeBidirectional() {
            maxReceive = RATE;
            maxExtract = RATE;
            energy = 100;
        }

        @Override
        public int extractEnergy(int amount, boolean simulate) {
            if (simulate) {
                probes++;
                if (onProbe != null) onProbe.run();
            } else {
                extractions++;
                if (onExtract != null) onExtract.run();
                amount = Math.min(amount, executionLimit);
            }
            return super.extractEnergy(amount, simulate);
        }

        void setStored(int amount) {
            energy = amount;
        }

        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            if (simulate && onSimulate != null) onSimulate.run();
            if (!simulate) {
                writes++;
                if (onReceive != null) onReceive.run();
            }
            return super.receiveEnergy(maxReceive, simulate);
        }
    }

    /** A temporary vanilla block entity with one sided FE capability and no MK2 interfaces. */
    private static final class Sink extends BarrelBlockEntity {
        private final Direction inputSide;
        private final MeteredStorage storage = new MeteredStorage();
        private final LazyOptional<IEnergyStorage> cap = LazyOptional.of(() -> storage);
        private int queries;

        private Sink(BlockPos pos, BlockState state, Direction inputSide) {
            super(pos, state);
            this.inputSide = inputSide;
        }

        private int stored() {
            return storage.getEnergyStored();
        }

        @Override
        public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
            if (capability == ForgeCapabilities.ENERGY) {
                ++queries;
                return side == inputSide ? cap.cast() : LazyOptional.empty();
            }
            return super.getCapability(capability, side);
        }
    }

    private static void check(boolean pass, String message) {
        if (!pass) {
            throw new GameTestAssertException(message);
        }
    }
}
