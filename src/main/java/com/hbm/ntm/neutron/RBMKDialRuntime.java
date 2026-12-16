package com.hbm.ntm.neutron;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameRules;

import java.util.EnumMap;
import java.util.Map;
import java.util.WeakHashMap;

public final class RBMKDialRuntime {
    private static final int DOUBLE_SCALE = 1_000_000;
    private static final String CLIENT_HEIGHT = "rbmkHeight";
    private static final String CLIENT_SURGE = "rbmkSurge";
    private static final RBMKDialSettings DEFAULTS = RBMKDialSettings.legacyDefaults();
    private static volatile int clientColumnHeightAbove = DEFAULTS.columnHeightAbove();
    private static volatile double clientSurge = DEFAULTS.surgeModifier();
    private static final RBMKDialPlanner.DialKey[] DIAL_KEYS = RBMKDialPlanner.DialKey.values();
    private static final EnumMap<RBMKDialPlanner.DialKey, GameRules.Key<?>> RULES =
            new EnumMap<>(RBMKDialPlanner.DialKey.class);
    private static boolean bootstrapped;
    private static final Map<GameRules, DialSnapshot> SNAPSHOTS = new WeakHashMap<>();

    private RBMKDialRuntime() {
    }

    public static synchronized void bootstrap() {
        if (bootstrapped) {
            return;
        }
        for (RBMKDialPlanner.DialKey key : RBMKDialPlanner.DialKey.values()) {
            RULES.put(key, registerRule(key));
        }
        NeutronHandler.setRBMKNeutronSettingsProvider(level -> snapshot(level).neutron);
        NeutronHandler.setRBMKRuntimeSettingsProvider(level -> snapshot(level).runtime);
        bootstrapped = true;
    }

    public static RBMKDialSettings settings(ServerLevel level) {
        return snapshot(level).settings;
    }

    // Layout checks run for every column and proxy. Read only this typed rule,
    // even when no neutron stream has run in this world yet.
    static int columnHeightAbove(ServerLevel level) {
        var key = RBMKDialPlanner.DialKey.COLUMN_HEIGHT;
        return RBMKDialPlanner.columnHeightAbove(rawRule(level.getGameRules(), key, RULES.get(key)));
    }

    public static double surgeModifier(ServerLevel level) {
        var key = RBMKDialPlanner.DialKey.SURGE_MOD;
        return Math.max(0, rawRule(level.getGameRules(), key, RULES.get(key))) / (double) DOUBLE_SCALE;
    }

    public static int clientColumnHeightAbove() {
        return clientColumnHeightAbove;
    }

    public static double clientSurgeModifier() {
        return clientSurge;
    }

    public static void appendClientDials(CompoundTag tag, ServerLevel level) {
        int height = columnHeightAbove(level);
        double surge = surgeModifier(level);
        if (height != DEFAULTS.columnHeightAbove()) {
            tag.putByte(CLIENT_HEIGHT, (byte) (height + 1));
        } else {
            tag.remove(CLIENT_HEIGHT);
        }
        if (surge != DEFAULTS.surgeModifier()) {
            tag.putDouble(CLIENT_SURGE, surge);
        } else {
            tag.remove(CLIENT_SURGE);
        }
    }

    public static void readClientDials(CompoundTag tag) {
        clientColumnHeightAbove = tag != null && tag.contains(CLIENT_HEIGHT)
                ? RBMKDialPlanner.columnHeightAbove(tag.getInt(CLIENT_HEIGHT)) : DEFAULTS.columnHeightAbove();
        clientSurge = tag != null && tag.contains(CLIENT_SURGE)
                ? Math.max(0.0D, tag.getDouble(CLIENT_SURGE)) : DEFAULTS.surgeModifier();
    }

    private static synchronized DialSnapshot snapshot(ServerLevel level) {
        ensureBootstrapped();
        if (level == null) {
            return new DialSnapshot(RBMKDialPlanner.refresh(readRules(null)), new int[RULES.size()]);
        }
        GameRules rules = level.getGameRules();
        DialSnapshot cached = SNAPSHOTS.get(rules);
        boolean changed = cached == null;
        int index = 0;
        for (var key : DIAL_KEYS) {
            int value = rawRule(rules, key, RULES.get(key));
            if (cached != null && cached.raw[index] != value) {
                changed = true;
            }
            index++;
        }
        if (!changed) {
            return cached;
        }
        int[] raw = new int[RULES.size()];
        index = 0;
        for (var key : DIAL_KEYS) {
            raw[index++] = rawRule(rules, key, RULES.get(key));
        }
        DialSnapshot updated = new DialSnapshot(RBMKDialPlanner.refresh(readRules(level)), raw);
        SNAPSHOTS.put(rules, updated);
        return updated;
    }

    @SuppressWarnings("unchecked")
    private static int rawRule(GameRules rules, RBMKDialPlanner.DialKey key, GameRules.Key<?> rule) {
        return isBoolean(key)
                ? (rules.getBoolean((GameRules.Key<GameRules.BooleanValue>) rule) ? 1 : 0)
                : rules.getInt((GameRules.Key<GameRules.IntegerValue>) rule);
    }

    private static final class DialSnapshot {
        private final RBMKDialSettings settings;
        private final RBMKRuntimeSettings runtime;
        private final RBMKNeutronSettings neutron;
        private final int[] raw;

        private DialSnapshot(RBMKDialSettings settings, int[] raw) {
            this.settings = settings;
            this.runtime = settings.toRuntimeSettings();
            this.neutron = settings.toNeutronSettings();
            this.raw = raw;
        }
    }

    public static EnumMap<RBMKDialPlanner.DialKey, String> readRules(ServerLevel level) {
        ensureBootstrapped();
        EnumMap<RBMKDialPlanner.DialKey, String> values = new EnumMap<>(RBMKDialPlanner.DialKey.class);
        if (level == null) {
            values.putAll(RBMKDialPlanner.legacyDefaultRules());
            return values;
        }
        for (RBMKDialPlanner.DialKey key : RBMKDialPlanner.DialKey.values()) {
            values.put(key, readRule(level, key));
        }
        return values;
    }

    public static void createDials(ServerLevel level) {
        createDials(level, false);
    }

    public static void createDials(ServerLevel level, boolean forceRecreate) {
        if (level == null) {
            return;
        }
        ensureBootstrapped();
        Map<RBMKDialPlanner.DialKey, String> current = readRules(level);
        RBMKDialPlanner.DialCreatePlan plan = RBMKDialPlanner.planCreate(current, forceRecreate);
        if (!plan.writeDefaults()) {
            return;
        }
        MinecraftServer server = level.getServer();
        for (Map.Entry<RBMKDialPlanner.DialKey, String> entry : plan.defaultsToWrite().entrySet()) {
            writeRule(level, entry.getKey(), entry.getValue(), server);
        }
    }

    public static Object getGameRule(ServerLevel level, RBMKDialPlanner.DialKey key) {
        if (level == null || key == null) {
            return "";
        }
        return RBMKDialPlanner.refreshValue(key, readRule(level, key));
    }

    private static void ensureBootstrapped() {
        if (!bootstrapped) {
            bootstrap();
        }
    }

    private static GameRules.Key<?> registerRule(RBMKDialPlanner.DialKey key) {
        if (isBoolean(key)) {
            return GameRules.register(key.legacyName(), GameRules.Category.MISC,
                    GameRules.BooleanValue.create(Boolean.parseBoolean(key.defaultValue())));
        }
        int defaultValue = isScaledDouble(key)
                ? scaledDouble(key.defaultValue(), key.doubleDefault())
                : parseInt(key.defaultValue(), key.intDefault());
        return GameRules.register(key.legacyName(), GameRules.Category.MISC,
                GameRules.IntegerValue.create(defaultValue));
    }

    private static String readRule(ServerLevel level, RBMKDialPlanner.DialKey key) {
        GameRules.Key<?> rule = RULES.get(key);
        if (rule == null) {
            return key.defaultValue();
        }
        if (isBoolean(key)) {
            @SuppressWarnings("unchecked")
            GameRules.Key<GameRules.BooleanValue> booleanRule = (GameRules.Key<GameRules.BooleanValue>) rule;
            return Boolean.toString(level.getGameRules().getBoolean(booleanRule));
        }
        @SuppressWarnings("unchecked")
        GameRules.Key<GameRules.IntegerValue> integerRule = (GameRules.Key<GameRules.IntegerValue>) rule;
        int value = level.getGameRules().getInt(integerRule);
        if (isScaledDouble(key)) {
            return Double.toString(value / (double) DOUBLE_SCALE);
        }
        return Integer.toString(value);
    }

    private static void writeRule(ServerLevel level, RBMKDialPlanner.DialKey key, String value,
            MinecraftServer server) {
        GameRules.Key<?> rule = RULES.get(key);
        if (rule == null) {
            return;
        }
        if (isBoolean(key)) {
            @SuppressWarnings("unchecked")
            GameRules.Key<GameRules.BooleanValue> booleanRule = (GameRules.Key<GameRules.BooleanValue>) rule;
            level.getGameRules().getRule(booleanRule).set(Boolean.parseBoolean(value), server);
            return;
        }
        @SuppressWarnings("unchecked")
        GameRules.Key<GameRules.IntegerValue> integerRule = (GameRules.Key<GameRules.IntegerValue>) rule;
        int intValue = isScaledDouble(key)
                ? scaledDouble(value, key.doubleDefault())
                : parseInt(value, key.intDefault());
        level.getGameRules().getRule(integerRule).set(intValue, server);
    }

    private static boolean isBoolean(RBMKDialPlanner.DialKey key) {
        return switch (key) {
            case SAVE_DIALS, PERMANENT_SCRAP, REASIM_BOILERS, DISABLE_MELTDOWNS,
                    ENABLE_MELTDOWN_OVERPRESSURE, DISABLE_DEPLETION, DISABLE_XENON -> true;
            default -> false;
        };
    }

    private static boolean isScaledDouble(RBMKDialPlanner.DialKey key) {
        return switch (key) {
            case PASSIVE_COOLING, PASSIVE_COOLING_INNER, COLUMN_HEAT_FLOW, FUEL_DIFFUSION_MOD, HEAT_PROVISION,
                    BOILER_HEAT_CONSUMPTION, CONTROL_SPEED_MOD, REACTIVITY_MOD, OUTGASSER_MOD, SURGE_MOD,
                    REASIM_BOILER_SPEED, MODERATOR_EFFICIENCY, ABSORBER_EFFICIENCY, REFLECTOR_EFFICIENCY,
                    ABSORBER_HEAT_CONVERSION -> true;
            default -> false;
        };
    }

    private static int scaledDouble(String value, double fallback) {
        double parsed;
        try {
            parsed = Double.parseDouble(value);
        } catch (RuntimeException ignored) {
            parsed = fallback;
        }
        double scaled = parsed * DOUBLE_SCALE;
        if (scaled > Integer.MAX_VALUE) {
            return Integer.MAX_VALUE;
        }
        if (scaled < Integer.MIN_VALUE) {
            return Integer.MIN_VALUE;
        }
        return (int) Math.round(scaled);
    }

    private static int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value);
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }
}
