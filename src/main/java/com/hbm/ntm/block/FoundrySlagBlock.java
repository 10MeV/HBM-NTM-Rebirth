package com.hbm.ntm.block;

import com.hbm.ntm.blockentity.FoundrySlagBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

@SuppressWarnings("deprecation")
public class FoundrySlagBlock extends Block implements EntityBlock {
    public FoundrySlagBlock(Properties properties) {
        super(properties);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FoundrySlagBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return null;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (level.getBlockEntity(pos) instanceof FoundrySlagBlockEntity slag) {
            return box(0, 0, 0, 16, slag.getFillLevel() * 16.0D, 16);
        }
        return super.getShape(state, level, pos, context);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return getShape(state, level, pos, context);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, net.minecraft.util.RandomSource random) {
        BlockEntity selfEntity = level.getBlockEntity(pos);
        if (!(selfEntity instanceof FoundrySlagBlockEntity self) || self.getMaterialType() == null) {
            level.removeBlock(pos, false);
            return;
        }
        BlockPos below = pos.below();
        if (!level.isOutsideBuildHeight(below) && level.getBlockState(below).canBeReplaced()) {
            level.setBlock(below, state, Block.UPDATE_ALL);
            if (level.getBlockEntity(below) instanceof FoundrySlagBlockEntity moved) {
                moved.addMaterial(self.getMaterialType(), self.getAmount());
            }
            self.consume(self.getAmount());
            level.removeBlock(pos, false);
            return;
        }
        BlockEntity belowEntity = level.getBlockEntity(below);
        if (belowEntity instanceof FoundrySlagBlockEntity belowSlag
                && belowSlag.getMaterialType() == self.getMaterialType()
                && belowSlag.getAmount() < FoundrySlagBlockEntity.MAX_AMOUNT) {
            int transfer = Math.min(FoundrySlagBlockEntity.MAX_AMOUNT - belowSlag.getAmount(), self.getAmount());
            belowSlag.addMaterial(self.getMaterialType(), transfer);
            self.consume(transfer);
            if (self.getAmount() <= 0) {
                level.removeBlock(pos, false);
            }
            level.scheduleTick(below, this, 1);
            return;
        }
        spreadSideways(level, pos, state, self);
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        // Source onBlockHarvested drops before removal, even for an unsuitable tool.
        // Consume only after evaluation so later vanilla playerDestroy cannot duplicate it.
        if (level instanceof ServerLevel server && !player.getAbilities().instabuild
                && level.getBlockEntity(pos) instanceof FoundrySlagBlockEntity slag) {
            com.hbm.ntm.itempool.HbmItemPoolRegistry.rollRemovalTable(server, pos, state, player)
                    .forEach(stack -> Block.popResource(level, pos, stack));
            slag.consume(slag.getAmount());
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void playerDestroy(Level level, Player player, BlockPos pos, BlockState state,
            @Nullable BlockEntity blockEntity, ItemStack tool) {
        // BlockDynamicSlag#harvestBlock updates statistics only: loot was already emitted above.
        player.awardStat(net.minecraft.stats.Stats.BLOCK_MINED.get(this));
        player.causeFoodExhaustion(0.025F);
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        return level.getBlockEntity(pos) instanceof FoundrySlagBlockEntity slag
                ? slag.asScrap()
                : ItemStack.EMPTY;
    }

    private void spreadSideways(ServerLevel level, BlockPos pos, BlockState state, FoundrySlagBlockEntity self) {
        int availableSides = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (level.getBlockState(pos.relative(side)).canBeReplaced()) {
                availableSides++;
            }
        }
        if (self.getAmount() < FoundrySlagBlockEntity.MAX_AMOUNT / 5 || availableSides == 0) {
            return;
        }

        int perSide = Math.max(self.getAmount() / (availableSides * 2), 1);
        int transferred = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos targetPos = pos.relative(side);
            if (!level.getBlockState(targetPos).canBeReplaced()) {
                continue;
            }
            level.setBlock(targetPos, state, Block.UPDATE_ALL);
            if (level.getBlockEntity(targetPos) instanceof FoundrySlagBlockEntity target) {
                target.addMaterial(self.getMaterialType(), perSide);
                transferred += perSide;
                level.scheduleTick(targetPos, this, 1);
            }
        }
        if (transferred > 0) {
            self.consume(transferred);
        }
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
            LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction == Direction.DOWN) {
            level.scheduleTick(pos, this, 1);
        }
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }
}
