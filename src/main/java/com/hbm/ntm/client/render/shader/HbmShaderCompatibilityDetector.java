package com.hbm.ntm.client.render.shader;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.client.obj.LegacyWavefrontModel;
import com.hbm.ntm.client.obj.LegacyWavefrontModel.RenderBackendClearReason;
import com.hbm.ntm.client.render.culling.HbmRenderFrameCulling;
import com.mojang.blaze3d.systems.RenderSystem;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraftforge.fml.ModList;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * Reflection-only Iris/Oculus detector for render backend guard rails.
 */
public final class HbmShaderCompatibilityDetector {
    private static boolean initialized;
    private static Object irisApiInstance;
    private static Method irisIsShaderPackInUse;
    private static Method irisIsRenderingShadowPass;
    private static MethodHandle irisIsShaderPackInUseHandle;
    private static MethodHandle irisIsRenderingShadowPassHandle;
    private static MethodHandle irisParticlePhase;
    private static boolean lastShaderActive;
    private static volatile boolean cachedShaderActive;
    private static volatile boolean pendingChunkInvalidation;
    private static Method irisGetPipelineManager;
    private static Method irisGetPipelineNullable;
    private static volatile boolean pipelineReflectionAvailable;
    private static volatile boolean pipelineIdentitySampled;
    private static volatile Object lastPipelineIdentity;
    private static final AtomicLong pipelineGeneration = new AtomicLong();
    private static TerrainTargets terrainTargets;

    private HbmShaderCompatibilityDetector() {
    }

    public static boolean isExternalShaderActive() {
        if (!RenderSystem.isOnRenderThread()) {
            return cachedShaderActive;
        }
        initialize();
        if (irisApiInstance == null || (irisIsShaderPackInUseHandle == null && irisIsShaderPackInUse == null)) {
            cachedShaderActive = false;
            return false;
        }
        try {
            boolean active = invokeBoolean(irisIsShaderPackInUseHandle, irisIsShaderPackInUse);
            cachedShaderActive = active;
            if (active != lastShaderActive) {
                lastShaderActive = active;
                terrainTargets = null;
                pendingChunkInvalidation = true;
                HbmRenderFrameCulling.clearOcclusionCacheForShaderStateChange();
                HbmIrisExtendedShaderAccess.invalidateShaderCache();
                LegacyWavefrontModel.clearRenderBackend(RenderBackendClearReason.SHADER_RELOAD);
                HbmNtm.LOGGER.info("HBM render shader compatibility state changed: {}", active ? "shader pack active" : "shader pack inactive");
            }
            return active;
        } catch (Throwable throwable) {
            return cachedShaderActive;
        }
    }

    public static boolean isRenderingShadowPass() {
        initialize();
        if (irisApiInstance == null || (irisIsRenderingShadowPassHandle == null && irisIsRenderingShadowPass == null)) {
            return false;
        }
        try {
            return invokeBoolean(irisIsRenderingShadowPassHandle, irisIsRenderingShadowPass);
        } catch (Throwable throwable) {
            return false;
        }
    }

    /**
     * Oculus 1.8 visits custom Forge particle types in both phases of MIXED.
     * A single BEFORE or AFTER pass uses EVERYTHING and must still be drawn.
     * The optional phase interface only exposes a setter. Read the injected
     * enum once per type run and keep normal drawing if the binding changes.
     */
    public static boolean isDuplicateOpaqueParticlePass() {
        initialize();
        if (irisParticlePhase == null) return false;
        try {
            Enum<?> phase = (Enum<?>) irisParticlePhase.invokeExact(Minecraft.getInstance().particleEngine);
            return phase != null && "OPAQUE".equals(phase.name());
        } catch (Throwable error) {
            irisParticlePhase = null;
            HbmNtm.LOGGER.debug("Could not read the Oculus particle phase", error);
            return false;
        }
    }

    public static long tickPipelineGeneration() {
        initialize();
        if (!pipelineReflectionAvailable || !RenderSystem.isOnRenderThread()) {
            return pipelineGeneration.get();
        }
        try {
            Object pipelineManager = irisGetPipelineManager.invoke(null);
            Object pipeline = pipelineManager == null ? null : irisGetPipelineNullable.invoke(pipelineManager);
            if (!pipelineIdentitySampled) {
                lastPipelineIdentity = pipeline;
                pipelineIdentitySampled = true;
                return pipelineGeneration.get();
            }
            if (pipeline != lastPipelineIdentity) {
                lastPipelineIdentity = pipeline;
                terrainTargets = null;
                long generation = pipelineGeneration.incrementAndGet();
                pendingChunkInvalidation = true;
                HbmRenderFrameCulling.clearOcclusionCacheForShaderStateChange();
                HbmIrisExtendedShaderAccess.invalidateShaderCache();
                LegacyWavefrontModel.clearRenderBackend(RenderBackendClearReason.SHADER_RELOAD);
                HbmNtm.LOGGER.info("HBM render shader pipeline generation changed: {}", generation);
            }
        } catch (ReflectiveOperationException | RuntimeException exception) {
            HbmNtm.LOGGER.debug("Skipped Iris/Oculus pipeline generation sample: {}", exception.toString());
        }
        return pipelineGeneration.get();
    }

    public static long pipelineGeneration() {
        return pipelineGeneration.get();
    }

    /**
     * Borrow the terrain framebuffer immediately after translucent blocks. Complementary stores
     * one minus RGB transmission in color attachment 1 and reuses it during compositing.
     * A different shader pack may use that attachment for unrelated data.
     */
    public static int transmissionFramebuffer() {
        TerrainTargets targets = currentTerrainTargets();
        return targets == null ? 0 : targets.framebuffer;
    }

    /** Iris copies depthtex1 after opaque entities and the solid hand, before translucent terrain. */
    public static int opaqueDepthTexture() {
        TerrainTargets targets = currentTerrainTargets();
        return targets == null ? 0 : targets.opaqueDepth;
    }

    private static TerrainTargets currentTerrainTargets() {
        if (!RenderSystem.isOnRenderThread() || !cachedShaderActive || isRenderingShadowPass()) return null;
        Object pipeline = lastPipelineIdentity;
        if (pipeline == null) return null;
        var main = Minecraft.getInstance().getMainRenderTarget();
        int depth = main.getDepthTextureId();
        if (depth <= 0) return null;
        // Frame flags already sample pipeline identity. A resize can replace the shared depth
        // texture without replacing the pipeline. Cache negative results on the same terms.
        if (terrainTargets == null || terrainTargets.width != main.width
                || terrainTargets.height != main.height || terrainTargets.mainDepth != depth) {
            terrainTargets = new TerrainTargets(main.width, main.height, depth,
                    TerrainTargets.findOpaqueDepth(pipeline, depth, main.getColorTextureId()),
                    TerrainTargets.findTransmission(pipeline));
        }
        return terrainTargets;
    }

    private record TerrainTargets(int width, int height, int mainDepth, int opaqueDepth, int framebuffer) {
        private static final Pattern OUTPUT = Pattern.compile(
                "\\biris_FragData1\\s*=\\s*vec4\\s*\\(\\s*1\\.0[fF]?\\s*-\\s*translucentMult\\s*\\.\\s*rgb"
                + "\\s*,\\s*translucentMult\\s*\\.\\s*a\\s*\\)\\s*;");

        static int findOpaqueDepth(Object pipeline, int mainDepth, int mainColor) {
            try {
                var field = pipeline.getClass().getDeclaredField("renderTargets");
                if (!field.trySetAccessible()) return 0;
                Object targets = field.get(pipeline);
                if (targets == null) return 0;
                Object texture = targets.getClass().getMethod("getDepthTextureNoTranslucents").invoke(targets);
                if (texture == null) return 0;
                int id = (int) texture.getClass().getMethod("getTextureId").invoke(texture);
                return id > 0 && id != mainDepth && id != mainColor && GL11.glIsTexture(id) ? id : 0;
            } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
                HbmNtm.LOGGER.debug("Skipped Iris/Oculus opaque depth: {}", exception.toString());
                return 0;
            }
        }

        static int findTransmission(Object pipeline) {
            try {
                Object terrain = pipeline.getClass().getMethod("getSodiumTerrainPipeline").invoke(pipeline);
                if (terrain == null) return 0;
                Object source = terrain.getClass().getMethod("getTranslucentFragmentShaderSource").invoke(terrain);
                if (!(source instanceof Optional<?> text) || !(text.orElse(null) instanceof String fragment)
                        || !OUTPUT.matcher(fragment).find()) return 0;
                Object target = terrain.getClass().getMethod("getTranslucentFramebuffer").invoke(terrain);
                if (target == null || !Boolean.TRUE.equals(target.getClass().getMethod("hasDepthAttachment").invoke(target))) {
                    return 0;
                }
                int id = (int) target.getClass().getMethod("getId").invoke(target);
                int color = (int) target.getClass().getMethod("getColorAttachment", int.class).invoke(target, 1);
                return id > 0 && color > 0 && GL30.glIsFramebuffer(id) && GL11.glIsTexture(color) ? id : 0;
            } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
                HbmNtm.LOGGER.debug("Skipped Iris/Oculus terrain transmission: {}", exception.toString());
                return 0;
            }
        }
    }

    public static boolean canUseIrisExtendedShader() {
        return isExternalShaderActive() && HbmIrisExtendedShaderAccess.isReflectionAvailable();
    }

    public static boolean shouldRenderBlockEntityOffScreen() {
        return isExternalShaderActive();
    }

    public static boolean useVboGeometry() {
        return true;
    }

    public static void processPendingChunkInvalidation() {
        if (!pendingChunkInvalidation) {
            return;
        }
        pendingChunkInvalidation = false;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.levelRenderer == null) {
            return;
        }
        try {
            minecraft.levelRenderer.allChanged();
        } catch (RuntimeException exception) {
            HbmNtm.LOGGER.debug("Skipped shader-state chunk invalidation: {}", exception.getMessage());
        }
    }

    public static Snapshot snapshot() {
        initialize();
        return new Snapshot(
                initialized,
                irisApiInstance != null,
                irisIsShaderPackInUseHandle != null || irisIsShaderPackInUse != null,
                cachedShaderActive,
                pipelineReflectionAvailable,
                pipelineIdentitySampled,
                pipelineGeneration.get(),
                pendingChunkInvalidation,
                HbmIrisExtendedShaderAccess.isReflectionAvailable(),
                canUseIrisExtendedShader(),
                useVboGeometry());
    }

    private static void initialize() {
        if (initialized) {
            return;
        }
        initialized = true;
        if (!ModList.get().isLoaded("iris") && !ModList.get().isLoaded("oculus")) {
            return;
        }
        try {
            var field = ParticleEngine.class.getDeclaredField("phase");
            if (field.getType().getName().equals("net.irisshaders.iris.fantastic.ParticleRenderingPhase")
                    && field.trySetAccessible()) {
                irisParticlePhase = MethodHandles.lookup().unreflectGetter(field)
                        .asType(MethodType.methodType(Enum.class, ParticleEngine.class));
            }
        } catch (ReflectiveOperationException | RuntimeException error) {
            HbmNtm.LOGGER.debug("No compatible Oculus particle phase available: {}", error.toString());
        }
        try {
            Class<?> irisApiClass = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Method getInstance = irisApiClass.getMethod("getInstance");
            irisApiInstance = getInstance.invoke(null);
            irisIsShaderPackInUse = irisApiClass.getMethod("isShaderPackInUse");
            irisIsRenderingShadowPass = irisApiClass.getMethod("isRenderingShadowPass");
            bindMethodHandles();
            bindPipelineReflection();
            HbmNtm.LOGGER.info("HBM render shader compatibility detector initialized for Iris/Oculus (methodHandles={}).",
                    irisIsShaderPackInUseHandle != null);
        } catch (ReflectiveOperationException exception) {
            HbmNtm.LOGGER.warn("HBM render shader compatibility detector could not bind Iris/Oculus API: {}", exception.toString());
            irisApiInstance = null;
            irisIsShaderPackInUse = null;
            irisIsRenderingShadowPass = null;
            irisIsShaderPackInUseHandle = null;
            irisIsRenderingShadowPassHandle = null;
            bindPipelineReflection();
        }
    }

    private static void bindMethodHandles() {
        try {
            MethodHandles.Lookup lookup = MethodHandles.lookup();
            irisIsShaderPackInUse.setAccessible(true);
            irisIsRenderingShadowPass.setAccessible(true);
            irisIsShaderPackInUseHandle = lookup.unreflect(irisIsShaderPackInUse)
                    .asType(MethodType.methodType(boolean.class, Object.class));
            irisIsRenderingShadowPassHandle = lookup.unreflect(irisIsRenderingShadowPass)
                    .asType(MethodType.methodType(boolean.class, Object.class));
        } catch (IllegalAccessException | SecurityException exception) {
            HbmNtm.LOGGER.debug("HBM render shader compatibility detector will use Method.invoke: {}", exception.toString());
            irisIsShaderPackInUseHandle = null;
            irisIsRenderingShadowPassHandle = null;
        }
    }

    private static void bindPipelineReflection() {
        try {
            Class<?> irisClass = firstClass(
                    "net.irisshaders.iris.Iris",
                    "net.coderbot.iris.Iris");
            Class<?> pipelineManagerClass = firstClass(
                    "net.irisshaders.iris.pipeline.PipelineManager",
                    "net.coderbot.iris.pipeline.PipelineManager");
            irisGetPipelineManager = irisClass.getMethod("getPipelineManager");
            irisGetPipelineNullable = pipelineManagerClass.getMethod("getPipelineNullable");
            pipelineReflectionAvailable = true;
            HbmNtm.LOGGER.info("HBM render shader compatibility detector bound Iris/Oculus pipeline identity sampling.");
        } catch (ReflectiveOperationException exception) {
            irisGetPipelineManager = null;
            irisGetPipelineNullable = null;
            pipelineReflectionAvailable = false;
            HbmNtm.LOGGER.debug("HBM render shader compatibility detector could not bind Iris/Oculus pipeline reflection: {}",
                    exception.toString());
        }
    }

    private static Class<?> firstClass(String... classNames) throws ClassNotFoundException {
        ClassNotFoundException last = null;
        for (String className : classNames) {
            try {
                return Class.forName(className);
            } catch (ClassNotFoundException exception) {
                last = exception;
            }
        }
        throw last == null ? new ClassNotFoundException() : last;
    }

    private static boolean invokeBoolean(MethodHandle handle, Method method) throws Throwable {
        if (handle != null) {
            return (boolean) handle.invokeExact((Object) irisApiInstance);
        }
        Boolean result = (Boolean) method.invoke(irisApiInstance);
        return result != null && result;
    }

    public record Snapshot(
            boolean initialized,
            boolean apiPresent,
            boolean shaderQueryPresent,
            boolean shaderActive,
            boolean pipelineReflectionAvailable,
            boolean pipelineIdentitySampled,
            long pipelineGeneration,
            boolean pendingChunkInvalidation,
            boolean irisExtendedShaderReflectionAvailable,
            boolean irisExtendedShaderUsable,
            boolean vboGeometryEnabled) {
    }
}
