package com.hbm.ntm.block;

import com.hbm.ntm.api.block.Toolable;
import com.hbm.ntm.api.ntl.PneumaticConnector;
import com.hbm.ntm.blockentity.PneumaticTubeBlockEntity;
import com.hbm.ntm.client.ClientGeometryInvalidationBridge;
import com.hbm.ntm.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;
import java.util.List;

@SuppressWarnings("deprecation")
public class PneumaticTubeBlock extends BaseEntityBlock implements Toolable {
    private static final VoxelShape CORE = box(5.0D, 5.0D, 5.0D, 11.0D, 11.0D, 11.0D);
    private static final VoxelShape NORTH_ARM = box(5.0D, 5.0D, 0.0D, 11.0D, 11.0D, 5.0D);
    private static final VoxelShape EAST_ARM = box(11.0D, 5.0D, 5.0D, 16.0D, 11.0D, 11.0D);
    private static final VoxelShape SOUTH_ARM = box(5.0D, 5.0D, 11.0D, 11.0D, 11.0D, 16.0D);
    private static final VoxelShape WEST_ARM = box(0.0D, 5.0D, 5.0D, 5.0D, 11.0D, 11.0D);
    private static final VoxelShape UP_ARM = box(5.0D, 11.0D, 5.0D, 11.0D, 16.0D, 11.0D);
    private static final VoxelShape DOWN_ARM = box(5.0D, 0.0D, 5.0D, 11.0D, 5.0D, 11.0D);

    public PneumaticTubeBlock(Properties properties) {
        super(properties);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PneumaticTubeBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) {
            return null;
        }
        return createTickerHelper(type, ModBlockEntities.PNEUMATIC_TUBE.get(), PneumaticTubeBlockEntity::serverTick);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState();
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level.isClientSide) {
            refreshClientConnections(level, pos);
        }
        if (!state.is(oldState.getBlock())) {
            refreshTube(level, pos);
            refreshNeighborTubes(level, pos);
        }
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, block, neighborPos, movedByPiston);
        if (level.isClientSide) {
            refreshClientConnections(level, pos);
        }
        refreshTube(level, pos);
        refreshNeighborTubes(level, pos);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (level.isClientSide) {
            refreshClientConnections(level, pos);
        }
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof PneumaticTubeBlockEntity tube) {
            tube.removePneumaticNode();
            refreshNeighborTubes(level, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (ToolType.getType(player.getItemInHand(hand)) == ToolType.SCREWDRIVER) {
            // Legacy PneumoTube lets ItemTooling dispatch onScrew after block activation returns false.
            // Preserve that order so LegacyToolItem owns its shared success hooks and durability cost.
            return InteractionResult.PASS;
        }
        if (!player.isShiftKeyDown() && level.getBlockEntity(pos) instanceof PneumaticTubeBlockEntity tube
                && (tube.isCompressor() || tube.isEndpoint())) {
            if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
                NetworkHooks.openScreen(serverPlayer, tube, buffer -> buffer.writeBlockPos(pos));
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    public boolean onToolUse(Level level, Player player, BlockPos pos, Direction side, Vec3 hit, ToolType tool) {
        if (tool != ToolType.SCREWDRIVER || !(level.getBlockEntity(pos) instanceof PneumaticTubeBlockEntity tube)) {
            return false;
        }
        if (!level.isClientSide) {
            if (player.isShiftKeyDown()) {
                tube.cycleEjectionDirection();
            } else {
                tube.cycleInsertionDirection();
            }
        }
        return true;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        // PneumoTube#setBlockBoundsBasedOnState selected the enclosing AABB;
        // its addCollisionBoxesToList still used the separate pipe arms.
        return Shapes.create(shape(level, pos, true).bounds());
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape(level, pos, false);
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip, TooltipFlag flag) {
        LegacyStandardInfoTooltip.append(tooltip, pneumaticTooltipId());
    }

    protected String pneumaticTooltipId() {
        return "pneumatic_tube";
    }

    private static VoxelShape shape(BlockGetter level, BlockPos pos, boolean includeInventoryEndpoints) {
        VoxelShape shape = CORE;
        for (Direction direction : Direction.values()) {
            if (connects(level, pos, direction, includeInventoryEndpoints)) {
                shape = Shapes.or(shape, arm(direction));
            }
        }
        return shape;
    }

    private static boolean connects(BlockGetter level, BlockPos pos, Direction direction, boolean includeInventoryEndpoints) {
        if (level.getBlockEntity(pos) instanceof PneumaticTubeBlockEntity tube
                && ((includeInventoryEndpoints && (tube.getInsertionDirection() == direction || tube.getEjectionDirection() == direction))
                || tube.hasAirConnection(direction))) {
            return true;
        }
        return level.getBlockEntity(pos.relative(direction)) instanceof PneumaticConnector connector
                && connector.canConnectPneumatic(direction.getOpposite());
    }

    private static VoxelShape arm(Direction direction) {
        return switch (direction) {
            case NORTH -> NORTH_ARM;
            case EAST -> EAST_ARM;
            case SOUTH -> SOUTH_ARM;
            case WEST -> WEST_ARM;
            case UP -> UP_ARM;
            case DOWN -> DOWN_ARM;
        };
    }

    private static void refreshTube(Level level, BlockPos pos) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof PneumaticTubeBlockEntity tube) {
            tube.refreshPneumaticNode();
        }
    }

    private static void refreshClientConnections(Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof PneumaticTubeBlockEntity tube) {
            tube.requestModelDataUpdate();
        }
        for (Direction direction : Direction.values()) {
            if (level.getBlockEntity(pos.relative(direction)) instanceof PneumaticTubeBlockEntity tube) {
                tube.requestModelDataUpdate();
            }
        }
        ClientGeometryInvalidationBridge.scheduleWithNeighbors(pos);
    }

    private static void refreshNeighborTubes(Level level, BlockPos pos) {
        if (level.isClientSide) {
            return;
        }
        for (Direction direction : Direction.values()) {
            refreshTube(level, pos.relative(direction));
        }
    }
}
