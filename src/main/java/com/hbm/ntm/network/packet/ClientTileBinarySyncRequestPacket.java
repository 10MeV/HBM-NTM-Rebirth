package com.hbm.ntm.network.packet;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.network.HbmTileBinarySyncProvider;
import com.hbm.ntm.network.ModMessages;
import com.hbm.ntm.network.ServerResyncRequestRateLimiter;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record ClientTileBinarySyncRequestPacket(BlockPos pos, ResourceLocation channel) {
    private static final double MAX_DISTANCE_SQ = 32.0D * 32.0D;

    public ClientTileBinarySyncRequestPacket {
        pos = pos == null ? BlockPos.ZERO : pos;
    }

    public static ClientTileBinarySyncRequestPacket decode(FriendlyByteBuf buffer) {
        return new ClientTileBinarySyncRequestPacket(buffer.readBlockPos(), buffer.readResourceLocation());
    }

    public static void encode(ClientTileBinarySyncRequestPacket packet, FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeResourceLocation(packet.channel);
    }

    public static void handle(ClientTileBinarySyncRequestPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> handleServer(packet, context));
        context.setPacketHandled(true);
    }

    private static void handleServer(ClientTileBinarySyncRequestPacket packet, NetworkEvent.Context context) {
        ServerPlayer player = context.getSender();
        if (player == null) {
            return;
        }
        ServerLevel level = player.serverLevel();
        if (!level.hasChunk(packet.pos.getX() >> 4, packet.pos.getZ() >> 4)) {
            return;
        }
        // A sync request may inspect a layout, but must not repair it.
        BlockEntity blockEntity = MultiblockHelper.resolveOperationalCoreBlockEntity((BlockGetter) level, packet.pos);
        BlockPos receiverPos = blockEntity == null ? packet.pos : blockEntity.getBlockPos();
        if (player.distanceToSqr(receiverPos.getX() + 0.5D, receiverPos.getY() + 0.5D,
                receiverPos.getZ() + 0.5D) > MAX_DISTANCE_SQ) {
            HbmNtm.LOGGER.warn("Blocked remote tile binary sync request from {} at {} resolved to {} for channel {}",
                    player.getGameProfile().getName(), packet.pos, receiverPos, packet.channel);
            return;
        }
        if (blockEntity instanceof HbmTileBinarySyncProvider provider
                && provider.canSendClientTileBinaryDataTo(player, packet.channel)) {
            if (!ServerResyncRequestRateLimiter.tryAcquireTileBinary(player, receiverPos, packet.channel,
                    level.getGameTime())) {
                return;
            }
            ModMessages.syncTileBinaryToPlayer(provider, blockEntity, player, packet.channel);
        }
    }
}
