package com.hbm.ntm.client.renderer;

import com.hbm.ntm.client.ClientMuzzleFlashEffects;
import com.hbm.ntm.client.ClientSednaGunEffects;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.hbm.ntm.item.SednaGunItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Source off-hand gun and remote flashMap consumer, sharing vanilla's ItemInHandLayer caller. */
public final class SednaRemoteMuzzleFlashLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public SednaRemoteMuzzleFlashLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, AbstractClientPlayer player,
            float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw,
            float headPitch) {
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof SednaGunItem gun)) {
            return;
        }

        HumanoidArm mainArm = player.getMainArm();
        boolean akimbo = SednaGunItemRenderer.isAkimbo(stack);
        boolean local = player == net.minecraft.client.Minecraft.getInstance().player;
        long remoteShotMillis = ClientMuzzleFlashEffects.lastFlashMillis(player);
        try (var scope = LegacyItemRenderContext.withMainArm(mainArm)) {
            if (akimbo) {
                renderReceiver(poseStack, buffer, packedLight, player, HumanoidArm.LEFT,
                        shotMillis(gun, local, true, true, remoteShotMillis), stack);
                renderReceiver(poseStack, buffer, packedLight, player, HumanoidArm.RIGHT,
                        shotMillis(gun, local, true, false, remoteShotMillis), stack);
            } else {
                long shotMillis = shotMillis(gun, local, false, mainArm == HumanoidArm.LEFT, remoteShotMillis);
                if (shotMillis > 0L) {
                    renderReceiver(poseStack, buffer, packedLight, player, mainArm, shotMillis, stack);
                }
            }
        }
    }

    private static long shotMillis(SednaGunItem gun, boolean local, boolean akimbo, boolean leftHand,
            long remoteShotMillis) {
        // The legacy remote flashMap has no receiver index. Local renderers use lastShot per config.
        return local ? ClientSednaGunEffects.lastShotMillis(gun,
                akimbo && !LegacyItemRenderContext.sourceLeftHand(leftHand) ? 1 : 0)
                : remoteShotMillis;
    }

    private void renderReceiver(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
            AbstractClientPlayer player, HumanoidArm arm,
            long shotMillis, ItemStack stack) {
        boolean leftHand = arm == HumanoidArm.LEFT;
        ItemDisplayContext displayContext = leftHand ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
        poseStack.pushPose();
        getParentModel().translateToHand(arm, poseStack);
        LegacyPoseRotations.rotateXDegrees(poseStack, -90.0F);
        LegacyPoseRotations.rotateYDegrees(poseStack, 180.0F);
        poseStack.translate(leftHand ? -1.0D / 16.0D : 1.0D / 16.0D, 0.125D, -0.625D);
        if (arm != player.getMainArm() && SednaGunItemRenderer.isAkimbo(stack)) {
            net.minecraft.client.Minecraft.getInstance().getItemRenderer().renderStatic(player, stack,
                    displayContext, leftHand, poseStack, buffer, player.level(),
                    packedLight,
                    net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, player.getId());
        }
        if (shotMillis > 0L) {
            SednaGunItemRenderer.renderRemoteMuzzleFlash(stack, displayContext, shotMillis, poseStack, buffer);
        }
        poseStack.popPose();
    }
}
