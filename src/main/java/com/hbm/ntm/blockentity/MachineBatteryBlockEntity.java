package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.block.LegacyLookOverlay;
import com.hbm.ntm.api.block.LegacyLookOverlayLines;
import com.hbm.ntm.api.block.LegacyLookOverlayProvider;
import com.hbm.ntm.api.block.HbmPersistentBlockState;
import com.hbm.ntm.api.common.CopiableSettings;
import com.hbm.ntm.api.redstoneoverradio.RORInfo;
import com.hbm.ntm.api.redstoneoverradio.RORInteractive;
import com.hbm.ntm.api.redstoneoverradio.RORDispatcher;
import com.hbm.ntm.api.redstoneoverradio.RORValueProvider;
import com.hbm.ntm.api.tile.ControlReceiver;
import com.hbm.ntm.block.MachineBatteryBlock;
import com.hbm.ntm.compat.CompatEnergyControl;
import com.hbm.ntm.energy.HbmBatteryTransfer;
import com.hbm.ntm.energy.HbmChargeableItem;
import com.hbm.ntm.energy.HbmEnergyNode;
import com.hbm.ntm.energy.HbmEnergyProvider;
import com.hbm.ntm.energy.HbmEnergyReceiver;
import com.hbm.ntm.energy.HbmEnergySideMode;
import com.hbm.ntm.energy.HbmEnergyStorage;
import com.hbm.ntm.energy.HbmEnergyUtil;
import com.hbm.ntm.menu.MachineBatteryMenu;
import com.hbm.ntm.network.HbmTileSyncable;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.function.IntSupplier;

public class MachineBatteryBlockEntity extends HbmEnergyNetworkBlockEntity implements MenuProvider, HbmTileSyncable,
        RORValueProvider, RORInteractive, LegacyLookOverlayProvider, ControlReceiver, CopiableSettings,
        HbmPersistentBlockState, HbmEnergyProvider, HbmEnergyReceiver {
    private static final String TAG_INVENTORY = "Inventory";
    protected static final long MAX_POWER = 1_000_000L;
    protected static final long MAX_RECEIVE = MAX_POWER / 200L;
    protected static final long MAX_EXTRACT = MAX_POWER / 600L;

    public static final int MODE_INPUT = 0;
    public static final int MODE_BUFFER = 1;
    public static final int MODE_OUTPUT = 2;
    public static final int MODE_NONE = 3;

    private static final String TAG_RED_LOW = "redLow";
    private static final String TAG_RED_HIGH = "redHigh";
    private static final String TAG_LAST_REDSTONE = "lastRedstone";
    private static final String TAG_PRIORITY = "priority";
    private static final String TAG_CONTROL = "control";
    private static final String TAG_CUSTOM_NAME = "name";

    public static final int SLOT_DISCHARGE = 0;
    public static final int SLOT_CHARGE = 1;
    public static final int CONTROL_RED_LOW = 0;
    public static final int CONTROL_RED_HIGH = 1;
    public static final int CONTROL_PRIORITY = 2;
    private static final int[] SLOTS_TOP = new int[]{SLOT_DISCHARGE};
    private static final int[] SLOTS_BOTTOM = new int[]{SLOT_DISCHARGE, SLOT_CHARGE};
    private static final int[] SLOTS_SIDE = new int[]{SLOT_CHARGE};

    private final ItemStackHandler items = new ItemStackHandler(2) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return slot == SLOT_DISCHARGE || slot == SLOT_CHARGE;
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            if (!isItemValid(slot, stack)) {
                return stack;
            }
            return super.insertItem(slot, stack, simulate);
        }
    };
    private final RORDispatcher ror;
    private LazyOptional<IItemHandler> itemHandler = LazyOptional.of(() -> items);
    private LazyOptional<IItemHandler> topItemHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> new BatterySidedItemHandler(items, SLOTS_TOP));
    private LazyOptional<IItemHandler> bottomItemHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> new BatterySidedItemHandler(items, SLOTS_BOTTOM));
    private LazyOptional<IItemHandler> sideItemHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> new BatterySidedItemHandler(items, SLOTS_SIDE));
    private final BatteryEnergyStorage batteryEnergy;
    private final long[] powerLog = new long[20];
    private long delta;
    private long previousPowerState;
    private short redLow = MODE_INPUT;
    private short redHigh = MODE_OUTPUT;
    private boolean lastRedstone;
    private int lastMode = MODE_NONE;
    @Nullable
    private String customName;

    public MachineBatteryBlockEntity(BlockPos pos, BlockState state) {
        this(ModBlockEntities.MACHINE_BATTERY.get(), pos, state, maxPowerFor(state), maxReceiveFor(state), maxExtractFor(state));
    }

    protected MachineBatteryBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state,
            long maxPower, long maxReceive, long maxExtract) {
        this(type, pos, state, new BatteryEnergyStorage(maxPower, maxReceive, maxExtract));
    }

    protected MachineBatteryBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state,
            BatteryEnergyStorage energy) {
        super(type, pos, state, energy);
        this.batteryEnergy = energy;
        this.batteryEnergy.bindModeSupplier(this::getCurrentMode);
        this.batteryEnergy.onTransfer = this::markTransferredPowerForSave;
        this.ror = createRorDispatcher();
    }

    private void markTransferredPowerForSave() {
        // The power network settles after the battery tick, outside its previousPower comparison.
        // Only mark the battery's own chunk. An ICF controller can be in a different chunk.
        if (level != null && !level.isClientSide && !isRemoved()) {
            level.blockEntityChanged(worldPosition);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, MachineBatteryBlockEntity blockEntity) {
        if (level.isClientSide) {
            return;
        }

        long previousPower = blockEntity.energy.getPower();
        boolean previousRedstone = blockEntity.lastRedstone;
        blockEntity.lastRedstone = level.hasNeighborSignal(pos);
        int currentMode = blockEntity.getCurrentMode();
        blockEntity.handleModeTransition(currentMode);
        boolean inventoryChanged = false;

        long chargeItemDelta = HbmBatteryTransfer.chargeItemFromStorage(
                blockEntity.items.getStackInSlot(SLOT_CHARGE),
                blockEntity.energy,
                blockEntity.energy.getMaxPower());
        inventoryChanged |= chargeItemDelta != 0L;

        switch (currentMode) {
            case MODE_INPUT -> blockEntity.handleInputMode();
            case MODE_BUFFER -> blockEntity.handleBufferMode();
            case MODE_OUTPUT -> blockEntity.handleOutputMode();
            default -> {
            }
        }

        long chargeStorageDelta = HbmBatteryTransfer.chargeStorageFromItem(
                blockEntity.items.getStackInSlot(SLOT_DISCHARGE),
                blockEntity.energy,
                blockEntity.energy.getMaxPower());
        inventoryChanged |= chargeStorageDelta != 0L;

        blockEntity.updatePowerLog(previousPower);

        if (inventoryChanged || previousPower != blockEntity.energy.getPower() || previousRedstone != blockEntity.lastRedstone) {
            blockEntity.setChanged();
            level.updateNeighbourForOutputSignal(pos, state.getBlock());
        }

        blockEntity.networkPackNT(blockEntity.legacyNetworkPackRange());
    }

    protected int legacyNetworkPackRange() {
        return 20;
    }

    public int getComparatorPower() {
        long power = energy.getPower();
        if (power <= 0L || energy.getMaxPower() <= 0L) {
            return 0;
        }
        return Mth.clamp((int) ((double) power / (double) energy.getMaxPower() * 15.0D) + 1, 0, 15);
    }

    @Override
    public long transferPower(long power) {
        return batteryEnergy.transferPower(power);
    }

    @Override
    public long usePower(long power) {
        return batteryEnergy.usePower(power);
    }

    @Override
    public long getReceiverSpeed() {
        return batteryEnergy.getReceiverSpeed();
    }

    @Override
    public long getProviderSpeed() {
        return batteryEnergy.getProviderSpeed();
    }

    @Override
    public boolean canConnectEnergy(@Nullable Direction side) {
        // TileEntityMachineBattery explicitly returns true, including UNKNOWN.
        // The selected mode limits its external rates and membership instead.
        return true;
    }

    @Override
    public boolean allowDirectProvision() {
        // TileEntityBatteryBase deliberately excluded ordinary direct provision;
        // CableDiode remains its separate legacy direct-transfer special case.
        return false;
    }

    @Override
    public HbmEnergyReceiver.ConnectionPriority getPriority() {
        return batteryEnergy.getPriority();
    }

    @Override
    protected HbmEnergySideMode getEnergySideMode(@Nullable Direction side) {
        return switch (getCurrentMode()) {
            case MODE_INPUT -> HbmEnergySideMode.INPUT;
            case MODE_BUFFER -> HbmEnergySideMode.BOTH;
            case MODE_OUTPUT -> HbmEnergySideMode.OUTPUT;
            default -> HbmEnergySideMode.NONE;
        };
    }

    @Override
    protected void refreshEnergyNetworkSubscriptions() {
        if (shouldKeepEnergyNodeForMode(getCurrentMode())) {
            super.refreshEnergyNetworkSubscriptions();
        }
    }

    @Override
    protected boolean shouldCreateEnergyNode() {
        return level != null && shouldKeepEnergyNodeForMode(getCurrentMode());
    }

    @Override
    protected HbmEnergyNode createEnergyNode() {
        return HbmEnergyNode.withStandardLegacyConnections(worldPosition);
    }

    @Override
    protected boolean suppliesExternalInputsThroughNode() {
        return true;
    }

    @Override
    protected boolean shouldSubscribeAsProvider() {
        return getCurrentMode() == MODE_BUFFER;
    }

    @Override
    protected boolean shouldSubscribeAsReceiver() {
        return getCurrentMode() == MODE_BUFFER;
    }

    protected int getCurrentMode() {
        boolean powered = level != null && level.hasNeighborSignal(worldPosition);
        return clampMode(powered ? redHigh : redLow);
    }

    protected boolean shouldKeepEnergyNodeForMode(int currentMode) {
        return currentMode == MODE_BUFFER;
    }

    protected void handleModeTransition(int currentMode) {
        if (currentMode == lastMode) {
            return;
        }
        if (getPowerNet() != null) {
            getPowerNet().removeProvider(energy);
            getPowerNet().removeReceiver(energy);
        }
        unsubscribeEnergyProviderFromAllSides();
        unsubscribeEnergyReceiverFromAllSides();
        if (!shouldKeepEnergyNodeForMode(currentMode)) {
            removeEnergyNode();
        }
        lastMode = currentMode;
    }

    protected static short clampMode(short mode) {
        return mode >= MODE_INPUT && mode <= MODE_NONE ? mode : MODE_INPUT;
    }

    private static long maxPowerFor(BlockState state) {
        return state.getBlock() instanceof MachineBatteryBlock battery ? battery.maxPower() : MAX_POWER;
    }

    private static long maxReceiveFor(BlockState state) {
        return state.getBlock() instanceof MachineBatteryBlock battery ? battery.maxReceive() : MAX_RECEIVE;
    }

    private static long maxExtractFor(BlockState state) {
        return state.getBlock() instanceof MachineBatteryBlock battery ? battery.maxExtract() : MAX_EXTRACT;
    }

    private static short cycleMode(short mode) {
        short next = (short) (clampMode(mode) + 1);
        return next > MODE_NONE ? MODE_INPUT : next;
    }

    private static HbmEnergyReceiver.ConnectionPriority readLegacyPriority(CompoundTag tag) {
        if (tag.getTagType(TAG_PRIORITY) == Tag.TAG_STRING) {
            try {
                return sanitizeBatteryPriority(HbmEnergyReceiver.ConnectionPriority.valueOf(tag.getString(TAG_PRIORITY)));
            } catch (IllegalArgumentException ignored) {
                return HbmEnergyReceiver.ConnectionPriority.LOW;
            }
        }
        HbmEnergyReceiver.ConnectionPriority[] values = HbmEnergyReceiver.ConnectionPriority.values();
        int ordinal = tag.getInt(TAG_PRIORITY);
        return ordinal >= 0 && ordinal < values.length ? sanitizeBatteryPriority(values[ordinal]) : HbmEnergyReceiver.ConnectionPriority.LOW;
    }

    private static HbmEnergyReceiver.ConnectionPriority sanitizeBatteryPriority(HbmEnergyReceiver.ConnectionPriority priority) {
        if (priority == null
                || priority == HbmEnergyReceiver.ConnectionPriority.LOWEST
                || priority == HbmEnergyReceiver.ConnectionPriority.HIGHEST) {
            return HbmEnergyReceiver.ConnectionPriority.LOW;
        }
        return priority;
    }

    public ItemStackHandler getItems() {
        return items;
    }

    public List<ItemStack> getDrops() {
        return HbmInventoryMenuHelper.clearToDrops(items);
    }

    public ItemStack createPersistentBlockDrop(Item item) {
        ItemStack stack = new ItemStack(item);
        writePersistentStateToStack(stack);
        return stack;
    }

    public long getDelta() {
        return delta;
    }

    public long getPower() {
        return energy.getPower();
    }

    public long getMaxPower() {
        return energy.getMaxPower();
    }

    @Override
    public LegacyLookOverlay getLookOverlay(Level level, BlockPos viewedPos) {
        return LegacyLookOverlay.forBlock(this, LegacyLookOverlayLines.legacyBatteryEnergyStorage(getPower(), getMaxPower()));
    }

    public short getRedLow() {
        return redLow;
    }

    public short getRedHigh() {
        return redHigh;
    }

    public HbmEnergyReceiver.ConnectionPriority getBatteryPriority() {
        return batteryEnergy.getPriority();
    }

    public void cycleRedLowMode() {
        redLow = cycleMode(redLow);
        setChanged();
    }

    public void cycleRedHighMode() {
        redHigh = cycleMode(redHigh);
        setChanged();
    }

    public void cyclePriority() {
        batteryEnergy.setPriority(switch (batteryEnergy.getPriority()) {
            case LOW -> HbmEnergyReceiver.ConnectionPriority.NORMAL;
            case NORMAL -> HbmEnergyReceiver.ConnectionPriority.HIGH;
            default -> HbmEnergyReceiver.ConnectionPriority.LOW;
        });
        setChanged();
    }

    private void markSettingsChanged() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    private void setPriorityByLegacyOrdinal(int ordinal) {
        HbmEnergyReceiver.ConnectionPriority[] values = HbmEnergyReceiver.ConnectionPriority.values();
        batteryEnergy.setPriority(ordinal >= 0 && ordinal < values.length ? values[ordinal] : HbmEnergyReceiver.ConnectionPriority.LOW);
    }

    public int getPowerBarHeight(int maxHeight) {
        return energy.getMaxPower() <= 0L ? 0
                : Mth.clamp((int) ((double) energy.getPower() / (double) energy.getMaxPower() * maxHeight), 0, maxHeight);
    }

    public long getDeltaPerSecond() {
        return delta;
    }

    public Object[] getEnergyInfo() {
        return new Object[]{getPower(), getMaxPower()};
    }

    public Object[] getInfo() {
        return new Object[]{getPower(), getMaxPower()};
    }

    @Override
    public String[] getFunctionInfo() {
        return ror.getFunctionInfo();
    }

    @Override
    public String provideRORValue(String name) {
        return ror.provideValue(name);
    }

    @Override
    public String runRORFunction(String name, String[] params) {
        return ror.runFunction(name, params);
    }

    private RORDispatcher createRorDispatcher() {
        return RORDispatcher.builder()
                .value("fill", () -> Long.toString(getPower()))
                .value("fillpercent", () -> Long.toString(getPower() * 100L / Math.max(getMaxPower(), 1L)))
                .value("delta", () -> Long.toString(delta))
                .function("setmode", this::runRorSetMode,
                        "mode (0-3)",
                        "mode" + RORInteractive.PARAM_SEPARATOR + "fallback (0-3)")
                .function("setredmode", this::runRorSetRedMode,
                        "mode (0-3)",
                        "mode" + RORInteractive.PARAM_SEPARATOR + "fallback (0-3)")
                .function("setpriority", this::runRorSetPriority, "priority (0-2)")
                .build();
    }

    protected void handleInputMode() {
        subscribeEnergyReceiverToAllSides();
    }

    @Override
    protected boolean isEnergyPortKeepalive() {
        // TileEntityMachineBattery retries every adjacent input subscription on every legacy tick.
        // This remains necessary after buffer mode removes its local node and Nodespace rebuilds
        // the neighboring cable network during the intervening nodespace tick.
        return getCurrentMode() == MODE_INPUT || super.isEnergyPortKeepalive();
    }

    protected void handleBufferMode() {
        refreshEnergyNodeState();
        refreshEnergyNetworkSubscriptions();
    }

    protected void handleOutputMode() {
        if (level != null) {
            HbmEnergyUtil.tryProvideToAllNeighbors(level, worldPosition, energy);
        }
    }

    private String runRorSetMode(String[] params) {
        if (params.length > 0) {
            short mode = (short) RORInteractive.parseInt(params[0], MODE_INPUT, MODE_NONE);
            if (mode != redLow) {
                redLow = mode;
            } else if (params.length > 1) {
                redLow = (short) RORInteractive.parseInt(params[1], MODE_INPUT, MODE_NONE);
            }
            setChanged();
        }
        return null;
    }

    private String runRorSetRedMode(String[] params) {
        if (params.length > 0) {
            short mode = (short) RORInteractive.parseInt(params[0], MODE_INPUT, MODE_NONE);
            if (mode != redHigh) {
                redHigh = mode;
            } else if (params.length > 1) {
                redHigh = (short) RORInteractive.parseInt(params[1], MODE_INPUT, MODE_NONE);
            }
            setChanged();
        }
        return null;
    }

    private String runRorSetPriority(String[] params) {
        if (params.length > 0) {
            setPriorityByLegacyOrdinal(RORInteractive.parseInt(params[0], 0, 2) + 1);
            setChanged();
        }
        return null;
    }

    public void handleClientControl(ServerPlayer player, CompoundTag tag) {
        switch (tag.getInt(TAG_CONTROL)) {
            case CONTROL_RED_LOW -> cycleRedLowMode();
            case CONTROL_RED_HIGH -> cycleRedHighMode();
            case CONTROL_PRIORITY -> cyclePriority();
            default -> receiveControl(player, tag);
        }
    }

    @Override
    public boolean hasPermission(Player player) {
        return player != null && !isRemoved();
    }

    @Override
    public void receiveControl(CompoundTag data) {
        boolean changed = false;
        if (data.contains("low")) {
            redLow = cycleMode(redLow);
            changed = true;
        }
        if (data.contains("high")) {
            redHigh = cycleMode(redHigh);
            changed = true;
        }
        if (data.contains("priority")) {
            batteryEnergy.setPriority(switch (batteryEnergy.getPriority()) {
                case LOW -> HbmEnergyReceiver.ConnectionPriority.NORMAL;
                case NORMAL -> HbmEnergyReceiver.ConnectionPriority.HIGH;
                default -> HbmEnergyReceiver.ConnectionPriority.LOW;
            });
            changed = true;
        }
        if (changed) {
            markSettingsChanged();
        }
    }

    @Override
    public void receiveControl(Player player, CompoundTag data) {
        if (hasPermission(player)) {
            receiveControl(data);
        }
    }

    @Override
    public CompoundTag getSettings(Level level, BlockPos pos) {
        CompoundTag data = new CompoundTag();
        data.putShort(TAG_RED_LOW, redLow);
        data.putShort(TAG_RED_HIGH, redHigh);
        data.putByte(TAG_PRIORITY, (byte) batteryEnergy.getPriority().ordinal());
        return data;
    }

    @Override
    public void pasteSettings(CompoundTag tag, int index, Level level, Player player, BlockPos pos) {
        if (tag.contains(TAG_RED_LOW)) {
            redLow = clampMode(tag.getShort(TAG_RED_LOW));
        }
        if (tag.contains(TAG_RED_HIGH)) {
            redHigh = clampMode(tag.getShort(TAG_RED_HIGH));
        }
        if (tag.contains(TAG_PRIORITY)) {
            batteryEnergy.setPriority(readLegacyPriority(tag));
        }
        markSettingsChanged();
    }

    @Override
    public void writePersistentState(CompoundTag persistent) {
        if (getPower() == 0L && previousPowerState == 0L
                && redLow == MODE_INPUT
                && redHigh == MODE_OUTPUT
                && batteryEnergy.getPriority() == HbmEnergyReceiver.ConnectionPriority.LOW
                && !hasCustomName()) {
            return;
        }
        persistent.putLong("power", getPower());
        persistent.putLong("prevPowerState", previousPowerState);
        persistent.putShort(TAG_RED_LOW, redLow);
        persistent.putShort(TAG_RED_HIGH, redHigh);
        persistent.putInt(TAG_PRIORITY, batteryEnergy.getPriority().ordinal());
        if (hasCustomName()) {
            persistent.putString(TAG_CUSTOM_NAME, customName);
        }
    }

    @Override
    public void readPersistentState(CompoundTag persistent) {
        energy.setPower(persistent.getLong("power"));
        previousPowerState = persistent.getLong("prevPowerState");
        redLow = persistent.contains(TAG_RED_LOW) ? clampMode(persistent.getShort(TAG_RED_LOW)) : MODE_INPUT;
        redHigh = persistent.contains(TAG_RED_HIGH) ? clampMode(persistent.getShort(TAG_RED_HIGH)) : MODE_OUTPUT;
        if (persistent.contains(TAG_PRIORITY)) {
            batteryEnergy.setPriority(readLegacyPriority(persistent));
        }
        customName = persistent.contains(TAG_CUSTOM_NAME, Tag.TAG_STRING)
                ? persistent.getString(TAG_CUSTOM_NAME) : null;
        markSettingsChanged();
    }

    public static CompoundTag controlTag(int control) {
        CompoundTag tag = new CompoundTag();
        tag.putInt(TAG_CONTROL, control);
        return tag;
    }

    @Override
    public Component getDisplayName() {
        return hasCustomName() ? Component.literal(customName) : Component.translatable("container.hbm_ntm_rebirth.battery");
    }

    public void setCustomName(String name) {
        customName = name;
        setChanged();
        syncToClient();
    }

    private void syncToClient() {
        if (level != null && !level.isClientSide) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    private boolean hasCustomName() {
        return customName != null && !customName.isEmpty();
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new MachineBatteryMenu(containerId, inventory, this);
    }

    private void updatePowerLog(long previousPower) {
        long currentPower = energy.getPower();
        long average = averagePowerForLog(currentPower, previousPower);
        delta = average - powerLog[0];
        System.arraycopy(powerLog, 1, powerLog, 0, powerLog.length - 1);
        powerLog[powerLog.length - 1] = average;
        previousPowerState = currentPower;
    }

    protected long averagePowerForLog(long currentPower, long previousPower) {
        return (currentPower + previousPower) / 2L;
    }

    @Override
    public void provideExtraInfo(CompoundTag data) {
        super.provideExtraInfo(data);
        data.putLong(CompatEnergyControl.L_DIFF_HE, (powerLog[0] - powerLog[powerLog.length - 1]) / 20L);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        HbmInventoryMenuHelper.saveLegacyItemsCompoundToTag(tag, TAG_INVENTORY, items);
        tag.putShort(TAG_RED_LOW, redLow);
        tag.putShort(TAG_RED_HIGH, redHigh);
        tag.putBoolean(TAG_LAST_REDSTONE, lastRedstone);
        tag.putString(TAG_PRIORITY, batteryEnergy.getPriority().name());
        if (hasCustomName()) {
            tag.putString(TAG_CUSTOM_NAME, customName);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
            HbmInventoryMenuHelper.loadLegacyOrForgeItemsCompound(tag, TAG_INVENTORY, items);
        if (tag.contains("power")) {
            energy.setPower(tag.getLong("power"));
        }
        redLow = clampMode(tag.getShort(TAG_RED_LOW));
        redHigh = clampMode(tag.getShort(TAG_RED_HIGH));
        lastRedstone = tag.getBoolean(TAG_LAST_REDSTONE);
        delta = 0L;
        previousPowerState = 0L;
        Arrays.fill(powerLog, 0L);
        lastMode = -1;
        if (tag.contains(TAG_PRIORITY)) {
            batteryEnergy.setPriority(readLegacyPriority(tag));
        }
        customName = tag.contains(TAG_CUSTOM_NAME, Tag.TAG_STRING) ? tag.getString(TAG_CUSTOM_NAME) : null;
    }

    @Override
    public CompoundTag getClientSyncTag() {
        CompoundTag tag = super.getClientSyncTag();
        tag.putLong("Delta", delta);
        tag.putShort(TAG_RED_LOW, redLow);
        tag.putShort(TAG_RED_HIGH, redHigh);
        tag.putByte(TAG_PRIORITY, (byte) batteryEnergy.getPriority().ordinal());
        if (hasCustomName()) {
            tag.putString(TAG_CUSTOM_NAME, customName);
        }
        return tag;
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        super.handleClientSyncTag(tag);
        if (tag.contains("Delta", Tag.TAG_LONG)) {
            delta = tag.getLong("Delta");
        }
        if (tag.contains(TAG_RED_LOW, Tag.TAG_SHORT)) {
            redLow = clampMode(tag.getShort(TAG_RED_LOW));
        }
        if (tag.contains(TAG_RED_HIGH, Tag.TAG_SHORT)) {
            redHigh = clampMode(tag.getShort(TAG_RED_HIGH));
        }
        if (tag.contains(TAG_PRIORITY)) {
            batteryEnergy.setPriority(readLegacyPriority(tag));
        }
        customName = tag.contains(TAG_CUSTOM_NAME, Tag.TAG_STRING) ? tag.getString(TAG_CUSTOM_NAME) : null;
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
        // TileEntityMachineBattery#serialize: loaded-tile flags precede live energy and mode state.
        writeLegacyLoadedTileBinary(data);
        data.writeLong(energy.getPower());
        data.writeLong(delta);
        data.writeShort(redLow);
        data.writeShort(redHigh);
        data.writeByte(batteryEnergy.getPriority().ordinal());
    }

    @Override
    public void deserializeLegacyBufPacket(FriendlyByteBuf data) {
        readLegacyLoadedTileBinary(data);
        energy.setPower(data.readLong());
        delta = data.readLong();
        redLow = clampMode(data.readShort());
        redHigh = clampMode(data.readShort());
        HbmEnergyReceiver.ConnectionPriority[] priorities = HbmEnergyReceiver.ConnectionPriority.values();
        int ordinal = data.readByte();
        batteryEnergy.setPriority(ordinal >= 0 && ordinal < priorities.length
                ? priorities[ordinal] : HbmEnergyReceiver.ConnectionPriority.LOW);
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        itemHandler = LazyOptional.of(() -> items);
        topItemHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> new BatterySidedItemHandler(items, SLOTS_TOP));
        bottomItemHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> new BatterySidedItemHandler(items, SLOTS_BOTTOM));
        sideItemHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> new BatterySidedItemHandler(items, SLOTS_SIDE));
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        itemHandler.invalidate();
        topItemHandler.invalidate();
        bottomItemHandler.invalidate();
        sideItemHandler.invalidate();
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.ITEM_HANDLER) {
            return getItemHandler(side).cast();
        }
        return super.getCapability(capability, side);
    }

    private LazyOptional<IItemHandler> getItemHandler(@Nullable Direction side) {
        if (side == null) {
            return itemHandler;
        }
        if (side == Direction.UP) {
            return topItemHandler;
        }
        if (side == Direction.DOWN) {
            return bottomItemHandler;
        }
        return sideItemHandler;
    }

    private final class BatterySidedItemHandler implements IItemHandler {
        private final ItemStackHandler items;
        private final int[] slots;

        private BatterySidedItemHandler(ItemStackHandler items, int[] slots) {
            this.items = items;
            this.slots = slots;
        }

        @Override
        public int getSlots() {
            return slots.length;
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            return items.getStackInSlot(mapSlot(slot));
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            if (isRemoved()) return stack;
            int mappedSlot = mapSlot(slot);
            if (!items.isItemValid(mappedSlot, stack)) {
                return stack;
            }
            return items.insertItem(mappedSlot, stack, simulate);
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (isRemoved()) return ItemStack.EMPTY;
            int mappedSlot = mapSlot(slot);
            ItemStack stack = items.getStackInSlot(mappedSlot);
            if (!canExtract(mappedSlot, stack)) {
                return ItemStack.EMPTY;
            }
            return items.extractItem(mappedSlot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return items.getSlotLimit(mapSlot(slot));
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return !isRemoved() && items.isItemValid(mapSlot(slot), stack);
        }

        private int mapSlot(int slot) {
            if (slot < 0 || slot >= slots.length) {
                throw new RuntimeException("Slot " + slot + " not in valid range - [0," + slots.length + ")");
            }
            return slots[slot];
        }

        private static boolean canExtract(int slot, ItemStack stack) {
            if (stack.isEmpty() || !(stack.getItem() instanceof HbmChargeableItem battery)) return false;
            return switch (slot) {
                case SLOT_DISCHARGE -> battery.getCharge(stack) == 0L;
                case SLOT_CHARGE -> battery.getCharge(stack) == battery.getMaxCharge(stack);
                default -> false;
            };
        }
    }

    protected static class BatteryEnergyStorage extends HbmEnergyStorage {
        private HbmEnergyReceiver.ConnectionPriority priority = HbmEnergyReceiver.ConnectionPriority.LOW;
        private IntSupplier modeSupplier = () -> MODE_NONE;
        private Runnable onTransfer = () -> {};

        protected BatteryEnergyStorage(long maxPower, long maxReceive, long maxExtract) {
            super(maxPower, maxReceive, maxExtract);
        }

        protected void bindModeSupplier(IntSupplier modeSupplier) {
            this.modeSupplier = modeSupplier == null ? () -> MODE_NONE : modeSupplier;
        }

        @Override
        public long transferPower(long offered) {
            if (offered <= 0L) return 0L;
            long accepted = Math.min(offered, Math.max(0L, getMaxPower() - getPower()));
            if (accepted > 0L) {
                setPower(getPower() + accepted);
                onTransfer.run();
            }
            return offered - accepted;
        }

        @Override
        public long usePower(long requested) {
            if (requested <= 0L) return 0L;
            long used = Math.min(requested, getPower());
            if (used > 0L) {
                setPower(getPower() - used);
                onTransfer.run();
            }
            return used;
        }

        @Override
        public long getReceiverSpeed() {
            int mode = modeSupplier.getAsInt();
            return mode == MODE_INPUT || mode == MODE_BUFFER ? super.getReceiverSpeed() : 0L;
        }

        @Override
        public long getProviderSpeed() {
            int mode = modeSupplier.getAsInt();
            return mode == MODE_OUTPUT || mode == MODE_BUFFER ? super.getProviderSpeed() : 0L;
        }

        @Override
        public HbmEnergyReceiver.ConnectionPriority getPriority() {
            return priority;
        }

        protected void setPriority(HbmEnergyReceiver.ConnectionPriority priority) {
            this.priority = sanitizeBatteryPriority(priority);
        }
    }
}
