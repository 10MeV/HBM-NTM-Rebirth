package com.hbm.ntm.blockentity;

import com.hbm.ntm.api.redstoneoverradio.RORInfo;
import com.hbm.ntm.api.redstoneoverradio.RORInteractive;
import com.hbm.ntm.api.redstoneoverradio.RTTYCounterState;
import com.hbm.ntm.api.redstoneoverradio.RTTYReaderState;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Server-side discovery of public RoR channels. Never loads a chunk or polls a machine. */
public final class RadioChannelDirectory {
    public static final String KEY = "radioPorts";
    private static final Set<RadioTorchBlockEntity> LOADED = Collections.newSetFromMap(new WeakHashMap<>());

    private RadioChannelDirectory() {}

    static void track(RadioTorchBlockEntity torch, boolean loaded) {
        if (torch.getLevel() == null || torch.getLevel().isClientSide) return;
        if (loaded) LOADED.add(torch);
        else LOADED.remove(torch);
    }

    public record Port(String channel, String machine, String field, boolean output, boolean polling) {
        private CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putString("c", channel);
            tag.putString("m", machine);
            tag.putString("f", field);
            tag.putBoolean("o", output);
            tag.putBoolean("p", polling);
            return tag;
        }
    }

    public static List<Port> read(CompoundTag packet) {
        List<Port> ports = new ArrayList<>();
        ListTag list = packet.getList(KEY, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            ports.add(new Port(t.getString("c"), t.getString("m"), t.getString("f"), t.getBoolean("o"), t.getBoolean("p")));
        }
        return List.copyOf(ports);
    }

    public static ListTag snapshot(Level level) {
        List<Port> ports = new ArrayList<>();
        for (RadioTorchBlockEntity torch : List.copyOf(LOADED)) {
            if (torch.getLevel() != level || torch.isRemoved() || !level.hasChunkAt(torch.getBlockPos())
                    || level.getBlockEntity(torch.getBlockPos()) != torch) continue;
            String machine = torch.getBlockState().getBlock().getDescriptionId();
            if (torch instanceof RadioTorchReaderBlockEntity || torch instanceof RadioTorchControllerBlockEntity) {
                if (!level.hasChunkAt(torch.attachedPos())) continue;
                BlockEntity attached = torch.attachedBlockEntity(level);
                if (attached == null) continue;
                machine = attached.getBlockState().getBlock().getDescriptionId();
                if (torch instanceof RadioTorchReaderBlockEntity reader) {
                    var state = reader.readerState();
                    for (int i = 0; i < RTTYReaderState.SLOT_COUNT; i++) {
                        if (!state.name(i).isEmpty()) {
                            ports.add(new Port(state.channel(i), machine, state.name(i), false, state.polling()));
                        }
                    }
                } else if (attached instanceof RORInteractive target) {
                    var state = ((RadioTorchControllerBlockEntity) torch).controllerState();
                    String[] info = target.getFunctionInfo();
                    if (info == null) continue;
                    for (String entry : info) {
                        if (entry != null && entry.startsWith(RORInfo.PREFIX_FUNCTION)) {
                            ports.add(new Port(state.channel(), machine, entry.substring(RORInfo.PREFIX_FUNCTION.length()),
                                    true, state.polling()));
                        }
                    }
                }
            } else if (torch instanceof RadioTorchCounterBlockEntity counter) {
                var state = counter.counterState();
                for (int i = 0; i < RTTYCounterState.SLOT_COUNT; i++) {
                    ports.add(new Port(state.channel(i), machine, "", false, state.polling()));
                }
            } else if (torch instanceof RadioTorchRelayBlockEntity relay) {
                var state = relay.relayState();
                ports.add(new Port(state.channel(), machine, "", false, state.polling()));
            } else if (torch instanceof RadioTorchDeviceBlockEntity device) {
                var state = device.radioState();
                ports.add(new Port(state.channel(), machine, "", torch instanceof RadioTorchReceiverBlockEntity, state.polling()));
            } else if (torch instanceof RadioTorchLogicBlockEntity logic) {
                var state = logic.logicState();
                ports.add(new Port(state.channel(), machine, "", true, state.polling()));
            }
        }
        ListTag list = new ListTag();
        ports.stream().filter(p -> !p.channel.isBlank()).distinct()
                .sorted(Comparator.comparing(Port::channel).thenComparing(Port::machine).thenComparing(Port::field))
                .limit(1024).map(Port::save).forEach(list::add);
        return list;
    }
}
