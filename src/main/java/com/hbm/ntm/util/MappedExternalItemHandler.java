package com.hbm.ntm.util;

import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import org.jetbrains.annotations.NotNull;

/** External slot mapping preserving the machine-specific extraction predicate. */
public final class MappedExternalItemHandler implements IItemHandler {
    private final int[] slots;
    private final IItemHandler items;
    private final java.util.function.IntPredicate canExtract;
    private final java.util.function.BooleanSupplier available;

    public MappedExternalItemHandler(IItemHandler items, int[] slots, java.util.function.IntPredicate canExtract) {
        this(items, slots, canExtract, () -> true);
    }

    public MappedExternalItemHandler(IItemHandler items, int[] slots, java.util.function.IntPredicate canExtract,
            java.util.function.BooleanSupplier available) {
        this.slots = slots;
        this.items = items;
        this.canExtract = canExtract;
        this.available = available;
    }

    @Override
    public int getSlots() {
        return slots.length;
    }

    @Override
    public @NotNull ItemStack getStackInSlot(int slot) {
        int mapped = map(slot);
        return mapped < 0 ? ItemStack.EMPTY : items.getStackInSlot(mapped);
    }

    @Override
    public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
        int mapped = map(slot);
        return mapped < 0 || !available.getAsBoolean() ? stack : items.insertItem(mapped, stack, simulate);
    }

    @Override
    public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
        int mapped = map(slot);
        return mapped < 0 || !available.getAsBoolean() || !canExtract.test(mapped) ? ItemStack.EMPTY : items.extractItem(mapped, amount, simulate);
    }

    @Override
    public int getSlotLimit(int slot) {
        int mapped = map(slot);
        return mapped < 0 ? 0 : items.getSlotLimit(mapped);
    }

    @Override
    public boolean isItemValid(int slot, @NotNull ItemStack stack) {
        int mapped = map(slot);
        return mapped >= 0 && available.getAsBoolean() && items.isItemValid(mapped, stack);
    }

    private int map(int slot) {
        return slot >= 0 && slot < slots.length ? slots[slot] : -1;
    }
}
