package com.hbm.ntm.api.redstoneoverradio;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import com.hbm.ntm.util.BufferUtil;
import net.minecraft.world.level.Level;

public class RTTYReaderState {
    public static final int SLOT_COUNT = 8;
    public static final int MAX_NAME_LENGTH = 25;

    private static final String TAG_POLLING = "p";
    private static final String TAG_CHANNEL_PREFIX = "c";
    private static final String TAG_NAME_PREFIX = "n";
    private static final String TAG_PREVIOUS_PREFIX = "p";

    private boolean polling;
    private final String[] channels = new String[SLOT_COUNT];
    private final String[] names = new String[SLOT_COUNT];
    private final String[] previous = new String[SLOT_COUNT];
    private final boolean[] forceUpdate = new boolean[SLOT_COUNT];

    public RTTYReaderState() {
        clear();
    }

    public boolean polling() {
        return polling;
    }

    public void setPolling(boolean polling) {
        this.polling = polling;
    }

    public String channel(int slot) {
        return value(channels, slot);
    }

    public String name(int slot) {
        return value(names, slot);
    }

    public String previous(int slot) {
        return value(previous, slot);
    }

    public void setSlot(int slot, String channel, String name) {
        if (valid(slot)) {
            String nextChannel = RTTYDeviceState.clean(channel);
            String nextName = cleanName(name);
            forceUpdate[slot] |= !nextChannel.equals(channels[slot]) || !nextName.equals(names[slot]);
            channels[slot] = nextChannel;
            names[slot] = nextName;
        }
    }

    public void clear() {
        for (int i = 0; i < SLOT_COUNT; i++) {
            channels[i] = "";
            names[i] = "";
            previous[i] = "";
            forceUpdate[i] = true;
        }
    }

    public int broadcastChangedValues(Level level, RORValueProvider provider) {
        int sent = 0;
        for (int i = 0; i < SLOT_COUNT; i++) {
            if (broadcastSlot(level, provider, i)) {
                sent++;
            }
        }
        return sent;
    }

    public boolean broadcastSlot(Level level, RORValueProvider provider, int slot) {
        if (!valid(slot) || channels[slot].isEmpty() || names[slot].isEmpty()) {
            return false;
        }
        String value = RORRemoteBridge.readValue(provider, names[slot]);
        if (value == null) {
            return false;
        }
        if (polling || forceUpdate[slot] || !value.equals(previous[slot])) {
            RTTYSystem.broadcast(level, channels[slot], value);
            previous[slot] = value;
            forceUpdate[slot] = false;
            return true;
        }
        return false;
    }

    public void save(CompoundTag tag) {
        tag.putBoolean(TAG_POLLING, polling);
        for (int i = 0; i < SLOT_COUNT; i++) {
            tag.putString(TAG_CHANNEL_PREFIX + i, channels[i]);
            tag.putString(TAG_NAME_PREFIX + i, names[i]);
            tag.putString(TAG_PREVIOUS_PREFIX + i, previous[i]);
        }
    }

    public void load(CompoundTag tag) {
        polling = tag.getBoolean(TAG_POLLING);
        for (int i = 0; i < SLOT_COUNT; i++) {
            channels[i] = RTTYDeviceState.clean(tag.getString(TAG_CHANNEL_PREFIX + i));
            names[i] = cleanName(tag.getString(TAG_NAME_PREFIX + i));
            previous[i] = tag.getString(TAG_PREVIOUS_PREFIX + i);
            forceUpdate[i] = true;
        }
    }

    public boolean applyControl(CompoundTag tag) {
        boolean changed = false;
        if (tag.contains(TAG_POLLING, Tag.TAG_BYTE)) {
            boolean value = tag.getBoolean(TAG_POLLING);
            changed |= polling != value;
            polling = value;
        }
        for (int i = 0; i < SLOT_COUNT; i++) {
            String channelKey = TAG_CHANNEL_PREFIX + i;
            if (tag.contains(channelKey, Tag.TAG_STRING)) {
                String value = RTTYDeviceState.clean(tag.getString(channelKey));
                changed |= !channels[i].equals(value);
                setSlot(i, value, names[i]);
            }
            String nameKey = TAG_NAME_PREFIX + i;
            if (tag.contains(nameKey, Tag.TAG_STRING)) {
                String value = cleanName(tag.getString(nameKey));
                changed |= !names[i].equals(value);
                setSlot(i, channels[i], value);
            }
        }
        return changed;
    }

    /** 1.7.10 TileEntityRadioTorchReader runtime packet, without LoadedBase. */
    public void writeLegacyWire(FriendlyByteBuf buffer) {
        buffer.writeBoolean(polling);
        for (String channel : channels) {
            BufferUtil.writeString(buffer, channel);
        }
        for (String name : names) {
            BufferUtil.writeString(buffer, name);
        }
    }

    /** 1.7.10 TileEntityRadioTorchReader runtime packet, without LoadedBase. */
    public void readLegacyWire(FriendlyByteBuf buffer) {
        polling = buffer.readBoolean();
        for (int index = 0; index < SLOT_COUNT; index++) {
            channels[index] = RTTYDeviceState.clean(BufferUtil.readString(buffer));
        }
        for (int index = 0; index < SLOT_COUNT; index++) {
            names[index] = cleanName(BufferUtil.readString(buffer));
        }
    }

    private static String cleanName(String name) {
        if (name == null) {
            return "";
        }
        return name.length() <= MAX_NAME_LENGTH ? name : name.substring(0, MAX_NAME_LENGTH);
    }

    private static boolean valid(int slot) {
        return slot >= 0 && slot < SLOT_COUNT;
    }

    private static String value(String[] values, int slot) {
        return valid(slot) ? values[slot] : "";
    }
}
