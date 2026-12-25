package com.hbm.ntm.blockentity;

import com.hbm.ntm.block.NetworkBlockUpdates;
import com.hbm.ntm.energy.HbmNetworkNode;
import com.hbm.ntm.energy.HbmEnergyReceiver;
import com.hbm.ntm.fluid.*;
import com.hbm.ntm.menu.FluidPumpMenu;
import com.hbm.ntm.multiblock.*;
import com.hbm.ntm.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.*;
import net.minecraftforge.common.util.LazyOptional;
import org.jetbrains.annotations.Nullable;
import java.util.List;
import java.util.Set;

/** FlowControlPump.TileEntityFlowControlPump: independent input/output typed ports. */
public class FlowControlPumpBlockEntity extends FluidPumpBlockEntity implements LegacyProxyDelegateProvider {
    private HbmFluidNode inputNode, outputNode;
    private HbmFluidNet inputNet, outputNet;
    private Direction nodeDirection;
    private boolean unloaded;
    private boolean working;
    private boolean topRail, bottomRail = true;
    private float rotor, prevRotor, rotorSpeed;
    private int observedFill;
    private final Port input = new Port(false), output = new Port(true);
    private static final ICapabilityProvider CLOSED = new ICapabilityProvider() {
        @Override public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) { return LazyOptional.empty(); }
    };

    public FlowControlPumpBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FLOW_CONTROL_PUMP.get(), pos, state, new HbmFluidTank(HbmFluids.NONE, 100));
    }
    public boolean operational() { return !unloaded && !isRemoved() && level != null
            && MultiblockHelper.isOperationalCoreLayoutComplete(level, worldPosition); }
    public Direction outputDirection() { return outputSide(); }
    @Override protected Direction inputSide() { return super.inputSide(); }
    @Override protected Direction outputSide() { return super.outputSide(); }
    public HbmFluidNet inputNetwork() { return inputNode == null ? null : inputNode.getFluidNet(); }
    public HbmFluidNet outputNetwork() { return outputNode == null ? null : outputNode.getFluidNet(); }
    public boolean hasTopRail() { return topRail; }
    public boolean hasBottomRail() { return bottomRail; }
    public float rotor(float partialTick) { return prevRotor + (rotor - prevRotor) * partialTick; }
    public boolean isWorking() { return working; }

    public static void serverTick(Level world, BlockPos pos, BlockState state, FlowControlPumpBlockEntity pump) {
        if (world.isClientSide) return;
        if (!pump.operational()) { pump.detachPorts(); return; }
        pump.observedFill = pump.getTank().getFill();
        FluidPumpBlockEntity.serverTick(world, pos, state, pump);
        // The packet must observe work done since the previous machine tick.
        pump.working = false;
    }
    @Override protected int syncRange() { return 50; }
    @Override public boolean isLoaded() { return operational(); }
    public static void clientTick(Level world, BlockPos pos, BlockState state, FlowControlPumpBlockEntity pump) {
        if (world.getGameTime() % 20 == 0) {
            pump.topRail = !world.isEmptyBlock(pos.above());
            pump.bottomRail = !world.isEmptyBlock(pos.below());
        }
        pump.rotorSpeed = net.minecraft.util.Mth.clamp(pump.rotorSpeed + (pump.working ? 1 : -1), 0, 30);
        pump.prevRotor = pump.rotor;
        pump.rotor += pump.rotorSpeed;
        if (pump.rotor >= 360) { pump.rotor -= 360; pump.prevRotor -= 360; }
    }
    @Override protected boolean sampleRedstone(Level world, BlockPos pos) {
        return NetworkBlockUpdates.hasNeighborSignal(world, pos)
                || NetworkBlockUpdates.hasNeighborSignal(world, pos.relative(inputSide()))
                || NetworkBlockUpdates.hasNeighborSignal(world, pos.relative(outputSide()));
    }
    @Override protected void refreshPumpPorts() {
        if (!operational()) { detachPorts(); return; }
        Direction direction = outputSide();
        FluidType type = getTank().getTankType();
        if (direction != nodeDirection || inputNode != null && inputNode.getFluidType() != type) {
            detachPorts(); nodeDirection = direction;
        }
        if (type == HbmFluids.NONE) return;
        inputNode = refreshNode(inputNode, inputSide(), type);
        outputNode = refreshNode(outputNode, outputSide(), type);
        HbmFluidNet in = inputNetwork(), out = outputNetwork();
        if (inputNet != in && inputNet != null) inputNet.removeReceiver(this);
        if (outputNet != out && outputNet != null) outputNet.removeProvider(this);
        inputNet = in; outputNet = out;
        if (in != null && in.isValid()) in.addReceiver(this);
        if (out != null && out.isValid()) {
            out.addProvider(this);
            outputNode.refreshExternalInputs(level, this, false);
        }
    }
    private HbmFluidNode refreshNode(HbmFluidNode node, Direction direction, FluidType type) {
        BlockPos at = worldPosition.relative(direction);
        if (node == null || node.isExpired() || HbmFluidNodespace.getNode(level, at, type) != node)
            return HbmFluidNodespace.createNode(level, new HbmFluidNode(at, type, Set.of(direction)));
        return node;
    }
    private void detachPorts() {
        if (inputNet != null) inputNet.removeReceiver(this);
        if (outputNet != null) outputNet.removeProvider(this);
        if (level != null && !level.isClientSide) {
            if (inputNode != null) HbmFluidNodespace.destroyNode(level, inputNode);
            if (outputNode != null) HbmFluidNodespace.destroyNode(level, outputNode);
        }
        inputNode = outputNode = null; inputNet = outputNet = null;
    }
    @Override public void onLoad() { unloaded = false; super.onLoad(); }
    @Override public void setRemoved() { detachPorts(); super.setRemoved(); }
    @Override public void onChunkUnloaded() { unloaded = true; detachPorts(); super.onChunkUnloaded(); }
    @Override public List<HbmFluidTank> getReceivingTanks() {
        return !operational() || isRedstoneBlocked() || getBufferSize() != getTank().getMaxFill() ? List.of() : super.getReceivingTanks();
    }
    @Override public List<HbmFluidTank> getSendingTanks() { return operational() ? super.getSendingTanks() : List.of(); }
    @Override public long getReceiverSpeed(FluidType type, int pressure) {
        return !operational() || isRedstoneBlocked() || getBufferSize() != getTank().getMaxFill() ? 0 : 1_000_000_000L;
    }
    @Override public long getProviderSpeed(FluidType type, int pressure) { return !operational() || isRedstoneBlocked() ? 0 : 1_000_000_000L; }
    @Override public long transferFluid(FluidType type, int pressure, long amount) {
        return getReceiverSpeed(type, pressure) == 0 ? amount : super.transferFluid(type, pressure, amount);
    }
    @Override public void useUpFluid(FluidType type, int pressure, long amount) {
        int before = getTank().getFill();
        super.useUpFluid(type, pressure, amount);
        if (getTank().getFill() < before) working = true;
    }
    @Override protected void onForgeFluidTransfer() {
        working |= getTank().getFill() < observedFill;
        super.onForgeFluidTransfer();
    }
    @Override protected void onFluidContentsChanged() {
        observedFill = getTank().getFill();
        super.onFluidContentsChanged();
    }
    @Override protected HbmFluidSideMode getFluidSideMode(@Nullable Direction side) {
        if (!operational() || isRedstoneBlocked() || getTank().getTankType() == HbmFluids.NONE) return HbmFluidSideMode.NONE;
        if (side == outputSide()) return HbmFluidSideMode.OUTPUT;
        if (side == inputSide() && getBufferSize() > 0 && getTank().getMaxFill() == getBufferSize()) return HbmFluidSideMode.INPUT;
        return HbmFluidSideMode.NONE;
    }
    @Override public boolean hasPermission(ServerPlayer player) {
        return operational() && player.containerMenu instanceof FluidPumpMenu menu && menu.getBlockEntity() == this && super.hasPermission(player);
    }
    @Override public ICapabilityProvider getLegacyProxyDelegate(BlockPos proxyPos) {
        if (proxyPos.equals(worldPosition.relative(inputSide()))) return input;
        if (proxyPos.equals(worldPosition.relative(outputSide()))) return output;
        return CLOSED;
    }
    private final class Port implements ICapabilityProvider, HbmStandardFluidReceiver, HbmFluidConnector {
        private final boolean sending;
        private Port(boolean sending) { this.sending = sending; }
        @Override public List<HbmFluidTank> getAllTanks() { return FlowControlPumpBlockEntity.this.getAllTanks(); }
        @Override public List<HbmFluidTank> getReceivingTanks() { return sending ? List.of() : FlowControlPumpBlockEntity.this.getReceivingTanks(); }
        @Override public long transferFluid(FluidType type, int pressure, long amount) { return sending ? amount : FlowControlPumpBlockEntity.this.transferFluid(type, pressure, amount); }
        @Override public HbmEnergyReceiver.ConnectionPriority getFluidPriority() { return getPriority(); }
        @Override public boolean canConnectFluid(FluidType type, Direction side) {
            return operational() && side == (sending ? outputSide() : inputSide()) && type == getTank().getTankType() && type != HbmFluids.NONE;
        }
        @Override public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
            return operational() && side == (sending ? outputSide() : inputSide())
                    ? FlowControlPumpBlockEntity.super.getCapability(capability, side) : LazyOptional.empty();
        }
    }
    @Override public CompoundTag getClientSyncTag() {
        CompoundTag tag = super.getClientSyncTag(); tag.putBoolean("isWorking", working); return tag;
    }
    @Override public void handleClientSyncTag(CompoundTag tag) { super.handleClientSyncTag(tag); working = tag.getBoolean("isWorking"); }
    @Override public void serializeLegacyBufPacket(FriendlyByteBuf data) {
        writeLegacyLoadedTileBinary(data);
        LegacyFluidTankPacket.write(data, getTank()); data.writeByte(getPriority().ordinal()).writeInt(getBufferSize())
                .writeBoolean(isRedstoneBlocked()).writeBoolean(working);
    }
    @Override public void deserializeLegacyBufPacket(FriendlyByteBuf data) {
        readLegacyLoadedTileBinary(data); LegacyFluidTankPacket.read(data, getTank());
        int ordinal = data.readByte();
        var values = HbmEnergyReceiver.ConnectionPriority.values();
        // Reuse the normal client settings application to preserve the shared pump fields.
        CompoundTag tag = super.getClientSyncTag();
        tag.putByte("p", (byte) (ordinal >= 0 && ordinal < values.length ? ordinal : 2));
        tag.putInt("buffer", data.readInt()); tag.putBoolean("redstone", data.readBoolean());
        super.handleClientSyncTag(tag); working = data.readBoolean();
    }
    @Override public AABB getRenderBoundingBox() { return new AABB(worldPosition.offset(-1, 0, -1), worldPosition.offset(2, 1, 2)); }
}
