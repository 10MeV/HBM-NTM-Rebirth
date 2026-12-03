package com.hbm.ntm.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;

/** Owns model-particle geometry and preserves the enclosing ParticleEngine render state. */
@OnlyIn(Dist.CLIENT)
public final class LegacyParticleModelBatch {
    // Never flush world geometry while ParticleEngine's camera ModelView is installed.
    private final MultiBufferSource.BufferSource buffer =
            MultiBufferSource.immediate(new BufferBuilder(256));
    private final int[] shaderTextures = new int[3];
    private final int[] boundTextures = new int[3];
    private ShaderInstance shader;
    private int activeTexture;
    private int depthFunction;
    private int blendSrcRgb;
    private int blendDstRgb;
    private int blendSrcAlpha;
    private int blendDstAlpha;
    private boolean depthMask;
    private boolean depthTest;
    private boolean blend;
    private boolean cull;

    public void begin() {
        this.shader = RenderSystem.getShader();
        this.activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        this.depthFunction = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
        this.depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        this.depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        this.blend = GL11.glIsEnabled(GL11.GL_BLEND);
        this.cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        this.blendSrcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
        this.blendDstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        this.blendSrcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
        this.blendDstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        for (int unit = 0; unit < this.shaderTextures.length; unit++) {
            this.shaderTextures[unit] = RenderSystem.getShaderTexture(unit);
            RenderSystem.activeTexture(GL13.GL_TEXTURE0 + unit);
            this.boundTextures[unit] = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        }
        RenderSystem.activeTexture(this.activeTexture);
    }

    public MultiBufferSource.BufferSource buffer() {
        return this.buffer;
    }

    public void end() {
        try {
            // This source contains only this particle type, including any triangle/smoke batches.
            this.buffer.endBatch();
        } finally {
            // RenderType.clearRenderState disables the lightmap and overlay. ParticleEngine
            // enables the lightmap only once, so restore it before any following particle type.
            for (int unit = 0; unit < this.shaderTextures.length; unit++) {
                RenderSystem.setShaderTexture(unit, this.shaderTextures[unit]);
                RenderSystem.activeTexture(GL13.GL_TEXTURE0 + unit);
                RenderSystem.bindTexture(this.boundTextures[unit]);
            }
            RenderSystem.activeTexture(this.activeTexture);
            RenderSystem.setShader(() -> this.shader);
            RenderSystem.depthFunc(this.depthFunction);
            RenderSystem.depthMask(this.depthMask);
            if (this.depthTest) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
            RenderSystem.blendFuncSeparate(this.blendSrcRgb, this.blendDstRgb,
                    this.blendSrcAlpha, this.blendDstAlpha);
            if (this.blend) RenderSystem.enableBlend(); else RenderSystem.disableBlend();
            if (this.cull) RenderSystem.enableCull(); else RenderSystem.disableCull();
            this.shader = null;
        }
    }
}
