package com.hbm.ntm.client.obj;

import com.hbm.ntm.client.render.LegacyMachineEffectPresenter;
import com.hbm.ntm.client.render.shader.HbmIrisExtendedShaderAccess;
import com.hbm.ntm.client.render.HbmBakedObjModelDiagnostics;
import com.hbm.ntm.client.render.HbmRenderFrameLight;
import com.hbm.ntm.client.renderer.LegacyRecipeIconRenderer;
import java.util.Map;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

public final class LegacyModelReloadListener implements PreparableReloadListener {
    public LegacyModelReloadListener() {
        // Register all shared handles before different reload listeners start their prepare work.
        ObjModelLibrary.models();
    }

    @Override
    public CompletableFuture<Void> reload(PreparationBarrier barrier, ResourceManager resources,
            ProfilerFiller preparationProfiler, ProfilerFiller reloadProfiler,
            Executor backgroundExecutor, Executor gameExecutor) {
        AtomicReference<Prepared> pending = new AtomicReference<>();
        // The vanilla prepare/barrier/apply sequence, with ownership of decoded native images on failure too.
        return CompletableFuture.supplyAsync(() -> {
            LegacyModelResources.Snapshot declared = LegacyModelResources.collect();
            var textures = Minecraft.getInstance().getTextureManager();
            Set<ResourceLocation> missingTextures = new LinkedHashSet<>();
            for (ResourceLocation location : declared.textures()) {
                var texture = textures.getTexture(location, null);
                if (texture == null || texture == MissingTextureAtlasSprite.getTexture()) missingTextures.add(location);
            }
            // Inspect TextureManager only on its owning executor. Existing textures already reload themselves.
            return new LegacyModelResources.Snapshot(declared.models(), Set.copyOf(missingTextures));
        }, gameExecutor).thenApplyAsync(declared -> {
            Prepared prepared = prepare(resources, preparationProfiler, declared);
            pending.set(prepared);
            return prepared;
        }, backgroundExecutor).thenCompose(barrier::wait)
                .thenAcceptAsync(prepared -> apply(prepared, resources, reloadProfiler), gameExecutor)
                .whenComplete((ignored, failure) -> {
                    Prepared prepared = pending.getAndSet(null);
                    if (prepared != null) LegacyModelTexturePreload.discard(prepared.textures());
                });
    }

    private Prepared prepare(ResourceManager resourceManager, ProfilerFiller profiler,
            LegacyModelResources.Snapshot resources) {
        try {
            // Initialize the door mesh handles before the OBJ prepare snapshot, so
            // first-load parsing stays in prepare rather than the apply fallback.
            LegacyColladaModel.Prepared transitionSeal = ObjDoorModels.TRANSITION_SEAL.prepare(resourceManager);
            return new Prepared(LegacyWavefrontModel.prepareReload(resourceManager, resources.models()),
                    HbmBakedObjModelDiagnostics.prepare(resourceManager),
                    transitionSeal, LegacyModelTexturePreload.prepare(resourceManager, resources.textures()));
        } catch (java.io.IOException exception) {
            throw new IllegalStateException("Unable to prepare legacy door Collada model", exception);
        }
    }

    protected void apply(Prepared prepared, ResourceManager resourceManager, ProfilerFiller profiler) {
        LegacyMachineEffectPresenter.clear();
        HbmIrisExtendedShaderAccess.invalidateShaderCache();
        HbmRenderFrameLight.invalidateCaches();
        LegacyTexturedQuadRenderer.clearSpriteCache();
        LegacyRecipeIconRenderer.clearModelCache();
        LegacyWavefrontModel.applyReload(prepared.models(), resourceManager);
        ObjDoorModels.TRANSITION_SEAL.apply(prepared.transitionSeal());
        HbmBakedObjModelDiagnostics.apply(prepared.diagnostics());
        LegacyModelTexturePreload.apply(prepared.textures(), Minecraft.getInstance().getTextureManager());
    }

    public record Prepared(LegacyWavefrontModel.PreparedReload models,
            HbmBakedObjModelDiagnostics.Snapshot diagnostics, LegacyColladaModel.Prepared transitionSeal,
            Map<ResourceLocation, LegacyModelTexturePreload.PreparedTexture> textures) { }
}
