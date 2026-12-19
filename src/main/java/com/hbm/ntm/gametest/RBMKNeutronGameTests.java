package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.RBMKColumnBlock;
import com.hbm.ntm.blockentity.RBMKColumnBlockEntity;
import com.hbm.ntm.neutron.NeutronNodeWorld;
import com.hbm.ntm.neutron.RBMKControlRodPlanner;
import com.hbm.ntm.neutron.RBMKFluxReceiver;
import com.hbm.ntm.neutron.RBMKItemPlanner;
import com.hbm.ntm.neutron.RBMKNeutronHandler;
import com.hbm.ntm.neutron.RBMKStructureDimensions;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModSounds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.PlayLevelSoundEvent;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.RegistryObject;

/** Regression coverage for source-backed RBMK neutron-stream interactions. */
@PrefixGameTestTemplate(false)
public final class RBMKNeutronGameTests {
    private static final double TEST_FLUX = 100.0D;
    private static final double TEST_CONTROL_LEVEL = 0.25D;

    private RBMKNeutronGameTests() {
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkMeltdown")
    public static void dyatlovMeltsEveryConnectedColumnFromCoreAndDummy(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var player = helper.makeMockSurvivalPlayer();
        var tool = new ItemStack(com.hbm.ntm.registry.ModItems.MELTDOWN_TOOL.get());
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, tool);
        var variants = List.of(ModBlocks.RBMK_BLANK, ModBlocks.RBMK_MODERATOR, ModBlocks.RBMK_REFLECTOR,
                ModBlocks.RBMK_ROD, ModBlocks.RBMK_BOILER, ModBlocks.RBMK_CONTROL,
                ModBlocks.RBMK_ROD_REASIM, ModBlocks.RBMK_HEATER, ModBlocks.RBMK_STORAGE);
        BlockPos origin = helper.absolutePos(new BlockPos(2, 12, 2));
        for (boolean dummy : List.of(false, true)) {
            for (int i = 0; i < variants.size(); i++) {
                placeColumn(level, origin.offset(i % 3, 0, i / 3), variants.get(i));
            }
            BlockPos isolated = origin.east(4);
            placeColumn(level, isolated, ModBlocks.RBMK_BLANK);
            BlockPos clicked = dummy ? RBMKStructureDimensions.columnTop(origin) : origin;
            tool.getItem().useOn(new net.minecraft.world.item.context.UseOnContext(player,
                    net.minecraft.world.InteractionHand.MAIN_HAND,
                    new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(clicked),
                            net.minecraft.core.Direction.UP, clicked, false)));
            for (int i = 0; i < variants.size(); i++) {
                BlockPos pos = origin.offset(i % 3, 0, i / 3);
                assertTrue(level.getBlockState(pos).is(ModBlocks.PRIBRIS.get())
                                || level.getBlockState(pos).is(ModBlocks.PRIBRIS_BURNING.get()),
                        "Dyatlov must melt every connected column: dummy=" + dummy + ", pos=" + pos
                                + ", actual=" + level.getBlockState(pos));
            }
            assertTrue(level.getBlockState(isolated).is(ModBlocks.RBMK_BLANK.get()),
                    "source flood fill must not cross an air gap");
        }
        helper.succeed();
    }

    public static void register(RegisterGameTestsEvent event) {
        event.register(RBMKNeutronGameTests.class);
        event.register(RBMKFluidGameTests.class);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkMeltdown")
    public static void dyatlovFloodFillDoesNotStopAtIncompleteColumns(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(2, 12, 2));
        for (boolean incompleteOrigin : List.of(false, true)) {
            placeColumn(level, origin, ModBlocks.RBMK_BLANK);
            var middle = placeColumn(level, origin.east(), ModBlocks.RBMK_MODERATOR);
            placeColumn(level, origin.east(2), ModBlocks.RBMK_BLANK);
            com.hbm.ntm.multiblock.MultiblockHelper.withClearing(level, middle.getBlockPos(), () ->
                    level.setBlock(middle.getBlockPos().above(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL));
            assertTrue(!middle.hasOperationalLayout() && level.getBlockEntity(middle.getBlockPos()) == middle,
                    "fixture has a live RBMK core whose damaged structure cannot be repaired");
            var player = helper.makeMockSurvivalPlayer();
            var tool = new ItemStack(com.hbm.ntm.registry.ModItems.MELTDOWN_TOOL.get());
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, tool);
            BlockPos clicked = incompleteOrigin ? middle.getBlockPos() : origin;
            tool.getItem().useOn(new net.minecraft.world.item.context.UseOnContext(player,
                    net.minecraft.world.InteractionHand.MAIN_HAND,
                    new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(clicked),
                            net.minecraft.core.Direction.UP, clicked, false)));
            for (int x = 0; x < 3; x++) {
                assertTrue(level.getBlockState(origin.east(x)).is(ModBlocks.PRIBRIS.get())
                                || level.getBlockState(origin.east(x)).is(ModBlocks.PRIBRIS_BURNING.get()),
                        "legacy getFF follows adjacent RBMK cores even when a column is incomplete: x=" + x
                                + ", actual=" + level.getBlockState(origin.east(x)));
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkInventory")
    public static void nonFuelRodMenuContentsSurviveTicksAndStateSync(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = new net.minecraftforge.common.util.FakePlayer(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "rbmk_inventory"));
        int variant = 0;
        for (var block : List.of(ModBlocks.RBMK_ROD, ModBlocks.RBMK_ROD_MOD,
                ModBlocks.RBMK_ROD_REASIM, ModBlocks.RBMK_ROD_REASIM_MOD)) {
            BlockPos pos = helper.absolutePos(new BlockPos(variant++ * 3, 5, 0));
            var column = placeColumn(level, pos, block);
            var menu = new com.hbm.ntm.menu.RBMKRodMenu(1, player.getInventory(), column);
            player.containerMenu = menu;
            for (int action = 0; action < 3; action++) {
                var offered = new ItemStack(net.minecraft.world.item.Items.DIAMOND, 17);
                offered.getOrCreateTag().putString("rbmk_inventory", block.getId() + ":" + action);
                if (action == 0) {
                    menu.setCarried(offered.copy());
                    menu.clicked(0, 0, net.minecraft.world.inventory.ClickType.PICKUP, player);
                    assertTrue(menu.getCarried().isEmpty(), "ordinary click deposits the whole stack");
                } else if (action == 1) {
                    player.getInventory().setItem(9, offered.copy());
                    assertTrue(ItemStack.matches(offered, menu.quickMoveStack(player, 1)),
                            "Shift returns the original moved stack");
                    assertTrue(player.getInventory().getItem(9).isEmpty(), "Shift debits the player once");
                } else {
                    player.getInventory().setItem(0, offered.copy());
                    menu.clicked(0, 0, net.minecraft.world.inventory.ClickType.SWAP, player);
                    assertTrue(player.getInventory().getItem(0).isEmpty(), "number key debits the hotbar once");
                }
                assertTrue(ItemStack.matches(offered, menu.getSlot(0).getItem()), "menu accepts source ordinary items");
                for (int tick = 0; tick < 5; tick++) {
                    RBMKColumnBlockEntity.serverTick(level, pos, column.getBlockState(), column);
                    assertTrue(ItemStack.matches(offered, menu.getSlot(0).getItem()),
                            "non-fuel item/count/NBT must survive actual tick: " + block.getId() + "/" + action);
                }
                assertTrue(!column.hasFuelRod() && column.lastFluxQuantity() == 0,
                        "ordinary items do not become active fuel");
                var receiver = new RBMKColumnBlockEntity(pos, column.getBlockState());
                receiver.load(column.saveWithoutMetadata());
                assertTrue(ItemStack.matches(offered, ItemStack.of(receiver.saveWithoutMetadata()
                        .getCompound(RBMKColumnBlockEntity.TAG_FUEL_ROD))), "save/load preserves ordinary stack NBT");
                receiver.handleClientSyncTag(column.getClientSyncTag());
                assertTrue(ItemStack.matches(offered, ItemStack.of(receiver.saveWithoutMetadata()
                        .getCompound(RBMKColumnBlockEntity.TAG_FUEL_ROD))), "initial sync preserves ordinary stack");
                var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
                try {
                    column.serializeLegacyBufPacket(buffer);
                    receiver.deserializeLegacyBufPacket(buffer);
                    assertTrue(buffer.readableBytes() == 0, "binary state packet is fully consumed");
                    assertTrue(ItemStack.matches(offered, ItemStack.of(receiver.saveWithoutMetadata()
                            .getCompound(RBMKColumnBlockEntity.TAG_FUEL_ROD))),
                            "inactive-fuel binary sync must not erase menu inventory");
                } finally {
                    buffer.release();
                }
                menu.clicked(0, 0, net.minecraft.world.inventory.ClickType.PICKUP, player);
                assertTrue(ItemStack.matches(offered, menu.getCarried()) && menu.getSlot(0).getItem().isEmpty(),
                        "ordinary items can be retrieved intact after ticks");
                menu.setCarried(ItemStack.EMPTY);
                buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
                try {
                    column.serializeLegacyBufPacket(buffer);
                    receiver.deserializeLegacyBufPacket(buffer);
                    assertTrue(!receiver.saveWithoutMetadata().contains(RBMKColumnBlockEntity.TAG_FUEL_ROD)
                                    && buffer.readableBytes() == 0,
                            "empty inventory sync clears the previously displayed stack");
                } finally {
                    buffer.release();
                }
            }
            var merge = new ItemStack(net.minecraft.world.item.Items.DIAMOND, 3);
            merge.getOrCreateTag().putString("rbmk_inventory", block.getId() + ":partial-merge");
            menu.getSlot(0).set(merge.copyWithCount(63));
            player.getInventory().setItem(9, merge.copy());
            assertTrue(ItemStack.matches(merge, menu.quickMoveStack(player, 1)), "partial Shift returns original stack");
            assertTrue(ItemStack.matches(merge.copyWithCount(64), menu.getSlot(0).getItem())
                            && ItemStack.matches(merge.copyWithCount(2), player.getInventory().getItem(9)),
                    "partial Shift must store the debited item in the actual inventory, preserving NBT");
            RBMKColumnBlockEntity.serverTick(level, pos, column.getBlockState(), column);
            assertTrue(menu.getSlot(0).getItem().getCount() == 64, "full ordinary stack survives tick");
            menu.getSlot(0).set(ItemStack.EMPTY);
            player.getInventory().clearContent();

            var fuel = new ItemStack(com.hbm.ntm.registry.ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get());
            menu.getSlot(0).set(fuel);
            var activeState = column.saveWithoutMetadata();
            activeState.putDouble("fluxQuantity", 31.0D);
            activeState.putDouble("fluxMod", 0.5D);
            column.load(activeState);
            var beforeCapacityQuery = column.saveWithoutMetadata();
            var beforeCapacityDiagnostics = column.diagnosticData();
            assertEquals(31, beforeCapacityDiagnostics.getDouble("fluxSlow")
                    + beforeCapacityDiagnostics.getDouble("fluxFast"), "capacity fixture has pending neutron flux");
            menu.getSlot(0).getMaxStackSize(fuel);
            assertTrue(beforeCapacityQuery.equals(column.saveWithoutMetadata())
                            && beforeCapacityDiagnostics.equals(column.diagnosticData()),
                    "reading slot capacity must not mutate the fuel or its incoming neutron state");

            var dropped = merge.copyWithCount(11);
            menu.getSlot(0).set(dropped);
            RBMKColumnBlockEntity.serverTick(level, pos, column.getBlockState(), column);
            menu.removed(player);
            column.getBlockState().getBlock().playerWillDestroy(level, pos, column.getBlockState(), player);
            level.destroyBlock(pos, true);
            int recovered = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(pos).inflate(2.0D)).stream()
                    .map(net.minecraft.world.entity.item.ItemEntity::getItem)
                    .filter(stack -> ItemStack.isSameItemSameTags(stack, dropped)).mapToInt(ItemStack::getCount).sum();
            assertEquals(11, recovered, "breaking a column returns retained ordinary contents exactly once");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkInventory")
    public static void rodAutomationPreservesOccupiedOrdinaryStacksAndExactRemainders(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = helper.makeMockSurvivalPlayer();
        var capability = net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER;
        var rod = new ItemStack(com.hbm.ntm.registry.ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get());
        rod.getOrCreateTag().putString("rod", "retained");
        var pos = helper.absolutePos(new BlockPos(1, 8, 1));
        for (var block : List.of(ModBlocks.RBMK_ROD, ModBlocks.RBMK_ROD_MOD,
                ModBlocks.RBMK_ROD_REASIM, ModBlocks.RBMK_ROD_REASIM_MOD)) {
            var column = placeColumn(level, pos, block);
            var menu = new com.hbm.ntm.menu.RBMKRodMenu(1, player.getInventory(), column);
            var ordinary = new ItemStack(net.minecraft.world.item.Items.DIAMOND, 17);
            ordinary.getOrCreateTag().putString("column", block.getId().toString());
            menu.setCarried(ordinary.copy());
            menu.clicked(0, 0, net.minecraft.world.inventory.ClickType.PICKUP, player);
            var view = column.getCapability(capability, null).orElseThrow(AssertionError::new);
            for (var side : net.minecraft.core.Direction.values()) {
                assertTrue(!column.getCapability(capability, side).isPresent(), "no sided fuel-channel inventory");
            }
            assertTrue(menu.getCarried().isEmpty() && ItemStack.matches(ordinary, view.getStackInSlot(0)),
                    "manual and unsided handlers observe the same ordinary inventory");
            var simulated = view.insertItem(0, rod.copy(), true);
            var rejected = view.insertItem(0, rod.copy(), false);
            assertTrue(ItemStack.matches(rod, simulated) && ItemStack.matches(rod, rejected)
                            && ItemStack.matches(ordinary, column.fuelRod()),
                    "neither simulated nor actual insertion may overwrite an ordinary stack: " + block.getId());
            assertTrue(ItemStack.matches(ordinary.copyWithCount(1), view.extractItem(0, 1, true))
                            && ItemStack.matches(ordinary, column.fuelRod()), "extraction simulation leaves all items");
            assertTrue(ItemStack.matches(ordinary.copyWithCount(1), view.extractItem(0, 1, false))
                            && ItemStack.matches(ordinary.copyWithCount(16), menu.getSlot(0).getItem()),
                    "returning one item must debit only one item");
            column.load(column.saveWithoutMetadata());
            menu.clicked(0, 0, net.minecraft.world.inventory.ClickType.PICKUP, player);
            assertTrue(ItemStack.matches(ordinary.copyWithCount(16), menu.getCarried()) && column.fuelRod().isEmpty(),
                    "the remaining named stack survives reload and can be retrieved by hand");
            menu.setCarried(ItemStack.EMPTY);
            assertTrue(view.insertItem(0, rod.copy(), false).isEmpty() && column.hasFuelRod()
                            && ItemStack.matches(rod, view.extractItem(0, 1, false)) && !column.hasFuelRod(),
                    "empty unsided slot still accepts and returns a real rod exactly once");
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkInventory")
    public static void storageCraneRejectsOrdinaryStacksWithoutTakingOwnership(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = helper.makeMockSurvivalPlayer();
        var pos = helper.absolutePos(new BlockPos(1, 8, 1));
        var storage = placeColumn(level, pos, ModBlocks.RBMK_STORAGE);
        var menu = new com.hbm.ntm.menu.RBMKStorageMenu(1, player.getInventory(), storage);
        var ordinary = new ItemStack(net.minecraft.world.item.Items.DIAMOND, 17);
        ordinary.getOrCreateTag().putString("storage", "manual");
        menu.setCarried(ordinary.copy());
        menu.clicked(0, 0, net.minecraft.world.inventory.ClickType.PICKUP, player);
        assertTrue(menu.getCarried().isEmpty() && ItemStack.matches(ordinary, storage.storageItems().getStackInSlot(0)),
                "queue head accepts ordinary manual items");
        assertTrue(!storage.canCraneUnload() && !storage.canUnload() && !storage.canUnloadStorageRod()
                        && storage.provideNext().isEmpty() && storage.provideNextStorageRod().isEmpty()
                        && storage.craneUnload().isEmpty(), "crane cannot take ordinary items that it cannot put back");
        storage.unload();
        storage.unloadStorageRod();
        assertTrue(!storage.loadStorageRod(ordinary) && !storage.craneLoad(ordinary)
                        && storage.storageItems().getStackInSlot(11).isEmpty(),
                "all storage crane entries keep the existing fuel-only contract");
        menu.clicked(0, 0, net.minecraft.world.inventory.ClickType.PICKUP, player);
        assertTrue(ItemStack.matches(ordinary, menu.getCarried()), "manual withdrawal still returns the exact stack");
        var rod = new ItemStack(com.hbm.ntm.registry.ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get());
        rod.getOrCreateTag().putString("storage", "rod");
        menu.getSlot(0).set(rod.copy());
        assertTrue(storage.canCraneUnload() && ItemStack.matches(rod, storage.craneUnload())
                        && storage.craneUnload().isEmpty() && storage.craneLoad(rod)
                        && ItemStack.matches(rod, storage.storageItems().getStackInSlot(11)),
                "real rods still move from slot 0 to slot 11 with one owner");
        level.removeBlock(pos, false);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkSavedInventory")
    public static void storageRestoresForgeSlotsWithoutOverridingCurrentListsOrOtherColumns(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 8, 1));
        var storage = placeColumn(level, pos, ModBlocks.RBMK_STORAGE);
        var legacy = new net.minecraftforge.items.ItemStackHandler(12);
        var ordinary = new ItemStack(net.minecraft.world.item.Items.DIAMOND, 17);
        ordinary.getOrCreateTag().putString("storage_owner", "forge");
        legacy.setStackInSlot(7, ordinary.copy());
        var forge = legacy.serializeNBT();
        storage.load(forge);
        assertTrue(ItemStack.matches(ordinary, storage.storageItems().getStackInSlot(7)),
                "restore the original slot, count and tags from Forge Items/Slot");
        var converted = storage.saveWithoutMetadata();
        storage.load(converted);
        assertTrue(ItemStack.matches(ordinary, storage.storageItems().getStackInSlot(7)),
                "a migrated stack survives the existing lowercase save format");
        var current = ordinary.copyWithCount(5);
        current.getOrCreateTag().putString("storage_owner", "current");
        var lists = new net.minecraftforge.items.ItemStackHandler(12);
        lists.setStackInSlot(2, current.copy());
        var both = forge.copy();
        both.put("items", com.hbm.ntm.util.HbmItemStackUtil.saveSlottedItems(lists, "slot"));
        storage.load(both);
        assertTrue(ItemStack.matches(current, storage.storageItems().getStackInSlot(2))
                        && storage.storageItems().getStackInSlot(7).isEmpty(),
                "a current list wins as a whole and cannot merge stale Forge stacks");
        for (var kind : List.of(ModBlocks.RBMK_ROD, ModBlocks.RBMK_HEATER, ModBlocks.RBMK_OUTGASSER)) {
            var other = RBMKColumnBlockEntity.create(pos, kind.get().defaultBlockState());
            for (var data : List.of(forge, both)) {
                other.load(data);
                assertTrue(other.storageItems().getStackInSlot(2).isEmpty()
                                && other.storageItems().getStackInSlot(7).isEmpty(),
                        "only storage owns the twelve-slot queue: " + kind.getId());
            }
        }
        both.put("items", new net.minecraft.nbt.ListTag());
        storage.load(both);
        assertTrue(storage.storageItems().getStackInSlot(2).isEmpty() && storage.storageItems().getStackInSlot(7).isEmpty(),
                "an explicitly empty current list must not resurrect an earlier Forge stack");
        storage.load(converted);
        com.hbm.ntm.multiblock.MultiblockHelper.withClearing(level, pos, () ->
                level.setBlock(pos.above(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL));
        assertTrue(!storage.hasOperationalLayout(), "broken column must not expose live inventory");
        level.removeBlock(pos, false);
        int dropped = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new net.minecraft.world.phys.AABB(pos).inflate(2D)).stream()
                .map(net.minecraft.world.entity.item.ItemEntity::getItem)
                .filter(stack -> ItemStack.isSameItemSameTags(ordinary, stack)).mapToInt(ItemStack::getCount).sum();
        assertEquals(17, dropped, "the broken core drops the recovered stack exactly once");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkSavedInventory")
    public static void craneKeepsSavedStackUntilStorageCanAcceptItWhole(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 6, 2));
        var state = ModBlocks.RBMK_CRANE_CONSOLE.get().defaultBlockState();
        RBMKConsoleGameTests.placeFormedConsole(level, pos, state);
        var crane = (com.hbm.ntm.blockentity.RBMKCraneConsoleBlockEntity) level.getBlockEntity(pos);
        var target = pos.east(12);
        for (var direction : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            level.getChunkAt(target.relative(direction, com.hbm.ntm.neutron.RBMKCranePlanner.MAX_ROOM_EXTENT - 1));
        }
        var down = crane.getClass().getDeclaredField("goesDown");
        down.setAccessible(true);
        var rods = new ItemStack(com.hbm.ntm.registry.ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get(), 2);
        rods.getOrCreateTag().putString("owner", "saved_crane");
        try {
            var channel = placeColumn(level, target, ModBlocks.RBMK_ROD);
            assertTrue(crane.setTarget(target), "bind actual crane to an empty channel");
            var saved = crane.saveWithoutMetadata();
            saved.put("held", rods.save(new net.minecraft.nbt.CompoundTag()));
            crane.load(saved);
            var sync = crane.getClientSyncTag();
            sync.putDouble("progress", 0D);
            crane.handleClientSyncTag(sync);
            down.setBoolean(crane, true);
            com.hbm.ntm.blockentity.RBMKCraneConsoleBlockEntity.serverTick(level, pos, state, crane);
            assertTrue(channel.isFuelSlotEmpty()
                            && ItemStack.matches(rods, ItemStack.of(crane.saveWithoutMetadata().getCompound("held"))),
                    "the single-rod channel must leave an oversized saved stack on the crane");
            assertTrue(!channel.canLoad(rods) && !channel.craneLoad(rods) && channel.isFuelSlotEmpty(),
                    "the direct and legacy crane interfaces reject the same stack");
            var storage = placeColumn(level, target, ModBlocks.RBMK_STORAGE);
            assertTrue(crane.setTarget(target), "bind actual crane to storage");
            sync = crane.getClientSyncTag();
            sync.putDouble("progress", 0D);
            crane.handleClientSyncTag(sync);
            down.setBoolean(crane, true);
            com.hbm.ntm.blockentity.RBMKCraneConsoleBlockEntity.serverTick(level, pos, state, crane);
            storage.load(storage.saveWithoutMetadata());
            assertTrue(ItemStack.matches(rods, storage.storageItems().getStackInSlot(11))
                            && !crane.saveWithoutMetadata().contains("held"),
                    "storage takes the whole saved stack once and retains it across reload");
        } finally {
            level.removeBlock(target, false);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkSavedInventory")
    public static void outgasserRestoresForgeItemsOnlyWhenBothNewerListsAreAbsent(GameTestHelper helper) {
        var column = RBMKColumnBlockEntity.create(BlockPos.ZERO, ModBlocks.RBMK_OUTGASSER.get().defaultBlockState());
        var legacy = new net.minecraftforge.items.ItemStackHandler(2);
        var saved = new ItemStack(net.minecraft.world.item.Items.DIAMOND, 17);
        saved.getOrCreateTag().putString("owner", "forge_output");
        legacy.setStackInSlot(1, saved.copy());
        var disk = legacy.serializeNBT();
        column.load(disk);
        assertTrue(ItemStack.matches(saved, column.outgasserItems().getStackInSlot(1))
                        && column.storageItems().getStackInSlot(1).isEmpty(),
                "the old Forge output belongs to the outgasser alone");
        column.load(column.saveWithoutMetadata());
        assertTrue(ItemStack.matches(saved, column.outgasserItems().getStackInSlot(1)),
                "the current outgasser list retains the full recovered output");
        disk.put("items", new net.minecraft.nbt.ListTag());
        column.load(disk);
        assertTrue(column.outgasserItems().getStackInSlot(1).isEmpty(), "an empty lowercase fallback suppresses Forge items");
        disk.put("items", com.hbm.ntm.util.HbmItemStackUtil.saveSlottedItems(legacy, "slot"));
        disk.put("outgasserItems", new net.minecraft.nbt.ListTag());
        column.load(disk);
        assertTrue(column.outgasserItems().getStackInSlot(1).isEmpty() && column.storageItems().getStackInSlot(1).isEmpty(),
                "an empty machine-specific list suppresses both legacy formats");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkSavedInventory")
    public static void partialShiftMarksEachMachineForSavingWithoutWaitingForTicks(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 8, 1));
        var player = helper.makeMockSurvivalPlayer();
        var inventory = player.getInventory();
        var chunk = level.getChunkAt(pos);
        var ordinary = new ItemStack(net.minecraft.world.item.Items.DIAMOND, 17);
        ordinary.getOrCreateTag().putString("owner", "partial_shift");
        var missingSaves = new java.util.ArrayList<String>();
        try {
            for (var kind : List.of(ModBlocks.RBMK_ROD, ModBlocks.RBMK_STORAGE, ModBlocks.RBMK_AUTOLOADER,
                    ModBlocks.RBMK_HEATER, ModBlocks.RBMK_OUTGASSER)) {
                net.minecraft.world.inventory.AbstractContainerMenu menu;
                int output = 0;
                if (kind == ModBlocks.RBMK_AUTOLOADER) {
                    var block = kind.get();
                    var state = block.defaultBlockState();
                    for (int i = 0; i < 9; i++) {
                        level.setBlock(pos.above(i), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                    level.setBlock(pos, state, Block.UPDATE_ALL);
                    ((com.hbm.ntm.multiblock.LegacyMultiblockPlaceable) block).completeDirectMultiblockPlacement(
                            level, pos, state, null, new ItemStack(block));
                    var loader = (com.hbm.ntm.blockentity.RBMKAutoloaderBlockEntity) level.getBlockEntity(pos);
                    menu = new com.hbm.ntm.menu.RBMKAutoloaderMenu(1, inventory, loader);
                    output = 9;
                } else {
                    var column = placeColumn(level, pos, kind);
                    menu = switch (column.kind()) {
                        case STORAGE -> new com.hbm.ntm.menu.RBMKStorageMenu(1, inventory, column);
                        case HEATER -> new com.hbm.ntm.menu.RBMKHeaterMenu(1, inventory, column);
                        case OUTGASSER -> new com.hbm.ntm.menu.RBMKOutgasserMenu(1, inventory, column);
                        default -> new com.hbm.ntm.menu.RBMKRodMenu(1, inventory, column);
                    };
                }
                menu.getSlot(output).set(ordinary.copy());
                chunk.setUnsaved(false);
                menu.clicked(output, 1, net.minecraft.world.inventory.ClickType.PICKUP, player);
                assertTrue(chunk.isUnsaved() && ItemStack.matches(ordinary.copyWithCount(9), menu.getCarried())
                                && ItemStack.matches(ordinary.copyWithCount(8), menu.getSlot(output).getItem()),
                        "right-click takes half and marks the real source: " + kind.getId());
                if (kind != ModBlocks.RBMK_AUTOLOADER) {
                    chunk.setUnsaved(false);
                    menu.clicked(output, 1, net.minecraft.world.inventory.ClickType.PICKUP, player);
                    assertTrue(chunk.isUnsaved() && ItemStack.matches(ordinary.copyWithCount(8), menu.getCarried())
                                    && ItemStack.matches(ordinary.copyWithCount(9), menu.getSlot(output).getItem()),
                            "right-click deposits one and marks the real target: " + kind.getId());
                }
                menu.setCarried(ItemStack.EMPTY);
                menu.getSlot(output).set(ordinary.copy());
                for (int slot = 0; slot < 36; slot++) {
                    inventory.setItem(slot, new ItemStack(net.minecraft.world.item.Items.STONE, 64));
                }
                inventory.setItem(8, ordinary.copyWithCount(63));
                chunk.setUnsaved(false);
                assertTrue(ItemStack.matches(ordinary, menu.quickMoveStack(player, output))
                                && ItemStack.matches(ordinary.copyWithCount(16), menu.getSlot(output).getItem())
                                && ItemStack.matches(ordinary.copyWithCount(64), inventory.getItem(8)),
                        "partial transfer debits exactly one matching item from " + kind.getId());
                if (!chunk.isUnsaved()) missingSaves.add(kind.getId() + "/withdraw");
                chunk.setUnsaved(false);
                assertTrue(menu.quickMoveStack(player, output).isEmpty() && !chunk.isUnsaved(),
                        "a full player inventory rejects the remainder without writing the machine");
                if (kind != ModBlocks.RBMK_AUTOLOADER) {
                    int firstPlayerSlot = menu.slots.size() - 36;
                    if (kind == ModBlocks.RBMK_STORAGE) {
                        for (int slot = 1; slot < firstPlayerSlot; slot++) {
                            menu.getSlot(slot).set(new ItemStack(net.minecraft.world.item.Items.STONE, 64));
                        }
                    }
                    menu.getSlot(0).set(ordinary.copyWithCount(63));
                    inventory.setItem(9, ordinary.copy());
                    chunk.setUnsaved(false);
                    assertTrue(ItemStack.matches(ordinary, menu.quickMoveStack(player, firstPlayerSlot))
                                    && ItemStack.matches(ordinary.copyWithCount(16), inventory.getItem(9))
                                    && ItemStack.matches(ordinary.copyWithCount(64), menu.getSlot(0).getItem()),
                            "partial deposit targets the real stack in " + kind.getId());
                    if (!chunk.isUnsaved()) missingSaves.add(kind.getId() + "/deposit");
                }
                level.removeBlock(pos, false);
            }
            assertTrue(missingSaves.isEmpty(), "partial Shift did not mark the actual machines for saving: " + missingSaves);
        } finally {
            level.removeBlock(pos, false);
            chunk.setUnsaved(true);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkAutoloaderInventory")
    public static void autoloaderRequiresActualEmptySlotsAndPreservesOccupiedOutputs(GameTestHelper helper) {
        var level = helper.getLevel();
        var core = helper.absolutePos(new BlockPos(2, 10, 2));
        var column = placeColumn(level, core, ModBlocks.RBMK_ROD);
        var pos = core.above(RBMKStructureDimensions.columnHeightAboveCore() + 1);
        var block = ModBlocks.RBMK_AUTOLOADER.get();
        var state = block.defaultBlockState();
        for (int i = 0; i < 9; i++) {
            level.setBlock(pos.above(i), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        level.setBlock(pos, state, Block.UPDATE_ALL);
        ((com.hbm.ntm.multiblock.LegacyMultiblockPlaceable) block).completeDirectMultiblockPlacement(
                level, pos, state, null, new ItemStack(block));
        var loader = (com.hbm.ntm.blockentity.RBMKAutoloaderBlockEntity) level.getBlockEntity(pos);
        var items = (net.minecraftforge.items.IItemHandlerModifiable) loader.items();
        var ordinary = new ItemStack(net.minecraft.world.item.Items.DIAMOND, 17);
        ordinary.getOrCreateTag().putString("owner", "manual");
        var item = (com.hbm.ntm.item.RBMKFuelRodItem) com.hbm.ntm.registry.ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get();
        var fresh = new ItemStack(item);
        item.setLegacyDefaultState(fresh);
        var old = fresh.copy();
        var spent = item.getState(old);
        spent.setRemainingYield(item.getSpec().totalYield() * 0.49D);
        item.setState(old, spent);
        old.getOrCreateTag().putString("owner", "used");
        assertTrue(column.autoloaderLoadFuelRod(old), "seed depleted rod");
        items.setStackInSlot(0, fresh.copyWithCount(2));
        for (int slot = 9; slot < 18; slot++) {
            items.setStackInSlot(slot, ordinary.copy());
        }
        var disk = loader.saveWithoutMetadata();
        disk.putDouble("piston", 1D);
        disk.putBoolean("ret", false);
        loader.load(disk);
        com.hbm.ntm.blockentity.RBMKAutoloaderBlockEntity.serverTick(level, pos, state, loader);
        assertTrue(ItemStack.matches(old, column.fuelRod())
                        && disk.get("items").equals(loader.saveWithoutMetadata().get("items")),
                "a full saved output buffer must not displace fuel or consume input");
        var player = helper.makeMockSurvivalPlayer();
        var menu = new com.hbm.ntm.menu.RBMKAutoloaderMenu(1, player.getInventory(), loader);
        menu.clicked(10, 0, net.minecraft.world.inventory.ClickType.PICKUP, player);
        assertTrue(ItemStack.matches(ordinary, menu.getCarried()) && !menu.getSlot(10).mayPlace(ordinary),
                "the player can recover a saved output stack but cannot insert it again");
        disk = loader.saveWithoutMetadata();
        disk.putBoolean("ret", false);
        loader.load(disk);
        com.hbm.ntm.blockentity.RBMKAutoloaderBlockEntity.serverTick(level, pos, state, loader);
        assertTrue(ItemStack.matches(ordinary, items.getStackInSlot(9)) && ItemStack.matches(old, items.getStackInSlot(10))
                        && ItemStack.matches(fresh, column.fuelRod()) && ItemStack.matches(fresh, items.getStackInSlot(0)),
                "only the empty output receives old fuel and exactly one rod leaves a saved oversized input stack");

        for (int slot = 0; slot < 36; slot++) {
            player.getInventory().setItem(slot, new ItemStack(net.minecraft.world.item.Items.STONE, 64));
        }
        player.getInventory().setItem(8, ordinary.copyWithCount(63));
        assertTrue(ItemStack.matches(ordinary, menu.quickMoveStack(player, 9))
                        && ItemStack.matches(ordinary.copyWithCount(64), player.getInventory().getItem(8))
                        && ItemStack.matches(ordinary.copyWithCount(16), items.getStackInSlot(9)),
                "partial Shift transfer preserves the exact named remainder in the output slot");
        items.setStackInSlot(1, column.autoloaderUnloadFuelRod());
        assertTrue(ItemStack.matches(ordinary, menu.getSlot(11).remove(ordinary.getCount())) && !menu.getSlot(11).hasItem(),
                "leave a free output so that only the occupied fuel channel prevents the next cycle");
        column.rodMenuItems().setStackInSlot(0, ordinary.copy());
        disk = loader.saveWithoutMetadata();
        disk.putDouble("piston", 0D);
        disk.putBoolean("ret", true);
        disk.putInt("delay", 0);
        loader.load(disk);
        assertTrue(!column.shouldAutoloaderReplaceFuelRod(50), "an ordinary item is not an empty fuel slot");
        helper.runAfterDelay(21, () -> {
            assertTrue(loader.piston() == 0D && loader.saveWithoutMetadata().getBoolean("ret")
                            && ItemStack.matches(ordinary, column.fuelRod()) && ItemStack.matches(fresh, items.getStackInSlot(0))
                            && ItemStack.matches(ordinary.copyWithCount(16), items.getStackInSlot(9)),
                    "a full 20-tick check must not start a stroke against an ordinary item");
            level.removeBlock(pos, false);
            level.removeBlock(core, false);
            helper.succeed();
        });
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkAutoloaderInventory")
    public static void autoloaderRestartsAfterTheReturnStepAndKeepsSourceSlotCoordinates(GameTestHelper helper) {
        var player = helper.makeMockSurvivalPlayer();
        var loader = new com.hbm.ntm.blockentity.RBMKAutoloaderBlockEntity(
                helper.absolutePos(BlockPos.ZERO), ModBlocks.RBMK_AUTOLOADER.get().defaultBlockState());
        var menu = new com.hbm.ntm.menu.RBMKAutoloaderMenu(1, player.getInventory(), loader);
        var expected = com.hbm.ntm.neutron.RBMKMenuScreenPlanner.menuLayout(
                com.hbm.ntm.neutron.RBMKMenuScreenPlanner.ScreenKind.AUTOLOADER).slots();
        assertTrue(menu.slots.size() == expected.size(), "18 autoloader and 36 player slots");
        for (int i = 0; i < expected.size(); i++) {
            var slot = menu.getSlot(i);
            assertTrue(slot.x == expected.get(i).x() && slot.y == expected.get(i).y(),
                    "slot " + i + " aligns with the source autoloader grid");
        }
        var reversal = com.hbm.ntm.neutron.RBMKAutoloaderPlanner.tickMotion(0.5D, true, 0, true);
        assertTrue(!reversal.isRetracting() && reversal.piston() == 0.5D && reversal.delay() == 0,
                "a restart on the polling tick first retracts, then extends by the same amount");
        var limit = com.hbm.ntm.neutron.RBMKAutoloaderPlanner.tickMotion(0.005D, true, 1, true);
        assertTrue(!limit.isRetracting() && limit.piston() == 0D && limit.delay() == 40,
                "a restart at the return limit preserves the source pause");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkOccupiedFuelUse")
    public static void heldFuelOnlyQuickLoadsEmptyChannelsAndOpensOccupiedMenus(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = new net.minecraftforge.common.util.FakePlayer(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "rbmk_rod_use"));
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        var pos = helper.absolutePos(new BlockPos(2, 6, 2));
        var rod = new ItemStack(com.hbm.ntm.registry.ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get());
        rod.getOrCreateTag().putString("owner", "held");
        var ordinary = new ItemStack(net.minecraft.world.item.Items.DIAMOND, 19);
        ordinary.getOrCreateTag().putString("owner", "stored");
        for (var kind : List.of(ModBlocks.RBMK_ROD, ModBlocks.RBMK_ROD_MOD,
                ModBlocks.RBMK_ROD_REASIM, ModBlocks.RBMK_ROD_REASIM_MOD)) {
            var column = placeColumn(level, pos, kind);
            for (var clicked : List.of(pos, RBMKStructureDimensions.columnTop(pos))) {
                var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(clicked),
                        net.minecraft.core.Direction.UP, clicked, false);
                player.setItemInHand(hand, rod.copy());
                assertTrue(useColumnCheckingSound(level, player, hand, hit, ModSounds.ITEM_UPGRADE_PLUG.get(), 1.0F).consumesAction()
                                && player.getItemInHand(hand).isEmpty() && ItemStack.matches(rod, column.fuelRod())
                                && player.containerMenu == player.inventoryMenu, "quick load deposits one rod only in an empty channel");
                player.setItemInHand(hand, rod.copy());
                for (var existing : List.of(rod, ordinary)) {
                    column.rodMenuItems().setStackInSlot(0, existing.copy());
                    player.setShiftKeyDown(true);
                    level.getBlockState(clicked).use(level, player, hand, hit);
                    assertTrue(player.containerMenu == player.inventoryMenu, "sneaking keeps the menu closed");
                    player.setShiftKeyDown(false);
                    level.getBlockState(clicked).use(level, player, hand, hit);
                    assertTrue(player.containerMenu instanceof com.hbm.ntm.menu.RBMKRodMenu menu
                                    && menu.getBlockEntity() == column && ItemStack.matches(existing, menu.getSlot(0).getItem())
                                    && ItemStack.matches(rod, player.getItemInHand(hand)),
                            "holding a rod at an occupied channel must open its menu without exchanging items: " + kind.getId());
                    player.closeContainer();
                }
                column.rodMenuItems().setStackInSlot(0, ItemStack.EMPTY);
            }
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkRetiredAutoloader")
    public static void retiredAutoloaderMenuCannotOverwriteSavedStacks(GameTestHelper helper) {
        var level = helper.getLevel();
        var core = helper.absolutePos(new BlockPos(2, 10, 2));
        var column = placeColumn(level, core, ModBlocks.RBMK_ROD);
        var pos = core.above(RBMKStructureDimensions.columnHeightAboveCore() + 1);
        var block = ModBlocks.RBMK_AUTOLOADER.get();
        var state = block.defaultBlockState();
        for (int i = 0; i < 9; i++) {
            level.setBlock(pos.above(i), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        level.setBlock(pos, state, Block.UPDATE_ALL);
        ((com.hbm.ntm.multiblock.LegacyMultiblockPlaceable) block).completeDirectMultiblockPlacement(
                level, pos, state, null, new ItemStack(block));
        var loader = (com.hbm.ntm.blockentity.RBMKAutoloaderBlockEntity) level.getBlockEntity(pos);
        var inventory = helper.makeMockSurvivalPlayer().getInventory();
        var menu = new com.hbm.ntm.menu.RBMKAutoloaderMenu(1, inventory, loader);
        var rod = new ItemStack(com.hbm.ntm.registry.ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get());
        rod.getOrCreateTag().putString("owner", "original");
        menu.getSlot(0).set(rod.copy());
        assertTrue(ItemStack.matches(rod, loader.items().getStackInSlot(0)), "active menu writes a real input");
        var disk = loader.saveWithoutMetadata();
        disk.putDouble("piston", 1D);
        disk.putBoolean("ret", false);
        loader.load(disk);
        var before = loader.saveWithoutMetadata();
        level.removeBlockEntity(pos);
        var replacement = new com.hbm.ntm.blockentity.RBMKAutoloaderBlockEntity(pos, state);
        level.setBlockEntity(replacement);
        assertTrue(replacement.hasCompleteLayout() && replacement == level.getBlockEntity(pos),
                "replacement has a working layout at the old location");
        menu.getSlot(0).set(ItemStack.EMPTY);
        menu.getSlot(9).set(rod.copy());
        assertTrue(loader.isRemoved() && before.equals(loader.saveWithoutMetadata()),
                "a retired server menu must not move, remove or replace saved inventory");
        loader.clearRemoved();
        assertTrue(!loader.hasCompleteLayout(), "a retired menu cannot acquire a replacement's inventory");
        com.hbm.ntm.blockentity.RBMKAutoloaderBlockEntity.serverTick(level, pos, state, loader);
        assertTrue(column.isFuelSlotEmpty() && before.equals(loader.saveWithoutMetadata()),
                "a stale tick cannot use the replacement's structure even after the removal flag is cleared");
        loader.setRemoved();
        replacement.load(disk);
        com.hbm.ntm.blockentity.RBMKAutoloaderBlockEntity.serverTick(level, pos, state, replacement);
        assertTrue(ItemStack.matches(rod, column.fuelRod()) && replacement.items().getStackInSlot(0).isEmpty(),
                "the actual replacement can resume and exchange the saved input once");
        var remote = new BlockPos(7_913_640, 160, 7_913_640);
        var detached = new com.hbm.ntm.blockentity.RBMKAutoloaderBlockEntity(remote, state);
        detached.load(disk);
        detached.setLevel(level);
        assertTrue(!com.hbm.ntm.util.HbmRegistryUtil.isBlockLoaded(level, remote), "distant fixture is unloaded");
        com.hbm.ntm.blockentity.RBMKAutoloaderBlockEntity.serverTick(level, remote, state, detached);
        assertTrue(!com.hbm.ntm.util.HbmRegistryUtil.isBlockLoaded(level, remote)
                        && before.equals(detached.saveWithoutMetadata()),
                "a stale tick must not request an unloaded chunk or touch saved cargo");
        level.removeBlock(pos, false);
        level.removeBlock(core, false);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkShielding")
    public static void shieldingSegmentsUseOpacityAndLinearHeightLeakage(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var previous = RBMKNeutronHandler.settings(); double[] leaked = {0D};
        NeutronNodeWorld.unloadLevel(level);
        try {
            RBMKNeutronHandler.setSettings(new com.hbm.ntm.neutron.RBMKNeutronSettings(previous.moderatorEfficiency(), previous.reflectorEfficiency(),
                    previous.absorberEfficiency(), previous.absorberHeatConversion(), previous.columnHeight(), previous.fluxRange(),
                    previous.reasimRange(), (world, where, amount) -> leaked[0] += amount));
            var root = helper.absolutePos(new BlockPos(1, 4, 1)); clearStreamCorridor(level, root);
            var origin = placeColumn(level, root, ModBlocks.RBMK_BLANK); var world = NeutronNodeWorld.getOrAddWorld(level);
            var node = RBMKNeutronHandler.makeNode(world, origin); world.addNode(node);
            var stream = new RBMKNeutronHandler.RBMKNeutronStream(node, new Vec3(1D, 0D, 0D), 100D, 1D);
            var sample = root.east(2); int height = previous.columnHeight();
            for (var material : List.of(ModBlocks.legacyBlock("block_lead").get().defaultBlockState(),
                    ModBlocks.legacyBlock("block_steel").get().defaultBlockState(), ModBlocks.GLASS_LEAD.get().defaultBlockState(), Blocks.WATER.defaultBlockState())) {
                for (int h = 0; h < height; h++) level.setBlock(sample.above(h), material, Block.UPDATE_NONE);
                int expected = material.is(ModBlocks.GLASS_LEAD.get()) || material.is(Blocks.WATER) ? 0 : height;
                assertTrue(stream.getHits(level, sample) == expected, "source RBMK barrier uses opacity, not a lead-material bonus: " + material);
            }
            var leak = stream.getClass().getDeclaredMethod("leakFromFlux", net.minecraft.world.level.Level.class, BlockPos.class, int.class); leak.setAccessible(true);
            for (int hits = 0; hits <= height; hits++) {
                for (int h = 0; h < height; h++) level.setBlock(sample.above(h), h < hits ? ModBlocks.legacyBlock("block_lead").get().defaultBlockState() : Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
                int actual = stream.getHits(level, sample); assertTrue(actual == hits, "each opaque vertical segment contributes exactly one hit");
                leaked[0] = 0D; leak.invoke(stream, level, sample, actual);
                float expected = (float) (5D * (1D - (double) hits / height));
                assertEquals(expected, leaked[0], "partial shielding linearly reduces source leakage by covered height");
            }
        } finally { RBMKNeutronHandler.setSettings(previous); NeutronNodeWorld.unloadLevel(level); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkWorldDials")
    public static void pelletAndControlIndicesKeepAbsoluteRemainders(GameTestHelper helper) {
        for (int raw : new int[] {Integer.MIN_VALUE, -11, -9, -4, -2, 0, 1, 2, 3, 4, 5, 9, 10, Integer.MAX_VALUE}) {
            int index = (int) (Math.abs((long) raw) % 10);
            var pellet = RBMKItemPlanner.pelletMeta(raw, true);
            assertTrue(pellet.rectifiedMeta() == index && pellet.depletionMeta() == index % 5
                            && pellet.metadataHasXenon() == (index >= 5),
                    "a signed metadata value must always select a real pellet variant");
            var color = RBMKControlRodPlanner.planColorToggle(null, raw);
            assertTrue(color.color().ordinal() == index % 5, "manual color keeps the legacy absolute index");
            var function = RBMKControlRodPlanner.planAutoFunctionPacket(raw);
            assertTrue(function.legacyModuloIndex() == index % 5 && function.accepted() == (index % 5 < 3),
                    "only the three defined curves can be selected");
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkNodeLifecycle")
    public static void inactiveRodCleanupOnlyReadsDamagedColumns(GameTestHelper helper) {
        var level = helper.getLevel();
        var root = helper.absolutePos(new BlockPos(1, 8, 1));
        var world = new NeutronNodeWorld.StreamWorld();
        for (int i = 0; i < 3; i++) {
            var rod = placeColumn(level, root.south(i), ModBlocks.RBMK_ROD);
            var target = placeColumn(level, root.south(i).east(), ModBlocks.RBMK_MODERATOR);
            var pos = target.getBlockPos();
            com.hbm.ntm.multiblock.MultiblockHelper.withClearing(level, pos, () ->
                    level.setBlock(pos.above(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL));
            assertTrue(!target.hasOperationalLayout(), "blocked column stays incomplete");
            world.addNode(RBMKNeutronHandler.makeNode(world, rod));
            world.addNode(RBMKNeutronHandler.makeNode(world, target));
        }
        var hole = root.east();
        var scan = new RBMKNeutronHandler.RBMKNeutronStream(world.getNode(root), new Vec3(1, 0, 0));
        world.cleanNodes();
        // The three inactive rods can see each other along the north/south axis.
        assertEquals(0, world.getDiagnostics().nodes(), "adjacent idle rods and unused targets are evicted");
        level.setBlock(hole.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        assertTrue(scan.getNodes(world, false)[0] == null && level.isEmptyBlock(hole.above())
                        && world.getNode(hole) == null,
                "a cleanup scan cannot repair a missing part or publish a new node");
        assertTrue(scan.getNodes(world, true)[0] != null && !level.isEmptyBlock(hole.above())
                        && world.getNode(hole) != null,
                "normal interaction can still restore a repairable column");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkNodeLifecycle")
    public static void queuedFluxCannotRunAfterSourceLosesItsLayout(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 8, 1));
        NeutronNodeWorld.unloadLevel(level);
        try {
            var origin = placeColumn(level, pos, ModBlocks.RBMK_ROD);
            var absorber = placeColumn(level, pos.east(), ModBlocks.RBMK_ABSORBER);
            var world = NeutronNodeWorld.getOrAddWorld(level);
            RBMKNeutronHandler.spreadCardinalFlux(origin, TEST_FLUX, 1);
            assertEquals(4, world.getDiagnostics().streams(), "intact source queues four directions");
            com.hbm.ntm.multiblock.MultiblockHelper.withClearing(level, pos, () ->
                    level.setBlock(pos.above(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL));
            double heatBefore = absorber.heat();
            world.runStreamInteractions(level);
            world.removeAllStreams();
            assertTrue(absorber.heat() == heatBefore && level.getBlockState(pos.above()).is(Blocks.STONE),
                    "a broken origin cannot heat its neighbors from a pending stream");
            world.cleanNodes();
            assertTrue(world.getNode(pos) == null, "incomplete origins leave the cache on cleanup");
            level.removeBlock(pos.above(), false);
            RBMKNeutronHandler.spreadCardinalFlux(origin, TEST_FLUX, 1);
            world.runStreamInteractions(level);
            assertTrue(origin.hasOperationalLayout() && absorber.heat() > heatBefore,
                    "normal source operation resumes when the obstruction is removed");
        } finally {
            NeutronNodeWorld.unloadLevel(level);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkNodeLifecycle")
    public static void retiredColumnCannotTickOrReplaceCurrentNeutronNode(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 8, 1));
        NeutronNodeWorld.unloadLevel(level);
        try {
            var retired = placeColumn(level, pos, ModBlocks.RBMK_CONTROL);
            retired.setCraneIndicator(5);
            var state = retired.getBlockState();
            var replacement = RBMKColumnBlockEntity.create(pos, state);
            level.setBlockEntity(replacement);
            var world = NeutronNodeWorld.getOrAddWorld(level);
            var node = RBMKNeutronHandler.makeNode(world, replacement);
            world.addNode(node);
            retired.clearRemoved();
            RBMKColumnBlockEntity.serverTick(level, pos, state, retired);
            assertTrue(!retired.hasOperationalLayout() && retired.craneIndicator() == 5,
                    "a retired column must not tick against a replacement's structure");
            RBMKNeutronHandler.spreadCardinalFlux(retired, 0, 1);
            RBMKNeutronHandler.spreadReaSimFlux(retired, TEST_FLUX, 1);
            retired.setRemoved();
            assertTrue(world.getNode(pos) == node && world.getDiagnostics().streams() == 0,
                    "stale emissions and removal cannot replace or evict a live source");
            replacement.setCraneIndicator(5);
            RBMKColumnBlockEntity.serverTick(level, pos, state, replacement);
            assertTrue(replacement.craneIndicator() == 4, "the real replacement still ticks");
        } finally {
            NeutronNodeWorld.unloadLevel(level);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkNodeLifecycle")
    public static void dismantlingLowerColumnPreservesUpperCoreCache(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(1, 8, 1));
        NeutronNodeWorld.unloadLevel(level);
        try {
            var lower = placeColumn(level, pos, ModBlocks.RBMK_BLANK);
            var upper = placeColumn(level, RBMKStructureDimensions.columnTop(level, pos).above(), ModBlocks.RBMK_ROD);
            var world = NeutronNodeWorld.getOrAddWorld(level);
            world.addNode(RBMKNeutronHandler.makeNode(world, lower));
            var upperNode = RBMKNeutronHandler.makeNode(world, upper);
            world.addNode(upperNode);
            level.removeBlock(pos, false);
            assertTrue(world.getNode(pos) == null && upper.hasOperationalLayout()
                            && world.getNode(upper.getBlockPos()) == upperNode,
                    "removing one column must not evict another core at a different height");
        } finally {
            NeutronNodeWorld.unloadLevel(level);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkPerformance")
    public static void cachedColumnLayoutStillRejectsChangedOrMissingDummy(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(0, 5, 0));
        RBMKColumnBlockEntity column = placeColumn(level, pos, ModBlocks.RBMK_CONTROL);
        RBMKColumnBlock block = (RBMKColumnBlock) column.getBlockState().getBlock();
        var layout = block.getMultiblockLayout(column.getBlockState(), level, pos);
        assertTrue(layout == block.getMultiblockLayout(column.getBlockState(), level, pos),
                "immutable column layout is reused");
        assertTrue(layout.checkOffsets() == layout.checkOffsets(), "immutable check union is reused");
        assertTrue(column.hasOperationalLayout(), "complete cached layout must operate");
        BlockPos top = pos.above(RBMKStructureDimensions.columnHeightAboveCore());
        var dummy = (com.hbm.ntm.blockentity.MultiblockDummyBlockEntity) level.getBlockEntity(top);
        dummy.configure(pos, com.hbm.ntm.multiblock.LegacyProxyMode.passive().withFluid(true), true);
        assertTrue(!column.hasOperationalLayout(), "cached descriptor must reject wrong live proxy mode");
        assertTrue(com.hbm.ntm.multiblock.MultiblockHelper.ensureOperationalCoreLayoutComplete(level, pos),
                "normal repair must reconfigure a mismatched live proxy");
        assertTrue(column.hasOperationalLayout(), "reconfigured proxy must work immediately");
        level.removeBlockEntity(top);
        assertTrue(!column.hasOperationalLayout(), "cached descriptor must reject missing live dummy BE");
        var restored = new com.hbm.ntm.blockentity.MultiblockDummyBlockEntity(top, level.getBlockState(top));
        level.setBlockEntity(restored);
        restored.configure(pos, layout.proxyMode(top.subtract(pos)), true);
        assertTrue(column.hasOperationalLayout(), "reloaded dummy must be checked live rather than cached invalid");
        assertTrue(column.getReceivingTanks().isEmpty() && column.getSendingTanks().isEmpty(),
                "legacy control column has no fluid tank ports");
        helper.succeed();
    }

    @SuppressWarnings("unchecked")
    private static net.minecraft.world.level.GameRules.IntegerValue integerDial(ServerLevel level,
            com.hbm.ntm.neutron.RBMKDialPlanner.DialKey dial) throws ReflectiveOperationException {
        var field = com.hbm.ntm.neutron.RBMKDialRuntime.class.getDeclaredField("RULES");
        field.setAccessible(true);
        var keys = (java.util.Map<com.hbm.ntm.neutron.RBMKDialPlanner.DialKey,
                net.minecraft.world.level.GameRules.Key<?>>) field.get(null);
        return level.getGameRules().getRule(
                (net.minecraft.world.level.GameRules.Key<net.minecraft.world.level.GameRules.IntegerValue>) keys.get(dial));
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkWorldDials")
    public static void controlMenusKeepFractionalBarMotionAndTruncatedPercent(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(4, 12, 3));
        var inventory = helper.makeMockSurvivalPlayer().getInventory();
        for (var type : List.of(ModBlocks.RBMK_CONTROL, ModBlocks.RBMK_CONTROL_AUTO,
                ModBlocks.RBMK_CONTROL_REASIM, ModBlocks.RBMK_CONTROL_REASIM_AUTO)) {
            var column = placeColumn(level, pos, type);
            try {
                column.controlState().setLevel(.00277D);
                if (column.kind().automatic()) {
                    var server = new com.hbm.ntm.menu.RBMKControlAutoMenu(1, inventory, column);
                    var client = new com.hbm.ntm.menu.RBMKControlAutoMenu(1, inventory, column);
                    assertTrue(client.getLevelPercent() == 0 && client.getLevelHeight() == 55,
                            "auto bar responds to the first step even below one percent");
                    column.controlState().setLevel(.2599D);
                    SteamPowerIoGameTests.bridgeActualMenuWords(server, client);
                    assertTrue(client.getLevelPercent() == 25 && client.getLevelHeight() == 41,
                            "auto menu truncates percentage but uses the exact level for pixels");
                } else {
                    var server = new com.hbm.ntm.menu.RBMKControlMenu(1, inventory, column);
                    var client = new com.hbm.ntm.menu.RBMKControlMenu(1, inventory, column);
                    assertTrue(client.getLevelPercent() == 0 && client.getLevelHeight() == 55,
                            "manual bar responds to the first step even below one percent");
                    column.controlState().setLevel(.2599D);
                    SteamPowerIoGameTests.bridgeActualMenuWords(server, client);
                    assertTrue(client.getLevelPercent() == 25 && client.getLevelHeight() == 41,
                            "manual menu truncates percentage but uses the exact level for pixels");
                }
            } finally {
                level.removeBlock(pos, false);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkWorldDials")
    public static void autoControlFieldsOpenWithSavedValuesBeforeMenuPackets(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(5, 15, 2));
        var player = helper.makeMockSurvivalPlayer();
        for (var type : List.of(ModBlocks.RBMK_CONTROL_AUTO, ModBlocks.RBMK_CONTROL_REASIM_AUTO)) {
            var column = placeColumn(level, pos, type);
            var tag = column.saveWithoutMetadata();
            tag.putDouble(RBMKColumnBlockEntity.TAG_LEVEL_LOWER, 85);
            tag.putDouble(RBMKColumnBlockEntity.TAG_LEVEL_UPPER, 15);
            tag.putDouble(RBMKColumnBlockEntity.TAG_HEAT_LOWER, 340);
            tag.putDouble(RBMKColumnBlockEntity.TAG_HEAT_UPPER, 1800);
            tag.putInt(RBMKColumnBlockEntity.TAG_FUNCTION, 2);
            column.load(tag);
            var menu = new com.hbm.ntm.menu.RBMKControlAutoMenu(23, player.getInventory(), column);
            assertTrue(menu.getLevelLower() == 85 && menu.getLevelUpper() == 15
                            && menu.getHeatLower() == 340 && menu.getHeatUpper() == 1800 && menu.getFunction() == 2,
                    "before the first slot sync the editor must show the column's existing settings");
            menu.setData(0, 65);
            menu.setData(6, 1600);
            assertTrue(menu.getLevelLower() == 65 && menu.getHeatUpper() == 1600
                            && menu.getLevelUpper() == 15 && menu.getHeatLower() == 340,
                    "later synchronized values still replace the menu snapshot");
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkWorldDials")
    public static void columnDialsReachClientWithoutChangingWorldOrLeakingAcrossSessions(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var height = integerDial(level, com.hbm.ntm.neutron.RBMKDialPlanner.DialKey.COLUMN_HEIGHT);
        var surge = integerDial(level, com.hbm.ntm.neutron.RBMKDialPlanner.DialKey.SURGE_MOD);
        int initialHeight = height.get();
        int initialSurge = surge.get();
        try {
            height.set(11, level.getServer());
            surge.set(250_000, level.getServer());
            var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
            var packet = com.hbm.ntm.network.ModMessages.permaSyncPacket(player);
            var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            try {
                com.hbm.ntm.network.packet.PermaSyncPacket.encode(packet, buffer);
                var decoded = com.hbm.ntm.network.packet.PermaSyncPacket.decode(buffer);
                com.hbm.ntm.client.ClientPermaSyncData.update(decoded.data());
                assertTrue(!buffer.isReadable(), "complete perma sync payload consumed");
            } finally {
                buffer.release();
            }
            assertTrue(com.hbm.ntm.neutron.RBMKDialRuntime.clientColumnHeightAbove() == 10,
                    "client uses ten upper segments for an eleven-block column");
            assertNear(0.25D, com.hbm.ntm.neutron.RBMKDialRuntime.clientSurgeModifier(), "client surge dial");
            com.hbm.ntm.client.ClientPermaSyncData.clearAll();
            assertTrue(com.hbm.ntm.neutron.RBMKDialRuntime.clientColumnHeightAbove() == 3
                            && RBMKStructureDimensions.columnHeightAboveCore(level) == 10,
                    "client reset cannot change the server's column height");
            assertNear(1.0D, com.hbm.ntm.neutron.RBMKDialRuntime.clientSurgeModifier(), "client reset");
            var update = new net.minecraft.nbt.CompoundTag();
            update.putBoolean("unrelated", true);
            com.hbm.ntm.neutron.RBMKDialRuntime.appendClientDials(update, level);
            assertTrue(update.size() == 3, "non-default overrides are present");
            height.set(4, level.getServer());
            surge.set(1_000_000, level.getServer());
            com.hbm.ntm.neutron.RBMKDialRuntime.appendClientDials(update, level);
            assertTrue(update.size() == 1 && update.getBoolean("unrelated"),
                    "returning to default clears only the two RBMK overrides");
        } finally {
            height.set(initialHeight, level.getServer());
            surge.set(initialSurge, level.getServer());
            com.hbm.ntm.client.ClientPermaSyncData.clearAll();
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkWorldDials")
    public static void manualControlSurgeUsesCurrentWorldDialForFluxAndSave(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var rule = integerDial(level, com.hbm.ntm.neutron.RBMKDialPlanner.DialKey.SURGE_MOD);
        int original = rule.get();
        var pos = helper.absolutePos(new BlockPos(2, 12, 2));
        try {
            for (var type : List.of(ModBlocks.RBMK_CONTROL, ModBlocks.RBMK_CONTROL_MOD, ModBlocks.RBMK_CONTROL_REASIM,
                    ModBlocks.RBMK_CONTROL_AUTO, ModBlocks.RBMK_CONTROL_REASIM_AUTO)) {
                var column = placeColumn(level, pos, type);
                column.controlState().setLevel(1.0D);
                column.setControlTarget(0.0D);
                column.controlState().setLevel(0.05D);
                for (int raw : new int[] {0, 500_000, 2_000_000, 1_000_000}) {
                    rule.set(raw, level.getServer());
                    double surge = column.kind().automatic() ? 0.0D
                            : Math.sin(Math.pow(0.95D, 15) * Math.PI) * (raw / 1_000_000.0D);
                    double expected = 0.05D + surge;
                    assertNear(expected, column.controlMultiplier(), type.getId() + " current surge dial " + raw);
                    assertNear(expected, column.saveWithoutMetadata().getDouble("mult"), "saved multiplier");
                }
                level.removeBlock(pos, false);
            }
        } finally {
            rule.set(original, level.getServer());
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkWorldDials")
    public static void resizingExistingColumnKeepsCargoAndForeignBlocks(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var rule = integerDial(level, com.hbm.ntm.neutron.RBMKDialPlanner.DialKey.COLUMN_HEIGHT);
        int original = rule.get();
        var pos = helper.absolutePos(new BlockPos(1, 15, 1));
        var cargo = new ItemStack(net.minecraft.world.item.Items.DIAMOND, 23);
        cargo.getOrCreateTag().putString("owner", "resize");
        try {
            rule.set(4, level.getServer());
            var column = placeColumn(level, pos, ModBlocks.RBMK_STORAGE);
            column.storageItems().setStackInSlot(0, cargo.copy());
            level.setBlock(pos.above(4), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            level.removeBlock(pos.above(5), false);
            level.setBlock(pos.above(6), Blocks.GLASS.defaultBlockState(), Block.UPDATE_ALL);
            rule.set(6, level.getServer());
            assertTrue(RBMKColumnBlockEntity.resolveOperationalColumn(level, pos) == null
                            && level.getBlockState(pos.above(4)).is(Blocks.STONE)
                            && level.isEmptyBlock(pos.above(5))
                            && ItemStack.matches(column.storageItems().getStackInSlot(0), cargo),
                    "a blocked extension cannot partially rebuild or discard the inventory");
            level.removeBlock(pos.above(4), false);
            assertTrue(RBMKColumnBlockEntity.resolveOperationalColumn(level, pos) == column
                            && RBMKColumnBlockEntity.resolveOperationalColumn(level, pos.above(5)) == column,
                    "freeing the extension restores the same storage column and top");
            rule.set(2, level.getServer());
            assertTrue(RBMKColumnBlockEntity.resolveOperationalColumn(level, pos) == column,
                    "the short layout reassigns the top proxy");
            for (int y = 2; y < 6; y++) {
                var cell = pos.above(y);
                if (level.getBlockEntity(cell) instanceof com.hbm.ntm.blockentity.MultiblockDummyBlockEntity dummy) {
                    com.hbm.ntm.blockentity.MultiblockDummyBlockEntity.serverTick(
                            level, cell, level.getBlockState(cell), dummy);
                }
                assertTrue(level.isEmptyBlock(cell), "unused segment is retired at height " + y);
            }
            assertTrue(level.getBlockEntity(pos) == column && column.hasOperationalLayout()
                            && ItemStack.matches(column.storageItems().getStackInSlot(0), cargo)
                            && level.getBlockState(pos.above(6)).is(Blocks.GLASS),
                    "retiring old segments preserves cargo, core identity and the block above");
        } finally {
            rule.set(original, level.getServer());
            level.removeBlock(pos, false);
            level.removeBlock(pos.above(6), false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkWorldDials")
    public static void columnLayoutUsesWorldHeightBeforeAnyFluxIsEmitted(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var rule = integerDial(level, com.hbm.ntm.neutron.RBMKDialPlanner.DialKey.COLUMN_HEIGHT);
        int original = rule.get();
        var pos = helper.absolutePos(new BlockPos(5, 16, 5));
        var block = (RBMKColumnBlock) ModBlocks.RBMK_BOILER.get();
        try {
            for (int raw : new int[] {6, 2, 1, 4, 16, 17, 3}) {
                rule.set(raw, level.getServer());
                int height = Math.max(2, Math.min(16, raw));
                var layout = block.getMultiblockLayout(block.defaultBlockState(), level, pos);
                assertTrue(layout.containsOffset(new BlockPos(0, height - 1, 0))
                                && !layout.containsOffset(new BlockPos(0, height, 0)),
                        "layout must reflect the current world dial before neutron tick, raw=" + raw);
                for (int y = 0; y <= height; y++) level.removeBlock(pos.above(y), false);
                var column = placeColumn(level, pos, ModBlocks.RBMK_BOILER);
                var top = pos.above(height - 1);
                assertTrue(column.hasOperationalLayout() && RBMKColumnBlockEntity.resolveOperationalColumn(level, top) == column
                                && level.isEmptyBlock(top.above()), "one core and exactly " + (height - 1) + " owned segments");
                level.removeBlock(pos, false);
                assertTrue(level.isEmptyBlock(top), "removing a column must clear its actual top");
            }
        } finally {
            level.removeBlock(pos, false);
            rule.set(original, level.getServer());
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkPerformance")
    public static void cachedDialsObserveSameTickGameRuleChanges(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        var field = com.hbm.ntm.neutron.RBMKDialRuntime.class.getDeclaredField("RULES");
        field.setAccessible(true);
        @SuppressWarnings("unchecked")
        var keys = (java.util.Map<com.hbm.ntm.neutron.RBMKDialPlanner.DialKey,
                net.minecraft.world.level.GameRules.Key<?>>) field.get(null);
        @SuppressWarnings("unchecked")
        var speedKey = (net.minecraft.world.level.GameRules.Key<net.minecraft.world.level.GameRules.IntegerValue>)
                keys.get(com.hbm.ntm.neutron.RBMKDialPlanner.DialKey.CONTROL_SPEED_MOD);
        @SuppressWarnings("unchecked")
        var boolKey = (net.minecraft.world.level.GameRules.Key<net.minecraft.world.level.GameRules.BooleanValue>)
                keys.get(com.hbm.ntm.neutron.RBMKDialPlanner.DialKey.REASIM_BOILERS);
        int originalSpeed = level.getGameRules().getInt(speedKey);
        boolean originalBoilers = level.getGameRules().getBoolean(boolKey);
        try {
            var first = com.hbm.ntm.neutron.RBMKDialRuntime.settings(level);
            assertTrue(first == com.hbm.ntm.neutron.RBMKDialRuntime.settings(level),
                    "unchanged raw rules reuse parsed dials");
            level.getGameRules().getRule(speedKey).set(2_000_000, level.getServer());
            level.getGameRules().getRule(boolKey).set(!originalBoilers, level.getServer());
            var changed = com.hbm.ntm.neutron.RBMKDialRuntime.settings(level);
            assertEquals(2.0D, changed.toRuntimeSettings().controlSpeedModifier(),
                    "scaled numeric gamerule change is visible in the same tick");
            assertTrue(changed.toRuntimeSettings().reasimBoilers() != originalBoilers,
                    "boolean gamerule change is visible in the same tick");
            assertTrue(changed == com.hbm.ntm.neutron.RBMKDialRuntime.settings(level),
                    "updated raw rules establish the new cache entry");
        } finally {
            level.getGameRules().getRule(speedKey).set(originalSpeed, level.getServer());
            level.getGameRules().getRule(boolKey).set(originalBoilers, level.getServer());
        }
        assertEquals(Math.max(0.0D, originalSpeed / 1_000_000.0D),
                com.hbm.ntm.neutron.RBMKDialRuntime.settings(level).toRuntimeSettings().controlSpeedModifier(),
                "restoring gamerule invalidates cached numeric settings immediately");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkLidRadiation")
    public static void cachedNeutronNodesFollowStandardAndGlassLidState(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var previous = RBMKNeutronHandler.settings();
        double[] leaked = {0.0D};
        NeutronNodeWorld.unloadLevel(level);
        try {
            RBMKNeutronHandler.setSettings(new com.hbm.ntm.neutron.RBMKNeutronSettings(
                    previous.moderatorEfficiency(), previous.reflectorEfficiency(), 1.0D,
                    previous.absorberHeatConversion(), previous.columnHeight(), previous.fluxRange(),
                    previous.reasimRange(), (world, pos, radiation) -> leaked[0] += radiation));
            BlockPos originPos = helper.absolutePos(new BlockPos(0, 5, 0));
            clearStreamCorridor(level, originPos);
            RBMKColumnBlockEntity origin = placeColumn(level, originPos, ModBlocks.RBMK_BLANK);
            BlockPos targetPos = originPos.east();
            RBMKColumnBlockEntity target = placeColumn(level, targetPos, ModBlocks.RBMK_ABSORBER);
            var world = NeutronNodeWorld.getOrAddWorld(level);
            var originNode = RBMKNeutronHandler.makeNode(world, origin);
            world.addNode(originNode);
            var targetNode = RBMKNeutronHandler.makeNode(world, target);
            world.addNode(targetNode);
            runLidStream(level, world, originNode);
            assertEquals(TEST_FLUX * 0.05D, leaked[0], "uncovered absorbing column leaks once before absorption");
            for (var lid : List.of(RBMKColumnBlock.LidType.STANDARD, RBMKColumnBlock.LidType.GLASS)) {
                level.setBlock(targetPos, target.getBlockState().setValue(RBMKColumnBlock.LID, lid),
                        Block.UPDATE_ALL);
                assertTrue(target.hasRBMKLid(), "core state has installed " + lid);
                leaked[0] = 0.0D;
                runLidStream(level, world, originNode);
                assertEquals(0.0D, leaked[0], "cached stream node must respect installed " + lid);
                level.setBlock(targetPos, target.getBlockState().setValue(RBMKColumnBlock.LID,
                        RBMKColumnBlock.LidType.NONE), Block.UPDATE_ALL);
                leaked[0] = 0.0D;
                runLidStream(level, world, originNode);
                assertEquals(TEST_FLUX * 0.05D, leaked[0], "removing " + lid + " restores leakage immediately");
            }
            // A newly loaded core at the same position must never inherit the old tile's lid snapshot.
            level.setBlock(targetPos, target.getBlockState().setValue(RBMKColumnBlock.LID,
                    RBMKColumnBlock.LidType.GLASS), Block.UPDATE_ALL);
            var replacement = RBMKColumnBlockEntity.create(targetPos, level.getBlockState(targetPos));
            level.removeBlockEntity(targetPos);
            level.setBlockEntity(replacement);
            var refreshed = RBMKNeutronHandler.makeNode(world, replacement);
            assertTrue(refreshed.getBlockEntity() == replacement && refreshed.hasLid(),
                    "node reuse must follow the current loaded core and its glass lid");
        } finally {
            RBMKNeutronHandler.setSettings(previous);
            NeutronNodeWorld.unloadLevel(level);
        }
        helper.succeed();
    }

    private static void runLidStream(ServerLevel level, NeutronNodeWorld.StreamWorld world,
            RBMKNeutronHandler.RBMKNeutronNode origin) {
        new RBMKNeutronHandler.RBMKNeutronStream(origin, new Vec3(1.0D, 0.0D, 0.0D), TEST_FLUX, 1.0D)
                .runStreamInteraction(level, world);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkLidRadiation")
    public static void topDummyLidsStopFuelColumnLeakWithoutStoppingEscapedFlux(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var previous = RBMKNeutronHandler.settings();
        var player = net.minecraftforge.common.util.FakePlayerFactory.getMinecraft(level);
        ItemStack originalHeld = player.getMainHandItem().copy();
        double[] leaked = {0.0D};
        NeutronNodeWorld.unloadLevel(level);
        try {
            RBMKNeutronHandler.setSettings(new com.hbm.ntm.neutron.RBMKNeutronSettings(
                    previous.moderatorEfficiency(), previous.reflectorEfficiency(), previous.absorberEfficiency(),
                    previous.absorberHeatConversion(), previous.columnHeight(), previous.fluxRange(),
                    previous.reasimRange(), (world, pos, radiation) -> leaked[0] += radiation));
            BlockPos pos = helper.absolutePos(new BlockPos(0, 5, 0));
            clearStreamCorridor(level, pos);
            var column = placeColumn(level, pos, ModBlocks.RBMK_ROD);
            var fuel = new ItemStack(com.hbm.ntm.registry.ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get());
            var tag = new net.minecraft.nbt.CompoundTag();
            tag.put("rod", fuel.save(new net.minecraft.nbt.CompoundTag()));
            tag.putBoolean("hasRod", true);
            tag.putDouble("heat", 20.0D);
            column.load(tag);
            var world = NeutronNodeWorld.getOrAddWorld(level);
            var node = RBMKNeutronHandler.makeNode(world, column);
            world.addNode(node);
            var block = (RBMKColumnBlock) column.getBlockState().getBlock();
            BlockPos top = pos.above(RBMKStructureDimensions.columnHeightAboveCore());
            for (var lid : List.of(RBMKColumnBlock.LidType.STANDARD, RBMKColumnBlock.LidType.GLASS)) {
                column.receiveFlux(new RBMKNeutronHandler.RBMKNeutronStream(node, new Vec3(1, 0, 0),
                        TEST_FLUX, 1.0D));
                leaked[0] = 0.0D;
                RBMKColumnBlockEntity.serverTick(level, pos, column.getBlockState(), column);
                assertEquals(TEST_FLUX * 0.05D, leaked[0], "uncovered fuel tick uses legacy 5% leak");
                world.removeAllStreams();
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(
                        lid == RBMKColumnBlock.LidType.GLASS ? com.hbm.ntm.registry.ModItems.RBMK_LID_GLASS.get()
                                : com.hbm.ntm.registry.ModItems.RBMK_LID.get()));
                var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(top),
                        net.minecraft.core.Direction.UP, top, false);
                assertTrue(level.getBlockState(top).use(level, player,
                        net.minecraft.world.InteractionHand.MAIN_HAND, hit).consumesAction(),
                        "install " + lid + " through the real top dummy interaction");
                assertTrue(column.hasRBMKLid() && node.hasLid(), "installed lid updates core and cached node");
                column.receiveFlux(new RBMKNeutronHandler.RBMKNeutronStream(node, new Vec3(1, 0, 0),
                        TEST_FLUX, 1.0D));
                leaked[0] = 0.0D;
                RBMKColumnBlockEntity.serverTick(level, pos, column.getBlockState(), column);
                assertEquals(0.0D, leaked[0], "covered fuel tick stops local leakage for " + lid);
                world.removeAllStreams();
                runLidStream(level, world, node);
                assertTrue(leaked[0] > 0.0D, "lid must not mute unshielded horizontal escaped flux");
                assertTrue(block.onToolUse(level, player, top, net.minecraft.core.Direction.UP,
                        Vec3.atCenterOf(top), com.hbm.ntm.api.block.Toolable.ToolType.SCREWDRIVER),
                        "remove " + lid + " through top tool forwarding");
                assertTrue(!column.hasRBMKLid() && !node.hasLid(), "removal restores open core and cached node");
            }
        } finally {
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, originalHeld);
            RBMKNeutronHandler.setSettings(previous);
            NeutronNodeWorld.unloadLevel(level);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkLidRadiation")
    public static void lidsRespectIntegralControlCoversAndRemovableColumns(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var player = net.minecraftforge.common.util.FakePlayerFactory.get(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "rbmk_cover"));
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        var variants = List.of(ModBlocks.RBMK_CONTROL, ModBlocks.RBMK_CONTROL_MOD,
                ModBlocks.RBMK_CONTROL_AUTO, ModBlocks.RBMK_CONTROL_REASIM, ModBlocks.RBMK_CONTROL_REASIM_AUTO,
                ModBlocks.RBMK_BLANK, ModBlocks.RBMK_MODERATOR, ModBlocks.RBMK_REFLECTOR, ModBlocks.RBMK_ABSORBER,
                ModBlocks.RBMK_ROD, ModBlocks.RBMK_ROD_MOD, ModBlocks.RBMK_ROD_REASIM, ModBlocks.RBMK_ROD_REASIM_MOD,
                ModBlocks.RBMK_BOILER, ModBlocks.RBMK_HEATER, ModBlocks.RBMK_COOLER,
                ModBlocks.RBMK_OUTGASSER, ModBlocks.RBMK_STORAGE);
        BlockPos pos = helper.absolutePos(new BlockPos(2, 5, 2));
        for (var variant : variants) {
            for (boolean topDummy : List.of(false, true)) {
                for (var lid : List.of(RBMKColumnBlock.LidType.STANDARD, RBMKColumnBlock.LidType.GLASS)) {
                    var column = placeColumn(level, pos, variant);
                    var block = (RBMKColumnBlock) column.getBlockState().getBlock();
                    BlockPos clicked = topDummy ? RBMKStructureDimensions.columnTop(pos) : pos;
                    var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(clicked),
                            net.minecraft.core.Direction.UP, clicked, false);
                    var held = new ItemStack(lid == RBMKColumnBlock.LidType.GLASS
                            ? com.hbm.ntm.registry.ModItems.RBMK_LID_GLASS.get()
                            : com.hbm.ntm.registry.ModItems.RBMK_LID.get(), 2);
                    player.setItemInHand(hand, held);
                    var placeSound = lid == RBMKColumnBlock.LidType.GLASS ? SoundType.GLASS.getPlaceSound()
                            : SoundType.STONE.getPlaceSound();
                    var result = useColumnCheckingSound(level, player, hand, hit,
                            block.kind().control() ? null : placeSound, 0.8F);
                    String context = variant.getId() + "/" + topDummy + "/" + lid;
                    if (block.kind().control()) {
                        assertTrue(!result.consumesAction(), "integral cover rejects extra lid: " + context);
                        assertEquals(2, held.getCount(), "rejected lid is not consumed: " + context);
                        assertTrue(column.getBlockState().getValue(RBMKColumnBlock.LID) == RBMKColumnBlock.LidType.NONE
                                && column.hasRBMKLid(), "integral cover stays intact: " + context);
                    } else {
                        assertTrue(result.consumesAction(), "removable column accepts lid: " + context);
                        assertEquals(1, held.getCount(), "one accepted lid consumed: " + context);
                        assertTrue(column.getBlockState().getValue(RBMKColumnBlock.LID) == lid,
                                "requested lid installed: " + context);
                        assertTrue(!useColumnCheckingSound(level, player, hand, hit, null, 0.8F).consumesAction(),
                                "existing lid rejects another: " + context);
                        assertEquals(1, held.getCount(), "duplicate lid not consumed: " + context);
                        assertTrue(block.onToolUse(level, player, clicked, net.minecraft.core.Direction.UP,
                                Vec3.atCenterOf(clicked), com.hbm.ntm.api.block.Toolable.ToolType.SCREWDRIVER),
                                "removable lid still detaches: " + context);
                        assertTrue(!column.hasRBMKLid(), "removable column reopens: " + context);
                    }
                }
            }
        }
        helper.succeed();
    }

    private static InteractionResult useColumnCheckingSound(ServerLevel level, Player player, InteractionHand hand,
            BlockHitResult hit, SoundEvent expected, float pitch) {
        var sounds = new ArrayList<PlayLevelSoundEvent.AtPosition>();
        java.util.function.Consumer<PlayLevelSoundEvent.AtPosition> listener = event -> {
            if (event.getLevel() == level) sounds.add(event);
        };
        var clicked = hit.getBlockPos();
        MinecraftForge.EVENT_BUS.addListener(listener);
        try {
            var result = level.getBlockState(clicked).use(level, player, hand, hit);
            assertEquals(expected == null ? 0 : 1, sounds.size(), "RBMK installation sound count at " + clicked);
            if (expected != null) {
                var sound = sounds.get(0);
                var source = expected == ModSounds.ITEM_UPGRADE_PLUG.get() ? SoundSource.PLAYERS : SoundSource.BLOCKS;
                assertTrue(sound.getSound() != null && sound.getSound().value() == expected
                        && sound.getSource() == source && sound.getNewVolume() == 1.0F
                        && sound.getNewPitch() == pitch && sound.getPosition().equals(Vec3.atCenterOf(clicked)),
                        "RBMK " + expected.getLocation() + " must play at " + clicked + ", got " + sound.getSource() + " " + sound.getPosition());
            }
            return result;
        } finally {
            MinecraftForge.EVENT_BUS.unregister(listener);
        }
    }

    /** Legacy control tiles were not flux receivers; type wins over the shared modern interface. */
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkNeutron")
    public static void everyControlColumnAttenuatesFluxDespiteSharedReceiverInterface(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NeutronNodeWorld.unloadLevel(level);
        List<RegistryObject<Block>> controlBlocks = List.of(
                ModBlocks.RBMK_CONTROL,
                ModBlocks.RBMK_CONTROL_MOD,
                ModBlocks.RBMK_CONTROL_AUTO,
                ModBlocks.RBMK_CONTROL_REASIM,
                ModBlocks.RBMK_CONTROL_REASIM_AUTO);

        for (int index = 0; index < controlBlocks.size(); index++) {
            BlockPos originPos = helper.absolutePos(new BlockPos(2, 2, 2 + index * 2));
            BlockPos controlPos = originPos.east();
            clearStreamCorridor(level, originPos);
            RBMKColumnBlockEntity origin = placeColumn(level, originPos, ModBlocks.RBMK_BLANK);
            RBMKColumnBlockEntity control = placeColumn(level, controlPos, controlBlocks.get(index));
            control.controlState().setLevel(TEST_CONTROL_LEVEL);

            assertTrue(control instanceof RBMKFluxReceiver,
                    "fixture must retain the shared modern flux-receiver interface overlap");
            assertTrue(control.controlLevel() == TEST_CONTROL_LEVEL,
                    "control layout and level must be operational before the stream test");

            NeutronNodeWorld.StreamWorld streamWorld = NeutronNodeWorld.getOrAddWorld(level);
            RBMKNeutronHandler.RBMKNeutronNode originNode = RBMKNeutronHandler.makeNode(streamWorld, origin);
            streamWorld.addNode(originNode);
            RBMKNeutronHandler.RBMKNeutronStream stream = new RBMKNeutronHandler.RBMKNeutronStream(
                    originNode, new Vec3(1.0D, 0.0D, 0.0D), TEST_FLUX, 1.0D);

            stream.runStreamInteraction(level, streamWorld);
            assertEquals(TEST_FLUX * TEST_CONTROL_LEVEL, stream.getFluxQuantity(),
                    "control column " + control.kind() + " must apply its legacy extraction multiplier");
        }

        NeutronNodeWorld.unloadLevel(level);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkNumerics")
    public static void nonFuelColumnsDoNotEvictActiveNeutronCache(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NeutronNodeWorld.unloadLevel(level);
        try {
            BlockPos pos = helper.absolutePos(new BlockPos(0, 5, 0));
            RBMKColumnBlockEntity rod = placeColumn(level, pos, ModBlocks.RBMK_ROD);
            assertTrue(rod.loadFuelRod(new ItemStack(com.hbm.ntm.registry.ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get())),
                    "load the source-backed fuel rod");
            var world = NeutronNodeWorld.getOrAddWorld(level);
            var source = RBMKNeutronHandler.makeNode(world, rod);
            world.addNode(source);
            rod.receiveFlux(new RBMKNeutronHandler.RBMKNeutronStream(source, new Vec3(1, 0, 0), 100, 1));
            RBMKColumnBlockEntity.serverTick(level, pos, rod.getBlockState(), rod);
            world.removeAllStreams();
            assertEquals(100, rod.lastFluxQuantity(), "source must be active before cleanup");
            for (var block : List.of(ModBlocks.RBMK_CONTROL, ModBlocks.RBMK_CONTROL_AUTO,
                    ModBlocks.RBMK_MODERATOR, ModBlocks.RBMK_REFLECTOR, ModBlocks.RBMK_ABSORBER,
                    ModBlocks.RBMK_BLANK, ModBlocks.RBMK_BOILER)) {
                RBMKColumnBlockEntity neighbor = placeColumn(level, pos.east(), block);
                var node = RBMKNeutronHandler.makeNode(world, neighbor);
                world.addNode(node);
                for (int cleanup = 0; cleanup < 3; cleanup++) {
                    world.cleanNodes();
                    assertTrue(world.getNode(pos) == source,
                            neighbor.kind() + " must not invalidate the active fuel node");
                    assertTrue(world.getNode(pos.east()) == node,
                            neighbor.kind() + " must retain its cache near active fuel");
                }
            }
            // An actually inactive ordinary rod still clears only its straight paths.
            rod.manualUnloadFuelRod();
            var diagonalColumn = placeColumn(level, pos.offset(1, 0, 1), ModBlocks.RBMK_BLANK);
            var diagonal = RBMKNeutronHandler.makeNode(world, diagonalColumn);
            world.addNode(diagonal);
            List<BlockPos> stale = source.collectStaleNodePositions(world);
            assertTrue(stale.contains(pos.east()), "inactive ordinary rod clears cardinal neighbors");
            assertTrue(!stale.contains(diagonal.getPos()), "ordinary rod must not use ReaSim disk invalidation");
        } finally {
            NeutronNodeWorld.unloadLevel(level);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkNumerics")
    public static void fuelHeatAndBinarySnapshotsFollowLegacyTickOrder(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(0, 5, 0));
        RBMKColumnBlockEntity rod = placeColumn(level, pos, ModBlocks.RBMK_ROD);
        var data = new net.minecraft.nbt.CompoundTag();
        data.putDouble(RBMKColumnBlockEntity.TAG_HEAT, 300);
        rod.load(data);
        var fuel = new ItemStack(com.hbm.ntm.registry.ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get());
        var item = (com.hbm.ntm.item.RBMKFuelRodItem) fuel.getItem();
        var state = item.getState(fuel);
        state.setCoreHeat(500);
        state.setHullHeat(500);
        item.setState(fuel, state);
        assertTrue(rod.loadFuelRod(fuel), "load heated test rod");
        rod.setCraneIndicator(10);
        // Hand-evaluated from 1.7.10: provision = (hull-column)/2 * .2;
        // diffusion = (core-hull)/2 * .02; then isolated passive cooling = 2.5.
        double[] columnTrace = {317.5, 331.27, 342.07187};
        double[] hullTrace = {480, 463.93, 450.98683};
        var sync = new com.hbm.ntm.network.HbmTileBinarySyncState();
        var receiver = RBMKColumnBlockEntity.create(pos, rod.getBlockState());
        double expectedCore = 500;
        double expectedHull = 500;
        double expectedColumn = 300;
        for (int tick = 0; tick < 120; tick++) {
            double transfer = Math.max(0, (expectedCore - expectedHull) / 2) * 0.02;
            expectedCore -= transfer;
            expectedHull += transfer;
            double provision = Math.max(0, (expectedHull - expectedColumn) / 2) * 0.2;
            expectedHull -= provision;
            expectedColumn = Math.max(20, expectedColumn + provision - 2.5);
            if (tick < columnTrace.length) {
                assertNear(columnTrace[tick], expectedColumn, "hand-evaluated source column trace");
                assertNear(hullTrace[tick], expectedHull, "hand-evaluated source hull trace");
            }
            RBMKColumnBlockEntity.serverTick(level, pos, rod.getBlockState(), rod);
            assertNear(expectedColumn, rod.heat(), "source column heat at tick " + tick);
            assertNear(expectedHull, item.getState(rod.rodMenuItems().getStackInSlot(0)).hullHeat(),
                    "source hull heat at tick " + tick);
            assertEquals(Math.max(0, 9 - tick), rod.craneIndicator(), "thermal callback must preserve crane countdown");
            var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            try {
                rod.serializeLegacyBufPacket(buffer);
                byte[] bytes = new byte[buffer.readableBytes()];
                buffer.getBytes(buffer.readerIndex(), bytes);
                assertTrue(sync.shouldSend(bytes, tick), "changed numerical snapshots send every tick");
                receiver.deserializeLegacyBufPacket(buffer);
                assertNear(expectedColumn, receiver.heat(), "binary snapshot carries current column heat");
                assertTrue(buffer.readableBytes() == 0, "fuel snapshot consumes the full packet");
                // Inspect the decoded state without requiring an operational
                // world layout on this unattached client-side packet receiver.
                var saved = receiver.saveWithoutMetadata();
                var syncedFuel = ItemStack.of(saved.getCompound(RBMKColumnBlockEntity.TAG_FUEL_ROD));
                assertTrue(syncedFuel.getItem() == item, "fuel identity must survive binary state sync");
                assertNear(expectedHull, item.getState(syncedFuel).hullHeat(),
                        "fuel hull values must update without reopening a menu or reloading the chunk");
                assertNear(expectedCore, item.getState(syncedFuel).coreHeat(), "synced fuel core heat at tick " + tick);
            } finally {
                buffer.release();
            }
        }
        NeutronNodeWorld.unloadLevel(level);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkNumerics")
    public static void fuelColumnCoolsBeforeCheckingMeltdown(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(0, 5, 0));
        RBMKColumnBlockEntity rod = placeColumn(level, pos, ModBlocks.RBMK_ROD);
        RBMKColumnBlockEntity neighbor = placeColumn(level, pos.east(), ModBlocks.RBMK_BLANK);
        var data = new net.minecraft.nbt.CompoundTag();
        data.putDouble(RBMKColumnBlockEntity.TAG_HEAT, 1499);
        rod.load(data);
        var fuel = new ItemStack(com.hbm.ntm.registry.ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get());
        var item = (com.hbm.ntm.item.RBMKFuelRodItem) fuel.getItem();
        var state = item.getState(fuel);
        state.setCoreHeat(2000);
        state.setHullHeat(2000);
        item.setState(fuel, state);
        assertTrue(rod.loadFuelRod(fuel), "load boundary test rod");
        RBMKColumnBlockEntity.serverTick(level, pos, rod.getBlockState(), rod);
        assertTrue(level.getBlockEntity(pos) == rod && rod.hasFuelRod(), "source thermal step prevents premature meltdown");
        assertNear(1394.29, rod.heat(), "1549.1 after provision, 1396.19 after diffusion, 1394.29 after cooling");
        assertNear(172.91, neighbor.heat(), "neighbor receives heat provided in this same tick");
        NeutronNodeWorld.unloadLevel(level);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkNumerics")
    public static void boilerAndAutomaticControlRunBeforeBaseCooling(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(0, 5, 0));
        RBMKColumnBlockEntity boiler = placeColumn(level, pos, ModBlocks.RBMK_BOILER);
        var data = new net.minecraft.nbt.CompoundTag();
        data.putDouble(RBMKColumnBlockEntity.TAG_HEAT, 120);
        boiler.load(data);
        boiler.boilerFeedTank().setFill(1000);
        RBMKColumnBlockEntity.serverTick(level, pos, boiler.getBlockState(), boiler);
        assertEquals(800, boiler.boilerFeedTank().getFill(), "boil at 120C before base cooling");
        assertEquals(20000, boiler.boilerSteamTank().getFill(), "legacy steam output at 120C");
        assertNear(97.5, boiler.heat(), "boiler then passively cools from 100C");
        var control = placeColumn(level, pos.offset(3, 0, 0), ModBlocks.RBMK_CONTROL_AUTO);
        data = new net.minecraft.nbt.CompoundTag();
        data.putDouble(RBMKColumnBlockEntity.TAG_HEAT, 400);
        data.putDouble(RBMKColumnBlockEntity.TAG_HEAT_LOWER, 100);
        data.putDouble(RBMKColumnBlockEntity.TAG_HEAT_UPPER, 500);
        data.putDouble(RBMKColumnBlockEntity.TAG_LEVEL_LOWER, 0);
        data.putDouble(RBMKColumnBlockEntity.TAG_LEVEL_UPPER, 100);
        data.putInt(RBMKColumnBlockEntity.TAG_FUNCTION, 0);
        control.load(data);
        RBMKColumnBlockEntity.serverTick(level, control.getBlockPos(), control.getBlockState(), control);
        assertNear(0.75, control.controlState().targetLevel(), "automatic control samples heat before cooling");
        assertNear(397.5, control.heat(), "control still receives base cooling");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkNumerics")
    public static void reasimCoolingPrecedesBoiling(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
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
            var column = placeColumn(level, pos, ModBlocks.RBMK_BLANK);
            var data = new net.minecraft.nbt.CompoundTag();
            data.putDouble(RBMKColumnBlockEntity.TAG_HEAT, 102);
            data.putInt(RBMKColumnBlockEntity.TAG_REASIM_WATER, 100);
            column.load(data);
            RBMKColumnBlockEntity.serverTick(level, pos, column.getBlockState(), column);
            assertNear(99.5, column.heat(), "cooling crosses boiling threshold first");
            assertEquals(100, column.reasimWater(), "no boiling below 100C after passive cooling");
            assertEquals(0, column.reasimSteam(), "no steam generated below cooled threshold");
        } finally {
            level.getGameRules().getRule(key).set(original, level.getServer());
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkNumerics")
    public static void fullBoilerVentsBeforeCapacityClamp(GameTestHelper helper) {
        var settings = com.hbm.ntm.neutron.RBMKRuntimeSettings.legacyDefaults();
        var thermal = new com.hbm.ntm.neutron.RBMKThermalState();
        thermal.setHeat(120);
        var boiler = new com.hbm.ntm.neutron.RBMKBoilerState();
        boiler.setFeedFill(1000);
        boiler.setSteamFill(boiler.steamMax());
        var tick = com.hbm.ntm.neutron.RBMKBoilerRuntime.tickBoiler(settings, thermal, boiler, () -> 23);
        assertTrue(tick.vented(), "full boiler must vent produced excess steam");
        assertEquals(boiler.steamMax(), boiler.steamFill(), "steam remains at capacity");
        assertEquals(23, boiler.ventDelay(), "legacy vent cooldown is scheduled");
        thermal.setHeat(120);
        assertTrue(!com.hbm.ntm.neutron.RBMKBoilerRuntime.tickBoiler(settings, thermal, boiler, () -> 29).vented(),
                "full boiler respects vent cooldown");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkNumerics")
    public static void neutronStreamsRunAtServerStartForAllTypes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NeutronNodeWorld.unloadLevel(level);
        try {
            BlockPos pos = helper.absolutePos(new BlockPos(0, 5, 0));
            var column = placeColumn(level, pos, ModBlocks.RBMK_BLANK);
            int[] interactions = {0};
            for (var type : List.of(com.hbm.ntm.neutron.NeutronType.RBMK, com.hbm.ntm.neutron.NeutronType.PILE)) {
                var node = new com.hbm.ntm.neutron.NeutronNode(column, type) {};
                new com.hbm.ntm.neutron.NeutronStream(node, new Vec3(1, 0, 0), 1, 1, type) {
                    @Override
                    public void runStreamInteraction(net.minecraft.world.level.Level world,
                            NeutronNodeWorld.StreamWorld streams) {
                        interactions[0]++;
                    }
                };
            }
            var event = new net.minecraftforge.event.TickEvent.ServerTickEvent(
                    net.minecraftforge.event.TickEvent.Phase.START, () -> true, level.getServer());
            com.hbm.ntm.event.CommonForgeEvents.onServerTick(event);
            assertEquals(2, interactions[0], "RBMK and PILE queued streams are consumed before column ticks");
            assertEquals(0, NeutronNodeWorld.getDiagnostics(level).streams(), "consumed streams are cleared");
        } finally {
            NeutronNodeWorld.unloadLevel(level);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkNumerics")
    public static void previousTickFluxUsesControlBeforeItsNextMovement(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NeutronNodeWorld.unloadLevel(level);
        try {
            BlockPos pos = helper.absolutePos(new BlockPos(0, 5, 0));
            clearStreamCorridor(level, pos);
            var origin = placeColumn(level, pos, ModBlocks.RBMK_ROD);
            var control = placeColumn(level, pos.east(), ModBlocks.RBMK_CONTROL);
            var target = placeColumn(level, pos.east(2), ModBlocks.RBMK_ROD);
            assertTrue(origin.loadFuelRod(new ItemStack(com.hbm.ntm.registry.ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get())),
                    "origin has fuel");
            assertTrue(target.loadFuelRod(new ItemStack(com.hbm.ntm.registry.ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get())),
                    "target has fuel");
            control.controlState().setLevel(0.25);
            control.controlState().setTargetLevel(1);
            var world = NeutronNodeWorld.getOrAddWorld(level);
            var source = RBMKNeutronHandler.makeNode(world, origin);
            world.addNode(source);
            new RBMKNeutronHandler.RBMKNeutronStream(source, new Vec3(1, 0, 0), 100, 1);
            com.hbm.ntm.event.CommonForgeEvents.onServerTick(new net.minecraftforge.event.TickEvent.ServerTickEvent(
                    net.minecraftforge.event.TickEvent.Phase.START, () -> true, level.getServer()));
            RBMKColumnBlockEntity.serverTick(level, control.getBlockPos(), control.getBlockState(), control);
            assertTrue(control.controlLevel() > 0.25, "control has moved during this tick");
            RBMKColumnBlockEntity.serverTick(level, target.getBlockPos(), target.getBlockState(), target);
            assertEquals(25, target.lastFluxQuantity(), "fuel consumes previous tick's flux before control movement");
        } finally {
            NeutronNodeWorld.unloadLevel(level);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkDebris")
    public static void coriumDoesNotTrapReactorDebrisLaunch(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(0, 3, 0));
        BlockState corium = ModBlocks.CORIUM_BLOCK.get().defaultBlockState();
        for (int x = -3; x <= 5; x++) {
            for (int z = -3; z <= 5; z++) {
                for (int y = 0; y <= 8; y++) {
                    level.setBlock(origin.offset(x, y, z), y < 4 ? corium : Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
                }
            }
        }
        for (var type : com.hbm.ntm.neutron.RBMKDebrisPlanner.RBMKDebrisType.values()) {
            var debris = new com.hbm.ntm.entity.projectile.RBMKDebrisEntity(level,
                    origin.getX() + 0.5, origin.getY() + 0.2, origin.getZ() + 0.5, type);
            assertDebrisEscapesCorium(debris, corium, origin);
        }
        for (var type : com.hbm.ntm.neutron.RBMKDebrisPlanner.ZirnoxDebrisType.values()) {
            var debris = new com.hbm.ntm.entity.projectile.ZirnoxDebrisEntity(level,
                    origin.getX() + 0.5, origin.getY() + 0.2, origin.getZ() + 0.5, type);
            assertDebrisEscapesCorium(debris, corium, origin);
        }
        helper.succeed();
    }

    private static void assertDebrisEscapesCorium(net.minecraft.world.entity.Entity debris,
            BlockState corium, BlockPos origin) {
        // Exercise the real CoriumFinite collision callback before movement,
        // as happens to scrap born inside the newly melted fuel column.
        corium.entityInside(debris.level(), origin, debris);
        debris.setDeltaMovement(0.35, 0.8, 0.15);
        for (int tick = 1; tick <= 8; tick++) {
            Vec3 before = debris.position();
            debris.tick();
            Vec3 moved = debris.position().subtract(before);
            assertNear(0.35, moved.x, "corium must not shrink or reverse debris X velocity");
            assertNear(0.8 - 0.04 * tick, moved.y, "corium must not trap debris above the molten core");
            assertNear(0.15, moved.z, "corium must not shrink or reverse debris Z velocity");
        }
        assertTrue(debris.getY() > origin.getY() + 4, "scrap must fly out of the corium column");
        debris.discard();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkDebris")
    public static void rbmkDebrisStopsRotatingAfterLandingAndReboundsOffWalls(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(0, 3, 0));
        for (int x = -2; x <= 3; x++) {
            for (int z = -2; z <= 2; z++) {
                level.setBlock(origin.offset(x, 0, z), Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                for (int y = 1; y <= 7; y++) {
                    level.setBlock(origin.offset(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
                }
            }
        }
        for (var type : com.hbm.ntm.neutron.RBMKDebrisPlanner.RBMKDebrisType.values()) {
            var debris = new com.hbm.ntm.entity.projectile.RBMKDebrisEntity(level,
                    origin.getX() + 0.5, origin.getY() + 4, origin.getZ() + 0.5, type);
            float rotation = debris.debrisRotation;
            debris.tick();
            assertTrue(Math.abs(net.minecraft.util.Mth.wrapDegrees(debris.debrisRotation - rotation) - 10) < 0.0001,
                    "source debris tumbles while airborne");
            for (int tick = 0; tick < 40 && !debris.onGround(); tick++) debris.tick();
            assertTrue(debris.onGround(), "all RBMK debris sizes must land on a solid surface");
            rotation = debris.debrisRotation;
            double landedY = debris.getY();
            for (int tick = 0; tick < 20; tick++) debris.tick();
            assertNear(rotation, debris.debrisRotation, "landed debris must stop rotating");
            assertNear(rotation, debris.debrisRotationO, "landed renderer interpolation must also stop");
            assertNear(landedY, debris.getY(), "landed debris must stay at rest");
            debris.discard();
        }
        level.setBlock(origin.offset(2, 2, 0), Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
        var debris = new com.hbm.ntm.entity.projectile.RBMKDebrisEntity(level,
                origin.getX() + 1.5, origin.getY() + 2, origin.getZ() + 0.5,
                com.hbm.ntm.neutron.RBMKDebrisPlanner.RBMKDebrisType.FUEL);
        debris.setDeltaMovement(1, 0, 0);
        debris.tick();
        assertNear(-0.75, debris.getDeltaMovement().x, "real walls keep the legacy horizontal rebound");
        debris.discard();
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkDebris")
    public static void rbmkDebrisTypePacketsRefreshCollisionDimensions(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var source = new com.hbm.ntm.entity.projectile.RBMKDebrisEntity(level);
        var replica = new com.hbm.ntm.entity.projectile.RBMKDebrisEntity(level);
        assertNear(0.5, replica.getBbWidth(), "default BLANK collision width is ready before metadata arrives");
        assertNear(0.5, replica.getBbHeight(), "default BLANK collision height is ready before metadata arrives");
        for (var type : com.hbm.ntm.neutron.RBMKDebrisPlanner.RBMKDebrisType.values()) {
            source.setDebrisType(type);
            var updates = source.getEntityData().packDirty();
            if (updates != null) replica.getEntityData().assignValues(updates);
            var plan = com.hbm.ntm.neutron.RBMKDebrisPlanner.rbmk(type);
            assertNear(plan.width(), replica.getBbWidth(), "synced debris type must update collision width");
            assertNear(plan.height(), replica.getBbHeight(), "synced debris type must update collision height");
        }
        source.discard();
        replica.discard();
        helper.succeed();
    }

    private static void assertNear(double expected, double actual, String message) {
        if (Math.abs(expected - actual) > 1.0E-8 || !Double.isFinite(actual)) {
            throw new AssertionError(message + ": expected " + expected + ", got " + actual);
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkMeltdownPerformance", timeoutTicks = 600)
    public static void largeMeltdownPreservesBlocksDebrisAndRandomSequence(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        var chunks = new java.util.LinkedHashSet<net.minecraft.world.level.ChunkPos>();
        for (int size : new int[]{8, 16, 32}) {
            BlockPos origin = helper.absolutePos(new BlockPos(128 + size * 4, 30, 128));
            for (int x = (origin.getX() - 2) >> 4; x <= (origin.getX() + size + 2) >> 4; x++) {
                for (int z = (origin.getZ() - 2) >> 4; z <= (origin.getZ() + size + 2) >> 4; z++) {
                    var chunk = new net.minecraft.world.level.ChunkPos(x, z);
                    chunks.add(chunk);
                    level.setChunkForced(x, z, true);
                }
            }
        }
        helper.startSequence().thenWaitUntil(() -> {
            for (var chunk : chunks) {
                helper.assertTrue(level.isPositionEntityTicking(chunk.getMiddleBlockPosition(80)),
                        "large meltdown fixture waits for real entity-ticking chunks: " + chunk);
            }
        }).thenExecute(() -> {
            try {
                runLargeMeltdownParityScenarios(helper);
            } catch (Exception exception) {
                throw new RuntimeException(exception);
            } finally {
                for (var chunk : chunks) level.setChunkForced(chunk.x, chunk.z, false);
            }
        }).thenSucceed();
    }

    private static void runLargeMeltdownParityScenarios(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        try (var recording = new jdk.jfr.Recording(jdk.jfr.Configuration.getConfiguration("profile"))) {
            recording.setName("RBMK large meltdown");
            recording.enable("jdk.ExecutionSample").withPeriod(java.time.Duration.ofMillis(2));
            recording.start();
            for (int size : new int[]{8, 16, 32}) {
                BlockPos origin = helper.absolutePos(new BlockPos(128 + size * 4, 30, 128));
                var columns = new java.util.ArrayList<RBMKColumnBlockEntity>();
                for (int x = -1; x <= size; x++) {
                    for (int z = -1; z <= size; z++) {
                        for (int y = 0; y <= 9; y++) {
                            level.setBlock(origin.offset(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
                        }
                    }
                }
                for (int x = 0; x < size; x++) {
                    for (int z = 0; z < size; z++) {
                        var block = switch ((x + z) % 4) {
                            case 0 -> ModBlocks.RBMK_ROD_MOD;
                            case 1 -> ModBlocks.RBMK_BOILER;
                            case 2 -> ModBlocks.RBMK_MODERATOR;
                            default -> ModBlocks.RBMK_CONTROL;
                        };
                        var column = placeColumn(level, origin.offset(x, 0, z), block);
                        if (block == ModBlocks.RBMK_ROD_MOD) {
                            assertTrue(column.loadFuelRod(new ItemStack(com.hbm.ntm.registry.ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get())),
                                    "performance fixture loads real fuel");
                        }
                        columns.add(column);
                    }
                }
                level.random.setSeed(0x52424d4bL + size);
                long started = System.nanoTime();
                columns.get(0).triggerLegacyMeltdown();
                long elapsed = System.nanoTime() - started;
                var region = new net.minecraft.world.phys.AABB(origin.offset(-2, -2, -2), origin.offset(size + 2, 15, size + 2));
                var debris = new java.util.ArrayList<com.hbm.ntm.entity.projectile.RBMKDebrisEntity>();
                // The fixture waits for real entity-ticking chunks before spawning.
                for (var entity : level.getAllEntities()) {
                    if (entity instanceof com.hbm.ntm.entity.projectile.RBMKDebrisEntity part && region.contains(part.position())) debris.add(part);
                }
                assertTrue(debris.size() > size * size, "large meltdown retains every source debris spawn");
                var outcomes = new java.util.ArrayList<String>();
                for (int x = 0; x < size; x++) {
                    for (int z = 0; z < size; z++) {
                        assertTrue(level.getBlockEntity(origin.offset(x, 0, z)) == null, "every connected column melts in the original call");
                        for (int y = 0; y <= RBMKStructureDimensions.columnHeightAboveCore() + 1; y++) {
                            outcomes.add(x + "," + y + "," + z + ":" + level.getBlockState(origin.offset(x, y, z)));
                        }
                    }
                }
                var counts = new java.util.EnumMap<com.hbm.ntm.neutron.RBMKDebrisPlanner.RBMKDebrisType, Integer>(
                        com.hbm.ntm.neutron.RBMKDebrisPlanner.RBMKDebrisType.class);
                for (var part : debris) {
                    Vec3 position = part.position().subtract(Vec3.atLowerCornerOf(origin));
                    outcomes.add(part.getDebrisType() + ":" + position + ":" + part.getDeltaMovement());
                    counts.merge(part.getDebrisType(), 1, Integer::sum);
                }
                outcomes.sort(String::compareTo);
                var digest = java.security.MessageDigest.getInstance("SHA-256");
                for (String outcome : outcomes) digest.update((outcome + "\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
                String hash = java.util.HexFormat.of().formatHex(digest.digest());
                long randomSuccessor = level.random.nextLong();
                String expectedHash = switch (size) {
                    case 8 -> "6cb403c89b9c6f09b36eac3ce3c1ca157c5fa55a754f421b584e1f8ec66d65d5";
                    case 16 -> "7b9a0d78321f42028130c5520017a56746feec93cf4fec972f14425605669055";
                    case 32 -> "6293d9a5142affc796e4d496e6496e79fc8ea53a9776d1a076e66290d2be861b";
                    default -> throw new IllegalArgumentException("Missing pre-optimization baseline for " + size);
                };
                long expectedRandom = switch (size) {
                    case 8 -> -7190878592890999775L;
                    case 16 -> -7293611734622630785L;
                    case 32 -> 1853386917958191966L;
                    default -> throw new IllegalArgumentException();
                };
                assertTrue(expectedHash.equals(hash), "large meltdown preserves the recorded pre-optimization blocks and every debris type/position/velocity: size="
                        + size + ", actual=" + hash);
                assertTrue(expectedRandom == randomSuccessor, "large meltdown preserves RNG consumption: size=" + size);
                long debrisStarted = System.nanoTime();
                for (int tick = 0; tick < 12; tick++) {
                    for (var part : debris) if (!part.isRemoved()) part.tick();
                }
                long debrisElapsed = System.nanoTime() - debrisStarted;
                long steadyStarted = System.nanoTime();
                var threadBean = java.lang.management.ManagementFactory.getThreadMXBean();
                long steadyCpuStarted = threadBean.getCurrentThreadCpuTime();
                for (int tick = 0; tick < 120; tick++) {
                    for (var part : debris) if (!part.isRemoved()) part.tick();
                }
                long steadyElapsed = System.nanoTime() - steadyStarted;
                long steadyCpu = threadBean.getCurrentThreadCpuTime() - steadyCpuStarted;
                com.hbm.ntm.HbmNtm.LOGGER.info("RBMK_MELTDOWN_PROFILE size={} columns={} meltdownMs={} debris={} debris12TicksMs={} counts={} outcome={} nextRandom={}",
                        size, columns.size(), elapsed / 1_000_000.0, debris.size(), debrisElapsed / 1_000_000.0, counts, hash, randomSuccessor);
                com.hbm.ntm.HbmNtm.LOGGER.info("RBMK_MELTDOWN_STEADY_PROFILE size={} debris={} ticks=120 wallMs={} cpuMs={}",
                        size, debris.size(), steadyElapsed / 1_000_000.0, steadyCpu / 1_000_000.0);
                for (var part : debris) part.discard();
            }
            recording.stop();
            recording.dump(java.nio.file.Path.of("rbmk-large-meltdown.jfr"));
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkMeltdownPerformance")
    public static void sharedMeltdownNetworksAreReadOnceWithoutChangingDamageSnapshots(GameTestHelper helper) throws Exception {
        var water = com.hbm.ntm.fluid.HbmFluids.WATER;
        class CountingNet extends com.hbm.ntm.fluid.HbmFluidNet {
            int linkReads;
            int receiverReads;
            CountingNet() { super(water); }
            @Override public java.util.Set<com.hbm.ntm.fluid.HbmFluidNode> getLinks() {
                linkReads++;
                return super.getLinks();
            }
            @Override public synchronized java.util.List<com.hbm.ntm.fluid.HbmFluidReceiver> getSubscribedReceivers() {
                receiverReads++;
                return super.getSubscribedReceivers();
            }
        }
        var first = new CountingNet();
        var second = new CountingNet();
        var invalid = new CountingNet(); invalid.invalidate();
        for (int i = 0; i < 4096; i++) {
            var node = new com.hbm.ntm.fluid.HbmFluidNode(new BlockPos(i, 100, 0), water, java.util.Set.of());
            (i < 3072 ? first : second).forceJoinLink(node);
        }
        var receiverA = placeColumn(helper.getLevel(), helper.absolutePos(new BlockPos(1, 10, 1)), ModBlocks.RBMK_BOILER);
        var receiverB = placeColumn(helper.getLevel(), helper.absolutePos(new BlockPos(3, 10, 1)), ModBlocks.RBMK_BOILER);
        first.addReceiver(receiverA); first.addReceiver(receiverB); second.addReceiver(receiverB);
        var expectedNodes = new java.util.LinkedHashSet<com.hbm.ntm.fluid.HbmFluidNode>();
        var expectedReceivers = new java.util.LinkedHashSet<net.minecraft.world.level.block.entity.BlockEntity>();
        var columns = new java.util.ArrayList<RBMKColumnBlockEntity>();
        for (int i = 0; i < 1024; i++) {
            var net = switch (i % 4) { case 0 -> second; case 1 -> invalid; default -> first; };
            columns.add(new RBMKColumnBlockEntity(new BlockPos(i, 0, 0), ModBlocks.RBMK_BOILER.get().defaultBlockState()) {
                @Override protected java.util.List<com.hbm.ntm.fluid.FluidType> getFluidNodeTypes() { return java.util.List.of(water); }
                @Override public com.hbm.ntm.fluid.HbmFluidNet getFluidNet(com.hbm.ntm.fluid.FluidType type) { return net; }
            });
        }
        long referenceStarted = System.nanoTime();
        for (var column : columns) {
            var net = column.getFluidNet(water);
            if (!net.isValid()) continue;
            expectedNodes.addAll(net.getLinks());
            for (var receiver : net.getSubscribedReceivers()) {
                if (receiver instanceof net.minecraft.world.level.block.entity.BlockEntity be) expectedReceivers.add(be);
            }
        }
        long referenceNanos = System.nanoTime() - referenceStarted;
        int oldReads = first.linkReads + second.linkReads;
        first.linkReads = second.linkReads = first.receiverReads = second.receiverReads = 0;
        var collect = RBMKColumnBlockEntity.class.getDeclaredMethod("collectMeltdownFluidNetworks", java.util.List.class);
        collect.setAccessible(true);
        long optimizedStarted = System.nanoTime();
        Object snapshot = collect.invoke(receiverA, columns);
        long optimizedNanos = System.nanoTime() - optimizedStarted;
        var nodes = snapshot.getClass().getDeclaredMethod("pipeNodes"); nodes.setAccessible(true);
        var receivers = snapshot.getClass().getDeclaredMethod("receivers"); receivers.setAccessible(true);
        assertTrue(expectedNodes.equals(nodes.invoke(snapshot)), "shared-net optimization keeps exactly the same overpressure pipe union");
        assertTrue(expectedReceivers.equals(receivers.invoke(snapshot)), "shared-net optimization keeps exactly the same receiver union");
        assertTrue(expectedReceivers.size() == 2, "source shared receivers stay available for overpressure damage");
        assertTrue(first.linkReads == 1 && second.linkReads == 1 && first.receiverReads == 1 && second.receiverReads == 1,
                "each distinct valid network is copied once regardless of connected column count");
        assertTrue(invalid.linkReads == 0 && invalid.receiverReads == 0, "invalid networks remain excluded");
        com.hbm.ntm.HbmNtm.LOGGER.info("RBMK_MELTDOWN_NETWORK_PROFILE columns={} nodes={} oldSnapshotReads={} newSnapshotReads={} referenceMs={} optimizedMs={}",
                columns.size(), expectedNodes.size(), oldReads, first.linkReads + second.linkReads,
                referenceNanos / 1_000_000.0, optimizedNanos / 1_000_000.0);
        helper.succeed();
    }

    private static RBMKColumnBlockEntity placeColumn(ServerLevel level, BlockPos pos,
            RegistryObject<Block> blockObject) {
        Block block = blockObject.get();
        assertTrue(block instanceof RBMKColumnBlock, "RBMK column registry object must use RBMKColumnBlock");
        RBMKColumnBlock columnBlock = (RBMKColumnBlock) block;
        // The empty GameTest template sits in generated terrain. Give the
        // source-backed vertical column the same replaceable space as an
        // ordinary player placement before asking setPlacedBy to fill it.
        for (int height = 0; height <= RBMKStructureDimensions.columnHeightAboveCore(); height++) {
            level.setBlock(pos.above(height), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        BlockState state = block.defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        columnBlock.setPlacedBy(level, pos, state, null, ItemStack.EMPTY);
        assertTrue(level.getBlockEntity(pos) instanceof RBMKColumnBlockEntity,
                "RBMK column placement must create its shared block entity at " + pos + ", got "
                        + level.getBlockState(pos));
        return (RBMKColumnBlockEntity) level.getBlockEntity(pos);
    }

    private static void clearStreamCorridor(ServerLevel level, BlockPos originPos) {
        for (int distance = 0; distance <= RBMKNeutronHandler.settings().fluxRange(); distance++) {
            BlockPos base = originPos.east(distance);
            for (int height = 0; height < RBMKStructureDimensions.neutronScanSegments(); height++) {
                level.setBlock(base.above(height), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkDebrisCollisionIndex")
    public static void debrisCollisionIndexPreservesNativeShapesOrderAndNestedQueries(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var section = new net.minecraft.world.level.entity.EntitySection<net.minecraft.world.entity.Entity>(
                net.minecraft.world.entity.Entity.class, net.minecraft.world.level.entity.Visibility.TICKING);
        var storageField = java.util.Arrays.stream(section.getClass().getDeclaredFields())
                .filter(field -> net.minecraft.util.ClassInstanceMultiMap.class.isAssignableFrom(field.getType())).findFirst().orElseThrow();
        storageField.setAccessible(true);
        assertTrue(storageField.get(section) instanceof com.hbm.ntm.util.HbmCollisionClassInstanceMultiMap,
                "production EntitySection coremod must install the native collision candidate index");
        var all = new java.util.ArrayList<net.minecraft.world.entity.Entity>();
        for (int i = 0; i < 256; i++) {
            var part = new com.hbm.ntm.entity.projectile.RBMKDebrisEntity(level);
            part.setPos(0.5, 1, 0.5); all.add(part); section.add(part);
        }
        var zirnox = new com.hbm.ntm.entity.projectile.ZirnoxDebrisEntity(level);
        zirnox.setPos(0.5, 1, 0.5); all.add(zirnox); section.add(zirnox);
        var boat = net.minecraft.world.entity.EntityType.BOAT.create(level);
        boat.setPos(0.5, 1, 0.5); all.add(boat); section.add(boat);
        // Subclasses are deliberately retained: mods may override solidity.
        var solidSubclass = new com.hbm.ntm.entity.projectile.RBMKDebrisEntity(level) {
            @Override public boolean canBeCollidedWith() { return true; }
        };
        solidSubclass.setPos(0.5, 1, 0.5); all.add(solidSubclass); section.add(solidSubclass);
        net.minecraft.world.level.EntityGetter getter = new net.minecraft.world.level.EntityGetter() {
            @Override public java.util.List<net.minecraft.world.entity.Entity> getEntities(net.minecraft.world.entity.Entity except,
                    net.minecraft.world.phys.AABB bounds, java.util.function.Predicate<? super net.minecraft.world.entity.Entity> predicate) {
                var result = new java.util.ArrayList<net.minecraft.world.entity.Entity>();
                section.getEntities(bounds, entity -> {
                    if (entity != except && predicate.test(entity)) result.add(entity);
                    return net.minecraft.util.AbortableIterationConsumer.Continuation.CONTINUE;
                });
                return result;
            }
            @Override public <T extends net.minecraft.world.entity.Entity> java.util.List<T> getEntities(
                    net.minecraft.world.level.entity.EntityTypeTest<net.minecraft.world.entity.Entity, T> type,
                    net.minecraft.world.phys.AABB bounds, java.util.function.Predicate<? super T> predicate) {
                var result = new java.util.ArrayList<T>();
                section.getEntities(type, bounds, entity -> {
                    if (predicate.test(entity)) result.add(entity);
                    return net.minecraft.util.AbortableIterationConsumer.Continuation.CONTINUE;
                });
                return result;
            }
            @Override public java.util.List<? extends net.minecraft.world.entity.player.Player> players() { return java.util.List.of(); }
        };
        var bounds = new net.minecraft.world.phys.AABB(-2, 0, -2, 2, 4, 2);
        var mover = new com.hbm.ntm.entity.projectile.RBMKDebrisEntity(level);
        var nativeMover = new com.hbm.ntm.entity.projectile.RBMKDebrisEntity(level) {};
        for (int pass = 0; pass < 3; pass++) {
            var nativeShapes = getter.getEntityCollisions(nativeMover, bounds).stream().map(net.minecraft.world.phys.shapes.VoxelShape::bounds).toList();
            var indexedShapes = getter.getEntityCollisions(mover, bounds).stream().map(net.minecraft.world.phys.shapes.VoxelShape::bounds).toList();
            assertTrue(nativeShapes.equals(indexedShapes), "indexed and native collision shapes/order match through lifecycle changes");
            assertTrue(((net.minecraft.world.level.EntityGetter) getter).getEntities((net.minecraft.world.entity.Entity) null, bounds, entity -> true).size() == all.size(), "ordinary queries still include every scrap");
            int[] predicateCalls = {0};
            var indexed = com.hbm.ntm.util.HbmDebrisCollisionQuery.getEntities(getter, mover, bounds, entity -> {
                predicateCalls[0]++;
                assertTrue(((net.minecraft.world.level.EntityGetter) getter).getEntities((net.minecraft.world.entity.Entity) null, bounds, nested -> true).size() == all.size(),
                        "nested predicate queries see all scraps without leaking the optimization scope");
                return mover.canCollideWith(entity);
            });
            assertTrue(indexed.size() == nativeShapes.size(), "indexed predicate preserves every real collider");
            assertTrue(predicateCalls[0] <= 3, "collision broad-phase must not rescan the 257 non-solid scraps");
            if (pass == 0) {
                section.remove(boat); all.remove(boat);
            } else if (pass == 1) {
                section.add(boat); all.add(boat);
                boat.setPos(100, 1, 100);
                section.remove(boat); all.remove(boat);
                boat.setPos(0.5, 1, 0.5); section.add(boat); all.add(boat);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkNaturalMeltdown", timeoutTicks = 600)
    public static void largeMeltdownNaturalTicksKeepAllAftermathActive(GameTestHelper helper) {
        var level = helper.getLevel();
        int size = 32;
        BlockPos origin = helper.absolutePos(new BlockPos(192, 30, 192));
        var chunks = new java.util.LinkedHashSet<net.minecraft.world.level.ChunkPos>();
        for (int x = (origin.getX() - 16) >> 4; x <= (origin.getX() + size + 16) >> 4; x++) {
            for (int z = (origin.getZ() - 16) >> 4; z <= (origin.getZ() + size + 16) >> 4; z++) {
                var chunk = new net.minecraft.world.level.ChunkPos(x, z);
                chunks.add(chunk); level.setChunkForced(x, z, true);
            }
        }
        jdk.jfr.Recording[] recording = {null};
        helper.startSequence().thenWaitUntil(() -> {
            for (var chunk : chunks) helper.assertTrue(level.isPositionEntityTicking(chunk.getMiddleBlockPosition(80)),
                    "natural meltdown fixture waits for ticking chunks");
        }).thenExecute(() -> {
            for (int x = -1; x <= size; x++) {
                for (int z = -1; z <= size; z++) {
                    level.setBlock(origin.offset(x, -1, z), Blocks.STONE.defaultBlockState(), Block.UPDATE_NONE);
                    for (int y = 0; y <= 10; y++) level.setBlock(origin.offset(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_NONE);
                }
            }
            RBMKColumnBlockEntity trigger = null;
            for (int x = 0; x < size; x++) {
                for (int z = 0; z < size; z++) {
                    var block = switch ((x + z) % 4) {
                        case 0 -> ModBlocks.RBMK_ROD_MOD;
                        case 1 -> ModBlocks.RBMK_BOILER;
                        case 2 -> ModBlocks.RBMK_MODERATOR;
                        default -> ModBlocks.RBMK_CONTROL;
                    };
                    var column = placeColumn(level, origin.offset(x, 0, z), block);
                    if (block == ModBlocks.RBMK_ROD_MOD) helper.assertTrue(column.loadFuelRod(
                            new ItemStack(com.hbm.ntm.registry.ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get())), "natural fixture loads real fuel");
                    if (trigger == null) trigger = column;
                }
            }
            try {
                recording[0] = new jdk.jfr.Recording(jdk.jfr.Configuration.getConfiguration("profile"));
                recording[0].start();
            } catch (Exception exception) { throw new RuntimeException(exception); }
            trigger.triggerLegacyMeltdown();
            long count = 0;
            for (var entity : level.getAllEntities()) {
                if (entity instanceof com.hbm.ntm.entity.projectile.RBMKDebrisEntity) count++;
            }
            helper.assertTrue(count > 2500, "natural meltdown retains thousands of full entities");
        }).thenIdle(140).thenExecute(() -> {
            var times = level.getServer().tickTimes.clone();
            java.util.Arrays.sort(times);
            double mean = java.util.Arrays.stream(times).average().orElseThrow() / 1_000_000;
            int count = 0;
            for (var entity : level.getAllEntities()) {
                if (entity instanceof com.hbm.ntm.entity.projectile.RBMKDebrisEntity) count++;
            }
            helper.assertTrue(count > 2500, "natural simulation must not cull scrap to meet a performance target");
            com.hbm.ntm.HbmNtm.LOGGER.info("RBMK_MELTDOWN_NATURAL_PROFILE columns=1024 ticks=100 meanMs={} p95Ms={} maxMs={} debris={}",
                    mean, times[94] / 1_000_000.0, times[99] / 1_000_000.0, count);
            try {
                recording[0].stop(); recording[0].dump(java.nio.file.Path.of("rbmk-natural-meltdown.jfr")); recording[0].close();
            } catch (Exception exception) { throw new RuntimeException(exception); }
            finally { for (var chunk : chunks) level.setChunkForced(chunk.x, chunk.z, false); }
        }).thenSucceed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkFuelRecovery")
    public static void everyFuelRodBarTracksRemainingFuel(GameTestHelper helper) {
        for (var entry : com.hbm.ntm.neutron.RBMKFuelRodRegistry.all()) {
            var item = (com.hbm.ntm.item.RBMKFuelRodItem) com.hbm.ntm.registry.ModItems.legacyItem(entry.legacyRodId()).get();
            var stack = new ItemStack(item);
            assertTrue(!item.isBarVisible(stack), "fresh rod has no depletion bar");
            assertEquals(13, item.getBarWidth(stack), "fresh rod has full yield");
            assertTrue(stack.getTag() == null, "rendering a fresh rod must not initialize NBT");
            stack.setHoverName(net.minecraft.network.chat.Component.literal("Named fuel"));
            var customTag = stack.getTag().copy();
            assertTrue(!item.isBarVisible(stack), "unrelated NBT does not deplete a fresh rod");
            assertEquals(13, item.getBarWidth(stack), "named rod with no yield field has full yield");
            assertTrue(customTag.equals(stack.getTag()), "rendering preserves unrelated NBT without adding defaults");
            for (double remaining : new double[] {0.99D, 0.8D, 0.5D, 0.2D, 0.0D}) {
                var state = com.hbm.ntm.neutron.RBMKFuelRodState.fresh(item.getSpec());
                state.setRemainingYield(item.getSpec().totalYield() * remaining);
                item.setState(stack, state);
                assertTrue(item.isBarVisible(stack), "partial and explicitly exhausted rods have a bar");
                assertEquals(Math.round((float) (13.0D * remaining)), item.getBarWidth(stack),
                        "remaining fuel bar " + entry.legacyRodId() + "/" + remaining);
            }
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkFuelRecovery")
    public static void coldPoolRodsNeverConsumeWasteCoolingRandomness(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 6, 2));
        var block = com.hbm.ntm.registry.ModBlocks.MACHINE_WASTE_DRUM.get();
        level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
        var drum = (com.hbm.ntm.blockentity.WasteDrumBlockEntity) level.getBlockEntity(pos);
        for (var direction : net.minecraft.core.Direction.values()) {
            level.setBlock(pos.relative(direction), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
        }
        try {
            var item = (com.hbm.ntm.item.RBMKFuelRodItem) com.hbm.ntm.registry.ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get();
            var stack = new ItemStack(item);
            var state = item.getState(stack); state.setRemainingYield(item.getSpec().totalYield() * .173D);
            state.setXenon(77D); item.setState(stack, state);
            stack.getOrCreateTag().putString("pool_owner", "single");
            drum.getItems().setStackInSlot(0, stack.copy());
            level.random.setSeed(173L);
            var expectedRandom = net.minecraft.util.RandomSource.create(173L);
            com.hbm.ntm.blockentity.WasteDrumBlockEntity.serverTick(level, pos, drum.getBlockState(), drum);
            assertEquals(expectedRandom.nextInt(), level.random.nextInt(),
                    "source RBMK branch never rolls the non-RBMK waste cooling chance, including a cold rod");
            assertTrue(ItemStack.matches(stack, drum.getItems().getStackInSlot(0)),
                    "pool cooling keeps exact depletion/xenon/custom data on a cold rod");
        } finally {
            drum.getItems().setStackInSlot(0, ItemStack.EMPTY); level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkFuelRecovery")
    public static void craneRecoversHotFuelWithoutApplyingManualOrAutoloaderHeatLimits(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 6, 2));
        var block = ModBlocks.RBMK_CRANE_CONSOLE.get(); var state = block.defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        ((com.hbm.ntm.multiblock.LegacyMultiblockPlaceable) block).completeDirectMultiblockPlacement(
                level, pos, state, null, new ItemStack(block));
        var crane = (com.hbm.ntm.blockentity.RBMKCraneConsoleBlockEntity) level.getBlockEntity(pos);
        var target = pos.east(12);
        for (var direction : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            level.getChunkAt(target.relative(direction, com.hbm.ntm.neutron.RBMKCranePlanner.MAX_ROOM_EXTENT - 1));
        }
        var down = crane.getClass().getDeclaredField("goesDown"); down.setAccessible(true);
        try {
            for (var kind : List.of(ModBlocks.RBMK_ROD, ModBlocks.RBMK_ROD_MOD,
                    ModBlocks.RBMK_ROD_REASIM, ModBlocks.RBMK_ROD_REASIM_MOD)) {
                var column = placeColumn(level, target, kind);
                assertTrue(crane.setTarget(target), "crane links actual fuel column");
                for (double hullHeat : new double[] {20D, 200D, 200.001D, 1000D, 1000.001D, 1499D}) {
                    var item = (com.hbm.ntm.item.RBMKFuelRodItem) com.hbm.ntm.registry.ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get();
                    var rod = new ItemStack(item); var fuel = item.getState(rod);
                    fuel.setRemainingYield(item.getSpec().totalYield() * .173D); fuel.setXenon(77D);
                    fuel.setHullHeat(hullHeat); fuel.setCoreHeat(1800D); item.setState(rod, fuel);
                    rod.getOrCreateTag().putString("hot_recovery", "one_owner");
                    assertTrue(column.loadFuelRod(rod), "load hot recovery fixture");
                    assertTrue(column.canManualUnloadFuelRod() == (hullHeat <= 200D), "manual heat limit stays intact");
                    assertTrue(column.coldEnoughForAutoloader() == (hullHeat <= 1000D), "autoloader heat limit stays intact");
                    assertTrue(column.canCraneUnload() && column.canUnload(), "source crane can lift hot fuel " + kind.getId() + "/" + hullHeat);
                    var tag = crane.getClientSyncTag(); tag.putDouble("progress", 0D);
                    crane.handleClientSyncTag(tag); down.setBoolean(crane, true);
                    com.hbm.ntm.blockentity.RBMKCraneConsoleBlockEntity.serverTick(level, pos, state, crane);
                    assertTrue(column.fuelRod().isEmpty() && ItemStack.matches(rod,
                            ItemStack.of(crane.saveWithoutMetadata().getCompound("held"))), "crane takes exact hot rod once");
                    tag = crane.getClientSyncTag(); tag.putDouble("progress", 0D);
                    crane.handleClientSyncTag(tag); down.setBoolean(crane, true);
                    com.hbm.ntm.blockentity.RBMKCraneConsoleBlockEntity.serverTick(level, pos, state, crane);
                    assertTrue(ItemStack.matches(rod, column.fuelRod()) && !crane.saveWithoutMetadata().contains("held"),
                            "crane returns hot rod with exact yield/xenon/temperatures/NBT");
                    assertTrue(ItemStack.matches(rod, column.craneUnload()), "direct crane API also lifts hot rod");
                    assertTrue(column.craneUnload().isEmpty(), "repeated unload cannot duplicate fuel");
                    column.load(keepRodTag(column, rod));
                    assertTrue(ItemStack.matches(rod, column.provideNext()), "legacy loadable provides exact hot rod");
                    column.unload(); assertTrue(column.fuelRod().isEmpty(), "legacy loadable unload also ignores manual heat limit");
                }
                column.rodMenuItems().setStackInSlot(0, new ItemStack(net.minecraft.world.item.Items.DIRT));
                assertTrue(!column.canCraneUnload() && column.craneUnload().isEmpty(), "modern non-fuel crane guard stays intact");
                column.rodMenuItems().setStackInSlot(0, ItemStack.EMPTY);
            }
        } finally {
            if (level.getBlockEntity(target) instanceof RBMKColumnBlockEntity column)
                column.rodMenuItems().setStackInSlot(0, ItemStack.EMPTY);
            level.removeBlock(target, false); level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    private static net.minecraft.nbt.CompoundTag keepRodTag(RBMKColumnBlockEntity column, ItemStack rod) {
        var tag = column.saveWithoutMetadata(); tag.put("rod", rod.save(new net.minecraft.nbt.CompoundTag()));
        return tag;
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkFuelRecovery")
    public static void everyFuelDisassemblyPreservesDepletionPoisonAndEmptyCasing(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = net.minecraftforge.common.util.FakePlayerFactory.get(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "rbmk_recovery"));
        var grid = new net.minecraft.world.inventory.TransientCraftingContainer(player.inventoryMenu, 3, 3);
        var recipe = (com.hbm.ntm.recipe.RBMKFuelDisassemblyRecipe) level.getRecipeManager()
                .byKey(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID, "rbmk/rbmk_fuel_disassembly")).orElseThrow();
        for (var entry : com.hbm.ntm.neutron.RBMKFuelRodRegistry.all()) {
            var item = (com.hbm.ntm.item.RBMKFuelRodItem) com.hbm.ntm.registry.ModItems.legacyItem(entry.legacyRodId()).get();
            for (double remaining : new double[] {1D, .990001D, .99D, .800001D, .8D, .799999D,
                    .600001D, .6D, .599999D, .400001D, .4D, .399999D, .200001D, .2D, .199999D, 0D}) {
                for (double poison : new double[] {0D, 49.999D, 50D, 100D}) {
                    // These five source fuels cannot generate xenon in normal use.
                    if (!entry.pelletXenonOverlay() && poison != 0D) continue;
                    for (int temperatureCase = 0; temperatureCase < 5; temperatureCase++) {
                        var stack = new ItemStack(item);
                        var state = com.hbm.ntm.neutron.RBMKFuelRodState.fresh(item.getSpec());
                        state.setRemainingYield(item.getSpec().totalYield() * remaining);
                        state.setXenon(poison);
                        state.setCoreHeat(temperatureCase == 1 ? 49.999D : temperatureCase == 2 ? 50D : 20D);
                        state.setHullHeat(temperatureCase == 3 ? 49.999D : temperatureCase == 4 ? 50D : 20D);
                        item.setState(stack, state);
                        stack.getOrCreateTag().putString("recovery_owner", "preserved");
                        grid.clearContent(); grid.setItem(4, stack);
                        var snapshot = stack.copy();
                        var result = recipe.assemble(grid, level.registryAccess());
                        double enrichment = state.remainingYield() / item.getSpec().totalYield();
                        boolean accepted = entry.craftable() && enrichment <= .99D
                                && state.coreHeat() < 50D && state.hullHeat() < 50D;
                        String context = entry.legacyRodId() + "/" + remaining + "/" + poison + "/" + temperatureCase;
                        assertTrue(recipe.matches(grid, level) == accepted && result.isEmpty() != accepted,
                                "source temperature/depletion gates " + context);
                        if (accepted) {
                            int meta = 4 - Math.max(0, Math.min(4, (int) Math.ceil(enrichment * 5 - 1)))
                                    + (poison >= 50D ? 5 : 0);
                            assertTrue(result.is(com.hbm.ntm.registry.ModItems.legacyItem(entry.legacyPelletId()).get())
                                    && result.getCount() == 8 && result.getDamageValue() == meta,
                                    "source pellet identity/count/meta " + context + ", got " + result);
                            var remainders = recipe.getRemainingItems(grid);
                            assertTrue(remainders.get(4).is(com.hbm.ntm.registry.ModItems.RBMK_FUEL_EMPTY.get())
                                    && remainders.stream().filter(s -> !s.isEmpty()).count() == 1,
                                    "exactly one empty casing " + context);
                            var restored = ItemStack.of(result.save(new net.minecraft.nbt.CompoundTag()));
                            var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
                            try {
                                buffer.writeItem(restored);
                                assertTrue(ItemStack.matches(result, buffer.readItem()), "pellet meta survives network " + context);
                            } finally { buffer.release(); }
                            grid.setItem(8, new ItemStack(net.minecraft.world.item.Items.DIRT));
                            assertTrue(!recipe.matches(grid, level), "extra stack rejects disassembly " + context);
                        }
                        assertTrue(ItemStack.matches(snapshot, stack), "recipe preview never mutates the rod " + context);
                    }
                }
            }
        }
        grid.clearContent(); grid.setItem(0, new ItemStack(com.hbm.ntm.registry.ModItems.RBMK_FUEL_EMPTY.get()));
        assertTrue(!recipe.matches(grid, level), "empty casing cannot be disassembled");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkFuelRecovery")
    public static void pelletRecoveryRecipesUseExactMetaAndSurviveNetwork(GameTestHelper helper) {
        var level = helper.getLevel();
        int checked = 0;
        for (var recipe : level.getRecipeManager().getAllRecipesFor(com.hbm.ntm.recipe.ModRecipes.SILEX.type().get())) {
            if (recipe.itemSource() == null || recipe.itemSource().legacyId() == null
                    || !recipe.itemSource().legacyId().getPath().startsWith("rbmk_pellet_")) continue;
            var source = recipe.itemSource();
            var item = com.hbm.ntm.registry.ModItems.legacyItem(source.legacyId().getPath()).get();
            for (int meta = 0; meta < 10; meta++) {
                var stack = new ItemStack(item); stack.setDamageValue(meta);
                assertTrue(recipe.matches(stack) == (meta == source.legacyMeta()),
                        "SILEX must not mix pellet depletion/xenon " + recipe.getId() + "/" + meta);
            }
            var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            try {
                var serializer = com.hbm.ntm.recipe.ModRecipes.SILEX.serializer().get();
                serializer.toNetwork(buffer, recipe);
                var synced = serializer.fromNetwork(recipe.getId(), buffer);
                assertTrue(synced != null && synced.fluidProduced() == recipe.fluidProduced()
                        && synced.fluidConsumed() == recipe.fluidConsumed() && synced.laserStrength() == recipe.laserStrength(),
                        "SILEX processing contract survives sync");
                var input = new ItemStack(item); input.setDamageValue(source.legacyMeta());
                assertTrue(synced.matches(input), "synced pellet source matches");
                for (int index = 0; index < recipe.totalWeight(); index++) {
                    assertTrue(ItemStack.matches(recipe.selectOutput(index), synced.selectOutput(index)),
                            "every isotope/count/meta and weight survives sync " + recipe.getId());
                }
            } finally { buffer.release(); }
            checked++;
        }
        assertEquals(255, checked, "complete source pellet recovery recipe coverage");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkFuelRecovery")
    public static void jeiDisassemblyExamplesProduceTheirAdvertisedPellets(GameTestHelper helper) throws Exception {
        var category = Class.forName("com.hbm.ntm.compat.jei.RBMKFuelDisassemblyRecipeCategory");
        var recipes = category.getDeclaredMethod("recipes"); recipes.setAccessible(true);
        var player = net.minecraftforge.common.util.FakePlayerFactory.get(helper.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "rbmk_jei"));
        var grid = new net.minecraft.world.inventory.TransientCraftingContainer(player.inventoryMenu, 3, 3);
        var actual = (com.hbm.ntm.recipe.RBMKFuelDisassemblyRecipe) helper.getLevel().getRecipeManager()
                .byKey(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID, "rbmk/rbmk_fuel_disassembly")).orElseThrow();
        var displays = (List<?>) recipes.invoke(null);
        assertEquals(295, displays.size(), "all source disassembly displays");
        for (Object display : displays) {
            var input = (ItemStack) display.getClass().getMethod("input").invoke(display);
            var output = (ItemStack) display.getClass().getMethod("output").invoke(display);
            grid.setItem(0, input);
            assertTrue(ItemStack.matches(output, actual.assemble(grid, helper.getLevel().registryAccess())),
                    "JEI example must produce its advertised pellet: " + input + " -> " + output);
        }
        var aliases = category.getDeclaredMethod("coldLookupStacks", com.hbm.ntm.item.RBMKFuelRodItem.class);
        aliases.setAccessible(true);
        int coldStates = 0;
        for (var page : com.hbm.ntm.recipe.FuelPoolRecipes.displayRecipes(helper.getLevel())) {
            if (!(page.input().getItem() instanceof com.hbm.ntm.item.RBMKFuelRodItem rod)) continue;
            var states = new java.util.HashSet<Integer>();
            for (Object alias : (List<?>) aliases.invoke(null, rod)) {
                var stack = (ItemStack) alias;
                assertTrue(stack.is(rod) && com.hbm.ntm.neutron.RBMKFuelRodRegistry.isColdForCrafting(rod.getState(stack)),
                        "fuel pool output lookup uses only cold rods of this type");
                grid.setItem(0, stack);
                var result = actual.assemble(grid, helper.getLevel().registryAccess());
                assertTrue(states.add(result.isEmpty() ? -1 : result.getDamageValue()), "unique cold JEI subtype");
                coldStates++;
            }
            assertTrue(states.contains(-1), "cold fresh rod remains searchable");
        }
        assertEquals(295 + 32, coldStates, "every disassembly grade and fresh cold rod can find its pool page");
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkFuelRecovery")
    public static void actualSilexProcessesEveryPelletStateWithoutMixingSourcesOrDuplicatingOutputs(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(2, 7, 2));
        var block = ModBlocks.MACHINE_SILEX.get(); var state = block.defaultBlockState();
        level.setBlock(pos, state, Block.UPDATE_ALL);
        var machine = (com.hbm.ntm.blockentity.SilexBlockEntity) level.getBlockEntity(pos);
        try {
            int checked = 0;
            for (var recipe : level.getRecipeManager().getAllRecipesFor(com.hbm.ntm.recipe.ModRecipes.SILEX.type().get())) {
                var source = recipe.itemSource();
                if (source == null || source.legacyId() == null || !source.legacyId().getPath().startsWith("rbmk_pellet_")) continue;
                var input = source.displayStacks().get(0).copyWithCount(2);
                for (int slot = 0; slot < 11; slot++) machine.getItems().setStackInSlot(slot, ItemStack.EMPTY);
                machine.voidContents(); machine.getTank().setFill(16000);
                var data = machine.saveWithoutMetadata(); data.putInt("recipeIndex", 0); machine.load(data);
                machine.getItems().setStackInSlot(0, input.copy());
                for (int tick = 0; tick < 21; tick++)
                    com.hbm.ntm.blockentity.SilexBlockEntity.serverTick(level, pos, state, machine);
                assertTrue(machine.getCurrentFill() == recipe.fluidProduced()
                                && machine.getItems().getStackInSlot(0).getCount() == 1
                                && machine.getTank().getFill() == 16000 - recipe.fluidProduced()
                                && machine.getCurrentStack().getDamageValue() == source.legacyMeta(),
                        "one actual pellet loads its exact source and peroxide amount " + recipe.getId());
                // Stop further loading while testing six/four weighted processing cycles.
                machine.getItems().setStackInSlot(0, ItemStack.EMPTY);
                var disk = machine.saveWithoutMetadata();
                var copy = new com.hbm.ntm.blockentity.SilexBlockEntity(pos, state); copy.load(disk);
                assertTrue(ItemStack.matches(machine.getCurrentStack(), copy.getCurrentStack())
                        && machine.getCurrentFill() == copy.getCurrentFill(), "active pellet isotope survives disk");
                var packet = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
                try {
                    machine.serializeLegacyBufPacket(packet); copy.deserializeLegacyBufPacket(packet);
                    assertTrue(machine.getCurrentStack().is(copy.getCurrentStack().getItem())
                            && machine.getCurrentStack().getDamageValue() == copy.getCurrentStack().getDamageValue()
                            && packet.readableBytes() == 0, "active pellet isotope survives actual machine binary packet");
                } finally { packet.release(); }
                int index = 0;
                for (int cycle = 0; cycle < recipe.fluidProduced() / recipe.fluidConsumed(); cycle++) {
                    for (int tick = 0; tick < 100; tick++) {
                        machine.acceptLaser(state.getValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING), recipe.laserStrength());
                        com.hbm.ntm.blockentity.SilexBlockEntity.serverTick(level, pos, state, machine);
                    }
                    var output = recipe.selectOutput(index); int total = 0;
                    for (int slot = 4; slot < 11; slot++) {
                        var actual = machine.getItems().getStackInSlot(slot);
                        if (!actual.isEmpty()) {
                            assertTrue(ItemStack.isSameItemSameTags(output, actual), "actual SILEX weighted isotope " + recipe.getId());
                            total += actual.getCount(); machine.getItems().setStackInSlot(slot, ItemStack.EMPTY);
                        }
                    }
                    assertEquals(output.getCount(), total, "actual SILEX exact per-cycle count " + recipe.getId());
                    index = index % recipe.totalWeight() + 137;
                }
                assertTrue(machine.getCurrentFill() == 0 && machine.getCurrentStack().isEmpty(),
                        "fully processed pellet cannot make additional output " + recipe.getId());
                checked++;
            }
            assertEquals(255, checked, "actual SILEX all source pellet recipes");
        } finally {
            for (int slot = 0; slot < 11; slot++) machine.getItems().setStackInSlot(slot, ItemStack.EMPTY);
            level.removeBlock(pos, false);
        }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "rbmkFuelRecovery")
    public static void allFuelKindsDebitActualFluxAndPersistRecoveryState(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(2, 8, 2));
        NeutronNodeWorld.unloadLevel(level);
        try {
            for (var kind : List.of(ModBlocks.RBMK_ROD, ModBlocks.RBMK_ROD_MOD,
                    ModBlocks.RBMK_ROD_REASIM, ModBlocks.RBMK_ROD_REASIM_MOD)) {
                for (var entry : com.hbm.ntm.neutron.RBMKFuelRodRegistry.all()) {
                    var column = placeColumn(level, pos, kind);
                    var item = (com.hbm.ntm.item.RBMKFuelRodItem) com.hbm.ntm.registry.ModItems.legacyItem(entry.legacyRodId()).get();
                    var rod = new ItemStack(item); var fuel = item.getState(rod); var spec = item.getSpec();
                    fuel.setRemainingYield(spec.totalYield() * .173D); fuel.setXenon(25D); item.setState(rod, fuel);
                    rod.getOrCreateTag().putString("burn_owner", "single");
                    column.loadFuelRod(rod);
                    var world = NeutronNodeWorld.getOrAddWorld(level);
                    var node = RBMKNeutronHandler.makeNode(world, column); world.addNode(node);
                    var type = spec.inputType() == com.hbm.ntm.neutron.RBMKFluxReceiver.NType.FAST ? 1D : 0D;
                    // Direct receiveFlux is after stream moderation. Use pure
                    // matching flux here; the stream tests cover moderation.
                    double acceptedFlux = 100D;
                    column.receiveFlux(new RBMKNeutronHandler.RBMKNeutronStream(node, new Vec3(1, 0, 0), 100D, type));
                    var settings = com.hbm.ntm.neutron.NeutronHandler.rbmkRuntimeSettings(level);
                    double input = acceptedFlux + spec.selfRate();
                    double expectedYield = Math.max(0D, fuel.remainingYield() - (settings.xenonEnabled() ? input * .75D : input));
                    if (!settings.depletionEnabled()) expectedYield = fuel.remainingYield();
                    double expectedPoison = settings.xenonEnabled()
                            ? Math.max(0D, Math.min(100D, 25D - input * input / spec.xenonBurnDivisor() + input * .75D * spec.xenonGeneration())) : 25D;
                    RBMKColumnBlockEntity.serverTick(level, pos, column.getBlockState(), column);
                    var actual = item.getState(column.fuelRod());
                    assertNear(expectedYield, actual.remainingYield(), "source debit " + kind.getId() + "/" + entry.legacyRodId());
                    assertNear(expectedPoison, actual.xenon(), "source xenon burn then generation " + entry.legacyRodId());
                    var disk = column.saveWithoutMetadata();
                    var copy = RBMKColumnBlockEntity.create(pos, column.getBlockState()); copy.load(disk); copy.setLevel(level);
                    assertTrue(ItemStack.matches(column.fuelRod(), ItemStack.of(copy.saveWithoutMetadata().getCompound("rod"))),
                            "disk keeps exact used fuel for recovery");
                    var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
                    try {
                        column.serializeLegacyBufPacket(buffer); copy.deserializeLegacyBufPacket(buffer);
                        assertTrue(ItemStack.matches(column.fuelRod(), ItemStack.of(copy.saveWithoutMetadata().getCompound("rod")))
                                && buffer.readableBytes() == 0, "binary keeps exact used fuel for recovery");
                    } finally { buffer.release(); }
                    column.rodMenuItems().setStackInSlot(0, ItemStack.EMPTY);
                    NeutronNodeWorld.unloadLevel(level);
                }
            }
        } finally { NeutronNodeWorld.unloadLevel(level); level.removeBlock(pos, false); }
        helper.succeed();
    }

    private static void assertEquals(double expected, double actual, String message) {
        if (Double.compare(expected, actual) != 0) {
            throw new AssertionError(message + ": expected " + expected + ", got " + actual);
        }
    }

    private static void assertTrue(boolean value, String message) {
        if (!value) {
            throw new AssertionError(message);
        }
    }
}
