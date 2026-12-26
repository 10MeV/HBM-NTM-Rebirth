/*
 * Waterfall Plumes for Forge. SPDX-License-Identifier: CC-BY-NC-SA-4.0
 */
package com.hbm.ntm.client.plume.waterfall;

import com.hbm.ntm.client.render.EffectFramebuffer;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.nio.ByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * Fast and Fancy draw glass into the main target. Measure its coverage in the alpha
 * channel between the block passes, then immediately restore the vanilla result.
 * Shader packs keep their own alpha. Save opaque depth before glass and their transmission
 * layer before post-processing reuses it. No chunk redraw, pixel readback or depth writes.
 */
final class PlumeTransparency {
    // Values match plume_visibility.glsl. Modes 0 and 1 use native depth / Fabulous.
    private static final int VANILLA = 2, TRANSMISSION = 3, DEPTH_ONLY = 4;
    private final ByteBuffer mask = BufferUtils.createByteBuffer(4);
    private static final Matrix4f IDENTITY = new Matrix4f();
    private final float[] clearColor = new float[4];
    private final int[] scissor = new int[4];
    private final int[] viewport = new int[4];
    private int colorTexture = -1;
    int colorTarget;
    RenderTarget layer;

    // Bound the two blits and alpha operations to a conservative projected nozzle envelope.
    // Outside it shaders still use vanilla late depth. Never clip the distortion geometry.
    static final class Bounds {
        private final Matrix4f projection = new Matrix4f();
        private final Vector4f point = new Vector4f();
        float left, bottom, right, top, far;
        private float refractionMargin;
        private boolean full, capturing, captured;
        int x0, y0, x1, y1, mode, source, opaqueDepth, lateDepth;

        Bounds() {
            reset();
        }

        void reset() {
            far = refractionMargin = 0;
            mode = source = opaqueDepth = lateDepth = 0;
            left = bottom = 1;
            right = top = -1;
            full = capturing = captured = false;
        }

        /** Reject only a whole nozzle outside the viewport. Never crop the drawn mesh. */
        boolean include(String template, Matrix4f pose, float diameter, float length, float expansion, float power) {
            boolean h06 = template.equals("H06");
            if (!WaterfallConfig.stockAssets || expansion != 0 || !(length > 0) || !Float.isFinite(length)
                    || !(h06 || template.equals("K05"))) {
                full = true;
                far = Float.POSITIVE_INFINITY;
                return true;
            }
            // Sea-level source units. A tapered box contains the ignition, skinned and echo
            // layers as well as the larger displaced cylinders. H06 Defract uses its own
            // zero-tangent 20..50 length curve in addition to the common throttle scale.
            float unit = length * PlumeTemplate.lengthScale(power) / (h06 ? 22 : 17);
            float start = (h06 ? -1.4F : -0.25F) * unit;
            float end = (h06 ? 20 + 30 * power * power * (3 - 2 * power) : 18.05F) * unit;
            float r0 = diameter * (h06 ? 1.32F : .85F);
            float r1 = diameter * (h06 ? 3F : 1.8F);
            float minX = Float.POSITIVE_INFINITY, minY = minX, near = minX;
            float maxX = -minX, maxY = -minX, furthest = 0;
            projection.set(RenderSystem.getProjectionMatrix()).mul(pose);
            for (int i = 0; i < 8; i++) {
                float radius = i < 4 ? r0 : r1;
                point.set((i & 1) == 0 ? -radius : radius, (i & 2) == 0 ? -radius : radius,
                        i < 4 ? start : end, 1);
                projection.transform(point);
                near = Math.min(near, point.w);
                furthest = Math.max(furthest, point.w);
                if (point.w <= 0) continue;
                float x = point.x / point.w, y = point.y / point.w;
                minX = Math.min(minX, x);
                maxX = Math.max(maxX, x);
                minY = Math.min(minY, y);
                maxY = Math.max(maxY, y);
            }
            if (furthest <= 0) return false;
            if (near <= 0) {
                // At the camera plane the screen projection is unbounded. We can still
                // skip machine parts farther away than the last corner of the exhaust.
                full = true;
            } else {
                if (minX > 1 || minY > 1 || maxX < -1 || maxY < -1) return false;
                left = Math.min(left, minX);
                right = Math.max(right, maxX);
                bottom = Math.min(bottom, minY);
                top = Math.max(top, maxY);
                // Surface shader UV offset <= 0.5 * strength / clip.w. Store twice that
                // value in NDC. Template maxima are 0.12 (H06) and 0.10 (K05).
                refractionMargin = Math.max(refractionMargin, (h06 ? .121F : .101F) / near);
            }
            far = Math.max(far, furthest);
            return true;
        }

        // Homogeneous clip planes also work for faces straddling the camera.
        int outside(Vector4f v) {
            if (v.w <= 0) return 1;
            int bits = v.w > far ? 2 : 0;
            if (full) return bits;
            return bits | (v.x < left * v.w ? 4 : 0) | (v.x > right * v.w ? 8 : 0)
                    | (v.y < bottom * v.w ? 16 : 0) | (v.y > top * v.w ? 32 : 0);
        }

        boolean intersects(Matrix4f pose, float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
            projection.set(RenderSystem.getProjectionMatrix()).mul(pose);
            int common = -1;
            for (int i = 0; i < 8 && common != 0; i++) {
                point.set((i & 1) == 0 ? minX : maxX, (i & 2) == 0 ? minY : maxY,
                        (i & 4) == 0 ? minZ : maxZ, 1);
                common &= outside(projection.transform(point));
            }
            return common == 0;
        }

        boolean project(int width, int height) {
            return project(width, height, 0);
        }

        private boolean project(int width, int height, float margin) {
            // Two additional pixels cover roundoff and all taps of the 5x5 heat blur
            // (tap spacing is saturate(strength) pixels). Clamp before integer conversion.
            x0 = full ? 0 : Math.max(0, (int) (Math.max(0, left + 1 - margin) * width * 0.5F) - 2);
            y0 = full ? 0 : Math.max(0, (int) (Math.max(0, bottom + 1 - margin) * height * 0.5F) - 2);
            x1 = full ? width : Math.min(width, (int) (Math.min(2, right + 1 + margin) * width * 0.5F) + 3);
            y1 = full ? height : Math.min(height, (int) (Math.min(2, top + 1 + margin) * height * 0.5F) + 3);
            return x0 < x1 && y0 < y1;
        }

        boolean copyRefraction(int from, int to, int width, int height) {
            // Drawn after emission. Restore the original rect used to address the machine
            // mask and the translucent-depth copy for the distortion pass itself.
            try {
                return project(width, height, refractionMargin) && copy(from, to, GL11.GL_COLOR_BUFFER_BIT);
            } finally {
                project(width, height);
            }
        }

        boolean copy(int from, int to, int bits) {
            return EffectFramebuffer.blit(from, to, x0, y0, x0, y0, x1 - x0, y1 - y0, bits);
        }
    }

    private void allocate(RenderTarget main, boolean copyScene) {
        if (EffectFramebuffer.matches(layer, main, true)
                && (!copyScene || EffectFramebuffer.matches(PlumeBatch.scene, main, true))) return;
        GL11.glGetFloatv(GL11.GL_COLOR_CLEAR_VALUE, clearColor);
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
        try (var state = new PlumeBatch.RenderState(null, main)) {
            if (copyScene) state.ensureScene(true);
            if (!EffectFramebuffer.matches(layer, main, true)) {
                discardLayer();
                var fresh = new EffectFramebuffer.Target(true);
                layer = fresh;
                fresh.allocate(main);
            }
        } catch (RuntimeException error) {
            discardLayer();
            throw error;
        } finally {
            RenderSystem.viewport(viewport[0], viewport[1], viewport[2], viewport[3]);
            RenderSystem.clearColor(clearColor[0], clearColor[1], clearColor[2], clearColor[3]);
        }
    }

    void begin(Bounds bounds, int transmission, int opaqueDepth) {
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        if (!main.useDepth || !bounds.project(main.width, main.height)
                || GL11.glIsEnabled(GL11.GL_SCISSOR_TEST)
                || GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING) != main.frameBufferId) return;
        try {
            allocate(main, opaqueDepth == 0);
        } catch (RuntimeException error) {
            PlumeBatch.captureFailed("transparency allocation", error);
            return;
        }
        colorTexture = main.getColorTextureId();
        bounds.opaqueDepth = opaqueDepth;
        if (opaqueDepth > 0) {
            bounds.mode = transmission > 0 ? TRANSMISSION : DEPTH_ONLY;
            bounds.source = transmission > 0 ? transmission : main.frameBufferId;
        } else {
            bounds.mode = VANILLA;
            int read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
            try {
                if (!bounds.copy(main.frameBufferId, PlumeBatch.scene.frameBufferId,
                        GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT)) return;
            } catch (RuntimeException error) {
                PlumeBatch.captureFailed("opaque transparency", error);
                return;
            } finally {
                GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, main.frameBufferId);
                GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
            }
        }
        // Once alpha may have changed, finish must restore it even if capture fails.
        bounds.capturing = true;
        if (bounds.mode == VANILLA) {
            try {
                clearAlpha(bounds);
            } catch (RuntimeException error) {
                discardLayer();
                PlumeBatch.captureFailed("alpha capture", error);
            }
        }
    }

    private void clearAlpha(Bounds bounds) {
        GL11.glGetFloatv(GL11.GL_COLOR_CLEAR_VALUE, clearColor);
        GL11.glGetIntegerv(GL11.GL_SCISSOR_BOX, scissor);
        GL11.glGetBooleanv(GL11.GL_COLOR_WRITEMASK, mask);
        try {
            RenderSystem.enableScissor(bounds.x0, bounds.y0, bounds.x1 - bounds.x0, bounds.y1 - bounds.y0);
            RenderSystem.colorMask(false, false, false, true);
            RenderSystem.clearColor(0, 0, 0, 0);
            GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
        } finally {
            RenderSystem.clearColor(clearColor[0], clearColor[1], clearColor[2], clearColor[3]);
            restoreColorMask();
            GL11.glScissor(scissor[0], scissor[1], scissor[2], scissor[3]);
            RenderSystem.disableScissor();
        }
    }

    private void restoreColorMask() {
        RenderSystem.colorMask(mask.get(0) != 0, mask.get(1) != 0, mask.get(2) != 0, mask.get(3) != 0);
    }

    private void captureShaderLayer(Bounds bounds) {
        int read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int write = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int previousBuffer = -1;
        try {
            if (bounds.mode == TRANSMISSION) {
                GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, bounds.source);
                previousBuffer = GL11.glGetInteger(GL11.GL_READ_BUFFER);
                GL11.glReadBuffer(GL30.GL_COLOR_ATTACHMENT1);
                if (!EffectFramebuffer.checkError()) return;
            }
            bounds.captured = bounds.copy(bounds.source, layer.frameBufferId, bounds.mode == TRANSMISSION
                    ? GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT : GL11.GL_DEPTH_BUFFER_BIT);
        } catch (RuntimeException error) {
            PlumeBatch.captureFailed("shader transparency", error);
        } finally {
            if (previousBuffer != -1) {
                GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, bounds.source);
                GL11.glReadBuffer(previousBuffer);
            }
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, write);
        }
    }

    void preserveDepth(Bounds bounds, int shared) {
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        if (!main.useDepth || !bounds.project(main.width, main.height)) return;
        if (shared > 0 && shared != main.getDepthTextureId()) {
            bounds.lateDepth = shared;
            return;
        }
        // Only the rectangle covered by the nozzles is needed, even at 4K. Scene color
        // is filled independently later, after emission but before the heat distortion.
        bounds.lateDepth = 0;
        int read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int write = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        try {
            var scene = PlumeBatch.scene;
            if (!EffectFramebuffer.matches(scene, main, true)) {
                try (var state = new PlumeBatch.RenderState(null, main)) {
                    scene = state.ensureScene(true);
                }
            }
            if (bounds.copy(main.frameBufferId, scene.frameBufferId, GL11.GL_DEPTH_BUFFER_BIT)) {
                bounds.lateDepth = scene.getDepthTextureId();
            }
        } catch (RuntimeException error) {
            PlumeBatch.captureFailed("late depth", error);
        } finally {
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, write);
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
        }
    }

    void finish(Bounds bounds, BufferBuilder builder) {
        if (!bounds.capturing) return;
        bounds.capturing = false;
        Minecraft mc = Minecraft.getInstance();
        RenderTarget main = mc.getMainRenderTarget();
        if (colorTexture != main.getColorTextureId()) {
            discardLayer();
            return;
        }
        if (bounds.mode != VANILLA) {
            if (layer != null) captureShaderLayer(bounds);
            return;
        }
        GL11.glGetBooleanv(GL11.GL_COLOR_WRITEMASK, mask);
        try (var state = new PlumeBatch.RenderState(null, main)) {
            boolean copied = false;
            try {
                copied = layer != null && bounds.copy(main.frameBufferId, layer.frameBufferId,
                        GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
            } catch (RuntimeException error) {
                PlumeBatch.captureFailed("vanilla transparency", error);
            }
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, main.frameBufferId);
            // A rejected layer copy must not prevent restoration of the world's alpha.
            // Restore A = glass.a + opaque.a * (1 - glass.a). RGB is never touched.
            ShaderInstance shader = mc.gameRenderer.blitShader;
            shader.setSampler("DiffuseSampler", PlumeBatch.scene.getColorTextureId());
            shader.safeGetUniform("ModelViewMat").set(IDENTITY);
            shader.safeGetUniform("ProjMat").set(IDENTITY);
            shader.safeGetUniform("ColorModulator").set(1F, 1F, 1F, 1F);
            float u0 = (float) bounds.x0 / main.width, v0 = (float) bounds.y0 / main.height;
            float u1 = (float) bounds.x1 / main.width, v1 = (float) bounds.y1 / main.height;
            builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.BLIT_SCREEN);
            corner(builder, u0, v0);
            corner(builder, u1, v0);
            corner(builder, u1, v1);
            corner(builder, u0, v1);
            try {
                shader.apply();
                RenderSystem.colorMask(false, false, false, true);
                RenderSystem.disableDepthTest();
                RenderSystem.depthMask(false);
                RenderSystem.enableBlend();
                RenderSystem.blendFuncSeparate(GL11.GL_ZERO, GL11.GL_ONE, GL11.GL_ONE_MINUS_DST_ALPHA, GL11.GL_ONE);
                BufferUploader.draw(builder.end());
                boolean restored = EffectFramebuffer.checkError();
                bounds.captured = copied && restored;
            } finally {
                restoreColorMask();
                shader.clear();
            }
        } catch (RuntimeException error) {
            bounds.captured = false;
            // Do not retain a half-initialized target or an unfinished shared builder.
            if (builder.building()) builder.end().release();
            else builder.discard();
            discardLayer();
            PlumeBatch.captureFailed("alpha restoration", error);
        }
    }

    private static void corner(BufferBuilder b, float u, float v) {
        b.vertex(2 * u - 1, 2 * v - 1, 0).uv(u, v).color(255, 255, 255, 255).endVertex();
    }

    boolean ready(Bounds bounds, RenderTarget target) {
        return bounds.captured && target.useDepth && EffectFramebuffer.matches(layer, target, true)
                && colorTexture == Minecraft.getInstance().getMainRenderTarget().getColorTextureId();
    }

    boolean bindColor(RenderTarget target) {
        // Sample the active world's depth via a color-only FBO. Reattach even when
        // the texture name is recycled after resizing or shader reload.
        if (colorTarget == 0) colorTarget = GlStateManager.glGenFramebuffers();
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, colorTarget);
        GlStateManager._glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0,
                GL11.GL_TEXTURE_2D, target.getColorTextureId(), 0);
        return EffectFramebuffer.checkError()
                && GL30.glCheckFramebufferStatus(GL30.GL_DRAW_FRAMEBUFFER) == GL30.GL_FRAMEBUFFER_COMPLETE;
    }

    boolean ownsTexture(int texture) {
        return layer != null && (texture == layer.getColorTextureId() || texture == layer.getDepthTextureId());
    }

    boolean ownsTarget(int fbo) {
        return fbo == colorTarget || layer != null && fbo == layer.frameBufferId;
    }

    void close() {
        discardLayer();
        if (colorTarget != 0) GlStateManager._glDeleteFramebuffers(colorTarget);
        colorTarget = 0;
        colorTexture = -1;
    }

    private void discardLayer() {
        if (layer == null) return;
        int read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int write = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int texture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        if (texture == layer.getColorTextureId() || texture == layer.getDepthTextureId()) texture = 0;
        if (read == layer.frameBufferId) read = 0;
        if (write == layer.frameBufferId) write = 0;
        layer.destroyBuffers();
        layer = null;
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, write);
        RenderSystem.bindTexture(texture);
    }
}
