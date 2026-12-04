package com.hbm.ntm.client.renderer;

import com.hbm.ntm.block.GenericDoorBlock;
import com.hbm.ntm.blockentity.GenericDoorBlockEntity;
import com.hbm.ntm.client.obj.LegacyTexturedRenderMode;
import com.hbm.ntm.client.obj.LegacyWavefrontModel;
import com.hbm.ntm.client.obj.ObjDoorModels;
import com.hbm.ntm.client.obj.ObjPheoDoorModels;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.Vec3;


/**
 * Client transcription of 1.7.10 {@code RenderDoorGeneric} and its
 * source-backed {@code IRenderDoors} implementations.  The server owns the
 * authoritative state; this renderer intentionally derives all animation
 * positions from the synchronised state/openTicks/skin snapshot.
 */
public final class GenericDoorRenderer implements BlockEntityRenderer<GenericDoorBlockEntity> {

    public GenericDoorRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public boolean shouldRenderOffScreen(GenericDoorBlockEntity door) {
        // The shared culling check uses the complete finite door bounds.
        return true;
    }

    @Override
    public boolean shouldRender(GenericDoorBlockEntity door, Vec3 cameraPos) {
        return BlockEntityRenderer.super.shouldRender(door, cameraPos)
                && LegacyBlockEntityRenderCulling.shouldRenderMachine(door, getViewDistance());
    }

    @Override
    public int getViewDistance() {
        return LegacyBlockEntityRenderDistances.machine();
    }

    @Override
    public void render(GenericDoorBlockEntity door, float partialTick, PoseStack poseStack,
            net.minecraft.client.renderer.MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (!LegacyBlockEntityRenderCulling.shouldRenderMachine(door, getViewDistance())) {
            return;
        }
        String id = door.definition().id();
        if (!hasLegacyAssets(id)) return;
        int light = LegacyRenderLighting.resolveMultiblockLight(door, packedLight);
        double ticks = interpolatedTicks(door, partialTick);
        double progress = clamp(ticks / door.definition().timeToOpen(), 0.0D, 1.0D);

        poseStack.pushPose();
        poseStack.translate(0.5D, 0.0D, 0.5D);
        LegacyPoseRotations.rotateYDegrees(poseStack, legacyRotation(door.getBlockState()));
        try (var cullingScope = LegacyBlockEntityRenderCulling.recordMachineSubmissionScope(door);
                var animatedScope = LegacyBlockEntityRenderCulling.animatedModelFadeScope(door)) {
            switch (id) {
                case "transition_seal" -> {
                    poseStack.translate(0, 0, .5D);
                    boolean reverse = door.state() == GenericDoorBlockEntity.STATE_OPEN
                            || door.state() == GenericDoorBlockEntity.STATE_CLOSING;
                    long elapsed = door.state() > GenericDoorBlockEntity.STATE_OPEN
                            ? door.animationElapsedMillis() : 0L;
                    ObjDoorModels.TRANSITION_SEAL.renderAnimated(elapsed, reverse, poseStack, buffer, light, packedOverlay);
                }
                case "vault_door" -> renderVault(door, progress, poseStack, buffer, light, packedLight, packedOverlay);
                case "fire_door" -> renderFire(door, progress, poseStack, buffer, light, packedLight, packedOverlay);
                case "sliding_blast_door" -> renderSlidingBlast(door, ticks, poseStack, buffer,
                        light, packedLight, packedOverlay);
                case "sliding_seal_door" -> renderSeal(progress, poseStack, buffer, light, packedLight, packedOverlay);
                case "secure_access_door" -> renderSecure(door, progress, poseStack, buffer,
                        light, packedLight, packedOverlay);
                case "round_airlock_door" -> renderAirlock(door, progress, poseStack, buffer,
                        light, packedLight, packedOverlay);
                case "qe_sliding_door" -> renderQeSliding(progress, poseStack, buffer,
                        light, packedLight, packedOverlay);
                case "qe_containment" -> renderContainment(door, progress, poseStack, buffer,
                        light, packedLight, packedOverlay);
                case "water_door" -> renderWater(door, ticks, poseStack, buffer, light, packedLight, packedOverlay);
                case "silo_hatch" -> renderSilo(door, false, ticks, poseStack, buffer,
                        light, packedLight, packedOverlay);
                case "silo_hatch_large" -> renderSilo(door, true, ticks, poseStack, buffer,
                        light, packedLight, packedOverlay);
                case "large_vehicle_door" -> renderVehicle(progress, poseStack, buffer,
                        light, packedLight, packedOverlay);
                case "cargo_door" -> renderCargo(door, ticks, poseStack, buffer, light, packedLight, packedOverlay);
                default -> { }
            }
        }
        poseStack.popPose();
    }

    private static boolean hasLegacyAssets(String id) {
        return switch (id) {
            case "transition_seal", "vault_door", "fire_door", "sliding_blast_door", "sliding_seal_door",
                    "secure_access_door", "round_airlock_door", "qe_sliding_door", "qe_containment",
                    "water_door", "silo_hatch", "silo_hatch_large", "large_vehicle_door", "cargo_door" -> true;
            default -> false;
        };
    }

    /* FACING already carries the old BlockDummyable metadata direction. */
    private static float legacyRotation(BlockState state) {
        Direction facing = state.hasProperty(GenericDoorBlock.FACING)
                ? state.getValue(GenericDoorBlock.FACING) : Direction.NORTH;
        return com.hbm.ntm.block.GenericDoorLogic.renderRotation(facing);
    }

    private static double interpolatedTicks(GenericDoorBlockEntity door, float partialTick) {
        return switch (door.state()) {
            case GenericDoorBlockEntity.STATE_OPENING -> clamp(door.openTicks() + partialTick,
                    0.0D, door.definition().timeToOpen());
            case GenericDoorBlockEntity.STATE_CLOSING -> clamp(door.openTicks() - partialTick,
                    0.0D, door.definition().timeToOpen());
            case GenericDoorBlockEntity.STATE_OPEN -> door.definition().timeToOpen();
            default -> 0.0D;
        };
    }

    private static void renderVault(GenericDoorBlockEntity door, double progress, PoseStack stack,
            net.minecraft.client.renderer.MultiBufferSource buffer, int light, int activityLight, int overlay) {
        ResourceLocation doorTexture = switch (door.skinIndex()) {
            case 3, 4 -> ObjPheoDoorModels.VAULT_DOOR_4_TEXTURE;
            case 5, 6 -> ObjPheoDoorModels.VAULT_DOOR_S_TEXTURE;
            default -> ObjPheoDoorModels.VAULT_DOOR_3_TEXTURE;
        };
        ResourceLocation labelTexture = switch (door.skinIndex()) {
            case 1 -> ObjPheoDoorModels.LABEL_87_TEXTURE;
            case 2 -> ObjPheoDoorModels.LABEL_106_TEXTURE;
            case 3 -> ObjPheoDoorModels.LABEL_81_TEXTURE;
            case 4 -> ObjPheoDoorModels.LABEL_111_TEXTURE;
            case 5 -> ObjPheoDoorModels.LABEL_2_TEXTURE;
            case 6 -> ObjPheoDoorModels.LABEL_99_TEXTURE;
            default -> ObjPheoDoorModels.LABEL_101_TEXTURE;
        };
        double pull = sampleBus(door, progress * 120.0D, "PULL", 2);
        double slide = sampleBus(door, progress * 120.0D, "SLIDE", 0) * 5.0D;
        double roll = 360.0D * slide / (4.25D * Math.PI);
        renderPart(ObjPheoDoorModels.VAULT_DOOR, "Frame", doorTexture, stack, buffer, light, overlay);
        stack.pushPose();
        stack.translate(-pull, 0.0D, slide);
        stack.translate(0.0D, 2.5D, 0.0D);
        LegacyPoseRotations.rotateXDegrees(stack, (float) roll);
        stack.translate(0.0D, -2.5D, 0.0D);
        renderPart(ObjPheoDoorModels.VAULT_DOOR, "Door", doorTexture, stack, buffer, activityLight, overlay);
        renderPart(ObjPheoDoorModels.VAULT_DOOR, "Label", labelTexture, stack, buffer, activityLight, overlay);
        stack.popPose();
    }

    private static void renderFire(GenericDoorBlockEntity door, double progress, PoseStack stack,
            net.minecraft.client.renderer.MultiBufferSource buffer, int light, int activityLight, int overlay) {
        ResourceLocation texture = switch (door.skinIndex()) {
            case 1 -> ObjPheoDoorModels.FIRE_DOOR_BLACK_TEXTURE;
            case 2 -> ObjPheoDoorModels.FIRE_DOOR_ORANGE_TEXTURE;
            case 3 -> ObjPheoDoorModels.FIRE_DOOR_YELLOW_TEXTURE;
            case 4 -> ObjPheoDoorModels.FIRE_DOOR_TREFOIL_TEXTURE;
            default -> ObjPheoDoorModels.FIRE_DOOR_TEXTURE;
        };
        stack.pushPose();
        LegacyPoseRotations.rotateYDegrees(stack, 90.0F);
        stack.translate(-0.5D, 0.0D, 0.0D);
        renderPart(ObjPheoDoorModels.FIRE_DOOR, "Frame", texture, stack, buffer, light, overlay);
        stack.translate(0.0D, 2.75D * progress, 0.0D);
        renderPart(ObjPheoDoorModels.FIRE_DOOR, "Door", texture, stack, buffer, activityLight, overlay);
        stack.popPose();
    }

    private static void renderSlidingBlast(GenericDoorBlockEntity door, double ticks, PoseStack stack,
            net.minecraft.client.renderer.MultiBufferSource buffer, int light, int activityLight, int overlay) {
        double opening = clamp(sampleBus(door, ticks, "DOOR", 1), 0.0D, 1.0D) * 2.125D;
        double lock = sampleBus(door, ticks, "LOCK", 0) * 90.0D;
        ResourceLocation texture = ObjPheoDoorModels.BLAST_DOOR_TEXTURE;
        renderPart(ObjPheoDoorModels.BLAST_DOOR, "Frame", texture, stack, buffer, light, overlay);
        stack.pushPose();
        stack.translate(0.0D, 0.0D, opening);
        renderClipped(ObjPheoDoorModels.BLAST_DOOR, "LeftDoor", texture, stack, buffer, activityLight, overlay,
                new LegacyWavefrontModel.ClipPlane(0, 0, 1, 2.5D + opening),
                new LegacyWavefrontModel.ClipPlane(0, 0, -1, 2.5D - opening));
        rotateLockAndRender(ObjPheoDoorModels.BLAST_DOOR, "RightLock", texture, lock, stack, buffer,
                activityLight, overlay, opening);
        stack.popPose();
        stack.pushPose();
        stack.translate(0.0D, 0.0D, -opening);
        renderClipped(ObjPheoDoorModels.BLAST_DOOR, "RightDoor", texture, stack, buffer, activityLight, overlay,
                new LegacyWavefrontModel.ClipPlane(0, 0, 1, 2.5D - opening),
                new LegacyWavefrontModel.ClipPlane(0, 0, -1, 2.5D + opening));
        rotateLockAndRender(ObjPheoDoorModels.BLAST_DOOR, "LeftLock", texture, lock, stack, buffer,
                activityLight, overlay, -opening);
        stack.popPose();
    }

    private static void rotateLockAndRender(LegacyWavefrontModel model, String part, ResourceLocation texture,
            double lock, PoseStack stack, net.minecraft.client.renderer.MultiBufferSource buffer, int light, int overlay,
            double translationZ) {
        stack.pushPose();
        stack.translate(0.0D, 1.8125D, 0.0D);
        LegacyPoseRotations.rotateXDegrees(stack, (float) (90.0D + lock));
        stack.translate(0.0D, -1.8125D, 0.0D);
        PoseStack local = new PoseStack();
        local.translate(0, 0, translationZ);
        local.translate(0, 1.8125D, 0);
        LegacyPoseRotations.rotateXDegrees(local, (float) (90.0D + lock));
        local.translate(0, -1.8125D, 0);
        renderClipped(model, part, texture, stack, buffer, light, overlay,
                new LegacyWavefrontModel.ClipPlane(0, 0, 1, 2.5D).toLocal(local.last().pose()),
                new LegacyWavefrontModel.ClipPlane(0, 0, -1, 2.5D).toLocal(local.last().pose()));
        stack.popPose();
    }

    private static void renderSeal(double progress, PoseStack stack, net.minecraft.client.renderer.MultiBufferSource buffer,
            int light, int activityLight, int overlay) {
        stack.pushPose();
        stack.translate(0.5D, 0.0D, 0.0D);
        renderPart(ObjPheoDoorModels.SEAL_DOOR, "Frame", ObjPheoDoorModels.SEAL_DOOR_TEXTURE, stack, buffer, light, overlay);
        stack.translate(0.0D, 0.0D, smoothstep(progress) * 0.9D);
        renderClipped(ObjPheoDoorModels.SEAL_DOOR, "Door", ObjPheoDoorModels.SEAL_DOOR_TEXTURE, stack, buffer,
                activityLight, overlay, 0.0D, 0.0D, -1.0D, 0.5001D - smoothstep(progress) * 0.9D);
        stack.popPose();
    }

    private static void renderSecure(GenericDoorBlockEntity door, double progress, PoseStack stack,
            net.minecraft.client.renderer.MultiBufferSource buffer, int light, int activityLight, int overlay) {
        ResourceLocation texture = switch (door.skinIndex()) {
            case 1 -> ObjPheoDoorModels.SECURE_DOOR_GREY_TEXTURE;
            case 2 -> ObjPheoDoorModels.SECURE_DOOR_BLACK_TEXTURE;
            case 3 -> ObjPheoDoorModels.SECURE_DOOR_YELLOW_TEXTURE;
            default -> ObjPheoDoorModels.SECURE_DOOR_TEXTURE;
        };
        stack.pushPose();
        stack.translate(0.0D, 1.0D, 0.0D);
        renderPart(ObjPheoDoorModels.SECURE_DOOR, "Frame", texture, stack, buffer, light, overlay);
        stack.translate(0.0D, 3.5D * progress, 0.0D);
        renderPart(ObjPheoDoorModels.SECURE_DOOR, "Door", texture, stack, buffer, activityLight, overlay);
        stack.popPose();
    }

    private static void renderAirlock(GenericDoorBlockEntity door, double progress, PoseStack stack,
            net.minecraft.client.renderer.MultiBufferSource buffer, int light, int activityLight, int overlay) {
        ResourceLocation texture = switch (door.skinIndex()) {
            case 1 -> ObjPheoDoorModels.AIRLOCK_DOOR_CLEAN_TEXTURE;
            case 2 -> ObjPheoDoorModels.AIRLOCK_DOOR_GREEN_TEXTURE;
            default -> ObjPheoDoorModels.AIRLOCK_DOOR_TEXTURE;
        };
        double opening = 1.5D * progress;
        stack.pushPose();
        stack.translate(0.0D, 0.0D, 0.5D);
        renderPart(ObjPheoDoorModels.AIRLOCK_DOOR, "Frame", texture, stack, buffer, light, overlay);
        stack.pushPose();
        stack.translate(0.0D, 0.0D, opening);
        renderClipped(ObjPheoDoorModels.AIRLOCK_DOOR, "Left", texture, stack, buffer, activityLight, overlay,
                new LegacyWavefrontModel.ClipPlane(0, 0, 1, 1.999D + opening),
                new LegacyWavefrontModel.ClipPlane(0, 0, -1, 1.999D - opening));
        stack.popPose();
        stack.pushPose();
        stack.translate(0.0D, 0.0D, -opening);
        renderClipped(ObjPheoDoorModels.AIRLOCK_DOOR, "Right", texture, stack, buffer, activityLight, overlay,
                new LegacyWavefrontModel.ClipPlane(0, 0, 1, 1.999D - opening),
                new LegacyWavefrontModel.ClipPlane(0, 0, -1, 1.999D + opening));
        stack.popPose();
        stack.popPose();
    }

    private static void renderQeSliding(double progress, PoseStack stack, net.minecraft.client.renderer.MultiBufferSource buffer,
            int light, int activityLight, int overlay) {
        double opening = 0.95D * progress;
        stack.pushPose();
        stack.translate(0.53125D, 0.001D, 0.5D);
        renderPart(ObjPheoDoorModels.SLIDING_DOOR, "Frame", ObjPheoDoorModels.SLIDING_DOOR_TEXTURE, stack, buffer, light, overlay);
        stack.pushPose();
        stack.translate(0.0D, 0.0D, opening);
        renderPart(ObjPheoDoorModels.SLIDING_DOOR, "Left", ObjPheoDoorModels.SLIDING_DOOR_TEXTURE, stack, buffer,
                activityLight, overlay);
        stack.popPose();
        stack.pushPose();
        stack.translate(0.0D, 0.0D, -opening);
        renderPart(ObjPheoDoorModels.SLIDING_DOOR, "Right", ObjPheoDoorModels.SLIDING_DOOR_TEXTURE, stack, buffer,
                activityLight, overlay);
        stack.popPose();
        stack.popPose();
    }

    private static void renderContainment(GenericDoorBlockEntity door, double progress, PoseStack stack,
            net.minecraft.client.renderer.MultiBufferSource buffer, int light, int activityLight, int overlay) {
        ResourceLocation texture = switch (door.skinIndex()) {
            case 1 -> ObjPheoDoorModels.CONTAINMENT_DOOR_TREFOIL_TEXTURE;
            case 2 -> ObjPheoDoorModels.CONTAINMENT_DOOR_TREFOIL_YELLOW_TEXTURE;
            default -> ObjPheoDoorModels.CONTAINMENT_DOOR_TEXTURE;
        };
        stack.pushPose();
        stack.translate(0.25D, 0.0D, 0.0D);
        renderPart(ObjPheoDoorModels.CONTAINMENT_DOOR, "Frame", texture, stack, buffer, light, overlay);
        stack.translate(0.0D, 2.25D * progress, 0.0D);
        renderClipped(ObjPheoDoorModels.CONTAINMENT_DOOR, "Door", texture, stack, buffer, activityLight, overlay,
                0.0D, -1.0D, 0.0D, 3.0D - 2.25D * progress);
        stack.popPose();
    }

    private static void renderWater(GenericDoorBlockEntity door, double ticks, PoseStack stack,
            net.minecraft.client.renderer.MultiBufferSource buffer, int light, int activityLight, int overlay) {
        double doorProgress = sampleBus(door, ticks, "DOOR", 1);
        double bolt = sampleBus(door, ticks, "BOLT", 2);
        ResourceLocation texture = door.skinIndex() == 1
                ? ObjPheoDoorModels.WATER_DOOR_CLEAN_TEXTURE : ObjPheoDoorModels.WATER_DOOR_TEXTURE;
        stack.pushPose();
        stack.translate(0.375D, 0.0D, 0.0D);
        LegacyPoseRotations.rotateYDegrees(stack, 90.0F);
        renderPart(ObjPheoDoorModels.WATER_DOOR, "Frame", texture, stack, buffer, light, overlay);
        stack.translate(-1.1875D, 0.0D, 0.0D);
        LegacyPoseRotations.rotateYDegrees(stack, (float) (-120.0D * doorProgress));
        stack.translate(1.1875D, 0.0D, 0.0D);
        renderPart(ObjPheoDoorModels.WATER_DOOR, "Door_Cube.003", texture, stack, buffer, activityLight, overlay);
        stack.pushPose();
        stack.translate(-0.4D * bolt, 0.0D, 0.0D);
        renderPart(ObjPheoDoorModels.WATER_DOOR, "Bolts", texture, stack, buffer, activityLight, overlay);
        stack.popPose();
        renderWaterWheel("Top", 2.28125D, bolt, texture, stack, buffer, activityLight, overlay);
        renderWaterWheel("Bottom", 0.71875D, bolt, texture, stack, buffer, activityLight, overlay);
        stack.popPose();
    }

    private static void renderWaterWheel(String part, double y, double bolt, ResourceLocation texture, PoseStack stack,
            net.minecraft.client.renderer.MultiBufferSource buffer, int light, int overlay) {
        stack.pushPose();
        stack.translate(0.40625D, y, 0.0D);
        LegacyPoseRotations.rotateZDegrees(stack, (float) (bolt * 360.0D));
        stack.translate(-0.40625D, -y, 0.0D);
        renderPart(ObjPheoDoorModels.WATER_DOOR, part, texture, stack, buffer, light, overlay);
        stack.popPose();
    }

    private static void renderSilo(GenericDoorBlockEntity door, boolean large, double ticks, PoseStack stack,
            net.minecraft.client.renderer.MultiBufferSource buffer, int light, int activityLight, int overlay) {
        LegacyWavefrontModel model = large ? ObjDoorModels.SILO_HATCH_LARGE_LEGACY : ObjDoorModels.SILO_HATCH_LEGACY;
        ResourceLocation texture = large ? ObjDoorModels.SILO_HATCH_LARGE_TEXTURE : ObjDoorModels.SILO_HATCH_TEXTURE;
        double lift = 0.25D * smoothstep(clamp(ticks / 10.0D, 0.0D, 1.0D));
        double rotation = -240.0D * smoothstep(clamp((ticks - 20.0D) / 80.0D, 0.0D, 1.0D));
        double originZ = large ? -2.875D : -1.875D;
        renderPart(model, "Frame", texture, stack, buffer, light, overlay);
        stack.pushPose();
        stack.translate(0.0D, 0.875D, originZ);
        LegacyPoseRotations.rotateXDegrees(stack, (float) rotation);
        stack.translate(0.0D, -0.875D + lift, -originZ);
        renderPart(model, "Hatch", texture, stack, buffer, activityLight, overlay);
        stack.popPose();
    }

    private static void renderVehicle(double progress, PoseStack stack, net.minecraft.client.renderer.MultiBufferSource buffer,
            int light, int activityLight, int overlay) {
        double opening = 3.0D * progress;
        stack.pushPose();
        LegacyPoseRotations.rotateYDegrees(stack, 90.0F);
        renderPart(ObjPheoDoorModels.VEHICLE_DOOR, "Frame", ObjPheoDoorModels.VEHICLE_DOOR_TEXTURE, stack, buffer, light, overlay);
        stack.pushPose();
        stack.translate(-opening, 0.0D, 0.0D);
        renderClipped(ObjPheoDoorModels.VEHICLE_DOOR, "Left", ObjPheoDoorModels.VEHICLE_DOOR_TEXTURE, stack, buffer,
                activityLight, overlay, new LegacyWavefrontModel.ClipPlane(1, 0, 0, 3.4375D - opening),
                new LegacyWavefrontModel.ClipPlane(-1, 0, 0, 3.4375D + opening));
        stack.popPose();
        stack.pushPose();
        stack.translate(opening, 0.0D, 0.0D);
        renderClipped(ObjPheoDoorModels.VEHICLE_DOOR, "Right", ObjPheoDoorModels.VEHICLE_DOOR_TEXTURE, stack, buffer,
                activityLight, overlay, new LegacyWavefrontModel.ClipPlane(1, 0, 0, 3.4375D + opening),
                new LegacyWavefrontModel.ClipPlane(-1, 0, 0, 3.4375D - opening));
        stack.popPose();
        stack.popPose();
    }

    /**
     * Exact RenderCargoDoor part sequence with distinct opening/closing TOP holds.
     */
    private static void renderCargo(GenericDoorBlockEntity door, double ticks, PoseStack stack,
            net.minecraft.client.renderer.MultiBufferSource buffer, int light, int activityLight, int overlay) {
        double botProgress = sampleBus(door, ticks, "BOT", 1);
        double topProgress = sampleBus(door, ticks, "TOP", 1);
        ResourceLocation texture = ObjPheoDoorModels.CARGO_DOOR_TEXTURE;
        renderPart(ObjPheoDoorModels.CARGO_DOOR, "Frame", texture, stack, buffer, light, overlay);
        stack.pushPose();
        stack.translate(0.0D, topProgress, 0.0D);
        renderPart(ObjPheoDoorModels.CARGO_DOOR, "DoorTop", texture, stack, buffer, activityLight, overlay);
        stack.popPose();
        stack.pushPose();
        stack.translate(0.0D, botProgress * 2.0D, 0.0D);
        renderPart(ObjPheoDoorModels.CARGO_DOOR, "DoorBot", texture, stack, buffer, activityLight, overlay);
        stack.popPose();
    }

    private static void renderPart(LegacyWavefrontModel model, String part, ResourceLocation texture, PoseStack stack,
            net.minecraft.client.renderer.MultiBufferSource buffer, int light, int overlay) {
        model.renderPart(part, texture, stack, buffer, light, overlay, 255, 255, 255, 255, false,
                LegacyTexturedRenderMode.CUTOUT_NO_CULL, LegacyWavefrontModel.UvTransform.DEFAULT);
    }

    private static void renderClipped(LegacyWavefrontModel model, String part, ResourceLocation texture, PoseStack stack,
            net.minecraft.client.renderer.MultiBufferSource buffer, int light, int overlay,
            double x, double y, double z, double d) {
        model.renderPartClipped(part, texture, stack, buffer, light, overlay, 255, 255, 255, 255, false,
                LegacyTexturedRenderMode.CUTOUT_NO_CULL, LegacyWavefrontModel.UvTransform.DEFAULT, x, y, z, d);
    }

    private static void renderClipped(LegacyWavefrontModel model, String part, ResourceLocation texture, PoseStack stack,
            net.minecraft.client.renderer.MultiBufferSource buffer, int light, int overlay,
            LegacyWavefrontModel.ClipPlane... planes) {
        model.renderPartClipped(part, texture, stack, buffer, light, overlay, LegacyTexturedRenderMode.CUTOUT_NO_CULL, planes);
    }

    private static double smoothstep(double value) {
        double t = clamp(value, 0.0D, 1.0D);
        return t * t * (3.0D - 2.0D * t);
    }

    private static double sampleBus(GenericDoorBlockEntity door, double openTicks, String bus, int dimension) {
        double elapsedTicks = door.state() == GenericDoorBlockEntity.STATE_CLOSING
                ? door.definition().timeToOpen() - openTicks : openTicks;
        return com.hbm.ntm.client.anim.LegacyDoorAnimationPlans.sample(door.definition().id(), door.state(),
                (int) (Math.max(0.0D, elapsedTicks) * 50.0D), bus, dimension);
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

}
