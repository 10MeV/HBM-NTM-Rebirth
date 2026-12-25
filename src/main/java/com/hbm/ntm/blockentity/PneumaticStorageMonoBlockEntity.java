package com.hbm.ntm.blockentity;

import com.hbm.ntm.menu.PneumaticStorageMonoMenu;
import com.hbm.ntm.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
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

/** Modern equivalent of TileEntityPneumoStorageMono.  Filter stacks define, but never hold, the bulk stock. */
public class PneumaticStorageMonoBlockEntity extends PneumaticStorageBlockEntity implements PneumaticFilterSettings {
    public static final int SLOT_COUNT = 3;
    public static final int CAPACITY = 100_000;
    private static final String TAG_ITEMS = "Items";
    private static final String TAG_AMOUNTS = "amounts";

    private final int[] amounts = new int[SLOT_COUNT];
    private final ItemStackHandler filters = new ItemStackHandler(SLOT_COUNT) {
        @Override protected int getStackLimit(int slot, @NotNull ItemStack stack) { return 1; }
        @Override protected void onContentsChanged(int slot) { setChangedAndUpdate(); }
    };
    private LazyOptional<IItemHandler> itemCapability = LazyOptional.of(() -> filters);

    public PneumaticStorageMonoBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PNEUMATIC_STORAGE_MONO.get(), pos, state, SLOT_COUNT);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PneumaticStorageMonoBlockEntity storage) {
        storage.tickStorage(level, pos, state);
    }

    public ItemStackHandler getFilters() { return filters; }
    public int getAmount(int slot) { return slot >= 0 && slot < SLOT_COUNT ? amounts[slot] : 0; }
    public void setClientAmount(int slot, int amount) { if (slot >= 0 && slot < SLOT_COUNT) amounts[slot] = Math.max(0, amount); }

    @Override public ItemStack getSlotAt(int index) { return index >= 0 && index < SLOT_COUNT ? filters.getStackInSlot(index) : ItemStack.EMPTY; }
    @Override public long getAmountAt(int index) { return getAmount(index); }
    @Override public boolean allowTypeSetting() { return false; }
    @Override public long useUpItem(int index, long amount) {
        if (amount <= 0 || index < 0 || index >= SLOT_COUNT) return Math.max(0L, amount);
        int removed = (int) Math.min(amount, amounts[index]);
        amounts[index] -= removed;
        if (removed > 0) setChangedAndUpdate();
        return amount - removed;
    }
    @Override public long addItem(int index, long amount) {
        if (amount <= 0 || index < 0 || index >= SLOT_COUNT) return Math.max(0L, amount);
        int added = (int) Math.min(amount, CAPACITY - amounts[index]);
        if (added > 0) { amounts[index] += added; setChangedAndUpdate(); }
        return amount - Math.max(added, 0);
    }
    @Override public long setupType(int index, ItemStack stack, long amount) { return amount; }

    @Override public Component getDisplayName() { return Component.translatable("container.pneumoStorageMono"); }
    @Nullable @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) { return new PneumaticStorageMonoMenu(id, inventory, this); }

    public void loadFromPlacedStack(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null) return;
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            String itemKey = "slot" + slot;
            if (tag.contains(itemKey, Tag.TAG_COMPOUND)) filters.setStackInSlot(slot, ItemStack.of(tag.getCompound(itemKey)));
            amounts[slot] = Math.max(0, Math.min(CAPACITY, tag.getInt("amount" + slot)));
        }
        setChangedAndUpdate();
    }

    public ItemStack createDroppedStack(net.minecraft.world.item.Item item) {
        ItemStack stack = new ItemStack(item);
        CompoundTag tag = new CompoundTag();
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            ItemStack filter = filters.getStackInSlot(slot);
            if (!filter.isEmpty()) {
                tag.put("slot" + slot, filter.save(new CompoundTag()));
                tag.putInt("amount" + slot, amounts[slot]);
            }
        }
        if (!tag.isEmpty()) stack.setTag(tag);
        return stack;
    }

    public void clearForRemoval() {
        for (int slot = 0; slot < SLOT_COUNT; slot++) { filters.setStackInSlot(slot, ItemStack.EMPTY); amounts[slot] = 0; }
    }

    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag); tag.put(TAG_ITEMS, filters.serializeNBT()); tag.putIntArray(TAG_AMOUNTS, amounts);
    }
    @Override public void load(CompoundTag tag) {
        super.load(tag); if (tag.contains(TAG_ITEMS)) filters.deserializeNBT(tag.getCompound(TAG_ITEMS));
        int[] saved = tag.getIntArray(TAG_AMOUNTS);
        for (int slot = 0; slot < SLOT_COUNT; slot++) amounts[slot] = slot < saved.length ? Math.max(0, Math.min(CAPACITY, saved[slot])) : 0;
    }
    @Override public CompoundTag getClientSyncTag() {
        CompoundTag tag = super.getClientSyncTag(); tag.put(TAG_ITEMS, filters.serializeNBT()); tag.putIntArray(TAG_AMOUNTS, amounts); return tag;
    }
    @Override public void handleClientSyncTag(CompoundTag tag) { load(tag); }

    @Override
    public CompoundTag getSettings(Level level, BlockPos pos) {
        return PneumaticFilterSettings.copy(filters);
    }

    @Override
    public void pasteSettings(CompoundTag tag, int index, Level level, Player player, BlockPos pos) {
        PneumaticFilterSettings.paste(tag, index, SLOT_COUNT, (slot, pattern) -> {
            // As in the source inventory setter, occupied bulk stock fixes the item type.
            if (amounts[slot] == 0) filters.setStackInSlot(slot, pattern.copyWithCount(1));
        });
    }

    @Override public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER) return side == null ? itemCapability.cast() : LazyOptional.empty();
        return super.getCapability(cap, side);
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        itemCapability = LazyOptional.of(() -> filters);
    }

    @Override public void invalidateCaps() { super.invalidateCaps(); itemCapability.invalidate(); }

    private void setChangedAndUpdate() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }
}
