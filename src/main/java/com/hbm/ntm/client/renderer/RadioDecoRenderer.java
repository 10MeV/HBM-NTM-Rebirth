package com.hbm.ntm.client.renderer;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.LegacyMachineRenderShapes;
import com.hbm.ntm.block.RadioboxBlock;
import com.hbm.ntm.block.RadioReceiverBlock;
import com.hbm.ntm.blockentity.RadioboxBlockEntity;
import com.hbm.ntm.blockentity.RadioReceiverBlockEntity;
import com.hbm.ntm.client.obj.LegacyRadioModels;
import com.hbm.ntm.client.obj.LegacyTexturedRenderMode;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

public class RadioDecoRenderer<T extends BlockEntity> implements BlockEntityRenderer<T> {
    private static final ResourceLocation RADIOBOX_TEXTURE =
            new ResourceLocation(HbmNtm.MOD_ID, "textures/models/model_radio.png");
    private static final ResourceLocation RADIOREC_TEXTURE =
            new ResourceLocation(HbmNtm.MOD_ID, "textures/models/model_radio_receiver.png");

    public RadioDecoRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public int getViewDistance() {
        return LegacyBlockEntityRenderDistances.machine();
    }

    @Override
    public boolean shouldRender(T blockEntity, Vec3 cameraPos) {
        boolean renderReceiverFallback = blockEntity instanceof RadioReceiverBlockEntity
                && LegacyMachineRenderShapes.renderChunkBakedStaticsInBer();
        return (blockEntity instanceof RadioboxBlockEntity || renderReceiverFallback)
                && BlockEntityRenderer.super.shouldRender(blockEntity, cameraPos)
                && LegacyBlockEntityRenderCulling.shouldRenderMachine(blockEntity, getViewDistance());
    }

    @Override
    public void render(T blockEntity, float partialTick, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay) {
        if (!LegacyBlockEntityRenderCulling.shouldRenderMachine(blockEntity, getViewDistance())) {
            return;
        }
        BlockState state = blockEntity.getBlockState();
        if (blockEntity instanceof RadioboxBlockEntity box) {
            try (var cullingScope = LegacyBlockEntityRenderCulling.recordMachineSubmissionScope(blockEntity)) {
                renderRadiobox(state, box.isInfinite() || active(state),
                        LegacyMachineRenderShapes.renderChunkBakedStaticsInBer(),
                        poseStack, buffer, packedLight, packedOverlay);
            }
        } else if (blockEntity instanceof RadioReceiverBlockEntity
                && LegacyMachineRenderShapes.renderChunkBakedStaticsInBer()) {
            try (var cullingScope = LegacyBlockEntityRenderCulling.recordMachineSubmissionScope(blockEntity)) {
                renderRadioReceiver(state, poseStack, buffer, packedLight, packedOverlay);
            }
        }
    }

    public static void renderItem(BlockState state, ItemDisplayContext displayContext, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.5D, 0.5D);
        LegacyPoseRotations.rotateXDegrees(poseStack, 30.0F);
        LegacyPoseRotations.rotateYDegrees(poseStack, 45.0F);
        poseStack.scale(0.55F, 0.55F, 0.55F);
        poseStack.translate(-0.5D, -0.5D, -0.5D);
        if (state.getBlock() instanceof RadioboxBlock) {
            renderRadiobox(state.setValue(RadioboxBlock.FACING, Direction.SOUTH), false, poseStack, buffer,
                    packedLight, packedOverlay);
        } else {
            renderRadioReceiver(state.setValue(RadioReceiverBlock.FACING, Direction.SOUTH), poseStack, buffer,
                    packedLight, packedOverlay);
        }
        poseStack.popPose();
    }

    private static void renderRadioReceiver(BlockState state, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay) {
        Direction facing = state.hasProperty(RadioReceiverBlock.FACING)
                ? state.getValue(RadioReceiverBlock.FACING)
                : Direction.SOUTH;

        poseStack.pushPose();
        applyLegacyRoot(poseStack, radioReceiverYaw(facing));
        LegacyRadioModels.BROADCASTER.render(RADIOREC_TEXTURE, poseStack, buffer, packedLight, packedOverlay,
                LegacyTexturedRenderMode.CUTOUT_CULL);
        poseStack.popPose();
    }

    private static void renderRadiobox(BlockState state, boolean active, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay) {
        renderRadiobox(state, active, true, poseStack, buffer, packedLight, packedOverlay);
    }

    private static void renderRadiobox(BlockState state, boolean active, boolean renderStaticBody,
            PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay) {
        Direction facing = state.hasProperty(RadioboxBlock.FACING)
                ? state.getValue(RadioboxBlock.FACING)
                : Direction.SOUTH;

        poseStack.pushPose();
        applyLegacyRoot(poseStack, radioboxYaw(facing));
        poseStack.translate(0.0D, 0.0D, 1.0D);
        if (renderStaticBody) {
            LegacyRadioModels.RADIO_BODY.render(RADIOBOX_TEXTURE, poseStack, buffer, packedLight, packedOverlay,
                    LegacyTexturedRenderMode.CUTOUT_CULL);
        }
        poseStack.pushPose();
        poseStack.translate(4.0D / 16.0D, 1.0D, -10.0D / 16.0D);
        LegacyPoseRotations.rotateXDegrees(poseStack, active ? -160.0F : -20.0F);
        LegacyRadioModels.RADIO_LEVER.render(RADIOBOX_TEXTURE, poseStack, buffer, packedLight, packedOverlay,
                LegacyTexturedRenderMode.CUTOUT_CULL);
        poseStack.popPose();
        poseStack.popPose();
    }

    private static void applyLegacyRoot(PoseStack poseStack, float yaw) {
        poseStack.translate(0.5D, 1.5D, 0.5D);
        LegacyPoseRotations.rotateZDegrees(poseStack, 180.0F);
        LegacyPoseRotations.rotateYDegrees(poseStack, yaw);
    }

    private static float radioReceiverYaw(Direction facing) {
        return switch (facing) {
            case NORTH -> 180.0F;
            case WEST -> 90.0F;
            case EAST -> 270.0F;
            default -> 0.0F;
        };
    }

    private static float radioboxYaw(Direction facing) {
        return switch (facing) {
            case NORTH -> 180.0F;
            case WEST -> 90.0F;
            case EAST -> 270.0F;
            default -> 0.0F;
        };
    }

    private static boolean active(BlockState state) {
        return state.hasProperty(RadioboxBlock.ACTIVE) && state.getValue(RadioboxBlock.ACTIVE);
    }

}
