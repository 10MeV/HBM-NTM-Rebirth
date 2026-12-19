/*
 * Waterfall Plumes for Forge. SPDX-License-Identifier: CC-BY-NC-SA-4.0
 */
package com.hbm.ntm.client.plume.waterfall;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;

/**
 * Some transparent objects (for example glass on a machine) never write to world depth.
 * Keep only their overlapping faces. Rasterize opacity and nearest depth into a small
 * window around the exhaust, without touching the host's color or depth attachments.
 */
final class PlumeOccluders {
    static ShaderInstance shader;
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Comparator<Face> FAR_FIRST = Comparator.comparingDouble(f -> f.z);
    private static final int STRIDE = 6;
    private final PlumeTransparency.Bounds bounds;
    private final ArrayList<Input> inputs = new ArrayList<>();
    private final ArrayList<Face> faces = new ArrayList<>();
    private final Vector4f clip = new Vector4f();
    private final int[] viewport = new int[4];
    private final int[] scissor = new int[4];
    private final float[] clearColor = new float[4];
    private int nextInput, count;
    private boolean ready, depthAttempted, savedDepth;
    private static boolean warnedDepth;
    private static WindowTarget mask, behind;

    PlumeOccluders(PlumeTransparency.Bounds bounds) {
        this.bounds = bounds;
    }

    VertexConsumer acquire(ResourceLocation texture, VertexFormat.Mode primitive, int cull, boolean writesDepth) {
        if (nextInput == inputs.size()) inputs.add(new Input());
        Input in = inputs.get(nextInput++);
        in.texture = texture;
        in.cull = cull;
        in.writesDepth = writesDepth;
        in.size = primitive == VertexFormat.Mode.TRIANGLES ? 3 : 4;
        in.index = 0;
        in.defaultAlpha = 255;
        return in;
    }

    private final class Input implements VertexConsumer {
        final float[] data = new float[4 * STRIDE];
        int size, index, cull, defaultAlpha;
        ResourceLocation texture;
        boolean writesDepth;

        @Override public VertexConsumer vertex(double x, double y, double z) {
            data[index] = (float) x;
            data[index + 1] = (float) y;
            data[index + 2] = (float) z;
            data[index + 5] = defaultAlpha;
            return this;
        }
        @Override public VertexConsumer color(int r, int g, int b, int a) { data[index + 5] = a; return this; }
        @Override public VertexConsumer uv(float u, float v) { data[index + 3] = u; data[index + 4] = v; return this; }
        @Override public VertexConsumer overlayCoords(int x, int y) { return this; }
        @Override public VertexConsumer uv2(int x, int y) { return this; }
        @Override public VertexConsumer normal(float x, float y, float z) { return this; }
        @Override public void defaultColor(int r, int g, int b, int a) { defaultAlpha = a; }
        @Override public void unsetDefaultColor() { defaultAlpha = 255; }
        @Override public void endVertex() {
            index += STRIDE;
            if (index != size * STRIDE) return;
            index = 0;
            int common = -1;
            float sum = 0, opacity = 0;
            Matrix4f projection = RenderSystem.getProjectionMatrix();
            for (int i = 0; i < size * STRIDE; i += STRIDE) {
                clip.set(data[i], data[i + 1], data[i + 2], 1);
                common &= bounds.outside(projection.transform(clip));
                opacity += data[i + 5];
                sum += data[i + 2];
            }
            if (common != 0 || opacity <= 0 || (opacity == 255 * size && texture == null && writesDepth)) return;
            // A texture can supply partial alpha even with fully opaque vertex colors.
            if (writesDepth) {
                if (!depthAttempted) trySaveDepth();
                if (!savedDepth) return; // Keep hardware occlusion for this writer.
            }
            if (count == faces.size()) faces.add(new Face());
            Face face = faces.get(count++);
            face.texture = texture;
            face.z = sum / size;
            face.cull = cull;
            face.writer = writesDepth;
            face.size = size;
            System.arraycopy(data, 0, face.data, 0, size * STRIDE);
        }
    }

    private static final class Face {
        final float[] data = new float[4 * STRIDE];
        ResourceLocation texture;
        float z;
        int size, cull;
        boolean writer;

        void emit(BufferBuilder b) {
            // A triangle is the first half of a quad with a degenerate second triangle.
            for (int v = 0; v < 4; v++) {
                int i = Math.min(size - 1, v) * STRIDE;
                b.vertex(data[i], data[i + 1], data[i + 2]).uv(data[i + 3], data[i + 4])
                        .color(writer ? 255 : 0, 0, 0, (int) data[i + 5]).endVertex();
            }
        }
    }

    boolean pending() { return count > 0; }
    boolean manualDepth() { return ready && savedDepth; }

    // Allocate after construction so a failed framebuffer check can release even a new target.
    private static final class WindowTarget extends RenderTarget {
        WindowTarget() { super(true); }

        void allocate(int width, int height, boolean stencil) {
            if (stencil && !isStencilEnabled()) {
                // Forge's enableStencil already resizes from these dimensions.
                viewWidth = width;
                viewHeight = height;
                enableStencil();
            } else {
                resize(width, height, Minecraft.ON_OSX);
            }
        }
    }

    private WindowTarget fit(WindowTarget old, RenderTarget main) {
        // Round up to avoid allocating for every pixel of camera movement.
        int width = Math.min(main.width, (bounds.x1 - bounds.x0 + 127) & ~127);
        int height = Math.min(main.height, (bounds.y1 - bounds.y0 + 127) & ~127);
        if (old != null && old.isStencilEnabled() != main.isStencilEnabled()) {
            old.destroyBuffers();
            old = null;
        }
        if (old == null) old = new WindowTarget();
        if (old.frameBufferId >= 0) {
            if (old.width >= width && old.height >= height) return old;
            width = Math.max(width, old.width);
            height = Math.max(height, old.height);
        }
        try {
            old.allocate(width, height, main.isStencilEnabled());
        } catch (RuntimeException error) {
            old.destroyBuffers();
            throw error;
        }
        return old;
    }

    private void trySaveDepth() {
        // Retrying later in this frame could include the first transparent face in the copy.
        depthAttempted = true;
        try {
            saveDepth();
        } catch (RuntimeException error) {
            if (!warnedDepth) {
                warnedDepth = true;
                LOGGER.warn("Failed to copy pre-translucency depth for exhaust. Keeping world depth.", error);
            }
        }
    }

    // Only a translucent material that actually writes depth needs a backup. Take it on
    // the first intersecting submission, before the host flushes that material.
    private void saveDepth() {
        var main = Minecraft.getInstance().getMainRenderTarget();
        if (!main.useDepth || !bounds.project(main.width, main.height) || GL11.glIsEnabled(GL11.GL_SCISSOR_TEST)) return;
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
        GL11.glGetFloatv(GL11.GL_COLOR_CLEAR_VALUE, clearColor);
        try (var ignored = new PlumeBatch.RenderState(null, main)) {
            behind = fit(behind, main);
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, behind.frameBufferId);
            GlStateManager._glBlitFrameBuffer(bounds.x0, bounds.y0, bounds.x1, bounds.y1, 0, 0,
                    bounds.x1 - bounds.x0, bounds.y1 - bounds.y0, GL11.GL_DEPTH_BUFFER_BIT, GL11.GL_NEAREST);
        } finally {
            restoreViewport();
        }
        savedDepth = true;
    }

    void render(Matrix4f projection, RenderTarget main, BufferBuilder builder, PlumeBatch.RenderState state) {
        // Leave a host-owned scissor completely untouched.
        if (count == 0 || shader == null || !bounds.project(main.width, main.height)
                || GL11.glIsEnabled(GL11.GL_SCISSOR_TEST)) return;
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
        GL11.glGetIntegerv(GL11.GL_SCISSOR_BOX, scissor);
        GL11.glGetFloatv(GL11.GL_COLOR_CLEAR_VALUE, clearColor);
        try {
            // The retained texture can be much larger than this frame's exhaust window.
            RenderSystem.enableScissor(0, 0, bounds.x1 - bounds.x0, bounds.y1 - bounds.y0);
            mask = fit(mask, main);
            mask.bindWrite(false);
            RenderSystem.viewport(-bounds.x0, -bounds.y0, main.width, main.height);
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            RenderSystem.clearColor(0, 0, 0, 0);
            GL11.glClear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
            if (count > 1) faces.subList(0, count).sort(FAR_FIRST);
            shader.safeGetUniform("ProjMat").set(projection);
            for (int i = 0; i < count;) {
                Face first = faces.get(i);
                shader.safeGetUniform("Textured").set(first.texture == null ? 0F : 1F);
                if (first.texture != null) RenderSystem.setShaderTexture(0, first.texture);
                shader.setSampler("Sampler0", first.texture == null ? null : RenderSystem.getShaderTexture(0));
                try {
                    shader.apply();
                    if (first.cull == 0) {
                        RenderSystem.disableCull();
                    } else {
                        RenderSystem.enableCull();
                        GL11.glCullFace(first.cull > 0 ? GL11.GL_BACK : GL11.GL_FRONT);
                    }
                    RenderSystem.enableBlend();
                    RenderSystem.blendFuncSeparate(GL11.GL_ONE, GL11.GL_ZERO, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
                    builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                    do {
                        faces.get(i++).emit(builder);
                    } while (i < count && first.cull == faces.get(i).cull
                            && Objects.equals(first.texture, faces.get(i).texture));
                    BufferUploader.draw(builder.end());
                } finally {
                    shader.clear();
                }
            }
            ready = true;
        } catch (RuntimeException | Error error) {
            // This builder is also used by the next frame's world alpha restoration pass.
            if (builder.building()) builder.end().release();
            else builder.discard();
            throw error;
        } finally {
            GL11.glScissor(scissor[0], scissor[1], scissor[2], scissor[3]);
            RenderSystem.disableScissor();
            RenderSystem.depthFunc(state.depthFunc);
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, state.read);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, state.write);
            restoreViewport();
        }
    }

    private void restoreViewport() {
        RenderSystem.viewport(viewport[0], viewport[1], viewport[2], viewport[3]);
        RenderSystem.clearColor(clearColor[0], clearColor[1], clearColor[2], clearColor[3]);
    }

    void bind(ShaderInstance program) {
        program.safeGetUniform("OccluderMode").set(manualDepth() ? 2F : ready ? 1F : 0F);
        program.setSampler("OccluderAlpha", ready ? mask.getColorTextureId() : null);
        program.setSampler("OccluderDepth", ready ? mask.getDepthTextureId() : null);
        program.setSampler("BehindDepth", manualDepth() ? behind.getDepthTextureId() : null);
    }

    void reset() {
        for (int i = 0; i < count; i++) faces.get(i).texture = null;
        for (int i = 0; i < nextInput; i++) inputs.get(i).texture = null;
        count = nextInput = 0;
        ready = depthAttempted = savedDepth = false;
    }

    static boolean allocated() { return mask != null || behind != null; }

    static void close() {
        if (mask != null) mask.destroyBuffers();
        if (behind != null) behind.destroyBuffers();
        mask = behind = null;
    }
}
