package com.hbm.ntm.client.renderer;

import com.hbm.ntm.client.LegacyEquippedItemState;
import com.hbm.ntm.client.anim.LegacyHbmAnimations;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.hbm.ntm.item.CrucibleWeaponItem;
import com.hbm.ntm.item.LegacyBoltgunItem;
import com.hbm.ntm.item.LegacyChainsawItem;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

/** Vanilla 1.7.10 + Forge non-block caller for ordinary direct-rendered weapons. */
public final class LegacyWeaponItemTransforms {
    public static void accept(Consumer<IClientItemExtensions> consumer,
            Supplier<? extends BlockEntityWithoutLevelRenderer> renderer) {
        consumer.accept(new IClientItemExtensions() {
            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return LegacyItemRendererBridge.withDisplayContext(renderer.get());
            }

            @Override
            public boolean applyForgeHandTransform(PoseStack poses, LocalPlayer player, HumanoidArm arm,
                    ItemStack stack, float partialTick, float equipProgress, float swingProgress) {
                equipProgress = LegacyEquippedItemState.lowering(player, arm, partialTick, equipProgress);
                boolean customSwing = stack.getItem() instanceof LegacyChainsawItem
                        || stack.getItem() instanceof CrucibleWeaponItem
                        || stack.getItem() instanceof LegacyBoltgunItem
                        && LegacyHbmAnimations.getRelevantTransformation("RECOIL")[0] != 0.0D;
                applyFirstPerson(poses, arm, equipProgress, customSwing ? 0.0F : swingProgress,
                        stack.getItem() instanceof CrucibleWeaponItem && player.isBlocking());
                return true;
            }
        });
    }

    public static void applyFirstPerson(PoseStack poses, HumanoidArm arm, float lowering, float swing, boolean blocking) {
        if (arm == HumanoidArm.LEFT) LegacyPoseRotations.mirrorX(poses);
        float rootSwing = Mth.sin(Mth.sqrt(swing) * (float) Math.PI);
        if (!blocking) {
            poses.translate(-rootSwing * 0.4F,
                    Mth.sin(Mth.sqrt(swing) * (float) Math.PI * 2.0F) * 0.2F,
                    -Mth.sin(swing * (float) Math.PI) * 0.2F);
        }
        poses.translate(0.7F * 0.8F, -0.65F * 0.8F - lowering * 0.6F, -0.9F * 0.8F);
        LegacyPoseRotations.rotateYDegrees(poses, 45.0F);
        LegacyPoseRotations.rotateYDegrees(poses, -Mth.sin(swing * swing * (float) Math.PI) * 20.0F);
        LegacyPoseRotations.rotateZDegrees(poses, -rootSwing * 20.0F);
        LegacyPoseRotations.rotateXDegrees(poses, -rootSwing * 80.0F);
        LegacyPoseRotations.scaleUniform(poses, 0.4F);
        if (blocking) {
            poses.translate(-0.5F, 0.2F, 0.0F);
            LegacyPoseRotations.rotateYDegrees(poses, 30.0F);
            LegacyPoseRotations.rotateXDegrees(poses, -80.0F);
            LegacyPoseRotations.rotateYDegrees(poses, 60.0F);
        }
        applyNonBlockEquipped(poses);
    }

    /** Called inside BEWLR, after modern ItemRenderer's half-block corner shift. */
    public static void applyDisplayOrigin(PoseStack poses, ItemDisplayContext context, boolean full3D) {
        poses.translate(0.5D, 0.5D, 0.5D);
        if (context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) {
            boolean left = context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
            poses.translate(left ? 0.0625F : -0.0625F, -0.125F, 0.625F);
            LegacyPoseRotations.rotateYDegrees(poses, -180.0F);
            LegacyPoseRotations.rotateXDegrees(poses, 90.0F);
            if (left) LegacyPoseRotations.mirrorX(poses);
            poses.translate(-0.0625F, 0.4375F, 0.0625F);
            if (full3D) {
                poses.translate(0.0F, 0.1875F, 0.0F);
                LegacyPoseRotations.scaleUniform(poses, 0.625F);
                poses.last().pose().scale(1.0F, -1.0F, 1.0F);
                poses.last().normal().scale(1.0F, -1.0F, 1.0F);
                LegacyPoseRotations.rotateXDegrees(poses, -100.0F);
                LegacyPoseRotations.rotateYDegrees(poses, 45.0F);
            } else {
                poses.translate(0.25F, 0.1875F, -0.1875F);
                LegacyPoseRotations.scaleUniform(poses, 0.375F);
                LegacyPoseRotations.rotateZDegrees(poses, 60.0F);
                LegacyPoseRotations.rotateXDegrees(poses, -90.0F);
                LegacyPoseRotations.rotateZDegrees(poses, 20.0F);
            }
            applyNonBlockEquipped(poses);
        } else if (context == ItemDisplayContext.GROUND || context == ItemDisplayContext.FIXED) {
            // ForgeHooksClient.renderEntityItem's non-BLOCK_3D branch.
            LegacyPoseRotations.scaleUniform(poses, 0.5F);
        }
    }

    static void applyNonBlockEquipped(PoseStack poses) {
        poses.translate(0.0F, -0.3F, 0.0F);
        LegacyPoseRotations.scaleUniform(poses, 1.5F);
        LegacyPoseRotations.rotateYDegrees(poses, 50.0F);
        LegacyPoseRotations.rotateZDegrees(poses, 335.0F);
        poses.translate(-0.9375F, -0.0625F, 0.0F);
    }

    private LegacyWeaponItemTransforms() { }
}
