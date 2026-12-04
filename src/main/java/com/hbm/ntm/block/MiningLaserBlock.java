package com.hbm.ntm.block;

import com.hbm.ntm.blockentity.MiningLaserBlockEntity;
import com.hbm.ntm.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.BlockGetter;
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

import java.util.List;

@SuppressWarnings("deprecation")
public class MiningLaserBlock extends LegacyVisibleMultiblockMachineBlock {
    public MiningLaserBlock(Properties properties, LegacyMachineDefinition definition) {
        super(properties, definition);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return LegacyMachineRenderShapes.chunkBakedStaticOrEntity();
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MiningLaserBlockEntity(pos, state);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (!level.isClientSide && !player.isShiftKeyDown() && player instanceof ServerPlayer serverPlayer
                && resolveCoreBlockEntity(level, pos) instanceof MiningLaserBlockEntity laser) {
            NetworkHooks.openScreen(serverPlayer, laser, laser.getBlockPos());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip,
            TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        // MachineMiningLaser#addInformation: this is the complete legacy
        // ITooltipProvider contract; the block itself has no look overlay.
        tooltip.add(Component.translatable("text.hbm_ntm_rebirth.2beb39c60de0"));
        tooltip.add(Component.translatable("text.hbm_ntm_rebirth.7dc0ce6da6ee"));
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (type != ModBlockEntities.MINING_LASER.get()) {
            return null;
        }
        return level.isClientSide
                ? (tickLevel, tickPos, tickState, blockEntity) -> MiningLaserBlockEntity.clientTick(
                        tickLevel, tickPos, tickState, (MiningLaserBlockEntity) blockEntity)
                : (tickLevel, tickPos, tickState, blockEntity) -> MiningLaserBlockEntity.serverTick(
                        tickLevel, tickPos, tickState, (MiningLaserBlockEntity) blockEntity);
    }

    @Override
    protected void onCoreRemoved(Level level, BlockPos pos, BlockState state) {
        if (level.getBlockEntity(pos) instanceof MiningLaserBlockEntity laser) {
            for (ItemStack stack : laser.getDrops()) {
                Block.popResource(level, pos, stack);
            }
        }
    }
}
