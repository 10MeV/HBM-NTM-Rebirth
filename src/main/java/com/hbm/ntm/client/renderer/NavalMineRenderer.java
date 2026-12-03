package com.hbm.ntm.client.renderer;

import com.hbm.ntm.blockentity.NavalMineBlockEntity;
import com.hbm.ntm.client.obj.LegacyTexturedRenderMode;
import com.hbm.ntm.client.obj.ObjBombModels;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.Vec3;

/** Replays the mine_naval branch of the 1.7.10 RenderLandmine TESR. */
public final class NavalMineRenderer implements BlockEntityRenderer<NavalMineBlockEntity> {
    public NavalMineRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public int getViewDistance() {
        return LegacyBlockEntityRenderDistances.machine();
    }

    @Override
    public boolean shouldRender(NavalMineBlockEntity mine, Vec3 cameraPos) {
        return BlockEntityRenderer.super.shouldRender(mine, cameraPos)
                && LegacyBlockEntityRenderCulling.shouldRenderMachine(mine, getViewDistance());
    }

    @Override
    public void render(NavalMineBlockEntity mine, float partialTick, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (!LegacyBlockEntityRenderCulling.shouldRenderMachine(mine, getViewDistance())) {
            return;
        }

        int modelLight = LegacyRenderLighting.resolveBlockEntityLight(mine, packedLight);
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.0D, 0.5D);
        LegacyPoseRotations.rotateYDegrees(poseStack, 180.0F);
        poseStack.translate(0.0D, 0.5D, 0.0D);
        try (var cullingScope = LegacyBlockEntityRenderCulling.recordMachineSubmissionScope(mine)) {
            ObjBombModels.MINE_NAVAL.renderAll(ObjBombModels.rootTexture("nmine"), poseStack, buffer,
                    modelLight, packedOverlay, LegacyTexturedRenderMode.CUTOUT_NO_CULL);
        }
        poseStack.popPose();
    }
}
