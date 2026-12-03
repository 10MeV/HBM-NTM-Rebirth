package com.hbm.ntm.client;

import com.hbm.ntm.client.anim.LegacyBusAnimation;
import com.hbm.ntm.client.anim.LegacyBusAnimationLoader;
import com.hbm.ntm.client.anim.LegacyHbmAnimations;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

public final class ClientItemAnimationHandler {
    private static final Map<ResourceLocation, Map<String, LegacyBusAnimation>> CACHE = new HashMap<>();

    public static void handle(int slot, int rail, String itemKey, ResourceLocation animationFile, String animationName, boolean holdLastFrame) {
        LegacyBusAnimation animation = getAnimation(animationFile, animationName);
        if (animation != null) {
            LegacyHbmAnimations.start(slot, rail, itemKey, animation, holdLastFrame);
        }
    }

    /** Cached template; callers changing its timing or keyframes must copy it first. */
    public static LegacyBusAnimation getAnimation(ResourceLocation animationFile, String animationName) {
        if (animationName == null) return null;
        return CACHE.computeIfAbsent(animationFile, LegacyBusAnimationLoader::load).get(animationName);
    }

    private ClientItemAnimationHandler() {
    }
}
