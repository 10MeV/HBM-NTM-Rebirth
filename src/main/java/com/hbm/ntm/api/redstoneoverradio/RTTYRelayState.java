package com.hbm.ntm.api.redstoneoverradio;

import com.hbm.ntm.util.BufferUtil;
import com.hbm.ntm.util.HbmCalculator;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.Level;
import java.util.ArrayList;
import java.util.List;

/** TileEntityRadioTorchRelay's expression, cache, and publication contract. */
public final class RTTYRelayState {
    public static final int MAX_EXPRESSION_LENGTH = 100;
    private boolean forceUpdate;
    private boolean concat;
    private boolean polling;
    private String channel = "";
    private String expression = "";
    private String lastState = "";
    private CompoundTag variables = new CompoundTag();

    public boolean polling() { return polling; }
    public boolean concat() { return concat; }
    public String channel() { return channel; }
    public String expression() { return expression; }
    public String lastState() { return lastState; }
    public String variable(String name) { return variables.getString(name); }
    public boolean forceUpdate() { return forceUpdate; }
    public void setPolling(boolean value) { polling = value; }

    public void setChannel(String value) {
        value = RTTYDeviceState.clean(value);
        if (!channel.equals(value)) {
            channel = value;
            forceUpdate = true;
        }
    }

    public void setConcat(boolean value) {
        // Source uses assignment in its early-return condition. Keep its
        // observable force-update behavior until explicitly authorized otherwise.
        concat = value;
        if (concat) return;
        forceUpdate = true;
    }

    public void setExpression(String value) {
        value = cleanExpression(value);
        if (expression.equals(value)) return;
        expression = value;
        forceUpdate = true;
        variables = new CompoundTag();
        for (String name : getVariablesFromExpression()) variables.putString(name, "");
    }

    public boolean broadcast(Level level) {
        if (expression.isEmpty() || channel.isEmpty()) return false;
        boolean sendUpdate = false;
        for (String frequency : variables.getAllKeys()) {
            RTTYSystem.RTTYChannel input = RTTYSystem.listen(level, frequency);
            if (input == null) continue;
            String received = input.signalString();
            if (polling || forceUpdate || !received.equals(variables.getString(frequency))) {
                if (polling && input.timeStamp() < level.getGameTime() - 1) received = "0";
                variables.putString(frequency, received);
                sendUpdate = true;
            }
        }
        if (!sendUpdate) return false;
        try {
            lastState = concat ? generateExpression() : Double.toString(HbmCalculator.evaluateExpression(generateExpression()));
        } catch (Exception ex) {
            lastState = "0";
        }
        RTTYSystem.broadcast(level, channel, lastState);
        return true;
    }

    public String generateExpression() {
        if (!expression.contains("$")) return expression;
        StringBuilder joined = new StringBuilder();
        StringBuilder variable = new StringBuilder();
        boolean reading = false;
        for (char character : expression.toCharArray()) {
            if (character == '$') {
                if (!reading) {
                    reading = true;
                } else {
                    String value = variables.getString(variable.toString());
                    joined.append(value.isEmpty() ? "0" : value);
                    variable.setLength(0);
                    reading = false;
                }
            } else if (reading) {
                variable.append(character);
            } else {
                joined.append(character);
            }
        }
        return joined.toString();
    }

    public List<String> getVariablesFromExpression() {
        List<String> result = new ArrayList<>();
        StringBuilder variable = new StringBuilder();
        boolean reading = false;
        for (char character : expression.toCharArray()) {
            if (character == '$') {
                if (!reading) {
                    reading = true;
                } else {
                    result.add(variable.toString());
                    variable.setLength(0);
                    reading = false;
                }
            } else if (reading) {
                variable.append(character);
            }
        }
        return result;
    }

    public void save(CompoundTag tag) {
        tag.putBoolean("p", polling);
        tag.putBoolean("m", concat);
        tag.putString("c", channel);
        tag.putString("e", expression);
        tag.putString("l", lastState);
        tag.put("v", variables.copy());
    }

    public void load(CompoundTag tag) {
        polling = tag.getBoolean("p");
        concat = tag.getBoolean("m");
        channel = RTTYDeviceState.clean(tag.getString("c"));
        expression = cleanExpression(tag.getString("e"));
        lastState = tag.getString("l");
        variables = tag.getCompound("v").copy();
        forceUpdate = false;
    }

    public boolean applyControl(CompoundTag tag) {
        boolean changed = false;
        if (tag.contains("p", Tag.TAG_BYTE)) {
            changed |= polling != tag.getBoolean("p");
            setPolling(tag.getBoolean("p"));
        }
        if (tag.contains("e", Tag.TAG_STRING)) {
            changed |= !expression.equals(cleanExpression(tag.getString("e")));
            setExpression(tag.getString("e"));
        }
        if (tag.contains("c", Tag.TAG_STRING)) {
            changed |= !channel.equals(RTTYDeviceState.clean(tag.getString("c")));
            setChannel(tag.getString("c"));
        }
        if (tag.contains("m", Tag.TAG_BYTE)) {
            changed |= concat != tag.getBoolean("m");
            setConcat(tag.getBoolean("m"));
            // Even an unchanged false mode sets the source's forceUpdate.
            changed |= !concat;
        }
        return changed;
    }

    public void writeLegacyWire(FriendlyByteBuf data) {
        data.writeBoolean(polling);
        data.writeBoolean(concat);
        BufferUtil.writeString(data, channel);
        BufferUtil.writeString(data, expression);
        BufferUtil.writeString(data, lastState);
    }

    public void readLegacyWire(FriendlyByteBuf data) {
        polling = data.readBoolean();
        concat = data.readBoolean();
        channel = RTTYDeviceState.clean(BufferUtil.readString(data));
        expression = cleanExpression(BufferUtil.readString(data));
        lastState = BufferUtil.readString(data);
    }

    private static String cleanExpression(String value) {
        if (value == null) return "";
        return value.length() <= MAX_EXPRESSION_LENGTH ? value : value.substring(0, MAX_EXPRESSION_LENGTH);
    }
}
