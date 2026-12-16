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
import net.minecraft.world.level.block.state.BlockState;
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
                level.removeBlock(pos, false);
                state = state.setValue(PoweredRedCableBlock.ACTIVE, true);
            }
            int before = sink.stored();
            HbmPowerNet net = attach(level, pos, state);
            if (!(block instanceof PoweredRedCableBlock)) {
                check(level.getBlockState(pos).getValue(HbmEnergyNodeBlock.EAST), "input arm " + block);
                check(!level.getBlockState(pos).getValue(HbmEnergyNodeBlock.NORTH), "wrong face arm " + block);
                check(!level.getBlockState(pos).getValue(HbmEnergyNodeBlock.SOUTH), "output-only arm " + block);
            }
            check(net.getReceiverCount() == 1, "only the sided input joins " + block);
            check(net.getProviderCount() == 0 && net.update() == 0, "cables do not extract from FE sources " + block);
            HbmEnergyStorage source = new HbmEnergyStorage(100);
            source.setPower(100);
            net.addProvider(source);
            check(net.update() == RATE && net.getEnergyTracker() == RATE, "tracked transfer " + block);
            check(source.getPower() == 100 - RATE && sink.stored() == before + RATE, "exact debit " + block);
            check(wrongFace.stored() == 0, "wrong face " + block);
            check(outputOnly.stored() == 100 && outputOnly.storage.writes == 0, "output-only storage untouched " + block);
            level.removeBlock(pos, false);
            check(!net.isValid() && net.update() == 0, "removed conductor " + block);
        }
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

        MeteredStorage() {
            super(1_000_000, RATE, 0);
        }

        void makeOutputOnly() {
            maxReceive = 0;
            maxExtract = RATE;
            energy = 100;
        }

        void setStored(int amount) {
            energy = amount;
        }

        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            if (!simulate) {
                writes++;
            }
            return super.receiveEnergy(maxReceive, simulate);
        }
    }

    /** A temporary vanilla block entity with only a sided FE input and no MK2 interfaces. */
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
