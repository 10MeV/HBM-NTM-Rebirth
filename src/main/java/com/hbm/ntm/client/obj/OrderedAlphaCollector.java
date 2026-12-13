package com.hbm.ntm.client.obj;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;

/** Collect a scene's transparent triangles after its authored animation transforms have been applied. */
final class OrderedAlphaCollector {
    private final LegacyWavefrontModel.OrderedAlphaData data = new LegacyWavefrontModel.OrderedAlphaData();

    void addPart(LegacyWavefrontModel model, String name, PoseStack pose, MultiBufferSource buffer,
            int light, int overlay, ResourceLocation texture) {
        data.addPart(model, name, pose, buffer, light, overlay, texture);
    }

    void addMesh(LegacyWavefrontModel.PreparedMesh mesh, PoseStack pose, MultiBufferSource buffer,
            int light, int overlay, ResourceLocation texture) {
        data.addMesh(mesh, pose, buffer, light, overlay, texture);
    }

    /** Exact caller-owned CPU buffers to finish before the scene's alpha tail; never flush every material. */
    void recordOpaque(PoseStack pose, MultiBufferSource buffer, ResourceLocation texture) {
        data.recordOpaque(pose, buffer, texture);
    }

    void submit() { data.submit(); }
}
