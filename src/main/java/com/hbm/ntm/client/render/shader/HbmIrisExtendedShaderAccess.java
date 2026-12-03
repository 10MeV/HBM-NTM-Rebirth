package com.hbm.ntm.client.render.shader;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.client.obj.LegacyWavefrontModel;
import com.hbm.ntm.client.render.HbmRenderFrameLight;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraftforge.fml.ModList;
import org.lwjgl.opengl.GL20;

/**
 * Reflection-only bridge to Iris/Oculus ExtendedShader internals.
 *
 * <p>This is a capability and cache owner for the future companion-mesh path.
 * It intentionally does not enable shader-pack GPU rendering by itself.
 */
public final class HbmIrisExtendedShaderAccess {
    private static final String[] MAIN_SHADER_KEY_NAMES = {
            "BLOCK_ENTITY_DIFFUSE"};
    private static final String[] TRANSLUCENT_SHADER_KEY_NAMES = {
            "BE_TRANSLUCENT"};
    private static final String[] SHADOW_SHADER_KEY_NAMES = {
            "SHADOW_ENTITIES_CUTOUT"};
    private static final String[] COLOR_SHADOW_SHADER_KEY_NAMES = {"SHADOW_BASIC_COLOR"};
    private static final String[] LINE_SHADOW_SHADER_KEY_NAMES = {"SHADOW_LINES"};
    private static final String[] COLOR_MAIN_SHADER_KEY_NAMES = {"ENTITIES_EYES"};
    private static final String[] LINE_MAIN_SHADER_KEY_NAMES = {"LINES"};

    private static final AtomicLong currentPassId = new AtomicLong();
    private static final Map<String, Object> shaderKeyCache = new HashMap<>();
    private static final Int2ObjectOpenHashMap<IndexedQuadProgram> indexedQuadPrograms =
            new Int2ObjectOpenHashMap<>();
    private static long indexedQuadGeneration = -1L;

    private static volatile boolean initialized;
    private static volatile boolean reflectionAvailable;
    private static volatile boolean shaderKeyCandidatesBuilt;
    private static volatile Object[] mainShaderKeys = new Object[0];
    private static volatile Object[] translucentShaderKeys = new Object[0];
    private static volatile Object[] shadowShaderKeys = new Object[0];
    private static volatile Object[] colorShadowShaderKeys = new Object[0];
    private static volatile Object[] lineShadowShaderKeys = new Object[0];
    private static volatile Object[] colorMainShaderKeys = new Object[0];
    private static volatile Object[] lineMainShaderKeys = new Object[0];
    private static volatile ShaderInstance cachedColorMainShader;
    private static volatile ShaderInstance cachedLineMainShader;
    private static volatile long cachedColorMainPassId = -1L;
    private static volatile long cachedLineMainPassId = -1L;
    private static volatile Object lastResolvedColorMainKey;
    private static volatile Object lastResolvedLineMainKey;
    private static volatile long cachedMainPassId = -1L;
    private static volatile long cachedTranslucentPassId = -1L;
    private static volatile long cachedShadowPassId = -1L;
    private static volatile long cachedPipelineGeneration = -1L;
    private static volatile ShaderInstance cachedMainShader;
    private static volatile ShaderInstance cachedTranslucentShader;
    private static volatile ShaderInstance cachedShadowShader;
    private static volatile ShaderInstance cachedColorShadowShader;
    private static volatile ShaderInstance cachedLineShadowShader;
    private static volatile long cachedColorShadowPassId = -1L;
    private static volatile long cachedLineShadowPassId = -1L;
    private static volatile Object lastResolvedMainKey;
    private static volatile Object lastResolvedTranslucentKey;
    private static volatile Object lastResolvedShadowKey;
    private static volatile Object lastResolvedColorShadowKey;
    private static volatile Object lastResolvedLineShadowKey;

    private static Method getPipelineManager;
    private static Method getPipelineNullable;
    private static Class<?> shaderRenderingPipelineClass;
    private static Method getShaderMap;
    private static Class<?> shaderKeyClass;
    private static Method shaderMapGetShader;

    private static Object capturedRenderingStateInstance;
    private static Method setCurrentBlockEntityMethod;
    private static Method getCurrentBlockEntityMethod;
    private static MethodHandle setCurrentBlockEntityHandle;
    private static MethodHandle getCurrentBlockEntityHandle;
    private static MethodHandle setCurrentEntityHandle;
    private static MethodHandle getCurrentEntityHandle;

    private HbmIrisExtendedShaderAccess() {
    }

    /** Index reuse changes gl_VertexID, so unknown or ID-dependent programs keep GPU arrays. */
    public static boolean supportsIndexedQuadVertexReuse(ShaderInstance shader) {
        if (shader == null || shader.getId() <= 0) {
            return false;
        }
        long generation = HbmShaderCompatibilityDetector.pipelineGeneration();
        if (indexedQuadGeneration != generation) {
            indexedQuadPrograms.clear();
            indexedQuadGeneration = generation;
        }
        int program = shader.getId();
        IndexedQuadProgram cached = indexedQuadPrograms.get(program);
        if (cached != null && cached.shader() == shader) {
            return cached.eligible();
        }
        boolean eligible = linkedProgramAllowsVertexReuse(program);
        if (indexedQuadPrograms.size() >= 32) {
            indexedQuadPrograms.clear();
        }
        indexedQuadPrograms.put(program, new IndexedQuadProgram(shader, eligible, null));
        return eligible;
    }

    /** Adjacent draws may be consolidated only when fragment primitive IDs are unobservable too. */
    public static boolean supportsTriangleBatchConsolidation(ShaderInstance shader) {
        if (!supportsIndexedQuadVertexReuse(shader)) return false;
        int program = shader.getId();
        IndexedQuadProgram cached = indexedQuadPrograms.get(program);
        if (cached.consolidationEligible() != null) return cached.consolidationEligible();
        boolean eligible = linkedProgramAllowsConsolidation(program);
        indexedQuadPrograms.put(program, new IndexedQuadProgram(shader, true, eligible));
        return eligible;
    }

    private static boolean linkedProgramAllowsConsolidation(int program) {
        try {
            int count = GL20.glGetProgrami(program, GL20.GL_ATTACHED_SHADERS);
            if (count <= 0 || count > 16) return false;
            int[] shaders = new int[count];
            GL20.glGetAttachedShaders(program, null, shaders);
            boolean fragment = false;
            for (int attached : shaders) {
                int type = GL20.glGetShaderi(attached, GL20.GL_SHADER_TYPE);
                if (type != GL20.GL_VERTEX_SHADER && type != GL20.GL_FRAGMENT_SHADER) return false;
                fragment |= type == GL20.GL_FRAGMENT_SHADER;
                String source = GL20.glGetShaderSource(attached);
                if (!vertexSourceAllowsReuse(source) || source.contains("gl_PrimitiveID")
                        || source.contains("gl_DrawID")) return false;
            }
            return fragment;
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private static boolean linkedProgramAllowsVertexReuse(int program) {
        try {
            if (program <= 0 || !GL20.glIsProgram(program)) {
                return false;
            }
            int count = GL20.glGetProgrami(program, GL20.GL_ATTACHED_SHADERS);
            if (count <= 0 || count > 16) {
                return false;
            }
            int[] shaders = new int[count];
            GL20.glGetAttachedShaders(program, null, shaders);
            boolean foundVertexShader = false;
            for (int attached : shaders) {
                if (GL20.glGetShaderi(attached, GL20.GL_SHADER_TYPE) != GL20.GL_VERTEX_SHADER) {
                    continue;
                }
                foundVertexShader = true;
                String source = GL20.glGetShaderSource(attached);
                if (!vertexSourceAllowsReuse(source)) {
                    return false;
                }
            }
            return foundVertexShader;
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private static boolean vertexSourceAllowsReuse(String source) {
        // A repeated vertex invocation may be observable through IDs or shader-side writes.
        // Token construction and unexpanded includes prevent inspection of the actual vertex logic.
        return source != null && !source.isBlank() && !source.contains("gl_VertexID")
                && !source.contains("atomic") && !source.contains("Atomic") && !source.contains("imageStore")
                && !source.contains("##") && !source.matches("(?s).*\\bbuffer\\b.*")
                && !source.matches("(?s).*#\\s*include\\b.*");
    }

    private record IndexedQuadProgram(ShaderInstance shader, boolean eligible, Boolean consolidationEligible) { }

    public static void tickPass() {
        currentPassId.incrementAndGet();
        long generation = HbmShaderCompatibilityDetector.pipelineGeneration();
        if (generation != cachedPipelineGeneration) {
            cachedPipelineGeneration = generation;
            invalidateShaderCache();
        }
    }

    public static boolean isReflectionAvailable() {
        initialize();
        return reflectionAvailable;
    }

    public static ShaderInstance getBlockEntityShader(boolean shadowPass) {
        return getBlockEntityShader(shadowPass, false);
    }

    public static ShaderInstance getBlockEntityShader(boolean shadowPass, boolean translucent) {
        initialize();
        if (!reflectionAvailable) {
            return null;
        }
        long pass = currentPassId.get();
        if (shadowPass) {
            ShaderInstance cached = cachedShadowShader;
            if (cached != null && cachedShadowPassId == pass) {
                return cached;
            }
        } else if (translucent) {
            ShaderInstance cached = cachedTranslucentShader;
            if (cached != null && cachedTranslucentPassId == pass) {
                return cached;
            }
        } else {
            ShaderInstance cached = cachedMainShader;
            if (cached != null && cachedMainPassId == pass) {
                return cached;
            }
        }
        ShaderInstance shader = lookupShader(shadowPass, translucent);
        if (shadowPass) {
            cachedShadowShader = shader;
            cachedShadowPassId = pass;
        } else if (translucent) {
            cachedTranslucentShader = shader;
            cachedTranslucentPassId = pass;
        } else {
            cachedMainShader = shader;
            cachedMainPassId = pass;
        }
        return shader;
    }

    /** Match the caller's POSITION_COLOR / line shader, including its alpha-test contract. */
    public static ShaderInstance getUntexturedShadowShader(boolean lines) {
        initialize();
        if (!reflectionAvailable) {
            return null;
        }
        long pass = currentPassId.get();
        ShaderInstance cached = lines ? cachedLineShadowShader : cachedColorShadowShader;
        if (cached != null && (lines ? cachedLineShadowPassId : cachedColorShadowPassId) == pass) {
            return cached;
        }
        ShaderInstance shader = lookupShader(true, false, lines ? 2 : 1);
        if (lines) {
            cachedLineShadowShader = shader;
            cachedLineShadowPassId = pass;
        } else {
            cachedColorShadowShader = shader;
            cachedColorShadowPassId = pass;
        }
        return shader;
    }

    public static ShaderInstance getUntexturedMainShader(boolean lines) {
        initialize();
        if (!reflectionAvailable) {
            return null;
        }
        long pass = currentPassId.get();
        ShaderInstance cached = lines ? cachedLineMainShader : cachedColorMainShader;
        if (cached != null && (lines ? cachedLineMainPassId : cachedColorMainPassId) == pass) {
            return cached;
        }
        ShaderInstance shader = lookupShader(false, false, lines ? 4 : 3);
        if (lines) {
            cachedLineMainShader = shader;
            cachedLineMainPassId = pass;
        } else {
            cachedColorMainShader = shader;
            cachedColorMainPassId = pass;
        }
        return shader;
    }

    public static int setCurrentRenderedBlockEntity(int value) {
        initialize();
        if (!reflectionAvailable || capturedRenderingStateInstance == null) {
            return Integer.MIN_VALUE;
        }
        try {
            if (setCurrentBlockEntityHandle != null) {
                int previous = getCurrentBlockEntityHandle == null
                        ? 0
                        : (int) getCurrentBlockEntityHandle.invokeExact(capturedRenderingStateInstance);
                setCurrentBlockEntityHandle.invokeExact(capturedRenderingStateInstance, value);
                return previous;
            }
            if (setCurrentBlockEntityMethod == null) {
                return Integer.MIN_VALUE;
            }
            int previous = getCurrentBlockEntityMethod == null
                    ? 0
                    : (int) getCurrentBlockEntityMethod.invoke(capturedRenderingStateInstance);
            setCurrentBlockEntityMethod.invoke(capturedRenderingStateInstance, value);
            return previous;
        } catch (Throwable throwable) {
            return Integer.MIN_VALUE;
        }
    }

    public static void restoreCurrentRenderedBlockEntity(int previous) {
        if (previous == Integer.MIN_VALUE) {
            return;
        }
        initialize();
        if (!reflectionAvailable || capturedRenderingStateInstance == null) {
            return;
        }
        try {
            if (setCurrentBlockEntityHandle != null) {
                setCurrentBlockEntityHandle.invokeExact(capturedRenderingStateInstance, previous);
            } else if (setCurrentBlockEntityMethod != null) {
                setCurrentBlockEntityMethod.invoke(capturedRenderingStateInstance, previous);
            }
        } catch (Throwable ignored) {
        }
    }

    public static int pushMissingMachineEntityId() {
        if (!com.mojang.blaze3d.systems.RenderSystem.isOnRenderThread()
                || !HbmShaderCompatibilityDetector.isExternalShaderActive()) {
            return Integer.MIN_VALUE;
        }
        initialize();
        if (capturedRenderingStateInstance == null || getCurrentEntityHandle == null
                || setCurrentEntityHandle == null) {
            return Integer.MIN_VALUE;
        }
        try {
            int previous = (int) getCurrentEntityHandle.invokeExact(capturedRenderingStateInstance);
            // Iris stores this sentinel in an unsigned-short vertex attribute.
            // A block entity has no entity ID; -1 must not become entity 65535.
            if (previous != -1) {
                return Integer.MIN_VALUE;
            }
            setCurrentEntityHandle.invokeExact(capturedRenderingStateInstance, 0);
            return previous;
        } catch (Throwable ignored) {
            return Integer.MIN_VALUE;
        }
    }

    public static void restoreMissingMachineEntityId(int previous) {
        if (previous != -1 || setCurrentEntityHandle == null || capturedRenderingStateInstance == null) {
            return;
        }
        try {
            setCurrentEntityHandle.invokeExact(capturedRenderingStateInstance, previous);
        } catch (Throwable ignored) {
        }
    }

    public static void invalidateShaderCache() {
        indexedQuadPrograms.clear();
        indexedQuadGeneration = -1L;
        cachedMainShader = null;
        cachedTranslucentShader = null;
        cachedShadowShader = null;
        cachedColorShadowShader = null;
        cachedLineShadowShader = null;
        cachedColorMainShader = null;
        cachedLineMainShader = null;
        cachedColorMainPassId = -1L;
        cachedLineMainPassId = -1L;
        cachedMainPassId = -1L;
        cachedTranslucentPassId = -1L;
        cachedShadowPassId = -1L;
        cachedColorShadowPassId = -1L;
        cachedLineShadowPassId = -1L;
        HbmRenderFrameLight.invalidateCaches();
        HbmIrisRenderBatch.invalidateCaches();
        LegacyWavefrontModel.invalidateIrisCompanionShaderAttributeCaches();
    }

    public static Snapshot snapshot() {
        initialize();
        return new Snapshot(
                initialized,
                reflectionAvailable,
                shaderKeyCandidatesBuilt,
                mainShaderKeys.length,
                shadowShaderKeys.length,
                capturedRenderingStateInstance != null && setCurrentBlockEntityMethod != null,
                setCurrentBlockEntityHandle != null,
                cachedMainShader != null,
                cachedShadowShader != null,
                currentPassId.get(),
                cachedPipelineGeneration);
    }

    private static ShaderInstance lookupShader(boolean shadowPass, boolean translucent) {
        return lookupShader(shadowPass, translucent, 0);
    }

    private static ShaderInstance lookupShader(boolean shadowPass, boolean translucent, int shadowKind) {
        try {
            Object pipelineManager = getPipelineManager.invoke(null);
            if (pipelineManager == null) {
                return null;
            }
            Object pipeline = getPipelineNullable.invoke(pipelineManager);
            if (pipeline == null || !shaderRenderingPipelineClass.isInstance(pipeline)) {
                return null;
            }
            Object shaderMap = getShaderMap.invoke(pipeline);
            if (shaderMap == null) {
                return null;
            }
            ensureShaderKeyCandidatesBuilt();
            Object[] candidates = shadowKind == 1 ? colorShadowShaderKeys
                    : shadowKind == 2 ? lineShadowShaderKeys : shadowKind == 3 ? colorMainShaderKeys
                    : shadowKind == 4 ? lineMainShaderKeys : shadowPass ? shadowShaderKeys
                    : translucent ? translucentShaderKeys : mainShaderKeys;
            for (Object key : candidates) {
                Object instance = shaderMapGetShader.invoke(shaderMap, key);
                if (instance instanceof ShaderInstance shader) {
                    if (shadowKind == 1) {
                        if (lastResolvedColorShadowKey != key) {
                            lastResolvedColorShadowKey = key;
                            HbmNtm.LOGGER.info("HBM Iris/Oculus untextured shadow ExtendedShader resolved to {}", key);
                        }
                    } else if (shadowKind == 2) {
                        if (lastResolvedLineShadowKey != key) {
                            lastResolvedLineShadowKey = key;
                            HbmNtm.LOGGER.info("HBM Iris/Oculus line shadow ExtendedShader resolved to {}", key);
                        }
                    } else if (shadowKind == 3) {
                        if (lastResolvedColorMainKey != key) {
                            lastResolvedColorMainKey = key;
                            HbmNtm.LOGGER.info("HBM Iris/Oculus untextured main shader resolved to {}", key);
                        }
                    } else if (shadowKind == 4) {
                        if (lastResolvedLineMainKey != key) {
                            lastResolvedLineMainKey = key;
                            HbmNtm.LOGGER.info("HBM Iris/Oculus line main shader resolved to {}", key);
                        }
                    } else {
                        logResolvedKey(shadowPass, translucent, key);
                    }
                    return shader;
                }
            }
        } catch (ReflectiveOperationException | RuntimeException exception) {
            HbmNtm.LOGGER.debug("Skipped Iris/Oculus ExtendedShader lookup: {}", exception.toString());
        }
        return null;
    }

    private static void logResolvedKey(boolean shadowPass, boolean translucent, Object key) {
        if (shadowPass) {
            if (lastResolvedShadowKey != key) {
                lastResolvedShadowKey = key;
                HbmNtm.LOGGER.info("HBM Iris/Oculus shadow ExtendedShader resolved to {}", key);
            }
        } else if (translucent) {
            if (lastResolvedTranslucentKey != key) {
                lastResolvedTranslucentKey = key;
                HbmNtm.LOGGER.info("HBM Iris/Oculus translucent ExtendedShader resolved to {}", key);
            }
        } else if (lastResolvedMainKey != key) {
            lastResolvedMainKey = key;
            HbmNtm.LOGGER.info("HBM Iris/Oculus main ExtendedShader resolved to {}", key);
        }
    }

    private static void ensureShaderKeyCandidatesBuilt() {
        if (shaderKeyCandidatesBuilt) {
            return;
        }
        synchronized (shaderKeyCache) {
            if (shaderKeyCandidatesBuilt) {
                return;
            }
            mainShaderKeys = resolveShaderKeys(MAIN_SHADER_KEY_NAMES);
            translucentShaderKeys = resolveShaderKeys(TRANSLUCENT_SHADER_KEY_NAMES);
            shadowShaderKeys = resolveShaderKeys(SHADOW_SHADER_KEY_NAMES);
            colorShadowShaderKeys = resolveShaderKeys(COLOR_SHADOW_SHADER_KEY_NAMES);
            lineShadowShaderKeys = resolveShaderKeys(LINE_SHADOW_SHADER_KEY_NAMES);
            colorMainShaderKeys = resolveShaderKeys(COLOR_MAIN_SHADER_KEY_NAMES);
            lineMainShaderKeys = resolveShaderKeys(LINE_MAIN_SHADER_KEY_NAMES);
            shaderKeyCandidatesBuilt = true;
        }
    }

    private static Object[] resolveShaderKeys(String[] names) {
        Object[] temporary = new Object[names.length];
        int count = 0;
        for (String name : names) {
            Object key = resolveShaderKey(name);
            if (key != null) {
                temporary[count++] = key;
            }
        }
        Object[] resolved = new Object[count];
        System.arraycopy(temporary, 0, resolved, 0, count);
        return resolved;
    }

    private static Object resolveShaderKey(String name) {
        Object cached = shaderKeyCache.get(name);
        if (cached != null) {
            return cached;
        }
        try {
            @SuppressWarnings({"unchecked", "rawtypes"})
            Object value = Enum.valueOf((Class<Enum>) shaderKeyClass.asSubclass(Enum.class), name);
            shaderKeyCache.put(name, value);
            return value;
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private static synchronized void initialize() {
        if (initialized) {
            return;
        }
        initialized = true;
        if (!ModList.get().isLoaded("iris") && !ModList.get().isLoaded("oculus")) {
            return;
        }
        try {
            Class<?> irisClass = firstClass("net.irisshaders.iris.Iris", "net.coderbot.iris.Iris");
            getPipelineManager = irisClass.getMethod("getPipelineManager");
            Class<?> pipelineManagerClass = firstClass(
                    "net.irisshaders.iris.pipeline.PipelineManager",
                    "net.coderbot.iris.pipeline.PipelineManager");
            getPipelineNullable = pipelineManagerClass.getMethod("getPipelineNullable");
            shaderRenderingPipelineClass = firstClass(
                    "net.irisshaders.iris.pipeline.ShaderRenderingPipeline",
                    "net.irisshaders.iris.pipeline.programs.ShaderRenderingPipeline",
                    "net.coderbot.iris.pipeline.ShaderRenderingPipeline",
                    "net.coderbot.iris.pipeline.newshader.NewWorldRenderingPipeline");
            getShaderMap = shaderRenderingPipelineClass.getMethod("getShaderMap");
            Class<?> shaderMapClass = firstClass(
                    "net.irisshaders.iris.pipeline.programs.ShaderMap",
                    "net.coderbot.iris.pipeline.newshader.ShaderMap");
            shaderKeyClass = firstClass(
                    "net.irisshaders.iris.pipeline.programs.ShaderKey",
                    "net.coderbot.iris.pipeline.newshader.ShaderKey");
            shaderMapGetShader = shaderMapClass.getMethod("getShader", shaderKeyClass);
            bindCapturedRenderingState();
            reflectionAvailable = true;
            HbmNtm.LOGGER.info("HBM Iris/Oculus ExtendedShader access initialized (pipeline={}, blockEntityReset={}).",
                    shaderRenderingPipelineClass.getName(), setCurrentBlockEntityMethod != null);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            reflectionAvailable = false;
            HbmNtm.LOGGER.warn("HBM Iris/Oculus ExtendedShader access unavailable: {}", exception.toString());
        }
    }

    private static void bindCapturedRenderingState() {
        try {
            Class<?> capturedClass = firstClass(
                    "net.irisshaders.iris.uniforms.CapturedRenderingState",
                    "net.coderbot.iris.uniforms.CapturedRenderingState");
            capturedRenderingStateInstance = capturedClass.getField("INSTANCE").get(null);
            try {
                MethodHandles.Lookup lookup = MethodHandles.lookup();
                setCurrentEntityHandle = lookup.unreflect(capturedClass.getMethod("setCurrentEntity", int.class))
                        .asType(MethodType.methodType(void.class, Object.class, int.class));
                getCurrentEntityHandle = lookup.unreflect(capturedClass.getMethod("getCurrentRenderedEntity"))
                        .asType(MethodType.methodType(int.class, Object.class));
            } catch (ReflectiveOperationException | RuntimeException exception) {
                setCurrentEntityHandle = null;
                getCurrentEntityHandle = null;
                HbmNtm.LOGGER.debug("HBM Iris/Oculus missing entity ID guard unavailable: {}", exception.toString());
            }
            setCurrentBlockEntityMethod = capturedClass.getMethod("setCurrentBlockEntity", int.class);
            try {
                getCurrentBlockEntityMethod = capturedClass.getMethod("getCurrentRenderedBlockEntity");
            } catch (NoSuchMethodException ignored) {
                getCurrentBlockEntityMethod = null;
            }
            try {
                MethodHandles.Lookup lookup = MethodHandles.lookup();
                setCurrentBlockEntityMethod.setAccessible(true);
                setCurrentBlockEntityHandle = lookup.unreflect(setCurrentBlockEntityMethod)
                        .asType(MethodType.methodType(void.class, Object.class, int.class));
                if (getCurrentBlockEntityMethod != null) {
                    getCurrentBlockEntityMethod.setAccessible(true);
                    getCurrentBlockEntityHandle = lookup.unreflect(getCurrentBlockEntityMethod)
                            .asType(MethodType.methodType(int.class, Object.class));
                }
            } catch (IllegalAccessException | SecurityException exception) {
                setCurrentBlockEntityHandle = null;
                getCurrentBlockEntityHandle = null;
                HbmNtm.LOGGER.debug("HBM Iris/Oculus blockEntityId MethodHandle binding unavailable: {}",
                        exception.toString());
            }
        } catch (ReflectiveOperationException | RuntimeException exception) {
            capturedRenderingStateInstance = null;
            setCurrentBlockEntityMethod = null;
            getCurrentBlockEntityMethod = null;
            setCurrentBlockEntityHandle = null;
            getCurrentBlockEntityHandle = null;
            HbmNtm.LOGGER.debug("HBM Iris/Oculus CapturedRenderingState unavailable: {}", exception.toString());
        }
    }

    private static Class<?> firstClass(String... classNames) throws ClassNotFoundException {
        ClassNotFoundException last = null;
        for (String className : classNames) {
            try {
                return Class.forName(className);
            } catch (ClassNotFoundException exception) {
                last = exception;
            }
        }
        throw last == null ? new ClassNotFoundException() : last;
    }

    public record Snapshot(
            boolean initialized,
            boolean reflectionAvailable,
            boolean shaderKeyCandidatesBuilt,
            int mainShaderKeyCandidates,
            int shadowShaderKeyCandidates,
            boolean blockEntityIdResetAvailable,
            boolean blockEntityIdMethodHandlesAvailable,
            boolean mainShaderCached,
            boolean shadowShaderCached,
            long passId,
            long pipelineGeneration) {
    }
}
