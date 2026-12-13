package com.hbm.ntm.client.renderer;

import com.hbm.ntm.block.LegacyDirectionalShapeBlock;
import com.hbm.ntm.block.LegacySpotlightBlock;
import com.hbm.ntm.blockentity.LegacyLightBlockEntity;
import com.hbm.ntm.client.obj.LegacyObjTransforms;
import com.hbm.ntm.client.obj.LegacyTexturedRenderMode;
import com.hbm.ntm.client.obj.LegacyWavefrontModel;
import com.hbm.ntm.client.obj.ObjLightModels;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.core.Direction;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class LegacyLightBlockEntityRenderer implements BlockEntityRenderer<LegacyLightBlockEntity> {
    private static final LegacyWavefrontModel.SelectionHandle FLOODLIGHT_BASE =
            ObjLightModels.FLOODLIGHT_LEGACY.prepareRenderOnlyInCallOrder("Base");
    private static final LegacyWavefrontModel.SelectionHandle FLOODLIGHT_LIGHTS =
            ObjLightModels.FLOODLIGHT_LEGACY.prepareRenderOnlyInCallOrder("Lights");
    private static final LegacyWavefrontModel.SelectionHandle FLOODLIGHT_LAMPS =
            ObjLightModels.FLOODLIGHT_LEGACY.prepareRenderOnlyInCallOrder("Lamps");
    private static final LegacyWavefrontModel.SelectionHandle[] FLUORO_PARTS = {
            ObjLightModels.FLUORESCENT_LAMP_LEGACY.prepareRenderOnlyInCallOrder("FluoroSingle"),
            ObjLightModels.FLUORESCENT_LAMP_LEGACY.prepareRenderOnlyInCallOrder("FluoroCap"),
            ObjLightModels.FLUORESCENT_LAMP_LEGACY.prepareRenderOnlyInCallOrder("FluoroMid") };
    private static final LegacyWavefrontModel.SelectionHandle CAGE_PART =
            ObjLightModels.CAGE_LAMP_LEGACY.prepareRenderOnlyInCallOrder("CageLamp");
    private static final LegacyWavefrontModel.SelectionHandle HALOGEN_PART =
            ObjLightModels.FLOOD_LAMP_LEGACY.prepareRenderOnlyInCallOrder("FloodLamp");
    private static final net.minecraft.resources.ResourceLocation CAGE_OFF=ObjLightModels.texture("cage_lamp_off"),
            FLUORO_OFF=ObjLightModels.texture("fluorescent_lamp_off"), HALOGEN_OFF=ObjLightModels.texture("flood_lamp_off");

    public LegacyLightBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public int getViewDistance() {
        return LegacyBlockEntityRenderDistances.machine();
    }

    @Override
    public boolean shouldRender(LegacyLightBlockEntity blockEntity, Vec3 cameraPos) {
        return BlockEntityRenderer.super.shouldRender(blockEntity, cameraPos)
                && LegacyBlockEntityRenderCulling.shouldRenderMachine(blockEntity, getViewDistance());
    }

    @Override
    public void render(LegacyLightBlockEntity blockEntity, float partialTick, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (!LegacyBlockEntityRenderCulling.shouldRenderMachine(blockEntity, getViewDistance())) {
            return;
        }
        BlockState state = blockEntity.getBlockState();
        if (!(state.getBlock() instanceof LegacyDirectionalShapeBlock block)) {
            return;
        }
        int modelLight = LegacyRenderLighting.resolveBlockEntityLight(blockEntity, packedLight);

        Direction face = state.getValue(LegacyDirectionalShapeBlock.FACE);
        try (var cullingScope = LegacyBlockEntityRenderCulling.recordMachineSubmissionScope(blockEntity)) {
            if (block.kind() == LegacyDirectionalShapeBlock.Kind.FLOODLIGHT) {
                renderFloodlight(blockEntity, face, state, poseStack, buffer, modelLight, packedLight,
                        packedOverlay);
            } else {
                renderSpotlight(blockEntity, block.kind(), face, state, poseStack, buffer, modelLight, packedOverlay);
            }
        }
    }

    private static void renderSpotlight(LegacyLightBlockEntity entity, LegacyDirectionalShapeBlock.Kind kind, Direction face, BlockState state,
                                        PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        poseStack.translate(
                0.5D - face.getStepX() * 0.5D,
                0.5D - face.getStepY() * 0.5D,
                0.5D - face.getStepZ() * 0.5D);
        LegacyPoseRotations.rotateYDegrees(poseStack, LegacyObjTransforms.yawDegrees(face));
        LegacyPoseRotations.rotateZDegrees(poseStack, -LegacyObjTransforms.pitchDegrees(face));
        LegacyWavefrontModel model;
        LegacyWavefrontModel.SelectionHandle part;
        net.minecraft.resources.ResourceLocation offTexture;
        if (kind == LegacyDirectionalShapeBlock.Kind.SPOTLIGHT_FLUORO && entity.getLevel() != null) {
            var connection = com.hbm.ntm.block.LegacyFluorescentConnections.at(entity.getLevel(), entity.getBlockPos(), state);
            LegacyPoseRotations.rotateXRadians(poseStack, -connection.rollRadians());
            model=ObjLightModels.FLUORESCENT_LAMP_LEGACY;part=FLUORO_PARTS[connection.count()];offTexture=FLUORO_OFF;
        } else if (kind == LegacyDirectionalShapeBlock.Kind.SPOTLIGHT_HALOGEN) {
            model=ObjLightModels.FLOOD_LAMP_LEGACY;part=HALOGEN_PART;offTexture=HALOGEN_OFF;
        } else {
            model=ObjLightModels.CAGE_LAMP_LEGACY;part=CAGE_PART;offTexture=CAGE_OFF;
        }
        // RenderLight samples the old block's on/off icon; darkening the lit texture loses the actual unlit artwork.
        var texture=state.getBlock() instanceof LegacySpotlightBlock spotlight && !spotlight.isActive()?offTexture:model.textureLocation();
        model.renderOnlyInCallOrder(texture,poseStack,buffer,packedLight,packedOverlay,255,255,255,255,false,
                LegacyTexturedRenderMode.CUTOUT_NO_CULL,LegacyWavefrontModel.UvTransform.DEFAULT,part);
        poseStack.popPose();
    }

    private static void renderFloodlight(LegacyLightBlockEntity blockEntity, Direction face, BlockState state,
                                         PoseStack poseStack, MultiBufferSource buffer, int fixedLight,
                                         int movingLight, int packedOverlay) {
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.5D, 0.5D);
        applyFloodlightBaseRotation(poseStack, face);
        poseStack.translate(0.0D, -0.5D, 0.0D);
        boolean topBottomRotated = state.getValue(LegacyDirectionalShapeBlock.TOP_BOTTOM_ROTATED);
        if ((face != Direction.DOWN && face != Direction.UP) || topBottomRotated) {
            LegacyPoseRotations.rotateYDegrees(poseStack, 90.0F);
        }

        renderFloodlightPart(FLOODLIGHT_BASE, poseStack, buffer, fixedLight, packedOverlay, 0xFFFFFF);

        float rotation = blockEntity.rotation();
        if (face == Direction.DOWN) {
            rotation -= 90.0F;
        }
        if (face == Direction.UP) {
            rotation += 90.0F;
        }

        poseStack.pushPose();
        poseStack.translate(0.0D, 0.5D, 0.0D);
        LegacyPoseRotations.rotateZDegrees(poseStack, rotation);
        poseStack.translate(0.0D, -0.5D, 0.0D);
        renderFloodlightPart(FLOODLIGHT_LIGHTS, poseStack, buffer, movingLight, packedOverlay, 0xFFFFFF);
        renderFloodlightPart(FLOODLIGHT_LAMPS, poseStack, buffer,
                blockEntity.isOn() ? LightTexture.FULL_BRIGHT : movingLight, packedOverlay,
                blockEntity.isOn() ? 0xFFFFFF : 0x404040);
        poseStack.popPose();

        poseStack.popPose();
    }

    private static void renderFloodlightPart(LegacyWavefrontModel.SelectionHandle handle, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay, int color) {
        ObjLightModels.FLOODLIGHT_LEGACY.renderOnlyInCallOrder(ObjLightModels.FLOODLIGHT_LEGACY.textureLocation(),
                poseStack, buffer, packedLight, packedOverlay,
                color >> 16 & 255, color >> 8 & 255, color & 255, 255, false,
                LegacyTexturedRenderMode.CUTOUT_NO_CULL, LegacyWavefrontModel.UvTransform.DEFAULT, handle);
    }

    private static void applyFloodlightBaseRotation(PoseStack poseStack, Direction face) {
        switch (face) {
            case DOWN -> LegacyPoseRotations.rotateXDegrees(poseStack, 180.0F);
            case NORTH -> {
                LegacyPoseRotations.rotateXDegrees(poseStack, 90.0F);
                LegacyPoseRotations.rotateZDegrees(poseStack, 180.0F);
            }
            case SOUTH -> LegacyPoseRotations.rotateXDegrees(poseStack, 90.0F);
            case WEST -> {
                LegacyPoseRotations.rotateXDegrees(poseStack, 90.0F);
                LegacyPoseRotations.rotateZDegrees(poseStack, 90.0F);
            }
            case EAST -> {
                LegacyPoseRotations.rotateXDegrees(poseStack, 90.0F);
                LegacyPoseRotations.rotateZDegrees(poseStack, 270.0F);
            }
            default -> {
            }
        }
    }
}
