package com.hbm.ntm.room;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/** Room geometry is independent of oxygen, pressure and cleanroom processing. */
@FunctionalInterface
public interface RoomBoundaryPolicy {
    Cell classify(ServerLevel level, BlockPos pos, BlockState state);

    record Cell(boolean sealed, boolean airVolume, boolean contaminating) {
        public Cell(boolean sealed, boolean airVolume) { this(sealed, airVolume, false); }
        public static final Cell WALL = new Cell(true, false);
        public static final Cell AIR = new Cell(false, true);
        public static final Cell INTERIOR = new Cell(false, false);
        public static final Cell CONTAMINATING = new Cell(false, false, true);
    }
}
