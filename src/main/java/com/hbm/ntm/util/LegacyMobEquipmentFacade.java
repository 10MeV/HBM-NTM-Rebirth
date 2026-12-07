package com.hbm.ntm.util;

import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Shared equipment operations; each namespace retains its independently mutable pools and entry type. */
public abstract class LegacyMobEquipmentFacade {
    protected LegacyMobEquipmentFacade() {
    }

    public static <T extends WeightedRandomObject> List<T> createSlotPool(int nullWeight, Object[][] items, java.util.function.BiFunction<Object, Integer, T> factory) {
        List<T> pool = new ArrayList<>();
        if (nullWeight > 0) {
            pool.add(factory.apply(null, nullWeight));
        }
        pool.addAll(createSlotPool(items, factory));
        return pool;
    }

    public static <T extends WeightedRandomObject> List<T> createSlotPool(Object[][] items, java.util.function.BiFunction<Object, Integer, T> factory) {
        List<T> pool = new ArrayList<>();
        if (items == null) {
            return pool;
        }
        for (Object[] item : items) {
            if (item == null || item.length < 2 || !(item[1] instanceof Number number)) {
                continue;
            }
            Object value = item[0];
            int weight = number.intValue();
            if (value instanceof ItemStack stack) {
                pool.add(factory.apply(stack.copy(), weight));
            } else if (value instanceof Item itemValue) {
                pool.add(factory.apply(new ItemStack(itemValue), weight));
            }
        }
        return pool;
    }

    public static void equipFullSet(LivingEntity entity, Item helmet, Item chest, Item legs, Item boots) {
        HbmMobEquipmentUtil.equipFullSet(entity, helmet, chest, legs, boots);
    }

    public static <T extends WeightedRandomObject> void assignItemsToEntity(LivingEntity entity, Map<Integer, List<T>> slotPools,
            Random random) {
        if (entity == null || slotPools == null) {
            return;
        }
        Random roll = random == null ? new Random() : random;
        for (Map.Entry<Integer, List<T>> entry : slotPools.entrySet()) {
            EquipmentSlot slot = HbmMobEquipmentUtil.legacySlot(entry.getKey());
            if (slot != null) {
                applyChoice(entity, slot, HbmWeightedRandomUtil.getRandomItem(roll, entry.getValue()));
            }
        }
    }

    public static <T extends WeightedRandomObject> void assignItemsToEntityModern(LivingEntity entity,
            Map<EquipmentSlot, List<T>> slotPools, RandomSource random) {
        if (entity == null || slotPools == null) {
            return;
        }
        RandomSource roll = random == null ? RandomSource.create() : random;
        for (Map.Entry<EquipmentSlot, List<T>> entry : slotPools.entrySet()) {
            applyChoice(entity, entry.getKey(), HbmWeightedRandomUtil.getRandomItem(roll, entry.getValue()));
        }
    }

    public static void addFireTask(LivingEntity entity) {
        if (entity instanceof Mob mob) {
            com.hbm.ntm.entity.ai.SednaGunMobAttackGoal.ensureAttached(mob);
        }
    }

    private static void applyChoice(LivingEntity entity, EquipmentSlot slot, WeightedRandomObject choice) {
        if (choice == null) {
            return;
        }
        ItemStack stack = choice.asStack();
        if ((stack == null || stack.isEmpty()) && choice.asItem() != null) {
            stack = new ItemStack(choice.asItem());
        }
        if (stack != null && !stack.isEmpty()) {
            entity.setItemSlot(slot, stack);
        }
    }
}
