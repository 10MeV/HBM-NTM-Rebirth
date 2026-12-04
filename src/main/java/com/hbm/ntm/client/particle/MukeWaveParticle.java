package com.hbm.ntm.client.particle;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class MukeWaveParticle extends TextureSheetParticle implements HbmDeferredParticleRenderer.DeferredParticle {
    private static SpriteSet sharedSprites;

    private final SpriteSet sprites;
    private final float waveScale;
    private final boolean continuousExpansion;
    private final float fadeStartTick;
    private float cachedU0;
    private float cachedU1;
    private float cachedV0;
    private float cachedV1;

    private MukeWaveParticle(ClientLevel level, double x, double y, double z, float waveScale, int lifetime, SpriteSet sprites) {
        this(level, x, y, z, waveScale, lifetime, sprites, false);
    }

    private MukeWaveParticle(ClientLevel level, double x, double y, double z, float waveScale, int lifetime,
            SpriteSet sprites, boolean continuousExpansion) {
        this(level, x, y, z, waveScale, lifetime, sprites, continuousExpansion, 0.0F);
    }

    private MukeWaveParticle(ClientLevel level, double x, double y, double z, float waveScale, int lifetime,
            SpriteSet sprites, boolean continuousExpansion, float fadeStartTick) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.waveScale = waveScale;
        this.continuousExpansion = continuousExpansion;
        this.lifetime = Math.max(1, lifetime);
        this.fadeStartTick = Mth.clamp(fadeStartTick, 0.0F, this.lifetime - 1.0F);
        this.hasPhysics = false;
        this.alpha = 1.0F;
        this.setSpriteFromAge(sprites);
        this.cacheSpriteUv();
    }

    public static MukeWaveParticle create(ClientLevel level, double x, double y, double z, float waveScale, int lifetime) {
        return sharedSprites == null ? null : new MukeWaveParticle(level, x, y, z, waveScale, lifetime, sharedSprites);
    }

    public static MukeWaveParticle createSmallNuke(ClientLevel level, double x, double y, double z,
            float waveScale, int lifetime) {
        return sharedSprites == null ? null : new MukeWaveParticle(level, x, y, z, waveScale, lifetime, sharedSprites,
                true, Math.max(1, lifetime) * 0.6F);
    }

    public static MukeWaveParticle createConventional(ClientLevel level, double x, double y, double z,
            float waveScale, int lifetime, float damageRadius) {
        if (sharedSprites == null || !Float.isFinite(damageRadius) || damageRadius <= 0.0F
                || !Float.isFinite(waveScale) || waveScale <= 0.0F) {
            return null;
        }
        float endRadius = Math.min(waveScale, damageRadius * 1.2F);
        return new MukeWaveParticle(level, x, y, z, endRadius, lifetime, sharedSprites, true);
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        if (this.age++ >= this.lifetime) {
            this.remove();
        }
    }

    @Override
    public void render(VertexConsumer consumer, Camera camera, float partialTick) {
        HbmDeferredParticleRenderer.enqueue(this, camera, this.x, this.y, this.z);
    }

    @Override
    public void renderDeferred(MultiBufferSource.BufferSource buffer, Camera camera, float partialTick) {
        float progressAge = this.age + partialTick;
        float alpha = waveAlpha(progressAge);
        if (alpha <= 0.0F) {
            return;
        }
        boolean unlitWave = this.continuousExpansion;
        VertexConsumer consumer = unlitWave
                ? HbmDeferredParticleRenderer.particleSheetAdditiveNoFogConsumer(buffer)
                : HbmDeferredParticleRenderer.particleSheetAdditiveNoDepthWriteConsumer(buffer);
        float scale = waveRadius(progressAge);
        var cameraPos = camera.getPosition();
        double x = Mth.lerp(partialTick, this.xo, this.x) - cameraPos.x();
        double y = Mth.lerp(partialTick, this.yo, this.y) - cameraPos.y() - 0.25D;
        double z = Mth.lerp(partialTick, this.zo, this.z) - cameraPos.z();
        if (unlitWave) {
            HbmDeferredParticleRenderer.emitUnlitParticleSheetQuad(consumer, LightTexture.FULL_BRIGHT,
                    x - scale, y, z - scale, this.cachedU1, this.cachedV1,
                    x - scale, y, z + scale, this.cachedU1, this.cachedV0,
                    x + scale, y, z + scale, this.cachedU0, this.cachedV0,
                    x + scale, y, z - scale, this.cachedU0, this.cachedV1,
                    1.0F, 1.0F, 1.0F, alpha);
            return;
        }
        HbmDeferredParticleRenderer.emitParticleSheetQuad(consumer, LightTexture.FULL_BRIGHT,
                x - scale, y, z - scale, this.cachedU1, this.cachedV1,
                x - scale, y, z + scale, this.cachedU1, this.cachedV0,
                x + scale, y, z + scale, this.cachedU0, this.cachedV0,
                x + scale, y, z - scale, this.cachedU0, this.cachedV1,
                1.0F, 1.0F, 1.0F, alpha);
    }

    private float waveRadius(float progressAge) {
        if (this.continuousExpansion) {
            // Keep moving until the same frame in which the wave fades out; an
            // exponential radius leaves a stationary ring near its asymptote.
            return this.waveScale * Mth.clamp(progressAge / this.lifetime, 0.0F, 1.0F);
        }
        return (float) (1.0D - Math.exp(progressAge * -0.125D)) * this.waveScale;
    }

    private float waveAlpha(float progressAge) {
        if (this.continuousExpansion) {
            if (this.fadeStartTick > 0.0F) {
                float fadeProgress = Mth.clamp((progressAge - this.fadeStartTick)
                        / Math.max(1.0F, this.lifetime - this.fadeStartTick), 0.0F, 1.0F);
                float remaining = 1.0F - fadeProgress;
                return remaining * remaining * remaining;
            }
            float remaining = 1.0F - Mth.clamp(progressAge / this.lifetime, 0.0F, 1.0F);
            return remaining * remaining * remaining;
        }
        return 1.0F - progressAge / (float) this.lifetime;
    }

    private void cacheSpriteUv() {
        this.cachedU0 = this.getU0();
        this.cachedU1 = this.getU1();
        this.cachedV0 = this.getV0();
        this.cachedV1 = this.getV1();
    }

    @Override
    public ParticleRenderType getRenderType() {
        return HbmDeferredParticleRenderer.DEFERRED_RENDER_TYPE;
    }

    @Override
    public boolean shouldCull() {
        // Both mini and conventional rings grow beyond the tiny spawn bounds.
        return !this.continuousExpansion && super.shouldCull();
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
            sharedSprites = sprites;
        }

        @Override
        public MukeWaveParticle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                double xSpeed, double ySpeed, double zSpeed) {
            return new MukeWaveParticle(level, x, y, z, 45.0F, 25, sprites);
        }
    }
}
