package com.hbm.ntm.block;

import com.hbm.ntm.blockentity.EuvLithographyBlockEntity;
import com.hbm.ntm.multiblock.LegacyMultiblockLayout;
import com.hbm.ntm.multiblock.LegacyProxyMode;
import com.hbm.ntm.registry.ModBlockEntities;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** User-supplied fixed 8x3x3 machine; all six model couplings are universal. */
public final class EuvLithographyBlock extends LegacyOffsetMultiblockBlock implements EntityBlock {
    public EuvLithographyBlock(Properties properties) { super(properties); }

    public static BlockPos rotateOffset(BlockPos local, Direction facing) {
        return switch (facing) {
            case EAST -> new BlockPos(-local.getZ(), local.getY(), local.getX());
            case SOUTH -> new BlockPos(-local.getX(), local.getY(), -local.getZ());
            case WEST -> new BlockPos(local.getZ(), local.getY(), -local.getX());
            default -> local;
        };
    }

    @Override protected LegacyMultiblockLayout getLayout(BlockState state) {
        Direction facing = state.getValue(FACING);
        List<BlockPos> cells = new ArrayList<>();
        List<BlockPos> ports = new ArrayList<>();
        for (int x = 0; x < 8; x++) for (int y = 0; y < 3; y++) for (int z = 0; z < 3; z++) {
            BlockPos local = new BlockPos(x, y, z);
            BlockPos rotated = rotateOffset(local, facing);
            cells.add(rotated);
            if (x == 0 && y < 2) ports.add(rotated);
        }
        return LegacyMultiblockLayout.ofOffsets(cells).withProxyOffsets(ports, LegacyProxyMode.fullCombo())
                .withProxyOffsets(List.of(rotateOffset(new BlockPos(1, 0, 0), facing),
                        rotateOffset(new BlockPos(2, 0, 0), facing)), LegacyProxyMode.passive().inventoryProxy());
    }

    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.ENTITYBLOCK_ANIMATED; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new EuvLithographyBlockEntity(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != ModBlockEntities.EUV_LITHOGRAPHY.get()) return null;
        return level.isClientSide
                ? (world, pos, blockState, tile) -> ((EuvLithographyBlockEntity) tile).clientTick()
                : (world, pos, blockState, tile) -> ((EuvLithographyBlockEntity) tile).tick();
    }

    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide && resolveCoreBlockEntity(level, pos) instanceof EuvLithographyBlockEntity machine) {
            if (player.isShiftKeyDown()) machine.toggleAnimation();
            else if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer)
                net.minecraftforge.network.NetworkHooks.openScreen(serverPlayer, machine, data -> {
                    data.writeBlockPos(machine.getBlockPos());
                    data.writeNbt(machine.getClientSyncTag());
                });
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected void onCoreRemoved(Level level, BlockPos pos, BlockState state) {
        if (level.getBlockEntity(pos) instanceof EuvLithographyBlockEntity machine) machine.dropInventory();
    }
}
