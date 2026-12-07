package com.hbm.ntm.compat.jei;

import java.util.List;
import net.minecraft.world.item.ItemStack;

public record SawmillJeiRecipe(List<ItemStack> inputs, ItemStack output,
        List<ItemStack> bonusOutputs) {
    public SawmillJeiRecipe {
        inputs = inputs == null ? List.of() : inputs.stream()
                .filter(stack -> stack != null && !stack.isEmpty())
                .map(ItemStack::copy)
                .toList();
        output = output == null ? ItemStack.EMPTY : output.copy();
        bonusOutputs = bonusOutputs == null ? List.of() : bonusOutputs.stream().filter(stack -> !stack.isEmpty()).map(ItemStack::copy).toList();
    }
}
