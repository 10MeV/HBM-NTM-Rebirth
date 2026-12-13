package com.hbm.ntm.blockentity;

import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidTank;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/** Compares the same visible storage fields as the update tag without serializing the inventory to poll it. */
final class SemiconductorSync {
    private final FluidType[] types;
    private final int[] amounts, limits, pressures;
    private final ItemStack[] stacks;
    private long power;
    private long capacity;
    private boolean muffled, tilted, initialized;

    SemiconductorSync(int tanks, int slots) {
        types = new FluidType[tanks];
        amounts = new int[tanks];
        limits = new int[tanks];
        pressures = new int[tanks];
        stacks = new ItemStack[slots];
    }

    void invalidate() { initialized = false; }

    boolean due(HbmEnergyBlockEntity host, List<HbmFluidTank> tanks, @Nullable ItemStackHandler items,
            boolean urgent, boolean advancing) {
        if (!urgent && Math.floorMod(host.getLevel().getGameTime() + host.getBlockPos().hashCode(), 4) != 0) return false;
        // Advancing playheads always change. Pause, finish and restart all bypass this throttle.
        if (advancing) {
            initialized = false;
            return true;
        }
        boolean changed = !initialized || urgent || power != host.getPower() || capacity != host.getMaxPower()
                || muffled != host.isMuffled() || tilted != host.isTilted();
        initialized = true;
        power = host.getPower();
        capacity = host.getMaxPower();
        muffled = host.isMuffled();
        tilted = host.isTilted();
        for (int i = 0; i < types.length; i++) {
            HbmFluidTank tank = tanks.get(i);
            changed |= types[i] != tank.getTankType() || amounts[i] != tank.getFill()
                    || limits[i] != tank.getMaxFill() || pressures[i] != tank.getPressure();
            types[i] = tank.getTankType();
            amounts[i] = tank.getFill();
            limits[i] = tank.getMaxFill();
            pressures[i] = tank.getPressure();
        }
        // Vanilla can mutate a stack in place, e.g. a battery or a shift-click merge.
        if (items != null) for (int slot = 0; slot < stacks.length; slot++) {
            var current = items.getStackInSlot(slot);
            if (stacks[slot] == null || !ItemStack.matches(stacks[slot], current)) {
                changed = true;
                stacks[slot] = current.copy();
            }
        }
        return changed;
    }
}
