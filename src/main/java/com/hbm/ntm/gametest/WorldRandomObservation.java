package com.hbm.ntm.gametest;

import com.hbm.ntm.HbmNtm;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;

/** Test-only transparent random delegate: records call provenance, never gameplay random state. */
final class WorldRandomObservation implements RandomSource, AutoCloseable {
    private final RandomSource delegate;
    private final Level level;
    private final Field installedField;
    private String window;
    private final List<Call> calls = new ArrayList<>();
    private int totalCalls;

    private WorldRandomObservation(RandomSource delegate, Level level, Field installedField) {
        this.delegate = delegate;
        this.level = level;
        this.installedField = installedField;
    }

    static WorldRandomObservation detached(RandomSource delegate) {
        return new WorldRandomObservation(delegate, null, null);
    }

    static WorldRandomObservation install(Level level) throws ReflectiveOperationException {
        Field field = null;
        for (Field candidate : Level.class.getDeclaredFields()) {
            if (candidate.getType() == RandomSource.class && Modifier.isPublic(candidate.getModifiers())
                    && !Modifier.isStatic(candidate.getModifiers()) && candidate.get(level) == level.random) {
                if (field != null) throw new AssertionError("Multiple public world random identities");
                field = candidate;
            }
        }
        if (field == null) throw new AssertionError("Native public world RandomSource field not found");
        field.setAccessible(true);
        var observation = new WorldRandomObservation(level.random, level, field);
        field.set(level, observation);
        if (level.random != observation || level.getRandom() != observation) {
            field.set(level, observation.delegate);
            throw new AssertionError("Native random field and getter did not adopt test observer");
        }
        return observation;
    }

    synchronized void arm(String label) {
        window = label;
        calls.clear();
        totalCalls = 0;
    }

    synchronized void disarm() { window = null; }
    synchronized List<Call> calls() { return List.copyOf(calls); }
    synchronized int totalCalls() { return totalCalls; }
    synchronized void report(String reason) {
        HbmNtm.LOGGER.error("WORLD_RANDOM_OBSERVATION reason={} window={} total={} calls={}", reason, window, totalCalls, calls);
    }

    private synchronized void record(String method) {
        if (window == null) return;
        totalCalls++;
        if (calls.size() >= 32) return;
        var trace = StackWalker.getInstance().walk(stream -> stream
                .filter(frame -> !frame.getClassName().equals(WorldRandomObservation.class.getName()))
                .limit(14).map(StackWalker.StackFrame::toString).toList());
        calls.add(new Call(method, Thread.currentThread().getName(), trace));
    }

    @Override public RandomSource fork() { record("fork"); return delegate.fork(); }
    @Override public PositionalRandomFactory forkPositional() { record("forkPositional"); return delegate.forkPositional(); }
    @Override public void setSeed(long seed) { record("setSeed"); delegate.setSeed(seed); }
    @Override public int nextInt() { record("nextInt"); return delegate.nextInt(); }
    @Override public int nextInt(int bound) { record("nextInt(" + bound + ")"); return delegate.nextInt(bound); }
    @Override public long nextLong() { record("nextLong"); return delegate.nextLong(); }
    @Override public boolean nextBoolean() { record("nextBoolean"); return delegate.nextBoolean(); }
    @Override public float nextFloat() { record("nextFloat"); return delegate.nextFloat(); }
    @Override public double nextDouble() { record("nextDouble"); return delegate.nextDouble(); }
    @Override public double nextGaussian() { record("nextGaussian"); return delegate.nextGaussian(); }

    @Override public void close() throws ReflectiveOperationException {
        disarm();
        if (installedField != null) {
            boolean same = level.random == this;
            installedField.set(level, delegate);
            if (!same || level.random != delegate || level.getRandom() != delegate) {
                throw new AssertionError("World random ownership changed during observation");
            }
        }
    }

    record Call(String method, String thread, List<String> stack) { }
}
