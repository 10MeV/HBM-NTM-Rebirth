package com.hbm.ntm.block;

import com.hbm.ntm.registry.ModBlocks;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** Modern double-block rewrite of legacy {@code plant_tall} metadata states. */
public final class LegacyTallPlantBlock extends DoublePlantBlock implements BonemealableBlock {
    private final Kind kind;

    public LegacyTallPlantBlock(Properties properties, Kind kind) {
        super(properties.randomTicks());
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }

    public boolean shouldAutosawIgnore(BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.UPPER && (kind == Kind.CD2 || kind == Kind.CD3);
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(Blocks.GRASS_BLOCK)
                || state.is(Blocks.DIRT)
                || state.is(Blocks.FARMLAND)
                || isLegacySoil(state, "dirt_dead")
                || isLegacySoil(state, "dirt_oily");
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        return state.getValue(HALF) == DoubleBlockHalf.UPPER
                ? below.is(this) && below.getValue(HALF) == DoubleBlockHalf.LOWER
                : mayPlaceOn(below, level, pos.below());
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        return pos.getY() < context.getLevel().getMaxBuildHeight() - 1
                && context.getLevel().isEmptyBlock(pos.above())
                && defaultBlockState().canSurvive(context.getLevel(), pos) ? defaultBlockState() : null;
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighbour,
            LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (!state.canSurvive(level, pos)) {
            if (state.getValue(HALF) == DoubleBlockHalf.UPPER) {
                // Legacy orphaned tops vanish without loot; do not let updateOrDestroy harvest them.
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
            return Blocks.AIR.defaultBlockState();
        }
        if (state.getValue(HALF) == DoubleBlockHalf.LOWER && direction == Direction.UP
                && !(neighbour.is(this) && neighbour.getValue(HALF) == DoubleBlockHalf.UPPER)) {
            return (kind == Kind.WEED ? ModBlocks.PLANT_FLOWER_WEED : ModBlocks.PLANT_FLOWER_CD0)
                    .get().defaultBlockState();
        }
        return state;
    }

    /** Legacy detectCut=false: install both halves before sending any shape/neighbor notifications. */
    public static void placePair(Level level, BlockPos lower, Block plant) {
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        level.setBlock(lower, plant.defaultBlockState().setValue(HALF, DoubleBlockHalf.LOWER), flags);
        level.setBlock(lower.above(), plant.defaultBlockState().setValue(HALF, DoubleBlockHalf.UPPER), flags);
        level.getBlockState(lower).updateNeighbourShapes(level, lower, Block.UPDATE_ALL);
        level.getBlockState(lower.above()).updateNeighbourShapes(level, lower.above(), Block.UPDATE_ALL);
        level.blockUpdated(lower, plant);
        level.blockUpdated(lower.above(), plant);
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(HALF) == DoubleBlockHalf.UPPER) {
            return;
        }
        if (kind == Kind.WEED && (isLegacySoil(level.getBlockState(pos.below()), "dirt_dead")
                || isLegacySoil(level.getBlockState(pos.below()), "dirt_oily"))) {
            level.setBlock(pos, ModBlocks.PLANT_DEAD_BIGFLOWER.get().defaultBlockState(), Block.UPDATE_ALL);
            return;
        }
        if (isValidBonemealTarget(level, pos, state, false)
                && isBonemealSuccess(level, random, pos, state)
                && random.nextInt(3) == 0) {
            performBonemeal(level, random, pos, state);
        }
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, boolean clientSide) {
        if (kind != Kind.CD2 && kind != Kind.CD3) {
            return false;
        }
        BlockPos lower = state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
        if (!hasAdjacentWater(level, lower)) {
            return false;
        }
        return kind != Kind.CD3 || isLegacySoil(level.getBlockState(lower.below()), "dirt_dead")
                || isLegacySoil(level.getBlockState(lower.below()), "dirt_oily");
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return kind == Kind.CD3 || random.nextFloat() < 0.33F;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        if (kind != Kind.CD2 && kind != Kind.CD3) {
            return;
        }
        BlockPos lower = state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
        LegacyTallPlantBlock next = (LegacyTallPlantBlock) ModBlocks.PLANT_TALL_BLOCKS.get(kind.legacyMeta() + 1).get();
        placePair(level, lower, next);
        if (kind == Kind.CD3) {
            level.setBlock(lower.below(), Blocks.DIRT.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && state.getValue(HALF) == DoubleBlockHalf.LOWER) {
            BlockPos upperPos = pos.above();
            BlockState upper = level.getBlockState(upperPos);
            if (upper.is(this) && upper.getValue(HALF) == DoubleBlockHalf.UPPER) {
                if (!player.isCreative()) {
                    Block.dropResources(upper, level, upperPos, null, player, player.getMainHandItem());
                }
                level.setBlock(upperPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        // DoublePlantBlock's creative helper deletes the lower half when cutting the top.
        // Legacy hemp/willow instead retain a seedling, including creative top cuts.
        if (!level.isClientSide && !player.isCreative()) {
            Block.dropResources(state, level, pos, null, player, player.getMainHandItem());
        }
        spawnDestroyParticles(level, player, pos, state);
        level.gameEvent(GameEvent.BLOCK_DESTROY, pos, GameEvent.Context.of(player, state));
    }

    private static boolean hasAdjacentWater(LevelReader level, BlockPos lower) {
        BlockPos soil = lower.below();
        return level.getBlockState(soil.east()).is(Blocks.WATER)
                || level.getBlockState(soil.west()).is(Blocks.WATER)
                || level.getBlockState(soil.north()).is(Blocks.WATER)
                || level.getBlockState(soil.south()).is(Blocks.WATER);
    }

    private static boolean isLegacySoil(BlockState state, String name) {
        return ModBlocks.legacyBlock(name) != null && state.is(ModBlocks.legacyBlock(name).get());
    }

    public enum Kind {
        WEED,
        CD2,
        CD3,
        CD4;

        public int legacyMeta() {
            return ordinal();
        }

        public String idSuffix() {
            return name().toLowerCase(Locale.ROOT);
        }

        public String textureName() {
            return "plant_tall." + idSuffix();
        }
    }
}
