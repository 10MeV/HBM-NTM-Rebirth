package com.hbm.ntm.blockentity;

import com.hbm.ntm.config.HbmClientConfig;
import com.hbm.ntm.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;

/** Renderer-only carrier for the legacy multi-layer water reeds visual. */
public final class LegacyReedsBlockEntity extends BlockEntity {
    private final LegacyMachineRenderBounds.PassCache renderBounds = new LegacyMachineRenderBounds.PassCache();
    private final AABB top;
    // Only the rendering thread fills these, and only inside the active BER pass.
    private BlockState[] waterStates;
    private AABB column;
    private BlockPos.MutableBlockPos scanPos;

    public LegacyReedsBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.LEGACY_REEDS.get(), pos, state);
        top = new AABB(worldPosition);
    }

    public int waterDepth() {
        return level == null ? 0 : waterDepth(worldPosition.getY() - level.getMinBuildHeight(), false);
    }

    /** Section compilation only needs to inspect down to the first cell across the border.
     * Changes there also dirty the upper section. A deeper change cannot change membership. */
    public boolean crossesSection() {
        int toNextSection = (worldPosition.getY() & 15) + 1;
        return level != null && worldPosition.getY() - toNextSection >= level.getMinBuildHeight()
                && waterDepth(toNextSection, false) == toNextSection;
    }

    private int waterDepth(int limit, boolean capture) {
        // A vertical column lies in one chunk. Never request or load a missing chunk on a worker.
        LevelChunk chunk = level.getChunkSource().getChunkNow(worldPosition.getX() >> 4, worldPosition.getZ() >> 4);
        if (chunk == null) {
            return 0;
        }
        if (capture && scanPos == null) {
            scanPos = worldPosition.mutable();
        }
        BlockPos.MutableBlockPos cursor = capture ? scanPos.set(worldPosition) : worldPosition.mutable();
        int depth = 0;
        while (depth < limit) {
            BlockState state = chunk.getBlockState(cursor.move(0, -1, 0));
            if (!state.is(Blocks.WATER)) {
                break;
            }
            if (capture) {
                if (waterStates == null) {
                    waterStates = new BlockState[4];
                } else if (depth == waterStates.length) {
                    waterStates = java.util.Arrays.copyOf(waterStates, depth * 2);
                }
                waterStates[depth] = state;
            }
            depth++;
        }
        return depth;
    }

    @Override
    public AABB getRenderBoundingBox() {
        return renderBounds.get(this, LegacyReedsBlockEntity::computeRenderBounds);
    }

    private AABB computeRenderBounds() {
        if (level == null || level.isClientSide && !HbmClientConfig.renderReeds()) {
            return top;
        }
        if (LegacyMachineRenderBounds.PassCache.activePass(this) == null) {
            int depth = waterDepth();
            return depth == 0 ? top : top.expandTowards(0, -depth, 0);
        }
        int depth = waterDepth(worldPosition.getY() - level.getMinBuildHeight(), true);
        if (depth == 0) {
            return top;
        }
        if (column == null || column.minY != top.minY - depth || column.maxY != top.maxY
                || column.minX != top.minX || column.minZ != top.minZ) {
            column = top.expandTowards(0, -depth, 0);
        }
        return column;
    }

    /** Use the actual flowing/source state read for this layer. Lighting itself is always live. */
    public BlockState waterStateForLight(BlockPos pos) {
        if (column != null && renderBounds.currentBounds(this) == column
                && pos.getX() == worldPosition.getX() && pos.getZ() == worldPosition.getZ()
                && pos.getY() >= column.minY && pos.getY() < worldPosition.getY()) {
            return waterStates[worldPosition.getY() - pos.getY() - 1];
        }
        return level.getBlockState(pos);
    }
}
