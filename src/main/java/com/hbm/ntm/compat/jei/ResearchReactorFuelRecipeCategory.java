package com.hbm.ntm.compat.jei;

import com.hbm.ntm.recipe.ResearchReactorFuelRuntime;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.ItemLike;

public final class ResearchReactorFuelRecipeCategory
        implements IRecipeCategory<ResearchReactorFuelRuntime.DisplayFuel> {
    private static final int WIDTH = 132;
    private static final int HEIGHT = 58;

    private final RecipeType<ResearchReactorFuelRuntime.DisplayFuel> type;
    private final IDrawable icon;
    private final IDrawableStatic arrow;

    ResearchReactorFuelRecipeCategory(RecipeType<ResearchReactorFuelRuntime.DisplayFuel> type,
            ItemLike catalyst, IGuiHelper guiHelper) {
        this.type = type;
        this.icon = guiHelper.createDrawableItemLike(catalyst);
        this.arrow = guiHelper.getRecipeArrow();
    }

    @Override
    public RecipeType<ResearchReactorFuelRuntime.DisplayFuel> getRecipeType() {
        return type;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("block.hbm_ntm_rebirth.reactor_research");
    }

    @Override
    public int getWidth() {
        return WIDTH;
    }

    @Override
    public int getHeight() {
        return HEIGHT;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, ResearchReactorFuelRuntime.DisplayFuel recipe,
            IFocusGroup focuses) {
        builder.addInputSlot(12, 20)
                .addItemStack(recipe.input())
                .setStandardSlotBackground();
        builder.addOutputSlot(104, 20)
                .addItemStack(recipe.spec().waste())
                .setOutputSlotBackground();
    }

    @Override
    public void draw(ResearchReactorFuelRuntime.DisplayFuel recipe, IRecipeSlotsView recipeSlotsView,
            net.minecraft.client.gui.GuiGraphics guiGraphics, double mouseX, double mouseY) {
        arrow.draw(guiGraphics, 58, 20);
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltip, ResearchReactorFuelRuntime.DisplayFuel recipe,
            IRecipeSlotsView recipeSlotsView, double mouseX, double mouseY) {
        tooltip.add(Component.translatable("text.hbm_ntm_rebirth.c5da0fa237c4", recipe.spec().lifetime()));
        tooltip.add(Component.translatable("text.hbm_ntm_rebirth.974f36982234", recipe.spec().reactivity()));
        tooltip.add(Component.translatable("text.hbm_ntm_rebirth.7e1aac0c0bf5", recipe.spec().function().name().toLowerCase()));
    }
}
