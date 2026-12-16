package com.hbm.ntm.damage;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.radiation.ArmorUtil;
import java.util.Arrays;
import java.util.function.Predicate;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/** Local armor policy; never changes a source's tags or re-enters the hurt pipeline. */
public final class HbmArmorDamageCompatibility {
    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD
    };

    private HbmArmorDamageCompatibility() {
    }

    public static boolean isKill(DamageSource source) {
        return source != null && source.is(DamageTypes.GENERIC_KILL);
    }

    public static boolean isHbmArmor(Item item) {
        if (!(item instanceof ArmorItem)) {
            return false;
        }
        var id = ForgeRegistries.ITEMS.getKey(item);
        return id != null && HbmNtm.MOD_ID.equals(id.getNamespace());
    }

    public static boolean hasHbmArmor(LivingEntity entity) {
        for (ItemStack stack : entity.getArmorSlots()) {
            if (isHbmArmor(stack.getItem())) {
                return true;
            }
        }
        return false;
    }

    /** Only supplies the HBM armor calculation that vanilla skips for bypassing sources. */
    public static float applyBypassedArmor(LivingEntity entity, DamageSource source, float amount) {
        if (amount <= 0.0F || source == null || isKill(source)
                || !source.is(DamageTypeTags.BYPASSES_ARMOR)) {
            return amount;
        }
        AttributeInstance armor = new AttributeInstance(Attributes.ARMOR, ignored -> {});
        AttributeInstance toughness = new AttributeInstance(Attributes.ARMOR_TOUGHNESS, ignored -> {});
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = entity.getItemBySlot(slot);
            if (!isHbmArmor(stack.getItem())) {
                continue;
            }
            // Read the stack's modifiers so installed modules and stack-specific stats survive.
            var modifiers = stack.getAttributeModifiers(slot);
            for (var modifier : modifiers.get(Attributes.ARMOR)) {
                if (armor.getModifier(modifier.getId()) == null) {
                    armor.addTransientModifier(modifier);
                }
            }
            for (var modifier : modifiers.get(Attributes.ARMOR_TOUGHNESS)) {
                if (toughness.getModifier(modifier.getId()) == null) {
                    toughness.addTransientModifier(modifier);
                }
            }
        }
        float remaining = Mth.clamp(1.0F - DamageResistanceHandler.currentPierceDr(), 0.0F, 1.0F);
        float effectiveArmor = (float) Math.max(0.0D, armor.getValue() - DamageResistanceHandler.currentPierceDt()) * remaining;
        return effectiveArmor <= 0.0F ? amount
                : CombatRules.getDamageAfterAbsorb(amount, effectiveArmor, (float) toughness.getValue());
    }

    /** Called from Player.hurtArmor. Never edit Inventory.ALL_ARMOR_SLOTS or defer other mods' items. */
    public static int[] vanillaWearSlots(int[] slots, Player player) {
        var armor = player.getInventory().armor;
        int[] kept = null;
        int count = 0;
        for (int slot : slots) {
            if (isHbmArmor(armor.get(slot).getItem())) {
                if (kept == null) {
                    kept = Arrays.copyOf(slots, slots.length - 1);
                }
            } else {
                if (kept != null) {
                    kept[count] = slot;
                }
                count++;
            }
        }
        return kept == null ? slots : count == kept.length ? kept : Arrays.copyOf(kept, count);
    }

    /** Players defer all HBM pieces. Mobs retain their existing bypass-only durability rule. */
    public static void wearArmor(LivingEntity entity, DamageSource source, float amount) {
        if (entity instanceof Player) {
            wearArmor(entity, source, amount, stack -> true);
        } else {
            wearBypassedArmor(entity, source, amount);
        }
    }

    public static void wearBypassedArmor(LivingEntity entity, DamageSource source, float amount) {
        if (source != null && source.is(DamageTypeTags.BYPASSES_ARMOR)) {
            wearArmor(entity, source, amount, ItemStack::isDamageableItem);
        }
    }

    /** Forge 1.7.10 ArmorProperties uses 25 internal units per damage point.
     * HBM pieces share one priority and their defense totals at most 20. */
    public static void wearArmor(LivingEntity entity, DamageSource source, float amount, Predicate<ItemStack> eligible) {
        if (!(amount > 0.0F) || source == null || isKill(source) || entity.level().isClientSide) {
            return;
        }
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = entity.getItemBySlot(slot);
            if (!isHbmArmor(stack.getItem()) || !eligible.test(stack)
                    || (source.is(DamageTypeTags.IS_FIRE) && stack.getItem().isFireResistant())) {
                continue;
            }
            int defense = ((ArmorItem) stack.getItem()).getDefense();
            double absorbed = Math.min((double) amount * defense,
                    (double) stack.getMaxDamage() + 1 - stack.getDamageValue());
            if (absorbed > 0) {
                ArmorUtil.damageArmorStack(entity, slot, stack, Math.max(1, (int) (absorbed / 25.0D)));
            }
        }
    }
}
