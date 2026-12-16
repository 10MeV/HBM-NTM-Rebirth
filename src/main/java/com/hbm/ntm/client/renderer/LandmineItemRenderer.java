package com.hbm.ntm.client.renderer;

import com.hbm.ntm.block.LandmineBlock;
import com.hbm.ntm.block.NavalMineBlock;
import com.hbm.ntm.client.obj.LegacyTexturedRenderMode;
import com.hbm.ntm.client.obj.LegacyWavefrontModel;
import com.hbm.ntm.client.obj.ObjBombModels;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import com.hbm.ntm.item.LandmineBlockItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.EnumMap;
import java.util.Map;

/**
 * Exact 1.7.10 {@code ItemRenderLibrary} item transforms for AP/HE/shrapnel/FAT/naval mines.
 * Their world TESR is intentionally not used as the inventory contract.
 */
public final class LandmineItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static final float GUI_X_ROTATION_DEGREES = 30.0F;
    private static final double GUI_TARGET_OCCUPANCY = 0.90D;
    private static final Map<MineKind, GuiSpec> GUI_SPECS = buildGuiSpecs();
    private static Vec3 fatGuiCenter;
    private static int fatGuiGeometryGeneration = -1;

    public static final LandmineItemRenderer INSTANCE = new LandmineItemRenderer(
            Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());

    private LandmineItemRenderer(BlockEntityRenderDispatcher dispatcher, EntityModelSet modelSet) {
        super(dispatcher, modelSet);
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext displayContext, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (!(stack.getItem() instanceof LandmineBlockItem item)) {
            return;
        }
        MineKind kind = MineKind.of(item.getBlock());
        if (kind == null) {
            return;
        }

        poseStack.pushPose();
        if (displayContext == ItemDisplayContext.GUI) {
            applyCenteredGuiBase(kind, poseStack);
            applyInventory(kind, poseStack);
            applyCommon(kind, poseStack);
        } else {
            applyLegacyNonInventoryBase(displayContext, poseStack);
            applyNonInventory(kind, poseStack);
            applyCommon(kind, poseStack);
        }
        render(kind, poseStack, buffer, packedLight, packedOverlay);
        poseStack.popPose();
    }

    private static void applyCenteredGuiBase(MineKind kind, PoseStack poseStack) {
        GuiSpec spec = GUI_SPECS.get(kind);
        poseStack.translate(0.5D, 0.5D, 0.5D);
        if (kind == MineKind.FAT) {
            Vec3 center = fatGuiCenter(spec);
            // Center the actual projected silhouette while preserving scale and GUI depth.
            poseStack.translate(-center.x * spec.scale(), -center.y * spec.scale(), 0.0D);
        }
        // The legacy -30 degree pitch was followed by scale(-1, -1, -1). Once the
        // old GUI mirror is removed for the modern BEWLR frame, the equivalent
        // upright inventory view uses the opposite pitch sign.
        LegacyPoseRotations.rotateXDegrees(poseStack, GUI_X_ROTATION_DEGREES);
        LegacyPoseRotations.rotateYDegrees(poseStack, 45.0F);
        poseStack.scale(spec.scale(), spec.scale(), spec.scale());
        poseStack.translate(-spec.centerX(), -spec.centerY(), -spec.centerZ());
    }

    private static Vec3 fatGuiCenter(GuiSpec spec) {
        int generation = ObjBombModels.MINE_FAT.geometryGeneration();
        if (fatGuiCenter == null || fatGuiGeometryGeneration != generation) {
            PoseStack projection = new PoseStack();
            LegacyPoseRotations.rotateXDegrees(projection, GUI_X_ROTATION_DEGREES);
            LegacyPoseRotations.rotateYDegrees(projection, 45.0F);
            projection.translate(-spec.centerX(), -spec.centerY(), -spec.centerZ());
            applyInventory(MineKind.FAT, projection);
            applyCommon(MineKind.FAT, projection);
            // Rotating the 3D AABB includes empty corners of the asymmetric FAT model.
            fatGuiCenter = ObjBombModels.MINE_FAT.boundsOnlyTransformed(projection.last().pose()).getCenter();
            fatGuiGeometryGeneration = generation;
        }
        return fatGuiCenter;
    }

    private static void applyLegacyNonInventoryBase(ItemDisplayContext context, PoseStack poseStack) {
        if (context == ItemDisplayContext.GROUND) {
            poseStack.scale(1.5F, 1.5F, 1.5F);
        } else {
            poseStack.translate(0.5D, 0.25D, 0.0D);
        }
        poseStack.scale(0.25F, 0.25F, 0.25F);
        if (context == ItemDisplayContext.GROUND
                || context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                || context == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND) {
            LegacyPoseRotations.rotateYDegrees(poseStack, 90.0F);
        }
    }

    private static void applyInventory(MineKind kind, PoseStack poseStack) {
        switch (kind) {
            case AP, SHRAP -> poseStack.scale(8.0F, 8.0F, 8.0F);
            case HE -> poseStack.scale(6.0F, 6.0F, 6.0F);
            case NAVAL -> {
                poseStack.translate(0.0D, 2.0D, -1.0D);
                poseStack.scale(5.0F, 5.0F, 5.0F);
            }
            case FAT -> {
                poseStack.translate(0.0D, -1.0D, 0.0D);
                poseStack.scale(7.0F, 7.0F, 7.0F);
            }
        }
    }

    private static void applyNonInventory(MineKind kind, PoseStack poseStack) {
        if (kind == MineKind.HE) {
            poseStack.translate(0.25D, 0.625D, 0.0D);
            LegacyPoseRotations.rotateYDegrees(poseStack, 45.0F);
            LegacyPoseRotations.rotateZDegrees(poseStack, -15.0F);
        }
    }

    private static void applyCommon(MineKind kind, PoseStack poseStack) {
        switch (kind) {
            case AP, SHRAP -> poseStack.scale(1.25F, 1.25F, 1.25F);
            case HE -> poseStack.scale(4.0F, 4.0F, 4.0F);
            case FAT -> {
                poseStack.translate(0.25D, 0.0D, 0.0D);
                LegacyPoseRotations.rotateYDegrees(poseStack, 90.0F);
            }
            case NAVAL -> {
            }
        }
    }

    private static void render(MineKind kind, PoseStack poseStack, MultiBufferSource buffer, int packedLight,
            int packedOverlay) {
        LegacyWavefrontModel model = model(kind);
        ResourceLocation texture = switch (kind) {
            case AP -> ObjBombModels.MINE_AP_GRASS_TEXTURE;
            case SHRAP -> ObjBombModels.MINE_SHRAP_TEXTURE;
            case HE -> ObjBombModels.texture("mine_marelet");
            case FAT -> ObjBombModels.rootTexture("mine_fat");
            case NAVAL -> ObjBombModels.rootTexture("nmine");
        };
        model.renderAll(texture, poseStack, buffer, packedLight, packedOverlay, LegacyTexturedRenderMode.CUTOUT_NO_CULL);
    }

    private static LegacyWavefrontModel model(MineKind kind) {
        return switch (kind) {
            case AP, SHRAP -> ObjBombModels.MINE_AP;
            case HE -> ObjBombModels.MINE_MARELET;
            case FAT -> ObjBombModels.MINE_FAT;
            case NAVAL -> ObjBombModels.MINE_NAVAL;
        };
    }

    private static Map<MineKind, GuiSpec> buildGuiSpecs() {
        EnumMap<MineKind, GuiSpec> specs = new EnumMap<>(MineKind.class);
        for (MineKind kind : MineKind.values()) {
            LegacyWavefrontModel model = model(kind);

            PoseStack legacyTransform = new PoseStack();
            applyInventory(kind, legacyTransform);
            applyCommon(kind, legacyTransform);
            AABB transformed = LegacyTransformedBounds.transform(model.boundsAll(), legacyTransform.last().pose());
            double centerX = (transformed.minX + transformed.maxX) * 0.5D;
            double centerY = (transformed.minY + transformed.maxY) * 0.5D;
            double centerZ = (transformed.minZ + transformed.maxZ) * 0.5D;

            PoseStack projectedTransform = new PoseStack();
            LegacyPoseRotations.rotateXDegrees(projectedTransform, GUI_X_ROTATION_DEGREES);
            LegacyPoseRotations.rotateYDegrees(projectedTransform, 45.0F);
            projectedTransform.translate(-centerX, -centerY, -centerZ);
            applyInventory(kind, projectedTransform);
            applyCommon(kind, projectedTransform);
            AABB projected = LegacyTransformedBounds.transform(model.boundsAll(), projectedTransform.last().pose());
            double projectedSize = Math.max(projected.getXsize(), projected.getYsize());
            float scale = (float) (GUI_TARGET_OCCUPANCY / Math.max(1.0D, projectedSize));
            specs.put(kind, new GuiSpec(centerX, centerY, centerZ, scale));
        }
        return Map.copyOf(specs);
    }

    private record GuiSpec(double centerX, double centerY, double centerZ, float scale) {
    }

    private enum MineKind {
        AP, HE, SHRAP, FAT, NAVAL;

        private static MineKind of(Block block) {
            if (block instanceof NavalMineBlock) {
                return NAVAL;
            }
            if (!(block instanceof LandmineBlock landmine)) {
                return null;
            }
            return switch (landmine.kind()) {
                case AP -> AP;
                case HE -> HE;
                case SHRAP -> SHRAP;
                case FAT -> FAT;
            };
        }
    }
}
