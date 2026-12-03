package com.hbm.ntm.client.obj;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;

/** Immutable ModelPart geometry submitted through the existing shared quad backend. */
public final class LegacyStaticModelPart {
    private final List<Quad> quads;

    private LegacyStaticModelPart(List<Quad> quads) {
        this.quads = List.copyOf(quads);
    }

    public static LegacyStaticModelPart bake(ModelPart root) {
        Collector collector = new Collector();
        root.render(new PoseStack(), collector, 0, 0);
        if (collector.index != 0) {
            throw new IllegalStateException("ModelPart ended with an incomplete quad");
        }
        return new LegacyStaticModelPart(collector.quads);
    }

    public void render(ResourceLocation texture, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, LegacyTexturedRenderMode mode) {
        var batch = LegacyTexturedQuadRenderer.texturedQuadBatch(texture, poseStack, buffer, mode, 255);
        for (Quad quad : quads) {
            var a = quad.a();
            var b = quad.b();
            var c = quad.c();
            var d = quad.d();
            LegacyTexturedQuadRenderer.quadDirect(batch, packedLight, packedOverlay,
                    quad.nx(), quad.ny(), quad.nz(),
                    a.x(), a.y(), a.z(), a.u(), a.v(),
                    b.x(), b.y(), b.z(), b.u(), b.v(),
                    c.x(), c.y(), c.z(), c.u(), c.v(),
                    d.x(), d.y(), d.z(), d.u(), d.v(), 0xFFFFFF, 255);
        }
    }

    private record Quad(LegacyTexturedQuadRenderer.Vertex a, LegacyTexturedQuadRenderer.Vertex b,
            LegacyTexturedQuadRenderer.Vertex c, LegacyTexturedQuadRenderer.Vertex d,
            float nx, float ny, float nz) {
    }

    private static final class Collector implements VertexConsumer {
        private final List<Quad> quads = new ArrayList<>();
        private final LegacyTexturedQuadRenderer.Vertex[] vertices = new LegacyTexturedQuadRenderer.Vertex[4];
        private int index;
        private double x, y, z;
        private float u, v, nx, ny, nz;

        @Override
        public VertexConsumer vertex(double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
            return this;
        }

        @Override
        public VertexConsumer uv(float u, float v) {
            this.u = u;
            this.v = v;
            return this;
        }

        @Override
        public VertexConsumer normal(float x, float y, float z) {
            nx = x;
            ny = y;
            nz = z;
            return this;
        }

        @Override
        public void endVertex() {
            vertices[index++] = LegacyTexturedQuadRenderer.vertex(x, y, z, u, v);
            if (index == 4) {
                quads.add(new Quad(vertices[0], vertices[1], vertices[2], vertices[3], nx, ny, nz));
                index = 0;
            }
        }

        @Override public VertexConsumer color(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer overlayCoords(int u, int v) { return this; }
        @Override public VertexConsumer uv2(int u, int v) { return this; }
        @Override public void defaultColor(int r, int g, int b, int a) { }
        @Override public void unsetDefaultColor() { }
    }
}
