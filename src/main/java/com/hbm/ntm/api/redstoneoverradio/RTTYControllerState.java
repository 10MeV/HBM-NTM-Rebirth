package com.hbm.ntm.api.redstoneoverradio;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import com.hbm.ntm.util.BufferUtil;

public class RTTYControllerState {
    private static final String TAG_POLLING = "p";
    private static final String TAG_CHANNEL = "c";
    private static final String TAG_PREVIOUS = "prev";

    private String channel = "";
    private String previous = "";
    private boolean polling = true;
    private boolean receiving;
    private boolean firstTick = true;

    public String channel() {
        return channel;
    }

    public void setChannel(String channel) {
        String nextChannel = RTTYDeviceState.clean(channel);
        if (!nextChannel.equals(this.channel)) {
            this.channel = nextChannel;
            previous = "";
            receiving = false;
        }
    }

    public String previous() {
        return previous;
    }

    public boolean receiving() {
        return receiving;
    }

    public boolean polling() {
        return polling;
    }

    public void setPolling(boolean polling) {
        this.polling = polling;
    }

    public ControllerRunResult runFromChannel(RORInteractive interactive, RTTYSystem.RTTYChannel rttyChannel,
            long currentGameTime) {
        boolean nowReceiving = false;
        try {
            if (interactive == null || rttyChannel == null) {
                return ControllerRunResult.none();
            }
            String received = rttyChannel.signalString();
            if (RTTYDeviceState.isSelfDestructSignal(received)) {
                return new ControllerRunResult(false, true, received, null, null);
            }
            if (rttyChannel.timeStamp() == -1 || rttyChannel.timeStamp() < currentGameTime - 1) {
                return ControllerRunResult.none();
            }
            nowReceiving = true;
            boolean shouldRun = polling || !receiving || !received.equals(previous);
            previous = received;
            if (!shouldRun || received.isEmpty()) {
                return ControllerRunResult.none();
            }
            try {
                return new ControllerRunResult(true, false, received,
                        RORRemoteBridge.runCommand(interactive, received), null);
            } catch (RORFunctionException ex) {
                return new ControllerRunResult(false, false, received, null, ex.getMessage());
            }
        } finally {
            // The runtime queue is initially empty after loading. Preserve the
            // persisted burst for that first tick unless fresh input arrives.
            if (!firstTick || nowReceiving) {
                receiving = nowReceiving;
            }
            firstTick = false;
        }
    }

    public void save(CompoundTag tag) {
        tag.putBoolean(TAG_POLLING, polling);
        tag.putString(TAG_CHANNEL, channel);
        tag.putBoolean("r", receiving);
        if (!previous.isEmpty()) {
            tag.putString(TAG_PREVIOUS, previous);
        }
    }

    public void load(CompoundTag tag) {
        if (tag.contains(TAG_POLLING, Tag.TAG_BYTE)) {
            polling = tag.getBoolean(TAG_POLLING);
        }
        channel = tag.getString(TAG_CHANNEL);
        previous = tag.getString(TAG_PREVIOUS);
        receiving = tag.contains("r", Tag.TAG_BYTE) ? tag.getBoolean("r") : !previous.isEmpty();
        firstTick = true;
    }

    public boolean applyControl(CompoundTag tag) {
        boolean changed = false;
        if (tag.contains(TAG_POLLING, Tag.TAG_BYTE)) {
            boolean value = tag.getBoolean(TAG_POLLING);
            changed |= polling != value;
            polling = value;
        }
        if (tag.contains(TAG_CHANNEL, Tag.TAG_STRING)) {
            String value = RTTYDeviceState.clean(tag.getString(TAG_CHANNEL));
            changed |= !channel.equals(value);
            setChannel(value);
        }
        return changed;
    }

    /** 1.7.10 TileEntityRadioTorchController runtime packet, without LoadedBase. */
    public void writeLegacyWire(FriendlyByteBuf buffer) {
        buffer.writeBoolean(polling);
        BufferUtil.writeString(buffer, channel);
    }

    /** 1.7.10 TileEntityRadioTorchController runtime packet, without LoadedBase. */
    public void readLegacyWire(FriendlyByteBuf buffer) {
        polling = buffer.readBoolean();
        channel = BufferUtil.readString(buffer);
    }

    public record ControllerRunResult(boolean ran, boolean selfDestruct, String command, String result,
            String exceptionMessage) {
        private static final ControllerRunResult NONE = new ControllerRunResult(false, false, "", null, null);

        public static ControllerRunResult none() {
            return NONE;
        }
    }
}
