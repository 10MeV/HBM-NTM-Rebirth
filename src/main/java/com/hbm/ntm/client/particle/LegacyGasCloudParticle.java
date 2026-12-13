package com.hbm.ntm.client.particle;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** 1.7.10 EntityCloudFX as configured by ClientProxy's vanillaExt/cloud RGB branch. */
@OnlyIn(Dist.CLIENT)
public final class LegacyGasCloudParticle extends TextureSheetParticle {
    private static SpriteSet sharedSprites;

    private LegacyGasCloudParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites,
            float red, float green, float blue) {
        super(level, x, y, z, 0, 0, 0);
        this.setParticleSpeed(0, 0, 0);
        this.quadSize = 0.75F; // EntityFX renders 0.1 * the overridden field_70569_a (7.5).
        this.lifetime = (int) ((int) (8.0D / (Math.random() * 0.8D + 0.3D)) * 2.5F);
        this.hasPhysics = true; // EntityCloudFX.noClip = false.
        this.gravity = 0;
        this.setColor(red, green, blue);
        this.pickSprite(sprites);
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        // The source finishes movement even on its final tick.
        if (this.age++ >= this.lifetime) this.remove();
        this.move(this.xd, this.yd, this.zd);
        this.xd *= 0.9599999785423279D;
        this.yd *= 0.9599999785423279D;
        this.zd *= 0.9599999785423279D;
        Player player = this.level.getNearestPlayer(this.x, this.y, this.z, 2.0D, false);
        if (player != null && this.y > player.getBoundingBox().minY) {
            this.y += (player.getBoundingBox().minY - this.y) * 0.2D;
            this.yd += (player.getDeltaMovement().y - this.yd) * 0.2D;
            this.setPos(this.x, this.y, this.z);
        }
        if (this.onGround) {
            this.xd *= 0.699999988079071D;
            this.zd *= 0.699999988079071D;
        }
    }

    @Override
    public float getQuadSize(float partialTick) {
        return this.quadSize * Mth.clamp(((float) this.age + partialTick) / this.lifetime * 32.0F, 0, 1);
    }

    @Override
    public void render(VertexConsumer consumer, Camera camera, float partialTick) {
        // The published sprite is the exact old 16x16-cell atlas, not one whole cloud image.
        int frame = this.age == 0 ? 0 : Mth.clamp(7 - this.age * 8 / this.lifetime, 0, 7);
        HbmDeferredParticleRenderer.emitTextureSheetParticleQuad(consumer, camera, partialTick,
                this.xo, this.yo, this.zo, this.x, this.y, this.z,
                this.oRoll, this.roll, this.getQuadSize(partialTick),
                this.sprite.getU(frame), this.sprite.getU(frame + 0.999F),
                this.sprite.getV(0), this.sprite.getV(0.999F),
                this.rCol, this.gCol, this.bCol, this.alpha, this.getLightColor(partialTick));
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public static LegacyGasCloudParticle create(ClientLevel level, double x, double y, double z,
            float red, float green, float blue) {
        return sharedSprites == null ? null : new LegacyGasCloudParticle(level, x, y, z, sharedSprites, red, green, blue);
    }

    public static final class Provider implements ParticleProvider<SimpleParticleType> {
        public Provider(SpriteSet sprites) {
            sharedSprites = sprites;
        }

        @Override
        public LegacyGasCloudParticle createParticle(SimpleParticleType type, ClientLevel level,
                double x, double y, double z, double xSpeed, double ySpeed, double zSpeed) {
            return create(level, x, y, z, 1, 1, 1);
        }
    }
}
