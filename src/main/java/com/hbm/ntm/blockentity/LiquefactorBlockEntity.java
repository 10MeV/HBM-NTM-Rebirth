package com.hbm.ntm.blockentity;

import com.hbm.ntm.compat.CompatEnergyControl;
import com.hbm.ntm.energy.HbmEnergySideMode;
import com.hbm.ntm.energy.HbmEnergyStorage;
import com.hbm.ntm.energy.HbmEnergyUtil;
import com.hbm.ntm.energy.HbmEnergyUtil.EnergyPort;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidSideMode;
import com.hbm.ntm.fluid.HbmFluidStack;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluidUtil.FluidPort;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.LegacyFluidTankPacket;
import com.hbm.ntm.fluid.MachineFluidSender;
import com.hbm.ntm.item.ItemMachineUpgrade;
import com.hbm.ntm.item.ItemMachineUpgrade.UpgradeType;
import com.hbm.ntm.menu.LiquefactorMenu;
import com.hbm.ntm.recipe.LegacyMachineUpgradeManager;
import com.hbm.ntm.recipe.LiquefactionRecipe;
import com.hbm.ntm.recipe.ModRecipes;
import com.hbm.ntm.recipe.StackRecipeCache;
import java.util.Optional;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import com.hbm.ntm.util.HbmInventoryUtil;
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
import net.minecraft.world.food.FoodProperties;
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
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

public class LiquefactorBlockEntity extends HbmEnergyAndFluidBlockEntity
        implements com.hbm.ntm.energy.HbmEnergyReceiver, MenuProvider, MachineFluidSender, ProductionMachineHost, com.hbm.ntm.api.tile.LegacyUpgradeInfoProvider {
    private static final String TAG_INVENTORY = HbmInventoryMenuHelper.LEGACY_ITEMS_TAG;
    private static final String TAG_MODERN_INVENTORY = "Inventory";
    private static final String TAG_CUSTOM_NAME = "name";
    private static final String TAG_PROGRESS = "progress";
    private static final String TAG_USAGE = "usage";
    private static final String TAG_PROCESS_TIME = "processTime";
    private static final String TAG_LEGACY_TANK = "tank";
    private static final long MAX_POWER = 100_000L;
    private static final int USAGE_BASE = 250;
    private static final int PROCESS_TIME_BASE = 100;
    private static final int TANK_CAPACITY = 24_000;
    private static final Map<UpgradeType, Integer> VALID_UPGRADES = Map.of(
            UpgradeType.SPEED, 3,
            UpgradeType.POWER, 3);
    private static final List<FluidPort> FLUID_PORTS = List.of(
            FluidPort.of(0, 4, 0, Direction.UP),
            FluidPort.of(0, -1, 0, Direction.DOWN),
            FluidPort.of(2, 1, 0, Direction.EAST),
            FluidPort.of(-2, 1, 0, Direction.WEST),
            FluidPort.of(0, 1, 2, Direction.SOUTH),
            FluidPort.of(0, 1, -2, Direction.NORTH));

    public static final int SLOT_INPUT = 0;
    public static final int SLOT_BATTERY = 1;
    public static final int SLOT_UPGRADE_SPEED = 2;
    public static final int SLOT_UPGRADE_POWER = 3;

    private final HbmFluidTank tank;
    private final LegacyMachineUpgradeManager.SlotCache upgradeSlotCache =
            new LegacyMachineUpgradeManager.SlotCache(SLOT_UPGRADE_POWER - SLOT_UPGRADE_SPEED + 1);
    private final ItemStackHandler items = new ItemStackHandler(4) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            if (slot >= SLOT_UPGRADE_SPEED && slot <= SLOT_UPGRADE_POWER) {
                upgradeSlotCache.invalidate();
            }
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            if (slot == SLOT_INPUT || slot == SLOT_BATTERY) {
                return true;
            }
            if (slot == SLOT_UPGRADE_SPEED || slot == SLOT_UPGRADE_POWER) {
                return stack.getItem() instanceof ItemMachineUpgrade;
            }
            return false;
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            if (!isItemValid(slot, stack)) {
                return stack;
            }
            return super.insertItem(slot, stack, simulate);
        }
    };
    private LazyOptional<IItemHandler> itemHandler = LazyOptional.of(() -> items);
    private LazyOptional<IItemHandler> externalItemHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> new LiquefactorExternalItemHandler(this, items));

    private int progress;
    private int usage = USAGE_BASE;
    private int processTime = PROCESS_TIME_BASE;
    private String customName;

    public LiquefactorBlockEntity(BlockPos pos, BlockState state) {
        this(pos, state, new HbmEnergyStorage(MAX_POWER, MAX_POWER, 0L), new HbmFluidTank(HbmFluids.NONE, TANK_CAPACITY));
    }

    private LiquefactorBlockEntity(BlockPos pos, BlockState state, HbmEnergyStorage energy, HbmFluidTank tank) {
        super(ModBlockEntities.LIQUEFACTOR.get(), pos, state, energy, List.of(tank));
        energy.bindMachineReceiver(this);
        this.tank = tank;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, LiquefactorBlockEntity blockEntity) {
        if (level.isClientSide) {
            return;
        }
        HbmEnergyAndFluidBlockEntity.serverTick(level, pos, state, blockEntity);
        // The machine's charge is transient but a discharged battery must be saved even while idle.
        boolean changed = HbmEnergyUtil.chargeStorageFromItem(blockEntity.items.getStackInSlot(SLOT_BATTERY),
                blockEntity.energy, blockEntity.energy.getReceiverSpeed()) != 0L;
        changed |= blockEntity.updateUpgrades();
        Batch batch = blockEntity.readyBatch(level);
        if (batch != null) {
            blockEntity.energy.setPower(blockEntity.energy.getPower() - blockEntity.usage);
            blockEntity.progress++;
            changed = true;
            if (blockEntity.progress >= blockEntity.processTime) {
                blockEntity.finishProcess(batch);
            }
        } else if (blockEntity.progress != 0) {
            blockEntity.progress = 0;
            changed = true;
        }
        if (blockEntity.tank.getTankType() != HbmFluids.NONE && blockEntity.tank.getFill() > 0) {
            blockEntity.tryProvideFluidToPorts(blockEntity.tank.getTankType(), blockEntity.tank.getPressure(), blockEntity);
        }

        if (changed) {
            blockEntity.setChanged();
        }
        blockEntity.networkPackNT(50);
        if (changed) {
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public void serializeLegacyBufPacket(FriendlyByteBuf data) {
        // 1.7.10 oil.TileEntityMachineLiquefactor#serialize.
        writeLegacyLoadedTileBinary(data);
        data.writeLong(energy.getPower());
        data.writeInt(progress);
        data.writeInt(usage);
        data.writeInt(processTime);
        LegacyFluidTankPacket.write(data, tank);
    }

    @Override
    public void deserializeLegacyBufPacket(FriendlyByteBuf data) {
        readLegacyLoadedTileBinary(data);
        energy.setPower(data.readLong());
        progress = data.readInt();
        usage = data.readInt();
        processTime = data.readInt();
        LegacyFluidTankPacket.read(data, tank);
    }

    public ItemStackHandler getItems() {
        return items;
    }

    public HbmFluidTank getTank() {
        return tank;
    }

    public int getProgress() {
        return progress;
    }

    public int getProcessTime() {
        return processTime;
    }

    public int getUsage() {
        return usage;
    }

    @Override
    public void provideExtraInfo(CompoundTag data) {
        super.provideExtraInfo(data);
        data.putBoolean(CompatEnergyControl.B_ACTIVE, progress > 0);
        data.putInt(CompatEnergyControl.I_PROGRESS, progress);
        data.putDouble(CompatEnergyControl.D_PROCESS_TIME, processTime);
        data.putDouble(CompatEnergyControl.D_CONSUMPTION_HE, usage);
        CompatEnergyControl.putTypedTankInfo(data, CompatEnergyControl.S_LIQUEFACTOR_OUTPUT, tank);
    }

    public int getProgressWidth(int maxWidth) {
        return processTime <= 0 ? 0 : progress * maxWidth / processTime;
    }

    public int getPowerBarHeight(int maxHeight) {
        return getMaxPower() <= 0L ? 0 : (int) (getPower() * maxHeight / getMaxPower());
    }

    public boolean canProcess(Level level) {
        return readyBatch(level) != null;
    }

    @Nullable
    private Batch readyBatch(Level level) {
        if (energy.getPower() < usage) {
            return null;
        }
        ItemStack input = items.getStackInSlot(SLOT_INPUT);
        Batch batch = findBatch(level, input);
        if (batch == null || input.getCount() < batch.inputCount()) {
            return null;
        }
        HbmFluidStack output = batch.output();
        // An emptied tank retains its last type until a new batch finishes.
        if (output.isEmpty() || output.amount() > tank.getSpace() || output.pressure() != tank.getPressure()
                || tank.getFill() > 0 && tank.getTankType() != output.type()) {
            return null;
        }
        return batch;
    }

    public List<ItemStack> getDrops() {
        return HbmInventoryMenuHelper.clearToDrops(items);
    }

    @Override
    public List<HbmFluidTank> getSendingTanks() {
        return List.of(tank);
    }

    @Override
    public void onMachineFluidTransfer() {
        onFluidContentsChanged();
    }

    @Override
    public long transferPower(long power) {
        return energy.transferPower(power);
    }

    @Override
    protected boolean shouldSubscribeAsFluidProvider(FluidType type) {
        return type != HbmFluids.NONE && tank.getTankType() == type && tank.getFill() > 0;
    }

    @Override
    protected boolean shouldRefreshFluidNetworkSubscriptionsEveryTick() {
        // TileEntityMachineLiquefactor#updateEntity sends its non-empty output on every legacy tick.
        return true;
    }

    @Override
    protected Iterable<FluidPort> getFluidPorts() {
        return FLUID_PORTS;
    }

    @Override
    protected Iterable<EnergyPort> getEnergyPorts() {
        return List.of(
                EnergyPort.of(0, 4, 0, Direction.UP),
                EnergyPort.of(0, -1, 0, Direction.DOWN),
                EnergyPort.of(2, 1, 0, Direction.EAST),
                EnergyPort.of(-2, 1, 0, Direction.WEST),
                EnergyPort.of(0, 1, 2, Direction.SOUTH),
                EnergyPort.of(0, 1, -2, Direction.NORTH));
    }

    @Override
    protected boolean shouldRefreshEnergyPortSubscriptionsEveryTick() {
        return true;
    }

    @Override
    protected HbmFluidSideMode getFluidSideMode(@Nullable Direction side) {
        return HbmFluidSideMode.OUTPUT;
    }

    @Override
    protected HbmEnergySideMode getEnergySideMode(@Nullable Direction side) {
        return HbmEnergySideMode.INPUT;
    }

    @Override
    protected boolean shouldCreateFluidNode() {
        return false;
    }

    @Override
    protected List<HbmFluidTank> getOutputTanks(@Nullable Direction side) {
        return List.of(tank);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        // TileEntityMachineLiquefactor saves inventory/name/tank, not its runtime charge.
        tag.remove("Energy");
        HbmInventoryMenuHelper.saveLegacyItemsToTag(tag, items);
        if (customName != null && !customName.isBlank()) {
            tag.putString(TAG_CUSTOM_NAME, customName);
        }
        tank.writeToNbt(tag, TAG_LEGACY_TANK);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        loadInventory(tag);
        upgradeSlotCache.invalidate();
        customName = tag.contains(TAG_CUSTOM_NAME, Tag.TAG_STRING) ? tag.getString(TAG_CUSTOM_NAME) : null;
        energy.setPower(0L);
        progress = 0;
        usage = USAGE_BASE;
        processTime = PROCESS_TIME_BASE;
        if (hasTankTag(tag, TAG_LEGACY_TANK)) {
            tank.readFromNbt(tag, TAG_LEGACY_TANK);
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        return getClientSyncTag();
    }

    @Override
    public CompoundTag getClientSyncTag() {
        CompoundTag tag = super.getClientSyncTag();
        writeRuntimeSyncTag(tag);
        return tag;
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        super.handleClientSyncTag(tag);
        readRuntimeSyncTag(tag);
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public Component getDisplayName() {
        if (customName != null && !customName.isBlank()) {
            return Component.literal(customName);
        }
        return Component.translatable("container.machineLiquefactor");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new LiquefactorMenu(containerId, inventory, this);
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.ITEM_HANDLER) {
            return side == null ? itemHandler.cast() : externalItemHandler.cast();
        }
        return super.getCapability(capability, side);
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        itemHandler = LazyOptional.of(() -> items);
        externalItemHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> new LiquefactorExternalItemHandler(this, items));
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        itemHandler.invalidate();
        externalItemHandler.invalidate();
    }

    private void finishProcess(Batch batch) {
        HbmFluidStack output = batch.output();
        if (tank.getFill() == 0) {
            tank.setTankType(output.type());
        }
        int filled = tank.fill(output.type(), output.amount(), output.pressure(), false);
        if (filled == output.amount()) {
            HbmInventoryUtil.consumeMatchedInput(items, SLOT_INPUT, batch.inputCount());
        }
        progress = 0;
    }

    private void loadInventory(CompoundTag tag) {
        if (tag.contains(TAG_INVENTORY, Tag.TAG_LIST)) {
            HbmInventoryMenuHelper.loadLegacyOrForgeItems(tag, items);
        } else if (tag.contains(TAG_MODERN_INVENTORY, Tag.TAG_COMPOUND)) {
            HbmInventoryMenuHelper.loadLegacyOrForgeItemsCompound(tag, TAG_MODERN_INVENTORY, items);
        } else {
            HbmInventoryMenuHelper.loadLegacyOrForgeItems(tag, items);
        }
    }

    private static boolean hasTankTag(CompoundTag tag, String key) {
        return tag.contains(key) || tag.contains(key + "_type") || tag.contains(key + "_type_id");
    }

    private void writeRuntimeSyncTag(CompoundTag tag) {
        tag.putInt(TAG_PROGRESS, progress);
        tag.putInt(TAG_USAGE, usage);
        tag.putInt(TAG_PROCESS_TIME, processTime);
    }

    private void readRuntimeSyncTag(CompoundTag tag) {
        progress = tag.contains(TAG_PROGRESS, Tag.TAG_INT) ? tag.getInt(TAG_PROGRESS) : 0;
        usage = tag.contains(TAG_USAGE, Tag.TAG_INT) ? tag.getInt(TAG_USAGE) : USAGE_BASE;
        processTime = tag.contains(TAG_PROCESS_TIME, Tag.TAG_INT) ? tag.getInt(TAG_PROCESS_TIME) : PROCESS_TIME_BASE;
    }

    private boolean updateUpgrades() {
        int oldUsage = usage;
        int oldProcessTime = processTime;
        LegacyMachineUpgradeManager.Levels levels =
                upgradeSlotCache.get(items, SLOT_UPGRADE_SPEED, SLOT_UPGRADE_POWER, VALID_UPGRADES);
        int speed = Math.min(levels.getLevel(UpgradeType.SPEED), 3);
        int power = Math.min(levels.getLevel(UpgradeType.POWER), 3);
        processTime = PROCESS_TIME_BASE - (PROCESS_TIME_BASE / 4) * speed;
        usage = (USAGE_BASE + USAGE_BASE * speed) / (power + 1);
        return oldUsage != usage || oldProcessTime != processTime;
    }

    private static final StackRecipeCache<Optional<LiquefactionRecipe>> RECIPES =
            new StackRecipeCache<>(() -> ModRecipes.LIQUEFACTION.type().get(), (level, stack) -> level.getRecipeManager().getAllRecipesFor(ModRecipes.LIQUEFACTION.type().get()).stream()
                .filter(recipe -> recipe.input().test(stack, true))
                .min(Comparator.comparingInt((LiquefactionRecipe recipe) -> recipe.matchPriority(stack))
                        .thenComparingInt(LiquefactionRecipe::sourceOrder)
                        .thenComparing(recipe -> recipe.getId().toString())));

    private record Batch(int inputCount, HbmFluidStack output) {}

    @Nullable
    private static Batch findBatch(Level level, ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        // matchPriority puts incomplete recipes last. Keep their identity so that a
        // partial food ingredient waits for the batch instead of turning into SALIENT.
        LiquefactionRecipe selected = RECIPES.get(level, stack).orElse(null);
        if (selected != null) {
            return new Batch(selected.input().count(), selected.getOutputFluid());
        }
        FoodProperties food = stack.getFoodProperties(null);
        if (food == null) {
            return null;
        }
        int amount = (int) (food.getNutrition() * food.getSaturationModifier() * 20.0F);
        return new Batch(1, new HbmFluidStack(HbmFluids.SALIENT, amount));
    }

    private static final class LiquefactorExternalItemHandler implements IItemHandler {
        private final LiquefactorBlockEntity owner;
        private final IItemHandlerModifiable items;

        private LiquefactorExternalItemHandler(LiquefactorBlockEntity owner, IItemHandlerModifiable items) {
            this.owner = owner;
            this.items = items;
        }

        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return slot == 0 ? items.getStackInSlot(SLOT_INPUT) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (!owner.isLoaded() || slot != 0 || stack.isEmpty() || !owner.isValidAutomatedInput(stack)) {
                return stack;
            }
            return items.insertItem(SLOT_INPUT, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot == 0 ? items.getSlotLimit(SLOT_INPUT) : 0;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return owner.isLoaded() && slot == 0 && owner.isValidAutomatedInput(stack);
        }
    }

    private boolean isValidAutomatedInput(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (level == null) return true;
        // A single unit may start a batch only if this particular ingredient can fill it.
        int limit = Math.min(items.getSlotLimit(SLOT_INPUT), stack.getMaxStackSize());
        Batch batch = findBatch(level, stack.copyWithCount(limit));
        return batch != null && batch.inputCount() <= limit;
    }

    @Override
    public java.util.Map<UpgradeType, Integer> getValidUpgrades() {
        return VALID_UPGRADES;
    }
}
