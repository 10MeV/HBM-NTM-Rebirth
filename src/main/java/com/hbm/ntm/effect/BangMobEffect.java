package com.hbm.ntm.effect;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.damage.EntityDamageUtil;
import com.hbm.ntm.explosion.ExplosionLarge;
import com.hbm.ntm.radiation.ModDamageSources;
import com.hbm.ntm.sound.LegacySoundPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.player.Player;

public class BangMobEffect extends MobEffect {
    public BangMobEffect() {
        super(MobEffectCategory.HARMFUL, 0x111111);
    }

    @Override
    public void applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity.level().isClientSide()) {
            return;
        }

        EntityDamageUtil.attackEntityFromNt(entity, ModDamageSources.source(entity.level(), ModDamageSources.BANG), 1000.0F);
        entity.setHealth(0.0F);
        if (!(entity instanceof Player)) {
            entity.discard();
        }
        LegacySoundPlayer.playLegacyLaserBang(entity);
        ExplosionLarge.spawnParticles(entity.level(), entity.getX(), entity.getY(), entity.getZ(), 10);
        dropCowCheese(entity);
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        return duration <= 10;
    }

    private static void dropCowCheese(LivingEntity entity) {
        if (!(entity instanceof Cow cow)) {
            return;
        }
        com.hbm.ntm.itempool.HbmItemPoolRegistry.rollEntityActionTable(
                (net.minecraft.server.level.ServerLevel) cow.level(),
                new ResourceLocation(HbmNtm.MOD_ID, "entities/actions/bang_cow"), cow,
                ModDamageSources.source(cow.level(), ModDamageSources.BANG))
                .forEach(stack -> cow.spawnAtLocation(stack, 1.0F));
    }
}
