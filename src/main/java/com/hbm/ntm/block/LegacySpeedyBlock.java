package com.hbm.ntm.block;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** BlockSpeedy, called once at client player-tick START as in ModEventHandler. */
public final class LegacySpeedyBlock extends Block {
    public LegacySpeedyBlock(Properties properties) { super(properties); }

    public static void onPlayerStep(Player player) {
        if (!player.level().isClientSide || player.getAbilities().flying
                || player.xxa == 0.0F && player.zza == 0.0F) return;
        Vec3 motion = player.getDeltaMovement();
        player.setDeltaMovement(motion.x * 1.5D, motion.y, motion.z * 1.5D);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("text.hbm_ntm_rebirth.20d69c3a048e").withStyle(ChatFormatting.BLUE));
    }
}
