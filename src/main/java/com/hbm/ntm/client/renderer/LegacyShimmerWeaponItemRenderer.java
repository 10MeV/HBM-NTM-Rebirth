package com.hbm.ntm.client.renderer;

import com.hbm.ntm.client.obj.LegacyWavefrontModel;
import com.hbm.ntm.client.obj.ObjWeaponModels;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.hbm.ntm.item.LegacyShimmerWeaponItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public class LegacyShimmerWeaponItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static final LegacyWeaponGuiLayout SLEDGE_GUI = new LegacyWeaponGuiLayout(
            ObjWeaponModels.SHIMMER_SLEDGE, LegacyShimmerWeaponItemRenderer::applyLegacyTransform);
    private static final LegacyWeaponGuiLayout AXE_GUI = new LegacyWeaponGuiLayout(
            ObjWeaponModels.SHIMMER_AXE, LegacyShimmerWeaponItemRenderer::applyLegacyTransform);

    public static final LegacyShimmerWeaponItemRenderer INSTANCE = new LegacyShimmerWeaponItemRenderer(
            Minecraft.getInstance().getBlockEntityRenderDispatcher(),
            Minecraft.getInstance().getEntityModels());

    private LegacyShimmerWeaponItemRenderer(BlockEntityRenderDispatcher dispatcher, EntityModelSet modelSet) {
        super(dispatcher, modelSet);
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext displayContext, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (!(stack.getItem() instanceof LegacyShimmerWeaponItem item)) {
            return;
        }

        LegacyWavefrontModel model = model(item.kind());
        ResourceLocation texture = texture(item.kind());
        poseStack.pushPose();
        if (displayContext == ItemDisplayContext.GUI) {
            (item.kind() == LegacyShimmerWeaponItem.Kind.SLEDGE ? SLEDGE_GUI : AXE_GUI).apply(poseStack);
        } else {
            LegacyWeaponItemTransforms.applyDisplayOrigin(poseStack, displayContext, true);
            applyLegacyTransform(poseStack);
        }
        model.renderAll(texture, poseStack, buffer, packedLight, packedOverlay);
        poseStack.popPose();
    }

    private static void applyLegacyTransform(PoseStack poseStack) {
        LegacyPoseRotations.rotateZDegrees(poseStack, -135.0F);
        LegacyPoseRotations.rotateZDegrees(poseStack, 180.0F);
        poseStack.scale(1.5F, 1.5F, 1.5F);
        poseStack.translate(0.45D, -0.3D, 0.0D);
    }

    private static LegacyWavefrontModel model(LegacyShimmerWeaponItem.Kind kind) {
        return kind == LegacyShimmerWeaponItem.Kind.SLEDGE
                ? ObjWeaponModels.SHIMMER_SLEDGE
                : ObjWeaponModels.SHIMMER_AXE;
    }

    private static ResourceLocation texture(LegacyShimmerWeaponItem.Kind kind) {
        return kind == LegacyShimmerWeaponItem.Kind.SLEDGE
                ? ObjWeaponModels.SHIMMER_SLEDGE_TEXTURE
                : ObjWeaponModels.SHIMMER_AXE_TEXTURE;
    }

}
