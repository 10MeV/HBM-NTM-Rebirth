package com.hbm.ntm.client.renderer;

import com.hbm.ntm.client.obj.ObjWeaponModels;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.hbm.ntm.item.DiamondGavelItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Diamond branch of ItemRenderGavel through the existing shared OBJ backend. */
public final class DiamondGavelItemRenderer extends BlockEntityWithoutLevelRenderer {
    public static final DiamondGavelItemRenderer INSTANCE = new DiamondGavelItemRenderer();

    private DiamondGavelItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack poses,
            MultiBufferSource buffer, int light, int overlay) {
        if (!(stack.getItem() instanceof DiamondGavelItem)) {
            return;
        }
        poses.pushPose();
        LegacyWeaponItemTransforms.applyDisplayOrigin(poses, context, false);
        if (context.firstPerson()) {
            poses.translate(1.0D, 0.5D, 0.0D);
            if (Minecraft.getInstance().player != null && Minecraft.getInstance().player.isBlocking()) {
                poses.translate(-0.5D, 0.0D, 0.0D);
            }
            LegacyPoseRotations.rotateZDegrees(poses, 45.0F);
            LegacyPoseRotations.rotateYDegrees(poses, 90.0F);
        } else {
            if (context == ItemDisplayContext.GROUND || context == ItemDisplayContext.FIXED) {
                poses.translate(-0.5D, 0.0D, 0.0D);
            }
            poses.scale(0.5F, 0.5F, 0.5F);
            LegacyPoseRotations.rotateZDegrees(poses, 45.0F);
            poses.translate(1.375D, 0.0D, 0.0D);
            LegacyPoseRotations.rotateYDegrees(poses, 90.0F);
        }
        ObjWeaponModels.GAVEL.renderAll(ObjWeaponModels.GAVEL_DIAMOND_TEXTURE, poses, buffer, light, overlay);
        poses.popPose();
    }
}
