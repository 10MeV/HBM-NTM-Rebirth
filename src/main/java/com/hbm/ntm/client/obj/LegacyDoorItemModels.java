package com.hbm.ntm.client.obj;

import com.hbm.ntm.block.LegacyDoorRegistry;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;

/** ItemRenderLibraryDoors geometry/common operations; the shared machine BEWLR supplies ItemRenderBase. */
public final class LegacyDoorItemModels {
    private LegacyDoorItemModels() { }

    public static Inventory inventory(String id) {
        return switch (id) {
            case "vault_door" -> new Inventory(-3, 3.5);
            case "secure_access_door" -> new Inventory(-3.75, 2.4);
            case "fire_door" -> new Inventory(-3, 3.5);
            case "sliding_blast_door" -> new Inventory(-2.75, 2.5);
            case "large_vehicle_door" -> new Inventory(-4, 1.8);
            case "water_door", "cargo_door" -> new Inventory(-4, 4);
            case "silo_hatch" -> new Inventory(-2, 2);
            case "silo_hatch_large" -> new Inventory(-2, 1.5);
            case "qe_containment" -> new Inventory(-3.5, 3.8);
            case "qe_sliding_door" -> new Inventory(-3, 5);
            case "round_airlock_door" -> new Inventory(-3.75, 3);
            case "sliding_seal_door" -> new Inventory(-5, 7);
            case "blast_door" -> new Inventory(-3, 3);
            default -> null;
        };
    }

    public static void renderCommon(String id, PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
        int skin = LegacyDoorRegistry.find(id).map(def -> (int) (System.currentTimeMillis() / 1000L
                % Math.max(1, def.skinCount()))).orElse(0);
        LegacyWavefrontModel model;
        ResourceLocation texture;
        switch (id) {
            case "vault_door" -> {
                pose.translate(0, -1, 0);
                texture = switch (skin) {
                    case 3, 4 -> ObjPheoDoorModels.VAULT_DOOR_4_TEXTURE;
                    case 5, 6 -> ObjPheoDoorModels.VAULT_DOOR_S_TEXTURE;
                    default -> ObjPheoDoorModels.VAULT_DOOR_3_TEXTURE;
                };
                part(ObjPheoDoorModels.VAULT_DOOR, "Door", texture, pose, buffer, light, overlay);
                var label = switch (skin) {
                    case 1 -> ObjPheoDoorModels.LABEL_87_TEXTURE;
                    case 2 -> ObjPheoDoorModels.LABEL_106_TEXTURE;
                    case 3 -> ObjPheoDoorModels.LABEL_81_TEXTURE;
                    case 4 -> ObjPheoDoorModels.LABEL_111_TEXTURE;
                    case 5 -> ObjPheoDoorModels.LABEL_2_TEXTURE;
                    case 6 -> ObjPheoDoorModels.LABEL_99_TEXTURE;
                    default -> ObjPheoDoorModels.LABEL_101_TEXTURE;
                };
                part(ObjPheoDoorModels.VAULT_DOOR, "Label", label, pose, buffer, light, overlay);
                return;
            }
            case "silo_hatch", "silo_hatch_large" -> {
                boolean large = id.equals("silo_hatch_large");
                model = large ? ObjDoorModels.SILO_HATCH_LARGE_LEGACY : ObjDoorModels.SILO_HATCH_LEGACY;
                texture = large ? ObjDoorModels.SILO_HATCH_LARGE_TEXTURE : ObjDoorModels.SILO_HATCH_TEXTURE;
                if (large) pose.translate(1, 0, 0);
                LegacyPoseRotations.rotateYDegrees(pose, 90);
                part(model, "Frame", texture, pose, buffer, light, overlay);
                double pivotZ = large ? -2.875 : -1.875;
                pose.translate(0, .875, pivotZ);
                LegacyPoseRotations.rotateXDegrees(pose, -120);
                pose.translate(0, -.875, -pivotZ);
                pose.translate(0, .25, 0);
                part(model, "Hatch", texture, pose, buffer, light, overlay);
                return;
            }
            case "blast_door" -> {
                all(ObjDoorModels.BLAST_DOOR_BASE_LEGACY, ObjDoorModels.BLAST_DOOR_BASE_TEXTURE, pose, buffer, light, overlay);
                all(ObjDoorModels.BLAST_DOOR_TOOTH_LEGACY, ObjDoorModels.BLAST_DOOR_TOOTH_TEXTURE, pose, buffer, light, overlay);
                all(ObjDoorModels.BLAST_DOOR_SLIDER_LEGACY, ObjDoorModels.BLAST_DOOR_SLIDER_TEXTURE, pose, buffer, light, overlay);
                all(ObjDoorModels.BLAST_DOOR_BLOCK_LEGACY, ObjDoorModels.BLAST_DOOR_BLOCK_TEXTURE, pose, buffer, light, overlay);
                return;
            }
            case "cargo_door" -> {
                pose.scale(.9F, .9F, .9F);
                pose.translate(0, .3, 0);
                ObjPheoDoorModels.CARGO_DOOR.renderOnlyInCallOrder(ObjPheoDoorModels.CARGO_DOOR_TEXTURE,
                        pose, buffer, light, overlay,
                        ObjPheoDoorModels.CARGO_DOOR.prepareRenderOnlyInCallOrder("Frame", "DoorTop", "DoorBot"),
                        LegacyTexturedRenderMode.CUTOUT_CULL);
                return;
            }
            case "secure_access_door" -> {
                pose.translate(0, 1, 0);
                model = ObjPheoDoorModels.SECURE_DOOR;
                texture = cycle(skin, ObjPheoDoorModels.SECURE_DOOR_TEXTURE, ObjPheoDoorModels.SECURE_DOOR_GREY_TEXTURE,
                        ObjPheoDoorModels.SECURE_DOOR_BLACK_TEXTURE, ObjPheoDoorModels.SECURE_DOOR_YELLOW_TEXTURE);
            }
            case "fire_door" -> {
                LegacyPoseRotations.rotateYDegrees(pose, 90);
                model = ObjPheoDoorModels.FIRE_DOOR;
                texture = cycle(skin, ObjPheoDoorModels.FIRE_DOOR_TEXTURE, ObjPheoDoorModels.FIRE_DOOR_BLACK_TEXTURE,
                        ObjPheoDoorModels.FIRE_DOOR_ORANGE_TEXTURE, ObjPheoDoorModels.FIRE_DOOR_YELLOW_TEXTURE,
                        ObjPheoDoorModels.FIRE_DOOR_TREFOIL_TEXTURE);
            }
            case "water_door" -> {
                LegacyPoseRotations.rotateYDegrees(pose, 90);
                model = ObjPheoDoorModels.WATER_DOOR;
                texture = cycle(skin, ObjPheoDoorModels.WATER_DOOR_TEXTURE, ObjPheoDoorModels.WATER_DOOR_CLEAN_TEXTURE);
            }
            case "large_vehicle_door" -> {
                LegacyPoseRotations.rotateYDegrees(pose, 90);
                model = ObjPheoDoorModels.VEHICLE_DOOR;
                texture = ObjPheoDoorModels.VEHICLE_DOOR_TEXTURE;
            }
            case "round_airlock_door" -> {
                model = ObjPheoDoorModels.AIRLOCK_DOOR;
                texture = cycle(skin, ObjPheoDoorModels.AIRLOCK_DOOR_TEXTURE, ObjPheoDoorModels.AIRLOCK_DOOR_CLEAN_TEXTURE,
                        ObjPheoDoorModels.AIRLOCK_DOOR_GREEN_TEXTURE);
            }
            case "qe_containment" -> {
                model = ObjPheoDoorModels.CONTAINMENT_DOOR;
                texture = cycle(skin, ObjPheoDoorModels.CONTAINMENT_DOOR_TEXTURE,
                        ObjPheoDoorModels.CONTAINMENT_DOOR_TREFOIL_TEXTURE,
                        ObjPheoDoorModels.CONTAINMENT_DOOR_TREFOIL_YELLOW_TEXTURE);
            }
            case "qe_sliding_door" -> { model = ObjPheoDoorModels.SLIDING_DOOR; texture = ObjPheoDoorModels.SLIDING_DOOR_TEXTURE; }
            case "sliding_seal_door" -> { model = ObjPheoDoorModels.SEAL_DOOR; texture = ObjPheoDoorModels.SEAL_DOOR_TEXTURE; }
            case "sliding_blast_door" -> { model = ObjPheoDoorModels.BLAST_DOOR; texture = ObjPheoDoorModels.BLAST_DOOR_TEXTURE; }
            default -> { return; }
        }
        all(model, texture, pose, buffer, light, overlay);
    }

    private static ResourceLocation cycle(int skin, ResourceLocation... textures) { return textures[skin % textures.length]; }
    private static void all(LegacyWavefrontModel model, ResourceLocation texture, PoseStack pose,
            MultiBufferSource buffer, int light, int overlay) {
        model.renderAll(texture, pose, buffer, light, overlay, LegacyTexturedRenderMode.CUTOUT_CULL);
    }
    private static void part(LegacyWavefrontModel model, String part, ResourceLocation texture, PoseStack pose,
            MultiBufferSource buffer, int light, int overlay) {
        model.renderOnlyInCallOrder(texture, pose, buffer, light, overlay, model.prepareRenderOnlyInCallOrder(part),
                LegacyTexturedRenderMode.CUTOUT_CULL);
    }
    public record Inventory(double y, double scale) { }
}
