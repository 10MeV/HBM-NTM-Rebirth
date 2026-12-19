package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.HorizontalMachineBlock;
import com.hbm.ntm.blockentity.CompressorBlockEntity;
import com.hbm.ntm.blockentity.DroneCrateBlockEntity;
import com.hbm.ntm.blockentity.FluidPumpBlockEntity;
import com.hbm.ntm.blockentity.FluidTankBlockEntity;
import com.hbm.ntm.fluid.ForgeFluidHandlerAdapter;
import com.hbm.ntm.fluid.ForgeRecipeFluidHandlerAdapter;
import com.hbm.ntm.fluid.HbmFluidForgeMappings;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.HbmStandardFluidReceiver;
import com.hbm.ntm.fluid.HbmStandardFluidTransceiver;
import com.hbm.ntm.item.FluidIdentifierItem;
import com.hbm.ntm.multiblock.LegacyProxyDelegateProvider;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.IntConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class ForgeFluidPassiveGameTests {
    private ForgeFluidPassiveGameTests() {
    }

    public static void register(RegisterGameTestsEvent event) {
        event.register(ForgeFluidPassiveGameTests.class);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPassive")
    public static void forgeFluidDroneCrateTracksModeAndIdentifier(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(8, 4, 8));
        level.setBlock(pos, ModBlocks.DRONE_CRATE.get().defaultBlockState(), Block.UPDATE_ALL);
        var crate = (DroneCrateBlockEntity) level.getBlockEntity(pos);
        var capability = ForgeCapabilities.FLUID_HANDLER;
        check(!crate.getCapability(capability, Direction.DOWN).isPresent(), "item crate exposes no fluid IO");
        crate.handleLegacyButton(null, 0, DroneCrateBlockEntity.CONTROL_TOGGLE_MODE);
        crate.handleLegacyButton(null, 0, DroneCrateBlockEntity.CONTROL_TOGGLE_TYPE);
        check(!crate.getCapability(capability, Direction.DOWN).isPresent(), "automation cannot encode a crate");
        var card = new ItemStack(ModItems.FLUID_IDENTIFIER_MULTI.get());
        FluidIdentifierItem.setType(card, HbmFluids.WATER, true);
        crate.items().setStackInSlot(DroneCrateBlockEntity.FLUID_IDENTIFIER_SLOT, card);
        DroneCrateBlockEntity.tick(level, crate);
        var water = new FluidStack(Fluids.WATER, 40);
        for (Direction side : Direction.values()) {
            var input = crate.getCapability(capability, side).orElseThrow(AssertionError::new);
            check(input.fill(water, FluidAction.SIMULATE) == 40 && crate.tank().getFill() == 0,
                    "identifier opens each input without committing " + side);
        }
        var inlet = crate.getCapability(capability, Direction.DOWN);
        var input = inlet.orElseThrow(AssertionError::new);
        check(input.fill(water, FluidAction.EXECUTE) == 40 && input.drain(1, FluidAction.EXECUTE).isEmpty(),
                "drone loading permits input only");
        crate.handleLegacyButton(null, 0, DroneCrateBlockEntity.CONTROL_TOGGLE_MODE);
        check(!inlet.isPresent() && input.fill(water, FluidAction.EXECUTE) == 0,
                "cached input cannot fill after reversal");
        var outlet = crate.getCapability(capability, Direction.DOWN);
        var output = outlet.orElseThrow(AssertionError::new);
        var unsided = crate.getCapability(capability, null).orElseThrow(AssertionError::new);
        check(output.fill(water, FluidAction.EXECUTE) == 0 && output.drain(9, FluidAction.EXECUTE).getAmount() == 9
                && crate.tank().getFill() == 31, "drone unloading permits output only");
        var saved = crate.saveWithoutMetadata();
        crate.handleLegacyButton(null, 0, DroneCrateBlockEntity.CONTROL_TOGGLE_TYPE);
        check(!outlet.isPresent() && !crate.getCapability(capability, null).isPresent()
                && output.drain(1, FluidAction.EXECUTE).isEmpty()
                && unsided.drain(water, FluidAction.EXECUTE).isEmpty() && crate.tank().getFill() == 31,
                "item mode closes retained sided and unsided fluid handlers");
        crate.load(saved);
        check(crate.getCapability(capability, null).orElseThrow(AssertionError::new)
                .drain(water, FluidAction.EXECUTE).getAmount() == 31 && crate.tank().getFill() == 0,
                "reloading the fluid mode reopens a cached closed face");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPassive")
    public static void forgeFluidInputsReopenAfterPressureChange(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(8, 4, 8));
        level.setBlock(pos, ModBlocks.FLUID_PUMP.get().defaultBlockState()
                .setValue(HorizontalMachineBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        var pump = (FluidPumpBlockEntity) level.getBlockEntity(pos);
        pump.setIdentifiedType(HbmFluids.WATER);
        checkPressureChange(pump, pump.getTank(), pump::setPressure);
        for (Block block : List.of(ModBlocks.MACHINE_COMPRESSOR.get(), ModBlocks.MACHINE_COMPRESSOR_COMPACT.get())) {
            level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
            var compressor = (CompressorBlockEntity) level.getBlockEntity(pos);
            compressor.getInputTank().setTankType(HbmFluids.WATER);
            checkPressureChange(compressor, compressor.getInputTank(), pressure ->
                    compressor.handleLegacyButton(null, pressure, CompressorBlockEntity.CONTROL_INPUT_PRESSURE));
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPassive")
    public static void forgeFluidMachineRotationReopensCachedFaces(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(8, 4, 8));
        var capability = ForgeCapabilities.FLUID_HANDLER;
        for (Block block : List.of(ModBlocks.REFUELER.get(), ModBlocks.MACHINE_WOOD_BURNER.get(),
                ModBlocks.HEATER_HEATEX.get(), ModBlocks.MACHINE_INDUSTRIAL_TURBINE.get())) {
            var initial = block.defaultBlockState().setValue(HorizontalMachineBlock.FACING, Direction.SOUTH);
            level.setBlock(pos, initial, Block.UPDATE_ALL);
            var host = level.getBlockEntity(pos);
            var tank = ((HbmStandardFluidReceiver) host).getReceivingTanks().get(0);
            var offer = HbmFluidForgeMappings.toForge(tank.getTankType(), 7);
            // The turbine accepts side inputs while the other machines accept the rear inlet.
            boolean turbine = block == ModBlocks.MACHINE_INDUSTRIAL_TURBINE.get();
            Direction oldSide = turbine ? Direction.WEST : Direction.NORTH;
            Direction newSide = turbine ? Direction.NORTH : Direction.WEST;
            var inlet = host.getCapability(capability, oldSide);
            var retained = inlet.orElseThrow(AssertionError::new);
            check(!host.getCapability(capability, newSide).isPresent()
                    && retained.fill(offer, FluidAction.SIMULATE) == 7, "initial inlet facing " + block);
            level.setBlock(pos, initial.setValue(HorizontalMachineBlock.FACING, Direction.EAST), Block.UPDATE_ALL);
            check(level.getBlockEntity(pos) == host && !inlet.isPresent()
                    && !host.getCapability(capability, oldSide).isPresent()
                    && retained.fill(offer, FluidAction.EXECUTE) == 0, "rotation closes the old face " + block);
            var rotated = host.getCapability(capability, newSide).orElseThrow(AssertionError::new);
            check(rotated.fill(offer, FluidAction.EXECUTE) == 7 && tank.getFill() == 7,
                    "previously closed face receives once after rotation " + block);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPassive")
    public static void forgeFluidRecipeMachinesReviveWithoutReactivatingOldHandlers(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(8, 4, 8));
        for (Block block : List.of(ModBlocks.MACHINE_ASSEMBLY_MACHINE.get(), ModBlocks.MACHINE_CHEMICAL_PLANT.get(),
                ModBlocks.MACHINE_PRECASS.get(), ModBlocks.MACHINE_PUREX.get(), ModBlocks.PA_SOURCE.get(),
                ModBlocks.PA_RFC.get(), ModBlocks.PA_QUADRUPOLE.get(), ModBlocks.PA_DIPOLE.get(),
                ModBlocks.PA_DETECTOR.get())) {
            level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
            var host = level.getBlockEntity(pos);
            checkFluidRevival(host, host);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPassive")
    public static void forgeFluidStandaloneInletsRejectRetiredViews(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(8, 4, 8));
        var capability = ForgeCapabilities.FLUID_HANDLER;
        var failures = new ArrayList<Block>();
        for (var block : List.of(ModBlocks.AIR_PURIFIER.get(), ModBlocks.EUV_LITHOGRAPHY.get(),
                ModBlocks.ULTRAPURE_WATER_MACHINE.get())) {
            level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
            var host = level.getBlockEntity(pos);
            var input = ((HbmStandardFluidReceiver) host).getReceivingTanks().get(0);
            var offer = HbmFluidForgeMappings.toForge(input.getTankType(), 13);
            var view = host.getCapability(capability, null);
            var old = view.orElseThrow(AssertionError::new);
            check(old.fill(offer, FluidAction.EXECUTE) == 13, "initial input " + block);
            host.invalidateCaps();
            check(!view.isPresent() && old.fill(offer, FluidAction.EXECUTE) == 0, "invalidated input " + block);
            host.reviveCaps();
            var current = host.getCapability(capability, null).orElseThrow(AssertionError::new);
            if (current == old || old.fill(offer, FluidAction.EXECUTE) != 0
                    || current.fill(offer, FluidAction.EXECUTE) != 13 || input.getFill() != 26) {
                failures.add(block);
            }
            if (host instanceof HbmStandardFluidTransceiver machine && !machine.getSendingTanks().isEmpty()) {
                var output = machine.getSendingTanks().get(0);
                output.setFill(17);
                if (!old.drain(17, FluidAction.EXECUTE).isEmpty()
                        || current.drain(17, FluidAction.EXECUTE).getAmount() != 17 || !output.isEmpty()) {
                    failures.add(block);
                }
            }
            level.removeBlock(pos, false);
        }
        check(failures.isEmpty(), "revival must not reopen a previous session " + failures);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPassive")
    public static void forgeFluidCrystallizerRetiresResolvedInputOnUnload(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(8, 4, 8));
        var capability = ForgeCapabilities.FLUID_HANDLER;
        level.setBlock(pos, ModBlocks.MACHINE_CENTRIFUGE.get().defaultBlockState(), Block.UPDATE_ALL);
        check(!level.getBlockEntity(pos).getCapability(capability, Direction.NORTH).isPresent(),
                "the centrifuge has no crystallizer inlet");
        level.setBlock(pos, ModBlocks.MACHINE_CRYSTALLIZER.get().defaultBlockState(), Block.UPDATE_ALL);
        var host = level.getBlockEntity(pos);
        var receiver = (HbmStandardFluidReceiver) host;
        var tank = receiver.getReceivingTanks().get(0);
        var offer = HbmFluidForgeMappings.toForge(tank.getTankType(), 19);
        var old = host.getCapability(capability, Direction.NORTH).orElseThrow(AssertionError::new);
        check(old.fill(offer, FluidAction.EXECUTE) == 19, "live crystallizer accepts peroxide");
        host.onChunkUnloaded();
        check(!host.getCapability(capability, Direction.NORTH).isPresent()
                && old.fill(offer, FluidAction.EXECUTE) == 0, "unloaded crystallizer cannot receive");
        host.reviveCaps();
        host.onLoad();
        var fresh = host.getCapability(capability, Direction.NORTH).orElseThrow(AssertionError::new);
        check(!old.isFluidValid(0, offer) && old.fill(offer, FluidAction.EXECUTE) == 0
                && fresh.fill(offer, FluidAction.EXECUTE) == 19 && fresh.drain(1, FluidAction.EXECUTE).isEmpty()
                && receiver.transferFluid(tank.getTankType(), 0, 3) == 0 && tank.getFill() == 41,
                "the restored input and native receiver share the original tank");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPassive")
    public static void forgeFluidFactoriesAndCyclotronReviveTheirDelegates(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(8, 4, 8));
        for (Block block : List.of(ModBlocks.MACHINE_ASSEMBLY_FACTORY.get(), ModBlocks.MACHINE_CHEMICAL_FACTORY.get())) {
            level.setBlock(pos, block.defaultBlockState().setValue(HorizontalMachineBlock.FACING, Direction.SOUTH),
                    Block.UPDATE_ALL);
            var host = level.getBlockEntity(pos);
            var factory = (LegacyProxyDelegateProvider) host;
            checkFluidRevival(host, host);
            var module = factory.getLegacyProxyDelegate(pos.west(2).south());
            var cooling = factory.getLegacyProxyDelegate(pos.south(2).west());
            check(module != null && cooling != null && module != cooling, "separate factory recipe and cooling ports");
            checkFluidRevival(host, module);
            checkFluidRevival(host, cooling);
        }
        level.setBlock(pos, ModBlocks.MACHINE_CYCLOTRON.get().defaultBlockState(), Block.UPDATE_ALL);
        var host = level.getBlockEntity(pos);
        for (int offset = -1; offset <= 1; offset++) {
            checkFluidRevival(host, ((LegacyProxyDelegateProvider) host).getLegacyProxyDelegate(pos.offset(2, 0, offset)));
        }
        helper.succeed();
    }

    private static void checkFluidRevival(BlockEntity host, ICapabilityProvider endpoint) {
        var fluids = (HbmStandardFluidTransceiver) endpoint;
        var input = fluids.getReceivingTanks().get(0);
        var output = fluids.getSendingTanks().get(0);
        if (input.getTankType() == HbmFluids.NONE) input.setTankType(HbmFluids.DIESEL);
        if (output.getTankType() == HbmFluids.NONE) output.setTankType(HbmFluids.WATER);
        input.setFill(0);
        output.setFill(25);
        var offer = HbmFluidForgeMappings.toForge(input.getTankType(), 11);
        var request = HbmFluidForgeMappings.toForge(output.getTankType(), 7);
        var capability = ForgeCapabilities.FLUID_HANDLER;
        var old = endpoint.getCapability(capability, Direction.UP);
        var oldUnsided = endpoint.getCapability(capability, null);
        var inlet = old.orElseThrow(AssertionError::new);
        var outlet = oldUnsided.orElseThrow(AssertionError::new);
        String block = host.getBlockState().getBlock().toString();
        check(inlet.fill(offer, FluidAction.SIMULATE) == 11
                && outlet.drain(request, FluidAction.SIMULATE).getAmount() == 7, "initial fluid IO " + block);
        host.invalidateCaps();
        check(!old.isPresent() && !oldUnsided.isPresent()
                && !endpoint.getCapability(capability, Direction.UP).isPresent()
                && inlet.fill(offer, FluidAction.EXECUTE) == 0 && outlet.drain(7, FluidAction.EXECUTE).isEmpty(),
                "invalidated fluid views cannot transfer " + block);
        host.reviveCaps();
        var fresh = endpoint.getCapability(capability, Direction.UP).orElseThrow(AssertionError::new);
        var freshUnsided = endpoint.getCapability(capability, null).orElseThrow(AssertionError::new);
        check(fresh != inlet && freshUnsided != outlet && inlet.fill(offer, FluidAction.EXECUTE) == 0
                && outlet.drain(request, FluidAction.EXECUTE).isEmpty(), "old handlers stay retired " + block);
        check(fresh.fill(offer, FluidAction.EXECUTE) == 11
                && freshUnsided.drain(request, FluidAction.EXECUTE).getAmount() == 7
                && input.getFill() == 11 && output.getFill() == 18, "restored IO retains the exact contents " + block);
        check(fluids.transferFluid(input.getTankType(), input.getPressure(), 3) == 0,
                "native input still accepts fluid " + block);
        fluids.useUpFluid(output.getTankType(), output.getPressure(), 5);
        check(input.getFill() == 14 && output.getFill() == 13, "native IO shares the restored tanks " + block);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "forgeFluidPassive")
    public static void forgeFluidStorageListenerCanReopenWithoutRevivingUnloadedViews(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(8, 4, 8));
        level.setBlock(pos, ModBlocks.BARREL_STEEL.get().defaultBlockState(), Block.UPDATE_ALL);
        var barrel = (FluidTankBlockEntity) level.getBlockEntity(pos);
        var capability = ForgeCapabilities.FLUID_HANDLER;
        barrel.setIdentifiedType(HbmFluids.WATER);
        barrel.setMode(FluidTankBlockEntity.MODE_INPUT);
        var face = barrel.getCapability(capability, Direction.NORTH);
        var retained = face.orElseThrow(AssertionError::new);
        var water = new FluidStack(Fluids.WATER, 20);
        check(retained.fill(water, FluidAction.EXECUTE) == 20, "initial input");
        var replacement = new AtomicReference<LazyOptional<IFluidHandler>>();
        var differentSide = new AtomicReference<LazyOptional<IFluidHandler>>();
        face.addListener(ignored -> {
            replacement.set(barrel.getCapability(capability, Direction.NORTH));
            differentSide.set(barrel.getCapability(capability, Direction.EAST));
        });
        barrel.setMode(FluidTankBlockEntity.MODE_OUTPUT);
        check(!face.isPresent() && replacement.get().isPresent() && differentSide.get().isPresent()
                && replacement.get() == barrel.getCapability(capability, Direction.NORTH)
                && differentSide.get() == barrel.getCapability(capability, Direction.EAST),
                "listeners obtain the new output views synchronously");
        var output = replacement.get().orElseThrow(AssertionError::new);
        check(output.drain(3, FluidAction.EXECUTE).getAmount() == 3, "output can drain after a mode change");
        barrel.onChunkUnloaded();
        check(!replacement.get().isPresent() && !differentSide.get().isPresent()
                && !barrel.getCapability(capability, Direction.UP).isPresent()
                && retained.drain(10, FluidAction.EXECUTE).isEmpty() && output.drain(10, FluidAction.EXECUTE).isEmpty(),
                "an unloaded barrel cannot be drained");
        barrel.reviveCaps();
        barrel.onLoad();
        var fresh = barrel.getCapability(capability, Direction.NORTH).orElseThrow(AssertionError::new);
        check(output.drain(5, FluidAction.EXECUTE).isEmpty() && retained.drain(5, FluidAction.EXECUTE).isEmpty()
                && fresh.drain(water, FluidAction.EXECUTE).getAmount() == 17 && barrel.getTank().getFill() == 0,
                "only the current lifetime may access stored fluid");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "forgeFluidAdapters")
    public static void forgeFluidReportsMatchLiveTanksWithoutDiscardingVariants(GameTestHelper helper) {
        var tagged = new FluidStack(Fluids.WATER, 23);
        tagged.getOrCreateTag().putString("variant", "test");
        check(!HbmFluidForgeMappings.inspectImportMapping(tagged).mapped()
                && !HbmFluidForgeMappings.inspectForgeExportMapping(tagged).mapped(), "tagged fluid is not plain water");
        for (boolean recipe : List.of(false, true)) {
            var first = new HbmFluidTank(HbmFluids.WATER, 13).withPressure(recipe ? 2 : 0);
            var second = new HbmFluidTank(HbmFluids.WATER, 19);
            var lava = new HbmFluidTank(HbmFluids.LAVA, 250);
            var tanks = List.of(first, lava, second);
            var changes = new AtomicInteger();
            ForgeFluidHandlerAdapter adapter = recipe
                    ? new ForgeRecipeFluidHandlerAdapter(tanks, tanks, 0, changes::incrementAndGet)
                    : new ForgeFluidHandlerAdapter(tanks, 0, true, true, changes::incrementAndGet);
            var water = new FluidStack(Fluids.WATER, 23);
            int preview = recipe ? ((ForgeRecipeFluidHandlerAdapter) adapter).previewRecipeFillReport(water).acceptedMb()
                    : adapter.previewFillReport(water).acceptedMb();
            check(preview == 23 && adapter.fill(water, FluidAction.SIMULATE) == preview && first.getFill() == 0
                    && second.getFill() == 0 && changes.get() == 0, "simulation has no side effects");
            check(!adapter.isFluidValid(0, tagged) && adapter.fill(tagged, FluidAction.EXECUTE) == 0
                    && adapter.fill(water, FluidAction.EXECUTE) == preview && first.getFill() == 13
                    && second.getFill() == 10 && lava.getFill() == 0 && changes.get() == 1,
                    "typed input spans only eligible tanks and notifies once");
            check(adapter.drain(tagged, FluidAction.EXECUTE).isEmpty()
                    && adapter.drain(water, FluidAction.SIMULATE).getAmount() == preview
                    && adapter.drain(32, FluidAction.SIMULATE).getAmount() == preview && changes.get() == 1,
                    "a tagged drain cannot consume untagged contents");
            int predicted = recipe ? ((ForgeRecipeFluidHandlerAdapter) adapter).previewRecipeDrainReport(15).drainedMb()
                    : adapter.previewDrainReport(15).drainedMb();
            check(predicted == 15 && adapter.drain(15, FluidAction.EXECUTE).getAmount() == predicted
                    && first.getFill() == 0 && second.getFill() == 8 && changes.get() == 2,
                    "amount drain agrees with the detailed report");
            check(adapter.drain(water, FluidAction.EXECUTE).getAmount() == 8 && changes.get() == 3
                    && adapter.drain(water, FluidAction.EXECUTE).isEmpty() && changes.get() == 3,
                    "typed drain notifies only on an actual debit");
        }
        helper.succeed();
    }

    private static void checkPressureChange(BlockEntity host, HbmFluidTank tank, IntConsumer setPressure) {
        var water = new FluidStack(Fluids.WATER, 15);
        var capability = ForgeCapabilities.FLUID_HANDLER;
        String block = host.getBlockState().getBlock().toString();
        setPressure.accept(1);
        var pressurized = host.getCapability(capability, Direction.WEST);
        var closed = pressurized.orElseThrow(AssertionError::new);
        check(tank.getPressure() == 1 && !closed.isFluidValid(0, water)
                && closed.fill(water, FluidAction.EXECUTE) == 0, "1 PU rejects external fluid " + block);
        setPressure.accept(0);
        var open = host.getCapability(capability, Direction.WEST).orElseThrow(AssertionError::new);
        check(!pressurized.isPresent() && open.isFluidValid(0, water)
                && open.fill(water, FluidAction.SIMULATE) == 15 && tank.getFill() == 0,
                "0 PU allows simulation after a high-pressure lookup " + block);
        check(open.fill(water, FluidAction.EXECUTE) == 15 && tank.getFill() == 15,
                "reopened inlet credits the actual amount " + block);
        tank.setFill(0);
        setPressure.accept(1);
        check(open.fill(water, FluidAction.EXECUTE) == 0 && tank.getFill() == 0,
                "retained low-pressure inlet cannot bypass pressure " + block);
    }

    private static void check(boolean pass, String message) {
        if (!pass) throw new GameTestAssertException(message);
    }
}
