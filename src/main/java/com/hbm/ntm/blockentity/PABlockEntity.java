package com.hbm.ntm.blockentity;

import com.hbm.ntm.block.HorizontalMachineBlock;
import com.hbm.ntm.block.ParticleAcceleratorBlock;
import com.hbm.ntm.energy.ForgeEnergyAdapter;
import com.hbm.ntm.energy.HbmEnergyReceiver;
import com.hbm.ntm.energy.HbmEnergyStorage;
import com.hbm.ntm.energy.HbmEnergyUtil;
import com.hbm.ntm.energy.HbmEnergyUtil.EnergyPort;
import com.hbm.ntm.energy.HbmLoadedEnergy;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidPortSubscriptionTracker;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluidTankSet.TankTransferReport;
import com.hbm.ntm.fluid.HbmFluidUtil.FluidPort;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.MachineFluidReceiver;
import com.hbm.ntm.fluid.HbmStandardFluidTransceiver;
import com.hbm.ntm.menu.ParticleAcceleratorMenu;
import com.hbm.ntm.multiblock.LegacyProxyDelegateProvider;
import com.hbm.ntm.network.HbmLegacyLoadedTile;
import com.hbm.ntm.network.HbmLegacyLoadedTileState;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import com.hbm.ntm.util.MachineFluidCapability;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

public abstract class PABlockEntity extends BlockEntity implements MenuProvider, HbmLegacyLoadedTile,
        HbmEnergyReceiver, HbmLoadedEnergy, HbmStandardFluidTransceiver, LegacyProxyDelegateProvider {
    private static final String TAG_INVENTORY = "Inventory";
    private static final String TAG_TANK_COLD = "t0";
    private static final String TAG_TANK_HOT = "t1";
    private static final String TAG_TEMPERATURE = "temperature";
    private static final String TAG_POWER = "power";
    private static final float KELVIN = 273.0F;
    public static final float TARGET_TEMPERATURE = KELVIN - 150.0F;
    private static final float PASSIVE_HEATING = 2.5F;
    private static final float CHANGE_PER_MB = 0.5F;
    private static final float MAX_COOLING_WINDOW = 5.0F + PASSIVE_HEATING;

    private final HbmLegacyLoadedTileState legacyLoadedTile = new HbmLegacyLoadedTileState();
    protected final ParticleAcceleratorBlock.Variant variant;
    protected final HbmEnergyStorage energy;
    protected final HbmFluidTank coldCoolant = new HbmFluidTank(HbmFluids.PERFLUOROMETHYL_COLD, 4_000).withPressure(0);
    protected final HbmFluidTank hotCoolant = new HbmFluidTank(HbmFluids.PERFLUOROMETHYL, 4_000).withPressure(0);
    protected final ItemStackHandler items;
    private LazyOptional<IItemHandler> coreItemHandler;
    private LazyOptional<IEnergyStorage> energyHandler;
    private final MachineFluidCapability fluidHandler;
    private final Map<BlockPos, PaProxyProvider> proxyDelegates = new HashMap<>();
    private final HbmFluidPortSubscriptionTracker fluidPortSubscriptions = new HbmFluidPortSubscriptionTracker();
    protected float temperature = KELVIN + 20.0F;

    protected PABlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state,
            ParticleAcceleratorBlock.Variant variant, int slotCount, long maxPower) {
        super(type, pos, state);
        this.variant = variant;
        this.energy = new HbmEnergyStorage(maxPower, maxPower, 0L);
        this.items = new ItemStackHandler(slotCount) {
            @Override
            protected void onContentsChanged(int slot) {
                setChanged();
            }

            @Override
            public boolean isItemValid(int slot, @NotNull ItemStack stack) {
                return PABlockEntity.this.isItemValid(slot, stack);
            }

            @Override
            public int getSlotLimit(int slot) {
                return PABlockEntity.this.getItemSlotLimit(slot);
            }

            @Override
            public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
                return isItemValid(slot, stack) ? super.insertItem(slot, stack, simulate) : stack;
            }
        };
        this.coreItemHandler = com.hbm.ntm.util.MachineItemCapability.create(this::createCoreItemHandler);
        this.energyHandler = com.hbm.ntm.util.MachineCapabilityLease.create(live -> new ForgeEnergyAdapter(this, true, false, live));
        this.fluidHandler = MachineFluidCapability.recipe(List.of(coldCoolant), List.of(hotCoolant),
                this::onFluidChanged, this::isLoaded);
    }

    @Nullable
    public static PABlockEntity create(ParticleAcceleratorBlock.Variant variant, BlockPos pos, BlockState state) {
        return switch (variant) {
            case SOURCE -> new PASourceBlockEntity(pos, state);
            case BEAMLINE -> new PABeamlineBlockEntity(pos, state);
            case RFC -> new PARfcBlockEntity(pos, state);
            case QUADRUPOLE -> new PAQuadrupoleBlockEntity(pos, state);
            case DIPOLE -> new PADipoleBlockEntity(pos, state);
            case DETECTOR -> new PADetectorBlockEntity(pos, state);
        };
    }

    @Override
    public HbmLegacyLoadedTileState getLegacyLoadedTileState() {
        return legacyLoadedTile;
    }

    public void serverTick() {
        tickCooledBase(true);
    }

    protected void chargeBatteryFromItem() {
        HbmEnergyUtil.chargeStorageFromItem(items.getStackInSlot(0), this, getReceiverSpeed());
    }

    protected void tickCooledBase(boolean chargeBattery) {
        if (level == null || level.isClientSide) {
            return;
        }
        int previousColdFill = coldCoolant.getFill();
        int previousHotFill = hotCoolant.getFill();
        float previousTemperature = temperature;
        if (chargeBattery) chargeBatteryFromItem();
        // TileEntityCooledBase refreshes its Energy receiver together with its
        // cold/hot coolant endpoints on every server tick.
        PortLayout ports = portLayout();
        HbmEnergyUtil.subscribeReceiverToPorts(level, worldPosition, ports.energy(), this);
        // The single-tank provider can reuse unchanged bookkeeping even when the hot tank is empty.
        fluidPortSubscriptions.refreshReceiverNoReport(level, worldPosition, ports.fluid(), coldCoolant, this);
        fluidPortSubscriptions.refreshProviderNoReport(level, worldPosition, ports.fluid(), hotCoolant, this);
        coolMachine();
        if (previousColdFill != coldCoolant.getFill()
                || previousHotFill != hotCoolant.getFill()
                || Float.compare(previousTemperature, temperature) != 0) {
            markRuntimeChanged();
        }
        networkPackNT(50);
    }

    protected void coolMachine() {
        temperature = Math.min(KELVIN + 20.0F, temperature + PASSIVE_HEATING);
        if (temperature <= TARGET_TEMPERATURE) {
            return;
        }
        int cyclesTemp = (int) Math.ceil(Math.min(temperature - TARGET_TEMPERATURE, MAX_COOLING_WINDOW) / CHANGE_PER_MB);
        int cycles = Math.min(cyclesTemp, Math.min(coldCoolant.getFill(), hotCoolant.getSpace()));
        if (cycles > 0) {
            coldCoolant.setFill(coldCoolant.getFill() - cycles);
            hotCoolant.setFill(hotCoolant.getFill() + cycles);
            temperature -= CHANGE_PER_MB * cycles;
        }
    }

    public boolean isCool() {
        return temperature <= TARGET_TEMPERATURE;
    }

    protected boolean isItemValid(int slot, ItemStack stack) {
        return slot == 0 && HbmInventoryMenuHelper.isLegacyBatteryItem(stack);
    }

    protected int getItemSlotLimit(int slot) {
        return 64;
    }

    // Both networks use the same physical ports. Only the relative geometry is shared,
    // never the connections, redstone state or loaded chunks.
    protected record PortLayout(List<FluidPort> fluid, List<EnergyPort> energy) {
        PortLayout(List<FluidPort> ports) {
            this(List.copyOf(ports), ports.stream()
                    .map(port -> new EnergyPort(port.offset(), port.direction())).toList());
        }
    }

    protected static Map<Direction, PortLayout> horizontalPorts(Function<Direction, List<FluidPort>> factory) {
        var layouts = new EnumMap<Direction, PortLayout>(Direction.class);
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            layouts.put(direction, new PortLayout(factory.apply(direction)));
        }
        return Map.copyOf(layouts);
    }

    protected abstract PortLayout portLayout();

    public List<EnergyPort> energyPorts() {
        return portLayout().energy();
    }

    public List<FluidPort> fluidPorts() {
        return portLayout().fluid();
    }

    protected Direction facing() {
        return getBlockState().hasProperty(HorizontalMachineBlock.FACING)
                ? getBlockState().getValue(HorizontalMachineBlock.FACING)
                : Direction.NORTH;
    }

    protected static Direction beamSide(Direction facing) {
        return facing.getCounterClockWise();
    }

    protected static BlockPos rel(Direction direction, int distance) {
        return new BlockPos(direction.getStepX() * distance, direction.getStepY() * distance,
                direction.getStepZ() * distance);
    }

    protected static FluidPort fluidPort(BlockPos offset, Direction direction) {
        return new FluidPort(offset, direction);
    }

    public ItemStackHandler getItems() {
        return items;
    }

    private IItemHandler createCoreItemHandler() {
        return switch (variant) {
            case SOURCE -> new PaItemHandler(new int[]{PASourceBlockEntity.SLOT_CONTAINER_1,
                    PASourceBlockEntity.SLOT_CONTAINER_2});
            case DETECTOR -> new PaItemHandler(new int[]{PADetectorBlockEntity.SLOT_CONTAINER_1,
                    PADetectorBlockEntity.SLOT_CONTAINER_2, PADetectorBlockEntity.SLOT_OUTPUT_1,
                    PADetectorBlockEntity.SLOT_OUTPUT_2});
            default -> throw new IllegalStateException("PA variant has no core item automation: " + variant);
        };
    }

    private boolean hasCoreItemCapability() {
        return variant == ParticleAcceleratorBlock.Variant.SOURCE
                || variant == ParticleAcceleratorBlock.Variant.DETECTOR;
    }

    @Nullable
    @Override
    public ICapabilityProvider getLegacyProxyDelegate(BlockPos proxyPos) {
        if (variant == ParticleAcceleratorBlock.Variant.SOURCE) {
            int inputSlot = sourceInputSlotForProxy(proxyPos);
            int[] slots = inputSlot == PASourceBlockEntity.SLOT_INPUT_1
                    ? new int[]{PASourceBlockEntity.SLOT_INPUT_1, PASourceBlockEntity.SLOT_CONTAINER_1,
                            PASourceBlockEntity.SLOT_CONTAINER_2}
                    : inputSlot == PASourceBlockEntity.SLOT_INPUT_2
                    ? new int[]{PASourceBlockEntity.SLOT_INPUT_2, PASourceBlockEntity.SLOT_CONTAINER_1,
                            PASourceBlockEntity.SLOT_CONTAINER_2}
                    : new int[]{PASourceBlockEntity.SLOT_CONTAINER_1, PASourceBlockEntity.SLOT_CONTAINER_2};
            return proxyDelegates.computeIfAbsent(proxyPos, ignored -> new PaProxyProvider(new PaItemHandler(slots)));
        }
        if (variant == ParticleAcceleratorBlock.Variant.DETECTOR) {
            return proxyDelegates.computeIfAbsent(proxyPos, ignored -> new PaProxyProvider(new PaItemHandler(
                    new int[]{PADetectorBlockEntity.SLOT_CONTAINER_1, PADetectorBlockEntity.SLOT_CONTAINER_2,
                            PADetectorBlockEntity.SLOT_OUTPUT_1, PADetectorBlockEntity.SLOT_OUTPUT_2})));
        }
        return null;
    }

    private int sourceInputSlotForProxy(BlockPos proxyPos) {
        BlockPos offset = proxyPos.subtract(worldPosition);
        Direction forward = facing();
        Direction side = forward.getClockWise();
        if (offset.equals(rel(forward, 1).offset(rel(side, -2)))
                || offset.equals(rel(forward, -1).offset(rel(side, 2)))) {
            return PASourceBlockEntity.SLOT_INPUT_2;
        }
        if (offset.equals(rel(forward, -1).offset(rel(side, -2)))
                || offset.equals(rel(forward, 1).offset(rel(side, 2)))) {
            return PASourceBlockEntity.SLOT_INPUT_1;
        }
        return -1;
    }

    public HbmFluidTank getColdCoolant() {
        return coldCoolant;
    }

    public HbmFluidTank getHotCoolant() {
        return hotCoolant;
    }

    public float getTemperature() {
        return temperature;
    }

    public long getUsage() {
        return 0L;
    }

    public ParticleAcceleratorBlock.Variant getVariant() {
        return variant;
    }

    @Override
    public boolean canConnectEnergy(@Nullable Direction side) {
        return variant != ParticleAcceleratorBlock.Variant.BEAMLINE && side != null;
    }

    @Override
    public long getPower() {
        return energy.getPower();
    }

    @Override
    public void setPower(long power) {
        long before = energy.getPower();
        energy.setPower(power);
        if (before != energy.getPower()) {
            markRuntimeChanged();
        }
    }

    @Override
    public boolean isEnergyLoaded() {
        return isLoaded();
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
    public long transferPower(long power) {
        // The receiver rate equals capacity. Route FE, HE and item charging through setPower.
        return isLoaded() ? HbmEnergyReceiver.super.transferPower(power) : Math.max(0L, power);
    }

    @Override
    public long transferFluid(FluidType type, int pressure, long amount) {
        if (!isLoaded()) return Math.max(0L, amount);
        long remainder = HbmStandardFluidTransceiver.super.transferFluid(type, pressure, amount);
        if (remainder < amount) onFluidChanged();
        return remainder;
    }

    @Override
    public void useUpFluid(FluidType type, int pressure, long amount) {
        if (!isLoaded()) return;
        int before = hotCoolant.getFill();
        HbmStandardFluidTransceiver.super.useUpFluid(type, pressure, amount);
        if (before != hotCoolant.getFill()) onFluidChanged();
    }

    @Override
    public TankTransferReport transferFluidReport(FluidType type, int pressure, long amount) {
        if (!isLoaded()) return TankTransferReport.empty(type, pressure, amount, false);
        var report = HbmStandardFluidTransceiver.super.transferFluidReport(type, pressure, amount);
        if (report.moved()) onFluidChanged();
        return report;
    }

    @Override
    public TankTransferReport useUpFluidReport(FluidType type, int pressure, long amount) {
        if (!isLoaded()) return TankTransferReport.empty(type, pressure, amount, false);
        var report = HbmStandardFluidTransceiver.super.useUpFluidReport(type, pressure, amount);
        if (report.moved()) onFluidChanged();
        return report;
    }

    @Override
    public List<HbmFluidTank> getReceivingTanks() {
        return variant == ParticleAcceleratorBlock.Variant.BEAMLINE ? List.of() : List.of(coldCoolant);
    }

    @Override
    public List<HbmFluidTank> getSendingTanks() {
        return variant == ParticleAcceleratorBlock.Variant.BEAMLINE ? List.of() : List.of(hotCoolant);
    }

    public List<HbmFluidTank> getAllTanks() {
        return variant == ParticleAcceleratorBlock.Variant.BEAMLINE ? List.of() : List.of(coldCoolant, hotCoolant);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        readLegacyLoadedTileNbt(tag);
        HbmInventoryMenuHelper.loadLegacyOrForgeItemsCompound(tag, TAG_INVENTORY, items);
        coldCoolant.readFromNbt(tag, TAG_TANK_COLD);
        hotCoolant.readFromNbt(tag, TAG_TANK_HOT);
        temperature = tag.contains(TAG_TEMPERATURE) ? tag.getFloat(TAG_TEMPERATURE) : KELVIN + 20.0F;
        energy.setPower(tag.getLong(TAG_POWER));
        loadPa(tag);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        writeLegacyLoadedTileNbt(tag);
        HbmInventoryMenuHelper.saveLegacyItemsCompoundToTag(tag, TAG_INVENTORY, items);
        coldCoolant.writeToNbt(tag, TAG_TANK_COLD);
        hotCoolant.writeToNbt(tag, TAG_TANK_HOT);
        tag.putFloat(TAG_TEMPERATURE, temperature);
        tag.putLong(TAG_POWER, energy.getPower());
        savePa(tag);
    }

    protected void loadPa(CompoundTag tag) {
    }

    protected void savePa(CompoundTag tag) {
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

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag() {
        return getClientSyncTag();
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        readClientSyncFields(tag);
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket packet) {
        CompoundTag tag = packet.getTag();
        if (tag != null) {
            readClientSyncFields(tag);
        }
    }

    /** Runtime-only state; block update packets must not load inventories/persistence state. */
    private void writeClientSyncFields(CompoundTag tag) {
        writeLegacyLoadedTileClientTag(tag);
        coldCoolant.writeToNbt(tag, TAG_TANK_COLD);
        hotCoolant.writeToNbt(tag, TAG_TANK_HOT);
        tag.putFloat(TAG_TEMPERATURE, temperature);
        tag.putLong(TAG_POWER, energy.getPower());
        writePaClientSync(tag);
    }

    private void readClientSyncFields(CompoundTag tag) {
        readLegacyLoadedTileClientTag(tag);
        if (tag.contains(TAG_TANK_COLD)) {
            coldCoolant.readFromNbt(tag, TAG_TANK_COLD);
        }
        if (tag.contains(TAG_TANK_HOT)) {
            hotCoolant.readFromNbt(tag, TAG_TANK_HOT);
        }
        if (tag.contains(TAG_TEMPERATURE)) {
            temperature = tag.getFloat(TAG_TEMPERATURE);
        }
        if (tag.contains(TAG_POWER)) {
            energy.setPower(tag.getLong(TAG_POWER));
        }
        readPaClientSync(tag);
    }

    protected void writePaClientSync(CompoundTag tag) {
    }

    protected void readPaClientSync(CompoundTag tag) {
    }

    @Override
    public void serializeLegacyBufPacket(net.minecraft.network.FriendlyByteBuf data) {
        writeLegacyLoadedTileBinary(data);
        com.hbm.ntm.fluid.LegacyFluidTankPacket.write(data, coldCoolant);
        com.hbm.ntm.fluid.LegacyFluidTankPacket.write(data, hotCoolant);
        data.writeFloat(temperature);
        data.writeLong(getPower());
        writePaBinary(data);
    }

    @Override
    public void deserializeLegacyBufPacket(net.minecraft.network.FriendlyByteBuf data) {
        readLegacyLoadedTileBinary(data);
        com.hbm.ntm.fluid.LegacyFluidTankPacket.read(data, coldCoolant);
        com.hbm.ntm.fluid.LegacyFluidTankPacket.read(data, hotCoolant);
        temperature = data.readFloat();
        setPower(data.readLong());
        readPaBinary(data);
    }

    protected void writePaBinary(net.minecraft.network.FriendlyByteBuf data) {}
    protected void readPaBinary(net.minecraft.network.FriendlyByteBuf data) {}

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.hbm_ntm_rebirth.pa_" + variant.name().toLowerCase(Locale.ROOT));
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        if (variant == ParticleAcceleratorBlock.Variant.BEAMLINE) {
            return null;
        }
        return new ParticleAcceleratorMenu(containerId, inventory, this);
    }

    @Override
    public boolean canReceiveClientControl(ServerPlayer player, CompoundTag tag) {
        return com.hbm.ntm.network.HbmGuiControlSecurity.hasLegacyMachineUsePermission(player, this);
    }

    protected void onFluidChanged() {
        markRuntimeChanged();
    }

    // Power, temperature, coolant and the in-flight particle have no comparator output.
    // Mark the owning chunk for saving without walking its neighbors on every transfer.
    protected final void markRuntimeChanged() {
        if (level != null && !level.isClientSide && !isRemoved()) {
            level.blockEntityChanged(worldPosition);
        }
    }

    @Override
    public void setRemoved() {
        fluidPortSubscriptions.detachAllTrackedDetailed(level, worldPosition, this, this);
        super.setRemoved();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        coreItemHandler = com.hbm.ntm.util.MachineItemCapability.create(this::createCoreItemHandler);
        energyHandler = com.hbm.ntm.util.MachineCapabilityLease.create(live -> new ForgeEnergyAdapter(this, true, false, live));
        fluidHandler.revive();
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        coreItemHandler.invalidate();
        energyHandler.invalidate();
        fluidHandler.invalidate();
        proxyDelegates.values().forEach(PaProxyProvider::invalidate);
        proxyDelegates.clear();
    }

    @Override
    public void onChunkUnloaded() {
        fluidPortSubscriptions.detachAllTrackedDetailed(level, worldPosition, this, this);
        super.onChunkUnloaded();
    }

    @Override
    public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
        if (variant == ParticleAcceleratorBlock.Variant.BEAMLINE
                && (capability == ForgeCapabilities.ENERGY || capability == ForgeCapabilities.FLUID_HANDLER)) {
            return LazyOptional.empty();
        }
        if (capability == ForgeCapabilities.ITEM_HANDLER && hasCoreItemCapability()) {
            return coreItemHandler.cast();
        }
        if (capability == ForgeCapabilities.ENERGY) {
            return energyHandler.cast();
        }
        if (capability == ForgeCapabilities.FLUID_HANDLER) {
            return fluidHandler.view().cast();
        }
        return super.getCapability(capability, side);
    }

    @Override
    public AABB getRenderBoundingBox() {
        return switch (variant) {
            case SOURCE, RFC -> renderBox(-5, -1, -5, 6, 3, 6);
            case QUADRUPOLE, DIPOLE -> renderBox(-2, -1, -2, 3, 3, 3);
            case DETECTOR -> renderBox(-5, -2, -5, 6, 4, 6);
            case BEAMLINE -> renderBox(-1, 0, -1, 2, 1, 2);
        };
    }

    private AABB renderBox(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        return new AABB(worldPosition.offset(minX, minY, minZ), worldPosition.offset(maxX, maxY, maxZ));
    }

    private class PaProxyProvider implements ICapabilityProvider, HbmEnergyReceiver, MachineFluidReceiver {
        private final LazyOptional<IItemHandler> proxyItemHandler;

        private PaProxyProvider(IItemHandler itemHandler) {
            this.proxyItemHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> itemHandler);
        }

        private void invalidate() {
            proxyItemHandler.invalidate();
        }

        @Override
        public long getPower() {
            return PABlockEntity.this.getPower();
        }

        @Override
        public void setPower(long power) {
            PABlockEntity.this.setPower(power);
        }

        @Override
        public long getMaxPower() {
            return PABlockEntity.this.getMaxPower();
        }

        @Override
        public long transferPower(long power) {
            return PABlockEntity.this.transferPower(power);
        }

        @Override
        public boolean canConnectEnergy(@Nullable Direction side) {
            return PABlockEntity.this.canConnectEnergy(side);
        }

        @Override
        public boolean allowDirectProvision() {
            return PABlockEntity.this.allowDirectProvision();
        }

        @Override
        public List<HbmFluidTank> getAllTanks() {
            return PABlockEntity.this.getAllTanks();
        }

        @Override
        public List<HbmFluidTank> getReceivingTanks() {
            return PABlockEntity.this.getReceivingTanks();
        }

        @Override
        public boolean canAccessMachineFluids() {
            return com.hbm.ntm.util.HbmRegistryUtil.isCurrentBlockEntity(PABlockEntity.this);
        }

        @Override
        public void onMachineFluidTransfer() {
            PABlockEntity.this.onFluidChanged();
        }

        @Override
        public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> capability,
                @Nullable Direction side) {
            if (capability == ForgeCapabilities.ITEM_HANDLER) {
                return proxyItemHandler.cast();
            }
            return PABlockEntity.this.getCapability(capability, side);
        }
    }

    private class PaItemHandler implements IItemHandler {
        private final int[] slots;

        private PaItemHandler(int[] slots) {
            this.slots = slots;
        }

        @Override
        public int getSlots() {
            return slots.length;
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            return items.getStackInSlot(toItemSlot(slot));
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            int itemSlot = toItemSlot(slot);
            return isLoaded() && canInsertItem(itemSlot, stack) ? items.insertItem(itemSlot, stack, simulate) : stack;
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            int itemSlot = toItemSlot(slot);
            return isLoaded() && canExtractItem(itemSlot) ? items.extractItem(itemSlot, amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return items.getSlotLimit(toItemSlot(slot));
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            int itemSlot = toItemSlot(slot);
            return isLoaded() && canInsertItem(itemSlot, stack);
        }

        private int toItemSlot(int slot) {
            if (slot < 0 || slot >= slots.length) {
                throw new RuntimeException("Slot " + slot + " not in valid range - [0," + slots.length + ")");
            }
            return slots[slot];
        }
    }

    private boolean canInsertItem(int slot, ItemStack stack) {
        return (slot == PASourceBlockEntity.SLOT_INPUT_1 || slot == PASourceBlockEntity.SLOT_INPUT_2
                || slot == PADetectorBlockEntity.SLOT_CONTAINER_1 || slot == PADetectorBlockEntity.SLOT_CONTAINER_2)
                && isItemValid(slot, stack);
    }

    private boolean canExtractItem(int slot) {
        return slot == PASourceBlockEntity.SLOT_CONTAINER_1 || slot == PASourceBlockEntity.SLOT_CONTAINER_2
                || slot == PADetectorBlockEntity.SLOT_OUTPUT_1 || slot == PADetectorBlockEntity.SLOT_OUTPUT_2;
    }
}
