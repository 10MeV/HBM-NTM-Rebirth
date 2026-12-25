package com.hbm.ntm.blockentity;

import com.hbm.ntm.energy.IBatteryItem;
import com.hbm.ntm.energy.HbmEnergySideMode;
import com.hbm.ntm.energy.HbmEnergyStorage;
import com.hbm.ntm.energy.HbmEnergyUtil;
import com.hbm.ntm.item.ShredderBladeItem;
import com.hbm.ntm.menu.ShredderMenu;
import com.hbm.ntm.recipe.ItemProcessingRecipe;
import com.hbm.ntm.recipe.ItemProcessingRecipeRuntime;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.sound.LegacySoundPlayer;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import com.hbm.ntm.util.HbmInventoryUtil;
import com.hbm.ntm.util.LegacyPatternMatcher;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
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
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class ShredderBlockEntity extends HbmEnergyBlockEntity
        implements com.hbm.ntm.energy.HbmEnergyReceiver, MenuProvider {
    private static final String TAG_ITEMS = "items";
    private static final String TAG_INVENTORY = "Inventory";
    private static final String TAG_POWER = "powerTime";
    private static final String TAG_NAME = "name";

    public static final long MAX_POWER = 10_000L;
    public static final int PROCESSING_SPEED = 60;
    public static final int INPUT_BALANCE_INTERVAL = 20;
    private static final long CONSUMPTION = 5L;

    public static final int SLOT_INPUT_START = 0;
    public static final int SLOT_INPUT_END = 8;
    public static final int SLOT_OUTPUT_START = 9;
    public static final int SLOT_OUTPUT_END = 26;
    public static final int SLOT_BLADE_LEFT = 27;
    public static final int SLOT_BLADE_RIGHT = 28;
    public static final int SLOT_BATTERY = 29;
    public static final int SLOT_COUNT = 30;

    private final ItemStackHandler items = new ItemStackHandler(SLOT_COUNT) {
        @Override
        protected void onContentsChanged(int slot) {
            if (slot >= SLOT_INPUT_START && slot <= SLOT_INPUT_END) {
                requestInputBalance();
            }
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            if (slot >= SLOT_INPUT_START && slot <= SLOT_INPUT_END) {
                return !(stack.getItem() instanceof ShredderBladeItem)
                        && findInputRecipe(slot, stack, false) != null;
            }
            if (slot == SLOT_BATTERY) {
                return isLegacyBattery(stack);
            }
            if (slot == SLOT_BLADE_LEFT || slot == SLOT_BLADE_RIGHT) {
                return stack.getItem() instanceof ShredderBladeItem;
            }
            return false;
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return isItemValid(slot, stack) ? super.insertItem(slot, stack, simulate) : stack;
        }
    };

    private LazyOptional<IItemHandler> itemHandler = LazyOptional.of(() -> items);
    private LazyOptional<IItemHandler> automationItems = com.hbm.ntm.util.MachineItemCapability.create(AccessibleItemHandler::new);
    private int progress;
    private int processingTime = PROCESSING_SPEED;
    private int soundCycle;
    private String customName;
    private boolean inputBalancePending = true;
    private int inputBalanceCooldown;
    private boolean consumingInputs;

    public ShredderBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MACHINE_SHREDDER.get(), pos, state,
                new HbmEnergyStorage(MAX_POWER, MAX_POWER, 0L));
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ShredderBlockEntity shredder) {
        if (level.isClientSide) {
            return;
        }

        shredder.balanceInputsIfNeeded();
        long oldPower = shredder.energy.getPower();
        int oldProgress = shredder.progress;
        int duration = shredder.bladeProcessingTime();
        if (duration != shredder.processingTime) {
            shredder.progress = shredder.progress * duration / shredder.processingTime;
            shredder.processingTime = duration;
        }
        shredder.subscribeEnergyReceiverToAllSides();
        HbmEnergyUtil.chargeStorageFromItem(shredder.items.getStackInSlot(SLOT_BATTERY), shredder.energy,
                shredder.energy.getReceiverSpeed());

        if (shredder.progress == 0) {
            shredder.soundCycle = 0;
        }
        if (shredder.energy.getPower() > 0L && shredder.canProcess()) {
            shredder.progress++;
            shredder.energy.setPower(Math.max(0L, shredder.energy.getPower() - CONSUMPTION));
            if (shredder.progress >= shredder.processingTime) {
                shredder.damageBlade(SLOT_BLADE_LEFT);
                shredder.damageBlade(SLOT_BLADE_RIGHT);
                shredder.progress = 0;
                shredder.processItems();
            }
            if (shredder.soundCycle == 0) {
                LegacySoundPlayer.playSoundEffect(level, pos.getX(), pos.getY(), pos.getZ(),
                        "minecraft:entity.minecart.riding", shredder.getVolume(1.0F), 0.75F);
            }
            shredder.soundCycle = (shredder.soundCycle + 1) % 50;
        } else {
            shredder.progress = 0;
        }

        shredder.networkPackNT(50);
        if (oldPower != shredder.energy.getPower() || oldProgress != shredder.progress) {
            shredder.setChanged();
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    public ItemStackHandler getItems() {
        return items;
    }

    public void requestInputBalance() {
        if (!consumingInputs) inputBalancePending = true;
    }

    private void balanceInputsIfNeeded() {
        if (inputBalanceCooldown > 0) inputBalanceCooldown--;
        if (!inputBalancePending || inputBalanceCooldown > 0) return;
        // Requests accumulate without resetting this interval, even under continuous delivery.
        inputBalanceCooldown = INPUT_BALANCE_INTERVAL;
        int visited = 0;
        int[] slots = null;
        int[] counts = null;
        for (int seed = SLOT_INPUT_START; seed <= SLOT_INPUT_END; seed++) {
            ItemStack sample = items.getStackInSlot(seed);
            if ((visited & (1 << seed)) != 0 || sample.isEmpty()) continue;
            int limit = Math.min(items.getSlotLimit(seed), sample.getMaxStackSize());
            ItemProcessingRecipe recipe = findInputRecipe(seed, sample, false);
            if (recipe == null) continue;
            int batchSize = recipe.input().count();
            if (slots == null) {
                slots = new int[SLOT_INPUT_END - SLOT_INPUT_START + 1];
                counts = new int[slots.length];
            }
            int size = 0;
            int total = 0;
            boolean oversized = false;
            // Keep existing stacks first so sparse inventories do not shuffle every cycle.
            // Unlike legacy insertion priority, moving stacks must preserve their full NBT.
            for (int slot = SLOT_INPUT_START; slot <= SLOT_INPUT_END; slot++) {
                ItemStack stack = items.getStackInSlot(slot);
                if (!stack.isEmpty() && ItemStack.isSameItemSameTags(sample, stack)) {
                    visited |= 1 << slot;
                    slots[size++] = slot;
                    total += stack.getCount();
                    oversized |= stack.getCount() > limit;
                }
            }
            // Preserve stored oversized batches and their existing recipe-selection contract.
            if (oversized) continue;
            for (int slot = SLOT_INPUT_START; slot <= SLOT_INPUT_END; slot++) {
                if (items.getStackInSlot(slot).isEmpty()) slots[size++] = slot;
            }
            int batches = Math.min(total / batchSize, (limit / batchSize) * size);
            int remainder = total - batches * batchSize;
            for (int index = 0; index < size; index++) {
                counts[index] = (batches / size + (index < batches % size ? 1 : 0)) * batchSize;
                int extra = Math.min(remainder, limit - counts[index]);
                counts[index] += extra;
                remainder -= extra;
            }
            for (int index = 0; index < size; index++) {
                int slot = slots[index];
                if (counts[index] > 0) visited |= 1 << slot;
                if (items.getStackInSlot(slot).getCount() != counts[index]) {
                    items.setStackInSlot(slot, counts[index] == 0 ? ItemStack.EMPTY : sample.copyWithCount(counts[index]));
                }
            }
        }
        // All changes above belong to this pass; do not schedule ourselves again.
        inputBalancePending = false;
    }

    public int getProgress() {
        return progress;
    }

    public int getProgressScaled(int width) {
        return progress * width / processingTime;
    }

    public int getProcessingTime() {
        return processingTime;
    }

    private int bladeProcessingTime() {
        ItemStack left = items.getStackInSlot(SLOT_BLADE_LEFT);
        ItemStack right = items.getStackInSlot(SLOT_BLADE_RIGHT);
        if (!(left.getItem() instanceof ShredderBladeItem leftBlade)
                || !(right.getItem() instanceof ShredderBladeItem rightBlade)) return PROCESSING_SPEED;
        int speed = Math.min(leftBlade.speedMultiplier(), rightBlade.speedMultiplier());
        // Whole ticks, rounded up so the configured speed is never exceeded.
        return (PROCESSING_SPEED + speed - 1) / speed;
    }

    public int getPowerScaled(int height) {
        return energy.getMaxPower() <= 0L ? 0 : (int) (energy.getPower() * height / energy.getMaxPower());
    }

    public int getGearLeft() {
        return bladeState(SLOT_BLADE_LEFT);
    }

    public int getGearRight() {
        return bladeState(SLOT_BLADE_RIGHT);
    }

    public boolean bladesBrokenOrMissing() {
        return getGearLeft() == 0 || getGearLeft() == 3 || getGearRight() == 0 || getGearRight() == 3;
    }

    public List<ItemStack> getDrops() {
        return HbmInventoryMenuHelper.clearToDrops(items);
    }

    @Override
    protected HbmEnergySideMode getEnergySideMode(@Nullable Direction side) {
        return HbmEnergySideMode.INPUT;
    }

    @Override
    protected boolean isEnergyPortKeepalive() {
        // TileEntityMachineShredder#updateConnections retries all adjacent
        // Energy Mk2 receivers on every legacy server tick.
        return true;
    }

    @Override
    public Component getDisplayName() {
        if (customName != null && !customName.isBlank()) {
            return Component.literal(customName);
        }
        return Component.translatable("container.machineShredder");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new ShredderMenu(containerId, inventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        HbmInventoryMenuHelper.saveLegacyItemsToTag(tag, TAG_ITEMS, items);
        tag.putLong(TAG_POWER, energy.getPower());
        if (customName != null && !customName.isBlank()) {
            tag.putString(TAG_NAME, customName);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        loadInventory(tag);
        requestInputBalance();
        if (tag.contains(TAG_POWER)) {
            energy.setPower(tag.getLong(TAG_POWER));
        }
        progress = 0;
        customName = tag.contains(TAG_NAME, Tag.TAG_STRING) ? tag.getString(TAG_NAME) : null;
    }

    @Override
    public CompoundTag getClientSyncTag() {
        // TileEntityMachineShredder#serialize only carried the loaded-tile
        // state and power.  Preserve the base snapshot for chunk/block updates
        // instead of suppressing it until the next networkPackNT(50) resend.
        return super.getClientSyncTag();
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        super.handleClientSyncTag(tag);
    }

    @Override
    public void serializeLegacyBufPacket(FriendlyByteBuf data) {
        // TileEntityMachineShredder -> TileEntityMachineBase.
        writeLegacyLoadedTileBinary(data);
        data.writeLong(energy.getPower());
    }

    @Override
    public void deserializeLegacyBufPacket(FriendlyByteBuf data) {
        readLegacyLoadedTileBinary(data);
        energy.setPower(data.readLong());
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
    public void reviveCaps() {
        super.reviveCaps();
        itemHandler = LazyOptional.of(() -> items);
        automationItems = com.hbm.ntm.util.MachineItemCapability.create(AccessibleItemHandler::new);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        itemHandler.invalidate();
        automationItems.invalidate();
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.ITEM_HANDLER) {
            return (side == null ? itemHandler : automationItems).cast();
        }
        return super.getCapability(capability, side);
    }

    private boolean canProcess() {
        if (getGearLeft() <= 0 || getGearLeft() >= 3 || getGearRight() <= 0 || getGearRight() >= 3) {
            return false;
        }
        for (int slot = SLOT_INPUT_START; slot <= SLOT_INPUT_END; slot++) {
            if (recipeWithSpace(slot) != null) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    private ItemProcessingRecipe findInputRecipe(int slot, ItemStack stack, boolean stored) {
        if (level == null || stack.isEmpty()) return null;
        int capacity = Math.min(items.getSlotLimit(slot), stack.getMaxStackSize());
        // Old saves may already contain a whole batch larger than a new delivery can build.
        if (stored) capacity = Math.max(capacity, stack.getCount());
        return ItemProcessingRecipeRuntime.findForSlot(level, ItemProcessingRecipe.Machine.SHREDDER,
                stack, null, capacity);
    }

    @Nullable
    private ItemProcessingRecipe recipeWithSpace(int slot) {
        ItemStack input = items.getStackInSlot(slot);
        ItemProcessingRecipe recipe = findInputRecipe(slot, input, true);
        if (recipe == null || input.getCount() < recipe.input().count()) {
            return null;
        }
        // A shredder recipe has one whole product. Check all possible variants without
        // rolling on each progress tick. Only settlement may choose the actual result.
        if (recipe.outputs().size() != 1) return null;
        var product = recipe.outputs().get(0);
        boolean weighted = product.oneOf() && product.totalPositiveWeight() > 0;
        boolean possible = false;
        for (var entry : product.entries()) {
            if (entry.chance() <= 0 || weighted && entry.weight() == 0) continue;
            if (!hasSourceOutputSpace(entry.stack())) return null;
            possible = true;
        }
        return possible ? recipe : null;
    }

    private void processItems() {
        for (int inputSlot = SLOT_INPUT_START; inputSlot <= SLOT_INPUT_END; inputSlot++) {
            ItemProcessingRecipe recipe = recipeWithSpace(inputSlot);
            if (recipe == null) {
                continue;
            }
            List<ItemStack> outputs = recipe.rollOutputStacks(level.random);
            if (outputs.size() != 1 || !depositSourceOutput(outputs.get(0))) {
                continue;
            }
            // Ordinary production must not schedule an inventory rearrangement every cycle.
            consumingInputs = true;
            try {
                HbmInventoryUtil.consumeMatchedInput(items, inputSlot, recipe.input().count());
            } finally {
                consumingInputs = false;
            }
        }
    }

    private boolean hasSourceOutputSpace(ItemStack result) {
        if (result.isEmpty()) return false;
        for (int slot = SLOT_OUTPUT_START; slot <= SLOT_OUTPUT_END; slot++) {
            ItemStack existing = items.getStackInSlot(slot);
            // Legacy hasSpace deliberately checks item only; processItem below
            // still requires metadata and an actual whole-stack deposit.
            if (!existing.isEmpty() && !ItemStack.isSameItem(existing, result)) continue;
            int limit = Math.min(items.getSlotLimit(slot), result.getMaxStackSize());
            if (!existing.isEmpty()) limit = Math.min(limit, existing.getMaxStackSize());
            if (result.getCount() <= limit - existing.getCount()) return true;
        }
        return false;
    }

    private boolean depositSourceOutput(ItemStack result) {
        if (result.isEmpty()) return false;
        for (int slot = SLOT_OUTPUT_START; slot <= SLOT_OUTPUT_END; slot++) {
            if (!items.getStackInSlot(slot).isEmpty() && HbmInventoryUtil.addLegacyOutput(items, slot, result)) return true;
        }
        for (int slot = SLOT_OUTPUT_START; slot <= SLOT_OUTPUT_END; slot++) {
            if (items.getStackInSlot(slot).isEmpty() && HbmInventoryUtil.addLegacyOutput(items, slot, result)) return true;
        }
        return false;
    }

    private int bladeState(int slot) {
        ItemStack blade = items.getStackInSlot(slot);
        if (!(blade.getItem() instanceof ShredderBladeItem)) {
            return 0;
        }
        if (!blade.isDamageableItem()) {
            return 1;
        }
        if (blade.getDamageValue() < blade.getMaxDamage() / 2) {
            return 1;
        }
        if (blade.getDamageValue() < blade.getMaxDamage()) {
            return 2;
        }
        return 3;
    }

    private void damageBlade(int slot) {
        ItemStack blade = items.getStackInSlot(slot);
        if (blade.isDamageableItem()) {
            blade.setDamageValue(Math.min(blade.getMaxDamage(), blade.getDamageValue() + 1));
        }
    }

    private void loadInventory(CompoundTag tag) {
        if (tag.contains(TAG_ITEMS, Tag.TAG_LIST) || tag.contains(TAG_ITEMS, Tag.TAG_COMPOUND)) {
            HbmInventoryMenuHelper.loadLegacyOrForgeItemsCompound(tag, TAG_ITEMS, items);
            return;
        }
        if (tag.contains(TAG_INVENTORY, Tag.TAG_COMPOUND)) {
            HbmInventoryMenuHelper.loadLegacyOrForgeItemsCompound(tag, TAG_INVENTORY, items);
            return;
        }
        HbmInventoryMenuHelper.loadLegacyOrForgeItems(tag, items);
    }

    public static boolean isLegacyBattery(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof IBatteryItem;
    }

    private final class AccessibleItemHandler implements IItemHandler {
        private final int[] slots = {
                SLOT_INPUT_START, 1, 2, 3, 4, 5, 6, 7, SLOT_INPUT_END,
                SLOT_OUTPUT_START, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25, SLOT_OUTPUT_END,
                SLOT_BLADE_LEFT, SLOT_BLADE_RIGHT, SLOT_BATTERY
        };

        @Override
        public int getSlots() {
            return slots.length;
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            return valid(slot) ? items.getStackInSlot(slots[slot]) : ItemStack.EMPTY;
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            if (!isLoaded() || !valid(slot)) {
                return stack;
            }
            int target = slots[slot];
            if (target == SLOT_BATTERY || target >= SLOT_OUTPUT_START && target <= SLOT_OUTPUT_END) {
                return stack;
            }
            if (target >= SLOT_INPUT_START && target <= SLOT_INPUT_END
                    && !canAutomationInsertIntoInput(target, stack)) {
                return stack;
            }
            return items.insertItem(target, stack, simulate);
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (!isLoaded() || !valid(slot)) {
                return ItemStack.EMPTY;
            }
            int target = slots[slot];
            ItemStack stack = items.getStackInSlot(target);
            if (target >= SLOT_OUTPUT_START && target <= SLOT_OUTPUT_END) {
                return items.extractItem(target, amount, simulate);
            }
            if ((target == SLOT_BLADE_LEFT || target == SLOT_BLADE_RIGHT)
                    && stack.isDamageableItem() && stack.getDamageValue() == stack.getMaxDamage()) {
                return items.extractItem(target, amount, simulate);
            }
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return valid(slot) ? items.getSlotLimit(slots[slot]) : 0;
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return isLoaded() && valid(slot) && slots[slot] != SLOT_BATTERY && items.isItemValid(slots[slot], stack);
        }

        private boolean valid(int slot) {
            return slot >= 0 && slot < slots.length;
        }

        private boolean canAutomationInsertIntoInput(int target, ItemStack stack) {
            ItemStack targetStack = items.getStackInSlot(target);
            if (targetStack.isEmpty()) {
                return true;
            }
            int targetSize = targetStack.getCount();
            // Let single-item transfers complete a batch before balancing across slots.
            if (ItemStack.isSameItemSameTags(targetStack, stack)) {
                ItemProcessingRecipe recipe = findInputRecipe(target, targetStack, true);
                if (recipe != null && targetSize < recipe.input().count()) return true;
            }
            for (int inputSlot = SLOT_INPUT_START; inputSlot <= SLOT_INPUT_END; inputSlot++) {
                ItemStack existing = items.getStackInSlot(inputSlot);
                if (existing.isEmpty()) {
                    return false;
                }
                if (LegacyPatternMatcher.matchesLegacyExact(existing, stack) && existing.getCount() < targetSize) {
                    return false;
                }
            }
            return true;
        }
    }
}
