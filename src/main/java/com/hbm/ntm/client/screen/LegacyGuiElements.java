package com.hbm.ntm.client.screen;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.tile.LegacyUpgradeInfoProvider;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidGuiHelper;
import com.hbm.ntm.item.ItemMachineUpgrade.UpgradeType;
import com.hbm.ntm.registry.ModItems;
import com.hbm.ntm.util.HbmMathUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

public final class LegacyGuiElements {
    private static final ResourceLocation GUI_UTILITY = new ResourceLocation(HbmNtm.MOD_ID,
            "textures/gui/gui_utility.png");
    private static final ResourceLocation ROUND_SMALL_GAUGE = new ResourceLocation(HbmNtm.MOD_ID,
            "textures/gui/gauges/small_round.png");
    private static final List<UpgradeType> UPGRADE_INFO_ORDER = List.of(
            UpgradeType.SPEED,
            UpgradeType.EFFECT,
            UpgradeType.POWER,
            UpgradeType.AFTERBURN,
            UpgradeType.OVERDRIVE,
            UpgradeType.FORTUNE,
            UpgradeType.SMELTER,
            UpgradeType.NULLIFIER,
            UpgradeType.SHREDDER,
            UpgradeType.CENTRIFUGE,
            UpgradeType.GAS_CENTRIFUGE,
            UpgradeType.CRYSTALLIZER,
            UpgradeType.SCREM,
            UpgradeType.STACK,
            UpgradeType.EJECTOR);

    public static final int STANDARD_COLOR_BACKGROUND = -0xFEFFFF0;
    public static final int STANDARD_COLOR_LINE0 = 0x505000FF;
    public static final int STANDARD_COLOR_LINE1 = (STANDARD_COLOR_LINE0 & 0xFEFEFE) >> 1
            | STANDARD_COLOR_LINE0 & -0xFEFEFE;
    public static final int RECIPE_COLOR_LINE0 = 0xFFFF8000;
    public static final int RECIPE_COLOR_LINE1 = 0xFFFFFF00;
    public static final int PNEUMO_COLOR_LINE0 = 0xD57C4F;
    public static final int PNEUMO_COLOR_LINE1 = 0xAB4223;
    public static final int STANDARD_HEADER_OFFSET = 2;
    public static final int STANDARD_LINE_DIST = 10;

    private LegacyGuiElements() {
    }

    /** GUI line with a framebuffer-pixel width, independent of driver GL line support. */
    public static void drawPolyline(GuiGraphics graphics, float[] x, float[] y, float width, int color) {
        if (x.length != y.length || x.length < 2) {
            return;
        }
        graphics.flush();
        float scale = (float) Minecraft.getInstance().getWindow().getGuiScale();
        float[] shaderColor = RenderSystem.getShaderColor().clone();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        Matrix4f pose = graphics.pose().last().pose();
        var buffer = graphics.bufferSource().getBuffer(RenderType.gui());
        for (int i = 1; i < x.length; i++) {
            float dx = x[i] - x[i - 1];
            float dy = y[i] - y[i - 1];
            float length = (float) Math.sqrt(dx * dx + dy * dy);
            if (length == 0.0F) {
                continue;
            }
            float sideX = -dy * width / (2.0F * length * scale);
            float sideY = dx * width / (2.0F * length * scale);
            buffer.vertex(pose, x[i - 1] + sideX, y[i - 1] + sideY, 0).color(color).endVertex();
            buffer.vertex(pose, x[i] + sideX, y[i] + sideY, 0).color(color).endVertex();
            buffer.vertex(pose, x[i] - sideX, y[i] - sideY, 0).color(color).endVertex();
            buffer.vertex(pose, x[i - 1] - sideX, y[i - 1] - sideY, 0).color(color).endVertex();
        }
        graphics.flush();
        RenderSystem.setShaderColor(shaderColor[0], shaderColor[1], shaderColor[2], shaderColor[3]);
    }

    /** GUI line with a framebuffer-pixel width, independent of driver GL line support. */
    public static void drawLine(GuiGraphics graphics, float x, float y, float endX, float endY,
            float width, int color) {
        float dx = endX - x;
        float dy = endY - y;
        float length = (float) Math.sqrt(dx * dx + dy * dy);
        if (length == 0.0F) {
            return;
        }
        graphics.flush();
        float scale = (float) Minecraft.getInstance().getWindow().getGuiScale();
        float sideX = -dy * width / (2.0F * length * scale);
        float sideY = dx * width / (2.0F * length * scale);
        float[] shaderColor = RenderSystem.getShaderColor().clone();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        Matrix4f pose = graphics.pose().last().pose();
        var buffer = graphics.bufferSource().getBuffer(RenderType.gui());
        buffer.vertex(pose, x + sideX, y + sideY, 0).color(color).endVertex();
        buffer.vertex(pose, endX + sideX, endY + sideY, 0).color(color).endVertex();
        buffer.vertex(pose, endX - sideX, endY - sideY, 0).color(color).endVertex();
        buffer.vertex(pose, x - sideX, y - sideY, 0).color(color).endVertex();
        graphics.flush();
        RenderSystem.setShaderColor(shaderColor[0], shaderColor[1], shaderColor[2], shaderColor[3]);
    }

    public static void drawSmoothGauge(GuiGraphics graphics, int x, int y, double progress, double tipLength,
            double backLength, double backSide, int color) {
        drawSmoothGauge(graphics, x, y, progress, tipLength, backLength, backSide, color, 0x000000);
    }

    public static void drawSmoothGauge(GuiGraphics graphics, int x, int y, double progress, double tipLength,
            double backLength, double backSide, int color, int colorOuter) {
        double clamped = Mth.clamp(progress, 0.0D, 1.0D);
        double angle = (-clamped * 270.0D - 45.0D) * Mth.DEG_TO_RAD;
        double sin = Math.sin(angle);
        double cos = Math.cos(angle);

        double tipX = tipLength * sin;
        double tipY = tipLength * cos;
        double leftX = backSide * cos - backLength * sin;
        double leftY = -backLength * cos - backSide * sin;
        double rightX = -backSide * cos - backLength * sin;
        double rightY = -backLength * cos + backSide * sin;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        Matrix4f pose = graphics.pose().last().pose();
        Tesselator tesselator = Tesselator.getInstance();
        BufferBuilder builder = tesselator.getBuilder();
        builder.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        vertex(builder, pose, x + tipX * 1.5D, y + tipY * 1.5D, colorOuter);
        vertex(builder, pose, x + leftX * 1.5D, y + leftY * 1.5D, colorOuter);
        vertex(builder, pose, x + rightX * 1.5D, y + rightY * 1.5D, colorOuter);
        vertex(builder, pose, x + tipX, y + tipY, color);
        vertex(builder, pose, x + leftX, y + leftY, color);
        vertex(builder, pose, x + rightX, y + rightY, color);
        tesselator.end();
        RenderSystem.disableBlend();
    }

    /**
     * Draws the continuous linear pointer used by the legacy reactor tank gauges.
     * The geometry and its deliberately asymmetric outer stroke mirror
     * {@code GUIElements#drawSmoothLinearGauge} from 1.7.10.
     */
    public static void drawSmoothLinearGauge(GuiGraphics graphics, int x, int y, double progress,
            double tipLength, double backLength, double backSide, double scale, float rotation, int color) {
        drawSmoothLinearGauge(graphics, x, y, progress, tipLength, backLength, backSide, scale, rotation, color,
                0x000000);
    }

    public static void drawSmoothLinearGauge(GuiGraphics graphics, int x, int y, double progress,
            double tipLength, double backLength, double backSide, double scale, float rotation, int color,
            int colorOuter) {
        double clampedScale = Math.max(scale, 1.0D);
        double travel = Mth.clamp(progress, 0.0D, 1.0D) * clampedScale;
        double angle = -rotation * Mth.DEG_TO_RAD;
        double sin = Math.sin(angle);
        double cos = Math.cos(angle);

        double tipX = tipLength * sin;
        double tipY = -tipLength * cos;
        double rightX = -backSide * cos;
        double rightY = backSide * sin;
        double backRightX = -backSide * cos - backLength * sin;
        double backRightY = backSide * sin + backLength * cos;
        double backLeftX = backSide * cos - backLength * sin;
        double backLeftY = -backSide * sin + backLength * cos;
        double leftX = backSide * cos;
        double leftY = -backSide * sin;
        double deltaX = travel * cos;
        double deltaY = travel * sin;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        Matrix4f pose = graphics.pose().last().pose();
        Tesselator tesselator = Tesselator.getInstance();
        BufferBuilder builder = tesselator.getBuilder();
        builder.begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
        vertex(builder, pose, x + deltaX + tipX * 1.5D, y + deltaY + tipY * 1.5D, colorOuter);
        vertex(builder, pose, x + deltaX + rightX * 1.5D, y + deltaY + rightY * 1.5D, colorOuter);
        vertex(builder, pose, x + deltaX + backRightX * 1.5D, y + deltaY + backRightY, colorOuter);
        vertex(builder, pose, x + deltaX + backLeftX * 1.5D, y + deltaY + backLeftY, colorOuter);
        vertex(builder, pose, x + deltaX + leftX * 1.5D, y + deltaY + leftY * 1.5D, colorOuter);
        tesselator.end();

        builder.begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
        vertex(builder, pose, x + deltaX + tipX, y + deltaY + tipY, color);
        vertex(builder, pose, x + deltaX + rightX, y + deltaY + rightY, color);
        vertex(builder, pose, x + deltaX + backRightX, y + deltaY + backRightY, color);
        vertex(builder, pose, x + deltaX + backLeftX, y + deltaY + backLeftY, color);
        vertex(builder, pose, x + deltaX + leftX, y + deltaY + leftY, color);
        tesselator.end();
        RenderSystem.disableBlend();
    }

    /**
     * Draws the 270-degree textured sweep used by the legacy gas-turbine RPM dial.
     * It intentionally clips one source texture through continuously calculated
     * triangles instead of selecting a discrete frame from a sprite strip.
     */
    public static void drawSmoothTextureCircle(GuiGraphics graphics, ResourceLocation texture, int x, int y,
            int textureX, int textureY, int width, int height, double progress, int textureWidth,
            int textureHeight) {
        double clamped = Mth.clamp(progress, 0.0D, 1.0D);
        double angle = -clamped * 270.0D;
        double theta = (angle - 135.0D) * Mth.DEG_TO_RAD;
        int addons = angle >= -180.0D && angle < -90.0D ? 1 : angle >= -270.0D && angle < -180.0D ? 2 : 0;
        double targetX;
        double targetY;
        if (angle >= -90.0D) {
            targetX = -1.0D;
            targetY = -Math.tan(theta);
        } else if (angle > -180.0D && angle < -90.0D && angle != -135.0D) {
            targetX = Math.tan(Math.PI / 2.0D - theta);
            targetY = 1.0D;
        } else if (angle <= -180.0D) {
            targetX = 1.0D;
            targetY = Math.tan(theta);
        } else {
            targetX = 0.0D;
            targetY = 1.0D;
        }

        double midX = width / 2.0D;
        double midY = height / 2.0D;
        targetX *= midX;
        targetY *= midY;
        Matrix4f pose = graphics.pose().last().pose();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, texture);
        drawTexturedTriangle(pose, x, y + height, textureX, textureY + height,
                x + midX, y + midY, textureX + midX, textureY + midY,
                addons == 0 ? x + targetX + midX : x, addons == 0 ? y - targetY + midY : y,
                addons == 0 ? textureX + targetX + midX : textureX,
                addons == 0 ? textureY - targetY + midY : textureY, textureWidth, textureHeight);
        if (addons >= 1) {
            drawTexturedTriangle(pose, x, y, textureX, textureY,
                    x + midX, y + midY, textureX + midX, textureY + midY,
                    addons == 2 ? x + width : x + targetX + midX,
                    addons == 2 ? y : y - targetY + midY,
                    addons == 2 ? textureX + width : textureX + targetX + midX,
                    addons == 2 ? textureY : textureY - targetY + midY, textureWidth, textureHeight);
        }
        if (addons == 2) {
            drawTexturedTriangle(pose, x + width, y, textureX + width, textureY,
                    x + midX, y + midY, textureX + midX, textureY + midY,
                    x + targetX + midX, y - targetY + midY,
                    textureX + targetX + midX, textureY - targetY + midY, textureWidth, textureHeight);
        }
        RenderSystem.disableBlend();
    }

    public static void renderRoundSmallGauge(GuiGraphics graphics, int x, int y, double progress) {
        renderLegacyGauge(graphics, ROUND_SMALL_GAUGE, x, y, 18, 18, 13, progress);
    }

    public static void renderRoundSmallGauge(GuiGraphics graphics, int x, int y, double progress, float layer) {
        renderLegacyGauge(graphics, ROUND_SMALL_GAUGE, x, y, 18, 18, 13, progress, layer);
    }

    public static void renderLegacyGauge(GuiGraphics graphics, ResourceLocation texture, int x, int y, int width,
            int height, int frames, double progress) {
        renderLegacyGauge(graphics, texture, x, y, width, height, frames, progress, 0.0F);
    }

    public static void renderLegacyGauge(GuiGraphics graphics, ResourceLocation texture, int x, int y, int width,
            int height, int frames, double progress, float layer) {
        int boundedFrames = Math.max(1, frames);
        int frame = Mth.clamp((int) Math.round((boundedFrames - 1) * progress), 0, boundedFrames - 1);
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(0.0F, 0.0F, layer);
        graphics.blit(texture, x, y, 0, frame * height, width, height, width, height * boundedFrames);
        pose.popPose();
    }

    public static void renderTooltip(GuiGraphics graphics, Font font, List<Component> lines, int mouseX, int mouseY) {
        renderTooltip(graphics, font, lines, mouseX, mouseY, STANDARD_HEADER_OFFSET, STANDARD_LINE_DIST,
                STANDARD_COLOR_BACKGROUND, STANDARD_COLOR_BACKGROUND, STANDARD_COLOR_LINE0, STANDARD_COLOR_LINE1);
    }

    public static void renderTextTooltip(GuiGraphics graphics, Font font, int mouseX, int mouseY, String... lines) {
        renderTooltip(graphics, font, textComponents(lines), mouseX, mouseY);
    }

    public static void renderTextTooltip(GuiGraphics graphics, Font font, Iterable<String> lines, int mouseX,
            int mouseY) {
        renderTooltip(graphics, font, textComponents(lines), mouseX, mouseY);
    }

    public static void renderRecipeTooltip(GuiGraphics graphics, Font font, List<Component> lines, int mouseX,
            int mouseY) {
        renderTooltip(graphics, font, lines, mouseX, mouseY, 6, STANDARD_LINE_DIST, STANDARD_COLOR_BACKGROUND,
                STANDARD_COLOR_BACKGROUND, RECIPE_COLOR_LINE0, RECIPE_COLOR_LINE1);
    }

    public static void renderFluidTooltip(GuiGraphics graphics, Font font, HbmFluidGuiHelper.TankData tank,
            List<Component> lines, int mouseX, int mouseY) {
        renderFluidTooltip(graphics, font, tank == null ? null : tank.type(), lines, mouseX, mouseY);
    }

    public static void renderFluidTooltip(GuiGraphics graphics, Font font, HbmFluidGuiHelper.TankSnapshot tank,
            List<Component> lines, int mouseX, int mouseY) {
        renderFluidTooltip(graphics, font, tank == null ? null : tank.type(), lines, mouseX, mouseY);
    }

    public static void renderFluidTooltip(GuiGraphics graphics, Font font, FluidType type, List<Component> lines,
            int mouseX, int mouseY) {
        int color0 = type == null ? 0xFFFFFFFF : type.getColor();
        int red = (color0 >> 16) & 0xFF;
        int green = (color0 >> 8) & 0xFF;
        int blue = color0 & 0xFF;
        int add = (red + green + blue) / 3 > 0x80 ? -0x40 : 0x40;
        int color1 = color(Mth.clamp(red + add, 0, 255), Mth.clamp(green + add, 0, 255),
                Mth.clamp(blue + add, 0, 255));
        renderTooltip(graphics, font, lines, mouseX, mouseY, 6, STANDARD_LINE_DIST, STANDARD_COLOR_BACKGROUND,
                STANDARD_COLOR_BACKGROUND, color0 | 0xFF000000, color1 | 0xFF000000);
    }

    public static void renderPneumoTooltip(GuiGraphics graphics, Font font, List<Component> lines, int mouseX,
            int mouseY) {
        renderTooltip(graphics, font, lines, mouseX, mouseY, STANDARD_HEADER_OFFSET, STANDARD_LINE_DIST,
                STANDARD_COLOR_BACKGROUND, STANDARD_COLOR_BACKGROUND, PNEUMO_COLOR_LINE0, PNEUMO_COLOR_LINE1);
    }

    public static boolean isMouseOver(int mouseX, int mouseY, int x, int y, int width, int height) {
        return x <= mouseX && x + width > mouseX && y < mouseY && y + height >= mouseY;
    }

    public static boolean isMouseOver(double mouseX, double mouseY, int x, int y, int width, int height) {
        // GameRenderer truncates the scaled cursor for render(), while clicks retain fractions.
        // Use the same pixel for both so a click at y + 0.5 cannot select the next button.
        return isMouseOver((int) mouseX, (int) mouseY, x, y, width, height);
    }

    public static boolean checkClick(int mouseX, int mouseY, int guiLeft, int guiTop, int left, int top, int width,
            int height) {
        return isMouseOver(mouseX, mouseY, guiLeft + left, guiTop + top, width, height);
    }

    public static boolean checkClick(double mouseX, double mouseY, int guiLeft, int guiTop, int left, int top,
            int width, int height) {
        return isMouseOver(mouseX, mouseY, guiLeft + left, guiTop + top, width, height);
    }

    public static void renderInfoTooltip(GuiGraphics graphics, Font font, int mouseX, int mouseY, int x, int y,
            int width, int height, List<Component> lines) {
        if (isMouseOver(mouseX, mouseY, x, y, width, height)) {
            renderTooltip(graphics, font, lines, mouseX, mouseY);
        }
    }

    public static void renderInfoTooltip(GuiGraphics graphics, Font font, int mouseX, int mouseY, int x, int y,
            int width, int height, Component... lines) {
        renderInfoTooltip(graphics, font, mouseX, mouseY, x, y, width, height, List.of(lines));
    }

    public static void renderInfoTextTooltip(GuiGraphics graphics, Font font, int mouseX, int mouseY, int x, int y,
            int width, int height, String... lines) {
        renderInfoTooltip(graphics, font, mouseX, mouseY, x, y, width, height, textComponents(lines));
    }

    public static void renderElectricityTooltip(GuiGraphics graphics, Font font, int mouseX, int mouseY, int x, int y,
            int width, int height, long power, long maxPower) {
        renderInfoTooltip(graphics, font, mouseX, mouseY, x, y, width, height,
                Component.literal(HbmMathUtil.getShortNumber(power) + "/" + HbmMathUtil.getShortNumber(maxPower)
                        + "HE"));
    }

    // A vanilla slot can extend one pixel into an adjacent legacy gauge.
    public static boolean hasItemTooltip(@Nullable Slot hoveredSlot, ItemStack carried) {
        return carried.isEmpty() && hoveredSlot != null && hoveredSlot.hasItem();
    }

    // Keep the legacy mode lines attached to the item when the tooltip wraps or moves at a screen edge.
    public static List<Component> withPatternMode(List<Component> itemLines, Component mode) {
        if (mode.getString().isEmpty()) {
            return itemLines;
        }
        List<Component> lines = new ArrayList<>(itemLines);
        lines.add(Component.translatable("text.hbm_ntm_rebirth.3bee845f04ae").withStyle(ChatFormatting.RED));
        lines.add(mode.copy().withStyle(ChatFormatting.YELLOW));
        return lines;
    }

    public static List<Component> getUpgradeInfo(Object provider) {
        if (provider instanceof LegacyUpgradeInfoProvider upgradeInfo) {
            return getUpgradeInfo(upgradeInfo);
        }
        return List.of();
    }

    public static List<Component> getUpgradeInfo(LegacyUpgradeInfoProvider provider) {
        if (provider == null) {
            return List.of();
        }
        Map<UpgradeType, Integer> validUpgrades = provider.getValidUpgrades();
        if (validUpgrades == null || validUpgrades.isEmpty()) {
            return List.of();
        }

        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("upgrade.gui.title"));
        for (UpgradeType type : UPGRADE_INFO_ORDER) {
            Integer maxLevel = validUpgrades.get(type);
            // The compatibility map is also used by the machine's upgrade calculation.
            // Zero is not an item tier; providers may legitimately refuse an effect tooltip for it.
            if (maxLevel != null && maxLevel > 0) {
                lines.add(upgradeInfoLine(type, maxLevel));
            }
        }
        return lines;
    }

    public static void renderUpgradeInfoTooltip(GuiGraphics graphics, Font font, int mouseX, int mouseY, int x, int y,
            int width, int height, Object provider) {
        renderInfoTooltip(graphics, font, mouseX, mouseY, x, y, width, height, getUpgradeInfo(provider));
    }

    public static void renderCustomInfoTooltip(GuiGraphics graphics, Font font, int mouseX, int mouseY, int x, int y,
            int width, int height, int tooltipX, int tooltipY, List<Component> lines) {
        if (isMouseOver(mouseX, mouseY, x, y, width, height)) {
            renderTooltip(graphics, font, lines, tooltipX, tooltipY);
        }
    }

    public static void renderCustomInfoTooltip(GuiGraphics graphics, Font font, int mouseX, int mouseY, int x, int y,
            int width, int height, int tooltipX, int tooltipY, Component... lines) {
        renderCustomInfoTooltip(graphics, font, mouseX, mouseY, x, y, width, height, tooltipX, tooltipY,
                List.of(lines));
    }

    public static void renderCustomInfoTextTooltip(GuiGraphics graphics, Font font, int mouseX, int mouseY, int x,
            int y, int width, int height, int tooltipX, int tooltipY, String... lines) {
        renderCustomInfoTooltip(graphics, font, mouseX, mouseY, x, y, width, height, tooltipX, tooltipY,
                textComponents(lines));
    }

    public static void renderCustomInfoStat(GuiGraphics graphics, Font font, int mouseX, int mouseY, int x, int y,
            int width, int height, int tooltipX, int tooltipY, List<Component> lines) {
        renderCustomInfoTooltip(graphics, font, mouseX, mouseY, x, y, width, height, tooltipX, tooltipY, lines);
    }

    public static void renderCustomInfoStat(GuiGraphics graphics, Font font, int mouseX, int mouseY, int x, int y,
            int width, int height, int tooltipX, int tooltipY, Component... lines) {
        renderCustomInfoTooltip(graphics, font, mouseX, mouseY, x, y, width, height, tooltipX, tooltipY, lines);
    }

    public static void renderCustomInfoTextStat(GuiGraphics graphics, Font font, int mouseX, int mouseY, int x, int y,
            int width, int height, int tooltipX, int tooltipY, String... lines) {
        renderCustomInfoTooltip(graphics, font, mouseX, mouseY, x, y, width, height, tooltipX, tooltipY,
                textComponents(lines));
    }

    public static void renderCleanroomWarning(GuiGraphics graphics, Font font, int left, int top,
            int mouseX, int mouseY, com.hbm.ntm.menu.CleanroomWarningSlot warning) {
        if (!warning.visible()) return;
        int x = left - 16, y = top + 16;
        renderInfoPanel(graphics, x, y, 6);
        if (mouseX >= x && mouseX < left && mouseY >= y && mouseY < y + 16)
            graphics.renderTooltip(font, Component.translatable(warning.tooltipKey()), mouseX, mouseY);
    }

    public static void renderInfoPanel(GuiGraphics graphics, int x, int y, int type) {
        int u;
        int v;
        int width;
        int height;
        switch (type) {
            case 0 -> {
                u = 0;
                v = 0;
                width = 8;
                height = 8;
            }
            case 1 -> {
                u = 0;
                v = 8;
                width = 8;
                height = 8;
            }
            case 2 -> {
                u = 8;
                v = 0;
                width = 16;
                height = 16;
            }
            case 3 -> {
                u = 24;
                v = 0;
                width = 16;
                height = 16;
            }
            case 4 -> {
                u = 0;
                v = 16;
                width = 8;
                height = 8;
            }
            case 5 -> {
                u = 0;
                v = 24;
                width = 8;
                height = 8;
            }
            case 6 -> {
                u = 8;
                v = 16;
                width = 16;
                height = 16;
            }
            case 7 -> {
                u = 24;
                v = 16;
                width = 16;
                height = 16;
            }
            case 8 -> {
                u = 0;
                v = 32;
                width = 8;
                height = 8;
            }
            case 9 -> {
                u = 0;
                v = 40;
                width = 8;
                height = 8;
            }
            case 10 -> {
                u = 8;
                v = 32;
                width = 16;
                height = 16;
            }
            case 11 -> {
                u = 24;
                v = 32;
                width = 16;
                height = 16;
            }
            default -> {
                return;
            }
        }
        graphics.blit(GUI_UTILITY, x, y, u, v, width, height, 256, 256);
    }

    public static void renderItem(GuiGraphics graphics, ItemStack stack, int guiLeft, int guiTop, int x, int y) {
        renderItem(graphics, stack, guiLeft + x, guiTop + y);
    }

    public static void renderItem(GuiGraphics graphics, ItemStack stack, int guiLeft, int guiTop, int x, int y,
            float layer) {
        renderItem(graphics, stack, guiLeft + x, guiTop + y, layer);
    }

    public static void renderItem(GuiGraphics graphics, ItemStack stack, int x, int y) {
        if (!stack.isEmpty()) {
            graphics.renderItem(stack, x, y);
        }
    }

    public static void renderItem(GuiGraphics graphics, ItemStack stack, int x, int y, float layer) {
        if (stack.isEmpty()) {
            return;
        }
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(0.0F, 0.0F, layer);
        graphics.renderItem(stack, x, y);
        pose.popPose();
    }

    public static void renderItemWithLabel(GuiGraphics graphics, Font font, ItemStack stack, int x, int y,
            String label) {
        if (stack.isEmpty()) {
            return;
        }
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(0.0F, 0.0F, 200.0F);
        graphics.renderItem(stack, x, y);
        graphics.renderItemDecorations(font, stack, x, y, label);
        pose.popPose();
    }

    public static ItemStack templateFolderStack() {
        return new ItemStack(ModItems.TEMPLATE_FOLDER.get());
    }

    public static boolean isMouseOverSlot(Slot slot, int guiLeft, int guiTop, int mouseX, int mouseY) {
        return slot != null && slot.isActive()
                && checkClick(mouseX, mouseY, guiLeft, guiTop, slot.x, slot.y, 16, 16);
    }

    public static Slot getSlotAtPosition(List<? extends Slot> slots, int guiLeft, int guiTop, int mouseX, int mouseY) {
        if (slots == null) {
            return null;
        }
        for (Slot slot : slots) {
            if (isMouseOverSlot(slot, guiLeft, guiTop, mouseX, mouseY)) {
                return slot;
            }
        }
        return null;
    }

    public static void drawCenteredLabel(GuiGraphics graphics, Font font, Component text, int centerX, int y,
            int maxWidth, int color) {
        drawCenteredLabel(graphics, font, text.getVisualOrderText(), centerX, y, maxWidth, color);
    }

    public static void drawCenteredLabel(GuiGraphics graphics, Font font, String text, int centerX, int y,
            int maxWidth, int color) {
        int width = font.width(text);
        if (width <= maxWidth) {
            graphics.drawString(font, text, centerX - width / 2, y, color, false);
            return;
        }
        float scale = maxWidth / (float) width;
        graphics.pose().pushPose();
        graphics.pose().translate(centerX - width * scale / 2.0F, y, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.drawString(font, text, 0, 0, color, false);
        graphics.pose().popPose();
    }

    public static void drawCenteredLabel(GuiGraphics graphics, Font font, FormattedCharSequence text, int centerX,
            int y, int maxWidth, int color) {
        int width = font.width(text);
        if (width <= maxWidth) {
            graphics.drawString(font, text, centerX - width / 2, y, color, false);
            return;
        }
        float scale = maxWidth / (float) width;
        graphics.pose().pushPose();
        graphics.pose().translate(centerX - width * scale / 2.0F, y, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.drawString(font, text, 0, 0, color, false);
        graphics.pose().popPose();
    }

    static void renderStackChoices(GuiGraphics graphics, Font font, @Nullable Component title, List<ItemStack> stacks,
            int mouseX, int mouseY) {
        int count = stacks.size();
        if (count == 0) {
            return;
        }
        int selected = (int) (System.currentTimeMillis() / 1000L % count);
        List<List<StackTextPart>> lines = new ArrayList<>();
        if (title != null) {
            lines.add(List.of(StackTextPart.text(title)));
        }
        List<StackTextPart> icons = stacks.stream().map(StackTextPart::stack).toList();
        if (count < 10) {
            lines.add(icons);
        } else if (count < 24) {
            lines.add(icons.subList(0, count / 2));
            lines.add(icons.subList(count / 2, count));
        } else {
            int first = (int) Math.ceil(count / 3.0D);
            int second = (int) Math.ceil(count * 2.0D / 3.0D);
            lines.add(icons.subList(0, first));
            lines.add(icons.subList(first, second));
            lines.add(icons.subList(second, count));
        }
        lines.add(List.of(StackTextPart.text(stacks.get(selected).getHoverName())));
        // Legacy stackSize = 0 marked the current choice. In 1.20 it also hides the item.
        renderStackText(graphics, font, lines, mouseX, mouseY, count > 1 ? selected : -1);
    }

    public static void renderStackText(GuiGraphics graphics, Font font, List<List<StackTextPart>> lines, int mouseX,
            int mouseY) {
        renderStackText(graphics, font, lines, mouseX, mouseY, -1);
    }

    private static void renderStackText(GuiGraphics graphics, Font font, List<List<StackTextPart>> lines, int mouseX,
            int mouseY, int highlightedItem) {
        if (lines == null || lines.isEmpty()) {
            return;
        }

        int tooltipHeight = lines.size() > 1 ? STANDARD_HEADER_OFFSET : 0;
        int tooltipWidth = 0;
        for (List<StackTextPart> line : lines) {
            int lineWidth = 0;
            boolean hasStack = false;
            for (int i = 0; i < line.size(); i++) {
                StackTextPart part = line.get(i);
                if (part.item()) {
                    lineWidth += 18;
                    hasStack = true;
                } else {
                    lineWidth += font.width(part.text().getVisualOrderText());
                    if (i + 1 < line.size()) {
                        lineWidth += 2;
                    }
                }
            }
            tooltipWidth = Math.max(tooltipWidth, lineWidth);
            tooltipHeight += hasStack ? 18 : STANDARD_LINE_DIST;
        }

        int boundX = tooltipX(graphics, mouseX, tooltipWidth);
        int boundY = tooltipY(graphics, mouseY, tooltipHeight);

        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(0.0F, 0.0F, 400.0F);
        drawTooltipFrame(graphics, boundX, boundY, tooltipWidth, tooltipHeight, STANDARD_COLOR_BACKGROUND,
                STANDARD_COLOR_BACKGROUND, STANDARD_COLOR_LINE0, STANDARD_COLOR_LINE1);

        int lineY = boundY;
        int itemIndex = 0;
        for (int lineIndex = 0; lineIndex < lines.size(); lineIndex++) {
            List<StackTextPart> line = lines.get(lineIndex);
            boolean hasStack = line.stream().anyMatch(StackTextPart::item);
            int indent = 0;
            for (StackTextPart part : line) {
                if (part.item()) {
                    ItemStack stack = part.stack();
                    if (stack.isEmpty() || itemIndex == highlightedItem) {
                        graphics.fillGradient(boundX + indent - 1, lineY - 1, boundX + indent + 17, lineY + 17,
                                0xFFFF0000, 0xFFFF0000);
                        graphics.fillGradient(boundX + indent, lineY, boundX + indent + 16, lineY + 16,
                                0xFFB0B0B0, 0xFFB0B0B0);
                    }
                    if (!stack.isEmpty()) {
                        graphics.renderItem(stack, boundX + indent, lineY);
                        graphics.renderItemDecorations(font, stack, boundX + indent, lineY);
                    }
                    itemIndex++;
                    indent += 18;
                } else {
                    FormattedCharSequence text = part.text().getVisualOrderText();
                    graphics.drawString(font, text, boundX + indent, lineY + (hasStack ? 4 : 0), 0xFFFFFFFF, true);
                    indent += font.width(text) + 2;
                }
            }
            if (lineIndex == 0) {
                lineY += STANDARD_HEADER_OFFSET;
            }
            lineY += hasStack ? 18 : STANDARD_LINE_DIST;
        }
        pose.popPose();
    }

    public static void playClickSound() {
        playClickSound(1.0F);
    }

    public static void playClickSound(float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, pitch));
    }

    public static EditBox createLegacyTextField(Font font, int x, int y, int width, int height, int maxLength,
            String value) {
        return createLegacyTextField(font, x, y, width, height, maxLength, value, 0x00FF00, 0x00FF00);
    }

    public static EditBox createLegacyTextField(Font font, int x, int y, int width, int height, int maxLength,
            String value, int textColor) {
        return createLegacyTextField(font, x, y, width, height, maxLength, value, textColor, textColor);
    }

    public static EditBox createLegacyTextField(Font font, int x, int y, int width, int height, int maxLength,
            String value, int textColor, int disabledTextColor) {
        EditBox field = new EditBox(font, x, y, width, height, Component.empty());
        configureLegacyTextField(field, maxLength, value, textColor, disabledTextColor);
        return field;
    }

    public static EditBox configureLegacyTextField(EditBox field, int maxLength, String value) {
        return configureLegacyTextField(field, maxLength, value, 0x00FF00, 0x00FF00);
    }

    public static EditBox configureLegacyTextField(EditBox field, int maxLength, String value, int textColor,
            int disabledTextColor) {
        field.setTextColor(textColor);
        field.setTextColorUneditable(disabledTextColor);
        field.setBordered(false);
        field.setMaxLength(maxLength);
        field.setValue(value == null ? "" : value);
        return field;
    }

    static void unfocusTextFieldOutside(ContainerEventHandler screen, double mouseX, double mouseY) {
        if (screen.getFocused() instanceof EditBox field && !field.isMouseOver(mouseX, mouseY)) {
            screen.setFocused(null);
        }
    }

    // Printable characters arrive in charTyped, after container shortcuts such as inventory E.
    static boolean handleTextFieldKey(@Nullable GuiEventListener focused, int keyCode, int scanCode, int modifiers) {
        if (!(focused instanceof EditBox field) || !field.canConsumeInput()
                || keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_TAB) {
            return false;
        }
        field.keyPressed(keyCode, scanCode, modifiers);
        return true;
    }

    public static int applyLegacyPageScroll(int page, int maxPage, double delta) {
        if (delta > 0.0D) {
            return Math.max(0, page - 1);
        }
        if (delta < 0.0D) {
            return Math.min(Math.max(0, maxPage), page + 1);
        }
        return Mth.clamp(page, 0, Math.max(0, maxPage));
    }

    public static boolean isLegacyPageKey(int keyCode) {
        return keyCode == GLFW.GLFW_KEY_UP
                || keyCode == GLFW.GLFW_KEY_DOWN
                || keyCode == GLFW.GLFW_KEY_PAGE_UP
                || keyCode == GLFW.GLFW_KEY_PAGE_DOWN
                || keyCode == GLFW.GLFW_KEY_HOME
                || keyCode == GLFW.GLFW_KEY_END;
    }

    public static int applyLegacyPageKey(int page, int maxPage, int keyCode) {
        int boundedMax = Math.max(0, maxPage);
        return switch (keyCode) {
            case GLFW.GLFW_KEY_UP -> Math.max(0, page - 1);
            case GLFW.GLFW_KEY_DOWN -> Math.min(boundedMax, page + 1);
            case GLFW.GLFW_KEY_PAGE_UP -> Math.max(0, page - 5);
            case GLFW.GLFW_KEY_PAGE_DOWN -> Math.min(boundedMax, page + 5);
            case GLFW.GLFW_KEY_HOME -> 0;
            case GLFW.GLFW_KEY_END -> boundedMax;
            default -> Mth.clamp(page, 0, boundedMax);
        };
    }

    public static void renderTooltip(GuiGraphics graphics, Font font, List<Component> lines, int mouseX, int mouseY,
            int headerOffset, int lineDist, int background0, int background1, int line0, int line1) {
        if (lines == null || lines.isEmpty()) {
            return;
        }
        List<FormattedCharSequence> visualLines = lines.stream().map(Component::getVisualOrderText).toList();
        int tooltipWidth = 0;
        for (FormattedCharSequence line : visualLines) {
            tooltipWidth = Math.max(tooltipWidth, font.width(line));
        }

        int tooltipHeight = 6 + headerOffset;
        if (visualLines.size() > 1) {
            tooltipHeight += 2 + (visualLines.size() - 1) * lineDist;
        }

        int boundX = tooltipX(graphics, mouseX, tooltipWidth);
        int boundY = tooltipY(graphics, mouseY, tooltipHeight);

        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(0.0F, 0.0F, 400.0F);
        drawTooltipFrame(graphics, boundX, boundY, tooltipWidth, tooltipHeight, background0, background1, line0,
                line1);

        int textY = boundY;
        for (int i = 0; i < visualLines.size(); i++) {
            graphics.drawString(font, visualLines.get(i), boundX, textY, 0xFFFFFFFF, true);
            if (i == 0) {
                textY += headerOffset;
            }
            textY += lineDist;
        }
        pose.popPose();
    }

    private static int tooltipX(GuiGraphics graphics, int mouseX, int width) {
        int x = mouseX + 12;
        if (x + width + 4 > graphics.guiWidth()) {
            x -= 28 + width;
        }
        return Math.max(4, x);
    }

    private static int tooltipY(GuiGraphics graphics, int mouseY, int height) {
        return Math.max(4, Math.min(mouseY - 12, graphics.guiHeight() - height - 6));
    }

    private static void drawTooltipFrame(GuiGraphics graphics, int x, int y, int width, int height, int background0,
            int background1, int line0, int line1) {
        graphics.fillGradient(x - 3, y - 4, x + width + 3, y - 3, background0, background0);
        graphics.fillGradient(x - 3, y + height + 3, x + width + 3, y + height + 4, background1, background1);
        graphics.fillGradient(x - 3, y - 3, x + width + 3, y + height + 3, background0, background1);
        graphics.fillGradient(x - 4, y - 3, x - 3, y + height + 3, background0, background1);
        graphics.fillGradient(x + width + 3, y - 3, x + width + 4, y + height + 3, background0, background1);

        graphics.fillGradient(x - 3, y - 2, x - 2, y + height + 2, line0, line1);
        graphics.fillGradient(x + width + 2, y - 2, x + width + 3, y + height + 2, line0, line1);
        graphics.fillGradient(x - 3, y - 3, x + width + 3, y - 2, line0, line0);
        graphics.fillGradient(x - 3, y + height + 2, x + width + 3, y + height + 3, line1, line1);
    }

    private static void vertex(BufferBuilder builder, Matrix4f pose, double x, double y, int color) {
        builder.vertex(pose, (float) x, (float) y, 0.0F)
                .color((color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF, 0xFF)
                .endVertex();
    }

    private static void drawTexturedTriangle(Matrix4f pose, double x0, double y0, double u0, double v0,
            double x1, double y1, double u1, double v1, double x2, double y2, double u2, double v2,
            int textureWidth, int textureHeight) {
        Tesselator tesselator = Tesselator.getInstance();
        BufferBuilder builder = tesselator.getBuilder();
        builder.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_TEX);
        texturedVertex(builder, pose, x0, y0, u0 / textureWidth, v0 / textureHeight);
        texturedVertex(builder, pose, x1, y1, u1 / textureWidth, v1 / textureHeight);
        texturedVertex(builder, pose, x2, y2, u2 / textureWidth, v2 / textureHeight);
        tesselator.end();
    }

    private static void texturedVertex(BufferBuilder builder, Matrix4f pose, double x, double y, double u, double v) {
        builder.vertex(pose, (float) x, (float) y, 0.0F).uv((float) u, (float) v).endVertex();
    }

    private static int color(int red, int green, int blue) {
        return (red & 0xFF) << 16 | (green & 0xFF) << 8 | blue & 0xFF;
    }

    private static Component upgradeInfoLine(UpgradeType type, int maxLevel) {
        return switch (type) {
            case SPEED -> Component.translatable("upgrade.gui.speed", maxLevel);
            case EFFECT -> Component.translatable("upgrade.gui.effectiveness", maxLevel);
            case POWER -> Component.translatable("upgrade.gui.power", maxLevel);
            case AFTERBURN -> Component.translatable("upgrade.gui.afterburner", maxLevel);
            case OVERDRIVE -> Component.translatable("upgrade.gui.overdrive", maxLevel);
            case FORTUNE -> Component.translatable("upgrade.gui.fortune", maxLevel);
            case SMELTER -> Component.translatable("upgrade.gui.smelter");
            case NULLIFIER -> Component.translatable("upgrade.gui.nullifier");
            case SHREDDER -> Component.translatable("upgrade.gui.shredder");
            case CENTRIFUGE -> Component.translatable("upgrade.gui.centrifuge");
            case CRYSTALLIZER -> Component.translatable("upgrade.gui.crystallizer");
            case SCREM -> Component.translatable("item.hbm_ntm_rebirth.upgrade_screm");
            case GAS_CENTRIFUGE -> Component.translatable("item.hbm_ntm_rebirth.upgrade_gc_speed");
            case STACK -> Component.translatable("upgrade.gui.stack", maxLevel);
            case EJECTOR -> Component.translatable("upgrade.gui.ejector", maxLevel);
        };
    }

    private static List<Component> textComponents(String... lines) {
        if (lines == null || lines.length == 0) {
            return List.of();
        }
        List<Component> components = new ArrayList<>(lines.length);
        for (String line : lines) {
            components.add(Component.literal(line == null ? "" : line));
        }
        return components;
    }

    private static List<Component> textComponents(Iterable<String> lines) {
        if (lines == null) {
            return List.of();
        }
        List<Component> components = new ArrayList<>();
        for (String line : lines) {
            components.add(Component.literal(line == null ? "" : line));
        }
        return components;
    }

    public record StackTextPart(Component text, ItemStack stack, boolean item) {
        public static StackTextPart text(String text) {
            return text(Component.literal(text));
        }

        public static StackTextPart text(Component text) {
            return new StackTextPart(text, ItemStack.EMPTY, false);
        }

        public static StackTextPart stack(ItemStack stack) {
            return new StackTextPart(Component.empty(), stack == null ? ItemStack.EMPTY : stack, true);
        }
    }
}
