package com.hbm.ntm.client.guide;

import com.google.gson.JsonObject;
import com.hbm.inventory.material.MaterialShapes;
import com.hbm.inventory.material.Mats;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.LegacyDoorRegistry;
import com.hbm.ntm.block.SemiconductorMachineKind;
import com.hbm.ntm.blockentity.EuvLithographyBlockEntity;
import com.hbm.ntm.client.obj.LegacyBeamRenderer;
import com.hbm.ntm.client.obj.LegacyTexturedQuadRenderer;
import com.hbm.ntm.client.obj.LegacyTexturedRenderMode;
import com.hbm.ntm.client.obj.LegacyWavefrontModel;
import com.hbm.ntm.client.obj.ObjAnimatedScenes;
import com.hbm.ntm.client.obj.ObjMachineModels;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.hbm.ntm.client.render.LegacyFixedFunctionLighting;
import com.hbm.ntm.client.renderer.FoundryRenderer;
import com.hbm.ntm.client.renderer.GenericDoorRenderer;
import com.hbm.ntm.item.LaserWavelength;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.IdentityHashMap;
import java.util.Map;

/** Source ITileActorRenderer branches; geometry, selections and beams use the shared libraries. */
public final class JarActorRenderer {
    private static final int LIGHT = LightTexture.FULL_BRIGHT, OVERLAY = OverlayTexture.NO_OVERLAY;
    private static final ResourceLocation LAVA = new ResourceLocation(HbmNtm.MOD_ID, "textures/models/machines/lava.png");
    private static final Map<LegacyWavefrontModel, Map<String, LegacyWavefrontModel.SelectionHandle>> PARTS = new IdentityHashMap<>();
    private JarActorRenderer() { }
    private static void part(LegacyWavefrontModel model, ResourceLocation texture, String name, PoseStack pose, MultiBufferSource buffer,
            LegacyTexturedRenderMode mode) {
        var selection = PARTS.computeIfAbsent(model, m -> new java.util.HashMap<>()).computeIfAbsent(name, model::prepareRenderOnlyInCallOrder);
        if (mode == LegacyTexturedRenderMode.LIGHTMAP_ONLY_CUTOUT_NO_CULL) {
            try (var lighting = LegacyFixedFunctionLighting.suspend()) {
                model.renderOnlyInCallOrder(texture, pose, buffer, LIGHT, OVERLAY, selection, mode);
            }
        } else model.renderOnlyInCallOrder(texture, pose, buffer, LIGHT, OVERLAY, selection, mode);
    }
    private static void part(LegacyWavefrontModel model, ResourceLocation texture, String name, PoseStack pose, MultiBufferSource buffer) {
        part(model, texture, name, pose, buffer, LegacyTexturedRenderMode.CUTOUT_CULL);
    }
    private static void all(LegacyWavefrontModel model, PoseStack pose, MultiBufferSource buffer) {
        model.renderAll(pose, buffer, LIGHT, OVERLAY, LegacyTexturedRenderMode.CUTOUT_CULL);
    }
    public static int materialColor(JsonObject tile) {
        if (tile == null || !tile.has("type") || tile.get("type").isJsonNull()) return 0xFFFFFF;
        String name = tile.get("type").getAsString();
        return Mats.matByName.entrySet().stream().filter(e -> e.getKey().equalsIgnoreCase(name))
                .map(e -> e.getValue().moltenColor).findFirst().orElseThrow(() -> new IllegalArgumentException("Unknown tutorial material: " + name));
    }
    public static void render(JarTimeline.Actor actor, JarTimeline timeline, JarDisplayWorld world, PoseStack pose, MultiBufferSource buffer) {
        if (actor.renderer.equals("panel")) return;
        pose.pushPose();
        try {
            double x = actor.number("x"), y = actor.number("y"), z = actor.number("z");
            float interp = timeline.interpolation();
            if (actor.renderer.equals("black_hole_compressor")) {
                // The static scene starts at the north-west corner of the 7 x 5 x 7 housing.
                pose.translate(x, y, z);
                ObjAnimatedScenes.get(ObjAnimatedScenes.BLACK_HOLE_COMPRESSOR_STATIC)
                        .render(0, pose, buffer, LIGHT, OVERLAY);
                return;
            }
            if (actor.renderer.equals("semiconductor")) {
                // North-facing scene origins are block corners, before the legacy half-block pivot.
                pose.translate(x, y, z);
                String machine = actor.data.get("machine").getAsString();
                var scene = ObjAnimatedScenes.get(machine.equals("EUV_LITHOGRAPHY") ? ObjAnimatedScenes.EUV
                        : SemiconductorMachineKind.valueOf(machine).scene());
                if (actor.flag("interrupted")) scene.renderInterrupted(
                        EuvLithographyBlockEntity.alarmLampLit((long) actor.age(timeline)), pose, buffer, LIGHT, OVERLAY);
                else scene.render(0, pose, buffer, LIGHT, OVERLAY);
                return;
            }
            if (actor.renderer.equals("foundry")) {
                BlockPos pos = BlockPos.containing(x, y, z);
                JsonObject tile = world.tile(pos);
                if (tile == null) return;
                pose.translate(x, y, z);
                var slots = tile.getAsJsonArray("slots");
                ItemStack mold = slots.get(0).isJsonNull() ? ItemStack.EMPTY : GuideStackResolver.resolve(slots.get(0).getAsJsonObject());
                ItemStack output = slots.get(1).isJsonNull() ? ItemStack.EMPTY : GuideStackResolver.resolve(slots.get(1).getAsJsonObject());
                FoundryRenderer.renderPreviewCasting(tile.get("kind").getAsString(), mold, output,
                        tile.get("amount").getAsInt(), materialColor(tile), pose, buffer);
                return;
            }
            pose.translate(x + .5, y, z + .5);
            if (actor.renderer.equals("sliding_seal_door")) {
                float progress = Mth.clamp(actor.age(timeline) / LegacyDoorRegistry.SLIDING_SEAL_DOOR.timeToOpen(), 0F, 1F);
                if (actor.flag("closing")) progress = 1 - progress;
                else if (!actor.flag("opening")) progress = 0;
                GenericDoorRenderer.renderSeal(progress, pose, buffer, LIGHT, LIGHT, OVERLAY);
                return;
            }
            float rotation = switch ((int) actor.number("rotation")) { case 5 -> 90; case 2 -> 180; case 4 -> 270; default -> 0; };
            if (actor.renderer.equals("crucible")) {
                JsonObject tile = world.tile(BlockPos.containing(x, y, z));
                if (tile == null) return;
                // BlockDummyable.offset is 10; 12 is the first core metadata value, not the offset.
                int meta = tile.get("meta").getAsInt() - 10;
                LegacyPoseRotations.rotateYDegrees(pose, switch (meta) { case 3 -> 270; case 2 -> 90; case 4 -> 180; default -> 0; });
                all(ObjMachineModels.CRUCIBLE_LEGACY, pose, buffer);
                int mass = tile.getAsJsonArray("recipe").asList().stream().mapToInt(e -> e.getAsJsonObject().get("amount").getAsInt()).sum();
                if (mass > 0) {
                    double level = .5 + .875 * mass / MaterialShapes.BLOCK.q(32);
                    try (var lighting = LegacyFixedFunctionLighting.suspend()) {
                        LegacyTexturedQuadRenderer.quadDirect(LAVA, pose, buffer, LIGHT, OVERLAY,
                                LegacyTexturedRenderMode.LIGHTMAP_ONLY_CUTOUT_NO_CULL, 0, 1, 0,
                                -1, level, -1, 0, 0, -1, level, 1, 0, 1,
                                1, level, 1, 1, 1, 1, level, -1, 1, 0, 0xFFFFFF, 255);
                    }
                }
                return;
            }
            // ActorBurner intentionally ignores rotation, unlike its real-world renderer.
            if (!actor.renderer.equals("oilburner")) LegacyPoseRotations.rotateYDegrees(pose, rotation);
            float spin = Mth.lerp(interp, (float) actor.number("lastSpin"), (float) actor.number("spin"));
            switch (actor.renderer) {
                case "gascent" -> {
                    part(ObjMachineModels.GASCENT, ObjMachineModels.GASCENT_TEXTURE, "Centrifuge", pose, buffer);
                    part(ObjMachineModels.GASCENT, ObjMachineModels.GASCENT_TEXTURE, "Flag", pose, buffer);
                }
                case "silex" -> all(ObjMachineModels.SILEX, pose, buffer);
                case "oilburner" -> all(ObjMachineModels.OILBURNER_LEGACY, pose, buffer);
                case "fel" -> {
                    all(ObjMachineModels.FEL, pose, buffer);
                    int mode = (int) actor.number("mode"), length = (int) actor.number("length");
                    if (mode > 0 && mode < 6) {
                        int color = LaserWavelength.byOrdinal(mode).guiColor();
                        long time = Minecraft.getInstance().level.getGameTime();
                        if (color == 0) color = java.awt.Color.HSBtoRGB(time / 50F, .5F, .1F) & 0xFFFFFF;
                        pose.translate(0, 1.5, -1.5);
                        LegacyBeamRenderer.solidBeamWithDepth(pose, buffer, 0, 0, -length - 1,
                                LegacyBeamRenderer.WaveType.SPIRAL, color, color, 0, 1, 0, 2, .0625F);
                        LegacyBeamRenderer.solidBeamWithDepth(pose, buffer, 0, 0, -length - 1,
                                LegacyBeamRenderer.WaveType.RANDOM, color, color, (int) (time % 1000 / 2), length / 2 + 1, .0625F, 2, .0625F);
                    }
                }
                case "fensu" -> {
                    var model = ObjMachineModels.FENSU_LEGACY; var texture = ObjMachineModels.FENSU_TEXTURE;
                    part(model, texture, "Base", pose, buffer);
                    pose.translate(0, 2.5, 0); LegacyPoseRotations.rotateXDegrees(pose, spin); pose.translate(0, -2.5, 0);
                    part(model, texture, "Disc", pose, buffer);
                    // Source actor keeps lighting/culling for Lights; the world BER has different semantics.
                    part(model, texture, "Lights", pose, buffer);
                }
                case "firebox" -> {
                    var model = ObjMachineModels.FIREBOX_LEGACY; var texture = ObjMachineModels.machineTexture("firebox");
                    part(model, texture, "Main", pose, buffer);
                    pose.pushPose();
                    pose.translate(1.375, 0, .375);
                    LegacyPoseRotations.rotateYDegrees(pose, -Mth.lerp(interp, (float) actor.number("lastAngle"), (float) actor.number("angle")));
                    pose.translate(-1.375, 0, -.375); part(model, texture, "Door", pose, buffer); pose.popPose();
                    part(model, texture, actor.flag("isOn") ? "InnerBurning" : "InnerEmpty", pose, buffer,
                            actor.flag("isOn") ? LegacyTexturedRenderMode.LIGHTMAP_ONLY_CUTOUT_NO_CULL : LegacyTexturedRenderMode.CUTOUT_CULL);
                }
                case "stirling" -> {
                    var model = ObjMachineModels.STIRLING;
                    var texture = actor.number("type") == 0 ? ObjMachineModels.STIRLING_TEXTURE
                            : actor.number("type") == 2 ? ObjMachineModels.STIRLING_CREATIVE_TEXTURE : ObjMachineModels.STIRLING_STEEL_TEXTURE;
                    part(model, texture, "Base", pose, buffer);
                    if (actor.flag("hasCog")) {
                        pose.pushPose(); pose.translate(0, 1.375, 0); LegacyPoseRotations.rotateZDegrees(pose, -spin);
                        pose.translate(0, -1.375, 0); part(model, texture, "Cog", pose, buffer); pose.popPose();
                    }
                    pose.pushPose(); pose.translate(0, 1.375, .25); LegacyPoseRotations.rotateXDegrees(pose, spin * 2 + 3);
                    pose.translate(0, -1.375, -.25); part(model, texture, "CogSmall", pose, buffer); pose.popPose();
                    pose.translate(Math.sin(spin * Math.PI / 90D) * .25 + .125, 0, 0);
                    part(model, texture, "Piston", pose, buffer);
                }
                default -> throw new IllegalArgumentException("Unknown tutorial renderer: " + actor.renderer);
            }
        } finally { pose.popPose(); }
    }
}
