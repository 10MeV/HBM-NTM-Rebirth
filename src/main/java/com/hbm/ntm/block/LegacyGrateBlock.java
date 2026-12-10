package com.hbm.ntm.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class LegacyGrateBlock extends WaterloggedDecorativeBlock {
    public static final IntegerProperty HEIGHT = IntegerProperty.create("height", 0, 9);

    private static final VoxelShape[] SHAPES = new VoxelShape[10];
    private static final VoxelShape[] WIDE_SHAPES = new VoxelShape[10];

    static {
        for (int height = 0; height < SHAPES.length; height++) {
            double y = height == 9 ? -0.125D : height * 0.125D;
            SHAPES[height] = Shapes.box(0.0D, y, 0.0D, 1.0D, y + 0.125D, 1.0D);
            // Preserve BlockGrate's float arithmetic and wide-grid clearance.
            WIDE_SHAPES[height] = Shapes.box(0.0D, y, 0.0D, 1.0D,
                    (float) y + 0.125F - 0.001F, 1.0D);
        }
    }

    private final boolean wide;

    public LegacyGrateBlock(BlockBehaviour.Properties properties, boolean wide) {
        super(properties);
        this.wide = wide;
        registerDefaultState(defaultBlockState().setValue(HEIGHT, 0));
    }

    public boolean wide() {
        return wide;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        int height;
        Direction face = context.getClickedFace();
        if (face == Direction.DOWN) {
            height = 7;
        } else if (face == Direction.UP) {
            height = 0;
        } else {
            height = Mth.clamp((int) Math.floor((context.getClickLocation().y - context.getClickedPos().getY()) * 8.0D),
                    0, 7);
        }

        Player player = context.getPlayer();
        if (player != null && player.isShiftKeyDown()) {
            if (height == 0 && canHangBelow(context)) {
                height = 9;
            } else if (height == 7 && canFitBelowAboveBlock(context)) {
                height = 8;
            }
        }
        return waterloggedPlacement(context, defaultBlockState().setValue(HEIGHT, height));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapeFor(state);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (wide && context instanceof EntityCollisionContext entityContext
                && (entityContext.getEntity() instanceof ItemEntity
                        || entityContext.getEntity() instanceof ExperienceOrb)) {
            return Shapes.empty();
        }
        return shapeFor(state);
    }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (wide && (entity instanceof ItemEntity || entity instanceof ExperienceOrb)) {
            double threshold = pos.getY() + state.getValue(HEIGHT) * 0.125D + 0.375D;
            if (entity.getY() < threshold) {
                entity.setDeltaMovement(0.0D, -0.25D, 0.0D);
                entity.setPos(entity.getX(), entity.getY() - 0.125D, entity.getZ());
            }
        }
        super.entityInside(state, level, pos, entity);
    }

    @Override
    public VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        int height = state.getValue(HEIGHT);
        // BlockState's cached support query consumes this shape in 1.20.1.
        // The source explicitly supports these faces even for the wide grid's
        // 0.001F gap, and does not support any face of the other eight heights.
        return height == 7 ? box(0, 14, 0, 16, 16, 16)
                : height == 0 ? box(0, 0, 0, 16, 2, 16) : Shapes.empty();
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level,
            BlockPos pos, BlockPos neighborPos) {
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos neighborPos,
            boolean moving) {
        if (!level.isClientSide && !canSurviveExtended(state, level, pos)) {
            level.destroyBlock(pos, true);
            return;
        }
        super.neighborChanged(state, level, pos, block, neighborPos, moving);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(HEIGHT);
    }

    private VoxelShape shapeFor(BlockState state) {
        int height = state.hasProperty(HEIGHT) ? state.getValue(HEIGHT) : 0;
        return (wide ? WIDE_SHAPES : SHAPES)[Mth.clamp(height, 0, SHAPES.length - 1)];
    }

    private static boolean canHangBelow(BlockPlaceContext context) {
        BlockPos below = context.getClickedPos().below();
        return !context.getLevel().getBlockState(below).isAir()
                && canHangBelow(context.getLevel(), below);
    }

    private static boolean canFitBelowAboveBlock(BlockPlaceContext context) {
        BlockPos above = context.getClickedPos().above();
        return !context.getLevel().getBlockState(above).isAir()
                && canFitBelow(context.getLevel(), above);
    }

    private static boolean canHangBelow(BlockGetter level, BlockPos pos) {
        VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
        return shape.isEmpty() || shape.bounds().maxY < 0.95D;
    }

    private static boolean canFitBelow(BlockGetter level, BlockPos pos) {
        VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
        return shape.isEmpty() || shape.bounds().minY > 0.05D;
    }

    private static boolean canSurviveExtended(BlockState state, BlockGetter level, BlockPos pos) {
        int height = state.getValue(HEIGHT);
        if (height == 9) {
            return canHangBelow(level, pos.below());
        }
        if (height == 8) {
            return canFitBelow(level, pos.above());
        }
        return true;
    }
}
