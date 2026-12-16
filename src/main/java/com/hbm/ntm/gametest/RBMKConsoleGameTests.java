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
import com.hbm.ntm.neutron.RBMKControlRodPlanner;
import com.hbm.ntm.neutron.RBMKPanelRenderPlanner;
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
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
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

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "unloadedQueries")
    public static void finalDirectCallersSkipMissingChunksAndKeepLoadedSignalsAndDirections(GameTestHelper helper) {
        var level = helper.getLevel();
        var far = new BlockPos(11_000_008, 100, 11_000_008);
        require(!com.hbm.ntm.util.HbmRegistryUtil.isBlockLoaded(level, far), "final caller fixture starts unavailable");
        var torchState = ModBlocks.RADIO_TORCH_SENDER.get().defaultBlockState();
        var torch = new com.hbm.ntm.blockentity.RadioTorchSenderBlockEntity(far.above(), torchState);
        torch.setLevel(level);
        torch.radioState().setLastState(11);
        com.hbm.ntm.blockentity.RadioTorchSenderBlockEntity.serverTick(level, torch.getBlockPos(), torchState, torch);
        require(torch.radioState().lastState() == 11, "unavailable support must not fabricate a zero signal");
        var splitter = (com.hbm.ntm.block.CraneSplitterBlock) ModBlocks.CRANE_SPLITTER.get();
        require(splitter.canItemEnter(level, far, Direction.SOUTH, null), "absent direction retains existing fallback");
        require(!com.hbm.ntm.util.HbmRegistryUtil.isBlockLoaded(level, far), "direct callers did not load target chunk");

        level.getChunkAt(far);
        level.setBlock(far, net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
        var splitterPos = far.east(3);
        try {
            com.hbm.ntm.blockentity.RadioTorchSenderBlockEntity.serverTick(level, torch.getBlockPos(), torchState, torch);
            require(torch.radioState().lastState() == 15, "loaded support resumes real redstone sampling");
            level.setBlock(far, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
            var chest = (net.minecraft.world.level.block.entity.ChestBlockEntity) level.getBlockEntity(far);
            chest.setItem(0, new ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 7));
            int expected = chest.getBlockState().getAnalogOutputSignal(level, far);
            com.hbm.ntm.blockentity.RadioTorchSenderBlockEntity.serverTick(level, torch.getBlockPos(), torchState, torch);
            require(expected > 0 && torch.radioState().lastState() == expected,
                    "loaded comparator still overrides redstone input");
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                var state = splitter.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, facing);
                level.setBlock(splitterPos, state, Block.UPDATE_ALL);
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    require(splitter.canItemEnter(level, splitterPos, side, null) == (side == facing),
                            "loaded splitter keeps original direction in " + facing);
                }
                level.removeBlock(splitterPos, false);
            }
        } finally {
            level.removeBlock(splitterPos, false);
            level.removeBlock(far, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "unloadedQueries")
    public static void sharedNetworkQueriesSkipUnavailableChunksAndRecoverLiveInventories(GameTestHelper helper) {
        var level = helper.getLevel();
        var far = new BlockPos(9_000_008, 100, 9_000_008);
        require(!com.hbm.ntm.util.HbmRegistryUtil.isBlockLoaded(level, far), "network fixture starts unavailable");
        require(com.hbm.ntm.compat.Compat.getTileStandard(level, far) == null, "legacy safe tile query skips chunk");
        require(com.hbm.ntm.network.LoadedTileAccessCache.getBlockEntity(level, far) == null, "cache skips chunk");
        require(com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticUtil.itemAccess(level, far, Direction.UP).isEmpty(),
                "pneumatic endpoint skips chunk");
        require(!com.hbm.ntm.energy.HbmEnergyConnectionUtil.canConnectLegacy(level, far, Direction.EAST),
                "energy visual connection skips chunk");
        var connector = new com.hbm.ntm.fluid.HbmFluidConnector() {};
        require(!com.hbm.ntm.fluid.HbmFluidConnectionUtil.canConnect(level, far.west(),
                com.hbm.ntm.fluid.HbmFluids.WATER, connector, Direction.EAST), "fluid connection skips chunk");
        require(com.hbm.ntm.fluid.HbmFluidUtil.getConnectableFluidNet(level, far, Direction.UP,
                com.hbm.ntm.fluid.HbmFluids.WATER) == null, "fluid subscription skips chunk");
        var tube = new com.hbm.ntm.blockentity.PneumaticTubeBlockEntity(far.west(),
                ModBlocks.PNEUMATIC_TUBE.get().defaultBlockState());
        tube.setLevel(level);
        require(!tube.hasPneumaticConnection(Direction.EAST), "tube visual connection skips chunk");
        var staleOwner = new net.minecraft.world.level.block.entity.ChestBlockEntity(far,
                net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
        staleOwner.setLevel(level);
        var staleAccess = new com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticItemAccess(
                new net.minecraftforge.items.ItemStackHandler(1), far, 1, staleOwner);
        require(!staleAccess.isLive(), "cached inventory lease skips an unavailable owner");
        require(!com.hbm.ntm.util.HbmRegistryUtil.isBlockLoaded(level, far), "network queries did not load chunk");

        var unavailable = (net.minecraft.world.level.LevelReader) java.lang.reflect.Proxy.newProxyInstance(
                RBMKConsoleGameTests.class.getClassLoader(), new Class<?>[] {net.minecraft.world.level.LevelReader.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("hasChunk")) return false;
                    throw new AssertionError("connection query read unavailable reader through " + method.getName());
                });
        require(!com.hbm.ntm.energy.HbmEnergyConnectionUtil.canConnectLegacy(unavailable, far, Direction.EAST),
                "energy query honors wrapped LevelReader");
        require(!com.hbm.ntm.fluid.HbmFluidConnectionUtil.canConnect(unavailable, far.west(),
                com.hbm.ntm.fluid.HbmFluids.WATER, connector, Direction.EAST), "fluid query honors wrapped LevelReader");

        level.getChunkAt(far);
        level.setBlock(far, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        try {
            var chest = (net.minecraft.world.level.block.entity.ChestBlockEntity) level.getBlockEntity(far);
            chest.setItem(0, new ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 7));
            require(com.hbm.ntm.compat.Compat.getTileStandard(level, far) == chest, "safe query recovers loaded inventory");
            require(com.hbm.ntm.network.LoadedTileAccessCache.getBlockEntity(level, far) == chest, "cache recovers loaded inventory");
            var access = com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticUtil.itemAccess(level, far, Direction.UP).orElseThrow();
            require(access.isLive() && access.handler().getStackInSlot(0).getCount() == 7,
                    "pneumatic query preserves actual inventory and sided handler");
            access.handler().extractItem(0, 3, false);
            require(chest.getItem(0).getCount() == 4, "live extraction reaches the original inventory");
        } finally {
            level.removeBlock(far, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "unloadedNeutrons")
    public static void neutronFallbacksAndStaleOriginsNeverLoadRemoteChunks(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var far = new BlockPos(10_000_008, 100, 10_000_008);
        require(!com.hbm.ntm.util.HbmRegistryUtil.isBlockLoaded(level, far), "neutron fixture starts unavailable");
        var origin = new com.hbm.ntm.blockentity.RBMKColumnBlockEntity(far, ModBlocks.RBMK_BLANK.get().defaultBlockState());
        origin.setLevel(level);
        var world = com.hbm.ntm.neutron.NeutronNodeWorld.getOrAddWorld(level);
        var node = com.hbm.ntm.neutron.RBMKNeutronHandler.makeNode(world, origin);
        world.addNode(node);
        var stream = new com.hbm.ntm.neutron.RBMKNeutronHandler.RBMKNeutronStream(node, new Vec3(1, 0, 0), 100, 1);
        try {
            var thermalLookup = com.hbm.ntm.blockentity.RBMKColumnBlockEntity.class.getDeclaredMethod(
                    "resolveCachedThermalNeighbor", net.minecraft.world.level.Level.class, BlockPos.class);
            thermalLookup.setAccessible(true);
            require(thermalLookup.invoke(null, level, far.east()) == null,
                    "thermal neighbor cache skips unavailable target instead of reloading it");
            require(java.util.Arrays.stream(stream.getNodes(world, true)).allMatch(java.util.Objects::isNull),
                    "neutron entity fallback skips unavailable target chunks");
            require(stream.getHits(level, far.east()) == 0, "shielding fallback skips unavailable block states");
            stream.runStreamInteraction(level, world);
            require(com.hbm.ntm.neutron.RBMKStructureDimensions.findVerticalColumnCore(level, far) == null,
                    "a vertical proxy lookup cannot load a missing chunk");
            com.hbm.ntm.blockentity.RBMKColumnBlockEntity.serverTick(level, far, origin.getBlockState(), origin);
            require(!origin.hasOperationalLayout(), "a detached column cannot operate in an unloaded chunk");
            com.hbm.ntm.neutron.RBMKNeutronHandler.spreadCardinalFlux(origin, 100, 1);
            com.hbm.ntm.neutron.RBMKNeutronHandler.spreadReaSimFlux(origin, 100, 1);
            require(world.getDiagnostics().streams() == 1, "a detached source cannot enqueue new streams");
            require(!com.hbm.ntm.util.HbmRegistryUtil.isBlockLoaded(level, far),
                    "stale origin and neutron fallbacks did not load chunk");
        } finally {
            com.hbm.ntm.neutron.NeutronNodeWorld.unloadLevel(level);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkConsole", timeoutTicks = 200)
    public static void unloadedMultiblockLookupsAndConsoleScansNeverLoadChunks(GameTestHelper helper) {
        var level = helper.getLevel();
        var far = new BlockPos(8_000_008, 100, 8_000_008);
        var layout = LegacyMultiblockLayout.ofOffsets(List.of(BlockPos.ZERO.east(), BlockPos.ZERO));
        require(level.getChunkSource().getChunkNow(far.getX() >> 4, far.getZ() >> 4) == null,
                "remote fixture starts unavailable");
        require(MultiblockHelper.findCore(level, far) == null, "core fallback skips absent chunk");
        require(MultiblockHelper.findCoreAt(level, far) == null, "direct core skips absent chunk");
        require(MultiblockHelper.resolveCoreBlockEntity(level, far) == null, "entity fallback skips absent chunk");
        require(MultiblockHelper.resolveCompleteCoreBlockEntity(level, far) == null, "complete entity skips absent chunk");
        require(MultiblockHelper.resolveOperationalCoreBlockEntity(level, far) == null, "Level overload skips absent chunk");
        require(MultiblockHelper.resolveOperationalCoreBlockEntity(
                (net.minecraft.world.level.BlockGetter) level, far) == null, "BlockGetter overload skips absent chunk");
        require(MultiblockHelper.resolveCoreState(level, far).isAir(), "unavailable state uses empty fallback");
        require(MultiblockHelper.resolveOperationalCoreState(level, far) == null, "operational state skips absent chunk");
        require(!MultiblockHelper.isLayoutComplete(level, far, layout), "unloaded layout is incomplete");
        require(!MultiblockHelper.canRepairLayout(level, far, layout), "unloaded layout cannot be repaired");
        require(!MultiblockHelper.isLegacyExtra(level, far), "extra lookup skips absent chunk");
        require(!MultiblockHelper.makeLegacyExtra(level, far, com.hbm.ntm.multiblock.LegacyProxyMode.none()),
                "extra configuration skips absent chunk");
        require(!MultiblockHelper.removeLegacyExtra(level, far), "extra removal skips absent chunk");
        require(!MultiblockHelper.isClearing(level, far), "clearing lookup skips absent chunk");
        MultiblockHelper.removeOffsets(level, far, List.of(BlockPos.ZERO.east()));
        require(level.getChunkSource().getChunkNow(far.getX() >> 4, far.getZ() >> 4) == null,
                "shared lookups and cleanup did not load remote chunk");

        // A LevelReader wrapper must obey the same contract as a concrete Level.
        var unavailable = (net.minecraft.world.level.LevelReader) java.lang.reflect.Proxy.newProxyInstance(
                RBMKConsoleGameTests.class.getClassLoader(),
                new Class<?>[] {net.minecraft.world.level.LevelReader.class}, (proxy, method, args) -> {
                    if (method.getName().equals("hasChunk")) return false;
                    throw new AssertionError("unloaded reader accessed through " + method.getName());
                });
        require(MultiblockHelper.findCore(unavailable, far) == null, "wrapped reader skips absent chunk");
        require(MultiblockHelper.resolveCoreBlockEntity(unavailable, far) == null, "wrapped entity skips absent chunk");
        require(!MultiblockHelper.isLayoutComplete(unavailable, far, layout), "wrapped layout skips absent chunk");

        var core = helper.absolutePos(new BlockPos(2600, 180, 2600));
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            level.getChunkAt(core.offset(x * 16, 0, z * 16));
        }
        var state = ModBlocks.RBMK_CONSOLE.get().defaultBlockState();
        placeFormedConsole(level, core, state);
        var console = (RBMKConsoleBlockEntity) level.getBlockEntity(core);
        try {
            require(!MultiblockHelper.ownsDummy(level, new MultiblockHelper.CoreLookup(core, state), far),
                    "ownership lookup skips an unavailable dummy even when the core is loaded");
            var saved = console.saveWithoutMetadata();
            saved.putInt(RBMKConsolePlanner.TARGET_X_TAG, far.getX());
            saved.putInt(RBMKConsolePlanner.TARGET_Y_TAG, far.getY());
            saved.putInt(RBMKConsolePlanner.TARGET_Z_TAG, far.getZ());
            console.load(saved);
            console.rotateConsole(); // Executes the same rescan as the normal ten-tick update.
            require(console.target().equals(far), "unavailable center preserves saved binding");
            require(java.util.Arrays.stream(console.columns()).allMatch(java.util.Objects::isNull),
                    "unavailable columns are empty snapshots");
            require(level.getChunkSource().getChunkNow(far.getX() >> 4, far.getZ() >> 4) == null,
                    "225-cell console scan did not load remote chunk");
            level.getChunkAt(far); // Only the fixture explicitly loads the target, after the no-load assertions.
            var column = RBMKFluidGameTests.placeColumn(level, far, ModBlocks.RBMK_CONTROL);
            try {
                console.rotateConsole();
                require(console.target().equals(far), "binding survives chunk becoming available");
                require(console.columns()[112] != null, "later scan rediscovers the loaded center");
                require(com.hbm.ntm.blockentity.RBMKColumnBlockEntity.resolveOperationalColumn(level, far.above()) == column,
                        "loaded dummy still resolves to its original core");
            } finally {
                level.removeBlock(far, false);
            }
        } finally {
            level.removeBlock(core, false);
        }
        helper.succeed();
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
        placeFormedConsole(level, core, state);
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
    public static void consolePreservesModeratedColumnsAndManualColors(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 10, 2));
        var state = ModBlocks.RBMK_CONSOLE.get().defaultBlockState();
        placeFormedConsole(level, pos, state);
        var console = (RBMKConsoleBlockEntity) level.getBlockEntity(pos);
        var origin = new BlockPos(7_750_008, 210, 7_750_008);
        level.getChunkAt(origin);
        var variants = List.of(ModBlocks.RBMK_CONTROL_MOD, ModBlocks.RBMK_ROD_MOD, ModBlocks.RBMK_ROD_REASIM_MOD,
                ModBlocks.RBMK_ROD, ModBlocks.RBMK_MODERATOR, ModBlocks.RBMK_CONTROL, ModBlocks.RBMK_CONTROL_AUTO);
        try {
            for (int i = 0; i < variants.size(); i++) {
                var column = RBMKFluidGameTests.placeColumn(level, origin.east(i), variants.get(i));
                if (i == 0) column.setManualControlColor(RBMKControlRodPlanner.RBMKColor.BLUE);
            }
            require(console.setTarget(origin), "15x15 console binds to moderated manual column");
            var columns = console.columns();
            var positions = RBMKConsolePlanner.scanPositions(origin, 15, console.rotation());
            var initial = console.getClientSyncTag();
            for (int i = 0; i < variants.size(); i++) {
                int index = positions.indexOf(origin.east(i));
                var snapshot = columns[index];
                var tag = initial.getCompound("columnData" + index);
                require(snapshot != null && tag.equals(snapshot.data()), "initial snapshot includes " + variants.get(i).getId());
                require(tag.getBoolean("moderated") == (i < 3)
                        && RBMKConsolePlanner.fancyStats(snapshot).lines().stream()
                                .anyMatch(line -> "rbmk.moderated".equals(line.translationKey())) == (i < 3),
                        "15x15 stats preserve integral moderation for " + variants.get(i).getId());
                boolean manual = i == 0 || i == 5;
                int expectedColor = i == 0 ? RBMKControlRodPlanner.RBMKColor.BLUE.ordinal() : -1;
                require(snapshot.manualColorIndex() == expectedColor, "ungrouped columns never join the red group");
                require(manual ? tag.contains("color", Tag.TAG_SHORT) && tag.getShort("color") == expectedColor
                        : !tag.contains("color"), "15x15 manual colors retain their short type");
            }
            var oldData = new CompoundTag();
            var oldManual = new RBMKConsolePlanner.ColumnSnapshot(RBMKConsolePlanner.ColumnType.CONTROL, oldData);
            require(oldManual.manualColorIndex() == -1, "missing color is ungrouped");
            oldData.putByte("color", (byte) 0);
            require(oldManual.manualColorIndex() == 0, "old byte red remains red");
            require(!console.saveWithoutMetadata().contains("columnData112"), "column data stays out of disk NBT");
        } finally {
            for (int i = 0; i < variants.size(); i++) level.removeBlock(origin.east(i), false);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkConsole")
    public static void retiredConsoleCannotControlThroughAReplacement(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 10, 2));
        var state = ModBlocks.RBMK_CONSOLE.get().defaultBlockState();
        var origin = new BlockPos(7_760_008, 210, 7_760_008);
        level.getChunkAt(origin);
        placeFormedConsole(level, pos, state);
        var original = (RBMKConsoleBlockEntity) level.getBlockEntity(pos);
        try {
            var manual = RBMKFluidGameTests.placeColumn(level, origin, ModBlocks.RBMK_CONTROL);
            require(original.setTarget(origin), "live console binds");
            manual.setControlTarget(.25D);
            level.removeBlock(pos, false);
            placeFormedConsole(level, pos, state);
            var replacement = (RBMKConsoleBlockEntity) level.getBlockEntity(pos);
            require(original.isRemoved() && replacement != original && replacement.setTarget(origin),
                    "replacement is live at the same position");
            var apply = new CompoundTag();
            apply.putDouble("level", .75D);
            apply.putInt("sel_0", 112);
            original.handleClientControl(FakePlayerFactory.getMinecraft(level), apply);
            requireClose(.25D, manual.controlState().targetLevel(), "removed console cannot change a live column");
            original.rotateConsole();
            require(original.rotation() == 0 && !original.setTarget(origin), "retired console cannot rotate or retarget");
            original.clearRemoved();
            original.handleClientControl(FakePlayerFactory.getMinecraft(level), apply);
            requireClose(.25D, manual.controlState().targetLevel(),
                    "clearing a flag cannot attach an old console to the replacement's layout");
            original.setRemoved();
            replacement.handleClientControl(FakePlayerFactory.getMinecraft(level), apply);
            requireClose(.75D, manual.controlState().targetLevel(), "the real replacement still controls its column");
        } finally {
            level.removeBlock(origin, false);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkConsole")
    public static void consoleScreenAndGroupTranslationsKeepTheirValues(GameTestHelper helper) throws Exception {
        for (String locale : List.of("en_us", "zh_cn")) {
            String path = "/assets/" + HbmNtm.MOD_ID + "/lang/" + locale + ".json";
            try (var stream = RBMKConsoleGameTests.class.getResourceAsStream(path)) {
                require(stream != null, "published language catalog " + locale);
                var catalog = com.google.gson.JsonParser.parseReader(
                        new java.io.InputStreamReader(stream, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                for (var type : RBMKConsolePlanner.ScreenType.values()) {
                    if (type == RBMKConsolePlanner.ScreenType.NONE) continue;
                    String display = RBMKConsolePlanner.prepareScreen(type, null, null).display();
                    String key = RBMKWorldRenderPlanner.displayText(display).translationKey();
                    require(catalog.has(key) && catalog.get(key).getAsString().contains("%s"),
                            locale + " screen must display its numeric reading for " + key);
                }
                for (var color : RBMKControlRodPlanner.RBMKColor.values()) {
                    var data = new CompoundTag();
                    data.putShort("color", (short) color.ordinal());
                    var column = new RBMKConsolePlanner.ColumnSnapshot(RBMKConsolePlanner.ColumnType.CONTROL, data);
                    String key = "rbmk.control." + color.name().toLowerCase(java.util.Locale.ROOT);
                    require(catalog.has(key) && !catalog.get(key).getAsString().isBlank()
                            && RBMKConsolePlanner.fancyStats(column).lines().stream()
                                    .anyMatch(line -> key.equals(line.translationKey())), locale + " group tooltip " + key);
                }
            }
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
                    if (crane) {
                        for (Direction dir : Direction.Plane.HORIZONTAL) level.getChunkAt(columnPos.relative(dir, 15));
                    }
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
        placeFormedConsole(level, core, state);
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
    public static void displayKeepsItsOriginAcrossMissingColumnsAndChunkReloads(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 10, 2));
        var state = ModBlocks.RBMK_DISPLAY.get().defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        var panel = (RBMKPanelBlockEntity) level.getBlockEntity(pos);
        var center = new BlockPos(7_720_008, 210, 7_720_008);
        var east = center.east();
        try {
            var saved = panel.saveWithoutMetadata();
            saved.putInt("tX", center.getX());
            saved.putInt("tY", center.getY());
            saved.putInt("tZ", center.getZ());
            panel.load(saved);
            panel.rotateDisplay();
            var restored = panel.saveWithoutMetadata();
            require(restored.getInt("tX") == center.getX() && restored.getInt("tY") == center.getY()
                    && restored.getInt("tZ") == center.getZ(), "7x7 scan retained the unloaded origin");
            require(level.getChunkSource().getChunkNow(center.getX() >> 4, center.getZ() >> 4) == null,
                    "display scan did not load the target chunk");
            level.getChunkAt(center);
            var manual = RBMKFluidGameTests.placeColumn(level, center, ModBlocks.RBMK_CONTROL_MOD);
            manual.setManualControlColor(RBMKControlRodPlanner.RBMKColor.GREEN);
            RBMKFluidGameTests.placeColumn(level, east, ModBlocks.RBMK_BOILER);
            panel.rotateDisplay();
            require(panel.displayColumns()[24] != null, "display rediscovers a loaded center without relinking");
            var centerCell = panel.displayColumns()[24];
            require(!centerCell.data().contains("moderated") && centerCell.data().contains("color", Tag.TAG_BYTE)
                    && centerCell.manualColorIndex() == RBMKControlRodPlanner.RBMKColor.GREEN.ordinal(),
                    "7x7 display keeps the independent manual color payload");
            require(panel.setDisplayTarget(center.above()), "binding via a dummy normalizes the target");
            level.removeBlock(center, false);
            require(!panel.setDisplayTarget(center), "new links to an absent center still fail");
            for (int index : new int[] {31, 25, 17, 23}) {
                panel.rotateDisplay();
                var columns = panel.displayColumns();
                require(columns.length == 49 && columns[24] == null && columns[index] != null
                        && columns[index].type() == RBMKConsolePlanner.ColumnType.BOILER,
                        "only the missing cell clears on rotation, expected east boiler at " + index);
                require(!columns[index].data().contains("color"), "non-control cells do not supply a manual color");
                var copy = new RBMKPanelBlockEntity(pos, state);
                var packet = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
                try {
                    panel.serializeLegacyBufPacket(packet);
                    copy.deserializeLegacyBufPacket(packet);
                    require(packet.readableBytes() == 0 && java.util.Arrays.equals(columns, copy.displayColumns()),
                            "49 displayed cells survive binary sync");
                } finally { packet.release(); }
            }
            var disk = panel.saveWithoutMetadata();
            require(disk.getInt("tY") == center.getY() && !disk.contains("columnType23"),
                    "disk keeps the normalized core origin without live snapshots");
        } finally {
            if (level.getChunkSource().getChunkNow(center.getX() >> 4, center.getZ() >> 4) != null) {
                level.removeBlock(center, false);
                level.removeBlock(east, false);
            }
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkConsole")
    public static void craneShowsOnlyLoadableTargetsAndClampsUnattendedTravel(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 10, 2));
        var state = ModBlocks.RBMK_CRANE_CONSOLE.get().defaultBlockState()
                .setValue(RBMKCraneConsoleBlock.FACING, Direction.EAST);
        placeFormedConsole(level, pos, state);
        var crane = (RBMKCraneConsoleBlockEntity) level.getBlockEntity(pos);
        var center = new BlockPos(7_730_008, 210, 7_730_008);
        var girder = RBMKStructureDimensions.columnTop(center).above(7);
        level.getChunkAt(center);
        try {
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                level.setBlock(girder.relative(dir, 3), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),
                        Block.UPDATE_ALL);
            }
            var loadable = List.of(ModBlocks.RBMK_ROD, ModBlocks.RBMK_ROD_MOD, ModBlocks.RBMK_ROD_REASIM,
                    ModBlocks.RBMK_ROD_REASIM_MOD, ModBlocks.RBMK_STORAGE);
            for (var kind : List.of(ModBlocks.RBMK_BLANK, ModBlocks.RBMK_MODERATOR, ModBlocks.RBMK_REFLECTOR,
                    ModBlocks.RBMK_ABSORBER, ModBlocks.RBMK_BOILER, ModBlocks.RBMK_HEATER, ModBlocks.RBMK_COOLER,
                    ModBlocks.RBMK_OUTGASSER, ModBlocks.RBMK_CONTROL, ModBlocks.RBMK_CONTROL_MOD,
                    ModBlocks.RBMK_CONTROL_AUTO, ModBlocks.RBMK_CONTROL_REASIM, ModBlocks.RBMK_CONTROL_REASIM_AUTO,
                    ModBlocks.RBMK_ROD, ModBlocks.RBMK_ROD_MOD, ModBlocks.RBMK_ROD_REASIM,
                    ModBlocks.RBMK_ROD_REASIM_MOD, ModBlocks.RBMK_STORAGE)) {
                var column = RBMKFluidGameTests.placeColumn(level, center, kind);
                require(crane.setTarget(center), "crane binds around any complete column");
                require(crane.consoleRenderState().validTarget() == loadable.contains(kind),
                        "target lamp corresponds to legacy IRBMKLoadable for " + kind.getId());
                RBMKCraneConsoleBlockEntity.serverTick(level, pos, state, crane);
                require(column.craneIndicator() == 10, "position indicator applies to all columns");
                level.removeBlock(center, false);
            }
            var outside = crane.getClientSyncTag();
            outside.putDouble("posFront", 7.5D);
            outside.putDouble("posLeft", -7.5D);
            outside.putDouble("progress", .25D);
            crane.handleClientSyncTag(outside);
            RBMKCraneConsoleBlockEntity.serverTick(level, pos, state, crane);
            requireClose(2D, crane.cranePlannerState().position().posFront(), "unattended hoist front clamp");
            requireClose(-2D, crane.cranePlannerState().position().posLeft(), "unattended hoist lateral clamp");
            var column = RBMKFluidGameTests.placeColumn(level, center, ModBlocks.RBMK_ROD);
            require(crane.setTarget(center), "crane can rebind to a fuel column");
            var replacement = new RBMKCraneConsoleBlockEntity(pos, state);
            level.setBlockEntity(replacement);
            crane.clearRemoved();
            column.setCraneIndicator(0);
            RBMKCraneConsoleBlockEntity.serverTick(level, pos, state, crane);
            require(column.craneIndicator() == 0 && !crane.setTarget(center),
                    "a replaced hoist cannot interact or rebind through a newly formed console");
            crane.setRemoved();
            require(replacement.setTarget(center), "the new hoist can bind at the same position");
            RBMKCraneConsoleBlockEntity.serverTick(level, pos, state, replacement);
            require(column.craneIndicator() == 10, "the new hoist owns the active indicator");
        } finally {
            for (Direction dir : Direction.Plane.HORIZONTAL) level.removeBlock(girder.relative(dir, 3), false);
            level.removeBlock(center, false);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkConsole")
    public static void craneStopsAtFirstWallAndKeepsBindingOnIncompleteSurvey(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 10, 2));
        var state = ModBlocks.RBMK_CRANE_CONSOLE.get().defaultBlockState()
                .setValue(RBMKCraneConsoleBlock.FACING, Direction.EAST);
        placeFormedConsole(level, pos, state);
        var crane = (RBMKCraneConsoleBlockEntity) level.getBlockEntity(pos);
        var center = new BlockPos(7_740_008, 210, 7_740_008);
        var girder = RBMKStructureDimensions.columnTop(center).above(7);
        var east = girder.east(15);
        level.getChunkAt(center);
        try {
            RBMKFluidGameTests.placeColumn(level, center, ModBlocks.RBMK_ROD);
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                level.setBlock(girder.relative(dir, 2), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),
                        Block.UPDATE_ALL);
            }
            require(level.getChunkSource().getChunkNow(east.getX() >> 4, east.getZ() >> 4) == null,
                    "far end of girder starts unloaded");
            require(crane.setTarget(center) && crane.cranePlannerState().bounds().spanBack() == 1,
                    "wall before unavailable chunk allows an exact bounded survey");
            require(level.getChunkSource().getChunkNow(east.getX() >> 4, east.getZ() >> 4) == null,
                    "blocked girder never reads the chunk behind the first wall");
            level.removeBlock(girder.east(2), false);
            var before = crane.saveWithoutMetadata();
            require(!crane.setTarget(center) && before.equals(crane.saveWithoutMetadata()),
                    "unknown girder space leaves the previous binding and dimensions intact");
            require(level.getChunkSource().getChunkNow(east.getX() >> 4, east.getZ() >> 4) == null,
                    "an incomplete survey never requests missing chunks");
            level.getChunkAt(east);
            require(crane.setTarget(center) && crane.cranePlannerState().bounds().spanBack() == 16,
                    "explicit retry sees the complete unobstructed source span");
        } finally {
            for (Direction dir : Direction.Plane.HORIZONTAL) level.removeBlock(girder.relative(dir, 2), false);
            level.removeBlock(center, false);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkConsole")
    public static void replacedPanelsCannotKeepSendingOrChangingTheLivePanel(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 10, 2));
        var state = ModBlocks.RBMK_KEY_PAD.get().defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        var old = (RBMKPanelBlockEntity) level.getBlockEntity(pos);
        try {
            var config = old.getClientSyncTag();
            config.putBoolean("active0", true);
            config.putBoolean("polling0", false);
            config.putString("rtty0", "rbmk_retired_key");
            config.putString("command0", "pressed");
            old.handleClientSyncTag(config);
            var current = new RBMKPanelBlockEntity(pos, state);
            level.setBlockEntity(current);
            current.handleClientSyncTag(config);
            old.clearRemoved();
            old.clickKey(0);
            RBMKPanelBlockEntity.serverTick(level, pos, state, old);
            RTTYSystem.updateBroadcastQueue(level.getServer());
            require(!old.keys()[0].isPressed() && RTTYSystem.listen(level, "rbmk_retired_key") == null,
                    "retired key must not emit a radio command");
            old.setRemoved();
            current.clickKey(0);
            RTTYSystem.updateBroadcastQueue(level.getServer());
            require(current.keys()[0].isPressed()
                            && "pressed".equals(RTTYSystem.listen(level, "rbmk_retired_key").signalString()),
                    "live key still broadcasts once");
        } finally {
            RTTYSystem.clear(level);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkConsole")
    public static void gaugeKeepsClientInterpolationAcrossChangingServerReadings(GameTestHelper helper) {
        var pos = helper.absolutePos(new BlockPos(2, 10, 2));
        var state = ModBlocks.RBMK_GAUGE.get().defaultBlockState();
        var server = new RBMKPanelBlockEntity(pos, state);
        var client = new RBMKPanelBlockEntity(pos, state);
        var initial = server.saveWithoutMetadata();
        initial.putBoolean("active0", true);
        initial.putLong("value0", 100L);
        server.load(initial);
        client.handleUpdateTag(server.getUpdateTag());
        RBMKPanelBlockEntity.clientTick(helper.getLevel(), pos, state, client);
        requireClose(10D, client.gauges()[0].renderValue(), "gauge advances by one tenth");
        initial.putLong("value0", 90L);
        server.load(initial);
        client.onDataPacket(null, server.getUpdatePacket());
        require(client.gauges()[0].value() == 90L, "block update carries the new gauge reading");
        requireClose(10D, client.gauges()[0].renderValue(), "server cannot reset the moving needle");
        RBMKPanelBlockEntity.clientTick(helper.getLevel(), pos, state, client);
        requireClose(10D, client.gauges()[0].lastRenderValue(), "previous tick is kept for smooth motion");
        requireClose(18D, client.gauges()[0].renderValue(), "changing readings continue from current angle");
        var packet = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
            server.serializeLegacyBufPacket(packet);
            client.deserializeLegacyBufPacket(packet);
            require(packet.readableBytes() == 0, "source binary gauge packet consumed");
            requireClose(18D, client.gauges()[0].renderValue(), "binary update also preserves the needle");
        } finally { packet.release(); }
        var disk = client.saveWithoutMetadata();
        require(!disk.contains("renderValue0") && !disk.contains("lastRenderValue0"),
                "interpolation never becomes world data");
        client.load(disk);
        requireClose(0D, client.gauges()[0].renderValue(), "disk load resets client interpolation");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkConsole")
    public static void graphKeepsOneSidedLimitsOnFirstBinaryUpdate(GameTestHelper helper) {
        var pos = helper.absolutePos(new BlockPos(2, 10, 2));
        var state = ModBlocks.RBMK_GRAPH.get().defaultBlockState();
        var server = new RBMKPanelBlockEntity(pos, state);
        var client = new RBMKPanelBlockEntity(pos, state);
        var control = new CompoundTag();
        control.putByte("active", (byte) 3);
        control.putLong("min0", 90L);
        control.putLong("max0", 30L);
        control.putLong("min1", -90L);
        control.putLong("max1", -30L);
        server.handleClientControl(null, control);
        require(server.graphs()[0].min() == 30L && server.graphs()[0].max() == 90L,
                "source swaps reversed bounds on receipt of controls");
        control.putLong("min0", 30L);
        control.remove("max0");
        control.remove("min1");
        server.handleClientControl(null, control);
        var packet = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        try {
            server.serializeLegacyBufPacket(packet);
            client.deserializeLegacyBufPacket(packet);
            require(packet.readableBytes() == 0, "both graphs consume exactly their optional fields");
            var graphs = client.graphs();
            require(graphs[0].minBound() && !graphs[0].maxBound() && graphs[0].min() == 30L,
                    "an omitted dynamic maximum cannot replace a positive fixed minimum");
            require(!graphs[1].minBound() && graphs[1].maxBound() && graphs[1].max() == -30L,
                    "an omitted dynamic minimum cannot replace a negative fixed maximum");
        } finally { packet.release(); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkConsole")
    public static void terminalUsesTheScreenPlaneAndBinaryRepeatFlag(GameTestHelper helper) {
        var pos = helper.absolutePos(new BlockPos(2, 10, 2));
        var state = ModBlocks.RBMK_TERMINAL.get().defaultBlockState();
        var server = new RBMKPanelBlockEntity(pos, state);
        var client = new RBMKPanelBlockEntity(pos, state);
        for (boolean repeating : new boolean[] {true, false}) {
            server.runRORFunction(RORInfo.PREFIX_FUNCTION + "submit",
                    repeating ? new String[] {"start", "17"} : new String[] {"stop"});
            var packet = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            try {
                server.serializeLegacyBufPacket(packet);
                client.deserializeLegacyBufPacket(packet);
                require(packet.readableBytes() == 0 && client.terminal().repeatCommand().isEmpty(),
                        "only the repeat bit, never a replacement command, arrives in the legacy packet");
                var plan = RBMKPanelRenderPlanner.terminalRenderPlan("test", client.terminal(), false);
                requireClose(.25D + .0625D + .001D, plan.textX(),
                        "text sits just in front of the translated terminal screen");
                require(plan.textColor() == (repeating ? 0xff8000 : 0x00ff00),
                        "terminal color follows the repeat bit even before an initial tag");
                var snapshot = new RBMKPanelBlockEntity(pos, state);
                snapshot.handleUpdateTag(client.getClientSyncTag());
                require(snapshot.terminal().doesRepeat() == repeating && snapshot.terminal().repeatCommand().isEmpty(),
                        "client snapshots preserve the status bit without inventing a command");
                var saved = server.saveWithoutMetadata();
                saved.putBoolean("doesRepeat", !repeating);
                snapshot.load(saved);
                require(snapshot.terminal().doesRepeat() == repeating
                        && snapshot.terminal().repeatCommand().equals(repeating ? "17" : ""),
                        "a saved command determines repetition independently of any stale display flag");
            } finally { packet.release(); }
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

    static void placeFormedConsole(ServerLevel level, BlockPos pos, BlockState state) {
        // These tests start from a formed console. Generated terrain can block a second row.
        var block = (LegacyXrMultiblockBlock) state.getBlock();
        for (var offset : block.getMultiblockLayout(state, level, pos).checkOffsets()) {
            level.setBlock(pos.offset(offset), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        level.setBlock(pos, state, Block.UPDATE_ALL);
        block.completeDirectMultiblockPlacement(level, pos, state, null, new ItemStack(block));
        require(level.getBlockEntity(pos) != null && MultiblockHelper.isOperationalCoreLayoutComplete(level, pos),
                "console fixture is fully formed at " + pos);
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
