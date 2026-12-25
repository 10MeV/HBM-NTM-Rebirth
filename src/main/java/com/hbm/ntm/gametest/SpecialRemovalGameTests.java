package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.block.HbmPersistentBlockState;
import com.hbm.ntm.block.LegacyOffsetMultiblockBlock;
import com.hbm.ntm.block.LegacyXrMultiblockBlock;
import com.hbm.ntm.block.RBMKAutoloaderBlock;
import com.hbm.ntm.block.RBMKColumnBlock;
import com.hbm.ntm.blockentity.MultiblockDummyBlockEntity;
import com.hbm.ntm.multiblock.MultiblockCoreBlock;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.util.LegacyPlayerHarvest;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

/** Actual native removal, alongside independent source contracts for pre-BE harvest classes. */
@PrefixGameTestTemplate(false)
public final class SpecialRemovalGameTests {
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "sourcePreHarvest", timeoutTicks = 1200)
    public static void everySourcePreHarvestBlockDropsExactlyOnceForNativePlayerRemoval(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "SourceHarvest"));
        BlockPos pos = helper.absolutePos(new BlockPos(4, 8, 4));
        loadLayoutChunks(level, pos);
        player.setPos(pos.getX() + 4, pos.getY(), pos.getZ() + 4);
        var errors = new ArrayList<String>();
        int blocks = 0, removals = 0, dummyRemovals = 0;
        for (Block block : ForgeRegistries.BLOCKS.getValues()) {
            if (!sourcePreHarvest(block)) continue;
            blocks++;
            for (boolean dummy : List.of(false, true)) {
                if (dummy && !(block instanceof MultiblockCoreBlock)) continue;
                for (boolean creative : List.of(false, true)) for (boolean diamond : List.of(false, true)) {
                    BlockState state = block.defaultBlockState();
                    prepareLayoutSpace(level, pos, state);
                    level.setBlock(pos, state, Block.UPDATE_CLIENTS);
                    helper.assertTrue(level.getBlockState(pos).is(block), "source removal setup retains actual core: " + block);
                    completeLayout(level, pos, state);
                    ItemStack expected = new ItemStack(block);
                    if (level.getBlockEntity(pos) instanceof HbmPersistentBlockState persistent) {
                        CompoundTag tag = new CompoundTag(); tag.putLong("power", 137); tag.putLong("maxPower", 1000000);
                        // REDD deliberately uses a BigInteger byte array; its empty state is tested by the table.
                        if (!(block instanceof com.hbm.ntm.block.BatteryReddBlock)) persistent.readPersistentState(tag);
                    }
                    var queried = Block.getDrops(state, level, pos, level.getBlockEntity(pos), player, ItemStack.EMPTY);
                    var queriedAgain = Block.getDrops(state, level, pos, level.getBlockEntity(pos), player, ItemStack.EMPTY);
                    if (!same(queried, queriedAgain)) errors.add(block + " getDrops query mutates source data");
                    if (level.getBlockEntity(pos) instanceof HbmPersistentBlockState persistent)
                        persistent.writePersistentStateToStack(expected);
                    BlockPos broken = pos;
                    if (dummy) {
                        var layout = ((MultiblockCoreBlock) block).getMultiblockLayout(state, level, pos);
                        BlockPos offset = layout == null ? null : layout.offsets().stream()
                                .filter(value -> !value.equals(BlockPos.ZERO)).findFirst().orElse(null);
                        if (offset == null) { level.removeBlock(pos, false); continue; }
                        broken = pos.offset(offset);
                        helper.assertTrue(level.getBlockEntity(broken) instanceof MultiblockDummyBlockEntity actualDummy
                                        && pos.equals(actualDummy.getCorePos()), "source fixture uses actual owned layout dummy: " + block);
                        dummyRemovals++;
                    }
                    player.gameMode.changeGameModeForPlayer(creative ? GameType.CREATIVE : GameType.SURVIVAL);
                    player.setItemInHand(InteractionHand.MAIN_HAND, diamond ? new ItemStack(Items.DIAMOND_PICKAXE) : ItemStack.EMPTY);
                    if (!player.gameMode.destroyBlock(broken)) errors.add(block + " native destroy failed");
                    List<ItemStack> drops = drops(level, pos);
                    int count = drops.stream().filter(stack -> stack.is(block.asItem())).mapToInt(ItemStack::getCount).sum();
                    int wanted = creative ? 0 : queried.stream().filter(stack -> stack.is(block.asItem())).mapToInt(ItemStack::getCount).sum();
                    if (count != wanted) errors.add(block + " dummy=" + dummy + " creative=" + creative + " diamond=" + diamond + " expected=" + wanted + " got=" + drops);
                    if (!creative && wanted == 1 && queried.size() == 1 && !same(drops, queried))
                        errors.add(block + " native drop loses queried NBT/state: " + drops + " expected=" + queried);
                    if (!level.isEmptyBlock(pos)) errors.add(block + " native removal leaves core");
                    removals++;
                }
            }
        }
        clear(level, pos);
        HbmNtm.LOGGER.info("SPECIAL_SOURCE_PREHARVEST_BLOCKS={} PLAYER_REMOVALS={} DUMMY_REMOVALS={} ERRORS={}", blocks, removals, dummyRemovals, errors);
        helper.assertTrue(errors.isEmpty(), "source preharvest lifecycle mismatches: " + errors);
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "sourcePersistentPreHarvest")
    public static void persistentBatteryAndCapacitorKeepChargeAndLooseInventoryOnActualRemoval(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 6, 4));
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "PersistentHarvest"));
        player.setPos(pos.getX() + 3, pos.getY(), pos.getZ() + 3);
        for (String name : List.of("machine_battery", "capacitor_copper", "barrel_steel")) {
            var block = ModBlocks.legacyBlock(name).get();
            for (boolean creative : List.of(false, true)) {
                clear(level, pos); level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
                var entity = level.getBlockEntity(pos);
                var persistent = (HbmPersistentBlockState) entity;
                CompoundTag tag = new CompoundTag(); tag.putLong("power", 381); tag.putLong("maxPower", 1000000);
                persistent.readPersistentState(tag);
                ItemStack expected = new ItemStack(block); persistent.writePersistentStateToStack(expected);
                if (entity instanceof com.hbm.ntm.blockentity.MachineBatteryBlockEntity battery) {
                    var stored = new ItemStack(Items.DIAMOND, 11); stored.getOrCreateTag().putString("source", "stored-inventory");
                    battery.getItems().setStackInSlot(0, stored);
                    for (int repeat = 0; repeat < 3; repeat++) Block.getDrops(block.defaultBlockState(), level, pos, entity);
                    helper.assertTrue(battery.getItems().getStackInSlot(0).getCount() == 11, "loot queries never consume slots");
                }
                player.gameMode.changeGameModeForPlayer(creative ? GameType.CREATIVE : GameType.SURVIVAL);
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                helper.assertTrue(player.gameMode.destroyBlock(pos), "native empty-handed persistent removal");
                var drops = drops(level, pos);
                if (creative) helper.assertTrue(drops.stream().noneMatch(stack -> stack.is(block.asItem())), "creative drops no persistent block");
                else helper.assertTrue(drops.stream().anyMatch(stack -> ItemStack.isSameItemSameTags(stack, expected) && stack.getCount() == 1), "survival keeps persistent block NBT");
                if (entity instanceof com.hbm.ntm.blockentity.MachineBatteryBlockEntity)
                    helper.assertTrue(drops.stream().filter(stack -> stack.is(Items.DIAMOND)).mapToInt(ItemStack::getCount).sum() == 11, "actual removal spills inventory once, including creative");
            }
        }
        clear(level, pos); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "sourceLanternHarvest")
    public static void everyLanternSegmentUsesSourcePreHarvestWithoutCreativeOrDuplicateDrops(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 7, 4));
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "LanternHarvest"));
        player.setPos(pos.getX() + 3, pos.getY(), pos.getZ() + 3);
        for (String name : List.of("lantern", "lantern_behemoth")) {
            var block = ModBlocks.legacyBlock(name).get();
            for (int segment = 0; segment <= 4; segment++) for (boolean creative : List.of(false, true)) for (boolean diamond : List.of(false, true)) {
                clear(level, pos); level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
                for (int y = 0; y <= 4; y++) helper.assertTrue(level.getBlockState(pos.above(y)).is(block), "actual lantern creates all five segments");
                player.gameMode.changeGameModeForPlayer(creative ? GameType.CREATIVE : GameType.SURVIVAL);
                player.setItemInHand(InteractionHand.MAIN_HAND, diamond ? new ItemStack(Items.DIAMOND_PICKAXE) : ItemStack.EMPTY);
                helper.assertTrue(player.gameMode.destroyBlock(pos.above(segment)), "actual native lantern segment removal");
                var drops = drops(level, pos); int wanted = !creative && name.equals("lantern") ? 1 : 0;
                helper.assertTrue(drops.stream().filter(stack -> stack.is(block.asItem())).mapToInt(ItemStack::getCount).sum() == wanted,
                        "lantern source drop exactly once, broken behemoth none: " + name + "/" + segment + "/" + creative + "/" + diamond + " drops=" + drops);
                for (int y = 0; y <= 4; y++) helper.assertTrue(level.isEmptyBlock(pos.above(y)), "all actual lantern segments removed");
            }
        }
        clear(level, pos); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "hotRbmkHarvest")
    public static void nativeHotRbmkBreakKeepsPreHarvestColumnWithoutRecoveringFuel(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 10, 4));
        loadLayoutChunks(level, pos);
        var provider = com.hbm.ntm.neutron.NeutronHandler.class.getDeclaredField("rbmkRuntimeSettingsProvider");
        provider.setAccessible(true); var previous = provider.get(null);
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "HotRodHarvest"));
        player.setPos(pos.getX() + 3, pos.getY(), pos.getZ() + 3);
        try {
            com.hbm.ntm.neutron.NeutronHandler.setRBMKRuntimeSettingsProvider(ignored -> com.hbm.ntm.neutron.RBMKRuntimeSettings.legacyDefaults());
            for (boolean dummy : List.of(false, true)) for (int mode = 0; mode < 4; mode++) {
                for (BlockPos cell : BlockPos.betweenClosed(pos.offset(-5, -2, -5), pos.offset(5, 12, 5))) level.removeBlock(cell, false);
                clear(level, pos);
                var column = RBMKFluidGameTests.placeColumn(level, pos, ModBlocks.RBMK_ROD);
                var block = ModBlocks.RBMK_ROD.get();
                var fuel = new ItemStack(com.hbm.ntm.registry.ModItems.RBMK_FUEL_ROD_ITEMS.get(0).get());
                var item = (com.hbm.ntm.item.RBMKFuelRodItem) fuel.getItem(); var heat = item.getState(fuel);
                heat.setHullHeat(1600); heat.setCoreHeat(1600); item.setState(fuel, heat);
                helper.assertTrue(column.loadFuelRod(fuel) && column.wouldTriggerLegacyBreakMeltdown(), "source hot-rod setup triggers break meltdown");
                player.gameMode.changeGameModeForPlayer(mode == 1 ? GameType.CREATIVE : GameType.SURVIVAL); player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                var broken = dummy ? pos.above() : pos;
                if (mode < 2) player.gameMode.destroyBlock(broken); else level.destroyBlock(broken, mode == 2);
                var actual = drops(level, pos);
                // Automatic core destroy(true) evaluates its ordinary table
                // before onRemove; a hot dummy instead melts the still-present
                // core in beforeMultiblockDummyDestroysCore without that roll.
                int expected = mode == 0 || !dummy && mode == 2 ? 1 : 0;
                helper.assertTrue(actual.stream().filter(stack -> stack.is(block.asItem())).mapToInt(ItemStack::getCount).sum() == expected,
                        "native hot harvest dummy=" + dummy + " mode=" + mode + " emits source column before meltdown expected=" + expected + ": " + actual);
                helper.assertTrue(actual.stream().noneMatch(stack -> stack.is(item)), "hot break dummy=" + dummy + " mode=" + mode + " consumes fuel rather than spilling it: " + actual);
                helper.assertTrue(!level.getBlockState(pos).is(block) && !level.getBlockState(pos).isAir(), "hot break dummy=" + dummy + " mode=" + mode + " keeps actual meltdown core result: " + level.getBlockState(pos));
            }
        } finally {
            provider.set(null, previous);
            com.hbm.ntm.block.RBMKColumnBlock.withoutLidDrops(() -> {
                for (BlockPos cell : BlockPos.betweenClosed(pos.offset(-5, -2, -5), pos.offset(5, 12, 5))) level.removeBlock(cell, false);
            });
            level.getEntitiesOfClass(com.hbm.ntm.entity.projectile.RBMKDebrisEntity.class, new AABB(pos).inflate(32)).forEach(net.minecraft.world.entity.Entity::discard);
            clear(level, pos);
        }
        helper.succeed();
    }

    public static boolean sourcePreHarvest(Block block) {
        return LegacyPlayerHarvest.ownsPreRemovalHarvest(block);
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "allMachineInventoryRemoval", timeoutTicks = 1200)
    public static void everyRegisteredInventoryDrainPreservesActualStoredSlotsAndNbtAcrossRemovalModes(GameTestHelper helper) throws Exception {
        try (var ignored = enableBlockDrops(helper.getLevel())) {
            verifyInventoryDrains(helper);
        }
    }

    private static void verifyInventoryDrains(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 8, 4));
        loadLayoutChunks(level, pos);
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "AllInventoryRemoval"));
        player.setPos(pos.getX() + 3, pos.getY(), pos.getZ() + 3);
        var errors = new ArrayList<String>(); var owners = new java.util.TreeSet<String>();
        var ids = new java.util.TreeSet<String>(); int cases = 0;
        var census = new java.util.TreeMap<String, String>();
        for (var block : ForgeRegistries.BLOCKS.getValues()) {
            if (!HbmNtm.MOD_ID.equals(ForgeRegistries.BLOCKS.getKey(block).getNamespace())) continue;
            String id = ForgeRegistries.BLOCKS.getKey(block).getPath();
            // Inspect each registered carrier before world placement. Strict
            // multiblocks may self-remove in terrain; that cannot erase an
            // inventory from the audit denominator.
            if (!(block instanceof net.minecraft.world.level.block.EntityBlock)) {
                census.put(id, "no_entity_carrier"); continue;
            }
            var probe = ((net.minecraft.world.level.block.EntityBlock) block).newBlockEntity(pos, block.defaultBlockState());
            if (probe == null) { census.put(id, "source_default_state_has_no_entity"); continue; }
            var surface = inventory(probe);
            String route;
            if (probe instanceof com.hbm.ntm.blockentity.StorageCrateBlockEntity) route = "all_five_crates_80_native_branches";
            else if (probe instanceof com.hbm.ntm.blockentity.MassStorageBlockEntity
                    || probe instanceof com.hbm.ntm.blockentity.PneumaticStorageClutterBlockEntity
                    || probe instanceof com.hbm.ntm.blockentity.PneumaticStorageMonoBlockEntity
                    || probe instanceof com.hbm.ntm.blockentity.SupplyCrateBlockEntity) route = "existing_packed_container_native_matrix";
            else if (block instanceof RBMKColumnBlock || block instanceof RBMKAutoloaderBlock) route = "rbmk_raw_slot_matrix";
            else if (surface == null && !(probe instanceof com.hbm.ntm.blockentity.LegacyPedestalBlockEntity)
                    && !(probe instanceof com.hbm.ntm.blockentity.RBMKCraneConsoleBlockEntity)) route = "no_actual_inventory_surface";
            else {
                try { route = List.class.isAssignableFrom(probe.getClass().getMethod("getDrops").getReturnType()) ? "list_inventory_four_modes" : "other_inventory_four_modes"; }
                catch (NoSuchMethodException ignored) { route = "other_inventory_four_modes"; }
            }
            census.put(id, probe.getClass().getSimpleName() + ":" + (surface == null ? "scalar_or_none" : surface.getSlots()) + ":" + route);
            // These containers intentionally pack/clear inventory according to
            // keep-contents/lock/creative; their dedicated full branch matrix
            // verifies that source contract rather than a loose-slot contract.
            if (probe instanceof com.hbm.ntm.blockentity.StorageCrateBlockEntity) continue;
            java.lang.reflect.Method dropMethod;
            try { dropMethod = probe.getClass().getMethod("getDrops"); }
            catch (NoSuchMethodException ignored) { continue; }
            if (dropMethod.getParameterCount() != 0 || !List.class.isAssignableFrom(dropMethod.getReturnType())) continue;
            var handler = inventory(probe);
            if (handler == null) {
                owners.add(dropMethod.getDeclaringClass().getSimpleName() + ":no-inventory-instance"); continue;
            }
            owners.add(dropMethod.getDeclaringClass().getSimpleName()); ids.add(ForgeRegistries.BLOCKS.getKey(block).getPath());
            for (int mode = 0; mode < 4; mode++) {
                prepareLayoutSpace(level, pos, block.defaultBlockState()); level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
                completeLayout(level, pos, block.defaultBlockState());
                var entity = level.getBlockEntity(pos); handler = inventory(entity);
                int expected = 0;
                for (int slot = 0; slot < handler.getSlots(); slot++) {
                    var stored = new ItemStack(Items.DIAMOND); stored.getOrCreateTag().putString("audit", "source-slot");
                    stored.getTag().putInt("slot", slot); handler.setStackInSlot(slot, stored);
                    if (inventorySlotDrops(entity, slot)) expected++;
                }
                for (int repeat = 0; repeat < 3; repeat++) Block.getDrops(block.defaultBlockState(), level, pos, entity, player, new ItemStack(Items.DIAMOND_PICKAXE));
                int stillStored = 0;
                for (int slot = 0; slot < handler.getSlots(); slot++) if (handler.getStackInSlot(slot).is(Items.DIAMOND)) stillStored++;
                if (stillStored != handler.getSlots()) errors.add(block + " ordinary loot query consumed stored slots");
                player.gameMode.changeGameModeForPlayer(mode == 1 ? GameType.CREATIVE : GameType.SURVIVAL);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
                if (mode < 2) {
                    if (!player.gameMode.destroyBlock(pos)) errors.add(block + " player removal failed");
                } else level.destroyBlock(pos, mode == 2);
                var actual = drops(level, pos); int count = actual.stream().filter(stack -> stack.is(Items.DIAMOND)
                        && stack.hasTag() && "source-slot".equals(stack.getTag().getString("audit"))).mapToInt(ItemStack::getCount).sum();
                if (count != expected) errors.add(block + " mode=" + mode + " source slots expected=" + expected + " got=" + count);
                for (int slot = 0; slot < handler.getSlots(); slot++) {
                    final int index = slot;
                    int got = actual.stream().filter(stack -> stack.is(Items.DIAMOND) && stack.hasTag()
                            && "source-slot".equals(stack.getTag().getString("audit")) && stack.getTag().getInt("slot") == index).mapToInt(ItemStack::getCount).sum();
                    if (got != (inventorySlotDrops(entity, slot) ? 1 : 0)) errors.add(block + " mode=" + mode + " slot=" + slot + " copied/dropped incorrectly=" + got);
                }
                cases++;
            }
        }
        clear(level, pos);
        HbmNtm.LOGGER.info("SPECIAL_ALL_REGISTERED_INVENTORY_CENSUS_COUNT={} ROWS={}", census.size(), census);
        helper.assertTrue(census.size() == ForgeRegistries.BLOCKS.getValues().stream().filter(block -> HbmNtm.MOD_ID.equals(ForgeRegistries.BLOCKS.getKey(block).getNamespace())).count(), "every registered block classified before inventory selection");
        HbmNtm.LOGGER.info("SPECIAL_INVENTORY_DRAIN_OWNERS={} IDS={} CASES={} ERRORS={}", owners, ids, cases, errors);
        helper.assertTrue(errors.isEmpty(), "native machine inventory removal mismatches: " + errors); helper.succeed();
    }

    private static net.minecraftforge.items.ItemStackHandler inventory(BlockEntity entity) throws Exception {
        for (String method : List.of("getItems", "items", "getFilters", "getFilterItems")) {
            try {
                Object value = entity.getClass().getMethod(method).invoke(entity);
                if (value instanceof net.minecraftforge.items.ItemStackHandler handler) return handler;
            } catch (NoSuchMethodException ignored) { }
        }
        for (Class<?> type = entity.getClass(); type != BlockEntity.class; type = type.getSuperclass()) {
            for (var field : type.getDeclaredFields()) {
                if (!java.lang.reflect.Modifier.isStatic(field.getModifiers())
                        && net.minecraftforge.items.ItemStackHandler.class.isAssignableFrom(field.getType())) {
                    field.setAccessible(true); return (net.minecraftforge.items.ItemStackHandler) field.get(entity);
                }
            }
        }
        return null;
    }

    private static boolean inventorySlotDrops(BlockEntity entity, int slot) {
        if (entity instanceof com.hbm.ntm.blockentity.PWRControllerBlockEntity
                || entity instanceof com.hbm.ntm.turret.TurretSentryDamagedBlockEntity) return false;
        if (entity instanceof com.hbm.ntm.blockentity.AutocrafterBlockEntity)
            return slot >= com.hbm.ntm.blockentity.AutocrafterBlockEntity.SLOT_INPUT_START;
        if (entity instanceof com.hbm.ntm.blockentity.ExposureChamberBlockEntity)
            return slot != com.hbm.ntm.blockentity.ExposureChamberBlockEntity.SLOT_PARTICLE_CACHE;
        return true;
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "otherInventoryRemoval", timeoutTicks = 1200)
    public static void allOtherRegisteredInventorySurfacesFollowSourceRemovalContract(GameTestHelper helper) throws Exception {
        try (var ignored = enableBlockDrops(helper.getLevel())) {
            verifyOtherInventorySurfaces(helper);
        }
    }

    private static void verifyOtherInventorySurfaces(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 8, 4));
        loadLayoutChunks(level, pos);
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "OtherSlots"));
        player.setPos(pos.getX() + 3, pos.getY(), pos.getZ() + 3);
        var errors = new ArrayList<String>(); var ids = new java.util.TreeSet<String>(); int cases = 0;
        for (var block : ForgeRegistries.BLOCKS.getValues()) {
            if (!HbmNtm.MOD_ID.equals(ForgeRegistries.BLOCKS.getKey(block).getNamespace()) || !(block instanceof net.minecraft.world.level.block.EntityBlock)
                    || block instanceof RBMKColumnBlock || block instanceof RBMKAutoloaderBlock) continue;
            var probe = ((net.minecraft.world.level.block.EntityBlock) block).newBlockEntity(pos, block.defaultBlockState());
            if (probe == null) continue;
            if (probe instanceof com.hbm.ntm.blockentity.StorageCrateBlockEntity
                    || probe instanceof com.hbm.ntm.blockentity.MassStorageBlockEntity
                    || probe instanceof com.hbm.ntm.blockentity.PneumaticStorageClutterBlockEntity
                    || probe instanceof com.hbm.ntm.blockentity.PneumaticStorageMonoBlockEntity) continue; // dedicated packed-container matrices
            try { if (List.class.isAssignableFrom(probe.getClass().getMethod("getDrops").getReturnType())) continue; }
            catch (NoSuchMethodException ignored) { }
            var handler = inventory(probe);
            boolean scalar = probe instanceof com.hbm.ntm.blockentity.LegacyPedestalBlockEntity
                    || probe instanceof com.hbm.ntm.blockentity.RBMKCraneConsoleBlockEntity;
            if (handler == null && !scalar) continue;
            String id = ForgeRegistries.BLOCKS.getKey(block).getPath(); ids.add(id);
            for (int mode = 0; mode < 4; mode++) {
                prepareLayoutSpace(level, pos, block.defaultBlockState()); level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
                completeLayout(level, pos, block.defaultBlockState());
                var entity = level.getBlockEntity(pos); handler = inventory(entity);
                int slots = scalar ? 1 : handler.getSlots();
                for (int slot = 0; slot < slots; slot++) {
                    var stack = new ItemStack(Items.DIAMOND); stack.getOrCreateTag().putString("audit", "other-source-slot"); stack.getTag().putInt("slot", slot);
                    if (entity instanceof com.hbm.ntm.blockentity.LegacyPedestalBlockEntity pedestal) pedestal.setItem(stack);
                    else if (entity instanceof com.hbm.ntm.blockentity.RBMKCraneConsoleBlockEntity) {
                        var field = entity.getClass().getDeclaredField("loadedItem"); field.setAccessible(true); field.set(entity, stack);
                    }
                    else handler.setStackInSlot(slot, stack);
                }
                for (int repeat = 0; repeat < 3; repeat++) Block.getDrops(block.defaultBlockState(), level, pos, entity);
                for (int slot = 0; slot < slots; slot++) {
                    ItemStack stored;
                    if (entity instanceof com.hbm.ntm.blockentity.LegacyPedestalBlockEntity pedestal) stored = pedestal.getItem();
                    else if (entity instanceof com.hbm.ntm.blockentity.RBMKCraneConsoleBlockEntity) {
                        var field = entity.getClass().getDeclaredField("loadedItem"); field.setAccessible(true); stored = (ItemStack) field.get(entity);
                    } else stored = handler.getStackInSlot(slot);
                    if (!stored.is(Items.DIAMOND)) errors.add(id + " loot query consumed slot=" + slot);
                }
                player.gameMode.changeGameModeForPlayer(mode == 1 ? GameType.CREATIVE : GameType.SURVIVAL);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
                if (mode < 2) { if (!player.gameMode.destroyBlock(pos)) errors.add(id + " native removal failed"); }
                else level.destroyBlock(pos, mode == 2);
                var actual = drops(level, pos);
                for (int slot = 0; slot < slots; slot++) {
                    final int index = slot;
                    int count = actual.stream().filter(stack -> stack.is(Items.DIAMOND) && stack.hasTag()
                            && "other-source-slot".equals(stack.getTag().getString("audit")) && stack.getTag().getInt("slot") == index).mapToInt(ItemStack::getCount).sum();
                    // Radio-torch/tube inventories are ghost filters. Pile
                    // devices are plain BlockContainer with no source spill.
                    boolean expected = !(entity instanceof com.hbm.ntm.blockentity.RadioTorchCounterBlockEntity)
                            && !(entity instanceof com.hbm.ntm.blockentity.PneumaticTubeBlockEntity)
                            && !(entity instanceof com.hbm.ntm.blockentity.Mk2PileDeviceBlockEntity)
                            && !(entity instanceof com.hbm.ntm.blockentity.RBMKCraneConsoleBlockEntity);
                    if (id.equals("pneumatic_storage_exporter") || id.equals("drone_crate_requester")) expected = slot >= 9;
                    if (id.equals("crane_extractor") || id.equals("crane_grabber")) expected = slot >= 9;
                    if (id.equals("crane_router")) expected = false;
                    if (count != (expected ? 1 : 0)) errors.add(id + " mode=" + mode + " slot=" + slot + " expected=" + expected + " got=" + count);
                }
                cases++;
            }
        }
        clear(level, pos); HbmNtm.LOGGER.info("SPECIAL_OTHER_INVENTORY_IDS={} CASES={} ERRORS={}", ids, cases, errors);
        helper.assertTrue(errors.isEmpty(), "other source inventory removal: " + errors); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "allRbmkInventoryRemoval", timeoutTicks = 1200)
    public static void allRbmkColumnsAndAutoloaderSpillRealSlotsOnceInEveryRemovalMode(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 8, 4));
        loadLayoutChunks(level, pos);
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "RbmkSlots"));
        player.setPos(pos.getX() + 3, pos.getY(), pos.getZ() + 3);
        var errors = new ArrayList<String>(); int cases = 0, blocks = 0;
        for (var block : ForgeRegistries.BLOCKS.getValues()) {
            if (!(block instanceof RBMKColumnBlock) && !(block instanceof RBMKAutoloaderBlock)) continue;
            blocks++;
            for (int mode = 0; mode < 4; mode++) {
                prepareLayoutSpace(level, pos, block.defaultBlockState()); level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
                helper.assertTrue(level.getBlockState(pos).is(block), "RBMK removal setup retains actual core: " + block);
                completeLayout(level, pos, block.defaultBlockState());
                var entity = level.getBlockEntity(pos);
                net.minecraftforge.items.IItemHandlerModifiable items;
                if (entity instanceof com.hbm.ntm.blockentity.RBMKColumnBlockEntity column) {
                    var kind = ((RBMKColumnBlock) block).kind();
                    if (kind.storage()) items = column.storageItems();
                    else if (kind.rod()) items = column.rodItems();
                    else if (kind == RBMKColumnBlock.Kind.OUTGASSER) items = column.outgasserItems();
                    else if (kind == RBMKColumnBlock.Kind.HEATER) items = column.heaterItems();
                    else { level.removeBlock(pos, false); continue; }
                } else items = inventory(entity);
                int count = items.getSlots();
                for (int slot = 0; slot < count; slot++) {
                    var stack = new ItemStack(Items.DIAMOND); stack.getOrCreateTag().putInt("slot", slot);
                    stack.getTag().putString("audit", "rbmk-stored");
                    if (entity instanceof com.hbm.ntm.blockentity.RBMKColumnBlockEntity column && ((RBMKColumnBlock) block).kind().rod()) {
                        // The public fuel handler rightly rejects a non-rod.
                        // Source inventory removal still must preserve any
                        // actually stored stack, including loaded raw slots.
                        var field = com.hbm.ntm.blockentity.RBMKColumnBlockEntity.class.getDeclaredField("fuelRod");
                        field.setAccessible(true); field.set(column, stack);
                    } else items.setStackInSlot(slot, stack);
                }
                for (int repeat = 0; repeat < 3; repeat++) Block.getDrops(block.defaultBlockState(), level, pos, entity);
                for (int slot = 0; slot < count; slot++) {
                    if (entity instanceof com.hbm.ntm.blockentity.RBMKColumnBlockEntity column && ((RBMKColumnBlock) block).kind().rod()) {
                        var field = com.hbm.ntm.blockentity.RBMKColumnBlockEntity.class.getDeclaredField("fuelRod"); field.setAccessible(true);
                        if (!((ItemStack) field.get(column)).is(Items.DIAMOND)) errors.add(block + " loot query consumed fuel slot");
                    } else if (!items.getStackInSlot(slot).is(Items.DIAMOND)) errors.add(block + " loot query consumed slot " + slot);
                }
                player.gameMode.changeGameModeForPlayer(mode == 1 ? GameType.CREATIVE : GameType.SURVIVAL);
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                if (mode < 2) helper.assertTrue(player.gameMode.destroyBlock(pos), "native RBMK player removal");
                else level.destroyBlock(pos, mode == 2);
                var actual = drops(level, pos);
                for (int slot = 0; slot < count; slot++) {
                    final int index = slot;
                    int dropped = actual.stream().filter(stack -> stack.is(Items.DIAMOND) && stack.hasTag()
                            && "rbmk-stored".equals(stack.getTag().getString("audit")) && stack.getTag().getInt("slot") == index).mapToInt(ItemStack::getCount).sum();
                    if (dropped != 1) errors.add(block + " mode=" + mode + " slot=" + slot + " source spill=" + dropped);
                }
                cases++;
            }
        }
        clear(level, pos); HbmNtm.LOGGER.info("SPECIAL_RBMK_INVENTORY_BLOCKS={} CASES={} ERRORS={}", blocks, cases, errors);
        helper.assertTrue(errors.isEmpty(), "source RBMK slot spills: " + errors); helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "allStorageCrateRemoval")
    public static void allFiveStorageCratesKeepLockAndContentsBranchesForNativePlayerRemoval(GameTestHelper helper) throws Exception {
        try (var scope = new ParityRepairGameTests.CommonConfigScope();
                var ignored = enableBlockDrops(helper.getLevel())) {
            var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 6, 4));
            var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "AllCrates"));
            player.setPos(pos.getX() + 3, pos.getY(), pos.getZ() + 3);
            var config = com.hbm.ntm.config.ServerConfig.CRATE_KEEP_CONTENTS; boolean previous = config.get();
            int cases = 0;
            try {
                for (String name : List.of("crate_iron", "crate_steel", "crate_desh", "crate_tungsten", "safe")) {
                    var block = ModBlocks.legacyBlock(name).get();
                    for (boolean keep : List.of(false, true)) for (boolean creative : List.of(false, true))
                        for (boolean locked : List.of(false, true)) for (boolean emptyHand : List.of(false, true)) {
                            config.set(keep); clear(level, pos); level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
                            var crate = (com.hbm.ntm.blockentity.StorageCrateBlockEntity) level.getBlockEntity(pos);
                            var stored = new ItemStack(Items.DIAMOND, 7); stored.getOrCreateTag().putString("source", "locked-crate-slots");
                            crate.getItems().setStackInSlot(0, stored.copy());
                            if (locked) { var data = crate.saveWithoutMetadata(); data.putInt("lock", 2); data.putBoolean("isLocked", true); crate.load(data); }
                            var expected = crate.createDroppedStack();
                            for (int repeat = 0; repeat < 3; repeat++) Block.getDrops(block.defaultBlockState(), level, pos, crate);
                            helper.assertTrue(ItemStack.matches(crate.getItems().getStackInSlot(0), stored), "crate ordinary loot query is pure");
                            player.gameMode.changeGameModeForPlayer(creative ? GameType.CREATIVE : GameType.SURVIVAL);
                            player.setItemInHand(InteractionHand.MAIN_HAND, emptyHand ? ItemStack.EMPTY : new ItemStack(Items.DIAMOND_PICKAXE));
                            helper.assertTrue(player.gameMode.destroyBlock(pos), "actual crate removal");
                            var actual = drops(level, pos);
                            helper.assertTrue(actual.stream().filter(stack -> stack.is(block.asItem())).mapToInt(ItemStack::getCount).sum() == (creative ? 0 : 1), "crate self exactly once: " + name);
                            if (!creative && keep) {
                                helper.assertTrue(actual.stream().anyMatch(stack -> ItemStack.isSameItemSameTags(stack, expected)), "crate keeps exact contents and lock NBT: " + name);
                                helper.assertTrue(actual.stream().noneMatch(stack -> stack.is(Items.DIAMOND)), "preserved crate no extra loose item");
                            } else {
                                int loose = !keep && !locked ? 7 : 0;
                                helper.assertTrue(actual.stream().filter(stack -> stack.is(Items.DIAMOND) && ItemStack.isSameItemSameTags(stack, stored))
                                        .mapToInt(ItemStack::getCount).sum() == loose, "source lock/keep/creative loose inventory: " + name);
                            }
                            cases++;
                        }
                }
            } finally { config.set(previous); clear(level, pos); }
            HbmNtm.LOGGER.info("SPECIAL_STORAGE_CRATE_BRANCH_CASES={}", cases); helper.succeed();
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "sourceRemovalOverrides")
    public static void playerAndWatzRemovalUseCurrentEmptyAndMultiplePoolTables(GameTestHelper helper) throws Exception {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 8, 4));
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "RemovalOverrides"));
        player.setPos(pos.getX() + 3, pos.getY(), pos.getZ() + 3);
        var manager = level.getServer().getLootData();
        var field = java.util.Arrays.stream(net.minecraft.world.level.storage.loot.LootDataManager.class.getDeclaredFields())
                .filter(value -> java.util.Map.class.isAssignableFrom(value.getType()) && value.getGenericType().getTypeName().contains("LootDataId"))
                .findFirst().orElseThrow(); field.setAccessible(true); Object old = field.get(manager);
        var replacement = new java.util.HashMap((java.util.Map) old);
        var custom = net.minecraft.world.level.storage.loot.LootTable.lootTable()
                .withPool(net.minecraft.world.level.storage.loot.LootPool.lootPool()
                        .add(net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(Items.EMERALD)))
                .withPool(net.minecraft.world.level.storage.loot.LootPool.lootPool()
                        .add(net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(Items.DIAMOND))).build();
        try {
            for (String name : List.of("machine_battery", "capacitor_copper", "barrel_steel", "machine_assembly_machine", "vending_machine", "watz")) {
                var block = ModBlocks.legacyBlock(name).get();
                var id = name.equals("watz") ? new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID, "blocks/actions/watz_disassemble") : block.getLootTable();
                for (boolean empty : List.of(true, false)) {
                    replacement.put(new net.minecraft.world.level.storage.loot.LootDataId<>(net.minecraft.world.level.storage.loot.LootDataType.TABLE, id),
                            empty ? net.minecraft.world.level.storage.loot.LootTable.EMPTY : custom);
                    field.set(manager, java.util.Map.copyOf(replacement));
                    for (boolean creative : List.of(false, true)) for (boolean automated : List.of(false, true)) {
                        clear(level, pos); level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
                        player.gameMode.changeGameModeForPlayer(creative ? GameType.CREATIVE : GameType.SURVIVAL);
                        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                        if (automated) level.destroyBlock(pos, true);
                        else helper.assertTrue(player.gameMode.destroyBlock(pos), "native overridden player removal");
                        var actual = drops(level, pos);
                        boolean should = !empty && (name.equals("watz") || automated || !creative);
                        helper.assertTrue(actual.stream().filter(stack -> stack.is(Items.EMERALD)).mapToInt(ItemStack::getCount).sum() == (should ? 1 : 0)
                                && actual.stream().filter(stack -> stack.is(Items.DIAMOND)).mapToInt(ItemStack::getCount).sum() == (should ? 1 : 0)
                                && actual.stream().allMatch(stack -> stack.is(Items.EMERALD) || stack.is(Items.DIAMOND)),
                                "current empty/multiple pools override without Java fallback: " + name + " automated=" + automated + " creative=" + creative + " empty=" + empty + " drops=" + actual);
                    }
                }
            }
        } finally { field.set(manager, old); clear(level, pos); }
        helper.succeed();
    }

    @GameTest(templateNamespace = HbmNtm.MOD_ID, template = "empty", batch = "sourceWatzRemoval")
    public static void watzRemovalDropsSourceStructuralPartsAndStoredItemsExactlyOnce(GameTestHelper helper) {
        var level = helper.getLevel(); var pos = helper.absolutePos(new BlockPos(4, 8, 4));
        var block = ModBlocks.WATZ.get();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "WatzRemoval"));
        player.setPos(pos.getX() + 3, pos.getY(), pos.getZ() + 3);
        for (boolean creative : List.of(false, true)) for (boolean automated : List.of(false, true)) {
            clear(level, pos); level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
            var watz = (com.hbm.ntm.blockentity.WatzReactorBlockEntity) level.getBlockEntity(pos);
            var stored = new ItemStack(Items.DIAMOND); stored.getOrCreateTag().putString("source", "watz-stored");
            watz.getItems().setStackInSlot(0, stored);
            for (int repeat = 0; repeat < 3; repeat++) helper.assertTrue(Block.getDrops(block.defaultBlockState(), level, pos, watz).isEmpty(), "Watz ordinary self loot stays empty");
            helper.assertTrue(watz.getItems().getStackInSlot(0).getCount() == 1, "Watz ordinary query never consumes stored pellet");
            player.gameMode.changeGameModeForPlayer(creative ? GameType.CREATIVE : GameType.SURVIVAL);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            if (automated) level.destroyBlock(pos, false); else helper.assertTrue(player.gameMode.destroyBlock(pos), "native Watz removal");
            var actual = drops(level, pos);
            for (String row : List.of("watz_end:48", "bolt_dura_steel:192", "watz_element:36", "watz_cooler:26", "struct_watz_core:1")) {
                String[] pair = row.split(":"); var item = ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation(HbmNtm.MOD_ID, pair[0]));
                helper.assertTrue(actual.stream().filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum() == Integer.parseInt(pair[1]), "source structural quantity " + row);
            }
            helper.assertTrue(actual.stream().filter(stack -> stack.is(Items.DIAMOND) && ItemStack.isSameItemSameTags(stack, stored)).mapToInt(ItemStack::getCount).sum() == 1, "stored Watz item released once with NBT");
            helper.assertTrue(actual.stream().noneMatch(stack -> stack.is(block.asItem())), "assembled Watz never drops itself");
        }
        clear(level, pos); helper.succeed();
    }

    private static List<ItemStack> drops(ServerLevel level, BlockPos pos) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(64)).stream().map(entity -> entity.getItem().copy()).toList();
    }

    /** GameTest worlds may start with doTileDrops disabled. Restore the caller's setting even on a failed assertion. */
    private static AutoCloseable enableBlockDrops(ServerLevel level) {
        var rule = level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOBLOCKDROPS);
        boolean previous = rule.get();
        rule.set(true, level.getServer());
        return () -> rule.set(previous, level.getServer());
    }

    private static void clear(ServerLevel level, BlockPos pos) {
        level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(64)).forEach(ItemEntity::discard);
        if (!level.isEmptyBlock(pos)) level.removeBlock(pos, false);
    }

    private static void loadLayoutChunks(ServerLevel level, BlockPos core) {
        // Operational multiblocks intentionally reject unloaded layout cells.
        // Loading the test core alone is insufficient near a chunk boundary.
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++)
            level.getChunkAt(core.offset(x * 16, 0, z * 16));
    }

    private static void prepareLayoutSpace(ServerLevel level, BlockPos pos, BlockState state) {
        clear(level, pos);
        if (state.getBlock() instanceof MultiblockCoreBlock core) {
            var layout = core.getMultiblockLayout(state, level, pos);
            if (layout != null) {
                var occupied = new ArrayList<String>();
                for (var offset : layout.checkOffsets()) if (!offset.equals(BlockPos.ZERO) && !level.getBlockState(pos.offset(offset)).canBeReplaced())
                    occupied.add(offset + "=" + level.getBlockState(pos.offset(offset)));
                if (!occupied.isEmpty()) HbmNtm.LOGGER.info("SPECIAL_SETUP_CLEAR_BLOCKERS {} {}", state.getBlock(), occupied);
                // Registry sweeps reuse one site. Source onRemove callbacks can
                // leave world effects/segments that are valid gameplay but are
                // not part of the next machine's placement fixture.
                MultiblockHelper.withClearing(level, pos, () -> {
                    for (var offset : layout.checkOffsets()) if (!offset.equals(BlockPos.ZERO)) level.removeBlock(pos.offset(offset), false);
                });
            }
        }
        level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(64)).forEach(ItemEntity::discard);
    }

    private static void completeLayout(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof com.hbm.ntm.multiblock.LegacyMultiblockPlaceable placeable)
            placeable.completeDirectMultiblockPlacement(level, pos, state, null, new ItemStack(state.getBlock()));
        if (!level.getBlockState(pos).is(state.getBlock())) throw new IllegalStateException("source fixture core disappeared: " + state);
        if (state.getBlock() instanceof MultiblockCoreBlock core && core.requiresCompleteOperationalLayout(state, level, pos)
                && !MultiblockHelper.isOperationalCoreLayoutComplete(level, pos))
            throw new IllegalStateException("source fixture incomplete: " + state + " " + MultiblockHelper.findCoreLayoutProblems(level, pos));
    }

    private static boolean same(List<ItemStack> a, List<ItemStack> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) if (a.get(i).getCount() != b.get(i).getCount() || !ItemStack.isSameItemSameTags(a.get(i), b.get(i))) return false;
        return true;
    }

    private SpecialRemovalGameTests() { }
}
