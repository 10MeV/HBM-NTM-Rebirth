package com.hbm.ntm.client.renderer;

import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.hbm.ntm.block.TrinketVariant;
import com.hbm.ntm.item.TrinketBlockItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

public class TrinketItemRenderer extends BlockEntityWithoutLevelRenderer {
    public static final TrinketItemRenderer INSTANCE = new TrinketItemRenderer(
            net.minecraft.client.Minecraft.getInstance().getBlockEntityRenderDispatcher(),
            net.minecraft.client.Minecraft.getInstance().getEntityModels());

    private TrinketItemRenderer(BlockEntityRenderDispatcher dispatcher, EntityModelSet modelSet) {
        super(dispatcher, modelSet);
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext displayContext, PoseStack poseStack,
                             MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (!(stack.getItem() instanceof TrinketBlockItem item)) {
            return;
        }

        int variant = TrinketVariant.clamp(item.kind(), TrinketBlockItem.getVariant(stack));
        if (variant <= 0) {
            return;
        }

        poseStack.pushPose();
        applyItemDisplay(item.kind(), variant, displayContext, poseStack);
        TrinketBlockEntityRenderer.renderTrinket(item.kind(), variant, 0, 0.0F, poseStack, buffer,
                Blocks.AIR.defaultBlockState(), packedLight, packedOverlay);
        poseStack.popPose();
    }

    private static void applyItemDisplay(TrinketVariant.Kind kind, int variant, ItemDisplayContext displayContext, PoseStack poseStack) {
        if (displayContext == ItemDisplayContext.GUI) {
            applyGuiDisplay(kind, variant, poseStack);
            return;
        }

        poseStack.translate(0.5D, 0.0D, 0.5D);
        switch (kind) {
            case BOBBLEHEAD -> {
                poseStack.translate(0.0D, -0.35D, 0.0D);
                poseStack.scale(0.9F, 0.9F, 0.9F);
            }
            case SNOWGLOBE -> {
                poseStack.translate(0.0D, -0.12D, 0.0D);
                poseStack.scale(1.45F, 1.45F, 1.45F);
            }
            case PLUSHIE -> {
                poseStack.translate(0.0D, -0.2D, 0.0D);
                poseStack.scale(0.75F, 0.75F, 0.75F);
            }
        }

        if (displayContext.firstPerson()) {
            poseStack.scale(0.75F, 0.75F, 0.75F);
        } else if (displayContext == ItemDisplayContext.GROUND) {
            poseStack.scale(0.55F, 0.55F, 0.55F);
        }
    }

    private static void applyGuiDisplay(TrinketVariant.Kind kind, int variant, PoseStack poseStack) {
        LegacyDecoItemRenderer.applyLegacyItemGuiBase(poseStack);
        switch (kind) {
            case BOBBLEHEAD -> {
                // ItemRenderLibrary: T(-3.5Y), S(10), common S(.5).
                // renderTrinket shares the world's S(.25), so undo only that scale.
                poseStack.translate(0.0D, -3.5D, 0.0D);
                poseStack.scale(10.0F, 10.0F, 10.0F);
                poseStack.scale(2.0F, 2.0F, 2.0F);
            }
            case SNOWGLOBE -> {
                poseStack.translate(0.0D, -2.0D, 0.0D);
                poseStack.scale(6.0F, 6.0F, 6.0F);
                poseStack.translate(0.0D, 0.25D, 0.0D);
                poseStack.scale(3.0F, 3.0F, 3.0F);
            }
            case PLUSHIE -> applyPlushieGuiDisplay(variant, poseStack);
        }
    }

    private static void applyPlushieGuiDisplay(int variant, PoseStack poseStack) {
        poseStack.translate(0.0D, -6.0D, 0.0D);
        poseStack.scale(6.0F, 6.0F, 6.0F);
        poseStack.translate(0.0D, 0.25D, 0.0D);
        String suffix = TrinketVariant.modelSuffix(TrinketVariant.Kind.PLUSHIE, variant);
        switch (suffix) {
            case "yomi" -> {
                poseStack.scale(1.25F, 1.25F, 1.25F);
                poseStack.scale(2.0F, 2.0F, 2.0F); // cancel the world-only .5
            }
            case "numbernine" -> {
                poseStack.translate(0.0D, 0.25D, 0.25D);
                poseStack.scale(1.25F, 1.25F, 1.25F);
                poseStack.scale(4.0F / 3.0F, 4.0F / 3.0F, 4.0F / 3.0F); // world-only .75
            }
            case "hundun" -> {
                poseStack.translate(0.5D, 0.5D, 0.0D);
                poseStack.scale(1.25F, 1.25F, 1.25F);
            }
            case "derg" -> poseStack.scale(1.5F, 1.5F, 1.5F);
            case "teto" -> {poseStack.translate(0,.25,0);poseStack.scale(3,3,3);}
            case "fato" -> {poseStack.translate(0,.25,0);poseStack.scale(3,3,3);}
        }
    }
}
