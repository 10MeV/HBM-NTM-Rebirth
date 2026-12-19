package com.hbm.ntm.client.renderer;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.api.item.Crosshair;
import com.hbm.ntm.client.ClientHbmPlayerProperties;
import com.hbm.ntm.armor.jetpack.JetpackFlight;
import com.hbm.ntm.armor.jetpack.JetpackGuns;
import com.hbm.ntm.armor.jetpack.JetpackPart;
import com.hbm.ntm.armor.jetpack.JetpackPartItem;
import com.hbm.ntm.armor.jetpack.ModularJetpackItem;
import com.hbm.ntm.client.obj.ObjArmorModels;
import com.hbm.ntm.client.obj.ObjWeaponModels;
import com.hbm.ntm.client.plume.JetpackExhaust;
import com.hbm.ntm.client.plume.PlumeLibrary;
import com.hbm.ntm.client.render.HbmRenderFrameFlags;
import com.hbm.ntm.client.render.LegacyModelViewRenderContext;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.hbm.ntm.client.render.shader.HbmShaderCompatibilityDetector;
import com.hbm.ntm.player.HbmPlayerProperties;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.ArrayDeque;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

/** ModelJetpackModular and JetpackPart use the same OBJ with distinct item and worn transforms. */
public final class ModularJetpackRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation BASE = texture("base");
    private static final ResourceLocation TANK = texture("tank");
    private static final ResourceLocation ENGINE = texture("thruster");
    private static final ResourceLocation LARGE = texture("thruster_large");
    private static final ResourceLocation STABILIZER = texture("stabilizer");
    private static final ResourceLocation WINGS = texture("wings");
    private static final ResourceLocation LMG = texture("lmg");
    private static final ResourceLocation HMG = texture("hmg");
    private static final ResourceLocation LASER = texture("laser");
    private static final ResourceLocation ROCKET = texture("rocket");
    private static final ResourceLocation BOMB = texture("bomb");

    private static final ArrayDeque<GlideScope> GLIDER_POSES = new ArrayDeque<>();
    private static final ArrayDeque<GlideScope> FREE_GLIDER_POSES = new ArrayDeque<>();
    private static final Matrix4f RETICLE = new Matrix4f();

    private static final class GlideScope {
        private Player player;
        private PoseStack stack;
        private PoseStack.Pose pose;
    }

    private static void releaseGlide() {
        GlideScope scope = GLIDER_POSES.pop();
        scope.player = null;
        scope.stack = null;
        scope.pose = null;
        FREE_GLIDER_POSES.push(scope);
    }

    public static void beginGlide(Player player, PoseStack pose, float partial) {
        // A canceled or failed render can omit Post. Never reuse its expired owner.
        while (!GLIDER_POSES.isEmpty() && !GLIDER_POSES.peek().stack.poseStack.contains(GLIDER_POSES.peek().pose)) {
            releaseGlide();
        }
        if (!HbmPlayerProperties.isJetpackGliding(player) || !ModularJetpackItem.equipped(player)) return;
        if (RenderSystem.getProjectionMatrix().m33() != 0 && !HbmShaderCompatibilityDetector.isRenderingShadowPass()) return;
        // RenderPlayerEvent now starts at the feet. Keep the pivot one unit above that origin.
        pose.pushPose();
        GlideScope scope = FREE_GLIDER_POSES.poll();
        if (scope == null) scope = new GlideScope();
        scope.player = player;
        scope.stack = pose;
        scope.pose = pose.last();
        GLIDER_POSES.push(scope);
        JetpackExhaust.applyGlide(player, pose, partial);
    }

    public static void endGlide(PoseStack pose) {
        GlideScope scope = GLIDER_POSES.peek();
        if (scope != null && scope.stack == pose && scope.pose == pose.last()) {
            releaseGlide();
            pose.popPose();
        }
    }

    private static boolean ownsGlide(Player player, PoseStack pose) {
        GlideScope scope = GLIDER_POSES.peek();
        // LivingEntityRenderer pushes its own child pose between Pre and setupRotations.
        return scope != null && scope.player == player && scope.stack == pose && pose.poseStack.contains(scope.pose);
    }

    /** Only PlayerRenderer.setupRotations uses this filter; keep actual swim state and limb animation. */
    public static float swimForBodyRotation(float original, Player player, PoseStack pose) {
        return ownsGlide(player, pose) ? 0 : original;
    }

    /** The DIY pose already rotates the whole player, including the attached pack and its nozzles. */
    public static boolean fallFlyingForBodyRotation(boolean original, Player player, PoseStack pose) {
        return !ownsGlide(player, pose) && original;
    }

    /** RenderOverhead#renderJetpackCrosshairs. The weather pass already supplies the camera view. */
    public static void renderReticle(Player player, ResourceLocation texture, float partial) {
        if (player.onGround() || player.getAbilities().flying || player.isPassenger()
                || !ModularJetpackItem.equipped(player) || !HbmPlayerProperties.isBackpackEnabled(player)
                || !ClientHbmPlayerProperties.shouldRenderHud() || HbmShaderCompatibilityDetector.isRenderingShadowPass()) return;
        float radians = (float) Math.PI / 180;
        Matrix4f pose = RETICLE.rotationY(-player.getViewYRot(partial) * radians)
                .rotateX(-(float) JetpackFlight.pitch(player, partial) * radians);
        Crosshair cross = Crosshair.L_BOX;
        float u = (cross.textureX() + 1) / 256F, v = (cross.textureY() + 1) / 256F;
        float size = (cross.size() - 2) / 256F;
        RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
        RenderSystem.setShaderTexture(0, texture);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        Tesselator tess = Tesselator.getInstance();
        BufferBuilder builder = tess.getBuilder();
        builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
        builder.vertex(pose, 1, -1, 10).color(0, 255, 0, 255).uv(u + size, v).endVertex();
        builder.vertex(pose, -1, -1, 10).color(0, 255, 0, 255).uv(u, v).endVertex();
        builder.vertex(pose, -1, 1, 10).color(0, 255, 0, 255).uv(u, v + size).endVertex();
        builder.vertex(pose, 1, 1, 10).color(0, 255, 0, 255).uv(u + size, v + size).endVertex();
        tess.end();
        RenderSystem.enableCull();
        RenderSystem.depthMask(Minecraft.useShaderTransparency());
        RenderSystem.disableBlend();
    }

    private ModularJetpackRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    private static class Holder {
        private static final ModularJetpackRenderer INSTANCE = new ModularJetpackRenderer();
    }

    public static void register(Consumer<IClientItemExtensions> out) {
        LegacyItemRendererBridge.accept(out, () -> Holder.INSTANCE);
    }

    private static ResourceLocation texture(String name) {
        return new ResourceLocation(HbmNtm.MOD_ID, "textures/models/jetpack/jetpack_" + name + ".png");
    }

    public static void renderEquipped(Player player, ItemStack pack, HumanoidModel<?> humanoid, PoseStack pose,
                                      MultiBufferSource buffer, int light, float partial) {
        JetpackFlight.State state = HbmPlayerProperties.jetpack(player);
        pose.pushPose();
        try {
            // ModelRendererJetpack has a zero origin. Parent already owns the crouch and body rotation.
            humanoid.body.translateAndRotate(pose);
            float scale = LegacyAccessoryRenderHelper.BIPED_MODEL_SCALE;
            pose.scale(scale, scale, scale);
            try (var ignored = HbmRenderFrameFlags.tryEnterEntityModel(buffer)) {
                drawPack(pack, pose, buffer, light, OverlayTexture.NO_OVERLAY,
                        12 * (1 - state.extension(partial)), JetpackGuns.bombs(pack));
            }
            if (state.powered() && PlumeLibrary.collecting() && player.isAlive() && !player.isPassenger()
                    && !player.isSpectator() && !LegacyModelViewRenderContext.isActive()) {
                JetpackExhaust.render(player, pack, state, pose, partial);
            }
        } finally {
            pose.popPose();
        }
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose, MultiBufferSource buffer,
                             int light, int overlay) {
        pose.pushPose();
        try {
            LegacyObjArmorRenderer.applyLegacyItemBaseTransform(context, pose);
            boolean gui = context == ItemDisplayContext.GUI;
            if (stack.getItem() instanceof JetpackPartItem item) {
                if (gui) pose.translate(5, 13, 0);
                else {
                    pose.translate(1, 2, 1);
                    scale(pose, 0.25F);
                }
                LegacyPoseRotations.rotateXDegrees(pose, 180);
                drawPartItem(item.part, pose, buffer, light, overlay);
            } else {
                if (gui) {
                    scale(pose, 1.125F);
                    pose.translate(3, -13, 0);
                } else {
                    pose.translate(0, -6, 1);
                    scale(pose, 0.375F);
                }
                LegacyPoseRotations.rotateXDegrees(pose, 180);
                pose.translate(0, -24, 0);
                scale(pose, 0.5625F);
                drawPack(stack, pose, buffer, light, overlay, 12, 2);
            }
        } finally {
            pose.popPose();
        }
    }

    private static void drawPartItem(JetpackPart part, PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
        switch (part) {
            case TANK_COALGAS, TANK_KEROSENE, TANK_JETFUEL -> {}
            case EXTENSION_TANKS -> offset(pose, 3, -2, 0.875F);
            case THRUSTERS -> scale(pose, 0.75F);
            case THRUSTER_LARGE -> offset(pose, 0, -0.5, 0.625F);
            case STABILIZER -> offset(pose, 1, -0.5, 0.75F);
            case WINGS -> offset(pose, -1, 2, 0.75F);
            case WINGS_LMG, WINGS_HMG -> offset(pose, -4.5, 6, 0.625F);
            case WINGS_LASER -> offset(pose, -2.5, 3, 0.75F);
            case WINGS_ROCKET -> offset(pose, -3, 5, 0.6875F);
            case WINGS_BOMB -> offset(pose, -4, 5, 0.625F);
        }
        drawComponent(part, pose, buffer, light, overlay, 12, 2);
        render("Base", BASE, pose, buffer, light, overlay);
    }

    private static void drawPack(ItemStack stack, PoseStack pose, MultiBufferSource buffer, int light, int overlay,
                                 float folded, int bombs) {
        render("Base", BASE, pose, buffer, light, overlay);
        drawComponent(JetpackPart.in(stack, JetpackPart.Slot.ENGINE), pose, buffer, light, overlay, folded, bombs);
        JetpackPart tank = JetpackPart.in(stack, JetpackPart.Slot.TANK);
        if (tank != null) {
            drawComponent(JetpackPart.EXTENSION_TANKS.installed(stack) ? JetpackPart.EXTENSION_TANKS : tank,
                    pose, buffer, light, overlay, folded, bombs);
        }
        drawComponent(JetpackPart.in(stack, JetpackPart.Slot.FLIGHT), pose, buffer, light, overlay, folded, bombs);
    }

    private static void drawComponent(JetpackPart part, PoseStack pose, MultiBufferSource buffer, int light, int overlay,
                                      float folded, int bombs) {
        if (part == null) return;
        switch (part) {
            case TANK_COALGAS, TANK_KEROSENE, TANK_JETFUEL, EXTENSION_TANKS -> {
                render("Tank", TANK, pose, buffer, light, overlay);
                if (part == JetpackPart.EXTENSION_TANKS) render("ExtensionTanks", TANK, pose, buffer, light, overlay);
            }
            case THRUSTERS -> render("Thrusters", ENGINE, pose, buffer, light, overlay);
            case THRUSTER_LARGE -> render("ThrusterLarge", LARGE, pose, buffer, light, overlay);
            case STABILIZER -> render("Stabilizer", STABILIZER, pose, buffer, light, overlay);
            default -> {
                wing(part, true, folded, pose, buffer, light, overlay);
                wing(part, false, folded, pose, buffer, light, overlay);
                if (part == JetpackPart.WINGS_BOMB) {
                    if (bombs >= 2) bomb(23 - folded, pose, buffer, light, overlay);
                    if (bombs >= 1) bomb(folded - 23, pose, buffer, light, overlay);
                }
            }
        }
    }

    private static void wing(JetpackPart part, boolean left, float folded, PoseStack pose, MultiBufferSource buffer,
                             int light, int overlay) {
        pose.pushPose();
        pose.translate(left ? -folded : folded, 0, 0);
        render(left ? "WingLeft" : "WingRight", WINGS, pose, buffer, light, overlay);
        switch (part) {
            case WINGS_LMG -> render(left ? "LMGLeft" : "LMGRight", LMG, pose, buffer, light, overlay);
            case WINGS_HMG -> render(left ? "HMGLeft" : "HMGRight", HMG, pose, buffer, light, overlay);
            case WINGS_LASER -> render(left ? "LaserLeft" : "LaserRight", LASER, pose, buffer, light, overlay);
            case WINGS_ROCKET -> render(left ? "RocketLeft" : "RocketRight", ROCKET, pose, buffer, light, overlay);
            case WINGS_BOMB -> render(left ? "BombLeft" : "BombRight", BOMB, pose, buffer, light, overlay);
            default -> {}
        }
        pose.popPose();
    }

    private static void bomb(float x, PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
        pose.pushPose();
        pose.translate(x, 3, -3);
        LegacyPoseRotations.rotateXDegrees(pose, 90);
        scale(pose, 3);
        ObjWeaponModels.renderPart(ObjWeaponModels.FATMAN, "MiniNuke", ObjWeaponModels.FATMAN_MININUKE_TEXTURE,
                pose, buffer, light, overlay);
        pose.popPose();
    }

    private static void scale(PoseStack pose, float factor) {
        pose.scale(factor, factor, factor);
    }

    private static void offset(PoseStack pose, double x, double y, float factor) {
        pose.translate(x, y, 0);
        scale(pose, factor);
    }

    private static void render(String group, ResourceLocation texture, PoseStack pose, MultiBufferSource buffer,
                               int light, int overlay) {
        ObjArmorModels.renderPart(ObjArmorModels.JETPACK, group, texture, pose, buffer, light, overlay);
    }
}
