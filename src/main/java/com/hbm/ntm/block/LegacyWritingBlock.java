package com.hbm.ntm.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** BlockWriting's source warning, independent of the frozen structure-generation callers. */
@SuppressWarnings("deprecation")
public final class LegacyWritingBlock extends Block {
    private static final int WARNING_LINES = 10;

    public LegacyWritingBlock(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (player.isShiftKeyDown()) return InteractionResult.PASS;
        for (int line = 0; line < WARNING_LINES; line++) {
            player.sendSystemMessage(Component.translatable("display.hbm_ntm_rebirth.writing." + line).withStyle(ChatFormatting.RED));
        }
        return InteractionResult.CONSUME;
    }
}
