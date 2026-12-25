package com.hbm.ntm.api.redstoneoverradio;

import net.minecraft.world.level.Level;

import java.util.Locale;

public final class RORRemoteBridge {
    public static String readValue(RORValueProvider provider, String name) {
        if (provider == null || name == null || name.isEmpty()) {
            return null;
        }
        return provider.provideRORValue(ROR.valueName(name.startsWith(RORInfo.PREFIX_VALUE)
                ? name.substring(RORInfo.PREFIX_VALUE.length()).toLowerCase(Locale.US)
                : name.toLowerCase(Locale.US)));
    }

    public static boolean broadcastValue(Level level, String channel, RORValueProvider provider, String name,
            boolean polling, String previousValue) {
        String value = readValue(provider, name);
        if (value == null) {
            return false;
        }
        if (polling || !value.equals(previousValue)) {
            RTTYSystem.broadcast(level, channel, value);
            return true;
        }
        return false;
    }

    public static String runCommand(RORInteractive interactive, String command) {
        if (interactive == null || command == null || command.isEmpty()) {
            return null;
        }
        return ROR.run(interactive, command);
    }

    public static boolean shouldRunControllerCommand(RTTYSystem.RTTYChannel channel, long currentGameTime,
            boolean polling, String received, String previous) {
        return channel != null && channel.timeStamp() != -1 && channel.timeStamp() >= currentGameTime - 1
                && (polling || (received != null && !received.equals(previous)));
    }

    private RORRemoteBridge() {
    }
}
