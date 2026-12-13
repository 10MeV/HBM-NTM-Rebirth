package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.conveyor.ConveyorRoutePlanner.ConveyorWandType;
import com.hbm.ntm.api.redstoneoverradio.RORInteractive;
import com.hbm.ntm.api.redstoneoverradio.RTTYSystem;
import com.hbm.ntm.blockentity.PneumaticStorageClutterBlockEntity;
import com.hbm.ntm.blockentity.PneumaticStorageExporterBlockEntity;
import com.hbm.ntm.blockentity.PneumaticStorageImporterBlockEntity;
import com.hbm.ntm.blockentity.PneumaticStorageMonoBlockEntity;
import com.hbm.ntm.menu.PneumaticStorageImporterMenu;
import com.hbm.ntm.item.ConveyorWandItem;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticNodespace;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@PrefixGameTestTemplate(false)
public final class PneumaticStorageCompletionGameTests {
    private PneumaticStorageCompletionGameTests() {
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
