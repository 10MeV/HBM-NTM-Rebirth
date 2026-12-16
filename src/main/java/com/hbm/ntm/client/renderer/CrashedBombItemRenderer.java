package com.hbm.ntm.client.renderer;

import com.hbm.ntm.block.CrashedBombBlock;
import com.hbm.ntm.block.CrashedBombType;
import com.hbm.ntm.client.obj.LegacyWavefrontModel;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.hbm.ntm.item.CrashedBombBlockItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import java.util.EnumMap;
import java.util.Map;

/** Item bridge for the old metadata-selected dud models. */
public final class CrashedBombItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static final float GUI_OCCUPANCY = 0.86F;
    private static final Map<CrashedBombType, GuiLayout> GUI_LAYOUTS = new EnumMap<>(CrashedBombType.class);
    public static final CrashedBombItemRenderer INSTANCE = new CrashedBombItemRenderer(
            Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());

    private CrashedBombItemRenderer(BlockEntityRenderDispatcher dispatcher, EntityModelSet modelSet) {
        super(dispatcher, modelSet);
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext displayContext, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (!(stack.getItem() instanceof BlockItem blockItem)
                || !(blockItem.getBlock() instanceof CrashedBombBlock)) {
            return;
        }
        CrashedBombType type = CrashedBombBlockItem.getType(stack);
        LegacyWavefrontModel model = CrashedBombRenderer.model(type);
        if (displayContext == ItemDisplayContext.GUI) {
            poseStack.pushPose();
            applyGuiLayout(type, model, poseStack);
            CrashedBombRenderer.renderModel(type, poseStack, buffer, packedLight, packedOverlay);
            poseStack.popPose();
            return;
        }
        AABB bounds = model.boundsAll();
        double size = Math.max(bounds.getXsize(), Math.max(bounds.getYsize(), bounds.getZsize()));
        float scale = (float) Math.max(0.02D, Math.min(0.32D, GUI_OCCUPANCY / Math.max(1.0D, size)));

        poseStack.pushPose();
        poseStack.translate(0.5D, 0.5D, 0.5D);
        LegacyPoseRotations.rotateYDegrees(poseStack, 180.0F);
        if (displayContext.firstPerson()) {
            poseStack.scale(0.85F, 0.85F, 0.85F);
        } else if (displayContext == ItemDisplayContext.GROUND) {
            poseStack.translate(0.0D, -0.25D, 0.0D);
            poseStack.scale(0.8F, 0.8F, 0.8F);
        }
        poseStack.scale(scale, scale, scale);
        poseStack.translate(-(bounds.minX + bounds.maxX) * 0.5D, -(bounds.minY + bounds.maxY) * 0.5D,
                -(bounds.minZ + bounds.maxZ) * 0.5D);
        // RenderCrashedBomb ItemRenderBase: renderCommonWithStack rotates all variants around Y by 90 degrees.
        LegacyPoseRotations.rotateYDegrees(poseStack, 90.0F);
        if (type == CrashedBombType.CONVENTIONAL) {
            poseStack.translate(0.0D, 0.0D, -0.5D);
        }
        CrashedBombRenderer.renderModel(type, poseStack, buffer, packedLight, packedOverlay);
        poseStack.popPose();
    }

    private static void applyGuiLayout(CrashedBombType type, LegacyWavefrontModel model, PoseStack poses) {
        int generation = model.geometryGeneration();
        GuiLayout layout = GUI_LAYOUTS.get(type);
        if (layout == null || layout.generation() != generation) {
            PoseStack projection = new PoseStack();
            applyLegacyGuiPose(projection);
            applyVariantOffset(type, projection);
            AABB projected = model.boundsOnlyTransformed(projection.last().pose());
            layout = new GuiLayout(generation, projected);
            GUI_LAYOUTS.put(type, layout);
        }
        AABB bounds = layout.bounds();
        float fit = (float) Math.min(1.0D, GUI_OCCUPANCY / Math.max(0.001D,
                Math.max(bounds.getXsize(), bounds.getYsize())));
        poses.translate(0.5D, 0.5D, 0.5D);
        poses.scale(fit, fit, fit);
        var center = bounds.getCenter();
        poses.translate(-center.x, -center.y, -center.z);
        applyLegacyGuiPose(poses);
        // NUKE/SALTED offsets are applied by renderModel, as in the measured pose.
        if (type == CrashedBombType.CONVENTIONAL) {
            poses.translate(0.0D, 0.0D, -0.5D);
        }
    }

    private static void applyLegacyGuiPose(PoseStack poses) {
        // ItemRenderBase GUI mirror converted to the modern GuiGraphics frame.
        LegacyPoseRotations.rotateXDegrees(poses, 30.0F);
        LegacyPoseRotations.rotateYDegrees(poses, 225.0F);
        poses.scale(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);
        poses.translate(0.0D, 3.0D, 0.0D);
        poses.scale(2.125F, 2.125F, 2.125F);
        LegacyPoseRotations.rotateZDegrees(poses, 90.0F);
        LegacyPoseRotations.rotateYDegrees(poses, 90.0F);
    }

    private static void applyVariantOffset(CrashedBombType type, PoseStack poses) {
        poses.translate(0.0D, 0.0D, switch (type) {
            case CONVENTIONAL -> -0.5D;
            case NUKE -> 1.25D;
            case SALTED -> 0.5D;
            default -> 0.0D;
        });
    }

    private record GuiLayout(int generation, AABB bounds) { }
}
