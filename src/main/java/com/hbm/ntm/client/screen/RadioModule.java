package com.hbm.ntm.client.screen;

import com.hbm.ntm.api.redstoneoverradio.AutocalGraph.Kind;
import com.hbm.ntm.api.redstoneoverradio.RORChinese;
import com.hbm.ntm.blockentity.RadioChannelDirectory.Port;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;

import static com.hbm.ntm.client.screen.RadioPortScreen.tr;

/** One draggable graph template, derived from a configured channel or a built-in operator. */
record RadioModule(int group, Kind kind, String channel, String label, String machine, String signature, String payload,
                   boolean cached, List<String> parameters) {
    static List<RadioModule> from(List<Port> ports) {
        List<RadioModule> result = new ArrayList<>();
        for (Port port : ports) {
            String machine = Component.translatable(port.machine()).getString();
            String key = port.field();
            if (!port.output()) {
                String value = RadioPortScreen.label(port.machine(), key, false);
                result.add(new RadioModule(0, Kind.READ, port.channel(), value.isEmpty() ? machine : value,
                        machine, key, "", !port.polling(), List.of()));
                continue;
            }
            int split = key.indexOf('!');
            String action = split < 0 ? key : key.substring(0, split);
            String title = action.isEmpty() ? tr("signal") : RadioPortScreen.label(port.machine(), action, true);
            String signature = split < 0 ? "" : key.substring(split + 1);
            boolean toggle = signature.equals("on/off");
            if (toggle || signature.equals("state") || signature.equals("auto") || signature.equals("active")
                    || signature.endsWith("(0 or 1)")) {
                for (boolean enabled : new boolean[]{true, false}) {
                    String flag = toggle ? (enabled ? "on" : "off") : (enabled ? "1" : "0");
                    result.add(new RadioModule(1, Kind.OUTPUT, port.channel(), title + " " + tr(enabled ? "on" : "off"),
                            machine, key, action + "!" + flag, false, List.of()));
                }
            } else {
                var params = new ArrayList<String>();
                if (action.equals("set<line#>")) {
                    action = "set";
                    params.add("line");
                    title = tr("line");
                }
                if (action.isEmpty()) params.add("signal");
                else if (!signature.isEmpty()) params.addAll(List.of(signature.split(":")));
                if (params.size() > 1) title += " (" + params.size() + ")";
                result.add(new RadioModule(1, Kind.OUTPUT, port.channel(), title, machine, key, action, false, List.copyOf(params)));
            }
        }
        for (Kind kind : Kind.values()) {
            int group = switch (kind) {
                case TEST, WAIT, MATH -> 2;
                default -> 3;
            };
            result.add(new RadioModule(group, kind, "", Component.translatable("autocal.flow." + kind.id()).getString(),
                    tr("basic"), "", "", false, List.of()));
        }
        return result;
    }

    boolean matches(int tab, String query) {
        return tab == group && (channel + " " + label + " " + machine + " " + signature + " " + payload)
                .toLowerCase(Locale.ROOT).contains(query.strip().toLowerCase(Locale.ROOT));
    }

    static String describe(String message) {
        String canonical = RORChinese.command(message);
        int separator = canonical.indexOf('!');
        String action = separator < 0 ? canonical : canonical.substring(0, separator);
        String label = RORChinese.commandLabel(action);
        if (action.matches("set[0-9]+")) {
            label = tr("line") + action.substring(3);
        } else if (label.equals(action)) {
            return message;
        } else if (!RadioPortScreen.chinese()) {
            label = action;
        }
        if (separator < 0) return label;
        String value = canonical.substring(separator + 1);
        if (action.equals("setstate") || action.equals("setactive") || action.equals("setauto")
                || action.equals("setbatch") || action.equals("setrestart")
                || action.startsWith("target") || action.equals("setcontinuous") || action.equals("switch")) {
            if (value.equals("1") || value.equals("on")) value = tr("on");
            else if (value.equals("0") || value.equals("off")) value = tr("off");
        } else if (action.equals("setmode") || action.equals("setredmode") || action.equals("setpriority")) {
            String[] parts = value.split(":");
            for (int i = 0; i < parts.length; i++) parts[i] = option(action, parts[i]);
            value = String.join("/", parts);
        }
        return label + " " + value;
    }

    static String option(String action, String number) {
        if (action.equals("setpriority") && number.matches("[0-2]")) return tr("priority" + number);
        if ((action.equals("setmode") || action.equals("setredmode")) && number.matches("[0-3]")) return tr("mode" + number);
        return number;
    }

    String encode(List<String> args) {
        if (args.isEmpty()) return payload;
        if (payload.isEmpty()) return args.get(0);
        if (payload.equals("set")) return payload + args.get(0) + "!" + args.get(1);
        return payload + "!" + String.join(":", args);
    }

    String parameterLabel(int index) {
        String key = parameters.get(index);
        if (key.equals("line") || key.equals("signal")) return tr(key);
        if (!RadioPortScreen.chinese()) return key;
        String example = RadioPortScreen.label("", payload.equals("set") ? "write!" + key : payload + "!" + key, true);
        return example.substring(example.indexOf('!') + 1);
    }

    int[] range(int index) {
        String key = parameters.get(index);
        if (key.startsWith("mode") || key.startsWith("fallback")) return new int[]{0, 3};
        if (key.startsWith("priority")) return new int[]{0, 2};
        return switch (key) {
            case "line" -> new int[]{1, 17};
            case "percent" -> new int[]{payload.equals("extendrods") ? -100 : 0, 100};
            case "rate" -> new int[]{1, 10};
            case "throttle" -> new int[]{0, 30};
            case "freq" -> new int[]{0, 100000};
            case "slot" -> new int[]{1, 9};
            case "itemid", "itemmeta" -> new int[]{0, 32767};
            case "amount" -> new int[]{1, 64};
            case "x", "y", "z" -> new int[]{-30000000, 30000000};
            default -> null;
        };
    }
}
