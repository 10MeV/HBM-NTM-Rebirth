package com.hbm.ntm.util;

import com.hbm.ntm.HbmNtm;
import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;

/** Persistent, output-only 24-slot store for the automatic saw. */
@Mod.EventBusSubscriber(modid = HbmNtm.MOD_ID)
public final class HarvestOutputInventory {
    public static final int SLOT_COUNT = 24;
    private static final ThreadLocal<Capture> ACTIVE_CAPTURE = new ThreadLocal<>();
    private final BlockEntity owner;
    private final UnaryOperator<ItemStack> prepareDrop;
    private int handlerGeneration;
    private final List<ItemStack> pending = new ArrayList<>();
    private final ItemStackHandler items = new ItemStackHandler(SLOT_COUNT) {
        @Override
        protected void onContentsChanged(int slot) {
            owner.setChanged();
        }
    };

    public HarvestOutputInventory(BlockEntity owner) {
        this(owner, UnaryOperator.identity());
    }

    public HarvestOutputInventory(BlockEntity owner, UnaryOperator<ItemStack> prepareDrop) {
        this.owner = owner;
        this.prepareDrop = prepareDrop;
    }

    public ItemStackHandler items() {
        return items;
    }

    /** A retained capability must never become authority over an unloaded/replaced host. */
    public IItemHandler bottomHandler() {
        int generation = handlerGeneration;
        return new IItemHandler() {
            private boolean live() {
                Level level = owner.getLevel();
                return generation == handlerGeneration && !owner.isRemoved() && level != null && level.hasChunkAt(owner.getBlockPos())
                        && level.getBlockEntity(owner.getBlockPos()) == owner;
            }

            private boolean valid(int slot) {
                return slot >= 0 && slot < SLOT_COUNT;
            }

            @Override public int getSlots() { return SLOT_COUNT; }
            @Override public @NotNull ItemStack getStackInSlot(int slot) {
                return live() && valid(slot) ? items.getStackInSlot(slot).copy() : ItemStack.EMPTY;
            }
            @Override public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
                return stack;
            }
            @Override public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
                if (!live() || !valid(slot)) return ItemStack.EMPTY;
                ItemStack result = items.extractItem(slot, amount, simulate);
                if (!simulate && !result.isEmpty()) flushPending();
                return result;
            }
            @Override public int getSlotLimit(int slot) { return valid(slot) ? items.getSlotLimit(slot) : 0; }
            @Override public boolean isItemValid(int slot, @NotNull ItemStack stack) { return false; }
        };
    }

    public void retireHandlers() {
        handlerGeneration++;
    }

    public boolean hasPending() {
        return !pending.isEmpty();
    }

    public boolean isFull() {
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            ItemStack stack = items.getStackInSlot(slot);
            if (stack.isEmpty() || stack.getCount() < Math.min(stack.getMaxStackSize(), items.getSlotLimit(slot))) {
                return false;
            }
        }
        return true;
    }

    /** Native deaths and neighbor removals cannot be rolled back; retain their overflow and pause harvesting. */
    public void addDrops(List<ItemStack> drops) {
        for (ItemStack stack : drops) {
            storeDrop(prepareDrop.apply(stack.copy()));
        }
        owner.setChanged();
    }

    /** Store items whose machine-specific harvest processing has already completed. */
    public void storeDrops(List<ItemStack> drops) {
        for (ItemStack stack : drops) {
            storeDrop(stack.copy());
        }
        owner.setChanged();
    }

    private void storeDrop(ItemStack stack) {
        ItemStack remainder = ItemHandlerHelper.insertItemStacked(items, stack, false);
        while (!remainder.isEmpty()) {
            pending.add(remainder.split(Math.min(remainder.getMaxStackSize(), 64)));
        }
    }

    public void flushPending() {
        if (pending.isEmpty() || isFull()) return;
        List<ItemStack> leftovers = new ArrayList<>();
        for (ItemStack stack : pending) {
            ItemStack remainder = ItemHandlerHelper.insertItemStacked(items, stack, false);
            if (!remainder.isEmpty()) leftovers.add(remainder);
        }
        pending.clear();
        pending.addAll(leftovers);
        owner.setChanged();
    }

    public void save(CompoundTag tag) {
        HbmInventoryMenuHelper.saveLegacyItemsCompoundToTag(tag, "Inventory", items);
        ListTag list = new ListTag();
        for (ItemStack stack : pending) list.add(stack.save(new CompoundTag()));
        tag.put("HarvestPending", list);
    }

    public void load(CompoundTag tag) {
        HbmInventoryMenuHelper.loadLegacyOrForgeItemsCompound(tag, "Inventory", items);
        pending.clear();
        ListTag list = tag.getList("HarvestPending", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            ItemStack stack = ItemStack.of(list.getCompound(i));
            if (!stack.isEmpty()) pending.add(stack);
        }
    }

    public List<ItemStack> getDrops() {
        List<ItemStack> drops = new ArrayList<>(HbmInventoryMenuHelper.clearToDrops(items));
        drops.addAll(pending);
        pending.clear();
        owner.setChanged();
        return drops;
    }

    public Capture capture(Level level) {
        return new Capture(this, level);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void captureHarvestDrop(EntityJoinLevelEvent event) {
        Capture capture = ACTIVE_CAPTURE.get();
        if (capture != null && capture.level == event.getLevel() && !event.getLevel().isClientSide
                && event.getEntity() instanceof ItemEntity item) {
            capture.inventory.addDrops(List.of(item.getItem()));
            event.setCanceled(true);
        }
    }

    public static final class Capture implements AutoCloseable {
        private final HarvestOutputInventory inventory;
        private final Level level;
        private final Capture previous;

        private Capture(HarvestOutputInventory inventory, Level level) {
            this.inventory = inventory;
            this.level = level;
            previous = ACTIVE_CAPTURE.get();
            ACTIVE_CAPTURE.set(this);
        }

        @Override public void close() {
            if (previous == null) ACTIVE_CAPTURE.remove();
            else ACTIVE_CAPTURE.set(previous);
        }
    }
}
