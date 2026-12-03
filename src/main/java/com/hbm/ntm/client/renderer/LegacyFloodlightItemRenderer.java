package com.hbm.ntm.client.renderer;

import com.hbm.ntm.block.LegacyDirectionalShapeBlock;
import com.hbm.ntm.client.obj.LegacyWavefrontModel;
import com.hbm.ntm.client.obj.ObjLightModels;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public class LegacyFloodlightItemRenderer extends BlockEntityWithoutLevelRenderer {
    public static final LegacyFloodlightItemRenderer INSTANCE = new LegacyFloodlightItemRenderer(
            Minecraft.getInstance().getBlockEntityRenderDispatcher(),
            Minecraft.getInstance().getEntityModels());
    private static final LegacyWavefrontModel.SelectionHandle BASE =
            ObjLightModels.FLOODLIGHT_LEGACY.prepareRenderOnlyInCallOrder("Base");
    private static final LegacyWavefrontModel.SelectionHandle LIGHTS =
            ObjLightModels.FLOODLIGHT_LEGACY.prepareRenderOnlyInCallOrder("Lights");
    private static final LegacyWavefrontModel.SelectionHandle LAMPS =
            ObjLightModels.FLOODLIGHT_LEGACY.prepareRenderOnlyInCallOrder("Lamps");

    private LegacyFloodlightItemRenderer(BlockEntityRenderDispatcher dispatcher, EntityModelSet modelSet) {
        super(dispatcher, modelSet);
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext displayContext, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (!(stack.getItem() instanceof BlockItem blockItem)
                || !(blockItem.getBlock() instanceof LegacyDirectionalShapeBlock block)
                || block.kind() != LegacyDirectionalShapeBlock.Kind.FLOODLIGHT) {
            return;
        }

        poseStack.pushPose();
        applyDisplay(displayContext, poseStack);
        renderPart(BASE, poseStack, buffer, packedLight, packedOverlay);

        poseStack.pushPose();
        poseStack.translate(0.0D, 0.5D, 0.0D);
        LegacyPoseRotations.rotateZDegrees(poseStack, -30.0F);
        poseStack.translate(0.0D, -0.5D, 0.0D);
        renderPart(LIGHTS, poseStack, buffer, packedLight, packedOverlay);
        renderPart(LAMPS, poseStack, buffer, packedLight, packedOverlay);
        poseStack.popPose();

        poseStack.popPose();
    }

    private static void renderPart(LegacyWavefrontModel.SelectionHandle handle, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay) {
        ObjLightModels.FLOODLIGHT_LEGACY.renderOnlyInCallOrder(poseStack, buffer, packedLight, packedOverlay, handle);
    }

    private static void applyDisplay(ItemDisplayContext displayContext, PoseStack poseStack) {
        if (displayContext == ItemDisplayContext.GUI) {
            poseStack.translate(0.5D, 0.625D, 0.0D);
            LegacyPoseRotations.rotateXDegrees(poseStack, 30.0F);
            LegacyPoseRotations.rotateYDegrees(poseStack, 225.0F);
            poseStack.scale(0.0625F, 0.0625F, 0.0625F);
            poseStack.translate(0.0D, -1.5D, 0.0D);
            poseStack.scale(6.5F, 6.5F, 6.5F);
            return;
        }

        if (displayContext.firstPerson()) {
            // Vanilla's hand translation otherwise puts the compact mesh below the viewport.
            double handX = displayContext == ItemDisplayContext.FIRST_PERSON_LEFT_HAND ? 0.8D : 0.2D;
            poseStack.translate(handX, 0.65D, 0.5D);
        } else {
            poseStack.translate(0.5D, 0.25D, 0.5D);
        }
        if (displayContext != ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                && displayContext != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) {
            LegacyPoseRotations.rotateYDegrees(poseStack, 270.0F);
        }
        float scale = displayContext == ItemDisplayContext.GROUND ? 0.375F : 0.25F;
        if (displayContext.firstPerson()) {
            scale = 0.22F;
        }
        poseStack.scale(scale, scale, scale);
    }
}
