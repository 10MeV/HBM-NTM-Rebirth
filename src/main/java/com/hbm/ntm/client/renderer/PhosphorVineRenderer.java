package com.hbm.ntm.client.renderer;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.blockentity.PhosphorVineBlockEntity;
import com.hbm.ntm.client.obj.LegacyTexturedQuadRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Exact two-pass modern carrier for 1.7.10 {@code RenderHangingVine}. */
public final class PhosphorVineRenderer implements BlockEntityRenderer<PhosphorVineBlockEntity> {
    private static final ResourceLocation BASE = texture("vine_phosphor");
    private static final ResourceLocation GROUND = texture("vine_phosphor_ground");
    private static final ResourceLocation HANG = texture("vine_phosphor_hang");
    private static final ResourceLocation SPOTS = texture("vine_phosphor_spots");
    private static final ResourceLocation HANG_SPOTS = texture("vine_phosphor_spots_hang");

    public PhosphorVineRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public int getViewDistance() {
        return LegacyBlockEntityRenderDistances.machine();
    }

    @Override
    public boolean shouldRender(PhosphorVineBlockEntity vine, Vec3 cameraPos) {
        return BlockEntityRenderer.super.shouldRender(vine, cameraPos)
                && LegacyBlockEntityRenderCulling.shouldRenderMachine(vine, getViewDistance());
    }

    @Override
    public void render(PhosphorVineBlockEntity vine, float partialTick, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay) {
        if (!LegacyBlockEntityRenderCulling.shouldRenderMachine(vine, getViewDistance()) || vine.getLevel() == null) {
            return;
        }
        try (var scope = LegacyBlockEntityRenderCulling.recordMachineSubmissionScope(vine)) {
            Level level = vine.getLevel();
            var belowPos = vine.getBlockPos().below();
            BlockState below = level.getBlockState(belowPos);
            ResourceLocation base = below.isFaceSturdy(level, belowPos, net.minecraft.core.Direction.UP)
                    ? GROUND : below.is(vine.getBlockState().getBlock()) ? BASE : HANG;
            ResourceLocation spots = below.isAir() ? HANG_SPOTS : SPOTS;
            int biomeColor = BiomeColors.getAverageFoliageColor(level, vine.getBlockPos());
            var consumer = LegacyTexturedQuadRenderer.crossedSquareConsumer(buffer, false);
            LegacyTexturedQuadRenderer.crossedSquares(LegacyTexturedQuadRenderer.blockSprite(base), consumer,
                    poseStack.last(), 0, packedLight, packedOverlay, biomeColor);
            LegacyTexturedQuadRenderer.crossedSquares(LegacyTexturedQuadRenderer.blockSprite(spots), consumer,
                    poseStack.last(), 0, LightTexture.FULL_BRIGHT, packedOverlay, 0xFFFFFF);
        }
    }

    private static ResourceLocation texture(String name) {
        return new ResourceLocation(HbmNtm.MOD_ID, "block/" + name);
    }
}
