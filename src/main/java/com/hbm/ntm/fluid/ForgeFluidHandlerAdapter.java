package com.hbm.ntm.fluid;

import java.util.ArrayList;
import java.util.List;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;

public class ForgeFluidHandlerAdapter implements IFluidHandler {
    private final List<HbmFluidTank> tanks;
    private final List<HbmFluidTank> inputTanks;
    private final List<HbmFluidTank> outputTanks;
    private final int inputPressure;
    private final boolean canFill;
    private final boolean canDrain;
    private final Runnable onChanged;

    public ForgeFluidHandlerAdapter(List<HbmFluidTank> tanks) {
        this(tanks, 0, true, true);
    }

    public ForgeFluidHandlerAdapter(List<HbmFluidTank> tanks, int inputPressure) {
        this(tanks, inputPressure, true, true);
    }

    public ForgeFluidHandlerAdapter(List<HbmFluidTank> tanks, int inputPressure, boolean canFill, boolean canDrain) {
        this(tanks, inputPressure, canFill, canDrain, () -> {
        });
    }

    public ForgeFluidHandlerAdapter(List<HbmFluidTank> tanks, int inputPressure, boolean canFill, boolean canDrain, Runnable onChanged) {
        this(tanks, tanks, inputPressure, canFill, canDrain, onChanged);
    }

    public ForgeFluidHandlerAdapter(List<HbmFluidTank> inputTanks, List<HbmFluidTank> outputTanks, int inputPressure,
            boolean canFill, boolean canDrain, Runnable onChanged) {
        this.inputTanks = List.copyOf(inputTanks == null ? List.of() : inputTanks);
        this.outputTanks = List.copyOf(outputTanks == null ? List.of() : outputTanks);
        this.tanks = mergeVisibleTanks(this.inputTanks, this.outputTanks);
        this.inputPressure = HbmFluidTank.clampPressure(inputPressure);
        this.canFill = canFill;
        this.canDrain = canDrain;
        this.onChanged = onChanged == null ? () -> {
        } : onChanged;
    }

    @Override
    public int getTanks() {
        return tanks.size();
    }

    public List<HbmFluidTank> getVisibleTanks() {
        return tanks;
    }

    public List<HbmFluidTank> getInputTanks() {
        return inputTanks;
    }

    public List<HbmFluidTank> getOutputTanks() {
        return outputTanks;
    }

    /** Default adapters keep fixed permissions; dynamic hosts may recheck their current state. */
    protected boolean canFillNow() {
        return canFill;
    }

    protected boolean canDrainNow() {
        return canDrain && !ForgeFluidReceiver.pendingOutputs().overlaps(outputTanks);
    }

    /** Encoded hosts may restrict individual input tanks without replacing the transfer path. */
    protected boolean canFillTank(HbmFluidTank tank, FluidType type, int pressure) {
        return tank.canAccept(type, pressure);
    }

    public AdapterSnapshot createSnapshot() {
        return new AdapterSnapshot(
                HbmFluidGuiHelper.snapshotTanks(tanks),
                HbmFluidGuiHelper.snapshotTanks(inputTanks),
                HbmFluidGuiHelper.snapshotTanks(outputTanks),
                inputPressure,
                canFillNow(),
                canDrainNow());
    }

    public static AdapterSnapshot emptySnapshot() {
        HbmFluidGuiHelper.TankSetSnapshot emptyTanks = HbmFluidGuiHelper.snapshotTanks(List.of());
        return new AdapterSnapshot(emptyTanks, emptyTanks, emptyTanks, 0, false, false);
    }

    public int previewFill(FluidStack resource) {
        return fill(resource, FluidAction.SIMULATE);
    }

    public ForgeFillReport previewFillReport(FluidStack resource) {
        return fillReport(resource, FluidAction.SIMULATE);
    }

    public ForgeFillReport fillReport(FluidStack resource, FluidAction action) {
        boolean canFill = canFillNow();
        boolean simulate = action == null || action.simulate();
        boolean stackPresent = resource != null && !resource.isEmpty();
        FluidType type = stackPresent ? HbmFluidForgeMappings.fromForge(resource) : HbmFluids.NONE;
        boolean importMapped = type != HbmFluids.NONE;
        int requested = stackPresent ? resource.getAmount() : 0;
        if (!canFill || !stackPresent || !importMapped || requested <= 0) {
            return new ForgeFillReport(simulate, canFill, stackPresent, importMapped, type, requested, 0, List.of());
        }

        List<TankFillDetail> details = new ArrayList<>();
        int filled = fillTanks(type, requested, simulate, details);
        return new ForgeFillReport(simulate, canFill, true, true, type, requested, filled, details);
    }

    private int fillTanks(FluidType type, int requested, boolean simulate, List<TankFillDetail> details) {
        int remaining = requested;
        int filled = 0;
        for (HbmFluidTank tank : inputTanks) {
            if (remaining <= 0) {
                break;
            }
            int before = tank.getFill();
            FluidType typeBefore = tank.getTankType();
            boolean eligible = HbmForgeFluidInterop.canFillFromForge(tank, inputPressure)
                    && canFillTank(tank, type, inputPressure);
            int accepted = eligible ? tank.fill(type, remaining, inputPressure, simulate) : 0;
            filled += accepted;
            remaining -= accepted;
            if (details != null) {
                details.add(TankFillDetail.of(tanks.indexOf(tank), tank, eligible, accepted,
                        typeBefore, tank.getTankType(), before, tank.getFill()));
            }
        }
        if (!simulate && filled > 0) {
            onChanged.run();
        }
        return filled;
    }

    public FluidStack previewDrain(FluidStack resource) {
        return drain(resource, FluidAction.SIMULATE);
    }

    public ForgeDrainReport previewDrainReport(FluidStack resource) {
        return drainReport(resource, FluidAction.SIMULATE);
    }

    public FluidStack previewDrain(int maxDrain) {
        return drain(maxDrain, FluidAction.SIMULATE);
    }

    public ForgeDrainReport previewDrainReport(int maxDrain) {
        return drainReport(maxDrain, FluidAction.SIMULATE);
    }

    @Override
    public FluidStack getFluidInTank(int tank) {
        if (!isValidTank(tank)) {
            return FluidStack.EMPTY;
        }
        HbmFluidTank hbmTank = tanks.get(tank);
        if (!HbmForgeFluidInterop.canExposeToForge(hbmTank)) {
            return FluidStack.EMPTY;
        }
        return HbmFluidForgeMappings.toForge(hbmTank.getTankType(), hbmTank.getFill());
    }

    @Override
    public int getTankCapacity(int tank) {
        return isValidTank(tank) ? tanks.get(tank).getMaxFill() : 0;
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        if (!canFillNow() || !isValidTank(tank) || stack == null || stack.isEmpty()) {
            return false;
        }
        HbmFluidTank hbmTank = tanks.get(tank);
        if (!HbmForgeFluidInterop.canFillFromForge(hbmTank, inputPressure)) {
            return false;
        }
        if (!inputTanks.contains(hbmTank)) {
            return false;
        }
        FluidType type = HbmFluidForgeMappings.fromForge(stack);
        return type != HbmFluids.NONE && canFillTank(hbmTank, type, inputPressure);
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        if (!canFillNow()) {
            return 0;
        }
        FluidType type = HbmFluidForgeMappings.fromForge(resource);
        return type == HbmFluids.NONE ? 0
                : fillTanks(type, resource.getAmount(), action == null || action.simulate(), null);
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
        int drained = drainMatching(type, resource.getAmount(), action == null || action.simulate(), null);
        return drained == 0 ? FluidStack.EMPTY : new FluidStack(resource.getFluid(), drained);
    }

    public ForgeDrainReport drainReport(FluidStack resource, FluidAction action) {
        boolean canDrain = canDrainNow();
        boolean simulate = action == null || action.simulate();
        boolean stackPresent = resource != null && !resource.isEmpty();
        FluidType type = stackPresent ? HbmFluidForgeMappings.fromForgeExport(resource) : HbmFluids.NONE;
        boolean exportMapped = type != HbmFluids.NONE;
        int requested = stackPresent ? resource.getAmount() : 0;
        if (!canDrain || !stackPresent || !exportMapped || requested <= 0) {
            return new ForgeDrainReport(simulate, canDrain, stackPresent, exportMapped, type, requested,
                    0, FluidStack.EMPTY, List.of());
        }
        List<TankDrainDetail> details = new ArrayList<>();
        int drained = drainMatching(type, requested, simulate, details);
        FluidStack drainedStack = drained <= 0 ? FluidStack.EMPTY : new FluidStack(resource.getFluid(), drained);
        return new ForgeDrainReport(simulate, canDrain, true, true, type, requested,
                drained, drainedStack, details);
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        if (maxDrain <= 0 || !canDrainNow()) {
            return FluidStack.EMPTY;
        }
        FluidType type = firstOutput();
        if (type == HbmFluids.NONE) {
            return FluidStack.EMPTY;
        }
        int drained = drainMatching(type, maxDrain, action == null || action.simulate(), null);
        return HbmFluidForgeMappings.toForge(type, drained);
    }

    private FluidType firstOutput() {
        for (HbmFluidTank tank : outputTanks) {
            if (HbmForgeFluidInterop.canExposeToForge(tank)) {
                return tank.getTankType();
            }
        }
        return HbmFluids.NONE;
    }

    public ForgeDrainReport drainReport(int maxDrain, FluidAction action) {
        boolean canDrain = canDrainNow();
        boolean simulate = action == null || action.simulate();
        FluidType type = HbmFluids.NONE;
        boolean stackPresent = maxDrain > 0;
        if (!canDrain || maxDrain <= 0) {
            return new ForgeDrainReport(simulate, canDrain, stackPresent, false, type, Math.max(0, maxDrain),
                    0, FluidStack.EMPTY, List.of());
        }
        type = firstOutput();
        if (type == HbmFluids.NONE) {
            return new ForgeDrainReport(simulate, canDrain, true, false, type, maxDrain,
                    0, FluidStack.EMPTY, List.of());
        }
        List<TankDrainDetail> details = new ArrayList<>();
        int drained = drainMatching(type, maxDrain, simulate, details);
        FluidStack drainedStack = drained <= 0 ? FluidStack.EMPTY : HbmFluidForgeMappings.toForge(type, drained);
        return new ForgeDrainReport(simulate, canDrain, true, true, type, maxDrain,
                drained, drainedStack, details);
    }

    private int drainMatching(FluidType type, int amount, boolean simulate, List<TankDrainDetail> details) {
        int remaining = amount;
        int drained = 0;
        for (HbmFluidTank tank : outputTanks) {
            if (remaining <= 0) {
                break;
            }
            int before = tank.getFill();
            FluidType typeBefore = tank.getTankType();
            boolean eligible = tank.getTankType() == type && HbmForgeFluidInterop.canExposeToForge(tank);
            int taken = eligible ? tank.drain(remaining, simulate) : 0;
            drained += taken;
            remaining -= taken;
            if (details != null) {
                details.add(TankDrainDetail.of(tanks.indexOf(tank), tank, eligible, taken,
                        typeBefore, tank.getTankType(), before, tank.getFill()));
            }
        }
        if (!simulate && drained > 0) {
            onChanged.run();
        }
        return drained;
    }

    private boolean isValidTank(int tank) {
        return tank >= 0 && tank < tanks.size();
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

    public record AdapterSnapshot(
            HbmFluidGuiHelper.TankSetSnapshot visibleTanks,
            HbmFluidGuiHelper.TankSetSnapshot inputTanks,
            HbmFluidGuiHelper.TankSetSnapshot outputTanks,
            int inputPressure,
            boolean canFill,
            boolean canDrain) {
    }

    public record ForgeFillReport(
            boolean simulated,
            boolean adapterCanFill,
            boolean stackPresent,
            boolean importMapped,
            FluidType hbmType,
            int requestedMb,
            int acceptedMb,
            List<TankFillDetail> details) {
        public ForgeFillReport {
            hbmType = hbmType == null ? HbmFluids.NONE : hbmType;
            requestedMb = Math.max(0, requestedMb);
            acceptedMb = Math.max(0, acceptedMb);
            details = details == null ? List.of() : List.copyOf(details);
        }

        public boolean moved() {
            return acceptedMb > 0;
        }
    }

    public record ForgeDrainReport(
            boolean simulated,
            boolean adapterCanDrain,
            boolean requestPresent,
            boolean exportMapped,
            FluidType hbmType,
            int requestedMb,
            int drainedMb,
            FluidStack drainedStack,
            List<TankDrainDetail> details) {
        public ForgeDrainReport {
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

    public record TankFillDetail(
            int visibleTankIndex,
            FluidType typeBefore,
            FluidType typeAfter,
            int pressure,
            int fillBefore,
            int fillAfter,
            int capacity,
            boolean eligible,
            int acceptedMb) {
        private static TankFillDetail of(int visibleTankIndex, HbmFluidTank tank, boolean eligible, int acceptedMb,
                FluidType typeBefore, FluidType typeAfter, int fillBefore, int fillAfter) {
            return new TankFillDetail(
                    visibleTankIndex,
                    typeBefore == null ? HbmFluids.NONE : typeBefore,
                    typeAfter == null ? HbmFluids.NONE : typeAfter,
                    tank == null ? 0 : tank.getPressure(),
                    fillBefore,
                    fillAfter,
                    tank == null ? 0 : tank.getMaxFill(),
                    eligible,
                    Math.max(0, acceptedMb));
        }
    }

    public record TankDrainDetail(
            int visibleTankIndex,
            FluidType typeBefore,
            FluidType typeAfter,
            int pressure,
            int fillBefore,
            int fillAfter,
            int capacity,
            boolean eligible,
            int drainedMb) {
        private static TankDrainDetail of(int visibleTankIndex, HbmFluidTank tank, boolean eligible, int drainedMb,
                FluidType typeBefore, FluidType typeAfter, int fillBefore, int fillAfter) {
            return new TankDrainDetail(
                    visibleTankIndex,
                    typeBefore == null ? HbmFluids.NONE : typeBefore,
                    typeAfter == null ? HbmFluids.NONE : typeAfter,
                    tank == null ? 0 : tank.getPressure(),
                    fillBefore,
                    fillAfter,
                    tank == null ? 0 : tank.getMaxFill(),
                    eligible,
                    Math.max(0, drainedMb));
        }
    }
}
