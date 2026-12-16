package com.hbm.ntm.item;

import com.hbm.ntm.damage.HbmArmorDamageCompatibility;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;
import com.hbm.ntm.player.HbmPlayerProperties;
import com.hbm.ntm.registry.ModItems;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.event.entity.living.LivingAttackEvent;

public class EuphemiumArmorItem extends ArmorItem {
    public EuphemiumArmorItem(Type type, Properties properties) {
        super(HbmArmorMaterials.EUPHEMIUM, type, properties.stacksTo(1));
    }

    public void tickEquippedArmor(ItemStack stack, Level level, Player player) {
        if (!hasFullSet(player)) {
            return;
        }
        if (!level.isClientSide) {
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 5, 127, true, true));
            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 5, 127, true, true));
            player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 5, 127, true, true));
            player.addEffect(new MobEffectInstance(MobEffects.SATURATION, 5, 127, true, true));
        }
        if (player.getDeltaMovement().y < -0.25D) {
            player.setDeltaMovement(player.getDeltaMovement().x, -0.25D, player.getDeltaMovement().z);
            player.fallDistance = 0.0F;
        }
    }

    @Override
    public boolean isDamageable(ItemStack stack) {
        return false;
    }

    @Override
    public Rarity getRarity(ItemStack stack) {
        return Rarity.EPIC;
    }

    public static boolean tryCancelIncomingAttack(LivingAttackEvent event) {
        if (HbmArmorDamageCompatibility.isKill(event.getSource())) {
            return false;
        }
        if (!(event.getEntity() instanceof Player player) || !hasFullSet(player)) {
            return false;
        }
        HbmPlayerProperties.plink(player, SoundEvents.ITEM_BREAK, 0.5F,
                1.0F + player.getRandom().nextFloat() * 0.5F);
        event.setCanceled(true);
        return true;
    }

    private static boolean hasFullSet(Player player) {
        return player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.EUPHEMIUM_HELMET.get())
                && player.getItemBySlot(EquipmentSlot.CHEST).is(ModItems.EUPHEMIUM_PLATE.get())
                && player.getItemBySlot(EquipmentSlot.LEGS).is(ModItems.EUPHEMIUM_LEGS.get())
                && player.getItemBySlot(EquipmentSlot.FEET).is(ModItems.EUPHEMIUM_BOOTS.get());
    }
}
