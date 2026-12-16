package com.hbm.ntm.entity.logic;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.entity.missile.AntiBallisticMissileEntity;
import com.hbm.ntm.entity.missile.MissileEntity;
import com.hbm.ntm.entity.missile.SoyuzEntity;
import com.hbm.ntm.entity.missile.SoyuzCapsuleEntity;
import com.hbm.ntm.entity.projectile.TomProjectileEntity;
import com.hbm.ntm.entity.projectile.ArtilleryRocketEntity;
import com.hbm.ntm.entity.projectile.ArtilleryShellEntity;
import com.hbm.ntm.entity.projectile.AirstrikeBombletEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.common.world.ForgeChunkManager;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = HbmNtm.MOD_ID)
public final class ExplosionChunkLoading {
    private static final Map<ServerLevel, Map<UUID, Set<Long>>> pendingValidation = new HashMap<>();
    private static final Map<Entity, Long> entityChunks = new IdentityHashMap<>();

    /** Bridges legacy remote chunk loads to modern entity-ticking chunks. */
    public static void keepSatelliteChunkLoaded(Entity entity) {
        keepEntityChunkLoaded(entity);
    }

    public static void keepEntityChunkLoaded(Entity entity) {
        if (!(entity.level() instanceof ServerLevel level) || entity.isRemoved()) {
            return;
        }
        long packed = entity.chunkPosition().toLong();
        Long previous = entityChunks.get(entity);
        if (previous != null && previous == packed) {
            return;
        }
        releaseEntityChunk(entity);
        ChunkPos chunk = new ChunkPos(packed);
        ForgeChunkManager.forceChunk(level, HbmNtm.MOD_ID, entity, chunk.x, chunk.z, true, true);
        entityChunks.put(entity, packed);
    }

    public static void releaseSatelliteChunk(Entity entity) {
        releaseEntityChunk(entity);
    }

    public static void releaseEntityChunk(Entity entity) {
        Long previous = entityChunks.remove(entity);
        if (previous != null && entity.level() instanceof ServerLevel level) {
            ChunkPos chunk = new ChunkPos(previous);
            ForgeChunkManager.forceChunk(level, HbmNtm.MOD_ID, entity, chunk.x, chunk.z, false, true);
        }
    }

    public static void registerValidationCallback() {
        ForgeChunkManager.setForcedChunkLoadingCallback(HbmNtm.MOD_ID, ExplosionChunkLoading::validateTickets);
    }

    private static void validateTickets(ServerLevel level, ForgeChunkManager.TicketHelper ticketHelper) {
        for (UUID owner : ticketHelper.getEntityTickets().keySet()) {
            Entity entity = level.getEntity(owner);
            if (entity != null && !isChunkLoader(entity)) {
                ticketHelper.removeAllTickets(owner);
            } else if (entity == null) {
                // Forge runs this callback before reinstating the tickets. Chunk
                // entities have not necessarily been read from disk yet, so null
                // is not proof of an orphan. Keep the ticket until that read ends.
                var tickets = ticketHelper.getEntityTickets().get(owner);
                Set<Long> chunks = new HashSet<>(tickets.getFirst());
                chunks.addAll(tickets.getSecond());
                pendingValidation.computeIfAbsent(level, ignored -> new HashMap<>()).put(owner, chunks);
            }
        }
    }

    private static boolean isChunkLoader(Entity entity) {
        return entity instanceof ExplosionChunkLoadingEntity
                || entity instanceof ArtilleryShellEntity
                || entity instanceof ArtilleryRocketEntity
                || entity instanceof MissileEntity
                || entity instanceof AntiBallisticMissileEntity
                || entity instanceof AirstrikeBomberEntity
                || entity instanceof C130Entity
                || entity instanceof AirstrikeBombletEntity
                || entity instanceof com.hbm.ntm.entity.projectile.BulletProjectileEntity bullet && bullet.keepsChunkLoaded()
                || entity instanceof com.hbm.ntm.entity.effect.OrangeCloudLogicEntity
                || entity instanceof com.hbm.ntm.entity.effect.MistEntity mist && mist.isRemoteChunkLoading()
                || entity instanceof SoyuzEntity
                || entity instanceof SoyuzCapsuleEntity
                || entity instanceof DeathBlastEntity
                || entity instanceof OrbitalLaserEntity
                || entity instanceof TomProjectileEntity;
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.START || !(event.level instanceof ServerLevel level)) {
            return;
        }
        Map<UUID, Set<Long>> pending = pendingValidation.get(level);
        if (pending == null) {
            return;
        }
        pending.entrySet().removeIf(entry -> {
            Entity entity = level.getEntity(entry.getKey());
            if (entity != null && isChunkLoader(entity)) {
                return true;
            }
            if (entity == null && !entry.getValue().stream().allMatch(level::areEntitiesLoaded)) {
                return false;
            }
            for (long packed : entry.getValue()) {
                ChunkPos chunk = new ChunkPos(packed);
                ForgeChunkManager.forceChunk(level, HbmNtm.MOD_ID, entry.getKey(), chunk.x, chunk.z, false, false);
                ForgeChunkManager.forceChunk(level, HbmNtm.MOD_ID, entry.getKey(), chunk.x, chunk.z, false, true);
            }
            return true;
        });
        if (pending.isEmpty()) {
            pendingValidation.remove(level);
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            pendingValidation.remove(level);
            entityChunks.keySet().removeIf(entity -> entity.level() == level);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        pendingValidation.clear();
        entityChunks.clear();
    }

    private ExplosionChunkLoading() {
    }
}
