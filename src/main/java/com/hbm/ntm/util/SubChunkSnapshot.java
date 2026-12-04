package com.hbm.ntm.util;

import net.minecraft.world.level.Level;

/** Package-specific snapshot identity and factory backed by the shared read-only view. */
@Deprecated(forRemoval = false)
public final class SubChunkSnapshot extends com.hbm.ntm.util.LegacySubChunkSnapshotFacade {
    public static final SubChunkSnapshot EMPTY = new SubChunkSnapshot(com.hbm.ntm.world.SubChunkSnapshot.EMPTY);

    private SubChunkSnapshot(com.hbm.ntm.world.SubChunkSnapshot delegate) {
        super(delegate);
    }

    public static SubChunkSnapshot getSnapshot(Level level, SubChunkKey key, boolean allowGeneration) {
        level.getChunkSource();
        com.hbm.ntm.world.SubChunkSnapshot snapshot =
                com.hbm.ntm.world.SubChunkSnapshot.getSnapshotLegacy(level, key.modern(), allowGeneration);
        return snapshot == com.hbm.ntm.world.SubChunkSnapshot.EMPTY ? EMPTY : new SubChunkSnapshot(snapshot);
    }

}
