package com.hbm.ntm.client.plume;

import com.hbm.ntm.client.render.LegacyMachineEffectPresenter;
import com.hbm.ntm.client.render.shader.HbmShaderCompatibilityDetector;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.txtext.plumes.PlumeBatch;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.fml.ModList;
import org.joml.Matrix4f;

/**
 * Entity nozzles use the same (camera-relative) pose and length unit as their model.
 * Only the rendering stage is shared with other late effects. A plume has its own
 * shader, skinned geometry and blend contract, independent of OBJ batch flushing.
 */
public final class PlumeLibrary {
    public enum Template { K13, K05, K06, M01, M03, M06, H05, H06, G01, G05 }

    private static final boolean INSTALLED = ModList.get().isLoaded("waterfall_plumes");
    private static boolean collecting;
    private static boolean pending;
    private static boolean deferred;
    private static boolean external;

    private PlumeLibrary() {}

    /** A nozzle emits along +Y of its ModelPart. All dimensions are in that part's units. */
    public record Nozzle(Template template, float x, float y, float z, float diameter,
                         float fullLength, float red, float green, float blue) {
        public void emit(PoseStack pose, float throttle, float age, long seed) {
            if (!collecting || !(throttle > 0)) return;
            Backend.POSE.set(pose.last().pose()).translate(x, y, z).rotateX(-(float) Math.PI / 2);
            pending |= Backend.BATCH.emit(template.name(), Backend.POSE, diameter, throttle, 0, age, seed,
                    fullLength, red, green, blue);
        }
    }

    public static void beginFrame() {
        clear();
        collecting = INSTALLED && !HbmShaderCompatibilityDetector.isRenderingShadowPass();
    }

    public static boolean collecting() {
        return collecting;
    }

    public static void finishSubmission(RenderLevelStageEvent event) {
        collecting = false;
        if (!pending) return;
        Backend.PROJECTION.set(event.getProjectionMatrix());
        PlumeOcclusion.begin();
        external = HbmShaderCompatibilityDetector.isExternalShaderActive();
        deferred = Minecraft.useShaderTransparency() || external;
    }

    public static void beforeTranslucent() {
        PlumeOcclusion.end();
        if (!pending) return;
        if (external) Backend.BATCH.beforeShaderTranslucent(HbmShaderCompatibilityDetector.transmissionFramebuffer(),
                HbmShaderCompatibilityDetector.opaqueDepthTexture());
        else if (!deferred) Backend.BATCH.beforeTranslucent();
    }

    public static void afterTranslucent() {
        if (pending && (external || !deferred)) Backend.BATCH.afterTranslucent();
    }

    public static void afterParticles() {
        if (pending && deferred) Backend.BATCH.preserveDepth(LegacyMachineEffectPresenter.capturedDepthTexture());
    }

    public static void afterLevel() {
        if (pending && deferred) Backend.draw();
    }

    public static void afterWeather() {
        if (pending && !deferred) Backend.draw();
    }

    public static void clear() {
        PlumeOcclusion.end();
        collecting = false;
        // A render pass can be aborted before AFTER_LEVEL.
        if (pending) Backend.BATCH.clear();
        pending = deferred = external = false;
    }

    // Resolve the optional library only for a visible, running engine.
    static final class Backend {
        static final PlumeBatch BATCH = new PlumeBatch();
        private static final Matrix4f POSE = new Matrix4f();
        private static final Matrix4f PROJECTION = new Matrix4f();

        private static void draw() {
            if (!pending) return;
            pending = deferred = external = false;
            BATCH.draw(PROJECTION);
        }
    }
}
