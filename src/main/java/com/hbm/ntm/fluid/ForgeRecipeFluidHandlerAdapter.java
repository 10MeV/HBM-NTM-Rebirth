package com.hbm.ntm.fluid;

import java.util.ArrayList;
import java.util.List;
import net.minecraftforge.fluids.FluidStack;

public class ForgeRecipeFluidHandlerAdapter extends ForgeFluidHandlerAdapter {
    private final List<HbmFluidTank> recipeVisibleTanks;
    private final List<HbmFluidTank> recipeInputTanks;
    private final List<HbmFluidTank> recipeOutputTanks;
    private final Runnable onChanged;
    private final java.util.function.BooleanSupplier available;

    public ForgeRecipeFluidHandlerAdapter(List<HbmFluidTank> inputTanks, List<HbmFluidTank> outputTanks,
            int inputPressure, Runnable onChanged) {
        this(inputTanks, outputTanks, inputPressure, onChanged, () -> true);
    }

    public ForgeRecipeFluidHandlerAdapter(List<HbmFluidTank> inputTanks, List<HbmFluidTank> outputTanks,
            int inputPressure, Runnable onChanged, java.util.function.BooleanSupplier available) {
        super(safeTanks(inputTanks), safeTanks(outputTanks), inputPressure, true, true, onChanged);
        this.available = available;
        this.recipeInputTanks = safeTanks(inputTanks);
        this.recipeOutputTanks = safeTanks(outputTanks);
        this.recipeVisibleTanks = mergeVisibleTanks(this.recipeInputTanks, this.recipeOutputTanks);
        this.onChanged = onChanged == null ? () -> {
        } : onChanged;
    }

    public static ForgeRecipeFluidHandlerAdapter create(List<HbmFluidTank> inputTanks,
            List<HbmFluidTank> outputTanks, int inputPressure, Runnable onChanged) {
        return new ForgeRecipeFluidHandlerAdapter(inputTanks, outputTanks, inputPressure, onChanged);
    }

    public static ForgeRecipeFluidHandlerAdapter create(List<HbmFluidTank> inputTanks,
            List<HbmFluidTank> outputTanks, int inputPressure, Runnable onChanged,
            java.util.function.BooleanSupplier available) {
        return new ForgeRecipeFluidHandlerAdapter(inputTanks, outputTanks, inputPressure, onChanged, available);
    }

    @Override
    protected boolean canFillNow() { return available.getAsBoolean() && super.canFillNow(); }

    @Override
    protected boolean canDrainNow() { return available.getAsBoolean() && super.canDrainNow(); }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        if (!canFillNow() || tank < 0 || tank >= recipeInputTanks.size() || stack == null || stack.isEmpty()) {
            return false;
        }
        HbmFluidTank hbmTank = recipeInputTanks.get(tank);
        if (hbmTank == null) {
            return false;
        }
        FluidType type = HbmFluidForgeMappings.fromForge(stack);
        return hbmTank.getTankType() != HbmFluids.NONE && hbmTank.canAccept(type, hbmTank.getPressure());
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        if (tank < 0 || tank >= recipeVisibleTanks.size()) {
            return FluidStack.EMPTY;
        }
        HbmFluidTank hbmTank = recipeVisibleTanks.get(tank);
        return HbmFluidForgeMappings.toForge(hbmTank.getTankType(), hbmTank.getFill());
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        if (!canDrainNow()) {
            return FluidStack.EMPTY;
        }
        FluidType type = HbmFluidForgeMappings.fromForgeExport(resource);
        if (type == HbmFluids.NONE) {
            return FluidStack.EMPTY;
        }
        int drained = drainOutputs(type, resource.getAmount(), action == null || action.simulate(), null);
        return drained == 0 ? FluidStack.EMPTY : new FluidStack(resource.getFluid(), drained);
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        if (!canDrainNow() || maxDrain <= 0) {
            return FluidStack.EMPTY;
        }
        FluidType type = firstRecipeOutput();
        if (type == HbmFluids.NONE) {
            return FluidStack.EMPTY;
        }
        return HbmFluidForgeMappings.toForge(type,
                drainOutputs(type, maxDrain, action == null || action.simulate(), null));
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        FluidType type = HbmFluidForgeMappings.fromForge(resource);
        return type == HbmFluids.NONE || !canFillNow() ? 0
                : fillInputs(type, resource.getAmount(), action == null || action.simulate(), null);
    }

    public RecipeForgeFillReport previewRecipeFillReport(FluidStack resource) {
        return fillRecipeReport(resource, FluidAction.SIMULATE);
    }

    public RecipeForgeFillReport fillRecipeReport(FluidStack resource, FluidAction action) {
        boolean simulate = action == null || action.simulate();
        if (resource == null || resource.isEmpty()) {
            return new RecipeForgeFillReport(simulate, false, false, HbmFluids.NONE, 0, 0, List.of());
        }
        FluidType type = HbmFluidForgeMappings.fromForge(resource);
        if (type == HbmFluids.NONE || !canFillNow()) {
            return new RecipeForgeFillReport(simulate, true, type != HbmFluids.NONE, type,
                    resource.getAmount(), 0, List.of());
        }
        List<RecipeTankTransferDetail> details = new ArrayList<>();
        int filled = fillInputs(type, resource.getAmount(), simulate, details);
        return new RecipeForgeFillReport(simulate, true, true, type, resource.getAmount(), filled, details);
    }

    private int fillInputs(FluidType type, int amount, boolean simulate, List<RecipeTankTransferDetail> details) {
        int remaining = amount;
        int filled = 0;
        for (HbmFluidTank tank : recipeInputTanks) {
            if (remaining <= 0) {
                break;
            }
            boolean eligible = tank.getTankType() != HbmFluids.NONE;
            int accepted = 0;
            if (details == null) {
                if (eligible) {
                    accepted = tank.fill(type, remaining, tank.getPressure(), simulate);
                }
            } else {
                HbmFluidTank.TankMutationReport mutation = eligible
                        ? tank.fillReport(type, remaining, tank.getPressure(), simulate)
                        : skipped("fill", tank, remaining, simulate);
                accepted = mutation.movedMb();
                details.add(new RecipeTankTransferDetail(
                        recipeVisibleTanks.indexOf(tank), recipeInputTanks.indexOf(tank), -1, eligible, mutation));
            }
            if (accepted <= 0) {
                continue;
            }
            filled += accepted;
            remaining -= accepted;
        }
        if (!simulate && filled > 0) {
            onChanged.run();
        }
        return filled;
    }

    public RecipeForgeDrainReport previewRecipeDrainReport(FluidStack resource) {
        return drainRecipeReport(resource, FluidAction.SIMULATE);
    }

    public RecipeForgeDrainReport previewRecipeDrainReport(int maxDrain) {
        return drainRecipeReport(maxDrain, FluidAction.SIMULATE);
    }

    public RecipeForgeDrainReport drainRecipeReport(FluidStack resource, FluidAction action) {
        boolean simulate = action == null || action.simulate();
        boolean requestPresent = resource != null && !resource.isEmpty();
        FluidType type = requestPresent ? HbmFluidForgeMappings.fromForgeExport(resource) : HbmFluids.NONE;
        boolean exportMapped = type != HbmFluids.NONE;
        int requested = requestPresent ? resource.getAmount() : 0;
        if (!canDrainNow() || !requestPresent || !exportMapped || requested <= 0) {
            return new RecipeForgeDrainReport(simulate, requestPresent, exportMapped, type, requested,
                    0, FluidStack.EMPTY, List.of());
        }
        List<RecipeTankTransferDetail> details = new ArrayList<>();
        int moved = drainOutputs(type, requested, simulate, details);
        FluidStack drained = moved <= 0 ? FluidStack.EMPTY : new FluidStack(resource.getFluid(), moved);
        return new RecipeForgeDrainReport(simulate, true, true, type, requested, moved, drained,
                details);
    }

    public RecipeForgeDrainReport drainRecipeReport(int maxDrain, FluidAction action) {
        boolean simulate = action == null || action.simulate();
        if (!canDrainNow() || maxDrain <= 0) {
            return new RecipeForgeDrainReport(simulate, maxDrain > 0, false, HbmFluids.NONE,
                    Math.max(0, maxDrain), 0, FluidStack.EMPTY, List.of());
        }
        FluidType type = firstRecipeOutput();
        if (type == HbmFluids.NONE) {
            return new RecipeForgeDrainReport(simulate, true, false, type, maxDrain,
                    0, FluidStack.EMPTY, List.of());
        }
        List<RecipeTankTransferDetail> details = new ArrayList<>();
        int moved = drainOutputs(type, maxDrain, simulate, details);
        FluidStack drained = moved <= 0 ? FluidStack.EMPTY : HbmFluidForgeMappings.toForge(type, moved);
        return new RecipeForgeDrainReport(simulate, true, true, type, maxDrain, moved, drained,
                details);
    }

    private FluidType firstRecipeOutput() {
        for (HbmFluidTank tank : recipeOutputTanks) {
            if (tank.getFill() > 0 && HbmFluidForgeMappings.canExport(tank.getTankType())) {
                return tank.getTankType();
            }
        }
        return HbmFluids.NONE;
    }

    private int drainOutputs(FluidType type, int amount, boolean simulate, List<RecipeTankTransferDetail> details) {
        int remaining = amount;
        int drained = 0;
        for (HbmFluidTank tank : recipeOutputTanks) {
            if (remaining <= 0) {
                break;
            }
            boolean eligible = tank.getTankType() == type && tank.getFill() > 0
                    && HbmFluidForgeMappings.canExport(type);
            int taken = 0;
            if (details == null) {
                if (eligible) {
                    taken = tank.drain(remaining, simulate);
                }
            } else {
                HbmFluidTank.TankMutationReport mutation = eligible
                        ? tank.drainReport(remaining, simulate)
                        : skipped("drain", tank, remaining, simulate);
                taken = mutation.movedMb();
                details.add(new RecipeTankTransferDetail(
                        recipeVisibleTanks.indexOf(tank), -1, recipeOutputTanks.indexOf(tank), eligible, mutation));
            }
            if (taken <= 0) {
                continue;
            }
            drained += taken;
            remaining -= taken;
        }
        if (!simulate && drained > 0) {
            onChanged.run();
        }
        return drained;
    }

    private static HbmFluidTank.TankState state(HbmFluidTank tank) {
        return tank == null ? new HbmFluidTank.TankState(HbmFluids.NONE, 0, 0, 0) : tank.snapshot();
    }

    private static List<HbmFluidTank> safeTanks(List<HbmFluidTank> tanks) {
        if (tanks == null || tanks.isEmpty()) {
            return List.of();
        }
        List<HbmFluidTank> result = new ArrayList<>();
        for (HbmFluidTank tank : tanks) {
            if (tank != null) {
                result.add(tank);
            }
        }
        return List.copyOf(result);
    }

    public record RecipeForgeFillReport(
            boolean simulated,
            boolean requestPresent,
            boolean importMapped,
            FluidType hbmType,
            int requestedMb,
            int acceptedMb,
            List<RecipeTankTransferDetail> details) {
        public RecipeForgeFillReport {
            hbmType = hbmType == null ? HbmFluids.NONE : hbmType;
            requestedMb = Math.max(0, requestedMb);
            acceptedMb = Math.max(0, acceptedMb);
            details = details == null ? List.of() : List.copyOf(details);
        }

        public boolean moved() {
            return acceptedMb > 0;
        }
    }

    public record RecipeForgeDrainReport(
            boolean simulated,
            boolean requestPresent,
            boolean exportMapped,
            FluidType hbmType,
            int requestedMb,
            int drainedMb,
            FluidStack drainedStack,
            List<RecipeTankTransferDetail> details) {
        public RecipeForgeDrainReport {
            hbmType = hbmType == null ? HbmFluids.NONE : hbmType;
            requestedMb = Math.max(0, requestedMb);
            drainedMb = Math.max(0, drainedMb);
            drainedStack = drainedStack == null ? FluidStack.EMPTY : drainedStack.copy();
            details = details == null ? List.of() : List.copyOf(details);
        }

        public boolean moved() {
            return drainedMb > 0;
        }
    }

    public record RecipeTankTransferDetail(
            int visibleTankIndex,
            int inputTankIndex,
            int outputTankIndex,
            boolean eligible,
            HbmFluidTank.TankMutationReport mutation) {
        public RecipeTankTransferDetail {
            inputTankIndex = inputTankIndex < 0 ? -1 : inputTankIndex;
            outputTankIndex = outputTankIndex < 0 ? -1 : outputTankIndex;
            mutation = mutation == null
                    ? new HbmFluidTank.TankMutationReport(
                            "unknown", true, state(null), state(null), 0, 0, 0, 0, false)
                    : mutation;
        }

        public int movedMb() {
            return mutation.movedMb();
        }
    }

    private static HbmFluidTank.TankMutationReport skipped(String operation, HbmFluidTank tank, int amount,
            boolean simulate) {
        var before = state(tank);
        return new HbmFluidTank.TankMutationReport(operation, simulate, before, before, amount, 0, 0, amount, false);
    }

    private static List<HbmFluidTank> mergeVisibleTanks(List<HbmFluidTank> inputTanks, List<HbmFluidTank> outputTanks) {
        List<HbmFluidTank> visible = new ArrayList<>();
        for (HbmFluidTank tank : inputTanks) {
            if (tank != null && !visible.contains(tank)) {
                visible.add(tank);
            }
        }
        for (HbmFluidTank tank : outputTanks) {
            if (tank != null && !visible.contains(tank)) {
                visible.add(tank);
            }
        }
        return List.copyOf(visible);
    }
}
