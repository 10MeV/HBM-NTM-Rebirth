package com.hbm.ntm.client.renderer;

import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.hbm.ntm.block.TrinketVariant;
import com.hbm.ntm.blockentity.TrinketBlockEntity;
import com.hbm.ntm.client.obj.ObjModelPart;
import com.hbm.ntm.client.obj.ObjTrinketModels;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class TrinketBlockEntityRenderer implements BlockEntityRenderer<TrinketBlockEntity> {
    private static final ObjModelPart BOBBLEHEAD_SOCKET = trinketPart("bobble_socket", RenderType.solid());
    private static final ObjModelPart BOBBLEHEAD_PELLET = trinketPart("bobble_pellet", RenderType.cutout());
    private static final ObjModelPart BOBBLEHEAD_FUMO = trinketPart("bobble_fumo", RenderType.cutout());
    private static final ObjModelPart BOBBLEHEAD_DRILLGON = trinketPart("bobble_drillgon", RenderType.cutout());
    private static final ObjModelPart SNOWGLOBE_SOCKET = trinketPart("snowglobe_socket", RenderType.solid());
    private static final ObjModelPart SNOWGLOBE_GLASS = translucentTrinketPart("snowglobe_glass");
    private static final Map<String, ObjModelPart> BOBBLEHEAD_MODELS = new HashMap<>();
    private static final Map<String, ObjModelPart> SNOWGLOBE_FEATURES = new HashMap<>();
    private static final Map<String, ObjModelPart> PLUSHIE_MODELS = new HashMap<>();

    static {
        for (String texture : new String[]{
                "vaultboy", "hbm", "frizzle", "vt", "doctor17ph", "thebluehat", "pheo", "adam29",
                "vaer", "nos", "cirno", "microwave", "peep", "mellowrpg8", "abel"
        }) {
            BOBBLEHEAD_MODELS.put(texture, trinketPart("bobble_classic_" + texture, RenderType.cutout()));
        }
        for (String feature : new String[]{"rivetcity", "tenpennytower", "lucky38", "sierramadre", "prydwen"}) {
            SNOWGLOBE_FEATURES.put(feature, trinketPart("snowglobe_" + feature, RenderType.solid()));
        }
        PLUSHIE_MODELS.put("yomi", trinketPart("plushie_yomi", RenderType.cutout()));
        PLUSHIE_MODELS.put("numbernine", trinketPart("plushie_numbernine", RenderType.cutout()));
        PLUSHIE_MODELS.put("hundun", trinketPart("plushie_hundun", RenderType.cutout()));
        PLUSHIE_MODELS.put("derg", trinketPart("plushie_derg", RenderType.cutout()));
    }

    public TrinketBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public int getViewDistance() {
        return LegacyBlockEntityRenderDistances.machine();
    }

    public static void registerAdditionalModels() {
        // Loading this class initializes the ObjModelPart registry entries used by ObjModelLibrary.
    }

    @Override
    public boolean shouldRender(TrinketBlockEntity blockEntity, Vec3 cameraPos) {
        return blockEntity.variant() > 0
                && BlockEntityRenderer.super.shouldRender(blockEntity, cameraPos)
                && LegacyBlockEntityRenderCulling.shouldRenderMachine(blockEntity, getViewDistance());
    }

    @Override
    public void render(TrinketBlockEntity blockEntity, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        TrinketVariant.Kind kind = blockEntity.kind();
        int variant = blockEntity.variant();
        if (variant <= 0) {
            return;
        }
        if (!LegacyBlockEntityRenderCulling.shouldRenderMachine(blockEntity, getViewDistance())) {
            return;
        }
        try (var cullingScope = LegacyBlockEntityRenderCulling.recordMachineSubmissionScope(blockEntity)) {
            int modelLight = LegacyRenderLighting.resolveBlockEntityLight(blockEntity, packedLight);

            poseStack.pushPose();
            poseStack.translate(0.5D, 0.0D, 0.5D);
            LegacyPoseRotations.rotateYDegrees(poseStack, -(blockEntity.yawDegrees() + 90.0F));

            renderTrinket(kind, variant, blockEntity.squishTimer(), partialTick, poseStack, buffer,
                    blockEntity.getBlockState(), modelLight, packedOverlay);

            poseStack.popPose();
        }
    }

    public static void renderTrinket(TrinketVariant.Kind kind, int variant, int squishTimer, float partialTick,
            PoseStack poseStack, MultiBufferSource buffer, BlockState state, int packedLight, int packedOverlay) {
        switch (kind) {
            case BOBBLEHEAD -> renderBobblehead(variant, poseStack, buffer, state, packedLight, packedOverlay);
            case SNOWGLOBE -> renderSnowglobe(variant, poseStack, buffer, state, packedLight, packedOverlay);
            case PLUSHIE -> renderPlushie(squishTimer, partialTick, variant, poseStack, buffer, state, packedLight,
                    packedOverlay);
        }
    }

    private static void renderBobblehead(int variant, PoseStack poseStack, MultiBufferSource buffer, BlockState state,
            int packedLight, int packedOverlay) {
        poseStack.pushPose();
        poseStack.scale(0.25F, 0.25F, 0.25F);
        renderPart(BOBBLEHEAD_SOCKET, poseStack, buffer, state, packedLight, packedOverlay);
        String type = TrinketVariant.name(TrinketVariant.Kind.BOBBLEHEAD, variant);
        switch (type) {
            case "PU238" -> renderPart(BOBBLEHEAD_PELLET, poseStack, buffer, state, packedLight, packedOverlay);
            case "UFFR" -> renderPart(BOBBLEHEAD_FUMO, poseStack, buffer, state, packedLight, packedOverlay);
            case "DRILLGON" -> renderPart(BOBBLEHEAD_DRILLGON, poseStack, buffer, state, packedLight, packedOverlay);
            default -> {
                ObjModelPart model = BOBBLEHEAD_MODELS.get(TrinketVariant.texture(TrinketVariant.Kind.BOBBLEHEAD, variant));
                if (model != null) {
                    renderPart(model, poseStack, buffer, state, packedLight, packedOverlay);
                }
            }
        }
        poseStack.popPose();
    }

    private static void renderSnowglobe(int variant, PoseStack poseStack, MultiBufferSource buffer, BlockState state,
            int packedLight, int packedOverlay) {
        poseStack.pushPose();
        poseStack.scale(0.0625F, 0.0625F, 0.0625F);
        renderPart(SNOWGLOBE_SOCKET, poseStack, buffer, state, packedLight, packedOverlay);
        ObjModelPart feature = SNOWGLOBE_FEATURES.get(TrinketVariant.modelSuffix(TrinketVariant.Kind.SNOWGLOBE, variant));
        if (feature != null) {
            renderPart(feature, poseStack, buffer, state, packedLight, packedOverlay);
        }
        renderSnowglobeLabel(variant, poseStack, buffer, packedLight);
        renderPart(SNOWGLOBE_GLASS, poseStack, buffer, state, packedLight, packedOverlay);
        poseStack.popPose();
    }

    private static void renderSnowglobeLabel(int variant, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight) {
        String label = TrinketVariant.snowglobeLabel(variant);
        if ("NONE".equals(label)) {
            return;
        }
        label = net.minecraft.network.chat.Component.translatable(
                TrinketVariant.displayKey(TrinketVariant.Kind.SNOWGLOBE, variant)).getString();
        Font font = Minecraft.getInstance().font;
        poseStack.pushPose();
        poseStack.translate(4.025D, 0.5D, 0.0D);
        poseStack.scale(0.05F, -0.05F, 0.05F);
        poseStack.translate(0.0D, -font.lineHeight / 2.0D, font.width(label) * 0.5D);
        LegacyPoseRotations.rotateYDegrees(poseStack, 90.0F);
        poseStack.translate(0.0D, 1.0D, 0.0D);
        font.drawInBatch(label, 0.0F, 0.0F, 0xFFFFFF, false, poseStack.last().pose(),
                buffer, Font.DisplayMode.NORMAL, 0, packedLight);
        poseStack.popPose();
    }

    private static void renderPlushie(int squishTimer, float partialTick, int variant, PoseStack poseStack,
            MultiBufferSource buffer, BlockState state, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        if (squishTimer > 0) {
            double squish = Math.max(0.0D, squishTimer - partialTick);
            poseStack.scale(1.0F, (float) (1.0D + (-(Math.sin(squish)) * squish) * 0.025D), 1.0F);
        }

        String suffix = TrinketVariant.modelSuffix(TrinketVariant.Kind.PLUSHIE, variant).toLowerCase(Locale.ROOT);
        float scale = switch (suffix) {
            case "yomi" -> 0.5F;
            case "numbernine" -> 0.75F;
            default -> 1.0F;
        };
        poseStack.scale(scale, scale, scale);

        if (suffix.equals("teto") || suffix.equals("fato")) {
            poseStack.scale(suffix.equals("fato")?1F:.5F,.5F,suffix.equals("fato")?1F:.5F);
            com.hbm.ntm.dyson.client.DysonPlushie.MODEL.renderAll(squishTimer>6 ? com.hbm.ntm.dyson.client.DysonPlushie.SQUISHED : com.hbm.ntm.dyson.client.DysonPlushie.TEXTURE,
                    poseStack,buffer,packedLight,packedOverlay);
        }
        ObjModelPart model = PLUSHIE_MODELS.get(suffix);
        if (model != null) {
            renderPart(model, poseStack, buffer, state, packedLight, packedOverlay);
        }
        poseStack.popPose();
    }

    private static void renderPart(ObjModelPart model, PoseStack poseStack, MultiBufferSource buffer, BlockState state,
            int packedLight, int packedOverlay) {
        model.render(poseStack, buffer, state, packedLight, packedOverlay);
    }

    private static ObjModelPart trinketPart(String name, RenderType renderType) {
        return ObjTrinketModels.part(name, renderType);
    }

    private static ObjModelPart translucentTrinketPart(String name) {
        return ObjTrinketModels.part(name, RenderType.translucent(), true);
    }
}
