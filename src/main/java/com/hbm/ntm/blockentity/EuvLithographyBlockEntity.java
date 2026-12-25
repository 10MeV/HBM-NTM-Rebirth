package com.hbm.ntm.blockentity;

import com.hbm.ntm.block.EuvLithographyBlock;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.sound.SemiconductorSound;
import com.hbm.ntm.config.EuvLithographyConfig;
import com.hbm.ntm.energy.HbmEnergySideMode;
import com.hbm.ntm.energy.HbmEnergyStorage;
import com.hbm.ntm.energy.HbmEnergyUtil;
import com.hbm.ntm.fluid.*;
import com.hbm.ntm.multiblock.LegacyProxyDelegateProvider;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import com.hbm.ntm.util.MachineFluidCapability;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.MenuProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.server.level.ServerPlayer;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.recipe.GenericMachineRecipeSelector;
import com.hbm.ntm.recipe.GenericMachineRecipeRuntime;
import org.jetbrains.annotations.Nullable;

/** The selector chooses the next batch. Only server-side work advances the production clock. */
public final class EuvLithographyBlockEntity extends HbmEnergyNetworkBlockEntity
        implements HbmStandardFluidReceiver, HbmFluidConnector, LegacyProxyDelegateProvider, MenuProvider,
        com.hbm.ntm.energy.HbmEnergyReceiver {
    public static final int CYCLE_MS = 90_000;
    private final SemiconductorAnimation animation = new SemiconductorAnimation(CYCLE_MS);
    private final SemiconductorCycle cycle;
    private Object alarmLoop;
    private long alarmStart = Long.MIN_VALUE;
    public static final int BATTERY_SLOT = 10;
    public static final int LIGHT_SOURCE_SLOT = 0;
    public static final int OUTPUT_SLOT = 1;
    public static final int WAFER_INPUT_SLOT = 2;
    public static final long BASE_ENERGY_CAPACITY = 4_000_000L;
    private final ItemStackHandler items = new ItemStackHandler(11) {
        @Override public boolean isItemValid(int slot, ItemStack stack) {
            if (stack.isEmpty() || isRecipeSlotLocked(slot)) return false;
            if (slot == LIGHT_SOURCE_SLOT) return isLightSource(stack);
            if (slot == OUTPUT_SLOT) return false;
            if (slot == WAFER_INPUT_SLOT) return isWaferInput(stack);
            if (slot == BATTERY_SLOT) return HbmInventoryMenuHelper.isBatteryLike(stack);
            return SemiconductorItemInputs.material(stack);
        }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return isRecipeSlotLocked(slot) ? ItemStack.EMPTY : super.extractItem(slot, amount, simulate);
        }
        @Override protected void onContentsChanged(int slot) {
            if (cycle != null) cycle.inventoryChanged(slot);
            if (slot == LIGHT_SOURCE_SLOT && level != null && !level.isClientSide) refreshEnergyCapacity();
            setChanged();
        }
    };
    private final List<HbmFluidTank> tanks = List.of(
            new HbmFluidTank(HbmFluids.ULTRAPURE_WATER, EuvLithographyConfig.tankCapacity()),
            new HbmFluidTank(HbmFluids.PHOTORESIST, EuvLithographyConfig.tankCapacity()));
    private final SemiconductorFluidInputs feeds = new SemiconductorFluidInputs(tanks);
    private final HbmFluidPortSubscriptionTracker fluidSubscriptions = new HbmFluidPortSubscriptionTracker();
    private LazyOptional<IItemHandler> itemCapability = com.hbm.ntm.util.MachineItemCapability.create(UtilityItems::new);
    private final MachineFluidCapability fluidCapability =
            new MachineFluidCapability(this::isEnergyLoaded, this::createFluidAdapter);
    private LazyOptional<net.minecraftforge.energy.IEnergyStorage> energyCapability = com.hbm.ntm.util.MachineCapabilityLease.create(live ->
            new com.hbm.ntm.energy.ForgeEnergyAdapter(this, true, false, live));
    private final ItemPort input = new ItemPort(true);
    private final ItemPort output = new ItemPort(false);
    private final SemiconductorSync displaySync = new SemiconductorSync(tanks.size(), 0);
    private String selection = GenericMachineRecipeRuntime.NULL_RECIPE;
    private boolean legacyOrderPending;
    private boolean chunkUnavailable;
    private boolean capabilitiesAvailable = true;
    private List<HbmEnergyUtil.EnergyPort> cachedEnergyPorts;
    private List<HbmFluidUtil.FluidPort> cachedFluidPorts;
    private BlockState cachedPortState;

    public EuvLithographyBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.EUV_LITHOGRAPHY.get(), pos, state,
                new HbmEnergyStorage(BASE_ENERGY_CAPACITY, Long.MAX_VALUE, 0));
        cycle = new SemiconductorCycle(this, GenericMachineRecipe.Machine.EUV_LITHOGRAPHY, items, tanks, feeds);
    }

    public static boolean isWaferInput(ItemStack stack) { return SemiconductorItemInputs.blank(stack); }
    public static boolean isLightSource(ItemStack stack) { return lightTier(stack) > 0; }
    private static int lightTier(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        for (int tier = 0; tier < ModItems.LITHOGRAPHY_LIGHT_SOURCES.size(); tier++)
            if (stack.is(ModItems.LITHOGRAPHY_LIGHT_SOURCES.get(tier).get())) return tier + 1;
        return 0;
    }

    public boolean hasRequiredLight(GenericMachineRecipe recipe) {
        return lightTier(items.getStackInSlot(LIGHT_SOURCE_SLOT)) >= Math.max(1, recipe.getMinimumLightTier());
    }

    private boolean canSelectMask(String name) {
        if (GenericMachineRecipeSelector.isNullSelection(name)) return true;
        var recipe = GenericMachineRecipeRuntime.findByInternalName(level, GenericMachineRecipe.Machine.EUV_LITHOGRAPHY, name);
        return recipe != null && hasRequiredLight(recipe)
                && GenericMachineRecipeSelector.isAllowedByBlueprint(recipe, ItemStack.EMPTY);
    }

    private void refreshEnergyCapacity() {
        long capacity = switch (lightTier(items.getStackInSlot(LIGHT_SOURCE_SLOT))) {
            case 3 -> 64_000_000L;
            case 2 -> 16_000_000L;
            default -> BASE_ENERGY_CAPACITY;
        };
        if (energy.getMaxPower() != capacity) {
            // Shared storage preserves absolute charge and clamps only excess on a downgrade.
            energy.setMaxPower(capacity);
            setChanged();
        }
    }

    @Override public void onLoad() {
        super.onLoad();
        chunkUnavailable = false;
        if (level != null && !level.isClientSide) {
            if (legacyOrderPending) {
                var original = new CompoundTag();
                for (int i = 0; i < tanks.size(); i++) tanks.get(i).writeToNbt(original, "Tank" + i);
                readTanks(original);
                setChanged();
            }
            animation.sample(level.getGameTime());
            refreshEnergyCapacity();
            resizeTanks();
            cycle.refreshInputs(selection);
        }
    }

    private void resizeTanks() {
        int limit = EuvLithographyConfig.tankCapacity();
        for (var tank : tanks) {
            // A reduced config must not truncate an old save. Do not accept more until below the new limit.
            int capacity = Math.max(limit, tank.getFill());
            if (capacity != tank.getMaxFill()) {
                tank.changeTankSize(capacity);
                setChanged();
            }
        }
    }

    public void tick() {
        if (!(level instanceof net.minecraft.server.level.ServerLevel server) || !isEnergyLoaded()) return;
        refreshEnergyCapacity();
        HbmEnergyNetworkBlockEntity.serverTick(level, worldPosition, getBlockState(), this);
        long charged = HbmEnergyUtil.chargeStorageFromItem(items.getStackInSlot(BATTERY_SLOT), energy, getMaxPower());
        if (charged > 0) setChanged();
        var step = cycle.tick(server, selection);
        boolean urgent = animation.advance(cycle, step, server.getGameTime());
        if (urgent || step == SemiconductorCycle.Step.IDLE && animation.playing()) setChanged();
        if (Math.floorMod(level.getGameTime() + worldPosition.hashCode(), 20) == 0) {
            resizeTanks();
            fluidSubscriptions.refreshReceiverNoReport(level, worldPosition, fluidPorts(), getFillableTanks(), this);
        }
        // This menu synchronizes stacks through its own slots.
        if (displaySync.due(this, tanks, null, urgent, animation.playing())) sync();
    }

    /** The sound pulses only every fourth flash. Use the same clock in the tutorial. */
    public static boolean alarmLampLit(long elapsedTicks) {
        return elapsedTicks >= 0 && elapsedTicks % 20 < 10;
    }

    public boolean isAlarmLampLit() {
        return isInterrupted() && (alarmStart == Long.MIN_VALUE || level == null
                || alarmLampLit(level.getGameTime() - alarmStart));
    }

    /** A client-local clock survives repeated storage updates without retriggering the alarm. */
    public void clientTick() {
        if (level == null || !level.isClientSide) return;
        if (!isInterrupted() || !isEnergyLoaded()) {
            alarmStart = Long.MIN_VALUE;
            if (alarmLoop == null) return;
        } else if (alarmStart == Long.MIN_VALUE) alarmStart = level.getGameTime();
        var sound = alarmStart == Long.MIN_VALUE ? SemiconductorSound.SILENT
                : SemiconductorSound.alarm(level.getGameTime() - alarmStart);
        // Centre of the red StatusLamp mesh on the front face.
        alarmLoop = sound.update(alarmLoop, this, getBlockState().getValue(EuvLithographyBlock.FACING),
                3.6875, 2.0625, .09375);
    }

    public boolean hasRecipeCycle() { return animation.active(); }
    public boolean isRecipeSlotLocked(int slot) { return animation.locked(slot); }
    public boolean isInterrupted() { return animation.interrupted(); }
    public boolean isAnimationPlaying() { return animation.playing(); }

    public void toggleAnimation() {
        if (level == null || level.isClientSide || !animation.preview(false)) return;
        setChanged(); sync();
    }

    /** Existing preview hook cannot clear an alarm or override paid work. */
    public void startRecipeAnimation() {
        if (level == null || level.isClientSide || !isEnergyLoaded() || !animation.preview(true)) return;
        setChanged(); sync();
    }

    public double getRecipeProgress() { return animation.progress(); }
    public void setRecipeProgress(double progress) {
        if (level == null || level.isClientSide || !animation.progress(progress)) return;
        setChanged(); sync();
    }

    private void sync() {
        if (level != null) {
            animation.sample(level.getGameTime());
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public ItemStackHandler inventory() { return items; }
    @Override public boolean isEnergyLoaded() {
        return super.isEnergyLoaded() && !chunkUnavailable && capabilitiesAvailable;
    }
    @Override public void setPower(long power) {
        long before = getPower();
        super.setPower(power);
        if (getPower() != before) setChanged();
    }
    @Override public long transferPower(long amount) {
        if (!isEnergyLoaded()) return amount;
        long rest = energy.transferPower(amount);
        if (rest != amount) setChanged();
        return rest;
    }
    @Override public long getReceiverSpeed() { return energy.getReceiverSpeed(); }
    @Override public List<HbmFluidTank> getAllTanks() { return tanks; }
    @Override public List<HbmFluidTank> getReceivingTanks() { return tanks; }
    @Override public List<HbmFluidTank> getFillableTanks() { return isEnergyLoaded() ? feeds.fillable() : List.of(); }
    @Override public boolean canConnectFluid(FluidType type, Direction side) {
        if (side == null) return false;
        for (var tank : getFillableTanks()) if (tank.getTankType() == type) return true;
        return false;
    }
    @Override protected HbmEnergySideMode getEnergySideMode(@Nullable Direction side) { return HbmEnergySideMode.INPUT; }
    @Override protected boolean shouldSubscribeAsReceiver() { return true; }
    @Override protected com.hbm.ntm.energy.HbmEnergyReceiver getNetworkEnergyReceiver() { return this; }
    @Override protected boolean shouldUseRemotePortEnergyNode() { return true; }
    @Override protected Iterable<HbmEnergyUtil.EnergyPort> getEnergyPorts() {
        if (cachedEnergyPorts != null && cachedPortState == getBlockState()) return cachedEnergyPorts;
        List<HbmEnergyUtil.EnergyPort> result = new ArrayList<>();
        Direction facing = getBlockState().getValue(EuvLithographyBlock.FACING);
        Direction outward = facing.getCounterClockWise();
        for (int y = 0; y < 2; y++) for (int z = 0; z < 3; z++) {
            BlockPos cell = EuvLithographyBlock.rotateOffset(new BlockPos(0, y, z), facing);
            result.add(new HbmEnergyUtil.EnergyPort(cell.relative(outward), outward));
        }
        cachedPortState = getBlockState();
        cachedEnergyPorts = List.copyOf(result);
        cachedFluidPorts = result.stream().map(port -> new HbmFluidUtil.FluidPort(port.offset(), port.direction())).toList();
        return cachedEnergyPorts;
    }
    private List<HbmFluidUtil.FluidPort> fluidPorts() {
        getEnergyPorts();
        return cachedFluidPorts;
    }
    @Override public long transferFluid(FluidType type, int pressure, long amount) {
        if (!isEnergyLoaded()) return amount;
        long rest = HbmStandardFluidReceiver.super.transferFluid(type, pressure, amount);
        if (rest != amount) setChanged();
        return rest;
    }
    @Override public HbmFluidTankSet.TankTransferReport transferFluidReport(FluidType type, int pressure, long amount) {
        var report = HbmStandardFluidReceiver.super.transferFluidReport(type, pressure, amount);
        if (report.moved()) setChanged();
        return report;
    }
    @Override public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
        if (!isRemoved() && isEnergyLoaded()) {
            if (capability == ForgeCapabilities.ITEM_HANDLER) return itemCapability.cast();
            if (capability == ForgeCapabilities.FLUID_HANDLER) return fluidCapability.view().cast();
            if (capability == ForgeCapabilities.ENERGY) return energyCapability.cast();
        }
        if (capability == ForgeCapabilities.ITEM_HANDLER || capability == ForgeCapabilities.FLUID_HANDLER
                || capability == ForgeCapabilities.ENERGY) return LazyOptional.empty();
        return super.getCapability(capability, side);
    }
    @Override public ICapabilityProvider getLegacyProxyDelegate(BlockPos proxyPos) {
        Direction facing = getBlockState().getValue(EuvLithographyBlock.FACING);
        // The right-hand aperture is local x=1; the left-hand aperture is local x=2.
        if (proxyPos.equals(worldPosition.offset(EuvLithographyBlock.rotateOffset(new BlockPos(1, 0, 0), facing)))) return input;
        if (proxyPos.equals(worldPosition.offset(EuvLithographyBlock.rotateOffset(new BlockPos(2, 0, 0), facing)))) return output;
        return this;
    }
    public void dropInventory() {
        if (level == null || level.isClientSide) return;
        cycle.drop();
        for (int slot = 0; slot < items.getSlots(); slot++) {
            HbmInventoryMenuHelper.dropStack(level, worldPosition, items.getStackInSlot(slot));
            items.setStackInSlot(slot, ItemStack.EMPTY);
        }
    }
    @Override public Component getDisplayName() { return Component.translatable("block.hbm_ntm_rebirth.euv_lithography"); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new com.hbm.ntm.menu.EuvLithographyMenu(id, inventory, this);
    }
    public String selection() { return selection; }
    public GenericMachineRecipe selectedRecipe() {
        return level == null ? null : GenericMachineRecipeRuntime.findByInternalName(level,
                GenericMachineRecipe.Machine.EUV_LITHOGRAPHY, selection);
    }
    /** The 100% gate is used only for a new batch. */
    public boolean permitsSelectedRecipeEnvironment() {
        return isEnergyLoaded() && com.hbm.ntm.cleanroom.CleanroomRecipeRules.permits(this, selectedRecipe());
    }
    public boolean needsCleanroomIndicator() { return cycle.needsCleanroomIndicator(); }
    public com.hbm.ntm.cleanroom.CleanroomEnvironment.Sample cleanroomEnvironment() {
        return com.hbm.ntm.cleanroom.CleanroomEnvironment.at(level, worldPosition);
    }
    @Override public boolean canReceiveClientControl(ServerPlayer player, CompoundTag tag) {
        return !hasRecipeCycle() && player.containerMenu instanceof com.hbm.ntm.menu.EuvLithographyMenu menu
                && menu.machine() == this && menu.stillValid(player)
                && GenericMachineRecipeSelector.isSelectionTag(tag)
                && canSelectMask(GenericMachineRecipeSelector.readSelection(tag));
    }
    @Override public void handleClientControl(ServerPlayer player, CompoundTag tag) {
        if (!canReceiveClientControl(player, tag)) return;
        selection = GenericMachineRecipeSelector.readSelection(tag);
        cycle.refreshInputs(selection);
        setChanged(); sync();
    }

    public double animationMillis(float partialTick) { return animation.millis(level, partialTick); }

    @Override public AABB getRenderBoundingBox() {
        var facing = getBlockState().getValue(EuvLithographyBlock.FACING);
        BlockPos far = EuvLithographyBlock.rotateOffset(new BlockPos(7, 2, 2), facing).offset(worldPosition);
        return new AABB(Math.min(worldPosition.getX(), far.getX()) - 1.2, worldPosition.getY() - .1,
                Math.min(worldPosition.getZ(), far.getZ()) - 1.2,
                Math.max(worldPosition.getX(), far.getX()) + 2.2, worldPosition.getY() + 3.5,
                Math.max(worldPosition.getZ(), far.getZ()) + 2.2);
    }

    private void write(CompoundTag tag) {
        animation.write(tag);
        tag.putString("Selection", selection);
        if (!legacyOrderPending) tag.putBoolean("WaterFirst", true);
        for (int i = 0; i < tanks.size(); i++) tanks.get(i).writeToNbt(tag, "Tank" + i);
    }
    private void readTanks(CompoundTag tag) {
        var left = tanks.get(0);
        var right = tanks.get(1);
        left.readFromNbt(tag, "Tank0");
        right.readFromNbt(tag, "Tank1");
        legacyOrderPending = false;
        if (tag.getBoolean("WaterFirst")) return;
        // Pre-migration continuous recipes paid from tank 0 and drew water from tank 1.
        // Two ordinary batch inputs already follow their JSON indices.
        if (right.getTankType() != HbmFluids.ULTRAPURE_WATER
                && !(left.getTankType() == HbmFluids.PHOTORESIST && right.isEmpty())) return;
        if (tag.contains("SemiconductorBatch")) {
            if (tag.getCompound("SemiconductorBatch").getInt("SupplyPerTick") == 0) return;
        } else {
            if (level == null && !GenericMachineRecipeSelector.isNullSelection(selection)) {
                // A newly deserialized block entity does not have access to the recipe manager yet.
                legacyOrderPending = true;
                return;
            }
            var recipe = selectedRecipe();
            if (recipe != null ? recipe.getUltrapureWaterPerTick() == 0
                    : left.getTankType() != HbmFluids.PHOTORESIST && left.getTankType() != HbmFluids.NONE) return;
        }
        left.readFromNbt(tag, "Tank1");
        right.readFromNbt(tag, "Tank0");
    }
    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag); write(tag); tag.put("Inventory", items.serializeNBT());
        cycle.save(tag);
    }
    @Override public void load(CompoundTag tag) {
        // Restore source capacity before the base class clamps the saved charge.
        CompoundTag inventory = tag.getCompound("Inventory").copy();
        inventory.putInt("Size", 11);
        items.deserializeNBT(inventory);
        refreshEnergyCapacity();
        super.load(tag);
        selection = GenericMachineRecipeSelector.normalize(tag.getString("Selection"));
        readTanks(tag);
        cycle.load(tag);
        if (!legacyOrderPending) cycle.refreshInputs(selection);
        animation.read(tag);
        animation.restore(cycle, true);
        displaySync.invalidate();
    }
    @Override public CompoundTag getClientSyncTag() {
        CompoundTag tag = super.getClientSyncTag(); write(tag); tag.putLong("EnergyCapacity", energy.getMaxPower()); return tag;
    }
    @Override public void handleClientSyncTag(CompoundTag tag) {
        if (tag.contains("EnergyCapacity")) energy.setMaxPower(Math.max(1, tag.getLong("EnergyCapacity")));
        super.handleClientSyncTag(tag);
        animation.read(tag);
        if (!isInterrupted()) alarmStart = Long.MIN_VALUE;
        else if (alarmStart == Long.MIN_VALUE && level != null) alarmStart = level.getGameTime();
        selection = GenericMachineRecipeSelector.normalize(tag.getString("Selection"));
        readTanks(tag);
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    @Override public void invalidateCaps() {
        capabilitiesAvailable = false;
        itemCapability.invalidate(); fluidCapability.invalidate(); energyCapability.invalidate(); input.cap.invalidate(); output.cap.invalidate();
        super.invalidateCaps();
    }
    @Override public void reviveCaps() {
        super.reviveCaps();
        capabilitiesAvailable = true;
        itemCapability = com.hbm.ntm.util.MachineItemCapability.create(UtilityItems::new);
        fluidCapability.revive();
        energyCapability = com.hbm.ntm.util.MachineCapabilityLease.create(live -> new com.hbm.ntm.energy.ForgeEnergyAdapter(this, true, false, live));
        input.cap = com.hbm.ntm.util.MachineItemCapability.create(() -> input); output.cap = com.hbm.ntm.util.MachineItemCapability.create(() -> output);
    }
    @Override public void setRemoved() {
        if (level != null && !level.isClientSide) fluidSubscriptions.detachAllTracked(level, worldPosition, this, null);
        super.setRemoved();
    }
    @Override public void onChunkUnloaded() {
        chunkUnavailable = true;
        if (level != null && !level.isClientSide) fluidSubscriptions.detachAllTracked(level, worldPosition, this, null);
        super.onChunkUnloaded();
    }

    private IFluidHandler createFluidAdapter(BooleanSupplier available) {
        // Both tanks stay input-only for automation, including before a recipe is selected.
        return new ForgeFluidHandlerAdapter(tanks, List.of(), 0, true, false, this::setChanged) {
            @Override protected boolean canFillNow() { return available.getAsBoolean() && super.canFillNow(); }
            @Override protected boolean canFillTank(HbmFluidTank tank, FluidType type, int pressure) {
                return feeds.fillable().contains(tank) && super.canFillTank(tank, type, pressure);
            }
        };
    }

    /** Cached automation views recheck lifetime on every mutation, as on ExposureChamber. */
    private final class UtilityItems implements IItemHandler {
        private int map(int slot) {
            if (slot < 0 || slot >= 7) throw new IllegalArgumentException("Invalid utility slot " + slot);
            return slot + 3;
        }
        @Override public int getSlots() { return 7; }
        @Override public ItemStack getStackInSlot(int slot) { return items.getStackInSlot(map(slot)); }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return isEnergyLoaded() ? items.insertItem(map(slot), stack, simulate) : stack;
        }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return isEnergyLoaded() ? items.extractItem(map(slot), amount, simulate) : ItemStack.EMPTY;
        }
        @Override public int getSlotLimit(int slot) { return items.getSlotLimit(map(slot)); }
        @Override public boolean isItemValid(int slot, ItemStack stack) {
            return isEnergyLoaded() && items.isItemValid(map(slot), stack);
        }
    }

    private final class ItemPort implements ICapabilityProvider, IItemHandler {
        private final boolean insertion;
        private LazyOptional<IItemHandler> cap = com.hbm.ntm.util.MachineItemCapability.create(() -> this);
        private ItemPort(boolean insertion) { this.insertion = insertion; }
        @Override public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
            // A wafer aperture exposes its single slot only to a connection on the front face.
            return capability == ForgeCapabilities.ITEM_HANDLER && !isRemoved() && isEnergyLoaded()
                    && side == getBlockState().getValue(EuvLithographyBlock.FACING) ? cap.cast() : LazyOptional.empty();
        }
        @Override public int getSlots() { return 1; }
        private int targetSlot(int slot) {
            if (slot != 0) throw new IllegalArgumentException("Invalid wafer port slot " + slot);
            return insertion ? WAFER_INPUT_SLOT : OUTPUT_SLOT;
        }
        @Override public ItemStack getStackInSlot(int slot) { return items.getStackInSlot(targetSlot(slot)); }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return isItemValid(slot, stack) && !isRemoved() && isEnergyLoaded()
                    ? items.insertItem(targetSlot(slot), stack, simulate) : stack;
        }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return !insertion && !isRemoved() && isEnergyLoaded() ? items.extractItem(targetSlot(slot), amount, simulate) : ItemStack.EMPTY;
        }
        @Override public int getSlotLimit(int slot) { return items.getSlotLimit(targetSlot(slot)); }
        @Override public boolean isItemValid(int slot, ItemStack stack) {
            return insertion && slot == 0 && items.isItemValid(WAFER_INPUT_SLOT, stack);
        }
    }
}
