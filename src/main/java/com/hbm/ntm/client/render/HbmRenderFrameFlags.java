package com.hbm.ntm.client.render;

import com.hbm.ntm.config.HbmClientConfig;
import com.hbm.ntm.client.render.shader.HbmIrisExtendedShaderAccess;
import com.hbm.ntm.client.render.shader.HbmShaderCompatibilityDetector;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraftforge.client.event.RenderLevelStageEvent;

public final class HbmRenderFrameFlags {
    private static final AtomicLong FRAME_GENERATION = new AtomicLong();
    private static volatile Snapshot current = Snapshot.initial();
    private static Snapshot immediateShadow;

    private HbmRenderFrameFlags() {
    }

    public static Snapshot beginFrame(Minecraft minecraft, RenderLevelStageEvent event) {
        immediateShadow = null;
        current = capture(minecraft, event.getPartialTick(),
                HbmShaderCompatibilityDetector.isRenderingShadowPass());
        return current;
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
        immediateShadow = null;
        current = Snapshot.initial();
    }

    public static Snapshot current() {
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
