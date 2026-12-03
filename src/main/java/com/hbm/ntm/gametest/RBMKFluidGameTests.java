package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.RBMKColumnBlock;
import com.hbm.ntm.blockentity.FluidPipeBlockEntity;
import com.hbm.ntm.blockentity.FluidTankBlockEntity;
import com.hbm.ntm.blockentity.RBMKColumnBlockEntity;
import com.hbm.ntm.fluid.*;
import com.hbm.ntm.neutron.RBMKStructureDimensions;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.item.FluidIdentifierItem;
import com.hbm.ntm.menu.FluidTankMenu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.inventory.ClickType;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.RegistryObject;

/** Real column/pipe regressions; throughput expectations come from Fluid MK2 and RBMK 1.7.10. */
@PrefixGameTestTemplate(false)
public final class RBMKFluidGameTests {
    private RBMKFluidGameTests() {}

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fluidStorage")
    public static void guiCanRetrieveIdentifiersFromAutomationLockedInventories(GameTestHelper helper) {
        var player = FakePlayerFactory.getMinecraft(helper.getLevel());
        var pos = helper.absolutePos(new BlockPos(0, 5, 0));
        var silex = new com.hbm.ntm.blockentity.SilexBlockEntity(pos,
                ModBlocks.MACHINE_SILEX.get().defaultBlockState());
        var rotary = new com.hbm.ntm.blockentity.RotaryFurnaceBlockEntity(pos,
                ModBlocks.MACHINE_ROTARY_FURNACE.get().defaultBlockState());
        var silexMenu = new com.hbm.ntm.menu.SilexMenu(1, player.getInventory(), silex);
        var rotaryMenu = new com.hbm.ntm.menu.RotaryFurnaceMenu(1, player.getInventory(), rotary);
        var identifier = new ItemStack(ModItems.FLUID_IDENTIFIER_MULTI.get());
        FluidIdentifierItem.setType(identifier, HbmFluids.WATER, true);
        for (int i = 0; i < 2; i++) {
            var menu = i == 0 ? silexMenu : rotaryMenu;
            var items = i == 0 ? silex.getItems() : rotary.getItems();
            int slot = i == 0 ? 1 : 3;
            menu.setCarried(identifier.copy());
            menu.clicked(slot, 0, ClickType.PICKUP, player);
            check(menu.getCarried().isEmpty(), "GUI stores identifier");
            check(items.extractItem(slot, 1, true).isEmpty(), "automation cannot extract identifier");
            menu.clicked(slot, 0, ClickType.PICKUP, player);
            check(ItemStack.matches(identifier, menu.getCarried()), "GUI retrieves exact identifier including NBT");
            check(items.getStackInSlot(slot).isEmpty(), "GUI removal debits inventory once");
        }
        // The take-only container output shares the library removal path too.
        silex.getItems().setStackInSlot(3, new ItemStack(Items.BUCKET, 4));
        check(silex.getItems().extractItem(3, 1, true).isEmpty(), "container output is GUI-only in SILEX");
        silexMenu.setCarried(ItemStack.EMPTY);
        silexMenu.clicked(3, 1, ClickType.PICKUP, player);
        equal(2, silexMenu.getCarried().getCount(), "right-click retrieves half the container output");
        equal(2, silex.getItems().getStackInSlot(3).getCount(), "remaining containers retained");
        check(!silexMenu.getSlot(3).mayPlace(new ItemStack(Items.BUCKET)), "take-only insertion still denied");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fluidStorage")
    public static void ordinaryMachineMenusDoNotInheritAutomationFilters(GameTestHelper helper) {
        var player = FakePlayerFactory.getMinecraft(helper.getLevel());
        var pos = helper.absolutePos(new BlockPos(0, 5, 0));
        var waste = new com.hbm.ntm.blockentity.WasteDrumBlockEntity(pos,
                ModBlocks.MACHINE_WASTE_DRUM.get().defaultBlockState());
        var radar = new com.hbm.ntm.blockentity.RadarBlockEntity(pos,
                ModBlocks.MACHINE_RADAR.get().defaultBlockState());
        var zirnox = new com.hbm.ntm.blockentity.ZirnoxReactorBlockEntity(pos,
                ModBlocks.REACTOR_ZIRNOX.get().defaultBlockState());
        var wasteMenu = new com.hbm.ntm.menu.WasteDrumMenu(1, player.getInventory(), waste);
        var radarMenu = new com.hbm.ntm.menu.RadarMenu(1, player.getInventory(), radar);
        var zirnoxMenu = new com.hbm.ntm.menu.ZirnoxReactorMenu(1, player.getInventory(), zirnox);
        for (var menu : List.of(wasteMenu, radarMenu, zirnoxMenu)) {
            menu.setCarried(new ItemStack(Items.STONE));
            menu.clicked(0, 0, ClickType.PICKUP, player);
            check(menu.getCarried().isEmpty(), "ordinary legacy machine slot accepts manual stack");
            equal(1, menu.getSlot(0).getItem().getCount(), "ordinary slot retains stack");
        }
        check(!waste.getItems().isItemValid(0, new ItemStack(Items.STONE)), "waste automation filter preserved");
        check(!radar.getItems().isItemValid(0, new ItemStack(Items.STONE)), "radar automation filter preserved");
        check(!zirnox.getItems().isItemValid(0, new ItemStack(Items.STONE)), "zirnox automation filter preserved");
        // Zirnox fluid outputs are SlotTakeOnly in 1.7.10, unlike its input slots.
        check(!zirnoxMenu.getSlot(25).mayPlace(new ItemStack(Items.BUCKET)), "CO2 output remains take-only");
        check(!zirnoxMenu.getSlot(27).mayPlace(new ItemStack(Items.BUCKET)), "water output remains take-only");
        var icf = new com.hbm.ntm.blockentity.ICFReactorBlockEntity(pos,
                ModBlocks.ICF.get().defaultBlockState());
        var icfMenu = new com.hbm.ntm.menu.ICFReactorMenu(1, player.getInventory(), icf);
        icfMenu.setCarried(new ItemStack(ModItems.ICF_PELLET.get()));
        icfMenu.clicked(5, 0, ClickType.PICKUP, player);
        check(icfMenu.getCarried().isEmpty(), "ICF active pellet slot must allow manual loading");
        check(icf.getItems().getStackInSlot(5).is(ModItems.ICF_PELLET.get()), "active ICF pellet stored");
        check(!icf.getItems().isItemValid(5, new ItemStack(ModItems.ICF_PELLET.get())),
                "ICF automation still excludes active slot");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fluidStorage")
    public static void nuclearDeviceMenusKeepOrdinaryLegacySlots(GameTestHelper helper) {
        var player = FakePlayerFactory.getMinecraft(helper.getLevel());
        for (var block : List.of(ModBlocks.NUKE_GADGET, ModBlocks.NUKE_BOY, ModBlocks.NUKE_MAN,
                ModBlocks.NUKE_TSAR, ModBlocks.NUKE_MIKE, ModBlocks.NUKE_PROTOTYPE,
                ModBlocks.NUKE_FLEIJA, ModBlocks.NUKE_SOLINIUM, ModBlocks.NUKE_N2)) {
            var device = new com.hbm.ntm.blockentity.NuclearDeviceBlockEntity(
                    helper.absolutePos(new BlockPos(0, 5, 0)), block.get().defaultBlockState());
            var menu = new com.hbm.ntm.menu.NuclearDeviceMenu(1, player.getInventory(), device);
            menu.setCarried(new ItemStack(Items.STONE));
            menu.clicked(0, 0, ClickType.PICKUP, player);
            check(menu.getCarried().isEmpty(), "legacy nuclear device GUI accepts ordinary slot insertion");
            check(menu.getSlot(0).getItem().is(Items.STONE), "manual insertion stored");
            check(!device.getItems().isItemValid(0, new ItemStack(Items.STONE)), "component filter preserved");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fluidStorage")
    public static void tankMenusEncodeLoadAndUnloadThroughRealClicks(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        HbmFluidNodespace.unloadLevel(level);
        try {
            // All four hosts share FluidTankMenu; the two large tanks have the
            // restrictive inventory validator that exposed the regression.
            List<Block> blocks = List.of(ModBlocks.MACHINE_BAT9000.get(), ModBlocks.MACHINE_BIGASSTANK.get(),
                    ModBlocks.MACHINE_FLUIDTANK.get(), ModBlocks.BARREL_STEEL.get());
            for (int i = 0; i < blocks.size(); i++) {
                var pos = helper.absolutePos(new BlockPos(i * 18, 5, 0));
                level.getChunkAt(pos);
                level.setBlock(pos, blocks.get(i).defaultBlockState(), Block.UPDATE_ALL);
                var tank = (FluidTankBlockEntity) level.getBlockEntity(pos);
                var menu = new FluidTankMenu(1, player.getInventory(), tank);
                var identifier = new ItemStack(ModItems.FLUID_IDENTIFIER_MULTI.get());
                FluidIdentifierItem.setType(identifier, HbmFluids.WATER, true);
                menu.setCarried(identifier.copy());
                menu.clicked(0, 0, ClickType.PICKUP, player);
                check(menu.getCarried().isEmpty(), "manual identifier insertion must bypass automation rules");
                FluidTankBlockEntity.serverTick(level, pos, tank.getBlockState(), tank);
                check(tank.getTank().getTankType() == HbmFluids.WATER, "identifier selects water");
                check(tank.getItems().getStackInSlot(0).isEmpty(), "identifier input is consumed by transfer");
                check(ItemStack.matches(identifier, tank.getItems().getStackInSlot(1)), "identifier returned intact");

                var full = HbmFluidContainerRegistry.fullContainer(HbmFluidContainerRules.ContainerKind.FLUID_TANK,
                        HbmFluids.WATER);
                int amount = HbmFluidContainerRegistry.getFluidContent(full, HbmFluids.WATER);
                check(amount > 0, "source-backed water canister exists");
                full.setCount(2);
                menu.setCarried(full);
                menu.clicked(2, 0, ClickType.PICKUP, player);
                check(menu.getCarried().isEmpty(), "filled canisters enter the loading slot");
                FluidTankBlockEntity.serverTick(level, pos, tank.getBlockState(), tank);
                equal(amount, tank.getTank().getFill(), "exactly one full canister loaded per tick");
                equal(1, tank.getItems().getStackInSlot(2).getCount(), "remaining full canister retained");
                equal(1, tank.getItems().getStackInSlot(3).getCount(), "empty canister returned");
                // Remove the second input so unloading can be checked independently.
                menu.clicked(2, 0, ClickType.PICKUP, player);
                menu.setCarried(ItemStack.EMPTY);
                var empty = HbmFluidContainerRegistry.emptyContainer(HbmFluidContainerRules.ContainerKind.FLUID_TANK);
                menu.setCarried(empty);
                menu.clicked(4, 0, ClickType.PICKUP, player);
                FluidTankBlockEntity.serverTick(level, pos, tank.getBlockState(), tank);
                equal(0, tank.getTank().getFill(), "unloading conserves fluid");
                equal(amount, HbmFluidContainerRegistry.getFluidContent(tank.getItems().getStackInSlot(5),
                        HbmFluids.WATER), "full canister returned in unloading output");

                // Legacy setType must wait if the identifier output is occupied.
                FluidIdentifierItem.setType(identifier, HbmFluids.DIESEL, true);
                menu.setCarried(identifier);
                menu.clicked(0, 0, ClickType.PICKUP, player);
                tank.getTank().setFill(1000);
                FluidTankBlockEntity.serverTick(level, pos, tank.getBlockState(), tank);
                check(tank.getTank().getTankType() == HbmFluids.WATER, "occupied identifier output blocks retyping");
                equal(1000, tank.getTank().getFill(), "blocked retyping preserves fluid");
                menu.clicked(1, 0, ClickType.PICKUP, player);
                menu.setCarried(ItemStack.EMPTY);
                FluidTankBlockEntity.serverTick(level, pos, tank.getBlockState(), tank);
                check(tank.getTank().getTankType() == HbmFluids.DIESEL, "retyping resumes after output is taken");
                equal(0, tank.getTank().getFill(), "changing fluid discards old contents like legacy setType");
                // A mismatched container may be held in an ordinary GUI slot, but must never be emptied.
                tank.getItems().setStackInSlot(2, new ItemStack(Items.WATER_BUCKET));
                FluidTankBlockEntity.serverTick(level, pos, tank.getBlockState(), tank);
                equal(0, tank.getTank().getFill(), "wrong fluid rejected by shared transfer library");
                check(tank.getItems().getStackInSlot(2).is(Items.WATER_BUCKET), "rejected container preserved");

                if (tank instanceof com.hbm.ntm.blockentity.LegacyBigTankBlockEntity) {
                    var external = tank.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.NORTH)
                            .orElseThrow(() -> new AssertionError("large tank item capability missing"));
                    check(!external.isItemValid(0, identifier), "external automation still cannot configure tank");
                    check(external.extractItem(1, 1, false).isEmpty(), "external automation cannot steal identifier");
                    check(external.extractItem(2, 1, false).isEmpty(), "external automation cannot take pending input");
                    check(!external.extractItem(3, 1, true).isEmpty(), "external automation can take container output");
                }
            }
        } finally {
            HbmFluidNodespace.unloadLevel(level);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "fluidStorage")
    public static void bat9000AcceptsPipeInputAfterMenuEncoding(GameTestHelper helper) {
        var level = helper.getLevel();
        HbmFluidNodespace.unloadLevel(level);
        try {
            var pos = helper.absolutePos(new BlockPos(0, 5, 0));
            level.setBlock(pos, ModBlocks.MACHINE_BAT9000.get().defaultBlockState(), Block.UPDATE_ALL);
            var tank = (FluidTankBlockEntity) level.getBlockEntity(pos);
            var player = FakePlayerFactory.getMinecraft(level);
            var menu = new FluidTankMenu(1, player.getInventory(), tank);
            var id = new ItemStack(ModItems.FLUID_IDENTIFIER_MULTI.get());
            FluidIdentifierItem.setType(id, HbmFluids.WATER, true);
            menu.setCarried(id);
            menu.clicked(0, 0, ClickType.PICKUP, player);
            FluidTankBlockEntity.serverTick(level, pos, tank.getBlockState(), tank);
            var feed = pos.offset(1, 0, 3); // TileEntityMachineBAT9000#getConPos
            pipe(level, feed, HbmFluids.WATER);
            var sourceTank = new HbmFluidTank(HbmFluids.WATER, 10000);
            sourceTank.setFill(10000);
            var source = new Tanks(sourceTank);
            HbmFluidUtil.subscribeProviderToNetwork(level, feed, Direction.NORTH, HbmFluids.WATER, source);
            FluidTankBlockEntity.serverTick(level, pos, tank.getBlockState(), tank);
            var net = HbmFluidNodespace.getNode(level, feed, HbmFluids.WATER).getFluidNet();
            equal(10000, net.update(), "late pipe delivers fluid after menu encoding");
            equal(10000, tank.getTank().getFill(), "real tank receives pipe input");
            equal(0, sourceTank.getFill(), "source debited exactly");
        } finally {
            HbmFluidNodespace.unloadLevel(level);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkFluid")
    public static void boilerRetriesLateFeedPipeOnItsNextTick(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HbmFluidNodespace.unloadLevel(level);
        try {
            BlockPos pos = helper.absolutePos(new BlockPos(0, 5, 0));
            while (Math.floorMod(level.getGameTime() + pos.hashCode(), 20) == 0) pos = pos.east();
            var boiler = placeColumn(level, pos, ModBlocks.RBMK_BOILER);
            // Stable non-empty output keeps the provider-type signature unchanged.
            boiler.boilerSteamTank().setFill(1);
            RBMKColumnBlockEntity.serverTick(level, pos, boiler.getBlockState(), boiler);
            BlockPos feed = pos.below();
            pipe(level, feed, HbmFluids.WATER);
            var water = new Tanks(new HbmFluidTank(HbmFluids.WATER, 10000));
            water.tanks.get(0).setFill(10000);
            HbmFluidUtil.subscribeProviderToNetwork(level, feed, Direction.UP, HbmFluids.WATER, water);
            RBMKColumnBlockEntity.serverTick(level, pos, boiler.getBlockState(), boiler);
            var net = HbmFluidNodespace.getNode(level, feed, HbmFluids.WATER).getFluidNet();
            equal(10000, net.update(), "late pipe must deliver a full feed tank on the next legacy retry");
            equal(10000, boiler.boilerFeedTank().getFill(), "boiler receives full source-backed tank capacity");
            // Replacing an already connected duct must recover through the same next-tick retry.
            boiler.boilerFeedTank().setFill(0);
            water.tanks.get(0).setFill(10000);
            level.setBlock(feed, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            pipe(level, feed, HbmFluids.WATER);
            HbmFluidUtil.subscribeProviderToNetwork(level, feed, Direction.UP, HbmFluids.WATER, water);
            RBMKColumnBlockEntity.serverTick(level, pos, boiler.getBlockState(), boiler);
            net = HbmFluidNodespace.getNode(level, feed, HbmFluids.WATER).getFluidNet();
            equal(10000, net.update(), "replaced duct must not wait for modern twenty-tick keepalive");
        } finally {
            HbmFluidNodespace.unloadLevel(level);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkFluid")
    public static void sixteenBoilersShareFullRateWaterAndSteamWithoutLoss(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HbmFluidNodespace.unloadLevel(level);
        try {
            BlockPos origin = helper.absolutePos(new BlockPos(0, 5, 0));
            var boilers = new ArrayList<RBMKColumnBlockEntity>();
            for (int x = 0; x < 4; x++) for (int z = 0; z < 4; z++) {
                BlockPos pos = origin.offset(x, 0, z);
                boilers.add(placeColumn(level, pos, ModBlocks.RBMK_BOILER));
                pipe(level, pos.below(), HbmFluids.WATER);
                pipe(level, pos.above(RBMKStructureDimensions.neutronScanSegments()), HbmFluids.STEAM);
            }
            var water = new Tanks(new HbmFluidTank(HbmFluids.WATER, 160000));
            var steam = new Tanks(new HbmFluidTank(HbmFluids.STEAM, 16000000));
            for (var boiler : boilers) boiler.boilerSteamTank().setFill(1000000);
            for (var boiler : boilers)
                RBMKColumnBlockEntity.serverTick(level, boiler.getBlockPos(), boiler.getBlockState(), boiler);
            BlockPos feed = origin.below();
            BlockPos outlet = origin.above(RBMKStructureDimensions.neutronScanSegments());
            HbmFluidUtil.subscribeProviderToNetwork(level, feed, Direction.UP, HbmFluids.WATER, water);
            HbmFluidUtil.subscribeReceiverToNetwork(level, outlet, Direction.DOWN, HbmFluids.STEAM, steam);
            var feedNet = HbmFluidNodespace.getNode(level, feed, HbmFluids.WATER).getFluidNet();
            var steamNet = HbmFluidNodespace.getNode(level, outlet, HbmFluids.STEAM).getFluidNet();
            equal(16, feedNet.getReceiverCount(), "all boilers share the same water network");
            equal(16, steamNet.getProviderCount(), "all boilers share the same steam network");
            for (int tick = 0; tick < 40; tick++) {
                feedNet.addProvider(water);
                steamNet.addReceiver(steam);
                water.tanks.get(0).setFill(160000);
                steam.tanks.get(0).setFill(0);
                for (var boiler : boilers) {
                    boiler.boilerFeedTank().setFill(0);
                    boiler.boilerSteamTank().setFill(1000000);
                    feedNet.addReceiver(boiler);
                    steamNet.addProvider(boiler);
                }
                equal(160000, feedNet.update(), "full aggregate water throughput at pass " + tick);
                equal(16000000, steamNet.update(), "full aggregate steam throughput at pass " + tick);
                equal(0, water.tanks.get(0).getFill(), "water source debited exactly");
                equal(16000000, steam.tanks.get(0).getFill(), "steam sink credited exactly");
                for (var boiler : boilers) {
                    equal(10000, boiler.boilerFeedTank().getFill(), "equal-demand columns all receive full feed");
                    equal(0, boiler.boilerSteamTank().getFill(), "each million-mB output tank drains completely");
                }
            }
            // Limited supply is divided by source demand weight, not pipe length or column order.
            water.tanks.get(0).setFill(80000);
            for (var boiler : boilers) boiler.boilerFeedTank().setFill(0);
            equal(80000, feedNet.update(), "limited shared supply transferred exactly");
            for (var boiler : boilers) equal(5000, boiler.boilerFeedTank().getFill(), "half supply shared evenly");
        } finally {
            HbmFluidNodespace.unloadLevel(level);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkFluid")
    public static void fluidLibraryTransfersAllPressuresBeforeDebitingProviders(GameTestHelper helper) {
        var calls = new ArrayList<String>();
        var net = new HbmFluidNet(HbmFluids.WATER);
        var provider = new HbmFluidProvider() {
            public List<HbmFluidTank> getAllTanks() { return List.of(); }
            public long getFluidAvailable(FluidType type, int pressure) { return 100; }
            public int[] getProvidingPressureRange(FluidType type) { return new int[] {0, 1}; }
            public void useUpFluid(FluidType type, int pressure, long amount) { calls.add("debit:" + pressure); }
        };
        var receiver = new HbmFluidReceiver() {
            public List<HbmFluidTank> getAllTanks() { return List.of(); }
            public long getDemand(FluidType type, int pressure) { return 100; }
            public int[] getReceivingPressureRange(FluidType type) { return new int[] {0, 1}; }
            public long transferFluid(FluidType type, int pressure, long amount) {
                calls.add("receive:" + pressure);
                return 0;
            }
        };
        net.addProvider(provider);
        net.addReceiver(receiver);
        equal(200, net.update(), "both pressure layers transfer");
        check(calls.equals(List.of("receive:0", "receive:1", "debit:0", "debit:1")),
                "FluidNetMK2 completes pressure transfers before provider debit: " + calls);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkFluidLibrary")
    public static void standardTankHotPathMatchesPreviewAndDetailedReports(GameTestHelper helper) {
        long[] amounts = {0, 1, 7, 999, 10000, 1000000000L, Long.MAX_VALUE};
        int cases = 0;
        for (int count = 1; count <= 5; count++) for (int pressure = 0; pressure <= 5; pressure++) {
            for (long amount : amounts) {
                List<HbmFluidTank> actual = tankMatrix(count, pressure);
                List<HbmFluidTank> reported = tankMatrix(count, pressure);
                equal(HbmFluidTankSet.inspectReceivingTanks(reported, HbmFluids.WATER, pressure).demandMb(),
                        HbmFluidTankSet.demand(actual, HbmFluids.WATER, pressure), "fast demand matches detailed query");
                equal(HbmFluidTankSet.inspectSendingTanks(reported, HbmFluids.WATER, pressure).availableMb(),
                        HbmFluidTankSet.available(actual, HbmFluids.WATER, pressure), "fast availability matches detailed query");
                var before = actual.stream().map(HbmFluidTank::snapshot).toList();
                var preview = HbmFluidTankSet.previewReceive(actual, HbmFluids.WATER, pressure, amount);
                check(before.equals(actual.stream().map(HbmFluidTank::snapshot).toList()), "receive preview is read-only");
                var report = HbmFluidTankSet.receive(reported, HbmFluids.WATER, pressure, amount, false);
                equal(preview.remainderMb(), report.remainderMb(), "preview remainder matches real transfer");
                equal(report.remainderMb(), HbmFluidTankSet.receive(actual, HbmFluids.WATER, pressure, amount),
                        "two-pass receive remainder");
                check(actual.stream().map(HbmFluidTank::snapshot).toList().equals(
                        reported.stream().map(HbmFluidTank::snapshot).toList()), "all receive tank states match report");
                before = actual.stream().map(HbmFluidTank::snapshot).toList();
                var removalPreview = HbmFluidTankSet.previewUseUp(actual, HbmFluids.WATER, pressure, amount);
                check(before.equals(actual.stream().map(HbmFluidTank::snapshot).toList()), "use-up preview is read-only");
                var removal = HbmFluidTankSet.useUp(reported, HbmFluids.WATER, pressure, amount, false);
                equal(removalPreview.remainderMb(), removal.remainderMb(), "removal preview remainder");
                HbmFluidTankSet.useUp(actual, HbmFluids.WATER, pressure, amount);
                check(actual.stream().map(HbmFluidTank::snapshot).toList().equals(
                        reported.stream().map(HbmFluidTank::snapshot).toList()), "all removal tank states match report");
                cases++;
            }
        }
        equal(210, cases, "types, all six pressure levels, multi-tank remainder and long boundary matrix");
        helper.succeed();
    }

    private static List<HbmFluidTank> tankMatrix(int count, int pressure) {
        var tanks = new ArrayList<HbmFluidTank>();
        for (int i = 0; i < count; i++) {
            var tank = new HbmFluidTank(HbmFluids.WATER, 500 + i * 137).withPressure(pressure);
            tank.setFill(i * 73);
            tanks.add(tank);
        }
        var wrongType = new HbmFluidTank(HbmFluids.STEAM, 1000).withPressure(pressure);
        wrongType.setFill(500);
        tanks.add(wrongType);
        var wrongPressure = new HbmFluidTank(HbmFluids.WATER, 1000).withPressure((pressure + 1) % 6);
        wrongPressure.setFill(500);
        tanks.add(wrongPressure);
        return tanks;
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkFluidLibrary")
    public static void fluidLibraryKeepsLegacyPriorityRateAndRoundingRules(GameTestHelper helper) {
        var source = new Tanks(new HbmFluidTank(HbmFluids.WATER, 1000));
        source.tanks.get(0).setFill(600);
        var calls = new long[3];
        var net = new HbmFluidNet(HbmFluids.WATER);
        net.addProvider(source);
        for (int i = 0; i < 3; i++) {
            final int index = i;
            net.addReceiver(new HbmFluidReceiver() {
                public List<HbmFluidTank> getAllTanks() { return List.of(); }
                public long getDemand(FluidType type, int pressure) { return 200; }
                public com.hbm.ntm.energy.HbmEnergyReceiver.ConnectionPriority getFluidPriority() {
                    return com.hbm.ntm.energy.HbmEnergyReceiver.ConnectionPriority.values()[index + 2];
                }
                public long transferFluid(FluidType type, int pressure, long amount) { calls[index] += amount; return 0; }
            });
        }
        // Preserve the source's cumulative received deduction, including its
        // low-priority starvation: 600 -> 400 -> 0 after the first two tiers.
        equal(400, net.update(), "legacy priority budget uses cumulative received");
        equal(0, calls[0], "normal priority does not receive the leftover under the legacy rule");
        equal(200, calls[1], "high priority receives its demand");
        equal(200, calls[2], "highest priority receives its demand");
        equal(200, source.tanks.get(0).getFill(), "provider debited exactly the accepted sum");
        var rounded = new HbmFluidNet(HbmFluids.WATER);
        var first = new Tanks(new HbmFluidTank(HbmFluids.WATER, 3));
        var second = new Tanks(new HbmFluidTank(HbmFluids.WATER, 3));
        first.tanks.get(0).setFill(3); second.tanks.get(0).setFill(3);
        var sink = new Tanks(new HbmFluidTank(HbmFluids.WATER, 5));
        rounded.addProvider(first); rounded.addProvider(second); rounded.addReceiver(sink);
        equal(5, rounded.update(), "odd provider debit needs leftover settlement");
        equal(1, first.tanks.get(0).getFill() + second.tanks.get(0).getFill(), "rounding settlement conserves fluid");
        equal(0, rounded.createDebugSnapshot().lastUnaccountedByPressure()[0], "rounding fully accounted");
        var limited = new HbmFluidNet(HbmFluids.WATER);
        var speedSource = new HbmFluidProvider() {
            public List<HbmFluidTank> getAllTanks() { return List.of(); }
            public long getFluidAvailable(FluidType type, int pressure) { return 10000; }
            public long getProviderSpeed(FluidType type, int pressure) { return 137; }
            public void useUpFluid(FluidType type, int pressure, long amount) { equal(91, amount, "only accepted fluid debited"); }
        };
        var speedSink = new HbmFluidReceiver() {
            public List<HbmFluidTank> getAllTanks() { return List.of(); }
            public long getDemand(FluidType type, int pressure) { return 10000; }
            public long getReceiverSpeed(FluidType type, int pressure) { return 91; }
            public long transferFluid(FluidType type, int pressure, long amount) { equal(91, amount, "receiver cap respected"); return 0; }
        };
        limited.addProvider(speedSource); limited.addReceiver(speedSink);
        equal(91, limited.update(), "minimum of source and receiver speed caps");
        equal(91, HbmFluidUtil.tryProvideToReceiverReport(HbmFluids.WATER, 0, speedSource, speedSink).acceptedMb(),
                "direct standard sender obeys the same receiver speed cap");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkFluid")
    public static void boilerProducesAndExportsEveryLegacySteamGrade(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HbmFluidNodespace.unloadLevel(level);
        try {
            FluidType[] fluids = {HbmFluids.STEAM, HbmFluids.HOTSTEAM, HbmFluids.SUPERHOTSTEAM, HbmFluids.ULTRAHOTSTEAM};
            int[] thresholds = {100, 300, 450, 600};
            int[] expected = {100000, 10000, 1000, 100};
            for (int i = 0; i < fluids.length; i++) {
                BlockPos pos = helper.absolutePos(new BlockPos(i * 3, 5, 0));
                var boiler = placeColumn(level, pos, ModBlocks.RBMK_BOILER);
                var tag = boiler.saveWithoutMetadata();
                tag.putDouble(RBMKColumnBlockEntity.TAG_HEAT, thresholds[i] + 100);
                boiler.load(tag);
                boiler.boilerSteamTank().setTankType(fluids[i]);
                equal(10000, boiler.getDemand(HbmFluids.WATER, 0), "unfilled boiler demand");
                equal(123, boiler.transferFluid(HbmFluids.WATER, 1, 123), "wrong pressure rejected");
                equal(123, boiler.transferFluid(HbmFluids.COOLANT, 0, 123), "wrong input type rejected");
                equal(0, boiler.transferFluid(HbmFluids.WATER, 0, 10000), "full feed tank accepted in one call");
                BlockPos output = pos.above(RBMKStructureDimensions.neutronScanSegments());
                pipe(level, output, fluids[i]);
                var sink = new Tanks(new HbmFluidTank(fluids[i], 1000000));
                HbmFluidUtil.subscribeReceiverToNetwork(level, output, Direction.DOWN, fluids[i], sink);
                RBMKColumnBlockEntity.serverTick(level, pos, boiler.getBlockState(), boiler);
                var net = HbmFluidNodespace.getNode(level, output, fluids[i]).getFluidNet();
                equal(expected[i], net.update(), "source-backed production and export for " + fluids[i].getName());
                equal(9000, boiler.boilerFeedTank().getFill(), "all four grades consume 1000 mB water for 100C");
                equal(expected[i], sink.tanks.get(0).getFill(), "steam receiver obtains exact produced amount");
                equal(0, boiler.boilerSteamTank().getFill(), "produced steam fully exported");
                check(Math.abs(boiler.heat() - (thresholds[i] - 2.5)) < 1.0E-8,
                        "boiler production then passive cooling follows legacy heat accounting");
            }
        } finally {
            HbmFluidNodespace.unloadLevel(level);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkFluid")
    public static void reasimInletAndOutletConserveFullBuffersThroughRealPipes(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        HbmFluidNodespace.unloadLevel(level);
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
            var north = placeColumn(level, pos.north(), ModBlocks.RBMK_BLANK);
            var south = placeColumn(level, pos.south(), ModBlocks.RBMK_BLANK);
            level.setBlock(pos, ModBlocks.RBMK_STEAM_INLET.get().defaultBlockState(), Block.UPDATE_ALL);
            var inlet = (com.hbm.ntm.blockentity.RBMKSteamInletBlockEntity) level.getBlockEntity(pos);
            pipe(level, pos.east(), HbmFluids.WATER);
            var source = new Tanks(new HbmFluidTank(HbmFluids.WATER, 32000));
            source.tanks.get(0).setFill(32000);
            com.hbm.ntm.blockentity.RBMKSteamInletBlockEntity.serverTick(level, pos, inlet.getBlockState(), inlet);
            HbmFluidUtil.subscribeProviderToNetwork(level, pos.east(), Direction.WEST, HbmFluids.WATER, source);
            equal(32000, HbmFluidNodespace.getNode(level, pos.east(), HbmFluids.WATER).getFluidNet().update(),
                    "inlet receives its full 32000-mB buffer through a real pipe");
            com.hbm.ntm.blockentity.RBMKSteamInletBlockEntity.serverTick(level, pos, inlet.getBlockState(), inlet);
            equal(16000, north.reasimWater(), "north column receives water first");
            equal(16000, south.reasimWater(), "south column receives remaining water");
            equal(0, inlet.waterTank().getFill(), "inlet debit matches column credits");
            for (var column : List.of(north, south)) {
                var tag = column.saveWithoutMetadata();
                tag.putInt(RBMKColumnBlockEntity.TAG_REASIM_STEAM, 16000);
                column.load(tag);
            }
            level.setBlock(pos, ModBlocks.RBMK_STEAM_OUTLET.get().defaultBlockState(), Block.UPDATE_ALL);
            var outlet = (com.hbm.ntm.blockentity.RBMKSteamOutletBlockEntity) level.getBlockEntity(pos);
            pipe(level, pos.east(), HbmFluids.SUPERHOTSTEAM);
            var sink = new Tanks(new HbmFluidTank(HbmFluids.SUPERHOTSTEAM, 32000));
            HbmFluidUtil.subscribeReceiverToNetwork(level, pos.east(), Direction.WEST, HbmFluids.SUPERHOTSTEAM, sink);
            com.hbm.ntm.blockentity.RBMKSteamOutletBlockEntity.serverTick(level, pos, outlet.getBlockState(), outlet);
            equal(32000, HbmFluidNodespace.getNode(level, pos.east(), HbmFluids.SUPERHOTSTEAM).getFluidNet().update(),
                    "outlet exports full buffer through real pipe");
            equal(0, north.reasimSteam() + south.reasimSteam(), "both columns debited");
            equal(32000, sink.tanks.get(0).getFill(), "all steam accounted in sink");
            equal(0, outlet.steamTank().getFill(), "outlet emptied");
            level.getGameRules().getRule(key).set(false, level.getServer());
            var tag = north.saveWithoutMetadata();
            tag.putInt(RBMKColumnBlockEntity.TAG_REASIM_STEAM, 16000);
            north.load(tag);
            com.hbm.ntm.blockentity.RBMKSteamOutletBlockEntity.serverTick(level, pos, outlet.getBlockState(), outlet);
            equal(16000, north.reasimSteam(), "disabled ReaSim must not drain column buffer");
        } finally {
            level.getGameRules().getRule(key).set(original, level.getServer());
            HbmFluidNodespace.unloadLevel(level);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkFluid")
    public static void loaderExportsThroughAllSixPortsAtBothHeights(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HbmFluidNodespace.unloadLevel(level);
        try {
            for (int loaderDepth = 1; loaderDepth <= 2; loaderDepth++) {
                BlockPos pos = helper.absolutePos(new BlockPos((loaderDepth - 1) * 8, 6, 0));
                var boiler = placeColumn(level, pos, ModBlocks.RBMK_BOILER);
                BlockPos loader = pos.below(loaderDepth);
                level.setBlock(loader, ModBlocks.RBMK_LOADER.get().defaultBlockState(), Block.UPDATE_ALL);
                List<BlockPos> endpoints = List.of(pos.above(RBMKStructureDimensions.neutronScanSegments()),
                        loader.east(), loader.west(), loader.south(), loader.north(), loader.below());
                List<Direction> sides = List.of(Direction.DOWN, Direction.WEST, Direction.EAST,
                        Direction.NORTH, Direction.SOUTH, Direction.UP);
                var sinks = new ArrayList<Tanks>();
                for (int i = 0; i < endpoints.size(); i++) {
                    pipe(level, endpoints.get(i), HbmFluids.STEAM);
                    var sink = new Tanks(new HbmFluidTank(HbmFluids.STEAM, 10000));
                    sinks.add(sink);
                    HbmFluidUtil.subscribeReceiverToNetwork(level, endpoints.get(i), sides.get(i), HbmFluids.STEAM, sink);
                }
                boiler.boilerSteamTank().setFill(60000);
                RBMKColumnBlockEntity.serverTick(level, pos, boiler.getBlockState(), boiler);
                for (int i = 0; i < endpoints.size(); i++) {
                    var net = HbmFluidNodespace.getNode(level, endpoints.get(i), HbmFluids.STEAM).getFluidNet();
                    equal(10000, net.update(), "loader at -" + loaderDepth + " transfers through port " + i);
                    equal(10000, sinks.get(i).tanks.get(0).getFill(), "endpoint sink credited");
                }
                equal(0, boiler.boilerSteamTank().getFill(), "all six ports conserve shared steam inventory");
                check(boiler.getFluidNode() == null, "loader does not introduce a core pipe node");
            }
        } finally {
            HbmFluidNodespace.unloadLevel(level);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkFluid")
    public static void boilerDirectOutputRespectsLegacyReceiverSpeed(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HbmFluidNodespace.unloadLevel(level);
        try {
            BlockPos pos = helper.absolutePos(new BlockPos(0, 5, 0));
            var boiler = placeColumn(level, pos, ModBlocks.RBMK_BOILER);
            BlockPos target = pos.above(RBMKStructureDimensions.neutronScanSegments());
            level.setBlock(target, ModBlocks.BARREL_STEEL.get().defaultBlockState(), Block.UPDATE_ALL);
            var barrel = (com.hbm.ntm.blockentity.FluidBarrelBlockEntity) level.getBlockEntity(target);
            barrel.setMode(com.hbm.ntm.blockentity.FluidTankBlockEntity.MODE_INPUT);
            barrel.setIdentifiedType(HbmFluids.STEAM);
            equal(1000000000L, barrel.getReceiverSpeed(HbmFluids.STEAM, 0),
                    "ordinary barrel keeps unrestricted standard MK2 intake");
            long expected = Math.min(10000, Math.min(barrel.getReceiverSpeed(HbmFluids.STEAM, 0),
                    barrel.getDemand(HbmFluids.STEAM, 0)));
            boiler.boilerSteamTank().setFill(10000);
            RBMKColumnBlockEntity.serverTick(level, pos, boiler.getBlockState(), boiler);
            equal(expected, barrel.getTank().getFill(), "adjacent receiver obeys its own legacy intake cap");
            equal(10000 - expected, boiler.boilerSteamTank().getFill(), "only accepted steam debited");
            check(boiler.getFluidNode() == null, "direct output does not need a pipe or core node");
        } finally {
            HbmFluidNodespace.unloadLevel(level);
        }
        helper.succeed();
    }

    static RBMKColumnBlockEntity placeColumn(ServerLevel level, BlockPos pos, RegistryObject<Block> registry) {
        var block = (RBMKColumnBlock) registry.get();
        for (int y = 0; y <= RBMKStructureDimensions.columnHeightAboveCore(); y++)
            level.setBlock(pos.above(y), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
        block.setPlacedBy(level, pos, block.defaultBlockState(), null, ItemStack.EMPTY);
        var column = (RBMKColumnBlockEntity) level.getBlockEntity(pos);
        check(column != null && column.hasOperationalLayout(), "real placed RBMK column must have complete layout");
        return column;
    }

    private static FluidPipeBlockEntity pipe(ServerLevel level, BlockPos pos, FluidType type) {
        level.getChunkAt(pos);
        level.setBlock(pos, ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState(), Block.UPDATE_ALL);
        var pipe = (FluidPipeBlockEntity) level.getBlockEntity(pos);
        pipe.setFluidType(type);
        HbmFluidNodespace.rebuildChanged(level);
        return pipe;
    }

    private static final class Tanks implements HbmStandardFluidReceiver, HbmStandardFluidSender {
        private final List<HbmFluidTank> tanks;
        private Tanks(HbmFluidTank... tanks) { this.tanks = List.of(tanks); }
        public List<HbmFluidTank> getReceivingTanks() { return tanks; }
        public List<HbmFluidTank> getSendingTanks() { return tanks; }
        public List<HbmFluidTank> getAllTanks() { return tanks; }
    }

    private static void equal(long expected, long actual, String message) {
        if (expected != actual) throw new AssertionError(message + ": expected " + expected + ", got " + actual);
    }
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
