package com.hbm.ntm.blockentity;

import com.hbm.ntm.energy.HbmEnergyNode;
import com.hbm.ntm.energy.HbmEnergyConnectionUtil;
import com.hbm.ntm.energy.HbmEnergyConnector;
import com.hbm.ntm.energy.HbmEnergyNodeHost;
import com.hbm.ntm.energy.HbmEnergyNodespace;
import com.hbm.ntm.energy.HbmEnergyProvider;
import com.hbm.ntm.energy.HbmEnergyReceiver;
import com.hbm.ntm.energy.HbmEnergyStorage;
import com.hbm.ntm.energy.HbmEnergyUtil;
import com.hbm.ntm.energy.HbmEnergyUtil.EnergyPort;
import com.hbm.ntm.energy.HbmPowerNet;
import com.hbm.ntm.energy.HbmNetworkNode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.LinkedHashSet;
import java.util.Set;

public abstract class HbmEnergyNetworkBlockEntity extends HbmEnergyBlockEntity implements HbmEnergyNodeHost, HbmEnergyConnector {
    private static final int ENERGY_NODE_KEEPALIVE_TICKS = 40;

    private HbmEnergyNode energyNode;
    private boolean energyNodeDirty = true;
    private boolean energySubscriptionDirty = true;
    private boolean energyProviderSubscribed;
    private boolean energyReceiverSubscribed;
    private int lastEnergyPortShapeSignature = Integer.MIN_VALUE;

    protected HbmEnergyNetworkBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, HbmEnergyStorage energy) {
        super(type, pos, state, energy);
    }

    public static <T extends HbmEnergyNetworkBlockEntity> void serverTick(Level level, BlockPos pos, BlockState state, T blockEntity) {
        if (!level.isClientSide) {
            if (blockEntity.shouldRefreshEnergyNodeStateNow()) {
                blockEntity.refreshEnergyNodeState();
            }
            if (blockEntity.shouldRefreshEnergyNetworkSubscriptionsNow()) {
                blockEntity.refreshEnergyNetworkSubscriptions();
            }
        }
    }

    @Override
    public HbmEnergyNode getEnergyNode() {
        return energyNode;
    }

    public HbmPowerNet getPowerNet() {
        return energyNode == null ? null : energyNode.getPowerNet();
    }

    protected Set<Direction> getEnergyConnections() {
        return level == null
                ? Set.of()
                : HbmEnergyConnectionUtil.collectNodeConnections(level, worldPosition, this);
    }

    @Override
    public boolean canConnectEnergy(Direction side) {
        return canAccessEnergy(side);
    }

    protected HbmEnergyNode createEnergyNode() {
        return shouldUseRemotePortEnergyNode()
                ? createRemotePortEnergyNode()
                : new HbmEnergyNode(worldPosition, getEnergyConnections());
    }

    protected HbmEnergyNode createRemotePortEnergyNode() {
        Set<BlockPos> positions = new LinkedHashSet<>();
        positions.add(worldPosition.immutable());
        Set<HbmNetworkNode.NodeConnection> connections = new LinkedHashSet<>();
        Iterable<EnergyPort> ports = getNetworkEnergyPorts();
        if (ports == null) {
            return HbmEnergyNode.withConnectionPoints(positions, connections);
        }
        for (EnergyPort port : ports) {
            if (port == null) {
                continue;
            }
            if (!HbmEnergyUtil.isLoadedPort(level, worldPosition, port)) {
                continue;
            }
            BlockPos connectorPos = port.conductorPos(worldPosition);
            positions.add(connectorPos.relative(port.direction().getOpposite()));
            connections.add(new HbmNetworkNode.NodeConnection(connectorPos, port.direction()));
        }
        return HbmEnergyNode.withConnectionPoints(positions, connections);
    }

    protected boolean shouldUseRemotePortEnergyNode() {
        return false;
    }

    @Override
    public void refreshEnergyNode() {
        if (level == null || level.isClientSide) {
            return;
        }
        if (!shouldCreateEnergyNode()) {
            removeEnergyNode();
            return;
        }
        if (energyNode != null) {
            HbmEnergyNodespace.destroyNode(level, energyNode);
            energyNode = null;
        }
        energyNode = HbmEnergyNodespace.createNode(level, createEnergyNode());
        updateEnergyNodeRefreshBookkeeping();
        markEnergySubscriptionDirty();
    }

    protected void refreshEnergyNetworkSubscriptions() {
        if (level == null || level.isClientSide) {
            return;
        }
        HbmPowerNet powerNet = getPowerNet();
        boolean hasLocalNet = powerNet != null && powerNet.isValid();
        boolean providerActive = shouldSubscribeAsProvider();
        boolean receiverActive = shouldSubscribeAsReceiver();
        if (energyNode != null && suppliesExternalInputsThroughNode()) {
            energyNode.refreshExternalInputs(level, this, providerActive, false);
        }
        HbmEnergyProvider provider = getNetworkEnergyProvider();
        HbmEnergyReceiver receiver = getNetworkEnergyReceiver();
        if (energyProviderSubscribed && !providerActive) {
            HbmEnergyUtil.unsubscribeProviderFromPorts(level, worldPosition, getNetworkEnergyPorts(), provider);
            if (hasLocalNet && provider != null) {
                powerNet.removeProvider(provider);
            }
        }
        if (energyReceiverSubscribed && !receiverActive) {
            HbmEnergyUtil.unsubscribeReceiverFromPorts(level, worldPosition, getNetworkEnergyPorts(), receiver);
            if (hasLocalNet && receiver != null) {
                powerNet.removeReceiver(receiver);
            }
        }
        boolean providerSubscribedNow = false;
        boolean receiverSubscribedNow = false;
        if (providerActive) {
            if (hasLocalNet && provider != null) {
                powerNet.addProvider(provider);
                providerSubscribedNow = true;
            }
            providerSubscribedNow |= HbmEnergyUtil.subscribeProviderToPorts(level,
                    worldPosition, getNetworkEnergyPorts(), provider) > 0;
        }
        if (receiverActive) {
            if (hasLocalNet && receiver != null) {
                powerNet.addReceiver(receiver);
                receiverSubscribedNow = true;
            }
            receiverSubscribedNow |= HbmEnergyUtil.subscribeReceiverToPorts(level,
                    worldPosition, getNetworkEnergyPorts(), receiver) > 0;
        }
        energyProviderSubscribed = providerSubscribedNow;
        energyReceiverSubscribed = receiverSubscribedNow;
        updateEnergySubscriptionRefreshBookkeeping();
    }

    protected void refreshEnergyNodeState() {
        if (level == null || level.isClientSide) {
            return;
        }
        boolean shouldCreateNode = shouldCreateEnergyNode();
        boolean hasNode = energyNode != null && !energyNode.isExpired();
        if (!shouldCreateNode) {
            if (energyNode != null) {
                removeEnergyNode();
            }
            updateEnergyNodeRefreshBookkeeping();
            return;
        }
        if (!hasNode) {
            refreshEnergyNode();
            return;
        }

        HbmEnergyNode currentShape = createEnergyNode();
        if (!energyNode.getPositions().equals(currentShape.getPositions())
                || !energyNode.getConnectionPoints().equals(currentShape.getConnectionPoints())) {
            refreshEnergyNode();
        } else {
            updateEnergyNodeRefreshBookkeeping();
        }
    }

    protected boolean shouldCreateEnergyNode() {
        return true;
    }

    /** For stores that expose their output through the local network instead of direct provision. */
    protected boolean suppliesExternalInputsThroughNode() {
        return false;
    }

    protected boolean shouldSubscribeAsProvider() {
        return false;
    }

    protected boolean shouldSubscribeAsReceiver() {
        return false;
    }

    protected HbmEnergyProvider getNetworkEnergyProvider() {
        return energy;
    }

    protected HbmEnergyReceiver getNetworkEnergyReceiver() {
        return energy;
    }

    protected Iterable<EnergyPort> getNetworkEnergyPorts() {
        return getEnergyPorts();
    }

    protected void markEnergyPortsDirty() {
        energyNodeDirty = true;
        energySubscriptionDirty = true;
    }

    protected void markEnergySubscriptionDirty() {
        energySubscriptionDirty = true;
    }

    private void clearEnergyNetworkSubscriptions() {
        if (level == null || level.isClientSide) {
            energyProviderSubscribed = false;
            energyReceiverSubscribed = false;
            energySubscriptionDirty = true;
            return;
        }
        HbmPowerNet powerNet = getPowerNet();
        HbmEnergyProvider provider = getNetworkEnergyProvider();
        HbmEnergyReceiver receiver = getNetworkEnergyReceiver();
        if (energyProviderSubscribed) {
            HbmEnergyUtil.unsubscribeProviderFromPorts(level, worldPosition, getNetworkEnergyPorts(), provider);
            if (powerNet != null && provider != null) {
                powerNet.removeProvider(provider);
            }
        }
        if (energyReceiverSubscribed) {
            HbmEnergyUtil.unsubscribeReceiverFromPorts(level, worldPosition, getNetworkEnergyPorts(), receiver);
            if (powerNet != null && receiver != null) {
                powerNet.removeReceiver(receiver);
            }
        }
        energyProviderSubscribed = false;
        energyReceiverSubscribed = false;
        energySubscriptionDirty = true;
    }

    protected boolean shouldRefreshEnergyNodeStateNow() {
        if (energyNodeDirty || energyNode == null || energyNode.isExpired()) {
            return true;
        }
        int portShapeSignature = energyPortShapeSignature(getNetworkEnergyPorts());
        if (portShapeSignature != lastEnergyPortShapeSignature) {
            return true;
        }
        return isStaggeredKeepalive(ENERGY_NODE_KEEPALIVE_TICKS);
    }

    protected boolean shouldRefreshEnergyNetworkSubscriptionsNow() {
        // TileEntityBatteryBase updates the current node.net membership every
        // tick. Cable removal can replace that net while the machine's node,
        // port shape and mode remain unchanged; remembered booleans do not
        // prove membership in the replacement network. Keep node-shape LOD
        // separate from the source's per-tick provider/receiver registration.
        return energySubscriptionDirty || energyProviderSubscribed || energyReceiverSubscribed
                || shouldSubscribeAsProvider() || shouldSubscribeAsReceiver();
    }

    private boolean isStaggeredKeepalive(int interval) {
        return level != null
                && interval > 0
                && Math.floorMod(level.getGameTime() + worldPosition.hashCode(), interval) == 0L;
    }

    private void updateEnergyNodeRefreshBookkeeping() {
        lastEnergyPortShapeSignature = energyPortShapeSignature(getNetworkEnergyPorts());
        energyNodeDirty = false;
    }

    private void updateEnergySubscriptionRefreshBookkeeping() {
        lastEnergyPortShapeSignature = energyPortShapeSignature(getNetworkEnergyPorts());
        energySubscriptionDirty = false;
    }

    private static int energyPortShapeSignature(Iterable<EnergyPort> ports) {
        int signature = 1;
        if (ports != null) {
            for (EnergyPort port : ports) {
                signature = 31 * signature + (port == null ? 0 : port.hashCode());
            }
        }
        return signature;
    }

    protected boolean subscribeEnergyProvider(HbmEnergyProvider provider) {
        HbmPowerNet powerNet = getPowerNet();
        if (provider == null || powerNet == null || !powerNet.isValid()) {
            return false;
        }
        powerNet.addProvider(provider);
        return true;
    }

    protected boolean subscribeEnergyReceiver(HbmEnergyReceiver receiver) {
        HbmPowerNet powerNet = getPowerNet();
        if (receiver == null || powerNet == null || !powerNet.isValid()) {
            return false;
        }
        powerNet.addReceiver(receiver);
        return true;
    }

    @Override
    public void removeEnergyNode() {
        clearEnergyNetworkSubscriptions();
        if (level == null || level.isClientSide) {
            energyNode = null;
            return;
        }
        HbmEnergyNodespace.destroyNode(level, energyNode);
        energyNode = null;
        energyNodeDirty = true;
        energySubscriptionDirty = true;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        markEnergyPortsDirty();
        refreshEnergyNodeState();
    }

    @Override
    public void setRemoved() {
        removeEnergyNode();
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
    }
}
