package com.hbm.ntm.blockentity;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.cleanroom.CleanroomEnvironment;
import com.hbm.ntm.cleanroom.CleanroomRecipeRules;
import com.hbm.ntm.cleanroom.CleanroomYield;
import com.hbm.ntm.fluid.HbmFluidRecipeIO;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.recipe.GenericMachineRecipe.Machine;
import com.hbm.ntm.recipe.GenericMachineRecipeRuntime;
import com.hbm.ntm.recipe.GenericMachineRecipeSelector;
import com.hbm.ntm.recipe.HbmIngredient;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import com.hbm.ntm.util.HbmRegistryUtil;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/** Single server-authoritative transaction shared by the grower, saw, dicer and lithography machine. */
final class SemiconductorCycle {
    enum Step { IDLE, START, RUN, WAIT, FINISH, INTERRUPT }

    private final HbmEnergyBlockEntity host;
    private final Machine machine;
    private final ItemStackHandler items;
    private final List<HbmFluidTank> tanks;
    private final List<HbmFluidTank> withSupply;
    private final SemiconductorFluidInputs feeds;
    private final SemiconductorOutputs output;
    private final int firstInput;
    private final boolean grower;
    private final boolean euv;
    private final int[] inputSlots;

    @Nullable private SemiconductorBatch batch;
    private List<ItemStack> pending = new ArrayList<>();
    @Nullable private GenericMachineRecipe candidate;
    private long nextSearch;
    private boolean checkOutputs = true;
    private long lastTick = Long.MIN_VALUE;

    SemiconductorCycle(HbmEnergyBlockEntity host, Machine machine, ItemStackHandler items,
            List<HbmFluidTank> tanks, SemiconductorFluidInputs feeds) {
        this.host = host;
        this.machine = machine;
        this.items = items;
        this.tanks = tanks;
        this.feeds = feeds;
        grower = machine == Machine.SILICON_CRYSTAL_GROWER;
        euv = machine == Machine.EUV_LITHOGRAPHY;
        // The continuous feed is physically first. Numbered EUV batch inputs and outputs start on the right.
        withSupply = euv ? List.of(tanks.get(1), tanks.get(0)) : tanks;
        firstInput = euv ? EuvLithographyBlockEntity.WAFER_INPUT_SLOT : 0;
        inputSlots = new int[machine.inputItemLimit()];
        output = new SemiconductorOutputs(items, grower ? 4 : 1, machine.outputItemLimit());
    }

    void inventoryChanged(int slot) {
        if (grower ? slot == 4 : euv ? slot == 1 : slot >= 1 && slot <= 9) checkOutputs = true;
        if (!euv && slot < (grower ? 4 : 1)) nextSearch = 0;
    }

    private void selectionChanged() {
        candidate = null;
        nextSearch = 0;
    }

    void refreshInputs(@Nullable String selection) {
        selectionChanged();
        if (batch == null) {
            if (euv && host.getLevel() instanceof ServerLevel level)
                candidate = GenericMachineRecipeRuntime.findByInternalName(level, machine, selection);
            feeds.select(candidate);
        }
        if (feeds.apply()) host.setChanged();
    }

    int duration() { return batch == null ? 0 : batch.duration; }
    int ticks() { return batch == null ? 0 : batch.ticks; }
    boolean hasFaultLamp() { return euv; }

    // The four dedicated machines also report the room before a recipe is selected.
    boolean needsCleanroomIndicator() {
        if (batch != null) return batch.quality.active();
        var recipe = euv ? ((EuvLithographyBlockEntity) host).selectedRecipe() : candidate;
        return recipe == null || CleanroomRecipeRules.required(recipe, host.getBlockState());
    }
    int reservedMask() { return batch == null ? 0 : batch.reservedMask; }

    Step tick(ServerLevel level, @Nullable String selection) {
        if (lastTick == level.getGameTime()) return Step.IDLE;
        lastTick = level.getGameTime();
        if (feeds.retryEmpty()) host.setChanged();
        if (!pending.isEmpty()) {
            if (checkOutputs || Math.floorMod(level.getGameTime() + host.getBlockPos().hashCode(), 20) == 0) {
                deliver();
                checkOutputs = false;
            }
            if (!pending.isEmpty()) return Step.IDLE;
        }
        boolean starting = batch == null;
        if (starting) {
            GenericMachineRecipe recipe = find(level, selection);
            if (recipe == null || !start(level, recipe)) return Step.IDLE;
        } else {
            CleanroomEnvironment.CycleSample sample = null;
            if (batch.quality.active()) {
                sample = batch.sample(host);
                if (sample.waiting()) return Step.WAIT;
                if (!sample.verified() || !grower && CleanroomYield.losesSingleItem(batch.products,
                        Math.min(batch.quality.minimumFraction(), sample.fraction()))) return interrupt();
            }
            if (host.getPower() < batch.power || !reservedPresent() || !hasSupply(batch.supplyPerTick)
                    || !HbmFluidRecipeIO.canProduceOutputs(batch.fluids, batchTanks(batch.supplyPerTick))
                    || checkOutputs && !output.canFit(batch.products)) {
                return batch.quality.active() ? interrupt() : Step.WAIT;
            }
            checkOutputs = false;
            if (sample != null) batch.recordProgress(sample);
        }
        if (batch.supplyPerTick > 0) supplyTank().drain(batch.supplyPerTick, false);
        // Both hosts mark their chunk dirty on an actual power change.
        if (batch.power > 0) host.setPower(host.getPower() - batch.power);
        else host.setChanged();
        if (++batch.ticks == batch.duration) {
            finish(level);
            return Step.FINISH;
        }
        return starting ? Step.START : Step.RUN;
    }

    @Nullable private GenericMachineRecipe find(ServerLevel level, @Nullable String selection) {
        long now = level.getGameTime();
        if (euv ? GenericMachineRecipeSelector.isNullSelection(selection)
                : grower ? occupiedGrowerSlots() == 0 : items.getStackInSlot(firstInput).isEmpty()) {
            if (candidate != null) {
                candidate = null;
                feeds.select(null);
                if (feeds.apply()) host.setChanged();
            }
            return null;
        }
        // Only idle machines search. A changed selection, input or recipe snapshot invalidates the lookup.
        if (candidate != null && level.getRecipeManager().byKey(candidate.getId()).orElse(null) != candidate)
            selectionChanged();
        if (now >= nextSearch) {
            nextSearch = now + 20;
            if (euv && candidate == null) {
                candidate = GenericMachineRecipeRuntime.findByInternalName(level, machine, selection);
            } else if (!euv) {
                candidate = null;
                for (GenericMachineRecipe recipe : GenericMachineRecipeRuntime.recipes(level, machine)) {
                    if (matchesItems(recipe)) {
                        candidate = recipe;
                        break;
                    }
                }
            }
            feeds.select(candidate);
            if (feeds.apply()) host.setChanged();
        }
        return candidate;
    }

    private List<HbmFluidTank> batchTanks(int supply) { return supply > 0 ? withSupply : tanks; }
    private HbmFluidTank supplyTank() { return tanks.get(0); }
    private boolean hasSupply(int amount) {
        return amount == 0 || amount > 0 && supplyTank().getTankType() == (grower ? HbmFluids.XENON : HbmFluids.ULTRAPURE_WATER)
                && supplyTank().getPressure() == 0 && supplyTank().getFill() >= amount;
    }

    private int occupiedGrowerSlots() {
        int mask = 0;
        for (int i = 0; i < 4; i++) if (!items.getStackInSlot(i).isEmpty()) mask |= 1 << i;
        return mask;
    }

    // The four raw-material slots are interchangeable. Try at most 4! assignments, including overlapping tags.
    private boolean matchGrowth(List<HbmIngredient> inputs, int index, int remaining) {
        if (remaining == 0) return true;
        for (int bits = remaining; bits != 0; bits &= bits - 1) {
            int slot = Integer.numberOfTrailingZeros(bits);
            if (inputs.get(index).test(items.getStackInSlot(slot))
                    && matchGrowth(inputs, index + 1, remaining & ~(1 << slot))) {
                inputSlots[index] = slot;
                return true;
            }
        }
        return false;
    }

    private boolean matchesItems(GenericMachineRecipe recipe) {
        var inputs = recipe.getItemInputs();
        if (inputs.isEmpty() || inputs.size() > inputSlots.length
                || !GenericMachineRecipeSelector.isAllowedByBlueprint(recipe, ItemStack.EMPTY)) return false;
        if (grower) {
            // A partial dopant load must not silently fall back to plain silicon.
            int occupied = occupiedGrowerSlots();
            return inputs.size() == Integer.bitCount(occupied) && matchGrowth(inputs, 0, occupied);
        }
        if (euv && (inputs.get(0).count() != 1 || !((EuvLithographyBlockEntity) host).hasRequiredLight(recipe)))
            return false;
        for (int i = 0; i < inputs.size(); i++) {
            int slot = firstInput + i;
            // One auxiliary ingredient may come from any of the seven utility slots.
            if (euv && i == 1 && inputs.size() == 2) {
                while (slot < EuvLithographyBlockEntity.BATTERY_SLOT && !inputs.get(i).test(items.getStackInSlot(slot))) slot++;
                if (slot == EuvLithographyBlockEntity.BATTERY_SLOT) return false;
            }
            ItemStack stack = items.getStackInSlot(slot);
            if (!inputs.get(i).test(stack) || !items.isItemValid(slot, stack)) return false;
            inputSlots[i] = slot;
        }
        return true;
    }

    private boolean start(ServerLevel level, GenericMachineRecipe recipe) {
        if (recipe.getDuration() < 1 || host.getPower() < recipe.getPower() || recipe.getPower() < 0
                || euv && (items.getStackInSlot(firstInput).isEmpty() || items.getStackInSlot(0).isEmpty())) return false;
        var inputs = recipe.getFluidInputs();
        var fluids = recipe.getFluidOutputs();
        int supply = grower ? recipe.getXenonPerTick() : recipe.getUltrapureWaterPerTick();
        var batchTanks = batchTanks(supply);
        if (grower && recipe.getUltrapureWaterPerTick() != 0 || !hasSupply(supply)
                || inputs.size() > tanks.size() - (supply > 0 ? 1 : 0)
                || fluids.size() > (euv ? tanks.size() : 0)
                || !HbmFluidRecipeIO.canConsumeInputs(inputs, batchTanks)
                || !HbmFluidRecipeIO.canProduceOutputs(fluids, batchTanks)) return false;
        CleanroomEnvironment.CycleSample start = null;
        if (CleanroomRecipeRules.required(recipe, host.getBlockState())) {
            start = CleanroomEnvironment.cycleSample(host, null);
            if (!start.verified() || start.fraction() != 1) return false;
        }
        // Tag and auxiliary-slot matching can be expensive. Do it only once the room and supplies are ready.
        if (!matchesItems(recipe)) return false;
        var outputs = recipe.getItemOutputEntries();
        if (euv && (outputs.size() != 1 || outputs.get(0).entries().stream()
                .anyMatch(entry -> entry.stack().getCount() != 1 || entry.chance() != 1))) return false;
        if (!output.canStart(outputs)) return false;

        List<ItemStack> reserved = new ArrayList<>();
        if (euv) reserved.add(items.getStackInSlot(0).copyWithCount(1));
        if (grower) {
            for (int slot = 0; slot < 4; slot++) reserved.add(ItemStack.EMPTY);
            for (int i = 0; i < recipe.getItemInputs().size(); i++) {
                int slot = inputSlots[i];
                reserved.set(slot, items.getStackInSlot(slot).copyWithCount(recipe.getItemInputs().get(i).count()));
            }
        }
        var next = new SemiconductorBatch(recipe.getId(), recipe.getDuration(), recipe.getPower(), reserved,
                GenericMachineRecipeRuntime.collapseItemOutputs(recipe, level.random), fluids, supply);
        if (start != null) next.beginQuality(start);
        if (!HbmFluidRecipeIO.consumeInputs(inputs, batchTanks, false)) return false;
        if (!grower) {
            for (int i = 0; i < recipe.getItemInputs().size(); i++)
                items.extractItem(inputSlots[i], recipe.getItemInputs().get(i).count(), false);
        }
        batch = next;
        checkOutputs = false;
        return true;
    }

    private boolean reservedPresent() {
        for (int i = 0; i < batch.reserved.size(); i++) {
            ItemStack held = batch.reserved.get(i);
            if (held.isEmpty()) continue;
            ItemStack current = items.getStackInSlot(i);
            if (held.getCount() > current.getCount() || !ItemStack.isSameItemSameTags(held, current)) return false;
        }
        return true;
    }

    private void finish(ServerLevel level) {
        double minimum = batch.quality.minimumFraction();
        if (grower) {
            if (!CleanroomYield.growthSucceeded(minimum, level.random)) {
                clearBatch();
                return;
            }
            // These exact stacks were locked in place. A failed draw needs no reinsertion or refund.
            for (int i = 0; i < batch.reserved.size(); i++) {
                if (batch.reserved.get(i).isEmpty()) continue;
                ItemStack stack = items.getStackInSlot(i);
                items.setStackInSlot(i, stack.copyWithCount(stack.getCount() - batch.reserved.get(i).getCount()));
            }
        }
        if (!HbmFluidRecipeIO.produceOutputs(batch.fluids, batchTanks(batch.supplyPerTick), false))
            throw new IllegalStateException("Validated semiconductor tank changed during settlement: " + batch.recipe);
        settle(grower ? 1 : minimum);
    }

    private Step interrupt() {
        if (grower) clearBatch();
        else settle(0);
        return Step.INTERRUPT;
    }

    private void settle(double fraction) {
        if (fraction >= 1) {
            for (ItemStack product : batch.products) if (!product.isEmpty()) pending.add(product.copy());
        } else {
            String id = machine == Machine.WAFER_DICER ? "silicon_chip_scrapped" : "wafer_scrapped";
            var reject = HbmRegistryUtil.item(new ResourceLocation(HbmNtm.MOD_ID, id)).orElseThrow();
            if (euv) pending.add(new ItemStack(reject));
            else pending.addAll(CleanroomYield.graded(batch.products, fraction, reject));
        }
        clearBatch();
        deliver();
    }

    private void deliver() {
        if (!pending.isEmpty()) output.deliver(pending);
    }

    private void clearBatch() {
        batch = null;
        refreshInputs(euv ? ((EuvLithographyBlockEntity) host).selection() : null);
        host.setChanged();
    }

    /** Called only by real core removal, never by capability invalidation or chunk unloading. */
    void drop() {
        if (batch != null && batch.quality.active()) interrupt();
        else clearBatch();
        for (ItemStack result : pending) {
            while (!result.isEmpty()) HbmInventoryMenuHelper.dropStack(host.getLevel(), host.getBlockPos(),
                    result.split(result.getMaxStackSize()));
        }
        pending.clear();
    }

    void save(CompoundTag tag) {
        if (batch != null) {
            var paid = batch.save(machine);
            if (feeds.productSlots() != 0) paid.putInt("FluidProductSlots", feeds.productSlots());
            tag.put("SemiconductorBatch", paid);
        }
        if (!pending.isEmpty()) tag.put("SemiconductorPending", SemiconductorBatch.stacks(pending));
    }

    void load(CompoundTag tag) {
        pending = SemiconductorBatch.readStacks(tag, "SemiconductorPending");
        batch = pending.isEmpty() && tag.contains("SemiconductorBatch")
                ? SemiconductorBatch.load(tag.getCompound("SemiconductorBatch"), machine) : null;
        checkOutputs = true;
        feeds.restore(batch != null, batch != null && batch.supplyPerTick > 0,
                tag.getCompound("SemiconductorBatch").getInt("FluidProductSlots"));
        selectionChanged();
    }
}
