package com.hbm.ntm.blockentity;

import com.hbm.ntm.menu.FunnelMenu;
import com.hbm.ntm.network.HbmLegacyButtonReceiver;
import com.hbm.ntm.network.HbmTileSyncable;
import com.hbm.ntm.recipe.UniformCrafting;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import com.hbm.ntm.util.HbmItemStackUtil;
import com.hbm.ntm.util.LegacyPatternMatcher;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class FunnelBlockEntity extends BlockEntity implements MenuProvider, HbmLegacyButtonReceiver, HbmTileSyncable {
    public static final int SLOT_INPUT_START = 0;
    public static final int SLOT_INPUT_END = 8;
    public static final int SLOT_OUTPUT_START = 9;
    public static final int SLOT_OUTPUT_END = 17;
    public static final int SLOT_COUNT = 18;
    public static final int MODE_ALL = 0;
    public static final int MODE_3X3 = 1;
    public static final int MODE_2X2 = 2;
    public static final int INPUT_MERGE_INTERVAL = 20;

    private int occupiedInputs;
    private boolean mergePending;
    private int mergeCooldown;

    private final ItemStackHandler items = new ItemStackHandler(SLOT_COUNT) {
        @Override
        protected void onContentsChanged(int slot) {
            if (slot <= SLOT_INPUT_END) {
                if (getStackInSlot(slot).isEmpty()) occupiedInputs &= ~(1 << slot);
                else occupiedInputs |= 1 << slot;
                requestInputMerge();
            }
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return slot >= SLOT_INPUT_START && slot <= SLOT_INPUT_END && canInsertInput(slot, stack);
        }
    };
    private LazyOptional<IItemHandler> internalItemHandler = LazyOptional.of(() -> items);
    private LazyOptional<IItemHandler> topItemHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> new SidedItemHandler(Direction.UP));
    private LazyOptional<IItemHandler> bottomItemHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> new SidedItemHandler(Direction.DOWN));
    private LazyOptional<IItemHandler> sideItemHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> new SidedItemHandler(Direction.NORTH));
    private int mode;

    public FunnelBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FUNNEL.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FunnelBlockEntity funnel) {
        if (level.isClientSide) {
            return;
        }
        funnel.mergeInputsIfNeeded();
        boolean changed = false;
        for (int slot = SLOT_INPUT_START; slot <= SLOT_INPUT_END; slot++) {
            changed |= funnel.processSlot(slot);
        }
        if (changed) {
            funnel.setChanged();
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    public ItemStackHandler getItems() {
        return items;
    }

    public int getMode() {
        return mode;
    }

    public List<ItemStack> getDrops() {
        return HbmInventoryMenuHelper.clearToDrops(items);
    }

    public void requestInputMerge() {
        mergePending = Integer.bitCount(occupiedInputs) > 1;
    }

    private void mergeInputsIfNeeded() {
        if (mergeCooldown > 0) mergeCooldown--;
        if (!mergePending || mergeCooldown > 0) return;
        mergeCooldown = INPUT_MERGE_INTERVAL;

        // One bit per input. Group only occupied slots, without allocating a map or copying NBT.
        int remaining = occupiedInputs;
        while (Integer.bitCount(remaining) > 1) {
            int first = Integer.numberOfTrailingZeros(remaining);
            remaining &= ~(1 << first);
            ItemStack sample = items.getStackInSlot(first);
            if (!sample.isStackable()) continue;
            int limit = Math.min(items.getSlotLimit(first), sample.getMaxStackSize());
            if (sample.getCount() >= limit) continue;
            int group = 1 << first;
            int total = sample.getCount();
            for (int bits = remaining; bits != 0; bits &= bits - 1) {
                int slot = Integer.numberOfTrailingZeros(bits);
                ItemStack stack = items.getStackInSlot(slot);
                if (stack.getCount() < limit && HbmItemStackUtil.areStacksCompatible(sample, stack)) {
                    group |= 1 << slot;
                    total += stack.getCount();
                }
            }
            if (Integer.bitCount(group) > 1) {
                remaining &= ~group;
                mergeGroup(group, sample, Math.min(total, limit), limit);
            }
        }
        // Our own writes are already accounted for. Processing may leave new fragments.
        mergePending = false;
    }

    private void mergeGroup(int group, ItemStack sample, int combined, int limit) {
        // The same cached lookup serves every lane in the group. In automatic mode
        // four to eight items can still be fragments of a nine-only recipe.
        ItemStack nine = mode != MODE_2X2 && combined >= 9 ? craftCompression(sample, 3) : ItemStack.EMPTY;
        ItemStack four = mode != MODE_3X3 && combined >= 4 ? craftCompression(sample, 2) : ItemStack.EMPTY;
        int batch = Integer.MAX_VALUE;
        if (mode == MODE_2X2 || !four.isEmpty()) batch = 4;
        else if (mode == MODE_3X3 || !nine.isEmpty()) batch = 9;
        ItemStack product = nine.isEmpty() ? four : nine;
        int fragments = 0;
        int ready = 0;
        for (int bits = group; bits != 0; bits &= bits - 1) {
            int slot = Integer.numberOfTrailingZeros(bits);
            if (items.getStackInSlot(slot).getCount() < batch) fragments |= 1 << slot;
            int output = slot + SLOT_OUTPUT_START;
            if (items.getStackInSlot(output).isEmpty() || (!product.isEmpty() && canMergeIntoSlot(output, product))) {
                ready |= 1 << slot;
            }
        }
        while (fragments != 0 && Integer.bitCount(group) > 1) {
            // Never take a complete batch from another lane. Prefer a compatible output
            // and top up an existing batch before opening another lane.
            int targets = (group & ready) != 0 ? group & ready : group;
            if ((targets & ~fragments) != 0) targets &= ~fragments;
            int target = Integer.numberOfTrailingZeros(targets);
            group &= ~(1 << target);
            fragments &= group;
            ItemStack current = items.getStackInSlot(target);
            int count = current.getCount();
            for (int bits = fragments; bits != 0 && count < limit; bits &= bits - 1) {
                int from = Integer.numberOfTrailingZeros(bits);
                ItemStack donor = items.getStackInSlot(from);
                int moved = Math.min(limit - count, donor.getCount());
                count += moved;
                items.setStackInSlot(from, moved == donor.getCount() ? ItemStack.EMPTY
                        : donor.copyWithCount(donor.getCount() - moved));
            }
            if (count != current.getCount()) items.setStackInSlot(target, current.copyWithCount(count));
            group &= occupiedInputs;
            fragments &= group;
        }
    }

    private boolean outputFull(int inputSlot) {
        int slot = inputSlot + SLOT_OUTPUT_START;
        ItemStack output = items.getStackInSlot(slot);
        return !output.isEmpty() && output.getCount() >= Math.min(items.getSlotLimit(slot), output.getMaxStackSize());
    }

    private boolean processSlot(int slot) {
        ItemStack input = items.getStackInSlot(slot);
        if (input.getCount() < 4) return false;
        int outputSlot = slot + SLOT_OUTPUT_START;
        ItemStack existing = items.getStackInSlot(outputSlot);
        if (existing.getCount() >= items.getSlotLimit(outputSlot)) return false;
        int count = 9;
        ItemStack output = (mode == MODE_ALL || mode == MODE_3X3) && input.getCount() >= count
                ? craftCompression(input, 3) : ItemStack.EMPTY;
        // The source chooses the recipe before testing its output space. A blocked
        // nine-item result must not consume four inputs for an alternative recipe.
        if (output.isEmpty()) {
            count = 4;
            output = (mode == MODE_ALL || mode == MODE_2X2) && input.getCount() >= count
                    ? craftCompression(input, 2) : ItemStack.EMPTY;
        }
        if (output.isEmpty() || !canMergeIntoSlot(outputSlot, output)) {
            return false;
        }
        ItemStack merged = existing.isEmpty() ? output.copy() : existing.copy();
        if (!existing.isEmpty()) {
            merged.grow(output.getCount());
        }
        items.setStackInSlot(outputSlot, merged);
        items.extractItem(slot, count, false);
        return true;
    }

    private boolean canInsertInput(int slot, ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (!items.getStackInSlot(slot).isEmpty()) {
            return true;
        }
        // Slot-based automation probes empty slots in order. Let it reach an existing
        // partial stack first, without redirecting or modifying a simulated offer.
        for (int bits = occupiedInputs; bits != 0; bits &= bits - 1) {
            int other = Integer.numberOfTrailingZeros(bits);
            ItemStack existing = items.getStackInSlot(other);
            if (HbmItemStackUtil.areStacksCompatible(existing, stack) && existing.isStackable()
                    && existing.getCount() < Math.min(items.getSlotLimit(other), existing.getMaxStackSize())
                    && !outputFull(other)) {
                return false;
            }
        }
        return !craftCompression(stack, 3).isEmpty() || !craftCompression(stack, 2).isEmpty();
    }

    private boolean canMergeIntoSlot(int slot, ItemStack stack) {
        ItemStack existing = items.getStackInSlot(slot);
        return existing.isEmpty()
                || (LegacyPatternMatcher.matchesLegacyExact(existing, stack)
                && existing.getCount() + stack.getCount() <= stack.getMaxStackSize());
    }

    private ItemStack craftCompression(ItemStack input, int size) {
        return level == null || input.isEmpty() ? ItemStack.EMPTY : UniformCrafting.result(level, input, size);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.machineFunnel");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new FunnelMenu(containerId, inventory, this);
    }

    @Override
    public void handleLegacyButton(ServerPlayer player, int value, int id) {
        mode = (mode + 1) % 3;
        requestInputMerge();
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        HbmInventoryMenuHelper.saveLegacyItemsCompoundToTag(tag, "Inventory", items);
        tag.putInt("mode", mode);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        HbmInventoryMenuHelper.loadLegacyOrForgeItemsCompound(tag, "Inventory", items);
        mode = Math.floorMod(tag.getInt("mode"), 3);
        // Forge deserialization can replace the handler contents without per-slot callbacks.
        occupiedInputs = 0;
        for (int slot = SLOT_INPUT_START; slot <= SLOT_INPUT_END; slot++) {
            if (!items.getStackInSlot(slot).isEmpty()) occupiedInputs |= 1 << slot;
        }
        requestInputMerge();
    }

    @Override
    public CompoundTag getUpdateTag() {
        return getClientSyncTag();
    }

    @Override
    public CompoundTag getClientSyncTag() {
        CompoundTag tag = new CompoundTag();
        // TileEntityMachineFunnel#serialize contains only this runtime mode;
        // inventories continue to use the menu slot synchronization path.
        tag.putInt("mode", mode);
        return tag;
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        readClientSyncTag(tag);
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket packet) {
        CompoundTag tag = packet.getTag();
        if (tag != null) {
            readClientSyncTag(tag);
        }
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        readClientSyncTag(tag);
    }

    private void readClientSyncTag(CompoundTag tag) {
        if (tag.contains("mode")) {
            mode = Math.floorMod(tag.getInt("mode"), 3);
        }
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        internalItemHandler = LazyOptional.of(() -> items);
        topItemHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> new SidedItemHandler(Direction.UP));
        bottomItemHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> new SidedItemHandler(Direction.DOWN));
        sideItemHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> new SidedItemHandler(Direction.NORTH));
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        internalItemHandler.invalidate();
        topItemHandler.invalidate();
        bottomItemHandler.invalidate();
        sideItemHandler.invalidate();
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.ITEM_HANDLER) {
            if (side == null) {
                return internalItemHandler.cast();
            }
            if (side == Direction.UP) {
                return topItemHandler.cast();
            }
            return side == Direction.DOWN ? bottomItemHandler.cast() : sideItemHandler.cast();
        }
        return super.getCapability(capability, side);
    }

    private final class AccessibleItemHandler implements IItemHandler {
        @Override
        public int getSlots() {
            return SLOT_COUNT;
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            return valid(slot) ? items.getStackInSlot(slot) : ItemStack.EMPTY;
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return valid(slot) && slot <= SLOT_INPUT_END ? items.insertItem(slot, stack, simulate) : stack;
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            return valid(slot) ? items.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return valid(slot) ? items.getSlotLimit(slot) : 0;
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return valid(slot) && items.isItemValid(slot, stack);
        }

        private boolean valid(int slot) {
            return slot >= 0 && slot < SLOT_COUNT;
        }
    }

    private final class SidedItemHandler implements IItemHandler {
        private final Direction side;

        private SidedItemHandler(Direction side) {
            this.side = side;
        }

        @Override
        public int getSlots() {
            return side == Direction.DOWN ? 9 : 9;
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            int mapped = mapSlot(slot);
            return mapped >= 0 ? items.getStackInSlot(mapped) : ItemStack.EMPTY;
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            int mapped = mapSlot(slot);
            return !isRemoved() && mapped >= SLOT_INPUT_START && mapped <= SLOT_INPUT_END
                    ? items.insertItem(mapped, stack, simulate)
                    : stack;
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            int mapped = mapSlot(slot);
            if (isRemoved() || mapped < 0) {
                return ItemStack.EMPTY;
            }
            if (side == Direction.DOWN && mapped >= SLOT_OUTPUT_START) {
                return items.extractItem(mapped, amount, simulate);
            }
            // Inputs are an insertion surface only.  The previous horizontal
            // branch made every side-facing funnel expose its raw input grid
            // to extraction-capable pipes, which could drain ingredients
            // before compression.  Output extraction is reserved for the
            // legacy bottom side above.
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            int mapped = mapSlot(slot);
            return mapped >= 0 ? items.getSlotLimit(mapped) : 0;
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            int mapped = mapSlot(slot);
            return !isRemoved() && mapped >= SLOT_INPUT_START && mapped <= SLOT_INPUT_END && items.isItemValid(mapped, stack);
        }

        private int mapSlot(int slot) {
            if (slot < 0 || slot >= 9) {
                return -1;
            }
            return side == Direction.DOWN ? SLOT_OUTPUT_START + slot : SLOT_INPUT_START + slot;
        }
    }
}
