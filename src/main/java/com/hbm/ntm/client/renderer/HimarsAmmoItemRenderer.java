package com.hbm.ntm.client.renderer;

import com.hbm.ntm.artillery.LegacyArtilleryAmmoCatalog;
import com.hbm.ntm.client.obj.ObjProjectileModels;
import com.hbm.ntm.client.obj.ObjTurretModels;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** The ammo_himars ItemRenderLibrary entry, sharing the turret's prepared OBJ parts. */
public final class HimarsAmmoItemRenderer extends BlockEntityWithoutLevelRenderer {
    public static final HimarsAmmoItemRenderer INSTANCE = new HimarsAmmoItemRenderer(
            Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());

    private HimarsAmmoItemRenderer(BlockEntityRenderDispatcher dispatcher, EntityModelSet modelSet) {
        super(dispatcher, modelSet);
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay) {
        LegacyArtilleryAmmoCatalog.HimarsRocket rocket = LegacyArtilleryAmmoCatalog.findHimarsRocket(stack);
        if (rocket == null) {
            return;
        }
        ResourceLocation texture = ObjProjectileModels.directProjectileTexture(rocket.projectileTexture());
        poseStack.pushPose();
        try {
            applyDisplayTransform(context, poseStack);
            poseStack.translate(0.0D, 1.5D, 0.0D);
            LegacyPoseRotations.rotateYDegrees(poseStack, -45.0F);
            LegacyPoseRotations.rotateXDegrees(poseStack, 90.0F);
            poseStack.translate(0.75D, 0.0D, 0.0D);
            ObjTurretModels.renderHimarsRocket(rocket.modelType(), texture, poseStack, buffer,
                    packedLight, packedOverlay);
            poseStack.translate(-1.5D, -3.375D, 0.0D);
            if (rocket.modelType() == 0) {
                ObjTurretModels.renderHimarsTubeStandard(texture, poseStack, buffer, packedLight, packedOverlay);
            } else {
                ObjTurretModels.renderHimarsTubeSingle(texture, poseStack, buffer, packedLight, packedOverlay);
            }
        } finally {
            poseStack.popPose();
        }
    }

    private static void applyDisplayTransform(ItemDisplayContext context, PoseStack poseStack) {
        if (context == ItemDisplayContext.GUI) {
            // Old (8,10) pixel origin, with GUI Y down converted to modern model Y up.
            poseStack.translate(0.5D, 0.375D, 0.5D);
            LegacyPoseRotations.rotateXDegrees(poseStack, 30.0F);
            LegacyPoseRotations.rotateYDegrees(poseStack, 45.0F);
            poseStack.scale(-0.0625F, 0.0625F, -0.0625F);
            poseStack.translate(0.0D, -2.0D, 0.0D);
            poseStack.scale(2.75F, 2.75F, 2.75F);
            LegacyPoseRotations.rotateYDegrees(poseStack, (float) (System.currentTimeMillis() % 3600L / 10.0D));
            return;
        }

        // Restore the origin subtracted by modern ItemRenderer for builtin/entity models.
        poseStack.translate(0.5D, 0.5D, 0.5D);
        if (context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND) {
            poseStack.scale(-1.0F, 1.0F, 1.0F);
        }
        boolean equipped = context.firstPerson() || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        if (equipped) {
            poseStack.translate(0.5D, 0.25D, 0.0D);
        }
        float scale = equipped ? 0.25F : 0.375F;
        poseStack.scale(scale, scale, scale);
        if (context != ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                && context != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) {
            LegacyPoseRotations.rotateYDegrees(poseStack, 90.0F);
        }
    }
}
