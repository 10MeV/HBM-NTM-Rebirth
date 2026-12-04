package com.hbm.ntm.api.redstoneoverradio;

import java.util.Locale;

public interface RORInteractive extends RORInfo {
    String NAME_SEPARATOR = "!";
    String PARAM_SEPARATOR = ":";

    String EX_NULL = "error.hbm_ntm_rebirth.ror.null_command";
    String EX_NAME = "error.hbm_ntm_rebirth.ror.multiple_separators";
    String EX_FORMAT = "error.hbm_ntm_rebirth.ror.invalid_parameter";

    String runRORFunction(String name, String[] params);

    static String getCommand(String input) {
        if (input == null || input.isEmpty()) {
            throw new RORFunctionException(EX_NULL);
        }
        String[] parts = input.split(NAME_SEPARATOR);
        if (parts.length <= 0 || parts.length > 2) {
            throw new RORFunctionException(EX_NAME);
        }
        if (parts[0].isEmpty()) {
            throw new RORFunctionException(EX_NULL);
        }
        return parts[0].toLowerCase(Locale.US);
    }

    static String[] getParams(String input) {
        if (input == null || input.isEmpty()) {
            throw new RORFunctionException(EX_NULL);
        }
        String[] parts = input.split(NAME_SEPARATOR);
        if (parts.length <= 0 || parts.length > 2) {
            throw new RORFunctionException(EX_NAME);
        }
        if (parts.length == 1) {
            return new String[0];
        }
        return parts[1].split(PARAM_SEPARATOR);
    }

    static int parseInt(String value, int min, int max) {
        int result;
        try {
            result = Integer.parseInt(value);
        } catch (Exception ex) {
            try {
                result = (int) Math.round(Double.parseDouble(value));
            } catch (Exception decimalEx) {
                throw new RORFunctionException(EX_FORMAT);
            }
        }
        if (result < min || result > max) {
            throw new RORFunctionException(EX_FORMAT);
        }
        return result;
    }
}
