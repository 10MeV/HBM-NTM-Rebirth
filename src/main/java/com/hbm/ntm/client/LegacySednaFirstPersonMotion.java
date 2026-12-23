package com.hbm.ntm.client;

import com.hbm.ntm.bullet.LegacySednaGunConfigs;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.hbm.ntm.item.SednaGunItem;
import com.hbm.ntm.config.HbmClientConfig;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.FogType;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4f;
import net.minecraft.world.phys.Vec3;

/**
 * ItemRenderWeaponBase#setupTransformsAndRender on the 1.7.10 renderer owned the
 * complete first-person model-view matrix. Forge 1.20.1 supplies a vanilla
 * hurt/view/arm matrix before RenderHandEvent, so this bridge first removes that
 * matrix and then installs the old Sedna-only one.
 */
public final class LegacySednaFirstPersonMotion {
    public static final float MODEL_SCREEN_UNIT = 0.25F;
    private static LocalPlayer owner;
    private static float previousCameraPitch;
    private static float cameraPitch;
    private static final Matrix4f PROJECTION_CORRECTION = new Matrix4f();

    private LegacySednaFirstPersonMotion() {
    }

    /** Exact EntityPlayer#onLivingUpdate cameraPitch update, after the local player tick. */
    public static void tick(Minecraft minecraft) {
        LocalPlayer player = minecraft.player;
        if (player == null) {
            owner = null;
            previousCameraPitch = 0.0F;
            cameraPitch = 0.0F;
            return;
        }
        if (owner != player) {
            owner = player;
            previousCameraPitch = 0.0F;
            cameraPitch = 0.0F;
        }
        previousCameraPitch = cameraPitch;
        float target = (float) (Math.atan(-player.getDeltaMovement().y * 0.20000000298023224D) * 15.0D);
        if (player.onGround() || player.getHealth() <= 0.0F) {
            target = 0.0F;
        }
        cameraPitch += (target - cameraPitch) * 0.8F;
    }

    /** Applies the legacy root pose for a Sedna gun from the RenderHandEvent pose. */
    public static void apply(Minecraft minecraft, ItemStack stack, PoseStack poseStack, float partialTick) {
        if (!(stack.getItem() instanceof SednaGunItem gun)) {
            return;
        }
        applyGunRoot(minecraft, stack, gun, poseStack, partialTick, true);
        applyModelProjection(poseStack, RenderSystem.getProjectionMatrix(),
                modelFov(minecraft, gun, partialTick),
                (float) minecraft.getWindow().getWidth() / minecraft.getWindow().getHeight());
    }

    private static float modelFov(Minecraft minecraft, SednaGunItem gun, float partialTick) {
        float fov = HbmClientConfig.gunModelFov() ? minecraft.options.fov().get().floatValue()
                : "gun_stg77".equals(gun.gunConfig().legacyName())
                        ? 70.0F - LegacySednaAimProgress.interpolated(partialTick) * 65.0F : 70.0F;
        LocalPlayer player = minecraft.player;
        if (player != null && player.getHealth() <= 0.0F) {
            float death = player.deathTime + partialTick;
            fov /= (1.0F - 500.0F / (death + 500.0F)) * 2.0F + 1.0F;
        }
        if (minecraft.gameRenderer.getMainCamera().getFluidInCamera() == FogType.WATER) {
            fov *= 60.0F / 70.0F;
        }
        return fov;
    }

    /** The same source camera root, before the caller's vanilla hand matrix and projection bridge. */
    public static void applyCameraRoot(Minecraft minecraft, ItemStack stack, PoseStack poseStack, float partialTick) {
        if (minecraft.player != null && stack.getItem() instanceof SednaGunItem gun) {
            applyGunRoot(minecraft, stack, gun, poseStack, partialTick, false);
        }
    }

    /** Keep the visible hand and its world attachment points on the same turn and walk motion. */
    private static void applyGunRoot(Minecraft minecraft, ItemStack stack, SednaGunItem gun, PoseStack poseStack,
            float partialTick, boolean vanillaHandPose) {
        String name = gun.gunConfig().legacyName();
        float turn, sway;
        if (gun.gunConfig() == LegacySednaGunConfigs.GUN_M2) {
            float aim = LegacySednaAimProgress.interpolated(partialTick);
            turn = Mth.lerp(aim, turnMagnitude(name, false), turnMagnitude(name, true));
            sway = Mth.lerp(aim, 0.5F, 0.1F);
        } else {
            boolean aiming = gun.legacyIsAiming(stack);
            turn = turnMagnitude(name, aiming);
            sway = aiming ? 0.1F : 0.5F;
        }
        if (vanillaHandPose) {
            applyLegacyWeaponBaseRoot(minecraft, poseStack, partialTick, turn, sway, 0.75F, MODEL_SCREEN_UNIT);
        } else {
            applyLegacyCameraMotion(minecraft.player, poseStack, partialTick, turn, sway, 0.75F, MODEL_SCREEN_UNIT);
        }
    }

    /**
     * A muzzle is a point, so a full homogeneous inverse is safe here (unlike the
     * deferred XYZ-only model emitter). This also cancels world projection bob/hurt
     * and zoom without changing the world's projection or any resolved hit endpoint.
     */
    public static Vec3 modelPointInWorldView(Minecraft minecraft, SednaGunItem gun, Vec3 point,
            float partialTick, Matrix4fc worldProjection) {
        float focal = (float) (1.0D / Math.tan(Math.toRadians(modelFov(minecraft, gun, partialTick)) * 0.5D));
        float aspect = (float) minecraft.getWindow().getWidth() / minecraft.getWindow().getHeight();
        Vector4f clip = new Vector4f((float) point.x * focal / aspect, (float) point.y * focal,
                worldProjection.m22() * (float) point.z + worldProjection.m32(), -(float) point.z);
        new Matrix4f(worldProjection).invert().transform(clip);
        return new Vec3(clip.x / clip.w, clip.y / clip.w, clip.z / clip.w);
    }

    /**
     * Reproduce the source gun projection's exact screen X/Y without changing the
     * caller-owned deferred batch's global projection or modern depth convention.
     * Both perspectives have clip W = -Z. A full inverse(P)*Plegacy is projective:
     * feeding it through VertexConsumer would lose W when only XYZ is emitted.
     * This affine correction instead solves the two screen rows directly and
     * leaves the position Z/W and the lighting normal matrix untouched.
     */
    private static void applyModelProjection(PoseStack poseStack, Matrix4fc current, float fov, float aspect) {
        float focal = (float) (1.0D / Math.tan(Math.toRadians(fov) * 0.5D));
        PROJECTION_CORRECTION.identity()
                .m00(focal / aspect / current.m00())
                .m11(focal / current.m11())
                .m20(-current.m20() / current.m00())
                .m21(-current.m21() / current.m11());
        poseStack.last().pose().mulLocal(PROJECTION_CORRECTION);
    }

    /**
     * Shared {@code ItemRenderWeaponBase#setupTransformsAndRender} root for a
     * legacy held item whose renderer is not a Sedna gun.  PA melee is the sole
     * current caller: its source renderer retains the base turn value and only
     * overrides the two sway parameters.
     */
    public static void applyPowerArmorMelee(Minecraft minecraft, PoseStack poseStack, float partialTick) {
        applyLegacyWeaponBaseRoot(minecraft, poseStack, partialTick, 2.75F, 2.0F, 0.5F, 1.0F);
    }

    private static void applyLegacyWeaponBaseRoot(Minecraft minecraft, PoseStack poseStack, float partialTick,
            float turnMagnitude, float swayMagnitude, float swayPeriod, float screenUnit) {
        LocalPlayer player = minecraft.player;
        if (player == null) {
            return;
        }

        // ItemInHandRenderer#renderHandsWithItems has already installed these two default arm rotations.
        float armPitch = Mth.lerp(partialTick, player.xBobO, player.xBob);
        float armYaw = Mth.lerp(partialTick, player.yBobO, player.yBob);
        float vanillaPitch = (player.getViewXRot(partialTick) - armPitch) * 0.1F;
        float vanillaYaw = (player.getViewYRot(partialTick) - armYaw) * 0.1F;
        LegacyPoseRotations.rotateYDegrees(poseStack, -vanillaYaw);
        LegacyPoseRotations.rotateXDegrees(poseStack, -vanillaPitch);

        if (minecraft.getCameraEntity() == player) {
            undoVanillaViewBob(minecraft, player, poseStack, partialTick);
            undoVanillaHurtBob(minecraft, player, poseStack, partialTick);
        }

        applyLegacyCameraMotion(player, poseStack, partialTick, turnMagnitude, swayMagnitude, swayPeriod, screenUnit);
    }

    private static void applyLegacyCameraMotion(LocalPlayer player, PoseStack poseStack, float partialTick,
            float turnMagnitude, float swayMagnitude, float swayPeriod, float screenUnit) {
        float armPitch = Mth.lerp(partialTick, player.xBobO, player.xBob);
        float armYaw = Mth.lerp(partialTick, player.yBobO, player.yBob);
        LegacyPoseRotations.rotateXDegrees(poseStack, (player.getXRot() - armPitch) * 0.1F * turnMagnitude);
        LegacyPoseRotations.rotateYDegrees(poseStack, (player.getYRot() - armYaw) * 0.1F * turnMagnitude);
        LegacyPoseRotations.rotateYDegrees(poseStack, 180.0F);

        float distanceDelta = player.walkDist - player.walkDistO;
        float distanceInterp = -(player.walkDist + distanceDelta * partialTick);
        float camYaw = Mth.lerp(partialTick, player.oBob, player.bob);
        applyLegacyViewBob(poseStack, distanceInterp, camYaw,
                Mth.lerp(partialTick, previousCameraPitch, cameraPitch), swayMagnitude, swayPeriod, screenUnit);
    }

    private static void applyLegacyViewBob(PoseStack poseStack, float distanceInterp, float camYaw,
            float camPitch, float swayMagnitude, float swayPeriod, float screenUnit) {
        float phase = distanceInterp * (float) Math.PI * swayPeriod;
        // Model setup applies screenUnit after this root. Convert root translations to
        // the same units so T(unit * bob) * S(unit) = S(unit) * T(bob).
        poseStack.translate(Mth.sin(phase) * camYaw * 0.5F * swayMagnitude * screenUnit,
                -Math.abs(Mth.cos(phase) * camYaw) * swayMagnitude * screenUnit, 0.0F);
        LegacyPoseRotations.rotateZDegrees(poseStack, Mth.sin(phase) * camYaw * 3.0F);
        LegacyPoseRotations.rotateXDegrees(poseStack,
                Math.abs(Mth.cos(phase - 0.2F) * camYaw) * 5.0F);
        LegacyPoseRotations.rotateXDegrees(poseStack, camPitch);
    }

    private static void undoVanillaViewBob(Minecraft minecraft, LocalPlayer player, PoseStack poseStack,
            float partialTick) {
        if (!minecraft.options.bobView().get()) {
            return;
        }
        float distanceDelta = player.walkDist - player.walkDistO;
        float distanceInterp = -(player.walkDist + distanceDelta * partialTick);
        float camYaw = Mth.lerp(partialTick, player.oBob, player.bob);
        float phase = distanceInterp * (float) Math.PI;
        // Match GameRenderer#bobView's float lookup and operation order exactly.
        float roll = Mth.sin(phase) * camYaw * 3.0F;
        float pitch = Math.abs(Mth.cos(phase - 0.2F) * camYaw) * 5.0F;
        float x = Mth.sin(phase) * camYaw * 0.5F;
        float y = -Math.abs(Mth.cos(phase) * camYaw);
        LegacyPoseRotations.rotateXDegrees(poseStack, -pitch);
        LegacyPoseRotations.rotateZDegrees(poseStack, -roll);
        poseStack.translate(-x, -y, 0.0D);
    }

    private static void undoVanillaHurtBob(Minecraft minecraft, LocalPlayer player, PoseStack poseStack,
            float partialTick) {
        float hurt = player.hurtTime - partialTick;
        if (hurt >= 0.0F) {
            hurt /= player.hurtDuration;
            hurt = Mth.sin(hurt * hurt * hurt * hurt * (float) Math.PI);
            float hurtDirection = player.getHurtDir();
            float tilt = (float) ((double) (-hurt) * 14.0D * minecraft.options.damageTiltStrength().get());
            LegacyPoseRotations.rotateYDegrees(poseStack, -hurtDirection);
            LegacyPoseRotations.rotateZDegrees(poseStack, -tilt);
            LegacyPoseRotations.rotateYDegrees(poseStack, hurtDirection);
        }
        if (player.isDeadOrDying()) {
            float death = Math.min(player.deathTime + partialTick, 20.0F);
            LegacyPoseRotations.rotateZDegrees(poseStack, -(40.0F - 8000.0F / (death + 200.0F)));
        }
    }

    /** Complete per-renderer ItemRenderWeaponBase#getTurnMagnitude table. */
    private static float turnMagnitude(String legacyName, boolean aiming) {
        if ("gun_folly".equals(legacyName)) {
            return aiming ? 2.0F : 2.5F;
        }
        if (aiming) {
            return switch (legacyName) {
                case "gun_charge_thrower", "gun_drill" -> 0.0F;
                case "gun_stg77" -> 0.5F;
                default -> 2.5F;
            };
        }
        return switch (legacyName) {
            case "gun_mas36", "gun_hangman", "gun_laser_pistol", "gun_laser_pistol_pew_pew",
                    "gun_laser_pistol_morning_glory", "gun_greasegun", "gun_henry", "gun_henry_lincoln",
                    "gun_maresleg", "gun_maresleg_broken", "gun_maresleg_akimbo", "gun_m2",
                    "gun_pepperbox", "gun_minigun", "gun_minigun_lacunae", "gun_spas12",
                    "gun_missile_launcher", "gun_flamer", "gun_flamer_topaz", "gun_flamer_daybreaker",
                    "gun_tesla_cannon", "gun_autoshotgun", "gun_autoshotgun_shredder", "gun_fatman",
                    "gun_double_barrel", "gun_double_barrel_sacred_dragon", "gun_carbine", "gun_am180",
                    "gun_amat", "gun_amat_subtlety", "gun_amat_penance", "gun_drill", "gun_tau",
                    "gun_charge_thrower" -> -0.5F;
            case "gun_heavy_revolver", "gun_heavy_revolver_lilmac", "gun_heavy_revolver_protege", "gun_mk108",
                    "gun_lag", "gun_n_i_4_n_i", "gun_flaregun", "gun_panzerschreck", "gun_liberator",
                    "gun_autoshotgun_sexy", "gun_autoshotgun_heretic", "gun_quadro", "gun_uzi",
                    "gun_uzi_akimbo", "gun_lasrifle", "gun_stinger", "gun_star_f", "gun_star_f_akimbo",
                    "gun_chemthrower", "gun_g3", "gun_g3_zebra", "gun_aberrator", "gun_aberrator_eott",
                    "gun_minigun_dual", "gun_stg77", "gun_light_revolver_dani", "gun_light_revolver",
                    "gun_light_revolver_atlas", "gun_bolter", "gun_coilgun", "gun_congolake" -> -0.25F;
            default -> 2.75F;
        };
    }
}
