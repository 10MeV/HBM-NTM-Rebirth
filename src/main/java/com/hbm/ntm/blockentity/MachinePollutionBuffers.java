package com.hbm.ntm.blockentity;

import api.hbm.fluid.IFluidStandardSender;
import com.hbm.inventory.fluid.tank.FluidTank;
import com.hbm.ntm.fluid.FluidReleaseType;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.fluid.HbmFluidPortSubscriptionTracker;
import com.hbm.ntm.fluid.HbmFluidUtil.FluidPort;
import com.hbm.ntm.fluid.MachineFluidSender;
import com.hbm.ntm.api.tile.LoadedTile;
import com.hbm.ntm.pollution.PollutionType;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * 1.7.10 TileEntityMachinePolluting-compatible smoke buffers.
 */
public final class MachinePollutionBuffers implements IFluidStandardSender, LoadedTile, MachineFluidSender {
    private static final String TAG_SOOT = "smoke0";
    private static final String TAG_HEAVY_METAL = "smoke1";
    private static final String TAG_POISON = "smoke2";

    public final FluidTank smoke;
    public final FluidTank smoke_leaded;
    public final FluidTank smoke_poison;
    private final List<HbmFluidTank> tanks;
    @Nullable
    private final BlockEntity owner;
    private final Map<FluidPort, List<HbmFluidPortSubscriptionTracker>> portSubscriptions = new HashMap<>();

    public MachinePollutionBuffers(int capacity) {
        this(null, capacity);
    }

    public MachinePollutionBuffers(@Nullable BlockEntity owner, int capacity) {
        this(owner, new FluidTank(HbmFluids.SMOKE, capacity),
                new FluidTank(HbmFluids.SMOKE_LEADED, capacity),
                new FluidTank(HbmFluids.SMOKE_POISON, capacity));
    }

    public MachinePollutionBuffers(FluidTank soot, FluidTank heavyMetal, FluidTank poison) {
        this(null, soot, heavyMetal, poison);
    }

    private MachinePollutionBuffers(@Nullable BlockEntity owner, FluidTank soot, FluidTank heavyMetal, FluidTank poison) {
        this.owner = owner;
        this.smoke = soot;
        this.smoke_leaded = heavyMetal;
        this.smoke_poison = poison;
        this.tanks = List.of(soot, heavyMetal, poison);
    }

    @Override
    public boolean isLoaded() {
        if (owner instanceof ProductionMachineHost host) return host.isLoaded();
        return owner == null || owner.getLevel() != null && !owner.isRemoved();
    }

    // Smoke stays a separate subscriber. Opted-in machines own the lifetime and save notification.
    @Override
    public boolean canAccessMachineFluids() {
        return !(owner instanceof MachineFluidSender host) || host.canAccessMachineFluids();
    }

    @Override
    public void onMachineFluidTransfer() {
        if (owner instanceof MachineFluidSender host) host.onMachineFluidTransfer();
    }

    @Override
    public long getFluidAvailable(FluidType type, int pressure) {
        return MachineFluidSender.super.getFluidAvailable(type, pressure);
    }

    @Override
    public void useUpFluid(FluidType type, int pressure, long amount) {
        MachineFluidSender.super.useUpFluid(type, pressure, amount);
    }

    /** Only cached ports are read here; unloading must never evaluate a machine's live layout. */
    public void detachFromNetworks() {
        if (owner != null && owner.getLevel() != null && !owner.getLevel().isClientSide) {
            for (var trackers : portSubscriptions.values()) {
                for (var tracker : trackers) {
                    tracker.detachAllTracked(owner.getLevel(), owner.getBlockPos(), null, this);
                }
            }
        }
        portSubscriptions.clear();
    }

    public List<HbmFluidTank> tanks() {
        return tanks;
    }

    @Override
    public List<HbmFluidTank> getAllTanks() {
        return tanks;
    }

    @Override
    public List<HbmFluidTank> getSendingTanks() {
        return tanks;
    }

    public FluidTank soot() {
        return smoke;
    }

    public FluidTank heavyMetal() {
        return smoke_leaded;
    }

    public FluidTank poison() {
        return smoke_poison;
    }

    public boolean pollute(Level level, BlockPos pos, PollutionType type, float amount) {
        return SmokeExhaustPollution.polluteBuffered(level, pos, tankFor(type), type, amount);
    }

    public boolean pollute(Level level, BlockPos pos, com.hbm.handler.pollution.PollutionHandler.PollutionType type,
            float amount) {
        return pollute(level, pos, type == null ? null : type.modern(), amount);
    }

    public boolean polluteFluidRelease(Level level, BlockPos pos, FluidType fluid, FluidReleaseType release,
            float legacyIgnoredAmountMb) {
        return SmokeExhaustPollution.polluteBuffered(level, pos, smoke, smoke_leaded, smoke_poison,
                fluid, release, legacyIgnoredAmountMb);
    }

    public boolean polluteFluidRelease(Level level, BlockPos pos, FluidType fluid,
            com.hbm.inventory.fluid.trait.FluidTrait.FluidReleaseType release, float legacyIgnoredAmountMb) {
        FluidReleaseType modernRelease = release == null ? FluidReleaseType.SPILL : release.modern();
        return polluteFluidRelease(level, pos, fluid, modernRelease, legacyIgnoredAmountMb);
    }

    public boolean sendSmoke(Level level, int x, int y, int z, Direction directionFromSender) {
        if (level == null || directionFromSender == null || !isLoaded()) {
            return false;
        }
        boolean sent = false;
        BlockPos connectorPos = new BlockPos(x, y, z);
        if (owner != null && !level.isClientSide) {
            var origin = owner.getBlockPos();
            var port = new FluidPort(connectorPos.subtract(origin), directionFromSender);
            // Preserve the caller's per-port product/smoke order and source retry cadence.
            var trackers = portSubscriptions.computeIfAbsent(port, ignored -> List.of(
                    new HbmFluidPortSubscriptionTracker(), new HbmFluidPortSubscriptionTracker(),
                    new HbmFluidPortSubscriptionTracker()));
            for (int i = 0; i < tanks.size(); i++) {
                // refreshProvider already performs the source direct transfer as well as subscription.
                sent |= trackers.get(i).refreshProvider(level, origin, port, tanks.get(i), this)
                        .refresh().providerPorts() > 0;
            }
            return sent;
        }
        if (smoke.getFill() > 0) {
            sent |= sendFluid(smoke, level, connectorPos, directionFromSender);
        }
        if (smoke_leaded.getFill() > 0) {
            sent |= sendFluid(smoke_leaded, level, connectorPos, directionFromSender);
        }
        if (smoke_poison.getFill() > 0) {
            sent |= sendFluid(smoke_poison, level, connectorPos, directionFromSender);
        }
        return sent;
    }

    public FluidTank[] getSmokeTanks() {
        return new FluidTank[] {smoke, smoke_leaded, smoke_poison};
    }

    public void writeLegacyNbt(CompoundTag tag) {
        smoke.writeToNBT(tag, TAG_SOOT);
        smoke_leaded.writeToNBT(tag, TAG_HEAVY_METAL);
        smoke_poison.writeToNBT(tag, TAG_POISON);
    }

    public void readLegacyNbt(CompoundTag tag) {
        smoke.readFromNBT(tag, TAG_SOOT);
        smoke_leaded.readFromNBT(tag, TAG_HEAVY_METAL);
        smoke_poison.readFromNBT(tag, TAG_POISON);
        normalizeTypes();
    }

    public void normalizeTypes() {
        normalizeType(smoke, HbmFluids.SMOKE);
        normalizeType(smoke_leaded, HbmFluids.SMOKE_LEADED);
        normalizeType(smoke_poison, HbmFluids.SMOKE_POISON);
    }

    @Nullable
    public FluidTank tankFor(PollutionType type) {
        if (type == null) {
            return null;
        }
        return switch (type) {
            case SOOT -> smoke;
            case HEAVYMETAL -> smoke_leaded;
            // Legacy TileEntityMachinePolluting routed its final catch-all
            // branch, including FALLOUT, through the poison-smoke tank.
            case POISON, FALLOUT -> smoke_poison;
        };
    }

    private static void normalizeType(HbmFluidTank tank, FluidType type) {
        if (tank.getTankType() == HbmFluids.NONE) {
            int fill = tank.getFill();
            tank.setTankType(type);
            tank.setFill(fill);
        }
    }
}
