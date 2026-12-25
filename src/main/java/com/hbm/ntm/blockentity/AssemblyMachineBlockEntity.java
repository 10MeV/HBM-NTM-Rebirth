package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.block.LegacyLookOverlay;
import com.hbm.ntm.api.block.LegacyLookOverlayProvider;
import com.hbm.ntm.api.redstoneoverradio.RORDispatcher;
import com.hbm.ntm.api.redstoneoverradio.RORInteractive;
import com.hbm.ntm.api.redstoneoverradio.RORValueProvider;
import com.hbm.ntm.sound.LegacyMachineAudioBridge;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.energy.ForgeEnergyAdapter;
import com.hbm.ntm.energy.HbmEnergyPortInspectable;
import com.hbm.ntm.energy.HbmEnergyReceiver;
import com.hbm.ntm.energy.HbmEnergyStorage;
import com.hbm.ntm.energy.HbmEnergyUtil;
import com.hbm.ntm.energy.HbmEnergyUtil.EnergyPort;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidPortSubscriptionTracker;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluidUtil.FluidPort;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.MachineFluidTransceiver;
import com.hbm.ntm.fluid.LegacyFluidTankPacket;
import com.hbm.ntm.block.LegacyFrameRenderState;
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
import com.hbm.ntm.menu.AssemblyMachineMenu;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import com.hbm.ntm.util.MachineFluidCapability;
import com.hbm.ntm.util.BufferUtil;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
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

import java.util.ArrayList;
import java.util.Map;
import java.util.List;

public class AssemblyMachineBlockEntity extends BlockEntity implements MenuProvider, HbmEnergyReceiver,
        HbmEnergyPortInspectable,
        MachineFluidTransceiver, ProductionMachineHost, LegacyProxyInventory, LegacyLookOverlayProvider,
        RORValueProvider, RORInteractive, com.hbm.ntm.api.tile.LegacyUpgradeInfoProvider {
    private static final String TAG_INVENTORY = "Inventory";
    private static final String TAG_DID_PROCESS = "DidProcess";
    private static final String TAG_ENERGY = "Energy";
    private static final String TAG_LEGACY_POWER = "power";
    private static final String TAG_LEGACY_MAX_POWER = "maxPower";
    private static final String TAG_INPUT_TANK = "i";
    private static final String TAG_OUTPUT_TANK = "o";
    private static final String TAG_PROGRESS = "progress0";
    private static final String TAG_RECIPE = "recipe0";
    private static final String TAG_RESTRICTED_MODE = "restrictedMode";
    private static final long DEFAULT_MAX_POWER = 100_000L;
    private static final int TANK_CAPACITY = 4_000;
    public static final int SLOT_BATTERY = 0;
    public static final int SLOT_BLUEPRINT = 1;
    public static final int SLOT_UPGRADE_START = 2;
    public static final int SLOT_UPGRADE_END = 3;
    public static final int SLOT_INPUT_START = 4;
    public static final int SLOT_INPUT_END = 15;
    public static final int SLOT_OUTPUT = 16;
    public static final int[] INPUT_SLOTS = new int[] { 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15 };
    public static final int[] OUTPUT_SLOTS = new int[] { SLOT_OUTPUT };
    private static final int[] EXTERNAL_ITEM_SLOTS = new int[] { 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16 };
    private static final List<EnergyPort> ENERGY_PORTS = LegacyMultiblockPorts.xrFloorRingEnergyPorts(2);
    private static final List<FluidPort> FLUID_PORTS = LegacyMultiblockPorts.xrFloorRingFluidPorts(2);
    private static final Map<UpgradeType, Integer> VALID_UPGRADES = Map.of(
            UpgradeType.SPEED, 3,
            UpgradeType.POWER, 3,
            UpgradeType.OVERDRIVE, 3);
    private final HbmLegacyLoadedTileState legacyLoadedTile = new HbmLegacyLoadedTileState();
    private final LegacyMachineUpgradeManager.SlotCache upgradeSlotCache =
            new LegacyMachineUpgradeManager.SlotCache(SLOT_UPGRADE_END - SLOT_UPGRADE_START + 1);
    private final ItemStackHandler items = new ItemStackHandler(17) {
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
            if (slot >= SLOT_INPUT_START && slot <= SLOT_INPUT_END) {
                GenericMachineRecipe recipe = getSelectedRecipeDefinition();
                return level != null && GenericMachineRecipeRuntime.isItemValidForCurrentRecipe(
                        recipe, GenericMachineRecipe.Machine.ASSEMBLY_MACHINE, level, slot, stack, INPUT_SLOTS,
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
    private final HbmFluidTank inputTank = new HbmFluidTank(HbmFluids.NONE, TANK_CAPACITY);
    private final HbmFluidTank outputTank = new HbmFluidTank(HbmFluids.NONE, TANK_CAPACITY);
    private final List<HbmFluidTank> inputTankList = List.of(inputTank);
    private final List<HbmFluidTank> outputTankList = List.of(outputTank);
    private final List<HbmFluidTank> allTankList = List.of(inputTank, outputTank);
    private final HbmFluidPortSubscriptionTracker fluidPortSubscriptions = new HbmFluidPortSubscriptionTracker();
    /** Full inventory capability for menu/internal callers (side == null only). */
    private LazyOptional<IItemHandler> internalItemHandler = LazyOptional.of(() -> items);
    /** Legacy ISidedInventory input/output mapping for external automation. */
    private LazyOptional<IItemHandler> externalItemHandler = com.hbm.ntm.util.MachineItemCapability.create(AssemblyAccessibleItemHandler::new);
    private LazyOptional<IEnergyStorage> energyHandler = com.hbm.ntm.util.MachineCapabilityLease.create(live -> new ForgeEnergyAdapter(energy, true, false, live));
    private final MachineFluidCapability fluidHandler = MachineFluidCapability.recipe(
            inputTankList, outputTankList, this::onFluidContentsChanged, this::isLoaded);
    private final AssemblerArm[] arms = new AssemblerArm[] { new AssemblerArm(1L), new AssemblerArm(2L) };

    private boolean didProcess;
    private double prevRing;
    private double ring;
    private double ringTarget;
    private double ringSpeed;
    private int ringDelay;
    private double progress;
    private String selectedRecipe = GenericMachineRecipeRuntime.NULL_RECIPE;
    private boolean rorRestrictedMode;
    private final RORDispatcher ror = createRorDispatcher();
    private Object audioLoop;
    private boolean wasClientProcessing;
    @Nullable
    private ProcessingFactors cachedUpgradeFactors;
    private long appliedMaxPower = Long.MIN_VALUE;
    @Nullable
    private AABB renderBounds;

    public AssemblyMachineBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ASSEMBLY_MACHINE.get(), pos, state);
        energy.bindMachineReceiver(this);
    }

    @Override
    public HbmLegacyLoadedTileState getLegacyLoadedTileState() {
        return legacyLoadedTile;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AssemblyMachineBlockEntity blockEntity) {
        if (level.getGameTime() % 20L == 0L) {
            state = LegacyFrameRenderState.syncFrameBlockState(level, pos, state, 3);
        }
        long oldPower = blockEntity.energy.getPower();
        HbmEnergyUtil.chargeStorageFromItem(blockEntity.items.getStackInSlot(SLOT_BATTERY), blockEntity, blockEntity.getReceiverSpeed());
        blockEntity.subscribeEnergyReceiverToPorts();
        blockEntity.refreshFluidPortSubscriptions();
        boolean changed = blockEntity.tickRecipe(level);
        changed = changed || oldPower != blockEntity.energy.getPower();
        if (changed) {
            blockEntity.setChanged();
        }
        blockEntity.networkPackNT(100);
        if (changed) {
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, AssemblyMachineBlockEntity blockEntity) {
        boolean skipAnimation = LegacyClientAnimationLod.shouldSkipAnimationUpdate(level, pos);
        blockEntity.prevRing = blockEntity.ring;
        boolean animate = blockEntity.didProcess && !skipAnimation;
        if (animate) {
            blockEntity.updateRing(level);
        }
        if (!skipAnimation) {
            for (AssemblerArm arm : blockEntity.arms) {
                arm.updateInterp();
                if (animate) {
                    arm.updateArm();
                    if (arm.struckThisTick()) {
                        LegacyMachineAudioBridge.playLocal(blockEntity, "hbm:block.assemblerStrike",
                                blockEntity.getVolume(0.5F), 1.0F, 50.0D);
                    }
                } else {
                    arm.returnToNullPos();
                }
            }
        }
        blockEntity.updateAudioLoop();
        if (blockEntity.wasClientProcessing && !blockEntity.didProcess) {
            LegacyMachineAudioBridge.playLocal(blockEntity, "hbm:block.assemblerStop",
                    blockEntity.getVolume(0.25F), 1.5F, 50.0D);
        }
        blockEntity.wasClientProcessing = blockEntity.didProcess;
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

    public HbmFluidTank getInputTank() {
        return inputTank;
    }

    public HbmFluidTank getOutputTank() {
        return outputTank;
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
        if (!GenericMachineRecipeSelector.canSelect(level, GenericMachineRecipe.Machine.ASSEMBLY_MACHINE,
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
        return GenericMachineRecipeRuntime.findByInternalName(level, GenericMachineRecipe.Machine.ASSEMBLY_MACHINE, selectedRecipe);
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

    public double getRing(float partialTick) {
        return Mth.lerp(partialTick, prevRing, ring);
    }

    public AssemblerArm getArm(int index) {
        return arms[index];
    }

    public boolean shouldRenderFrame() {
        return LegacyFrameRenderState.isFrameVisible(getBlockState(), level, worldPosition, 3);
    }

    private void updateAudioLoop() {
        if (level == null || !level.isClientSide) {
            return;
        }
        audioLoop = LegacyMachineAudioBridge.updateLoop(audioLoop, this, "hbm:block.motor",
                didProcess, 50.0D, 15.0F, getVolume(0.5F), 0.75F, 0.0D, 0.0D, 0.0D);
    }

    private void updateRing(Level level) {
        if (ring != ringTarget) {
            double ringDelta = Math.abs(ringTarget - ring);
            if (ringDelta <= ringSpeed) {
                ring = ringTarget;
            }
            if (ringTarget > ring) {
                ring += ringSpeed;
            }
            if (ringTarget < ring) {
                ring -= ringSpeed;
            }
            if (ringTarget == ring) {
                double sub = ringTarget >= 360.0D ? -360.0D : 360.0D;
                ringTarget += sub;
                ring += sub;
                prevRing += sub;
                ringDelay = 20 + level.random.nextInt(21);
            }
        } else {
            if (ringDelay > 0) {
                ringDelay--;
            }
            if (ringDelay <= 0) {
                ringTarget += (level.random.nextDouble() * 2.0D - 1.0D) * 135.0D;
                ringSpeed = 10.0D + level.random.nextDouble() * 5.0D;
                if (!isMuffled()) {
                    LegacyMachineAudioBridge.playLocal(this, "hbm:block.assemblerStart",
                            getVolume(0.25F), 1.25F + level.random.nextFloat() * 0.25F, 50.0D);
                }
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        writeLegacyLoadedTileNbt(tag);
        HbmInventoryMenuHelper.saveLegacyItemsCompoundToTag(tag, TAG_INVENTORY, items);
        tag.put(TAG_ENERGY, energy.serializeNBT());
        tag.putLong(TAG_LEGACY_POWER, energy.getPower());
        tag.putLong(TAG_LEGACY_MAX_POWER, energy.getMaxPower());
        inputTank.writeToNbt(tag, TAG_INPUT_TANK);
        outputTank.writeToNbt(tag, TAG_OUTPUT_TANK);
        tag.putDouble(TAG_PROGRESS, progress);
        tag.putString(TAG_RECIPE, selectedRecipe);
        tag.putBoolean(TAG_RESTRICTED_MODE, rorRestrictedMode);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        readLegacyLoadedTileNbt(tag);
        HbmInventoryMenuHelper.loadLegacyOrForgeItemsCompound(tag, TAG_INVENTORY, items);
        // Legacy dynamic capacity retains stored power before restoring the energy buffer.
        long savedPower = tag.contains(TAG_ENERGY)
                ? tag.getCompound(TAG_ENERGY).getLong(HbmEnergyStorage.DEFAULT_POWER_TAG)
                : tag.getLong(TAG_LEGACY_POWER);
        energy.setMaxPower(Math.max(DEFAULT_MAX_POWER,
                Math.max(tag.getLong(TAG_LEGACY_MAX_POWER), savedPower)));
        energy.setTransferRates(energy.getMaxPower(), 0L);
        if (tag.contains(TAG_ENERGY)) {
            energy.deserializeNBT(tag.getCompound(TAG_ENERGY));
        } else if (tag.contains(TAG_LEGACY_POWER)) {
            energy.setPower(tag.getLong(TAG_LEGACY_POWER));
        }
        if (tag.contains(TAG_INPUT_TANK)) {
            inputTank.readFromNbt(tag, TAG_INPUT_TANK);
        }
        if (tag.contains(TAG_OUTPUT_TANK)) {
            outputTank.readFromNbt(tag, TAG_OUTPUT_TANK);
        }
        progress = tag.getDouble(TAG_PROGRESS);
        selectedRecipe = tag.getString(TAG_RECIPE);
        if (selectedRecipe.isBlank()) {
            selectedRecipe = GenericMachineRecipeRuntime.NULL_RECIPE;
        }
        rorRestrictedMode = tag.getBoolean(TAG_RESTRICTED_MODE);
        invalidateUpgradeFactors();
        appliedMaxPower = Long.MIN_VALUE;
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
        // TileEntityMachineAssemblyMachine#serialize, including its single ModuleMachineAssembler state.
        writeLegacyLoadedTileBinary(data);
        LegacyFluidTankPacket.write(data, inputTank);
        LegacyFluidTankPacket.write(data, outputTank);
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
        LegacyFluidTankPacket.read(data, inputTank);
        LegacyFluidTankPacket.read(data, outputTank);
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
        // Match TileEntityMachineAssemblyMachine#serialize. This deliberately
        // excludes inventory and other persistence-only data from client state.
        writeLegacyLoadedTileClientTag(tag);
        tag.put(TAG_ENERGY, energy.serializeNBT());
        tag.putLong(TAG_LEGACY_MAX_POWER, energy.getMaxPower());
        inputTank.writeToNbt(tag, TAG_INPUT_TANK);
        outputTank.writeToNbt(tag, TAG_OUTPUT_TANK);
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
        if (tag.contains(TAG_INPUT_TANK)) {
            inputTank.readFromNbt(tag, TAG_INPUT_TANK);
        }
        if (tag.contains(TAG_OUTPUT_TANK)) {
            outputTank.readFromNbt(tag, TAG_OUTPUT_TANK);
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
        if (renderBounds == null) {
            renderBounds = new AABB(worldPosition.offset(-1, 0, -1), worldPosition.offset(2, 3, 2));
        }
        return renderBounds;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.machineAssemblyMachine");
    }

    @Override
    public boolean canReceiveClientControl(ServerPlayer player, CompoundTag tag) {
        return HbmGuiControlSecurity.hasLegacyMachineUsePermission(player, this)
                && GenericMachineRecipeSelector.isSelectionTag(tag)
                && GenericMachineRecipeSelector.canSelect(level, GenericMachineRecipe.Machine.ASSEMBLY_MACHINE,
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
        return new AssemblyMachineMenu(containerId, inventory, this);
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        internalItemHandler = LazyOptional.of(() -> items);
        externalItemHandler = com.hbm.ntm.util.MachineItemCapability.create(AssemblyAccessibleItemHandler::new);
        energyHandler = com.hbm.ntm.util.MachineCapabilityLease.create(live -> new ForgeEnergyAdapter(energy, true, false, live));
        fluidHandler.revive();
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        internalItemHandler.invalidate();
        externalItemHandler.invalidate();
        energyHandler.invalidate();
        fluidHandler.invalidate();
    }

    @Override
    public LazyOptional<IItemHandler> getProxyInventory() {
        return externalItemHandler;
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
                level, GenericMachineRecipe.Machine.ASSEMBLY_MACHINE, selectedRecipe);
        updateDynamicCapacity(recipe);

        ProcessingResult result = GenericMachineRecipeRuntime.update(level, GenericMachineRecipe.Machine.ASSEMBLY_MACHINE,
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

    /** Legacy GUI selects the alternate progress texture while the ROR-restricted recipe mode is active. */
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
        java.util.Optional.ofNullable(ModItems.legacyItem("meteorite_sword_alloyed"))
                .filter(item -> items.getStackInSlot(SLOT_BATTERY).is(item.get()))
                .flatMap(ignored -> java.util.Optional.ofNullable(ModItems.legacyItem("meteorite_sword_machined")))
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
        // A Forge item capability is a physical automation surface, not a
        // dump of the menu inventory.  In particular, a blocked input is
        // still an input: exposing it here lets hoppers/pipes remove the
        // machine's raw materials.  Legacy automation may insert inputs,
        // while extraction is restricted to the actual product slot.
        return slot == SLOT_OUTPUT;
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

    private class AssemblyAccessibleItemHandler implements IItemHandler {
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

    public static class AssemblerArm {
        private static final double[][] POSITIONS = new double[][] {
                {45.0D, -15.0D, -5.0D},
                {15.0D, 15.0D, -15.0D},
                {25.0D, 10.0D, -15.0D},
                {30.0D, 0.0D, -10.0D},
                {70.0D, -10.0D, -25.0D}
        };

        private final java.util.Random random;
        private final double[] angles = new double[4];
        private final double[] prevAngles = new double[4];
        private final double[] targetAngles = new double[4];
        private final double[] speed = new double[4];
        private ArmActionState state = ArmActionState.ASSUME_POSITION;
        private int actionDelay;

        private AssemblerArm(long seed) {
            this.random = new java.util.Random(seed);
            resetSpeed();
        }

        private void updateInterp() {
            System.arraycopy(angles, 0, prevAngles, 0, angles.length);
        }

        private void returnToNullPos() {
            for (int i = 0; i < 4; i++) {
                targetAngles[i] = 0.0D;
            }
            for (int i = 0; i < 3; i++) {
                speed[i] = 3.0D;
            }
            speed[3] = 0.25D;
            state = ArmActionState.RETRACT_STRIKER;
            move();
        }

        private void updateArm() {
            resetSpeed();
            if (actionDelay > 0) {
                actionDelay--;
                return;
            }
            switch (state) {
                case ASSUME_POSITION -> {
                    if (move()) {
                        actionDelay = 2;
                        state = ArmActionState.EXTEND_STRIKER;
                        targetAngles[3] = -0.75D;
                    }
                }
                case EXTEND_STRIKER -> {
                    if (move()) {
                        state = ArmActionState.RETRACT_STRIKER;
                        targetAngles[3] = 0.0D;
                    }
                }
                case RETRACT_STRIKER -> {
                    if (move()) {
                        actionDelay = 2 + random.nextInt(5);
                        chooseNewArmPosition();
                        state = ArmActionState.ASSUME_POSITION;
                    }
                }
            }
        }

        private void resetSpeed() {
            speed[0] = 15.0D;
            speed[1] = 15.0D;
            speed[2] = 15.0D;
            speed[3] = 0.5D;
        }

        private void chooseNewArmPosition() {
            int chosen = random.nextInt(POSITIONS.length);
            targetAngles[0] = POSITIONS[chosen][0];
            targetAngles[1] = POSITIONS[chosen][1];
            targetAngles[2] = POSITIONS[chosen][2];
        }

        private boolean move() {
            boolean didMove = false;
            for (int i = 0; i < angles.length; i++) {
                if (angles[i] == targetAngles[i]) {
                    continue;
                }
                didMove = true;
                double delta = Math.abs(angles[i] - targetAngles[i]);
                if (delta <= speed[i]) {
                    angles[i] = targetAngles[i];
                } else if (angles[i] < targetAngles[i]) {
                    angles[i] += speed[i];
                } else {
                    angles[i] -= speed[i];
                }
            }
            return !didMove;
        }

        private boolean struckThisTick() {
            return prevAngles[3] != angles[3] && angles[3] == -0.75D;
        }

        public double[] getPositions(float partialTick) {
            return new double[] {
                    Mth.lerp(partialTick, prevAngles[0], angles[0]),
                    Mth.lerp(partialTick, prevAngles[1], angles[1]),
                    Mth.lerp(partialTick, prevAngles[2], angles[2]),
                    Mth.lerp(partialTick, prevAngles[3], angles[3])
            };
        }

        public double getPosition(float partialTick, int index) {
            return Mth.lerp(partialTick, prevAngles[index], angles[index]);
        }

        private enum ArmActionState {
            ASSUME_POSITION,
            EXTEND_STRIKER,
            RETRACT_STRIKER
        }
    }

    @Override
    public java.util.Map<UpgradeType, Integer> getValidUpgrades() {
        return VALID_UPGRADES;
    }
}
