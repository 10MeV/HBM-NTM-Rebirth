package com.hbm.ntm.util;

import com.hbm.ntm.fluid.ForgeFluidHandlerAdapter;
import com.hbm.ntm.fluid.ForgeRecipeFluidHandlerAdapter;
import com.hbm.ntm.fluid.HbmFluidTank;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.capability.IFluidHandler;

/** One Forge fluid view for a machine and any ports that share the same tanks. */
public final class MachineFluidCapability {
    private final BooleanSupplier loaded;
    private final Function<BooleanSupplier, IFluidHandler> factory;
    private LazyOptional<IFluidHandler> view = LazyOptional.empty();
    private int generation;

    public MachineFluidCapability(BooleanSupplier loaded, Function<BooleanSupplier, IFluidHandler> factory) {
        this.loaded = loaded;
        this.factory = factory;
        revive();
    }

    public static MachineFluidCapability recipe(List<HbmFluidTank> inputs, List<HbmFluidTank> outputs,
            Runnable changed, BooleanSupplier loaded) {
        return new MachineFluidCapability(loaded, available ->
                ForgeRecipeFluidHandlerAdapter.create(inputs, outputs, 0, changed, available));
    }

    public static MachineFluidCapability standard(List<HbmFluidTank> inputs, List<HbmFluidTank> outputs,
            Runnable changed, BooleanSupplier loaded) {
        return new MachineFluidCapability(loaded, available ->
                new ForgeFluidHandlerAdapter(inputs, outputs, 0, !inputs.isEmpty(), !outputs.isEmpty(), changed) {
                    @Override protected boolean canFillNow() { return super.canFillNow() && available.getAsBoolean(); }
                    @Override protected boolean canDrainNow() { return super.canDrainNow() && available.getAsBoolean(); }
                });
    }

    public LazyOptional<IFluidHandler> view() {
        return view;
    }

    public void invalidate() {
        if (!view.isPresent()) return;
        // Invalidate already resolved handlers before any Forge listener runs.
        generation++;
        LazyOptional<IFluidHandler> retired = view;
        view = LazyOptional.empty();
        retired.invalidate();
    }

    public void revive() {
        if (view.isPresent()) return;
        int current = generation;
        view = LazyOptional.of(() -> factory.apply(() -> generation == current && loaded.getAsBoolean()));
    }
}
