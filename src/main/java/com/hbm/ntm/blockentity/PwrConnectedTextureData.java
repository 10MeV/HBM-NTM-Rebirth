package com.hbm.ntm.blockentity;

import com.hbm.ntm.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.data.ModelProperty;

/**
 * Shared CTContext equivalent for assembled PWR and ICF shells. Each family
 * connects only to its own assembled blocks and controller, as in the legacy
 * BlockPWR/BlockICF predicates, including diagonal neighbours.
 */
public final class PwrConnectedTextureData {
    public static final ModelProperty<Long> CONNECTION_MASK = new ModelProperty<>();

    private static final int[][][] OFFSETS = {
            {{-1, 0, 1}, {0, 0, 1}, {1, 0, 1}, {-1, 0, 0}, {1, 0, 0}, {-1, 0, -1}, {0, 0, -1}, {1, 0, -1}},
            {{-1, 0, -1}, {0, 0, -1}, {1, 0, -1}, {-1, 0, 0}, {1, 0, 0}, {-1, 0, 1}, {0, 0, 1}, {1, 0, 1}},
            {{1, 1, 0}, {0, 1, 0}, {-1, 1, 0}, {1, 0, 0}, {-1, 0, 0}, {1, -1, 0}, {0, -1, 0}, {-1, -1, 0}},
            {{-1, 1, 0}, {0, 1, 0}, {1, 1, 0}, {-1, 0, 0}, {1, 0, 0}, {-1, -1, 0}, {0, -1, 0}, {1, -1, 0}},
            {{0, 1, -1}, {0, 1, 0}, {0, 1, 1}, {0, 0, -1}, {0, 0, 1}, {0, -1, -1}, {0, -1, 0}, {0, -1, 1}},
            {{0, 1, 1}, {0, 1, 0}, {0, 1, -1}, {0, 0, 1}, {0, 0, -1}, {0, -1, 1}, {0, -1, 0}, {0, -1, -1}}
    };

    private PwrConnectedTextureData() {
    }

    public static long connectionMask(BlockGetter level, BlockPos pos) {
        if (level == null) return 0L;
        BlockState state = level.getBlockState(pos);
        boolean icf = state.is(ModBlocks.ICF_BLOCK.get());
        Block shell = icf ? ModBlocks.ICF_BLOCK.get() : ModBlocks.PWR_BLOCK.get();
        if (!state.is(shell)) return 0L;
        Block controller = icf ? ModBlocks.ICF_CONTROLLER.get() : ModBlocks.PWR_CONTROLLER.get();
        long mask = 0L;
        for (Direction face : Direction.values()) {
            for (int neighbor = 0; neighbor < 8; neighbor++) {
                int[] offset = OFFSETS[face.ordinal()][neighbor];
                BlockState neighborState = level.getBlockState(pos.offset(offset[0], offset[1], offset[2]));
                if (neighborState.is(shell) || neighborState.is(controller)) {
                    mask |= 1L << (face.ordinal() * 8 + neighbor);
                }
            }
        }
        return mask;
    }
}
