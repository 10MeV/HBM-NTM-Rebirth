package com.hbm.ntm.blockentity;

import com.hbm.ntm.menu.PneumaticStorageClutterMenu;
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

public class PneumaticStorageClutterBlockEntity extends PneumaticStorageBlockEntity {
    public static final int SLOT_COUNT = 54;
    private static final String TAG_ITEMS = "Items";
    private static final String TAG_CUSTOM_NAME = "name";

    private final ItemStackHandler items = new ItemStackHandler(SLOT_COUNT) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private LazyOptional<IItemHandler> itemCapability = LazyOptional.of(() -> items);

    @Nullable
    private String customName;

    public PneumaticStorageClutterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PNEUMATIC_STORAGE_CLUTTER.get(), pos, state, SLOT_COUNT);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PneumaticStorageClutterBlockEntity storage) {
        storage.tickStorage(level, pos, state);
    }

    public ItemStackHandler getItems() {
        return items;
    }

    /**
     * Uses the same direct {@code slot0..slot53} block-item layout as the
     * legacy PneumoStorageClutter and the existing crate persistence path.
     */
    public ItemStack createDroppedStack(net.minecraft.world.item.Item item) {
        ItemStack stack = new ItemStack(item);
        CompoundTag tag = new CompoundTag();
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            ItemStack content = items.getStackInSlot(slot);
            if (!content.isEmpty()) {
                tag.put("slot" + slot, content.save(new CompoundTag()));
            }
        }
        if (!tag.isEmpty()) {
            stack.setTag(tag);
        }
        if (customName != null && !customName.isBlank()) {
            stack.setHoverName(Component.literal(customName));
        }
        return stack;
    }

    /** Legacy compressed block-item payload limit, shared with the loot condition. */
    public boolean hasOversizedDrop() {
        CompoundTag tag = createDroppedStack(getBlockState().getBlock().asItem()).getTag();
        if (tag == null) return false;
        try (var output = new java.io.ByteArrayOutputStream()) {
            net.minecraft.nbt.NbtIo.writeCompressed(tag, output);
            return output.size() > 6000;
        } catch (java.io.IOException exception) {
            return false;
        }
    }

    public boolean keepsContentsInDrop() {
        return com.hbm.ntm.config.ServerConfig.crateKeepContentsEnabled() && !hasOversizedDrop();
    }

    /** Restores the old populated block-item form on placement. */
    public void loadFromPlacedStack(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            items.setStackInSlot(slot, tag != null && tag.contains("slot" + slot, net.minecraft.nbt.Tag.TAG_COMPOUND)
                    ? ItemStack.of(tag.getCompound("slot" + slot))
                    : ItemStack.EMPTY);
        }
        customName = stack.hasCustomHoverName() ? stack.getHoverName().getString() : null;
        setChanged();
    }

    /** Prevents onRemove from duplicating the populated block item or spilling it after player harvest. */
    public void clearForRemoval() {
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            items.setStackInSlot(slot, ItemStack.EMPTY);
        }
        setChanged();
    }

    @Override
    public ItemStack getSlotAt(int index) {
        return index >= 0 && index < SLOT_COUNT ? items.getStackInSlot(index) : ItemStack.EMPTY;
    }

    @Override
    public long getAmountAt(int index) {
        return getSlotAt(index).getCount();
    }

    @Override
    public long useUpItem(int index, long amount) {
        if (amount <= 0L || index < 0 || index >= SLOT_COUNT) {
            return Math.max(0L, amount);
        }
        ItemStack extracted = items.extractItem(index, (int) Math.min(Integer.MAX_VALUE, amount), false);
        return amount - extracted.getCount();
    }

    @Override
    public long addItem(int index, long amount) {
        if (amount <= 0L || index < 0 || index >= SLOT_COUNT) {
            return Math.max(0L, amount);
        }
        ItemStack current = items.getStackInSlot(index);
        if (current.isEmpty()) {
            return amount;
        }
        ItemStack offered = current.copy();
        offered.setCount((int) Math.min(Integer.MAX_VALUE, amount));
        int attempted = offered.getCount();
        int remaining = items.insertItem(index, offered, false).getCount();
        return amount - (attempted - remaining);
    }

    @Override
    public boolean allowTypeSetting() {
        return true;
    }

    @Override
    public long setupType(int index, ItemStack stack, long amount) {
        if (amount <= 0L || index < 0 || index >= SLOT_COUNT || !items.getStackInSlot(index).isEmpty()) {
            return Math.max(0L, amount);
        }
        ItemStack offered = stack.copy();
        offered.setCount((int) Math.min(Integer.MAX_VALUE, amount));
        int attempted = offered.getCount();
        int remaining = items.insertItem(index, offered, false).getCount();
        return amount - (attempted - remaining);
    }

    @Override
    public Component getDisplayName() {
        return customName != null && !customName.isBlank()
                ? Component.literal(customName)
                : Component.translatable("container.pneumoStorageClutter");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new PneumaticStorageClutterMenu(containerId, inventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put(TAG_ITEMS, items.serializeNBT());
        if (customName != null && !customName.isBlank()) {
            tag.putString(TAG_CUSTOM_NAME, customName);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_ITEMS)) {
            items.deserializeNBT(tag.getCompound(TAG_ITEMS));
        }
        customName = tag.contains(TAG_CUSTOM_NAME) ? tag.getString(TAG_CUSTOM_NAME) : null;
    }

    @Override
    public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER) {
            return side == null ? itemCapability.cast() : LazyOptional.empty();
        }
        return super.getCapability(cap, side);
    }


    @Override
    public void reviveCaps() {
        super.reviveCaps();
        itemCapability = LazyOptional.of(() -> items);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        itemCapability.invalidate();
    }
}
