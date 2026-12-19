package com.hbm.ntm.energy;

import com.hbm.ntm.world.DirPos;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class HbmEnergyNode extends HbmNetworkNode {
    private List<ForgeEnergyReceiver> externalInputs = List.of();
    private HbmPowerNet scannedNetwork;
    private long nextInputCheck;

    /** An external machine can update its display while receiving FE. Keep valid subscriptions. */
    public boolean onExternalInputChanged(Level level, BlockPos pos) {
        if (scannedNetwork == null || scannedNetwork != getNet() || !scannedNetwork.isValid() || isExpired()) {
            return false;
        }
        for (int i = 0; i < externalInputs.size(); i++) {
            if (externalInputs.get(i).isCurrentTarget(level, pos)) {
                nextInputCheck = Long.MIN_VALUE;
                return true;
            }
        }
        return false;
    }

    /** Fixed cables get a new node on neighbour changes. Only potential inputs need a keepalive. */
    public boolean refreshExternalInputs(Level level, HbmEnergyConnector source, boolean enabled, boolean fixedCable) {
        HbmPowerNet network = getPowerNet();
        if (!enabled || network == null || !network.isValid() || isExpired()) {
            if (scannedNetwork != null) {
                for (ForgeEnergyReceiver input : externalInputs) {
                    scannedNetwork.removeReceiver(input);
                    scannedNetwork.removeCableSource(input);
                }
                externalInputs = List.of();
                scannedNetwork = null;
            }
            return false;
        }
        long now = level.getGameTime();
        if (scannedNetwork == network && (externalInputs.isEmpty() || now < nextInputCheck)) {
            return false;
        }
        if (scannedNetwork == null) {
            for (NodeConnection point : getConnectionPoints()) {
                Direction side = point.direction();
                if (point.direct() || side == null || !source.canConnectEnergy(side)) {
                    continue;
                }
                // Across a chunk edge a later load may have no neighbour notification.
                if (fixedCable && ChunkPos.asLong(point.pos()) == ChunkPos.asLong(getPos())
                        && HbmEnergyUtil.isLoadedBlock(level, point.pos())) {
                    var state = level.getBlockState(point.pos());
                    if (!state.hasBlockEntity() || state.getBlock() instanceof HbmEnergyConnectorBlock) {
                        continue;
                    }
                }
                if (externalInputs.isEmpty()) {
                    externalInputs = new ArrayList<>(1);
                }
                externalInputs.add(new ForgeEnergyReceiver(this, source, point));
            }
            nextInputCheck = now + 1 + Math.floorMod(getPos().hashCode(), 20);
        } else {
            nextInputCheck = now + 20;
        }
        scannedNetwork = network;
        boolean changed = false;
        for (ForgeEnergyReceiver input : externalInputs) {
            changed |= input.refresh(level, network, fixedCable);
        }
        return changed;
    }

    public HbmEnergyNode(BlockPos pos) {
        super(pos);
    }

    public HbmEnergyNode(BlockPos pos, Set<Direction> connections) {
        super(pos, connections);
    }

    public HbmEnergyNode(Set<BlockPos> positions, Set<Direction> connections) {
        super(positions, connections);
    }

    private HbmEnergyNode(Set<BlockPos> positions, Set<NodeConnection> connectionPoints, boolean directConnectionPoints) {
        super(positions, connectionPoints, directConnectionPoints);
    }

    public static HbmEnergyNode withConnectionPoints(Set<BlockPos> positions, Set<NodeConnection> connectionPoints) {
        return new HbmEnergyNode(positions, connectionPoints, true);
    }

    public static HbmEnergyNode withStandardLegacyConnections(BlockPos pos) {
        return withLegacyConnectionPoints(pos, HbmEnergyConnectionUtil.standardLegacyConnectionPoints(pos));
    }

    public static HbmEnergyNode withLegacyConnectionPoints(BlockPos pos, Iterable<DirPos> connectionPoints) {
        if (pos == null) {
            return new HbmEnergyNode(BlockPos.ZERO);
        }
        return withLegacyConnectionPoints(Set.of(pos.immutable()), connectionPoints);
    }

    public static HbmEnergyNode withLegacyConnectionPoints(Iterable<BlockPos> positions, Iterable<DirPos> connectionPoints) {
        Set<BlockPos> nodePositions = new LinkedHashSet<>();
        if (positions != null) {
            for (BlockPos position : positions) {
                if (position != null) {
                    nodePositions.add(position.immutable());
                }
            }
        }
        return withLegacyConnectionPoints(nodePositions, connectionPoints);
    }

    public static HbmEnergyNode withLegacyConnectionPoints(Set<BlockPos> positions, Iterable<DirPos> connectionPoints) {
        Set<NodeConnection> connections = new LinkedHashSet<>();
        if (connectionPoints != null) {
            for (DirPos point : connectionPoints) {
                if (point == null) {
                    continue;
                }
                connections.add(point.getDir() == null
                        ? NodeConnection.point(point)
                        : new NodeConnection(point, point.getDir()));
            }
        }
        return withConnectionPoints(positions, connections);
    }

    public HbmPowerNet getPowerNet() {
        return getNet() instanceof HbmPowerNet powerNet ? powerNet : null;
    }
}
