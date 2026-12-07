package com.hbm.ntm.util;

import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import io.netty.buffer.Unpooled;

/**
 * Legacy-name entity tracking facade.
 */
@Deprecated(forRemoval = false)
public final class TrackerUtil {
    private TrackerUtil() {
    }

    public static void sendTeleport(Level level, Entity entity) {
        if (entity == null) {
            return;
        }
        Level actualLevel = level != null ? level : entity.level();
        if (actualLevel instanceof ServerLevel serverLevel) {
            serverLevel.getChunkSource().broadcast(entity, new ClientboundTeleportEntityPacket(entity));
        }
    }

    public static void sendTeleport(Entity entity) {
        sendTeleport(entity == null ? null : entity.level(), entity);
    }

    /** Send a presentation endpoint without moving the authoritative entity or its impact effects. */
    public static void sendTeleport(Entity entity, Vec3 position) {
        if (entity == null || !(entity.level() instanceof ServerLevel serverLevel)) return;
        serverLevel.getChunkSource().broadcast(entity, teleportAtPosition(entity, position));
    }

    private static ClientboundTeleportEntityPacket teleportAtPosition(Entity entity, Vec3 position) {
        ClientboundTeleportEntityPacket packet = new ClientboundTeleportEntityPacket(entity);
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buffer.writeVarInt(packet.getId());
            buffer.writeDouble(position.x);
            buffer.writeDouble(position.y);
            buffer.writeDouble(position.z);
            buffer.writeByte(packet.getyRot());
            buffer.writeByte(packet.getxRot());
            buffer.writeBoolean(packet.isOnGround());
            return new ClientboundTeleportEntityPacket(buffer);
        } finally {
            buffer.release();
        }
    }

    public static void setTrackingRange(Level level, Entity entity, int range) {
        // Modern Forge tracking range is configured on EntityType registration, not mutable per tracker entry.
    }

    public static boolean canChangeTrackingRangeAtRuntime() {
        return false;
    }
}
