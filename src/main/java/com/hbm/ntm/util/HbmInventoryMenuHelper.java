package com.hbm.ntm.util;

import com.hbm.ntm.block.LegacyVisibleMultiblockMachineBlock;
import com.hbm.ntm.energy.HbmBatteryItem;
import com.hbm.ntm.energy.IBatteryItem;
import com.hbm.ntm.item.ItemMachineUpgrade;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;

import java.util.function.IntConsumer;

public final class HbmInventoryMenuHelper {
    public static final String LEGACY_ITEMS_TAG = HbmItemStackUtil.LEGACY_ITEMS_TAG;
    public static final String LEGACY_SLOT_TAG = HbmItemStackUtil.LEGACY_SLOT_TAG;
    public static final String LEGACY_MACHINE_NAME_TAG = "name";
    public static final double LEGACY_MACHINE_USE_DISTANCE_SQR = 128.0D;
    public static final double LEGACY_CLOSE_MENU_USE_DISTANCE_SQR = 64.0D;

    private HbmInventoryMenuHelper() {
    }

    /** TileEntityMachineBase treats any nonempty string, including whitespace, as a literal name. */
    public static boolean hasLegacyMachineName(@org.jetbrains.annotations.Nullable String name) {
        return name != null && !name.isEmpty();
    }

    public static net.minecraft.network.chat.Component legacyMachineTitle(
            @org.jetbrains.annotations.Nullable String name, String translationKey) {
        return hasLegacyMachineName(name) ? net.minecraft.network.chat.Component.literal(name)
                : net.minecraft.network.chat.Component.translatable(translationKey);
    }

    public static String loadLegacyMachineName(CompoundTag tag) {
        return tag.getString(LEGACY_MACHINE_NAME_TAG);
    }

    public static void saveLegacyMachineName(CompoundTag tag, @org.jetbrains.annotations.Nullable String name) {
        if (name != null) tag.putString(LEGACY_MACHINE_NAME_TAG, name);
    }

    public static void copyLegacyMachineName(ItemStack stack, java.util.function.Consumer<String> setter) {
        if (stack.hasCustomHoverName()) setter.accept(stack.getHoverName().getString());
    }

    public static SlotItemHandler outputSlot(IItemHandler items, int slot, int x, int y) {
        return new MenuItemSlot(items, slot, x, y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        };
    }

    public static SlotItemHandler craftingOutputSlot(Player player, IItemHandler items, int slot, int x, int y) {
        return outputSlot(player, items, slot, x, y, null, false);
    }

    public static SlotItemHandler smeltingOutputSlot(Player player, IItemHandler items, int slot, int x, int y,
            OutputExperienceGetter experienceGetter) {
        return outputSlot(player, items, slot, x, y,
                experienceGetter != null ? experienceGetter : stack -> smeltingExperience(player.level(), stack), true);
    }

    private static SlotItemHandler outputSlot(Player player, IItemHandler items, int slot, int x, int y,
            OutputExperienceGetter experienceGetter, boolean smelting) {
        return new MenuItemSlot(items, slot, x, y) {
            private int removeCount;

            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public ItemStack remove(int amount) {
                if (hasItem()) {
                    removeCount += Math.min(amount, getItem().getCount());
                }
                return super.remove(amount);
            }

            @Override
            protected void onQuickCraft(ItemStack stack, int amount) {
                removeCount += amount;
                super.onQuickCraft(stack, amount);
                checkTakeAchievements(stack);
            }

            @Override
            public void onQuickCraft(ItemStack remaining, ItemStack original) {
                // Forge SlotItemHandler overrides vanilla's count-difference callback with a no-op.
                int taken = original.getCount() - remaining.getCount();
                if (taken > 0) {
                    onQuickCraft(original, taken);
                }
            }

            @Override
            protected void checkTakeAchievements(ItemStack stack) {
                stack.onCraftedBy(player.level(), player, removeCount);
                if (experienceGetter != null && player.level() instanceof ServerLevel serverLevel) {
                    awardOutputExperience(player, serverLevel, stack, removeCount, experienceGetter);
                }
                if (smelting) {
                    // SlotSmelting fired this event; CommonForgeEvents owns its rewards/advancements.
                    net.minecraftforge.event.ForgeEventFactory.firePlayerSmeltedEvent(player, stack);
                } else {
                    HbmCraftingAdvancementUtil.fireCraftingAdvancement(
                            player instanceof net.minecraft.server.level.ServerPlayer serverPlayer ? serverPlayer : null,
                            stack);
                }
                removeCount = 0;
            }

            @Override
            public void onTake(Player player, ItemStack stack) {
                checkTakeAchievements(stack);
                super.onTake(player, stack);
            }
        };
    }

    public static SlotItemHandler takeOnlySlot(IItemHandler items, int slot, int x, int y) {
        return outputSlot(items, slot, x, y);
    }

    public static SlotItemHandler validatedSlot(IItemHandler items, int slot, int x, int y) {
        return new SlotItemHandler(items, slot, x, y);
    }

    public static SlotItemHandler upgradeSlot(IItemHandler items, int slot, int x, int y) {
        return new MenuItemSlot(items, slot, x, y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof ItemMachineUpgrade;
            }
        };
    }

    public static SlotItemHandler patternSlot(IItemHandler items, int slot, int x, int y) {
        return patternSlot(items, slot, x, y, false, true);
    }

    public static SlotItemHandler patternSlot(IItemHandler items, int slot, int x, int y, boolean allowStackSize) {
        return patternSlot(items, slot, x, y, allowStackSize, true);
    }

    public static SlotItemHandler hiddenPatternSlot(IItemHandler items, int slot, int x, int y) {
        return patternSlot(items, slot, x, y, false, false);
    }

    public static SlotItemHandler patternSlot(IItemHandler items, int slot, int x, int y, boolean allowStackSize,
            boolean canHover) {
        return new LegacyPatternSlot(items, slot, x, y, allowStackSize, canHover);
    }

    public static SlotItemHandler legacyMachineSlot(IItemHandler items, int slot, int x, int y) {
        return new LegacyMachineSlot(items, slot, x, y);
    }

    public static SlotItemHandler plainMachineSlot(IItemHandler items, int slot, int x, int y) {
        return new PlainMachineSlot(items, slot, x, y);
    }

    public static Slot legacyContainerSlot(Container items, int slot, int x, int y) {
        return new LegacyContainerSlot(items, slot, x, y);
    }

    public static SlotItemHandler deprecatedSlot(IItemHandler items, int slot, int x, int y) {
        return new SlotItemHandler(items, slot, x, y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public boolean mayPickup(Player player) {
                return false;
            }

            @Override
            public boolean isActive() {
                return false;
            }
        };
    }

    public static Slot lockedPlayerSlot(Inventory inventory, int slot, int x, int y) {
        return new Slot(inventory, slot, x, y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public boolean mayPickup(Player player) {
                return false;
            }
        };
    }

    public static void addPlayerInventory(SlotSink sink, Inventory inventory, int x, int y) {
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                sink.add(legacyContainerSlot(inventory, column + row * 9 + 9, x + column * 18,
                        y + row * 18));
            }
        }
    }

    public static void addHotbar(SlotSink sink, Inventory inventory, int x, int y) {
        for (int column = 0; column < 9; column++) {
            sink.add(legacyContainerSlot(inventory, column, x + column * 18, y));
        }
    }

    public static void addHotbar(SlotSink sink, Inventory inventory, int x, int y, int lockedHotbarSlot) {
        for (int column = 0; column < 9; column++) {
            sink.add(column == lockedHotbarSlot
                    ? lockedPlayerSlot(inventory, column, x + column * 18, y)
                    : legacyContainerSlot(inventory, column, x + column * 18, y));
        }
    }

    public static void addPlayerInventoryAndHotbar(SlotSink sink, Inventory inventory,
            int x, int inventoryY, int hotbarY) {
        addPlayerInventory(sink, inventory, x, inventoryY);
        addHotbar(sink, inventory, x, hotbarY);
    }

    public static void addPlayerInventoryAndHotbar(SlotSink sink, Inventory inventory,
            int x, int inventoryY, int hotbarY, int lockedHotbarSlot) {
        addPlayerInventory(sink, inventory, x, inventoryY);
        addHotbar(sink, inventory, x, hotbarY, lockedHotbarSlot);
    }

    public static void addSlots(SlotSink sink, IItemHandler items, int from, int x, int y, int rows, int columns) {
        addSlots(sink, items, from, x, y, rows, columns, 18);
    }

    public static void addSlots(SlotSink sink, IItemHandler items, int from, int x, int y, int rows, int columns,
            int slotSize) {
        addSlotGrid(sink, items, from, x, y, rows, columns, slotSize, HbmInventoryMenuHelper::legacyMachineSlot);
    }

    public static void addOutputSlots(SlotSink sink, IItemHandler items, int from, int x, int y, int rows,
            int columns) {
        addOutputSlots(sink, items, from, x, y, rows, columns, 18);
    }

    public static void addOutputSlots(SlotSink sink, IItemHandler items, int from, int x, int y, int rows,
            int columns, int slotSize) {
        addSlotGrid(sink, items, from, x, y, rows, columns, slotSize, HbmInventoryMenuHelper::outputSlot);
    }

    public static void addCraftingOutputSlots(SlotSink sink, Player player, IItemHandler items, int from, int x, int y,
            int rows, int columns) {
        addCraftingOutputSlots(sink, player, items, from, x, y, rows, columns, 18);
    }

    public static void addCraftingOutputSlots(SlotSink sink, Player player, IItemHandler items, int from, int x, int y,
            int rows, int columns, int slotSize) {
        addSlotGrid(sink, items, from, x, y, rows, columns, slotSize,
                (handler, slot, slotX, slotY) -> craftingOutputSlot(player, handler, slot, slotX, slotY));
    }

    public static void addSmeltingOutputSlots(SlotSink sink, Player player, IItemHandler items, int from, int x, int y,
            int rows, int columns, OutputExperienceGetter experienceGetter) {
        addSmeltingOutputSlots(sink, player, items, from, x, y, rows, columns, 18, experienceGetter);
    }

    public static void addSmeltingOutputSlots(SlotSink sink, Player player, IItemHandler items, int from, int x, int y,
            int rows, int columns, int slotSize, OutputExperienceGetter experienceGetter) {
        addSlotGrid(sink, items, from, x, y, rows, columns, slotSize,
                (handler, slot, slotX, slotY) -> smeltingOutputSlot(player, handler, slot, slotX, slotY,
                        experienceGetter));
    }

    public static void addTakeOnlySlots(SlotSink sink, IItemHandler items, int from, int x, int y, int rows,
            int columns) {
        addTakeOnlySlots(sink, items, from, x, y, rows, columns, 18);
    }

    public static void addTakeOnlySlots(SlotSink sink, IItemHandler items, int from, int x, int y, int rows,
            int columns, int slotSize) {
        addSlotGrid(sink, items, from, x, y, rows, columns, slotSize, HbmInventoryMenuHelper::takeOnlySlot);
    }

    public static void addUpgradeSlots(SlotSink sink, IItemHandler items, int from, int x, int y, int rows,
            int columns) {
        addUpgradeSlots(sink, items, from, x, y, rows, columns, 18);
    }

    public static void addUpgradeSlots(SlotSink sink, IItemHandler items, int from, int x, int y, int rows,
            int columns, int slotSize) {
        addSlotGrid(sink, items, from, x, y, rows, columns, slotSize, HbmInventoryMenuHelper::upgradeSlot);
    }

    public static void addPatternSlots(SlotSink sink, IItemHandler items, int from, int x, int y, int rows,
            int columns) {
        addPatternSlots(sink, items, from, x, y, rows, columns, 18, false);
    }

    public static void addPatternSlots(SlotSink sink, IItemHandler items, int from, int x, int y, int rows,
            int columns, int slotSize, boolean allowStackSize) {
        addSlotGrid(sink, items, from, x, y, rows, columns, slotSize,
                (handler, slot, slotX, slotY) -> patternSlot(handler, slot, slotX, slotY, allowStackSize));
    }

    public static void addSlotGrid(SlotSink sink, IItemHandler items, int from, int x, int y, int rows, int columns,
            int slotSize, SlotFactory factory) {
        if (rows <= 0 || columns <= 0 || slotSize <= 0) {
            return;
        }
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {
                int slot = from + column + row * columns;
                sink.add(factory.create(items, slot, x + column * slotSize, y + row * slotSize));
            }
        }
    }

    public static boolean stillValidBlockEntity(Player player, BlockEntity blockEntity, double maxDistanceSqr) {
        return !blockEntity.isRemoved() && player.distanceToSqr(
                blockEntity.getBlockPos().getX() + 0.5D,
                blockEntity.getBlockPos().getY() + 0.5D,
                blockEntity.getBlockPos().getZ() + 0.5D) <= maxDistanceSqr;
    }

    /**
     * Resolves the 1.7.10 container contract for the migrated menu's backing tile.
     * Most machine and inventory bases used 128 squared blocks; the listed tiles
     * explicitly overrode that base contract with 64, while Radar NT was unbounded.
     */
    public static double legacyMenuUseDistanceSqr(BlockEntity blockEntity) {
        return switch (blockEntity.getClass().getSimpleName()) {
            case "BalefireBombBlockEntity", "BombMultiBlockEntity", "CustomMissileLauncherBlockEntity",
                    "CustomNukeBlockEntity", "ForceFieldBlockEntity", "KeyForgeBlockEntity",
                    "MissileAssemblyBlockEntity", "NuclearDeviceBlockEntity", "RtgBlockEntity",
                    "SatelliteDockBlockEntity", "SatelliteLinkerBlockEntity",
                    "ShredderBlockEntity", "SirenBlockEntity", "SteamTurbineBlockEntity",
                    // No old Container exists for these two port-only menus; retain their
                    // pre-existing close-range restriction rather than inventing a wider one.
                    "CableDiodeBlockEntity", "RadioReceiverBlockEntity" -> LEGACY_CLOSE_MENU_USE_DISTANCE_SQR;
            case "RadarBlockEntity" -> Double.MAX_VALUE;
            default -> LEGACY_MACHINE_USE_DISTANCE_SQR;
        };
    }

    public static boolean stillValidMultiblockMachine(Player player, BlockEntity blockEntity, double maxDistanceSqr) {
        if (blockEntity.isRemoved()) {
            return false;
        }
        BlockState state = blockEntity.getBlockState();
        if (!(state.getBlock() instanceof LegacyVisibleMultiblockMachineBlock machineBlock)) {
            return stillValidBlockEntity(player, blockEntity, maxDistanceSqr);
        }
        AABB bounds = machineBlock.definition().renderBoundingBox(state, blockEntity.getBlockPos());
        return distanceToSqr(bounds, player.position()) <= maxDistanceSqr;
    }

    private static double distanceToSqr(AABB bounds, Vec3 point) {
        double dx = axisDistance(point.x, bounds.minX, bounds.maxX);
        double dy = axisDistance(point.y, bounds.minY, bounds.maxY);
        double dz = axisDistance(point.z, bounds.minZ, bounds.maxZ);
        return dx * dx + dy * dy + dz * dz;
    }

    private static double axisDistance(double value, double min, double max) {
        if (value < min) {
            return min - value;
        }
        if (value > max) {
            return value - max;
        }
        return 0.0D;
    }

    private static boolean isLegacySlotMouseOver(Slot slot, int guiLeft, int guiTop, double mouseX, double mouseY) {
        int x = guiLeft + slot.x;
        int y = guiTop + slot.y;
        return x <= mouseX && x + 16 > mouseX && y < mouseY && y + 16 >= mouseY;
    }

    private static ItemStack copyPatternStack(ItemStack stack, boolean allowStackSize) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        return allowStackSize ? stack.copy() : HbmItemStackUtil.carefulCopyWithSize(stack, 1);
    }

    private static double smeltingExperience(Level level, ItemStack output) {
        if (output.isEmpty()) {
            return 0.0D;
        }
        // Legacy FurnaceRecipes looked up XP by output, even for a combination-oven result.
        // Read live recipes so datapack reloads never leave a second stale XP table.
        return level.getRecipeManager().getAllRecipesFor(net.minecraft.world.item.crafting.RecipeType.SMELTING)
                .stream().filter(recipe -> recipe.getResultItem(level.registryAccess()).is(output.getItem()))
                .findFirst().map(recipe -> (double) recipe.getExperience()).orElse(0.0D);
    }

    private static void awardOutputExperience(Player player, ServerLevel level, ItemStack stack, int removeCount,
            OutputExperienceGetter experienceGetter) {
        if (removeCount <= 0) {
            return;
        }
        double totalExperience = removeCount * Math.max(0.0D, Math.min(1.0D, experienceGetter.get(stack)));
        int award = Mth.floor(totalExperience);
        if (award < Mth.ceil(totalExperience) && player.getRandom().nextDouble() < totalExperience - award) {
            award++;
        }
        if (award > 0) {
            ExperienceOrb.award(level, player.position(), award);
        }
    }

    public static ItemStack moveMachineStack(java.util.List<Slot> slots, StackMover mover, int index, int machineSlotCount,
            int playerInventoryStart, int playerSlotEnd, int... machineInsertionRanges) {
        return HbmInventoryUtil.moveMachineStack(slots, mover::move, index, machineSlotCount,
                playerInventoryStart, playerSlotEnd, machineInsertionRanges);
    }

    public static void finishQuickMove(Slot slot, ItemStack stack) {
        HbmInventoryUtil.finishQuickMove(slot, stack);
    }

    public static boolean moveStackToAnyRange(java.util.List<Slot> slots, ItemStack stack, int... ranges) {
        return HbmInventoryUtil.moveStackToAnyRange(slots, stack, ranges);
    }

    public static boolean legacyMergeItemStack(java.util.List<Slot> slots, ItemStack stack, int start, int end,
            boolean reverse) {
        return HbmInventoryUtil.mergeLegacyItemStack(slots, stack, start, end, reverse);
    }

    public static boolean shouldBlockOpenItemContainerClick(int slotId, int button, ClickType clickType,
            Inventory inventory, int contentSlotCount) {
        int selectedHotbarSlot = inventory.selected;
        if (clickType == ClickType.SWAP && button == selectedHotbarSlot) {
            return true;
        }
        return slotId == openItemHotbarSlotIndex(contentSlotCount, selectedHotbarSlot);
    }

    public static int openItemHotbarSlotIndex(int contentSlotCount, int hotbarSlot) {
        return contentSlotCount + 27 + hotbarSlot;
    }

    public static boolean handleLegacyPatternModeClick(java.util.List<Slot> slots, int slotId, int button,
            ClickType clickType, int firstSlot, int slotCount, IntConsumer modeCycler, Runnable changeBroadcaster) {
        if (clickType != ClickType.PICKUP || button != 1 || slotId < firstSlot || slotId >= firstSlot + slotCount
                || slotId < 0 || slotId >= slots.size()) {
            return false;
        }
        Slot slot = slots.get(slotId);
        if (!slot.hasItem()) {
            return false;
        }
        modeCycler.accept(slotId - firstSlot);
        if (changeBroadcaster != null) {
            changeBroadcaster.run();
        }
        return true;
    }

    public static boolean handleLegacyPatternSlotClick(java.util.List<Slot> slots, int slotId, int button,
            ClickType clickType, ItemStack carried, int firstSlot, int slotCount, IntConsumer modeCycler,
            PatternSlotUpdater patternUpdater, Runnable changeBroadcaster) {
        if (slotId < firstSlot || slotId >= firstSlot + slotCount || slotId < 0 || slotId >= slots.size()) {
            return false;
        }
        Slot slot = slots.get(slotId);
        if (!isLegacyPatternSlot(slot)) {
            return false;
        }

        int relativeSlot = slotId - firstSlot;
        if (clickType == ClickType.PICKUP && button == 1 && slot.hasItem()) {
            if (modeCycler != null) {
                modeCycler.accept(relativeSlot);
            }
            if (changeBroadcaster != null) {
                changeBroadcaster.run();
            }
            return true;
        }

        slot.set(carried == null ? ItemStack.EMPTY : carried);
        if (patternUpdater != null) {
            patternUpdater.update(relativeSlot, slot.getItem());
        }
        if (changeBroadcaster != null) {
            changeBroadcaster.run();
        }
        return true;
    }

    public static boolean isLegacyPatternSlot(Slot slot) {
        return slot instanceof LegacyPatternSlot;
    }

    public static CompoundTag legacyPatternDropTag(int menuSlot, ItemStack stack) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("slot", menuSlot);

        CompoundTag item = new CompoundTag();
        if (!stack.isEmpty()) {
            stack.save(item);
        }
        tag.put("stack", item);
        return tag;
    }

    public static CompoundTag legacyPatternDropTag(java.util.List<Slot> slots, int menuSlot, ItemStack stack) {
        if (menuSlot < 0 || menuSlot >= slots.size() || stack.isEmpty()) {
            return null;
        }
        if (!isLegacyPatternSlot(slots.get(menuSlot))) {
            return null;
        }
        return legacyPatternDropTag(menuSlot, stack);
    }

    public static CompoundTag legacyPatternDropTag(java.util.List<Slot> slots, int guiLeft, int guiTop,
            double mouseX, double mouseY, ItemStack stack) {
        if (slots == null || stack.isEmpty()) {
            return null;
        }
        for (int menuSlot = 0; menuSlot < slots.size(); menuSlot++) {
            Slot slot = slots.get(menuSlot);
            if (slot != null && slot.isActive() && isLegacyPatternSlot(slot)
                    && isLegacySlotMouseOver(slot, guiLeft, guiTop, mouseX, mouseY)) {
                return legacyPatternDropTag(menuSlot, stack);
            }
        }
        return null;
    }

    public static boolean isBatteryLike(ItemStack stack) {
        return !stack.isEmpty() && (stack.getItem() instanceof HbmBatteryItem
                || stack.getCapability(ForgeCapabilities.ENERGY, null).isPresent());
    }

    public static boolean isLegacyBatteryItem(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof IBatteryItem;
    }

    public static CompoundTag saveLegacyItems(ItemStackHandler items) {
        return HbmItemStackUtil.saveLegacyItems(items);
    }

    public static CompoundTag saveLegacyItems(IItemHandler items) {
        return HbmItemStackUtil.saveLegacyItems(items);
    }

    public static CompoundTag saveLegacyItems(ItemStack[] items) {
        return HbmItemStackUtil.saveLegacyItems(items);
    }

    public static CompoundTag saveLegacyItems(Container items) {
        return HbmItemStackUtil.saveLegacyItems(items);
    }

    public static void saveLegacyItemsToTag(CompoundTag target, ItemStackHandler items) {
        HbmItemStackUtil.saveLegacyItemsToTag(target, items);
    }

    public static void saveLegacyItemsToTag(CompoundTag target, IItemHandler items) {
        HbmItemStackUtil.saveLegacyItemsToTag(target, items);
    }

    public static void saveLegacyItemsToTag(CompoundTag target, ItemStack[] items) {
        HbmItemStackUtil.saveLegacyItemsToTag(target, items);
    }

    public static void saveLegacyItemsToTag(CompoundTag target, Container items) {
        HbmItemStackUtil.saveLegacyItemsToTag(target, items);
    }

    public static void saveLegacyItemsToTag(CompoundTag target, String key, ItemStackHandler items) {
        HbmItemStackUtil.saveLegacyItemsToTag(target, key, items);
    }

    public static void saveLegacyItemsToTag(CompoundTag target, String key, IItemHandler items) {
        HbmItemStackUtil.saveLegacyItemsToTag(target, key, items);
    }

    public static void saveLegacyItemsToTag(CompoundTag target, String key, ItemStack[] items) {
        HbmItemStackUtil.saveLegacyItemsToTag(target, key, items);
    }

    public static void saveLegacyItemsToTag(CompoundTag target, String key, Container items) {
        HbmItemStackUtil.saveLegacyItemsToTag(target, key, items);
    }

    public static void saveLegacyItemsCompoundToTag(CompoundTag target, String key, ItemStackHandler items) {
        HbmItemStackUtil.saveLegacyItemsCompoundToTag(target, key, items);
    }

    public static void saveLegacyItemsCompoundToTag(CompoundTag target, String key, IItemHandler items) {
        HbmItemStackUtil.saveLegacyItemsCompoundToTag(target, key, items);
    }

    public static void saveLegacyItemsCompoundToTag(CompoundTag target, String key, ItemStack[] items) {
        HbmItemStackUtil.saveLegacyItemsCompoundToTag(target, key, items);
    }

    public static void saveLegacyItemsCompoundToTag(CompoundTag target, String key, Container items) {
        HbmItemStackUtil.saveLegacyItemsCompoundToTag(target, key, items);
    }

    public static CompoundTag saveLegacyItems(NonNullList<ItemStack> items) {
        return HbmItemStackUtil.saveLegacyItems(items);
    }

    public static void saveLegacyItemsToTag(CompoundTag target, NonNullList<ItemStack> items) {
        HbmItemStackUtil.saveLegacyItemsToTag(target, items);
    }

    public static void saveLegacyItemsToTag(CompoundTag target, String key, NonNullList<ItemStack> items) {
        HbmItemStackUtil.saveLegacyItemsToTag(target, key, items);
    }

    public static void saveLegacyItemsCompoundToTag(CompoundTag target, String key, NonNullList<ItemStack> items) {
        HbmItemStackUtil.saveLegacyItemsCompoundToTag(target, key, items);
    }

    public static ListTag saveSlottedItems(ItemStackHandler items, String slotKey) {
        return HbmItemStackUtil.saveSlottedItems(items, slotKey);
    }

    public static ListTag saveSlottedItems(IItemHandler items, String slotKey) {
        return HbmItemStackUtil.saveSlottedItems(items, slotKey);
    }

    public static ListTag saveSlottedItems(ItemStack[] items, String slotKey) {
        return HbmItemStackUtil.saveSlottedItems(items, slotKey);
    }

    public static ListTag saveSlottedItems(NonNullList<ItemStack> items, String slotKey) {
        return HbmItemStackUtil.saveSlottedItems(items, slotKey);
    }

    public static ListTag saveSlottedItems(Container items, String slotKey) {
        return HbmItemStackUtil.saveSlottedItems(items, slotKey);
    }

    public static void saveSlottedItemsToTag(CompoundTag target, String listKey, String slotKey,
            ItemStackHandler items) {
        HbmItemStackUtil.saveSlottedItemsToTag(target, listKey, slotKey, items);
    }

    public static void saveSlottedItemsToTag(CompoundTag target, String listKey, String slotKey,
            IItemHandler items) {
        HbmItemStackUtil.saveSlottedItemsToTag(target, listKey, slotKey, items);
    }

    public static void saveSlottedItemsToTag(CompoundTag target, String listKey, String slotKey, ItemStack[] items) {
        HbmItemStackUtil.saveSlottedItemsToTag(target, listKey, slotKey, items);
    }

    public static void saveSlottedItemsToTag(CompoundTag target, String listKey, String slotKey,
            NonNullList<ItemStack> items) {
        HbmItemStackUtil.saveSlottedItemsToTag(target, listKey, slotKey, items);
    }

    public static void saveSlottedItemsToTag(CompoundTag target, String listKey, String slotKey, Container items) {
        HbmItemStackUtil.saveSlottedItemsToTag(target, listKey, slotKey, items);
    }

    public static void loadLegacyItems(CompoundTag tag, ItemStackHandler items) {
        HbmItemStackUtil.loadLegacyItems(tag, items);
    }

    public static void loadLegacyItems(CompoundTag tag, ItemStack[] items) {
        HbmItemStackUtil.loadLegacyItems(tag, items);
    }

    public static void loadLegacyItems(CompoundTag tag, Container items) {
        HbmItemStackUtil.loadLegacyItems(tag, items);
    }

    public static void loadLegacyItems(CompoundTag tag, String key, ItemStackHandler items) {
        HbmItemStackUtil.loadLegacyItems(tag, key, items);
    }

    public static void loadLegacyItems(CompoundTag tag, String key, ItemStack[] items) {
        HbmItemStackUtil.loadLegacyItems(tag, key, items);
    }

    public static void loadLegacyItems(CompoundTag tag, String key, Container items) {
        HbmItemStackUtil.loadLegacyItems(tag, key, items);
    }

    public static void loadLegacyItemsCompound(CompoundTag tag, String key, ItemStackHandler items) {
        HbmItemStackUtil.loadLegacyItemsCompound(tag, key, items);
    }

    public static void loadLegacyItemsCompound(CompoundTag tag, String key, ItemStack[] items) {
        HbmItemStackUtil.loadLegacyItemsCompound(tag, key, items);
    }

    public static void loadLegacyItemsCompound(CompoundTag tag, String key, Container items) {
        HbmItemStackUtil.loadLegacyItemsCompound(tag, key, items);
    }

    public static void loadLegacyOrForgeItems(CompoundTag tag, ItemStackHandler items) {
        HbmItemStackUtil.loadLegacyOrForgeItems(tag, items);
    }

    public static void loadLegacyOrForgeItems(CompoundTag tag, ItemStack[] items) {
        HbmItemStackUtil.loadLegacyOrForgeItems(tag, items);
    }

    public static void loadLegacyOrForgeItems(CompoundTag tag, Container items) {
        HbmItemStackUtil.loadLegacyOrForgeItems(tag, items);
    }

    public static void loadLegacyOrForgeItemsCompound(CompoundTag tag, String key, ItemStackHandler items) {
        HbmItemStackUtil.loadLegacyOrForgeItemsCompound(tag, key, items);
    }

    public static void loadLegacyOrForgeItemsCompound(CompoundTag tag, String key, ItemStack[] items) {
        HbmItemStackUtil.loadLegacyOrForgeItemsCompound(tag, key, items);
    }

    public static void loadLegacyOrForgeItemsCompound(CompoundTag tag, String key, Container items) {
        HbmItemStackUtil.loadLegacyOrForgeItemsCompound(tag, key, items);
    }

    public static NonNullList<ItemStack> loadLegacyItems(CompoundTag tag, int slotCount) {
        return HbmItemStackUtil.loadLegacyItems(tag, slotCount);
    }

    public static NonNullList<ItemStack> loadLegacyOrForgeItems(CompoundTag tag, int slotCount) {
        return HbmItemStackUtil.loadLegacyOrForgeItems(tag, slotCount);
    }

    public static void loadLegacyItems(CompoundTag tag, NonNullList<ItemStack> items) {
        HbmItemStackUtil.loadLegacyItems(tag, items);
    }

    public static void loadLegacyItems(CompoundTag tag, String key, NonNullList<ItemStack> items) {
        HbmItemStackUtil.loadLegacyItems(tag, key, items);
    }

    public static void loadLegacyItemsCompound(CompoundTag tag, String key, NonNullList<ItemStack> items) {
        HbmItemStackUtil.loadLegacyItemsCompound(tag, key, items);
    }

    public static void loadLegacyOrForgeItems(CompoundTag tag, NonNullList<ItemStack> items) {
        HbmItemStackUtil.loadLegacyOrForgeItems(tag, items);
    }

    public static void loadLegacyOrForgeItemsCompound(CompoundTag tag, String key, NonNullList<ItemStack> items) {
        HbmItemStackUtil.loadLegacyOrForgeItemsCompound(tag, key, items);
    }

    public static void loadSlottedItems(CompoundTag tag, String listKey, String slotKey, ItemStackHandler items) {
        HbmItemStackUtil.loadSlottedItems(tag, listKey, slotKey, items);
    }

    public static void loadSlottedItems(CompoundTag tag, String listKey, String slotKey, ItemStack[] items) {
        HbmItemStackUtil.loadSlottedItems(tag, listKey, slotKey, items);
    }

    public static void loadSlottedItems(CompoundTag tag, String listKey, String slotKey,
            NonNullList<ItemStack> items) {
        HbmItemStackUtil.loadSlottedItems(tag, listKey, slotKey, items);
    }

    public static void loadSlottedItems(CompoundTag tag, String listKey, String slotKey, Container items) {
        HbmItemStackUtil.loadSlottedItems(tag, listKey, slotKey, items);
    }

    public static void loadSlottedItems(ListTag list, String slotKey, ItemStackHandler items) {
        HbmItemStackUtil.loadSlottedItems(list, slotKey, items);
    }

    public static void loadSlottedItems(ListTag list, String slotKey, ItemStack[] items) {
        HbmItemStackUtil.loadSlottedItems(list, slotKey, items);
    }

    public static void loadSlottedItems(ListTag list, String slotKey, NonNullList<ItemStack> items) {
        HbmItemStackUtil.loadSlottedItems(list, slotKey, items);
    }

    public static void loadSlottedItems(ListTag list, String slotKey, Container items) {
        HbmItemStackUtil.loadSlottedItems(list, slotKey, items);
    }

    public static java.util.List<ItemStack> clearToDrops(NonNullList<ItemStack> items) {
        return HbmItemStackUtil.clearToDrops(items);
    }

    public static java.util.List<ItemStack> clearToDrops(ItemStack[] items) {
        return HbmItemStackUtil.clearToDrops(items);
    }

    public static java.util.List<ItemStack> clearToDrops(Container items) {
        return HbmItemStackUtil.clearToDrops(items);
    }

    public static java.util.List<ItemStack> clearToDrops(ItemStackHandler items) {
        return HbmItemStackUtil.clearToDrops(items);
    }

    public static java.util.List<ItemStack> clearToDrops(IItemHandler items) {
        return HbmItemStackUtil.clearToDrops(items);
    }

    public static void spillItems(Level level, BlockPos pos, ItemStackHandler items, RandomSource random) {
        HbmItemStackUtil.spillItems(level, pos, items, random);
    }

    public static void spillItems(Level level, BlockPos pos, IItemHandler items, RandomSource random) {
        HbmItemStackUtil.spillItems(level, pos, items, random);
    }

    public static void spillItems(Level level, BlockPos pos, ItemStack[] items, RandomSource random) {
        HbmItemStackUtil.spillItems(level, pos, items, random);
    }

    public static void spillItems(Level level, BlockPos pos, NonNullList<ItemStack> items, RandomSource random) {
        HbmItemStackUtil.spillItems(level, pos, items, random);
    }

    public static void spillItems(Level level, BlockPos pos, Container items, RandomSource random) {
        HbmItemStackUtil.spillItems(level, pos, items, random);
    }

    public static void spillItems(Level level, BlockPos pos, ItemStackHandler items) {
        HbmItemStackUtil.spillItems(level, pos, items);
    }

    public static void spillItems(Level level, BlockPos pos, IItemHandler items) {
        HbmItemStackUtil.spillItems(level, pos, items);
    }

    public static void spillItems(Level level, BlockPos pos, ItemStack[] items) {
        HbmItemStackUtil.spillItems(level, pos, items);
    }

    public static void spillItems(Level level, BlockPos pos, NonNullList<ItemStack> items) {
        HbmItemStackUtil.spillItems(level, pos, items);
    }

    public static void spillItems(Level level, BlockPos pos, Container items) {
        HbmItemStackUtil.spillItems(level, pos, items);
    }

    public static void spillStack(Level level, BlockPos pos, ItemStack stack, RandomSource random) {
        HbmItemStackUtil.spillStack(level, pos, stack, random);
    }

    public static void spillStack(Level level, BlockPos pos, ItemStack stack) {
        HbmItemStackUtil.spillStack(level, pos, stack);
    }

    public static void dropStack(Level level, double x, double y, double z, ItemStack stack) {
        HbmItemStackUtil.dropStack(level, x, y, z, stack);
    }

    public static void dropStack(Level level, BlockPos pos, ItemStack stack) {
        HbmItemStackUtil.dropStack(level, pos, stack);
    }

    public static void dropStacks(Level level, double x, double y, double z, Iterable<ItemStack> stacks) {
        HbmItemStackUtil.dropStacks(level, x, y, z, stacks);
    }

    public static void dropStacks(Level level, BlockPos pos, Iterable<ItemStack> stacks) {
        HbmItemStackUtil.dropStacks(level, pos, stacks);
    }

    public static void dropStacks(Level level, double x, double y, double z, ItemStack[] stacks) {
        HbmItemStackUtil.dropStacks(level, x, y, z, stacks);
    }

    public static void dropStacks(Level level, BlockPos pos, ItemStack[] stacks) {
        HbmItemStackUtil.dropStacks(level, pos, stacks);
    }

    public static boolean giveOrDrop(Player player, ItemStack stack) {
        return HbmItemStackUtil.giveOrDrop(player, stack);
    }

    public static boolean giveOrDrop(Player player, ItemStack stack, boolean throwRandomly) {
        return HbmItemStackUtil.giveOrDrop(player, stack, throwRandomly);
    }

    public static boolean giveOrDrop(Player player, ItemStack stack, Level fallbackLevel, double x, double y,
            double z) {
        return HbmItemStackUtil.giveOrDrop(player, stack, fallbackLevel, x, y, z);
    }

    public static boolean giveOrDrop(Player player, ItemStack stack, Level fallbackLevel, BlockPos pos) {
        return HbmItemStackUtil.giveOrDrop(player, stack, fallbackLevel, pos);
    }

    public static boolean giveOrDropAll(Player player, Iterable<ItemStack> stacks) {
        return HbmItemStackUtil.giveOrDropAll(player, stacks);
    }

    public static boolean giveOrDropAll(Player player, Iterable<ItemStack> stacks, boolean throwRandomly) {
        return HbmItemStackUtil.giveOrDropAll(player, stacks, throwRandomly);
    }

    public static boolean giveOrDropAll(Player player, ItemStack[] stacks) {
        return HbmItemStackUtil.giveOrDropAll(player, stacks);
    }

    public static boolean giveOrDropAll(Player player, ItemStack[] stacks, boolean throwRandomly) {
        return HbmItemStackUtil.giveOrDropAll(player, stacks, throwRandomly);
    }

    public static boolean giveOrDropAll(Player player, Iterable<ItemStack> stacks, Level fallbackLevel, double x,
            double y, double z) {
        return HbmItemStackUtil.giveOrDropAll(player, stacks, fallbackLevel, x, y, z);
    }

    public static boolean giveOrDropAll(Player player, Iterable<ItemStack> stacks, Level fallbackLevel, BlockPos pos) {
        return HbmItemStackUtil.giveOrDropAll(player, stacks, fallbackLevel, pos);
    }

    public static boolean giveOrDropAll(Player player, ItemStack[] stacks, Level fallbackLevel, double x, double y,
            double z) {
        return HbmItemStackUtil.giveOrDropAll(player, stacks, fallbackLevel, x, y, z);
    }

    public static boolean giveOrDropAll(Player player, ItemStack[] stacks, Level fallbackLevel, BlockPos pos) {
        return HbmItemStackUtil.giveOrDropAll(player, stacks, fallbackLevel, pos);
    }

    @FunctionalInterface
    public interface SlotSink {
        void add(Slot slot);
    }

    @FunctionalInterface
    public interface SlotFactory {
        Slot create(IItemHandler items, int slot, int x, int y);
    }

    @FunctionalInterface
    public interface OutputExperienceGetter {
        double get(ItemStack stack);
    }

    @FunctionalInterface
    public interface StackMover {
        boolean move(ItemStack stack, int startIndex, int endIndex, boolean reverseDirection);
    }

    @FunctionalInterface
    public interface PatternSlotUpdater {
        void update(int slot, ItemStack stack);
    }

    private static class LegacyPatternSlot extends SlotItemHandler {
        private final boolean allowStackSize;
        private final boolean canHover;

        private LegacyPatternSlot(IItemHandler items, int slot, int x, int y, boolean allowStackSize,
                boolean canHover) {
            super(items, slot, x, y);
            this.allowStackSize = allowStackSize;
            this.canHover = canHover;
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public int getMaxStackSize(ItemStack stack) {
            return 1;
        }

        @Override
        public void set(ItemStack stack) {
            super.set(copyPatternStack(stack, allowStackSize));
        }

        @Override
        public boolean isActive() {
            return canHover;
        }
    }

    /** GUI Slot removal is independent of the inventory's automation extraction policy. */
    private static class MenuItemSlot extends SlotItemHandler {
        private final IItemHandler items;
        private final int itemSlot;

        private MenuItemSlot(IItemHandler items, int slot, int x, int y) {
            super(items, slot, x, y);
            this.items = items;
            this.itemSlot = slot;
        }

        @Override
        public boolean mayPickup(Player player) {
            return items instanceof IItemHandlerModifiable || super.mayPickup(player);
        }

        @Override
        public ItemStack remove(int amount) {
            if (!(items instanceof IItemHandlerModifiable modifiable)) {
                return super.remove(amount);
            }
            ItemStack current = getItem();
            if (amount <= 0 || current.isEmpty()) {
                return ItemStack.EMPTY;
            }
            int taken = Math.min(amount, current.getCount());
            ItemStack result = current.copyWithCount(taken);
            modifiable.setStackInSlot(itemSlot, current.copyWithCount(current.getCount() - taken));
            return result;
        }
    }

    private static class LegacyMachineSlot extends MenuItemSlot {
        private final IItemHandler items;
        private final int itemSlot;

        private LegacyMachineSlot(IItemHandler items, int slot, int x, int y) {
            super(items, slot, x, y);
            this.items = items;
            this.itemSlot = slot;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return items.isItemValid(itemSlot, stack);
        }

        @Override
        public int getMaxStackSize() {
            return Math.max(super.getMaxStackSize(), hasItem() ? getItem().getCount() : 1);
        }

        @Override
        public int getMaxStackSize(ItemStack stack) {
            return Math.max(super.getMaxStackSize(stack), hasItem() ? getItem().getCount() : 1);
        }
    }

    private static class PlainMachineSlot extends MenuItemSlot {
        private final IItemHandler items;
        private final int itemSlot;

        private PlainMachineSlot(IItemHandler items, int slot, int x, int y) {
            super(items, slot, x, y);
            this.items = items;
            this.itemSlot = slot;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return true;
        }

        @Override
        public int getMaxStackSize() {
            return Math.max(items.getSlotLimit(itemSlot), hasItem() ? getItem().getCount() : 1);
        }

        @Override
        public int getMaxStackSize(ItemStack stack) {
            return Math.min(getMaxStackSize(), stack.getMaxStackSize());
        }
    }

    private static class LegacyContainerSlot extends Slot {
        private final Container items;
        private final int itemSlot;

        private LegacyContainerSlot(Container items, int slot, int x, int y) {
            super(items, slot, x, y);
            this.items = items;
            this.itemSlot = slot;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return items.canPlaceItem(itemSlot, stack);
        }

        @Override
        public int getMaxStackSize() {
            return Math.max(super.getMaxStackSize(), hasItem() ? getItem().getCount() : 1);
        }

        @Override
        public int getMaxStackSize(ItemStack stack) {
            return Math.max(super.getMaxStackSize(stack), hasItem() ? getItem().getCount() : 1);
        }
    }
}
