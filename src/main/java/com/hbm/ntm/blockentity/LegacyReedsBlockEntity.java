package com.hbm.ntm.blockentity;

import com.hbm.ntm.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** Renderer-only carrier for the legacy multi-layer water reeds visual. */
public final class LegacyReedsBlockEntity extends BlockEntity {
    public LegacyReedsBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.LEGACY_REEDS.get(), pos, state);
    }

    public int waterDepth() {
        int depth = 0;
        if (level != null) {
            BlockPos.MutableBlockPos cursor = worldPosition.mutable().move(0, -1, 0);
            while (!level.isOutsideBuildHeight(cursor) && level.getBlockState(cursor).is(Blocks.WATER)) {
                depth++;
                cursor.move(0, -1, 0);
            }
        }
        return depth;
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition.getX(), worldPosition.getY() - waterDepth(), worldPosition.getZ(),
                worldPosition.getX() + 1.0D, worldPosition.getY() + 1.0D, worldPosition.getZ() + 1.0D);
    }
}
