package com.hbm.ntm.radiation;

import com.hbm.ntm.api.item.HazardClass;
import com.hbm.ntm.cleanroom.CleanroomEnvironment;
import com.hbm.ntm.config.WeaponConfig;
import com.hbm.ntm.explosion.vnt.WeaponExplosionUtil;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.util.HbmMathUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.RegistryObject;

public final class HazardExposureUtil {
    // Vanilla fades blindness during its last 20 ticks. Keep short legacy
    // hazards above that window and leave a full second for client updates.
    private static final int MIN_BLINDNESS_DURATION = 60;
    private static final int BLINDNESS_REFRESH_INTERVAL = 20;

    public static void updatePlayerInventory(Player player) {
        HazardExposureContext context = new HazardExposureContext();
        applyInventoryHazards(player, player.getInventory().items, context);
        applyInventoryHazards(player, player.getInventory().armor, context);
        applyInventoryHazards(player, player.getInventory().offhand, context);
    }

    public static void updateLivingInventory(LivingEntity entity) {
        HazardExposureContext context = new HazardExposureContext();
        applyEquippedHazards(entity, entity.getItemBySlot(EquipmentSlot.MAINHAND), context);
        applyEquippedHazards(entity, entity.getItemBySlot(EquipmentSlot.FEET), context);
        applyEquippedHazards(entity, entity.getItemBySlot(EquipmentSlot.LEGS), context);
        applyEquippedHazards(entity, entity.getItemBySlot(EquipmentSlot.CHEST), context);
        applyEquippedHazards(entity, entity.getItemBySlot(EquipmentSlot.HEAD), context);
    }

    public static boolean updateDroppedItem(ItemEntity itemEntity) {
        ItemStack stack = itemEntity.getItem();
        if (stack.isEmpty() || itemEntity.isRemoved()) {
            return false;
        }

        boolean applied = false;
        var entries = HazardRegistry.getHazards(stack);
        for (int i = 0; i < entries.size(); i++) {
            HazardEntry entry = entries.get(i);
            applied |= applyDroppedHazard(itemEntity, entry.type(), entry.modifiedLevel(stack, null));
        }
        return applied;
    }

    public static void applyHazards(LivingEntity entity, ItemStack stack) {
        replaceCarriedStack(entity, stack, applyEquippedHazards(entity, stack, new HazardExposureContext()));
    }

    public static void applyHazard(LivingEntity entity, ItemStack stack, HazardType type, float level) {
        applyHazard(entity, stack, type, level, new HazardExposureContext());
    }

    private static void applyInventoryHazards(LivingEntity entity, java.util.List<ItemStack> stacks, HazardExposureContext context) {
        for (int i = 0; i < stacks.size(); i++) {
            ItemStack original = stacks.get(i);
            ItemStack updated = applyEquippedHazards(entity, original, context);
            if (updated != original) {
                stacks.set(i, updated);
                if (entity instanceof Player player) player.getInventory().setChanged();
            } else if (updated.isEmpty() && original != ItemStack.EMPTY) {
                stacks.set(i, ItemStack.EMPTY);
            }
        }
    }

    private static ItemStack applyEquippedHazards(LivingEntity entity, ItemStack stack, HazardExposureContext context) {
        if (stack.isEmpty()) {
            return stack;
        }

        ItemStack updated = stack;
        var entries = HazardRegistry.getHazards(stack);
        for (int i = 0; i < entries.size(); i++) {
            HazardEntry entry = entries.get(i);
            float level = entry.modifiedLevel(stack, entity);
            if (entry.type() == HazardType.CLEANROOM_SENSITIVE) {
                if (entity instanceof Player && entity.level() instanceof ServerLevel && level > 0 && !context.isClean(entity)) updated = scrapped(stack, level);
            } else {
                applyHazard(entity, stack, entry.type(), level, context);
            }
        }
        return updated;
    }

    private static void applyHazard(LivingEntity entity, ItemStack stack, HazardType type, float level, HazardExposureContext context) {
        if (HazardRegistry.isHazardTypeDisabled(type)) {
            return;
        }

        switch (type) {
            case CLEANROOM_SENSITIVE -> {
                if (entity instanceof Player && entity.level() instanceof ServerLevel && level > 0 && !context.isClean(entity)) {
                    replaceCarriedStack(entity, stack, scrapped(stack, level));
                }
            }
            case RADIATION -> {
                if (level <= 0.0F) {
                    return;
                }
                float rad = level * stack.getCount() / 20.0F;
                if (context.hasReacher(entity)) {
                    rad = (float) HbmMathUtil.squirt(rad);
                }
                RadiationUtil.contaminate(entity, HazardType.RADIATION, RadiationUtil.ContaminationType.CREATIVE, rad);
            }
            case DIGAMMA -> RadiationUtil.applyDigammaData(entity, level / 20.0F);
            case ASBESTOS -> RadiationUtil.applyAsbestos(entity, (int) Math.min(level, 10.0F), (int) level);
            case COAL -> RadiationUtil.applyCoalDust(entity, (int) Math.min(level * stack.getCount(), 10.0F),
                    (int) level, Math.max(65 - stack.getCount(), 1));
            case HOT -> {
                if (level > 0.0F && !context.hasReacher(entity) && !entity.isInWaterOrRain()) {
                    entity.setSecondsOnFire((int) Math.ceil(level));
                }
            }
            case BLINDING -> {
                if (!ArmorUtil.hasProtection(entity, 3, HazardClass.LIGHT)) {
                    applyBlindingHazard(entity, level);
                }
            }
            case HYDROACTIVE -> {
                if (!stack.isEmpty() && entity.isInWaterOrRain() && entity.level() instanceof ServerLevel levelAccessor) {
                    stack.shrink(stack.getCount());
                    WeaponExplosionUtil.explodeStandard(levelAccessor, entity.getX(), entity.getEyeY(), entity.getZ(),
                            level, null, true, false);
                }
            }
            case EXPLOSIVE -> {
                if (!stack.isEmpty() && entity.isOnFire() && entity.level() instanceof ServerLevel levelAccessor) {
                    stack.shrink(stack.getCount());
                    WeaponExplosionUtil.explodeStandard(levelAccessor, entity.getX(), entity.getEyeY(), entity.getZ(),
                            level, null, true, false);
                }
            }
        }
    }

    private static void applyBlindingHazard(LivingEntity entity, float level) {
        int duration = (int) Math.ceil(level);
        // Preserve the legacy handling of non-positive modified hazard levels.
        if (duration <= 0) {
            entity.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, duration, 0));
            return;
        }

        duration = Math.max(MIN_BLINDNESS_DURATION, duration);
        MobEffectInstance current = entity.getEffect(MobEffects.BLINDNESS);
        if (current == null || current.endsWithin(duration - BLINDNESS_REFRESH_INTERVAL)) {
            entity.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, duration, 0));
        }
    }

    private static boolean hasReacher(Player player) {
        RegistryObject<Item> reacher = ModItems.legacyItem("reacher");
        if (reacher == null) {
            return false;
        }
        Item reacherItem = reacher.get();
        if (player.getOffhandItem().is(reacherItem)) {
            return true;
        }
        var items = player.getInventory().items;
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).is(reacherItem)) {
                return true;
            }
        }
        return false;
    }

    private static final class HazardExposureContext {
        private Boolean reacher;
        private Boolean clean;

        // Only heat and ordinary radiation need the second inventory pass.
        boolean hasReacher(LivingEntity entity) {
            if (reacher == null) reacher = entity instanceof Player player && HazardExposureUtil.hasReacher(player);
            return reacher;
        }

        boolean isClean(LivingEntity entity) {
            // Lazy, once per inventory pass, never carried across ticks/topology changes.
            if (clean == null) clean = CleanroomEnvironment.isClean(entity.level(), entity.blockPosition())
                    || CleanroomEnvironment.isRevalidating(entity.level(), entity.blockPosition());
            return clean;
        }
    }

    public static boolean applyDroppedHazard(ItemEntity itemEntity, HazardType type, float level) {
        if (HazardRegistry.isHazardTypeDisabled(type)) {
            return false;
        }

        switch (type) {
            case ANTIMATTER_DROP -> {
                if (!itemEntity.isRemoved() && itemEntity.onGround() && itemEntity.level() instanceof ServerLevel server) {
                    itemEntity.discard();
                    if (WeaponConfig.droppedAntimatterCellsEnabled()) {
                        WeaponExplosionUtil.antimatter(server, itemEntity.getX(), itemEntity.getY(), itemEntity.getZ(),
                                level, itemEntity, 50.0F).explode();
                    }
                    return true;
                }
            }
            case CLEANROOM_SENSITIVE -> {
                if (level > 0 && itemEntity.onGround() && itemEntity.level() instanceof ServerLevel) {
                    itemEntity.setItem(scrapped(itemEntity.getItem(), level));
                    return true;
                }
            }
            case HYDROACTIVE -> {
                if (itemEntity.level() instanceof ServerLevel levelAccessor && isDroppedHydroactiveWet(itemEntity)) {
                    itemEntity.discard();
                    WeaponExplosionUtil.explodeStandard(levelAccessor, itemEntity.getX(),
                            itemEntity.getY() + itemEntity.getBbHeight() * 0.5D, itemEntity.getZ(),
                            level, null, true, false);
                    return true;
                }
            }
            case EXPLOSIVE -> {
                if (itemEntity.isOnFire() && itemEntity.level() instanceof ServerLevel levelAccessor) {
                    itemEntity.discard();
                    WeaponExplosionUtil.explodeStandard(levelAccessor, itemEntity.getX(),
                            itemEntity.getY() + itemEntity.getBbHeight() * 0.5D, itemEntity.getZ(),
                            level, null, true, false);
                    return true;
                }
            }
            default -> {
            }
        }
        return false;
    }

    private static boolean isDroppedHydroactiveWet(ItemEntity itemEntity) {
        return itemEntity.isInWaterOrRain()
                || itemEntity.level().getFluidState(itemEntity.blockPosition()).is(FluidTags.WATER);
    }

    private static ItemStack scrapped(ItemStack stack, float level) {
        return copyAs(stack, ModItems.legacyItem(level >= 2 ? "silicon_chip_scrapped" : "wafer_scrapped").get());
    }

    private static ItemStack copyAs(ItemStack stack, Item item) {
        ItemStack result = new ItemStack(item, stack.getCount());
        if (stack.hasTag()) result.setTag(stack.getTag().copy());
        return result;
    }

    private static void replaceCarriedStack(LivingEntity entity, ItemStack original, ItemStack updated) {
        if (original == updated) return;
        if (entity instanceof Player player) {
            var inventory = player.getInventory();
            for (int i = 0; i < inventory.getContainerSize(); i++) {
                if (inventory.getItem(i) == original) {
                    inventory.setItem(i, updated);
                    inventory.setChanged();
                    return;
                }
            }
        } else {
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                if (entity.getItemBySlot(slot) == original) { entity.setItemSlot(slot, updated); return; }
            }
        }
    }

    private HazardExposureUtil() {
    }
}
