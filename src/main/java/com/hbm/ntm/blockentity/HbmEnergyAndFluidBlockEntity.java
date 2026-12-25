package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.tile.InfoProviderEC;
import com.hbm.ntm.compat.CompatEnergyControl;
import com.hbm.ntm.energy.HbmEnergyConnector;
import com.hbm.ntm.energy.ForgeEnergyAdapter;
import com.hbm.ntm.energy.HbmEnergyHandler;
import com.hbm.ntm.energy.HbmLoadedEnergy;
import com.hbm.ntm.energy.HbmEnergySideMode;
import com.hbm.ntm.energy.HbmEnergyStorage;
import com.hbm.ntm.energy.HbmEnergyUtil;
import com.hbm.ntm.energy.HbmEnergyPortInspectable;
import com.hbm.ntm.energy.HbmEnergyUtil.EnergyPort;
import com.hbm.ntm.fluid.HbmFluidTank;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public abstract class HbmEnergyAndFluidBlockEntity extends HbmFluidNetworkBlockEntity
        implements HbmEnergyConnector, HbmEnergyHandler, HbmLoadedEnergy, HbmEnergyPortInspectable, InfoProviderEC {
    private static final String TAG_ENERGY = "Energy";

    protected final HbmEnergyStorage energy;
    private LazyOptional<IEnergyStorage> forgeEnergy;
    private LazyOptional<IEnergyStorage> forgeEnergyInput;
    private LazyOptional<IEnergyStorage> forgeEnergyOutput;
    private boolean energyPortSubscriptionDirty = true;
    private boolean energyPortProviderSubscribed;
    private boolean energyPortReceiverSubscribed;
    private int lastEnergyPortShapeSignature = Integer.MIN_VALUE;

    protected HbmEnergyAndFluidBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state,
            HbmEnergyStorage energy, List<HbmFluidTank> tanks) {
        super(type, pos, state, tanks);
        this.energy = energy;
        this.energy.setLoadedCheck(this::isEnergyLoaded);
        createEnergyCapabilities();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        createEnergyCapabilities();
    }

    private void createEnergyCapabilities() {
        forgeEnergy = com.hbm.ntm.util.MachineCapabilityLease.create(
                live -> new ForgeEnergyAdapter(energy, true, true, live));
        forgeEnergyInput = com.hbm.ntm.util.MachineCapabilityLease.create(
                live -> new ForgeEnergyAdapter(energy, true, false, live));
        forgeEnergyOutput = com.hbm.ntm.util.MachineCapabilityLease.create(
                live -> new ForgeEnergyAdapter(energy, false, true, live));
    }

    public static <T extends HbmEnergyAndFluidBlockEntity> void serverTick(Level level, BlockPos pos, BlockState state, T blockEntity) {
        HbmFluidNetworkBlockEntity.serverTick(level, pos, state, blockEntity);
        if (!level.isClientSide) {
            blockEntity.refreshEnergyPortSubscriptions();
        }
    }

    @Override
    public long getPower() {
        return energy.getPower();
    }

    @Override
    public Object energyStorageIdentity() {
        return energy;
    }

    @Override
    public void setPower(long power) {
        energy.setPower(power);
    }

    @Override
    public long getMaxPower() {
        return energy.getMaxPower();
    }

    @Override
    public boolean isEnergyLoaded() {
        return level != null && !isRemoved();
    }

    @Override
    public void provideExtraInfo(CompoundTag data) {
        CompatEnergyControl.getEnergyData(this, data);
    }

    /**
     * The fluid base serializes its tanks for chunk and block-update packets,
     * but an energy-and-fluid machine also needs its HE store at that same
     * boundary.  Legacy packet serializers carried both values together.
     */
    @Override
    public CompoundTag getClientSyncTag() {
        CompoundTag tag = super.getClientSyncTag();
        tag.put(TAG_ENERGY, energy.serializeNBT());
        return tag;
    }

    @Override
    public void handleClientSyncTag(CompoundTag tag) {
        super.handleClientSyncTag(tag);
        if (tag.contains(TAG_ENERGY)) {
            energy.deserializeNBT(tag.getCompound(TAG_ENERGY));
        }
    }

    protected HbmEnergySideMode getEnergySideMode(@Nullable Direction side) {
        return HbmEnergySideMode.BOTH;
    }

    protected Iterable<EnergyPort> getEnergyPorts() {
        return List.of();
    }

    @Override
    public HbmEnergyUtil.PortSetSnapshot inspectEnergyPorts() {
        return level == null
                ? new HbmEnergyUtil.PortSetSnapshot(0, 0, 0, 0, 0, 0, 0L, 0L)
                : HbmEnergyUtil.inspectPorts(level, worldPosition, getEnergyPorts());
    }

    protected boolean canAccessEnergy(@Nullable Direction side) {
        return getEnergySideMode(side) != HbmEnergySideMode.NONE;
    }

    protected boolean canReceiveEnergy(@Nullable Direction side) {
        return getEnergySideMode(side).canReceive();
    }

    protected boolean canExtractEnergy(@Nullable Direction side) {
        return getEnergySideMode(side).canExtract();
    }

    @Override
    public boolean canConnectEnergy(@Nullable Direction side) {
        return canAccessEnergy(side);
    }

    protected boolean shouldSubscribeAsEnergyReceiver() {
        return getMaxPower() > 0L && canReceiveEnergy(null);
    }

    protected boolean shouldSubscribeAsEnergyProvider() {
        return canExtractEnergy(null);
    }

    /**
     * Opt-in for legacy hosts whose direct Energy Mk2 receiver subscription was
     * retried from every production tick. Most hosts retain the staggered
     * keepalive below; subclasses must have a matching 1.7.10 call site.
     */
    protected boolean shouldRefreshEnergyPortSubscriptionsEveryTick() {
        return false;
    }

    /**
     * Opt-in for legacy receivers whose only direct Energy Mk2 subscription
     * pass ran on the world's exact twenty-tick boundary.
     */
    protected boolean usesLegacyTwentyTickEnergyPortSubscriptionCadence() {
        return false;
    }

    protected void refreshEnergyPortSubscriptions() {
        if (level == null || level.isClientSide) {
            return;
        }
        boolean receiverActive = shouldSubscribeAsEnergyReceiver();
        boolean providerActive = shouldSubscribeAsEnergyProvider();
        if (!shouldRefreshEnergyPortSubscriptions(receiverActive, providerActive)) {
            return;
        }
        if (energyPortReceiverSubscribed && !receiverActive) {
            HbmEnergyUtil.unsubscribeReceiverFromPorts(level, worldPosition, getEnergyPorts(), energy);
        }
        if (energyPortProviderSubscribed && !providerActive) {
            HbmEnergyUtil.unsubscribeProviderFromPorts(level, worldPosition, getEnergyPorts(), energy);
        }
        if (receiverActive) {
            HbmEnergyUtil.subscribeReceiverToPorts(level, worldPosition, getEnergyPorts(), energy);
        }
        if (providerActive) {
            HbmEnergyUtil.subscribeProviderToPorts(level, worldPosition, getEnergyPorts(), energy);
        }
        energyPortReceiverSubscribed = receiverActive;
        energyPortProviderSubscribed = providerActive;
        lastEnergyPortShapeSignature = energyPortShapeSignature(getEnergyPorts());
        energyPortSubscriptionDirty = false;
    }

    protected void markEnergyPortSubscriptionsDirty() {
        energyPortSubscriptionDirty = true;
    }

    private boolean shouldRefreshEnergyPortSubscriptions(boolean receiverActive, boolean providerActive) {
        if (usesLegacyTwentyTickEnergyPortSubscriptionCadence()) {
            // The old hosts did not subscribe early after loading or a same-position
            // cable replacement. They retried only from their `% 20 == 0` pass,
            // while an inactive endpoint must still be removed immediately.
            return (energyPortReceiverSubscribed && !receiverActive)
                    || (energyPortProviderSubscribed && !providerActive)
                    || (level != null && level.getGameTime() % 20L == 0L);
        }
        int portShapeSignature = energyPortShapeSignature(getEnergyPorts());
        return energyPortSubscriptionDirty
                || energyPortReceiverSubscribed != receiverActive
                || energyPortProviderSubscribed != providerActive
                || portShapeSignature != lastEnergyPortShapeSignature
                || shouldRefreshEnergyPortSubscriptionsEveryTick()
                || isStaggeredEnergyPortKeepalive();
    }

    private boolean isStaggeredEnergyPortKeepalive() {
        return level != null && Math.floorMod(level.getGameTime() + worldPosition.hashCode(), 20) == 0L;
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

    protected int tryProvideEnergyToPorts() {
        return level == null || level.isClientSide
                ? 0
                : HbmEnergyUtil.tryProvideToPorts(level, worldPosition, getEnergyPorts(), energy);
    }

    protected long pushForgeEnergyToPorts(long maxTransfer) {
        return level == null || level.isClientSide
                ? 0L
                : HbmEnergyUtil.pushForgeEnergyToPorts(level, worldPosition, getEnergyPorts(), energy, maxTransfer);
    }

    protected void clearEnergyPortSubscriptions() {
        if (level == null || level.isClientSide) {
            return;
        }
        HbmEnergyUtil.unsubscribeReceiverFromPorts(level, worldPosition, getEnergyPorts(), energy);
        HbmEnergyUtil.unsubscribeProviderFromPorts(level, worldPosition, getEnergyPorts(), energy);
        energyPortReceiverSubscribed = false;
        energyPortProviderSubscribed = false;
        energyPortSubscriptionDirty = true;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put(TAG_ENERGY, energy.serializeNBT());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        energy.deserializeNBT(tag.getCompound(TAG_ENERGY));
        markEnergyPortSubscriptionsDirty();
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        forgeEnergy.invalidate();
        forgeEnergyInput.invalidate();
        forgeEnergyOutput.invalidate();
    }

    @Override
    public void setRemoved() {
        clearEnergyPortSubscriptions();
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        clearEnergyPortSubscriptions();
        super.onChunkUnloaded();
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.ENERGY) {
            HbmEnergySideMode mode = getEnergySideMode(side);
            if (mode.canReceive() && mode.canExtract()) {
                return forgeEnergy.cast();
            }
            if (mode.canReceive()) {
                return forgeEnergyInput.cast();
            }
            if (mode.canExtract()) {
                return forgeEnergyOutput.cast();
            }
        }
        return super.getCapability(capability, side);
    }
}
