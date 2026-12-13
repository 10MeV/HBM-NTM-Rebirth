package com.hbm.ntm.blockentity;

import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.menu.BasicMachineMenu;
import com.hbm.ntm.recipe.ModRecipes;
import com.hbm.ntm.recipe.PressRecipe;
import com.hbm.ntm.network.HbmLegacyLoadedTile;
import com.hbm.ntm.network.HbmLegacyLoadedTileState;
import com.hbm.ntm.sound.LegacySoundPlayer;
import com.hbm.ntm.util.BufferUtil;
import com.hbm.ntm.util.LegacyPatternMatcher;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import com.hbm.ntm.item.ItemPressStamp;

import java.util.Comparator;
import java.util.List;

public class BasicMachineBlockEntity extends BlockEntity implements MenuProvider, HbmLegacyLoadedTile {
    private static final String TAG_INVENTORY = "Inventory";
    private static final String TAG_TICKS_EXISTED = "TicksExisted";
    private static final String TAG_BURN_TIME = "BurnTime";
    private static final String TAG_SPEED = "Speed";
    private static final String TAG_PRESS = "Press";
    private static final String TAG_RETRACTING = "Retracting";
    private static final String TAG_DELAY = "Delay";
    private static final String TAG_SYNC_RENDER_INPUT = "renderInput";

    public static final int MAX_SPEED = 400;
    public static final int PROGRESS_AT_MAX = 25;
    public static final int MAX_PRESS = 200;
    public static final int FUEL_PER_OPERATION = 200;

    public static final int SLOT_FUEL = 0;
    public static final int SLOT_STAMP = 1;
    public static final int SLOT_INPUT = 2;
    public static final int SLOT_OUTPUT = 3;
    public static final int SLOT_STORAGE_START = 4;
    public static final int SLOT_STORAGE_END = 13;

    private final HbmLegacyLoadedTileState legacyLoadedTile = new HbmLegacyLoadedTileState();
    private final ItemStackHandler items = new ItemStackHandler(13) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            // TileEntityMachinePress checks stamps before fuel/input: stamps
            // may only enter slot 1 through automation, never the input lane.
            if (stack.getItem() instanceof ItemPressStamp) {
                return slot == SLOT_STAMP;
            }
            if (slot == SLOT_FUEL) {
                return ForgeHooks.getBurnTime(stack, RecipeType.SMELTING) > 0;
            }
            return slot == SLOT_INPUT;
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            if (!isItemValid(slot, stack)) {
                return stack;
            }
            return super.insertItem(slot, stack, simulate);
        }
    };
    private final LazyOptional<IItemHandler> internalItems = LazyOptional.of(() -> items);
    private final LazyOptional<IItemHandler> automationItems = LazyOptional.of(() -> new AccessibleItemHandler());

    private int burnTime;
    private int speed;
    private int press;
    private boolean retracting;
    private int delay;
    private long ticksExisted;
    private double renderPress;
    private double lastPress;
    private int syncPress;
    private ItemStack syncStack = ItemStack.EMPTY;
    private int turnProgress;
    private boolean clientRenderInitialized;

    public BasicMachineBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BASIC_MACHINE.get(), pos, state);
    }

    @Override
    public HbmLegacyLoadedTileState getLegacyLoadedTileState() {
        return legacyLoadedTile;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, BasicMachineBlockEntity blockEntity) {
        blockEntity.ticksExisted++;
        int previousBurnTime = blockEntity.burnTime;
        int previousSpeed = blockEntity.speed;
        int previousPress = blockEntity.press;
        boolean previousRetracting = blockEntity.retracting;
        int previousDelay = blockEntity.delay;
        PressRecipe recipe = blockEntity.findMatchingPressRecipe(level);
        boolean canProcess = recipe != null && blockEntity.burnTime >= FUEL_PER_OPERATION;

        if ((canProcess || blockEntity.retracting) && blockEntity.burnTime >= FUEL_PER_OPERATION) {
            int acceleration = blockEntity.hasPressPreheater(level, pos) ? 4 : 1;
            blockEntity.speed = Math.min(MAX_SPEED, blockEntity.speed + acceleration);
        } else {
            blockEntity.speed = Math.max(0, blockEntity.speed - 1);
        }

        if (blockEntity.delay > 0) {
            blockEntity.delay--;
        } else {
            int stampSpeed = blockEntity.speed * PROGRESS_AT_MAX / MAX_SPEED;
            if (blockEntity.retracting) {
                blockEntity.press -= stampSpeed;
                if (blockEntity.press <= 0) {
                    blockEntity.press = 0;
                    blockEntity.retracting = false;
                    blockEntity.delay = 5;
                }
            } else if (canProcess && blockEntity.burnTime >= FUEL_PER_OPERATION) {
                blockEntity.press += stampSpeed;
                if (blockEntity.press >= MAX_PRESS) {
                    blockEntity.finishPressRecipe(recipe);
                    blockEntity.press = MAX_PRESS;
                    blockEntity.retracting = true;
                    blockEntity.delay = 5;
                    blockEntity.burnTime -= FUEL_PER_OPERATION;
                }
            } else if (blockEntity.press > 0) {
                blockEntity.retracting = true;
            }
        }

        // TileEntityMachinePress refuels after motion. Newly loaded fuel is
        // available to the next tick, not to an extension already in flight.
        if (blockEntity.burnTime < FUEL_PER_OPERATION) {
            blockEntity.consumeFuel();
        }

        boolean machineStateChanged = previousBurnTime != blockEntity.burnTime
                || previousSpeed != blockEntity.speed
                || previousPress != blockEntity.press
                || previousRetracting != blockEntity.retracting
                || previousDelay != blockEntity.delay;
        if (machineStateChanged) {
            blockEntity.setChanged();
        }
        if (machineStateChanged || blockEntity.isPressActiveForSync(canProcess) || blockEntity.ticksExisted % 20 == 0) {
            blockEntity.networkPackNT(50);
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, BasicMachineBlockEntity blockEntity) {
        blockEntity.ticksExisted++;
        if (LegacyClientAnimationLod.shouldSkipAnimationUpdate(level, pos)) {
            blockEntity.renderPress = blockEntity.syncPress;
            blockEntity.lastPress = blockEntity.renderPress;
            blockEntity.turnProgress = 0;
            return;
        }
        blockEntity.lastPress = blockEntity.renderPress;
        if (blockEntity.turnProgress > 0) {
            blockEntity.renderPress = blockEntity.renderPress
                    + ((blockEntity.syncPress - blockEntity.renderPress) / (double) blockEntity.turnProgress);
            blockEntity.turnProgress--;
        } else {
            blockEntity.renderPress = blockEntity.syncPress;
        }
    }

    public ItemStackHandler getItems() {
        return items;
    }

    public int getProgress() {
        return press;
    }

    public int getMaxProgress() {
        return MAX_PRESS;
    }

    public void setProgress(int progress) {
        this.press = progress;
    }

    public void setMaxProgress(int maxProgress) {
    }

    public long getTicksExisted() {
        return ticksExisted;
    }

    public int getBurnTime() {
        return burnTime;
    }

    public void setBurnTime(int burnTime) {
        this.burnTime = burnTime;
    }

    public int getSpeed() {
        return speed;
    }

    public void setSpeed(int speed) {
        this.speed = speed;
    }

    public int getPress() {
        return press;
    }

    public void setPress(int press) {
        this.press = press;
    }

    public double getInterpolatedPress(float partialTick) {
        return Mth.lerp(partialTick, lastPress, renderPress);
    }

    public int getStoredOperations() {
        return burnTime / FUEL_PER_OPERATION;
    }

    private AABB cachedRenderBounds;

    @Override
    public AABB getRenderBoundingBox() {
        if (cachedRenderBounds == null) {
            BlockPos pos = getBlockPos();
            cachedRenderBounds = new AABB(pos).inflate(0.25D, 2.0D, 0.25D);
        }
        return cachedRenderBounds;
    }

    public ItemStack getRenderStack() {
        return syncStack;
    }

    public List<ItemStack> getDrops() {
        return HbmInventoryMenuHelper.clearToDrops(items);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        writeLegacyLoadedTileNbt(tag);
        HbmInventoryMenuHelper.saveLegacyItemsCompoundToTag(tag, TAG_INVENTORY, items);
        tag.putLong(TAG_TICKS_EXISTED, ticksExisted);
        tag.putInt(TAG_BURN_TIME, burnTime);
        tag.putInt(TAG_SPEED, speed);
        tag.putInt(TAG_PRESS, press);
        tag.putBoolean(TAG_RETRACTING, retracting);
        tag.putInt(TAG_DELAY, delay);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        readLegacyLoadedTileNbt(tag);
        HbmInventoryMenuHelper.loadLegacyOrForgeItemsCompound(tag, TAG_INVENTORY, items);
        ticksExisted = tag.getLong(TAG_TICKS_EXISTED);
        burnTime = tag.getInt(TAG_BURN_TIME);
        speed = tag.getInt(TAG_SPEED);
        int loadedPress = tag.getInt(TAG_PRESS);
        press = loadedPress;
        if (level != null && level.isClientSide) {
            boolean targetChanged = loadedPress != syncPress;
            syncPress = loadedPress;
            if (!clientRenderInitialized) {
                renderPress = loadedPress;
                lastPress = loadedPress;
                clientRenderInitialized = true;
            } else if (targetChanged) {
                turnProgress = 2;
            }
        }
        retracting = tag.getBoolean(TAG_RETRACTING);
        delay = tag.getInt(TAG_DELAY);
        syncStack = items.getStackInSlot(SLOT_INPUT).copy();
    }

    @Override
    public CompoundTag getUpdateTag() {
        return getClientSyncTag();
}

    @Override
    public CompoundTag getClientSyncTag() {
        // TileEntityMachinePress#serialize carries LoadedBase, speed, stored
        // burn time, press extension and the rendered input stack.  The
        // vanilla initial BE packet has to carry the same runtime surface;
        // inventories remain menu/persistence data.
        CompoundTag tag = new CompoundTag();
        writeLegacyLoadedTileClientTag(tag);
        tag.putInt(TAG_SPEED, speed);
        tag.putInt(TAG_BURN_TIME, burnTime);
        tag.putInt(TAG_PRESS, press);
        ItemStack input = items.getStackInSlot(SLOT_INPUT);
        if (!input.isEmpty()) {
            tag.put(TAG_SYNC_RENDER_INPUT, input.save(new CompoundTag()));
        }
        return tag;
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        if (!tag.contains(TAG_PRESS)) {
            return;
        }
        readLegacyLoadedTileClientTag(tag);
        speed = tag.getInt(TAG_SPEED);
        burnTime = tag.getInt(TAG_BURN_TIME);
        press = tag.getInt(TAG_PRESS);
        syncStack = tag.contains(TAG_SYNC_RENDER_INPUT, Tag.TAG_COMPOUND)
                ? ItemStack.of(tag.getCompound(TAG_SYNC_RENDER_INPUT))
                : ItemStack.EMPTY;
        boolean targetChanged = press != syncPress;
        syncPress = press;
        if (!clientRenderInitialized) {
            renderPress = press;
            lastPress = press;
            clientRenderInitialized = true;
            turnProgress = 0;
        } else if (targetChanged) {
            turnProgress = 2;
        }
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        handleClientSyncTag(tag);
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket packet) {
        CompoundTag tag = packet.getTag();
        if (tag != null) {
            handleClientSyncTag(tag);
        }
    }

    @Override
    public void serializeLegacyBufPacket(FriendlyByteBuf data) {
        // TileEntityMachinePress#serialize: the moving head uses a separate target press
        // and render stack, while the inventory remains NBT/menu state.
        writeLegacyLoadedTileBinary(data);
        data.writeInt(speed);
        data.writeInt(burnTime);
        data.writeInt(press);
        BufferUtil.writeItemStack(data, items.getStackInSlot(SLOT_INPUT));
    }

    @Override
    public void deserializeLegacyBufPacket(FriendlyByteBuf data) {
        readLegacyLoadedTileBinary(data);
        speed = data.readInt();
        burnTime = data.readInt();
        syncPress = data.readInt();
        syncStack = BufferUtil.readItemStack(data);
        turnProgress = 2;
        if (!clientRenderInitialized) {
            renderPress = syncPress;
            lastPress = syncPress;
            clientRenderInitialized = true;
        }
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        internalItems.invalidate();
        automationItems.invalidate();
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.ITEM_HANDLER) {
            return (side == null ? internalItems : automationItems).cast();
        }
        return super.getCapability(capability, side);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.hbm_ntm_rebirth.machine_press");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new BasicMachineMenu(containerId, inventory, this);
    }

    private PressRecipe findMatchingPressRecipe(Level level) {
        SimpleContainer container = new SimpleContainer(items.getStackInSlot(SLOT_INPUT), items.getStackInSlot(SLOT_STAMP));
        return level.getRecipeManager().getAllRecipesFor(ModRecipes.PRESS.type().get()).stream()
                .sorted(Comparator.comparingInt(PressRecipe::sourceOrder)
                        .thenComparing(recipe -> recipe.getId().toString()))
                .filter(recipe -> recipe.matches(container, level))
                .filter(this::canFitOutput)
                .findFirst()
                .orElse(null);
    }

    private boolean isPressActiveForSync(boolean canProcess) {
        return canProcess || retracting || press > 0 || speed > 0 || delay > 0;
    }

    private boolean hasPressPreheater(Level level, BlockPos pos) {
        for (Direction direction : Direction.values()) {
            if (level.getBlockState(pos.relative(direction)).is(ModBlocks.PRESS_PREHEATER.get())) {
                return true;
            }
        }
        return false;
    }

    private void consumeFuel() {
        ItemStack fuel = items.getStackInSlot(SLOT_FUEL);
        int fuelTime = ForgeHooks.getBurnTime(fuel, RecipeType.SMELTING);
        if (fuelTime <= 0) {
            return;
        }

        burnTime += fuelTime;
        ItemStack remainder = fuel.getCraftingRemainingItem();
        fuel.shrink(1);
        if (fuel.isEmpty() && !remainder.isEmpty()) {
            items.setStackInSlot(SLOT_FUEL, remainder);
        }
    }

    private boolean canFitOutput(PressRecipe recipe) {
        ItemStack result = recipe.getResultItem(level.registryAccess());
        ItemStack existing = items.getStackInSlot(SLOT_OUTPUT);
        return existing.isEmpty() || (LegacyPatternMatcher.matchesLegacyExact(existing, result)
                && existing.getCount() + result.getCount() <= existing.getMaxStackSize());
    }

    private void finishPressRecipe(PressRecipe recipe) {
        ItemStack result = recipe.getResultItem(level.registryAccess());
        ItemStack existing = items.getStackInSlot(SLOT_OUTPUT);
        if (existing.isEmpty()) {
            items.setStackInSlot(SLOT_OUTPUT, result.copy());
        } else {
            existing.grow(result.getCount());
            items.setStackInSlot(SLOT_OUTPUT, existing);
        }

        LegacySoundPlayer.playSoundEffect(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(),
                "hbm:block.pressOperate", getVolume(1.5F), 1.0F);

        items.extractItem(SLOT_INPUT, 1, false);
        ItemStack stamp = items.getStackInSlot(SLOT_STAMP);
        if (stamp.isDamageableItem()) {
            stamp.hurt(1, level.random, null);
            if (stamp.getDamageValue() >= stamp.getMaxDamage()) {
                items.setStackInSlot(SLOT_STAMP, ItemStack.EMPTY);
            }
        }
    }

    private final class AccessibleItemHandler implements IItemHandler {
        private final int[] slots = { SLOT_FUEL, SLOT_STAMP, SLOT_INPUT, SLOT_OUTPUT };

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
            if (isRemoved() || !valid(slot) || slots[slot] == SLOT_OUTPUT) {
                return stack;
            }
            return items.insertItem(slots[slot], stack, simulate);
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            return !isRemoved() && valid(slot) && slots[slot] == SLOT_OUTPUT
                    ? items.extractItem(slots[slot], amount, simulate)
                    : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return valid(slot) ? items.getSlotLimit(slots[slot]) : 0;
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return !isRemoved() && valid(slot) && slots[slot] != SLOT_OUTPUT && items.isItemValid(slots[slot], stack);
        }

        private boolean valid(int slot) {
            return slot >= 0 && slot < slots.length;
        }
    }
}
