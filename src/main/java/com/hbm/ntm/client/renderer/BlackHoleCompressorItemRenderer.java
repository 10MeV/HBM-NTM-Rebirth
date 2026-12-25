package com.hbm.ntm.client.renderer;

import com.hbm.ntm.client.obj.ObjAnimatedScenes;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Static authored pose in every item context; no world postprocess or beams are submitted. */
public final class BlackHoleCompressorItemRenderer extends BlockEntityWithoutLevelRenderer {
    public static final BlackHoleCompressorItemRenderer INSTANCE = new BlackHoleCompressorItemRenderer();
    private BlackHoleCompressorItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }
    @Override public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose,
            MultiBufferSource buffer, int light, int overlay) {
        pose.pushPose();
        pose.translate(.5, .5, .5);
        if (context == ItemDisplayContext.GUI) {
            pose.mulPose(Axis.XP.rotationDegrees(20));
            pose.mulPose(Axis.YP.rotationDegrees(145));
        }
        float scale = .8F / 7;
        pose.scale(scale, scale, scale);
        pose.translate(-3.5, -2.5, -3.5);
        ObjAnimatedScenes.get(ObjAnimatedScenes.BLACK_HOLE_COMPRESSOR_STATIC).render(0, pose, buffer, light, overlay);
        pose.popPose();
    }
}
