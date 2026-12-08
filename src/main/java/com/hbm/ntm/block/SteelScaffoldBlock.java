package com.hbm.ntm.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.ItemStack;
import com.hbm.ntm.item.LegacyStateBlockItem;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

@SuppressWarnings("deprecation")
public class SteelScaffoldBlock extends WaterloggedDecorativeBlock {
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.AXIS;
    public static final IntegerProperty VARIANT = IntegerProperty.create("variant", 0, 3);
    // Distinguishes the two source Y-thin orientations without changing existing AXIS saves.
    public static final BooleanProperty CROSSWISE = BooleanProperty.create("crosswise");

    private static final VoxelShape X_SHAPE = box(2.0D, 0.0D, 0.0D, 14.0D, 16.0D, 16.0D);
    private static final VoxelShape Y_SHAPE = box(0.0D, 2.0D, 0.0D, 16.0D, 14.0D, 16.0D);
    private static final VoxelShape Z_SHAPE = box(0.0D, 0.0D, 2.0D, 16.0D, 16.0D, 14.0D);

    public SteelScaffoldBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(AXIS, Direction.Axis.Z)
                .setValue(VARIANT, 0).setValue(CROSSWISE, false));
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        Direction.Axis axis = face.getAxis().isVertical()
                ? context.getHorizontalDirection().getAxis()
                : Direction.Axis.Y;
        return waterloggedPlacement(context, defaultBlockState().setValue(AXIS, axis).setValue(CROSSWISE, face.getAxis() == Direction.Axis.Z));
    }

    /** Source BlockScaffold / RenderScaffoldBlock metadata group, excluding color. */
    public static int orientationGroup(BlockState state) {
        return switch (state.getValue(AXIS)) {
            case Z -> 0;
            case X -> 2;
            case Y -> state.getValue(CROSSWISE) ? 1 : 3;
        };
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        return LegacyStateBlockItem.createStack((LegacyStateBlockItem) asItem(), state.getValue(VARIANT));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapeForAxis(state.getValue(AXIS));
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapeForAxis(state.getValue(AXIS));
    }

    private static VoxelShape shapeForAxis(Direction.Axis axis) {
        return switch (axis) {
            case X -> X_SHAPE;
            case Y -> Y_SHAPE;
            case Z -> Z_SHAPE;
        };
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(AXIS, VARIANT, CROSSWISE);
    }
}
