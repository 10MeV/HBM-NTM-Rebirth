package com.hbm.ntm.network;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.blockentity.HbmFluidBlockEntity;
import io.netty.buffer.Unpooled;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Sample fluid machines after every producer, consumer and pipe has finished this tick. */
@Mod.EventBusSubscriber(modid = HbmNtm.MOD_ID)
public final class HbmFluidTileSync {
    private static final Map<HbmFluidBlockEntity, Map<ResourceLocation, Pending>> PENDING = new IdentityHashMap<>();

    private HbmFluidTileSync() { }

    public static boolean schedule(HbmFluidBlockEntity tile, ResourceLocation channel, double range,
                                   HbmTileBinarySyncState state) {
        if (!(tile.getLevel() instanceof ServerLevel level) || tile.isRemoved()) {
            return false;
        }
        FriendlyByteBuf data = new FriendlyByteBuf(Unpooled.buffer());
        try {
            // Runtime pulses and animation phases may be reset after networkPackNT.
            // Freeze those now, just as the existing deferred dispatcher does.
            tile.serializeLegacyBufPacket(data);
            byte[] runtime = new byte[data.readableBytes()];
            data.readBytes(runtime);
            PENDING.computeIfAbsent(tile, ignored -> new LinkedHashMap<>())
                    .put(channel, new Pending(level, range, state, runtime));
        } finally {
            data.release();
        }
        return true;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            for (ServerLevel level : event.getServer().getAllLevels()) {
                flush(level);
            }
        }
    }

    public static void flush(ServerLevel level) {
        var ready = new IdentityHashMap<HbmFluidBlockEntity, Map<ResourceLocation, Pending>>();
        var iterator = PENDING.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            if (entry.getValue().values().stream().anyMatch(pending -> pending.level == level)) {
                ready.put(entry.getKey(), entry.getValue());
                iterator.remove();
            }
        }
        ready.forEach((tile, channels) -> {
            // Never send an old tile's payload to its replacement or reopen an unloaded chunk.
            var pos = tile.getBlockPos();
            if (tile.isRemoved() || tile.getLevel() != level || !level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)
                    || level.getBlockEntity(pos) != tile) {
                return;
            }
            channels.forEach((channel, pending) -> {
                if (pending.level == level) {
                    HbmTileBinarySyncProvider provider = data -> tile.writeClientTileBinaryData(data, pending.runtime);
                    ModMessages.syncTileBinaryAroundIfChanged(provider, tile, channel, pending.range, pending.state);
                }
            });
        });
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        PENDING.clear();
    }

    private record Pending(ServerLevel level, double range, HbmTileBinarySyncState state, byte[] runtime) { }
}
