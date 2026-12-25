package com.hbm.ntm.client.renderer;

import com.hbm.ntm.client.obj.LegacyUvAnimation;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * Shared plans from the old RenderDecoItem TESR item renderer.
 */
public final class LegacyDecoItemRenderer {
    /** ItemRenderBase's pixel-space inventory prefix, after the modern BEWLR caller. */
    public static void applyLegacyItemGuiBase(com.mojang.blaze3d.vertex.PoseStack pose) {
        // GuiGraphics: T(x+8,y+8)*S(16,-16,16); ItemRenderer: T(-.5,-.5,-.5).
        // Old: T(x+8,y+10)*Rx(-30)*Ry(45)*S(-1,-1,-1).
        pose.translate(0.5D, 0.375D, 0.5D);
        com.hbm.ntm.client.render.LegacyPoseRotations.rotateXDegrees(pose, 30.0F);
        com.hbm.ntm.client.render.LegacyPoseRotations.rotateYDegrees(pose, 225.0F);
        pose.scale(0.0625F, 0.0625F, 0.0625F);
    }

    /** RenderItem's 10-pixel block prefix, before the individual ISBRH inventory body. */
    public static void applyLegacyBlockGuiBase(com.mojang.blaze3d.vertex.PoseStack pose) {
        pose.translate(0.5D, 0.5D, 0.5D);
        com.hbm.ntm.client.render.LegacyPoseRotations.rotateXDegrees(pose, 30.0F);
        com.hbm.ntm.client.render.LegacyPoseRotations.rotateYDegrees(pose, 45.0F);
        pose.scale(0.625F, 0.625F, 0.625F);
    }
    /** RenderDecoItem inherits RenderItem's renderInFrame size and orientation. */
    public static void renderFramedItem(net.minecraft.world.item.ItemStack stack,
            net.minecraft.world.level.Level level, com.mojang.blaze3d.vertex.PoseStack pose,
            net.minecraft.client.renderer.MultiBufferSource buffer, int light, int overlay) {
        renderFramedItem(stack, level, pose, buffer, light, overlay, false);
    }

    /** RenderManager/RenderItem with a fresh EntityItem (age=0, hoverStart=0), as used by assemblers. */
    static void renderFramedEntityItem(net.minecraft.world.item.ItemStack stack,
            net.minecraft.world.level.Level level, com.mojang.blaze3d.vertex.PoseStack pose,
            net.minecraft.client.renderer.MultiBufferSource buffer, int light, int overlay) {
        renderFramedItem(stack, level, pose, buffer, light, overlay, true);
    }

    static boolean isThreeDimensionalBlock(net.minecraft.world.item.ItemStack stack,
            net.minecraft.world.level.Level level) {
        if (!(stack.getItem() instanceof net.minecraft.world.item.BlockItem)) return false;
        var model = net.minecraft.client.Minecraft.getInstance().getItemRenderer().getModel(stack, level, null, 0);
        // A builtin/entity model's gui3d flag does not make BlockDummyable's old
        // renderType=-1 into a vanilla 3D block. Custom ENTITY rendering is separate.
        return !model.isCustomRenderer() && model.isGui3d();
    }

    private static void renderFramedItem(net.minecraft.world.item.ItemStack stack,
            net.minecraft.world.level.Level level, com.mojang.blaze3d.vertex.PoseStack pose,
            net.minecraft.client.renderer.MultiBufferSource buffer, int light, int overlay, boolean entityBobbing) {
        if (stack.isEmpty()) return;
        var renderer = net.minecraft.client.Minecraft.getInstance().getItemRenderer();
        var model = renderer.getModel(stack, level, null, 0);
        boolean block3d = stack.getItem() instanceof net.minecraft.world.item.BlockItem
                && model.isGui3d();
        pose.pushPose();
        try {
            // RenderDecoItem disables this; the plain RenderItem recipe providers do not.
            if (entityBobbing) pose.translate(0.0D, 0.1D, 0.0D);
            if (model.isCustomRenderer()) {
                // ForgeHooksClient intercepts custom ENTITY renderers before vanilla's
                // flat/block prefix. Their existing FIXED bridge owns that prefix.
                renderer.render(stack, net.minecraft.world.item.ItemDisplayContext.FIXED, false,
                        pose, buffer, light, overlay, model);
                return;
            }
            if (block3d) {
                pose.scale(1.25F, 1.25F, 1.25F);
                pose.translate(0.0D, 0.05D, 0.0D);
                com.hbm.ntm.client.render.LegacyPoseRotations.rotateYDegrees(pose, -90.0F);
                pose.scale(0.25F, 0.25F, 0.25F);
            } else {
                pose.scale(0.5128205F, 0.5128205F, 0.5128205F);
                pose.translate(0.0D, -0.05D, 0.0D);
                com.hbm.ntm.client.render.LegacyPoseRotations.rotateYDegrees(pose, 180.0F);
                // Old renderDroppedItem: T(-.5,-.25,.04375), followed by
                // renderItemIn2D's [0,1] square and Z=[-.0625,0]. Modern
                // generated models are centered by ItemRenderer, hence this delta.
                pose.translate(0.0D, 0.25D, 0.0125D);
            }
            // NONE avoids applying a resource pack's item-frame display transform.
            renderer.render(stack, net.minecraft.world.item.ItemDisplayContext.NONE, false,
                    pose, buffer, light, overlay, model);
        } finally {
            pose.popPose();
        }
    }

    public static final ResourceLocation VANILLA_ITEM_GLINT =
            new ResourceLocation("minecraft", "textures/misc/enchanted_item_glint.png");
    public static final int GLINT_COLOR = 0x8040CC;
    public static final float BLOCK_ALPHA_THRESHOLD_TRANSLUCENT = 0.1F;
    public static final float BLOCK_ALPHA_THRESHOLD_SOLID = 0.5F;
    public static final float BLOCK_ALPHA_THRESHOLD_RESET = 0.1F;
    public static final float POLYGON_OFFSET_FACTOR = -1.0F;
    public static final float POLYGON_OFFSET_UNITS = -1.0F;
    public static final int GL_BLEND_SRC_ALPHA = 770;
    public static final int GL_BLEND_ONE_MINUS_SRC_ALPHA = 771;
    public static final int GL_BLEND_SRC_COLOR = 772;
    public static final int GL_BLEND_ONE = 1;

    public static boolean shouldUseBlockGuiPath(boolean itemSpriteIsBlock, boolean blockRendersIn3d) {
        return itemSpriteIsBlock && blockRendersIn3d;
    }

    public static ItemGuiRenderStatePlan itemGuiRenderStatePlan(boolean renderWithColor, boolean renderEffect) {
        return new ItemGuiRenderStatePlan(
                GL_BLEND_SRC_ALPHA, GL_BLEND_ONE_MINUS_SRC_ALPHA,
                true, true, true, false,
                renderWithColor, renderEffect,
                polygonOffsetPlan());
    }

    public static GlintEffectStatePlan glintEffectStatePlan() {
        return new GlintEffectStatePlan(
                true, false, false, true, true,
                GL_BLEND_SRC_COLOR, GL_BLEND_ONE,
                GLINT_COLOR);
    }

    public static PolygonOffsetPlan polygonOffsetPlan() {
        return new PolygonOffsetPlan(true, POLYGON_OFFSET_FACTOR, POLYGON_OFFSET_UNITS);
    }

    public static RenderPassState renderPassState(int blockRenderPass) {
        boolean translucent = blockRenderPass != 0;
        return new RenderPassState(translucent,
                translucent ? BLOCK_ALPHA_THRESHOLD_TRANSLUCENT : BLOCK_ALPHA_THRESHOLD_SOLID,
                BLOCK_ALPHA_THRESHOLD_RESET);
    }

    public static GuiBlockTransform guiBlockTransform(int x, int y, float zLevel) {
        return new GuiBlockTransform(x - 2.0F, y + 3.0F, zLevel - 3.0F,
                10.0F, 10.0F, 10.0F,
                1.0F, 0.5F, 1.0F,
                1.0F, 1.0F, -1.0F,
                210.0F, 45.0F, -90.0F);
    }

    public static List<FlatGlintPass> flatGlintPasses(int x, int y, int width, int height, long currentMillis) {
        List<FlatGlintPass> passes = new ArrayList<>(2);
        for (int pass = 0; pass < 2; pass++) {
            LegacyUvAnimation.FlatItemGlintPlan glint = LegacyUvAnimation.flatItemGlintPlan(currentMillis, pass, width, height);
            passes.add(new FlatGlintPass(pass, x, y, width, height,
                    glint.animationPixels(), glint.horizontalShear(), glint.uv()));
        }
        return List.copyOf(passes);
    }

    public static void renderFlatGlint(GuiGraphics graphics, int x, int y, int width, int height, long currentMillis) {
        for (FlatGlintPass pass : flatGlintPasses(x, y, width, height, currentMillis)) {
            LegacyScreenQuadRenderer.shearedPixelQuad(VANILLA_ITEM_GLINT, graphics,
                    pass.x(), pass.y(), pass.animationPixels(), 0.0D, pass.width(), pass.height(),
                    256.0D, 256.0D, pass.horizontalShear(), GLINT_COLOR, 255,
                    LegacyScreenQuadRenderer.BlendMode.GLINT);
        }
    }

    public record RenderPassState(boolean translucent, float alphaThreshold, float resetAlphaThreshold) {
    }

    public record ItemGuiRenderStatePlan(int blendSrc, int blendDst, boolean polygonOffsetEnabled,
                                         boolean lightingDisabledDuringIcon, boolean blendEnabledDuringIcon,
                                         boolean alphaTestDisabledAfterIcon, boolean renderWithColor,
                                         boolean renderEffect, PolygonOffsetPlan polygonOffset) {
    }

    public record GlintEffectStatePlan(boolean depthFuncEqual, boolean lightingEnabled, boolean depthWriteEnabled,
                                       boolean alphaTestEnabled, boolean blendEnabled, int blendSrc, int blendDst,
                                       int color) {
    }

    public record PolygonOffsetPlan(boolean enabled, float factor, float units) {
    }

    public record GuiBlockTransform(float translateX, float translateY, float translateZ,
            float scaleX, float scaleY, float scaleZ,
            float secondTranslateX, float secondTranslateY, float secondTranslateZ,
            float secondScaleX, float secondScaleY, float secondScaleZ,
            float rotateXDegrees, float rotateYDegrees, float finalRotateYDegrees) {
    }

    public record FlatGlintPass(int pass, int x, int y, int width, int height,
            double animationPixels, double horizontalShear, LegacyUvAnimation.UnitQuadUv uv) {
    }

    private LegacyDecoItemRenderer() {
    }
}
