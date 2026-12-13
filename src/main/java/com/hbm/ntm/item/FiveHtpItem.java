package com.hbm.ntm.item;

import com.hbm.ntm.player.HbmLivingProperties;
import com.hbm.ntm.registry.ModEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class FiveHtpItem extends LegacyPillItem {
    public FiveHtpItem(Properties properties) {
        super(properties);
    }

    @Override
    protected void applyPillEffects(ItemStack stack, Level level, Player player) {
        HbmLivingProperties.clearDigamma(player);
        player.addEffect(new MobEffectInstance(ModEffects.STABILITY.get(), 10 * 60 * 20, 0));
    }
}
