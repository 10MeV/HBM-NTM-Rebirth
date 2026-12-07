package com.hbm.ntm.client.render;

/**
 * OBJ callers whose local pose must be composed with RenderSystem's model-view at buffer flush.
 * Shared by ParticleEngine and orthographic entity previews; world entity poses remain eligible
 * for the normal GPU backend. The default scope leaves winding unchanged; the GUI projection
 * scope additionally accounts for the orthographic Y reflection without setting item context.
 */
public final class LegacyModelViewRenderContext {
    private static final ThreadLocal<Integer> DEPTH = new ThreadLocal<>();
    private static final Scope SCOPE = new Scope();
    private static final ThreadLocal<Integer> GUI_PROJECTION_DEPTH = new ThreadLocal<>();
    private static final GuiProjectionScope GUI_PROJECTION_SCOPE = new GuiProjectionScope();

    /** GuiGraphics uses a Y-reflected orthographic projection, independently of item rendering. */
    public static GuiProjectionScope enterGuiProjection() {
        enter();
        Integer depth = GUI_PROJECTION_DEPTH.get();
        GUI_PROJECTION_DEPTH.set(depth == null ? 1 : depth + 1);
        return GUI_PROJECTION_SCOPE;
    }

    public static boolean hasGuiProjection() { return GUI_PROJECTION_DEPTH.get() != null; }

    public static final class GuiProjectionScope implements AutoCloseable {
        private GuiProjectionScope() { }
        @Override public void close() {
            Integer depth = GUI_PROJECTION_DEPTH.get();
            if (depth == null || depth <= 1) GUI_PROJECTION_DEPTH.remove();
            else GUI_PROJECTION_DEPTH.set(depth - 1);
            exit();
        }
    }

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
