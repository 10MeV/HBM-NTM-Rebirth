package com.hbm.ntm.compat.jei;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.client.ClientPanelData;
import com.hbm.ntm.itempool.HbmItemPoolDisplaySync;
import com.hbm.ntm.registry.ModBlocks;
import com.hbm.ntm.util.HbmItemStackUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableStatic;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Legacy SatelliteHandler layout backed by the server's current loot tables. */
final class SatelliteCargoRecipeCategory implements HbmJeiRecipeCategory<SatelliteCargoRecipeCategory.DisplayRecipe> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(HbmNtm.MOD_ID, "textures/gui/nei/gui_nei_anvil.png");
    private final RecipeType<DisplayRecipe> type;
    private final IDrawable icon;
    private final IDrawableStatic background;
    private final IDrawableStatic input;
    private final IDrawableStatic outputs;
    private final IDrawableStatic operation;

    SatelliteCargoRecipeCategory(RecipeType<DisplayRecipe> type, IGuiHelper guiHelper) {
        this.type = type;
        icon = guiHelper.createDrawableItemLike(ModBlocks.SAT_DOCK.get());
        background = guiHelper.createDrawable(TEXTURE, 5, 11, 166, 65);
        input = guiHelper.createDrawable(TEXTURE, 113, 105, 18, 18);
        outputs = guiHelper.createDrawable(TEXTURE, 5, 87, 108, 54);
        operation = guiHelper.createDrawable(TEXTURE, 131, 96, 18, 36);
    }

    @Override
    public RecipeType<DisplayRecipe> getRecipeType() {
        return type;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("text.hbm_ntm_rebirth.ad1b033f4885");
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
    public void setRecipe(IRecipeLayoutBuilder builder, DisplayRecipe recipe, IFocusGroup focuses) {
        builder.addInputSlot(12, 24).addItemStacks(recipe.satellites());
        for (int i = 0; i < Math.min(18, recipe.outputs().size()); i++) {
            List<ItemStack> options = new ArrayList<>();
            for (int j = i; j < recipe.outputs().size(); j += 18) {
                options.add(recipe.outputs().get(j));
            }
            builder.addOutputSlot(48 + 18 * (i % 6), 6 + 18 * (i / 6)).addItemStacks(options);
        }
        builder.addSlot(RecipeIngredientRole.CATALYST, 30, 31).addItemStack(new ItemStack(ModBlocks.SAT_DOCK.get()));
    }

    @Override
    public void draw(DisplayRecipe recipe, IRecipeSlotsView slots, GuiGraphics graphics,
            double mouseX, double mouseY) {
        drawBackground(graphics);
        input.draw(graphics, 11, 23);
        outputs.draw(graphics, 47, 5);
        operation.draw(graphics, 29, 14);
    }

    static List<DisplayRecipe> recipes() {
        return ClientPanelData.get(HbmItemPoolDisplaySync.PANEL)
                .map(panel -> recipes(panel.data())).orElseGet(List::of);
    }

    static List<DisplayRecipe> recipes(CompoundTag snapshot) {
        List<DisplayRecipe> recipes = new ArrayList<>();
        ListTag rows = snapshot.getList("recipes", Tag.TAG_COMPOUND);
        for (int i = 0; i < rows.size(); i++) {
            CompoundTag row = rows.getCompound(i);
            List<ItemStack> satellites = new ArrayList<>();
            ListTag inputs = row.getList("satellites", Tag.TAG_COMPOUND);
            for (int j = 0; j < inputs.size(); j++) {
                ItemStack satellite = ItemStack.of(inputs.getCompound(j));
                if (!satellite.isEmpty()) {
                    satellites.add(satellite);
                }
            }
            List<ItemStack> outputs = new ArrayList<>();
            ListTag entries = row.getList("outputs", Tag.TAG_COMPOUND);
            for (int j = 0; j < entries.size(); j++) {
                CompoundTag entry = entries.getCompound(j);
                ItemStack output = ItemStack.of(entry.getCompound("stack"));
                if (output.isEmpty()) {
                    continue;
                }
                int min = entry.getInt("min");
                int max = entry.getInt("max");
                output.setCount(max);
                double chance = Math.floor(entry.getDouble("chance") * 1000) / 10;
                String chanceLine = ChatFormatting.RED + String.format(Locale.ROOT, "%.1f%%", chance);
                if (min != max) {
                    HbmItemStackUtil.addTooltipToStack(output, chanceLine, min + "-" + max);
                } else {
                    HbmItemStackUtil.addTooltipToStack(output, chanceLine);
                }
                outputs.add(output);
            }
            if (!satellites.isEmpty() && !outputs.isEmpty()) {
                recipes.add(new DisplayRecipe(satellites, outputs));
            }
        }
        return List.copyOf(recipes);
    }

    record DisplayRecipe(List<ItemStack> satellites, List<ItemStack> outputs) {
        DisplayRecipe {
            satellites = satellites.stream().map(ItemStack::copy).toList();
            outputs = outputs.stream().map(ItemStack::copy).toList();
        }
    }
}
