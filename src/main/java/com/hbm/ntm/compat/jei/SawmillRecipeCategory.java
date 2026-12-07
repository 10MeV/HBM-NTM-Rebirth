package com.hbm.ntm.compat.jei;

import com.hbm.ntm.util.HbmItemStackUtil;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

public final class SawmillRecipeCategory implements HbmJeiRecipeCategory<SawmillJeiRecipe> {
    private final RecipeType<SawmillJeiRecipe> type;
    private final IDrawable icon;
    private final IDrawableStatic background;
    private final IDrawableStatic slotBackground;
    private final IDrawableStatic machineBackground;
    private final ItemStack catalyst;

    SawmillRecipeCategory(RecipeType<SawmillJeiRecipe> type, ItemLike catalyst, IGuiHelper guiHelper) {
        this.type = type;
        this.icon = guiHelper.createDrawableItemLike(catalyst);
        this.background = LegacyNeiUniversalLayout.background(guiHelper);
        this.slotBackground = LegacyNeiUniversalLayout.slotBackground(guiHelper);
        this.machineBackground = LegacyNeiUniversalLayout.machineBackground(guiHelper);
        this.catalyst = new ItemStack(catalyst);
    }

    @Override
    public RecipeType<SawmillJeiRecipe> getRecipeType() {
        return type;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("block.hbm_ntm_rebirth.machine_sawmill");
    }

    @Override
    public int getWidth() {
        return LegacyNeiUniversalLayout.WIDTH;
    }

    @Override
    public int getHeight() {
        return LegacyNeiUniversalLayout.HEIGHT;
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
    public void setRecipe(IRecipeLayoutBuilder builder, SawmillJeiRecipe recipe, IFocusGroup focuses) {
        LegacyNeiUniversalLayout.addInputSlots(builder, slotBackground, List.of(recipe.inputs()));
        LegacyNeiUniversalLayout.addOutputSlots(builder, slotBackground, outputs(recipe));
        LegacyNeiUniversalLayout.addMachineCatalyst(builder, machineBackground, catalyst);
    }

    private static List<List<ItemStack>> outputs(SawmillJeiRecipe recipe) {
        if (!recipe.bonusOutputs().isEmpty()) {
            return List.of(List.of(recipe.output()), recipe.bonusOutputs());
        }
        return List.of(List.of(recipe.output()));
    }

    static List<SawmillJeiRecipe> recipes(net.minecraft.nbt.CompoundTag snapshot) {
        var rows = snapshot.getList("recipes", net.minecraft.nbt.Tag.TAG_COMPOUND);
        var result = new java.util.ArrayList<SawmillJeiRecipe>();
        for (int i = 0; i < rows.size(); i++) {
            var row = rows.getCompound(i);
            var input = ItemStack.of(row.getCompound("input"));
            var output = ItemStack.of(row.getCompound("output"));
            if (input.isEmpty() || output.isEmpty()) continue;
            var bonuses = new java.util.ArrayList<ItemStack>();
            var entries = row.getList("bonuses", net.minecraft.nbt.Tag.TAG_COMPOUND);
            for (int j = 0; j < entries.size(); j++) {
                var entry = entries.getCompound(j); var bonus = ItemStack.of(entry.getCompound("stack"));
                bonus.setCount(entry.getInt("max")); if (bonus.isEmpty()) continue;
                String chance = new java.math.BigDecimal(Float.toString((float) entry.getDouble("chance")))
                        .multiply(java.math.BigDecimal.valueOf(100)).stripTrailingZeros().toPlainString() + "%";
                var originalDisplay = bonus.getTagElement("display");
                var preservedDisplay = originalDisplay == null ? new net.minecraft.nbt.CompoundTag() : originalDisplay.copy();
                if (entry.getInt("min") == entry.getInt("max")) HbmItemStackUtil.addTooltipToStack(bonus, ChatFormatting.RED + chance);
                else HbmItemStackUtil.addTooltipToStack(bonus, ChatFormatting.RED + chance,
                        entry.getInt("min") + "-" + entry.getInt("max"));
                preservedDisplay.merge(bonus.getOrCreateTagElement("display"));
                bonus.getOrCreateTag().put("display", preservedDisplay);
                bonuses.add(bonus);
            }
            result.add(new SawmillJeiRecipe(List.of(input), output, bonuses));
        }
        return List.copyOf(result);
    }
}
