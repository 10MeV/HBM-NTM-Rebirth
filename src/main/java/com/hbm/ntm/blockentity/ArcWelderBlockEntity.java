package com.hbm.ntm.blockentity;

import com.hbm.ntm.block.HorizontalMachineBlock;
import com.hbm.ntm.energy.ForgeEnergyAdapter;
import com.hbm.ntm.energy.HbmEnergyPortInspectable;
import com.hbm.ntm.energy.HbmEnergyReceiver;
import com.hbm.ntm.energy.HbmEnergyStorage;
import com.hbm.ntm.energy.HbmEnergyUtil;
import com.hbm.ntm.energy.HbmEnergyUtil.EnergyPort;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.ForgeRecipeFluidHandlerAdapter;
import com.hbm.ntm.fluid.HbmFluidItemTransfer;
import com.hbm.ntm.fluid.HbmFluidPortSubscriptionTracker;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluidUtil.FluidPort;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.HbmStandardFluidReceiver;
import com.hbm.ntm.fluid.LegacyFluidTankPacket;
import com.hbm.ntm.item.ItemMachineUpgrade;
import com.hbm.ntm.item.ItemMachineUpgrade.UpgradeType;
import com.hbm.ntm.menu.ArcWelderMenu;
import com.hbm.ntm.network.HbmLegacyLoadedTile;
import com.hbm.ntm.network.HbmLegacyLoadedTileState;
import com.hbm.ntm.particle.ParticleUtil;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.recipe.GenericMachineRecipeRuntime;
import com.hbm.ntm.recipe.GenericMachineRecipeRuntime.ProcessingFactors;
import com.hbm.ntm.recipe.GenericMachineRecipeRuntime.ProcessingResult;
import com.hbm.ntm.recipe.HbmIngredient;
import com.hbm.ntm.recipe.LegacyMachineUpgradeManager;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import com.hbm.ntm.util.LegacyUpgradeSlotSound;
import com.hbm.ntm.multiblock.LegacyProxyDelegateProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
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
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class ArcWelderBlockEntity extends BlockEntity implements MenuProvider, HbmEnergyReceiver,
        HbmEnergyPortInspectable,
        HbmStandardFluidReceiver, HbmLegacyLoadedTile, LegacyProxyDelegateProvider {
    private static final String TAG_INVENTORY = "items";
    private static final String TAG_CUSTOM_NAME = "name";
    private static final String TAG_ENERGY = "Energy";
    private static final String TAG_LEGACY_POWER = "power";
    private static final String TAG_LEGACY_MAX_POWER = "maxPower";
    private static final String TAG_PROGRESS = "progress";
    private static final String TAG_PROCESS_TIME = "processTime";
    private static final String TAG_TANK = "t";
    private static final String TAG_DID_PROCESS = "DidProcess";
    private static final String TAG_SYNC_CONSUMPTION = "syncConsumption";
    private static final String TAG_SYNC_DISPLAY = "syncDisplay";
    private static final long DEFAULT_MAX_POWER = 2_000L;
    private static final int TANK_CAPACITY = 24_000;

    public static final int SLOT_INPUT_0 = 0;
    public static final int SLOT_INPUT_1 = 1;
    public static final int SLOT_INPUT_2 = 2;
    public static final int SLOT_OUTPUT = 3;
    public static final int SLOT_BATTERY = 4;
    public static final int SLOT_FLUID_IDENTIFIER = 5;
    public static final int SLOT_UPGRADE_0 = 6;
    public static final int SLOT_UPGRADE_1 = 7;
    public static final int[] INPUT_SLOTS = new int[] { SLOT_INPUT_0, SLOT_INPUT_1, SLOT_INPUT_2 };
    public static final int[] OUTPUT_SLOTS = new int[] { SLOT_OUTPUT };

    private static final Map<UpgradeType, Integer> VALID_UPGRADES = Map.of(
            UpgradeType.SPEED, 3,
            UpgradeType.POWER, 3,
            UpgradeType.OVERDRIVE, 3);
    private static final List<HbmFluidTank> NO_TANKS = List.of();

    private final HbmLegacyLoadedTileState legacyLoadedTile = new HbmLegacyLoadedTileState();
    private final LegacyMachineUpgradeManager.SlotCache upgradeSlotCache =
            new LegacyMachineUpgradeManager.SlotCache(SLOT_UPGRADE_1 - SLOT_UPGRADE_0 + 1);
    private final ItemStackHandler items = new ItemStackHandler(8) {
        @Override
        protected void onContentsChanged(int slot) {
            if (slot >= SLOT_UPGRADE_0 && slot <= SLOT_UPGRADE_1) {
                invalidateUpgradeLevels();
            }
            setChanged();
            LegacyUpgradeSlotSound.playIfUpgrade(ArcWelderBlockEntity.this, slot, getStackInSlot(slot),
                    SLOT_UPGRADE_0, SLOT_UPGRADE_1, 0.5D, 1.0F, 1.0F);
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return switch (slot) {
                case SLOT_INPUT_0, SLOT_INPUT_1, SLOT_INPUT_2 -> true;
                case SLOT_BATTERY, SLOT_FLUID_IDENTIFIER -> true;
                case SLOT_UPGRADE_0, SLOT_UPGRADE_1 -> stack.getItem() instanceof ItemMachineUpgrade;
                default -> false;
            };
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return isItemValid(slot, stack) ? super.insertItem(slot, stack, simulate) : stack;
        }
    };
    private final HbmEnergyStorage energy = new HbmEnergyStorage(DEFAULT_MAX_POWER, DEFAULT_MAX_POWER, 0L);
    private final HbmFluidTank inputTank = new HbmFluidTank(HbmFluids.NONE, TANK_CAPACITY);
    private final List<HbmFluidTank> inputTankList = List.of(inputTank);
    /** Full inventory capability for menu/internal callers (side == null only). */
    private final LazyOptional<IItemHandler> internalItemHandler = LazyOptional.of(() -> items);
    /** Core's legacy ISidedInventory view: middle input and product output only. */
    private final LazyOptional<IItemHandler> externalItemHandler = LazyOptional.of(() ->
            new ArcWelderAccessibleItemHandler(SLOT_INPUT_1, SLOT_OUTPUT));
    private final LazyOptional<IEnergyStorage> energyHandler = LazyOptional.of(() -> new ForgeEnergyAdapter(energy, true, false));
    private final LazyOptional<IFluidHandler> fluidHandler = LazyOptional.of(() ->
            ForgeRecipeFluidHandlerAdapter.create(inputTankList, NO_TANKS, 0, this::onFluidContentsChanged, this::isLoaded));
    private final HbmFluidPortSubscriptionTracker fluidPortSubscriptions = new HbmFluidPortSubscriptionTracker();
    private final ProxyCapabilityDelegate redProxyDelegate = new ProxyCapabilityDelegate(SLOT_INPUT_0);
    private final ProxyCapabilityDelegate yellowProxyDelegate = new ProxyCapabilityDelegate(SLOT_INPUT_1);
    private final ProxyCapabilityDelegate greenProxyDelegate = new ProxyCapabilityDelegate(SLOT_INPUT_2);

    private int progress;
    private int processTime = 1;
    private long consumption = 100L;
    private boolean didProcess;
    private String selectedRecipe = GenericMachineRecipeRuntime.NULL_RECIPE;
    private ItemStack displayStack = ItemStack.EMPTY;
    private String customName;
    private boolean upgradeLevelsDirty = true;
    private int cachedSpeedLevel;
    private int cachedPowerLevel;
    private int cachedOverdriveLevel;
    private long appliedMaxPower = Long.MIN_VALUE;

    public ArcWelderBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ARC_WELDER.get(), pos, state);
        energy.setLoadedCheck(this::isLoaded);
    }

    @Override
    public HbmLegacyLoadedTileState getLegacyLoadedTileState() {
        return legacyLoadedTile;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ArcWelderBlockEntity arcWelder) {
        long oldPower = arcWelder.energy.getPower();
        int oldProgress = arcWelder.progress;
        int oldProcessTime = arcWelder.processTime;
        long oldConsumption = arcWelder.consumption;
        boolean oldDidProcess = arcWelder.didProcess;
        FluidType oldType = arcWelder.inputTank.getTankType();
        int oldFill = arcWelder.inputTank.getFill();

        HbmEnergyUtil.chargeStorageFromItem(arcWelder.items.getStackInSlot(SLOT_BATTERY),
                arcWelder.energy, arcWelder.energy.getReceiverSpeed());
        HbmFluidItemTransfer.setTankTypeFromIdentifierSlot(arcWelder.items, SLOT_FLUID_IDENTIFIER,
                arcWelder.inputTank, level, pos);
        if (level.getGameTime() % 20L == 0L) {
            HbmEnergyUtil.subscribeReceiverToPorts(level, pos, arcWelder.connectionEnergyPorts(state), arcWelder);
            arcWelder.fluidPortSubscriptions.refreshReceiver(level, pos, arcWelder.connectionFluidPorts(state),
                    arcWelder.inputTank, arcWelder);
        }

        boolean changed = arcWelder.tickRecipe(level);
        if (arcWelder.didProcess && level.getGameTime() % 2L == 0L) {
            arcWelder.spawnWeldingParticles(level, state);
        }
        changed |= oldPower != arcWelder.energy.getPower()
                || oldProgress != arcWelder.progress
                || oldProcessTime != arcWelder.processTime
                || oldConsumption != arcWelder.consumption
                || oldDidProcess != arcWelder.didProcess
                || oldType != arcWelder.inputTank.getTankType()
                || oldFill != arcWelder.inputTank.getFill();

        if (changed) {
            arcWelder.setChanged();
        }
        arcWelder.networkPackNT(25);
        if (changed) {
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    public ItemStackHandler getItems() {
        return items;
    }

    public HbmEnergyStorage getEnergyStorage() {
        return energy;
    }

    public HbmFluidTank getInputTank() {
        return inputTank;
    }

    public int getProgress() {
        return progress;
    }

    public int getProcessTime() {
        return processTime;
    }

    public long getConsumption() {
        return consumption;
    }

    public boolean isProcessing() {
        return didProcess;
    }

    @Nullable
    public GenericMachineRecipe getSelectedRecipeDefinition() {
        if (level == null) {
            return null;
        }
        return GenericMachineRecipeRuntime.findByInternalName(level, GenericMachineRecipe.Machine.ARC_WELDER, selectedRecipe);
    }

    public ItemStack getDisplayOutput() {
        return displayStack;
    }

    private ItemStack computeDisplayOutput() {
        GenericMachineRecipe recipe = getDisplayRecipeDefinition();
        if (recipe == null || recipe.getItemOutputs().isEmpty()) {
            return ItemStack.EMPTY;
        }
        return recipe.getItemOutputs().get(0);
    }

    @Nullable
    private GenericMachineRecipe getDisplayRecipeDefinition() {
        if (level == null) {
            return null;
        }
        for (GenericMachineRecipe recipe : GenericMachineRecipeRuntime.recipes(level, GenericMachineRecipe.Machine.ARC_WELDER)) {
            if (matchesDisplayInputs(recipe)) {
                return recipe;
            }
        }
        return null;
    }

    private boolean matchesDisplayInputs(GenericMachineRecipe recipe) {
        List<HbmIngredient> inputs = recipe.getItemInputs();
        if (inputs.size() > INPUT_SLOTS.length) {
            return false;
        }
        boolean[] usedSlots = new boolean[INPUT_SLOTS.length];
        return matchesDisplayInputsRecursive(inputs, usedSlots, 0);
    }

    private boolean matchesDisplayInputsRecursive(List<HbmIngredient> inputs, boolean[] usedSlots, int inputIndex) {
        if (inputIndex >= inputs.size()) {
            return true;
        }
        HbmIngredient input = inputs.get(inputIndex);
        for (int slotIndex = 0; slotIndex < INPUT_SLOTS.length; slotIndex++) {
            if (usedSlots[slotIndex]) {
                continue;
            }
            ItemStack stack = items.getStackInSlot(INPUT_SLOTS[slotIndex]);
            if (stack.isEmpty() || !input.test(stack)) {
                continue;
            }
            usedSlots[slotIndex] = true;
            if (matchesDisplayInputsRecursive(inputs, usedSlots, inputIndex + 1)) {
                return true;
            }
            usedSlots[slotIndex] = false;
        }
        return false;
    }

    public List<ItemStack> getDrops() {
        return HbmInventoryMenuHelper.clearToDrops(items);
    }

    private boolean tickRecipe(Level level) {
        didProcess = false;
        GenericMachineRecipe recipe = selectCurrentRecipe(level);
        if (recipe == null) {
            selectedRecipe = GenericMachineRecipeRuntime.NULL_RECIPE;
            progress = 0;
            processTime = 1;
            consumption = 100L;
            updateDynamicCapacity(null);
            return false;
        }

        selectedRecipe = recipe.getInternalName();
        UpgradeFactors factors = upgradeFactors(recipe);
        processTime = factors.processTime();
        consumption = factors.consumption();
        updateDynamicCapacity(recipe);

        ProcessingResult result = GenericMachineRecipeRuntime.update(level, GenericMachineRecipe.Machine.ARC_WELDER,
                selectedRecipe, progress / (double) Math.max(processTime, 1), ItemStack.EMPTY, energy, items,
                INPUT_SLOTS, OUTPUT_SLOTS, inputTanksFor(recipe), NO_TANKS,
                new ProcessingFactors(factors.progressPerTick(), factors.powerMultiplier()), true, TANK_CAPACITY, worldPosition);
        selectedRecipe = result.selectedRecipe();
        didProcess = result.didProcess();
        progress = (int) Math.round(result.progress() * Math.max(processTime, 1));
        if (result.recipe() == null) {
            progress = 0;
        }
        return result.changed();
    }

    private void spawnWeldingParticles(Level level, BlockState state) {
        Direction dir = state.getValue(HorizontalMachineBlock.FACING);
        double x = worldPosition.getX() + 0.5D - dir.getStepX() * 0.5D;
        double y = worldPosition.getY() + 1.25D;
        double z = worldPosition.getZ() + 0.5D - dir.getStepZ() * 0.5D;
        if (level.getGameTime() % 20L == 0L) {
            ParticleUtil.spawnTau(level, x, y, z, 5, false);
        } else {
            ParticleUtil.spawnHadron(level, x, y, z);
        }
    }

    @Nullable
    private GenericMachineRecipe selectCurrentRecipe(Level level) {
        for (GenericMachineRecipe recipe : GenericMachineRecipeRuntime.recipes(level, GenericMachineRecipe.Machine.ARC_WELDER)) {
            if (GenericMachineRecipeRuntime.canProcess(recipe, items, INPUT_SLOTS, OUTPUT_SLOTS,
                    inputTanksFor(recipe), NO_TANKS)) {
                return recipe;
            }
        }
        return null;
    }

    private List<HbmFluidTank> inputTanksFor(GenericMachineRecipe recipe) {
        return recipe.getFluidInputs().isEmpty() ? NO_TANKS : inputTankList;
    }

    private UpgradeFactors upgradeFactors(GenericMachineRecipe recipe) {
        refreshUpgradeLevels();
        int redLevel = cachedSpeedLevel;
        int blueLevel = cachedPowerLevel;
        int blackLevel = cachedOverdriveLevel;

        int legacyProcessTime = recipe.getDuration()
                - (recipe.getDuration() * redLevel / 6)
                + (recipe.getDuration() * blueLevel / 3);
        legacyProcessTime = Math.max(1, legacyProcessTime);
        long legacyConsumption = recipe.getPower()
                + (recipe.getPower() * redLevel)
                - (recipe.getPower() * blueLevel / 6);
        legacyConsumption = Math.max(0L, legacyConsumption);
        legacyConsumption = legacyConsumption << blackLevel;
        double speed = (1.0D + blackLevel) * recipe.getDuration() / (double) legacyProcessTime;
        double power = recipe.getPower() <= 0L ? 0.0D : legacyConsumption / (double) recipe.getPower();
        return new UpgradeFactors(legacyProcessTime, legacyConsumption, speed, power);
    }

    private void refreshUpgradeLevels() {
        if (!upgradeLevelsDirty) {
            return;
        }
        LegacyMachineUpgradeManager.Levels levels =
                upgradeSlotCache.get(items, SLOT_UPGRADE_0, SLOT_UPGRADE_1, VALID_UPGRADES);
        cachedSpeedLevel = Math.min(levels.getLevel(UpgradeType.SPEED), 3);
        cachedPowerLevel = Math.min(levels.getLevel(UpgradeType.POWER), 3);
        cachedOverdriveLevel = Math.min(levels.getLevel(UpgradeType.OVERDRIVE), 3);
        upgradeLevelsDirty = false;
    }

    private void invalidateUpgradeLevels() {
        upgradeLevelsDirty = true;
        upgradeSlotCache.invalidate();
    }

    private void updateDynamicCapacity(@Nullable GenericMachineRecipe recipe) {
        applyDynamicCapacity(recipe == null ? DEFAULT_MAX_POWER : consumption * 20L);
    }

    private void applyDynamicCapacity(long targetBase) {
        long targetMax = Math.max(Math.max(targetBase, DEFAULT_MAX_POWER), energy.getPower());
        if (appliedMaxPower == targetMax && energy.getMaxPower() == targetMax
                && energy.getReceiverSpeed() == targetMax && energy.getProviderSpeed() == 0L) {
            return;
        }
        energy.setMaxPower(targetMax);
        energy.setTransferRates(targetMax, 0L);
        appliedMaxPower = targetMax;
    }

    private List<EnergyPort> connectionEnergyPorts(BlockState state) {
        Direction dir = state.getValue(HorizontalMachineBlock.FACING);
        Direction rot = dir.getClockWise();
        List<EnergyPort> ports = new ArrayList<>();
        for (PortOffset offset : legacyConnectionOffsets(dir, rot)) {
            ports.add(EnergyPort.of(offset.x(), 0, offset.z(), offset.direction()));
        }
        return ports;
    }

    @Override
    public HbmEnergyUtil.PortSetSnapshot inspectEnergyPorts() {
        return level == null
                ? new HbmEnergyUtil.PortSetSnapshot(0, 0, 0, 0, 0, 0, 0L, 0L)
                : HbmEnergyUtil.inspectPorts(level, worldPosition, connectionEnergyPorts(getBlockState()));
    }

    private List<FluidPort> connectionFluidPorts(BlockState state) {
        Direction dir = state.getValue(HorizontalMachineBlock.FACING);
        Direction rot = dir.getClockWise();
        List<FluidPort> ports = new ArrayList<>();
        for (PortOffset offset : legacyConnectionOffsets(dir, rot)) {
            ports.add(FluidPort.of(offset.x(), 0, offset.z(), offset.direction()));
        }
        return ports;
    }

    private static List<PortOffset> legacyConnectionOffsets(Direction dir, Direction rot) {
        return List.of(
                port(dir, 1, rot, 0, dir),
                port(dir, 1, rot, 1, dir),
                port(dir, 1, rot, -1, dir),
                port(dir, -2, rot, 0, dir.getOpposite()),
                port(dir, -2, rot, 1, dir.getOpposite()),
                port(dir, -2, rot, -1, dir.getOpposite()),
                port(dir, 0, rot, 2, rot),
                port(dir, -1, rot, 2, rot),
                port(dir, 0, rot, -2, rot.getOpposite()),
                port(dir, -1, rot, -2, rot.getOpposite()));
    }

    private static PortOffset port(Direction dir, int forward, Direction rot, int side, Direction face) {
        return new PortOffset(dir.getStepX() * forward + rot.getStepX() * side,
                dir.getStepZ() * forward + rot.getStepZ() * side, face);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        writeLegacyLoadedTileNbt(tag);
        HbmInventoryMenuHelper.saveLegacyItemsToTag(tag, items);
        if (customName != null && !customName.isBlank()) {
            tag.putString(TAG_CUSTOM_NAME, customName);
        }
        tag.put(TAG_ENERGY, energy.serializeNBT());
        tag.putLong(TAG_LEGACY_POWER, energy.getPower());
        tag.putLong(TAG_LEGACY_MAX_POWER, energy.getMaxPower());
        tag.putInt(TAG_PROGRESS, progress);
        tag.putInt(TAG_PROCESS_TIME, processTime);
        inputTank.writeToNbt(tag, TAG_TANK);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        readLegacyLoadedTileNbt(tag);
        HbmInventoryMenuHelper.loadLegacyOrForgeItemsCompound(tag, TAG_INVENTORY, items);
        customName = tag.contains(TAG_CUSTOM_NAME, Tag.TAG_STRING) ? tag.getString(TAG_CUSTOM_NAME) : null;
        // Legacy dynamic capacity retains stored power before restoring the energy buffer.
        long savedPower = tag.contains(TAG_ENERGY)
                ? tag.getCompound(TAG_ENERGY).getLong(HbmEnergyStorage.DEFAULT_POWER_TAG)
                : tag.getLong(TAG_LEGACY_POWER);
        energy.setMaxPower(Math.max(DEFAULT_MAX_POWER,
                Math.max(tag.getLong(TAG_LEGACY_MAX_POWER), savedPower)));
        if (tag.contains(TAG_ENERGY)) {
            energy.deserializeNBT(tag.getCompound(TAG_ENERGY));
        } else if (tag.contains(TAG_LEGACY_POWER)) {
            energy.setPower(tag.getLong(TAG_LEGACY_POWER));
        }
        progress = tag.getInt(TAG_PROGRESS);
        processTime = Math.max(1, tag.getInt(TAG_PROCESS_TIME));
        didProcess = false;
        if (tag.contains(TAG_TANK)) {
            inputTank.readFromNbt(tag, TAG_TANK);
        }
        invalidateUpgradeLevels();
        appliedMaxPower = Long.MIN_VALUE;
    }

    @Override
    public CompoundTag getUpdateTag() {
        return getClientSyncTag();
    }

    @Override
    public CompoundTag getClientSyncTag() {
        CompoundTag tag = legacyLoadedTileClientTag();
        tag.putLong(TAG_LEGACY_POWER, energy.getPower());
        tag.putLong(TAG_LEGACY_MAX_POWER, energy.getMaxPower());
        tag.putLong(TAG_SYNC_CONSUMPTION, consumption);
        tag.putInt(TAG_PROGRESS, progress);
        tag.putInt(TAG_PROCESS_TIME, processTime);
        tag.putBoolean(TAG_DID_PROCESS, didProcess);
        inputTank.writeToNbt(tag, TAG_TANK);
        ItemStack display = computeDisplayOutput();
        if (!display.isEmpty()) {
            tag.put(TAG_SYNC_DISPLAY, display.save(new CompoundTag()));
        }
        return tag;
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        readLegacyLoadedTileClientTag(tag);
        if (tag.contains(TAG_LEGACY_POWER, Tag.TAG_LONG) || tag.contains(TAG_LEGACY_MAX_POWER, Tag.TAG_LONG)) {
            long syncedPower = tag.contains(TAG_LEGACY_POWER, Tag.TAG_LONG)
                    ? tag.getLong(TAG_LEGACY_POWER) : energy.getPower();
            energy.setMaxPower(Math.max(DEFAULT_MAX_POWER,
                    Math.max(tag.getLong(TAG_LEGACY_MAX_POWER), syncedPower)));
            energy.setPower(syncedPower);
        }
        if (tag.contains(TAG_SYNC_CONSUMPTION, Tag.TAG_LONG)) {
            consumption = tag.getLong(TAG_SYNC_CONSUMPTION);
        }
        if (tag.contains(TAG_PROGRESS, Tag.TAG_INT)) {
            progress = tag.getInt(TAG_PROGRESS);
        }
        if (tag.contains(TAG_PROCESS_TIME, Tag.TAG_INT)) {
            processTime = Math.max(1, tag.getInt(TAG_PROCESS_TIME));
        }
        if (tag.contains(TAG_DID_PROCESS, Tag.TAG_BYTE)) {
            didProcess = tag.getBoolean(TAG_DID_PROCESS);
        }
        if (tag.contains(TAG_TANK) || tag.contains(TAG_TANK + "_type") || tag.contains(TAG_TANK + "_type_id")) {
            inputTank.readFromNbt(tag, TAG_TANK);
        }
        displayStack = tag.contains(TAG_SYNC_DISPLAY, Tag.TAG_COMPOUND)
                ? ItemStack.of(tag.getCompound(TAG_SYNC_DISPLAY))
                : ItemStack.EMPTY;
    }

    @Override
    public void serializeLegacyBufPacket(FriendlyByteBuf data) {
        // TileEntityMachineArcWelder#serialize. The legacy display stack is recipe-derived
        // server state, not an inventory snapshot, and is consumed by the renderer and GUI.
        writeLegacyLoadedTileBinary(data);
        data.writeLong(energy.getPower());
        data.writeLong(energy.getMaxPower());
        data.writeLong(consumption);
        data.writeInt(progress);
        data.writeInt(processTime);
        LegacyFluidTankPacket.write(data, inputTank);
        ItemStack display = computeDisplayOutput();
        data.writeBoolean(!display.isEmpty());
        if (!display.isEmpty()) {
            data.writeInt(BuiltInRegistries.ITEM.getId(display.getItem()));
            data.writeInt(display.getDamageValue());
        }
    }

    @Override
    public void deserializeLegacyBufPacket(FriendlyByteBuf data) {
        readLegacyLoadedTileBinary(data);
        long syncedPower = data.readLong();
        long syncedMaxPower = data.readLong();
        energy.setMaxPower(Math.max(DEFAULT_MAX_POWER, Math.max(syncedMaxPower, syncedPower)));
        energy.setPower(syncedPower);
        consumption = data.readLong();
        progress = data.readInt();
        processTime = Math.max(1, data.readInt());
        LegacyFluidTankPacket.read(data, inputTank);
        if (data.readBoolean()) {
            ItemStack display = new ItemStack(BuiltInRegistries.ITEM.byId(data.readInt()));
            display.setDamageValue(data.readInt());
            displayStack = display;
        } else {
            displayStack = ItemStack.EMPTY;
        }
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
            handleClientSyncTag(tag);
        }
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        handleClientSyncTag(tag);
    }

    private AABB cachedRenderBounds;

    @Override
    public AABB getRenderBoundingBox() {
        if (cachedRenderBounds == null) {
            cachedRenderBounds = new AABB(worldPosition.offset(-1, 0, -1), worldPosition.offset(2, 3, 2));
        }
        return cachedRenderBounds;
    }

    @Override
    public Component getDisplayName() {
        if (customName != null && !customName.isBlank()) {
            return Component.literal(customName);
        }
        return Component.translatable("container.machineArcWelder");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new ArcWelderMenu(containerId, inventory, this);
    }

    @Override
    public void setRemoved() {
        fluidPortSubscriptions.detachAllTrackedDetailed(level, worldPosition, this, null);
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        fluidPortSubscriptions.detachAllTrackedDetailed(level, worldPosition, this, null);
        super.onChunkUnloaded();
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        internalItemHandler.invalidate();
        externalItemHandler.invalidate();
        energyHandler.invalidate();
        fluidHandler.invalidate();
        redProxyDelegate.invalidate();
        yellowProxyDelegate.invalidate();
        greenProxyDelegate.invalidate();
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.ITEM_HANDLER) {
            return (side == null ? internalItemHandler : externalItemHandler).cast();
        }
        if (capability == ForgeCapabilities.ENERGY) {
            return energyHandler.cast();
        }
        if (capability == ForgeCapabilities.FLUID_HANDLER) {
            return fluidHandler.cast();
        }
        return super.getCapability(capability, side);
    }

    private void onFluidContentsChanged() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public long getPower() {
        return energy.getPower();
    }

    @Override
    public void setPower(long power) {
        energy.setPower(power);
    }

    @Override
    public long getMaxPower() {
        return energy.getMaxPower();
    }

    @Override
    public long getReceiverSpeed() {
        return energy.getReceiverSpeed();
    }

    @Override
    public List<HbmFluidTank> getReceivingTanks() {
        return inputTankList;
    }

    @Override
    public List<HbmFluidTank> getAllTanks() {
        return inputTankList;
    }

    @Override
    public long transferFluid(FluidType type, int pressure, long amount) {
        long leftover = HbmStandardFluidReceiver.super.transferFluid(type, pressure, amount);
        if (leftover != amount) {
            onFluidContentsChanged();
        }
        return leftover;
    }

    @Nullable
    @Override
    public ICapabilityProvider getLegacyProxyDelegate(BlockPos proxyPos) {
        Direction dir = getBlockState().hasProperty(HorizontalMachineBlock.FACING)
                ? getBlockState().getValue(HorizontalMachineBlock.FACING)
                : Direction.SOUTH;
        Direction rot = dir.getClockWise();
        BlockPos core = getBlockPos();
        if (proxyPos.equals(core.relative(rot))
                || proxyPos.equals(core.relative(rot.getOpposite()).relative(dir.getOpposite()))) {
            return redProxyDelegate;
        }
        if (proxyPos.equals(core.relative(dir.getOpposite()))) {
            return yellowProxyDelegate;
        }
        if (proxyPos.equals(core.relative(rot.getOpposite()))
                || proxyPos.equals(core.relative(rot).relative(dir.getOpposite()))) {
            return greenProxyDelegate;
        }
        return null;
    }

    private class ArcWelderAccessibleItemHandler implements IItemHandler {
        private final int inputSlot;
        private final int outputSlot;

        private ArcWelderAccessibleItemHandler(int inputSlot, int outputSlot) {
            this.inputSlot = inputSlot;
            this.outputSlot = outputSlot;
        }

        @Override
        public int getSlots() {
            return 2;
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            int mapped = mapExternalSlot(slot);
            return mapped < 0 ? ItemStack.EMPTY : items.getStackInSlot(mapped);
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            int mapped = mapExternalSlot(slot);
            if (!isLoaded() || mapped != inputSlot) {
                return stack;
            }
            return items.insertItem(mapped, stack, simulate);
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            int mapped = mapExternalSlot(slot);
            return isLoaded() && mapped == outputSlot ? items.extractItem(mapped, amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            int mapped = mapExternalSlot(slot);
            return mapped < 0 ? 0 : items.getSlotLimit(mapped);
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            int mapped = mapExternalSlot(slot);
            return isLoaded() && mapped == inputSlot && items.isItemValid(mapped, stack);
        }

        private int mapExternalSlot(int slot) {
            return switch (slot) {
                case 0 -> inputSlot;
                case 1 -> outputSlot;
                default -> -1;
            };
        }
    }

    private class ProxyCapabilityDelegate implements ICapabilityProvider, HbmEnergyReceiver {
        private final LazyOptional<IItemHandler> proxyItemHandler;

        private ProxyCapabilityDelegate(int inputSlot) {
            this.proxyItemHandler = LazyOptional.of(() -> new ArcWelderAccessibleItemHandler(inputSlot, SLOT_OUTPUT));
        }

        private void invalidate() {
            proxyItemHandler.invalidate();
        }

        @Override
        public long getPower() {
            return ArcWelderBlockEntity.this.getPower();
        }

        @Override
        public void setPower(long power) {
            ArcWelderBlockEntity.this.setPower(power);
        }

        @Override
        public long getMaxPower() {
            return ArcWelderBlockEntity.this.getMaxPower();
        }

        @Override
        public long transferPower(long power) {
            return ArcWelderBlockEntity.this.transferPower(power);
        }

        @Override
        public boolean canConnectEnergy(@Nullable Direction side) {
            return ArcWelderBlockEntity.this.canConnectEnergy(side);
        }

        @Override
        public boolean allowDirectProvision() {
            return ArcWelderBlockEntity.this.allowDirectProvision();
        }

        @Override
        public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
            if (capability == ForgeCapabilities.ITEM_HANDLER) {
                return proxyItemHandler.cast();
            }
            if (capability == ForgeCapabilities.ENERGY) {
                return energyHandler.cast();
            }
            if (capability == ForgeCapabilities.FLUID_HANDLER) {
                return fluidHandler.cast();
            }
            return LazyOptional.empty();
        }
    }

    private record UpgradeFactors(int processTime, long consumption, double progressPerTick, double powerMultiplier) {
    }

    private record PortOffset(int x, int z, Direction direction) {
    }
}
