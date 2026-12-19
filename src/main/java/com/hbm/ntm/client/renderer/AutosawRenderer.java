package com.hbm.ntm.client.renderer;

import com.hbm.ntm.block.HorizontalMachineBlock;
import com.hbm.ntm.blockentity.AutosawBlockEntity;
import com.hbm.ntm.client.obj.LegacyWavefrontModel;
import com.hbm.ntm.client.obj.ObjMachineModels;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class AutosawRenderer implements BlockEntityRenderer<AutosawBlockEntity> {
    private static final LegacyWavefrontModel.SelectionHandle BASE =
            ObjMachineModels.AUTOSAW.prepareRenderOnlyInCallOrder("Base");
    private static final LegacyWavefrontModel.SelectionHandle MAIN =
            ObjMachineModels.AUTOSAW.prepareRenderOnlyInCallOrder("Main");
    private static final LegacyWavefrontModel.SelectionHandle ENGINE =
            ObjMachineModels.AUTOSAW.prepareRenderOnlyInCallOrder("Engine");
    private static final LegacyWavefrontModel.SelectionHandle ARM_UPPER =
            ObjMachineModels.AUTOSAW.prepareRenderOnlyInCallOrder("ArmUpper");
    private static final LegacyWavefrontModel.SelectionHandle ARM_LOWER =
            ObjMachineModels.AUTOSAW.prepareRenderOnlyInCallOrder("ArmLower");
    private static final LegacyWavefrontModel.SelectionHandle ARM_TIP =
            ObjMachineModels.AUTOSAW.prepareRenderOnlyInCallOrder("ArmTip");
    private static final LegacyWavefrontModel.SelectionHandle SAWBLADE =
            ObjMachineModels.AUTOSAW.prepareRenderOnlyInCallOrder("Sawblade");

    public AutosawRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public boolean shouldRenderOffScreen(AutosawBlockEntity blockEntity) {
        return false;
    }

    @Override
    public int getViewDistance() {
        return LegacyBlockEntityRenderDistances.machine();
    }

    @Override
    public boolean shouldRender(AutosawBlockEntity autosaw, Vec3 cameraPos) {
        return BlockEntityRenderer.super.shouldRender(autosaw, cameraPos)
                && LegacyBlockEntityRenderCulling.shouldRenderMachine(autosaw, getViewDistance());
    }

    @Override
    public void render(AutosawBlockEntity autosaw, float partialTick, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (!LegacyBlockEntityRenderCulling.shouldRenderMachine(autosaw, getViewDistance())) {
            return;
        }
        BlockState state = autosaw.getBlockState();
        int modelLight = LegacyRenderLighting.resolveBlockEntityLight(autosaw, packedLight);
        try (var cullingScope = LegacyBlockEntityRenderCulling.recordMachineSubmissionScope(autosaw);
                LegacyRenderLighting.ModelViewSamplingScope ignored =
                LegacyRenderLighting.pushModelViewSampling(autosaw, poseStack.last().pose())) {
            poseStack.pushPose();
            poseStack.translate(0.5D, 0.0D, 0.5D);
            // The old autosaw yaw is world-relative, independent of placement metadata.
            double turn = autosaw.getYaw(partialTick);
            double angle = LegacyTileRenderPlans.AUTOSAW_DEFAULT_ANGLE - autosaw.getPitch(partialTick);
            double bladeSpin = autosaw.getSpin(partialTick);
            // Keep the two-radians-per-tick engine phase continuous across tick boundaries.
            double engine = autosaw.isOn()
                    ? Math.sin((worldTime(autosaw) * 2.0D) % (Math.PI * 2.0D) + partialTick * 2.0D)
                    : 0.0D;
            double engineTranslateY = engine * LegacyTileRenderPlans.AUTOSAW_ENGINE_BOB;
            try (var animatedFadeScope = LegacyBlockEntityRenderCulling.animatedModelFadeScope(autosaw)) {
                LegacyPoseRotations.rotateYDegrees(poseStack, (float) -turn);
                renderPart(MAIN, poseStack, buffer, packedLight, packedOverlay);
                poseStack.translate(0.0D, engineTranslateY, 0.0D);
                renderPart(ENGINE, poseStack, buffer, packedLight, packedOverlay);
                poseStack.translate(0.0D, -engineTranslateY, 0.0D);
                renderPivotedX(ARM_UPPER, LegacyTileRenderPlans.AUTOSAW_ARM_PIVOT_Y, 0.0D, angle,
                        0.0D, poseStack, buffer, packedLight, packedOverlay);
                renderPivotedX(ARM_LOWER, LegacyTileRenderPlans.AUTOSAW_ARM_PIVOT_Y,
                        LegacyTileRenderPlans.AUTOSAW_ARM_LOWER_Z, angle * -2.0D,
                        LegacyTileRenderPlans.AUTOSAW_ARM_LOWER_NUDGE_X, poseStack, buffer, packedLight,
                        packedOverlay);
                renderPivotedX(ARM_TIP, LegacyTileRenderPlans.AUTOSAW_ARM_PIVOT_Y,
                        LegacyTileRenderPlans.AUTOSAW_ARM_TIP_Z, angle, 0.0D, poseStack, buffer,
                        packedLight, packedOverlay);
                renderPivotedY(SAWBLADE, LegacyTileRenderPlans.AUTOSAW_ARM_PIVOT_Y,
                        LegacyTileRenderPlans.AUTOSAW_BLADE_Z, -bladeSpin, poseStack, buffer, packedLight,
                        packedOverlay);
            }
            poseStack.popPose();
        }
    }

    private static void renderPivotedX(LegacyWavefrontModel.SelectionHandle handle, double pivotY, double pivotZ,
            double angleDegrees, double translateX, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay) {
        poseStack.translate(0.0D, pivotY, pivotZ);
        LegacyPoseRotations.rotateXDegrees(poseStack, (float) angleDegrees);
        poseStack.translate(0.0D, -pivotY, -pivotZ);
        poseStack.translate(translateX, 0.0D, 0.0D);
        renderPart(handle, poseStack, buffer, packedLight, packedOverlay);
        poseStack.translate(-translateX, 0.0D, 0.0D);
    }

    private static void renderPivotedY(LegacyWavefrontModel.SelectionHandle handle, double pivotY, double pivotZ,
            double angleDegrees, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay) {
        poseStack.pushPose();
        poseStack.translate(0.0D, pivotY, pivotZ);
        LegacyPoseRotations.rotateYDegrees(poseStack, (float) angleDegrees);
        poseStack.translate(0.0D, -pivotY, -pivotZ);
        renderPart(handle, poseStack, buffer, packedLight, packedOverlay);
        poseStack.popPose();
    }

    private static void renderPart(LegacyWavefrontModel.SelectionHandle handle, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay) {
        ObjMachineModels.AUTOSAW.renderOnlyInCallOrder(ObjMachineModels.AUTOSAW_TEXTURE, poseStack, buffer,
                packedLight, packedOverlay, handle, com.hbm.ntm.client.obj.LegacyTexturedRenderMode.CUTOUT_CULL);
    }

    static void renderModelPart(String partName, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay) {
        LegacyWavefrontModel.SelectionHandle handle = handle(partName);
        if (handle != null) {
            renderPart(handle, poseStack, buffer, packedLight, packedOverlay);
            return;
        }
        ObjMachineModels.AUTOSAW.renderPart(partName, ObjMachineModels.AUTOSAW_TEXTURE, poseStack, buffer,
                packedLight, packedOverlay, 255, 255, 255, 255, false,
                com.hbm.ntm.client.obj.LegacyTexturedRenderMode.CUTOUT_CULL,
                LegacyWavefrontModel.UvTransform.DEFAULT);
    }

    private static LegacyWavefrontModel.SelectionHandle handle(String partName) {
        if (partName == null) {
            return null;
        }
        return switch (partName) {
            case "Base" -> BASE;
            case "Main" -> MAIN;
            case "Engine" -> ENGINE;
            case "ArmUpper" -> ARM_UPPER;
            case "ArmLower" -> ARM_LOWER;
            case "ArmTip" -> ARM_TIP;
            case "Sawblade" -> SAWBLADE;
            default -> null;
        };
    }

    private static float rotation(BlockState state) {
        Direction facing = state.hasProperty(HorizontalMachineBlock.FACING)
                ? state.getValue(HorizontalMachineBlock.FACING)
                : Direction.NORTH;
        return switch (facing) {
            case EAST -> 90.0F;
            case SOUTH -> 180.0F;
            case WEST -> 270.0F;
            default -> 0.0F;
        };
    }

    private static long worldTime(AutosawBlockEntity autosaw) {
        Level level = autosaw.getLevel();
        return level == null ? 0L : level.getGameTime();
    }
}
