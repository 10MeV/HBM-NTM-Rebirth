package com.hbm.ntm.uninos.networkproviders.pneumatic;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Iterator;
import java.util.LinkedHashSet;

public class PneumaticSlotMonitor {
    public final int index;
    public final PneumaticSlotMonitorProvider parent;
    final LinkedHashSet<PneumaticStackCache.CacheSlot> viewedBy = new LinkedHashSet<>();

    @Nullable private Item item;
    private long stackSize;
    private int damage;
    @Nullable private CompoundTag tag;
    private boolean availabilityChanged = true;

    public PneumaticSlotMonitor(int index, PneumaticSlotMonitorProvider parent) {
        this.index = index;
        this.parent = parent;
    }

    public long getStackSize() {
        return stackSize;
    }

    public @Nullable Item getItem() {
        return item;
    }

    public int getDamage() {
        return damage;
    }

    public @Nullable CompoundTag getTag() {
        return tag == null ? null : tag.copy();
    }

    public @Nullable ItemStack toZeroStack() {
        if (item == null) {
            return null;
        }
        ItemStack stack = new ItemStack(item, 0);
        stack.setDamageValue(damage);
        stack.setTag(tag == null ? null : tag.copy());
        return stack;
    }

    public ItemStack toDisplayStack() {
        if (item == null) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = new ItemStack(item, 1);
        stack.setDamageValue(damage);
        // Legacy metadata did not create NBT. Restore the exact source tag,
        // including null, after modern setDamageValue may have created one.
        stack.setTag(tag == null ? null : tag.copy());
        return stack;
    }

    public void availabilityHasChanged() {
        availabilityChanged = true;
    }

    /**
     * Releases every cache view that currently aggregates this storage slot.
     * Storage endpoints call this when their backing block entity leaves a loaded level.
     */
    public void detachFromCaches() {
        clearViewedBy();
    }

    public void checkUpdate() {
        PneumaticNetwork pneumaticNetwork = parent.getRelevantNetwork();
        if (availabilityChanged) {
            if (pneumaticNetwork != null) {
                for (PneumaticStackCache cache : pneumaticNetwork.getAccessors()) {
                    if (!cache.hasExpired() && parent.isAvailableToCache(cache)) {
                        cache.addToCache(this);
                    }
                }
            }

            Iterator<PneumaticStackCache.CacheSlot> iterator = viewedBy.iterator();
            while (iterator.hasNext()) {
                PneumaticStackCache.CacheSlot slot = iterator.next();
                PneumaticStackCache cache = slot.getStackCache();
                if (cache.hasExpired() || !parent.isAvailableToCache(cache)) {
                    slot.removeMonitor(this);
                    iterator.remove();
                }
            }

            availabilityChanged = false;
        }

        // The 1.7.10 ISlotMonitorProvider contract used null for an empty
        // inventory slot.  Native 1.20 handlers use ItemStack.EMPTY, but the
        // legacy-name provider bridge must retain that null boundary.
        ItemStack stack = parent.getSlotAt(index);
        if (stack == null) {
            stack = ItemStack.EMPTY;
        }
        long amount = parent.getAmountAt(index);
        if (hasTypeChanged(stack)) {
            clearViewedBy();
            if (stack.isEmpty()) {
                item = null;
                stackSize = 0L;
                damage = 0;
                tag = null;
            } else {
                item = stack.getItem();
                stackSize = amount;
                damage = stack.getDamageValue();
                tag = stack.hasTag() ? stack.getTag().copy() : null;
            }

            if (pneumaticNetwork != null) {
                for (PneumaticStackCache cache : pneumaticNetwork.getAccessors()) {
                    if (!cache.hasExpired() && parent.isAvailableToCache(cache)) {
                        cache.addToCache(this);
                    }
                }
            }
            return;
        }

        if (stackSize != amount) {
            long delta = amount - stackSize;
            for (PneumaticStackCache.CacheSlot slot : viewedBy) {
                slot.changeAmount(delta);
            }
            stackSize = amount;
        }
    }

    private boolean hasTypeChanged(ItemStack stack) {
        if (stack.isEmpty() || item == null) {
            return stack.isEmpty() != (item == null);
        }
        if (item != stack.getItem() || damage != stack.getDamageValue()) {
            return true;
        }
        if (tag == null && stack.hasTag()) {
            return true;
        }
        if (tag != null && !stack.hasTag()) {
            return true;
        }
        return tag != null && !tag.equals(stack.getTag());
    }

    private void clearViewedBy() {
        Iterator<PneumaticStackCache.CacheSlot> iterator = viewedBy.iterator();
        while (iterator.hasNext()) {
            PneumaticStackCache.CacheSlot slot = iterator.next();
            slot.removeMonitor(this);
            iterator.remove();
        }
    }
}
