package com.hbm.ntm.compat;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.item.FluidIdentifierItem;
import com.hbm.ntm.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.vanilla.IJeiIngredientInfoRecipe;
import mezz.jei.api.registration.IExtraIngredientRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Keeps the creative presets and the existing primary-fluid lookup keys intact. */
@JeiPlugin
public final class FluidIdentifierDisplay implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return new ResourceLocation(HbmNtm.MOD_ID, "fluid_identifier_display");
    }

    @Override
    public void registerExtraIngredients(IExtraIngredientRegistration registration) {
        var item = ModItems.FLUID_IDENTIFIER_MULTI.get();
        ItemStack blank = item.getDefaultInstance();
        ItemStack preview = FluidIdentifierItem.makePreview(item);
        registration.addExtraItemStacks(preview.isEmpty() ? List.of(blank) : List.of(blank, preview));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        var ingredients = registration.getIngredientManager();
        var item = ModItems.FLUID_IDENTIFIER_MULTI.get();
        List<ITypedIngredient<?>> marked = new ArrayList<>();
        List<ItemStack> presets = new ArrayList<>();
        for (ItemStack stack : ingredients.getAllItemStacks()) {
            if (!stack.is(item) || FluidIdentifierItem.getType(stack, true) == HbmFluids.NONE) {
                continue;
            }
            ingredients.createTypedIngredient(VanillaTypes.ITEM_STACK, stack).ifPresent(marked::add);
            if (!FluidIdentifierItem.isPreview(stack)) {
                presets.add(stack);
            }
        }
        // Index every primary for inventory queries before trimming the catalogue.
        if (!marked.isEmpty()) {
            registration.addRecipes(RecipeTypes.INFORMATION, List.of(new SelectionInfo(List.copyOf(marked))));
        }
        if (!presets.isEmpty()) {
            ingredients.removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, presets);
        }
    }

    // addItemStackInfo flattens translations during registration, before later language switches.
    private record SelectionInfo(List<ITypedIngredient<?>> identifiers) implements IJeiIngredientInfoRecipe {
        @Override
        public List<ITypedIngredient<?>> getIngredients() {
            return identifiers;
        }

        @Override
        public List<FormattedText> getDescription() {
            return List.of(Component.translatable("item.hbm_ntm_rebirth.fluid_identifier_multi.select"));
        }
    }
}
