package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.conveyor.ConveyorRoutePlanner.ConveyorWandType;
import com.hbm.ntm.api.redstoneoverradio.RORInteractive;
import com.hbm.ntm.api.redstoneoverradio.RTTYSystem;
import com.hbm.ntm.blockentity.PneumaticStorageClutterBlockEntity;
import com.hbm.ntm.blockentity.PneumaticStorageAccessBlockEntity;
import com.hbm.ntm.blockentity.PneumaticStorageExporterBlockEntity;
import com.hbm.ntm.blockentity.PneumaticStorageImporterBlockEntity;
import com.hbm.ntm.blockentity.PneumaticStorageMonoBlockEntity;
import com.hbm.ntm.blockentity.PneumaticAirBlockEntity;
import com.hbm.ntm.blockentity.PneumaticTubeBlockEntity;
import com.hbm.ntm.blockentity.PneumaticTubePaintableBlockEntity;
import com.hbm.ntm.fluid.HbmFluidSettingsCopy;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.menu.PneumaticFilterMenu;
import com.hbm.ntm.menu.PneumaticStorageImporterMenu;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import com.hbm.ntm.item.ConveyorWandItem;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticNodespace;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class PneumaticStorageCompletionGameTests {
    private PneumaticStorageCompletionGameTests() {
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "pneumaticFilterSettings")
    public static void pneumaticSettingsToolCopiesFiltersOrPaintWithoutChangingAir(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        var previous = player.getMainHandItem();
        var menu = player.containerMenu;
        boolean sneaking = player.isShiftKeyDown();
        var source = helper.absolutePos(new BlockPos(4, 3, 4));
        var target = source.east(3);
        var pattern = new ItemStack(Items.IRON_INGOT);
        pattern.getOrCreateTag().putInt("batch", 73);
        try {
            for (var block : List.of(ModBlocks.PNEUMATIC_TUBE.get(), ModBlocks.PNEUMATIC_TUBE_PAINTABLE.get(),
                    ModBlocks.PNEUMATIC_STORAGE_MONO.get(), ModBlocks.PNEUMATIC_STORAGE_CLUTTER.get(),
                    ModBlocks.PNEUMATIC_STORAGE_EXPORTER.get())) {
                level.setBlock(source, block.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(target, block.defaultBlockState(), Block.UPDATE_ALL);
                var from = level.getBlockEntity(source);
                var to = level.getBlockEntity(target);
                var tool = new ItemStack(ModItems.SETTINGS_TOOL.get());
                player.setItemInHand(InteractionHand.MAIN_HAND, tool);
                if (to instanceof PneumaticAirBlockEntity air) {
                    air.compair().setFill(137);
                    var fluid = new CompoundTag();
                    fluid.putIntArray("fluidID", new int[] { HbmFluids.WATER.getId() });
                    require(HbmFluidSettingsCopy.copy(level, source).isEmpty()
                                    && !HbmFluidSettingsCopy.paste(level, target, fluid, 0, player, false)
                                    && air.compair().getTankType() == HbmFluids.AIR && air.compair().getFill() == 137,
                            "fixed pneumatic tank cannot intercept the intended settings or be repurposed");
                }
                if (from instanceof PneumaticTubePaintableBlockEntity paint) {
                    paint.setPaintedState(Blocks.BRICKS.defaultBlockState(), 3);
                    paint.setFilterStack(14, pattern.copy());
                } else if (from instanceof PneumaticTubeBlockEntity tube) {
                    tube.setFilterStack(14, pattern.copy());
                    tube.setRedstone(true);
                    ((PneumaticTubeBlockEntity) to).setFilterStack(3, new ItemStack(Items.DIAMOND));
                } else if (from instanceof PneumaticStorageMonoBlockEntity mono) {
                    mono.getFilters().setStackInSlot(2, pattern.copy());
                    mono.addItem(2, 100);
                } else if (from instanceof PneumaticStorageExporterBlockEntity exporter) {
                    exporter.getItems().setStackInSlot(8, pattern.copyWithCount(31));
                } else {
                    require(!(from instanceof com.hbm.ntm.api.common.CopiableSettings), "Clutter has no copy settings");
                    continue;
                }
                for (var pos : List.of(source, target)) {
                    player.setShiftKeyDown(pos.equals(source));
                    var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
                    require(player.gameMode.useItemOn(player, level, tool, InteractionHand.MAIN_HAND, hit).consumesAction()
                                    && player.containerMenu == menu && tool.hasTag() && !tool.getTag().contains("fluidID"),
                            "real settings tool runs before ordinary menu activation for " + block);
                }
                if (to instanceof PneumaticTubePaintableBlockEntity paint) {
                    require(paint.getPaintedState() != null && paint.getPaintedState().is(Blocks.BRICKS)
                                    && paint.getPaintedMeta() == 3 && paint.getFilterStack(14).isEmpty(),
                            "source paintable override only copies the cover");
                } else if (to instanceof PneumaticTubeBlockEntity tube) {
                    require(ItemStack.matches(pattern, tube.getFilterStack(14)) && tube.getModeIndex(14) == 0
                                    && tube.getFilterStack(3).is(Items.DIAMOND) && !tube.isRedstoneEnabled(),
                            "sparse slot fourteen advances its own mode and leaves omitted filters and controls intact");
                } else if (to instanceof PneumaticStorageMonoBlockEntity mono) {
                    require(ItemStack.matches(pattern, mono.getFilters().getStackInSlot(2)) && mono.getAmount(2) == 0,
                            "actual Mono copy changes only the type, never its stock");
                } else if (to instanceof PneumaticStorageExporterBlockEntity exporter) {
                    require(ItemStack.matches(pattern.copyWithCount(31), exporter.getItems().getStackInSlot(8)),
                            "exporter keeps the requested count and exact NBT");
                }
            }
        } finally {
            player.setItemInHand(InteractionHand.MAIN_HAND, previous);
            player.setShiftKeyDown(sneaking);
            player.containerMenu = menu;
            level.removeBlock(source, false);
            level.removeBlock(target, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "pneumaticFilterDrops")
    public static void pneumaticPatternDropsOnlySetLiveGhostSlotsAndKeepStockLocked(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        var previous = player.containerMenu;
        var start = player.position();
        var pos = helper.absolutePos(new BlockPos(6, 4, 6));
        var pattern = new ItemStack(Items.PAPER, 17);
        pattern.getOrCreateTag().putString("pattern", "drag");
        int action = PneumaticFilterMenu.ACTION_SET_PATTERN;
        try {
            player.setPos(Vec3.atCenterOf(pos));
            for (var block : List.of(ModBlocks.PNEUMATIC_TUBE.get(), ModBlocks.PNEUMATIC_TUBE_PAINTABLE.get(),
                    ModBlocks.PNEUMATIC_STORAGE_MONO.get(), ModBlocks.PNEUMATIC_STORAGE_EXPORTER.get())) {
                level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
                var host = level.getBlockEntity(pos);
                var menu = (PneumaticFilterMenu) ((net.minecraft.world.MenuProvider) host).createMenu(7, player.getInventory(), player);
                player.containerMenu = menu;
                var cursor = new ItemStack(Items.DIAMOND, 11);
                menu.setCarried(cursor.copy());
                int count = host instanceof PneumaticTubeBlockEntity ? 15 : host instanceof PneumaticStorageMonoBlockEntity ? 3 : 9;
                for (int i = 0; i < menu.slots.size(); i++) {
                    require(menu.acceptsPattern(i) == (i < count), "only source template slots are drag targets");
                }
                int slot = count - 1;
                var data = HbmInventoryMenuHelper.legacyPatternDropTag(menu.slots, slot, pattern);
                require(menu.canReceiveMenuAction(player, action, 7, data)
                                && !menu.canReceiveMenuAction(player, action, 8, data),
                        "only the current container id receives a pattern");
                player.setPos(Vec3.atCenterOf(pos.east(20)));
                require(!menu.canReceiveMenuAction(player, action, 7, data), "distant player cannot change templates");
                player.setPos(Vec3.atCenterOf(pos));
                for (int invalid : new int[] {-1, count, count + 8, 999}) {
                    var bad = HbmInventoryMenuHelper.legacyPatternDropTag(invalid, pattern);
                    require(!menu.canReceiveMenuAction(player, action, 7, bad), "reject real inventory and out-of-range slots");
                    menu.handleMenuAction(player, action, 7, bad);
                }
                menu.handleMenuAction(player, action, 7, data);
                require(ItemStack.matches(menu.getSlot(slot).getItem(), pattern.copyWithCount(count == 9 ? 17 : 1))
                                && ItemStack.matches(menu.getCarried(), cursor), "exact ghost count and NBT with no cursor exchange");
                if (host instanceof PneumaticTubeBlockEntity tube) {
                    require(tube.getModeIndex(slot) == 0, "dropped pattern enters the source first mode");
                } else if (host instanceof PneumaticStorageMonoBlockEntity mono) {
                    mono.addItem(slot, 57);
                    var other = HbmInventoryMenuHelper.legacyPatternDropTag(slot, cursor);
                    menu.handleMenuAction(player, action, 7, other);
                    require(!menu.acceptsPattern(slot) && mono.getAmount(slot) == 57 && mono.getSlotAt(slot).is(Items.PAPER),
                            "stocked Mono rejects an alternative ghost type");
                    mono.clearForRemoval();
                } else if (host instanceof PneumaticStorageExporterBlockEntity exporter) {
                    require(exporter.getItems().getStackInSlot(9).isEmpty() && exporter.getItems().getStackInSlot(17).isEmpty()
                                    && menu.quickMoveStack(player, slot).isEmpty(), "manual ghosts and actual outputs stay separate");
                }
                menu.setCarried(ItemStack.EMPTY);
                player.containerMenu = previous;
                require(!menu.canReceiveMenuAction(player, action, 7, data), "closed menu ignores delayed drags");
            }
        } finally {
            player.containerMenu = previous;
            player.setPos(start);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "pneumaticCacheReload")
    public static void pneumaticCacheHostsReleaseOnlyTheirOwnNodesAndSideHandlers(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(6, 4, 6));
        for (var block : java.util.List.of(ModBlocks.PNEUMATIC_STORAGE_ACCESS.get(), ModBlocks.PNEUMATIC_STORAGE_IMPORTER.get(),
                ModBlocks.PNEUMATIC_STORAGE_EXPORTER.get())) {
            level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
            var old = level.getBlockEntity(pos);
            try {
                var state = old.getBlockState();
                tickCacheHost(old);
                PneumaticNodespace.tick(level);
                tickCacheHost(old);
                var oldNode = PneumaticNodespace.getNode(level, pos);
                var oldNet = oldNode.getPneumaticNet();
                var oldCache = oldNet.getAccessors().iterator().next();
                var side = old.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER,
                        net.minecraft.core.Direction.NORTH).resolve().orElse(null);
                if (old instanceof PneumaticStorageExporterBlockEntity exporter) {
                    exporter.getItems().setStackInSlot(9, new ItemStack(Items.IRON_INGOT, 13));
                }
                var disk = old.saveWithoutMetadata();
                old.onChunkUnloaded();
                tickCacheHost(old);
                require(oldNode.isExpired() && oldCache.hasExpired() && PneumaticNodespace.getNode(level, pos) == null,
                        "cache host releases both its cache and its own node on unload");
                if (old instanceof PneumaticStorageImporterBlockEntity importer) {
                    var offered = new ItemStack(Items.IRON_INGOT, 8);
                    require(side != null && !side.isItemValid(0, offered) && side.insertItem(0, offered, false).getCount() == 8
                                    && importer.getItems().getStackInSlot(0).isEmpty(),
                            "unloaded importer rejects an input through its retained side handler");
                } else if (old instanceof PneumaticStorageExporterBlockEntity exporter) {
                    require(side != null && side.extractItem(0, 13, false).isEmpty()
                                    && exporter.getItems().getStackInSlot(9).getCount() == 13,
                            "unloaded exporter cannot return a second copy of saved output");
                }
                level.removeBlockEntity(pos);
                var fresh = old.getType().create(pos, state);
                fresh.load(disk);
                level.setBlockEntity(fresh);
                fresh.onLoad();
                tickCacheHost(fresh);
                PneumaticNodespace.tick(level);
                tickCacheHost(fresh);
                var node = PneumaticNodespace.getNode(level, pos);
                var freshNet = node.getPneumaticNet();
                var cache = freshNet.getAccessors().iterator().next();
                old.setRemoved();
                require(PneumaticNodespace.getNode(level, pos) == node && !node.isExpired() && !cache.hasExpired()
                                && node != oldNode && cache != oldCache && freshNet.getAccessorCount() == 1,
                        "late cleanup of a replaced " + block + " cannot remove the new host's node or cache");
                if (fresh instanceof PneumaticStorageExporterBlockEntity exporter) {
                    var output = exporter.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER,
                            net.minecraft.core.Direction.NORTH).orElseThrow(AssertionError::new);
                    require(output.extractItem(0, 13, false).getCount() == 13 && output.extractItem(0, 13, false).isEmpty(),
                            "only the replacement exporter delivers the saved output once");
                }
            } finally {
                level.removeBlock(pos, false);
            }
            require(PneumaticNodespace.getNode(level, pos) == null, "the fresh host can release its own node");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "pneumaticCacheReload")
    public static void pneumaticStorageRevivedCapabilitiesRetireOldAutomationViews(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(6, 4, 6));
        var items = net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER;
        for (var block : List.of(ModBlocks.PNEUMATIC_STORAGE_IMPORTER.get(), ModBlocks.PNEUMATIC_STORAGE_EXPORTER.get(),
                ModBlocks.PNEUMATIC_STORAGE_MONO.get(), ModBlocks.PNEUMATIC_STORAGE_CLUTTER.get())) {
            level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
            var host = level.getBlockEntity(pos);
            try {
                var internal = host.getCapability(items, null);
                var side = host.getCapability(items, Direction.UP);
                boolean automation = host instanceof PneumaticStorageImporterBlockEntity
                        || host instanceof PneumaticStorageExporterBlockEntity;
                require(internal.isPresent() && side.isPresent() == automation, "initial inventory access " + block);
                var retained = side.resolve().orElse(null);
                var goods = new ItemStack(Items.IRON_INGOT, 13);
                if (host instanceof PneumaticStorageExporterBlockEntity exporter) {
                    exporter.getItems().setStackInSlot(9, goods.copy());
                }
                host.onChunkUnloaded();
                require(!internal.isPresent() && !side.isPresent() && !host.getCapability(items, null).isPresent(),
                        "unloading invalidates the old views " + block);
                host.reviveCaps();
                host.onLoad();
                var renewed = host.getCapability(items, Direction.UP);
                require(host.getCapability(items, null).isPresent() && renewed.isPresent() == automation,
                        "a revived host reopens only its legitimate inventories " + block);
                if (host instanceof PneumaticStorageImporterBlockEntity importer) {
                    require(ItemStack.matches(retained.insertItem(0, goods.copy(), false), goods)
                                    && importer.getItems().getStackInSlot(0).isEmpty()
                                    && renewed.orElseThrow(AssertionError::new).insertItem(0, goods.copy(), false).isEmpty()
                                    && ItemStack.matches(importer.getItems().getStackInSlot(0), goods),
                            "only the new importer view may insert after revival");
                    importer.getItems().setStackInSlot(0, ItemStack.EMPTY);
                } else if (host instanceof PneumaticStorageExporterBlockEntity) {
                    require(retained.extractItem(0, 13, false).isEmpty()
                                    && ItemStack.matches(renewed.orElseThrow(AssertionError::new).extractItem(0, 13, false), goods)
                                    && renewed.orElseThrow(AssertionError::new).extractItem(0, 13, false).isEmpty(),
                            "only the new exporter view may claim stock, once");
                }
            } finally {
                level.removeBlock(pos, false);
            }
        }
        helper.succeed();
    }

    private static void tickCacheHost(net.minecraft.world.level.block.entity.BlockEntity host) {
        var level = host.getLevel();
        var pos = host.getBlockPos();
        var state = host.getBlockState();
        if (host instanceof PneumaticStorageAccessBlockEntity access)
            PneumaticStorageAccessBlockEntity.serverTick(level, pos, state, access);
        else if (host instanceof PneumaticStorageImporterBlockEntity importer)
            PneumaticStorageImporterBlockEntity.serverTick(level, pos, state, importer);
        else PneumaticStorageExporterBlockEntity.serverTick(level, pos, state, (PneumaticStorageExporterBlockEntity) host);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pneumaticStorageCompletion")
    public static void pneumaticExporterRorBooleanAliasesUseSharedSourceParser(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(6, 2, 2));
        level.setBlock(pos, ModBlocks.PNEUMATIC_STORAGE_EXPORTER.get().defaultBlockState(), Block.UPDATE_ALL);
        var exporter = (PneumaticStorageExporterBlockEntity) level.getBlockEntity(pos);
        try {
            for (String input : new String[] {"1", "true", "on", "TrUe", "ON", "0", "false", "off", "FaLsE", "OFF"}) {
                boolean expected = input.equals("1") || input.equalsIgnoreCase("true") || input.equalsIgnoreCase("on");
                require(RORInteractive.parseBool(input) == expected
                                && com.hbm.ntm.api.redstoneoverradio.IRORInteractive.parseBool(input) == expected
                                && api.hbm.redstoneoverradio.IRORInteractive.parseBool(input) == expected,
                        "all three RoR API surfaces preserve source case-insensitive boolean aliases");
                exporter.runRORFunction(RORInteractive.PREFIX_FUNCTION + "setcontinuous", new String[] {input});
                require(exporter.isContinuousRequest() == expected, "Exporter uses the shared parser for every documented boolean spelling");
            }
            for (String input : new String[] {"", "yes", "2", " on "}) {
                try {
                    exporter.runRORFunction(RORInteractive.PREFIX_FUNCTION + "setcontinuous", new String[] {input});
                    throw new AssertionError("invalid source boolean must fail rather than silently retaining state");
                } catch (com.hbm.ntm.api.redstoneoverradio.RORFunctionException expected) {
                    require(RORInteractive.EX_FORMAT.equals(expected.getMessage()) && !exporter.isContinuousRequest(),
                            "invalid request reports the source format error without altering the previous state");
                }
            }
        } finally {
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "pneumaticStorageCompletion", timeoutTicks = 40)
    public static void pneumaticStorageTilePortsBridgeAirAndRetireOnUnloadOutsideLegacyCadence(GameTestHelper helper) {
        var level = helper.getLevel();
        boolean[] ran = {false};
        helper.onEachTick(() -> {
            if (ran[0] || level.getGameTime() % 10L == 0L) return;
            ran[0] = true;
            int index = 0;
            for (var block : java.util.List.of(ModBlocks.PNEUMATIC_STORAGE_MONO.get(), ModBlocks.PNEUMATIC_STORAGE_CLUTTER.get())) {
                BlockPos pos = helper.absolutePos(new BlockPos(176200 + index++ * 32, 200, 160000));
                level.getChunkAt(pos);
                for (var side : net.minecraft.core.Direction.values()) {
                    level.getChunkAt(pos.relative(side));
                    level.setBlock(pos.relative(side), ModBlocks.FLUID_DUCT_NEO.get().defaultBlockState(), Block.UPDATE_ALL);
                    var pipe = (com.hbm.ntm.blockentity.FluidPipeBlockEntity) level.getBlockEntity(pos.relative(side));
                    pipe.setFluidType(com.hbm.ntm.fluid.HbmFluids.AIR);
                    com.hbm.ntm.blockentity.FluidPipeBlockEntity.serverTick(level, pipe.getBlockPos(), pipe.getBlockState(), pipe);
                }
                level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
                var storage = (com.hbm.ntm.blockentity.HbmFluidNetworkBlockEntity) level.getBlockEntity(pos);
                try {
                    for (int warm = 0; warm < 4; warm++) {
                        if (storage instanceof PneumaticStorageMonoBlockEntity mono)
                            PneumaticStorageMonoBlockEntity.serverTick(level, pos, mono.getBlockState(), mono);
                        else PneumaticStorageClutterBlockEntity.serverTick(level, pos, storage.getBlockState(), (PneumaticStorageClutterBlockEntity) storage);
                        com.hbm.ntm.fluid.HbmFluidNodespace.tick(level);
                    }
                    var node = com.hbm.ntm.fluid.HbmFluidNodespace.getNode(level, pos, com.hbm.ntm.fluid.HbmFluids.AIR);
                    require(node != null && node.getConnections().size() == 6, "latest storage source creates the actual all-around AIR TilePort");
                    for (var side : net.minecraft.core.Direction.values()) {
                        var pipe = (com.hbm.ntm.blockentity.FluidPipeBlockEntity) level.getBlockEntity(pos.relative(side));
                        require(node.getFluidNet() == pipe.getFluidNet(), "one source TilePort joins all six actual AIR ducts");
                    }
                    require(com.hbm.ntm.fluid.HbmFluidNodespace.getNetworkReceiverCount(level, pos, com.hbm.ntm.fluid.HbmFluids.AIR) == 1,
                            "empty storage is registered exactly once outside the old ten-tick subscription boundary");
                    storage.onChunkUnloaded();
                    require(node.isExpired() && com.hbm.ntm.fluid.HbmFluidNodespace.getNode(level, pos, com.hbm.ntm.fluid.HbmFluids.AIR) == null,
                            "storage unload disables the AIR TilePort");
                    storage.onLoad();
                    require(com.hbm.ntm.fluid.HbmFluidNodespace.getNode(level, pos, com.hbm.ntm.fluid.HbmFluids.AIR) != null,
                            "storage load restores the source AIR node");
                } finally {
                    level.removeBlock(pos, false);
                    for (var side : net.minecraft.core.Direction.values()) level.removeBlock(pos.relative(side), false);
                }
            }
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "pneumaticStorageCompletion")
    public static void pneumaticClutterHarvestPreservesOrEjectsContentsFromCurrentLootTable(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = new FakePlayer(level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "PsnHarvest"));
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        var tileDropsRule = level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOBLOCKDROPS);
        boolean previousTileDrops = tileDropsRule.get();
        BlockPos pos = helper.absolutePos(new BlockPos(12, 3, 12));
        level.getChunkAt(pos);
        var area = new net.minecraft.world.phys.AABB(pos).inflate(3);
        try (var configScope = new ParityRepairGameTests.CommonConfigScope()) {
            for (boolean tileDrops : new boolean[] {true, false})
                    for (boolean keep : new boolean[] {true, false})
                            for (boolean oversized : new boolean[] {false, true}) {
                tileDropsRule.set(tileDrops, level.getServer());
                com.hbm.ntm.config.ServerConfig.CRATE_KEEP_CONTENTS.set(keep);
                player.setPos(pos.getX() + 2.5D, pos.getY(), pos.getZ() + 0.5D);
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                        new ItemStack(Items.DIAMOND_PICKAXE));
                level.setBlock(pos, ModBlocks.PNEUMATIC_STORAGE_CLUTTER.get().defaultBlockState(), Block.UPDATE_ALL);
                var storage = (PneumaticStorageClutterBlockEntity) level.getBlockEntity(pos);
                ItemStack content = new ItemStack(Items.DIAMOND, 23);
                if (oversized) {
                    byte[] payload = new byte[9000];
                    new java.util.Random(12345).nextBytes(payload);
                    content.getOrCreateTag().putByteArray("payload", payload);
                }
                storage.getItems().setStackInSlot(0, content.copy());
                require(storage.hasOversizedDrop() == oversized, "compressed NBT limit distinguishes real large and small payloads");
                boolean preserve = keep && !oversized;
                require(player.gameMode.destroyBlock(pos), "FakePlayer harvests clutter through the real game mode");
                var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area);
                int blocks = drops.stream().filter(drop -> drop.getItem().is(ModBlocks.PNEUMATIC_STORAGE_CLUTTER.get().asItem()))
                        .mapToInt(drop -> drop.getItem().getCount()).sum();
                int loose = drops.stream().filter(drop -> ItemStack.isSameItemSameTags(drop.getItem(), content))
                        .mapToInt(drop -> drop.getItem().getCount()).sum();
                require(blocks == 1 && loose == (preserve ? 0 : 23),
                        "actual player removal emits source block and exact loose remainder without duplicate stock"
                                + "; keep=" + keep + ", oversized=" + oversized + ", blocks=" + blocks + ", loose=" + loose
                                + ", doTileDrops=" + tileDrops);
                var blockDrop = drops.stream().filter(drop -> drop.getItem().is(ModBlocks.PNEUMATIC_STORAGE_CLUTTER.get().asItem()))
                        .findFirst().orElseThrow().getItem();
                if (preserve) {
                    require(blockDrop.hasTag() && ItemStack.matches(ItemStack.of(blockDrop.getTag().getCompound("slot0")), content),
                            "preserved block payload keeps the entire occupied slot");
                } else {
                    require(!blockDrop.hasTag(), "ejected stock must never also be present in the block item");
                }
                drops.forEach(net.minecraft.world.entity.Entity::discard);
            }
        } finally {
            tileDropsRule.set(previousTileDrops, level.getServer());
            if (level.getBlockEntity(pos) instanceof PneumaticStorageClutterBlockEntity storage) storage.clearForRemoval();
            level.removeBlock(pos, false);
            level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area).forEach(net.minecraft.world.entity.Entity::discard);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pneumaticStorageCompletion")
    public static void pneumaticMonoRealHarvestKeepsOnlyOccupiedFilterState(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = new FakePlayer(level, new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "PsnHarvest"));
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        BlockPos pos = helper.absolutePos(new BlockPos(8, 2, 8));
        var area = new net.minecraft.world.phys.AABB(pos).inflate(3);
        try {
            player.setPos(pos.getX() + 2.5D, pos.getY(), pos.getZ() + 0.5D);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            level.setBlock(pos, ModBlocks.PNEUMATIC_STORAGE_MONO.get().defaultBlockState(), Block.UPDATE_ALL);
            require(player.gameMode.destroyBlock(pos), "wrong tool still removes the source block through game mode");
            require(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area).stream()
                            .noneMatch(entity -> entity.getItem().is(ModBlocks.PNEUMATIC_STORAGE_MONO.get().asItem())),
                    "wrong-tool removal follows requiresCorrectToolForDrops and emits no Mono item");
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
            level.setBlock(pos, ModBlocks.PNEUMATIC_STORAGE_MONO.get().defaultBlockState(), Block.UPDATE_ALL);
            var mono = (PneumaticStorageMonoBlockEntity) level.getBlockEntity(pos);
            require(player.gameMode.destroyBlock(pos), "real survival Mono harvest succeeds with the source tool");
            var emptyDrop = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area).stream()
                    .filter(entity -> entity.getItem().is(ModBlocks.PNEUMATIC_STORAGE_MONO.get().asItem())).findFirst().orElseThrow();
            require(!emptyDrop.getItem().hasTag(), "empty Mono filter slots do not write extra amount or empty-item NBT");
            emptyDrop.discard();

            level.setBlock(pos, ModBlocks.PNEUMATIC_STORAGE_MONO.get().defaultBlockState(), Block.UPDATE_ALL);
            mono = (PneumaticStorageMonoBlockEntity) level.getBlockEntity(pos);
            ItemStack filter = new ItemStack(Items.IRON_INGOT);
            filter.getOrCreateTag().putString("mono", "occupied");
            mono.getFilters().setStackInSlot(0, filter.copy());
            mono.addItem(0, 321);
            require(player.gameMode.destroyBlock(pos), "real survival Mono harvest succeeds with populated state");
            var populated = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area).stream()
                    .filter(entity -> entity.getItem().is(ModBlocks.PNEUMATIC_STORAGE_MONO.get().asItem())).findFirst().orElseThrow();
            ItemStack blockDrop = populated.getItem();
            require(blockDrop.hasTag() && blockDrop.getTag().contains("slot0")
                            && blockDrop.getTag().getInt("amount0") == 321,
                    "occupied Mono drop preserves filter and amount exactly");
            populated.discard();

            level.setBlock(pos, ModBlocks.PNEUMATIC_STORAGE_MONO.get().defaultBlockState(), Block.UPDATE_ALL);
            player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
            require(player.gameMode.destroyBlock(pos), "real creative Mono removal succeeds");
            require(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area).stream()
                            .noneMatch(entity -> entity.getItem().is(ModBlocks.PNEUMATIC_STORAGE_MONO.get().asItem())),
                    "creative Mono removal creates no populated or empty block item");
        } finally {
            level.removeBlock(pos, false);
            level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area).forEach(net.minecraft.world.entity.Entity::discard);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pneumaticStorageCompletion")
    public static void pneumaticCopiedFiltersRespectStockAndInventoryBoundaries(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        BlockPos monoPos = helper.absolutePos(new BlockPos(2, 2, 2));
        BlockPos exporterPos = monoPos.east(2);
        level.setBlock(monoPos, ModBlocks.PNEUMATIC_STORAGE_MONO.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(exporterPos, ModBlocks.PNEUMATIC_STORAGE_EXPORTER.get().defaultBlockState(), Block.UPDATE_ALL);
        var mono = (PneumaticStorageMonoBlockEntity) level.getBlockEntity(monoPos);
        var exporter = (PneumaticStorageExporterBlockEntity) level.getBlockEntity(exporterPos);
        try {
            ItemStack original = new ItemStack(Items.IRON_INGOT);
            original.getOrCreateTag().putString("identity", "stocked");
            mono.getFilters().setStackInSlot(0, original.copy());
            require(mono.addItem(0, 1234) == 0, "prepare real bulk stock");
            exporter.getItems().setStackInSlot(9, new ItemStack(Items.DIAMOND, 7));
            CompoundTag settings = new CompoundTag();
            ListTag copied = new ListTag();
            for (int slot : new int[] {0, 1, -1, 3, 9, 17, 127}) {
                var entry = new ItemStack(Items.GOLD_INGOT).save(new CompoundTag());
                entry.putByte("slot", (byte) slot);
                copied.add(entry);
            }
            settings.put("items", copied);
            mono.pasteSettings(settings, 0, level, player, monoPos);
            exporter.pasteSettings(settings, 0, level, player, exporterPos);
            require(ItemStack.matches(original, mono.getFilters().getStackInSlot(0)) && mono.getAmount(0) == 1234,
                    "copy tool cannot redefine an occupied Mono type or transmute its stock");
            require(mono.getFilters().getStackInSlot(1).is(Items.GOLD_INGOT) && mono.getAmount(1) == 0
                            && mono.getFilters().getStackInSlot(2).isEmpty(),
                    "valid empty filter is copied while sparse absent slots and bulk quantities stay intact");
            require(exporter.getItems().getStackInSlot(9).is(Items.DIAMOND)
                            && exporter.getItems().getStackInSlot(9).getCount() == 7
                            && exporter.getItems().getStackInSlot(17).isEmpty(),
                    "out-of-range copied filter indices never write Exporter real output inventory");
            require(mono.useUpItem(0, 1234) == 0, "drain original bulk stock");
            mono.pasteSettings(settings, 0, level, player, monoPos);
            require(mono.getFilters().getStackInSlot(0).is(Items.GOLD_INGOT) && mono.getAmount(0) == 0,
                    "the same type may be redefined once all stock is removed");

            var manualPattern = new ItemStack(Items.EMERALD, 17);
            manualPattern.getOrCreateTag().putString("copy", "cross-machine");
            var entry = manualPattern.save(new CompoundTag());
            var bySlot = new ListTag();
            bySlot.add(entry);
            settings.put("items", bySlot);
            entry.putLong("slot", (1L << 32) + 2);
            mono.pasteSettings(settings, 0, level, player, monoPos);
            exporter.pasteSettings(settings, 0, level, player, exporterPos);
            entry.putDouble("slot", 2.25);
            mono.pasteSettings(settings, 0, level, player, monoPos);
            exporter.pasteSettings(settings, 0, level, player, exporterPos);
            entry.putByte("slot", (byte) 2);
            mono.pasteSettings(settings, 1, level, player, monoPos);
            exporter.pasteSettings(settings, 1, level, player, exporterPos);
            require(mono.getFilters().getStackInSlot(2).isEmpty() && exporter.getItems().getStackInSlot(2).isEmpty(),
                    "oversized and fractional slot numbers and absent copy pages are not truncated to valid templates");
            exporter.pasteSettings(settings, 0, level, player, exporterPos);
            var exported = exporter.getSettings(level, exporterPos);
            var templates = exported.getList("items", net.minecraft.nbt.Tag.TAG_COMPOUND);
            require(templates.size() == 4 && templates.stream().allMatch(raw -> ((CompoundTag) raw).getInt("slot") < 9)
                            && ItemStack.matches(exporter.getItems().getStackInSlot(2), manualPattern),
                    "exported settings contain four filtered slots, never the real diamond output");
            mono.pasteSettings(exported, 0, level, player, monoPos);
            require(ItemStack.matches(mono.getFilters().getStackInSlot(2), manualPattern.copyWithCount(1))
                            && mono.getAmount(2) == 0 && exporter.getItems().getStackInSlot(9).getCount() == 7,
                    "cross-machine copy preserves the template identity without turning a request count into stock");
        } finally {
            mono.clearForRemoval();
            for (int slot = 0; slot < 18; slot++) exporter.getItems().setStackInSlot(slot, ItemStack.EMPTY);
            level.removeBlock(monoPos, false);
            level.removeBlock(exporterPos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "pneumaticStorageCompletion")
    public static void pneumaticStockedStoragesRejoinExistingCachesWithoutAirReset(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos accessPos = helper.absolutePos(new BlockPos(176000, 200, 160000));
        BlockPos clutterPos = accessPos.east();
        BlockPos monoPos = accessPos.south();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.getChunkAt(accessPos.offset(x * 16, 0, z * 16));
        for (BlockPos clear : BlockPos.betweenClosed(accessPos.offset(-2, -2, -2), accessPos.offset(3, 2, 3)))
            level.setBlock(clear, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(accessPos, ModBlocks.PNEUMATIC_STORAGE_ACCESS.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(clutterPos, ModBlocks.PNEUMATIC_STORAGE_CLUTTER.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(monoPos, ModBlocks.PNEUMATIC_STORAGE_MONO.get().defaultBlockState(), Block.UPDATE_ALL);
        var access = (PneumaticStorageAccessBlockEntity) level.getBlockEntity(accessPos);
        var clutter = (PneumaticStorageClutterBlockEntity) level.getBlockEntity(clutterPos);
        var mono = (PneumaticStorageMonoBlockEntity) level.getBlockEntity(monoPos);
        clutter.getItems().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 23));
        mono.getFilters().setStackInSlot(0, new ItemStack(Items.GOLD_INGOT));
        mono.addItem(0, 1234);
        clutter.compair().setFill(4000);
        mono.compair().setFill(4000);
        try {
            for (int phase = 0; phase < 3; phase++) {
                for (int warm = 0; warm < 5; warm++) {
                    // Cache first deliberately exercises the newly added storage notification.
                    PneumaticStorageAccessBlockEntity.serverTick(level, accessPos, access.getBlockState(), access);
                    PneumaticNodespace.tick(level);
                    PneumaticStorageClutterBlockEntity.serverTick(level, clutterPos, clutter.getBlockState(), clutter);
                    PneumaticStorageMonoBlockEntity.serverTick(level, monoPos, mono.getBlockState(), mono);
                    PneumaticNodespace.tick(level);
                }
                var cache = access.getCache();
                require(cache != null && !cache.hasExpired(), "Access holds a live cache after network registration");
                var iron = cache.getCacheSlots().get(com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticStackCache.StackIdentity.of(new ItemStack(Items.IRON_INGOT)));
                var gold = cache.getCacheSlots().get(com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticStackCache.StackIdentity.of(new ItemStack(Items.GOLD_INGOT)));
                require(iron != null && iron.getStackSize() == 23 && gold != null && gold.getStackSize() == 1234,
                        "each stocked provider rejoins once with exact totals and no air availability reset (phase " + phase + ")");
                require(clutter.compair().getFill() > 0 && mono.compair().getFill() > 0,
                        "the restoration keeps continuous air availability");
                if (phase == 0) {
                    PneumaticNodespace.destroyNode(level, accessPos);
                } else if (phase == 1) {
                    clutter.onChunkUnloaded();
                    mono.onChunkUnloaded();
                    require(cache.getCacheSlots().values().stream().allMatch(slot -> slot.getStackSize() == 0),
                            "storage unload lifecycle detaches every old stock projection");
                    clutter.onLoad();
                    mono.onLoad();
                }
            }
        } finally {
            clutter.clearForRemoval();
            mono.clearForRemoval();
            level.removeBlock(accessPos, false);
            level.removeBlock(clutterPos, false);
            level.removeBlock(monoPos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pneumaticStorageCompletion")
    public static void pneumaticClutterLongRequestsReturnExactUnacceptedRemainders(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        level.setBlock(pos, ModBlocks.PNEUMATIC_STORAGE_CLUTTER.get().defaultBlockState(), Block.UPDATE_ALL);
        var storage = (PneumaticStorageClutterBlockEntity) level.getBlockEntity(pos);
        try {
            ItemStack identity = new ItemStack(Items.DIAMOND);
            identity.getOrCreateTag().putString("contract", "long-remainder");
            for (long requested : new long[] {1, 64, 65, (long) Integer.MAX_VALUE + 100, Long.MAX_VALUE}) {
                storage.getItems().setStackInSlot(0, ItemStack.EMPTY);
                long remainder = storage.setupType(0, identity, requested);
                long accepted = Math.min(64L, requested);
                require(remainder == requested - accepted && storage.getAmountAt(0) == accepted,
                        "setupType preserves the original long request minus actual slot additions");
                require(ItemStack.isSameItemSameTags(identity, storage.getSlotAt(0)), "setupType retains full item identity");
                storage.getItems().setStackInSlot(0, identity.copyWithCount(60));
                remainder = storage.addItem(0, requested);
                accepted = Math.min(4L, requested);
                require(remainder == requested - accepted && storage.getAmountAt(0) == 60L + accepted,
                        "addItem preserves long remainder when joining a nearly full stack");
                remainder = storage.useUpItem(0, requested);
                long removed = Math.min(requested, 60L + accepted);
                require(remainder == requested - removed && storage.getAmountAt(0) == 60L + accepted - removed,
                        "useUpItem keeps the same long accounting contract");
            }
        } finally {
            storage.clearForRemoval();
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pneumaticStorageCompletion")
    public static void pneumaticExporterCopiesSparseManualFiltersWithoutStockOrRorControls(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        BlockPos sourcePos = helper.absolutePos(new BlockPos(3, 2, 3));
        BlockPos targetPos = sourcePos.east(2);
        level.setBlock(sourcePos, ModBlocks.PNEUMATIC_STORAGE_EXPORTER.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(targetPos, ModBlocks.PNEUMATIC_STORAGE_EXPORTER.get().defaultBlockState(), Block.UPDATE_ALL);
        var source = (PneumaticStorageExporterBlockEntity) level.getBlockEntity(sourcePos);
        var target = (PneumaticStorageExporterBlockEntity) level.getBlockEntity(targetPos);
        try {
            var filter = new ItemStack(Items.IRON_INGOT, 17);
            filter.getOrCreateTag().putString("manual", "prototype");
            source.getItems().setStackInSlot(2, filter.copy());
            source.getItems().setStackInSlot(8, new ItemStack(Items.GOLD_INGOT, 31));
            target.getItems().setStackInSlot(0, new ItemStack(Items.EMERALD, 5));
            target.getItems().setStackInSlot(11, new ItemStack(Items.DIAMOND, 7));
            CompoundTag config = target.saveWithoutMetadata();
            config.putBoolean("continuousRequest", true);
            config.putBoolean("rorConfiguredMode", true);
            config.putInt("requestMode", 2);
            ItemStack rorFilter = new ItemStack(Items.REDSTONE, 13);
            config.getCompound("rorFilters").put("filter_4", rorFilter.save(new CompoundTag()));
            target.load(config);
            require(source.infoForDisplay(level, sourcePos).size() == 1,
                    "source IControlReceiverFilter exposes its filter copy option");
            CompoundTag copied = source.getSettings(level, sourcePos);
            target.pasteSettings(copied, 0, level, player, targetPos);
            require(ItemStack.matches(filter, target.getItems().getStackInSlot(2))
                            && target.getItems().getStackInSlot(8).getCount() == 31,
                    "sparse copying preserves manual filter slot, count and NBT");
            require(target.getItems().getStackInSlot(0).is(Items.EMERALD)
                            && target.getItems().getStackInSlot(11).is(Items.DIAMOND)
                            && target.getItems().getStackInSlot(11).getCount() == 7,
                    "absent filters stay untouched and real output stock never participates in copying");
            require(target.isContinuousRequest() && target.isRorConfiguredMode() && target.getRequestMode() == 2,
                    "filter-only copying preserves target request and modern protected RoR settings");
            var snapshot = target.getUpdateTag();
            require(!snapshot.contains("Items") && !snapshot.contains("slotDelay")
                            && target.getUpdatePacket() != null,
                    "standard chunk snapshot contains UI controls rather than inventories or request timers");
            var client = new PneumaticStorageExporterBlockEntity(targetPos, target.getBlockState());
            client.getItems().setStackInSlot(11, new ItemStack(Items.STICK, 3));
            client.handleUpdateTag(snapshot);
            require(client.isContinuousRequest() && client.isRorConfiguredMode() && client.getRequestMode() == 2
                            && ItemStack.matches(rorFilter, client.getRorFilter(4)),
                    "fresh chunk receiver restores RoR tooltip filters and controls before any user click");
            require(client.getItems().getStackInSlot(11).is(Items.STICK)
                            && client.getItems().getStackInSlot(11).getCount() == 3,
                    "chunk control snapshots do not replace independently synchronized menu stock");
            client.onDataPacket(null, target.getUpdatePacket());
            require(client.isContinuousRequest() && client.isRorConfiguredMode() && client.getRequestMode() == 2
                            && ItemStack.matches(rorFilter, client.getRorFilter(4))
                            && client.getItems().getStackInSlot(11).is(Items.STICK)
                            && client.getItems().getStackInSlot(11).getCount() == 3,
                    "actual partial update packet routes through control decoding without loading inventories");
            var mono = new PneumaticStorageMonoBlockEntity(sourcePos, ModBlocks.PNEUMATIC_STORAGE_MONO.get().defaultBlockState());
            require(mono.infoForDisplay(level, sourcePos).size() == 1, "mono retains the same source filter copy option");
        } finally {
            for (int slot = 0; slot < 18; slot++) {
                source.getItems().setStackInSlot(slot, ItemStack.EMPTY);
                target.getItems().setStackInSlot(slot, ItemStack.EMPTY);
            }
            level.removeBlock(sourcePos, false);
            level.removeBlock(targetPos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "pneumaticStorageCompletion")
    public static void pneumaticImporterMenuKeepsSourceMachineUseDistance(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.getMinecraft(level);
        Vec3 previous = player.position();
        BlockPos pos = helper.absolutePos(new BlockPos(4, 2, 4));
        level.setBlock(pos, ModBlocks.PNEUMATIC_STORAGE_IMPORTER.get().defaultBlockState(), Block.UPDATE_ALL);
        var importer = (PneumaticStorageImporterBlockEntity) level.getBlockEntity(pos);
        var menu = new PneumaticStorageImporterMenu(1, player.getInventory(), importer);
        try {
            player.setPos(Vec3.atCenterOf(pos).add(10, 0, 0));
            require(menu.stillValid(player), "importer uses source machine 128 squared distance, allowing ten blocks");
            player.setPos(Vec3.atCenterOf(pos).add(12, 0, 0));
            require(!menu.stillValid(player), "importer menu rejects distance above the source limit");
            player.setPos(Vec3.atCenterOf(pos));
            level.removeBlock(pos, false);
            require(!menu.stillValid(player), "retired importer cannot keep its old menu alive");
        } finally {
            level.removeBlock(pos, false);
            player.setPos(previous);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "energy_workspace", batch = "pneumaticStorageCompletion")
    public static void pneumaticExporterRorDecodesLegacyWandMetadataForFiltersAndAvailability(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(168000, 200, 160000));
        BlockPos storagePos = pos.east();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) level.getChunkAt(pos.offset(x * 16, 0, z * 16));
        for (BlockPos clear : BlockPos.betweenClosed(pos.offset(-2, -2, -2), pos.offset(3, 2, 2)))
            level.setBlock(clear, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(pos, ModBlocks.PNEUMATIC_STORAGE_EXPORTER.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(storagePos, ModBlocks.PNEUMATIC_STORAGE_CLUTTER.get().defaultBlockState(), Block.UPDATE_ALL);
        var exporter = (PneumaticStorageExporterBlockEntity) level.getBlockEntity(pos);
        var storage = (PneumaticStorageClutterBlockEntity) level.getBlockEntity(storagePos);
        storage.compair().setFill(4000);
        try {
            for (int warm = 0; warm < 3; warm++) {
                PneumaticStorageClutterBlockEntity.serverTick(level, storagePos, storage.getBlockState(), storage);
                PneumaticStorageExporterBlockEntity.serverTick(level, pos, exporter.getBlockState(), exporter);
                PneumaticNodespace.tick(level);
            }
            var wand = ModItems.CONVEYOR_WAND.get();
            storage.getItems().setStackInSlot(0, ConveyorWandItem.createStack(wand, ConveyorWandType.DOUBLE, 6));
            storage.getItems().setStackInSlot(1, ConveyorWandItem.createStack(wand, ConveyorWandType.REGULAR, 19));
            storage.updateMonitors();
            String runtimeId = Integer.toString(BuiltInRegistries.ITEM.getId(wand));
            String doubleMeta = Integer.toString(ConveyorWandType.DOUBLE.ordinal());
            exporter.runRORFunction(RORInteractive.PREFIX_FUNCTION + "setfilter",
                    new String[] {"1", runtimeId, doubleMeta, "3"});
            require(ConveyorWandItem.getType(exporter.getRorFilter(0)) == ConveyorWandType.DOUBLE
                            && exporter.getRorFilter(0).getCount() == 3,
                    "RoR numeric-ID metadata decodes the actual DOUBLE carrier rather than setting Damage");
            var config = exporter.saveWithoutMetadata();
            config.putBoolean("rorConfiguredMode", true);
            exporter.load(config);
            String channelName = "pneumatic-double-" + pos.asLong();
            exporter.runRORFunction(RORInteractive.PREFIX_FUNCTION + "checkavailability",
                    new String[] {runtimeId, doubleMeta, channelName});
            RTTYSystem.updateBroadcastQueue(level.getServer());
            var response = RTTYSystem.listen(level, channelName);
            require(response != null && "6".equals(response.signalString()),
                    "RoR availability decodes the same metadata and reports only DOUBLE stock through RTTY");
            exporter.runRORFunction(RORInteractive.PREFIX_FUNCTION + "requestslot", new String[] {"1"});
            var output = exporter.getItems().getStackInSlot(9);
            require(output.getCount() == 3 && ConveyorWandItem.getType(output) == ConveyorWandType.DOUBLE,
                    "RoR request consumes the requested subtype from the actual shared pneumatic cache");
            require(storage.getItems().getStackInSlot(0).getCount() == 3
                            && storage.getItems().getStackInSlot(1).getCount() == 19,
                    "DOUBLE request debits only matching stock and preserves REGULAR stock");
        } finally {
            for (int slot = 0; slot < 18; slot++) exporter.getItems().setStackInSlot(slot, ItemStack.EMPTY);
            storage.clearForRemoval();
            level.removeBlock(pos, false);
            level.removeBlock(storagePos, false);
        }
        helper.succeed();
    }

    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
