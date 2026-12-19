package com.hbm.ntm.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;

/** Oil retains its drain API while sharing the source BlockLayering rules. */
public class OilSpillBlock extends LegacyLayeringBlock {
    public OilSpillBlock(Properties properties) {
        super(properties, Kind.OIL);
    }

    public boolean canBeReplacedByDrain(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getFluidState().isEmpty() || state.getFluidState().getType() == Fluids.EMPTY
                || state.getBlock() instanceof OilSpillBlock;
    }
}
