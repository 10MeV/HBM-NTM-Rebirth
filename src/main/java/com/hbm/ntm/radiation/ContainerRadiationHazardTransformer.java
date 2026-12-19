package com.hbm.ntm.radiation;

import com.hbm.ntm.block.CrateBlock;
import com.hbm.ntm.compat.CarriedContainerInventory;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.util.HbmItemStackUtil;
import com.hbm.ntm.util.HbmMathUtil;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

public class ContainerRadiationHazardTransformer implements HazardTransformer {
    private static final int STORAGE_CRATE_SCAN_SLOTS = 104;
    private static final String[] CRATE_SLOT_KEYS = java.util.stream.IntStream.range(0, STORAGE_CRATE_SCAN_SLOTS)
            .mapToObj(i -> "slot" + i).toArray(String[]::new);
    private static final int TOOLBOX_SCAN_SLOTS = 24;
    private static final int LEAD_BOX_SCAN_SLOTS = 20;
    private static final int PLASTIC_BAG_SCAN_SLOTS = 1;
    private static final ThreadLocal<Set<IItemHandler>> ACTIVE_INVENTORIES =
            ThreadLocal.withInitial(() -> Collections.newSetFromMap(new IdentityHashMap<>()));
    @Override
    public void transformPost(ItemStack stack, List<HazardEntry> entries) {
        ContainerKind kind = ContainerKind.of(stack.getItem());
        // ME keys carry long amounts and are read by their own transformer.
        if (kind == null && MeRadiationHazardTransformer.isMeStorageItem(stack.getItem())) {
            return;
        }
        float radiation;
        if (kind != null) {
            if (!stack.hasTag()) {
                return;
            }
            radiation = kind.transform(kind.readRadiation(stack.getTag()));
        } else {
            radiation = readModernContainerRadiation(stack);
        }
        if (radiation > 0.0F) {
            entries.add(new HazardEntry(HazardType.RADIATION, radiation));
        }
    }

    private static float readModernContainerRadiation(ItemStack stack) {
        IItemHandler inventory = CarriedContainerInventory.get(stack);
        if (inventory != null) {
            Set<IItemHandler> active = ACTIVE_INVENTORIES.get();
            // A capability can expose its own item or another view of the same
            // backpack. Keep this path-local so separate sibling slots still add.
            if (active.size() >= 64 || !active.add(inventory)) {
                return 0.0F;
            }
            try {
                float radiation = 0.0F;
                int slots = inventory.getSlots();
                for (int slot = 0; slot < slots; slot++) {
                    radiation += HazardRegistry.getStackRadiation(inventory.getStackInSlot(slot));
                }
                return radiation;
            } finally {
                active.remove(inventory);
                if (active.isEmpty()) {
                    ACTIVE_INVENTORIES.remove();
                }
            }
        }
        // Only vanilla owns this fallback contract. A mod's similarly named
        // NBT may be private storage or configuration; require its public handler.
        if (!stack.hasTag() || !(stack.getItem() instanceof BlockItem)) return 0.0F;
        var itemId = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (itemId == null || !itemId.getNamespace().equals("minecraft")) return 0.0F;
        CompoundTag blockEntity = stack.getTagElement("BlockEntityTag");
        if (blockEntity == null) {
            return 0.0F;
        }
        ListTag items = blockEntity.getList("Items", Tag.TAG_COMPOUND);
        float radiation = 0.0F;
        for (int slot = 0; slot < items.size(); slot++) {
            radiation += HazardRegistry.getStackRadiation(ItemStack.of(items.getCompound(slot)));
        }
        return radiation;
    }

    private static float readLegacySlotRadiation(CompoundTag tag) {
        float radiation = 0.0F;
        for (String key : CRATE_SLOT_KEYS) {
            if (tag.contains(key, Tag.TAG_COMPOUND)) {
                ItemStack held = ItemStack.of(tag.getCompound(key));
                radiation += HazardRegistry.getStackRadiation(held);
            }
        }
        return radiation;
    }

    private static float readLegacyItemInventoryRadiation(CompoundTag tag, int maxSlots) {
        if (!tag.contains(HbmItemStackUtil.LEGACY_ITEMS_TAG, Tag.TAG_LIST) && !tag.contains("Items", Tag.TAG_LIST)) {
            return 0.0F;
        }
        NonNullList<ItemStack> items = HbmItemStackUtil.loadLegacyOrForgeItems(tag, maxSlots);
        float radiation = 0.0F;
        for (ItemStack held : items) {
            radiation += HazardRegistry.getStackRadiation(held);
        }
        return radiation;
    }

    private enum ContainerKind {
        STORAGE_CRATE(STORAGE_CRATE_SCAN_SLOTS),
        TOOLBOX(TOOLBOX_SCAN_SLOTS),
        LEAD_BOX(LEAD_BOX_SCAN_SLOTS),
        PLASTIC_BAG(PLASTIC_BAG_SCAN_SLOTS);

        private final int scanSlots;

        ContainerKind(int scanSlots) {
            this.scanSlots = scanSlots;
        }

        private static ContainerKind of(Item item) {
            if (Block.byItem(item) instanceof CrateBlock) {
                return STORAGE_CRATE;
            }
            if (item == ModItems.TOOLBOX.get()) {
                return TOOLBOX;
            }
            if (item == ModItems.CONTAINMENT_BOX.get()) {
                return LEAD_BOX;
            }
            if (item == ModItems.PLASTIC_BAG.get()) {
                return PLASTIC_BAG;
            }
            return null;
        }

        private float readRadiation(CompoundTag tag) {
            return switch (this) {
                case STORAGE_CRATE -> readLegacySlotRadiation(tag);
                case TOOLBOX, LEAD_BOX, PLASTIC_BAG -> readLegacyItemInventoryRadiation(tag, scanSlots);
            };
        }

        private float transform(float radiation) {
            return switch (this) {
                case LEAD_BOX -> (float) HbmMathUtil.squirt(radiation);
                case PLASTIC_BAG -> radiation * 2.0F;
                case STORAGE_CRATE, TOOLBOX -> radiation;
            };
        }
    }
}
