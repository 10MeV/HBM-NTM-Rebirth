package com.hbm.ntm.block;

import com.hbm.ntm.blockentity.SemiconductorMachineBlockEntity;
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

/** Fixed user-supplied machines. Their process IO is defined separately from their visible housing. */
public final class SemiconductorMachineBlock extends LegacyOffsetMultiblockBlock implements EntityBlock {
    private final SemiconductorMachineKind kind;

    public SemiconductorMachineBlock(Properties properties, SemiconductorMachineKind kind) {
        super(properties);
        this.kind = kind;
    }

    public SemiconductorMachineKind kind() { return kind; }

    /** Rotates cells around the center of the core cell, matching the shared machine render transform. */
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
        for (int x = 0; x < kind.width(); x++)
            for (int y = 0; y < kind.height(); y++)
                for (int z = 0; z < kind.depth(); z++)
                    cells.add(rotateOffset(new BlockPos(x, y, z), facing));
        List<BlockPos> ports = kind.ports().stream().map(port -> rotateOffset(port.cell(), facing)).toList();
        return LegacyMultiblockLayout.ofOffsets(cells).withProxyOffsets(ports, LegacyProxyMode.fullCombo());
    }

    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.ENTITYBLOCK_ANIMATED; }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SemiconductorMachineBlockEntity(pos, state);
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (type != ModBlockEntities.SEMICONDUCTOR_MACHINE.get()) return null;
        return level.isClientSide
                ? (world, pos, blockState, tile) -> ((SemiconductorMachineBlockEntity) tile).clientTick()
                : (world, pos, blockState, tile) -> ((SemiconductorMachineBlockEntity) tile).tick();
    }

    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!kind.hasMenu() && (!player.isShiftKeyDown() || kind.cycleMillis() == 0)) return InteractionResult.PASS;
        if (!level.isClientSide && resolveCoreBlockEntity(level, pos) instanceof SemiconductorMachineBlockEntity machine) {
            if (player.isShiftKeyDown() && kind.cycleMillis() > 0) machine.toggleAnimation();
            else if (kind.hasMenu() && player instanceof net.minecraft.server.level.ServerPlayer serverPlayer)
                net.minecraftforge.network.NetworkHooks.openScreen(serverPlayer, machine, data -> {
                    data.writeBlockPos(machine.getBlockPos());
                    data.writeNbt(machine.getClientSyncTag());
                });
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected void onCoreRemoved(Level level, BlockPos pos, BlockState state) {
        if (level.getBlockEntity(pos) instanceof SemiconductorMachineBlockEntity machine) machine.dropInventory();
    }
}
