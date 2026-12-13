package com.hbm.ntm.util;

import com.hbm.ntm.util.HbmRegistryUtil;
import com.hbm.ntm.item.BedrockOreItem;
import com.hbm.ntm.item.ConveyorWandItem;
import com.hbm.ntm.item.DroneItem;
import com.hbm.ntm.item.FluidDuctVariantBlockItem;
import com.hbm.ntm.item.FluidIconItem;
import com.hbm.ntm.item.FluidPipeBlockItem;
import com.hbm.ntm.item.FoundryMoldItem;
import com.hbm.ntm.item.HbmFluidContainerItem;
import com.hbm.ntm.item.HbmInfiniteFluidItem;
import com.hbm.ntm.item.LegacyStateBlockItem;
import com.hbm.ntm.item.LegacyStateMultiblockBlockItem;
import com.hbm.ntm.item.SirenCassetteItem;
import com.hbm.ntm.satellite.SatelliteItem;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public final class HbmItemStackUtil {
    public static final String LEGACY_ITEMS_TAG = "items";
    public static final String LEGACY_SLOT_TAG = "slot";

    private HbmItemStackUtil() {
    }

    public static ItemStack carefulCopy(ItemStack stack) {
        return stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack.copy();
    }

    /** Source new ItemStack(item, count, meta), retaining recorded modern metadata carriers only. */
    public static ItemStack copyItemAndLegacyMetadata(ItemStack source) {
        if (source == null || source.isEmpty()) return ItemStack.EMPTY;
        ItemStack result = new ItemStack(source.getItem(), source.getCount());
        if (source.getDamageValue() != 0 || source.isDamageableItem()) result.setDamageValue(source.getDamageValue());
        CompoundTag tag = source.getTag();
        if (tag == null) return result;
        if (tag.contains(LegacyStateBlockItem.TAG_VARIANT, Tag.TAG_INT)) {
            if (source.getItem() instanceof LegacyStateBlockItem item) {
                result = LegacyStateBlockItem.createStack(item, item.getVariant(source));
            } else if (source.getItem() instanceof LegacyStateMultiblockBlockItem item) {
                result = LegacyStateMultiblockBlockItem.createStack(item, item.getVariant(source));
            } else if (source.getItem() instanceof SatelliteItem) {
                result = SatelliteItem.stack(source.getItem(), SatelliteItem.variantOf(source));
            } else if (source.getItem() instanceof FluidDuctVariantBlockItem item) {
                result = FluidDuctVariantBlockItem.createStack(item, item.getLegacyMetadata(source));
            }
        }
        if (source.getItem() instanceof DroneItem && tag.contains("droneType", Tag.TAG_STRING)) {
            DroneItem.withType(result, DroneItem.typeOf(source));
        } else if (source.getItem() instanceof ConveyorWandItem && tag.contains("Type", Tag.TAG_STRING)) {
            result = ConveyorWandItem.createStack(source.getItem(), ConveyorWandItem.getType(source), source.getCount());
        } else if (source.getItem() instanceof BedrockOreItem && (tag.contains("grade") || tag.contains("type"))) {
            result = BedrockOreItem.make(BedrockOreItem.getGrade(source), BedrockOreItem.getType(source));
        } else if (source.getItem() instanceof FoundryMoldItem && tag.contains("mold")) {
            result = FoundryMoldItem.stackFor(FoundryMoldItem.getMold(source));
        } else if (source.getItem() instanceof FluidIconItem) {
            result = FluidIconItem.make(FluidIconItem.getFluidType(source), 0);
        } else if (source.getItem() instanceof FluidPipeBlockItem item
                && (tag.contains("hbm_fluid_type") || tag.contains("hbm_fluid_type_id"))) {
            result = FluidPipeBlockItem.createStack(item, FluidPipeBlockItem.getFluidType(source));
        } else if (source.getItem() instanceof SirenCassetteItem && tag.contains(SirenCassetteItem.TAG_TRACK_ID)) {
            result = SirenCassetteItem.stackForTrack(source.getItem(), SirenCassetteItem.track(source));
        } else if (source.getItem() instanceof HbmFluidContainerItem item && !(item instanceof HbmInfiniteFluidItem)) {
            // Old fixed-container metadata chose the fluid, never a partial fill or custom pressure.
            result = item.createFilledStack(item.getFirstFluidType(source));
        }
        if (source.getDamageValue() != 0 || source.isDamageableItem()) result.setDamageValue(source.getDamageValue());
        result.setCount(source.getCount());
        return result;
    }

    public static ItemStack carefulCopyWithSize(ItemStack stack, int size) {
        if (stack == null || stack.isEmpty() || size <= 0) {
            return ItemStack.EMPTY;
        }
        return stack.copyWithCount(size);
    }

    public static ItemStack[] carefulCopyArray(ItemStack[] array) {
        return array == null ? null : carefulCopyArray(array, 0, array.length - 1);
    }

    public static ItemStack[] carefulCopyArray(ItemStack[] array, int start, int end) {
        if (array == null) {
            return null;
        }
        ItemStack[] copy = new ItemStack[array.length];
        for (int slot = Math.max(0, start); slot <= Math.min(end, array.length - 1); slot++) {
            copy[slot] = carefulCopy(array[slot]);
        }
        return copy;
    }

    public static ItemStack[] carefulCopyArrayTruncate(ItemStack[] array, int start, int end) {
        if (array == null || end < start) {
            return null;
        }
        int from = Math.max(0, start);
        int to = Math.min(end, array.length - 1);
        if (to < from) {
            return new ItemStack[0];
        }
        ItemStack[] copy = new ItemStack[to - from + 1];
        for (int index = 0; index < copy.length; index++) {
            copy[index] = carefulCopy(array[from + index]);
        }
        return copy;
    }

    public static NonNullList<ItemStack> carefulCopyList(NonNullList<ItemStack> stacks) {
        NonNullList<ItemStack> copy = NonNullList.withSize(stacks.size(), ItemStack.EMPTY);
        for (int slot = 0; slot < stacks.size(); slot++) {
            copy.set(slot, carefulCopy(stacks.get(slot)));
        }
        return copy;
    }

    public static ItemStack[] carefulCopyArray(IItemHandler items) {
        if (items == null) {
            return new ItemStack[0];
        }
        ItemStack[] copy = new ItemStack[items.getSlots()];
        for (int slot = 0; slot < items.getSlots(); slot++) {
            copy[slot] = carefulCopy(items.getStackInSlot(slot));
        }
        return copy;
    }

    public static boolean areStacksCompatible(ItemStack first, ItemStack second) {
        if (first == null || second == null) {
            return first == second;
        }
        if (first.isEmpty() || second.isEmpty()) {
            return first.isEmpty() && second.isEmpty();
        }
        return ItemStack.isSameItemSameTags(first, second);
    }

    public static boolean doesStackDataMatch(ItemStack first, ItemStack second) {
        return areStacksCompatible(first, second);
    }

    public static ItemStack addTooltipToStack(ItemStack stack, String... lines) {
        if (stack == null || stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        CompoundTag tag = stack.getOrCreateTag();
        CompoundTag display = new CompoundTag();
        ListTag lore = new ListTag();
        for (String line : lines) {
            Component text = Component.literal(ChatFormatting.RESET + "" + ChatFormatting.GRAY
                    + (line == null ? "" : line));
            lore.add(StringTag.valueOf(Component.Serializer.toJson(text)));
        }
        display.put("Lore", lore);
        tag.put("display", display);
        return stack;
    }

    public static ItemStack addStackSizeLabel(ItemStack stack) {
        if (stack != null && !stack.isEmpty() && stack.getCount() > 64) {
            int stacks = stack.getCount() / 64;
            int items = stack.getCount() % 64;
            addTooltipToStack(stack, ChatFormatting.RED + "" + stacks + "x64" + (items > 0 ? " + " + items : ""));
        }
        return stack;
    }

    public static void addStacksToNbt(ItemStack container, ItemStack... stacks) {
        if (container == null || container.isEmpty()) {
            return;
        }
        putLegacyItems(container, saveLegacyItems(stacks).getList(LEGACY_ITEMS_TAG, Tag.TAG_COMPOUND), false);
    }

    public static void addStacksToNBT(ItemStack container, ItemStack... stacks) {
        addStacksToNbt(container, stacks);
    }

    public static void addStacksToNbt(ItemStack container, List<ItemStack> stacks) {
        addStacksToNbt(container, stacks == null ? new ItemStack[0] : stacks.toArray(ItemStack[]::new));
    }

    public static void addStacksToNBT(ItemStack container, List<ItemStack> stacks) {
        addStacksToNbt(container, stacks);
    }

    public static void setStacksToNbt(ItemStack container, ItemStack[] stacks, boolean removeWhenEmpty) {
        if (container == null || container.isEmpty()) {
            return;
        }
        ListTag list = saveLegacyItems(stacks).getList(LEGACY_ITEMS_TAG, Tag.TAG_COMPOUND);
        putLegacyItems(container, list, removeWhenEmpty);
    }

    public static void setStacksToNBT(ItemStack container, ItemStack[] stacks, boolean removeWhenEmpty) {
        setStacksToNbt(container, stacks, removeWhenEmpty);
    }

    public static void setStacksToNbt(ItemStack container, NonNullList<ItemStack> stacks, boolean removeWhenEmpty) {
        if (container == null || container.isEmpty()) {
            return;
        }
        ListTag list = saveLegacyItems(stacks).getList(LEGACY_ITEMS_TAG, Tag.TAG_COMPOUND);
        putLegacyItems(container, list, removeWhenEmpty);
    }

    public static void setStacksToNBT(ItemStack container, NonNullList<ItemStack> stacks, boolean removeWhenEmpty) {
        setStacksToNbt(container, stacks, removeWhenEmpty);
    }

    public static boolean hasLegacyItemsTag(ItemStack container) {
        return container != null && !container.isEmpty() && container.hasTag()
                && container.getTag().contains(LEGACY_ITEMS_TAG, Tag.TAG_LIST);
    }

    public static NonNullList<ItemStack> readStacksFromNbt(ItemStack container) {
        int count = 0;
        if (container != null && container.hasTag()) {
            count = slottedItemListSize(container.getTag());
        }
        return readStacksFromNbt(container, count);
    }

    public static NonNullList<ItemStack> readStacksFromNbt(ItemStack container, int count) {
        if (container == null || container.isEmpty() || !container.hasTag()) {
            return NonNullList.withSize(Math.max(0, count), ItemStack.EMPTY);
        }
        return loadLegacyOrForgeItems(container.getTag(), count);
    }

    public static ItemStack[] readStackArrayFromNbt(ItemStack container) {
        NonNullList<ItemStack> stacks = readStacksFromNbt(container);
        return stacks.toArray(ItemStack[]::new);
    }

    public static ItemStack[] readStackArrayFromNBT(ItemStack container) {
        return readStackArrayFromNbt(container);
    }

    public static ItemStack[] readStackArrayFromNbt(ItemStack container, int count) {
        NonNullList<ItemStack> stacks = readStacksFromNbt(container, count);
        return stacks.toArray(ItemStack[]::new);
    }

    public static ItemStack[] readStackArrayFromNBT(ItemStack container, int count) {
        return readStackArrayFromNbt(container, count);
    }

    public static ItemStack[] readStacksFromNBT(ItemStack container) {
        return readStackArrayFromNbt(container);
    }

    public static ItemStack[] readStacksFromNBT(ItemStack container, int count) {
        return readStackArrayFromNbt(container, count);
    }

    public static CompoundTag saveLegacyItems(ItemStackHandler items) {
        return saveLegacyItems((IItemHandler) items);
    }

    public static CompoundTag saveLegacyItems(IItemHandler items) {
        if (items == null) {
            return saveLegacyItems((ItemStack[]) null);
        }
        NonNullList<ItemStack> stacks = NonNullList.withSize(items.getSlots(), ItemStack.EMPTY);
        for (int slot = 0; slot < items.getSlots(); slot++) {
            stacks.set(slot, items.getStackInSlot(slot));
        }
        return saveLegacyItems(stacks);
    }

    public static CompoundTag saveLegacyItems(Container items) {
        if (items == null) {
            return saveLegacyItems((ItemStack[]) null);
        }
        NonNullList<ItemStack> stacks = NonNullList.withSize(items.getContainerSize(), ItemStack.EMPTY);
        for (int slot = 0; slot < items.getContainerSize(); slot++) {
            stacks.set(slot, items.getItem(slot));
        }
        return saveLegacyItems(stacks);
    }

    public static CompoundTag saveLegacyItems(ItemStack[] items) {
        CompoundTag tag = new CompoundTag();
        tag.put(LEGACY_ITEMS_TAG, saveSlottedItems(items, LEGACY_SLOT_TAG));
        return tag;
    }

    public static CompoundTag saveLegacyItems(NonNullList<ItemStack> items) {
        if (items == null) {
            return saveLegacyItems((ItemStack[]) null);
        }
        CompoundTag tag = new CompoundTag();
        tag.put(LEGACY_ITEMS_TAG, saveSlottedItems(items, LEGACY_SLOT_TAG));
        return tag;
    }

    public static ListTag saveSlottedItems(ItemStack[] items, String slotKey) {
        ListTag list = new ListTag();
        if (items == null) {
            return list;
        }
        String key = validSlotKey(slotKey);
        for (int slot = 0; slot < items.length; slot++) {
            ItemStack stack = items[slot];
            if (stack != null && !stack.isEmpty()) {
                CompoundTag stackTag = new CompoundTag();
                stackTag.putByte(key, (byte) slot);
                stack.save(stackTag);
                list.add(stackTag);
            }
        }
        return list;
    }

    public static ListTag saveSlottedItems(NonNullList<ItemStack> items, String slotKey) {
        if (items == null) {
            return new ListTag();
        }
        ListTag list = new ListTag();
        String key = validSlotKey(slotKey);
        for (int slot = 0; slot < items.size(); slot++) {
            ItemStack stack = items.get(slot);
            if (!stack.isEmpty()) {
                CompoundTag stackTag = new CompoundTag();
                stackTag.putByte(key, (byte) slot);
                stack.save(stackTag);
                list.add(stackTag);
            }
        }
        return list;
    }

    public static ListTag saveSlottedItems(ItemStackHandler items, String slotKey) {
        return saveSlottedItems((IItemHandler) items, slotKey);
    }

    public static ListTag saveSlottedItems(IItemHandler items, String slotKey) {
        ListTag list = new ListTag();
        if (items == null) {
            return list;
        }
        String key = validSlotKey(slotKey);
        for (int slot = 0; slot < items.getSlots(); slot++) {
            ItemStack stack = items.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                CompoundTag stackTag = new CompoundTag();
                stackTag.putByte(key, (byte) slot);
                stack.save(stackTag);
                list.add(stackTag);
            }
        }
        return list;
    }

    public static ListTag saveSlottedItems(Container items, String slotKey) {
        ListTag list = new ListTag();
        if (items == null) {
            return list;
        }
        String key = validSlotKey(slotKey);
        for (int slot = 0; slot < items.getContainerSize(); slot++) {
            ItemStack stack = items.getItem(slot);
            if (!stack.isEmpty()) {
                CompoundTag stackTag = new CompoundTag();
                stackTag.putByte(key, (byte) slot);
                stack.save(stackTag);
                list.add(stackTag);
            }
        }
        return list;
    }

    public static void saveSlottedItemsToTag(CompoundTag target, String listKey, String slotKey, ItemStack[] items) {
        if (target == null || listKey == null || listKey.isBlank()) {
            return;
        }
        target.put(listKey, saveSlottedItems(items, slotKey));
    }

    public static void saveSlottedItemsToTag(CompoundTag target, String listKey, String slotKey,
            NonNullList<ItemStack> items) {
        if (target == null || listKey == null || listKey.isBlank()) {
            return;
        }
        target.put(listKey, saveSlottedItems(items, slotKey));
    }

    public static void saveSlottedItemsToTag(CompoundTag target, String listKey, String slotKey,
            ItemStackHandler items) {
        saveSlottedItemsToTag(target, listKey, slotKey, (IItemHandler) items);
    }

    public static void saveSlottedItemsToTag(CompoundTag target, String listKey, String slotKey,
            IItemHandler items) {
        if (target == null || listKey == null || listKey.isBlank()) {
            return;
        }
        target.put(listKey, saveSlottedItems(items, slotKey));
    }

    public static void saveSlottedItemsToTag(CompoundTag target, String listKey, String slotKey, Container items) {
        if (target == null || listKey == null || listKey.isBlank()) {
            return;
        }
        target.put(listKey, saveSlottedItems(items, slotKey));
    }

    public static void saveLegacyItemsToTag(CompoundTag target, ItemStackHandler items) {
        saveLegacyItemsToTag(target, LEGACY_ITEMS_TAG, (IItemHandler) items);
    }

    public static void saveLegacyItemsToTag(CompoundTag target, IItemHandler items) {
        saveLegacyItemsToTag(target, LEGACY_ITEMS_TAG, items);
    }

    public static void saveLegacyItemsToTag(CompoundTag target, String key, IItemHandler items) {
        if (target == null || key == null || key.isBlank()) {
            return;
        }
        target.put(key, saveLegacyItems(items).getList(LEGACY_ITEMS_TAG, Tag.TAG_COMPOUND));
    }

    public static void saveLegacyItemsToTag(CompoundTag target, Container items) {
        saveLegacyItemsToTag(target, LEGACY_ITEMS_TAG, items);
    }

    public static void saveLegacyItemsToTag(CompoundTag target, String key, Container items) {
        if (target == null || key == null || key.isBlank()) {
            return;
        }
        target.put(key, saveLegacyItems(items).getList(LEGACY_ITEMS_TAG, Tag.TAG_COMPOUND));
    }

    public static void saveLegacyItemsToTag(CompoundTag target, ItemStack[] items) {
        saveLegacyItemsToTag(target, LEGACY_ITEMS_TAG, items);
    }

    public static void saveLegacyItemsToTag(CompoundTag target, String key, ItemStack[] items) {
        if (target == null || key == null || key.isBlank()) {
            return;
        }
        target.put(key, saveLegacyItems(items).getList(LEGACY_ITEMS_TAG, Tag.TAG_COMPOUND));
    }

    public static void saveLegacyItemsToTag(CompoundTag target, NonNullList<ItemStack> items) {
        saveLegacyItemsToTag(target, LEGACY_ITEMS_TAG, items);
    }

    public static void saveLegacyItemsToTag(CompoundTag target, String key, NonNullList<ItemStack> items) {
        if (target == null || key == null || key.isBlank()) {
            return;
        }
        target.put(key, saveLegacyItems(items).getList(LEGACY_ITEMS_TAG, Tag.TAG_COMPOUND));
    }

    public static void saveLegacyItemsCompoundToTag(CompoundTag target, String key, ItemStackHandler items) {
        saveLegacyItemsCompoundToTag(target, key, (IItemHandler) items);
    }

    public static void saveLegacyItemsCompoundToTag(CompoundTag target, String key, IItemHandler items) {
        if (target == null || key == null || key.isBlank()) {
            return;
        }
        target.put(key, saveLegacyItems(items));
    }

    public static void saveLegacyItemsCompoundToTag(CompoundTag target, String key, Container items) {
        if (target == null || key == null || key.isBlank()) {
            return;
        }
        target.put(key, saveLegacyItems(items));
    }

    public static void saveLegacyItemsCompoundToTag(CompoundTag target, String key, ItemStack[] items) {
        if (target == null || key == null || key.isBlank()) {
            return;
        }
        target.put(key, saveLegacyItems(items));
    }

    public static void saveLegacyItemsCompoundToTag(CompoundTag target, String key, NonNullList<ItemStack> items) {
        if (target == null || key == null || key.isBlank()) {
            return;
        }
        target.put(key, saveLegacyItems(items));
    }

    public static void loadLegacyItems(CompoundTag tag, ItemStackHandler items) {
        if (items == null) {
            return;
        }
        NonNullList<ItemStack> stacks = loadLegacyItems(tag, items.getSlots());
        for (int slot = 0; slot < stacks.size(); slot++) {
            items.setStackInSlot(slot, stacks.get(slot));
        }
    }

    public static void loadLegacyItems(CompoundTag tag, String key, ItemStackHandler items) {
        loadLegacyItems(wrapLegacyItemsList(tag, key), items);
    }

    public static void loadLegacyItemsCompound(CompoundTag tag, String key, ItemStackHandler items) {
        loadLegacyItems(getCompoundOrWrappedLegacyList(tag, key), items);
    }

    public static void loadLegacyOrForgeItemsCompound(CompoundTag tag, String key, ItemStackHandler items) {
        loadLegacyOrForgeItems(getCompoundOrWrappedLegacyList(tag, key), items);
    }

    public static void loadLegacyOrForgeItems(CompoundTag tag, ItemStackHandler items) {
        if (items == null) {
            return;
        }
        if (tag != null && tag.contains(LEGACY_ITEMS_TAG, Tag.TAG_LIST)) {
            loadLegacyItems(tag, items);
        } else {
            loadSlottedItems(tag, "Items", "Slot", items);
        }
    }

    public static void loadLegacyOrForgeItems(CompoundTag tag, ItemStack[] items) {
        if (items == null) {
            return;
        }
        if (tag != null && tag.contains(LEGACY_ITEMS_TAG, Tag.TAG_LIST)) {
            loadLegacyItems(tag, items);
        } else {
            loadSlottedItems(tag, "Items", "Slot", items);
        }
    }

    public static void loadLegacyOrForgeItemsCompound(CompoundTag tag, String key, ItemStack[] items) {
        loadLegacyOrForgeItems(getCompoundOrWrappedLegacyList(tag, key), items);
    }

    public static void loadLegacyItems(CompoundTag tag, ItemStack[] items) {
        if (items == null) {
            return;
        }
        loadSlottedItems(tag, LEGACY_ITEMS_TAG, LEGACY_SLOT_TAG, items);
    }

    public static void loadLegacyItems(CompoundTag tag, String key, ItemStack[] items) {
        loadLegacyItems(wrapLegacyItemsList(tag, key), items);
    }

    public static void loadLegacyItemsCompound(CompoundTag tag, String key, ItemStack[] items) {
        loadLegacyItems(getCompoundOrWrappedLegacyList(tag, key), items);
    }

    public static void loadLegacyItems(CompoundTag tag, Container items) {
        if (items == null) {
            return;
        }
        NonNullList<ItemStack> stacks = loadLegacyItems(tag, items.getContainerSize());
        for (int slot = 0; slot < stacks.size(); slot++) {
            items.setItem(slot, stacks.get(slot));
        }
        items.setChanged();
    }

    public static void loadLegacyItems(CompoundTag tag, String key, Container items) {
        loadLegacyItems(wrapLegacyItemsList(tag, key), items);
    }

    public static void loadLegacyItemsCompound(CompoundTag tag, String key, Container items) {
        loadLegacyItems(getCompoundOrWrappedLegacyList(tag, key), items);
    }

    public static void loadLegacyOrForgeItems(CompoundTag tag, Container items) {
        if (items == null) {
            return;
        }
        NonNullList<ItemStack> stacks = loadLegacyOrForgeItems(tag, items.getContainerSize());
        for (int slot = 0; slot < stacks.size(); slot++) {
            items.setItem(slot, stacks.get(slot));
        }
        items.setChanged();
    }

    public static void loadLegacyOrForgeItemsCompound(CompoundTag tag, String key, Container items) {
        loadLegacyOrForgeItems(getCompoundOrWrappedLegacyList(tag, key), items);
    }

    public static void loadLegacyItems(CompoundTag tag, NonNullList<ItemStack> items) {
        if (items == null) {
            return;
        }
        loadSlottedItems(tag, LEGACY_ITEMS_TAG, LEGACY_SLOT_TAG, items);
    }

    public static void loadLegacyItems(CompoundTag tag, String key, NonNullList<ItemStack> items) {
        loadLegacyItems(wrapLegacyItemsList(tag, key), items);
    }

    public static void loadLegacyItemsCompound(CompoundTag tag, String key, NonNullList<ItemStack> items) {
        loadLegacyItems(getCompoundOrWrappedLegacyList(tag, key), items);
    }

    public static void loadLegacyOrForgeItems(CompoundTag tag, NonNullList<ItemStack> items) {
        if (items == null) {
            return;
        }
        if (tag != null && tag.contains(LEGACY_ITEMS_TAG, Tag.TAG_LIST)) {
            loadLegacyItems(tag, items);
        } else {
            loadSlottedItems(tag, "Items", "Slot", items);
        }
    }

    public static void loadLegacyOrForgeItemsCompound(CompoundTag tag, String key, NonNullList<ItemStack> items) {
        loadLegacyOrForgeItems(getCompoundOrWrappedLegacyList(tag, key), items);
    }

    public static NonNullList<ItemStack> loadLegacyOrForgeItems(CompoundTag tag, int slotCount) {
        NonNullList<ItemStack> items = NonNullList.withSize(Math.max(0, slotCount), ItemStack.EMPTY);
        loadLegacyOrForgeItems(tag, items);
        return items;
    }

    public static NonNullList<ItemStack> loadLegacyItems(CompoundTag tag, int slotCount) {
        NonNullList<ItemStack> items = NonNullList.withSize(Math.max(0, slotCount), ItemStack.EMPTY);
        loadSlottedItems(tag, LEGACY_ITEMS_TAG, LEGACY_SLOT_TAG, items);
        return items;
    }

    public static void loadSlottedItems(CompoundTag tag, String listKey, String slotKey, ItemStack[] target) {
        if (target == null) {
            return;
        }
        for (int slot = 0; slot < target.length; slot++) {
            target[slot] = ItemStack.EMPTY;
        }
        if (tag == null || listKey == null || listKey.isBlank() || !tag.contains(listKey, Tag.TAG_LIST)) {
            return;
        }
        loadSlottedItems(tag.getList(listKey, Tag.TAG_COMPOUND), slotKey, target);
    }

    public static void loadSlottedItems(CompoundTag tag, String listKey, String slotKey, ItemStackHandler target) {
        if (target == null) {
            return;
        }
        NonNullList<ItemStack> stacks = NonNullList.withSize(target.getSlots(), ItemStack.EMPTY);
        loadSlottedItems(tag, listKey, slotKey, stacks);
        for (int slot = 0; slot < stacks.size(); slot++) {
            target.setStackInSlot(slot, stacks.get(slot));
        }
    }

    public static void loadSlottedItems(CompoundTag tag, String listKey, String slotKey, Container target) {
        if (target == null) {
            return;
        }
        for (int slot = 0; slot < target.getContainerSize(); slot++) {
            target.setItem(slot, ItemStack.EMPTY);
        }
        if (tag != null && listKey != null && !listKey.isBlank() && tag.contains(listKey, Tag.TAG_LIST)) {
            loadSlottedItems(tag.getList(listKey, Tag.TAG_COMPOUND), slotKey, target);
        }
        target.setChanged();
    }

    public static void loadSlottedItems(CompoundTag tag, String listKey, String slotKey,
            NonNullList<ItemStack> target) {
        if (target == null) {
            return;
        }
        for (int slot = 0; slot < target.size(); slot++) {
            target.set(slot, ItemStack.EMPTY);
        }
        if (tag == null || listKey == null || listKey.isBlank() || !tag.contains(listKey, Tag.TAG_LIST)) {
            return;
        }
        loadSlottedItems(tag.getList(listKey, Tag.TAG_COMPOUND), slotKey, target);
    }

    public static void loadSlottedItems(ListTag list, String slotKey, ItemStack[] target) {
        if (list == null || target == null) {
            return;
        }
        String key = validSlotKey(slotKey);
        for (int index = 0; index < list.size(); index++) {
            CompoundTag stackTag = list.getCompound(index);
            int slot = stackTag.getByte(key) & 255;
            if (slot >= 0 && slot < target.length) {
                target[slot] = ItemStack.of(stackTag);
            }
        }
    }

    public static void loadSlottedItems(ListTag list, String slotKey, NonNullList<ItemStack> target) {
        if (list == null || target == null) {
            return;
        }
        String key = validSlotKey(slotKey);
        for (int index = 0; index < list.size(); index++) {
            CompoundTag stackTag = list.getCompound(index);
            int slot = stackTag.getByte(key) & 255;
            if (slot >= 0 && slot < target.size()) {
                target.set(slot, ItemStack.of(stackTag));
            }
        }
    }

    public static void loadSlottedItems(ListTag list, String slotKey, ItemStackHandler target) {
        if (list == null || target == null) {
            return;
        }
        String key = validSlotKey(slotKey);
        for (int index = 0; index < list.size(); index++) {
            CompoundTag stackTag = list.getCompound(index);
            int slot = stackTag.getByte(key) & 255;
            if (slot >= 0 && slot < target.getSlots()) {
                target.setStackInSlot(slot, ItemStack.of(stackTag));
            }
        }
    }

    public static void loadSlottedItems(ListTag list, String slotKey, Container target) {
        if (list == null || target == null) {
            return;
        }
        String key = validSlotKey(slotKey);
        boolean changed = false;
        for (int index = 0; index < list.size(); index++) {
            CompoundTag stackTag = list.getCompound(index);
            int slot = stackTag.getByte(key) & 255;
            if (slot >= 0 && slot < target.getContainerSize()) {
                target.setItem(slot, ItemStack.of(stackTag));
                changed = true;
            }
        }
        if (changed) {
            target.setChanged();
        }
    }

    private static CompoundTag wrapLegacyItemsList(CompoundTag tag, String key) {
        if (tag == null || key == null || key.isBlank() || !tag.contains(key, Tag.TAG_LIST)) {
            return null;
        }
        CompoundTag wrapper = new CompoundTag();
        wrapper.put(LEGACY_ITEMS_TAG, tag.getList(key, Tag.TAG_COMPOUND));
        return wrapper;
    }

    private static CompoundTag getCompoundOrWrappedLegacyList(CompoundTag tag, String key) {
        if (tag == null || key == null || key.isBlank()) {
            return null;
        }
        if (tag.contains(key, Tag.TAG_COMPOUND)) {
            return tag.getCompound(key);
        }
        if (tag.contains(key, Tag.TAG_LIST)) {
            return wrapLegacyItemsList(tag, key);
        }
        return null;
    }

    private static int slottedItemListSize(CompoundTag tag) {
        if (tag == null) {
            return 0;
        }
        if (tag.contains(LEGACY_ITEMS_TAG, Tag.TAG_LIST)) {
            return tag.getList(LEGACY_ITEMS_TAG, Tag.TAG_COMPOUND).size();
        }
        return tag.getList("Items", Tag.TAG_COMPOUND).size();
    }

    private static String validSlotKey(String slotKey) {
        return slotKey == null || slotKey.isBlank() ? LEGACY_SLOT_TAG : slotKey;
    }

    public static List<ItemStack> clearToDrops(ItemStackHandler items) {
        List<ItemStack> drops = new ArrayList<>();
        if (items == null) {
            return drops;
        }
        for (int slot = 0; slot < items.getSlots(); slot++) {
            ItemStack stack = items.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                drops.add(stack.copy());
                items.setStackInSlot(slot, ItemStack.EMPTY);
            }
        }
        return drops;
    }

    public static List<ItemStack> clearToDrops(IItemHandler items) {
        List<ItemStack> drops = new ArrayList<>();
        if (items == null) {
            return drops;
        }
        for (int slot = 0; slot < items.getSlots(); slot++) {
            ItemStack stack = items.extractItem(slot, Integer.MAX_VALUE, false);
            if (!stack.isEmpty()) {
                drops.add(stack);
            }
        }
        return drops;
    }

    public static List<ItemStack> clearToDrops(ItemStack[] items) {
        List<ItemStack> drops = new ArrayList<>();
        if (items == null) {
            return drops;
        }
        for (int slot = 0; slot < items.length; slot++) {
            ItemStack stack = items[slot];
            if (stack != null && !stack.isEmpty()) {
                drops.add(stack.copy());
                items[slot] = ItemStack.EMPTY;
            }
        }
        return drops;
    }

    public static List<ItemStack> clearToDrops(NonNullList<ItemStack> items) {
        List<ItemStack> drops = new ArrayList<>();
        if (items == null) {
            return drops;
        }
        for (int slot = 0; slot < items.size(); slot++) {
            ItemStack stack = items.get(slot);
            if (!stack.isEmpty()) {
                drops.add(stack.copy());
                items.set(slot, ItemStack.EMPTY);
            }
        }
        return drops;
    }

    public static List<ItemStack> clearToDrops(Container items) {
        List<ItemStack> drops = new ArrayList<>();
        if (items == null) {
            return drops;
        }
        for (int slot = 0; slot < items.getContainerSize(); slot++) {
            ItemStack stack = items.getItem(slot);
            if (!stack.isEmpty()) {
                drops.add(stack.copy());
                items.setItem(slot, ItemStack.EMPTY);
            }
        }
        items.setChanged();
        return drops;
    }

    public static void spillItems(Level level, BlockPos pos, IItemHandler items, RandomSource random) {
        if (level == null || pos == null || items == null || level.isClientSide) {
            return;
        }
        RandomSource roll = random == null ? level.random : random;
        for (ItemStack stack : clearToDrops(items)) {
            spillStack(level, pos, stack, roll);
        }
    }

    public static void spillItems(Level level, BlockPos pos, IItemHandler items) {
        spillItems(level, pos, items, level == null ? null : level.random);
    }

    public static void spillItems(Level level, BlockPos pos, NonNullList<ItemStack> items, RandomSource random) {
        if (level == null || pos == null || items == null || level.isClientSide) {
            return;
        }
        RandomSource roll = random == null ? level.random : random;
        for (ItemStack stack : clearToDrops(items)) {
            spillStack(level, pos, stack, roll);
        }
    }

    public static void spillItems(Level level, BlockPos pos, NonNullList<ItemStack> items) {
        spillItems(level, pos, items, level == null ? null : level.random);
    }

    public static void spillItems(Level level, BlockPos pos, ItemStack[] items, RandomSource random) {
        if (level == null || pos == null || items == null || level.isClientSide) {
            return;
        }
        RandomSource roll = random == null ? level.random : random;
        for (ItemStack stack : clearToDrops(items)) {
            spillStack(level, pos, stack, roll);
        }
    }

    public static void spillItems(Level level, BlockPos pos, ItemStack[] items) {
        spillItems(level, pos, items, level == null ? null : level.random);
    }

    public static void spillItems(Level level, BlockPos pos, Container items, RandomSource random) {
        if (level == null || pos == null || items == null || level.isClientSide) {
            return;
        }
        RandomSource roll = random == null ? level.random : random;
        for (ItemStack stack : clearToDrops(items)) {
            spillStack(level, pos, stack, roll);
        }
    }

    public static void spillItems(Level level, BlockPos pos, Container items) {
        spillItems(level, pos, items, level == null ? null : level.random);
    }

    public static void spillItems(Level level, int x, int y, int z, Block block, RandomSource random) {
        spillItems(level, new BlockPos(x, y, z), block, random);
    }

    public static void spillItems(Level level, BlockPos pos, Block block, RandomSource random) {
        if (level == null || pos == null || level.isClientSide) {
            return;
        }
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof Container container) {
            spillItems(level, pos, container, random);
            Block notifyBlock = block == null ? level.getBlockState(pos).getBlock() : block;
            level.updateNeighbourForOutputSignal(pos, notifyBlock);
        }
    }

    public static void spillStack(Level level, BlockPos pos, ItemStack stack, RandomSource random) {
        if (level == null || pos == null || stack == null || stack.isEmpty() || level.isClientSide) {
            return;
        }
        RandomSource roll = random == null ? level.random : random;
        ItemStack remainder = stack.copy();
        float xOffset = roll.nextFloat() * 0.8F + 0.1F;
        float yOffset = roll.nextFloat() * 0.8F + 0.1F;
        float zOffset = roll.nextFloat() * 0.8F + 0.1F;
        while (!remainder.isEmpty()) {
            int split = Math.min(remainder.getCount(), roll.nextInt(21) + 10);
            ItemStack dropped = remainder.split(split);
            ItemEntity entity = new ItemEntity(level, pos.getX() + xOffset, pos.getY() + yOffset,
                    pos.getZ() + zOffset, dropped);
            float motion = 0.05F;
            entity.setDeltaMovement(roll.nextGaussian() * motion, roll.nextGaussian() * motion + 0.2D,
                    roll.nextGaussian() * motion);
            level.addFreshEntity(entity);
        }
    }

    public static void spillStack(Level level, BlockPos pos, ItemStack stack) {
        spillStack(level, pos, stack, level == null ? null : level.random);
    }

    public static void dropStack(Level level, double x, double y, double z, ItemStack stack) {
        if (level == null || level.isClientSide || stack == null || stack.isEmpty()) {
            return;
        }
        level.addFreshEntity(new ItemEntity(level, x, y, z, stack.copy()));
    }

    public static void dropStack(Level level, BlockPos pos, ItemStack stack) {
        if (pos == null) {
            return;
        }
        dropStack(level, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, stack);
    }

    public static void dropStacks(Level level, double x, double y, double z, Iterable<ItemStack> stacks) {
        if (stacks == null) {
            return;
        }
        for (ItemStack stack : stacks) {
            dropStack(level, x, y, z, stack);
        }
    }

    public static void dropStacks(Level level, BlockPos pos, Iterable<ItemStack> stacks) {
        if (pos == null) {
            return;
        }
        dropStacks(level, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, stacks);
    }

    public static void dropStacks(Level level, double x, double y, double z, ItemStack[] stacks) {
        if (stacks == null) {
            return;
        }
        for (ItemStack stack : stacks) {
            dropStack(level, x, y, z, stack);
        }
    }

    public static void dropStacks(Level level, BlockPos pos, ItemStack[] stacks) {
        if (pos == null) {
            return;
        }
        dropStacks(level, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, stacks);
    }

    public static boolean giveOrDrop(Player player, ItemStack stack) {
        return giveOrDrop(player, stack, false);
    }

    public static boolean giveOrDrop(Player player, ItemStack stack, boolean throwRandomly) {
        if (player == null || stack == null || stack.isEmpty()) {
            return true;
        }
        ItemStack copy = stack.copy();
        boolean inserted = addWithoutCreativeDiscard(player, copy);
        if (!copy.isEmpty()) {
            player.drop(copy, throwRandomly);
        }
        return inserted && copy.isEmpty();
    }

    public static boolean giveOrDrop(Player player, ItemStack stack, Level fallbackLevel, double x, double y, double z) {
        if (player == null || stack == null || stack.isEmpty()) {
            return true;
        }
        ItemStack copy = stack.copy();
        boolean inserted = addWithoutCreativeDiscard(player, copy);
        if (!copy.isEmpty() && fallbackLevel != null && !fallbackLevel.isClientSide) {
            dropStack(fallbackLevel, x, y, z, copy);
        }
        return inserted && copy.isEmpty();
    }

    private static boolean addWithoutCreativeDiscard(Player player, ItemStack stack) {
        // Inventory.add otherwise deletes the unaccepted remainder in creative
        // mode. Delivery must retain that remainder for the existing drop path.
        boolean instabuild = player.getAbilities().instabuild;
        try {
            player.getAbilities().instabuild = false;
            return player.getInventory().add(stack);
        } finally {
            player.getAbilities().instabuild = instabuild;
        }
    }

    public static boolean giveOrDrop(Player player, ItemStack stack, Level fallbackLevel, BlockPos pos) {
        if (pos == null) {
            return giveOrDrop(player, stack);
        }
        return giveOrDrop(player, stack, fallbackLevel, pos.getX() + 0.5D, pos.getY() + 0.5D,
                pos.getZ() + 0.5D);
    }

    public static boolean giveOrDropAll(Player player, Iterable<ItemStack> stacks) {
        return giveOrDropAll(player, stacks, false);
    }

    /** Keep native use/attack completion from clearing rewards inserted into the consumed hand. */
    public static boolean giveOrDropAllAfterConsumption(Player player, ItemStack consumed,
            ItemStack beforeConsumption, Iterable<ItemStack> stacks) {
        net.minecraft.world.InteractionHand reservedHand = null;
        if (consumed.isEmpty() && !beforeConsumption.isEmpty()) {
            for (net.minecraft.world.InteractionHand hand : net.minecraft.world.InteractionHand.values()) {
                if (player.getItemInHand(hand) == consumed) {
                    reservedHand = hand;
                    // A full copy of the actual consumed item blocks every native insertion
                    // into this slot, including datapack outputs equal to that item.
                    player.setItemInHand(hand, beforeConsumption.copyWithCount(Math.max(
                            beforeConsumption.getMaxStackSize(), player.getInventory().getMaxStackSize())));
                    break;
                }
            }
        }
        try {
            return giveOrDropAll(player, stacks);
        } finally {
            if (reservedHand != null) player.setItemInHand(reservedHand, consumed);
        }
    }

    public static boolean giveOrDropAll(Player player, Iterable<ItemStack> stacks, boolean throwRandomly) {
        if (stacks == null) {
            return true;
        }
        boolean acceptedAll = true;
        for (ItemStack stack : stacks) {
            acceptedAll &= giveOrDrop(player, stack, throwRandomly);
        }
        return acceptedAll;
    }

    public static boolean giveOrDropAll(Player player, ItemStack[] stacks) {
        return giveOrDropAll(player, stacks, false);
    }

    public static boolean giveOrDropAll(Player player, ItemStack[] stacks, boolean throwRandomly) {
        if (stacks == null) {
            return true;
        }
        boolean acceptedAll = true;
        for (ItemStack stack : stacks) {
            acceptedAll &= giveOrDrop(player, stack, throwRandomly);
        }
        return acceptedAll;
    }

    public static boolean giveOrDropAll(Player player, Iterable<ItemStack> stacks, Level fallbackLevel, double x,
            double y, double z) {
        if (stacks == null) {
            return true;
        }
        boolean acceptedAll = true;
        for (ItemStack stack : stacks) {
            acceptedAll &= giveOrDrop(player, stack, fallbackLevel, x, y, z);
        }
        return acceptedAll;
    }

    public static boolean giveOrDropAll(Player player, Iterable<ItemStack> stacks, Level fallbackLevel, BlockPos pos) {
        if (pos == null) {
            return giveOrDropAll(player, stacks);
        }
        return giveOrDropAll(player, stacks, fallbackLevel, pos.getX() + 0.5D, pos.getY() + 0.5D,
                pos.getZ() + 0.5D);
    }

    public static boolean giveOrDropAll(Player player, ItemStack[] stacks, Level fallbackLevel, double x, double y,
            double z) {
        if (stacks == null) {
            return true;
        }
        boolean acceptedAll = true;
        for (ItemStack stack : stacks) {
            acceptedAll &= giveOrDrop(player, stack, fallbackLevel, x, y, z);
        }
        return acceptedAll;
    }

    public static boolean giveOrDropAll(Player player, ItemStack[] stacks, Level fallbackLevel, BlockPos pos) {
        if (pos == null) {
            return giveOrDropAll(player, stacks);
        }
        return giveOrDropAll(player, stacks, fallbackLevel, pos.getX() + 0.5D, pos.getY() + 0.5D,
                pos.getZ() + 0.5D);
    }

    public static void giveChanceStacksToPlayer(Player player, List<ChanceStack> stacks, RandomSource random) {
        if (player == null || stacks == null || stacks.isEmpty()) {
            return;
        }
        RandomSource roll = random == null ? player.getRandom() : random;
        for (ChanceStack chanceStack : stacks) {
            if (chanceStack != null && chanceStack.roll(roll)) {
                giveOrDrop(player, chanceStack.stack());
            }
        }
    }

    public static List<String> getTagNames(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return List.of();
        }
        return stack.getTags()
                .map(TagKey::location)
                .map(ResourceLocation::toString)
                .toList();
    }

    public static List<String> getOreDictNames(ItemStack stack) {
        return getTagNames(stack);
    }

    public static List<ResourceLocation> getTagIds(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return List.of();
        }
        return stack.getTags()
                .map(TagKey::location)
                .toList();
    }

    public static String getModIdFromItemStack(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        ResourceLocation id = HbmRegistryUtil.itemKey(stack.getItem());
        return id == null ? null : id.getNamespace();
    }

    public static void addNbtFromString(ItemStack stack, String nbt) {
        if (stack == null || stack.isEmpty() || nbt == null || nbt.isBlank()) {
            return;
        }
        try {
            stack.setTag(TagParser.parseTag(nbt));
        } catch (CommandSyntaxException ignored) {
        }
    }

    public static void addNBTFromString(ItemStack stack, String nbt) {
        addNbtFromString(stack, nbt);
    }

    public static boolean isInAnyTag(ItemStack stack, Collection<TagKey<Item>> tags) {
        if (stack == null || stack.isEmpty() || tags == null || tags.isEmpty()) {
            return false;
        }
        for (TagKey<Item> tag : tags) {
            if (stack.is(tag)) {
                return true;
            }
        }
        return false;
    }

    private static void putLegacyItems(ItemStack container, ListTag list, boolean removeWhenEmpty) {
        CompoundTag tag = container.getOrCreateTag();
        if (removeWhenEmpty && list.isEmpty()) {
            tag.remove(LEGACY_ITEMS_TAG);
            if (tag.isEmpty()) {
                container.setTag(null);
            }
        } else {
            tag.put(LEGACY_ITEMS_TAG, list);
        }
    }

    public record ChanceStack(ItemStack stack, float chance) {
        public ChanceStack {
            stack = stack == null ? ItemStack.EMPTY : stack.copy();
            chance = Math.max(0.0F, Math.min(1.0F, chance));
        }

        @Override
        public ItemStack stack() {
            return stack.copy();
        }

        private boolean roll(RandomSource random) {
            return !stack.isEmpty() && (chance >= 1.0F || random.nextFloat() < chance);
        }
    }
}
