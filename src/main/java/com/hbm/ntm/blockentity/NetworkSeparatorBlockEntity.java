package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.block.*;
import com.hbm.ntm.api.redstoneoverradio.*;
import com.hbm.ntm.block.HorizontalMachineBlock;
import com.hbm.ntm.block.NetworkBlockUpdates;
import com.hbm.ntm.energy.*;
import com.hbm.ntm.menu.NetworkSeparatorMenu;
import com.hbm.ntm.multiblock.*;
import com.hbm.ntm.network.*;
import com.hbm.ntm.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.*;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;
import java.util.*;

/** BlockNetworkSeparator.TileEntityNetworkSeparator, backed by two distinct UNINOS ports. */
public class NetworkSeparatorBlockEntity extends BlockEntity implements HbmEnergyReceiver, HbmEnergyProvider,
        HbmLoadedEnergy, HbmLegacyLoadedTile, HbmLegacyControlReceiver, MenuProvider,
        RORValueProvider, RORInteractive, LegacyLookOverlayProvider, LegacyProxyDelegateProvider {
    public static final long MAX_LIMIT = 10_000_000_000L;
    private final HbmLegacyLoadedTileState loaded = new HbmLegacyLoadedTileState();
    private long power;
    private long configuredLimit = 1000;
    private long actualLimit = 1000;
    private ConnectionPriority priority = ConnectionPriority.NORMAL;
    private boolean redstone;
    private long deltaTracker;
    private final long[] deltaTick = new long[20];
    private long deltaSecond;
    private HbmEnergyNode inputNode, outputNode;
    private HbmPowerNet inputNet, outputNet;
    private Direction nodeDirection;
    private boolean unloaded;
    private final Port input = new Port(false), output = new Port(true);
    private final RORDispatcher ror = RORDispatcher.builder()
            .value("deltatick", () -> Long.toString(getDeltaTick()))
            .value("deltasecond", () -> Long.toString(deltaSecond))
            .function("setpriority", params -> {
                if (params.length > 0) {
                    priority = ConnectionPriority.values()[RORInteractive.parseInt(params[0], 0, 2) + 1];
                    setChanged();
                }
                return null;
            }, "priority (0-2)")
            .function("setlimit", params -> {
                if (params.length > 0) { configuredLimit = RORInteractive.parseLong(params[0], 0, MAX_LIMIT); setChanged(); }
                return null;
            }, "limit")
            .build();

    public NetworkSeparatorBlockEntity(BlockPos pos, BlockState state) { super(ModBlockEntities.NETWORK_SEPARATOR.get(), pos, state); }
    public Direction outputDirection() { return LegacyMultiblockOffsets.legacyDownSide(getBlockState().getValue(HorizontalMachineBlock.FACING)); }
    public long getConfiguredLimit() { return configuredLimit; }
    public long getActualLimit() { return actualLimit; }
    public long getDeltaTick() { return deltaTick[19]; }
    public long getDeltaSecond() { return deltaSecond; }
    public boolean isRedstoneBlocked() { return redstone; }
    public HbmPowerNet inputNetwork() { return inputNode == null ? null : inputNode.getPowerNet(); }
    public HbmPowerNet outputNetwork() { return outputNode == null ? null : outputNode.getPowerNet(); }
    private boolean operational() { return !unloaded && !isRemoved() && level != null
            && MultiblockHelper.isOperationalCoreLayoutComplete(level, worldPosition); }

    public static void serverTick(Level level, BlockPos pos, BlockState state, NetworkSeparatorBlockEntity host) {
        if (level.isClientSide) return;
        if (!host.operational()) { host.detachPorts(); return; }
        host.refreshPorts();
        host.actualLimit = host.configuredLimit;
        HbmPowerNet net = host.outputNetwork();
        if (net != null && net.isValid()) {
            long demand = 0;
            for (var receiver : net.getReceiverSnapshot()) {
                long required = receiver instanceof NetworkSeparatorBlockEntity next ? next.actualLimit
                        : Math.max(0, Math.min(receiver.getMaxPower() - receiver.getPower(), receiver.getReceiverSpeed()));
                demand += Math.min(host.configuredLimit - demand, required);
                if (demand >= host.configuredLimit) break;
            }
            host.actualLimit = demand;
        }
        host.actualLimit = Math.max(host.actualLimit, host.power);
        long total = 0;
        for (long amount : host.deltaTick) total += amount;
        System.arraycopy(host.deltaTick, 1, host.deltaTick, 0, 19);
        host.deltaTick[19] = host.deltaTracker;
        host.deltaTracker = 0;
        host.deltaSecond = total;
        Direction dir = host.outputDirection();
        host.redstone = NetworkBlockUpdates.hasNeighborSignal(level, pos)
                || NetworkBlockUpdates.hasNeighborSignal(level, pos.relative(dir))
                || NetworkBlockUpdates.hasNeighborSignal(level, pos.relative(dir.getOpposite()));
        host.setChanged();
        host.networkPackNT(15);
    }

    private void refreshPorts() {
        Direction dir = outputDirection();
        if (dir != nodeDirection) { detachPorts(); nodeDirection = dir; }
        inputNode = refreshNode(inputNode, dir.getOpposite());
        outputNode = refreshNode(outputNode, dir);
        HbmPowerNet in = inputNetwork(), out = outputNetwork();
        if (inputNet != in && inputNet != null) inputNet.removeReceiver(this);
        if (outputNet != out && outputNet != null) outputNet.removeProvider(this);
        inputNet = in; outputNet = out;
        if (in != null && in.isValid()) in.addReceiver(this);
        if (out != null && out.isValid()) {
            out.addProvider(this);
            outputNode.refreshExternalInputs(level, this, true, false);
        }
    }
    private HbmEnergyNode refreshNode(HbmEnergyNode node, Direction direction) {
        BlockPos at = worldPosition.relative(direction);
        if (node == null || node.isExpired() || HbmEnergyNodespace.getNode(level, at) != node)
            return HbmEnergyNodespace.createNode(level, new HbmEnergyNode(at, Set.of(direction)));
        return node;
    }
    private void detachPorts() {
        if (inputNet != null) inputNet.removeReceiver(this);
        if (outputNet != null) outputNet.removeProvider(this);
        if (level != null && !level.isClientSide) {
            if (inputNode != null) HbmEnergyNodespace.destroyNode(level, inputNode);
            if (outputNode != null) HbmEnergyNodespace.destroyNode(level, outputNode);
        }
        inputNode = outputNode = null; inputNet = outputNet = null;
    }
    @Override public void onLoad() { unloaded = false; input.revive(); output.revive(); super.onLoad(); }
    @Override public void setRemoved() { detachPorts(); input.retire(); output.retire(); super.setRemoved(); }
    @Override public void onChunkUnloaded() { unloaded = true; detachPorts(); input.retire(); output.retire(); super.onChunkUnloaded(); }
    @Override public boolean isEnergyLoaded() { return operational(); }
    @Override public long getPower() { return power; }
    @Override public void setPower(long amount) { power = Math.max(0, amount); setChanged(); }
    @Override public long getMaxPower() { return actualLimit; }
    @Override public ConnectionPriority getPriority() { return priority; }
    @Override public long getReceiverSpeed() { return !operational() || redstone || configuredLimit < actualLimit ? 0 : actualLimit; }
    @Override public long getProviderSpeed() { return !operational() || redstone ? 0 : actualLimit; }
    @Override public long transferPower(long amount) {
        if (amount <= 0) return 0;
        long accepted = Math.min(amount, Math.min(getReceiverSpeed(), Math.max(0, actualLimit - power)));
        if (accepted > 0) setPower(power + accepted);
        return amount - accepted;
    }
    @Override public long usePower(long amount) {
        long used = Math.min(Math.max(0, amount), power);
        if (used > 0) { setPower(power - used); deltaTracker += used; }
        return used;
    }
    @Override public boolean allowDirectProvision() { return false; }
    @Override public boolean canConnectEnergy(@Nullable Direction side) {
        return side != null && (side == outputDirection() || side == outputDirection().getOpposite());
    }
    @Override public ICapabilityProvider getLegacyProxyDelegate(BlockPos proxyPos) {
        if (proxyPos.equals(worldPosition.relative(outputDirection()))) return output;
        if (proxyPos.equals(worldPosition.relative(outputDirection().getOpposite()))) return input;
        return new ICapabilityProvider() {
            @Override public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) { return LazyOptional.empty(); }
        };
    }
    private final class Port implements ICapabilityProvider, HbmEnergyConnector {
        private final boolean sending;
        private int generation;
        private LazyOptional<IEnergyStorage> view = LazyOptional.empty();
        private void retire() { generation++; view.invalidate(); view = LazyOptional.empty(); }
        private void revive() {
            retire();
            int lifetime = generation;
            view = LazyOptional.of(() -> new IEnergyStorage() {
            private boolean live() { return generation == lifetime && operational(); }
            @Override public int receiveEnergy(int max, boolean simulate) {
                if (sending || !live()) return 0;
                int accepted = HbmEnergyUtil.toForgeInt(Math.min(Math.max(0, max), Math.min(getReceiverSpeed(), Math.max(0, actualLimit - power))));
                if (!simulate) transferPower(accepted);
                return accepted;
            }
            @Override public int extractEnergy(int max, boolean simulate) {
                return sending && live()
                        ? HbmEnergyUtil.extractStoredPower(NetworkSeparatorBlockEntity.this, max, simulate) : 0;
            }
            @Override public int getEnergyStored() { return HbmEnergyUtil.toForgeInt(power); }
            @Override public int getMaxEnergyStored() { return HbmEnergyUtil.toForgeInt(actualLimit); }
            @Override public boolean canExtract() { return sending && live() && !redstone; }
            @Override public boolean canReceive() { return !sending && live() && getReceiverSpeed() > 0; }
        });
        }
        private Port(boolean sending) { this.sending = sending; revive(); }
        @Override public boolean canConnectEnergy(@Nullable Direction side) {
            return operational() && side == (sending ? outputDirection() : outputDirection().getOpposite());
        }
        @Override public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
            return capability == ForgeCapabilities.ENERGY && canConnectEnergy(side) ? view.cast() : LazyOptional.empty();
        }
    }
    @Override public String[] getFunctionInfo() { return ror.getFunctionInfo(); }
    @Override public String provideRORValue(String name) { return ror.provideValue(name); }
    @Override public String runRORFunction(String name, String[] params) { return ror.runFunction(name, params); }
    @Override public HbmLegacyLoadedTileState getLegacyLoadedTileState() { return loaded; }
    @Override public Component getDisplayName() { return Component.translatable(getBlockState().getBlock().getDescriptionId()); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        if (player instanceof ServerPlayer serverPlayer) syncToPlayer(serverPlayer);
        return new NetworkSeparatorMenu(id, inventory, this);
    }
    @Override public boolean hasPermission(ServerPlayer player) {
        return operational() && player.containerMenu instanceof NetworkSeparatorMenu menu && menu.getBlockEntity() == this
                && player.distanceToSqr(worldPosition.getX() + .5, worldPosition.getY() + .5, worldPosition.getZ() + .5) <= 128;
    }
    @Override public void receiveControl(CompoundTag tag) {
        if (tag.contains("limit")) configuredLimit = Math.max(0, Math.min(MAX_LIMIT, tag.getLong("limit")));
        if (tag.contains("priority")) priority = safePriority(tag.getInt("priority"));
        setChanged();
    }
    private static ConnectionPriority safePriority(int ordinal) {
        return ordinal < 0 || ordinal >= ConnectionPriority.values().length ? ConnectionPriority.NORMAL : ConnectionPriority.values()[ordinal];
    }
    @Override public LegacyLookOverlay getLookOverlay(Level world, BlockPos viewedPos) {
        List<Component> lines = new ArrayList<>(List.of(LegacyLookOverlayLines.rate(getDeltaTick(), "HE/t"),
                LegacyLookOverlayLines.rate(deltaSecond, "HE/s"),
                Component.literal("Configured: " + configuredLimit + "HE/t"), LegacyLookOverlayLines.priority(priority)));
        if (redstone) lines.add(Component.literal("Disabled by redstone").withStyle(net.minecraft.ChatFormatting.RED));
        return LegacyLookOverlay.forBlock(this, lines);
    }
    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag); writeLegacyLoadedTileNbt(tag);
        tag.putLong("power", power); tag.putLong("configuredLimit", configuredLimit);
        tag.putLong("actualLimit", actualLimit); tag.putByte("p", (byte) priority.ordinal());
    }
    @Override public void load(CompoundTag tag) {
        super.load(tag); readLegacyLoadedTileNbt(tag);
        configuredLimit = tag.contains("configuredLimit") ? Math.max(0, Math.min(MAX_LIMIT, tag.getLong("configuredLimit"))) : 1000;
        power = Math.max(0, Math.min(MAX_LIMIT, tag.getLong("power")));
        actualLimit = Math.max(power, tag.contains("actualLimit") ? Math.max(0, Math.min(MAX_LIMIT, tag.getLong("actualLimit"))) : configuredLimit);
        priority = safePriority(tag.getByte("p")); redstone = false;
    }
    @Override public CompoundTag getClientSyncTag() {
        CompoundTag tag = legacyLoadedTileClientTag();
        tag.putLong("configuredLimit", configuredLimit); tag.putByte("p", (byte) priority.ordinal());
        tag.putBoolean("redstone", redstone); tag.putLong("deltaTick", getDeltaTick()); tag.putLong("deltaSecond", deltaSecond);
        return tag;
    }
    @Override public void handleClientSyncTag(CompoundTag tag) {
        readLegacyLoadedTileClientTag(tag); configuredLimit = tag.getLong("configuredLimit");
        priority = safePriority(tag.getByte("p")); redstone = tag.getBoolean("redstone");
        deltaTick[19] = tag.getLong("deltaTick"); deltaSecond = tag.getLong("deltaSecond");
    }
    @Override public CompoundTag getUpdateTag() { return getClientSyncTag(); }
    @Override public void handleUpdateTag(CompoundTag tag) { handleClientSyncTag(tag); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    @Override public void onDataPacket(net.minecraft.network.Connection connection, ClientboundBlockEntityDataPacket packet) {
        if (packet.getTag() != null) handleClientSyncTag(packet.getTag());
    }
    @Override public void serializeLegacyBufPacket(FriendlyByteBuf data) {
        writeLegacyLoadedTileBinary(data); data.writeByte(priority.ordinal()).writeBoolean(redstone)
                .writeLong(configuredLimit).writeLong(getDeltaTick()).writeLong(deltaSecond);
    }
    @Override public void deserializeLegacyBufPacket(FriendlyByteBuf data) {
        readLegacyLoadedTileBinary(data); priority = safePriority(data.readByte()); redstone = data.readBoolean();
        configuredLimit = data.readLong(); deltaTick[19] = data.readLong(); deltaSecond = data.readLong();
    }
    @Override public AABB getRenderBoundingBox() { return new AABB(worldPosition.offset(-1, 0, -1), worldPosition.offset(2, 2, 2)); }
}
