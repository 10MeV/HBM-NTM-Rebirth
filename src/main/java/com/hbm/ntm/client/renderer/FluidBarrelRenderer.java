package com.hbm.ntm.client.renderer;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.FluidBarrelBlock;
import com.hbm.ntm.blockentity.FluidBarrelBlockEntity;
import com.hbm.ntm.client.obj.LegacyBarrelObjRenderer;
import com.hbm.ntm.fluid.FluidType;
import com.hbm.ntm.fluid.HbmFluidConnectionUtil;
import com.hbm.ntm.fluid.HbmFluids;
import com.hbm.ntm.client.render.LegacyMachineEffectPresenter.PresentStage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.hbm.ntm.client.render.LegacyPoseRotations;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

public class FluidBarrelRenderer implements BlockEntityRenderer<FluidBarrelBlockEntity> {
    private static final ResourceLocation BARREL_PLASTIC = barrelModelTexture("barrel_plastic");
    private static final ResourceLocation BARREL_STEEL = barrelModelTexture("barrel_steel");
    private static final ResourceLocation BARREL_TCALLOY = barrelModelTexture("barrel_tcalloy");
    private static final ResourceLocation BARREL_ANTIMATTER = barrelModelTexture("barrel_antimatter");

    public FluidBarrelRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public int getViewDistance() {
        return LegacyBlockEntityRenderDistances.machine();
    }

    @Override
    public boolean shouldRender(FluidBarrelBlockEntity barrel, Vec3 cameraPos) {
        return hasRenderableFluid(barrel)
                && BlockEntityRenderer.super.shouldRender(barrel, cameraPos)
                && LegacyBlockEntityRenderCulling.shouldRenderMachine(barrel, getViewDistance());
    }

    @Override
    public void render(FluidBarrelBlockEntity barrel, float partialTick, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay) {
        FluidType type = barrel.getTank().getTankType();
        if (!hasRenderableFluid(barrel)) {
            return;
        }
        if (!LegacyBlockEntityRenderCulling.shouldRenderMachine(barrel, getViewDistance())) {
            return;
        }
        int modelLight = LegacyRenderLighting.resolveMultiblockLight(barrel, packedLight);
        ResourceLocation barrelTexture = barrelTexture(barrel.getVariant());

        poseStack.pushPose();
        poseStack.translate(0.5D, 0.5D, 0.5D);
        try (var cullingScope = LegacyBlockEntityRenderCulling.recordMachineSubmissionScope(barrel)) {
            renderConnectorIfConnected(barrel, Direction.EAST, 0.0F, barrelTexture, poseStack, buffer, modelLight,
                    packedOverlay);
            renderConnectorIfConnected(barrel, Direction.WEST, 180.0F, barrelTexture, poseStack, buffer, modelLight,
                    packedOverlay);
            renderConnectorIfConnected(barrel, Direction.NORTH, 90.0F, barrelTexture, poseStack, buffer, modelLight,
                    packedOverlay);
            renderConnectorIfConnected(barrel, Direction.SOUTH, -90.0F, barrelTexture, poseStack, buffer, modelLight,
                    packedOverlay);
            LegacyFluidTankRenderHelper.enqueueFluidBarrelDiamonds(PresentStage.AFTER_BLOCK_ENTITIES,
                    type, poseStack, buffer, packedLight, packedOverlay);
        }
        poseStack.popPose();
    }

    private static boolean hasRenderableFluid(FluidBarrelBlockEntity barrel) {
        FluidType type = barrel.getTank().getTankType();
        // RenderFluidBarrel displays the selected fluid's label even while empty.
        return type != null && type != HbmFluids.NONE;
    }

    private static void renderConnectorIfConnected(FluidBarrelBlockEntity barrel, Direction direction, float yawDegrees,
            ResourceLocation barrelTexture, PoseStack poseStack, MultiBufferSource buffer, int packedLight,
            int packedOverlay) {
        if (!HbmFluidConnectionUtil.canRenderConnection(barrel.getLevel(), barrel.getBlockPos(),
                direction, barrel.getTank().getTankType())) {
            return;
        }

        poseStack.pushPose();
        LegacyPoseRotations.rotateYDegrees(poseStack, yawDegrees);
        poseStack.translate(0.0D, -0.5D, 0.0D);
        LegacyBarrelObjRenderer.renderConnector(barrelTexture, poseStack, buffer, packedLight, packedOverlay,
                0.0F, 0.0F, 0.0F);
        poseStack.popPose();
    }

    private static ResourceLocation barrelTexture(FluidBarrelBlock.Variant variant) {
        return switch (variant) {
            case PLASTIC -> BARREL_PLASTIC;
            // RenderFluidBarrel binds the steel connector texture for corroded barrels too.
            case CORRODED -> BARREL_STEEL;
            case STEEL -> BARREL_STEEL;
            case TCALLOY -> BARREL_TCALLOY;
            case ANTIMATTER -> BARREL_ANTIMATTER;
        };
    }

    private static ResourceLocation barrelModelTexture(String name) {
        return new ResourceLocation(HbmNtm.MOD_ID, "textures/block/" + name + ".png");
    }
}
