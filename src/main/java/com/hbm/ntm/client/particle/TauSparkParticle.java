package com.hbm.ntm.client.particle;

import com.hbm.ntm.client.obj.LegacyLineRenderer;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.List;

@OnlyIn(Dist.CLIENT)
public class TauSparkParticle extends Particle {
    private static final ParticleRenderType RENDER_TYPE = new ParticleRenderType() {
        @Override
        public void begin(BufferBuilder builder, TextureManager textureManager) {
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.lineWidth(3.0F);
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            // ParticleEngine batches all sparks, whereas ParticleSpark drew one strip per spark.
            builder.begin(VertexFormat.Mode.DEBUG_LINES, DefaultVertexFormat.POSITION_COLOR);
        }

        @Override
        public void end(Tesselator tesselator) {
            tesselator.end();
            RenderSystem.lineWidth(1.0F);
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
        }

        @Override
        public String toString() {
            return "HBM_TAU_SPARK";
        }
    };

    private final double[] stepDeltas;
    private final int threshold;
    private int stepStart;
    private int stepCount;

    public TauSparkParticle(ClientLevel level, double x, double y, double z, double motionX, double motionY, double motionZ, boolean small) {
        // ParticleSpark calls EntityFX's velocity constructor, which randomizes
        // and normalizes its input and adds upward motion. The position-only
        // constructor plus raw velocities lost that source spark impulse.
        super(level, x, y, z, motionX, motionY, motionZ);
        if (small) {
            this.yd = -Math.abs(this.yd);
            setSize(0.01F, 0.01F);
        }
        this.threshold = small ? 3 : 4 + this.random.nextInt(3);
        this.stepDeltas = new double[this.threshold * 3];
        this.lifetime = small ? 2 + this.random.nextInt(3) : 20 + this.random.nextInt(10);
        this.gravity = 0.5F;
        this.hasPhysics = true;
        this.pushStep(this.xd, this.yd, this.zd);
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        if (this.age++ >= this.lifetime) {
            this.remove();
            return;
        }
        this.pushStep(this.xd, this.yd, this.zd);
        this.yd -= 0.04D * this.gravity;
        // Particle.move can permanently stop a particle on landing. Legacy sparks bounce.
        Vec3 movement = Entity.collideBoundingBox(null, new Vec3(this.xd, this.yd, this.zd),
                this.getBoundingBox(), this.level, List.of());
        this.setBoundingBox(this.getBoundingBox().move(movement));
        this.setLocationFromBoundingbox();
        if (movement.x != this.xd) {
            this.xd = 0.0D;
        }
        if (movement.y != this.yd) {
            this.yd = this.yd < 0.0D ? -this.yd * 0.8D : 0.0D;
        }
        if (movement.z != this.zd) {
            this.zd = 0.0D;
        }
    }

    @Override
    public void render(VertexConsumer consumer, Camera camera, float partialTick) {
        if (this.stepCount < 3) {
            return;
        }
        Vec3 cameraPos = camera.getPosition();
        double currentX = Mth.lerp(partialTick, this.xo, this.x) - cameraPos.x();
        double currentY = Mth.lerp(partialTick, this.yo, this.y) - cameraPos.y();
        double currentZ = Mth.lerp(partialTick, this.zo, this.z) - cameraPos.z();
        // Legacy submitted the previous point before advancing, omitting the last endpoint.
        for (int offset = 1; offset < this.stepCount - 1; offset++) {
            int base = this.stepIndex(offset) * 3;
            double nextX = currentX + this.stepDeltas[base];
            double nextY = currentY + this.stepDeltas[base + 1];
            double nextZ = currentZ + this.stepDeltas[base + 2];
            LegacyLineRenderer.linePositionColorIdentity(consumer, currentX, currentY, currentZ,
                    nextX, nextY, nextZ, 0xFFFFFF, 255);
            currentX = nextX;
            currentY = nextY;
            currentZ = nextZ;
        }
    }

    private void pushStep(double x, double y, double z) {
        int index;
        if (this.stepCount < this.threshold) {
            index = this.stepIndex(this.stepCount);
            this.stepCount++;
        } else {
            index = this.stepStart;
            this.stepStart = this.stepIndex(1);
        }
        int base = index * 3;
        this.stepDeltas[base] = x;
        this.stepDeltas[base + 1] = y;
        this.stepDeltas[base + 2] = z;
    }

    private int stepIndex(int offset) {
        return (this.stepStart + offset) % this.threshold;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return RENDER_TYPE;
    }

    @Override
    public boolean shouldCull() {
        return false;
    }
}
