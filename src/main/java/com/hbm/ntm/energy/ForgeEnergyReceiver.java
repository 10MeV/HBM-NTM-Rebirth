package com.hbm.ntm.energy;

import com.hbm.ntm.uninos.HbmNetworkNode.NodeConnection;
import com.hbm.ntm.util.HbmRegistryUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

/** A sided Forge endpoint. Only fixed cables can request power from an extractable face. */
final class ForgeEnergyReceiver implements HbmEnergyReceiver, HbmLoadedEnergy {
    private final HbmEnergyNode node;
    private final HbmEnergyConnector source;
    private final NodeConnection point;
    private final BlockPos sourcePos;
    private final boolean crossesChunk;
    private final BlockPos origin;
    private final boolean remoteOrigin;
    private BlockEntity target;
    private LazyOptional<IEnergyStorage> capability = LazyOptional.empty();
    private IEnergyStorage storage;
    private int generation;

    ForgeEnergyReceiver(HbmEnergyNode node, HbmEnergyConnector source, NodeConnection point) {
        this.node = node;
        this.source = source;
        this.point = point;
        this.sourcePos = point.pos().relative(point.direction().getOpposite());
        this.crossesChunk = ChunkPos.asLong(sourcePos) != ChunkPos.asLong(point.pos());
        this.origin = node.getPos();
        this.remoteOrigin = ChunkPos.asLong(origin) != ChunkPos.asLong(sourcePos)
                && ChunkPos.asLong(origin) != ChunkPos.asLong(point.pos());
    }

    boolean isCurrentTarget(Level level, BlockPos pos) {
        return point.pos().equals(pos) && storage != null && capability.isPresent() && !target.isRemoved()
                && HbmRegistryUtil.isBlockLoaded(level, pos) && level.getBlockEntity(pos) == target && connects(storage);
    }

    boolean refresh(Level level, HbmPowerNet network, boolean cable) {
        boolean connected = storage != null;
        BlockEntity current = HbmRegistryUtil.isBlockLoaded(level, point.pos())
                && (!crossesChunk || HbmRegistryUtil.isBlockLoaded(level, sourcePos))
                && (!remoteOrigin || HbmRegistryUtil.isBlockLoaded(level, origin)) ? level.getBlockEntity(point.pos()) : null;
        if (current != target || !capability.isPresent()) {
            generation++;
            target = current;
            capability = input(current, point.direction().getOpposite());
        }
        IEnergyStorage view = capability.orElse(null);
        boolean sink = accepts(view);
        boolean provider = cable && canDraw(view);
        storage = sink || provider ? view : null;
        if (sink) network.addReceiver(this);
        else if (connected) network.removeReceiver(this);
        if (provider) network.addCableSource(this);
        else if (connected) network.removeCableSource(this);
        return connected != (storage != null);
    }

    static LazyOptional<IEnergyStorage> input(@Nullable BlockEntity target, Direction side) {
        // A closed HE face, proxy or diode must never acquire a second path through its FE view.
        if (target == null || target.isRemoved() || side == null || target instanceof HbmEnergyConnector
                || target.getBlockState().getBlock() instanceof HbmEnergyConnectorBlock) {
            return LazyOptional.empty();
        }
        return target.getCapability(ForgeCapabilities.ENERGY, side);
    }

    static boolean connects(@Nullable IEnergyStorage storage) {
        return accepts(storage) || canDraw(storage);
    }

    private static boolean canDraw(@Nullable IEnergyStorage storage) {
        return storage != null && !(storage instanceof ForgeEnergyAdapter) && storage.canExtract();
    }

    static boolean accepts(@Nullable IEnergyStorage storage) {
        return storage != null && !(storage instanceof ForgeEnergyAdapter) && storage.canReceive();
    }

    /** A direct provider owns its offer until the actual accepted FE has been debited. */
    static int insert(BlockEntity target, LazyOptional<IEnergyStorage> capability,
            HbmEnergyProvider provider, long power) {
        return insert(target, capability, provider, power, false);
    }

    static int insert(BlockEntity target, LazyOptional<IEnergyStorage> capability,
            HbmEnergyProvider provider, long power, boolean allowNative) {
        var pending = HbmEnergyPendingOutputs.current();
        // Explicit Forge helpers may serve native machine adapters, but a
        // cable's new input must never bypass HE provider subscription.
        if (provider == null || pending.contains(provider) || target == null || target.isRemoved()
                || allowNative && target.getBlockState().getBlock() instanceof com.hbm.ntm.block.HbmEnergyNodeBlock) return 0;
        IEnergyStorage storage = capability.orElse(null);
        int offer = HbmEnergyUtil.toForgeInt(power);
        if (offer == 0 || !accepts(storage, allowNative)) return 0;
        int depth = pending.size();
        pending.hold(provider);
        try {
            int demand = Math.min(offer, storage.receiveEnergy(offer, true));
            if (demand <= 0 || !capability.isPresent() || target.isRemoved() || !accepts(storage, allowNative)
                    || provider instanceof HbmLoadedEnergy loaded && !loaded.isEnergyLoaded()) return 0;
            demand = Math.min(demand, HbmEnergyUtil.toForgeInt(Math.min(provider.getPower(), provider.getProviderSpeed())));
            int accepted = demand > 0 ? commit(storage, demand) : 0;
            if (accepted > 0) provider.usePower(accepted);
            return accepted;
        } finally {
            pending.release(depth);
        }
    }

    private static boolean accepts(IEnergyStorage storage, boolean allowNative) {
        return storage != null && storage.canReceive() && (allowNative || !(storage instanceof ForgeEnergyAdapter));
    }

    static int insert(BlockEntity target, LazyOptional<IEnergyStorage> capability, long power) {
        IEnergyStorage storage = capability.orElse(null);
        int offer = HbmEnergyUtil.toForgeInt(power);
        if (offer <= 0 || target == null || target.isRemoved() || !accepts(storage)) return 0;
        int demand = Math.max(0, Math.min(offer, storage.receiveEnergy(offer, true)));
        return demand > 0 && capability.isPresent() && !target.isRemoved() && accepts(storage)
                ? commit(storage, demand) : 0;
    }

    long prepare(HbmPowerNet net, long available) {
        if (!active(net) || !isEnergyLoaded()) return 0L;
        int version = generation;
        int offer = HbmEnergyUtil.toForgeInt(available);
        int demand = offer == 0 ? 0 : Math.max(0, Math.min(offer, storage.receiveEnergy(offer, true)));
        return version == generation && active(net) ? ((long) version << 32) | (demand & 0xffffffffL) : 0L;
    }

    int commitPrepared(HbmPowerNet net, long token, long budget) {
        int amount = Math.min((int) token, HbmEnergyUtil.toForgeInt(budget));
        return amount > 0 && (int) (token >>> 32) == generation && active(net) ? commit(storage, amount) : 0;
    }

    long simulateExtraction(HbmPowerNet net, int amount) {
        if (!canExtract(net)) return 0;
        int version = generation;
        int simulated = Math.max(0, Math.min(amount, storage.extractEnergy(amount, true)));
        // extractionView rechecks generation, residency and mode before execution.
        return ((long) version << 32) | simulated;
    }

    IEnergyStorage extractionView(HbmPowerNet net, long token) {
        return (int) (token >>> 32) == generation && canExtract(net) ? storage : null;
    }

    private boolean canExtract(HbmPowerNet net) {
        return attached(net) && canDraw(storage) && loadedPositions();
    }

    private boolean active(HbmPowerNet net) {
        return attached(net) && accepts(storage);
    }

    private boolean attached(HbmPowerNet net) {
        return node.getNet() == net && net != null && net.isValid() && !node.isExpired()
                && capability.isPresent() && target != null && !target.isRemoved()
                && source.canConnectEnergy(point.direction());
    }

    private static int commit(IEnergyStorage storage, int offer) {
        return Math.max(0, Math.min(offer, storage.receiveEnergy(offer, false)));
    }

    @Override
    public boolean isEnergyLoaded() {
        return active(node.getPowerNet()) && loadedPositions();
    }

    private boolean loadedPositions() {
        return HbmRegistryUtil.isBlockLoaded(target.getLevel(), point.pos())
                && (!crossesChunk || HbmRegistryUtil.isBlockLoaded(target.getLevel(), sourcePos))
                && (!remoteOrigin || HbmRegistryUtil.isBlockLoaded(target.getLevel(), origin));
    }

    @Override
    public long getPower() {
        return 0L;
    }

    @Override
    public void setPower(long power) {
        // No local store. Only transferPower can commit an insertion.
    }

    @Override
    public long getMaxPower() {
        // FE getters may be saturated or describe a grid. Ask for its actual input demand.
        return storage != null && storage.canReceive() ? Math.max(0, storage.receiveEnergy(Integer.MAX_VALUE, true)) : 0L;
    }

    @Override
    public long getReceiverSpeed() {
        return Integer.MAX_VALUE;
    }

    @Override
    public long transferPower(long power) {
        // The network has already simulated demand for this allocation.
        if (power <= 0L || !active(node.getPowerNet())) {
            return power;
        }
        return power - commit(storage, HbmEnergyUtil.toForgeInt(power));
    }
}
