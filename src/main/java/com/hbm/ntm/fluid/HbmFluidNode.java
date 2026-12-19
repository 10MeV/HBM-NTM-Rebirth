package com.hbm.ntm.fluid;

import com.hbm.ntm.energy.HbmNetworkNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.capability.IFluidHandler;

public class HbmFluidNode extends HbmNetworkNode {
    private final FluidType type;
    private HbmFluidNet scannedNetwork;
    private Set<NodeConnection> scannedPoints;
    private List<ForgeFluidReceiver> externalInputs = List.of();
    private long nextInputCheck;
    private int exportRevision;

    @Override
    public void markRecentlyChanged() {
        super.markRecentlyChanged();
        // Legacy setConnections/addConnection can change a node in place.
        if (scannedPoints != null && !scannedPoints.equals(getConnectionPoints())) {
            detachExternalInputs();
        }
    }

    @Override
    public void setExpired(boolean expired) {
        super.setExpired(expired);
        if (expired && scannedNetwork != null) {
            detachExternalInputs();
        }
    }

    /** UNINOS can retain this node across chunk unload. Release only the external views. */
    public void detachExternalInputs() {
        HbmFluidNet net = getFluidNet();
        HbmFluidNet previous = scannedNetwork;
        var retired = externalInputs;
        externalInputs = List.of();
        scannedNetwork = null;
        scannedPoints = null;
        for (ForgeFluidReceiver input : retired) {
            if (net != null) {
                net.removeReceiver(input);
            }
            if (previous != null && previous != net) {
                previous.removeReceiver(input);
            }
            input.retire();
        }
    }

    /** A fill-only view for external senders. An open native input supplies the actual capacity. */
    public LazyOptional<IFluidHandler> pipeOutput(Direction side) {
        for (ForgeFluidReceiver input : externalInputs) {
            var output = input.pipeOutput(side);
            if (output.isPresent()) {
                return output;
            }
        }
        return LazyOptional.empty();
    }

    void requestExternalInputCheck() {
        nextInputCheck = Long.MIN_VALUE;
    }

    /** Recheck filters on the next conductor tick without interrupting an in-flight transfer. */
    public boolean onExternalInputChanged(Level level, BlockPos pos) {
        for (int i = 0; i < externalInputs.size(); i++) {
            if (externalInputs.get(i).isCurrentTarget(level, pos)) {
                requestExternalInputCheck();
                return true;
            }
        }
        return false;
    }

    void replaceExternalInput(ForgeFluidReceiver retired, ForgeFluidReceiver fresh) {
        externalInputs.set(externalInputs.indexOf(retired), fresh);
    }

    boolean connectsToExternalInput(BlockEntity neighbor, Direction direction) {
        for (ForgeFluidReceiver input : externalInputs) {
            if (input.connectsTo(neighbor, direction)) {
                return true;
            }
        }
        return false;
    }

    /** Only pipes and buffer-mode tanks act as conductors. Machine output ports push directly. */
    public boolean refreshExternalInputs(Level level, HbmFluidConnector host, boolean fixedPipe) {
        // Most pipes have neither a new neighbour nor a due keepalive. In
        // particular, an interior pipe should not look up any block or tile.
        if (scannedNetwork != null && scannedNetwork == getNet()
                && exportRevision == HbmFluidForgeMappings.exportRevision()
                && level.getGameTime() < nextInputCheck) {
            return false;
        }
        return checkExternalInputs(level, host, fixedPipe);
    }

    private boolean checkExternalInputs(Level level, HbmFluidConnector host, boolean fixedPipe) {
        HbmFluidNet net = getFluidNet();
        if (net == null || !net.isValid() || isExpired()) {
            return false;
        }
        boolean changed = false;
        if (exportRevision != HbmFluidForgeMappings.exportRevision()) {
            exportRevision = HbmFluidForgeMappings.exportRevision();
            changed = !externalInputs.isEmpty();
            detachExternalInputs();
        }
        if (scannedNetwork == null) {
            scannedPoints = getConnectionPoints();
            if (HbmFluidForgeMappings.canExport(type)) {
                long chunk = ChunkPos.asLong(getPos());
                for (NodeConnection point : scannedPoints) {
                    Direction side = point.direction();
                    if (point.direct() || side == null || !host.canConnectFluid(type, side)) {
                        continue;
                    }
                    // Fixed pipes are rebuilt on neighbour changes. Keep cross-chunk
                    // candidates even while absent: chunk loads do not notify neighbours.
                    if (fixedPipe && ChunkPos.asLong(point.pos()) == chunk
                            && HbmFluidUtil.isLoadedBlock(level, point.pos())) {
                        var state = level.getBlockState(point.pos());
                        if (!state.hasBlockEntity() || state.getBlock() instanceof HbmFluidConnectorBlock) {
                            continue;
                        }
                    }
                    if (externalInputs.isEmpty()) {
                        externalInputs = new ArrayList<>(1);
                    }
                    externalInputs.add(new ForgeFluidReceiver(this, host, point));
                }
            }
            nextInputCheck = level.getGameTime() + 1 + Math.floorMod(getPos().hashCode(), 20);
        } else {
            nextInputCheck = level.getGameTime() + 20;
        }
        scannedNetwork = net;
        if (externalInputs.isEmpty()) {
            nextInputCheck = Long.MAX_VALUE;
            return changed;
        }
        for (int i = 0; i < externalInputs.size(); i++) {
            changed |= externalInputs.get(i).refresh(level, net, fixedPipe);
        }
        return changed;
    }

    public HbmFluidNode(BlockPos pos, FluidType type) {
        super(pos);
        this.type = type == null ? HbmFluids.NONE : type;
    }

    public HbmFluidNode(BlockPos pos, FluidType type, Set<Direction> connections) {
        super(pos, connections);
        this.type = type == null ? HbmFluids.NONE : type;
    }

    public HbmFluidNode(Set<BlockPos> positions, FluidType type, Set<Direction> connections) {
        super(positions, connections);
        this.type = type == null ? HbmFluids.NONE : type;
    }

    private HbmFluidNode(Set<BlockPos> positions, FluidType type, Set<NodeConnection> connectionPoints,
            boolean directConnectionPoints) {
        super(positions, connectionPoints, directConnectionPoints);
        this.type = type == null ? HbmFluids.NONE : type;
    }

    public static HbmFluidNode withConnectionPoints(Set<BlockPos> positions, FluidType type,
            Set<NodeConnection> connectionPoints) {
        return new HbmFluidNode(positions, type, connectionPoints, true);
    }

    public FluidType getFluidType() {
        return type;
    }

    public HbmFluidNet getFluidNet() {
        return getNet() instanceof HbmFluidNet fluidNet ? fluidNet : null;
    }
}
