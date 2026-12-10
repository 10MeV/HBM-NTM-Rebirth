package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.redstoneoverradio.RORInfo;
import com.hbm.ntm.api.redstoneoverradio.RTTYControllerState;
import com.hbm.ntm.api.redstoneoverradio.RTTYSystem;
import com.hbm.ntm.block.RBMKConsoleBlock;
import com.hbm.ntm.block.RBMKCraneConsoleBlock;
import com.hbm.ntm.block.LegacyXrMultiblockBlock;
import com.hbm.ntm.blockentity.RBMKConsoleBlockEntity;
import com.hbm.ntm.blockentity.RBMKCraneConsoleBlockEntity;
import com.hbm.ntm.blockentity.RBMKPanelBlockEntity;
import com.hbm.ntm.multiblock.LegacyMultiblockLayout;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.neutron.RBMKStructureDimensions;
import com.hbm.ntm.neutron.RBMKCranePlanner;
import com.hbm.ntm.player.HbmPlayerProperties;
import com.hbm.ntm.network.HbmKeybind;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.neutron.RBMKConsolePlanner;
import com.hbm.ntm.neutron.RBMKWorldRenderPlanner;
import com.hbm.ntm.registry.ModBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Source-contract checks for the 1.7.10 RBMK console world overlay plan. */
@PrefixGameTestTemplate(false)
public final class RBMKConsoleGameTests {
    private RBMKConsoleGameTests() {
    }

    public static void register(RegisterGameTestsEvent event) {
        event.register(RBMKConsoleGameTests.class);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkConsole")
    public static void consoleUiCommandsKeepManualRodFiltersRotationSixScreensAndSnapshots(GameTestHelper helper) {
        var level = helper.getLevel();
        var core = helper.absolutePos(new BlockPos(1920, 180, 1920));
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            level.getChunkAt(core.offset(x * 16, 0, z * 16));
        }
        var block = (RBMKConsoleBlock) ModBlocks.RBMK_CONSOLE.get();
        var state = block.defaultBlockState();
        level.setBlock(core, state, Block.UPDATE_ALL);
        var console = (RBMKConsoleBlockEntity) level.getBlockEntity(core);
        var origin = core.east(12);
        var manual = RBMKFluidGameTests.placeColumn(level, origin, ModBlocks.RBMK_CONTROL);
        var other = RBMKFluidGameTests.placeColumn(level, origin.south(), ModBlocks.RBMK_CONTROL);
        var auto = RBMKFluidGameTests.placeColumn(level, origin.north(), ModBlocks.RBMK_CONTROL_AUTO);
        var boiler = RBMKFluidGameTests.placeColumn(level, origin.east(), ModBlocks.RBMK_BOILER);
        var player = FakePlayerFactory.getMinecraft(level);
        try {
            require(console.setTarget(origin), "UI command origin binds complete column");
            for (int rotation = 0; rotation < 4; rotation++) {
                List<BlockPos> positions = RBMKConsolePlanner.scanPositions(origin, 15, console.rotation());
                int centerIndex = positions.indexOf(origin);
                int otherIndex = positions.indexOf(other.getBlockPos());
                int autoIndex = positions.indexOf(auto.getBlockPos());
                int boilerIndex = positions.indexOf(boiler.getBlockPos());
                manual.setControlTarget(.75D);
                other.setControlTarget(.25D);
                auto.setControlTarget(.625D);
                var apply = new CompoundTag();
                apply.putDouble("level", .42D);
                apply.putInt("sel_0", otherIndex);
                console.handleClientControl(player, apply);
                requireClose(.75D, manual.controlState().targetLevel(), "unselected manual rod unchanged");
                requireClose(.42D, other.controlState().targetLevel(), "selected rod mapping follows rotation");
                for (int color = 0; color < 5; color++) {
                    var assign = new CompoundTag();
                    assign.putByte("assignColor", (byte) color);
                    assign.putIntArray("cols", new int[] {otherIndex, autoIndex});
                    console.handleClientControl(player, assign);
                    require(other.color().ordinal() == color, "all five manual color groups apply");
                }
                var compressor = new CompoundTag();
                compressor.putBoolean("compressor", true);
                compressor.putIntArray("cols", new int[] {boilerIndex, centerIndex});
                var oldSteamType = boiler.boilerSteamTank().getTankType();
                console.handleClientControl(player, compressor);
                require(boiler.boilerSteamTank().getTankType() != oldSteamType,
                        "selected actual boiler cycles its steam compressor grade");
                for (int slot = 0; slot < 6; slot++) {
                    var bind = new CompoundTag();
                    bind.putByte("id", (byte) slot);
                    bind.putBoolean("s" + centerIndex, true);
                    bind.putBoolean("s" + otherIndex, true);
                    console.handleClientControl(player, bind);
                    require(console.screens()[slot].columns().length == 2, "each screen binds exactly selected cells");
                    for (var type : RBMKConsolePlanner.ScreenType.values()) {
                        var toggle = new CompoundTag();
                        toggle.putByte("toggle", (byte) slot);
                        console.handleClientControl(player, toggle);
                    }
                    require(console.screens()[slot].type() == RBMKConsolePlanner.ScreenType.NONE,
                            "each screen wraps all source types");
                }
                // AZ-5 sends every visible manual rod, independently of the current selection.
                var az5 = new CompoundTag();
                az5.putDouble("level", 0);
                az5.putInt("sel_" + centerIndex, centerIndex);
                az5.putInt("sel_" + otherIndex, otherIndex);
                az5.putInt("sel_auto", autoIndex);
                console.handleClientControl(player, az5);
                requireClose(0, manual.controlState().targetLevel(), "AZ-5 inserts first manual rod");
                requireClose(0, other.controlState().targetLevel(), "AZ-5 inserts other manual rod");
                requireClose(.625D, auto.controlState().targetLevel(), "AZ-5 cannot operate automatic rods");
                var saved = console.saveWithoutMetadata();
                var fresh = new RBMKConsoleBlockEntity(core, state);
                fresh.load(saved);
                require(fresh.rotation() == console.rotation() && fresh.target().equals(origin), "NBT retains grid origin and rotation");
                for (int i = 0; i < 6; i++) {
                    require(java.util.Arrays.equals(console.screens()[i].columns(), fresh.screens()[i].columns()),
                            "NBT retains six independent screen selections");
                }
                var snapshot = new RBMKConsoleBlockEntity(core, state);
                snapshot.handleClientSyncTag(console.getClientSyncTag());
                require(snapshot.rotation() == rotation && snapshot.target().equals(origin), "initial client snapshot keeps rotated binding");
                var packet = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
                try {
                    console.serializeLegacyBufPacket(packet);
                    snapshot.deserializeLegacyBufPacket(packet);
                    require(packet.readableBytes() == 0, "source console binary reads exact payload");
                } finally { packet.release(); }
                console.rotateConsole();
            }
            var oldPlayerPos = player.position();
            try {
                player.setPos(core.getX() + .5D, core.getY() + .5D, core.getZ() + .5D);
                require(console.canReceiveClientControl(player, new CompoundTag()), "nearby complete console accepts control");
                player.setPos(core.getX() + 21, core.getY(), core.getZ());
                require(!console.canReceiveClientControl(player, new CompoundTag()), "source 20-block permission rejects remote control");
            } finally { player.setPos(oldPlayerPos.x, oldPlayerPos.y, oldPlayerPos.z); }
            var excessive = new CompoundTag();
            excessive.putDouble("level", .5D);
            for (int i = 0; i < 500; i++) excessive.putInt("sel_" + i, 112);
            excessive.putInt("sel_negative", -1);
            excessive.putInt("sel_oob", Integer.MAX_VALUE);
            console.handleClientControl(player, excessive);
            requireClose(.5D, manual.controlState().targetLevel(), "bounded indexed payload cannot crash control receiver");
        } finally {
            for (var column : List.of(manual, other, auto, boiler)) level.removeBlock(column.getBlockPos(), false);
            level.removeBlock(core, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkConsole")
    public static void consoleOverlayKeepsLegacyGridDotsAndScreenLayout(GameTestHelper helper) {
        List<RBMKWorldRenderPlanner.ConsoleColumnPlan> columns = RBMKWorldRenderPlanner.consoleColumnPlans(List.of(
                new RBMKWorldRenderPlanner.ConsoleColumnInput(RBMKConsolePlanner.ColumnType.FUEL, -1, 0,
                        100.0D, 200.0D, 0.5D, 0.0D),
                new RBMKWorldRenderPlanner.ConsoleColumnInput(RBMKConsolePlanner.ColumnType.CONTROL_AUTO, 2, 1,
                        0.0D, 1.0D, 0.0D, 0.75D)));
        require(columns.size() == 2, "console must plan one overlay cell per non-null legacy column");
        RBMKWorldRenderPlanner.ConsoleColumnPlan first = columns.get(0);
        requireClose(-0.3725D, first.x(), "first console column X");
        requireClose(3.625D, first.y(), "first console column Y");
        requireClose(0.875D, first.z(), "first console column Z");
        require(first.dot().present() && first.dot().rgb() == 0x00FF00,
                "fuel columns must retain the legacy green enrichment dot");
        RBMKWorldRenderPlanner.ConsoleColumnPlan second = columns.get(1);
        require(second.baseColor() == 0xFFFF00, "indicator must override manual color with legacy yellow");
        require(second.dot().present() && second.dot().rgb() == 0xFF00FF,
                "automatic control columns must retain the legacy magenta level dot");

        List<RBMKWorldRenderPlanner.ConsoleScreenTextPlan> screens = RBMKWorldRenderPlanner.consoleScreenPlans(
                List.of("rbmk.screen.temp=12.3°C", "literal=with=equals", ""), List.of(40, 40, 0));
        require(screens.size() == RBMKConsolePlanner.CONSOLE_SCREEN_COUNT,
                "console must retain all six source screen slots");
        RBMKWorldRenderPlanner.ConsoleScreenTextPlan firstScreen = screens.get(0);
        require("rbmk.screen.temp".equals(firstScreen.translationKey())
                        && "12.3°C".equals(firstScreen.translationFallback()),
                "two-part key=value display must retain source translation arguments");
        RBMKWorldRenderPlanner.ConsoleScreenTextPlan secondScreen = screens.get(1);
        require(secondScreen.translationKey().isEmpty() && "literal=with=equals".equals(secondScreen.text()),
                "multiple equals signs must remain literal as in RenderRBMKConsole");
        requireClose(3.5D, firstScreen.y(), "first screen Y");
        requireClose(1.75D, firstScreen.z(), "first screen Z");
        requireClose(3.5D, secondScreen.y(), "second screen Y");
        requireClose(-1.75D, secondScreen.z(), "odd screen legacy Z offset");
        requireClose(2.75D, screens.get(2).y(), "next screen-pair legacy Y offset");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkConsole")
    public static void consoleLayoutUsesTheLegacyCoreOriginForBothXrBoxes(GameTestHelper helper) {
        RBMKConsoleBlock block = (RBMKConsoleBlock) ModBlocks.RBMK_CONSOLE.get();
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            LegacyMultiblockLayout layout = block.getMultiblockLayout(
                    block.defaultBlockState().setValue(RBMKConsoleBlock.FACING, facing),
                    helper.getLevel(), BlockPos.ZERO);

            require(layout.offsets().size() == 25,
                    "RBMK console must retain the source 5x2 footprint and four-block-high rear row for " + facing);
            require(layout.checkOffsets().size() == 25,
                    "RBMK console preflight and filled layout must use the same source footprint for " + facing);

            Direction lateral = facing.getClockWise();
            for (int side = -2; side <= 2; side++) {
                for (int y = 0; y <= 3; y++) {
                    require(layout.containsOffset(consoleOffset(facing, lateral, 0, side, y)),
                            "missing source rear-row cell for " + facing + " side=" + side + " y=" + y);
                }
                BlockPos frontCell = consoleOffset(facing, lateral, 1, side, 0);
                require(layout.containsOffset(frontCell),
                        "missing source front-row cell for " + facing + " side=" + side);
                require(!layout.proxyMode(frontCell).isProxy(),
                        "ordinary RBMK console front-row dummies must not become legacy proxy ports");
                require(!layout.isLegacyExtraOffset(frontCell),
                        "the second fillSpace box is not a legacy makeExtra region");
                require(!layout.containsOffset(consoleOffset(facing, lateral, 2, side, 0)),
                        "RBMK console must not gain a spurious third footprint row for " + facing);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkConsole")
    public static void bothConsolesPlaceBindAndForwardEveryDummyInAllDirections(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(
                java.util.UUID.randomUUID(), "console_place"));
        int index = 0;
        for (var registry : List.of(ModBlocks.RBMK_CONSOLE, ModBlocks.RBMK_CRANE_CONSOLE)) {
            var block = (LegacyXrMultiblockBlock) registry.get();
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                BlockPos click = helper.absolutePos(new BlockPos(640 + index++ * 32, 180, 640));
                BlockPos core = click.relative(facing.getOpposite());
                for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
                    level.getChunkAt(core.offset(x * 16, 0, z * 16));
                }
                for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) for (int y = 0; y <= 4; y++) {
                    level.setBlock(core.offset(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),
                            Block.UPDATE_ALL);
                }
                player.moveTo(click.getX() + 8, click.getY(), click.getZ() + 8,
                        facing.getOpposite().toYRot(), 0);
                ItemStack stack = new ItemStack(block);
                player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                var hit = new BlockHitResult(Vec3.atCenterOf(click), Direction.UP, click, false);
                var context = new BlockPlaceContext(level, player, InteractionHand.MAIN_HAND, stack, hit);
                require(((BlockItem) stack.getItem()).place(context).consumesAction(),
                        "normal item placement must succeed for " + registry.getId() + " " + facing);
                var state = level.getBlockState(core);
                var layout = block.getMultiblockLayout(state, level, core);
                boolean crane = block instanceof RBMKCraneConsoleBlock;
                BlockPos columnPos = core.east(10);
                try {
                    require(state.is(block) && state.getValue(LegacyXrMultiblockBlock.FACING) == facing,
                            "item placement must retain facing and source core offset");
                    require(stack.isEmpty(), "normal placement consumes exactly one console");
                    require(layout.offsets().size() == (crane ? 9 : 25), "source filled footprint size");
                    require(layout.checkOffsets().size() == layout.offsets().size(), "preflight equals actual footprint");
                    require(MultiblockHelper.isOperationalCoreLayoutComplete(level, core), "placed structure is operational");
                    var host = level.getBlockEntity(core);
                    for (BlockPos offset : layout.offsets()) {
                        require(!layout.proxyMode(offset).isProxy() && !layout.isLegacyExtraOffset(offset),
                                "source console cells are ordinary dummies");
                        require(MultiblockHelper.resolveOperationalCoreBlockEntity(level, core.offset(offset)) == host,
                                "every actual placed cell forwards to the same operational core");
                        var cell = core.offset(offset);
                        require(((com.hbm.ntm.api.block.Toolable) level.getBlockState(cell).getBlock())
                                .onToolUse(level, player, cell, Direction.UP, Vec3.atCenterOf(cell),
                                        com.hbm.ntm.api.block.Toolable.ToolType.SCREWDRIVER),
                                "source screwdriver interaction forwards from every console cell");
                    }
                    var column = RBMKFluidGameTests.placeColumn(level, columnPos,
                            crane ? ModBlocks.RBMK_ROD : ModBlocks.RBMK_CONTROL);
                    BlockPos top = columnPos.above(RBMKStructureDimensions.columnHeightAboveCore());
                    ItemStack linker = new ItemStack(ModItems.RBMK_TOOL.get());
                    player.setItemInHand(InteractionHand.MAIN_HAND, linker);
                    player.setShiftKeyDown(true);
                    try {
                        var selectHit = new BlockHitResult(Vec3.atCenterOf(top), Direction.UP, top, false);
                        require(player.gameMode.useItemOn(player, level, linker, InteractionHand.MAIN_HAND, selectHit)
                                .consumesAction(), "source sneak-right-click selects column through actual item dispatcher");
                        BlockPos front = core.relative(facing);
                        var linkHit = new BlockHitResult(Vec3.atCenterOf(front), Direction.UP, front, false);
                        require(player.gameMode.useItemOn(player, level, linker, InteractionHand.MAIN_HAND, linkHit)
                                .consumesAction(), "source sneak-right-click binds console front dummy through dispatcher");
                    } finally { player.setShiftKeyDown(false); }
                    if (host instanceof RBMKConsoleBlockEntity console) {
                        require(console.target().equals(columnPos), "binding top dummy normalizes core");
                        CompoundTag control = new CompoundTag();
                        control.putDouble("level", .375D);
                        control.putInt("sel_0", 112);
                        console.handleClientControl(player, control);
                        requireClose(.375D, column.controlState().targetLevel(), "selected center controls actual rod");
                        var fresh = new RBMKConsoleBlockEntity(core, state);
                        fresh.load(console.saveWithoutMetadata());
                        require(fresh.target().equals(columnPos), "save preserves target");
                        level.removeBlock(columnPos, false);
                        console.rotateConsole();
                        require(console.target().equals(columnPos), "missing center must preserve saved scan origin");
                        var neighbor = RBMKFluidGameTests.placeColumn(level, columnPos.north(), ModBlocks.RBMK_CONTROL);
                        try {
                            console.rotateConsole();
                            require(java.util.Arrays.stream(console.columns()).anyMatch(java.util.Objects::nonNull),
                                    "source scan still displays remaining columns when the center is absent");
                        } finally { level.removeBlock(neighbor.getBlockPos(), false); }
                    } else if (host instanceof RBMKCraneConsoleBlockEntity console) {
                        require(console.craneCenter().equals(top.above()), "crane aligns over bound top");
                        require(console.cranePlannerState().setUpCrane(), "bound crane is active");
                        console.cycleCraneRotation();
                        var fresh = new RBMKCraneConsoleBlockEntity(core, state);
                        fresh.load(console.saveWithoutMetadata());
                        require(fresh.craneCenter().equals(console.craneCenter()), "save preserves crane origin");
                    }
                } finally {
                    level.removeBlock(core, false);
                    level.removeBlock(columnPos, false);
                }
                for (BlockPos offset : layout.offsets()) {
                    require(level.getBlockState(core.offset(offset)).isAir(), "teardown removes every console cell");
                }
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkConsole")
    public static void craneControlsAnimateLocallyAndMoveLoadSaveAndUnloadOnServer(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos core = helper.absolutePos(new BlockPos(1024, 180, 768));
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            level.getChunkAt(core.offset(x * 16, 0, z * 16));
        }
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) for (int y = 0; y <= 2; y++) {
            level.setBlock(core.offset(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),
                    Block.UPDATE_ALL);
        }
        var block = (RBMKCraneConsoleBlock) ModBlocks.RBMK_CRANE_CONSOLE.get();
        var state = block.defaultBlockState().setValue(RBMKCraneConsoleBlock.FACING, Direction.EAST);
        level.setBlock(core, state, Block.UPDATE_ALL);
        var console = (RBMKCraneConsoleBlockEntity) level.getBlockEntity(core);
        BlockPos columnPos = core.east(10);
        var column = RBMKFluidGameTests.placeColumn(level, columnPos, ModBlocks.RBMK_ROD);
        var player = FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(
                java.util.UUID.randomUUID(), "crane_operator"));
        player.moveTo(core.getX() + 1.5D, core.getY(), core.getZ() + .5D, 0, 0);
        level.addNewPlayer(player);
        try {
            require(console.setTarget(columnPos), "crane setup succeeds");
            HbmPlayerProperties.setKeyPressed(player, HbmKeybind.CRANE_UP, true);
            RBMKCraneConsoleBlockEntity.clientTick(level, core, state, console);
            requireClose(30, console.consoleRenderState().tiltFront(), "client computes source joystick tilt");
            HbmPlayerProperties.setKeyPressed(player, HbmKeybind.CRANE_DOWN, true);
            RBMKCraneConsoleBlockEntity.clientTick(level, core, state, console);
            requireClose(0, console.consoleRenderState().tiltFront(), "opposed keys cancel tilt");
            HbmPlayerProperties.setKeyPressed(player, HbmKeybind.CRANE_DOWN, false);
            RBMKCraneConsoleBlockEntity.serverTick(level, core, state, console);
            requireClose(RBMKCranePlanner.MOVE_SPEED, console.cranePlannerState().position().posFront(), "server advances crane");
            HbmPlayerProperties.setKeyPressed(player, HbmKeybind.CRANE_UP, false);
            // Return exactly to the bound column before starting the load cycle.
            HbmPlayerProperties.setKeyPressed(player, HbmKeybind.CRANE_DOWN, true);
            RBMKCraneConsoleBlockEntity.serverTick(level, core, state, console);
            HbmPlayerProperties.setKeyPressed(player, HbmKeybind.CRANE_DOWN, false);
            ItemStack rod = new ItemStack(ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get());
            ((com.hbm.ntm.item.RBMKFuelRodItem) rod.getItem()).getState(rod);
            rod.getOrCreateTag().putString("consoleAudit", "held-rod");
            require(column.craneLoad(rod.copy()), "actual fuel column accepts source rod");
            HbmPlayerProperties.setKeyPressed(player, HbmKeybind.CRANE_LOAD, true);
            RBMKCraneConsoleBlockEntity.serverTick(level, core, state, console);
            HbmPlayerProperties.setKeyPressed(player, HbmKeybind.CRANE_LOAD, false);
            for (int i = 0; i < 55; i++) RBMKCraneConsoleBlockEntity.serverTick(level, core, state, console);
            require(console.hasItemLoaded() && !column.canCraneUnload(), "completed crane cycle removes rod from column");
            var saved = console.saveWithoutMetadata();
            require("held-rod".equals(saved.getCompound(RBMKCranePlanner.HELD_ITEM_NBT_KEY)
                    .getCompound("tag").getString("consoleAudit")), "saved held rod preserves source NBT");
            console.load(saved);
            FriendlyByteBuf packet = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            try {
                console.serializeLegacyBufPacket(packet);
                var copy = new RBMKCraneConsoleBlockEntity(core, state);
                copy.deserializeLegacyBufPacket(packet);
                require(packet.readableBytes() == 0, "source binary packet is read exactly");
            } finally { packet.release(); }
            HbmPlayerProperties.setKeyPressed(player, HbmKeybind.CRANE_LOAD, true);
            RBMKCraneConsoleBlockEntity.serverTick(level, core, state, console);
            HbmPlayerProperties.setKeyPressed(player, HbmKeybind.CRANE_LOAD, false);
            for (int i = 0; i < 55; i++) RBMKCraneConsoleBlockEntity.serverTick(level, core, state, console);
            require(!console.hasItemLoaded() && column.canCraneUnload(), "reload then cycle returns held rod to column");
            require(ItemStack.isSameItemSameTags(rod, column.craneUnload()), "round trip preserves actual fuel stack NBT");
        } finally {
            for (HbmKeybind key : List.of(HbmKeybind.CRANE_UP, HbmKeybind.CRANE_DOWN, HbmKeybind.CRANE_LOAD)) {
                HbmPlayerProperties.setKeyPressed(player, key, false);
            }
            level.removePlayerImmediately(player, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            level.removeBlock(core, false);
            level.removeBlock(columnPos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkConsole")
    public static void terminalSupportsRorWriteSubmitAndPolling(GameTestHelper helper) {
        RBMKPanelBlockEntity terminal = new RBMKPanelBlockEntity(BlockPos.ZERO,
                ModBlocks.RBMK_TERMINAL.get().defaultBlockState());
        List<String> functions = List.of(terminal.getFunctionInfo());
        require(functions.contains(RORInfo.PREFIX_FUNCTION + "write!text"),
                "RBMK terminal must advertise the legacy RoR write function");
        require(functions.contains(RORInfo.PREFIX_FUNCTION + "submit!command"),
                "RBMK terminal must advertise the legacy RoR submit function");

        terminal.runRORFunction(RORInfo.PREFIX_FUNCTION + "set5", new String[] {"fixed", "line"});
        require("fixed line".equals(terminal.terminal().history()[4]),
                "FUN:set<line#> must write the selected terminal screen line");

        RTTYControllerState controller = new RTTYControllerState();
        controller.setChannel("rbmk-terminal-ror");
        controller.setPolling(true);
        RTTYSystem.broadcast(helper.getLevel(), controller.channel(), "write!controller:line");
        RTTYSystem.updateBroadcastQueue(helper.getLevel().getServer());
        RTTYSystem.RTTYChannel channel = RTTYSystem.listen(helper.getLevel(), controller.channel());
        require(controller.runFromChannel(terminal, channel, helper.getLevel().getGameTime()).ran(),
                "RoR controller must execute terminal write commands");
        require("controller line".equals(terminal.terminal().history()[0]),
                "controller write command must reach the terminal screen");
        require(controller.runFromChannel(terminal, channel, helper.getLevel().getGameTime()).ran(),
                "polling RoR controller must independently repeat the current terminal command");
        require("controller line".equals(terminal.terminal().history()[1]),
                "independent polling must execute the terminal command again");

        RTTYSystem.broadcast(helper.getLevel(), controller.channel(), "submit!chan:reactor-control");
        RTTYSystem.updateBroadcastQueue(helper.getLevel().getServer());
        require(controller.runFromChannel(terminal, RTTYSystem.listen(helper.getLevel(), controller.channel()),
                helper.getLevel().getGameTime()).ran(), "RoR controller must execute terminal submit commands");
        require("reactor-control".equals(terminal.terminal().channel()),
                "FUN:submit must evaluate the submitted legacy terminal command");
        RTTYSystem.clear(helper.getLevel());
        helper.succeed();
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void requireClose(double expected, double actual, String message) {
        if (Math.abs(expected - actual) > 1.0E-6D) {
            throw new AssertionError(message + ": expected " + expected + " but was " + actual);
        }
    }

    private static BlockPos consoleOffset(Direction facing, Direction lateral, int forward, int side, int y) {
        return new BlockPos(
                facing.getStepX() * forward + lateral.getStepX() * side,
                y,
                facing.getStepZ() * forward + lateral.getStepZ() * side);
    }
}
