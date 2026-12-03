package com.hbm.ntm.client.obj;

import com.hbm.ntm.client.render.LegacyMachineEffectPresenter;
import com.hbm.ntm.client.render.shader.HbmIrisExtendedShaderAccess;
import com.hbm.ntm.client.render.HbmBakedObjModelDiagnostics;
import com.hbm.ntm.client.render.HbmRenderFrameLight;
import com.hbm.ntm.client.renderer.LegacyRecipeIconRenderer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

public final class LegacyModelReloadListener extends SimplePreparableReloadListener<LegacyModelReloadListener.Prepared> {
    @Override
    protected Prepared prepare(ResourceManager resourceManager, ProfilerFiller profiler) {
        try {
            // Initialize the door mesh handles before the OBJ prepare snapshot, so
            // first-load parsing stays in prepare rather than the apply fallback.
            LegacyColladaModel.Prepared transitionSeal = ObjDoorModels.TRANSITION_SEAL.prepare(resourceManager);
            return new Prepared(LegacyWavefrontModel.prepareReload(resourceManager),
                    HbmBakedObjModelDiagnostics.prepare(resourceManager),
                    transitionSeal);
        } catch (java.io.IOException exception) {
            throw new IllegalStateException("Unable to prepare legacy door Collada model", exception);
        }
    }

    @Override
    protected void apply(Prepared prepared, ResourceManager resourceManager, ProfilerFiller profiler) {
        LegacyMachineEffectPresenter.clear();
        HbmIrisExtendedShaderAccess.invalidateShaderCache();
        HbmRenderFrameLight.invalidateCaches();
        LegacyTexturedQuadRenderer.clearSpriteCache();
        LegacyRecipeIconRenderer.clearModelCache();
        LegacyWavefrontModel.applyReload(prepared.models(), resourceManager);
        ObjDoorModels.TRANSITION_SEAL.apply(prepared.transitionSeal());
        HbmBakedObjModelDiagnostics.apply(prepared.diagnostics());
    }

    public record Prepared(LegacyWavefrontModel.PreparedReload models,
            HbmBakedObjModelDiagnostics.Snapshot diagnostics, LegacyColladaModel.Prepared transitionSeal) { }
}
