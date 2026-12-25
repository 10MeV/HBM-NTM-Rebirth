package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.common.CopiableSettings;
import com.hbm.ntm.util.HbmItemStackUtil;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.items.IItemHandler;

/** The sparse, zero-based filter range of IControlReceiverFilter on pneumatic machines. */
interface PneumaticFilterSettings extends CopiableSettings {
    @Override
    default List<Component> infoForDisplay(Level level, BlockPos pos) {
        return List.of(Component.translatable("copytool.filter"));
    }

    static CompoundTag copy(IItemHandler filters) {
        CompoundTag settings = new CompoundTag();
        HbmItemStackUtil.saveSlottedItemsToTag(settings, "items", "slot", filters);
        return settings;
    }

    static void paste(CompoundTag tag, int index, int filterCount, BiConsumer<Integer, ItemStack> setter) {
        if (tag == null) return;
        var copied = tag.getList("items", Tag.TAG_COMPOUND);
        if (index < 0 || index >= copied.size()) return;
        // A different machine can supply more templates than this one accepts.
        // Check both the source list position and the sparse destination slot.
        for (int entry = 0; entry < Math.min(filterCount, copied.size()); entry++) {
            CompoundTag saved = copied.getCompound(entry);
            if (!saved.contains("slot", Tag.TAG_ANY_NUMERIC)) continue;
            int slot = saved.getInt("slot");
            if (slot < 0 || slot >= filterCount || slot != saved.getDouble("slot")) continue;
            ItemStack pattern = ItemStack.of(saved);
            if (!pattern.isEmpty()) setter.accept(slot, pattern);
        }
    }
}
