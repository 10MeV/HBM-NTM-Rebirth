package com.hbm.ntm.client.renderer;

import com.hbm.ntm.client.obj.LegacyWavefrontModel;
import com.hbm.ntm.client.obj.ObjMachineModels;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.world.phys.AABB;

/** GUI layout measured from the same source item parts and common transform that are drawn. */
final class DedicatedMachineItemLayout {
    enum Kind {
        DRAIN(5.0D), CHUNGUS(2.5D), ANNIHILATOR(2.75D), EXCAVATOR(3.0D),
        CHARGER(0.0D), REFUELER(0.0D), ELECTRIC_PRESS(0.0D);

        final double inventoryScale;

        Kind(double inventoryScale) {
            this.inventoryScale = inventoryScale;
        }
    }

    private static final Map<LegacyWavefrontModel, Layout> LAYOUTS = new IdentityHashMap<>();

    static void apply(Kind kind, LegacyWavefrontModel model, PoseStack poses) {
        int generation = model.geometryGeneration();
        int headGeneration = kind == Kind.ELECTRIC_PRESS ? ObjMachineModels.EPRESS_HEAD.geometryGeneration() : 0;
        Layout layout = LAYOUTS.get(model);
        if (layout == null || layout.generation() != generation || layout.kind() != kind
                || layout.headGeneration() != headGeneration) {
            PoseStack projection = new PoseStack();
            viewRotation(kind, projection);
            applyCommon(kind, projection);
            AABB bounds = switch (kind) {
                case CHUNGUS -> model.boundsOnlyTransformed(projection.last().pose(), "Body", "Lever", "Blades");
                case ANNIHILATOR -> model.boundsOnlyTransformed(projection.last().pose(),
                        "Annihilator", "Roller", "Belt");
                case DRAIN, EXCAVATOR -> model.boundsOnlyTransformed(projection.last().pose());
                case CHARGER -> model.boundsOnlyTransformed(projection.last().pose(), "Base", "Slide");
                case REFUELER -> model.boundsOnlyTransformed(projection.last().pose(), "Fueler");
                case ELECTRIC_PRESS -> {
                    AABB body = model.boundsOnlyTransformed(projection.last().pose());
                    projection.translate(0.0D, 1.5D, 0.0D);
                    yield body.minmax(ObjMachineModels.EPRESS_HEAD.boundsOnlyTransformed(projection.last().pose()));
                }
            };
            layout = new Layout(kind, generation, headGeneration, bounds);
            LAYOUTS.put(model, layout);
        }
        AABB bounds = layout.bounds();
        var center = bounds.getCenter();
        double projectedSize = Math.max(0.001D, Math.max(bounds.getXsize(), bounds.getYsize()));
        float scale = (float) (kind.inventoryScale == 0.0D ? 0.84D / projectedSize
                : Math.min(kind.inventoryScale / 16.0D, 0.88D / projectedSize));
        poses.translate(0.5D, 0.5D, 0.0D);
        poses.scale(scale, scale, scale);
        poses.translate(-center.x, -center.y, -center.z);
        viewRotation(kind, poses);
        // The renderer applies the same common transform immediately before drawing.
    }

    static void applyCommon(Kind kind, PoseStack poses) {
        switch (kind) {
            case DRAIN -> {
                LegacyPoseRotations.rotateYDegrees(poses, 180.0F);
                poses.translate(0.75D, 0.0D, 0.0D);
            }
            case CHUNGUS, EXCAVATOR -> {
                poses.scale(0.5F, 0.5F, 0.5F);
                LegacyPoseRotations.rotateYDegrees(poses, 90.0F);
            }
            case ANNIHILATOR -> poses.scale(0.5F, 0.5F, 0.5F);
            case CHARGER -> {
                poses.scale(2.0F, 2.0F, 2.0F);
                poses.translate(0.5D, 0.0D, 0.0D);
            }
            case REFUELER, ELECTRIC_PRESS -> { }
        }
    }

    private static void viewRotation(Kind kind, PoseStack poses) {
        // These legacy fronts point +X. Add 90 degrees to the semiconductor
        // preview's north-facing view (20/145) so the working face meets the camera.
        boolean calibrated = kind.inventoryScale == 0.0D;
        LegacyPoseRotations.rotateXDegrees(poses, calibrated ? 20.0F : 30.0F);
        LegacyPoseRotations.rotateYDegrees(poses, calibrated ? 235.0F : 45.0F);
    }

    private record Layout(Kind kind, int generation, int headGeneration, AABB bounds) { }

    private DedicatedMachineItemLayout() { }
}
