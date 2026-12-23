package com.hbm.ntm.client.renderer;

import com.hbm.ntm.client.ClientSednaGunEffects;
import com.hbm.ntm.client.ClientMuzzleFlashEffects;
import com.hbm.ntm.client.LegacySednaFirstPersonMotion;
import com.hbm.ntm.client.anim.M2Animation;
import com.hbm.ntm.client.obj.ObjAnimatedScene;
import com.hbm.ntm.client.obj.ObjAnimatedScenes;
import com.hbm.ntm.client.obj.ObjWeaponModels;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.hbm.ntm.client.render.LegacyModelViewRenderContext;
import com.hbm.ntm.client.render.shader.HbmShaderCompatibilityDetector;
import com.hbm.ntm.item.SednaGunItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class M2Renderer {
    // In the authored hip camera the bore runs through (0, 1.662, -5.065).
    // Center the point (0, 1.662, -7.5) on its extension, leaving the muzzle
    // clear of the ring. The rotation fades with hip framing, not ADS or recoil.
    private static final float HIP_PITCH = -13.213110F;
    private static final float HIP_YAW = -7.520302F;
    private static final Map<LivingEntity, Port> PORTS = new WeakHashMap<>();
    private record Port(long shot, Vec3 view) {}
    static final LegacyWeaponGuiLayout GUI = new LegacyWeaponGuiLayout(ObjWeaponModels.M2, poses -> {
        LegacyPoseRotations.rotateZDegrees(poses, -32);
        LegacyPoseRotations.rotateXDegrees(poses, 16);
        LegacyPoseRotations.rotateYDegrees(poses, 60);
    });

    private M2Renderer() {}

    private static void firstPerson(PoseStack poses, boolean left, ObjAnimatedScene scene, M2Animation action) {
        if (left) LegacyPoseRotations.mirrorX(poses);
        LegacyPoseRotations.scaleUniform(poses, LegacySednaFirstPersonMotion.MODEL_SCREEN_UNIT * .75F);
        LegacyPoseRotations.rotateYDegrees(poses, 180);
        // Match the source's horizontal 36 mm sensor to the Sedna model projection.
        // Keep the hip reticle clear and leave the aligned ADS aperture unchanged.
        float hip = action.lens(scene, 1);
        float focal = action.lens(scene, 0);
        float xy = (float) (2 * Math.tan(Math.toRadians(35)) * (16.0 / 9) * focal / 36) * (1 - .16F * hip);
        poses.last().pose().scale(xy, xy, 1);
        LegacyPoseRotations.rotateXDegrees(poses, HIP_PITCH * hip);
        LegacyPoseRotations.rotateYDegrees(poses, HIP_YAW * hip);
        action.applyView(scene, poses);
    }

    static void render(ItemStack stack, ItemDisplayContext context, PoseStack poses, MultiBufferSource buffer,
            int light, int overlay) {
        ObjAnimatedScene scene = ObjAnimatedScenes.get(ObjAnimatedScenes.M2);
        LivingEntity holder = switch (context) {
            case FIRST_PERSON_LEFT_HAND, FIRST_PERSON_RIGHT_HAND -> Minecraft.getInstance().player;
            case THIRD_PERSON_LEFT_HAND, THIRD_PERSON_RIGHT_HAND -> LegacyItemRenderContext.holder();
            default -> null;
        };
        boolean left = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
        boolean main = holder != null && left == (holder.getMainArm() == HumanoidArm.LEFT);
        M2Animation action = M2Animation.pose(stack, main ? holder : null);
        poses.pushPose();
        try {
            if (context.firstPerson()) firstPerson(poses, left, scene, action);
            else if (context != ItemDisplayContext.GUI) {
                LegacyPoseRotations.rotateYDegrees(poses, 180);
                action.applyInspectReturn(scene, poses);
            }
            scene.renderPose(action, poses, buffer, light, overlay);
            if (main && stack.getItem() instanceof SednaGunItem gun) {
                if (context.firstPerson()) {
                    muzzle(poses, scene, action);
                    ClientSednaGunEffects.renderM2Effects(gun, poses, buffer);
                } else if (!LegacyModelViewRenderContext.isActive()
                        && !HbmShaderCompatibilityDetector.isRenderingShadowPass()) {
                    long shot = shotMillis(holder, gun);
                    if (System.currentTimeMillis() - shot <= 150L)
                        PORTS.put(holder, new Port(shot, port(poses, scene, action)));
                }
            }
        } finally {
            poses.popPose();
        }
    }

    private static long shotMillis(LivingEntity holder, SednaGunItem gun) {
        // MuzzleFlashPacket deliberately skips the shooter, including in third person.
        return holder == Minecraft.getInstance().player ? ClientSednaGunEffects.lastShotMillis(gun, 0)
                : ClientMuzzleFlashEffects.lastFlashMillis(holder);
    }

    private static Vec3 port(PoseStack poses, ObjAnimatedScene scene, M2Animation action) {
        poses.pushPose();
        // The opening follows the receiver. The Port bone is the slide behind it.
        scene.applyTransform("Kick", action, poses);
        Vector3f point = poses.last().pose().transformPosition(.275F, 1.75F, .53F, new Vector3f());
        poses.popPose();
        return new Vec3(point.x, point.y, point.z);
    }

    /** ParticleEngine owns view rotation. Invert it once, after reconciling the hand and world projections. */
    public static Vec3 ejectionPort(Entity shooter, Camera camera, float partialTick) {
        if (!(shooter instanceof LivingEntity holder)) return null;
        ItemStack stack = holder.getMainHandItem();
        if (!(stack.getItem() instanceof SednaGunItem gun) || !"gun_m2".equals(gun.gunConfig().legacyName())) return null;
        Minecraft mc = Minecraft.getInstance();
        Vec3 view;
        if (holder == mc.player && camera.getEntity() == holder && !camera.isDetached() && !mc.options.hideGui) {
            PoseStack poses = new PoseStack();
            LegacySednaFirstPersonMotion.applyCameraRoot(mc, stack, poses, partialTick);
            ObjAnimatedScene scene = ObjAnimatedScenes.get(ObjAnimatedScenes.M2);
            M2Animation action = M2Animation.pose(stack, holder);
            firstPerson(poses, holder.getMainArm() == HumanoidArm.LEFT, scene, action);
            view = LegacySednaFirstPersonMotion.modelPointInWorldView(mc, gun, port(poses, scene, action),
                    partialTick, RenderSystem.getProjectionMatrix());
        } else {
            Port saved = PORTS.remove(holder);
            if (saved == null || saved.shot != shotMillis(holder, gun)) return null;
            view = saved.view;
        }
        Vector3f position = new Matrix4f(RenderSystem.getModelViewMatrix()).invert().transformPosition(
                (float) view.x, (float) view.y, (float) view.z, new Vector3f());
        return position.isFinite() ? camera.getPosition().add(position.x, position.y, position.z) : null;
    }

    private static void muzzle(PoseStack poses, ObjAnimatedScene scene, M2Animation action) {
        scene.applyTransform("Barrel", action, poses);
        poses.translate(0, 1.662, -5.065);
        LegacyPoseRotations.rotateYDegrees(poses, 90);
        LegacyPoseRotations.scaleUniform(poses, .5F);
    }

    static void renderFlash(ItemStack stack, long shotMillis, PoseStack poses, MultiBufferSource buffer) {
        if (System.currentTimeMillis() - shotMillis >= 75L) return;
        LegacyPoseRotations.rotateYDegrees(poses, 180);
        muzzle(poses, ObjAnimatedScenes.get(ObjAnimatedScenes.M2), M2Animation.pose(stack, LegacyItemRenderContext.holder()));
        ClientSednaGunEffects.renderMuzzleFlash(shotMillis, 75L, 7.5, poses, buffer);
    }
}
