package com.hbm.ntm.client.renderer;

import com.hbm.ntm.block.CraneSplitterBlock;
import com.hbm.ntm.block.LegacyMachineRenderShapes;
import com.hbm.ntm.blockentity.CraneSplitterBlockEntity;
import com.hbm.ntm.client.obj.LegacyTexturedQuadRenderer;
import com.hbm.ntm.client.obj.LegacyWavefrontModel;
import com.hbm.ntm.client.obj.ObjBlockModels;
import com.mojang.blaze3d.vertex.PoseStack;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class CraneSplitterRenderer implements BlockEntityRenderer<CraneSplitterBlockEntity> {
    private static final ResourceLocation TOP_LEFT = sprite("crane_splitter_top_left");
    private static final ResourceLocation TOP_RIGHT = sprite("crane_splitter_top_right");
    private static final ResourceLocation FRONT_LEFT = sprite("crane_splitter_front_left");
    private static final ResourceLocation FRONT_RIGHT = sprite("crane_splitter_front_right");
    private static final ResourceLocation BACK_LEFT = sprite("crane_splitter_back_left");
    private static final ResourceLocation BACK_RIGHT = sprite("crane_splitter_back_right");
    private static final ResourceLocation LEFT = sprite("crane_splitter_left");
    private static final ResourceLocation RIGHT = sprite("crane_splitter_right");
    private static final ResourceLocation BELT = sprite("crane_splitter_belt");
    private static final ResourceLocation INNER = sprite("crane_splitter_inner");
    private static final ResourceLocation INNER_SIDE = sprite("crane_splitter_inner_side");
    private static final LegacyWavefrontModel.SelectionHandle TOP =
            ObjBlockModels.SPLITTER.prepareRenderOnlyInCallOrder("Top");
    private static final LegacyWavefrontModel.SelectionHandle BOTTOM =
            ObjBlockModels.SPLITTER.prepareRenderOnlyInCallOrder("Bottom");
    private static final LegacyWavefrontModel.SelectionHandle LEFT_PART =
            ObjBlockModels.SPLITTER.prepareRenderOnlyInCallOrder("Left");
    private static final LegacyWavefrontModel.SelectionHandle RIGHT_PART =
            ObjBlockModels.SPLITTER.prepareRenderOnlyInCallOrder("Right");
    private static final LegacyWavefrontModel.SelectionHandle BACK =
            ObjBlockModels.SPLITTER.prepareRenderOnlyInCallOrder("Back");
    private static final LegacyWavefrontModel.SelectionHandle FRONT =
            ObjBlockModels.SPLITTER.prepareRenderOnlyInCallOrder("Front");
    private static final LegacyWavefrontModel.SelectionHandle INNER_PART =
            ObjBlockModels.SPLITTER.prepareRenderOnlyInCallOrder("Inner");
    private static final LegacyWavefrontModel.SelectionHandle INNER_LEFT =
            ObjBlockModels.SPLITTER.prepareRenderOnlyInCallOrder("InnerLeft");
    private static final LegacyWavefrontModel.SelectionHandle INNER_RIGHT =
            ObjBlockModels.SPLITTER.prepareRenderOnlyInCallOrder("InnerRight");
    private static final LegacyWavefrontModel.SelectionHandle INNER_TOP =
            ObjBlockModels.SPLITTER.prepareRenderOnlyInCallOrder("InnerTop");
    private static final LegacyWavefrontModel.SelectionHandle INNER_BOTTOM =
            ObjBlockModels.SPLITTER.prepareRenderOnlyInCallOrder("InnerBottom");

    public CraneSplitterRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public boolean shouldRenderOffScreen(CraneSplitterBlockEntity blockEntity) {
        return false;
    }

    @Override
    public boolean shouldRender(CraneSplitterBlockEntity blockEntity, Vec3 cameraPos) {
        return LegacyMachineRenderShapes.renderChunkBakedStaticsInBer()
                && BlockEntityRenderer.super.shouldRender(blockEntity, cameraPos)
                && LegacyBlockEntityRenderCulling.shouldRenderMachine(blockEntity, getViewDistance());
    }

    @Override
    public int getViewDistance() {
        return LegacyBlockEntityRenderDistances.machine();
    }

    @Override
    public void render(CraneSplitterBlockEntity blockEntity, float partialTick, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (!LegacyMachineRenderShapes.renderChunkBakedStaticsInBer()) {
            return;
        }
        if (!LegacyBlockEntityRenderCulling.shouldRenderMachine(blockEntity, getViewDistance())) {
            return;
        }
        BlockState state = blockEntity.getBlockState();
        int modelLight = LegacyRenderLighting.resolveMultiblockLight(blockEntity, packedLight);
        try (var cullingScope = LegacyBlockEntityRenderCulling.recordMachineSubmissionScope(blockEntity)) {
            renderHalf(state, true, 0.0D, 0.0D, poseStack, buffer, modelLight, packedOverlay);
            Direction side = CraneSplitterBlock.sideOffset(state);
            renderHalf(state, false, side.getStepX(), side.getStepZ(), poseStack, buffer, modelLight, packedOverlay);
        }
    }

    public static void renderItem(ItemDisplayContext displayContext, BlockState state, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        if (displayContext == ItemDisplayContext.GUI) {
            poseStack.translate(0.5D, 0.5D, 0.5D);
            LegacyPoseRotations.rotateXDegrees(poseStack, 30.0F);
            LegacyPoseRotations.rotateYDegrees(poseStack, 225.0F);
            // Standard block caller, followed by RenderSplitter's own .625 scale.
            poseStack.scale(0.625F, 0.625F, 0.625F);
            poseStack.scale(0.625F, 0.625F, 0.625F);
            LegacyPoseRotations.rotateYDegrees(poseStack, -90.0F);
            poseStack.translate(0.0D, -0.5D, 0.5D);
            renderInventoryHalf(true, poseStack, buffer, packedLight, packedOverlay);
            poseStack.translate(0.0D, 0.0D, -1.0D);
            renderInventoryHalf(false, poseStack, buffer, packedLight, packedOverlay);
        } else {
            poseStack.translate(0.5D, 0.35D, 0.5D);
            poseStack.scale(0.35F, 0.35F, 0.35F);
            LegacyPoseRotations.rotateYDegrees(poseStack, -90.0F);
            poseStack.translate(0.0D, -0.5D, 0.5D);
            renderInventoryHalf(true, poseStack, buffer, packedLight, packedOverlay);
            poseStack.translate(0.0D, 0.0D, -1.0D);
            renderInventoryHalf(false, poseStack, buffer, packedLight, packedOverlay);
        }
        poseStack.popPose();
    }

    private static void renderHalf(BlockState state, boolean left, double offsetX, double offsetZ,
            PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        poseStack.translate(offsetX + 0.5D, 0.0D, offsetZ + 0.5D);
        LegacyPoseRotations.rotateYDegrees(poseStack, CraneSplitterBlock.legacyRenderRotationDegrees(state));
        drawSplitter(left, poseStack, buffer, packedLight, packedOverlay, true);
        poseStack.popPose();
    }

    private static void renderInventoryHalf(boolean left, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay) {
        drawSplitter(left, poseStack, buffer, packedLight, packedOverlay, false);
    }

    private static void drawSplitter(boolean left, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, boolean legacyShadow) {
        renderPart(TOP, left ? TOP_LEFT : TOP_RIGHT, poseStack, buffer, packedLight, packedOverlay, legacyShadow);
        renderPart(BOTTOM, left ? TOP_RIGHT : TOP_LEFT, poseStack, buffer, packedLight, packedOverlay, legacyShadow);
        if (left) {
            renderPart(LEFT_PART, LEFT, poseStack, buffer, packedLight, packedOverlay, legacyShadow);
        } else {
            renderPart(RIGHT_PART, RIGHT, poseStack, buffer, packedLight, packedOverlay, legacyShadow);
        }
        renderPart(BACK, left ? BACK_LEFT : BACK_RIGHT, poseStack, buffer, packedLight, packedOverlay, legacyShadow);
        renderPart(FRONT, left ? FRONT_LEFT : FRONT_RIGHT, poseStack, buffer, packedLight, packedOverlay, legacyShadow);
        renderPart(INNER_PART, INNER, poseStack, buffer, packedLight, packedOverlay, legacyShadow);
        renderPart(INNER_LEFT, INNER_SIDE, poseStack, buffer, packedLight, packedOverlay, legacyShadow);
        renderPart(INNER_RIGHT, INNER_SIDE, poseStack, buffer, packedLight, packedOverlay, legacyShadow);
        renderPart(INNER_TOP, INNER_SIDE, poseStack, buffer, packedLight, packedOverlay, legacyShadow);
        renderPart(INNER_BOTTOM, BELT, poseStack, buffer, packedLight, packedOverlay, legacyShadow);
    }

    private static void renderPart(LegacyWavefrontModel.SelectionHandle handle, ResourceLocation sprite,
            PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay, boolean legacyShadow) {
        ObjBlockModels.SPLITTER.renderOnlyInCallOrderWithSprite(LegacyTexturedQuadRenderer.blockSprite(sprite), poseStack, buffer, packedLight, packedOverlay,
                handle, legacyShadow, com.hbm.ntm.client.obj.LegacyTexturedRenderMode.CUTOUT_CULL);
    }

    private static ResourceLocation sprite(String name) {
        return new ResourceLocation(com.hbm.ntm.HbmNtm.MOD_ID, "block/" + name);
    }
}
