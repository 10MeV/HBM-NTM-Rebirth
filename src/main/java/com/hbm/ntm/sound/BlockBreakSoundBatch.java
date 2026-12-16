package com.hbm.ntm.sound;

import com.hbm.ntm.network.ModMessages;
import com.hbm.ntm.network.packet.AuxParticlePacket;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** Brackets native 2001 effects without changing harvesting, drops or destruction particles. */
public final class BlockBreakSoundBatch implements AutoCloseable {
    public static final String TYPE = "blockBreakSoundBatch";
    private final List<ServerPlayer> listeners;

    public static BlockBreakSoundBatch begin(Level level, BlockPos origin, int area) {
        return begin(level, BlockPos.betweenClosed(origin.offset(-area, -area, -area), origin.offset(area, area, area)));
    }

    public static BlockBreakSoundBatch begin(Level level, Iterable<BlockPos> candidates) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return new BlockBreakSoundBatch(List.of());
        }
        if (serverLevel.players().isEmpty()) {
            return new BlockBreakSoundBatch(List.of());
        }
        var unique = new LinkedHashMap<Long, Integer>();
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        // Iterators may reuse a MutableBlockPos or visit the same cell repeatedly.
        for (BlockPos pos : candidates) {
            // Presentation must never load chunks outside the original operation.
            if (!level.hasChunkAt(pos)) {
                continue;
            }
            var state = level.getBlockState(pos);
            if (!state.isAir()) {
                unique.putIfAbsent(pos.asLong(), Block.getId(state));
                minX = Math.min(minX, pos.getX()); minY = Math.min(minY, pos.getY()); minZ = Math.min(minZ, pos.getZ());
                maxX = Math.max(maxX, pos.getX()); maxY = Math.max(maxY, pos.getY()); maxZ = Math.max(maxZ, pos.getZ());
            }
        }
        if (unique.isEmpty()) {
            return new BlockBreakSoundBatch(List.of());
        }
        LongArrayList positions = new LongArrayList();
        IntArrayList states = new IntArrayList();
        unique.forEach((pos, state) -> { positions.add(pos.longValue()); states.add(state.intValue()); });
        // ServerLevel.levelEvent broadcasts within 64 blocks of each broken block.
        // Include the entire cube and keep the identical recipient list for END.
        double centerX = ((double) minX + maxX) * 0.5D;
        double centerY = ((double) minY + maxY) * 0.5D;
        double centerZ = ((double) minZ + maxZ) * 0.5D;
        double range = 64.0D + Math.sqrt(Math.pow(maxX - centerX, 2) + Math.pow(maxY - centerY, 2)
                + Math.pow(maxZ - centerZ, 2));
        List<ServerPlayer> listeners = serverLevel.players().stream()
                .filter(player -> player.distanceToSqr(centerX, centerY, centerZ) < range * range)
                .toList();
        CompoundTag start = marker(true);
        start.putLongArray("positions", positions.toLongArray());
        start.putIntArray("states", states.toIntArray());
        var packet = new AuxParticlePacket(start);
        listeners.forEach(player -> ModMessages.sendToPlayer(packet, player));
        return new BlockBreakSoundBatch(listeners);
    }

    private BlockBreakSoundBatch(List<ServerPlayer> listeners) {
        this.listeners = listeners;
    }

    @Override
    public void close() {
        if (listeners.isEmpty()) {
            return;
        }
        var packet = new AuxParticlePacket(marker(false));
        listeners.forEach(player -> ModMessages.sendToPlayer(packet, player));
    }

    private static CompoundTag marker(boolean begin) {
        CompoundTag data = new CompoundTag();
        data.putString("type", TYPE);
        data.putBoolean("begin", begin);
        return data;
    }
}
