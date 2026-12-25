package com.hbm.ntm.blockentity;

import com.hbm.ntm.energy.HbmEnergySideMode;
import com.hbm.ntm.energy.HbmEnergyStorage;
import com.hbm.ntm.energy.HbmEnergyUtil;
import com.hbm.ntm.menu.MicrowaveMenu;
import com.hbm.ntm.network.HbmLegacyButtonReceiver;
import com.hbm.ntm.recipe.StackRecipeCache;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import com.hbm.ntm.util.LegacyPatternMatcher;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class MicrowaveBlockEntity extends HbmEnergyBlockEntity implements com.hbm.ntm.energy.HbmEnergyReceiver, MenuProvider, HbmLegacyButtonReceiver {
    public static final int SLOT_INPUT = 0;
    public static final int SLOT_OUTPUT = 1;
    public static final int SLOT_BATTERY = 2;
    public static final int SLOT_COUNT = 3;
    public static final int CONTROL_SPEED_UP = 0;
    public static final int CONTROL_SPEED_DOWN = 1;
    public static final long MAX_POWER = 50_000L;
    public static final int CONSUMPTION = 50;
    public static final int MAX_TIME = 300;

    private final ItemStackHandler items = new ItemStackHandler(SLOT_COUNT) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return switch (slot) {
                case SLOT_INPUT -> hasSmeltingOutput(stack);
                default -> false;
            };
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return isItemValid(slot, stack) ? super.insertItem(slot, stack, simulate) : stack;
        }
    };
    private LazyOptional<IItemHandler> menuItemHandler = LazyOptional.of(MenuItemHandler::new);
    private LazyOptional<IItemHandler> automationInputHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> new SidedItemHandler(false));
    private LazyOptional<IItemHandler> automationOutputHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> new SidedItemHandler(true));
    private int time;
    private int speed;

    public MicrowaveBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MICROWAVE.get(), pos, state, new HbmEnergyStorage(MAX_POWER, MAX_POWER, 0L));
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, MicrowaveBlockEntity microwave) {
        if (level.isClientSide) {
            return;
        }
        int oldTime = microwave.time;
        int oldSpeed = microwave.speed;
        long oldPower = microwave.energy.getPower();
        microwave.subscribeEnergyReceiverToAllSides();
        HbmEnergyUtil.chargeStorageFromItem(microwave.items.getStackInSlot(SLOT_BATTERY), microwave.energy,
                microwave.energy.getReceiverSpeed());

        ItemStack output = microwave.getFoodSmeltingOutput(microwave.items.getStackInSlot(SLOT_INPUT));
        boolean canProcess = microwave.canFitOutput(output);
        if (canProcess && microwave.speed > 0 && microwave.energy.getPower() >= CONSUMPTION) {
            if (microwave.speed >= 5) {
                // TileEntityMicrowave calls World#func_147480_a directly.
                // BlockMachineBase#breakBlock then drops the complete legacy
                // inventory before the explosion; it does not silently burn
                // the input stack or clear the battery first.
                level.removeBlock(pos, false);
                com.hbm.ntm.explosion.vnt.WeaponExplosionUtil.smooth(level,
                        pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                        5.0F, null, 50.0F, 1.0D, false).explode();
                return;
            }
            if (microwave.time >= MAX_TIME) {
                ItemStack existing = microwave.items.getStackInSlot(SLOT_OUTPUT);
                if (existing.isEmpty()) microwave.items.setStackInSlot(SLOT_OUTPUT, output.copy());
                else existing.grow(output.getCount());
                microwave.items.extractItem(SLOT_INPUT, 1, false);
                microwave.time = 0;
                output = microwave.getFoodSmeltingOutput(microwave.items.getStackInSlot(SLOT_INPUT));
                canProcess = microwave.canFitOutput(output);
            }
            if (!canProcess) {
                microwave.networkPackNT(50);
                microwave.setChanged();
                level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
                return;
            }
            microwave.energy.setPower(microwave.energy.getPower() - CONSUMPTION);
            microwave.time += microwave.speed * 2;
        }

        // TileEntityMicrowave broadcasts its renderer state to a 50-block legacy range.
        microwave.networkPackNT(50);
        if (oldTime != microwave.time || oldSpeed != microwave.speed || oldPower != microwave.energy.getPower()) {
            microwave.setChanged();
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    public ItemStackHandler getItems() {
        return items;
    }

    private boolean canFitOutput(ItemStack output) {
        if (output.isEmpty()) return false;
        ItemStack existing = items.getStackInSlot(SLOT_OUTPUT);
        return existing.isEmpty() || LegacyPatternMatcher.matchesLegacyExact(existing, output)
                && existing.getCount() + output.getCount() <= output.getMaxStackSize();
    }

    public IItemHandler getMenuItems() {
        return menuItemHandler.orElse(items);
    }

    public long getPower() {
        return energy.getPower();
    }

    public long getMaxPower() {
        return energy.getMaxPower();
    }

    public int getTime() {
        return time;
    }

    public int getSpeed() {
        return speed;
    }

    public int getTimeScaled(int width) {
        return time * width / MAX_TIME;
    }

    public int getPowerScaled(int height) {
        return energy.getMaxPower() <= 0L ? 0 : (int) (energy.getPower() * height / energy.getMaxPower());
    }

    public List<ItemStack> getDrops() {
        return HbmInventoryMenuHelper.clearToDrops(items);
    }

    private boolean hasSmeltingOutput(ItemStack input) {
        if (level == null || input.isEmpty()) {
            return false;
        }
        return StackRecipeCache.singleSmelting(level, input)
                .map(recipe -> recipe.getResultItem(level.registryAccess()))
                .map(stack -> stack.copy())
                .filter(stack -> !stack.isEmpty())
                .isPresent();
    }

    private ItemStack getFoodSmeltingOutput(ItemStack input) {
        if (level == null || input.isEmpty()) {
            return ItemStack.EMPTY;
        }
        return StackRecipeCache.singleSmelting(level, input)
                .map(recipe -> recipe.getResultItem(level.registryAccess()))
                .map(stack -> stack.copy())
                .filter(output -> !output.isEmpty() && (input.getItem().isEdible() || output.getItem().isEdible()))
                .orElse(ItemStack.EMPTY);
    }

    @Override
    protected HbmEnergySideMode getEnergySideMode(@Nullable net.minecraft.core.Direction side) {
        return HbmEnergySideMode.INPUT;
    }

    @Override
    protected boolean isEnergyPortKeepalive() {
        // TileEntityMicrowave retries all six adjacent Energy Mk2 receivers on
        // every legacy server tick before it processes its food inventory.
        return true;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.microwave");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new MicrowaveMenu(containerId, inventory, this);
    }

    @Override
    public boolean canReceiveLegacyButton(ServerPlayer player, int value, int id) {
        return id == CONTROL_SPEED_DOWN || id == CONTROL_SPEED_UP;
    }

    @Override
    public void handleLegacyButton(ServerPlayer player, int value, int id) {
        if (id == CONTROL_SPEED_UP) {
            speed = Math.min(5, speed + 1);
        } else if (id == CONTROL_SPEED_DOWN) {
            speed = Math.max(0, speed - 1);
        }
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        HbmInventoryMenuHelper.saveLegacyItemsCompoundToTag(tag, "Inventory", items);
        tag.putLong("power", energy.getPower());
        tag.putInt("speed", speed);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("power")) {
            energy.setPower(tag.getLong("power"));
        } else if (!tag.contains("Energy") && tag.contains("powerTime")) {
            energy.setPower(tag.getLong("powerTime"));
        }
        HbmInventoryMenuHelper.loadLegacyOrForgeItemsCompound(tag, "Inventory", items);
        time = tag.getInt("cookTime");
        speed = Math.max(0, Math.min(5, tag.getInt("speed")));
    }

    @Override
    public CompoundTag getClientSyncTag() {
        CompoundTag tag = new CompoundTag();
        // TileEntityMicrowave#serialize sends power, time and speed.  The first
        // vanilla chunk snapshot must carry the same renderer-facing state: the
        // microwave plate uses both time and speed before the next NT packet.
        tag.putLong("power", energy.getPower());
        tag.putInt("cookTime", time);
        tag.putInt("speed", speed);
        return tag;
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        // Like the legacy runtime packet, this is state only. Inventory arrives
        // through the open container; persistent load would erase those slots
        // because this tag deliberately has no Inventory compound.
        super.handleClientSyncTag(tag);
        if (tag.contains("power")) energy.setPower(tag.getLong("power"));
        if (tag.contains("cookTime")) time = tag.getInt("cookTime");
        if (tag.contains("speed")) speed = Math.max(0, Math.min(5, tag.getInt("speed")));
    }

    @Override
    public CompoundTag getUpdateTag() {
        return getClientSyncTag();
}

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket packet) {
        handleClientSyncTag(packet.getTag());
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        handleClientSyncTag(tag);
    }

    @Override
    public void serializeLegacyBufPacket(FriendlyByteBuf data) {
        // TileEntityMicrowave#serialize: LoadedBase, power, time, speed.
        writeLegacyLoadedTileBinary(data);
        data.writeLong(energy.getPower());
        data.writeInt(time);
        data.writeInt(speed);
    }

    @Override
    public void deserializeLegacyBufPacket(FriendlyByteBuf data) {
        readLegacyLoadedTileBinary(data);
        energy.setPower(data.readLong());
        time = data.readInt();
        speed = Math.max(0, Math.min(5, data.readInt()));
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        menuItemHandler = LazyOptional.of(MenuItemHandler::new);
        automationInputHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> new SidedItemHandler(false));
        automationOutputHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> new SidedItemHandler(true));
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        menuItemHandler.invalidate();
        automationInputHandler.invalidate();
        automationOutputHandler.invalidate();
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.ITEM_HANDLER) {
            if (side == null) {
                return menuItemHandler.cast();
            }
            return side == Direction.DOWN ? automationOutputHandler.cast() : automationInputHandler.cast();
        }
        return super.getCapability(capability, side);
    }

    private final class SidedItemHandler implements IItemHandler {
        private final boolean output;

        private SidedItemHandler(boolean output) {
            this.output = output;
        }

        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            return slot == 0 ? items.getStackInSlot(output ? SLOT_OUTPUT : SLOT_INPUT) : ItemStack.EMPTY;
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return isLoaded() && slot == 0 && !output ? items.insertItem(SLOT_INPUT, stack, simulate) : stack;
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            return isLoaded() && slot == 0 && output ? items.extractItem(SLOT_OUTPUT, amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot == 0 ? items.getSlotLimit(output ? SLOT_OUTPUT : SLOT_INPUT) : 0;
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return isLoaded() && slot == 0 && !output && items.isItemValid(SLOT_INPUT, stack);
        }
    }

    private final class MenuItemHandler implements IItemHandlerModifiable {
        @Override
        public int getSlots() {
            return SLOT_COUNT;
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            return slot >= 0 && slot < SLOT_COUNT ? items.getStackInSlot(slot) : ItemStack.EMPTY;
        }

        @Override
        public void setStackInSlot(int slot, @NotNull ItemStack stack) {
            if (slot >= 0 && slot < SLOT_COUNT) {
                // SlotItemHandler#set uses this path for the initial and live
                // container sync. Legacy Slot#putStack likewise wrote directly
                // through TileEntityMachineBase#setInventorySlotContents.
                items.setStackInSlot(slot, stack);
            }
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            if (slot != SLOT_INPUT && slot != SLOT_BATTERY) {
                return stack;
            }
            ItemStack existing = items.getStackInSlot(slot);
            int limit = Math.min(items.getSlotLimit(slot), stack.getMaxStackSize());
            if (!existing.isEmpty()) {
                if (!ItemHandlerHelper.canItemStacksStack(existing, stack)) {
                    return stack;
                }
                limit -= existing.getCount();
            }
            if (limit <= 0) {
                return stack;
            }
            int transferred = Math.min(limit, stack.getCount());
            if (!simulate) {
                if (existing.isEmpty()) {
                    items.setStackInSlot(slot, ItemHandlerHelper.copyStackWithSize(stack, transferred));
                } else {
                    ItemStack merged = existing.copy();
                    merged.grow(transferred);
                    items.setStackInSlot(slot, merged);
                }
            }
            return ItemHandlerHelper.copyStackWithSize(stack, stack.getCount() - transferred);
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            return slot >= 0 && slot < SLOT_COUNT ? items.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot >= 0 && slot < SLOT_COUNT ? items.getSlotLimit(slot) : 0;
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return slot == SLOT_INPUT || slot == SLOT_BATTERY;
        }
    }
}
