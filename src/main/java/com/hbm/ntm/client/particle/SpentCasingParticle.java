package com.hbm.ntm.client.particle;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.client.obj.LegacyTexturedRenderMode;
import com.hbm.ntm.client.obj.LegacyUntexturedQuadRenderer;
import com.hbm.ntm.client.obj.LegacyWavefrontModel;
import com.hbm.ntm.client.render.LegacyParticleModelRenderContext;
import com.hbm.ntm.client.render.LegacyParticleModelBatch;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.hbm.ntm.client.render.shader.HbmShaderCompatibilityDetector;
import com.hbm.ntm.client.renderer.M2Renderer;
import com.hbm.ntm.sound.LegacySoundPlayer;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@OnlyIn(Dist.CLIENT)
public class SpentCasingParticle extends Particle implements LegacyWavefrontModel.ParticleInstance {
    private static final float MODEL_SCALE = 0.05F;
    private static final float SMOKE_JITTER = 0.001F;
    private static final ResourceLocation MODEL_LOCATION = new ResourceLocation(HbmNtm.MOD_ID, "models/effect/casings.obj");
    private static final ResourceLocation TEXTURE_LOCATION = new ResourceLocation(HbmNtm.MOD_ID, "textures/particle/casings.png");
    private static final LegacyWavefrontModel MODEL = new LegacyWavefrontModel(MODEL_LOCATION, TEXTURE_LOCATION).noSmooth().asVBO();
    private static final LegacyWavefrontModel.SelectionHandle STRAIGHT =
            MODEL.prepareRenderOnlyInCallOrder("Straight");
    private static final LegacyWavefrontModel.SelectionHandle BOTTLENECK =
            MODEL.prepareRenderOnlyInCallOrder("Bottleneck");
    private static final LegacyWavefrontModel.SelectionHandle SHOTGUN =
            MODEL.prepareRenderOnlyInCallOrder("Shotgun");
    private static final LegacyWavefrontModel.SelectionHandle SHOTGUN_CASE =
            MODEL.prepareRenderOnlyInCallOrder("ShotgunCase");
    private static boolean casingModelBatchActive;
    private static boolean skipEarlyM2Pass;
    private static boolean modelBatchStarted;
    private static final LegacyParticleModelBatch MODEL_BATCH = new LegacyParticleModelBatch();
    private static final List<SpentCasingParticle> M2_CASES = new ArrayList<>();
    private static final ParticleRenderType RENDER_TYPE = new ParticleRenderType() {
        @Override
        public void begin(BufferBuilder builder, TextureManager textureManager) {
            skipEarlyM2Pass = HbmShaderCompatibilityDetector.isDuplicateOpaqueParticlePass();
            modelBatchStarted = false;
            casingModelBatchActive = false;
            M2_CASES.clear();
        }

        @Override
        public void end(Tesselator tesselator) {
            if (!modelBatchStarted) return;
            try {
                flushM2Cases(MODEL_BATCH.buffer());
            } finally {
                M2_CASES.clear();
                casingModelBatchActive = false;
                MODEL_BATCH.end();
            }
        }

        @Override
        public String toString() {
            return "HBM_SPENT_CASING";
        }
    };

    private final SpentCasingDefinition definition;
    private final boolean smoking;
    private final int maxSmokeGen;
    private final double smokeLift;
    private final int nodeLife;
    private double[] smokeNodeX = new double[0];
    private double[] smokeNodeY = new double[0];
    private double[] smokeNodeZ = new double[0];
    private float[] smokeNodeAlpha = new float[0];
    private int smokeNodeCount;
    private float rotationPitch;
    private float prevRotationPitch;
    private float rotationYaw;
    private float prevRotationYaw;
    private float momentumPitch;
    private float momentumYaw;
    private boolean lastMoveHitGround;
    private double lastInitMotionY;
    private boolean setupSmokeDeltas;
    private double previousSmokeRenderX;
    private double previousSmokeRenderY;
    private double previousSmokeRenderZ;
    private final BlockPos.MutableBlockPos fluidSamplePos = new BlockPos.MutableBlockPos();
    private final PoseStack modelPose = new PoseStack();
    private final PoseStack smokePose = new PoseStack();
    private int portEntity = -1;
    private boolean instanceCase;
    private int caseLight;

    void ejectFrom(int entityId) {
        this.portEntity = entityId;
        this.instanceCase = !smoking && definition.type() == SpentCasingDefinition.CasingType.BOTTLENECK;
    }

    @Override public PoseStack.Pose particlePose() { return modelPose.last(); }
    @Override public int particleLight() { return caseLight; }
    @Override public int particleTint() { return definition.color(0); }

    public SpentCasingParticle(ClientLevel level, double x, double y, double z, double motionX, double motionY, double motionZ,
            float yaw, float pitch, float momentumPitch, float momentumYaw, String name, boolean smoking, int smokeLife,
            double smokeLift, int nodeLife) {
        super(level, x, y, z);
        this.definition = SpentCasingDefinition.fromName(name);
        this.xd = motionX;
        this.yd = motionY;
        this.zd = motionZ;
        this.rotationYaw = yaw;
        this.prevRotationYaw = yaw;
        this.rotationPitch = pitch;
        this.prevRotationPitch = pitch;
        this.momentumPitch = momentumPitch;
        this.momentumYaw = momentumYaw;
        this.smoking = smoking;
        this.maxSmokeGen = Math.max(0, smokeLife);
        this.smokeLift = smokeLift;
        this.nodeLife = Math.max(1, nodeLife);
        if (smoking && this.maxSmokeGen > 0) {
            ensureSmokeNodeCapacity(this.maxSmokeGen + 1);
        }
        this.lifetime = definition.maxAge();
        this.gravity = 1.0F;
        this.hasPhysics = true;
        this.setSize(2.0F * MODEL_SCALE * Math.max(definition.scaleX(), definition.scaleZ()), MODEL_SCALE * definition.scaleY());
        this.setPos(x, y, z);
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

        this.yd -= 0.04D * this.gravity;
        this.lastInitMotionY = this.yd;
        this.moveWithBounce(this.xd, this.yd, this.zd);
        this.xd *= 0.98D;
        this.yd *= 0.98D;
        this.zd *= 0.98D;

        if (this.lastMoveHitGround) {
            this.xd *= 0.7D;
            this.zd *= 0.7D;
            this.rotationPitch = (float) Math.floor(this.rotationPitch / 180.0F + 0.5F) * 180.0F;
            this.momentumYaw *= 0.7F;
            this.lastMoveHitGround = false;
        }

        updateSmoke();
        this.prevRotationPitch = this.rotationPitch;
        this.prevRotationYaw = this.rotationYaw;
        this.rotationPitch += this.momentumPitch;
        this.rotationYaw += this.momentumYaw;
        this.prevRotationPitch = unwrapPrevious(this.prevRotationPitch, this.rotationPitch);
        this.prevRotationYaw = unwrapPrevious(this.prevRotationYaw, this.rotationYaw);
    }

    @Override
    public void move(double motionX, double motionY, double motionZ) {
        // Particle.move permanently latches stoppedByCollision after landing and
        // zeros horizontal impact velocity. Legacy casings need fresh collision
        // checks every tick and retain that velocity for moveWithBounce below.
        Vec3 movement = this.hasPhysics
                ? Entity.collideBoundingBox(null, new Vec3(motionX, motionY, motionZ),
                        this.getBoundingBox(), this.level, List.of())
                : new Vec3(motionX, motionY, motionZ);
        this.setBoundingBox(this.getBoundingBox().move(movement));
        this.setLocationFromBoundingbox();
        this.onGround = motionY != movement.y && motionY < 0.0D;
    }

    private void moveWithBounce(double motionX, double motionY, double motionZ) {
        double oldX = this.x;
        double oldY = this.y;
        double oldZ = this.z;
        this.move(motionX, motionY, motionZ);
        double movedX = this.x - oldX;
        double movedY = this.y - oldY;
        double movedZ = this.z - oldZ;
        boolean hitX = Math.abs(movedX - motionX) > 1.0E-6D;
        boolean hitY = Math.abs(movedY - motionY) > 1.0E-6D;
        boolean hitZ = Math.abs(movedZ - motionZ) > 1.0E-6D;
        this.lastMoveHitGround = hitY && motionY < 0.0D;

        if (hitX) {
            this.xd *= -0.25D;
            if (Math.abs(this.momentumYaw) > 1.0E-7F) {
                this.momentumYaw *= -0.75F;
            } else {
                this.momentumYaw = (float) this.random.nextGaussian() * 10.0F * this.definition.bounceYaw();
            }
        }
        if (hitY) {
            this.yd *= -0.5D;
            boolean rotFromSpeed = Math.abs(this.yd) > 0.04D;
            if (rotFromSpeed || Math.abs(this.momentumPitch) > 1.0E-7F) {
                this.momentumPitch *= -0.75F;
                if (rotFromSpeed) {
                    float mult = Mth.clamp((float) (this.lastInitMotionY / 0.2D), -1.0F, 1.0F);
                    this.momentumPitch += (float) this.random.nextGaussian() * 10.0F * this.definition.bouncePitch() * mult;
                    this.momentumYaw += (float) this.random.nextGaussian() * 10.0F * this.definition.bounceYaw() * mult;
                }
            }
            if (Math.abs(this.lastInitMotionY) >= 0.2D) {
                playBounceSound();
            }
        }
        if (hitZ) {
            this.zd *= -0.25D;
            if (Math.abs(this.momentumYaw) > 1.0E-7F) {
                this.momentumYaw *= -0.75F;
            } else {
                this.momentumYaw = (float) this.random.nextGaussian() * 10.0F * this.definition.bounceYaw();
            }
        }
    }

    private void updateSmoke() {
        if (this.age > this.maxSmokeGen && this.smokeNodeCount > 0) {
            this.smokeNodeCount = 0;
        }
        if (!this.smoking || this.age > this.maxSmokeGen) {
            return;
        }
        for (int i = 0; i < this.smokeNodeCount; i++) {
            this.smokeNodeX[i] += this.random.nextGaussian() * SMOKE_JITTER;
            this.smokeNodeZ[i] += this.random.nextGaussian() * SMOKE_JITTER;
            this.smokeNodeY[i] += this.smokeLift * MODEL_SCALE;
            this.smokeNodeAlpha[i] = Math.max(0.0F, this.smokeNodeAlpha[i] - 1.0F / this.nodeLife);
        }
        if (this.age < this.maxSmokeGen || isInWaterLikeLegacy()) {
            appendSmokeNode(0.0D, 0.0D, 0.0D, this.smokeNodeCount == 0 ? 0.0F : 1.0F);
        }
    }

    private void appendSmokeNode(double x, double y, double z, float alpha) {
        ensureSmokeNodeCapacity(this.smokeNodeCount + 1);
        this.smokeNodeX[this.smokeNodeCount] = x;
        this.smokeNodeY[this.smokeNodeCount] = y;
        this.smokeNodeZ[this.smokeNodeCount] = z;
        this.smokeNodeAlpha[this.smokeNodeCount] = alpha;
        this.smokeNodeCount++;
    }

    private void ensureSmokeNodeCapacity(int required) {
        if (required <= this.smokeNodeX.length) {
            return;
        }
        int newLength = Math.max(required, Math.max(2, this.smokeNodeX.length * 2));
        this.smokeNodeX = Arrays.copyOf(this.smokeNodeX, newLength);
        this.smokeNodeY = Arrays.copyOf(this.smokeNodeY, newLength);
        this.smokeNodeZ = Arrays.copyOf(this.smokeNodeZ, newLength);
        this.smokeNodeAlpha = Arrays.copyOf(this.smokeNodeAlpha, newLength);
    }

    private boolean isInWaterLikeLegacy() {
        return this.level.getFluidState(this.fluidSamplePos.set(Mth.floor(this.x), Mth.floor(this.y), Mth.floor(this.z)))
                .is(FluidTags.WATER);
    }

    private void playBounceSound() {
        if (this.definition.bounceSound() == null) {
            return;
        }
        SoundEvent sound = LegacySoundPlayer.resolveEvent(this.definition.bounceSound());
        if (sound == null) {
            return;
        }
        float volume = this.definition.largeBounceSound() ? 1.0F : 0.5F;
        float pitch = 1.0F + this.random.nextFloat() * 0.2F;
        this.level.playLocalSound(this.x, this.y, this.z, sound,
                com.hbm.ntm.sound.LegacySoundIds.sourceFor(sound.getLocation(), SoundSource.BLOCKS), volume, pitch, false);
    }

    @Override
    public void render(VertexConsumer ignored, Camera camera, float partialTick) {
        // Do not consume the port before the shooter's third-person model was drawn.
        if (instanceCase && skipEarlyM2Pass) return;
        if (!modelBatchStarted) {
            MODEL_BATCH.begin();
            modelBatchStarted = true;
            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();
        }
        if (portEntity >= 0) {
            // First visible sample only. Keep the original ballistic velocity, spin and collision afterwards.
            Vec3 port = age <= 1 ? M2Renderer.ejectionPort(level.getEntity(portEntity), camera, partialTick) : null;
            portEntity = -1;
            if (port != null) {
                setPos(port.x, port.y + bbHeight / 4.0F - definition.scaleY() * .01F, port.z);
                xo = x;
                yo = y;
                zo = z;
            }
        }
        Vec3 cameraPos = camera.getPosition();
        double renderX = Mth.lerp(partialTick, this.xo, this.x);
        double renderY = Mth.lerp(partialTick, this.yo, this.y);
        double renderZ = Mth.lerp(partialTick, this.zo, this.z);
        PoseStack poseStack = this.modelPose;
        poseStack.setIdentity();
        poseStack.translate(renderX - cameraPos.x(), renderY - cameraPos.y() - this.bbHeight / 4.0F + this.definition.scaleY() * 0.01F,
                renderZ - cameraPos.z());
        poseStack.scale(MODEL_SCALE, MODEL_SCALE, MODEL_SCALE);
        LegacyPoseRotations.rotateYDegrees(poseStack,
                180.0F - Mth.lerp(partialTick, this.prevRotationYaw, this.rotationYaw));
        LegacyPoseRotations.rotateXDegrees(poseStack,
                -Mth.lerp(partialTick, this.prevRotationPitch, this.rotationPitch));
        poseStack.scale(this.definition.scaleX(), this.definition.scaleY(), this.definition.scaleZ());

        MultiBufferSource.BufferSource buffer = MODEL_BATCH.buffer();
        if (instanceCase) {
            flushCasingModelBatch(buffer);
            caseLight = getLightColor(partialTick);
            M2_CASES.add(this);
            return;
        }
        flushM2Cases(buffer);
        boolean hasSmokeTrail = this.smokeNodeCount > 0;
        if (hasSmokeTrail) {
            // Legacy rendering presents the casing before its own ribbon.  Close an earlier
            // non-smoking casing run before preserving that ordering boundary.
            flushCasingModelBatch(buffer);
        }
        String[] parts = this.definition.type().partNames();
        int packedLight = getLightColor(partialTick);
        try (LegacyParticleModelRenderContext.Scope modelViewScope = LegacyParticleModelRenderContext.enter()) {
            for (int i = 0; i < parts.length; i++) {
                int color = this.definition.color(i);
                renderCasingPart(parts[i], color, poseStack, buffer, packedLight);
            }
        }
        casingModelBatchActive = true;

        if (hasSmokeTrail) {
            flushCasingModelBatch(buffer);
            renderSmokeTrail(camera, partialTick, packedLight);
        }
    }

    private void renderSmokeTrail(Camera camera, float partialTick, int packedLight) {
        double renderX = Mth.lerp(partialTick, this.xo, this.x);
        double renderY = Mth.lerp(partialTick, this.yo, this.y);
        double renderZ = Mth.lerp(partialTick, this.zo, this.z);
        if (!this.setupSmokeDeltas) {
            this.previousSmokeRenderX = renderX;
            this.previousSmokeRenderY = renderY;
            this.previousSmokeRenderZ = renderZ;
            this.setupSmokeDeltas = true;
        }
        Vec3 cameraPos = camera.getPosition();
        double originX = renderX - cameraPos.x();
        double originY = renderY - cameraPos.y() - this.bbHeight / 4.0F;
        double originZ = renderZ - cameraPos.z();
        double deltaX = this.previousSmokeRenderX - renderX;
        double deltaY = this.previousSmokeRenderY - renderY;
        double deltaZ = this.previousSmokeRenderZ - renderZ;
        for (int i = 0; i < this.smokeNodeCount; i++) {
            this.smokeNodeX[i] += deltaX;
            this.smokeNodeY[i] += deltaY;
            this.smokeNodeZ[i] += deltaZ;
        }
        float width = this.definition.scaleX() * 0.5F * MODEL_SCALE;
        float yaw = camera.getYRot() * Mth.DEG_TO_RAD;
        float offX = Mth.cos(-yaw) * width;
        float offZ = -Mth.sin(-yaw) * width;
        float timeAlpha = 1.0F - this.age / (float) Math.max(1, this.maxSmokeGen);
        PoseStack poseStack = this.smokePose;
        poseStack.setIdentity();
        MultiBufferSource.BufferSource buffer = MODEL_BATCH.buffer();
        var smokeBatch = LegacyUntexturedQuadRenderer.lightmappedTranslucentDepthWriteQuadBatch(
                poseStack, buffer, packedLight);
        for (int i = 0; i + 1 < this.smokeNodeCount; i++) {
            int pastIndex = i + 1;
            int nodeAlpha = Mth.clamp((int) (255.0F * this.smokeNodeAlpha[i] * Math.max(0.0F, timeAlpha)), 0, 255);
            int pastAlpha = Mth.clamp((int) (255.0F * this.smokeNodeAlpha[pastIndex] * Math.max(0.0F, timeAlpha)), 0, 255);
            double nodeX = originX + this.smokeNodeX[i];
            double nodeY = originY + this.smokeNodeY[i];
            double nodeZ = originZ + this.smokeNodeZ[i];
            double pastX = originX + this.smokeNodeX[pastIndex];
            double pastY = originY + this.smokeNodeY[pastIndex];
            double pastZ = originZ + this.smokeNodeZ[pastIndex];
            LegacyUntexturedQuadRenderer.quadDirect(smokeBatch,
                    nodeX, nodeY, nodeZ,
                    nodeX + offX, nodeY, nodeZ + offZ,
                    pastX + offX, pastY, pastZ + offZ,
                    pastX, pastY, pastZ,
                    0xFFFFFF, nodeAlpha, 0, 0, pastAlpha);

            LegacyUntexturedQuadRenderer.quadDirect(smokeBatch,
                    nodeX, nodeY, nodeZ,
                    nodeX - offX, nodeY, nodeZ - offZ,
                    pastX - offX, pastY, pastZ - offZ,
                    pastX, pastY, pastZ,
                    0xFFFFFF, nodeAlpha, 0, 0, pastAlpha);
        }
        buffer.endBatch(LegacyUntexturedQuadRenderer.lightmappedTranslucentDepthWriteNoCullType());
        this.previousSmokeRenderX = renderX;
        this.previousSmokeRenderY = renderY;
        this.previousSmokeRenderZ = renderZ;
    }

    private static void renderCasingPart(String partName, int color, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight) {
        LegacyWavefrontModel.SelectionHandle handle = casingHandle(partName);
        int red = color >> 16 & 255;
        int green = color >> 8 & 255;
        int blue = color & 255;
        if (handle != null) {
            MODEL.renderOnlyInCallOrder(TEXTURE_LOCATION, poseStack, buffer, packedLight, OverlayTexture.NO_OVERLAY,
                    red, green, blue, 255, false, handle);
            return;
        }
        MODEL.renderPart(partName, TEXTURE_LOCATION, poseStack, buffer, packedLight, OverlayTexture.NO_OVERLAY,
                red, green, blue, 255);
    }

    private static LegacyWavefrontModel.SelectionHandle casingHandle(String partName) {
        return switch (partName) {
            case "Straight" -> STRAIGHT;
            case "Bottleneck" -> BOTTLENECK;
            case "Shotgun" -> SHOTGUN;
            case "ShotgunCase" -> SHOTGUN_CASE;
            default -> null;
        };
    }

    private static void flushM2Cases(MultiBufferSource.BufferSource buffer) {
        if (M2_CASES.isEmpty()) return;
        if (!MODEL.drawParticleInstances(BOTTLENECK, TEXTURE_LOCATION, buffer, M2_CASES)) {
            try (var scope = LegacyParticleModelRenderContext.enter()) {
                for (var casing : M2_CASES) {
                    renderCasingPart("Bottleneck", casing.particleTint(), casing.modelPose, buffer, casing.caseLight);
                }
            }
            casingModelBatchActive = true;
        }
        M2_CASES.clear();
    }

    private static void flushCasingModelBatch(MultiBufferSource.BufferSource buffer) {
        if (!casingModelBatchActive) {
            return;
        }
        buffer.endBatch(LegacyTexturedRenderMode.CUTOUT_NO_CULL.renderType(TEXTURE_LOCATION));
        buffer.endBatch(LegacyTexturedRenderMode.CUTOUT_NO_CULL.renderType(TEXTURE_LOCATION,
                VertexFormat.Mode.TRIANGLES));
        casingModelBatchActive = false;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return RENDER_TYPE;
    }

    private static float unwrapPrevious(float previous, float current) {
        if (Math.abs(previous - current) > 180.0F) {
            if (previous < current) {
                return previous + 360.0F;
            }
            return previous - 360.0F;
        }
        return previous;
    }
}
