package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.ntl.PneumaticConnector;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.HbmStandardFluidReceiver;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticNetwork;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticNode;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticNodespace;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticUtil;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** TilePortShapes.around for pneumatic compressors and the two storage providers. */
public abstract class PneumaticAirBlockEntity extends HbmFluidNetworkBlockEntity
        implements HbmStandardFluidReceiver, PneumaticConnector {
    public static final int AIR_CAPACITY = 4_000;

    protected PneumaticNode pneumaticNode;
    private boolean unloaded;

    protected PneumaticAirBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, List.of(new HbmFluidTank(HbmFluids.AIR, AIR_CAPACITY).withPressure(1)));
    }

    @Override
    public final boolean supportsFluidSettingsCopy() {
        // The settings tool copies filters or paint, never the fixed compressor fluid.
        return false;
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        // Older generic settings tools could repurpose this tank. Do not interpret a different fluid as AIR.
        compair().setTankType(HbmFluids.AIR);
        if (compair().getPressure() <= 0) compair().withPressure(1);
    }

    public HbmFluidTank compair() {
        return getAllTanks().get(0);
    }

    @Override
    public List<HbmFluidTank> getReceivingTanks() {
        return getAllTanks();
    }

    @Override
    protected Set<Direction> getFluidConnections(FluidType type) {
        // One node at the host, distinct from the sides exposed to external handlers.
        return type == HbmFluids.AIR ? PneumaticUtil.allConnections() : Set.of();
    }

    @Override
    protected boolean shouldSubscribeAsFluidReceiver(FluidType type) {
        return type == HbmFluids.AIR && shouldCreateFluidNode();
    }

    @Override
    protected boolean shouldRefreshFluidNodeStateNow() {
        return shouldCreateFluidNode() != (getFluidNode(HbmFluids.AIR) != null)
                || super.shouldRefreshFluidNodeStateNow();
    }

    @Override
    protected boolean shouldRefreshFluidNetworkSubscriptionsNow() {
        // A network can be replaced without replacing the host node. Join the
        // replacement immediately, then use the shared staggered lease renewal.
        var network = getFluidNet(HbmFluids.AIR);
        return network != null && network.isValid() && !network.isSubscribed(this)
                || super.shouldRefreshFluidNetworkSubscriptionsNow();
    }

    public final void refreshPneumaticNode() {
        if (level == null || level.isClientSide || unloaded || isRemoved()
                || pneumaticNode != null && !pneumaticNode.isExpired()) return;
        pneumaticNode = PneumaticNodespace.getNode(level, worldPosition);
        if (pneumaticNode == null || pneumaticNode.isExpired()) {
            pneumaticNode = PneumaticNodespace.createNode(level,
                    new PneumaticNode(worldPosition, PneumaticUtil.allConnections()));
        }
    }

    public PneumaticNetwork getPneumaticNet() {
        return pneumaticNode == null || !pneumaticNode.hasValidNet() || pneumaticNode.isExpired()
                ? null : pneumaticNode.getPneumaticNet();
    }

    public final void removePneumaticNode() {
        if (level != null && !level.isClientSide && pneumaticNode != null
                && PneumaticNodespace.getNode(level, worldPosition) == pneumaticNode) {
            PneumaticNodespace.destroyNode(level, pneumaticNode);
        }
        pneumaticNode = null;
    }

    @Override
    public final boolean isLoaded() {
        return !unloaded && !isRemoved() && level != null;
    }

    @Override
    public void onLoad() {
        unloaded = false;
        super.onLoad();
        refreshPneumaticNode();
    }

    @Override
    public void setRemoved() {
        // Forge also calls setRemoved when releasing the old host after a chunk unload.
        if (!unloaded) removePneumaticNode();
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        unloaded = true;
        // Only the AIR port is disabled here. The pneumatic graph survives unload.
        removeFluidNode();
        super.onChunkUnloaded();
    }
}
