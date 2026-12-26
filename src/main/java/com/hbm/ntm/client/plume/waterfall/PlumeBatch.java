/*
 * Adapted from the text Forge port of Waterfall.
 * Copyright Waterfall contributors. SPDX-License-Identifier: CC-BY-NC-SA-4.0
 */
package com.hbm.ntm.client.plume.waterfall;

import com.hbm.ntm.client.render.EffectFramebuffer;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;

import static com.hbm.ntm.client.plume.waterfall.PlumeMaterial.Mode;
import static com.hbm.ntm.client.plume.waterfall.PlumeMaterial.Shader;

/**
 * Render-thread batch. Supply model-to-view matrices with local +Z as the exhaust axis.
 * Draw into the caller's active target with intact opaque depth after cloud compositing.
 * No copies, GPU state changes or template loads occur for an empty batch.
 */
@Mod.EventBusSubscriber(modid = com.hbm.ntm.HbmNtm.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class PlumeBatch {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final EnumMap<Shader, ShaderInstance> SHADERS = new EnumMap<>(Shader.class);
    private static final Set<ResourceLocation> FILTERED = new HashSet<>();
    private static final Set<String> FAILED = new HashSet<>();
    private static final Comparator<Draw> ORDER = Comparator.comparingInt(Draw::pass)
            .thenComparingDouble(d -> -d.distanceSq);
    static RenderTarget scene;
    private static final PlumeTransparency TRANSPARENCY = new PlumeTransparency();
    private static int generation;

    private final ArrayList<Draw> pool = new ArrayList<>();
    private final ArrayList<Draw> draws = new ArrayList<>();
    private final Matrix4f inverse = new Matrix4f();
    private final BufferBuilder builder = new BufferBuilder(256 * 1024);
    private long frame;
    private double seconds;
    private int loadedGeneration = generation;
    private boolean needsDepth;
    private final PlumeTransparency.Bounds bounds = new PlumeTransparency.Bounds();
    private final PlumeOccluders occluders = new PlumeOccluders(bounds);
    private float red, green, blue;

    @SubscribeEvent
    public static void registerShaders(RegisterShadersEvent event) throws IOException {
        generation++;
        PlumeTemplate.close();
        FILTERED.clear();
        FAILED.clear();
        SHADERS.clear();
        releaseScene();
        PlumeOccluders.shader = null;
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                new ResourceLocation(WaterfallPlumes.ID, "plume_occluder"),
                DefaultVertexFormat.POSITION_TEX_COLOR), shader -> PlumeOccluders.shader = shader);
        for (Shader family : Shader.values()) {
            ResourceLocation id = new ResourceLocation(WaterfallPlumes.ID, "waterfall_" + family.name().toLowerCase(Locale.ROOT));
            // Resource packs may alter expansion or refraction in the shaders, too.
            for (String suffix : new String[]{".vsh", ".fsh"}) {
                var source = new ResourceLocation(WaterfallPlumes.ID, "shaders/core/" + id.getPath() + suffix);
                WaterfallConfig.stockAssets &= WaterfallConfig.bundled(
                        event.getResourceProvider().getResourceOrThrow(source).sourcePackId());
            }
            event.registerShader(new ShaderInstance(event.getResourceProvider(), id,
                    DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL), shader -> SHADERS.put(family, shader));
        }
    }

    @Mod.EventBusSubscriber(modid = com.hbm.ntm.HbmNtm.MOD_ID, value = Dist.CLIENT)
    public static final class ClientEvents {
        @SubscribeEvent
        public static void unload(LevelEvent.Unload event) {
            if (!event.getLevel().isClientSide()) return;
            if (RenderSystem.isOnRenderThread()) releaseScene();
            else RenderSystem.recordRenderCall(PlumeBatch::releaseScene);
        }
    }

    private static void releaseScene() {
        if (scene == null && TRANSPARENCY.layer == null && !PlumeOccluders.allocated()) return;
        // TextureTarget.destroyBuffers unbinds both the current texture and framebuffer.
        int read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int write = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int texture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        if (TRANSPARENCY.ownsTexture(texture) || scene != null &&
                (texture == scene.getColorTextureId() || texture == scene.getDepthTextureId())) texture = 0;
        if (TRANSPARENCY.ownsTarget(read) || scene != null && read == scene.frameBufferId) read = 0;
        if (TRANSPARENCY.ownsTarget(write) || scene != null && write == scene.frameBufferId) write = 0;
        PlumeOccluders.close();
        TRANSPARENCY.close();
        if (scene != null) scene.destroyBuffers();
        scene = null;
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, write);
        RenderSystem.bindTexture(texture);
    }

    static void captureFailed(String phase, RuntimeException error) {
        if (FAILED.add(phase)) LOGGER.warn("Failed to capture plume {}. Keeping world rendering", phase, error);
    }

    /** All dimensions are in the supplied matrix's units. Power and expansion are normalized. */
    public void emit(String template, Matrix4f pose, float diameter, float power, float expansion,
                     float ignitionSeconds, long seed) {
        emit(template, pose, diameter, power, expansion, ignitionSeconds, seed, 0, 1, 1, 1);
    }

    /**
     * Zero length preserves the native aspect ratio. For calibrated sea-level templates a
     * positive length sets the full-power flame length, scaling heat distortion in proportion.
     * Tint affects emission only. It must never color the refracted background.
     */
    public boolean emit(String template, Matrix4f pose, float diameter, float power, float expansion,
                        float ignitionSeconds, long seed, float fullLength, float r, float g, float b) {
        if (!(power > 0) || !(diameter > 0) || !Float.isFinite(diameter) || !pose.isFinite()
                || FAILED.contains(template) || SHADERS.isEmpty()) return false;
        if (generation != loadedGeneration) {
            clear();
            pool.clear();
            loadedGeneration = generation;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return false;
        int start = draws.size();
        if (start == 0) bounds.reset();
        boolean depthBefore = needsDepth;
        try {
            PlumeTemplate effect = PlumeTemplate.find(template);
            float throttle = Mth.clamp(power, 0, 1);
            if (!bounds.include(template, pose, diameter, fullLength, expansion, throttle)) return false;
            if (start == 0) {
                if (!mc.isPaused()) frame++;
                seconds = (mc.level.getGameTime() + (double) mc.getPartialTick()) / 20.0;
            }
            red = r;
            green = g;
            blue = b;
            effect.evaluate(this, pose, diameter, throttle, Mth.clamp(expansion, 0, 1),
                    ignitionSeconds, seed, frame, seconds, fullLength);
            return draws.size() > start;
        } catch (IOException | RuntimeException error) {
            while (draws.size() > start) draws.remove(draws.size() - 1);
            needsDepth = depthBefore;
            if (FAILED.add(template)) LOGGER.error("Failed to evaluate plume {}", template, error);
            return false;
        }
    }

    Draw enqueue(PlumeMaterial material, PlumeMesh mesh, Matrix4f nozzle, Matrix4f world, int echo, float offset) {
        int index = draws.size();
        if (pool.size() == index) pool.add(new Draw());
        Draw draw = pool.get(index);
        draw.set(material, mesh, nozzle, world, echo, offset);
        draw.red = red;
        draw.green = green;
        draw.blue = blue;
        if (draw.view.isFinite() && draw.view.determinant() != 0) {
            draws.add(draw);
            needsDepth |= material.shader == Shader.VOLUME;
        }
        return draw;
    }

    public void clear() {
        draws.clear();
        needsDepth = false;
        bounds.reset();
        occluders.reset();
    }

    public boolean intersects(Matrix4f pose, float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        return bounds.intersects(pose, minX, minY, minZ, maxX, maxY, maxZ);
    }

    /** View-space alpha surface. A null texture means pure vertex alpha. */
    public VertexConsumer occluder(ResourceLocation texture, VertexFormat.Mode primitive, int cull, boolean writesDepth) {
        return occluders.acquire(texture, primitive, cull, writesDepth);
    }

    /** For vanilla graphics without separate translucent targets, bracket the translucent block pass. */
    public void beforeTranslucent() {
        if (draws.isEmpty() || generation != loadedGeneration || Minecraft.useShaderTransparency()) return;
        TRANSPARENCY.begin(bounds, 0, 0);
    }

    /**
     * For a shader pack, leave the main alpha channel untouched. When available the supplied
     * FBO stores 1 - RGB transmission in color attachment 1 and uses the world depth texture.
     * Opaque depth is sampled from the shader's copy made after all buffered entities.
     * Without it, retain hardware depth testing. An earlier capture could miss the wearer.
     */
    public void beforeShaderTranslucent(int transmissionFramebuffer, int opaqueDepth) {
        if (draws.isEmpty() || generation != loadedGeneration || opaqueDepth <= 0) return;
        TRANSPARENCY.begin(bounds, transmissionFramebuffer, opaqueDepth);
    }

    public void afterTranslucent() {
        TRANSPARENCY.finish(bounds, builder);
    }

    /** Before world compositing. Reuse a host copy when available. */
    public void preserveDepth(int sharedDepth) {
        if (!draws.isEmpty() && loadedGeneration == generation) TRANSPARENCY.preserveDepth(bounds, sharedDepth);
    }

    public void draw(Matrix4f projection) {
        draw(projection, Minecraft.getInstance().getMainRenderTarget());
    }

    public void draw(Matrix4f projection, RenderTarget target) {
        if (draws.isEmpty()) return;
        if (loadedGeneration != generation || Minecraft.getInstance().level == null) {
            clear();
            return;
        }
        draws.sort(ORDER);
        try (RenderState state = new RenderState(bounds, target, occluders.pending())) {
            occluders.render(projection, target, builder, state);
            if (state.separateColor && !TRANSPARENCY.bindColor(target)) return;
            if (!state.combined && bounds.lateDepth == 0 && (needsDepth || occluders.manualDepth())) {
                if (!state.captureDepth(bounds)) occluders.keepWorldDepth();
            }
            RenderSystem.depthMask(false);
            boolean grabbed = false;
            for (int i = 0; i < draws.size();) {
                PlumeMaterial material = draws.get(i).material;
                if (!grabbed && material.mode == Mode.DISTORTION) {
                    // Grab only once, after all light and alpha layers (including other nozzles).
                    state.refractionAvailable = state.captureRefraction(bounds);
                    grabbed = true;
                }
                // Keep each uninterrupted run bound in its original depth order. apply() still
                // uploads every layer's uniforms, but the program and depth textures stay live.
                try {
                    do {
                        render(draws.get(i++), projection, state);
                    } while (i < draws.size() && draws.get(i).material.shader == material.shader
                            && (grabbed || draws.get(i).material.mode != Mode.DISTORTION));
                } finally {
                    SHADERS.get(material.shader).clear();
                    VertexBuffer.unbind();
                }
            }
        } catch (RuntimeException error) {
            if (FAILED.add("draw")) LOGGER.error("Failed to render Waterfall plumes", error);
        } finally {
            clear();
        }
    }

    private void configureFrame(ShaderInstance shader, Shader family, Matrix4f projection, RenderState state) {
        if (state.combined && bounds.opaqueDepth > 0) shader.setSampler("SceneDepth", bounds.opaqueDepth);
        else if (bounds.lateDepth > 0) shader.setSampler("SceneDepth", bounds.lateDepth);
        else shader.setSampler("SceneDepth", state.combined || occluders.manualDepth() || family == Shader.VOLUME ? scene.getDepthTextureId() : null);
        shader.safeGetUniform("HasTransparencyLayers").set(state.combined ? (float) bounds.mode : state.layers ? 1F : bounds.lateDepth > 0 ? -1F : 0F);
        occluders.bind(shader);
        if (state.combined || bounds.lateDepth > 0 || occluders.pending()) {
            shader.safeGetUniform("CaptureRect").set((float) bounds.x0, (float) bounds.y0, (float) bounds.x1, (float) bounds.y1);
        }
        shader.setSampler("TranslucentColor", state.layers ? state.translucent : null);
        shader.setSampler("TranslucentDepth", state.layers ? state.translucent.getDepthTextureId() : null);
        shader.setSampler("CloudColor", state.layers && !state.combined ? state.clouds : null);
        if (state.combined && bounds.lateDepth > 0) shader.setSampler("CloudDepth", bounds.lateDepth);
        else shader.setSampler("CloudDepth", state.layers ? state.clouds.getDepthTextureId() : null);
        shader.safeGetUniform("ProjMat").set(projection);
        shader.safeGetUniform("Time").set((float) (seconds / 20.0));
        shader.safeGetUniform("Seconds").set((float) seconds);
        shader.safeGetUniform("ScreenSize").set((float) state.width, (float) state.height);
    }

    private void render(Draw draw, Matrix4f projection, RenderState state) {
        PlumeMaterial mat = draw.material;
        if (mat.shader == Shader.VOLUME && !state.depthAvailable
                || mat.mode == Mode.DISTORTION && !state.refractionAvailable) return;
        ShaderInstance shader = SHADERS.get(mat.shader);
        Matrix4f view = draw.view;
        inverse.set(view).invert();
        if (!inverse.isFinite()) return;
        var texture = Minecraft.getInstance().getTextureManager().getTexture(mat.texture);
        if (FILTERED.add(mat.texture)) texture.setFilter(true, false);
        RenderSystem.setShaderTexture(0, texture.getId());
        shader.setSampler("Sampler0", texture);
        // ShaderInstance.clear unbinds textures but retains the sampler map and uniform values.
        // Refresh shared depth IDs and constants once per family per batch, including after resize.
        int family = 1 << mat.shader.ordinal();
        if ((state.initialized & family) == 0) {
            configureFrame(shader, mat.shader, projection, state);
            state.initialized |= family;
        }
        if (mat.shader == Shader.SURFACE) {
            shader.setSampler("SceneColor", mat.mode == Mode.DISTORTION ? scene : null);
        }
        shader.safeGetUniform("ObjectToView").set(view);
        shader.safeGetUniform("ViewToObject").set(inverse);
        shader.safeGetUniform("CameraLocal").set(inverse.m30(), inverse.m31(), inverse.m32());
        shader.safeGetUniform("Mode").set((float) mat.mode.ordinal());
        shader.safeGetUniform("EchoIndex").set((float) draw.echo);
        shader.safeGetUniform("EchoOffset").set(draw.offset);
        // These shaders sample neither packed light nor the time-of-day light map.
        // The same emissive RGB is applied in caves, daylight and post-composited shader packs.
        shader.safeGetUniform("Tint").set(draw.red, draw.green, draw.blue);
        mat.upload(shader, draw.values);
        draw.mesh.bind(builder, draw.skin);
        shader.apply();
        // Applying a ShaderInstance also applies its JSON blend mode. Set Waterfall blending last.
        RenderSystem.enableBlend();
        if (mat.mode == Mode.ALPHA) {
            RenderSystem.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE);
        } else if (mat.mode == Mode.DISTORTION) {
            RenderSystem.blendFuncSeparate(GL11.GL_ONE, GL11.GL_ZERO, GL11.GL_ONE, GL11.GL_ZERO);
        } else if (mat.mode == Mode.DYNAMIC && mat.shader == Shader.SURFACE) {
            RenderSystem.blendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_COLOR, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
        } else {
            int source = mat.mode == Mode.ADDITIVE ? GL11.GL_SRC_ALPHA : GL11.GL_ONE;
            RenderSystem.blendFuncSeparate(source, GL11.GL_ONE, source, GL11.GL_ONE);
        }
        // Analytic volumes truncate their integration interval using the opaque depth sample.
        if (mat.shader == Shader.VOLUME) {
            RenderSystem.disableDepthTest();
            RenderSystem.enableCull();
            GL11.glCullFace(GL11.GL_FRONT);
        } else {
            if (state.combined || bounds.lateDepth > 0 || occluders.manualDepth()) RenderSystem.disableDepthTest();
            else RenderSystem.enableDepthTest();
            if (mat.mode == Mode.ALPHA || mat.mode == Mode.DISTORTION) {
                RenderSystem.enableCull();
                if (mat.mode == Mode.DISTORTION) {
                    GL11.glCullFace(GL11.GL_FRONT);
                    draw.mesh.draw();
                }
                GL11.glCullFace(GL11.GL_BACK);
            } else RenderSystem.disableCull();
        }
        draw.mesh.draw();
    }

    static final class Draw {
        final Matrix4f view = new Matrix4f();
        Matrix4f[] skin = new Matrix4f[0];
        float[] values = new float[0];
        PlumeMaterial material;
        PlumeMesh mesh;
        int echo;
        float offset, distanceSq, red, green, blue;

        int pass() {
            return material.mode == Mode.DISTORTION ? 2 : material.mode == Mode.ALPHA ? 1 : 0;
        }

        void set(PlumeMaterial material, PlumeMesh mesh, Matrix4f nozzle, Matrix4f world, int echo, float offset) {
            this.material = material;
            this.mesh = mesh;
            this.echo = echo;
            this.offset = offset;
            view.set(nozzle).mul(world);
            distanceSq = view.m30()*view.m30() + view.m31()*view.m31() + view.m32()*view.m32();
            if (values.length < material.values.length) values = new float[material.values.length];
            System.arraycopy(material.values, 0, values, 0, material.values.length);
            if (skin.length < mesh.bones.length) {
                skin = new Matrix4f[mesh.bones.length];
                for (int i = 0; i < skin.length; i++) skin[i] = new Matrix4f();
            }
        }
    }

    /** Framebuffer may be a shared late-effect target. Never assume it is the main target. */
    static final class RenderState implements AutoCloseable {
        final int read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        final int write = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        final int texture = RenderSystem.getShaderTexture(0);
        final int active = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        final int program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        final int vao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        final int arrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        final int[] bound;
        final boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        final boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        final boolean test = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        final boolean depthWrite = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        final int face = GL11.glGetInteger(GL11.GL_CULL_FACE_MODE);
        final int src = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
        final int dst = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        final int srcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
        final int dstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        final RenderTarget translucent, clouds;
        final RenderTarget target;
        final boolean layers, combined, separateColor, stencil;
        final int width, height;

        final int depthFunc;
        int initialized;
        boolean depthAvailable, refractionAvailable;

        RenderState(PlumeTransparency.Bounds bounds, RenderTarget target) {
            this(bounds, target, false);
        }

        RenderState(PlumeTransparency.Bounds bounds, RenderTarget target, boolean occluders) {
            this.target = target;
            depthFunc = occluders ? GL11.glGetInteger(GL11.GL_DEPTH_FUNC) : GL11.GL_LEQUAL;
            combined = bounds != null && write == target.frameBufferId && TRANSPARENCY.ready(bounds, target);
            depthAvailable = combined || bounds != null && bounds.lateDepth > 0;
            Minecraft mc = Minecraft.getInstance();
            separateColor = combined && bounds.lateDepth == 0;
            stencil = target.isStencilEnabled();
            width = target.width;
            height = target.height;
            translucent = combined ? TRANSPARENCY.layer : mc.levelRenderer.getTranslucentTarget();
            clouds = combined ? target : mc.levelRenderer.getCloudsTarget();
            layers = combined || Minecraft.useShaderTransparency() && translucent != null && clouds != null;
            bound = new int[occluders ? 10 : bounds != null ? 7 : 1];
            for (int i = 0; i < bound.length; i++) {
                RenderSystem.activeTexture(GL13.GL_TEXTURE0 + i);
                bound[i] = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
            }
            RenderSystem.activeTexture(GL13.GL_TEXTURE0);
        }

        RenderTarget ensureScene(boolean depth) {
            if (!EffectFramebuffer.matches(scene, target, depth)) {
                // Keep the depth attachment across engine switches if masking or volumes needed it.
                int[] viewport = new int[4];
                float[] clearColor = new float[4];
                GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
                GL11.glGetFloatv(GL11.GL_COLOR_CLEAR_VALUE, clearColor);
                try {
                    if (scene != null && depth && (!scene.useDepth || scene.isStencilEnabled() != stencil)) {
                        scene.destroyBuffers();
                        scene = null;
                    }
                    if (scene == null) {
                        var fresh = new EffectFramebuffer.Target(depth);
                        scene = fresh;
                        fresh.allocate(target);
                    } else scene.resize(width, height, Minecraft.ON_OSX);
                } catch (RuntimeException error) {
                    if (scene != null) scene.destroyBuffers();
                    scene = null;
                    throw error;
                } finally {
                    RenderSystem.viewport(viewport[0], viewport[1], viewport[2], viewport[3]);
                    RenderSystem.clearColor(clearColor[0], clearColor[1], clearColor[2], clearColor[3]);
                }
            }
            return scene;
        }

        boolean captureRefraction(PlumeTransparency.Bounds bounds) {
            try {
                ensureScene(false);
                return bounds.copyRefraction(write, scene.frameBufferId, width, height);
            } catch (RuntimeException error) {
                captureFailed("refraction", error);
                return false;
            } finally {
                restoreTargets();
            }
        }

        boolean captureDepth(PlumeTransparency.Bounds bounds) {
            try {
                ensureScene(true);
                depthAvailable = bounds.project(width, height)
                        && bounds.copy(write, scene.frameBufferId, GL11.GL_DEPTH_BUFFER_BIT);
                return depthAvailable;
            } catch (RuntimeException error) {
                captureFailed("depth", error);
                return false;
            } finally {
                restoreTargets();
            }
        }

        private void restoreTargets() {
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, separateColor ? TRANSPARENCY.colorTarget : write);
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
        }

        @Override
        public void close() {
            com.mojang.blaze3d.vertex.BufferUploader.invalidate();
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, write);
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
            GlStateManager._glUseProgram(program);
            GlStateManager._glBindVertexArray(vao);
            GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER, arrayBuffer);
            RenderSystem.setShaderTexture(0, texture);
            for (int i = 0; i < bound.length; i++) {
                RenderSystem.activeTexture(GL13.GL_TEXTURE0 + i);
                RenderSystem.bindTexture(bound[i]);
            }
            RenderSystem.activeTexture(active);
            RenderSystem.depthMask(depthWrite);
            if (test) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
            if (cull) RenderSystem.enableCull(); else RenderSystem.disableCull();
            GL11.glCullFace(face);
            RenderSystem.blendFuncSeparate(src, dst, srcAlpha, dstAlpha);
            if (blend) RenderSystem.enableBlend(); else RenderSystem.disableBlend();
        }
    }
}
