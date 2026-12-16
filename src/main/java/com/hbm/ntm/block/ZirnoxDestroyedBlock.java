package com.hbm.ntm.block;

import com.hbm.ntm.blockentity.ZirnoxDestroyedBlockEntity;
import com.hbm.ntm.multiblock.MultiblockCoreBlock;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

@SuppressWarnings("deprecation")
public class ZirnoxDestroyedBlock extends StaticLegacyMultiblockMachineBlock
        implements EntityBlock, MultiblockCoreBlock.ScheduledCells {
    public ZirnoxDestroyedBlock(Properties properties, LegacyMachineDefinition definition) {
        super(properties, definition);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ZirnoxDestroyedBlockEntity(pos, state);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return LegacyMachineRenderShapes.chunkBakedStaticOrEntity();
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (type != ModBlockEntities.ZIRNOX_DESTROYED.get()) {
            return null;
        }
        return level.isClientSide ? null : (tickLevel, tickPos, tickState, blockEntity) ->
                ZirnoxDestroyedBlockEntity.serverTick(tickLevel, tickPos, tickState,
                        (ZirnoxDestroyedBlockEntity) blockEntity);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moving) {
        super.onPlace(state, level, pos, oldState, moving);
        if (!(level instanceof ServerLevel serverLevel) || state.is(oldState.getBlock())) {
            return;
        }
        onCellPlaced(serverLevel, pos);
    }

    @Override
    public void onCellPlaced(ServerLevel serverLevel, BlockPos pos) {
        RandomSource random = serverLevel.random;
        if (random.nextInt(4) == 0) {
            ZirnoxDestroyedBlockEntity.spawnFlame(serverLevel, pos, random);
        }
        serverLevel.scheduleTick(pos, serverLevel.getBlockState(pos).getBlock(), 100 + random.nextInt(20));
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        tickCell(level, pos, random);
    }

    @Override
    public void tickCell(ServerLevel level, BlockPos pos, RandomSource random) {
        BlockPos above = pos.above();
        BlockState aboveState = level.getBlockState(above);

        if (aboveState.isAir()) {
            if (random.nextInt(10) == 0) {
                level.setBlock(above, ModBlocks.GAS_MELTDOWN.get().defaultBlockState(), Block.UPDATE_ALL);
            }
        } else if (isFoamExtinguisher(aboveState) && random.nextInt(25) == 0
                && MultiblockHelper.resolveCoreBlockEntity(level, pos) instanceof ZirnoxDestroyedBlockEntity destroyed) {
            destroyed.setOnFire(false);
        }

        if (random.nextInt(10) == 0 && level.getBlockState(above).isAir()) {
            level.setBlock(above, ModBlocks.GAS_MELTDOWN.get().defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    private static boolean isFoamExtinguisher(BlockState state) {
        if (state.is(ModBlocks.BLOCK_FOAM.get())) {
            return true;
        }
        return state.is(ModBlocks.FOAM_LAYER.get());
    }
}
