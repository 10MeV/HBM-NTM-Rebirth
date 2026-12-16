package com.hbm.ntm.client.renderer;

import com.hbm.entity.mob.glyphid.EntityGlyphid;
import com.hbm.entity.mob.glyphid.EntityGlyphidNuclear;
import com.hbm.ntm.client.obj.LegacyWavefrontModel;
import com.hbm.ntm.client.obj.LegacyTexturedRenderMode;
import com.hbm.ntm.client.obj.ObjEntityModels;
import com.hbm.ntm.client.obj.ObjProjectileModels;
import com.hbm.ntm.client.obj.LegacyModelLayerTextures;
import com.hbm.ntm.client.render.HbmRenderFrameFlags;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import java.util.Map;
import java.util.LinkedHashMap;

public class GlyphidRenderer<T extends EntityGlyphid> extends EntityRenderer<T> {
    private static final LegacyWavefrontModel MODEL = ObjEntityModels.GLYPHID;
    private static final Map<String, LegacyWavefrontModel.SelectionHandle> PARTS = prepareParts();
    private static final LegacyWavefrontModel.SelectionHandle MINI_NUKE =
            ObjProjectileModels.PROJECTILES.prepareRenderOnly("MiniNuke");

    private static Map<String, LegacyWavefrontModel.SelectionHandle> prepareParts() {
        Map<String, LegacyWavefrontModel.SelectionHandle> parts = new LinkedHashMap<>();
        for (String name : new String[] {"Body", "ArmorFront", "ArmorLeft", "ArmorRight", "ArmLeftUpper",
                "ArmLeftMid", "ArmLeftLower", "ArmLeftArmor", "ArmRightUpper", "ArmRightMid", "ArmRightLower",
                "ArmRightArmor", "JawTop", "JawLeft", "JawRight", "LegLeftUpper", "LegLeftLower",
                "LegRightUpper", "LegRightLower"}) {
            parts.put(name, MODEL.prepareRenderOnly(name));
        }
        return Map.copyOf(parts);
    }
    public GlyphidRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.0F;
    }

    @Override
    public void render(T entity, float yaw, float partialTick, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight) {
        ResourceLocation texture = getTextureLocation(entity);
        poseStack.pushPose();
        LegacyPoseRotations.rotateYDegrees(poseStack, 180.0F - Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot));
        // The source extends RenderLiving: keep its damage/death overlay on every
        // OBJ part, including the infected layer and the carried nuclear charge.
        int packedOverlay = OverlayTexture.pack(OverlayTexture.u(0.0F),
                OverlayTexture.v(entity.hurtTime > 0 || entity.deathTime > 0));
        if (entity.deathTime > 0) {
            float deathRoll = Mth.sqrt(((entity.deathTime + partialTick - 1.0F) / 20.0F) * 1.6F);
            LegacyPoseRotations.rotateZDegrees(poseStack, Math.min(deathRoll, 1.0F) * 90.0F);
        }
        int flashAlpha = 0;
        if (entity instanceof EntityGlyphidNuclear nuclear) {
            float swell = (nuclear.deathTicks + partialTick) / 95.0F;
            float flash = 1.0F + Mth.sin(swell * 100.0F) * swell * 0.01F;
            swell = Mth.clamp(swell, 0.0F, 1.0F);
            float squared = swell * swell;
            squared *= squared;
            poseStack.scale((1.0F + squared * 0.4F) * flash, (1.0F + squared * 0.1F) / flash,
                    (1.0F + squared * 0.4F) * flash);
            float overlay = (nuclear.deathTicks + partialTick) / 20.0F;
            flashAlpha = (int) Mth.clamp(overlay * 0.2F * 255.0F * (((int) (overlay * 10.0F) % 4 < 2) ? 0.75F : 1.0F), 0.0F, 255.0F);
        }
        // RenderLiving applies preRenderCallback before its Y offset and ModelBase,
        // whose own Rx180 cancels the living-model inversion for this OBJ.
        LegacyPoseRotations.rotateZDegrees(poseStack, 180.0F);
        poseStack.translate(0.0D, -1.5078125D, 0.0D);
        LegacyPoseRotations.rotateXDegrees(poseStack, 180.0F);
        poseStack.translate(0.0D, -1.5D, 0.0D);
        float walk = entity.walkAnimation.position(partialTick);
        float bite = entity.getAttackAnim(partialTick);
        if (flashAlpha > 0) {
            // A flashing body must be presented before its immediate white decal.
            renderModel(entity, walk, bite, texture, poseStack, buffer, packedLight, packedOverlay, 0);
        } else {
            try (var ignored = HbmRenderFrameFlags.enterEntityModel()) {
                renderModel(entity, walk, bite, texture, poseStack, buffer, packedLight, packedOverlay, 0);
            }
        }
        if (flashAlpha > 0) {
            renderModel(entity, walk, bite, texture, poseStack, buffer, packedLight, packedOverlay, flashAlpha);
        }
        poseStack.popPose();
        super.render(entity, yaw, partialTick, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        ResourceLocation skin = entity.getSkin();
        return entity.getSubtype() == EntityGlyphid.TYPE_INFECTED ? LegacyModelLayerTextures.infectedGlyphid(skin) : skin;
    }

    /** RenderGlyphid.ModelGlyphid: source joint hierarchy, six legs and bite animation. */
    private static void renderModel(EntityGlyphid entity, float limbSwing, float swing,
            ResourceLocation texture, PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay, int overlay) {
        poseStack.pushPose();
        double s = entity.getScale();
        poseStack.scale((float) s, (float) s, (float) s);
        byte armor = entity.getArmorBits();
        double walkCycle = limbSwing;
        double cy0 = Math.sin(walkCycle % (Math.PI * 2));
        double cy1 = Math.sin(walkCycle % (Math.PI * 2) - Math.PI * 0.5);
        double cy2 = Math.sin(walkCycle % (Math.PI * 2) - Math.PI);
        double cy3 = Math.sin(walkCycle % (Math.PI * 2) - Math.PI * 0.75);
        double bite = Mth.clamp(Math.sin(swing * Math.PI * 2 - Math.PI * 0.5), 0, 1) * 20;
        double headTilt = Math.sin(swing * Math.PI) * 30;
        part(texture, poseStack, buffer, packedLight, packedOverlay, overlay, "Body");
        if((armor & (1 << 0)) > 0) part(texture, poseStack, buffer, packedLight, packedOverlay, overlay, "ArmorFront");
        if((armor & (1 << 1)) > 0) part(texture, poseStack, buffer, packedLight, packedOverlay, overlay, "ArmorLeft");
        if((armor & (1 << 2)) > 0) part(texture, poseStack, buffer, packedLight, packedOverlay, overlay, "ArmorRight");
        /// LEFT ARM ///
        poseStack.pushPose();
        poseStack.translate(0.25, 0.625, 0.0625);
        LegacyPoseRotations.rotateYDegrees(poseStack, (float) (10));
        LegacyPoseRotations.rotateXDegrees(poseStack, (float) (35 + cy1 * 20));
        poseStack.translate(-0.25, -0.625, -0.0625);
        part(texture, poseStack, buffer, packedLight, packedOverlay, overlay, "ArmLeftUpper");
        poseStack.translate(0.25, 0.625, 0.4375);
        LegacyPoseRotations.rotateXDegrees(poseStack, (float) (-75 - cy1 * 20 + cy0 * 20));
        poseStack.translate(-0.25, -0.625, -0.4375);
        part(texture, poseStack, buffer, packedLight, packedOverlay, overlay, "ArmLeftMid");
        poseStack.translate(0.25, 0.625, 0.9375);
        LegacyPoseRotations.rotateXDegrees(poseStack, (float) (90 - cy0 * 45));
        poseStack.translate(-0.25, -0.625, -0.9375);
        part(texture, poseStack, buffer, packedLight, packedOverlay, overlay, "ArmLeftLower");
        if((armor & (1 << 3)) > 0) part(texture, poseStack, buffer, packedLight, packedOverlay, overlay, "ArmLeftArmor");
        poseStack.popPose();
        /// RIGHT ARM ///
        poseStack.pushPose();
        poseStack.translate(-0.25, 0.625, 0.0625);
        LegacyPoseRotations.rotateYDegrees(poseStack, (float) (-10));
        LegacyPoseRotations.rotateXDegrees(poseStack, (float) (35 + cy2 * 20));
        poseStack.translate(0.25, -0.625, -0.0625);
        part(texture, poseStack, buffer, packedLight, packedOverlay, overlay, "ArmRightUpper");
        poseStack.translate(-0.25, 0.625, 0.4375);
        LegacyPoseRotations.rotateXDegrees(poseStack, (float) (-75 - cy2 * 20 + cy3 * 20));
        poseStack.translate(0.25, -0.625, -0.4375);
        part(texture, poseStack, buffer, packedLight, packedOverlay, overlay, "ArmRightMid");
        poseStack.translate(-0.25, 0.625, 0.9375);
        LegacyPoseRotations.rotateXDegrees(poseStack, (float) (90 - cy3 * 45));
        poseStack.translate(0.25, -0.625, -0.9375);
        part(texture, poseStack, buffer, packedLight, packedOverlay, overlay, "ArmRightLower");
        if((armor & (1 << 4)) > 0) part(texture, poseStack, buffer, packedLight, packedOverlay, overlay, "ArmRightArmor");
        poseStack.popPose();
        poseStack.pushPose();
        poseStack.translate(0, 0.5, 0.25);
        LegacyPoseRotations.rotateZDegrees(poseStack, (float) (headTilt));
        poseStack.translate(0, -0.5, -0.25);
        poseStack.pushPose();
        poseStack.translate(0, 0.5, 0.25);
        LegacyPoseRotations.rotateXDegrees(poseStack, (float) (-bite));
        poseStack.translate(0, -0.5, -0.25);
        part(texture, poseStack, buffer, packedLight, packedOverlay, overlay, "JawTop");
        poseStack.popPose();
        poseStack.pushPose();
        poseStack.translate(0, 0.5, 0.25);
        LegacyPoseRotations.rotateYDegrees(poseStack, (float) (bite));
        LegacyPoseRotations.rotateXDegrees(poseStack, (float) (bite));
        poseStack.translate(0, -0.5, -0.25);
        part(texture, poseStack, buffer, packedLight, packedOverlay, overlay, "JawLeft");
        poseStack.popPose();
        poseStack.pushPose();
        poseStack.translate(0, 0.5, 0.25);
        LegacyPoseRotations.rotateYDegrees(poseStack, (float) (-bite));
        LegacyPoseRotations.rotateXDegrees(poseStack, (float) (bite));
        poseStack.translate(0, -0.5, -0.25);
        part(texture, poseStack, buffer, packedLight, packedOverlay, overlay, "JawRight");
        poseStack.popPose();
        poseStack.popPose();
        double steppy = 15;
        double bend = 60;
        for(int i = 0; i < 3; i++) {
        double c0 = cy0 * (i == 1 ? -1 : 1);
        double c1 = cy1 * (i == 1 ? -1 : 1);
        poseStack.pushPose();
        poseStack.translate(0, 0.25, 0);
        LegacyPoseRotations.rotateYDegrees(poseStack, (float) (i * 30 - 15 + c0 * 7.5));
        LegacyPoseRotations.rotateZDegrees(poseStack, (float) (steppy + c1 * steppy));
        poseStack.translate(0, -0.25, 0);
        part(texture, poseStack, buffer, packedLight, packedOverlay, overlay, "LegLeftUpper");
        poseStack.translate(0.5625, 0.25, 0);
        LegacyPoseRotations.rotateZDegrees(poseStack, (float) (-bend - c1 * steppy));
        poseStack.translate(-0.5625, -0.25, 0);
        part(texture, poseStack, buffer, packedLight, packedOverlay, overlay, "LegLeftLower");
        poseStack.popPose();
        poseStack.pushPose();
        poseStack.translate(0, 0.25, 0);
        LegacyPoseRotations.rotateYDegrees(poseStack, (float) (i * 30 - 45 + c0 * 7.5));
        LegacyPoseRotations.rotateZDegrees(poseStack, (float) (-steppy + c1 * steppy));
        poseStack.translate(0, -0.25, 0);
        part(texture, poseStack, buffer, packedLight, packedOverlay, overlay, "LegRightUpper");
        poseStack.translate(-0.5625, 0.25, 0);
        LegacyPoseRotations.rotateZDegrees(poseStack, (float) (bend - c1 * steppy));
        poseStack.translate(0.5625, -0.25, 0);
        part(texture, poseStack, buffer, packedLight, packedOverlay, overlay, "LegRightLower");
        poseStack.popPose();
        }
        if (entity instanceof EntityGlyphidNuclear) {
            poseStack.translate(0.0D, 1.0D, 0.0D);
            LegacyPoseRotations.rotateXDegrees(poseStack, 90.0F);
            if (overlay > 0) {
                ObjProjectileModels.PROJECTILES.renderOnlyUntextured(
                        poseStack, buffer, 255, 255, 255, overlay,
                        LegacyTexturedRenderMode.TRANSLUCENT_DECAL_NO_DEPTH_WRITE, MINI_NUKE);
            } else {
                ObjProjectileModels.PROJECTILES.renderOnlyInCallOrder(
                    ObjProjectileModels.MINI_NUKE_TEXTURE,
                    poseStack, buffer, packedLight, packedOverlay,
                    255, 255, 255, 255, false, MINI_NUKE);
            }
        }
        poseStack.popPose();
    }

    private static void part(ResourceLocation texture, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, int overlay, String name) {
        if (overlay > 0) {
            MODEL.renderOnlyUntextured(poseStack, buffer, 255, 255, 255, overlay,
                    LegacyTexturedRenderMode.TRANSLUCENT_DECAL_NO_DEPTH_WRITE, PARTS.get(name));
        } else {
            MODEL.renderOnlyInCallOrder(texture, poseStack, buffer, packedLight, packedOverlay,
                    255, 255, 255, 255, false, LegacyTexturedRenderMode.CUTOUT_NO_CULL,
                    LegacyWavefrontModel.UvTransform.DEFAULT, PARTS.get(name));
        }
    }
}
