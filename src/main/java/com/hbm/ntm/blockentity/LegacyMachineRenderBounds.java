package com.hbm.ntm.blockentity;

import com.hbm.ntm.block.LegacyVisibleMultiblockMachineBlock;
import com.hbm.ntm.block.LegacyMachineDefinition;
import java.util.function.Function;
import java.util.function.Supplier;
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
        return visibleMultiblockOrGet(blockEntity, () -> fallback);
    }

    // Forge's fallback can resolve a collision shape and build a second layout. Only
    // ask for it when there is no machine definition to provide the actual bounds.
    public static AABB visibleMultiblockOrGet(BlockEntity blockEntity, Supplier<AABB> fallback) {
        BlockState state = blockEntity.getBlockState();
        if (state.getBlock() instanceof LegacyVisibleMultiblockMachineBlock block) {
            return block.definition().renderBoundingBox(state, blockEntity.getBlockPos());
        }
        return fallback.get();
    }

    // Forge asks for bounds before dispatch. Restrict reuse to the same client BER pass,
    // never a chunk worker, another view, a server query or even the next frame of this tick.
    private static final ThreadLocal<Object> ACTIVE_PASS = new ThreadLocal<>();

    public static void beginBlockEntityPass() {
        ACTIVE_PASS.set(new Object());
    }

    public static void endBlockEntityPass() {
        ACTIVE_PASS.set(null);
    }

    public static final class PassCache {
        private Object pass;
        private AABB bounds;

        static Object activePass(BlockEntity owner) {
            return owner.getLevel() != null && owner.getLevel().isClientSide ? ACTIVE_PASS.get() : null;
        }

        AABB currentBounds(BlockEntity owner) {
            return pass != null && pass == activePass(owner) ? bounds : null;
        }

        public <T extends BlockEntity> AABB get(T owner, Function<T, AABB> compute) {
            Object current = activePass(owner);
            if (current == null) {
                return compute.apply(owner);
            }
            if (pass != current) {
                bounds = compute.apply(owner);
                pass = current;
            }
            return bounds;
        }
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
