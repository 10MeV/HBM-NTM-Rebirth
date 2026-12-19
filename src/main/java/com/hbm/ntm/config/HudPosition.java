package com.hbm.ntm.config;

/**
 * A fraction of the space in which a panel's top left corner can move.
 * Each automatic axis retains the original renderer's offset and anchoring rules.
 */
public record HudPosition(double horizontal, double vertical) {
    public static final HudPosition AUTO = new HudPosition(-1, -1);

    public int x(int screen, int width, int original) {
        return resolve(horizontal, screen - width, original);
    }

    public int y(int screen, int height, int original) {
        return resolve(vertical, screen - height, original);
    }

    public HudPosition moveTo(int x, int y, int availableX, int availableY) {
        return new HudPosition(fraction(x, availableX, horizontal), fraction(y, availableY, vertical));
    }

    private static double fraction(int pixel, int available, double previous) {
        if (available <= 0) return previous;
        return Math.max(0, Math.min(pixel, available)) / (double) available;
    }

    private static int resolve(double fraction, int available, int original) {
        if (!(fraction >= 0)) return original;
        return (int) Math.round(Math.max(0, available) * Math.min(1, fraction));
    }
}
