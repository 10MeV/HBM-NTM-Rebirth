package com.hbm.ntm.config;

import java.util.Random;

/** Geometry checks independent of Minecraft, Forge and a running window. */
public final class HudPositionTest {
    public static void main(String[] args) {
        check(HudPosition.AUTO.x(426, 120, -12) == -12, "legacy offset");
        check(HudPosition.AUTO.y(240, 80, 140) == 140, "legacy hotbar avoidance");
        HudPosition right = HudPosition.AUTO.moveTo(900, 900, 312, 157);
        check(right.x(640, 120, 0) == 520 && right.y(360, 94, 0) == 266, "right and bottom");
        check(right.x(640, 175, 0) == 465, "change language or ammo");
        check(right.y(70, 94, 0) == 0, "oversize");
        HudPosition center = HudPosition.AUTO.moveTo(120, 80, 240, 160);
        check(center.x(580, 80, 5) == 250 && center.y(490, 90, 5) == 200, "keep centered");
        check(center.moveTo(5, 5, -20, 0).equals(center), "retain position on a tiny screen");
        HudPosition mixed = HudPosition.AUTO.moveTo(-40, 100, 40, 0);
        check(mixed.x(80, 20, 17) == 0 && mixed.y(100, 50, 33) == 33, "one automatic axis");
        Random random = new Random(1219);
        for (int i = 0; i < 100_000; i++) {
            int sw = 320 + random.nextInt(7361);
            int sh = 240 + random.nextInt(4081);
            int w = 1 + random.nextInt(sw - 1);
            int h = 1 + random.nextInt(sh - 1);
            int x = random.nextInt(sw + 200) - 100;
            int y = random.nextInt(sh + 200) - 100;
            HudPosition pos = HudPosition.AUTO.moveTo(x, y, sw - w, sh - h);
            check(pos.x(sw, w, 0) == Math.max(0, Math.min(sw - w, x)), "X round trip");
            check(pos.y(sh, h, 0) == Math.max(0, Math.min(sh - h, y)), "Y round trip");
            int nextX = pos.x(320, w, 0);
            int nextY = pos.y(240, h, 0);
            check(nextX >= 0 && nextX <= Math.max(0, 320 - w), "resize X");
            check(nextY >= 0 && nextY <= Math.max(0, 240 - h), "resize Y");
        }
        System.out.println("PASS: legacy offsets, anchoring, changing dimensions, clipping and 100000 random moves");
    }

    private static void check(boolean condition, String name) {
        if (!condition) throw new AssertionError(name);
    }
}
