package com.hbm.ntm.room;

import com.hbm.ntm.cleanroom.CleanroomState;
import com.hbm.ntm.world.saveddata.WorldSavedDataHelper;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.HashMap;
import java.util.Map;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;

/** Dimension-local air inventory. No topology, power payment or processing permission is serialized. */
final class CleanroomSavedData extends SavedData {
    private static final String ID = "hbm_ntm_rebirth_cleanrooms";
    // CleanroomState has identity equality. Shared providers serialize just one volume of air.
    record Air(CleanroomState state, int volume) {}
    // A bounded prefetch hint only. All cells are read again from loaded chunks.
    private final Map<CleanroomState, long[]> hints = new java.util.WeakHashMap<>();
    private final Long2ObjectMap<Air> roots = new Long2ObjectOpenHashMap<>();
    private final Long2ObjectMap<LongSet> pendingByChunk = new Long2ObjectOpenHashMap<>();
    private final LongSupplier clock;

    static CleanroomSavedData get(ServerLevel level) {
        return WorldSavedDataHelper.get(level, ID, tag -> load(tag, level::getGameTime),
                () -> new CleanroomSavedData(level::getGameTime));
    }

    private CleanroomSavedData(LongSupplier clock) { this.clock = clock; }

    private static CleanroomSavedData load(CompoundTag tag, LongSupplier clock) {
        var data = new CleanroomSavedData(clock);
        for (Tag raw : tag.getList("Rooms", Tag.TAG_COMPOUND)) {
            var entry = (CompoundTag) raw;
            int volume = entry.getInt("Volume");
            double fraction = entry.getDouble("Fraction");
            if (volume <= 0 || volume > SealedRoomManager.DEFAULT_MAX_NODES || !Double.isFinite(fraction)
                    || fraction < 0 || fraction > 1 || !entry.contains("Fraction", Tag.TAG_DOUBLE)) continue;
            var air = new Air(new CleanroomState(fraction, 0, false), volume);
            air.state().markSaved(fraction);
            long[] tiles = entry.getLongArray("Tiles");
            if (tiles.length > 0 && tiles.length <= 1024) data.hints.put(air.state(), tiles);
            for (long root : entry.getLongArray("Providers")) {
                if (data.roots.putIfAbsent(root, air) != null) continue;
                long chunk = ChunkPos.asLong(BlockPos.of(root));
                data.pendingByChunk.computeIfAbsent(chunk, unused -> new LongOpenHashSet()).add(root);
            }
        }
        return data;
    }

    // Evaluate passive losses at the actual world save, even for rooms with no powered units.
    // Keep untouched, unloaded rooms in the output without loading any of their chunks.
    @Override public boolean isDirty() {
        if (super.isDirty()) return true;
        // This method runs at a world save, not per game tick. Stable rooms need no disk write.
        long now = clock.getAsLong();
        for (Air air : roots.values()) {
            var state = air.state();
            if (state.concentration(now) != state.savedFraction()) return true;
        }
        return false;
    }

    @Override public CompoundTag save(CompoundTag tag) {
        Map<Air, LongArrayList> groups = new HashMap<>();
        for (var entry : roots.long2ObjectEntrySet())
            groups.computeIfAbsent(entry.getValue(), unused -> new LongArrayList()).add(entry.getLongKey());
        long now = clock.getAsLong();
        var list = new ListTag();
        groups.forEach((air, providers) -> {
            var entry = new CompoundTag();
            double fraction = air.state().concentration(now);
            entry.putDouble("Fraction", fraction);
            air.state().markSaved(fraction);
            entry.putInt("Volume", air.volume());
            entry.putLongArray("Providers", providers.toLongArray());
            long[] tiles = hints.get(air.state());
            if (tiles != null) entry.putLongArray("Tiles", tiles);
            list.add(entry);
        });
        tag.put("Rooms", list);
        return tag;
    }

    boolean hasPending() { return !pendingByChunk.isEmpty(); }

    Air pending(BlockPos root) {
        var waiting = pendingByChunk.get(ChunkPos.asLong(root));
        return waiting != null && waiting.contains(root.asLong()) ? roots.get(root.asLong()) : null;
    }

    void prefetch(BlockPos root, LongArrayList requested) {
        var air = roots.get(root.asLong());
        if (air == null) return;
        long[] tiles = hints.get(air.state());
        if (tiles == null) return;
        var origin = BlockPos.of(SealedRoomWork.tile(root));
        for (long key : tiles) {
            var pos = BlockPos.of(key);
            if (pos.distManhattan(origin) <= 3 * (SealedRoomManager.DEFAULT_RADIUS / 4 + 1)
                    && !pos.equals(origin)) requested.add(key);
        }
    }

    void rememberTiles(CleanroomState state, LongSet tiles) {
        if (!hints.containsKey(state) && tiles.size() <= 1024) hints.put(state, tiles.toLongArray());
    }

    void bind(BlockPos root, CleanroomState state, int volume) {
        if (volume <= 0) { remove(root); return; }
        roots.put(root.asLong(), new Air(state, volume));
        setDirty();
    }

    void remove(BlockPos root) {
        if (roots.remove(root.asLong()) == null) return;
        long key = ChunkPos.asLong(root);
        var waiting = pendingByChunk.get(key);
        if (waiting != null && waiting.remove(root.asLong()) && waiting.isEmpty()) pendingByChunk.remove(key);
        setDirty();
    }

    /** Only the first successful proof may claim the saved atmosphere. Root registration order
     * does not matter. Roots on the far side of a new partition keep their own pending shares. */
    Long2ObjectMap<Air> restore(LongSet chunks, SealedRoomScan scan, Predicate<BlockPos> installed) {
        var recovered = new Long2ObjectOpenHashMap<Air>();
        for (long chunk : chunks) {
            var waiting = pendingByChunk.get(chunk);
            if (waiting == null) continue;
            for (var it = waiting.iterator(); it.hasNext();) {
                long key = it.nextLong();
                BlockPos pos = BlockPos.of(key);
                if (!scan.contains(pos)) continue;
                it.remove();
                var air = roots.remove(key);
                setDirty();
                if (installed.test(pos)) recovered.put(key, air);
            }
            if (waiting.isEmpty()) pendingByChunk.remove(chunk);
        }
        return recovered;
    }
}
