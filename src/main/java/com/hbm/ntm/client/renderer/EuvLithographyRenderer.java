package com.hbm.ntm.client.renderer;

import com.hbm.ntm.block.EuvLithographyBlock;
import com.hbm.ntm.blockentity.EuvLithographyBlockEntity;
import com.hbm.ntm.client.obj.ObjAnimatedScenes;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

public final class EuvLithographyRenderer implements BlockEntityRenderer<EuvLithographyBlockEntity> {
    public EuvLithographyRenderer(BlockEntityRendererProvider.Context context) { }
    @Override public int getViewDistance() { return 512; }
    @Override public boolean shouldRenderOffScreen(EuvLithographyBlockEntity machine) { return true; }
    @Override public boolean shouldRender(EuvLithographyBlockEntity machine, Vec3 camera) {
        return machine.getBlockPos().distToCenterSqr(camera) < 262144.0D
                && LegacyBlockEntityRenderCulling.shouldRenderMachine(machine, 512);
    }
    @Override public void render(EuvLithographyBlockEntity machine, float partial, PoseStack pose,
            MultiBufferSource buffer, int light, int overlay) {
        if (!LegacyBlockEntityRenderCulling.shouldRenderMachine(machine, 512)) return;
        Direction facing = machine.getBlockState().getValue(EuvLithographyBlock.FACING);
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(switch (facing) {
            case EAST -> -90; case SOUTH -> 180; case WEST -> 90; default -> 0;
        }));
        pose.translate(-.5, 0, -.5);
        try (var scope = LegacyBlockEntityRenderCulling.recordMachineSubmissionScope(machine)) {
            var scene = ObjAnimatedScenes.get(ObjAnimatedScenes.EUV);
            int packedLight = LegacyRenderLighting.resolveBlockEntityLight(machine, light);
            if (machine.isInterrupted()) scene.renderInterrupted(machine.isAlarmLampLit(), pose, buffer, packedLight, overlay);
            else scene.render(machine.animationMillis(partial), pose, buffer, packedLight, overlay);
        } finally {
            pose.popPose();
        }
    }
}
