package com.hbm.ntm.client.anim;

import java.util.LinkedHashMap;
import java.util.Map;

/** Compiled, isolated snapshot for immutable scene timelines. Mutable gun animations keep their original sampler. */
public final class LegacyBusAnimationSampler {
    private final Map<String, Bus> buses = new LinkedHashMap<>();

    public LegacyBusAnimationSampler(LegacyBusAnimation source) {
        LegacyBusAnimation snapshot = source.copy();
        for (String name : snapshot.getBusNames()) buses.put(name, new Bus(snapshot.getBus(name)));
    }

    /**
     * Borrowed read-only result, memoized for this bus's most recent time. Callers must not modify it.
     * Missing buses return null, matching LegacyBusAnimation.getTimedTransformation.
     */
    public double[] sample(String name, int millis) {
        Bus bus = buses.get(name);
        return bus == null ? null : bus.sample(millis);
    }

    /** Evaluate a known bus into caller-owned storage without replacing the borrowed result of sample(). */
    public void sampleInto(String name, int millis, double[] target) {
        Bus bus = buses.get(name);
        if (bus == null || target.length < LegacyBusAnimationTransforms.SIZE)
            throw new IllegalArgumentException("Invalid target or unknown bus " + name);
        bus.evaluate(millis, target);
    }

    private static final class Bus {
        private final LegacyBusAnimationSequence snapshot;
        private final LegacyBusAnimationKeyframe[][] frames = new LegacyBusAnimationKeyframe[9][];
        private final int[][] ends = new int[9][];
        private final boolean searchable;
        private boolean sampled;
        private int lastTime;
        private double[] lastValue;

        Bus(LegacyBusAnimationSequence snapshot) {
            this.snapshot = snapshot;
            boolean valid = true;
            for (int dimension = 0; dimension < 9; dimension++) {
                frames[dimension] = snapshot.keyframesForSampler(dimension);
                ends[dimension] = new int[frames[dimension].length];
                long end = 0;
                for (int index = 0; index < frames[dimension].length; index++) {
                    int duration = frames[dimension][index].duration;
                    end += duration;
                    if (duration < 0 || end > Integer.MAX_VALUE || end < 0) valid = false;
                    ends[dimension][index] = (int) end;
                }
            }
            searchable = valid;
        }

        synchronized double[] sample(int millis) {
            if (sampled && lastTime == millis) return lastValue;
            double[] result = new double[LegacyBusAnimationTransforms.SIZE];
            evaluate(millis, result);
            lastTime = millis;
            lastValue = result;
            sampled = true;
            return result;
        }

        void evaluate(int millis, double[] result) {
            if (!searchable) {
                // The original int addition/first-crossing semantics remain authoritative for malformed rails.
                System.arraycopy(snapshot.getTransformation(millis), 0, result, 0, LegacyBusAnimationTransforms.SIZE);
            } else {
                for (int dimension = 0; dimension < 9; dimension++) {
                    LegacyBusAnimationKeyframe[] rail = frames[dimension];
                    if (rail.length == 0) {
                        result[dimension] = dimension < 6 ? 0 : 1;
                        continue;
                    }
                    int[] railEnds = ends[dimension];
                    int low = 0, high = rail.length;
                    // First end strictly greater than millis: equal/zero-duration boundaries advance as before.
                    while (low < high) {
                        int middle = (low + high) >>> 1;
                        if (millis < railEnds[middle]) high = middle;
                        else low = middle + 1;
                    }
                    int index = Math.min(low, rail.length - 1);
                    LegacyBusAnimationKeyframe current = rail[index];
                    LegacyBusAnimationKeyframe previous = index == 0 ? null : rail[index - 1];
                    int end = railEnds[index];
                    int start = index == 0 ? 0 : railEnds[index - 1];
                    if (millis >= end || current.duration == 0) result[dimension] = current.value;
                    else if (previous != null && previous.interpolationType == LegacyBusAnimationKeyframe.IType.CONSTANT)
                        result[dimension] = previous.value;
                    else result[dimension] = current.interpolate(start, millis, previous);
                }
                System.arraycopy(snapshot.offset, 0, result, 9, 3);
                System.arraycopy(snapshot.rotMode, 0, result, 12, 3);
            }
        }
    }
}
