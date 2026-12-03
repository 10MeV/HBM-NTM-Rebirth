package com.hbm.ntm.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraftforge.client.model.IQuadTransformer;

/** Captures existing shared static geometry once for vanilla's chunk mesh, without a GPU draw. */
public final class LegacyStaticQuadCollector implements MultiBufferSource, VertexConsumer {
    private final List<BakedQuad> quads = new ArrayList<>();
    private final int[] vertices = new int[4 * IQuadTransformer.STRIDE];
    private TextureAtlasSprite sprite;
    private VertexFormat.Mode mode = VertexFormat.Mode.QUADS;
    private int index;
    private float x, y, z, u, v, nx, ny, nz;
    private int color = -1;
    private final boolean normalLighting;
    private final boolean doubleSided;

    public LegacyStaticQuadCollector() {
        this(true);
    }

    public LegacyStaticQuadCollector(boolean normalLighting) {
        this(normalLighting, true);
    }

    public LegacyStaticQuadCollector(boolean normalLighting, boolean doubleSided) {
        this.normalLighting = normalLighting;
        this.doubleSided = doubleSided;
    }

    public VertexConsumer sprite(TextureAtlasSprite sprite, VertexFormat.Mode mode) {
        if (index != 0) {
            throw new IllegalStateException("Static geometry changed material in the middle of a face");
        }
        this.sprite = sprite;
        this.mode = mode;
        return this;
    }

    @Override
    public VertexConsumer getBuffer(RenderType type) {
        mode = type.mode();
        return this;
    }

    public List<BakedQuad> quads() {
        if (index != 0) {
            throw new IllegalStateException("Incomplete static face");
        }
        return List.copyOf(quads);
    }

    @Override
    public void putBulkData(PoseStack.Pose pose, BakedQuad quad, float red, float green, float blue,
            int light, int overlay) {
        sprite(quad.getSprite(), VertexFormat.Mode.QUADS);
        VertexConsumer.super.putBulkData(pose, quad, red, green, blue, light, overlay);
    }

    @Override public VertexConsumer vertex(double x, double y, double z) {
        this.x = (float) x; this.y = (float) y; this.z = (float) z; return this;
    }
    @Override public VertexConsumer color(int r, int g, int b, int a) {
        color = a << 24 | b << 16 | g << 8 | r; return this;
    }
    @Override public VertexConsumer uv(float u, float v) { this.u = u; this.v = v; return this; }
    @Override public VertexConsumer overlayCoords(int u, int v) { return this; }
    @Override public VertexConsumer uv2(int u, int v) { return this; }
    @Override public VertexConsumer normal(float x, float y, float z) { nx=x; ny=y; nz=z; return this; }
    @Override public void defaultColor(int r, int g, int b, int a) { color(r,g,b,a); }
    @Override public void unsetDefaultColor() { color=-1; }

    @Override
    public void endVertex() {
        int base = index * IQuadTransformer.STRIDE;
        vertices[base] = Float.floatToRawIntBits(x);
        vertices[base+1] = Float.floatToRawIntBits(y);
        vertices[base+2] = Float.floatToRawIntBits(z);
        vertices[base+IQuadTransformer.COLOR] = color;
        vertices[base+IQuadTransformer.UV0] = Float.floatToRawIntBits(u);
        vertices[base+IQuadTransformer.UV0+1] = Float.floatToRawIntBits(v);
        vertices[base+IQuadTransformer.NORMAL] = ((int)(nx*127)&255)
                | (((int)(ny*127)&255)<<8) | (((int)(nz*127)&255)<<16);
        if (++index == (mode == VertexFormat.Mode.TRIANGLES ? 3 : 4)) {
            if (sprite == null) throw new IllegalStateException("Static face has no atlas sprite");
            if (index == 3) System.arraycopy(vertices, 2*IQuadTransformer.STRIDE,
                    vertices, 3*IQuadTransformer.STRIDE, IQuadTransformer.STRIDE);
            BakedQuad quad = new BakedQuad(vertices.clone(), -1, Direction.getNearest(nx,ny,nz), sprite,
                    false, false);
            BakedQuad front = normalLighting ? LegacyLitObjBakedModel.staticWorldQuad(quad) : quad;
            quads.add(front);
            // Chunk cutout uses face culling; the source static emitter uses no-cull materials.
            if (doubleSided) quads.add(LegacyLitObjBakedModel.reverseWinding(front));
            index = 0;
        }
    }
}
