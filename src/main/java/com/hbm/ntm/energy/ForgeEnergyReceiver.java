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

/** A sided, non-buffering sink for one physical connection to an external machine. */
final class ForgeEnergyReceiver implements HbmEnergyReceiver, HbmLoadedEnergy {
    private final NodeConnection point;
    private final BlockPos sourcePos;
    private final boolean crossesChunk;
    private BlockEntity target;
    private LazyOptional<IEnergyStorage> capability = LazyOptional.empty();
    private IEnergyStorage storage;

    ForgeEnergyReceiver(NodeConnection point) {
        this.point = point;
        this.sourcePos = point.pos().relative(point.direction().getOpposite());
        this.crossesChunk = ChunkPos.asLong(sourcePos) != ChunkPos.asLong(point.pos());
    }

    boolean refresh(Level level, HbmPowerNet network) {
        boolean connected = storage != null;
        BlockEntity current = HbmRegistryUtil.isBlockLoaded(level, point.pos())
                && HbmRegistryUtil.isBlockLoaded(level, sourcePos) ? level.getBlockEntity(point.pos()) : null;
        if (current != target || !capability.isPresent()) {
            target = current;
            capability = input(current, point.direction().getOpposite());
        }
        IEnergyStorage view = capability.orElse(null);
        storage = accepts(view) ? view : null;
        if (storage != null) {
            network.addReceiver(this);
        } else if (connected) {
            network.removeReceiver(this);
        }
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

    static boolean accepts(@Nullable IEnergyStorage storage) {
        return storage != null && !(storage instanceof ForgeEnergyAdapter) && storage.canReceive();
    }

    static int insert(@Nullable IEnergyStorage storage, long power) {
        int offer = HbmEnergyUtil.toForgeInt(power);
        if (offer == 0 || !accepts(storage)) {
            return 0;
        }
        // A full machine stays connected. Simulate first so a full input receives no write,
        // including grid adapters whose capacity getters are zero or int-saturated.
        int demand = Math.min(offer, storage.receiveEnergy(offer, true));
        return demand > 0 ? commit(storage, demand) : 0;
    }

    private static int commit(IEnergyStorage storage, int offer) {
        return Math.max(0, Math.min(offer, storage.receiveEnergy(offer, false)));
    }

    @Override
    public boolean isEnergyLoaded() {
        return storage != null && capability.isPresent() && !target.isRemoved()
                && HbmRegistryUtil.isBlockLoaded(target.getLevel(), point.pos())
                && (!crossesChunk || HbmRegistryUtil.isBlockLoaded(target.getLevel(), sourcePos));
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

    int receiveAvailable(long power) {
        return insert(storage, power);
    }

    @Override
    public long transferPower(long power) {
        // The network has already simulated demand for this allocation.
        if (power <= 0L || !capability.isPresent() || target.isRemoved() || !accepts(storage)) {
            return power;
        }
        return power - commit(storage, HbmEnergyUtil.toForgeInt(power));
    }
}
