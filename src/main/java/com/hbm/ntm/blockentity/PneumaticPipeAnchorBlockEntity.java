package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.ntl.PneumaticConnector;
import com.hbm.ntm.block.PneumaticPipeAnchorBlock;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticNode;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticNodespace;
import com.hbm.ntm.util.HbmRegistryUtil;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** A remote edge of the ordinary pneumatic graph, never an AIR tank or a second inventory. */
public final class PneumaticPipeAnchorBlockEntity extends BlockEntity implements PipeAnchor, PneumaticConnector {
    private final Links links = new Links(this::linksChanged);
    private final LegacyMachineRenderBounds.PassCache renderBounds = new LegacyMachineRenderBounds.PassCache();
    private PneumaticNode node;
    private boolean unloading;
    // Only unresolved edges left by a chunk load need a retry.
    private int savedLinkCheckIn;

    public PneumaticPipeAnchorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PNEUMATIC_PIPE_ANCHOR.get(), pos, state);
    }

    @Override
    public Links links() {
        return links;
    }

    private Direction attachedSide() {
        return getBlockState().getValue(PneumaticPipeAnchorBlock.FACING).getOpposite();
    }

    @Override
    public boolean canConnectPneumatic(Direction side) {
        return side == attachedSide();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PneumaticPipeAnchorBlockEntity anchor) {
        if (anchor.savedLinkCheckIn > 0 && --anchor.savedLinkCheckIn == 0) {
            // A remote anchor may have been broken while this chunk was absent.
            // Wait for loaded block entities and never acquire tickets to check an edge.
            for (BlockPos remote : anchor.getRemoteConnections()) {
                if (!HbmRegistryUtil.isBlockLoaded(level, remote)) {
                    anchor.savedLinkCheckIn = 20;
                } else if (!(level.getBlockEntity(remote) instanceof PneumaticPipeAnchorBlockEntity other)
                        || !other.hasRemoteConnection(pos)) {
                    anchor.links.remove(remote);
                }
            }
        }
        anchor.ensureNode();
    }

    private void ensureNode() {
        if (level == null || level.isClientSide || isRemoved() || unloading || node != null && !node.isExpired()) {
            return;
        }
        node = PneumaticNodespace.getNode(level, worldPosition);
        var points = links.points(worldPosition, attachedSide());
        if (node != null && !node.isExpired()) {
            if (node.getConnectionPoints().equals(points)) {
                return;
            }
            PneumaticNodespace.destroyNode(level, node);
        }
        node = new PneumaticNode(worldPosition, Set.of(attachedSide()));
        node.setAnchorConnections(points);
        PneumaticNodespace.createNode(level, node);
    }

    private void linksChanged() {
        setChanged();
        if (level == null || level.isClientSide || isRemoved()) {
            return;
        }
        if (node != null && !node.isExpired()) {
            // Adding a link marks this node dirty without dissolving the network.
            // Removing a link must invalidate the old graph so that it can split.
            var points = links.points(worldPosition, attachedSide());
            if (points.containsAll(node.getConnectionPoints())) {
                node.setAnchorConnections(points);
            } else {
                removeNode();
            }
        }
        ensureNode();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    public void disconnectAllRemotePartners() {
        links.disconnect(this);
        removeNode();
    }

    private void removeNode() {
        if (level != null && !level.isClientSide && node != null
                && PneumaticNodespace.getNode(level, worldPosition) == node) {
            PneumaticNodespace.destroyNode(level, node);
        }
        node = null;
    }

    @Override
    public void setBlockState(BlockState state) {
        Direction previous = attachedSide();
        super.setBlockState(state);
        if (previous != attachedSide()) {
            removeNode();
            ensureNode();
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        unloading = false;
        savedLinkCheckIn = hasRemoteConnections() ? 1 : 0;
        ensureNode();
    }

    @Override
    public void onChunkUnloaded() {
        unloading = true;
        super.onChunkUnloaded();
    }

    @Override
    public void setRemoved() {
        if (!unloading && level != null && !level.isClientSide) {
            disconnectAllRemotePartners();
        }
        super.setRemoved();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        links.write(tag, true);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        links.read(tag, worldPosition);
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        links.write(tag, false);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        links.read(tag, worldPosition);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet) {
        if (packet.getTag() != null) {
            handleUpdateTag(packet.getTag());
        }
    }

    @Override
    public AABB getRenderBoundingBox() {
        return renderBounds.get(this, anchor -> anchor.links.bounds(anchor.worldPosition));
    }
}
