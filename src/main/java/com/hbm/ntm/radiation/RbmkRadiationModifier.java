package com.hbm.ntm.radiation;

import com.hbm.items.machine.ItemRBMKRod;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

public class RbmkRadiationModifier implements HazardModifier {
    private final float target;
    private final boolean linear;

    public RbmkRadiationModifier(float target, boolean linear) {
        this(target, linear, 1.0D);
    }

    public RbmkRadiationModifier(float target, boolean linear, double initialYield) {
        this.target = target;
        this.linear = linear;
    }

    @Override
    public float modify(ItemStack stack, LivingEntity holder, float level) {
        if (!(stack.getItem() instanceof ItemRBMKRod fuelRod)) {
            return level;
        }
        // Reuse the rod's canonical state reader: an unrelated display-name or
        // tooltip NBT tag must not turn an otherwise fresh rod into depleted fuel.
        var state = fuelRod.getState(stack);
        double enrichment = state.enrichment(fuelRod.getSpec());
        double depletion = linear ? 1.0D - enrichment : 1.0D - Math.pow(enrichment, 2.0D);
        double poison = state.xenonLevel();

        float modified = (float) (level + (target - level) * depletion);
        return modified + (float) (RadiationConstants.XE135 * poison);
    }

}
