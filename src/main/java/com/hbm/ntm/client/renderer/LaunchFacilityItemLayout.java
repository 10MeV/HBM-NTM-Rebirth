package com.hbm.ntm.client.renderer;

import com.hbm.ntm.client.obj.LegacyWavefrontModel;
import com.hbm.ntm.client.obj.ObjLaunchModels;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.phys.AABB;

/** GUI-only projection of the geometry actually submitted by each launch facility item. */
final class LaunchFacilityItemLayout {
    enum Kind { PAD, LARGE_PAD, COMPACT, TABLE }

    private static final LegacyWavefrontModel[] MODELS = {
            ObjLaunchModels.MISSILE_PAD, ObjLaunchModels.MISSILE_ERECTOR, ObjLaunchModels.COMPACT_LAUNCHER,
            ObjLaunchModels.LAUNCH_TABLE_BASE_LEGACY, ObjLaunchModels.LAUNCH_TABLE_SMALL_PAD_LEGACY
    };
    private static final int[] GENERATIONS = new int[MODELS.length];
    private static final AABB[] BOUNDS = new AABB[Kind.values().length];

    static void apply(Kind kind, PoseStack poses) {
        AABB bounds = bounds(kind);
        var center = bounds.getCenter();
        float scale = (float) (0.82D / Math.max(bounds.getXsize(), bounds.getYsize()));
        poses.translate(0.5D, 0.5D, 0.5D);
        poses.scale(scale, scale, scale);
        poses.translate(-center.x, -center.y, -center.z);
        orientation(kind, poses);
    }

    private static void orientation(Kind kind, PoseStack poses) {
        LegacyPoseRotations.rotateXDegrees(poses, 30.0F);
        LegacyPoseRotations.rotateYDegrees(poses, 45.0F);
        if (kind == Kind.LARGE_PAD) {
            poses.scale(0.5F, 0.5F, 0.5F);
            LegacyPoseRotations.rotateYDegrees(poses, 90.0F);
        }
    }

    private static AABB bounds(Kind kind) {
        boolean changed = false;
        for (int i = 0; i < MODELS.length; i++) {
            int generation = MODELS[i].geometryGeneration();
            changed |= GENERATIONS[i] != generation;
            GENERATIONS[i] = generation;
        }
        if (changed) java.util.Arrays.fill(BOUNDS, null);
        if (BOUNDS[kind.ordinal()] == null) {
            PoseStack pose = new PoseStack();
            orientation(kind, pose);
            var matrix = pose.last().pose();
            BOUNDS[kind.ordinal()] = switch (kind) {
                case PAD -> ObjLaunchModels.MISSILE_PAD.boundsOnlyTransformed(matrix);
                case LARGE_PAD -> ObjLaunchModels.MISSILE_ERECTOR.boundsOnlyTransformed(matrix,
                        "Pad", "Atlas_Pad", "Atlas_Erector", "Atlas_Pivot");
                case COMPACT -> ObjLaunchModels.COMPACT_LAUNCHER.boundsOnlyTransformed(matrix);
                case TABLE -> ObjLaunchModels.LAUNCH_TABLE_BASE_LEGACY.boundsOnlyTransformed(matrix)
                        .minmax(ObjLaunchModels.LAUNCH_TABLE_SMALL_PAD_LEGACY.boundsOnlyTransformed(matrix));
            };
        }
        return BOUNDS[kind.ordinal()];
    }

    private LaunchFacilityItemLayout() { }
}
