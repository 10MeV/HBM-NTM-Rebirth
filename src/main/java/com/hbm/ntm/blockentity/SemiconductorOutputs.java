package com.hbm.ntm.blockentity;

import com.hbm.ntm.recipe.HbmItemOutput;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemStackHandler;

/** The one or nine physical output slots. Simulations never change inventory or roll random results. */
final class SemiconductorOutputs {
    private final ItemStackHandler items;
    private final int first;
    private final int count;

    SemiconductorOutputs(ItemStackHandler items, int first, int count) {
        this.items = items;
        this.first = first;
        this.count = count;
    }

    boolean canStart(List<HbmItemOutput> outputs) {
        if (outputs.isEmpty() || outputs.size() > count) return false;
        ItemStack[] slots = snapshot();
        int reservedEmpty = 0;
        for (var output : outputs) {
            if (!output.oneOf() || output.entries().size() == 1) {
                ItemStack stack = output.representativeStack();
                if (!place(stack, slots)) return false;
            } else {
                // Allow every choice independent space. Avoid enumerating the cross product of choices.
                int required = 0;
                for (var entry : output.entries()) {
                    ItemStack stack = entry.stack();
                    int max = Math.min(items.getSlotLimit(first), stack.getMaxStackSize());
                    required = Math.max(required, 1 + (stack.getCount() - 1) / max);
                }
                if (required > count - reservedEmpty) return false;
                reservedEmpty += required;
            }
        }
        for (ItemStack slot : slots) if (slot.isEmpty()) reservedEmpty--;
        return reservedEmpty <= 0;
    }

    boolean canFit(List<ItemStack> products) {
        ItemStack[] slots = snapshot();
        for (ItemStack stack : products) if (!place(stack.copy(), slots)) return false;
        return true;
    }

    /** Mutates only the delivered counts. The residual list belongs to the one settled batch. */
    void deliver(List<ItemStack> results) {
        for (ItemStack result : results) place(result, null);
        results.removeIf(ItemStack::isEmpty);
    }

    private ItemStack[] snapshot() {
        ItemStack[] slots = new ItemStack[count];
        for (int i = 0; i < count; i++) slots[i] = items.getStackInSlot(first + i);
        return slots;
    }

    private boolean place(ItemStack remaining, ItemStack[] simulation) {
        for (int pass = 0; pass < 2 && !remaining.isEmpty(); pass++) {
            for (int i = 0; i < count && !remaining.isEmpty(); i++) {
                int slot = first + i;
                ItemStack present = simulation == null ? items.getStackInSlot(slot) : simulation[i];
                if (present.isEmpty() != (pass == 1)
                        || !present.isEmpty() && !ItemStack.isSameItemSameTags(present, remaining)) continue;
                int limit = Math.min(items.getSlotLimit(slot), remaining.getMaxStackSize());
                int moved = Math.min(remaining.getCount(), limit - present.getCount());
                if (moved <= 0) continue;
                ItemStack merged = remaining.copyWithCount(present.getCount() + moved);
                if (simulation == null) items.setStackInSlot(slot, merged);
                else simulation[i] = merged;
                remaining.shrink(moved);
            }
        }
        return remaining.isEmpty();
    }
}
