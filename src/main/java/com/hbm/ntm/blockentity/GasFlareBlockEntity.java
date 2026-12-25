package com.hbm.ntm.blockentity;

import com.hbm.ntm.compat.CompatEnergyControl;
import com.hbm.ntm.damage.EntityDamageUtil;
import com.hbm.ntm.energy.HbmEnergySideMode;
import com.hbm.ntm.energy.HbmEnergyStorage;
import com.hbm.ntm.energy.HbmEnergyUtil;
import com.hbm.ntm.energy.HbmEnergyUtil.EnergyPort;
import com.hbm.ntm.block.GasFlareBlock;
import com.hbm.ntm.config.HbmCommonConfig;
import com.hbm.ntm.fluid.FluidReleaseType;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidCopiable;
import com.hbm.ntm.fluid.HbmFluidReleaseEffects;
import com.hbm.ntm.fluid.HbmFluidItemTransfer;
import com.hbm.ntm.fluid.HbmFluidPortLayouts;
import com.hbm.ntm.fluid.HbmFluidSideMode;
import com.hbm.ntm.fluid.HbmFluidStack;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluidUtil.FluidPort;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.HbmStandardFluidReceiver;
import com.hbm.ntm.fluid.trait.FlammableFluidTrait;
import com.hbm.ntm.fluid.trait.SimpleFluidTraits;
import com.hbm.ntm.item.ItemMachineUpgrade.UpgradeType;
import com.hbm.ntm.menu.GasFlareMenu;
import com.hbm.ntm.network.HbmLegacyButtonReceiver;
import com.hbm.ntm.particle.ParticleUtil;
import com.hbm.ntm.recipe.LegacyMachineUpgradeManager;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.registry.ModSounds;
import com.hbm.ntm.sound.LegacySoundPlayer;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class GasFlareBlockEntity extends HbmEnergyAndFluidBlockEntity
        implements com.hbm.ntm.energy.HbmEnergyProvider, HbmStandardFluidReceiver, HbmLegacyButtonReceiver, MenuProvider, com.hbm.ntm.api.tile.LegacyUpgradeInfoProvider {
    private static final int FLOOR_COUNT = 2 * 2;
    public static final int SLOT_ENERGY_OUTPUT = 0;
    public static final int SLOT_FLUID_INPUT = 1;
    public static final int SLOT_FLUID_OUTPUT = 2;
    public static final int SLOT_IDENTIFIER = 3;
    public static final int SLOT_UPGRADE_SPEED = 4;
    public static final int SLOT_UPGRADE_EFFECT = 5;
    public static final int CONTROL_VALVE = 0;
    public static final int CONTROL_BURN = 1;

    private static final long MAX_POWER = 100_000L;
    private static final int TANK_CAPACITY = 64_000;
    private static final int BASE_MAX_VENT = 50;
    private static final int BASE_MAX_BURN = 10;
    private static final String TAG_INVENTORY = HbmInventoryMenuHelper.LEGACY_ITEMS_TAG;
    private static final String TAG_MODERN_INVENTORY = "Inventory";
    private static final String TAG_CUSTOM_NAME = "name";
    private static final Map<UpgradeType, Integer> VALID_UPGRADES = Map.of(
            UpgradeType.SPEED, 3,
            UpgradeType.EFFECT, 3);
    private static final List<FluidPort> FLUID_PORTS = HbmFluidPortLayouts.cardinal(2);
    private static final List<EnergyPort> ENERGY_PORTS = List.of(
            EnergyPort.of(2, 0, 0, Direction.EAST),
            EnergyPort.of(-2, 0, 0, Direction.WEST),
            EnergyPort.of(0, 0, 2, Direction.SOUTH),
            EnergyPort.of(0, 0, -2, Direction.NORTH));

    private final HbmFluidTank tank;
    private final LegacyMachineUpgradeManager.SlotCache upgradeSlotCache =
            new LegacyMachineUpgradeManager.SlotCache(SLOT_UPGRADE_EFFECT - SLOT_UPGRADE_SPEED + 1);
    private final ItemStackHandler items = new ItemStackHandler(6) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            if (slot >= SLOT_UPGRADE_SPEED && slot <= SLOT_UPGRADE_EFFECT) {
                upgradeSlotCache.invalidate();
            }
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return switch (slot) {
                case SLOT_ENERGY_OUTPUT, SLOT_FLUID_INPUT, SLOT_IDENTIFIER, SLOT_UPGRADE_SPEED, SLOT_UPGRADE_EFFECT -> true;
                default -> false;
            };
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return isItemValid(slot, stack) ? super.insertItem(slot, stack, simulate) : stack;
        }
    };
    private LazyOptional<IItemHandler> itemHandler = LazyOptional.of(() -> items);
    private LazyOptional<IItemHandler> externalItemHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> new EmptyExternalItemHandler(items));

    private boolean on;
    private boolean burn;
    private int fluidUsed;
    private int lastOutput;
    private int speedLevel;
    private int effectLevel;
    private int tiltBlocksChecked;
    private int tiltBlocksValid;
    @Nullable
    private String customName;

    public GasFlareBlockEntity(BlockPos pos, BlockState state) {
        this(pos, state, new HbmEnergyStorage(MAX_POWER, 0L, MAX_POWER), new HbmFluidTank(HbmFluids.GAS, TANK_CAPACITY));
    }

    private GasFlareBlockEntity(BlockPos pos, BlockState state, HbmEnergyStorage energy, HbmFluidTank tank) {
        super(ModBlockEntities.GAS_FLARE.get(), pos, state, energy, List.of(tank));
        this.tank = tank;
        this.tank.conform(new HbmFluidStack(HbmFluids.GAS, 0));
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, GasFlareBlockEntity blockEntity) {
        if (level.isClientSide) {
            return;
        }
        HbmEnergyAndFluidBlockEntity.serverTick(level, pos, state, blockEntity);
        // 1.7.10 TileEntityMachineGasFlare#updateEntity checked the standard
        // 3x3 foundation before consuming fluid every server tick.
        boolean changed = blockEntity.checkTiltAgainstFoundation(level);
        int oldFill = blockEntity.tank.getFill();
        long oldPower = blockEntity.energy.getPower();
        boolean oldOn = blockEntity.on;
        boolean oldBurn = blockEntity.burn;

        blockEntity.fluidUsed = 0;
        blockEntity.lastOutput = 0;
        changed |= blockEntity.updateUpgrades();
        changed |= blockEntity.setTankTypeFromIdentifierSlot();
        changed |= blockEntity.processFluidItemLoadTransfer(
                blockEntity.items, SLOT_FLUID_INPUT, SLOT_FLUID_OUTPUT, blockEntity.tank);
        changed |= blockEntity.consumeFluid(level, pos);
        HbmEnergyUtil.chargeItemFromStorage(blockEntity.items.getStackInSlot(SLOT_ENERGY_OUTPUT),
                blockEntity.energy, blockEntity.energy.getProviderSpeed());
        blockEntity.tryProvideEnergyToPorts();

        changed |= oldFill != blockEntity.tank.getFill()
                || oldPower != blockEntity.energy.getPower()
                || oldOn != blockEntity.on
                || oldBurn != blockEntity.burn;
        changed = blockEntity.syncTiltedBlockState(level, blockEntity.isTilted()) || changed;
        if (changed) {
            blockEntity.setChanged();
        }
        blockEntity.networkPackNT(50);
        if (changed) {
            BlockState currentState = blockEntity.getBlockState();
            level.sendBlockUpdated(pos, currentState, currentState, Block.UPDATE_CLIENTS);
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, GasFlareBlockEntity blockEntity) {
        if (!level.isClientSide || !blockEntity.on || blockEntity.tank.isEmpty()
                || LegacyClientAnimationLod.shouldSkipAnimationUpdate(level, pos)) {
            return;
        }
        FluidType type = blockEntity.tank.getTankType();
        FlammableFluidTrait flammable = type.getTrait(FlammableFluidTrait.class);
        if ((!blockEntity.burn || flammable == null)
                && (type.hasTrait(SimpleFluidTraits.Gaseous.class)
                || type.hasTrait(SimpleFluidTraits.GaseousAtRoomTemperature.class))) {
            ParticleUtil.spawnGasFlareVentSmoke(level, pos, type.getColor());
        }
        if (blockEntity.burn && flammable != null) {
            if (level.getGameTime() % 2L == 0L) {
                ParticleUtil.spawnGasFlareSmoke(level, pos.getX() + 1.5D, pos.getY() + 10.75D, pos.getZ() + 1.5D);
            } else {
                ParticleUtil.spawnGasFlareSmoke(level, pos.getX() + 1.125D, pos.getY() + 11.75D, pos.getZ() - 0.5D);
            }
        }
    }

    public HbmFluidTank getTank() {
        return tank;
    }

    public ItemStackHandler getItems() {
        return items;
    }

    public boolean isOn() {
        return on;
    }

    public boolean doesBurn() {
        return burn;
    }

    public int getFluidUsed() {
        return fluidUsed;
    }

    public int getLastOutput() {
        return lastOutput;
    }

    public int getSpeedLevel() {
        return speedLevel;
    }

    public int getEffectLevel() {
        return effectLevel;
    }

    @Override
    public void provideExtraInfo(CompoundTag data) {
        super.provideExtraInfo(data);
        data.putBoolean(CompatEnergyControl.B_ACTIVE, fluidUsed > 0);
        data.putDouble(CompatEnergyControl.D_CONSUMPTION_MB, fluidUsed);
        data.putDouble(CompatEnergyControl.D_OUTPUT_HE, lastOutput);
        data.putBoolean("isOn", on);
        data.putBoolean("doesBurn", burn);
        CompatEnergyControl.putTypedTankInfo(data, CompatEnergyControl.S_GAS_FLARE_FUEL, tank);
    }

    public long getPower() {
        return energy.getPower();
    }

    public long getMaxPower() {
        return energy.getMaxPower();
    }

    public void toggleOn() {
        on = !on;
        onFluidContentsChanged();
    }

    public void toggleBurn() {
        burn = !burn;
        onFluidContentsChanged();
    }

    @Override
    public List<HbmFluidTank> getReceivingTanks() {
        return List.of(tank);
    }

    @Override
    public CompoundTag getFluidSettings() {
        CompoundTag tag = new CompoundTag();
        int[] ids = getFluidIdsToCopy();
        if (ids.length > 0) {
            tag.putIntArray(HbmFluidCopiable.TAG_FLUID_IDS, ids);
        }
        tag.putBoolean("isOn", on);
        tag.putBoolean("doesBurn", burn);
        return tag;
    }

    @Override
    public boolean pasteFluidSettings(CompoundTag tag, int index, @Nullable net.minecraft.world.entity.player.Player player,
            boolean recursive) {
        if (tag == null) {
            return false;
        }
        boolean changed = false;
        java.util.OptionalInt id = HbmFluidCopiable.copiedFluidIdAt(tag, index);
        if (id.isPresent()) {
            tank.setTankType(HbmFluids.fromId(id.getAsInt()));
            changed = true;
        }
        if (tag.contains("isOn")) {
            on = tag.getBoolean("isOn");
            changed = true;
        }
        if (tag.contains("doesBurn")) {
            burn = tag.getBoolean("doesBurn");
            changed = true;
        }
        if (changed) {
            onFluidContentsChanged();
        }
        return changed;
    }

    @Override
    public long transferFluid(FluidType type, int pressure, long amount) {
        long leftover = HbmStandardFluidReceiver.super.transferFluid(type, pressure, amount);
        if (leftover != amount) {
            onFluidContentsChanged();
        }
        return leftover;
    }

    @Override
    public com.hbm.ntm.energy.HbmEnergyReceiver.ConnectionPriority getFluidPriority() {
        return com.hbm.ntm.energy.HbmEnergyReceiver.ConnectionPriority.LOW;
    }

    @Override
    protected boolean shouldSubscribeAsFluidReceiver(FluidType type) {
        return type != HbmFluids.NONE && type == tank.getTankType();
    }

    @Override
    protected boolean shouldRefreshFluidNetworkSubscriptionsEveryTick() {
        // TileEntityMachineGasFlare#updateEntity retried all four remote Fluid
        // Mk2 input ports on every server tick.
        return true;
    }

    @Override
    protected Iterable<FluidPort> getFluidPorts() {
        return FLUID_PORTS;
    }

    @Override
    protected Iterable<EnergyPort> getEnergyPorts() {
        return ENERGY_PORTS;
    }

    @Override
    protected boolean shouldCreateFluidNode() {
        return false;
    }

    @Override
    protected HbmFluidSideMode getFluidSideMode(@Nullable Direction side) {
        return HbmFluidSideMode.INPUT;
    }

    @Override
    protected HbmEnergySideMode getEnergySideMode(@Nullable Direction side) {
        return HbmEnergySideMode.OUTPUT;
    }

    public Component getDisplayName() {
        return customName != null && !customName.isBlank()
                ? Component.literal(customName)
                : Component.translatable("container.gasFlare");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new GasFlareMenu(containerId, inventory, this);
    }

    @Override
    public boolean canReceiveLegacyButton(ServerPlayer player, int value, int id) {
        return (id == CONTROL_VALVE || id == CONTROL_BURN)
                && player.distanceToSqr(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ()) <= 256.0D;
    }

    @Override
    public void handleLegacyButton(ServerPlayer player, int value, int id) {
        if (id == CONTROL_VALVE) {
            toggleOn();
        } else if (id == CONTROL_BURN) {
            toggleBurn();
        }
    }

    private boolean consumeFluid(Level level, BlockPos pos) {
        if (!on || tank.isEmpty() || isTilted()) {
            return false;
        }
        FluidType type = tank.getTankType();
        FlammableFluidTrait flammable = type.getTrait(FlammableFluidTrait.class);
        if (!burn || flammable == null) {
            if (!type.hasTrait(SimpleFluidTraits.Gaseous.class)
                    && !type.hasTrait(SimpleFluidTraits.GaseousAtRoomTemperature.class)) {
                return false;
            }
            int eject = Math.min(maxVent(), tank.getFill());
            if (eject <= 0) {
                return false;
            }
            tank.drain(eject, false);
            HbmFluidReleaseEffects.applyLegacyTraitRelease(level, pos, type, eject, FluidReleaseType.SPILL);
            if (level.getGameTime() % 5L == 0L) {
                HbmFluidReleaseEffects.applyLegacyPollutingRelease(level, pos, type, FluidReleaseType.SPILL,
                        eject * 5.0F);
            }
            fluidUsed = eject;
            if (level.getGameTime() % 7L == 0L) {
                LegacySoundPlayer.playSoundEffect(level, pos.getX(), pos.getY() + 11.0D, pos.getZ(),
                        "random.fizz", SoundSource.BLOCKS, getVolume(1.5F), 0.5F);
            }
            return true;
        }

        int eject = Math.min(maxBurn(), tank.getFill());
        if (eject <= 0) {
            return false;
        }
        tank.drain(eject, false);
        if (level.getGameTime() % 5L == 0L) {
            HbmFluidReleaseEffects.applyLegacyPollutingRelease(level, pos, type, FluidReleaseType.BURN,
                    eject * 5.0F);
        }
        long powerProduced = flammable.getHeatEnergyPerBucket() * eject / 1_000L;
        int penalty = type.hasTrait(SimpleFluidTraits.Gaseous.class)
                || type.hasTrait(SimpleFluidTraits.GaseousAtRoomTemperature.class) ? 5 : 10;
        powerProduced /= penalty;
        powerProduced += powerProduced * effectLevel / 3L;
        lastOutput = (int) powerProduced;
        if (powerProduced > 0L) {
            energy.setPower(Math.min(MAX_POWER, energy.getPower() + powerProduced));
        }
        fluidUsed = eject;
        ParticleUtil.spawnGasFlareBurnFlame(level, pos);
        burnEntities(level, pos);
        if (level.getGameTime() % 3L == 0L) {
            LegacySoundPlayer.playSoundEffect(level, pos.getX(), pos.getY() + 11.0D, pos.getZ(),
                    "hbm:weapon.flamethrowerShoot", SoundSource.BLOCKS, getVolume(1.5F), 0.75F);
        }
        return true;
    }

    private boolean syncTiltedBlockState(Level level, boolean tilted) {
        BlockState state = getBlockState();
        if (!state.hasProperty(GasFlareBlock.TILTED) || state.getValue(GasFlareBlock.TILTED) == tilted) {
            return false;
        }
        level.setBlock(worldPosition, state.setValue(GasFlareBlock.TILTED, tilted), Block.UPDATE_CLIENTS);
        return true;
    }

    private boolean checkTiltAgainstFoundation(Level level) {
        if (!HbmCommonConfig.machineGravityEnabled() || getFloorCount() <= 0) {
            tiltBlocksChecked = 0;
            tiltBlocksValid = 0;
            return setTiltedState(level, false);
        }
        if ((level.getGameTime() + blockIdentity(worldPosition)) % 20L != 0L) {
            return false;
        }
        boolean changed = false;
        if (tiltBlocksChecked >= getFloorCount()) {
            changed = setTiltedState(level, tiltBlocksValid < tiltBlocksChecked * 0.95D);
            tiltBlocksChecked = 0;
            tiltBlocksValid = 0;
        }
        changed = syncTiltedBlockState(level, isTilted()) || changed;

        BlockPos floor = getFloorPosFromIndex(tiltBlocksChecked);
        tiltBlocksChecked++;
        if (isValidStandardFoundation(level, floor)) {
            tiltBlocksValid++;
        }
        return changed;
    }

    private boolean setTiltedState(Level level, boolean tilted) {
        if (isTilted() == tilted) {
            return syncTiltedBlockState(level, tilted);
        }
        if (tilted) {
            level.playSound(null, worldPosition, ModSounds.BLOCK_METAL_IMPACT.get(),
                    SoundSource.BLOCKS, 3.0F, 1.0F);
        }
        setTilted(tilted);
        setChanged();
        if (!syncTiltedBlockState(level, tilted)) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
        return true;
    }

    /**
     * Preserves TileEntityMachineGasFlare's public 1.7.10 floor sampler.
     * The four samples are the corners at y-1 of the standard 3x3 footprint.
     */
    public int getFloorCount() {
        return FLOOR_COUNT;
    }

    public BlockPos getFloorPosFromIndex(int index) {
        if (index < 0 || index >= FLOOR_COUNT) {
            throw new IndexOutOfBoundsException("gas flare floor sample " + index);
        }
        return new BlockPos(
                worldPosition.getX() - 1 + (index / 2) * 2,
                worldPosition.getY() - 1,
                worldPosition.getZ() - 1 + (index % 2) * 2);
    }

    private static int blockIdentity(BlockPos pos) {
        return (pos.getY() + pos.getZ() * 27_644_437) * 27_644_437 + pos.getX();
    }

    private static boolean isValidStandardFoundation(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.isFaceSturdy(level, pos, Direction.UP)
                && !state.is(BlockTags.SAND)
                && !state.is(ModBlocks.legacyBlock("dirt_dead").get())
                && !state.is(ModBlocks.legacyBlock("dirt_oily").get())
                && !state.is(ModBlocks.legacyBlock("stone_cracked").get());
    }

    private int maxVent() {
        return BASE_MAX_VENT + BASE_MAX_VENT * speedLevel;
    }

    private int maxBurn() {
        return BASE_MAX_BURN + BASE_MAX_BURN * speedLevel;
    }

    private void burnEntities(Level level, BlockPos pos) {
        AABB box = new AABB(pos.getX() - 1.0D, pos.getY() + 12.0D, pos.getZ() - 2.0D,
                pos.getX() + 2.0D, pos.getY() + 17.0D, pos.getZ() + 2.0D);
        for (Entity entity : level.getEntities(null, box)) {
            entity.setSecondsOnFire(5);
            EntityDamageUtil.attackEntityFromNt(entity, level.damageSources().onFire(), 5.0F);
        }
    }

    private boolean updateUpgrades() {
        int oldSpeed = speedLevel;
        int oldEffect = effectLevel;
        LegacyMachineUpgradeManager.Levels levels =
                upgradeSlotCache.get(items, SLOT_UPGRADE_SPEED, SLOT_UPGRADE_EFFECT, VALID_UPGRADES);
        speedLevel = Math.min(levels.getLevel(UpgradeType.SPEED), 3);
        effectLevel = Math.min(levels.getLevel(UpgradeType.EFFECT), 3);
        return oldSpeed != speedLevel || oldEffect != effectLevel;
    }

    private boolean setTankTypeFromIdentifierSlot() {
        return setFluidTankTypeFromIdentifierSlot(items, SLOT_IDENTIFIER, tank);
    }

    @Override
    protected void onFluidContentsChanged() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        HbmInventoryMenuHelper.saveLegacyItemsToTag(tag, items);
        if (customName != null && !customName.isBlank()) {
            tag.putString(TAG_CUSTOM_NAME, customName);
        }
        tag.putLong("powerTime", energy.getPower());
        tank.writeToNbt(tag, "gas");
        tag.putBoolean("isOn", on);
        tag.putBoolean("doesBurn", burn);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (!tag.contains("Energy") && tag.contains("powerTime")) {
            energy.setPower(tag.getLong("powerTime"));
        }
        if (!tag.contains("hbm_fluids") && hasTankTag(tag, "gas")) {
            tank.readFromNbt(tag, "gas");
        }
        loadInventory(tag);
        upgradeSlotCache.invalidate();
        customName = tag.contains(TAG_CUSTOM_NAME, Tag.TAG_STRING) ? tag.getString(TAG_CUSTOM_NAME) : null;
        on = tag.getBoolean("isOn");
        burn = tag.getBoolean("doesBurn");
        fluidUsed = 0;
        lastOutput = 0;
        speedLevel = 0;
        effectLevel = 0;
    }

    @Override
    public CompoundTag getUpdateTag() {
        return getClientSyncTag();
    }

    @Override
    public CompoundTag getClientSyncTag() {
        CompoundTag tag = super.getClientSyncTag();
        // TileEntityMachineGasFlare#serialize included valve/burn state with
        // its power and gas tank; the extra two counters back the modern UI.
        tag.putBoolean("isOn", on);
        tag.putBoolean("doesBurn", burn);
        tag.putInt("fluidUsed", fluidUsed);
        tag.putInt("output", lastOutput);
        return tag;
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        super.handleClientSyncTag(tag);
        if (tag.contains("isOn")) {
            on = tag.getBoolean("isOn");
        }
        if (tag.contains("doesBurn")) {
            burn = tag.getBoolean("doesBurn");
        }
        if (tag.contains("fluidUsed")) {
            fluidUsed = Math.max(0, tag.getInt("fluidUsed"));
        }
        if (tag.contains("output")) {
            lastOutput = Math.max(0, tag.getInt("output"));
        }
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
        externalItemHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> new EmptyExternalItemHandler(items));
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        itemHandler.invalidate();
        externalItemHandler.invalidate();
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.ITEM_HANDLER) {
            return side == null ? itemHandler.cast() : externalItemHandler.cast();
        }
        return super.getCapability(capability, side);
    }

    public List<ItemStack> getDrops() {
        return HbmInventoryMenuHelper.clearToDrops(items);
    }

    private void loadInventory(CompoundTag tag) {
        if (tag.contains(TAG_INVENTORY, Tag.TAG_LIST)) {
            HbmInventoryMenuHelper.loadLegacyOrForgeItems(tag, items);
        } else if (tag.contains(TAG_INVENTORY, Tag.TAG_COMPOUND)) {
            HbmInventoryMenuHelper.loadLegacyOrForgeItemsCompound(tag, TAG_INVENTORY, items);
        } else if (tag.contains(TAG_MODERN_INVENTORY, Tag.TAG_COMPOUND)) {
            HbmInventoryMenuHelper.loadLegacyOrForgeItemsCompound(tag, TAG_MODERN_INVENTORY, items);
        } else {
            HbmInventoryMenuHelper.loadLegacyOrForgeItems(tag, items);
        }
    }

    private static boolean hasTankTag(CompoundTag tag, String key) {
        return tag.contains(key) || tag.contains(key + "_type") || tag.contains(key + "_type_id");
    }

    private static final class EmptyExternalItemHandler implements IItemHandler {
        @SuppressWarnings("unused")
        private final IItemHandlerModifiable items;

        private EmptyExternalItemHandler(IItemHandlerModifiable items) {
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

    @Override
    public java.util.Map<UpgradeType, Integer> getValidUpgrades() {
        return VALID_UPGRADES;
    }
}
