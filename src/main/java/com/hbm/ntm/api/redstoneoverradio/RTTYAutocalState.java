package com.hbm.ntm.api.redstoneoverradio;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;

import java.util.Arrays;
import java.util.Locale;
import com.hbm.ntm.util.BufferUtil;
import net.minecraft.network.FriendlyByteBuf;

public class RTTYAutocalState {
    public static final int DEFAULT_MAX_CLOCK_SPEED = 20;
    public static final int HISTORY_LINES = 6;

    private static final String TAG_ON = "isOn";
    private static final String TAG_IGNORE_ERROR = "ignoreError";
    private static final String TAG_AUTO_REBOOT = "autoReboot";
    private static final String TAG_SUSPENDED = "suspended";
    private static final String TAG_SCRIPT = "script";
    private static final String TAG_HISTORY = "history";

    private final RTTYScriptParser parser;
    private RTTYScriptParser.ParseContext context;
    private final String[] history = {"", "", "", "", "", ""};
    private String[] script = new String[0];
    private AutocalGraph graph;
    private int graphClock;
    private boolean on;
    private boolean ignoreError;
    private boolean autoReboot;
    private boolean suspended;

    public RTTYAutocalState() {
        this(new RTTYMses1Parser());
    }

    public RTTYAutocalState(RTTYScriptParser parser) {
        this.parser = parser;
        this.context = new RTTYScriptParser.ParseContext(null);
    }

    public boolean isOn() {
        return on;
    }

    public void setOn(boolean on) {
        this.on = on;
    }

    public boolean isSuspended() {
        return suspended;
    }

    public void suspend(String reason) {
        suspended = true;
        pushMsg(reason);
    }

    public void resume() {
        suspended = false;
    }

    public boolean ignoreError() {
        return ignoreError;
    }

    public void setIgnoreError(boolean ignoreError) {
        this.ignoreError = ignoreError;
    }

    public boolean autoReboot() {
        return autoReboot;
    }

    public void setAutoReboot(boolean autoReboot) {
        this.autoReboot = autoReboot;
    }

    public String[] scriptCopy() {
        return Arrays.copyOf(script, script.length);
    }

    public String scriptText() {
        return String.join("\n", script);
    }

    public String[] historyCopy() {
        return Arrays.copyOf(history, history.length);
    }

    public RTTYScriptParser.ParseContext context() {
        return context;
    }

    public void setMaxClockSpeed(int maxClockSpeed) {
        context.setMaxClockSpeed(maxClockSpeed);
        if (graph != null && graphClock != context.maxClockSpeed()) {
            graphClock = context.maxClockSpeed();
            // The server limit can change between saving the world and restarting it.
            script[0] = "clockspeed " + context.maxClockSpeed();
            if (context.current() > 0) context.setClockSpeed(context.maxClockSpeed());
        }
    }

    public void tick(Level level) {
        context.setLevel(level);
        if (!on && autoReboot) {
            on = true;
        }
        if (!on) {
            suspended = false;
            return;
        }
        if (suspended) {
            return;
        }
        int emergencyBrake = 100;
        for (int i = 0; i < context.clockSpeed() && emergencyBrake > 0; i++) {
            emergencyBrake--;
            if (context.current() == script.length) {
                stop("text.hbm_ntm_rebirth.e9aca7bb3bfc");
                break;
            }
            if (context.current() < 0 || context.current() >= script.length) {
                stop("text.hbm_ntm_rebirth.9f1a87916f74");
                break;
            }
            try {
                int index = context.current();
                context.setCurrent(context.current() + 1);
                String line = script[index];
                RTTYScriptParser.StatementReturn result = parser.eval(context, line);
                if (result != RTTYScriptParser.StatementReturn.SKIP) {
                    pushMsg(index + ": " + line);
                }
                history[0] = "Buffer: " + context.buffer();
                if (result == RTTYScriptParser.StatementReturn.END_TICK) {
                    break;
                }
                if (result == RTTYScriptParser.StatementReturn.SHUTDOWN) {
                    stop("text.hbm_ntm_rebirth.2b22800402e3");
                }
                if (result.error) {
                    if (ignoreError) {
                        context.variables().putString("last_error", result.name().toLowerCase(Locale.US));
                    } else {
                        stop(errorMessage(result));
                    }
                }
                if (result == RTTYScriptParser.StatementReturn.SKIP) {
                    i--;
                }
            } catch (Exception ex) {
                stop("text.hbm_ntm_rebirth.575860d7ac5e");
            }
        }
    }

    public void pushMsg(String message) {
        for (int i = 2; i < history.length; i++) {
            history[i - 1] = history[i];
        }
        history[history.length - 1] = message == null ? "" : message;
    }

    public void stop(String reason) {
        on = false;
        context.turnOff();
        pushMsg(reason);
    }

    private static String errorMessage(RTTYScriptParser.StatementReturn result) {
        return switch (result) {
            case UNRECOGNIZED_COMMAND -> "text.hbm_ntm_rebirth.fdc3f7e73aa5";
            case UNDEFINED -> "text.hbm_ntm_rebirth.43230f237f97";
            case STACK_EXCEEDED -> "text.hbm_ntm_rebirth.4b3f49c0b335";
            default -> "autocal.error." + result.name().toLowerCase(Locale.US);
        };
    }

    /** Internal HBM RoR controls; these are independent of computer mod integrations. */
    public void runRORFunction(String name) {
        switch (name) {
            case "FUN:enable" -> on = true;
            case "FUN:disable" -> {
                if (on) stop("autocal.ror_shutdown");
            }
            case "FUN:suspend" -> {
                if (!suspended) suspend("autocal.suspended");
            }
            case "FUN:resume" -> resume();
            default -> { }
        }
    }

    public AutocalGraph graph() {
        return graph;
    }

    public boolean applyControl(CompoundTag data) {
        if (data.contains(AutocalGraph.KEY)) {
            if (data.size() != 1) return false;
            AutocalGraph program = AutocalGraph.read(data.getCompound(AutocalGraph.KEY));
            if (program == null) return false;
            uploadScript(program.compile(context.maxClockSpeed()));
            graph = program;
            graphClock = context.maxClockSpeed();
            return true;
        }
        boolean changed = false;
        if (data.contains("on")) {
            if (suspended) {
                resume();
            } else if (on) {
                stop("text.hbm_ntm_rebirth.06d82f7dc0b8");
            } else {
                on = true;
            }
            changed = true;
        }
        if (data.contains("ignore")) {
            ignoreError = !ignoreError;
            changed = true;
        }
        if (data.contains("auto")) {
            autoReboot = !autoReboot;
            changed = true;
        }
        if (data.contains("payload", Tag.TAG_STRING)) {
            uploadScript(data.getString("payload"));
            changed = true;
        }
        return changed;
    }

    public void uploadScript(String payload) {
        graph = null;
        suspended = false;
        context.jumps().clear();
        script = (payload == null ? "" : payload).split("\n");
        for (int i = 0; i < script.length; i++) {
            script[i] = script[i].trim();
            parser.generateJumpPoints(context, script[i], i);
        }
        if (on) {
            stop("text.hbm_ntm_rebirth.269fed780b19");
        }
    }

    public void save(CompoundTag tag) {
        saveProgramAndFlags(tag);
        context.saveRuntime(tag);
    }

    private void saveProgramAndFlags(CompoundTag tag) {
        tag.putBoolean(TAG_ON, on);
        tag.putBoolean(TAG_IGNORE_ERROR, ignoreError);
        tag.putBoolean(TAG_AUTO_REBOOT, autoReboot);
        tag.putBoolean(TAG_SUSPENDED, suspended);
        ListTag lineList = new ListTag();
        for (String line : script) {
            lineList.add(StringTag.valueOf(line));
        }
        tag.put(TAG_SCRIPT, lineList);
        if (graph != null) tag.put(AutocalGraph.KEY, graph.save());
        else tag.remove(AutocalGraph.KEY);
    }

    public void saveClient(CompoundTag tag) {
        // The GUI needs the source text, flags and history, never the server's
        // entire stack or variable table. Runtime updates use the binary packet.
        saveProgramAndFlags(tag);
        ListTag historyList = new ListTag();
        for (String line : history) {
            historyList.add(StringTag.valueOf(line == null ? "" : line));
        }
        tag.put(TAG_HISTORY, historyList);
    }

    public void load(CompoundTag tag) {
        context = new RTTYScriptParser.ParseContext(context.level());
        loadProgramAndFlags(tag);
        context.loadRuntime(tag);
    }

    private void loadProgramAndFlags(CompoundTag tag) {
        on = tag.getBoolean(TAG_ON);
        ignoreError = tag.getBoolean(TAG_IGNORE_ERROR);
        autoReboot = tag.getBoolean(TAG_AUTO_REBOOT);
        suspended = tag.getBoolean(TAG_SUSPENDED);
        context.jumps().clear();
        graphClock = 0;
        graph = AutocalGraph.read(tag.getCompound(AutocalGraph.KEY));
        ListTag lineList = tag.getList(TAG_SCRIPT, Tag.TAG_STRING);
        if (graph != null && lineList.isEmpty()) graph = null;
        script = new String[lineList.size()];
        for (int i = 0; i < script.length; i++) {
            script[i] = lineList.getString(i);
            parser.generateJumpPoints(context, script[i], i);
        }
    }

    public void loadClient(CompoundTag tag) {
        loadProgramAndFlags(tag);
        ListTag historyList = tag.getList(TAG_HISTORY, Tag.TAG_STRING);
        for (int i = 0; i < history.length; i++) {
            history[i] = i < historyList.size() ? historyList.getString(i) : "";
        }
    }

    /** 1.7.10 TileEntityRadioAUTOCAL runtime packet payload, after LoadedBase. */
    public void writeLegacyWire(FriendlyByteBuf buffer) {
        buffer.writeBoolean(on);
        buffer.writeBoolean(ignoreError);
        buffer.writeBoolean(autoReboot);
        buffer.writeBoolean(suspended);
        for (String line : history) {
            BufferUtil.writeString(buffer, line);
        }
    }

    /** 1.7.10 TileEntityRadioAUTOCAL runtime packet payload, after LoadedBase. */
    public void readLegacyWire(FriendlyByteBuf buffer) {
        on = buffer.readBoolean();
        ignoreError = buffer.readBoolean();
        autoReboot = buffer.readBoolean();
        suspended = buffer.readBoolean();
        for (int index = 0; index < history.length; index++) {
            history[index] = BufferUtil.readString(buffer);
        }
    }
}
