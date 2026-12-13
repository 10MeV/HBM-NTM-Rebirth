package com.hbm.ntm.client;

import java.util.Random;

/** Legacy ItemCustomLore.ScramblingName, with bounded arrays and a cached result. */
final class LegacyScramblingName {
    private static final String[] NAMES = {
            "THE DEFAULT", "NEXT ONE", "ANOTHER ONE", "NON-STANDARD NAME", "AMBIGUOUS TITLE", "SHORT"
    };
    private final Random random = new Random();
    private String next = NAMES[0];
    private String[] previousFragments = chop(next, next.length());
    private String[] nextFragments = previousFragments;
    private String[] fragments = previousFragments.clone();
    private int[] mask = new int[fragments.length];
    private long age;
    private String result = next;

    String result() {
        return result;
    }

    void tick() {
        age++;
        if (age % 200 == 0) {
            String previous = next;
            do {
                next = NAMES[random.nextInt(NAMES.length)];
            } while (previous.equals(next));
            int length = Math.min(previous.length(), next.length());
            previousFragments = chop(previous, length);
            fragments = previousFragments.clone();
            nextFragments = chop(next, length);
            mask = new int[length];
        }
        if (age % 5 != 0) {
            return;
        }
        int remaining = 0;
        boolean changed = false;
        for (int i = 0; i < mask.length; i++) {
            int stage = mask[i];
            if (stage == 0) {
                remaining++;
            } else if (stage <= 5) {
                mask[i]++;
            } else if (!fragments[i].equals(nextFragments[i])) {
                fragments[i] = nextFragments[i];
                changed = true;
            }
        }
        if (remaining > 0) {
            int choice = random.nextInt(remaining);
            for (int i = 0; i < mask.length; i++) {
                if (mask[i] == 0 && choice-- == 0) {
                    mask[i] = 1;
                    fragments[i] = "\u00a7k" + previousFragments[i] + "\u00a7r";
                    changed = true;
                    break;
                }
            }
        }
        if (changed) {
            result = String.join("", fragments);
        }
    }

    private static String[] chop(String name, int parts) {
        String[] slices = new String[parts];
        double index = 0;
        double increment = (double) name.length() / parts;
        for (int i = 0; i < parts; i++) {
            int end = i == parts - 1 ? name.length() : (int) (index + increment);
            slices[i] = name.substring((int) index, end);
            index += increment;
        }
        return slices;
    }
}
