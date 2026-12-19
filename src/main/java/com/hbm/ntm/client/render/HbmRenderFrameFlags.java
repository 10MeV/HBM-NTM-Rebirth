package com.hbm.ntm.client.render;

import com.hbm.ntm.config.HbmClientConfig;
import com.hbm.ntm.client.render.shader.HbmIrisExtendedShaderAccess;
import com.hbm.ntm.client.render.shader.HbmShaderCompatibilityDetector;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraftforge.client.event.RenderLevelStageEvent;

public final class HbmRenderFrameFlags {
    private static final AtomicLong FRAME_GENERATION = new AtomicLong();
    private static volatile Snapshot current = Snapshot.initial();
    private static Snapshot immediateShadow;
    private static Snapshot entityFrame;
    private static boolean shaderEntityPass;
    private static MultiBufferSource.BufferSource worldBuffer;
    private static final ThreadLocal<EntityModelScope> ENTITY_MODEL_SCOPE = new ThreadLocal<>();
    private static final EntityModelScope BUFFERED_ENTITY_SCOPE = new EntityModelScope();
    private static final EntityModelScope ENTITY_SCOPE = new EntityModelScope();

    private HbmRenderFrameFlags() {
    }

    /** Only the world source is known to outlive its caller. A mod can also wrap or subclass BufferSource. */
    public static boolean canDefer(MultiBufferSource buffer) {
        return buffer != null && buffer == worldBuffer;
    }

    public static Snapshot beginFrame(Minecraft minecraft, RenderLevelStageEvent event) {
        worldBuffer = minecraft.renderBuffers().bufferSource();
        immediateShadow = null;
        current = capture(minecraft, event.getPartialTick(),
                HbmShaderCompatibilityDetector.isRenderingShadowPass());
        return current;
    }

    /** Entity models precede the BER frame; only opted-in world models use this queue. */
    public static void beginEntityFrame(Minecraft minecraft, RenderLevelStageEvent event) {
        worldBuffer = minecraft.renderBuffers().bufferSource();
        Snapshot snapshot = capture(minecraft, event.getPartialTick(),
                HbmShaderCompatibilityDetector.isRenderingShadowPass());
        // The companion currently carries BER shaders, not the entity shader
        // selected by a shader pack. Submit directly to that shader's vertex consumer.
        shaderEntityPass = snapshot.shaderPackDetected() && !snapshot.shaderShadowPass();
        entityFrame = snapshot.shaderPackDetected() || snapshot.shaderShadowPass() ? null : snapshot;
    }

    /** Armor layers also run for inventory previews, outline buffers and shader-pack entities.
     * Only the world entity pass can defer them to the AFTER_ENTITIES flush. */
    public static EntityModelScope tryEnterEntityModel(MultiBufferSource buffer) {
        if (buffer == null || ENTITY_MODEL_SCOPE.get() != null || LegacyModelViewRenderContext.isActive()) return null;
        if (shaderEntityPass) {
            ENTITY_MODEL_SCOPE.set(BUFFERED_ENTITY_SCOPE);
            return BUFFERED_ENTITY_SCOPE;
        }
        return entityFrame != null && canDefer(buffer) ? enterEntityModel() : null;
    }

    /** Only opted-in armor in the shader's entity pass. Shadow draws keep their own Iris path. */
    public static boolean usesEntityBuffer() {
        return shaderEntityPass && ENTITY_MODEL_SCOPE.get() == BUFFERED_ENTITY_SCOPE;
    }

    public static EntityModelScope enterEntityModel() {
        if (ENTITY_MODEL_SCOPE.get() != null) throw new IllegalStateException("Nested entity model render scope");
        ENTITY_MODEL_SCOPE.set(ENTITY_SCOPE);
        return ENTITY_SCOPE;
    }

    /**
     * Returns whether the current model call is an opted-in world entity render.
     * Entity renderers receive one packed light value from vanilla; the shared
     * OBJ queue must retain that uniform light instead of sampling machine
     * bounds, which is a block-entity-only lighting rule.
     */
    public static boolean isEntityModelScope() {
        return entityFrame != null && ENTITY_MODEL_SCOPE.get() == ENTITY_SCOPE;
    }

    public static void endEntityFrame(org.joml.Matrix4f projection) {
        shaderEntityPass = false;
        if (entityFrame == null) return;
        try (EntityModelScope ignored = enterEntityModel()) {
            com.hbm.ntm.client.obj.LegacyWavefrontModel.flushRenderBackend(
                    com.hbm.ntm.client.obj.LegacyWavefrontModel.RenderBackendFlushStage.AFTER_ENTITIES, projection);
        } finally {
            entityFrame = null;
        }
    }

    public static final class EntityModelScope implements AutoCloseable {
        private EntityModelScope() { }
        @Override public void close() { ENTITY_MODEL_SCOPE.set(null); }
    }

    private static Snapshot capture(Minecraft minecraft, float partialTick, boolean shadowPass) {
        ParticleStatus particleStatus = minecraft.options.particles().get();
        boolean shaderActive = shadowPass || HbmShaderCompatibilityDetector.isExternalShaderActive();
        long shaderPipelineGeneration = HbmShaderCompatibilityDetector.tickPipelineGeneration();
        HbmIrisExtendedShaderAccess.tickPass();
        boolean irisExtendedShaderAvailable = HbmShaderCompatibilityDetector.canUseIrisExtendedShader();
        boolean irisExtendedShaderPathEnabled = HbmClientConfig.experimentalIrisExtendedShaderPath()
                && irisExtendedShaderAvailable;
        boolean safeObjStaticBatching = HbmClientConfig.safeObjStaticBatching();
        boolean vboGeometryEnabled = HbmShaderCompatibilityDetector.useVboGeometry();
        boolean safeGpuBackend = safeObjStaticBatching && !shaderActive;
        boolean experimentalGpuBackend = HbmClientConfig.experimentalGpuBackend();
        boolean experimentalInstancing = HbmClientConfig.experimentalInstancing();
        boolean gpuBackendRequested = experimentalGpuBackend || safeGpuBackend || experimentalInstancing;
        boolean gpuBackendAllowed = gpuBackendRequested
                && !shadowPass
                && (!shaderActive || !HbmClientConfig.disableGpuBackendWithShaders());
        boolean instancingShaderReady = HbmOptimizedRenderShaders.instancingShaderReady();
        boolean instancingGlReady = HbmInstancedGlCompat.supportsDrawElementsInstancing();
        boolean safeInstancing = safeGpuBackend;
        boolean instancingRequested = experimentalInstancing || safeInstancing;
        boolean instancingEnabled = instancingRequested && gpuBackendAllowed
                && instancingShaderReady && instancingGlReady;
        int maxInstancedInstancesPerDraw = HbmClientConfig.maxInstancedInstancesPerDraw();
        boolean instanceVboOrphanBeforeUpload = HbmClientConfig.instanceVboOrphanBeforeUpload();
        boolean mdiRequested = HbmClientConfig.experimentalMdi();
        boolean mdiEnabled = mdiRequested && instancingEnabled;
        boolean occlusionCullingEnabled = HbmClientConfig.experimentalOcclusionCulling();
        Snapshot snapshot = new Snapshot(
                FRAME_GENERATION.incrementAndGet(),
                partialTick,
                minecraft.options.renderDistance().get(),
                HbmClientConfig.modelUpdateDistanceBlocks(),
                HbmClientConfig.modelStaticRenderDistanceBlocks(),
                HbmClientConfig.useSlicedLight(),
                particleStatus == ParticleStatus.ALL,
                particleStatus == ParticleStatus.MINIMAL,
                HbmClientConfig.nukeWarpShockwaveEnabled(),
                HbmClientConfig.debugNukeWarpShockwaveWireframe(),
                HbmClientConfig.coolingTowerParticles(),
                gpuBackendRequested,
                safeObjStaticBatching,
                vboGeometryEnabled,
                experimentalInstancing,
                safeInstancing,
                instancingRequested,
                instancingEnabled,
                maxInstancedInstancesPerDraw,
                instanceVboOrphanBeforeUpload,
                mdiRequested,
                mdiEnabled,
                occlusionCullingEnabled,
                instancingShaderReady,
                instancingGlReady,
                shaderActive,
                gpuBackendAllowed,
                shadowPass,
                shaderPipelineGeneration,
                irisExtendedShaderAvailable,
                irisExtendedShaderPathEnabled);
        return snapshot;
    }

    public static void endFrame() {
        worldBuffer = null;
        immediateShadow = null;
        entityFrame = null;
        shaderEntityPass = false;
        current = Snapshot.initial();
    }

    public static Snapshot current() {
        if (isEntityModelScope()) return entityFrame;
        Snapshot snapshot = current;
        // Oculus renders block entity shadows before the ordinary Forge BER frame.
        // Only the explicitly enabled companion may draw immediately in that pass;
        // never open an ordinary GPU/instancing queue outside its flush window.
        if (snapshot.frameGeneration() == 0L
                && RenderSystem.isOnRenderThread()
                && HbmClientConfig.experimentalGpuBackend()
                && HbmClientConfig.experimentalIrisExtendedShaderPath()
                && HbmShaderCompatibilityDetector.isRenderingShadowPass()
                && HbmShaderCompatibilityDetector.canUseIrisExtendedShader()) {
            if (immediateShadow == null) {
                Minecraft minecraft = Minecraft.getInstance();
                immediateShadow = capture(minecraft, minecraft.getFrameTime(), true);
            }
            return immediateShadow;
        }
        return snapshot;
    }

    public record Snapshot(
            long frameGeneration,
            float partialTick,
            int renderDistanceChunks,
            int modelUpdateDistanceBlocks,
            int modelStaticRenderDistanceBlocks,
            boolean useSlicedLight,
            boolean allParticles,
            boolean minimalParticles,
            boolean nukeWarpShockwaveEnabled,
            boolean debugNukeWarpShockwaveWireframe,
            boolean coolingTowerParticles,
            boolean experimentalGpuBackendEnabled,
            boolean safeObjStaticBatchingEnabled,
            boolean vboGeometryEnabled,
            boolean experimentalInstancingRequested,
            boolean safeInstancingRequested,
            boolean instancingRequested,
            boolean instancingEnabled,
            int maxInstancedInstancesPerDraw,
            boolean instanceVboOrphanBeforeUpload,
            boolean mdiRequested,
            boolean mdiEnabled,
            boolean occlusionCullingEnabled,
            boolean instancingShaderReady,
            boolean instancingGlReady,
            boolean shaderPackDetected,
            boolean gpuBackendAllowed,
            boolean shaderShadowPass,
            long shaderPipelineGeneration,
            boolean irisExtendedShaderAvailable,
            boolean irisExtendedShaderPathEnabled) {
        private static Snapshot initial() {
            return new Snapshot(0L, 0.0F, 0, HbmClientConfig.modelUpdateDistanceBlocks(),
                    HbmClientConfig.modelStaticRenderDistanceBlocks(), HbmClientConfig.useSlicedLight(),
                    false, false, true, false, true,
                    false, false, true, false, false, false, false,
                    HbmClientConfig.maxInstancedInstancesPerDraw(),
                    HbmClientConfig.instanceVboOrphanBeforeUpload(), false, false, false, false, false, false, false,
                    false, 0L, false, false);
        }
    }
}
