package com.hbm.ntm.client.renderer;

import java.util.function.Consumer;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

public final class UniversalGrenadeItemRendererBridge {
    public static void accept(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return LegacyItemRendererBridge.withDisplayContext(UniversalGrenadeItemRenderer.INSTANCE);
            }

            @Override
            public boolean applyForgeHandTransform(PoseStack poseStack, LocalPlayer player, HumanoidArm arm,
                    ItemStack itemInHand, float partialTick, float equipProgress, float swingProgress) {
                applyLegacyHandTransform(poseStack, arm, equipProgress, swingProgress);
                return true;
            }
        });
    }

    /** ItemRenderer 1.7.10 followed by ForgeHooksClient's non-block equipped-item helper. */
    private static void applyLegacyHandTransform(PoseStack poseStack, HumanoidArm arm,
            float equipProgress, float swingProgress) {
        boolean left = arm == HumanoidArm.LEFT;
        if (left) poseStack.scale(-1.0F, 1.0F, 1.0F);
        float swing = Mth.sin(swingProgress * (float) Math.PI);
        float rootSwing = Mth.sin(Mth.sqrt(swingProgress) * (float) Math.PI);
        poseStack.translate(-rootSwing * 0.4F,
                Mth.sin(Mth.sqrt(swingProgress) * (float) Math.PI * 2.0F) * 0.2F, -swing * 0.2F);
        poseStack.translate(0.7F * 0.8F, -0.65F * 0.8F - equipProgress * 0.6F, -0.9F * 0.8F);
        LegacyPoseRotations.rotateYDegrees(poseStack, 45.0F);
        LegacyPoseRotations.rotateYDegrees(poseStack,
                -Mth.sin(swingProgress * swingProgress * (float) Math.PI) * 20.0F);
        LegacyPoseRotations.rotateZDegrees(poseStack, -rootSwing * 20.0F);
        LegacyPoseRotations.rotateXDegrees(poseStack, -rootSwing * 80.0F);
        poseStack.scale(0.4F, 0.4F, 0.4F);
        poseStack.translate(0.0F, -0.3F, 0.0F);
        poseStack.scale(1.5F, 1.5F, 1.5F);
        LegacyPoseRotations.rotateYDegrees(poseStack, 50.0F);
        LegacyPoseRotations.rotateZDegrees(poseStack, 335.0F);
        poseStack.translate(-0.9375F, -0.0625F, 0.0F);
        // The model renderer already mirrors its own local first-person parts.
        if (left) poseStack.scale(-1.0F, 1.0F, 1.0F);
    }

    private UniversalGrenadeItemRendererBridge() {
    }
}
