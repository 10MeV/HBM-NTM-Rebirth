package com.hbm.ntm.client.render;

import com.hbm.ntm.client.obj.LegacyLineRenderer;
import com.hbm.ntm.client.obj.LegacyTexturedRenderMode;
import com.hbm.ntm.item.DrillGunItem;
import com.hbm.ntm.util.RayTraceUtil;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderHighlightEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;

/**
 * Source-backed replacement for the 1.7.10 drill selection overlay.  The old handler cancelled the vanilla
 * highlight whenever a drill was held, including when the extended-reach ray did not find a block.
 */
@OnlyIn(Dist.CLIENT)
public final class DrillGunHighlightRenderer {
    private static final double EXPAND = 0.002D;
    private static final int WHITE = 0xFFFFFF;
    private static final int DARK_RED = 0x800000;
    private static final int ALPHA = 102;
    private static final float LINE_WIDTH = 2.0F;

    /**
     * @return true when the legacy drill path owned this highlight event.
     */
    public static boolean render(RenderHighlightEvent.Block event) {
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            return false;
        }

        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof DrillGunItem drill)) {
            return false;
        }

        event.setCanceled(true);
        return true;
    }

    /** The vanilla highlight event is absent when the target exceeds the normal player reach. */
    public static void renderWorld(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null || minecraft.options.hideGui || minecraft.getCameraEntity() != player) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof DrillGunItem drill)) {
            return;
        }
        HitResult target = RayTraceUtil.getMouseOverLegacy(player, drill.highlightReach(stack));
        if (target.getType() == HitResult.Type.BLOCK && target instanceof BlockHitResult blockHit) {
            MultiBufferSource.BufferSource buffer = minecraft.renderBuffers().bufferSource();
            draw(event, buffer, blockHit.getBlockPos(), player.isShiftKeyDown() ? 0 : drill.highlightArea(stack));
            buffer.endBatch(LegacyLineRenderer.type(LINE_WIDTH, LegacyTexturedRenderMode.CUTOUT_NO_CULL, ALPHA));
        }
    }

    private static void draw(RenderLevelStageEvent event, MultiBufferSource buffer, BlockPos origin, int area) {
        Vec3 cameraPos = event.getCamera().getPosition();
        double offsetX = origin.getX() - cameraPos.x;
        double offsetY = origin.getY() - cameraPos.y;
        double offsetZ = origin.getZ() - cameraPos.z;

        VertexConsumer consumer = LegacyLineRenderer.consumer(buffer, LINE_WIDTH,
                LegacyTexturedRenderMode.CUTOUT_NO_CULL, ALPHA);
        PoseStack.Pose pose = event.getPoseStack().last();
        if (area <= 0) {
            box(consumer, pose, offsetX, offsetY, offsetZ, 0, DARK_RED);
            return;
        }

        box(consumer, pose, offsetX, offsetY, offsetZ, 0, WHITE);
        LegacyLineRenderer.box(consumer, pose,
                -area - EXPAND + offsetX, -area - EXPAND + offsetY, -area - EXPAND + offsetZ,
                1.0D + area + EXPAND + offsetX, 1.0D + area + EXPAND + offsetY, 1.0D + area + EXPAND + offsetZ,
                DARK_RED, ALPHA);
    }

    private static void box(VertexConsumer consumer, PoseStack.Pose pose,
            double offsetX, double offsetY, double offsetZ, int area, int color) {
        LegacyLineRenderer.box(consumer, pose,
                -area - EXPAND + offsetX, -area - EXPAND + offsetY, -area - EXPAND + offsetZ,
                1.0D + area + EXPAND + offsetX, 1.0D + area + EXPAND + offsetY, 1.0D + area + EXPAND + offsetZ,
                color, ALPHA);
    }

    private DrillGunHighlightRenderer() {
    }
}
