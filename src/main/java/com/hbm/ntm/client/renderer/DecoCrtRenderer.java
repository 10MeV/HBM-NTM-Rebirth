package com.hbm.ntm.client.renderer;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.DecoCrtBlock;
import com.hbm.ntm.blockentity.DecoCrtBlockEntity;
import com.hbm.ntm.client.obj.LegacyTexturedQuadRenderer;
import com.hbm.ntm.client.obj.LegacyWavefrontModel;
import com.hbm.ntm.client.obj.ObjBlockModels;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Exact modern carrier for RenderCRT's two OBJ parts and its variant full-bright screen rule. */
public final class DecoCrtRenderer implements BlockEntityRenderer<DecoCrtBlockEntity> {
    private static final LegacyWavefrontModel MODEL = ObjBlockModels.CRT;
    private static final LegacyWavefrontModel.SelectionHandle MONITOR = MODEL.prepareRenderOnlyInCallOrder("Monitor");
    private static final LegacyWavefrontModel.SelectionHandle SCREEN = MODEL.prepareRenderOnlyInCallOrder("Screen");

    public DecoCrtRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public int getViewDistance() {
        return LegacyBlockEntityRenderDistances.machine();
    }

    @Override
    public boolean shouldRender(DecoCrtBlockEntity blockEntity, Vec3 cameraPos) {
        return BlockEntityRenderer.super.shouldRender(blockEntity, cameraPos)
                && LegacyBlockEntityRenderCulling.shouldRenderMachine(blockEntity, getViewDistance());
    }

    @Override
    public void render(DecoCrtBlockEntity blockEntity, float partialTick, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay) {
        if (!LegacyBlockEntityRenderCulling.shouldRenderMachine(blockEntity, getViewDistance())) {
            return;
        }
        try (var scope = LegacyBlockEntityRenderCulling.recordMachineSubmissionScope(blockEntity)) {
            renderModel(blockEntity.getBlockState(), poseStack, buffer,
                    LegacyRenderLighting.resolveBlockEntityLight(blockEntity, packedLight), packedOverlay);
        }
    }

    public static void renderItemModel(BlockState state, int variant, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay) {
        // RenderCRT's inventory branch renders the whole OBJ at ordinary inventory
        // brightness, in source group order (Screen, Monitor). The world-only
        // full-bright Screen rule must not leak into blinking/BSOD item previews.
        // Keep the existing item carrier's world-root cancellation unchanged.
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.0D, 0.5D);
        LegacyPoseRotations.rotateYDegrees(poseStack, legacyYaw(Direction.NORTH));
        MODEL.renderWithSprite(sprite(variant), poseStack, buffer, packedLight, packedOverlay,
                0.0F, 0.0F, 0.0F, false);
        poseStack.popPose();
    }

    private static void renderModel(BlockState state, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay) {
        int variant = state.getValue(DecoCrtBlock.VARIANT);
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.0D, 0.5D);
        LegacyPoseRotations.rotateYDegrees(poseStack, legacyYaw(state.getValue(DecoCrtBlock.FACING)));
        TextureAtlasSprite sprite = sprite(variant);
        MODEL.renderOnlyInCallOrderWithSprite(sprite, poseStack, buffer, packedLight, packedOverlay, MONITOR);
        MODEL.renderOnlyInCallOrderWithSprite(sprite, poseStack, buffer,
                variant >= 2 ? LightTexture.FULL_BRIGHT : packedLight, packedOverlay, SCREEN);
        poseStack.popPose();
    }

    // Legacy RenderCRT used an IIcon. The atlas selects one 32x32 frame of crt_blinking.
    private static TextureAtlasSprite sprite(int variant) {
        String name = switch (variant) {
            case 1 -> "crt_broken";
            case 2 -> "crt_blinking";
            case 3 -> "crt_bsod";
            default -> "crt_clean";
        };
        return LegacyTexturedQuadRenderer.blockSprite(HbmNtm.MOD_ID, "block/legacy_blocks/" + name);
    }

    private static float legacyYaw(Direction facing) {
        return switch (facing) {
            case NORTH -> 90.0F;
            case WEST -> 0.0F;
            case SOUTH -> 270.0F;
            case EAST -> 180.0F;
            default -> 90.0F;
        };
    }
}
