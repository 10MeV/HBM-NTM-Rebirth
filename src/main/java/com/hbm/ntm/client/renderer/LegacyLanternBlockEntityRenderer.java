package com.hbm.ntm.client.renderer;

import com.hbm.ntm.blockentity.LegacyLanternBlockEntity;
import com.hbm.ntm.client.obj.LegacyTexturedRenderMode;
import com.hbm.ntm.client.obj.LegacyUntexturedQuadRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.Vec3;

public class LegacyLanternBlockEntityRenderer<T extends LegacyLanternBlockEntity> implements BlockEntityRenderer<T> {
    private static final float[][] LIGHT_VERTICES = {
            {0.6875F, 4.0625F, 0.6875F},
            {0.8125F, 4.8125F, 0.8125F},
            {0.6875F, 4.0625F, 0.3125F},
            {0.8125F, 4.8125F, 0.1875F},
            {0.3183F, 4.0625F, 0.6875F},
            {0.1933F, 4.8125F, 0.8125F},
            {0.3183F, 4.0625F, 0.3125F},
            {0.1933F, 4.8125F, 0.1875F}
    };
    // Follow each perimeter so the 0-2 diagonal reproduces the two Light triangles
    // from models/trinkets/lantern.obj. Crossing the diagonal twice leaves a bow tie.
    private static final int[][] LIGHT_FACES = {
            {2, 6, 5, 1},
            {7, 5, 6, 8},
            {3, 7, 8, 4},
            {1, 3, 4, 2}
    };

    public LegacyLanternBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public boolean shouldRenderOffScreen(T blockEntity) {
        // The entire animated Light part is in the fifth cell of the column (Y 4.0625..4.8125).
        return (blockEntity.getBlockPos().getY() & 15) + 4 >= 16;
    }

    @Override
    public int getViewDistance() {
        return LegacyBlockEntityRenderDistances.machine();
    }

    @Override
    public boolean shouldRender(T blockEntity, Vec3 cameraPos) {
        return BlockEntityRenderer.super.shouldRender(blockEntity, cameraPos)
                && LegacyBlockEntityRenderCulling.shouldRenderMachine(blockEntity, getViewDistance());
    }

    @Override
    public void render(T blockEntity, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (!LegacyBlockEntityRenderCulling.shouldRenderMachine(blockEntity, getViewDistance())) {
            return;
        }
        try (var cullingScope = LegacyBlockEntityRenderCulling.recordMachineSubmissionScope(blockEntity)) {
            float multiplier = ((float) (Math.sin(System.currentTimeMillis()
                    / LegacyTileRenderPlans.LANTERN_LIGHT_PERIOD_DIVISOR) / 2.0D + 0.5D))
                    * LegacyTileRenderPlans.LANTERN_LIGHT_RANGE + LegacyTileRenderPlans.LANTERN_LIGHT_BASE;
            int red = Math.round(LegacyTileRenderPlans.LANTERN_LIGHT_RED * multiplier);
            int green = Math.round(LegacyTileRenderPlans.LANTERN_LIGHT_GREEN * multiplier);
            int blue = Math.round(LegacyTileRenderPlans.LANTERN_LIGHT_BLUE * multiplier);
            int color = red << 16 | green << 8 | blue;
            // The untextured Light part uses the same color on both sides. Draw it once with culling off.
            LegacyUntexturedQuadRenderer.DirectQuadBatch batch =
                    LegacyUntexturedQuadRenderer.directQuadBatch(poseStack, buffer,
                            LegacyTexturedRenderMode.CUTOUT_NO_CULL);

            for (int[] face : LIGHT_FACES) {
                renderFace(batch, face[0], face[1], face[2], face[3], color, 255);
            }
        }
    }

    private static void renderFace(LegacyUntexturedQuadRenderer.DirectQuadBatch batch,
            int i0, int i1, int i2, int i3, int color, int alpha) {
        float[] v0 = LIGHT_VERTICES[i0 - 1];
        float[] v1 = LIGHT_VERTICES[i1 - 1];
        float[] v2 = LIGHT_VERTICES[i2 - 1];
        float[] v3 = LIGHT_VERTICES[i3 - 1];
        LegacyUntexturedQuadRenderer.quadDirect(batch,
                v0[0], v0[1], v0[2],
                v1[0], v1[1], v1[2],
                v2[0], v2[1], v2[2],
                v3[0], v3[1], v3[2],
                color, alpha, alpha, alpha, alpha);
    }
}
