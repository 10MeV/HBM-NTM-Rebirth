package com.hbm.ntm.block;

import com.hbm.ntm.api.block.Toolable;
import com.hbm.ntm.blockentity.BlackHoleCompressorBlockEntity;
import com.hbm.ntm.multiblock.LegacyMultiblockLayout;
import com.hbm.ntm.multiblock.LegacyProxyMode;
import com.hbm.ntm.multiblock.MultiblockCoreBlock;
import com.hbm.ntm.multiblock.MultiblockExtents;
import com.hbm.ntm.registry.ModBlockEntities;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

/** BH06 is authored facing north, with the core at (3, 0, 3) in its 7 x 5 x 7 volume. */
public final class BlackHoleCompressorBlock extends LegacyOffsetMultiblockBlock
        implements EntityBlock, MultiblockCoreBlock.RedstonePorts, Toolable {
    public record Port(BlockPos cell, Direction outward) {}

    private record Ports(List<Port> universal, BlockPos input, BlockPos output) {
        static Ports facing(Direction front) {
            Direction left = front.getCounterClockWise();
            Direction right = front.getClockWise();
            BlockPos center = BlockPos.ZERO.relative(front, 3);
            BlockPos west = BlockPos.ZERO.relative(left, 3);
            BlockPos east = BlockPos.ZERO.relative(right, 3);
            return new Ports(List.of(new Port(west.relative(front), left), new Port(west.relative(front, -1), left),
                    new Port(east.relative(front), right), new Port(east.relative(front, -1), right)),
                    center.relative(left, 2), center.relative(right, 2));
        }
    }

    private static final Map<Direction, Ports> PORTS = Map.of(
            Direction.NORTH, Ports.facing(Direction.NORTH), Direction.EAST, Ports.facing(Direction.EAST),
            Direction.SOUTH, Ports.facing(Direction.SOUTH), Direction.WEST, Ports.facing(Direction.WEST));

    public BlackHoleCompressorBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    public static List<Port> universalPorts(BlockState state) {
        return PORTS.get(state.getValue(FACING)).universal();
    }

    public static BlockPos redstoneInputOffset(BlockState state) {
        return PORTS.get(state.getValue(FACING)).input();
    }

    public static BlockPos redstoneOutputOffset(BlockState state) {
        return PORTS.get(state.getValue(FACING)).output();
    }

    @Override
    protected BlockPos getCoreFromPlacement(BlockPlaceContext context, BlockState state) {
        // The clicked cell is the middle of the front edge, so placement extends away from the player.
        return context.getClickedPos().relative(state.getValue(FACING).getOpposite(), 3);
    }

    @Override
    protected LegacyMultiblockLayout getLayout(BlockState state) {
        return LegacyMultiblockLayout.ofExtents(new MultiblockExtents(3, 3, 4, 0, 3, 3))
                .withProxyOffsets(universalPorts(state).stream().map(Port::cell).toList(),
                        LegacyProxyMode.combo(true, true, false));
    }

    @Override
    public boolean canConnectAt(BlockState state, BlockPos offset, Direction side) {
        // Forge queries the direction from the wire to its neighbour.
        return side == state.getValue(FACING).getOpposite()
                && (offset.equals(redstoneInputOffset(state)) || offset.equals(redstoneOutputOffset(state)));
    }

    @Override
    public int signalAt(BlockState state, BlockGetter level, BlockPos corePos, BlockPos offset, Direction side) {
        if (side != state.getValue(FACING).getOpposite() || !offset.equals(redstoneOutputOffset(state))) return 0;
        return level.getBlockEntity(corePos) instanceof BlackHoleCompressorBlockEntity machine
                ? machine.getRedstoneOutput() : 0;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BlackHoleCompressorBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlockEntities.BLACK_HOLE_COMPRESSOR.get()) return null;
        return (world, pos, blockState, tile) -> ((BlackHoleCompressorBlockEntity) tile).tick();
    }

    @Override
    public boolean onToolUse(Level level, Player player, BlockPos pos, Direction side, Vec3 hit, ToolType tool) {
        if (tool != ToolType.SCREWDRIVER || !player.isShiftKeyDown()
                || !(resolveCoreBlockEntity(level, pos) instanceof BlackHoleCompressorBlockEntity machine)) {
            return false;
        }
        if (!level.isClientSide) {
            machine.toggleInputExtraction();
            player.displayClientMessage(Component.translatable("gui.hbm_ntm_rebirth.black_hole_compressor."
                    + (machine.isInputExtractionEnabled() ? "unlocked" : "locked")), true);
        }
        return true;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer
                && resolveCoreBlockEntity(level, pos) instanceof BlackHoleCompressorBlockEntity machine) {
            NetworkHooks.openScreen(serverPlayer, machine, data -> {
                data.writeBlockPos(machine.getBlockPos());
                data.writeNbt(machine.getClientSyncTag());
            });
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onCoreRemoved(Level level, BlockPos pos, BlockState state) {
        if (level.getBlockEntity(pos) instanceof BlackHoleCompressorBlockEntity machine) machine.dropInventory();
    }
}
