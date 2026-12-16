package com.hbm.ntm.blockentity;

import com.hbm.ntm.block.HorizontalMachineBlock;
import com.hbm.ntm.block.WatzEndBlock;
import com.hbm.ntm.block.WatzReactorBlock;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.util.HbmRegistryUtil;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public class WatzStructCoreBlockEntity extends BlockEntity {
    public WatzStructCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.WATZ_STRUCT_CORE.get(), pos, state);
    }

    private AABB cachedRenderBounds;

    @Override
    public AABB getRenderBoundingBox() {
        if (cachedRenderBounds == null) {
            cachedRenderBounds = new AABB(worldPosition.offset(-3, 0, -3), worldPosition.offset(4, 3, 4));
        }
        return cachedRenderBounds;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, WatzStructCoreBlockEntity blockEntity) {
        if (level.isClientSide || level.getGameTime() % 20L != 0L || blockEntity.isRemoved()
                || !HbmRegistryUtil.isBlockLoaded(level, pos) || level.getBlockEntity(pos) != blockEntity) {
            return;
        }

        // The first two legacy checks stay in the core's chunk. A lone preview stops here.
        if (!level.getBlockState(pos.above()).is(ModBlocks.WATZ_COOLER.get())
                || !level.getBlockState(pos.above(2)).is(ModBlocks.WATZ_COOLER.get())) return;

        WatzReactorBlock reactor = (WatzReactorBlock) ModBlocks.WATZ.get();
        BlockState coreState = reactor.defaultBlockState().setValue(HorizontalMachineBlock.FACING, Direction.NORTH);
        var layout = reactor.getMultiblockLayout(coreState, level, pos);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (BlockPos offset : layout.offsets()) {
            if (offset.equals(BlockPos.ZERO)) continue;
            cursor.setWithOffset(pos, offset);
            if (!HbmRegistryUtil.isBlockLoaded(level, cursor)
                    || !matchesComponent(level.getBlockState(cursor), offset)) return;
        }

        // TileEntityWatzStruct guards both the core and its fill with BlockDummyable.safeRem.
        // Keep ordinary removal from clearing partial work before we can restore its materials.
        MultiblockHelper.withClearing(level, pos, () -> {
            // Only a complete structure needs exact states for the rollback. Capture them
            // before the first world mutation can trigger a neighbor callback.
            Map<BlockPos, BlockState> materials = new LinkedHashMap<>();
            for (BlockPos offset : layout.offsets()) {
                if (!offset.equals(BlockPos.ZERO)) {
                    materials.put(offset, level.getBlockState(cursor.setWithOffset(pos, offset)));
                }
            }
            if (!level.setBlock(pos, coreState, Block.UPDATE_ALL)
                    || !(level.getBlockEntity(pos) instanceof WatzReactorBlockEntity core)) {
                return;
            }
            boolean filled = MultiblockHelper.fillOffsetsWithLegacySourceOverwrite(level, pos, layout.offsets(),
                    offset -> reactor.getMultiblockDummyState(coreState, offset),
                    layout::proxyMode, layout::isLegacyExtraOffset, offset -> {
                        BlockPos target = pos.offset(offset);
                        return !core.isRemoved() && HbmRegistryUtil.isBlockLoaded(level, target)
                                && level.getBlockState(target) == materials.get(offset);
                    });
            if (filled && !core.isRemoved() && MultiblockHelper.isLayoutComplete(level, pos, layout)) return;

            // Restore only cells still owned by this attempt. Foreign replacements stay untouched.
            materials.forEach((offset, material) -> {
                BlockPos target = pos.offset(offset);
                if (HbmRegistryUtil.isBlockLoaded(level, target)
                        && level.getBlockEntity(target) instanceof MultiblockDummyBlockEntity dummy
                        && pos.equals(dummy.getCorePos())) {
                    level.setBlock(target, material, Block.UPDATE_ALL);
                }
            });
            if (HbmRegistryUtil.isBlockLoaded(level, pos) && level.getBlockEntity(pos) == core) {
                level.setBlock(pos, state, Block.UPDATE_ALL);
            }
        });
    }

    private static boolean matchesComponent(BlockState state, BlockPos offset) {
        int x = Math.abs(offset.getX());
        int z = Math.abs(offset.getZ());
        // Within the registered 37-cell layer, the perimeter consists of the four outer faces and corners.
        if (x == 3 || z == 3 || (x == 2 && z == 2)) {
            return state.is(ModBlocks.WATZ_END.get()) && state.getValue(WatzEndBlock.RIVETED);
        }
        if ((x == 0 && z == 0) || x + z == 3) {
            return state.is(ModBlocks.WATZ_COOLER.get());
        }
        return state.is(ModBlocks.WATZ_ELEMENT.get());
    }
}
