package com.hbm.ntm.multiblock;

import com.hbm.ntm.blockentity.MultiblockDummyBlockEntity;
import com.hbm.ntm.registry.ModBlockEntities;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** The five source DummyBlockMachine IDs retain identity independently of their target TE. */
@SuppressWarnings("deprecation")
public final class LegacyIndependentDummyBlock extends DummyBlock {
    public static final IntegerProperty LEGACY_META = IntegerProperty.create("legacy_meta", 0, 15);
    private final Supplier<? extends Block> pickedBlock;
    private final VoxelShape localShape;

    public LegacyIndependentDummyBlock(Properties properties, Supplier<? extends Block> pickedBlock,
            VoxelShape localShape) {
        super(properties);
        this.pickedBlock = pickedBlock;
        this.localShape = localShape;
        registerDefaultState(stateDefinition.any().setValue(LEGACY_META, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LEGACY_META);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return localShape;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return localShape;
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        // DummyBlockMachine#getItem returns its declared owner, even without a target TE.
        return new ItemStack(pickedBlock.get());
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (player.isShiftKeyDown()) return InteractionResult.PASS;
        super.use(state, level, pos, player, hand, hit);
        return InteractionResult.CONSUME;
    }

    @Override
    protected boolean usesSourcePreHarvestForwarding() {
        // DummyOldBase has no onBlockHarvested override: its breakBlock always
        // destroys the pointed-to core with drops, including creative removal.
        return false;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide
                && level.getBlockEntity(pos) instanceof MultiblockDummyBlockEntity dummy) {
            // DummyOldBase#breakBlock always destroys the pointed-to core with drops.
            // Shared clearing/source-overwrite guards still suppress recursive teardown.
            dummy.setDropCoreOnRemoval(true);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public void onBlockExploded(BlockState state, Level level, BlockPos pos, Explosion explosion) {
        // Source Block#onBlockExploded removes this block, then DummyOldBase breaks its core.
        level.removeBlock(pos, false);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        // Ordinary BlockDummyable proxies did not tick; TileEntityDummy did.
        return !level.isClientSide && type == ModBlockEntities.MULTIBLOCK_DUMMY.get()
                ? (world, pos, current, entity) -> MultiblockDummyBlockEntity.serverTick(
                        world, pos, current, (MultiblockDummyBlockEntity) entity) : null;
    }

    @Override public boolean isSignalSource(BlockState state) { return false; }
    @Override public boolean hasAnalogOutputSignal(BlockState state) { return false; }
    @Override public int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) { return 0; }
    @Override public int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) { return 0; }
    @Override public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) { return 0; }
}
