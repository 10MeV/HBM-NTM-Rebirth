package com.hbm.ntm.client.render;

import com.hbm.ntm.HbmNtm;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.ModList;

/** Keeps large static models on Embeddium's native full-float terrain pipeline. */
public final class HbmChunkVertexCompatibility {
    private static boolean initialized;
    private static Method options;
    private static Field performance;
    private static Field compactVertices;

    private HbmChunkVertexCompatibility() { }

    /** Called on the client thread, before world creation and after options can change. */
    public static void ensureFullPrecision() {
        if (!initialized) {
            initialized = true;
            if (!ModList.get().isLoaded("embeddium")) return;
            try {
                Class<?> client = Class.forName("me.jellysquid.mods.sodium.client.SodiumClientMod");
                Method getter = client.getMethod("options");
                Field settings = getter.getReturnType().getField("performance");
                Field compact = settings.getType().getField("useCompactVertexFormat");
                if (compact.getType() != boolean.class) throw new NoSuchFieldException("compact vertex flag");
                Class.forName("me.jellysquid.mods.sodium.client.render.chunk.vertex.format.impl.VanillaLikeChunkVertex",
                        false, client.getClassLoader());
                performance = settings;
                compactVertices = compact;
                options = getter;
            } catch (ReflectiveOperationException | LinkageError exception) {
                throw new IllegalStateException("HBM requires Embeddium's full-precision chunk vertex format. "
                        + "This Embeddium version is unsupported; upgrade Embeddium "
                        + "(verified: 0.2.12 and 0.3.x for Minecraft 1.20.1).", exception);
            }
        }
        if (options == null) return;
        try {
            Object settings = performance.get(options.invoke(null));
            if (!compactVertices.getBoolean(settings)) return;
            // Use the renderer's own format selection, not a new encoder, shader, or BER fallback.
            // Do not save or rewrite the user's Embeddium configuration file.
            compactVertices.setBoolean(settings, false);
            HbmNtm.LOGGER.info("HBM selected Embeddium full-precision chunk vertices to prevent "
                    + "large static models wrapping at section boundaries; terrain batching remains enabled");
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level != null) {
                // An options screen can recreate the terrain renderer before the next client tick.
                // Recreate it once with the corrected format and discard every old-format mesh.
                minecraft.levelRenderer.allChanged();
                HbmClientGeometryInvalidation.noteWorldGeometryChanged();
            }
        } catch (ReflectiveOperationException | RuntimeException exception) {
            options = null;
            HbmNtm.LOGGER.warn("HBM failed to select Embeddium full-precision chunk vertices", exception);
        }
    }
}
