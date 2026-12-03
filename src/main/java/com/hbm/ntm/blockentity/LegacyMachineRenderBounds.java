package com.hbm.ntm.blockentity;

import com.hbm.ntm.block.LegacyVisibleMultiblockMachineBlock;
import com.hbm.ntm.block.LegacyMachineDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public final class LegacyMachineRenderBounds {
    public static final AABB INFINITE_EXTENT_AABB = new AABB(
            Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY,
            Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY);

    private LegacyMachineRenderBounds() {
    }

    public static AABB visibleMultiblockOr(BlockEntity blockEntity, AABB fallback) {
        BlockState state = blockEntity.getBlockState();
        if (state.getBlock() instanceof LegacyVisibleMultiblockMachineBlock block) {
            return block.definition().renderBoundingBox(state, blockEntity.getBlockPos());
        }
        return fallback;
    }

    /** Entity-owned cache for explicitly fixed geometry, never for arbitrary callbacks. */
    public static final class Cache {
        private volatile Entry entry;

        public AABB visibleMultiblockOr(BlockEntity blockEntity, AABB fallback) {
            BlockState state = blockEntity.getBlockState();
            if (state.getBlock() instanceof LegacyVisibleMultiblockMachineBlock block) {
                LegacyMachineDefinition definition = block.definition();
                BlockPos pos = blockEntity.getBlockPos();
                if (definition.renderBoundingBoxFactory() instanceof LegacyMachineDefinition.FixedRenderBounds fixed
                        && pos != null && pos.getClass() == BlockPos.class) {
                    int x = pos.getX(), y = pos.getY(), z = pos.getZ();
                    Entry cached = entry;
                    if (cached != null && cached.factory() == fixed
                            && cached.x() == x && cached.y() == y && cached.z() == z) {
                        return cached.bounds();
                    }
                    AABB bounds = fixed.apply(pos);
                    entry = new Entry(fixed, x, y, z, bounds);
                    return bounds;
                }
                return definition.renderBoundingBox(state, pos);
            }
            return fallback;
        }

        private record Entry(LegacyMachineDefinition.FixedRenderBounds factory,
                int x, int y, int z, AABB bounds) {
        }
    }
}
