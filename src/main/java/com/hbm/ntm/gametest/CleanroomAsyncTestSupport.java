package com.hbm.ntm.gametest;

import com.hbm.ntm.room.RoomStatus;
import com.hbm.ntm.room.SealedRoomManager;
import java.util.List;
import java.util.concurrent.locks.LockSupport;

/** Only test drivers wait; production manager.tick() never waits for worker completion. */
final class CleanroomAsyncTestSupport {
    private CleanroomAsyncTestSupport() { }
    /** Geometry/energy fixtures have a supplied AIR line; consumption tests call the production tick directly. */
    static void supplyAir(com.hbm.ntm.blockentity.AirPurifierBlockEntity unit) {
        unit.getCompressedAirTank().setFill(com.hbm.ntm.blockentity.AirPurifierBlockEntity.AIR_CAPACITY);
    }
    static void advance(net.minecraft.server.level.ServerLevel level, int ticks) {
        ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(level.getGameTime() + ticks);
    }
    static void tick(net.minecraft.server.level.ServerLevel level, com.hbm.ntm.blockentity.AirPurifierBlockEntity... units) {
        advance(level, 1);
        for (var unit : units) {
            supplyAir(unit);
            com.hbm.ntm.blockentity.AirPurifierBlockEntity.serverTick(level, unit.getBlockPos(), unit.getBlockState(), unit);
        }
    }
    static void purify(net.minecraft.server.level.ServerLevel level, com.hbm.ntm.blockentity.AirPurifierBlockEntity unit) {
        var handles = com.hbm.ntm.room.SealedRoomManager.get(level).at(unit.getBlockPos(), com.hbm.ntm.room.CleanroomBoundary.INSTANCE);
        var units = handles.stream().map(h -> level.getBlockEntity(h.root()))
                .filter(com.hbm.ntm.blockentity.AirPurifierBlockEntity.class::isInstance)
                .map(com.hbm.ntm.blockentity.AirPurifierBlockEntity.class::cast).toArray(com.hbm.ntm.blockentity.AirPurifierBlockEntity[]::new);
        int limit = handles.stream().mapToInt(com.hbm.ntm.room.SealedRoomManager.Handle::volume).max().orElse(0) * 20 + 2;
        for (int i = 0; i < limit; i++) {
            for (var provider : units) provider.setPower(provider.getMaxPower());
            tick(level, units);
            if (unit.isRoomClean()) return;
        }
        throw new AssertionError("Verified room did not reach100% in V seconds");
    }
    static void finish(SealedRoomManager manager, List<SealedRoomManager.Handle> rooms) {
        long deadline = System.nanoTime() + 15_000_000_000L;
        while (rooms.stream().anyMatch(room -> room.status() == RoomStatus.INVALIDATED || room.status() == RoomStatus.SCANNING)) {
            manager.tick();
            if (System.nanoTime() > deadline) throw new AssertionError("Async room scan did not complete");
            LockSupport.parkNanos(50_000);
        }
    }
}
