package com.hbm.ntm.client.render;

/**
 * OBJ callers whose local pose must be composed with RenderSystem's model-view at buffer flush.
 * Shared by ParticleEngine and orthographic entity previews; world entity poses remain eligible
 * for the normal GPU backend. No item-context flag is set, so mesh winding stays unchanged.
 */
public final class LegacyModelViewRenderContext {
    private static final ThreadLocal<Integer> DEPTH = new ThreadLocal<>();
    private static final Scope SCOPE = new Scope();

    public static Scope enter() {
        Integer depth = DEPTH.get();
        DEPTH.set(depth == null ? 1 : depth + 1);
        return SCOPE;
    }

    public static boolean isActive() {
        return DEPTH.get() != null;
    }

    static void exit() {
        Integer depth = DEPTH.get();
        if (depth == null || depth <= 1) {
            DEPTH.remove();
        } else {
            DEPTH.set(depth - 1);
        }
    }

    public static final class Scope implements AutoCloseable {
        private Scope() { }

        @Override
        public void close() {
            exit();
        }
    }

    private LegacyModelViewRenderContext() { }
}
