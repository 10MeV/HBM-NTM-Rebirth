package com.hbm.ntm.client.screen;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.blockentity.EuvLithographyBlockEntity;
import com.hbm.ntm.fluid.HbmFluidGuiHelper;
import com.hbm.ntm.fluid.HbmFluidTank;
import com.hbm.ntm.menu.EuvLithographyMenu;
import com.hbm.ntm.network.ModMessages;
import com.hbm.ntm.recipe.GenericMachineRecipe;
import com.hbm.ntm.recipe.GenericMachineRecipeSelector;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import java.util.List;

public final class EuvLithographyScreen extends AbstractContainerScreen<EuvLithographyMenu> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(HbmNtm.MOD_ID,
            "textures/gui/processing/gui_euv_lithography.png");
    private static final ResourceLocation BARRIER = new ResourceLocation("minecraft", "textures/item/barrier.png");
    private long lastMaskCheck = Long.MIN_VALUE;
    private String mask;
    private GenericMachineRecipe recipe;
    private ItemStack maskIcon = LegacyGuiElements.templateFolderStack();
    private List<LegacyRecipeGhostRenderer.GhostEntry> waferPreview = List.of();
    public EuvLithographyScreen(EuvLithographyMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176; imageHeight = 215;
        inventoryLabelY = 123;
    }
    @Override protected void init() {
        super.init();
        mask = null;
        recipe = null;
        maskIcon = LegacyGuiElements.templateFolderStack();
        waferPreview = List.of();
    }
    @Override protected void renderBg(GuiGraphics graphics, float partial, int mouseX, int mouseY) {
        RenderSystem.setShaderColor(1, 1, 1, 1);
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        // Energy source strip x176,y0..63; destination is the fixed inner gauge x152,y18..81.
        int energy = scaled(menu.machine().getPower(), menu.machine().getMaxPower(), 64);
        if (energy > 0) graphics.blit(TEXTURE, leftPos + 152, topPos + 82 - energy,
                176, 64 - energy, 16, energy);
        for (int i = 0; i < 2; i++) renderTank(graphics, menu.machine().getAllTanks().get(i), 8 + i * 9, 40, 7, 40);
        // The white arrow (176,77,8,16) overlays the gray arrow starting at (119,34).
        int progress = scaled((long) (menu.machine().getRecipeProgress() * 1_000_000), 1_000_000, 16);
        if (progress > 0) graphics.blit(TEXTURE, leftPos + 119, topPos + 50 - progress,
                176, 93 - progress, 8, progress);
        updateMask();
        var waferSlot = menu.getSlot(EuvLithographyBlockEntity.WAFER_INPUT_SLOT);
        if (!waferSlot.hasItem() && !waferPreview.isEmpty()) {
            LegacyRecipeGhostRenderer.renderGhosts(graphics, TEXTURE, waferPreview);
        }
        if (!menu.machine().hasRecipeCycle() && isHovering(56, 34, 18, 18, mouseX, mouseY))
            graphics.fill(leftPos + 56, topPos + 34, leftPos + 74, topPos + 52, 0x55FFFFFF);
        graphics.renderItem(maskIcon, leftPos + 57, topPos + 35);
        if (recipe != null && !menu.machine().hasRequiredLight(recipe))
            drawBarrier(graphics, leftPos + 57, topPos + 35);
    }

    private static void drawBarrier(GuiGraphics graphics, int x, int y) {
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 300);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1, 1, 1, 0.65F);
        graphics.blit(BARRIER, x, y, 0, 0, 16, 16, 16, 16);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
        graphics.pose().popPose();
    }

    private List<Component> maskTooltip(GenericMachineRecipe maskRecipe) {
        var lines = maskRecipe.getDisplayLines(hasShiftDown());
        if (menu.machine().hasRequiredLight(maskRecipe)) return lines;
        var disabled = new java.util.ArrayList<>(lines);
        disabled.add(1, Component.translatable("gui.hbm_ntm_rebirth.euv.insufficient_light").withStyle(ChatFormatting.RED));
        return disabled;
    }

    private void updateMask() {
        String selection = menu.machine().selection();
        long now = menu.machine().getLevel().getGameTime();
        if (selection.equals(mask) && now >= lastMaskCheck && now - lastMaskCheck < 20) return;
        lastMaskCheck = now;
        mask = selection;
        var selected = menu.machine().selectedRecipe();
        if (recipe != selected) {
            recipe = selected;
            maskIcon = recipe == null ? LegacyGuiElements.templateFolderStack() : recipe.getIcon();
            waferPreview = recipe == null ? List.of() : recipe.getItemInputs().stream()
                    .flatMap(input -> input.displayStacks().stream())
                    .filter(EuvLithographyBlockEntity::isWaferInput)
                    .findFirst().map(stack -> LegacyRecipeGhostRenderer.singleGhost(leftPos, topPos,
                            menu.getSlot(EuvLithographyBlockEntity.WAFER_INPUT_SLOT), stack)).orElse(List.of());
        }
    }
    private void renderTank(GuiGraphics graphics, HbmFluidTank tank, int x, int y, int width, int height) {
        int fill = scaled(tank.getFill(), tank.getMaxFill(), height);
        if (fill == 0 || tank.isEmpty()) return;
        int tint = tank.getTankType().getGuiTint();
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(((tint >>> 16) & 255) / 255F, ((tint >>> 8) & 255) / 255F, (tint & 255) / 255F, 1);
        for (int dy = 0; dy < fill; dy += 16) {
            int tile = Math.min(16, fill - dy);
            graphics.blit(tank.getTankType().getTexture(), leftPos + x, topPos + y + height - dy - tile,
                    0, 16 - tile, width, tile, 16, 16);
        }
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
    }
    public static int scaled(long value, long capacity, int pixels) {
        if (capacity <= 0 || value <= 0 || pixels <= 0) return 0;
        return (int) Math.max(0, Math.min(pixels, Math.floor((double) Math.min(value, capacity) / capacity * pixels)));
    }
    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, playerInventoryTitle, 8, 123, 0x404040, false);
    }
    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partial);
        if (isHovering(56, 34, 18, 18, mouseX, mouseY)) {
            LegacyGuiElements.renderRecipeTooltip(graphics, font, recipe == null
                    ? List.of(Component.translatable("gui.recipe.setRecipe")) : maskTooltip(recipe), mouseX, mouseY);
        } else if (isHovering(152, 18, 16, 64, mouseX, mouseY)) {
            LegacyGuiElements.renderElectricityTooltip(graphics, font, mouseX, mouseY, leftPos + 152, topPos + 18,
                    16, 64, menu.machine().getPower(), menu.machine().getMaxPower());
        } else for (int i = 0; i < 2; i++) if (isHovering(8 + i * 9, 40, 7, 40, mouseX, mouseY)) {
            var tank = HbmFluidGuiHelper.snapshot(menu.machine().getAllTanks().get(i));
            LegacyGuiElements.renderFluidTooltip(graphics, font, tank, tank.tooltip(hasShiftDown()), mouseX, mouseY);
        }
        LegacyGuiElements.renderCleanroomWarning(graphics, font, leftPos, topPos, mouseX, mouseY, menu.cleanroomWarning());
        renderTooltip(graphics, mouseX, mouseY);
    }
    @Override public boolean mouseClicked(double x, double y, int button) {
        if (button == 0 && isHovering(56, 34, 18, 18, x, y)) {
            if (menu.machine().hasRecipeCycle()) return true;
            String original = menu.machine().selection();
            minecraft.setScreen(new GenericMachineRecipeSelectorScreen(title, this, original,
                    GenericMachineRecipeSelector.recipes(menu.machine().getLevel(), GenericMachineRecipe.Machine.EUV_LITHOGRAPHY, ItemStack.EMPTY),
                    true, true, selection -> {
                        if (!original.equals(selection) && !menu.machine().hasRecipeCycle())
                            ModMessages.sendTileControl(menu.machine().getBlockPos(),
                                GenericMachineRecipeSelector.selectionTag(selection));
                    }) {
                @Override protected boolean canChoose(GenericMachineRecipe candidate) {
                    return menu.machine().hasRequiredLight(candidate);
                }
                @Override protected void drawRecipeIcon(GuiGraphics graphics, GenericMachineRecipe candidate, int x, int y) {
                    super.drawRecipeIcon(graphics, candidate, x, y);
                    if (!canChoose(candidate)) drawBarrier(graphics, x, y);
                }
                @Override protected List<Component> recipeTooltip(GenericMachineRecipe candidate) {
                    return maskTooltip(candidate);
                }
            });
            return true;
        }
        return super.mouseClicked(x, y, button);
    }
}
