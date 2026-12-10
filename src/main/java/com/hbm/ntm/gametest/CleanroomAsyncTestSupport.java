package com.hbm.ntm.gametest;

import com.hbm.ntm.room.RoomStatus;
import com.hbm.ntm.room.SealedRoomManager;
import java.util.List;
import java.util.concurrent.locks.LockSupport;

/** Only test drivers wait; production manager.tick() never waits for worker completion. */
final class CleanroomAsyncTestSupport {
    private CleanroomAsyncTestSupport() { }
    static void finish(SealedRoomManager manager, List<SealedRoomManager.Handle> rooms) {
        long deadline = System.nanoTime() + 15_000_000_000L;
        while (rooms.stream().anyMatch(room -> room.status() == RoomStatus.INVALIDATED || room.status() == RoomStatus.SCANNING)) {
            manager.tick();
            if (System.nanoTime() > deadline) throw new AssertionError("Async room scan did not complete");
            LockSupport.parkNanos(50_000);
        }
    }
}
