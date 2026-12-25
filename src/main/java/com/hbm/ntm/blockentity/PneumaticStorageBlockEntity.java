package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.ntl.ISlotMonitorProvider;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.network.HbmGuiControlSecurity;
import com.hbm.ntm.network.HbmLegacyControlReceiver;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticNetwork;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticSlotMonitor;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticStackCache;
import com.hbm.ntm.uninos.networkproviders.pneumatic.PneumaticUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Common pressure, inventory monitors and lifetime of TileEntityPneumaticStorageBase. */
public abstract class PneumaticStorageBlockEntity extends PneumaticAirBlockEntity
        implements ISlotMonitorProvider, MenuProvider, HbmLegacyControlReceiver {
    private final PneumaticSlotMonitor[] monitors;
    private boolean wasAvailable;

    protected PneumaticStorageBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int slots) {
        super(type, pos, state);
        monitors = new PneumaticSlotMonitor[slots];
        for (int slot = 0; slot < slots; slot++) {
            monitors[slot] = new PneumaticSlotMonitor(slot, this);
        }
    }

    protected final void tickStorage(Level level, BlockPos pos, BlockState state) {
        if (level.isClientSide || !isLoaded()) return;
        HbmFluidNetworkBlockEntity.serverTick(level, pos, state, this);
        boolean available = isAvailable();
        if (available != wasAvailable) {
            wasAvailable = available;
            markAvailabilityChanged();
        }
        refreshPneumaticNode();
        PneumaticNetwork network = getRelevantNetwork();
        if (network != null) network.addStorage(this);

        int fill = compair().getFill();
        if (fill > 0) {
            // The original Math.ceil receives the result of integer division.
            int consumption = fill * 9 / compair().getMaxFill() + 1;
            compair().setFill(Math.max(fill - consumption, 0));
        }
        updateMonitors();
        networkPackNT(15);
    }

    public boolean isAvailable() {
        return isLoaded() && compair().getFill() > 0;
    }

    @Override
    public boolean isAvailableToCache(PneumaticStackCache cache) {
        if (!isAvailable() || cache == null) return false;
        int range = PneumaticUtil.rangeForPressure(compair().getPressure());
        return worldPosition.distSqr(cache.getPos()) <= (double) range * range;
    }

    @Override
    public PneumaticSlotMonitor[] getMonitors() {
        return monitors;
    }

    @Override
    public PneumaticNetwork getRelevantNetwork() {
        return getPneumaticNet();
    }

    @Override
    public boolean hasExpired() {
        return !isAvailable() || pneumaticNode == null || pneumaticNode.isExpired();
    }

    @Override
    public long getReceiverSpeed(FluidType type, int pressure) {
        return 1_000_000_000L;
    }

    @Override
    public boolean canConnectFluid(FluidType type, Direction side) {
        return side != null;
    }

    @Override
    public boolean hasPermission(ServerPlayer player) {
        return HbmGuiControlSecurity.hasLegacyMachineUsePermission(player, this);
    }

    @Override
    public void receiveControl(ServerPlayer player, CompoundTag data) {
        if (!data.contains("pressure")) return;
        int pressure = compair().getPressure() + 1;
        compair().setTankType(HbmFluids.AIR);
        compair().withPressure(pressure > HbmFluidTank.HIGHEST_VALID_PRESSURE ? 1 : pressure);
        markAvailabilityChanged();
    }

    private void markAvailabilityChanged() {
        for (PneumaticSlotMonitor monitor : monitors) monitor.availabilityHasChanged();
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        detachFromPneumaticNetwork();
    }

    @Override
    public void setRemoved() {
        detachFromPneumaticNetwork();
        super.setRemoved();
    }

    private void detachFromPneumaticNetwork() {
        for (PneumaticSlotMonitor monitor : monitors) monitor.detachFromCaches();
        PneumaticNetwork network = getRelevantNetwork();
        if (network != null) network.removeStorage(this);
    }
}
