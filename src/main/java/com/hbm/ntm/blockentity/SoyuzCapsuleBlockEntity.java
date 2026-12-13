package com.hbm.ntm.blockentity;

import com.hbm.ntm.menu.SoyuzCapsuleMenu;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

public class SoyuzCapsuleBlockEntity extends BlockEntity implements MenuProvider {
    public static final int CARGO_SLOT_COUNT = 18;
    public static final int SLOT_ROCKET = 18;
    public static final int SLOT_COUNT = 19;
    private static final String TAG_CUSTOM_NAME = "name";

    private final ItemStackHandler items = new ItemStackHandler(SLOT_COUNT) {
        @Override
        public boolean isItemValid(int slot, @org.jetbrains.annotations.NotNull ItemStack stack) {
            // TileEntitySoyuzCapsule inherits the inventory base's false
            // automation predicate. Its Container uses ordinary Slot instances
            // and permits manual insertion independently of that predicate.
            return false;
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private String customName;

    public SoyuzCapsuleBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SOYUZ_CAPSULE.get(), pos, state);
    }

    public ItemStackHandler getItems() {
        return items;
    }

    public void setCargoSlot(int slot, ItemStack stack) {
        if (slot >= 0 && slot < CARGO_SLOT_COUNT) {
            // TileEntityInventoryBase#setInventorySlotContents assigned its
            // ItemStack argument directly.  EntitySoyuzCapsule's landing path
            // therefore preserves its cargo stack references in the recovered
            // capsule rather than creating a detached inventory copy.  The
            // legacy entity array is nullable, while ItemStackHandler is not;
            // null becomes EMPTY only at this inventory-capability boundary.
            items.setStackInSlot(slot, stack == null ? ItemStack.EMPTY : stack);
        }
    }

    public void setRocketStack(ItemStack stack) {
        // Keep the same direct-assignment contract as the old inventory base.
        items.setStackInSlot(SLOT_ROCKET, stack);
    }

    public List<ItemStack> getDrops() {
        return HbmInventoryMenuHelper.clearToDrops(items);
    }

    @Override
    public Component getDisplayName() {
        if (hasCustomName()) {
            return Component.literal(customName);
        }
        return Component.translatable("container.soyuzCapsule");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new SoyuzCapsuleMenu(containerId, inventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        HbmInventoryMenuHelper.saveLegacyItemsToTag(tag, items);
        // TileEntityInventoryBase wrote every non-null name.  An empty name is
        // not displayed as custom, but its legacy NBT presence remains distinct.
        if (customName != null) {
            tag.putString(TAG_CUSTOM_NAME, customName);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        // TileEntitySoyuzCapsule inherits TileEntityInventoryBase#readFromNBT,
        // which only replaces slots represented by its legacy "items" list.
        // In particular, an empty list does not clear cargo that was already
        // present on this block entity.  Use the shared list-overwrite entry
        // point directly instead of the generic handler loader, which resets
        // every absent slot before reading.
        if (tag.contains("items", Tag.TAG_LIST)) {
            HbmInventoryMenuHelper.loadSlottedItems(tag.getList("items", Tag.TAG_COMPOUND), "slot", items);
        } else if (tag.contains("Items", Tag.TAG_LIST)) {
            HbmInventoryMenuHelper.loadSlottedItems(tag.getList("Items", Tag.TAG_COMPOUND), "Slot", items);
        }
        customName = tag.getString(TAG_CUSTOM_NAME);
    }

    private AABB cachedRenderBounds;

    @Override
    public AABB getRenderBoundingBox() {
        if (cachedRenderBounds == null) {
            BlockPos pos = getBlockPos();
            cachedRenderBounds = new AABB(pos.getX() - 1.0D, pos.getY() - 1.0D, pos.getZ() - 1.0D,
                    pos.getX() + 2.0D, pos.getY() + 3.0D, pos.getZ() + 2.0D);
        }
        return cachedRenderBounds;
    }

    private boolean hasCustomName() {
        return customName != null && !customName.isEmpty();
    }
}
