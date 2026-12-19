package com.hbm.ntm.network;

import com.hbm.ntm.api.tile.LoadedTile;
import com.hbm.ntm.block.HbmFluidNodeBlock;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidConnector;
import com.hbm.ntm.fluid.HbmFluidUser;
import com.hbm.ntm.fluid.HbmFluidUtil;
import com.hbm.ntm.util.HbmMachinePerformanceCounters;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.lang.ref.WeakReference;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;

public final class LoadedTileAccessCache {
    public static final int NULL_CACHE_TICKS = 20;
    public static final int NONNULL_CACHE_TICKS = 60;

    // Keep the world identity separate from the packed block coordinate. A hot
    // port can look up the same tile without allocating a composite key or pos.
    private static final Map<ServerLevel, Long2ObjectOpenHashMap<Entry>> CACHE = new IdentityHashMap<>();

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

    public static Entry lookupFluidTarget(ServerLevel level, BlockPos pos) {
        return lookup(level, pos, true);
    }

    public static Entry lookupFluidTarget(ServerLevel level, int x, int y, int z) {
        return lookup(level, x, y, z, true);
    }

    private static Entry lookup(ServerLevel level, BlockPos pos, boolean checkNewTarget) {
        return pos == null ? null : lookup(level, pos.getX(), pos.getY(), pos.getZ(), checkNewTarget);
    }

    private static Entry lookup(ServerLevel level, int x, int y, int z, boolean checkNewTarget) {
        if (level == null || level.isOutsideBuildHeight(y)) {
            return null;
        }
        LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
        if (chunk == null) {
            return null;
        }
        long gameTime = level.getGameTime();
        long key = BlockPos.asLong(x, y, z);
        var tiles = CACHE.get(level);
        if (tiles == null) {
            tiles = new Long2ObjectOpenHashMap<>();
            CACHE.put(level, tiles);
        }
        Entry entry = tiles.get(key);
        // Non-player placement may not fire Forge's place event. Do not let an old air
        // entry swallow the first output of a transient generator after a machine appears.
        if (entry != null && !entry.hasExpired(level, gameTime)
                && !(checkNewTarget && entry.nullEntry && chunk.getBlockState(entry.pos).hasBlockEntity())) {
            HbmMachinePerformanceCounters.tileCacheHit();
            return entry;
        }
        HbmMachinePerformanceCounters.tileCacheMiss();
        BlockPos pos = entry == null ? new BlockPos(x, y, z) : entry.pos;
        BlockEntity blockEntity = chunk.getBlockEntity(pos);
        entry = new Entry(pos, blockEntity, gameTime + (blockEntity == null ? NULL_CACHE_TICKS : NONNULL_CACHE_TICKS));
        tiles.put(key, entry);
        return entry;
    }

    public static void invalidate(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel serverLevel) || pos == null) {
            return;
        }
        var tiles = CACHE.get(serverLevel);
        if (tiles != null && !level.isOutsideBuildHeight(pos) && tiles.remove(pos.asLong()) != null) {
            HbmMachinePerformanceCounters.tileCacheInvalidation();
        }
    }

    public static void clearLevel(Level level) {
        var tiles = CACHE.remove(level);
        if (tiles != null && HbmMachinePerformanceCounters.isEnabled()) {
            for (int i = tiles.size(); i > 0; --i) {
                HbmMachinePerformanceCounters.tileCacheInvalidation();
            }
        }
    }

    public static void clearAll() {
        if (HbmMachinePerformanceCounters.isEnabled()) {
            for (int i = size(); i > 0; --i) {
                HbmMachinePerformanceCounters.tileCacheInvalidation();
            }
        }
        CACHE.clear();
    }

    public static int size() {
        int count = 0;
        for (var tiles : CACHE.values()) {
            count += tiles.size();
        }
        return count;
    }

    private static boolean isLoadedBlock(Level level, BlockPos pos) {
        return com.hbm.ntm.util.HbmRegistryUtil.isBlockLoaded(level, pos);
    }

    public static final class Entry {
        private final BlockPos pos;
        private EnumMap<Direction, WeakReference<LazyOptional<IEnergyStorage>>> energyViews;
        private EnumMap<Direction, FluidFace> fluidViews;
        private final WeakReference<BlockEntity> blockEntity;
        private final boolean nullEntry;
        private final boolean checksLoaded;
        private final long expiresOn;

        private Entry(BlockPos pos, BlockEntity blockEntity, long expiresOn) {
            this.pos = pos;
            this.blockEntity = blockEntity == null ? null : new WeakReference<>(blockEntity);
            this.nullEntry = blockEntity == null;
            this.checksLoaded = blockEntity instanceof LoadedTile;
            this.expiresOn = expiresOn;
        }

        public BlockPos pos() {
            return pos;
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
            return checksLoaded && !((LoadedTile) current).isLoaded();
        }

        /** Keep capability lifetime bounded by both the original weak tile entry and Forge invalidation. */
        public IEnergyStorage energyView(Direction side) {
            return energyCapability(side).orElse(null);
        }

        /** Preserve the optional's lifetime across simulation callbacks as well as its resolved value. */
        public LazyOptional<IEnergyStorage> energyCapability(Direction side) {
            BlockEntity target = blockEntity();
            if (target == null || target.isRemoved()) {
                return LazyOptional.empty();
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
            return view;
        }

        /** A replaced duct may still have a visual subscription to remove on the first visit. */
        public FluidFace externalFluidFace(Direction side, FluidType subscription) {
            if (fluidViews == null) {
                return null;
            }
            FluidFace face = fluidViews.get(side);
            if (face == null) return null;
            if (subscription != null && face.unlinked != subscription) {
                BlockEntity tile = blockEntity();
                if (tile == null || HbmFluidUtil.hasRemoteVisualPortConnection(
                        tile.getLevel(), tile.getBlockPos(), subscription, side)) {
                    return null;
                }
                // Only a native connector can add a visual subscription. Replacing
                // this Forge-only tile also replaces the entry and its face cache.
                face.unlinked = subscription;
            }
            return face;
        }

        /** Only a plain Forge endpoint can bypass the native connector and receiver tests. */
        public static final class FluidFace extends WeakReference<LazyOptional<IFluidHandler>> {
            private FluidType unlinked;
            private FluidStack rejectedProbe;

            private FluidFace(LazyOptional<IFluidHandler> view) {
                super(view);
            }

            /** Remove before invoking callbacks. A nested offer needs its own stack. */
            public FluidStack takeProbe() {
                FluidStack probe = rejectedProbe;
                rejectedProbe = null;
                return probe;
            }

            /** Only a failed simulation may return its argument. Never cache a fill result. */
            public void returnRejectedProbe(FluidStack probe) {
                if (!probe.hasTag() && !probe.isEmpty()) rejectedProbe = probe;
            }
        }

        public LazyOptional<IFluidHandler> fluidView(Direction side) {
            BlockEntity target = blockEntity();
            if (target == null || target.isRemoved() || side == null) {
                return LazyOptional.empty();
            }
            var face = externalFluidFace(side, null);
            var cached = face == null ? null : face.get();
            if (cached != null && cached.isPresent()) {
                return cached;
            }
            var view = target.getCapability(ForgeCapabilities.FLUID_HANDLER, side);
            if (view.isPresent() && !(target instanceof HbmFluidConnector) && !(target instanceof HbmFluidUser)
                    && !(target.getBlockState().getBlock() instanceof HbmFluidNodeBlock)) {
                if (fluidViews == null) {
                    fluidViews = new EnumMap<>(Direction.class);
                }
                fluidViews.put(side, new FluidFace(view));
            }
            return view;
        }

        public BlockEntity blockEntity() {
            return blockEntity == null ? null : blockEntity.get();
        }
    }
}
