package com.hbm.ntm.client.renderer;

import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.hbm.ntm.client.render.LegacyRenderRandom;
import com.hbm.ntm.entity.item.MovingItemEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.Random;

public class MovingItemRenderer extends EntityRenderer<MovingItemEntity> {
    public MovingItemRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.15F;
    }

    @Override
    public void render(MovingItemEntity entity, float yaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        ItemStack stack = entity.getItemStack();
        if (stack.isEmpty()) {
            return;
        }

        poseStack.pushPose();
        Random random = LegacyRenderRandom.seeded(entity.getId());
        poseStack.translate(0.0D, random.nextDouble() * 0.0625D, 0.0D);
        if (!LegacyDecoItemRenderer.isThreeDimensionalBlock(stack, entity.level())) {
            LegacyPoseRotations.rotateXDegrees(poseStack, 90.0F);
            poseStack.translate(0.0D, -0.1875D, 0.0D);
            if (!fancyGraphics()) {
                LegacyPoseRotations.rotateYDegrees(poseStack, 180.0F);
            }
        }
        LegacyDecoItemRenderer.renderFramedEntityItem(stack, entity.level(), poseStack, buffer,
                packedLight, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();

        super.render(entity, yaw, partialTick, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(MovingItemEntity entity) {
        return InventoryMenu.BLOCK_ATLAS;
    }

    private static boolean fancyGraphics() {
        GraphicsStatus graphics = Minecraft.getInstance().options.graphicsMode().get();
        return graphics == GraphicsStatus.FANCY || graphics == GraphicsStatus.FABULOUS;
    }
}
