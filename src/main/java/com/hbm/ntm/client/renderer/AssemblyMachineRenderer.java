package com.hbm.ntm.client.renderer;

import com.hbm.ntm.block.HorizontalMachineBlock;
import com.hbm.ntm.blockentity.AssemblyMachineBlockEntity;
import com.hbm.ntm.client.obj.LegacyTexturedRenderMode;
import com.hbm.ntm.client.obj.LegacyWavefrontModel;
import com.hbm.ntm.client.obj.ObjMachineModels;
import com.mojang.blaze3d.vertex.PoseStack;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.hbm.ntm.client.render.LegacyPoseStackPool;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class AssemblyMachineRenderer implements BlockEntityRenderer<AssemblyMachineBlockEntity> {
    static final LegacyWavefrontModel MODEL = ObjMachineModels.ASSEMBLY_MACHINE_LEGACY;
    private static final LegacyWavefrontModel.SelectionHandle BASE =
            MODEL.prepareRenderOnlyInCallOrder("Base");
    private static final LegacyWavefrontModel.SelectionHandle FRAME =
            MODEL.prepareRenderOnlyInCallOrder("Frame");
    private static final LegacyWavefrontModel.SelectionHandle BASE_FRAME =
            MODEL.prepareRenderOnlyInCallOrder("Base", "Frame");
    private static final LegacyWavefrontModel.SelectionHandle RING =
            MODEL.prepareRenderOnlyInCallOrder("Ring");
    private static final LegacyWavefrontModel.SelectionHandle RING_2 =
            MODEL.prepareRenderOnlyInCallOrder("Ring2");
    private static final LegacyWavefrontModel.SelectionHandle ARM_LOWER_1 =
            MODEL.prepareRenderOnlyInCallOrder("ArmLower1");
    private static final LegacyWavefrontModel.SelectionHandle ARM_LOWER_2 =
            MODEL.prepareRenderOnlyInCallOrder("ArmLower2");
    private static final LegacyWavefrontModel.SelectionHandle ARM_UPPER_1 =
            MODEL.prepareRenderOnlyInCallOrder("ArmUpper1");
    private static final LegacyWavefrontModel.SelectionHandle ARM_UPPER_2 =
            MODEL.prepareRenderOnlyInCallOrder("ArmUpper2");
    private static final LegacyWavefrontModel.SelectionHandle HEAD_1 =
            MODEL.prepareRenderOnlyInCallOrder("Head1");
    private static final LegacyWavefrontModel.SelectionHandle HEAD_2 =
            MODEL.prepareRenderOnlyInCallOrder("Head2");
    private static final LegacyWavefrontModel.SelectionHandle SPIKE_1 =
            MODEL.prepareRenderOnlyInCallOrder("Spike1");
    private static final LegacyWavefrontModel.SelectionHandle SPIKE_2 =
            MODEL.prepareRenderOnlyInCallOrder("Spike2");

    public AssemblyMachineRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public boolean shouldRenderOffScreen(AssemblyMachineBlockEntity blockEntity) {
        return false;
    }

    @Override
    public int getViewDistance() {
        return LegacyBlockEntityRenderDistances.machine();
    }

    @Override
    public boolean shouldRender(AssemblyMachineBlockEntity assembler, Vec3 cameraPos) {
        return BlockEntityRenderer.super.shouldRender(assembler, cameraPos)
                && LegacyBlockEntityRenderCulling.shouldRenderMachine(assembler, getViewDistance());
    }

    @Override
    public void render(AssemblyMachineBlockEntity assembler, float partialTick, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (!LegacyBlockEntityRenderCulling.shouldRenderMachine(assembler, getViewDistance())) {
            return;
        }
        BlockState state = assembler.getBlockState();
        int modelLight = LegacyRenderLighting.resolveMultiblockLight(assembler, packedLight);

        try (var cullingScope = LegacyBlockEntityRenderCulling.recordMachineSubmissionScope(assembler)) {
            PoseStack machinePose = LegacyPoseStackPool.acquire(poseStack);
            try {
                machinePose.translate(0.5D, 0.0D, 0.5D);
                LegacyPoseRotations.rotateYDegrees(machinePose, 90.0F + blockstateModelYRotation(state));

                renderStaticBaseFrame(assembler.shouldRenderFrame(), machinePose, buffer, modelLight, packedOverlay);

                try (var animatedFadeScope = LegacyBlockEntityRenderCulling.animatedModelFadeScope(assembler)) {
                    PoseStack ringPose = LegacyPoseStackPool.acquire(machinePose);
                    try {
                        LegacyPoseRotations.rotateYDegrees(ringPose, (float) assembler.getRing(partialTick));
                        renderModelPart("Ring", ringPose, buffer, packedLight, packedOverlay);
                        renderAssemblyMachineArm(ringPose, buffer, packedLight, packedOverlay,
                                1, 1.0D, 1.0D, assembler.getArm(0), partialTick);
                        renderAssemblyMachineArm(ringPose, buffer, packedLight, packedOverlay,
                                2, -1.0D, -1.0D, assembler.getArm(1), partialTick);
                    } finally {
                        LegacyPoseStackPool.release(ringPose);
                    }
                }

                double iconDistanceSq = LegacyRecipeIconRenderer.playerDistanceSq(assembler);
                if (LegacyRecipeIconRenderer.shouldRenderAtDistance(iconDistanceSq)) {
                    LegacyRecipeIconRenderer.renderInLegacyMachineSpace(assembler.getSelectedRecipeDefinition(),
                            assembler.getLevel(), machinePose, buffer, packedLight);
                }
            } finally {
                LegacyPoseStackPool.release(machinePose);
            }
        }
    }

    private static void renderAssemblyMachineArm(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
            int packedOverlay, int suffix, double zSign, double rotationSign,
            AssemblyMachineBlockEntity.AssemblerArm arm, float partialTick) {
        // Snapshot all joints before any draw, matching the original array-valued API.
        double lower = arm.getPosition(partialTick, 0);
        double upper = arm.getPosition(partialTick, 1);
        double head = arm.getPosition(partialTick, 2);
        double striker = arm.getPosition(partialTick, 3);
        PoseStack armPose = LegacyPoseStackPool.acquire(poseStack);
        try {
            renderPivotedPart(suffix == 1 ? "ArmLower1" : "ArmLower2", armPose, buffer, packedLight, packedOverlay,
                    LegacyTileRenderPlans.ASSEMBLY_ARM_LOWER_PIVOT_Y,
                    LegacyTileRenderPlans.ASSEMBLY_ARM_LOWER_PIVOT_Z * zSign,
                    rotationSign * lower);
            renderPivotedPart(suffix == 1 ? "ArmUpper1" : "ArmUpper2", armPose, buffer, packedLight, packedOverlay,
                    LegacyTileRenderPlans.ASSEMBLY_ARM_UPPER_PIVOT_Y,
                    LegacyTileRenderPlans.ASSEMBLY_ARM_UPPER_PIVOT_Z * zSign,
                    rotationSign * upper);
            renderPivotedPart(suffix == 1 ? "Head1" : "Head2", armPose, buffer, packedLight, packedOverlay,
                    LegacyTileRenderPlans.ASSEMBLY_ARM_HEAD_PIVOT_Y,
                    LegacyTileRenderPlans.ASSEMBLY_ARM_HEAD_PIVOT_Z * zSign,
                    rotationSign * head);
            armPose.translate(0.0D, striker, 0.0D);
            renderModelPart(suffix == 1 ? "Spike1" : "Spike2", armPose, buffer, packedLight, packedOverlay);
        } finally {
            LegacyPoseStackPool.release(armPose);
        }
    }

    private static void renderPivotedPart(String partName, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, double pivotY, double pivotZ, double angleDegrees) {
        poseStack.translate(0.0D, pivotY, pivotZ);
        LegacyPoseRotations.rotateXDegrees(poseStack, (float) angleDegrees);
        poseStack.translate(0.0D, -pivotY, -pivotZ);
        renderModelPart(partName, poseStack, buffer, packedLight, packedOverlay);
    }

    private static void renderModelPart(String partName, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay) {
        renderModelPart(MODEL, partName, ObjMachineModels.ASSEMBLY_MACHINE_TEXTURE, poseStack, buffer,
                packedLight, packedOverlay);
    }

    private static void renderStaticBaseFrame(boolean frameVisible, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay) {
        MODEL.renderOnlyInCallOrder(ObjMachineModels.ASSEMBLY_MACHINE_TEXTURE, poseStack, buffer,
                packedLight, packedOverlay, frameVisible ? BASE_FRAME : BASE,
                LegacyTexturedRenderMode.CUTOUT_NO_CULL);
    }

    private static void renderModelPart(LegacyWavefrontModel model, String partName, ResourceLocation texture,
            PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay) {
        renderModelPart(model, partName, texture, poseStack, buffer, packedLight, packedOverlay,
                LegacyTexturedRenderMode.CUTOUT_NO_CULL);
    }

    static void renderModelPart(LegacyWavefrontModel model, String partName, ResourceLocation texture,
            PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay,
            LegacyTexturedRenderMode renderMode) {
        LegacyWavefrontModel.SelectionHandle handle = sameModel(model) ? handle(partName) : null;
        if (handle != null) {
            model.renderOnlyInCallOrder(texture, poseStack, buffer, packedLight, packedOverlay, handle, renderMode);
            return;
        }
        model.renderPart(partName, texture, poseStack, buffer, packedLight, packedOverlay,
                255, 255, 255, 255, false, renderMode, LegacyWavefrontModel.UvTransform.DEFAULT);
    }

    private static boolean sameModel(LegacyWavefrontModel model) {
        return model == MODEL || model.modelLocation().equals(MODEL.modelLocation());
    }

    private static LegacyWavefrontModel.SelectionHandle handle(String partName) {
        if (partName == null) {
            return null;
        }
        return switch (partName) {
            case "Base" -> BASE;
            case "Frame" -> FRAME;
            case "Ring" -> RING;
            case "Ring2" -> RING_2;
            case "ArmLower1" -> ARM_LOWER_1;
            case "ArmLower2" -> ARM_LOWER_2;
            case "ArmUpper1" -> ARM_UPPER_1;
            case "ArmUpper2" -> ARM_UPPER_2;
            case "Head1" -> HEAD_1;
            case "Head2" -> HEAD_2;
            case "Spike1" -> SPIKE_1;
            case "Spike2" -> SPIKE_2;
            default -> null;
        };
    }

    private static float blockstateModelYRotation(BlockState state) {
        if (!state.hasProperty(HorizontalMachineBlock.FACING)) {
            return 0.0F;
        }
        Direction facing = state.getValue(HorizontalMachineBlock.FACING);
        return facing.toYRot();
    }
}
