package com.hbm.ntm.api.redstoneoverradio;

/**
 * Legacy-name bridge for Redstone-over-Radio command endpoints.
 */
@Deprecated(forRemoval = false)
public interface IRORInteractive extends IRORInfo, RORInteractive {
    static String getCommand(String input) {
        return RORInteractive.getCommand(input);
    }

    static String[] getParams(String input) {
        return RORInteractive.getParams(input);
    }

    static int parseInt(String value) {
        return RORInteractive.parseInt(value);
    }

    static boolean parseBool(String value) {
        return RORInteractive.parseBool(value);
    }

    static int parseInt(String value, int min, int max) {
        return RORInteractive.parseInt(value, min, max);
    }

    static long parseLong(String value) {
        return RORInteractive.parseLong(value);
    }

    static long parseLong(String value, long min, long max) {
        return RORInteractive.parseLong(value, min, max);
    }
}
