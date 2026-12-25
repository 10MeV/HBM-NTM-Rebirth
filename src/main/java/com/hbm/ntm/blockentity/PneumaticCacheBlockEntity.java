package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.ntl.PneumaticConnector;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticNetwork;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticNode;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticNodespace;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticStackCache;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Common six-sided access node and cache of the terminal, importer and exporter. */
public abstract class PneumaticCacheBlockEntity extends BlockEntity implements MenuProvider, PneumaticConnector {
    private PneumaticNode node;
    protected PneumaticStackCache cache;
    private boolean unloaded;

    protected PneumaticCacheBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public PneumaticStackCache getCache() {
        return cache;
    }

    public PneumaticNetwork getPneumaticNet() {
        return node == null || node.isExpired() || !node.hasValidNet() ? null : node.getPneumaticNet();
    }

    @Override
    public boolean canConnectPneumatic(Direction side) {
        return side != null;
    }

    protected final boolean isCacheHostLoaded() {
        return !unloaded && !isRemoved() && level != null;
    }

    protected final boolean refreshCache() {
        if (!isCacheHostLoaded() || level.isClientSide) return false;
        if (node == null || node.isExpired()) {
            if (cache != null) cache.dissolveCache();
            node = PneumaticNodespace.getNode(level, worldPosition);
            if (node == null || node.isExpired()) {
                node = PneumaticNodespace.createNode(level, new PneumaticNode(worldPosition));
            }
        }
        if (cache == null || cache.hasExpired()) cache = new PneumaticStackCache(worldPosition);
        PneumaticNetwork network = getPneumaticNet();
        if (network != null) network.addStackCache(cache);
        return true;
    }

    private void releaseCache() {
        // A late Forge callback for this instance must never remove a replacement at the same position.
        if (node != null && level != null && !level.isClientSide && PneumaticNodespace.getNode(level, worldPosition) == node) {
            PneumaticNodespace.destroyNode(level, node);
        }
        node = null;
        if (cache != null) {
            cache.dissolveCache();
            cache = null;
        }
    }

    @Override
    public void onLoad() {
        unloaded = false;
        super.onLoad();
    }

    @Override
    public void onChunkUnloaded() {
        unloaded = true;
        releaseCache();
        super.onChunkUnloaded();
    }

    @Override
    public void setRemoved() {
        releaseCache();
        super.setRemoved();
    }
}
