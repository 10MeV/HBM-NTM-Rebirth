package com.hbm.ntm.blockentity;

import com.hbm.ntm.cleanroom.CleanroomEnvironment;
import com.hbm.ntm.cleanroom.CleanroomYield;
import com.hbm.ntm.fluid.HbmFluidRecipeIO;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.recipe.GenericMachineRecipe.Machine;
import com.hbm.ntm.recipe.GenericMachineRecipeRuntime;
import com.hbm.ntm.recipe.GenericMachineRecipeRuntime.ProcessingFactors;
import com.hbm.ntm.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Paid precision-assembly work. Ordinary recipes keep the legacy completion-time debit. */
final class PrecassCleanroomCycle {
    private final LegacyGenericSelectorMachineBlockEntity host;
    private final List<HbmFluidTank> inputs;
    private final List<HbmFluidTank> outputs;
    private final SemiconductorOutputs slots;
    private final List<ItemStack> pending = new ArrayList<>();
    @Nullable private SemiconductorBatch batch;
    private boolean checkOutputs = true;
    // Speed upgrades change the work per tick in exact thirds, including when swapped mid-batch.
    private int thirds;

    PrecassCleanroomCycle(LegacyGenericSelectorMachineBlockEntity host,
            List<HbmFluidTank> inputs, List<HbmFluidTank> outputs) {
        this.host = host;
        this.inputs = inputs;
        this.outputs = outputs;
        var indices = host.kind().outputSlots();
        this.slots = new SemiconductorOutputs(host.getItems(), indices[0], indices.length);
    }

    boolean busy() { return batch != null || !pending.isEmpty(); }
    void outputsChanged() { checkOutputs = true; }
    double progress() {
        return batch == null ? 0 : (batch.ticks * 3L + thirds) / (batch.duration * 3.0);
    }

    /** Runs only for a designated clean recipe or an already paid batch. */
    boolean tick(ServerLevel level, @Nullable GenericMachineRecipe recipe, ProcessingFactors factors) {
        if (!pending.isEmpty()) {
            if (checkOutputs || Math.floorMod(level.getGameTime() + host.getBlockPos().hashCode(), 20) == 0) {
                slots.deliver(pending);
                checkOutputs = false;
            }
            return false;
        }
        if (batch == null && recipe == null) return false;
        long power = GenericMachineRecipeRuntime.requiredPower(
                batch == null ? recipe.getPower() : batch.power, factors.powerMultiplier());
        if (batch == null) {
            if (power < 0 || host.getPower() < power || !start(level, recipe)) return false;
        } else {
            var sample = batch.sample(host);
            if (sample.waiting()) return false;
            if (!sample.verified() || CleanroomYield.losesSingleItem(batch.products,
                    Math.min(batch.quality.minimumFraction(), sample.fraction()))
                    || host.getPower() < power
                    || !HbmFluidRecipeIO.canProduceOutputs(batch.fluids, outputs)
                    || checkOutputs && !slots.canFit(batch.products)) {
                settle(0);
                return false;
            }
            batch.recordProgress(sample);
        }
        checkOutputs = false;
        host.setPower(host.getPower() - power);
        thirds += (int) Math.round(3 * factors.speedMultiplier());
        if (batch.duration - batch.ticks <= thirds / 3) {
            if (!HbmFluidRecipeIO.produceOutputs(batch.fluids, outputs, false))
                throw new IllegalStateException("Validated precision assembly fluid output changed: " + batch.recipe);
            settle(batch.quality.minimumFraction());
        } else {
            batch.ticks += thirds / 3;
            thirds %= 3;
        }
        return true;
    }

    private boolean start(ServerLevel level, GenericMachineRecipe recipe) {
        var items = host.getItems();
        var indices = host.kind().inputSlots();
        if (recipe.getDuration() < 1 || !GenericMachineRecipeRuntime.hasInputs(recipe, items, indices, inputs)
                || !HbmFluidRecipeIO.canProduceOutputs(recipe.getFluidOutputs(), outputs)) return false;
        var sample = CleanroomEnvironment.cycleSample(host, null);
        if (!sample.verified() || sample.fraction() != 1) return false;
        if (!recipe.getItemOutputEntries().isEmpty() && !slots.canStart(recipe.getItemOutputEntries())) return false;
        var next = new SemiconductorBatch(recipe.getId(), recipe.getDuration(), recipe.getPower(), List.of(),
                GenericMachineRecipeRuntime.collapseItemOutputs(recipe, level.random), recipe.getFluidOutputs(), 0);
        next.beginQuality(sample);
        GenericMachineRecipeRuntime.consumeInputs(recipe, items, indices, inputs);
        batch = next;
        thirds = 0;
        return true;
    }

    private void settle(double fraction) {
        pending.addAll(CleanroomYield.graded(batch.products, fraction, ModItems.SCRAP.get()));
        batch = null;
        thirds = 0;
        slots.deliver(pending);
        checkOutputs = false;
        host.setChanged();
    }

    void addDrops(List<ItemStack> drops) {
        if (batch != null) {
            drops.addAll(CleanroomYield.graded(batch.products, 0, ModItems.SCRAP.get()));
            batch = null;
            thirds = 0;
        }
        drops.addAll(pending);
        pending.clear();
    }

    void save(CompoundTag tag) {
        if (batch != null) {
            var paid = batch.save(Machine.PRECASS);
            paid.putInt("Thirds", thirds);
            tag.put("PrecassBatch", paid);
        }
        if (!pending.isEmpty()) tag.put("PrecassPending", SemiconductorBatch.stacks(pending));
    }

    void load(CompoundTag tag) {
        pending.clear();
        pending.addAll(SemiconductorBatch.readStacks(tag, "PrecassPending"));
        batch = null;
        thirds = 0;
        checkOutputs = true;
        if (!pending.isEmpty() || !tag.contains("PrecassBatch")) return;
        var paid = tag.getCompound("PrecassBatch");
        var restored = SemiconductorBatch.load(paid, Machine.PRECASS);
        int remainder = paid.getInt("Thirds");
        if (restored != null && restored.quality.active() && restored.reserved.isEmpty()
                && restored.supplyPerTick == 0 && remainder >= 0 && remainder < 3) {
            batch = restored;
            thirds = remainder;
        }
    }
}
