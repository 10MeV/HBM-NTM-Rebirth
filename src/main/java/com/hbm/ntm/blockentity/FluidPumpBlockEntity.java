package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.block.LegacyLookOverlay;
import com.hbm.ntm.api.block.LegacyLookOverlayLines;
import com.hbm.ntm.block.HbmFluidNodeBlock;
import com.hbm.ntm.block.HorizontalMachineBlock;
import com.hbm.ntm.block.NetworkBlockUpdates;
import com.hbm.ntm.energy.HbmEnergyReceiver;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidPortSubscriptionTracker;
import com.hbm.ntm.fluid.HbmFluidSideMode;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluidUtil.FluidPort;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.HbmStandardFluidTransceiver;
import com.hbm.ntm.multiblock.LegacyMultiblockOffsets;
import com.hbm.ntm.menu.FluidPumpMenu;
import com.hbm.ntm.network.HbmLegacyControlReceiver;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.util.HbmRegistryUtil;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class FluidPumpBlockEntity extends HbmFluidNetworkBlockEntity
        implements MenuProvider, HbmStandardFluidTransceiver, HbmLegacyControlReceiver {
    private static final int DEFAULT_BUFFER_SIZE = 100;
    private static final int MAX_BUFFER_SIZE = 10_000;
    private static final String TAG_TANK = "t";
    private static final String TAG_PRIORITY = "p";
    private static final String TAG_BUFFER = "buffer";
    private static final String TAG_REDSTONE = "redstone";

    private final HbmFluidTank tank;
    private final HbmFluidPortSubscriptionTracker inputPortSubscriptions = new HbmFluidPortSubscriptionTracker();
    private final HbmFluidPortSubscriptionTracker outputPortSubscriptions = new HbmFluidPortSubscriptionTracker();
    private int bufferSize = DEFAULT_BUFFER_SIZE;
    private HbmEnergyReceiver.ConnectionPriority priority = HbmEnergyReceiver.ConnectionPriority.NORMAL;
    private boolean redstone;
    private Direction cachedInputSide;
    private FluidPort cachedInputPort;
    private Direction cachedOutputSide;
    private FluidPort cachedOutputPort;

    public FluidPumpBlockEntity(BlockPos pos, BlockState state) {
        this(pos, state, new HbmFluidTank(HbmFluids.NONE, DEFAULT_BUFFER_SIZE));
    }

    private FluidPumpBlockEntity(BlockPos pos, BlockState state, HbmFluidTank tank) {
        this(ModBlockEntities.FLUID_PUMP.get(), pos, state, tank);
    }

    protected FluidPumpBlockEntity(net.minecraft.world.level.block.entity.BlockEntityType<?> type,
            BlockPos pos, BlockState state, HbmFluidTank tank) {
        super(type, pos, state, List.of(tank));
        this.tank = tank;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FluidPumpBlockEntity pump) {
        if (level.isClientSide) {
            return;
        }

        boolean changed = pump.normalizeBuffer();
        boolean powered = pump.sampleRedstone(level, pos);
        if (pump.redstone != powered) {
            pump.redstone = powered;
            pump.invalidateFluidHandlers();
            pump.notifyFluidNeighbors();
            changed = true;
        }

        pump.refreshPumpPorts();

        if (changed) {
            pump.setChanged();
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
        pump.networkPackNT(pump.syncRange());
    }

    public HbmFluidTank getTank() {
        return tank;
    }

    public int getBufferSize() {
        return bufferSize;
    }

    public int getPressure() {
        return tank.getPressure();
    }

    public HbmEnergyReceiver.ConnectionPriority getPriority() {
        return priority;
    }

    public boolean isRedstoneBlocked() {
        return redstone;
    }

    @Override
    public LegacyLookOverlay getLookOverlay(Level level, BlockPos viewedPos) {
        java.util.ArrayList<net.minecraft.network.chat.Component> lines = new java.util.ArrayList<>();
        lines.add(LegacyLookOverlayLines.pumpLine(tank, bufferSize));
        lines.add(LegacyLookOverlayLines.priority(priority));
        if (tank.getFill() > 0) {
            lines.add(LegacyLookOverlayLines.buffered(tank.getFill()));
        }
        return LegacyLookOverlay.forBlock(this, lines);
    }

    public boolean setIdentifiedType(FluidType type) {
        FluidType next = type == null ? HbmFluids.NONE : type;
        if (tank.getTankType() == next) {
            return false;
        }
        tank.setTankType(next);
        normalizeInputCapacity();
        invalidateFluidHandlers();
        notifyFluidNeighbors();
        onFluidContentsChanged();
        return true;
    }

    public void setBufferSize(int bufferSize) {
        int clamped = Math.max(0, Math.min(MAX_BUFFER_SIZE, bufferSize));
        if (this.bufferSize != clamped) {
            boolean inputChanged = (this.bufferSize == 0) != (clamped == 0);
            this.bufferSize = clamped;
            normalizeBuffer();
            if (inputChanged) {
                invalidateFluidHandlers();
                notifyExternalFace(inputSide());
            }
            onFluidContentsChanged();
        }
    }

    public void setPressure(int pressure) {
        int previous = tank.getPressure();
        tank.withPressure(pressure);
        if (previous != tank.getPressure()) {
            normalizeInputCapacity();
            invalidateFluidHandlers();
            notifyExternalFace(inputSide());
            notifyExternalFace(outputSide());
            onFluidContentsChanged();
        }
    }

    public void setPriority(HbmEnergyReceiver.ConnectionPriority priority) {
        HbmEnergyReceiver.ConnectionPriority next = priority == null
                ? HbmEnergyReceiver.ConnectionPriority.NORMAL
                : priority;
        if (this.priority != next) {
            this.priority = next;
            setChanged();
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable(getBlockState().getBlock().getDescriptionId());
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new FluidPumpMenu(containerId, inventory, this);
    }

    @Override
    public boolean hasPermission(ServerPlayer player) {
        return player.distanceToSqr(worldPosition.getX() + 0.5D,
                worldPosition.getY() + 0.5D,
                worldPosition.getZ() + 0.5D) <= 128.0D;
    }

    @Override
    public void receiveControl(CompoundTag data) {
        if (data.contains("capacity")) {
            setBufferSize(data.getInt("capacity"));
        }
        if (data.contains("pressure")) {
            setPressure(HbmFluidTank.clampPressure(data.getByte("pressure")));
        }
        if (data.contains("priority")) {
            HbmEnergyReceiver.ConnectionPriority[] values = HbmEnergyReceiver.ConnectionPriority.values();
            int ordinal = data.getByte("priority");
            setPriority(ordinal >= 0 && ordinal < values.length
                    ? values[ordinal]
                    : HbmEnergyReceiver.ConnectionPriority.NORMAL);
        }
    }

    @Override
    public List<HbmFluidTank> getReceivingTanks() {
        return bufferSize == 0 || bufferSize < tank.getFill() ? List.of() : super.getAllTanks();
    }

    @Override
    public List<HbmFluidTank> getSendingTanks() {
        return redstone ? List.of() : super.getAllTanks();
    }

    @Override
    public long transferFluid(FluidType type, int pressure, long amount) {
        if (amount <= 0L || bufferSize <= tank.getFill() || !tank.canAccept(type, pressure)) {
            return amount;
        }
        int accepted = tank.fill(type, (int) Math.min(Integer.MAX_VALUE, amount), pressure, false);
        if (accepted > 0) {
            onFluidContentsChanged();
        }
        return amount - accepted;
    }

    @Override
    public void useUpFluid(FluidType type, int pressure, long amount) {
        long before = tank.getFill();
        HbmStandardFluidTransceiver.super.useUpFluid(type, pressure, amount);
        if (tank.getFill() != before) {
            normalizeBuffer();
            onFluidContentsChanged();
        }
    }

    @Override
    public HbmEnergyReceiver.ConnectionPriority getFluidPriority() {
        return priority;
    }

    @Override
    protected boolean shouldCreateFluidNode() {
        return false;
    }

    @Override
    public boolean canConnectFluid(FluidType type, Direction side) {
        return side != null
                && type != null
                && type != HbmFluids.NONE
                && type == tank.getTankType()
                && (side == inputSide() || side == outputSide());
    }

    @Override
    protected HbmFluidSideMode getFluidSideMode(@Nullable Direction side) {
        if (tank.getTankType() == HbmFluids.NONE) {
            return HbmFluidSideMode.NONE;
        }
        if (side == null) {
            if (bufferSize == 0) {
                return redstone ? HbmFluidSideMode.NONE : HbmFluidSideMode.OUTPUT;
            }
            return redstone ? HbmFluidSideMode.INPUT : HbmFluidSideMode.BOTH;
        }
        if (bufferSize > 0 && side == inputSide()) {
            return HbmFluidSideMode.INPUT;
        }
        if (!redstone && side == outputSide()) {
            return HbmFluidSideMode.OUTPUT;
        }
        return HbmFluidSideMode.NONE;
    }

    @Override
    protected int getInputPressure(@Nullable Direction side) {
        return tank.getPressure();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tank.writeToNbt(tag, TAG_TANK);
        tag.putByte(TAG_PRIORITY, (byte) priority.ordinal());
        tag.putInt(TAG_BUFFER, bufferSize);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (hasTankTag(tag, TAG_TANK)) {
            tank.readFromNbt(tag, TAG_TANK);
        }
        if (tag.contains(TAG_PRIORITY)) {
            HbmEnergyReceiver.ConnectionPriority[] values = HbmEnergyReceiver.ConnectionPriority.values();
            int ordinal = tag.getByte(TAG_PRIORITY);
            priority = ordinal >= 0 && ordinal < values.length
                    ? values[ordinal]
                    : HbmEnergyReceiver.ConnectionPriority.NORMAL;
        }
        if (tag.contains(TAG_BUFFER)) {
            bufferSize = Math.max(0, Math.min(MAX_BUFFER_SIZE, tag.getInt(TAG_BUFFER)));
        }
        // Source samples this from the world each tick; only t/p/buffer persist.
        redstone = false;
        normalizeBuffer();
        invalidateFluidHandlers();
    }

    @Override
    public CompoundTag getUpdateTag() {
        return getClientSyncTag();
    }

    @Override
    public CompoundTag getClientSyncTag() {
        CompoundTag tag = super.getClientSyncTag();
        tag.putByte(TAG_PRIORITY, (byte) priority.ordinal());
        tag.putInt(TAG_BUFFER, bufferSize);
        tag.putBoolean(TAG_REDSTONE, redstone);
        return tag;
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        super.handleClientSyncTag(tag);
        if (tag.contains(TAG_PRIORITY)) {
            HbmEnergyReceiver.ConnectionPriority[] values = HbmEnergyReceiver.ConnectionPriority.values();
            int ordinal = tag.getByte(TAG_PRIORITY);
            priority = ordinal >= 0 && ordinal < values.length
                    ? values[ordinal]
                    : HbmEnergyReceiver.ConnectionPriority.NORMAL;
        }
        if (tag.contains(TAG_BUFFER)) {
            bufferSize = Math.max(0, Math.min(MAX_BUFFER_SIZE, tag.getInt(TAG_BUFFER)));
        }
        if (tag.contains(TAG_REDSTONE)) {
            redstone = tag.getBoolean(TAG_REDSTONE);
        }
        normalizeBuffer();
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    protected void refreshPumpPorts() {
        if (level == null || level.isClientSide) {
            return;
        }
        HbmFluidTank activeReceivingTank = bufferSize < tank.getFill() ? null : tank;
        inputPortSubscriptions.refreshReceiverNoReport(level, worldPosition, inputPort(), activeReceivingTank, this);
        // Legacy IFluidStandardSenderMK2#tryProvide added this pump to the
        // opposite Fluid Mk2 net whenever redstone allowed output, before it
        // considered the tank's available amount.  Keeping the empty provider
        // registered is necessary after a redstone recovery: the START-phase
        // net update may have consumed the last buffered fluid before this
        // following machine tick re-advertises the endpoint.
        HbmFluidTank activeSendingTank = !redstone ? tank : null;
        outputPortSubscriptions.refreshProviderIncludingEmptyNoReport(
                level, worldPosition, outputPort(), activeSendingTank, this);
    }

    @Override
    public void setRemoved() {
        detachPumpPortSubscriptions();
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        detachPumpPortSubscriptions();
        super.onChunkUnloaded();
    }

    private void detachPumpPortSubscriptions() {
        if (level == null || level.isClientSide) {
            return;
        }
        inputPortSubscriptions.detachAllTracked(level, worldPosition, this, null);
        outputPortSubscriptions.detachAllTracked(level, worldPosition, null, this);
    }

    @Override
    public void onFluidSettingsPasted() {
        normalizeInputCapacity();
        super.onFluidSettingsPasted();
        notifyFluidNeighbors();
    }

    private void notifyExternalFace(Direction side) {
        // Capacity and pressure alter Forge permissions, not the typed topology.
        // Rebuilding a native duct here would detach the outlet holding the excess.
        if (level == null || level.isClientSide) {
            return;
        }
        BlockPos neighbor = worldPosition.relative(side);
        if (HbmRegistryUtil.isBlockLoaded(level, neighbor)
                && !(level.getBlockState(neighbor).getBlock() instanceof HbmFluidNodeBlock)) {
            level.neighborChanged(neighbor, getBlockState().getBlock(), worldPosition);
        }
    }

    @Override
    protected void onForgeFluidTransfer() {
        // When shrinking, preserve the excess but don't allow a same-tick refill
        // into capacity that was just released by an external drain.
        normalizeBuffer();
        onFluidContentsChanged();
    }

    private void normalizeInputCapacity() {
        // Changing pressure or type can clear a previously overfilled tank.
        // A disabled inlet keeps its physical capacity until the next source tick.
        if (bufferSize > 0) {
            normalizeBuffer();
        }
    }

    protected boolean normalizeBuffer() {
        int nextBuffer = Math.max(tank.getFill(), bufferSize);
        if (nextBuffer == tank.getMaxFill()) {
            return false;
        }
        tank.changeTankSize(nextBuffer);
        return true;
    }

    private FluidPort port(Direction direction) {
        return new FluidPort(new BlockPos(direction.getStepX(), direction.getStepY(), direction.getStepZ()), direction);
    }

    private FluidPort inputPort() {
        Direction side = inputSide();
        if (cachedInputPort == null || cachedInputSide != side) {
            cachedInputSide = side;
            cachedInputPort = port(side);
        }
        return cachedInputPort;
    }

    private FluidPort outputPort() {
        Direction side = outputSide();
        if (cachedOutputPort == null || cachedOutputSide != side) {
            cachedOutputSide = side;
            cachedOutputPort = port(side);
        }
        return cachedOutputPort;
    }

    protected Direction inputSide() {
        return LegacyMultiblockOffsets.legacyUpSide(facing());
    }

    protected Direction outputSide() {
        return inputSide().getOpposite();
    }

    private Direction facing() {
        BlockState state = getBlockState();
        return state.hasProperty(HorizontalMachineBlock.FACING)
                ? state.getValue(HorizontalMachineBlock.FACING)
                : Direction.SOUTH;
    }

    private static boolean hasTankTag(CompoundTag tag, String key) {
        return tag.contains(key) || tag.contains(key + "_type") || tag.contains(key + "_type_id");
    }

    protected boolean sampleRedstone(Level level, BlockPos pos) {
        return NetworkBlockUpdates.hasNeighborSignal(level, pos);
    }

    protected int syncRange() { return 15; }
}
