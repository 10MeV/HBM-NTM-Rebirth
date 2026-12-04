package com.hbm.ntm.neutron;

import java.util.Map;
import net.minecraft.network.chat.Component;

/** Display adapter for the legacy terminal's plain-text history and help contract. */
public final class RBMKTerminalText {
    private static final String PREFIX = "display.hbm_ntm_rebirth.terminal.";
    private static final Map<String, String> HELP_KEYS = Map.of(
            "[Esc] - Quit", PREFIX + "help.quit",
            "chan <channel> - Set selected channel", PREFIX + "help.channel",
            "send <cmd> - Send single signal over selected channel", PREFIX + "help.send",
            "start <cmd> - Continuously send signal over selected channel", PREFIX + "help.start",
            "stop - Stop continuous sending", PREFIX + "help.stop",
            "clear - Delete command history", PREFIX + "help.clear");

    private RBMKTerminalText() {
    }

    public static Component help(String source) {
        String key = HELP_KEYS.get(source);
        return key == null ? Component.literal(source) : Component.translatable(key);
    }

    public static String historyLine(String[] history, int index) {
        if (index < 0 || index >= history.length || history[index] == null) return "";
        String source = history[index];
        // System feedback follows the echoed command. Leave user commands, RTTY
        // payloads and saved custom lines untouched, even if they resemble a caption.
        String command = index + 1 < history.length ? history[index + 1] : null;
        if (command == null) return source;
        if ((command.equals("chan") || command.startsWith("chan ")) && source.startsWith("Set channel to ")) {
            String channel = command.equals("chan") ? "" : command.substring(5);
            if (source.equals("Set channel to " + (channel.isEmpty() ? "<none>" : channel))) {
                return Component.translatable(PREFIX + "channel", channel.isEmpty()
                        ? Component.translatable(PREFIX + "none") : Component.literal(channel)).getString();
            }
        }
        if (command.startsWith("start ") && source.startsWith("Repeating signal on ")) {
            return Component.translatable(PREFIX + "repeat", source.substring("Repeating signal on ".length())).getString();
        }
        if (command.equals("stop") && source.equals("Stopping repeat signal")) {
            return Component.translatable(PREFIX + "stopped").getString();
        }
        if (command.startsWith("send ")) {
            if (source.equals("Cannot send - no channel set")) return Component.translatable(PREFIX + "no_channel").getString();
            if (source.startsWith("Sent signal on ")) {
                return Component.translatable(PREFIX + "sent", source.substring("Sent signal on ".length())).getString();
            }
        }
        if (command.equals("horse") && source.equals("Horse.")) return Component.translatable(PREFIX + "horse").getString();
        if (source.equals("Unrecognized command!") && !command.isEmpty()) {
            return Component.translatable(PREFIX + "unrecognized").getString();
        }
        return source;
    }
}
