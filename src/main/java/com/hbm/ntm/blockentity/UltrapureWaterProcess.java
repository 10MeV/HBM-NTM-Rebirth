package com.hbm.ntm.blockentity;

import com.hbm.ntm.cleanroom.CleanroomRecipeRules;
import com.hbm.ntm.fluid.HbmFluidRecipeIO;
import com.hbm.ntm.fluid.HbmFluidStack;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.recipe.GenericMachineRecipeRuntime;
import com.hbm.ntm.registry.ModItems;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Ordinary water treatment. A batch reserves the filter, leaving water in its input-only tank until completion. */
final class UltrapureWaterProcess {
    private static final String TAG = "UltrapureWaterProcess";
    private final SemiconductorMachineBlockEntity host;
    private long lastTick = Long.MIN_VALUE;
    private boolean working;
    private long retryAt = Long.MIN_VALUE;
    @Nullable private GenericMachineRecipe candidate;
    @Nullable private Batch batch;
    private int ticks;

    UltrapureWaterProcess(SemiconductorMachineBlockEntity host) {
        this.host = host;
    }

    boolean active() { return batch != null; }
    boolean working() { return working; }
    double progress() { return batch == null ? 0 : (double) ticks / batch.duration; }

    boolean tick(ServerLevel level) {
        if (host.getLevel() != level || !host.isEnergyLoaded() || lastTick == level.getGameTime()) return false;
        lastTick = level.getGameTime();
        working = false;
        ItemStack filter = host.inventory().getStackInSlot(0);
        if (!filter.is(ModItems.ULTRAPURE_WATER_FILTER.get()) || filter.getCount() != 1
                || filter.getDamageValue() >= filter.getMaxDamage()) return false;

        if (batch == null) {
            if (host.getPower() == 0 || host.getReceivingTanks().get(0).isEmpty()) return false;
            GenericMachineRecipe recipe = find(level, filter);
            if (recipe == null || host.getPower() < recipe.getPower() || CleanroomRecipeRules.required(recipe, host.getBlockState())
                    || !HbmFluidRecipeIO.canProcessRecipeIo(recipe.getFluidInputs(), recipe.getFluidOutputs(),
                            host.getReceivingTanks(), host.getSendingTanks())) return false;
            batch = new Batch(recipe.getDuration(), recipe.getPower(), recipe.getFluidInputs(), recipe.getFluidOutputs());
        }
        boolean finishing = ticks == batch.duration - 1;
        // Fixed, disjoint tanks. Preview both outputs before committing any fluid or wear.
        if (host.getPower() < batch.power || !HbmFluidRecipeIO.processRecipeIo(batch.inputs, batch.outputs,
                host.getReceivingTanks(), host.getSendingTanks(), !finishing)) return false;
        host.setPower(host.getPower() - batch.power);
        working = true;
        if (finishing) {
            ItemStack next = filter.copy();
            int damage = next.getDamageValue() + 1;
            if (damage == next.getMaxDamage()) next = ItemStack.EMPTY;
            else next.setDamageValue(damage);
            batch = null;
            ticks = 0;
            host.inventory().setStackInSlot(0, next);
        } else {
            ticks++;
        }
        return true;
    }

    @Nullable private GenericMachineRecipe find(ServerLevel level, ItemStack filter) {
        if (candidate != null && level.getRecipeManager().byKey(candidate.getId()).orElse(null) == candidate
                && candidate.getItemInputs().get(0).test(filter)) return candidate;
        if (candidate == null && lastTick < retryAt) return null;
        candidate = null;
        for (var recipe : GenericMachineRecipeRuntime.recipes(level, GenericMachineRecipe.Machine.ULTRAPURE_WATER_MACHINE)) {
            var inputs = recipe.getFluidInputs();
            var outputs = recipe.getFluidOutputs();
            if (recipe.getDuration() < 1 || recipe.getPower() <= 0 || recipe.requiresCleanroom()
                    || recipe.getMinimumLightTier() != 0 || recipe.getUltrapureWaterPerTick() != 0
                    || recipe.getItemInputs().size() != 1 || recipe.getItemInputs().get(0).count() != 1
                    || !recipe.getItemInputs().get(0).test(filter) || !recipe.getItemOutputEntries().isEmpty()
                    || inputs.size() != 1 || outputs.size() != 2
                    || inputs.get(0).type() != HbmFluids.WATER || outputs.get(0).type() != HbmFluids.BRINE
                    || outputs.get(1).type() != HbmFluids.ULTRAPURE_WATER
                    || inputs.get(0).isEmpty() || outputs.get(0).isEmpty() || outputs.get(1).isEmpty()
                    || inputs.get(0).pressure() != 0 || outputs.get(0).pressure() != 0 || outputs.get(1).pressure() != 0)
                continue;
            candidate = recipe;
            break;
        }
        if (candidate == null) retryAt = lastTick + 20;
        return candidate;
    }

    /** A datapack replacement applies to the next cycle only, including across a save/load. */
    private record Batch(int duration, long power, List<HbmFluidStack> inputs, List<HbmFluidStack> outputs) { }

    void save(CompoundTag tag) {
        if (batch == null) {
            tag.remove(TAG);
            return;
        }
        CompoundTag saved = new CompoundTag();
        saved.putInt("Ticks", ticks);
        saved.putInt("Duration", batch.duration);
        saved.putLong("Power", batch.power);
        saved.putInt("Water", batch.inputs.get(0).amount());
        saved.putInt("Brine", batch.outputs.get(0).amount());
        saved.putInt("Pure", batch.outputs.get(1).amount());
        tag.put(TAG, saved);
    }

    void load(CompoundTag tag) {
        batch = null;
        working = false;
        candidate = null;
        retryAt = Long.MIN_VALUE;
        ticks = 0;
        if (!tag.contains(TAG)) return;
        var saved = tag.getCompound(TAG);
        int elapsed = saved.getInt("Ticks"), duration = saved.getInt("Duration");
        long power = saved.getLong("Power");
        int water = saved.getInt("Water"), brine = saved.getInt("Brine"), pure = saved.getInt("Pure");
        if (elapsed < 1 || elapsed >= duration || power <= 0 || water <= 0 || brine <= 0 || pure <= 0) return;
        ticks = elapsed;
        batch = new Batch(duration, power, List.of(new HbmFluidStack(HbmFluids.WATER, water)),
                List.of(new HbmFluidStack(HbmFluids.BRINE, brine), new HbmFluidStack(HbmFluids.ULTRAPURE_WATER, pure)));
    }
}
