package com.hbm.ntm.client.renderer;

import com.hbm.ntm.client.obj.LegacyWavefrontModel;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.world.phys.AABB;

/** GUI layout measured from the same source item parts and common transform that are drawn. */
final class DedicatedMachineItemLayout {
    enum Kind {
        DRAIN(5.0D), CHUNGUS(2.5D), ANNIHILATOR(2.75D), EXCAVATOR(3.0D);

        final double inventoryScale;

        Kind(double inventoryScale) {
            this.inventoryScale = inventoryScale;
        }
    }

    private static final Map<LegacyWavefrontModel, Layout> LAYOUTS = new IdentityHashMap<>();

    static void apply(Kind kind, LegacyWavefrontModel model, PoseStack poses) {
        int generation = model.geometryGeneration();
        Layout layout = LAYOUTS.get(model);
        if (layout == null || layout.generation() != generation || layout.kind() != kind) {
            PoseStack projection = new PoseStack();
            viewRotation(projection);
            applyCommon(kind, projection);
            AABB bounds = switch (kind) {
                case CHUNGUS -> model.boundsOnlyTransformed(projection.last().pose(), "Body", "Lever", "Blades");
                case ANNIHILATOR -> model.boundsOnlyTransformed(projection.last().pose(),
                        "Annihilator", "Roller", "Belt");
                case DRAIN, EXCAVATOR -> model.boundsOnlyTransformed(projection.last().pose());
            };
            layout = new Layout(kind, generation, bounds);
            LAYOUTS.put(model, layout);
        }
        AABB bounds = layout.bounds();
        var center = bounds.getCenter();
        float scale = (float) Math.min(kind.inventoryScale / 16.0D,
                0.88D / Math.max(0.001D, Math.max(bounds.getXsize(), bounds.getYsize())));
        poses.translate(0.5D, 0.5D, 0.0D);
        poses.scale(scale, scale, scale);
        poses.translate(-center.x, -center.y, -center.z);
        viewRotation(poses);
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
        }
    }

    private static void viewRotation(PoseStack poses) {
        LegacyPoseRotations.rotateXDegrees(poses, 30.0F);
        LegacyPoseRotations.rotateYDegrees(poses, 45.0F);
    }

    private record Layout(Kind kind, int generation, AABB bounds) { }

    private DedicatedMachineItemLayout() { }
}
