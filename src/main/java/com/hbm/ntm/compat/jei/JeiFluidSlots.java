package com.hbm.ntm.compat.jei;

import com.hbm.ntm.fluid.HbmFluidForgeMappings;
import com.hbm.ntm.fluid.HbmFluidStack;
import com.hbm.ntm.item.FluidIconItem;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.forge.ForgeTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

final class JeiFluidSlots {
    static void addIconStack(IRecipeLayoutBuilder builder, IRecipeSlotBuilder slot,
            RecipeIngredientRole role, ItemStack stack) {
        addIconStacks(builder, slot, role, List.of(stack));
    }

    /** Keep source-backed icons, but also index their real Forge fluid for native fluid lookups. */
    static void addIconStacks(IRecipeLayoutBuilder builder, IRecipeSlotBuilder slot,
            RecipeIngredientRole role, List<ItemStack> stacks) {
        slot.addItemStacks(stacks);
        List<FluidStack> fluids = stacks.stream()
                .filter(stack -> stack.getItem() instanceof FluidIconItem)
                .map(stack -> HbmFluidForgeMappings.toForge(FluidIconItem.getFluidType(stack),
                        Math.max(1, FluidIconItem.getAmount(stack))))
                .filter(stack -> !stack.isEmpty())
                .toList();
        if (!fluids.isEmpty()) {
            // These are lookup aliases, never additional physical machine inputs.
            builder.addInvisibleIngredients(role).addIngredients(ForgeTypes.FLUID_STACK, fluids);
        }
    }

    static void addFluidSlot(IRecipeLayoutBuilder builder, HbmFluidStack hbmStack, boolean input, int x, int y) {
        if (hbmStack.isEmpty()) {
            return;
        }
        RecipeIngredientRole role = input ? RecipeIngredientRole.INPUT : RecipeIngredientRole.OUTPUT;
        IRecipeSlotBuilder slot = builder.addSlot(role, x, y);
        if (input) {
            slot.setStandardSlotBackground();
        } else {
            slot.setOutputSlotBackground();
        }
        // Fuel categories must share the same droplet focus as machine recipes.
        addIconStack(builder, slot, role, LegacyNeiUniversalLayout.fluidIcon(hbmStack));
    }

    private JeiFluidSlots() {
    }
}
