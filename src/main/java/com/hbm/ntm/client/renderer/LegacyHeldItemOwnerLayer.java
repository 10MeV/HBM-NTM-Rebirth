package com.hbm.ntm.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

import java.lang.reflect.Field;
import java.util.List;

/** Preserves vanilla's exact held-item layer while supplying BEWLR's missing entity main arm. */
public final class LegacyHeldItemOwnerLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
    private static final Field LAYERS = ObfuscationReflectionHelper.findField(LivingEntityRenderer.class, "f_115291_");
    private final RenderLayer<T, M> delegate;

    public static <T extends LivingEntity, M extends EntityModel<T>> void install(LivingEntityRenderer<T, M> renderer) {
        try {
            @SuppressWarnings("unchecked")
            List<RenderLayer<T, M>> layers = (List<RenderLayer<T, M>>) LAYERS.get(renderer);
            for (int index = 0; index < layers.size(); index++) {
                RenderLayer<T, M> layer = layers.get(index);
                if (layer instanceof ItemInHandLayer<?, ?>) {
                    layers.set(index, new LegacyHeldItemOwnerLayer<>(renderer, layer));
                }
            }
        } catch (IllegalAccessException exception) {
            throw new IllegalStateException("Unable to scope vanilla held-item rendering", exception);
        }
    }

    private LegacyHeldItemOwnerLayer(LivingEntityRenderer<T, M> parent, RenderLayer<T, M> delegate) {
        super(parent);
        this.delegate = delegate;
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, T entity,
            float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
            float netHeadYaw, float headPitch) {
        try (var scope = LegacyItemRenderContext.withMainArm(entity.getMainArm())) {
            delegate.render(poseStack, buffer, packedLight, entity, limbSwing, limbSwingAmount,
                    partialTick, ageInTicks, netHeadYaw, headPitch);
        }
    }
}
