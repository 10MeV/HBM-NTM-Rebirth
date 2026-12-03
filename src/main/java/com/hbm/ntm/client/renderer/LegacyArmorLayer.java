package com.hbm.ntm.client.renderer;

import com.hbm.ntm.client.ClientForgeEvents;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.LivingEntity;

/** Runs inside LivingEntityRenderer's entity pose, after the parent model has been animated. */
public final class LegacyArmorLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
    private static final java.util.Set<LivingEntityRenderer<?, ?>> INSTALLED =
            java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    public static <T extends LivingEntity, M extends EntityModel<T>> void ensureInstalled(
            LivingEntityRenderer<T, M> renderer) {
        if (INSTALLED.add(renderer)) {
            renderer.addLayer(new LegacyArmorLayer<>(renderer));
        }
    }

    public LegacyArmorLayer(LivingEntityRenderer<T, M> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, T entity,
            float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
            float netHeadYaw, float headPitch) {
        boolean preview = com.mojang.blaze3d.systems.RenderSystem.getProjectionMatrix().m33() != 0.0F
                && !com.hbm.ntm.client.render.shader.HbmShaderCompatibilityDetector.isRenderingShadowPass();
        if (!preview) {
            var camera = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            if (!com.hbm.ntm.util.HbmModelRenderDistances.shouldRenderAtSqrDistance(entity.distanceToSqr(camera))) {
                return;
            }
        }
        if (getParentModel() instanceof HumanoidModel<?> humanoid) {
            // InventoryScreen keeps an additional screen-space model-view outside this local pose.
            // A perspective world/shadow pass retains the shared GPU route.
            if (preview) {
                try (var scope = com.hbm.ntm.client.render.LegacyModelViewRenderContext.enter()) {
                    ClientForgeEvents.renderLegacyArmorLayer(entity, humanoid, poseStack, buffer, packedLight, partialTick);
                }
            } else {
                ClientForgeEvents.renderLegacyArmorLayer(entity, humanoid, poseStack, buffer, packedLight, partialTick);
            }
        }
    }
}
