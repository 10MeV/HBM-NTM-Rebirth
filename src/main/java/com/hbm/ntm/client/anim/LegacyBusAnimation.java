package com.hbm.ntm.client.anim;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public class LegacyBusAnimation {
    private final Map<String, LegacyBusAnimationSequence> animationBuses = new LinkedHashMap<>();
    private int totalTime;
    private boolean timeBasePrepared;

    public LegacyBusAnimation addBus(String name, LegacyBusAnimationSequence bus) {
        animationBuses.put(name, bus);
        totalTime = Math.max(totalTime, bus.getTotalTime());
        return this;
    }

    public void updateTime() {
        totalTime = 0;
        for (LegacyBusAnimationSequence sequence : animationBuses.values()) {
            totalTime = Math.max(totalTime, sequence.getTotalTime());
        }
    }

    public LegacyBusAnimationSequence getBus(String name) {
        return animationBuses.get(name);
    }

    public Set<String> getBusNames() {
        return Collections.unmodifiableSet(animationBuses.keySet());
    }

    public void setTimeMult(double mult) {
        for (LegacyBusAnimationSequence sequence : animationBuses.values()) {
            sequence.multiplyTime(mult);
        }
        updateTime();
    }

    /** Isolate playback changes from cached JSON templates and other animation rails. */
    public LegacyBusAnimation copy() {
        LegacyBusAnimation copy = new LegacyBusAnimation();
        animationBuses.forEach((name, sequence) -> copy.addBus(name, sequence.copy()));
        copy.timeBasePrepared = timeBasePrepared;
        return copy;
    }

    /** Apply the legacy gun constructor's configured speed once, including to subsequent time multipliers. */
    public void prepareTimeBase(double speed) {
        if (timeBasePrepared) return;
        animationBuses.values().forEach(sequence -> sequence.prepareTimeBase(speed));
        timeBasePrepared = true;
        updateTime();
    }

    public double[] getTimedTransformation(String name, int millis) {
        LegacyBusAnimationSequence sequence = animationBuses.get(name);
        return sequence == null ? null : sequence.getTransformation(millis);
    }

    public int getDuration() {
        return totalTime;
    }
}
