package com.hbm.ntm.gametest.doorbaseline;

import com.hbm.ntm.room.*;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** Shared bounded pool across dimensions. A full queue defers work to a later tick. */
final class SealedRoomWorkers {
    private static ThreadPoolExecutor pool;
    private static final AtomicInteger IDS = new AtomicInteger();
    private SealedRoomWorkers() { }

    static synchronized <T> FutureTask<T> submit(Callable<T> operation) {
        if (pool == null) {
            int count = Math.max(2, Math.min(4, Runtime.getRuntime().availableProcessors() - 1));
            pool = new ThreadPoolExecutor(count, count, 30, TimeUnit.SECONDS, new ArrayBlockingQueue<>(32), task -> {
                Thread thread = new Thread(task, "hbm-room-scan-" + IDS.incrementAndGet());
                thread.setDaemon(true);
                return thread;
            });
            pool.allowCoreThreadTimeOut(true);
        }
        FutureTask<T> task = new FutureTask<>(operation);
        try { pool.execute(task); return task; }
        catch (RejectedExecutionException full) { return null; }
    }

    static synchronized void cancel(FutureTask<?> task) {
        if (task == null) return;
        task.cancel(false);
        if (pool != null) pool.remove(task);
    }

    static synchronized void shutdown() {
        if (pool != null) { pool.shutdownNow(); pool = null; }
    }
}
