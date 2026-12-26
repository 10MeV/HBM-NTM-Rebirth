package com.hbm.ntm.client.renderer;

import com.hbm.ntm.block.HorizontalMachineBlock;
import com.hbm.ntm.blockentity.BlackHoleCompressorBlockEntity;
import com.hbm.ntm.client.obj.LegacyBeamRenderer;
import com.hbm.ntm.client.obj.ObjAnimatedScene;
import com.hbm.ntm.client.obj.ObjAnimatedScenes;
import com.hbm.ntm.client.render.HbmBlackHoleEffects;
import com.hbm.ntm.client.render.LegacyMachineEffectPresenter;
import com.hbm.ntm.client.render.shader.HbmShaderCompatibilityDetector;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** The two authored BH06 scenes, shared OBJ animation, ICF beams and black-hole postprocess. */
public final class BlackHoleCompressorRenderer implements BlockEntityRenderer<BlackHoleCompressorBlockEntity> {
    public static final float INITIAL_DIAMETER = 1.0F;
    public static final float TERMINAL_DIAMETER = 0.3F;
    private static final HbmBlackHoleEffects.BlackHoleSpec HOLE =
            HbmBlackHoleEffects.BlackHoleSpec.of(INITIAL_DIAMETER * .5F, Integer.MAX_VALUE)
                    .withFade(0, Integer.MAX_VALUE - 1).withAccretionDiskScale(.25F, .25F);
    private static final String[] LENSES = {
            "322_contact_light", "397_contact_light", "472_contact_light", "547_contact_light"
    };
    // Centers of the inward source mesh faces, in their own exported local axes (x,z,-y).
    private static final double[][] LENS_FACE = {
            {-.022095203399658203, 0, .022097110748291016},
            {.022097110748291016, 0, .022097110748291016},
            {.022097110748291016, 0, -.022095203399658203},
            {-.022095203399658203, 0, -.022095203399658203}
    };

    public BlackHoleCompressorRenderer(BlockEntityRendererProvider.Context context) { }
    @Override public int getViewDistance() { return 512; }
    @Override public boolean shouldRenderOffScreen(BlackHoleCompressorBlockEntity machine) { return true; }
    @Override public boolean shouldRender(BlackHoleCompressorBlockEntity machine, Vec3 camera) {
        return machine.getBlockPos().distToCenterSqr(camera) < 262144.0D
                && LegacyBlockEntityRenderCulling.shouldRenderMachine(machine, 512);
    }

    @Override public void render(BlackHoleCompressorBlockEntity machine, float partial, PoseStack pose,
            MultiBufferSource buffer, int light, int overlay) {
        if (!LegacyBlockEntityRenderCulling.shouldRenderMachine(machine, 512)) return;
        var facing = machine.getBlockState().getValue(HorizontalMachineBlock.FACING);
        boolean working = machine.isWorking();
        ObjAnimatedScene scene = ObjAnimatedScenes.get(working
                ? ObjAnimatedScenes.BLACK_HOLE_COMPRESSOR_WORK : ObjAnimatedScenes.BLACK_HOLE_COMPRESSOR_STATIC);
        int time = (int) Math.floorMod(machine.animationMillis(partial), 3200L);
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(switch (facing) {
            case EAST -> -90; case SOUTH -> 180; case WEST -> 90; default -> 0;
        }));
        pose.translate(-3.5, 0, -3.5);
        try (var scope = LegacyBlockEntityRenderCulling.recordMachineSubmissionScope(machine);
                var lighting = LegacyRenderLighting.pushModelViewSampling(machine, pose.last().pose())) {
            scene.render(working ? time : 0, pose, buffer,
                    LegacyRenderLighting.resolveMultiblockLight(machine, light), overlay);
            var minecraft = Minecraft.getInstance();
            boolean mainWorld = machine.getLevel() == minecraft.level && minecraft.level != null
                    && minecraft.level.getBlockEntity(machine.getBlockPos()) == machine
                    && buffer == minecraft.renderBuffers().bufferSource()
                    && !HbmShaderCompatibilityDetector.isRenderingShadowPass();
            if (mainWorld && machine.isBlackHoleActive()) {
                float radius = diameter(machine.getBlackHoleMass(partial)) * .5F;
                var pos = machine.getBlockPos();
                HbmBlackHoleEffects.submitMachineBlackHole(machine, pos.getX() + .5,
                        pos.getY() + 2.6875, pos.getZ() + .5, HOLE.withEventHorizonRadius(radius));
                if (working) renderBeams(machine, scene, time, pose, buffer);
            }
        } finally {
            pose.popPose();
        }
    }

    public static float diameter(float remainingMass) {
        return TERMINAL_DIAMETER + (INITIAL_DIAMETER - TERMINAL_DIAMETER) * Mth.clamp(remainingMass, 0, 1);
    }

    private static void renderBeams(BlackHoleCompressorBlockEntity machine, ObjAnimatedScene scene, int time,
            PoseStack pose, MultiBufferSource buffer) {
        for (int i = 0; i < LENSES.length; i++) {
            double x = scene.channel(LENSES[i], time, 0) + LENS_FACE[i][0];
            double y = scene.channel(LENSES[i], time, 1) + LENS_FACE[i][1];
            double z = scene.channel(LENSES[i], time, 2) + LENS_FACE[i][2];
            pose.pushPose();
            pose.translate(x, y, z);
            LegacyMachineEffectPresenter.enqueueBlackHoleBeam(machine,
                    pose, buffer, 3.5 - x, 2.6875 - y, 3.5 - z,
                    LegacyBeamRenderer.WaveType.SPIRAL,
                    LegacyTileRenderPlans.ICF_LASER_OUTER_COLOR, LegacyTileRenderPlans.ICF_LASER_INNER_COLOR,
                    0, 1, 0.0F, LegacyTileRenderPlans.ICF_LASER_LAYERS,
                    LegacyTileRenderPlans.ICF_LASER_THICKNESS * .5F);
            pose.popPose();
        }
    }
}
