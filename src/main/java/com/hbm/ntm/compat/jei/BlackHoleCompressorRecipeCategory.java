package com.hbm.ntm.compat.jei;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.recipe.BlackHoleCompressorRecipe;
import com.hbm.ntm.registry.ModItems;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.ingredients.IIngredientRenderer;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ItemLike;

public final class BlackHoleCompressorRecipeCategory implements HbmJeiRecipeCategory<BlackHoleCompressorRecipe> {
    private static final String KEY = "gui.hbm_ntm_rebirth.black_hole_compressor.";
    private final RecipeType<BlackHoleCompressorRecipe> type;
    private final IDrawable icon;
    private final IDrawableStatic background;

    BlackHoleCompressorRecipeCategory(RecipeType<BlackHoleCompressorRecipe> type, ItemLike catalyst, IGuiHelper helper) {
        this.type = type;
        icon = helper.createDrawableItemLike(catalyst);
        background = helper.createDrawable(new ResourceLocation(HbmNtm.MOD_ID, "textures/gui/processing/gui_bh.png"),
                37, 0, 138, 104);
    }

    @Override public RecipeType<BlackHoleCompressorRecipe> getRecipeType() { return type; }
    @Override public Component getTitle() { return Component.translatable("block.hbm_ntm_rebirth.machine_black_hole_compressor"); }
    @Override public IDrawable getIcon() { return icon; }
    @Override public IDrawable getRecipeBackground() { return background; }
    @Override public int getWidth() { return 138; }
    @Override public int getHeight() { return 118; }

    @Override public void setRecipe(IRecipeLayoutBuilder builder, BlackHoleCompressorRecipe recipe, IFocusGroup focuses) {
        for (int i = 0; i < recipe.inputs().size(); i++) {
            var input = recipe.inputs().get(i);
            builder.addInputSlot(7, 23 + 18 * i).addItemStacks(input.displayStacks().stream()
                    .map(stack -> stack.copyWithCount(input.count())).toList())
                    .setCustomRenderer(VanillaTypes.ITEM_STACK, BulkIngredientRenderer.INSTANCE);
        }
        List<ItemStack> outputs = recipe.outputs();
        for (int i = 0; i < outputs.size(); i++) builder.addOutputSlot(93 + 22 * i, 33).addItemStack(outputs.get(i));
        // A black hole can carry several batches. Do not imply one fuel particle per recipe.
        builder.addSlot(RecipeIngredientRole.CATALYST, 54, 33).addItemStack(new ItemStack(ModItems.PARTICLE_DIGAMMA.get()))
                .addRichTooltipCallback((view, tooltip) -> tooltip.add(Component.translatable(KEY + "particle")));
    }

    @Override public void draw(BlackHoleCompressorRecipe recipe, IRecipeSlotsView slots, GuiGraphics graphics,
            double mouseX, double mouseY) {
        drawBackground(graphics);
        graphics.drawString(Minecraft.getInstance().font,
                Component.translatable(KEY + "base_duration", BigDecimal.valueOf(recipe.durationMillis(), 3).toPlainString()),
                3, 107, 0x404040, false);
    }

    static List<BlackHoleCompressorRecipe> sorted(List<BlackHoleCompressorRecipe> recipes) {
        return recipes.stream().filter(recipe -> recipe.inputs().stream().allMatch(input -> input.hasDisplayStacks()))
                .sorted(Comparator.comparing(recipe -> recipe.getId().toString())).toList();
    }

    /** JEI owns these display stacks locally; large quantities never enter an ItemStack packet. */
    private static final class BulkIngredientRenderer implements IIngredientRenderer<ItemStack> {
        private static final BulkIngredientRenderer INSTANCE = new BulkIngredientRenderer();
        @Override public void render(GuiGraphics graphics, ItemStack stack) {
            var font = Minecraft.getInstance().font;
            graphics.renderItem(stack, 0, 0);
            graphics.renderItemDecorations(font, stack, 0, 0, "");
            if (stack.getCount() <= 1) return;
            String amount = Integer.toString(stack.getCount());
            float scale = font.width(amount) > 16 ? 0.5F : 1.0F;
            graphics.pose().pushPose();
            graphics.pose().translate(16 - font.width(amount) * scale, scale < 1 ? 12 : 9, 200);
            graphics.pose().scale(scale, scale, 1);
            graphics.drawString(font, amount, 0, 0, 0xFFFFFF, true);
            graphics.pose().popPose();
        }
        @SuppressWarnings("removal") // Required by the bundled JEI 15 IIngredientRenderer interface.
        @Override public List<Component> getTooltip(ItemStack stack, TooltipFlag flag) {
            return stack.getTooltipLines(Minecraft.getInstance().player, flag);
        }
    }
}
