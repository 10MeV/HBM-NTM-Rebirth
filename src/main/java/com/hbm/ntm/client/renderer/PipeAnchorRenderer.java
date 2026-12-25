package com.hbm.ntm.client.renderer;

import com.hbm.ntm.block.LegacyMachineRenderShapes;
import com.hbm.ntm.blockentity.FluidPipeAnchorBlockEntity;
import com.hbm.ntm.blockentity.PipeAnchor;
import com.hbm.ntm.client.obj.LegacyWavefrontModel;
import com.hbm.ntm.client.obj.ObjNetworkModels;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.hbm.ntm.util.ColorUtil;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

public final class PipeAnchorRenderer<T extends BlockEntity & PipeAnchor> implements BlockEntityRenderer<T> {
    private static final LegacyWavefrontModel MODEL = ObjNetworkModels.PIPE_ANCHOR_LEGACY;
    private static final LegacyWavefrontModel.SelectionHandle ANCHOR =
            MODEL.prepareRenderOnlyInCallOrder("Anchor");
    private static final LegacyWavefrontModel.SelectionHandle PIPE =
            MODEL.prepareRenderOnlyInCallOrder("Pipe");
    private static final LegacyWavefrontModel.SelectionHandle RING =
            MODEL.prepareRenderOnlyInCallOrder("Ring");

    private final ResourceLocation texture;

    public PipeAnchorRenderer(String textureName) {
        this.texture = ObjNetworkModels.texture(textureName);
    }

    @Override
    public boolean shouldRenderOffScreen(T anchor) {
        return false;
    }

    @Override
    public boolean shouldRender(T anchor, Vec3 cameraPos) {
        return hasBerVisuals(anchor)
                && BlockEntityRenderer.super.shouldRender(anchor, cameraPos)
                && LegacyBlockEntityRenderCulling.shouldRenderMachine(anchor, getViewDistance());
    }

    @Override
    public int getViewDistance() {
        return LegacyBlockEntityRenderDistances.machine();
    }

    @Override
    public void render(T anchor, float partialTick, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay) {
        boolean renderStaticAnchor = LegacyMachineRenderShapes.renderChunkBakedStaticsInBer();
        boolean renderRemoteConnections = anchor.hasRemoteConnections();
        if (!renderStaticAnchor && !renderRemoteConnections) {
            return;
        }
        if (!LegacyBlockEntityRenderCulling.shouldRenderMachine(anchor, getViewDistance())) {
            return;
        }
        int modelLight = LegacyRenderLighting.resolveMultiblockLight(anchor, packedLight);
        Direction facing = anchor.getBlockState().hasProperty(BlockStateProperties.FACING)
                ? anchor.getBlockState().getValue(BlockStateProperties.FACING)
                : Direction.UP;

        try (var cullingScope = LegacyBlockEntityRenderCulling.recordMachineSubmissionScope(anchor)) {
            if (renderStaticAnchor) {
                poseStack.pushPose();
                poseStack.translate(0.5D, 0.5D, 0.5D);
                rotateToFacing(poseStack, facing);
                poseStack.translate(0.0D, -0.5D, 0.0D);
                renderPart(ANCHOR, poseStack, buffer, modelLight, packedOverlay);
                poseStack.popPose();
            }

            if (renderRemoteConnections) {
                renderRemoteConnections(anchor, poseStack, buffer, modelLight, packedOverlay);
            }
        }
    }

    private static void rotateToFacing(PoseStack poseStack, Direction facing) {
        switch (facing) {
            case DOWN -> LegacyPoseRotations.rotateXDegrees(poseStack, 180.0F);
            case UP -> {
            }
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
        }
    }

    private void renderRemoteConnections(T anchor, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay) {
        Level level = anchor.getLevel();
        if (level == null) {
            return;
        }

        BlockPos anchorPos = anchor.getBlockPos();
        double anchorX = anchorPos.getX() + 0.5D;
        double anchorY = anchorPos.getY() + 0.5D;
        double anchorZ = anchorPos.getZ() + 0.5D;
        var fluidType = anchor instanceof FluidPipeAnchorBlockEntity fluid ? fluid.getFluidType() : null;
        int color = fluidType == null ? 0xFFFFFF : ColorUtil.lightenColor(fluidType.getColor(), 0.25D);
        for (BlockPos remotePos : anchor.getRemoteConnectionsView()) {
            BlockEntity blockEntity = level.getBlockEntity(remotePos);
            double connectionX = remotePos.getX() + 0.5D;
            double connectionY = remotePos.getY() + 0.5D;
            double connectionZ = remotePos.getZ() + 0.5D;
            if (!(blockEntity instanceof PipeAnchor other) || other.getClass() != anchor.getClass()
                    || (other instanceof FluidPipeAnchorBlockEntity fluid && fluidType != fluid.getFluidType())
                    || !other.hasRemoteConnection(anchorPos)
                    || !isDominant(anchorX, anchorY, anchorZ, connectionX, connectionY, connectionZ)) {
                continue;
            }
            renderConnection(anchorX, anchorY, anchorZ, connectionX, connectionY, connectionZ,
                    color,
                    poseStack, buffer, packedLight, packedOverlay);
        }
    }

    private boolean hasBerVisuals(T anchor) {
        return LegacyMachineRenderShapes.renderChunkBakedStaticsInBer() || anchor.hasRemoteConnections();
    }

    private void renderConnection(double anchorX, double anchorY, double anchorZ,
            double connectionX, double connectionY, double connectionZ, int color,
            PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay) {
        double dX = connectionX - anchorX;
        double dY = connectionY - anchorY;
        double dZ = connectionZ - anchorZ;
        double hyp = Math.sqrt(dX * dX + dZ * dZ);
        double yaw = Math.toDegrees(Math.atan2(dX, dZ));
        double pitch = Math.toDegrees(Math.atan2(dY, hyp));
        double length = Math.sqrt(dX * dX + dY * dY + dZ * dZ);
        if (length <= 0.0D) {
            return;
        }

        int red = color >> 16 & 255;
        int green = color >> 8 & 255;
        int blue = color & 255;

        poseStack.pushPose();
        poseStack.translate(0.5D, 0.5D, 0.5D);
        LegacyPoseRotations.rotateYDegrees(poseStack, (float) yaw);
        LegacyPoseRotations.rotateXDegrees(poseStack, (float) (90.0D - pitch));

        poseStack.pushPose();
        poseStack.scale(1.0F, (float) length, 1.0F);
        poseStack.translate(0.0D, -0.5D, 0.0D);
        renderPart(PIPE, poseStack, buffer, packedLight, packedOverlay, red, green, blue);
        poseStack.popPose();

        poseStack.pushPose();
        poseStack.translate(0.0D, length / 2.0D - 1.5D, 0.0D);
        renderPart(RING, poseStack, buffer, packedLight, packedOverlay);
        poseStack.popPose();

        poseStack.popPose();
    }

    private void renderPart(LegacyWavefrontModel.SelectionHandle handle, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay) {
        MODEL.renderOnlyInCallOrder(texture, poseStack, buffer, packedLight, packedOverlay, handle);
    }

    private void renderPart(LegacyWavefrontModel.SelectionHandle handle, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay, int red, int green, int blue) {
        MODEL.renderOnlyInCallOrder(texture, poseStack, buffer, packedLight, packedOverlay,
                red, green, blue, 255, false, handle);
    }

    /**
     * Matches the legacy renderer's single-owner rule so a connected pair does not render the pipe twice.
     */
    public static boolean isDominant(double firstX, double firstY, double firstZ,
            double secondX, double secondY, double secondZ) {
        if (firstX < secondX) {
            return true;
        }
        if (firstX > secondX) {
            return false;
        }
        if (firstY < secondY) {
            return true;
        }
        if (firstY > secondY) {
            return false;
        }
        return firstZ < secondZ;
    }
}
