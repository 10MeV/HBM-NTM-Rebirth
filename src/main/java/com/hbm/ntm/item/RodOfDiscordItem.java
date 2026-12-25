package com.hbm.ntm.item;

import com.hbm.ntm.util.RayTraceUtil;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;

/** 1.7.10 ItemDiscord; no cooldown, durability cost or safe-position search. */
public class RodOfDiscordItem extends Item {
    public RodOfDiscordItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        // ItemDiscord ignores the old ray's last-uncollidable/MISS result. Use the shared
        // block-hit path with selection shapes, including non-colliding selectable blocks.
        var hit = RayTraceUtil.rayTrace(player, 100.0D, 1.0F, ClipContext.Fluid.NONE, ClipContext.Block.OUTLINE);
        if (hit == null || hit.getType() != HitResult.Type.BLOCK) {
            return InteractionResultHolder.pass(player.getItemInHand(hand));
        }
        if (!level.isClientSide) {
            player.stopRiding();
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENDERMAN_TELEPORT,
                    SoundSource.PLAYERS, 1.0F, 1.0F);
            var target = hit.getLocation();
            var face = hit.getDirection();
            player.teleportTo(target.x + face.getStepX(), target.y + face.getStepY() - 1.0D,
                    target.z + face.getStepZ());
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENDERMAN_TELEPORT,
                    SoundSource.PLAYERS, 1.0F, 1.0F);
            player.fallDistance = 0.0F;
        }
        for (int i = 0; i < 32; i++) {
            level.addParticle(ParticleTypes.PORTAL, player.getX(),
                    player.getY() + player.getRandom().nextDouble() * 2.0D, player.getZ(),
                    player.getRandom().nextGaussian(), 0.0D, player.getRandom().nextGaussian());
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.literal("I've seen the Rod of Discord and honestly").withStyle(ChatFormatting.YELLOW, ChatFormatting.ITALIC));
        tooltip.add(Component.literal("it's not as amazing as people say.").withStyle(ChatFormatting.YELLOW, ChatFormatting.ITALIC));
        tooltip.add(Component.empty());
        tooltip.add(Component.literal("Rod of Discord is crucial in so many boss fights.").withStyle(ChatFormatting.RED, ChatFormatting.ITALIC));
        tooltip.add(Component.literal("Imagine getting coiled by worm bosses.").withStyle(ChatFormatting.RED, ChatFormatting.ITALIC));
        tooltip.add(Component.empty());
        tooltip.add(Component.literal("Oh, you mean the Terraria item.").withStyle(ChatFormatting.YELLOW, ChatFormatting.ITALIC));
        tooltip.add(Component.literal("Idk about that thing.").withStyle(ChatFormatting.YELLOW, ChatFormatting.ITALIC));
    }
}
