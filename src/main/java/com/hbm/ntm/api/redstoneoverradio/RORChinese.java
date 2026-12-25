package com.hbm.ntm.api.redstoneoverradio;

import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Stable input spellings shared by clients and dedicated servers. Translated
 * resource packs must never change the meaning of an installed program.
 */
public final class RORChinese {
    private RORChinese() {}

    private record Vocabulary(Map<String, String> display, Map<String, String> input) {
        Vocabulary(Map<String, String> display) {
            this(display, display.keySet().stream().collect(Collectors.toUnmodifiableMap(display::get, Function.identity())));
        }
    }

    private static final Vocabulary VALUES = new Vocabulary(Map.ofEntries(
            Map.entry("active", "工作中"),
            Map.entry("anyactive", "任一模块工作中"),
            Map.entry("automode", "自动模式"),
            Map.entry("batchenabled", "允许新批次"),
            Map.entry("batchstage", "本批开工档位"),
            Map.entry("blackhole", "黑洞存续"),
            Map.entry("booster", "增压器"),
            Map.entry("burnrate", "燃烧速率"),
            Map.entry("co2", "二氧化碳"),
            Map.entry("coldbuf", "冷端存量"),
            Map.entry("coldfluid", "冷流体"),
            Map.entry("columnheat", "柱温"),
            Map.entry("compressing", "压缩中"),
            Map.entry("connected", "已连接"),
            Map.entry("consumption", "消耗量"),
            Map.entry("coolant_cold", "冷却液存量"),
            Map.entry("coolant_hot", "热冷却液存量"),
            Map.entry("coreheat", "堆芯温度"),
            Map.entry("delta", "电量变化"),
            Map.entry("deltasecond", "每秒变化量"),
            Map.entry("deltatick", "每刻变化量"),
            Map.entry("depletion", "燃耗"),
            Map.entry("deppercent", "燃耗百分比"),
            Map.entry("durability", "耐久度"),
            Map.entry("durabilitypercent", "耐久百分比"),
            Map.entry("durationms", "本批总时长（毫秒）"),
            Map.entry("efficiency", "效率"),
            Map.entry("enabled", "整机启用"),
            Map.entry("extraction", "提棒比例"),
            Map.entry("fastflux", "快中子通量"),
            Map.entry("feed", "给水量"),
            Map.entry("fill", "存量"),
            Map.entry("fillpercent", "存量百分比"),
            Map.entry("flux", "中子通量"),
            Map.entry("flywheel", "飞轮"),
            Map.entry("freq", "频率"),
            Map.entry("fuel", "燃料量"),
            Map.entry("gas", "气体量"),
            Map.entry("gasmax", "气体容量"),
            Map.entry("greenhigh", "绿口有信号"),
            Map.entry("heat", "热量"),
            Map.entry("hepersecond", "每秒耗电量"),
            Map.entry("hotbuf", "热端存量"),
            Map.entry("hotfluid", "热流体"),
            Map.entry("hullheat", "外壳温度"),
            Map.entry("in", "入口存量"),
            Map.entry("input", "输入量"),
            Map.entry("lifetime", "寿命"),
            Map.entry("lowerinput", "下槽原料数"),
            Map.entry("lubricant", "润滑剂"),
            Map.entry("meta", "元数据"),
            Map.entry("mud", "泥浆"),
            Map.entry("out", "出口存量"),
            Map.entry("output", "输出量"),
            Map.entry("particles", "粒子胶囊数"),
            Map.entry("plasma", "等离子体"),
            Map.entry("power", "储能"),
            Map.entry("pressure", "压力"),
            Map.entry("progress", "进度"),
            Map.entry("progressms", "本批进度（毫秒）"),
            Map.entry("rad", "辐射"),
            Map.entry("rawextract", "允许抽取原料"),
            Map.entry("redsignal", "红口信号强度"),
            Map.entry("remainingms", "剩余寿命（毫秒）"),
            Map.entry("restartsignal", "无线重启信号"),
            Map.entry("recipe", "配方"),
            Map.entry("rodheat", "燃料棒温度"),
            Map.entry("rods", "控制棒位置"),
            Map.entry("rx", "接收数据"),
            Map.entry("slowflux", "慢中子通量"),
            Map.entry("stage", "当前耗电档位"),
            Map.entry("state", "状态"),
            Map.entry("steam", "蒸汽量"),
            Map.entry("temp", "温度"),
            Map.entry("throttle", "油门"),
            Map.entry("turbinepercent", "油门百分比"),
            Map.entry("turbinespeed", "涡轮转速"),
            Map.entry("type", "类型"),
            Map.entry("upperinput", "上槽原料数"),
            Map.entry("value", "计数值"),
            Map.entry("water", "水量"),
            Map.entry("xenon", "氙含量")));

    private static final Vocabulary COMMANDS = new Vocabulary(Map.ofEntries(
            Map.entry("addwhitelist", "添加白名单"),
            Map.entry("checkavailability", "查询库存"),
            Map.entry("clear", "清屏"),
            Map.entry("disable", "关机"),
            Map.entry("enable", "开机"),
            Map.entry("enqueue", "加入目标队列"),
            Map.entry("extendrods", "调整控制棒"),
            Map.entry("jettison", "弹出燃料"),
            Map.entry("removewhitelist", "移除白名单"),
            Map.entry("request", "请求物品"),
            Map.entry("requestslot", "请求槽位"),
            Map.entry("reset", "重置"),
            Map.entry("resume", "继续"),
            Map.entry("setactive", "设置启用"),
            Map.entry("setauto", "设置自动模式"),
            Map.entry("setbatch", "允许新批次"),
            Map.entry("setburnrate", "设置燃烧速率"),
            Map.entry("setcontinuous", "连续请求"),
            Map.entry("setfilter", "设置过滤器"),
            Map.entry("setfreq", "设置频率"),
            Map.entry("setmode", "设置模式"),
            Map.entry("setpower", "设置功率"),
            Map.entry("setpriority", "设置优先级"),
            Map.entry("setlimit", "设置限额"),
            Map.entry("setrecipe", "设置配方"),
            Map.entry("setredmode", "设置红石模式"),
            Map.entry("setrestart", "设置重启信号"),
            Map.entry("setrods", "设置控制棒"),
            Map.entry("setstate", "开关"),
            Map.entry("setthrottle", "设置油门"),
            Map.entry("submit", "提交"),
            Map.entry("suspend", "暂停"),
            Map.entry("switch", "切换电源"),
            Map.entry("targetanimals", "锁定动物"),
            Map.entry("targetmachines", "锁定机器"),
            Map.entry("targetmobs", "锁定怪物"),
            Map.entry("targetplayers", "锁定玩家"),
            Map.entry("toggle", "切换开关"),
            Map.entry("toggleoutput", "切换输出"),
            Map.entry("tx", "发送数据"),
            Map.entry("ventco2", "排放二氧化碳"),
            Map.entry("write", "写入")));

    private static final Vocabulary SCRIPT = new Vocabulary(Map.ofEntries(
            Map.entry("splitter", "分隔符"),
            Map.entry("split", "取片段"),
            Map.entry("splitcount", "片段数"),
            Map.entry("push", "压栈"),
            Map.entry("pop", "出栈"),
            Map.entry("peek", "查看栈顶"),
            Map.entry("length", "长度"),
            Map.entry("first", "取开头"),
            Map.entry("last", "取末尾"),
            Map.entry("poll", "轮询"),
            Map.entry("worldtime", "世界时间"),
            Map.entry("dest", "标签"),
            Map.entry("nop", "空操作"),
            Map.entry("clockspeed", "时钟"),
            Map.entry("jmp", "跳转"),
            Map.entry("jmpif", "为真跳转"),
            Map.entry("jmpnot", "为假跳转"),
            Map.entry("endtick", "等待"),
            Map.entry("shutdown", "关机"),
            Map.entry("load", "取出"),
            Map.entry("save", "存入"),
            Map.entry("buffer", "赋值"),
            Map.entry("eval", "计算"),
            Map.entry("evalr", "计算取整"),
            Map.entry("rounddown", "向下取整"),
            Map.entry("floor", "下取整"),
            Map.entry("roundup", "向上取整"),
            Map.entry("ceil", "上取整"),
            Map.entry("round", "四舍五入"),
            Map.entry("nearest", "就近取整"),
            Map.entry("concat", "拼接"),
            Map.entry("eq", "文本相等"),
            Map.entry("gtb", "小于"),
            Map.entry("ltb", "大于"),
            Map.entry("geb", "小于等于"),
            Map.entry("leb", "大于等于"),
            Map.entry("send", "发送"),
            Map.entry("listen", "监听")));

    private static final Map<String, String> PARAMETERS = Map.ofEntries(
            Map.entry("state", "0关/1开"), Map.entry("active", "0关/1开"),
            Map.entry("active (0 or 1)", "0关/1开"), Map.entry("enabled (0 or 1)", "0关/1开"),
            Map.entry("auto", "0关/1开"), Map.entry("on/off", "开/关"),
            Map.entry("slot", "槽位"), Map.entry("itemid", "物品编号"),
            Map.entry("itemmeta", "元数据"), Map.entry("amount", "数量"),
            Map.entry("returnchannel", "返回频道"), Map.entry("name", "名称"),
            Map.entry("percent", "百分比"), Map.entry("rate", "速率(1-10)"),
            Map.entry("freq", "频率"), Map.entry("payload", "数据"), Map.entry("text", "文本"),
            Map.entry("command", "命令"), Map.entry("mode (0-3)", "模式(0-3)"),
            Map.entry("mode", "模式"), Map.entry("fallback (0-3)", "备用模式(0-3)"),
            Map.entry("priority (0-2)", "优先级(0-2)"), Map.entry("throttle", "油门(0-30)"));

    private static String numbered(String name, Map<String, String> names) {
        if (name.isEmpty()) return name;
        char digit = name.charAt(name.length() - 1);
        if (digit >= '1' && digit <= '4') {
            String base = name.substring(0, name.length() - 1);
            String other = names.get(base);
            if (other != null && (moduleField(other) || moduleField(base))) return other + digit;
        }
        return names.getOrDefault(name, name);
    }

    private static boolean moduleField(String base) {
        return base.equals("recipe") || base.equals("active") || base.equals("progress");
    }

    public static String value(String name) {
        return switch (name) {
            case "电量", "液位", "库存" -> "fill";
            case "电量百分比", "液位百分比", "库存百分比" -> "fillpercent";
            default -> numbered(name, VALUES.input);
        };
    }

    public static String valueLabel(String name) {
        String label = numbered(name.toLowerCase(Locale.ROOT), VALUES.display);
        return label.equals(name.toLowerCase(Locale.ROOT)) ? name : label;
    }

    /** Keep text, channel names, recipe ids and other arbitrary payloads intact. */
    public static String command(String line) {
        if (line == null || line.isEmpty() || line.charAt(0) < 128) return line;
        int end = 0;
        while (end < line.length() && line.charAt(end) != '!' && line.charAt(end) != '！') end++;
        String token = line.substring(0, end);
        String verb = COMMANDS.input.get(token);
        if (verb == null && token.startsWith("设置行") && token.substring(3).matches("[0-9]+")) {
            verb = "set" + token.substring(3);
        }
        if (verb == null) return line;
        if (end == line.length()) return verb;
        String args = line.substring(end + 1);
        args = switch (verb) {
            case "setmode", "setredmode", "setfilter", "checkavailability", "enqueue" -> args.replace('：', ':');
            case "switch", "setcontinuous" -> switch (args) {
                case "开" -> "on";
                case "关" -> "off";
                default -> args;
            };
            case "setstate", "setauto", "setactive", "setbatch", "setrestart", "targetanimals", "targetmachines", "targetmobs",
                    "targetplayers" -> switch (args) {
                case "开" -> "1";
                case "关" -> "0";
                default -> args;
            };
            default -> args;
        };
        return verb + "!" + args;
    }

    public static String commandLabel(String signature) {
        int split = signature.indexOf('!');
        String verb = split < 0 ? signature : signature.substring(0, split);
        String label = verb.equals("set<line#>") ? "设置行<行号>" : COMMANDS.display.get(verb);
        if (label == null) return signature;
        if (split < 0) return label;
        String[] params = signature.substring(split + 1).split(":", -1);
        for (int i = 0; i < params.length; i++) {
            params[i] = PARAMETERS.getOrDefault(params[i], params[i]);
        }
        return label + "!" + String.join(":", params);
    }

    public static String instruction(String line) {
        if (line.isEmpty() || line.charAt(0) < 128) return line;
        return translate(line, SCRIPT.input);
    }

    public static String instructionLabel(String line) {
        return translate(line, SCRIPT.display);
    }

    private static String translate(String line, Map<String, String> names) {
        int space = line.indexOf(' ');
        String token = space < 0 ? line : line.substring(0, space);
        String replacement = names.get(token);
        return replacement == null ? line : space < 0 ? replacement : replacement + line.substring(space);
    }
}

