package com.hbm.ntm.blockentity;

import com.hbm.ntm.block.FluidPipeAnchorBlock;
import com.hbm.ntm.block.HbmFluidNodeBlock;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidConnectionUtil;
import com.hbm.ntm.fluid.HbmFluidNode;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.Set;

public class FluidPipeAnchorBlockEntity extends FluidPipeBlockEntity implements PipeAnchor {
    private final Links links = new Links(this::refreshAfterConnectionChange);
    private final LegacyMachineRenderBounds.PassCache renderBounds = new LegacyMachineRenderBounds.PassCache();

    public FluidPipeAnchorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FLUID_PIPE_ANCHOR.get(), pos, state);
    }

    @Override
    protected Set<Direction> getConnections() {
        if (level == null) {
            return Set.of();
        }
        Direction attachedSide = FluidPipeAnchorBlock.attachedSide(getBlockState());
        return HbmFluidConnectionUtil.canConnect(level, worldPosition, getFluidType(), this, attachedSide)
                ? Set.of(attachedSide)
                : Set.of();
    }

    @Override
    protected HbmFluidNode createNode() {
        return HbmFluidNode.withConnectionPoints(Set.of(worldPosition), getFluidType(),
                links.points(worldPosition, FluidPipeAnchorBlock.attachedSide(getBlockState())));
    }

    @Override
    public boolean canConnectFluid(FluidType type, Direction side) {
        return super.canConnectFluid(type, side) && side == FluidPipeAnchorBlock.attachedSide(getBlockState());
    }

    @Override
    public void setBlockState(BlockState state) {
        Direction previous = FluidPipeAnchorBlock.attachedSide(getBlockState());
        super.setBlockState(state);
        // A rotation changes only the physical endpoint. Keep the remote links
        // while retiring the old face and its reciprocal Forge capability.
        if (previous != FluidPipeAnchorBlock.attachedSide(state) && !isRemoved() && getFluidType() != HbmFluids.NONE) {
            refreshFluidNode();
        }
    }

    @Override
    public Links links() {
        return links;
    }

    @Override
    public AABB getRenderBoundingBox() {
        return renderBounds.get(this, anchor -> anchor.links.bounds(anchor.worldPosition));
    }

    public LinkResult linkTo(FluidPipeAnchorBlockEntity other) {
        return link(this, other);
    }

    public boolean unlinkRemote(BlockPos remotePos) {
        if (remotePos == null || level == null || level.isClientSide) {
            return false;
        }
        return links.remove(remotePos);
    }

    public boolean clearRemoteConnections() {
        if (!hasRemoteConnections() || level == null || level.isClientSide) {
            return false;
        }
        disconnectAllRemotePartners();
        refreshAfterConnectionChange();
        return true;
    }

    public static LinkResult link(FluidPipeAnchorBlockEntity first, FluidPipeAnchorBlockEntity second) {
        return PipeAnchor.link(first, second);
    }

    public static LinkResult canLink(FluidPipeAnchorBlockEntity first, FluidPipeAnchorBlockEntity second) {
        return PipeAnchor.canLink(first, second);
    }

    boolean matchFluidType(FluidPipeAnchorBlockEntity other) {
        if (getFluidType() == HbmFluids.NONE && other.getFluidType() != HbmFluids.NONE) {
            setFluidType(other.getFluidType());
        }
        if (other.getFluidType() == HbmFluids.NONE && getFluidType() != HbmFluids.NONE) {
            other.setFluidType(getFluidType());
        }
        return getFluidType() == other.getFluidType();
    }

    @Override
    public void setFluidType(FluidType type) {
        FluidType previous = getFluidType();
        super.setFluidType(type);
        if (previous != getFluidType()) {
            refreshRemotePartners();
        }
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

    /**
     * The legacy description packet writes the pipeline base state, including
     * its linked anchors.  Keep that transient client state separate from
     * world loading: the base pipe's normal update tag deliberately contains
     * only its fluid type.
     */
    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        links.write(tag, false);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        readClientTypeTag(tag);
        links.read(tag, worldPosition);
    }

    public void disconnectAllRemotePartners() {
        links.disconnect(this);
    }

    private void refreshRemotePartners() {
        if (level == null || level.isClientSide) {
            return;
        }
        for (BlockPos remotePos : getRemoteConnectionsView()) {
            BlockEntity remoteEntity = level.getBlockEntity(remotePos);
            if (remoteEntity instanceof FluidPipeAnchorBlockEntity remote) {
                remote.refreshAfterConnectionChange();
            }
        }
    }

    private void refreshAfterConnectionChange() {
        setChanged();
        if (level == null || level.isClientSide) {
            return;
        }
        refreshFluidNode();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        if (getBlockState().getBlock() instanceof HbmFluidNodeBlock nodeBlock) {
            nodeBlock.updateFluidConnectionGraph(level, worldPosition);
        }
    }
}
