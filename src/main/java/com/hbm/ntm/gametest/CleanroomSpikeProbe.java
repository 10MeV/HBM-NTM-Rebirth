package com.hbm.ntm.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.lang.management.ManagementFactory;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Opt-in measurement owned by the existing natural door stress test. */
final class CleanroomSpikeProbe implements AutoCloseable {
    private final com.sun.management.ThreadMXBean threads = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    private final JsonArray spikes = new JsonArray();
    private TickWindow window;
    private long cpu, bytes, levelStart, levelEnd, started;
    private long sequence;
    int stage;

    @jdk.jfr.Name("hbm.CleanroomServerTick")
    @jdk.jfr.Label("Cleanroom natural server tick")
    @jdk.jfr.StackTrace(false)
    static final class TickWindow extends jdk.jfr.Event {
        long sequence;
        int stage;
        long wallNanos;
        long cpuNanos;
        long allocatedBytes;
        long levelEndNanos;
    }
    CleanroomSpikeProbe() {
        threads.setThreadCpuTimeEnabled(true);
        threads.setThreadAllocatedMemoryEnabled(true);
        MinecraftForge.EVENT_BUS.register(this);
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void start(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        window = new TickWindow(); window.sequence = ++sequence; window.stage = stage;
        cpu = threads.getCurrentThreadCpuTime(); bytes = threads.getCurrentThreadAllocatedBytes();
        levelEnd = 0; started = System.nanoTime(); window.begin();
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void levelStart(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END && !event.level.isClientSide) levelStart = System.nanoTime();
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void levelEnd(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END && !event.level.isClientSide) levelEnd += System.nanoTime() - levelStart;
    }
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void end(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || window == null) return;
        window.end();
        window.wallNanos = System.nanoTime() - started;
        window.cpuNanos = threads.getCurrentThreadCpuTime() - cpu;
        window.allocatedBytes = threads.getCurrentThreadAllocatedBytes() - bytes;
        window.levelEndNanos = levelEnd;
        window.commit();
        if (window.wallNanos >= 20_000_000L) {
            JsonObject row = new JsonObject();
            row.addProperty("sequence", sequence); row.addProperty("stage", window.stage);
            row.addProperty("wall_ns", window.wallNanos); row.addProperty("cpu_ns", window.cpuNanos);
            row.addProperty("allocated_bytes", window.allocatedBytes); row.addProperty("level_end_events_ns", levelEnd);
            spikes.add(row);
        }
        window = null;
    }
    JsonArray spikes() { return spikes; }
    @Override public void close() { MinecraftForge.EVENT_BUS.unregister(this); }
}
