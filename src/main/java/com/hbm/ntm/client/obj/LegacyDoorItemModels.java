package com.hbm.ntm.client.obj;

import com.hbm.ntm.block.LegacyDoorRegistry;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
        visitCommon(id, skin, pose, (model, texture, poses, parts) -> {
            if (parts.length == 0) {
                model.renderAll(texture, poses, buffer, light, overlay, LegacyTexturedRenderMode.CUTOUT_CULL);
            } else {
                model.renderOnlyInCallOrder(texture, poses, buffer, light, overlay,
                        model.prepareRenderOnlyInCallOrder(parts), LegacyTexturedRenderMode.CUTOUT_CULL);
            }
        });
    }

    private static void visitCommon(String id, int skin, PoseStack pose, GeometrySink sink) {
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
                sink.submit(ObjPheoDoorModels.VAULT_DOOR, texture, pose, "Door");
                var label = switch (skin) {
                    case 1 -> ObjPheoDoorModels.LABEL_87_TEXTURE;
                    case 2 -> ObjPheoDoorModels.LABEL_106_TEXTURE;
                    case 3 -> ObjPheoDoorModels.LABEL_81_TEXTURE;
                    case 4 -> ObjPheoDoorModels.LABEL_111_TEXTURE;
                    case 5 -> ObjPheoDoorModels.LABEL_2_TEXTURE;
                    case 6 -> ObjPheoDoorModels.LABEL_99_TEXTURE;
                    default -> ObjPheoDoorModels.LABEL_101_TEXTURE;
                };
                sink.submit(ObjPheoDoorModels.VAULT_DOOR, label, pose, "Label");
                return;
            }
            case "silo_hatch", "silo_hatch_large" -> {
                boolean large = id.equals("silo_hatch_large");
                model = large ? ObjDoorModels.SILO_HATCH_LARGE_LEGACY : ObjDoorModels.SILO_HATCH_LEGACY;
                texture = large ? ObjDoorModels.SILO_HATCH_LARGE_TEXTURE : ObjDoorModels.SILO_HATCH_TEXTURE;
                if (large) pose.translate(1, 0, 0);
                LegacyPoseRotations.rotateYDegrees(pose, 90);
                sink.submit(model, texture, pose, "Frame");
                double pivotZ = large ? -2.875 : -1.875;
                pose.translate(0, .875, pivotZ);
                LegacyPoseRotations.rotateXDegrees(pose, -120);
                pose.translate(0, -.875, -pivotZ);
                pose.translate(0, .25, 0);
                sink.submit(model, texture, pose, "Hatch");
                return;
            }
            case "blast_door" -> {
                sink.submit(ObjDoorModels.BLAST_DOOR_BASE_LEGACY, ObjDoorModels.BLAST_DOOR_BASE_TEXTURE, pose);
                sink.submit(ObjDoorModels.BLAST_DOOR_TOOTH_LEGACY, ObjDoorModels.BLAST_DOOR_TOOTH_TEXTURE, pose);
                sink.submit(ObjDoorModels.BLAST_DOOR_SLIDER_LEGACY, ObjDoorModels.BLAST_DOOR_SLIDER_TEXTURE, pose);
                sink.submit(ObjDoorModels.BLAST_DOOR_BLOCK_LEGACY, ObjDoorModels.BLAST_DOOR_BLOCK_TEXTURE, pose);
                return;
            }
            case "cargo_door" -> {
                pose.scale(.9F, .9F, .9F);
                pose.translate(0, .3, 0);
                sink.submit(ObjPheoDoorModels.CARGO_DOOR, ObjPheoDoorModels.CARGO_DOOR_TEXTURE,
                        pose, "Frame", "DoorTop", "DoorBot");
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
        sink.submit(model, texture, pose);
    }

    private static ResourceLocation cycle(int skin, ResourceLocation... textures) { return textures[skin % textures.length]; }
    private static final Map<String, GuiLayout> GUI_LAYOUTS = new LinkedHashMap<>();

    /** Fits the exact submitted vertices, including the source's open silo inventory pose. */
    public static void applyGuiTransform(String id, PoseStack poses) {
        GuiLayout layout = GUI_LAYOUTS.get(id);
        if (layout == null || !layout.current()) {
            BoundsSink sink = new BoundsSink();
            PoseStack projected = new PoseStack();
            guiOrientation(projected);
            visitCommon(id, 0, projected, sink);
            if (sink.bounds == null) throw new IllegalArgumentException("No door item geometry: " + id);
            layout = new GuiLayout(sink.bounds, List.copyOf(sink.models));
            GUI_LAYOUTS.put(id, layout);
        }
        AABB bounds = layout.bounds();
        var center = bounds.getCenter();
        float scale = (float) (0.82D / Math.max(bounds.getXsize(), bounds.getYsize()));
        poses.translate(0.5D, 0.5D, 0.5D);
        poses.scale(scale, scale, scale);
        poses.translate(-center.x, -center.y, -center.z);
        guiOrientation(poses);
    }

    private static void guiOrientation(PoseStack poses) {
        // GuiGraphics flips Y. In that carrier, ItemRenderBase's RX(-30), RY(45), S(-1)
        // is RX(30), RY(225); using RY(45) showed the opposite side of every door.
        LegacyPoseRotations.rotateXDegrees(poses, 30.0F);
        LegacyPoseRotations.rotateYDegrees(poses, 225.0F);
    }

    private interface GeometrySink {
        void submit(LegacyWavefrontModel model, ResourceLocation texture, PoseStack poses, String... parts);
    }

    private static final class BoundsSink implements GeometrySink {
        private AABB bounds;
        private final List<ModelGeneration> models = new ArrayList<>();
        @Override
        public void submit(LegacyWavefrontModel model, ResourceLocation texture, PoseStack poses, String... parts) {
            AABB part = model.boundsOnlyTransformed(poses.last().pose(), parts);
            bounds = bounds == null ? part : bounds.minmax(part);
            models.add(new ModelGeneration(model, model.geometryGeneration()));
        }
    }

    private record ModelGeneration(LegacyWavefrontModel model, int generation) { }
    private record GuiLayout(AABB bounds, List<ModelGeneration> models) {
        boolean current() {
            for (ModelGeneration entry : models) {
                if (entry.model().geometryGeneration() != entry.generation()) return false;
            }
            return true;
        }
    }
    public record Inventory(double y, double scale) { }
}
