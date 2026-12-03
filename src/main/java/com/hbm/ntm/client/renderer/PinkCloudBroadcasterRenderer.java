package com.hbm.ntm.client.renderer;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.PinkCloudBroadcasterBlock;
import com.hbm.ntm.blockentity.PinkCloudBroadcasterBlockEntity;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.hbm.ntm.client.obj.LegacyStaticModelPart;
import com.hbm.ntm.client.obj.LegacyRadioModels;
import com.hbm.ntm.client.obj.LegacyTexturedRenderMode;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;

/** Exact four-cuboid conversion of the legacy Techne ModelBroadcaster. */
public class PinkCloudBroadcasterRenderer implements BlockEntityRenderer<PinkCloudBroadcasterBlockEntity> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(HbmNtm.MOD_ID, "textures/models/model_broadcaster.png");
    private static final LegacyStaticModelPart MODEL = LegacyRadioModels.BROADCASTER;
    public PinkCloudBroadcasterRenderer(BlockEntityRendererProvider.Context context) { }

    public static void renderItem(ItemDisplayContext context, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay) {
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.5D, 0.5D);
        LegacyPoseRotations.rotateXDegrees(poseStack, 30.0F);
        LegacyPoseRotations.rotateYDegrees(poseStack, 45.0F);
        poseStack.scale(0.55F, 0.55F, 0.55F);
        poseStack.translate(0.0D, 1.0D, 0.0D);
        LegacyPoseRotations.rotateZDegrees(poseStack, 180.0F);
        MODEL.render(TEXTURE, poseStack, buffer, packedLight, packedOverlay,
                LegacyTexturedRenderMode.CUTOUT_NO_CULL);
        poseStack.popPose();
    }
    @Override public int getViewDistance() {
        return LegacyBlockEntityRenderDistances.machine();
    }
    @Override public boolean shouldRender(PinkCloudBroadcasterBlockEntity broadcaster, Vec3 cameraPos) {
        return BlockEntityRenderer.super.shouldRender(broadcaster, cameraPos)
                && LegacyBlockEntityRenderCulling.shouldRenderMachine(broadcaster, getViewDistance());
    }
    @Override public void render(PinkCloudBroadcasterBlockEntity broadcaster, float partialTick, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (!LegacyBlockEntityRenderCulling.shouldRenderMachine(broadcaster, getViewDistance())) {
            return;
        }
        Direction facing = broadcaster.getBlockState().getValue(PinkCloudBroadcasterBlock.FACING);
        float rotation = switch (facing) { case WEST -> 90.0F; case NORTH -> 180.0F; case EAST -> 270.0F; default -> 0.0F; };
        poseStack.pushPose();
        poseStack.translate(0.5D, 1.5D, 0.5D);
        LegacyPoseRotations.rotateZDegrees(poseStack, 180.0F);
        LegacyPoseRotations.rotateYDegrees(poseStack, rotation);
        try (var cullingScope = LegacyBlockEntityRenderCulling.recordMachineSubmissionScope(broadcaster)) {
            MODEL.render(TEXTURE, poseStack, buffer, packedLight, OverlayTexture.NO_OVERLAY,
                    LegacyTexturedRenderMode.CUTOUT_NO_CULL);
        }
        poseStack.popPose();
    }
}
