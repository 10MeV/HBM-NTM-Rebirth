package com.hbm.ntm.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/** Exact SpotlightModular/RenderLight neighbor order and local roll, shared with audits. */
public final class LegacyFluorescentConnections {
    private static final Direction[] DIRECTIONS=Direction.values();
    private LegacyFluorescentConnections() { }
    public record Plan(int count, Direction direction, float rollRadians) {
        public String part() { return count == 0 ? "FluoroSingle" : count == 1 ? "FluoroCap" : "FluoroMid"; }
    }
    public static Plan at(BlockGetter level, BlockPos pos, BlockState state) {
        Direction face=state.getValue(LegacyDirectionalShapeBlock.FACE);
        for(Direction candidate:DIRECTIONS) {
            if(candidate.getAxis()==face.getAxis()) continue;
            if(level.getBlockState(pos.relative(candidate)).is(state.getBlock())) {
                int count=level.getBlockState(pos.relative(candidate.getOpposite())).is(state.getBlock())?2:1;
                return new Plan(count,candidate,roll(candidate,face));
            }
        }
        return new Plan(0,null,0);
    }
    public static float roll(Direction connection,Direction face) {
        float flip=face==Direction.DOWN||face==Direction.NORTH||face==Direction.WEST?-.5F:.5F;
        float add=face==Direction.NORTH||face==Direction.SOUTH?-.5F:0;
        return switch(connection) {
            case NORTH -> face==Direction.WEST?(float)Math.PI:0;
            case SOUTH -> face!=Direction.WEST?(float)Math.PI:0;
            case EAST -> (float)Math.PI*(flip+add);
            case WEST -> (float)Math.PI*(-flip+add);
            case UP -> (float)Math.PI*-.5F;
            case DOWN -> (float)Math.PI*.5F;
        };
    }
}
