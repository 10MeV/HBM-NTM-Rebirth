package com.hbm.ntm.compat.jei;

import com.hbm.ntm.recipe.TungstenCrateRecipe;
import com.hbm.ntm.registry.ModBlocks;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Current datapack laser transformations, using the shared legacy machine layout. */
final class TungstenCrateRecipeCategory implements HbmJeiRecipeCategory<TungstenCrateRecipe> {
    private final RecipeType<TungstenCrateRecipe> type;
    private final IDrawableStatic background;
    private final IDrawableStatic slot;
    private final IDrawableStatic machine;
    private final IDrawable icon;
    private final ItemStack catalyst = new ItemStack(ModBlocks.CRATE_TUNGSTEN.get());

    TungstenCrateRecipeCategory(RecipeType<TungstenCrateRecipe> type, IGuiHelper guiHelper) {
        this.type = type;
        background = LegacyNeiUniversalLayout.background(guiHelper);
        slot = LegacyNeiUniversalLayout.slotBackground(guiHelper);
        machine = LegacyNeiUniversalLayout.machineBackground(guiHelper);
        icon = guiHelper.createDrawableItemLike(ModBlocks.CRATE_TUNGSTEN.get());
    }

    @Override public RecipeType<TungstenCrateRecipe> getRecipeType() { return type; }
    @Override public Component getTitle() { return Component.translatable("container.crateTungsten"); }
    @Override public IDrawable getIcon() { return icon; }
    @Override public IDrawable getRecipeBackground() { return background; }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, TungstenCrateRecipe recipe, IFocusGroup focuses) {
        var inputs = recipe.input().displayStacks().stream().map(stack -> {
            var copy = stack.copyWithCount(1);
            if (copy.getDamageValue() < recipe.minimumDamage()) copy.setDamageValue(recipe.minimumDamage());
            return copy;
        }).filter(recipe::matchesInput).toList();
        LegacyNeiUniversalLayout.addInputSlots(builder, slot, List.of(inputs));
        LegacyNeiUniversalLayout.addOutputSlots(builder, slot, List.of(recipe.output().displayStacks()));
        LegacyNeiUniversalLayout.addMachineCatalyst(builder, machine, catalyst);
    }

    @Override
    public void draw(TungstenCrateRecipe recipe, IRecipeSlotsView slots, GuiGraphics graphics, double x, double y) {
        drawBackground(graphics);
        String threshold = "Laser: " + recipe.minimumEnergy() + " J";
        var font = Minecraft.getInstance().font;
        graphics.drawString(font, threshold, (getWidth() - font.width(threshold)) / 2, 54, 0x404040, false);
    }
}
