package com.hbm.ntm.blockentity;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.SemiconductorMachineBlock;
import com.hbm.ntm.block.SemiconductorMachineKind;
import com.hbm.ntm.cleanroom.CleanroomEnvironment;
import com.hbm.ntm.cleanroom.CleanroomRecipeRules;
import com.hbm.ntm.config.SemiconductorMachineConfig;
import com.hbm.ntm.energy.*;
import com.hbm.ntm.fluid.*;
import com.hbm.ntm.multiblock.LegacyProxyDelegateProvider;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.sound.SemiconductorSound;
import com.hbm.ntm.recipe.GenericMachineRecipe.Machine;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import com.hbm.ntm.util.MachineFluidCapability;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/** Shared semiconductor machine storage, cleanroom processing and independent water filtration. */
public final class SemiconductorMachineBlockEntity extends HbmEnergyNetworkBlockEntity implements MenuProvider,
        HbmEnergyReceiver, HbmStandardFluidTransceiver, HbmFluidConnector, LegacyProxyDelegateProvider {
    public static final int INPUT_SLOT = 0;
    public static final int FIRST_OUTPUT_SLOT = 1;
    public static final int OUTPUT_SLOT_COUNT = 9;
    private final SemiconductorAnimation animation;
    private final SemiconductorCycle cycle;
    private final UltrapureWaterProcess filtration;
    private boolean filterLocked;
    private boolean filtering;
    private Object audioLoop;
    private boolean chunkUnavailable;
    private boolean capabilitiesAvailable = true;
    private final SemiconductorSync displaySync;
    private final ItemStackHandler items;
    private final List<HbmFluidTank> tanks;
    private final List<HbmFluidTank> receivingTanks;
    private final SemiconductorFluidInputs feeds;
    private final List<HbmFluidTank> sendingTanks;
    private final HbmFluidPortSubscriptionTracker fluidSubscriptions = new HbmFluidPortSubscriptionTracker();
    private final Map<BlockPos, UniversalPort> ports = new LinkedHashMap<>();
    private BlockState portState;
    private List<HbmEnergyUtil.EnergyPort> energyPorts = List.of();
    private List<HbmFluidUtil.FluidPort> fluidPorts = List.of();
    private LazyOptional<IItemHandler> itemCapability = com.hbm.ntm.util.MachineItemCapability.create(AutomationItems::new);
    private final MachineFluidCapability fluidCapability =
            new MachineFluidCapability(this::isEnergyLoaded, this::createFluidAdapter);
    private LazyOptional<net.minecraftforge.energy.IEnergyStorage> energyCapability = com.hbm.ntm.util.MachineCapabilityLease.create(live ->
            new ForgeEnergyAdapter(this, true, false, live));

    public SemiconductorMachineBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SEMICONDUCTOR_MACHINE.get(), pos, state,
                new HbmEnergyStorage(SemiconductorMachineConfig.energyCapacity(kind(state)), Long.MAX_VALUE, 0));
        animation = new SemiconductorAnimation(kind().cycleMillis());
        items = new ItemStackHandler(kind().inventorySize()) {
            @Override public boolean isItemValid(int slot, ItemStack stack) {
                if (stack.isEmpty() || isRecipeSlotLocked(slot)) return false;
                if (slot == kind().batterySlot()) return HbmInventoryMenuHelper.isBatteryLike(stack);
                if (kind() == SemiconductorMachineKind.SILICON_CRYSTAL_GROWER)
                    return slot >= 0 && slot < 4 && SemiconductorItemInputs.material(stack);
                if (slot != INPUT_SLOT) return false;
                return switch (kind()) {
                    case WAFER_SAW -> SemiconductorItemInputs.monocrystal(stack);
                    case WAFER_DICER -> SemiconductorItemInputs.patterned(stack);
                    case ULTRAPURE_WATER_MACHINE -> SemiconductorItemInputs.filter(stack);
                    default -> false;
                };
            }
            @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
                return isRecipeSlotLocked(slot) ? ItemStack.EMPTY : super.extractItem(slot, amount, simulate);
            }
            @Override protected void onContentsChanged(int slot) {
                if (cycle != null) cycle.inventoryChanged(slot);
                setChanged();
            }
        };
        int capacity = SemiconductorMachineConfig.tankCapacity(kind());
        tanks = switch (kind()) {
            case SILICON_CRYSTAL_GROWER -> List.of(new HbmFluidTank(HbmFluids.XENON, capacity));
            case ULTRAPURE_WATER_MACHINE -> List.of(new HbmFluidTank(HbmFluids.WATER, capacity),
                    new HbmFluidTank(HbmFluids.BRINE, capacity), new HbmFluidTank(HbmFluids.ULTRAPURE_WATER, capacity));
            default -> List.of(new HbmFluidTank(HbmFluids.ULTRAPURE_WATER, capacity));
        };
        receivingTanks = List.of(tanks.get(0));
        feeds = new SemiconductorFluidInputs(receivingTanks);
        displaySync = new SemiconductorSync(tanks.size(), items.getSlots());
        sendingTanks = kind() == SemiconductorMachineKind.ULTRAPURE_WATER_MACHINE ? tanks.subList(1, 3) : List.of();
        filtration = kind() == SemiconductorMachineKind.ULTRAPURE_WATER_MACHINE ? new UltrapureWaterProcess(this) : null;
        cycle = filtration == null ? new SemiconductorCycle(this, Machine.valueOf(kind().name()), items, tanks, feeds) : null;
    }

    private static SemiconductorMachineKind kind(BlockState state) {
        return ((SemiconductorMachineBlock) state.getBlock()).kind();
    }
    public SemiconductorMachineKind kind() { return kind(getBlockState()); }
    public int batterySlot() { return kind().batterySlot(); }
    public ItemStackHandler inventory() { return items; }

    @Override public void onLoad() {
        super.onLoad();
        chunkUnavailable = false;
        if (level != null && !level.isClientSide) {
            animation.sample(level.getGameTime());
            refreshStorageLimits();
            if (cycle != null) cycle.refreshInputs(null);
        }
    }
    private void refreshStorageLimits() {
        long capacity = SemiconductorMachineConfig.energyCapacity(kind());
        boolean changed = energy.getMaxPower() != capacity;
        energy.setMaxPower(capacity);
        int tankCapacity = SemiconductorMachineConfig.tankCapacity(kind());
        for (HbmFluidTank tank : tanks) {
            int target = Math.max(tankCapacity, tank.getFill());
            if (tank.getMaxFill() != target) {
                tank.changeTankSize(target);
                changed = true;
            }
        }
        if (changed) setChanged();
    }
    public void tick() {
        if (!(level instanceof net.minecraft.server.level.ServerLevel server) || !isEnergyLoaded()) return;
        refreshStorageLimits();
        HbmEnergyNetworkBlockEntity.serverTick(level, worldPosition, getBlockState(), this);
        if (batterySlot() >= 0 && HbmEnergyUtil.chargeStorageFromItem(items.getStackInSlot(batterySlot()), energy, getMaxPower()) > 0)
            setChanged();
        boolean urgent;
        if (filtration != null) {
            if (feeds.retryEmpty()) setChanged();
            boolean changed = filtration.tick(server);
            urgent = filterLocked != filtration.active() || filtering != filtration.working();
            filtering = filtration.working();
            filterLocked = filtration.active();
            if (changed) animation.progress(filtration.progress());
        } else {
            var step = cycle.tick(server, null);
            urgent = animation.advance(cycle, step, server.getGameTime());
            if (urgent || step == SemiconductorCycle.Step.IDLE && animation.playing()) setChanged();
        }
        ensurePorts();
        if (Math.floorMod(level.getGameTime() + worldPosition.hashCode(), 20) == 0) {
            fluidSubscriptions.refreshReceiverNoReport(level, worldPosition, fluidPorts, getFillableTanks(), this);
            if (!sendingTanks.isEmpty())
                fluidSubscriptions.refreshProviderNoReport(level, worldPosition, fluidPorts, sendingTanks, this);
        }
        if (displaySync.due(this, tanks, items, urgent, animation.playing() || filtering)) sync();
    }
    public SemiconductorSound workingSound() {
        if (filtration != null) return filtering ? SemiconductorSound.FILTRATION : SemiconductorSound.SILENT;
        if (!animation.active() || !animation.playing()) return SemiconductorSound.SILENT;
        int sourceFrame = 1 + (int) (animationMillis(0) * 24 / 1000);
        return SemiconductorSound.forFrame(kind(), sourceFrame);
    }
    public void clientTick() {
        if (level == null || !level.isClientSide) return;
        var sound = isEnergyLoaded() ? workingSound() : SemiconductorSound.SILENT;
        if (sound == SemiconductorSound.SILENT && audioLoop == null) return;
        var kind = kind();
        audioLoop = sound.update(audioLoop, this, getBlockState().getValue(SemiconductorMachineBlock.FACING),
                kind.width() * .5, kind.height() * .5, kind.depth() * .5);
    }
    public boolean hasRecipeCycle() { return filterLocked || animation.active(); }
    public boolean isRecipeSlotLocked(int slot) { return filterLocked && slot == 0 || animation.locked(slot); }
    public boolean isAnimationPlaying() { return animation.playing(); }
    public void toggleAnimation() {
        if (level == null || level.isClientSide || filtration != null || !animation.preview(false)) return;
        setChanged(); sync();
    }
    public void startRecipeAnimation() {
        if (level == null || level.isClientSide || filterLocked || !animation.preview(true)) return;
        setChanged(); sync();
    }
    public double getRecipeProgress() { return animation.progress(); }
    public void setRecipeProgress(double progress) {
        if (level == null || level.isClientSide || filterLocked || !animation.progress(progress)) return;
        setChanged(); sync();
    }
    public double animationMillis(float partialTick) { return animation.millis(level, partialTick); }
    public boolean needsCleanroomIndicator() { return cycle != null && cycle.needsCleanroomIndicator(); }
    public CleanroomEnvironment.Sample cleanroomEnvironment() { return CleanroomEnvironment.at(level, worldPosition); }
    public boolean permitsRecipeEnvironment(Recipe<?> recipe) { return isEnergyLoaded() && CleanroomRecipeRules.permits(this, recipe); }
    @Override public AABB getRenderBoundingBox() {
        return kind().renderBounds(getBlockState().getValue(SemiconductorMachineBlock.FACING)).move(worldPosition);
    }

    private void ensurePorts() {
        if (portState == getBlockState()) return;
        ports.clear();
        List<HbmEnergyUtil.EnergyPort> electricity = new ArrayList<>();
        List<HbmFluidUtil.FluidPort> fluids = new ArrayList<>();
        Direction facing = getBlockState().getValue(SemiconductorMachineBlock.FACING);
        for (var source : kind().ports()) {
            BlockPos cell = SemiconductorMachineBlock.rotateOffset(source.cell(), facing);
            Direction outward = rotateDirection(source.outward(), facing);
            ports.put(cell, new UniversalPort(outward));
            electricity.add(new HbmEnergyUtil.EnergyPort(cell.relative(outward), outward));
            fluids.add(new HbmFluidUtil.FluidPort(cell.relative(outward), outward));
        }
        energyPorts = List.copyOf(electricity);
        fluidPorts = List.copyOf(fluids);
        portState = getBlockState();
    }
    private static Direction rotateDirection(Direction local, Direction facing) {
        BlockPos rotated = SemiconductorMachineBlock.rotateOffset(new BlockPos(local.getStepX(), 0, local.getStepZ()), facing);
        return Direction.fromDelta(rotated.getX(), 0, rotated.getZ());
    }
    @Override protected Iterable<HbmEnergyUtil.EnergyPort> getEnergyPorts() { ensurePorts(); return energyPorts; }
    @Override protected boolean shouldUseRemotePortEnergyNode() { return true; }
    @Override protected boolean shouldSubscribeAsReceiver() { return true; }
    @Override protected HbmEnergyReceiver getNetworkEnergyReceiver() { return this; }
    @Override protected HbmEnergySideMode getEnergySideMode(@Nullable Direction side) {
        ensurePorts();
        UniversalPort core = ports.get(BlockPos.ZERO);
        return core != null && core.matches(side) ? HbmEnergySideMode.INPUT : HbmEnergySideMode.NONE;
    }
    @Override public boolean isEnergyLoaded() { return super.isEnergyLoaded() && !chunkUnavailable && capabilitiesAvailable; }
    @Override public void setPower(long power) {
        long before = getPower(); super.setPower(power); if (before != getPower()) setChanged();
    }
    @Override public long transferPower(long amount) {
        if (!isEnergyLoaded()) return amount;
        long remainder = energy.transferPower(amount);
        if (remainder != amount) setChanged();
        return remainder;
    }
    @Override public long getReceiverSpeed() { return energy.getReceiverSpeed(); }
    @Override public List<HbmFluidTank> getAllTanks() { return tanks; }
    @Override public List<HbmFluidTank> getReceivingTanks() { return receivingTanks; }
    @Override public List<HbmFluidTank> getFillableTanks() { return isEnergyLoaded() ? feeds.fillable() : List.of(); }
    @Override public List<HbmFluidTank> getSendingTanks() { return sendingTanks; }
    @Override public long getDemand(FluidType type, int pressure) {
        return isEnergyLoaded() ? HbmStandardFluidTransceiver.super.getDemand(type, pressure) : 0;
    }
    @Override public long getFluidAvailable(FluidType type, int pressure) {
        return isEnergyLoaded() ? HbmStandardFluidTransceiver.super.getFluidAvailable(type, pressure) : 0;
    }
    @Override public long transferFluid(FluidType type, int pressure, long amount) {
        if (!isEnergyLoaded()) return amount;
        long remainder = HbmStandardFluidTransceiver.super.transferFluid(type, pressure, amount);
        if (remainder != amount) setChanged();
        return remainder;
    }
    @Override public HbmFluidTankSet.TankTransferReport transferFluidReport(FluidType type, int pressure, long amount) {
        var report = HbmStandardFluidTransceiver.super.transferFluidReport(type, pressure, amount);
        if (report.moved()) setChanged();
        return report;
    }
    @Override public void useUpFluid(FluidType type, int pressure, long amount) {
        if (!isEnergyLoaded()) return;
        HbmStandardFluidTransceiver.super.useUpFluid(type, pressure, amount);
        if (amount > 0) setChanged();
    }
    @Override public boolean canConnectFluid(FluidType type, Direction side) {
        ensurePorts();
        UniversalPort core = ports.get(BlockPos.ZERO);
        return core != null && core.canConnectFluid(type, side);
    }
    @Override public ICapabilityProvider getLegacyProxyDelegate(BlockPos proxyPos) {
        ensurePorts();
        UniversalPort port = ports.get(proxyPos.subtract(worldPosition));
        return port == null ? NO_CAPABILITIES : port;
    }
    private static final ICapabilityProvider NO_CAPABILITIES = new ICapabilityProvider() {
        @Override public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) { return LazyOptional.empty(); }
    };
    @Override public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
        ensurePorts();
        UniversalPort core = ports.get(BlockPos.ZERO);
        return core != null ? core.getCapability(capability, side) : LazyOptional.empty();
    }
    private <T> LazyOptional<T> portCapability(Capability<T> capability) {
        if (!isEnergyLoaded()) return LazyOptional.empty();
        if (capability == ForgeCapabilities.ENERGY) return energyCapability.cast();
        if (capability == ForgeCapabilities.ITEM_HANDLER && items.getSlots() > 0) return itemCapability.cast();
        if (capability == ForgeCapabilities.FLUID_HANDLER && !tanks.isEmpty()) return fluidCapability.view().cast();
        return LazyOptional.empty();
    }
    private IFluidHandler createFluidAdapter(BooleanSupplier available) {
        return new ForgeFluidHandlerAdapter(receivingTanks, sendingTanks, 0, true, !sendingTanks.isEmpty(), this::setChanged) {
            @Override protected boolean canFillNow() { return available.getAsBoolean() && super.canFillNow(); }
            @Override protected boolean canFillTank(HbmFluidTank tank, FluidType type, int pressure) {
                return feeds.fillable().contains(tank) && super.canFillTank(tank, type, pressure);
            }
            @Override protected boolean canDrainNow() { return available.getAsBoolean() && super.canDrainNow(); }
        };
    }

    @Override public Component getDisplayName() { return Component.translatable("block." + HbmNtm.MOD_ID + "." + kind().id()); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return kind().hasMenu() ? new com.hbm.ntm.menu.SemiconductorMachineMenu(id, inventory, this) : null;
    }
    public void dropInventory() {
        if (level == null || level.isClientSide) return;
        if (cycle != null) cycle.drop();
        for (int slot = 0; slot < items.getSlots(); slot++) {
            HbmInventoryMenuHelper.dropStack(level, worldPosition, items.getStackInSlot(slot));
            items.setStackInSlot(slot, ItemStack.EMPTY);
        }
    }
    private void sync() {
        if (level == null || level.isClientSide) return;
        animation.sample(level.getGameTime());
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }
    private void writeStorage(CompoundTag tag) {
        animation.write(tag);
        if (filtration != null) tag.putBoolean("FilterLocked", filterLocked);
        tag.put("Inventory", items.serializeNBT());
        for (int i = 0; i < tanks.size(); i++) tanks.get(i).writeToNbt(tag, "Tank" + i);
    }
    private void readStorage(CompoundTag tag, boolean client) {
        animation.read(tag);
        filterLocked = filtration != null && tag.getBoolean("FilterLocked");
        filtering = client && filtration != null && tag.getBoolean("Filtering");
        CompoundTag inventory = tag.getCompound("Inventory").copy();
        inventory.putInt("Size", kind().inventorySize());
        items.deserializeNBT(inventory);
        for (int i = 0; i < tanks.size(); i++) {
            HbmFluidTank tank = tanks.get(i);
            tank.readFromNbt(tag, "Tank" + i);
            if (!client && i > 0 && tank.getFill() == 0) {
                tank.setTankType(i == 1 ? HbmFluids.BRINE : HbmFluids.ULTRAPURE_WATER);
                tank.withPressure(0);
            }
            if (!client) tank.changeTankSize(Math.max(tank.getFill(), SemiconductorMachineConfig.tankCapacity(kind())));
        }
    }
    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        writeStorage(tag);
        if (filtration != null) filtration.save(tag);
        else cycle.save(tag);
    }
    @Override public void load(CompoundTag tag) {
        energy.setMaxPower(SemiconductorMachineConfig.energyCapacity(kind()));
        super.load(tag);
        readStorage(tag, false);
        displaySync.invalidate();
        if (filtration != null) {
            feeds.apply();
            filtration.load(tag);
            filterLocked = filtration.active();
            if (filterLocked) animation.progress(filtration.progress());
        } else {
            cycle.load(tag);
            cycle.refreshInputs(null);
            animation.restore(cycle, false);
        }
    }
    @Override public CompoundTag getClientSyncTag() {
        CompoundTag tag = super.getClientSyncTag();
        tag.putLong("EnergyCapacity", getMaxPower());
        if (filtration != null) tag.putBoolean("Filtering", filtering);
        writeStorage(tag);
        return tag;
    }
    @Override public void handleClientSyncTag(CompoundTag tag) {
        if (tag.contains("EnergyCapacity")) energy.setMaxPower(Math.max(1, tag.getLong("EnergyCapacity")));
        super.handleClientSyncTag(tag);
        readStorage(tag, true);
    }
    @Override public void invalidateCaps() {
        capabilitiesAvailable = false;
        itemCapability.invalidate(); fluidCapability.invalidate(); energyCapability.invalidate();
        super.invalidateCaps();
    }
    @Override public void reviveCaps() {
        super.reviveCaps();
        capabilitiesAvailable = true;
        itemCapability = com.hbm.ntm.util.MachineItemCapability.create(AutomationItems::new);
        fluidCapability.revive();
        energyCapability = com.hbm.ntm.util.MachineCapabilityLease.create(live -> new ForgeEnergyAdapter(this, true, false, live));
    }
    @Override public void setRemoved() {
        if (level != null && !level.isClientSide) fluidSubscriptions.detachAllTracked(level, worldPosition, this, this);
        super.setRemoved();
    }
    @Override public void onChunkUnloaded() {
        chunkUnavailable = true;
        if (level != null && !level.isClientSide) fluidSubscriptions.detachAllTracked(level, worldPosition, this, this);
        super.onChunkUnloaded();
    }

    /** All non-battery slots, preserving input predicates and output-only protection. */
    private final class AutomationItems implements IItemHandler {
        private int check(int slot) {
            if (slot < 0 || slot >= getSlots()) throw new IllegalArgumentException("Invalid machine slot " + slot);
            return slot;
        }
        @Override public int getSlots() { return Math.max(0, items.getSlots() - 1); }
        @Override public ItemStack getStackInSlot(int slot) { return items.getStackInSlot(check(slot)); }
        @Override public int getSlotLimit(int slot) { return items.getSlotLimit(check(slot)); }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return isEnergyLoaded() && items.isItemValid(check(slot), stack); }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return isEnergyLoaded() ? items.insertItem(check(slot), stack, simulate) : stack;
        }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return isEnergyLoaded() ? items.extractItem(check(slot), amount, simulate) : ItemStack.EMPTY;
        }
    }

    /** Only real model couplings delegate capabilities. Ordinary dummy housing cannot act as a port. */
    private final class UniversalPort implements ICapabilityProvider, HbmEnergyReceiver, HbmLoadedEnergy,
            HbmStandardFluidTransceiver, HbmFluidConnector {
        private final Direction outward;
        private UniversalPort(Direction outward) { this.outward = outward; }
        private boolean matches(@Nullable Direction side) { return side == null || side == outward; }
        @Override public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
            return matches(side) ? portCapability(capability) : LazyOptional.empty();
        }
        @Override public boolean isEnergyLoaded() { return SemiconductorMachineBlockEntity.this.isEnergyLoaded(); }
        @Override public boolean canConnectEnergy(Direction side) { return isEnergyLoaded() && matches(side); }
        @Override public long getPower() { return SemiconductorMachineBlockEntity.this.getPower(); }
        @Override public long getMaxPower() { return SemiconductorMachineBlockEntity.this.getMaxPower(); }
        @Override public void setPower(long amount) { if (isEnergyLoaded()) SemiconductorMachineBlockEntity.this.setPower(amount); }
        @Override public long transferPower(long amount) { return SemiconductorMachineBlockEntity.this.transferPower(amount); }
        @Override public long getReceiverSpeed() { return SemiconductorMachineBlockEntity.this.getReceiverSpeed(); }
        @Override public List<HbmFluidTank> getAllTanks() { return tanks; }
        @Override public List<HbmFluidTank> getReceivingTanks() { return receivingTanks; }
        @Override public List<HbmFluidTank> getFillableTanks() { return SemiconductorMachineBlockEntity.this.getFillableTanks(); }
        @Override public List<HbmFluidTank> getSendingTanks() { return sendingTanks; }
        @Override public long getDemand(FluidType type, int pressure) { return SemiconductorMachineBlockEntity.this.getDemand(type, pressure); }
        @Override public long getFluidAvailable(FluidType type, int pressure) { return SemiconductorMachineBlockEntity.this.getFluidAvailable(type, pressure); }
        @Override public long transferFluid(FluidType type, int pressure, long amount) { return SemiconductorMachineBlockEntity.this.transferFluid(type, pressure, amount); }
        @Override public HbmFluidTankSet.TankTransferReport transferFluidReport(FluidType type, int pressure, long amount) {
            return SemiconductorMachineBlockEntity.this.transferFluidReport(type, pressure, amount);
        }
        @Override public void useUpFluid(FluidType type, int pressure, long amount) { SemiconductorMachineBlockEntity.this.useUpFluid(type, pressure, amount); }
        @Override public boolean canConnectFluid(FluidType type, Direction side) {
            if (!isEnergyLoaded() || !matches(side)) return false;
            for (var tank : feeds.fillable()) if (tank.getTankType() == type) return true;
            for (var tank : sendingTanks) if (tank.getTankType() == type) return true;
            return false;
        }
    }
}
