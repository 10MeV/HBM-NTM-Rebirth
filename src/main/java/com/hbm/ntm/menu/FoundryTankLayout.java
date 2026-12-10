package com.hbm.ntm.menu;

/** Exact interior of the user-supplied green frame, in unscaled texture pixels. */
public final class FoundryTankLayout {
    public static final int X = 71, Y = 14, WIDTH = 34, HEIGHT = 79;
    private FoundryTankLayout() { }
    public static int height(long amount, long capacity) {
        long maximum = Math.max(1L, capacity);
        return (int) (Math.min(maximum, Math.max(0L, amount)) * HEIGHT / maximum);
    }
}
