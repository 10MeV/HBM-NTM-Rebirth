package com.hbm.ntm.client.obj;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.hbm.ntm.client.render.HbmOptimizedRenderShaders;
import com.hbm.ntm.client.render.LegacyFixedFunctionLighting;
import com.hbm.ntm.client.render.HbmRenderFrameFlags;
import com.hbm.ntm.client.render.culling.HbmRenderFrameCulling;
import com.hbm.ntm.client.render.shader.HbmShaderCompatibilityDetector;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import org.lwjgl.opengl.GL11;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public enum LegacyTexturedRenderMode {
    CUTOUT_NO_CULL,
    CUTOUT_DOUBLE_SIDED,
    CUTOUT_REVERSED_CULL,
    CUTOUT_CULL,
    LIGHTMAP_ONLY_CUTOUT_NO_CULL,
    TRANSLUCENT,
    TRANSLUCENT_NO_DEPTH_WRITE,
    TRANSLUCENT_DECAL_NO_DEPTH_WRITE,
    LIGHTMAP_ONLY_TRANSLUCENT_NO_DEPTH_WRITE,
    TRANSLUCENT_DEPTH_WRITE,
    TRANSLUCENT_CULL_DEPTH_WRITE,
    TRANSLUCENT_REVERSED_CULL_DEPTH_WRITE,
    ADDITIVE_NO_DEPTH_WRITE,
    LIGHTMAP_ONLY_ADDITIVE_NO_DEPTH_WRITE,
    LIGHTMAP_ONLY_ADDITIVE_DEPTH_WRITE,
    ADDITIVE_CULL_NO_DEPTH_WRITE,
    ADDITIVE_REVERSED_CULL_NO_DEPTH_WRITE,
    ADDITIVE_DEPTH_WRITE,
    ADDITIVE_CULL_DEPTH_WRITE,
    ADDITIVE_REVERSED_CULL_DEPTH_WRITE,
    GLINT_NO_DEPTH_WRITE,
    GLINT_EQUAL_DEPTH,
    LIGHTMAP_ONLY_GLINT_EQUAL_DEPTH;

    private static final RenderStateShard.TransparencyStateShard NORMAL_ALPHA_TRANSPARENCY =
            new RenderStateShard.TransparencyStateShard("hbm_legacy_textured_alpha_transparency",
                    () -> {
                        RenderSystem.enableBlend();
                        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                                GlStateManager.SourceFactor.ONE,
                                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
                    },
                    () -> {
                        RenderSystem.disableBlend();
                        RenderSystem.defaultBlendFunc();
                    });
    // Fixed-function glBlendFuncSeparate(SRC_ALPHA, ONE_MINUS_SRC_ALPHA, ONE, ZERO).
    private static final RenderStateShard.TransparencyStateShard LEGACY_ALPHA_TRANSPARENCY =
            new RenderStateShard.TransparencyStateShard("hbm_legacy_textured_alpha_replace",
                    () -> {
                        RenderSystem.enableBlend();
                        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
                    },
                    () -> {
                        RenderSystem.disableBlend();
                        RenderSystem.defaultBlendFunc();
                    });
    private static final RenderStateShard.TransparencyStateShard ADDITIVE_TRANSPARENCY =
            new RenderStateShard.TransparencyStateShard("hbm_legacy_textured_additive_transparency",
                    () -> {
                        RenderSystem.enableBlend();
                        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
                    },
                    () -> {
                        RenderSystem.disableBlend();
                        RenderSystem.defaultBlendFunc();
                    });
    private static final RenderStateShard.TransparencyStateShard GLINT_TRANSPARENCY =
            new RenderStateShard.TransparencyStateShard("hbm_legacy_textured_glint_transparency",
                    () -> {
                        RenderSystem.enableBlend();
                        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_COLOR, GlStateManager.DestFactor.ONE);
                    },
                    () -> {
                        RenderSystem.disableBlend();
                        RenderSystem.defaultBlendFunc();
                    });
    private static final RenderStateShard.DepthTestStateShard LEQUAL_DEPTH_TEST =
            new RenderStateShard.DepthTestStateShard("hbm_legacy_lequal_depth_test", 515);
    private static final RenderStateShard.DepthTestStateShard EQUAL_DEPTH_TEST =
            new RenderStateShard.DepthTestStateShard("hbm_legacy_equal_depth_test", 514);
    static final RenderStateShard.LayeringStateShard DECAL_LAYERING = new RenderStateShard.LayeringStateShard(
            "hbm_legacy_decal_offset", () -> {
                RenderSystem.polygonOffset(-1.0F, -10.0F);
                RenderSystem.enablePolygonOffset();
            }, () -> {
                RenderSystem.polygonOffset(0.0F, 0.0F);
                RenderSystem.disablePolygonOffset();
            });
    private static final RenderStateShard.TexturingStateShard FRONT_FACE_CW =
            new RenderStateShard.TexturingStateShard("hbm_legacy_front_face_cw",
                    () -> GL11.glFrontFace(GL11.GL_CW),
                    () -> GL11.glFrontFace(GL11.GL_CCW));
    private static final RenderStateShard.ShaderStateShard BLOCK_LIT_SHADER =
            new RenderStateShard.ShaderStateShard(HbmOptimizedRenderShaders::blockLitStaticShader);
    private static final RenderStateShard.ShaderStateShard ENTITY_CUTOUT_SHADER =
            new RenderStateShard.ShaderStateShard(GameRenderer::getRendertypeEntityCutoutShader);
    private static final RenderStateShard.ShaderStateShard LIGHTMAP_ONLY_SHADER =
            new RenderStateShard.ShaderStateShard(HbmOptimizedRenderShaders::legacyLightmapOnlyCutoutShader);
    private static final RenderStateShard.ShaderStateShard LEGACY_TEXTURED_ADDITIVE_SHADER =
            new RenderStateShard.ShaderStateShard(HbmOptimizedRenderShaders::legacyTexturedAdditiveShader);
    private static final RenderStateShard.ShaderStateShard LIGHTMAP_ONLY_ADDITIVE_SHADER =
            new RenderStateShard.ShaderStateShard(HbmOptimizedRenderShaders::legacyUnlitAdditiveShader);
    private static final RenderStateShard.ShaderStateShard LIGHTMAP_ONLY_ADDITIVE_SMOOTH_SHADER =
            new RenderStateShard.ShaderStateShard(HbmOptimizedRenderShaders::legacyUnlitAdditiveSmoothShader);
    private static final int LEGACY_OBJ_BUFFER_SIZE = 1_048_576;
    private static final Map<Key, RenderType> CACHE = new ConcurrentHashMap<>();

    public RenderType renderType(ResourceLocation texture) {
        return CACHE.computeIfAbsent(new Key(this, texture, VertexFormat.Mode.QUADS, useWorldBlockLitShader(this),
                LegacyFixedFunctionLighting.isActive()), Key::create);
    }

    public RenderType renderType(ResourceLocation texture, VertexFormat.Mode drawMode) {
        if (drawMode == VertexFormat.Mode.QUADS) {
            return renderType(texture);
        }
        return CACHE.computeIfAbsent(new Key(this, texture, drawMode, useWorldBlockLitShader(this),
                LegacyFixedFunctionLighting.isActive()), Key::create);
    }

    public static void clearCachedRenderTypes() {
        CACHE.clear();
    }

    public boolean translucent() {
        return this != CUTOUT_NO_CULL && this != CUTOUT_DOUBLE_SIDED
                && this != CUTOUT_REVERSED_CULL && this != CUTOUT_CULL
                && this != LIGHTMAP_ONLY_CUTOUT_NO_CULL;
    }

    public RenderModeStatePlan statePlan() {
        return switch (this) {
            case CUTOUT_NO_CULL -> new RenderModeStatePlan(false, BlendFunction.NONE, true, DepthTest.LEQUAL,
                    false, true, true, true);
            case CUTOUT_DOUBLE_SIDED -> new RenderModeStatePlan(false, BlendFunction.NONE, true, DepthTest.LEQUAL,
                    false, true, true, true);
            case CUTOUT_REVERSED_CULL -> new RenderModeStatePlan(false, BlendFunction.NONE, true, DepthTest.LEQUAL,
                    false, false, true, true);
            case CUTOUT_CULL -> new RenderModeStatePlan(false, BlendFunction.NONE, true, DepthTest.LEQUAL,
                    false, false, true, true);
            case LIGHTMAP_ONLY_CUTOUT_NO_CULL -> new RenderModeStatePlan(false, BlendFunction.NONE, true,
                    DepthTest.LEQUAL, false, true, true, false);
            case TRANSLUCENT -> new RenderModeStatePlan(true, BlendFunction.NORMAL_ALPHA, true, DepthTest.LEQUAL,
                    true, true, true, true);
            case TRANSLUCENT_NO_DEPTH_WRITE, TRANSLUCENT_DECAL_NO_DEPTH_WRITE -> new RenderModeStatePlan(true, BlendFunction.NORMAL_ALPHA, false, DepthTest.LEQUAL,
                    false, true, true, true);
            case LIGHTMAP_ONLY_TRANSLUCENT_NO_DEPTH_WRITE -> new RenderModeStatePlan(true, BlendFunction.NORMAL_ALPHA,
                    false, DepthTest.LEQUAL, false, true, true, false);
            case TRANSLUCENT_DEPTH_WRITE -> new RenderModeStatePlan(true, BlendFunction.NORMAL_ALPHA, true, DepthTest.LEQUAL,
                    false, true, true, true);
            case TRANSLUCENT_CULL_DEPTH_WRITE -> new RenderModeStatePlan(true, BlendFunction.NORMAL_ALPHA, true, DepthTest.LEQUAL,
                    false, false, true, true);
            case TRANSLUCENT_REVERSED_CULL_DEPTH_WRITE -> new RenderModeStatePlan(true, BlendFunction.NORMAL_ALPHA,
                    true, DepthTest.LEQUAL, false, false, true, true);
            case LIGHTMAP_ONLY_ADDITIVE_NO_DEPTH_WRITE -> new RenderModeStatePlan(true, BlendFunction.ADDITIVE,
                    false, DepthTest.LEQUAL, false, true, true, false);
            case LIGHTMAP_ONLY_ADDITIVE_DEPTH_WRITE -> new RenderModeStatePlan(true, BlendFunction.ADDITIVE,
                    true, DepthTest.LEQUAL, false, true, true, false);
            case ADDITIVE_NO_DEPTH_WRITE -> new RenderModeStatePlan(true, BlendFunction.ADDITIVE, false, DepthTest.LEQUAL,
                    false, true, true, true);
            case ADDITIVE_CULL_NO_DEPTH_WRITE -> new RenderModeStatePlan(true, BlendFunction.ADDITIVE, false, DepthTest.LEQUAL,
                    false, false, true, true);
            case ADDITIVE_REVERSED_CULL_NO_DEPTH_WRITE -> new RenderModeStatePlan(true, BlendFunction.ADDITIVE,
                    false, DepthTest.LEQUAL, false, false, true, true);
            case ADDITIVE_CULL_DEPTH_WRITE, ADDITIVE_REVERSED_CULL_DEPTH_WRITE -> new RenderModeStatePlan(true, BlendFunction.ADDITIVE, true, DepthTest.LEQUAL,
                    false, false, true, true);
            case ADDITIVE_DEPTH_WRITE -> new RenderModeStatePlan(true, BlendFunction.ADDITIVE, true, DepthTest.LEQUAL,
                    false, true, true, true);
            case GLINT_NO_DEPTH_WRITE -> new RenderModeStatePlan(true, BlendFunction.GLINT, false, DepthTest.LEQUAL,
                    false, true, true, true);
            case GLINT_EQUAL_DEPTH, LIGHTMAP_ONLY_GLINT_EQUAL_DEPTH -> new RenderModeStatePlan(true, BlendFunction.GLINT, false, DepthTest.EQUAL,
                    false, true, true, true);
        };
    }

    public LegacyTexturedRenderMode withAlpha(int alpha) {
        return this;
    }

    /** Reapply the material blend after a shared optimized shader applies its opaque program state. */
    public void applyBlendStateAfterShader() {
        switch (this) {
            case LIGHTMAP_ONLY_TRANSLUCENT_NO_DEPTH_WRITE -> LEGACY_ALPHA_TRANSPARENCY.setupRenderState();
            case LIGHTMAP_ONLY_ADDITIVE_NO_DEPTH_WRITE, LIGHTMAP_ONLY_ADDITIVE_DEPTH_WRITE, ADDITIVE_NO_DEPTH_WRITE,
                    ADDITIVE_CULL_NO_DEPTH_WRITE, ADDITIVE_REVERSED_CULL_NO_DEPTH_WRITE,
                    ADDITIVE_DEPTH_WRITE, ADDITIVE_CULL_DEPTH_WRITE, ADDITIVE_REVERSED_CULL_DEPTH_WRITE -> ADDITIVE_TRANSPARENCY.setupRenderState();
            case GLINT_NO_DEPTH_WRITE, GLINT_EQUAL_DEPTH, LIGHTMAP_ONLY_GLINT_EQUAL_DEPTH -> GLINT_TRANSPARENCY.setupRenderState();
            case TRANSLUCENT, TRANSLUCENT_NO_DEPTH_WRITE, TRANSLUCENT_DECAL_NO_DEPTH_WRITE, TRANSLUCENT_DEPTH_WRITE,
                    TRANSLUCENT_CULL_DEPTH_WRITE, TRANSLUCENT_REVERSED_CULL_DEPTH_WRITE ->
                    NORMAL_ALPHA_TRANSPARENCY.setupRenderState();
            default -> RenderSystem.disableBlend();
        }
    }

    private static RenderType createCustom(String name, ResourceLocation texture,
            RenderStateShard.TransparencyStateShard transparency, boolean depthWrite) {
        return createCustom(name, texture, transparency, depthWrite, LEQUAL_DEPTH_TEST, false, VertexFormat.Mode.QUADS,
                false);
    }

    private static RenderType createCustom(String name, ResourceLocation texture,
            RenderStateShard.TransparencyStateShard transparency, boolean depthWrite,
            RenderStateShard.DepthTestStateShard depthTest) {
        return createCustom(name, texture, transparency, depthWrite, depthTest, false, VertexFormat.Mode.QUADS,
                false);
    }

    private static RenderType createCustom(String name, ResourceLocation texture,
            RenderStateShard.TransparencyStateShard transparency, boolean depthWrite,
            RenderStateShard.DepthTestStateShard depthTest, boolean cull, VertexFormat.Mode drawMode,
            boolean blockLitShader) {
        return createCustom(name, texture, transparency, depthWrite, depthTest, cull, false, drawMode,
                blockLitShader);
    }

    private static RenderType createCustom(String name, ResourceLocation texture,
            RenderStateShard.TransparencyStateShard transparency, boolean depthWrite,
            RenderStateShard.DepthTestStateShard depthTest, boolean cull, boolean reversedFrontFace,
            VertexFormat.Mode drawMode, boolean blockLitShader) {
        return createCustom(name, texture, transparency, depthWrite, depthTest, cull, reversedFrontFace,
                drawMode, blockLitShader, false);
    }

    private static RenderType createCustom(String name, ResourceLocation texture,
            RenderStateShard.TransparencyStateShard transparency, boolean depthWrite,
            RenderStateShard.DepthTestStateShard depthTest, boolean cull, boolean reversedFrontFace,
            VertexFormat.Mode drawMode, boolean blockLitShader, boolean lightmapOnly) {
        RenderType.CompositeState.CompositeStateBuilder builder = RenderType.CompositeState.builder()
                        .setShaderState(transparency == LEGACY_ALPHA_TRANSPARENCY
                                ? new RenderStateShard.ShaderStateShard(HbmOptimizedRenderShaders::legacyUnlitTranslucentShader)
                                : lightmapOnly ? glintTransparency(transparency)
                                ? LIGHTMAP_ONLY_SHADER : depthWrite ? LIGHTMAP_ONLY_ADDITIVE_SMOOTH_SHADER
                                : LIGHTMAP_ONLY_ADDITIVE_SHADER : additiveTransparency(transparency)
                                ? LEGACY_TEXTURED_ADDITIVE_SHADER
                                : !blockLitShader || glintTransparency(transparency)
                                        ? new RenderStateShard.ShaderStateShard(
                                                GameRenderer::getRendertypeEntityTranslucentShader)
                                        : BLOCK_LIT_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                        .setTransparencyState(transparency)
                        .setDepthTestState(depthTest)
                        .setCullState(new RenderStateShard.CullStateShard(cull))
                        .setLightmapState(new RenderStateShard.LightmapStateShard(true))
                        .setOverlayState(new RenderStateShard.OverlayStateShard(true))
                        .setWriteMaskState(new RenderStateShard.WriteMaskStateShard(true, depthWrite));
        if (reversedFrontFace) {
            builder.setTexturingState(FRONT_FACE_CW);
        }
        return RenderType.create(name, DefaultVertexFormat.NEW_ENTITY, drawMode, LEGACY_OBJ_BUFFER_SIZE,
                false, transparency != LEGACY_ALPHA_TRANSPARENCY && !(lightmapOnly && depthWrite),
                builder.createCompositeState(false));
    }

    private static RenderType createCutout(String name, ResourceLocation texture, boolean cull,
            boolean reversedFrontFace, VertexFormat.Mode drawMode, RenderStateShard.ShaderStateShard shader) {
        RenderType.CompositeState.CompositeStateBuilder builder = RenderType.CompositeState.builder()
                .setShaderState(shader)
                .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                .setDepthTestState(LEQUAL_DEPTH_TEST)
                .setCullState(new RenderStateShard.CullStateShard(cull))
                .setLightmapState(new RenderStateShard.LightmapStateShard(true))
                .setOverlayState(new RenderStateShard.OverlayStateShard(true))
                .setWriteMaskState(new RenderStateShard.WriteMaskStateShard(true, true));
        if (reversedFrontFace) {
            builder.setTexturingState(FRONT_FACE_CW);
        }
        return RenderType.create(name, DefaultVertexFormat.NEW_ENTITY, drawMode, LEGACY_OBJ_BUFFER_SIZE,
                true, false, builder.createCompositeState(false));
    }

    // Terrain crosses supply both windings with different U coordinates. Keep their original
    // shaders, but only let the camera-facing copy of each plane write color and depth.
    static RenderType crossedSquareAtlas(boolean lightmapOnly) {
        return lightmapOnly ? CrossAtlas.LIGHTMAP_ONLY : CUTOUT_CULL.renderType(InventoryMenu.BLOCK_ATLAS);
    }

    private static final class CrossAtlas {
        private static final RenderType LIGHTMAP_ONLY = createCutout("hbm_legacy_cross_lightmap_only",
                InventoryMenu.BLOCK_ATLAS, true, false, VertexFormat.Mode.QUADS, LIGHTMAP_ONLY_SHADER);
    }

    private static boolean glintTransparency(RenderStateShard.TransparencyStateShard transparency) {
        return transparency == GLINT_TRANSPARENCY;
    }

    private static boolean additiveTransparency(RenderStateShard.TransparencyStateShard transparency) {
        return transparency == ADDITIVE_TRANSPARENCY;
    }

    private static boolean useWorldBlockLitShader(LegacyTexturedRenderMode mode) {
        HbmRenderFrameFlags.Snapshot flags = HbmRenderFrameFlags.current();
        return worldBlockLitEligible(mode) && HbmOptimizedRenderShaders.blockLitStaticShader() != null
                && HbmRenderFrameCulling.inMachineRendererScope()
                && !flags.shaderPackDetected()
                && !flags.shaderShadowPass()
                // Shadow BERs can run before the ordinary Forge frame snapshot.
                && (flags.frameGeneration() != 0L
                || (!HbmShaderCompatibilityDetector.isExternalShaderActive()
                && !HbmShaderCompatibilityDetector.isRenderingShadowPass()));
    }

    private static boolean worldBlockLitEligible(LegacyTexturedRenderMode mode) {
        return mode == CUTOUT_NO_CULL
                || mode == CUTOUT_DOUBLE_SIDED
                || mode == CUTOUT_REVERSED_CULL
                || mode == CUTOUT_CULL;
    }

    private record Key(LegacyTexturedRenderMode mode, ResourceLocation texture, VertexFormat.Mode drawMode,
                       boolean blockLitShader, boolean fixedFunctionColor) {
        private RenderType create() {
            String name = "hbm_legacy_textured_" + mode.name().toLowerCase() + "_" + texture.toString()
                    .replace(':', '_').replace('/', '_').replace('.', '_') + "_" + drawMode.name().toLowerCase()
                    + (fixedFunctionColor ? "_fixed_color" : blockLitShader ? "_block_lit" : "_entity_lit");
            var cutoutShader = fixedFunctionColor ? LIGHTMAP_ONLY_SHADER
                    : blockLitShader ? BLOCK_LIT_SHADER : ENTITY_CUTOUT_SHADER;
            return switch (mode) {
                case CUTOUT_NO_CULL -> createCutout(name, texture, false, false, drawMode,
                        cutoutShader);
                case CUTOUT_DOUBLE_SIDED -> createCutout(name, texture, false, false, drawMode,
                        cutoutShader);
                case CUTOUT_REVERSED_CULL -> createCutout(name, texture, true, true, drawMode,
                        cutoutShader);
                case CUTOUT_CULL -> createCutout(name, texture, true, false, drawMode,
                        cutoutShader);
                case LIGHTMAP_ONLY_CUTOUT_NO_CULL -> createCutout(name, texture, false, false, drawMode,
                        LIGHTMAP_ONLY_SHADER);
                case TRANSLUCENT -> createCustom(name, texture, NORMAL_ALPHA_TRANSPARENCY, true, LEQUAL_DEPTH_TEST, false, drawMode, blockLitShader);
                case TRANSLUCENT_NO_DEPTH_WRITE -> createCustom(name, texture, NORMAL_ALPHA_TRANSPARENCY, false, LEQUAL_DEPTH_TEST, false, drawMode, blockLitShader);
                case TRANSLUCENT_DECAL_NO_DEPTH_WRITE -> RenderType.create(name, DefaultVertexFormat.NEW_ENTITY,
                        drawMode, LEGACY_OBJ_BUFFER_SIZE, false, false, RenderType.CompositeState.builder()
                                .setShaderState(new RenderStateShard.ShaderStateShard(
                                        GameRenderer::getRendertypeEntityTranslucentShader))
                                .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                                .setTransparencyState(NORMAL_ALPHA_TRANSPARENCY)
                                .setDepthTestState(LEQUAL_DEPTH_TEST)
                                .setCullState(new RenderStateShard.CullStateShard(false))
                                .setLightmapState(new RenderStateShard.LightmapStateShard(true))
                                .setOverlayState(new RenderStateShard.OverlayStateShard(true))
                                .setWriteMaskState(new RenderStateShard.WriteMaskStateShard(true, false))
                                .setLayeringState(DECAL_LAYERING).createCompositeState(false));
                case LIGHTMAP_ONLY_TRANSLUCENT_NO_DEPTH_WRITE -> createCustom(name, texture, LEGACY_ALPHA_TRANSPARENCY,
                        false, LEQUAL_DEPTH_TEST, false, drawMode, false);
                case TRANSLUCENT_DEPTH_WRITE -> createCustom(name, texture, NORMAL_ALPHA_TRANSPARENCY, true, LEQUAL_DEPTH_TEST, false, drawMode, blockLitShader);
                case TRANSLUCENT_CULL_DEPTH_WRITE -> createCustom(name, texture, NORMAL_ALPHA_TRANSPARENCY, true, LEQUAL_DEPTH_TEST, true, drawMode, blockLitShader);
                case TRANSLUCENT_REVERSED_CULL_DEPTH_WRITE -> createCustom(name, texture,
                        NORMAL_ALPHA_TRANSPARENCY, true, LEQUAL_DEPTH_TEST, true, true, drawMode, blockLitShader);
                case LIGHTMAP_ONLY_ADDITIVE_NO_DEPTH_WRITE -> createCustom(name, texture, ADDITIVE_TRANSPARENCY,
                        false, LEQUAL_DEPTH_TEST, false, false, drawMode, false, true);
                case LIGHTMAP_ONLY_ADDITIVE_DEPTH_WRITE -> createCustom(name, texture, ADDITIVE_TRANSPARENCY,
                        true, LEQUAL_DEPTH_TEST, false, false, drawMode, false, true);
                case ADDITIVE_NO_DEPTH_WRITE -> createCustom(name, texture, ADDITIVE_TRANSPARENCY, false, LEQUAL_DEPTH_TEST, false, drawMode, blockLitShader);
                case ADDITIVE_CULL_NO_DEPTH_WRITE -> createCustom(name, texture, ADDITIVE_TRANSPARENCY, false, LEQUAL_DEPTH_TEST, true, drawMode, blockLitShader);
                case ADDITIVE_REVERSED_CULL_NO_DEPTH_WRITE -> createCustom(name, texture, ADDITIVE_TRANSPARENCY,
                        false, LEQUAL_DEPTH_TEST, true, true, drawMode, blockLitShader);
                case ADDITIVE_DEPTH_WRITE -> createCustom(name, texture, ADDITIVE_TRANSPARENCY, true, LEQUAL_DEPTH_TEST, false, drawMode, blockLitShader);
                case ADDITIVE_CULL_DEPTH_WRITE -> createCustom(name, texture, ADDITIVE_TRANSPARENCY, true, LEQUAL_DEPTH_TEST, true, drawMode, blockLitShader);
                case ADDITIVE_REVERSED_CULL_DEPTH_WRITE -> createCustom(name, texture, ADDITIVE_TRANSPARENCY,
                        true, LEQUAL_DEPTH_TEST, true, true, drawMode, blockLitShader);
                case GLINT_NO_DEPTH_WRITE -> createCustom(name, texture, GLINT_TRANSPARENCY, false, LEQUAL_DEPTH_TEST, false, drawMode, false);
                case GLINT_EQUAL_DEPTH -> createCustom(name, texture, GLINT_TRANSPARENCY, false, EQUAL_DEPTH_TEST, false, drawMode, false);
                case LIGHTMAP_ONLY_GLINT_EQUAL_DEPTH -> createCustom(name, texture, GLINT_TRANSPARENCY,
                        false, EQUAL_DEPTH_TEST, false, false, drawMode, false, true);
            };
        }
    }

    public enum BlendFunction {
        NONE,
        NORMAL_ALPHA,
        ADDITIVE,
        GLINT
    }

    public enum DepthTest {
        LEQUAL,
        EQUAL
    }

    public record RenderModeStatePlan(boolean blendEnabled, BlendFunction blendFunction, boolean depthWrite,
                                      DepthTest depthTest, boolean vanillaEntityTranslucent,
                                      boolean cullDisabled, boolean lightmapEnabled, boolean overlayEnabled) {
    }
}
