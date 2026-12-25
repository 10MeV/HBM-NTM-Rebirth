package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.redstoneoverradio.ROR;
import com.hbm.ntm.block.FluidDuctBoxBlock;
import com.hbm.ntm.block.FluidDuctPaintableBlock;
import com.hbm.ntm.block.FluidPipeAnchorBlock;
import com.hbm.ntm.block.FluidPipeBlock;
import com.hbm.ntm.block.FluidValveBlock;
import com.hbm.ntm.block.HbmFluidNodeBlock;
import com.hbm.ntm.block.HorizontalMachineBlock;
import com.hbm.ntm.blockentity.DroneCrateBlockEntity;
import com.hbm.ntm.blockentity.FluidBarrelBlockEntity;
import com.hbm.ntm.blockentity.FluidCounterValveBlockEntity;
import com.hbm.ntm.blockentity.FluidDuctExhaustBlockEntity;
import com.hbm.ntm.blockentity.FluidDuctGaugeBlockEntity;
import com.hbm.ntm.blockentity.FluidDuctPaintableExhaustBlockEntity;
import com.hbm.ntm.blockentity.FluidPipeAnchorBlockEntity;
import com.hbm.ntm.blockentity.FluidPipeBlockEntity;
import com.hbm.ntm.blockentity.FluidPumpBlockEntity;
import com.hbm.ntm.blockentity.FluidTankBlockEntity;
import com.hbm.ntm.blockentity.PneumaticTubeBlockEntity;
import com.hbm.ntm.energy.HbmEnergyReceiver.ConnectionPriority;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidConnector;
import com.hbm.ntm.fluid.HbmFluidDuctVariants;
import com.hbm.ntm.fluid.HbmFluidForgeMappings;
import com.hbm.ntm.fluid.HbmFluidNet;
import com.hbm.ntm.fluid.HbmFluidNode;
import com.hbm.ntm.fluid.HbmFluidNodeHost;
import com.hbm.ntm.fluid.HbmFluidNodespace;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluidUtil;
import com.hbm.ntm.fluid.HbmFluidUtil.FluidPort;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.HbmStandardFluidTransceiver;
import com.hbm.ntm.network.LoadedTileAccessCache;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.uninos.HbmNetworkNode.NodeConnection;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@PrefixGameTestTemplate(false)
public final class ForgeFluidPipeGameTests {
    private static final int RATE = 37;
    private static final int CAPACITY = 1_000_000;

    private ForgeFluidPipeGameTests() {
    }

    public static void register(RegisterGameTestsEvent event) {
        event.register(ForgeFluidPipeGameTests.class);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPipes")
    public static void forgeFluidPipeAcceptsPushOnlyForNativeDemand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink stock = install(level, pos.east(), Direction.WEST, Fluids.WATER);
        stock.tank.setFluid(new FluidStack(Fluids.WATER, 9));
        // A sender, such as an export bus, need not advertise a storage capability.
        level.setBlock(pos.west(), Blocks.BARREL.defaultBlockState(), Block.UPDATE_ALL);
        FluidPipeBlockEntity pipe = place(level, pos, ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState());
        HbmFluidNet net = attach(level, pipe);
        var cap = pipe.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.WEST);
        var input = cap.orElseThrow(AssertionError::new);
        var water = new FluidStack(Fluids.WATER, 100);
        var tagged = water.copy();
        tagged.getOrCreateTag().putBoolean("variant", true);
        var execute = IFluidHandler.FluidAction.EXECUTE;
        var simulate = IFluidHandler.FluidAction.SIMULATE;
        check(input.getTanks() == 0 && input.drain(1, execute).isEmpty() && input.fill(water, execute) == 0,
                "no inventory and no relay between Forge faces");
        Endpoint target = new Endpoint(HbmFluids.WATER, 0, RATE);
        net.addReceiver(target);
        Endpoint provider = waterSource(100);
        net.addProvider(provider);
        check(input.fill(water, simulate) == 0 && input.fill(water, execute) == 0,
                "native supply has priority before the first settlement");
        provider.tank.setFill(0);
        check(input.fill(tagged, execute) == 0 && input.fill(new FluidStack(Fluids.LAVA, 50), execute) == 0,
                "wrong fluid and NBT variants cannot enter the pipe");
        check(input.fill(water, simulate) == RATE && target.tank.isEmpty(), "simulation remains passive");
        check(net.update() == 9 && input.fill(water, execute) == RATE - 9 && input.fill(water, execute) == 0
                && target.tank.getFill() == RATE && net.getFluidTracker() == RATE, "pull and push share one rate");
        target.tank.setFill(993);
        check(net.update() == 0 && input.fill(water, execute) == 7 && input.fill(water, simulate) == 0,
                "exact gap and full hold");
        target.tank.setFill(0);
        pipe.setFluidType(HbmFluids.LAVA);
        check(!cap.isPresent() && input.fill(water, execute) == 0 && target.tank.isEmpty(), "retired pipe view");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPipes")
    public static void forgeFluidPipeRetriesRefusedRefund(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink stock = install(level, pos.east(), Direction.WEST, Fluids.WATER);
        stock.tank.setFluid(new FluidStack(Fluids.WATER, 100));
        stock.tank.outputOnly = true;
        HbmFluidNet net = attach(level, place(level, pos, ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState()));
        Endpoint target = new Endpoint(HbmFluids.WATER, 0, RATE);
        net.addReceiver(target);
        stock.tank.onDrain = () -> net.removeReceiver(target);
        check(net.update() == 0 && net.update() == 0 && stock.stored() == 100 - RATE, "one interrupted debit");
        stock.tank.onDrain = null;
        net.addReceiver(target);
        check(net.update() == RATE && target.tank.getFill() == RATE && stock.tank.drains == 1
                && net.getFluidTracker() == RATE, "retry pays the receiver without a second debit");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPipes")
    public static void forgeFluidPipePullsOnlyForOpenNativeDemand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink stock = install(level, pos.east(), Direction.WEST, Fluids.WATER);
        stock.tank.setFluid(new FluidStack(Fluids.WATER, 200));
        stock.tank.outputOnly = true;
        Sink other = install(level, pos.west(), Direction.EAST, Fluids.WATER);
        HbmFluidNet net = attach(level, place(level, pos, ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState()));
        check(level.getBlockState(pos).getValue(HbmFluidNodeBlock.EAST), "a stocked output-only face connects");
        int queries = stock.queries;
        int probes = stock.tank.drainProbes;
        check(net.update() == 0 && other.stored() == 0, "never relay between external inventories");
        Endpoint pressurized = new Endpoint(HbmFluids.WATER, 1, RATE);
        Endpoint target = new Endpoint(HbmFluids.WATER, 0, RATE);
        target.tank.setFill(1_000);
        net.addReceiver(pressurized);
        net.addReceiver(target);
        for (int i = 0; i < 20; i++) check(net.update() == 0, "full target must remain idle");
        check(stock.tank.drainProbes == probes && stock.tank.drains == 0 && stock.queries == queries,
                "no capability lookup or extraction probe without open 0 PU demand");
        target.tank.setFill(993);
        check(net.update() == 7 && target.tank.getFill() == 1_000 && stock.stored() == 193,
                "only a seven mB gap may be withdrawn");
        target.tank.setFill(0);
        check(net.update() == RATE && target.tank.getFill() == RATE && stock.stored() == 193 - RATE,
                "native receiver speed caps the request");
        stock.tank.drainLimit = 5;
        check(net.update() == 5 && target.tank.getFill() == RATE + 5 && stock.stored() == 188 - RATE,
                "deliver the actual extraction when it falls short of the simulation");
        check(stock.queries == queries && pressurized.tank.isEmpty() && other.stored() == 0
                && net.getFluidTracker() == 12 + RATE, "no other receiver, query or untracked movement");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPipes")
    public static void forgeFluidPipePullHonoursPriorityAndAvoidsFeedback(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink stock = install(level, pos.east(), Direction.WEST, Fluids.WATER);
        stock.tank.setFluid(new FluidStack(Fluids.WATER, 30));
        HbmFluidNet net = attach(level, place(level, pos, ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState()));
        Endpoint buffer = new Endpoint(HbmFluids.WATER, 0, RATE);
        net.addReceiver(buffer);
        net.addProvider(buffer);
        check(net.update() == 0 && net.update() == 0 && stock.stored() == 30 && buffer.tank.isEmpty()
                && stock.tank.drains == 0, "a bidirectional native buffer must not cycle external stock");
        net.removeProvider(buffer);
        net.removeReceiver(buffer);
        Endpoint high = new Endpoint(new HbmFluidTank(HbmFluids.WATER, 100), 10, ConnectionPriority.HIGH);
        Endpoint first = new Endpoint(HbmFluids.WATER, 0, 15);
        Endpoint second = new Endpoint(HbmFluids.WATER, 0, 15);
        net.addReceiver(first);
        net.addReceiver(second);
        net.addReceiver(high);
        check(net.update() == 30 && stock.stored() == 0 && high.tank.getFill() == 10
                && first.tank.getFill() == 10 && second.tank.getFill() == 10,
                "serve high priority first, then share the remaining stock");
        check(net.update() == 0 && net.getFluidTracker() == 30, "an exhausted tank is never overdrawn");
        stock.tank.setFluid(new FluidStack(Fluids.WATER, 7));
        check(net.update() == 7 && high.tank.getFill() == 17 && stock.stored() == 0,
                "stock is usable again through the cached connection");
        net.removeReceiver(high);
        stock.tank.setFluid(new FluidStack(Fluids.WATER, 1));
        check(net.update() == 1 && first.tank.getFill() + second.tank.getFill() == 21 && stock.stored() == 0,
                "fractional priority shares must not strand the last mB");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPipes")
    public static void forgeFluidPipePullRechecksCallbacksAndRefundsRejectedFluid(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink stock = install(level, pos.east(), Direction.WEST, Fluids.WATER);
        stock.tank.setFluid(new FluidStack(Fluids.WATER, 100));
        HbmFluidNet net = attach(level, place(level, pos, ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState()));
        Endpoint target = new Endpoint(HbmFluids.WATER, 0, RATE);
        net.addReceiver(target);
        stock.tank.onDrainProbe = () -> net.removeReceiver(target);
        check(net.update() == 0 && stock.tank.drains == 0 && stock.stored() == 100,
                "a receiver removed by simulation cannot commit a drain");
        net.addReceiver(target);
        stock.tank.onDrainProbe = null;
        stock.tank.onDrain = () -> {
            check(net.update() == 0, "nested update must not reuse pending supply");
            net.removeReceiver(target);
        };
        check(net.update() == 0 && stock.tank.drains == 1 && stock.stored() == 100 && target.tank.isEmpty(),
                "refund the original inventory if the receiver disappears during execution");
        net.addReceiver(target);
        stock.tank.onDrain = null;
        check(net.update() == RATE && net.getFluidTracker() == RATE && target.tank.getFill() == RATE,
                "only a successful extraction counts and reservations are released");
        int drains = stock.tank.drains;
        stock.tank.onDrainProbe = stock.cap::invalidate;
        check(net.update() == 0 && stock.tank.drains == drains && stock.stored() == 100 - RATE
                && target.tank.getFill() == RATE, "invalidating a simulated capability prevents execution");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPipes")
    public static void forgeFluidPipeVariantsUseOnlyMatchingFaces(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink east = install(level, pos.east(), Direction.WEST, Fluids.WATER);
        Sink wrongFace = install(level, pos.north(), Direction.NORTH, Fluids.WATER);
        Sink wrongFluid = install(level, pos.south(), Direction.NORTH, Fluids.LAVA);
        List<BlockState> variants = new ArrayList<>();
        for (int style : HbmFluidDuctVariants.standardVisibleStyles()) {
            variants.add(ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState().setValue(FluidPipeBlock.LEGACY_STYLE, style));
        }
        for (int meta : HbmFluidDuctVariants.boxVisibleMetadata()) {
            variants.add(ModBlocks.FLUID_DUCT_BOX.get().defaultBlockState().setValue(FluidDuctBoxBlock.LEGACY_METADATA, meta));
        }
        variants.add(ModBlocks.FLUID_DUCT_GAUGE.get().defaultBlockState());
        for (boolean overlay : List.of(true, false)) {
            variants.add(ModBlocks.FLUID_DUCT_PAINTABLE.get().defaultBlockState()
                    .setValue(FluidDuctPaintableBlock.OVERLAY, overlay));
        }
        for (BlockState state : variants) {
            int before = east.stored();
            FluidPipeBlockEntity pipe = place(level, pos, state);
            HbmFluidNet net = attach(level, pipe);
            BlockState connected = level.getBlockState(pos);
            check(connected.getValue(HbmFluidNodeBlock.EAST), "water input arm " + state);
            check(!connected.getValue(HbmFluidNodeBlock.NORTH), "wrong face arm " + state);
            check(!connected.getValue(HbmFluidNodeBlock.SOUTH), "wrong fluid arm " + state);
            check(!pipe.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.WEST).isPresent()
                    && !pipe.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.SOUTH).isPresent()
                    && !pipe.getCapability(ForgeCapabilities.FLUID_HANDLER, null).isPresent(),
                    "unmatched types and empty space have no Forge view " + state);
            var output = pipe.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.EAST);
            var empty = output.orElseThrow(AssertionError::new);
            var offer = new FluidStack(Fluids.WATER, RATE);
            check(empty.getTanks() == 0 && !empty.isFluidValid(0, offer)
                    && empty.fill(offer, IFluidHandler.FluidAction.EXECUTE) == 0
                    && empty.drain(RATE, IFluidHandler.FluidAction.EXECUTE).isEmpty()
                    && empty.drain(offer, IFluidHandler.FluidAction.SIMULATE).isEmpty(),
                    "a pipe with no native load advertises no inventory and accepts nothing " + state);
            check(net.getReceiverCount() == 1 && net.getProviderCount() == 0, "only matching face joins " + state);
            Endpoint source = waterSource(100);
            net.addProvider(source);
            check(net.update() == RATE && net.getFluidTracker() == RATE, "tracked delivery " + state);
            check(source.tank.getFill() == 100 - RATE && east.stored() == before + RATE, "exact debit " + state);
            check(wrongFace.stored() == 0 && wrongFluid.tank.writes == 0, "rejected faces untouched " + state);
            if (pipe instanceof FluidDuctGaugeBlockEntity gauge) {
                FluidDuctGaugeBlockEntity.serverTick(level, pos, connected, gauge);
                check(gauge.getDeltaTick() == RATE, "gauge reports actual Forge throughput");
            }
            Endpoint nativeInput = new Endpoint(HbmFluids.WATER, 0, RATE);
            net.addReceiver(nativeInput);
            check(empty.fill(offer, IFluidHandler.FluidAction.EXECUTE) == 0, "native supply wins " + state);
            net.removeProvider(source);
            check(net.update() == RATE && nativeInput.tank.getFill() == RATE && east.stored() == before,
                    "only the connected face can supply the pipe " + state);
            level.removeBlock(pos, false);
            check(!net.isValid() && net.update() == 0 && !output.isPresent(),
                    "removed pipe retires network and reciprocal view " + state);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPipes")
    public static void forgeFluidValvesAndAnchorsRespectTopology(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink east = install(level, pos.east(), Direction.WEST, Fluids.WATER);
        for (Block block : List.of(ModBlocks.FLUID_VALVE.get(), ModBlocks.FLUID_SWITCH.get(),
                ModBlocks.FLUID_COUNTER_VALVE.get())) {
            FluidPipeBlockEntity valve = place(level, pos, block.defaultBlockState());
            check(valve.getFluidNode() == null, "closed valve " + block);
            if (block == ModBlocks.FLUID_SWITCH.get()) {
                level.setBlock(pos.above(), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            } else if (valve instanceof FluidCounterValveBlockEntity counter) {
                ROR.run(counter, "setState!1");
            } else {
                ((FluidValveBlock) block).setOpen(level, pos, valve.getBlockState(), true, false);
            }
            HbmFluidNet net = attach(level, valve);
            int before = east.stored();
            net.addProvider(waterSource(100));
            check(net.update() == RATE && east.stored() == before + RATE, "open valve " + block);
            if (valve instanceof FluidCounterValveBlockEntity counter) {
                FluidCounterValveBlockEntity.serverTick(level, pos, counter.getBlockState(), counter);
                check(counter.getCounter() == RATE, "counter reports actual Forge throughput");
            }
            if (block == ModBlocks.FLUID_SWITCH.get()) {
                level.removeBlock(pos.above(), false);
            } else if (valve instanceof FluidCounterValveBlockEntity counter) {
                ROR.run(counter, "setState!0");
            } else {
                ((FluidValveBlock) block).setOpen(level, pos, valve.getBlockState(), false, false);
            }
            check(valve.getFluidNode() == null && net.update() == 0, "closed valve retires input " + block);
            level.removeBlock(pos, false);
        }
        Sink offAxis = install(level, pos.north(), Direction.SOUTH, Fluids.WATER);
        BlockState anchor = ModBlocks.PIPE_ANCHOR.get().defaultBlockState();
        var local = (FluidPipeAnchorBlockEntity) place(level, pos, anchor.setValue(FluidPipeAnchorBlock.FACING, Direction.WEST));
        var remote = (FluidPipeAnchorBlockEntity) place(level, pos.west(4),
                anchor.setValue(FluidPipeAnchorBlock.FACING, Direction.EAST));
        check(local.linkTo(remote) == FluidPipeAnchorBlockEntity.LinkResult.CONNECTED, "link two water anchors");
        HbmFluidNet net = attach(level, remote);
        check(attach(level, local) == net && net.getReceiverCount() == 1, "only the attached face joins");
        net.addProvider(waterSource(100));
        int before = east.stored();
        check(net.update() == RATE && east.stored() == before + RATE && offAxis.stored() == 0,
                "remote anchor feeds the attached face exclusively");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPipes")
    public static void forgeFluidClosedValveRetriesLeaveAdjacentDuctIntact(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink sink = install(level, pos.east(2), Direction.WEST, Fluids.WATER);
        FluidPort outlet = FluidPort.of(1, 0, 0, Direction.EAST);
        for (Block block : List.of(ModBlocks.FLUID_VALVE.get(), ModBlocks.FLUID_SWITCH.get(),
                ModBlocks.FLUID_COUNTER_VALVE.get())) {
            var valve = place(level, pos, block.defaultBlockState());
            var pipe = place(level, pos.east(), ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState());
            HbmFluidNet net = attach(level, pipe);
            HbmFluidNode node = pipe.getFluidNode();
            var view = pipe.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.EAST);
            Endpoint blocked = waterSource(RATE);
            int before = sink.stored();
            check(valve.getFluidNode() == null && view.isPresent(), "isolated duct has a live outlet " + block);
            for (int retry = 0; retry < 40; retry++) {
                check(!HbmFluidUtil.tryProvideToPort(level, pos.west(), outlet, HbmFluids.WATER, 0, blocked)
                        && !HbmFluidUtil.subscribeReceiverToNetwork(level, pos, Direction.WEST,
                                HbmFluids.WATER, blocked), "closed valve refuses both roles " + block);
                check(pipe.getFluidNode() == node && pipe.getFluidNet() == net && view.isPresent(),
                        "a closed valve retry must not rebuild the independent outlet " + block);
            }
            net.addProvider(waterSource(RATE));
            check(net.update() == RATE && sink.stored() == before + RATE && blocked.tank.getFill() == RATE,
                    "only the independent supply is spent " + block);
            level.removeBlock(pos, false);
            level.removeBlock(pos.east(), false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPipes")
    public static void forgeFluidSamePortRebindsBeforeRebuild(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink east = install(level, pos.east(), Direction.WEST, Fluids.WATER);
        Endpoint source = waterSource(3 * RATE);
        Endpoint nativeInput = new Endpoint(HbmFluids.WATER, 0, 0);
        try {
            for (int pass = 0; pass < 3; pass++) {
                if (pass > 0) level.removeBlock(pos, false);
                var pipe = place(level, pos, ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState());
                // The same owner may retry after duct replacement but before the
                // next nodespace tick. Exercise each role as the first caller.
                pipe.refreshFluidNode();
                check(pipe.getFluidNet() == null, "replacement node awaits rebuild");
                if (pass == 1) {
                    check(HbmFluidUtil.subscribeReceiverToNetwork(level, pos, Direction.SOUTH,
                            HbmFluids.WATER, nativeInput), "same receiver rebinds the replaced duct");
                } else {
                    check(HbmFluidUtil.subscribeProviderToNetwork(level, pos, Direction.WEST,
                            HbmFluids.WATER, source), "same provider rebinds the replaced duct");
                }
                if (pass == 0) {
                    check(HbmFluidUtil.subscribeReceiverToNetwork(level, pos, Direction.SOUTH,
                            HbmFluids.WATER, nativeInput), "initial native receiver");
                }
                HbmFluidNet net = attach(level, pipe);
                check(net.isProvider(source) && net.isSubscribed(nativeInput) && net.getReceiverCount() == 2,
                        "both native roles and the external input survive each rebuild");
                check(net.update() == RATE && east.stored() == (pass + 1) * RATE
                        && source.tank.getFill() == (2 - pass) * RATE, "one balanced offer per replacement");
            }
        } finally {
            HbmFluidUtil.unsubscribeProviderFromNetwork(level, pos, Direction.WEST, HbmFluids.WATER, source);
            HbmFluidUtil.unsubscribeReceiverFromNetwork(level, pos, Direction.SOUTH, HbmFluids.WATER, nativeInput);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPipes")
    public static void forgeFluidValveStateChangesRetireAnOpenFace(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink sink = install(level, pos.east(), Direction.WEST, Fluids.WATER);
        var block = ModBlocks.FLUID_VALVE.get();
        var open = block.defaultBlockState().setValue(FluidValveBlock.OPEN, true);
        var valve = place(level, pos, open);
        HbmFluidNet net = attach(level, valve);
        var output = valve.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.EAST);
        Endpoint source = waterSource(100);
        net.addProvider(source);
        check(net.update() == RATE && output.isPresent(), "open valve can deliver");
        // In-place block state updates do not call the valve interaction method.
        sink.tank.onSimulate = () -> level.setBlock(pos, open.setValue(FluidValveBlock.OPEN, false), Block.UPDATE_CLIENTS);
        check(net.update() == 0 && source.tank.getFill() == 100 - RATE && sink.stored() == RATE
                && !output.isPresent(), "a state-only close must cancel the pending fill");
        sink.tank.onSimulate = null;
        level.setBlock(pos, open, Block.UPDATE_CLIENTS);
        HbmFluidNet reopened = attach(level, valve);
        reopened.addProvider(source);
        check(reopened.update() == RATE && sink.stored() == 2 * RATE && !output.isPresent(),
                "reopening uses a new view");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPipes")
    public static void forgeFluidRotatedAnchorRebuildsItsPhysicalOutlet(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink east = install(level, pos.east(), Direction.WEST, Fluids.WATER);
        Sink north = install(level, pos.north(), Direction.SOUTH, Fluids.WATER);
        var block = ModBlocks.PIPE_ANCHOR.get().defaultBlockState();
        var local = (FluidPipeAnchorBlockEntity) place(level, pos, block.setValue(FluidPipeAnchorBlock.FACING, Direction.WEST));
        var remote = (FluidPipeAnchorBlockEntity) place(level, pos.west(4),
                block.setValue(FluidPipeAnchorBlock.FACING, Direction.EAST));
        check(local.linkTo(remote) == FluidPipeAnchorBlockEntity.LinkResult.CONNECTED, "anchor link before rotation");
        HbmFluidNet net = attach(level, local);
        var output = local.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.EAST);
        Endpoint source = waterSource(100);
        net.addProvider(source);
        check(net.update() == RATE && east.stored() == RATE && output.isPresent(), "east anchor before rotation");
        level.setBlock(pos, block.setValue(FluidPipeAnchorBlock.FACING, Direction.SOUTH), Block.UPDATE_CLIENTS);
        check(!output.isPresent() && net.update() == 0, "rotation must retire the east outlet immediately");
        HbmFluidNet rotated = attach(level, local);
        rotated.addProvider(source);
        check(attach(level, remote) == rotated && local.hasRemoteConnection(remote.getBlockPos())
                && rotated.update() == RATE && north.stored() == RATE && east.stored() == RATE
                && source.tank.getFill() == 100 - 2 * RATE, "rotation keeps the remote link and supplies the new face");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPipes")
    public static void forgeFluidExhaustKeepsOnlyNativeSmoke(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink east = install(level, pos.east(), Direction.WEST, Fluids.WATER);
        List<BlockState> variants = new ArrayList<>();
        for (int meta : HbmFluidDuctVariants.exhaustVisibleMetadata()) {
            variants.add(ModBlocks.FLUID_DUCT_EXHAUST.get().defaultBlockState()
                    .setValue(FluidDuctBoxBlock.LEGACY_METADATA, meta));
        }
        for (boolean overlay : List.of(true, false)) {
            variants.add(ModBlocks.FLUID_DUCT_PAINTABLE_BLOCK_EXHAUST.get().defaultBlockState()
                    .setValue(FluidDuctPaintableBlock.OVERLAY, overlay));
        }
        for (BlockState state : variants) {
            level.setBlock(pos, state, Block.UPDATE_ALL);
            var host = (HbmFluidNodeHost) level.getBlockEntity(pos);
            host.refreshFluidNode();
            HbmFluidNodespace.rebuildChanged(level);
            if (host instanceof FluidDuctExhaustBlockEntity exhaust) {
                FluidDuctExhaustBlockEntity.serverTick(level, pos, state, exhaust);
            } else {
                FluidDuctPaintableExhaustBlockEntity.serverTick(level, pos, state, (FluidDuctPaintableExhaustBlockEntity) host);
            }
            check(HbmFluidNodespace.getNode(level, pos, HbmFluids.WATER) == null, "exhaust has no water node " + state);
            for (FluidType type : List.of(HbmFluids.SMOKE, HbmFluids.SMOKE_LEADED, HbmFluids.SMOKE_POISON)) {
                HbmFluidNet net = HbmFluidNodespace.getNode(level, pos, type).getFluidNet();
                check(net.getReceiverCount() == 0, "unmapped smoke cannot reach Forge " + state);
                Endpoint source = new Endpoint(type, 0, RATE);
                source.tank.setFill(RATE);
                Endpoint target = new Endpoint(type, 0, RATE);
                net.addProvider(source);
                net.addReceiver(target);
                check(net.update() == RATE && source.tank.isEmpty() && target.tank.getFill() == RATE,
                        "native smoke path " + type.getName() + " " + state);
            }
            check(east.tank.writes == 0, "exhaust never writes to water handler " + state);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPipes")
    public static void forgeFluidNetworkHonoursPressurePriorityAndRate(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink east = install(level, pos.east(), Direction.WEST, Fluids.WATER);
        Sink down = install(level, pos.below(), Direction.UP, Fluids.WATER);
        HbmFluidNet net = attach(level, place(level, pos, ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState()));
        Endpoint source = waterSource(100);
        Endpoint high = new Endpoint(new HbmFluidTank(HbmFluids.WATER, 100), 10, ConnectionPriority.HIGH);
        Endpoint normal = new Endpoint(HbmFluids.WATER, 0, RATE);
        net.addProvider(source);
        net.addReceiver(high);
        net.addReceiver(normal);
        check(net.update() == 100 && source.tank.getFill() == 0 && high.tank.getFill() == 10, "high priority served first");
        check(east.stored() == 30 && down.stored() == 30 && normal.tank.getFill() == 30,
                "equal native and Forge demand shares the remaining 90 mB");
        // Keep this outgoing-only fixture from advertising the newly stored
        // water as an external supply for the still-subscribed native receivers.
        east.tank.drainLimit = down.tank.drainLimit = 0;
        for (int pressure = 1; pressure <= HbmFluidTank.HIGHEST_VALID_PRESSURE; ++pressure) {
            Endpoint pressurized = new Endpoint(HbmFluids.WATER, pressure, RATE);
            pressurized.tank.setFill(100);
            Endpoint receiver = new Endpoint(HbmFluids.WATER, pressure, RATE + 1);
            net.addProvider(pressurized);
            check(net.update() == 0, "Forge cannot depressurize " + pressure + " PU");
            net.addReceiver(receiver);
            check(net.update() == RATE && pressurized.tank.getFill() == 100 - RATE && receiver.tank.getFill() == RATE,
                    "provider speed and native matching pressure " + pressure);
            check(net.createDebugSnapshot().lastProviderUseByPressure()[pressure] == RATE, "pressure debit " + pressure);
            net.removeProvider(pressurized);
            net.removeReceiver(receiver);
        }
        check(east.stored() == 30 && down.stored() == 30, "only 0 PU reached the external tanks");
        check(net.getFluidTracker() == 100 + RATE * HbmFluidTank.HIGHEST_VALID_PRESSURE, "all pressure totals");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPipes")
    public static void forgeFluidLargeNetworkKeepsLongTotalsAndIntOffers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        int limit = Integer.MAX_VALUE;
        FluidTank east = new FluidTank(limit);
        FluidTank west = new FluidTank(limit);
        install(level, pos.east(), Direction.WEST, Fluids.WATER).cap = LazyOptional.of(() -> east);
        install(level, pos.west(), Direction.EAST, Fluids.WATER).cap = LazyOptional.of(() -> west);
        HbmFluidNet net = attach(level, place(level, pos, ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState()));
        Endpoint first = new Endpoint(new HbmFluidTank(HbmFluids.WATER, limit), limit, ConnectionPriority.NORMAL);
        Endpoint second = new Endpoint(new HbmFluidTank(HbmFluids.WATER, limit), limit, ConnectionPriority.NORMAL);
        net.addProvider(first);
        net.addProvider(second);
        for (boolean mixed : new boolean[] {false, true}) {
            if (mixed) net.addReceiver(waterSource(0));
            first.tank.setFill(limit);
            second.tank.setFill(limit);
            check(net.update() == 2L * limit && first.tank.isEmpty() && second.tank.isEmpty(),
                    "total and debits exceed one Forge stack, mixed " + mixed);
            check(east.drain(limit, IFluidHandler.FluidAction.EXECUTE).getAmount() == limit
                    && west.drain(limit, IFluidHandler.FluidAction.EXECUTE).getAmount() == limit,
                    "each input accepted exactly one maximum stack, mixed " + mixed);
        }
        check(net.getFluidTracker() == 4L * limit, "tracking does not wrap at the Forge stack limit");
        helper.succeed();
    }

    @SuppressWarnings("deprecation")
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPipes")
    public static void forgeFluidLegacySenderPreservesAllSixDirections(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        var tank = new HbmFluidTank(HbmFluids.WATER, 12 * RATE);
        tank.setFill(tank.getMaxFill());
        var sender = new api.hbm.fluidmk2.IFluidStandardSenderMK2() {
            @Override public List<HbmFluidTank> getSendingTanks() { return List.of(tank); }
            @Override public List<HbmFluidTank> getAllTanks() { return getSendingTanks(); }
        };
        List<Direction> received = new ArrayList<>();
        for (Direction face : Direction.values()) {
            Sink sink = install(level, pos.relative(face), face.getOpposite(), Fluids.WATER);
            sink.tank.onExecute = () -> received.add(face);
            check(sender.tryProvide(tank, level, pos.relative(face), face) && sink.stored() == RATE,
                    "single adjacent outlet " + face);
        }
        check(received.equals(List.of(Direction.values())) && tank.getFill() == 6 * RATE, "all six single outputs");
        received.clear();
        check(sender.tryProvideToAll(tank, level, pos) == 6 && received.equals(List.of(Direction.values()))
                && tank.isEmpty(), "legacy all-face subscription and debit order");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPipes")
    public static void forgeFluidFullAndPartialInputsDebitActualAcceptance(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink east = install(level, pos.east(), Direction.WEST, Fluids.WATER);
        east.tank.setFluid(new FluidStack(Fluids.WATER, CAPACITY - 7));
        BlockState state = ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState();
        HbmFluidNet net = attach(level, place(level, pos, state));
        Endpoint source = waterSource(1_000);
        net.addProvider(source);
        check(net.update() == 7 && east.stored() == CAPACITY, "fill last seven mB");
        int writes = east.tank.writes;
        int queries = east.queries;
        int simulations = east.tank.simulations;
        for (int i = 0; i < 64; ++i) {
            check(net.update() == 0, "no water spent on a full tank");
        }
        check(net.getReceiverCount() == 1 && east.tank.writes == writes && east.queries == queries
                && east.tank.simulations == simulations + 64,
                "full inputs keep simulating once per settlement without writes or capability lookups");
        east.tank.mutateSimulation = true;
        check(net.update() == 0 && east.tank.writes == writes, "a rejected simulation cannot corrupt the next offer");
        east.tank.mutateSimulation = false;
        east.tank.drain(13, IFluidHandler.FluidAction.EXECUTE);
        check(net.update() == 13 && east.stored() == CAPACITY, "refill immediately when capacity returns");
        east.tank.drain(100, IFluidHandler.FluidAction.EXECUTE);
        east.tank.executeLimit = 5;
        check(net.update() == 5 && east.stored() == CAPACITY - 95, "execute accepts less than simulation");
        check(source.tank.getFill() == 975 && net.getFluidTracker() == 25, "debit and tracker use actual acceptance");
        Endpoint idle = waterSource(0);
        net.removeProvider(source);
        net.addProvider(idle);
        simulations = east.tank.simulations;
        check(net.update() == 0 && east.tank.simulations == simulations, "no supply means no Forge fill calls");

        // Computing 13 / 23 * 23 in double arithmetic loses one mB even with ample supply.
        level.removeBlock(pos, false);
        east.tank.executeLimit = RATE;
        east.tank.setFluid(new FluidStack(Fluids.WATER, CAPACITY - 13));
        Sink north = install(level, pos.north(), Direction.SOUTH, Fluids.WATER);
        north.tank.setFluid(new FluidStack(Fluids.WATER, CAPACITY - 10));
        net = attach(level, place(level, pos, state));
        net.addProvider(source);
        check(net.update() == 23 && east.stored() == CAPACITY && north.stored() == CAPACITY,
                "sufficient supply fills both tanks exactly");
        check(source.tank.getFill() == 952, "balanced after filling both gaps");
        FluidStack previousEast = east.tank.lastOffer;
        FluidStack previousNorth = north.tank.lastOffer;
        check(previousEast != previousNorth && previousEast.getAmount() == 13 && previousNorth.getAmount() == 10,
                "unequal shares have independent stacks");
        for (Sink sink : List.of(east, north)) sink.tank.drain(17, IFluidHandler.FluidAction.EXECUTE);
        check(net.update() == 34 && east.tank.lastOffer != north.tank.lastOffer
                && east.tank.lastOffer.getAmount() == 17 && north.tank.lastOffer.getAmount() == 17
                && previousEast.getAmount() == 13 && previousNorth.getAmount() == 10,
                "equal shares must not alias another handler or an earlier transfer");
        east.tank.lastOffer.getOrCreateTag().putBoolean("retained", true);
        check(!north.tank.lastOffer.hasTag() && source.tank.getFill() == 918, "mutating a retained stack stays local");
        for (Sink sink : List.of(east, north)) sink.tank.drain(17, IFluidHandler.FluidAction.EXECUTE);
        check(net.update() == 34 && !east.tank.lastOffer.hasTag() && !north.tank.lastOffer.hasTag()
                && source.tank.getFill() == 884, "the next batch starts clean");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPipes")
    public static void forgeFluidUnloadReleasesExternalViewsOnly(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink sink = install(level, pos.east(), Direction.WEST, Fluids.WATER);
        FluidPipeBlockEntity pipe = place(level, pos, ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState());
        HbmFluidNet net = attach(level, pipe);
        var node = pipe.getFluidNode();
        var retired = net.getSubscribedReceivers().get(0);
        var output = pipe.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.EAST);
        check(output.isPresent(), "connected output exists before unloading");
        Endpoint source = waterSource(100);
        net.addProvider(source);
        pipe.onChunkUnloaded();
        check(!output.isPresent() && pipe.getFluidNode() == node && !node.isExpired() && net.getReceiverCount() == 0
                && net.update() == 0 && source.tank.getFill() == 100, "chunk unload preserves native node only");
        check(retired.transferFluid(HbmFluids.WATER, 0, RATE) == RATE && sink.stored() == 0,
                "old Forge input stays retired while the chunk is absent");
        pipe.reviveCaps();
        pipe.onLoad();
        HbmFluidNet fresh = attach(level, pipe);
        fresh.addProvider(source);
        check(fresh.getReceiverCount() == 1 && fresh.update() == RATE && sink.stored() == RATE
                && retired.transferFluid(HbmFluids.WATER, 0, RATE) == RATE, "only the restored input receives");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPipeCache", timeoutTicks = 180)
    public static void forgeFluidPipeReplacementAndRetypingRetireViews(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink sink = install(level, pos.east(), Direction.WEST, Fluids.WATER);
        FluidPipeBlockEntity pipe = place(level, pos, ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState());
        level.setBlock(pos.west(), ModBlocks.BARREL_STEEL.get().defaultBlockState(), Block.UPDATE_ALL);
        var barrel = (FluidBarrelBlockEntity) level.getBlockEntity(pos.west());
        barrel.setIdentifiedType(HbmFluids.WATER);
        barrel.setMode(FluidTankBlockEntity.MODE_OUTPUT);
        barrel.getTank().setFill(10_000);
        class Samples {
            int initial;
            int queries;
            int retired;
            int paused;
            Sink replacement;
        }
        Samples samples = new Samples();
        helper.startSequence().thenExecuteAfter(6, () -> {
            samples.initial = sink.stored();
            samples.queries = sink.queries;
            check(samples.initial > 0, "output barrel supplies a real pipe");
        }).thenExecuteAfter(41, () -> {
            check(sink.stored() - samples.initial == 41 * RATE, "one transfer per tick, initial=" + samples.initial
                    + " now=" + sink.stored() + " writes=" + sink.tank.writes + " queries=" + sink.queries);
            check(sink.queries == samples.queries, "stable input queried " + (sink.queries - samples.queries) + " times");
            check(barrel.getTank().getFill() + sink.stored() == 10_000, "barrel debit matches Forge fill");
            sink.cap.invalidate();
            samples.retired = sink.stored();
        }).thenExecuteAfter(4, () -> {
            check(sink.stored() == samples.retired, "invalidated handler ignored immediately");
            level.removeBlock(pos.east(), false);
            samples.replacement = install(level, pos.east(), Direction.WEST, Fluids.WATER);
            level.updateNeighborsAt(pos.east(), Blocks.BARREL);
        }).thenExecuteAfter(24, () -> {
            samples.paused = samples.replacement.stored();
            check(samples.paused > 0 && sink.stored() == samples.retired, "replacement receives all new fluid");
            pipe.setFluidType(HbmFluids.LAVA);
        }).thenExecuteAfter(4, () -> {
            check(samples.replacement.stored() == samples.paused, "retyping retires the old water network");
            pipe.setFluidType(HbmFluids.WATER);
        }).thenExecuteAfter(6, () -> {
            check(samples.replacement.stored() > samples.paused, "retyping back restores water output");
            samples.paused = samples.replacement.stored();
            level.removeBlock(pos, false);
        }).thenExecuteAfter(4, () -> {
            check(samples.replacement.stored() == samples.paused, "removing the pipe stops delivery");
            check(barrel.getTank().getFill() + samples.retired + samples.paused == 10_000, "balanced throughout rebuilds");
        }).thenSucceed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidMappingReload")
    public static void forgeFluidPipeReloadsExportMapping(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        FluidStack original = HbmFluidForgeMappings.toForge(HbmFluids.WATER, 1);
        check(!original.isEmpty(), "water has a default Forge export");
        Fluid fluid = original.getFluid();
        FluidType previousImport = HbmFluidForgeMappings.fromForge(fluid);
        Sink sink = install(level, pos.east(), Direction.WEST, fluid);
        try {
            HbmFluidForgeMappings.unregister(HbmFluids.WATER);
            FluidPipeBlockEntity pipe = place(level, pos, ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState());
            HbmFluidNet net = attach(level, pipe);
            Endpoint source = waterSource(100);
            net.addProvider(source);
            check(net.getReceiverCount() == 0 && net.update() == 0, "no input before an export is configured");
            check(!pipe.getBlockState().getValue(HbmFluidNodeBlock.EAST), "unmapped water has no external arm");

            HbmFluidForgeMappings.register(HbmFluids.WATER, fluid);
            FluidPipeBlockEntity.serverTick(level, pos, pipe.getBlockState(), pipe);
            check(pipe.getBlockState().getValue(HbmFluidNodeBlock.EAST), "mapping reload connects an existing pipe");
            check(net.update() == RATE && sink.stored() == RATE, "newly mapped water reaches Forge");
            var output = pipe.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.EAST);
            check(output.isPresent(), "mapped side advertises its output");

            HbmFluidForgeMappings.unregister(HbmFluids.WATER);
            FluidPipeBlockEntity.serverTick(level, pos, pipe.getBlockState(), pipe);
            check(!pipe.getBlockState().getValue(HbmFluidNodeBlock.EAST) && !output.isPresent(),
                    "removing the mapping retracts the arm and invalidates its reciprocal view");
            check(net.getReceiverCount() == 0 && net.update() == 0 && source.tank.getFill() == 100 - RATE,
                    "retired export leaves native water intact");

            HbmFluidForgeMappings.register(HbmFluids.WATER, fluid);
            sink.tank.onSimulate = () -> HbmFluidForgeMappings.unregister(HbmFluids.WATER);
            FluidPort east = FluidPort.of(1, 0, 0, Direction.EAST);
            check(!HbmFluidUtil.tryProvideToPort(level, pos, east, HbmFluids.WATER, 0, source)
                    && sink.stored() == RATE && source.tank.getFill() == 100 - RATE,
                    "an export retired during direct simulation cannot be committed");
        } finally {
            HbmFluidForgeMappings.register(HbmFluids.WATER, fluid);
            HbmFluidForgeMappings.registerImportAlias(fluid, previousImport);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidBufferRotation")
    public static void forgeFluidBufferRotationMovesRemoteInputs(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        for (Block block : List.of(ModBlocks.MACHINE_ORBUS.get(), ModBlocks.MACHINE_BIGASSTANK.get())) {
            boolean orbus = block == ModBlocks.MACHINE_ORBUS.get();
            BlockPos oldPort = orbus ? pos.north().below() : pos.south(7);
            BlockPos newPort = orbus ? pos.south().below() : pos.east(7);
            Sink oldInput = install(level, oldPort, orbus ? Direction.UP : Direction.NORTH, Fluids.WATER);
            Sink newInput = install(level, newPort, orbus ? Direction.UP : Direction.WEST, Fluids.WATER);
            BlockState state = block.defaultBlockState().setValue(HorizontalMachineBlock.FACING, Direction.SOUTH);
            level.setBlock(pos, state, Block.UPDATE_ALL);
            var tank = (FluidTankBlockEntity) level.getBlockEntity(pos);
            tank.setIdentifiedType(HbmFluids.WATER);
            tank.setMode(FluidTankBlockEntity.MODE_BUFFER);
            tank.getTank().setFill(800);
            settleBuffer(level, tank);
            check(oldInput.stored() == RATE && newInput.stored() == 0, "original port only " + block);

            level.setBlock(pos, state.setValue(HorizontalMachineBlock.FACING, Direction.EAST), Block.UPDATE_CLIENTS);
            check(level.getBlockEntity(pos) == tank, "rotation retains the tank instance " + block);
            settleBuffer(level, tank);
            check(oldInput.stored() == RATE && newInput.stored() == RATE, "rotated port only " + block);
            check(tank.getTank().getFill() == 800 - 2 * RATE, "balanced across rotation " + block);
            level.removeBlock(pos, false);
            level.removeBlock(oldPort, false);
            level.removeBlock(newPort, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPipeCache")
    public static void forgeFluidVirtualInputStaysConnectedWhenFull(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink sink = install(level, pos.east(), Direction.WEST, Fluids.WATER);
        sink.tank.virtual = true;
        sink.tank.setFluid(new FluidStack(Fluids.WATER, CAPACITY - 7));
        FluidPipeBlockEntity pipe = place(level, pos, ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState());
        HbmFluidNet net = attach(level, pipe);
        Endpoint source = waterSource(100);
        net.addProvider(source);
        check(net.update() == 7 && sink.stored() == CAPACITY, "a virtual input may have zero visible tanks");
        helper.runAfterDelay(44, () -> {
            check(net.isValid() && net.getReceiverCount() == 1 && sink.tank.writes == 1
                    && pipe.getBlockState().getValue(HbmFluidNodeBlock.EAST), "full virtual input stays connected");
            sink.tank.drain(11, IFluidHandler.FluidAction.EXECUTE);
            net.addProvider(source);
            check(net.update() == 11 && sink.stored() == CAPACITY && source.tank.getFill() == 82,
                    "a newly available virtual slot is filled on the first settlement");
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPipes")
    public static void forgeFluidTargetCacheKeepsWorldAndHeightBoundaries(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerLevel other = level.getServer().getLevel(net.minecraft.world.level.Level.NETHER);
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink sink = install(level, pos, Direction.WEST, Fluids.WATER);
        var cursor = pos.mutable();
        var original = LoadedTileAccessCache.lookupFluidTarget(level, cursor);
        cursor.move(Direction.NORTH);
        check(original != null && original.pos().equals(pos) && original.blockEntity() == sink
                && LoadedTileAccessCache.lookupEnergyTarget(level, pos) == original,
                "fluid and energy reuse only the immutable position");
        check(LoadedTileAccessCache.lookupFluidTarget(level, pos.above(4096)) == null,
                "an out-of-world Y cannot alias the same packed block position");
        check(other != null, "nether level available");
        // A flat overworld test can run below the Nether's minimum build height.
        BlockPos shared = pos.atY(Math.max(level.getMinBuildHeight(), other.getMinBuildHeight()) + 8);
        other.getChunkAt(shared);
        var local = LoadedTileAccessCache.lookupFluidTarget(level, shared);
        var separate = LoadedTileAccessCache.lookupFluidTarget(other, shared);
        check(local != null && separate != null && separate != local,
                "identical coordinates in different levels never share an entry");
        LoadedTileAccessCache.invalidate(other, shared);
        check(LoadedTileAccessCache.lookupFluidTarget(level, shared) == local,
                "invalidating the other dimension leaves the active face intact");
        LoadedTileAccessCache.invalidate(level, pos);
        check(LoadedTileAccessCache.lookupEnergyTarget(level, pos) != original,
                "both access paths observe local invalidation");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPipes")
    public static void forgeFluidDirectCacheRetiresViewsAndIsolatesOffers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        FluidPort east = FluidPort.of(1, 0, 0, Direction.EAST);
        Endpoint source = waterSource(100);
        Sink sink = install(level, pos.east(), Direction.WEST, Fluids.WATER);
        sink.tank.mutateSimulation = true;
        sink.tank.executeLimit = 7;
        int queries = sink.queries;
        check(HbmFluidUtil.tryProvideToPort(level, pos, east, HbmFluids.WATER, 0, source)
                && sink.stored() == 7, "simulation cannot corrupt the real insertion");
        FluidStack first = sink.tank.lastOffer;
        check(first.getAmount() == RATE && !first.hasTag(), "execute receives a clean limited stack");
        sink.tank.setFluid(new FluidStack(Fluids.WATER, CAPACITY - 3));
        check(HbmFluidUtil.tryProvideToPort(level, pos, east, HbmFluids.WATER, 0, source)
                && sink.stored() == CAPACITY && source.tank.getFill() == 90, "debit only the last three mB");
        check(sink.queries == queries + 1 && first != sink.tank.lastOffer && first.getAmount() == RATE
                && sink.tank.lastOffer.getAmount() == 3, "one lookup, independent execute arguments");
        int simulations = sink.tank.simulations;
        check(!HbmFluidUtil.tryProvideToPort(level, pos, east, HbmFluids.WATER, 0, source),
                "a full direct receiver rejects the mutated probe");
        sink.tank.mutateSimulation = false;
        check(!HbmFluidUtil.tryProvideToPort(level, pos, east, HbmFluids.WATER, 0, source),
                "a full direct receiver does not execute a fill");
        FluidStack rejected = sink.tank.lastProbe;
        check(!HbmFluidUtil.tryProvideToPort(level, pos, east, HbmFluids.WATER, 0, source)
                && rejected == sink.tank.lastProbe && rejected.getAmount() == 90 && !rejected.hasTag()
                && sink.tank.simulations == simulations + 3 && sink.tank.writes == 2 && sink.queries == queries + 1,
                "stable full faces reuse the clean argument but never the result");
        Endpoint lava = new Endpoint(HbmFluids.LAVA, 0, 90);
        lava.tank.setFill(90);
        check(!HbmFluidUtil.tryProvideToPort(level, pos, east, HbmFluids.LAVA, 0, lava)
                && sink.tank.lastProbe.getFluid() == Fluids.LAVA && lava.tank.getFill() == 90,
                "a rejected probe cannot be reused for another fluid");
        sink.tank.drain(3, IFluidHandler.FluidAction.EXECUTE);
        check(HbmFluidUtil.tryProvideToPort(level, pos, east, HbmFluids.WATER, 0, source)
                && source.tank.getFill() == 87 && sink.stored() == CAPACITY && sink.tank.writes == 3,
                "a full direct receiver immediately refills any new space");
        sink.cap.invalidate();
        var next = new MeteredTank(Fluids.WATER);
        sink.cap = LazyOptional.of(() -> next);
        check(HbmFluidUtil.tryProvideToPort(level, pos, east, HbmFluids.WATER, 0, source)
                && next.getFluidAmount() == RATE && sink.queries == queries + 2, "replacement view takes effect immediately");
        next.onSimulate = sink.cap::invalidate;
        check(!HbmFluidUtil.tryProvideToPort(level, pos, east, HbmFluids.WATER, 0, source)
                && next.writes == 1, "invalidation during simulation cancels commit");
        next.onSimulate = sink::setRemoved;
        sink.cap = LazyOptional.of(() -> next);
        check(!HbmFluidUtil.tryProvideToPort(level, pos, east, HbmFluids.WATER, 0, source)
                && source.tank.getFill() == 87 - RATE && next.writes == 1, "removed target cannot accept after simulation");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPipes")
    public static void forgeFluidDirectCallbacksDoNotReusePendingSupply(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink east = install(level, pos.east(), Direction.WEST, Fluids.WATER);
        Sink west = install(level, pos.west(), Direction.EAST, Fluids.WATER);
        FluidPort port = FluidPort.of(1, 0, 0, Direction.EAST);
        level.setBlock(pos, ModBlocks.BARREL_STEEL.get().defaultBlockState(), Block.UPDATE_ALL);
        var source = (FluidBarrelBlockEntity) level.getBlockEntity(pos);
        source.setIdentifiedType(HbmFluids.WATER);
        source.setMode(FluidTankBlockEntity.MODE_OUTPUT);
        source.getTank().setFill(RATE);
        east.tank.onExecute = () -> HbmFluidUtil.tryProvideToForgeHandlerReport(
                west, Direction.EAST, HbmFluids.WATER, 0, source);
        check(HbmFluidUtil.tryProvideToPort(level, pos, port, HbmFluids.WATER, 0, source)
                && source.getTank().isEmpty() && east.stored() == RATE && west.stored() == 0,
                "a second port cannot spend a direct transfer's pending debit");
        east.tank.onExecute = null;
        source.getTank().setFill(RATE);
        east.tank.onSimulate = () -> source.setMode(FluidTankBlockEntity.MODE_INPUT);
        check(HbmFluidUtil.tryProvideDirectlyToPort(level, pos, port, HbmFluids.WATER, 0, source) == 0
                && source.getTank().getFill() == RATE && east.stored() == RATE,
                "closing the output during simulation cannot create fluid");
        source.setMode(FluidTankBlockEntity.MODE_OUTPUT);
        east.tank.onSimulate = () -> source.getTank().setFill(5);
        check(HbmFluidUtil.tryProvideDirectlyToPort(level, pos, port, HbmFluids.WATER, 0, source) == 5
                && source.getTank().isEmpty() && east.stored() == RATE + 5, "only the remaining five mB can transfer");
        source.getTank().setFill(RATE);
        east.tank.onSimulate = () -> level.removeBlock(pos, false);
        check(!HbmFluidUtil.tryProvideToPort(level, pos, port, HbmFluids.WATER, 0, source)
                && east.stored() == RATE + 5 && west.stored() == 0, "removing the source cancels the offer");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPipes")
    public static void forgeFluidPendingSupplyIsSharedAcrossDirectAndNetworkPorts(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink direct = install(level, pos.east(), Direction.WEST, Fluids.WATER);
        Sink remote = install(level, pos.west(2), Direction.EAST, Fluids.WATER);
        HbmFluidNet net = attach(level, place(level, pos.west(), ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState()));
        FluidPort port = FluidPort.of(1, 0, 0, Direction.EAST);
        Endpoint source = waterSource(RATE);
        Endpoint other = waterSource(RATE);
        net.addProvider(source);
        direct.tank.onExecute = net::update;
        check(HbmFluidUtil.tryProvideToPort(level, pos, port, HbmFluids.WATER, 0, source)
                && source.tank.isEmpty() && direct.stored() == RATE && remote.stored() == 0,
                "a network cannot use the stock of a pending direct offer");
        direct.tank.onExecute = null;
        source.tank.setFill(RATE);
        remote.tank.onExecute = () -> {
            check(!HbmFluidUtil.tryProvideToPort(level, pos, port, HbmFluids.WATER, 0, source),
                    "a direct output cannot use the stock of an unfinished network debit");
            check(HbmFluidUtil.tryProvideToPort(level, pos, port, HbmFluids.WATER, 0, other),
                    "an independent source may still transfer");
        };
        check(net.update() == RATE && source.tank.isEmpty() && other.tank.isEmpty()
                && direct.stored() == 2 * RATE && remote.stored() == RATE, "both independent debits balanced");
        remote.tank.onExecute = null;
        remote.tank.onSimulate = () -> source.tank.setFill(5);
        source.tank.setFill(RATE);
        check(net.update() == 5 && remote.stored() == RATE + 5 && source.tank.isEmpty(),
                "network cannot use fluid withdrawn through another route during simulation");
        source.tank.setFill(9);
        other.tank.setFill(11);
        net.addProvider(other);
        remote.tank.onSimulate = () -> net.removeProvider(other);
        check(net.update() == 9 && source.tank.isEmpty() && other.tank.getFill() == 11
                && remote.stored() == RATE + 14, "one offer cannot exceed the sum of the remaining providers");
        net.removeProvider(source);
        List<Endpoint> providers = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            Endpoint input = waterSource(3);
            providers.add(input);
            net.addProvider(input);
        }
        remote.tank.onSimulate = () -> {
            for (int i = 0; i < providers.size(); i += 2) net.removeProvider(providers.get(i));
        };
        check(net.update() == 12 && remote.stored() == RATE + 26, "the remaining four providers cover the offer");
        remote.tank.onSimulate = null;
        for (int i = 0; i < providers.size(); i++) {
            Endpoint input = providers.get(i);
            check(input.tank.getFill() == (i % 2 == 0 ? 3 : 0), "only subscribed sources pay " + i);
            net.addProvider(input);
        }
        check(net.update() == 12 && remote.stored() == RATE + 38 && providers.stream().allMatch(p -> p.tank.isEmpty()),
                "all pending references are released even after expanding the provider list");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPipes")
    public static void forgeFluidHeldBarrelCannotBeDrainedThroughAnotherFace(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        for (BlockPos p : List.of(pos, pos.west())) {
            level.setBlock(p, ModBlocks.BARREL_STEEL.get().defaultBlockState(), Block.UPDATE_ALL);
        }
        var source = (FluidBarrelBlockEntity) level.getBlockEntity(pos);
        var receiver = (FluidBarrelBlockEntity) level.getBlockEntity(pos.west());
        source.setIdentifiedType(HbmFluids.WATER);
        source.setMode(FluidTankBlockEntity.MODE_OUTPUT);
        receiver.setIdentifiedType(HbmFluids.WATER);
        receiver.setMode(FluidTankBlockEntity.MODE_INPUT);
        var output = source.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.UP).orElse(null);
        check(output != null, "barrel exposes an output before the transfer");
        var east = FluidPort.of(1, 0, 0, Direction.EAST);
        var west = FluidPort.of(-1, 0, 0, Direction.WEST);
        var sink = install(level, pos.east(), Direction.WEST, Fluids.WATER);
        int[] drained = new int[2];
        source.getTank().setFill(RATE);
        sink.tank.onExecute = () -> {
            drained[0] = output.drain(RATE, IFluidHandler.FluidAction.SIMULATE).getAmount();
            drained[1] = output.drain(new FluidStack(Fluids.WATER, RATE), IFluidHandler.FluidAction.EXECUTE).getAmount();
        };
        check(HbmFluidUtil.tryProvideToPort(level, pos, east, HbmFluids.WATER, 0, source)
                && sink.stored() == RATE && source.getTank().isEmpty() && drained[0] == 0 && drained[1] == 0,
                "a passive drain cannot spend the same direct offer twice, received " + sink.stored()
                        + " and drained " + drained[1]);
        level.removeBlock(pos.east(), false);
        var remote = install(level, pos.east(2), Direction.WEST, Fluids.WATER);
        var pipe = place(level, pos.east(), ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState());
        HbmFluidNet net = attach(level, pipe);
        net.addProvider(source);
        source.getTank().setFill(RATE);
        Endpoint other = waterSource(5);
        Endpoint proxy = new Endpoint(source.getTank(), RATE, ConnectionPriority.NORMAL);
        remote.tank.onExecute = () -> {
            check(HbmFluidUtil.tryProvideDirectlyToPort(level, pos, west, HbmFluids.WATER, 0, source) == 0,
                    "the native direct path respects an outstanding network debit");
            check(!HbmFluidUtil.tryProvideToReceiverReport(HbmFluids.WATER, 0, source, receiver).moved(),
                    "the native reporting path also respects the debit");
            check(HbmFluidUtil.tryProvideDirectlyToPort(level, pos, west, HbmFluids.WATER, 0, proxy) == 0,
                    "a different provider wrapping the same physical tank cannot spend it either");
            check(output.drain(RATE, IFluidHandler.FluidAction.EXECUTE).isEmpty(),
                    "a passive drain cannot spend a network offer twice");
            check(HbmFluidUtil.tryProvideDirectlyToPort(level, pos, west, HbmFluids.WATER, 0, other) == 5,
                    "another source can still supply the same receiver");
        };
        check(net.update() == RATE && remote.stored() == RATE && source.getTank().isEmpty()
                && receiver.getTank().getFill() == 5 && other.tank.isEmpty(), "both outputs remain balanced");
        source.getTank().setFill(RATE);
        check(output.drain(RATE, IFluidHandler.FluidAction.EXECUTE).getAmount() == RATE && source.getTank().isEmpty(),
                "the same capability resumes immediately after settlement");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPipes")
    public static void forgeFluidBarrelUsesNativePipeBeforeForge(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        level.setBlock(pos, ModBlocks.BARREL_CORRODED.get().defaultBlockState(), Block.UPDATE_ALL);
        check(level.getBlockEntity(pos) == null, "legacy corroded barrel is an inert block");
        level.setBlock(pos, ModBlocks.BARREL_STEEL.get().defaultBlockState(), Block.UPDATE_ALL);
        FluidBarrelBlockEntity barrel = (FluidBarrelBlockEntity) level.getBlockEntity(pos);
        barrel.setIdentifiedType(HbmFluids.WATER);
        barrel.setMode(FluidTankBlockEntity.MODE_OUTPUT);
        barrel.getTank().setFill(200);
        Sink sink = install(level, pos.east(), Direction.WEST, Fluids.WATER);
        FluidPort east = FluidPort.of(1, 0, 0, Direction.EAST);
        check(HbmFluidUtil.tryProvideToPort(level, pos, east, HbmFluids.WATER, 0, barrel)
                && sink.stored() == RATE, "barrel direct output");
        level.removeBlock(pos.east(), false);
        Sink remote = install(level, pos.east(2), Direction.WEST, Fluids.WATER);
        FluidPipeBlockEntity pipe = place(level, pos.east(), ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState());
        attach(level, pipe);
        var report = HbmFluidUtil.tryProvideToPortsDetailedReport(level, pos, List.of(east), HbmFluids.WATER, 0, barrel);
        var detail = report.details().get(0);
        check(detail.subscribed() && !detail.forgeFallbackPath() && detail.transferredMb() == 0,
                "a native pipe has only a subscription path");
        HbmFluidNet net = attach(level, pipe);
        check(net.update() == RATE && remote.stored() == RATE && barrel.getTank().getFill() == 200 - 2 * RATE,
                "the subscription feeds the pipe exactly once");
        Sink replacement = install(level, pos.east(), Direction.WEST, Fluids.WATER);
        check(HbmFluidUtil.tryProvideDirectlyToPort(level, pos, east, HbmFluids.WATER, 0, barrel) == RATE,
                "a direct-only caller can warm the replacement capability");
        int queries = replacement.queries;
        for (int i = 0; i < 2; i++) {
            check(HbmFluidUtil.tryProvideToPort(level, pos, east, HbmFluids.WATER, 0, barrel)
                    && !HbmFluidUtil.hasRemoteVisualPortConnection(level, pos.east(), HbmFluids.WATER, Direction.WEST),
                    "a cached external view does not keep the old visual subscription");
        }
        check(replacement.queries == queries && replacement.stored() == 3 * RATE && remote.stored() == RATE
                && barrel.getTank().getFill() == 200 - 5 * RATE, "only the replacement receives each direct offer");
        level.removeBlock(pos, false);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPipes")
    public static void forgeFluidPipeReopensReplacedFaceOnNextTick(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink sink = install(level, pos.east(), Direction.WEST, Fluids.WATER);
        FluidPipeBlockEntity pipe = place(level, pos, ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState());
        HbmFluidNet net = attach(level, pipe);
        Endpoint source = waterSource(100);
        net.addProvider(source);
        check(net.update() == RATE && sink.stored() == RATE, "initial capability receives once");
        var replacement = new MeteredTank(Fluids.WATER);
        sink.cap.invalidate();
        sink.cap = LazyOptional.of(() -> replacement);
        check(net.update() == 0 && net.getReceiverCount() == 0, "invalid capability retires before settlement");
        FluidPipeBlockEntity.serverTick(level, pos, pipe.getBlockState(), pipe);
        check(pipe.getFluidNet() == net && net.getReceiverCount() == 1 && net.update() == RATE
                && replacement.getFluidAmount() == RATE && sink.stored() == RATE && source.tank.getFill() == 100 - 2 * RATE,
                "the very next conductor tick must rebind a changed face without a block update");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPipes")
    public static void forgeFluidReplacementCannotInheritAnOffer(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink sink = install(level, pos.east(), Direction.WEST, Fluids.WATER);
        FluidPipeBlockEntity pipe = place(level, pos, ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState());
        HbmFluidNet net = attach(level, pipe);
        Endpoint source = waterSource(100);
        net.addProvider(source);
        var previous = net.getSubscribedReceivers().get(0);
        var output = pipe.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.EAST);
        var replacement = new MeteredTank(Fluids.WATER);
        sink.tank.onSimulate = () -> {
            sink.cap.invalidate();
            sink.cap = LazyOptional.of(() -> replacement);
            // A nested inspection can detect the dead view and wake the conductor.
            net.createDebugSnapshot();
            FluidPipeBlockEntity.serverTick(level, pos, pipe.getBlockState(), pipe);
        };
        check(net.update() == 0 && source.tank.getFill() == 100 && sink.tank.writes == 0 && replacement.writes == 0,
                "a new handler cannot inherit a previous handler's simulation");
        check(!output.isPresent() && previous.transferFluid(HbmFluids.WATER, 0, RATE) == RATE,
                "both views of the retired connection stay unusable");
        check(net.update() == RATE && replacement.simulations == 1 && replacement.getFluidAmount() == RATE
                && source.tank.getFill() == 100 - RATE, "new view simulates and receives once");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPipes")
    public static void forgeFluidMutableNodesRetireMovedFacesAndNetworkMembership(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink east = install(level, pos.east(), Direction.WEST, Fluids.WATER);
        Sink west = install(level, pos.west(), Direction.EAST, Fluids.WATER);
        HbmFluidNode node = new HbmFluidNode(pos, HbmFluids.WATER, Set.of(Direction.EAST));
        HbmFluidConnector host = new HbmFluidConnector() {};
        HbmFluidNet initial = new HbmFluidNet(HbmFluids.WATER);
        initial.joinLink(node);
        node.refreshExternalInputs(level, host, true);
        Endpoint source = waterSource(200);
        initial.addProvider(source);
        check(initial.update() == RATE && east.stored() == RATE && west.stored() == 0, "initial face receives");

        var previous = initial.getSubscribedReceivers().get(0);
        node.setConnections(Direction.WEST);
        check(initial.update() == 0 && previous.transferFluid(HbmFluids.WATER, 0, RATE) == RATE,
                "changing the connection points retires the old face immediately");
        node.refreshExternalInputs(level, host, true);
        check(initial.update() == RATE && east.stored() == RATE && west.stored() == RATE, "only the new face receives");

        HbmFluidNet replacement = new HbmFluidNet(HbmFluids.WATER);
        west.tank.onSimulate = () -> replacement.joinLink(node);
        check(initial.update() == 0 && west.stored() == RATE, "moving the conductor during simulation cancels its offer");
        west.tank.onSimulate = null;
        node.refreshExternalInputs(level, host, true);
        replacement.addProvider(source);
        check(initial.update() == 0 && initial.getReceiverCount() == 0, "previous network has no route to the input");
        check(replacement.update() == RATE && west.stored() == 2 * RATE, "replacement network can deliver");
        HbmFluidNet merged = new HbmFluidNet(HbmFluids.WATER);
        merged.joinNetwork(replacement);
        check(merged.update() == RATE && west.stored() == 3 * RATE && east.stored() == RATE
                && source.tank.getFill() == 200 - 4 * RATE, "a normal merge transfers the active subscription once");
        HbmFluidNet incompatible = new HbmFluidNet(HbmFluids.LAVA);
        incompatible.joinNetwork(merged);
        Endpoint lava = new Endpoint(HbmFluids.LAVA, 0, RATE);
        lava.tank.setFill(RATE);
        incompatible.addProvider(lava);
        check(incompatible.update() == 0 && lava.tank.getFill() == RATE && west.stored() == 3 * RATE,
                "a foreign network cannot turn lava into the old port's water");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPipes")
    public static void forgeFluidDisplayUpdatesPreserveOtherOutlets(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink east = install(level, pos.east(), Direction.WEST, Fluids.WATER);
        Sink west = install(level, pos.west(), Direction.EAST, Fluids.WATER);
        FluidPipeBlockEntity pipe = place(level, pos, ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState());
        HbmFluidNet net = attach(level, pipe);
        var node = pipe.getFluidNode();
        var view = pipe.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.EAST);
        Endpoint source = waterSource(4 * RATE);
        net.addProvider(source);
        // Like an ME chest blinking its cell indicator, the machine updates its
        // display block state from inside fill without replacing the handler.
        for (Sink sink : List.of(east, west)) {
            sink.tank.onExecute = () -> level.setBlockAndUpdate(sink.getBlockPos(),
                    sink.getBlockState().cycle(BlockStateProperties.OPEN));
        }
        for (int pass = 1; pass <= 2; pass++) {
            check(net.update() == 2 * RATE && east.stored() == pass * RATE && west.stored() == pass * RATE
                    && source.tank.getFill() == (4 - 2 * pass) * RATE,
                    "a receiver display update must not interrupt the other outlet");
            FluidPipeBlockEntity.serverTick(level, pos, pipe.getBlockState(), pipe);
            check(pipe.getFluidNode() == node && pipe.getFluidNet() == net && net.isValid()
                    && net.getReceiverCount() == 2 && net.isProvider(source) && view.isPresent(),
                    "a display change retains the live graph and reverse view");
        }
        level.removeBlock(pos.east(), false);
        check(!view.isPresent(), "a removed block still retires its connection");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPipes")
    public static void forgeFluidMultipleInputsCanRetireDuringSimulation(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink east = install(level, pos.east(), Direction.WEST, Fluids.WATER);
        Sink west = install(level, pos.west(), Direction.EAST, Fluids.WATER);
        HbmFluidNode node = new HbmFluidNode(pos, HbmFluids.WATER, Set.of(Direction.EAST, Direction.WEST));
        HbmFluidConnector host = new HbmFluidConnector() {};
        HbmFluidNet net = new HbmFluidNet(HbmFluids.WATER);
        net.joinLink(node);
        node.refreshExternalInputs(level, host, true);
        Endpoint source = waterSource(200);
        net.addProvider(source);
        check(net.getReceiverCount() == 2, "two Forge inputs before the callback");
        // Either input may be first in the legacy subscriber map.
        east.tank.onSimulate = west.tank.onSimulate = () -> node.setConnections(Direction.WEST);
        check(net.update() == 0 && net.getReceiverCount() == 0 && source.tank.getFill() == 200
                && east.tank.writes == 0 && west.tank.writes == 0
                && east.tank.simulations + west.tank.simulations == 1, "retirement cancels both offers without a debit");
        east.tank.onSimulate = west.tank.onSimulate = null;
        node.refreshExternalInputs(level, host, true);
        check(net.update() == RATE && east.stored() == 0 && west.stored() == RATE
                && source.tank.getFill() == 200 - RATE, "only the remaining face resumes on the next settlement");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPipes")
    public static void forgeFluidDiscoveryCanRetireAVirtualInput(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink east = install(level, pos.east(), Direction.WEST, Fluids.WATER);
        Sink west = install(level, pos.west(), Direction.EAST, Fluids.WATER);
        HbmFluidNode node = new HbmFluidNode(pos, HbmFluids.WATER, Set.of(Direction.EAST));
        HbmFluidConnector host = new HbmFluidConnector() {};
        HbmFluidNet net = new HbmFluidNet(HbmFluids.WATER);
        net.joinLink(node);
        Endpoint source = waterSource(100);
        net.addProvider(source);
        // A handler with no visible tanks is probed during discovery, before it has subscribed.
        east.tank.virtual = true;
        east.tank.onSimulate = () -> node.setConnections(Direction.WEST);
        node.refreshExternalInputs(level, host, true);
        check(net.getReceiverCount() == 0 && net.update() == 0 && source.tank.getFill() == 100,
                "a retired input must not be reinstalled when discovery returns");
        node.refreshExternalInputs(level, host, true);
        check(net.getReceiverCount() == 1 && net.update() == RATE && east.stored() == 0
                && west.stored() == RATE && source.tank.getFill() == 100 - RATE,
                "only the new face participates in the next settlement");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPipes")
    public static void forgeFluidSnapshotsIsolateNestedSettlements(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink east = install(level, pos.east(), Direction.WEST, Fluids.WATER);
        Sink west = install(level, pos.west(), Direction.EAST, Fluids.WATER);
        HbmFluidNet net = attach(level, place(level, pos, ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState()));
        Endpoint source = waterSource(500);
        net.addProvider(source);
        check(net.update() == 2 * RATE, "initial fill of both inputs");
        east.tank.onSimulate = () -> {
            east.tank.onSimulate = null;
            check(net.update() == 2 * RATE, "nested settlement sees both inputs");
        };
        check(net.update() == 2 * RATE && east.stored() == 3 * RATE && west.stored() == 3 * RATE,
                "nested callbacks do not overwrite the current allocation");
        east.cap.invalidate();
        check(net.update() == RATE && east.stored() == 3 * RATE && west.stored() == 4 * RATE
                && source.tank.getFill() == 500 - 7 * RATE && net.getFluidTracker() == 7 * RATE,
                "an invalidated face cannot reuse a previous allocation");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPipes")
    public static void forgeFluidNestedSettlementsCannotSpendTheSameSupplyTwice(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink east = install(level, pos.east(), Direction.WEST, Fluids.WATER);
        Sink west = install(level, pos.west(), Direction.EAST, Fluids.WATER);
        HbmFluidNet net = attach(level, place(level, pos, ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState()));
        Endpoint source = waterSource(2 * RATE);
        net.addProvider(source);
        east.tank.onSimulate = () -> {
            east.tank.onSimulate = null;
            check(net.update() == 2 * RATE, "the nested pass consumes all available water");
        };
        check(net.update() == 0 && source.tank.isEmpty() && east.stored() == RATE && west.stored() == RATE
                && net.getFluidTracker() == 2 * RATE, "outer pass must not spend water already consumed");
        source.tank.setFill(2 * RATE);
        east.tank.onExecute = () -> {
            east.tank.onExecute = null;
            check(net.update() == 0, "executing transfers have not yet been debited");
        };
        check(net.update() == 2 * RATE && source.tank.isEmpty() && east.stored() == 2 * RATE
                && west.stored() == 2 * RATE && net.getFluidTracker() == 4 * RATE,
                "a delivery callback cannot spend an outstanding debit");
        west.cap.invalidate();
        check(net.update() == 0 && net.getReceiverCount() == 1, "only the eastern face remains");
        source.tank.setFill(RATE + 5);
        east.tank.onSimulate = () -> {
            east.tank.onSimulate = null;
            check(net.update() == RATE, "partial nested debit");
        };
        check(net.update() == 5 && source.tank.isEmpty() && east.stored() == 3 * RATE + 5
                && west.stored() == 2 * RATE && net.getFluidTracker() == 5 * RATE + 5,
                "a previously simulated single offer is capped by the remaining supply");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPipes")
    public static void forgeFluidInputsFollowLiveLegacySubscriptions(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 4, 8));
        Sink east = install(level, pos.east(), Direction.WEST, Fluids.WATER);
        Sink west = install(level, pos.west(), Direction.EAST, Fluids.WATER);
        HbmFluidNet net = attach(level, place(level, pos, ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState()));
        Endpoint source = waterSource(200);
        net.addProvider(source);
        check(net.update() == 2 * RATE, "two external inputs start at the same priority");

        // Legacy API users can still change the public subscriber map without addReceiver.
        Endpoint high = new Endpoint(new HbmFluidTank(HbmFluids.WATER, 200), 100, ConnectionPriority.HIGH);
        net.receiverEntries.put(high, System.currentTimeMillis());
        check(net.update() == 126 && high.tank.getFill() == 100 && east.stored() == RATE + 13
                && west.stored() == RATE + 13 && source.tank.isEmpty(), "new native priority is immediately authoritative");
        net.receiverEntries.remove(high);
        net.receiverEntries.replaceAll((input, lastSeen) -> 0L);
        source.tank.setFill(200);
        check(net.update() == 0 && source.tank.getFill() == 200 && net.getReceiverCount() == 0,
                "expired subscriptions cannot deliver");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "forgeFluidChunkBorder", timeoutTicks = 700)
    public static void forgeFluidPipeWaitsForLoadedNeighbourAcrossChunkBorder(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos anchor = helper.absolutePos(new BlockPos(382400, 0, 145600));
        BlockPos pos = new BlockPos((anchor.getX() & ~15) + 15, level.getMaxBuildHeight() - 32,
                (anchor.getZ() & ~15) + 8);
        ChunkPos chunk = new ChunkPos(pos);
        BlockPos target = pos.east();
        // A ticket two chunks west keeps the pipe loaded at level 33, but not the target.
        level.setChunkForced(chunk.x - 2, chunk.z, true);
        Runnable release = () -> {
            level.setChunkForced(chunk.x - 2, chunk.z, false);
            level.setChunkForced(chunk.x + 1, chunk.z, false);
        };
        level.getChunkAt(pos);
        level.getChunkAt(target);
        Sink original = install(level, target, Direction.WEST, Fluids.WATER);
        FluidPipeBlockEntity pipe = place(level, pos, ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState());
        Endpoint source = waterSource(100);
        HbmFluidNet initial = attach(level, pipe);
        initial.addProvider(source);
        check(initial.update() == RATE && original.stored() == RATE, "initial delivery across chunk border");
        initial.removeProvider(source);
        FluidPort port = FluidPort.of(1, 0, 0, Direction.EAST);
        class Border {
            int missingTicks;
            long reloadedAt;
            Sink replacement;
        }
        Border border = new Border();
        helper.runAfterDelay(650, () -> {
            release.run();
            helper.fail("chunk transition stalled, missing ticks " + border.missingTicks);
        });
        helper.onEachTick(() -> {
            try {
                if (border.replacement == null) {
                    if (level.getChunkSource().getChunkNow(chunk.x + 1, chunk.z) != null) {
                        check(border.missingTicks == 0, "neighbour must stay unloaded during the maintenance interval");
                        return;
                    }
                    check(level.getChunkSource().getChunkNow(chunk.x, chunk.z) != null
                            && level.getBlockEntity(pos) == pipe, "the pipe remains loaded");
                    HbmFluidNet net = attach(level, pipe);
                    net.addProvider(source);
                    check(net.update() == 0 && !HbmFluidUtil.tryProvideToPort(level, pos, port, HbmFluids.WATER, 0, source)
                            && source.tank.getFill() == 100 - RATE, "no debit while the neighbour is absent");
                    net.removeProvider(source);
                    check(level.getChunkSource().getChunkNow(chunk.x + 1, chunk.z) == null,
                            "neither direct output nor network maintenance loads a missing chunk");
                    if (++border.missingTicks < 23) {
                        return;
                    }
                    check(!pipe.getBlockState().getValue(HbmFluidNodeBlock.EAST)
                            && !pipe.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.EAST).isPresent(),
                            "the missing neighbour loses both the arm and reciprocal view");
                    level.setChunkForced(chunk.x + 1, chunk.z, true);
                    level.getChunkAt(target);
                    // Restore a Forge handler under the same block without a neighbour update.
                    level.removeBlockEntity(target);
                    border.replacement = new Sink(target, level.getBlockState(target), Direction.WEST, Fluids.WATER);
                    level.setBlockEntity(border.replacement);
                    border.reloadedAt = level.getGameTime();
                    return;
                }
                HbmFluidNet net = attach(level, pipe);
                if (net.getReceiverCount() == 0) {
                    check(level.getGameTime() - border.reloadedAt <= 20, "loaded input missed its next scheduled check");
                    return;
                }
                net.addProvider(source);
                check(net.update() == RATE && border.replacement.stored() == RATE && original.stored() == RATE
                        && source.tank.getFill() == 100 - 2 * RATE && pipe.getBlockState().getValue(HbmFluidNodeBlock.EAST),
                        "only the replacement receives once the neighbouring chunk returns");
                net.removeProvider(source);
                level.removeBlock(pos, false);
                level.removeBlock(target, false);
                release.run();
                helper.succeed();
            } catch (RuntimeException | AssertionError failure) {
                release.run();
                throw failure;
            }
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "forgeFluidChunkBorder", timeoutTicks = 700)
    public static void forgeFluidMachineChangesDoNotLoadMissingNeighbours(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos anchor = helper.absolutePos(new BlockPos(384448, 0, 145600));
        BlockPos pos = new BlockPos((anchor.getX() & ~15) + 15, level.getMaxBuildHeight() - 32,
                (anchor.getZ() & ~15) + 6);
        BlockPos cratePos = pos.south(4);
        BlockPos tankPos = pos.north(3);
        BlockPos tubePos = pos.south(7);
        BlockPos meterPos = pos.south(2).west();
        BlockPos comparator = meterPos.west(2);
        BlockPos gaugePos = pos.above(4).west();
        BlockPos exhaustPos = pos.above(7).west();
        ChunkPos chunk = new ChunkPos(pos);
        level.setChunkForced(chunk.x - 2, chunk.z, true);
        Runnable release = () -> level.setChunkForced(chunk.x - 2, chunk.z, false);
        level.getChunkAt(pos);
        level.getChunkAt(pos.east());
        // This setup is outside the template. Removing the comparator does not remove a
        // scheduled tick from a non-ticking border chunk. Reset only this fixture, before
        // placing any new machines, so a saved signal cannot impersonate the measured fill.
        var fixture = List.of(comparator, comparator.below(), pos, pos.above(), cratePos, tankPos, tubePos,
                tubePos.below(), pos.east(), meterPos, meterPos.east(), meterPos.west(),
                gaugePos, gaugePos.east(), exhaustPos, exhaustPos.east());
        var comparatorCell = new net.minecraft.world.level.levelgen.structure.BoundingBox(comparator);
        // The outer forced ring is loaded but does not tick. On disk reload its pending
        // ticks are visible to hasScheduledTick before clearArea can visit them.
        if (level.getBlockTicks().hasScheduledTick(comparator, Blocks.COMPARATOR)) {
            level.getChunkAt(comparator).unpackTicks(level.getGameTime());
        }
        for (BlockPos cell : fixture) level.removeBlock(cell, false);
        level.getBlockTicks().clearArea(comparatorCell);
        check(!level.getBlockTicks().hasScheduledTick(comparator, Blocks.COMPARATOR),
                "saved comparator tick cleared before installing the border fixture");
        level.setBlock(pos, ModBlocks.FLUID_PUMP.get().defaultBlockState()
                .setValue(HorizontalMachineBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        level.setBlock(cratePos, ModBlocks.DRONE_CRATE.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(tankPos, ModBlocks.BARREL_STEEL.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(tubePos.below(), Blocks.BARREL.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(tubePos, ModBlocks.PNEUMATIC_TUBE.get().defaultBlockState(), Block.UPDATE_ALL);
        // A full block conducts comparator notifications one block further, across the border.
        level.setBlock(meterPos, ModBlocks.BARREL_STEEL.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(meterPos.east(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(meterPos.west(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(gaugePos, ModBlocks.FLUID_DUCT_GAUGE.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(gaugePos.east(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(exhaustPos, ModBlocks.FLUID_DUCT_PAINTABLE_BLOCK_EXHAUST.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(exhaustPos.east(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(comparator.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(comparator, Blocks.COMPARATOR.defaultBlockState().setValue(ComparatorBlock.FACING, Direction.EAST),
                Block.UPDATE_ALL);
        var meter = (FluidBarrelBlockEntity) level.getBlockEntity(meterPos);
        meter.setIdentifiedType(HbmFluids.WATER);
        meter.setMode(FluidTankBlockEntity.MODE_INPUT);
        var pump = (FluidPumpBlockEntity) level.getBlockEntity(pos);
        var crate = (DroneCrateBlockEntity) level.getBlockEntity(cratePos);
        var tank = (FluidBarrelBlockEntity) level.getBlockEntity(tankPos);
        var tube = (PneumaticTubeBlockEntity) level.getBlockEntity(tubePos);
        crate.tank().setTankType(HbmFluids.WATER);
        helper.runAfterDelay(650, () -> {
            release.run();
            helper.fail("machine neighbour did not unload");
        });
        helper.onEachTick(() -> {
            if (level.getChunkSource().getChunkNow(chunk.x + 1, chunk.z) != null) return;
            try {
                check(level.getChunkSource().getChunkNow(chunk.x, chunk.z) != null
                        && level.getBlockEntity(pos) == pump && level.getBlockEntity(cratePos) == crate,
                        "both machines stay loaded");
                pump.setIdentifiedType(HbmFluids.WATER);
                pump.getTank().setFill(RATE);
                check(level.getChunkSource().getChunkNow(chunk.x + 1, chunk.z) == null,
                        "pump identification must not load its outlet chunk");
                FluidPumpBlockEntity.serverTick(level, pos, pump.getBlockState(), pump);
                check(level.getChunkSource().getChunkNow(chunk.x + 1, chunk.z) == null
                        && pump.getTank().getFill() == RATE, "pump signal and output leave missing chunk alone");
                crate.handleLegacyButton(null, 0, DroneCrateBlockEntity.CONTROL_TOGGLE_TYPE);
                crate.handleLegacyButton(null, 0, DroneCrateBlockEntity.CONTROL_TOGGLE_MODE);
                check(level.getChunkSource().getChunkNow(chunk.x + 1, chunk.z) == null,
                        "crate role changes notify only loaded neighbours");
                tank.setIdentifiedType(HbmFluids.WATER);
                tank.setMode(FluidTankBlockEntity.MODE_BUFFER);
                tank.setMode(FluidTankBlockEntity.MODE_OUTPUT);
                check(level.getChunkSource().getChunkNow(chunk.x + 1, chunk.z) == null,
                        "tank mode changes notify only loaded neighbours");
                tube.cycleInsertionDirection();
                PneumaticTubeBlockEntity.serverTick(level, tubePos, tube.getBlockState(), tube);
                check(tube.isCompressor(), "inventory below tube opens the compressor");
                check(level.getChunkSource().getChunkNow(chunk.x + 1, chunk.z) == null,
                        "opening the air input must not wake a missing neighbour");
                int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
                level.setBlock(pos.above(), Blocks.REDSTONE_BLOCK.defaultBlockState(), flags);
                FluidPumpBlockEntity.serverTick(level, pos, pump.getBlockState(), pump);
                check(pump.isRedstoneBlocked() && level.getChunkSource().getChunkNow(chunk.x + 1, chunk.z) == null,
                        "loaded redstone blocks a pump without waking the outlet");
                level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), flags);
                FluidPumpBlockEntity.serverTick(level, pos, pump.getBlockState(), pump);
                check(!pump.isRedstoneBlocked() && level.getChunkSource().getChunkNow(chunk.x + 1, chunk.z) == null,
                        "unblocking an outlet cannot reopen its chunk");
                check(!level.getBlockTicks().hasScheduledTick(comparator, Blocks.COMPARATOR),
                        "empty barrel starts with an idle comparator");
                var input = meter.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.UP)
                        .orElseThrow(AssertionError::new);
                check(input.fill(new FluidStack(Fluids.WATER, RATE), IFluidHandler.FluidAction.EXECUTE) == RATE,
                        "ordinary Forge fill reaches the input barrel");
                check(level.getChunkSource().getChunkNow(chunk.x + 1, chunk.z) == null,
                        "committed Forge fill must not load a comparator chunk behind a conductor");
                check(level.getBlockTicks().hasScheduledTick(comparator, Blocks.COMPARATOR),
                        "loaded comparator behind the opposite conductor receives the change");
                FluidTankBlockEntity.serverTick(level, meterPos, meter.getBlockState(), meter);
                check(level.getChunkSource().getChunkNow(chunk.x + 1, chunk.z) == null,
                        "barrel comparator update must not load a missing chunk");
                var gauge = (FluidPipeBlockEntity) level.getBlockEntity(gaugePos);
                gauge.setFluidType(HbmFluids.WATER);
                check(gauge.getFluidType() == HbmFluids.WATER && level.getChunkSource().getChunkNow(chunk.x + 1, chunk.z) == null,
                        "changing the gauge fluid must not wake a chunk behind a conductor");
                var exhaust = (FluidDuctPaintableExhaustBlockEntity) level.getBlockEntity(exhaustPos);
                exhaust.setPaintedState(Blocks.STONE.defaultBlockState(), 0);
                check(exhaust.hasPaintedState() && level.getChunkSource().getChunkNow(chunk.x + 1, chunk.z) == null,
                        "painting an exhaust must not wake a chunk behind a conductor");
                level.getChunkAt(pos.east());
                Sink sink = install(level, pos.east(), Direction.WEST, Fluids.WATER);
                FluidPumpBlockEntity.serverTick(level, pos, pump.getBlockState(), pump);
                check(sink.stored() == RATE && pump.getTank().getFill() == 0, "loaded outlet resumes once");
                for (BlockPos cell : fixture) level.removeBlock(cell, false);
                level.getBlockTicks().clearArea(comparatorCell);
                helper.succeed();
            } finally {
                release.run();
            }
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "forgeFluidChunkBorder", timeoutTicks = 700)
    public static void forgeFluidRemotePortChecksSourceAndOriginChunks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos anchor = helper.absolutePos(new BlockPos(383424, 0, 145600));
        BlockPos target = new BlockPos((anchor.getX() & ~15) + 15, level.getMaxBuildHeight() - 32,
                (anchor.getZ() & ~15) + 8);
        BlockPos distant = target.east();
        ChunkPos chunk = new ChunkPos(target);
        HbmFluidConnector host = new HbmFluidConnector() {};
        // Keep the target loaded. Only the physical outlet of the first node and
        // the remote controller of the second node are in the disappearing chunk.
        HbmFluidNode outlet = HbmFluidNode.withConnectionPoints(Set.of(target.west(2)), HbmFluids.WATER,
                Set.of(new NodeConnection(target, Direction.WEST)));
        HbmFluidNode controller = HbmFluidNode.withConnectionPoints(Set.of(distant.south(3)), HbmFluids.WATER,
                Set.of(new NodeConnection(target.south(3), Direction.EAST)));
        FluidPort direct = FluidPort.of(-1, 0, 0, Direction.EAST);
        HbmFluidNet net = new HbmFluidNet(HbmFluids.WATER, 0);
        net.joinLink(outlet);
        net.joinLink(controller);
        Endpoint source = waterSource(200);
        net.addProvider(source);
        level.setChunkForced(chunk.x - 2, chunk.z, true);
        Runnable release = () -> {
            level.setChunkForced(chunk.x - 2, chunk.z, false);
            level.setChunkForced(chunk.x + 1, chunk.z, false);
        };
        class Border {
            int missingTicks;
            Sink first;
            Sink second;
            long reloadedAt;
        }
        Border border = new Border();
        try {
            level.getChunkAt(target);
            level.getChunkAt(distant);
            border.first = install(level, target, Direction.EAST, Fluids.WATER);
            border.second = install(level, target.south(3), Direction.WEST, Fluids.WATER);
            outlet.refreshExternalInputs(level, host, false);
            controller.refreshExternalInputs(level, host, false);
            check(net.update() == 2 * RATE, "both complete remote ports receive initially");
        } catch (RuntimeException | AssertionError failure) {
            release.run();
            throw failure;
        }
        helper.runAfterDelay(650, () -> {
            release.run();
            helper.fail("remote port border stalled");
        });
        helper.onEachTick(() -> {
            try {
                if (border.reloadedAt == 0L) {
                    if (level.getChunkSource().getChunkNow(chunk.x + 1, chunk.z) != null) {
                        check(border.missingTicks == 0, "neither remote outlet may reopen its chunk");
                        return;
                    }
                    outlet.refreshExternalInputs(level, host, false);
                    controller.refreshExternalInputs(level, host, false);
                    check(net.update() == 0 && net.getReceiverCount() == 0 && source.tank.getFill() == 200 - 2 * RATE,
                            "unavailable remote outlet or origin cancels the transfer even with a live target");
                    check(!HbmFluidUtil.tryProvideToPort(level, controller.getPos(), direct, HbmFluids.WATER, 0, source)
                            && HbmFluidUtil.tryProvideDirectlyToPort(level, controller.getPos(), direct,
                                    HbmFluids.WATER, 0, source) == 0
                            && !HbmFluidUtil.isLoadedPort(level, controller.getPos(), direct)
                            && source.tank.getFill() == 200 - 2 * RATE,
                            "an unloaded controller cannot use a still loaded direct port");
                    check(level.getChunkSource().getChunkNow(chunk.x + 1, chunk.z) == null,
                            "remote connection checks never load the missing chunk");
                    if (++border.missingTicks < 23) return;
                    level.setChunkForced(chunk.x + 1, chunk.z, true);
                    level.getChunkAt(distant);
                    border.reloadedAt = level.getGameTime();
                    return;
                }
                outlet.refreshExternalInputs(level, host, false);
                controller.refreshExternalInputs(level, host, false);
                if (net.getReceiverCount() < 2) {
                    check(level.getGameTime() - border.reloadedAt <= 20, "both remote faces rebind after reload");
                    return;
                }
                check(net.update() == 2 * RATE && border.first.stored() == 2 * RATE && border.second.stored() == 2 * RATE
                        && source.tank.getFill() == 200 - 4 * RATE, "both restored faces settle exactly once");
                level.removeBlock(target, false);
                level.removeBlock(target.south(3), false);
                release.run();
                helper.succeed();
            } catch (RuntimeException | AssertionError failure) {
                release.run();
                throw failure;
            }
        });
    }

    private static void settleBuffer(ServerLevel level, FluidTankBlockEntity tank) {
        FluidTankBlockEntity.serverTick(level, tank.getBlockPos(), tank.getBlockState(), tank);
        HbmFluidNodespace.rebuildChanged(level);
        FluidTankBlockEntity.serverTick(level, tank.getBlockPos(), tank.getBlockState(), tank);
        HbmFluidNet net = tank.getFluidNet(HbmFluids.WATER);
        check(net != null && net.isValid(), "buffer has a live network " + tank.getBlockState());
        net.update();
    }

    private static FluidPipeBlockEntity place(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, Block.UPDATE_ALL);
        var pipe = (FluidPipeBlockEntity) level.getBlockEntity(pos);
        check(pipe.getFluidNode() == null, "untyped pipe has no network " + state);
        pipe.setFluidType(HbmFluids.WATER);
        return pipe;
    }

    private static HbmFluidNet attach(ServerLevel level, FluidPipeBlockEntity pipe) {
        HbmFluidNodespace.rebuildChanged(level);
        FluidPipeBlockEntity.serverTick(level, pipe.getBlockPos(), pipe.getBlockState(), pipe);
        check(pipe.getFluidNet() != null, "expected active fluid network " + pipe.getBlockState());
        return pipe.getFluidNet();
    }

    private static Endpoint waterSource(int amount) {
        Endpoint source = new Endpoint(HbmFluids.WATER, 0, amount);
        source.tank.setFill(amount);
        return source;
    }

    private record Endpoint(HbmFluidTank tank, int rate, ConnectionPriority priority) implements HbmStandardFluidTransceiver {
        Endpoint(FluidType type, int pressure, int rate) {
            this(new HbmFluidTank(type, 1_000).withPressure(pressure), rate, ConnectionPriority.NORMAL);
        }

        @Override public List<HbmFluidTank> getAllTanks() { return List.of(tank); }
        @Override public List<HbmFluidTank> getSendingTanks() { return getAllTanks(); }
        @Override public List<HbmFluidTank> getReceivingTanks() { return getAllTanks(); }
        @Override public long getProviderSpeed(FluidType type, int pressure) { return rate; }
        @Override public long getReceiverSpeed(FluidType type, int pressure) { return rate; }
        @Override public ConnectionPriority getFluidPriority() { return priority; }
    }

    private static Sink install(ServerLevel level, BlockPos pos, Direction inputSide, Fluid fluid) {
        level.setBlock(pos, Blocks.BARREL.defaultBlockState(), Block.UPDATE_ALL);
        level.removeBlockEntity(pos);
        Sink sink = new Sink(pos, level.getBlockState(pos), inputSide, fluid);
        level.setBlockEntity(sink);
        return sink;
    }

    private static final class MeteredTank extends FluidTank {
        int writes;
        int simulations;
        int executeLimit = RATE;
        int drainLimit = Integer.MAX_VALUE;
        int drainProbes;
        int drains;
        boolean outputOnly;
        Runnable onDrainProbe;
        Runnable onDrain;
        boolean virtual;
        boolean mutateSimulation;
        Runnable onSimulate;
        Runnable onExecute;
        FluidStack lastProbe;
        FluidStack lastOffer;

        MeteredTank(Fluid fluid) {
            super(CAPACITY, stack -> stack.getFluid() == fluid);
        }

        @Override
        public int getTanks() {
            return virtual ? 0 : super.getTanks();
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return !outputOnly && super.isFluidValid(tank, stack);
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            FluidStack request = resource.copy();
            if (action.execute()) {
                drains++;
                request.setAmount(Math.min(request.getAmount(), drainLimit));
            } else {
                drainProbes++;
            }
            FluidStack result = super.drain(request, action);
            Runnable callback = action.execute() ? onDrain : onDrainProbe;
            if (callback != null) callback.run();
            return result;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (outputOnly) return 0;
            if (action.execute()) {
                lastOffer = resource;
                writes++;
                if (onExecute != null) {
                    onExecute.run();
                }
            }
            FluidStack limited = resource.copy();
            limited.setAmount(Math.min(resource.getAmount(), action.execute() ? executeLimit : RATE));
            int accepted = super.fill(limited, action);
            if (action.simulate()) {
                lastProbe = resource;
                simulations++;
                if (mutateSimulation) {
                    resource.setAmount(0);
                    resource.getOrCreateTag().putBoolean("probe", true);
                }
                if (onSimulate != null) {
                    onSimulate.run();
                }
            }
            return accepted;
        }
    }

    /** A sided Forge handler with no HBM connection or tank interfaces. */
    private static final class Sink extends BarrelBlockEntity {
        private final Direction inputSide;
        private final MeteredTank tank;
        private LazyOptional<IFluidHandler> cap;
        private int queries;

        private Sink(BlockPos pos, BlockState state, Direction inputSide, Fluid fluid) {
            super(pos, state);
            this.inputSide = inputSide;
            tank = new MeteredTank(fluid);
            cap = LazyOptional.of(() -> tank);
        }

        int stored() {
            return tank.getFluidAmount();
        }

        @Override
        public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
            if (capability == ForgeCapabilities.FLUID_HANDLER) {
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
