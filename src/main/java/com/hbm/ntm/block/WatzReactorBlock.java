package com.hbm.ntm.block;

import com.hbm.ntm.blockentity.WatzReactorBlockEntity;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

@SuppressWarnings("deprecation")
public class WatzReactorBlock extends LegacyVisibleMultiblockMachineBlock {
    public WatzReactorBlock(Properties properties, LegacyMachineDefinition definition) {
        super(properties, definition);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WatzReactorBlockEntity(pos, state);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        BlockEntity blockEntity = MultiblockHelper.resolveCoreBlockEntity(level, pos);
        if (!(blockEntity instanceof WatzReactorBlockEntity watz)) {
            return InteractionResult.PASS;
        }
        if (player.isShiftKeyDown()) {
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            NetworkHooks.openScreen(serverPlayer, watz, watz.getBlockPos());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlockEntities.WATZ_REACTOR.get()) {
            return null;
        }
        return (tickLevel, tickPos, tickState, blockEntity) ->
                WatzReactorBlockEntity.serverTick(tickLevel, tickPos, tickState,
                        (WatzReactorBlockEntity) blockEntity);
    }

    @Override
    protected void onCoreRemoved(Level level, BlockPos pos, BlockState state) {
        if (level.getBlockEntity(pos) instanceof WatzReactorBlockEntity watz) {
            // Failed in-place assembly restores the actual components under the core's clearing guard.
            if (!MultiblockHelper.isClearingCore(level, pos) && level instanceof net.minecraft.server.level.ServerLevel server) {
                // Watz#breakBlock emits its structural parts independently of
                // ordinary block loot and of the existing reactor inventory.
                var table = new net.minecraft.resources.ResourceLocation(com.hbm.ntm.HbmNtm.MOD_ID,
                        "blocks/actions/watz_disassemble");
                com.hbm.ntm.itempool.HbmItemPoolRegistry.rollBlockActionTable(server, table, pos, state, null)
                        .forEach(stack -> {
                            var entity = new net.minecraft.world.entity.item.ItemEntity(level,
                                    pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, stack);
                            level.addFreshEntity(entity);
                        });
            }
            for (ItemStack stack : watz.getDrops()) {
                Block.popResource(level, pos, stack);
            }
        }
    }
}
