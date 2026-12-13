package com.hbm.ntm.client.renderer;

import com.hbm.ntm.block.RefuelerBlock;
import com.hbm.ntm.block.LegacyMachineRenderShapes;
import com.hbm.ntm.blockentity.RefuelerBlockEntity;
import com.hbm.ntm.client.obj.LegacyTexturedRenderMode;
import com.hbm.ntm.client.obj.LegacyWavefrontModel;
import com.hbm.ntm.client.obj.ObjMachineModels;
import com.hbm.ntm.client.render.LegacyMachineEffectPresenter;
import com.hbm.ntm.client.render.LegacyMachineEffectPresenter.PresentStage;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class RefuelerRenderer implements BlockEntityRenderer<RefuelerBlockEntity> {
    private static final LegacyWavefrontModel MODEL = ObjMachineModels.REFUELER;
    private static final LegacyWavefrontModel.SelectionHandle FUELER =
            MODEL.prepareRenderOnlyInCallOrder("Fueler");
    private static final LegacyWavefrontModel.SelectionHandle FLUID =
            MODEL.prepareRenderOnlyInCallOrder("Fluid");
    private static final ResourceLocation WHITE_TEXTURE =
            new ResourceLocation("minecraft", "textures/misc/white.png");
    private static final int FLUID_ALPHA = 191;

    public RefuelerRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public int getViewDistance() {
        return LegacyBlockEntityRenderDistances.machine();
    }

    @Override
    public boolean shouldRender(RefuelerBlockEntity refueler, Vec3 cameraPos) {
        return (LegacyMachineRenderShapes.renderChunkBakedStaticsInBer() || hasVisibleFluid(refueler))
                && BlockEntityRenderer.super.shouldRender(refueler, cameraPos)
                && LegacyBlockEntityRenderCulling.shouldRenderMachine(refueler, getViewDistance());
    }

    @Override
    public void render(RefuelerBlockEntity refueler, float partialTick, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay) {
        boolean renderStaticBody = LegacyMachineRenderShapes.renderChunkBakedStaticsInBer();
        boolean visibleFluid = hasVisibleFluid(refueler);
        if (!renderStaticBody && !visibleFluid) {
            return;
        }
        if (!LegacyBlockEntityRenderCulling.shouldRenderMachine(refueler, getViewDistance())) {
            return;
        }
        BlockState state = refueler.getBlockState();
        int modelLight = LegacyRenderLighting.resolveBlockEntityLight(refueler, packedLight);
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.0D, 0.5D);
        orient(poseStack, state.hasProperty(RefuelerBlock.FACING) ? state.getValue(RefuelerBlock.FACING) : Direction.NORTH);

        try (var cullingScope = LegacyBlockEntityRenderCulling.recordMachineSubmissionScope(refueler)) {
            if (renderStaticBody) {
                MODEL.renderOnlyInCallOrder(ObjMachineModels.REFUELER_TEXTURE, poseStack, buffer, modelLight,
                        packedOverlay, FUELER);
            }
            if (visibleFluid) {
                enqueueFluid(refueler, partialTick, poseStack, buffer, packedLight, packedOverlay);
            }
        }
        poseStack.popPose();
    }

    public static void renderItem(BlockState state, net.minecraft.world.item.ItemDisplayContext displayContext,
            PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay) {
        AABB bounds = MODEL.boundsOnly("Fueler");
        poseStack.pushPose();
        if (displayContext == net.minecraft.world.item.ItemDisplayContext.GUI) {
            poseStack.translate(0.5D, 0.5D, 0.5D);
            LegacyPoseRotations.rotateXDegrees(poseStack, 30.0F);
            LegacyPoseRotations.rotateYDegrees(poseStack, 45.0F);
            float fit = (float) (0.75D / Math.max(bounds.getXsize(), Math.max(bounds.getYsize(), bounds.getZsize())));
            poseStack.scale(fit, fit, fit);
            poseStack.translate(-bounds.getCenter().x, -bounds.getCenter().y, -bounds.getCenter().z);
        } else {
            poseStack.translate(0.5D, 0.5D, 0.5D);
            LegacyPoseRotations.rotateYDegrees(poseStack, 180.0F);
            poseStack.scale(0.55F, 0.55F, 0.55F);
            poseStack.translate(-bounds.getCenter().x, -bounds.getCenter().y, -bounds.getCenter().z);
        }
        MODEL.renderOnlyInCallOrder(ObjMachineModels.REFUELER_TEXTURE, poseStack, buffer, packedLight,
                packedOverlay, FUELER);
        poseStack.popPose();
    }

    private static void enqueueFluid(RefuelerBlockEntity refueler, float partialTick, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay) {
        double fillLevel = Math.max(0.0D, Math.min(1.0D, refueler.getInterpolatedFillLevel(partialTick)));
        if (fillLevel <= 1.0E-5D) {
            return;
        }
        int color = refueler.getTank().getTankType().getColor();
        double translateY = (1.0D - fillLevel) * LegacyTileRenderPlans.REFUELER_FLUID_TRAVEL;
        double clipD = LegacyTileRenderPlans.REFUELER_FLUID_CLIP_D + translateY;
        poseStack.pushPose();
        poseStack.translate(0.0D, translateY, 0.0D);
        LegacyMachineEffectPresenter.enqueue(PresentStage.AFTER_BLOCK_ENTITIES, poseStack, buffer,
                replay -> MODEL.renderPartClipped("Fluid", WHITE_TEXTURE, replay, buffer,
                        packedLight, packedOverlay, red(color), green(color), blue(color), FLUID_ALPHA,
                        false, LegacyTexturedRenderMode.ADDITIVE_NO_DEPTH_WRITE,
                        LegacyWavefrontModel.UvTransform.DEFAULT, 0.0D, 1.0D, 0.0D, clipD));
        poseStack.popPose();
    }

    private static boolean hasVisibleFluid(RefuelerBlockEntity refueler) {
        return refueler.getTank().getFill() > 0
                || refueler.getInterpolatedFillLevel(0.0F) > 1.0E-5D
                || refueler.getInterpolatedFillLevel(1.0F) > 1.0E-5D;
    }

    private static void orient(PoseStack poseStack, Direction facing) {
        switch (facing) {
            case EAST -> {
            }
            case SOUTH -> LegacyPoseRotations.rotateYDegrees(poseStack, 270.0F);
            case WEST -> LegacyPoseRotations.rotateYDegrees(poseStack, 180.0F);
            default -> LegacyPoseRotations.rotateYDegrees(poseStack, 90.0F);
        }
    }

    private static int red(int color) {
        return color >> 16 & 255;
    }

    private static int green(int color) {
        return color >> 8 & 255;
    }

    private static int blue(int color) {
        return color & 255;
    }
}
