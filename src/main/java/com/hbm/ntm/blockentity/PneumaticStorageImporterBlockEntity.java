package com.hbm.ntm.blockentity;

import com.hbm.ntm.menu.PneumaticStorageImporterMenu;
import com.hbm.ntm.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** 1.7.10 TileEntityPneumoStorageImporter on the shared pneumatic cache. */
public class PneumaticStorageImporterBlockEntity extends PneumaticCacheBlockEntity {
    public static final int SLOT_COUNT = 9;
    private static final String TAG_ITEMS = "Items";
    private final int[] delay = new int[SLOT_COUNT];
    private final ItemStackHandler items = new ItemStackHandler(SLOT_COUNT) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override public void setStackInSlot(int slot, @NotNull ItemStack stack) {
            super.setStackInSlot(slot, stack);
            if (!stack.isEmpty()) delay[slot] = Math.max(delay[slot], 1);
        }

        @Override public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            ItemStack remaining = super.insertItem(slot, stack, simulate);
            if (!simulate && remaining.getCount() < stack.getCount()) delay[slot] = Math.max(delay[slot], 1);
            return remaining;
        }
    };
    private LazyOptional<IItemHandler> internalItems = LazyOptional.of(() -> items);
    private LazyOptional<IItemHandler> externalInputItems = LazyOptional.of(ExternalInputHandler::new);

    public PneumaticStorageImporterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PNEUMATIC_STORAGE_IMPORTER.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PneumaticStorageImporterBlockEntity importer) {
        if (!importer.refreshCache()) return;
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            if (importer.delay[slot] > 0) {
                importer.delay[slot]--;
                continue;
            }
            ItemStack stack = importer.items.getStackInSlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            long remaining = importer.cache.addItemsAndReturnQuantity(stack, stack.getCount());
            if (remaining == stack.getCount()) {
                importer.delay[slot] = 100;
            } else {
                importer.items.extractItem(slot, (int) (stack.getCount() - remaining), false);
            }
        }
    }

    public ItemStackHandler getItems() { return items; }
    public int[] getDelay() { return delay.clone(); }

    @Override public Component getDisplayName() { return Component.translatable("container.pneumoStorageImporter"); }
    @Nullable @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new PneumaticStorageImporterMenu(id, inventory, this);
    }

    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put(TAG_ITEMS, items.serializeNBT());
    }

    @Override public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_ITEMS)) items.deserializeNBT(tag.getCompound(TAG_ITEMS));
        java.util.Arrays.fill(delay, 0);
    }

    @Override public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER) {
            return (side == null ? internalItems : externalInputItems).cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        internalItems = LazyOptional.of(() -> items);
        externalInputItems = LazyOptional.of(ExternalInputHandler::new);
    }

    @Override public void invalidateCaps() { super.invalidateCaps(); internalItems.invalidate(); externalInputItems.invalidate(); }

    /** Old ISidedInventory exposed all nine slots for insertion but never allowed extraction. */
    private final class ExternalInputHandler implements IItemHandler {
        // Capture this capability's lifetime. A revived host publishes a new view.
        private final LazyOptional<IItemHandler> lifetime = externalInputItems;

        private boolean canAccess(int slot) {
            return lifetime.isPresent() && isCacheHostLoaded() && slot >= 0 && slot < SLOT_COUNT;
        }

        @Override public int getSlots() { return SLOT_COUNT; }
        @Override public ItemStack getStackInSlot(int slot) {
            return canAccess(slot) ? items.getStackInSlot(slot) : ItemStack.EMPTY;
        }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return canAccess(slot) ? items.insertItem(slot, stack, simulate) : stack;
        }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }
        @Override public int getSlotLimit(int slot) { return slot >= 0 && slot < SLOT_COUNT ? items.getSlotLimit(slot) : 0; }
        @Override public boolean isItemValid(int slot, ItemStack stack) {
            return canAccess(slot) && items.isItemValid(slot, stack);
        }
    }
}
