package com.hbm.ntm.client.render;

import com.google.common.collect.ImmutableMap;
import com.hbm.ntm.HbmNtm;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceProvider;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RegisterShadersEvent;

import java.io.IOException;

@OnlyIn(Dist.CLIENT)
public final class HbmOptimizedRenderShaders {
    private static final ResourceLocation BLOCK_LIT_INSTANCED =
            new ResourceLocation(HbmNtm.MOD_ID, "block_lit_instanced");
    private static final ResourceLocation BLOCK_LIT_STATIC =
            new ResourceLocation(HbmNtm.MOD_ID, "block_lit_static");
    private static final ResourceLocation RIGID_ITEM =
            new ResourceLocation(HbmNtm.MOD_ID, "rigid_item");
    private static final ResourceLocation LEGACY_STANDARD_ITEM_LIT_STATIC =
            new ResourceLocation(HbmNtm.MOD_ID, "legacy_standard_item_lit_static");
    private static final ResourceLocation LEGACY_STANDARD_ITEM_LIT_SOLID =
            new ResourceLocation(HbmNtm.MOD_ID, "legacy_standard_item_lit_solid");
    private static final ResourceLocation LEGACY_TEXTURED_ADDITIVE =
            new ResourceLocation(HbmNtm.MOD_ID, "legacy_textured_additive");
    private static final ResourceLocation BLOCK_UNTEXTURED_INSTANCED =
            new ResourceLocation(HbmNtm.MOD_ID, "block_untextured_instanced");

    private static ShaderInstance blockLitInstancedShader;
    private static ShaderInstance blockLitStaticShader;
    private static ShaderInstance rigidItemShader;
    private static ShaderInstance legacyStandardItemLitStaticShader;
    private static ShaderInstance legacyStandardItemLitSolidShader;
    private static ShaderInstance legacyTexturedAdditiveShader;
    private static ShaderInstance legacyUnlitAdditiveShader;
    private static ShaderInstance legacyUnlitTranslucentShader;
    private static ShaderInstance legacyUnlitAdditiveSmoothShader;
    private static ShaderInstance legacyBillboardAlphaShader;
    private static ShaderInstance legacyBillboardAdditiveShader;
    private static ShaderInstance legacyParticleAdditiveShader;
    private static ShaderInstance legacyLightmapOnlyCutoutShader;
    private static ShaderInstance legacyUntexturedAdditiveShader;
    private static ShaderInstance legacyUntexturedLightmappedAlphaShader;
    private static ShaderInstance blockUntexturedInstancedShader;

    private HbmOptimizedRenderShaders() {
    }

    public static void registerShaders(RegisterShadersEvent event) throws IOException {
        blockLitInstancedShader = null;
        blockLitStaticShader = null;
        rigidItemShader = null;
        legacyStandardItemLitStaticShader = null;
        legacyStandardItemLitSolidShader = null;
        legacyTexturedAdditiveShader = null;
        legacyUnlitAdditiveShader = null;
        legacyUnlitTranslucentShader = null;
        legacyUnlitAdditiveSmoothShader = null;
        legacyBillboardAlphaShader = null;
        legacyBillboardAdditiveShader = null;
        legacyParticleAdditiveShader = null;
        legacyLightmapOnlyCutoutShader = null;
        legacyUntexturedAdditiveShader = null;
        legacyUntexturedLightmappedAlphaShader = null;
        blockUntexturedInstancedShader = null;
        event.registerShader(new ShaderInstance(event.getResourceProvider(), BLOCK_LIT_INSTANCED,
                blockLitInstancedFormat()), shader -> {
            blockLitInstancedShader = shader;
            HbmNtm.LOGGER.info("Registered HBM optimized block_lit_instanced shader.");
        });
        event.registerShader(new ShaderInstance(event.getResourceProvider(), BLOCK_LIT_STATIC,
                DefaultVertexFormat.NEW_ENTITY), shader -> {
            blockLitStaticShader = shader;
            HbmNtm.LOGGER.info("Registered HBM optimized block_lit_static shader.");
        });
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), RIGID_ITEM,
                    DefaultVertexFormat.NEW_ENTITY), shader -> {
                if (shader.getUniform("Joints") != null && shader.getUniform("ItemPose") != null
                        && shader.getUniform("ItemNormal") != null && shader.getUniform("ItemLight") != null) {
                    rigidItemShader = shader;
                } else {
                    HbmNtm.LOGGER.warn("Missing rigid item shader uniforms. Using buffered OBJ parts.");
                }
            });
        } catch (IOException | RuntimeException error) {
            HbmNtm.LOGGER.warn("Could not load {}. Using buffered OBJ parts.", RIGID_ITEM, error);
        }
        event.registerShader(new ShaderInstance(event.getResourceProvider(), LEGACY_STANDARD_ITEM_LIT_STATIC,
                DefaultVertexFormat.NEW_ENTITY), shader -> {
            legacyStandardItemLitStaticShader = shader;
            HbmNtm.LOGGER.info("Registered HBM legacy standard-item-light static shader.");
        });
        event.registerShader(new ShaderInstance(event.getResourceProvider(), LEGACY_STANDARD_ITEM_LIT_SOLID,
                DefaultVertexFormat.NEW_ENTITY), shader -> {
            legacyStandardItemLitSolidShader = shader;
            HbmNtm.LOGGER.info("Registered HBM legacy standard-item-light solid shader.");
        });
        event.registerShader(new AdditiveShader(event.getResourceProvider(), LEGACY_TEXTURED_ADDITIVE,
                DefaultVertexFormat.NEW_ENTITY), shader -> {
            legacyTexturedAdditiveShader = shader;
            HbmNtm.LOGGER.info("Registered HBM legacy textured additive shader.");
        });
        event.registerShader(new AdditiveShader(event.getResourceProvider(),
                new ResourceLocation(HbmNtm.MOD_ID, "legacy_unlit_additive"), DefaultVertexFormat.NEW_ENTITY),
                shader -> legacyUnlitAdditiveShader = shader);
        event.registerShader(new LegacyTranslucentShader(event.getResourceProvider()),
                shader -> legacyUnlitTranslucentShader = shader);
        event.registerShader(new AdditiveShader(event.getResourceProvider(),
                new ResourceLocation(HbmNtm.MOD_ID, "legacy_unlit_additive_smooth"), DefaultVertexFormat.NEW_ENTITY),
                shader -> legacyUnlitAdditiveSmoothShader = shader);
        event.registerShader(new BillboardShader(event.getResourceProvider(), false),
                shader -> legacyBillboardAlphaShader = shader);
        event.registerShader(new BillboardShader(event.getResourceProvider(), true),
                shader -> legacyBillboardAdditiveShader = shader);
        // Preserve vanilla particle fog/lighting for consumers that need them,
        // while owning additive blend state after ShaderInstance.apply().
        event.registerShader(new AdditiveShader(event.getResourceProvider(),
                new ResourceLocation(HbmNtm.MOD_ID, "legacy_particle_additive"), DefaultVertexFormat.PARTICLE),
                shader -> legacyParticleAdditiveShader = shader);
        // The vanilla text shader binds UV2 at attribute 3 (text format),
        // whereas NEW_ENTITY's lightmap is attribute 4, after its overlay.
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                new ResourceLocation(HbmNtm.MOD_ID, "legacy_lightmap_only_cutout"), DefaultVertexFormat.NEW_ENTITY),
                shader -> legacyLightmapOnlyCutoutShader = shader);
        event.registerShader(new AdditiveShader(event.getResourceProvider(),
                new ResourceLocation(HbmNtm.MOD_ID, "legacy_untextured_additive"), DefaultVertexFormat.POSITION_COLOR),
                shader -> legacyUntexturedAdditiveShader = shader);
        event.registerShader(new ShaderInstance(event.getResourceProvider(),
                new ResourceLocation(HbmNtm.MOD_ID, "legacy_untextured_lightmapped_alpha"),
                DefaultVertexFormat.POSITION_COLOR_LIGHTMAP), shader -> legacyUntexturedLightmappedAlphaShader = shader);
        event.registerShader(new ShaderInstance(event.getResourceProvider(), BLOCK_UNTEXTURED_INSTANCED,
                blockLitInstancedFormat()), shader -> {
            blockUntexturedInstancedShader = shader;
            HbmNtm.LOGGER.info("Registered HBM optimized block_untextured_instanced shader.");
        });
    }

    public static ShaderInstance blockLitInstancedShader() {
        return blockLitInstancedShader;
    }

    public static ShaderInstance blockLitStaticShader() {
        return blockLitStaticShader;
    }

    public static ShaderInstance rigidItemShader() {
        return rigidItemShader;
    }

    /**
     * Fixed-function equivalent of 1.7.10 RenderHelper#enableStandardItemLighting for shared static OBJ draws.
     */
    public static ShaderInstance legacyStandardItemLitStaticShader() {
        return legacyStandardItemLitStaticShader;
    }

    /** Solid-item variant matching vanilla entity-solid's no-alpha-test contract. */
    public static ShaderInstance legacyStandardItemLitSolidShader() {
        return legacyStandardItemLitSolidShader;
    }

    /**
     * NEW_ENTITY-compatible shader that restores SRC_ALPHA/ONE after ShaderInstance applies its state.
     */
    public static ShaderInstance legacyTexturedAdditiveShader() {
        return legacyTexturedAdditiveShader;
    }

    public static ShaderInstance legacyUnlitAdditiveShader() {
        return legacyUnlitAdditiveShader;
    }

    public static ShaderInstance legacyUnlitTranslucentShader() {
        return legacyUnlitTranslucentShader;
    }

    public static ShaderInstance legacyUnlitAdditiveSmoothShader() {
        return legacyUnlitAdditiveSmoothShader;
    }

    public static ShaderInstance legacyBillboardAlphaShader() {
        return legacyBillboardAlphaShader;
    }

    public static ShaderInstance legacyBillboardAdditiveShader() {
        return legacyBillboardAdditiveShader;
    }

    public static ShaderInstance legacyParticleAdditiveShader() {
        return legacyParticleAdditiveShader;
    }

    public static ShaderInstance legacyLightmapOnlyCutoutShader() {
        return legacyLightmapOnlyCutoutShader;
    }

    /** BeamPronter's unlit vertex colors with SRC_ALPHA/ONE owned by the shader too. */
    public static ShaderInstance legacyUntexturedAdditiveShader() {
        return legacyUntexturedAdditiveShader;
    }

    /** Environment-lit untextured alpha ribbon, retaining the source's alpha > 0 threshold. */
    public static ShaderInstance legacyUntexturedLightmappedAlphaShader() {
        return legacyUntexturedLightmappedAlphaShader;
    }

    public static ShaderInstance blockUntexturedInstancedShader() {
        return blockUntexturedInstancedShader;
    }

    public static boolean instancingShaderReady() {
        return blockLitInstancedShader != null;
    }

    /**
     * Keep BlendMode's global cached program state opaque; additive program JSON
     * otherwise changes that cache across vanilla's later framebuffer passes.
     * Enforce the source blend after apply and restore the normal state on clear.
     */
    private static final class LegacyTranslucentShader extends ShaderInstance {
        private LegacyTranslucentShader(ResourceProvider resources) throws IOException {
            super(resources, new ResourceLocation(HbmNtm.MOD_ID, "legacy_unlit_translucent"),
                    DefaultVertexFormat.NEW_ENTITY);
        }

        @Override
        public void apply() {
            super.apply();
            RenderSystem.enableBlend();
            RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                    GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        }

        @Override
        public void clear() {
            try {
                super.clear();
            } finally {
                RenderSystem.disableBlend();
                RenderSystem.defaultBlendFunc();
            }
        }
    }

    private static final class AdditiveShader extends ShaderInstance {
        private AdditiveShader(ResourceProvider resources, ResourceLocation location, VertexFormat format)
                throws IOException {
            super(resources, location, format);
        }

        @Override
        public void apply() {
            super.apply();
            RenderSystem.enableBlend();
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        }

        @Override
        public void clear() {
            try {
                super.clear();
            } finally {
                RenderSystem.disableBlend();
                RenderSystem.defaultBlendFunc();
            }
        }
    }

    /** Fixed-function unlit/fog-disabled billboards, including black-backed additive flares. */
    private static final class BillboardShader extends ShaderInstance {
        private final boolean additive;

        private BillboardShader(ResourceProvider resources, boolean additive) throws IOException {
            super(resources, new ResourceLocation(HbmNtm.MOD_ID,
                    additive ? "legacy_billboard_additive" : "legacy_billboard_alpha"), DefaultVertexFormat.NEW_ENTITY);
            this.additive = additive;
        }

        @Override
        public void apply() {
            super.apply();
            applyBillboardBlend(additive);
        }

        @Override
        public void clear() {
            try {
                super.clear();
            } finally {
                RenderSystem.disableBlend();
                RenderSystem.defaultBlendFunc();
            }
        }
    }

    public static void applyBillboardBlend(boolean additive) {
        RenderSystem.enableBlend();
        if (additive) {
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        } else {
            RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                    GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        }
    }

    private static VertexFormat blockLitInstancedFormat() {
        return new VertexFormat(ImmutableMap.<String, VertexFormatElement>builder()
                .put("Position", DefaultVertexFormat.ELEMENT_POSITION)
                .put("Normal", DefaultVertexFormat.ELEMENT_NORMAL)
                .put("UV0", DefaultVertexFormat.ELEMENT_UV0)
                .put("InstModel0", new VertexFormatElement(0, VertexFormatElement.Type.FLOAT,
                        VertexFormatElement.Usage.GENERIC, 4))
                .put("InstModel1", new VertexFormatElement(0, VertexFormatElement.Type.FLOAT,
                        VertexFormatElement.Usage.GENERIC, 4))
                .put("InstModel2", new VertexFormatElement(0, VertexFormatElement.Type.FLOAT,
                        VertexFormatElement.Usage.GENERIC, 4))
                .put("InstModel3", new VertexFormatElement(0, VertexFormatElement.Type.FLOAT,
                        VertexFormatElement.Usage.GENERIC, 4))
                .put("InstLightC01", new VertexFormatElement(0, VertexFormatElement.Type.FLOAT,
                        VertexFormatElement.Usage.GENERIC, 4))
                .put("InstLightC23", new VertexFormatElement(0, VertexFormatElement.Type.FLOAT,
                        VertexFormatElement.Usage.GENERIC, 4))
                .put("InstLightC45", new VertexFormatElement(0, VertexFormatElement.Type.FLOAT,
                        VertexFormatElement.Usage.GENERIC, 4))
                .put("InstLightC67", new VertexFormatElement(0, VertexFormatElement.Type.FLOAT,
                        VertexFormatElement.Usage.GENERIC, 4))
                .put("InstColor", new VertexFormatElement(0, VertexFormatElement.Type.FLOAT,
                        VertexFormatElement.Usage.GENERIC, 4))
                .put("InstOverlay", new VertexFormatElement(0, VertexFormatElement.Type.FLOAT,
                        VertexFormatElement.Usage.GENERIC, 4))
                .put("LocalLightWeight", new VertexFormatElement(0, VertexFormatElement.Type.FLOAT,
                        VertexFormatElement.Usage.GENERIC, 3))
                .build());
    }
}
