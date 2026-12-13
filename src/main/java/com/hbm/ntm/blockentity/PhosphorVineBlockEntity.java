package com.hbm.ntm.blockentity;

import com.hbm.ntm.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Renderer-only carrier for the legacy two-pass phosphor-vine visual. */
public final class PhosphorVineBlockEntity extends BlockEntity {
    private final AABB renderBounds;

    public PhosphorVineBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PHOSPHOR_VINE.get(), pos, state);
        renderBounds = new AABB(worldPosition);
    }

    @Override
    public AABB getRenderBoundingBox() {
        // Forge falls back to infinite bounds for a block with an empty collision shape.
        return renderBounds;
    }
}
