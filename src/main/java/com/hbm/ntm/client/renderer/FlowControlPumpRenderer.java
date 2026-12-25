package com.hbm.ntm.client.renderer;

import com.hbm.ntm.block.HorizontalMachineBlock;
import com.hbm.ntm.blockentity.FlowControlPumpBlockEntity;
import com.hbm.ntm.client.obj.ObjMachineModels;
import com.hbm.ntm.client.obj.LegacyWavefrontModel;
import com.hbm.ntm.client.obj.LegacyTexturedRenderMode;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.Vec3;

public class FlowControlPumpRenderer implements BlockEntityRenderer<FlowControlPumpBlockEntity> {
    private static final net.minecraft.resources.ResourceLocation TEXTURE =
            new net.minecraft.resources.ResourceLocation(com.hbm.ntm.HbmNtm.MOD_ID, "textures/models/network/flow_control_pump.png");
    private static final java.util.Map<String, LegacyWavefrontModel.SelectionHandle> PARTS = java.util.Map.of(
            "Pump", ObjMachineModels.FLOW_CONTROL_PUMP.prepareRenderOnlyInCallOrder("Pump"),
            "Rotor", ObjMachineModels.FLOW_CONTROL_PUMP.prepareRenderOnlyInCallOrder("Rotor"),
            "RailTop", ObjMachineModels.FLOW_CONTROL_PUMP.prepareRenderOnlyInCallOrder("RailTop"),
            "RailBottom", ObjMachineModels.FLOW_CONTROL_PUMP.prepareRenderOnlyInCallOrder("RailBottom"));
    static void part(String name, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        ObjMachineModels.FLOW_CONTROL_PUMP.renderOnlyInCallOrder(TEXTURE, poses, buffers, light, overlay,
                PARTS.get(name), LegacyTexturedRenderMode.CUTOUT_CULL);
    }
    public FlowControlPumpRenderer(BlockEntityRendererProvider.Context context) { }
    @Override public int getViewDistance() { return LegacyBlockEntityRenderDistances.machine(); }
    @Override public boolean shouldRenderOffScreen(FlowControlPumpBlockEntity host) { return true; }
    @Override public boolean shouldRender(FlowControlPumpBlockEntity host, Vec3 camera) {
        return BlockEntityRenderer.super.shouldRender(host, camera)
                && LegacyBlockEntityRenderCulling.shouldRenderMachine(host, getViewDistance());
    }
    @Override public void render(FlowControlPumpBlockEntity host, float partialTick, PoseStack poses,
            MultiBufferSource buffers, int light, int overlay) {
        if (!LegacyBlockEntityRenderCulling.shouldRenderMachine(host, getViewDistance())) return;
        var model = ObjMachineModels.FLOW_CONTROL_PUMP;
        int modelLight = LegacyRenderLighting.resolveMultiblockLight(host, light);
        poses.pushPose(); poses.translate(.5, 0, .5);
        LegacyPoseRotations.rotateYDegrees(poses, NetworkSeparatorRenderer.yaw(host.getBlockState().getValue(HorizontalMachineBlock.FACING)));
        try (var scope = LegacyBlockEntityRenderCulling.recordMachineSubmissionScope(host)) {
            part("Pump", poses, buffers, modelLight, overlay);
            if (host.hasTopRail()) part("RailTop", poses, buffers, modelLight, overlay);
            if (host.hasBottomRail()) part("RailBottom", poses, buffers, modelLight, overlay);
            poses.translate(0, .5, 0);
            LegacyPoseRotations.rotateZDegrees(poses, -host.rotor(partialTick));
            poses.translate(0, -.5, 0);
            part("Rotor", poses, buffers, modelLight, overlay);
        }
        poses.popPose();
    }
}
