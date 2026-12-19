package com.hbm.ntm.config;

import com.hbm.ntm.util.HbmModelRenderDistances;
import java.util.Map;
import net.minecraftforge.common.ForgeConfigSpec;

public final class HbmClientConfig {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.IntValue GEIGER_OFFSET_HORIZONTAL;
    public static final ForgeConfigSpec.IntValue GEIGER_OFFSET_VERTICAL;
    public static final ForgeConfigSpec.IntValue INFO_OFFSET_HORIZONTAL;
    public static final ForgeConfigSpec.IntValue INFO_OFFSET_VERTICAL;
    public static final ForgeConfigSpec.IntValue INFO_POSITION;
    public static final ForgeConfigSpec.IntValue TOOL_HUD_INDICATOR_X;
    public static final ForgeConfigSpec.IntValue TOOL_HUD_INDICATOR_Y;
    public static final ForgeConfigSpec.IntValue JETPACK_HUD_OFFSET_HORIZONTAL;
    public static final ForgeConfigSpec.IntValue JETPACK_HUD_OFFSET_VERTICAL;
    public static final ForgeConfigSpec.BooleanValue JETPACK_HUD_MIRROR_HORIZONTALLY;
    public static final ForgeConfigSpec.BooleanValue JETPACK_HUD_MIRROR_VERTICALLY;
    public static final ForgeConfigSpec.DoubleValue JETPACK_HUD_SCALE;
    public static final ForgeConfigSpec.BooleanValue NUKE_HUD_FLASH;
    public static final ForgeConfigSpec.BooleanValue NUKE_HUD_SHAKE;
    public static final ForgeConfigSpec.BooleanValue ENABLE_CROSSHAIRS;
    public static final ForgeConfigSpec.BooleanValue LEGACY_LOOK_OVERLAY;
    public static final ForgeConfigSpec.BooleanValue SHOW_BLOCK_STATE_OVERLAY;
    public static final ForgeConfigSpec.DoubleValue GUN_ANIMATION_SPEED;
    public static final ForgeConfigSpec.BooleanValue LEGACY_GUN_ANIMATIONS;
    public static final ForgeConfigSpec.BooleanValue GUN_MODEL_FOV;
    public static final ForgeConfigSpec.BooleanValue GUN_VISUAL_RECOIL;
    public static final ForgeConfigSpec.BooleanValue NUKE_WARP_SHOCKWAVE;
    public static final ForgeConfigSpec.DoubleValue NUKE_WARP_SHOCKWAVE_INTENSITY;
    public static final ForgeConfigSpec.IntValue NUKE_WARP_SHOCKWAVE_MESH_SEGMENTS;
    public static final ForgeConfigSpec.BooleanValue DEBUG_NUKE_WARP_SHOCKWAVE_WIREFRAME;
    public static final ForgeConfigSpec.BooleanValue COOLING_TOWER_PARTICLES;
    public static final ForgeConfigSpec.BooleanValue ENABLE_SKYBOXES;
    public static final ForgeConfigSpec.IntValue RENDER_MODEL_UPDATE_DISTANCE;
    public static final ForgeConfigSpec.IntValue RENDER_MODEL_STATIC_RENDER_DISTANCE;
    public static final ForgeConfigSpec.BooleanValue RENDER_USE_SLICED_LIGHT;
    public static final ForgeConfigSpec.BooleanValue RENDER_CHUNK_BAKED_MACHINE_STATICS;
    public static final ForgeConfigSpec.BooleanValue RENDER_SAFE_OBJ_STATIC_BATCHING;
    public static final ForgeConfigSpec.BooleanValue RENDER_EXPERIMENTAL_GPU_BACKEND;
    public static final ForgeConfigSpec.BooleanValue RENDER_EXPERIMENTAL_INSTANCING;
    public static final ForgeConfigSpec.BooleanValue RENDER_INSTANCE_VBO_ORPHAN_BEFORE_UPLOAD;
    public static final ForgeConfigSpec.IntValue RENDER_MAX_INSTANCED_INSTANCES_PER_DRAW;
    public static final ForgeConfigSpec.BooleanValue RENDER_EXPERIMENTAL_MDI;
    public static final ForgeConfigSpec.BooleanValue RENDER_EXPERIMENTAL_OCCLUSION_CULLING;
    public static final ForgeConfigSpec.BooleanValue RENDER_EXPERIMENTAL_IRIS_EXTENDED_SHADER_PATH;
    public static final ForgeConfigSpec.BooleanValue RENDER_DISABLE_GPU_BACKEND_WITH_SHADERS;
    public static final ForgeConfigSpec.BooleanValue RENDER_BACKEND_DIAGNOSTICS;
    public static final ForgeConfigSpec.BooleanValue RENDER_MDI_DEBUG_LOG_DISPATCH;
    public static final ForgeConfigSpec.BooleanValue RENDER_MDI_VERBOSE_SUBDRAWS;
    public static final ForgeConfigSpec.BooleanValue RENDER_CABLE_HANG;
    public static final ForgeConfigSpec.BooleanValue RENDER_REEDS;
    public static final ForgeConfigSpec.IntValue RENDER_HELIOSTAT_BEAM_LIMIT;
    public static final ForgeConfigSpec.BooleanValue RENDER_REBAR_SIMPLE;
    public static final ForgeConfigSpec.IntValue RENDER_REBAR_LIMIT;
    public static final ForgeConfigSpec.BooleanValue ITEM_TOOLTIP_SHOW_TAGS;
    public static final ForgeConfigSpec.BooleanValue ITEM_TOOLTIP_SHOW_CUSTOM_NUKE;
    public static final ForgeConfigSpec.BooleanValue NEI_HIDE_SECRETS;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();

        builder.push("hud");
        GEIGER_OFFSET_HORIZONTAL = builder
                .comment("Legacy ClientConfig.GEIGER_OFFSET_HORIZONTAL: shifts the Geiger counter HUD to the right.")
                .defineInRange("geigerOffsetHorizontal", 0, -10000, 10000);
        GEIGER_OFFSET_VERTICAL = builder
                .comment("Legacy ClientConfig.GEIGER_OFFSET_VERTICAL: shifts the Geiger counter HUD upward.")
                .defineInRange("geigerOffsetVertical", 0, -10000, 10000);
        INFO_OFFSET_HORIZONTAL = builder
                .comment("Legacy ClientConfig.INFO_OFFSET_HORIZONTAL: shifts the client inform message overlay horizontally.")
                .defineInRange("infoOffsetHorizontal", 0, -10000, 10000);
        INFO_OFFSET_VERTICAL = builder
                .comment("Legacy ClientConfig.INFO_OFFSET_VERTICAL: shifts the client inform message overlay vertically.")
                .defineInRange("infoOffsetVertical", 0, -10000, 10000);
        INFO_POSITION = builder
                .comment("Legacy ClientConfig.INFO_POSITION: 0=upper left, 1=upper right, 2=right of crosshair, 3=left of crosshair.")
                .defineInRange("infoPosition", 0, 0, 3);
        TOOL_HUD_INDICATOR_X = builder
                .comment("Legacy ClientConfig.TOOL_HUD_INDICATOR_X: shifts the active tool area ability HUD icon horizontally.")
                .defineInRange("toolHudIndicatorX", 0, -10000, 10000);
        TOOL_HUD_INDICATOR_Y = builder
                .comment("Legacy ClientConfig.TOOL_HUD_INDICATOR_Y: shifts the active tool area ability HUD icon vertically.")
                .defineInRange("toolHudIndicatorY", 0, -10000, 10000);
        JETPACK_HUD_OFFSET_HORIZONTAL = builder
                .comment("Modular jetpack HUD distance from the horizontal anchor, in scaled pixels.")
                .defineInRange("jetpackHudOffsetHorizontal", 5, -10000, 10000);
        JETPACK_HUD_OFFSET_VERTICAL = builder
                .comment("Modular jetpack HUD distance from the vertical anchor, in scaled pixels.")
                .defineInRange("jetpackHudOffsetVertical", 5, -10000, 10000);
        JETPACK_HUD_MIRROR_HORIZONTALLY = builder
                .comment("Anchor the modular jetpack HUD to the right edge.")
                .define("jetpackHudMirrorHorizontally", true);
        JETPACK_HUD_MIRROR_VERTICALLY = builder
                .comment("Anchor the modular jetpack HUD to the bottom edge.")
                .define("jetpackHudMirrorVertically", true);
        JETPACK_HUD_SCALE = builder
                .comment("Modular jetpack HUD scale.")
                .defineInRange("jetpackHudScale", 0.75D, 0.01D, 10.0D);
        NUKE_HUD_FLASH = builder
                .comment("Legacy ClientConfig.NUKE_HUD_FLASH: enables the white nuclear explosion HUD flash.")
                .define("nukeHudFlash", true);
        NUKE_HUD_SHAKE = builder
                .comment("Legacy ClientConfig.NUKE_HUD_SHAKE: enables the nuclear explosion HUD shake.")
                .define("nukeHudShake", true);
        ENABLE_CROSSHAIRS = builder
                .comment("Legacy GeneralConfig 1.22_enableCrosshairs: shows custom HBM crosshairs when an NTM gun is held.")
                .define("enableCrosshairs", true);
        LEGACY_LOOK_OVERLAY = builder
                .comment("Legacy ClientConfig.DODD_RBMK_DIAGNOSTIC: enables crosshair look overlays for migrated blocks, items, and entities.")
                .define("legacyLookOverlay", true);
        SHOW_BLOCK_STATE_OVERLAY = builder
                .comment("Modernized ClientConfig.SHOW_BLOCK_META_OVERLAY: shows registry id and BlockState properties for the block under the crosshair.")
                .define("showBlockStateOverlay", false);
        HudPanel.define(builder);
        builder.pop();

        builder.push("animations");
        GUN_ANIMATION_SPEED = builder
                .comment("Legacy ClientConfig.GUN_ANIMATION_SPEED: divides legacy item/gun animation keyframe durations. Values above 1 play faster.")
                .defineInRange("gunAnimationSpeed", 1.0D, 0.001D, 100.0D);
        LEGACY_GUN_ANIMATIONS = builder
                .comment("Legacy ClientConfig.GUN_ANIMS_LEGACY: use the original simple Sedna animation rails instead of authored per-weapon JSON animations.")
                .define("legacyGunAnimations", false);
        GUN_MODEL_FOV = builder
                .comment("Legacy ClientConfig.GUN_MODEL_FOV: selects the first-person gun model projection; it does not disable the legacy world-FOV aiming curves.")
                .define("gunModelFov", false);
        GUN_VISUAL_RECOIL = builder
                .comment("Legacy ClientConfig.GUN_VISUAL_RECOIL: applies source-backed Sedna camera recoil on CYCLE.")
                .define("gunVisualRecoil", true);
        builder.pop();

        builder.push("effects");
        NUKE_WARP_SHOCKWAVE = builder
                .comment("Enables the warp_world shader shockwave that follows nuclear shock fronts.")
                .define("nukeWarpShockwave", true);
        NUKE_WARP_SHOCKWAVE_INTENSITY = builder
                .comment("Multiplier for the warp_world nuclear shockwave distortion intensity.")
                .defineInRange("nukeWarpShockwaveIntensity", 1.75D, 0.0D, 8.0D);
        NUKE_WARP_SHOCKWAVE_MESH_SEGMENTS = builder
                .comment("Horizontal sphere segments used by the warp_world nuclear shockwave mesh.")
                .defineInRange("nukeWarpShockwaveMeshSegments", 48, 12, 96);
        DEBUG_NUKE_WARP_SHOCKWAVE_WIREFRAME = builder
                .comment("Debug only: renders a visible wireframe over the nuclear warp shockwave to verify the API/render pass is firing.")
                .define("debugNukeWarpShockwaveWireframe", false);
        COOLING_TOWER_PARTICLES = builder
                .comment("Legacy ClientConfig.COOLING_TOWER_PARTICLES: enables steam plume particles for active cooling towers.")
                .define("coolingTowerParticles", true);
        builder.pop();

        builder.push("rendering");
        ENABLE_SKYBOXES = builder
                .comment("Legacy GeneralConfig 1.31_enableSkyboxes: show the NTM skybox effects in the Overworld.")
                .define("enableSkyboxes", true);
        RENDER_MODEL_UPDATE_DISTANCE = builder
                .comment("Modernized render pipeline: fixed 512-block culling distance (32 chunks) for animated/dynamic OBJ machine model parts.")
                .defineInRange("modelUpdateDistance", 32, 32, 32);
        RENDER_MODEL_STATIC_RENDER_DISTANCE = builder
                .comment("Modernized render pipeline: fixed 512-block model culling distance (32 chunks).")
                .defineInRange("modelStaticRenderDistance", 32, 32, 32);
        RENDER_USE_SLICED_LIGHT = builder
                .comment("Modernized render pipeline: use 2x4x2 sliced light probes for instanced OBJ lighting. Default false matches Modernized; enable only for tall machines that visibly need it.")
                .define("useSlicedLight", false);
        RENDER_CHUNK_BAKED_MACHINE_STATICS = builder
                .comment("Enables experimental Forge chunk-mesh baked static parts for ordinary OBJ machines. Default true preserves full-machine visuals while the BER-only path remains a manual diagnostic switch.")
                .define("chunkBakedMachineStatics", true);
        RENDER_SAFE_OBJ_STATIC_BATCHING = builder
                .comment("Enables the source-backed safe OBJ GPU mesh cache and ordinary static OBJ instancing for world renderers without shader packs. Disable this if packaged-jar validation finds rendering regressions.")
                .define("safeObjStaticBatching", true);
        RENDER_EXPERIMENTAL_GPU_BACKEND = builder
                .comment("Enables the OBJ GPU backend by default. CPU fallback protects contexts where GPU execution cannot proceed safely.")
                .define("experimentalGpuBackend", true);
        RENDER_EXPERIMENTAL_INSTANCING = builder
                .comment("Modernized render pipeline: explicitly requests the OBJ GPU backend and static OBJ part hardware instancing outside the safe no-shader route. The default safe route can enable ordinary instancing through safeObjStaticBatching.")
                .define("experimentalInstancing", false);
        RENDER_INSTANCE_VBO_ORPHAN_BEFORE_UPLOAD = builder
                .comment("Modernized render pipeline: orphan the OBJ instancing instance VBO before uploading per-frame instance data to avoid driver stalls.")
                .define("instanceVboOrphanBeforeUpload", true);
        RENDER_MAX_INSTANCED_INSTANCES_PER_DRAW = builder
                .comment("Modernized render pipeline: maximum OBJ instances uploaded per ordinary instanced draw slice. Higher values reduce draw slices in large machine fields at the cost of larger transient instance uploads.")
                .defineInRange("maxInstancedInstancesPerDraw", 4096, 256, 16384);
        RENDER_EXPERIMENTAL_MDI = builder
                .comment("Modernized render pipeline: enables multi-draw indirect batching for eligible instanced OBJ parts when the GPU supports it; falls back to ordinary instancing if unavailable.")
                .define("experimentalMdi", true);
        RENDER_EXPERIMENTAL_OCCLUSION_CULLING = builder
                .comment("Modernized render pipeline: enables experimental ray-cache occlusion culling for eligible visible machine block entity renderers.")
                .define("experimentalOcclusionCulling", false);
        RENDER_EXPERIMENTAL_IRIS_EXTENDED_SHADER_PATH = builder
                .comment("Uses the Iris/Oculus ExtendedShader GPU companion for OBJ models while shader packs are active.")
                .define("experimentalIrisExtendedShaderPath", true);
        RENDER_DISABLE_GPU_BACKEND_WITH_SHADERS = builder
                .comment("Disables vanilla-unsafe experimental GPU/instancing paths while Iris/Oculus shader packs are active; the explicit experimental Iris/Oculus companion path can still be used when enabled.")
                .define("disableGpuBackendWithShaders", true);
        RENDER_BACKEND_DIAGNOSTICS = builder
                .comment("Logs low-frequency Modernized-style OBJ render backend diagnostics for packaged-jar instancing/MDI/Iris validation.")
                .define("renderBackendDiagnostics", false);
        RENDER_MDI_DEBUG_LOG_DISPATCH = builder
                .comment("Modernized render pipeline: logs each successful OBJ MDI dispatch summary for packaged-jar MDI validation.")
                .define("mdiDebugLogDispatch", false);
        RENDER_MDI_VERBOSE_SUBDRAWS = builder
                .comment("Modernized render pipeline: logs every OBJ MDI sub-draw at info level when dispatch diagnostics are needed.")
                .define("mdiVerboseSubdraws", false);
        RENDER_CABLE_HANG = builder
                .comment("Legacy ClientConfig.RENDER_CABLE_HANG: renders pylon wires as the source-backed sagging cable curve instead of straight segments.")
                .define("renderCableHang", true);
        RENDER_REEDS = builder
                .comment("Legacy ClientConfig.RENDER_REEDS: renders the full source-backed underwater reeds stack instead of only its top layer.")
                .define("renderReeds", true);
        RENDER_HELIOSTAT_BEAM_LIMIT = builder
                .comment("Legacy ClientConfig.RENDER_HELIOSTAT_BEAM_LIMIT: maximum solar-mirror beams rendered by one solar boiler; 0 disables the visual beams.")
                .defineInRange("heliostatBeamLimit", 250, 0, Integer.MAX_VALUE);
        RENDER_REBAR_SIMPLE = builder
                .comment("Legacy ClientConfig.RENDER_REBAR_SIMPLE: renders three center bars instead of the default twelve-bar rebar lattice.")
                .define("renderRebarSimple", false);
        RENDER_REBAR_LIMIT = builder
                .comment("Legacy ClientConfig.RENDER_REBAR_LIMIT: maximum partially concrete-filled rebar overlays rendered per frame; 0 disables only the fill overlay.")
                .defineInRange("rebarRenderLimit", 250, 0, Integer.MAX_VALUE);
        builder.pop();

        builder.push("tooltips");
        ITEM_TOOLTIP_SHOW_TAGS = builder
                .comment("Legacy ClientConfig.ITEM_TOOLTIP_SHOW_OREDICT: shows modern item tags in advanced item tooltips.")
                .define("showItemTags", true);
        ITEM_TOOLTIP_SHOW_CUSTOM_NUKE = builder
                .comment("Legacy ClientConfig.ITEM_TOOLTIP_SHOW_CUSTOM_NUKE: shows custom nuke stage contribution lines for items used by the custom nuke.")
                .define("showCustomNukeTooltips", true);
        builder.pop();

        builder.push("jei");
        NEI_HIDE_SECRETS = builder
                .comment("Legacy ClientConfig.NEI_HIDE_SECRETS: hides secret machine recipes and secret JEI ingredients.")
                .define("hideSecretRecipes", true);
        builder.pop();

        SPEC = builder.build();
    }

    public static void saveHudPositions(Map<HudPanel, HudPosition> changes) {
        if (!SPEC.isLoaded()) return;
        boolean changed = false;
        for (var change : changes.entrySet()) {
            changed |= change.getKey().set(change.getValue());
        }
        if (changed) SPEC.save();
    }

    public static double legacyGunAnimationTimeMultiplier() {
        return 1.0D / legacyGunAnimationSpeed();
    }

    public static double legacyGunAnimationSpeed() {
        return Math.max(0.001D, GUN_ANIMATION_SPEED == null ? 1.0D : GUN_ANIMATION_SPEED.get());
    }

    public static boolean legacyGunAnimations() {
        return booleanValue(LEGACY_GUN_ANIMATIONS, false);
    }

    public static boolean gunModelFov() {
        return booleanValue(GUN_MODEL_FOV, false);
    }

    public static boolean visualRecoil() {
        return booleanValue(GUN_VISUAL_RECOIL, true);
    }

    public static int infoPosition() {
        return INFO_POSITION == null ? 0 : Math.max(0, Math.min(3, INFO_POSITION.get()));
    }

    public static int geigerOffsetHorizontal() {
        return GEIGER_OFFSET_HORIZONTAL == null ? 0 : GEIGER_OFFSET_HORIZONTAL.get();
    }

    public static int geigerOffsetVertical() {
        return GEIGER_OFFSET_VERTICAL == null ? 0 : GEIGER_OFFSET_VERTICAL.get();
    }

    public static int infoOffsetHorizontal() {
        return INFO_OFFSET_HORIZONTAL == null ? 0 : INFO_OFFSET_HORIZONTAL.get();
    }

    public static int infoOffsetVertical() {
        return INFO_OFFSET_VERTICAL == null ? 0 : INFO_OFFSET_VERTICAL.get();
    }

    public static int toolHudIndicatorX() {
        return TOOL_HUD_INDICATOR_X == null ? 0 : TOOL_HUD_INDICATOR_X.get();
    }

    public static int toolHudIndicatorY() {
        return TOOL_HUD_INDICATOR_Y == null ? 0 : TOOL_HUD_INDICATOR_Y.get();
    }

    public static boolean coolingTowerParticles() {
        return COOLING_TOWER_PARTICLES == null || COOLING_TOWER_PARTICLES.get();
    }

    public static boolean skyboxesEnabled() {
        return booleanValue(ENABLE_SKYBOXES, true);
    }

    public static int modelStaticRenderDistanceChunks() {
        return fixedModelRenderDistanceChunks(RENDER_MODEL_STATIC_RENDER_DISTANCE);
    }

    public static int modelStaticRenderDistanceBlocks() {
        return modelStaticRenderDistanceChunks() * 16;
    }

    public static boolean useSlicedLight() {
        return booleanValue(RENDER_USE_SLICED_LIGHT, false);
    }

    public static boolean chunkBakedMachineStatics() {
        return booleanValue(RENDER_CHUNK_BAKED_MACHINE_STATICS, true);
    }

    public static int modelUpdateDistanceChunks() {
        return fixedModelRenderDistanceChunks(RENDER_MODEL_UPDATE_DISTANCE);
    }

    public static int modelUpdateDistanceBlocks() {
        return modelUpdateDistanceChunks() * 16;
    }

    public static boolean safeObjStaticBatching() {
        return booleanValue(RENDER_SAFE_OBJ_STATIC_BATCHING, true);
    }

    public static boolean experimentalGpuBackend() {
        return booleanValue(RENDER_EXPERIMENTAL_GPU_BACKEND, true);
    }

    public static boolean experimentalInstancing() {
        return booleanValue(RENDER_EXPERIMENTAL_INSTANCING, false);
    }

    public static boolean instanceVboOrphanBeforeUpload() {
        return booleanValue(RENDER_INSTANCE_VBO_ORPHAN_BEFORE_UPLOAD, true);
    }

    public static int maxInstancedInstancesPerDraw() {
        return Math.max(256, Math.min(16384, intValue(RENDER_MAX_INSTANCED_INSTANCES_PER_DRAW, 4096)));
    }

    public static boolean experimentalMdi() {
        return booleanValue(RENDER_EXPERIMENTAL_MDI, true);
    }

    public static boolean experimentalOcclusionCulling() {
        return booleanValue(RENDER_EXPERIMENTAL_OCCLUSION_CULLING, false);
    }

    public static boolean experimentalIrisExtendedShaderPath() {
        return booleanValue(RENDER_EXPERIMENTAL_IRIS_EXTENDED_SHADER_PATH, true);
    }

    public static boolean disableGpuBackendWithShaders() {
        return booleanValue(RENDER_DISABLE_GPU_BACKEND_WITH_SHADERS, true);
    }

    public static boolean renderBackendDiagnostics() {
        return booleanValue(RENDER_BACKEND_DIAGNOSTICS, false);
    }

    public static boolean mdiDebugLogDispatch() {
        return booleanValue(RENDER_MDI_DEBUG_LOG_DISPATCH, false);
    }

    public static boolean mdiVerboseSubdraws() {
        return booleanValue(RENDER_MDI_VERBOSE_SUBDRAWS, false);
    }

    public static boolean renderCableHang() {
        return booleanValue(RENDER_CABLE_HANG, true);
    }

    public static boolean renderReeds() {
        return booleanValue(RENDER_REEDS, true);
    }

    public static int renderHeliostatBeamLimit() {
        return Math.max(0, intValue(RENDER_HELIOSTAT_BEAM_LIMIT, 250));
    }

    public static boolean renderRebarSimple() {
        return booleanValue(RENDER_REBAR_SIMPLE, false);
    }

    public static int renderRebarLimit() {
        return Math.max(0, intValue(RENDER_REBAR_LIMIT, 250));
    }

    public static boolean nukeHudFlash() {
        return NUKE_HUD_FLASH == null || NUKE_HUD_FLASH.get();
    }

    public static boolean nukeHudShake() {
        return NUKE_HUD_SHAKE == null || NUKE_HUD_SHAKE.get();
    }

    public static boolean customCrosshairsEnabled() {
        return booleanValue(ENABLE_CROSSHAIRS, true);
    }

    public static boolean legacyLookOverlay() {
        return LEGACY_LOOK_OVERLAY == null || LEGACY_LOOK_OVERLAY.get();
    }

    public static boolean showBlockStateOverlay() {
        return SHOW_BLOCK_STATE_OVERLAY != null && SHOW_BLOCK_STATE_OVERLAY.get();
    }

    public static boolean nukeWarpShockwaveEnabled() {
        return booleanValue(NUKE_WARP_SHOCKWAVE, true);
    }

    public static float nukeWarpShockwaveIntensity() {
        return (float) doubleValue(NUKE_WARP_SHOCKWAVE_INTENSITY, 1.0D);
    }

    public static int nukeWarpShockwaveMeshSegments() {
        return Math.max(12, Math.min(96, intValue(NUKE_WARP_SHOCKWAVE_MESH_SEGMENTS, 48)));
    }

    public static boolean debugNukeWarpShockwaveWireframe() {
        return booleanValue(DEBUG_NUKE_WARP_SHOCKWAVE_WIREFRAME, false);
    }

    public static boolean customNukeTooltips() {
        return booleanValue(ITEM_TOOLTIP_SHOW_CUSTOM_NUKE, true);
    }

    public static boolean itemTagTooltips() {
        return booleanValue(ITEM_TOOLTIP_SHOW_TAGS, true);
    }

    public static boolean hideSecretJeiRecipes() {
        return booleanValue(NEI_HIDE_SECRETS, true);
    }

    private static boolean booleanValue(ForgeConfigSpec.BooleanValue value, boolean fallback) {
        try {
            return value == null ? fallback : value.get();
        } catch (IllegalStateException ignored) {
            return fallback;
        }
    }

    private static int intValue(ForgeConfigSpec.IntValue value, int fallback) {
        try {
            return value == null ? fallback : value.get();
        } catch (IllegalStateException ignored) {
            return fallback;
        }
    }

    private static double doubleValue(ForgeConfigSpec.DoubleValue value, double fallback) {
        try {
            return value == null ? fallback : value.get();
        } catch (IllegalStateException ignored) {
            return fallback;
        }
    }

    /**
     * The two model-distance entries remain Forge config values so their persisted values are loaded and
     * validated. Their range is intentionally pinned to the project-wide 32 chunk / 512 block contract.
     */
    private static int fixedModelRenderDistanceChunks(ForgeConfigSpec.IntValue value) {
        int fixedDistance = HbmModelRenderDistances.BLOCKS / 16;
        int configuredDistance = intValue(value, fixedDistance);
        return configuredDistance == fixedDistance ? configuredDistance : fixedDistance;
    }

    private HbmClientConfig() {
    }
}
