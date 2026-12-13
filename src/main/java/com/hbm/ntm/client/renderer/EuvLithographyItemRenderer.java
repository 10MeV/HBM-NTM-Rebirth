package com.hbm.ntm.client.renderer;

import com.hbm.ntm.client.obj.ObjAnimatedScenes;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public final class EuvLithographyItemRenderer extends BlockEntityWithoutLevelRenderer {
    public static final EuvLithographyItemRenderer INSTANCE = new EuvLithographyItemRenderer();
    private EuvLithographyItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }
    @Override public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose,
            MultiBufferSource buffer, int light, int overlay) {
        pose.pushPose();
        pose.translate(.5, .5, .5);
        if (context == ItemDisplayContext.GUI) {
            pose.mulPose(Axis.XP.rotationDegrees(20));
            // Authored machine fronts face north (-Z); turn them toward the GUI camera.
            pose.mulPose(Axis.YP.rotationDegrees(145));
        }
        pose.scale(.1F, .1F, .1F);
        pose.translate(-4, -1.5, -1.5);
        ObjAnimatedScenes.get(ObjAnimatedScenes.EUV).render(0, pose, buffer, light, overlay);
        pose.popPose();
    }
}
