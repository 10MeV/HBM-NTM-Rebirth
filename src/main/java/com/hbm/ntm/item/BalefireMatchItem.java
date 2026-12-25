package com.hbm.ntm.item;

import com.hbm.ntm.registry.ModBlocks;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/** 1.7.10 ItemBalefireMatch, including wear when the adjacent block is occupied. */
public class BalefireMatchItem extends Item {
    public BalefireMatchItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var level = context.getLevel();
        var player = context.getPlayer();
        var stack = context.getItemInHand();
        var target = context.getClickedPos().relative(context.getClickedFace());
        if (player == null || !player.mayUseItemAt(target, context.getClickedFace(), stack)) {
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide) {
            if (level.isEmptyBlock(target)) {
                level.playSound(null, target, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS,
                        1.0F, level.random.nextFloat() * 0.4F + 0.8F);
                level.setBlockAndUpdate(target, ModBlocks.BALEFIRE.get().defaultBlockState());
            }
            stack.hurtAndBreak(1, player, owner -> owner.broadcastBreakEvent(context.getHand()));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
