package com.hbm.ntm.gametest;

import com.google.gson.JsonParser;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.LegacyOffsetMultiblockBlock;
import com.hbm.ntm.block.SemiconductorMachineBlock;
import com.hbm.ntm.block.SemiconductorMachineKind;
import com.hbm.ntm.blockentity.AirPurifierBlockEntity;
import com.hbm.ntm.blockentity.EuvLithographyBlockEntity;
import com.hbm.ntm.blockentity.SemiconductorMachineBlockEntity;
import com.hbm.ntm.cleanroom.CleanroomEnvironment;
import com.hbm.ntm.energy.HbmEnergyReceiver;
import com.hbm.ntm.fluid.*;
import com.hbm.ntm.item.FluidPipetteItem;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.room.CleanroomBoundary;
import com.hbm.ntm.room.SealedRoomManager;
import com.hbm.ntm.sound.SemiconductorSound;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

@PrefixGameTestTemplate(false)
public final class SemiconductorMachineGameTests {
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty")
    public static void semiconductorSoundTracksOnlyMotionAndCutting(GameTestHelper helper) {
        var dicer = SemiconductorMachineKind.WAFER_DICER;
        var saw = SemiconductorMachineKind.WAFER_SAW;
        var grower = SemiconductorMachineKind.SILICON_CRYSTAL_GROWER;
        int passes = 0, frames = 0;
        boolean wasCutting = false;
        for (int i = 1; i <= 2160; i++) {
            boolean cutting = SemiconductorSound.forFrame(dicer, i) == SemiconductorSound.DICE_CUT;
            if (cutting && !wasCutting) passes++;
            if (cutting) frames++;
            wasCutting = cutting;
        }
        check(passes == 18 && frames == 680, "18 separate passes over the silicon " + passes + "/" + frames);
        for (int frame : new int[]{1, 61, 109, 148, 179, 889, 913, 1933, 1957, 2017, 2051, 2101})
            check(SemiconductorSound.forFrame(dicer, frame) == SemiconductorSound.CARRIAGE, "motor only " + frame);
        for (int frame : new int[]{2005, 2029, 2099, 2113, 2160})
            check(SemiconductorSound.forFrame(dicer, frame) == SemiconductorSound.SILENT, "dicer stationary " + frame);
        check(SemiconductorSound.forFrame(saw, 12) == SemiconductorSound.SILENT
                && SemiconductorSound.forFrame(saw, 255) == SemiconductorSound.CARRIAGE
                && SemiconductorSound.forFrame(saw, 256) == SemiconductorSound.WIRE_CUT
                && SemiconductorSound.forFrame(saw, 8211) == SemiconductorSound.WIRE_CUT
                && SemiconductorSound.forFrame(saw, 8212) == SemiconductorSound.CARRIAGE
                && SemiconductorSound.forFrame(saw, 8593) == SemiconductorSound.SILENT, "real wire contact window");
        for (int frame : new int[]{1, 288, 7045, 7680, 8425, 8544, 8617, 8640})
            check(SemiconductorSound.forFrame(grower, frame) == SemiconductorSound.SILENT, "grower still " + frame);
        for (int frame : new int[]{289, 577, 1009, 6841, 7044, 7681, 7777, 8065, 8424, 8545, 8616})
            check(SemiconductorSound.forFrame(grower, frame) != SemiconductorSound.SILENT, "grower motion " + frame);
        for (int t = 0; t < 240; t++) {
            boolean alarm = t < 20 || t >= 80 && t < 100 || t >= 160 && t < 180;
            check((SemiconductorSound.alarm(t) == SemiconductorSound.ALARM) == alarm, "alarm cadence " + t);
            check(EuvLithographyBlockEntity.alarmLampLit(t) == ((t / 10) % 2 == 0),
                    "fault lamp flashes every second even between alarm sounds " + t);
        }
        var client = new SemiconductorMachineBlockEntity(BlockPos.ZERO, ModBlocks.WAFER_DICER.get().defaultBlockState());
        var tag = client.getClientSyncTag();
        tag.putBoolean("Playing", true);
        tag.putInt("ElapsedTicks", 100);
        client.handleClientSyncTag(tag);
        check(client.workingSound() == SemiconductorSound.SILENT, "a preview cannot fake cutting");
        tag.putBoolean("RecipeActive", true);
        client.handleClientSyncTag(tag);
        check(client.workingSound() == SemiconductorSound.DICE_CUT, "real paid work follows the production playhead");
        tag.putBoolean("Playing", false);
        client.handleClientSyncTag(tag);
        check(client.workingSound() == SemiconductorSound.SILENT, "a frozen cut does not run the blade");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", timeoutTicks = 200)
    public static void semiconductorFourFacingUniversalPortsAndRestrictedStorage(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos core = helper.absolutePos(new BlockPos(22, 160, 22));
        var dedicated = List.of(item("silicon_wafer"), item("wafer_scrapped"), item("wafer_cpu"),
                item("silicon_monocrystal"), new ItemStack(ModItems.ULTRAPURE_WATER_FILTER.get()),
                item("light_source_near_uv"), item("light_source_duv"), item("light_source_euv"),
                new ItemStack(ModItems.BATTERY_REDSTONE.get()));
        for (var block : machines()) for (Direction facing : Direction.Plane.HORIZONTAL) {
            var state = block.defaultBlockState().setValue(SemiconductorMachineBlock.FACING, facing);
            var layout = block.getMultiblockLayout(state, level, core);
            for (BlockPos offset : layout.offsets()) {
                level.getChunkAt(core.offset(offset));
                level.setBlock(core.offset(offset), Blocks.AIR.defaultBlockState(), 2);
            }
            level.setBlock(core, state, 2);
            check(MultiblockHelper.fillLayout(level, core, layout), "full layout placement");
            var machine = (SemiconductorMachineBlockEntity) level.getBlockEntity(core);
            var kind = machine.kind();
            check(layout.offsets().size() == kind.width() * kind.height() * kind.depth(), "all housing cells");
            check(machine.getPower() == 0 && machine.getAllTanks().stream().allMatch(HbmFluidTank::isEmpty), "no fabricated resources");
            if (kind == SemiconductorMachineKind.WAFER_SAW || kind == SemiconductorMachineKind.WAFER_DICER) {
                long acceptedInputs = ForgeRegistries.ITEMS.getValues().stream().map(ItemStack::new)
                        .filter(stack -> machine.inventory().isItemValid(0, stack)).count();
                check(acceptedInputs == (kind == SemiconductorMachineKind.WAFER_SAW ? 3 : 6), "exact published input family");
            }
            for (var source : kind.ports()) {
                BlockPos offset = SemiconductorMachineBlock.rotateOffset(source.cell(), facing);
                Direction outward = rotate(source.outward(), facing);
                var port = level.getBlockEntity(core.offset(offset));
                var nativeEnergy = (HbmEnergyReceiver) port;
                check(nativeEnergy.canConnectEnergy(outward) && !nativeEnergy.canConnectEnergy(Direction.UP), "native face restriction");
                machine.setPower(0);
                check(nativeEnergy.transferPower(65536) == 0 && machine.getPower() == 65536, "native universal HE");
                var fe = port.getCapability(ForgeCapabilities.ENERGY, outward).orElseThrow(AssertionError::new);
                check(fe.receiveEnergy(17, false) == 17 && machine.getPower() == 65553, "FE shares HE storage");
                check(!port.getCapability(ForgeCapabilities.ENERGY, Direction.UP).isPresent(), "wrong Forge face rejected");
                var automation = port.getCapability(ForgeCapabilities.ITEM_HANDLER, outward).orElseThrow(AssertionError::new);
                check(automation.getSlots() == machine.inventory().getSlots() - 1, "battery excluded from automation");
                check(!port.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).isPresent(), "wrong item face rejected");
                for (var stack : dedicated) {
                    boolean accepted = switch (kind) {
                        case WAFER_DICER -> stack.is(ModItems.legacyItem("wafer_cpu").get());
                        case WAFER_SAW -> stack.is(ModItems.legacyItem("silicon_monocrystal").get());
                        case ULTRAPURE_WATER_MACHINE -> stack.is(ModItems.ULTRAPURE_WATER_FILTER.get());
                        case SILICON_CRYSTAL_GROWER -> false;
                    };
                    int inputCount = kind == SemiconductorMachineKind.SILICON_CRYSTAL_GROWER ? 4 : 1;
                    for (int slot = 0; slot < inputCount; slot++) {
                        check(automation.isItemValid(slot, stack) == accepted
                                        && machine.inventory().isItemValid(slot, stack) == accepted
                                        && automation.insertItem(slot, stack.copy(), true).isEmpty() == accepted
                                        && automation.getStackInSlot(slot).isEmpty(),
                                "GUI and port agree on " + kind + " " + stack);
                        if (!accepted)
                            check(ItemStack.matches(automation.insertItem(slot, stack.copy(), false), stack)
                                    && automation.getStackInSlot(slot).isEmpty(), "wrong input must stay with its sender");
                    }
                }
                ItemStack input = item(kind == SemiconductorMachineKind.WAFER_SAW ? "silicon_monocrystal" : "wafer_cpu");
                if (kind == SemiconductorMachineKind.SILICON_CRYSTAL_GROWER) {
                    check(automation.getSlots() == 5, "grower automation excludes battery");
                    for (int slot = 0; slot < 4; slot++) {
                        check(automation.insertItem(slot, new ItemStack(Items.IRON_INGOT), false).isEmpty(), "four generic raw-material inputs");
                        automation.extractItem(slot, 64, false);
                    }
                    check(!automation.insertItem(4, input.copy(), false).isEmpty(), "grower output rejects insertion");
                    machine.inventory().setStackInSlot(4, input.copy());
                    check(!automation.extractItem(4, 1, false).isEmpty(), "grower output can extract");
                } else if (kind == SemiconductorMachineKind.ULTRAPURE_WATER_MACHINE) {
                    check(!automation.insertItem(0, new ItemStack(Items.PAPER), false).isEmpty(), "unknown filter rejected");
                    long acceptedFilters = ForgeRegistries.ITEMS.getValues().stream().map(ItemStack::new)
                            .filter(stack -> machine.inventory().isItemValid(0, stack)).count();
                    check(acceptedFilters == 1, "only approved filter item accepted");
                    check(automation.insertItem(0, new ItemStack(ModItems.ULTRAPURE_WATER_FILTER.get()), false).isEmpty(), "approved filter accepted");
                    automation.extractItem(0, 64, false);
                } else {
                    check(automation.insertItem(0, input.copy(), false).isEmpty(), "approved input accepted");
                    automation.extractItem(0, 64, false);
                    check(!automation.insertItem(0, new ItemStack(Items.DIRT), false).isEmpty(), "unapproved input rejected");
                    for (int slot = 1; slot <= 9; slot++) {
                        check(!automation.insertItem(slot, input.copy(), false).isEmpty(), "output rejects automatic insertion");
                        check(!machine.inventory().insertItem(slot, input.copy(), false).isEmpty(), "output rejects GUI insertion");
                        machine.inventory().setStackInSlot(slot, input.copy());
                        check(!automation.extractItem(slot, 1, false).isEmpty(), "output extraction available");
                    }
                    check(machine.inventory().isItemValid(10, new ItemStack(ModItems.BATTERY_REDSTONE.get())), "GUI battery accepts battery");
                }
                var fluids = port.getCapability(ForgeCapabilities.FLUID_HANDLER, outward).orElseThrow(AssertionError::new);
                FluidType incoming = switch (kind) {
                    case ULTRAPURE_WATER_MACHINE -> HbmFluids.WATER;
                    case SILICON_CRYSTAL_GROWER -> HbmFluids.XENON;
                    default -> HbmFluids.ULTRAPURE_WATER;
                };
                machine.getAllTanks().forEach(tank -> tank.setFill(0));
                check(fluids.fill(HbmFluidForgeMappings.toForge(incoming, 200), FluidAction.EXECUTE) == 200, "correct fluid fills");
                check(fluids.fill(HbmFluidForgeMappings.toForge(HbmFluids.BRINE, 200), FluidAction.EXECUTE) == 0, "output brine cannot fill");
                for (var action : FluidAction.values())
                    check(fluids.drain(HbmFluidForgeMappings.toForge(incoming, 100), action).isEmpty()
                            && fluids.drain(100, action).isEmpty(), "input cannot drain " + action);
                var nativeFluids = (HbmFluidReceiver) port;
                for (var other : List.of(HbmFluids.WATER, HbmFluids.ULTRAPURE_WATER, HbmFluids.BRINE,
                        HbmFluids.PHOTORESIST, HbmFluids.XENON)) {
                    if (incoming == other) continue;
                    var offer = HbmFluidForgeMappings.toForge(other, 100);
                    check(!offer.isEmpty() && !fluids.isFluidValid(0, offer)
                            && fluids.fill(offer, FluidAction.SIMULATE) == 0 && fluids.fill(offer, FluidAction.EXECUTE) == 0
                            && nativeFluids.getDemand(other, 0) == 0 && nativeFluids.transferFluid(other, 0, 100) == 100
                            && machine.getAllTanks().get(0).getFill() == 200, "no cross-feed " + other + " into " + kind);
                }
                check(nativeFluids.transferFluid(incoming, 0, 100) == 0, "native fluid input");
                check(nativeFluids.transferFluid(HbmFluids.BRINE, 0, 100) == 100, "native output-only fluid refuses input");
                var sender = (HbmFluidProvider) machine.getLegacyProxyDelegate(core.offset(offset));
                check(sender.getFluidAvailable(incoming, 0) == 0, "native port never offers the feed");
                sender.useUpFluid(incoming, 0, 50);
                check(machine.getAllTanks().get(0).getFill() == 300, "native withdrawals cannot debit the feed");
                if (kind == SemiconductorMachineKind.ULTRAPURE_WATER_MACHINE) {
                    for (int i = 1; i <= 2; i++) {
                        var tank = machine.getAllTanks().get(i);
                        tank.setFill(200);
                        check(fluids.drain(HbmFluidForgeMappings.toForge(tank.getTankType(), 100), FluidAction.EXECUTE).getAmount() == 100,
                                "water-machine outputs drain");
                    }
                }
            }
            var housing = level.getBlockEntity(core.offset(SemiconductorMachineBlock.rotateOffset(new BlockPos(0, 1, 0), facing)));
            check(!housing.getCapability(ForgeCapabilities.ENERGY, null).isPresent(), "plain dummy is not universal port");
            if (kind != SemiconductorMachineKind.ULTRAPURE_WATER_MACHINE)
                check(!machine.getCapability(ForgeCapabilities.ENERGY, null).isPresent(), "non-port core is not an extra connector");
            MultiblockHelper.removeLayout(level, core, layout);
            level.removeBlockEntity(core); level.removeBlock(core, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "semiconductorSiphon")
    public static void semiconductorSiphonUsesReceivingTanksOnCoresAndDummies(GameTestHelper helper) {
        var level = helper.getLevel();
        var core = helper.absolutePos(new BlockPos(384, 180, 384));
        var player = new net.minecraftforge.common.util.FakePlayer(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "SiphonFixture"));
        player.setPos(Vec3.atCenterOf(core.west()));
        var inventory = player.getInventory();
        var blocks = new ArrayList<LegacyOffsetMultiblockBlock>(machines());
        blocks.add(ModBlocks.EUV_LITHOGRAPHY.get());
        for (var block : blocks) {
            var state = block.defaultBlockState().setValue(SemiconductorMachineBlock.FACING, Direction.NORTH);
            var layout = block.getMultiblockLayout(state, level, core);
            // This fixture extends beyond the small template. Leave no collision with earlier test structures.
            for (var offset : layout.offsets()) {
                var cell = core.offset(offset);
                level.getChunkAt(cell);
                level.setBlock(cell, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            level.setBlock(core, state, Block.UPDATE_CLIENTS);
            try {
                if (!MultiblockHelper.fillLayout(level, core, layout) || !MultiblockHelper.isLayoutComplete(level, core, layout))
                    throw new AssertionError("Failed to form " + block + " at " + core + ": "
                            + MultiblockHelper.findLayoutProblems(level, core, layout));
                var machine = level.getBlockEntity(core);
                var receiver = (HbmStandardFluidReceiver) machine;
                if (machine instanceof EuvLithographyBlockEntity euv) {
                    var saved = euv.saveWithoutMetadata();
                    saved.putString("Selection", "euv.wafer_cpu");
                    euv.load(saved);
                    euv.tick();
                    check(euv.selectedRecipe() != null && euv.getReceivingTanks().equals(euv.getAllTanks())
                            && euv.getAllTanks().size() == 2
                            && euv.getAllTanks().get(0).getTankType() == HbmFluids.ULTRAPURE_WATER
                            && euv.getAllTanks().get(1).getTankType() == HbmFluids.PHOTORESIST,
                            "published CPU mask keeps left water and right resist in siphon order");
                } else check(receiver.getReceivingTanks().size() == 1, "single feed " + block);
                var inputs = receiver.getReceivingTanks();
                // Every north-facing machine has a proxy port one cell south of its core.
                for (var hit : List.of(core, core.south())) {
                    inventory.clearContent();
                    inventory.selected = 0;
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SIPHON.get()));
                    var lab = new ItemStack(ModItems.PIPETTE_LABORATORY.get());
                    inventory.setItem(1, lab);
                    if (block == ModBlocks.ULTRAPURE_WATER_MACHINE.get()) {
                        inventory.setItem(2, new ItemStack(ModItems.PIPETTE.get()));
                        inventory.setItem(3, new ItemStack(ModItems.FLUID_TANK_EMPTY.get(), 3));
                        inventory.setItem(4, new ItemStack(Items.BUCKET));
                        for (int fill : new int[]{1375, 375}) {
                            receiver.getAllTanks().forEach(t -> t.setFill(fill));
                            check(!siphon(player, hit) && receiver.getAllTanks().stream().allMatch(t -> t.getFill() == fill),
                                    "ordinary water is unsiphonable and both filtration products are output-only");
                        }
                        continue;
                    }
                    inputs.forEach(t -> t.setFill(375));
                    check(!siphon(player, hit) && inputs.stream().allMatch(t -> t.getFill() == 375),
                            "laboratory pipette alone cannot collect the remainder");
                    inputs.forEach(t -> t.setFill(1000));
                    var pipette = (FluidPipetteItem) (hit.equals(core) ? ModItems.PIPETTE.get() : ModItems.PIPETTE_BORON.get());
                    inventory.setItem(2, new ItemStack(pipette));
                    check(!siphon(player, hit) && inputs.stream().allMatch(t -> t.getFill() == 1000),
                            "a full bucket cannot go straight into a pipette");
                    inputs.forEach(t -> t.setFill(1375));
                    for (int i = 0; i < inputs.size(); i++) {
                        var tank = inputs.get(i);
                        var type = tank.getTankType();
                        var remainder = new ItemStack(pipette);
                        inventory.setItem(2, remainder);
                        inventory.setItem(3, new ItemStack(type == HbmFluids.XENON
                                ? ModItems.GAS_EMPTY.get() : ModItems.FLUID_TANK_EMPTY.get()));
                        check(siphon(player, hit) && tank.isEmpty() && tank.getTankType() == type,
                                "siphon empties only the first matching feed without losing its identity " + type);
                        check(inventory.items.stream().mapToInt(stack -> HbmFluidContainerRegistry.getFluidContent(stack, type)
                                        * stack.getCount()).sum() == 1000
                                && pipette.getFirstFluidType(remainder) == type && pipette.getFill(remainder) == 375
                                && ((FluidPipetteItem) lab.getItem()).getFill(lab) == 0,
                                "one registered container plus 375 mB in the eligible pipette " + type);
                        if (machine instanceof EuvLithographyBlockEntity)
                            check(inputs.get(0).isEmpty() && inputs.get(1).getFill() == (i == 0 ? 1375 : 0),
                                    "first click empties only left water, second empties right resist");
                    }
                }
            } finally {
                inventory.clearContent();
                MultiblockHelper.removeLayout(level, core, layout);
                level.removeBlockEntity(core);
                level.removeBlock(core, false);
            }
        }
        helper.succeed();
    }

    private static boolean siphon(ServerPlayer player, BlockPos pos) {
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.WEST, pos, false);
        player.setShiftKeyDown(true);
        try {
            return player.gameMode.useItemOn(player, player.serverLevel(), player.getMainHandItem(),
                    InteractionHand.MAIN_HAND, hit).consumesAction();
        } finally {
            player.setShiftKeyDown(false);
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", timeoutTicks = 200)
    public static void semiconductorSnapshotSaveAnimationRestartAndUnload(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(45, 160, 45));
        for (var block : machines()) {
            level.getChunkAt(pos);
            var state = block.defaultBlockState();
            level.setBlock(pos, state, 2);
            var machine = (SemiconductorMachineBlockEntity) level.getBlockEntity(pos);
            check(machine.getRecipeProgress() == 0, "new machines have no manufacturing progress");
            machine.setPower(65536);
            if (!machine.getAllTanks().isEmpty()) machine.getAllTanks().get(0).setFill(8000);
            if (machine.batterySlot() >= 0)
                machine.inventory().setStackInSlot(machine.batterySlot(), new ItemStack(ModItems.BATTERY_REDSTONE.get()));
            if (machine.kind().cycleMillis() > 0) {
                machine.startRecipeAnimation();
                for (int i = 0; i < 5; i++) machine.tick();
                check(machine.animationMillis(0) > 0, "animation advances");
                machine.startRecipeAnimation();
                check(machine.animationMillis(0) == 0 && machine.isAnimationPlaying(), "each new cycle restarts active animation");
                machine.toggleAnimation();
            } else {
                machine.startRecipeAnimation();
                check(machine.animationMillis(0) == 0 && !machine.isAnimationPlaying(), "static source stays static");
            }
            machine.setRecipeProgress(.5);
            machine.toggleAnimation();
            check(machine.getRecipeProgress() == .5, "manual preview never changes manufacturing progress");
            machine.toggleAnimation();
            check(machine.getRecipeProgress() == .5, "pausing preview preserves manufacturing progress");
            machine.setPower(65536);
            var loaded = new SemiconductorMachineBlockEntity(pos, state);
            loaded.load(machine.saveWithoutMetadata());
            var client = new SemiconductorMachineBlockEntity(pos, state);
            client.handleClientSyncTag(machine.getClientSyncTag());
            for (var copy : List.of(loaded, client)) {
                check(copy.getPower() == 65536 && copy.getMaxPower() == machine.getMaxPower(), "complete long energy snapshot/save");
                check(copy.inventory().getSlots() == machine.inventory().getSlots(), "fixed slot count");
                check(copy.getRecipeProgress() == .5, "manufacturing progress saves and synchronizes independently");
                if (!copy.getAllTanks().isEmpty()) check(copy.getAllTanks().get(0).getFill() == 8000, "tank snapshot/save");
                if (copy.batterySlot() >= 0) check(copy.inventory().getStackInSlot(copy.batterySlot()).is(ModItems.BATTERY_REDSTONE.get()), "inventory snapshot/save");
            }
            machine.startRecipeAnimation();
            check(machine.getRecipeProgress() == 0, "new cycle clears prior manufacturing progress");
            if (machine.kind().cycleMillis() == 0)
                check(machine.animationMillis(0) == 0 && !machine.isAnimationPlaying(), "static water source can hold progress without invented animation");
            var port = machine.getLegacyProxyDelegate(pos.offset(SemiconductorMachineBlock.rotateOffset(
                    machine.kind().ports().get(0).cell(), state.getValue(SemiconductorMachineBlock.FACING))));
            var energy = port.getCapability(ForgeCapabilities.ENERGY, null).orElseThrow(AssertionError::new);
            var items = port.getCapability(ForgeCapabilities.ITEM_HANDLER, null).resolve();
            var fluids = port.getCapability(ForgeCapabilities.FLUID_HANDLER, null).resolve();
            machine.onChunkUnloaded();
            check(energy.receiveEnergy(100, false) == 0 && ((HbmEnergyReceiver) port).transferPower(100) == 100, "cached energy refuses unloaded mutations");
            if (items.isPresent()) check(!items.get().insertItem(0, item("silicon_monocrystal"), false).isEmpty(), "cached item refuses unloaded insertion");
            if (fluids.isPresent()) {
                check(fluids.get().fill(HbmFluidForgeMappings.toForge(HbmFluids.WATER, 100), FluidAction.EXECUTE) == 0, "cached fluid refuses unloaded fill");
                check(fluids.get().drain(100, FluidAction.EXECUTE).isEmpty(), "cached fluid refuses unloaded drain");
                check(((HbmFluidReceiver) port).transferFluid(machine.getAllTanks().get(0).getTankType(), 0, 100) == 100,
                        "native cached fluid refuses unloaded input");
            }
            machine.onLoad();
            level.removeBlockEntity(pos); level.removeBlock(pos, false);
            check(energy.receiveEnergy(1, false) == 0, "removed cached energy refuses mutation");
        }
        var euvState = ModBlocks.EUV_LITHOGRAPHY.get().defaultBlockState();
        level.setBlock(pos, euvState, 2);
        var euv = (com.hbm.ntm.blockentity.EuvLithographyBlockEntity) level.getBlockEntity(pos);
        check(euv.getRecipeProgress() == 0, "EUV defaults to zero manufacturing progress");
        euv.setRecipeProgress(.5);
        euv.toggleAnimation();
        check(euv.getRecipeProgress() == .5, "EUV preview leaves manufacturing progress unchanged");
        var euvLoaded = new com.hbm.ntm.blockentity.EuvLithographyBlockEntity(pos, euvState);
        euvLoaded.load(euv.saveWithoutMetadata());
        var euvClient = new com.hbm.ntm.blockentity.EuvLithographyBlockEntity(pos, euvState);
        euvClient.handleClientSyncTag(euv.getClientSyncTag());
        check(euvLoaded.getRecipeProgress() == .5 && euvClient.getRecipeProgress() == .5, "EUV progress persists and synchronizes");
        euv.startRecipeAnimation();
        check(euv.getRecipeProgress() == 0 && euv.animationMillis(0) == 0, "EUV actual new-cycle hook resets progress and animation");
        level.removeBlockEntity(pos); level.removeBlock(pos, false);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", timeoutTicks = 1000000)
    public static void semiconductorReadersUseSharedVerifiedEnvironment(GameTestHelper helper) {
        var level = helper.getLevel();
        long beforeTime = level.getGameTime();
        SealedRoomManager.Handle room = null;
        BlockPos corner = helper.absolutePos(new BlockPos(65, 150, 65));
        try {
            for (int x = 0; x < 7; x++) for (int y = 0; y < 5; y++) for (int z = 0; z < 5; z++) {
                BlockPos cell = corner.offset(x, y, z);
                level.getChunkAt(cell);
                boolean wall = x == 0 || x == 6 || y == 0 || y == 4 || z == 0 || z == 4;
                level.setBlock(cell, wall ? ModBlocks.CONCRETE.get().defaultBlockState() : Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
            BlockPos root = corner.offset(1, 1, 1);
            level.setBlock(root, ModBlocks.AIR_PURIFIER.get().defaultBlockState(), Block.UPDATE_ALL);
            var units = new java.util.ArrayList<SemiconductorMachineBlockEntity>();
            int x = 1;
            for (var block : machines()) {
                BlockPos cell = corner.offset(x++, 1, 2);
                level.setBlock(cell, block.defaultBlockState(), Block.UPDATE_ALL);
                var machine = (SemiconductorMachineBlockEntity) level.getBlockEntity(cell);
                if (machine.kind() == SemiconductorMachineKind.ULTRAPURE_WATER_MACHINE) {
                    check(!machine.getBlockState().is(CleanroomEnvironment.READERS) && !machine.needsCleanroomIndicator(),
                            "water treatment is independent and never warns");
                    level.removeBlockEntity(cell);
                    level.removeBlock(cell, false);
                    continue;
                }
                check(machine.getBlockState().is(CleanroomEnvironment.READERS) && machine.needsCleanroomIndicator(),
                        "idle dedicated machine reports cleanroom status even before loading inputs");
                units.add(machine);
            }
            var serializer = new GenericMachineRecipe.Serializer(GenericMachineRecipe.Machine.EUV_LITHOGRAPHY);
            var clean = serializer.fromJson(new ResourceLocation(HbmNtm.MOD_ID, "test/semiconductor_environment"),
                    JsonParser.parseString("{\"duration\":1,\"requires_cleanroom\":true}").getAsJsonObject());
            var normal = serializer.fromJson(new ResourceLocation(HbmNtm.MOD_ID, "test/semiconductor_normal"),
                    JsonParser.parseString("{\"duration\":1}").getAsJsonObject());
            for (var unit : units) check(!unit.permitsRecipeEnvironment(clean) && unit.permitsRecipeEnvironment(normal), "recipe demand is independent of reader membership");
            var manager = SealedRoomManager.get(level);
            room = manager.register(root, CleanroomBoundary.INSTANCE);
            CleanroomAsyncTestSupport.finish(manager, List.of(room));
            var purifier = (AirPurifierBlockEntity) level.getBlockEntity(root);
            CleanroomAsyncTestSupport.purify(level, purifier);
            for (var unit : units) check(unit.cleanroomEnvironment().clean() && !unit.permitsRecipeEnvironment(clean)
                    && unit.permitsRecipeEnvironment(normal), "refill tick admits only ordinary recipes");
            CleanroomAsyncTestSupport.tick(level, purifier);
            for (var unit : units) check(unit.cleanroomEnvironment().clean() && unit.permitsRecipeEnvironment(clean), "shared verified room grants permission");
            purifier.setPower(0);
            for (var unit : units) check(!unit.permitsRecipeEnvironment(clean), "outage immediately removes cleanroom permission");
            helper.succeed();
        } finally {
            if (room != null) room.close();
            ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(beforeTime);
        }
    }

    private static List<SemiconductorMachineBlock> machines() {
        return List.of(ModBlocks.SILICON_CRYSTAL_GROWER.get(), ModBlocks.WAFER_SAW.get(),
                ModBlocks.WAFER_DICER.get(), ModBlocks.ULTRAPURE_WATER_MACHINE.get());
    }
    private static Direction rotate(Direction direction, Direction facing) {
        BlockPos vector = SemiconductorMachineBlock.rotateOffset(new BlockPos(direction.getStepX(), 0, direction.getStepZ()), facing);
        return Direction.fromDelta(vector.getX(), 0, vector.getZ());
    }
    private static ItemStack item(String id) { return new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(HbmNtm.MOD_ID, id))); }
    private static void check(boolean value, String description) { if (!value) throw new AssertionError(description); }
    private SemiconductorMachineGameTests() { }
}
