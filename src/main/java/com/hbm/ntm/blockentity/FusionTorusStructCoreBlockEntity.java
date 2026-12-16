package com.hbm.ntm.blockentity;

import com.hbm.ntm.block.FusionMachineBlock;
import com.hbm.ntm.block.HorizontalMachineBlock;
import com.hbm.ntm.multiblock.LegacyMultiblockLayout;
import com.hbm.ntm.multiblock.LegacyProxyMode;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.util.HbmRegistryUtil;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;

public class FusionTorusStructCoreBlockEntity extends BlockEntity {
    public static final int LEGACY_LAYOUT_SIZE = 15;
    public static final int LEGACY_LAYOUT_HEIGHT = 5;
    public static final int LEGACY_LAYOUT_RADIUS = 7;

    private static final int[][][] LEGACY_LAYOUT = {
            {
                    {0,0,0,0,3,3,3,3,3,3,3,0,0,0,0},
                    {0,0,0,3,1,1,1,1,1,1,1,3,0,0,0},
                    {0,0,3,1,1,1,1,1,1,1,1,1,3,0,0},
                    {0,3,1,1,1,1,1,1,1,1,1,1,1,3,0},
                    {3,1,1,1,1,3,3,3,3,3,1,1,1,1,3},
                    {3,1,1,1,3,3,3,3,3,3,3,1,1,1,3},
                    {3,1,1,1,3,3,3,3,3,3,3,1,1,1,3},
                    {3,1,1,1,3,3,3,3,3,3,3,1,1,1,3},
                    {3,1,1,1,3,3,3,3,3,3,3,1,1,1,3},
                    {3,1,1,1,3,3,3,3,3,3,3,1,1,1,3},
                    {3,1,1,1,1,3,3,3,3,3,1,1,1,1,3},
                    {0,3,1,1,1,1,1,1,1,1,1,1,1,3,0},
                    {0,0,3,1,1,1,1,1,1,1,1,1,3,0,0},
                    {0,0,0,3,1,1,1,1,1,1,1,3,0,0,0},
                    {0,0,0,0,3,3,3,3,3,3,3,0,0,0,0}
            },
            {
                    {0,0,0,0,1,1,3,3,3,1,1,0,0,0,0},
                    {0,0,0,1,1,1,1,1,1,1,1,1,0,0,0},
                    {0,0,1,1,2,2,2,2,2,2,2,1,1,0,0},
                    {0,1,1,2,1,1,1,1,1,1,1,2,1,1,0},
                    {1,1,2,1,1,1,1,1,1,1,1,1,2,1,1},
                    {1,1,2,1,1,3,3,3,3,3,1,1,2,1,1},
                    {3,1,2,1,1,3,3,3,3,3,1,1,2,1,3},
                    {3,1,2,1,1,3,3,3,3,3,1,1,2,1,3},
                    {3,1,2,1,1,3,3,3,3,3,1,1,2,1,3},
                    {1,1,2,1,1,3,3,3,3,3,1,1,2,1,1},
                    {1,1,2,1,1,1,1,1,1,1,1,1,2,1,1},
                    {0,1,1,2,1,1,1,1,1,1,1,2,1,1,0},
                    {0,0,1,1,2,2,2,2,2,2,2,1,1,0,0},
                    {0,0,0,1,1,1,1,1,1,1,1,1,0,0,0},
                    {0,0,0,0,1,1,3,3,3,1,1,0,0,0,0}
            },
            {
                    {0,0,0,0,1,1,3,3,3,1,1,0,0,0,0},
                    {0,0,0,1,2,2,2,2,2,2,2,1,0,0,0},
                    {0,0,1,2,2,2,2,2,2,2,2,2,1,0,0},
                    {0,1,2,2,2,2,2,2,2,2,2,2,2,1,0},
                    {1,2,2,2,1,1,1,1,1,1,1,2,2,2,1},
                    {1,2,2,2,1,3,3,3,3,3,1,2,2,2,1},
                    {3,2,2,2,1,3,3,3,3,3,1,2,2,2,3},
                    {3,2,2,2,1,3,3,3,3,3,1,2,2,2,3},
                    {3,2,2,2,1,3,3,3,3,3,1,2,2,2,3},
                    {1,2,2,2,1,3,3,3,3,3,1,2,2,2,1},
                    {1,2,2,2,1,1,1,1,1,1,1,2,2,2,1},
                    {0,1,2,2,2,2,2,2,2,2,2,2,2,1,0},
                    {0,0,1,2,2,2,2,2,2,2,2,2,1,0,0},
                    {0,0,0,1,2,2,2,2,2,2,2,1,0,0,0},
                    {0,0,0,0,1,1,3,3,3,1,1,0,0,0,0}
            }
    };
    private static final List<BlockPos> EXTRA_PORTS = List.of(
            new BlockPos(0, 4, 0),
            new BlockPos(6, 0, 0), new BlockPos(6, 4, 0), new BlockPos(6, 0, 2),
            new BlockPos(6, 4, 2), new BlockPos(6, 0, -2), new BlockPos(6, 4, -2),
            new BlockPos(-6, 0, 0), new BlockPos(-6, 4, 0), new BlockPos(-6, 0, 2),
            new BlockPos(-6, 4, 2), new BlockPos(-6, 0, -2), new BlockPos(-6, 4, -2),
            new BlockPos(0, 0, 6), new BlockPos(0, 4, 6), new BlockPos(2, 0, 6),
            new BlockPos(2, 4, 6), new BlockPos(-2, 0, 6), new BlockPos(-2, 4, 6),
            new BlockPos(0, 0, -6), new BlockPos(0, 4, -6), new BlockPos(2, 0, -6),
            new BlockPos(2, 4, -6), new BlockPos(-2, 0, -6), new BlockPos(-2, 4, -6));

    private static final LegacyMultiblockLayout LAYOUT = LegacyMultiblockLayout.ofOffsets(structureOffsets())
            .withProxyOffsets(EXTRA_PORTS, LegacyProxyMode.fullCombo())
            .withLegacyExtraOffsets(EXTRA_PORTS);

    public FusionTorusStructCoreBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FUSION_TORUS_STRUCT_CORE.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state,
            FusionTorusStructCoreBlockEntity blockEntity) {
        if (level.isClientSide || level.getGameTime() % 20L != 0L || blockEntity.isRemoved()
                || !HbmRegistryUtil.isBlockLoaded(level, pos) || level.getBlockEntity(pos) != blockEntity) {
            return;
        }
        if (hasRequiredComponents(level, pos)) {
            assemble(level, pos, state);
        }
    }

    private static boolean hasRequiredComponents(Level level, BlockPos pos) {
        // The 15 x 15 footprint touches at most four chunks. Reuse them only during this read-only pass.
        int minChunkX = (pos.getX() - LEGACY_LAYOUT_RADIUS) >> 4;
        int minChunkZ = (pos.getZ() - LEGACY_LAYOUT_RADIUS) >> 4;
        LevelChunk[] chunks = new LevelChunk[4];
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (BlockPos offset : LAYOUT.offsets()) {
            if (offset.equals(BlockPos.ZERO)) {
                continue;
            }
            cursor.setWithOffset(pos, offset);
            int chunkX = cursor.getX() >> 4;
            int chunkZ = cursor.getZ() >> 4;
            int index = (chunkZ - minChunkZ) * 2 + chunkX - minChunkX;
            LevelChunk chunk = chunks[index];
            if (chunk == null) {
                chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (chunk == null) {
                    return false;
                }
                chunks[index] = chunk;
            }
            if (!chunk.getBlockState(cursor).is(requiredComponent(offset))) {
                return false;
            }
        }
        return true;
    }

    public static LegacyMultiblockLayout torusLayout() {
        return LAYOUT;
    }

    public static int legacyLayoutComponent(int x, int y, int z) {
        if (x < 0 || x >= LEGACY_LAYOUT_SIZE || y < 0 || y >= LEGACY_LAYOUT_HEIGHT || z < 0
                || z >= LEGACY_LAYOUT_SIZE) {
            return 0;
        }
        int layerIndex = y > 2 ? LEGACY_LAYOUT_HEIGHT - 1 - y : y;
        return LEGACY_LAYOUT[layerIndex][x][z];
    }

    private AABB cachedRenderBounds;

    @Override
    public AABB getRenderBoundingBox() {
        if (cachedRenderBounds == null) {
            cachedRenderBounds = new AABB(worldPosition.offset(-7, 0, -7), worldPosition.offset(8, 5, 8));
        }
        return cachedRenderBounds;
    }

    private static Block requiredComponent(BlockPos offset) {
        return switch (legacyLayoutComponent(offset.getX() + LEGACY_LAYOUT_RADIUS, offset.getY(),
                offset.getZ() + LEGACY_LAYOUT_RADIUS)) {
            case 1 -> ModBlocks.FUSION_COMPONENT_BSCCO_WELDED.get();
            case 2 -> ModBlocks.FUSION_COMPONENT_BLANKET.get();
            case 3 -> ModBlocks.FUSION_COMPONENT_MOTOR.get();
            default -> throw new IllegalArgumentException("Outside torus layout: " + offset);
        };
    }

    private static boolean matchesComponent(Level level, BlockPos corePos, BlockPos offset) {
        BlockPos target = corePos.offset(offset);
        return HbmRegistryUtil.isBlockLoaded(level, target) && level.getBlockState(target).is(requiredComponent(offset));
    }

    private static void assemble(Level level, BlockPos pos, BlockState structure) {
        FusionMachineBlock torus = (FusionMachineBlock) ModBlocks.FUSION_TORUS.get();
        BlockState core = torus.defaultBlockState().setValue(HorizontalMachineBlock.FACING, Direction.NORTH);
        if (!level.setBlock(pos, core, Block.UPDATE_ALL)) {
            return;
        }
        // TileEntityFusionTorusStruct replaces materials in place under safeRem. Recheck after neighbor updates.
        List<BlockPos> replaced = new ArrayList<>();
        boolean filled = MultiblockHelper.fillOffsetsWithLegacySourceOverwrite(level, pos, LAYOUT.offsets(),
                offset -> torus.getMultiblockDummyState(core, offset), LAYOUT::proxyMode, LAYOUT::isLegacyExtraOffset,
                offset -> {
                    if (!level.getBlockState(pos).is(torus) || !matchesComponent(level, pos, offset)) {
                        return false;
                    }
                    replaced.add(offset);
                    return true;
                });
        if (filled && level.getBlockState(pos).is(torus) && MultiblockHelper.isLayoutComplete(level, pos, LAYOUT)) {
            return;
        }

        // Core removal clears its own dummies. Never replace a foreign block introduced during assembly.
        if (level.getBlockState(pos).is(torus)) {
            level.setBlock(pos, structure, Block.UPDATE_ALL);
        } else {
            MultiblockHelper.removeLayout(level, pos, LAYOUT);
        }
        for (BlockPos offset : replaced) {
            BlockPos target = pos.offset(offset);
            if (HbmRegistryUtil.isBlockLoaded(level, target) && level.isEmptyBlock(target)) {
                level.setBlock(target, requiredComponent(offset).defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }

    private static List<BlockPos> structureOffsets() {
        List<BlockPos> offsets = new ArrayList<>();
        for (int y = 0; y < LEGACY_LAYOUT_HEIGHT; y++) {
            for (int x = 0; x < LEGACY_LAYOUT_SIZE; x++) {
                for (int z = 0; z < LEGACY_LAYOUT_SIZE; z++) {
                    if (legacyLayoutComponent(x, y, z) > 0) {
                        offsets.add(new BlockPos(x - LEGACY_LAYOUT_RADIUS, y, z - LEGACY_LAYOUT_RADIUS));
                    }
                }
            }
        }
        return List.copyOf(offsets);
    }
}
