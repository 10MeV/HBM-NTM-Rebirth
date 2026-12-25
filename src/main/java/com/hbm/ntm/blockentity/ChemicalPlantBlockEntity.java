package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.block.LegacyLookOverlay;
import com.hbm.ntm.api.block.LegacyLookOverlayProvider;
import com.hbm.ntm.api.redstoneoverradio.RORDispatcher;
import com.hbm.ntm.api.redstoneoverradio.RORInteractive;
import com.hbm.ntm.api.redstoneoverradio.RORValueProvider;
import com.hbm.ntm.block.LegacyFrameRenderState;
import com.hbm.ntm.sound.LegacyMachineAudioBridge;
import com.hbm.ntm.energy.ForgeEnergyAdapter;
import com.hbm.ntm.energy.HbmEnergyPortInspectable;
import com.hbm.ntm.energy.HbmEnergyReceiver;
import com.hbm.ntm.energy.HbmEnergyStorage;
import com.hbm.ntm.energy.HbmEnergyUtil;
import com.hbm.ntm.energy.HbmEnergyUtil.EnergyPort;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidItemTransfer;
import com.hbm.ntm.fluid.HbmFluidPortSubscriptionTracker;
import com.hbm.ntm.fluid.HbmFluidUtil.FluidPort;
import com.hbm.ntm.fluid.MachineFluidTransceiver;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.LegacyFluidTankPacket;
import com.hbm.ntm.menu.ChemicalPlantMenu;
import com.hbm.ntm.multiblock.LegacyMultiblockPorts;
import com.hbm.ntm.multiblock.LegacyProxyInventory;
import com.hbm.ntm.network.HbmGuiControlSecurity;
import com.hbm.ntm.network.HbmLegacyLoadedTileState;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.recipe.GenericMachineRecipeRuntime;
import com.hbm.ntm.recipe.GenericMachineRecipeRuntime.ProcessingFactors;
import com.hbm.ntm.recipe.GenericMachineRecipeRuntime.ProcessingResult;
import com.hbm.ntm.recipe.GenericMachineRecipeSelector;
import com.hbm.ntm.recipe.LegacyMachineUpgradeManager;
import com.hbm.ntm.item.ItemBlueprints;
import com.hbm.ntm.item.ItemMachineUpgrade;
import com.hbm.ntm.item.ItemMachineUpgrade.UpgradeType;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import com.hbm.ntm.util.MachineFluidCapability;
import com.hbm.ntm.util.BufferUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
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
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Map;
import java.util.List;

public class ChemicalPlantBlockEntity extends BlockEntity implements MenuProvider, HbmEnergyReceiver,
        HbmEnergyPortInspectable,
        ProductionMachineHost, LegacyProxyInventory, MachineFluidTransceiver, LegacyLookOverlayProvider,
        RORValueProvider, RORInteractive, com.hbm.ntm.api.tile.LegacyUpgradeInfoProvider {
    private static final String TAG_INVENTORY = HbmInventoryMenuHelper.LEGACY_ITEMS_TAG;
    private static final String TAG_MODERN_INVENTORY = "Inventory";
    private static final String TAG_CUSTOM_NAME = "name";
    private static final String TAG_ENERGY = "Energy";
    private static final String TAG_LEGACY_POWER = "power";
    private static final String TAG_LEGACY_MAX_POWER = "maxPower";
    private static final String TAG_INPUT_TANK = "i";
    private static final String TAG_OUTPUT_TANK = "o";
    private static final String TAG_PROGRESS = "progress0";
    private static final String TAG_RECIPE = "recipe0";
    private static final String TAG_RESTRICTED_MODE = "restrictedMode";
    private static final String TAG_DID_PROCESS = "DidProcess";
    private static final long DEFAULT_MAX_POWER = 100_000L;
    private static final int TANK_CAPACITY = 24_000;

    public static final int SLOT_BATTERY = 0;
    public static final int SLOT_BLUEPRINT = 1;
    public static final int SLOT_UPGRADE_START = 2;
    public static final int SLOT_UPGRADE_END = 3;
    public static final int SLOT_ITEM_INPUT_START = 4;
    public static final int SLOT_ITEM_INPUT_END = 6;
    public static final int SLOT_ITEM_OUTPUT_START = 7;
    public static final int SLOT_ITEM_OUTPUT_END = 9;
    public static final int SLOT_FLUID_INPUT_START = 10;
    public static final int SLOT_FLUID_INPUT_END = 12;
    public static final int SLOT_FLUID_INPUT_RETURN_START = 13;
    public static final int SLOT_FLUID_INPUT_RETURN_END = 15;
    public static final int SLOT_FLUID_OUTPUT_START = 16;
    public static final int SLOT_FLUID_OUTPUT_END = 18;
    public static final int SLOT_FLUID_OUTPUT_RETURN_START = 19;
    public static final int SLOT_FLUID_OUTPUT_RETURN_END = 21;
    public static final int ITEM_COUNT = 22;
    public static final int[] INPUT_SLOTS = new int[] { 4, 5, 6 };
    public static final int[] OUTPUT_SLOTS = new int[] { 7, 8, 9 };
    private static final int[] EXTERNAL_ITEM_SLOTS = new int[] { 4, 5, 6, 7, 8, 9 };
    private static final List<EnergyPort> ENERGY_PORTS = LegacyMultiblockPorts.xrFloorRingEnergyPorts(2);
    private static final List<FluidPort> FLUID_PORTS = LegacyMultiblockPorts.xrFloorRingFluidPorts(2);
    private static final Map<UpgradeType, Integer> VALID_UPGRADES = Map.of(
            UpgradeType.SPEED, 3,
            UpgradeType.POWER, 3,
            UpgradeType.OVERDRIVE, 3);
    private final HbmLegacyLoadedTileState legacyLoadedTile = new HbmLegacyLoadedTileState();
    private final LegacyMachineUpgradeManager.SlotCache upgradeSlotCache =
            new LegacyMachineUpgradeManager.SlotCache(SLOT_UPGRADE_END - SLOT_UPGRADE_START + 1);
    private final ItemStackHandler items = new ItemStackHandler(ITEM_COUNT) {
        @Override
        protected void onContentsChanged(int slot) {
            if (slot >= SLOT_UPGRADE_START && slot <= SLOT_UPGRADE_END) {
                invalidateUpgradeFactors();
            }
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            if (slot == SLOT_BATTERY) {
                return true;
            }
            if (slot == SLOT_BLUEPRINT) {
                return stack.getItem() instanceof ItemBlueprints;
            }
            if (slot >= SLOT_UPGRADE_START && slot <= SLOT_UPGRADE_END) {
                return stack.getItem() instanceof ItemMachineUpgrade;
            }
            if (slot >= SLOT_FLUID_INPUT_START && slot <= SLOT_FLUID_INPUT_END) {
                return isFluidInputContainerSlotActive(slot);
            }
            if (slot >= SLOT_FLUID_OUTPUT_START && slot <= SLOT_FLUID_OUTPUT_END) {
                return isFluidOutputContainerSlotActive(slot);
            }
            if (slot >= SLOT_ITEM_INPUT_START && slot <= SLOT_ITEM_INPUT_END) {
                GenericMachineRecipe recipe = getSelectedRecipeDefinition();
                return level != null && GenericMachineRecipeRuntime.isItemValidForCurrentRecipe(
                        recipe, GenericMachineRecipe.Machine.CHEMICAL_PLANT, level, slot, stack, INPUT_SLOTS,
                        getStackInSlot(SLOT_BLUEPRINT));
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
    private final HbmEnergyStorage energy = new HbmEnergyStorage(DEFAULT_MAX_POWER, DEFAULT_MAX_POWER, 0L);
    private final HbmFluidTank[] inputTanks = new HbmFluidTank[] {
            new HbmFluidTank(HbmFluids.NONE, TANK_CAPACITY),
            new HbmFluidTank(HbmFluids.NONE, TANK_CAPACITY),
            new HbmFluidTank(HbmFluids.NONE, TANK_CAPACITY)
    };
    private final HbmFluidTank[] outputTanks = new HbmFluidTank[] {
            new HbmFluidTank(HbmFluids.NONE, TANK_CAPACITY),
            new HbmFluidTank(HbmFluids.NONE, TANK_CAPACITY),
            new HbmFluidTank(HbmFluids.NONE, TANK_CAPACITY)
    };
    private final List<HbmFluidTank> inputTankList = Arrays.asList(inputTanks);
    private final List<HbmFluidTank> outputTankList = Arrays.asList(outputTanks);
    private final List<HbmFluidTank> allTankList = List.of(
            inputTanks[0], inputTanks[1], inputTanks[2],
            outputTanks[0], outputTanks[1], outputTanks[2]);
    private final HbmFluidPortSubscriptionTracker fluidPortSubscriptions = new HbmFluidPortSubscriptionTracker();
    private LazyOptional<IItemHandler> internalItemHandler = LazyOptional.of(() -> items);
    private LazyOptional<IItemHandler> itemHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> new ChemicalPlantAccessibleItemHandler());
    private LazyOptional<IEnergyStorage> energyHandler = com.hbm.ntm.util.MachineCapabilityLease.create(live -> new ForgeEnergyAdapter(energy, true, false, live));
    private final MachineFluidCapability fluidHandler = MachineFluidCapability.recipe(
            inputTankList, outputTankList, this::onFluidContentsChanged, this::isLoaded);

    private boolean didProcess;
    private int prevAnim;
    private int anim;
    private double progress;
    private String selectedRecipe = GenericMachineRecipeRuntime.NULL_RECIPE;
    private boolean rorRestrictedMode;
    private final RORDispatcher ror = createRorDispatcher();
    private Object audioLoop;
    @Nullable
    private String customName;
    private AABB fallbackRenderBounds;
    private LegacyMachineRenderBounds.Cache fixedRenderBoundsCache;
    @Nullable
    private ProcessingFactors cachedUpgradeFactors;
    private long appliedMaxPower = Long.MIN_VALUE;

    public ChemicalPlantBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CHEMICAL_PLANT.get(), pos, state);
        energy.bindMachineReceiver(this);
    }

    @Override
    public HbmLegacyLoadedTileState getLegacyLoadedTileState() {
        return legacyLoadedTile;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ChemicalPlantBlockEntity blockEntity) {
        if (level.getGameTime() % 20L == 0L) {
            state = LegacyFrameRenderState.syncFrameBlockState(level, pos, state, 3);
        }
        long oldPower = blockEntity.energy.getPower();
        HbmEnergyUtil.chargeStorageFromItem(blockEntity.items.getStackInSlot(SLOT_BATTERY), blockEntity,
                blockEntity.getReceiverSpeed());
        blockEntity.subscribeEnergyReceiverToPorts();

        boolean changed = blockEntity.processFluidContainers();
        blockEntity.refreshFluidPortSubscriptions();
        changed |= blockEntity.tickRecipe(level);
        changed |= oldPower != blockEntity.energy.getPower();
        if (changed) {
            blockEntity.setChanged();
        }
        blockEntity.networkPackNT(100);
        if (changed) {
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, ChemicalPlantBlockEntity blockEntity) {
        blockEntity.prevAnim = blockEntity.anim;
        if (blockEntity.didProcess && !LegacyClientAnimationLod.shouldSkipAnimationUpdate(level, pos)) {
            blockEntity.anim++;
        }
        blockEntity.updateAudioLoop();
    }

    public ItemStackHandler getItems() {
        return items;
    }

    public HbmEnergyStorage getEnergyStorage() {
        return energy;
    }

    @Override
    public HbmEnergyUtil.PortSetSnapshot inspectEnergyPorts() {
        return level == null
                ? new HbmEnergyUtil.PortSetSnapshot(0, 0, 0, 0, 0, 0, 0L, 0L)
                : HbmEnergyUtil.inspectPorts(level, worldPosition, ENERGY_PORTS);
    }

    public HbmFluidTank getInputTank(int index) {
        return inputTanks[index];
    }

    public HbmFluidTank getOutputTank(int index) {
        return outputTanks[index];
    }

    @Override
    public LegacyLookOverlay getLookOverlay(Level level, BlockPos viewedPos) {
        return null;
    }

    @Override
    public List<HbmFluidTank> getAllTanks() {
        return allTankList;
    }

    @Override
    public List<HbmFluidTank> getReceivingTanks() {
        return inputTankList;
    }

    @Override
    public List<HbmFluidTank> getSendingTanks() {
        return outputTankList;
    }

    @Override
    public void onMachineFluidTransfer() {
        onFluidContentsChanged();
    }

    public double getProgress() {
        return progress;
    }

    public String getSelectedRecipeName() {
        return selectedRecipe;
    }

    public void setSelectedRecipe(String selectedRecipe) {
        this.selectedRecipe = GenericMachineRecipeSelector.normalize(selectedRecipe);
        setChanged();
    }

    public boolean selectRecipe(String selectedRecipe) {
        if (level == null || GenericMachineRecipeSelector.isNullSelection(selectedRecipe)) {
            setSelectedRecipe(GenericMachineRecipeRuntime.NULL_RECIPE);
            rorRestrictedMode = false;
            return true;
        }
        if (!GenericMachineRecipeSelector.canSelect(level, GenericMachineRecipe.Machine.CHEMICAL_PLANT,
                selectedRecipe, items.getStackInSlot(SLOT_BLUEPRINT))) {
            return false;
        }
        setSelectedRecipe(selectedRecipe);
        rorRestrictedMode = false;
        GenericMachineRecipe recipe = getSelectedRecipeDefinition();
        setupTanks(recipe);
        updateDynamicCapacity(recipe);
        if (!level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
        return true;
    }

    @Nullable
    public GenericMachineRecipe getSelectedRecipeDefinition() {
        if (level == null) {
            return null;
        }
        return GenericMachineRecipeRuntime.findByInternalName(level, GenericMachineRecipe.Machine.CHEMICAL_PLANT, selectedRecipe);
    }

    public boolean canProcessSelectedRecipe() {
        GenericMachineRecipe recipe = getSelectedRecipeDefinition();
        return recipe != null
                && GenericMachineRecipeRuntime.hasPower(energy, recipe, upgradeFactors().powerMultiplier())
                && GenericMachineRecipeRuntime.canProcess(recipe, items, INPUT_SLOTS, OUTPUT_SLOTS,
                inputTankList, outputTankList);
    }

    public boolean isProcessing() {
        return didProcess;
    }

    public static CompoundTag recipeSelectionTag(String selection) {
        return GenericMachineRecipeSelector.selectionTag(selection);
    }

    public List<ItemStack> getDrops() {
        return HbmInventoryMenuHelper.clearToDrops(items);
    }

    public int getAnim() {
        return anim;
    }

    public int getPrevAnim() {
        return prevAnim;
    }

    public boolean shouldRenderFrame() {
        return LegacyFrameRenderState.isFrameVisible(getBlockState(), level, worldPosition, 3);
    }

    private void updateAudioLoop() {
        if (level == null || !level.isClientSide) {
            return;
        }
        audioLoop = LegacyMachineAudioBridge.updateLoop(audioLoop, this, "hbm:block.chemicalPlant",
                didProcess, 30.0D, 15.0F, getVolume(1.0F), 1.0F, 0.0D, 0.0D, 0.0D);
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
        for (int i = 0; i < 3; i++) {
            inputTanks[i].writeToNbt(tag, TAG_INPUT_TANK + i);
            outputTanks[i].writeToNbt(tag, TAG_OUTPUT_TANK + i);
        }
        tag.putDouble(TAG_PROGRESS, progress);
        tag.putString(TAG_RECIPE, selectedRecipe);
        tag.putBoolean(TAG_RESTRICTED_MODE, rorRestrictedMode);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        readLegacyLoadedTileNbt(tag);
        loadInventory(tag);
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
        for (int i = 0; i < 3; i++) {
            if (tag.contains(TAG_INPUT_TANK + i)) {
                inputTanks[i].readFromNbt(tag, TAG_INPUT_TANK + i);
            }
            if (tag.contains(TAG_OUTPUT_TANK + i)) {
                outputTanks[i].readFromNbt(tag, TAG_OUTPUT_TANK + i);
            }
        }
        progress = tag.getDouble(TAG_PROGRESS);
        selectedRecipe = tag.getString(TAG_RECIPE);
        if (selectedRecipe.isBlank()) {
            selectedRecipe = GenericMachineRecipeRuntime.NULL_RECIPE;
        }
        rorRestrictedMode = tag.getBoolean(TAG_RESTRICTED_MODE);
        invalidateUpgradeFactors();
        appliedMaxPower = Long.MIN_VALUE;
        updateDynamicCapacity(getSelectedRecipeDefinition());
    }

    @Override
    public CompoundTag getUpdateTag() {
        return getClientSyncTag();
}

    @Override
    public CompoundTag getClientSyncTag() {
        CompoundTag tag = new CompoundTag();
        writeClientSyncFields(tag);
        return tag;
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        readClientSyncFields(tag);
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        readClientSyncFields(tag);
    }

    @Override
    public void serializeLegacyBufPacket(FriendlyByteBuf data) {
        // TileEntityMachineChemicalPlant#serialize, with one ModuleMachineBase snapshot.
        writeLegacyLoadedTileBinary(data);
        for (HbmFluidTank tank : inputTanks) {
            LegacyFluidTankPacket.write(data, tank);
        }
        for (HbmFluidTank tank : outputTanks) {
            LegacyFluidTankPacket.write(data, tank);
        }
        data.writeLong(energy.getPower());
        data.writeLong(energy.getMaxPower());
        data.writeBoolean(didProcess);
        data.writeDouble(progress);
        data.writeBoolean(rorRestrictedMode);
        BufferUtil.writeString(data, selectedRecipe);
    }

    @Override
    public void deserializeLegacyBufPacket(FriendlyByteBuf data) {
        readLegacyLoadedTileBinary(data);
        for (HbmFluidTank tank : inputTanks) {
            LegacyFluidTankPacket.read(data, tank);
        }
        for (HbmFluidTank tank : outputTanks) {
            LegacyFluidTankPacket.read(data, tank);
        }
        long syncedPower = data.readLong();
        long syncedMaxPower = data.readLong();
        energy.setMaxPower(Math.max(DEFAULT_MAX_POWER, Math.max(syncedMaxPower, syncedPower)));
        energy.setPower(syncedPower);
        didProcess = data.readBoolean();
        progress = data.readDouble();
        rorRestrictedMode = data.readBoolean();
        selectedRecipe = GenericMachineRecipeSelector.normalize(BufferUtil.readString(data));
    }

    private void writeClientSyncFields(CompoundTag tag) {
        // Keep the chunk/update snapshot to TileEntityMachineChemicalPlant's
        // runtime packet contract.  In particular, do not reuse saveAdditional
        // here: the full inventory and custom name are server persistence data.
        writeLegacyLoadedTileClientTag(tag);
        tag.put(TAG_ENERGY, energy.serializeNBT());
        tag.putLong(TAG_LEGACY_MAX_POWER, energy.getMaxPower());
        for (int i = 0; i < 3; i++) {
            inputTanks[i].writeToNbt(tag, TAG_INPUT_TANK + i);
            outputTanks[i].writeToNbt(tag, TAG_OUTPUT_TANK + i);
        }
        tag.putBoolean(TAG_DID_PROCESS, didProcess);
        tag.putBoolean(TAG_RESTRICTED_MODE, rorRestrictedMode);
        tag.putDouble(TAG_PROGRESS, progress);
        tag.putString(TAG_RECIPE, selectedRecipe);
    }

    private void readClientSyncFields(CompoundTag tag) {
        readLegacyLoadedTileClientTag(tag);
        if (tag.contains(TAG_ENERGY, Tag.TAG_COMPOUND)) {
            long syncedPower = tag.getCompound(TAG_ENERGY).getLong(HbmEnergyStorage.DEFAULT_POWER_TAG);
            energy.setMaxPower(Math.max(DEFAULT_MAX_POWER,
                    Math.max(tag.getLong(TAG_LEGACY_MAX_POWER), syncedPower)));
            energy.deserializeNBT(tag.getCompound(TAG_ENERGY));
        }
        for (int i = 0; i < 3; i++) {
            if (tag.contains(TAG_INPUT_TANK + i)) {
                inputTanks[i].readFromNbt(tag, TAG_INPUT_TANK + i);
            }
            if (tag.contains(TAG_OUTPUT_TANK + i)) {
                outputTanks[i].readFromNbt(tag, TAG_OUTPUT_TANK + i);
            }
        }
        if (tag.contains(TAG_DID_PROCESS, Tag.TAG_BYTE)) {
            didProcess = tag.getBoolean(TAG_DID_PROCESS);
        }
        if (tag.contains(TAG_RESTRICTED_MODE, Tag.TAG_BYTE)) {
            rorRestrictedMode = tag.getBoolean(TAG_RESTRICTED_MODE);
        }
        if (tag.contains(TAG_PROGRESS, Tag.TAG_DOUBLE)) {
            progress = tag.getDouble(TAG_PROGRESS);
        }
        if (tag.contains(TAG_RECIPE, Tag.TAG_STRING)) {
            selectedRecipe = GenericMachineRecipeSelector.normalize(tag.getString(TAG_RECIPE));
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
            readClientSyncFields(tag);
        }
    }

    @Override
    public AABB getRenderBoundingBox() {
        if (fallbackRenderBounds == null) {
            fallbackRenderBounds = new AABB(worldPosition.offset(-1, 0, -1), worldPosition.offset(2, 3, 2));
        }
        if (fixedRenderBoundsCache == null) {
            fixedRenderBoundsCache = new LegacyMachineRenderBounds.Cache();
        }
        return fixedRenderBoundsCache.visibleMultiblockOr(this, fallbackRenderBounds);
    }

    @Override
    public Component getDisplayName() {
        return customName != null && !customName.isBlank()
                ? Component.literal(customName)
                : Component.translatable("container.machineChemicalPlant");
    }

    @Override
    public boolean canReceiveClientControl(ServerPlayer player, CompoundTag tag) {
        return HbmGuiControlSecurity.hasLegacyMachineUsePermission(player, this)
                && GenericMachineRecipeSelector.isSelectionTag(tag)
                && GenericMachineRecipeSelector.canSelect(level, GenericMachineRecipe.Machine.CHEMICAL_PLANT,
                GenericMachineRecipeSelector.readSelection(tag), items.getStackInSlot(SLOT_BLUEPRINT));
    }

    @Override
    public void handleClientControl(ServerPlayer player, CompoundTag tag) {
        if (GenericMachineRecipeSelector.isSelectionTag(tag)) {
            selectRecipe(GenericMachineRecipeSelector.readSelection(tag));
        }
    }

    @Override
    public String[] getFunctionInfo() { return ror.getFunctionInfo(); }

    @Override
    public String provideRORValue(String name) { return ror.provideValue(name); }

    @Override
    public String runRORFunction(String name, String[] params) { return ror.runFunction(name, params); }

    @Override
    public long getPower() {
        return energy.getPower();
    }

    @Override
    public void setPower(long power) {
        energy.setPower(power);
    }

    @Override
    public long transferPower(long power) {
        return energy.transferPower(power);
    }

    @Override
    public long getMaxPower() {
        return energy.getMaxPower();
    }

    @Override
    public long getReceiverSpeed() {
        return energy.getReceiverSpeed();
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new ChemicalPlantMenu(containerId, inventory, this);
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        internalItemHandler = LazyOptional.of(() -> items);
        itemHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> new ChemicalPlantAccessibleItemHandler());
        energyHandler = com.hbm.ntm.util.MachineCapabilityLease.create(live -> new ForgeEnergyAdapter(energy, true, false, live));
        fluidHandler.revive();
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        internalItemHandler.invalidate();
        itemHandler.invalidate();
        energyHandler.invalidate();
        fluidHandler.invalidate();
    }

    @Override
    public LazyOptional<IItemHandler> getProxyInventory() {
        return itemHandler;
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.ITEM_HANDLER) {
            return side == null ? internalItemHandler.cast() : itemHandler.cast();
        }
        if (capability == ForgeCapabilities.ENERGY) {
            return energyHandler.cast();
        }
        if (capability == ForgeCapabilities.FLUID_HANDLER) {
            return fluidHandler.view().cast();
        }
        return super.getCapability(capability, side);
    }

    private void onFluidContentsChanged() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private boolean tickRecipe(Level level) {
        boolean wasProcessing = didProcess;
        double oldProgress = progress;
        long oldPower = energy.getPower();
        didProcess = false;

        GenericMachineRecipe recipe = GenericMachineRecipeRuntime.findByInternalName(
                level, GenericMachineRecipe.Machine.CHEMICAL_PLANT, selectedRecipe);
        updateDynamicCapacity(recipe);

        ProcessingResult result = GenericMachineRecipeRuntime.update(level, GenericMachineRecipe.Machine.CHEMICAL_PLANT,
                selectedRecipe, progress, items.getStackInSlot(SLOT_BLUEPRINT), energy, items, INPUT_SLOTS, OUTPUT_SLOTS,
                inputTankList, outputTankList, processingFactors(), true, TANK_CAPACITY, worldPosition);
        selectedRecipe = result.selectedRecipe();
        progress = result.progress();
        didProcess = result.didProcess();
        updateDynamicCapacity(result.recipe());
        if (result.completed()) {
            processMeteoriteSword();
        }

        return result.changed() || wasProcessing != didProcess || oldProgress != progress || oldPower != energy.getPower();
    }

    private ProcessingFactors upgradeFactors() {
        if (cachedUpgradeFactors != null) {
            return cachedUpgradeFactors;
        }
        LegacyMachineUpgradeManager.Levels levels =
                upgradeSlotCache.get(items, SLOT_UPGRADE_START, SLOT_UPGRADE_END, VALID_UPGRADES);
        double speed = 1.0D;
        double pow = 1.0D;
        int speedLevel = Math.min(levels.getLevel(UpgradeType.SPEED), 3);
        int powerLevel = Math.min(levels.getLevel(UpgradeType.POWER), 3);
        int overdriveLevel = Math.min(levels.getLevel(UpgradeType.OVERDRIVE), 3);
        speed += speedLevel / 3.0D;
        speed += overdriveLevel;
        pow -= powerLevel * 0.25D;
        pow += speedLevel;
        pow += overdriveLevel * 10.0D / 3.0D;
        cachedUpgradeFactors = new ProcessingFactors(speed, pow);
        return cachedUpgradeFactors;
    }

    private ProcessingFactors processingFactors() {
        ProcessingFactors factors = upgradeFactors();
        return rorRestrictedMode
                ? new ProcessingFactors(factors.speedMultiplier() * 0.25D, factors.powerMultiplier()) : factors;
    }

    /** Legacy GUI selects the alternate progress texture while ROR restricted mode is active. */
    public boolean isRorRestrictedMode() {
        return rorRestrictedMode;
    }

    private RORDispatcher createRorDispatcher() {
        return RORDispatcher.builder()
                .value("progress", () -> Integer.toString((int) Math.round(progress * 100.0D)))
                .value("recipe", this::getSelectedRecipeName)
                .value("active", () -> didProcess ? "1" : "0")
                .function("setrecipe", this::runRorSetRecipe, "name")
                .build();
    }

    private String runRorSetRecipe(String[] params) {
        if (params.length == 1) {
            setSelectedRecipe(params[0]);
            rorRestrictedMode = true;
            GenericMachineRecipe recipe = getSelectedRecipeDefinition();
            setupTanks(recipe);
            updateDynamicCapacity(recipe);
            if (level != null && !level.isClientSide) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        return null;
    }

    private void invalidateUpgradeFactors() {
        cachedUpgradeFactors = null;
        upgradeSlotCache.invalidate();
    }

    private void processMeteoriteSword() {
        java.util.Optional.ofNullable(ModItems.legacyItem("meteorite_sword_machined"))
                .filter(item -> items.getStackInSlot(SLOT_BATTERY).is(item.get()))
                .flatMap(ignored -> java.util.Optional.ofNullable(ModItems.legacyItem("meteorite_sword_treated")))
                .ifPresent(item -> items.setStackInSlot(SLOT_BATTERY, new ItemStack(item.get())));
    }

    private void setupTanks(@Nullable GenericMachineRecipe recipe) {
        GenericMachineRecipeRuntime.setupTanks(recipe, inputTankList, outputTankList, TANK_CAPACITY);
    }

    private void updateDynamicCapacity(@Nullable GenericMachineRecipe recipe) {
        // The single machine keeps its last capacity until a recipe replaces it.
        applyDynamicCapacity(recipe == null ? energy.getMaxPower() : recipe.getPower() * 100L);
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

    private int subscribeEnergyReceiverToPorts() {
        return level == null || level.isClientSide
                ? 0
                : HbmEnergyUtil.subscribeReceiverToPorts(level, worldPosition, ENERGY_PORTS, this);
    }

    private boolean canExtractExternalSlot(int slot) {
        // Inputs remain insertable for legacy automation, but never
        // extractable through the external Forge capability.
        return slot >= SLOT_ITEM_OUTPUT_START && slot <= SLOT_ITEM_OUTPUT_END;
    }

    private void refreshFluidPortSubscriptions() {
        if (level != null && !level.isClientSide) {
            fluidPortSubscriptions.refreshTransceiver(level, worldPosition, FLUID_PORTS,
                    inputTankList, outputTankList, this);
        }
    }

    private void detachFluidPortSubscriptions() {
        if (level != null && !level.isClientSide) {
            fluidPortSubscriptions.detachAllTracked(level, worldPosition, this, this);
        }
    }

    @Override
    public void setRemoved() {
        detachFluidPortSubscriptions();
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        detachFluidPortSubscriptions();
        super.onChunkUnloaded();
    }

    private boolean processFluidContainers() {
        boolean moved = HbmFluidItemTransfer.processLoadTransfers(
                items, SLOT_FLUID_INPUT_START, SLOT_FLUID_INPUT_RETURN_START, inputTanks)
                | HbmFluidItemTransfer.processUnloadTransfers(
                        items, SLOT_FLUID_OUTPUT_START, SLOT_FLUID_OUTPUT_RETURN_START, outputTanks);
        if (moved) {
            onFluidContentsChanged();
        }
        return moved;
    }

    private boolean isFluidInputContainerSlotActive(int slot) {
        int index = slot - SLOT_FLUID_INPUT_START;
        return index >= 0 && index < inputTanks.length && inputTanks[index].getTankType() != HbmFluids.NONE;
    }

    private boolean isFluidOutputContainerSlotActive(int slot) {
        int index = slot - SLOT_FLUID_OUTPUT_START;
        return index >= 0 && index < outputTanks.length && outputTanks[index].getTankType() != HbmFluids.NONE;
    }

    private void loadInventory(CompoundTag tag) {
        if (tag.contains(TAG_INVENTORY)) {
            HbmInventoryMenuHelper.loadLegacyOrForgeItemsCompound(tag, TAG_INVENTORY, items);
        } else if (tag.contains(TAG_MODERN_INVENTORY)) {
            HbmInventoryMenuHelper.loadLegacyOrForgeItemsCompound(tag, TAG_MODERN_INVENTORY, items);
        } else {
            HbmInventoryMenuHelper.loadLegacyOrForgeItems(tag, items);
        }
    }

    private class ChemicalPlantAccessibleItemHandler implements IItemHandler {
        @Override
        public int getSlots() {
            return EXTERNAL_ITEM_SLOTS.length;
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            int mapped = mapExternalSlot(slot);
            return mapped < 0 ? ItemStack.EMPTY : items.getStackInSlot(mapped);
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            int mapped = mapExternalSlot(slot);
            return mapped < 0 || !isLoaded() ? stack : items.insertItem(mapped, stack, simulate);
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            int mapped = mapExternalSlot(slot);
            if (!isLoaded() || mapped < 0 || !canExtractExternalSlot(mapped)) {
                return ItemStack.EMPTY;
            }
            return items.extractItem(mapped, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            int mapped = mapExternalSlot(slot);
            return mapped < 0 ? 0 : items.getSlotLimit(mapped);
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            int mapped = mapExternalSlot(slot);
            return isLoaded() && mapped >= 0 && items.isItemValid(mapped, stack);
        }

        private int mapExternalSlot(int slot) {
            return slot >= 0 && slot < EXTERNAL_ITEM_SLOTS.length ? EXTERNAL_ITEM_SLOTS[slot] : -1;
        }
    }


    @Override
    public java.util.Map<UpgradeType, Integer> getValidUpgrades() {
        return VALID_UPGRADES;
    }
}
