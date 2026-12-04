package com.hbm.ntm.block;

import com.hbm.ntm.blockentity.TurbofanBlockEntity;
import com.hbm.ntm.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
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
public class TurbofanBlock extends LegacyVisibleMultiblockMachineBlock {
    public TurbofanBlock(Properties properties, LegacyMachineDefinition definition) {
        super(properties, definition);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip,
            TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        // Exact 1.7.10 MachineTurbofan#addInformation contract.
        tooltip.add(Component.translatable("text.hbm_ntm_rebirth.69527287a824").withStyle(ChatFormatting.YELLOW));
        tooltip.add(Component.literal("-").withStyle(ChatFormatting.YELLOW)
                .append(Component.translatable("hbmfluid.trait.fuel.aviation").withStyle(ChatFormatting.YELLOW))
                .append(Component.literal(": ").withStyle(ChatFormatting.YELLOW))
                .append(Component.literal("100%").withStyle(ChatFormatting.RED)));
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return LegacyMachineRenderShapes.chunkBakedStaticOrEntity();
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TurbofanBlockEntity(pos, state);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        if (!level.isClientSide && !player.isShiftKeyDown()) {
            if (!(resolveCoreBlockEntity(level, pos) instanceof TurbofanBlockEntity turbofan)) {
                // MachineTurbofan returns false for a non-sneaking click whose
                // dummy no longer resolves to the live core.
                return InteractionResult.PASS;
            }
            if (player instanceof ServerPlayer serverPlayer) {
                NetworkHooks.openScreen(serverPlayer, turbofan, turbofan.getBlockPos());
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (type != ModBlockEntities.TURBOFAN.get()) {
            return null;
        }
        return level.isClientSide
                ? (tickLevel, tickPos, tickState, blockEntity) ->
                TurbofanBlockEntity.clientTick(tickLevel, tickPos, tickState, (TurbofanBlockEntity) blockEntity)
                : (tickLevel, tickPos, tickState, blockEntity) ->
                TurbofanBlockEntity.serverTick(tickLevel, tickPos, tickState, (TurbofanBlockEntity) blockEntity);
    }

    @Override
    protected void onCoreRemoved(Level level, BlockPos pos, BlockState state) {
        if (level.getBlockEntity(pos) instanceof TurbofanBlockEntity turbofan) {
            for (ItemStack stack : turbofan.getDrops()) {
                Block.popResource(level, pos, stack);
            }
        }
    }
}
