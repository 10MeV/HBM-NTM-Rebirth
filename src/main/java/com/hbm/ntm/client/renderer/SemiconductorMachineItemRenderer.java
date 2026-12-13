package com.hbm.ntm.client.renderer;

import com.hbm.ntm.block.SemiconductorMachineBlock;
import com.hbm.ntm.block.SemiconductorMachineKind;
import com.hbm.ntm.client.obj.ObjAnimatedScenes;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public final class SemiconductorMachineItemRenderer extends BlockEntityWithoutLevelRenderer {
    public static final SemiconductorMachineItemRenderer INSTANCE = new SemiconductorMachineItemRenderer();
    private SemiconductorMachineItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }
    @Override public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose,
            MultiBufferSource buffer, int light, int overlay) {
        if (!(stack.getItem() instanceof BlockItem item) || !(item.getBlock() instanceof SemiconductorMachineBlock block)) return;
        var kind = block.kind();
        pose.pushPose();
        pose.translate(.5, .5, .5);
        if (context == ItemDisplayContext.GUI) {
            pose.mulPose(Axis.XP.rotationDegrees(20));
            // Authored machine fronts face north (-Z); turn them toward the GUI camera.
            pose.mulPose(Axis.YP.rotationDegrees(145));
        }
        float scale = .8F / Math.max(kind.width(), Math.max(kind.height(), kind.depth()));
        if (context == ItemDisplayContext.GUI && kind == SemiconductorMachineKind.WAFER_DICER) {
            scale *= .8F;
        }
        pose.scale(scale, scale, scale);
        pose.translate(-kind.width() / 2.0, -kind.height() / 2.0, -kind.depth() / 2.0);
        ObjAnimatedScenes.get(kind.scene()).render(0, pose, buffer, light, overlay);
        pose.popPose();
    }
}
