package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.HorizontalMachineBlock;
import com.hbm.ntm.blockentity.BigAssTankBlockEntity;
import com.hbm.ntm.blockentity.CombinationOvenBlockEntity;
import com.hbm.ntm.blockentity.FluidPumpBlockEntity;
import com.hbm.ntm.blockentity.FluidTankBlockEntity;
import com.hbm.ntm.blockentity.RadiolysisBlockEntity;
import com.hbm.ntm.fluid.HbmFluidContainerRegistry;
import com.hbm.ntm.fluid.HbmFluidContainerRules;
import com.hbm.ntm.fluid.HbmFluidContainerRules.ContainerKind;
import com.hbm.ntm.fluid.HbmFluidCopiable;
import com.hbm.ntm.fluid.HbmFluidForgeMappings;
import com.hbm.ntm.fluid.HbmFluidItemTransfer;
import com.hbm.ntm.fluid.HbmFluidNodespace;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.HbmStandardFluidSender;
import com.hbm.ntm.item.HbmFluidContainerItem;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@PrefixGameTestTemplate(false)
public final class ForgeFluidIoGameTests {
    private static final int ACCEPTED = 13;

    private ForgeFluidIoGameTests() {
    }

    public static void register(RegisterGameTestsEvent event) {
        event.register(ForgeFluidIoGameTests.class);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fluidPortGeometry", timeoutTicks = 200)
    public static void soyuzRetainsExactLegacyPortGeometryAndLowerRemoteInput(GameTestHelper helper) throws Exception {
        var block = (com.hbm.ntm.block.LegacyVisibleMultiblockMachineBlock) ModBlocks.SOYUZ_LAUNCHER.get();
        var method = com.hbm.ntm.blockentity.SoyuzLauncherBlockEntity.class
                .getDeclaredMethod("getNetworkFluidPorts", com.hbm.ntm.fluid.FluidType.class);
        method.setAccessible(true);
        var expected = new java.util.LinkedHashSet<com.hbm.ntm.fluid.HbmFluidUtil.FluidPort>();
        // TileEntitySoyuzLauncher#getConPos is world-aligned, independent of placement facing.
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            Direction tangent = direction.getClockWise();
            for (int i = -6; i <= 6; i++) {
                for (int y : new int[] {0, -1}) {
                    expected.add(com.hbm.ntm.fluid.HbmFluidUtil.FluidPort.of(
                            direction.getStepX() * 7 + tangent.getStepX() * i, y,
                            direction.getStepZ() * 7 + tangent.getStepZ() * i, direction));
                }
            }
        }
        check(expected.size() == 104, "Soyuz exact old 4 x 13 x 2 remote scan");
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            var state = block.defaultBlockState().setValue(HorizontalMachineBlock.FACING, facing);
            var host = new com.hbm.ntm.blockentity.SoyuzLauncherBlockEntity(BlockPos.ZERO, state);
            @SuppressWarnings("unchecked")
            var actual = (Iterable<com.hbm.ntm.fluid.HbmFluidUtil.FluidPort>) method.invoke(host, HbmFluids.KEROSENE);
            var actualSet = new java.util.LinkedHashSet<com.hbm.ntm.fluid.HbmFluidUtil.FluidPort>();
            actual.forEach(actualSet::add);
            check(expected.equals(actualSet), "Soyuz source scan remains fixed for facing " + facing);
            var layout = block.definition().layout(state);
            int open = 0, blocked = 0, proxy = 0, ordinary = 0;
            for (var port : actualSet) {
                var connector = port.offset();
                var face = connector.relative(port.direction().getOpposite());
                check(layout.containsOffset(face), "Soyuz scan always has a structural neighbor " + port);
                if (layout.containsOffset(connector)) {
                    blocked++;
                } else {
                    open++;
                    if (layout.proxyMode(face).fluid()) proxy++; else ordinary++;
                }
            }
            check(open == 88 && blocked == 16 && proxy == 44 && ordinary == 44,
                    "Soyuz legacy 88 open / 16 redundant points, 44 proxy / 44 ordinary " + facing);
        }
        var level = helper.getLevel();
        var anchor = helper.absolutePos(BlockPos.ZERO);
        var pos = new BlockPos(anchor.getX() + 50480, level.getMaxBuildHeight() - 80, anchor.getZ() + 50320);
        var state = block.defaultBlockState().setValue(HorizontalMachineBlock.FACING, Direction.EAST);
        var layout = block.definition().layout(state);
        var heldChunks = new java.util.ArrayList<net.minecraft.world.level.ChunkPos>();
        for (int x = (pos.getX() - 12) >> 4; x <= (pos.getX() + 12) >> 4; x++) {
            for (int z = (pos.getZ() - 12) >> 4; z <= (pos.getZ() + 12) >> 4; z++) {
                // This fixture waits for a later server tick far outside the template's chunk tickets.
                // Keep the core, real structure and remote pipe loaded through that wait.
                var chunk = new net.minecraft.world.level.ChunkPos(x, z);
                heldChunks.add(chunk);
                level.setChunkForced(x, z, true);
                level.getChunk(x, z);
            }
        }
        for (var offset : layout.offsets()) level.removeBlock(pos.offset(offset), false);
        level.setBlock(pos, state, Block.UPDATE_ALL);
        ((com.hbm.ntm.multiblock.LegacyMultiblockPlaceable) block)
                .completeDirectMultiblockPlacement(level, pos, state, null, ItemStack.EMPTY);
        var host = (com.hbm.ntm.blockentity.SoyuzLauncherBlockEntity) level.getBlockEntity(pos);
        var connector = pos.offset(7, -1, 0);
        var face = connector.west();
        check(!layout.proxyMode(face.subtract(pos)).fluid() && level.isEmptyBlock(connector)
                && !level.isEmptyBlock(face), "Soyuz lower open scan point has ordinary structure behind it");
        int delay = 20 - (int) (level.getGameTime() % 20L);
        helper.startSequence().thenIdle(delay).thenExecute(() -> {
            try {
                check(level.getGameTime() % 20L == 0L, "Soyuz real twenty-tick receiver pass");
                for (var type : List.of(HbmFluids.KEROSENE, HbmFluids.OXYGEN)) {
                    for (int replacement = 0; replacement < 2; replacement++) {
                        level.setBlock(connector, ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState(), Block.UPDATE_ALL);
                        var pipe = (com.hbm.ntm.blockentity.FluidPipeBlockEntity) level.getBlockEntity(connector);
                        pipe.setFluidType(type);
                        pipe.refreshFluidNode();
                        HbmFluidNodespace.tick(level);
                        var target = host.getReceivingTanks().stream().filter(t -> t.getTankType() == type).findFirst().orElseThrow();
                        target.setFill(0);
                        check(com.hbm.ntm.fluid.HbmFluidUtil.isLoadedPort(level, pos,
                                com.hbm.ntm.fluid.HbmFluidUtil.FluidPort.of(7, -1, 0, Direction.EAST)),
                                "Soyuz fixture keeps every chunk required by sourceLoaded available");
                        com.hbm.ntm.blockentity.SoyuzLauncherBlockEntity.serverTick(level, pos, state, host);
                        var node = HbmFluidNodespace.getNode(level, connector, type);
                        var net = node == null ? null : node.getFluidNet();
                        check(net != null && net.isValid(), "Soyuz lower pipe has a valid network");
                        String diagnostic = "type=" + type.getName() + " replacement=" + replacement
                                + " hostLoaded=" + host.isLoaded() + " sameCore=" + (level.getBlockEntity(pos) == host)
                                + " targetPressure=" + target.getPressure() + " demand=" + host.getDemand(type, 0)
                                + " speed=" + host.getReceiverSpeed(type, 0) + " snapshot=" + net.createDebugSnapshot();
                        check(host.isLoaded() && level.getBlockEntity(pos) == host,
                                "Soyuz actual core stays loaded before transfer: " + diagnostic);
                        check(host.getDemand(type, 0) >= 503 && host.getReceiverSpeed(type, 0) >= 503,
                                "Soyuz source capacity and speed accept the full fixture amount: " + diagnostic);
                        check(net.getReceiverCount() > 0,
                                "Soyuz production ticker subscribes its lower remote receiver: " + diagnostic);
                        var sourceTank = new HbmFluidTank(type, 503);
                        sourceTank.setFill(503);
                        net.addProvider(new HbmStandardFluidSender() {
                            public List<HbmFluidTank> getSendingTanks() { return List.of(sourceTank); }
                            public List<HbmFluidTank> getAllTanks() { return List.of(sourceTank); }
                        });
                        long transferred = net.update();
                        check(target.getFill() == 503 && sourceTank.getFill() == 0,
                                "Soyuz lower remote input balances exact transfer: target=" + target.getFill()
                                        + " source=" + sourceTank.getFill() + " transferred=" + transferred
                                        + " before=" + diagnostic + " after=" + net.createDebugSnapshot());
                        target.setFill(0);
                        level.removeBlock(connector, false);
                        HbmFluidNodespace.rebuildChanged(level);
                        check(level.getBlockEntity(pos) == host && !level.isEmptyBlock(face),
                                "Soyuz pipe replacement preserves real structure and core");
                    }
                }
            } finally {
                level.removeBlock(connector, false);
                level.removeBlock(pos, false);
                for (var offset : layout.offsets()) level.removeBlock(pos.offset(offset), false);
                HbmFluidNodespace.rebuildChanged(level);
                for (var chunk : heldChunks) level.setChunkForced(chunk.x, chunk.z, false);
            }
        }).thenSucceed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "forgeFluidItems")
    public static void forgeFluidContainerShellsSurviveTerminalTransfers(GameTestHelper helper) {
        for (ContainerKind kind : ContainerKind.values()) {
            ItemStack empty = HbmFluidContainerRegistry.emptyContainer(kind);
            if (kind == ContainerKind.FLUID_PACK) {
                check(!empty.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).isPresent()
                        && !HbmFluidContainerRegistry.fullContainer(kind, HbmFluids.WATER)
                                .getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).isPresent(), "fluid packs stay sealed");
                continue;
            }
            var type = HbmFluids.all().stream().filter(t -> HbmFluidContainerRules.accepts(kind, t)
                    && HbmFluidForgeMappings.canExport(t)).findFirst().orElseThrow();
            var full = HbmFluidContainerRegistry.fullContainer(kind, type);
            var item = (HbmFluidContainerItem) full.getItem();
            int capacity = item.getCapacity();
            var resource = HbmFluidForgeMappings.toForge(type, capacity);
            empty.setHoverName(Component.literal("return " + kind));
            empty.getOrCreateTag().putInt("marker", 123);
            // Like AE, process a one-item copy and replace the cursor with getContainer().
            var fill = itemHandler(empty.copy());
            check(fill.getTankCapacity(0) == capacity && fill.fill(resource, FluidAction.SIMULATE) == capacity
                    && ItemStack.matches(empty, fill.getContainer()), kind + " fill preview");
            check(fill.fill(resource, FluidAction.EXECUTE) == capacity && fill.getContainer().is(item)
                    && item.getFill(fill.getContainer()) == capacity, kind + " fill");
            var drain = itemHandler(fill.getContainer().copy());
            check(drain.drain(resource, FluidAction.SIMULATE).isFluidStackIdentical(resource)
                    && ItemStack.matches(fill.getContainer(), drain.getContainer()), kind + " drain preview");
            check(drain.drain(37, FluidAction.EXECUTE).getAmount() == 37 && drain.getContainer().is(item)
                    && item.getFill(drain.getContainer()) == capacity - 37, kind + " partial drain");
            check(drain.drain(resource, FluidAction.EXECUTE).getAmount() == capacity - 37
                    && ItemStack.matches(empty, drain.getContainer()), kind + " return exact shell with unrelated NBT");
            check(drain.drain(capacity, FluidAction.EXECUTE).isEmpty()
                    && drain.fill(resource, FluidAction.EXECUTE) == capacity
                    && ItemStack.matches(fill.getContainer(), drain.getContainer()), kind + " reuse handler");
            var tank = new HbmFluidTank(type, capacity);
            tank.setFill(capacity - 1);
            check(!HbmFluidItemTransfer.fillItemFromTank(empty, tank, capacity, false).moved()
                    && tank.getFill() == capacity - 1, kind + " HBM still requires a whole container");
        }
        check(!new ItemStack(ModItems.FLUID_BARREL_INFINITE.get())
                .getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).isPresent(), "infinite barrel stays excluded");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "forgeFluidItems")
    public static void forgeFluidContainerRejectsUnsafeTransfers(GameTestHelper helper) {
        var empty = HbmFluidContainerRegistry.emptyContainer(ContainerKind.FLUID_TANK);
        var water = new FluidStack(Fluids.WATER, 37);
        var tagged = water.copy();
        tagged.getOrCreateTag().putBoolean("variant", true);
        var handler = itemHandler(empty.copy());
        check(handler.fill(tagged, FluidAction.EXECUTE) == 0 && ItemStack.matches(empty, handler.getContainer()),
                "reject fluid variants without consuming the empty shell");
        check(handler.fill(water, FluidAction.EXECUTE) == 37, "partial fill");
        var partial = handler.getContainer().copy();
        check(handler.fill(new FluidStack(Fluids.LAVA, 1), FluidAction.EXECUTE) == 0
                && handler.drain(tagged, FluidAction.EXECUTE).isEmpty()
                && ItemStack.matches(partial, handler.getContainer()), "wrong fluid or variant preserves contents");
        var stacked = itemHandler(empty.copyWithCount(2));
        check(stacked.fill(water, FluidAction.EXECUTE) == 0 && stacked.getContainer().getCount() == 2,
                "caller must split stacks first");
        var item = (HbmFluidContainerItem) partial.getItem();
        var pressurized = item.createFilledStack(HbmFluids.WATER, 37, 1);
        var blocked = itemHandler(pressurized.copy());
        check(blocked.fill(water, FluidAction.EXECUTE) == 0 && blocked.drain(37, FluidAction.EXECUTE).isEmpty()
                && ItemStack.matches(pressurized, blocked.getContainer()), "pressure remains HBM-only");
        helper.succeed();
    }

    private static IFluidHandlerItem itemHandler(ItemStack stack) {
        return stack.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM)
                .orElseThrow(() -> new GameTestAssertException("Missing fluid handler for " + stack));
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidIo")
    public static void forgeFluidStorageModesAndRemoteEndpoints(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(8, 4, 8));
        for (Block block : List.of(ModBlocks.BARREL_PLASTIC.get(), ModBlocks.BARREL_STEEL.get(),
                ModBlocks.BARREL_TCALLOY.get(), ModBlocks.BARREL_ANTIMATTER.get(), ModBlocks.MACHINE_FLUIDTANK.get(),
                ModBlocks.MACHINE_BAT9000.get(), ModBlocks.MACHINE_ORBUS.get(), ModBlocks.MACHINE_BIGASSTANK.get())) {
            level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
            var host = (FluidTankBlockEntity) level.getBlockEntity(pos);
            Direction side = Direction.EAST;
            BlockPos port = pos.east();
            if (block == ModBlocks.MACHINE_FLUIDTANK.get()) {
                side = host.getBlockState().getValue(HorizontalMachineBlock.FACING);
                port = pos.relative(side, 2).relative(side.getClockWise());
            } else if (block == ModBlocks.MACHINE_BAT9000.get()) {
                port = pos.offset(3, 0, -1);
            } else if (block == ModBlocks.MACHINE_ORBUS.get()) {
                side = Direction.DOWN;
                port = pos.below();
            } else if (block == ModBlocks.MACHINE_BIGASSTANK.get()) {
                side = host.getBlockState().getValue(HorizontalMachineBlock.FACING);
                port = pos.relative(side, 7);
            }
            var sink = install(level, port, side.getOpposite());
            host.setIdentifiedType(HbmFluids.WATER);
            host.getTank().setFill(800);
            host.setMode(FluidTankBlockEntity.MODE_INPUT);
            tickStorage(level, host);
            check(sink.writes == 0 && host.getTank().getFill() == 800, "input must not push " + block);
            host.setMode(FluidTankBlockEntity.MODE_OUTPUT);
            long offer = Math.min(host.getTank().getFill(), host.getProviderSpeed(HbmFluids.WATER, 0));
            tickStorage(level, host);
            check(sink.simulations == 1 && sink.lastOffer == offer, "direct output honors native speed " + block);
            check(sink.writes == 1 && sink.getFluidAmount() == ACCEPTED && host.getTank().getFill() == 800 - ACCEPTED,
                    "output debits only the actual insertion " + block);
            if (host instanceof BigAssTankBlockEntity big) {
                big.setTilted(true);
                tickStorage(level, host);
                check(sink.writes == 1 && host.getTank().getFill() == 800 - ACCEPTED,
                        "tilt blocks a previously connected direct output");
                big.setTilted(false);
            }
            host.setMode(FluidTankBlockEntity.MODE_BUFFER);
            tickStorage(level, host);
            HbmFluidNodespace.rebuildChanged(level);
            tickStorage(level, host);
            var net = host.getFluidNet(HbmFluids.WATER);
            check(net != null && net.isValid() && sink.writes == 1, "buffer waits for network settlement " + block);
            net.update();
            check(sink.writes == 2 && sink.getFluidAmount() == 2 * ACCEPTED
                    && host.getTank().getFill() == 800 - sink.getFluidAmount(), "buffer conserves fluid " + block);
            if (host instanceof BigAssTankBlockEntity big) {
                big.setTilted(true);
                tickStorage(level, host);
                net.update();
                check(sink.writes == 2, "tilt closes a previously connected external endpoint");
            }
            host.setMode(FluidTankBlockEntity.MODE_NONE);
            tickStorage(level, host);
            net.update();
            check(sink.writes == 2 && host.getTank().getFill() == 800 - 2 * ACCEPTED,
                    "disabled storage retires the previous buffer endpoint " + block);
            level.removeBlock(pos, false);
            level.removeBlock(port, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidIo")
    public static void forgeFluidPumpObeysSidedFlowAndPower(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(8, 4, 8));
        var state = ModBlocks.FLUID_PUMP.get().defaultBlockState().setValue(HorizontalMachineBlock.FACING, Direction.SOUTH);
        level.setBlock(pos, state, Block.UPDATE_ALL);
        var pump = (FluidPumpBlockEntity) level.getBlockEntity(pos);
        var inlet = install(level, pos.west(), Direction.EAST);
        var outlet = install(level, pos.east(), Direction.WEST);
        var side = install(level, pos.north(), Direction.SOUTH);
        pump.setIdentifiedType(HbmFluids.WATER);
        pump.getTank().setFill(100);
        FluidPumpBlockEntity.serverTick(level, pos, state, pump);
        check(inlet.writes == 0 && side.writes == 0 && outlet.writes == 1 && outlet.getFluidAmount() == ACCEPTED,
                "only the pump outlet may push");
        check(pump.getTank().getFill() == 100 - ACCEPTED, "pump debits actual insertion");
        level.setBlock(pos.above(), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        FluidPumpBlockEntity.serverTick(level, pos, state, pump);
        check(pump.isRedstoneBlocked() && outlet.writes == 1, "redstone blocks active output");
        level.removeBlock(pos.above(), false);
        outlet.setFluid(water(outlet.getCapacity() - 7));
        FluidPumpBlockEntity.serverTick(level, pos, state, pump);
        check(outlet.getFluidAmount() == outlet.getCapacity() && pump.getTank().getFill() == 100 - ACCEPTED - 7,
                "unpowered pump fills only the last seven mB");
        for (int i = 0; i < 32; ++i) {
            FluidPumpBlockEntity.serverTick(level, pos, state, pump);
        }
        check(outlet.simulations <= 34 && outlet.writes == 2 && pump.getTank().getFill() == 100 - ACCEPTED - 7,
                "a full tank needs at most one simulation per pass and no writes");
        outlet.drain(9, FluidAction.EXECUTE);
        FluidPumpBlockEntity.serverTick(level, pos, state, pump);
        check(outlet.writes == 3 && outlet.getFluidAmount() == outlet.getCapacity()
                && pump.getTank().getFill() == 100 - ACCEPTED - 7 - 9, "pump resumes as space returns");
        pump.setPressure(1);
        pump.getTank().setFill(100);
        outlet.drain(50, FluidAction.EXECUTE);
        FluidPumpBlockEntity.serverTick(level, pos, state, pump);
        check(outlet.writes == 3 && pump.getTank().getFill() == 100, "pressurized fluid stays in HBM");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidIo")
    public static void forgeFluidAutomationRespectsModeAndPressure(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(8, 4, 8));
        var state = ModBlocks.FLUID_PUMP.get().defaultBlockState().setValue(HorizontalMachineBlock.FACING, Direction.SOUTH);
        level.setBlock(pos, state, Block.UPDATE_ALL);
        var pump = (FluidPumpBlockEntity) level.getBlockEntity(pos);
        check(!pump.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.NORTH).isPresent(), "closed pump face");
        var untyped = pump.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.WEST).orElse(null);
        check(untyped == null || (!untyped.isFluidValid(0, water(1)) && untyped.fill(water(20), FluidAction.EXECUTE) == 0),
                "automation cannot encode the pump");
        pump.setIdentifiedType(HbmFluids.WATER);
        var input = pump.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.WEST).orElseThrow(AssertionError::new);
        var output = pump.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.EAST).orElseThrow(AssertionError::new);
        check(input.fill(new FluidStack(Fluids.LAVA, 10), FluidAction.EXECUTE) == 0
                && output.fill(water(10), FluidAction.EXECUTE) == 0, "fixed fluid and output direction");
        check(input.fill(water(120), FluidAction.SIMULATE) == 100 && pump.getTank().getFill() == 0,
                "simulated fill is capacity-limited and read-only");
        check(input.fill(water(70), FluidAction.EXECUTE) == 70 && input.drain(10, FluidAction.EXECUTE).isEmpty(),
                "only the outlet may drain");
        check(output.drain(water(20), FluidAction.SIMULATE).getAmount() == 20 && pump.getTank().getFill() == 70,
                "simulated drain is read-only");
        check(output.drain(water(20), FluidAction.EXECUTE).getAmount() == 20 && pump.getTank().getFill() == 50,
                "typed drain debits the requested fluid");
        level.setBlock(pos.above(), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        FluidPumpBlockEntity.serverTick(level, pos, state, pump);
        check(output.drain(1, FluidAction.EXECUTE).isEmpty() && output.drain(water(1), FluidAction.EXECUTE).isEmpty(),
                "retained outlet cannot bypass redstone");
        var unsided = pump.getCapability(ForgeCapabilities.FLUID_HANDLER, null).orElse(null);
        check(unsided == null || unsided.drain(1, FluidAction.EXECUTE).isEmpty(), "redstone also closes unsided output");
        var poweredInput = pump.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.WEST).orElseThrow(AssertionError::new);
        check(poweredInput.fill(water(20), FluidAction.EXECUTE) == 20 && pump.getTank().getFill() == 70,
                "redstone leaves the inlet open");
        level.removeBlock(pos.above(), false);
        FluidPumpBlockEntity.serverTick(level, pos, state, pump);
        var reopened = pump.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.EAST).orElseThrow(AssertionError::new);
        var inlet = pump.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.WEST).orElseThrow(AssertionError::new);
        pump.setBufferSize(7);
        check(pump.getTank().getFill() == 70 && reopened.drain(20, FluidAction.EXECUTE).getAmount() == 20,
                "shrinking the buffer preserves its old contents");
        check(inlet.fill(water(20), FluidAction.SIMULATE) == 0 && inlet.fill(water(20), FluidAction.EXECUTE) == 0
                && pump.getTank().getFill() == 50, "same-tick refill cannot restore excess above the new limit");
        check(reopened.drain(50, FluidAction.EXECUTE).getAmount() == 50
                && inlet.fill(water(20), FluidAction.EXECUTE) == 7 && pump.getTank().getFill() == 7,
                "the requested size applies as soon as excess fluid drains");
        pump.setBufferSize(100);
        pump.setPressure(1);
        pump.getTank().setFill(50);
        var pressurized = pump.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.EAST).orElseThrow(AssertionError::new);
        check(pressurized.getFluidInTank(0).isEmpty() && pressurized.drain(10, FluidAction.EXECUTE).isEmpty()
                && input.fill(water(10), FluidAction.EXECUTE) == 0 && pump.getTank().getFill() == 50,
                "standard Forge IO cannot change pressurized contents");
        var resetPressure = new CompoundTag();
        resetPressure.putByte("pressure", (byte) 0);
        pump.setBufferSize(7);
        pump.receiveControl(resetPressure);
        check(input.fill(water(20), FluidAction.EXECUTE) == 7 && pump.getTank().getFill() == 7,
                "clearing old pressure applies the reduced inlet limit immediately");
        pump.setBufferSize(0);
        check(reopened.drain(7, FluidAction.EXECUTE).getAmount() == 7
                && input.fill(water(20), FluidAction.EXECUTE) == 0 && pump.getTank().getFill() == 0,
                "zero buffer allows the last drain and no refill");
        pump.setBufferSize(100);
        pump.setIdentifiedType(HbmFluids.NONE);
        check(!pump.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.WEST).isPresent(),
                "clearing the identifier closes the inlet");
        var copied = new CompoundTag();
        copied.putIntArray(HbmFluidCopiable.TAG_FLUID_IDS, new int[]{HbmFluids.WATER.getId()});
        check(pump.pasteFluidSettings(copied, 0, null, false), "paste pump identifier");
        var priorInput = pump.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.WEST);
        check(priorInput.orElseThrow(AssertionError::new).fill(water(40), FluidAction.EXECUTE) == 40,
                "pasting the identifier reopens the inlet");
        check(!pump.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.NORTH).isPresent()
                        && !pump.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.SOUTH).isPresent(),
                "inactive faces are closed before rotation");
        level.setBlock(pos, state.setValue(HorizontalMachineBlock.FACING, Direction.EAST), Block.UPDATE_ALL);
        check(level.getBlockEntity(pos) == pump && !priorInput.isPresent()
                        && !pump.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.WEST).isPresent(),
                "rotation invalidates the old inlet");
        var rotatedInput = pump.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.SOUTH).orElseThrow(AssertionError::new);
        var rotatedOutput = pump.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.NORTH).orElseThrow(AssertionError::new);
        check(rotatedInput.fill(water(10), FluidAction.EXECUTE) == 10
                        && rotatedOutput.drain(50, FluidAction.EXECUTE).getAmount() == 50,
                "rotation refreshes cached closed faces and preserves contents");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidIo")
    public static void forgeFluidCombinationOvenSendsOncePerPass(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(8, 4, 8));
        int delay = 20 - (int) (level.getGameTime() % 20L);
        helper.startSequence().thenIdle(delay).thenExecute(() -> {
            check(level.getGameTime() % 20L == 0L, "oven output pass");
            level.setBlock(pos, ModBlocks.FURNACE_COMBINATION.get().defaultBlockState(), Block.UPDATE_ALL);
            var oven = (CombinationOvenBlockEntity) level.getBlockEntity(pos);
            var east = install(level, pos.east(2), Direction.WEST);
            var top = install(level, pos.above(2), Direction.DOWN);
            var bottom = install(level, pos.below(), Direction.UP);
            oven.getTank().setTankType(HbmFluids.WATER);
            oven.getTank().setFill(800);
            CombinationOvenBlockEntity.serverTick(level, pos, oven.getBlockState(), oven);
            check(east.simulations == 1 && top.simulations == 1 && bottom.simulations == 0
                            && east.writes == 1 && top.writes == 1 && bottom.writes == 0,
                    "one send per enabled oven port");
            check(east.getFluidAmount() == ACCEPTED && top.getFluidAmount() == ACCEPTED
                    && oven.getTank().getFill() == 800 - 2 * ACCEPTED, "oven debits each insertion once");
        }).thenSucceed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidIo")
    public static void forgeFluidIndustrialMachinesSendOncePerPass(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(8, 4, 8));
        int delay = 20 - (int) (level.getGameTime() % 20L);
        helper.startSequence().thenIdle(delay).thenExecute(() -> {
            check(level.getGameTime() % 20L == 0L, "industrial connection pass");
            for (var block : List.of(ModBlocks.MACHINE_BLAST_FURNACE.get(), ModBlocks.MACHINE_STRAND_CASTER.get(),
                    ModBlocks.MACHINE_RADIOLYSIS.get(), ModBlocks.MACHINE_HEPHAESTUS.get(),
                    ModBlocks.MACHINE_CATALYTIC_CRACKER.get(), ModBlocks.MACHINE_CATALYTIC_REFORMER.get(),
                    ModBlocks.MACHINE_FRACTION_TOWER.get(), ModBlocks.MACHINE_COKER.get(),
                    ModBlocks.MACHINE_HYDROTREATER.get(), ModBlocks.MACHINE_VACUUM_DISTILL.get())) {
                var state = block.defaultBlockState();
                if (state.hasProperty(HorizontalMachineBlock.FACING)) {
                    state = state.setValue(HorizontalMachineBlock.FACING, Direction.NORTH);
                }
                level.setBlock(pos, state, Block.UPDATE_ALL);
                var host = level.getBlockEntity(pos);
                if (host instanceof RadiolysisBlockEntity radiolysis) {
                    radiolysis.getInputTank().setTankType(HbmFluids.WATER);
                }
                // Resolve the machine's real recipe outputs before filling them individually.
                @SuppressWarnings("unchecked")
                var ticker = (BlockEntityTicker<BlockEntity>) ((EntityBlock) block).getTicker(level, state, host.getType());
                check(ticker != null, "registered server ticker " + block);
                ticker.tick(level, pos, host.getBlockState(), host);
                var port = pos.east(2);
                var inputSide = Direction.WEST;
                if (block == ModBlocks.MACHINE_STRAND_CASTER.get()) {
                    port = port.south();
                } else if (block == ModBlocks.MACHINE_CATALYTIC_CRACKER.get()
                        || block == ModBlocks.MACHINE_CATALYTIC_REFORMER.get()) {
                    port = pos.north(block == ModBlocks.MACHINE_CATALYTIC_CRACKER.get() ? 4 : 2).east();
                    inputSide = Direction.SOUTH;
                } else if (block == ModBlocks.MACHINE_COKER.get() || block == ModBlocks.MACHINE_HYDROTREATER.get()
                        || block == ModBlocks.MACHINE_VACUUM_DISTILL.get()) {
                    port = port.north();
                }
                var outputs = ((HbmStandardFluidSender) host).getSendingTanks();
                check(!outputs.isEmpty(), "industrial output tanks " + block);
                for (var output : outputs) {
                    var expected = HbmFluidForgeMappings.toForge(output.getTankType(), ACCEPTED);
                    check(!expected.isEmpty() && output.getPressure() == 0, "mapped industrial product " + block);
                    var sink = install(level, port, inputSide);
                    output.setFill(400);
                    ticker.tick(level, pos, host.getBlockState(), host);
                    check(sink.simulations == 1 && sink.writes == 1
                                    && sink.getFluidAmount() == ACCEPTED && sink.getFluid().isFluidEqual(expected)
                                    && output.getFill() == 400 - ACCEPTED,
                            "single industrial transfer " + block + " " + output.getTankType() + " writes=" + sink.writes);
                    output.setFill(0);
                    level.removeBlock(port, false);
                }
                level.removeBlock(pos, false);
            }
        }).thenSucceed();
    }

    private static void tickStorage(ServerLevel level, FluidTankBlockEntity host) {
        FluidTankBlockEntity.serverTick(level, host.getBlockPos(), host.getBlockState(), host);
    }

    private static FluidStack water(int amount) {
        return new FluidStack(Fluids.WATER, amount);
    }

    private static MeteredTank install(ServerLevel level, BlockPos pos, Direction inputSide) {
        level.setBlock(pos, Blocks.BARREL.defaultBlockState(), Block.UPDATE_ALL);
        level.removeBlockEntity(pos);
        var sink = new Sink(pos, level.getBlockState(pos), inputSide);
        level.setBlockEntity(sink);
        return sink.tank;
    }

    /** Demand can shrink between simulation and execution. Count every attempted write, including rejected ones. */
    private static final class MeteredTank extends FluidTank {
        private int writes;
        private int simulations;
        private int lastOffer;

        private MeteredTank() {
            super(1_000);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (action.execute()) {
                writes++;
            } else {
                simulations++;
                lastOffer = resource.getAmount();
            }
            int limit = action.simulate() ? 37 : ACCEPTED;
            return super.fill(new FluidStack(resource, Math.min(resource.getAmount(), limit)), action);
        }
    }

    private static final class Sink extends BarrelBlockEntity {
        private final Direction inputSide;
        private final MeteredTank tank = new MeteredTank();
        private final LazyOptional<IFluidHandler> cap = LazyOptional.of(() -> tank);

        private Sink(BlockPos pos, BlockState state, Direction inputSide) {
            super(pos, state);
            this.inputSide = inputSide;
        }

        @Override
        public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
            if (capability == ForgeCapabilities.FLUID_HANDLER) {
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
