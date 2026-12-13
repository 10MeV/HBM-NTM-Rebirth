package com.hbm.ntm.client.renderer;

import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.hbm.ntm.HbmNtm;
import com.hbm.entity.particle.EntityFogFX;
import com.hbm.ntm.client.particle.HbmDeferredParticleRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

import java.util.Random;

/** Direct 1.7.10 FogRenderer conversion: 25 deterministic camera-facing translucent quads. */
public class NuclearFogRenderer extends EntityRenderer<EntityFogFX> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(HbmNtm.MOD_ID, "textures/particle/fog.png");
    public NuclearFogRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public void render(EntityFogFX fog, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        int alpha = Math.max(0, Math.min(64, Math.round((float)Math.sin(fog.tickCount * Math.PI / 400.0D) * .25F * 255.0F)));
        Random random = new Random(50L);
        poseStack.pushPose(); poseStack.scale(7.5F,7.5F,7.5F);
        for(int i=0;i<25;i++) { double x=(random.nextGaussian()-1)*.5D,y=(random.nextGaussian()-1)*.15D,z=(random.nextGaussian()-1)*.5D; float s=(float)(random.nextDouble()*.5D+.25D); poseStack.pushPose(); poseStack.translate(x,y,z); poseStack.mulPose(entityRenderDispatcher.cameraOrientation()); LegacyPoseRotations.rotateYDegrees(poseStack, 180.0F); poseStack.scale(s,s,s); quad(buffer,poseStack,alpha); poseStack.popPose(); }
        poseStack.popPose(); super.render(fog,yaw,partialTick,poseStack,buffer,packedLight);
    }
    private static void quad(MultiBufferSource buffer, PoseStack pose, int alpha) {
        HbmDeferredParticleRenderer.submitTranslucentQuad(TEXTURE, pose, buffer, LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY,
                -1, -1, 0, 1, 0, -1, 1, 0, 0, 0,
                1, 1, 0, 0, 1, 1, -1, 0, 1, 1, 0xD9E680, alpha);
    }
    @Override public ResourceLocation getTextureLocation(EntityFogFX fog) { return TEXTURE; }
}
