package com.hbm.ntm.client.renderer;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.client.obj.ObjWeaponModels;
import com.hbm.ntm.client.obj.LegacyTexturedRenderMode;
import com.hbm.ntm.client.obj.LegacyWavefrontModel;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.hbm.ntm.entity.projectile.DynamiteStickEntity;
import com.hbm.ntm.item.UniversalGrenadeItem;
import com.hbm.ntm.item.UniversalGrenadeItem.Filling;
import com.hbm.ntm.item.UniversalGrenadeItem.Fuze;
import com.hbm.ntm.item.UniversalGrenadeItem.Shell;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/** Exact RenderGrenadeUniversal body-layer order, routed through the shared OBJ backend. */
public final class UniversalGrenadeRenderer extends EntityRenderer<DynamiteStickEntity> {
    private static final ResourceLocation FALLBACK_TEXTURE =
            new ResourceLocation(HbmNtm.MOD_ID, "textures/item/stick_dynamite.png");
    private final ThrownItemRenderer<DynamiteStickEntity> fallback;

    public UniversalGrenadeRenderer(EntityRendererProvider.Context context) {
        super(context);
        fallback = new ThrownItemRenderer<>(context);
        shadowRadius = 0.0F;
    }

    @Override
    public void render(DynamiteStickEntity entity, float yaw, float partialTick, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight) {
        ItemStack stack = entity.getItem();
        if (!(stack.getItem() instanceof UniversalGrenadeItem)) {
            fallback.render(entity, yaw, partialTick, poseStack, buffer, packedLight);
            return;
        }

        Shell shell = UniversalGrenadeItem.getShell(stack);
        Filling filling = UniversalGrenadeItem.getFilling(stack);
        Fuze fuze = UniversalGrenadeItem.getFuze(stack);
        poseStack.pushPose();
        poseStack.scale(0.0625F, 0.0625F, 0.0625F);
        LegacyPoseRotations.rotateYDegrees(poseStack, Mth.lerp(partialTick, entity.yRotO, entity.getYRot()));
        LegacyPoseRotations.rotateXDegrees(poseStack, entity.grenadeSpin(partialTick));
        if (entity.bounceCount() > 0) {
            LegacyPoseRotations.rotateZDegrees(poseStack, -80.0F);
        }
        // ItemRenderGrenade#renderGrenade(stack, null) has additional body
        // transforms; they differ from the ordinary dropped-item context.
        switch (shell) {
            case FRAG, STICK -> poseStack.translate(0.0D, -2.0D, 0.0D);
            case TECH -> {
                poseStack.scale(1.5F, 1.5F, 1.5F);
                poseStack.translate(0.0D, -1.0D, 0.0D);
            }
            case NUKE -> {
                poseStack.scale(1.5F, 1.5F, 1.5F);
                poseStack.translate(0.0D, -3.0D, 0.0D);
            }
        }
        renderBody(shell, filling, fuze, poseStack, buffer, packedLight);
        poseStack.popPose();
        super.render(entity, yaw, partialTick, poseStack, buffer, packedLight);
    }

    static void renderBody(Shell shell, Filling filling, Fuze fuze, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight) {
        String part = switch (shell) {
            case FRAG -> "Frag";
            case STICK -> "Stick";
            case TECH -> "Tech";
            case NUKE -> "Nuka";
        };
        renderBase(part, shellTexture(shell), poseStack, buffer, packedLight);
        renderLayer(part, bodyTexture(shell), filling.bodyColor(), poseStack, buffer, packedLight);
        if (shell == Shell.TECH) {
            renderLayer(part, fuzeTexture(shell), fuze.bandColor(), poseStack, buffer, packedLight);
            // RenderArcFurnace.fullbright disables diffuse light and culling.
            // The source light mask is binary alpha (0/255), so the shared
            // lightmap-only cutout preserves its exact visible pixels.
            renderPart(part, labelTexture(shell), filling.labelColor(), poseStack, buffer, LightTexture.FULL_BRIGHT,
                    LegacyTexturedRenderMode.LIGHTMAP_ONLY_CUTOUT_NO_CULL);
        } else {
            renderLayer(part, labelTexture(shell), filling.labelColor(), poseStack, buffer, packedLight);
            renderLayer(part, fuzeTexture(shell), fuze.bandColor(), poseStack, buffer, packedLight);
        }
    }

    static void renderBase(String part, ResourceLocation texture, PoseStack poseStack, MultiBufferSource buffer,
            int light) {
        renderPart(part, texture, 0xFFFFFF, poseStack, buffer, light, LegacyTexturedRenderMode.CUTOUT_CULL);
    }

    static void renderLayer(String part, ResourceLocation texture, int color, PoseStack poseStack,
            MultiBufferSource buffer, int light) {
        renderPart(part, texture, color, poseStack, buffer, light,
                LegacyTexturedRenderMode.TRANSLUCENT_CULL_DEPTH_WRITE);
    }

    private static void renderPart(String part, ResourceLocation texture, int color, PoseStack poseStack,
            MultiBufferSource buffer, int light, LegacyTexturedRenderMode mode) {
        ObjWeaponModels.GRENADES.renderPart(part, texture, poseStack, buffer, light, OverlayTexture.NO_OVERLAY,
                red(color), green(color), blue(color), 255, false, mode, LegacyWavefrontModel.UvTransform.DEFAULT);
    }

    static ResourceLocation shellTexture(Shell shell) {
        return switch (shell) {
            case FRAG -> ObjWeaponModels.GRENADE_FRAG_TEXTURE;
            case STICK -> ObjWeaponModels.GRENADE_STICK_TEXTURE;
            case TECH -> ObjWeaponModels.GRENADE_TECH_TEXTURE;
            case NUKE -> ObjWeaponModels.GRENADE_NUKA_TEXTURE;
        };
    }

    private static ResourceLocation bodyTexture(Shell shell) {
        return switch (shell) {
            case FRAG -> ObjWeaponModels.GRENADE_FRAG_BODY_TEXTURE;
            case STICK -> ObjWeaponModels.GRENADE_STICK_BODY_TEXTURE;
            case TECH -> ObjWeaponModels.GRENADE_TECH_BODY_TEXTURE;
            case NUKE -> ObjWeaponModels.GRENADE_NUKA_BODY_TEXTURE;
        };
    }

    private static ResourceLocation labelTexture(Shell shell) {
        return switch (shell) {
            case FRAG -> ObjWeaponModels.GRENADE_FRAG_LABEL_TEXTURE;
            case STICK -> ObjWeaponModels.GRENADE_STICK_LABEL_TEXTURE;
            case TECH -> ObjWeaponModels.GRENADE_TECH_LIGHTS_TEXTURE;
            case NUKE -> ObjWeaponModels.GRENADE_NUKA_LABEL_TEXTURE;
        };
    }

    private static ResourceLocation fuzeTexture(Shell shell) {
        return switch (shell) {
            case FRAG -> ObjWeaponModels.GRENADE_FRAG_FUZE_TEXTURE;
            case STICK -> ObjWeaponModels.GRENADE_STICK_FUZE_TEXTURE;
            case TECH -> ObjWeaponModels.GRENADE_TECH_FUZE_TEXTURE;
            case NUKE -> ObjWeaponModels.GRENADE_NUKA_FUZE_TEXTURE;
        };
    }

    private static int red(int color) { return color >> 16 & 255; }
    private static int green(int color) { return color >> 8 & 255; }
    private static int blue(int color) { return color & 255; }

    @Override
    public ResourceLocation getTextureLocation(DynamiteStickEntity entity) {
        return entity.getItem().getItem() instanceof UniversalGrenadeItem
                ? shellTexture(UniversalGrenadeItem.getShell(entity.getItem())) : FALLBACK_TEXTURE;
    }
}
