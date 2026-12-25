package com.hbm.ntm.client;

import net.minecraft.core.BlockPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

public final class ClientGeometryInvalidationBridge {
    private ClientGeometryInvalidationBridge() {
    }

    public static void schedule(BlockPos pos) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                com.hbm.ntm.client.render.HbmClientGeometryInvalidation.schedule(pos));
    }

    public static void scheduleWithNeighbors(BlockPos pos) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                com.hbm.ntm.client.render.HbmClientGeometryInvalidation.scheduleWithNeighbors(pos));
    }

    /** Includes the face-plane diagonals read by legacy CTContext. */
    public static void scheduleNeighborhood(BlockPos center) {
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, -1, -1), center.offset(1, 1, 1))) {
            schedule(pos);
        }
    }
}
