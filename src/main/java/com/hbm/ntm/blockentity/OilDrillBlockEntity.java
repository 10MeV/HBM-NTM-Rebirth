package com.hbm.ntm.blockentity;

import com.hbm.ntm.util.HbmTextUtil;
import com.hbm.ntm.api.block.HbmPersistentBlockState;
import com.hbm.ntm.api.tile.LegacyUpgradeInfoProvider;
import com.hbm.ntm.config.OilDrillConfig;
import com.hbm.ntm.energy.HbmEnergySideMode;
import com.hbm.ntm.energy.HbmEnergyStorage;
import com.hbm.ntm.energy.HbmEnergyUtil;
import com.hbm.ntm.energy.HbmEnergyUtil.EnergyPort;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidItemTransfer;
import com.hbm.ntm.fluid.HbmFluidPortLayouts;
import com.hbm.ntm.fluid.HbmFluidSideMode;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluidUtil.FluidPort;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.HbmStandardFluidTransceiver;
import com.hbm.ntm.fluid.LegacyFluidTankPacket;
import com.hbm.ntm.item.ItemMachineUpgrade.UpgradeType;
import com.hbm.ntm.menu.OilDrillMenu;
import com.hbm.ntm.recipe.LegacyMachineUpgradeManager;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.util.HbmBlockStateUtil;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import com.hbm.ntm.util.LegacyUpgradeSlotSound;
import com.hbm.ntm.world.OilSpot;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class OilDrillBlockEntity extends HbmEnergyAndFluidBlockEntity
        implements com.hbm.ntm.energy.HbmEnergyReceiver, HbmPersistentBlockState, HbmStandardFluidTransceiver, MenuProvider, LegacyUpgradeInfoProvider {
    private static final TagKey<Block> URANIUM_ORES =
            BlockTags.create(new ResourceLocation("forge", "ores/uranium"));
    private static final TagKey<Block> ASBESTOS_ORES =
            BlockTags.create(new ResourceLocation("forge", "ores/asbestos"));
    private static final String TAG_INVENTORY = HbmInventoryMenuHelper.LEGACY_ITEMS_TAG;
    private static final String TAG_MODERN_INVENTORY = "Inventory";
    private static final String TAG_CUSTOM_NAME = "name";
    private static final String TAG_INDICATOR = "indicator";
    private static final String TAG_PUMPJACK_SPEED = "pumpjackSpeed";
    private static final String TAG_SPEED_LEVEL = "speedLevel";
    private static final String TAG_ENERGY_LEVEL = "energyLevel";
    private static final String TAG_OVER_LEVEL = "overLevel";
    private static final String TAG_AFTERBURN_LEVEL = "afterburnLevel";
    private static final Map<UpgradeType, Integer> VALID_UPGRADES = Map.of(
            UpgradeType.SPEED, 3,
            UpgradeType.POWER, 3,
            UpgradeType.AFTERBURN, 3,
            UpgradeType.OVERDRIVE, 3);

    public static final int SLOT_BATTERY = 0;
    public static final int SLOT_OIL_CONTAINER = 1;
    public static final int SLOT_OIL_CONTAINER_OUTPUT = 2;
    public static final int SLOT_GAS_CONTAINER = 3;
    public static final int SLOT_GAS_CONTAINER_OUTPUT = 4;
    public static final int SLOT_UPGRADE_START = 5;
    public static final int SLOT_UPGRADE_END = 6;
    public static final int ITEM_COUNT = 7;

    public static final int INDICATOR_OK = 0;
    public static final int INDICATOR_COMPLETE = 1;
    public static final int INDICATOR_BLOCKED = 2;
    public static final int INDICATOR_NO_FRACKSOL = 3;

    private final Kind kind;
    private final HbmFluidTank oilTank;
    private final HbmFluidTank gasTank;
    @Nullable
    private final HbmFluidTank frackingTank;
    private final LegacyMachineUpgradeManager.SlotCache upgradeSlotCache =
            new LegacyMachineUpgradeManager.SlotCache(SLOT_UPGRADE_END - SLOT_UPGRADE_START + 1);
    private final ItemStackHandler items = new ItemStackHandler(ITEM_COUNT) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            if (slot >= SLOT_UPGRADE_START && slot <= SLOT_UPGRADE_END) {
                upgradeSlotCache.invalidate();
            }
            LegacyUpgradeSlotSound.playIfUpgrade(OilDrillBlockEntity.this, slot, getStackInSlot(slot),
                    SLOT_UPGRADE_START, SLOT_UPGRADE_END, 1.5D, 1.0F, 1.0F);
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return switch (slot) {
                case SLOT_BATTERY, SLOT_OIL_CONTAINER, SLOT_GAS_CONTAINER,
                     SLOT_UPGRADE_START, SLOT_UPGRADE_END -> true;
                default -> false;
            };
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return isItemValid(slot, stack) ? super.insertItem(slot, stack, simulate) : stack;
        }
    };
    private LazyOptional<IItemHandler> itemHandler = LazyOptional.of(() -> items);
    private LazyOptional<IItemHandler> externalItemHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> new OilDrillExternalItemHandler(items));

    private int indicator;
    private int speedLevel;
    private int energyLevel;
    private int overLevel = 1;
    private int afterburnLevel;
    private float pumpjackRotation;
    private float previousPumpjackRotation;
    private float pumpjackSpeed;
    @Nullable
    private String customName;

    public OilDrillBlockEntity(BlockPos pos, BlockState state) {
        this(pos, state, Kind.fromState(state));
    }

    private OilDrillBlockEntity(BlockPos pos, BlockState state, Kind kind) {
        this(pos, state, kind, tank(HbmFluids.OIL, 64_000), tank(HbmFluids.GAS, 64_000),
                kind == Kind.FRACKING_TOWER ? tank(HbmFluids.FRACKSOL, 64_000) : null);
    }

    private OilDrillBlockEntity(BlockPos pos, BlockState state, Kind kind, HbmFluidTank oilTank,
            HbmFluidTank gasTank, @Nullable HbmFluidTank frackingTank) {
        super(ModBlockEntities.OIL_DRILL.get(), pos, state,
                new HbmEnergyStorage(kind.maxPower(), kind.maxPower(), 0L),
                frackingTank == null ? List.of(oilTank, gasTank) : List.of(oilTank, gasTank, frackingTank));
        this.kind = kind;
        this.oilTank = oilTank;
        this.gasTank = gasTank;
        this.frackingTank = frackingTank;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, OilDrillBlockEntity drill) {
        if (level.isClientSide) {
            return;
        }
        HbmEnergyAndFluidBlockEntity.serverTick(level, pos, state, drill);
        drill.normalizeConfigState();
        boolean changed = drill.tickOilDrill(level, pos);
        if (changed) {
            drill.setChanged();
        }
        drill.networkPackNT(25);
        if (changed) {
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, OilDrillBlockEntity drill) {
        if (!level.isClientSide) {
            return;
        }
        drill.tickClient(LegacyClientAnimationLod.shouldSkipAnimationUpdate(level, pos));
    }

    public ItemStackHandler getItems() {
        return items;
    }

    public int getIndicator() {
        return indicator;
    }

    public Kind getKind() {
        return kind;
    }

    @Nullable
    public HbmFluidTank getFrackingTank() {
        return frackingTank;
    }

    public int getSpeedLevel() {
        return speedLevel;
    }

    public int getEnergyLevel() {
        return energyLevel;
    }

    public int getOverLevel() {
        return overLevel;
    }

    public int getAfterburnLevel() {
        return afterburnLevel;
    }

    public float getPumpjackRotation() {
        return pumpjackRotation;
    }

    public float getPreviousPumpjackRotation() {
        return previousPumpjackRotation;
    }

    public float getPumpjackSpeed() {
        return pumpjackSpeed;
    }

    public int getPowerReqEff() {
        return upgradePowerRequirement(speedLevel, energyLevel, overLevel);
    }

    private int upgradePowerRequirement(int speed, int power, int overdrive) {
        int req = kind.consumption();
        return Math.max(0, (req + (req / 4 * speed) - (req / 4 * power)) * overdrive);
    }

    public int getDelayEff() {
        return upgradeDelay(speedLevel, energyLevel, overLevel);
    }

    private int upgradeDelay(int speed, int power, int overdrive) {
        int delay = kind.delay();
        return Math.max((delay - (delay / 4 * speed) + (delay / 10 * power)) / overdrive, 1);
    }

    @Override
    protected List<HbmFluidTank> getInputTanks(@Nullable Direction side) {
        return frackingTank == null ? List.of() : List.of(frackingTank);
    }

    @Override
    protected List<HbmFluidTank> getOutputTanks(@Nullable Direction side) {
        return List.of(oilTank, gasTank);
    }

    @Override
    protected HbmFluidSideMode getFluidSideMode(@Nullable Direction side) {
        if (side == null) {
            return HbmFluidSideMode.BOTH;
        }
        return frackingTank == null ? HbmFluidSideMode.OUTPUT : HbmFluidSideMode.BOTH;
    }

    @Override
    public List<HbmFluidTank> getReceivingTanks() {
        return frackingTank == null ? List.of() : List.of(frackingTank);
    }

    @Override
    public List<HbmFluidTank> getSendingTanks() {
        return List.of(oilTank, gasTank);
    }

    @Override
    public HbmFluidTank getTankToPasteFluidSettings() {
        return null;
    }

    @Override
    protected boolean shouldCreateFluidNode() {
        return false;
    }

    @Override
    protected boolean shouldSubscribeAsFluidProvider(FluidType type) {
        return type != HbmFluids.NONE && getSendingTanks().stream()
                .anyMatch(tank -> tank.getTankType() == type && tank.getFill() > 0);
    }

    @Override
    protected boolean shouldSubscribeAsFluidReceiver(FluidType type) {
        return frackingTank != null && type == frackingTank.getTankType();
    }

    @Override
    protected boolean shouldRefreshFluidNetworkSubscriptionsEveryTick() {
        // TileEntityOilDrillBase#updateEntity called updateConnections and sent both non-empty output
        // tanks every server tick. TileEntityMachineFrackingTower extends that path and adds its
        // FRACKSOL typed receiver in updateConnections, so all three concrete drill variants retry
        // their source-backed remote fluid endpoints on the next tick after a duct replacement.
        return true;
    }

    @Override
    protected boolean shouldRefreshEnergyPortSubscriptionsEveryTick() {
        // TileEntityOilDrillBase#updateEntity calls updateConnections on every
        // server tick; its parent implementation retries each remote Energy Mk2
        // receiver before the Oil Well/Pumpjack/Fracking processing pass.
        return true;
    }

    @Override
    protected Iterable<FluidPort> getFluidPorts() {
        if (kind == Kind.PUMPJACK) {
            Direction dir = facing();
            Direction rot = rotatedFacing();
            return List.of(
                    new FluidPort(offset(rot, 2).offset(offset(dir, 2)), dir),
                    new FluidPort(offset(rot, 2).offset(offset(dir.getOpposite(), 2)), dir.getOpposite()),
                    new FluidPort(offset(rot, 4).offset(offset(dir, 2)), dir),
                    new FluidPort(offset(rot, 4).offset(offset(dir.getOpposite(), 2)), dir.getOpposite()));
        }
        return HbmFluidPortLayouts.horizontalAdjacent();
    }

    @Override
    protected Iterable<EnergyPort> getEnergyPorts() {
        if (kind == Kind.PUMPJACK) {
            Direction dir = facing();
            Direction rot = rotatedFacing();
            return List.of(
                    new EnergyPort(offset(rot, 2).offset(offset(dir, 2)), dir),
                    new EnergyPort(offset(rot, 2).offset(offset(dir.getOpposite(), 2)), dir.getOpposite()),
                    new EnergyPort(offset(rot, 4).offset(offset(dir, 2)), dir),
                    new EnergyPort(offset(rot, 4).offset(offset(dir.getOpposite(), 2)), dir.getOpposite()));
        }
        return List.of(
                EnergyPort.of(1, 0, 0, Direction.EAST),
                EnergyPort.of(-1, 0, 0, Direction.WEST),
                EnergyPort.of(0, 0, 1, Direction.SOUTH),
                EnergyPort.of(0, 0, -1, Direction.NORTH));
    }

    @Override
    protected HbmEnergySideMode getEnergySideMode(@Nullable Direction side) {
        return HbmEnergySideMode.INPUT;
    }

    @Override
    public long transferFluid(FluidType type, int pressure, long amount) {
        long leftover = HbmStandardFluidTransceiver.super.transferFluid(type, pressure, amount);
        if (leftover != amount) {
            onFluidContentsChanged();
        }
        return leftover;
    }

    @Override
    public void useUpFluid(FluidType type, int pressure, long amount) {
        HbmStandardFluidTransceiver.super.useUpFluid(type, pressure, amount);
        if (amount > 0L) {
            onFluidContentsChanged();
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        HbmInventoryMenuHelper.saveLegacyItemsToTag(tag, items);
        if (customName != null && !customName.isBlank()) {
            tag.putString(TAG_CUSTOM_NAME, customName);
        }
        tag.putLong("power", getPower());
        for (int i = 0; i < getAllTanks().size(); i++) {
            getAllTanks().get(i).writeToNbt(tag, "t" + i);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        normalizeConfigState();
        loadInventory(tag);
        upgradeSlotCache.invalidate();
        customName = tag.contains(TAG_CUSTOM_NAME, Tag.TAG_STRING) ? tag.getString(TAG_CUSTOM_NAME) : null;
        if (tag.contains("power")) {
            setPower(tag.getLong("power"));
        }
        updateUpgrades();
        for (int i = 0; i < getAllTanks().size(); i++) {
            getAllTanks().get(i).readFromNbt(tag, "t" + i);
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        return getClientSyncTag();
    }

    @Override
    public CompoundTag getClientSyncTag() {
        CompoundTag tag = super.getClientSyncTag();
        tag.putInt(TAG_INDICATOR, indicator);
        tag.putFloat(TAG_PUMPJACK_SPEED, pumpjackSpeed);
        return tag;
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        super.handleClientSyncTag(tag);
        indicator = tag.getInt(TAG_INDICATOR);
        pumpjackSpeed = tag.getFloat(TAG_PUMPJACK_SPEED);
    }

    @Override
    public void serializeLegacyBufPacket(FriendlyByteBuf data) {
        // TileEntityOilDrillBase#serialize: MachineBase/LoadedBase state, then the live drill snapshot.
        writeLegacyLoadedTileBinary(data);
        data.writeLong(energy.getPower());
        data.writeInt(indicator);
        for (HbmFluidTank tank : getAllTanks()) {
            LegacyFluidTankPacket.write(data, tank);
        }
        if (kind == Kind.PUMPJACK) {
            // TileEntityMachinePumpjack appends the derived client animation speed.
            data.writeFloat(pumpjackSpeed);
        }
    }

    @Override
    public void deserializeLegacyBufPacket(FriendlyByteBuf data) {
        readLegacyLoadedTileBinary(data);
        energy.setPower(data.readLong());
        indicator = data.readInt();
        for (HbmFluidTank tank : getAllTanks()) {
            LegacyFluidTankPacket.read(data, tank);
        }
        if (kind == Kind.PUMPJACK) {
            pumpjackSpeed = data.readFloat();
        }
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void writePersistentState(CompoundTag persistent) {
        boolean empty = getPower() == 0L;
        for (HbmFluidTank tank : getAllTanks()) {
            if (tank.getFill() > 0) {
                empty = false;
            }
        }
        if (empty) {
            return;
        }
        persistent.putLong("power", getPower());
        for (int i = 0; i < getAllTanks().size(); i++) {
            getAllTanks().get(i).writeToNbt(persistent, "t" + i);
        }
    }

    private void tickClient(boolean skipAnimation) {
        previousPumpjackRotation = pumpjackRotation;
        if (skipAnimation) {
            return;
        }
        if (indicator == INDICATOR_OK) {
            pumpjackRotation += pumpjackSpeed;
        }
        if (pumpjackRotation >= 360.0F) {
            previousPumpjackRotation -= 360.0F;
            pumpjackRotation -= 360.0F;
        }
    }

    @Override
    public void readPersistentState(CompoundTag persistent) {
        normalizeConfigState();
        energy.setPower(persistent.getLong("power"));
        indicator = INDICATOR_OK;
        for (int i = 0; i < getAllTanks().size(); i++) {
            getAllTanks().get(i).readFromNbt(persistent, "t" + i);
        }
        invalidateFluidHandlers();
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            notifyFluidNeighbors();
        }
    }

    public ItemStack createPersistentBlockDrop(Item item) {
        ItemStack stack = new ItemStack(item);
        writePersistentStateToStack(stack);
        return stack;
    }

    public boolean hasStoredFluid() {
        return getAllTanks().stream().anyMatch(tank -> tank.getFill() > 0);
    }

    public void clearStoredFluids() {
        for (HbmFluidTank tank : getAllTanks()) {
            tank.setFill(0);
        }
        onFluidContentsChanged();
    }

    public List<ItemStack> getDrops() {
        return HbmInventoryMenuHelper.clearToDrops(items);
    }

    @Override
    public Component getDisplayName() {
        return customName != null && !customName.isBlank()
                ? Component.literal(customName)
                : Component.translatable(kind.containerKey());
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new OilDrillMenu(containerId, inventory, this);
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
        externalItemHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> new OilDrillExternalItemHandler(items));
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        itemHandler.invalidate();
        externalItemHandler.invalidate();
    }

    private boolean tickOilDrill(Level level, BlockPos pos) {
        boolean changed = updateUpgrades();
        long oldPower = energy.getPower();
        changed |= runAfterburner();
        HbmEnergyUtil.chargeStorageFromItem(items.getStackInSlot(SLOT_BATTERY), energy, energy.getReceiverSpeed());
        changed |= oldPower != energy.getPower();
        changed |= processFluidItemUnloadTransfers(items, SLOT_OIL_CONTAINER, SLOT_OIL_CONTAINER_OUTPUT, 2,
                oilTank, gasTank);
        if (oilTank.getFill() > 0) {
            tryProvideFluidToPorts(oilTank.getTankType(), oilTank.getPressure(), this);
        }
        if (gasTank.getFill() > 0) {
            tryProvideFluidToPorts(gasTank.getTankType(), gasTank.getPressure(), this);
        }

        if (energy.getPower() >= getPowerReqEff()
                && oilTank.getFill() < oilTank.getMaxFill()
                && gasTank.getFill() < gasTank.getMaxFill()) {
            energy.setPower(energy.getPower() - getPowerReqEff());
            changed = true;
            if (level.getGameTime() % getDelayEff() == 0L) {
                indicator = INDICATOR_OK;
                changed |= advanceDrill(level, pos);
            }
        } else if (indicator != INDICATOR_BLOCKED) {
            indicator = INDICATOR_BLOCKED;
            changed = true;
        }
        changed |= updatePumpjackSpeed();
        return changed;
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

    private boolean updateUpgrades() {
        int oldSpeed = speedLevel;
        int oldEnergy = energyLevel;
        int oldOver = overLevel;
        int oldAfterburn = afterburnLevel;
        LegacyMachineUpgradeManager.Levels levels =
                upgradeSlotCache.get(items, SLOT_UPGRADE_START, SLOT_UPGRADE_END, VALID_UPGRADES);
        speedLevel = Math.min(levels.getLevel(UpgradeType.SPEED), 3);
        energyLevel = Math.min(levels.getLevel(UpgradeType.POWER), 3);
        overLevel = Math.min(levels.getLevel(UpgradeType.OVERDRIVE), 3) + 1;
        afterburnLevel = Math.min(levels.getLevel(UpgradeType.AFTERBURN), 3);
        return oldSpeed != speedLevel || oldEnergy != energyLevel || oldOver != overLevel
                || oldAfterburn != afterburnLevel;
    }

    @Override
    public Map<UpgradeType, Integer> getValidUpgrades() {
        return VALID_UPGRADES;
    }

    @Override
    public void provideInfo(UpgradeType type, int level, List<Component> info, boolean extendedInfo) {
        if (!canProvideInfo(type, level, extendedInfo)) {
            return;
        }
        info.add(Component.translatable(kind.containerKey()));
        if (type == UpgradeType.AFTERBURN) {
            info.add(Component.translatable(KEY_BURN, level * 10, HbmTextUtil.energyPerSecondNumber(afterburnPower(level * 10))));
            return;
        }
        int speed = type == UpgradeType.SPEED ? level : 0;
        int power = type == UpgradeType.POWER ? level : 0;
        int overdrive = type == UpgradeType.OVERDRIVE ? level + 1 : 1;
        info.add(Component.translatable(KEY_DELAY, upgradeDelay(speed, power, overdrive) + "t"));
        info.add(Component.translatable(KEY_CONSUMPTION,
                HbmTextUtil.formatEnergyPerSecond(upgradePowerRequirement(speed, power, overdrive))));
    }

    private static long afterburnPower(int fuelAmount) {
        return fuelAmount * 5L;
    }

    private boolean runAfterburner() {
        int toBurn = Math.min(gasTank.getFill(), afterburnLevel * 10);
        if (toBurn <= 0) {
            return false;
        }
        gasTank.setFill(gasTank.getFill() - toBurn);
        energy.setPower(Math.min(energy.getMaxPower(), energy.getPower() + afterburnPower(toBurn)));
        onFluidContentsChanged();
        return true;
    }

    private boolean updatePumpjackSpeed() {
        float oldPumpjackSpeed = pumpjackSpeed;
        pumpjackSpeed = kind == Kind.PUMPJACK && indicator == INDICATOR_OK
                ? 5.0F + 2.0F * speedLevel + (overLevel - 1.0F) * 10.0F
                : 0.0F;
        return oldPumpjackSpeed != pumpjackSpeed;
    }

    private boolean advanceDrill(Level level, BlockPos pos) {
        int depth = drillFloorY(level, kind);
        for (int y = pos.getY() - 1; y >= depth; y--) {
            BlockPos sample = new BlockPos(pos.getX(), y, pos.getZ());
            if (!level.getBlockState(sample).is(ModBlocks.OIL_PIPE.get())) {
                if (trySuck(level, sample)) {
                    return true;
                }
                tryDrill(level, sample);
                return true;
            }
            if (y == depth) {
                indicator = INDICATOR_COMPLETE;
                return true;
            }
        }
        indicator = INDICATOR_COMPLETE;
        return true;
    }

    /**
     * Maps the legacy drill-floor contract into the active dimension.  In 1.7.10
     * {@code getDrillDepth()} returned 0 for the fracking tower and 5 for the
     * other oil drills, where zero was the world bottom rather than an absolute
     * gameplay altitude.
     */
    public static int drillFloorY(Level level, Kind kind) {
        int legacyBlocksAboveBottom = kind == Kind.FRACKING_TOWER ? 0 : 5;
        return Math.min(level.getMaxBuildHeight() - 1,
                level.getMinBuildHeight() + legacyBlocksAboveBottom);
    }

    private void tryDrill(Level level, BlockPos sample) {
        BlockState state = level.getBlockState(sample);
        if (HbmBlockStateUtil.rawExplosionResistance(state, level, sample) < 1000.0F) {
            onDrill(level, state);
            level.setBlock(sample, ModBlocks.OIL_PIPE.get().defaultBlockState(), Block.UPDATE_ALL);
        } else {
            indicator = INDICATOR_BLOCKED;
        }
    }

    private void onDrill(Level level, BlockState drilledState) {
        if (drilledState.is(URANIUM_ORES)) {
            releaseDrillGas(level, ModBlocks.GAS_RADON_DENSE.get());
        }
        if (drilledState.is(ASBESTOS_ORES)) {
            releaseDrillGas(level, ModBlocks.GAS_ASBESTOS.get());
        }
    }

    private void releaseDrillGas(Level level, Block gasBlock) {
        if (kind == Kind.WELL) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    placeGasIfReplaceable(level, worldPosition.offset(dx, 10, dz), gasBlock);
                }
            }
        } else if (kind == Kind.PUMPJACK) {
            for (Direction direction : List.of(Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST)) {
                placeGasIfReplaceable(level, worldPosition.relative(direction), gasBlock);
            }
        }
    }

    private static void placeGasIfReplaceable(Level level, BlockPos pos, Block gasBlock) {
        BlockState target = level.getBlockState(pos);
        if (target.isAir() || target.canBeReplaced()) {
            level.setBlock(pos, gasBlock.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    private boolean trySuck(Level level, BlockPos sample) {
        if (!canSuckBlock(level.getBlockState(sample))) {
            return false;
        }
        if (!canPump()) {
            return true;
        }
        return suckRec(level, sample, 0, new HashSet<>());
    }

    private boolean suckRec(Level level, BlockPos pos, int layer, Set<BlockPos> trace) {
        if (!trace.add(pos) || layer > 64) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (isLegacyBlock(state, "ore_oil")
                || isLegacyBlock(state, "ore_bedrock_oil")) {
            doSuck(level, pos, state);
            return true;
        }
        if (isLegacyBlock(state, "ore_oil_empty")) {
            List<Direction> directions = new ArrayList<>(List.of(Direction.values()));
            shuffleDirections(directions, level);
            for (Direction direction : directions) {
                if (suckRec(level, pos.relative(direction), layer + 1, trace)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean canSuckBlock(BlockState state) {
        return isLegacyBlock(state, "ore_oil")
                || isLegacyBlock(state, "ore_oil_empty")
                || kind == Kind.FRACKING_TOWER && isLegacyBlock(state, "ore_bedrock_oil");
    }

    private boolean canPump() {
        if (kind != Kind.FRACKING_TOWER || frackingTank == null) {
            return true;
        }
        if (frackingTank.getFill() >= Kind.FRACKING_TOWER.solutionRequired()) {
            return true;
        }
        indicator = INDICATOR_NO_FRACKSOL;
        return false;
    }

    private void doSuck(Level level, BlockPos deposit, BlockState state) {
        if (kind == Kind.FRACKING_TOWER) {
            frackingSuck(level, deposit, state);
        } else if (isLegacyBlock(state, "ore_oil")) {
            oilTank.setFill(Math.min(oilTank.getFill() + kind.oilPerDeposit(), oilTank.getMaxFill()));
            gasTank.setFill(Math.min(gasTank.getFill() + randomBetween(level, kind.gasMin(), kind.gasMax()),
                    gasTank.getMaxFill()));
            if (level.random.nextDouble() < kind.drainChance()) {
                Block emptyOil = legacyBlock("ore_oil_empty");
                if (emptyOil != Blocks.AIR) {
                    level.setBlock(deposit, emptyOil.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
            if (kind == Kind.WELL) {
                // TileEntityMachineOilWell.onSuck plays at the derrick, even for a deep or lateral deposit.
                level.playSound(null, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(),
                        SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 2.0F, 0.5F);
            }
        }
        onFluidContentsChanged();
    }

    private void frackingSuck(Level level, BlockPos pos, BlockState state) {
        int oil = 0;
        int gas = 0;
        if (isLegacyBlock(state, "ore_oil")) {
            oil = Kind.FRACKING_TOWER.oilPerDeposit();
            gas = randomBetween(level, Kind.FRACKING_TOWER.gasMin(), Kind.FRACKING_TOWER.gasMax());
            if (level.random.nextDouble() < Kind.FRACKING_TOWER.drainChance()) {
                Block emptyOil = legacyBlock("ore_oil_empty");
                if (emptyOil != Blocks.AIR) {
                    level.setBlock(pos, emptyOil.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        } else if (isLegacyBlock(state, "ore_bedrock_oil")) {
            oil = Kind.FRACKING_TOWER.bedrockOilPerDeposit();
            gas = randomBetween(level, Kind.FRACKING_TOWER.bedrockGasMin(), Kind.FRACKING_TOWER.bedrockGasMax());
        }
        oilTank.setFill(Math.min(oilTank.getFill() + oil, oilTank.getMaxFill()));
        gasTank.setFill(Math.min(gasTank.getFill() + gas, gasTank.getMaxFill()));
        if (frackingTank != null) {
            frackingTank.setFill(Math.max(0, frackingTank.getFill() - Kind.FRACKING_TOWER.solutionRequired()));
        }
        OilSpot.generateOilSpot(level, worldPosition, Kind.FRACKING_TOWER.destructionRange(), 10);
    }

    private static int randomBetween(Level level, int min, int max) {
        return min + level.random.nextInt(max - min + 1);
    }

    private void normalizeConfigState() {
        long maxPower = kind.maxPower();
        energy.setMaxPower(maxPower);
        energy.setTransferRates(maxPower, 0L);
    }

    private static void shuffleDirections(List<Direction> directions, Level level) {
        for (int i = directions.size() - 1; i > 0; i--) {
            int j = level.random.nextInt(i + 1);
            Direction tmp = directions.get(i);
            directions.set(i, directions.get(j));
            directions.set(j, tmp);
        }
    }

    private static boolean isLegacyBlock(BlockState state, String legacyName) {
        return state.is(legacyBlock(legacyName));
    }

    private static Block legacyBlock(String legacyName) {
        RegistryObject<? extends Block> block = ModBlocks.legacyBlock(legacyName);
        return block == null || !block.isPresent() ? Blocks.AIR : block.get();
    }

    private Direction facing() {
        BlockState state = getBlockState();
        return state.hasProperty(com.hbm.ntm.block.HorizontalMachineBlock.FACING)
                ? state.getValue(com.hbm.ntm.block.HorizontalMachineBlock.FACING)
                : Direction.SOUTH;
    }

    private Direction rotatedFacing() {
        // TileEntityMachinePumpjack#getPorts uses ForgeDirection.DOWN rotation.
        return com.hbm.ntm.multiblock.LegacyMultiblockOffsets.legacyDownSide(facing());
    }

    private static BlockPos offset(Direction direction, int amount) {
        return new BlockPos(
                direction.getStepX() * amount,
                direction.getStepY() * amount,
                direction.getStepZ() * amount);
    }

    private static HbmFluidTank tank(FluidType type, int capacity) {
        HbmFluidTank tank = new HbmFluidTank(type, capacity);
        tank.setFill(0);
        return tank;
    }

    public enum Kind {
        WELL(100_000L, 100, 50, 500, 100, 500, 0.05D, 0, 0, 0, 0, 0),
        PUMPJACK(250_000L, 200, 25, 750, 50, 250, 0.025D, 0, 0, 0, 0, 0),
        FRACKING_TOWER(5_000_000L, 5_000, 20, 1_000, 100, 500, 0.02D, 10, 100, 10, 50, 75);

        private final long maxPower;
        private final int consumption;
        private final int delay;
        private final int oilPerDeposit;
        private final int gasMin;
        private final int gasMax;
        private final double drainChance;
        private final int solutionRequired;
        private final int bedrockOilPerDeposit;
        private final int bedrockGasMin;
        private final int bedrockGasMax;
        private final int destructionRange;

        Kind(long maxPower, int consumption, int delay, int oilPerDeposit, int gasMin, int gasMax,
                double drainChance, int solutionRequired, int bedrockOilPerDeposit, int bedrockGasMin,
                int bedrockGasMax, int destructionRange) {
            this.maxPower = maxPower;
            this.consumption = consumption;
            this.delay = delay;
            this.oilPerDeposit = oilPerDeposit;
            this.gasMin = gasMin;
            this.gasMax = gasMax;
            this.drainChance = drainChance;
            this.solutionRequired = solutionRequired;
            this.bedrockOilPerDeposit = bedrockOilPerDeposit;
            this.bedrockGasMin = bedrockGasMin;
            this.bedrockGasMax = bedrockGasMax;
            this.destructionRange = destructionRange;
        }

        private long maxPower() {
            return switch (this) {
                case WELL -> OilDrillConfig.derrickPowerCap();
                case PUMPJACK -> OilDrillConfig.pumpjackPowerCap();
                case FRACKING_TOWER -> OilDrillConfig.frackingPowerCap();
            };
        }

        private int consumption() {
            return switch (this) {
                case WELL -> OilDrillConfig.derrickConsumption();
                case PUMPJACK -> OilDrillConfig.pumpjackConsumption();
                case FRACKING_TOWER -> OilDrillConfig.frackingConsumption();
            };
        }

        private int delay() {
            return switch (this) {
                case WELL -> OilDrillConfig.derrickDelay();
                case PUMPJACK -> OilDrillConfig.pumpjackDelay();
                case FRACKING_TOWER -> OilDrillConfig.frackingDelay();
            };
        }

        private int oilPerDeposit() {
            return switch (this) {
                case WELL -> OilDrillConfig.derrickOilPerDeposit();
                case PUMPJACK -> OilDrillConfig.pumpjackOilPerDeposit();
                case FRACKING_TOWER -> OilDrillConfig.frackingOilPerDeposit();
            };
        }

        private int gasMin() {
            return switch (this) {
                case WELL -> OilDrillConfig.derrickGasPerDepositMin();
                case PUMPJACK -> OilDrillConfig.pumpjackGasPerDepositMin();
                case FRACKING_TOWER -> OilDrillConfig.frackingGasPerDepositMin();
            };
        }

        private int gasMax() {
            return switch (this) {
                case WELL -> OilDrillConfig.derrickGasPerDepositMax();
                case PUMPJACK -> OilDrillConfig.pumpjackGasPerDepositMax();
                case FRACKING_TOWER -> OilDrillConfig.frackingGasPerDepositMax();
            };
        }

        private double drainChance() {
            return switch (this) {
                case WELL -> OilDrillConfig.derrickDrainChance();
                case PUMPJACK -> OilDrillConfig.pumpjackDrainChance();
                case FRACKING_TOWER -> OilDrillConfig.frackingDrainChance();
            };
        }

        private int solutionRequired() {
            return this == FRACKING_TOWER ? OilDrillConfig.frackingSolutionRequired() : solutionRequired;
        }

        private int bedrockOilPerDeposit() {
            return this == FRACKING_TOWER ? OilDrillConfig.frackingBedrockOilPerDeposit() : bedrockOilPerDeposit;
        }

        private int bedrockGasMin() {
            return this == FRACKING_TOWER ? OilDrillConfig.frackingBedrockGasPerDepositMin() : bedrockGasMin;
        }

        private int bedrockGasMax() {
            return this == FRACKING_TOWER ? OilDrillConfig.frackingBedrockGasPerDepositMax() : bedrockGasMax;
        }

        private int destructionRange() {
            return this == FRACKING_TOWER ? OilDrillConfig.frackingDestructionRange() : destructionRange;
        }

        private static Kind fromState(BlockState state) {
            if (state.is(ModBlocks.MACHINE_PUMPJACK.get())) {
                return PUMPJACK;
            }
            if (state.is(ModBlocks.MACHINE_FRACKING_TOWER.get())) {
                return FRACKING_TOWER;
            }
            return WELL;
        }

        private String containerKey() {
            return switch (this) {
                case WELL -> "container.oilWell";
                case PUMPJACK -> "container.pumpjack";
                case FRACKING_TOWER -> "container.frackingTower";
            };
        }
    }

    private static final class OilDrillExternalItemHandler implements IItemHandler {
        private final IItemHandlerModifiable items;

        private OilDrillExternalItemHandler(IItemHandlerModifiable items) {
            this.items = items;
        }

        @Override
        public int getSlots() {
            return 0;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 0;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return false;
        }
    }
}
