package com.hbm.ntm.util;

import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import org.jetbrains.annotations.NotNull;

/** Retiring external facade; machine-specific slot mapping and filtering remain in the delegate. */
public final class MachineItemCapability {
    private MachineItemCapability() { }

    public static LazyOptional<IItemHandler> create(Supplier<? extends IItemHandler> factory) {
        return MachineCapabilityLease.create(live -> new View(factory.get(), live));
    }

    private record View(IItemHandler delegate, BooleanSupplier live) implements IItemHandler {
        @Override public int getSlots() { return delegate.getSlots(); }

        @Override public @NotNull ItemStack getStackInSlot(int slot) {
            return live.getAsBoolean() ? delegate.getStackInSlot(slot) : ItemStack.EMPTY;
        }

        @Override public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return live.getAsBoolean() ? delegate.insertItem(slot, stack, simulate) : stack;
        }

        @Override public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            return live.getAsBoolean() ? delegate.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }

        @Override public int getSlotLimit(int slot) {
            return live.getAsBoolean() ? delegate.getSlotLimit(slot) : 0;
        }

        @Override public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return live.getAsBoolean() && delegate.isItemValid(slot, stack);
        }
    }
}
