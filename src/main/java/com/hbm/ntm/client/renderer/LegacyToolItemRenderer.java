package com.hbm.ntm.client.renderer;

import com.hbm.ntm.client.anim.LegacyHbmAnimations;
import com.hbm.ntm.client.LegacyEquippedItemState;
import com.hbm.ntm.client.obj.LegacyWavefrontModel;
import com.hbm.ntm.client.obj.ObjWeaponModels;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.hbm.ntm.item.CrucibleWeaponItem;
import com.hbm.ntm.item.HbmFueledAbilityToolItem;
import com.hbm.ntm.item.LegacyBoltgunItem;
import com.hbm.ntm.item.LegacyChainsawItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.AABB;

/** Modern OBJ backend for ItemRenderBoltgun and ItemRenderChainsaw. */
public final class LegacyToolItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static final LegacyWeaponGuiLayout BOLTGUN_GUI = new LegacyWeaponGuiLayout(
            ObjWeaponModels.BOLTGUN, LegacyToolItemRenderer::applyBoltgunGuiPose);
    private static final LegacyWeaponGuiLayout CHAINSAW_GUI = new LegacyWeaponGuiLayout(
            ObjWeaponModels.CHAINSAW, LegacyToolItemRenderer::applyChainsawGuiPose,
            LegacyToolItemRenderer::chainsawGuiBounds);
    private static final LegacyWeaponGuiLayout CRUCIBLE_ON_GUI = new LegacyWeaponGuiLayout(
            ObjWeaponModels.CRUCIBLE, LegacyToolItemRenderer::applyCrucibleGuiPose,
            poses -> crucibleGuiBounds(poses, true));
    private static final LegacyWeaponGuiLayout CRUCIBLE_OFF_GUI = new LegacyWeaponGuiLayout(
            ObjWeaponModels.CRUCIBLE, LegacyToolItemRenderer::applyCrucibleGuiPose,
            poses -> crucibleGuiBounds(poses, false));
    public static final LegacyToolItemRenderer INSTANCE = new LegacyToolItemRenderer(
            Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());

    private LegacyToolItemRenderer(BlockEntityRenderDispatcher dispatcher, EntityModelSet modelSet) {
        super(dispatcher, modelSet);
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext displayContext, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (stack.getItem() instanceof LegacyBoltgunItem) {
            renderBoltgun(stack, displayContext, poseStack, buffer, packedLight, packedOverlay);
        } else if (stack.getItem() instanceof LegacyChainsawItem saw) {
            renderChainsaw(stack, saw, displayContext, poseStack, buffer, packedLight, packedOverlay);
        } else if (stack.getItem() instanceof CrucibleWeaponItem crucible) {
            renderCrucible(stack, crucible, displayContext, poseStack, buffer, packedLight, packedOverlay);
        }
    }

    private static void renderBoltgun(ItemStack stack, ItemDisplayContext context, PoseStack poseStack,
            MultiBufferSource buffer, int light, int overlay) {
        poseStack.pushPose();
        if (context != ItemDisplayContext.GUI) LegacyWeaponItemTransforms.applyDisplayOrigin(poseStack, context, false);
        switch (context) {
            case FIRST_PERSON_LEFT_HAND, FIRST_PERSON_RIGHT_HAND -> {
                poseStack.translate(0.5D, 0.35D, -0.25D);
                LegacyPoseRotations.rotateZDegrees(poseStack, 15.0F);
                LegacyPoseRotations.rotateYDegrees(poseStack, 80.0F);
                poseStack.scale(0.15F, 0.15F, 0.15F);
                poseStack.pushPose();
                poseStack.translate(0.0D, 0.0D, -LegacyHbmAnimations.getRelevantTransformation("RECOIL")[0]);
                ObjWeaponModels.BOLTGUN.renderPart("Barrel", ObjWeaponModels.BOLTGUN_TEXTURE, poseStack, buffer, light, overlay);
                poseStack.popPose();
                ObjWeaponModels.BOLTGUN.renderPart("Gun", ObjWeaponModels.BOLTGUN_TEXTURE, poseStack, buffer, light, overlay);
            }
            case THIRD_PERSON_LEFT_HAND, THIRD_PERSON_RIGHT_HAND -> {
                poseStack.scale(0.25F, 0.25F, 0.25F);
                LegacyPoseRotations.rotateYDegrees(poseStack, 10.0F);
                LegacyPoseRotations.rotateZDegrees(poseStack, 10.0F);
                LegacyPoseRotations.rotateXDegrees(poseStack, 10.0F);
                poseStack.translate(1.5D, -0.25D, 1.0D);
                renderBoltgunBody(poseStack, buffer, light, overlay);
            }
            case GROUND -> {
                poseStack.scale(0.1F, 0.1F, 0.1F);
                renderBoltgunBody(poseStack, buffer, light, overlay);
            }
            case GUI -> {
                BOLTGUN_GUI.apply(poseStack);
                renderBoltgunBody(poseStack, buffer, light, overlay);
            }
            default -> renderBoltgunBody(poseStack, buffer, light, overlay);
        }
        poseStack.popPose();
    }

    private static void renderChainsaw(ItemStack stack, HbmFueledAbilityToolItem saw, ItemDisplayContext context,
            PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        poseStack.pushPose();
        if (context != ItemDisplayContext.GUI) LegacyWeaponItemTransforms.applyDisplayOrigin(poseStack, context, true);
        switch (context) {
            case FIRST_PERSON_LEFT_HAND, FIRST_PERSON_RIGHT_HAND -> {
                poseStack.translate(0.5D, 0.25D, -0.25D);
                LegacyPoseRotations.rotateZDegrees(poseStack, 45.0F);
                LegacyPoseRotations.rotateYDegrees(poseStack, 80.0F);
                poseStack.scale(0.35F, 0.35F, 0.35F);
                var player = Minecraft.getInstance().player;
                boolean left = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
                if (player != null && !player.isBlocking()
                        && left == (player.getMainArm() == HumanoidArm.LEFT)) {
                    double[] rotation = LegacyHbmAnimations.getRelevantTransformation("SWING_ROT");
                    double[] translation = LegacyHbmAnimations.getRelevantTransformation("SWING_TRANS");
                    poseStack.translate(translation[0], translation[1], translation[2]);
                    LegacyPoseRotations.rotateZDegrees(poseStack, (float) rotation[2]);
                    LegacyPoseRotations.rotateYDegrees(poseStack, (float) rotation[1]);
                    LegacyPoseRotations.rotateXDegrees(poseStack, (float) rotation[0]);
                }
                renderChainsawModel(stack, saw, poseStack, buffer, light, overlay);
            }
            case THIRD_PERSON_LEFT_HAND, THIRD_PERSON_RIGHT_HAND -> {
                LegacyPoseRotations.scaleUniform(poseStack, -0.375F);
                LegacyPoseRotations.rotateYDegrees(poseStack, 85.0F);
                LegacyPoseRotations.rotateXDegrees(poseStack, 135.0F);
                poseStack.translate(-0.125D, -2.0D, 1.75D);
                renderChainsawModel(stack, saw, poseStack, buffer, light, overlay);
            }
            case GROUND -> {
                poseStack.scale(0.5F, 0.5F, 0.5F);
                renderChainsawModel(stack, saw, poseStack, buffer, light, overlay);
            }
            case GUI -> {
                CHAINSAW_GUI.apply(poseStack);
                renderChainsawModel(stack, saw, poseStack, buffer, light, overlay);
            }
            default -> renderChainsawModel(stack, saw, poseStack, buffer, light, overlay);
        }
        poseStack.popPose();
    }

    private static void renderChainsawModel(ItemStack stack, HbmFueledAbilityToolItem saw, PoseStack poseStack,
            MultiBufferSource buffer, int light, int overlay) {
        LegacyWavefrontModel model = ObjWeaponModels.CHAINSAW;
        model.renderPart("Saw", ObjWeaponModels.CHAINSAW_TEXTURE, poseStack, buffer, light, overlay);
        double run = saw.canOperate(stack) ? (System.currentTimeMillis() % 100.0D) * 0.25D / 100.0D : 0.0625D;
        for (int i = 0; i < 20; i++) {
            double forward = i * 0.25D + run - 2.0625D;
            poseStack.pushPose();
            applyChainsawToothPose(poseStack, forward);
            model.renderPart("Tooth", ObjWeaponModels.CHAINSAW_TEXTURE, poseStack, buffer, light, overlay);
            poseStack.popPose();
        }
    }

    private static void renderCrucible(ItemStack stack, CrucibleWeaponItem crucible, ItemDisplayContext context,
            PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        poseStack.pushPose();
        boolean active = crucible.canOperate(stack);
        if (context != ItemDisplayContext.GUI) LegacyWeaponItemTransforms.applyDisplayOrigin(poseStack, context, true);
        switch (context) {
            case FIRST_PERSON_LEFT_HAND, FIRST_PERSON_RIGHT_HAND -> {
                poseStack.translate(1.5D, -0.3D, 0.0D);
                var player = Minecraft.getInstance().player;
                HumanoidArm arm = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND ? HumanoidArm.LEFT : HumanoidArm.RIGHT;
                boolean mainHand = player != null && arm == player.getMainArm();
                boolean equipped = !mainHand || LegacyEquippedItemState.fullyRaised(player, arm);
                if (mainHand) LegacyEquippedItemState.snapCrucibleEquip(player, arm);
                boolean blocking = player != null && player.isBlocking();
                if (blocking) {
                    poseStack.translate(-0.125D, -0.25D, 0.0D);
                }
                poseStack.scale(0.3F, 0.3F, 0.3F);
                LegacyPoseRotations.rotateZDegrees(poseStack, 45.0F);
                LegacyPoseRotations.rotateYDegrees(poseStack, 90.0F);
                double[] swingRotation = mainHand ? LegacyHbmAnimations.getRelevantTransformation("SWING_ROT") : new double[3];
                boolean swinging = !blocking && swingRotation[0] != 0.0D;
                if (!blocking && mainHand) {
                    double[] swingTranslation = LegacyHbmAnimations.getRelevantTransformation("SWING_TRANS");
                    poseStack.translate(swingTranslation[0], swingTranslation[1], swingTranslation[2]);
                    LegacyPoseRotations.rotateXDegrees(poseStack, (float) swingRotation[0]);
                    LegacyPoseRotations.rotateZDegrees(poseStack, (float) swingRotation[2]);
                    LegacyPoseRotations.rotateYDegrees(poseStack, (float) swingRotation[1]);
                }
                double[] guardRotation = mainHand ? LegacyHbmAnimations.getRelevantTransformation("GUARD_ROT") : new double[3];
                renderCrucibleHiltAndGuards(poseStack, buffer, light, overlay,
                        !swinging && !active ? 90.0D : guardRotation[0]);
                if (equipped && guardRotation[2] == 0.0D && (swinging || active)) {
                    renderCrucibleBlade(poseStack, buffer, overlay, true);
                }
            }
            case THIRD_PERSON_LEFT_HAND, THIRD_PERSON_RIGHT_HAND -> {
                LegacyPoseRotations.rotateZDegrees(poseStack, 45.0F);
                poseStack.translate(0.75D, -0.4D, 0.0D);
                LegacyPoseRotations.rotateYDegrees(poseStack, 90.0F);
                poseStack.scale(0.15F, 0.15F, 0.15F);
                renderCrucibleHiltAndGuards(poseStack, buffer, light, overlay, active ? 0.0D : 90.0D);
                if (active) renderCrucibleBlade(poseStack, buffer, overlay, true);
            }
            case GROUND -> {
                poseStack.translate(-0.75D, 0.6D, 0.0D);
                LegacyPoseRotations.rotateZDegrees(poseStack, -45.0F);
                LegacyPoseRotations.rotateZDegrees(poseStack, 45.0F);
                poseStack.translate(0.75D, -0.4D, 0.0D);
                LegacyPoseRotations.rotateYDegrees(poseStack, 90.0F);
                poseStack.scale(0.15F, 0.15F, 0.15F);
                renderCrucibleHiltAndGuards(poseStack, buffer, light, overlay, active ? 0.0D : 90.0D);
                if (active) renderCrucibleBlade(poseStack, buffer, overlay, true);
            }
            case GUI -> {
                (active ? CRUCIBLE_ON_GUI : CRUCIBLE_OFF_GUI).apply(poseStack);
                renderCrucibleHiltAndGuards(poseStack, buffer, light, overlay, active ? 0.0D : 90.0D);
                if (active) renderCrucibleBlade(poseStack, buffer, light, overlay);
            }
            default -> renderCrucibleHiltAndGuards(poseStack, buffer, light, overlay, active ? 0.0D : 90.0D);
        }
        poseStack.popPose();
    }

    private static void applyBoltgunGuiPose(PoseStack poses) {
        LegacyWeaponGuiLayout.legacyPixels(poses);
        poses.translate(7.0D, 10.0D, 0.0D);
        LegacyPoseRotations.rotateYDegrees(poses, -90.0F);
        LegacyPoseRotations.rotateXDegrees(poses, -135.0F);
        poses.scale(1.75F, 1.75F, -1.75F);
    }

    private static void renderBoltgunBody(PoseStack poses, MultiBufferSource buffer, int light, int overlay) {
        ObjWeaponModels.BOLTGUN.renderPart("Gun", ObjWeaponModels.BOLTGUN_TEXTURE, poses, buffer, light, overlay);
        ObjWeaponModels.BOLTGUN.renderPart("Barrel", ObjWeaponModels.BOLTGUN_TEXTURE, poses, buffer, light, overlay);
    }

    private static void applyChainsawGuiPose(PoseStack poses) {
        LegacyWeaponGuiLayout.legacyPixels(poses);
        poses.translate(8.0D, 10.0D, 0.0D);
        LegacyPoseRotations.rotateYDegrees(poses, -90.0F);
        LegacyPoseRotations.rotateXDegrees(poses, -135.0F);
        poses.scale(4.0F, 4.0F, -4.0F);
    }

    private static void applyCrucibleGuiPose(PoseStack poses) {
        LegacyWeaponGuiLayout.legacyPixels(poses);
        poses.translate(2.0D, 14.0D, 0.0D);
        LegacyPoseRotations.rotateZDegrees(poses, -135.0F);
        LegacyPoseRotations.rotateYDegrees(poses, 90.0F);
        LegacyPoseRotations.scaleUniform(poses, 1.5F);
    }

    private static AABB crucibleGuiBounds(PoseStack poses, boolean active) {
        LegacyWavefrontModel model = ObjWeaponModels.CRUCIBLE;
        AABB bounds = model.boundsOnlyTransformed(poses.last().pose(), "Hilt");
        for (boolean left : new boolean[] { true, false }) {
            poses.pushPose();
            double z = left ? 0.5D : -0.5D;
            poses.translate(0.0D, 3.0D, z);
            LegacyPoseRotations.rotateXDegrees(poses, active ? 0.0F : left ? -90.0F : 90.0F);
            poses.translate(0.0D, -3.0D, -z);
            bounds = bounds.minmax(model.boundsOnlyTransformed(poses.last().pose(), left ? "GuardLeft" : "GuardRight"));
            poses.popPose();
        }
        if (active) {
            poses.pushPose();
            poses.translate(0.005D, 0.0D, 0.0D);
            bounds = bounds.minmax(model.boundsOnlyTransformed(poses.last().pose(), "Blade"));
            poses.popPose();
        }
        return bounds;
    }

    private static void applyChainsawToothPose(PoseStack poses, double forward) {
        poses.translate(0.0D, 0.375D, 2.5D);
        double angle = Math.max(0.0D, Math.min(Math.PI * 0.25D, forward));
        LegacyPoseRotations.rotateXDegrees(poses, (float) (angle * 180.0D / (Math.PI * 0.25D)));
        poses.translate(0.0D, -0.375D, -0.5625D);
        if (forward < 0.0D) poses.translate(0.0D, 0.0D, forward);
        if (forward > Math.PI * 0.25D) poses.translate(0.0D, 0.0D, forward - Math.PI * 0.25D);
    }

    private static AABB chainsawGuiBounds(PoseStack poses) {
        LegacyWavefrontModel model = ObjWeaponModels.CHAINSAW;
        AABB bounds = model.boundsOnlyTransformed(poses.last().pose(), "Saw");
        // Include the entire moving chain, not the tooth's unplaced OBJ origin.
        for (double forward : new double[] { -2.0625D, 19 * 0.25D + 0.25D - 2.0625D }) {
            poses.pushPose();
            applyChainsawToothPose(poses, forward);
            bounds = bounds.minmax(model.boundsOnlyTransformed(poses.last().pose(), "Tooth"));
            poses.popPose();
        }
        AABB tooth = model.boundsOnly("Tooth");
        double y = Math.max(Math.abs(tooth.minY - 0.375D), Math.abs(tooth.maxY - 0.375D));
        double z = Math.max(Math.abs(tooth.minZ - 0.5625D), Math.abs(tooth.maxZ - 0.5625D));
        double radius = Math.sqrt(y * y + z * z);
        // A full circular envelope conservatively contains every intermediate
        // arc position, including resource-pack geometry, without sampling time.
        for (double x : new double[] { tooth.minX, tooth.maxX }) {
            for (double cy : new double[] { 0.375D - radius, 0.375D + radius }) {
                for (double cz : new double[] { 2.5D - radius, 2.5D + radius }) {
                    var vertex = poses.last().pose().transformPosition((float) x, (float) cy, (float) cz,
                            new org.joml.Vector3f());
                    bounds = bounds.minmax(new AABB(vertex.x, vertex.y, vertex.z, vertex.x, vertex.y, vertex.z));
                }
            }
        }
        return bounds;
    }

    private static void renderCrucibleHiltAndGuards(PoseStack poseStack, MultiBufferSource buffer, int light,
            int overlay, double guardRotation) {
        LegacyWavefrontModel model = ObjWeaponModels.CRUCIBLE;
        model.renderPart("Hilt", ObjWeaponModels.CRUCIBLE_HILT_TEXTURE, poseStack, buffer, light, overlay);
        poseStack.pushPose();
        poseStack.translate(0.0D, 3.0D, 0.5D);
        LegacyPoseRotations.rotateXDegrees(poseStack, (float) -guardRotation);
        poseStack.translate(0.0D, -3.0D, -0.5D);
        model.renderPart("GuardLeft", ObjWeaponModels.CRUCIBLE_GUARD_TEXTURE, poseStack, buffer, light, overlay);
        poseStack.popPose();
        poseStack.pushPose();
        poseStack.translate(0.0D, 3.0D, -0.5D);
        LegacyPoseRotations.rotateXDegrees(poseStack, (float) guardRotation);
        poseStack.translate(0.0D, -3.0D, 0.5D);
        model.renderPart("GuardRight", ObjWeaponModels.CRUCIBLE_GUARD_TEXTURE, poseStack, buffer, light, overlay);
        poseStack.popPose();
    }

    private static void renderCrucibleBlade(PoseStack poseStack, MultiBufferSource buffer, int overlay,
            boolean fullBright) {
        renderCrucibleBlade(poseStack, buffer, fullBright ? LightTexture.FULL_BRIGHT : 0, overlay);
    }

    private static void renderCrucibleBlade(PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        poseStack.pushPose();
        poseStack.translate(0.005D, 0.0D, 0.0D);
        ObjWeaponModels.CRUCIBLE.renderPart("Blade", ObjWeaponModels.CRUCIBLE_BLADE_TEXTURE, poseStack, buffer,
                light, overlay);
        poseStack.popPose();
    }
}
