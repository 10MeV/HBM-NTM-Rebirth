package com.hbm.ntm.energy;

import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;

/** Server-thread reservations last only through an external callback and its HE debit. */
final class HbmEnergyPendingOutputs {
    private static final ThreadLocal<HbmEnergyPendingOutputs> CURRENT =
            ThreadLocal.withInitial(HbmEnergyPendingOutputs::new);
    private static final AtomicInteger ACTIVE_THREADS = new AtomicInteger();
    private Object[] identities = new Object[4];
    private int size;

    static HbmEnergyPendingOutputs current() { return CURRENT.get(); }

    static boolean anyPending() { return ACTIVE_THREADS.get() != 0; }

    static boolean containsPending(HbmEnergyHandler source) {
        return anyPending() && current().contains(source);
    }

    boolean contains(HbmEnergyHandler source) {
        if (size == 0) return false;
        Object identity = source.energyStorageIdentity();
        for (int i = 0; i < size; i++) if (identities[i] == identity) return true;
        return false;
    }

    int size() { return size; }

    void hold(HbmEnergyProvider source) {
        Object identity = source.energyStorageIdentity();
        if (size == identities.length) identities = Arrays.copyOf(identities, size * 2);
        if (size == 0) ACTIVE_THREADS.incrementAndGet();
        identities[size++] = identity;
    }

    void release(int depth) {
        int previous = size;
        while (size > depth) identities[--size] = null;
        if (size == 0 && previous > 0) ACTIVE_THREADS.decrementAndGet();
    }
}
