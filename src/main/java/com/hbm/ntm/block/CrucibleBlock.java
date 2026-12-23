package com.hbm.ntm.block;

import com.hbm.ntm.blockentity.CrucibleBlockEntity;
import com.hbm.ntm.blockentity.MultiblockDummyBlockEntity;
import com.hbm.ntm.multiblock.DummyBlock;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.registry.ModBlockEntities;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.util.HbmRegistryUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

@SuppressWarnings("deprecation")
public class CrucibleBlock extends LegacyVisibleMultiblockMachineBlock {
    private final VoxelShape[] collisionParts = new VoxelShape[19];

    public CrucibleBlock(Properties properties, LegacyMachineDefinition definition) {
        super(properties, definition);
        // MachineCrucible's square bowl is invariant under all four horizontal facings.
        var whole = definition.collisionShape(defaultBlockState());
        for (int y = 0; y <= 1; y++) {
            for (int z = -1; z <= 1; z++) {
                for (int x = -1; x <= 1; x++) {
                    var offset = new BlockPos(x, y, z);
                    collisionParts[partIndex(offset)] = Shapes.joinUnoptimized(
                            whole.move(-x, -y, -z), Shapes.block(), BooleanOp.AND).optimize();
                }
            }
        }
    }

    private static int partIndex(BlockPos offset) {
        return 1 + offset.getY() * 9 + (offset.getZ() + 1) * 3 + offset.getX() + 1;
    }

    public VoxelShape collisionPart(int part) {
        return collisionParts[part];
    }

    @Override
    public BlockState getMultiblockDummyState(BlockState coreState, BlockPos offset) {
        return super.getMultiblockDummyState(coreState, offset)
                .setValue(DummyBlock.CRUCIBLE_PART, partIndex(offset));
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return collisionPart(partIndex(BlockPos.ZERO));
    }

    /** Upgrade existing modern saves without creating cells or loading adjacent chunks. */
    public boolean syncCollisionParts(Level level, BlockPos corePos, BlockState coreState) {
        if (level.isClientSide) return false;
        boolean ready = true;
        for (BlockPos offset : getLayout(coreState).offsets()) {
            if (offset.equals(BlockPos.ZERO)) continue;
            BlockPos pos = corePos.offset(offset);
            if (!HbmRegistryUtil.isBlockLoaded(level, pos)) {
                ready = false;
                continue;
            }
            BlockState current = level.getBlockState(pos);
            if (current.is(ModBlocks.DUMMY_BLOCK.get())
                    && level.getBlockEntity(pos) instanceof MultiblockDummyBlockEntity dummy
                    && corePos.equals(dummy.getCorePos())) {
                BlockState expected = getMultiblockDummyState(coreState, offset);
                if (current != expected) level.setBlock(pos, expected, Block.UPDATE_CLIENTS);
            } else if (current.is(ModBlocks.DUMMY_BLOCK.get())) {
                // The neighboring FULL chunk may expose its state before its proxy is ready.
                ready = false;
            }
        }
        return ready;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return LegacyMachineRenderShapes.chunkBakedStaticOrEntity();
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CrucibleBlockEntity(pos, state);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (!level.isClientSide && !player.isShiftKeyDown()
                && MultiblockHelper.resolveCoreBlockEntity(level, pos) instanceof CrucibleBlockEntity crucible) {
            ItemStack held = player.getItemInHand(hand);
            if (held.canPerformAction(net.minecraftforge.common.ToolActions.SHOVEL_DIG)) {
                com.hbm.ntm.util.HbmItemStackUtil.giveOrDropAll(player, crucible.drainAllAsScraps(), level,
                        hit.getLocation().x, hit.getLocation().y, hit.getLocation().z);
                return InteractionResult.CONSUME;
            }
            if (player instanceof ServerPlayer serverPlayer) {
                NetworkHooks.openScreen(serverPlayer, crucible, crucible.getBlockPos());
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (type != ModBlockEntities.CRUCIBLE.get()) {
            return null;
        }
        return level.isClientSide
                ? (tickLevel, tickPos, tickState, blockEntity) -> CrucibleBlockEntity.clientTick(
                        tickLevel, tickPos, tickState, (CrucibleBlockEntity) blockEntity)
                : (tickLevel, tickPos, tickState, blockEntity) -> CrucibleBlockEntity.serverTick(
                        tickLevel, tickPos, tickState, (CrucibleBlockEntity) blockEntity);
    }

    @Override
    protected void onCoreRemoved(Level level, BlockPos pos, BlockState state) {
        if (level.getBlockEntity(pos) instanceof CrucibleBlockEntity crucible) {
            for (ItemStack stack : crucible.getDrops()) {
                com.hbm.ntm.util.HbmItemStackUtil.dropStack(level,
                        pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, stack);
            }
        }
    }
}
