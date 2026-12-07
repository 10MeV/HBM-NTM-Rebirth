package com.hbm.ntm.client.render;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Explicit caller-owned fixed-function lighting, before NEW_ENTITY normal quantization. */
public final class LegacyFixedFunctionLighting implements AutoCloseable {
    private static final ThreadLocal<LegacyFixedFunctionLighting> CURRENT = new ThreadLocal<>();
    private final LegacyFixedFunctionLighting previous;
    private final Vector3f light0, light1;

    private LegacyFixedFunctionLighting(Vector3f light0, Vector3f light1) {
        previous = CURRENT.get();
        this.light0 = light0 == null ? null : new Vector3f(light0).normalize();
        this.light1 = light1 == null ? null : new Vector3f(light1).normalize();
        CURRENT.set(this);
    }

    public static LegacyFixedFunctionLighting enter(Vector3f light0, Vector3f light1) {
        if (!LegacyModelViewRenderContext.isActive()) {
            throw new IllegalStateException("Fixed-function lighting requires a caller-owned buffer scope");
        }
        return new LegacyFixedFunctionLighting(light0, light1);
    }

    public static LegacyFixedFunctionLighting suspend() { return new LegacyFixedFunctionLighting(null, null); }

    public static boolean isActive() { return CURRENT.get() != null && CURRENT.get().light0 != null; }

    /** OpenGL 2.1 section 2.11.3: inverse transpose times reciprocal inverse row-three length. */
    public static Matrix3f rescaledNormal(Matrix4f position) {
        Matrix3f inverse = new Matrix3f(position).invert();
        float length = (float) Math.sqrt(inverse.m02() * inverse.m02()
                + inverse.m12() * inverse.m12() + inverse.m22() * inverse.m22());
        if (!inverse.isFinite() || !(length > 0)) return new Matrix3f().zero();
        return inverse.transpose().scale(1F / length);
    }

    public static float factor(Vector3f normal) {
        LegacyFixedFunctionLighting lighting = CURRENT.get();
        if (lighting == null || lighting.light0 == null) return 1F;
        // GL_RESCALE_NORMAL deliberately does not normalize a nonuniformly scaled normal.
        return Math.min(1F, .4F + .6F * Math.max(0F, normal.dot(lighting.light0))
                + .6F * Math.max(0F, normal.dot(lighting.light1)));
    }

    @Override public void close() {
        if (previous == null) CURRENT.remove(); else CURRENT.set(previous);
    }
}
