package com.hbm.ntm.radiation;

import com.hbm.items.machine.ItemRBMKRod;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

public class RbmkHotModifier implements HazardModifier {
    @Override
    public float modify(ItemStack stack, LivingEntity holder, float level) {
        if (!(stack.getItem() instanceof ItemRBMKRod rod)) {
            return 0.0F;
        }
        double heat = rod.getState(stack).hullHeat();
        return (float) Math.min(Math.ceil((heat - 100.0D) / 10.0D), 60.0D);
    }
}
