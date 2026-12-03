package com.hbm.ntm.client.renderer;

import com.hbm.ntm.block.SingleTurretBlock;
import com.hbm.ntm.block.TurretBaseBlock;
import com.hbm.ntm.client.obj.ObjTurretModels;
import com.hbm.ntm.client.obj.LegacyWavefrontModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;

public class TurretItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static final float LEGACY_GUI_MODEL_SCALE = 1.0F / 16.0F;
    private static final float WORLD_TARGET_SIZE = 0.86F;
    private static final RenderSpec[] COMMON_SPECS =
            new RenderSpec[TurretBlockEntityRenderer.StaticTurretModel.values().length];
    private static final LegacyWavefrontModel[] MODELS = {
            ObjTurretModels.CHEKHOV, ObjTurretModels.JEREMY, ObjTurretModels.RICHARD,
            ObjTurretModels.TAUON, ObjTurretModels.HOWARD, ObjTurretModels.HOWARD_DAMAGED,
            ObjTurretModels.SENTRY, ObjTurretModels.MAXWELL, ObjTurretModels.ARTY,
            ObjTurretModels.HIMARS, ObjTurretModels.FRITZ
    };
    private static final int[] MODEL_GENERATIONS = new int[MODELS.length];
    private static final AABB[] GUI_BOUNDS = new AABB[TurretBlockEntityRenderer.StaticTurretModel.values().length];

    public static final TurretItemRenderer INSTANCE = new TurretItemRenderer(
            Minecraft.getInstance().getBlockEntityRenderDispatcher(),
            Minecraft.getInstance().getEntityModels());

    private TurretItemRenderer(BlockEntityRenderDispatcher dispatcher, EntityModelSet modelSet) {
        super(dispatcher, modelSet);
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext displayContext, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (!(stack.getItem() instanceof BlockItem blockItem)) {
            return;
        }
        Block block = blockItem.getBlock();
        if (!(block instanceof TurretBaseBlock) && !(block instanceof SingleTurretBlock)) {
            return;
        }

        TurretBlockEntityRenderer.StaticTurretModel model = TurretBlockEntityRenderer.staticModelForBlock(block);
        poseStack.pushPose();
        if (displayContext == ItemDisplayContext.GUI) {
            AABB projected = guiBounds(model);
            var center = projected.getCenter();
            float fit = (float) (0.82D / Math.max(projected.getXsize(), projected.getYsize()));
            poseStack.translate(0.5D, 0.5D, 0.5D);
            poseStack.scale(fit, fit, fit);
            poseStack.translate(-center.x, -center.y, -center.z);
            applyLegacyGuiDisplayTransform(poseStack);
            applyLegacyInventoryTransform(model, poseStack);
        } else {
            applyNonGuiDisplayTransform(displayContext, poseStack, commonSpec(model));
        }
        TurretBlockEntityRenderer.renderLegacyItemModel(model, poseStack, buffer, packedLight, packedOverlay);
        poseStack.popPose();
    }

    private static void applyLegacyGuiDisplayTransform(PoseStack poseStack) {
        LegacyPoseRotations.rotateXDegrees(poseStack, 30.0F);
        LegacyPoseRotations.rotateYDegrees(poseStack, 45.0F);
        poseStack.scale(LEGACY_GUI_MODEL_SCALE, LEGACY_GUI_MODEL_SCALE, LEGACY_GUI_MODEL_SCALE);
    }

    private static void refreshGeometryCaches() {
        boolean changed = false;
        for (int i = 0; i < MODELS.length; i++) {
            int generation = MODELS[i].geometryGeneration();
            if (MODEL_GENERATIONS[i] != generation) changed = true;
            MODEL_GENERATIONS[i] = generation;
        }
        if (changed) {
            for (var type : TurretBlockEntityRenderer.StaticTurretModel.values()) {
                GUI_BOUNDS[type.ordinal()] = null;
                COMMON_SPECS[type.ordinal()] = null;
            }
        }
    }

    private static AABB guiBounds(TurretBlockEntityRenderer.StaticTurretModel model) {
        refreshGeometryCaches();
        if (GUI_BOUNDS[model.ordinal()] == null) {
            GUI_BOUNDS[model.ordinal()] = projectedGuiBounds(model);
        }
        return GUI_BOUNDS[model.ordinal()];
    }

    private static RenderSpec commonSpec(TurretBlockEntityRenderer.StaticTurretModel model) {
        // Item renderers may initialize before OBJ resources are ready. Derive the layout
        // during rendering and invalidate it on reload, just like the inventory projection.
        refreshGeometryCaches();
        if (COMMON_SPECS[model.ordinal()] == null) {
            COMMON_SPECS[model.ordinal()] = renderSpec(legacyCommonBounds(model));
        }
        return COMMON_SPECS[model.ordinal()];
    }

    private static AABB projectedGuiBounds(TurretBlockEntityRenderer.StaticTurretModel model) {
        PoseStack pose = new PoseStack();
        applyLegacyGuiDisplayTransform(pose);
        applyLegacyInventoryTransform(model, pose);
        return switch (model) {
            case CHEKHOV, FRIENDLY -> {
                pose.translate(-0.75D, 0, 0);
                yield bounds(ObjTurretModels.CHEKHOV, pose, "Base", "Carriage", "Body", "Barrels");
            }
            case JEREMY -> {
                pose.translate(-0.5D, 0, 0);
                yield union(bounds(ObjTurretModels.CHEKHOV, pose, "Base", "Carriage"),
                        bounds(ObjTurretModels.JEREMY, pose, "Gun"));
            }
            case RICHARD -> union(bounds(ObjTurretModels.CHEKHOV, pose, "Base", "Carriage"),
                    bounds(ObjTurretModels.RICHARD, pose, "Launcher"));
            case TAUON -> union(bounds(ObjTurretModels.CHEKHOV, pose, "Base", "Carriage"),
                    bounds(ObjTurretModels.TAUON, pose, "Cannon", "Rotor"));
            case FRITZ -> union(bounds(ObjTurretModels.CHEKHOV, pose, "Base", "Carriage"),
                    bounds(ObjTurretModels.FRITZ, pose, "Gun"));
            case MAXWELL -> union(bounds(ObjTurretModels.CHEKHOV, pose, "Base"),
                    bounds(ObjTurretModels.HOWARD, pose, "Carriage"),
                    bounds(ObjTurretModels.MAXWELL, pose, "Microwave"));
            case HOWARD, HOWARD_DAMAGED -> {
                pose.translate(-0.75D, 0, 0);
                LegacyWavefrontModel body = model == TurretBlockEntityRenderer.StaticTurretModel.HOWARD_DAMAGED
                        ? ObjTurretModels.HOWARD_DAMAGED : ObjTurretModels.HOWARD;
                yield union(bounds(ObjTurretModels.CHEKHOV, pose, "Base"),
                        bounds(body, pose, "Carriage", "Body", "BarrelsTop", "BarrelsBottom"));
            }
            case SENTRY, SENTRY_DAMAGED -> {
                LegacyPoseRotations.rotateYDegrees(pose, 90);
                yield bounds(ObjTurretModels.SENTRY, pose, "Base", "Pivot", "Body", "Drum", "BarrelL", "BarrelR");
            }
            case ARTY -> {
                LegacyPoseRotations.rotateYDegrees(pose, -90);
                pose.scale(0.5F, 0.5F, 0.5F);
                AABB base = bounds(ObjTurretModels.ARTY, pose, "Base", "Carriage");
                pose.translate(0, 3, 0);
                LegacyPoseRotations.rotateXDegrees(pose, 45);
                pose.translate(0, -3, 0);
                yield union(base, bounds(ObjTurretModels.ARTY, pose, "Cannon", "Barrel"));
            }
            case HIMARS -> {
                LegacyPoseRotations.rotateYDegrees(pose, -90);
                pose.scale(0.5F, 0.5F, 0.5F);
                yield union(bounds(ObjTurretModels.ARTY, pose, "Base"),
                        bounds(ObjTurretModels.HIMARS, pose, "Carriage", "Launcher", "Crane", "TubeStandard"));
            }
        };
    }

    private static AABB bounds(LegacyWavefrontModel model, PoseStack pose, String... parts) {
        return model.boundsOnlyTransformed(pose.last().pose(), parts);
    }

    private static void applyNonGuiDisplayTransform(ItemDisplayContext displayContext, PoseStack poseStack,
            RenderSpec spec) {
        poseStack.translate(0.5D, 0.5D, 0.5D);
        LegacyPoseRotations.rotateYDegrees(poseStack, 180.0F);
        float worldScale = spec.fitScale() * 0.82F;
        poseStack.scale(worldScale, worldScale, worldScale);
        poseStack.translate(-spec.centerX(), -spec.centerY(), -spec.centerZ());

        if (displayContext == ItemDisplayContext.GROUND) {
            poseStack.translate(0.0D, -0.25D, 0.0D);
            poseStack.scale(0.8F, 0.8F, 0.8F);
        } else if (displayContext.firstPerson()) {
            poseStack.translate(0.0D, 0.1D, 0.0D);
            poseStack.scale(0.85F, 0.85F, 0.85F);
        }
    }

    private static RenderSpec renderSpec(AABB bounds) {
        double maxSize = Math.max(bounds.getXsize(), Math.max(bounds.getYsize(), bounds.getZsize()));
        return new RenderSpec(
                (bounds.minX + bounds.maxX) * 0.5D,
                (bounds.minY + bounds.maxY) * 0.5D,
                (bounds.minZ + bounds.maxZ) * 0.5D,
                (float) Math.max(0.035D, Math.min(0.32D,
                        WORLD_TARGET_SIZE / Math.max(1.0D, maxSize))));
    }

    private static AABB legacyCommonBounds(TurretBlockEntityRenderer.StaticTurretModel model) {
        return switch (model) {
            case CHEKHOV, FRIENDLY -> transformedTranslate(
                    ObjTurretModels.CHEKHOV.boundsOnly("Base", "Carriage", "Body", "Barrels"),
                    -0.75D, 0.0D, 0.0D);
            case JEREMY -> transformedTranslate(union(
                    ObjTurretModels.CHEKHOV.boundsOnly("Base", "Carriage"),
                    ObjTurretModels.JEREMY.boundsOnly("Gun")),
                    -0.5D, 0.0D, 0.0D);
            case RICHARD -> union(
                    ObjTurretModels.CHEKHOV.boundsOnly("Base", "Carriage"),
                    ObjTurretModels.RICHARD.boundsOnly("Launcher"));
            case TAUON -> union(
                    ObjTurretModels.CHEKHOV.boundsOnly("Base", "Carriage"),
                    ObjTurretModels.TAUON.boundsOnly("Cannon", "Rotor"));
            case HOWARD -> transformedTranslate(union(
                    ObjTurretModels.CHEKHOV.boundsOnly("Base"),
                    ObjTurretModels.HOWARD.boundsOnly("Carriage", "Body", "BarrelsTop", "BarrelsBottom")),
                    -0.75D, 0.0D, 0.0D);
            case HOWARD_DAMAGED -> transformedTranslate(union(
                    ObjTurretModels.CHEKHOV.boundsOnly("Base"),
                    ObjTurretModels.HOWARD.boundsOnly("Carriage"),
                    ObjTurretModels.HOWARD_DAMAGED.boundsOnly("Body", "BarrelsTop", "BarrelsBottom")),
                    -0.75D, 0.0D, 0.0D);
            case SENTRY, SENTRY_DAMAGED -> transformedRotateY(
                    ObjTurretModels.SENTRY.boundsOnly("Base", "Pivot", "Body", "Drum", "BarrelL", "BarrelR"),
                    90.0F, 1.0D);
            case MAXWELL -> union(
                    ObjTurretModels.CHEKHOV.boundsOnly("Base"),
                    ObjTurretModels.HOWARD.boundsOnly("Carriage"),
                    ObjTurretModels.MAXWELL.boundsOnly("Microwave"));
            case ARTY -> union(
                    transformedRotateY(ObjTurretModels.ARTY.boundsOnly("Base", "Carriage"), -90.0F, 0.5D),
                    transformedArtyBarrelBounds(ObjTurretModels.ARTY.boundsOnly("Cannon", "Barrel")));
            case HIMARS -> transformedRotateY(
                    union(ObjTurretModels.ARTY.boundsOnly("Base"),
                            ObjTurretModels.HIMARS.boundsOnly("Carriage", "Launcher", "Crane", "TubeStandard")),
                    -90.0F, 0.5D);
            case FRITZ -> union(
                    ObjTurretModels.CHEKHOV.boundsOnly("Base", "Carriage"),
                    ObjTurretModels.FRITZ.boundsOnly("Gun"));
        };
    }

    private static void applyLegacyInventoryTransform(TurretBlockEntityRenderer.StaticTurretModel model,
            PoseStack poseStack) {
        poseStack.translate(legacyInventoryTranslationX(model), legacyInventoryTranslationY(model), 0.0D);
        float scale = legacyInventoryScale(model);
        poseStack.scale(scale, scale, scale);
    }

    private static double legacyInventoryTranslationX(TurretBlockEntityRenderer.StaticTurretModel model) {
        return switch (model) {
            case MAXWELL -> -1.0D;
            case ARTY -> -3.0D;
            default -> 0.0D;
        };
    }

    private static double legacyInventoryTranslationY(TurretBlockEntityRenderer.StaticTurretModel model) {
        return switch (model) {
            case CHEKHOV, FRIENDLY, MAXWELL -> -3.0D;
            case JEREMY, RICHARD, TAUON, FRITZ, HIMARS -> -2.0D;
            case HOWARD, HOWARD_DAMAGED -> -4.5D;
            case SENTRY, SENTRY_DAMAGED, ARTY -> -4.0D;
        };
    }

    private static float legacyInventoryScale(TurretBlockEntityRenderer.StaticTurretModel model) {
        return switch (model) {
            case JEREMY -> 2.5F;
            case RICHARD, TAUON -> 5.0F;
            case SENTRY, SENTRY_DAMAGED -> 7.0F;
            case ARTY, HIMARS -> 3.5F;
            default -> 4.0F;
        };
    }

    private static AABB union(AABB first, AABB second, AABB... rest) {
        AABB result = first.minmax(second);
        for (AABB bounds : rest) {
            result = result.minmax(bounds);
        }
        return result;
    }

    private static AABB transformedTranslate(AABB bounds, double xOffset, double yOffset, double zOffset) {
        return LegacyTransformedBounds.transform(bounds,
                (x, y, z, accumulator) -> accumulator.include(x + xOffset, y + yOffset, z + zOffset));
    }

    private static AABB transformedRotateY(AABB bounds, float degrees, double scale) {
        double sin = LegacyTransformedBounds.sinDeg(degrees);
        double cos = LegacyTransformedBounds.cosDeg(degrees);
        return LegacyTransformedBounds.transform(bounds, (x, y, z, accumulator) -> {
            double scaledX = x * scale;
            double scaledY = y * scale;
            double scaledZ = z * scale;
            LegacyTransformedBounds.includeRotatedY(accumulator, scaledX, scaledY, scaledZ, sin, cos);
        });
    }

    private static AABB transformedArtyBarrelBounds(AABB bounds) {
        double sinX = LegacyTransformedBounds.sinDeg(45.0F);
        double cosX = LegacyTransformedBounds.cosDeg(45.0F);
        double sinY = LegacyTransformedBounds.sinDeg(-90.0F);
        double cosY = LegacyTransformedBounds.cosDeg(-90.0F);
        return LegacyTransformedBounds.transform(bounds, (x, y, z, accumulator) -> {
            double pivotY = y - 3.0D;
            double rotatedY = pivotY * cosX - z * sinX + 3.0D;
            double rotatedZ = pivotY * sinX + z * cosX;
            double scaledX = x * 0.5D;
            double scaledY = rotatedY * 0.5D;
            double scaledZ = rotatedZ * 0.5D;
            LegacyTransformedBounds.includeRotatedY(accumulator, scaledX, scaledY, scaledZ, sinY, cosY);
        });
    }

    private record RenderSpec(double centerX, double centerY, double centerZ, float fitScale) {
    }
}
