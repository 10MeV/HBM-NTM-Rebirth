package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.block.LegacyLookOverlay;
import com.hbm.ntm.energy.HbmEnergySideMode;
import com.hbm.ntm.energy.HbmEnergyStorage;
import com.hbm.ntm.energy.HbmEnergyUtil.EnergyPort;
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

public final class AirPurifierBlockEntity extends HbmEnergyNetworkBlockEntity {
    // Space AirPump: 20 cells/tick. Space AirScrubber: 10 HE/unit, 10000 HE buffer.
    public static final int CELLS_PER_TICK = 20;
    public static final long HE_PER_CELL = 10;
    public static final long MAINTENANCE_HE = 10;
    private static final List<EnergyPort> PORTS = Arrays.stream(Direction.values())
            .map(dir -> new EnergyPort(new BlockPos(dir.getStepX(), dir.getStepY(), dir.getStepZ()), dir)).toList();
    private SealedRoomManager.Handle room;
    private int purified;
    private int displayedVolume;
    private RoomStatus displayedStatus = RoomStatus.SCANNING;
    private boolean running;
    private long lastPaidTick = Long.MIN_VALUE;
    private long purifiedRevision = Long.MIN_VALUE;

    public AirPurifierBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.AIR_PURIFIER.get(), pos, state, new HbmEnergyStorage(10_000, 10_000, 0));
    }

    @Override protected boolean shouldSubscribeAsReceiver() { return true; }
    @Override protected HbmEnergySideMode getEnergySideMode(@Nullable Direction side) { return HbmEnergySideMode.INPUT; }
    @Override protected Iterable<EnergyPort> getEnergyPorts() { return PORTS; }

    @Override public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel server) {
            closeRoom();
            room = SealedRoomManager.get(server).register(worldPosition, CleanroomBoundary.INSTANCE);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AirPurifierBlockEntity purifier) {
        HbmEnergyNetworkBlockEntity.serverTick(level, pos, state, purifier);
        if (!(level instanceof ServerLevel server)) return;
        if (purifier.room == null) purifier.room = SealedRoomManager.get(server).register(pos, CleanroomBoundary.INSTANCE);
        long oldPower = purifier.getPower();
        if (purifier.purifiedRevision != purifier.room.revision()) {
            purifier.purified = 0;
            purifier.purifiedRevision = purifier.room.revision();
        }
        purifier.running = false;
        purifier.displayedStatus = purifier.room.status();
        if (purifier.displayedStatus == RoomStatus.SEALED) {
            purifier.displayedVolume = purifier.room.volume();
            purifier.purified = Math.min(purifier.purified, purifier.displayedVolume);
            int remaining = purifier.displayedVolume - purifier.purified;
            int toPurify = (int) Math.min(Math.min(remaining, CELLS_PER_TICK), purifier.getPower() / HE_PER_CELL);
            long cost = remaining > 0 ? toPurify * HE_PER_CELL : MAINTENANCE_HE;
            if (cost > 0 && purifier.getPower() >= cost && (remaining == 0 || toPurify > 0)) {
                purifier.setPower(purifier.getPower() - cost);
                purifier.purified += toPurify;
                purifier.running = true;
                purifier.lastPaidTick = level.getGameTime();
            }
        } else if (purifier.displayedStatus != RoomStatus.SCANNING && purifier.displayedStatus != RoomStatus.INVALIDATED) {
            purifier.purified = 0;
            purifier.displayedVolume = 0;
        }
        if (oldPower != purifier.getPower()) purifier.setChanged();
        purifier.networkPackNT(100);
    }

    public int purifiedVolume() { return purified; }
    public boolean isRoomClean() {
        return level != null && room != null && room.status() == RoomStatus.SEALED && room.volume() > 0
                && purifiedRevision == room.revision()
                && purified >= room.volume() && getPower() >= MAINTENANCE_HE
                && lastPaidTick >= level.getGameTime() - 1;
    }

    public LegacyLookOverlay lookOverlay() {
        String status = displayedStatus == RoomStatus.SEALED
                ? (!running ? "no_power" : purified >= displayedVolume ? "clean" : "purifying")
                : displayedStatus.name().toLowerCase(Locale.ROOT);
        return LegacyLookOverlay.forBlock(this, List.of(
                Component.translatable("cleanroom.hbm_ntm_rebirth.energy", getPower(), getMaxPower()),
                Component.translatable("cleanroom.hbm_ntm_rebirth.status." + status),
                Component.translatable("cleanroom.hbm_ntm_rebirth.progress", purified, displayedVolume)));
    }

    @Override public CompoundTag getClientSyncTag() {
        CompoundTag tag = super.getClientSyncTag();
        tag.putInt("purified", purified);
        tag.putInt("volume", displayedVolume);
        tag.putString("roomStatus", displayedStatus.name());
        tag.putBoolean("running", running);
        return tag;
    }

    @Override public void handleClientSyncTag(CompoundTag tag) {
        super.handleClientSyncTag(tag);
        purified = Math.max(0, tag.getInt("purified"));
        displayedVolume = Math.max(0, tag.getInt("volume"));
        try { displayedStatus = RoomStatus.valueOf(tag.getString("roomStatus")); }
        catch (IllegalArgumentException ignored) { displayedStatus = RoomStatus.SCANNING; }
        running = tag.getBoolean("running");
    }

    private void closeRoom() {
        if (room != null) room.close();
        room = null;
        purified = 0;
        running = false;
        lastPaidTick = Long.MIN_VALUE;
        purifiedRevision = Long.MIN_VALUE;
    }
    @Override public void setRemoved() { closeRoom(); super.setRemoved(); }
    @Override public void onChunkUnloaded() { closeRoom(); super.onChunkUnloaded(); }
}
