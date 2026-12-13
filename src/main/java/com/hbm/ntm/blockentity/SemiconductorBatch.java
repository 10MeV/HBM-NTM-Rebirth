package com.hbm.ntm.blockentity;

import com.hbm.ntm.cleanroom.CleanroomCycleMinimum;
import com.hbm.ntm.cleanroom.CleanroomEnvironment;
import com.hbm.ntm.fluid.HbmFluidStack;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.recipe.GenericMachineRecipe.Machine;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/** Server-only in-flight snapshot. Paid fluid and consumed items are never requested again. */
final class SemiconductorBatch {
    final ResourceLocation recipe;
    final int duration;
    final long power;
    final List<ItemStack> reserved;
    final int reservedMask;
    final List<ItemStack> products;
    final List<HbmFluidStack> fluids;
    final int supplyPerTick;
    final CleanroomCycleMinimum quality = new CleanroomCycleMinimum();
    int ticks;
    private BlockPos provider;

    SemiconductorBatch(ResourceLocation recipe, int duration, long power, List<ItemStack> reserved,
            List<ItemStack> products, List<HbmFluidStack> fluids, int supplyPerTick) {
        this.recipe = recipe;
        this.duration = duration;
        this.power = power;
        this.reserved = reserved;
        int mask = 0;
        for (int i = 0; i < reserved.size(); i++) if (!reserved.get(i).isEmpty()) mask |= 1 << i;
        this.reservedMask = mask;
        this.products = products;
        this.fluids = fluids;
        this.supplyPerTick = supplyPerTick;
    }

    void beginQuality(CleanroomEnvironment.CycleSample sample) {
        quality.begin(sample.fraction());
        provider = sample.provider();
    }

    CleanroomEnvironment.CycleSample sample(BlockEntity host) {
        return CleanroomEnvironment.cycleSample(host, provider);
    }

    void recordProgress(CleanroomEnvironment.CycleSample sample) {
        quality.recordProgress(sample.fraction());
        provider = sample.provider();
    }

    CompoundTag save(Machine machine) {
        CompoundTag tag = new CompoundTag();
        tag.putString("Machine", machine.name());
        tag.putString("Recipe", recipe.toString());
        tag.putInt("Ticks", ticks);
        tag.putInt("Duration", duration);
        tag.putLong("Power", power);
        tag.putInt("SupplyPerTick", supplyPerTick);
        tag.putInt("ReservedMask", reservedMask);
        tag.put("Reserved", stacks(reserved));
        tag.put("Products", stacks(products));
        if (quality.active()) {
            tag.put("Quality", quality.save());
            tag.putLong("Provider", provider.asLong());
        }
        ListTag outputs = new ListTag();
        for (HbmFluidStack fluid : fluids) {
            CompoundTag entry = new CompoundTag();
            entry.putString("Type", fluid.type().getName());
            entry.putInt("Amount", fluid.amount());
            entry.putInt("Pressure", fluid.pressure());
            outputs.add(entry);
        }
        tag.put("Fluids", outputs);
        return tag;
    }

    @Nullable static SemiconductorBatch load(CompoundTag tag, Machine machine) {
        if (!machine.name().equals(tag.getString("Machine"))) return null;
        ResourceLocation id = ResourceLocation.tryParse(tag.getString("Recipe"));
        int duration = tag.getInt("Duration"), ticks = tag.getInt("Ticks");
        long power = tag.getLong("Power");
        if (id == null || duration <= 0 || ticks < 1 || ticks >= duration || power < 0
                || !tag.contains("Power", Tag.TAG_LONG) || !tag.contains("SupplyPerTick", Tag.TAG_INT)
                || tag.getInt("SupplyPerTick") < 0) return null;
        var reserved = readStacks(tag, "Reserved");
        var products = readStacks(tag, "Products");
        if (reserved.size() != tag.getList("Reserved", Tag.TAG_COMPOUND).size()
                || products.size() != tag.getList("Products", Tag.TAG_COMPOUND).size()
                || reserved.size() > 4 || products.size() > machine.outputItemLimit()
                || machine == Machine.SILICON_CRYSTAL_GROWER && reserved.isEmpty()
                || machine == Machine.EUV_LITHOGRAPHY && reserved.size() != 1
                || (machine == Machine.WAFER_DICER || machine == Machine.WAFER_SAW) && !reserved.isEmpty()) return null;
        // Older saves always used a contiguous prefix. A sparse grower must restore the same physical slots.
        int mask = tag.contains("ReservedMask", Tag.TAG_INT) ? tag.getInt("ReservedMask") : (1 << reserved.size()) - 1;
        if ((mask & ~15) != 0 || Integer.bitCount(mask) != reserved.size()
                || machine == Machine.EUV_LITHOGRAPHY && mask != 1) return null;
        for (int slot = 0; (mask >>> slot) != 0; slot++)
            if ((mask & 1 << slot) == 0) reserved.add(slot, ItemStack.EMPTY);
        List<HbmFluidStack> fluids = new ArrayList<>();
        for (var entry : tag.getList("Fluids", Tag.TAG_COMPOUND)) {
            CompoundTag fluid = (CompoundTag) entry;
            var stack = new HbmFluidStack(HbmFluids.fromName(fluid.getString("Type")), fluid.getInt("Amount"),
                    fluid.getInt("Pressure"));
            if (stack.isEmpty() || fluids.size() >= machine.outputFluidLimit()) return null;
            fluids.add(stack);
        }
        var batch = new SemiconductorBatch(id, duration, power, reserved, products, fluids, tag.getInt("SupplyPerTick"));
        batch.ticks = ticks;
        if (tag.contains("Quality")) {
            batch.quality.load(tag.getCompound("Quality"));
            if (!batch.quality.active() || !tag.contains("Provider", Tag.TAG_LONG)) return null;
            batch.provider = BlockPos.of(tag.getLong("Provider"));
        }
        return batch;
    }

    static ListTag stacks(List<ItemStack> stacks) {
        ListTag list = new ListTag();
        for (ItemStack stack : stacks) {
            if (stack.isEmpty()) continue;
            // Minecraft's Count is a byte, while multi-slot batches can exceed 127.
            CompoundTag entry = stack.copyWithCount(1).save(new CompoundTag());
            entry.putInt("Amount", stack.getCount());
            list.add(entry);
        }
        return list;
    }

    static List<ItemStack> readStacks(CompoundTag tag, String key) {
        List<ItemStack> stacks = new ArrayList<>();
        for (var element : tag.getList(key, Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) element;
            ItemStack stack = ItemStack.of(entry);
            int amount = entry.getInt("Amount");
            if (!stack.isEmpty() && amount > 0 && amount <= 9 * 64) stacks.add(stack.copyWithCount(amount));
        }
        return stacks;
    }
}
