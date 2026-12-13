package com.hbm.ntm.client.screen;

import com.hbm.ntm.HbmNtm;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Legacy selector UI; recipe lookup and submission remain machine-specific. */
public abstract class LegacyRecipeSelectorScreen<R> extends Screen {
    private static final ResourceLocation TEXTURE = new ResourceLocation(HbmNtm.MOD_ID,
            "textures/gui/processing/gui_recipe_selector.png");
    private static final int IMAGE_WIDTH = 176;
    private static final int IMAGE_HEIGHT = 132;
    private static final int RECIPES_PER_PAGE = 40;

    private final Screen previousScreen;
    private final List<R> allRecipes;
    private final List<R> visibleRecipes = new ArrayList<>();
    private String selection;
    private int leftPos;
    private int topPos;
    private int page;
    private EditBox search;
    private boolean selectionSent;

    private final String nullRecipe;
    private final boolean highlightHelp;
    private final Consumer<String> submitSelection;

    protected LegacyRecipeSelectorScreen(Component title, Screen previousScreen, String selection, List<R> allRecipes,
            String nullRecipe, boolean highlightHelp, Consumer<String> submitSelection) {
        super(title);
        this.previousScreen = previousScreen;
        this.selection = selection;
        this.allRecipes = allRecipes;
        this.nullRecipe = nullRecipe;
        this.highlightHelp = highlightHelp;
        this.submitSelection = submitSelection;
        regenerateRecipes("");
    }

    protected final String currentSelection() { return selection; }

    protected boolean canChoose(R recipe) { return true; }

    protected void drawRecipeIcon(GuiGraphics graphics, R recipe, int x, int y) {
        graphics.renderItem(recipeIcon(recipe), x, y);
    }

    protected abstract String recipeName(R recipe);
    protected abstract ItemStack recipeIcon(R recipe);
    protected abstract List<Component> recipeTooltip(R recipe);
    protected abstract boolean matchesSearch(R recipe, String filter);

    @Override
    protected void init() {
        leftPos = (width - IMAGE_WIDTH) / 2;
        topPos = (height - IMAGE_HEIGHT) / 2;
        search = LegacyGuiElements.createLegacyTextField(font, leftPos + 28, topPos + 111, 102, 12, 32, "",
                0xFFFFFF);
        addRenderableWidget(search);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, IMAGE_WIDTH, IMAGE_HEIGHT);
        renderHighlights(graphics, mouseX, mouseY);
        renderRecipeIcons(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderHover(graphics, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (isInside(mouseX, mouseY, 152, 18, 16, 16)) {
            LegacyGuiElements.playClickSound();
            page = Math.max(0, page - 1);
            return true;
        }
        if (isInside(mouseX, mouseY, 152, 36, 16, 16)) {
            LegacyGuiElements.playClickSound();
            page = Math.min(maxPage(), page + 1);
            return true;
        }
        if (isInside(mouseX, mouseY, 151, 71, 18, 18)) {
            if (!nullRecipe.equals(selection)) {
                LegacyGuiElements.playClickSound();
                selection = nullRecipe;
            }
            return true;
        }
        if (isInside(mouseX, mouseY, 152, 90, 16, 16)) {
            sendSelection();
            minecraft.setScreen(previousScreen);
            return true;
        }
        if (isInside(mouseX, mouseY, 134, 108, 16, 16)) {
            search.setValue("");
            regenerateRecipes("");
            search.setFocused(true);
            return true;
        }
        int index = hoveredRecipeIndex(mouseX, mouseY);
        if (index >= 0 && index < visibleRecipes.size()) {
            R recipe = visibleRecipes.get(index);
            if (!canChoose(recipe)) return true;
            String clicked = recipeName(recipe);
            LegacyGuiElements.playClickSound();
            selection = clicked.equals(selection) ? nullRecipe : clicked;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        String previous = search.getValue();
        boolean typed = super.charTyped(codePoint, modifiers);
        if (!previous.equals(search.getValue())) {
            regenerateRecipes(search.getValue());
        }
        return typed;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == Minecraft.getInstance().options.keyInventory.getKey().getValue()) {
            sendSelection();
            minecraft.setScreen(previousScreen);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            search.setFocused(!search.isFocused());
            return true;
        }
        if (LegacyGuiElements.isLegacyPageKey(keyCode)) {
            page = LegacyGuiElements.applyLegacyPageKey(page, maxPage(), keyCode);
            return true;
        }
        String previous = search.getValue();
        boolean handled = super.keyPressed(keyCode, scanCode, modifiers);
        if (!previous.equals(search.getValue())) {
            regenerateRecipes(search.getValue());
        }
        return handled;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        page = LegacyGuiElements.applyLegacyPageScroll(page, maxPage(), delta);
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void removed() {
        sendSelection();
        super.removed();
    }

    private void renderHighlights(GuiGraphics graphics, int mouseX, int mouseY) {
        if (search != null && search.isFocused()) {
            graphics.blit(TEXTURE, leftPos + 26, topPos + 108, 0, 132, 106, 16);
        }
        if (isInside(mouseX, mouseY, 152, 18, 16, 16)) {
            graphics.blit(TEXTURE, leftPos + 152, topPos + 18, 176, 0, 16, 16);
        }
        if (isInside(mouseX, mouseY, 152, 36, 16, 16)) {
            graphics.blit(TEXTURE, leftPos + 152, topPos + 36, 176, 16, 16, 16);
        }
        if (isInside(mouseX, mouseY, 152, 90, 16, 16)) {
            graphics.blit(TEXTURE, leftPos + 152, topPos + 90, 176, 32, 16, 16);
        }
        if (isInside(mouseX, mouseY, 134, 108, 16, 16)) {
            graphics.blit(TEXTURE, leftPos + 134, topPos + 108, 176, 48, 16, 16);
        }
        if (highlightHelp && isInside(mouseX, mouseY, 8, 108, 16, 16)) {
            graphics.blit(TEXTURE, leftPos + 8, topPos + 108, 176, 64, 16, 16);
        }
    }

    private void renderRecipeIcons(GuiGraphics graphics) {
        for (int i = page * 8; i < page * 8 + RECIPES_PER_PAGE && i < visibleRecipes.size(); i++) {
            R recipe = visibleRecipes.get(i);
            int index = i - page * 8;
            int x = 7 + 18 * (index % 8);
            int y = 17 + 18 * (index / 8);
            if (recipeName(recipe).equals(selection)) {
                graphics.blit(TEXTURE, leftPos + x, topPos + y, 192, 0, 18, 18);
            }
            drawRecipeIcon(graphics, recipe, leftPos + x + 1, topPos + y + 1);
        }
        R selectedRecipe = selectedRecipe();
        if (selectedRecipe != null) {
            drawRecipeIcon(graphics, selectedRecipe, leftPos + 153, topPos + 72);
        }
    }

    private void renderHover(GuiGraphics graphics, int mouseX, int mouseY) {
        int index = hoveredRecipeIndex(mouseX, mouseY);
        if (index >= 0 && index < visibleRecipes.size()) {
            LegacyGuiElements.renderRecipeTooltip(graphics, font, recipeTooltip(visibleRecipes.get(index)), mouseX,
                    mouseY);
        } else if (isInside(mouseX, mouseY, 151, 71, 18, 18) && selectedRecipe() != null) {
            LegacyGuiElements.renderRecipeTooltip(graphics, font, recipeTooltip(selectedRecipe()), mouseX, mouseY);
        } else if (isInside(mouseX, mouseY, 152, 90, 16, 16)) {
            graphics.renderTooltip(font, Component.translatable("text.hbm_ntm_rebirth.7d9eb7acb13e"), mouseX, mouseY);
        } else if (isInside(mouseX, mouseY, 134, 108, 16, 16)) {
            graphics.renderTooltip(font, Component.translatable("text.hbm_ntm_rebirth.3b7ea51793e9"), mouseX, mouseY);
        } else if (isInside(mouseX, mouseY, 8, 108, 16, 16)) {
            graphics.renderTooltip(font, Component.translatable("text.hbm_ntm_rebirth.296b6da8660f")
                    .withStyle(ChatFormatting.ITALIC), mouseX, mouseY);
        }
    }

    private void regenerateRecipes(String filter) {
        visibleRecipes.clear();
        for (R recipe : allRecipes) {
            if (matchesSearch(recipe, filter)) {
                visibleRecipes.add(recipe);
            }
        }
        page = 0;
    }

    private int hoveredRecipeIndex(double mouseX, double mouseY) {
        if (!isInside(mouseX, mouseY, 7, 17, 144, 90)) {
            return -1;
        }
        int relX = (int) mouseX - leftPos - 7;
        int relY = (int) mouseY - topPos - 17;
        return page * 8 + (relY / 18) * 8 + relX / 18;
    }

    private int maxPage() {
        return Math.max(0, (int) Math.ceil(Math.max(0, visibleRecipes.size() - RECIPES_PER_PAGE) / 8.0D));
    }

    private boolean isInside(double mouseX, double mouseY, int x, int y, int width, int height) {
        return LegacyGuiElements.checkClick(mouseX, mouseY, leftPos, topPos, x, y, width, height);
    }

    protected R selectedRecipe() {
        return allRecipes.stream().filter(recipe -> recipeName(recipe).equals(selection)).findFirst().orElse(null);
    }

    private void sendSelection() {
        if (selectionSent) {
            return;
        }
        selectionSent = true;
        submitSelection.accept(selection);
    }
}
