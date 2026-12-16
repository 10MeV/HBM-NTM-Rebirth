package com.hbm.ntm.network;

import com.hbm.ntm.api.tile.LoadedTile;
import com.hbm.ntm.util.HbmMachinePerformanceCounters;
import java.lang.ref.WeakReference;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;

public final class LoadedTileAccessCache {
    public static final int NULL_CACHE_TICKS = 20;
    public static final int NONNULL_CACHE_TICKS = 60;

    private static final Map<Key, Entry> CACHE = new HashMap<>();

    private LoadedTileAccessCache() {
    }

    public static BlockEntity getBlockEntity(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return isLoadedBlock(level, pos) ? level.getBlockEntity(pos) : null;
        }
        Entry entry = lookup(serverLevel, pos, false);
        return entry == null ? null : entry.blockEntity();
    }

    /** Use the returned view only for the current operation, after the normal loaded and expiry checks. */
    public static Entry lookupEnergyTarget(ServerLevel level, BlockPos pos) {
        return lookup(level, pos, true);
    }

    private static Entry lookup(ServerLevel level, BlockPos pos, boolean energyTarget) {
        if (!isLoadedBlock(level, pos)) {
            return null;
        }
        long gameTime = level.getGameTime();
        Key key = new Key(level, pos);
        Entry entry = CACHE.get(key);
        // Non-player placement may not fire Forge's place event. Do not let an old air
        // entry swallow the first output of a transient generator after a machine appears.
        if (entry != null && !entry.hasExpired(level, gameTime)
                && !(energyTarget && entry.nullEntry && level.getBlockState(pos).hasBlockEntity())) {
            HbmMachinePerformanceCounters.tileCacheHit();
            return entry;
        }
        HbmMachinePerformanceCounters.tileCacheMiss();
        BlockEntity blockEntity = level.getBlockEntity(pos);
        entry = new Entry(blockEntity, gameTime + (blockEntity == null ? NULL_CACHE_TICKS : NONNULL_CACHE_TICKS));
        CACHE.put(key, entry);
        return entry;
    }

    public static void invalidate(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel serverLevel) || pos == null) {
            return;
        }
        if (CACHE.remove(new Key(serverLevel, pos)) != null) {
            HbmMachinePerformanceCounters.tileCacheInvalidation();
        }
    }

    public static void clearLevel(Level level) {
        if (!(level instanceof ServerLevel)) {
            return;
        }
        for (Iterator<Key> iterator = CACHE.keySet().iterator(); iterator.hasNext();) {
            if (iterator.next().level() == level) {
                iterator.remove();
                HbmMachinePerformanceCounters.tileCacheInvalidation();
            }
        }
    }

    public static void clearAll() {
        if (HbmMachinePerformanceCounters.isEnabled()) {
            for (int i = 0; i < CACHE.size(); i++) {
                HbmMachinePerformanceCounters.tileCacheInvalidation();
            }
        }
        CACHE.clear();
    }

    public static int size() {
        return CACHE.size();
    }

    private static boolean isLoadedBlock(Level level, BlockPos pos) {
        return com.hbm.ntm.util.HbmRegistryUtil.isBlockLoaded(level, pos);
    }

    private record Key(ServerLevel level, BlockPos pos) {
        private Key {
            pos = pos.immutable();
        }
    }

    public static final class Entry {
        private EnumMap<Direction, WeakReference<LazyOptional<IEnergyStorage>>> energyViews;
        private final WeakReference<BlockEntity> blockEntity;
        private final boolean nullEntry;
        private final long expiresOn;

        private Entry(BlockEntity blockEntity, long expiresOn) {
            this.blockEntity = blockEntity == null ? null : new WeakReference<>(blockEntity);
            this.nullEntry = blockEntity == null;
            this.expiresOn = expiresOn;
        }

        private boolean hasExpired(Level level, long gameTime) {
            if (gameTime >= expiresOn) {
                return true;
            }
            BlockEntity current = blockEntity();
            if (nullEntry) {
                return false;
            }
            if (current == null || current.isRemoved() || current.getLevel() != level) {
                return true;
            }
            return current instanceof LoadedTile loadedTile && !loadedTile.isLoaded();
        }

        /** Keep capability lifetime bounded by both the original weak tile entry and Forge invalidation. */
        public IEnergyStorage energyView(Direction side) {
            BlockEntity target = blockEntity();
            if (target == null || target.isRemoved()) {
                return null;
            }
            if (energyViews == null) {
                energyViews = new EnumMap<>(Direction.class);
            }
            var reference = energyViews.get(side);
            LazyOptional<IEnergyStorage> view = reference == null ? null : reference.get();
            if (view == null || !view.isPresent()) {
                view = target.getCapability(ForgeCapabilities.ENERGY, side);
                if (view.isPresent()) {
                    energyViews.put(side, new WeakReference<>(view));
                }
            }
            return view.orElse(null);
        }

        public BlockEntity blockEntity() {
            return blockEntity == null ? null : blockEntity.get();
        }
    }
}
