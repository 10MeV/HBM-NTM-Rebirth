package com.hbm.ntm.client.renderer;

import com.hbm.ntm.client.obj.LegacyWavefrontModel;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.world.phys.AABB;

/** Slot layout measured from the actual oriented OBJ vertices, through the shared model backend. */
final class LegacyWeaponGuiLayout {
    private final LegacyWavefrontModel model;
    private final Consumer<PoseStack> orientation;
    private final Function<PoseStack, AABB> bounds;
    private AABB projectedBounds;
    private int generation = -1;

    LegacyWeaponGuiLayout(LegacyWavefrontModel model, Consumer<PoseStack> orientation) {
        this(model, orientation, poses -> model.boundsOnlyTransformed(poses.last().pose()));
    }

    LegacyWeaponGuiLayout(LegacyWavefrontModel model, Consumer<PoseStack> orientation,
            Function<PoseStack, AABB> bounds) {
        this.model = model;
        this.orientation = orientation;
        this.bounds = bounds;
    }

    void apply(PoseStack poses) {
        int currentGeneration = model.geometryGeneration();
        if (currentGeneration != generation || projectedBounds == null) {
            PoseStack projection = new PoseStack();
            orientation.accept(projection);
            projectedBounds = bounds.apply(projection);
            generation = currentGeneration;
        }
        AABB projected = projectedBounds;
        // 14 of 16 pixels, including a one-pixel margin on each side. Restore
        // the centered item frame first; never apply this fit in a held context.
        float scale = (float) (0.875D / Math.max(0.001D,
                Math.max(projected.getXsize(), projected.getYsize())));
        poses.translate(0.5D, 0.5D, 0.5D);
        LegacyPoseRotations.scaleUniform(poses, scale);
        var center = projected.getCenter();
        poses.translate(-center.x, -center.y, -center.z);
        orientation.accept(poses);
    }

    /** Modern item model coordinates to old inventory pixels (Y down). */
    static void legacyPixels(PoseStack poses) {
        poses.translate(0.0D, 1.0D, 0.0D);
        poses.scale(0.0625F, -0.0625F, -0.0625F);
    }
}
