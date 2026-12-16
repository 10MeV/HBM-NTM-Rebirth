package com.hbm.ntm.blockentity;

import com.hbm.ntm.block.HorizontalMachineBlock;
import com.hbm.ntm.block.ICFReactorBlock;
import com.hbm.ntm.multiblock.LegacyMultiblockLayout;
import com.hbm.ntm.multiblock.LegacyProxyMode;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.util.HbmRegistryUtil;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public class ICFStructCoreBlockEntity extends BlockEntity {
    public static final int PREVIEW_LENGTH_MIN = -8;
    public static final int PREVIEW_LENGTH_MAX = 8;
    public static final int PREVIEW_WIDTH_MIN = -2;
    public static final int PREVIEW_WIDTH_MAX = 2;
    public static final int PREVIEW_HEIGHT = 6;
    public static final int PREVIEW_META_SCAFFOLD = 0;
    public static final int PREVIEW_META_VESSEL_WELDED = 2;
    public static final int PREVIEW_META_STRUCTURE_BOLTED = 4;

    public ICFStructCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ICF_STRUCT_CORE.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ICFStructCoreBlockEntity blockEntity) {
        if (level.isClientSide || level.getGameTime() % 20L != 0L || blockEntity.isRemoved()
                || !HbmRegistryUtil.isBlockLoaded(level, pos) || level.getBlockEntity(pos) != blockEntity
                || !state.hasProperty(HorizontalMachineBlock.FACING)) {
            return;
        }
        Direction facing = state.getValue(HorizontalMachineBlock.FACING);
        ICFReactorBlock reactor = (ICFReactorBlock) ModBlocks.ICF.get();
        BlockState coreState = reactor.defaultBlockState().setValue(HorizontalMachineBlock.FACING, facing);
        LegacyMultiblockLayout layout = reactor.getMultiblockLayout(coreState, level, pos);
        for (BlockPos offset : layout.offsets()) {
            if (offset.equals(BlockPos.ZERO)) continue;
            BlockPos target = pos.offset(offset);
            if (!HbmRegistryUtil.isBlockLoaded(level, target)
                    || !level.getBlockState(target).is(requiredComponent(offset, facing))) {
                return;
            }
        }

        // Match TileEntityICFStruct's safeRem scope, including the initial core replacement.
        // Do not let a neighbor callback clear our partial layout before we can restore its parts.
        MultiblockHelper.withClearing(level, pos, () -> {
            if (!level.setBlock(pos, coreState, Block.UPDATE_ALL)
                    || !(level.getBlockEntity(pos) instanceof ICFReactorBlockEntity core)) {
                return;
            }
            boolean filled = MultiblockHelper.fillOffsetsWithLegacySourceOverwrite(level, pos, layout.offsets(),
                    offset -> reactor.getMultiblockDummyState(coreState, offset),
                    layout::proxyMode, layout::isLegacyExtraOffset, offset -> {
                        BlockPos target = pos.offset(offset);
                        return !core.isRemoved() && HbmRegistryUtil.isBlockLoaded(level, target)
                                && level.getBlockState(target).is(requiredComponent(offset, facing));
                    });
            if (filled && !core.isRemoved() && MultiblockHelper.isLayoutComplete(level, pos, layout)) {
                return;
            }
            // All three processed ICF components are plain blocks. Only restore owned dummies.
            for (BlockPos offset : layout.offsets()) {
                if (offset.equals(BlockPos.ZERO)) continue;
                BlockPos target = pos.offset(offset);
                if (HbmRegistryUtil.isBlockLoaded(level, target)
                        && level.getBlockEntity(target) instanceof MultiblockDummyBlockEntity dummy
                        && pos.equals(dummy.getCorePos())) {
                    level.setBlock(target, requiredComponent(offset, facing).defaultBlockState(), Block.UPDATE_ALL);
                }
            }
            if (HbmRegistryUtil.isBlockLoaded(level, pos) && level.getBlockEntity(pos) == core) {
                level.setBlock(pos, state, Block.UPDATE_ALL);
            }
        });
    }

    private static Block requiredComponent(BlockPos offset, Direction facing) {
        Direction rot = facing.getClockWise();
        int width = offset.getX() * facing.getStepX() + offset.getZ() * facing.getStepZ();
        int length = offset.getX() * rot.getStepX() + offset.getZ() * rot.getStepZ();
        return switch (legacyPreviewComponent(width, offset.getY(), length)) {
            case PREVIEW_META_SCAFFOLD -> ModBlocks.ICF_COMPONENT_SCAFFOLD.get();
            case PREVIEW_META_VESSEL_WELDED -> ModBlocks.ICF_COMPONENT_VESSEL_WELDED.get();
            case PREVIEW_META_STRUCTURE_BOLTED -> ModBlocks.ICF_COMPONENT_STRUCTURE_BOLTED.get();
            default -> throw new IllegalStateException("ICF layout outside the preview at " + offset);
        };
    }

    public static LegacyMultiblockLayout icfLayout(Direction facing) {
        Direction rot = facing.getClockWise();
        return LegacyMultiblockLayout.ofLegacyXrChecked(new int[] { 5, 0, 1, 1, 8, 8 }, facing)
                .withLegacyXrCheckedFill(new int[] { 1, 1, -1, 2, 8, 8 }, facing, new BlockPos(0, 3, 0))
                .withLegacyXrCheckedFill(new int[] { 1, 1, 2, -1, 8, 8 }, facing, new BlockPos(0, 3, 0))
                .withExtraProxyOffsets(List.of(
                        new BlockPos(0, 5, 0),
                        new BlockPos(facing.getStepX() * 2 + rot.getStepX() * 6, 3,
                                facing.getStepZ() * 2 + rot.getStepZ() * 6),
                        new BlockPos(facing.getStepX() * 2 - rot.getStepX() * 6, 3,
                                facing.getStepZ() * 2 - rot.getStepZ() * 6),
                        new BlockPos(-facing.getStepX() * 2 + rot.getStepX() * 6, 3,
                                -facing.getStepZ() * 2 + rot.getStepZ() * 6),
                        new BlockPos(-facing.getStepX() * 2 - rot.getStepX() * 6, 3,
                                -facing.getStepZ() * 2 - rot.getStepZ() * 6)),
                        LegacyProxyMode.combo(true, false, true));
    }

    @Override
    public AABB getRenderBoundingBox() {
        return previewRenderBoundingBox(worldPosition, getBlockState().hasProperty(HorizontalMachineBlock.FACING)
                ? getBlockState().getValue(HorizontalMachineBlock.FACING)
                : Direction.NORTH);
    }

    public static int legacyPreviewComponent(int widthwiseOffset, int y, int lengthwiseOffset) {
        if (lengthwiseOffset < PREVIEW_LENGTH_MIN || lengthwiseOffset > PREVIEW_LENGTH_MAX
                || widthwiseOffset < PREVIEW_WIDTH_MIN || widthwiseOffset > PREVIEW_WIDTH_MAX
                || y < 0 || y >= PREVIEW_HEIGHT) {
            return -1;
        }
        if (y == 0) {
            if (widthwiseOffset == 1 || widthwiseOffset == -1
                    || (widthwiseOffset == 0 && lengthwiseOffset != 0)) {
                return PREVIEW_META_SCAFFOLD;
            }
            return -1;
        }
        if (widthwiseOffset == 0 && y == 3) {
            return PREVIEW_META_VESSEL_WELDED;
        }
        int structureBlock = Math.abs(lengthwiseOffset) <= 2
                ? PREVIEW_META_VESSEL_WELDED
                : PREVIEW_META_STRUCTURE_BOLTED;
        return switch (y) {
            case 1, 5 -> Math.abs(widthwiseOffset) <= 1 ? structureBlock : -1;
            case 2, 4 -> structureBlock;
            case 3 -> widthwiseOffset != 0 ? structureBlock : -1;
            default -> -1;
        };
    }

    public static AABB previewRenderBoundingBox(BlockPos corePos, Direction facing) {
        // The widest and longest layers reach both extrema of the preview.
        int x = facing.getAxis() == Direction.Axis.X ? PREVIEW_WIDTH_MAX : PREVIEW_LENGTH_MAX;
        int z = facing.getAxis() == Direction.Axis.Z ? PREVIEW_WIDTH_MAX : PREVIEW_LENGTH_MAX;
        return new AABB(corePos.offset(-x, 0, -z), corePos.offset(x + 1, PREVIEW_HEIGHT, z + 1));
    }
}
