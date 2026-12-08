package com.hbm.ntm.client.renderer;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.NTMAnvilBlock;
import com.hbm.ntm.client.obj.ObjBlockModels;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.hbm.ntm.item.NTMAnvilBlockItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Replays RenderAnvil#renderInventoryBlock with the projected GUI silhouette centered in its slot.
 */
public final class NTMAnvilItemRenderer extends BlockEntityWithoutLevelRenderer {
    // The source OBJ is already in block units. The requested inventory presentation is 80% larger.
    private static final float GUI_FIT_SCALE = 0.576F;
    private static Vec3 guiCenter;
    private static int guiGeometryGeneration = -1;

    public static final NTMAnvilItemRenderer INSTANCE = new NTMAnvilItemRenderer(
            Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());

    private NTMAnvilItemRenderer(BlockEntityRenderDispatcher dispatcher, EntityModelSet modelSet) {
        super(dispatcher, modelSet);
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (!(stack.getItem() instanceof NTMAnvilBlockItem item)
                || !(item.getBlock() instanceof NTMAnvilBlock anvil)) {
            return;
        }

        poseStack.pushPose();
        applyDisplayTransform(context, poseStack);
        applyLegacyInventoryTransform(poseStack);
        ObjBlockModels.ANVIL.renderAll(textureFor(anvil), poseStack, buffer, packedLight, packedOverlay);
        poseStack.popPose();
    }

    private static void applyDisplayTransform(ItemDisplayContext context, PoseStack poseStack) {
        if (context == ItemDisplayContext.GUI) {
            Vec3 center = guiCenter();
            poseStack.translate(0.5D, 0.5D, 0.0D);
            poseStack.scale(GUI_FIT_SCALE, GUI_FIT_SCALE, GUI_FIT_SCALE);
            poseStack.translate(-center.x, -center.y, -center.z);
            applyGuiRotations(poseStack);
            return;
        }

        Vec3 center = legacyInventoryBounds(ObjBlockModels.ANVIL.boundsAll()).getCenter();
        poseStack.translate(0.5D, 0.5D, 0.5D);
        LegacyPoseRotations.rotateYDegrees(poseStack, 180.0F);
        poseStack.scale(GUI_FIT_SCALE * 0.82F, GUI_FIT_SCALE * 0.82F, GUI_FIT_SCALE * 0.82F);
        poseStack.translate(-center.x, -center.y, -center.z);
        if (context == ItemDisplayContext.GROUND) {
            poseStack.translate(0.0D, -0.25D, 0.0D);
            poseStack.scale(0.8F, 0.8F, 0.8F);
        } else if (context.firstPerson()) {
            poseStack.translate(0.0D, 0.1D, 0.0D);
            poseStack.scale(0.85F, 0.85F, 0.85F);
        }
    }

    private static Vec3 guiCenter() {
        int generation = ObjBlockModels.ANVIL.geometryGeneration();
        if (guiCenter == null || guiGeometryGeneration != generation) {
            PoseStack projection = new PoseStack();
            applyGuiRotations(projection);
            applyLegacyInventoryTransform(projection);
            // Use actual face vertices: rotating a 3D AABB would include empty corners.
            guiCenter = ObjBlockModels.ANVIL.boundsOnlyTransformed(projection.last().pose()).getCenter();
            guiGeometryGeneration = generation;
        }
        return guiCenter;
    }

    private static void applyGuiRotations(PoseStack poseStack) {
        LegacyPoseRotations.rotateXDegrees(poseStack, 30.0F);
        LegacyPoseRotations.rotateYDegrees(poseStack, 45.0F);
    }

    private static void applyLegacyInventoryTransform(PoseStack poseStack) {
        // Exact local matrix from 1.7.10 RenderAnvil#renderInventoryBlock.
        poseStack.translate(0.0D, -0.5D, 0.0D);
        LegacyPoseRotations.rotateYDegrees(poseStack, 180.0F);
    }

    private static AABB legacyInventoryBounds(AABB raw) {
        // rotateY(180°), then translate(0, -0.5, 0), matching the old renderer order.
        return new AABB(-raw.maxX, raw.minY - 0.5D, -raw.maxZ,
                -raw.minX, raw.maxY - 0.5D, -raw.minZ);
    }

    private static ResourceLocation textureFor(NTMAnvilBlock anvil) {
        ResourceLocation key = BuiltInRegistries.BLOCK.getKey(anvil);
        return new ResourceLocation(HbmNtm.MOD_ID, "textures/block/legacy_blocks/" + key.getPath() + ".png");
    }
}
