package com.hbm.ntm.client.renderer;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.client.render.shader.HbmShaderCompatibilityDetector;
import com.hbm.ntm.entity.projectile.BulletProjectileEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.LinkedHashMap;
import java.util.Map;

/** Completes MK4's already received terminal interpolation outside the world entity lifecycle. */
@Mod.EventBusSubscriber(modid = HbmNtm.MOD_ID, value = Dist.CLIENT)
public final class ClientBulletTerminalTrails {
    private static final Map<BulletProjectileEntity, Boolean> ACTIVE = new LinkedHashMap<>();

    private ClientBulletTerminalTrails() {
    }

    @SubscribeEvent
    public static void onLeaveLevel(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() instanceof BulletProjectileEntity bullet
                && bullet.getRemovalReason() == Entity.RemovalReason.DISCARDED
                && bullet.hasPendingLegacyTerminalTracer()) {
            // This event runs inside the section manager's removal callback.
            // Do not move the detached entity until that callback has returned.
            ACTIVE.putIfAbsent(bullet, false);
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            ACTIVE.clear();
        } else if (!minecraft.isPaused()) {
            ACTIVE.entrySet().removeIf(entry -> {
                BulletProjectileEntity bullet = entry.getKey();
                if (bullet.level() != minecraft.level || !bullet.advanceLegacyTerminalTracer()) return true;
                entry.setValue(true);
                return false;
            });
        }
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES
                || HbmShaderCompatibilityDetector.isRenderingShadowPass()) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            ACTIVE.clear();
            return;
        }
        Vec3 camera = event.getCamera().getPosition();
        float partialTick = event.getPartialTick();
        var dispatcher = minecraft.getEntityRenderDispatcher();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        ACTIVE.entrySet().removeIf(entry -> entry.getKey().level() != minecraft.level);
        for (var entry : ACTIVE.entrySet()) {
            BulletProjectileEntity bullet = entry.getKey();
            if (!entry.getValue()) {
                bullet.advanceLegacyTerminalTracer();
                entry.setValue(true);
            }
            if (!dispatcher.shouldRender(bullet, event.getFrustum(), camera.x, camera.y, camera.z)) continue;
            dispatcher.render(bullet,
                    Mth.lerp((double) partialTick, bullet.xOld, bullet.getX()) - camera.x,
                    Mth.lerp((double) partialTick, bullet.yOld, bullet.getY()) - camera.y,
                    Mth.lerp((double) partialTick, bullet.zOld, bullet.getZ()) - camera.z,
                    0.0F, partialTick, event.getPoseStack(), buffers,
                    dispatcher.getPackedLightCoords(bullet, partialTick));
        }
        // The level renderer owns the shared buffer and its normal flush.
    }
}
