package com.hbm.ntm.client.render;

import com.hbm.ntm.HbmNtm;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/** Render-thread scratch target. A failed capture must never become a post-process input. */
public final class EffectFramebuffer {
    private static final long RETRY_MILLIS = 3000;
    private static long nextWarning;
    private final boolean depth;
    private Target target;
    private long retryAllocation;
    private long retryBlit;

    public EffectFramebuffer(boolean depth) {
        this.depth = depth;
    }

    RenderTarget target() {
        return target;
    }

    boolean matches(RenderTarget world) {
        return matches(target, world, depth);
    }

    public static boolean matches(RenderTarget copy, RenderTarget world, boolean needDepth) {
        return copy != null && copy.frameBufferId > 0 && copy.getColorTextureId() > 0
                && copy.width == world.width && copy.height == world.height
                && (!needDepth || copy.useDepth && copy.getDepthTextureId() > 0
                && copy.isStencilEnabled() == world.isStencilEnabled());
    }

    /** A texture copy can succeed even when the original draw framebuffer is incomplete. */
    boolean bindForEffects(RenderTarget world) {
        if (retryAllocation != 0 || !matches(world)) return false;
        target.bindWrite(true);
        if (retryBlit == 0 || GL30.glCheckFramebufferStatus(GL30.GL_DRAW_FRAMEBUFFER) == GL30.GL_FRAMEBUFFER_COMPLETE) {
            return true;
        }
        world.bindWrite(true);
        retryAllocation = System.currentTimeMillis() + RETRY_MILLIS;
        return false;
    }

    /** Forge can enable packed depth/stencil in place, but cannot turn it back off. */
    boolean prepare(RenderTarget world) {
        if (world.width <= 0 || world.height <= 0 || world.frameBufferId <= 0 || world.getColorTextureId() <= 0
                || depth && (!world.useDepth || world.getDepthTextureId() <= 0)) return false;
        if (retryAllocation != 0) {
            // A broken target may still have the right dimensions. Rebuild it on the
            // next attempt, without allocating or retrying the bad copy every frame.
            if (System.currentTimeMillis() < retryAllocation && (target == null || matches(world))) return false;
        } else if (matches(world)) return true;

        float[] clear = new float[4];
        int[] viewport = new int[4];
        GL11.glGetFloatv(GL11.GL_COLOR_CLEAR_VALUE, clear);
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
        try {
            close();
            target = new Target(depth);
            target.allocate(world);
            return true;
        } catch (RuntimeException error) {
            close();
            retryAllocation = System.currentTimeMillis() + RETRY_MILLIS;
            if (shouldWarn()) HbmNtm.LOGGER.warn("Cannot allocate effect framebuffer. Keeping the world image", error);
            return false;
        } finally {
            world.bindWrite(false);
            RenderSystem.viewport(viewport[0], viewport[1], viewport[2], viewport[3]);
            RenderSystem.clearColor(clear[0], clear[1], clear[2], clear[3]);
        }
    }

    /**
     * Usually a single GPU blit. If a driver rejects it, copy each requested texture
     * directly from the read framebuffer, with no destination FBO or CPU readback.
     * Do not repeatedly issue a known bad blit on every frame of a persistent effect.
     */
    boolean capture(RenderTarget world, int mask) {
        if (retryAllocation != 0 || !matches(world) || world.frameBufferId <= 0
                || world.frameBufferId == target.frameBufferId) return false;
        if (retryBlit == 0 || System.currentTimeMillis() >= retryBlit) {
            if (blit(world.frameBufferId, target.frameBufferId, 0, 0, 0, 0, world.width, world.height, mask)) {
                retryBlit = 0;
                return true;
            }
            retryBlit = System.currentTimeMillis() + RETRY_MILLIS;
        }
        if (copyTextures(world, mask)) return true;
        retryAllocation = System.currentTimeMillis() + RETRY_MILLIS;
        return false;
    }

    private boolean copyTextures(RenderTarget world, int mask) {
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, world.frameBufferId);
        int previous = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        try {
            if ((mask & GL11.GL_COLOR_BUFFER_BIT) != 0 && !copyTexture(target.getColorTextureId())) return false;
            return (mask & GL11.GL_DEPTH_BUFFER_BIT) == 0 || copyTexture(target.getDepthTextureId());
        } finally {
            GlStateManager._bindTexture(previous);
        }
    }

    private boolean copyTexture(int texture) {
        if (texture <= 0) return false;
        GlStateManager._bindTexture(texture);
        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, target.width, target.height);
        return checkError();
    }

    /** The caller restores its own read/draw bindings. Never accept a scissored partial copy. */
    public static boolean blit(int from, int to, int srcX, int srcY, int dstX, int dstY,
            int width, int height, int mask) {
        if (from <= 0 || to <= 0 || from == to || width <= 0 || height <= 0) return false;
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, from);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, to);
        boolean scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        if (scissor) GL11.glDisable(GL11.GL_SCISSOR_TEST);
        try {
            GlStateManager._glBlitFrameBuffer(srcX, srcY, srcX + width, srcY + height,
                    dstX, dstY, dstX + width, dstY + height, mask, GL11.GL_NEAREST);
            return checkError();
        } finally {
            if (scissor) GL11.glEnable(GL11.GL_SCISSOR_TEST);
        }
    }

    public static boolean checkError() {
        int error = GL11.glGetError();
        if (error == GL11.GL_NO_ERROR) return true;
        // GL errors are sticky. An earlier unrelated draw can leave one pending,
        // so keep the conservative rejection without blaming a specific operation.
        if (shouldWarn()) HbmNtm.LOGGER.warn("OpenGL error 0x{} pending at effect capture. Discarding the copy",
                Integer.toHexString(error));
        return false;
    }

    private static boolean shouldWarn() {
        long now = System.currentTimeMillis();
        if (now < nextWarning) return false;
        nextWarning = now + 30000;
        return true;
    }

    void close() {
        if (target != null) target.destroyBuffers();
        target = null;
        retryAllocation = retryBlit = 0;
    }

    /** Allocate only once, even for stencil. enableStencil() already calls resize(). */
    public static final class Target extends RenderTarget {
        public Target(boolean depth) {
            super(depth);
        }

        public void allocate(RenderTarget world) {
            allocate(world.width, world.height, world.isStencilEnabled());
        }

        public void allocate(int width, int height, boolean stencil) {
            if (useDepth && stencil && !isStencilEnabled()) {
                viewWidth = width;
                viewHeight = height;
                enableStencil();
            } else {
                resize(width, height, Minecraft.ON_OSX);
            }
        }
    }
}
