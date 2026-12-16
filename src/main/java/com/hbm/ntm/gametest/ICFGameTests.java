package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.block.Toolable;
import com.hbm.ntm.api.block.Toolable.ToolType;
import com.hbm.ntm.block.HorizontalMachineBlock;
import com.hbm.ntm.block.ICFControllerBlock;
import com.hbm.ntm.blockentity.HbmEnergyNodeBlockEntity;
import com.hbm.ntm.blockentity.ICFControllerBlockEntity;
import com.hbm.ntm.blockentity.ICFPressBlockEntity;
import com.hbm.ntm.blockentity.ICFReactorBlockEntity;
import com.hbm.ntm.blockentity.ICFStructCoreBlockEntity;
import com.hbm.ntm.blockentity.MachineBatteryBlockEntity;
import com.hbm.ntm.energy.HbmEnergyNodespace;
import com.hbm.ntm.energy.HbmEnergyUtil;
import com.hbm.ntm.energy.HbmPowerNet;
import com.hbm.ntm.fluid.FluidSymbol;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidForgeMappings;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.trait.HeatableFluidTrait;
import com.hbm.ntm.fluid.trait.HeatableFluidTrait.HeatingType;
import com.hbm.ntm.item.FluidIconItem;
import com.hbm.ntm.item.ICFPelletItem;
import com.hbm.ntm.item.ICFPelletItem.FuelType;
import com.hbm.ntm.multiblock.LegacyMultiblockLayout;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.recipe.ICFPelletRecipeRuntime;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

/** Source-backed end-to-end contracts for the 1.7.10 ICF laser/reactor chain. */
@PrefixGameTestTemplate(false)
public final class ICFGameTests {
    private ICFGameTests() {
    }

    public static void register(RegisterGameTestsEvent event) {
        event.register(ICFGameTests.class);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "icfLinkage", timeoutTicks = 100)
    public static void assembledLaserIgnitesCompleteReactor(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos anchor = helper.absolutePos(new BlockPos(32, 12, 2_200_032));
        // Keep the battery one chunk north of the controller so neither can dirty the other's save.
        BlockPos reactorPos = new BlockPos(anchor.getX(), anchor.getY(), anchor.getZ() & ~15);
        BlockPos controllerPos = reactorPos.north(16).above(3);
        forceLoaded(level, controllerPos.offset(-12, -8, -12), reactorPos.offset(12, 10, 12));
        clear(level, controllerPos.offset(-10, -6, -8), reactorPos.offset(10, 9, 10));

        BlockState controllerState = ModBlocks.ICF_CONTROLLER.get().defaultBlockState()
                .setValue(HorizontalMachineBlock.FACING, Direction.SOUTH);
        level.setBlock(controllerPos, controllerState, Block.UPDATE_ALL);
        assertTrue(level.getBlockEntity(controllerPos) instanceof ICFControllerBlockEntity,
                "ICF controller fixture creates its block entity");
        ICFControllerBlockEntity controller = (ICFControllerBlockEntity) level.getBlockEntity(controllerPos);

        BlockPos cell = controllerPos.north();
        BlockPos emitter = cell.north();
        BlockPos capacitor = emitter.north();
        BlockPos turbo = capacitor.north();
        Set<BlockPos> coreParts = Set.of(cell, emitter, capacitor, turbo);
        level.setBlock(cell, ModBlocks.ICF_LASER_CELL.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(emitter, ModBlocks.ICF_LASER_EMITTER.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(capacitor, ModBlocks.ICF_LASER_CAPACITOR.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(turbo, ModBlocks.ICF_LASER_TURBO.get().defaultBlockState(), Block.UPDATE_ALL);

        Set<BlockPos> shell = new LinkedHashSet<>();
        for (BlockPos corePart : coreParts) {
            for (Direction side : Direction.values()) {
                BlockPos shellPos = corePart.relative(side);
                if (!shellPos.equals(controllerPos) && !coreParts.contains(shellPos)) {
                    shell.add(shellPos);
                }
            }
        }
        BlockPos port = cell.east();
        for (BlockPos shellPos : shell) {
            level.setBlock(shellPos, shellPos.equals(port)
                    ? ModBlocks.ICF_LASER_PORT.get().defaultBlockState()
                    : ModBlocks.ICF_LASER_CASING.get().defaultBlockState(), Block.UPDATE_ALL);
        }

        FakePlayer player = FakePlayerFactory.getMinecraft(level);
        ((ICFControllerBlock) ModBlocks.ICF_CONTROLLER.get()).use(controllerState, level, controllerPos, player,
                InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(controllerPos), Direction.UP, controllerPos, false));
        assertTrue(controller.isAssembled(), "source-backed laser component shell assembles");
        assertEquals(7_500_000L, controller.getMaxPower(),
                "one valid capacitor and turbo keep the legacy sqrt power formula");

        // An EAST-facing ICF has its 17-block axis along Z.  The laser's
        // first hit is eight blocks before the core and three blocks above it.
        BlockState reactorState = ModBlocks.ICF.get().defaultBlockState()
                .setValue(HorizontalMachineBlock.FACING, Direction.EAST);
        level.setBlock(reactorPos, reactorState, Block.UPDATE_ALL);
        LegacyMultiblockLayout reactorLayout = ICFStructCoreBlockEntity.icfLayout(Direction.EAST);
        boolean reactorFilled = MultiblockHelper.fillLayout(level, reactorPos, reactorLayout);
        assertTrue(reactorFilled, "complete ICF reactor multiblock fixture fills its legacy layout; problems="
                + MultiblockHelper.findLayoutProblems(level, reactorPos, reactorLayout).stream().limit(12)
                        .map(problem -> problem + " state=" + level.getBlockState(problem.pos())).toList());
        assertTrue(level.getBlockEntity(reactorPos) instanceof ICFReactorBlockEntity,
                "ICF reactor fixture creates its block entity");
        ICFReactorBlockEntity reactor = (ICFReactorBlockEntity) level.getBlockEntity(reactorPos);
        ItemStack pellet = ICFPelletItem.setup(FuelType.DEUTERIUM, FuelType.TRITIUM, true);
        reactor.getItems().setStackInSlot(ICFReactorBlockEntity.SLOT_INPUT_START, pellet);

        IronGolem beamTarget = EntityType.IRON_GOLEM.create(level);
        assertTrue(beamTarget != null, "ICF laser damage fixture creates its living target");
        BlockPos targetPos = controllerPos.south(4);
        beamTarget.setPos(targetPos.getX() + 0.5D, targetPos.getY(), targetPos.getZ() + 0.5D);
        assertTrue(level.addFreshEntity(beamTarget), "ICF laser damage fixture enters the test world");
        float targetHealthBefore = beamTarget.getHealth();

        long pulse = controller.getMaxPower();
        controller.setPower(pulse);
        ICFControllerBlockEntity.serverTick(level, controllerPos, controllerState, controller);
        assertEquals(8L, controller.getLaserLength(), "laser stops at the source-backed reactor entrance dummy");
        assertEquals(0L, controller.getPower(), "laser consumes all stored controller power after firing");
        assertEquals(pulse, reactor.getLaser(), "reactor receives the controller laser pulse");
        assertEquals(pulse, reactor.getMaxLaser(), "reactor receives the controller maximum-laser denominator");
        assertFloatEquals(targetHealthBefore - 50.0F, beamTarget.getHealth(),
                "source-backed ICF beam deals 50 in-fire damage to entities in its path");
        assertTrue(beamTarget.getRemainingFireTicks() >= 5 * 20,
                "source-backed ICF beam ignites entities in its path for five seconds");
        beamTarget.discard();

        ICFReactorBlockEntity.serverTick(level, reactorPos, reactorState, reactor);
        assertTrue(reactor.getHeat() > 0L, "received laser pulse heats the ICF reactor");
        assertTrue(ICFPelletItem.getDepletion(reactor.getItems().getStackInSlot(ICFReactorBlockEntity.SLOT_ACTIVE)) > 0L,
                "received laser pulse fuses and depletes the active pellet");
        assertEquals(0L, reactor.getLaser(), "reactor clears the transient laser pulse after its tick");
        assertEquals(0L, reactor.getMaxLaser(), "reactor clears the transient maximum-laser pulse after its tick");

        long depletionBeforeNetworkPulse = ICFPelletItem.getDepletion(
                reactor.getItems().getStackInSlot(ICFReactorBlockEntity.SLOT_ACTIVE));
        BlockPos firstCable = port.east();
        BlockPos batteryPos = port.east(5);
        for (BlockPos cablePos : BlockPos.betweenClosed(firstCable, batteryPos.west())) {
            level.setBlock(cablePos, ModBlocks.RED_CABLE.get().defaultBlockState(), Block.UPDATE_ALL);
            if (level.getBlockEntity(cablePos) instanceof HbmEnergyNodeBlockEntity cable) {
                cable.refreshEnergyNode();
            }
        }
        level.setBlock(batteryPos, ModBlocks.MACHINE_DINEUTRONIUM_BATTERY.get().defaultBlockState(), Block.UPDATE_ALL);
        assertTrue(level.getBlockEntity(batteryPos) instanceof MachineBatteryBlockEntity,
                "source-backed high-discharge battery fixture creates its block entity");
        MachineBatteryBlockEntity battery = (MachineBatteryBlockEntity) level.getBlockEntity(batteryPos);
        while (battery.getRedLow() != MachineBatteryBlockEntity.MODE_OUTPUT) {
            battery.cycleRedLowMode();
        }
        battery.setPower(pulse);

        HbmEnergyNodespace.tick(level);
        ICFControllerBlockEntity.serverTick(level, controllerPos, controllerState, controller);
        MachineBatteryBlockEntity.serverTick(level, batteryPos, level.getBlockState(batteryPos), battery);
        HbmPowerNet powerNet = HbmEnergyUtil.getPowerNet(level, firstCable);
        assertTrue(powerNet != null && powerNet.isValid(),
                "assembled ICF port is attached to the real red-cable power network");
        HbmPowerNet.DebugSnapshot beforeTransfer = powerNet.createDebugSnapshot();
        var batteryChunk = level.getChunkAt(batteryPos);
        var controllerChunk = level.getChunkAt(controllerPos);
        assertTrue(batteryChunk != controllerChunk, "separate supply and controller chunks");
        var energyOut = battery.getCapability(ForgeCapabilities.ENERGY, Direction.WEST).orElseThrow(AssertionError::new);
        batteryChunk.setUnsaved(false);
        controllerChunk.setUnsaved(false);
        assertEquals(1, energyOut.extractEnergy(1, true), "adjacent cable can preview one unit of battery output");
        assertTrue(!batteryChunk.isUnsaved() && battery.getPower() == pulse, "power simulation never dirties or debits");
        long transferred = powerNet.update();
        assertTrue(transferred > 0L, "real Energy MK2 network transfers an ICF laser pulse; snapshot="
                + beforeTransfer + ", battery=" + battery.getPower() + ", controller=" + controller.getPower());
        assertEquals(pulse, controller.getPower(), "assembled ICF port receives the full network pulse");
        assertEquals(pulse, transferred, "network pays exactly one pulse");
        assertEquals(0L, battery.getPower(), "high-discharge battery spends exactly the controller credit");
        assertTrue(controllerChunk.isUnsaved(), "arrival at ICF marks the controller chunk for saving");
        assertTrue(batteryChunk.isUnsaved(), "network debit for ICF marks the independent battery chunk for saving");
        controllerChunk.setUnsaved(false);
        batteryChunk.setUnsaved(false);
        assertEquals(0L, battery.usePower(pulse), "empty battery cannot pay a second time");
        assertTrue(!batteryChunk.isUnsaved(), "a zero transfer leaves the battery chunk clean");

        ICFControllerBlockEntity.serverTick(level, controllerPos, controllerState, controller);
        assertTrue(controllerChunk.isUnsaved(), "firing persists the controller discharge");
        assertEquals(0L, battery.transferPower(pulse), "the next real charge is fully accepted");
        assertTrue(batteryChunk.isUnsaved(), "charging the supply from the network also requires saving");
        batteryChunk.setUnsaved(false);
        assertEquals(1, energyOut.extractEnergy(1, false), "Forge extraction executes the previewed transfer");
        assertTrue(batteryChunk.isUnsaved(), "Forge debit also marks the independent supply chunk");
        assertEquals(pulse - 1, battery.usePower(pulse), "remove the test charge before the next tick");
        assertEquals(8L, controller.getLaserLength(), "network-powered laser reaches the reactor entrance dummy");
        assertEquals(pulse, reactor.getLaser(), "network-powered controller forwards its pulse to the reactor");
        ICFReactorBlockEntity.serverTick(level, reactorPos, reactorState, reactor);
        assertTrue(ICFPelletItem.getDepletion(reactor.getItems().getStackInSlot(ICFReactorBlockEntity.SLOT_ACTIVE))
                        > depletionBeforeNetworkPulse,
                "network-powered laser pulse continues the active ICF reaction");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "icfAlignment")
    public static void icfOnlyAcceptsItsOwnTwoCenteredEndFaces(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos core = helper.absolutePos(new BlockPos(32, 20, 2_200_128));
        forceLoaded(level, core.offset(-20, -2, -20), core.offset(20, 8, 20));
        clear(level, core.offset(-18, 0, -18), core.offset(18, 6, 18));
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            BlockState state = ModBlocks.ICF.get().defaultBlockState().setValue(HorizontalMachineBlock.FACING, facing);
            for (int offset = 0; offset < 4; offset++) {
                level.setBlock(core, state, Block.UPDATE_ALL);
                assertTrue(MultiblockHelper.fillLayout(level, core, ICFStructCoreBlockEntity.icfLayout(facing)),
                        "full reactor layout for " + facing);
                ICFReactorBlockEntity reactor = (ICFReactorBlockEntity) level.getBlockEntity(core);
                Direction end = facing.getClockWise();
                if (offset == 0) {
                    sendPulse(level, core.relative(end, 16).above(3), end.getOpposite(), 8);
                    sendPulse(level, core.relative(end.getOpposite(), 16).above(3), end, 8);
                    assertEquals(2_000_000L, reactor.getLaser(), "opposing pulses add for " + facing);
                    assertEquals(5_000_000L, reactor.getMaxLaser(), "both controller capacities add");
                } else {
                    BlockPos origin = switch (offset) {
                        case 1 -> core.relative(facing, 10).above(3);
                        case 2 -> core.relative(end, 16).above(4);
                        default -> core.relative(end, 16).relative(facing).above(3);
                    };
                    sendPulse(level, origin, (offset == 1 ? facing : end).getOpposite(), 8);
                    assertEquals(0, reactor.getLaser(), "misaligned surface must not accept a pulse " + facing + "/" + offset);
                    assertEquals(0, reactor.getMaxLaser(), "no phantom laser capacity on a rejected hit");
                    assertTrue(reactor.isRemoved(), "the unprotected off-centre surface breaks as in the source");
                }
                level.removeBlock(core, false);
            }
        }
        helper.succeed();
    }

    private static void sendPulse(ServerLevel level, BlockPos pos, Direction direction, int length) {
        BlockState state = ModBlocks.ICF_CONTROLLER.get().defaultBlockState()
                .setValue(HorizontalMachineBlock.FACING, direction);
        level.setBlock(pos, state, Block.UPDATE_ALL);
        var controller = (ICFControllerBlockEntity) level.getBlockEntity(pos);
        BlockPos cell = pos.relative(direction.getOpposite());
        BlockPos emitter = cell.above();
        BlockPos capacitor = emitter.above();
        controller.setup(Set.of(cell, emitter, capacitor), Set.of(), Set.of(cell), Set.of(emitter),
                Set.of(capacitor), Set.of());
        controller.setPower(1_000_000L);
        ICFControllerBlockEntity.serverTick(level, pos, state, controller);
        assertEquals(length, controller.getLaserLength(), "first occupied surface stops the pulse");
        assertEquals(0, controller.getPower(), "each pulse is spent once");
        level.removeBlock(pos, false);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "icfPersistence")
    public static void icfContinuousReactionCoolingAndDrainPersistAfterEachSave(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(32, 18, 2_200_208));
        var chunk = level.getChunkAt(pos);
        BlockState state = ModBlocks.ICF.get().defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        var reactor = (ICFReactorBlockEntity) level.getBlockEntity(pos);
        try {
            reactor.getItems().setStackInSlot(ICFReactorBlockEntity.SLOT_ACTIVE,
                    ICFPelletItem.setup(FuelType.DEUTERIUM, FuelType.TRITIUM, false));
            for (int step = 1; step <= 2; step++) {
                chunk.setUnsaved(false);
                reactor.receiveLaser(10_500_000L, 12_000_000L);
                ICFReactorBlockEntity.serverTick(level, pos, state, reactor);
                assertTrue(chunk.isUnsaved(), "in-place pellet depletion is saved even without a slot move");
                var fresh = new ICFReactorBlockEntity(pos, state);
                fresh.load(reactor.saveWithoutMetadata());
                assertEquals(10_500_000L * step, ICFPelletItem.getDepletion(fresh.getItems().getStackInSlot(5)),
                        "fresh pellet retains the entire reaction history");
                assertEquals(reactor.getHeat(), fresh.getHeat(), "heat survives the save");
                assertEquals(step, fresh.getStellarFluxTank().getFill(), "stellar flux survives the save");
                assertEquals(0, fresh.getLaser(), "a disk reload cannot replay laser input");
            }
            chunk.setUnsaved(false);
            ICFReactorBlockEntity.serverTick(level, pos, state, reactor);
            assertTrue(chunk.isUnsaved(), "passive cooling dirties the chunk without a new laser");
            chunk.setUnsaved(false);
            reactor.useUpFluid(HbmFluids.STELLAR_FLUX, 0, 1);
            assertTrue(chunk.isUnsaved(), "network debit outside the reactor tick is saved");
            assertEquals(1, reactor.getStellarFluxTank().getFill(), "single network debit");
        } finally {
            reactor.getDrops();
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "icfExactFluid")
    public static void icfReactorRejectsWrongPressureAndRetiredFluidAccess(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(32, 18, 2_200_256));
        level.getChunkAt(pos);
        level.setBlock(pos, ModBlocks.ICF.get().defaultBlockState(), Block.UPDATE_ALL);
        var reactor = (ICFReactorBlockEntity) level.getBlockEntity(pos);
        for (int pressure : new int[]{0, 5}) {
            int wrong = pressure == 0 ? -1 : 6;
            reactor.getCoolantTank().withPressure(pressure);
            reactor.getHotCoolantTank().withPressure(pressure);
            reactor.getHotCoolantTank().setFill(50);
            assertEquals(0, reactor.getDemand(HbmFluids.SODIUM, wrong), "out-of-range pressure has no demand");
            assertEquals(44, reactor.transferFluid(HbmFluids.SODIUM, wrong, 44), "wrong pressure returns entire input");
            assertEquals(0, reactor.transferFluid(HbmFluids.SODIUM, pressure, 44), "matching input accepted");
            assertEquals(0, reactor.getFluidAvailable(HbmFluids.SODIUM_HOT, wrong), "wrong pressure has no output");
            reactor.useUpFluid(HbmFluids.SODIUM_HOT, wrong, 40);
            assertEquals(50, reactor.getFluidAvailable(HbmFluids.SODIUM_HOT, pressure), "wrong pressure drains nothing");
        }
        level.removeBlock(pos, false);
        assertEquals(0, reactor.getDemand(HbmFluids.SODIUM, 5), "removed reactor has no demand");
        assertEquals(7, reactor.transferFluid(HbmFluids.SODIUM, 5, 7), "removed receiver cannot accept input");
        assertEquals(0, reactor.getFluidAvailable(HbmFluids.SODIUM_HOT, 5), "removed reactor offers nothing");
        reactor.useUpFluid(HbmFluids.SODIUM_HOT, 5, 7);
        assertEquals(50, reactor.getHotCoolantTank().getFill(), "removed provider cannot debit a retired tank");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "icfRecipes")
    public static void icfDisplayedRecipesProduceEveryOrderedPelletInThePress(GameTestHelper helper) {
        var recipes = ICFPelletRecipeRuntime.displayPellets();
        Set<String> seen = new LinkedHashSet<>();
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(32, 18, 2_200_320));
        level.getChunkAt(pos);
        BlockState state = ModBlocks.MACHINE_ICF_PRESS.get().defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        var press = (ICFPressBlockEntity) level.getBlockEntity(pos);
        var items = press.getItems();
        try {
            for (boolean catalyzed : new boolean[] {false, true}) {
                for (var recipe : recipes) {
                    if (recipe.muon() != catalyzed) continue;
                    String key = recipe.first() + "/" + recipe.second() + "/" + catalyzed;
                    assertTrue(recipe.first() != recipe.second() && seen.add(key), "no same-fuel or duplicate recipe " + key);
                    items.setStackInSlot(ICFPressBlockEntity.SLOT_EMPTY, new ItemStack(ModItems.ICF_PELLET_EMPTY.get()));
                    if (catalyzed && press.getMuon() == 0) {
                        items.setStackInSlot(ICFPressBlockEntity.SLOT_MUON, new ItemStack(ModItems.PARTICLE_MUON.get()));
                    }
                    feedPress(press, press.getDeuteriumTank(), ICFPressBlockEntity.SLOT_FUEL_1, recipe.firstInputs().get(0));
                    feedPress(press, press.getTritiumTank(), ICFPressBlockEntity.SLOT_FUEL_2, recipe.secondInputs().get(0));
                    ICFPressBlockEntity.serverTick(level, pos, state, press);
                    ItemStack product = items.extractItem(ICFPressBlockEntity.SLOT_OUTPUT, 1, false);
                    assertTrue(ItemStack.matches(product, recipe.output()), "press result matches displayed NBT " + key);
                    assertTrue(ICFPelletItem.type(product, true) == recipe.first()
                            && ICFPelletItem.type(product, false) == recipe.second()
                            && ICFPelletItem.isMuonCatalyzed(product) == catalyzed, "ordered fuel identity " + key);
                    assertTrue(items.getStackInSlot(ICFPressBlockEntity.SLOT_EMPTY).isEmpty()
                            && items.getStackInSlot(ICFPressBlockEntity.SLOT_FUEL_1).isEmpty()
                            && items.getStackInSlot(ICFPressBlockEntity.SLOT_FUEL_2).isEmpty()
                            && press.getDeuteriumTank().getFill() == 0 && press.getTritiumTank().getFill() == 0,
                            "exact inputs consumed " + key);
                }
            }
            for (FuelType first : FuelType.values()) {
                for (FuelType second : FuelType.values()) {
                    if (first == second) continue;
                    String key = first + "/" + second + "/";
                    assertTrue(seen.contains(key + false) && seen.contains(key + true), "missing press recipe " + key);
                }
            }
            assertEquals(312, seen.size(), "13 fuels, 12 partners, both catalyst states");
        } finally {
            press.getDrops();
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    private static void feedPress(ICFPressBlockEntity press, HbmFluidTank tank, int slot, ItemStack input) {
        if (input.is(ModItems.FLUID_ICON.get())) {
            assertEquals(1000, FluidIconItem.getAmount(input), "exact amount on fluid icon");
            tank.setTankType(FluidIconItem.getFluidType(input));
            tank.setFill(1000);
        } else {
            press.getItems().setStackInSlot(slot, input.copy());
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "icfConstruction")
    public static void icfFourFacingPreviewRequiresAllProcessedPartsAndPreservesSurroundings(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos core = helper.absolutePos(new BlockPos(32, 25, 2_200_400));
        forceLoaded(level, core.offset(-10, 0, -10), core.offset(10, 6, 10));
        var clock = (net.minecraft.world.level.storage.ServerLevelData) level.getLevelData();
        long time = level.getGameTime();
        try {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                var end = facing.getClockWise();
                var state = ModBlocks.STRUCT_ICF_CORE.get().defaultBlockState().setValue(HorizontalMachineBlock.FACING, facing);
                level.setBlock(core, state, Block.UPDATE_ALL);
                var structure = (ICFStructCoreBlockEntity) level.getBlockEntity(core);
                int[] counts = new int[5];
                Set<BlockPos> parts = new LinkedHashSet<>();
                for (int i = -8; i <= 8; i++) for (int j = -2; j <= 2; j++) for (int y = 0; y < 6; y++) {
                    int code = ICFStructCoreBlockEntity.legacyPreviewComponent(j, y, i);
                    if (code < 0) continue;
                    counts[code]++;
                    BlockPos part = core.relative(facing, j).relative(end, i).above(y);
                    parts.add(part);
                    level.setBlock(part, previewMaterial(code), Block.UPDATE_ALL);
                }
                assertEquals(50, counts[0], "scaffolds excluding core");
                assertEquals(117, counts[2], "welded vessel walls");
                assertEquals(240, counts[4], "bolted structures");
                BlockPos outside = core.relative(facing, 2).relative(end, 8).above(5);
                level.setBlock(outside, Blocks.GOLD_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                BlockPos last = core.relative(end, 8).above(3);
                level.setBlock(last, ModBlocks.ICF_COMPONENT_VESSEL.get().defaultBlockState(), Block.UPDATE_ALL);
                clock.setGameTime(20L);
                ICFStructCoreBlockEntity.serverTick(level, core, state, structure);
                assertTrue(level.getBlockEntity(core) == structure && level.getBlockState(last).is(ModBlocks.ICF_COMPONENT_VESSEL.get()),
                        "unfinished end face preserves the build");
                level.setBlock(last, ModBlocks.ICF_COMPONENT_VESSEL_WELDED.get().defaultBlockState(), Block.UPDATE_ALL);
                clock.setGameTime(39L);
                ICFStructCoreBlockEntity.serverTick(level, core, state, structure);
                assertTrue(level.getBlockEntity(core) == structure, "complete build waits for world boundary");
                clock.setGameTime(40L);
                ICFStructCoreBlockEntity.serverTick(level, core, state, structure);
                assertTrue(level.getBlockEntity(core) instanceof ICFReactorBlockEntity
                        && level.getBlockState(core).getValue(HorizontalMachineBlock.FACING) == facing, "converted " + facing);
                for (BlockPos part : parts) {
                    assertTrue(MultiblockHelper.resolveCoreBlockEntity(level, part) == level.getBlockEntity(core),
                            "all 407 preview positions belong to the finished reactor " + part.subtract(core));
                }
                var bounds = level.getBlockEntity(core).getRenderBoundingBox();
                assertTrue(bounds.minX <= core.getX() - 8 && bounds.minZ <= core.getZ() - 8
                        && bounds.maxY >= core.getY() + 6.372 && bounds.maxX >= core.getX() + 9
                        && bounds.maxZ >= core.getZ() + 9, "render bounds enclose the complete rotated OBJ");
                level.removeBlock(core, false);
                for (BlockPos part : parts) assertTrue(level.isEmptyBlock(part), "teardown clears owned dummy");
                assertTrue(level.getBlockState(outside).is(Blocks.GOLD_BLOCK), "outer corners remain untouched");
                level.removeBlock(outside, false);
            }
        } finally {
            clock.setGameTime(time);
        }
        helper.succeed();
    }

    private static BlockState previewMaterial(int code) {
        return switch (code) {
            case 0 -> ModBlocks.ICF_COMPONENT_SCAFFOLD.get().defaultBlockState();
            case 2 -> ModBlocks.ICF_COMPONENT_VESSEL_WELDED.get().defaultBlockState();
            case 4 -> ModBlocks.ICF_COMPONENT_STRUCTURE_BOLTED.get().defaultBlockState();
            default -> throw new AssertionError("invalid ICF preview code " + code);
        };
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "icfInterruptedConversion")
    public static void icfInterruptedConversionPreservesForeignChangesAndDoesNotDuplicateParts(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(32, 210, 2_200_460));
        forceLoaded(level, pos.offset(-10, 0, -10), pos.offset(10, 6, 10));
        var clock = (net.minecraft.world.level.storage.ServerLevelData) level.getLevelData();
        long time = level.getGameTime();
        var pending = ModBlocks.STRUCT_ICF_CORE.get().defaultBlockState().setValue(HorizontalMachineBlock.FACING, Direction.NORTH);
        var originals = new LinkedHashMap<BlockPos, BlockState>();
        for (var offset : ICFStructCoreBlockEntity.icfLayout(Direction.NORTH).offsets()) {
            if (offset.equals(BlockPos.ZERO)) continue;
            int code = ICFStructCoreBlockEntity.legacyPreviewComponent(-offset.getZ(), offset.getY(), offset.getX());
            originals.put(pos.offset(offset), previewMaterial(code));
        }
        var order = List.copyOf(originals.keySet());
        assertEquals(407, order.size(), "all checked components are present");
        var trigger = order.get(200);
        var last = order.get(order.size() - 1);
        var area = new net.minecraft.world.phys.AABB(pos).inflate(10);
        try {
            clock.setGameTime(20L);
            for (var target : List.of(last, order.get(300), order.get(80), pos)) {
                level.setBlock(pos, pending, Block.UPDATE_ALL);
                originals.forEach((at, material) -> level.setBlock(at, material, Block.UPDATE_ALL));
                var replacement = target.equals(order.get(300)) ? Blocks.AIR.defaultBlockState() : Blocks.STONE.defaultBlockState();
                boolean[] changed = {false};
                Consumer<BlockEvent.NeighborNotifyEvent> change = event -> {
                    if (!changed[0] && event.getLevel() == level && event.getPos().equals(trigger)
                            && event.getState().is(ModBlocks.DUMMY_BLOCK.get())) {
                        changed[0] = level.setBlock(target, replacement, Block.UPDATE_ALL);
                    }
                };
                MinecraftForge.EVENT_BUS.addListener(change);
                try {
                    ICFStructCoreBlockEntity.serverTick(level, pos, pending, (ICFStructCoreBlockEntity) level.getBlockEntity(pos));
                } finally {
                    MinecraftForge.EVENT_BUS.unregister(change);
                }
                assertTrue(changed[0], "real block update interrupts the conversion");
                assertTrue(level.getBlockState(target) == replacement, "do not overwrite intervening change at " + target);
                if (!pos.equals(target)) assertTrue(level.getBlockState(pos) == pending, "original core can retry");
                originals.forEach((at, material) -> assertTrue(at.equals(target) || level.getBlockState(at) == material,
                        "restore every other component exactly once " + at));
                assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area).isEmpty(),
                        "conversion rollback does not drop a duplicate structure");
            }
            level.setBlock(pos, pending, Block.UPDATE_ALL);
            ICFStructCoreBlockEntity.serverTick(level, pos, pending, (ICFStructCoreBlockEntity) level.getBlockEntity(pos));
            assertTrue(level.getBlockEntity(pos) instanceof ICFReactorBlockEntity
                    && MultiblockHelper.isCoreLayoutComplete(level, pos), "the original materials can be used again");
        } finally {
            clock.setGameTime(time);
            level.removeBlock(pos, false);
            for (var at : order) level.removeBlock(at, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "icfAcquisition")
    public static void icfDataPackRecipesResolveAllMaterialsAndReturns(GameTestHelper helper) {
        var recipes = helper.getLevel().getRecipeManager();
        for (String name : List.of("core", "component_scaffold", "component_vessel", "component_structural",
                "controller", "laser_casing", "laser_port", "laser_cell", "laser_emitter", "laser_capacitor",
                "laser_turbo", "press")) {
            var id = new ResourceLocation(HbmNtm.MOD_ID, "plasma_forge/icf_" + name);
            var recipe = (GenericMachineRecipe) recipes.byKey(id).orElseThrow(() -> new AssertionError("missing " + id));
            assertEquals(name.equals("core") ? 3000 : 800, recipe.getDuration(), "forge duration " + id);
            assertEquals(10_000_000L, recipe.getPower(), "forge power " + id);
            assertTrue(!recipe.getItemInputs().isEmpty(), "source input rows " + id);
            for (var input : recipe.getItemInputs()) {
                assertTrue(input.displayStacks().stream().anyMatch(input::test),
                        "no usable ingredient " + input.legacyOreName() + " in " + id);
            }
            String output = switch (name) {
                case "core" -> "struct_icf_core";
                case "component_structural" -> "icf_component_structure";
                case "press" -> "machine_icf_press";
                default -> "icf_" + name;
            };
            assertEquals(1, recipe.getItemOutputs().size(), "one ICF output " + id);
            assertOutput(recipe.getItemOutputs().get(0), output);
        }
        var shell = recipes.byKey(new ResourceLocation(HbmNtm.MOD_ID, "icf/icf_pellet_empty")).orElseThrow();
        assertOutput(shell.getResultItem(helper.getLevel().registryAccess()), "icf_pellet_empty");
        assertEquals(9, shell.getIngredients().size(), "empty pellet frame");
        for (int i = 0; i < 9; i++) {
            var ingredient = shell.getIngredients().get(i);
            if (i == 4) {
                assertTrue(ingredient.isEmpty(), "pellet centre stays empty");
            } else {
                var wire = new ItemStack(ModItems.legacyItem(i % 2 == 0 ? "wire_fine_zirconium" : "wire_fine_lead").get());
                assertTrue(ingredient.test(wire), "registered wire in pellet shape " + i);
            }
        }
        var recycle = (GenericMachineRecipe) recipes.byKey(new ResourceLocation(HbmNtm.MOD_ID,
                "purex/icf_pellet_recycle")).orElseThrow();
        assertEquals(300, recycle.getDuration(), "PUREX duration");
        assertEquals(10_000L, recycle.getPower(), "PUREX power");
        assertTrue(recycle.getItemInputs().get(0).test(new ItemStack(ModItems.ICF_PELLET_DEPLETED.get())),
                "depleted pellet is recyclable");
        var outputs = recycle.getItemOutputs();
        assertEquals(3, outputs.size(), "all solid returns");
        assertOutput(outputs.get(0), "icf_pellet_empty");
        assertOutput(outputs.get(1), "pellet_charged");
        assertOutput(outputs.get(2), "powder_iron");
        var helium = recycle.getFluidOutputs().get(0);
        assertTrue(helium.type() == HbmFluids.HELIUM4 && helium.amount() == 1250, "helium return");
        helper.succeed();
    }

    private static void assertOutput(ItemStack stack, String name) {
        assertTrue(stack.getCount() == 1 && new ResourceLocation(HbmNtm.MOD_ID, name)
                .equals(ForgeRegistries.ITEMS.getKey(stack.getItem())), "one " + name + " output");
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "icfAcquisition")
    public static void icfToolsRequireAndConsumeTheCompleteCost(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(32, 23, 2_200_560));
        level.getChunkAt(pos);
        var player = new FakePlayer(level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "ICFTooling"));
        var inventory = player.getInventory();
        try {
            var structure = ModBlocks.ICF_COMPONENT_STRUCTURE.get();
            level.setBlock(pos, structure.defaultBlockState(), Block.UPDATE_ALL);
            var steel = new ItemStack(ModItems.legacyItem("plate_cast_steel").get(), 2);
            var bolts = new ItemStack(ModItems.legacyItem("bolt_dura_steel").get(), 3);
            inventory.items.set(1, steel);
            inventory.offhand.set(0, bolts);
            var toolable = (Toolable) structure;
            assertTrue(!toolable.onToolUse(level, player, pos, Direction.UP, Vec3.atCenterOf(pos), ToolType.BOLT)
                    && steel.getCount() == 2 && bolts.getCount() == 3, "short one bolt consumes no materials");
            bolts.grow(2);
            assertTrue(!toolable.onToolUse(level, player, pos, Direction.UP, Vec3.atCenterOf(pos), ToolType.TORCH),
                    "wrong tool rejected");
            assertTrue(toolable.onToolUse(level, player, pos, Direction.UP, Vec3.atCenterOf(pos), ToolType.BOLT)
                    && steel.getCount() == 1 && bolts.getCount() == 1, "one steel plate and four bolts");
            assertOutput(Block.getDrops(level.getBlockState(pos), level, pos, null).get(0), "icf_component_structure_bolted");
            for (String metal : List.of("bismuth", "arsenic")) {
                var vessel = ModBlocks.ICF_COMPONENT_VESSEL.get();
                level.setBlock(pos, vessel.defaultBlockState(), Block.UPDATE_ALL);
                var plate = new ItemStack(ModItems.legacyItem("plate_cast_" + metal + "_bronze").get(), 2);
                inventory.items.set(2, plate);
                assertTrue(((Toolable) vessel).onToolUse(level, player, pos, Direction.UP, Vec3.atCenterOf(pos), ToolType.TORCH)
                        && plate.getCount() == 1, "one " + metal + " bronze casting");
                assertOutput(Block.getDrops(level.getBlockState(pos), level, pos, null).get(0), "icf_component_vessel_welded");
            }
        } finally {
            inventory.clearContent();
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "icfLargeAssembly")
    public static void icfControllerHonorsSizeLimitAndRestoresLegacyShell(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(32, 36, 2_200_880));
        forceLoaded(level, pos.offset(-3, -2, -206), pos.offset(3, 2, 1));
        var state = ModBlocks.ICF_CONTROLLER.get().defaultBlockState().setValue(HorizontalMachineBlock.FACING, Direction.SOUTH);
        level.setBlock(pos, state, Block.UPDATE_ALL);
        var controller = (ICFControllerBlockEntity) level.getBlockEntity(pos);
        var cells = new LinkedHashSet<BlockPos>();
        for (int i = 1; i <= 203; i++) cells.add(pos.north(i));
        cells.add(pos.north().east());
        cells.add(pos.north(10).east());
        var shell = new LinkedHashSet<BlockPos>();
        for (BlockPos cell : cells) {
            level.setBlock(cell, ModBlocks.ICF_LASER_CELL.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            for (Direction side : Direction.values()) {
                BlockPos surface = cell.relative(side);
                if (!surface.equals(pos) && !cells.contains(surface)) shell.add(surface);
            }
        }
        assertEquals(1024, cells.size() + shell.size() + 1, "controller included in source maximum");
        var casing = ModBlocks.ICF_LASER_CASING.get().defaultBlockState();
        for (var part : shell) level.setBlock(part, casing, Block.UPDATE_CLIENTS);
        var port = pos.north(204);
        var extension = port.north();
        level.setBlock(port, ModBlocks.ICF_LASER_CELL.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        for (Direction side : Direction.values()) {
            if (side != Direction.SOUTH) level.setBlock(port.relative(side), casing, Block.UPDATE_CLIENTS);
        }
        var player = FakePlayerFactory.getMinecraft(level);
        player.setShiftKeyDown(false);
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        state.getBlock().use(state, level, pos, player, InteractionHand.MAIN_HAND, hit);
        assertTrue(!controller.isAssembled() && level.getBlockState(extension).is(casing.getBlock()),
                "oversize laser remains unassembled");
        for (var cell : cells) assertTrue(level.getBlockState(cell).is(ModBlocks.ICF_LASER_CELL.get()),
                "oversize scan preserves every cell");
        for (Direction side : Direction.values()) {
            if (side != Direction.SOUTH) level.removeBlock(port.relative(side), false);
        }
        level.setBlock(port, ModBlocks.ICF_LASER_PORT.get().defaultBlockState(), Block.UPDATE_ALL);
        state.getBlock().use(state, level, pos, player, InteractionHand.MAIN_HAND, hit);
        assertTrue(controller.isAssembled(), "exactly 1024 blocks assemble");
        var legacy = controller.saveWithoutMetadata();
        assertEquals(203, legacy.getInt("cellCount"), "lateral cells do not extend the straight line");
        legacy.remove("assembledParts");
        legacy.remove("ports");
        controller.load(legacy);
        ICFControllerBlockEntity.serverTick(level, pos, state, controller);
        var recovered = controller.saveWithoutMetadata();
        assertEquals(1023, recovered.getList("assembledParts", net.minecraft.nbt.Tag.TAG_COMPOUND).size(),
                "old saves recover the complete connected assembly without counting surrounding air");
        assertEquals(1, recovered.getInt("portCount"), "single legacy port retained");
        controller.restoreAssembly();
        for (var cell : cells) {
            assertTrue(level.getBlockState(cell).is(ModBlocks.ICF_LASER_CELL.get()), "cell restored " + cell);
            level.removeBlock(cell, false);
        }
        for (var part : shell) {
            assertTrue(level.getBlockState(part).is(part.equals(port) ? ModBlocks.ICF_LASER_PORT.get() : casing.getBlock()),
                    "original shell restored " + part);
            level.removeBlock(part, false);
        }
        level.removeBlock(pos, false);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "icfAutomation")
    public static void icfDetachedAndUnencodedAutomationCannotChangeInventories(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(32, 20, 2_200_592));
        level.getChunkAt(pos);
        level.setBlock(pos, ModBlocks.ICF.get().defaultBlockState(), Block.UPDATE_ALL);
        var reactor = (ICFReactorBlockEntity) level.getBlockEntity(pos);
        var coolant = reactor.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.DOWN).orElseThrow(AssertionError::new);
        var water = HbmFluidForgeMappings.toForge(HbmFluids.WATER, 100);
        reactor.getCoolantTank().setTankType(HbmFluids.NONE);
        assertTrue(!coolant.isFluidValid(0, water), "a blank identifier cannot be encoded by Forge");
        assertEquals(0, coolant.fill(water, FluidAction.EXECUTE), "no Forge import without coolant selection");
        reactor.getCoolantTank().setTankType(HbmFluids.WATER);
        assertEquals(100, coolant.fill(water, FluidAction.SIMULATE), "newly encoded inlet accepts water");
        assertEquals(0, reactor.getCoolantTank().getFill(), "simulation leaves tank unchanged");
        assertEquals(100, coolant.fill(water, FluidAction.EXECUTE), "encoded inlet accepts water");
        level.removeBlock(pos, false);
        assertEquals(0, coolant.fill(water, FluidAction.EXECUTE), "retired inlet rejects water");
        level.setBlock(pos, ModBlocks.MACHINE_ICF_PRESS.get().defaultBlockState(), Block.UPDATE_ALL);
        var press = (ICFPressBlockEntity) level.getBlockEntity(pos);
        var internal = press.getCapability(ForgeCapabilities.ITEM_HANDLER, null);
        var handler = internal.orElseThrow(AssertionError::new);
        assertTrue(handler == press.getItems(), "null side retains the complete internal item bridge");
        assertEquals(8, handler.getSlots(), "internal bridge includes both identifier slots");
        var input = new ItemStack(ModItems.ICF_PELLET_EMPTY.get(), 2);
        assertTrue(handler.insertItem(0, input.copy(), false).isEmpty(), "unsided input accepts empty pellets");
        assertEquals(1, handler.extractItem(0, 1, false).getCount(), "internal bridge can take input pellets");
        var id = new ItemStack(ModItems.FLUID_IDENTIFIER_MULTI.get());
        press.getItems().setStackInSlot(7, id);
        assertTrue(handler.getStackInSlot(7).is(id.getItem()), "internal bridge can read identifiers");
        for (Direction side : Direction.values()) {
            var external = press.getCapability(ForgeCapabilities.ITEM_HANDLER, side).orElseThrow(AssertionError::new);
            assertEquals(5, external.getSlots(), "sided views do not include identifier slots");
            assertTrue(external.extractItem(0, 1, false).isEmpty(), "sided automation cannot extract input pellets");
        }
        assertEquals(2, press.getDrops().size(), "input and identifier returned exactly once");
        level.removeBlock(pos, false);
        assertTrue(!internal.isPresent(), "removed press invalidates its internal capability");
        assertEquals(2, handler.insertItem(0, input.copy(), false).getCount(), "unsided reference cannot fill retired press");
        press.getItems().setStackInSlot(7, id);
        assertTrue(handler.getStackInSlot(7).isEmpty(), "retired internal reference cannot write identifiers");
        assertTrue(!handler.isItemValid(0, input), "retired press exposes no input slots");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "icfHeatSteps")
    public static void icfIncompleteFluidTraitsPreserveBothTanksAndPassiveCooling(GameTestHelper helper)
            throws ReflectiveOperationException {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(32, 26, 2_200_620));
        level.getChunkAt(pos);
        var state = ModBlocks.ICF.get().defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        var reactor = (ICFReactorBlockEntity) level.getBlockEntity(pos);
        // Construct a local test fluid without changing the registry or any built-in fluid's traits.
        var constructor = FluidType.class.getDeclaredConstructor(int.class, String.class, int.class, int.class,
                int.class, int.class, FluidSymbol.class);
        constructor.setAccessible(true);
        var coolant = constructor.newInstance(30000, "ICF_TEST", 0, 0, 0, 0, FluidSymbol.NONE);
        try {
            var disk = reactor.saveWithoutMetadata();
            long heat = 100_000_000_000L;
            disk.putLong("heat", heat);
            reactor.load(disk);
            reactor.getCoolantTank().setTankType(coolant);
            reactor.getCoolantTank().setFill(60_000);
            reactor.getHotCoolantTank().setFill(25);
            for (var invalid : List.of(new HeatableFluidTrait(),
                    new HeatableFluidTrait().addStep(100, 0, HbmFluids.STEAM, 100),
                    new HeatableFluidTrait().addStep(100, 1, HbmFluids.STEAM, 0),
                    new HeatableFluidTrait().addStep(0, 1, HbmFluids.STEAM, 100),
                    new HeatableFluidTrait().addStep(100, 1, HbmFluids.NONE, 1),
                    new HeatableFluidTrait().addStep(100, 1, HbmFluids.STEAM, 1).setEfficiency(HeatingType.ICF, -1))) {
                coolant.addTraits(invalid);
                ICFReactorBlockEntity.serverTick(level, pos, state, reactor);
                heat = (long) (heat * 0.999D);
                assertEquals(heat, reactor.getHeat(), "invalid step cannot change the passive cooling rate");
                assertEquals(60_000, reactor.getCoolantTank().getFill(), "invalid step consumes nothing");
                assertTrue(reactor.getHotCoolantTank().getTankType() == HbmFluids.SODIUM_HOT
                        && reactor.getHotCoolantTank().getFill() == 25, "invalid step preserves previous hot product");
                assertEquals(0, reactor.getConsumption(), "no spurious coolant consumption");
                assertEquals(0, reactor.getOutput(), "no spurious hot fluid");
            }
            coolant.addTraits(new HeatableFluidTrait().addStep(100_000, 1, HbmFluids.SODIUM_HOT, 1)
                    .setEfficiency(HeatingType.ICF, 1.0D));
            ICFReactorBlockEntity.serverTick(level, pos, state, reactor);
            assertEquals((long) ((heat - 6_000_000_000L) * 0.999D), reactor.getHeat(), "heat debit is a long");
            assertEquals(60_025, reactor.getHotCoolantTank().getFill(), "valid step resumes without losing stored liquid");
        } finally {
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "icfAssemblyInterruption")
    public static void icfAssemblyInterruptionRollsBackOnlyItsOwnParts(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(32, 26, 2_200_640));
        var cell = pos.north();
        var port = cell.east();
        var last = cell.north();
        forceLoaded(level, cell.offset(-1, -1, -1), cell.offset(1, 1, 1));
        var state = ModBlocks.ICF_CONTROLLER.get().defaultBlockState().setValue(HorizontalMachineBlock.FACING, Direction.SOUTH);
        var player = FakePlayerFactory.getMinecraft(level);
        player.setShiftKeyDown(false);
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        for (var change : List.of(last, pos)) {
            level.setBlock(pos, state, Block.UPDATE_ALL);
            var controller = (ICFControllerBlockEntity) level.getBlockEntity(pos);
            level.setBlock(cell, ModBlocks.ICF_LASER_CELL.get().defaultBlockState(), Block.UPDATE_ALL);
            for (var side : Direction.values()) {
                if (side == Direction.SOUTH) continue;
                var part = side == Direction.EAST ? ModBlocks.ICF_LASER_PORT : ModBlocks.ICF_LASER_CASING;
                level.setBlock(cell.relative(side), part.get().defaultBlockState(), Block.UPDATE_ALL);
            }
            // Replace a yet-to-be-converted block midway, or the controller on the final placement.
            var trigger = change.equals(last) ? port : last;
            Consumer<BlockEvent.NeighborNotifyEvent> obstruction = event -> {
                if (event.getLevel() == level && event.getPos().equals(trigger) && event.getState().is(ModBlocks.ICF_BLOCK.get())) {
                    level.setBlock(change, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                }
            };
            MinecraftForge.EVENT_BUS.addListener(obstruction);
            try {
                state.getBlock().use(state, level, pos, player, InteractionHand.MAIN_HAND, hit);
                assertTrue(level.getBlockState(change).is(Blocks.STONE), "retain the new obstruction");
                assertTrue(!controller.isAssembled(), "cannot finish assembly after a placement was invalidated");
                assertTrue(level.getBlockState(cell).is(ModBlocks.ICF_LASER_CELL.get())
                        && level.getBlockState(port).is(ModBlocks.ICF_LASER_PORT.get()), "restore original cell and port");
                for (var side : Direction.values()) {
                    var part = cell.relative(side);
                    if (part.equals(change) || part.equals(port) || part.equals(pos)) continue;
                    assertTrue(level.getBlockState(part).is(ModBlocks.ICF_LASER_CASING.get()), "restore casing " + part);
                }
            } finally {
                MinecraftForge.EVENT_BUS.unregister(obstruction);
                for (var side : Direction.values()) level.removeBlock(cell.relative(side), false);
                level.removeBlock(cell, false);
            }
        }
        helper.succeed();
    }

    private static void forceLoaded(ServerLevel level, BlockPos min, BlockPos max) {
        for (int chunkX = min.getX() >> 4; chunkX <= max.getX() >> 4; chunkX++) {
            for (int chunkZ = min.getZ() >> 4; chunkZ <= max.getZ() >> 4; chunkZ++) {
                level.getChunk(chunkX, chunkZ);
            }
        }
    }

    private static void clear(ServerLevel level, BlockPos min, BlockPos max) {
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
        }
    }

    private static void assertEquals(long expected, long actual, String message) {
        if (expected != actual) {
            throw new AssertionError(message + ": expected " + expected + ", got " + actual);
        }
    }

    private static void assertTrue(boolean value, String message) {
        if (!value) {
            throw new AssertionError(message);
        }
    }

    private static void assertFloatEquals(float expected, float actual, String message) {
        if (Math.abs(expected - actual) > 0.001F) {
            throw new AssertionError(message + ": expected " + expected + ", got " + actual);
        }
    }
}
