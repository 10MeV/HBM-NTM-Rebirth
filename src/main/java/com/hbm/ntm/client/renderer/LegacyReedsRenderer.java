package com.hbm.ntm.client.renderer;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.blockentity.LegacyReedsBlockEntity;
import com.hbm.ntm.client.obj.LegacyIsbrhBlockPlans;
import com.hbm.ntm.client.obj.LegacyTexturedQuadRenderer;
import com.hbm.ntm.client.render.culling.HbmRenderFrameCulling;
import com.hbm.ntm.config.HbmClientConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Exact modern renderer for 1.7.10 {@code RenderReeds}, including the optional water-depth stack. */
public final class LegacyReedsRenderer implements BlockEntityRenderer<LegacyReedsBlockEntity> {
    private static final ResourceLocation TOP = texture("reeds_top");
    private static final ResourceLocation MIDDLE = texture("reeds_mid");
    private static final ResourceLocation BOTTOM = texture("reeds_bottom");

    private static final int COLOR = LegacyTexturedQuadRenderer.rgb(0.75F, 0.75F, 0.75F);

    public LegacyReedsRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public int getViewDistance() {
        return LegacyBlockEntityRenderDistances.machine();
    }

    @Override
    public boolean shouldRenderOffScreen(LegacyReedsBlockEntity reeds) {
        return HbmClientConfig.renderReeds() && reeds.crossesSection();
    }

    @Override
    public boolean shouldRender(LegacyReedsBlockEntity reeds, Vec3 cameraPos) {
        return BlockEntityRenderer.super.shouldRender(reeds, cameraPos)
                && LegacyBlockEntityRenderCulling.shouldRenderMachine(reeds, getViewDistance());
    }

    @Override
    public void render(LegacyReedsBlockEntity reeds, float partialTick, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay) {
        Level level = reeds.getLevel();
        if (level == null || !LegacyBlockEntityRenderCulling.shouldRenderMachine(reeds, getViewDistance())) {
            return;
        }

        BlockPos top = reeds.getBlockPos();
        int layers = top.getY() - (int) reeds.getRenderBoundingBox().minY + 1;
        var visible = HbmRenderFrameCulling.visibleLayers(top, layers);
        if (visible.last() < visible.first()) {
            return;
        }
        BlockPos.MutableBlockPos lightPos = top.mutable();
        TextureAtlasSprite middle = null;
        try (var scope = LegacyBlockEntityRenderCulling.recordMachineSubmissionScope(reeds)) {
            var consumer = LegacyTexturedQuadRenderer.crossedSquareConsumer(buffer, true);
            for (int i = visible.first(); i <= visible.last(); i++) {
                lightPos.setY(top.getY() - i);
                if (!visible.includes(lightPos)) {
                    continue;
                }
                int light = i == 0 ? packedLight
                        : LevelRenderer.getLightColor(level, reeds.waterStateForLight(lightPos), lightPos);
                TextureAtlasSprite sprite = switch (LegacyIsbrhBlockPlans.reedIconRole(i, layers)) {
                    case "top" -> LegacyTexturedQuadRenderer.blockSprite(TOP);
                    case "middle" -> {
                        if (middle == null) {
                            middle = LegacyTexturedQuadRenderer.blockSprite(MIDDLE);
                        }
                        yield middle;
                    }
                    case "bottom" -> LegacyTexturedQuadRenderer.blockSprite(BOTTOM);
                    default -> throw new IllegalStateException("Unexpected legacy reeds texture role");
                };
                LegacyTexturedQuadRenderer.crossedSquares(sprite, consumer, poseStack.last(), -i, light, packedOverlay, COLOR);
            }
        }
    }

    private static ResourceLocation texture(String name) {
        return new ResourceLocation(HbmNtm.MOD_ID, "block/" + name);
    }
}
