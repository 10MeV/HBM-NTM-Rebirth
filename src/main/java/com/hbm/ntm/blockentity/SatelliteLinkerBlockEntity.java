package com.hbm.ntm.blockentity;

import com.hbm.ntm.menu.SatelliteLinkerMenu;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.satellite.ISatelliteChip;
import com.hbm.ntm.satellite.SatelliteSavedData;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import java.util.List;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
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

public class SatelliteLinkerBlockEntity extends BlockEntity implements MenuProvider {
    public static final int SLOT_SOURCE = 0;
    public static final int SLOT_TARGET = 1;
    public static final int SLOT_RANDOMIZE = 2;
    public static final int SLOT_COUNT = 3;

    private static final String TAG_INVENTORY = "Inventory";
    private static final String TAG_CUSTOM_NAME = "name";
    private final ItemStackHandler items = new ItemStackHandler(SLOT_COUNT) {
        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            // TileEntityMachineSatLinker#isItemValidForSlot returns false for
            // all three slots for automation. Its ordinary container Slots
            // separately permit manual placement through the menu view.
            return false;
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private LazyOptional<IItemHandler> itemHandler = LazyOptional.of(() -> items);
    private LazyOptional<IItemHandler> topItems = com.hbm.ntm.util.MachineItemCapability.create(() -> new ExtractionOnlySideHandler(SLOT_SOURCE));
    private LazyOptional<IItemHandler> bottomItems = com.hbm.ntm.util.MachineItemCapability.create(() -> new ExtractionOnlySideHandler(SLOT_TARGET));
    private LazyOptional<IItemHandler> sideItems = com.hbm.ntm.util.MachineItemCapability.create(() -> new ExtractionOnlySideHandler(SLOT_RANDOMIZE));
    private String customName;

    public SatelliteLinkerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MACHINE_SATLINKER.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SatelliteLinkerBlockEntity linker) {
        if (level.isClientSide || !(level instanceof ServerLevel serverLevel)) {
            return;
        }

        boolean changed = false;
        ItemStack source = linker.items.getStackInSlot(SLOT_SOURCE);
        ItemStack target = linker.items.getStackInSlot(SLOT_TARGET);
        if (source.getItem() instanceof ISatelliteChip && target.getItem() instanceof ISatelliteChip) {
            // TileEntityMachineSatLinker unconditionally calls setFreqS on the
            // target after reading the source.  Besides copying a changed value,
            // that call materializes the target's legacy "freq" tag when both
            // chips currently report the default zero.  Do not skip this write
            // merely because the two numeric values compare equal.
            ItemStack before = target.copy();
            int sourceFrequency = ISatelliteChip.getFrequencyFromStack(source);
            ISatelliteChip.setFrequencyOnStack(target, sourceFrequency);
            if (!ItemStack.matches(target, before)) {
                changed = true;
            }
        }

        ItemStack randomize = linker.items.getStackInSlot(SLOT_RANDOMIZE);
        if (randomize.getItem() instanceof ISatelliteChip) {
            OptionalInt availableFrequency = SatelliteSavedData.get(serverLevel).randomAvailableFrequency(level.random);
            // The legacy linker does not read the randomizer stack before the
            // availability check.  A taken candidate therefore leaves a
            // tag-less chip untouched; an available candidate is written even
            // when it happens to equal the chip's current numeric frequency.
            if (availableFrequency.isPresent()) {
                ItemStack before = randomize.copy();
                ISatelliteChip.setFrequencyOnStack(randomize, availableFrequency.getAsInt());
                if (!ItemStack.matches(randomize, before)) {
                    changed = true;
                }
            }
        }

        if (changed) {
            linker.setChanged();
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    public ItemStackHandler getItems() {
        return items;
    }

    public List<ItemStack> getDrops() {
        return HbmInventoryMenuHelper.clearToDrops(items);
    }

    @Override
    public Component getDisplayName() {
        if (customName != null && !customName.isEmpty()) {
            return Component.literal(customName);
        }
        return Component.translatable("container.satLinker");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new SatelliteLinkerMenu(containerId, inventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        HbmInventoryMenuHelper.saveLegacyItemsToTag(tag, items);
        // TileEntityMachineSatLinker writes every non-null customName, while
        // hasCustomInventoryName separately decides that an empty value should
        // display the default title.
        if (customName != null) {
            tag.putString(TAG_CUSTOM_NAME, customName);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains(TAG_INVENTORY, Tag.TAG_COMPOUND)) {
            HbmInventoryMenuHelper.loadLegacyOrForgeItemsCompound(tag, TAG_INVENTORY, items);
        } else if (tag.contains(TAG_INVENTORY, Tag.TAG_LIST)) {
            HbmInventoryMenuHelper.loadLegacyItems(tag, TAG_INVENTORY, items);
        } else {
            HbmInventoryMenuHelper.loadLegacyOrForgeItems(tag, items);
        }
        customName = tag.getString(TAG_CUSTOM_NAME);
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        itemHandler = LazyOptional.of(() -> items);
        topItems = com.hbm.ntm.util.MachineItemCapability.create(() -> new ExtractionOnlySideHandler(SLOT_SOURCE));
        bottomItems = com.hbm.ntm.util.MachineItemCapability.create(() -> new ExtractionOnlySideHandler(SLOT_TARGET));
        sideItems = com.hbm.ntm.util.MachineItemCapability.create(() -> new ExtractionOnlySideHandler(SLOT_RANDOMIZE));
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        itemHandler.invalidate();
        topItems.invalidate();
        bottomItems.invalidate();
        sideItems.invalidate();
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.ITEM_HANDLER) {
            // TileEntityMachineSatLinker exposes top {0}, bottom {1}, sides
            // {2}; insertion is always false, extraction is always true.
            if (side == null) return itemHandler.cast();
            if (side == Direction.UP) return topItems.cast();
            return side == Direction.DOWN ? bottomItems.cast() : sideItems.cast();
        }
        return super.getCapability(capability, side);
    }

    private final class ExtractionOnlySideHandler implements IItemHandler {
        private final int mappedSlot;

        private ExtractionOnlySideHandler(int mappedSlot) {
            this.mappedSlot = mappedSlot;
        }

        @Override
        public int getSlots() { return 1; }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            return slot == 0 ? items.getStackInSlot(mappedSlot) : ItemStack.EMPTY;
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return stack;
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            return !isRemoved() && slot == 0 ? items.extractItem(mappedSlot, amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) { return slot == 0 ? items.getSlotLimit(mappedSlot) : 0; }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) { return false; }
    }

}
