package com.hbm.ntm.client.renderer;

import com.hbm.ntm.block.BalefireBombBlock;
import com.hbm.ntm.client.obj.ObjBombModels;
import com.mojang.blaze3d.vertex.PoseStack;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

public class BalefireBombItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static final float GUI_OCCUPANCY = 0.86F;
    private static final float LEGACY_INVENTORY_SCALE = 2.25F;
    private static int geometryGeneration = -1;
    private static AABB guiBounds;
    private static RenderSpec commonSpec;

    public static final BalefireBombItemRenderer INSTANCE = new BalefireBombItemRenderer(
            Minecraft.getInstance().getBlockEntityRenderDispatcher(),
            Minecraft.getInstance().getEntityModels());

    private BalefireBombItemRenderer(BlockEntityRenderDispatcher dispatcher, EntityModelSet modelSet) {
        super(dispatcher, modelSet);
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext displayContext, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (!(stack.getItem() instanceof BlockItem blockItem)
                || !(blockItem.getBlock() instanceof BalefireBombBlock)) {
            return;
        }

        refreshGeometryCaches();
        poseStack.pushPose();
        if (displayContext == ItemDisplayContext.GUI) {
            var center = guiBounds.getCenter();
            float fit = (float) (GUI_OCCUPANCY / Math.max(guiBounds.getXsize(), guiBounds.getYsize()));
            poseStack.translate(0.5D, 0.5D, 0.5D);
            poseStack.scale(fit, fit, fit);
            poseStack.translate(-center.x, -center.y, -center.z);
            applyGuiModelTransform(poseStack);
        } else {
            applyBaseDisplay(displayContext, poseStack, commonSpec);
            BalefireBombRenderer.applyLegacyItemCommon(poseStack);
        }
        BalefireBombRenderer.renderModel(poseStack, buffer, packedLight, packedOverlay);
        poseStack.popPose();
    }

    private static void applyGuiModelTransform(PoseStack poseStack) {
        LegacyPoseRotations.rotateXDegrees(poseStack, 30.0F);
        LegacyPoseRotations.rotateYDegrees(poseStack, 45.0F);
        poseStack.scale(LEGACY_INVENTORY_SCALE, LEGACY_INVENTORY_SCALE, LEGACY_INVENTORY_SCALE);
        BalefireBombRenderer.applyLegacyItemCommon(poseStack);
    }

    private static void refreshGeometryCaches() {
        int generation = ObjBombModels.FSTBMB.geometryGeneration();
        if (generation == geometryGeneration && guiBounds != null) {
            return;
        }
        PoseStack pose = new PoseStack();
        applyGuiModelTransform(pose);
        guiBounds = ObjBombModels.FSTBMB.boundsOnlyTransformed(pose.last().pose(), "Body", "Balefire");
        pose.setIdentity();
        BalefireBombRenderer.applyLegacyItemCommon(pose);
        commonSpec = renderSpec(ObjBombModels.FSTBMB.boundsOnlyTransformed(pose.last().pose(), "Body", "Balefire"));
        geometryGeneration = generation;
    }

    private static void applyBaseDisplay(ItemDisplayContext displayContext, PoseStack poseStack, RenderSpec spec) {
        poseStack.translate(0.5D, 0.5D, 0.5D);
        LegacyPoseRotations.rotateYDegrees(poseStack, 180.0F);
        float worldScale = spec.fitScale() * 0.82F;
        poseStack.scale(worldScale, worldScale, worldScale);
        poseStack.translate(-spec.centerX(), -spec.centerY(), -spec.centerZ());

        if (displayContext == ItemDisplayContext.GROUND) {
            poseStack.translate(0.0D, -0.25D, 0.0D);
            poseStack.scale(0.8F, 0.8F, 0.8F);
        } else if (displayContext.firstPerson()) {
            poseStack.translate(0.0D, 0.1D, 0.0D);
            poseStack.scale(0.85F, 0.85F, 0.85F);
        }
    }

    private static RenderSpec renderSpec(AABB bounds) {
        double maxSize = Math.max(bounds.getXsize(), Math.max(bounds.getYsize(), bounds.getZsize()));
        return new RenderSpec(
                (bounds.minX + bounds.maxX) * 0.5D,
                (bounds.minY + bounds.maxY) * 0.5D,
                (bounds.minZ + bounds.maxZ) * 0.5D,
                (float) Math.max(0.035D, Math.min(0.32D, GUI_OCCUPANCY / Math.max(1.0D, maxSize))));
    }

    private record RenderSpec(double centerX, double centerY, double centerZ, float fitScale) {
    }
}
