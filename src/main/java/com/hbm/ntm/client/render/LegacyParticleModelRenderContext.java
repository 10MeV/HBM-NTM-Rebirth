package com.hbm.ntm.client.render;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Marks OBJ submissions made from {@code ParticleEngine#render}.
 *
 * <p>Particle model poses are camera-relative local transforms. The particle engine keeps the
 * camera rotation in RenderSystem's active model-view matrix, so an immediate OBJ draw must not
 * replace that matrix with the local pose. The shared OBJ backend uses this scope to retain the
 * caller-owned buffer path, where the active particle model-view matrix is applied exactly once
 * when the batch is flushed.</p>
 */
@OnlyIn(Dist.CLIENT)
public final class LegacyParticleModelRenderContext {
    private static final Scope SCOPE = new Scope();

    public static Scope enter() {
        LegacyModelViewRenderContext.enter();
        return SCOPE;
    }

    public static boolean isActive() {
        return LegacyModelViewRenderContext.isActive();
    }

    public static final class Scope implements AutoCloseable {
        private Scope() {
        }

        @Override
        public void close() {
            LegacyModelViewRenderContext.exit();
        }
    }

    private LegacyParticleModelRenderContext() {
    }
}
