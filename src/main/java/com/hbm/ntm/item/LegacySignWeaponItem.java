package com.hbm.ntm.item;

import com.hbm.ntm.sound.LegacySoundPlayer;
import java.util.function.Consumer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

/**
 * The three legacy warning-sign battle axes use the alloy sword contract and
 * differ only by their direct-render texture.
 */
public final class LegacySignWeaponItem extends HbmAbilitySwordItem {
    private static final float LEGACY_ATTACK_DAMAGE_MODIFIER = 8.0F;

    private final Variant variant;

    public LegacySignWeaponItem(Variant variant, Properties properties) {
        super(HbmToolTiers.ALLOY, LEGACY_ATTACK_DAMAGE_MODIFIER, 0.0D, properties);
        this.variant = variant;
    }

    public Variant variant() {
        return variant;
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity victim, LivingEntity attacker) {
        // WeaponSpecial.hitEntity only gives stopsign/sopsign the STOP event.
        if (variant != Variant.CHERNOBYL && !attacker.level().isClientSide) {
            LegacySoundPlayer.playSoundAtEntity(victim, "STOP", SoundSource.PLAYERS, 1.0F, 1.0F);
        }
        return super.hurtEnemy(stack, victim, attacker);
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        ClientItemRendererBridge.accept("acceptSignWeapon", consumer);
    }

    public enum Variant {
        STOP,
        SOP,
        CHERNOBYL
    }
}
