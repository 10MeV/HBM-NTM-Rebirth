package com.hbm.ntm.client.renderer;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.client.obj.LegacyTexturedQuadRenderer;
import com.hbm.ntm.client.obj.LegacyTexturedRenderMode;
import com.hbm.ntm.entity.effect.CloudTomEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Direct buffered conversion of RenderCloudTom's five translucent 16-sided curtains. */
public final class CloudTomRenderer extends EntityRenderer<CloudTomEntity> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(HbmNtm.MOD_ID, "textures/models/explosion/tomblast.png");
    private static final int SEGMENTS = 16;
    private static final int LAYERS = 5;
    private static final float SEGMENT_ANGLE = (float) Math.toRadians(360.0D / SEGMENTS);
    private static final float[] COSINES = new float[SEGMENTS];
    private static final float[] SINES = new float[SEGMENTS];

    static {
        for (int i = 0; i < SEGMENTS; i++) {
            COSINES[i] = Mth.cos(SEGMENT_ANGLE * i);
            SINES[i] = Mth.sin(SEGMENT_ANGLE * i);
        }
    }

    public CloudTomRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.0F;
    }

    @Override
    public void render(CloudTomEntity cloud, float yaw, float partialTick, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight) {
        VertexConsumer vertices = LegacyTexturedQuadRenderer.vertexAlphaConsumer(TEXTURE, buffer,
                LegacyTexturedRenderMode.LIGHTMAP_ONLY_TRANSLUCENT_NO_DEPTH_WRITE);
        // RenderCloudTom uses its first Render#doRender float (yaw), not f1.
        // Preserve this source boundary instead of adding sub-tick expansion.
        double scale = cloud.age() + yaw;
        float textureMovement = -((Minecraft.getInstance().player == null
                ? 0.0F : Minecraft.getInstance().player.tickCount) + yaw) * 0.005F * 10;
        float cos = Mth.cos(SEGMENT_ANGLE);
        float sin = Mth.sin(SEGMENT_ANGLE);

        for (int segment = 0; segment < SEGMENTS; segment++) {
            double rawX = scale * COSINES[segment];
            double rawZ = -scale * SINES[segment];
            // Legacy Vec3 rotates the first endpoint again for endpoint two.
            double nextX = rawX * cos + rawZ * sin;
            double nextZ = rawZ * cos - rawX * sin;
            for (int layer = 0; layer < LAYERS; layer++) {
                double modifier = 1.0D - layer * 0.025D;
                double height = 20.0D + layer * 10.0D;
                double offset = 1.0D / layer; // Original layer zero uses infinite UVs.
                float topV = (float) (1.0D + offset) + textureMovement;
                float bottomV = (float) offset + textureMovement;
                LegacyTexturedQuadRenderer.quadWithVertexAlpha(vertices, poseStack.last(),
                        LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0.0F, 1.0F, 0.0F,
                        rawX * modifier, height, rawZ * modifier, 0, topV, 0,
                        rawX * modifier, -20, rawZ * modifier, 0, bottomV, 255,
                        nextX * modifier, -20, nextZ * modifier, 1, bottomV, 255,
                        nextX * modifier, height, nextZ * modifier, 1, topV, 0,
                        0xFFFFFF);
            }
        }
        super.render(cloud, yaw, partialTick, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(CloudTomEntity cloud) {
        return TEXTURE;
    }
}
