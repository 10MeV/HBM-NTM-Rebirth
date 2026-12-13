package com.hbm.ntm.blockentity;

import com.hbm.ntm.fluid.HbmFluidStack;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import java.util.List;
import org.jetbrains.annotations.Nullable;

/** A new recipe changes the inlet permissions, never the contents of a nonempty tank. */
final class SemiconductorFluidInputs {
    private static final HbmFluidStack PURE = new HbmFluidStack(HbmFluids.ULTRAPURE_WATER, 1);
    private static final HbmFluidStack XENON = new HbmFluidStack(HbmFluids.XENON, 1);
    private final List<HbmFluidTank> tanks;
    private final List<HbmFluidTank> first, second;
    private final HbmFluidStack[] defaults, required;
    private int productSlots;
    private boolean blocked;

    SemiconductorFluidInputs(List<HbmFluidTank> tanks) {
        this.tanks = tanks;
        first = tanks.size() == 1 ? tanks : List.of(tanks.get(0));
        second = tanks.size() == 2 ? List.of(tanks.get(1)) : List.of();
        defaults = new HbmFluidStack[tanks.size()];
        for (int i = 0; i < tanks.size(); i++) defaults[i] = new HbmFluidStack(tanks.get(i).getTankType(), 1);
        required = defaults.clone();
    }

    /** Continuous supplies precede the ordered batch inputs in the GUI and in the physical tanks. */
    void select(@Nullable GenericMachineRecipe recipe) {
        productSlots = 0;
        // No mask means the fixed production feeds, even in a pack containing only a custom recipe.
        System.arraycopy(defaults, 0, required, 0, defaults.length);
        if (recipe == null) return;
        int firstBatch = 0;
        if (recipe.getXenonPerTick() > 0 || recipe.getUltrapureWaterPerTick() > 0) {
            required[0] = recipe.getXenonPerTick() > 0 ? XENON : PURE;
            firstBatch = 1;
        }
        var inputs = recipe.getFluidInputs();
        var outputs = recipe.getFluidOutputs();
        for (int i = firstBatch; i < tanks.size(); i++) {
            int index = i - firstBatch;
            if (index < inputs.size() && !inputs.get(index).isEmpty()) {
                required[i] = inputs.get(index);
            } else if (index < outputs.size() && !outputs.get(index).isEmpty()) {
                required[i] = outputs.get(index);
                productSlots |= 1 << i;
            }
        }
    }

    int productSlots() { return productSlots; }

    void restore(boolean paid, boolean continuous, int products) {
        productSlots = paid ? products : 0;
        for (int i = 0; i < tanks.size(); i++) {
            var tank = tanks.get(i);
            // The paid cycle must keep its original feeds across data pack replacement.
            required[i] = paid && !(continuous && i == 0) && tank.getTankType() != HbmFluids.NONE
                    ? tank.getFluidStack() : defaults[i];
        }
    }

    boolean apply() {
        boolean changed = false;
        blocked = false;
        for (int i = 0; i < tanks.size(); i++) {
            if (matches(i)) continue;
            var tank = tanks.get(i);
            if (tank.getFill() > 0) {
                blocked = true;
                continue;
            }
            tank.conform(required[i]);
            changed = true;
        }
        return changed;
    }

    boolean retryEmpty() { return blocked && apply(); }

    private boolean matches(int i) {
        var tank = tanks.get(i);
        return tank.getTankType() == required[i].type() && tank.getPressure() == required[i].pressure();
    }

    List<HbmFluidTank> fillable() {
        boolean left = (productSlots & 1) == 0 && matches(0);
        if (tanks.size() == 1) return left ? tanks : List.of();
        if ((productSlots & 2) == 0 && matches(1)) return left ? tanks : second;
        return left ? first : List.of();
    }
}
