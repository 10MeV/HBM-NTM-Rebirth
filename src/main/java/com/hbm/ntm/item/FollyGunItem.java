package com.hbm.ntm.item;

import com.hbm.ntm.bullet.SednaGunConfig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public class FollyGunItem extends SednaGunItem {
    private static final int CONFIG_INDEX = 0;
    private static final int SPINUP_TICKS = 100;

    public FollyGunItem(Properties properties, SednaGunConfig gunConfig) {
        super(properties, gunConfig);
    }

    @Override
    protected boolean canFireRound(Player player, ItemStack stack, GunParts gun) {
        return isAiming(stack)
                && legacyAnimation(stack, CONFIG_INDEX) == LEGACY_ANIM_SPINUP
                && legacyAnimationTimer(stack, CONFIG_INDEX) >= SPINUP_TICKS;
    }

    @Override
    protected boolean shouldApplyWear(GunParts gun) {
        return false;
    }
}
