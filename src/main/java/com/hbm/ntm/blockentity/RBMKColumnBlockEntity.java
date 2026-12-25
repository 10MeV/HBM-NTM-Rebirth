package com.hbm.ntm.blockentity;

import com.hbm.saveddata.satellites.SatelliteRayScan;
import com.hbm.saveddata.satellites.SatelliteRayScan.RayEvent;
import com.hbm.ntm.api.block.LegacyLookOverlay;
import com.hbm.ntm.api.block.LegacyLookOverlayProvider;
import com.hbm.ntm.block.RBMKColumnBlock;
import com.hbm.ntm.block.LegacyCoriumFiniteBlock;
import com.hbm.ntm.api.common.CopiableSettings;
import com.hbm.ntm.api.redstoneoverradio.RORInfo;
import com.hbm.ntm.api.redstoneoverradio.RORInteractive;
import com.hbm.ntm.api.redstoneoverradio.RORValueProvider;
import com.hbm.ntm.api.tile.InfoProviderEC;
import com.hbm.ntm.compat.CompatEnergyControl;
import com.hbm.ntm.energy.ForgeEnergyAdapter;
import com.hbm.ntm.energy.HbmEnergyUtil;
import com.hbm.ntm.energy.HbmEnergyReceiver;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidNet;
import com.hbm.ntm.fluid.HbmFluidNode;
import com.hbm.ntm.fluid.HbmFluidOverpressure;
import com.hbm.ntm.fluid.HbmFluidReceiver;
import com.hbm.ntm.fluid.HbmFluidItemTransfer;
import com.hbm.ntm.fluid.HbmFluidSideMode;
import com.hbm.ntm.fluid.HbmFluidStack;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluidUtil.FluidPort;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.HbmStandardFluidReceiver;
import com.hbm.ntm.fluid.HbmStandardFluidSender;
import com.hbm.ntm.fluid.trait.HeatableFluidTrait;
import com.hbm.ntm.fluid.trait.HeatableFluidTrait.HeatingStep;
import com.hbm.ntm.fluid.trait.HeatableFluidTrait.HeatingType;
import com.hbm.ntm.entity.effect.DigammaSpearEntity;
import com.hbm.ntm.entity.projectile.RBMKDebrisEntity;
import com.hbm.ntm.item.RBMKFuelRodItem;
import com.hbm.ntm.multiblock.LegacyMultiblockLayout;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.neutron.NeutronNodeWorld;
import com.hbm.ntm.neutron.NeutronHandler;
import com.hbm.ntm.neutron.RBMKAbsorberColumn;
import com.hbm.ntm.neutron.RBMKAutoloaderPlanner;
import com.hbm.ntm.neutron.RBMKBaseRuntimePlanner;
import com.hbm.ntm.neutron.RBMKBoilerRuntime;
import com.hbm.ntm.neutron.RBMKBoilerState;
import com.hbm.ntm.neutron.RBMKColumnLifecyclePlanner;
import com.hbm.ntm.neutron.RBMKConsolePlanner;
import com.hbm.ntm.neutron.RBMKControlColumn;
import com.hbm.ntm.neutron.RBMKControlRodPlanner;
import com.hbm.ntm.neutron.RBMKControlState;
import com.hbm.ntm.neutron.RBMKCoolerRuntime;
import com.hbm.ntm.neutron.RBMKCoolerState;
import com.hbm.ntm.neutron.RBMKDebrisPlanner.RBMKDebrisType;
import com.hbm.ntm.neutron.RBMKDialRuntime;
import com.hbm.ntm.neutron.RBMKFuelColumnRuntime;
import com.hbm.ntm.neutron.RBMKFuelRodColumnPlanner;
import com.hbm.ntm.neutron.RBMKFuelRodSpec;
import com.hbm.ntm.neutron.RBMKFuelRodState;
import com.hbm.ntm.neutron.RBMKHeaterRuntime;
import com.hbm.ntm.neutron.RBMKHeaterState;
import com.hbm.ntm.neutron.RBMKMeltdownSequencePlanner;
import com.hbm.ntm.neutron.RBMKMeltPlanner;
import com.hbm.ntm.neutron.RBMKNeutronColumn;
import com.hbm.ntm.neutron.RBMKNeutronHandler;
import com.hbm.ntm.neutron.RBMKOutgasserColumn;
import com.hbm.ntm.neutron.RBMKOutgasserState;
import com.hbm.ntm.neutron.RBMKReaSimRodColumn;
import com.hbm.ntm.neutron.RBMKRodColumn;
import com.hbm.ntm.neutron.RBMKRodFluxState;
import com.hbm.ntm.neutron.RBMKRuntimeSettings;
import com.hbm.ntm.neutron.RBMKStructureDimensions;
import com.hbm.ntm.neutron.RBMKThermalRuntime;
import com.hbm.ntm.neutron.RBMKThermalState;
import com.hbm.ntm.particle.ParticleUtil;
import com.hbm.ntm.recipe.ModRecipes;
import com.hbm.ntm.recipe.StackRecipeCache;
import java.util.Optional;
import com.hbm.ntm.recipe.OutgasserRecipe;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.sound.LegacySoundPlayer;
import com.hbm.ntm.util.AchievementHandler;
import com.hbm.ntm.util.HbmMachinePerformanceCounters;
import com.hbm.ntm.util.HbmItemStackUtil;
import com.hbm.ntm.util.HbmRegistryUtil;
import com.hbm.tileentity.machine.rbmk.IRBMKFluxReceiver;
import com.hbm.tileentity.machine.rbmk.IRBMKLoadable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class RBMKColumnBlockEntity extends HbmFluidNetworkBlockEntity
        implements RBMKNeutronColumn, RBMKAbsorberColumn, RBMKControlColumn, RBMKRodColumn,
        RBMKOutgasserColumn, IRBMKFluxReceiver, IRBMKLoadable, HbmStandardFluidReceiver,
        HbmStandardFluidSender, HbmEnergyReceiver, RORValueProvider, RORInteractive, CopiableSettings,
        LegacyLookOverlayProvider, InfoProviderEC {
    public static final String TAG_HEAT = "heat";
    public static final String TAG_REASIM_WATER = "reasimWater";
    public static final String TAG_REASIM_STEAM = "reasimSteam";
    public static final String TAG_FUEL_ROD = "rod";
    public static final String TAG_STORAGE_ITEMS = "items";
    public static final String TAG_STORAGE_SLOT = "slot";
    public static final String TAG_OUTGASSER_ITEMS = "outgasserItems";
    public static final String TAG_STARTING_LEVEL = "startingLevel";
    public static final String TAG_CRANE_INDICATOR = "craneIndicator";
    public static final String TAG_COLOR = "color";
    public static final String TAG_LEVEL = "level";
    public static final String TAG_LEVEL_LOWER = "levelLower";
    public static final String TAG_LEVEL_UPPER = "levelUpper";
    public static final String TAG_HEAT_LOWER = "heatLower";
    public static final String TAG_HEAT_UPPER = "heatUpper";
    public static final String TAG_FUNCTION = "function";
    public static final String TAG_OUTGASSER_PROGRESS = RBMKOutgasserState.TAG_PROGRESS;
    private static final String TAG_BOILER_FEED = "feed";
    private static final String TAG_BOILER_STEAM = "steam";
    private static final String TAG_HEATER_ITEMS = "heaterItems";
    private static final String TAG_HEATER_FEED = "heater_feed";
    private static final String TAG_HEATER_OUTPUT = "heater_output";
    private static final String TAG_COOLER_COLD = "t0";
    private static final String TAG_COOLER_WARM = "t1";
    private static final String TAG_OUTGASSER_GAS = "gas";
    private static final String TAG_CLIENT_SYNC = "rbmkClientState";
    private static final int BOILER_FEED_CAPACITY = 10_000;
    private static final int BOILER_STEAM_CAPACITY = 1_000_000;
    private static final int HEATER_TANK_CAPACITY = 16_000;
    private static final int COOLER_TANK_CAPACITY = 4_000;
    private static final int OUTGASSER_GAS_CAPACITY = 64_000;
    public static final int OUTGASSER_DURATION = 10_000;
    private static final int COOLER_TRANSFER_MB = 50;
    private static final double COOLER_HEAT_REMOVED = 200.0D;
    private static final int LAYOUT_REPAIR_INTERVAL = 20;
    private static final String[] CONTROL_ROR_INFO = {
            RORInfo.PREFIX_VALUE + "extraction",
            RORInfo.PREFIX_FUNCTION + "setrods" + RORInteractive.NAME_SEPARATOR + "percent",
            RORInfo.PREFIX_FUNCTION + "extendrods" + RORInteractive.NAME_SEPARATOR + "percent"
    };
    private static final String[] CONTROL_AUTO_ROR_INFO = {
            RORInfo.PREFIX_VALUE + "extraction"
    };
    private static final String[] BOILER_ROR_INFO = {
            RORInfo.PREFIX_VALUE + "feed",
            RORInfo.PREFIX_VALUE + "steam",
            RORInfo.PREFIX_VALUE + "consumption"
    };
    private static final String[] HEATER_ROR_INFO = {
            RORInfo.PREFIX_VALUE + "in",
            RORInfo.PREFIX_VALUE + "out"
    };
    private static final String[] COOLER_ROR_INFO = {
            RORInfo.PREFIX_VALUE + "heat",
            RORInfo.PREFIX_VALUE + "in",
            RORInfo.PREFIX_VALUE + "out"
    };
    private static final String[] OUTGASSER_ROR_INFO = {
            RORInfo.PREFIX_VALUE + "gas",
            RORInfo.PREFIX_VALUE + "gasmax",
            RORInfo.PREFIX_VALUE + "progress",
            RORInfo.PREFIX_VALUE + "type"
    };
    private static final String[] NO_ROR_INFO = {};

    private double heat = 20.0D;
    private int reasimWater;
    private int reasimSteam;
    private int craneIndicator;
    /** Guards the recursive onRemove calls caused by a meltdown replacing its own columns. */
    private boolean legacyBreakMeltdownInProgress;
    private int boilerVentDelay;
    private int lastBoilerConsumption;
    private int lastBoilerOutput;
    private final List<BlockPos> thermalNeighborCache = new ArrayList<>(4);
    private ItemStack fuelRod = ItemStack.EMPTY;
    private final RBMKRodFluxState rodFluxState = new RBMKRodFluxState();
    private final RBMKControlState controlState = new RBMKControlState();
    private final IItemHandlerModifiable rodItems = new IItemHandlerModifiable() {
        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            return hasOperationalLayout() && slot == 0 ? fuelRod : ItemStack.EMPTY;
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            if (slot != 0 || stack.isEmpty() || !(stack.getItem() instanceof RBMKFuelRodItem) || !isFuelSlotEmpty()) {
                return stack;
            }
            if (!simulate) {
                fuelRod = stack.copyWithCount(1);
                rodFluxState.setHasRod(true);
                setChanged();
            }
            ItemStack remainder = stack.copy();
            remainder.shrink(1);
            return remainder;
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            // Keep this port's one-item limit even when the ordinary GUI left a larger stack.
            return rodMenuItems.extractItem(slot, Math.min(1, amount), simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return hasOperationalLayout() && slot == 0 && stack.getItem() instanceof RBMKFuelRodItem;
        }

        @Override
        public void setStackInSlot(int slot, @NotNull ItemStack stack) {
            if (!hasOperationalLayout() || slot != 0) {
                return;
            }
            if (stack.isEmpty()) {
                fuelRod = ItemStack.EMPTY;
                rodFluxState.clearRodTick();
            } else if (stack.getItem() instanceof RBMKFuelRodItem) {
                fuelRod = stack.copy();
                fuelRod.setCount(1);
                rodFluxState.setHasRod(true);
            }
            setChanged();
        }
    };
    private LazyOptional<IItemHandler> rodItemHandler = LazyOptional.of(() -> rodItems);
    private LazyOptional<IEnergyStorage> controlEnergyHandler = com.hbm.ntm.util.MachineCapabilityLease.create(live -> new ForgeEnergyAdapter(this, true, false, live));
    private final IItemHandlerModifiable rodMenuItems = new RodMenuItemHandler();
    private final ItemStackHandler storageItems = new ItemStackHandler(12) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return stack.getItem() instanceof RBMKFuelRodItem;
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return isItemValid(slot, stack) ? super.insertItem(slot, stack, simulate) : stack;
        }
    };
    private LazyOptional<IItemHandler> storageItemHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> new StorageAutomationItemHandler());
    private final ItemStackHandler outgasserItems = new ItemStackHandler(2) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return slot == 0 && outgasserRecipeFor(stack) != null;
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot == 1 ? 64 : super.getSlotLimit(slot);
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return isItemValid(slot, stack) ? super.insertItem(slot, stack, simulate) : stack;
        }
    };
    private final ItemStackHandler heaterItems = new ItemStackHandler(1) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private LazyOptional<IItemHandler> heaterItemHandler = LazyOptional.of(() -> this.heaterMenuItems);
    private final IItemHandlerModifiable storageMenuItems = new LayoutGuardedMenuItemHandler(storageItems);
    private final IItemHandlerModifiable outgasserMenuItems = new LayoutGuardedMenuItemHandler(outgasserItems);
    private final IItemHandlerModifiable outgasserAutomationItems = new OutgasserAutomationItemHandler();
    private LazyOptional<IItemHandler> outgasserAutomationItemHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> outgasserAutomationItems);
    private final IItemHandlerModifiable heaterMenuItems = new LayoutGuardedItemHandler(heaterItems);
    private double startingLevel;
    @Nullable
    private RBMKControlRodPlanner.RBMKColor color;
    private LegacyMultiblockLayout renderBoundsLayout;
    private BlockPos renderBoundsPosition;
    private AABB cachedRenderBounds;
    private int renderBoundsFallbackHeight = Integer.MIN_VALUE;
    private double levelLower;
    private double levelUpper;
    private double heatLower;
    private double heatUpper;
    private RBMKControlRodPlanner.RBMKFunction function = RBMKControlRodPlanner.RBMKFunction.LINEAR;
    private final HbmFluidTank boilerFeedTank;
    private final HbmFluidTank boilerSteamTank;
    private final HbmFluidTank heaterFeedTank;
    private final HbmFluidTank heaterOutputTank;
    private final HbmFluidTank coolerColdTank;
    private final HbmFluidTank coolerWarmTank;
    private final HbmFluidTank outgasserGasTank;
    private List<HbmFluidTank> columnTanks;
    private final RBMKOutgasserState outgasserState = new RBMKOutgasserState();
    private final RBMKCoolerState coolerState = new RBMKCoolerState();
    private final List<BlockPos> coolerNeighborCache = new ArrayList<>(25);

    public RBMKColumnBlockEntity(BlockPos pos, BlockState state) {
        this(pos, state, TankBundle.create());
    }

    private RBMKColumnBlockEntity(BlockPos pos, BlockState state, TankBundle tanks) {
        super(ModBlockEntities.RBMK_COLUMN.get(), pos, state, tanks.allTanks());
        this.boilerFeedTank = tanks.boilerFeedTank();
        this.boilerSteamTank = tanks.boilerSteamTank();
        this.heaterFeedTank = tanks.heaterFeedTank();
        this.heaterOutputTank = tanks.heaterOutputTank();
        this.coolerColdTank = tanks.coolerColdTank();
        this.coolerWarmTank = tanks.coolerWarmTank();
        this.outgasserGasTank = tanks.outgasserGasTank();
        this.columnTanks = selectColumnTanks();
    }

    public static RBMKColumnBlockEntity create(BlockPos pos, BlockState state) {
        return state.getBlock() instanceof RBMKColumnBlock column && column.kind().reasim()
                ? new ReaSim(pos, state)
                : new RBMKColumnBlockEntity(pos, state);
    }

    @Override
    public void setBlockState(BlockState state) {
        BlockState previous = getBlockState();
        super.setBlockState(state);
        if (previous.getBlock() != state.getBlock()) {
            columnTanks = selectColumnTanks();
        }
        if (previous == state || level == null || !level.isClientSide) return;
        // A lid change updates only the core state, including through commands. The
        // static top can occupy another chunk section, so refresh every owned segment.
        requestModelDataUpdate();
        for (int segment = 1; segment <= RBMKStructureDimensions.columnHeightAboveCore(level); segment++) {
            BlockPos part = worldPosition.above(segment);
            if (level.getBlockEntity(part) instanceof MultiblockDummyBlockEntity dummy
                    && worldPosition.equals(dummy.getCorePos())) {
                dummy.requestModelDataUpdate();
                BlockState partState = level.getBlockState(part);
                level.sendBlockUpdated(part, partState, partState, Block.UPDATE_CLIENTS);
            }
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, RBMKColumnBlockEntity blockEntity) {
        if (blockEntity.kind().control()) {
            blockEntity.controlState.clientTick();
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, RBMKColumnBlockEntity blockEntity) {
        if (level.isClientSide || !HbmRegistryUtil.isCurrentBlockEntity(level, pos, blockEntity)) {
            return;
        }
        if (!blockEntity.ensureColumnLayout(level, pos)) {
            blockEntity.removeNeutronNodesForColumn(level);
            blockEntity.removeFluidNode();
            return;
        }
        if (blockEntity.heat < 20.0D) {
            blockEntity.heat = 20.0D;
            blockEntity.setChanged();
        }
        if (blockEntity.hasFluidColumnPorts()) {
            blockEntity.tickFluidColumn(level, pos, state);
        }
        if (blockEntity.craneIndicator > 0) {
            blockEntity.craneIndicator--;
            blockEntity.setChanged();
        }
        if (blockEntity.kind().rod()) {
            // Rods run the base thermal step between heat provision and their
            // overheat test, just like TileEntityRBMKRod#updateEntity.
            blockEntity.tickFuelRod();
        } else {
            blockEntity.tickControl();
            blockEntity.tickStorage(level);
            blockEntity.tickBaseThermal(level, pos);
        }
        blockEntity.networkPackNT(blockEntity.trackingRange());
    }

    private int trackingRange() {
        RBMKColumnBlock.Kind kind = kind();
        return kind.control() ? 100 : kind.rod() ? 25 : 15;
    }

    private boolean ensureColumnLayout(Level level, BlockPos pos) {
        // Do not invoke the write-capable layout repair path from onLoad().
        // Legacy RBMK tiles waited for the normal world tick, after all dummy
        // tile entities in the chunk had completed deserialization.  The
        // immediate modern onLoad check could otherwise mistake a saved dummy
        // whose BE was not published yet for a missing part and mutate the
        // column while the chunk was still loading.
        if (level.isClientSide || (level.getGameTime() + pos.asLong()) % LAYOUT_REPAIR_INTERVAL != 0) {
            return MultiblockHelper.isOperationalCoreLayoutComplete(level, pos);
        }
        return ensureColumnLayoutNow(level, pos);
    }

    private boolean ensureColumnLayoutNow(Level level, BlockPos pos) {
        MultiblockHelper.CoreLookup core = MultiblockHelper.findCoreAt(level, pos);
        if (core == null || !(core.state().getBlock() instanceof RBMKColumnBlock)) {
            return false;
        }
        return MultiblockHelper.ensureOperationalCoreLayoutComplete(level, core.pos());
    }

    @Override
    public RBMKNeutronHandler.RBMKType getRBMKType() {
        return kind().rbmkType();
    }

    @Override
    public boolean hasRBMKLid() {
        // TileEntityRBMKControl#isLidRemovable returned false, and the shared
        // TileEntityRBMKBase#hasLid contract therefore always returned true
        // for every manual/automatic/moderated/ReaSim control column.
        if (kind().control()) {
            return true;
        }
        BlockState state = getBlockState();
        return state.getBlock() instanceof RBMKColumnBlock && state.hasProperty(RBMKColumnBlock.LID)
                && state.getValue(RBMKColumnBlock.LID).hasLid();
    }

    @Override
    public boolean isRBMKModerated() {
        return kind().moderated();
    }

    @Override
    public void addAbsorberHeat(double heat) {
        if (!hasOperationalLayout() || getRBMKType() != RBMKNeutronHandler.RBMKType.ABSORBER) {
            return;
        }
        this.heat += heat;
        setChanged();
    }

    @Override
    public boolean hasFuelRod() {
        return hasOperationalLayout() && kind().rod() && !fuelRod.isEmpty()
                && fuelRod.getItem() instanceof RBMKFuelRodItem;
    }

    /** A manual slot can be occupied without holding an active fuel rod. */
    public boolean isFuelSlotEmpty() {
        return hasOperationalLayout() && kind().rod() && fuelRod.isEmpty();
    }

    @Override
    public double lastFluxQuantity() {
        return hasOperationalLayout() ? rodFluxState.lastFluxQuantity() : 0.0D;
    }

    public int fuelRodRenderColor() {
        if (!hasOperationalLayout()) {
            return 0x304825;
        }
        if (rodFluxState.rodColor() != 0) {
            return rodFluxState.rodColor();
        }
        return fuelRod.getItem() instanceof RBMKFuelRodItem item
                ? item.getSpec().colorTint()
                : 0x304825;
    }

    @Override
    public void receiveFlux(RBMKNeutronHandler.RBMKNeutronStream stream) {
        if (!hasOperationalLayout()) {
            return;
        }
        if (kind().rod()) {
            rodFluxState.receiveFlux(stream);
            setChanged();
            return;
        }
        if (kind() == RBMKColumnBlock.Kind.OUTGASSER) {
            RBMKOutgasserState.OutgasserFluxResult result =
                    outgasserState.receiveFlux(stream, runtimeSettings(), canProcessFlux());
            if (result.shouldProcessRecipe()) {
                processOutgasserRecipe();
            }
            if (result.addedProgress() > 0.0D || result.shouldProcessRecipe()) {
                setChanged();
            }
        }
    }

    @Override
    public boolean canProcessFlux() {
        return hasOperationalLayout() && kind() == RBMKColumnBlock.Kind.OUTGASSER && canProcessOutgasserRecipe();
    }

    @Override
    public double controlLevel() {
        if (!hasOperationalLayout()) {
            return 0.0D;
        }
        return kind().control() ? controlState.level() : 0.0D;
    }

    @Override
    public double controlMultiplier() {
        return hasOperationalLayout() ? calculateControlMultiplier(kind()) : 0.0D;
    }

    public double heat() {
        return heat;
    }

    public double maxHeat() {
        return 1500.0D;
    }

    public int reasimWater() {
        return reasimWater;
    }

    public int reasimSteam() {
        return reasimSteam;
    }

    public int craneIndicator() {
        return craneIndicator;
    }

    public void setCraneIndicator(int ticks) {
        int next = Math.max(0, ticks);
        if (craneIndicator != next) {
            craneIndicator = next;
            setChanged();
        }
    }

    public int receiveReaSimWater(int amount) {
        if (!hasOperationalLayout() || amount <= 0) {
            return 0;
        }
        int accepted = Math.min(amount, RBMKThermalState.MAX_WATER - reasimWater);
        if (accepted <= 0) {
            return 0;
        }
        reasimWater += accepted;
        setChanged();
        return accepted;
    }

    public int extractReaSimSteam(int amount) {
        if (!hasOperationalLayout() || amount <= 0) {
            return 0;
        }
        int extracted = Math.min(amount, reasimSteam);
        if (extracted <= 0) {
            return 0;
        }
        reasimSteam -= extracted;
        setChanged();
        return extracted;
    }

    public ItemStack fuelRod() {
        return hasOperationalLayout() ? fuelRod.copy() : ItemStack.EMPTY;
    }

    public boolean isFuelRodColumn() {
        return kind().rod();
    }

    public RBMKFuelRodSpec autoloaderFuelSpec() {
        return hasOperationalLayout() && fuelRod.getItem() instanceof RBMKFuelRodItem item ? item.getSpec() : null;
    }

    public RBMKFuelRodState autoloaderFuelState() {
        return hasOperationalLayout() && fuelRod.getItem() instanceof RBMKFuelRodItem item ? item.getState(fuelRod) : null;
    }

    public boolean coldEnoughForAutoloader() {
        return hasOperationalLayout() && kind().rod()
                && RBMKFuelColumnRuntime.coldEnoughForAutoloader(autoloaderFuelState());
    }

    public boolean shouldAutoloaderReplaceFuelRod(int cycle) {
        return hasOperationalLayout() && kind().rod() && RBMKAutoloaderPlanner.needsReplacement(
                fuelRod.isEmpty(), autoloaderFuelSpec(), autoloaderFuelState(), cycle);
    }

    public boolean autoloaderLoadFuelRod(ItemStack stack) {
        if (!isFuelSlotEmpty() || !(stack.getItem() instanceof RBMKFuelRodItem item)) {
            return false;
        }
        RBMKFuelRodColumnPlanner.LoadPlan plan =
                RBMKFuelRodColumnPlanner.planAutoloaderLoad(item.getLegacyRodId(), true);
        if (!plan.accepted()) {
            return false;
        }
        fuelRod = stack.copy();
        fuelRod.setCount(1);
        rodFluxState.setHasRod(true);
        setChanged();
        return true;
    }

    public ItemStack autoloaderUnloadFuelRod() {
        if (!hasOperationalLayout() || !hasFuelRod() || !(fuelRod.getItem() instanceof RBMKFuelRodItem item)) {
            return ItemStack.EMPTY;
        }
        RBMKFuelRodState state = item.getState(fuelRod);
        RBMKFuelRodColumnPlanner.UnloadPlan plan =
                RBMKFuelRodColumnPlanner.planAutoloaderUnload(item.getLegacyRodId(), state);
        if (!plan.accepted()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = fuelRod.copy();
        fuelRod = ItemStack.EMPTY;
        rodFluxState.clearRodTick();
        setChanged();
        return stack;
    }

    public boolean loadFuelRod(ItemStack stack) {
        if (!isFuelSlotEmpty() || !(stack.getItem() instanceof RBMKFuelRodItem)) {
            return false;
        }
        fuelRod = stack.copy();
        fuelRod.setCount(1);
        rodFluxState.setHasRod(true);
        setChanged();
        return true;
    }

    public ItemStack manualUnloadFuelRod() {
        if (!hasOperationalLayout() || !hasFuelRod() || !(fuelRod.getItem() instanceof RBMKFuelRodItem item)) {
            return ItemStack.EMPTY;
        }
        RBMKFuelRodState state = item.getState(fuelRod);
        RBMKFuelRodColumnPlanner.UnloadPlan plan =
                RBMKFuelRodColumnPlanner.planManualUnload(item.getLegacyRodId(), state);
        if (!plan.accepted()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = fuelRod.copy();
        fuelRod = ItemStack.EMPTY;
        rodFluxState.clearRodTick();
        setChanged();
        return stack;
    }

    public boolean isCraneLoadable() {
        return hasOperationalLayout() && (kind().rod() || kind().storage());
    }

    public boolean canCraneLoad(ItemStack stack) {
        if (!hasOperationalLayout() || stack.isEmpty() || !(stack.getItem() instanceof RBMKFuelRodItem)) {
            return false;
        }
        if (kind().rod()) {
            // A successful crane transfer hands off the entire held stack. Only storage can keep a saved overstack.
            return fuelRod.isEmpty() && stack.getCount() == 1;
        }
        return canLoadStorageRod();
    }

    public boolean canCraneUnload() {
        if (!hasOperationalLayout()) {
            return false;
        }
        if (kind().rod()) {
            // IRBMKLoadable#canUnload had no hand/autoloader heat limit.
            return hasFuelRod();
        }
        return canUnloadStorageRod();
    }

    public boolean craneLoad(ItemStack stack) {
        if (!canCraneLoad(stack)) {
            return false;
        }
        return kind().rod() ? loadFuelRod(stack) : loadStorageRod(stack);
    }

    public ItemStack craneUnload() {
        if (!hasOperationalLayout()) {
            return ItemStack.EMPTY;
        }
        if (kind().rod()) {
            if (!hasFuelRod()) {
                return ItemStack.EMPTY;
            }
            ItemStack stack = fuelRod.copy();
            fuelRod = ItemStack.EMPTY;
            rodFluxState.clearRodTick();
            setChanged();
            return stack;
        }
        ItemStack stack = provideNextStorageRod();
        if (!stack.isEmpty()) {
            unloadStorageRod();
        }
        return stack;
    }

    @Override
    public boolean canLoad(ItemStack toLoad) {
        return canCraneLoad(toLoad);
    }

    @Override
    public void load(ItemStack toLoad) {
        craneLoad(toLoad);
    }

    @Override
    public boolean canUnload() {
        return canCraneUnload();
    }

    @Override
    public ItemStack provideNext() {
        if (kind().rod()) {
            return hasFuelRod() ? fuelRod.copy() : ItemStack.EMPTY;
        }
        return provideNextStorageRod();
    }

    @Override
    public void unload() {
        if (!hasOperationalLayout()) {
            return;
        }
        if (kind().rod()) {
            craneUnload();
            return;
        }
        unloadStorageRod();
    }

    public boolean canManualUnloadFuelRod() {
        if (!hasOperationalLayout() || !hasFuelRod() || !(fuelRod.getItem() instanceof RBMKFuelRodItem item)) {
            return false;
        }
        RBMKFuelRodState state = item.getState(fuelRod);
        return RBMKFuelRodColumnPlanner.planManualUnload(item.getLegacyRodId(), state).accepted();
    }

    public ItemStack removeFuelRodForDrop() {
        if (fuelRod.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = fuelRod.copy();
        fuelRod = ItemStack.EMPTY;
        rodFluxState.clearRodTick();
        setChanged();
        return stack;
    }

    public ItemStackHandler storageItems() {
        return storageItems;
    }

    public IItemHandlerModifiable storageMenuItems() {
        return storageMenuItems;
    }

    public IItemHandlerModifiable rodItems() {
        return rodItems;
    }

    public IItemHandlerModifiable rodMenuItems() {
        return rodMenuItems;
    }

    public ItemStackHandler outgasserItems() {
        return outgasserItems;
    }

    public IItemHandlerModifiable outgasserMenuItems() {
        return outgasserMenuItems;
    }

    public ItemStackHandler heaterItems() {
        return heaterItems;
    }

    public IItemHandlerModifiable heaterMenuItems() {
        return heaterMenuItems;
    }

    public double outgasserProgress() {
        return hasOperationalLayout() ? outgasserState.progress() : 0.0D;
    }

    public HbmFluidTank boilerFeedTank() {
        return boilerFeedTank;
    }

    public HbmFluidTank boilerSteamTank() {
        return boilerSteamTank;
    }

    public HbmFluidTank heaterFeedTank() {
        return heaterFeedTank;
    }

    public HbmFluidTank heaterOutputTank() {
        return heaterOutputTank;
    }

    public HbmFluidTank outgasserGasTank() {
        return outgasserGasTank;
    }

    public boolean canLoadStorageRod() {
        return hasOperationalLayout() && kind().storage() && storageItems.getStackInSlot(11).isEmpty();
    }

    public boolean loadStorageRod(ItemStack stack) {
        if (!canLoadStorageRod() || stack.isEmpty() || !storageItems.isItemValid(11, stack)) {
            return false;
        }
        ItemStack copy = stack.copy();
        storageItems.setStackInSlot(11, copy);
        setChanged();
        return true;
    }

    public boolean canUnloadStorageRod() {
        // Ordinary manual items must stay accessible in storage. The crane can only put fuel back.
        if (!hasOperationalLayout() || !kind().storage()) {
            return false;
        }
        ItemStack first = storageItems.getStackInSlot(0);
        return !first.isEmpty() && storageItems.isItemValid(0, first);
    }

    public ItemStack provideNextStorageRod() {
        return canUnloadStorageRod() ? storageItems.getStackInSlot(0).copy() : ItemStack.EMPTY;
    }

    public void unloadStorageRod() {
        if (!canUnloadStorageRod()) {
            return;
        }
        storageItems.setStackInSlot(0, ItemStack.EMPTY);
        setChanged();
    }

    public List<ItemStack> removeStorageForDrop() {
        if (!kind().storage()) {
            return List.of();
        }
        List<ItemStack> drops = new ArrayList<>();
        for (int slot = 0; slot < storageItems.getSlots(); slot++) {
            ItemStack stack = storageItems.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                drops.add(stack.copy());
                storageItems.setStackInSlot(slot, ItemStack.EMPTY);
            }
        }
        setChanged();
        return drops;
    }

    public List<ItemStack> removeOutgasserItemsForDrop() {
        if (kind() != RBMKColumnBlock.Kind.OUTGASSER) {
            return List.of();
        }
        List<ItemStack> drops = new ArrayList<>();
        for (int slot = 0; slot < outgasserItems.getSlots(); slot++) {
            ItemStack stack = outgasserItems.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                drops.add(stack.copy());
                outgasserItems.setStackInSlot(slot, ItemStack.EMPTY);
            }
        }
        setChanged();
        return drops;
    }

    public List<ItemStack> removeHeaterItemsForDrop() {
        if (kind() != RBMKColumnBlock.Kind.HEATER) {
            return List.of();
        }
        List<ItemStack> drops = new ArrayList<>();
        for (int slot = 0; slot < heaterItems.getSlots(); slot++) {
            ItemStack stack = heaterItems.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                drops.add(stack.copy());
                heaterItems.setStackInSlot(slot, ItemStack.EMPTY);
            }
        }
        setChanged();
        return drops;
    }

    public RBMKControlState controlState() {
        return controlState;
    }

    public double startingLevel() {
        return startingLevel;
    }

    @Nullable
    public RBMKControlRodPlanner.RBMKColor color() {
        return color;
    }

    public RBMKConsolePlanner.ColumnType consoleType() {
        return switch (kind()) {
            case BLANK -> RBMKConsolePlanner.ColumnType.BLANK;
            case MODERATOR -> RBMKConsolePlanner.ColumnType.MODERATOR;
            case REFLECTOR -> RBMKConsolePlanner.ColumnType.REFLECTOR;
            case ABSORBER -> RBMKConsolePlanner.ColumnType.ABSORBER;
            case ROD, ROD_MOD -> RBMKConsolePlanner.ColumnType.FUEL;
            case ROD_REASIM, ROD_REASIM_MOD -> RBMKConsolePlanner.ColumnType.FUEL_SIM;
            case BOILER -> RBMKConsolePlanner.ColumnType.BOILER;
            case HEATER -> RBMKConsolePlanner.ColumnType.HEATEX;
            case COOLER -> RBMKConsolePlanner.ColumnType.COOLER;
            case OUTGASSER -> RBMKConsolePlanner.ColumnType.OUTGASSER;
            case STORAGE -> RBMKConsolePlanner.ColumnType.STORAGE;
            case CONTROL, CONTROL_MOD, CONTROL_REASIM -> RBMKConsolePlanner.ColumnType.CONTROL;
            case CONTROL_AUTO, CONTROL_REASIM_AUTO -> RBMKConsolePlanner.ColumnType.CONTROL_AUTO;
        };
    }

    public CompoundTag consoleData() {
        CompoundTag tag = new CompoundTag();
        if (!hasOperationalLayout()) {
            return tag;
        }
        if (kind().rod() && fuelRod.getItem() instanceof RBMKFuelRodItem item) {
            RBMKFuelRodSpec spec = item.getSpec();
            RBMKFuelRodState state = item.getState(fuelRod);
            tag.putDouble("enrichment", state.enrichment(spec));
            tag.putDouble("xenon", state.xenon());
            tag.putDouble("c_heat", state.hullHeat());
            tag.putDouble("c_coreHeat", state.coreHeat());
            tag.putDouble("c_maxHeat", spec.meltingPoint());
        }
        if (kind().control()) {
            tag.putDouble("level", controlState.level());
            tag.putDouble("targetLevel", controlState.targetLevel());
            if (!kind().automatic()) {
                tag.putShort("color", (short) (color == null ? -1 : color.ordinal()));
            }
        }
        if (kind() == RBMKColumnBlock.Kind.BOILER) {
            tag.putInt("water", boilerFeedTank.getFill());
            tag.putInt("maxWater", boilerFeedTank.getMaxFill());
            tag.putInt("steam", boilerSteamTank.getFill());
            tag.putInt("maxSteam", boilerSteamTank.getMaxFill());
            tag.putShort("type", (short) boilerSteamTank.getTankType().getId());
        }
        if (kind() == RBMKColumnBlock.Kind.HEATER) {
            tag.putInt("water", heaterFeedTank.getFill());
            tag.putInt("maxWater", heaterFeedTank.getMaxFill());
            tag.putInt("steam", heaterOutputTank.getFill());
            tag.putInt("maxSteam", heaterOutputTank.getMaxFill());
            tag.putShort("type", (short) heaterFeedTank.getTankType().getId());
            tag.putShort("hottype", (short) heaterOutputTank.getTankType().getId());
        }
        if (kind() == RBMKColumnBlock.Kind.OUTGASSER) {
            tag.putInt("gas", outgasserGasTank.getFill());
            tag.putInt("maxGas", outgasserGasTank.getMaxFill());
            tag.putShort("type", (short) outgasserGasTank.getTankType().getId());
            tag.putDouble("progress", outgasserState.progress());
        }
        return tag;
    }

    public CompoundTag diagnosticData() {
        CompoundTag tag = consoleData();
        if (!hasOperationalLayout()) {
            return tag;
        }
        tag.putDouble("heat", heat);
        tag.putDouble("maxHeat", maxHeat());
        tag.putString("rbmkType", getRBMKType().name());
        tag.putBoolean("hasLid", hasRBMKLid());

        if (kind().rod()) {
            RBMKFuelRodColumnPlanner.FuelDiagnostics diagnostics = RBMKFuelRodColumnPlanner.FuelDiagnostics.EMPTY;
            if (fuelRod.getItem() instanceof RBMKFuelRodItem item) {
                RBMKFuelRodSpec spec = item.getSpec();
                RBMKFuelRodState state = item.getState(fuelRod);
                diagnostics = RBMKFuelRodColumnPlanner.fuelDiagnostics(spec, state);
            }
            RBMKFuelRodColumnPlanner.DiagnosticNbtPlan plan =
                    RBMKFuelRodColumnPlanner.diagnosticNbtPlan(rodFluxState, diagnostics);
            tag.putDouble("fluxSlow", plan.fluxSlow());
            tag.putDouble("fluxFast", plan.fluxFast());
            tag.putBoolean("hasRod", plan.hasRod());
            if (plan.writeFuelText()) {
                tag.putString(plan.fuelYieldKey(), plan.diagnostics().fuelYield());
                tag.putString(plan.fuelXenonKey(), plan.diagnostics().fuelXenon());
                tag.putString(plan.fuelHeatKey(), plan.diagnostics().fuelHeat());
            }
        }
        return tag;
    }

    @Override
    public LegacyLookOverlay getLookOverlay(Level level, BlockPos viewedPos) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(getBlockState().getBlock().getDescriptionId()).withStyle(ChatFormatting.YELLOW));
        for (RBMKBaseRuntimePlanner.DiagnosticEntry entry :
                RBMKBaseRuntimePlanner.diagnosticEntries(diagnosticData())) {
            if (isModernOnlyDoddKey(entry.key())) {
                continue;
            }
            lines.add(Component.translatable("tile.rbmk.dodd." + entry.key())
                    .append(Component.literal(": " + entry.legacyValue())));
        }
        return LegacyLookOverlay.withTitle(
                Component.translatable("text.hbm_ntm_rebirth.c661c8ac4e6d"),
                0x00FF00,
                0x006000,
                lines);
    }

    private static boolean isModernOnlyDoddKey(String key) {
        return "maxHeat".equals(key) || "rbmkType".equals(key) || "hasLid".equals(key);
    }

    public RBMKConsolePlanner.ColumnSnapshot displaySnapshot() {
        if (!hasOperationalLayout()) {
            return null;
        }
        return RBMKConsolePlanner.displayColumnSnapshot(consoleType(), consoleData(), heat, maxHeat(),
                craneIndicator, color);
    }

    public RBMKControlRodPlanner.AutoSettings autoSettings() {
        if (!hasOperationalLayout()) {
            return new RBMKControlRodPlanner.AutoSettings(0.0D, 0.0D, 0.0D, 0.0D,
                    RBMKControlRodPlanner.RBMKFunction.LINEAR);
        }
        return new RBMKControlRodPlanner.AutoSettings(levelLower, levelUpper, heatLower, heatUpper, function);
    }

    public boolean isPoweredControlRod() {
        return kind().control() && kind().powered();
    }

    public boolean controlHasPower() {
        return kind().control() && controlState.hasPower();
    }

    @Override
    public long getPower() {
        return hasOperationalLayout() && kind().control() ? controlState.power() : 0L;
    }

    @Override
    public void setPower(long power) {
        if (!hasOperationalLayout() || !kind().control()) {
            return;
        }
        controlState.setPower(power);
        setChanged();
    }

    @Override
    public long getMaxPower() {
        return hasOperationalLayout() && isPoweredControlRod() ? RBMKControlState.MAX_POWER : 0L;
    }

    @Override
    public long getReceiverSpeed() {
        return isPoweredControlRod() ? getMaxPower() : 0L;
    }

    @Override
    public ConnectionPriority getPriority() {
        return ConnectionPriority.LOW;
    }

    public void setControlTarget(double targetLevel) {
        if (!hasOperationalLayout()) {
            return;
        }
        startingLevel = controlState.level();
        controlState.setTargetLevel(targetLevel);
        setChanged();
    }

    public void setManualControlColor(@Nullable RBMKControlRodPlanner.RBMKColor color) {
        if (!hasOperationalLayout() || !kind().control() || kind().automatic()) {
            return;
        }
        this.color = color;
        setChanged();
    }

    public void cycleBoilerCompressor() {
        if (!hasOperationalLayout() || kind() != RBMKColumnBlock.Kind.BOILER) {
            return;
        }
        RBMKBoilerState state = new RBMKBoilerState();
        state.setFeedMax(boilerFeedTank.getMaxFill());
        state.setFeedFill(boilerFeedTank.getFill());
        state.setSteamMax(boilerSteamTank.getMaxFill());
        state.setSteamFill(boilerSteamTank.getFill());
        state.setSteamGrade(steamGradeFor(boilerSteamTank.getTankType()));
        RBMKBoilerRuntime.cycleCompressor(state);
        boilerSteamTank.setTankType(fluidForSteamGrade(state.steamGrade()));
        boilerSteamTank.setFill(state.steamFill());
        onFluidContentsChanged();
        setChanged();
    }

    @Override
    public boolean canReceiveClientControl(ServerPlayer player, CompoundTag tag) {
        if (!hasOperationalLayout() || !hasLegacyControlPermission(player) || tag == null || tag.isEmpty()) {
            return false;
        }
        RBMKColumnBlock.Kind kind = kind();
        return (kind.control() && (tag.contains(TAG_LEVEL) || tag.contains(TAG_COLOR)
                || tag.contains(TAG_LEVEL_LOWER) || tag.contains(TAG_LEVEL_UPPER)
                || tag.contains(TAG_HEAT_LOWER) || tag.contains(TAG_HEAT_UPPER)
                || tag.contains(TAG_FUNCTION)))
                || (kind == RBMKColumnBlock.Kind.BOILER && tag.getBoolean("compression"));
    }

    private boolean hasLegacyControlPermission(ServerPlayer player) {
        return player != null && player.distanceToSqr(worldPosition.getX(), worldPosition.getY(),
                worldPosition.getZ()) < 400.0D;
    }

    @Override
    public void handleClientControl(ServerPlayer player, CompoundTag tag) {
        boolean changed = false;
        RBMKColumnBlock.Kind kind = kind();
        if (kind.control() && tag.contains(TAG_LEVEL)) {
            setControlTarget(Mth.clamp(tag.getDouble(TAG_LEVEL), 0.0D, 1.0D));
            changed = true;
        }
        if (kind.control() && !kind.automatic() && tag.contains(TAG_COLOR)) {
            RBMKControlRodPlanner.ColorTogglePlan plan =
                    RBMKControlRodPlanner.planColorToggle(color, tag.getInt(TAG_COLOR));
            setManualControlColor(plan.color());
            changed = true;
        }
        if (kind.control() && kind.automatic()) {
            if (tag.contains(TAG_LEVEL_LOWER)) {
                levelLower = Mth.clamp(tag.getDouble(TAG_LEVEL_LOWER), 0.0D, 100.0D);
                changed = true;
            }
            if (tag.contains(TAG_LEVEL_UPPER)) {
                levelUpper = Mth.clamp(tag.getDouble(TAG_LEVEL_UPPER), 0.0D, 100.0D);
                changed = true;
            }
            if (tag.contains(TAG_HEAT_LOWER)) {
                heatLower = Mth.clamp(tag.getDouble(TAG_HEAT_LOWER), 0.0D, 9999.0D);
                changed = true;
            }
            if (tag.contains(TAG_HEAT_UPPER)) {
                heatUpper = Mth.clamp(tag.getDouble(TAG_HEAT_UPPER), 0.0D, 9999.0D);
                changed = true;
            }
            if (tag.contains(TAG_FUNCTION)) {
                RBMKControlRodPlanner.AutoFunctionPlan plan =
                        RBMKControlRodPlanner.planAutoFunctionPacket(tag.getInt(TAG_FUNCTION));
                if (plan.accepted()) {
                    function = plan.function();
                    changed = true;
                }
            }
        }
        if (kind == RBMKColumnBlock.Kind.BOILER && tag.getBoolean("compression")) {
            cycleBoilerCompressor();
            changed = true;
        }
        if (changed) {
            setChanged();
        }
    }

    private void tickControl() {
        RBMKColumnBlock.Kind kind = kind();
        if (!kind.control()) {
            return;
        }
        if (kind.powered()) {
            subscribePoweredControlRodReceiver();
        }
        if (kind.automatic()) {
            RBMKControlRodPlanner.AutoTargetPlan target =
                    RBMKControlRodPlanner.planAutoTarget(heat, autoSettings());
            controlState.setTargetLevel(target.targetLevel());
        }
        double before = controlState.level();
        controlState.tick(kind.powered(), runtimeSettings());
        if (controlState.level() != before) {
            setChanged();
        }
    }

    private boolean subscribePoweredControlRodReceiver() {
        return level != null
                && !level.isClientSide
                && isPoweredControlRod()
                && HbmEnergyUtil.subscribeReceiverToNeighborNetwork(level, worldPosition, Direction.DOWN, this);
    }

    private boolean unsubscribePoweredControlRodReceiver() {
        return level != null
                && !level.isClientSide
                && isPoweredControlRod()
                && HbmEnergyUtil.unsubscribeReceiverFromNeighborNetwork(level, worldPosition, Direction.DOWN, this);
    }

    private void tickBaseThermal(Level level, BlockPos pos) {
        RBMKRuntimeSettings settings = runtimeSettings();
        RBMKThermalState primary = thermalState();
        List<NeighborThermalState> neighbors = cachedHorizontalNeighborThermalStates(level, pos);
        boolean equalized = RBMKThermalRuntime.equalizeWithNeighbors(
                primary,
                neighbors.stream().map(NeighborThermalState::thermalState).toList(),
                settings);
        RBMKThermalRuntime.coolPassively(primary, settings, neighbors.size());
        if (settings.reasimBoilers()) {
            RBMKThermalRuntime.boilWater(primary, settings);
        }
        applyThermalState(primary);
        if (equalized) {
            for (NeighborThermalState neighbor : neighbors) {
                neighbor.column().applyThermalState(neighbor.thermalState());
                neighbor.column().setChanged();
            }
        }
        setChanged();
    }

    private void tickFluidColumn(Level level, BlockPos pos, BlockState state) {
        returnFixedTankTypes();
        HbmFluidTank output;
        switch (kind()) {
            case BOILER -> {
                tickBoilerColumn();
                output = boilerSteamTank;
            }
            case HEATER -> {
                if (HbmFluidItemTransfer.setTankTypeFromIdentifierStack(
                        heaterItems.getStackInSlot(0), heaterFeedTank, level, pos)) {
                    onFluidContentsChanged();
                }
                tickHeaterColumn();
                output = heaterOutputTank;
            }
            case COOLER -> {
                tickCoolerColumn(level, pos);
                output = coolerWarmTank;
            }
            case OUTGASSER -> {
                outgasserState.tick(canProcessFlux());
                output = outgasserGasTank;
            }
            default -> { return; }
        }
        // The legacy columns subscribe after selecting the feed and processing it.
        // In particular a heater must see the new identifier on this very tick.
        HbmFluidNetworkBlockEntity.serverTick(level, pos, state, this);
        provideFluidIfPresent(output);
    }

    private void tickBoilerColumn() {
        RBMKBoilerState state = new RBMKBoilerState();
        state.setFeedMax(boilerFeedTank.getMaxFill());
        state.setFeedFill(boilerFeedTank.getFill());
        state.setSteamMax(boilerSteamTank.getMaxFill());
        state.setSteamFill(boilerSteamTank.getFill());
        state.setSteamGrade(steamGradeFor(boilerSteamTank.getTankType()));
        state.setVentDelay(boilerVentDelay);
        RBMKThermalState thermalState = thermalState();
        RBMKBoilerRuntime.BoilerTickResult result =
                RBMKBoilerRuntime.tickBoiler(runtimeSettings(), thermalState, state,
                        () -> 20 + level.random.nextInt(10));
        applyThermalState(thermalState);
        lastBoilerConsumption = result.waterUsed();
        lastBoilerOutput = result.steamProduced();
        boilerVentDelay = state.ventDelay();
        boilerFeedTank.setFill(state.feedFill());
        boilerSteamTank.setTankType(fluidForSteamGrade(state.steamGrade()));
        boilerSteamTank.setFill(state.steamFill());
        if (result.vented()) {
            spawnBoilerVentEffect(level);
        }
        if (result.waterUsed() > 0 || result.steamProduced() > 0 || result.vented()) {
            onFluidContentsChanged();
        }
    }

    private void spawnBoilerVentEffect(Level level) {
        int ventY = worldPosition.getY() + RBMKStructureDimensions.columnHeightAboveCore(level);
        ParticleUtil.spawnRbmkSteam(level,
                worldPosition.getX() + 0.25D + level.random.nextInt(2) * 0.5D,
                ventY,
                worldPosition.getZ() + 0.25D + level.random.nextInt(2) * 0.5D,
                worldPosition.getX() + 0.5D,
                worldPosition.getY() + 1.0D,
                worldPosition.getZ() + 0.5D);
        LegacySoundPlayer.playSoundEffect(level,
                worldPosition.getX(),
                ventY,
                worldPosition.getZ(),
                "hbm:block.steamEngineOperate",
                SoundSource.BLOCKS,
                2.0F,
                1.0F + level.random.nextFloat() * 0.25F);
    }

    private void tickHeaterColumn() {
        HeatableFluidTrait trait = heaterFeedTank.getTankType().getTrait(HeatableFluidTrait.class);
        HeatingStep step = trait == null ? null : trait.getFirstStep();
        double efficiency = trait == null ? 0.0D : trait.getEfficiency(HeatingType.HEATEXCHANGER);
        RBMKHeaterRuntime.HeatingStepSpec spec = step == null
                ? null
                : new RBMKHeaterRuntime.HeatingStepSpec(
                        step.amountRequired(),
                        step.amountProduced(),
                        step.heatRequired(),
                        step.producedType().getTemperature(),
                        efficiency);
        if (step != null) {
            heaterOutputTank.setTankType(step.producedType());
        }

        RBMKHeaterState state = new RBMKHeaterState();
        state.setFeedMax(heaterFeedTank.getMaxFill());
        state.setFeedFill(heaterFeedTank.getFill());
        state.setOutputMax(heaterOutputTank.getMaxFill());
        state.setOutputFill(heaterOutputTank.getFill());
        RBMKThermalState thermalState = thermalState();
        RBMKHeaterRuntime.HeaterTickResult result =
                RBMKHeaterRuntime.tickHeater(thermalState, state, spec);
        applyThermalState(thermalState);
        if (!result.validHeatableFluid()) {
            boolean changed = heaterFeedTank.getTankType() != HbmFluids.NONE
                    || heaterFeedTank.getFill() > 0
                    || heaterOutputTank.getTankType() != HbmFluids.NONE
                    || heaterOutputTank.getFill() > 0;
            heaterFeedTank.setTankType(HbmFluids.NONE);
            heaterOutputTank.setTankType(HbmFluids.NONE);
            if (changed) {
                onFluidContentsChanged();
            }
            return;
        }
        heaterFeedTank.setFill(state.feedFill());
        if (step != null) {
            heaterOutputTank.setTankType(step.producedType());
        }
        heaterOutputTank.setFill(state.outputFill());
        if (result.inputUsed() > 0 || result.outputProduced() > 0) {
            onFluidContentsChanged();
        }
    }

    private void tickCoolerColumn(Level level, BlockPos pos) {
        coolerState.setColdMax(coolerColdTank.getMaxFill());
        coolerState.setColdFill(coolerColdTank.getFill());
        coolerState.setHotMax(coolerWarmTank.getMaxFill());
        coolerState.setHotFill(coolerWarmTank.getFill());
        if (coolerState.timer() <= 0) {
            refreshCoolerNeighborCache(level, pos);
        }
        List<RBMKColumnBlockEntity> cachedColumns = resolveCachedCoolerColumns(level);
        List<RBMKThermalState> cachedStates = new ArrayList<>(cachedColumns.size());
        for (RBMKColumnBlockEntity column : cachedColumns) {
            cachedStates.add(column == null ? null : column.thermalState());
        }
        RBMKCoolerRuntime.CoolerTickResult result = RBMKCoolerRuntime.tickCooler(coolerState, cachedStates);
        if (!result.convertedCoolant()) {
            return;
        }
        coolerColdTank.setFill(coolerState.coldFill());
        coolerWarmTank.setTankType(HbmFluids.PERFLUOROMETHYL);
        coolerWarmTank.setFill(coolerState.hotFill());
        for (int index : result.cooledColumnIndexes()) {
            if (index >= 0 && index < cachedColumns.size()) {
                RBMKColumnBlockEntity column = cachedColumns.get(index);
                if (column != null) {
                    column.applyThermalState(cachedStates.get(index));
                    column.setChanged();
                }
            }
        }
        onFluidContentsChanged();
    }

    private void processOutgasserRecipe() {
        OutgasserRecipe recipe = outgasserRecipeFor(outgasserItems.getStackInSlot(0));
        if (recipe == null || !canProcessOutgasserRecipe(recipe)) {
            return;
        }

        outgasserItems.extractItem(0, recipe.input().count(), false);
        recipe.fluidOutput().ifPresent(fluid ->
                outgasserGasTank.fill(fluid.type(), fluid.amount(), fluid.pressure(), false));
        recipe.solidOutput().ifPresent(output -> {
            ItemStack existing = outgasserItems.getStackInSlot(1);
            if (existing.isEmpty()) {
                outgasserItems.setStackInSlot(1, output.copy());
            } else {
                ItemStack merged = existing.copy();
                merged.grow(output.getCount());
                outgasserItems.setStackInSlot(1, merged);
            }
        });
        onFluidContentsChanged();
        setChanged();
    }

    private boolean canProcessOutgasserRecipe() {
        OutgasserRecipe recipe = outgasserRecipeFor(outgasserItems.getStackInSlot(0));
        return recipe != null && canProcessOutgasserRecipe(recipe);
    }

    private boolean canProcessOutgasserRecipe(OutgasserRecipe recipe) {
        if (recipe == null || recipe.fusionOnly()) {
            return false;
        }
        ItemStack input = outgasserItems.getStackInSlot(0);
        if (input.isEmpty() || !recipe.matches(input) || recipe.input().count() > input.getMaxStackSize()) {
            return false;
        }
        if (recipe.fluidOutput().isPresent()) {
            HbmFluidStack fluid = recipe.fluidOutput().get();
            if (fluid.isEmpty() || fluid.amount() > outgasserGasTank.getSpace()) {
                return false;
            }
            if (outgasserGasTank.getFill() == 0) {
                outgasserGasTank.conform(fluid);
            } else if (outgasserGasTank.getTankType() != fluid.type()
                    || outgasserGasTank.getPressure() != fluid.pressure()) {
                return false;
            }
        }
        ItemStack output = recipe.solidOutput().orElse(null);
        if (output == null) {
            return true;
        }
        ItemStack existing = outgasserItems.getStackInSlot(1);
        int limit = Math.min(outgasserItems.getSlotLimit(1), (existing.isEmpty() ? output : existing).getMaxStackSize());
        return !output.isEmpty() && output.getCount() <= limit - existing.getCount()
                && (existing.isEmpty() || com.hbm.ntm.util.LegacyPatternMatcher.matchesLegacyExact(existing, output));
    }

    private static final StackRecipeCache<Optional<OutgasserRecipe>> OUTGASSER_RECIPES =
            new StackRecipeCache<>(() -> ModRecipes.OUTGASSER.type().get(), (level, stack) -> level.getRecipeManager()
                .getAllRecipesFor(ModRecipes.OUTGASSER.type().get())
                .stream()
                .filter(recipe -> recipe.matchesIgnoringCount(stack))
                .sorted(Comparator
                        .comparing((OutgasserRecipe recipe) -> recipe.input().legacyOreName() != null)
                        .thenComparingInt(OutgasserRecipe::sourceOrder)
                        .thenComparing(recipe -> recipe.getId().toString()))
                .findFirst());

    @Nullable
    private OutgasserRecipe outgasserRecipeFor(ItemStack stack) {
        if (level == null || stack.isEmpty()) {
            return null;
        }
        return OUTGASSER_RECIPES.get(level, stack).orElse(null);
    }

    private void provideFluidIfPresent(HbmFluidTank tank) {
        if (tank.getTankType() != HbmFluids.NONE && tank.getFill() > 0) {
            tryProvideFluidToPorts(tank.getTankType(), tank.getPressure(), this);
        }
    }

    private void returnFixedTankTypes() {
        if (boilerFeedTank.isEmpty()) {
            boilerFeedTank.setTankType(HbmFluids.WATER);
        }
        if (boilerSteamTank.getTankType() == HbmFluids.NONE) {
            boilerSteamTank.setTankType(HbmFluids.STEAM);
        }
        if (coolerColdTank.isEmpty()) {
            coolerColdTank.setTankType(HbmFluids.PERFLUOROMETHYL_COLD);
        }
        if (coolerWarmTank.isEmpty()) {
            coolerWarmTank.setTankType(HbmFluids.PERFLUOROMETHYL);
        }
        if (outgasserGasTank.getTankType() == HbmFluids.NONE) {
            outgasserGasTank.setTankType(HbmFluids.TRITIUM);
        }
    }

    @Override
    public void provideExtraInfo(CompoundTag data) {
        if (!hasOperationalLayout()) {
            return;
        }
        RBMKColumnBlock.Kind kind = kind();
        data.putDouble(CompatEnergyControl.D_HEAT_C, heat);
        data.putString("rbmkColumnKind", kind.name());
        data.putInt("rbmkX", worldPosition.getX());
        data.putInt("rbmkY", worldPosition.getY());
        data.putInt("rbmkZ", worldPosition.getZ());

        if (kind.rod()) {
            provideRodExtraInfo(data);
            return;
        }
        if (kind.control()) {
            data.putDouble(CompatEnergyControl.D_ROD_LEVEL_PERCENT, controlState.level() * 100.0D);
            data.putDouble(CompatEnergyControl.D_ROD_TARGET_PERCENT, controlState.targetLevel() * 100.0D);
            data.putDouble("rbmkControlMultiplier", controlMultiplier() * 100.0D);
            data.putBoolean("rbmkControlAutomatic", kind.automatic());
            return;
        }
        if (kind == RBMKColumnBlock.Kind.BOILER) {
            data.putDouble(CompatEnergyControl.D_CONSUMPTION_MB, lastBoilerConsumption);
            data.putDouble(CompatEnergyControl.D_OUTPUT_MB, lastBoilerOutput);
            CompatEnergyControl.putTypedTankInfo(data, CompatEnergyControl.S_RBMK_BOILER_FEED, boilerFeedTank);
            CompatEnergyControl.putTypedTankInfo(data, CompatEnergyControl.S_RBMK_BOILER_STEAM, boilerSteamTank);
            data.putInt(CompatEnergyControl.I_WATER, boilerFeedTank.getFill());
            data.putInt("rbmkWaterMax", boilerFeedTank.getMaxFill());
            data.putInt("rbmkSteam", boilerSteamTank.getFill());
            data.putInt("rbmkSteamMax", boilerSteamTank.getMaxFill());
            data.putString("rbmkSteamType", boilerSteamTank.getTankType().getName());
            data.putInt("rbmkSteamTypeId", boilerSteamTank.getTankType().getId());
            return;
        }
        if (kind == RBMKColumnBlock.Kind.HEATER) {
            CompatEnergyControl.putTypedTankInfo(data, CompatEnergyControl.S_RBMK_HEATER_FEED, heaterFeedTank);
            CompatEnergyControl.putTypedTankInfo(data, CompatEnergyControl.S_RBMK_HEATER_OUTPUT, heaterOutputTank);
            data.putInt("rbmkInput", heaterFeedTank.getFill());
            data.putInt("rbmkInputMax", heaterFeedTank.getMaxFill());
            data.putInt("rbmkOutput", heaterOutputTank.getFill());
            data.putInt("rbmkOutputMax", heaterOutputTank.getMaxFill());
            data.putString("rbmkInputType", heaterFeedTank.getTankType().getName());
            data.putString("rbmkOutputType", heaterOutputTank.getTankType().getName());
            return;
        }
        if (kind == RBMKColumnBlock.Kind.COOLER) {
            CompatEnergyControl.putTypedTankInfo(data, CompatEnergyControl.S_RBMK_COOLER_COLD, coolerColdTank);
            CompatEnergyControl.putTypedTankInfo(data, CompatEnergyControl.S_RBMK_COOLER_WARM, coolerWarmTank);
            data.putInt("rbmkInput", coolerColdTank.getFill());
            data.putInt("rbmkInputMax", coolerColdTank.getMaxFill());
            data.putInt("rbmkOutput", coolerWarmTank.getFill());
            data.putInt("rbmkOutputMax", coolerWarmTank.getMaxFill());
            return;
        }
        if (kind == RBMKColumnBlock.Kind.OUTGASSER) {
            CompatEnergyControl.putTypedTankInfo(data, CompatEnergyControl.S_RBMK_OUTGASSER_GAS, outgasserGasTank);
            data.putInt("rbmkGas", outgasserGasTank.getFill());
            data.putInt("rbmkGasMax", outgasserGasTank.getMaxFill());
            data.putDouble(CompatEnergyControl.I_PROGRESS, outgasserState.progress());
            data.putString("rbmkGasType", outgasserGasTank.getTankType().getName());
            data.putInt("rbmkGasTypeId", outgasserGasTank.getTankType().getId());
            ItemStack input = outgasserItems.getStackInSlot(0);
            data.putString("rbmkInputItem", input.isEmpty() ? "" : input.getDescriptionId());
            data.putInt("rbmkInputCount", input.getCount());
        }
    }

    private void provideRodExtraInfo(CompoundTag data) {
        data.putDouble(CompatEnergyControl.I_FLUX,
                (int) (rodFluxState.lastFluxQuantity() * rodFluxState.lastFluxRatio())
                        + (int) (rodFluxState.lastFluxQuantity() * (1.0D - rodFluxState.lastFluxRatio())));
        data.putDouble("rbmkFastFlux", rodFluxState.lastFluxQuantity() * rodFluxState.lastFluxRatio());
        data.putDouble("rbmkSlowFlux", rodFluxState.lastFluxQuantity() * (1.0D - rodFluxState.lastFluxRatio()));
        data.putDouble("rbmkFluxRatio", rodFluxState.lastFluxRatio());
        data.putBoolean("rbmkModerated", kind().moderated());

        if (fuelRod.getItem() instanceof RBMKFuelRodItem item) {
            RBMKFuelRodSpec spec = item.getSpec();
            RBMKFuelRodState state = item.getState(fuelRod);
            data.putDouble(CompatEnergyControl.D_DEPLETION_PERCENT,
                    (1.0D - state.enrichment(spec)) * 100.0D);
            data.putDouble(CompatEnergyControl.D_XENON_PERCENT, state.xenon());
            data.putDouble(CompatEnergyControl.D_SKIN_C, state.hullHeat());
            data.putDouble(CompatEnergyControl.D_CORE_C, state.coreHeat());
            data.putDouble(CompatEnergyControl.D_MELT_C, spec.meltingPoint());
            data.putString("rbmkFuel", fuelRod.getItem().getDescriptionId());
            data.putInt("rbmkFuelCount", fuelRod.getCount());
        }
    }

    private RBMKThermalState thermalState() {
        RBMKThermalState thermalState = new RBMKThermalState();
        thermalState.setHeat(heat);
        thermalState.restoreReasimBuffers(reasimWater, reasimSteam);
        thermalState.setCraneIndicator(craneIndicator);
        return thermalState;
    }

    private void applyThermalState(RBMKThermalState thermalState) {
        heat = thermalState.heat();
        reasimWater = thermalState.reasimWater();
        reasimSteam = thermalState.reasimSteam();
        craneIndicator = thermalState.craneIndicator();
    }

    @Override
    public String[] getFunctionInfo() {
        if (!hasOperationalLayout()) {
            return NO_ROR_INFO;
        }
        RBMKColumnBlock.Kind kind = kind();
        if (kind.rod()) {
            return RBMKFuelRodColumnPlanner.redstoneRadioFunctionInfo();
        }
        if (kind.control()) {
            return kind.automatic() ? CONTROL_AUTO_ROR_INFO : CONTROL_ROR_INFO;
        }
        if (kind == RBMKColumnBlock.Kind.BOILER) {
            return BOILER_ROR_INFO;
        }
        if (kind == RBMKColumnBlock.Kind.HEATER) {
            return HEATER_ROR_INFO;
        }
        if (kind == RBMKColumnBlock.Kind.COOLER) {
            return COOLER_ROR_INFO;
        }
        if (kind == RBMKColumnBlock.Kind.OUTGASSER) {
            return OUTGASSER_ROR_INFO;
        }
        return NO_ROR_INFO;
    }

    @Override
    public String provideRORValue(String name) {
        if (!hasOperationalLayout()) {
            return null;
        }
        RBMKColumnBlock.Kind kind = kind();
        if (kind.rod()) {
            return provideRodRORValue(name);
        }
        if (kind.control() && (RORInfo.PREFIX_VALUE + "extraction").equals(name)) {
            return Integer.toString((int) (controlState.level() * 100.0D));
        }
        if (kind == RBMKColumnBlock.Kind.BOILER) {
            if ((RORInfo.PREFIX_VALUE + "feed").equals(name)) {
                return Integer.toString(boilerFeedTank.getFill());
            }
            if ((RORInfo.PREFIX_VALUE + "steam").equals(name)) {
                return Integer.toString(boilerSteamTank.getFill());
            }
            if ((RORInfo.PREFIX_VALUE + "consumption").equals(name)) {
                return Integer.toString(lastBoilerConsumption);
            }
        }
        if (kind == RBMKColumnBlock.Kind.HEATER) {
            if ((RORInfo.PREFIX_VALUE + "in").equals(name)) {
                return Integer.toString(heaterFeedTank.getFill());
            }
            if ((RORInfo.PREFIX_VALUE + "out").equals(name)) {
                return Integer.toString(heaterOutputTank.getFill());
            }
        }
        if (kind == RBMKColumnBlock.Kind.COOLER) {
            if ((RORInfo.PREFIX_VALUE + "heat").equals(name)) {
                return Integer.toString((int) heat);
            }
            if ((RORInfo.PREFIX_VALUE + "in").equals(name)) {
                return Integer.toString(coolerColdTank.getFill());
            }
            if ((RORInfo.PREFIX_VALUE + "out").equals(name)) {
                return Integer.toString(coolerWarmTank.getFill());
            }
        }
        if (kind == RBMKColumnBlock.Kind.OUTGASSER) {
            if ((RORInfo.PREFIX_VALUE + "gas").equals(name)) {
                return Integer.toString(outgasserGasTank.getFill());
            }
            if ((RORInfo.PREFIX_VALUE + "gasmax").equals(name)) {
                return Integer.toString(outgasserGasTank.getMaxFill());
            }
            if ((RORInfo.PREFIX_VALUE + "progress").equals(name)) {
                return Integer.toString((int) outgasserState.progress());
            }
            if ((RORInfo.PREFIX_VALUE + "type").equals(name)) {
                return outgasserGasTank.getTankType().getName();
            }
        }
        return null;
    }

    private String provideRodRORValue(String name) {
        RBMKFuelRodState state = null;
        RBMKFuelRodSpec spec = null;
        if (fuelRod.getItem() instanceof RBMKFuelRodItem item) {
            state = item.getState(fuelRod);
            spec = item.getSpec();
        }
        RBMKFuelRodColumnPlanner.RedstoneRadioValuePlan plan =
                RBMKFuelRodColumnPlanner.redstoneRadioValue(name, thermalState(), rodFluxState, spec, state);
        return plan.present() ? plan.value() : null;
    }

    @Override
    public String runRORFunction(String name, String[] params) {
        if (!hasOperationalLayout()) {
            return null;
        }
        RBMKColumnBlock.Kind kind = kind();
        if (!kind.control() || kind.automatic()) {
            return null;
        }
        if ((RORInfo.PREFIX_FUNCTION + "setrods").equals(name) && params.length > 0) {
            int percent = RORInteractive.parseInt(params[0], 0, 100);
            setControlTarget(percent / 100.0D);
            setChanged();
            return null;
        }
        if ((RORInfo.PREFIX_FUNCTION + "extendrods").equals(name) && params.length > 0) {
            int percent = RORInteractive.parseInt(params[0], -100, 100);
            setControlTarget(Math.max(0.0D, Math.min(1.0D, controlState.targetLevel() + percent / 100.0D)));
            setChanged();
            return null;
        }
        return null;
    }

    @Override
    public boolean supportsSettingsCopy(Level level, BlockPos pos) {
        return hasOperationalLayout() && kind().control();
    }

    @Override
    public CompoundTag getSettings(Level level, BlockPos pos) {
        CompoundTag tag = new CompoundTag();
        if (!hasOperationalLayout() || !kind().control()) {
            return tag;
        }
        if (kind().automatic()) {
            tag.putDouble(TAG_LEVEL_LOWER, levelLower);
            tag.putDouble(TAG_LEVEL_UPPER, levelUpper);
            tag.putDouble(TAG_HEAT_LOWER, heatLower);
            tag.putDouble(TAG_HEAT_UPPER, heatUpper);
            tag.putInt(TAG_FUNCTION, function.ordinal());
        } else if (color != null) {
            tag.putInt(TAG_COLOR, color.ordinal());
        }
        return tag;
    }

    @Override
    public void pasteSettings(CompoundTag tag, int index, Level level, Player player, BlockPos pos) {
        if (tag == null || !hasOperationalLayout() || !kind().control()) {
            return;
        }
        if (kind().automatic()) {
            if (tag.contains(TAG_LEVEL_LOWER)) {
                levelLower = tag.getDouble(TAG_LEVEL_LOWER);
            }
            if (tag.contains(TAG_LEVEL_UPPER)) {
                levelUpper = tag.getDouble(TAG_LEVEL_UPPER);
            }
            if (tag.contains(TAG_HEAT_LOWER)) {
                heatLower = tag.getDouble(TAG_HEAT_LOWER);
            }
            if (tag.contains(TAG_HEAT_UPPER)) {
                heatUpper = tag.getDouble(TAG_HEAT_UPPER);
            }
            if (tag.contains(TAG_FUNCTION)) {
                function = safeAutoFunction(tag.getInt(TAG_FUNCTION));
            }
        } else if (tag.contains(TAG_COLOR)) {
            color = safeControlColor(tag.getInt(TAG_COLOR));
        } else {
            color = null;
        }
        syncSettingsChange();
    }

    @Override
    public List<Component> infoForDisplay(Level level, BlockPos pos) {
        if (!hasOperationalLayout() || !kind().control()) {
            return List.of();
        }
        if (kind().automatic()) {
            return List.of(
                    Component.translatable("text.hbm_ntm_rebirth.a64d554191a9", levelLower),
                    Component.translatable("text.hbm_ntm_rebirth.fa6a848aa227", levelUpper),
                    Component.translatable("text.hbm_ntm_rebirth.cc41bf22a665", heatLower),
                    Component.translatable("text.hbm_ntm_rebirth.26ad1bf4cfeb", heatUpper),
                    Component.translatable("text.hbm_ntm_rebirth.7e1aac0c0bf5", function.name()));
        }
        return List.of(Component.translatable("text.hbm_ntm_rebirth.79df64d90409", (color == null ? "none" : color.name())));
    }

    private static RBMKControlRodPlanner.RBMKColor safeControlColor(int index) {
        RBMKControlRodPlanner.RBMKColor[] colors = RBMKControlRodPlanner.RBMKColor.values();
        return index >= 0 && index < colors.length ? colors[index] : null;
    }

    private static RBMKControlRodPlanner.RBMKFunction safeAutoFunction(int index) {
        RBMKControlRodPlanner.RBMKFunction[] functions = RBMKControlRodPlanner.RBMKFunction.values();
        return index >= 0 && index < functions.length ? functions[index] : RBMKControlRodPlanner.RBMKFunction.LINEAR;
    }

    private void syncSettingsChange() {
        setChanged();
        if (level != null) {
            BlockState state = getBlockState();
            HbmMachinePerformanceCounters.blockUpdate();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
            if (!level.isClientSide) {
                networkPackNT(trackingRange());
            }
        }
    }

    private void reduceHeat(double amount) {
        heat = Math.max(RBMKThermalState.MIN_PASSIVE_HEAT, heat - Math.max(0.0D, amount));
        setChanged();
    }

    private void tickFuelRod() {
        if (!kind().rod()) {
            return;
        }
        if (!(fuelRod.getItem() instanceof RBMKFuelRodItem item)) {
            // ContainerRBMKRod uses an ordinary slot. Non-fuel contents stay
            // in the inventory while only the neutron simulation is idle.
            RBMKFuelRodColumnPlanner.planEmptyTick(rodFluxState);
            tickBaseThermal(level, worldPosition);
            return;
        }

        RBMKFuelRodState state = item.getState(fuelRod);
        if (rodFluxState.fluxQuantity() > 0.0D && level != null && level.getGameTime() % 200L == 0L) {
            SatelliteRayScan.reportEvent(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(),
                    RayEvent.INFO_NUCLEAR, 300);
        }
        RBMKThermalState thermalState = thermalState();
        RBMKFuelRodColumnPlanner.ColumnTickPlan plan = RBMKFuelRodColumnPlanner.planFuelRodSimulation(
                runtimeSettings(),
                thermalState,
                rodFluxState,
                item.getLegacyRodId(),
                state,
                hasRBMKLid(),
                RBMKFuelColumnRuntime.DEFAULT_COLUMN_MAX_HEAT,
                suppliedThermalState -> {
                    applyThermalState(suppliedThermalState);
                    tickBaseThermal(level, worldPosition);
                    suppliedThermalState.setHeat(heat);
                    suppliedThermalState.setReasimWater(reasimWater);
                    suppliedThermalState.setReasimSteam(reasimSteam);
                });

        heat = thermalState.heat();
        reasimWater = thermalState.reasimWater();
        reasimSteam = thermalState.reasimSteam();
        item.setState(fuelRod, state);
        if (level != null && plan.leakRadiation() > 0.0D) {
            RBMKNeutronHandler.settings().leakHandler().leak(level, worldPosition, (float) plan.leakRadiation());
        }
        if (level instanceof ServerLevel serverLevel && plan.meltdown()) {
            executeMeltdownSequence(serverLevel);
            return;
        }
        if (level != null && plan.spawnSuppressedMeltdownFlame()) {
            spawnSuppressedMeltdownFlame(level);
            setChanged();
            return;
        }
        if (plan.spreadFlux()) {
            if (kind().reasim()) {
                RBMKNeutronHandler.spreadReaSimFlux(this, plan.outgoingFluxQuantity(), plan.outgoingFluxRatio());
            } else {
                RBMKNeutronHandler.spreadCardinalFlux(this, plan.outgoingFluxQuantity(), plan.outgoingFluxRatio());
            }
        }
        setChanged();
    }

    private void spawnSuppressedMeltdownFlame(Level level) {
        int columnHeight = RBMKStructureDimensions.columnHeightAboveCore(level);
        ParticleUtil.spawnGasFlame(level,
                worldPosition.getX() + 0.5D,
                worldPosition.getY() + columnHeight + 0.5D,
                worldPosition.getZ() + 0.5D,
                0.0D,
                0.2D,
                0.0D);
    }

    private void executeMeltdownSequence(ServerLevel level) {
        RBMKColumnBlock.withoutLidDrops(() -> executeMeltdownSequenceWithoutLids(level));
    }

    private void executeMeltdownSequenceWithoutLids(ServerLevel level) {
        if (!HbmRegistryUtil.isCurrentBlockEntity(this)) {
            removeNeutronNodesForColumn(level);
            removeFluidNode();
            return;
        }

        List<RBMKColumnBlockEntity> columns = collectConnectedMeltdownColumns(level);
        if (columns.isEmpty()) {
            removeNeutronNodesForColumn(level);
            removeFluidNode();
            return;
        }

        boolean digamma = columns.stream().anyMatch(RBMKColumnBlockEntity::hasDigammaFuelRod);
        MeltdownFluidNetworks fluidNetworks = collectMeltdownFluidNetworks(columns);
        List<RBMKMeltdownSequencePlanner.ColumnRef> refs = columns.stream()
                .map(RBMKColumnBlockEntity::meltdownColumnRef)
                .toList();
        RBMKMeltdownSequencePlanner.MeltdownSequencePlan sequence =
                RBMKMeltdownSequencePlanner.planSequence(
                        refs,
                        digamma,
                        runtimeSettings().meltdownOverpressure(),
                        fluidNetworks.pipeNodes().size(),
                        fluidNetworks.receivers().size());

        // planSequence emits one reduction per input column in the same order.
        // Keep that order without re-scanning all N cores for each reduction.
        for (int i = 0; i < columns.size(); i++) {
            columns.get(i).executeColumnMeltdown(level, sequence.columnReductions().get(i).reduce());
        }

        executePostCoriumConversions(level, sequence.pribrisConversions());
        executeMeltdownOverpressure(level, sequence.overpressure(), fluidNetworks);
        playMeltdownEffects(level, sequence);
        awardMeltdownAchievement(level, sequence);
        spawnDigammaSpear(level, sequence);
    }

    private List<RBMKColumnBlockEntity> collectConnectedMeltdownColumns(Level level) {
        List<RBMKColumnBlockEntity> columns = new ArrayList<>();
        Set<BlockPos> visited = new HashSet<>();
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        open.add(worldPosition.immutable());

        while (!open.isEmpty()) {
            BlockPos cursor = open.removeFirst();
            if (!visited.add(cursor) || !HbmRegistryUtil.isBlockLoaded(level, cursor)) {
                continue;
            }
            // Legacy getFF/Compat.getTileStandard follows existing cores at
            // this Y. Accident propagation must neither repair structures nor
            // stop at a connected column whose upper structure is incomplete.
            if (!(level.getBlockEntity(cursor) instanceof RBMKColumnBlockEntity column) || column.isRemoved()) {
                continue;
            }
            columns.add(column);
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                open.add(cursor.relative(direction));
            }
        }

        return columns;
    }

    private MeltdownFluidNetworks collectMeltdownFluidNetworks(List<RBMKColumnBlockEntity> columns) {
        Set<HbmFluidNode> pipeNodes = new LinkedHashSet<>();
        Set<BlockEntity> receivers = new LinkedHashSet<>();
        Set<HbmFluidNet> visitedNetworks = new HashSet<>();
        for (RBMKColumnBlockEntity column : columns) {
            if (column == null) {
                continue;
            }
            for (FluidType type : column.getFluidNodeTypes()) {
                HbmFluidNet net = column.getFluidNet(type);
                if (net == null || !net.isValid() || !visitedNetworks.add(net)) {
                    continue;
                }
                pipeNodes.addAll(net.getLinks());
                for (HbmFluidReceiver receiver : net.getSubscribedReceivers()) {
                    if (receiver instanceof BlockEntity receiverBlockEntity) {
                        receivers.add(receiverBlockEntity);
                    }
                }
            }
        }
        return new MeltdownFluidNetworks(pipeNodes, receivers);
    }

    private RBMKMeltdownSequencePlanner.ColumnRef meltdownColumnRef() {
        return new RBMKMeltdownSequencePlanner.ColumnRef(
                worldPosition.immutable(),
                lifecycleColumnKind(kind()),
                hasCoriumFuelRod());
    }

    private void executeColumnMeltdown(ServerLevel level, int reduce) {
        RBMKColumnBlock.Kind columnKind = kind();
        boolean randomExtraReduce = level.getRandom().nextInt(3) == 0;
        removeNeutronNodesForColumn(level);
        removeFluidNode();

        if (columnKind.rod()) {
            String legacyRodId = fuelRod.getItem() instanceof RBMKFuelRodItem item ? item.getLegacyRodId() : "";
            RBMKFuelRodColumnPlanner.RodMeltdownPlan plan = RBMKFuelRodColumnPlanner.planRodMeltdown(
                    worldPosition,
                    legacyRodId,
                    meltdownColumnHeight(),
                    reduce,
                    randomExtraReduce,
                    columnKind.moderated(),
                    lidType() == RBMKColumnBlock.LidType.STANDARD);
            if (plan.clearFuelSlot()) {
                fuelRod = ItemStack.EMPTY;
                rodFluxState.clearRodTick();
            }
            spawnDebris(level, plan.debris());
            if (plan.hadFuelRod()) {
                applyCoriumLayers(level, plan.coriumLayers());
            } else if (plan.standardMelt() != null) {
                applyStandardMelt(level, plan.standardMelt());
            }
            setChanged();
            return;
        }

        RBMKColumnLifecyclePlanner.ColumnMeltPlan plan = RBMKColumnLifecyclePlanner.planColumnMelt(
                lifecycleColumnKind(columnKind),
                worldPosition,
                meltdownColumnHeight(),
                reduce,
                randomExtraReduce,
                lifecycleLidType(),
                columnKind.moderated());
        spawnLifecycleDebris(level, plan.debris());
        applyStandardMelt(level, plan.standardMelt());
        setChanged();
    }

    private void spawnDebris(ServerLevel level, List<RBMKFuelRodColumnPlanner.DebrisRange> ranges) {
        for (RBMKFuelRodColumnPlanner.DebrisRange range : ranges) {
            spawnDebrisRange(level, RBMKDebrisType.valueOf(range.type().name()), range.minCount(), range.maxCount());
        }
    }

    private void spawnLifecycleDebris(ServerLevel level, List<RBMKColumnLifecyclePlanner.DebrisRange> ranges) {
        for (RBMKColumnLifecyclePlanner.DebrisRange range : ranges) {
            spawnDebrisRange(level, RBMKDebrisType.valueOf(range.type().name()), range.minCount(), range.maxCount());
        }
    }

    private void spawnDebrisRange(ServerLevel level, RBMKDebrisType type, int minCount, int maxCount) {
        int min = Math.max(0, minCount);
        int max = Math.max(min, maxCount);
        int count = min == max ? min : min + level.getRandom().nextInt(max - min + 1);
        for (int i = 0; i < count; i++) {
            spawnDebris(level, type);
        }
    }

    private void spawnDebris(ServerLevel level, RBMKDebrisType type) {
        RBMKDebrisEntity debris = new RBMKDebrisEntity(level,
                worldPosition.getX() + 0.5D,
                worldPosition.getY() + 4.0D,
                worldPosition.getZ() + 0.5D,
                type);
        double motionX = level.getRandom().nextGaussian() * 0.25D;
        double motionY = 0.25D + level.getRandom().nextDouble() * 1.25D;
        double motionZ = level.getRandom().nextGaussian() * 0.25D;
        if (type == RBMKDebrisType.LID) {
            motionX *= 0.5D;
            motionY += 0.5D;
            motionZ *= 0.5D;
        }
        debris.setDeltaMovement(motionX, motionY, motionZ);
        level.addFreshEntity(debris);
    }

    private void applyCoriumLayers(ServerLevel level, List<RBMKFuelRodColumnPlanner.CoriumLayerMutation> layers) {
        LegacyCoriumFiniteBlock corium = (LegacyCoriumFiniteBlock) ModBlocks.CORIUM_BLOCK.get();
        for (RBMKFuelRodColumnPlanner.CoriumLayerMutation layer : layers) {
            level.setBlock(layer.pos(), corium.legacyState(layer.legacyMeta()), Block.UPDATE_ALL);
        }
    }

    private void applyStandardMelt(ServerLevel level, RBMKMeltPlanner.StandardMeltPlan plan) {
        for (RBMKMeltPlanner.LayerMutation layer : plan.layers()) {
            level.setBlock(layer.pos(), meltLayerState(layer.state()), Block.UPDATE_ALL);
        }
    }

    private static BlockState meltLayerState(RBMKMeltPlanner.MeltLayerState state) {
        return switch (state) {
            case AIR -> Blocks.AIR.defaultBlockState();
            case PRIBRIS -> ModBlocks.PRIBRIS.get().defaultBlockState();
            case PRIBRIS_BURNING -> ModBlocks.PRIBRIS_BURNING.get().defaultBlockState();
        };
    }

    private void executePostCoriumConversions(ServerLevel level,
            List<RBMKMeltdownSequencePlanner.PribrisConversionCandidate> candidates) {
        for (RBMKMeltdownSequencePlanner.PribrisConversionCandidate candidate : candidates) {
            if (candidate.randomDenominator() <= 0
                    || level.getRandom().nextInt(candidate.randomDenominator()) != 0) {
                continue;
            }
            BlockState state = level.getBlockState(candidate.pos());
            if (!state.is(ModBlocks.PRIBRIS.get()) && !state.is(ModBlocks.PRIBRIS_BURNING.get())) {
                continue;
            }
            BlockState target = candidate.target() == RBMKMeltdownSequencePlanner.PribrisConversionTarget.DIGAMMA
                    ? ModBlocks.PRIBRIS_DIGAMMA.get().defaultBlockState()
                    : ModBlocks.PRIBRIS_RADIATING.get().defaultBlockState();
            level.setBlock(candidate.pos(), target, Block.UPDATE_ALL);
        }
    }

    private void executeMeltdownOverpressure(ServerLevel level,
            RBMKMeltdownSequencePlanner.OverpressurePlan plan,
            MeltdownFluidNetworks networks) {
        if (plan == null || !plan.enabled() || networks == null) {
            return;
        }
        HbmFluidOverpressure.damagePipeNodes(level, networks.pipeNodes(), plan.pipeBlocksToBreak());
        HbmFluidOverpressure.damageReceivers(networks.receivers());
    }

    private void playMeltdownEffects(ServerLevel level, RBMKMeltdownSequencePlanner.MeltdownSequencePlan sequence) {
        RBMKMeltdownSequencePlanner.EffectPlan effect = sequence.mushroomEffect();
        BlockPos effectOrigin = effect.origin();
        CompoundTag data = new CompoundTag();
        data.putString("type", effect.particleType());
        data.putFloat("scale", effect.scale());
        ParticleUtil.spawnAuxThreaded(level,
                effectOrigin.getX() + 0.5D,
                effectOrigin.getY(),
                effectOrigin.getZ() + 0.5D,
                data,
                effect.range());

        RBMKMeltdownSequencePlanner.SoundPlan sound = sequence.explosionSound();
        BlockPos soundOrigin = sound.origin();
        LegacySoundPlayer.playSoundEffect(level,
                soundOrigin.getX() + 0.5D,
                soundOrigin.getY(),
                soundOrigin.getZ() + 0.5D,
                sound.sound(),
                50.0F,
                1.0F);
    }

    private void awardMeltdownAchievement(ServerLevel level,
            RBMKMeltdownSequencePlanner.MeltdownSequencePlan sequence) {
        int radius = Math.max(0, sequence.achievementRadius());
        AABB area = new AABB(
                worldPosition.getX() + 0.5D,
                worldPosition.getY() + 0.5D,
                worldPosition.getZ() + 0.5D,
                worldPosition.getX() + 0.5D,
                worldPosition.getY() + 0.5D,
                worldPosition.getZ() + 0.5D).inflate(radius);
        for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, area)) {
            AchievementHandler.award(player, AchievementHandler.RBMK_BOOM);
        }
    }

    private void spawnDigammaSpear(ServerLevel level,
            RBMKMeltdownSequencePlanner.MeltdownSequencePlan sequence) {
        if (!sequence.spawnDigammaSpear() || sequence.bounds() == RBMKMeltPlanner.MeltdownBounds.EMPTY) {
            return;
        }
        DigammaSpearEntity spear = new DigammaSpearEntity(level);
        spear.setPos(sequence.bounds().centerX() + 0.5D,
                worldPosition.getY() + 100.0D,
                sequence.bounds().centerZ() + 0.5D);
        level.addFreshEntity(spear);
    }

    private boolean hasCoriumFuelRod() {
        return kind().rod() && fuelRod.getItem() instanceof RBMKFuelRodItem;
    }

    private boolean hasDigammaFuelRod() {
        return fuelRod.getItem() instanceof RBMKFuelRodItem item
                && "rbmk_fuel_drx".equals(item.getLegacyRodId());
    }

    private RBMKColumnBlock.LidType lidType() {
        BlockState state = getBlockState();
        return state.getBlock() instanceof RBMKColumnBlock && state.hasProperty(RBMKColumnBlock.LID)
                ? state.getValue(RBMKColumnBlock.LID)
                : RBMKColumnBlock.LidType.NONE;
    }

    private RBMKColumnLifecyclePlanner.LidType lifecycleLidType() {
        return switch (lidType()) {
            case STANDARD -> RBMKColumnLifecyclePlanner.LidType.STANDARD;
            case GLASS -> RBMKColumnLifecyclePlanner.LidType.GLASS;
            case NONE -> RBMKColumnLifecyclePlanner.LidType.NONE;
        };
    }

    private static RBMKColumnLifecyclePlanner.ColumnKind lifecycleColumnKind(RBMKColumnBlock.Kind kind) {
        return switch (kind) {
            case BLANK -> RBMKColumnLifecyclePlanner.ColumnKind.BLANK;
            case MODERATOR -> RBMKColumnLifecyclePlanner.ColumnKind.MODERATOR;
            case REFLECTOR -> RBMKColumnLifecyclePlanner.ColumnKind.REFLECTOR;
            case ABSORBER -> RBMKColumnLifecyclePlanner.ColumnKind.ABSORBER;
            case ROD, ROD_MOD -> RBMKColumnLifecyclePlanner.ColumnKind.FUEL;
            case ROD_REASIM, ROD_REASIM_MOD -> RBMKColumnLifecyclePlanner.ColumnKind.FUEL_SIM;
            case BOILER -> RBMKColumnLifecyclePlanner.ColumnKind.BOILER;
            case HEATER -> RBMKColumnLifecyclePlanner.ColumnKind.HEATEX;
            case COOLER -> RBMKColumnLifecyclePlanner.ColumnKind.COOLER;
            case OUTGASSER -> RBMKColumnLifecyclePlanner.ColumnKind.OUTGASSER;
            case STORAGE -> RBMKColumnLifecyclePlanner.ColumnKind.STORAGE;
            case CONTROL, CONTROL_MOD, CONTROL_REASIM -> RBMKColumnLifecyclePlanner.ColumnKind.CONTROL;
            case CONTROL_AUTO, CONTROL_REASIM_AUTO -> RBMKColumnLifecyclePlanner.ColumnKind.CONTROL_AUTO;
        };
    }

    private int meltdownColumnHeight() {
        // The existing meltdown effect includes the cell above the top.
        // Keep its height, debris bounds and random draw order together.
        return RBMKStructureDimensions.neutronScanSegments(level);
    }

    private void tickStorage(Level level) {
        if (!kind().storage() || level.getGameTime() % 10L != 0L) {
            return;
        }
        boolean changed = false;
        for (int slot = 0; slot < storageItems.getSlots() - 1; slot++) {
            if (storageItems.getStackInSlot(slot).isEmpty()
                    && !storageItems.getStackInSlot(slot + 1).isEmpty()) {
                storageItems.setStackInSlot(slot, storageItems.getStackInSlot(slot + 1));
                storageItems.setStackInSlot(slot + 1, ItemStack.EMPTY);
                changed = true;
            }
        }
        if (changed) {
            setChanged();
        }
    }

    public RBMKColumnBlock.Kind kind() {
        return getBlockState().getBlock() instanceof RBMKColumnBlock column
                ? column.kind()
                : RBMKColumnBlock.Kind.BLANK;
    }

    private RBMKRuntimeSettings runtimeSettings() {
        return level == null ? RBMKRuntimeSettings.legacyDefaults() : NeutronHandler.rbmkRuntimeSettings(level);
    }

    @Override
    public void setRemoved() {
        if (level != null) {
            removeNeutronNodesForColumn(level);
            unsubscribePoweredControlRodReceiver();
        }
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        if (level != null) {
            removeNeutronNodesForColumn(level);
            unsubscribePoweredControlRodReceiver();
        }
        super.onChunkUnloaded();
    }

    private void removeNeutronNodesForColumn(Level level) {
        if (level.isClientSide) return;
        // Nodes are keyed by their owning core. Another core can be stacked
        // directly above this column, or have replaced it at the same position.
        var node = NeutronNodeWorld.getNode(level, worldPosition);
        if (node != null && node.getBlockEntity() == this) {
            NeutronNodeWorld.removeNode(level, worldPosition);
        }
    }

    @Override
    public AABB getRenderBoundingBox() {
        BlockState state = getBlockState();
        if (level != null && state.getBlock() instanceof RBMKColumnBlock column) {
            LegacyMultiblockLayout layout = column.getMultiblockLayout(state, level, worldPosition);
            if (layout != null) {
                if (cachedRenderBounds == null || renderBoundsLayout != layout
                        || !worldPosition.equals(renderBoundsPosition)) {
                    cachedRenderBounds = layout.renderBoundingBox(worldPosition, 0.25D);
                    renderBoundsLayout = layout;
                    renderBoundsPosition = worldPosition.immutable();
                }
                return cachedRenderBounds;
            }
        }
        int heightAbove = RBMKStructureDimensions.columnHeightAboveCore(level);
        if (cachedRenderBounds == null || renderBoundsLayout != null || renderBoundsFallbackHeight != heightAbove
                || !worldPosition.equals(renderBoundsPosition)) {
            cachedRenderBounds = new AABB(worldPosition, worldPosition.offset(1, heightAbove + 1, 1)).inflate(0.25D);
            renderBoundsLayout = null;
            renderBoundsFallbackHeight = heightAbove;
            renderBoundsPosition = worldPosition.immutable();
        }
        return cachedRenderBounds;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        RBMKColumnBlock.Kind kind = kind();
        tag.putDouble(TAG_HEAT, heat);
        tag.putInt(TAG_REASIM_WATER, reasimWater);
        tag.putInt(TAG_REASIM_STEAM, reasimSteam);
        if (kind.rod()) {
            rodFluxState.save(tag);
            if (!fuelRod.isEmpty()) {
                tag.put(TAG_FUEL_ROD, fuelRod.save(new CompoundTag()));
            }
        }
        if (kind.storage()) {
            tag.put(TAG_STORAGE_ITEMS, HbmItemStackUtil.saveSlottedItems(storageItems, TAG_STORAGE_SLOT));
        }
        if (kind == RBMKColumnBlock.Kind.BOILER) {
            boilerFeedTank.writeToNbt(tag, TAG_BOILER_FEED);
            boilerSteamTank.writeToNbt(tag, TAG_BOILER_STEAM);
        }
        if (kind == RBMKColumnBlock.Kind.HEATER) {
            tag.put(TAG_HEATER_ITEMS, HbmItemStackUtil.saveSlottedItems(heaterItems, TAG_STORAGE_SLOT));
            heaterFeedTank.writeToNbt(tag, TAG_HEATER_FEED);
            heaterOutputTank.writeToNbt(tag, TAG_HEATER_OUTPUT);
        }
        if (kind == RBMKColumnBlock.Kind.COOLER) {
            coolerColdTank.writeToNbt(tag, TAG_COOLER_COLD);
            coolerWarmTank.writeToNbt(tag, TAG_COOLER_WARM);
        }
        if (kind == RBMKColumnBlock.Kind.OUTGASSER) {
            tag.put(TAG_OUTGASSER_ITEMS, HbmItemStackUtil.saveSlottedItems(outgasserItems, TAG_STORAGE_SLOT));
            outgasserState.save(tag);
            outgasserGasTank.writeToNbt(tag, TAG_OUTGASSER_GAS);
        }
        if (kind.control()) {
            controlState.save(tag);
            tag.putDouble(TAG_STARTING_LEVEL, startingLevel);
            // NBT serialization can run while this chunk is leaving the chunk map.
            // The public runtime method validates the formed layout and may therefore
            // load the same chunk again. Read only control state and the gamerule.
            tag.putDouble("mult", calculateControlMultiplier(kind));
            if (color != null) {
                tag.putInt(TAG_COLOR, color.ordinal());
            }
            if (kind.automatic()) {
                tag.putDouble(TAG_LEVEL_LOWER, levelLower);
                tag.putDouble(TAG_LEVEL_UPPER, levelUpper);
                tag.putDouble(TAG_HEAT_LOWER, heatLower);
                tag.putDouble(TAG_HEAT_UPPER, heatUpper);
                tag.putInt(TAG_FUNCTION, function.ordinal());
            }
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        heat = tag.contains(TAG_HEAT) ? tag.getDouble(TAG_HEAT) : 20.0D;
        reasimWater = tag.getInt(TAG_REASIM_WATER);
        reasimSteam = tag.getInt(TAG_REASIM_STEAM);
        // TileEntityRBMKBase persists thermal resources, but its crane countdown
        // is a runtime packet field and starts fresh when the world is loaded.
        craneIndicator = 0;
        rodFluxState.load(tag);
        fuelRod = tag.contains(TAG_FUEL_ROD) ? ItemStack.of(tag.getCompound(TAG_FUEL_ROD)) : ItemStack.EMPTY;
        loadStorageItems(tag);
        loadOutgasserItems(tag);
        loadHeaterItems(tag);
        outgasserState.load(tag);
        // super.load already restored the indexed tanks. Only overlay keys owned
        // by this kind: older heater saves and boilers both use "feed"/"steam".
        switch (kind()) {
            case BOILER -> {
                if (tag.contains(TAG_BOILER_FEED)) boilerFeedTank.readFromNbt(tag, TAG_BOILER_FEED);
                if (tag.contains(TAG_BOILER_STEAM)) boilerSteamTank.readFromNbt(tag, TAG_BOILER_STEAM);
            }
            case HEATER -> {
                // TankBundle indices 2 and 3 may explicitly contain NONE. Only
                // an absent record should receive the new machine's defaults.
                CompoundTag indexed = tag.getCompound("hbm_fluids");
                if (tag.contains(TAG_HEATER_FEED)) heaterFeedTank.readFromNbt(tag, TAG_HEATER_FEED);
                else if (tag.contains("feed")) heaterFeedTank.readFromNbt(tag, "feed");
                else if (!indexed.contains("tank_2")) heaterFeedTank.setTankType(HbmFluids.COOLANT);
                if (tag.contains(TAG_HEATER_OUTPUT)) heaterOutputTank.readFromNbt(tag, TAG_HEATER_OUTPUT);
                else if (tag.contains("steam")) heaterOutputTank.readFromNbt(tag, "steam");
                else if (!indexed.contains("tank_3")) heaterOutputTank.setTankType(HbmFluids.COOLANT_HOT);
            }
            case COOLER -> {
                if (tag.contains(TAG_COOLER_COLD)) coolerColdTank.readFromNbt(tag, TAG_COOLER_COLD);
                if (tag.contains(TAG_COOLER_WARM)) coolerWarmTank.readFromNbt(tag, TAG_COOLER_WARM);
            }
            case OUTGASSER -> {
                if (tag.contains(TAG_OUTGASSER_GAS)) outgasserGasTank.readFromNbt(tag, TAG_OUTGASSER_GAS);
            }
        }
        returnFixedTankTypes();
        controlState.load(tag);
        startingLevel = tag.contains(TAG_STARTING_LEVEL) ? tag.getDouble(TAG_STARTING_LEVEL) : 0.0D;
        if (tag.contains(TAG_COLOR)) {
            int index = tag.getInt(TAG_COLOR);
            color = index >= 0 && index < RBMKControlRodPlanner.RBMKColor.values().length
                    ? RBMKControlRodPlanner.RBMKColor.values()[index]
                    : null;
        } else {
            color = null;
        }
        levelLower = tag.getDouble(TAG_LEVEL_LOWER);
        levelUpper = tag.getDouble(TAG_LEVEL_UPPER);
        heatLower = tag.getDouble(TAG_HEAT_LOWER);
        heatUpper = tag.getDouble(TAG_HEAT_UPPER);
        if (tag.contains(TAG_FUNCTION)) {
            int index = tag.getInt(TAG_FUNCTION);
            function = index >= 0 && index < RBMKControlRodPlanner.RBMKFunction.values().length
                    ? RBMKControlRodPlanner.RBMKFunction.values()[index]
                    : RBMKControlRodPlanner.RBMKFunction.LINEAR;
        } else {
            function = RBMKControlRodPlanner.RBMKFunction.LINEAR;
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        return getClientSyncTag();
    }

    @Override
    public CompoundTag getClientSyncTag() {
        CompoundTag tag = super.getClientSyncTag();
        CompoundTag state = new CompoundTag();
        state.putDouble(TAG_HEAT, heat);
        state.putInt(TAG_REASIM_WATER, reasimWater);
        state.putInt(TAG_REASIM_STEAM, reasimSteam);
        state.putInt(TAG_CRANE_INDICATOR, craneIndicator);

        RBMKColumnBlock.Kind kind = kind();
        if (kind.rod()) {
            state.putDouble(RBMKRodFluxState.TAG_FLUX_QUANTITY, rodFluxState.lastFluxQuantity());
            state.putDouble(RBMKRodFluxState.TAG_FLUX_MOD, rodFluxState.lastFluxRatio());
            state.putBoolean(RBMKRodFluxState.TAG_HAS_ROD, rodFluxState.hasRod());
            state.putInt("rodColor", rodFluxState.rodColor());
            if (!fuelRod.isEmpty()) {
                state.put(TAG_FUEL_ROD, fuelRod.save(new CompoundTag()));
            }
        }
        if (kind.control()) {
            state.putDouble(TAG_LEVEL, controlState.level());
            state.putDouble("targetLevel", controlState.targetLevel());
            state.putLong("power", controlState.power());
            state.putBoolean("hasPower", controlState.hasPower());
            if (kind.automatic()) {
                state.putDouble(TAG_LEVEL_LOWER, levelLower);
                state.putDouble(TAG_LEVEL_UPPER, levelUpper);
                state.putDouble(TAG_HEAT_LOWER, heatLower);
                state.putDouble(TAG_HEAT_UPPER, heatUpper);
                state.putInt(TAG_FUNCTION, function.ordinal());
            } else {
                state.putDouble(TAG_STARTING_LEVEL, startingLevel);
                state.putInt(TAG_COLOR, color == null ? -1 : color.ordinal());
            }
        }
        if (kind == RBMKColumnBlock.Kind.OUTGASSER) {
            state.putDouble(TAG_OUTGASSER_PROGRESS, outgasserState.progress());
        }
        tag.put(TAG_CLIENT_SYNC, state);
        return tag;
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        super.handleClientSyncTag(tag);
        if (!tag.contains(TAG_CLIENT_SYNC)) {
            return;
        }
        CompoundTag state = tag.getCompound(TAG_CLIENT_SYNC);
        heat = state.getDouble(TAG_HEAT);
        reasimWater = state.getInt(TAG_REASIM_WATER);
        reasimSteam = state.getInt(TAG_REASIM_STEAM);
        craneIndicator = state.getInt(TAG_CRANE_INDICATOR);

        RBMKColumnBlock.Kind kind = kind();
        if (kind.rod()) {
            rodFluxState.setLegacyClientFlux(
                    state.getDouble(RBMKRodFluxState.TAG_FLUX_QUANTITY),
                    state.getDouble(RBMKRodFluxState.TAG_FLUX_MOD));
            rodFluxState.setHasRod(state.getBoolean(RBMKRodFluxState.TAG_HAS_ROD));
            rodFluxState.setRodColor(state.getInt("rodColor"));
            fuelRod = state.contains(TAG_FUEL_ROD)
                    ? ItemStack.of(state.getCompound(TAG_FUEL_ROD)) : ItemStack.EMPTY;
        }
        if (kind.control()) {
            controlState.setLevel(state.getDouble(TAG_LEVEL));
            controlState.setTargetLevel(state.getDouble("targetLevel"));
            controlState.setPower(state.getLong("power"));
            controlState.setHasPower(state.getBoolean("hasPower"));
            if (kind.automatic()) {
                levelLower = state.getDouble(TAG_LEVEL_LOWER);
                levelUpper = state.getDouble(TAG_LEVEL_UPPER);
                heatLower = state.getDouble(TAG_HEAT_LOWER);
                heatUpper = state.getDouble(TAG_HEAT_UPPER);
                function = safeAutoFunction(state.getInt(TAG_FUNCTION));
            } else {
                startingLevel = state.getDouble(TAG_STARTING_LEVEL);
                color = safeControlColor(state.getInt(TAG_COLOR));
            }
        }
        if (kind == RBMKColumnBlock.Kind.OUTGASSER) {
            outgasserState.setProgress(state.getDouble(TAG_OUTGASSER_PROGRESS));
        }
    }

    private double calculateControlMultiplier(RBMKColumnBlock.Kind kind) {
        if (!kind.control()) {
            return 0.0D;
        }
        if (kind.automatic()) return controlState.level();
        double surge = level instanceof ServerLevel serverLevel ? RBMKDialRuntime.surgeModifier(serverLevel)
                : level != null && level.isClientSide ? RBMKDialRuntime.clientSurgeModifier() : 1.0D;
        return RBMKControlRodPlanner.manualMultiplier(controlState, startingLevel, surge);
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

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void serializeLegacyBufPacket(FriendlyByteBuf data) {
        writeLegacyRbmkBasePacket(data);
        RBMKColumnBlock.Kind kind = kind();
        if (kind.rod()) {
            data.writeDouble(rodFluxState.lastFluxQuantity());
            data.writeDouble(rodFluxState.lastFluxRatio());
            data.writeBoolean(rodFluxState.hasRod());
            data.writeInt(rodFluxState.rodColor());
            // Legacy sent fuel diagnostics as text. Our numeric UI shares the
            // inventory stack, whose presence is independent of active fuel.
            data.writeItem(fuelRod);
        }
        if (kind.control()) {
            data.writeDouble(controlState.level());
            data.writeDouble(controlState.targetLevel());
            data.writeLong(controlState.power());
            data.writeBoolean(controlState.hasPower());
            if (!kind.automatic()) {
                data.writeDouble(startingLevel);
                data.writeInt(color == null ? -1 : color.ordinal());
            } else {
                data.writeDouble(levelLower);
                data.writeDouble(levelUpper);
                data.writeDouble(heatLower);
                data.writeDouble(heatUpper);
                data.writeInt(function.ordinal());
            }
        }
        switch (kind) {
            case BOILER -> {
                writeTank(data, boilerSteamTank);
                writeTank(data, boilerFeedTank);
            }
            case HEATER -> {
                writeTank(data, heaterFeedTank);
                writeTank(data, heaterOutputTank);
            }
            case COOLER -> {
                writeTank(data, coolerColdTank);
                writeTank(data, coolerWarmTank);
            }
            case OUTGASSER -> {
                writeTank(data, outgasserGasTank);
                data.writeDouble(outgasserState.progress());
            }
            default -> {
            }
        }
    }

    @Override
    public void deserializeLegacyBufPacket(FriendlyByteBuf data) {
        readLegacyRbmkBasePacket(data);
        RBMKColumnBlock.Kind kind = kind();
        if (kind.rod()) {
            rodFluxState.setLegacyClientFlux(data.readDouble(), data.readDouble());
            rodFluxState.setHasRod(data.readBoolean());
            rodFluxState.setRodColor(data.readInt());
            fuelRod = data.readItem();
        }
        if (kind.control()) {
            controlState.setLevel(data.readDouble());
            controlState.setTargetLevel(data.readDouble());
            controlState.setPower(data.readLong());
            controlState.setHasPower(data.readBoolean());
            if (!kind.automatic()) {
                startingLevel = data.readDouble();
                int colorIndex = data.readInt();
                RBMKControlRodPlanner.RBMKColor[] colors = RBMKControlRodPlanner.RBMKColor.values();
                color = colorIndex >= 0 && colorIndex < colors.length ? colors[colorIndex] : null;
            } else {
                levelLower = data.readDouble();
                levelUpper = data.readDouble();
                heatLower = data.readDouble();
                heatUpper = data.readDouble();
                int functionIndex = data.readInt();
                RBMKControlRodPlanner.RBMKFunction[] functions = RBMKControlRodPlanner.RBMKFunction.values();
                function = functionIndex >= 0 && functionIndex < functions.length
                        ? functions[functionIndex] : RBMKControlRodPlanner.RBMKFunction.LINEAR;
            }
        }
        switch (kind) {
            case BOILER -> {
                readTank(data, boilerSteamTank);
                readTank(data, boilerFeedTank);
            }
            case HEATER -> {
                readTank(data, heaterFeedTank);
                readTank(data, heaterOutputTank);
            }
            case COOLER -> {
                readTank(data, coolerColdTank);
                readTank(data, coolerWarmTank);
            }
            case OUTGASSER -> {
                readTank(data, outgasserGasTank);
                outgasserState.setProgress(data.readDouble());
            }
            default -> {
            }
        }
        returnFixedTankTypes();
    }

    private void loadStorageItems(CompoundTag tag) {
        if (kind().storage()) {
            // The lowercase list, even when empty, takes precedence over Forge Items/Slot.
            HbmItemStackUtil.loadLegacyOrForgeItems(tag, storageItems);
        }
    }

    private void loadOutgasserItems(CompoundTag tag) {
        if (kind() != RBMKColumnBlock.Kind.OUTGASSER) {
            return;
        }
        if (tag.contains(TAG_OUTGASSER_ITEMS)) {
            HbmItemStackUtil.loadSlottedItems(tag, TAG_OUTGASSER_ITEMS, TAG_STORAGE_SLOT, outgasserItems);
        } else {
            HbmItemStackUtil.loadLegacyOrForgeItems(tag, outgasserItems);
        }
    }

    private void loadHeaterItems(CompoundTag tag) {
        for (int slot = 0; slot < heaterItems.getSlots(); slot++) {
            heaterItems.setStackInSlot(slot, ItemStack.EMPTY);
        }
        if (tag.contains(TAG_HEATER_ITEMS)) {
            HbmItemStackUtil.loadSlottedItems(tag, TAG_HEATER_ITEMS, TAG_STORAGE_SLOT, heaterItems);
            return;
        }
        if (kind() == RBMKColumnBlock.Kind.HEATER && tag.contains(HbmItemStackUtil.LEGACY_ITEMS_TAG)) {
            NonNullList<ItemStack> legacyItems = HbmItemStackUtil.loadLegacyOrForgeItems(tag, heaterItems.getSlots());
            for (int slot = 0; slot < Math.min(heaterItems.getSlots(), legacyItems.size()); slot++) {
                heaterItems.setStackInSlot(slot, legacyItems.get(slot));
            }
        }
    }

    private void writeLegacyRbmkBasePacket(FriendlyByteBuf data) {
        data.writeDouble(heat);
        data.writeInt(reasimWater);
        data.writeInt(reasimSteam);
        data.writeByte((byte) craneIndicator);
    }

    private void readLegacyRbmkBasePacket(FriendlyByteBuf data) {
        heat = data.readDouble();
        reasimWater = data.readInt();
        reasimSteam = data.readInt();
        craneIndicator = data.readByte();
    }

    private static void writeTank(FriendlyByteBuf data, HbmFluidTank tank) {
        com.hbm.ntm.fluid.LegacyFluidTankPacket.write(data, tank);
    }

    private static void readTank(FriendlyByteBuf data, HbmFluidTank tank) {
        com.hbm.ntm.fluid.LegacyFluidTankPacket.read(data, tank);
    }

    @Override
    public List<HbmFluidTank> getAllTanks() {
        return columnTanks;
    }

    private List<HbmFluidTank> selectColumnTanks() {
        // The shared BE keeps the existing seven indexed save slots, but a
        // Fluid MK2 user only owns the buffers defined by its source column.
        return switch (kind()) {
            case BOILER -> List.of(boilerFeedTank, boilerSteamTank);
            case HEATER -> List.of(heaterFeedTank, heaterOutputTank);
            case COOLER -> List.of(coolerColdTank, coolerWarmTank);
            case OUTGASSER -> List.of(outgasserGasTank);
            default -> List.of();
        };
    }

    @Override
    public List<HbmFluidTank> getReceivingTanks() {
        if (!hasFluidColumnPorts()) {
            return List.of();
        }
        if (!hasOperationalLayout()) {
            return List.of();
        }
        return switch (kind()) {
            case BOILER -> List.of(boilerFeedTank);
            case HEATER -> List.of(heaterFeedTank);
            case COOLER -> List.of(coolerColdTank);
            default -> List.of();
        };
    }

    @Override
    public List<HbmFluidTank> getSendingTanks() {
        if (!hasFluidColumnPorts()) {
            return List.of();
        }
        if (!hasOperationalLayout()) {
            return List.of();
        }
        return switch (kind()) {
            case BOILER -> List.of(boilerSteamTank);
            case HEATER -> List.of(heaterOutputTank);
            case COOLER -> List.of(coolerWarmTank);
            case OUTGASSER -> List.of(outgasserGasTank);
            default -> List.of();
        };
    }

    @Override
    public boolean supportsFluidSettingsCopy() {
        return false;
    }

    @Override
    public boolean canConnectFluid(FluidType type, Direction side) {
        return hasFluidColumnPorts() && hasCompleteLayout() && super.canConnectFluid(type, side);
    }

    @Override
    public long transferFluid(FluidType type, int pressure, long amount) {
        if (!hasCompleteLayout()) {
            return amount;
        }
        long leftover = HbmStandardFluidReceiver.super.transferFluid(type, pressure, amount);
        if (leftover != amount) {
            onFluidContentsChanged();
        }
        return leftover;
    }

    @Override
    public void useUpFluid(FluidType type, int pressure, long amount) {
        if (!hasCompleteLayout()) {
            return;
        }
        HbmStandardFluidSender.super.useUpFluid(type, pressure, amount);
        if (amount > 0L) {
            onFluidContentsChanged();
        }
    }

    @Override
    protected boolean shouldSubscribeAsFluidReceiver(FluidType type) {
        return getReceivingTanks().stream().anyMatch(tank -> tank.getTankType() == type);
    }

    @Override
    protected boolean shouldSubscribeAsFluidProvider(FluidType type) {
        return getSendingTanks().stream().anyMatch(tank -> tank.getTankType() == type && tank.getFill() > 0);
    }

    @Override
    protected Iterable<FluidPort> getNetworkFluidPorts(FluidType type) {
        if (getReceivingTanks().stream().anyMatch(tank -> tank.getTankType() == type)) {
            return inputFluidPorts();
        }
        if (getSendingTanks().stream().anyMatch(tank -> tank.getTankType() == type)) {
            return outputFluidPorts();
        }
        return List.of();
    }

    @Override
    protected Iterable<FluidPort> getFluidPorts() {
        return outputFluidPorts();
    }

    @Override
    protected boolean shouldCreateFluidNode() {
        return false;
    }

    @Override
    protected boolean shouldRefreshFluidNetworkSubscriptionsEveryTick() {
        // Boiler/heater/cooler retried their bottom input on every legacy
        // updateEntity, including immediately after a duct/net replacement.
        return hasFluidColumnPorts();
    }

    private boolean hasFluidColumnPorts() {
        return switch (kind()) {
            case BOILER, HEATER, COOLER, OUTGASSER -> true;
            default -> false;
        };
    }

    @Override
    protected List<HbmFluidTank> getInputTanks(@Nullable Direction side) {
        return getReceivingTanks();
    }

    @Override
    protected List<HbmFluidTank> getOutputTanks(@Nullable Direction side) {
        return getSendingTanks();
    }

    @Override
    protected HbmFluidSideMode getFluidSideMode(@Nullable Direction side) {
        if (getReceivingTanks().isEmpty() && getSendingTanks().isEmpty()) {
            return HbmFluidSideMode.NONE;
        }
        if (getReceivingTanks().isEmpty()) {
            return HbmFluidSideMode.OUTPUT;
        }
        if (getSendingTanks().isEmpty()) {
            return HbmFluidSideMode.INPUT;
        }
        return HbmFluidSideMode.BOTH;
    }

    private List<FluidPort> inputFluidPorts() {
        return switch (kind()) {
            case BOILER, HEATER, COOLER -> List.of(FluidPort.of(0, -1, 0, Direction.DOWN));
            default -> List.of();
        };
    }

    private List<FluidPort> outputFluidPorts() {
        int topPortOffset = RBMKStructureDimensions.neutronScanSegments(level);
        BlockPos loaderBelow = worldPosition.below();
        BlockPos loaderTwoBelow = worldPosition.below(2);
        if (level != null && level.getBlockState(loaderBelow).is(ModBlocks.RBMK_LOADER.get())) {
            return loaderOutputPorts(-1, topPortOffset);
        }
        if (level != null && level.getBlockState(loaderTwoBelow).is(ModBlocks.RBMK_LOADER.get())) {
            return loaderOutputPorts(-2, topPortOffset);
        }
        if (kind() == RBMKColumnBlock.Kind.OUTGASSER) {
            return List.of(
                    FluidPort.of(0, topPortOffset, 0, Direction.UP),
                    FluidPort.of(0, -1, 0, Direction.DOWN));
        }
        if (!getSendingTanks().isEmpty()) {
            return List.of(FluidPort.of(0, topPortOffset, 0, Direction.UP));
        }
        return List.of();
    }

    private static List<FluidPort> loaderOutputPorts(int loaderYOffset, int topPortOffset) {
        return List.of(
                FluidPort.of(0, topPortOffset, 0, Direction.UP),
                FluidPort.of(1, loaderYOffset, 0, Direction.EAST),
                FluidPort.of(-1, loaderYOffset, 0, Direction.WEST),
                FluidPort.of(0, loaderYOffset, 1, Direction.SOUTH),
                FluidPort.of(0, loaderYOffset, -1, Direction.NORTH),
                FluidPort.of(0, loaderYOffset - 1, 0, Direction.DOWN));
    }

    @Nullable
    private static RBMKColumnBlockEntity resolveThermalColumn(Level level, BlockPos pos) {
        // moveHeat and the cooler scan sampled only core tiles at the same Y.
        // Filter first so resolving the layout cannot repair a different layer.
        return resolveOperationalColumn(level, MultiblockHelper.findCoreAt(level, pos));
    }

    private List<NeighborThermalState> cachedHorizontalNeighborThermalStates(Level level, BlockPos pos) {
        ensureThermalNeighborCacheSize();
        List<NeighborThermalState> neighbors = new ArrayList<>();
        List<Direction> directions = RBMKBaseRuntimePlanner.neighborDirections();
        for (int i = 0; i < directions.size(); i++) {
            BlockPos cachedPos = thermalNeighborCache.get(i);
            RBMKColumnBlockEntity column = cachedPos == null ? null : resolveCachedThermalNeighbor(level, cachedPos);
            if (column == null) {
                column = resolveThermalColumn(level, pos.relative(directions.get(i)));
                thermalNeighborCache.set(i, column == null ? null : column.getBlockPos());
            }
            if (column != null && !column.getBlockPos().equals(pos)) {
                neighbors.add(new NeighborThermalState(column, column.thermalState()));
            }
        }
        return neighbors;
    }

    @Nullable
    private static RBMKColumnBlockEntity resolveCachedThermalNeighbor(Level level, BlockPos cachedPos) {
        if (!HbmRegistryUtil.isBlockLoaded(level, cachedPos)) {
            return null;
        }
        if (!(level.getBlockEntity(cachedPos) instanceof RBMKColumnBlockEntity column) || column.isRemoved()) {
            return null;
        }
        return column.hasOperationalLayout() ? column : null;
    }

    private void ensureThermalNeighborCacheSize() {
        int targetSize = RBMKBaseRuntimePlanner.neighborDirections().size();
        while (thermalNeighborCache.size() < targetSize) {
            thermalNeighborCache.add(null);
        }
        while (thermalNeighborCache.size() > targetSize) {
            thermalNeighborCache.remove(thermalNeighborCache.size() - 1);
        }
    }

    private List<RBMKColumnBlockEntity> nearbyCoolerColumns(Level level, BlockPos pos) {
        List<RBMKColumnBlockEntity> columns = new ArrayList<>();
        for (BlockPos scanPos : RBMKCoolerRuntime.scanPositions(pos)) {
            RBMKColumnBlockEntity column = resolveThermalColumn(level, scanPos);
            if (column != null && !columns.contains(column)) {
                columns.add(column);
            }
        }
        return columns;
    }

    private void refreshCoolerNeighborCache(Level level, BlockPos pos) {
        coolerNeighborCache.clear();
        for (RBMKColumnBlockEntity column : nearbyCoolerColumns(level, pos)) {
            coolerNeighborCache.add(column.getBlockPos());
        }
    }

    private List<RBMKColumnBlockEntity> resolveCachedCoolerColumns(Level level) {
        List<RBMKColumnBlockEntity> columns = new ArrayList<>(coolerNeighborCache.size());
        for (BlockPos cachedPos : coolerNeighborCache) {
            columns.add(resolveThermalColumn(level, cachedPos));
        }
        return columns;
    }

    private static RBMKBoilerRuntime.SteamGrade steamGradeFor(FluidType type) {
        if (type == HbmFluids.HOTSTEAM) {
            return RBMKBoilerRuntime.SteamGrade.HOTSTEAM;
        }
        if (type == HbmFluids.SUPERHOTSTEAM) {
            return RBMKBoilerRuntime.SteamGrade.SUPERHOTSTEAM;
        }
        if (type == HbmFluids.ULTRAHOTSTEAM) {
            return RBMKBoilerRuntime.SteamGrade.ULTRAHOTSTEAM;
        }
        return RBMKBoilerRuntime.SteamGrade.STEAM;
    }

    private static FluidType fluidForSteamGrade(RBMKBoilerRuntime.SteamGrade grade) {
        return switch (grade == null ? RBMKBoilerRuntime.SteamGrade.STEAM : grade) {
            case STEAM -> HbmFluids.STEAM;
            case HOTSTEAM -> HbmFluids.HOTSTEAM;
            case SUPERHOTSTEAM -> HbmFluids.SUPERHOTSTEAM;
            case ULTRAHOTSTEAM -> HbmFluids.ULTRAHOTSTEAM;
        };
    }

    private final class LayoutGuardedItemHandler implements IItemHandlerModifiable {
        private final IItemHandlerModifiable delegate;

        private LayoutGuardedItemHandler(IItemHandlerModifiable delegate) {
            this.delegate = delegate;
        }

        @Override
        public int getSlots() {
            return delegate.getSlots();
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            return hasOperationalLayout() ? delegate.getStackInSlot(slot) : ItemStack.EMPTY;
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return hasOperationalLayout() ? delegate.insertItem(slot, stack, simulate) : stack;
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            return hasOperationalLayout() ? delegate.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return hasOperationalLayout() ? delegate.getSlotLimit(slot) : 0;
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return hasOperationalLayout() && delegate.isItemValid(slot, stack);
        }

        @Override
        public void setStackInSlot(int slot, @NotNull ItemStack stack) {
            if (hasOperationalLayout()) {
                delegate.setStackInSlot(slot, stack);
            }
        }
    }

    private final class LayoutGuardedMenuItemHandler implements IItemHandlerModifiable {
        private final IItemHandlerModifiable delegate;

        private LayoutGuardedMenuItemHandler(IItemHandlerModifiable delegate) {
            this.delegate = delegate;
        }

        @Override
        public int getSlots() {
            return delegate.getSlots();
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            return hasOperationalLayout() ? delegate.getStackInSlot(slot) : ItemStack.EMPTY;
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            if (!hasOperationalLayout() || stack.isEmpty() || slot < 0 || slot >= delegate.getSlots()) {
                return stack;
            }
            if (!delegate.isItemValid(slot, stack)) {
                return stack;
            }
            ItemStack existing = delegate.getStackInSlot(slot);
            int limit = Math.min(delegate.getSlotLimit(slot), stack.getMaxStackSize());
            if (existing.isEmpty()) {
                int inserted = Math.min(stack.getCount(), limit);
                if (!simulate) {
                    ItemStack copy = stack.copy();
                    copy.setCount(inserted);
                    delegate.setStackInSlot(slot, copy);
                }
                ItemStack remainder = stack.copy();
                remainder.shrink(inserted);
                return remainder;
            }
            if (!ItemStack.isSameItemSameTags(existing, stack) || existing.getCount() >= limit) {
                return stack;
            }
            int inserted = Math.min(stack.getCount(), limit - existing.getCount());
            if (!simulate) {
                ItemStack copy = existing.copy();
                copy.grow(inserted);
                delegate.setStackInSlot(slot, copy);
            }
            ItemStack remainder = stack.copy();
            remainder.shrink(inserted);
            return remainder;
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            return hasOperationalLayout() ? delegate.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return hasOperationalLayout() ? delegate.getSlotLimit(slot) : 0;
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return hasOperationalLayout() && slot >= 0 && slot < delegate.getSlots()
                    && delegate.isItemValid(slot, stack);
        }

        @Override
        public void setStackInSlot(int slot, @NotNull ItemStack stack) {
            if (hasOperationalLayout() && slot >= 0 && slot < delegate.getSlots()) {
                delegate.setStackInSlot(slot, stack);
            }
        }
    }

    private final class RodMenuItemHandler implements IItemHandlerModifiable {
        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            return hasOperationalLayout() && slot == 0 ? fuelRod : ItemStack.EMPTY;
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            if (!isItemValid(slot, stack) || stack.isEmpty()) {
                return stack;
            }
            int limit = Math.min(getSlotLimit(slot), stack.getMaxStackSize());
            if (!fuelRod.isEmpty()) {
                if (!ItemStack.isSameItemSameTags(fuelRod, stack) || fuelRod.getCount() >= limit) {
                    return stack;
                }
                int inserted = Math.min(stack.getCount(), limit - fuelRod.getCount());
                if (!simulate) {
                    fuelRod.grow(inserted);
                    setChanged();
                }
                ItemStack remainder = stack.copy();
                remainder.shrink(inserted);
                return remainder;
            }
            int inserted = Math.min(stack.getCount(), limit);
            if (!simulate) {
                fuelRod = stack.copy();
                fuelRod.setCount(inserted);
                if (fuelRod.getItem() instanceof RBMKFuelRodItem) {
                    rodFluxState.setHasRod(true);
                } else {
                    rodFluxState.clearRodTick();
                }
                setChanged();
            }
            ItemStack remainder = stack.copy();
            remainder.shrink(inserted);
            return remainder;
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (!hasOperationalLayout() || slot != 0 || amount <= 0 || fuelRod.isEmpty()) {
                return ItemStack.EMPTY;
            }
            int extracted = Math.min(amount, fuelRod.getCount());
            ItemStack result = fuelRod.copy();
            result.setCount(extracted);
            if (!simulate) {
                fuelRod.shrink(extracted);
                if (fuelRod.isEmpty()) {
                    fuelRod = ItemStack.EMPTY;
                    rodFluxState.clearRodTick();
                }
                setChanged();
            }
            return result;
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot == 0 ? 64 : 0;
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return hasOperationalLayout() && slot == 0;
        }

        @Override
        public void setStackInSlot(int slot, @NotNull ItemStack stack) {
            if (!hasOperationalLayout() || slot != 0) {
                return;
            }
            fuelRod = stack.copy();
            if (!fuelRod.isEmpty()) {
                fuelRod.setCount(Math.min(64, fuelRod.getCount()));
            }
            if (fuelRod.isEmpty()) {
                rodFluxState.clearRodTick();
            } else if (fuelRod.getItem() instanceof RBMKFuelRodItem) {
                rodFluxState.setHasRod(true);
            } else {
                rodFluxState.clearRodTick();
            }
            setChanged();
        }
    }

    private final class StorageAutomationItemHandler implements IItemHandlerModifiable {
        @Override
        public int getSlots() {
            return storageItems.getSlots();
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            return hasOperationalLayout() ? storageItems.getStackInSlot(slot) : ItemStack.EMPTY;
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return hasOperationalLayout() ? storageItems.insertItem(slot, stack, simulate) : stack;
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            return hasOperationalLayout() ? storageItems.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return hasOperationalLayout() ? storageItems.getSlotLimit(slot) : 0;
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return hasOperationalLayout() && storageItems.isItemValid(slot, stack);
        }

        @Override
        public void setStackInSlot(int slot, @NotNull ItemStack stack) {
            if (hasOperationalLayout()) {
                storageItems.setStackInSlot(slot, stack);
            }
        }
    }

    private final class OutgasserAutomationItemHandler implements IItemHandlerModifiable {
        @Override
        public int getSlots() {
            return outgasserItems.getSlots();
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            return hasOperationalLayout() ? outgasserItems.getStackInSlot(slot) : ItemStack.EMPTY;
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            if (!hasOperationalLayout() || slot != 0) {
                return stack;
            }
            return outgasserItems.insertItem(slot, stack, simulate);
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (!hasOperationalLayout() || slot != 1) {
                return ItemStack.EMPTY;
            }
            return outgasserItems.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return hasOperationalLayout() ? outgasserItems.getSlotLimit(slot) : 0;
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return hasOperationalLayout() && slot == 0 && outgasserItems.isItemValid(slot, stack);
        }

        @Override
        public void setStackInSlot(int slot, @NotNull ItemStack stack) {
            if (hasOperationalLayout()) {
                outgasserItems.setStackInSlot(slot, stack);
            }
        }
    }

    private record TankBundle(
            List<HbmFluidTank> allTanks,
            HbmFluidTank boilerFeedTank,
            HbmFluidTank boilerSteamTank,
            HbmFluidTank heaterFeedTank,
            HbmFluidTank heaterOutputTank,
            HbmFluidTank coolerColdTank,
            HbmFluidTank coolerWarmTank,
            HbmFluidTank outgasserGasTank) {
        private static TankBundle create() {
            HbmFluidTank boilerFeed = new HbmFluidTank(HbmFluids.WATER, BOILER_FEED_CAPACITY);
            HbmFluidTank boilerSteam = new HbmFluidTank(HbmFluids.STEAM, BOILER_STEAM_CAPACITY);
            HbmFluidTank heaterFeed = new HbmFluidTank(HbmFluids.COOLANT, HEATER_TANK_CAPACITY) {
                @Override
                public boolean canAccept(FluidType type, int pressure) {
                    // NONE denotes an invalid identifier here, not an untyped
                    // storage tank that a Forge transfer may encode by filling.
                    return getTankType() == type && super.canAccept(type, pressure);
                }
            };
            HbmFluidTank heaterOutput = new HbmFluidTank(HbmFluids.COOLANT_HOT, HEATER_TANK_CAPACITY);
            HbmFluidTank coolerCold = new HbmFluidTank(HbmFluids.PERFLUOROMETHYL_COLD, COOLER_TANK_CAPACITY);
            HbmFluidTank coolerWarm = new HbmFluidTank(HbmFluids.PERFLUOROMETHYL, COOLER_TANK_CAPACITY);
            HbmFluidTank outgasserGas = new HbmFluidTank(HbmFluids.TRITIUM, OUTGASSER_GAS_CAPACITY);
            return new TankBundle(
                    List.of(boilerFeed, boilerSteam, heaterFeed, heaterOutput, coolerCold, coolerWarm, outgasserGas),
                    boilerFeed,
                    boilerSteam,
                    heaterFeed,
                    heaterOutput,
                    coolerCold,
                    coolerWarm,
                    outgasserGas);
        }
    }

    private record NeighborThermalState(RBMKColumnBlockEntity column, RBMKThermalState thermalState) {
    }

    private record MeltdownFluidNetworks(Set<HbmFluidNode> pipeNodes, Set<BlockEntity> receivers) {
        private MeltdownFluidNetworks {
            pipeNodes = pipeNodes == null ? Set.of() : Set.copyOf(pipeNodes);
            receivers = receivers == null ? Set.of() : Set.copyOf(receivers);
        }
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        rodItemHandler = LazyOptional.of(() -> rodItems);
        controlEnergyHandler = com.hbm.ntm.util.MachineCapabilityLease.create(live -> new ForgeEnergyAdapter(this, true, false, live));
        storageItemHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> new StorageAutomationItemHandler());
        heaterItemHandler = LazyOptional.of(() -> this.heaterMenuItems);
        outgasserAutomationItemHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> outgasserAutomationItems);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        rodItemHandler.invalidate();
        controlEnergyHandler.invalidate();
        storageItemHandler.invalidate();
        outgasserAutomationItemHandler.invalidate();
        heaterItemHandler.invalidate();
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
        if ((capability == ForgeCapabilities.ITEM_HANDLER || capability == ForgeCapabilities.FLUID_HANDLER
                || capability == ForgeCapabilities.ENERGY)
                && !hasCompleteLayout()) {
            return LazyOptional.empty();
        }
        if (capability == ForgeCapabilities.ENERGY && isPoweredControlRod()) {
            return side == Direction.DOWN ? controlEnergyHandler.cast() : LazyOptional.empty();
        }
        if (kind().storage() && capability == ForgeCapabilities.ITEM_HANDLER) {
            return storageItemHandler.cast();
        }
        if (kind().rod() && capability == ForgeCapabilities.ITEM_HANDLER) {
            return side == null ? rodItemHandler.cast() : LazyOptional.empty();
        }
        if (kind() == RBMKColumnBlock.Kind.HEATER && capability == ForgeCapabilities.ITEM_HANDLER) {
            return side == null ? heaterItemHandler.cast() : LazyOptional.empty();
        }
        if (kind() == RBMKColumnBlock.Kind.OUTGASSER && capability == ForgeCapabilities.ITEM_HANDLER) {
            return outgasserAutomationItemHandler.cast();
        }
        return super.getCapability(capability, side);
    }

    private boolean hasCompleteLayout() {
        return HbmRegistryUtil.isCurrentBlockEntity(this)
                && MultiblockHelper.isOperationalCoreLayoutComplete(level, worldPosition);
    }

    public boolean hasOperationalLayout() {
        return hasCompleteLayout();
    }

    /** Source-backed entry point for the legacy Dyatlov instant-meltdown tool. */
    public void triggerLegacyMeltdown() {
        if (level instanceof ServerLevel serverLevel) {
            executeMeltdownSequence(serverLevel);
        }
    }

    /**
     * Mirrors {@code TileEntityRBMKRod#invalidate()} and
     * {@code RBMKRod#breakBlock(...)}: removing a fuel column with a rod whose
     * hull is already at the legacy failure threshold starts the normal RBMK
     * meltdown sequence, unless reactor meltdowns are disabled.
     */
    public boolean triggerLegacyBreakMeltdown() {
        if (legacyBreakMeltdownInProgress) {
            return true;
        }
        if (!(level instanceof ServerLevel serverLevel) || !wouldTriggerLegacyBreakMeltdown()) {
            return false;
        }
        legacyBreakMeltdownInProgress = true;
        try {
            executeMeltdownSequence(serverLevel);
        } finally {
            legacyBreakMeltdownInProgress = false;
        }
        return true;
    }

    /** True when the current fuel state is at the old block-break meltdown threshold. */
    public boolean wouldTriggerLegacyBreakMeltdown() {
        // A real removal has already replaced a core/dummy cell when the
        // break/invalidate hook runs. The source inspected the retained fuel
        // slot directly; operational-layout validation here would suppress the
        // very meltdown this removal hook must perform.
        if (!isLoaded() || !kind().rod()
                || !(fuelRod.getItem() instanceof RBMKFuelRodItem item)) {
            return false;
        }
        return RBMKFuelRodColumnPlanner.planBreakMeltdown(
                item.getLegacyRodId(), item.getState(fuelRod),
                runtimeSettings().meltdownsDisabled(), true).shouldMelt();
    }

    @Nullable
    public static RBMKColumnBlockEntity resolveOperationalColumn(Level level, @Nullable BlockPos pos) {
        if (level == null || pos == null) {
            return null;
        }
        return resolveOperationalColumn(level, MultiblockHelper.findCore(level, pos));
    }

    @Nullable
    private static RBMKColumnBlockEntity resolveOperationalColumn(Level level, @Nullable MultiblockHelper.CoreLookup core) {
        if (core == null || !(core.state().getBlock() instanceof RBMKColumnBlock)
                || !MultiblockHelper.ensureOperationalCoreLayoutComplete(level, core.pos())) {
            return null;
        }
        return level.getBlockEntity(core.pos()) instanceof RBMKColumnBlockEntity column && !column.isRemoved() ? column : null;
    }

    public static class ReaSim extends RBMKColumnBlockEntity implements RBMKReaSimRodColumn {
        public ReaSim(BlockPos pos, BlockState state) {
            super(pos, state);
        }
    }
}
