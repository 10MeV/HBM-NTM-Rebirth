package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.block.LegacyLookOverlay;
import com.hbm.ntm.energy.HbmEnergySideMode;
import com.hbm.ntm.energy.HbmEnergyStorage;
import com.hbm.ntm.energy.HbmEnergyUtil.EnergyPort;
import com.hbm.ntm.fluid.*;
import com.hbm.ntm.fluid.HbmFluidUtil.FluidPort;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.room.CleanroomBoundary;
import com.hbm.ntm.room.RoomStatus;
import com.hbm.ntm.room.SealedRoomManager;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public final class AirPurifierBlockEntity extends HbmEnergyNetworkBlockEntity
        implements HbmStandardFluidReceiver, HbmFluidConnector {
    // Shared concentration, fixed per-device energy and compressed-air supply (user design, 2026-12-12).
    public static final double PERCENT_CAPACITY_PER_SECOND = 100.0;
    public static final long PURIFICATION_HE_PER_SECOND = 10_000;
    public static final long MAINTENANCE_HE_PER_SECOND = 100;
    public static final int AIR_CAPACITY = 8_000;
    public static final int AIR_PER_SECOND = 1_000;
    public static final int AIR_PER_TICK = AIR_PER_SECOND / 20;
    // Match the AIR reserve's operating time at the purification rate.
    public static final long ENERGY_CAPACITY = PURIFICATION_HE_PER_SECOND * AIR_CAPACITY / AIR_PER_SECOND;
    private static final long LEGACY_ENERGY_CAPACITY = 262_144_000L;
    private static final List<EnergyPort> PORTS = Arrays.stream(Direction.values())
            .map(dir -> new EnergyPort(new BlockPos(dir.getStepX(), dir.getStepY(), dir.getStepZ()), dir)).toList();
    private static final List<FluidPort> FLUID_PORTS=PORTS.stream().map(p->new FluidPort(p.offset(),p.direction())).toList();
    private final HbmFluidTank compressedAir=new HbmFluidTank(HbmFluids.AIR,AIR_CAPACITY);
    private final List<HbmFluidTank> tanks=List.of(compressedAir);
    private final HbmFluidPortSubscriptionTracker fluidSubscriptions=new HbmFluidPortSubscriptionTracker();
    private net.minecraftforge.common.util.LazyOptional<net.minecraftforge.fluids.capability.IFluidHandler> fluidCapability=
            net.minecraftforge.common.util.LazyOptional.of(this::createFluidAdapter);
    private net.minecraftforge.common.util.LazyOptional<net.minecraftforge.energy.IEnergyStorage> energyInput =
            net.minecraftforge.common.util.LazyOptional.of(this::createEnergyInput);
    private boolean chunkUnavailable;
    private boolean capabilitiesAvailable=true;
    private SealedRoomManager.Handle room;
    private double displayedPercent;
    private int displayedVolume;
    private RoomStatus displayedStatus = RoomStatus.SCANNING;
    private boolean running;
    private long lastPaidTick = Long.MIN_VALUE;
    private long lastOperationTick = Long.MIN_VALUE;
    private long paidRevision = Long.MIN_VALUE;

    public AirPurifierBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.AIR_PURIFIER.get(), pos, state, new PurifierStorage());
        ((PurifierStorage) energy).onCharge = this::setChanged;
    }

    /** Both cable and FE charge this storage, including while a room is idle. */
    private static final class PurifierStorage extends HbmEnergyStorage {
        private Runnable onCharge;
        private long oldChargeAllowance;

        PurifierStorage() { super(ENERGY_CAPACITY, ENERGY_CAPACITY, 0); }

        @Override public long getMaxPower() {
            return Math.max(super.getMaxPower(), oldChargeAllowance);
        }

        @Override public void setPower(long power) {
            super.setPower(power);
            oldChargeAllowance = Math.min(oldChargeAllowance, getPower());
        }

        @Override public void deserializeNBT(CompoundTag tag) {
            long savedPower = Math.min(tag.getLong(DEFAULT_POWER_TAG), LEGACY_ENERGY_CAPACITY);
            // Over-capacity charge already in a save can be used but cannot be replenished.
            oldChargeAllowance = Math.max(0, savedPower);
            setPower(savedPower);
        }

        @Override public long transferPower(long amount) {
            if (!isEnergyLoaded()) return amount;
            long remaining = super.transferPower(amount);
            if (amount > 0 && remaining < amount) onCharge.run();
            return remaining;
        }
    }
    private net.minecraftforge.energy.IEnergyStorage createEnergyInput() {
        return new com.hbm.ntm.energy.ForgeEnergyAdapter(energy, true, false);
    }

    @Override protected boolean shouldSubscribeAsReceiver() { return true; }
    @Override protected HbmEnergySideMode getEnergySideMode(@Nullable Direction side) { return HbmEnergySideMode.INPUT; }
    @Override protected Iterable<EnergyPort> getEnergyPorts() { return PORTS; }
    public HbmFluidTank getCompressedAirTank() { return compressedAir; }
    @Override public List<HbmFluidTank> getAllTanks() { return tanks; }
    @Override public List<HbmFluidTank> getReceivingTanks() { return tanks; }
    @Override public boolean isEnergyLoaded() { return super.isEnergyLoaded() && !chunkUnavailable && capabilitiesAvailable; }
    @Override public boolean canConnectFluid(FluidType type,Direction side) { return side!=null&&type==HbmFluids.AIR; }
    @Override public long getDemand(FluidType type,int pressure) {
        return isEnergyLoaded()?HbmStandardFluidReceiver.super.getDemand(type,pressure):0;
    }
    @Override public long transferFluid(FluidType type,int pressure,long amount) {
        if(!isEnergyLoaded())return amount;
        long rest=HbmStandardFluidReceiver.super.transferFluid(type,pressure,amount);
        if(rest!=amount)setChanged();
        return rest;
    }
    @Override public HbmFluidTankSet.TankTransferReport transferFluidReport(FluidType type, int pressure, long amount) {
        if (!isEnergyLoaded()) return HbmFluidTankSet.TankTransferReport.empty(type, pressure, amount, false);
        var report = HbmStandardFluidReceiver.super.transferFluidReport(type, pressure, amount);
        if (report.moved()) setChanged();
        return report;
    }

    @Override public void onLoad() {
        chunkUnavailable=false;
        super.onLoad();
        if (level instanceof ServerLevel server) {
            closeRoom();
            room = SealedRoomManager.get(server).register(worldPosition, CleanroomBoundary.INSTANCE);
            fluidSubscriptions.refreshReceiverNoReport(level,worldPosition,FLUID_PORTS,compressedAir,this);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AirPurifierBlockEntity purifier) {
        if (!(level instanceof ServerLevel server)) return;
        if(!purifier.isEnergyLoaded())return;
        HbmEnergyNetworkBlockEntity.serverTick(level, pos, state, purifier);
        if(Math.floorMod(level.getGameTime()+pos.hashCode(),20)==0)
            purifier.fluidSubscriptions.refreshReceiverNoReport(level,pos,FLUID_PORTS,purifier.compressedAir,purifier);
        if (purifier.room == null) purifier.room = SealedRoomManager.get(server).register(pos, CleanroomBoundary.INSTANCE);
        long now = level.getGameTime();
        if (purifier.lastOperationTick == now) return;
        purifier.lastOperationTick = now;
        purifier.running = false;
        int volume = purifier.room.environmentVerified() ? purifier.room.volume() : 0;
        if (volume > 0) {
            boolean full = purifier.room.maintenanceTick();
            long cost = energyPerTick(full);
            if (purifier.getPower() >= cost && purifier.compressedAir.getFill()>=AIR_PER_TICK) {
                purifier.setPower(purifier.getPower() - cost);
                purifier.compressedAir.drain(AIR_PER_TICK,false);
                if (!full) purifier.room.purify(PERCENT_CAPACITY_PER_SECOND / 100.0 / 20.0 / volume);
                purifier.running = true;
                purifier.lastPaidTick = now;
                purifier.paidRevision = purifier.room.revision();
                purifier.setChanged();
            }
            purifier.room.finishOperation(purifier.running);
        }
        purifier.displayedStatus = purifier.room.status();
        purifier.displayedVolume = purifier.room.lastVolume();
        purifier.displayedPercent = purifier.room.cleanlinessPercent();
        purifier.networkPackNT(100);
    }

    /** Current shared physical concentration, even while leaking or without power. */
    public double cleanlinessPercent() {
        return level != null && !level.isClientSide && room != null ? room.cleanlinessPercent() : displayedPercent;
    }
    public boolean environmentVerified() { return room != null && room.environmentVerified(); }
    private static long energyPerTick(boolean full) {
        return (full ? MAINTENANCE_HE_PER_SECOND : PURIFICATION_HE_PER_SECOND) / 20;
    }
    public boolean isEnvironmentPowered() {
        if (level == null || !isEnergyLoaded() || !running || !environmentVerified()
                || paidRevision != room.revision() || getPower() <= 0) return false;
        long now = level.getGameTime();
        // Machines may tick before their purifier. The previous payment only
        // carries permission forward if both supplies cover this tick's rate.
        return lastPaidTick == now || lastPaidTick == now - 1
                && compressedAir.getFill() >= AIR_PER_TICK && getPower() > energyPerTick(room.maintenanceTick());
    }
    /** Door proof preserves concentration only while this provider still has its operating supplies. */
    public boolean hasDoorRevalidationPower() {
        return level != null && isEnergyLoaded() && room != null && room.lastVolume() > 0
                && (lastPaidTick == level.getGameTime() && getPower() > 0
                || getPower() >= energyPerTick(true) && compressedAir.getFill() >= AIR_PER_TICK);
    }
    /** A supplied unit awaiting its tick can defer a failure, never authorize processing. */
    public boolean hasCycleSupply(boolean maintenance) {
        return level != null && isEnergyLoaded()
                && (lastPaidTick == level.getGameTime() && getPower() > 0
                || getPower() > energyPerTick(maintenance) && compressedAir.getFill() >= AIR_PER_TICK);
    }
    /** Derived legacy display only; never stored as a count or used to authorize. */
    @Deprecated public int purifiedVolume() { return (int) (cleanlinessPercent() / 100.0 * displayedVolume); }
    public boolean isRoomClean() { return isEnvironmentPowered() && cleanlinessPercent() >= 100.0; }

    public LegacyLookOverlay lookOverlay() {
        String status = displayedStatus == RoomStatus.SEALED
                ? (!running ? compressedAir.getFill()<AIR_PER_TICK?"no_air":"no_power" : cleanlinessPercent() >= 100.0 ? "clean" : "purifying")
                : displayedStatus == RoomStatus.UNLOADED && displayedVolume == 0 ? "open"
                : displayedStatus.name().toLowerCase(Locale.ROOT);
        return LegacyLookOverlay.forBlock(this, List.of(
                Component.translatable("cleanroom.hbm_ntm_rebirth.energy", getPower(), getMaxPower()),
                com.hbm.ntm.api.block.LegacyLookOverlayLines.compactTank(true,compressedAir),
                Component.translatable("cleanroom.hbm_ntm_rebirth.status." + status),
                Component.translatable("cleanroom.hbm_ntm_rebirth.percentage", String.format(Locale.ROOT, "%.2f", cleanlinessPercent()), displayedVolume)));
    }

    @Override public CompoundTag getClientSyncTag() {
        CompoundTag tag = super.getClientSyncTag();
        tag.putDouble("cleanlinessPercent", cleanlinessPercent());
        tag.putInt("volume", displayedVolume);
        tag.putString("roomStatus", displayedStatus.name());
        tag.putBoolean("running", running);
        compressedAir.writeToNbt(tag,"compressedAir");
        return tag;
    }

    @Override public void handleClientSyncTag(CompoundTag tag) {
        super.handleClientSyncTag(tag);
        double percent = tag.getDouble("cleanlinessPercent");
        displayedPercent = Double.isFinite(percent) ? Math.max(0, Math.min(100, percent)) : 0;
        displayedVolume = Math.max(0, tag.getInt("volume"));
        try { displayedStatus = RoomStatus.valueOf(tag.getString("roomStatus")); }
        catch (IllegalArgumentException ignored) { displayedStatus = RoomStatus.SCANNING; }
        running = tag.getBoolean("running");
        readAir(tag);
    }

    private void closeRoom() {
        if (room != null) room.close();
        room = null;
        displayedPercent = 0;
        running = false;
        lastPaidTick = Long.MIN_VALUE;
        lastOperationTick = Long.MIN_VALUE;
    }
    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        compressedAir.writeToNbt(tag,"compressedAir");
    }
    @Override public void load(CompoundTag tag) {
        super.load(tag);
        readAir(tag);
    }
    private void readAir(CompoundTag tag) {
        compressedAir.readFromNbt(tag,"compressedAir");
        compressedAir.setTankType(HbmFluids.AIR);
        compressedAir.withPressure(0);
        compressedAir.changeTankSize(AIR_CAPACITY);
    }
    private void detachAir() {
        if(level!=null&&!level.isClientSide)fluidSubscriptions.detachAllTracked(level,worldPosition,this,null);
    }
    @Override public void setRemoved() { detachAir(); closeRoom(); super.setRemoved(); }
    @Override public void onChunkUnloaded() {
        chunkUnavailable=true;
        detachAir();
        if (room != null) room.suspendProvider();
        closeRoom();
        super.onChunkUnloaded();
    }
    private net.minecraftforge.fluids.capability.IFluidHandler createFluidAdapter() {
        return new ForgeFluidHandlerAdapter(tanks,List.of(),0,true,false,this::setChanged) {
            @Override protected boolean canFillNow() { return isEnergyLoaded()&&super.canFillNow(); }
        };
    }
    @Override public <T> net.minecraftforge.common.util.LazyOptional<T> getCapability(
            net.minecraftforge.common.capabilities.Capability<T> capability,@Nullable Direction side) {
        if(capability==net.minecraftforge.common.capabilities.ForgeCapabilities.FLUID_HANDLER)
            return isEnergyLoaded()?fluidCapability.cast():net.minecraftforge.common.util.LazyOptional.empty();
        if (capability == net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY)
            return isEnergyLoaded() ? energyInput.cast() : net.minecraftforge.common.util.LazyOptional.empty();
        return super.getCapability(capability,side);
    }
    @Override public void invalidateCaps() {
        capabilitiesAvailable=false;fluidCapability.invalidate();energyInput.invalidate();super.invalidateCaps();
    }
    @Override public void reviveCaps() {
        super.reviveCaps();capabilitiesAvailable=true;
        energyInput=net.minecraftforge.common.util.LazyOptional.of(this::createEnergyInput);
        fluidCapability=net.minecraftforge.common.util.LazyOptional.of(this::createFluidAdapter);
    }
}
