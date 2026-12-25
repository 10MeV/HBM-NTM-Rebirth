package com.hbm.ntm.compat.jei;

import com.hbm.ntm.recipe.RecipeDisplayStacks;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.recipe.AmmoPressRecipe;
import java.util.Comparator;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

public final class AmmoPressRecipeCategory implements HbmJeiRecipeCategory<AmmoPressRecipe> {
    private static final int WIDTH = 166;
    private static final int HEIGHT = 65;
    private static final ResourceLocation LEGACY_NEI_TEXTURE =
            new ResourceLocation(HbmNtm.MOD_ID, "textures/gui/nei/gui_nei.png");

    private final RecipeType<AmmoPressRecipe> type;
    private final IDrawable icon;
    private final IDrawableStatic background;
    private final IDrawableStatic slotBackground;
    private final IDrawableStatic machineBackground;
    private final ItemStack catalyst;

    AmmoPressRecipeCategory(RecipeType<AmmoPressRecipe> type, ItemLike catalyst, IGuiHelper guiHelper) {
        this.type = type;
        this.icon = guiHelper.createDrawableItemLike(catalyst);
        this.background = guiHelper.createDrawable(LEGACY_NEI_TEXTURE, 5, 11, WIDTH, HEIGHT);
        this.slotBackground = guiHelper.createDrawable(LEGACY_NEI_TEXTURE, 5, 87, 18, 18);
        this.machineBackground = guiHelper.createDrawable(LEGACY_NEI_TEXTURE, 59, 87, 18, 36);
        this.catalyst = new ItemStack(catalyst);
    }

    @Override
    public RecipeType<AmmoPressRecipe> getRecipeType() {
        return type;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("block.hbm_ntm_rebirth.machine_ammo_press");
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
    public IDrawable getRecipeBackground() {
        return background;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, AmmoPressRecipe recipe, IFocusGroup focuses) {
        // The press checks all nine slots, including blanks, in AmmoPressMenu's row-major order.
        for (int slot = 0; slot < AmmoPressRecipe.INPUT_SLOTS; slot++) {
            builder.addInputSlot(12 + slot % 3 * 18, 6 + slot / 3 * 18)
                    .setBackground(slotBackground, -1, -1)
                    .addItemStacks(recipe.displayInputs(slot));
        }

        builder.addOutputSlot(102, 24)
                .setBackground(slotBackground, -1, -1)
                .addItemStack(recipe.output());
        builder.addSlot(RecipeIngredientRole.CATALYST, 75, 31)
                .setBackground(machineBackground, -1, -17)
                .addItemStack(catalyst);
    }

    @Override
    public void draw(AmmoPressRecipe recipe, IRecipeSlotsView recipeSlotsView,
            net.minecraft.client.gui.GuiGraphics guiGraphics, double mouseX, double mouseY) {
        drawBackground(guiGraphics);
    }

    static List<AmmoPressRecipe> sorted(List<AmmoPressRecipe> recipes) {
        return recipes.stream()
                .filter(RecipeDisplayStacks::hasResolvedInputs)
                .sorted(Comparator.comparingInt(AmmoPressRecipe::sourceOrder)
                        .thenComparing(recipe -> recipe.getId().toString()))
                .toList();
    }
}
