package com.hbm.ntm.client.plume;

import com.hbm.ntm.client.obj.LegacyTexturedRenderMode;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexMultiConsumer;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/** Observe only world-space alpha layers in the block-entity pass of a visible exhaust. */
public final class PlumeOcclusion {
    private static boolean active;

    private PlumeOcclusion() {}

    static void begin() {
        active = true;
    }

    static void end() {
        active = false;
    }

    public static boolean accepts(LegacyTexturedRenderMode mode) {
        return active && switch (mode) {
            case TRANSLUCENT, TRANSLUCENT_NO_DEPTH_WRITE, LIGHTMAP_ONLY_TRANSLUCENT_NO_DEPTH_WRITE,
                    TRANSLUCENT_DEPTH_WRITE, TRANSLUCENT_CULL_DEPTH_WRITE, TRANSLUCENT_REVERSED_CULL_DEPTH_WRITE -> RenderSystem.isOnRenderThread();
            default -> false;
        };
    }

    public static boolean intersects(Matrix4f pose, float minX, float minY, float minZ,
                                     float maxX, float maxY, float maxZ) {
        return active && PlumeLibrary.Backend.BATCH.intersects(pose, minX, minY, minZ, maxX, maxY, maxZ);
    }

    public static VertexConsumer mask(ResourceLocation texture, LegacyTexturedRenderMode mode, VertexFormat.Mode primitive) {
        int cull = switch (mode) {
            case TRANSLUCENT_CULL_DEPTH_WRITE -> 1;
            case TRANSLUCENT_REVERSED_CULL_DEPTH_WRITE -> -1;
            default -> 0;
        };
        boolean writesDepth = cull != 0 || mode == LegacyTexturedRenderMode.TRANSLUCENT_DEPTH_WRITE
                || mode == LegacyTexturedRenderMode.TRANSLUCENT && texture != null;
        return PlumeLibrary.Backend.BATCH.occluder(texture, primitive, cull, writesDepth);
    }

    public static VertexConsumer track(VertexConsumer original, ResourceLocation texture,
                                       LegacyTexturedRenderMode mode, VertexFormat.Mode primitive) {
        return accepts(mode) ? VertexMultiConsumer.create(original, mask(texture, mode, primitive)) : original;
    }
}
