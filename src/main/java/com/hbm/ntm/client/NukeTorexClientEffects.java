package com.hbm.ntm.client;

import com.hbm.ntm.client.render.HbmRenderEffects;
import com.hbm.ntm.entity.effect.NukeTorexEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

public final class NukeTorexClientEffects {
    // Tracking can replace the client entity while the same explosion is still alive.
    // Weak level keys prevent one world's UUIDs from leaking into another session.
    private static final Map<Level, Map<UUID, Long>> CONSUMED_SHOCKWAVES = new WeakHashMap<>();

    private NukeTorexClientEffects() {
    }

    public static void updateFlash(Level level, int age) {
        if (level instanceof ClientLevel clientLevel) {
            clientLevel.setSkyFlashTime(Math.max(clientLevel.getSkyFlashTime(), 4));
        }
        if (age < 10) {
            NukeHudEffects.triggerFlash();
        }
    }

    public static void spawnWarpShockwave(double x, double y, double z, int age) {
        HbmRenderEffects.spawnTorexWarpShockwave(x, y, z, age);
    }

    public static Player localPlayer() {
        return Minecraft.getInstance().player;
    }

    public static boolean hasConsumedShockwave(NukeTorexEntity entity) {
        Map<UUID, Long> consumed = CONSUMED_SHOCKWAVES.get(entity.level());
        if (consumed == null) {
            return false;
        }
        long now = entity.level().getGameTime();
        consumed.values().removeIf(expiry -> expiry < now);
        return consumed.containsKey(entity.getUUID());
    }

    public static void rememberConsumedShockwave(NukeTorexEntity entity) {
        long now = entity.level().getGameTime();
        Map<UUID, Long> consumed = CONSUMED_SHOCKWAVES.computeIfAbsent(entity.level(), key -> new HashMap<>());
        consumed.values().removeIf(expiry -> expiry < now);
        consumed.put(entity.getUUID(), now + Math.max(0, entity.getMaxAge() - entity.tickCount) + 20L);
    }

    public static boolean applyShockwaveShake(Player player) {
        if (player == null || !NukeHudEffects.triggerShake()) {
            return false;
        }
        player.animateHurt(0.0F);
        player.hurtTime = 15;
        player.hurtDuration = 15;
        return true;
    }
}
