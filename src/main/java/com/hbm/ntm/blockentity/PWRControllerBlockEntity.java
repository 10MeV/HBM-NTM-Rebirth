package com.hbm.ntm.blockentity;

import com.hbm.saveddata.satellites.SatelliteRayScan;
import com.hbm.saveddata.satellites.SatelliteRayScan.RayEvent;
import com.hbm.ntm.api.fluid.IFluidIdentifierItem;
import com.hbm.ntm.api.redstoneoverradio.RORInfo;
import com.hbm.ntm.api.redstoneoverradio.RORInteractive;
import com.hbm.ntm.api.redstoneoverradio.RORValueProvider;
import com.hbm.ntm.api.tile.IInfoProviderEC;
import com.hbm.ntm.block.HorizontalMachineBlock;
import com.hbm.ntm.block.LegacyCoriumFiniteBlock;
import com.hbm.ntm.block.PWRAssembledBlock;
import com.hbm.ntm.compat.CompatEnergyControl;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidSideMode;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluidUtil;
import com.hbm.ntm.fluid.HbmFluidUtil.FluidPort;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.HbmStandardFluidTransceiver;
import com.hbm.ntm.fluid.trait.HeatableFluidTrait;
import com.hbm.ntm.fluid.trait.HeatableFluidTrait.HeatingStep;
import com.hbm.ntm.fluid.trait.HeatableFluidTrait.HeatingType;
import com.hbm.ntm.fluid.trait.PwrModeratorFluidTrait;
import com.hbm.ntm.menu.PWRMenu;
import com.hbm.ntm.network.HbmLegacyControlReceiver;
import com.hbm.ntm.network.ModMessages;
import com.hbm.ntm.particle.ParticleUtil;
import com.hbm.ntm.recipe.PWRFuelRuntime;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.sound.LegacyMachineAudioBridge;
import com.hbm.ntm.sound.LegacySoundIds;
import com.hbm.ntm.util.HbmInventoryMenuHelper;
import com.hbm.ntm.util.HbmRegistryUtil;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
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
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class PWRControllerBlockEntity extends HbmFluidNetworkBlockEntity
        implements MenuProvider, HbmStandardFluidTransceiver, HbmLegacyControlReceiver, RORValueProvider,
        RORInteractive, IInfoProviderEC {
    public static final int SLOT_FUEL_INPUT = 0;
    public static final int SLOT_HOT_OUTPUT = 1;
    public static final int SLOT_IDENTIFIER = 2;
    public static final int SLOT_COUNT = 3;
    public static final long CORE_HEAT_CAPACITY_BASE = 10_000_000L;
    public static final long HULL_HEAT_CAPACITY_BASE = 10_000_000L;
    public static final double USE_DISTANCE_SQR = 128.0D;
    private static final int MAX_SIZE = 4096;
    private static final Direction[] FACES = Direction.values();
    private static final ResourceLocation REACTOR_LOOP = LegacySoundIds.resolveLocation("hbm:block.reactorLoop");
    private static final int[] AUTOMATION_SLOTS = {SLOT_FUEL_INPUT, SLOT_HOT_OUTPUT};
    public static final String[] ROR = new String[] {
            RORInfo.PREFIX_VALUE + "rods",
            RORInfo.PREFIX_VALUE + "coreheat",
            RORInfo.PREFIX_VALUE + "hullheat",
            RORInfo.PREFIX_VALUE + "coldbuf",
            RORInfo.PREFIX_VALUE + "hotbuf",
            RORInfo.PREFIX_VALUE + "flux",
            RORInfo.PREFIX_VALUE + "depletion",
            RORInfo.PREFIX_FUNCTION + "setrods" + RORInteractive.NAME_SEPARATOR + "percent",
            RORInfo.PREFIX_FUNCTION + "jettison",
    };

    private final HbmFluidTank coolantTank;
    private final HbmFluidTank hotCoolantTank;
    private final List<HbmFluidTank> inputs;
    private final List<HbmFluidTank> outputs;
    private final ItemStackHandler items = new ItemStackHandler(SLOT_COUNT) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return switch (slot) {
                case SLOT_FUEL_INPUT -> PWRFuelRuntime.isFuel(stack);
                case SLOT_IDENTIFIER -> stack.getItem() instanceof IFluidIdentifierItem;
                default -> false;
            };
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return isItemValid(slot, stack) ? super.insertItem(slot, stack, simulate) : stack;
        }
    };
    private LazyOptional<IItemHandler> itemHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> new AccessibleItemHandler());

    private long coreHeat;
    private long coreHeatCapacity = CORE_HEAT_CAPACITY_BASE;
    private long hullHeat;
    private double flux;
    private double rodLevel = 100.0D;
    private double rodTarget = 100.0D;
    private int typeLoaded = -1;
    private int amountLoaded;
    private double progress;
    private double processTime;
    private int rodCount;
    private int connections;
    private int connectionsControlled;
    private int heatexCount;
    private int heatsinkCount;
    private int channelCount;
    private int sourceCount;
    private int unloadDelay;
    private boolean assembled;
    private Object audioLoop;
    private Set<BlockPos> ports = Set.of();
    private List<FluidPort> fluidPorts = List.of();
    private final List<BlockPos> rods = new ArrayList<>();

    public PWRControllerBlockEntity(BlockPos pos, BlockState state) {
        this(pos, state, new HbmFluidTank(HbmFluids.COOLANT, 128_000),
                new HbmFluidTank(HbmFluids.COOLANT_HOT, 128_000));
    }

    private PWRControllerBlockEntity(BlockPos pos, BlockState state, HbmFluidTank coolantTank,
            HbmFluidTank hotCoolantTank) {
        super(ModBlockEntities.PWR_CONTROLLER.get(), pos, state, List.of(coolantTank, hotCoolantTank));
        this.coolantTank = coolantTank;
        this.hotCoolantTank = hotCoolantTank;
        this.inputs = List.of(coolantTank);
        this.outputs = List.of(hotCoolantTank);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PWRControllerBlockEntity pwr) {
        boolean changed = pwr.updatePwrTankTypesFromIdentifier();
        HbmFluidNetworkBlockEntity.serverTick(level, pos, state, pwr);
        changed |= pwr.tickServer(level);
        if (pwr.isRemoved()) {
            return;
        }
        pwr.networkPackNT(150);
        if (changed) {
            pwr.setChanged();
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, PWRControllerBlockEntity pwr) {
        boolean active = pwr.amountLoaded > 0 && LegacyMachineAudioBridge.hasSoundOrSubtitles();
        if (!active && pwr.audioLoop == null) {
            return;
        }
        pwr.audioLoop = LegacyMachineAudioBridge.updateLoop(pwr.audioLoop, pwr, REACTOR_LOOP,
                active, Double.POSITIVE_INFINITY, 10.0F, pwr.getVolume(1.0F), 1.0F,
                0.0D, 0.0D, 0.0D);
    }

    public void assemble(Player player) {
        if (level == null || level.isClientSide || isRemoved() || assembled) {
            return;
        }
        AssemblyResult result = scanAssembly(level, player);
        if (result == null) {
            return;
        }
        List<PWRAssembledBlockEntity> converted = new ArrayList<>();
        for (Map.Entry<BlockPos, BlockState> entry : result.parts().entrySet()) {
            BlockPos pos = entry.getKey();
            BlockState original = entry.getValue();
            if (pos.equals(worldPosition)) {
                continue;
            }
            boolean port = isPwrPort(original);
            BlockState facade = ModBlocks.PWR_BLOCK.get().defaultBlockState().setValue(PWRAssembledBlock.PORT, port);
            // UPDATE_ALL can run neighbour callbacks during conversion. Never
            // commit a graph containing a replaced component or a missing proxy.
            boolean placed = !isRemoved() && HbmRegistryUtil.isBlockLoaded(level, pos) && level.getBlockState(pos) == original
                    && level.setBlock(pos, facade, Block.UPDATE_ALL);
            if (placed && level.getBlockState(pos).is(facade.getBlock())) {
                BlockEntity candidate = level.getBlockEntity(pos);
                if (candidate instanceof PWRAssembledBlockEntity part && part.isUnclaimed()) {
                    // Record our original even if a callback already flipped the port bit.
                    part.setOriginal(original, worldPosition, port);
                    converted.add(part);
                    if (part.getBlockState() == facade) {
                        continue;
                    }
                } else if (candidate == null) {
                    level.setBlock(pos, original, Block.UPDATE_ALL);
                }
            }
            rollbackAssembly(converted, player, pos);
            return;
        }
        if (isRemoved() || level.getBlockEntity(worldPosition) != this
                || level.getBlockState(worldPosition) != result.parts().get(worldPosition)) {
            rollbackAssembly(converted, player, worldPosition);
            return;
        }
        for (PWRAssembledBlockEntity part : converted) {
            if (part.isRemoved() || !part.isLinkedTo(worldPosition)
                    || part.getOriginalState() != result.parts().get(part.getBlockPos())
                    || !part.getBlockState().is(ModBlocks.PWR_BLOCK.get())
                    || part.getBlockState().getValue(PWRAssembledBlock.PORT) != part.isPort()) {
                rollbackAssembly(converted, player, part.getBlockPos());
                return;
            }
        }
        setup(result.parts(), result.rods());
        setAssembled(true);
    }

    private void rollbackAssembly(List<PWRAssembledBlockEntity> converted, Player player, BlockPos failed) {
        for (int i = converted.size() - 1; i >= 0; i--) {
            PWRAssembledBlockEntity part = converted.get(i);
            BlockPos at = part.getBlockPos();
            if (!part.isRemoved() && part.isLinkedTo(worldPosition) && HbmRegistryUtil.isBlockLoaded(level, at)
                    && level.getBlockEntity(at) == part) {
                part.restoreOriginalBlock();
            }
        }
        sendAssemblyErrorMarker(player, "text.hbm_ntm_rebirth.a3f6f91b093f", failed);
    }

    public void setAssembled(boolean assembled) {
        if (this.assembled == assembled) {
            return;
        }
        this.assembled = assembled;
        rebuildFluidPorts();
        setChanged();
        if (level != null && !level.isClientSide && !isRemoved()) {
            if (!assembled) {
                refreshFluidNetworkSubscriptionsNoReport();
            }
            // The legacy binary packet carries the running values but no assembly bit.
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public boolean isAssembled() {
        return assembled;
    }

    boolean ownsPort(BlockPos pos) {
        return assembled && !isRemoved() && ports.contains(pos);
    }

    private static Set<BlockPos> orderedPorts(List<BlockPos> positions) {
        // Keep the original traversal order for direct transfer and both save formats.
        return switch (positions.size()) {
            case 0 -> Set.of();
            case 1 -> Set.of(positions.get(0));
            default -> new LinkedHashSet<>(positions);
        };
    }

    public ItemStackHandler getItems() {
        return items;
    }

    public HbmFluidTank getCoolantTank() {
        return coolantTank;
    }

    public HbmFluidTank getHotCoolantTank() {
        return hotCoolantTank;
    }

    public long getCoreHeat() {
        return coreHeat;
    }

    public long getCoreHeatCapacity() {
        return coreHeatCapacity;
    }

    public long getHullHeat() {
        return hullHeat;
    }

    public int getFluxScaled() {
        return (int) Math.round(flux * 1000.0D);
    }

    public double getFlux() {
        return flux;
    }

    public double getRodLevel() {
        return rodLevel;
    }

    public double getRodTarget() {
        return rodTarget;
    }

    public int getTypeLoaded() {
        return typeLoaded;
    }

    public int getAmountLoaded() {
        return amountLoaded;
    }

    public double getProgress() {
        return progress;
    }

    public double getProcessTime() {
        return processTime;
    }

    public int getDepletionPercent() {
        return processTime > 0.0D ? (int) (progress * 100.0D / processTime) : 0;
    }

    public int getRodCount() {
        return rodCount;
    }

    public int getHeatexCount() {
        return heatexCount;
    }

    public int getChannelCount() {
        return channelCount;
    }

    public int getHeatsinkCount() {
        return heatsinkCount;
    }

    public int getSourceCount() {
        return sourceCount;
    }

    public List<ItemStack> getDrops() {
        return HbmInventoryMenuHelper.clearToDrops(items);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.pwrController");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new PWRMenu(containerId, inventory, this);
    }

    @Override
    public boolean hasPermission(ServerPlayer player) {
        return !isRemoved() && player.distanceToSqr(worldPosition.getX() + 0.5D, worldPosition.getY() + 0.5D,
                worldPosition.getZ() + 0.5D) <= USE_DISTANCE_SQR;
    }

    @Override
    public void receiveControl(ServerPlayer player, CompoundTag data) {
        if (data.contains("control")) {
            rodTarget = Math.max(0, Math.min(100, data.getInt("control")));
            setChanged();
        }
        if (data.getBoolean("jettison")) {
            jettisonFuel();
        }
    }

    @Override
    public List<HbmFluidTank> getReceivingTanks() {
        return inputs;
    }

    @Override
    public List<HbmFluidTank> getSendingTanks() {
        return outputs;
    }

    @Override
    public boolean supportsFluidSettingsCopy() {
        return false;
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
    protected List<FluidPort> getFluidPorts() {
        return assembled ? fluidPorts : List.of();
    }

    @Override
    protected List<FluidPort> snapshotNetworkFluidPorts(FluidType type) {
        // Geometry is replaced, never mutated. Old snapshots stay valid for detach.
        return getFluidPorts();
    }

    private void rebuildFluidPorts() {
        markPortsDirty();
        if (!assembled || ports.isEmpty()) {
            fluidPorts = List.of();
            return;
        }
        List<FluidPort> result = new ArrayList<>(ports.size() * FACES.length);
        for (BlockPos port : ports) {
            BlockPos relative = port.subtract(worldPosition);
            for (Direction direction : FACES) {
                result.add(FluidPort.of(relative.getX() + direction.getStepX(),
                        relative.getY() + direction.getStepY(),
                        relative.getZ() + direction.getStepZ(), direction));
            }
        }
        fluidPorts = List.copyOf(result);
    }

    @Override
    protected boolean shouldUseRemotePortFluidNode(FluidType type) {
        return true;
    }

    @Override
    protected boolean shouldCreateFluidNode() {
        return false;
    }

    @Override
    protected boolean shouldRefreshFluidNodeStateNow() {
        // The controller has no local node. Hashing all faces and periodically
        // removing a nonexistent node would also tear down live remote roles.
        return getFluidNode() != null;
    }

    @Override
    protected boolean shouldRefreshFluidNetworkSubscriptionsEveryTick() {
        // TileEntityPWRController retried assembled coolant receivers from
        // updateEntity on every legacy server tick.
        return assembled && !fluidPorts.isEmpty();
    }

    @Override
    protected boolean shouldSubscribeAsFluidReceiver(FluidType type) {
        return type == coolantTank.getTankType() && assembled;
    }

    @Override
    protected boolean shouldSubscribeAsFluidProvider(FluidType type) {
        return type == hotCoolantTank.getTankType() && hotCoolantTank.getFill() > 0 && assembled;
    }

    @Override
    protected List<HbmFluidTank> getInputTanks(@Nullable Direction side) {
        return inputs;
    }

    @Override
    protected List<HbmFluidTank> getOutputTanks(@Nullable Direction side) {
        return outputs;
    }

    @Override
    protected HbmFluidSideMode getFluidSideMode(@Nullable Direction side) {
        return HbmFluidSideMode.BOTH;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        coolantTank.writeToNbt(tag, "t0");
        hotCoolantTank.writeToNbt(tag, "t1");
        HbmInventoryMenuHelper.saveLegacyItemsCompoundToTag(tag, "items", items);
        tag.putBoolean("assembled", assembled);
        tag.putLong("coreHeatL", coreHeat);
        tag.putInt("coreHeat", (int) Math.min(Integer.MAX_VALUE, coreHeat));
        tag.putLong("hullHeatL", hullHeat);
        tag.putInt("hullHeat", (int) Math.min(Integer.MAX_VALUE, hullHeat));
        tag.putInt("fluxScaled", getFluxScaled());
        tag.putDouble("flux", flux);
        tag.putDouble("rodLevel", rodLevel);
        tag.putDouble("rodTarget", rodTarget);
        tag.putInt("typeLoaded", typeLoaded);
        tag.putInt("amountLoaded", amountLoaded);
        tag.putLong("progressL", (long) progress);
        tag.putDouble("progress", progress);
        tag.putLong("processTimeL", (long) processTime);
        tag.putDouble("processTime", processTime);
        tag.putLong("coreHeatCapacityL", coreHeatCapacity);
        tag.putInt("coreHeatCapacity", (int) Math.min(Integer.MAX_VALUE, coreHeatCapacity));
        tag.putInt("connections", connections);
        tag.putInt("connectionsControlled", connectionsControlled);
        tag.putInt("heatexCount", heatexCount);
        tag.putInt("channelCount", channelCount);
        tag.putInt("sourceCount", sourceCount);
        tag.putInt("heatsinkCount", heatsinkCount);
        savePositions(tag, "ports", ports);
        savePositions(tag, "rods", rods);
        saveLegacyPositions(tag, "p", "portCount", ports);
        saveLegacyPositions(tag, "r", "rodCount", rods);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (hasLegacyTankKey(tag, "t0")) {
            coolantTank.readFromNbt(tag, "t0");
        }
        if (hasLegacyTankKey(tag, "t1")) {
            hotCoolantTank.readFromNbt(tag, "t1");
        }
        HbmInventoryMenuHelper.loadLegacyOrForgeItemsCompound(tag, "items", items);
        assembled = tag.getBoolean("assembled");
        coreHeat = Math.max(tag.getInt("coreHeat"), tag.getLong("coreHeatL"));
        hullHeat = Math.max(tag.getInt("hullHeat"), tag.getLong("hullHeatL"));
        flux = tag.contains("flux") ? tag.getDouble("flux") : tag.getInt("fluxScaled") / 1000.0D;
        rodLevel = tag.contains("rodLevel") ? tag.getDouble("rodLevel") : 100.0D;
        rodTarget = tag.contains("rodTarget") ? tag.getDouble("rodTarget") : 100.0D;
        typeLoaded = tag.contains("typeLoaded") ? tag.getInt("typeLoaded") : -1;
        amountLoaded = tag.getInt("amountLoaded");
        progress = tag.contains("progress") ? tag.getDouble("progress") : tag.getLong("progressL");
        processTime = tag.contains("processTime") ? tag.getDouble("processTime") : tag.getLong("processTimeL");
        coreHeatCapacity = Math.max(CORE_HEAT_CAPACITY_BASE,
                Math.max(tag.getInt("coreHeatCapacity"), tag.getLong("coreHeatCapacityL")));
        connections = tag.getInt("connections");
        connectionsControlled = tag.getInt("connectionsControlled");
        heatexCount = tag.getInt("heatexCount");
        channelCount = tag.getInt("channelCount");
        sourceCount = tag.getInt("sourceCount");
        heatsinkCount = tag.getInt("heatsinkCount");
        List<BlockPos> savedPorts = loadPositions(tag, "ports");
        ports = orderedPorts(savedPorts.isEmpty() ? loadLegacyPositions(tag, "p", "portCount") : savedPorts);
        rods.clear();
        rods.addAll(loadPositions(tag, "rods"));
        if (rods.isEmpty()) {
            rods.addAll(loadLegacyPositions(tag, "r", "rodCount"));
        }
        rodCount = rods.size();
        if (rodCount == 0 || sourceCount <= 0) {
            assembled = false;
        }
        rebuildFluidPorts();
    }

    @Override
    public CompoundTag getClientSyncTag() {
        CompoundTag tag = super.getClientSyncTag();
        tag.putBoolean("assembled", assembled);
        tag.putInt("rodCount", rodCount);
        tag.putLong("coreHeatL", coreHeat);
        tag.putLong("hullHeatL", hullHeat);
        tag.putDouble("flux", flux);
        tag.putDouble("processTime", processTime);
        tag.putDouble("progress", progress);
        tag.putInt("typeLoaded", typeLoaded);
        tag.putInt("amountLoaded", amountLoaded);
        tag.putDouble("rodLevel", rodLevel);
        tag.putDouble("rodTarget", rodTarget);
        tag.putLong("coreHeatCapacityL", coreHeatCapacity);
        return tag;
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        super.handleClientSyncTag(tag);
        if (tag.contains("assembled")) assembled = tag.getBoolean("assembled");
        if (tag.contains("rodCount")) rodCount = tag.getInt("rodCount");
        if (tag.contains("coreHeatL")) coreHeat = tag.getLong("coreHeatL");
        if (tag.contains("hullHeatL")) hullHeat = tag.getLong("hullHeatL");
        if (tag.contains("flux")) flux = tag.getDouble("flux");
        if (tag.contains("processTime")) processTime = tag.getDouble("processTime");
        if (tag.contains("progress")) progress = tag.getDouble("progress");
        if (tag.contains("typeLoaded")) typeLoaded = tag.getInt("typeLoaded");
        if (tag.contains("amountLoaded")) amountLoaded = tag.getInt("amountLoaded");
        if (tag.contains("rodLevel")) rodLevel = tag.getDouble("rodLevel");
        if (tag.contains("rodTarget")) rodTarget = tag.getDouble("rodTarget");
        if (tag.contains("coreHeatCapacityL")) {
            coreHeatCapacity = Math.max(CORE_HEAT_CAPACITY_BASE, tag.getLong("coreHeatCapacityL"));
        }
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

    @Override
    public void serializeLegacyBufPacket(FriendlyByteBuf data) {
        data.writeBoolean(false);
        writeLegacyLoadedTileBinary(data);
        data.writeInt(rodCount);
        data.writeLong(coreHeat);
        data.writeLong(hullHeat);
        data.writeDouble(flux);
        data.writeDouble(processTime);
        data.writeDouble(progress);
        data.writeInt(typeLoaded);
        data.writeInt(amountLoaded);
        data.writeDouble(rodLevel);
        data.writeDouble(rodTarget);
        data.writeLong(coreHeatCapacity);
        writeTank(data, coolantTank);
        writeTank(data, hotCoolantTank);
    }

    @Override
    public void deserializeLegacyBufPacket(FriendlyByteBuf data) {
        if (data.readBoolean()) {
            return;
        }
        readLegacyLoadedTileBinary(data);
        rodCount = data.readInt();
        coreHeat = data.readLong();
        hullHeat = data.readLong();
        flux = data.readDouble();
        processTime = data.readDouble();
        progress = data.readDouble();
        typeLoaded = data.readInt();
        amountLoaded = data.readInt();
        rodLevel = data.readDouble();
        rodTarget = data.readDouble();
        coreHeatCapacity = Math.max(CORE_HEAT_CAPACITY_BASE, data.readLong());
        readTank(data, coolantTank);
        readTank(data, hotCoolantTank);
    }

    @Override
    public String[] getFunctionInfo() {
        return ROR;
    }

    @Override
    public String provideRORValue(String name) {
        if ((RORInfo.PREFIX_VALUE + "rods").equals(name)) return "" + (int) (100 - rodLevel);
        if ((RORInfo.PREFIX_VALUE + "coreheat").equals(name)) return "" + coreHeat;
        if ((RORInfo.PREFIX_VALUE + "hullheat").equals(name)) return "" + hullHeat;
        if ((RORInfo.PREFIX_VALUE + "coldbuf").equals(name)) return Integer.toString(coolantTank.getFill());
        if ((RORInfo.PREFIX_VALUE + "hotbuf").equals(name)) return Integer.toString(hotCoolantTank.getFill());
        if ((RORInfo.PREFIX_VALUE + "flux").equals(name)) return "" + (int) flux;
        if ((RORInfo.PREFIX_VALUE + "depletion").equals(name)) {
            return "" + getDepletionPercent();
        }
        return null;
    }

    @Override
    public String runRORFunction(String name, String[] params) {
        if ((RORInfo.PREFIX_FUNCTION + "setrods").equals(name) && params.length > 0) {
            rodTarget = RORInteractive.parseInt(params[0], 0, 100);
            setChanged();
            return null;
        }
        if ((RORInfo.PREFIX_FUNCTION + "jettison").equals(name)) {
            jettisonFuel();
            return null;
        }
        return null;
    }

    @Override
    public void provideExtraInfo(CompoundTag data) {
        data.putBoolean(CompatEnergyControl.B_ACTIVE, amountLoaded > 0);
        data.putLong(CompatEnergyControl.L_COREHEAT_C, coreHeat);
        data.putLong(CompatEnergyControl.L_HULLHEAT_C, hullHeat);
        data.putLong(CompatEnergyControl.L_CORE_CAPACITY_C, coreHeatCapacity);
        data.putLong(CompatEnergyControl.L_HULL_CAPACITY_C, HULL_HEAT_CAPACITY_BASE);
        data.putDouble(CompatEnergyControl.I_FLUX, flux);
        data.putDouble(CompatEnergyControl.D_ROD_TARGET_PERCENT, rodTarget);
        data.putDouble(CompatEnergyControl.D_ROD_LEVEL_PERCENT, rodLevel);
        data.putInt(CompatEnergyControl.I_FUEL_AMOUNT, amountLoaded);
        data.putDouble(CompatEnergyControl.D_PROCESS_PROGRESS, progress);
        data.putDouble(CompatEnergyControl.D_PROCESS_TIME, processTime);
        CompatEnergyControl.putTypedTankInfo(data, CompatEnergyControl.S_PWR_COOLANT, coolantTank);
        CompatEnergyControl.putTypedTankInfo(data, CompatEnergyControl.S_PWR_HOT_COOLANT, hotCoolantTank);
        int progressPercent = getDepletionPercent();
        data.putInt(CompatEnergyControl.I_PROGRESS, progressPercent);
        data.putDouble(CompatEnergyControl.D_DEPLETION_PERCENT, progressPercent);
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        itemHandler = com.hbm.ntm.util.MachineItemCapability.create(() -> new AccessibleItemHandler());
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        itemHandler.invalidate();
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.ITEM_HANDLER) {
            return itemHandler.cast();
        }
        return super.getCapability(capability, side);
    }

    private boolean tickServer(Level level) {
        // The source counts down even while the structure is open.
        if (!surroundingChunksLoaded(level)) {
            unloadDelay = 60;
        } else if (unloadDelay > 0) {
            unloadDelay--;
        }
        if (!assembled) {
            return false;
        }
        long oldCore = coreHeat;
        long oldHull = hullHeat;
        double oldFlux = flux;
        int oldInput = coolantTank.getFill();
        int oldOutput = hotCoolantTank.getFill();
        double oldLevel = rodLevel;
        double oldProgress = progress;
        double oldProcessTime = processTime;
        int oldType = typeLoaded;
        int oldAmount = amountLoaded;
        // The network tick already subscribed the hot provider on every face.
        // Only the direct receiver half remains, in the original port order.
        for (int i = 0; hotCoolantTank.getFill() > 0 && i < fluidPorts.size(); i++) {
            HbmFluidUtil.tryProvideDirectlyToPort(level, worldPosition, fluidPorts.get(i),
                    hotCoolantTank.getTankType(), hotCoolantTank.getPressure(), this);
        }
        if (unloadDelay > 0) {
            coreHeat = 0;
            hullHeat = 0;
            return oldCore != 0 || oldHull != 0 || oldOutput != hotCoolantTank.getFill();
        }
        loadFuelFromSlot();
        approachRods();
        int newFlux = sourceCount * 20;
        if (typeLoaded != -1 && amountLoaded > 0) {
            if (level.getGameTime() % 100L == 0L) {
                SatelliteRayScan.reportEvent(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(),
                        RayEvent.INFO_NUCLEAR, 200);
            }
            PWRFuelRuntime.Type fuel = PWRFuelRuntime.type(typeLoaded);
            double usedRods = getTotalProcessMultiplier();
            double fluxPerRod = flux / rodCount;
            double outputPerRod = fuel.curve().eval(fluxPerRod);
            double totalOutput = outputPerRod * amountLoaded * usedRods;
            double totalHeatOutput = totalOutput * fuel.heatEmission();
            // The legacy PWR applies the moderator multiplier to heat as well
            // as to the next tick's flux, but only while coolant is present.
            // Keep that ordering: the fuel curve above still sees the previous
            // tick's flux, exactly as TileEntityPWRController did.
            PwrModeratorFluidTrait moderator = coolantTank.getTankType().getTrait(PwrModeratorFluidTrait.class);
            if (moderator != null && coolantTank.getFill() > 0) {
                totalHeatOutput *= moderator.getMultiplier();
            }
            coreHeat += totalHeatOutput;
            newFlux = (int) (newFlux + totalOutput);
            processTime = (int) fuel.yield();
            progress += totalOutput;
            if (progress >= processTime) {
                progress -= processTime;
                tryPushHotFuel(typeLoaded);
                amountLoaded--;
                setChanged();
            }
        }
        if (amountLoaded <= 0) {
            typeLoaded = -1;
        }
        if (amountLoaded > rodCount) {
            amountLoaded = rodCount;
        }
        moveCoreHeatToHull();
        updateCoolant();
        coreHeat *= 0.999D;
        hullHeat *= 0.999D;
        PwrModeratorFluidTrait moderator = coolantTank.getTankType().getTrait(PwrModeratorFluidTrait.class);
        if (moderator != null && coolantTank.getFill() > 0) {
            flux = newFlux * moderator.getMultiplier();
        } else {
            flux = newFlux;
        }
        if (coreHeat > coreHeatCapacity) {
            meltDown(level);
            return true;
        }
        return oldCore != coreHeat || oldHull != hullHeat || oldFlux != flux
                || oldInput != coolantTank.getFill() || oldOutput != hotCoolantTank.getFill()
                || oldLevel != rodLevel || oldProgress != progress || oldProcessTime != processTime
                || oldType != typeLoaded || oldAmount != amountLoaded;
    }

    private boolean surroundingChunksLoaded(Level level) {
        int chunkX = worldPosition.getX() >> 4;
        int chunkZ = worldPosition.getZ() >> 4;
        return level.hasChunk(chunkX, chunkZ)
                && level.hasChunk(chunkX + 2, chunkZ + 2)
                && level.hasChunk(chunkX + 2, chunkZ - 2)
                && level.hasChunk(chunkX - 2, chunkZ + 2)
                && level.hasChunk(chunkX - 2, chunkZ - 2);
    }

    private void meltDown(Level level) {
        assembled = false;
        typeLoaded = -1;
        amountLoaded = 0;
        progress = 0.0D;
        processTime = 0.0D;
        coreHeat = 0;
        hullHeat = 0;
        coolantTank.setFill(0);
        hotCoolantTank.setFill(0);
        level.destroyBlock(worldPosition, false);

        double x = 0.0D;
        double y = 0.0D;
        double z = 0.0D;
        int count = 0;
        BlockState corium = ModBlocks.CORIUM_BLOCK.get() instanceof LegacyCoriumFiniteBlock finiteCorium
                ? finiteCorium.legacyState(LegacyCoriumFiniteBlock.LEGACY_RBMK_META)
                : ModBlocks.CORIUM_BLOCK.get().defaultBlockState();
        for (BlockPos rod : rods) {
            if (level.getBlockEntity(rod) instanceof PWRAssembledBlockEntity assembledBlock) {
                assembledBlock.suppressRestore();
            }
            level.setBlock(rod, corium, Block.UPDATE_ALL);
            x += rod.getX() + 0.5D;
            y += rod.getY() + 0.5D;
            z += rod.getZ() + 0.5D;
            count++;
        }
        if (count > 0) {
            x /= count;
            y /= count;
            z /= count;
        } else {
            x = worldPosition.getX() + 0.5D;
            y = worldPosition.getY() + 0.5D;
            z = worldPosition.getZ() + 0.5D;
        }
        level.explode(null, x, y, z, 15.0F, true, Level.ExplosionInteraction.BLOCK);
    }

    private void setup(Map<BlockPos, BlockState> parts, Set<BlockPos> rodPositions) {
        rodCount = 0;
        connections = 0;
        connectionsControlled = 0;
        heatexCount = 0;
        channelCount = 0;
        heatsinkCount = 0;
        sourceCount = 0;
        List<BlockPos> portPositions = new ArrayList<>();
        rods.clear();
        int connectionsDouble = 0;
        int connectionsControlledDouble = 0;
        for (Map.Entry<BlockPos, BlockState> entry : parts.entrySet()) {
            BlockState state = entry.getValue();
            if (isPwrFuel(state)) {
                rodCount++;
            } else if (isPwrHeatex(state)) {
                heatexCount++;
            } else if (isPwrChannel(state)) {
                channelCount++;
            } else if (isPwrHeatsink(state)) {
                heatsinkCount++;
            } else if (isPwrSource(state)) {
                sourceCount++;
            } else if (isPwrPort(state)) {
                portPositions.add(entry.getKey().immutable());
            }
        }
        ports = orderedPorts(portPositions);
        for (BlockPos fuelPos : rodPositions) {
            rods.add(fuelPos.immutable());
            for (Direction direction : FACES) {
                boolean controlled = false;
                for (int i = 1; i < 16; i++) {
                    BlockPos check = fuelPos.relative(direction, i);
                    BlockState atPos = parts.get(check);
                    if (atPos == null || isPwrCasing(atPos)) {
                        break;
                    }
                    if (isPwrControl(atPos)) {
                        controlled = true;
                    }
                    if (isPwrFuel(atPos)) {
                        if (controlled) {
                            connectionsControlledDouble++;
                        } else {
                            connectionsDouble++;
                        }
                        break;
                    }
                    if (isPwrReflector(atPos)) {
                        if (controlled) {
                            connectionsControlledDouble += 2;
                        } else {
                            connectionsDouble += 2;
                        }
                        break;
                    }
                }
            }
        }
        connections = connectionsDouble / 2;
        connectionsControlled = connectionsControlledDouble / 2;
        heatsinkCount = Math.min(heatsinkCount, 80);
        coreHeatCapacity = CORE_HEAT_CAPACITY_BASE + heatsinkCount * (CORE_HEAT_CAPACITY_BASE / 20L);
    }

    @Nullable
    private AssemblyResult scanAssembly(Level level, Player player) {
        Map<BlockPos, BlockState> parts = new HashMap<>();
        Set<BlockPos> rods = new HashSet<>();
        Set<BlockPos> gaps = new HashSet<>();
        boolean hasSource = false;
        Direction facing = getBlockState().hasProperty(HorizontalMachineBlock.FACING)
                ? getBlockState().getValue(HorizontalMachineBlock.FACING)
                : Direction.NORTH;
        BlockPos start = worldPosition.relative(facing.getOpposite());
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start);
        parts.put(worldPosition.immutable(), getBlockState());
        while (!queue.isEmpty()) {
            BlockPos pos = queue.removeFirst();
            if (parts.containsKey(pos) || gaps.contains(pos)) {
                continue;
            }
            if (parts.size() >= MAX_SIZE) {
                sendAssemblyErrorMarker(player, "text.hbm_ntm_rebirth.77156dc0636b", pos);
                return null;
            }
            // Never force a chunk load while tracing an open structure.
            if (!HbmRegistryUtil.isBlockLoaded(level, pos)) {
                sendAssemblyErrorMarker(player, "", pos);
                return null;
            }
            BlockState state = level.getBlockState(pos);
            if (isValidCasing(state)) {
                parts.put(pos.immutable(), state);
                continue;
            }
            if (isValidCore(state)) {
                parts.put(pos.immutable(), state);
                if (isPwrFuel(state)) {
                    rods.add(pos.immutable());
                }
                hasSource |= isPwrSource(state);
                for (Direction direction : FACES) {
                    BlockPos next = pos.relative(direction);
                    if (!parts.containsKey(next)) {
                        queue.add(next);
                    }
                }
                continue;
            }
            gaps.add(pos);
        }
        if (!gaps.isEmpty()) {
            sendAssemblyErrorMarkers(player, "text.hbm_ntm_rebirth.a3f6f91b093f", gaps);
        }
        if (rods.isEmpty()) {
            sendAssemblyErrorMarker(player, "text.hbm_ntm_rebirth.93d80d24e2e0", worldPosition);
        }
        if (!hasSource) {
            sendAssemblyErrorMarker(player, "text.hbm_ntm_rebirth.28ae09a8bb39", worldPosition);
        }
        return gaps.isEmpty() && !rods.isEmpty() && hasSource ? new AssemblyResult(parts, rods) : null;
    }

    private void loadFuelFromSlot() {
        ItemStack input = items.getStackInSlot(SLOT_FUEL_INPUT);
        if (input.isEmpty()) {
            return;
        }
        int index = PWRFuelRuntime.fuelIndex(input);
        if (index < 0) {
            return;
        }
        if ((typeLoaded == -1 || amountLoaded <= 0) || (typeLoaded == index && amountLoaded < rodCount)) {
            typeLoaded = index;
            amountLoaded++;
            items.extractItem(SLOT_FUEL_INPUT, 1, false);
            setChanged();
        }
    }

    private void jettisonFuel() {
        typeLoaded = -1;
        amountLoaded = 0;
        progress = 0.0D;
        setChanged();
    }

    private void sendAssemblyErrorMarker(Player player, String message, BlockPos pos) {
        sendAssemblyErrorMarkers(player, message, Set.of(pos));
    }

    private void sendAssemblyErrorMarkers(Player player, String message, Set<BlockPos> positions) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        CompoundTag data = new CompoundTag();
        data.putString("type", ParticleUtil.TYPE_MARKER);
        data.putInt("color", 0xff0000);
        data.putInt("expires", 5_000);
        data.putDouble("dist", 128D);
        data.putString("label", message);
        // Keep the ordinary marker as the first position. All remaining gaps
        // share the same recipient, label, appearance and five-second lifetime.
        var iterator = positions.iterator();
        BlockPos pos = iterator.next();
        if (iterator.hasNext()) {
            long[] extra = new long[positions.size() - 1];
            for (int i = 0; i < extra.length; i++) {
                extra[i] = iterator.next().asLong();
            }
            data.putLongArray(ParticleUtil.MARKER_EXTRA_POSITIONS, extra);
        }
        ModMessages.sendAuxParticle(serverPlayer, pos.getX(), pos.getY(), pos.getZ(), data);
    }

    private void tryPushHotFuel(int index) {
        ItemStack product = PWRFuelRuntime.hotProduct(index);
        if (product.isEmpty()) {
            return;
        }
        ItemStack output = items.getStackInSlot(SLOT_HOT_OUTPUT);
        if (output.isEmpty()) {
            items.setStackInSlot(SLOT_HOT_OUTPUT, product.copy());
        } else if (ItemStack.isSameItem(output, product) && output.getCount() < output.getMaxStackSize()) {
            output.grow(product.getCount());
            items.setStackInSlot(SLOT_HOT_OUTPUT, output);
        }
    }

    private void approachRods() {
        if (Math.abs(rodLevel - rodTarget) < 1) {
            rodLevel = rodTarget;
        } else if (rodTarget > rodLevel) {
            rodLevel++;
        } else if (rodTarget < rodLevel) {
            rodLevel--;
        }
    }

    private void moveCoreHeatToHull() {
        double coreCoolingApproach = getXOverE((double) heatexCount * 5.0D / (double) getRodCountForCoolant(),
                2.0D) / 2.0D;
        long average = (coreHeat + hullHeat) / 2L;
        coreHeat -= (coreHeat - average) * coreCoolingApproach;
        hullHeat -= (hullHeat - average) * coreCoolingApproach;
    }

    private void updateCoolant() {
        if (hullHeat <= 0 || coolantTank.getFill() <= 0 || hotCoolantTank.getSpace() <= 0) {
            return;
        }
        HeatableFluidTrait trait = coolantTank.getTankType().getTrait(HeatableFluidTrait.class);
        double efficiency = trait == null ? 0.0D : trait.getEfficiency(HeatingType.PWR);
        if (efficiency <= 0.0D || !Double.isFinite(efficiency)) {
            return;
        }
        HeatingStep step = trait.getFirstStep();
        if (!validHeatingStep(step) || step.producedType() != hotCoolantTank.getTankType()) {
            return;
        }
        double coolingEff = channelCount / (double) getRodCountForCoolant() * 0.1D;
        if (coolingEff > 1.0D) {
            coolingEff = 1.0D;
        }
        int heatToUse = (int) Math.min(Math.min(hullHeat, (long) (hullHeat * coolingEff * efficiency)), 2_000_000_000L);
        int coolCycles = coolantTank.getFill() / step.amountRequired();
        int hotCycles = (hotCoolantTank.getMaxFill() - hotCoolantTank.getFill()) / step.amountProduced();
        int heatCycles = heatToUse / step.heatRequired();
        int cycles = Math.min(coolCycles, Math.min(hotCycles, heatCycles));
        hullHeat -= step.heatRequired() * cycles;
        coolantTank.setFill(coolantTank.getFill() - step.amountRequired() * cycles);
        hotCoolantTank.setFill(hotCoolantTank.getFill() + step.amountProduced() * cycles);
    }

    private void setupTanks() {
        HeatableFluidTrait trait = coolantTank.getTankType().getTrait(HeatableFluidTrait.class);
        double efficiency = trait == null ? 0.0D : trait.getEfficiency(HeatingType.PWR);
        if (!Double.isFinite(efficiency)) {
            return;
        }
        if (efficiency <= 0.0D) {
            coolantTank.setTankType(HbmFluids.NONE);
            hotCoolantTank.setTankType(HbmFluids.NONE);
            return;
        }
        HeatingStep step = trait.getFirstStep();
        // An incomplete custom definition must not relabel (and empty) stored output.
        if (validHeatingStep(step)) {
            hotCoolantTank.setTankType(step.producedType());
        }
    }

    private static boolean validHeatingStep(@Nullable HeatingStep step) {
        return step != null && step.amountRequired() > 0 && step.amountProduced() > 0 && step.heatRequired() > 0
                && step.producedType() != null && step.producedType() != HbmFluids.NONE;
    }

    private boolean updatePwrTankTypesFromIdentifier() {
        FluidType oldCoolantType = coolantTank.getTankType();
        FluidType oldHotType = hotCoolantTank.getTankType();
        int oldCoolantFill = coolantTank.getFill();
        int oldHotFill = hotCoolantTank.getFill();
        boolean changed = setFluidTankTypeFromIdentifierSlot(items, SLOT_IDENTIFIER, coolantTank);
        setupTanks();
        return changed
                || oldCoolantType != coolantTank.getTankType()
                || oldHotType != hotCoolantTank.getTankType()
                || oldCoolantFill != coolantTank.getFill()
                || oldHotFill != hotCoolantTank.getFill();
    }

    private int getRodCountForCoolant() {
        return rodCount + (int) Math.ceil(heatsinkCount / 4.0D);
    }

    private double getTotalProcessMultiplier() {
        double totalConnections = connections + connectionsControlled * (1.0D - (rodLevel / 100.0D));
        return connectinFunc(totalConnections);
    }

    private double connectinFunc(double connectionCount) {
        return connectionCount / 10.0D * (1.0D - getXOverE(connectionCount, 300.0D))
                + connectionCount / 150.0D * getXOverE(connectionCount, 300.0D);
    }

    private double getXOverE(double x, double d) {
        return 1.0D - Math.pow(Math.E, -x / d);
    }

    private static boolean isValidCore(BlockState state) {
        return isPwrFuel(state) || isPwrControl(state) || isPwrChannel(state)
                || isPwrHeatex(state) || isPwrHeatsink(state) || isPwrSource(state);
    }

    private static boolean isValidCasing(BlockState state) {
        return isPwrCasing(state) || isPwrReflector(state) || isPwrPort(state);
    }

    private static boolean isPwrFuel(BlockState state) {
        return state.is(ModBlocks.PWR_FUEL.get());
    }

    private static boolean isPwrControl(BlockState state) {
        return state.is(ModBlocks.PWR_CONTROL.get());
    }

    private static boolean isPwrChannel(BlockState state) {
        return state.is(ModBlocks.PWR_CHANNEL.get());
    }

    private static boolean isPwrHeatex(BlockState state) {
        return state.is(ModBlocks.PWR_HEATEX.get());
    }

    private static boolean isPwrHeatsink(BlockState state) {
        return state.is(ModBlocks.PWR_HEATSINK.get());
    }

    private static boolean isPwrSource(BlockState state) {
        return state.is(ModBlocks.PWR_NEUTRON_SOURCE.get());
    }

    private static boolean isPwrReflector(BlockState state) {
        return state.is(ModBlocks.PWR_REFLECTOR.get());
    }

    private static boolean isPwrCasing(BlockState state) {
        return state.is(ModBlocks.PWR_CASING.get());
    }

    private static boolean isPwrPort(BlockState state) {
        return state.is(ModBlocks.PWR_PORT.get());
    }

    private static void savePositions(CompoundTag tag, String key, Collection<BlockPos> positions) {
        ListTag list = new ListTag();
        for (BlockPos pos : positions) {
            CompoundTag entry = new CompoundTag();
            entry.putInt("x", pos.getX());
            entry.putInt("y", pos.getY());
            entry.putInt("z", pos.getZ());
            list.add(entry);
        }
        tag.put(key, list);
    }

    private static List<BlockPos> loadPositions(CompoundTag tag, String key) {
        List<BlockPos> positions = new ArrayList<>();
        ListTag list = tag.getList(key, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            positions.add(new BlockPos(entry.getInt("x"), entry.getInt("y"), entry.getInt("z")));
        }
        return positions;
    }

    private static void saveLegacyPositions(CompoundTag tag, String prefix, String countKey, Collection<BlockPos> positions) {
        tag.putInt(countKey, positions.size());
        int i = 0;
        for (BlockPos pos : positions) {
            tag.putIntArray(prefix + i++, new int[] {pos.getX(), pos.getY(), pos.getZ()});
        }
    }

    private static List<BlockPos> loadLegacyPositions(CompoundTag tag, String prefix, String countKey) {
        List<BlockPos> positions = new ArrayList<>();
        int count = tag.getInt(countKey);
        for (int i = 0; i < count; i++) {
            String key = prefix + i;
            if (tag.contains(key, Tag.TAG_INT_ARRAY)) {
                int[] pos = tag.getIntArray(key);
                if (pos.length >= 3) {
                    positions.add(new BlockPos(pos[0], pos[1], pos[2]));
                }
            }
        }
        return positions;
    }

    private static void writeTank(FriendlyByteBuf data, HbmFluidTank tank) {
        com.hbm.ntm.fluid.LegacyFluidTankPacket.write(data, tank);
    }

    private static void readTank(FriendlyByteBuf data, HbmFluidTank tank) {
        com.hbm.ntm.fluid.LegacyFluidTankPacket.read(data, tank);
    }

    private static boolean hasLegacyTankKey(CompoundTag tag, String key) {
        return tag.contains(key) || tag.contains(key + "_type") || tag.contains(key + "_type_id");
    }

    private record AssemblyResult(Map<BlockPos, BlockState> parts, Set<BlockPos> rods) {
    }

    private class AccessibleItemHandler implements IItemHandler {
        @Override
        public int getSlots() {
            return AUTOMATION_SLOTS.length;
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            int mapped = map(slot);
            return mapped < 0 ? ItemStack.EMPTY : items.getStackInSlot(mapped);
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            int mapped = map(slot);
            return isLoaded() && mapped == SLOT_FUEL_INPUT && PWRFuelRuntime.isFuel(stack)
                    ? items.insertItem(mapped, stack, simulate)
                    : stack;
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            int mapped = map(slot);
            return isLoaded() && mapped == SLOT_HOT_OUTPUT ? items.extractItem(mapped, amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            int mapped = map(slot);
            return mapped < 0 ? 0 : items.getSlotLimit(mapped);
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            int mapped = map(slot);
            return isLoaded() && mapped == SLOT_FUEL_INPUT && PWRFuelRuntime.isFuel(stack);
        }

        private int map(int slot) {
            return slot >= 0 && slot < AUTOMATION_SLOTS.length ? AUTOMATION_SLOTS[slot] : -1;
        }
    }
}
