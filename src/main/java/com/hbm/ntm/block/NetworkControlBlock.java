package com.hbm.ntm.block;

import com.hbm.ntm.blockentity.FlowControlPumpBlockEntity;
import com.hbm.ntm.blockentity.NetworkSeparatorBlockEntity;
import com.hbm.ntm.fluid.HbmFluidItemTransfer;
import com.hbm.ntm.api.fluid.IFluidIdentifierItem;
import com.hbm.ntm.multiblock.LegacyMultiblockLayout;
import com.hbm.ntm.multiblock.LegacyProxyMode;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.registry.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

/** The two independent-port successors to the legacy single-block fittings. */
public class NetworkControlBlock extends LegacyXrMultiblockBlock implements EntityBlock {
    private final boolean pump;

    public NetworkControlBlock(Properties properties, boolean pump) {
        super(properties);
        this.pump = pump;
    }

    public boolean isPump() { return pump; }
    @Override protected int[] getLegacyXrDimensions() { return new int[] {pump ? 0 : 1, 0, 0, 0, 1, 1}; }
    @Override protected int getLegacyOffset() { return 0; }
    @Override protected LegacyMultiblockLayout getLayout(BlockState state) {
        return LegacyMultiblockLayout.ofLegacyXrChecked(getLegacyXrDimensions(), state.getValue(FACING))
                .withProxyPredicate(offset -> !offset.equals(BlockPos.ZERO),
                        pump ? LegacyProxyMode.passive().fluidProxy() : LegacyProxyMode.passive().powerProxy());
    }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.ENTITYBLOCK_ANIMATED; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return pump ? new FlowControlPumpBlockEntity(pos, state) : new NetworkSeparatorBlockEntity(pos, state);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        BlockEntity core = MultiblockHelper.resolveOperationalCoreBlockEntity(level, pos);
        if (core instanceof FlowControlPumpBlockEntity host
                && player.getItemInHand(hand).getItem() instanceof IFluidIdentifierItem) {
            if (!level.isClientSide) {
                var type = HbmFluidItemTransfer.identifyFluidFromStackReport(player.getItemInHand(hand), level, pos).selectedType();
                host.setIdentifiedType(type);
                player.displayClientMessage(Component.translatable("text.hbm_ntm_rebirth.67a32a7a4d42")
                        .withStyle(ChatFormatting.YELLOW).append(type.getDisplayName()).append("!"), false);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (player.isShiftKeyDown() || !(core instanceof MenuProvider provider)) return InteractionResult.PASS;
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer)
            NetworkHooks.openScreen(serverPlayer, provider, core.getBlockPos());
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (pump && type == ModBlockEntities.FLOW_CONTROL_PUMP.get())
            return (world, pos, blockState, entity) -> {
                if (world.isClientSide) FlowControlPumpBlockEntity.clientTick(world, pos, blockState, (FlowControlPumpBlockEntity) entity);
                else FlowControlPumpBlockEntity.serverTick(world, pos, blockState, (FlowControlPumpBlockEntity) entity);
            };
        if (!pump && type == ModBlockEntities.NETWORK_SEPARATOR.get() && !level.isClientSide)
            return (world, pos, blockState, entity) -> NetworkSeparatorBlockEntity.serverTick(world, pos, blockState, (NetworkSeparatorBlockEntity) entity);
        return null;
    }
}
