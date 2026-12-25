package com.hbm.ntm.client.renderer;

import com.hbm.ntm.block.HorizontalMachineBlock;
import com.hbm.ntm.blockentity.NetworkSeparatorBlockEntity;
import com.hbm.ntm.client.obj.LegacyWavefrontModel;
import com.hbm.ntm.client.obj.ObjMachineModels;
import com.hbm.ntm.client.obj.LegacyTexturedRenderMode;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;

public class NetworkSeparatorRenderer implements BlockEntityRenderer<NetworkSeparatorBlockEntity> {
    public NetworkSeparatorRenderer(BlockEntityRendererProvider.Context context) { }
    @Override public int getViewDistance() { return LegacyBlockEntityRenderDistances.machine(); }
    @Override public boolean shouldRenderOffScreen(NetworkSeparatorBlockEntity host) { return true; }
    @Override public boolean shouldRender(NetworkSeparatorBlockEntity host, Vec3 camera) {
        return BlockEntityRenderer.super.shouldRender(host, camera)
                && LegacyBlockEntityRenderCulling.shouldRenderMachine(host, getViewDistance());
    }
    @Override public void render(NetworkSeparatorBlockEntity host, float partialTick, PoseStack poses,
            MultiBufferSource buffers, int light, int overlay) {
        if (!LegacyBlockEntityRenderCulling.shouldRenderMachine(host, getViewDistance())) return;
        poses.pushPose();
        poses.translate(.5, 0, .5);
        LegacyPoseRotations.rotateYDegrees(poses, yaw(host.getBlockState().getValue(HorizontalMachineBlock.FACING)));
        try (var scope = LegacyBlockEntityRenderCulling.recordMachineSubmissionScope(host)) {
            ObjMachineModels.NETWORK_SEPARATOR.renderAll(poses, buffers, LegacyRenderLighting.resolveMultiblockLight(host, light), overlay,
                    LegacyTexturedRenderMode.CUTOUT_CULL);
        }
        poses.popPose();
    }
    static float yaw(Direction facing) {
        return switch (facing) { case NORTH -> 90; case SOUTH -> 270; case WEST -> 180; default -> 0; };
    }
    public static void renderItem(boolean pump, ItemDisplayContext context, PoseStack poses,
            MultiBufferSource buffers, int light, int overlay) {
        LegacyWavefrontModel model = pump ? ObjMachineModels.FLOW_CONTROL_PUMP : ObjMachineModels.NETWORK_SEPARATOR;
        poses.pushPose();
        var bounds = pump ? model.boundsOnly("Pump", "Rotor", "RailBottom") : model.boundsOnly();
        if (context == ItemDisplayContext.GUI) {
            PoseStack projection = new PoseStack();
            LegacyPoseRotations.rotateXDegrees(projection, 20);
            LegacyPoseRotations.rotateYDegrees(projection, 235);
            var projected = pump ? model.boundsOnlyTransformed(projection.last().pose(), "Pump", "Rotor", "RailBottom")
                    : model.boundsOnlyTransformed(projection.last().pose());
            float scale = (float) (.84 / Math.max(.001, Math.max(projected.getXsize(), projected.getYsize())));
            poses.translate(.5, .5, 0); poses.scale(scale, scale, scale);
            poses.translate(-projected.getCenter().x, -projected.getCenter().y, -projected.getCenter().z);
            LegacyPoseRotations.rotateXDegrees(poses, 20); LegacyPoseRotations.rotateYDegrees(poses, 235);
        } else {
            poses.translate(.5, .5, .5); LegacyPoseRotations.rotateYDegrees(poses, 180);
            poses.scale(.5f, .5f, .5f); poses.translate(-bounds.getCenter().x, -bounds.getCenter().y, -bounds.getCenter().z);
        }
        if (pump) {
            FlowControlPumpRenderer.part("Pump", poses, buffers, light, overlay);
            FlowControlPumpRenderer.part("Rotor", poses, buffers, light, overlay);
            FlowControlPumpRenderer.part("RailBottom", poses, buffers, light, overlay);
        } else model.renderAll(poses, buffers, light, overlay, LegacyTexturedRenderMode.CUTOUT_CULL);
        poses.popPose();
    }
}
