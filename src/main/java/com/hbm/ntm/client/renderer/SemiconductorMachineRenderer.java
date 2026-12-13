package com.hbm.ntm.client.renderer;

import com.hbm.ntm.block.SemiconductorMachineBlock;
import com.hbm.ntm.blockentity.SemiconductorMachineBlockEntity;
import com.hbm.ntm.client.obj.ObjAnimatedScenes;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.Vec3;

/** Authored scenes share the existing optimized OBJ renderer, lighting and culling. */
public final class SemiconductorMachineRenderer implements BlockEntityRenderer<SemiconductorMachineBlockEntity> {
    public SemiconductorMachineRenderer(BlockEntityRendererProvider.Context context) { }
    @Override public int getViewDistance() { return 512; }
    @Override public boolean shouldRenderOffScreen(SemiconductorMachineBlockEntity machine) { return true; }
    @Override public boolean shouldRender(SemiconductorMachineBlockEntity machine, Vec3 camera) {
        return machine.getBlockPos().distToCenterSqr(camera) < 262144.0D
                && LegacyBlockEntityRenderCulling.shouldRenderMachine(machine, 512);
    }
    @Override public void render(SemiconductorMachineBlockEntity machine, float partial, PoseStack pose,
            MultiBufferSource buffer, int light, int overlay) {
        if (!LegacyBlockEntityRenderCulling.shouldRenderMachine(machine, 512)) return;
        var facing = machine.getBlockState().getValue(SemiconductorMachineBlock.FACING);
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(switch (facing) {
            case EAST -> -90; case SOUTH -> 180; case WEST -> 90; default -> 0;
        }));
        pose.translate(-.5, 0, -.5);
        try (var scope = LegacyBlockEntityRenderCulling.recordMachineSubmissionScope(machine)) {
            ObjAnimatedScenes.get(machine.kind().scene()).render(machine.animationMillis(partial), pose, buffer,
                    LegacyRenderLighting.resolveBlockEntityLight(machine, light), overlay);
        } finally {
            pose.popPose();
        }
    }
}
