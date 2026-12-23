package com.hbm.ntm.client.obj;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.client.plume.PlumeOcclusion;
import com.hbm.ntm.client.render.HbmInstancedGlCompat;
import com.hbm.ntm.client.render.HbmOptimizedRenderShaders;
import com.hbm.ntm.client.render.HbmGlVaoSafety;
import com.hbm.ntm.client.render.HbmMdiRenderDiag;
import com.hbm.ntm.client.render.HbmRenderFrameLight;
import com.hbm.ntm.client.render.LegacyModelViewRenderContext;
import com.hbm.ntm.client.render.LegacyFixedFunctionLighting;
import com.hbm.ntm.client.renderer.LegacyItemRenderContext;
import com.hbm.ntm.client.render.HbmRenderFrameFlags;
import com.hbm.ntm.client.render.HbmRenderBackendDiagnostics;
import com.hbm.ntm.client.render.culling.HbmRenderFrameCulling;
import com.hbm.ntm.client.render.shader.HbmIrisExtendedShaderAccess;
import com.hbm.ntm.client.render.shader.HbmIrisRenderBatch;
import com.hbm.ntm.client.render.shader.HbmShaderCompatibilityDetector;
import com.hbm.ntm.client.renderer.LegacyRenderLighting;
import com.hbm.ntm.config.HbmClientConfig;
import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL31;
import org.lwjgl.opengl.GL32;
import org.lwjgl.opengl.GL42;
import org.lwjgl.opengl.GL40;
import org.lwjgl.opengl.GL43;
import org.lwjgl.opengl.GL44;
import org.lwjgl.opengl.GLCapabilities;
import org.lwjgl.opengl.ARBDrawIndirect;
import org.lwjgl.opengl.ARBMultiDrawIndirect;
import org.lwjgl.opengl.ARBTimerQuery;
import org.lwjgl.system.MemoryUtil;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import it.unimi.dsi.fastutil.Hash;
import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenCustomHashMap;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Minimal modern carrier for the old HFRWavefrontObject group rendering path.
 */
public final class LegacyWavefrontModel {
    private static final Set<LegacyWavefrontModel> ALL_MODELS = Collections.newSetFromMap(new WeakHashMap<>());
    // Only the finite reload snapshot is retained. Late renderer/item instances reuse its immutable CPU geometry.
    private static volatile Map<ResourceLocation, PreparedModel> reloadModels = Map.of();
    private static final int SELECTION_CACHE_LIMIT = 256;
    private static final String NO_FALLBACK_DETAIL = "none";
    private static final int MAX_FALLBACK_DETAIL_LENGTH = 240;
    private static final Matrix4f IDENTITY_POSITION = new Matrix4f();
    private static final Matrix3f IDENTITY_NORMAL = new Matrix3f();
    private static final Vector4f PLUME_MASK_POSITION = new Vector4f();
    private static final CpuPreparedRenderBackend CPU_BACKEND = new CpuPreparedRenderBackend();
    private static final RenderBackend RENDER_BACKEND = new ExperimentalGpuPreparedRenderBackend(CPU_BACKEND);
    private static final CacheMetrics CACHE_METRICS = new CacheMetrics();
    private static final int TRANSIENT_QUAD_CACHE_LIMIT = 512;
    private static final Map<TexturedQuadKey, PreparedBatch> TRANSIENT_QUAD_CACHE =
            new LinkedHashMap<>(64, 0.75F, true);

    private final ResourceLocation modelLocation;
    private final ResourceLocation textureLocation;
    private final Map<String, List<Group>> groupsByName = new LinkedHashMap<>();
    private final List<Group> groupOrder = new ArrayList<>();
    private int diagnosticFaceCount;
    private int diagnosticFaceVertices;
    private final Map<SelectionCacheKey, SelectionCacheEntry> selectionCache = new LinkedHashMap<>();
    private final Map<ClippedBatchKey, PreparedBatch> clippedBatchCache = new LinkedHashMap<>(16, 0.75F, true);
    private int clippedCacheVertices;
    private final Map<Set<String>, AABB> selectedBoundsCache = new LinkedHashMap<>();
    private AABB allBounds;
    private final Set<String> missingPartWarnings = new LinkedHashSet<>();
    private volatile boolean smoothing = true;
    private boolean loaded;
    private boolean failed;
    private boolean mixedMode;
    private volatile boolean vboRequested;
    private LegacyWavefrontModel vboView;
    private int selectionGeneration;
    private PreparedBatch allPreparedBatch;

    public LegacyWavefrontModel(ResourceLocation modelLocation, ResourceLocation textureLocation) {
        this(modelLocation, textureLocation, false);
    }

    public LegacyWavefrontModel(ResourceLocation modelLocation, ResourceLocation textureLocation, boolean mixedMode) {
        this(modelLocation, textureLocation, mixedMode, true);
    }

    private LegacyWavefrontModel(ResourceLocation modelLocation, ResourceLocation textureLocation,
            boolean mixedMode, boolean managedReload) {
        this.modelLocation = modelLocation;
        this.textureLocation = textureLocation;
        this.mixedMode = mixedMode;
        if (managedReload) {
            synchronized (ALL_MODELS) {
                ALL_MODELS.add(this);
            }
        }
    }

    /** CPU-only format adapter: preserves indexed triangle positions, UVs and per-vertex normals. */
    static PreparedMesh prepareTriangleMesh(ResourceLocation source, String name, float[] positions,
            float[] normals, float[] uv, int[] indices, boolean flipV) {
        if (indices.length % 9 != 0) throw new IllegalArgumentException("Incomplete indexed triangle: " + name);
        List<Face> faces = new ArrayList<>(indices.length / 9);
        for (int start = 0; start < indices.length; start += 9) {
            List<Vector3f> vertices = new ArrayList<>(3);
            List<Vector3f> faceNormals = new ArrayList<>(3);
            List<UV> faceUvs = new ArrayList<>(3);
            for (int v = 0; v < 3; v++) {
                int p = indices[start + v * 3] * 3;
                int n = indices[start + v * 3 + 1] * 3;
                int t = indices[start + v * 3 + 2] * 2;
                vertices.add(new Vector3f(positions[p], positions[p + 1], positions[p + 2]));
                faceNormals.add(new Vector3f(normals[n], normals[n + 1], normals[n + 2]));
                faceUvs.add(new UV(uv[t], flipV ? 1.0F - uv[t + 1] : uv[t + 1]));
            }
            faces.add(new Face(vertices, faceUvs, faceNormals, calculateFaceNormal(vertices), averageUv(faceUvs)));
        }
        List<Group> groups = List.of(new Group(name, faces));
        PreparedBatch batch = PreparedBatch.from(groups, source + "|COLLADA|" + name);
        return new PreparedMesh(new PreparedModel(groups, batch, null));
    }

    /** Reload ownership belongs to the format adapter; submission uses the normal shared backend. */
    static LegacyWavefrontModel fromPreparedMesh(ResourceLocation source, ResourceLocation texture, PreparedMesh mesh) {
        LegacyWavefrontModel model = new LegacyWavefrontModel(source, texture, false, false);
        model.vboRequested = true;
        model.installPrepared(mesh.data);
        return model;
    }

    /** Animated evaluated geometry uses the existing transient backend; no persistent GPU handles are retained. */
    static void renderPreparedMeshTransient(PreparedMesh mesh, ResourceLocation texture, PoseStack pose,
            MultiBufferSource buffer, int light, int overlay, LegacyTexturedRenderMode mode) {
        PreparedBatch batch = mesh.data.batch();
        collectPlumeMask(batch, pose, buffer, mode, texture, null, UvTransform.DEFAULT, 255, false);
        RENDER_BACKEND.renderTexturedTransient(batch, texture, pose, buffer, light, overlay,
                255, 255, 255, 255, false, true, mode, UvTransform.DEFAULT,
                RenderBackendFallbackReason.TEXTURED_SOURCE_FRAME);
    }

    /** Immutable evaluated source frames use the same bounded GPU caches and compatibility gates as OBJ parts. */
    static void renderPreparedMeshCached(PreparedMesh mesh, ResourceLocation texture, PoseStack pose,
            MultiBufferSource buffer, int light, int overlay, LegacyTexturedRenderMode mode, UvTransform uv) {
        PreparedBatch batch = mesh.sourceFrameBatch();
        collectPlumeMask(batch, pose, buffer, mode, texture, null, uv, 255, true);
        if (RENDER_BACKEND instanceof ExperimentalGpuPreparedRenderBackend gpu)
            gpu.renderSourceFrameCached(batch, texture, pose, buffer, light, overlay, mode, uv);
        else RENDER_BACKEND.renderTextured(batch, texture, pose, buffer, light, overlay,
                    255, 255, 255, 255, false, true, mode, uv);
    }

    private static final List<OrderedAlphaData> PENDING_ORDERED_ALPHA = new ArrayList<>();
    private static final Map<PreparedBatch, List<OrderedTriangleGeometry>> ORDERED_TRIANGLE_CACHE =
            new java.util.IdentityHashMap<>();
    private static final ArrayDeque<PreparedBatch> ORDERED_TRIANGLE_CACHE_ORDER = new ArrayDeque<>();
    private static final int MAX_ORDERED_TRIANGLE_BATCHES = 256;
    private static final Map<OrderedRunKey, PreparedBatch> ORDERED_RUN_CACHE = new LinkedHashMap<>(256, .75F, true);
    private static final LegacyTexturedRenderMode[] ORDERED_OPAQUE_MODES = {
            LegacyTexturedRenderMode.CUTOUT_NO_CULL, LegacyTexturedRenderMode.TRANSLUCENT_NO_DEPTH_WRITE};
    private static final VertexFormat.Mode[] ORDERED_OPAQUE_PRIMITIVES = {
            VertexFormat.Mode.QUADS, VertexFormat.Mode.TRIANGLES};

    /** Library-owned alpha tail, independent of the ordinary batch/instance-origin sorting heuristic. */
    static final class OrderedAlphaData {
        private final List<OrderedTriangle> triangles = new ArrayList<>();
        private final List<OrderedOpaqueTarget> opaqueTargets = new ArrayList<>();
        private final Map<MultiBufferSource.BufferSource, Set<ResourceLocation>> opaqueTextures = new java.util.IdentityHashMap<>();
        private final long frame = HbmRenderFrameFlags.current().frameGeneration();
        private final boolean localPass = LegacyItemRenderContext.isActive() || LegacyModelViewRenderContext.isActive()
                || HbmShaderCompatibilityDetector.isRenderingShadowPass() || frame == 0;
        private boolean immediate = localPass;
        private boolean submitted;

        void addPart(LegacyWavefrontModel model, String name, PoseStack pose, MultiBufferSource buffer,
                int light, int overlay, ResourceLocation texture) {
            PreparedBatch batch = model.selectedPartBatch(name);
            if (batch != null) add(batch, pose, buffer, light, overlay, texture, model.smoothing);
        }

        void addMesh(PreparedMesh mesh, PoseStack pose, MultiBufferSource buffer,
                int light, int overlay, ResourceLocation texture) {
            add(mesh.sourceFrameBatch(), pose, buffer, light, overlay, texture, true);
        }

        private void add(PreparedBatch batch, PoseStack pose, MultiBufferSource buffer,
                int light, int overlay, ResourceLocation texture, boolean smoothing) {
            if (submitted) throw new IllegalStateException("Ordered alpha collector already submitted");
            // The sorted runs below may split a single source surface across many GPU draws.
            collectPlumeMask(batch, pose, buffer, LegacyTexturedRenderMode.TRANSLUCENT_NO_DEPTH_WRITE,
                    texture, null, UvTransform.DEFAULT, 255, true);
            boolean borrowed = !localPass && !HbmRenderFrameFlags.canDefer(buffer);
            if (borrowed) immediate = true;
            var source = new OrderedAlphaSource(batch, pose, buffer, light, overlay, texture, smoothing, borrowed);
            // BER poses already contain the camera view transform (drawMesh passes this exact pose to the shader).
            // Particle/orthographic callers explicitly own an additional RenderSystem model-view matrix.
            Matrix4f view = source.callerOwned
                    ? new Matrix4f(RenderSystem.getModelViewMatrix()).mul(source.position) : source.position;
            for (OrderedTriangleGeometry geometry : orderedTriangles(batch)) {
                double z = view.m02() * geometry.centerX + view.m12() * geometry.centerY
                        + view.m22() * geometry.centerZ + view.m32();
                triangles.add(new OrderedTriangle(source, geometry, -z));
            }
        }

        void recordOpaque(PoseStack pose, MultiBufferSource buffer, ResourceLocation texture) {
            if (submitted) throw new IllegalStateException("Ordered alpha collector already submitted");
            if (!localPass && !HbmRenderFrameFlags.canDefer(buffer)) {
                // A private world source may itself be a BufferSource. Its owner controls flush order.
                immediate = true;
                return;
            }
            if (!(buffer instanceof MultiBufferSource.BufferSource caller)) return;
            Set<ResourceLocation> textures = opaqueTextures.get(caller);
            if (textures == null) {
                textures = Collections.newSetFromMap(new java.util.IdentityHashMap<>());
                opaqueTextures.put(caller, textures);
            }
            if (!textures.add(texture)) return;
            var scope = HbmRenderFrameCulling.currentMachineRendererSubmissionScope();
            for (LegacyTexturedRenderMode mode : ORDERED_OPAQUE_MODES) {
                for (VertexFormat.Mode primitive : ORDERED_OPAQUE_PRIMITIVES) {
                    RenderType type = mode.renderType(texture, primitive);
                    if (LegacyItemRenderContext.isGui() && !mode.translucent())
                        type = bufferedTexturedRenderType(mode, texture, primitive, buffer);
                    boolean found = false;
                    for (var target : opaqueTargets) if (target.buffer == caller && target.type == type) { found = true; break; }
                    if (!found) opaqueTargets.add(new OrderedOpaqueTarget(caller, type, scope));
                }
            }
        }

        void submit() {
            if (submitted) throw new IllegalStateException("Ordered alpha collector already submitted");
            submitted = true;
            if (triangles.isEmpty()) return;
            if (immediate) drawOrderedAlpha(List.of(this));
            else PENDING_ORDERED_ALPHA.add(this);
        }
    }

    private static List<OrderedTriangleGeometry> orderedTriangles(PreparedBatch batch) {
        List<OrderedTriangleGeometry> cached = ORDERED_TRIANGLE_CACHE.get(batch);
        if (cached != null) return cached;
        List<OrderedTriangleGeometry> triangles = new ArrayList<>();
        List<PreparedVertex> quads = batch.quadVertices();
        for (int i = 0; i + 3 < quads.size(); i += 4) {
            triangles.add(new OrderedTriangleGeometry(quads.get(i), quads.get(i + 1), quads.get(i + 2), VertexFormat.Mode.QUADS));
            triangles.add(new OrderedTriangleGeometry(quads.get(i + 2), quads.get(i + 3), quads.get(i), VertexFormat.Mode.QUADS));
        }
        List<PreparedVertex> vertices = batch.triangleVertices();
        for (int i = 0; i + 2 < vertices.size(); i += 3)
            triangles.add(new OrderedTriangleGeometry(vertices.get(i), vertices.get(i + 1), vertices.get(i + 2)));
        cached = List.copyOf(triangles);
        ORDERED_TRIANGLE_CACHE.put(batch, cached);
        ORDERED_TRIANGLE_CACHE_ORDER.addLast(batch);
        if (ORDERED_TRIANGLE_CACHE_ORDER.size() > MAX_ORDERED_TRIANGLE_BATCHES)
            ORDERED_TRIANGLE_CACHE.remove(ORDERED_TRIANGLE_CACHE_ORDER.removeFirst());
        return cached;
    }

    private static void flushOrderedAlphaTail() {
        if (PENDING_ORDERED_ALPHA.isEmpty() || HbmShaderCompatibilityDetector.isRenderingShadowPass()) return;
        List<OrderedAlphaData> data = new ArrayList<>(PENDING_ORDERED_ALPHA);
        PENDING_ORDERED_ALPHA.clear();
        long frame = HbmRenderFrameFlags.current().frameGeneration();
        data.removeIf(submission -> submission.frame != frame);
        drawOrderedAlpha(data);
    }

    private static void drawOrderedAlpha(List<OrderedAlphaData> data) {
        if (data.isEmpty()) return;
        HbmIrisRenderBatch.closePersistentIfActive();
        List<OrderedTriangle> sorted = new ArrayList<>();
        for (OrderedAlphaData submission : data) {
            // GPU opaque queues are finished by the normal backend flush. Finish only these exact CPU types too.
            for (OrderedOpaqueTarget target : submission.opaqueTargets)
                HbmRenderFrameCulling.runWithMachineRendererSubmissionScope(target.scope,
                        () -> target.buffer.endBatch(target.type));
            sorted.addAll(submission.triangles);
        }
        // List.sort is stable: equal-depth geometry retains authored part/triangle/submission order.
        sorted.sort((left, right) -> Double.compare(right.depth, left.depth));
        for (int first = 0; first < sorted.size();) {
            OrderedAlphaSource source = sorted.get(first).source;
            List<OrderedTriangleGeometry> geometryRun = new ArrayList<>();
            int next = first;
            VertexFormat.Mode sourceMode = sorted.get(first).geometry.mode;
            while (next < sorted.size() && sorted.get(next).source == source
                    && sorted.get(next).geometry.mode == sourceMode) {
                OrderedTriangleGeometry geometry = sorted.get(next++).geometry;
                geometryRun.add(geometry);
            }
            PreparedBatch run = orderedRun(source.original, geometryRun);
            HbmRenderFrameCulling.runWithMachineRendererSubmissionScope(source.scope, () -> {
                PoseStack pose = new PoseStack();
                pose.last().pose().set(source.position);
                pose.last().normal().set(source.normal);
                try {
                    if (RENDER_BACKEND instanceof ExperimentalGpuPreparedRenderBackend gpu) {
                        gpu.renderOrderedAlphaTransient(run, source, pose);
                    } else {
                        RENDER_BACKEND.renderTexturedTransient(run, source.texture, pose, source.buffer,
                                source.light, source.overlay, 255, 255, 255, 255, false, source.smoothing,
                                LegacyTexturedRenderMode.TRANSLUCENT_NO_DEPTH_WRITE, UvTransform.DEFAULT,
                                RenderBackendFallbackReason.TEXTURED_SOURCE_FRAME);
                    }
                    // In the CPU compatibility path, a later material must not be drawn before this run.
                    // No global endBatch(): only the caller's exact normal-alpha TRIANGLES target is finished.
                    if (!source.borrowed && source.buffer instanceof MultiBufferSource.BufferSource caller)
                        caller.endBatch(LegacyTexturedRenderMode.TRANSLUCENT_NO_DEPTH_WRITE.renderType(
                                source.texture, VertexFormat.Mode.TRIANGLES));
                } finally { HbmIrisRenderBatch.closePersistentIfActive(); }
            });
            first = next;
        }
    }

    private static void clearOrderedAlpha() {
        PENDING_ORDERED_ALPHA.clear();
        ORDERED_TRIANGLE_CACHE.clear();
        ORDERED_TRIANGLE_CACHE_ORDER.clear();
        ORDERED_RUN_CACHE.clear();
    }

    private static PreparedBatch orderedRun(PreparedBatch original, List<OrderedTriangleGeometry> triangles) {
        var key = new OrderedRunKey(original, List.copyOf(triangles));
        PreparedBatch existing = ORDERED_RUN_CACHE.get(key);
        if (existing != null) return existing;
        List<PreparedVertex> vertices = new ArrayList<>(triangles.size() * 3);
        for (var triangle : triangles) { vertices.add(triangle.v0); vertices.add(triangle.v1); vertices.add(triangle.v2); }
        List<PreparedVertex> copied = List.copyOf(vertices);
        var domain = new OrderedLightDomain(original.lightDomain == null ? original : original.lightDomain.original,
                original.lightDomain != null && original.lightDomain.uniform, triangles.get(0).mode);
        PreparedBatch batch = new PreparedBatch(original.stableKey + "|ordered-alpha",
                new PreparedGeometryKey(List.of(), copied, domain), List.of(), copied, domain);
        ORDERED_RUN_CACHE.put(key, batch);
        if (ORDERED_RUN_CACHE.size() > 256) ORDERED_RUN_CACHE.remove(ORDERED_RUN_CACHE.keySet().iterator().next());
        return batch;
    }

    private record OrderedRunKey(PreparedBatch original, List<OrderedTriangleGeometry> triangles) {
        @Override public boolean equals(Object object) {
            return object instanceof OrderedRunKey other && original == other.original && triangles.equals(other.triangles);
        }
        @Override public int hashCode() { return 31 * System.identityHashCode(original) + triangles.hashCode(); }
    }

    private record OrderedLightDomain(PreparedBatch original, boolean uniform, VertexFormat.Mode mode) {
        private List<PreparedVertex> vertices() {
            return mode == VertexFormat.Mode.TRIANGLES ? original.triangleVertices : original.quadVertices;
        }
    }

    private static final class OrderedAlphaSource {
        private final PreparedBatch original;
        private final Matrix4f position;
        private final Matrix3f normal;
        private final MultiBufferSource buffer;
        private final int light, overlay;
        private final ResourceLocation texture;
        private final boolean smoothing;
        private final boolean callerOwned;
        private final boolean borrowed;
        private final HbmRenderFrameCulling.MachineRendererSubmissionScope scope;
        private OrderedAlphaSource(PreparedBatch original, PoseStack pose, MultiBufferSource buffer,
                int light, int overlay, ResourceLocation texture, boolean smoothing, boolean borrowed) {
            this.original = original;
            this.position = new Matrix4f(pose.last().pose());
            this.normal = new Matrix3f(pose.last().normal());
            this.buffer = buffer; this.light = light; this.overlay = overlay;
            this.texture = texture; this.smoothing = smoothing;
            this.callerOwned = LegacyItemRenderContext.isActive() || LegacyModelViewRenderContext.isActive();
            this.borrowed = borrowed;
            this.scope = HbmRenderFrameCulling.currentMachineRendererSubmissionScope();
        }
    }

    private static final class OrderedTriangleGeometry {
        private final PreparedVertex v0, v1, v2;
        private final VertexFormat.Mode mode;
        private final double centerX, centerY, centerZ;
        private OrderedTriangleGeometry(PreparedVertex v0, PreparedVertex v1, PreparedVertex v2) {
            this(v0, v1, v2, VertexFormat.Mode.TRIANGLES);
        }
        private OrderedTriangleGeometry(PreparedVertex v0, PreparedVertex v1, PreparedVertex v2, VertexFormat.Mode mode) {
            this.v0 = v0; this.v1 = v1; this.v2 = v2;
            this.mode = mode;
            this.centerX = ((double) v0.position.x + v1.position.x + v2.position.x) / 3;
            this.centerY = ((double) v0.position.y + v1.position.y + v2.position.y) / 3;
            this.centerZ = ((double) v0.position.z + v1.position.z + v2.position.z) / 3;
        }
    }

    private record OrderedTriangle(OrderedAlphaSource source, OrderedTriangleGeometry geometry, double depth) { }
    private record OrderedOpaqueTarget(MultiBufferSource.BufferSource buffer, RenderType type,
            HbmRenderFrameCulling.MachineRendererSubmissionScope scope) { }

    static final class PreparedMesh {
        private final PreparedModel data;
        private PreparedBatch sourceFrameBatch;
        private PreparedMesh(PreparedModel data) { this.data = data; }
        private PreparedBatch sourceFrameBatch() {
            if (sourceFrameBatch == null) {
                PreparedBatch source = data.batch();
                var domain = new OrderedLightDomain(source, true, VertexFormat.Mode.TRIANGLES);
                sourceFrameBatch = new PreparedBatch(source.stableKey + "|source-frame-uniform",
                        new PreparedGeometryKey(source.quadVertices, source.triangleVertices, domain),
                        source.quadVertices, source.triangleVertices, domain);
            }
            return sourceFrameBatch;
        }
    }

    public LegacyWavefrontModel(ResourceLocation modelLocation) {
        this(modelLocation, InventoryMenu.BLOCK_ATLAS);
    }

    public LegacyWavefrontModel(ResourceLocation modelLocation, boolean mixedMode) {
        this(modelLocation, InventoryMenu.BLOCK_ATLAS, mixedMode);
    }

    public ResourceLocation modelLocation() {
        return modelLocation;
    }

    public ResourceLocation textureLocation() {
        return textureLocation;
    }

    /** Invalidates derived geometry bounds alongside prepared selection handles on reload. */
    public synchronized int geometryGeneration() {
        ensureLoaded();
        return selectionGeneration;
    }

    public LegacyWavefrontModel noSmooth() {
        this.smoothing = false;
        return this;
    }

    public synchronized LegacyWavefrontModel mixedMode() {
        this.mixedMode = true;
        return this;
    }

    public synchronized LegacyWavefrontModel asVBO() {
        this.vboRequested = true;
        if (loaded && !failed && allPreparedBatch == null) {
            prepareStaticGeometry();
        }
        if (vboView == null) {
            vboView = this;
        }
        return vboView;
    }

    public void renderPart(String partName, PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay) {
        renderPart(partName, textureLocation, poseStack, buffer, packedLight, packedOverlay);
    }

    public void renderPart(String partName, ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay) {
        renderPart(partName, textureLocation, poseStack, buffer, packedLight, packedOverlay, 255, 255, 255, 255);
    }

    public void renderPart(String partName, ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, int red, int green, int blue, int alpha) {
        renderPart(partName, textureLocation, poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha, false);
    }

    public void renderPartTranslucent(String partName, ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, int red, int green, int blue, int alpha) {
        renderPart(partName, textureLocation, poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha, false,
                LegacyTexturedRenderMode.TRANSLUCENT_NO_DEPTH_WRITE, UvTransform.DEFAULT);
    }

    public void renderPartAdditive(String partName, ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, int red, int green, int blue, int alpha) {
        renderPart(partName, textureLocation, poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha, false,
                LegacyTexturedRenderMode.ADDITIVE_NO_DEPTH_WRITE, UvTransform.DEFAULT);
    }

    public void renderPartWithUvScroll(String partName, ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, float uOffset, float vOffset) {
        renderPartWithUvScroll(partName, textureLocation, poseStack, buffer, packedLight, packedOverlay, 255, 255, 255, 255, uOffset, vOffset);
    }

    public void renderPartWithUvScroll(String partName, ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, int red, int green, int blue, int alpha, float uOffset, float vOffset) {
        renderPartWithUvTransform(partName, textureLocation, poseStack, buffer, packedLight, packedOverlay,
                red, green, blue, alpha, 1.0F, 1.0F, uOffset, vOffset);
    }

    public void renderPartWithUvTransform(String partName, ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, int red, int green, int blue, int alpha,
            float uScale, float vScale, float uOffset, float vOffset) {
        renderPart(partName, textureLocation, poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha, false,
                LegacyTexturedRenderMode.CUTOUT_NO_CULL, new UvTransform(uScale, 0.0F, 0.0F, vScale, uOffset, vOffset, 0.0F));
    }

    public void renderPartWithLegacyTextureMatrix(String partName, ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, int red, int green, int blue, int alpha,
            float uScale, float vScale, float uTranslate, float vTranslate) {
        renderPartWithUvTransform(partName, textureLocation, poseStack, buffer, packedLight, packedOverlay,
                red, green, blue, alpha, uScale, vScale, uTranslate * uScale, vTranslate * vScale);
    }

    public void renderPartWithLegacyTextureMatrix(String partName, ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, int red, int green, int blue, int alpha,
            float uScale, float vScale, float rotationDegrees, float uTranslate, float vTranslate) {
        renderPart(partName, textureLocation, poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha, false,
                LegacyTexturedRenderMode.CUTOUT_NO_CULL, legacyTextureMatrix(uScale, vScale, rotationDegrees, uTranslate, vTranslate));
    }

    public void renderPartWithLegacyTextureMatrixCull(String partName, ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, int red, int green, int blue, int alpha,
            float uScale, float vScale, float uTranslate, float vTranslate) {
        renderPart(partName, textureLocation, poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha, false,
                LegacyTexturedRenderMode.CUTOUT_CULL, legacyTextureMatrix(uScale, vScale, 0.0F, uTranslate, vTranslate));
    }

    public void renderPartGlintWithLegacyTextureMatrix(String partName, ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, int red, int green, int blue, int alpha,
            float uScale, float vScale, float rotationDegrees, float uTranslate, float vTranslate) {
        renderPart(partName, textureLocation, poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha, false,
                LegacyTexturedRenderMode.GLINT_EQUAL_DEPTH, legacyTextureMatrix(uScale, vScale, rotationDegrees, uTranslate, vTranslate));
    }

    public void renderPart(String partName, ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, int red, int green, int blue, int alpha, boolean legacyShadow,
            LegacyTexturedRenderMode renderMode, UvTransform uvTransform) {
        PreparedBatch batch = selectedPartBatch(partName);
        if (batch == null) {
            return;
        }
        renderPreparedBatch(batch, textureLocation, poseStack, buffer, packedLight, packedOverlay, red, green, blue,
                alpha, legacyShadow, smoothing, renderMode, uvTransform);
    }

    /** Borrowed only until the owning ParticleRenderType ends its current opaque run. */
    public interface ParticleInstance {
        PoseStack.Pose particlePose();
        int particleLight();
        int particleTint();
    }

    /**
     * Draw a run from a particle type's private buffer, never from the queued world batch.
     * False means no instance was submitted and the caller should use its ordinary buffer.
     */
    public boolean drawParticleInstances(SelectionHandle part, ResourceLocation texture,
            MultiBufferSource.BufferSource buffer, List<? extends ParticleInstance> instances) {
        if (instances.isEmpty()) return true;
        if (!vboRequested || !HbmRenderFrameFlags.current().instancingEnabled()
                || !guiBufferedMeshesAllowed() || HbmRenderFrameFlags.isEntityModelScope()
                || !(RENDER_BACKEND instanceof ExperimentalGpuPreparedRenderBackend gpu)) return false;
        ensureLoaded();
        if (failed) return false;
        PreparedBatch batch = part.particleTriangles(this);
        return !batch.empty() && gpu.drawParticleInstances(batch, smoothing, texture, buffer, instances);
    }

    /** One opaque, single-material run of rigid OBJ groups in the shared mesh cache. */
    static final class RigidBatch extends RenderType {
        static final int MAX_PARTS = 32;
        final float[] palette = new float[16 * MAX_PARTS];
        private final ResourceLocation texture;
        private final List<Group> groups;
        private final PreparedBatch batch;
        private PoseStack pose;
        private int light, overlay;
        private boolean drawn;

        RigidBatch(PreparedReload reload, ResourceLocation model, ResourceLocation texture, List<String> names) {
            super("hbm_rigid_" + model, DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.TRIANGLES,
                    256, false, false, () -> {}, () -> {});
            this.texture = texture;
            PreparedModel data = reload.models.get(model);
            if (data == null || data.failure != null || names.isEmpty() || names.size() > MAX_PARTS)
                throw new IllegalArgumentException("Invalid rigid model " + model);
            List<Group> selected = new ArrayList<>();
            for (String name : names) {
                Group group = data.groups.stream().filter(g -> g.name().equals(name)).findFirst().orElseThrow();
                if (!group.quadVertices().isEmpty() || group.triangleVertices().isEmpty())
                    throw new IllegalArgumentException("Expected triangulated group " + name);
                selected.add(group);
            }
            groups = List.copyOf(selected);
            List<String> layout = groups.stream().map(g -> Integer.toString(g.triangleVertices().size())).toList();
            batch = PreparedBatch.from(groups, stableBatchKey(model, "RIGID", layout, groups));
        }

        static boolean supported(MultiBufferSource buffer) {
            return LegacyItemRenderContext.isActive() && buffer instanceof MultiBufferSource.BufferSource
                    && (buffer.getClass() == MultiBufferSource.BufferSource.class || HbmRenderFrameFlags.canDefer(buffer))
                    && !LegacyFixedFunctionLighting.isActive() && !HbmRenderFrameFlags.usesEntityBuffer()
                    && guiBufferedMeshesAllowed() && HbmClientConfig.experimentalGpuBackend()
                    && HbmInstancedGlCompat.currentCapabilities() != null
                    && HbmOptimizedRenderShaders.rigidItemShader() != null;
        }

        boolean draw(MultiBufferSource.BufferSource caller, PoseStack pose, int light, int overlay) {
            // Oculus replaces the world source and ignores endBatch(type). These
            // opaque runs write depth, so submit directly within the world pass.
            // Never flush that source or bypass an outline, preview or shader buffer.
            if (caller.getClass() != MultiBufferSource.BufferSource.class) {
                return HbmRenderFrameFlags.canDefer(caller)
                        && RENDER_BACKEND instanceof ExperimentalGpuPreparedRenderBackend gpu
                        && gpu.drawRigidItem(this, pose, light, overlay);
            }
            // Reserve our own point in the caller's order. End only this RenderType, never
            // the entire source or the BER queue. No borrowed pose survives the call.
            caller.getBuffer(this);
            this.pose = pose;
            this.light = light;
            this.overlay = overlay;
            drawn = false;
            try {
                caller.endBatch(this);
                return drawn;
            } finally {
                this.pose = null;
            }
        }

        @Override
        public void end(BufferBuilder builder, VertexSorting sorting) {
            if (!builder.building()) return;
            var unexpected = builder.endOrDiscardIfEmpty();
            if (unexpected != null) unexpected.release();
            if (pose != null && RENDER_BACKEND instanceof ExperimentalGpuPreparedRenderBackend gpu) {
                drawn = gpu.drawRigidItem(this, pose, light, overlay);
            }
        }
    }

    /** A retessellated textured part keeps the original OBJ light sampling domain. */
    static final class PreparedUvFrames {
        private final PreparedBatch[] frames;
        private final OrderedLightDomain light;

        PreparedUvFrames(ResourceLocation model, String part, PreparedReload reload, int count) {
            PreparedModel prepared = reload == null ? null : reload.models.get(model);
            if (prepared == null || prepared.failure != null)
                throw new IllegalArgumentException("Missing prepared model " + model);
            String name = normalize(part);
            List<Group> groups = prepared.groups.stream().filter(g -> normalize(g.name()).equals(name)).toList();
            PreparedBatch original = PreparedBatch.from(groups, stableBatchKey(model, "ONLY", List.of(name), groups));
            if (original.triangleVertices.isEmpty() || !original.quadVertices.isEmpty())
                throw new IllegalArgumentException("Expected a triangulated OBJ part " + part);
            frames = new PreparedBatch[count];
            light = new OrderedLightDomain(original, false, VertexFormat.Mode.TRIANGLES);
        }

        void setFrame(int frame, List<UvTile.Placement> tiles) {
            List<PreparedVertex> triangles = tiles.stream().flatMap(tile -> tile.vertices.stream()).toList();
            String key = light.original.stableKey + "|uv-frame:" + frame;
            frames[frame] = new PreparedBatch(key, new PreparedGeometryKey(List.of(), triangles, light),
                    List.of(), triangles, light);
        }

        void render(int frame, ResourceLocation texture, PoseStack pose, MultiBufferSource buffer, int packedLight,
                int overlay) {
            renderPreparedBatch(frames[frame], texture, pose, buffer, packedLight, overlay, 255, 255, 255, 255,
                    false, true, LegacyTexturedRenderMode.CUTOUT_NO_CULL, UvTransform.DEFAULT);
        }
    }

    /** Reuse positions, normals and unchanged per-tile UV vertices across every prepared frame. */
    static final class UvTile {
        record Placement(List<PreparedVertex> vertices) { }

        private final Vector3f[] positions;
        private final Vector3f[] normals;
        private final float[] uv;

        UvTile(float[] attributes) {
            int count = attributes.length / 8;
            positions = new Vector3f[count];
            normals = new Vector3f[count];
            uv = new float[count * 2];
            for (int i = 0, base = 0; i < count; i++, base += 8) {
                positions[i] = new Vector3f(attributes[base], attributes[base + 1], attributes[base + 2]);
                normals[i] = i % 3 == 0
                        ? new Vector3f(attributes[base + 3], attributes[base + 4], attributes[base + 5])
                        : normals[i - i % 3];
                uv[i * 2] = attributes[base + 6];
                uv[i * 2 + 1] = attributes[base + 7];
            }
        }

        Placement place(int x, int y, int width, int height, boolean solid) {
            List<PreparedVertex> result = new ArrayList<>(positions.length);
            for (int i = 0; i < positions.length; i += 3) {
                UV first = atlasUv(i, x, y, width, height, solid);
                UV second = atlasUv(i + 1, x, y, width, height, solid);
                UV third = atlasUv(i + 2, x, y, width, height, solid);
                UV average = new UV((first.u + second.u + third.u) / 3, (first.v + second.v + third.v) / 3);
                Vector3f normal = normals[i];
                result.add(new PreparedVertex(positions[i], first, normal, normal, average));
                result.add(new PreparedVertex(positions[i + 1], second, normal, normal, average));
                result.add(new PreparedVertex(positions[i + 2], third, normal, normal, average));
            }
            return new Placement(List.copyOf(result));
        }

        private UV atlasUv(int i, int x, int y, int width, int height, boolean solid) {
            float u = solid ? 0.5F : uv[i * 2] + 1;
            float v = solid ? 0.5F : uv[i * 2 + 1] + 1;
            return new UV((x + u) / width, (y + v) / height);
        }
    }

    public void renderPart(String partName, ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, int red, int green, int blue, int alpha, boolean legacyShadow) {
        PreparedBatch batch = selectedPartBatch(partName);
        if (batch == null) {
            return;
        }
        renderPreparedBatch(batch, textureLocation, poseStack, buffer, packedLight, packedOverlay, red, green, blue,
                alpha, legacyShadow, smoothing, LegacyTexturedRenderMode.CUTOUT_NO_CULL, UvTransform.DEFAULT);
    }

    public void renderWithSprite(TextureAtlasSprite sprite, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, float yawRadians, float pitchRadians, float rollRadians, boolean legacyShadow) {
        renderWithSprite(sprite, poseStack, buffer, packedLight, packedOverlay, yawRadians, pitchRadians, rollRadians,
                255, 255, 255, 255, legacyShadow);
    }

    public void renderWithSprite(TextureAtlasSprite sprite, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, float yawRadians, float pitchRadians, float rollRadians,
            int red, int green, int blue, int alpha, boolean legacyShadow) {
        renderWithSprite(sprite, poseStack, buffer, packedLight, packedOverlay, yawRadians, pitchRadians, rollRadians,
                red, green, blue, alpha, legacyShadow, LegacyTexturedRenderMode.CUTOUT_NO_CULL, UvTransform.DEFAULT);
    }

    public void renderWithSprite(TextureAtlasSprite sprite, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, float yawRadians, float pitchRadians, float rollRadians,
            int red, int green, int blue, int alpha, boolean legacyShadow,
            LegacyTexturedRenderMode renderMode, UvTransform uvTransform) {
        PreparedBatch batch = allPreparedBatchForRender(false);
        if (batch == null) {
            return;
        }
        poseStack.pushPose();
        LegacyObjTransforms.applyObjUtilRotation(poseStack, yawRadians, pitchRadians, rollRadians);
        renderPreparedBatchWithSprite(batch, sprite, poseStack, buffer, packedLight, packedOverlay,
                red, green, blue, alpha, legacyShadow, false, renderMode, uvTransform);
        poseStack.popPose();
    }

    public void renderPartWithSprite(String partName, TextureAtlasSprite sprite, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, float yawRadians, float pitchRadians, float rollRadians, boolean legacyShadow) {
        renderPartWithSprite(partName, sprite, poseStack, buffer, packedLight, packedOverlay, yawRadians, pitchRadians, rollRadians,
                255, 255, 255, 255, legacyShadow);
    }

    public void renderPartWithSprite(String partName, TextureAtlasSprite sprite, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, float yawRadians, float pitchRadians, float rollRadians,
            int red, int green, int blue, int alpha, boolean legacyShadow) {
        renderPartWithSprite(partName, sprite, poseStack, buffer, packedLight, packedOverlay, yawRadians, pitchRadians, rollRadians,
                red, green, blue, alpha, legacyShadow, LegacyTexturedRenderMode.CUTOUT_NO_CULL, UvTransform.DEFAULT);
    }

    public void renderPartWithSprite(String partName, TextureAtlasSprite sprite, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, float yawRadians, float pitchRadians, float rollRadians,
            int red, int green, int blue, int alpha, boolean legacyShadow,
            LegacyTexturedRenderMode renderMode, UvTransform uvTransform) {
        PreparedBatch batch = selectedLastGroupBatch(partName);
        if (batch == null) {
            return;
        }
        poseStack.pushPose();
        LegacyObjTransforms.applyObjUtilRotation(poseStack, yawRadians, pitchRadians, rollRadians);
        renderPreparedBatchWithSprite(batch, sprite, poseStack, buffer,
                packedLight, packedOverlay, red, green, blue, alpha, legacyShadow, true, renderMode, uvTransform);
        poseStack.popPose();
    }

    public void renderPartClipped(String name, ResourceLocation textureLocation, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay, int red, int green, int blue, int alpha,
            boolean legacyShadow, LegacyTexturedRenderMode renderMode, UvTransform uvTransform,
            double clipX, double clipY, double clipZ, double clipD) {
        PreparedBatch batch = clippedPartBatch(name, clipX, clipY, clipZ, clipD);
        if (batch == null) {
            return;
        }
        collectPlumeMask(batch, poseStack, buffer, renderMode, textureLocation, null, uvTransform, alpha, false);
        RENDER_BACKEND.renderTexturedTransient(batch, textureLocation, poseStack, buffer, packedLight,
                packedOverlay, red, green, blue, alpha, legacyShadow, smoothing, renderMode, uvTransform,
                RenderBackendFallbackReason.TEXTURED_CLIPPED);
    }

    /** Intersection of source clip planes, expressed in object coordinates. */
    public void renderPartClipped(String name, ResourceLocation textureLocation, PoseStack poseStack,
            MultiBufferSource buffer, int light, int overlay, LegacyTexturedRenderMode mode, ClipPlane... planes) {
        PreparedBatch batch;
        synchronized (this) {
            rejectMixedModeDirectRender();
            ensureLoaded();
            if (failed) return;
            List<Group> groups = groupsByName.get(normalize(name));
            if (groups == null || groups.isEmpty()) {
                warnMissingPart(name);
                return;
            }
            ClippedBatchKey key = new ClippedBatchKey(normalize(name), List.copyOf(Arrays.asList(planes)));
            batch = clippedBatchCache.get(key);
            if (batch == null) {
                List<PreparedVertex> quads = new ArrayList<>();
                List<PreparedVertex> triangles = new ArrayList<>();
                for (Group group : groups) {
                    for (Face face : group.faces()) {
                        Face clipped = face;
                        for (ClipPlane plane : planes) {
                            clipped = clipFace(clipped, plane.x(), plane.y(), plane.z(), plane.d());
                            if (clipped == null) break;
                        }
                        if (clipped != null) Group.prepareFace(clipped, quads, triangles);
                    }
                }
                batch = PreparedBatch.of(modelLocation + "|clipped-planes|" + normalize(name), quads, triangles);
                cacheClippedBatch(key, batch);
            }
        }
        collectPlumeMask(batch, poseStack, buffer, mode, textureLocation, null, UvTransform.DEFAULT, 255, false);
        RENDER_BACKEND.renderTexturedTransient(batch, textureLocation, poseStack, buffer, light, overlay,
                255, 255, 255, 255, false, smoothing, mode, UvTransform.DEFAULT,
                RenderBackendFallbackReason.TEXTURED_CLIPPED);
    }

    public record ClipPlane(double x, double y, double z, double d) {
        /** Substitute modelToFrame * localVertex into the frame-space plane equation. */
        public ClipPlane toLocal(org.joml.Matrix4fc modelToFrame) {
            return new ClipPlane(
                    x * modelToFrame.m00() + y * modelToFrame.m01() + z * modelToFrame.m02() + d * modelToFrame.m03(),
                    x * modelToFrame.m10() + y * modelToFrame.m11() + z * modelToFrame.m12() + d * modelToFrame.m13(),
                    x * modelToFrame.m20() + y * modelToFrame.m21() + z * modelToFrame.m22() + d * modelToFrame.m23(),
                    x * modelToFrame.m30() + y * modelToFrame.m31() + z * modelToFrame.m32() + d * modelToFrame.m33());
        }
    }

    public void renderPartUntextured(String partName, PoseStack poseStack, MultiBufferSource buffer,
            int red, int green, int blue, int alpha) {
        renderPartUntextured(partName, poseStack, buffer, red, green, blue, alpha, false);
    }

    public void renderPartUntextured(String partName, PoseStack poseStack, MultiBufferSource buffer,
            int red, int green, int blue, int alpha, boolean additive) {
        renderPartUntextured(partName, poseStack, buffer, red, green, blue, alpha,
                additive ? LegacyTexturedRenderMode.ADDITIVE_NO_DEPTH_WRITE : LegacyTexturedRenderMode.CUTOUT_NO_CULL);
    }

    public void renderPartUntextured(String partName, PoseStack poseStack, MultiBufferSource buffer,
            int red, int green, int blue, int alpha, LegacyTexturedRenderMode renderMode) {
        PreparedBatch batch = selectedPartBatch(partName);
        if (batch == null) {
            return;
        }
        renderPreparedBatchUntextured(batch, poseStack, buffer, red, green, blue, alpha, renderMode);
    }

    public void renderAll(PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay) {
        renderAll(textureLocation, poseStack, buffer, packedLight, packedOverlay);
    }

    public void renderAll(ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay) {
        renderAll(textureLocation, poseStack, buffer, packedLight, packedOverlay, 255, 255, 255, 255);
    }

    public void renderAll(ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, int red, int green, int blue, int alpha) {
        renderAll(textureLocation, poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha, false);
    }

    public void renderAll(ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, int red, int green, int blue, int alpha, boolean legacyShadow) {
        renderAll(textureLocation, poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha, legacyShadow,
                LegacyTexturedRenderMode.CUTOUT_NO_CULL, UvTransform.DEFAULT);
    }

    public void renderAll(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
            int packedOverlay, LegacyTexturedRenderMode renderMode) {
        renderAll(textureLocation, poseStack, buffer, packedLight, packedOverlay, 255, 255, 255, 255, false,
                renderMode, UvTransform.DEFAULT);
    }

    public void renderAll(ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, LegacyTexturedRenderMode renderMode) {
        renderAll(textureLocation, poseStack, buffer, packedLight, packedOverlay, 255, 255, 255, 255, false,
                renderMode, UvTransform.DEFAULT);
    }

    public void renderAll(ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, int red, int green, int blue, int alpha, boolean legacyShadow,
            boolean translucent, float uOffset, float vOffset) {
        renderAll(textureLocation, poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha, legacyShadow,
                renderMode(translucent), uvTransform(uOffset, vOffset));
    }

    public void renderAll(ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, int red, int green, int blue, int alpha, boolean legacyShadow,
            LegacyTexturedRenderMode renderMode, UvTransform uvTransform) {
        PreparedBatch batch = allPreparedBatchForRender(true);
        if (batch == null) {
            return;
        }
        renderPreparedBatch(batch, textureLocation, poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha,
                legacyShadow, smoothing, renderMode, uvTransform);
    }

    public boolean prepareTexturedAllSequence(TexturedPreparedSequence sequence, ResourceLocation textureLocation,
            MultiBufferSource buffer, int packedLight, int packedOverlay, int red, int green, int blue, int alpha,
            boolean legacyShadow, LegacyTexturedRenderMode renderMode, UvTransform uvTransform,
            RenderBackendFallbackReason fallbackReason) {
        if (sequence == null) {
            throw new IllegalArgumentException("sequence");
        }
        PreparedBatch batch = allPreparedBatchForRender(true);
        if (batch == null || batch.empty()) {
            sequence.clear();
            return false;
        }
        return RENDER_BACKEND.prepareTexturedCpuSequence(sequence, batch, textureLocation, buffer, packedLight,
                packedOverlay, red, green, blue, alpha, legacyShadow, smoothing, renderMode, uvTransform,
                fallbackReason);
    }

    public void renderAllUntextured(PoseStack poseStack, MultiBufferSource buffer, int red, int green, int blue, int alpha) {
        renderAllUntextured(poseStack, buffer, red, green, blue, alpha, false);
    }

    public void renderAllUntextured(PoseStack poseStack, MultiBufferSource buffer,
            int red, int green, int blue, int alpha, boolean additive) {
        renderAllUntextured(poseStack, buffer, red, green, blue, alpha,
                additive ? LegacyTexturedRenderMode.ADDITIVE_NO_DEPTH_WRITE : LegacyTexturedRenderMode.CUTOUT_NO_CULL);
    }

    public void renderAllUntextured(PoseStack poseStack, MultiBufferSource buffer,
            int red, int green, int blue, int alpha, LegacyTexturedRenderMode renderMode) {
        PreparedBatch batch = allPreparedBatchForRender(true);
        if (batch == null) {
            return;
        }
        renderPreparedBatchUntextured(batch, poseStack, buffer, red, green, blue, alpha, renderMode);
    }

    public static boolean renderUntexturedTransientQuad(PoseStack poseStack, MultiBufferSource buffer,
            LegacyTexturedRenderMode renderMode,
            double x0, double y0, double z0,
            double x1, double y1, double z1,
            double x2, double y2, double z2,
            double x3, double y3, double z3,
            int color, int alpha) {
        if (directWorldQuad(buffer, renderMode, alpha, RenderBackendFallbackReason.UNTEXTURED_DIRECT_QUAD)) {
            PoseStack.Pose pose = poseStack.last();
            LegacyTexturedRenderMode mode = renderModeForPose(renderMode, pose.pose());
            CPU_BACKEND.recordUntexturedBatch(4, mode);
            CPU_BACKEND.recordUntexturedDrawCall();
            VertexConsumer consumer = buffer.getBuffer(LegacyUntexturedQuadRenderer.type(mode, alpha, VertexFormat.Mode.QUADS));
            LegacyUntexturedQuadRenderer.quad(consumer, pose, x0, y0, z0, x1, y1, z1, x2, y2, z2,
                    x3, y3, z3, color, alpha, alpha, alpha, alpha);
            return true;
        }
        PreparedBatch batch = untexturedTransientQuadBatch(x0, y0, z0, x1, y1, z1, x2, y2, z2,
                x3, y3, z3);
        if (batch.empty()) {
            return false;
        }
        collectPlumeMask(batch, poseStack, buffer, renderMode, null, null, UvTransform.DEFAULT, alpha, false);
        RENDER_BACKEND.renderUntexturedTransient(batch, poseStack, buffer,
                color >> 16 & 255, color >> 8 & 255, color & 255, alpha, renderMode,
                RenderBackendFallbackReason.UNTEXTURED_DIRECT_QUAD);
        return true;
    }

    public static boolean renderUntexturedTransientQuads(PoseStack poseStack, MultiBufferSource buffer,
            LegacyTexturedRenderMode renderMode, List<UntexturedTransientQuad> quads, int color, int alpha) {
        PreparedBatch batch = untexturedTransientQuadBatch(quads);
        if (batch.empty()) {
            return false;
        }
        collectPlumeMask(batch, poseStack, buffer, renderMode, null, null, UvTransform.DEFAULT, alpha, false);
        RENDER_BACKEND.renderUntexturedTransient(batch, poseStack, buffer,
                color >> 16 & 255, color >> 8 & 255, color & 255, alpha, renderMode,
                RenderBackendFallbackReason.UNTEXTURED_DIRECT_QUADS);
        return true;
    }

    public static boolean renderUntexturedVertexColorTransientQuad(PoseStack poseStack, MultiBufferSource buffer,
            LegacyTexturedRenderMode renderMode,
            double x0, double y0, double z0, int color0, int alpha0,
            double x1, double y1, double z1, int color1, int alpha1,
            double x2, double y2, double z2, int color2, int alpha2,
            double x3, double y3, double z3, int color3, int alpha3) {
        UntexturedVertexColorTransientQuad quad = new UntexturedVertexColorTransientQuad(
                vertexColor(x0, y0, z0, color0, alpha0),
                vertexColor(x1, y1, z1, color1, alpha1),
                vertexColor(x2, y2, z2, color2, alpha2),
                vertexColor(x3, y3, z3, color3, alpha3));
        LegacyTexturedRenderMode resolvedRenderMode = renderModeForPose(renderMode, poseStack.last().pose());
        collectPlumeQuad(quad, poseStack, buffer, resolvedRenderMode, false);
        RENDER_BACKEND.renderUntexturedVertexColorTransient(quad, poseStack, buffer, resolvedRenderMode,
                RenderBackendFallbackReason.UNTEXTURED_DIRECT_VERTEX_COLOR_QUAD);
        return true;
    }

    public static boolean renderUntexturedVertexColorTransientTriangle(PoseStack poseStack,
            MultiBufferSource buffer, LegacyTexturedRenderMode renderMode,
            double x0, double y0, double z0, int color0, int alpha0,
            double x1, double y1, double z1, int color1, int alpha1,
            double x2, double y2, double z2, int color2, int alpha2) {
        UntexturedVertexColorTransientTriangle triangle = new UntexturedVertexColorTransientTriangle(
                vertexColor(x0, y0, z0, color0, alpha0),
                vertexColor(x1, y1, z1, color1, alpha1),
                vertexColor(x2, y2, z2, color2, alpha2));
        LegacyTexturedRenderMode resolvedRenderMode = renderModeForPose(renderMode, poseStack.last().pose());
        if (collectsPlumeMask(buffer, resolvedRenderMode)) {
            emitColoredTriangle(PlumeOcclusion.mask(null, resolvedRenderMode, VertexFormat.Mode.TRIANGLES),
                    poseStack.last().pose(), triangle);
        }
        RENDER_BACKEND.renderUntexturedVertexColorTransientTriangle(triangle, poseStack, buffer, resolvedRenderMode,
                RenderBackendFallbackReason.UNTEXTURED_DIRECT_VERTEX_COLOR_TRIANGLE);
        return true;
    }

    public static UntexturedVertexColorTransientTriangle untexturedVertexColorTriangle(
            double x0, double y0, double z0, int color0, int alpha0,
            double x1, double y1, double z1, int color1, int alpha1,
            double x2, double y2, double z2, int color2, int alpha2) {
        return new UntexturedVertexColorTransientTriangle(
                vertexColor(x0, y0, z0, color0, alpha0),
                vertexColor(x1, y1, z1, color1, alpha1),
                vertexColor(x2, y2, z2, color2, alpha2));
    }

    public static boolean renderUntexturedVertexColorTransientTriangles(PoseStack poseStack,
            MultiBufferSource buffer, LegacyTexturedRenderMode renderMode,
            List<UntexturedVertexColorTransientTriangle> triangles) {
        if (triangles == null || triangles.isEmpty()) {
            return false;
        }
        LegacyTexturedRenderMode resolvedRenderMode = renderModeForPose(renderMode, poseStack.last().pose());
        if (collectsPlumeMask(buffer, resolvedRenderMode)) {
            VertexConsumer mask = PlumeOcclusion.mask(null, resolvedRenderMode, VertexFormat.Mode.TRIANGLES);
            Matrix4f position = poseStack.last().pose();
            for (UntexturedVertexColorTransientTriangle triangle : triangles) {
                emitColoredTriangle(mask, position, triangle);
            }
        }
        RENDER_BACKEND.renderUntexturedVertexColorTransientTriangles(triangles, poseStack, buffer,
                resolvedRenderMode,
                RenderBackendFallbackReason.UNTEXTURED_DIRECT_VERTEX_COLOR_TRIANGLE);
        return true;
    }

    public static void emitUntexturedVertexColorTriangleIdentity(VertexConsumer consumer,
            double x0, double y0, double z0, int color0, int alpha0,
            double x1, double y1, double z1, int color1, int alpha1,
            double x2, double y2, double z2, int color2, int alpha2) {
        emitUntexturedVertexColorIdentity(consumer, vertexColor(x0, y0, z0, color0, alpha0));
        emitUntexturedVertexColorIdentity(consumer, vertexColor(x1, y1, z1, color1, alpha1));
        emitUntexturedVertexColorIdentity(consumer, vertexColor(x2, y2, z2, color2, alpha2));
    }

    public static boolean renderUntexturedLineTransientLines(PoseStack poseStack, MultiBufferSource buffer,
            LegacyTexturedRenderMode renderMode, float lineWidth, List<UntexturedLineTransient> lines) {
        if (lines == null || lines.isEmpty()) {
            return false;
        }
        LegacyTexturedRenderMode resolvedRenderMode = renderModeForPose(renderMode, poseStack.last().pose());
        RENDER_BACKEND.renderUntexturedLineTransient(lines, poseStack, buffer, resolvedRenderMode, lineWidth,
                RenderBackendFallbackReason.UNTEXTURED_DIRECT_LINES);
        return true;
    }

    public static boolean renderDoubleSidedUntexturedVertexColorTransientQuad(PoseStack poseStack,
            MultiBufferSource buffer, LegacyTexturedRenderMode renderMode,
            double x0, double y0, double z0, int color0, int alpha0,
            double x1, double y1, double z1, int color1, int alpha1,
            double x2, double y2, double z2, int color2, int alpha2,
            double x3, double y3, double z3, int color3, int alpha3) {
        LegacyTexturedRenderMode resolvedRenderMode = renderModeForPose(renderMode, poseStack.last().pose());
        UntexturedVertexColorTransientQuad front = new UntexturedVertexColorTransientQuad(
                vertexColor(x0, y0, z0, color0, alpha0),
                vertexColor(x1, y1, z1, color1, alpha1),
                vertexColor(x2, y2, z2, color2, alpha2),
                vertexColor(x3, y3, z3, color3, alpha3));
        collectPlumeQuad(front, poseStack, buffer, resolvedRenderMode, true);
        RENDER_BACKEND.renderUntexturedVertexColorTransient(front, poseStack, buffer, resolvedRenderMode,
                RenderBackendFallbackReason.UNTEXTURED_DIRECT_VERTEX_COLOR_QUAD);
        RENDER_BACKEND.renderUntexturedVertexColorTransient(new UntexturedVertexColorTransientQuad(
                front.v3(), front.v2(), front.v1(), front.v0()), poseStack, buffer, resolvedRenderMode,
                RenderBackendFallbackReason.UNTEXTURED_DIRECT_VERTEX_COLOR_QUAD);
        return true;
    }

    // Resolve the existing buffered route before building a transient mesh or locking the UV cache.
    // Special contexts still go through the backend and keep their fallback diagnostics.
    private static boolean directWorldQuad(MultiBufferSource buffer, LegacyTexturedRenderMode mode, int alpha,
            RenderBackendFallbackReason source) {
        return ExperimentalGpuPreparedRenderBackend.bufferWorldQuad(buffer, mode, alpha, source)
                && ExperimentalGpuPreparedRenderBackend.transientContextReason() == RenderBackendFallbackReason.NONE;
    }

    private static void emitWorldQuad(ResourceLocation texture, PoseStack.Pose pose, MultiBufferSource buffer,
            int light, int overlay, LegacyTexturedRenderMode renderMode, int color, float nx, float ny, float nz,
            double x0, double y0, double z0, float u0, float v0,
            double x1, double y1, double z1, float u1, float v1,
            double x2, double y2, double z2, float u2, float v2,
            double x3, double y3, double z3, float u3, float v3) {
        Matrix4f position = pose.pose();
        LegacyTexturedRenderMode mode = renderModeForPose(renderMode, position).withAlpha(255);
        CPU_BACKEND.recordTexturedBatch(4, texture, mode);
        CPU_BACKEND.recordTexturedDrawCall();
        VertexConsumer consumer = bufferedTexturedConsumer(mode, texture, VertexFormat.Mode.QUADS, buffer);
        Vector3f normal = new Vector3f(nx, ny, nz).mul(pose.normal());
        Vector4f point = new Vector4f();
        LegacyTexturedQuadRenderer.emitWorldVertex(consumer, position, point, normal, light, overlay, color, x0, y0, z0, u0, v0);
        LegacyTexturedQuadRenderer.emitWorldVertex(consumer, position, point, normal, light, overlay, color, x1, y1, z1, u1, v1);
        LegacyTexturedQuadRenderer.emitWorldVertex(consumer, position, point, normal, light, overlay, color, x2, y2, z2, u2, v2);
        LegacyTexturedQuadRenderer.emitWorldVertex(consumer, position, point, normal, light, overlay, color, x3, y3, z3, u3, v3);
    }

    public static boolean renderTexturedTransientQuad(ResourceLocation textureLocation, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay, LegacyTexturedRenderMode renderMode,
            float normalX, float normalY, float normalZ,
            double x0, double y0, double z0, float u0, float v0,
            double x1, double y1, double z1, float u1, float v1,
            double x2, double y2, double z2, float u2, float v2,
            double x3, double y3, double z3, float u3, float v3,
            int color, int alpha) {
        if (directWorldQuad(buffer, renderMode, alpha, RenderBackendFallbackReason.TEXTURED_DIRECT_QUAD)) {
            emitWorldQuad(textureLocation, poseStack.last(), buffer, packedLight, packedOverlay, renderMode, color,
                    normalX, normalY, normalZ, x0, y0, z0, u0, v0, x1, y1, z1, u1, v1,
                    x2, y2, z2, u2, v2, x3, y3, z3, u3, v3);
            return true;
        }
        PreparedBatch batch = texturedTransientQuadBatch(normalX, normalY, normalZ,
                x0, y0, z0, u0, v0, x1, y1, z1, u1, v1, x2, y2, z2, u2, v2,
                x3, y3, z3, u3, v3);
        if (batch.empty()) {
            return false;
        }
        collectPlumeMask(batch, poseStack, buffer, renderMode, textureLocation, null, UvTransform.DEFAULT, alpha, false);
        RENDER_BACKEND.renderTexturedTransient(batch, textureLocation, poseStack, buffer, packedLight, packedOverlay,
                color >> 16 & 255, color >> 8 & 255, color & 255, alpha, false, false, renderMode,
                UvTransform.DEFAULT, RenderBackendFallbackReason.TEXTURED_DIRECT_QUAD);
        return true;
    }

    public static boolean renderTexturedTransientBillboard(ResourceLocation textureLocation, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay, LegacyTexturedRenderMode renderMode,
            float normalX, float normalY, float normalZ,
            double x0, double y0, double z0, float u0, float v0,
            double x1, double y1, double z1, float u1, float v1,
            double x2, double y2, double z2, float u2, float v2,
            double x3, double y3, double z3, float u3, float v3,
            int color, int alpha) {
        PreparedBatch batch = texturedTransientQuadBatch(normalX, normalY, normalZ,
                x0, y0, z0, u0, v0, x1, y1, z1, u1, v1, x2, y2, z2, u2, v2,
                x3, y3, z3, u3, v3);
        if (batch.empty()) {
            return false;
        }
        RENDER_BACKEND.renderTexturedTransient(batch, textureLocation, poseStack, buffer, packedLight, packedOverlay,
                color >> 16 & 255, color >> 8 & 255, color & 255, alpha, false, false, renderMode,
                UvTransform.DEFAULT, RenderBackendFallbackReason.BILLBOARD_DIRECT_QUAD);
        return true;
    }

    public static boolean renderSpriteTransientQuad(TextureAtlasSprite sprite, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay, LegacyTexturedRenderMode renderMode,
            float normalX, float normalY, float normalZ, boolean unitUv,
            double x0, double y0, double z0, float u0, float v0,
            double x1, double y1, double z1, float u1, float v1,
            double x2, double y2, double z2, float u2, float v2,
            double x3, double y3, double z3, float u3, float v3,
            int color, int alpha) {
        float pixelScale = unitUv ? 16.0F : 1.0F;
        if (directWorldQuad(buffer, renderMode, alpha, RenderBackendFallbackReason.SPRITE_DIRECT_QUAD)) {
            emitWorldQuad(InventoryMenu.BLOCK_ATLAS, poseStack.last(), buffer, packedLight, packedOverlay,
                    renderMode, color, normalX, normalY, normalZ,
                    x0, y0, z0, sprite.getU(u0 * pixelScale), sprite.getV(v0 * pixelScale),
                    x1, y1, z1, sprite.getU(u1 * pixelScale), sprite.getV(v1 * pixelScale),
                    x2, y2, z2, sprite.getU(u2 * pixelScale), sprite.getV(v2 * pixelScale),
                    x3, y3, z3, sprite.getU(u3 * pixelScale), sprite.getV(v3 * pixelScale));
            return true;
        }
        PreparedBatch batch = texturedTransientQuadBatch(normalX, normalY, normalZ,
                x0, y0, z0, sprite.getU(u0 * pixelScale), sprite.getV(v0 * pixelScale),
                x1, y1, z1, sprite.getU(u1 * pixelScale), sprite.getV(v1 * pixelScale),
                x2, y2, z2, sprite.getU(u2 * pixelScale), sprite.getV(v2 * pixelScale),
                x3, y3, z3, sprite.getU(u3 * pixelScale), sprite.getV(v3 * pixelScale));
        if (batch.empty()) {
            return false;
        }
        if (buffer instanceof com.hbm.ntm.client.model.LegacyStaticQuadCollector collector) {
            emitPreparedVertices(batch.quadVertices(), collector.sprite(sprite, VertexFormat.Mode.QUADS),
                    poseStack.last().pose(), poseStack.last().normal(), packedLight, packedOverlay,
                    color >> 16 & 255, color >> 8 & 255, color & 255, alpha, false, false, UvTransform.DEFAULT);
            return true;
        }
        // This transient batch already stores atlas coordinates.
        collectPlumeMask(batch, poseStack, buffer, renderMode, InventoryMenu.BLOCK_ATLAS, null,
                UvTransform.DEFAULT, alpha, false);
        RENDER_BACKEND.renderTexturedTransient(batch, InventoryMenu.BLOCK_ATLAS, poseStack, buffer, packedLight,
                packedOverlay, color >> 16 & 255, color >> 8 & 255, color & 255, alpha, false, false,
                renderMode, UvTransform.DEFAULT, RenderBackendFallbackReason.SPRITE_DIRECT_QUAD);
        return true;
    }

    public synchronized void renderAllUntextured(VertexConsumer consumer, Matrix4f position, int red, int green, int blue, int alpha) {
        rejectMixedModeDirectRender();
        ensureLoaded();
        if (failed) {
            return;
        }
        for (Group group : groupOrder) {
            for (Face face : group.faces()) {
                emitFaceUntextured(face, consumer, position, red, green, blue, alpha);
            }
        }
    }

    public void renderOnly(PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay, String... groupNames) {
        renderOnly(textureLocation, poseStack, buffer, packedLight, packedOverlay, groupNames);
    }

    public void renderOnly(ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay, String... groupNames) {
        renderOnly(textureLocation, poseStack, buffer, packedLight, packedOverlay, 255, 255, 255, 255, groupNames);
    }

    public void renderOnly(ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, int red, int green, int blue, int alpha, String... groupNames) {
        PreparedBatch batch = selectedBatchForRender(SelectionCacheMode.ONLY, true, true, groupNames);
        if (batch == null) {
            return;
        }
        renderPreparedBatch(batch, textureLocation, poseStack, buffer,
                packedLight, packedOverlay, red, green, blue, alpha, false, smoothing,
                LegacyTexturedRenderMode.CUTOUT_NO_CULL, UvTransform.DEFAULT);
    }

    public void renderOnlyUntextured(PoseStack poseStack, MultiBufferSource buffer,
            int red, int green, int blue, int alpha, String... groupNames) {
        renderOnlyUntextured(poseStack, buffer, red, green, blue, alpha, false, groupNames);
    }

    public void renderOnlyUntextured(PoseStack poseStack, MultiBufferSource buffer,
            int red, int green, int blue, int alpha, boolean additive, String... groupNames) {
        renderOnlyUntextured(poseStack, buffer, red, green, blue, alpha,
                additive ? LegacyTexturedRenderMode.ADDITIVE_NO_DEPTH_WRITE : LegacyTexturedRenderMode.CUTOUT_NO_CULL,
                groupNames);
    }

    public void renderOnlyUntextured(PoseStack poseStack, MultiBufferSource buffer,
            int red, int green, int blue, int alpha, LegacyTexturedRenderMode renderMode, String... groupNames) {
        PreparedBatch batch = selectedBatchForRender(SelectionCacheMode.ONLY, true, true, groupNames);
        if (batch == null) {
            return;
        }
        renderPreparedBatchUntextured(batch, poseStack, buffer, red, green, blue, alpha, renderMode);
    }

    public void renderOnlyUntextured(PoseStack poseStack, MultiBufferSource buffer,
            int red, int green, int blue, int alpha, SelectionHandle selection) {
        renderSelectionUntextured(poseStack, buffer, red, green, blue, alpha,
                LegacyTexturedRenderMode.CUTOUT_NO_CULL, selection);
    }

    public void renderOnlyUntextured(PoseStack poseStack, MultiBufferSource buffer,
            int red, int green, int blue, int alpha, LegacyTexturedRenderMode renderMode, SelectionHandle selection) {
        renderSelectionUntextured(poseStack, buffer, red, green, blue, alpha, renderMode, selection);
    }

    public void renderOnlyUntexturedClipped(PoseStack poseStack, MultiBufferSource buffer,
            int red, int green, int blue, int alpha, LegacyTexturedRenderMode renderMode, SelectionHandle selection,
            double clipX, double clipY, double clipZ, double clipD) {
        renderSelectionUntexturedClipped(poseStack, buffer, red, green, blue, alpha, renderMode,
                selection, clipX, clipY, clipZ, clipD);
    }

    public void renderOnly(ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, int red, int green, int blue, int alpha, boolean legacyShadow, String... groupNames) {
        renderOnly(textureLocation, poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha,
                legacyShadow, LegacyTexturedRenderMode.CUTOUT_NO_CULL, UvTransform.DEFAULT, groupNames);
    }

    public void renderOnly(ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, int red, int green, int blue, int alpha, boolean legacyShadow,
            boolean translucent, float uOffset, float vOffset, String... groupNames) {
        renderOnly(textureLocation, poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha,
                legacyShadow, renderMode(translucent), uvTransform(uOffset, vOffset), groupNames);
    }

    public void renderOnly(ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, int red, int green, int blue, int alpha, boolean legacyShadow,
            LegacyTexturedRenderMode renderMode, UvTransform uvTransform, String... groupNames) {
        PreparedBatch batch = selectedBatchForRender(SelectionCacheMode.ONLY, true, true, groupNames);
        if (batch == null) {
            return;
        }
        renderPreparedBatch(batch, textureLocation, poseStack, buffer,
                packedLight, packedOverlay, red, green, blue, alpha, legacyShadow, smoothing, renderMode, uvTransform);
    }

    public SelectionHandle prepareRenderOnlyInCallOrder(String... groupNames) {
        return new SelectionHandle(SelectionCacheMode.CALL_ORDER, requestedNames(groupNames), normalizedList(groupNames),
                groupNames == null ? new String[0] : groupNames.clone());
    }

    public SelectionHandle prepareRenderOnly(String... groupNames) {
        return new SelectionHandle(SelectionCacheMode.ONLY, requestedNames(groupNames), normalizedList(groupNames),
                groupNames == null ? new String[0] : groupNames.clone());
    }

    public SelectionHandle prepareRenderAllExcept(String... excludedGroupNames) {
        return new SelectionHandle(SelectionCacheMode.ALL_EXCEPT, requestedNames(excludedGroupNames),
                normalizedList(excludedGroupNames),
                excludedGroupNames == null ? new String[0] : excludedGroupNames.clone());
    }

    public void renderOnlyInCallOrder(PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, SelectionHandle selection) {
        renderOnlyInCallOrder(textureLocation, poseStack, buffer, packedLight, packedOverlay, selection);
    }

    public void renderOnlyInCallOrder(ResourceLocation textureLocation, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay, SelectionHandle selection) {
        renderSelection(textureLocation, poseStack, buffer, packedLight, packedOverlay, 255, 255, 255, 255,
                false, LegacyTexturedRenderMode.CUTOUT_NO_CULL, UvTransform.DEFAULT, selection);
    }

    public void renderOnlyInCallOrder(ResourceLocation textureLocation, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay, SelectionHandle selection,
            LegacyTexturedRenderMode renderMode) {
        renderSelection(textureLocation, poseStack, buffer, packedLight, packedOverlay, 255, 255, 255, 255,
                false, renderMode, UvTransform.DEFAULT, selection);
    }

    public void renderOnlyInCallOrder(ResourceLocation textureLocation, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay, int red, int green, int blue, int alpha,
            boolean legacyShadow, LegacyTexturedRenderMode renderMode, UvTransform uvTransform,
            SelectionHandle selection) {
        renderSelection(textureLocation, poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha,
                legacyShadow, renderMode, uvTransform, selection);
    }

    public void renderOnlyInCallOrder(ResourceLocation textureLocation, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay, int red, int green, int blue,
            int alpha, boolean legacyShadow, SelectionHandle selection) {
        renderSelection(textureLocation, poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha,
                legacyShadow, LegacyTexturedRenderMode.CUTOUT_NO_CULL, UvTransform.DEFAULT, selection);
    }

    public void renderOnlyInCallOrderWithSprite(TextureAtlasSprite sprite, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay, SelectionHandle selection) {
        renderOnlyInCallOrderWithSprite(sprite, poseStack, buffer, packedLight, packedOverlay, selection,
                false, LegacyTexturedRenderMode.CUTOUT_NO_CULL);
    }

    public void renderOnlyInCallOrderWithSprite(TextureAtlasSprite sprite, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay, SelectionHandle selection,
            boolean legacyShadow, LegacyTexturedRenderMode mode) {
        renderSelectionWithSprite(sprite, poseStack, buffer, packedLight, packedOverlay, 255, 255, 255, 255,
                legacyShadow, true, mode, UvTransform.DEFAULT, selection);
    }

    public void renderOnlyInCallOrder(ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, int red, int green, int blue, int alpha, boolean legacyShadow, String... groupNames) {
        renderOnlyInCallOrder(textureLocation, poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha,
                legacyShadow, LegacyTexturedRenderMode.CUTOUT_NO_CULL, UvTransform.DEFAULT, groupNames);
    }

    public void renderOnlyInCallOrder(ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, int red, int green, int blue, int alpha, boolean legacyShadow,
            boolean translucent, float uOffset, float vOffset, String... groupNames) {
        renderOnlyInCallOrder(textureLocation, poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha,
                legacyShadow, renderMode(translucent), uvTransform(uOffset, vOffset), groupNames);
    }

    public void renderOnlyInCallOrder(ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, int red, int green, int blue, int alpha, boolean legacyShadow,
            LegacyTexturedRenderMode renderMode, UvTransform uvTransform, String... groupNames) {
        PreparedBatch batch = selectedBatchForRender(SelectionCacheMode.CALL_ORDER, true, true, groupNames);
        if (batch == null) {
            return;
        }
        renderPreparedBatch(batch, textureLocation, poseStack, buffer,
                packedLight, packedOverlay, red, green, blue, alpha, legacyShadow, smoothing, renderMode, uvTransform);
    }

    private void renderSelection(ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, int red, int green, int blue, int alpha, boolean legacyShadow,
            LegacyTexturedRenderMode renderMode, UvTransform uvTransform, SelectionHandle selection) {
        PreparedBatch batch = selectedBatch(selection);
        if (batch == null) {
            return;
        }
        renderPreparedBatch(batch, textureLocation, poseStack, buffer, packedLight, packedOverlay,
                red, green, blue, alpha, legacyShadow, smoothing, renderMode, uvTransform);
        selection.warnMissingNamedGroups(this);
    }

    private void renderSelectionWithSprite(TextureAtlasSprite sprite, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, int red, int green, int blue, int alpha, boolean legacyShadow,
            boolean partBrightness, LegacyTexturedRenderMode renderMode, UvTransform uvTransform,
            SelectionHandle selection) {
        PreparedBatch batch = selectedBatch(selection);
        if (batch == null) {
            return;
        }
        renderPreparedBatchWithSprite(batch, sprite, poseStack, buffer, packedLight, packedOverlay,
                red, green, blue, alpha, legacyShadow, partBrightness, renderMode, uvTransform);
        selection.warnMissingNamedGroups(this);
    }

    private void renderSelectionUntextured(PoseStack poseStack, MultiBufferSource buffer, int red, int green,
            int blue, int alpha, LegacyTexturedRenderMode renderMode, SelectionHandle selection) {
        PreparedBatch batch = selectedBatch(selection);
        if (batch == null) {
            return;
        }
        renderPreparedBatchUntextured(batch, poseStack, buffer, red, green, blue, alpha, renderMode);
        selection.warnMissingNamedGroups(this);
    }

    private void renderSelectionUntexturedClipped(PoseStack poseStack, MultiBufferSource buffer, int red, int green,
            int blue, int alpha, LegacyTexturedRenderMode renderMode, SelectionHandle selection,
            double clipX, double clipY, double clipZ, double clipD) {
        List<Group> groups = selectedGroups(selection);
        if (groups == null) {
            return;
        }
        if (groups.isEmpty()) {
            selection.warnMissingNamedGroups(this);
            return;
        }
        PreparedBatch batch = PreparedBatch.clippedFrom(groups, "clipped-selection", clipX, clipY, clipZ, clipD);
        if (batch.empty()) {
            selection.warnMissingNamedGroups(this);
            return;
        }
        collectPlumeMask(batch, poseStack, buffer, renderMode, null, null, UvTransform.DEFAULT, alpha, false);
        RENDER_BACKEND.renderUntexturedTransient(batch, poseStack, buffer, red, green, blue, alpha, renderMode,
                RenderBackendFallbackReason.UNTEXTURED_CLIPPED);
        selection.warnMissingNamedGroups(this);
    }

    public void renderAllExcept(PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay, String... excludedGroupNames) {
        renderAllExcept(textureLocation, poseStack, buffer, packedLight, packedOverlay, excludedGroupNames);
    }

    public void renderAllExcept(ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay, String... excludedGroupNames) {
        renderAllExcept(textureLocation, poseStack, buffer, packedLight, packedOverlay, 255, 255, 255, 255, excludedGroupNames);
    }

    public void renderAllExcept(ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, int red, int green, int blue, int alpha, String... excludedGroupNames) {
        PreparedBatch batch = selectedBatchForRender(SelectionCacheMode.ALL_EXCEPT, true, false, excludedGroupNames);
        if (batch == null) {
            return;
        }
        renderPreparedBatch(batch, textureLocation, poseStack, buffer,
                packedLight, packedOverlay, red, green, blue, alpha, false, smoothing,
                LegacyTexturedRenderMode.CUTOUT_NO_CULL, UvTransform.DEFAULT);
    }

    public void renderAllExcept(ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, int red, int green, int blue, int alpha, boolean legacyShadow, String... excludedGroupNames) {
        renderAllExcept(textureLocation, poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha,
                legacyShadow, LegacyTexturedRenderMode.CUTOUT_NO_CULL, UvTransform.DEFAULT, excludedGroupNames);
    }

    public void renderAllExcept(ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, int red, int green, int blue, int alpha, boolean legacyShadow,
            boolean translucent, float uOffset, float vOffset, String... excludedGroupNames) {
        renderAllExcept(textureLocation, poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha,
                legacyShadow, renderMode(translucent), uvTransform(uOffset, vOffset), excludedGroupNames);
    }

    public void renderAllExcept(ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer,
            int packedLight, int packedOverlay, int red, int green, int blue, int alpha, boolean legacyShadow,
            LegacyTexturedRenderMode renderMode, UvTransform uvTransform, String... excludedGroupNames) {
        PreparedBatch batch = selectedBatchForRender(SelectionCacheMode.ALL_EXCEPT, true, false, excludedGroupNames);
        if (batch == null) {
            return;
        }
        renderPreparedBatch(batch, textureLocation, poseStack, buffer,
                packedLight, packedOverlay, red, green, blue, alpha, legacyShadow, smoothing, renderMode, uvTransform);
    }

    public void renderAllExcept(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
            int packedOverlay, SelectionHandle selection) {
        renderAllExcept(textureLocation, poseStack, buffer, packedLight, packedOverlay, selection);
    }

    public void renderAllExcept(ResourceLocation textureLocation, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay, SelectionHandle selection) {
        renderAllExcept(textureLocation, poseStack, buffer, packedLight, packedOverlay, selection,
                LegacyTexturedRenderMode.CUTOUT_NO_CULL);
    }

    public void renderAllExcept(ResourceLocation textureLocation, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay, SelectionHandle selection,
            LegacyTexturedRenderMode renderMode) {
        renderAllExcept(textureLocation, poseStack, buffer, packedLight, packedOverlay,
                255, 255, 255, 255, false, renderMode, UvTransform.DEFAULT, selection);
    }

    public void renderAllExcept(ResourceLocation textureLocation, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay, int red, int green, int blue, int alpha,
            boolean legacyShadow, LegacyTexturedRenderMode renderMode, UvTransform uvTransform,
            SelectionHandle selection) {
        renderSelection(textureLocation, poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha,
                legacyShadow, renderMode, uvTransform, selection);
    }

    public void tessellateAll(PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay) {
        PreparedBatch batch = allPreparedBatchForRender(false);
        if (batch == null) {
            return;
        }
        renderPreparedBatch(batch, textureLocation, poseStack, buffer, packedLight, packedOverlay,
                255, 255, 255, 255, false, smoothing, LegacyTexturedRenderMode.CUTOUT_NO_CULL, UvTransform.DEFAULT);
    }

    public void tessellateOnly(PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay, String... groupNames) {
        PreparedBatch batch = selectedBatchForRender(SelectionCacheMode.ONLY, false, true, groupNames);
        if (batch == null) {
            return;
        }
        renderPreparedBatch(batch, textureLocation, poseStack, buffer,
                packedLight, packedOverlay, 255, 255, 255, 255, false, smoothing,
                LegacyTexturedRenderMode.CUTOUT_NO_CULL, UvTransform.DEFAULT);
    }

    public void tessellatePart(String partName, PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay) {
        PreparedBatch batch = selectedPartBatch(partName);
        if (batch == null) {
            return;
        }
        renderPreparedBatch(batch, textureLocation, poseStack, buffer, packedLight, packedOverlay, 255, 255, 255,
                255, false, smoothing, LegacyTexturedRenderMode.CUTOUT_NO_CULL, UvTransform.DEFAULT);
    }

    public void tessellateAllExcept(PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay, String... excludedGroupNames) {
        PreparedBatch batch = selectedBatchForRender(SelectionCacheMode.ALL_EXCEPT, false, false, excludedGroupNames);
        if (batch == null) {
            return;
        }
        renderPreparedBatch(batch, textureLocation, poseStack, buffer,
                packedLight, packedOverlay, 255, 255, 255, 255, false, smoothing,
                LegacyTexturedRenderMode.CUTOUT_NO_CULL, UvTransform.DEFAULT);
    }

    public synchronized List<String> getPartNames() {
        ensureLoaded();
        if (failed) {
            return List.of();
        }
        return Collections.unmodifiableList(groupOrder.stream().map(Group::name).toList());
    }

    public synchronized boolean hasPart(String name) {
        ensureLoaded();
        return !failed && groupsByName.containsKey(normalize(name));
    }

    public synchronized boolean isLoaded() {
        return loaded;
    }

    public synchronized boolean hasFailed() {
        ensureLoaded();
        return failed;
    }

    public synchronized boolean smoothingEnabled() {
        return smoothing;
    }

    public synchronized boolean mixedModeEnabled() {
        return mixedMode;
    }

    public synchronized boolean vboRequested() {
        return vboRequested;
    }

    public static RenderBackendSnapshot renderBackendSnapshot() {
        return RENDER_BACKEND.snapshot();
    }

    public static RenderBackendAdditiveSnapshot renderBackendAdditiveSnapshot() {
        return RENDER_BACKEND.additiveSnapshot();
    }

    public static RenderBackendInstancingSnapshot renderBackendInstancingSnapshot() {
        return RENDER_BACKEND.instancingSnapshot();
    }

    public static RenderBackendIrisSnapshot renderBackendIrisSnapshot() {
        return RENDER_BACKEND.irisSnapshot();
    }

    public static void endRenderBackendFrame() {
        RENDER_BACKEND.endFrame();
        HbmRenderBackendDiagnostics.logEndFrameIfEnabled();
    }

    public static void clearRenderBackend(RenderBackendClearReason reason) {
        HbmRenderFrameLight.invalidateCaches();
        RENDER_BACKEND.clear(reason);
    }

    public record GuiBufferedMeshSnapshot(long draws, long uploads, int entries, int pending, int indexed,
            long cpuBytes, long gpuBytes, long sourceVertices, long gpuVertices,
            long provenComparisons, long byteComparisons, long byteComparisonNanos,
            long copyNanos, long submitNanos, long timedSubmits, long gpuNanos, long gpuSamples) { }

    public static GuiBufferedMeshSnapshot guiBufferedMeshSnapshot() {
        GuiBufferedMeshCache cache = GUI_BUFFERED_MESH_CACHE;
        int pending = 0;
        int indexed = 0;
        long gpuBytes = 0;
        long sourceVertices = 0;
        long gpuVertices = 0;
        for (var saved : cache.entries.entrySet()) {
            GpuMesh mesh = saved.getValue().mesh;
            if (mesh == null) {
                pending++;
                continue;
            }
            int sourceCount = saved.getKey().state().vertexCount();
            sourceVertices += sourceCount;
            gpuBytes += mesh.byteSize();
            if (mesh.vertexBuffer() instanceof IndexedItemVertexBuffer item && item.itemIndexBufferId != 0) {
                indexed++;
                gpuVertices += item.uniqueVertices;
            } else {
                gpuVertices += sourceCount;
            }
        }
        return new GuiBufferedMeshSnapshot(cache.draws, cache.uploads, cache.entries.size(), pending, indexed,
                cache.byteCount, gpuBytes, sourceVertices, gpuVertices,
                cache.provenComparisons, cache.byteComparisons, cache.byteComparisonNanos,
                cache.copyNanos, cache.submitNanos, cache.timedSubmits, cache.gpuNanos, cache.gpuSamples);
    }

    public static void invalidateIrisCompanionShaderAttributeCaches() {
        RENDER_BACKEND.invalidateIrisCompanionShaderAttributeCaches();
    }

    public static void flushRenderBackend(RenderBackendFlushStage stage) {
        RENDER_BACKEND.flush(stage);
    }

    public static void flushRenderBackend(RenderBackendFlushStage stage, Matrix4f projectionMatrix) {
        RENDER_BACKEND.flush(stage, projectionMatrix);
    }

    private static ModelCacheSnapshot modelCacheSnapshot() {
        List<LegacyWavefrontModel> models;
        synchronized (ALL_MODELS) {
            models = new ArrayList<>(ALL_MODELS);
        }
        int loadedModels = 0;
        int failedModels = 0;
        int vboRequestedModels = 0;
        int mixedModeModels = 0;
        int smoothingDisabledModels = 0;
        int allPreparedBatchModels = 0;
        int groupCount = 0;
        int faceCount = 0;
        int faceVertices = 0;
        int selectionCacheEntries = 0;
        int selectionCacheEmptyEntries = 0;
        int selectionCachePreparedEntries = 0;
        int missingPartWarningEntries = 0;

        for (LegacyWavefrontModel model : models) {
            synchronized (model) {
                if (model.loaded) {
                    loadedModels++;
                }
                if (model.failed) {
                    failedModels++;
                }
                if (model.vboRequested) {
                    vboRequestedModels++;
                }
                if (model.mixedMode) {
                    mixedModeModels++;
                }
                if (!model.smoothing) {
                    smoothingDisabledModels++;
                }
                if (model.allPreparedBatch != null) {
                    allPreparedBatchModels++;
                }
                groupCount += model.groupOrder.size();
                faceCount += model.diagnosticFaceCount;
                faceVertices += model.diagnosticFaceVertices;
                selectionCacheEntries += model.selectionCache.size();
                for (SelectionCacheEntry entry : model.selectionCache.values()) {
                    if (entry.groups.isEmpty()) {
                        selectionCacheEmptyEntries++;
                    }
                    if (entry.batch != null) {
                        selectionCachePreparedEntries++;
                    }
                }
                missingPartWarningEntries += model.missingPartWarnings.size();
            }
        }

        return new ModelCacheSnapshot(
                models.size(),
                loadedModels,
                models.size() - loadedModels - failedModels,
                failedModels,
                vboRequestedModels,
                models.size() - vboRequestedModels,
                mixedModeModels,
                smoothingDisabledModels,
                allPreparedBatchModels,
                groupCount,
                faceCount,
                faceVertices,
                selectionCacheEntries,
                selectionCacheEmptyEntries,
                selectionCachePreparedEntries,
                missingPartWarningEntries);
    }

    public synchronized SelectionPlan renderAllPlan() {
        return selectionPlan(SelectionMode.ALL);
    }

    public synchronized SelectionPlan renderOnlyPlan(String... groupNames) {
        return selectionPlan(SelectionMode.ONLY, groupNames);
    }

    public synchronized SelectionPlan renderPartPlan(String partName) {
        return selectionPlan(SelectionMode.PART, partName);
    }

    public synchronized SelectionPlan renderAllExceptPlan(String... excludedGroupNames) {
        return selectionPlan(SelectionMode.ALL_EXCEPT, excludedGroupNames);
    }

    public synchronized SelectionPlan tessellateAllPlan() {
        return selectionPlan(SelectionMode.TESSELLATE_ALL);
    }

    public synchronized SelectionPlan tessellateOnlyPlan(String... groupNames) {
        return selectionPlan(SelectionMode.TESSELLATE_ONLY, groupNames);
    }

    public synchronized SelectionPlan tessellatePartPlan(String partName) {
        return selectionPlan(SelectionMode.TESSELLATE_PART, partName);
    }

    public synchronized SelectionPlan tessellateAllExceptPlan(String... excludedGroupNames) {
        return selectionPlan(SelectionMode.TESSELLATE_ALL_EXCEPT, excludedGroupNames);
    }

    public synchronized SelectionPlan selectionPlan(SelectionMode mode, String... groupNames) {
        ensureLoaded();
        List<String> requested = requestedNames(groupNames);
        if (failed) {
            return new SelectionPlan(modelLocation, textureLocation, mode, requested, List.of(), requested,
                    emptyBounds(), loaded, true, smoothing, mixedMode, vboRequested, mixedMode && mode.directRender());
        }

        Set<String> requestedKeys = normalizedSet(groupNames);
        List<Group> selectedGroups = switch (mode) {
            case ALL, TESSELLATE_ALL -> List.copyOf(groupOrder);
            case ONLY, PART, TESSELLATE_ONLY, TESSELLATE_PART -> selectedOnly(requestedKeys);
            case ALL_EXCEPT, TESSELLATE_ALL_EXCEPT -> selectedAllExcept(requestedKeys);
        };
        List<String> missing = missingRequested(requested, requestedKeys);
        return new SelectionPlan(modelLocation, textureLocation, mode, requested,
                selectedGroups.stream().map(Group::name).toList(), missing, selectedBounds(selectedGroups),
                loaded, false, smoothing, mixedMode, vboRequested, mixedMode && mode.directRender());
    }

    public synchronized AABB boundsAll() {
        ensureLoaded();
        if (failed) {
            return new AABB(0.0D, 0.0D, 0.0D, 1.0D, 1.0D, 1.0D);
        }
        if (allBounds == null) {
            allBounds = boundsOf(groupOrder);
        }
        return allBounds;
    }

    public synchronized AABB boundsOnly(String... groupNames) {
        ensureLoaded();
        if (failed) {
            return new AABB(0.0D, 0.0D, 0.0D, 1.0D, 1.0D, 1.0D);
        }
        Set<String> included = normalizedSet(groupNames);
        AABB cached = selectedBoundsCache.get(included);
        if (cached != null) {
            return cached;
        }
        List<Group> selected = new ArrayList<>();
        for (Group group : groupOrder) {
            if (included.contains(normalize(group.name()))) {
                selected.add(group);
            }
        }
        AABB bounds = selected.isEmpty() ? boundsAll() : boundsOf(selected);
        if (selectedBoundsCache.size() >= SELECTION_CACHE_LIMIT) {
            selectedBoundsCache.remove(selectedBoundsCache.keySet().iterator().next());
        }
        selectedBoundsCache.put(included, bounds);
        return bounds;
    }

    /** Exact selected face-vertex bounds after an affine part/view transform.
     * Callers cache derived layout by geometryGeneration; matrices are not model cache keys.
     */
    public synchronized AABB boundsOnlyTransformed(org.joml.Matrix4fc matrix, String... groupNames) {
        ensureLoaded();
        Set<String> included = normalizedSet(groupNames);
        List<Group> selected = selectedOnly(included);
        if (selected.isEmpty()) selected = groupOrder;
        double minX = Double.POSITIVE_INFINITY, minY = Double.POSITIVE_INFINITY, minZ = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY, maxZ = Double.NEGATIVE_INFINITY;
        boolean found = false;
        for (Group group : selected) for (Face face : group.faces()) for (Vector3f vertex : face.vertices()) {
            double x = matrix.m00() * vertex.x() + matrix.m10() * vertex.y() + matrix.m20() * vertex.z() + matrix.m30();
            double y = matrix.m01() * vertex.x() + matrix.m11() * vertex.y() + matrix.m21() * vertex.z() + matrix.m31();
            double z = matrix.m02() * vertex.x() + matrix.m12() * vertex.y() + matrix.m22() * vertex.z() + matrix.m32();
            minX = Math.min(minX, x); minY = Math.min(minY, y); minZ = Math.min(minZ, z);
            maxX = Math.max(maxX, x); maxY = Math.max(maxY, y); maxZ = Math.max(maxZ, z);
            found = true;
        }
        return found ? new AABB(minX, minY, minZ, maxX, maxY, maxZ) : emptyBounds();
    }

    public static void reloadAll(ResourceManager resourceManager) {
        applyReload(prepareReload(resourceManager), resourceManager);
    }

    /** CPU-only preparation. Never touches a live model or the render backend. */
    public static PreparedReload prepareReload(ResourceManager resourceManager) {
        return prepareReload(resourceManager, List.of());
    }

    /** Includes registered machines whose world/item renderer has not been used yet. */
    public static PreparedReload prepareReload(ResourceManager resourceManager,
            Iterable<ResourceLocation> additionalModels) {
        List<LegacyWavefrontModel> models;
        synchronized (ALL_MODELS) {
            models = new ArrayList<>(ALL_MODELS);
        }
        Set<ResourceLocation> locations = new LinkedHashSet<>();
        for (ResourceLocation location : additionalModels) locations.add(location);
        for (LegacyWavefrontModel model : models) locations.add(model.modelLocation);
        Map<ResourceLocation, PreparedModel> prepared = new LinkedHashMap<>();
        for (ResourceLocation location : locations) {
            prepared.put(location, prepareModel(resourceManager, location));
        }
        return new PreparedReload(Map.copyOf(prepared));
    }

    static PreparedReload prepareSingleModel(ResourceManager resourceManager, ResourceLocation location) {
        return new PreparedReload(Map.of(location, prepareModel(resourceManager, location)));
    }

    private static PreparedModel prepareModel(ResourceManager resourceManager, ResourceLocation location) {
        try (InputStream stream = resourceManager.open(location)) {
            List<Group> groups = parseGroups(stream);
            // Prepare every shared group before publication; no lazy writes into shared geometry on workers.
            for (Group group : groups) group.ensurePrepared();
            PreparedBatch batch = PreparedBatch.from(groups, stableBatchKey(location, "ALL", List.of(), groups));
            CACHE_METRICS.recordAllPreparedBatchBuild();
            return new PreparedModel(List.copyOf(groups), batch, null);
        } catch (IOException | RuntimeException exception) {
            return new PreparedModel(List.of(), null, exception);
        }
    }

    static Set<ResourceLocation> registeredTextures() {
        Set<ResourceLocation> textures = new LinkedHashSet<>();
        synchronized (ALL_MODELS) {
            for (LegacyWavefrontModel model : ALL_MODELS) textures.add(model.textureLocation);
        }
        return textures;
    }

    private static PreparedModel preparedModel(ResourceLocation location) {
        return reloadModels.get(location);
    }

    /** Render-thread commit: invalidate GPU/selection handles, then publish the prepared CPU data. */
    public static void applyReload(PreparedReload prepared, ResourceManager resourceManager) {
        LegacyTexturedRenderMode.clearCachedRenderTypes();
        GUI_VERTEX_CACHE.remove();
        ITEM_VERTEX_CACHE.remove();
        synchronized (TRANSIENT_QUAD_CACHE) {
            TRANSIENT_QUAD_CACHE.clear();
        }
        RENDER_BACKEND.clear(RenderBackendClearReason.RESOURCE_RELOAD);
        reloadModels = prepared.models;
        List<LegacyWavefrontModel> models;
        synchronized (ALL_MODELS) {
            models = new ArrayList<>(ALL_MODELS);
        }
        for (LegacyWavefrontModel model : models) {
            PreparedModel data = prepared.models.get(model.modelLocation);
            if (data == null) {
                // A renderer registered after the prepare snapshot still loads before reload completes.
                model.reload(resourceManager);
            } else {
                model.installPrepared(data);
            }
        }
    }

    public static final class PreparedReload {
        private final Map<ResourceLocation, PreparedModel> models;

        private PreparedReload(Map<ResourceLocation, PreparedModel> models) {
            this.models = models;
        }
    }

    private record PreparedModel(List<Group> groups, PreparedBatch batch, Exception failure) { }

    private synchronized void installPrepared(PreparedModel data) {
        destroy();
        loaded = true;
        if (data.failure() != null) {
            failed = true;
            HbmNtm.LOGGER.warn("Unable to load legacy OBJ model {}", modelLocation, data.failure());
            return;
        }
        for (Group group : data.groups()) registerGroup(group);
        allPreparedBatch = data.batch();
        if (vboRequested && allPreparedBatch == null) prepareStaticGeometry();
    }

    private static void renderPreparedBatch(PreparedBatch batch, ResourceLocation textureLocation, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay, int red, int green, int blue, int alpha,
            boolean legacyShadow, boolean smoothing, LegacyTexturedRenderMode renderMode, UvTransform uvTransform) {
        if (batch == null || batch.empty()) {
            return;
        }
        if (HbmRenderFrameFlags.usesEntityBuffer()) {
            // The shader pack owns the entity pass. Keep its buffer, draw order and vertex format.
            CPU_BACKEND.renderTextured(batch, textureLocation, poseStack, buffer, packedLight, packedOverlay,
                    red, green, blue, alpha, legacyShadow, smoothing, renderMode, uvTransform);
            return;
        }
        collectPlumeMask(batch, poseStack, buffer, renderMode, textureLocation, null, uvTransform, alpha, true);
        RENDER_BACKEND.renderTextured(batch, textureLocation, poseStack, buffer, packedLight, packedOverlay,
                red, green, blue, alpha, legacyShadow, smoothing, renderMode, uvTransform);
    }

    private static int renderGroupClipped(Group group, ResourceLocation textureLocation, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay, int red, int green, int blue, int alpha,
            boolean legacyShadow, boolean smoothing, LegacyTexturedRenderMode renderMode, UvTransform uvTransform,
            double clipX, double clipY, double clipZ, double clipD) {
        int emittedVertices = 0;
        VertexConsumer quadConsumer = null;
        VertexConsumer triangleConsumer = null;
        PoseStack.Pose pose = poseStack.last();
        Matrix4f position = pose.pose();
        Matrix3f normal = pose.normal();
        LegacyTexturedRenderMode alphaMode = renderModeForPose(renderMode, position).withAlpha(alpha);
        for (Face face : group.faces()) {
            Face clipped = clipFace(face, clipX, clipY, clipZ, clipD);
            if (clipped != null) {
                int vertexCount = clipped.vertices().size();
                if (vertexCount == 3) {
                    triangleConsumer = buffer.getBuffer(alphaMode.renderType(textureLocation, VertexFormat.Mode.TRIANGLES));
                    emitFace(clipped, triangleConsumer, triangleConsumer, position, normal, packedLight, packedOverlay,
                            red, green, blue, alpha, legacyShadow, smoothing, uvTransform);
                } else if (vertexCount == 4) {
                    quadConsumer = buffer.getBuffer(alphaMode.renderType(textureLocation, VertexFormat.Mode.QUADS));
                    emitFace(clipped, quadConsumer, quadConsumer, position, normal, packedLight, packedOverlay,
                            red, green, blue, alpha, legacyShadow, smoothing, uvTransform);
                } else {
                    triangleConsumer = buffer.getBuffer(alphaMode.renderType(textureLocation, VertexFormat.Mode.TRIANGLES));
                    emitFace(clipped, triangleConsumer, triangleConsumer, position, normal, packedLight, packedOverlay,
                            red, green, blue, alpha, legacyShadow, smoothing, uvTransform);
                }
                emittedVertices += emittedVertexCount(clipped);
            }
        }
        return emittedVertices;
    }

    private static void renderPreparedBatchWithSprite(PreparedBatch batch, TextureAtlasSprite sprite, PoseStack poseStack,
            MultiBufferSource buffer, int packedLight, int packedOverlay, int red, int green, int blue, int alpha,
            boolean legacyShadow, boolean partBrightness, LegacyTexturedRenderMode renderMode, UvTransform uvTransform) {
        if (batch == null || batch.empty()) {
            return;
        }
        if (buffer instanceof com.hbm.ntm.client.model.LegacyStaticQuadCollector collector) {
            emitPreparedVerticesWithSprite(batch.quadVertices(), sprite,
                    collector.sprite(sprite, VertexFormat.Mode.QUADS), poseStack.last().pose(),
                    poseStack.last().normal(), packedLight, packedOverlay, red, green, blue, alpha,
                    legacyShadow, partBrightness, uvTransform);
            emitPreparedVerticesWithSprite(batch.triangleVertices(), sprite,
                    collector.sprite(sprite, VertexFormat.Mode.TRIANGLES), poseStack.last().pose(),
                    poseStack.last().normal(), packedLight, packedOverlay, red, green, blue, alpha,
                    legacyShadow, partBrightness, uvTransform);
            return;
        }
        collectPlumeMask(batch, poseStack, buffer, renderMode, InventoryMenu.BLOCK_ATLAS, sprite, uvTransform, alpha, true);
        RENDER_BACKEND.renderSprite(batch, sprite, poseStack, buffer, packedLight, packedOverlay,
                red, green, blue, alpha, legacyShadow, partBrightness, renderMode, uvTransform);
    }

    private static int renderGroupUntexturedClipped(Group group, PoseStack poseStack, MultiBufferSource buffer,
            int red, int green, int blue, int alpha, LegacyTexturedRenderMode renderMode,
            double clipX, double clipY, double clipZ, double clipD) {
        int emittedVertices = 0;
        VertexConsumer quadConsumer = null;
        VertexConsumer triangleConsumer = null;
        PoseStack.Pose pose = poseStack.last();
        Matrix4f position = pose.pose();
        LegacyTexturedRenderMode resolvedRenderMode = renderModeForPose(renderMode, position);
        for (Face face : group.faces()) {
            Face clipped = clipFace(face, clipX, clipY, clipZ, clipD);
            if (clipped == null) {
                continue;
            }
            int vertexCount = clipped.vertices().size();
            if (vertexCount == 4) {
                quadConsumer = buffer.getBuffer(
                        LegacyUntexturedQuadRenderer.type(resolvedRenderMode, alpha, VertexFormat.Mode.QUADS));
                emitFaceUntextured(clipped, quadConsumer, triangleConsumer, position, red, green, blue, alpha);
            } else {
                triangleConsumer = buffer.getBuffer(
                        LegacyUntexturedQuadRenderer.type(resolvedRenderMode, alpha, VertexFormat.Mode.TRIANGLES));
                emitFaceUntextured(clipped, quadConsumer, triangleConsumer, position, red, green, blue, alpha);
            }
            emittedVertices += emittedVertexCount(clipped);
        }
        return emittedVertices;
    }

    private static void renderPreparedBatchUntextured(PreparedBatch batch, PoseStack poseStack, MultiBufferSource buffer,
            int red, int green, int blue, int alpha, LegacyTexturedRenderMode renderMode) {
        if (batch == null || batch.empty()) {
            return;
        }
        collectPlumeMask(batch, poseStack, buffer, renderMode, null, null, UvTransform.DEFAULT, alpha, true);
        RENDER_BACKEND.renderUntextured(batch, poseStack, buffer, red, green, blue, alpha, renderMode);
    }

    private static boolean collectsPlumeMask(MultiBufferSource buffer, LegacyTexturedRenderMode mode) {
        // A shader pack can wrap the world source per block entity. Use the machine scope
        // in that case. Neither the wrapper nor the host's consumer escapes this call.
        return PlumeOcclusion.accepts(mode)
                && (HbmRenderFrameFlags.canDefer(buffer) || HbmRenderFrameCulling.currentMachineRendererSubmissionScope() != null)
                && !(buffer instanceof com.hbm.ntm.client.model.LegacyStaticQuadCollector)
                && !LegacyItemRenderContext.isActive() && !LegacyModelViewRenderContext.isActive();
    }

    private static void collectPlumeQuad(UntexturedVertexColorTransientQuad quad, PoseStack pose,
            MultiBufferSource buffer, LegacyTexturedRenderMode mode, boolean doubleSided) {
        if (!collectsPlumeMask(buffer, mode)) return;
        // Opposite windings describe one surface. Mask both sides with a single unculled quad.
        if (doubleSided && (mode == LegacyTexturedRenderMode.TRANSLUCENT_CULL_DEPTH_WRITE
                || mode == LegacyTexturedRenderMode.TRANSLUCENT_REVERSED_CULL_DEPTH_WRITE)) {
            mode = LegacyTexturedRenderMode.TRANSLUCENT_DEPTH_WRITE;
        }
        emitColoredQuad(PlumeOcclusion.mask(null, mode, VertexFormat.Mode.QUADS), pose.last().pose(), quad);
    }

    /** Observe a source submission once, before sorting, dynamic UV deferral or a backend retry. */
    private static void collectPlumeMask(PreparedBatch batch, PoseStack poseStack, MultiBufferSource buffer,
            LegacyTexturedRenderMode mode, ResourceLocation texture, TextureAtlasSprite sprite, UvTransform uv,
            int alpha, boolean modelFade) {
        if (!collectsPlumeMask(buffer, mode) || alpha <= 0 || batch.empty()) return;
        Matrix4f position = poseStack.last().pose();
        if (modelFade) {
            alpha = ExperimentalGpuPreparedRenderBackend.fadedAlpha(alpha, HbmRenderFrameCulling.currentStaticModelFade());
            if (alpha == 0) return;
        }
        if (!batch.geometryKey().intersectsPlume(position)) return;
        LegacyTexturedRenderMode resolved = renderModeForPose(mode, position);
        emitPlumeMask(batch.quadVertices(), VertexFormat.Mode.QUADS, position, resolved, texture, sprite, uv, alpha);
        emitPlumeMask(batch.triangleVertices(), VertexFormat.Mode.TRIANGLES, position, resolved, texture, sprite, uv, alpha);
    }

    private static void emitPlumeMask(List<PreparedVertex> vertices, VertexFormat.Mode primitive,
            Matrix4f position, LegacyTexturedRenderMode mode, ResourceLocation texture, TextureAtlasSprite sprite,
            UvTransform transform, int alpha) {
        if (vertices.isEmpty()) return;
        VertexConsumer mask = PlumeOcclusion.mask(texture, mode, primitive);
        // The world pass is render-thread only. Reuse a single point for its camera-space transform.
        Vector4f view = PLUME_MASK_POSITION;
        for (int i = 0; i < vertices.size(); i++) {
            PreparedVertex vertex = vertices.get(i);
            Vector3f point = vertex.position();
            view.set(point.x(), point.y(), point.z(), 1.0F).mul(position);
            mask.vertex(view.x(), view.y(), view.z()).color(255, 255, 255, alpha);
            if (texture != null) {
                float u = transformU(vertex.uv(), vertex.averageUv(), transform);
                float v = transformV(vertex.uv(), vertex.averageUv(), transform);
                if (sprite != null) {
                    u = sprite.getU(u * 16.0D);
                    v = sprite.getV(v * 16.0D);
                }
                mask.uv(u, v);
            }
            mask.endVertex();
        }
    }

    private static void emitPreparedVertices(List<PreparedVertex> vertices, VertexConsumer consumer, Matrix4f position,
            Matrix3f normal, int packedLight, int packedOverlay, int red, int green, int blue, int alpha,
            boolean legacyShadow, boolean smoothing, UvTransform uvTransform) {
        Vector4f positionScratch = new Vector4f();
        Vector3f normalScratch = new Vector3f();
        for (PreparedVertex vertex : vertices) {
            emitPreparedVertex(vertex, consumer, position, normal, packedLight, packedOverlay,
                    red, green, blue, alpha, legacyShadow, smoothing, uvTransform, positionScratch, normalScratch);
        }
    }

    private static final int GUI_BULK_VERTEX_LIMIT = 4096;
    private static final ThreadLocal<ByteBuffer> GUI_BULK_BYTES = ThreadLocal.withInitial(
            () -> ByteBuffer.allocateDirect(GUI_BULK_VERTEX_LIMIT * 36).order(ByteOrder.nativeOrder()));
    private static final int GUI_VERTEX_CACHE_BYTE_LIMIT = 64 * 1024 * 1024;
    private static final int GUI_VERTEX_CACHE_ENTRY_LIMIT = 1024;
    private static final ThreadLocal<GuiVertexCache> GUI_VERTEX_CACHE = ThreadLocal.withInitial(GuiVertexCache::new);
    // Keep stationary hand/item poses out of the GUI budget. Animated inputs only
    // retain bounded pending keys until an entire exact state is observed again.
    private static final ThreadLocal<GuiVertexCache> ITEM_VERTEX_CACHE = ThreadLocal.withInitial(
            () -> new GuiVertexCache(16 * 1024 * 1024, 256));
    private static final GuiBufferedMeshCache GUI_BUFFERED_MESH_CACHE = new GuiBufferedMeshCache();

    private static boolean guiBufferedMeshesAllowed() {
        return RenderSystem.isOnRenderThread() && HbmClientConfig.safeObjStaticBatching()
                && !HbmShaderCompatibilityDetector.isExternalShaderActive()
                && !HbmShaderCompatibilityDetector.isRenderingShadowPass();
    }

    private static RenderType bufferedTexturedRenderType(LegacyTexturedRenderMode mode,
            ResourceLocation texture, VertexFormat.Mode primitive, MultiBufferSource buffer) {
        RenderType original = mode.renderType(texture, primitive);
        if (!LegacyItemRenderContext.isGui() || mode.translucent()
                || buffer.getClass() != MultiBufferSource.BufferSource.class || !guiBufferedMeshesAllowed()
                || (primitive != VertexFormat.Mode.QUADS && primitive != VertexFormat.Mode.TRIANGLES)) {
            return original;
        }
        return GUI_BUFFERED_MESH_CACHE.types.computeIfAbsent(original, GuiBufferedRenderType::new);
    }

    private static VertexConsumer bufferedTexturedConsumer(LegacyTexturedRenderMode mode,
            ResourceLocation texture, VertexFormat.Mode primitive, MultiBufferSource buffer) {
        RenderType type = bufferedTexturedRenderType(mode, texture, primitive, buffer);
        VertexConsumer consumer = buffer.getBuffer(type);
        if (type instanceof GuiBufferedRenderType gui && consumer.getClass() == BufferBuilder.class) {
            GUI_BUFFERED_MESH_CACHE.beginEmission((BufferBuilder) consumer, gui.original);
        }
        return consumer;
    }

    private static boolean guiTriangleConsolidationAllowed(LegacyTexturedRenderMode mode, MultiBufferSource buffer) {
        return LegacyItemRenderContext.isGui() && buffer.getClass() == MultiBufferSource.BufferSource.class
                && (mode == LegacyTexturedRenderMode.CUTOUT_NO_CULL
                        || mode == LegacyTexturedRenderMode.CUTOUT_DOUBLE_SIDED
                        || mode == LegacyTexturedRenderMode.CUTOUT_CULL
                        || mode == LegacyTexturedRenderMode.CUTOUT_REVERSED_CULL)
                && !HbmRenderFrameCulling.inMachineRendererScope() && guiBufferedMeshesAllowed()
                && HbmIrisExtendedShaderAccess.supportsTriangleBatchConsolidation(
                        GameRenderer.getRendertypeEntityCutoutShader());
    }

    /** Identity denotes one private, immutable packed byte array; it never retains that array. */
    private static final class GuiPackedVertexToken {
        private final int byteCount;

        private GuiPackedVertexToken(int byteCount) {
            this.byteCount = byteCount;
        }
    }

    private record GuiBatchProof(List<GuiPackedVertexToken> segments, int byteCount) { }

    private static final class GuiEmissionLedger {
        private final RenderType type;
        private final List<GuiPackedVertexToken> segments = new ArrayList<>();
        private int byteCount;
        private boolean complete;

        private GuiEmissionLedger(RenderType type, boolean startsEmpty) {
            this.type = type;
            this.complete = startsEmpty;
        }

        private void append(GuiPackedVertexToken token) {
            if (!complete) return;
            if (token == null || segments.size() >= 1024 || token.byteCount > GuiBufferedMeshCache.BYTE_LIMIT - byteCount) {
                complete = false;
                segments.clear();
                return;
            }
            segments.add(token);
            byteCount += token.byteCount;
        }

        private GuiBatchProof proof(RenderType original, BufferBuilder.DrawState state) {
            return complete && type == original && !segments.isEmpty()
                    && state.format() == DefaultVertexFormat.NEW_ENTITY
                    && state.vertexBufferSize() == byteCount
                    ? new GuiBatchProof(List.copyOf(segments), byteCount) : null;
        }
    }

    /** Draw at the caller's normal flush, after all of this material's vertices have been appended. */
    private static final class GuiBufferedRenderType extends RenderType {
        private final RenderType original;

        private GuiBufferedRenderType(RenderType original) {
            super("hbm_gui_buffered_" + original, original.format(), original.mode(), original.bufferSize(),
                    original.affectsCrumbling(), false, original::setupRenderState, original::clearRenderState);
            this.original = original;
        }

        @Override
        public void end(BufferBuilder builder, VertexSorting sorting) {
            GuiEmissionLedger emission = GUI_BUFFERED_MESH_CACHE.emissions.remove(builder);
            if (builder.getClass() != BufferBuilder.class || !guiBufferedMeshesAllowed()
                    || GUI_BUFFERED_MESH_CACHE.disabled) {
                original.end(builder, sorting);
                return;
            }
            if (!builder.building()) return;
            BufferBuilder.RenderedBuffer rendered = builder.end();
            GuiBufferedMeshCache cache = GUI_BUFFERED_MESH_CACHE;
            boolean timed = HbmClientConfig.renderBackendDiagnostics();
            long started = timed ? System.nanoTime() : 0L;
            GuiGpuTimingQuery query = timed ? cache.beginGpuTiming() : null;
            try {
                setupRenderState();
                try {
                    cache.draw(original, rendered,
                            emission == null ? null : emission.proof(original, rendered.drawState()));
                } finally {
                    clearRenderState();
                }
            } finally {
                if (timed) {
                    cache.endGpuTiming(query);
                    cache.submitNanos += System.nanoTime() - started;
                    cache.timedSubmits++;
                }
            }
        }
    }

    private record GuiGpuTimingQuery(int start, int end) { }

    private record GuiBufferedMeshKey(RenderType type, BufferBuilder.DrawState state,
            long first, long middle, long last, GuiBatchProof proof) {
        private static GuiBufferedMeshKey of(RenderType type, BufferBuilder.RenderedBuffer rendered) {
            return of(type, rendered, null);
        }

        private static GuiBufferedMeshKey of(RenderType type, BufferBuilder.RenderedBuffer rendered, GuiBatchProof proof) {
            ByteBuffer bytes = rendered.vertexBuffer();
            int size = bytes.remaining();
            // These samples only select a bucket. Reuse requires complete immutable-segment
            // provenance or a full byte comparison, never equality of these samples alone.
            return new GuiBufferedMeshKey(type, rendered.drawState(), bytes.getLong(0),
                    bytes.getLong(size / 2 - 4), bytes.getLong(size - 8), proof);
        }
    }

    private static final class GuiBufferedMeshEntry {
        private ByteBuffer bytes;
        private GpuMesh mesh;

        private void remember(ByteBuffer source) {
            bytes = MemoryUtil.memAlloc(source.remaining()).order(ByteOrder.nativeOrder());
            bytes.put(source.duplicate()).flip();
        }

        private boolean matches(ByteBuffer source) {
            return bytes.mismatch(source) == -1;
        }
    }

    private static final class GuiBufferedMeshCache {
        private static final int BYTE_LIMIT = 64 * 1024 * 1024;
        private static final int ENTRY_LIMIT = 512;
        private final Map<RenderType, RenderType> types = new java.util.IdentityHashMap<>();
        private final Map<GuiBufferedMeshKey, GuiBufferedMeshEntry> entries =
                new LinkedHashMap<>(64, 0.75F, true);
        private final Map<BufferBuilder, GuiEmissionLedger> emissions = new java.util.IdentityHashMap<>();
        private int byteCount;
        private boolean disabled;
        private long draws;
        private long uploads;
        private long provenComparisons;
        private long byteComparisons;
        private long byteComparisonNanos;
        private long copyNanos;
        private long submitNanos;
        private long timedSubmits;
        private long gpuNanos;
        private long gpuSamples;
        private int timingQueries;
        private boolean timingUnavailable;
        private final ArrayDeque<GuiGpuTimingQuery> pendingTimings = new ArrayDeque<>();
        private final ArrayDeque<GuiGpuTimingQuery> freeTimings = new ArrayDeque<>();
        private BufferBuilder replayBuilder;

        private GuiGpuTimingQuery beginGpuTiming() {
            // Scramble the sample phase so a fixed draws-per-frame count cannot repeatedly
            // sample only the same small mesh (e.g. gcd(32, 276) would miss three quarters).
            long sample = timedSubmits * 0x9E3779B97F4A7C15L;
            sample ^= sample >>> 32;
            if (timingUnavailable || (sample & 31L) != 0L) return null;
            GLCapabilities capabilities = GL.getCapabilities();
            if (!capabilities.OpenGL33 && !capabilities.GL_ARB_timer_query) {
                timingUnavailable = true;
                return null;
            }
            GuiGpuTimingQuery query = null;
            try {
                while (!pendingTimings.isEmpty()
                        && GL15.glGetQueryObjecti(pendingTimings.peekFirst().end(), GL15.GL_QUERY_RESULT_AVAILABLE) != 0) {
                    GuiGpuTimingQuery completed = pendingTimings.peekFirst();
                    long start = ARBTimerQuery.glGetQueryObjectui64(completed.start(), GL15.GL_QUERY_RESULT);
                    long end = ARBTimerQuery.glGetQueryObjectui64(completed.end(), GL15.GL_QUERY_RESULT);
                    pendingTimings.removeFirst();
                    if (end >= start) {
                        gpuNanos += end - start;
                        gpuSamples++;
                    }
                    freeTimings.addLast(completed);
                }
                query = freeTimings.pollFirst();
                if (query == null) {
                    if (timingQueries >= 16) return null;
                    int[] ids = new int[2];
                    GL15.glGenQueries(ids);
                    query = new GuiGpuTimingQuery(ids[0], ids[1]);
                    if (query.start() == 0 || query.end() == 0) {
                        throw new IllegalStateException("Cannot allocate GUI GPU timing queries");
                    }
                    timingQueries++;
                }
                ARBTimerQuery.glQueryCounter(query.start(), ARBTimerQuery.GL_TIMESTAMP);
                return query;
            } catch (RuntimeException failure) {
                if (query != null) freeTimings.addLast(query);
                timingUnavailable = true;
                HbmNtm.LOGGER.debug("GUI OBJ GPU timing unavailable", failure);
                return null;
            }
        }

        private void endGpuTiming(GuiGpuTimingQuery query) {
            if (query == null) return;
            try {
                ARBTimerQuery.glQueryCounter(query.end(), ARBTimerQuery.GL_TIMESTAMP);
                pendingTimings.addLast(query);
            } catch (RuntimeException failure) {
                freeTimings.addLast(query);
                timingUnavailable = true;
                HbmNtm.LOGGER.debug("GUI OBJ GPU timing submission unavailable", failure);
            }
        }

        private void beginEmission(BufferBuilder builder, RenderType type) {
            GuiEmissionLedger current = emissions.get(builder);
            if (current == null || builder.isCurrentBatchEmpty()) {
                if (emissions.size() >= 64) emissions.clear();
                emissions.put(builder, new GuiEmissionLedger(type, builder.isCurrentBatchEmpty()));
            } else if (current.type != type) {
                current.complete = false;
                current.segments.clear();
            }
        }

        private void recordEmission(BufferBuilder builder, GuiPackedVertexToken token) {
            GuiEmissionLedger current = emissions.get(builder);
            if (current != null) current.append(token);
        }

        private boolean matches(GuiBufferedMeshEntry entry, BufferBuilder.RenderedBuffer rendered, GuiBatchProof proof) {
            if (proof != null) {
                // The map key has already compared every segment's identity and order. Each token
                // was registered only after its immutable bytes were successfully appended.
                provenComparisons++;
                return true;
            }
            byteComparisons++;
            long start = System.nanoTime();
            boolean matches = entry.matches(rendered.vertexBuffer());
            byteComparisonNanos += System.nanoTime() - start;
            return matches;
        }

        private void draw(RenderType type, BufferBuilder.RenderedBuffer rendered, GuiBatchProof proof) {
            BufferBuilder.DrawState state = rendered.drawState();
            if (rendered.isEmpty() || !state.sequentialIndex() || state.indexOnly()
                    || state.format() != DefaultVertexFormat.NEW_ENTITY || state.vertexBufferSize() > BYTE_LIMIT) {
                BufferUploader.drawWithShader(rendered);
                return;
            }
            GuiBufferedMeshKey key = GuiBufferedMeshKey.of(type, rendered, proof);
            GuiBufferedMeshEntry entry = entries.get(key);
            if (entry != null && entry.bytes != null && !matches(entry, rendered, proof)) {
                entries.remove(key);
                remove(entry);
                entry = null;
            }
            if (entry == null) {
                int size = state.vertexBufferSize();
                while (!entries.isEmpty() && (entries.size() >= ENTRY_LIMIT || byteCount + size > BYTE_LIMIT)) {
                    var iterator = entries.entrySet().iterator();
                    GuiBufferedMeshEntry oldest = iterator.next().getValue();
                    iterator.remove();
                    remove(oldest);
                }
                entry = new GuiBufferedMeshEntry();
                entries.put(key, entry);
                BufferUploader.drawWithShader(rendered);
                return;
            }
            if (entry.bytes == null) {
                int size = state.vertexBufferSize();
                // The current entry has just become MRU; older pending/static entries go first.
                while (byteCount + size > BYTE_LIMIT) {
                    var iterator = entries.entrySet().iterator();
                    GuiBufferedMeshEntry oldest = iterator.next().getValue();
                    iterator.remove();
                    remove(oldest);
                }
                entry.remember(rendered.vertexBuffer());
                byteCount += size;
                BufferUploader.drawWithShader(rendered);
                return;
            }
            if (entry.mesh == null) {
                try {
                    entry.mesh = ExperimentalGpuPreparedRenderBackend.uploadVertexBuffer(rendered,
                            entry.bytes.remaining(), "caller-flushed GUI mesh",
                            HbmIrisExtendedShaderAccess.supportsIndexedQuadVertexReuse(RenderSystem.getShader()));
                    uploads++;
                } catch (RuntimeException failure) {
                    // The shared upload helper has released rendered, so rebuild only this failed batch.
                    disabled = true;
                    HbmNtm.LOGGER.error("Legacy OBJ GUI buffered upload failed; using caller buffer", failure);
                    replay(state, entry.bytes);
                    return;
                }
            } else {
                if (entry.mesh.indexBufferId() != 0
                        && !HbmIrisExtendedShaderAccess.supportsIndexedQuadVertexReuse(RenderSystem.getShader())) {
                    BufferUploader.drawWithShader(rendered);
                    return;
                }
                rendered.release();
            }
            // Match BufferUploader's end-of-batch binding contract: leave the draw buffer bound.
            // VertexBuffer.bind invalidates its immediate-buffer cache, so the next ordinary
            // caller flush rebinds correctly. No per-draw glGet/restore round trip is needed.
            entry.mesh.vertexBuffer().bind();
            entry.mesh.vertexBuffer().drawWithShader(RenderSystem.getModelViewMatrix(),
                    RenderSystem.getProjectionMatrix(), RenderSystem.getShader());
            draws++;
        }

        private void replay(BufferBuilder.DrawState state, ByteBuffer bytes) {
            if (replayBuilder == null) replayBuilder = new BufferBuilder(256);
            replayBuilder.begin(state.mode(), state.format());
            replayBuilder.putBulkData(bytes.duplicate());
            BufferUploader.drawWithShader(replayBuilder.end());
        }

        private void remove(GuiBufferedMeshEntry entry) {
            ExperimentalGpuPreparedRenderBackend.safeClose(entry.mesh, "evicted caller-flushed GUI mesh");
            if (entry.bytes != null) {
                byteCount -= entry.bytes.remaining();
                MemoryUtil.memFree((Buffer) entry.bytes);
                entry.bytes = null;
            }
        }

        private void clear() {
            for (GuiBufferedMeshEntry entry : entries.values()) {
                remove(entry);
            }
            entries.clear();
            emissions.clear();
            types.clear();
            byteCount = 0;
            disabled = false;
            draws = 0;
            uploads = 0;
            provenComparisons = 0;
            byteComparisons = 0;
            byteComparisonNanos = 0;
            copyNanos = 0;
            submitNanos = 0;
            timedSubmits = 0;
            gpuNanos = 0;
            gpuSamples = 0;
            pendingTimings.addAll(freeTimings);
            freeTimings.clear();
            while (!pendingTimings.isEmpty()) {
                GuiGpuTimingQuery query = pendingTimings.removeFirst();
                GlObjectDeleteGuard.restoreStep(null, () -> GL15.glDeleteQueries(query.start()));
                GlObjectDeleteGuard.restoreStep(null, () -> GL15.glDeleteQueries(query.end()));
            }
            timingQueries = 0;
            timingUnavailable = false;
        }
    }

    /** Uses vanilla attributes/uniforms with the library's exact-corner indexing algorithm. */
    private static final class IndexedItemVertexBuffer extends VertexBuffer {
        private int itemIndexBufferId;
        private int itemIndexCount;
        private int uniqueVertices;
        private int indexType;
        private long uploadedByteSize;

        private IndexedItemVertexBuffer() {
            super(Usage.STATIC);
        }

        // The GUI builder belongs to the caller. A rigid item owns its upload
        // builder and can reuse it to set up the VAO without uploading the full mesh.
        private void uploadIndexed(BufferBuilder.RenderedBuffer rendered, BufferBuilder rigidBuilder) {
            ByteBuffer corners = null;
            boolean handedOff = false;
            try {
                BufferBuilder.DrawState state = rendered.drawState();
                corners = MemoryUtil.memAlloc(state.vertexBufferSize()).order(ByteOrder.nativeOrder());
                corners.put(rendered.vertexBuffer()).flip();
                int stride = state.format().getVertexSize();
                try (IndexedInstancedGeometry geometry = IndexedInstancedGeometry.compact(corners,
                        state.mode() == VertexFormat.Mode.QUADS, stride, rigidBuilder != null)) {
                    ByteBuffer vertices = geometry.vertexBytes();
                    ByteBuffer indices = geometry.indexBytes();
                    long indexedSize = (long) vertices.remaining() + indices.remaining();
                    uploadedByteSize = state.vertexBufferSize();
                    handedOff = true;
                    if (indexedSize >= uploadedByteSize) {
                        super.upload(rendered);
                        return;
                    }
                    if (rigidBuilder == null) {
                        super.upload(rendered);
                    } else {
                        rendered.release();
                        // Only initialize vanilla's vertex format. No large unused
                        // sequential index buffer or intermediate full-size GPU copy.
                        rigidBuilder.begin(state.mode(), state.format());
                        super.upload(rigidBuilder.end());
                    }
                    itemIndexBufferId = GL15.glGenBuffers();
                    if (itemIndexBufferId == 0) throw new IllegalStateException("Cannot allocate item OBJ index buffer");
                    GL15.glBufferData(GL15.GL_ARRAY_BUFFER, vertices, GL15.GL_STATIC_DRAW);
                    GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, itemIndexBufferId);
                    GL15.glBufferData(GL15.GL_ELEMENT_ARRAY_BUFFER, indices, GL15.GL_STATIC_DRAW);
                    uniqueVertices = vertices.remaining() / stride;
                    itemIndexCount = state.indexCount();
                    indexType = indices.remaining() == (long) itemIndexCount * Short.BYTES
                            ? GL11.GL_UNSIGNED_SHORT : GL11.GL_UNSIGNED_INT;
                    uploadedByteSize = indexedSize;
                }
            } finally {
                if (corners != null) MemoryUtil.memFree((Buffer) corners);
                if (!handedOff) rendered.release();
            }
        }

        @Override
        public void draw() {
            if (itemIndexBufferId == 0) {
                super.draw();
            } else {
                RenderSystem.drawElements(GL11.GL_TRIANGLES, itemIndexCount, indexType);
            }
        }

        @Override
        public void close() {
            try {
                super.close();
            } finally {
                if (itemIndexBufferId != 0) {
                    GL15.glDeleteBuffers(itemIndexBufferId);
                    itemIndexBufferId = 0;
                }
            }
        }
    }

    /** Only called with this library's NEW_ENTITY textured RenderTypes and a caller-owned buffer. */
    private static void emitTexturedPreparedVertices(List<PreparedVertex> vertices, VertexConsumer consumer,
            Matrix4f position, Matrix3f normal, int packedLight, int packedOverlay,
            int red, int green, int blue, int alpha, boolean legacyShadow, boolean smoothing, UvTransform uvTransform) {
        if (LegacyFixedFunctionLighting.isActive()) {
            normal = LegacyFixedFunctionLighting.rescaledNormal(position);
            // Light before packing signed-byte normals; source normals may exceed unit length.
            emitPreparedVertices(vertices, consumer, position, normal, packedLight, packedOverlay,
                    red, green, blue, alpha, legacyShadow, smoothing, uvTransform);
            return;
        }
        if (consumer.getClass() == BufferBuilder.class
                && !HbmShaderCompatibilityDetector.isExternalShaderActive()
                && !HbmShaderCompatibilityDetector.isRenderingShadowPass()) {
            if (LegacyItemRenderContext.isGui()) {
                emitGuiPreparedVertices(vertices, (BufferBuilder) consumer, position, normal, packedLight, packedOverlay,
                        red, green, blue, alpha, legacyShadow, smoothing, uvTransform);
            } else if (LegacyItemRenderContext.isActive()) {
                emitCachedPreparedVertices(vertices, (BufferBuilder) consumer, position, normal, packedLight, packedOverlay,
                        red, green, blue, alpha, legacyShadow, smoothing, uvTransform, ITEM_VERTEX_CACHE.get());
            } else {
                emitPreparedVerticesBulk(vertices, (BufferBuilder) consumer, position, normal, packedLight, packedOverlay,
                        red, green, blue, alpha, legacyShadow, smoothing, uvTransform);
            }
        } else {
            emitPreparedVertices(vertices, consumer, position, normal, packedLight, packedOverlay,
                    red, green, blue, alpha, legacyShadow, smoothing, uvTransform);
        }
    }

    private static void emitGuiPreparedVertices(List<PreparedVertex> vertices, BufferBuilder builder,
            Matrix4f position, Matrix3f normal, int packedLight, int packedOverlay,
            int red, int green, int blue, int alpha, boolean legacyShadow, boolean smoothing, UvTransform uvTransform) {
        emitCachedPreparedVertices(vertices, builder, position, normal, packedLight, packedOverlay,
                red, green, blue, alpha, legacyShadow, smoothing, uvTransform, GUI_VERTEX_CACHE.get());
    }

    private static void emitCachedPreparedVertices(List<PreparedVertex> vertices, BufferBuilder builder,
            Matrix4f position, Matrix3f normal, int packedLight, int packedOverlay,
            int red, int green, int blue, int alpha, boolean legacyShadow, boolean smoothing, UvTransform uvTransform,
            GuiVertexCache cache) {
        if (vertices.isEmpty()) {
            return;
        }
        if (vertices.size() > cache.byteLimit / 36 || !position.isFinite() || !normal.isFinite()) {
            emitPreparedVerticesBulk(vertices, builder, position, normal, packedLight, packedOverlay,
                    red, green, blue, alpha, legacyShadow, smoothing, uvTransform);
            return;
        }
        GuiVertexKey key = new GuiVertexKey(vertices, position, normal, position.properties(), packedLight, packedOverlay,
                red, green, blue, alpha, legacyShadow, smoothing, uvTransform);
        GuiVertexEntry entry = cache.entries.get(key);
        if (entry == null) {
            // Remember a first observation without retaining packed geometry.
            // Continuously changing poses (e.g. the spinning FireExt icon) never
            // need a large allocation unless the exact input actually repeats.
            cache.entries.put(key.snapshot(), new GuiVertexEntry());
            cache.trim(0);
            emitPreparedVerticesBulk(vertices, builder, position, normal, packedLight, packedOverlay,
                    red, green, blue, alpha, legacyShadow, smoothing, uvTransform);
            return;
        }
        if (entry.bytes == null) {
            int byteCount = vertices.size() * 36;
            cache.trim(byteCount);
            ByteBuffer bytes = ByteBuffer.allocate(byteCount).order(ByteOrder.nativeOrder());
            Vector4f positionScratch = new Vector4f();
            Vector3f normalScratch = new Vector3f();
            for (PreparedVertex vertex : vertices) {
                putPreparedVertexBytes(bytes, vertex, position, normal, packedLight, packedOverlay,
                        red, green, blue, alpha, legacyShadow, smoothing, uvTransform, positionScratch, normalScratch);
            }
            bytes.flip();
            entry.bytes = bytes;
            entry.token = new GuiPackedVertexToken(byteCount);
            cache.byteCount += byteCount;
        }
        entry.bytes.rewind();
        boolean timedCopy = HbmClientConfig.renderBackendDiagnostics()
                && GUI_BUFFERED_MESH_CACHE.emissions.containsKey(builder);
        long copyStarted = timedCopy ? System.nanoTime() : 0L;
        builder.putBulkData(entry.bytes);
        if (timedCopy) GUI_BUFFERED_MESH_CACHE.copyNanos += System.nanoTime() - copyStarted;
        GUI_BUFFERED_MESH_CACHE.recordEmission(builder, entry.token);
    }

    private static final class GuiVertexEntry {
        private ByteBuffer bytes;
        private GuiPackedVertexToken token;
    }

    private static final class GuiVertexCache {
        private final Map<GuiVertexKey, GuiVertexEntry> entries = new LinkedHashMap<>(64, 0.75F, true);
        private final Map<List<PreparedVertex>, List<PreparedVertex>> triangleExpansions =
                new java.util.IdentityHashMap<>();
        private int expandedReferences;
        private final int byteLimit;
        private final int entryLimit;
        private int byteCount;

        private GuiVertexCache() {
            this(GUI_VERTEX_CACHE_BYTE_LIMIT, GUI_VERTEX_CACHE_ENTRY_LIMIT);
        }

        private GuiVertexCache(int byteLimit, int entryLimit) {
            this.byteLimit = byteLimit;
            this.entryLimit = entryLimit;
        }

        private List<PreparedVertex> triangles(List<PreparedVertex> quads) {
            List<PreparedVertex> cached = triangleExpansions.get(quads);
            if (cached != null) return cached;
            int count = Math.multiplyExact(quads.size() / 4, 6);
            List<PreparedVertex> triangles = new ArrayList<>(count);
            for (int first = 0; first + 3 < quads.size(); first += 4) {
                triangles.add(quads.get(first));
                triangles.add(quads.get(first + 1));
                triangles.add(quads.get(first + 2));
                triangles.add(quads.get(first + 2));
                triangles.add(quads.get(first + 3));
                triangles.add(quads.get(first));
            }
            triangles = List.copyOf(triangles);
            if (count <= 262144) {
                if (triangleExpansions.size() >= 512 || expandedReferences + count > 262144) {
                    triangleExpansions.clear();
                    expandedReferences = 0;
                }
                triangleExpansions.put(quads, triangles);
                expandedReferences += count;
            }
            return triangles;
        }

        private void trim(int incomingBytes) {
            while (entries.size() > entryLimit
                    || byteCount + incomingBytes > byteLimit) {
                var iterator = entries.entrySet().iterator();
                GuiVertexEntry evicted = iterator.next().getValue();
                if (evicted.bytes != null) {
                    byteCount -= evicted.bytes.capacity();
                }
                iterator.remove();
            }
        }
    }

    /** PreparedBatch owns immutable geometry; query matrices are copied only on insertion. */
    private record GuiVertexKey(List<PreparedVertex> vertices, Matrix4f position, Matrix3f normal,
            int positionProperties, int packedLight, int packedOverlay, int red, int green, int blue, int alpha,
            boolean legacyShadow, boolean smoothing, UvTransform uvTransform) {
        private GuiVertexKey snapshot() {
            return new GuiVertexKey(vertices, new Matrix4f(position), new Matrix3f(normal), positionProperties,
                    packedLight, packedOverlay, red, green, blue, alpha, legacyShadow, smoothing, uvTransform);
        }

        @Override
        public boolean equals(Object value) {
            return value instanceof GuiVertexKey other && vertices == other.vertices
                    && positionProperties == other.positionProperties
                    && position.equals(other.position) && normal.equals(other.normal)
                    && packedLight == other.packedLight && packedOverlay == other.packedOverlay
                    && red == other.red && green == other.green && blue == other.blue && alpha == other.alpha
                    && legacyShadow == other.legacyShadow && smoothing == other.smoothing
                    && uvTransform.equals(other.uvTransform);
        }

        @Override
        public int hashCode() {
            int result = System.identityHashCode(vertices);
            result = 31 * result + position.hashCode();
            result = 31 * result + normal.hashCode();
            result = 31 * result + positionProperties;
            result = 31 * result + packedLight;
            result = 31 * result + packedOverlay;
            result = 31 * result + red;
            result = 31 * result + green;
            result = 31 * result + blue;
            result = 31 * result + alpha;
            result = 31 * result + Boolean.hashCode(legacyShadow);
            result = 31 * result + Boolean.hashCode(smoothing);
            return 31 * result + uvTransform.hashCode();
        }
    }

    private static void emitPreparedVerticesBulk(List<PreparedVertex> vertices, BufferBuilder builder,
            Matrix4f position, Matrix3f normal, int packedLight, int packedOverlay,
            int red, int green, int blue, int alpha, boolean legacyShadow, boolean smoothing, UvTransform uvTransform) {
        ByteBuffer bytes = GUI_BULK_BYTES.get();
        bytes.clear();
        Vector4f positionScratch = new Vector4f();
        Vector3f normalScratch = new Vector3f();
        for (PreparedVertex vertex : vertices) {
            putPreparedVertexBytes(bytes, vertex, position, normal, packedLight, packedOverlay,
                    red, green, blue, alpha, legacyShadow, smoothing, uvTransform, positionScratch, normalScratch);
            if (!bytes.hasRemaining()) {
                bytes.flip();
                builder.putBulkData(bytes);
                bytes.clear();
            }
        }
        if (bytes.position() != 0) {
            bytes.flip();
            builder.putBulkData(bytes);
        }
    }

    private static void putPreparedVertexBytes(ByteBuffer bytes, PreparedVertex vertex, Matrix4f position,
            Matrix3f normal, int packedLight, int packedOverlay, int red, int green, int blue, int alpha,
            boolean legacyShadow, boolean smoothing, UvTransform uvTransform,
            Vector4f positionScratch, Vector3f normalScratch) {
        Vector3f vertexNormal = smoothing ? vertex.smoothNormal() : vertex.faceNormal();
        Vector3f point = vertex.position();
        positionScratch.set(point.x(), point.y(), point.z(), 1.0F).mul(position);
        normalScratch.set(vertexNormal).mul(normal);
        float shadow = legacyShadow ? legacyShadowFactor(normalScratch) : 1.0F;
        bytes.putFloat(positionScratch.x()).putFloat(positionScratch.y()).putFloat(positionScratch.z());
        bytes.put((byte) clampColor(red * shadow)).put((byte) clampColor(green * shadow))
                .put((byte) clampColor(blue * shadow)).put((byte) alpha);
        bytes.putFloat(transformU(vertex.uv(), vertex.averageUv(), uvTransform))
                .putFloat(transformV(vertex.uv(), vertex.averageUv(), uvTransform));
        bytes.putShort((short) packedOverlay).putShort((short) (packedOverlay >> 16));
        bytes.putShort((short) packedLight).putShort((short) (packedLight >> 16));
        bytes.put(com.mojang.blaze3d.vertex.BufferVertexConsumer.normalIntValue(normalScratch.x()))
                .put(com.mojang.blaze3d.vertex.BufferVertexConsumer.normalIntValue(normalScratch.y()))
                .put(com.mojang.blaze3d.vertex.BufferVertexConsumer.normalIntValue(normalScratch.z())).put((byte) 0);
    }

    private static void emitPreparedVertex(PreparedVertex vertex, VertexConsumer consumer, Matrix4f position,
            Matrix3f normal, int packedLight, int packedOverlay, int red, int green, int blue, int alpha,
            boolean legacyShadow, boolean smoothing, UvTransform uvTransform,
            Vector4f positionScratch, Vector3f normalScratch) {
        Vector3f vertexNormal = smoothing ? vertex.smoothNormal() : vertex.faceNormal();
        float shadow = legacyShadow ? legacyShadowFactor(normal, vertexNormal) : 1.0F;
        UV uv = vertex.uv();
        UV average = vertex.averageUv();
        Vector3f point = vertex.position();
        positionScratch.set(point.x(), point.y(), point.z(), 1.0F).mul(position);
        normalScratch.set(vertexNormal).mul(normal);
        shadow *= LegacyFixedFunctionLighting.factor(normalScratch);
        // BufferBuilder's NEW_ENTITY fastFormat writes one complete vertex; wrappers retain their own API path.
        consumer.vertex(positionScratch.x(), positionScratch.y(), positionScratch.z(),
                clampColor(red * shadow) / 255.0F, clampColor(green * shadow) / 255.0F,
                clampColor(blue * shadow) / 255.0F, alpha / 255.0F,
                transformU(uv, average, uvTransform), transformV(uv, average, uvTransform),
                packedOverlay, packedLight, normalScratch.x(), normalScratch.y(), normalScratch.z());
    }

    private static void emitPreparedVerticesWithSprite(List<PreparedVertex> vertices, TextureAtlasSprite sprite,
            VertexConsumer consumer, Matrix4f position, Matrix3f normal, int packedLight, int packedOverlay,
            int red, int green, int blue, int alpha, boolean legacyShadow, boolean partBrightness,
            UvTransform uvTransform) {
        for (PreparedVertex vertex : vertices) {
            Vector3f vertexNormal = vertex.faceNormal();
            float shadow = legacyShadow ? legacyObjUtilShadowFactor(normal, vertexNormal, partBrightness) : 1.0F;
            UV uv = vertex.uv();
            UV average = vertex.averageUv();
            Vector3f point = vertex.position();
            consumer.vertex(position, point.x(), point.y(), point.z())
                    .color(clampColor(red * shadow), clampColor(green * shadow), clampColor(blue * shadow), alpha)
                    .uv(sprite.getU(transformU(uv, average, uvTransform) * 16.0D),
                            sprite.getV(transformV(uv, average, uvTransform) * 16.0D))
                    .overlayCoords(packedOverlay)
                    .uv2(packedLight)
                    .normal(normal, vertexNormal.x(), vertexNormal.y(), vertexNormal.z())
                    .endVertex();
        }
    }

    private static void emitPreparedVerticesUntextured(List<PreparedVertex> vertices, VertexConsumer consumer,
            Matrix4f position, int red, int green, int blue, int alpha) {
        for (PreparedVertex vertex : vertices) {
            Vector3f point = vertex.position();
            consumer.vertex(position, point.x(), point.y(), point.z())
                    .color(red, green, blue, alpha)
                    .endVertex();
        }
    }
    private static void emitFace(Face face, VertexConsumer consumer, Matrix4f position, Matrix3f normal, int packedLight, int packedOverlay,
            int red, int green, int blue, int alpha, boolean legacyShadow, boolean smoothing) {
        emitFace(face, consumer, position, normal, packedLight, packedOverlay, red, green, blue, alpha,
                legacyShadow, smoothing, UvTransform.DEFAULT);
    }

    private static void emitFace(Face face, VertexConsumer consumer, Matrix4f position, Matrix3f normal, int packedLight, int packedOverlay,
            int red, int green, int blue, int alpha, boolean legacyShadow, boolean smoothing, float uOffset, float vOffset) {
        emitFace(face, consumer, position, normal, packedLight, packedOverlay, red, green, blue, alpha,
                legacyShadow, smoothing, uvTransform(uOffset, vOffset));
    }

    private static void emitFace(Face face, VertexConsumer consumer, Matrix4f position, Matrix3f normal, int packedLight, int packedOverlay,
            int red, int green, int blue, int alpha, boolean legacyShadow, boolean smoothing, UvTransform uvTransform) {
        emitFace(face, consumer, consumer, position, normal, packedLight, packedOverlay, red, green, blue, alpha,
                legacyShadow, smoothing, uvTransform);
    }

    private static int emittedVertexCount(Face face) {
        int vertexCount = face.vertices().size();
        if (vertexCount < 3) {
            return 0;
        }
        if (vertexCount <= 4) {
            return vertexCount;
        }
        return (vertexCount - 2) * 3;
    }

    private static void emitFace(Face face, VertexConsumer quadConsumer, VertexConsumer triangleConsumer, Matrix4f position, Matrix3f normal,
            int packedLight, int packedOverlay, int red, int green, int blue, int alpha, boolean legacyShadow,
            boolean smoothing, UvTransform uvTransform) {
        if (face.vertices().size() < 3) {
            return;
        }
        UV average = face.averageUv();
        if (face.vertices().size() == 3) {
            emitVertex(face, 0, triangleConsumer, position, normal, packedLight, packedOverlay, red, green, blue, alpha, legacyShadow, smoothing, uvTransform, average);
            emitVertex(face, 1, triangleConsumer, position, normal, packedLight, packedOverlay, red, green, blue, alpha, legacyShadow, smoothing, uvTransform, average);
            emitVertex(face, 2, triangleConsumer, position, normal, packedLight, packedOverlay, red, green, blue, alpha, legacyShadow, smoothing, uvTransform, average);
            return;
        }
        if (face.vertices().size() == 4) {
            emitVertex(face, 0, quadConsumer, position, normal, packedLight, packedOverlay, red, green, blue, alpha, legacyShadow, smoothing, uvTransform, average);
            emitVertex(face, 1, quadConsumer, position, normal, packedLight, packedOverlay, red, green, blue, alpha, legacyShadow, smoothing, uvTransform, average);
            emitVertex(face, 2, quadConsumer, position, normal, packedLight, packedOverlay, red, green, blue, alpha, legacyShadow, smoothing, uvTransform, average);
            emitVertex(face, 3, quadConsumer, position, normal, packedLight, packedOverlay, red, green, blue, alpha, legacyShadow, smoothing, uvTransform, average);
            return;
        }
        for (int i = 1; i + 1 < face.vertices().size(); i++) {
            emitVertex(face, 0, triangleConsumer, position, normal, packedLight, packedOverlay, red, green, blue, alpha, legacyShadow, smoothing, uvTransform, average);
            emitVertex(face, i, triangleConsumer, position, normal, packedLight, packedOverlay, red, green, blue, alpha, legacyShadow, smoothing, uvTransform, average);
            emitVertex(face, i + 1, triangleConsumer, position, normal, packedLight, packedOverlay, red, green, blue, alpha, legacyShadow, smoothing, uvTransform, average);
        }
    }

    private static void emitFaceWithSprite(Face face, TextureAtlasSprite sprite, VertexConsumer consumer, Matrix4f position, Matrix3f normal,
            int packedLight, int packedOverlay, int red, int green, int blue, int alpha, boolean legacyShadow, boolean partBrightness) {
        emitFaceWithSprite(face, sprite, consumer, position, normal, packedLight, packedOverlay, red, green, blue, alpha,
                legacyShadow, partBrightness, UvTransform.DEFAULT);
    }

    private static void emitFaceWithSprite(Face face, TextureAtlasSprite sprite, VertexConsumer consumer, Matrix4f position, Matrix3f normal,
            int packedLight, int packedOverlay, int red, int green, int blue, int alpha, boolean legacyShadow,
            boolean partBrightness, UvTransform uvTransform) {
        emitFaceWithSprite(face, sprite, consumer, consumer, position, normal, packedLight, packedOverlay, red, green, blue, alpha,
                legacyShadow, partBrightness, uvTransform);
    }

    private static void emitFaceWithSprite(Face face, TextureAtlasSprite sprite, VertexConsumer quadConsumer, VertexConsumer triangleConsumer,
            Matrix4f position, Matrix3f normal, int packedLight, int packedOverlay, int red, int green, int blue, int alpha,
            boolean legacyShadow, boolean partBrightness, UvTransform uvTransform) {
        if (face.vertices().size() < 3) {
            return;
        }
        UV average = face.averageUv();
        if (face.vertices().size() == 3) {
            emitVertexWithSprite(face, sprite, 0, triangleConsumer, position, normal, packedLight, packedOverlay, red, green, blue, alpha,
                    legacyShadow, partBrightness, uvTransform, average);
            emitVertexWithSprite(face, sprite, 1, triangleConsumer, position, normal, packedLight, packedOverlay, red, green, blue, alpha,
                    legacyShadow, partBrightness, uvTransform, average);
            emitVertexWithSprite(face, sprite, 2, triangleConsumer, position, normal, packedLight, packedOverlay, red, green, blue, alpha,
                    legacyShadow, partBrightness, uvTransform, average);
            return;
        }
        if (face.vertices().size() == 4) {
            emitVertexWithSprite(face, sprite, 0, quadConsumer, position, normal, packedLight, packedOverlay, red, green, blue, alpha,
                    legacyShadow, partBrightness, uvTransform, average);
            emitVertexWithSprite(face, sprite, 1, quadConsumer, position, normal, packedLight, packedOverlay, red, green, blue, alpha,
                    legacyShadow, partBrightness, uvTransform, average);
            emitVertexWithSprite(face, sprite, 2, quadConsumer, position, normal, packedLight, packedOverlay, red, green, blue, alpha,
                    legacyShadow, partBrightness, uvTransform, average);
            emitVertexWithSprite(face, sprite, 3, quadConsumer, position, normal, packedLight, packedOverlay, red, green, blue, alpha,
                    legacyShadow, partBrightness, uvTransform, average);
            return;
        }
        for (int i = 1; i + 1 < face.vertices().size(); i++) {
            emitVertexWithSprite(face, sprite, 0, triangleConsumer, position, normal, packedLight, packedOverlay, red, green, blue, alpha,
                    legacyShadow, partBrightness, uvTransform, average);
            emitVertexWithSprite(face, sprite, i, triangleConsumer, position, normal, packedLight, packedOverlay, red, green, blue, alpha,
                    legacyShadow, partBrightness, uvTransform, average);
            emitVertexWithSprite(face, sprite, i + 1, triangleConsumer, position, normal, packedLight, packedOverlay, red, green, blue, alpha,
                    legacyShadow, partBrightness, uvTransform, average);
        }
    }

    private static void emitFaceUntextured(Face face, VertexConsumer consumer, Matrix4f position,
            int red, int green, int blue, int alpha) {
        emitFaceUntextured(face, consumer, consumer, position, red, green, blue, alpha);
    }

    private static void emitFaceUntextured(Face face, VertexConsumer quadConsumer, VertexConsumer triangleConsumer,
            Matrix4f position, int red, int green, int blue, int alpha) {
        if (face.vertices().size() < 3) {
            return;
        }
        if (face.vertices().size() == 3) {
            emitVertexUntextured(face, 0, triangleConsumer, position, red, green, blue, alpha);
            emitVertexUntextured(face, 1, triangleConsumer, position, red, green, blue, alpha);
            emitVertexUntextured(face, 2, triangleConsumer, position, red, green, blue, alpha);
            return;
        }
        if (face.vertices().size() == 4) {
            emitVertexUntextured(face, 0, quadConsumer, position, red, green, blue, alpha);
            emitVertexUntextured(face, 1, quadConsumer, position, red, green, blue, alpha);
            emitVertexUntextured(face, 2, quadConsumer, position, red, green, blue, alpha);
            emitVertexUntextured(face, 3, quadConsumer, position, red, green, blue, alpha);
            return;
        }
        for (int i = 1; i + 1 < face.vertices().size(); i++) {
            emitVertexUntextured(face, 0, triangleConsumer, position, red, green, blue, alpha);
            emitVertexUntextured(face, i, triangleConsumer, position, red, green, blue, alpha);
            emitVertexUntextured(face, i + 1, triangleConsumer, position, red, green, blue, alpha);
        }
    }

    private static void emitVertex(Face face, int index, VertexConsumer consumer, Matrix4f position, Matrix3f normal,
            int packedLight, int packedOverlay, int red, int green, int blue, int alpha, boolean legacyShadow, boolean smoothing) {
        emitVertex(face, index, consumer, position, normal, packedLight, packedOverlay, red, green, blue, alpha,
                legacyShadow, smoothing, UvTransform.DEFAULT, UV.ZERO);
    }

    private static void emitVertex(Face face, int index, VertexConsumer consumer, Matrix4f position, Matrix3f normal,
            int packedLight, int packedOverlay, int red, int green, int blue, int alpha, boolean legacyShadow,
            boolean smoothing, float uOffset, float vOffset) {
        emitVertex(face, index, consumer, position, normal, packedLight, packedOverlay, red, green, blue, alpha,
                legacyShadow, smoothing, uvTransform(uOffset, vOffset), face.averageUv());
    }

    private static void emitVertex(Face face, int index, VertexConsumer consumer, Matrix4f position, Matrix3f normal,
            int packedLight, int packedOverlay, int red, int green, int blue, int alpha, boolean legacyShadow,
            boolean smoothing, UvTransform uvTransform, UV average) {
        Vector3f vertex = face.vertices().get(index);
        UV uv = index < face.uvs().size() ? face.uvs().get(index) : UV.ZERO;
        Vector3f vertexNormal = smoothing && index < face.normals().size() ? face.normals().get(index) : face.faceNormal();
        float shadow = legacyShadow ? legacyShadowFactor(normal, vertexNormal) : 1.0F;
        consumer.vertex(position, vertex.x(), vertex.y(), vertex.z())
                .color(clampColor(red * shadow), clampColor(green * shadow), clampColor(blue * shadow), alpha)
                .uv(transformU(uv, average, uvTransform), transformV(uv, average, uvTransform))
                .overlayCoords(packedOverlay)
                .uv2(packedLight)
                .normal(normal, vertexNormal.x(), vertexNormal.y(), vertexNormal.z())
                .endVertex();
    }

    private static void emitVertexWithSprite(Face face, TextureAtlasSprite sprite, int index, VertexConsumer consumer, Matrix4f position,
            Matrix3f normal, int packedLight, int packedOverlay, int red, int green, int blue, int alpha,
            boolean legacyShadow, boolean partBrightness) {
        emitVertexWithSprite(face, sprite, index, consumer, position, normal, packedLight, packedOverlay, red, green, blue, alpha,
                legacyShadow, partBrightness, UvTransform.DEFAULT, UV.ZERO);
    }

    private static void emitVertexWithSprite(Face face, TextureAtlasSprite sprite, int index, VertexConsumer consumer, Matrix4f position,
            Matrix3f normal, int packedLight, int packedOverlay, int red, int green, int blue, int alpha,
            boolean legacyShadow, boolean partBrightness, UvTransform uvTransform, UV average) {
        Vector3f vertex = face.vertices().get(index);
        UV uv = index < face.uvs().size() ? face.uvs().get(index) : UV.ZERO;
        Vector3f vertexNormal = face.faceNormal();
        float shadow = legacyShadow ? legacyObjUtilShadowFactor(normal, vertexNormal, partBrightness) : 1.0F;
        consumer.vertex(position, vertex.x(), vertex.y(), vertex.z())
                .color(clampColor(red * shadow), clampColor(green * shadow), clampColor(blue * shadow), alpha)
                .uv(sprite.getU(transformU(uv, average, uvTransform) * 16.0D),
                        sprite.getV(transformV(uv, average, uvTransform) * 16.0D))
                .overlayCoords(packedOverlay)
                .uv2(packedLight)
                .normal(normal, vertexNormal.x(), vertexNormal.y(), vertexNormal.z())
                .endVertex();
    }

    private static void emitVertexUntextured(Face face, int index, VertexConsumer consumer, Matrix4f position,
            int red, int green, int blue, int alpha) {
        Vector3f vertex = face.vertices().get(index);
        consumer.vertex(position, vertex.x(), vertex.y(), vertex.z())
                .color(red, green, blue, alpha)
                .endVertex();
    }

    private synchronized void ensureLoaded() {
        if (loaded || failed) {
            return;
        }
        PreparedModel prepared = preparedModel(modelLocation);
        if (prepared != null) {
            installPrepared(prepared);
            return;
        }
        loadFrom(Minecraft.getInstance().getResourceManager());
    }

    private synchronized void reload(ResourceManager resourceManager) {
        destroy();
        loadFrom(resourceManager);
    }

    private void loadFrom(ResourceManager resourceManager) {
        loaded = true;
        failed = false;
        try (InputStream stream = resourceManager.open(modelLocation)) {
            load(stream);
            if (vboRequested) {
                prepareStaticGeometry();
            }
        } catch (IOException | RuntimeException e) {
            destroy();
            loaded = true;
            failed = true;
            HbmNtm.LOGGER.warn("Unable to load legacy OBJ model {}", modelLocation, e);
        }
    }

    private void destroy() {
        groupsByName.clear();
        groupOrder.clear();
        diagnosticFaceCount = 0;
        diagnosticFaceVertices = 0;
        selectionCache.clear();
        clippedBatchCache.clear();
        clippedCacheVertices = 0;
        selectedBoundsCache.clear();
        allBounds = null;
        allPreparedBatch = null;
        missingPartWarnings.clear();
        loaded = false;
        failed = false;
        selectionGeneration++;
    }

    private void load(InputStream stream) throws IOException {
        for (Group group : parseGroups(stream)) registerGroup(group);
    }

    private static List<Group> parseGroups(InputStream stream) throws IOException {
        List<Group> groups = new ArrayList<>();
        List<Vector3f> vertices = new ArrayList<>();
        List<Vector3f> normals = new ArrayList<>();
        List<UV> uvs = new ArrayList<>();
        Group currentGroup = null;

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = normalizeObjLine(line);
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                if (line.startsWith("v ")) {
                    vertices.add(parseVector(line));
                } else if (line.startsWith("vn ")) {
                    normals.add(parseVector(line));
                } else if (line.startsWith("vt ")) {
                    uvs.add(parseUV(line));
                } else if (line.startsWith("g ") || line.startsWith("o ")) {
                    String name = line.substring(2).trim();
                    currentGroup = new Group(name, new ArrayList<>());
                    groups.add(currentGroup);
                } else if (line.startsWith("f ")) {
                    if (currentGroup == null) {
                        currentGroup = new Group("Default", new ArrayList<>());
                        groups.add(currentGroup);
                    }
                    currentGroup.faces().add(parseFace(line, vertices, uvs, normals));
                }
            }
        }
        return List.copyOf(groups);
    }

    /** Exactly matches the source's ASCII \\s+ replacement followed by String.trim(). */
    private static String normalizeObjLine(String line) {
        int start = 0, end = line.length();
        while (start < end && line.charAt(start) <= ' ') start++;
        while (end > start && line.charAt(end - 1) <= ' ') end--;
        StringBuilder normalized = null;
        for (int index = start; index < end; index++) {
            char value = line.charAt(index);
            if (value == ' ' || value >= '\t' && value <= '\r') {
                int next = index + 1;
                while (next < end) {
                    char following = line.charAt(next);
                    if (following != ' ' && (following < '\t' || following > '\r')) break;
                    next++;
                }
                if (normalized == null && (value != ' ' || next != index + 1)) {
                    normalized = new StringBuilder(end - start).append(line, start, index);
                }
                if (normalized != null) normalized.append(' ');
                index = next - 1;
            } else if (normalized != null) {
                normalized.append(value);
            }
        }
        return normalized == null ? line.substring(start, end) : normalized.toString();
    }

    private static Vector3f parseVector(String line) {
        String[] tokens = line.substring(line.indexOf(' ') + 1).split(" ");
        return new Vector3f(
                Float.parseFloat(tokens[0]),
                Float.parseFloat(tokens[1]),
                Float.parseFloat(tokens[2]));
    }

    private static UV parseUV(String line) {
        String[] tokens = line.substring(line.indexOf(' ') + 1).split(" ");
        return new UV(Float.parseFloat(tokens[0]), 1.0F - Float.parseFloat(tokens[1]));
    }

    private static Face parseFace(String line, List<Vector3f> vertices, List<UV> uvs, List<Vector3f> normals) {
        String[] tokens = line.substring(line.indexOf(' ') + 1).split(" ");
        List<Vector3f> faceVertices = new ArrayList<>(tokens.length);
        List<UV> faceUvs = new ArrayList<>(tokens.length);
        List<Vector3f> faceNormals = new ArrayList<>(tokens.length);

        for (String token : tokens) {
            String[] parts = token.split("/", -1);
            faceVertices.add(vertices.get(parseObjIndex(parts[0], vertices.size())));
            if (parts.length > 1 && !parts[1].isEmpty()) {
                faceUvs.add(uvs.get(parseObjIndex(parts[1], uvs.size())));
            }
            if (parts.length > 2 && !parts[2].isEmpty()) {
                faceNormals.add(normals.get(parseObjIndex(parts[2], normals.size())));
            }
        }
        Vector3f faceNormal = calculateFaceNormal(faceVertices);
        return new Face(faceVertices, faceUvs, faceNormals, faceNormal, averageUv(faceUvs));
    }

    private static Face clipFace(Face face, double clipX, double clipY, double clipZ, double clipD) {
        if (face.vertices().size() < 3) {
            return null;
        }
        List<ClippedVertex> input = new ArrayList<>(face.vertices().size());
        for (int index = 0; index < face.vertices().size(); index++) {
            Vector3f vertex = face.vertices().get(index);
            UV uv = index < face.uvs().size() ? face.uvs().get(index) : UV.ZERO;
            Vector3f normal = index < face.normals().size() ? face.normals().get(index) : face.faceNormal();
            input.add(new ClippedVertex(vertex, uv, normal));
        }
        List<ClippedVertex> clipped = clipVertices(input, clipX, clipY, clipZ, clipD);
        if (clipped.size() < 3) {
            return null;
        }
        List<Vector3f> vertices = new ArrayList<>(clipped.size());
        List<UV> uvs = new ArrayList<>(clipped.size());
        List<Vector3f> normals = new ArrayList<>(clipped.size());
        for (ClippedVertex vertex : clipped) {
            vertices.add(vertex.vertex());
            uvs.add(vertex.uv());
            normals.add(vertex.normal());
        }
        return new Face(vertices, uvs, normals, face.faceNormal(), averageUv(uvs));
    }

    private static List<ClippedVertex> clipVertices(List<ClippedVertex> input,
            double clipX, double clipY, double clipZ, double clipD) {
        List<ClippedVertex> output = new ArrayList<>();
        ClippedVertex previous = input.get(input.size() - 1);
        double previousDistance = clipDistance(previous.vertex(), clipX, clipY, clipZ, clipD);
        boolean previousInside = previousDistance >= -1.0E-6D;
        for (ClippedVertex current : input) {
            double currentDistance = clipDistance(current.vertex(), clipX, clipY, clipZ, clipD);
            boolean currentInside = currentDistance >= -1.0E-6D;
            if (currentInside != previousInside) {
                double divisor = previousDistance - currentDistance;
                double t = Math.abs(divisor) < 1.0E-12D ? 0.0D : previousDistance / divisor;
                output.add(interpolate(previous, current, t));
            }
            if (currentInside) {
                output.add(current.copy());
            }
            previous = current;
            previousDistance = currentDistance;
            previousInside = currentInside;
        }
        return output;
    }

    private static double clipDistance(Vector3f vertex, double clipX, double clipY, double clipZ, double clipD) {
        return clipX * vertex.x() + clipY * vertex.y() + clipZ * vertex.z() + clipD;
    }

    private static ClippedVertex interpolate(ClippedVertex start, ClippedVertex end, double t) {
        float clamped = (float) Math.max(0.0D, Math.min(1.0D, t));
        return new ClippedVertex(
                interpolate(start.vertex(), end.vertex(), clamped),
                interpolate(start.uv(), end.uv(), clamped),
                normalizeOrZero(interpolate(start.normal(), end.normal(), clamped)));
    }

    private static Vector3f interpolate(Vector3f start, Vector3f end, float t) {
        return new Vector3f(
                start.x() + (end.x() - start.x()) * t,
                start.y() + (end.y() - start.y()) * t,
                start.z() + (end.z() - start.z()) * t);
    }

    private static UV interpolate(UV start, UV end, float t) {
        return new UV(start.u() + (end.u() - start.u()) * t,
                start.v() + (end.v() - start.v()) * t);
    }

    private static Vector3f normalizeOrZero(Vector3f value) {
        float lengthSquared = value.lengthSquared();
        if (!(lengthSquared >= 1.0E-8F) || !Float.isFinite(lengthSquared)) {
            // 1.7.10 Vec3#normalize keeps a degenerate normal directionless. The
            // legacy lighting shaders deliberately map zero to ambient 0.40.
            return new Vector3f();
        }
        return value.normalize();
    }

    private static int parseObjIndex(String value, int size) {
        int index = Integer.parseInt(value);
        return index > 0 ? index - 1 : size + index;
    }

    private static Vector3f calculateFaceNormal(List<Vector3f> vertices) {
        Vector3f edgeA = new Vector3f(vertices.get(1)).sub(vertices.get(0));
        Vector3f edgeB = new Vector3f(vertices.get(2)).sub(vertices.get(0));
        Vector3f calculated = edgeA.cross(edgeB);
        float lengthSquared = calculated.lengthSquared();
        if (!(lengthSquared >= 1.0E-8F) || !Float.isFinite(lengthSquared)) {
            // S_Face#calculateFaceNormal used Vec3#normalize; a degenerate face
            // therefore supplied zero, not an invented +Y normal.
            return new Vector3f();
        }
        return calculated.normalize();
    }

    private static PreparedBatch untexturedTransientQuadBatch(
            double x0, double y0, double z0,
            double x1, double y1, double z1,
            double x2, double y2, double z2,
            double x3, double y3, double z3) {
        return untexturedTransientQuadBatch(List.of(new UntexturedTransientQuad(
                x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3)));
    }

    private static PreparedBatch untexturedTransientQuadBatch(List<UntexturedTransientQuad> quads) {
        if (quads == null || quads.isEmpty()) {
            return PreparedBatch.EMPTY;
        }
        List<PreparedVertex> vertices = new ArrayList<>(quads.size() * 4);
        for (UntexturedTransientQuad quad : quads) {
            addUntexturedTransientQuad(vertices, quad);
        }
        if (vertices.isEmpty()) {
            return PreparedBatch.EMPTY;
        }
        List<PreparedVertex> copied = List.copyOf(vertices);
        return PreparedBatch.of("direct-untextured-quads:" + quads.size(), copied, List.of());
    }

    private static void addUntexturedTransientQuad(List<PreparedVertex> target, UntexturedTransientQuad quad) {
        List<Vector3f> positions = List.of(
                new Vector3f((float) quad.x0(), (float) quad.y0(), (float) quad.z0()),
                new Vector3f((float) quad.x1(), (float) quad.y1(), (float) quad.z1()),
                new Vector3f((float) quad.x2(), (float) quad.y2(), (float) quad.z2()),
                new Vector3f((float) quad.x3(), (float) quad.y3(), (float) quad.z3()));
        Vector3f normal = calculateFaceNormal(positions);
        UV averageUv = new UV(0.5F, 0.5F);
        for (Vector3f position : positions) {
            target.add(new PreparedVertex(position, UV.ZERO, normal, normal, averageUv));
        }
    }

    private static PreparedBatch texturedTransientQuadBatch(float normalX, float normalY, float normalZ,
            double x0, double y0, double z0, float u0, float v0,
            double x1, double y1, double z1, float u1, float v1,
            double x2, double y2, double z2, float u2, float v2,
            double x3, double y3, double z3, float u3, float v3) {
        TexturedQuadKey key = new TexturedQuadKey(
                Float.floatToRawIntBits(normalX), Float.floatToRawIntBits(normalY), Float.floatToRawIntBits(normalZ),
                Float.floatToRawIntBits((float) x0), Float.floatToRawIntBits((float) y0), Float.floatToRawIntBits((float) z0), Float.floatToRawIntBits(u0), Float.floatToRawIntBits(v0),
                Float.floatToRawIntBits((float) x1), Float.floatToRawIntBits((float) y1), Float.floatToRawIntBits((float) z1), Float.floatToRawIntBits(u1), Float.floatToRawIntBits(v1),
                Float.floatToRawIntBits((float) x2), Float.floatToRawIntBits((float) y2), Float.floatToRawIntBits((float) z2), Float.floatToRawIntBits(u2), Float.floatToRawIntBits(v2),
                Float.floatToRawIntBits((float) x3), Float.floatToRawIntBits((float) y3), Float.floatToRawIntBits((float) z3), Float.floatToRawIntBits(u3), Float.floatToRawIntBits(v3));
        synchronized (TRANSIENT_QUAD_CACHE) {
            PreparedBatch cached = TRANSIENT_QUAD_CACHE.get(key);
            if (cached != null) {
                return cached;
            }
        }
        Vector3f normal = new Vector3f(normalX, normalY, normalZ);
        UV averageUv = new UV((u0 + u1 + u2 + u3) * 0.25F, (v0 + v1 + v2 + v3) * 0.25F);
        List<PreparedVertex> vertices = List.of(
                new PreparedVertex(new Vector3f((float) x0, (float) y0, (float) z0), new UV(u0, v0),
                        normal, normal, averageUv),
                new PreparedVertex(new Vector3f((float) x1, (float) y1, (float) z1), new UV(u1, v1),
                        normal, normal, averageUv),
                new PreparedVertex(new Vector3f((float) x2, (float) y2, (float) z2), new UV(u2, v2),
                        normal, normal, averageUv),
                new PreparedVertex(new Vector3f((float) x3, (float) y3, (float) z3), new UV(u3, v3),
                        normal, normal, averageUv));
        PreparedBatch batch = PreparedBatch.of("direct-textured-quad", vertices, List.of());
        synchronized (TRANSIENT_QUAD_CACHE) {
            if (TRANSIENT_QUAD_CACHE.size() >= TRANSIENT_QUAD_CACHE_LIMIT) {
                TRANSIENT_QUAD_CACHE.remove(TRANSIENT_QUAD_CACHE.keySet().iterator().next());
            }
            TRANSIENT_QUAD_CACHE.put(key, batch);
        }
        return batch;
    }

    private record TexturedQuadKey(int nx, int ny, int nz,
            int x0, int y0, int z0, int u0, int v0,
            int x1, int y1, int z1, int u1, int v1,
            int x2, int y2, int z2, int u2, int v2,
            int x3, int y3, int z3, int u3, int v3) {
    }

    private static UntexturedVertexColor vertexColor(double x, double y, double z, int color, int alpha) {
        return new UntexturedVertexColor(x, y, z,
                color >> 16 & 255,
                color >> 8 & 255,
                color & 255,
                clampColor(alpha));
    }

    private static void renderUntexturedVertexColorTransientCpu(UntexturedVertexColorTransientQuad quad,
            PoseStack poseStack, MultiBufferSource buffer, LegacyTexturedRenderMode renderMode) {
        int alpha = quad.minimumAlpha();
        VertexConsumer consumer = buffer.getBuffer(LegacyUntexturedQuadRenderer.type(renderMode, alpha));
        emitColoredQuad(consumer, poseStack.last().pose(), quad);
    }

    private static void emitColoredQuad(VertexConsumer consumer, Matrix4f position,
            UntexturedVertexColorTransientQuad quad) {
        emitUntexturedVertexColor(consumer, position, quad.v0());
        emitUntexturedVertexColor(consumer, position, quad.v1());
        emitUntexturedVertexColor(consumer, position, quad.v2());
        emitUntexturedVertexColor(consumer, position, quad.v3());
    }

    private static void renderUntexturedVertexColorTransientCpu(UntexturedVertexColorTransientTriangle triangle,
            PoseStack poseStack, MultiBufferSource buffer, LegacyTexturedRenderMode renderMode) {
        int alpha = triangle.minimumAlpha();
        VertexConsumer consumer = buffer.getBuffer(LegacyUntexturedQuadRenderer.type(renderMode, alpha,
                VertexFormat.Mode.TRIANGLES));
        emitColoredTriangle(consumer, poseStack.last().pose(), triangle);
    }

    private static void emitColoredTriangle(VertexConsumer consumer, Matrix4f position,
            UntexturedVertexColorTransientTriangle triangle) {
        emitUntexturedVertexColor(consumer, position, triangle.v0());
        emitUntexturedVertexColor(consumer, position, triangle.v1());
        emitUntexturedVertexColor(consumer, position, triangle.v2());
    }

    private static void renderUntexturedVertexColorTransientTrianglesCpu(
            List<UntexturedVertexColorTransientTriangle> triangles,
            PoseStack poseStack, MultiBufferSource buffer, LegacyTexturedRenderMode renderMode) {
        if (triangles.isEmpty()) {
            return;
        }
        int alpha = minimumTriangleAlpha(triangles);
        VertexConsumer consumer = buffer.getBuffer(LegacyUntexturedQuadRenderer.type(renderMode, alpha,
                VertexFormat.Mode.TRIANGLES));
        Matrix4f position = poseStack.last().pose();
        for (UntexturedVertexColorTransientTriangle triangle : triangles) {
            emitColoredTriangle(consumer, position, triangle);
        }
    }

    private static int minimumTriangleAlpha(List<UntexturedVertexColorTransientTriangle> triangles) {
        int alpha = 255;
        for (UntexturedVertexColorTransientTriangle triangle : triangles) {
            alpha = Math.min(alpha, triangle.minimumAlpha());
        }
        return alpha;
    }

    private static void renderUntexturedLineTransientCpu(List<UntexturedLineTransient> lines,
            PoseStack poseStack, MultiBufferSource buffer, LegacyTexturedRenderMode renderMode, float lineWidth) {
        if (lines.isEmpty()) {
            return;
        }
        int alpha = minimumLineAlpha(lines);
        VertexConsumer consumer = buffer.getBuffer(LegacyLineRenderer.type(lineWidth, renderMode, alpha));
        PoseStack.Pose pose = poseStack.last();
        for (UntexturedLineTransient line : lines) {
            LegacyLineRenderer.line(consumer, pose, line.x0(), line.y0(), line.z0(), line.x1(), line.y1(), line.z1(),
                    line.color(), line.alpha());
        }
    }

    private static int minimumLineAlpha(List<UntexturedLineTransient> lines) {
        int alpha = 255;
        for (UntexturedLineTransient line : lines) {
            alpha = Math.min(alpha, line.alpha());
        }
        return alpha;
    }

    private static void emitUntexturedVertexColor(VertexConsumer consumer, Matrix4f position,
            UntexturedVertexColor vertex) {
        consumer.vertex(position, (float) vertex.x(), (float) vertex.y(), (float) vertex.z())
                .color(vertex.red(), vertex.green(), vertex.blue(), vertex.alpha())
                .endVertex();
    }

    private static void emitUntexturedVertexColorIdentity(VertexConsumer consumer, UntexturedVertexColor vertex) {
        consumer.vertex((float) vertex.x(), (float) vertex.y(), (float) vertex.z())
                .color(vertex.red(), vertex.green(), vertex.blue(), vertex.alpha())
                .endVertex();
    }

    private static String normalize(String name) {
        return name == null ? "" : name.toLowerCase(Locale.ROOT);
    }

    private void registerGroup(Group group) {
        groupOrder.add(group);
        diagnosticFaceCount += group.faces().size();
        for (Face face : group.faces()) {
            diagnosticFaceVertices += face.vertices().size();
        }
        groupsByName.computeIfAbsent(normalize(group.name()), ignored -> new ArrayList<>()).add(group);
    }

    private void prepareStaticGeometry() {
        for (Group group : groupOrder) {
            group.ensurePrepared();
        }
        allPreparedBatch = PreparedBatch.from(groupOrder, stableAllBatchKey());
        CACHE_METRICS.recordAllPreparedBatchBuild();
    }

    private synchronized PreparedBatch allPreparedBatch() {
        if (allPreparedBatch == null) {
            allPreparedBatch = PreparedBatch.from(groupOrder, stableAllBatchKey());
            CACHE_METRICS.recordAllPreparedBatchBuild();
        }
        return allPreparedBatch;
    }

    private synchronized List<Group> selectedGroups(SelectionCacheMode mode, String... names) {
        return selectedEntry(mode, names).groups();
    }

    private synchronized PreparedBatch selectedBatch(SelectionCacheMode mode, String... names) {
        return selectedEntry(mode, names).batch();
    }

    private synchronized PreparedBatch selectedBatch(SelectionHandle selection) {
        rejectMixedModeDirectRender();
        ensureLoaded();
        if (failed) {
            return null;
        }
        return selection.batch(this);
    }

    private synchronized List<Group> selectedGroups(SelectionHandle selection) {
        rejectMixedModeDirectRender();
        ensureLoaded();
        if (failed) {
            return null;
        }
        return selection.groups(this);
    }

    private synchronized PreparedBatch allPreparedBatchForRender(boolean rejectMixedMode) {
        if (rejectMixedMode) {
            rejectMixedModeDirectRender();
        }
        ensureLoaded();
        if (failed) {
            return null;
        }
        return allPreparedBatch();
    }

    private synchronized PreparedBatch selectedBatchForRender(SelectionCacheMode mode, boolean rejectMixedMode,
            boolean warnMissing, String... names) {
        if (rejectMixedMode) {
            rejectMixedModeDirectRender();
        }
        ensureLoaded();
        if (failed) {
            return null;
        }
        PreparedBatch batch = selectedBatch(mode, names);
        if (warnMissing) {
            warnMissingNamedGroups(names);
        }
        return batch;
    }

    private synchronized PreparedBatch selectedPartBatch(String partName) {
        rejectMixedModeDirectRender();
        ensureLoaded();
        if (failed) {
            return null;
        }
        List<Group> groups = groupsByName.get(normalize(partName));
        boolean rendered = groups != null && !groups.isEmpty();
        if (!rendered) {
            warnMissingPart(partName);
            return null;
        }
        return selectedBatch(SelectionCacheMode.ONLY, partName);
    }

    private synchronized PreparedBatch selectedLastGroupBatch(String partName) {
        ensureLoaded();
        if (failed) {
            return null;
        }
        List<Group> groups = groupsByName.get(normalize(partName));
        boolean rendered = groups != null && !groups.isEmpty();
        if (!rendered) {
            warnMissingPart(partName);
            return null;
        }
        return selectedBatch(SelectionCacheMode.LAST_GROUP, partName);
    }

    private synchronized PreparedBatch clippedPartBatch(String partName, double clipX, double clipY, double clipZ,
            double clipD) {
        rejectMixedModeDirectRender();
        ensureLoaded();
        if (failed) {
            return null;
        }
        List<Group> groups = groupsByName.get(normalize(partName));
        boolean rendered = groups != null && !groups.isEmpty();
        if (!rendered) {
            warnMissingPart(partName);
            return null;
        }
        ClippedBatchKey key = new ClippedBatchKey(normalize(partName),
                List.of(new ClipPlane(clipX, clipY, clipZ, clipD)));
        PreparedBatch batch = clippedBatchCache.get(key);
        if (batch == null) {
            batch = PreparedBatch.clippedFrom(groups, "clipped:" + normalize(partName), clipX, clipY, clipZ, clipD);
            cacheClippedBatch(key, batch);
        }
        return batch;
    }

    private void cacheClippedBatch(ClippedBatchKey key, PreparedBatch batch) {
        // Animated planes may never repeat; bound both entry count and retained geometry.
        int vertices = batch.vertexCount();
        if (vertices > 32_768) return;
        while (!clippedBatchCache.isEmpty()
                && (clippedBatchCache.size() >= 32 || clippedCacheVertices + vertices > 32_768)) {
            var iterator = clippedBatchCache.entrySet().iterator();
            clippedCacheVertices -= iterator.next().getValue().vertexCount();
            iterator.remove();
        }
        clippedBatchCache.put(key, batch);
        clippedCacheVertices += vertices;
    }

    private record ClippedBatchKey(String part, List<ClipPlane> planes) { }

    private SelectionCacheEntry selectedEntry(SelectionCacheMode mode, String... names) {
        SelectionCacheKey key = new SelectionCacheKey(mode, normalizedList(names));
        SelectionCacheEntry cached = selectionCache.get(key);
        if (cached != null) {
            CACHE_METRICS.recordSelectionCacheHit();
            return cached;
        }
        CACHE_METRICS.recordSelectionCacheMiss();
        List<Group> groups = createSelectedGroups(key);
        SelectionCacheEntry selected = new SelectionCacheEntry(groups, stableSelectionBatchKey(key, groups));
        if (selected.groups().isEmpty()) {
            CACHE_METRICS.recordSelectionCacheEmptyBuild();
        }
        if (selectionCache.size() >= SELECTION_CACHE_LIMIT) {
            selectionCache.clear();
            CACHE_METRICS.recordSelectionCacheClear();
        }
        selectionCache.put(key, selected);
        return selected;
    }

    private String stableAllBatchKey() {
        return stableBatchKey("ALL", List.of(), groupOrder);
    }

    private String stableSelectionBatchKey(SelectionCacheKey key, List<Group> groups) {
        return stableBatchKey(key.mode().name(), key.names(), groups);
    }

    private String stableBatchKey(String mode, List<String> requestedNames, List<Group> groups) {
        return stableBatchKey(modelLocation, mode, requestedNames, groups);
    }

    private static String stableBatchKey(ResourceLocation modelLocation, String mode,
            List<String> requestedNames, List<Group> groups) {
        StringBuilder builder = new StringBuilder(modelLocation.toString())
                .append('|')
                .append(mode)
                .append('|');
        for (String name : requestedNames) {
            builder.append(name).append(',');
        }
        builder.append("|groups=");
        for (Group group : groups) {
            builder.append(group.name()).append(',');
        }
        return builder.toString();
    }

    private List<Group> createSelectedGroups(SelectionCacheKey key) {
        return switch (key.mode()) {
            case ONLY -> selectedOnly(new LinkedHashSet<>(key.names()));
            case ALL_EXCEPT -> selectedAllExcept(new LinkedHashSet<>(key.names()));
            case CALL_ORDER -> selectedInCallOrder(key.names());
            case LAST_GROUP -> selectedLastGroup(key.names());
        };
    }

    private List<Group> selectedLastGroup(List<String> names) {
        if (names.isEmpty()) {
            return List.of();
        }
        List<Group> groups = groupsByName.get(names.get(0));
        if (groups == null || groups.isEmpty()) {
            return List.of();
        }
        return List.of(groups.get(groups.size() - 1));
    }

    private List<Group> selectedInCallOrder(List<String> names) {
        List<Group> selected = new ArrayList<>();
        for (String key : names) {
            List<Group> groups = groupsByName.get(key);
            if (groups != null && !groups.isEmpty()) {
                selected.addAll(groups);
            }
        }
        return List.copyOf(selected);
    }

    private static List<String> normalizedList(String... names) {
        if (names == null || names.length == 0) {
            return List.of();
        }
        return Arrays.stream(names).map(LegacyWavefrontModel::normalize).toList();
    }

    private static Set<String> normalizedSet(String... names) {
        Set<String> normalized = new LinkedHashSet<>();
        if (names == null) {
            return normalized;
        }
        for (String name : names) {
            normalized.add(normalize(name));
        }
        return normalized;
    }

    private static LegacyTexturedRenderMode renderMode(boolean translucent) {
        return translucent ? LegacyTexturedRenderMode.TRANSLUCENT_NO_DEPTH_WRITE : LegacyTexturedRenderMode.CUTOUT_NO_CULL;
    }

    private static LegacyTexturedRenderMode renderModeForPose(LegacyTexturedRenderMode renderMode,
            Matrix4f position) {
        // PoseStack transforms normals with the cofactor matrix for reflected,
        // non-uniform scales. Its determinant can therefore stay positive for
        // a one-axis mirror even though the vertex winding is reversed. Culling
        // must follow the actual position transform instead.
        float determinant = position.m00() * (position.m11() * position.m22() - position.m12() * position.m21())
                - position.m01() * (position.m10() * position.m22() - position.m12() * position.m20())
                + position.m02() * (position.m10() * position.m21() - position.m11() * position.m20());
        if (LegacyItemRenderContext.isGui() || LegacyModelViewRenderContext.hasGuiProjection()) {
            // GuiGraphics carries a screen-space Y reflection. The GUI projection cancels it,
            // so it must not be treated as a model-local mirror when resolving face culling.
            determinant = -determinant;
        }
        if (determinant >= 0.0F) {
            return renderMode;
        }
        return switch (renderMode) {
            case CUTOUT_CULL -> LegacyTexturedRenderMode.CUTOUT_REVERSED_CULL;
            case CUTOUT_REVERSED_CULL -> LegacyTexturedRenderMode.CUTOUT_CULL;
            case ADDITIVE_CULL_NO_DEPTH_WRITE -> LegacyTexturedRenderMode.ADDITIVE_REVERSED_CULL_NO_DEPTH_WRITE;
            case ADDITIVE_REVERSED_CULL_NO_DEPTH_WRITE -> LegacyTexturedRenderMode.ADDITIVE_CULL_NO_DEPTH_WRITE;
            case ADDITIVE_CULL_DEPTH_WRITE -> LegacyTexturedRenderMode.ADDITIVE_REVERSED_CULL_DEPTH_WRITE;
            case ADDITIVE_REVERSED_CULL_DEPTH_WRITE -> LegacyTexturedRenderMode.ADDITIVE_CULL_DEPTH_WRITE;
            case TRANSLUCENT_CULL_DEPTH_WRITE -> LegacyTexturedRenderMode.TRANSLUCENT_REVERSED_CULL_DEPTH_WRITE;
            case TRANSLUCENT_REVERSED_CULL_DEPTH_WRITE -> LegacyTexturedRenderMode.TRANSLUCENT_CULL_DEPTH_WRITE;
            default -> renderMode;
        };
    }

    private static UvTransform uvTransform(float uOffset, float vOffset) {
        if (uOffset == 0.0F && vOffset == 0.0F) {
            return UvTransform.DEFAULT;
        }
        return new UvTransform(1.0F, 0.0F, 0.0F, 1.0F, uOffset, vOffset, 0.0F);
    }

    public static UvTransform legacyTextureMatrix(float uScale, float vScale, float uTranslate, float vTranslate) {
        return legacyTextureMatrix(uScale, vScale, 0.0F, uTranslate, vTranslate);
    }

    public static UvTransform legacyTextureMatrix(float uScale, float vScale, float rotationDegrees, float uTranslate, float vTranslate) {
        return legacyTextureMatrix(uScale, vScale, rotationDegrees, uTranslate, vTranslate, true);
    }

    public static UvTransform legacyTextureMatrixDynamic(float uScale, float vScale, float uTranslate, float vTranslate) {
        return legacyTextureMatrixDynamic(uScale, vScale, 0.0F, uTranslate, vTranslate);
    }

    public static UvTransform legacyTextureMatrixDynamic(float uScale, float vScale, float rotationDegrees,
            float uTranslate, float vTranslate) {
        return legacyTextureMatrix(uScale, vScale, rotationDegrees, uTranslate, vTranslate, false);
    }

    private static UvTransform legacyTextureMatrix(float uScale, float vScale, float rotationDegrees,
            float uTranslate, float vTranslate, boolean gpuMeshCacheable) {
        float radians = rotationDegrees * Mth.DEG_TO_RAD;
        float cos = (float) Math.cos(radians);
        float sin = (float) Math.sin(radians);
        return new UvTransform(
                uScale * cos,
                -uScale * sin,
                vScale * sin,
                vScale * cos,
                uScale * (cos * uTranslate - sin * vTranslate),
                vScale * (sin * uTranslate + cos * vTranslate),
                0.0F,
                gpuMeshCacheable);
    }

    private static UV averageUv(List<UV> uvs) {
        if (uvs.isEmpty()) {
            return UV.ZERO;
        }
        float u = 0.0F;
        float v = 0.0F;
        for (UV uv : uvs) {
            u += uv.u();
            v += uv.v();
        }
        return new UV(u / uvs.size(), v / uvs.size());
    }

    private static float transformU(UV uv, UV average, UvTransform transform) {
        return uv.u() * transform.uScale()
                + uv.v() * transform.uFromV()
                + transform.uOffset()
                + legacyTextureOffset(uv.u(), average.u(), transform.textureOffset());
    }

    private static float transformV(UV uv, UV average, UvTransform transform) {
        return uv.u() * transform.vFromU()
                + uv.v() * transform.vScale()
                + transform.vOffset()
                + legacyTextureOffset(uv.v(), average.v(), transform.textureOffset());
    }

    private static float legacyTextureOffset(float value, float average, float textureOffset) {
        if (textureOffset == 0.0F) {
            return 0.0F;
        }
        return value > average ? -textureOffset : textureOffset;
    }

    private void rejectMixedModeDirectRender() {
        if (mixedMode) {
            throw new UnsupportedOperationException("Rendering of mixed-mode model " + modelLocation + " is not supported!");
        }
    }

    private synchronized void warnMissingParts(Set<String> requested, Set<String> rendered) {
        for (String key : requested) {
            if (!rendered.contains(key)) {
                warnMissingPart(key);
            }
        }
    }

    private synchronized void warnMissingNamedGroups(String... names) {
        if (names == null) {
            return;
        }
        for (String name : names) {
            String key = normalize(name);
            if (!key.isEmpty() && !groupsByName.containsKey(key)) {
                warnMissingPart(name);
            }
        }
    }

    private synchronized void warnMissingPart(String partName) {
        String key = normalize(partName);
        if (key.isEmpty() || missingPartWarnings.contains(key)) {
            return;
        }
        missingPartWarnings.add(key);
        HbmNtm.LOGGER.warn("Legacy OBJ model {} has no group '{}'. Known groups: {}", modelLocation, partName, getPartNames());
    }

    private List<Group> selectedOnly(Set<String> included) {
        List<Group> selected = new ArrayList<>();
        for (Group group : groupOrder) {
            if (included.contains(normalize(group.name()))) {
                selected.add(group);
            }
        }
        return List.copyOf(selected);
    }

    private List<Group> selectedAllExcept(Set<String> excluded) {
        List<Group> selected = new ArrayList<>();
        for (Group group : groupOrder) {
            if (!excluded.contains(normalize(group.name()))) {
                selected.add(group);
            }
        }
        return List.copyOf(selected);
    }

    private List<String> missingRequested(List<String> requested, Set<String> requestedKeys) {
        if (requestedKeys.isEmpty()) {
            return List.of();
        }
        Set<String> found = new LinkedHashSet<>();
        for (Group group : groupOrder) {
            String key = normalize(group.name());
            if (requestedKeys.contains(key)) {
                found.add(key);
            }
        }
        List<String> missing = new ArrayList<>();
        for (String name : requested) {
            String key = normalize(name);
            if (!key.isEmpty() && !found.contains(key)) {
                missing.add(name);
            }
        }
        return List.copyOf(missing);
    }

    private static List<String> requestedNames(String... names) {
        if (names == null || names.length == 0) {
            return List.of();
        }
        List<String> requested = new ArrayList<>(names.length);
        for (String name : names) {
            requested.add(name);
        }
        return List.copyOf(requested);
    }

    private static AABB selectedBounds(List<Group> selectedGroups) {
        return selectedGroups.isEmpty() ? emptyBounds() : boundsOf(selectedGroups);
    }

    private static AABB emptyBounds() {
        return new AABB(0.0D, 0.0D, 0.0D, 0.0D, 0.0D, 0.0D);
    }

    private static AABB boundsOf(List<Group> groups) {
        double minX = Double.POSITIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double minZ = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        double maxZ = Double.NEGATIVE_INFINITY;
        boolean found = false;

        for (Group group : groups) {
            for (Face face : group.faces()) {
                for (Vector3f vertex : face.vertices()) {
                    minX = Math.min(minX, vertex.x());
                    minY = Math.min(minY, vertex.y());
                    minZ = Math.min(minZ, vertex.z());
                    maxX = Math.max(maxX, vertex.x());
                    maxY = Math.max(maxY, vertex.y());
                    maxZ = Math.max(maxZ, vertex.z());
                    found = true;
                }
            }
        }

        return found ? new AABB(minX, minY, minZ, maxX, maxY, maxZ) : new AABB(0.0D, 0.0D, 0.0D, 1.0D, 1.0D, 1.0D);
    }

    private static int clampColor(float value) {
        return Math.max(0, Math.min(255, Math.round(value)));
    }

    private static float legacyShadowFactor(Matrix3f normalMatrix, Vector3f faceNormal) {
        Vector3f transformed = new Vector3f(faceNormal).mul(normalMatrix);
        return legacyShadowFactor(transformed);
    }

    private static float legacyShadowFactor(Vector3f transformed) {
        float brightness = (transformed.y() + 0.7F) * 0.9F - Math.abs(transformed.x()) * 0.1F + Math.abs(transformed.z()) * 0.1F;
        return Math.max(0.45F, brightness);
    }

    private static float legacyObjUtilShadowFactor(Matrix3f normalMatrix, Vector3f faceNormal, boolean partBrightness) {
        Vector3f transformed = new Vector3f(faceNormal).mul(normalMatrix);
        return partBrightness
                ? LegacyObjTransforms.objUtilPartShadowFactor(transformed)
                : LegacyObjTransforms.objUtilAllShadowFactor(transformed);
    }

    public enum SelectionMode {
        ALL(true),
        ONLY(true),
        PART(true),
        ALL_EXCEPT(true),
        TESSELLATE_ALL(false),
        TESSELLATE_ONLY(false),
        TESSELLATE_PART(false),
        TESSELLATE_ALL_EXCEPT(false);

        private final boolean directRender;

        SelectionMode(boolean directRender) {
            this.directRender = directRender;
        }

        public boolean directRender() {
            return directRender;
        }
    }

    public record SelectionPlan(
            ResourceLocation modelLocation,
            ResourceLocation textureLocation,
            SelectionMode mode,
            List<String> requestedParts,
            List<String> selectedParts,
            List<String> missingParts,
            AABB selectedBounds,
            boolean loaded,
            boolean failed,
            boolean smoothing,
            boolean mixedMode,
            boolean vboRequested,
            boolean mixedModeDirectRenderUnsupported) {
    }

    public record RenderBackendSnapshot(
            String name,
            boolean gpuBacked,
            boolean reloadClearHook,
            RenderBackendCapabilities capabilities,
            ModelCacheSnapshot modelCache,
            long groupPreparedBuilds,
            long groupPreparedVertices,
            long allPreparedBatchBuilds,
            long selectionCacheHits,
            long selectionCacheMisses,
            long selectionCacheClears,
            long selectionCacheEmptyBuilds,
            long selectionCachePreparedBatchBuilds,
            long selectionHandleRefreshes,
            long selectionHandleEmptyBuilds,
            long selectionHandlePreparedBatchBuilds,
            long reloadClears,
            long backendClears,
            long clientDisconnectClears,
            long shaderReloadClears,
            long manualClears,
            long backendClearGeneration,
            RenderBackendClearReason lastClearReason,
            long backendFlushes,
            long afterBlockEntitiesFlushes,
            long manualFlushes,
            long backendFlushGeneration,
            RenderBackendFlushStage lastFlushStage,
            long texturedBatches,
            long texturedVertices,
            long spriteBatches,
            long spriteVertices,
            long untexturedBatches,
            long untexturedVertices,
            long estimatedDrawCalls,
            long texturedDrawCalls,
            long spriteDrawCalls,
            long untexturedDrawCalls,
            long textureSwitches,
            long renderModeSwitches,
            long cpuFallbackBatches,
            long cpuFallbackVertices,
            long texturedClippedFallbackBatches,
            long texturedClippedFallbackVertices,
            long untexturedClippedFallbackBatches,
            long untexturedClippedFallbackVertices,
            RenderBackendFallbackReason lastFallbackReason,
            String lastFallbackDetail,
            long frameGeneration,
            long currentFrameTexturedBatches,
            long currentFrameTexturedVertices,
            long currentFrameSpriteBatches,
            long currentFrameSpriteVertices,
            long currentFrameUntexturedBatches,
            long currentFrameUntexturedVertices,
            long currentFrameCpuFallbackBatches,
            long currentFrameCpuFallbackVertices,
            long currentFrameBackendFlushes,
            long currentFrameEstimatedDrawCalls,
            long currentFrameTextureSwitches,
            int gpuMeshEntries,
            long gpuBufferBytes,
            long gpuUploadAttempts,
            long gpuUploadFailures,
            long gpuDrawCalls,
            long gpuFallbackBatches,
            long gpuFallbackVertices,
            long instancedQueuedBatches,
            long instancedQueuedInstances,
            long instancedFlushes,
            long instancedDrawCalls,
            long instancedFallbackBatches,
            long instancedFallbackInstances,
            long instancedOverflowBatches,
            long instancedOverflowInstances,
            boolean mdiAvailable,
            boolean mdiDrawIndirectSupported,
            boolean mdiMultiDrawIndirectSupported,
            boolean mdiBaseInstanceSupported,
            long mdiEligibleFlushes,
            long mdiEligibleBatches,
            long mdiFallbackFlushes,
            long mdiFallbackBatches,
            long mdiDrawCalls,
            long mdiMultiDrawCalls,
            long mdiIndirectCommands,
            int mdiAtlasParts,
            long mdiAtlasBytes,
            long mdiNoSlotBatches,
            long mdiNoSlotInstances,
            long currentFrameMdiEligibleFlushes,
            long currentFrameMdiEligibleBatches,
            long currentFrameMdiFallbackFlushes,
            long currentFrameMdiFallbackBatches,
            long currentFrameMdiDrawCalls,
            long currentFrameMdiIndirectCommands,
            long currentFrameMdiNoSlotBatches,
            long currentFrameMdiNoSlotInstances,
            long lastFrameMdiEligibleFlushes,
            long lastFrameMdiEligibleBatches,
            long lastFrameMdiFallbackFlushes,
            long lastFrameMdiFallbackBatches,
            long lastFrameMdiDrawCalls,
            long lastFrameMdiIndirectCommands,
            long lastFrameMdiNoSlotBatches,
            long lastFrameMdiNoSlotInstances,
            long currentFrameInstancedQueuedBatches,
            long currentFrameInstancedQueuedInstances,
            long currentFrameInstancedDrawCalls,
            long currentFrameInstancedOverflowBatches,
            long currentFrameInstancedOverflowInstances,
            long lastFrameInstancedQueuedBatches,
            long lastFrameInstancedQueuedInstances,
            long lastFrameInstancedDrawCalls,
            long lastFrameInstancedOverflowBatches,
            long lastFrameInstancedOverflowInstances,
            long currentFrameGpuDrawCalls,
            long currentFrameGpuFallbackBatches,
            long currentFrameGpuFallbackVertices,
            long lastFrameGpuDrawCalls,
            long lastFrameGpuFallbackBatches,
            long lastFrameGpuFallbackVertices,
            long lastFrameTexturedBatches,
            long lastFrameTexturedVertices,
            long lastFrameSpriteBatches,
            long lastFrameSpriteVertices,
            long lastFrameUntexturedBatches,
            long lastFrameUntexturedVertices,
            long lastFrameCpuFallbackBatches,
            long lastFrameCpuFallbackVertices,
            long lastFrameBackendFlushes,
            long lastFrameEstimatedDrawCalls,
            long lastFrameTextureSwitches) {
    }

    public record RenderBackendAdditiveSnapshot(
            InstancedAdditiveSnapshot instanced,
            MdiAdditiveSnapshot mdi) {

        public static final RenderBackendAdditiveSnapshot EMPTY = new RenderBackendAdditiveSnapshot(
                InstancedAdditiveSnapshot.EMPTY, MdiAdditiveSnapshot.EMPTY);
    }

    public record RenderBackendInstancingSnapshot(
            long optimizedFlushCalls,
            long currentFrameOptimizedFlushCalls,
            long lastFrameOptimizedFlushCalls,
            long optimizedDuplicateFlushCalls,
            long currentFrameOptimizedDuplicateFlushCalls,
            long lastFrameOptimizedDuplicateFlushCalls,
            long optimizedDuplicatePresentSkips,
            long currentFrameOptimizedDuplicatePresentSkips,
            long lastFrameOptimizedDuplicatePresentSkips,
            long optimizedFlushNanos,
            long currentFrameOptimizedFlushNanos,
            long lastFrameOptimizedFlushNanos,
            long optimizedDrawStateRestoreFailures,
            long currentFrameOptimizedDrawStateRestoreFailures,
            long lastFrameOptimizedDrawStateRestoreFailures,
            long duplicateInstances,
            long currentFrameDuplicateInstances,
            long lastFrameDuplicateInstances,
            long staleInstancedBatches,
            long staleInstancedInstances,
            long staleIrisCompanionBatches,
            long staleIrisCompanionInstances,
            long currentFrameStaleInstancedBatches,
            long currentFrameStaleInstancedInstances,
            long currentFrameStaleIrisCompanionBatches,
            long currentFrameStaleIrisCompanionInstances,
            long lastFrameStaleInstancedBatches,
            long lastFrameStaleInstancedInstances,
            long lastFrameStaleIrisCompanionBatches,
            long lastFrameStaleIrisCompanionInstances,
            long mdiPartialDrawFailures,
            long currentFrameMdiPartialDrawFailures,
            long lastFrameMdiPartialDrawFailures,
            long mdiStalePreparedGroups,
            long currentFrameMdiStalePreparedGroups,
            long lastFrameMdiStalePreparedGroups,
            long mdiStalePreparedCommands,
            long currentFrameMdiStalePreparedCommands,
            long lastFrameMdiStalePreparedCommands,
            boolean mdiDispatchDisabled,
            long mdiDispatchDisableEvents,
            long currentFrameMdiDispatchDisableEvents,
            long lastFrameMdiDispatchDisableEvents,
            long currentFrameMdiMultiDrawCalls,
            long lastFrameMdiMultiDrawCalls,
            long mdiAtlasRepackFailures,
            long currentFrameMdiAtlasRepackFailures,
            long lastFrameMdiAtlasRepackFailures,
            long mdiAtlasInitFailures,
            long currentFrameMdiAtlasInitFailures,
            long lastFrameMdiAtlasInitFailures) {

        public static final RenderBackendInstancingSnapshot EMPTY =
                new RenderBackendInstancingSnapshot(0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L,
                        0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L,
                        0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, false, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L,
                        0L);
    }

    public record RenderBackendIrisSnapshot(
            int meshEntries,
            long meshBytes,
            long eligibleBatches,
            long drawCalls,
            long fallbackBatches,
            long fallbackVertices,
            long uploadAttempts,
            long uploadFailures,
            long currentFrameEligibleBatches,
            long currentFrameDrawCalls,
            long currentFrameFallbackBatches,
            long currentFrameFallbackVertices,
            long lastFrameEligibleBatches,
            long lastFrameDrawCalls,
            long lastFrameFallbackBatches,
            long lastFrameFallbackVertices,
            long shadowDrawCalls,
            long currentFrameShadowDrawCalls,
            long lastFrameShadowDrawCalls,
            long lightmapStorageFailures,
            long currentFrameLightmapStorageFailures,
            long lastFrameLightmapStorageFailures,
            long lightmapSlotReuses,
            long currentFrameLightmapSlotReuses,
            long lastFrameLightmapSlotReuses,
            long lightmapSlotUploads,
            long currentFrameLightmapSlotUploads,
            long lastFrameLightmapSlotUploads,
            long lightmapStagingFallbacks,
            long currentFrameLightmapStagingFallbacks,
            long lastFrameLightmapStagingFallbacks,
            IrisCompanionShaderSnapshot shaderAttributes,
            HbmIrisRenderBatch.Snapshot persistentBatch,
            IrisCompanionQueueSnapshot queuedFlush) {
        public static final RenderBackendIrisSnapshot EMPTY = new RenderBackendIrisSnapshot(
                0, 0L, 0L, 0L, 0L, 0L, 0L, 0L,
                0L, 0L, 0L, 0L,
                0L, 0L, 0L, 0L,
                0L, 0L, 0L,
                0L, 0L, 0L,
                0L, 0L, 0L,
                0L, 0L, 0L,
                0L, 0L, 0L,
                IrisCompanionShaderSnapshot.EMPTY,
                HbmIrisRenderBatch.Snapshot.EMPTY,
                IrisCompanionQueueSnapshot.EMPTY);
    }

    public record IrisCompanionShaderSnapshot(
            long cacheHits,
            long currentFrameCacheHits,
            long lastFrameCacheHits,
            long cacheMisses,
            long currentFrameCacheMisses,
            long lastFrameCacheMisses,
            long generationInvalidations,
            long currentFrameGenerationInvalidations,
            long lastFrameGenerationInvalidations,
            long primedAttributeSkips,
            long currentFramePrimedAttributeSkips,
            long lastFramePrimedAttributeSkips,
            long vaoBindFailures,
            long currentFrameVaoBindFailures,
            long lastFrameVaoBindFailures) {
        public static final IrisCompanionShaderSnapshot EMPTY = new IrisCompanionShaderSnapshot(
                0L, 0L, 0L,
                0L, 0L, 0L,
                0L, 0L, 0L,
                0L, 0L, 0L,
                0L, 0L, 0L);
    }

    public record IrisCompanionQueueSnapshot(
            long queuedBatches,
            long queuedInstances,
            long flushes,
            long drawCalls,
            long fallbackBatches,
            long fallbackInstances,
            long currentFrameQueuedBatches,
            long currentFrameQueuedInstances,
            long currentFrameFlushes,
            long currentFrameDrawCalls,
            long currentFrameFallbackBatches,
            long currentFrameFallbackInstances,
            long duplicateInstances,
            long currentFrameDuplicateInstances,
            long lastFrameDuplicateInstances,
            long lastFrameQueuedBatches,
            long lastFrameQueuedInstances,
            long lastFrameFlushes,
            long lastFrameDrawCalls,
            long lastFrameFallbackBatches,
            long lastFrameFallbackInstances) {
        public static final IrisCompanionQueueSnapshot EMPTY = new IrisCompanionQueueSnapshot(
                0L, 0L, 0L, 0L, 0L, 0L,
                0L, 0L, 0L, 0L, 0L, 0L,
                0L, 0L, 0L,
                0L, 0L, 0L, 0L, 0L, 0L);
    }

    public record InstancedAdditiveSnapshot(
            long queuedBatches,
            long queuedInstances,
            long drawCalls,
            long fallbackBatches,
            long fallbackInstances,
            long overflowBatches,
            long overflowInstances,
            long currentFrameQueuedBatches,
            long currentFrameQueuedInstances,
            long currentFrameDrawCalls,
            long currentFrameFallbackBatches,
            long currentFrameFallbackInstances,
            long currentFrameOverflowBatches,
            long currentFrameOverflowInstances,
            long lastFrameQueuedBatches,
            long lastFrameQueuedInstances,
            long lastFrameDrawCalls,
            long lastFrameFallbackBatches,
            long lastFrameFallbackInstances,
            long lastFrameOverflowBatches,
            long lastFrameOverflowInstances) {

        public static final InstancedAdditiveSnapshot EMPTY = new InstancedAdditiveSnapshot(
                0L, 0L, 0L, 0L, 0L, 0L, 0L,
                0L, 0L, 0L, 0L, 0L, 0L, 0L,
                0L, 0L, 0L, 0L, 0L, 0L, 0L);
    }

    public record MdiAdditiveSnapshot(
            long eligibleBatches,
            long fallbackBatches,
            long drawCalls,
            long indirectCommands,
            long noSlotBatches,
            long noSlotInstances,
            long currentFrameEligibleBatches,
            long currentFrameFallbackBatches,
            long currentFrameDrawCalls,
            long currentFrameIndirectCommands,
            long currentFrameNoSlotBatches,
            long currentFrameNoSlotInstances,
            long lastFrameEligibleBatches,
            long lastFrameFallbackBatches,
            long lastFrameDrawCalls,
            long lastFrameIndirectCommands,
            long lastFrameNoSlotBatches,
            long lastFrameNoSlotInstances) {

        public static final MdiAdditiveSnapshot EMPTY = new MdiAdditiveSnapshot(
                0L, 0L, 0L, 0L, 0L, 0L,
                0L, 0L, 0L, 0L, 0L, 0L,
                0L, 0L, 0L, 0L, 0L, 0L);
    }

    public record ModelCacheSnapshot(
            int registeredModels,
            int loadedModels,
            int unloadedModels,
            int failedModels,
            int vboRequestedModels,
            int rawModelViews,
            int mixedModeModels,
            int smoothingDisabledModels,
            int allPreparedBatchModels,
            int groups,
            int faces,
            int faceVertices,
            int selectionCacheEntries,
            int selectionCacheEmptyEntries,
            int selectionCachePreparedEntries,
            int missingPartWarningEntries) {
    }

    public record RenderBackendCapabilities(
            boolean texturedPreparedBatches,
            boolean spritePreparedBatches,
            boolean untexturedPreparedBatches,
            boolean dynamicTexturePerDraw,
            boolean atlasSpriteRetargeting,
            boolean lightOverlayPerDraw,
            boolean uvTransformPerDraw,
            boolean legacyShadowPerDraw,
            boolean clippedFaces,
            boolean instancedDraws) {
    }

    public static final class TexturedPreparedSequence {
        private ExperimentalGpuPreparedRenderBackend optimizedBackend;
        private CpuPreparedRenderBackend cpuBackend;
        private PreparedBatch batch;
        private ResourceLocation textureLocation;
        private MultiBufferSource buffer;
        private int packedLight;
        private int packedOverlay;
        private int red;
        private int green;
        private int blue;
        private int alpha;
        private boolean legacyShadow;
        private boolean smoothing;
        private LegacyTexturedRenderMode renderMode;
        private UvTransform uvTransform;
        private RenderBackendFallbackReason fallbackReason = RenderBackendFallbackReason.NONE;

        public void render(PoseStack poseStack) {
            if (batch == null || batch.empty()) {
                return;
            }
            PoseStack.Pose pose = poseStack.last();
            Matrix4f position = pose.pose();
            Matrix3f normal = pose.normal();
            LegacyTexturedRenderMode alphaMode = renderModeForPose(renderMode, position).withAlpha(alpha);
            boolean consolidate = guiTriangleConsolidationAllowed(alphaMode, buffer);
            if (optimizedBackend != null && fallbackReason != RenderBackendFallbackReason.NONE) {
                optimizedBackend.recordGpuFallback(fallbackReason, batch.vertexCount(),
                        ExperimentalGpuPreparedRenderBackend.fallbackDetail("gpu-textured-sequence",
                                fallbackReason, batch, textureLocation, renderMode, 1));
            } else {
                cpuBackend.recordCpuFallback(fallbackReason, batch.vertexCount());
            }
            cpuBackend.recordTexturedBatch(batch.vertexCount(), textureLocation, alphaMode);
            List<PreparedVertex> quadVertices = batch.quadVertices();
            if (!quadVertices.isEmpty()) {
                cpuBackend.recordTexturedDrawCall();
                VertexConsumer quadConsumer = bufferedTexturedConsumer(alphaMode, textureLocation,
                        consolidate ? VertexFormat.Mode.TRIANGLES : VertexFormat.Mode.QUADS, buffer);
                emitTexturedPreparedVertices(consolidate ? GUI_VERTEX_CACHE.get().triangles(quadVertices) : quadVertices,
                        quadConsumer, position, normal, packedLight, packedOverlay,
                        red, green, blue, alpha, legacyShadow, smoothing, uvTransform);
            }
            List<PreparedVertex> triangleVertices = batch.triangleVertices();
            if (!triangleVertices.isEmpty()) {
                cpuBackend.recordTexturedDrawCall();
                VertexConsumer triangleConsumer = bufferedTexturedConsumer(alphaMode, textureLocation,
                        VertexFormat.Mode.TRIANGLES, buffer);
                emitTexturedPreparedVertices(triangleVertices, triangleConsumer, position, normal, packedLight,
                        packedOverlay, red, green, blue, alpha, legacyShadow, smoothing, uvTransform);
            }
        }

        public void clear() {
            optimizedBackend = null;
            cpuBackend = null;
            batch = null;
            textureLocation = null;
            buffer = null;
            renderMode = null;
            uvTransform = null;
            fallbackReason = RenderBackendFallbackReason.NONE;
        }

        private void prepare(ExperimentalGpuPreparedRenderBackend optimizedBackend,
                CpuPreparedRenderBackend cpuBackend, PreparedBatch batch, ResourceLocation textureLocation,
                MultiBufferSource buffer, int packedLight, int packedOverlay, int red, int green, int blue,
                int alpha, boolean legacyShadow, boolean smoothing, LegacyTexturedRenderMode renderMode,
                UvTransform uvTransform, RenderBackendFallbackReason fallbackReason) {
            this.optimizedBackend = optimizedBackend;
            this.cpuBackend = cpuBackend;
            this.batch = batch;
            this.textureLocation = textureLocation;
            this.buffer = buffer;
            this.packedLight = packedLight;
            this.packedOverlay = packedOverlay;
            this.red = red;
            this.green = green;
            this.blue = blue;
            this.alpha = alpha;
            this.legacyShadow = legacyShadow;
            this.smoothing = smoothing;
            this.renderMode = renderMode;
            this.uvTransform = uvTransform;
            this.fallbackReason = fallbackReason == null ? RenderBackendFallbackReason.NONE : fallbackReason;
        }
    }

    public enum RenderBackendFallbackReason {
        NONE,
        TEXTURED_CLIPPED,
        TEXTURED_SOURCE_FRAME,
        TEXTURED_DIRECT_QUAD,
        SPRITE_DIRECT_QUAD,
        BILLBOARD_DIRECT_QUAD,
        UNTEXTURED_CLIPPED,
        UNTEXTURED_DIRECT_QUAD,
        UNTEXTURED_DIRECT_QUADS,
        UNTEXTURED_DIRECT_VERTEX_COLOR_QUAD,
        UNTEXTURED_DIRECT_VERTEX_COLOR_TRIANGLE,
        UNTEXTURED_DIRECT_LINES,
        GPU_DISABLED,
        GPU_CALLER_OWNED_MODEL_VIEW,
        GPU_SHADER_ACTIVE,
        GPU_NOT_RENDER_THREAD,
        GPU_UNSUPPORTED_RENDER_MODE,
        GPU_UNSUPPORTED_DEPTH_WRITE_TRANSPARENT,
        GPU_UNSUPPORTED_GLINT,
        GPU_UNSUPPORTED_ALPHA,
        GPU_UNSUPPORTED_UV_TRANSFORM,
        GPU_LEGACY_SHADOW,
        GPU_SPRITE_UNSUPPORTED,
        GPU_UNTEXTURED_UNSUPPORTED,
        GPU_UPLOAD_FAILED,
        GPU_DRAW_FAILED,
        IRIS_SHADER_UNAVAILABLE,
        IRIS_COMPANION_UNSUPPORTED,
        IRIS_COMPANION_UPLOAD_FAILED,
        IRIS_COMPANION_DRAW_FAILED,
        MDI_UNAVAILABLE,
        MDI_NO_SLOT,
        INSTANCING_SHADER_UNAVAILABLE,
        INSTANCING_UPLOAD_FAILED,
        INSTANCING_DRAW_FAILED,
        GPU_CALLER_OWNED_BUFFER
    }

    public enum RenderBackendClearReason {
        RESOURCE_RELOAD,
        CLIENT_DISCONNECT,
        SHADER_RELOAD,
        MANUAL
    }

    public enum RenderBackendFlushStage {
        AFTER_ENTITIES,
        AFTER_BLOCK_ENTITIES,
        MANUAL
    }

    private static final class CacheMetrics {
        private long groupPreparedBuilds;
        private long groupPreparedVertices;
        private long allPreparedBatchBuilds;
        private long selectionCacheHits;
        private long selectionCacheMisses;
        private long selectionCacheClears;
        private long selectionCacheEmptyBuilds;
        private long selectionCachePreparedBatchBuilds;
        private long selectionHandleRefreshes;
        private long selectionHandleEmptyBuilds;
        private long selectionHandlePreparedBatchBuilds;

        private void recordGroupPrepared(int vertices) {
            groupPreparedBuilds++;
            groupPreparedVertices += vertices;
        }

        private void recordAllPreparedBatchBuild() {
            allPreparedBatchBuilds++;
        }

        private void recordSelectionCacheHit() {
            selectionCacheHits++;
        }

        private void recordSelectionCacheMiss() {
            selectionCacheMisses++;
        }

        private void recordSelectionCacheClear() {
            selectionCacheClears++;
        }

        private void recordSelectionCacheEmptyBuild() {
            selectionCacheEmptyBuilds++;
        }

        private void recordSelectionCachePreparedBatchBuild() {
            selectionCachePreparedBatchBuilds++;
        }

        private void recordSelectionHandleRefresh() {
            selectionHandleRefreshes++;
        }

        private void recordSelectionHandleEmptyBuild() {
            selectionHandleEmptyBuilds++;
        }

        private void recordSelectionHandlePreparedBatchBuild() {
            selectionHandlePreparedBatchBuilds++;
        }
    }

    private interface RenderBackend {
        void renderTextured(PreparedBatch batch, ResourceLocation textureLocation, PoseStack poseStack,
                MultiBufferSource buffer, int packedLight, int packedOverlay, int red, int green, int blue, int alpha,
                boolean legacyShadow, boolean smoothing, LegacyTexturedRenderMode renderMode, UvTransform uvTransform);

        void renderSprite(PreparedBatch batch, TextureAtlasSprite sprite, PoseStack poseStack, MultiBufferSource buffer,
                int packedLight, int packedOverlay, int red, int green, int blue, int alpha,
                boolean legacyShadow, boolean partBrightness, LegacyTexturedRenderMode renderMode,
                UvTransform uvTransform);

        void renderUntextured(PreparedBatch batch, PoseStack poseStack, MultiBufferSource buffer,
                int red, int green, int blue, int alpha, LegacyTexturedRenderMode renderMode);

        default boolean prepareTexturedCpuSequence(TexturedPreparedSequence sequence, PreparedBatch batch,
                ResourceLocation textureLocation, MultiBufferSource buffer, int packedLight, int packedOverlay,
                int red, int green, int blue, int alpha, boolean legacyShadow, boolean smoothing,
                LegacyTexturedRenderMode renderMode, UvTransform uvTransform,
                RenderBackendFallbackReason fallbackReason) {
            sequence.clear();
            return false;
        }

        default void renderTexturedTransient(PreparedBatch batch, ResourceLocation textureLocation,
                PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay,
                int red, int green, int blue, int alpha, boolean legacyShadow, boolean smoothing,
                LegacyTexturedRenderMode renderMode, UvTransform uvTransform,
                RenderBackendFallbackReason fallbackReason) {
            recordCpuFallback(fallbackReason, batch.vertexCount());
            renderTextured(batch, textureLocation, poseStack, buffer, packedLight, packedOverlay,
                    red, green, blue, alpha, legacyShadow, smoothing, renderMode, uvTransform);
        }

        default void renderUntexturedTransient(PreparedBatch batch, PoseStack poseStack, MultiBufferSource buffer,
                int red, int green, int blue, int alpha, LegacyTexturedRenderMode renderMode,
                RenderBackendFallbackReason fallbackReason) {
            recordCpuFallback(fallbackReason, batch.vertexCount());
            renderUntextured(batch, poseStack, buffer, red, green, blue, alpha, renderMode);
        }

        default void renderUntexturedVertexColorTransient(UntexturedVertexColorTransientQuad quad,
                PoseStack poseStack, MultiBufferSource buffer, LegacyTexturedRenderMode renderMode,
                RenderBackendFallbackReason fallbackReason) {
            recordCpuFallback(fallbackReason, 4);
            renderUntexturedVertexColorTransientCpu(quad, poseStack, buffer, renderMode);
        }

        default void renderUntexturedVertexColorTransientTriangle(UntexturedVertexColorTransientTriangle triangle,
                PoseStack poseStack, MultiBufferSource buffer, LegacyTexturedRenderMode renderMode,
                RenderBackendFallbackReason fallbackReason) {
            recordCpuFallback(fallbackReason, 3);
            renderUntexturedVertexColorTransientCpu(triangle, poseStack, buffer, renderMode);
        }

        default void renderUntexturedVertexColorTransientTriangles(
                List<UntexturedVertexColorTransientTriangle> triangles,
                PoseStack poseStack, MultiBufferSource buffer, LegacyTexturedRenderMode renderMode,
                RenderBackendFallbackReason fallbackReason) {
            recordCpuFallback(fallbackReason, triangles.size() * 3);
            renderUntexturedVertexColorTransientTrianglesCpu(triangles, poseStack, buffer, renderMode);
        }

        default void renderUntexturedLineTransient(List<UntexturedLineTransient> lines,
                PoseStack poseStack, MultiBufferSource buffer, LegacyTexturedRenderMode renderMode, float lineWidth,
                RenderBackendFallbackReason fallbackReason) {
            recordCpuFallback(fallbackReason, lines.size() * 2);
            renderUntexturedLineTransientCpu(lines, poseStack, buffer, renderMode, lineWidth);
        }

        default void clear(RenderBackendClearReason reason) {
        }

        default void flush(RenderBackendFlushStage stage) {
        }

        default void flush(RenderBackendFlushStage stage, Matrix4f projectionMatrix) {
            flush(stage);
        }

        default void recordCpuFallback(RenderBackendFallbackReason fallback, int vertices) {
        }

        default void endFrame() {
        }

        default void invalidateIrisCompanionShaderAttributeCaches() {
        }

        RenderBackendSnapshot snapshot();

        default RenderBackendAdditiveSnapshot additiveSnapshot() {
            return RenderBackendAdditiveSnapshot.EMPTY;
        }

        default RenderBackendInstancingSnapshot instancingSnapshot() {
            return RenderBackendInstancingSnapshot.EMPTY;
        }

        default RenderBackendIrisSnapshot irisSnapshot() {
            return RenderBackendIrisSnapshot.EMPTY;
        }
    }

    private static final class ExperimentalGpuPreparedRenderBackend implements RenderBackend {
        private static final int MAX_GPU_MESHES = 512;
        private static final int INSTANCED_VERTEX_STRIDE_BYTES = 44;
        private static final int[] NO_LIGHTMAP_SLOTS = new int[0];
        private static final Matrix4f OPTIMIZED_SHADER_IDENTITY = new Matrix4f();
        private static final ResourceLocation IRIS_UNTEXTURED_WHITE_TEXTURE =
                new ResourceLocation(HbmNtm.MOD_ID, "dynamic/iris_untextured_white");
        private static final RenderBackendCapabilities CAPABILITIES = new RenderBackendCapabilities(
                true,
                false,
                false,
                true,
                false,
                true,
                false,
                false,
                true,
                true);

        private final RenderBackend cpuFallback;
        private final Map<GpuMeshKey, GpuMesh> meshes = Collections.synchronizedMap(
                new LinkedHashMap<GpuMeshKey, GpuMesh>(MAX_GPU_MESHES + 1, 0.75F, true) {
                    @Override
                    protected boolean removeEldestEntry(Map.Entry<GpuMeshKey, GpuMesh> eldest) {
                        if (size() <= MAX_GPU_MESHES) {
                            return false;
                        }
                        closeLater(eldest.getValue());
                        return true;
                    }
                });
        private final Set<GpuMeshKey> failedKeys = ConcurrentHashMap.newKeySet();
        private final Map<IrisCompanionMeshKey, IrisCompanionMesh> irisMeshes = Collections.synchronizedMap(
                new LinkedHashMap<IrisCompanionMeshKey, IrisCompanionMesh>(MAX_GPU_MESHES + 1, 0.75F, true) {
                    @Override
                    protected boolean removeEldestEntry(Map.Entry<IrisCompanionMeshKey, IrisCompanionMesh> eldest) {
                        if (size() <= MAX_GPU_MESHES) {
                            return false;
                        }
                        closeIrisLater(eldest.getValue());
                        return true;
                    }
                });
        private final Set<IrisCompanionMeshKey> failedIrisKeys = ConcurrentHashMap.newKeySet();
        private final MdiIndexedAtlas mdiAtlas = new MdiIndexedAtlas();
        private final Map<InstancedMeshKey, InstancedMesh> instancedMeshes = Collections.synchronizedMap(
                new LinkedHashMap<InstancedMeshKey, InstancedMesh>(MAX_GPU_MESHES + 1, 0.75F, true) {
                    @Override
                    protected boolean removeEldestEntry(Map.Entry<InstancedMeshKey, InstancedMesh> eldest) {
                        if (size() <= MAX_GPU_MESHES) {
                            return false;
                        }
                        closeInstancedAndEvictMdiLater(eldest.getValue());
                        return true;
                    }
                });
        private final Set<InstancedMeshKey> failedInstancedKeys = ConcurrentHashMap.newKeySet();
        private final InstancedMeshKeyCache instancedMeshKeys = new InstancedMeshKeyCache();
        private final Object2ObjectLinkedOpenCustomHashMap<InstancedBatch, InstancedBatch> pendingInstancedBatches =
                new Object2ObjectLinkedOpenCustomHashMap<>(InstancedBatch.KEY_STRATEGY);
        private final InstancedBatchArena instancedBatchArena = new InstancedBatchArena();
        private final InstancedBatch instancedBatchLookup = new InstancedBatch();
        private final java.util.IdentityHashMap<InstancedMesh, InstancedBatch> pendingInstancedIdentityBatches =
                new java.util.IdentityHashMap<>();
        private final InstancedInstanceArena instancedInstanceArena = new InstancedInstanceArena();
        private final InstancedInstanceArena orderedInstanceArena = new InstancedInstanceArena();
        private final InstancedBatch orderedInstanceBatch = new InstancedBatch();
        private final Map<IrisCompanionQueueKey, IrisCompanionQueuedBatch> pendingIrisCompanionBatches =
                new LinkedHashMap<>();
        private final List<MachineOverlay> pendingMachineOverlays = new ArrayList<>();
        private OrderedOpaqueTarget pendingMachineCutout;
        private final List<InstancedBatch> instancedFlushScratch = new ArrayList<>();
        private final List<IrisCompanionQueuedBatch> irisCompanionFlushScratch = new ArrayList<>();
        private final IrisCompanionInstancePool irisCompanionInstancePool = new IrisCompanionInstancePool();
        private IrisRenderBatchKey lastIrisRenderBatchKey;
        private final List<IrisCompanionMesh> irisTransientFlushMeshes = new ArrayList<>();
        private static final int MAX_RETAINED_IRIS_DYNAMIC_MESHES = 32;
        private static final long MAX_RETAINED_IRIS_DYNAMIC_BYTES = 8L * 1024L * 1024L;
        private final List<IrisCompanionMesh> irisDynamicMeshPool = new ArrayList<>();
        private long irisDynamicMeshPoolBytes;
        private long irisDynamicMeshPoolGeneration;
        private long irisDynamicMeshPoolReuses;
        private long irisDynamicMeshPoolRetains;
        private final List<IrisCompanionQueuedDraw> irisNormalAlphaDrawScratch = new ArrayList<>();
        private static final int MAX_RETAINED_IRIS_QUEUED_POSITIONS = 4;
        private final ArrayDeque<Matrix4f> irisQueuedPositions = new ArrayDeque<>();
        private final List<MdiPreparedGroup> mdiPreparedGroupScratch = new ArrayList<>();
        private final List<InstancedBatch> mdiPreparedBatchScratch = new ArrayList<>();
        private final List<InstancedBatch> mdiNoSlotBatchScratch = new ArrayList<>();
        private final List<InstancedBatch> mdiEligibleBatchScratch = new ArrayList<>();
        private final Map<MdiDrawGroupKey, MdiDrawGroup> mdiDrawGroupScratch = new LinkedHashMap<>();
        private final List<MdiDrawGroup> mdiDrawGroupPool = new ArrayList<>();
        private final Set<InstancedInstance> instancedDuplicateScratch = new ObjectOpenHashSet<>();
        private final InstancedDuplicateFilter instancedDuplicateFilter = new InstancedDuplicateFilter();
        private final Set<IrisCompanionQueuedInstance> irisCompanionDuplicateScratch = new HashSet<>();
        private final Set<InstancedBatch> mdiDrawnBatchScratch = new HashSet<>();
        private PreparedBatch lastInstancedMeshBatch;
        private VertexFormat.Mode lastInstancedMeshSourceMode;
        private boolean lastInstancedMeshSmoothing;
        private GpuMeshKind lastInstancedMeshKind;
        private TextureAtlasSprite lastInstancedMeshSprite;
        private List<PreparedVertex> lastInstancedMeshVertices;
        private InstancedMesh lastInstancedMesh;
        private InstancedBatch lastPendingInstancedBatch;
        private InstancedMesh lastPendingInstancedMesh;
        private ResourceLocation lastPendingInstancedTexture;
        private LegacyTexturedRenderMode lastPendingInstancedRenderMode;
        private final IrisCompanionQueueKeyCache irisCompanionQueueKeys = new IrisCompanionQueueKeyCache();
        private IrisCompanionQueuedBatch lastPendingIrisCompanionBatch;
        private GpuMeshKind lastPendingIrisCompanionKind;
        private String lastPendingIrisCompanionStablePartKey;
        private PreparedGeometryKey lastPendingIrisCompanionGeometryKey;
        private TextureAtlasSprite lastPendingIrisCompanionSprite;
        private int lastPendingIrisCompanionSourceVertices;
        private VertexFormat.Mode lastPendingIrisCompanionSourceMode;
        private boolean lastPendingIrisCompanionSmoothing;
        private UvTransform lastPendingIrisCompanionUvTransform;
        private ResourceLocation lastPendingIrisCompanionTexture;
        private LegacyTexturedRenderMode lastPendingIrisCompanionRenderMode;
        private int mdiDrawGroupPoolCursor;
        private int[] irisQueuedLightmapSlotScratch = NO_LIGHTMAP_SLOTS;
        private ByteBuffer instancedUploadScratch;
        // BufferBuilder allocates through MemoryTracker.malloc and has no close() method. Keep one
        // reusable builder per upload family instead of leaking a native allocation on every draw.
        private BufferBuilder gpuUploadBuilder;
        private BufferBuilder irisUploadBuilder;
        private final AtomicLong gpuBufferBytes = new AtomicLong();
        private final AtomicLong gpuUploadAttempts = new AtomicLong();
        private final AtomicLong gpuUploadFailures = new AtomicLong();
        private long gpuDrawCalls;
        private long gpuFallbackBatches;
        private long gpuFallbackVertices;
        private final AtomicLong irisMeshBytes = new AtomicLong();
        private long irisEligibleBatches;
        private long irisDrawCalls;
        private long irisShadowDrawCalls;
        private long irisFallbackBatches;
        private long irisFallbackVertices;
        private final AtomicLong irisUploadAttempts = new AtomicLong();
        private final AtomicLong irisUploadFailures = new AtomicLong();
        private long irisLightmapStorageFailures;
        private long irisLightmapSlotReuses;
        private long irisLightmapSlotUploads;
        private long irisLightmapStagingFallbacks;
        private long irisShaderAttributeCacheHits;
        private long irisShaderAttributeCacheMisses;
        private long irisShaderAttributeGenerationInvalidations;
        private long irisShaderAttributePrimedSkips;
        private long irisShaderAttributeVaoBindFailures;
        private long currentFrameIrisEligibleBatches;
        private long currentFrameIrisDrawCalls;
        private long currentFrameIrisShadowDrawCalls;
        private long currentFrameIrisFallbackBatches;
        private long currentFrameIrisFallbackVertices;
        private long currentFrameIrisLightmapStorageFailures;
        private long currentFrameIrisLightmapSlotReuses;
        private long currentFrameIrisLightmapSlotUploads;
        private long currentFrameIrisLightmapStagingFallbacks;
        private long currentFrameIrisShaderAttributeCacheHits;
        private long currentFrameIrisShaderAttributeCacheMisses;
        private long currentFrameIrisShaderAttributeGenerationInvalidations;
        private long currentFrameIrisShaderAttributePrimedSkips;
        private long currentFrameIrisShaderAttributeVaoBindFailures;
        private long lastFrameIrisEligibleBatches;
        private long lastFrameIrisDrawCalls;
        private long lastFrameIrisShadowDrawCalls;
        private long lastFrameIrisFallbackBatches;
        private long lastFrameIrisFallbackVertices;
        private long lastFrameIrisLightmapStorageFailures;
        private long lastFrameIrisLightmapSlotReuses;
        private long lastFrameIrisLightmapSlotUploads;
        private long lastFrameIrisLightmapStagingFallbacks;
        private long lastFrameIrisShaderAttributeCacheHits;
        private long lastFrameIrisShaderAttributeCacheMisses;
        private long lastFrameIrisShaderAttributeGenerationInvalidations;
        private long lastFrameIrisShaderAttributePrimedSkips;
        private long lastFrameIrisShaderAttributeVaoBindFailures;
        private long irisQueuedBatches;
        private long irisQueuedInstances;
        private long irisQueuedFlushes;
        private long irisQueuedDrawCalls;
        private long irisQueuedFallbackBatches;
        private long irisQueuedFallbackInstances;
        private long irisQueuedDuplicateInstances;
        private long currentFrameIrisQueuedBatches;
        private long currentFrameIrisQueuedInstances;
        private long currentFrameIrisQueuedFlushes;
        private long currentFrameIrisQueuedDrawCalls;
        private long currentFrameIrisQueuedFallbackBatches;
        private long currentFrameIrisQueuedFallbackInstances;
        private long currentFrameIrisQueuedDuplicateInstances;
        private long lastFrameIrisQueuedBatches;
        private long lastFrameIrisQueuedInstances;
        private long lastFrameIrisQueuedFlushes;
        private long lastFrameIrisQueuedDrawCalls;
        private long lastFrameIrisQueuedFallbackBatches;
        private long lastFrameIrisQueuedFallbackInstances;
        private long lastFrameIrisQueuedDuplicateInstances;
        private long instancedQueuedBatches;
        private long instancedQueuedInstances;
        private long instancedFlushes;
        private long instancedDrawCalls;
        private long instancedFallbackBatches;
        private long instancedFallbackInstances;
        private long instancedOverflowBatches;
        private long instancedOverflowInstances;
        private long instancedDuplicateInstances;
        private long optimizedFlushCalls;
        private long optimizedDuplicateFlushCalls;
        private long optimizedDuplicatePresentSkips;
        private long optimizedFlushNanos;
        private long optimizedDrawStateRestoreFailures;
        private long staleInstancedBatches;
        private long staleInstancedInstances;
        private long staleIrisCompanionBatches;
        private long staleIrisCompanionInstances;
        private long instancedAdditiveQueuedBatches;
        private long instancedAdditiveQueuedInstances;
        private long instancedAdditiveDrawCalls;
        private long instancedAdditiveFallbackBatches;
        private long instancedAdditiveFallbackInstances;
        private long instancedAdditiveOverflowBatches;
        private long instancedAdditiveOverflowInstances;
        private long mdiEligibleFlushes;
        private long mdiEligibleBatches;
        private long mdiFallbackFlushes;
        private long mdiFallbackBatches;
        private long mdiDrawCalls;
        private long mdiMultiDrawCalls;
        private long mdiIndirectCommands;
        private long mdiNoSlotBatches;
        private long mdiNoSlotInstances;
        private long mdiPartialDrawFailures;
        private long mdiStalePreparedGroups;
        private long mdiStalePreparedCommands;
        private long mdiDispatchDisableEvents;
        private long mdiAtlasRepackFailures;
        private long mdiAtlasInitFailures;
        private long mdiAdditiveEligibleBatches;
        private long mdiAdditiveFallbackBatches;
        private long mdiAdditiveDrawCalls;
        private long mdiAdditiveIndirectCommands;
        private long mdiAdditiveNoSlotBatches;
        private long mdiAdditiveNoSlotInstances;
        private long currentFrameMdiEligibleFlushes;
        private long currentFrameMdiEligibleBatches;
        private long currentFrameMdiFallbackFlushes;
        private long currentFrameMdiFallbackBatches;
        private long currentFrameMdiDrawCalls;
        private long currentFrameMdiMultiDrawCalls;
        private long currentFrameMdiIndirectCommands;
        private long currentFrameMdiNoSlotBatches;
        private long currentFrameMdiNoSlotInstances;
        private long currentFrameMdiPartialDrawFailures;
        private long currentFrameMdiStalePreparedGroups;
        private long currentFrameMdiStalePreparedCommands;
        private long currentFrameMdiDispatchDisableEvents;
        private long currentFrameMdiAtlasRepackFailures;
        private long currentFrameMdiAtlasInitFailures;
        private long currentFrameOptimizedDrawStateRestoreFailures;
        private long currentFrameMdiAdditiveEligibleBatches;
        private long currentFrameMdiAdditiveFallbackBatches;
        private long currentFrameMdiAdditiveDrawCalls;
        private long currentFrameMdiAdditiveIndirectCommands;
        private long currentFrameMdiAdditiveNoSlotBatches;
        private long currentFrameMdiAdditiveNoSlotInstances;
        private long lastFrameMdiEligibleFlushes;
        private long lastFrameMdiEligibleBatches;
        private long lastFrameMdiFallbackFlushes;
        private long lastFrameMdiFallbackBatches;
        private long lastFrameMdiDrawCalls;
        private long lastFrameMdiMultiDrawCalls;
        private long lastFrameMdiIndirectCommands;
        private long lastFrameMdiNoSlotBatches;
        private long lastFrameMdiNoSlotInstances;
        private long lastFrameMdiPartialDrawFailures;
        private long lastFrameMdiStalePreparedGroups;
        private long lastFrameMdiStalePreparedCommands;
        private long lastFrameMdiDispatchDisableEvents;
        private long lastFrameMdiAtlasRepackFailures;
        private long lastFrameMdiAtlasInitFailures;
        private long lastFrameOptimizedDrawStateRestoreFailures;
        private long lastFrameMdiAdditiveEligibleBatches;
        private long lastFrameMdiAdditiveFallbackBatches;
        private long lastFrameMdiAdditiveDrawCalls;
        private long lastFrameMdiAdditiveIndirectCommands;
        private long lastFrameMdiAdditiveNoSlotBatches;
        private long lastFrameMdiAdditiveNoSlotInstances;
        private long currentFrameInstancedQueuedBatches;
        private long currentFrameInstancedQueuedInstances;
        private long currentFrameInstancedDrawCalls;
        private long currentFrameInstancedFallbackBatches;
        private long currentFrameInstancedFallbackInstances;
        private long currentFrameInstancedOverflowBatches;
        private long currentFrameInstancedOverflowInstances;
        private long currentFrameInstancedDuplicateInstances;
        private long currentFrameOptimizedFlushCalls;
        private long currentFrameOptimizedDuplicateFlushCalls;
        private long currentFrameOptimizedDuplicatePresentSkips;
        private long currentFrameOptimizedAfterBlockEntityPresents;
        private long currentFrameOptimizedAfterEntityPresents;
        private long currentFrameOptimizedFlushNanos;
        private long currentFrameStaleInstancedBatches;
        private long currentFrameStaleInstancedInstances;
        private long currentFrameStaleIrisCompanionBatches;
        private long currentFrameStaleIrisCompanionInstances;
        private long currentFrameInstancedAdditiveQueuedBatches;
        private long currentFrameInstancedAdditiveQueuedInstances;
        private long currentFrameInstancedAdditiveDrawCalls;
        private long currentFrameInstancedAdditiveFallbackBatches;
        private long currentFrameInstancedAdditiveFallbackInstances;
        private long currentFrameInstancedAdditiveOverflowBatches;
        private long currentFrameInstancedAdditiveOverflowInstances;
        private long lastFrameInstancedQueuedBatches;
        private long lastFrameInstancedQueuedInstances;
        private long lastFrameInstancedDrawCalls;
        private long lastFrameInstancedFallbackBatches;
        private long lastFrameInstancedFallbackInstances;
        private long lastFrameInstancedOverflowBatches;
        private long lastFrameInstancedOverflowInstances;
        private long lastFrameInstancedDuplicateInstances;
        private long lastFrameOptimizedFlushCalls;
        private long lastFrameOptimizedDuplicateFlushCalls;
        private long lastFrameOptimizedDuplicatePresentSkips;
        private long lastFrameOptimizedFlushNanos;
        private long lastFrameStaleInstancedBatches;
        private long lastFrameStaleInstancedInstances;
        private long lastFrameStaleIrisCompanionBatches;
        private long lastFrameStaleIrisCompanionInstances;
        private long lastFrameInstancedAdditiveQueuedBatches;
        private long lastFrameInstancedAdditiveQueuedInstances;
        private long lastFrameInstancedAdditiveDrawCalls;
        private long lastFrameInstancedAdditiveFallbackBatches;
        private long lastFrameInstancedAdditiveFallbackInstances;
        private long lastFrameInstancedAdditiveOverflowBatches;
        private long lastFrameInstancedAdditiveOverflowInstances;
        private long currentFrameGpuDrawCalls;
        private long currentFrameGpuFallbackBatches;
        private long currentFrameGpuFallbackVertices;
        private long lastFrameGpuDrawCalls;
        private long lastFrameGpuFallbackBatches;
        private long lastFrameGpuFallbackVertices;
        private volatile RenderBackendFallbackReason lastGpuFallbackReason = RenderBackendFallbackReason.NONE;
        private volatile String lastGpuFallbackDetail = NO_FALLBACK_DETAIL;
        private volatile boolean mdiCapsResolved;
        private volatile boolean mdiDrawIndirectSupported;
        private volatile boolean mdiMultiDrawIndirectSupported;
        private volatile boolean mdiBaseInstanceSupported;
        private volatile boolean mdiCoreDrawElementsIndirectSupported;
        private volatile boolean mdiArbDrawElementsIndirectSupported;
        private volatile boolean mdiCoreMultiDrawElementsIndirectSupported;
        private volatile boolean mdiArbMultiDrawElementsIndirectSupported;
        private volatile boolean mdiCommandMemoryBarrierSupported;
        private volatile boolean mdiDispatchDisabled;
        private ShaderInstance optimizedUniformShader;
        private int optimizedUniformProgram = -1;
        private long optimizedUniformPipelineGeneration = -1L;
        private Uniform optimizedProjMatUniform;
        private Uniform optimizedModelViewUniform;
        private Uniform optimizedFogStartUniform;
        private Uniform optimizedFogEndUniform;
        private Uniform optimizedFogColorUniform;
        private Uniform optimizedFadeAlphaUniform;
        private ShaderInstance optimizedUniformValueShader;
        private int optimizedUniformValueProgram = -1;
        private long optimizedUniformValuePipelineGeneration = -1L;
        private final Matrix4f optimizedLastProjectionMatrix = new Matrix4f();
        private boolean optimizedProjectionUniformValid;
        private boolean optimizedModelViewIdentityUniformValid;
        private boolean optimizedFogStartUniformValid;
        private boolean optimizedFogEndUniformValid;
        private boolean optimizedFogColorUniformValid;
        private boolean optimizedFadeAlphaOneUniformValid;
        private float optimizedLastFogStart;
        private float optimizedLastFogEnd;
        private int optimizedLastFogColorRed = Integer.MIN_VALUE;
        private int optimizedLastFogColorGreen = Integer.MIN_VALUE;
        private int optimizedLastFogColorBlue = Integer.MIN_VALUE;
        private int optimizedLastFogColorAlpha = Integer.MIN_VALUE;
        private RenderBackendFallbackReason lastInstancedQueueFallbackReason = RenderBackendFallbackReason.NONE;
        private RenderBackendFallbackReason lastIrisCompanionFallbackReason = RenderBackendFallbackReason.NONE;
        private boolean warnedGpuMeshOffThreadUpload;
        private boolean warnedGpuMeshGlUnavailableUpload;
        private boolean warnedInstancedOffThreadUpload;
        private boolean warnedInstancedGlUnavailableUpload;
        private boolean warnedIrisCompanionOffThreadUpload;
        private boolean warnedIrisCompanionGlUnavailableUpload;
        private static volatile boolean irisUntexturedWhiteTextureRegistered;

        private ExperimentalGpuPreparedRenderBackend(RenderBackend cpuFallback) {
            this.cpuFallback = cpuFallback;
        }

        @Override
        public boolean prepareTexturedCpuSequence(TexturedPreparedSequence sequence, PreparedBatch batch,
                ResourceLocation textureLocation, MultiBufferSource buffer, int packedLight, int packedOverlay,
                int red, int green, int blue, int alpha, boolean legacyShadow, boolean smoothing,
                LegacyTexturedRenderMode renderMode, UvTransform uvTransform,
                RenderBackendFallbackReason fallbackReason) {
            if (cpuFallback instanceof CpuPreparedRenderBackend cpu) {
                sequence.prepare(this, cpu, batch, textureLocation, buffer, packedLight, packedOverlay, red, green,
                        blue, alpha, legacyShadow, smoothing, renderMode, uvTransform, fallbackReason);
                return true;
            }
            sequence.clear();
            return false;
        }

        private static ResourceLocation irisUntexturedWhiteTexture() {
            if (!irisUntexturedWhiteTextureRegistered) {
                NativeImage image = new NativeImage(1, 1, false);
                image.setPixelRGBA(0, 0, 0xFFFFFFFF);
                Minecraft.getInstance().getTextureManager().register(IRIS_UNTEXTURED_WHITE_TEXTURE,
                        new DynamicTexture(image));
                irisUntexturedWhiteTextureRegistered = true;
            }
            return IRIS_UNTEXTURED_WHITE_TEXTURE;
        }

        // Dynamic UVs and clipped geometry cannot use the ordinary instanced mesh cache.
        // Drawing them immediately would blend against the world before the queued machine body.
        private boolean needsMachineOverlayTail(MultiBufferSource buffer, LegacyTexturedRenderMode mode) {
            return supportsInstancedTail(mode)
                    && (!pendingInstancedBatches.isEmpty() || !pendingIrisCompanionBatches.isEmpty())
                    && HbmRenderFrameCulling.inMachineRendererScope() && HbmRenderFrameFlags.canDefer(buffer)
                    && !LegacyItemRenderContext.isActive() && !LegacyModelViewRenderContext.isActive()
                    && !HbmShaderCompatibilityDetector.isRenderingShadowPass();
        }

        private record MachineOverlay(int priority, float distanceSq, Runnable draw) { }

        private boolean deferDynamicUv(MultiBufferSource buffer, LegacyTexturedRenderMode mode, UvTransform uv) {
            // Iris already sorts normal alpha with its other companion meshes, including dynamic UVs.
            return !uv.gpuMeshCacheable() && needsMachineOverlayTail(buffer, mode)
                    && !(HbmRenderFrameFlags.current().shaderPackDetected() && supportsIrisCompanionNormalAlphaTail(mode));
        }

        private void deferMachineOverlay(PoseStack pose, LegacyTexturedRenderMode mode, Consumer<PoseStack> draw) {
            // Both the BER and the presenter release their scratch poses on return.
            PoseStack snapshot = new PoseStack();
            snapshot.last().pose().set(pose.last().pose());
            snapshot.last().normal().set(pose.last().normal());
            pendingMachineOverlays.add(new MachineOverlay(instancedTailPriority(mode),
                    viewSortDepthSq(snapshot.last().pose()),
                    HbmRenderFrameCulling.captureMachineRendererSubmissionScope(() -> draw.accept(snapshot))));
        }

        private void flushMachineOverlays() {
            if (pendingMachineOverlays.isEmpty()) return;
            // Both GPU queues are drained now. Reuse the original transient draw and its failure fallback.
            pendingMachineOverlays.sort((a, b) -> a.priority != b.priority
                    ? Integer.compare(a.priority, b.priority) : Float.compare(b.distanceSq, a.distanceSq));
            for (MachineOverlay overlay : pendingMachineOverlays) overlay.draw.run();
            pendingMachineOverlays.clear();
            HbmIrisRenderBatch.closePersistentIfActive();
        }

        @Override
        public void renderTextured(PreparedBatch batch, ResourceLocation textureLocation, PoseStack poseStack,
                MultiBufferSource buffer, int packedLight, int packedOverlay, int red, int green, int blue, int alpha,
                boolean legacyShadow, boolean smoothing, LegacyTexturedRenderMode renderMode, UvTransform uvTransform) {
            if (deferDynamicUv(buffer, renderMode, uvTransform)) {
                deferMachineOverlay(poseStack, renderMode, pose -> renderTextured(batch, textureLocation, pose,
                        buffer, packedLight, packedOverlay, red, green, blue, alpha, legacyShadow, smoothing,
                        renderMode, uvTransform));
                return;
            }
            RenderBackendFallbackReason fallback = unsupportedTexturedReason(batch, alpha, legacyShadow, renderMode, uvTransform);
            if (fallback != RenderBackendFallbackReason.NONE) {
                renderTexturedCpuFallback(fallback, batch, textureLocation, poseStack, buffer, packedLight, packedOverlay,
                        red, green, blue, alpha, legacyShadow, smoothing, renderMode, uvTransform);
                return;
            }
            LegacyTexturedRenderMode alphaMode = renderModeForPose(renderMode, poseStack.last().pose()).withAlpha(alpha);
            boolean instancedOnlyMode = requiresInstancedGpuPath(alphaMode);
            HbmRenderFrameFlags.Snapshot flags = HbmRenderFrameFlags.current();
            // Both instancing and Iris retain the source for a possible CPU replay at flush.
            if (!HbmRenderFrameFlags.canDefer(buffer) && !flags.shaderShadowPass() && flags.frameGeneration() != 0L) {
                renderTexturedStaticFadeCpuFallback(RenderBackendFallbackReason.GPU_CALLER_OWNED_BUFFER,
                        batch, textureLocation, poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha,
                        legacyShadow, smoothing, renderMode, uvTransform);
                return;
            }
            try {
                if (canUseIrisGlintTransientCompanionPath(flags, alphaMode, alpha, legacyShadow)) {
                    try {
                        if (drawIrisTransientCompanionBatch(batch, null, textureLocation, poseStack, packedLight,
                                packedOverlay, red, green, blue, alpha, smoothing, alphaMode, uvTransform,
                                GpuMeshKind.TEXTURED)) {
                            return;
                        }
                    } catch (RuntimeException exception) {
                        recordIrisFallback(RenderBackendFallbackReason.IRIS_COMPANION_DRAW_FAILED,
                                batch.vertexCount());
                        HbmNtm.LOGGER.debug("Failed to draw legacy OBJ Iris glint transient companion mesh",
                                exception);
                    }
                    renderTexturedIrisCompanionCpuFallback(irisCompanionFallbackReason(
                            RenderBackendFallbackReason.IRIS_COMPANION_DRAW_FAILED), batch,
                            textureLocation, poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha,
                            legacyShadow, smoothing, renderMode, uvTransform);
                    return;
                }
                if (canUseIrisDynamicUvTransientCompanionPath(flags, alphaMode, alpha, legacyShadow, uvTransform)) {
                    if (!HbmShaderCompatibilityDetector.isRenderingShadowPass()
                            && supportsIrisCompanionNormalAlphaTail(alphaMode)
                            && queueIrisCompanion(batch, textureLocation, poseStack, buffer, packedLight, packedOverlay,
                                    red, green, blue, alpha, smoothing, alphaMode, uvTransform)) {
                        return;
                    }
                    try {
                        if (drawIrisTransientCompanionBatch(batch, null, textureLocation, poseStack, packedLight,
                                packedOverlay, red, green, blue, alpha, smoothing, alphaMode, uvTransform,
                                GpuMeshKind.TEXTURED)) {
                            return;
                        }
                    } catch (RuntimeException exception) {
                        recordIrisFallback(RenderBackendFallbackReason.IRIS_COMPANION_DRAW_FAILED,
                                batch.vertexCount());
                        HbmNtm.LOGGER.debug("Failed to draw legacy OBJ Iris dynamic-UV transient companion mesh",
                                exception);
                    }
                    renderTexturedIrisCompanionCpuFallback(irisCompanionFallbackReason(
                            RenderBackendFallbackReason.IRIS_COMPANION_DRAW_FAILED), batch,
                            textureLocation, poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha,
                            legacyShadow, smoothing, renderMode, uvTransform);
                    return;
                }
                if (canQueueIrisCompanionPath(flags, alphaMode, alpha, legacyShadow, uvTransform)) {
                    if (queueIrisCompanion(batch, textureLocation, poseStack, buffer, packedLight, packedOverlay,
                            red, green, blue, alpha, smoothing, alphaMode, uvTransform)) {
                        return;
                    }
                    renderTexturedIrisCompanionCpuFallback(RenderBackendFallbackReason.IRIS_COMPANION_UPLOAD_FAILED, batch,
                            textureLocation, poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha,
                            legacyShadow, smoothing, renderMode, uvTransform);
                    return;
                }
                if (canUseIrisSingleMeshPath(flags, alphaMode, alpha, legacyShadow, uvTransform)) {
                    boolean irisShadowPass = HbmShaderCompatibilityDetector.isRenderingShadowPass();
                    try {
                        if (drawIrisCompanionBatch(batch, textureLocation, poseStack, packedLight, packedOverlay,
                                red, green, blue, alpha, smoothing, alphaMode, uvTransform, irisShadowPass)) {
                            return;
                        }
                    } catch (RuntimeException exception) {
                        recordIrisFallback(RenderBackendFallbackReason.IRIS_COMPANION_DRAW_FAILED,
                                batch.vertexCount());
                        HbmNtm.LOGGER.debug("Failed to draw legacy OBJ Iris companion mesh", exception);
                    }
                    renderTexturedIrisCompanionCpuFallback(irisCompanionFallbackReason(
                            RenderBackendFallbackReason.IRIS_COMPANION_DRAW_FAILED), batch,
                            textureLocation, poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha,
                            legacyShadow, smoothing, renderMode, uvTransform);
                    return;
                }
                if (canUseTransientTexturedSingleMeshPath(flags, alphaMode, alpha, legacyShadow, uvTransform)) {
                    try {
                        if (drawTransientTexturedSingleMesh(batch, textureLocation, poseStack, packedLight,
                                packedOverlay, red, green, blue, alpha, smoothing, alphaMode, uvTransform)) {
                            return;
                        }
                    } catch (RuntimeException exception) {
                        renderTexturedStaticFadeCpuFallback(RenderBackendFallbackReason.GPU_DRAW_FAILED, batch,
                                textureLocation, poseStack, buffer, packedLight, packedOverlay, red, green, blue,
                                alpha, legacyShadow, smoothing, renderMode, uvTransform);
                        return;
                    }
                    renderTexturedStaticFadeCpuFallback(RenderBackendFallbackReason.GPU_UPLOAD_FAILED, batch,
                            textureLocation, poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha,
                            legacyShadow, smoothing, renderMode, uvTransform);
                    return;
                }
                if (flags.instancingEnabled() && canUseInstancedPath(alphaMode)) {
                    if (queueInstanced(batch, textureLocation, poseStack, buffer, packedLight, packedOverlay, red, green, blue,
                            alpha, smoothing, alphaMode, uvTransform, flags.useSlicedLight())) {
                        return;
                    }
                }
                if (!uvTransform.gpuMeshCacheable()) {
                    renderTexturedCpuFallback(RenderBackendFallbackReason.GPU_UNSUPPORTED_UV_TRANSFORM, batch,
                            textureLocation, poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha,
                            legacyShadow, smoothing, renderMode, uvTransform);
                    return;
                }
                if (instancedOnlyMode) {
                    renderTexturedCpuFallback(instancedQueueFallbackReason(
                            RenderBackendFallbackReason.INSTANCING_UPLOAD_FAILED), batch, textureLocation,
                            poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha, legacyShadow,
                            smoothing, renderMode, uvTransform);
                    return;
                }
                boolean drew = false;
                if (!batch.quadVertices().isEmpty()) {
                    GpuMesh mesh = meshFor(batch, VertexFormat.Mode.QUADS, packedLight, packedOverlay, red, green, blue,
                            alpha, smoothing, uvTransform, batch.quadVertices());
                    drawMesh(mesh, alphaMode.renderType(textureLocation, VertexFormat.Mode.QUADS), poseStack);
                    drew = true;
                }
                if (!batch.triangleVertices().isEmpty()) {
                    GpuMesh mesh = meshFor(batch, VertexFormat.Mode.TRIANGLES, packedLight, packedOverlay, red, green,
                            blue, alpha, smoothing, uvTransform, batch.triangleVertices());
                    drawMesh(mesh, alphaMode.renderType(textureLocation, VertexFormat.Mode.TRIANGLES), poseStack);
                    drew = true;
                }
                if (!drew) {
                    renderTexturedCpuFallback(RenderBackendFallbackReason.GPU_UPLOAD_FAILED, batch, textureLocation,
                            poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha, legacyShadow,
                            smoothing, renderMode, uvTransform);
                }
            } catch (RuntimeException exception) {
                renderTexturedCpuFallback(RenderBackendFallbackReason.GPU_DRAW_FAILED, batch, textureLocation, poseStack,
                        buffer, packedLight, packedOverlay, red, green, blue, alpha, legacyShadow, smoothing,
                        renderMode, uvTransform);
            }
        }

        @Override
        public void renderSprite(PreparedBatch batch, TextureAtlasSprite sprite, PoseStack poseStack,
                MultiBufferSource buffer, int packedLight, int packedOverlay, int red, int green, int blue, int alpha,
                boolean legacyShadow, boolean partBrightness, LegacyTexturedRenderMode renderMode,
                UvTransform uvTransform) {
            if (batch.empty()) {
                return;
            }
            if (deferDynamicUv(buffer, renderMode, uvTransform)) {
                deferMachineOverlay(poseStack, renderMode, pose -> renderSprite(batch, sprite, pose,
                        buffer, packedLight, packedOverlay, red, green, blue, alpha, legacyShadow, partBrightness,
                        renderMode, uvTransform));
                return;
            }
            RenderBackendFallbackReason fallback = unsupportedSpriteReason(batch, alpha, legacyShadow, renderMode,
                    uvTransform);
            if (fallback != RenderBackendFallbackReason.NONE) {
                renderSpriteCpuFallback(fallback, batch, sprite, poseStack, buffer, packedLight, packedOverlay,
                        red, green, blue, alpha, legacyShadow, partBrightness, renderMode, uvTransform);
                return;
            }
            LegacyTexturedRenderMode alphaMode = renderModeForPose(renderMode, poseStack.last().pose())
                    .withAlpha(alpha);
            boolean instancedOnlyMode = requiresInstancedGpuPath(alphaMode);
            HbmRenderFrameFlags.Snapshot flags = HbmRenderFrameFlags.current();
            if (!HbmRenderFrameFlags.canDefer(buffer) && !flags.shaderShadowPass() && flags.frameGeneration() != 0L) {
                renderSpriteStaticFadeCpuFallback(RenderBackendFallbackReason.GPU_CALLER_OWNED_BUFFER,
                        batch, sprite, poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha,
                        legacyShadow, partBrightness, renderMode, uvTransform);
                return;
            }
            try {
                if (canUseIrisDynamicUvTransientCompanionPath(flags, alphaMode, alpha, legacyShadow, uvTransform)) {
                    if (!HbmShaderCompatibilityDetector.isRenderingShadowPass()
                            && supportsIrisCompanionNormalAlphaTail(alphaMode)
                            && queueIrisCompanionSprite(batch, sprite, poseStack, buffer, packedLight, packedOverlay,
                                    red, green, blue, alpha, alphaMode, uvTransform)) {
                        return;
                    }
                    try {
                        if (drawIrisTransientCompanionBatch(batch, sprite, InventoryMenu.BLOCK_ATLAS, poseStack,
                                packedLight, packedOverlay, red, green, blue, alpha, false, alphaMode, uvTransform,
                                GpuMeshKind.SPRITE)) {
                            return;
                        }
                    } catch (RuntimeException exception) {
                        recordIrisFallback(RenderBackendFallbackReason.IRIS_COMPANION_DRAW_FAILED,
                                batch.vertexCount());
                        HbmNtm.LOGGER.debug("Failed to draw legacy OBJ Iris dynamic-UV sprite companion mesh",
                                exception);
                    }
                    renderSpriteIrisCompanionCpuFallback(irisCompanionFallbackReason(
                            RenderBackendFallbackReason.IRIS_COMPANION_DRAW_FAILED), batch, sprite,
                            poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha, legacyShadow,
                            partBrightness, renderMode, uvTransform);
                    return;
                }
                if (canQueueIrisCompanionPath(flags, alphaMode, alpha, legacyShadow, uvTransform)) {
                    if (queueIrisCompanionSprite(batch, sprite, poseStack, buffer, packedLight, packedOverlay,
                            red, green, blue, alpha, alphaMode, uvTransform)) {
                        return;
                    }
                    renderSpriteIrisCompanionCpuFallback(RenderBackendFallbackReason.IRIS_COMPANION_UPLOAD_FAILED, batch, sprite,
                            poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha, legacyShadow,
                            partBrightness, renderMode, uvTransform);
                    return;
                }
                if (canUseIrisSingleMeshPath(flags, alphaMode, alpha, legacyShadow, uvTransform)) {
                    boolean irisShadowPass = HbmShaderCompatibilityDetector.isRenderingShadowPass();
                    try {
                        if (drawIrisCompanionBatch(batch, sprite, InventoryMenu.BLOCK_ATLAS, poseStack, packedLight,
                                packedOverlay, red, green, blue, alpha, false, alphaMode, uvTransform,
                                irisShadowPass)) {
                            return;
                        }
                    } catch (RuntimeException exception) {
                        recordIrisFallback(RenderBackendFallbackReason.IRIS_COMPANION_DRAW_FAILED,
                                batch.vertexCount());
                        HbmNtm.LOGGER.debug("Failed to draw legacy OBJ Iris sprite companion mesh", exception);
                    }
                    renderSpriteIrisCompanionCpuFallback(irisCompanionFallbackReason(
                            RenderBackendFallbackReason.IRIS_COMPANION_DRAW_FAILED), batch, sprite,
                            poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha, legacyShadow,
                            partBrightness, renderMode, uvTransform);
                    return;
                }
                if (canUseTransientTexturedSingleMeshPath(flags, alphaMode, alpha, legacyShadow, uvTransform)) {
                    try {
                        if (drawTransientSpriteSingleMesh(batch, sprite, poseStack, packedLight, packedOverlay,
                                red, green, blue, alpha, alphaMode, uvTransform)) {
                            return;
                        }
                    } catch (RuntimeException exception) {
                        renderSpriteStaticFadeCpuFallback(RenderBackendFallbackReason.GPU_DRAW_FAILED, batch,
                                sprite, poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha,
                                legacyShadow, partBrightness, renderMode, uvTransform);
                        return;
                    }
                    renderSpriteStaticFadeCpuFallback(RenderBackendFallbackReason.GPU_UPLOAD_FAILED, batch,
                            sprite, poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha,
                            legacyShadow, partBrightness, renderMode, uvTransform);
                    return;
                }
                if (flags.instancingEnabled() && canUseInstancedPath(alphaMode)) {
                    if (queueInstancedSprite(batch, sprite, poseStack, buffer, packedLight, packedOverlay, red, green,
                            blue, alpha, alphaMode, uvTransform, flags.useSlicedLight())) {
                        return;
                    }
                }
                if (!uvTransform.gpuMeshCacheable()) {
                    renderSpriteCpuFallback(RenderBackendFallbackReason.GPU_UNSUPPORTED_UV_TRANSFORM, batch, sprite,
                            poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha, legacyShadow,
                            partBrightness, renderMode, uvTransform);
                    return;
                }
                if (instancedOnlyMode) {
                    renderSpriteCpuFallback(instancedQueueFallbackReason(
                            RenderBackendFallbackReason.INSTANCING_UPLOAD_FAILED), batch, sprite,
                            poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha, legacyShadow,
                            partBrightness, renderMode, uvTransform);
                    return;
                }
                boolean drew = false;
                if (!batch.quadVertices().isEmpty()) {
                    GpuMesh mesh = meshForAtlasSprite(batch, VertexFormat.Mode.QUADS, sprite, packedLight, packedOverlay,
                            red, green, blue, alpha, uvTransform, batch.quadVertices());
                    drawMesh(mesh, alphaMode.renderType(InventoryMenu.BLOCK_ATLAS, VertexFormat.Mode.QUADS),
                            poseStack);
                    drew = true;
                }
                if (!batch.triangleVertices().isEmpty()) {
                    GpuMesh mesh = meshForAtlasSprite(batch, VertexFormat.Mode.TRIANGLES, sprite, packedLight,
                            packedOverlay, red, green, blue, alpha, uvTransform, batch.triangleVertices());
                    drawMesh(mesh, alphaMode.renderType(InventoryMenu.BLOCK_ATLAS, VertexFormat.Mode.TRIANGLES),
                            poseStack);
                    drew = true;
                }
                if (!drew) {
                    renderSpriteCpuFallback(RenderBackendFallbackReason.GPU_UPLOAD_FAILED, batch, sprite, poseStack,
                            buffer, packedLight, packedOverlay, red, green, blue, alpha, legacyShadow,
                            partBrightness, renderMode, uvTransform);
                }
            } catch (RuntimeException exception) {
                renderSpriteCpuFallback(RenderBackendFallbackReason.GPU_DRAW_FAILED, batch, sprite, poseStack,
                        buffer, packedLight, packedOverlay, red, green, blue, alpha, legacyShadow, partBrightness,
                        renderMode, uvTransform);
            }
        }

        @Override
        public void renderUntextured(PreparedBatch batch, PoseStack poseStack, MultiBufferSource buffer,
                int red, int green, int blue, int alpha, LegacyTexturedRenderMode renderMode) {
            if (batch.empty()) {
                return;
            }
            LegacyTexturedRenderMode resolvedRenderMode = renderModeForPose(renderMode, poseStack.last().pose());
            RenderBackendFallbackReason fallback = unsupportedUntexturedReason(batch, alpha, resolvedRenderMode);
            if (fallback != RenderBackendFallbackReason.NONE) {
                renderUntexturedCpuFallback(fallback, batch, poseStack, buffer, red, green, blue, alpha, renderMode);
                return;
            }
            HbmRenderFrameFlags.Snapshot flags = HbmRenderFrameFlags.current();
            if (!HbmRenderFrameFlags.canDefer(buffer) && !flags.shaderShadowPass() && flags.frameGeneration() != 0L) {
                renderUntexturedStaticFadeCpuFallback(RenderBackendFallbackReason.GPU_CALLER_OWNED_BUFFER,
                        batch, poseStack, buffer, red, green, blue, alpha, renderMode);
                return;
            }
            try {
                if (canQueueIrisUntexturedCompanionPath(flags, resolvedRenderMode, alpha)) {
                    if (queueIrisCompanionUntextured(batch, poseStack, buffer, red, green, blue, alpha,
                            resolvedRenderMode)) {
                        return;
                    }
                    renderUntexturedStaticFadeCpuFallback(RenderBackendFallbackReason.IRIS_COMPANION_UPLOAD_FAILED, batch,
                            poseStack, buffer, red, green, blue, alpha, renderMode);
                    return;
                }
                if (canUseIrisUntexturedSingleMeshPath(flags, resolvedRenderMode, alpha)) {
                    boolean irisShadowPass = HbmShaderCompatibilityDetector.isRenderingShadowPass();
                    try {
                        if (drawIrisCompanionBatch(batch, null, irisUntexturedWhiteTexture(), poseStack,
                                LightTexture.FULL_BRIGHT, 0, red, green, blue, alpha, false, resolvedRenderMode,
                                UvTransform.DEFAULT, irisShadowPass, GpuMeshKind.UNTEXTURED)) {
                            return;
                        }
                    } catch (RuntimeException exception) {
                        recordIrisFallback(RenderBackendFallbackReason.IRIS_COMPANION_DRAW_FAILED,
                                batch.vertexCount());
                        HbmNtm.LOGGER.debug("Failed to draw legacy OBJ Iris untextured companion mesh", exception);
                    }
                    renderUntexturedStaticFadeCpuFallback(irisCompanionFallbackReason(
                            RenderBackendFallbackReason.IRIS_COMPANION_DRAW_FAILED), batch,
                            poseStack, buffer, red, green, blue, alpha, renderMode);
                    return;
                }
                if (flags.instancingEnabled() && canUseInstancedUntexturedPath(resolvedRenderMode, alpha)) {
                    if (queueInstancedUntextured(batch, poseStack, buffer, red, green, blue, alpha,
                            resolvedRenderMode, flags.useSlicedLight())) {
                        return;
                    }
                }
                boolean drew = false;
                if (!batch.quadVertices().isEmpty()) {
                    GpuMesh mesh = meshForUntextured(batch, VertexFormat.Mode.QUADS, red, green, blue, alpha,
                            batch.quadVertices());
                    drawMesh(mesh, LegacyUntexturedQuadRenderer.type(resolvedRenderMode, alpha,
                            VertexFormat.Mode.QUADS), poseStack);
                    drew = true;
                }
                if (!batch.triangleVertices().isEmpty()) {
                    GpuMesh mesh = meshForUntextured(batch, VertexFormat.Mode.TRIANGLES, red, green, blue, alpha,
                            batch.triangleVertices());
                    drawMesh(mesh, LegacyUntexturedQuadRenderer.type(resolvedRenderMode, alpha,
                            VertexFormat.Mode.TRIANGLES), poseStack);
                    drew = true;
                }
                if (!drew) {
                    renderUntexturedCpuFallback(RenderBackendFallbackReason.GPU_UPLOAD_FAILED, batch, poseStack,
                            buffer, red, green, blue, alpha, renderMode);
                }
            } catch (RuntimeException exception) {
                renderUntexturedCpuFallback(RenderBackendFallbackReason.GPU_DRAW_FAILED, batch, poseStack, buffer,
                        red, green, blue, alpha, renderMode);
            }
        }

        // A one-quad upload/draw/delete cycle defeats batching for dense BER geometry. The shared
        // buffered emitter preserves pose winding, material and per-vertex light in the world buffer.
        private static boolean bufferWorldQuad(MultiBufferSource buffer, LegacyTexturedRenderMode mode, int alpha,
                RenderBackendFallbackReason source) {
            return (source == RenderBackendFallbackReason.SPRITE_DIRECT_QUAD
                    || source == RenderBackendFallbackReason.TEXTURED_DIRECT_QUAD
                    || source == RenderBackendFallbackReason.UNTEXTURED_DIRECT_QUAD)
                    && alpha == 255 && !mode.translucent()
                    && buffer instanceof MultiBufferSource.BufferSource
                    && HbmRenderFrameCulling.inMachineRendererScope()
                    && !LegacyItemRenderContext.isActive() && !LegacyFixedFunctionLighting.isActive();
        }

        @Override
        public void renderTexturedTransient(PreparedBatch batch, ResourceLocation textureLocation,
                PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay,
                int red, int green, int blue, int alpha, boolean legacyShadow, boolean smoothing,
                LegacyTexturedRenderMode renderMode, UvTransform uvTransform,
                RenderBackendFallbackReason fallbackReason) {
            if (batch.empty()) {
                return;
            }
            RenderBackendFallbackReason unsupported = unsupportedTexturedTransientReason(batch, legacyShadow);
            LegacyTexturedRenderMode alphaMode = renderModeForPose(renderMode, poseStack.last().pose())
                    .withAlpha(alpha);
            if (fallbackReason == RenderBackendFallbackReason.TEXTURED_CLIPPED
                    && needsMachineOverlayTail(buffer, alphaMode)) {
                deferMachineOverlay(poseStack, alphaMode, pose -> renderTexturedTransient(batch, textureLocation,
                        pose, buffer, packedLight, packedOverlay, red, green, blue, alpha, legacyShadow, smoothing,
                        renderMode, uvTransform, fallbackReason));
                return;
            }
            HbmRenderFrameFlags.Snapshot flags = HbmRenderFrameFlags.current();
            if (unsupported == RenderBackendFallbackReason.GPU_SHADER_ACTIVE
                    && canUseIrisTexturedTransientCompanionPath(flags, alphaMode, alpha, legacyShadow,
                            uvTransform)) {
                try {
                    if (drawIrisTransientCompanionBatch(batch, null, textureLocation, poseStack, packedLight,
                            packedOverlay, red, green, blue, alpha, smoothing, alphaMode, uvTransform,
                            GpuMeshKind.TEXTURED)) {
                        return;
                    }
                } catch (RuntimeException exception) {
                    recordIrisFallback(RenderBackendFallbackReason.IRIS_COMPANION_DRAW_FAILED, batch.vertexCount());
                    HbmNtm.LOGGER.debug("Failed to draw clipped legacy OBJ Iris companion mesh", exception);
                }
                renderTexturedIrisCompanionCpuFallback(irisCompanionFallbackReason(
                        RenderBackendFallbackReason.IRIS_COMPANION_DRAW_FAILED), batch,
                        textureLocation, poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha,
                        legacyShadow, smoothing, renderMode, uvTransform);
                return;
            }
            if (unsupported != RenderBackendFallbackReason.NONE) {
                if (unsupported == RenderBackendFallbackReason.GPU_DISABLED) {
                    renderTexturedTransientGpuDisabledCpuFallback(batch, textureLocation, poseStack, buffer,
                            packedLight, packedOverlay, red, green, blue, alpha, legacyShadow, smoothing,
                            renderMode, uvTransform, fallbackReason);
                    return;
                }
                renderTexturedCpuFallback(unsupported, batch, textureLocation, poseStack, buffer, packedLight,
                        packedOverlay, red, green, blue, alpha, legacyShadow, smoothing, renderMode, uvTransform);
                return;
            }
            if (bufferWorldQuad(buffer, renderMode, alpha, fallbackReason)) {
                cpuFallback.renderTextured(batch, textureLocation, poseStack, buffer, packedLight, packedOverlay,
                        red, green, blue, alpha, legacyShadow, smoothing, renderMode, uvTransform);
                return;
            }
            try {
                boolean drew = false;
                if (!batch.quadVertices().isEmpty()) {
                    GpuMesh mesh = uploadTransientTexturedMesh(VertexFormat.Mode.QUADS, packedLight, packedOverlay,
                            red, green, blue, alpha, smoothing, uvTransform, batch.quadVertices());
                    try {
                        drawMesh(mesh, alphaMode.renderType(textureLocation, VertexFormat.Mode.QUADS), poseStack);
                    } finally {
                        safeClose(mesh, "transient textured quad mesh");
                    }
                    drew = true;
                }
                if (!batch.triangleVertices().isEmpty()) {
                    GpuMesh mesh = uploadTransientTexturedMesh(VertexFormat.Mode.TRIANGLES, packedLight,
                            packedOverlay, red, green, blue, alpha, smoothing, uvTransform,
                            batch.triangleVertices());
                    try {
                        drawMesh(mesh, alphaMode.renderType(textureLocation, VertexFormat.Mode.TRIANGLES),
                                poseStack);
                    } finally {
                        safeClose(mesh, "transient textured triangle mesh");
                    }
                    drew = true;
                }
                if (!drew) {
                    renderTexturedCpuFallback(fallbackReason, batch, textureLocation, poseStack, buffer,
                            packedLight, packedOverlay, red, green, blue, alpha, legacyShadow, smoothing,
                            renderMode, uvTransform);
                }
            } catch (RuntimeException exception) {
                renderTexturedCpuFallback(RenderBackendFallbackReason.GPU_DRAW_FAILED, batch, textureLocation,
                        poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha, legacyShadow,
                        smoothing, renderMode, uvTransform);
            }
        }

        /** Source-frame cache changes ownership only: retain transient NEW_ENTITY normal bytes and draw shader. */
        private void renderSourceFrameCached(PreparedBatch batch, ResourceLocation texture, PoseStack pose,
                MultiBufferSource buffer, int light, int overlay, LegacyTexturedRenderMode mode, UvTransform uv) {
            RenderBackendFallbackReason unsupported = LegacyItemRenderContext.isActive()
                    ? RenderBackendFallbackReason.GPU_CALLER_OWNED_MODEL_VIEW
                    : unsupportedTexturedTransientReason(batch, false);
            if (unsupported == RenderBackendFallbackReason.GPU_SHADER_ACTIVE) {
                if (canUseIrisTexturedTransientCompanionPath(HbmRenderFrameFlags.current(), mode, 255, false, uv)) {
                    try {
                        if (drawIrisCompanionBatch(batch, texture, pose, light, overlay, 255, 255, 255, 255,
                                true, mode, uv, HbmShaderCompatibilityDetector.isRenderingShadowPass())) return;
                    } catch (RuntimeException exception) { HbmNtm.LOGGER.debug("Cached source frame Iris draw failed", exception); }
                }
                renderTexturedIrisCompanionCpuFallback(unsupported, batch, texture, pose, buffer, light, overlay,
                        255, 255, 255, 255, false, true, mode, uv);
                return;
            }
            if (unsupported != RenderBackendFallbackReason.NONE) {
                renderTexturedCpuFallback(unsupported, batch, texture, pose, buffer, light, overlay,
                        255, 255, 255, 255, false, true, mode, uv);
                return;
            }
            try {
                if (!batch.quadVertices.isEmpty()) drawMesh(meshFor(batch, VertexFormat.Mode.QUADS, light, overlay,
                        255, 255, 255, 255, true, uv, batch.quadVertices),
                        mode.renderType(texture, VertexFormat.Mode.QUADS), pose);
                if (!batch.triangleVertices.isEmpty()) drawMesh(meshFor(batch, VertexFormat.Mode.TRIANGLES, light, overlay,
                        255, 255, 255, 255, true, uv, batch.triangleVertices),
                        mode.renderType(texture, VertexFormat.Mode.TRIANGLES), pose);
            } catch (RuntimeException exception) {
                renderTexturedCpuFallback(RenderBackendFallbackReason.GPU_DRAW_FAILED, batch, texture, pose, buffer,
                        light, overlay, 255, 255, 255, 255, false, true, mode, uv);
            }
        }

        /** Ordered runs cannot enter origin-sorted queues. Keep fade identical on every immediate fallback. */
        private void renderOrderedAlphaTransient(PreparedBatch batch, OrderedAlphaSource source, PoseStack pose) {
            var mode = LegacyTexturedRenderMode.TRANSLUCENT_NO_DEPTH_WRITE;
            float fade = HbmRenderFrameCulling.currentStaticModelFade();
            if (fade < 0) return;
            RenderBackendFallbackReason unsupported = source.callerOwned
                    ? RenderBackendFallbackReason.GPU_CALLER_OWNED_MODEL_VIEW
                    : unsupportedTexturedTransientReason(batch, false);
            if (source.borrowed) {
                unsupported = RenderBackendFallbackReason.GPU_CALLER_OWNED_BUFFER;
            }
            if (unsupported == RenderBackendFallbackReason.GPU_SHADER_ACTIVE) {
                var flags = HbmRenderFrameFlags.current();
                boolean eligible = batch.lightDomain.uniform
                        ? canUseIrisTexturedTransientCompanionPath(flags, mode, 255, false, UvTransform.DEFAULT)
                        : canUseIrisSingleMeshPath(flags, mode, 255, false, UvTransform.DEFAULT);
                if (eligible) {
                    try {
                        if (drawIrisCompanionBatch(batch, source.texture, pose, source.light,
                                source.overlay, 255, 255, 255, 255, source.smoothing, mode, UvTransform.DEFAULT,
                                HbmShaderCompatibilityDetector.isRenderingShadowPass())) return;
                    } catch (RuntimeException exception) {
                        HbmNtm.LOGGER.debug("Failed to draw ordered alpha Iris companion run", exception);
                    }
                }
                renderTexturedStaticFadeCpuFallback(unsupported, batch, source.texture, pose, source.buffer,
                        source.light, source.overlay, 255, 255, 255, 255, false, source.smoothing, mode, UvTransform.DEFAULT);
                return;
            }
            if (source.callerOwned || unsupported == RenderBackendFallbackReason.GPU_CALLER_OWNED_BUFFER) {
                renderTexturedStaticFadeCpuFallback(unsupported, batch, source.texture, pose, source.buffer,
                        source.light, source.overlay, 255, 255, 255, 255, false, source.smoothing, mode, UvTransform.DEFAULT);
                return;
            }
            if (unsupported == RenderBackendFallbackReason.NONE && batch.lightDomain.uniform) {
                try {
                    int alpha = fadedAlpha(255, fade);
                    drawMesh(meshFor(batch, VertexFormat.Mode.TRIANGLES, source.light, source.overlay,
                            255, 255, 255, alpha, source.smoothing, UvTransform.DEFAULT, batch.triangleVertices),
                            mode.renderType(source.texture, VertexFormat.Mode.TRIANGLES), pose);
                    return;
                } catch (RuntimeException exception) { HbmNtm.LOGGER.debug("Cached ordered source frame draw failed", exception); }
            }
            if (unsupported == RenderBackendFallbackReason.NONE && HbmRenderFrameFlags.current().instancingEnabled()) {
                try {
                    InstancedMesh mesh = instancedMeshFor(batch, VertexFormat.Mode.TRIANGLES, source.smoothing,
                            GpuMeshKind.TEXTURED, null, batch.triangleVertices);
                    boolean entityModel = HbmRenderFrameFlags.isEntityModelScope();
                    var probe = entityModel || batch.lightDomain.uniform ? LegacyRenderLighting.SlicedLightProbe.uniform(source.light)
                            : mesh.sampleInstanceLightProbe(source.position, source.light,
                            source.light != LightTexture.FULL_BRIGHT && HbmRenderFrameFlags.current().useSlicedLight());
                    InstancedBatch ordered = orderedInstanceBatch;
                    ordered.prepare(mesh, source.texture, mode);
                    InstancedInstanceArena arena = orderedInstanceArena;
                    try {
                        ordered.addInstance(arena.add(pose.last(), source.buffer, source.light, source.overlay,
                                255, 255, 255, 255, UvTransform.DEFAULT, fade, probe, false));
                        if (drawInstancedBatch(ordered, RenderSystem.getProjectionMatrix())) return;
                    } finally { ordered.reset(); arena.release(); }
                } catch (InstancedBatchDrawException exception) {
                    // A state-restore failure after the one instance was drawn must not blend it twice.
                    if (exception.fallbackStartIndex() > 0) return;
                    HbmNtm.LOGGER.debug("Failed before drawing cached ordered alpha instance", exception);
                } catch (RuntimeException exception) {
                    HbmNtm.LOGGER.debug("Failed to draw cached ordered alpha instance", exception);
                }
            }
            // Static normal-alpha previously required instancing; retain its CPU fallback when unavailable or failed.
            if (!batch.lightDomain.uniform) {
                renderTexturedStaticFadeCpuFallback(RenderBackendFallbackReason.INSTANCING_DRAW_FAILED,
                        batch, source.texture, pose, source.buffer, source.light, source.overlay,
                        255, 255, 255, 255, false, source.smoothing, mode, UvTransform.DEFAULT);
                return;
            }
            // The ordinary transient path bakes alpha into GPU/CPU vertices; unlike Iris it has no fade multiplier.
            renderTexturedTransient(batch, source.texture, pose, source.buffer, source.light, source.overlay,
                    255, 255, 255, fadedAlpha(255, fade), false, source.smoothing, mode, UvTransform.DEFAULT,
                    RenderBackendFallbackReason.TEXTURED_SOURCE_FRAME);
        }

        @Override
        public void renderUntexturedTransient(PreparedBatch batch, PoseStack poseStack, MultiBufferSource buffer,
                int red, int green, int blue, int alpha, LegacyTexturedRenderMode renderMode,
                RenderBackendFallbackReason fallbackReason) {
            if (batch.empty()) {
                return;
            }
            RenderBackendFallbackReason unsupported = unsupportedUntexturedTransientReason(batch);
            LegacyTexturedRenderMode resolvedRenderMode = renderModeForPose(renderMode, poseStack.last().pose());
            HbmRenderFrameFlags.Snapshot flags = HbmRenderFrameFlags.current();
            if (unsupported == RenderBackendFallbackReason.GPU_SHADER_ACTIVE
                    && canUseIrisUntexturedSingleMeshPath(flags, resolvedRenderMode, alpha)) {
                try {
                    if (drawIrisTransientCompanionBatch(batch, null, irisUntexturedWhiteTexture(), poseStack,
                            LightTexture.FULL_BRIGHT, 0, red, green, blue, alpha, false, resolvedRenderMode,
                            UvTransform.DEFAULT, GpuMeshKind.UNTEXTURED)) {
                        return;
                    }
                } catch (RuntimeException exception) {
                    recordIrisFallback(RenderBackendFallbackReason.IRIS_COMPANION_DRAW_FAILED, batch.vertexCount());
                    HbmNtm.LOGGER.debug("Failed to draw clipped legacy OBJ Iris untextured companion mesh",
                            exception);
                }
                renderUntexturedStaticFadeCpuFallback(irisCompanionFallbackReason(
                        RenderBackendFallbackReason.IRIS_COMPANION_DRAW_FAILED), batch,
                        poseStack, buffer, red, green, blue, alpha, renderMode);
                return;
            }
            if (unsupported != RenderBackendFallbackReason.NONE) {
                if (unsupported == RenderBackendFallbackReason.GPU_DISABLED) {
                    renderUntexturedTransientGpuDisabledCpuFallback(batch, poseStack, buffer, red, green, blue,
                            alpha, renderMode, fallbackReason);
                    return;
                }
                renderUntexturedCpuFallback(unsupported, batch, poseStack, buffer, red, green, blue, alpha,
                        renderMode);
                return;
            }
            if (bufferWorldQuad(buffer, renderMode, alpha, fallbackReason)) {
                cpuFallback.renderUntextured(batch, poseStack, buffer, red, green, blue, alpha, renderMode);
                return;
            }
            try {
                boolean drew = false;
                if (!batch.quadVertices().isEmpty()) {
                    GpuMesh mesh = uploadTransientUntexturedMesh(VertexFormat.Mode.QUADS, red, green, blue,
                            alpha, batch.quadVertices());
                    try {
                        drawMesh(mesh, LegacyUntexturedQuadRenderer.type(resolvedRenderMode, alpha,
                                VertexFormat.Mode.QUADS), poseStack);
                    } finally {
                        safeClose(mesh, "transient untextured quad mesh");
                    }
                    drew = true;
                }
                if (!batch.triangleVertices().isEmpty()) {
                    GpuMesh mesh = uploadTransientUntexturedMesh(VertexFormat.Mode.TRIANGLES, red, green, blue,
                            alpha, batch.triangleVertices());
                    try {
                        drawMesh(mesh, LegacyUntexturedQuadRenderer.type(resolvedRenderMode, alpha,
                                VertexFormat.Mode.TRIANGLES), poseStack);
                    } finally {
                        safeClose(mesh, "transient untextured triangle mesh");
                    }
                    drew = true;
                }
                if (!drew) {
                    renderUntexturedCpuFallback(fallbackReason, batch, poseStack, buffer, red, green, blue, alpha,
                            renderMode);
                }
            } catch (RuntimeException exception) {
                renderUntexturedCpuFallback(RenderBackendFallbackReason.GPU_DRAW_FAILED, batch, poseStack, buffer,
                        red, green, blue, alpha, renderMode);
            }
        }

        @Override
        public void renderUntexturedVertexColorTransient(UntexturedVertexColorTransientQuad quad,
                PoseStack poseStack, MultiBufferSource buffer, LegacyTexturedRenderMode renderMode,
                RenderBackendFallbackReason fallbackReason) {
            RenderBackendFallbackReason unsupported = transientContextReason();
            HbmRenderFrameFlags.Snapshot flags = HbmRenderFrameFlags.current();
            if (unsupported == RenderBackendFallbackReason.GPU_SHADER_ACTIVE
                    && canUseIrisVertexColorTransientCompanionPath(flags, renderMode, quad.minimumAlpha())) {
                try {
                    if (drawIrisTransientVertexColorCompanion(quad, poseStack, renderMode)) {
                        return;
                    }
                } catch (RuntimeException exception) {
                    recordIrisCompanionFallback(RenderBackendFallbackReason.IRIS_COMPANION_DRAW_FAILED, 4,
                            "iris-transient-vertex-color-quad: " + exception.getClass().getSimpleName());
                    HbmNtm.LOGGER.debug("Failed to draw transient Iris/Oculus vertex-color quad companion", exception);
                }
            }
            if (unsupported != RenderBackendFallbackReason.NONE) {
                if (unsupported == RenderBackendFallbackReason.GPU_DISABLED) {
                    renderUntexturedVertexColorTransientGpuDisabledCpuFallback(quad, poseStack, buffer, renderMode,
                            fallbackReason);
                    return;
                }
                recordGpuFallback(unsupported, 4);
                renderUntexturedVertexColorTransientCpu(quad, poseStack, buffer, renderMode);
                return;
            }
            try {
                GpuMesh mesh = uploadTransientUntexturedVertexColorMesh(quad);
                try {
                    drawMesh(mesh, LegacyUntexturedQuadRenderer.type(renderMode, quad.minimumAlpha()), poseStack);
                } finally {
                    safeClose(mesh, "transient vertex-color quad mesh");
                }
            } catch (RuntimeException exception) {
                recordGpuFallback(RenderBackendFallbackReason.GPU_DRAW_FAILED, 4);
                renderUntexturedVertexColorTransientCpu(quad, poseStack, buffer, renderMode);
            }
        }

        @Override
        public void renderUntexturedVertexColorTransientTriangle(UntexturedVertexColorTransientTriangle triangle,
                PoseStack poseStack, MultiBufferSource buffer, LegacyTexturedRenderMode renderMode,
                RenderBackendFallbackReason fallbackReason) {
            RenderBackendFallbackReason unsupported = transientContextReason();
            HbmRenderFrameFlags.Snapshot flags = HbmRenderFrameFlags.current();
            if (unsupported == RenderBackendFallbackReason.GPU_SHADER_ACTIVE
                    && canUseIrisVertexColorTransientCompanionPath(flags, renderMode, triangle.minimumAlpha())) {
                try {
                    if (drawIrisTransientVertexColorCompanion(triangle, poseStack, renderMode)) {
                        return;
                    }
                } catch (RuntimeException exception) {
                    recordIrisCompanionFallback(RenderBackendFallbackReason.IRIS_COMPANION_DRAW_FAILED, 3,
                            "iris-transient-vertex-color-triangle: " + exception.getClass().getSimpleName());
                    HbmNtm.LOGGER.debug("Failed to draw transient Iris/Oculus vertex-color triangle companion",
                            exception);
                }
            }
            if (unsupported != RenderBackendFallbackReason.NONE) {
                if (unsupported == RenderBackendFallbackReason.GPU_DISABLED) {
                    renderUntexturedVertexColorTransientTriangleGpuDisabledCpuFallback(triangle, poseStack, buffer,
                            renderMode,
                            fallbackReason);
                    return;
                }
                recordGpuFallback(unsupported, 3);
                renderUntexturedVertexColorTransientCpu(triangle, poseStack, buffer, renderMode);
                return;
            }
            try {
                GpuMesh mesh = uploadTransientUntexturedVertexColorMesh(triangle);
                try {
                    drawMesh(mesh, LegacyUntexturedQuadRenderer.type(renderMode, triangle.minimumAlpha(),
                            VertexFormat.Mode.TRIANGLES), poseStack);
                } finally {
                    safeClose(mesh, "transient vertex-color triangle mesh");
                }
            } catch (RuntimeException exception) {
                recordGpuFallback(RenderBackendFallbackReason.GPU_DRAW_FAILED, 3);
                renderUntexturedVertexColorTransientCpu(triangle, poseStack, buffer, renderMode);
            }
        }

        @Override
        public void renderUntexturedVertexColorTransientTriangles(
                List<UntexturedVertexColorTransientTriangle> triangles,
                PoseStack poseStack, MultiBufferSource buffer, LegacyTexturedRenderMode renderMode,
                RenderBackendFallbackReason fallbackReason) {
            RenderBackendFallbackReason unsupported = transientContextReason();
            HbmRenderFrameFlags.Snapshot flags = HbmRenderFrameFlags.current();
            if (unsupported == RenderBackendFallbackReason.GPU_SHADER_ACTIVE
                    && canUseIrisVertexColorTransientCompanionPath(flags, renderMode,
                            minimumTriangleAlpha(triangles))) {
                try {
                    if (drawIrisTransientVertexColorTriangleBatchCompanion(triangles, poseStack, renderMode)) {
                        return;
                    }
                } catch (RuntimeException exception) {
                    recordIrisCompanionFallback(RenderBackendFallbackReason.IRIS_COMPANION_DRAW_FAILED,
                            triangles.size() * 3,
                            "iris-transient-vertex-color-triangle-batch: " + exception.getClass().getSimpleName());
                    HbmNtm.LOGGER.debug(
                            "Failed to draw transient Iris/Oculus vertex-color triangle batch companion", exception);
                }
            }
            if (unsupported != RenderBackendFallbackReason.NONE) {
                if (unsupported == RenderBackendFallbackReason.GPU_DISABLED) {
                    renderUntexturedVertexColorTransientTrianglesGpuDisabledCpuFallback(triangles, poseStack, buffer,
                            renderMode, fallbackReason);
                    return;
                }
                recordGpuFallback(unsupported, triangles.size() * 3);
                renderUntexturedVertexColorTransientTrianglesCpu(triangles, poseStack, buffer, renderMode);
                return;
            }
            try {
                GpuMesh mesh = uploadTransientUntexturedVertexColorMesh(triangles);
                try {
                    drawMesh(mesh, LegacyUntexturedQuadRenderer.type(renderMode, minimumTriangleAlpha(triangles),
                            VertexFormat.Mode.TRIANGLES), poseStack);
                } finally {
                    safeClose(mesh, "transient vertex-color triangle batch mesh");
                }
            } catch (RuntimeException exception) {
                recordGpuFallback(RenderBackendFallbackReason.GPU_DRAW_FAILED, triangles.size() * 3);
                renderUntexturedVertexColorTransientTrianglesCpu(triangles, poseStack, buffer, renderMode);
            }
        }

        @Override
        public void renderUntexturedLineTransient(List<UntexturedLineTransient> lines,
                PoseStack poseStack, MultiBufferSource buffer, LegacyTexturedRenderMode renderMode, float lineWidth,
                RenderBackendFallbackReason fallbackReason) {
            RenderBackendFallbackReason unsupported = transientContextReason();
            HbmRenderFrameFlags.Snapshot flags = HbmRenderFrameFlags.current();
            if (unsupported == RenderBackendFallbackReason.GPU_SHADER_ACTIVE
                    && canUseIrisLineTransientCompanionPath(flags, renderMode, minimumLineAlpha(lines))) {
                try {
                    if (drawIrisTransientLineCompanion(lines, poseStack, renderMode, lineWidth)) {
                        return;
                    }
                } catch (RuntimeException exception) {
                    recordIrisCompanionFallback(RenderBackendFallbackReason.IRIS_COMPANION_DRAW_FAILED,
                            lines.size() * 2,
                            "iris-transient-lines: " + exception.getClass().getSimpleName());
                    HbmNtm.LOGGER.debug("Failed to draw transient Iris/Oculus LINE companion", exception);
                }
            }
            if (unsupported != RenderBackendFallbackReason.NONE) {
                if (unsupported == RenderBackendFallbackReason.GPU_DISABLED) {
                    renderUntexturedLineGpuDisabledCpuFallback(lines, poseStack, buffer, renderMode, lineWidth,
                            fallbackReason);
                    return;
                }
                recordGpuFallback(unsupported, lines.size() * 2);
                renderUntexturedLineTransientCpu(lines, poseStack, buffer, renderMode, lineWidth);
                return;
            }
            try {
                GpuMesh mesh = uploadTransientUntexturedLineMesh(lines);
                try {
                    drawMesh(mesh, LegacyLineRenderer.type(lineWidth, renderMode, minimumLineAlpha(lines)), poseStack);
                } finally {
                    safeClose(mesh, "transient line mesh");
                }
            } catch (RuntimeException exception) {
                recordGpuFallback(RenderBackendFallbackReason.GPU_DRAW_FAILED, lines.size() * 2);
                renderUntexturedLineTransientCpu(lines, poseStack, buffer, renderMode, lineWidth);
            }
        }

        private RenderBackendFallbackReason unsupportedTexturedReason(PreparedBatch batch, int alpha,
                boolean legacyShadow, LegacyTexturedRenderMode renderMode, UvTransform uvTransform) {
            if (batch.empty()) {
                return RenderBackendFallbackReason.NONE;
            }
            HbmRenderFrameFlags.Snapshot flags = HbmRenderFrameFlags.current();
            RenderBackendFallbackReason immediateFallback = safeImmediateSingleMeshFallbackReason(flags);
            boolean safeImmediateSingleMesh = immediateFallback == RenderBackendFallbackReason.NONE
                    && flags.frameGeneration() == 0L;
            if (immediateFallback != RenderBackendFallbackReason.NONE) {
                return immediateFallback;
            }
            if (!flags.experimentalGpuBackendEnabled() && !safeImmediateSingleMesh) {
                return RenderBackendFallbackReason.GPU_DISABLED;
            }
            if (!safeImmediateSingleMesh && (flags.shaderPackDetected() || flags.shaderShadowPass())) {
                return canUseIrisSingleMeshPath(flags, renderMode, alpha, legacyShadow, uvTransform)
                        || canQueueIrisCompanionPath(flags, renderMode, alpha, legacyShadow, uvTransform)
                        || canUseIrisDynamicUvTransientCompanionPath(flags, renderMode, alpha, legacyShadow,
                                uvTransform)
                        || canUseIrisGlintTransientCompanionPath(flags, renderMode, alpha, legacyShadow)
                        ? RenderBackendFallbackReason.NONE
                        : irisCompanionMaterialFallbackReason(renderMode, alpha, legacyShadow, uvTransform);
            }
            if (!flags.gpuBackendAllowed() && !safeImmediateSingleMesh) {
                return RenderBackendFallbackReason.GPU_SHADER_ACTIVE;
            }
            if (!RenderSystem.isOnRenderThread()) {
                return RenderBackendFallbackReason.GPU_NOT_RENDER_THREAD;
            }
            if (renderMode.translucent() && !supportsSingleMeshDepthWriteTransparent(renderMode)) {
                RenderBackendFallbackReason materialReason = instancedTailMaterialFallbackReason(renderMode,
                        flags.instancingEnabled());
                if (materialReason != RenderBackendFallbackReason.NONE) {
                    return materialReason;
                }
            }
            if (alpha != 255 && !supportsInstancedAlpha(renderMode)
                    && !supportsSingleMeshDepthWriteTransparent(renderMode)) {
                return RenderBackendFallbackReason.GPU_UNSUPPORTED_ALPHA;
            }
            if (!uvTransform.gpuMeshCacheable()
                    && (!flags.instancingEnabled() || !canUseInstancedPath(renderMode))) {
                return RenderBackendFallbackReason.GPU_UNSUPPORTED_UV_TRANSFORM;
            }
            if (!UvTransform.DEFAULT.equals(uvTransform) && renderMode.translucent()
                    && (!flags.instancingEnabled() || !canUseInstancedPath(renderMode))) {
                return RenderBackendFallbackReason.GPU_UNSUPPORTED_UV_TRANSFORM;
            }
            if (legacyShadow) {
                return RenderBackendFallbackReason.GPU_LEGACY_SHADOW;
            }
            return RenderBackendFallbackReason.NONE;
        }

        private RenderBackendFallbackReason unsupportedSpriteReason(PreparedBatch batch, int alpha,
                boolean legacyShadow, LegacyTexturedRenderMode renderMode, UvTransform uvTransform) {
            if (batch.empty()) {
                return RenderBackendFallbackReason.NONE;
            }
            HbmRenderFrameFlags.Snapshot flags = HbmRenderFrameFlags.current();
            RenderBackendFallbackReason immediateFallback = safeImmediateSingleMeshFallbackReason(flags);
            boolean safeImmediateSingleMesh = immediateFallback == RenderBackendFallbackReason.NONE
                    && flags.frameGeneration() == 0L;
            if (immediateFallback != RenderBackendFallbackReason.NONE) {
                return immediateFallback;
            }
            if (!flags.experimentalGpuBackendEnabled() && !safeImmediateSingleMesh) {
                return RenderBackendFallbackReason.GPU_DISABLED;
            }
            if (!safeImmediateSingleMesh && (flags.shaderPackDetected() || flags.shaderShadowPass())) {
                return canUseIrisSingleMeshPath(flags, renderMode, alpha, legacyShadow, uvTransform)
                        || canQueueIrisCompanionPath(flags, renderMode, alpha, legacyShadow, uvTransform)
                        || canUseIrisDynamicUvTransientCompanionPath(flags, renderMode, alpha, legacyShadow,
                                uvTransform)
                        ? RenderBackendFallbackReason.NONE
                        : irisCompanionMaterialFallbackReason(renderMode, alpha, legacyShadow, uvTransform);
            }
            if (!flags.gpuBackendAllowed() && !safeImmediateSingleMesh) {
                return RenderBackendFallbackReason.GPU_SHADER_ACTIVE;
            }
            if (!RenderSystem.isOnRenderThread()) {
                return RenderBackendFallbackReason.GPU_NOT_RENDER_THREAD;
            }
            if (canUseTransientTexturedSingleMeshPath(flags, renderMode, alpha, legacyShadow, uvTransform)) {
                return RenderBackendFallbackReason.NONE;
            }
            if (renderMode.translucent() && !supportsSingleMeshDepthWriteTransparent(renderMode)) {
                RenderBackendFallbackReason materialReason = instancedTailMaterialFallbackReason(renderMode,
                        flags.instancingEnabled());
                if (materialReason != RenderBackendFallbackReason.NONE) {
                    return materialReason;
                }
            }
            if (alpha != 255 && !supportsInstancedAlpha(renderMode)
                    && !supportsSingleMeshDepthWriteTransparent(renderMode)) {
                return RenderBackendFallbackReason.GPU_UNSUPPORTED_ALPHA;
            }
            if (!uvTransform.gpuMeshCacheable()
                    && (!flags.instancingEnabled() || !canUseInstancedPath(renderMode))) {
                return RenderBackendFallbackReason.GPU_UNSUPPORTED_UV_TRANSFORM;
            }
            if (!UvTransform.DEFAULT.equals(uvTransform) && renderMode.translucent()
                    && (!flags.instancingEnabled() || !canUseInstancedPath(renderMode))) {
                return RenderBackendFallbackReason.GPU_UNSUPPORTED_UV_TRANSFORM;
            }
            if (legacyShadow) {
                return RenderBackendFallbackReason.GPU_LEGACY_SHADOW;
            }
            return RenderBackendFallbackReason.NONE;
        }

        private RenderBackendFallbackReason unsupportedUntexturedReason(PreparedBatch batch, int alpha,
                LegacyTexturedRenderMode renderMode) {
            if (batch.empty()) {
                return RenderBackendFallbackReason.NONE;
            }
            HbmRenderFrameFlags.Snapshot flags = HbmRenderFrameFlags.current();
            RenderBackendFallbackReason immediateFallback = safeImmediateSingleMeshFallbackReason(flags);
            boolean safeImmediateSingleMesh = immediateFallback == RenderBackendFallbackReason.NONE
                    && flags.frameGeneration() == 0L;
            if (immediateFallback != RenderBackendFallbackReason.NONE) {
                return immediateFallback;
            }
            if (!flags.experimentalGpuBackendEnabled() && !safeImmediateSingleMesh) {
                return RenderBackendFallbackReason.GPU_DISABLED;
            }
            if (!safeImmediateSingleMesh && (flags.shaderPackDetected() || flags.shaderShadowPass())) {
                return canUseIrisUntexturedSingleMeshPath(flags, renderMode, alpha)
                        || canQueueIrisUntexturedCompanionPath(flags, renderMode, alpha)
                        ? RenderBackendFallbackReason.NONE
                        : untexturedMaterialFallbackReason(renderMode, alpha);
            }
            if (!flags.gpuBackendAllowed() && !safeImmediateSingleMesh) {
                return RenderBackendFallbackReason.GPU_SHADER_ACTIVE;
            }
            if (!RenderSystem.isOnRenderThread()) {
                return RenderBackendFallbackReason.GPU_NOT_RENDER_THREAD;
            }
            if (renderMode.translucent() && !supportsSingleMeshUntexturedTransparent(renderMode)) {
                return untexturedMaterialFallbackReason(renderMode, alpha);
            }
            if (alpha != 255 && !supportsSingleMeshUntexturedTransparent(renderMode)) {
                return RenderBackendFallbackReason.GPU_UNSUPPORTED_ALPHA;
            }
            return RenderBackendFallbackReason.NONE;
        }

        /**
         * Item/hand rendering happens after {@code AFTER_LEVEL}; other
         * immediate render stages can also sit outside the optimized BER frame
         * window. At that point there is no later instancing flush. Keep the
         * conservative no-shader static OBJ route available there, but only
         * for immediate cached single-mesh draws. The initial snapshot must
         * not be trusted for shader state, so sample Iris/Oculus directly.
         */
        private static RenderBackendFallbackReason safeImmediateSingleMeshFallbackReason(
                HbmRenderFrameFlags.Snapshot flags) {
            // ParticleEngine owns the active camera rotation in RenderSystem's model-view stack,
            // while a Particle supplies only a camera-relative local PoseStack. Immediate and
            // queued OBJ paths would otherwise replace the complete model-view matrix with that
            // local pose, making 3D particles rotate with the camera. The caller-owned CPU buffer
            // path composes the two transforms at flush time and also preserves particle ordering.
            // Orthographic entity previews also keep their screen transform in RenderSystem's
            // model-view, outside the local entity pose supplied to the armor layer.
            if (LegacyModelViewRenderContext.isActive()) {
                return RenderBackendFallbackReason.GPU_CALLER_OWNED_MODEL_VIEW;
            }
            // Every BEWLR context must submit to the caller-owned MultiBufferSource. GUI,
            // dropped-item, item-frame and hand rendering all have an ItemRenderer-managed
            // buffer lifecycle, and the non-GUI calls can occur outside the block-entity
            // backend's queued-flush window. A direct/queued GPU draw here can therefore be
            // cleared, reordered or never presented, making builtin/entity OBJs disappear.
            if (LegacyItemRenderContext.isActive()) {
                return RenderBackendFallbackReason.GPU_DISABLED;
            }
            if (flags.frameGeneration() != 0L) {
                return RenderBackendFallbackReason.NONE;
            }
            if (!HbmClientConfig.safeObjStaticBatching()) {
                return RenderBackendFallbackReason.GPU_DISABLED;
            }
            if (!RenderSystem.isOnRenderThread()) {
                return RenderBackendFallbackReason.GPU_NOT_RENDER_THREAD;
            }
            if (HbmShaderCompatibilityDetector.isExternalShaderActive()
                    || HbmShaderCompatibilityDetector.isRenderingShadowPass()) {
                return RenderBackendFallbackReason.GPU_SHADER_ACTIVE;
            }
            return RenderBackendFallbackReason.NONE;
        }

        private RenderBackendFallbackReason unsupportedTexturedTransientReason(PreparedBatch batch,
                boolean legacyShadow) {
            if (batch.empty()) {
                return RenderBackendFallbackReason.NONE;
            }
            RenderBackendFallbackReason reason = transientContextReason();
            if (reason != RenderBackendFallbackReason.NONE) {
                return reason;
            }
            if (legacyShadow) {
                return RenderBackendFallbackReason.GPU_LEGACY_SHADOW;
            }
            return RenderBackendFallbackReason.NONE;
        }

        private RenderBackendFallbackReason unsupportedUntexturedTransientReason(PreparedBatch batch) {
            if (batch.empty()) {
                return RenderBackendFallbackReason.NONE;
            }
            return transientContextReason();
        }

        private static RenderBackendFallbackReason transientContextReason() {
            if (LegacyModelViewRenderContext.isActive()) {
                return RenderBackendFallbackReason.GPU_CALLER_OWNED_MODEL_VIEW;
            }
            HbmRenderFrameFlags.Snapshot flags = HbmRenderFrameFlags.current();
            if (!flags.experimentalGpuBackendEnabled()) {
                return RenderBackendFallbackReason.GPU_DISABLED;
            }
            if (flags.shaderPackDetected() || flags.shaderShadowPass() || !flags.gpuBackendAllowed()) {
                return RenderBackendFallbackReason.GPU_SHADER_ACTIVE;
            }
            if (!RenderSystem.isOnRenderThread()) {
                return RenderBackendFallbackReason.GPU_NOT_RENDER_THREAD;
            }
            return RenderBackendFallbackReason.NONE;
        }

        private static RenderBackendFallbackReason irisCompanionMaterialFallbackReason(
                LegacyTexturedRenderMode renderMode, int alpha, boolean legacyShadow, UvTransform uvTransform) {
            if (!uvTransform.gpuMeshCacheable()) {
                return RenderBackendFallbackReason.GPU_UNSUPPORTED_UV_TRANSFORM;
            }
            if (legacyShadow) {
                return RenderBackendFallbackReason.GPU_LEGACY_SHADOW;
            }
            if (renderMode == LegacyTexturedRenderMode.GLINT_NO_DEPTH_WRITE
                    || renderMode == LegacyTexturedRenderMode.GLINT_EQUAL_DEPTH
                    || renderMode == LegacyTexturedRenderMode.LIGHTMAP_ONLY_GLINT_EQUAL_DEPTH) {
                return RenderBackendFallbackReason.GPU_UNSUPPORTED_GLINT;
            }
            if (isDepthWriteTransparentMode(renderMode)) {
                return RenderBackendFallbackReason.GPU_UNSUPPORTED_DEPTH_WRITE_TRANSPARENT;
            }
            if (alpha != 255 && !supportsIrisCompanionAdditiveTail(renderMode)
                    && !supportsIrisCompanionNormalAlphaTail(renderMode)) {
                return RenderBackendFallbackReason.GPU_UNSUPPORTED_ALPHA;
            }
            return RenderBackendFallbackReason.IRIS_COMPANION_UNSUPPORTED;
        }

        private static RenderBackendFallbackReason instancedTailMaterialFallbackReason(
                LegacyTexturedRenderMode renderMode, boolean instancingEnabled) {
            if (isGlintRenderMode(renderMode)) {
                return RenderBackendFallbackReason.GPU_UNSUPPORTED_GLINT;
            }
            if (isDepthWriteTransparentMode(renderMode)) {
                return RenderBackendFallbackReason.GPU_UNSUPPORTED_DEPTH_WRITE_TRANSPARENT;
            }
            if (!supportsInstancedTail(renderMode) || !instancingEnabled) {
                return RenderBackendFallbackReason.GPU_UNSUPPORTED_RENDER_MODE;
            }
            return RenderBackendFallbackReason.NONE;
        }

        private static RenderBackendFallbackReason untexturedMaterialFallbackReason(
                LegacyTexturedRenderMode renderMode, int alpha) {
            if (renderMode == LegacyTexturedRenderMode.GLINT_NO_DEPTH_WRITE
                    || renderMode == LegacyTexturedRenderMode.GLINT_EQUAL_DEPTH
                    || renderMode == LegacyTexturedRenderMode.LIGHTMAP_ONLY_GLINT_EQUAL_DEPTH) {
                return RenderBackendFallbackReason.GPU_UNSUPPORTED_GLINT;
            }
            if (isDepthWriteTransparentMode(renderMode)) {
                return RenderBackendFallbackReason.GPU_UNSUPPORTED_DEPTH_WRITE_TRANSPARENT;
            }
            if (alpha != 255) {
                return RenderBackendFallbackReason.GPU_UNSUPPORTED_ALPHA;
            }
            return RenderBackendFallbackReason.GPU_UNTEXTURED_UNSUPPORTED;
        }

        private static boolean isDepthWriteTransparentMode(LegacyTexturedRenderMode renderMode) {
            return renderMode == LegacyTexturedRenderMode.TRANSLUCENT
                    || renderMode == LegacyTexturedRenderMode.TRANSLUCENT_DEPTH_WRITE
                    || renderMode == LegacyTexturedRenderMode.ADDITIVE_DEPTH_WRITE
                    || renderMode == LegacyTexturedRenderMode.ADDITIVE_CULL_DEPTH_WRITE
                    || renderMode == LegacyTexturedRenderMode.ADDITIVE_REVERSED_CULL_DEPTH_WRITE
                    || renderMode == LegacyTexturedRenderMode.LIGHTMAP_ONLY_ADDITIVE_DEPTH_WRITE;
        }

        private static boolean supportsSingleMeshDepthWriteTransparent(LegacyTexturedRenderMode renderMode) {
            return isDepthWriteTransparentMode(renderMode);
        }

        private static boolean canUseInstancedPath(LegacyTexturedRenderMode renderMode) {
            return !renderMode.translucent() || supportsInstancedTail(renderMode);
        }

        private static boolean supportsSingleMeshUntexturedTransparent(LegacyTexturedRenderMode renderMode) {
            return renderMode == LegacyTexturedRenderMode.ADDITIVE_NO_DEPTH_WRITE
                    || renderMode == LegacyTexturedRenderMode.LIGHTMAP_ONLY_ADDITIVE_NO_DEPTH_WRITE
                    || renderMode == LegacyTexturedRenderMode.ADDITIVE_CULL_NO_DEPTH_WRITE
                    || renderMode == LegacyTexturedRenderMode.ADDITIVE_CULL_DEPTH_WRITE
                    || renderMode == LegacyTexturedRenderMode.ADDITIVE_REVERSED_CULL_DEPTH_WRITE
                    || renderMode == LegacyTexturedRenderMode.ADDITIVE_DEPTH_WRITE
                    || renderMode == LegacyTexturedRenderMode.TRANSLUCENT
                    || renderMode == LegacyTexturedRenderMode.TRANSLUCENT_NO_DEPTH_WRITE
                    || renderMode == LegacyTexturedRenderMode.TRANSLUCENT_DECAL_NO_DEPTH_WRITE
                    || renderMode == LegacyTexturedRenderMode.TRANSLUCENT_DEPTH_WRITE;
        }

        private static boolean canUseInstancedUntexturedPath(LegacyTexturedRenderMode renderMode, int alpha) {
            return (!renderMode.translucent() && alpha == 255)
                    || (supportsInstancedNormalAlphaTail(renderMode) && HbmRenderFrameCulling.inMachineRendererScope());
        }

        private static boolean canUseIrisUntexturedSingleMeshPath(HbmRenderFrameFlags.Snapshot flags,
                LegacyTexturedRenderMode renderMode, int alpha) {
            boolean safeSolidCompanion = !renderMode.translucent() && alpha == 255;
            boolean transparentCompanion = supportsSingleMeshUntexturedTransparent(renderMode);
            return flags.experimentalGpuBackendEnabled()
                    && flags.irisExtendedShaderPathEnabled()
                    && flags.shaderPackDetected()
                    && (safeSolidCompanion || transparentCompanion)
                    && RenderSystem.isOnRenderThread();
        }

        private static boolean canUseIrisLineTransientCompanionPath(HbmRenderFrameFlags.Snapshot flags,
                LegacyTexturedRenderMode renderMode, int minimumAlpha) {
            return canUseIrisUntexturedSingleMeshPath(flags, renderMode, minimumAlpha);
        }

        private static boolean canUseIrisVertexColorTransientCompanionPath(HbmRenderFrameFlags.Snapshot flags,
                LegacyTexturedRenderMode renderMode, int minimumAlpha) {
            return canUseIrisUntexturedSingleMeshPath(flags, renderMode, minimumAlpha);
        }

        private static boolean canQueueIrisUntexturedCompanionPath(HbmRenderFrameFlags.Snapshot flags,
                LegacyTexturedRenderMode renderMode, int alpha) {
            return canUseIrisUntexturedSingleMeshPath(flags, renderMode, alpha)
                    && ((!renderMode.translucent() && alpha == 255)
                            || supportsIrisCompanionNormalAlphaTail(renderMode))
                    && !HbmShaderCompatibilityDetector.isRenderingShadowPass();
        }

        private static boolean canUseIrisSingleMeshPath(HbmRenderFrameFlags.Snapshot flags,
                LegacyTexturedRenderMode renderMode, int alpha, boolean legacyShadow, UvTransform uvTransform) {
            boolean safeOpaqueCompanion = !renderMode.translucent() && alpha == 255;
            boolean depthWriteTransparentCompanion = (isDepthWriteTransparentMode(renderMode)
                    && !flags.shaderShadowPass()) || supportsIrisCompanionNormalAlphaTail(renderMode);
            // Iris companion shaders do not carry our per-instance unlit flag.
            // Use the shared lightmap-only RenderType fallback for these materials.
            return renderMode != LegacyTexturedRenderMode.LIGHTMAP_ONLY_CUTOUT_NO_CULL
                    && renderMode != LegacyTexturedRenderMode.LIGHTMAP_ONLY_ADDITIVE_NO_DEPTH_WRITE
                    && renderMode != LegacyTexturedRenderMode.LIGHTMAP_ONLY_ADDITIVE_DEPTH_WRITE
                    && renderMode != LegacyTexturedRenderMode.LIGHTMAP_ONLY_TRANSLUCENT_NO_DEPTH_WRITE
                    && flags.experimentalGpuBackendEnabled()
                    && flags.irisExtendedShaderPathEnabled()
                    && flags.shaderPackDetected()
                    && (safeOpaqueCompanion || depthWriteTransparentCompanion)
                    && !legacyShadow
                    && uvTransform.gpuMeshCacheable()
                    && RenderSystem.isOnRenderThread();
        }

        private static boolean canUseIrisTexturedTransientCompanionPath(HbmRenderFrameFlags.Snapshot flags,
                LegacyTexturedRenderMode renderMode, int alpha, boolean legacyShadow, UvTransform uvTransform) {
            boolean safeOpaqueCompanion = !renderMode.translucent() && alpha == 255;
            boolean transparentMainPassCompanion = !flags.shaderShadowPass()
                    && (isDepthWriteTransparentMode(renderMode)
                    || supportsIrisCompanionAdditiveTail(renderMode)
                    || supportsIrisCompanionNormalAlphaTail(renderMode));
            // Iris companion shaders do not carry our per-instance unlit flag.
            // Use the shared lightmap-only RenderType fallback for these materials.
            return renderMode != LegacyTexturedRenderMode.LIGHTMAP_ONLY_CUTOUT_NO_CULL
                    && renderMode != LegacyTexturedRenderMode.LIGHTMAP_ONLY_ADDITIVE_NO_DEPTH_WRITE
                    && renderMode != LegacyTexturedRenderMode.LIGHTMAP_ONLY_ADDITIVE_DEPTH_WRITE
                    && renderMode != LegacyTexturedRenderMode.LIGHTMAP_ONLY_TRANSLUCENT_NO_DEPTH_WRITE
                    && flags.experimentalGpuBackendEnabled()
                    && flags.irisExtendedShaderPathEnabled()
                    && flags.shaderPackDetected()
                    && (safeOpaqueCompanion || transparentMainPassCompanion)
                    && !legacyShadow
                    && uvTransform.gpuMeshCacheable()
                    && RenderSystem.isOnRenderThread();
        }

        private static boolean canUseIrisDynamicUvTransientCompanionPath(HbmRenderFrameFlags.Snapshot flags,
                LegacyTexturedRenderMode renderMode, int alpha, boolean legacyShadow, UvTransform uvTransform) {
            boolean shadowNormalAlpha = supportsIrisCompanionNormalAlphaTail(renderMode)
                    && flags.experimentalGpuBackendEnabled()
                    && flags.irisExtendedShaderPathEnabled()
                    && flags.shaderPackDetected()
                    && !legacyShadow
                    && RenderSystem.isOnRenderThread();
            return !uvTransform.gpuMeshCacheable()
                    && (canUseIrisTexturedTransientCompanionPath(flags, renderMode, alpha, legacyShadow,
                            UvTransform.DEFAULT) || shadowNormalAlpha);
        }

        private static boolean canQueueIrisCompanionPath(HbmRenderFrameFlags.Snapshot flags,
                LegacyTexturedRenderMode renderMode, int alpha, boolean legacyShadow, UvTransform uvTransform) {
            boolean safeOpaqueCompanion = !renderMode.translucent() && alpha == 255;
            boolean safeAdditiveTail = supportsIrisCompanionAdditiveTail(renderMode);
            boolean safeNormalAlphaTail = supportsIrisCompanionNormalAlphaTail(renderMode);
            // Iris companion shaders do not carry our per-instance unlit flag.
            // Use the shared lightmap-only RenderType fallback for these materials.
            return renderMode != LegacyTexturedRenderMode.LIGHTMAP_ONLY_CUTOUT_NO_CULL
                    && renderMode != LegacyTexturedRenderMode.LIGHTMAP_ONLY_ADDITIVE_NO_DEPTH_WRITE
                    && renderMode != LegacyTexturedRenderMode.LIGHTMAP_ONLY_ADDITIVE_DEPTH_WRITE
                    && renderMode != LegacyTexturedRenderMode.LIGHTMAP_ONLY_TRANSLUCENT_NO_DEPTH_WRITE
                    && flags.experimentalGpuBackendEnabled()
                    && flags.irisExtendedShaderPathEnabled()
                    && flags.shaderPackDetected()
                    && (safeOpaqueCompanion || safeAdditiveTail || safeNormalAlphaTail)
                    && !legacyShadow
                    && uvTransform.gpuMeshCacheable()
                    && RenderSystem.isOnRenderThread()
                    && !HbmShaderCompatibilityDetector.isRenderingShadowPass();
        }

        private static boolean canUseIrisGlintTransientCompanionPath(HbmRenderFrameFlags.Snapshot flags,
                LegacyTexturedRenderMode renderMode, int alpha, boolean legacyShadow) {
            return flags.experimentalGpuBackendEnabled()
                    && flags.irisExtendedShaderPathEnabled()
                    && flags.shaderPackDetected()
                    && !flags.shaderShadowPass()
                    && isGlintRenderMode(renderMode)
                    && alpha == 255
                    && !legacyShadow
                    && RenderSystem.isOnRenderThread()
                    && !HbmShaderCompatibilityDetector.isRenderingShadowPass();
        }

        private static boolean canUseTransientTexturedSingleMeshPath(HbmRenderFrameFlags.Snapshot flags,
                LegacyTexturedRenderMode renderMode, int alpha, boolean legacyShadow, UvTransform uvTransform) {
            boolean transientOnlyMaterial = !uvTransform.gpuMeshCacheable() || isGlintRenderMode(renderMode);
            boolean supportedAlpha = alpha == 255 || renderMode.translucent();
            return flags.experimentalGpuBackendEnabled()
                    && flags.gpuBackendAllowed()
                    && !flags.shaderPackDetected()
                    && !flags.shaderShadowPass()
                    && transientOnlyMaterial
                    && supportedAlpha
                    && !legacyShadow
                    && RenderSystem.isOnRenderThread();
        }

        private static boolean supportsIrisCompanionAdditiveTail(LegacyTexturedRenderMode renderMode) {
            return renderMode == LegacyTexturedRenderMode.ADDITIVE_NO_DEPTH_WRITE
                    || renderMode == LegacyTexturedRenderMode.ADDITIVE_CULL_NO_DEPTH_WRITE;
        }

        private static boolean supportsIrisCompanionNormalAlphaTail(LegacyTexturedRenderMode renderMode) {
            return renderMode == LegacyTexturedRenderMode.TRANSLUCENT_NO_DEPTH_WRITE;
        }

        private static boolean isIrisCompanionNormalAlphaMode(LegacyTexturedRenderMode renderMode) {
            return supportsIrisCompanionNormalAlphaTail(renderMode);
        }

        private static boolean supportsInstancedAdditiveTail(LegacyTexturedRenderMode renderMode) {
            return renderMode == LegacyTexturedRenderMode.ADDITIVE_NO_DEPTH_WRITE
                    || renderMode == LegacyTexturedRenderMode.LIGHTMAP_ONLY_ADDITIVE_NO_DEPTH_WRITE
                    || renderMode == LegacyTexturedRenderMode.ADDITIVE_CULL_NO_DEPTH_WRITE;
        }

        private static boolean supportsInstancedNormalAlphaTail(LegacyTexturedRenderMode renderMode) {
            return renderMode == LegacyTexturedRenderMode.TRANSLUCENT_NO_DEPTH_WRITE;
        }

        private static boolean isGlintRenderMode(LegacyTexturedRenderMode renderMode) {
            return renderMode == LegacyTexturedRenderMode.GLINT_NO_DEPTH_WRITE
                    || renderMode == LegacyTexturedRenderMode.GLINT_EQUAL_DEPTH
                    || renderMode == LegacyTexturedRenderMode.LIGHTMAP_ONLY_GLINT_EQUAL_DEPTH;
        }

        private static boolean supportsInstancedTail(LegacyTexturedRenderMode renderMode) {
            return supportsInstancedAdditiveTail(renderMode)
                    || supportsInstancedNormalAlphaTail(renderMode);
        }

        private static boolean isInstancedAdditiveMode(LegacyTexturedRenderMode renderMode) {
            return supportsInstancedAdditiveTail(renderMode);
        }

        private static boolean isInstancedNormalAlphaMode(LegacyTexturedRenderMode renderMode) {
            return supportsInstancedNormalAlphaTail(renderMode);
        }

        private static boolean supportsInstancedAlpha(LegacyTexturedRenderMode renderMode) {
            return supportsInstancedTail(renderMode);
        }

        private static boolean requiresInstancedGpuPath(LegacyTexturedRenderMode renderMode) {
            return supportsInstancedTail(renderMode);
        }

        private void renderTexturedTransientGpuDisabledCpuFallback(PreparedBatch batch,
                ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                int packedOverlay, int red, int green, int blue, int alpha, boolean legacyShadow, boolean smoothing,
                LegacyTexturedRenderMode renderMode, UvTransform uvTransform,
                RenderBackendFallbackReason originalFallbackReason) {
            recordGpuFallback(RenderBackendFallbackReason.GPU_DISABLED, batch.vertexCount(),
                    fallbackDetail("gpu-textured-transient:" + originalFallbackReason,
                            RenderBackendFallbackReason.GPU_DISABLED, batch, textureLocation, renderMode, 1));
            cpuFallback.renderTextured(batch, textureLocation, poseStack, buffer, packedLight, packedOverlay,
                    red, green, blue, alpha, legacyShadow, smoothing, renderMode, uvTransform);
        }

        private void renderUntexturedTransientGpuDisabledCpuFallback(PreparedBatch batch,
                PoseStack poseStack, MultiBufferSource buffer, int red, int green, int blue, int alpha,
                LegacyTexturedRenderMode renderMode, RenderBackendFallbackReason originalFallbackReason) {
            recordGpuFallback(RenderBackendFallbackReason.GPU_DISABLED, batch.vertexCount(),
                    fallbackDetail("gpu-untextured-transient:" + originalFallbackReason,
                            RenderBackendFallbackReason.GPU_DISABLED, batch, InventoryMenu.BLOCK_ATLAS,
                            renderMode, 1));
            cpuFallback.renderUntextured(batch, poseStack, buffer, red, green, blue, alpha, renderMode);
        }

        private void renderUntexturedVertexColorTransientGpuDisabledCpuFallback(
                UntexturedVertexColorTransientQuad quad, PoseStack poseStack, MultiBufferSource buffer,
                LegacyTexturedRenderMode renderMode, RenderBackendFallbackReason originalFallbackReason) {
            recordGpuFallback(RenderBackendFallbackReason.GPU_DISABLED, 4,
                    fallbackDetail("gpu-vertex-color-transient:" + originalFallbackReason,
                            RenderBackendFallbackReason.GPU_DISABLED, "direct_quad", InventoryMenu.BLOCK_ATLAS,
                            renderMode, 4, 1));
            renderUntexturedVertexColorTransientCpu(quad, poseStack, buffer, renderMode);
        }

        private void renderUntexturedVertexColorTransientTriangleGpuDisabledCpuFallback(
                UntexturedVertexColorTransientTriangle triangle, PoseStack poseStack, MultiBufferSource buffer,
                LegacyTexturedRenderMode renderMode, RenderBackendFallbackReason originalFallbackReason) {
            recordGpuFallback(RenderBackendFallbackReason.GPU_DISABLED, 3,
                    fallbackDetail("gpu-vertex-color-triangle-transient:" + originalFallbackReason,
                            RenderBackendFallbackReason.GPU_DISABLED, "direct_triangle",
                            InventoryMenu.BLOCK_ATLAS, renderMode, 3, 1));
            renderUntexturedVertexColorTransientCpu(triangle, poseStack, buffer, renderMode);
        }

        private void renderUntexturedVertexColorTransientTrianglesGpuDisabledCpuFallback(
                List<UntexturedVertexColorTransientTriangle> triangles, PoseStack poseStack,
                MultiBufferSource buffer, LegacyTexturedRenderMode renderMode,
                RenderBackendFallbackReason originalFallbackReason) {
            int vertices = triangles.size() * 3;
            recordGpuFallback(RenderBackendFallbackReason.GPU_DISABLED, vertices,
                    fallbackDetail("gpu-vertex-color-triangle-batch-transient:" + originalFallbackReason,
                            RenderBackendFallbackReason.GPU_DISABLED, "direct_triangle_batch",
                            InventoryMenu.BLOCK_ATLAS, renderMode, vertices, 1));
            renderUntexturedVertexColorTransientTrianglesCpu(triangles, poseStack, buffer, renderMode);
        }

        private void renderUntexturedLineGpuDisabledCpuFallback(List<UntexturedLineTransient> lines,
                PoseStack poseStack, MultiBufferSource buffer, LegacyTexturedRenderMode renderMode, float lineWidth,
                RenderBackendFallbackReason originalFallbackReason) {
            int vertices = lines.size() * 2;
            recordGpuFallback(RenderBackendFallbackReason.GPU_DISABLED, vertices,
                    fallbackDetail("gpu-line-transient:" + originalFallbackReason,
                            RenderBackendFallbackReason.GPU_DISABLED, "direct_lines", InventoryMenu.BLOCK_ATLAS,
                            renderMode, vertices, 1));
            renderUntexturedLineTransientCpu(lines, poseStack, buffer, renderMode, lineWidth);
        }

        private void renderTexturedCpuFallback(RenderBackendFallbackReason reason, PreparedBatch batch,
                ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                int packedOverlay, int red, int green, int blue, int alpha, boolean legacyShadow, boolean smoothing,
                LegacyTexturedRenderMode renderMode, UvTransform uvTransform) {
            recordGpuFallback(reason, batch.vertexCount(),
                    fallbackDetail("gpu-textured", reason, batch, textureLocation, renderMode, 1));
            cpuFallback.renderTextured(batch, textureLocation, poseStack, buffer, packedLight, packedOverlay,
                    red, green, blue, alpha, legacyShadow, smoothing, renderMode, uvTransform);
            // Iris cannot carry lightmap-only fluid. Its CPU type shares the fallback builder,
            // so a material switch finishes all but the last primitive before queued glass draws.
            if (renderMode == LegacyTexturedRenderMode.LIGHTMAP_ONLY_CUTOUT_NO_CULL
                    && HbmRenderFrameCulling.inMachineRendererScope() && HbmRenderFrameFlags.canDefer(buffer)
                    && HbmRenderFrameFlags.current().irisExtendedShaderPathEnabled()
                    && !LegacyItemRenderContext.isActive() && !LegacyModelViewRenderContext.isActive()
                    && !HbmShaderCompatibilityDetector.isRenderingShadowPass()
                    && buffer instanceof MultiBufferSource.BufferSource world) {
                VertexFormat.Mode primitive = batch.triangleVertices().isEmpty()
                        ? VertexFormat.Mode.QUADS : VertexFormat.Mode.TRIANGLES;
                pendingMachineCutout = new OrderedOpaqueTarget(world, renderMode.renderType(textureLocation, primitive),
                        HbmRenderFrameCulling.currentMachineRendererSubmissionScope());
            }
        }

        private void renderTexturedIrisCompanionCpuFallback(RenderBackendFallbackReason reason, PreparedBatch batch,
                ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                int packedOverlay, int red, int green, int blue, int alpha, boolean legacyShadow, boolean smoothing,
                LegacyTexturedRenderMode renderMode, UvTransform uvTransform) {
            renderTexturedStaticFadeCpuFallback(reason, batch, textureLocation, poseStack, buffer, packedLight,
                    packedOverlay, red, green, blue, alpha, legacyShadow, smoothing, renderMode, uvTransform);
        }

        private void renderTexturedStaticFadeCpuFallback(RenderBackendFallbackReason reason, PreparedBatch batch,
                ResourceLocation textureLocation, PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                int packedOverlay, int red, int green, int blue, int alpha, boolean legacyShadow, boolean smoothing,
                LegacyTexturedRenderMode renderMode, UvTransform uvTransform) {
            float fadeAlpha = HbmRenderFrameCulling.currentStaticModelFade();
            if (fadeAlpha < 0.0F) {
                return;
            }
            boolean faded = fadeAlpha < 0.999F;
            LegacyTexturedRenderMode effectiveRenderMode = fadeRenderMode(renderMode, faded);
            renderTexturedCpuFallback(reason, batch, textureLocation, poseStack, buffer, packedLight, packedOverlay,
                    red, green, blue, fadedAlpha(alpha, fadeAlpha), legacyShadow, smoothing, effectiveRenderMode,
                    uvTransform);
        }

        private void renderSpriteCpuFallback(RenderBackendFallbackReason reason, PreparedBatch batch,
                TextureAtlasSprite sprite, PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                int packedOverlay, int red, int green, int blue, int alpha, boolean legacyShadow,
                boolean partBrightness, LegacyTexturedRenderMode renderMode, UvTransform uvTransform) {
            recordGpuFallback(reason, batch.vertexCount(),
                    fallbackDetail("gpu-sprite", reason, batch, InventoryMenu.BLOCK_ATLAS, renderMode, 1));
            cpuFallback.renderSprite(batch, sprite, poseStack, buffer, packedLight, packedOverlay,
                    red, green, blue, alpha, legacyShadow, partBrightness, renderMode, uvTransform);
        }

        private void renderSpriteIrisCompanionCpuFallback(RenderBackendFallbackReason reason, PreparedBatch batch,
                TextureAtlasSprite sprite, PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                int packedOverlay, int red, int green, int blue, int alpha, boolean legacyShadow,
                boolean partBrightness, LegacyTexturedRenderMode renderMode, UvTransform uvTransform) {
            renderSpriteStaticFadeCpuFallback(reason, batch, sprite, poseStack, buffer, packedLight, packedOverlay,
                    red, green, blue, alpha, legacyShadow, partBrightness, renderMode, uvTransform);
        }

        private void renderSpriteStaticFadeCpuFallback(RenderBackendFallbackReason reason, PreparedBatch batch,
                TextureAtlasSprite sprite, PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                int packedOverlay, int red, int green, int blue, int alpha, boolean legacyShadow,
                boolean partBrightness, LegacyTexturedRenderMode renderMode, UvTransform uvTransform) {
            float fadeAlpha = HbmRenderFrameCulling.currentStaticModelFade();
            if (fadeAlpha < 0.0F) {
                return;
            }
            boolean faded = fadeAlpha < 0.999F;
            LegacyTexturedRenderMode effectiveRenderMode = fadeRenderMode(renderMode, faded);
            renderSpriteCpuFallback(reason, batch, sprite, poseStack, buffer, packedLight, packedOverlay,
                    red, green, blue, fadedAlpha(alpha, fadeAlpha), legacyShadow, partBrightness,
                    effectiveRenderMode, uvTransform);
        }

        private void renderUntexturedCpuFallback(RenderBackendFallbackReason reason, PreparedBatch batch,
                PoseStack poseStack, MultiBufferSource buffer, int red, int green, int blue, int alpha,
                LegacyTexturedRenderMode renderMode) {
            recordGpuFallback(reason, batch.vertexCount(),
                    fallbackDetail("gpu-untextured", reason, batch, InventoryMenu.BLOCK_ATLAS, renderMode, 1));
            cpuFallback.renderUntextured(batch, poseStack, buffer, red, green, blue, alpha, renderMode);
        }

        private void renderUntexturedStaticFadeCpuFallback(RenderBackendFallbackReason reason, PreparedBatch batch,
                PoseStack poseStack, MultiBufferSource buffer, int red, int green, int blue, int alpha,
                LegacyTexturedRenderMode renderMode) {
            float fadeAlpha = HbmRenderFrameCulling.currentStaticModelFade();
            if (fadeAlpha < 0.0F) {
                return;
            }
            boolean faded = fadeAlpha < 0.999F;
            LegacyTexturedRenderMode effectiveRenderMode = fadeRenderMode(renderMode, faded);
            renderUntexturedCpuFallback(reason, batch, poseStack, buffer, red, green, blue,
                    fadedAlpha(alpha, fadeAlpha), effectiveRenderMode);
        }

        private boolean drawTransientTexturedSingleMesh(PreparedBatch batch, ResourceLocation textureLocation,
                PoseStack poseStack, int packedLight, int packedOverlay, int red, int green, int blue, int alpha,
                boolean smoothing, LegacyTexturedRenderMode renderMode, UvTransform uvTransform) {
            float fadeAlpha = HbmRenderFrameCulling.currentStaticModelFade();
            if (fadeAlpha < 0.0F) {
                return true;
            }
            boolean faded = fadeAlpha < 0.999F;
            LegacyTexturedRenderMode effectiveRenderMode = fadeRenderMode(renderMode, faded);
            int effectiveAlpha = fadedAlpha(alpha, fadeAlpha);
            boolean drew = false;
            if (!batch.quadVertices().isEmpty()) {
                GpuMesh mesh = uploadTransientTexturedMesh(VertexFormat.Mode.QUADS, packedLight, packedOverlay,
                        red, green, blue, effectiveAlpha, smoothing, uvTransform, batch.quadVertices());
                try {
                    drawMesh(mesh, effectiveRenderMode.renderType(textureLocation, VertexFormat.Mode.QUADS),
                            poseStack);
                } finally {
                    safeClose(mesh, "transient textured quad mesh");
                }
                drew = true;
            }
            if (!batch.triangleVertices().isEmpty()) {
                GpuMesh mesh = uploadTransientTexturedMesh(VertexFormat.Mode.TRIANGLES, packedLight,
                        packedOverlay, red, green, blue, effectiveAlpha, smoothing, uvTransform,
                        batch.triangleVertices());
                try {
                    drawMesh(mesh, effectiveRenderMode.renderType(textureLocation, VertexFormat.Mode.TRIANGLES),
                            poseStack);
                } finally {
                    safeClose(mesh, "transient textured triangle mesh");
                }
                drew = true;
            }
            return drew;
        }

        private boolean drawTransientSpriteSingleMesh(PreparedBatch batch, TextureAtlasSprite sprite,
                PoseStack poseStack, int packedLight, int packedOverlay, int red, int green, int blue, int alpha,
                LegacyTexturedRenderMode renderMode, UvTransform uvTransform) {
            float fadeAlpha = HbmRenderFrameCulling.currentStaticModelFade();
            if (fadeAlpha < 0.0F) {
                return true;
            }
            boolean faded = fadeAlpha < 0.999F;
            LegacyTexturedRenderMode effectiveRenderMode = fadeRenderMode(renderMode, faded);
            int effectiveAlpha = fadedAlpha(alpha, fadeAlpha);
            boolean drew = false;
            if (!batch.quadVertices().isEmpty()) {
                GpuMesh mesh = uploadTransientSpriteMesh(VertexFormat.Mode.QUADS, sprite, packedLight,
                        packedOverlay, red, green, blue, effectiveAlpha, uvTransform, batch.quadVertices());
                try {
                    drawMesh(mesh, effectiveRenderMode.renderType(InventoryMenu.BLOCK_ATLAS,
                            VertexFormat.Mode.QUADS), poseStack);
                } finally {
                    safeClose(mesh, "transient sprite quad mesh");
                }
                drew = true;
            }
            if (!batch.triangleVertices().isEmpty()) {
                GpuMesh mesh = uploadTransientSpriteMesh(VertexFormat.Mode.TRIANGLES, sprite, packedLight,
                        packedOverlay, red, green, blue, effectiveAlpha, uvTransform,
                        batch.triangleVertices());
                try {
                    drawMesh(mesh, effectiveRenderMode.renderType(InventoryMenu.BLOCK_ATLAS,
                            VertexFormat.Mode.TRIANGLES), poseStack);
                } finally {
                    safeClose(mesh, "transient sprite triangle mesh");
                }
                drew = true;
            }
            return drew;
        }

        private boolean queueInstanced(PreparedBatch batch, ResourceLocation textureLocation, PoseStack poseStack,
                MultiBufferSource buffer, int packedLight, int packedOverlay, int red, int green, int blue, int alpha,
                boolean smoothing, LegacyTexturedRenderMode renderMode, UvTransform uvTransform,
                boolean useSlicedLight) {
            clearInstancedQueueFallback();
            float fadeAlpha = HbmRenderFrameCulling.currentStaticModelFade();
            if (fadeAlpha < 0.0F) {
                return true;
            }
            if (!UvTransform.DEFAULT.equals(uvTransform)) {
                recordInstancedQueueFallback(RenderBackendFallbackReason.GPU_UNSUPPORTED_UV_TRANSFORM, 1, renderMode,
                        fallbackDetail("instanced-queue-textured",
                                RenderBackendFallbackReason.GPU_UNSUPPORTED_UV_TRANSFORM, batch, textureLocation,
                                renderMode, 1));
                return false;
            }
            if (HbmOptimizedRenderShaders.blockLitInstancedShader() == null) {
                recordInstancedQueueFallback(RenderBackendFallbackReason.INSTANCING_SHADER_UNAVAILABLE, 1, renderMode,
                        fallbackDetail("instanced-queue-textured",
                                RenderBackendFallbackReason.INSTANCING_SHADER_UNAVAILABLE, batch, textureLocation,
                                renderMode, 1));
                return false;
            }
            RenderBackendFallbackReason uploadReason = instancedUploadUnavailableReason();
            if (uploadReason != RenderBackendFallbackReason.NONE) {
                recordInstancedQueueFallback(uploadReason, 1, renderMode,
                        fallbackDetail("instanced-queue-textured", uploadReason, batch, textureLocation,
                                renderMode, 1));
                return false;
            }
            boolean queued = false;
            if (!batch.quadVertices().isEmpty()) {
                InstancedMesh mesh = instancedMeshFor(batch, VertexFormat.Mode.QUADS, smoothing,
                        GpuMeshKind.TEXTURED, null,
                        batch.quadVertices());
                queueInstanced(mesh, textureLocation, renderMode, poseStack, buffer, packedLight, packedOverlay,
                        red, green, blue, alpha, uvTransform, fadeAlpha, useSlicedLight);
                queued = true;
            }
            if (!batch.triangleVertices().isEmpty()) {
                InstancedMesh mesh = instancedMeshFor(batch, VertexFormat.Mode.TRIANGLES, smoothing,
                        GpuMeshKind.TEXTURED, null,
                        batch.triangleVertices());
                queueInstanced(mesh, textureLocation, renderMode, poseStack, buffer, packedLight, packedOverlay,
                        red, green, blue, alpha, uvTransform, fadeAlpha, useSlicedLight);
                queued = true;
            }
            if (queued) {
                clearInstancedQueueFallback();
            }
            return queued;
        }

        private boolean queueInstancedSprite(PreparedBatch batch, TextureAtlasSprite sprite, PoseStack poseStack,
                MultiBufferSource buffer, int packedLight, int packedOverlay, int red, int green, int blue, int alpha,
                LegacyTexturedRenderMode renderMode, UvTransform uvTransform, boolean useSlicedLight) {
            clearInstancedQueueFallback();
            float fadeAlpha = HbmRenderFrameCulling.currentStaticModelFade();
            if (fadeAlpha < 0.0F) {
                return true;
            }
            if (!UvTransform.DEFAULT.equals(uvTransform)) {
                recordInstancedQueueFallback(RenderBackendFallbackReason.GPU_UNSUPPORTED_UV_TRANSFORM, 1, renderMode,
                        fallbackDetail("instanced-queue-sprite",
                                RenderBackendFallbackReason.GPU_UNSUPPORTED_UV_TRANSFORM, batch,
                                InventoryMenu.BLOCK_ATLAS, renderMode, 1));
                return false;
            }
            if (HbmOptimizedRenderShaders.blockLitInstancedShader() == null) {
                recordInstancedQueueFallback(RenderBackendFallbackReason.INSTANCING_SHADER_UNAVAILABLE, 1, renderMode,
                        fallbackDetail("instanced-queue-sprite",
                                RenderBackendFallbackReason.INSTANCING_SHADER_UNAVAILABLE, batch,
                                InventoryMenu.BLOCK_ATLAS, renderMode, 1));
                return false;
            }
            RenderBackendFallbackReason uploadReason = instancedUploadUnavailableReason();
            if (uploadReason != RenderBackendFallbackReason.NONE) {
                recordInstancedQueueFallback(uploadReason, 1, renderMode,
                        fallbackDetail("instanced-queue-sprite", uploadReason, batch,
                                InventoryMenu.BLOCK_ATLAS, renderMode, 1));
                return false;
            }
            boolean queued = false;
            if (!batch.quadVertices().isEmpty()) {
                InstancedMesh mesh = instancedMeshFor(batch, VertexFormat.Mode.QUADS, false,
                        GpuMeshKind.SPRITE, sprite,
                        batch.quadVertices());
                queueInstanced(mesh, InventoryMenu.BLOCK_ATLAS, renderMode, poseStack, buffer, packedLight,
                        packedOverlay, red, green, blue, alpha, uvTransform, fadeAlpha, useSlicedLight);
                queued = true;
            }
            if (!batch.triangleVertices().isEmpty()) {
                InstancedMesh mesh = instancedMeshFor(batch, VertexFormat.Mode.TRIANGLES, false,
                        GpuMeshKind.SPRITE, sprite,
                        batch.triangleVertices());
                queueInstanced(mesh, InventoryMenu.BLOCK_ATLAS, renderMode, poseStack, buffer, packedLight,
                        packedOverlay, red, green, blue, alpha, uvTransform, fadeAlpha, useSlicedLight);
                queued = true;
            }
            if (queued) {
                clearInstancedQueueFallback();
            }
            return queued;
        }

        private boolean queueInstancedUntextured(PreparedBatch batch, PoseStack poseStack, MultiBufferSource buffer,
                int red, int green, int blue, int alpha, LegacyTexturedRenderMode renderMode,
                boolean useSlicedLight) {
            clearInstancedQueueFallback();
            float fadeAlpha = HbmRenderFrameCulling.currentStaticModelFade();
            if (fadeAlpha < 0.0F) {
                return true;
            }
            if (HbmOptimizedRenderShaders.blockUntexturedInstancedShader() == null) {
                recordInstancedQueueFallback(RenderBackendFallbackReason.INSTANCING_SHADER_UNAVAILABLE, 1, renderMode,
                        fallbackDetail("instanced-queue-untextured",
                                RenderBackendFallbackReason.INSTANCING_SHADER_UNAVAILABLE, batch,
                                InventoryMenu.BLOCK_ATLAS, renderMode, 1));
                return false;
            }
            RenderBackendFallbackReason uploadReason = instancedUploadUnavailableReason();
            if (uploadReason != RenderBackendFallbackReason.NONE) {
                recordInstancedQueueFallback(uploadReason, 1, renderMode,
                        fallbackDetail("instanced-queue-untextured", uploadReason, batch,
                                InventoryMenu.BLOCK_ATLAS, renderMode, 1));
                return false;
            }
            boolean queued = false;
            if (!batch.quadVertices().isEmpty()) {
                InstancedMesh mesh = instancedMeshFor(batch, VertexFormat.Mode.QUADS, false,
                        GpuMeshKind.UNTEXTURED, null, batch.quadVertices());
                queueInstanced(mesh, InventoryMenu.BLOCK_ATLAS, renderMode, poseStack, buffer,
                        LightTexture.FULL_BRIGHT, 0, red, green, blue, alpha, UvTransform.DEFAULT, fadeAlpha,
                        useSlicedLight);
                queued = true;
            }
            if (!batch.triangleVertices().isEmpty()) {
                InstancedMesh mesh = instancedMeshFor(batch, VertexFormat.Mode.TRIANGLES, false,
                        GpuMeshKind.UNTEXTURED, null, batch.triangleVertices());
                queueInstanced(mesh, InventoryMenu.BLOCK_ATLAS, renderMode, poseStack, buffer,
                        LightTexture.FULL_BRIGHT, 0, red, green, blue, alpha, UvTransform.DEFAULT, fadeAlpha,
                        useSlicedLight);
                queued = true;
            }
            if (queued) {
                clearInstancedQueueFallback();
            }
            return queued;
        }

        private void queueInstanced(InstancedMesh mesh, ResourceLocation textureLocation, LegacyTexturedRenderMode renderMode,
                PoseStack poseStack, MultiBufferSource buffer, int packedLight, int packedOverlay,
                int red, int green, int blue, int alpha, UvTransform uvTransform, float fadeAlpha,
                boolean useSlicedLight) {
            if (fadeAlpha < 0.0F) {
                return;
            }
            boolean faded = fadeAlpha < 0.999F;
            LegacyTexturedRenderMode effectiveRenderMode = fadeRenderMode(renderMode, faded);
            InstancedBatch batch = pendingInstancedBatch(mesh, textureLocation, effectiveRenderMode);
            boolean newBatch = batch.instances().isEmpty();
            PoseStack.Pose pose = poseStack.last();
            Matrix4f modelView = pose.pose();
            boolean entityModel = HbmRenderFrameFlags.isEntityModelScope();
            boolean sampleSlicedLight = !entityModel && packedLight != LightTexture.FULL_BRIGHT && useSlicedLight;
            LegacyRenderLighting.InstanceLightProbe lightProbe = entityModel
                    || mesh.key.geometryKey.lightDomain != null && mesh.key.geometryKey.lightDomain.uniform
                    ? LegacyRenderLighting.SlicedLightProbe.uniform(packedLight)
                    : mesh.sampleInstanceLightProbe(modelView, packedLight, sampleSlicedLight);
            batch.addInstance(instancedInstanceArena.add(pose, buffer, packedLight, packedOverlay,
                    red, green, blue, alpha, uvTransform, fadeAlpha,
                    lightProbe,
                    renderMode == LegacyTexturedRenderMode.LIGHTMAP_ONLY_ADDITIVE_NO_DEPTH_WRITE
                            || renderMode == LegacyTexturedRenderMode.LIGHTMAP_ONLY_CUTOUT_NO_CULL));
            instancedQueuedInstances++;
            currentFrameInstancedQueuedInstances++;
            if (isInstancedAdditiveMode(effectiveRenderMode)) {
                instancedAdditiveQueuedInstances++;
                currentFrameInstancedAdditiveQueuedInstances++;
            }
            if (HbmRenderFrameCulling.shouldRecordObjInstancedHotParts()) {
                HbmRenderFrameCulling.recordObjInstancedQueue(
                        batch.hotPartKey(),
                        mesh.vertexCount(), 1, newBatch, faded);
            } else {
                HbmRenderFrameCulling.recordObjInstancedQueue(1, newBatch, faded);
            }
            if (newBatch) {
                instancedQueuedBatches++;
                currentFrameInstancedQueuedBatches++;
                if (isInstancedAdditiveMode(effectiveRenderMode)) {
                    instancedAdditiveQueuedBatches++;
                    currentFrameInstancedAdditiveQueuedBatches++;
                }
            }
        }

        private static String instancedHotPartKey(InstancedMesh mesh, ResourceLocation textureLocation,
                LegacyTexturedRenderMode renderMode) {
            InstancedMeshKey key = mesh.key();
            return key.stablePartKey() + "|tex=" + textureLocation + "|mode=" + renderMode;
        }

        private static LegacyTexturedRenderMode fadeRenderMode(LegacyTexturedRenderMode renderMode, boolean faded) {
            if (!faded || renderMode.translucent()) {
                return renderMode;
            }
            return LegacyTexturedRenderMode.TRANSLUCENT_NO_DEPTH_WRITE;
        }

        private boolean queueIrisCompanion(PreparedBatch batch, ResourceLocation textureLocation, PoseStack poseStack,
                MultiBufferSource buffer, int packedLight, int packedOverlay, int red, int green, int blue, int alpha,
                boolean smoothing, LegacyTexturedRenderMode renderMode, UvTransform uvTransform) {
            float fadeAlpha = HbmRenderFrameCulling.currentStaticModelFade();
            if (fadeAlpha < 0.0F) {
                return true;
            }
            boolean queued = false;
            if (!batch.quadVertices().isEmpty()) {
                queueIrisCompanionPart(GpuMeshKind.TEXTURED, batch.stableKey(), batch.quadVertices(),
                        batch.geometryKey(), VertexFormat.Mode.QUADS, null, textureLocation, renderMode,
                        poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha, smoothing,
                        uvTransform, fadeAlpha);
                queued = true;
            }
            if (!batch.triangleVertices().isEmpty()) {
                queueIrisCompanionPart(GpuMeshKind.TEXTURED, batch.stableKey(), batch.triangleVertices(),
                        batch.geometryKey(), VertexFormat.Mode.TRIANGLES, null, textureLocation, renderMode,
                        poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha, smoothing,
                        uvTransform, fadeAlpha);
                queued = true;
            }
            return queued;
        }

        private boolean queueIrisCompanionSprite(PreparedBatch batch, TextureAtlasSprite sprite, PoseStack poseStack,
                MultiBufferSource buffer, int packedLight, int packedOverlay, int red, int green, int blue, int alpha,
                LegacyTexturedRenderMode renderMode, UvTransform uvTransform) {
            float fadeAlpha = HbmRenderFrameCulling.currentStaticModelFade();
            if (fadeAlpha < 0.0F) {
                return true;
            }
            boolean queued = false;
            if (!batch.quadVertices().isEmpty()) {
                queueIrisCompanionPart(GpuMeshKind.SPRITE, batch.stableKey(), batch.quadVertices(),
                        batch.geometryKey(), VertexFormat.Mode.QUADS, sprite, InventoryMenu.BLOCK_ATLAS,
                        renderMode, poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha,
                        false, uvTransform, fadeAlpha);
                queued = true;
            }
            if (!batch.triangleVertices().isEmpty()) {
                queueIrisCompanionPart(GpuMeshKind.SPRITE, batch.stableKey(), batch.triangleVertices(),
                        batch.geometryKey(), VertexFormat.Mode.TRIANGLES, sprite, InventoryMenu.BLOCK_ATLAS,
                        renderMode, poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha,
                        false, uvTransform, fadeAlpha);
                queued = true;
            }
            return queued;
        }

        private boolean queueIrisCompanionUntextured(PreparedBatch batch, PoseStack poseStack,
                MultiBufferSource buffer, int red, int green, int blue, int alpha,
                LegacyTexturedRenderMode renderMode) {
            float fadeAlpha = HbmRenderFrameCulling.currentStaticModelFade();
            if (fadeAlpha < 0.0F) {
                return true;
            }
            ResourceLocation textureLocation = irisUntexturedWhiteTexture();
            boolean queued = false;
            if (!batch.quadVertices().isEmpty()) {
                queueIrisCompanionPart(GpuMeshKind.UNTEXTURED, batch.stableKey(), batch.quadVertices(),
                        batch.geometryKey(), VertexFormat.Mode.QUADS, null, textureLocation, renderMode,
                        poseStack, buffer,
                        LightTexture.FULL_BRIGHT, 0, red, green, blue, alpha, false, UvTransform.DEFAULT,
                        fadeAlpha);
                queued = true;
            }
            if (!batch.triangleVertices().isEmpty()) {
                queueIrisCompanionPart(GpuMeshKind.UNTEXTURED, batch.stableKey(), batch.triangleVertices(),
                        batch.geometryKey(), VertexFormat.Mode.TRIANGLES, null, textureLocation, renderMode,
                        poseStack, buffer,
                        LightTexture.FULL_BRIGHT, 0, red, green, blue, alpha, false, UvTransform.DEFAULT,
                        fadeAlpha);
                queued = true;
            }
            return queued;
        }

        private void queueIrisCompanionPart(GpuMeshKind kind, String stablePartKey, List<PreparedVertex> vertices,
                PreparedGeometryKey geometryKey, VertexFormat.Mode sourceMode, TextureAtlasSprite sprite,
                ResourceLocation textureLocation, LegacyTexturedRenderMode renderMode, PoseStack poseStack,
                MultiBufferSource buffer, int packedLight, int packedOverlay, int red, int green, int blue,
                int alpha, boolean smoothing, UvTransform uvTransform, float fadeAlpha) {
            if (fadeAlpha < 0.0F) {
                return;
            }
            boolean faded = fadeAlpha < 0.999F;
            LegacyTexturedRenderMode effectiveRenderMode = fadeRenderMode(renderMode, faded);
            IrisCompanionQueuedBatch batch = pendingIrisCompanionBatch(kind, stablePartKey, geometryKey, sprite,
                    vertices.size(), sourceMode, smoothing, uvTransform, textureLocation, effectiveRenderMode,
                    vertices);
            boolean newBatch = batch.instances().isEmpty();
            irisCompanionInstancePool.add(batch, poseStack.last(), buffer, packedLight,
                    packedOverlay, red, green, blue, alpha, fadeAlpha);
            irisQueuedInstances++;
            currentFrameIrisQueuedInstances++;
            if (HbmRenderFrameCulling.shouldRecordObjInstancedHotParts()) {
                HbmRenderFrameCulling.recordObjInstancedQueue(
                        stablePartKey + "|tex=" + textureLocation + "|mode=" + effectiveRenderMode,
                        vertices.size(), 1, newBatch, faded);
            } else {
                HbmRenderFrameCulling.recordObjInstancedQueue(1, newBatch, faded);
            }
            if (newBatch) {
                irisQueuedBatches++;
                currentFrameIrisQueuedBatches++;
            }
        }

        private InstancedMesh instancedMeshFor(PreparedBatch batch, VertexFormat.Mode sourceMode, boolean smoothing,
                GpuMeshKind kind, TextureAtlasSprite sprite, List<PreparedVertex> vertices) {
            InstancedMesh cached = lastInstancedMesh(batch, sourceMode, smoothing, kind, sprite, vertices);
            if (cached != null) {
                return cached;
            }
            synchronized (instancedMeshes) {
                InstancedMeshKey key = instancedMeshKeys.keyFor(batch, sourceMode, smoothing, kind, sprite, vertices);
                if (failedInstancedKeys.contains(key)) {
                    throw new IllegalStateException("Instanced mesh upload previously failed for " + key);
                }
                InstancedMesh existing = instancedMeshes.get(key);
                if (existing != null) {
                    rememberLastInstancedMesh(batch, sourceMode, smoothing, kind, sprite, vertices, existing);
                    return existing;
                }
                gpuUploadAttempts.incrementAndGet();
                try {
                    InstancedMesh created = uploadInstancedMesh(key, sourceMode, smoothing, vertices);
                    instancedMeshes.put(key, created);
                    gpuBufferBytes.addAndGet(created.byteSize());
                    rememberLastInstancedMesh(batch, sourceMode, smoothing, kind, sprite, vertices, created);
                    return created;
                } catch (RuntimeException exception) {
                    if (!HbmInstancedGlCompat.isInstancingUnavailable(exception)) {
                        failedInstancedKeys.add(key);
                    }
                    gpuUploadFailures.incrementAndGet();
                    throw exception;
                }
            }
        }

        private InstancedMesh lastInstancedMesh(PreparedBatch batch, VertexFormat.Mode sourceMode, boolean smoothing,
                GpuMeshKind kind, TextureAtlasSprite sprite, List<PreparedVertex> vertices) {
            InstancedMesh mesh = lastInstancedMesh;
            if (mesh == null || mesh.closed().get()) {
                return null;
            }
            return lastInstancedMeshBatch == batch
                    && lastInstancedMeshSourceMode == sourceMode
                    && lastInstancedMeshSmoothing == smoothing
                    && lastInstancedMeshKind == kind
                    && lastInstancedMeshSprite == sprite
                    && lastInstancedMeshVertices == vertices
                    ? mesh
                    : null;
        }

        private void rememberLastInstancedMesh(PreparedBatch batch, VertexFormat.Mode sourceMode, boolean smoothing,
                GpuMeshKind kind, TextureAtlasSprite sprite, List<PreparedVertex> vertices, InstancedMesh mesh) {
            lastInstancedMeshBatch = batch;
            lastInstancedMeshSourceMode = sourceMode;
            lastInstancedMeshSmoothing = smoothing;
            lastInstancedMeshKind = kind;
            lastInstancedMeshSprite = sprite;
            lastInstancedMeshVertices = vertices;
            lastInstancedMesh = mesh;
        }

        private void clearLastInstancedMesh() {
            lastInstancedMeshBatch = null;
            lastInstancedMeshSourceMode = null;
            lastInstancedMeshSmoothing = false;
            lastInstancedMeshKind = null;
            lastInstancedMeshSprite = null;
            lastInstancedMeshVertices = null;
            lastInstancedMesh = null;
        }

        private InstancedBatch pendingInstancedBatch(InstancedMesh mesh, ResourceLocation textureLocation,
                LegacyTexturedRenderMode renderMode) {
            InstancedBatch cached = lastPendingInstancedBatch;
            if (cached != null
                    && lastPendingInstancedMesh == mesh
                    && lastPendingInstancedRenderMode == renderMode
                    && sameNullable(lastPendingInstancedTexture, textureLocation)) {
                return cached;
            }
            boolean stableIdentity = mesh != null && mesh.key() != null
                    && (mesh.key().sprite() == null || mesh.key().sprite().getClass() == TextureAtlasSprite.class)
                    && (textureLocation == null || textureLocation.getClass() == ResourceLocation.class);
            InstancedBatch batch = stableIdentity ? pendingInstancedIdentityBatches.get(mesh) : null;
            boolean knownMesh = batch != null;
            if (batch == null || batch.renderMode() != renderMode
                    || !sameNullable(batch.textureLocation(), textureLocation)) {
                instancedBatchLookup.prepare(mesh, textureLocation, renderMode);
                try {
                    batch = pendingInstancedBatches.get(instancedBatchLookup);
                } finally {
                    instancedBatchLookup.reset();
                }
                if (batch == null) {
                    batch = instancedBatchArena.add(mesh, textureLocation, renderMode);
                    pendingInstancedBatches.put(batch, batch);
                }
                if (stableIdentity && batch.mesh().key() == mesh.key()
                        && (batch.textureLocation() == null
                                || batch.textureLocation().getClass() == ResourceLocation.class)
                        && (knownMesh || pendingInstancedIdentityBatches.size() < InstancedBatchArena.MAX_RETAINED_BATCHES)) {
                    pendingInstancedIdentityBatches.put(mesh, batch);
                }
            }
            lastPendingInstancedBatch = batch;
            lastPendingInstancedMesh = mesh;
            lastPendingInstancedTexture = textureLocation;
            lastPendingInstancedRenderMode = renderMode;
            return batch;
        }

        private void clearPendingInstancedBatches() {
            pendingInstancedIdentityBatches.clear();
            boolean trimOversized = pendingInstancedBatches.size() > InstancedBatchArena.MAX_RETAINED_BATCHES;
            pendingInstancedBatches.clear();
            if (trimOversized) {
                pendingInstancedBatches.trim(InstancedBatchArena.MAX_RETAINED_BATCHES);
            }
            lastPendingInstancedBatch = null;
            lastPendingInstancedMesh = null;
            lastPendingInstancedTexture = null;
            lastPendingInstancedRenderMode = null;
        }

        private IrisCompanionQueuedBatch pendingIrisCompanionBatch(GpuMeshKind kind, String stablePartKey,
                PreparedGeometryKey geometryKey, TextureAtlasSprite sprite, int sourceVertices,
                VertexFormat.Mode sourceMode,
                boolean smoothing, UvTransform uvTransform, ResourceLocation textureLocation,
                LegacyTexturedRenderMode renderMode, List<PreparedVertex> vertices) {
            IrisCompanionQueuedBatch cached = lastPendingIrisCompanionBatch;
            if (cached != null
                    && lastPendingIrisCompanionKind == kind
                    && sameNullable(lastPendingIrisCompanionGeometryKey, geometryKey)
                    && lastPendingIrisCompanionSprite == sprite
                    && lastPendingIrisCompanionSourceVertices == sourceVertices
                    && lastPendingIrisCompanionSourceMode == sourceMode
                    && lastPendingIrisCompanionSmoothing == smoothing
                    && sameNullable(lastPendingIrisCompanionStablePartKey, stablePartKey)
                    && sameNullable(lastPendingIrisCompanionUvTransform, uvTransform)
                    && sameNullable(lastPendingIrisCompanionTexture, textureLocation)
                    && lastPendingIrisCompanionRenderMode == renderMode) {
                return cached;
            }
            IrisCompanionQueueKey key = irisCompanionQueueKeys.keyFor(kind, stablePartKey, geometryKey, sprite,
                    sourceVertices, sourceMode, smoothing, uvTransform, textureLocation, renderMode);
            IrisCompanionQueuedBatch batch = pendingIrisCompanionBatches.get(key);
            if (batch == null) {
                batch = new IrisCompanionQueuedBatch(key, vertices);
                pendingIrisCompanionBatches.put(key, batch);
            }
            lastPendingIrisCompanionBatch = batch;
            lastPendingIrisCompanionKind = kind;
            lastPendingIrisCompanionStablePartKey = stablePartKey;
            lastPendingIrisCompanionGeometryKey = geometryKey;
            lastPendingIrisCompanionSprite = sprite;
            lastPendingIrisCompanionSourceVertices = sourceVertices;
            lastPendingIrisCompanionSourceMode = sourceMode;
            lastPendingIrisCompanionSmoothing = smoothing;
            lastPendingIrisCompanionUvTransform = uvTransform;
            lastPendingIrisCompanionTexture = textureLocation;
            lastPendingIrisCompanionRenderMode = renderMode;
            return batch;
        }

        private static boolean sameNullable(Object left, Object right) {
            return left == right || (left != null && left.equals(right));
        }

        private void clearPendingIrisCompanionBatches() {
            pendingIrisCompanionBatches.clear();
            lastPendingIrisCompanionBatch = null;
            lastPendingIrisCompanionKind = null;
            lastPendingIrisCompanionStablePartKey = null;
            lastPendingIrisCompanionGeometryKey = null;
            lastPendingIrisCompanionSprite = null;
            lastPendingIrisCompanionSourceVertices = 0;
            lastPendingIrisCompanionSourceMode = null;
            lastPendingIrisCompanionSmoothing = false;
            lastPendingIrisCompanionUvTransform = null;
            lastPendingIrisCompanionTexture = null;
            lastPendingIrisCompanionRenderMode = null;
        }

        private void discardPendingIrisCompanionBatches() {
            for (IrisCompanionQueuedBatch batch : pendingIrisCompanionBatches.values()) {
                irisCompanionInstancePool.release(batch);
            }
            clearPendingIrisCompanionBatches();
        }

        private boolean canAttemptGpuMeshUpload() {
            if (!RenderSystem.isOnRenderThread()) {
                if (!warnedGpuMeshOffThreadUpload) {
                    warnedGpuMeshOffThreadUpload = true;
                    HbmNtm.LOGGER.warn(
                            "Legacy OBJ GPU mesh upload requested off render thread; using fallback for this frame");
                }
                return false;
            }
            if (HbmInstancedGlCompat.currentCapabilities() == null) {
                if (!warnedGpuMeshGlUnavailableUpload) {
                    warnedGpuMeshGlUnavailableUpload = true;
                    HbmNtm.LOGGER.warn(
                            "Legacy OBJ GPU mesh upload skipped because current GL context is unavailable");
                }
                return false;
            }
            return true;
        }

        private BufferBuilder gpuUploadBuilderFor(int initialCapacity) {
            if (gpuUploadBuilder == null) {
                gpuUploadBuilder = new BufferBuilder(Math.max(256, initialCapacity));
            } else if (gpuUploadBuilder.building()) {
                // A vertex emission failure can leave the reusable builder in its building state.
                // Discard that partial batch before the next upload so one bad draw cannot poison
                // every subsequent frame.
                gpuUploadBuilder.discard();
            }
            return gpuUploadBuilder;
        }

        private BufferBuilder irisUploadBuilderFor(int initialCapacity) {
            if (irisUploadBuilder == null) {
                irisUploadBuilder = new BufferBuilder(Math.max(256, initialCapacity));
            } else if (irisUploadBuilder.building()) {
                irisUploadBuilder.discard();
            }
            return irisUploadBuilder;
        }

        private RenderBackendFallbackReason instancedUploadUnavailableReason() {
            if (!RenderSystem.isOnRenderThread()) {
                if (!warnedInstancedOffThreadUpload) {
                    warnedInstancedOffThreadUpload = true;
                    HbmNtm.LOGGER.warn(
                            "Legacy OBJ instanced upload requested off render thread; using fallback for this frame");
                }
                return RenderBackendFallbackReason.GPU_NOT_RENDER_THREAD;
            }
            if (!HbmRenderFrameFlags.current().instancingGlReady()) {
                if (!warnedInstancedGlUnavailableUpload) {
                    warnedInstancedGlUnavailableUpload = true;
                    HbmNtm.LOGGER.warn(
                            "Legacy OBJ instanced upload skipped because current GL context lacks instancing entrypoints");
                }
                return RenderBackendFallbackReason.INSTANCING_UPLOAD_FAILED;
            }
            return RenderBackendFallbackReason.NONE;
        }

        private boolean canAttemptIrisCompanionUpload() {
            if (!RenderSystem.isOnRenderThread()) {
                if (!warnedIrisCompanionOffThreadUpload) {
                    warnedIrisCompanionOffThreadUpload = true;
                    HbmNtm.LOGGER.warn(
                            "Legacy OBJ Iris companion upload requested off render thread; using fallback for this frame");
                }
                return false;
            }
            if (HbmInstancedGlCompat.currentCapabilities() == null) {
                if (!warnedIrisCompanionGlUnavailableUpload) {
                    warnedIrisCompanionGlUnavailableUpload = true;
                    HbmNtm.LOGGER.warn(
                            "Legacy OBJ Iris companion upload skipped because current GL context is unavailable");
                }
                return false;
            }
            return true;
        }

        private InstancedMesh uploadInstancedMesh(InstancedMeshKey key, VertexFormat.Mode sourceMode,
                boolean smoothing, List<PreparedVertex> vertices) {
            OrderedLightDomain domain = key.geometryKey.lightDomain;
            InstancedMeshBounds bounds = InstancedMeshBounds.of(domain == null ? vertices : domain.vertices());

            int vao = 0;
            int vbo = 0;
            int instanceVbo = 0;
            int indexVbo = 0;
            boolean geometryTransferred = false;
            int previousVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
            int previousArrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
            IndexedInstancedGeometry geometry = buildInstancedGeometry(key.kind(), sourceMode, vertices,
                    smoothing, key.sprite(), bounds);
            try {
                ByteBuffer vertexBytes = geometry.vertexBytes();
                ByteBuffer indexBytes = geometry.indexBytes();
                vao = GL30.glGenVertexArrays();
                vbo = GL15.glGenBuffers();
                instanceVbo = GL15.glGenBuffers();
                indexVbo = GL15.glGenBuffers();
                if (vao == 0 || vbo == 0 || instanceVbo == 0 || indexVbo == 0) {
                    throw new IllegalStateException("Failed to allocate instanced OBJ GL buffers");
                }
                HbmGlVaoSafety.bindVertexArray(vao);
                GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
                GL15.glBufferData(GL15.GL_ARRAY_BUFFER, vertexBytes, GL15.GL_STATIC_DRAW);
                int vertexStride = INSTANCED_VERTEX_STRIDE_BYTES;
                GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, indexVbo);
                GL15.glBufferData(GL15.GL_ELEMENT_ARRAY_BUFFER, indexBytes, GL15.GL_STATIC_DRAW);
                GL20.glEnableVertexAttribArray(0);
                GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, vertexStride, 0L);
                GL20.glEnableVertexAttribArray(1);
                GL20.glVertexAttribPointer(1, 3, GL11.GL_FLOAT, false, vertexStride, 12L);
                GL20.glEnableVertexAttribArray(2);
                GL20.glVertexAttribPointer(2, 2, GL11.GL_FLOAT, false, vertexStride, 24L);
                GL20.glEnableVertexAttribArray(13);
                GL20.glVertexAttribPointer(13, 3, GL11.GL_FLOAT, false, vertexStride, 32L);

                GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, instanceVbo);
                int instanceStride = InstancedInstance.FLOATS * 4;
                for (int attribute = 3; attribute <= 12; attribute++) {
                    GL20.glEnableVertexAttribArray(attribute);
                    GL20.glVertexAttribPointer(attribute, 4, GL11.GL_FLOAT, false, instanceStride,
                            (long) (attribute - 3) * 16L);
                    HbmInstancedGlCompat.vertexAttribDivisor(attribute, 1);
                }
                InstancedMesh mesh = new InstancedMesh(key, sourceMode, List.copyOf(vertices), bounds, geometry,
                        domain == null ? lightSampleKey(key) : lightSampleKey(new InstancedMeshKey(key.kind,
                                domain.original.stableKey, domain.original.geometryKey, key.sprite,
                                domain.vertices().size(), domain.mode(), key.smoothing)),
                        vao, vbo, indexVbo, instanceVbo,
                        vertexBytes.limit() / vertexStride, indexBytes.limit() / Integer.BYTES,
                        (long) vertexBytes.limit() + indexBytes.limit(), new AtomicInteger(),
                        new AtomicBoolean());
                geometryTransferred = true;
                return mesh;
            } catch (RuntimeException | Error exception) {
                Throwable cleanupFailure = null;
                if (vao != 0) {
                    int targetVao = vao;
                    cleanupFailure = GlObjectDeleteGuard.restoreStep(cleanupFailure,
                            () -> GL30.glDeleteVertexArrays(targetVao));
                }
                if (vbo != 0) {
                    int targetVbo = vbo;
                    cleanupFailure = GlObjectDeleteGuard.restoreStep(cleanupFailure,
                            () -> GL15.glDeleteBuffers(targetVbo));
                }
                if (indexVbo != 0) {
                    int targetIndexVbo = indexVbo;
                    cleanupFailure = GlObjectDeleteGuard.restoreStep(cleanupFailure,
                            () -> GL15.glDeleteBuffers(targetIndexVbo));
                }
                if (instanceVbo != 0) {
                    int targetInstanceVbo = instanceVbo;
                    cleanupFailure = GlObjectDeleteGuard.restoreStep(cleanupFailure,
                            () -> GL15.glDeleteBuffers(targetInstanceVbo));
                }
                if (cleanupFailure != null) {
                    exception.addSuppressed(cleanupFailure);
                    HbmNtm.LOGGER.error("Legacy OBJ instanced mesh upload cleanup failed", cleanupFailure);
                }
                throw exception;
            } finally {
                if (!geometryTransferred) {
                    geometry.close();
                }
                GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, previousArrayBuffer);
                HbmGlVaoSafety.bindVertexArray(previousVao);
            }
        }

        private IndexedInstancedGeometry buildInstancedGeometry(GpuMeshKind kind, VertexFormat.Mode sourceMode,
                List<PreparedVertex> vertices, boolean smoothing, TextureAtlasSprite sprite,
                InstancedMeshBounds bounds) {
            int vertexCount = sourceMode == VertexFormat.Mode.QUADS ? vertices.size() / 4 * 4 : vertices.size();
            ByteBuffer corners = MemoryUtil.memAlloc(Math.multiplyExact(Math.max(1, vertexCount),
                    INSTANCED_VERTEX_STRIDE_BYTES)).order(ByteOrder.nativeOrder());
            try {
                for (int i = 0; i < vertexCount; i++) {
                    putInstancedVertex(corners, vertices.get(i), smoothing, kind, sprite, bounds);
                }
                corners.flip();
                return IndexedInstancedGeometry.compact(corners, sourceMode == VertexFormat.Mode.QUADS);
            } finally {
                MemoryUtil.memFree((Buffer) corners);
            }
        }

        private void putInstancedVertex(ByteBuffer bytes, PreparedVertex vertex, boolean smoothing,
                GpuMeshKind kind, TextureAtlasSprite sprite,
                InstancedMeshBounds bounds) {
            Vector3f position = vertex.position();
            Vector3f normal = smoothing ? vertex.smoothNormal() : vertex.faceNormal();
            bytes.putFloat(position.x()).putFloat(position.y()).putFloat(position.z());
            bytes.putFloat(normal.x()).putFloat(normal.y()).putFloat(normal.z());
            UV uv = vertex.uv();
            if (kind == GpuMeshKind.UNTEXTURED) {
                bytes.putFloat(0.0F).putFloat(0.0F);
            } else if (kind == GpuMeshKind.SPRITE && sprite != null) {
                bytes.putFloat(sprite.getU(uv.u() * 16.0D));
                bytes.putFloat(sprite.getV(uv.v() * 16.0D));
            } else {
                bytes.putFloat(uv.u()).putFloat(uv.v());
            }
            bytes.putFloat(bounds.weightX(position.x()));
            bytes.putFloat(bounds.weightY(position.y()));
            bytes.putFloat(bounds.weightZ(position.z()));
        }

        private GpuMesh meshFor(PreparedBatch batch, VertexFormat.Mode drawMode, int packedLight, int packedOverlay,
                int red, int green, int blue, int alpha, boolean smoothing, UvTransform uvTransform,
                List<PreparedVertex> vertices) {
            return meshFor(batch, drawMode, packedLight, packedOverlay, red, green, blue, alpha,
                    smoothing, uvTransform, vertices, null);
        }

        private GpuMesh meshFor(PreparedBatch batch, VertexFormat.Mode drawMode, int packedLight, int packedOverlay,
                int red, int green, int blue, int alpha, boolean smoothing, UvTransform uvTransform,
                List<PreparedVertex> vertices, RigidBatch rigid) {
            // Selection batches are evictable.  An identity hash does not retain the batch and may be reused for a
            // different selection later, which would make this cache return an unrelated VBO with valid-looking
            // counts.  Keep the ordinary GPU path on the same stable geometry identity used by instancing/MDI.
            // A resource pack may replace the rigid shader with one using gl_VertexID.
            // Never reuse an indexed draw for a program that observes corner IDs.
            boolean indexRigid = rigid != null && HbmIrisExtendedShaderAccess.supportsIndexedQuadVertexReuse(
                    HbmOptimizedRenderShaders.rigidItemShader());
            GpuMeshKey key = new GpuMeshKey(indexRigid ? GpuMeshKind.INDEXED_RIGID : GpuMeshKind.TEXTURED,
                    batch.stableKey(), batch.geometryKey(), null, vertices.size(), drawMode,
                    packedLight, packedOverlay, red, green, blue, alpha, uvTransform, smoothing);
            if (failedKeys.contains(key)) {
                throw new IllegalStateException("GPU mesh upload previously failed for " + key);
            }
            synchronized (meshes) {
                GpuMesh existing = meshes.get(key);
                if (existing != null) {
                    return existing;
                }
                gpuUploadAttempts.incrementAndGet();
                try {
                    GpuMesh created = rigid == null
                            ? uploadMesh(drawMode, packedLight, packedOverlay, red, green, blue, alpha,
                                    smoothing, uvTransform, vertices)
                            : uploadRigidItem(rigid, indexRigid);
                    meshes.put(key, created);
                    gpuBufferBytes.addAndGet(created.byteSize());
                    return created;
                } catch (RuntimeException exception) {
                    if (!isGpuMeshTransientUploadFailure(exception)) {
                        failedKeys.add(key);
                    }
                    gpuUploadFailures.incrementAndGet();
                    throw exception;
                }
            }
        }

        private GpuMesh meshForAtlasSprite(PreparedBatch batch, VertexFormat.Mode drawMode, TextureAtlasSprite sprite,
                int packedLight, int packedOverlay, int red, int green, int blue, int alpha,
                UvTransform uvTransform, List<PreparedVertex> vertices) {
            GpuMeshKey key = new GpuMeshKey(GpuMeshKind.SPRITE, batch.stableKey(), batch.geometryKey(), sprite,
                    vertices.size(), drawMode, packedLight, packedOverlay, red, green, blue, alpha,
                    uvTransform, false);
            if (failedKeys.contains(key)) {
                throw new IllegalStateException("GPU sprite mesh upload previously failed for " + key);
            }
            synchronized (meshes) {
                GpuMesh existing = meshes.get(key);
                if (existing != null) {
                    return existing;
                }
                gpuUploadAttempts.incrementAndGet();
                try {
                    GpuMesh created = uploadMeshWithSprite(drawMode, sprite, packedLight, packedOverlay,
                            red, green, blue, alpha, uvTransform, vertices);
                    meshes.put(key, created);
                    gpuBufferBytes.addAndGet(created.byteSize());
                    return created;
                } catch (RuntimeException exception) {
                    if (!isGpuMeshTransientUploadFailure(exception)) {
                        failedKeys.add(key);
                    }
                    gpuUploadFailures.incrementAndGet();
                    throw exception;
                }
            }
        }

        private GpuMesh meshForUntextured(PreparedBatch batch, VertexFormat.Mode drawMode, int red, int green,
                int blue, int alpha, List<PreparedVertex> vertices) {
            GpuMeshKey key = new GpuMeshKey(GpuMeshKind.UNTEXTURED, batch.stableKey(), batch.geometryKey(), null,
                    vertices.size(), drawMode, 0, 0, red, green, blue, alpha, UvTransform.DEFAULT, false);
            if (failedKeys.contains(key)) {
                throw new IllegalStateException("GPU untextured mesh upload previously failed for " + key);
            }
            synchronized (meshes) {
                GpuMesh existing = meshes.get(key);
                if (existing != null) {
                    return existing;
                }
                gpuUploadAttempts.incrementAndGet();
                try {
                    GpuMesh created = uploadMeshUntextured(drawMode, red, green, blue, alpha, vertices);
                    meshes.put(key, created);
                    gpuBufferBytes.addAndGet(created.byteSize());
                    return created;
                } catch (RuntimeException exception) {
                    if (!isGpuMeshTransientUploadFailure(exception)) {
                        failedKeys.add(key);
                    }
                    gpuUploadFailures.incrementAndGet();
                    throw exception;
                }
            }
        }

        private GpuMesh uploadTransientTexturedMesh(VertexFormat.Mode drawMode, int packedLight, int packedOverlay,
                int red, int green, int blue, int alpha, boolean smoothing, UvTransform uvTransform,
                List<PreparedVertex> vertices) {
            gpuUploadAttempts.incrementAndGet();
            try {
                return uploadMesh(drawMode, packedLight, packedOverlay, red, green, blue, alpha, smoothing,
                        uvTransform, vertices);
            } catch (RuntimeException exception) {
                gpuUploadFailures.incrementAndGet();
                throw exception;
            }
        }

        private GpuMesh uploadTransientSpriteMesh(VertexFormat.Mode drawMode, TextureAtlasSprite sprite,
                int packedLight, int packedOverlay, int red, int green, int blue, int alpha,
                UvTransform uvTransform, List<PreparedVertex> vertices) {
            gpuUploadAttempts.incrementAndGet();
            try {
                return uploadMeshWithSprite(drawMode, sprite, packedLight, packedOverlay, red, green, blue,
                        alpha, uvTransform, vertices);
            } catch (RuntimeException exception) {
                gpuUploadFailures.incrementAndGet();
                throw exception;
            }
        }

        private GpuMesh uploadTransientUntexturedMesh(VertexFormat.Mode drawMode, int red, int green,
                int blue, int alpha, List<PreparedVertex> vertices) {
            gpuUploadAttempts.incrementAndGet();
            try {
                return uploadMeshUntextured(drawMode, red, green, blue, alpha, vertices);
            } catch (RuntimeException exception) {
                gpuUploadFailures.incrementAndGet();
                throw exception;
            }
        }

        private GpuMesh uploadTransientUntexturedVertexColorMesh(UntexturedVertexColorTransientQuad quad) {
            gpuUploadAttempts.incrementAndGet();
            try {
                if (!canAttemptGpuMeshUpload()) {
                    throw new GpuMeshTemporarilyUnavailableException(
                            "GPU mesh upload unavailable in the current render context");
                }
                BufferBuilder builder = gpuUploadBuilderFor(256);
                builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
                emitUntexturedVertexColorIdentity(builder, quad.v0());
                emitUntexturedVertexColorIdentity(builder, quad.v1());
                emitUntexturedVertexColorIdentity(builder, quad.v2());
                emitUntexturedVertexColorIdentity(builder, quad.v3());
                BufferBuilder.RenderedBuffer renderedBuffer = builder.end();
                return uploadVertexBuffer(renderedBuffer, 64L, "transient untextured vertex-color quad mesh");
            } catch (RuntimeException exception) {
                gpuUploadFailures.incrementAndGet();
                throw exception;
            }
        }

        private GpuMesh uploadTransientUntexturedVertexColorMesh(UntexturedVertexColorTransientTriangle triangle) {
            gpuUploadAttempts.incrementAndGet();
            try {
                if (!canAttemptGpuMeshUpload()) {
                    throw new GpuMeshTemporarilyUnavailableException(
                            "GPU mesh upload unavailable in the current render context");
                }
                BufferBuilder builder = gpuUploadBuilderFor(256);
                builder.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
                emitUntexturedVertexColorIdentity(builder, triangle.v0());
                emitUntexturedVertexColorIdentity(builder, triangle.v1());
                emitUntexturedVertexColorIdentity(builder, triangle.v2());
                BufferBuilder.RenderedBuffer renderedBuffer = builder.end();
                return uploadVertexBuffer(renderedBuffer, 48L, "transient untextured vertex-color triangle mesh");
            } catch (RuntimeException exception) {
                gpuUploadFailures.incrementAndGet();
                throw exception;
            }
        }

        private GpuMesh uploadTransientUntexturedVertexColorMesh(
                List<UntexturedVertexColorTransientTriangle> triangles) {
            gpuUploadAttempts.incrementAndGet();
            try {
                if (!canAttemptGpuMeshUpload()) {
                    throw new GpuMeshTemporarilyUnavailableException(
                            "GPU mesh upload unavailable in the current render context");
                }
                BufferBuilder builder = gpuUploadBuilderFor(Math.max(256, triangles.size() * 48));
                builder.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
                for (UntexturedVertexColorTransientTriangle triangle : triangles) {
                    emitUntexturedVertexColorIdentity(builder, triangle.v0());
                    emitUntexturedVertexColorIdentity(builder, triangle.v1());
                    emitUntexturedVertexColorIdentity(builder, triangle.v2());
                }
                BufferBuilder.RenderedBuffer renderedBuffer = builder.end();
                return uploadVertexBuffer(renderedBuffer, triangles.size() * 48L,
                        "transient untextured vertex-color triangle batch mesh");
            } catch (RuntimeException exception) {
                gpuUploadFailures.incrementAndGet();
                throw exception;
            }
        }

        private GpuMesh uploadTransientUntexturedLineMesh(List<UntexturedLineTransient> lines) {
            gpuUploadAttempts.incrementAndGet();
            try {
                if (!canAttemptGpuMeshUpload()) {
                    throw new GpuMeshTemporarilyUnavailableException(
                            "GPU mesh upload unavailable in the current render context");
                }
                BufferBuilder builder = gpuUploadBuilderFor(Math.max(256, lines.size() * 48));
                builder.begin(VertexFormat.Mode.LINES, DefaultVertexFormat.POSITION_COLOR_NORMAL);
                for (UntexturedLineTransient line : lines) {
                    emitLineVertexIdentity(builder, line.x0(), line.y0(), line.z0(), line.color(), line.alpha(),
                            line.normalX(), line.normalY(), line.normalZ());
                    emitLineVertexIdentity(builder, line.x1(), line.y1(), line.z1(), line.color(), line.alpha(),
                            line.normalX(), line.normalY(), line.normalZ());
                }
                BufferBuilder.RenderedBuffer renderedBuffer = builder.end();
                return uploadVertexBuffer(renderedBuffer, Math.max(0L, (long) lines.size() * 48L),
                        "transient line mesh");
            } catch (RuntimeException exception) {
                gpuUploadFailures.incrementAndGet();
                throw exception;
            }
        }

        private static void emitLineVertexIdentity(VertexConsumer consumer, double x, double y, double z,
                int color, int alpha, float normalX, float normalY, float normalZ) {
            consumer.vertex((float) x, (float) y, (float) z)
                    .color(color >> 16 & 255, color >> 8 & 255, color & 255, clampColor(alpha))
                    .normal(normalX, normalY, normalZ)
                    .endVertex();
        }

        private GpuMesh uploadRigidItem(RigidBatch rigid, boolean indexed) {
            if (!canAttemptGpuMeshUpload()) throw new GpuMeshTemporarilyUnavailableException("No item GL context");
            int stride = DefaultVertexFormat.NEW_ENTITY.getVertexSize();
            int bytes = Math.multiplyExact(rigid.batch.vertexCount(), stride);
            // BufferBuilder(1.20.1) allocates six bytes per constructor unit.
            BufferBuilder builder = gpuUploadBuilderFor((bytes + stride) / 6);
            builder.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.NEW_ENTITY);
            for (int i = 0; i < rigid.groups.size(); i++) {
                // UV1.x stores the joint. The real light and overlay are uniforms, so moving
                // between light levels never invalidates a weapon's geometry.
                // Bulk packing also zeroes NEW_ENTITY's padding before exact comparison.
                emitPreparedVerticesBulk(rigid.groups.get(i).triangleVertices(), builder, IDENTITY_POSITION,
                        IDENTITY_NORMAL, 0, i, 255, 255, 255, 255, false, true, UvTransform.DEFAULT);
            }
            return uploadVertexBuffer(builder.end(), bytes, "rigid item", indexed, builder);
        }

        private GpuMesh uploadMesh(VertexFormat.Mode drawMode, int packedLight, int packedOverlay, int red, int green,
                int blue, int alpha, boolean smoothing, UvTransform uvTransform, List<PreparedVertex> vertices) {
            if (!canAttemptGpuMeshUpload()) {
                throw new GpuMeshTemporarilyUnavailableException(
                        "GPU mesh upload unavailable in the current render context");
            }
            BufferBuilder builder = gpuUploadBuilderFor(Math.max(256, vertices.size() * 40));
            builder.begin(drawMode, DefaultVertexFormat.NEW_ENTITY);
            emitPreparedVertices(vertices, builder, IDENTITY_POSITION, IDENTITY_NORMAL, packedLight, packedOverlay,
                    red, green, blue, alpha, false, smoothing, uvTransform);
            BufferBuilder.RenderedBuffer renderedBuffer = builder.end();
            return uploadVertexBuffer(renderedBuffer, Math.max(0L, (long) vertices.size() * 40L),
                    "cached textured mesh");
        }

        private GpuMesh uploadMeshWithSprite(VertexFormat.Mode drawMode, TextureAtlasSprite sprite, int packedLight,
                int packedOverlay, int red, int green, int blue, int alpha, UvTransform uvTransform,
                List<PreparedVertex> vertices) {
            if (!canAttemptGpuMeshUpload()) {
                throw new GpuMeshTemporarilyUnavailableException(
                        "GPU mesh upload unavailable in the current render context");
            }
            BufferBuilder builder = gpuUploadBuilderFor(Math.max(256, vertices.size() * 40));
            builder.begin(drawMode, DefaultVertexFormat.NEW_ENTITY);
            emitPreparedVerticesWithSprite(vertices, sprite, builder, IDENTITY_POSITION, IDENTITY_NORMAL,
                    packedLight, packedOverlay, red, green, blue, alpha, false, false, uvTransform);
            BufferBuilder.RenderedBuffer renderedBuffer = builder.end();
            return uploadVertexBuffer(renderedBuffer, Math.max(0L, (long) vertices.size() * 40L),
                    "cached sprite mesh");
        }

        private GpuMesh uploadMeshUntextured(VertexFormat.Mode drawMode, int red, int green, int blue, int alpha,
                List<PreparedVertex> vertices) {
            if (!canAttemptGpuMeshUpload()) {
                throw new GpuMeshTemporarilyUnavailableException(
                        "GPU mesh upload unavailable in the current render context");
            }
            BufferBuilder builder = gpuUploadBuilderFor(Math.max(256, vertices.size() * 16));
            builder.begin(drawMode, DefaultVertexFormat.POSITION_COLOR);
            emitPreparedVerticesUntextured(vertices, builder, IDENTITY_POSITION, red, green, blue, alpha);
            BufferBuilder.RenderedBuffer renderedBuffer = builder.end();
            return uploadVertexBuffer(renderedBuffer, Math.max(0L, (long) vertices.size() * 16L),
                    "cached untextured mesh");
        }

        private static GpuMesh uploadVertexBuffer(BufferBuilder.RenderedBuffer renderedBuffer, long byteSize, String context) {
            return uploadVertexBuffer(renderedBuffer, byteSize, context, false);
        }

        private static GpuMesh uploadVertexBuffer(BufferBuilder.RenderedBuffer renderedBuffer, long byteSize,
                String context, boolean indexCorners) {
            return uploadVertexBuffer(renderedBuffer, byteSize, context, indexCorners, null);
        }

        private static GpuMesh uploadVertexBuffer(BufferBuilder.RenderedBuffer renderedBuffer, long byteSize,
                String context, boolean indexCorners, BufferBuilder rigidBuilder) {
            GlObjectDeleteGuard guard = GlObjectDeleteGuard.snapshot();
            VertexBuffer vertexBuffer = null;
            boolean renderedBufferHandedOff = false;
            boolean meshCreated = false;
            Throwable uploadFailure = null;
            try {
                vertexBuffer = indexCorners ? new IndexedItemVertexBuffer() : new VertexBuffer(VertexBuffer.Usage.STATIC);
                vertexBuffer.bind();
                // VertexBuffer.upload releases RenderedBuffer in its own finally block on 1.20.1.
                renderedBufferHandedOff = true;
                if (vertexBuffer instanceof IndexedItemVertexBuffer item) item.uploadIndexed(renderedBuffer, rigidBuilder);
                else vertexBuffer.upload(renderedBuffer);
                int arrayObjectId = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
                int vertexBufferId = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
                int indexBufferId = vertexBuffer instanceof IndexedItemVertexBuffer item ? item.itemIndexBufferId : 0;
                long uploadedBytes = vertexBuffer instanceof IndexedItemVertexBuffer item ? item.uploadedByteSize : byteSize;
                GpuMesh mesh = new GpuMesh(vertexBuffer, uploadedBytes, arrayObjectId, vertexBufferId, indexBufferId,
                        new AtomicBoolean());
                meshCreated = true;
                return mesh;
            } catch (RuntimeException | Error throwable) {
                uploadFailure = throwable;
                throw throwable;
            } finally {
                Throwable cleanupFailure = null;
                cleanupFailure = GlObjectDeleteGuard.restoreStep(cleanupFailure, VertexBuffer::unbind);
                if (!renderedBufferHandedOff) {
                    cleanupFailure = GlObjectDeleteGuard.restoreStep(cleanupFailure, renderedBuffer::release);
                }
                if (!meshCreated && vertexBuffer != null) {
                    cleanupFailure = GlObjectDeleteGuard.restoreStep(cleanupFailure, vertexBuffer::close);
                }
                guard.restoreAfterDeleting(0);
                if (cleanupFailure != null) {
                    if (uploadFailure != null) {
                        uploadFailure.addSuppressed(cleanupFailure);
                        HbmNtm.LOGGER.error("Legacy OBJ {} upload cleanup failed", context, cleanupFailure);
                    } else {
                        HbmNtm.LOGGER.error("Legacy OBJ {} upload state cleanup failed", context, cleanupFailure);
                    }
                }
            }
        }

        private boolean drawRigidItem(RigidBatch rigid, PoseStack pose, int light, int overlay) {
            try {
                ShaderInstance shader = HbmOptimizedRenderShaders.rigidItemShader();
                GpuMesh mesh = meshFor(rigid.batch, VertexFormat.Mode.TRIANGLES, 0, 0, 255, 255, 255, 255,
                        true, UvTransform.DEFAULT, rigid.batch.triangleVertices(), rigid);
                shader.safeGetUniform("Joints").set(rigid.palette);
                shader.safeGetUniform("ItemPose").set(pose.last().pose());
                shader.safeGetUniform("ItemNormal").set(pose.last().normal());
                shader.safeGetUniform("ItemLight").set(light & 65535, light >>> 16, overlay & 65535, overlay >>> 16);
                drawMesh(mesh, LegacyTexturedRenderMode.CUTOUT_NO_CULL.renderType(rigid.texture,
                        VertexFormat.Mode.TRIANGLES), RenderSystem.getModelViewMatrix(), shader);
                return true;
            } catch (RuntimeException error) {
                HbmNtm.LOGGER.warn("Falling back to buffered OBJ groups for {}", rigid.texture, error);
                return false;
            }
        }

        private void drawMesh(GpuMesh mesh, RenderType renderType, PoseStack poseStack) {
            drawMesh(mesh, renderType, poseStack.last().pose(), null);
        }

        private void drawMesh(GpuMesh mesh, RenderType renderType, Matrix4f view, ShaderInstance override) {
            OptimizedDrawStateGuard stateGuard = OptimizedDrawStateGuard.snapshot(this, false);
            boolean renderStateSet = false;
            try {
                renderType.setupRenderState();
                renderStateSet = true;
                HbmRenderFrameLight.ensureLightTextureUpdated();
                ShaderInstance shader = override == null ? RenderSystem.getShader() : override;
                if (shader == null) {
                    throw new IllegalStateException("No shader bound for legacy OBJ GPU mesh");
                }
                mesh.vertexBuffer().bind();
                mesh.vertexBuffer().drawWithShader(view, RenderSystem.getProjectionMatrix(), shader);
            } finally {
                try {
                    VertexBuffer.unbind();
                } finally {
                    if (renderStateSet) {
                        renderType.clearRenderState();
                    }
                    stateGuard.close();
                }
            }
            gpuDrawCalls++;
            currentFrameGpuDrawCalls++;
        }

        private boolean drawIrisCompanionBatch(PreparedBatch batch, ResourceLocation textureLocation,
                PoseStack poseStack, int packedLight, int packedOverlay, int red, int green, int blue, int alpha,
                boolean smoothing, LegacyTexturedRenderMode renderMode, UvTransform uvTransform,
                boolean shadowPass) {
            return drawIrisCompanionBatch(batch, null, textureLocation, poseStack, packedLight, packedOverlay,
                    red, green, blue, alpha, smoothing, renderMode, uvTransform, shadowPass, GpuMeshKind.TEXTURED);
        }

        private boolean drawIrisCompanionBatch(PreparedBatch batch, TextureAtlasSprite sprite,
                ResourceLocation textureLocation, PoseStack poseStack, int packedLight, int packedOverlay,
                int red, int green, int blue, int alpha, boolean smoothing, LegacyTexturedRenderMode renderMode,
                UvTransform uvTransform, boolean shadowPass) {
            GpuMeshKind kind = sprite == null ? GpuMeshKind.TEXTURED : GpuMeshKind.SPRITE;
            return drawIrisCompanionBatch(batch, sprite, textureLocation, poseStack, packedLight, packedOverlay,
                    red, green, blue, alpha, smoothing, renderMode, uvTransform, shadowPass, kind);
        }

        private boolean drawIrisCompanionBatch(PreparedBatch batch, TextureAtlasSprite sprite,
                ResourceLocation textureLocation, PoseStack poseStack, int packedLight, int packedOverlay,
                int red, int green, int blue, int alpha, boolean smoothing, LegacyTexturedRenderMode renderMode,
                UvTransform uvTransform, boolean shadowPass, GpuMeshKind kind) {
            clearIrisCompanionFallback();
            float fadeAlpha = HbmRenderFrameCulling.currentStaticModelFade();
            if (fadeAlpha < 0.0F) {
                return true;
            }
            LegacyTexturedRenderMode effectiveRenderMode = fadeRenderMode(renderMode, fadeAlpha < 0.999F);
            ShaderInstance shader = kind == GpuMeshKind.UNTEXTURED
                    ? (shadowPass ? HbmIrisExtendedShaderAccess.getUntexturedShadowShader(false)
                            : HbmIrisExtendedShaderAccess.getUntexturedMainShader(false))
                    : HbmIrisExtendedShaderAccess.getBlockEntityShader(shadowPass,
                            effectiveRenderMode.translucent());
            if (shader == null) {
                recordIrisCompanionFallback(RenderBackendFallbackReason.IRIS_SHADER_UNAVAILABLE, batch.vertexCount(),
                        fallbackDetail("iris-single-shader", RenderBackendFallbackReason.IRIS_SHADER_UNAVAILABLE,
                                batch, textureLocation, effectiveRenderMode, 1));
                return false;
            }
            boolean drew = false;
            irisEligibleBatches++;
            currentFrameIrisEligibleBatches++;
            if (!batch.quadVertices().isEmpty()) {
                IrisCompanionMesh mesh = irisCompanionMeshFor(batch, VertexFormat.Mode.QUADS, kind, sprite,
                        packedLight, packedOverlay, red, green, blue, alpha, smoothing, uvTransform,
                        batch.quadVertices());
                drawIrisCompanionMesh(mesh, textureLocation, effectiveRenderMode, poseStack, packedLight,
                        packedOverlay, red, green, blue, alpha, shader, shadowPass, fadeAlpha);
                drew = true;
            }
            if (!batch.triangleVertices().isEmpty()) {
                IrisCompanionMesh mesh = irisCompanionMeshFor(batch, VertexFormat.Mode.TRIANGLES, kind, sprite,
                        packedLight, packedOverlay, red, green, blue, alpha, smoothing, uvTransform,
                        batch.triangleVertices());
                drawIrisCompanionMesh(mesh, textureLocation, effectiveRenderMode, poseStack, packedLight,
                        packedOverlay, red, green, blue, alpha, shader, shadowPass, fadeAlpha);
                drew = true;
            }
            if (drew) {
                clearIrisCompanionFallback();
            }
            return drew;
        }

        private boolean drawIrisTransientCompanionBatch(PreparedBatch batch, TextureAtlasSprite sprite,
                ResourceLocation textureLocation, PoseStack poseStack, int packedLight, int packedOverlay,
                int red, int green, int blue, int alpha, boolean smoothing, LegacyTexturedRenderMode renderMode,
                UvTransform uvTransform, GpuMeshKind kind) {
            clearIrisCompanionFallback();
            float fadeAlpha = HbmRenderFrameCulling.currentStaticModelFade();
            if (fadeAlpha < 0.0F) {
                return true;
            }
            LegacyTexturedRenderMode effectiveRenderMode = fadeRenderMode(renderMode, fadeAlpha < 0.999F);
            boolean shadowPass = HbmShaderCompatibilityDetector.isRenderingShadowPass();
            ShaderInstance shader = kind == GpuMeshKind.UNTEXTURED
                    ? (shadowPass ? HbmIrisExtendedShaderAccess.getUntexturedShadowShader(false)
                            : HbmIrisExtendedShaderAccess.getUntexturedMainShader(false))
                    : HbmIrisExtendedShaderAccess.getBlockEntityShader(shadowPass,
                            effectiveRenderMode.translucent());
            if (shader == null) {
                recordIrisCompanionFallback(RenderBackendFallbackReason.IRIS_SHADER_UNAVAILABLE, batch.vertexCount(),
                        fallbackDetail("iris-transient-shader", RenderBackendFallbackReason.IRIS_SHADER_UNAVAILABLE,
                                batch, textureLocation, effectiveRenderMode, 1));
                return false;
            }
            boolean drew = false;
            irisEligibleBatches++;
            currentFrameIrisEligibleBatches++;
            if (!batch.quadVertices().isEmpty()) {
                drawIrisTransientCompanionPart(batch, VertexFormat.Mode.QUADS, kind, sprite, textureLocation,
                        poseStack, packedLight, packedOverlay, red, green, blue, alpha, smoothing, renderMode,
                        uvTransform, shader, shadowPass, fadeAlpha, batch.quadVertices());
                drew = true;
            }
            if (!batch.triangleVertices().isEmpty()) {
                drawIrisTransientCompanionPart(batch, VertexFormat.Mode.TRIANGLES, kind, sprite, textureLocation,
                        poseStack, packedLight, packedOverlay, red, green, blue, alpha, smoothing, renderMode,
                        uvTransform, shader, shadowPass, fadeAlpha, batch.triangleVertices());
                drew = true;
            }
            if (drew) {
                clearIrisCompanionFallback();
            }
            return drew;
        }

        private boolean drawIrisTransientLineCompanion(List<UntexturedLineTransient> lines,
                PoseStack poseStack, LegacyTexturedRenderMode renderMode, float lineWidth) {
            clearIrisCompanionFallback();
            boolean shadowPass = HbmShaderCompatibilityDetector.isRenderingShadowPass();
            ShaderInstance shader = shadowPass
                    ? HbmIrisExtendedShaderAccess.getUntexturedShadowShader(true)
                    : HbmIrisExtendedShaderAccess.getUntexturedMainShader(true);
            if (shader == null) {
                recordIrisCompanionFallback(RenderBackendFallbackReason.IRIS_SHADER_UNAVAILABLE, lines.size() * 2,
                        "iris-transient-lines: shader unavailable");
                return false;
            }
            IrisCompanionMesh mesh;
            irisEligibleBatches++;
            currentFrameIrisEligibleBatches++;
            try {
                mesh = uploadIrisTransientLineCompanionMesh(lines);
            } catch (RuntimeException exception) {
                irisUploadFailures.incrementAndGet();
                throw exception;
            }
            try {
                drawIrisCompanionMesh(mesh, irisUntexturedWhiteTexture(), renderMode, poseStack,
                        LightTexture.FULL_BRIGHT, 0, 255, 255, 255, 255, shader, shadowPass);
                clearIrisCompanionFallback();
                return true;
            } finally {
                safeClose(mesh, "transient Iris LINE companion mesh");
            }
        }

        private boolean drawIrisTransientVertexColorCompanion(UntexturedVertexColorTransientQuad quad,
                PoseStack poseStack, LegacyTexturedRenderMode renderMode) {
            return drawIrisTransientVertexColorCompanion(List.of(
                    quad.v0(), quad.v1(), quad.v2(), quad.v2(), quad.v3(), quad.v0()),
                    poseStack, renderMode, "quad");
        }

        private boolean drawIrisTransientVertexColorCompanion(UntexturedVertexColorTransientTriangle triangle,
                PoseStack poseStack, LegacyTexturedRenderMode renderMode) {
            return drawIrisTransientVertexColorCompanion(List.of(triangle.v0(), triangle.v1(), triangle.v2()),
                    poseStack, renderMode, "triangle");
        }

        private boolean drawIrisTransientVertexColorTriangleBatchCompanion(
                List<UntexturedVertexColorTransientTriangle> triangles,
                PoseStack poseStack, LegacyTexturedRenderMode renderMode) {
            List<UntexturedVertexColor> vertices = new ArrayList<>(triangles.size() * 3);
            for (UntexturedVertexColorTransientTriangle triangle : triangles) {
                vertices.add(triangle.v0());
                vertices.add(triangle.v1());
                vertices.add(triangle.v2());
            }
            return drawIrisTransientVertexColorCompanion(vertices, poseStack, renderMode, "triangle-batch");
        }

        private boolean drawIrisTransientVertexColorCompanion(List<UntexturedVertexColor> vertices,
                PoseStack poseStack, LegacyTexturedRenderMode renderMode, String detail) {
            clearIrisCompanionFallback();
            boolean shadowPass = HbmShaderCompatibilityDetector.isRenderingShadowPass();
            ShaderInstance shader = shadowPass
                    ? HbmIrisExtendedShaderAccess.getUntexturedShadowShader(false)
                    : HbmIrisExtendedShaderAccess.getUntexturedMainShader(false);
            if (shader == null) {
                recordIrisCompanionFallback(RenderBackendFallbackReason.IRIS_SHADER_UNAVAILABLE, vertices.size(),
                        "iris-transient-vertex-color-" + detail + ": shader unavailable");
                return false;
            }
            IrisCompanionMesh mesh;
            irisEligibleBatches++;
            currentFrameIrisEligibleBatches++;
            try {
                mesh = uploadIrisTransientVertexColorCompanionMesh(vertices, detail);
            } catch (RuntimeException exception) {
                irisUploadFailures.incrementAndGet();
                throw exception;
            }
            try {
                drawIrisCompanionMesh(mesh, irisUntexturedWhiteTexture(), renderMode, poseStack,
                        LightTexture.FULL_BRIGHT, 0, 255, 255, 255, 255, shader, shadowPass);
                clearIrisCompanionFallback();
                return true;
            } finally {
                safeClose(mesh, "transient Iris vertex-color companion mesh");
            }
        }

        private void drawIrisTransientCompanionPart(PreparedBatch batch, VertexFormat.Mode sourceMode,
                GpuMeshKind kind, TextureAtlasSprite sprite, ResourceLocation textureLocation, PoseStack poseStack,
                int packedLight, int packedOverlay, int red, int green, int blue, int alpha, boolean smoothing,
                LegacyTexturedRenderMode renderMode, UvTransform uvTransform, ShaderInstance shader,
                boolean shadowPass, float fadeAlpha, List<PreparedVertex> vertices) {
            LegacyTexturedRenderMode effectiveRenderMode = fadeRenderMode(renderMode, fadeAlpha < 0.999F);
            IrisCompanionMeshKey key = new IrisCompanionMeshKey(kind, "transient:" + batch.stableKey(),
                    batch.geometryKey(), sprite, vertices.size(), sourceMode, smoothing, uvTransform);
            irisUploadAttempts.incrementAndGet();
            IrisCompanionMesh mesh;
            try {
                if (!canAttemptIrisCompanionUpload()) {
                    throw new IrisCompanionTemporarilyUnavailableException(
                            "Iris companion upload unavailable in the current render context");
                }
                mesh = uploadIrisCompanionMesh(key, sourceMode, packedLight, packedOverlay, red, green, blue, alpha,
                        smoothing, vertices);
            } catch (RuntimeException exception) {
                irisUploadFailures.incrementAndGet();
                throw exception;
            }
            try {
                drawIrisCompanionMesh(mesh, textureLocation, effectiveRenderMode, poseStack, packedLight,
                        packedOverlay, red, green, blue, alpha, shader, shadowPass, fadeAlpha);
            } finally {
                releaseIrisDynamicMesh(mesh);
            }
        }

        private IrisCompanionMesh irisCompanionMeshFor(PreparedBatch batch, VertexFormat.Mode sourceMode,
                GpuMeshKind kind, TextureAtlasSprite sprite, int packedLight, int packedOverlay, int red, int green,
                int blue, int alpha, boolean smoothing, UvTransform uvTransform, List<PreparedVertex> vertices) {
            IrisCompanionMeshKey key = new IrisCompanionMeshKey(kind, batch.stableKey(), batch.geometryKey(), sprite,
                    vertices.size(), sourceMode, smoothing, uvTransform);
            return irisCompanionMeshFor(key, sourceMode, packedLight, packedOverlay, red, green, blue, alpha,
                    smoothing, vertices);
        }

        private IrisCompanionMesh irisCompanionMeshFor(IrisCompanionQueueKey queueKey,
                IrisCompanionQueuedInstance instance, List<PreparedVertex> vertices) {
            IrisCompanionMeshKey key = new IrisCompanionMeshKey(queueKey.kind(), queueKey.stablePartKey(),
                    queueKey.geometryKey(), queueKey.sprite(), queueKey.sourceVertices(), queueKey.sourceMode(),
                    queueKey.smoothing(), queueKey.uvTransform());
            if (!queueKey.uvTransform().gpuMeshCacheable()) {
                irisUploadAttempts.incrementAndGet();
                try {
                    if (!canAttemptIrisCompanionUpload()) {
                        throw new IrisCompanionTemporarilyUnavailableException(
                                "Iris companion upload unavailable in the current render context");
                    }
                    IrisCompanionMesh created = uploadIrisCompanionMesh(key, queueKey.sourceMode(),
                            instance.packedLight(), instance.packedOverlay(), instance.red(), instance.green(),
                            instance.blue(), instance.alpha(), queueKey.smoothing(), vertices);
                    irisTransientFlushMeshes.add(created);
                    return created;
                } catch (RuntimeException exception) {
                    irisUploadFailures.incrementAndGet();
                    throw exception;
                }
            }
            return irisCompanionMeshFor(key, queueKey.sourceMode(), instance.packedLight(), instance.packedOverlay(),
                    instance.red(), instance.green(), instance.blue(), instance.alpha(), queueKey.smoothing(),
                    vertices);
        }

        private IrisCompanionMesh irisCompanionMeshFor(IrisCompanionMeshKey key, VertexFormat.Mode sourceMode,
                int packedLight, int packedOverlay, int red, int green, int blue, int alpha, boolean smoothing,
                List<PreparedVertex> vertices) {
            if (failedIrisKeys.contains(key)) {
                throw new IllegalStateException("Iris companion mesh upload previously failed for " + key);
            }
            synchronized (irisMeshes) {
                IrisCompanionMesh existing = irisMeshes.get(key);
                if (existing != null) {
                    return existing;
                }
                irisUploadAttempts.incrementAndGet();
                try {
                    if (!canAttemptIrisCompanionUpload()) {
                        throw new IrisCompanionTemporarilyUnavailableException(
                                "Iris companion upload unavailable in the current render context");
                    }
                    IrisCompanionMesh created = uploadIrisCompanionMesh(key, sourceMode, packedLight, packedOverlay,
                            red, green, blue, alpha, smoothing, vertices);
                    irisMeshes.put(key, created);
                    irisMeshBytes.addAndGet(created.byteSize());
                    return created;
                } catch (RuntimeException exception) {
                    if (!isIrisCompanionTransientUploadFailure(exception)) {
                        failedIrisKeys.add(key);
                    }
                    irisUploadFailures.incrementAndGet();
                    throw exception;
                }
            }
        }

        private IrisCompanionMesh uploadIrisTransientLineCompanionMesh(List<UntexturedLineTransient> lines) {
            irisUploadAttempts.incrementAndGet();
            if (!canAttemptIrisCompanionUpload()) {
                throw new IrisCompanionTemporarilyUnavailableException(
                        "Iris companion upload unavailable in the current render context");
            }
            IrisCompanionMeshKey key = new IrisCompanionMeshKey(GpuMeshKind.UNTEXTURED,
                    "transient-lines", PreparedGeometryKey.fromLines(lines), null, lines.size() * 2,
                    VertexFormat.Mode.LINES, false, UvTransform.DEFAULT);
            BufferBuilder builder = irisUploadBuilderFor(Math.max(256, lines.size() * 112));
            builder.begin(VertexFormat.Mode.LINES, DefaultVertexFormat.NEW_ENTITY);
            for (UntexturedLineTransient line : lines) {
                emitIrisLineVertex(builder, line.x0(), line.y0(), line.z0(), line.color(), line.alpha(),
                        line.normalX(), line.normalY(), line.normalZ());
                emitIrisLineVertex(builder, line.x1(), line.y1(), line.z1(), line.color(), line.alpha(),
                        line.normalX(), line.normalY(), line.normalZ());
            }
            BufferBuilder.RenderedBuffer renderedBuffer = builder.end();
            InstancedMeshBounds bounds = InstancedMeshBounds.ofLines(lines);
            return createIrisCompanionMesh(key, renderedBuffer, bounds,
                    new float[lines.size() * 6], GL11.GL_LINES, true);
        }

        private IrisCompanionMesh uploadIrisTransientVertexColorCompanionMesh(
                List<UntexturedVertexColor> vertices, String detail) {
            irisUploadAttempts.incrementAndGet();
            if (!canAttemptIrisCompanionUpload()) {
                throw new IrisCompanionTemporarilyUnavailableException(
                        "Iris companion upload unavailable in the current render context");
            }
            if (vertices.isEmpty() || vertices.size() % 3 != 0) {
                throw new IllegalArgumentException("Vertex-color Iris companion requires complete triangles");
            }
            IrisCompanionMeshKey key = new IrisCompanionMeshKey(GpuMeshKind.UNTEXTURED,
                    "transient-vertex-color:" + detail, PreparedGeometryKey.fromVertexColors(vertices), null,
                    vertices.size(),
                    VertexFormat.Mode.TRIANGLES, false, UvTransform.DEFAULT);
            BufferBuilder builder = irisUploadBuilderFor(Math.max(256, vertices.size() * 56));
            builder.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.NEW_ENTITY);
            float[] normal = new float[3];
            for (int index = 0; index < vertices.size(); index += 3) {
                UntexturedVertexColor v0 = vertices.get(index);
                UntexturedVertexColor v1 = vertices.get(index + 1);
                UntexturedVertexColor v2 = vertices.get(index + 2);
                vertexColorTriangleNormal(v0, v1, v2, normal);
                emitIrisVertexColorVertex(builder, v0, normal);
                emitIrisVertexColorVertex(builder, v1, normal);
                emitIrisVertexColorVertex(builder, v2, normal);
            }
            BufferBuilder.RenderedBuffer renderedBuffer = builder.end();
            InstancedMeshBounds bounds = InstancedMeshBounds.ofVertexColors(vertices);
            return createIrisCompanionMesh(key, renderedBuffer, bounds,
                    new float[vertices.size() * 3], GL11.GL_TRIANGLES, true);
        }

        private static void vertexColorTriangleNormal(UntexturedVertexColor v0, UntexturedVertexColor v1,
                UntexturedVertexColor v2, float[] output) {
            double ax = v1.x() - v0.x();
            double ay = v1.y() - v0.y();
            double az = v1.z() - v0.z();
            double bx = v2.x() - v0.x();
            double by = v2.y() - v0.y();
            double bz = v2.z() - v0.z();
            double normalX = ay * bz - az * by;
            double normalY = az * bx - ax * bz;
            double normalZ = ax * by - ay * bx;
            double length = Math.sqrt(normalX * normalX + normalY * normalY + normalZ * normalZ);
            if (length <= 1.0E-6D) {
                output[0] = 0.0F;
                output[1] = 1.0F;
                output[2] = 0.0F;
                return;
            }
            output[0] = (float) (normalX / length);
            output[1] = (float) (normalY / length);
            output[2] = (float) (normalZ / length);
        }

        private static void emitIrisVertexColorVertex(VertexConsumer consumer, UntexturedVertexColor vertex,
                float[] normal) {
            consumer.vertex((float) vertex.x(), (float) vertex.y(), (float) vertex.z())
                    .color(vertex.red(), vertex.green(), vertex.blue(), vertex.alpha())
                    .uv(0.0F, 0.0F)
                    .overlayCoords(0)
                    .uv2(LightTexture.FULL_BRIGHT)
                    .normal(normal[0], normal[1], normal[2])
                    .endVertex();
        }

        private static void emitIrisLineVertex(VertexConsumer consumer, double x, double y, double z,
                int color, int alpha, float normalX, float normalY, float normalZ) {
            consumer.vertex((float) x, (float) y, (float) z)
                    .color(color >> 16 & 255, color >> 8 & 255, color & 255, clampColor(alpha))
                    .uv(0.0F, 0.0F)
                    .overlayCoords(0)
                    .uv2(LightTexture.FULL_BRIGHT)
                    .normal(normalX, normalY, normalZ)
                    .endVertex();
        }

        private IrisCompanionMesh uploadIrisCompanionMesh(IrisCompanionMeshKey key, VertexFormat.Mode sourceMode,
                int packedLight, int packedOverlay, int red, int green, int blue, int alpha, boolean smoothing,
                List<PreparedVertex> vertices) {
            List<PreparedVertex> triangleVertices = sourceMode == VertexFormat.Mode.QUADS
                    ? expandedTriangles(vertices)
                    : vertices;
            if (triangleVertices.isEmpty()) {
                throw new IllegalStateException("No vertices for Iris companion mesh");
            }
            BufferBuilder builder = irisUploadBuilderFor(Math.max(256, triangleVertices.size() * 56));
            // Iris derives quad normals, mid-UV and tangents before we expand the draw geometry.
            builder.begin(sourceMode, DefaultVertexFormat.NEW_ENTITY);
            if (key.kind() == GpuMeshKind.UNTEXTURED) {
                emitPreparedVertices(vertices, builder, IDENTITY_POSITION, IDENTITY_NORMAL,
                        LightTexture.FULL_BRIGHT, 0, 255, 255, 255, 255, false, false, UvTransform.DEFAULT);
            } else if (key.sprite() == null) {
                emitPreparedVertices(vertices, builder, IDENTITY_POSITION, IDENTITY_NORMAL, packedLight,
                        packedOverlay, red, green, blue, alpha, false, smoothing, key.uvTransform());
            } else {
                emitPreparedVerticesWithSprite(vertices, key.sprite(), builder, IDENTITY_POSITION,
                        IDENTITY_NORMAL, packedLight, packedOverlay, red, green, blue, alpha, false, false,
                        key.uvTransform());
            }
            BufferBuilder.RenderedBuffer renderedBuffer = builder.end();
            OrderedLightDomain domain = key.geometryKey.lightDomain;
            InstancedMeshBounds bounds = InstancedMeshBounds.of(domain == null ? triangleVertices : domain.vertices());
            return createIrisCompanionMesh(key, renderedBuffer, bounds,
                    buildIrisCompanionLightWeights(triangleVertices, bounds),
                    GL11.GL_TRIANGLES, false);
        }

        private IrisCompanionMesh createIrisCompanionMesh(IrisCompanionMeshKey key,
                BufferBuilder.RenderedBuffer renderedBuffer, InstancedMeshBounds bounds, float[] lightWeights,
                int glDrawMode, boolean preserveVertexColors) {
            BufferBuilder.DrawState drawState = renderedBuffer.drawState();
            VertexFormat actualFormat = drawState.format();
            ByteBuffer vertexBytes = renderedBuffer.vertexBuffer();
            ByteBuffer expandedVertexBytes = null;
            int vertexCount = drawState.vertexCount();
            int vao = 0;
            int vbo = 0;
            int quadIndexVbo = 0;
            int previousVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
            int previousArrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
            IrisCompanionMesh reused = null;
            int failedReusedVao = 0;
            int failedReusedVbo = 0;
            try {
                if (drawState.mode() == VertexFormat.Mode.QUADS) {
                    expandedVertexBytes = expandIrisQuadVertexBytes(vertexBytes, vertexCount,
                            actualFormat.getVertexSize());
                    vertexBytes = expandedVertexBytes;
                    vertexCount = Math.multiplyExact(vertexCount / 4, 6);
                }
                reused = takeIrisDynamicMesh(key, actualFormat, vertexCount, vertexBytes.remaining(),
                        glDrawMode, preserveVertexColors);
                if (reused != null) {
                    GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, reused.vboId);
                    // Replace the store so earlier GPU draws keep their original vertex bytes.
                    GL15.glBufferData(GL15.GL_ARRAY_BUFFER, vertexBytes, GL15.GL_STREAM_DRAW);
                    reused.key = key;
                    reused.lightSampleKey = irisLightSampleKey(key);
                    return reused;
                }
                vao = GL30.glGenVertexArrays();
                vbo = GL15.glGenBuffers();
                if (vao == 0 || vbo == 0) {
                    throw new IllegalStateException("Failed to allocate Iris companion GL buffers");
                }
                HbmGlVaoSafety.bindVertexArray(vao);
                GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
                GL15.glBufferData(GL15.GL_ARRAY_BUFFER, vertexBytes, GL15.GL_STATIC_DRAW);
                if (drawState.mode() == VertexFormat.Mode.QUADS && key.sourceMode() == VertexFormat.Mode.QUADS
                        && glDrawMode == GL11.GL_TRIANGLES && key.sourceVertices() == drawState.vertexCount()) {
                    quadIndexVbo = uploadIrisQuadReuseIndices(vertexCount);
                }
                IrisCompanionMesh mesh = new IrisCompanionMesh(key, vao, vbo, quadIndexVbo, vertexCount,
                        Math.max(0L, vertexBytes.limit()), actualFormat, lightWeights, bounds, irisLightSampleKey(key),
                        glDrawMode, preserveVertexColors,
                        this::recordIrisLightmapSlotReuse, this::recordIrisLightmapSlotUpload,
                        this::recordIrisLightmapStagingFallback, this::recordIrisShaderAttributeCacheHit,
                        this::recordIrisShaderAttributeCacheMiss,
                        this::recordIrisShaderAttributeGenerationInvalidation,
                        this::recordIrisShaderAttributePrimedSkip,
                        this::recordIrisShaderAttributeVaoBindFailure);
                mesh.dynamicStorageGeneration = irisDynamicMeshPoolGeneration;
                mesh.bindStandardAttributes();
                return mesh;
            } catch (RuntimeException exception) {
                if (reused != null) {
                    failedReusedVao = reused.vaoId;
                    failedReusedVbo = reused.vboId;
                    safeClose(reused, "failed dynamic Iris mesh refresh");
                }
                Throwable cleanupFailure = null;
                if (quadIndexVbo != 0) {
                    int targetQuadIndexVbo = quadIndexVbo;
                    cleanupFailure = GlObjectDeleteGuard.restoreStep(cleanupFailure,
                            () -> GL15.glDeleteBuffers(targetQuadIndexVbo));
                }
                if (vbo != 0) {
                    int targetVbo = vbo;
                    cleanupFailure = GlObjectDeleteGuard.restoreStep(cleanupFailure,
                            () -> GL15.glDeleteBuffers(targetVbo));
                }
                if (vao != 0) {
                    int targetVao = vao;
                    cleanupFailure = GlObjectDeleteGuard.restoreStep(cleanupFailure,
                            () -> GL30.glDeleteVertexArrays(targetVao));
                }
                if (cleanupFailure != null) {
                    exception.addSuppressed(cleanupFailure);
                    HbmNtm.LOGGER.error("Legacy OBJ Iris companion mesh upload cleanup failed", cleanupFailure);
                }
                throw exception;
            } finally {
                Throwable cleanupFailure = null;
                if (expandedVertexBytes != null) {
                    ByteBuffer expanded = expandedVertexBytes;
                    cleanupFailure = GlObjectDeleteGuard.restoreStep(cleanupFailure,
                            () -> MemoryUtil.memFree((Buffer) expanded));
                }
                // This path reads RenderedBuffer directly instead of calling VertexBuffer.upload,
                // so it must release the reusable builder batch itself after glBufferData copied it.
                cleanupFailure = GlObjectDeleteGuard.restoreStep(cleanupFailure, renderedBuffer::release);
                int restoreArrayBuffer = previousArrayBuffer == failedReusedVbo ? 0 : previousArrayBuffer;
                int restoreVao = previousVao == failedReusedVao ? 0 : previousVao;
                cleanupFailure = GlObjectDeleteGuard.restoreStep(cleanupFailure,
                        () -> GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, restoreArrayBuffer));
                cleanupFailure = GlObjectDeleteGuard.restoreStep(cleanupFailure,
                        () -> HbmGlVaoSafety.bindVertexArray(restoreVao));
                if (cleanupFailure != null) {
                    HbmNtm.LOGGER.error("Legacy OBJ Iris companion rendered buffer/state cleanup failed",
                            cleanupFailure);
                }
            }
        }

        private IrisCompanionMesh takeIrisDynamicMesh(IrisCompanionMeshKey key, VertexFormat format,
                int vertexCount, long byteSize, int glDrawMode, boolean preserveVertexColors) {
            if (key.uvTransform().gpuMeshCacheable() || preserveVertexColors) {
                return null;
            }
            synchronized (irisMeshes) {
                for (int i = irisDynamicMeshPool.size() - 1; i >= 0; i--) {
                    IrisCompanionMesh mesh = irisDynamicMeshPool.get(i);
                    if (mesh.matchesDynamicStorage(key, format, vertexCount, byteSize, glDrawMode)) {
                        irisDynamicMeshPool.remove(i);
                        irisDynamicMeshPoolBytes -= mesh.retainedStorageBytes();
                        irisDynamicMeshPoolReuses++;
                        return mesh;
                    }
                }
            }
            return null;
        }

        private void releaseIrisDynamicMesh(IrisCompanionMesh mesh) {
            if (mesh == null) {
                return;
            }
            long bytes = mesh.retainedStorageBytes();
            synchronized (irisMeshes) {
                if (!mesh.closed && !mesh.key.uvTransform().gpuMeshCacheable() && !mesh.preserveVertexColors
                        && mesh.dynamicStorageGeneration == irisDynamicMeshPoolGeneration
                        && irisDynamicMeshPool.size() < MAX_RETAINED_IRIS_DYNAMIC_MESHES
                        && bytes <= MAX_RETAINED_IRIS_DYNAMIC_BYTES - irisDynamicMeshPoolBytes) {
                    irisDynamicMeshPool.add(mesh);
                    irisDynamicMeshPoolBytes += bytes;
                    irisDynamicMeshPoolRetains++;
                    return;
                }
            }
            safeClose(mesh, "unretained dynamic Iris companion mesh");
        }

        private static int uploadIrisQuadReuseIndices(int vertexCount) {
            ByteBuffer indices = null;
            int buffer = 0;
            boolean uploaded = false;
            try {
                indices = IndexedInstancedGeometry.expandedQuadReuseIndices(vertexCount);
                buffer = GL15.glGenBuffers();
                if (buffer == 0) {
                    return 0;
                }
                GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, buffer);
                GL15.glBufferData(GL15.GL_ELEMENT_ARRAY_BUFFER, indices, GL15.GL_STATIC_DRAW);
                if (GL15.glGetBufferParameteri(GL15.GL_ELEMENT_ARRAY_BUFFER, GL15.GL_BUFFER_SIZE)
                        != indices.remaining()) {
                    return 0;
                }
                uploaded = true;
                return buffer;
            } catch (RuntimeException | OutOfMemoryError unavailable) {
                // Optional vertex reuse must not force an otherwise valid mesh off its GPU path.
                HbmNtm.LOGGER.debug("Iris quad index allocation unavailable; retaining GPU arrays: {}",
                        unavailable.toString());
                return 0;
            } finally {
                if (!uploaded && buffer != 0) {
                    GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, 0);
                    GL15.glDeleteBuffers(buffer);
                }
                if (indices != null) {
                    MemoryUtil.memFree((Buffer) indices);
                }
            }
        }

        private static ByteBuffer expandIrisQuadVertexBytes(ByteBuffer source, int vertexCount, int stride) {
            if (vertexCount < 0 || vertexCount % 4 != 0 || stride <= 0
                    || source.remaining() != Math.multiplyExact(vertexCount, stride)) {
                throw new IllegalArgumentException("Invalid Iris quad vertex layout");
            }
            int expandedBytes = Math.multiplyExact(Math.multiplyExact(vertexCount / 4, 6), stride);
            ByteBuffer expanded = MemoryUtil.memAlloc(expandedBytes);
            long input = MemoryUtil.memAddress(source);
            long output = MemoryUtil.memAddress(expanded);
            for (int first = 0; first < vertexCount; first += 4) {
                long quad = input + (long) first * stride;
                MemoryUtil.memCopy(quad, output, (long) stride * 3);
                output += (long) stride * 3;
                MemoryUtil.memCopy(quad + (long) stride * 2, output, (long) stride * 2);
                output += (long) stride * 2;
                MemoryUtil.memCopy(quad, output, stride);
                output += stride;
            }
            return expanded;
        }

        private static float[] buildIrisCompanionLightWeights(List<PreparedVertex> vertices,
                InstancedMeshBounds bounds) {
            if (vertices.isEmpty()) {
                return new float[0];
            }
            float[] weights = new float[vertices.size() * 3];
            for (int i = 0; i < vertices.size(); i++) {
                Vector3f position = vertices.get(i).position();
                int offset = i * 3;
                weights[offset] = bounds.weightX(position.x());
                weights[offset + 1] = bounds.weightY(position.y());
                weights[offset + 2] = bounds.weightZ(position.z());
            }
            return weights;
        }

        private static List<PreparedVertex> expandedTriangles(List<PreparedVertex> vertices) {
            if (vertices.isEmpty()) {
                return List.of();
            }
            List<PreparedVertex> expanded = new ArrayList<>(vertices.size() / 4 * 6);
            for (int i = 0; i + 3 < vertices.size(); i += 4) {
                expanded.add(vertices.get(i));
                expanded.add(vertices.get(i + 1));
                expanded.add(vertices.get(i + 2));
                expanded.add(vertices.get(i + 2));
                expanded.add(vertices.get(i + 3));
                expanded.add(vertices.get(i));
            }
            return expanded;
        }

        private void drawIrisCompanionMesh(IrisCompanionMesh mesh, ResourceLocation textureLocation,
                LegacyTexturedRenderMode renderMode, PoseStack poseStack, int packedLight, int packedOverlay,
                int red, int green, int blue, int alpha, ShaderInstance shader, boolean shadowPass) {
            drawIrisCompanionMesh(mesh, textureLocation, renderMode, poseStack.last().pose(), packedLight,
                    packedOverlay, red, green, blue, alpha, shader, shadowPass, -1, 1.0F);
        }

        private void drawIrisCompanionMesh(IrisCompanionMesh mesh, ResourceLocation textureLocation,
                LegacyTexturedRenderMode renderMode, PoseStack poseStack, int packedLight, int packedOverlay,
                int red, int green, int blue, int alpha, ShaderInstance shader, boolean shadowPass,
                float fadeAlpha) {
            drawIrisCompanionMesh(mesh, textureLocation, renderMode, poseStack.last().pose(), packedLight,
                    packedOverlay, red, green, blue, alpha, shader, shadowPass, -1, fadeAlpha);
        }

        private void drawIrisCompanionMesh(IrisCompanionMesh mesh, ResourceLocation textureLocation,
                LegacyTexturedRenderMode renderMode, Matrix4f modelView, int packedLight, int packedOverlay,
                int red, int green, int blue, int alpha, ShaderInstance shader, boolean shadowPass) {
            drawIrisCompanionMesh(mesh, textureLocation, renderMode, modelView, packedLight, packedOverlay,
                    red, green, blue, alpha, shader, shadowPass, -1, 1.0F);
        }

        private void drawIrisCompanionMesh(IrisCompanionMesh mesh, ResourceLocation textureLocation,
                LegacyTexturedRenderMode renderMode, Matrix4f modelView, int packedLight, int packedOverlay,
                int red, int green, int blue, int alpha, ShaderInstance shader, boolean shadowPass,
                int preparedLightmapSlot) {
            drawIrisCompanionMesh(mesh, textureLocation, renderMode, modelView, packedLight, packedOverlay,
                    red, green, blue, alpha, shader, shadowPass, preparedLightmapSlot, null, 1.0F);
        }

        private void drawIrisCompanionMesh(IrisCompanionMesh mesh, ResourceLocation textureLocation,
                LegacyTexturedRenderMode renderMode, Matrix4f modelView, int packedLight, int packedOverlay,
                int red, int green, int blue, int alpha, ShaderInstance shader, boolean shadowPass,
                int preparedLightmapSlot, float fadeAlpha) {
            drawIrisCompanionMesh(mesh, textureLocation, renderMode, modelView, packedLight, packedOverlay,
                    red, green, blue, alpha, shader, shadowPass, preparedLightmapSlot, null, fadeAlpha);
        }

        private void drawIrisCompanionMesh(IrisCompanionMesh mesh, ResourceLocation textureLocation,
                LegacyTexturedRenderMode renderMode, Matrix4f modelView, int packedLight, int packedOverlay,
                int red, int green, int blue, int alpha, ShaderInstance shader, boolean shadowPass,
                int preparedLightmapSlot, Matrix4f projectionMatrix) {
            drawIrisCompanionMesh(mesh, textureLocation, renderMode, modelView, packedLight, packedOverlay,
                    red, green, blue, alpha, shader, shadowPass, preparedLightmapSlot, projectionMatrix, 1.0F);
        }

        private void drawIrisCompanionMesh(IrisCompanionMesh mesh, ResourceLocation textureLocation,
                LegacyTexturedRenderMode renderMode, Matrix4f modelView, int packedLight, int packedOverlay,
                int red, int green, int blue, int alpha, ShaderInstance shader, boolean shadowPass,
                int preparedLightmapSlot, Matrix4f projectionMatrix, float fadeAlpha) {
            RenderType renderType = mesh.linePrimitive()
                    ? LegacyLineRenderer.type(LegacyLineRenderer.DEFAULT_LINE_WIDTH, renderMode, alpha)
                    : renderMode.renderType(textureLocation, VertexFormat.Mode.TRIANGLES);
            int previousVao = HbmGlVaoSafety.currentBinding();
            int previousArrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
            IrisRenderBatchKey batchKey = irisRenderBatchKey(textureLocation, renderMode, shadowPass,
                    mesh.linePrimitive());
            boolean success = false;
            try {
                if (!shadowPass) {
                    HbmRenderFrameLight.ensureLightTextureUpdated();
                }
                if (!HbmIrisRenderBatch.begin(batchKey, renderType, shader, projectionMatrix, shadowPass,
                        textureLocation)) {
                    throw new IllegalStateException("Iris/Oculus ExtendedShader batch begin failed");
                }
                if (shader.MODEL_VIEW_MATRIX != null) {
                    shader.MODEL_VIEW_MATRIX.set(modelView);
                }
                mesh.bind();
                mesh.prepareForShader(shader);
                int lightmapSlot = preparedLightmapSlot;
                if (!shadowPass && lightmapSlot == -1 && requiresPerVertexLightmap(packedLight)) {
                    lightmapSlot = mesh.preparePerVertexLightmapSlot(modelView, packedLight,
                            HbmRenderFrameFlags.current().useSlicedLight());
                    if (mesh.consumeLightmapStorageFailureFlag()) {
                        recordIrisLightmapStorageFailure();
                    }
                }
                if (!shadowPass) {
                    mesh.finishPreparedLightmapWrites();
                }
                mesh.applyDrawAttributes(packedLight, packedOverlay, red, green, blue, alpha, !shadowPass,
                        lightmapSlot);
                if (!HbmIrisRenderBatch.prepareCompanionDraw()) {
                    throw new IllegalStateException("Iris/Oculus companion shader restore failed before draw");
                }
                setIrisCompanionFadeAlpha(shader, fadeAlpha);
                HbmIrisRenderBatch.uploadDrawMatrices(modelView);
                mesh.bindVaoIfNeeded();
                // The source material owns blending, including when an unlit Iris program defaults to additive.
                renderMode.applyBlendStateAfterShader();
                if (mesh.quadIndexVboId != 0
                        && HbmIrisExtendedShaderAccess.supportsIndexedQuadVertexReuse(shader)) {
                    GL11.glDrawElements(mesh.glDrawMode(), mesh.vertexCount(), GL11.GL_UNSIGNED_INT, 0L);
                } else {
                    GL11.glDrawArrays(mesh.glDrawMode(), 0, mesh.vertexCount());
                }
                HbmIrisRenderBatch.recordDraw(shadowPass);
                irisDrawCalls++;
                currentFrameIrisDrawCalls++;
                if (shadowPass) {
                    irisShadowDrawCalls++;
                    currentFrameIrisShadowDrawCalls++;
                }
                gpuDrawCalls++;
                currentFrameGpuDrawCalls++;
                success = true;
            } finally {
                mesh.restoreConstantLightmap();
                GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, previousArrayBuffer);
                HbmGlVaoSafety.bindVertexArray(previousVao);
                if (!success) {
                    HbmIrisRenderBatch.endActiveBatch();
                }
            }
        }

        private void flushInstancedBatches(Matrix4f projectionMatrix) {
            if (pendingInstancedBatches.isEmpty()) {
                return;
            }
            List<InstancedBatch> batches = instancedFlushScratch;
            batches.clear();
            batches.addAll(pendingInstancedBatches.values());
            clearPendingInstancedBatches();
            try {
                instancedFlushes++;
                coalesceDuplicateInstancedInstances(batches);
                sortInstancedTailBatches(batches);
                if (drawMdiBatchesIfAvailable(batches, projectionMatrix)) {
                    return;
                }
                for (InstancedBatch batch : batches) {
                    if (batch.instances().isEmpty()) {
                        continue;
                    }
                    try {
                        if (!drawInstancedBatch(batch, projectionMatrix)) {
                            drawInstancedCpuFallback(batch,
                                    RenderBackendFallbackReason.INSTANCING_SHADER_UNAVAILABLE);
                        }
                    } catch (InstancedBatchDrawException exception) {
                        int fallbackStart = exception.fallbackStartIndex();
                        int fallbackInstances = instancedFallbackCount(batch, fallbackStart);
                        recordInstancedFallback(RenderBackendFallbackReason.INSTANCING_DRAW_FAILED,
                                fallbackInstances, batch.renderMode());
                        drawInstancedCpuFallback(batch, RenderBackendFallbackReason.INSTANCING_DRAW_FAILED,
                                fallbackStart);
                        HbmNtm.LOGGER.debug(
                                "Failed to draw legacy OBJ instanced batch {} after {} submitted instance(s); CPU fallback covers remaining {} instance(s)",
                                batch.key(), Math.min(fallbackStart, batch.instances().size()), fallbackInstances,
                                exception.getCause() != null ? exception.getCause() : exception);
                    } catch (RuntimeException exception) {
                        recordInstancedFallback(RenderBackendFallbackReason.INSTANCING_DRAW_FAILED,
                                batch.instances().size(), batch.renderMode());
                        drawInstancedCpuFallback(batch, RenderBackendFallbackReason.INSTANCING_DRAW_FAILED);
                        HbmNtm.LOGGER.debug("Failed to draw legacy OBJ instanced batch {}", batch.key(), exception);
                    }
                }
            } finally {
                batches.clear();
                // Both arenas cover entries removed by duplicate coalescing or successful MDI draws.
                instancedBatchArena.release();
                instancedInstanceArena.release();
            }
        }

        private IrisRenderBatchKey irisRenderBatchKey(ResourceLocation textureLocation,
                LegacyTexturedRenderMode renderMode, boolean shadowPass, boolean linePrimitive) {
            IrisRenderBatchKey key = lastIrisRenderBatchKey;
            if (key == null || key.renderMode() != renderMode || key.shadowPass() != shadowPass
                    || key.linePrimitive() != linePrimitive || !sameNullable(key.textureLocation(), textureLocation)) {
                key = new IrisRenderBatchKey(textureLocation, renderMode, shadowPass, linePrimitive);
                lastIrisRenderBatchKey = key;
            }
            return key;
        }

        private void flushIrisCompanionBatches(Matrix4f projectionMatrix) {
            if (pendingIrisCompanionBatches.isEmpty()) {
                return;
            }
            List<IrisCompanionQueuedBatch> batches = irisCompanionFlushScratch;
            batches.clear();
            batches.addAll(pendingIrisCompanionBatches.values());
            clearPendingIrisCompanionBatches();
            try {
                coalesceDuplicateIrisCompanionInstances(batches);
                irisQueuedFlushes++;
                currentFrameIrisQueuedFlushes++;
                boolean shadowPass = HbmShaderCompatibilityDetector.isRenderingShadowPass();
                List<IrisCompanionQueuedDraw> normalAlphaDraws = null;
                ShaderInstance normalAlphaShader = null;
                for (IrisCompanionQueuedBatch batch : batches) {
                    if (batch.instances().isEmpty()) {
                        continue;
                    }
                    ShaderInstance shader = batch.key().kind() == GpuMeshKind.UNTEXTURED
                            ? (shadowPass ? HbmIrisExtendedShaderAccess.getUntexturedShadowShader(false)
                                    : HbmIrisExtendedShaderAccess.getUntexturedMainShader(false))
                            : HbmIrisExtendedShaderAccess.getBlockEntityShader(shadowPass,
                                    batch.key().renderMode().translucent());
                    if (shader == null) {
                        drawIrisQueuedCpuFallback(batch, RenderBackendFallbackReason.IRIS_SHADER_UNAVAILABLE);
                        continue;
                    }
                    if (isIrisCompanionNormalAlphaMode(batch.key().renderMode())) {
                        normalAlphaShader = shader;
                        recordIrisEligibleBatch();
                        try {
                            if (normalAlphaDraws == null) {
                                normalAlphaDraws = irisNormalAlphaDrawScratch;
                                normalAlphaDraws.clear();
                            }
                            collectIrisQueuedDrawsWithPreparedLightmapSlots(batch, normalAlphaDraws, !shadowPass);
                        } catch (RuntimeException exception) {
                            drawIrisQueuedCpuFallback(batch, RenderBackendFallbackReason.IRIS_COMPANION_DRAW_FAILED);
                            HbmNtm.LOGGER.debug(
                                    "Failed to prepare legacy OBJ queued Iris normal-alpha companion batch {}",
                                    batch.key(), exception);
                        }
                        continue;
                    }
                    try {
                        drawIrisQueuedBatch(batch, shader, projectionMatrix, shadowPass);
                    } catch (IrisCompanionQueuedBatchDrawException exception) {
                        int fallbackStart = exception.fallbackStartIndex();
                        List<IrisCompanionQueuedInstance> fallbackInstances =
                                irisQueuedFallbackInstances(batch, fallbackStart);
                        drawIrisQueuedCpuFallback(batch, fallbackInstances,
                                RenderBackendFallbackReason.IRIS_COMPANION_DRAW_FAILED);
                        HbmNtm.LOGGER.debug(
                                "Failed to draw legacy OBJ queued Iris companion batch {} after {} submitted instance(s); CPU fallback covers remaining {} instance(s)",
                                batch.key(), Math.min(fallbackStart, batch.instances().size()),
                                fallbackInstances.size(),
                                exception.getCause() != null ? exception.getCause() : exception);
                    } catch (RuntimeException exception) {
                        drawIrisQueuedCpuFallback(batch, RenderBackendFallbackReason.IRIS_COMPANION_DRAW_FAILED);
                        HbmNtm.LOGGER.debug("Failed to draw legacy OBJ queued Iris companion batch {}",
                                batch.key(), exception);
                    }
                }
                drawIrisNormalAlphaQueuedDraws(normalAlphaDraws, normalAlphaShader, projectionMatrix, shadowPass);
            } finally {
                irisNormalAlphaDrawScratch.clear();
                // All sorted draws and duplicate-set entries have finished using these instances.
                for (IrisCompanionQueuedBatch batch : batches) {
                    irisCompanionInstancePool.release(batch);
                }
                batches.clear();
                for (IrisCompanionMesh mesh : irisTransientFlushMeshes) {
                    releaseIrisDynamicMesh(mesh);
                }
                irisTransientFlushMeshes.clear();
            }
        }

        private void drawIrisQueuedBatch(IrisCompanionQueuedBatch batch, ShaderInstance shader,
                Matrix4f projectionMatrix, boolean shadowPass) {
            recordIrisEligibleBatch();
            int submittedInstances = 0;
            try {
                IrisCompanionMesh mesh = irisCompanionMeshFor(batch.key(), batch.instances().get(0),
                        batch.sourceVertices());
                int[] lightmapSlots = prepareIrisQueuedLightmapSlots(mesh, batch.instances(), !shadowPass);
                for (int i = 0; i < batch.instances().size(); i++) {
                    drawIrisQueuedInstance(batch, batch.instances().get(i), shader, mesh,
                            preparedLightmapSlot(lightmapSlots, i),
                            projectionMatrix, shadowPass);
                    submittedInstances = i + 1;
                }
            } catch (RuntimeException exception) {
                throw new IrisCompanionQueuedBatchDrawException(exception, submittedInstances);
            }
        }

        private int[] prepareIrisQueuedLightmapSlots(IrisCompanionMesh mesh,
                List<IrisCompanionQueuedInstance> instances, boolean preparePerVertexLightmap) {
            if (!preparePerVertexLightmap) {
                return NO_LIGHTMAP_SLOTS;
            }
            int firstPerVertexLightmapIndex = -1;
            for (int i = 0; i < instances.size(); i++) {
                if (requiresPerVertexLightmap(instances.get(i).packedLight())) {
                    firstPerVertexLightmapIndex = i;
                    break;
                }
            }
            if (firstPerVertexLightmapIndex < 0) {
                return NO_LIGHTMAP_SLOTS;
            }
            int[] slots = irisQueuedLightmapSlotScratch(instances.size());
            boolean useSlicedLight = HbmRenderFrameFlags.current().useSlicedLight();
            for (int i = firstPerVertexLightmapIndex; i < instances.size(); i++) {
                IrisCompanionQueuedInstance instance = instances.get(i);
                instance.preparedLightProbe = null;
                if (!requiresPerVertexLightmap(instance.packedLight())) {
                    continue;
                }
                LegacyRenderLighting.SlicedLightProbe probe;
                Matrix4f position = acquireIrisQueuedPosition(instance);
                try {
                    probe = mesh.samplePerVertexLightProbe(position, instance.packedLight(), useSlicedLight);
                } finally {
                    releaseIrisQueuedPosition(position);
                }
                slots[i] = mesh.preparePerVertexLightmapSlot(probe, instances.size());
                if (slots[i] >= 0) {
                    instance.preparedLightProbe = probe;
                }
                if (mesh.consumeLightmapStorageFailureFlag()) {
                    recordIrisLightmapStorageFailure();
                    return NO_LIGHTMAP_SLOTS;
                }
            }
            mesh.finishPreparedLightmapWrites();
            return slots;
        }

        private int[] irisQueuedLightmapSlotScratch(int count) {
            if (irisQueuedLightmapSlotScratch.length < count) {
                irisQueuedLightmapSlotScratch = new int[count];
            }
            Arrays.fill(irisQueuedLightmapSlotScratch, 0, count, -1);
            return irisQueuedLightmapSlotScratch;
        }

        private static int preparedLightmapSlot(int[] slots, int index) {
            return slots.length == 0 ? -1 : slots[index];
        }

        private void recordIrisEligibleBatch() {
            irisEligibleBatches++;
            currentFrameIrisEligibleBatches++;
        }

        private static boolean requiresPerVertexLightmap(int packedLight) {
            return packedLight != LightTexture.FULL_BRIGHT;
        }

        private void collectIrisQueuedDraws(IrisCompanionQueuedBatch batch, List<IrisCompanionQueuedDraw> draws) {
            for (IrisCompanionQueuedInstance instance : batch.instances()) {
                draws.add(new IrisCompanionQueuedDraw(batch, instance, null, -1));
            }
        }

        private void collectIrisQueuedDrawsWithPreparedLightmapSlots(IrisCompanionQueuedBatch batch,
                List<IrisCompanionQueuedDraw> draws, boolean preparePerVertexLightmap) {
            if (batch.instances().isEmpty()) {
                return;
            }
            IrisCompanionMesh mesh = irisCompanionMeshFor(batch.key(), batch.instances().get(0),
                    batch.sourceVertices());
            int[] lightmapSlots = prepareIrisQueuedLightmapSlots(mesh, batch.instances(), preparePerVertexLightmap);
            for (int i = 0; i < batch.instances().size(); i++) {
                draws.add(new IrisCompanionQueuedDraw(batch, batch.instances().get(i), mesh,
                        preparedLightmapSlot(lightmapSlots, i)));
            }
        }

        private void drawIrisNormalAlphaQueuedDraws(List<IrisCompanionQueuedDraw> draws, ShaderInstance shader,
                Matrix4f projectionMatrix, boolean shadowPass) {
            if (draws == null || draws.isEmpty()) {
                return;
            }
            draws.sort((left, right) -> Float.compare(right.instance().sortDepthSq(), left.instance().sortDepthSq()));
            for (IrisCompanionQueuedDraw draw : draws) {
                try {
                    ShaderInstance drawShader = draw.batch().key().kind() == GpuMeshKind.UNTEXTURED
                            ? (shadowPass ? HbmIrisExtendedShaderAccess.getUntexturedShadowShader(false)
                                    : HbmIrisExtendedShaderAccess.getUntexturedMainShader(false))
                            : HbmIrisExtendedShaderAccess.getBlockEntityShader(shadowPass, true);
                    if (drawShader == null) {
                        drawIrisQueuedCpuFallback(draw.batch(), draw.instance(),
                                RenderBackendFallbackReason.IRIS_SHADER_UNAVAILABLE);
                        continue;
                    }
                    if (draw.mesh() != null) {
                        drawIrisQueuedInstance(draw.batch(), draw.instance(), drawShader, draw.mesh(),
                                draw.preparedLightmapSlot(), projectionMatrix, shadowPass);
                    } else {
                        drawIrisQueuedInstance(draw.batch(), draw.instance(), drawShader, projectionMatrix, shadowPass);
                    }
                } catch (RuntimeException exception) {
                    drawIrisQueuedCpuFallback(draw.batch(), draw.instance(),
                            RenderBackendFallbackReason.IRIS_COMPANION_DRAW_FAILED);
                    HbmNtm.LOGGER.debug("Failed to draw legacy OBJ queued Iris normal-alpha companion batch {}",
                            draw.batch().key(), exception);
                }
            }
        }

        private void drawIrisQueuedInstance(IrisCompanionQueuedBatch batch, IrisCompanionQueuedInstance instance,
                ShaderInstance shader) {
            IrisCompanionMesh mesh = irisCompanionMeshFor(batch.key(), instance, batch.sourceVertices());
            drawIrisQueuedInstance(batch, instance, shader, mesh, -1);
        }

        private void drawIrisQueuedInstance(IrisCompanionQueuedBatch batch, IrisCompanionQueuedInstance instance,
                ShaderInstance shader, Matrix4f projectionMatrix) {
            IrisCompanionMesh mesh = irisCompanionMeshFor(batch.key(), instance, batch.sourceVertices());
            drawIrisQueuedInstance(batch, instance, shader, mesh, -1, projectionMatrix,
                    HbmShaderCompatibilityDetector.isRenderingShadowPass());
        }

        private void drawIrisQueuedInstance(IrisCompanionQueuedBatch batch, IrisCompanionQueuedInstance instance,
                ShaderInstance shader, Matrix4f projectionMatrix, boolean shadowPass) {
            IrisCompanionMesh mesh = irisCompanionMeshFor(batch.key(), instance, batch.sourceVertices());
            drawIrisQueuedInstance(batch, instance, shader, mesh, -1, projectionMatrix, shadowPass);
        }

        private void drawIrisQueuedInstance(IrisCompanionQueuedBatch batch, IrisCompanionQueuedInstance instance,
                ShaderInstance shader, IrisCompanionMesh mesh, int preparedLightmapSlot) {
            drawIrisQueuedInstance(batch, instance, shader, mesh, preparedLightmapSlot, null);
        }

        private void drawIrisQueuedInstance(IrisCompanionQueuedBatch batch, IrisCompanionQueuedInstance instance,
                ShaderInstance shader, IrisCompanionMesh mesh, int preparedLightmapSlot, Matrix4f projectionMatrix) {
            drawIrisQueuedInstance(batch, instance, shader, mesh, preparedLightmapSlot, projectionMatrix,
                    HbmShaderCompatibilityDetector.isRenderingShadowPass());
        }

        private void drawIrisQueuedInstance(IrisCompanionQueuedBatch batch, IrisCompanionQueuedInstance instance,
                ShaderInstance shader, IrisCompanionMesh mesh, int preparedLightmapSlot, Matrix4f projectionMatrix,
                boolean shadowPass) {
            if (!shadowPass && preparedLightmapSlot >= 0 && instance.preparedLightProbe != null
                    && !mesh.matchesLightmapSlot(preparedLightmapSlot, instance.preparedLightProbe)) {
                preparedLightmapSlot = mesh.preparePerVertexLightmapSlot(instance.preparedLightProbe,
                        batch.instances().size());
                if (preparedLightmapSlot == -1) {
                    throw new IllegalStateException("Iris prepared lightmap slot could not be restored");
                }
            }
            Matrix4f position = acquireIrisQueuedPosition(instance);
            try {
                drawIrisCompanionMesh(mesh, batch.key().textureLocation(), batch.key().renderMode(),
                        position, instance.packedLight(), instance.packedOverlay(), instance.red(),
                        instance.green(), instance.blue(), instance.alpha(), shader, shadowPass,
                        preparedLightmapSlot, projectionMatrix, instance.fadeAlpha());
            } finally {
                releaseIrisQueuedPosition(position);
            }
            irisQueuedDrawCalls++;
            currentFrameIrisQueuedDrawCalls++;
        }

        // Synchronous consumers copy matrix data. Borrowing keeps nested calls from aliasing an active pose.
        private Matrix4f acquireIrisQueuedPosition(IrisCompanionQueuedInstance instance) {
            Matrix4f position = irisQueuedPositions.pollFirst();
            return instance.writePosition(position != null ? position : new Matrix4f());
        }

        private void releaseIrisQueuedPosition(Matrix4f position) {
            if (irisQueuedPositions.size() < MAX_RETAINED_IRIS_QUEUED_POSITIONS) {
                irisQueuedPositions.addFirst(position);
            }
        }

        private void drawIrisQueuedCpuFallbacks(List<IrisCompanionQueuedBatch> batches,
                RenderBackendFallbackReason reason) {
            List<IrisCompanionQueuedDraw> normalAlphaDraws = null;
            for (IrisCompanionQueuedBatch batch : batches) {
                if (batch.instances().isEmpty()) {
                    continue;
                }
                if (isIrisCompanionNormalAlphaMode(batch.key().renderMode())) {
                    if (normalAlphaDraws == null) {
                        normalAlphaDraws = irisNormalAlphaDrawScratch;
                        normalAlphaDraws.clear();
                    }
                    collectIrisQueuedDraws(batch, normalAlphaDraws);
                    continue;
                }
                drawIrisQueuedCpuFallback(batch, reason);
            }
            if (normalAlphaDraws == null || normalAlphaDraws.isEmpty()) {
                return;
            }
            try {
                normalAlphaDraws.sort((left, right) -> Float.compare(right.instance().sortDepthSq(),
                        left.instance().sortDepthSq()));
                for (IrisCompanionQueuedDraw draw : normalAlphaDraws) {
                    drawIrisQueuedCpuFallback(draw.batch(), draw.instance(), reason);
                }
            } finally {
                irisNormalAlphaDrawScratch.clear();
            }
        }

        private void drawIrisQueuedCpuFallback(IrisCompanionQueuedBatch batch, RenderBackendFallbackReason reason) {
            drawIrisQueuedCpuFallback(batch, batch.instances(), reason);
        }

        private void drawIrisQueuedCpuFallback(IrisCompanionQueuedBatch batch, IrisCompanionQueuedInstance instance,
                RenderBackendFallbackReason reason) {
            drawIrisQueuedCpuFallback(batch, List.of(instance), reason);
        }

        private void drawIrisQueuedCpuFallback(IrisCompanionQueuedBatch batch,
                List<IrisCompanionQueuedInstance> instances, RenderBackendFallbackReason reason) {
            if (instances.isEmpty()) {
                return;
            }
            recordIrisQueuedFallback(instances.size());
            int fallbackVertices = batch.sourceVertices().size() * instances.size();
            String detail = fallbackDetail("iris-queued-cpu", reason, batch, instances.size());
            recordIrisFallback(reason, fallbackVertices, detail);
            recordGpuFallback(reason, fallbackVertices, detail);
            VertexConsumer consumer = null;
            MultiBufferSource activeBuffer = null;
            boolean untextured = batch.key().kind() == GpuMeshKind.UNTEXTURED;
            RenderType renderType = untextured
                    ? LegacyUntexturedQuadRenderer.type(batch.key().renderMode(), 255, batch.key().sourceMode())
                    : batch.key().renderMode().renderType(batch.key().textureLocation(), batch.key().sourceMode());
            TextureAtlasSprite sprite = batch.key().sprite();
            for (IrisCompanionQueuedInstance instance : instances) {
                if (consumer == null || instance.buffer() != activeBuffer) {
                    activeBuffer = instance.buffer();
                    consumer = instance.buffer().getBuffer(renderType);
                }
                int fadedAlpha = fadedAlpha(instance.alpha(), instance.fadeAlpha());
                if (untextured) {
                    emitPreparedVerticesUntextured(batch.sourceVertices(), consumer, instance.position(),
                            instance.red(), instance.green(), instance.blue(), fadedAlpha);
                } else if (sprite == null) {
                    emitPreparedVertices(batch.sourceVertices(), consumer, instance.position(), instance.normal(),
                            instance.packedLight(), instance.packedOverlay(), instance.red(), instance.green(),
                            instance.blue(), fadedAlpha, false, batch.key().smoothing(),
                            batch.key().uvTransform());
                } else {
                    emitPreparedVerticesWithSprite(batch.sourceVertices(), sprite, consumer, instance.position(),
                            instance.normal(), instance.packedLight(), instance.packedOverlay(), instance.red(),
                            instance.green(), instance.blue(), fadedAlpha, false, false,
                            batch.key().uvTransform());
                }
            }
        }

        private static List<IrisCompanionQueuedInstance> irisQueuedFallbackInstances(
                IrisCompanionQueuedBatch batch, int startIndex) {
            int start = Math.max(0, Math.min(startIndex, batch.instances().size()));
            if (start >= batch.instances().size()) {
                return List.of();
            }
            return batch.instances().subList(start, batch.instances().size());
        }

        private boolean drawMdiBatchesIfAvailable(List<InstancedBatch> batches, Matrix4f projectionMatrix) {
            HbmRenderFrameFlags.Snapshot flags = HbmRenderFrameFlags.current();
            if (!flags.mdiEnabled() || batches.isEmpty()) {
                return false;
            }
            List<InstancedBatch> eligible = null;
            try {
                boolean allEligible = true;
                int eligibleBatches = 0;
                int eligibleInstances = 0;
                int additiveEligibleBatches = 0;
                int additiveEligibleInstances = 0;
                boolean needsTexturedShader = false;
                boolean needsUntexturedShader = false;
                for (int i = 0; i < batches.size(); i++) {
                    InstancedBatch batch = batches.get(i);
                    if (isMdiEligibleBatch(batch)) {
                        eligibleBatches++;
                        int instances = batch.instances().size();
                        eligibleInstances += instances;
                        if (isInstancedAdditiveMode(batch.renderMode())) {
                            additiveEligibleBatches++;
                            additiveEligibleInstances += instances;
                        }
                        if (batch.mesh().key().kind() == GpuMeshKind.UNTEXTURED) {
                            needsUntexturedShader = true;
                        } else {
                            needsTexturedShader = true;
                        }
                        if (!allEligible) {
                            if (eligible == null) {
                                eligible = mdiEligibleScratch();
                            }
                            eligible.add(batch);
                        }
                    } else if (allEligible) {
                        allEligible = false;
                        if (eligibleBatches > 0) {
                            eligible = mdiEligibleScratch();
                            eligible.addAll(batches.subList(0, i));
                        }
                    }
                }
                if (eligibleBatches <= 0) {
                    return false;
                }
                List<InstancedBatch> mdiBatches = allEligible ? batches : eligible;
                mdiEligibleFlushes++;
                mdiEligibleBatches += eligibleBatches;
                currentFrameMdiEligibleFlushes++;
                currentFrameMdiEligibleBatches += eligibleBatches;
                recordMdiAdditiveEligible(additiveEligibleBatches);
                ensureMdiCapabilities();
                if (!mdiAvailable()) {
                    recordMdiFallback(eligibleBatches, mdiBatches,
                            RenderBackendFallbackReason.MDI_UNAVAILABLE, "mdi-unavailable", eligibleInstances);
                    recordMdiAdditiveFallback(additiveEligibleBatches);
                    return false;
                }
                try {
                    try {
                        MdiDrawResult drawResult = drawMdiBatches(mdiBatches, projectionMatrix, flags,
                                needsTexturedShader, needsUntexturedShader, eligibleInstances,
                                additiveEligibleInstances);
                        if (!drawResult.drew()) {
                            recordMdiFallback(eligibleBatches);
                            recordMdiAdditiveFallback(additiveEligibleBatches);
                            return false;
                        }
                        removeDrawnMdiBatches(batches, drawResult.drawnBatches());
                        return batches.isEmpty();
                    } finally {
                        clearMdiPrepareScratch();
                    }
                } catch (MdiPartialDrawException exception) {
                    recordMdiPartialDrawFailure();
                    disableMdiDispatchAfterFailure();
                    HbmNtm.LOGGER.error(
                            "Legacy OBJ MDI dispatch failed after draw submission; suppressing fallback only for submitted MDI groups and using ordinary instancing for remaining batches until backend clear",
                            exception);
                    removeDrawnMdiBatches(batches, exception.suppressFallbackBatches());
                    return batches.isEmpty();
                } catch (RuntimeException exception) {
                    disableMdiDispatchAfterFailure();
                    recordMdiFallback(eligibleBatches, mdiBatches,
                            RenderBackendFallbackReason.MDI_UNAVAILABLE, "mdi-dispatch", eligibleInstances);
                    recordMdiAdditiveFallback(additiveEligibleBatches);
                    HbmNtm.LOGGER.error(
                            "Legacy OBJ MDI dispatch failed before draw submission; using ordinary instancing for future flushes until backend clear",
                            exception);
                    return false;
                }
            } finally {
                clearMdiEligibleScratch();
                clearMdiDrawGroupScratch();
            }
        }

        private List<InstancedBatch> mdiEligibleScratch() {
            mdiEligibleBatchScratch.clear();
            return mdiEligibleBatchScratch;
        }

        private void clearMdiEligibleScratch() {
            mdiEligibleBatchScratch.clear();
        }

        private void clearMdiPrepareScratch() {
            mdiPreparedGroupScratch.clear();
            mdiPreparedBatchScratch.clear();
            mdiNoSlotBatchScratch.clear();
        }

        private void clearMdiDrawGroupScratch() {
            mdiDrawGroupScratch.clear();
            for (int i = 0; i < mdiDrawGroupPoolCursor; i++) {
                mdiDrawGroupPool.get(i).clear();
            }
            mdiDrawGroupPoolCursor = 0;
        }

        private static boolean isMdiEligibleBatch(InstancedBatch batch) {
            return !batch.instances().isEmpty()
                    && !isInstancedNormalAlphaMode(batch.renderMode())
                    && !isGlintRenderMode(batch.renderMode());
        }

        private void removeDrawnMdiBatches(List<InstancedBatch> batches, List<InstancedBatch> drawnBatches) {
            if (batches.isEmpty() || drawnBatches.isEmpty()) {
                return;
            }
            if (batches == drawnBatches) {
                batches.clear();
                return;
            }
            if (batches.size() == drawnBatches.size()) {
                boolean sameOrder = true;
                for (int i = 0; i < batches.size(); i++) {
                    if (batches.get(i) != drawnBatches.get(i)) {
                        sameOrder = false;
                        break;
                    }
                }
                if (sameOrder) {
                    batches.clear();
                    return;
                }
            }
            Set<InstancedBatch> drawn = mdiDrawnBatchScratch;
            try {
                drawn.clear();
                drawn.addAll(drawnBatches);
                batches.removeIf(drawn::contains);
            } finally {
                drawn.clear();
            }
        }

        private MdiDrawResult drawMdiBatches(List<InstancedBatch> batches, Matrix4f projectionMatrix,
                HbmRenderFrameFlags.Snapshot flags, boolean needsTexturedShader, boolean needsUntexturedShader,
                int totalInstances, int additiveInstances) {
            if (!allMdiShadersReady(needsTexturedShader, needsUntexturedShader)) {
                recordInstancedFallback(RenderBackendFallbackReason.INSTANCING_SHADER_UNAVAILABLE,
                        totalInstances,
                        fallbackDetail("mdi-shader", RenderBackendFallbackReason.INSTANCING_SHADER_UNAVAILABLE,
                                batches, totalInstances));
                recordInstancedAdditiveFallback(additiveInstances);
                return MdiDrawResult.FAILED;
            }
            MdiDrawGroups drawGroups = collectMdiDrawGroups(batches, totalInstances);
            clearMdiPrepareScratch();
            List<MdiPreparedGroup> preparedGroups = mdiPreparedGroupScratch;
            List<InstancedBatch> preparedBatches = mdiPreparedBatchScratch;
            List<InstancedBatch> noSlotBatches = mdiNoSlotBatchScratch;
            if (!prepareMdiGroups(drawGroups, preparedGroups, preparedBatches, noSlotBatches)) {
                if (!noSlotBatches.isEmpty()) {
                    recordMdiNoSlot(noSlotBatches);
                } else {
                    recordMdiFallbackDetail(RenderBackendFallbackReason.MDI_UNAVAILABLE, "mdi-prepare",
                            batches, totalInstances);
                }
                return MdiDrawResult.FAILED;
            }
            if (recordStaleMdiPreparedGroups(preparedGroups, "prepare")) {
                preparedGroups.clear();
                preparedBatches.clear();
                noSlotBatches.clear();
                if (!prepareMdiGroups(drawGroups, preparedGroups, preparedBatches, noSlotBatches)) {
                    if (!noSlotBatches.isEmpty()) {
                        recordMdiNoSlot(noSlotBatches);
                    } else {
                        recordMdiFallbackDetail(RenderBackendFallbackReason.MDI_UNAVAILABLE, "mdi-reprepare",
                                batches, totalInstances);
                    }
                    return MdiDrawResult.FAILED;
                }
                if (recordStaleMdiPreparedGroups(preparedGroups, "reprepare")) {
                    recordMdiNoSlot(preparedBatches);
                    recordMdiNoSlot(noSlotBatches);
                    return MdiDrawResult.FAILED;
                }
            }
            if (preparedBatches.isEmpty()) {
                return MdiDrawResult.FAILED;
            }
            recordMdiNoSlot(noSlotBatches);
            int pendingBatchCount = preparedBatches.size() + noSlotBatches.size();
            int droppedNoSlotCount = noSlotBatches.size();
            boolean ownsUploadWindow = mdiAtlas.beginUploadWindow(preparedGroups);
            try {
                boolean drew = false;
                int completedGroups = 0;
                for (int groupIndex = 0; groupIndex < preparedGroups.size(); groupIndex++) {
                    MdiPreparedGroup prepared = preparedGroups.get(groupIndex);
                    try {
                        drawMdiPreparedGroup(prepared, projectionMatrix, pendingBatchCount, droppedNoSlotCount, flags);
                        drew = true;
                        completedGroups++;
                    } catch (MdiPreparedGroupDrawException exception) {
                        if (drew || exception.drawSubmitted()) {
                            List<InstancedBatch> suppressFallbackBatches = submittedMdiBatches(preparedGroups,
                                    completedGroups, prepared, exception.submittedCommandCount());
                            throw new MdiPartialDrawException(exception, suppressFallbackBatches);
                        }
                        throw exception;
                    }
                }
                return drew ? new MdiDrawResult(true, preparedBatches) : MdiDrawResult.FAILED;
            } finally {
                if (ownsUploadWindow) {
                    mdiAtlas.endUploadWindow();
                }
            }
        }

        private MdiDrawGroups collectMdiDrawGroups(List<InstancedBatch> batches, int totalInstances) {
            clearMdiDrawGroupScratch();
            if (batches.isEmpty()) {
                return MdiDrawGroups.EMPTY;
            }
            MdiDrawGroupKey firstKey = mdiDrawGroupKey(batches.get(0));
            int firstGroupInstances = batches.get(0).instances().size();
            Map<MdiDrawGroupKey, MdiDrawGroup> groups = null;
            for (int i = 1; i < batches.size(); i++) {
                InstancedBatch batch = batches.get(i);
                int batchInstances = batch.instances().size();
                if (groups == null && sameMdiDrawGroup(batch, firstKey)) {
                    firstGroupInstances += batchInstances;
                    continue;
                }
                MdiDrawGroupKey key = mdiDrawGroupKey(batch);
                if (groups == null) {
                    groups = mdiDrawGroupScratch;
                    MdiDrawGroup firstGroup = acquireMdiDrawGroup(firstKey);
                    firstGroup.addAll(batches, 0, i, firstGroupInstances);
                    groups.put(firstKey, firstGroup);
                }
                MdiDrawGroup group = groups.get(key);
                if (group == null) {
                    group = acquireMdiDrawGroup(key);
                    groups.put(key, group);
                }
                group.add(batch, batchInstances);
            }
            if (groups == null) {
                return new MdiDrawGroups(new MdiDrawGroup(firstKey, batches, totalInstances), Map.of());
            }
            return new MdiDrawGroups(null, groups);
        }

        private MdiDrawGroup acquireMdiDrawGroup(MdiDrawGroupKey key) {
            MdiDrawGroup group;
            if (mdiDrawGroupPoolCursor < mdiDrawGroupPool.size()) {
                group = mdiDrawGroupPool.get(mdiDrawGroupPoolCursor);
            } else {
                group = new MdiDrawGroup();
                mdiDrawGroupPool.add(group);
            }
            mdiDrawGroupPoolCursor++;
            group.reset(key);
            return group;
        }

        private static MdiDrawGroupKey mdiDrawGroupKey(InstancedBatch batch) {
            return new MdiDrawGroupKey(batch.mesh().key().kind(), batch.textureLocation(), batch.renderMode());
        }

        private static boolean sameMdiDrawGroup(InstancedBatch batch, MdiDrawGroupKey key) {
            return batch.mesh().key().kind() == key.kind()
                    && batch.textureLocation().equals(key.textureLocation())
                    && batch.renderMode() == key.renderMode();
        }

        private boolean prepareMdiGroups(MdiDrawGroups drawGroups,
                List<MdiPreparedGroup> preparedGroups, List<InstancedBatch> preparedBatches,
                List<InstancedBatch> noSlotBatches) {
            mdiAtlas.beginPreparePass();
            if (drawGroups.isEmpty()) {
                return true;
            }
            if (drawGroups.isSingleGroup()) {
                return prepareMdiGroup(drawGroups.singleGroup(), preparedGroups, preparedBatches, noSlotBatches);
            }
            for (MdiDrawGroup group : drawGroups.groupedBatches().values()) {
                if (!prepareMdiGroup(group, preparedGroups, preparedBatches, noSlotBatches)) {
                    return false;
                }
            }
            return true;
        }

        private boolean prepareMdiGroup(MdiDrawGroup group,
                List<MdiPreparedGroup> preparedGroups, List<InstancedBatch> preparedBatches,
                List<InstancedBatch> noSlotBatches) {
            int noSlotStart = noSlotBatches.size();
            MdiPreparedGroup prepared = mdiAtlas.prepare(group.key(), group.batches(), group.instances(),
                    noSlotBatches);
            if (prepared == null || prepared.commandCount() <= 0) {
                if (mdiAtlas.initializationFailed()) {
                    return false;
                }
                if (noSlotBatches.size() == noSlotStart) {
                    noSlotBatches.addAll(group.batches());
                }
                return true;
            }
            preparedGroups.add(prepared);
            preparedBatches.addAll(prepared.batches());
            return true;
        }

        private boolean recordStaleMdiPreparedGroups(List<MdiPreparedGroup> preparedGroups, String phase) {
            int layoutGeneration = mdiAtlas.layoutGeneration();
            int staleGroups = 0;
            int staleCommands = 0;
            for (MdiPreparedGroup prepared : preparedGroups) {
                if (prepared.atlasLayoutGeneration() != layoutGeneration) {
                    staleGroups++;
                    staleCommands += Math.max(0, prepared.commandCount());
                }
            }
            if (staleGroups <= 0) {
                return false;
            }
            mdiStalePreparedGroups += staleGroups;
            mdiStalePreparedCommands += staleCommands;
            currentFrameMdiStalePreparedGroups += staleGroups;
            currentFrameMdiStalePreparedCommands += staleCommands;
            logMdiStalePreparedGroups(preparedGroups, phase, layoutGeneration, staleGroups, staleCommands);
            return true;
        }

        private void logMdiStalePreparedGroups(List<MdiPreparedGroup> preparedGroups, String phase,
                int layoutGeneration, int staleGroups, int staleCommands) {
            if (!HbmMdiRenderDiag.shouldLogDispatchSummary()) {
                return;
            }
            HbmMdiRenderDiag.logBannerOnce();
            long gameTime = currentClientGameTime();
            HbmNtm.LOGGER.warn(
                    "Legacy OBJ MDI stale prepared groups gameTime={} phase={} staleGroups={} staleCommands={} atlasGeneration={}",
                    gameTime < 0L ? "?" : Long.toString(gameTime), phase, staleGroups, staleCommands,
                    layoutGeneration);
            if (!HbmMdiRenderDiag.isVerboseSubdrawsEnabled()) {
                return;
            }
            for (MdiPreparedGroup prepared : preparedGroups) {
                if (prepared.atlasLayoutGeneration() == layoutGeneration) {
                    continue;
                }
                HbmNtm.LOGGER.warn(
                        "Legacy OBJ MDI stale group kind={} renderMode={} preparedGeneration={} atlasGeneration={} commands={} instances={}",
                        prepared.key().kind(), prepared.key().renderMode(), prepared.atlasLayoutGeneration(),
                        layoutGeneration, prepared.commandCount(), prepared.instanceCount());
                for (MdiSubDraw subDraw : prepared.subDraws()) {
                    HbmNtm.LOGGER.warn(
                            "Legacy OBJ MDI stale subdraw command={} kind={} part={} firstVertex={} vertexCount={} baseInstance={} instanceCount={}",
                            subDraw.commandIndex(), subDraw.meshKey().kind(), subDraw.meshKey().stablePartKey(),
                            subDraw.firstVertex(), subDraw.vertexCount(), subDraw.baseInstance(),
                            subDraw.instanceCount());
                }
            }
        }

        private boolean allMdiShadersReady(boolean needsTexturedShader, boolean needsUntexturedShader) {
            return (!needsTexturedShader || HbmOptimizedRenderShaders.blockLitInstancedShader() != null)
                    && (!needsUntexturedShader
                            || HbmOptimizedRenderShaders.blockUntexturedInstancedShader() != null);
        }

        private void drawMdiPreparedGroup(MdiPreparedGroup prepared, Matrix4f projectionMatrix,
                int pendingBatchCount, int droppedNoSlotCount, HbmRenderFrameFlags.Snapshot flags) {
            boolean untextured = prepared.key().kind() == GpuMeshKind.UNTEXTURED;
            RenderType renderType = untextured
                    ? LegacyUntexturedQuadRenderer.type(prepared.key().renderMode(), 255,
                            VertexFormat.Mode.TRIANGLES)
                    : prepared.key().renderMode().renderType(prepared.key().textureLocation(),
                            VertexFormat.Mode.TRIANGLES);
            OptimizedDrawStateGuard stateGuard = OptimizedDrawStateGuard.snapshot(this, true);
            boolean renderStateSet = false;
            boolean multiDraw = false;
            int drawCalls = prepared.commandCount();
            ShaderInstance shader = null;
            boolean drawSubmitted = false;
            int submittedCommandCount = 0;
            try {
                renderType.setupRenderState();
                renderStateSet = true;
                if (untextured) {
                    RenderSystem.setShader(HbmOptimizedRenderShaders::blockUntexturedInstancedShader);
                } else {
                    RenderSystem.setShader(HbmOptimizedRenderShaders::blockLitInstancedShader);
                }
                shader = RenderSystem.getShader();
                if (shader == null) {
                    throw new IllegalStateException("No legacy OBJ instanced shader bound for MDI");
                }
                setupOptimizedInstancedShader(shader, !untextured, projectionMatrix,
                        prepared.key().textureLocation());
                RenderSystem.setupShaderLights(shader);
                shader.apply();
                prepared.key().renderMode().applyBlendStateAfterShader();
                if (!untextured) {
                    HbmRenderFrameLight.bindBlockLitSamplerTextures(shader, prepared.key().textureLocation());
                }
                OptimizedDrawStateGuard.setPrimitiveRestart(false);
                HbmGlVaoSafety.bindVertexArray(mdiAtlas.vaoId());
                mdiAtlas.enableVertexAttribArraysOnBoundVao();
                long indirectWindowOffset = mdiAtlas.uploadPreparedGroup(prepared, flags);
                barrierMdiIndirectCommandsIfAvailable();
                boolean canMultiDraw = mdiCoreMultiDrawElementsIndirectSupported
                        || mdiArbMultiDrawElementsIndirectSupported;
                boolean canSingleDraw = mdiCoreDrawElementsIndirectSupported
                        || mdiArbDrawElementsIndirectSupported;
                if (canMultiDraw) {
                    if (mdiCoreMultiDrawElementsIndirectSupported) {
                        GL43.glMultiDrawElementsIndirect(GL11.GL_TRIANGLES, GL11.GL_UNSIGNED_INT, indirectWindowOffset, prepared.commandCount(),
                                MdiPreparedGroup.COMMAND_STRIDE_BYTES);
                    } else {
                        ARBMultiDrawIndirect.glMultiDrawElementsIndirect(GL11.GL_TRIANGLES, GL11.GL_UNSIGNED_INT, indirectWindowOffset,
                                prepared.commandCount(), MdiPreparedGroup.COMMAND_STRIDE_BYTES);
                    }
                    drawSubmitted = true;
                    submittedCommandCount = prepared.commandCount();
                    multiDraw = true;
                    drawCalls = 1;
                } else if (canSingleDraw) {
                    for (int i = 0; i < prepared.commandCount(); i++) {
                        long commandOffset = indirectWindowOffset + (long) i * MdiPreparedGroup.COMMAND_STRIDE_BYTES;
                        if (mdiCoreDrawElementsIndirectSupported) {
                            GL40.glDrawElementsIndirect(GL11.GL_TRIANGLES, GL11.GL_UNSIGNED_INT, commandOffset);
                        } else {
                            ARBDrawIndirect.glDrawElementsIndirect(GL11.GL_TRIANGLES, GL11.GL_UNSIGNED_INT, commandOffset);
                        }
                        drawSubmitted = true;
                        submittedCommandCount = i + 1;
                    }
                } else {
                    throw new IllegalStateException("Draw elements indirect unavailable during MDI dispatch");
                }
                recordMdiDraw(drawCalls, prepared.commandCount(), multiDraw, prepared.key().renderMode());
                logMdiDispatchDiagnostics(prepared, multiDraw ? "MULTI" : "IND_LOOP", drawCalls,
                        pendingBatchCount, droppedNoSlotCount);
            } catch (RuntimeException exception) {
                if (!multiDraw && submittedCommandCount > 0 && submittedCommandCount < prepared.commandCount()) {
                    recordMdiDraw(submittedCommandCount, submittedCommandCount, false, prepared.key().renderMode());
                }
                throw new MdiPreparedGroupDrawException(exception, drawSubmitted, submittedCommandCount);
            } finally {
                if (shader != null) {
                    try {
                        shader.clear();
                    } catch (RuntimeException exception) {
                        HbmNtm.LOGGER.debug("Failed to clear legacy OBJ MDI shader after draw", exception);
                    }
                }
                if (renderStateSet) {
                    try {
                        renderType.clearRenderState();
                    } catch (RuntimeException exception) {
                        HbmNtm.LOGGER.debug("Failed to clear legacy OBJ MDI render state after draw", exception);
                    }
                }
                try {
                    stateGuard.close();
                } catch (RuntimeException exception) {
                    HbmNtm.LOGGER.debug("Failed to restore legacy OBJ MDI draw state", exception);
                }
            }
        }

        private void recordMdiPartialDrawFailure() {
            mdiPartialDrawFailures++;
            currentFrameMdiPartialDrawFailures++;
        }

        private void disableMdiDispatchAfterFailure() {
            if (mdiDispatchDisabled) {
                return;
            }
            mdiDispatchDisabled = true;
            mdiDispatchDisableEvents++;
            currentFrameMdiDispatchDisableEvents++;
        }

        private void recordMdiAtlasRepackFailure() {
            mdiAtlasRepackFailures++;
            currentFrameMdiAtlasRepackFailures++;
        }

        private void recordMdiAtlasInitFailure() {
            mdiAtlasInitFailures++;
            currentFrameMdiAtlasInitFailures++;
        }

        private static List<InstancedBatch> submittedMdiBatches(MdiPreparedGroup prepared,
                int submittedCommandCount) {
            int count = Math.max(0, Math.min(submittedCommandCount, prepared.batches().size()));
            if (count <= 0) {
                return List.of();
            }
            return prepared.batches().subList(0, count);
        }

        private static List<InstancedBatch> submittedMdiBatches(List<MdiPreparedGroup> preparedGroups,
                int completedGroups, MdiPreparedGroup failedGroup, int submittedCommandCount) {
            int completed = Math.max(0, Math.min(completedGroups, preparedGroups.size()));
            List<InstancedBatch> submittedInFailedGroup = submittedMdiBatches(failedGroup, submittedCommandCount);
            if (completed <= 0) {
                return submittedInFailedGroup;
            }
            List<InstancedBatch> submitted = new ArrayList<>(completed + submittedInFailedGroup.size());
            for (int i = 0; i < completed; i++) {
                submitted.addAll(preparedGroups.get(i).batches());
            }
            submitted.addAll(submittedInFailedGroup);
            return submitted;
        }

        private void barrierMdiIndirectCommandsIfAvailable() {
            if (!mdiCommandMemoryBarrierSupported) {
                return;
            }
            try {
                GL42.glMemoryBarrier(GL42.GL_COMMAND_BARRIER_BIT);
            } catch (RuntimeException ignored) {
                // Optional command-fetch barrier; unsupported drivers use the existing dispatch path.
            }
        }

        private static final class OptimizedDrawStateGuard implements AutoCloseable {
            private final ExperimentalGpuPreparedRenderBackend owner;
            private final int previousVao;
            private final int previousArrayBuffer;
            private final int previousDrawIndirectBuffer;
            private final int previousActiveTexture;
            private final boolean restoreDrawIndirectBuffer;
            private final boolean previousCullEnabled;
            private final boolean previousDepthTestEnabled;
            private final boolean previousDepthMask;
            private final int previousDepthFunc;
            private final boolean previousBlendEnabled;
            private final int previousBlendSrcRgb;
            private final int previousBlendDstRgb;
            private final int previousBlendSrcAlpha;
            private final int previousBlendDstAlpha;
            private final boolean previousPrimitiveRestartEnabled;

            private OptimizedDrawStateGuard(ExperimentalGpuPreparedRenderBackend owner,
                    boolean includeDrawIndirectBuffer) {
                this.owner = owner;
                this.previousVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
                this.previousArrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
                this.previousActiveTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
                this.restoreDrawIndirectBuffer = includeDrawIndirectBuffer;
                this.previousDrawIndirectBuffer = includeDrawIndirectBuffer
                        ? GL11.glGetInteger(GL40.GL_DRAW_INDIRECT_BUFFER_BINDING)
                        : 0;
                this.previousCullEnabled = GL11.glIsEnabled(GL11.GL_CULL_FACE);
                this.previousDepthTestEnabled = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
                this.previousDepthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
                this.previousDepthFunc = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
                this.previousBlendEnabled = GL11.glIsEnabled(GL11.GL_BLEND);
                this.previousBlendSrcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
                this.previousBlendDstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
                this.previousBlendSrcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
                this.previousBlendDstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
                this.previousPrimitiveRestartEnabled = isPrimitiveRestartEnabled();
            }

            private static OptimizedDrawStateGuard snapshot(ExperimentalGpuPreparedRenderBackend owner,
                    boolean includeDrawIndirectBuffer) {
                return new OptimizedDrawStateGuard(owner, includeDrawIndirectBuffer);
            }

            @Override
            public void close() {
                Throwable failure = null;
                failure = restoreStep(failure, () -> setPrimitiveRestart(previousPrimitiveRestartEnabled));
                if (restoreDrawIndirectBuffer) {
                    failure = restoreStep(failure,
                            () -> GL15.glBindBuffer(GL40.GL_DRAW_INDIRECT_BUFFER, previousDrawIndirectBuffer));
                }
                failure = restoreStep(failure, () -> GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, previousArrayBuffer));
                failure = restoreStep(failure, () -> HbmGlVaoSafety.bindVertexArray(previousVao));
                failure = restoreStep(failure, () -> {
                    if (previousCullEnabled) {
                        RenderSystem.enableCull();
                    } else {
                        RenderSystem.disableCull();
                    }
                });
                failure = restoreStep(failure, () -> {
                    if (previousDepthTestEnabled) {
                        RenderSystem.enableDepthTest();
                    } else {
                        RenderSystem.disableDepthTest();
                    }
                });
                failure = restoreStep(failure, () -> RenderSystem.depthMask(previousDepthMask));
                failure = restoreStep(failure, () -> RenderSystem.depthFunc(previousDepthFunc));
                failure = restoreStep(failure, () -> RenderSystem.blendFuncSeparate(previousBlendSrcRgb,
                        previousBlendDstRgb, previousBlendSrcAlpha, previousBlendDstAlpha));
                failure = restoreStep(failure, () -> {
                    if (previousBlendEnabled) {
                        RenderSystem.enableBlend();
                    } else {
                        RenderSystem.disableBlend();
                    }
                });
                failure = restoreStep(failure, () -> RenderSystem.setShader(GameRenderer::getRendertypeSolidShader));
                failure = restoreStep(failure, () -> RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_BLOCKS));
                failure = restoreStep(failure, () -> RenderSystem.activeTexture(previousActiveTexture));
                if (failure != null) {
                    owner.recordOptimizedDrawStateRestoreFailure();
                    HbmNtm.LOGGER.error("Legacy OBJ optimized draw state restore failed", failure);
                }
            }

            private static Throwable restoreStep(Throwable failure, Runnable action) {
                try {
                    action.run();
                } catch (Throwable throwable) {
                    if (failure == null) {
                        return throwable;
                    }
                    failure.addSuppressed(throwable);
                }
                return failure;
            }

            private static boolean isPrimitiveRestartEnabled() {
                try {
                    return GL11.glIsEnabled(GL31.GL_PRIMITIVE_RESTART);
                } catch (RuntimeException ignored) {
                    return false;
                }
            }

            private static void setPrimitiveRestart(boolean enabled) {
                try {
                    if (enabled) {
                        GL11.glEnable(GL31.GL_PRIMITIVE_RESTART);
                    } else {
                        GL11.glDisable(GL31.GL_PRIMITIVE_RESTART);
                    }
                } catch (RuntimeException ignored) {
                    // Optional GL state on this path; keep the draw/fallback decision elsewhere.
                }
            }
        }

        private static int totalInstances(List<InstancedBatch> batches) {
            int total = 0;
            for (InstancedBatch batch : batches) {
                total += batch.instances().size();
            }
            return total;
        }

        private void coalesceDuplicateInstancedInstances(List<InstancedBatch> batches) {
            long removed = 0L;
            Set<InstancedInstance> seen = instancedDuplicateScratch;
            try {
                for (int i = 0; i < batches.size(); i++) {
                    removed += batches.get(i).removeDuplicateInstances(seen, instancedDuplicateFilter);
                }
            } finally {
                seen.clear();
            }
            if (removed <= 0L) {
                return;
            }
            instancedDuplicateInstances += removed;
            currentFrameInstancedDuplicateInstances += removed;
            if (HbmClientConfig.renderBackendDiagnostics()) {
                HbmNtm.LOGGER.debug("Coalesced {} duplicate legacy OBJ instanced submissions in current frame",
                        removed);
            }
        }

        private void coalesceDuplicateIrisCompanionInstances(List<IrisCompanionQueuedBatch> batches) {
            long removed = 0L;
            Set<IrisCompanionQueuedInstance> seen = irisCompanionDuplicateScratch;
            try {
                for (IrisCompanionQueuedBatch batch : batches) {
                    removed += batch.removeDuplicateInstances(seen);
                }
            } finally {
                seen.clear();
            }
            if (removed <= 0L) {
                return;
            }
            irisQueuedDuplicateInstances += removed;
            currentFrameIrisQueuedDuplicateInstances += removed;
            if (HbmClientConfig.renderBackendDiagnostics()) {
                HbmNtm.LOGGER.debug("Coalesced {} duplicate legacy OBJ Iris companion submissions in current frame",
                        removed);
            }
        }

        private static void sortInstancedTailBatches(List<InstancedBatch> batches) {
            int previousPriority = 0;
            int normalAlphaBatches = 0;
            boolean needsBatchSort = false;
            for (InstancedBatch batch : batches) {
                int priority = instancedTailPriority(batch.renderMode());
                if (priority < previousPriority) {
                    needsBatchSort = true;
                }
                previousPriority = priority;
                if (isInstancedNormalAlphaMode(batch.renderMode())) {
                    normalAlphaBatches++;
                }
            }
            if (normalAlphaBatches > 1) {
                needsBatchSort = true;
            }
            if (needsBatchSort) {
                batches.sort((left, right) -> {
                    int leftPriority = instancedTailPriority(left.renderMode());
                    int rightPriority = instancedTailPriority(right.renderMode());
                    if (leftPriority != rightPriority) {
                        return Integer.compare(leftPriority, rightPriority);
                    }
                    if (isInstancedNormalAlphaMode(left.renderMode())) {
                        return Float.compare(right.maxSortDepthSq(), left.maxSortDepthSq());
                    }
                    return 0;
                });
            }
            if (normalAlphaBatches > 0) {
                for (InstancedBatch batch : batches) {
                    if (isInstancedNormalAlphaMode(batch.renderMode())) {
                        batch.sortBackToFront();
                    }
                }
            }
        }

        private void recordMdiFallback(int eligibleBatches) {
            mdiFallbackFlushes++;
            mdiFallbackBatches += eligibleBatches;
            currentFrameMdiFallbackFlushes++;
            currentFrameMdiFallbackBatches += eligibleBatches;
        }

        private void recordMdiFallback(int eligibleBatches, List<InstancedBatch> batches,
                RenderBackendFallbackReason reason, String path) {
            recordMdiFallback(eligibleBatches, batches, reason, path, totalInstances(batches));
        }

        private void recordMdiFallback(int eligibleBatches, List<InstancedBatch> batches,
                RenderBackendFallbackReason reason, String path, int instances) {
            recordMdiFallback(eligibleBatches);
            recordMdiFallbackDetail(reason, path, batches, instances);
        }

        private void recordMdiFallbackDetail(RenderBackendFallbackReason reason, String path,
                List<InstancedBatch> batches, int instances) {
            lastGpuFallbackReason = reason == null ? RenderBackendFallbackReason.NONE : reason;
            lastGpuFallbackDetail = fallbackDetail(path, lastGpuFallbackReason, batches, instances);
        }

        private void recordMdiDraw(int drawCalls, int commandCount, boolean multiDraw,
                LegacyTexturedRenderMode renderMode) {
            int safeDrawCalls = Math.max(1, drawCalls);
            mdiDrawCalls += safeDrawCalls;
            mdiIndirectCommands += commandCount;
            currentFrameMdiDrawCalls += safeDrawCalls;
            currentFrameMdiIndirectCommands += commandCount;
            instancedDrawCalls += safeDrawCalls;
            currentFrameInstancedDrawCalls += safeDrawCalls;
            gpuDrawCalls += safeDrawCalls;
            currentFrameGpuDrawCalls += safeDrawCalls;
            if (isInstancedAdditiveMode(renderMode)) {
                mdiAdditiveDrawCalls += safeDrawCalls;
                mdiAdditiveIndirectCommands += commandCount;
                currentFrameMdiAdditiveDrawCalls += safeDrawCalls;
                currentFrameMdiAdditiveIndirectCommands += commandCount;
                instancedAdditiveDrawCalls += safeDrawCalls;
                currentFrameInstancedAdditiveDrawCalls += safeDrawCalls;
            }
            if (multiDraw) {
                mdiMultiDrawCalls++;
                currentFrameMdiMultiDrawCalls++;
            }
        }

        private void logMdiDispatchDiagnostics(MdiPreparedGroup prepared, String mode, int drawCalls,
                int pendingBatchCount, int droppedNoSlotCount) {
            if (!HbmMdiRenderDiag.shouldLogDispatchSummary()) {
                return;
            }
            HbmMdiRenderDiag.logBannerOnce();
            long gameTime = currentClientGameTime();
            String message = String.format(Locale.ROOT,
                    "Legacy OBJ MDI dispatch gameTime=%s mode=%s drawCalls=%d draws=%d/%d droppedNoSlot=%d commands=%d instances=%d atlasParts=%d atlasCapacityBytes=%d kind=%s renderMode=%s",
                    gameTime < 0L ? "?" : Long.toString(gameTime),
                    mode,
                    Math.max(1, drawCalls),
                    prepared.commandCount(),
                    Math.max(0, pendingBatchCount),
                    Math.max(0, droppedNoSlotCount),
                    prepared.commandCount(),
                    prepared.instanceCount(),
                    mdiAtlas.partCount(),
                    mdiAtlas.byteCapacity(),
                    prepared.key().kind(),
                    prepared.key().renderMode());
            HbmNtm.LOGGER.info(message);
            boolean verbose = HbmMdiRenderDiag.isVerboseSubdrawsEnabled();
            if (!verbose) {
                return;
            }
            for (MdiSubDraw subDraw : prepared.subDraws()) {
                String subDrawMessage = String.format(Locale.ROOT,
                        "Legacy OBJ MDI subdraw command=%d kind=%s part=%s sourceMode=%s sourceVertices=%d firstVertex=%d vertexCount=%d baseInstance=%d instanceCount=%d firstIndex=%d indexCount=%d",
                        subDraw.commandIndex(),
                        subDraw.meshKey().kind(),
                        subDraw.meshKey().stablePartKey(),
                        subDraw.meshKey().sourceMode(),
                        subDraw.meshKey().sourceVertices(),
                        subDraw.firstVertex(),
                        subDraw.vertexCount(),
                        subDraw.baseInstance(),
                        subDraw.instanceCount(), subDraw.firstIndex(), subDraw.indexCount());
                HbmNtm.LOGGER.info(subDrawMessage);
            }
        }

        private static long currentClientGameTime() {
            try {
                Minecraft minecraft = Minecraft.getInstance();
                return minecraft.level == null ? -1L : minecraft.level.getGameTime();
            } catch (RuntimeException ignored) {
                return -1L;
            }
        }

        private void recordMdiAdditiveEligible(int additiveBatches) {
            if (additiveBatches <= 0) {
                return;
            }
            mdiAdditiveEligibleBatches += additiveBatches;
            currentFrameMdiAdditiveEligibleBatches += additiveBatches;
        }

        private void recordMdiAdditiveFallback(int additiveBatches) {
            if (additiveBatches <= 0) {
                return;
            }
            mdiAdditiveFallbackBatches += additiveBatches;
            currentFrameMdiAdditiveFallbackBatches += additiveBatches;
        }

        private void recordMdiNoSlot(List<InstancedBatch> batches) {
            int batchCount = 0;
            int instanceCount = 0;
            int additiveBatchCount = 0;
            int additiveInstanceCount = 0;
            for (InstancedBatch batch : batches) {
                if (!batch.instances().isEmpty()) {
                    batchCount++;
                    instanceCount += batch.instances().size();
                    if (isInstancedAdditiveMode(batch.renderMode())) {
                        additiveBatchCount++;
                        additiveInstanceCount += batch.instances().size();
                    }
                }
            }
            if (batchCount <= 0) {
                return;
            }
            recordMdiFallbackDetail(RenderBackendFallbackReason.MDI_NO_SLOT, "mdi-no-slot",
                    batches, instanceCount);
            mdiNoSlotBatches += batchCount;
            mdiNoSlotInstances += instanceCount;
            currentFrameMdiNoSlotBatches += batchCount;
            currentFrameMdiNoSlotInstances += instanceCount;
            if (additiveBatchCount > 0) {
                mdiAdditiveNoSlotBatches += additiveBatchCount;
                mdiAdditiveNoSlotInstances += additiveInstanceCount;
                currentFrameMdiAdditiveNoSlotBatches += additiveBatchCount;
                currentFrameMdiAdditiveNoSlotInstances += additiveInstanceCount;
            }
        }

        private boolean mdiAvailable() {
            ensureMdiCapabilities();
            return !mdiDispatchDisabled && mdiDrawIndirectSupported && mdiBaseInstanceSupported;
        }

        private void ensureMdiCapabilities() {
            if (mdiCapsResolved) {
                return;
            }
            synchronized (this) {
                if (mdiCapsResolved) {
                    return;
                }
                try {
                    GLCapabilities capabilities = HbmInstancedGlCompat.currentCapabilities();
                    if (capabilities == null) {
                        return;
                    }
                    boolean coreDrawIndirect = capabilities.glDrawElementsIndirect != 0L;
                    boolean arbDrawIndirect = capabilities.GL_ARB_draw_indirect;
                    boolean coreMultiDrawIndirect = capabilities.glMultiDrawElementsIndirect != 0L;
                    boolean arbMultiDrawIndirect = capabilities.GL_ARB_multi_draw_indirect;
                    boolean singleDrawIndirect = coreDrawIndirect || arbDrawIndirect;
                    boolean multiDrawIndirect = coreMultiDrawIndirect || arbMultiDrawIndirect;
                    mdiDrawIndirectSupported = singleDrawIndirect || multiDrawIndirect;
                    mdiMultiDrawIndirectSupported = multiDrawIndirect;
                    mdiBaseInstanceSupported = capabilities.glDrawElementsInstancedBaseVertexBaseInstance != 0L
                            || capabilities.GL_ARB_base_instance;
                    mdiCoreDrawElementsIndirectSupported = coreDrawIndirect;
                    mdiArbDrawElementsIndirectSupported = arbDrawIndirect;
                    mdiCoreMultiDrawElementsIndirectSupported = coreMultiDrawIndirect;
                    mdiArbMultiDrawElementsIndirectSupported = arbMultiDrawIndirect;
                    mdiCommandMemoryBarrierSupported = capabilities.glMemoryBarrier != 0L;
                } catch (RuntimeException exception) {
                    clearMdiCapabilityCache();
                }
                mdiCapsResolved = true;
            }
        }

        private void clearMdiCapabilityCache() {
            mdiCapsResolved = false;
            mdiDrawIndirectSupported = false;
            mdiMultiDrawIndirectSupported = false;
            mdiBaseInstanceSupported = false;
            mdiCoreDrawElementsIndirectSupported = false;
            mdiArbDrawElementsIndirectSupported = false;
            mdiCoreMultiDrawElementsIndirectSupported = false;
            mdiArbMultiDrawElementsIndirectSupported = false;
            mdiCommandMemoryBarrierSupported = false;
        }

        private boolean drawParticleInstances(PreparedBatch source, boolean smoothing, ResourceLocation texture,
                MultiBufferSource.BufferSource buffer, List<? extends ParticleInstance> instances) {
            // The same scratch space used by immediate ordered runs. Nothing from this
            // invocation is retained in the block-entity queue or a later camera pass.
            InstancedBatch batch = orderedInstanceBatch;
            if (batch.mesh() != null) return false;
            InstancedInstanceArena arena = orderedInstanceArena;
            try {
                InstancedMesh mesh = instancedMeshFor(source, VertexFormat.Mode.TRIANGLES,
                        smoothing, GpuMeshKind.TEXTURED, null, source.triangleVertices());
                batch.prepare(mesh, texture, LegacyTexturedRenderMode.CUTOUT_NO_CULL);
                for (int i = 0; i < instances.size(); i++) {
                    ParticleInstance instance = instances.get(i);
                    int rgb = instance.particleTint();
                    int light = instance.particleLight();
                    batch.addInstance(arena.add(instance.particlePose(), buffer, light, OverlayTexture.NO_OVERLAY,
                            rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, 255, UvTransform.DEFAULT, 1,
                            LegacyRenderLighting.SlicedLightProbe.uniform(light), false));
                }
                // Engine rotation is outside each camera-relative pose. Fold it into
                // projection once for the entire run, preserving local normal lighting.
                Matrix4f projection = new Matrix4f(RenderSystem.getProjectionMatrix()).mul(RenderSystem.getModelViewMatrix());
                return drawInstancedBatch(batch, projection);
            } catch (InstancedBatchDrawException error) {
                // Never re-emit an already submitted slice on drivers with small instance limits.
                drawInstancedCpuFallback(batch, RenderBackendFallbackReason.INSTANCING_DRAW_FAILED,
                        error.fallbackStartIndex());
                buffer.endBatch(batch.renderMode().renderType(texture, VertexFormat.Mode.TRIANGLES));
                return true;
            } catch (RuntimeException error) {
                HbmNtm.LOGGER.debug("Could not prepare particle instances for {}", texture, error);
                return false;
            } finally {
                batch.reset();
                arena.release();
            }
        }

        private boolean drawInstancedBatch(InstancedBatch batch, Matrix4f projectionMatrix) {
            HbmRenderFrameFlags.Snapshot flags = HbmRenderFrameFlags.current();
            boolean untextured = batch.mesh().key().kind() == GpuMeshKind.UNTEXTURED;
            ShaderInstance shader = untextured
                    ? HbmOptimizedRenderShaders.blockUntexturedInstancedShader()
                    : HbmOptimizedRenderShaders.blockLitInstancedShader();
            if (shader == null) {
                recordInstancedFallback(RenderBackendFallbackReason.INSTANCING_SHADER_UNAVAILABLE,
                        batch.instances().size(), batch.renderMode(),
                        fallbackDetail("instanced-shader", RenderBackendFallbackReason.INSTANCING_SHADER_UNAVAILABLE,
                                batch, batch.instances().size()));
                return false;
            }
            InstancedMesh mesh = batch.mesh();
            int instanceCount = batch.instances().size();
            int maxInstancesPerDraw = Math.max(1, flags.maxInstancedInstancesPerDraw());
            if (instanceCount > maxInstancesPerDraw) {
                recordInstancedOverflow(instanceCount, maxInstancesPerDraw, batch.renderMode());
            }
            RenderType renderType = untextured
                    ? LegacyUntexturedQuadRenderer.type(batch.renderMode(), 255, VertexFormat.Mode.TRIANGLES)
                    : batch.renderMode().renderType(batch.textureLocation(), VertexFormat.Mode.TRIANGLES);
            OptimizedDrawStateGuard stateGuard = OptimizedDrawStateGuard.snapshot(this, false);
            boolean renderStateSet = false;
            ShaderInstance boundShader = null;
            int submittedInstances = 0;
            try {
                renderType.setupRenderState();
                renderStateSet = true;
                if (untextured) {
                    RenderSystem.setShader(HbmOptimizedRenderShaders::blockUntexturedInstancedShader);
                } else {
                    RenderSystem.setShader(HbmOptimizedRenderShaders::blockLitInstancedShader);
                }
                boundShader = RenderSystem.getShader();
                if (boundShader == null) {
                    throw new IllegalStateException("No legacy OBJ instanced shader bound");
                }
                setupOptimizedInstancedShader(boundShader, !untextured, projectionMatrix, batch.textureLocation());
                RenderSystem.setupShaderLights(boundShader);
                boundShader.apply();
                batch.renderMode().applyBlendStateAfterShader();
                if (!untextured) {
                    HbmRenderFrameLight.bindBlockLitSamplerTextures(boundShader, batch.textureLocation());
                }
                HbmGlVaoSafety.bindVertexArray(mesh.vaoId());
                mesh.enableVertexAttribArraysOnBoundVao();
                OptimizedDrawStateGuard.setPrimitiveRestart(false);
                GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, mesh.instanceVboId());
                for (int start = 0; start < instanceCount; start += maxInstancesPerDraw) {
                    int end = Math.min(start + maxInstancesPerDraw, instanceCount);
                    ByteBuffer instanceBytes = instancedSliceBytes(batch, start, end);
                    uploadInstancedSliceToBoundVbo(mesh, instanceBytes, flags);
                    HbmInstancedGlCompat.drawElementsInstanced(GL11.GL_TRIANGLES, mesh.indexCount(),
                            GL11.GL_UNSIGNED_INT, 0L, end - start);
                    submittedInstances = end;
                    recordInstancedDrawCall(batch.renderMode());
                }
            } catch (RuntimeException exception) {
                throw new InstancedBatchDrawException(exception, submittedInstances);
            } finally {
                if (boundShader != null) {
                    try {
                        boundShader.clear();
                    } catch (RuntimeException exception) {
                        HbmNtm.LOGGER.debug("Failed to clear legacy OBJ instanced shader after draw", exception);
                    }
                }
                if (renderStateSet) {
                    try {
                        renderType.clearRenderState();
                    } catch (RuntimeException exception) {
                        HbmNtm.LOGGER.debug("Failed to clear legacy OBJ instanced render state after draw", exception);
                    }
                }
                try {
                    stateGuard.close();
                } catch (RuntimeException exception) {
                    HbmNtm.LOGGER.debug("Failed to restore legacy OBJ instanced draw state", exception);
                }
            }
            return true;
        }

        private void uploadInstancedSliceToBoundVbo(InstancedMesh mesh, ByteBuffer instanceBytes,
                HbmRenderFrameFlags.Snapshot flags) {
            int requiredBytes = instanceBytes.limit();
            int capacityBytes = mesh.instanceCapacityBytes().get();
            if (capacityBytes < requiredBytes) {
                capacityBytes = instancedVboTargetCapacityBytes(requiredBytes, capacityBytes);
                GL15.glBufferData(GL15.GL_ARRAY_BUFFER, (long) capacityBytes, GL15.GL_STREAM_DRAW);
                mesh.instanceCapacityBytes().set(capacityBytes);
            } else if (flags.instanceVboOrphanBeforeUpload()) {
                GL15.glBufferData(GL15.GL_ARRAY_BUFFER, (long) capacityBytes, GL15.GL_STREAM_DRAW);
            }
            GL15.glBufferSubData(GL15.GL_ARRAY_BUFFER, 0L, instanceBytes);
        }

        private static int instancedVboTargetCapacityBytes(int requiredBytes, int currentCapacityBytes) {
            int minimumBytes = 64 * InstancedInstance.FLOATS * 4;
            int targetBytes = Math.max(minimumBytes, currentCapacityBytes > 0 ? currentCapacityBytes : minimumBytes);
            while (targetBytes < requiredBytes && targetBytes < (1 << 30)) {
                targetBytes <<= 1;
            }
            return Math.max(targetBytes, requiredBytes);
        }

        private void setupOptimizedInstancedShader(ShaderInstance shader, boolean textured,
                Matrix4f projectionMatrix, ResourceLocation baseTexture) {
            Uniform entityModel = shader.getUniform("EntityModel");
            if (entityModel != null) {
                boolean entity = HbmRenderFrameFlags.isEntityModelScope();
                entityModel.set(entity ? 1 : 0);
                if (entity) {
                    shader.safeGetUniform("IViewRotMat").set(RenderSystem.getInverseViewRotationMatrix());
                    shader.safeGetUniform("FogShape").set(RenderSystem.getShaderFogShape().getIndex());
                    shader.safeGetUniform("ColorModulator").set(RenderSystem.getShaderColor());
                }
            }
            if (textured) {
                HbmRenderFrameLight.prepareBlockLitSamplers(shader, baseTexture);
            }
            updateOptimizedUniformCache(shader);
            updateOptimizedUniformValueOwner(shader);
            Matrix4f resolvedProjection = projectionMatrix != null ? projectionMatrix
                    : RenderSystem.getProjectionMatrix();
            if (optimizedProjMatUniform != null) {
                setOptimizedProjectionUniformIfChanged(optimizedProjMatUniform, resolvedProjection);
            } else if (shader.PROJECTION_MATRIX != null) {
                setOptimizedProjectionUniformIfChanged(shader.PROJECTION_MATRIX, resolvedProjection);
            }
            if (optimizedModelViewUniform != null) {
                setOptimizedIdentityModelViewUniformIfNeeded(optimizedModelViewUniform);
            } else if (shader.MODEL_VIEW_MATRIX != null) {
                setOptimizedIdentityModelViewUniformIfNeeded(shader.MODEL_VIEW_MATRIX);
            }
            if (optimizedFogStartUniform != null) {
                setOptimizedFogStartUniformIfChanged(RenderSystem.getShaderFogStart());
            }
            if (optimizedFogEndUniform != null) {
                setOptimizedFogEndUniformIfChanged(RenderSystem.getShaderFogEnd());
            }
            if (optimizedFogColorUniform != null) {
                float[] color = RenderSystem.getShaderFogColor();
                setOptimizedFogColorUniformIfChanged(color);
            }
            if (optimizedFadeAlphaUniform != null) {
                setOptimizedFadeAlphaOneUniformIfNeeded();
            }
        }

        private void updateOptimizedUniformCache(ShaderInstance shader) {
            int program = shader == null ? -1 : shader.getId();
            long generation = HbmShaderCompatibilityDetector.pipelineGeneration();
            if (optimizedUniformShader == shader
                    && optimizedUniformProgram == program
                    && optimizedUniformPipelineGeneration == generation
                    && optimizedUniformShader != null) {
                return;
            }
            optimizedUniformShader = shader;
            optimizedUniformProgram = program;
            optimizedUniformPipelineGeneration = generation;
            optimizedProjMatUniform = shader == null ? null : shader.getUniform("ProjMat");
            optimizedModelViewUniform = shader == null ? null : shader.getUniform("ModelViewMat");
            optimizedFogStartUniform = shader == null ? null : shader.getUniform("FogStart");
            optimizedFogEndUniform = shader == null ? null : shader.getUniform("FogEnd");
            optimizedFogColorUniform = shader == null ? null : shader.getUniform("FogColor");
            optimizedFadeAlphaUniform = shader == null ? null : shader.getUniform("FadeAlpha");
        }

        private void updateOptimizedUniformValueOwner(ShaderInstance shader) {
            int program = shader == null ? -1 : shader.getId();
            long generation = HbmShaderCompatibilityDetector.pipelineGeneration();
            if (optimizedUniformValueShader == shader
                    && optimizedUniformValueProgram == program
                    && optimizedUniformValuePipelineGeneration == generation
                    && optimizedUniformValueShader != null) {
                return;
            }
            optimizedUniformValueShader = shader;
            optimizedUniformValueProgram = program;
            optimizedUniformValuePipelineGeneration = generation;
            clearOptimizedUniformValueCache();
        }

        private void setOptimizedProjectionUniformIfChanged(Uniform uniform, Matrix4f projectionMatrix) {
            if (!optimizedProjectionUniformValid || !optimizedLastProjectionMatrix.equals(projectionMatrix)) {
                uniform.set(projectionMatrix);
                optimizedLastProjectionMatrix.set(projectionMatrix);
                optimizedProjectionUniformValid = true;
            }
        }

        private void setOptimizedIdentityModelViewUniformIfNeeded(Uniform uniform) {
            if (!optimizedModelViewIdentityUniformValid) {
                uniform.set(OPTIMIZED_SHADER_IDENTITY);
                optimizedModelViewIdentityUniformValid = true;
            }
        }

        private void setOptimizedFogStartUniformIfChanged(float fogStart) {
            if (!optimizedFogStartUniformValid
                    || Float.floatToIntBits(optimizedLastFogStart) != Float.floatToIntBits(fogStart)) {
                optimizedFogStartUniform.set(fogStart);
                optimizedLastFogStart = fogStart;
                optimizedFogStartUniformValid = true;
            }
        }

        private void setOptimizedFogEndUniformIfChanged(float fogEnd) {
            if (!optimizedFogEndUniformValid
                    || Float.floatToIntBits(optimizedLastFogEnd) != Float.floatToIntBits(fogEnd)) {
                optimizedFogEndUniform.set(fogEnd);
                optimizedLastFogEnd = fogEnd;
                optimizedFogEndUniformValid = true;
            }
        }

        private void setOptimizedFogColorUniformIfChanged(float[] color) {
            int red = Float.floatToIntBits(color[0]);
            int green = Float.floatToIntBits(color[1]);
            int blue = Float.floatToIntBits(color[2]);
            int alpha = Float.floatToIntBits(color[3]);
            if (!optimizedFogColorUniformValid
                    || optimizedLastFogColorRed != red
                    || optimizedLastFogColorGreen != green
                    || optimizedLastFogColorBlue != blue
                    || optimizedLastFogColorAlpha != alpha) {
                optimizedFogColorUniform.set(color[0], color[1], color[2], color[3]);
                optimizedLastFogColorRed = red;
                optimizedLastFogColorGreen = green;
                optimizedLastFogColorBlue = blue;
                optimizedLastFogColorAlpha = alpha;
                optimizedFogColorUniformValid = true;
            }
        }

        private void setOptimizedFadeAlphaOneUniformIfNeeded() {
            if (!optimizedFadeAlphaOneUniformValid) {
                optimizedFadeAlphaUniform.set(1.0F);
                optimizedFadeAlphaOneUniformValid = true;
            }
        }

        private void clearOptimizedUniformValueCache() {
            optimizedProjectionUniformValid = false;
            optimizedModelViewIdentityUniformValid = false;
            optimizedFogStartUniformValid = false;
            optimizedFogEndUniformValid = false;
            optimizedFogColorUniformValid = false;
            optimizedFadeAlphaOneUniformValid = false;
            optimizedLastFogStart = 0.0F;
            optimizedLastFogEnd = 0.0F;
            optimizedLastFogColorRed = Integer.MIN_VALUE;
            optimizedLastFogColorGreen = Integer.MIN_VALUE;
            optimizedLastFogColorBlue = Integer.MIN_VALUE;
            optimizedLastFogColorAlpha = Integer.MIN_VALUE;
        }

        private ByteBuffer instancedSliceBytes(InstancedBatch batch, int start, int end) {
            int requiredBytes = (end - start) * InstancedInstance.FLOATS * 4;
            ByteBuffer instanceBytes = ensureInstancedUploadScratch(requiredBytes);
            long baseAddress = MemoryUtil.memAddress(instanceBytes);
            for (int i = start; i < end; i++) {
                batch.instances().get(i).write(baseAddress + (long) (i - start) * InstancedInstance.FLOATS * 4L);
            }
            instanceBytes.position(requiredBytes);
            instanceBytes.flip();
            return instanceBytes;
        }

        private ByteBuffer ensureInstancedUploadScratch(int requiredBytes) {
            int capacity = Math.max(requiredBytes, InstancedInstance.FLOATS * 4);
            ByteBuffer scratch = instancedUploadScratch;
            if (scratch == null || scratch.capacity() < capacity) {
                freeNativeScratch(scratch, "legacy OBJ instanced upload scratch resize");
                scratch = MemoryUtil.memAlloc(capacity).order(ByteOrder.nativeOrder());
                instancedUploadScratch = scratch;
            }
            scratch.clear();
            return scratch;
        }

        private void clearInstancedUploadScratch() {
            ByteBuffer scratch = instancedUploadScratch;
            instancedUploadScratch = null;
            freeNativeScratch(scratch, "legacy OBJ instanced upload scratch clear");
        }

        private static void freeNativeScratch(ByteBuffer scratch, String context) {
            if (scratch == null) {
                return;
            }
            try {
                MemoryUtil.memFree((Buffer) scratch);
            } catch (RuntimeException exception) {
                HbmNtm.LOGGER.debug("Failed to free {}", context, exception);
            }
        }

        private void recordInstancedDrawCall(LegacyTexturedRenderMode renderMode) {
            instancedDrawCalls++;
            currentFrameInstancedDrawCalls++;
            gpuDrawCalls++;
            currentFrameGpuDrawCalls++;
            if (isInstancedAdditiveMode(renderMode)) {
                instancedAdditiveDrawCalls++;
                currentFrameInstancedAdditiveDrawCalls++;
            }
        }

        private void recordInstancedOverflow(int instances, int maxInstancesPerDraw,
                LegacyTexturedRenderMode renderMode) {
            int overflow = Math.max(0, instances - Math.max(1, maxInstancesPerDraw));
            if (overflow <= 0) {
                return;
            }
            instancedOverflowBatches++;
            instancedOverflowInstances += overflow;
            currentFrameInstancedOverflowBatches++;
            currentFrameInstancedOverflowInstances += overflow;
            if (isInstancedAdditiveMode(renderMode)) {
                instancedAdditiveOverflowBatches++;
                instancedAdditiveOverflowInstances += overflow;
                currentFrameInstancedAdditiveOverflowBatches++;
                currentFrameInstancedAdditiveOverflowInstances += overflow;
            }
        }

        private void drawInstancedCpuFallback(InstancedBatch batch, RenderBackendFallbackReason reason) {
            drawInstancedCpuFallback(batch, reason, 0);
        }

        private void drawInstancedCpuFallback(InstancedBatch batch, RenderBackendFallbackReason reason,
                int startIndex) {
            InstancedMesh mesh = batch.mesh();
            int start = clampedFallbackStart(batch, startIndex);
            int fallbackCount = batch.instances().size() - start;
            if (fallbackCount <= 0) {
                return;
            }
            VertexConsumer consumer = null;
            MultiBufferSource activeBuffer = null;
            boolean untextured = mesh.key().kind() == GpuMeshKind.UNTEXTURED;
            RenderType renderType = untextured
                    ? LegacyUntexturedQuadRenderer.type(batch.renderMode(), 255, mesh.sourceMode())
                    : batch.renderMode().renderType(batch.textureLocation(), mesh.sourceMode());
            TextureAtlasSprite sprite = mesh.key().sprite();
            for (int i = start; i < batch.instances().size(); i++) {
                InstancedInstance fallback = batch.instances().get(i);
                if (consumer == null || fallback.buffer() != activeBuffer) {
                    activeBuffer = fallback.buffer();
                    consumer = fallback.buffer().getBuffer(renderType);
                }
                int fadedAlpha = fadedAlpha(fallback.alpha(), fallback.fadeAlpha());
                if (untextured) {
                    emitPreparedVerticesUntextured(mesh.sourceVertices(), consumer, fallback.position(),
                            fallback.red(), fallback.green(), fallback.blue(), fadedAlpha);
                } else if (sprite == null) {
                    emitPreparedVertices(mesh.sourceVertices(), consumer, fallback.position(), fallback.normal(),
                            fallback.packedLight(), fallback.packedOverlay(), fallback.red(), fallback.green(),
                            fallback.blue(), fadedAlpha, false, mesh.key().smoothing(), fallback.uvTransform());
                } else {
                    emitPreparedVerticesWithSprite(mesh.sourceVertices(), sprite, consumer, fallback.position(),
                            fallback.normal(), fallback.packedLight(), fallback.packedOverlay(), fallback.red(),
                            fallback.green(), fallback.blue(), fadedAlpha, false, false,
                            fallback.uvTransform());
                }
            }
            recordGpuFallback(reason, mesh.sourceVertices().size() * fallbackCount,
                    fallbackDetail("instanced-cpu", reason, batch, fallbackCount));
        }

        private static int instancedFallbackCount(InstancedBatch batch, int startIndex) {
            int start = clampedFallbackStart(batch, startIndex);
            return Math.max(0, batch.instances().size() - start);
        }

        private static int clampedFallbackStart(InstancedBatch batch, int startIndex) {
            return Math.max(0, Math.min(startIndex, batch.instances().size()));
        }

        private static int fadedAlpha(int alpha, float fadeAlpha) {
            float clampedFade = clampedFadeAlpha(fadeAlpha);
            return Mth.clamp(Math.round(alpha * clampedFade), 0, 255);
        }

        private static void setIrisCompanionFadeAlpha(ShaderInstance shader, float fadeAlpha) {
            Uniform uniform = shader == null ? null : shader.getUniform("FadeAlpha");
            if (uniform != null) {
                uniform.set(clampedFadeAlpha(fadeAlpha));
            }
        }

        private static float clampedFadeAlpha(float fadeAlpha) {
            return Float.isFinite(fadeAlpha) ? Mth.clamp(fadeAlpha, 0.0F, 1.0F) : 1.0F;
        }

        private void recordGpuFallback(RenderBackendFallbackReason reason, int vertices) {
            recordGpuFallback(reason, vertices, null);
        }

        private void recordGpuFallback(RenderBackendFallbackReason reason, int vertices, String detail) {
            if (vertices <= 0) {
                return;
            }
            lastGpuFallbackReason = reason == null ? RenderBackendFallbackReason.NONE : reason;
            lastGpuFallbackDetail = sanitizeFallbackDetail(detail);
            gpuFallbackBatches++;
            gpuFallbackVertices += vertices;
            currentFrameGpuFallbackBatches++;
            currentFrameGpuFallbackVertices += vertices;
        }

        private void recordIrisFallback(RenderBackendFallbackReason reason, int vertices) {
            recordIrisFallback(reason, vertices, null);
        }

        private void recordIrisFallback(RenderBackendFallbackReason reason, int vertices, String detail) {
            if (vertices <= 0) {
                return;
            }
            lastGpuFallbackReason = reason == null ? RenderBackendFallbackReason.NONE : reason;
            lastGpuFallbackDetail = sanitizeFallbackDetail(detail);
            irisFallbackBatches++;
            irisFallbackVertices += vertices;
            currentFrameIrisFallbackBatches++;
            currentFrameIrisFallbackVertices += vertices;
        }

        private void clearIrisCompanionFallback() {
            lastIrisCompanionFallbackReason = RenderBackendFallbackReason.NONE;
        }

        private RenderBackendFallbackReason irisCompanionFallbackReason(
                RenderBackendFallbackReason defaultReason) {
            return lastIrisCompanionFallbackReason == RenderBackendFallbackReason.NONE
                    ? defaultReason
                    : lastIrisCompanionFallbackReason;
        }

        private void recordIrisCompanionFallback(RenderBackendFallbackReason reason, int vertices,
                String detail) {
            lastIrisCompanionFallbackReason = reason == null ? RenderBackendFallbackReason.NONE : reason;
            recordIrisFallback(reason, vertices, detail);
        }

        private void recordIrisQueuedFallback(int instances) {
            if (instances <= 0) {
                return;
            }
            irisQueuedFallbackBatches++;
            irisQueuedFallbackInstances += instances;
            currentFrameIrisQueuedFallbackBatches++;
            currentFrameIrisQueuedFallbackInstances += instances;
        }

        private void recordIrisLightmapStorageFailure() {
            irisLightmapStorageFailures++;
            currentFrameIrisLightmapStorageFailures++;
        }

        private void recordIrisLightmapSlotReuse() {
            irisLightmapSlotReuses++;
            currentFrameIrisLightmapSlotReuses++;
        }

        private void recordIrisLightmapSlotUpload() {
            irisLightmapSlotUploads++;
            currentFrameIrisLightmapSlotUploads++;
        }

        private void recordIrisLightmapStagingFallback() {
            irisLightmapStagingFallbacks++;
            currentFrameIrisLightmapStagingFallbacks++;
        }

        private void recordIrisShaderAttributeCacheHit() {
            irisShaderAttributeCacheHits++;
            currentFrameIrisShaderAttributeCacheHits++;
        }

        private void recordIrisShaderAttributeCacheMiss() {
            irisShaderAttributeCacheMisses++;
            currentFrameIrisShaderAttributeCacheMisses++;
        }

        private void recordIrisShaderAttributeGenerationInvalidation() {
            irisShaderAttributeGenerationInvalidations++;
            currentFrameIrisShaderAttributeGenerationInvalidations++;
        }

        private void recordIrisShaderAttributePrimedSkip() {
            irisShaderAttributePrimedSkips++;
            currentFrameIrisShaderAttributePrimedSkips++;
        }

        private void recordIrisShaderAttributeVaoBindFailure() {
            irisShaderAttributeVaoBindFailures++;
            currentFrameIrisShaderAttributeVaoBindFailures++;
        }

        private void clearInstancedQueueFallback() {
            lastInstancedQueueFallbackReason = RenderBackendFallbackReason.NONE;
        }

        private RenderBackendFallbackReason instancedQueueFallbackReason(
                RenderBackendFallbackReason defaultReason) {
            return lastInstancedQueueFallbackReason == RenderBackendFallbackReason.NONE
                    ? defaultReason
                    : lastInstancedQueueFallbackReason;
        }

        private void recordInstancedQueueFallback(RenderBackendFallbackReason reason, int instances,
                LegacyTexturedRenderMode renderMode, String detail) {
            lastInstancedQueueFallbackReason = reason == null ? RenderBackendFallbackReason.NONE : reason;
            recordInstancedFallback(reason, instances, renderMode, detail);
        }

        private void recordInstancedFallback(RenderBackendFallbackReason reason, int instances) {
            recordInstancedFallback(reason, instances, false);
        }

        private void recordInstancedFallback(RenderBackendFallbackReason reason, int instances, String detail) {
            recordInstancedFallback(reason, instances, false, detail);
        }

        private void recordInstancedFallback(RenderBackendFallbackReason reason, int instances,
                LegacyTexturedRenderMode renderMode) {
            recordInstancedFallback(reason, instances, renderMode, null);
        }

        private void recordInstancedFallback(RenderBackendFallbackReason reason, int instances,
                LegacyTexturedRenderMode renderMode, String detail) {
            recordInstancedFallback(reason, instances, isInstancedAdditiveMode(renderMode), detail);
        }

        private void recordInstancedFallback(RenderBackendFallbackReason reason, int instances, boolean additive) {
            recordInstancedFallback(reason, instances, additive, null);
        }

        private void recordInstancedFallback(RenderBackendFallbackReason reason, int instances, boolean additive,
                String detail) {
            if (instances <= 0) {
                return;
            }
            lastGpuFallbackReason = reason == null ? RenderBackendFallbackReason.NONE : reason;
            lastGpuFallbackDetail = sanitizeFallbackDetail(detail);
            instancedFallbackBatches++;
            instancedFallbackInstances += instances;
            currentFrameInstancedFallbackBatches++;
            currentFrameInstancedFallbackInstances += instances;
            if (additive) {
                instancedAdditiveFallbackBatches++;
                instancedAdditiveFallbackInstances += instances;
                currentFrameInstancedAdditiveFallbackBatches++;
                currentFrameInstancedAdditiveFallbackInstances += instances;
            }
        }

        private static String fallbackDetail(String path, RenderBackendFallbackReason reason, PreparedBatch batch,
                ResourceLocation textureLocation, LegacyTexturedRenderMode renderMode, int instances) {
            return fallbackDetail(path, reason, batch.stableKey(), textureLocation, renderMode, batch.vertexCount(),
                    instances);
        }

        private static String fallbackDetail(String path, RenderBackendFallbackReason reason, InstancedBatch batch,
                int instances) {
            InstancedMeshKey key = batch.mesh().key();
            return fallbackDetail(path, reason, key.stablePartKey(), batch.textureLocation(), batch.renderMode(),
                    key.sourceVertices(), instances);
        }

        private static String fallbackDetail(String path, RenderBackendFallbackReason reason,
                List<InstancedBatch> batches, int instances) {
            if (batches == null || batches.isEmpty()) {
                return fallbackDetail(path, reason, "none", InventoryMenu.BLOCK_ATLAS,
                        LegacyTexturedRenderMode.CUTOUT_NO_CULL, 0, instances);
            }
            InstancedBatch batch = batches.get(0);
            InstancedMeshKey key = batch.mesh().key();
            return fallbackDetail(path, reason, key.stablePartKey(), batch.textureLocation(), batch.renderMode(),
                    key.sourceVertices(), instances);
        }

        private static String fallbackDetail(String path, RenderBackendFallbackReason reason,
                IrisCompanionQueuedBatch batch, int instances) {
            IrisCompanionQueueKey key = batch.key();
            return fallbackDetail(path, reason, key.stablePartKey(), key.textureLocation(), key.renderMode(),
                    batch.sourceVertices().size(), instances);
        }

        private static String fallbackDetail(String path, RenderBackendFallbackReason reason,
                String stablePartKey, ResourceLocation textureLocation, LegacyTexturedRenderMode renderMode,
                int vertices, int instances) {
            return sanitizeFallbackDetail(path + "{reason=" + reason
                    + ",part=" + stablePartKey
                    + ",texture=" + textureLocation
                    + ",mode=" + renderMode
                    + ",vertices=" + vertices
                    + ",instances=" + instances + "}");
        }

        private static String sanitizeFallbackDetail(String detail) {
            if (detail == null || detail.isBlank()) {
                return NO_FALLBACK_DETAIL;
            }
            String compact = detail.replace('\r', ' ').replace('\n', ' ').replace('\t', ' ').trim();
            if (compact.isEmpty()) {
                return NO_FALLBACK_DETAIL;
            }
            return compact.length() <= MAX_FALLBACK_DETAIL_LENGTH
                    ? compact
                    : compact.substring(0, MAX_FALLBACK_DETAIL_LENGTH - 3) + "...";
        }

        private void recordInstancedAdditiveFallback(int instances) {
            if (instances <= 0) {
                return;
            }
            instancedAdditiveFallbackBatches++;
            instancedAdditiveFallbackInstances += instances;
            currentFrameInstancedAdditiveFallbackBatches++;
            currentFrameInstancedAdditiveFallbackInstances += instances;
        }

        @Override
        public void clear(RenderBackendClearReason reason) {
            clearOrderedAlpha();
            pendingMachineOverlays.clear();
            pendingMachineCutout = null;
            if (RenderSystem.isOnRenderThread()) {
                GUI_BUFFERED_MESH_CACHE.clear();
            } else {
                RenderSystem.recordRenderCall(GUI_BUFFERED_MESH_CACHE::clear);
            }
            HbmIrisRenderBatch.invalidateCaches();
            List<GpuMesh> toClose;
            List<IrisCompanionMesh> irisToClose;
            List<InstancedMesh> instancedToClose;
            synchronized (meshes) {
                toClose = new ArrayList<>(meshes.values());
                meshes.clear();
                failedKeys.clear();
                gpuBufferBytes.set(0L);
            }
            synchronized (irisMeshes) {
                irisToClose = new ArrayList<>(irisMeshes.values());
                irisToClose.addAll(irisDynamicMeshPool);
                irisToClose.addAll(irisTransientFlushMeshes);
                irisDynamicMeshPool.clear();
                irisTransientFlushMeshes.clear();
                irisDynamicMeshPoolBytes = 0L;
                irisDynamicMeshPoolGeneration++;
                irisMeshes.clear();
                failedIrisKeys.clear();
                irisMeshBytes.set(0L);
            }
            synchronized (instancedMeshes) {
                instancedToClose = new ArrayList<>(instancedMeshes.values());
                instancedMeshes.clear();
                failedInstancedKeys.clear();
                instancedMeshKeys.clear();
                irisCompanionQueueKeys.clear();
                clearLastInstancedMesh();
                clearPendingInstancedBatches();
                instancedBatchLookup.reset();
                instancedBatchArena.clear();
                instancedInstanceArena.clear();
                orderedInstanceArena.clear();
                orderedInstanceBatch.reset();
                instancedDuplicateFilter.clear();
                discardPendingIrisCompanionBatches();
                irisCompanionInstancePool.clear();
                lastIrisRenderBatchKey = null;
                clearInstancedUploadScratch();
            }
            closeLater(toClose);
            closeIrisLater(irisToClose);
            closeInstancedLater(instancedToClose);
            clearOptimizedUniformCache();
            clearMdiCapabilityCache();
            mdiDispatchDisabled = false;
            mdiAtlas.resetLater();
            cpuFallback.clear(reason);
        }

        private void clearOptimizedUniformCache() {
            optimizedUniformShader = null;
            optimizedUniformProgram = -1;
            optimizedUniformPipelineGeneration = -1L;
            optimizedProjMatUniform = null;
            optimizedModelViewUniform = null;
            optimizedFogStartUniform = null;
            optimizedFogEndUniform = null;
            optimizedFogColorUniform = null;
            optimizedFadeAlphaUniform = null;
            optimizedUniformValueShader = null;
            optimizedUniformValueProgram = -1;
            optimizedUniformValuePipelineGeneration = -1L;
            clearOptimizedUniformValueCache();
        }

        @Override
        public void invalidateIrisCompanionShaderAttributeCaches() {
            synchronized (irisMeshes) {
                for (IrisCompanionMesh mesh : irisMeshes.values()) {
                    if (mesh.invalidateShaderAttributeCache()) {
                        recordIrisShaderAttributeGenerationInvalidation();
                    }
                }
                for (IrisCompanionMesh mesh : irisDynamicMeshPool) {
                    if (mesh.invalidateShaderAttributeCache()) {
                        recordIrisShaderAttributeGenerationInvalidation();
                    }
                }
            }
        }

        @Override
        public void flush(RenderBackendFlushStage stage) {
            flush(stage, null);
        }

        @Override
        public void flush(RenderBackendFlushStage stage, Matrix4f projectionMatrix) {
            if (stage == RenderBackendFlushStage.AFTER_ENTITIES
                    || stage == RenderBackendFlushStage.AFTER_BLOCK_ENTITIES || stage == RenderBackendFlushStage.MANUAL) {
                long startedNanos = System.nanoTime();
                boolean presentAllowed = recordOptimizedFlushAttempt(stage);
                if (presentAllowed) {
                    try {
                        HbmIrisRenderBatch.closePersistentIfActive();
                        Matrix4f resolvedProjection = null;
                        OrderedOpaqueTarget cutout = pendingMachineCutout;
                        pendingMachineCutout = null;
                        if (cutout != null && !pendingIrisCompanionBatches.isEmpty()) {
                            HbmRenderFrameCulling.runWithMachineRendererSubmissionScope(cutout.scope,
                                    () -> cutout.buffer.endBatch(cutout.type));
                        }
                        if (!pendingIrisCompanionBatches.isEmpty()) {
                            resolvedProjection = resolveProjectionMatrix(projectionMatrix);
                            flushIrisCompanionBatches(resolvedProjection);
                        }
                        HbmIrisRenderBatch.closePersistentIfActive();
                        if (!pendingInstancedBatches.isEmpty()) {
                            if (resolvedProjection == null) {
                                resolvedProjection = resolveProjectionMatrix(projectionMatrix);
                            }
                            flushInstancedBatches(resolvedProjection);
                        }
                        flushMachineOverlays();
                        flushOrderedAlphaTail();
                    } catch (Throwable throwable) {
                        discardPendingBackendFlush(stage, throwable);
                    } finally {
                        recordOptimizedFlushDuration(System.nanoTime() - startedNanos);
                    }
                } else {
                    try {
                        HbmIrisRenderBatch.closePersistentIfActive();
                    } catch (Throwable closeFailure) {
                        HbmNtm.LOGGER.error("Legacy OBJ Iris/Oculus batch close after duplicate present skip failed",
                                closeFailure);
                    }
                }
            }
            try {
                cpuFallback.flush(stage);
            } catch (Throwable throwable) {
                HbmNtm.LOGGER.error("Legacy OBJ CPU fallback flush failed at {}", stage, throwable);
            }
        }

        private static Matrix4f resolveProjectionMatrix(Matrix4f projectionMatrix) {
            return projectionMatrix != null ? projectionMatrix : RenderSystem.getProjectionMatrix();
        }

        private boolean recordOptimizedFlushAttempt(RenderBackendFlushStage stage) {
            optimizedFlushCalls++;
            long previousFrameFlushes = currentFrameOptimizedFlushCalls++;
            long previousStageFlushes = switch (stage) {
                case AFTER_ENTITIES -> currentFrameOptimizedAfterEntityPresents++;
                case AFTER_BLOCK_ENTITIES -> currentFrameOptimizedAfterBlockEntityPresents++;
                default -> previousFrameFlushes - currentFrameOptimizedAfterEntityPresents
                        - currentFrameOptimizedAfterBlockEntityPresents;
            };
            if (previousStageFlushes > 0L) {
                optimizedDuplicateFlushCalls++;
                currentFrameOptimizedDuplicateFlushCalls++;
            }
            if ((stage == RenderBackendFlushStage.AFTER_BLOCK_ENTITIES
                    || stage == RenderBackendFlushStage.AFTER_ENTITIES) && previousStageFlushes > 0L) {
                optimizedDuplicatePresentSkips++;
                currentFrameOptimizedDuplicatePresentSkips++;
                return false;
            }
            return true;
        }

        private void recordOptimizedFlushDuration(long nanos) {
            if (nanos <= 0L) {
                return;
            }
            optimizedFlushNanos += nanos;
            currentFrameOptimizedFlushNanos += nanos;
        }

        private void recordOptimizedDrawStateRestoreFailure() {
            optimizedDrawStateRestoreFailures++;
            currentFrameOptimizedDrawStateRestoreFailures++;
        }

        private void discardPendingBackendFlush(RenderBackendFlushStage stage, Throwable throwable) {
            PENDING_ORDERED_ALPHA.clear();
            pendingMachineOverlays.clear();
            pendingMachineCutout = null;
            HbmNtm.LOGGER.error(
                    "Legacy OBJ render backend flush failed at {}; discarding pending instanced/companion batches",
                    stage, throwable);
            clearPendingInstancedBatches();
            instancedBatchArena.release();
            instancedInstanceArena.release();
            discardPendingIrisCompanionBatches();
            try {
                HbmIrisRenderBatch.closePersistentIfActive();
            } catch (Throwable closeFailure) {
                HbmNtm.LOGGER.error("Legacy OBJ Iris/Oculus batch close after flush failure failed", closeFailure);
            }
        }

        private void discardStaleOptimizedQueuesAtFrameEnd() {
            pendingMachineOverlays.clear();
            pendingMachineCutout = null;
            if (pendingInstancedBatches.isEmpty() && pendingIrisCompanionBatches.isEmpty()) {
                return;
            }
            int instancedBatches = pendingInstancedBatches.size();
            long instancedInstances = countPendingInstancedInstances();
            int irisBatches = pendingIrisCompanionBatches.size();
            long irisInstances = countPendingIrisCompanionInstances();

            clearPendingInstancedBatches();
            instancedBatchArena.release();
            instancedInstanceArena.release();
            discardPendingIrisCompanionBatches();
            staleInstancedBatches += instancedBatches;
            staleInstancedInstances += instancedInstances;
            staleIrisCompanionBatches += irisBatches;
            staleIrisCompanionInstances += irisInstances;
            currentFrameStaleInstancedBatches += instancedBatches;
            currentFrameStaleInstancedInstances += instancedInstances;
            currentFrameStaleIrisCompanionBatches += irisBatches;
            currentFrameStaleIrisCompanionInstances += irisInstances;

            String message = String.format(Locale.ROOT,
                    "Legacy OBJ render backend discarded stale frame-end queues: instanced=%d/%d, irisCompanion=%d/%d",
                    instancedBatches, instancedInstances, irisBatches, irisInstances);
            if (HbmClientConfig.renderBackendDiagnostics()) {
                HbmNtm.LOGGER.warn(message);
            } else {
                HbmNtm.LOGGER.debug(message);
            }
        }

        private long countPendingInstancedInstances() {
            long instances = 0L;
            for (InstancedBatch batch : pendingInstancedBatches.values()) {
                instances += batch.instances().size();
            }
            return instances;
        }

        private long countPendingIrisCompanionInstances() {
            long instances = 0L;
            for (IrisCompanionQueuedBatch batch : pendingIrisCompanionBatches.values()) {
                instances += batch.instances().size();
            }
            return instances;
        }

        @Override
        public void recordCpuFallback(RenderBackendFallbackReason fallback, int vertices) {
            cpuFallback.recordCpuFallback(fallback, vertices);
        }

        @Override
        public void endFrame() {
            PENDING_ORDERED_ALPHA.clear();
            discardStaleOptimizedQueuesAtFrameEnd();
            lastFrameInstancedQueuedBatches = currentFrameInstancedQueuedBatches;
            currentFrameInstancedQueuedBatches = 0L;
            lastFrameInstancedQueuedInstances = currentFrameInstancedQueuedInstances;
            currentFrameInstancedQueuedInstances = 0L;
            lastFrameInstancedDrawCalls = currentFrameInstancedDrawCalls;
            currentFrameInstancedDrawCalls = 0L;
            lastFrameInstancedFallbackBatches = currentFrameInstancedFallbackBatches;
            currentFrameInstancedFallbackBatches = 0L;
            lastFrameInstancedFallbackInstances = currentFrameInstancedFallbackInstances;
            currentFrameInstancedFallbackInstances = 0L;
            lastFrameInstancedOverflowBatches = currentFrameInstancedOverflowBatches;
            currentFrameInstancedOverflowBatches = 0L;
            lastFrameInstancedOverflowInstances = currentFrameInstancedOverflowInstances;
            currentFrameInstancedOverflowInstances = 0L;
            lastFrameInstancedDuplicateInstances = currentFrameInstancedDuplicateInstances;
            currentFrameInstancedDuplicateInstances = 0L;
            lastFrameOptimizedFlushCalls = currentFrameOptimizedFlushCalls;
            currentFrameOptimizedFlushCalls = 0L;
            lastFrameOptimizedDuplicateFlushCalls = currentFrameOptimizedDuplicateFlushCalls;
            currentFrameOptimizedDuplicateFlushCalls = 0L;
            lastFrameOptimizedDuplicatePresentSkips = currentFrameOptimizedDuplicatePresentSkips;
            currentFrameOptimizedDuplicatePresentSkips = 0L;
            currentFrameOptimizedAfterBlockEntityPresents = 0L;
            currentFrameOptimizedAfterEntityPresents = 0L;
            lastFrameOptimizedFlushNanos = currentFrameOptimizedFlushNanos;
            currentFrameOptimizedFlushNanos = 0L;
            lastFrameOptimizedDrawStateRestoreFailures = currentFrameOptimizedDrawStateRestoreFailures;
            currentFrameOptimizedDrawStateRestoreFailures = 0L;
            lastFrameStaleInstancedBatches = currentFrameStaleInstancedBatches;
            currentFrameStaleInstancedBatches = 0L;
            lastFrameStaleInstancedInstances = currentFrameStaleInstancedInstances;
            currentFrameStaleInstancedInstances = 0L;
            lastFrameStaleIrisCompanionBatches = currentFrameStaleIrisCompanionBatches;
            currentFrameStaleIrisCompanionBatches = 0L;
            lastFrameStaleIrisCompanionInstances = currentFrameStaleIrisCompanionInstances;
            currentFrameStaleIrisCompanionInstances = 0L;
            lastFrameInstancedAdditiveQueuedBatches = currentFrameInstancedAdditiveQueuedBatches;
            currentFrameInstancedAdditiveQueuedBatches = 0L;
            lastFrameInstancedAdditiveQueuedInstances = currentFrameInstancedAdditiveQueuedInstances;
            currentFrameInstancedAdditiveQueuedInstances = 0L;
            lastFrameInstancedAdditiveDrawCalls = currentFrameInstancedAdditiveDrawCalls;
            currentFrameInstancedAdditiveDrawCalls = 0L;
            lastFrameInstancedAdditiveFallbackBatches = currentFrameInstancedAdditiveFallbackBatches;
            currentFrameInstancedAdditiveFallbackBatches = 0L;
            lastFrameInstancedAdditiveFallbackInstances = currentFrameInstancedAdditiveFallbackInstances;
            currentFrameInstancedAdditiveFallbackInstances = 0L;
            lastFrameInstancedAdditiveOverflowBatches = currentFrameInstancedAdditiveOverflowBatches;
            currentFrameInstancedAdditiveOverflowBatches = 0L;
            lastFrameInstancedAdditiveOverflowInstances = currentFrameInstancedAdditiveOverflowInstances;
            currentFrameInstancedAdditiveOverflowInstances = 0L;
            lastFrameMdiEligibleFlushes = currentFrameMdiEligibleFlushes;
            currentFrameMdiEligibleFlushes = 0L;
            lastFrameMdiEligibleBatches = currentFrameMdiEligibleBatches;
            currentFrameMdiEligibleBatches = 0L;
            lastFrameMdiFallbackFlushes = currentFrameMdiFallbackFlushes;
            currentFrameMdiFallbackFlushes = 0L;
            lastFrameMdiFallbackBatches = currentFrameMdiFallbackBatches;
            currentFrameMdiFallbackBatches = 0L;
            lastFrameMdiDrawCalls = currentFrameMdiDrawCalls;
            currentFrameMdiDrawCalls = 0L;
            lastFrameMdiMultiDrawCalls = currentFrameMdiMultiDrawCalls;
            currentFrameMdiMultiDrawCalls = 0L;
            lastFrameMdiIndirectCommands = currentFrameMdiIndirectCommands;
            currentFrameMdiIndirectCommands = 0L;
            lastFrameMdiNoSlotBatches = currentFrameMdiNoSlotBatches;
            currentFrameMdiNoSlotBatches = 0L;
            lastFrameMdiNoSlotInstances = currentFrameMdiNoSlotInstances;
            currentFrameMdiNoSlotInstances = 0L;
            lastFrameMdiPartialDrawFailures = currentFrameMdiPartialDrawFailures;
            currentFrameMdiPartialDrawFailures = 0L;
            lastFrameMdiStalePreparedGroups = currentFrameMdiStalePreparedGroups;
            currentFrameMdiStalePreparedGroups = 0L;
            lastFrameMdiStalePreparedCommands = currentFrameMdiStalePreparedCommands;
            currentFrameMdiStalePreparedCommands = 0L;
            lastFrameMdiDispatchDisableEvents = currentFrameMdiDispatchDisableEvents;
            currentFrameMdiDispatchDisableEvents = 0L;
            lastFrameMdiAtlasRepackFailures = currentFrameMdiAtlasRepackFailures;
            currentFrameMdiAtlasRepackFailures = 0L;
            lastFrameMdiAtlasInitFailures = currentFrameMdiAtlasInitFailures;
            currentFrameMdiAtlasInitFailures = 0L;
            lastFrameMdiAdditiveEligibleBatches = currentFrameMdiAdditiveEligibleBatches;
            currentFrameMdiAdditiveEligibleBatches = 0L;
            lastFrameMdiAdditiveFallbackBatches = currentFrameMdiAdditiveFallbackBatches;
            currentFrameMdiAdditiveFallbackBatches = 0L;
            lastFrameMdiAdditiveDrawCalls = currentFrameMdiAdditiveDrawCalls;
            currentFrameMdiAdditiveDrawCalls = 0L;
            lastFrameMdiAdditiveIndirectCommands = currentFrameMdiAdditiveIndirectCommands;
            currentFrameMdiAdditiveIndirectCommands = 0L;
            lastFrameMdiAdditiveNoSlotBatches = currentFrameMdiAdditiveNoSlotBatches;
            currentFrameMdiAdditiveNoSlotBatches = 0L;
            lastFrameMdiAdditiveNoSlotInstances = currentFrameMdiAdditiveNoSlotInstances;
            currentFrameMdiAdditiveNoSlotInstances = 0L;
            lastFrameGpuDrawCalls = currentFrameGpuDrawCalls;
            currentFrameGpuDrawCalls = 0L;
            lastFrameGpuFallbackBatches = currentFrameGpuFallbackBatches;
            currentFrameGpuFallbackBatches = 0L;
            lastFrameGpuFallbackVertices = currentFrameGpuFallbackVertices;
            currentFrameGpuFallbackVertices = 0L;
            lastFrameIrisEligibleBatches = currentFrameIrisEligibleBatches;
            currentFrameIrisEligibleBatches = 0L;
            lastFrameIrisDrawCalls = currentFrameIrisDrawCalls;
            currentFrameIrisDrawCalls = 0L;
            lastFrameIrisShadowDrawCalls = currentFrameIrisShadowDrawCalls;
            currentFrameIrisShadowDrawCalls = 0L;
            lastFrameIrisFallbackBatches = currentFrameIrisFallbackBatches;
            currentFrameIrisFallbackBatches = 0L;
            lastFrameIrisFallbackVertices = currentFrameIrisFallbackVertices;
            currentFrameIrisFallbackVertices = 0L;
            lastFrameIrisLightmapStorageFailures = currentFrameIrisLightmapStorageFailures;
            currentFrameIrisLightmapStorageFailures = 0L;
            lastFrameIrisLightmapSlotReuses = currentFrameIrisLightmapSlotReuses;
            currentFrameIrisLightmapSlotReuses = 0L;
            lastFrameIrisLightmapSlotUploads = currentFrameIrisLightmapSlotUploads;
            currentFrameIrisLightmapSlotUploads = 0L;
            lastFrameIrisLightmapStagingFallbacks = currentFrameIrisLightmapStagingFallbacks;
            currentFrameIrisLightmapStagingFallbacks = 0L;
            lastFrameIrisShaderAttributeCacheHits = currentFrameIrisShaderAttributeCacheHits;
            currentFrameIrisShaderAttributeCacheHits = 0L;
            lastFrameIrisShaderAttributeCacheMisses = currentFrameIrisShaderAttributeCacheMisses;
            currentFrameIrisShaderAttributeCacheMisses = 0L;
            lastFrameIrisShaderAttributeGenerationInvalidations =
                    currentFrameIrisShaderAttributeGenerationInvalidations;
            currentFrameIrisShaderAttributeGenerationInvalidations = 0L;
            lastFrameIrisShaderAttributePrimedSkips = currentFrameIrisShaderAttributePrimedSkips;
            currentFrameIrisShaderAttributePrimedSkips = 0L;
            lastFrameIrisShaderAttributeVaoBindFailures = currentFrameIrisShaderAttributeVaoBindFailures;
            currentFrameIrisShaderAttributeVaoBindFailures = 0L;
            lastFrameIrisQueuedBatches = currentFrameIrisQueuedBatches;
            currentFrameIrisQueuedBatches = 0L;
            lastFrameIrisQueuedInstances = currentFrameIrisQueuedInstances;
            currentFrameIrisQueuedInstances = 0L;
            lastFrameIrisQueuedFlushes = currentFrameIrisQueuedFlushes;
            currentFrameIrisQueuedFlushes = 0L;
            lastFrameIrisQueuedDrawCalls = currentFrameIrisQueuedDrawCalls;
            currentFrameIrisQueuedDrawCalls = 0L;
            lastFrameIrisQueuedFallbackBatches = currentFrameIrisQueuedFallbackBatches;
            currentFrameIrisQueuedFallbackBatches = 0L;
            lastFrameIrisQueuedFallbackInstances = currentFrameIrisQueuedFallbackInstances;
            currentFrameIrisQueuedFallbackInstances = 0L;
            lastFrameIrisQueuedDuplicateInstances = currentFrameIrisQueuedDuplicateInstances;
            currentFrameIrisQueuedDuplicateInstances = 0L;
            HbmIrisRenderBatch.endFrame();
            cpuFallback.endFrame();
        }

        @Override
        public RenderBackendSnapshot snapshot() {
            RenderBackendSnapshot cpu = cpuFallback.snapshot();
            boolean experimentalEnabled = HbmRenderFrameFlags.current().experimentalGpuBackendEnabled();
            long totalDrawCalls = cpu.estimatedDrawCalls() + gpuDrawCalls;
            long currentDrawCalls = cpu.currentFrameEstimatedDrawCalls() + currentFrameGpuDrawCalls;
            long lastDrawCalls = cpu.lastFrameEstimatedDrawCalls() + lastFrameGpuDrawCalls;
            return new RenderBackendSnapshot(
                    experimentalEnabled ? "experimental_gpu_mesh_with_cpu_fallback" : cpu.name(),
                    experimentalEnabled,
                    cpu.reloadClearHook(),
                    experimentalEnabled ? CAPABILITIES : cpu.capabilities(),
                    cpu.modelCache(),
                    cpu.groupPreparedBuilds(),
                    cpu.groupPreparedVertices(),
                    cpu.allPreparedBatchBuilds(),
                    cpu.selectionCacheHits(),
                    cpu.selectionCacheMisses(),
                    cpu.selectionCacheClears(),
                    cpu.selectionCacheEmptyBuilds(),
                    cpu.selectionCachePreparedBatchBuilds(),
                    cpu.selectionHandleRefreshes(),
                    cpu.selectionHandleEmptyBuilds(),
                    cpu.selectionHandlePreparedBatchBuilds(),
                    cpu.reloadClears(),
                    cpu.backendClears(),
                    cpu.clientDisconnectClears(),
                    cpu.shaderReloadClears(),
                    cpu.manualClears(),
                    cpu.backendClearGeneration(),
                    cpu.lastClearReason(),
                    cpu.backendFlushes(),
                    cpu.afterBlockEntitiesFlushes(),
                    cpu.manualFlushes(),
                    cpu.backendFlushGeneration(),
                    cpu.lastFlushStage(),
                    cpu.texturedBatches(),
                    cpu.texturedVertices(),
                    cpu.spriteBatches(),
                    cpu.spriteVertices(),
                    cpu.untexturedBatches(),
                    cpu.untexturedVertices(),
                    totalDrawCalls,
                    cpu.texturedDrawCalls() + gpuDrawCalls,
                    cpu.spriteDrawCalls(),
                    cpu.untexturedDrawCalls(),
                    cpu.textureSwitches(),
                    cpu.renderModeSwitches(),
                    cpu.cpuFallbackBatches() + gpuFallbackBatches,
                    cpu.cpuFallbackVertices() + gpuFallbackVertices,
                    cpu.texturedClippedFallbackBatches(),
                    cpu.texturedClippedFallbackVertices(),
                    cpu.untexturedClippedFallbackBatches(),
                    cpu.untexturedClippedFallbackVertices(),
                    lastGpuFallbackReason == RenderBackendFallbackReason.NONE ? cpu.lastFallbackReason() : lastGpuFallbackReason,
                    NO_FALLBACK_DETAIL.equals(lastGpuFallbackDetail) ? cpu.lastFallbackDetail() : lastGpuFallbackDetail,
                    cpu.frameGeneration(),
                    cpu.currentFrameTexturedBatches(),
                    cpu.currentFrameTexturedVertices(),
                    cpu.currentFrameSpriteBatches(),
                    cpu.currentFrameSpriteVertices(),
                    cpu.currentFrameUntexturedBatches(),
                    cpu.currentFrameUntexturedVertices(),
                    cpu.currentFrameCpuFallbackBatches() + currentFrameGpuFallbackBatches,
                    cpu.currentFrameCpuFallbackVertices() + currentFrameGpuFallbackVertices,
                    cpu.currentFrameBackendFlushes(),
                    currentDrawCalls,
                    cpu.currentFrameTextureSwitches(),
                    gpuMeshCount(),
                    gpuBufferBytes.get() + irisMeshBytes.get() + mdiAtlas.byteCapacity(),
                    gpuUploadAttempts.get(),
                    gpuUploadFailures.get(),
                    gpuDrawCalls,
                    gpuFallbackBatches,
                    gpuFallbackVertices,
                    instancedQueuedBatches,
                    instancedQueuedInstances,
                    instancedFlushes,
                    instancedDrawCalls,
                    instancedFallbackBatches,
                    instancedFallbackInstances,
                    instancedOverflowBatches,
                    instancedOverflowInstances,
                    experimentalEnabled && mdiAvailable(),
                    experimentalEnabled && mdiDrawIndirectSupported,
                    experimentalEnabled && mdiMultiDrawIndirectSupported,
                    experimentalEnabled && mdiBaseInstanceSupported,
                    mdiEligibleFlushes,
                    mdiEligibleBatches,
                    mdiFallbackFlushes,
                    mdiFallbackBatches,
                    mdiDrawCalls,
                    mdiMultiDrawCalls,
                    mdiIndirectCommands,
                    mdiAtlas.partCount(),
                    mdiAtlas.byteCapacity(),
                    mdiNoSlotBatches,
                    mdiNoSlotInstances,
                    currentFrameMdiEligibleFlushes,
                    currentFrameMdiEligibleBatches,
                    currentFrameMdiFallbackFlushes,
                    currentFrameMdiFallbackBatches,
                    currentFrameMdiDrawCalls,
                    currentFrameMdiIndirectCommands,
                    currentFrameMdiNoSlotBatches,
                    currentFrameMdiNoSlotInstances,
                    lastFrameMdiEligibleFlushes,
                    lastFrameMdiEligibleBatches,
                    lastFrameMdiFallbackFlushes,
                    lastFrameMdiFallbackBatches,
                    lastFrameMdiDrawCalls,
                    lastFrameMdiIndirectCommands,
                    lastFrameMdiNoSlotBatches,
                    lastFrameMdiNoSlotInstances,
                    currentFrameInstancedQueuedBatches,
                    currentFrameInstancedQueuedInstances,
                    currentFrameInstancedDrawCalls,
                    currentFrameInstancedOverflowBatches,
                    currentFrameInstancedOverflowInstances,
                    lastFrameInstancedQueuedBatches,
                    lastFrameInstancedQueuedInstances,
                    lastFrameInstancedDrawCalls,
                    lastFrameInstancedOverflowBatches,
                    lastFrameInstancedOverflowInstances,
                    currentFrameGpuDrawCalls,
                    currentFrameGpuFallbackBatches,
                    currentFrameGpuFallbackVertices,
                    lastFrameGpuDrawCalls,
                    lastFrameGpuFallbackBatches,
                    lastFrameGpuFallbackVertices,
                    cpu.lastFrameTexturedBatches(),
                    cpu.lastFrameTexturedVertices(),
                    cpu.lastFrameSpriteBatches(),
                    cpu.lastFrameSpriteVertices(),
                    cpu.lastFrameUntexturedBatches(),
                    cpu.lastFrameUntexturedVertices(),
                    cpu.lastFrameCpuFallbackBatches() + lastFrameGpuFallbackBatches,
                    cpu.lastFrameCpuFallbackVertices() + lastFrameGpuFallbackVertices,
                    cpu.lastFrameBackendFlushes(),
                    lastDrawCalls,
                    cpu.lastFrameTextureSwitches());
        }

        @Override
        public RenderBackendAdditiveSnapshot additiveSnapshot() {
            return new RenderBackendAdditiveSnapshot(
                    new InstancedAdditiveSnapshot(
                            instancedAdditiveQueuedBatches,
                            instancedAdditiveQueuedInstances,
                            instancedAdditiveDrawCalls,
                            instancedAdditiveFallbackBatches,
                            instancedAdditiveFallbackInstances,
                            instancedAdditiveOverflowBatches,
                            instancedAdditiveOverflowInstances,
                            currentFrameInstancedAdditiveQueuedBatches,
                            currentFrameInstancedAdditiveQueuedInstances,
                            currentFrameInstancedAdditiveDrawCalls,
                            currentFrameInstancedAdditiveFallbackBatches,
                            currentFrameInstancedAdditiveFallbackInstances,
                            currentFrameInstancedAdditiveOverflowBatches,
                            currentFrameInstancedAdditiveOverflowInstances,
                            lastFrameInstancedAdditiveQueuedBatches,
                            lastFrameInstancedAdditiveQueuedInstances,
                            lastFrameInstancedAdditiveDrawCalls,
                            lastFrameInstancedAdditiveFallbackBatches,
                            lastFrameInstancedAdditiveFallbackInstances,
                            lastFrameInstancedAdditiveOverflowBatches,
                            lastFrameInstancedAdditiveOverflowInstances),
                    new MdiAdditiveSnapshot(
                            mdiAdditiveEligibleBatches,
                            mdiAdditiveFallbackBatches,
                            mdiAdditiveDrawCalls,
                            mdiAdditiveIndirectCommands,
                            mdiAdditiveNoSlotBatches,
                            mdiAdditiveNoSlotInstances,
                            currentFrameMdiAdditiveEligibleBatches,
                            currentFrameMdiAdditiveFallbackBatches,
                            currentFrameMdiAdditiveDrawCalls,
                            currentFrameMdiAdditiveIndirectCommands,
                            currentFrameMdiAdditiveNoSlotBatches,
                            currentFrameMdiAdditiveNoSlotInstances,
                            lastFrameMdiAdditiveEligibleBatches,
                            lastFrameMdiAdditiveFallbackBatches,
                            lastFrameMdiAdditiveDrawCalls,
                            lastFrameMdiAdditiveIndirectCommands,
                            lastFrameMdiAdditiveNoSlotBatches,
                            lastFrameMdiAdditiveNoSlotInstances));
        }

        @Override
        public RenderBackendInstancingSnapshot instancingSnapshot() {
            return new RenderBackendInstancingSnapshot(
                    optimizedFlushCalls,
                    currentFrameOptimizedFlushCalls,
                    lastFrameOptimizedFlushCalls,
                    optimizedDuplicateFlushCalls,
                    currentFrameOptimizedDuplicateFlushCalls,
                    lastFrameOptimizedDuplicateFlushCalls,
                    optimizedDuplicatePresentSkips,
                    currentFrameOptimizedDuplicatePresentSkips,
                    lastFrameOptimizedDuplicatePresentSkips,
                    optimizedFlushNanos,
                    currentFrameOptimizedFlushNanos,
                    lastFrameOptimizedFlushNanos,
                    optimizedDrawStateRestoreFailures,
                    currentFrameOptimizedDrawStateRestoreFailures,
                    lastFrameOptimizedDrawStateRestoreFailures,
                    instancedDuplicateInstances,
                    currentFrameInstancedDuplicateInstances,
                    lastFrameInstancedDuplicateInstances,
                    staleInstancedBatches,
                    staleInstancedInstances,
                    staleIrisCompanionBatches,
                    staleIrisCompanionInstances,
                    currentFrameStaleInstancedBatches,
                    currentFrameStaleInstancedInstances,
                    currentFrameStaleIrisCompanionBatches,
                    currentFrameStaleIrisCompanionInstances,
                    lastFrameStaleInstancedBatches,
                    lastFrameStaleInstancedInstances,
                    lastFrameStaleIrisCompanionBatches,
                    lastFrameStaleIrisCompanionInstances,
                    mdiPartialDrawFailures,
                    currentFrameMdiPartialDrawFailures,
                    lastFrameMdiPartialDrawFailures,
                    mdiStalePreparedGroups,
                    currentFrameMdiStalePreparedGroups,
                    lastFrameMdiStalePreparedGroups,
                    mdiStalePreparedCommands,
                    currentFrameMdiStalePreparedCommands,
                    lastFrameMdiStalePreparedCommands,
                    mdiDispatchDisabled,
                    mdiDispatchDisableEvents,
                    currentFrameMdiDispatchDisableEvents,
                    lastFrameMdiDispatchDisableEvents,
                    currentFrameMdiMultiDrawCalls,
                    lastFrameMdiMultiDrawCalls,
                    mdiAtlasRepackFailures,
                    currentFrameMdiAtlasRepackFailures,
                    lastFrameMdiAtlasRepackFailures,
                    mdiAtlasInitFailures,
                    currentFrameMdiAtlasInitFailures,
                    lastFrameMdiAtlasInitFailures);
        }

        private int gpuMeshCount() {
            int instancedCount;
            int irisCount;
            synchronized (instancedMeshes) {
                instancedCount = instancedMeshes.size();
            }
            synchronized (irisMeshes) {
                irisCount = irisMeshes.size();
            }
            synchronized (meshes) {
                return meshes.size() + instancedCount + irisCount;
            }
        }

        @Override
        public RenderBackendIrisSnapshot irisSnapshot() {
            synchronized (irisMeshes) {
                return new RenderBackendIrisSnapshot(
                        irisMeshes.size(),
                        irisMeshBytes.get(),
                        irisEligibleBatches,
                        irisDrawCalls,
                        irisFallbackBatches,
                        irisFallbackVertices,
                        irisUploadAttempts.get(),
                        irisUploadFailures.get(),
                        currentFrameIrisEligibleBatches,
                        currentFrameIrisDrawCalls,
                        currentFrameIrisFallbackBatches,
                        currentFrameIrisFallbackVertices,
                        lastFrameIrisEligibleBatches,
                        lastFrameIrisDrawCalls,
                        lastFrameIrisFallbackBatches,
                        lastFrameIrisFallbackVertices,
                        irisShadowDrawCalls,
                        currentFrameIrisShadowDrawCalls,
                        lastFrameIrisShadowDrawCalls,
                        irisLightmapStorageFailures,
                        currentFrameIrisLightmapStorageFailures,
                        lastFrameIrisLightmapStorageFailures,
                        irisLightmapSlotReuses,
                        currentFrameIrisLightmapSlotReuses,
                        lastFrameIrisLightmapSlotReuses,
                        irisLightmapSlotUploads,
                        currentFrameIrisLightmapSlotUploads,
                        lastFrameIrisLightmapSlotUploads,
                        irisLightmapStagingFallbacks,
                        currentFrameIrisLightmapStagingFallbacks,
                        lastFrameIrisLightmapStagingFallbacks,
                        new IrisCompanionShaderSnapshot(
                                irisShaderAttributeCacheHits,
                                currentFrameIrisShaderAttributeCacheHits,
                                lastFrameIrisShaderAttributeCacheHits,
                                irisShaderAttributeCacheMisses,
                                currentFrameIrisShaderAttributeCacheMisses,
                                lastFrameIrisShaderAttributeCacheMisses,
                                irisShaderAttributeGenerationInvalidations,
                                currentFrameIrisShaderAttributeGenerationInvalidations,
                                lastFrameIrisShaderAttributeGenerationInvalidations,
                                irisShaderAttributePrimedSkips,
                                currentFrameIrisShaderAttributePrimedSkips,
                                lastFrameIrisShaderAttributePrimedSkips,
                                irisShaderAttributeVaoBindFailures,
                                currentFrameIrisShaderAttributeVaoBindFailures,
                                lastFrameIrisShaderAttributeVaoBindFailures),
                        HbmIrisRenderBatch.snapshot(),
                        new IrisCompanionQueueSnapshot(
                                irisQueuedBatches,
                                irisQueuedInstances,
                                irisQueuedFlushes,
                                irisQueuedDrawCalls,
                                irisQueuedFallbackBatches,
                                irisQueuedFallbackInstances,
                                currentFrameIrisQueuedBatches,
                                currentFrameIrisQueuedInstances,
                                currentFrameIrisQueuedFlushes,
                                currentFrameIrisQueuedDrawCalls,
                                currentFrameIrisQueuedFallbackBatches,
                                currentFrameIrisQueuedFallbackInstances,
                                irisQueuedDuplicateInstances,
                                currentFrameIrisQueuedDuplicateInstances,
                                lastFrameIrisQueuedDuplicateInstances,
                                lastFrameIrisQueuedBatches,
                                lastFrameIrisQueuedInstances,
                                lastFrameIrisQueuedFlushes,
                                lastFrameIrisQueuedDrawCalls,
                                lastFrameIrisQueuedFallbackBatches,
                                lastFrameIrisQueuedFallbackInstances));
            }
        }

        private record IrisCompanionQueuedDraw(IrisCompanionQueuedBatch batch, IrisCompanionQueuedInstance instance,
                                               IrisCompanionMesh mesh, int preparedLightmapSlot) {
        }

        private final class MdiIndexedAtlas {
            private static final int INITIAL_VERTEX_BYTES = 256 * 1024;
            private static final int INITIAL_INDEX_BYTES = 64 * 1024;
            private static final int INITIAL_INSTANCE_BYTES = 4096 * InstancedInstance.FLOATS * 4;
            private static final int INITIAL_INDIRECT_BYTES = 4096 * MdiPreparedGroup.COMMAND_STRIDE_BYTES;
            private static final long MAX_VERTEX_BYTES = 32L * 1024L * 1024L;
            private static final long MAX_INDEX_BYTES = 32L * 1024L * 1024L;
            private static final long MAX_INSTANCE_BYTES = 16L * 1024L * 1024L;
            private static final long MAX_INDIRECT_BYTES = 1024L * 1024L;

            private final Map<InstancedMeshKey, MdiSlot> slots = new LinkedHashMap<>();
            private int vaoId;
            private int vertexVboId;
            private int indexVboId;
            private int instanceVboId;
            private int indirectBufferId;
            private long vertexCapacityBytes;
            private long indexCapacityBytes;
            private long instanceCapacityBytes;
            private long indirectCapacityBytes;
            private long vertexUsedBytes;
            private long indexUsedBytes;
            private final List<ByteBuffer> instancePrepareScratch = new ArrayList<>();
            private final List<ByteBuffer> commandPrepareScratch = new ArrayList<>();
            private int prepareScratchCursor;
            private final MdiUploadWindow uploadWindow = new MdiUploadWindow();
            private int layoutGeneration;
            private boolean initializationFailed;
            private boolean offThreadInitWarningLogged;

            private boolean beginUploadWindow(List<MdiPreparedGroup> groups) {
                return uploadWindow.begin(groups, layoutGeneration, MAX_INSTANCE_BYTES, MAX_INDIRECT_BYTES);
            }

            private void endUploadWindow() {
                uploadWindow.end();
            }

            private long uploadPreparedGroup(MdiPreparedGroup prepared, HbmRenderFrameFlags.Snapshot flags) {
                int windowOffset = uploadWindow.commandOffset(prepared, layoutGeneration);
                GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, instanceVboId());
                if (windowOffset >= 0) {
                    if (!uploadWindow.uploaded) {
                        ensureInstanceCapacity(uploadWindow.instances.limit());
                        orphanInstanceBufferIfConfigured(flags);
                        GL15.glBufferSubData(GL15.GL_ARRAY_BUFFER, 0L, uploadWindow.instances);
                        GL15.glBindBuffer(GL40.GL_DRAW_INDIRECT_BUFFER, indirectBufferId());
                        ensureIndirectCapacity(uploadWindow.commands.limit());
                        orphanIndirectBufferIfConfigured(flags);
                        GL15.glBufferSubData(GL40.GL_DRAW_INDIRECT_BUFFER, 0L, uploadWindow.commands);
                        // Both uploads must succeed before any later group can reuse them.
                        uploadWindow.uploaded = true;
                    } else {
                        GL15.glBindBuffer(GL40.GL_DRAW_INDIRECT_BUFFER, indirectBufferId());
                    }
                    return windowOffset;
                }
                // A nested/unpacked upload replaces these VBO contents; the outer window must upload again.
                uploadWindow.uploaded = false;
                ensureInstanceCapacity(prepared.instanceBytes().limit());
                orphanInstanceBufferIfConfigured(flags);
                GL15.glBufferSubData(GL15.GL_ARRAY_BUFFER, 0L, prepared.instanceBytes());
                GL15.glBindBuffer(GL40.GL_DRAW_INDIRECT_BUFFER, indirectBufferId());
                ensureIndirectCapacity(prepared.commandBytes().limit());
                orphanIndirectBufferIfConfigured(flags);
                GL15.glBufferSubData(GL40.GL_DRAW_INDIRECT_BUFFER, 0L, prepared.commandBytes());
                return 0L;
            }

            private synchronized void beginPreparePass() {
                prepareScratchCursor = 0;
            }

            private synchronized MdiPreparedGroup prepare(MdiDrawGroupKey key, List<InstancedBatch> batches,
                    int totalInstances, List<InstancedBatch> noSlotBatches) {
                if (batches.isEmpty()) {
                    return null;
                }
                if (!ensureReady()) {
                    return null;
                }
                if (totalInstances <= 0) {
                    return null;
                }
                long instanceBytesRequired = (long) totalInstances * InstancedInstance.FLOATS * 4L;
                long commandBytesRequired = (long) batches.size() * MdiPreparedGroup.COMMAND_STRIDE_BYTES;
                if (instanceBytesRequired > MAX_INSTANCE_BYTES || commandBytesRequired > MAX_INDIRECT_BYTES) {
                    return null;
                }
                int scratchIndex = prepareScratchCursor++;
                ByteBuffer instanceBytes = prepareScratch(instancePrepareScratch, scratchIndex,
                        (int) instanceBytesRequired);
                ByteBuffer commandBytes = prepareScratch(commandPrepareScratch, scratchIndex,
                        (int) commandBytesRequired);
                boolean captureSubDraws = HbmMdiRenderDiag.isVerboseSubdrawsEnabled();
                List<MdiSubDraw> subDraws = captureSubDraws ? new ArrayList<>(batches.size()) : List.of();
                List<InstancedBatch> preparedBatches = null;
                int baseInstance = 0;
                int commandCount = 0;
                int preparedInstances = 0;
                long instanceBaseAddress = MemoryUtil.memAddress(instanceBytes);
                long commandBaseAddress = MemoryUtil.memAddress(commandBytes);
                for (int batchIndex = 0; batchIndex < batches.size(); batchIndex++) {
                    InstancedBatch batch = batches.get(batchIndex);
                    if (batch.instances().isEmpty()) {
                        preparedBatches = prepareFilteredMdiBatches(batches, preparedBatches, batchIndex);
                        continue;
                    }
                    MdiSlot slot = slotFor(batch.mesh());
                    if (slot == null) {
                        noSlotBatches.add(batch);
                        preparedBatches = prepareFilteredMdiBatches(batches, preparedBatches, batchIndex);
                        continue;
                    }
                    int batchInstances = batch.instances().size();
                    for (InstancedInstance instance : batch.instances()) {
                        instance.write(instanceBaseAddress
                                + (long) preparedInstances * InstancedInstance.FLOATS * 4L);
                        preparedInstances++;
                    }
                    MdiPreparedGroup.writeDrawElementsIndirectCommand(commandBaseAddress
                            + (long) commandCount * MdiPreparedGroup.COMMAND_STRIDE_BYTES,
                            slot.indexCount(), batchInstances, slot.firstIndex(), slot.firstVertex(), baseInstance);
                    if (captureSubDraws) {
                        subDraws.add(new MdiSubDraw(commandCount, batch.mesh().key(), slot.firstVertex(),
                                slot.vertexCount(), baseInstance, batchInstances, slot.firstIndex(), slot.indexCount()));
                    }
                    if (preparedBatches != null) {
                        preparedBatches.add(batch);
                    }
                    baseInstance += batchInstances;
                    commandCount++;
                }
                if (commandCount <= 0 || preparedInstances <= 0) {
                    return null;
                }
                instanceBytes.position((int) ((long) preparedInstances * InstancedInstance.FLOATS * 4L));
                instanceBytes.flip();
                commandBytes.position(commandCount * MdiPreparedGroup.COMMAND_STRIDE_BYTES);
                commandBytes.flip();
                return new MdiPreparedGroup(key, preparedBatches != null ? preparedBatches : batches,
                        instanceBytes, commandBytes,
                        commandCount, preparedInstances, layoutGeneration, subDraws);
            }

            private static List<InstancedBatch> prepareFilteredMdiBatches(List<InstancedBatch> batches,
                    List<InstancedBatch> preparedBatches, int skippedBatchIndex) {
                if (preparedBatches != null) {
                    return preparedBatches;
                }
                List<InstancedBatch> filtered = new ArrayList<>(batches.size());
                filtered.addAll(batches.subList(0, skippedBatchIndex));
                return filtered;
            }

            private ByteBuffer prepareScratch(List<ByteBuffer> buffers, int index, int requiredBytes) {
                int capacity = Math.max(requiredBytes, 1);
                while (buffers.size() <= index) {
                    buffers.add(null);
                }
                ByteBuffer scratch = buffers.get(index);
                if (scratch == null || scratch.capacity() < capacity) {
                    freeNativeScratch(scratch, "legacy OBJ MDI prepare scratch resize");
                    scratch = MemoryUtil.memAlloc(capacity).order(ByteOrder.nativeOrder());
                    buffers.set(index, scratch);
                }
                scratch.clear();
                return scratch;
            }

            private boolean ensureReady() {
                if (initializationFailed) {
                    return false;
                }
                if (vaoId != 0) {
                    return true;
                }
                if (!RenderSystem.isOnRenderThread()) {
                    if (!offThreadInitWarningLogged) {
                        offThreadInitWarningLogged = true;
                        HbmNtm.LOGGER.warn(
                                "Legacy OBJ MDI atlas init requested off render thread; using instanced fallback");
                    }
                    return false;
                }
                MdiBindingGuard guard = MdiBindingGuard.snapshot(true);
                try {
                    vaoId = GL30.glGenVertexArrays();
                    vertexVboId = GL15.glGenBuffers();
                    indexVboId = GL15.glGenBuffers();
                    instanceVboId = GL15.glGenBuffers();
                    indirectBufferId = GL15.glGenBuffers();
                    if (vaoId == 0 || vertexVboId == 0 || indexVboId == 0 || instanceVboId == 0 || indirectBufferId == 0) {
                        throw new IllegalStateException("Failed to allocate legacy OBJ MDI atlas buffers");
                    }
                    HbmGlVaoSafety.bindVertexArray(vaoId);
                    GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vertexVboId);
                    indexCapacityBytes = INITIAL_INDEX_BYTES;
                    GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, indexVboId);
                    GL15.glBufferData(GL15.GL_ELEMENT_ARRAY_BUFFER, indexCapacityBytes, GL15.GL_STATIC_DRAW);
                    vertexCapacityBytes = INITIAL_VERTEX_BYTES;
                    GL15.glBufferData(GL15.GL_ARRAY_BUFFER, vertexCapacityBytes, GL15.GL_STATIC_DRAW);
                    GL20.glEnableVertexAttribArray(0);
                    GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, INSTANCED_VERTEX_STRIDE_BYTES, 0L);
                    GL20.glEnableVertexAttribArray(1);
                    GL20.glVertexAttribPointer(1, 3, GL11.GL_FLOAT, false, INSTANCED_VERTEX_STRIDE_BYTES, 12L);
                    GL20.glEnableVertexAttribArray(2);
                    GL20.glVertexAttribPointer(2, 2, GL11.GL_FLOAT, false, INSTANCED_VERTEX_STRIDE_BYTES, 24L);
                    GL20.glEnableVertexAttribArray(13);
                    GL20.glVertexAttribPointer(13, 3, GL11.GL_FLOAT, false, INSTANCED_VERTEX_STRIDE_BYTES, 32L);

                    GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, instanceVboId);
                    instanceCapacityBytes = INITIAL_INSTANCE_BYTES;
                    GL15.glBufferData(GL15.GL_ARRAY_BUFFER, instanceCapacityBytes, GL15.GL_STREAM_DRAW);
                    int instanceStride = InstancedInstance.FLOATS * 4;
                    for (int attribute = 3; attribute <= 12; attribute++) {
                        GL20.glEnableVertexAttribArray(attribute);
                        GL20.glVertexAttribPointer(attribute, 4, GL11.GL_FLOAT, false, instanceStride,
                                (long) (attribute - 3) * 16L);
                        HbmInstancedGlCompat.vertexAttribDivisor(attribute, 1);
                    }

                    GL15.glBindBuffer(GL40.GL_DRAW_INDIRECT_BUFFER, indirectBufferId);
                    indirectCapacityBytes = INITIAL_INDIRECT_BYTES;
                    GL15.glBufferData(GL40.GL_DRAW_INDIRECT_BUFFER, indirectCapacityBytes, GL15.GL_STREAM_DRAW);
                    return true;
                } catch (RuntimeException exception) {
                    resetNow();
                    initializationFailed = true;
                    recordMdiAtlasInitFailure();
                    HbmNtm.LOGGER.error(
                            "Legacy OBJ MDI atlas init failed; disabling MDI atlas until backend reset", exception);
                    return false;
                } finally {
                    guard.restore();
                }
            }

            private MdiSlot slotFor(InstancedMesh mesh) {
                MdiSlot existing = slots.get(mesh.key());
                if (existing != null) {
                    return existing;
                }
                ByteBuffer vertexBytes = mesh.geometry().vertexBytes();
                ByteBuffer indexBytes = mesh.geometry().indexBytes();
                MdiBindingGuard guard = MdiBindingGuard.snapshot(false);
                try {
                    int byteSize = vertexBytes.limit();
                    if (byteSize <= 0 || byteSize % INSTANCED_VERTEX_STRIDE_BYTES != 0) {
                        throw new IllegalStateException("Invalid legacy OBJ MDI slot vertex bytes: " + byteSize);
                    }
                    if (!ensureGeometryCapacity(byteSize, indexBytes.limit())) {
                        return null;
                    }
                    int firstVertex = (int) (vertexUsedBytes / INSTANCED_VERTEX_STRIDE_BYTES);
                    int firstIndex = (int) (indexUsedBytes / Integer.BYTES);
                    HbmGlVaoSafety.bindVertexArray(vaoId);
                    GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vertexVboId);
                    GL15.glBufferSubData(GL15.GL_ARRAY_BUFFER, vertexUsedBytes, vertexBytes);
                    GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, indexVboId);
                    GL15.glBufferSubData(GL15.GL_ELEMENT_ARRAY_BUFFER, indexUsedBytes, indexBytes);
                    MdiSlot created = new MdiSlot(mesh, firstVertex, mesh.vertexCount(), byteSize, firstIndex);
                    try {
                        slots.put(mesh.key(), created);
                    } catch (RuntimeException | Error failure) {
                        created.close();
                        throw failure;
                    }
                    vertexUsedBytes += byteSize;
                    indexUsedBytes += indexBytes.limit();
                    return created;
                } finally {
                    guard.restore();
                }
            }

            private boolean ensureGeometryCapacity(int incomingVertexBytes, int incomingIndexBytes) {
                long requiredVertexBytes = vertexUsedBytes + incomingVertexBytes;
                long requiredIndexBytes = indexUsedBytes + incomingIndexBytes;
                if (requiredVertexBytes <= vertexCapacityBytes && requiredIndexBytes <= indexCapacityBytes) {
                    return true;
                }
                if (requiredVertexBytes > MAX_VERTEX_BYTES || requiredIndexBytes > MAX_INDEX_BYTES) {
                    return false;
                }
                long nextVertexCapacity = Math.min(MAX_VERTEX_BYTES,
                        Math.max(requiredVertexBytes, Math.max(INITIAL_VERTEX_BYTES, vertexCapacityBytes) * 2L));
                long nextIndexCapacity = Math.min(MAX_INDEX_BYTES,
                        Math.max(requiredIndexBytes, Math.max(INITIAL_INDEX_BYTES, indexCapacityBytes) * 2L));
                if (requiredVertexBytes <= vertexCapacityBytes) {
                    nextVertexCapacity = vertexCapacityBytes;
                }
                if (requiredIndexBytes <= indexCapacityBytes) {
                    nextIndexCapacity = indexCapacityBytes;
                }
                MdiBindingGuard guard = MdiBindingGuard.snapshot(false);
                try {
                    return repackSlotsIntoBoundVertexBuffer("geometry capacity grow", nextVertexCapacity,
                            nextIndexCapacity);
                } finally {
                    guard.restore();
                }
            }

            private void evictLater(InstancedMesh mesh) {
                if (mesh == null) {
                    return;
                }
                Runnable evict = () -> evictNow(mesh);
                if (RenderSystem.isOnRenderThread()) {
                    evict.run();
                } else {
                    RenderSystem.recordRenderCall(evict::run);
                }
            }

            private synchronized void evictNow(InstancedMesh mesh) {
                MdiSlot removed = slots.remove(mesh.key());
                if (removed == null) {
                    return;
                }
                removed.close();
                if (slots.isEmpty()) {
                    vertexUsedBytes = 0L;
                    indexUsedBytes = 0L;
                    layoutGeneration++;
                    return;
                }
                if (vertexVboId == 0 || vertexCapacityBytes <= 0L) {
                    clearSlots();
                    vertexUsedBytes = 0L;
                    indexUsedBytes = 0L;
                    layoutGeneration++;
                    return;
                }
                MdiBindingGuard guard = MdiBindingGuard.snapshot(false);
                try {
                    GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vertexVboId);
                    repackSlotsIntoBoundVertexBuffer("instanced mesh eviction", vertexCapacityBytes, indexCapacityBytes);
                } finally {
                    guard.restore();
                }
            }

            private boolean repackSlotsIntoBoundVertexBuffer(String context, long targetCapacityBytes,
                    long targetIndexCapacityBytes) {
                List<MdiRepackEntry> entries = new ArrayList<>(slots.size());
                long usedBytes = 0L;
                long usedIndexBytes = 0L;
                try {
                    for (MdiSlot slot : slots.values()) {
                        ByteBuffer bytes = slot.vertexBytes();
                        int byteSize = slot.byteSize();
                        if (byteSize <= 0 || byteSize % INSTANCED_VERTEX_STRIDE_BYTES != 0) {
                            throw new IllegalStateException("Invalid legacy OBJ MDI repack vertex bytes: " + byteSize);
                        }
                        int firstVertex = (int) (usedBytes / INSTANCED_VERTEX_STRIDE_BYTES);
                        int firstIndex = (int) (usedIndexBytes / Integer.BYTES);
                        entries.add(new MdiRepackEntry(slot, bytes, firstVertex,
                                byteSize / INSTANCED_VERTEX_STRIDE_BYTES, byteSize, usedBytes, firstIndex,
                                usedIndexBytes));
                        usedBytes += byteSize;
                        usedIndexBytes += (long) slot.indexCount() * Integer.BYTES;
                    }
                    HbmGlVaoSafety.bindVertexArray(vaoId);
                    GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vertexVboId);
                    GL15.glBufferData(GL15.GL_ARRAY_BUFFER, targetCapacityBytes, GL15.GL_STATIC_DRAW);
                    vertexCapacityBytes = targetCapacityBytes;
                    GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, indexVboId);
                    indexCapacityBytes = targetIndexCapacityBytes;
                    GL15.glBufferData(GL15.GL_ELEMENT_ARRAY_BUFFER, indexCapacityBytes, GL15.GL_STATIC_DRAW);
                    for (MdiRepackEntry entry : entries) {
                        GL15.glBufferSubData(GL15.GL_ARRAY_BUFFER, entry.byteOffset(), entry.vertexBytes().duplicate());
                        GL15.glBufferSubData(GL15.GL_ELEMENT_ARRAY_BUFFER, entry.indexByteOffset(),
                                entry.slot().indexBytes());
                    }
                    for (MdiRepackEntry entry : entries) {
                        entry.slot().update(entry.firstVertex(), entry.vertexCount(), entry.byteSize(), entry.firstIndex());
                    }
                    vertexUsedBytes = usedBytes;
                    indexUsedBytes = usedIndexBytes;
                    layoutGeneration++;
                    return true;
                } catch (RuntimeException exception) {
                    recordMdiAtlasRepackFailure();
                    clearSlots();
                    vertexUsedBytes = 0L;
                    indexUsedBytes = 0L;
                    layoutGeneration++;
                    HbmNtm.LOGGER.warn(
                            "Legacy OBJ MDI atlas repack failed during {}; clearing atlas slots for instanced fallback",
                            context, exception);
                    return false;
                }
            }

            private void clearSlots() {
                for (MdiSlot slot : slots.values()) {
                    slot.close();
                }
                slots.clear();
            }

            private record MdiRepackEntry(MdiSlot slot, ByteBuffer vertexBytes, int firstVertex,
                                           int vertexCount, int byteSize, long byteOffset, int firstIndex, long indexByteOffset) {
            }

            private void ensureInstanceCapacity(int requiredBytes) {
                if (requiredBytes <= instanceCapacityBytes) {
                    return;
                }
                if (requiredBytes > MAX_INSTANCE_BYTES) {
                    throw new IllegalStateException("Legacy OBJ MDI instance buffer request exceeds atlas cap");
                }
                long newCapacity = Math.max(requiredBytes, Math.max(INITIAL_INSTANCE_BYTES, instanceCapacityBytes) * 2L);
                while (newCapacity < requiredBytes) {
                    newCapacity *= 2L;
                }
                if (newCapacity > MAX_INSTANCE_BYTES) {
                    newCapacity = MAX_INSTANCE_BYTES;
                }
                MdiBindingGuard guard = MdiBindingGuard.snapshot(false);
                try {
                    GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, instanceVboId);
                    GL15.glBufferData(GL15.GL_ARRAY_BUFFER, newCapacity, GL15.GL_STREAM_DRAW);
                    instanceCapacityBytes = newCapacity;
                } finally {
                    guard.restore();
                }
            }

            private void orphanInstanceBufferIfConfigured(HbmRenderFrameFlags.Snapshot flags) {
                if (!flags.instanceVboOrphanBeforeUpload()) {
                    return;
                }
                // drawMdiPreparedGroup binds instanceVboId immediately before this call.
                GL15.glBufferData(GL15.GL_ARRAY_BUFFER, instanceCapacityBytes, GL15.GL_STREAM_DRAW);
            }

            private void ensureIndirectCapacity(int requiredBytes) {
                if (requiredBytes <= indirectCapacityBytes) {
                    return;
                }
                if (requiredBytes > MAX_INDIRECT_BYTES) {
                    throw new IllegalStateException("Legacy OBJ MDI indirect command buffer request exceeds atlas cap");
                }
                long newCapacity = Math.max(requiredBytes, Math.max(INITIAL_INDIRECT_BYTES, indirectCapacityBytes) * 2L);
                while (newCapacity < requiredBytes) {
                    newCapacity *= 2L;
                }
                if (newCapacity > MAX_INDIRECT_BYTES) {
                    newCapacity = MAX_INDIRECT_BYTES;
                }
                MdiBindingGuard guard = MdiBindingGuard.snapshot(true);
                try {
                    GL15.glBindBuffer(GL40.GL_DRAW_INDIRECT_BUFFER, indirectBufferId);
                    GL15.glBufferData(GL40.GL_DRAW_INDIRECT_BUFFER, newCapacity, GL15.GL_STREAM_DRAW);
                    indirectCapacityBytes = newCapacity;
                } finally {
                    guard.restore();
                }
            }

            private void orphanIndirectBufferIfConfigured(HbmRenderFrameFlags.Snapshot flags) {
                if (!flags.instanceVboOrphanBeforeUpload()) {
                    return;
                }
                // drawMdiPreparedGroup binds indirectBufferId immediately before this call.
                GL15.glBufferData(GL40.GL_DRAW_INDIRECT_BUFFER, indirectCapacityBytes, GL15.GL_STREAM_DRAW);
            }

            private static final class MdiBindingGuard {
                private final int previousVao;
                private final int previousArrayBuffer;
                private final int previousElementArrayBuffer;
                private final int previousDrawIndirectBuffer;
                private final boolean restoreDrawIndirectBuffer;

                private MdiBindingGuard(boolean includeDrawIndirectBuffer) {
                    this.previousVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
                    this.previousArrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
                    this.previousElementArrayBuffer = GL11.glGetInteger(GL15.GL_ELEMENT_ARRAY_BUFFER_BINDING);
                    this.restoreDrawIndirectBuffer = includeDrawIndirectBuffer;
                    this.previousDrawIndirectBuffer = includeDrawIndirectBuffer
                            ? GL11.glGetInteger(GL40.GL_DRAW_INDIRECT_BUFFER_BINDING)
                            : 0;
                }

                private static MdiBindingGuard snapshot(boolean includeDrawIndirectBuffer) {
                    return new MdiBindingGuard(includeDrawIndirectBuffer);
                }

                private void restore() {
                    restore(previousVao, previousArrayBuffer, previousElementArrayBuffer,
                            previousDrawIndirectBuffer);
                }

                private void restoreAfterDeleting(int deletedVao, int... deletedBuffers) {
                    boolean deletedPreviousVao = previousVao == deletedVao;
                    int restoredArrayBuffer = GlObjectDeleteGuard.deletedBufferBinding(previousArrayBuffer,
                            deletedBuffers);
                    int restoredElementArrayBuffer = deletedPreviousVao ? 0
                            : GlObjectDeleteGuard.deletedBufferBinding(previousElementArrayBuffer, deletedBuffers);
                    int restoredDrawIndirectBuffer = GlObjectDeleteGuard.deletedBufferBinding(previousDrawIndirectBuffer,
                            deletedBuffers);
                    restore(deletedPreviousVao ? 0 : previousVao, restoredArrayBuffer, restoredElementArrayBuffer,
                            restoredDrawIndirectBuffer);
                }

                private void restore(int restoredVao, int restoredArrayBuffer, int restoredElementArrayBuffer,
                        int restoredDrawIndirectBuffer) {
                    Throwable failure = null;
                    if (restoreDrawIndirectBuffer) {
                        failure = OptimizedDrawStateGuard.restoreStep(failure,
                                () -> GL15.glBindBuffer(GL40.GL_DRAW_INDIRECT_BUFFER, restoredDrawIndirectBuffer));
                    }
                    failure = OptimizedDrawStateGuard.restoreStep(failure,
                            () -> GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, restoredArrayBuffer));
                    failure = OptimizedDrawStateGuard.restoreStep(failure,
                            () -> HbmGlVaoSafety.bindVertexArray(restoredVao));
                    failure = OptimizedDrawStateGuard.restoreStep(failure,
                            () -> GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, restoredElementArrayBuffer));
                    if (failure != null) {
                        HbmNtm.LOGGER.error("Legacy OBJ MDI binding restore failed", failure);
                    }
                }
            }

            private int vaoId() {
                return vaoId;
            }

            private void enableVertexAttribArraysOnBoundVao() {
                if (vaoId == 0) {
                    return;
                }
                for (int attribute = 0; attribute <= 13; attribute++) {
                    GL20.glEnableVertexAttribArray(attribute);
                }
            }

            private int instanceVboId() {
                return instanceVboId;
            }

            private int indirectBufferId() {
                return indirectBufferId;
            }

            private synchronized int partCount() {
                return slots.size();
            }

            private synchronized int layoutGeneration() {
                return layoutGeneration;
            }

            private synchronized long byteCapacity() {
                return vertexCapacityBytes + indexCapacityBytes + instanceCapacityBytes + indirectCapacityBytes;
            }

            private synchronized boolean initializationFailed() {
                return initializationFailed;
            }

            private void resetLater() {
                Runnable reset = this::resetNow;
                if (RenderSystem.isOnRenderThread()) {
                    reset.run();
                } else {
                    RenderSystem.recordRenderCall(reset::run);
                }
            }

            private void clearPrepareScratch() {
                freePrepareScratch(instancePrepareScratch, "legacy OBJ MDI instance prepare scratch clear");
                freePrepareScratch(commandPrepareScratch, "legacy OBJ MDI command prepare scratch clear");
                instancePrepareScratch.clear();
                commandPrepareScratch.clear();
                prepareScratchCursor = 0;
            }

            private void freePrepareScratch(List<ByteBuffer> buffers, String context) {
                for (ByteBuffer buffer : buffers) {
                    freeNativeScratch(buffer, context);
                }
            }

            private synchronized void resetNow() {
                if (!RenderSystem.isOnRenderThread()) {
                    RenderSystem.recordRenderCall(this::resetNow);
                    return;
                }
                MdiBindingGuard guard = MdiBindingGuard.snapshot(true);
                int deletedVao = vaoId;
                int deletedVertexVbo = vertexVboId;
                int deletedIndexVbo = indexVboId;
                int deletedInstanceVbo = instanceVboId;
                int deletedIndirectBuffer = indirectBufferId;
                clearSlots();
                clearPrepareScratch();
                uploadWindow.clear();
                initializationFailed = false;
                offThreadInitWarningLogged = false;
                vertexUsedBytes = 0L;
                indexUsedBytes = 0L;
                vertexCapacityBytes = 0L;
                indexCapacityBytes = 0L;
                instanceCapacityBytes = 0L;
                indirectCapacityBytes = 0L;
                layoutGeneration++;
                Throwable failure = null;
                try {
                    if (deletedVao != 0) {
                        failure = OptimizedDrawStateGuard.restoreStep(failure,
                                () -> GL30.glDeleteVertexArrays(deletedVao));
                        vaoId = 0;
                    }
                    if (deletedVertexVbo != 0) {
                        failure = OptimizedDrawStateGuard.restoreStep(failure,
                                () -> GL15.glDeleteBuffers(deletedVertexVbo));
                        vertexVboId = 0;
                    }
                    if (deletedIndexVbo != 0) {
                        failure = OptimizedDrawStateGuard.restoreStep(failure,
                                () -> GL15.glDeleteBuffers(deletedIndexVbo));
                        indexVboId = 0;
                    }
                    if (deletedInstanceVbo != 0) {
                        failure = OptimizedDrawStateGuard.restoreStep(failure,
                                () -> GL15.glDeleteBuffers(deletedInstanceVbo));
                        instanceVboId = 0;
                    }
                    if (deletedIndirectBuffer != 0) {
                        failure = OptimizedDrawStateGuard.restoreStep(failure,
                                () -> GL15.glDeleteBuffers(deletedIndirectBuffer));
                        indirectBufferId = 0;
                    }
                } finally {
                    guard.restoreAfterDeleting(deletedVao, deletedVertexVbo, deletedIndexVbo, deletedInstanceVbo,
                            deletedIndirectBuffer);
                }
                if (failure != null) {
                    HbmNtm.LOGGER.error("Legacy OBJ MDI atlas reset cleanup failed", failure);
                }
            }
        }

        private static final class MdiSlot {
            private final InstancedMesh mesh;
            private int firstVertex;
            private int firstIndex;
            private int vertexCount;
            private long byteSize;
            private IndexedInstancedGeometry geometry;

            private MdiSlot(InstancedMesh mesh, int firstVertex, int vertexCount, long byteSize, int firstIndex) {
                this.mesh = mesh;
                this.firstIndex = firstIndex;
                this.firstVertex = firstVertex;
                this.vertexCount = vertexCount;
                this.byteSize = byteSize;
                this.geometry = mesh.geometry().retain();
            }

            private InstancedMesh mesh() {
                return mesh;
            }

            private int firstVertex() {
                return firstVertex;
            }

            private int firstIndex() {
                return firstIndex;
            }

            private int indexCount() {
                return mesh.indexCount();
            }

            private int vertexCount() {
                return vertexCount;
            }

            private int byteSize() {
                return (int) byteSize;
            }

            private ByteBuffer vertexBytes() {
                if (geometry == null) {
                    throw new IllegalStateException("Legacy OBJ MDI slot geometry already released");
                }
                return geometry.vertexBytes();
            }

            private ByteBuffer indexBytes() {
                if (geometry == null) {
                    throw new IllegalStateException("Legacy OBJ MDI slot geometry already released");
                }
                return geometry.indexBytes();
            }

            private void update(int firstVertex, int vertexCount, long byteSize, int firstIndex) {
                this.firstIndex = firstIndex;
                this.firstVertex = firstVertex;
                this.vertexCount = vertexCount;
                this.byteSize = byteSize;
            }

            private void close() {
                IndexedInstancedGeometry retained = geometry;
                geometry = null;
                if (retained != null) {
                    retained.close();
                }
            }
        }

        private static void closeLater(List<GpuMesh> meshes) {
            if (meshes.isEmpty()) {
                return;
            }
            Runnable closer = () -> {
                for (GpuMesh mesh : meshes) {
                    safeClose(mesh, "cached GPU mesh");
                }
            };
            if (RenderSystem.isOnRenderThread()) {
                closer.run();
            } else {
                RenderSystem.recordRenderCall(closer::run);
            }
        }

        private static void closeLater(GpuMesh mesh) {
            closeLater(List.of(mesh));
        }

        private static void closeInstancedLater(List<InstancedMesh> meshes) {
            if (meshes.isEmpty()) {
                return;
            }
            Runnable closer = () -> {
                for (InstancedMesh mesh : meshes) {
                    safeClose(mesh, "instanced mesh");
                }
            };
            if (RenderSystem.isOnRenderThread()) {
                closer.run();
            } else {
                RenderSystem.recordRenderCall(closer::run);
            }
        }

        private static void closeInstancedLater(InstancedMesh mesh) {
            closeInstancedLater(List.of(mesh));
        }

        private void closeInstancedAndEvictMdiLater(InstancedMesh mesh) {
            if (mesh == null) {
                return;
            }
            if (lastInstancedMesh == mesh) {
                clearLastInstancedMesh();
            }
            Runnable closer = () -> {
                mdiAtlas.evictNow(mesh);
                safeClose(mesh, "instanced mesh");
            };
            if (RenderSystem.isOnRenderThread()) {
                closer.run();
            } else {
                RenderSystem.recordRenderCall(closer::run);
            }
        }

        private static void closeIrisLater(List<IrisCompanionMesh> meshes) {
            if (meshes.isEmpty()) {
                return;
            }
            Runnable closer = () -> {
                for (IrisCompanionMesh mesh : meshes) {
                    safeClose(mesh, "Iris companion mesh");
                }
            };
            if (RenderSystem.isOnRenderThread()) {
                closer.run();
            } else {
                RenderSystem.recordRenderCall(closer::run);
            }
        }

        private static void closeIrisLater(IrisCompanionMesh mesh) {
            closeIrisLater(List.of(mesh));
        }

        private static void safeClose(GpuMesh mesh, String context) {
            if (mesh == null) {
                return;
            }
            try {
                mesh.close();
            } catch (Throwable throwable) {
                HbmNtm.LOGGER.error("Legacy OBJ {} cleanup failed", context, throwable);
            }
        }

        private static void safeClose(InstancedMesh mesh, String context) {
            if (mesh == null) {
                return;
            }
            try {
                mesh.close();
            } catch (Throwable throwable) {
                HbmNtm.LOGGER.error("Legacy OBJ {} cleanup failed", context, throwable);
            }
        }

        private static void safeClose(IrisCompanionMesh mesh, String context) {
            if (mesh == null) {
                return;
            }
            try {
                mesh.close();
            } catch (Throwable throwable) {
                HbmNtm.LOGGER.error("Legacy OBJ {} cleanup failed", context, throwable);
            }
        }

        private static boolean isGpuMeshTransientUploadFailure(Throwable throwable) {
            Throwable current = throwable;
            while (current != null) {
                if (current instanceof GpuMeshTemporarilyUnavailableException) {
                    return true;
                }
                current = current.getCause();
            }
            return !RenderSystem.isOnRenderThread() || HbmInstancedGlCompat.currentCapabilities() == null;
        }

        private static final class GpuMeshTemporarilyUnavailableException extends RuntimeException {
            private GpuMeshTemporarilyUnavailableException(String message) {
                super(message);
            }
        }

        private static boolean isIrisCompanionTransientUploadFailure(Throwable throwable) {
            Throwable current = throwable;
            while (current != null) {
                if (current instanceof IrisCompanionTemporarilyUnavailableException) {
                    return true;
                }
                current = current.getCause();
            }
            return !RenderSystem.isOnRenderThread() || HbmInstancedGlCompat.currentCapabilities() == null;
        }

        private static final class IrisCompanionTemporarilyUnavailableException extends RuntimeException {
            private IrisCompanionTemporarilyUnavailableException(String message) {
                super(message);
            }
        }

        private static final class IrisCompanionMesh {
            private static final int CACHED_PROGRAM_SLOTS = 4;
            private static final int MIN_LIGHTMAP_SLOT_CAPACITY = 64;
            private static final int CLIENT_MAPPED_BUFFER_BARRIER_BIT = 0x00004000;

            private IrisCompanionMeshKey key;
            private int vaoId;
            private int vboId;
            private int quadIndexVboId;
            private final int vertexCount;
            private final long byteSize;
            private final VertexFormat format;
            private final float[] lightWeights;
            private final boolean finiteLightWeights;
            private final InstancedMeshBounds bounds;
            private long lightSampleKey;
            private final int glDrawMode;
            private final boolean preserveVertexColors;
            private final Runnable lightmapSlotReuseRecorder;
            private final Runnable lightmapSlotUploadRecorder;
            private final Runnable lightmapStagingFallbackRecorder;
            private final Runnable shaderAttributeCacheHitRecorder;
            private final Runnable shaderAttributeCacheMissRecorder;
            private final Runnable shaderAttributeGenerationInvalidationRecorder;
            private final Runnable shaderAttributePrimedSkipRecorder;
            private final Runnable shaderAttributeVaoBindFailureRecorder;
            private final Map<String, Integer> elementOffsets = new LinkedHashMap<>();
            private final Map<String, VertexFormatElement> elementByName = new LinkedHashMap<>();
            private final int[] cachedPrograms = new int[CACHED_PROGRAM_SLOTS];
            private final int[][] cachedExtendedLocations = new int[CACHED_PROGRAM_SLOTS][9];
            private final int[] boundExtendedLocations = {-2, -2, -2, -2, -2, -2, -2, -2, -2};
            private int colorLocation = -1;
            private int uv1Location = -1;
            private int uv2Location = -1;
            private int lightmapVboId;
            private int lightmapStagingVboId;
            private ByteBuffer lightmapScratch;
            private ByteBuffer lightmapMapped;
            private ShortBuffer lightmapShortView;
            private ByteBuffer lightmapStagingMapped;
            private short[] lightmapSlotScratch = new short[0];
            private long lightmapStagingFence;
            private boolean lightmapPersistentMapped;
            private boolean lightmapStagingAvailable;
            private boolean lightmapStagingAttempted;
            private boolean lightmapPersistentDirty;
            private boolean lightmapStorageFailure;
            private int lightmapDirtyMinSlot = Integer.MAX_VALUE;
            private int lightmapDirtyMaxSlot = -1;
            private int lightmapAllocatedSlots;
            private boolean perVertexLightmapActive;
            private int lightmapCurrentSlot = -1;
            private final it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap lightmapSlotByKey =
                    new it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap();
            private long[] lightmapSlotKeys = new long[0];
            private LegacyRenderLighting.SlicedLightProbe[] lightmapSlotProbes =
                    new LegacyRenderLighting.SlicedLightProbe[0];
            private int[] lightmapSlotNext = new int[0];
            private int lightmapSlotCount;
            private int lightmapEvictCursor;
            private long cachedProgramGeneration = -1L;
            private int nextProgramSlot;
            private boolean closed;
            private long dynamicStorageGeneration;

            private IrisCompanionMesh(IrisCompanionMeshKey key, int vaoId, int vboId, int quadIndexVboId, int vertexCount,
                    long byteSize, VertexFormat format, float[] lightWeights, InstancedMeshBounds bounds,
                    long lightSampleKey, int glDrawMode, boolean preserveVertexColors,
                    Runnable lightmapSlotReuseRecorder, Runnable lightmapSlotUploadRecorder,
                    Runnable lightmapStagingFallbackRecorder, Runnable shaderAttributeCacheHitRecorder,
                    Runnable shaderAttributeCacheMissRecorder,
                    Runnable shaderAttributeGenerationInvalidationRecorder,
                    Runnable shaderAttributePrimedSkipRecorder,
                    Runnable shaderAttributeVaoBindFailureRecorder) {
                this.key = key;
                this.vaoId = vaoId;
                this.vboId = vboId;
                this.quadIndexVboId = quadIndexVboId;
                this.vertexCount = vertexCount;
                this.byteSize = byteSize;
                this.format = format;
                this.lightWeights = lightWeights;
                this.finiteLightWeights = finiteLightmapWeights(lightWeights);
                this.bounds = bounds;
                this.lightSampleKey = lightSampleKey;
                this.glDrawMode = glDrawMode;
                this.preserveVertexColors = preserveVertexColors;
                this.lightmapSlotReuseRecorder = lightmapSlotReuseRecorder;
                this.lightmapSlotUploadRecorder = lightmapSlotUploadRecorder;
                this.lightmapStagingFallbackRecorder = lightmapStagingFallbackRecorder;
                this.shaderAttributeCacheHitRecorder = shaderAttributeCacheHitRecorder;
                this.shaderAttributeCacheMissRecorder = shaderAttributeCacheMissRecorder;
                this.shaderAttributeGenerationInvalidationRecorder = shaderAttributeGenerationInvalidationRecorder;
                this.shaderAttributePrimedSkipRecorder = shaderAttributePrimedSkipRecorder;
                this.shaderAttributeVaoBindFailureRecorder = shaderAttributeVaoBindFailureRecorder;
                Arrays.fill(this.cachedPrograms, -1);
                captureElementOffsets(format);
            }

            private boolean matchesDynamicStorage(IrisCompanionMeshKey next, VertexFormat nextFormat,
                    int nextVertexCount, long nextByteSize, int nextGlDrawMode) {
                return !closed && !preserveVertexColors && !key.uvTransform().gpuMeshCacheable()
                        && key.kind() == next.kind()
                        && java.util.Objects.equals(key.stablePartKey(), next.stablePartKey())
                        && key.geometryKey().equals(next.geometryKey())
                        && key.sprite() == next.sprite()
                        && key.sourceVertices() == next.sourceVertices()
                        && key.sourceMode() == next.sourceMode()
                        && key.smoothing() == next.smoothing()
                        && format.equals(nextFormat)
                        && vertexCount == nextVertexCount && byteSize == nextByteSize
                        && glDrawMode == nextGlDrawMode;
            }

            private long retainedStorageBytes() {
                long lightmapBytes = (long) vertexCount * lightmapAllocatedSlots * Integer.BYTES;
                return byteSize() + (long) lightWeights.length * Float.BYTES + lightmapBytes
                        + (lightmapStagingVboId != 0 ? lightmapBytes : 0L)
                        + (lightmapScratch == null ? 0L : lightmapScratch.capacity())
                        + (long) lightmapSlotScratch.length * Short.BYTES
                        + (long) lightmapSlotKeys.length * Long.BYTES
                        + (long) lightmapSlotNext.length * Integer.BYTES
                        + (long) lightmapSlotProbes.length * Long.BYTES;
            }

            private void captureElementOffsets(VertexFormat format) {
                List<VertexFormatElement> elements = format.getElements();
                List<String> names = format.getElementAttributeNames();
                int offset = 0;
                for (int i = 0; i < elements.size(); i++) {
                    VertexFormatElement element = elements.get(i);
                    String name = names.get(i);
                    elementOffsets.put(name, offset);
                    elementByName.put(name, element);
                    offset += element.getByteSize();
                }
            }

            private void bindStandardAttributes() {
                int stride = format.getVertexSize();
                List<VertexFormatElement> elements = format.getElements();
                int offset = 0;
                int location = 0;
                for (VertexFormatElement element : elements) {
                    if (element.getUsage() != VertexFormatElement.Usage.PADDING && location <= 5) {
                        bindStandardAttribute(location, element, stride, offset);
                        if (element.getUsage() == VertexFormatElement.Usage.COLOR) {
                            colorLocation = location;
                            GL20.glDisableVertexAttribArray(location);
                        } else if (element.getUsage() == VertexFormatElement.Usage.UV && element.getIndex() == 1) {
                            uv1Location = location;
                            GL20.glDisableVertexAttribArray(location);
                        } else if (element.getUsage() == VertexFormatElement.Usage.UV && element.getIndex() == 2) {
                            uv2Location = location;
                            GL20.glDisableVertexAttribArray(location);
                        }
                        location++;
                    }
                    offset += element.getByteSize();
                }
            }

            private void bind() {
                HbmGlVaoSafety.bindVertexArray(vaoId);
                GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vboId);
            }

            private void bindVaoIfNeeded() {
                if (!ensureCompanionVaoBound()) {
                    HbmNtm.LOGGER.warn("Legacy OBJ Iris companion mesh failed to bind VAO {}", vaoId);
                }
            }

            private boolean ensureCompanionVaoBound() {
                if (vaoId <= 0) {
                    return false;
                }
                HbmGlVaoSafety.bindVertexArray(vaoId);
                return HbmGlVaoSafety.currentBinding() == vaoId;
            }

            private void prepareForShader(ShaderInstance shader) {
                if (shader == null || shader.getId() <= 0) {
                    return;
                }
                long generation = HbmShaderCompatibilityDetector.pipelineGeneration();
                if (generation != cachedProgramGeneration) {
                    if (cachedProgramGeneration >= 0L) {
                        shaderAttributeGenerationInvalidationRecorder.run();
                    }
                    Arrays.fill(cachedPrograms, -1);
                    cachedProgramGeneration = generation;
                    nextProgramSlot = 0;
                }
                int programId = shader.getId();
                int cachedSlot = -1;
                for (int i = 0; i < CACHED_PROGRAM_SLOTS; i++) {
                    if (cachedPrograms[i] == programId) {
                        cachedSlot = i;
                        break;
                    }
                }
                if (cachedSlot < 0) {
                    shaderAttributeCacheMissRecorder.run();
                    cachedSlot = nextProgramSlot;
                    int[] locations = cachedExtendedLocations[cachedSlot];
                    locations[0] = GL20.glGetAttribLocation(programId, "iris_Entity");
                    locations[1] = GL20.glGetAttribLocation(programId, "mc_midTexCoord");
                    locations[2] = GL20.glGetAttribLocation(programId, "at_tangent");
                    locations[3] = standardShaderAttribute(programId, "Position");
                    locations[4] = standardShaderAttribute(programId, "Color");
                    locations[5] = standardShaderAttribute(programId, "UV0");
                    locations[6] = standardShaderAttribute(programId, "UV1");
                    locations[7] = standardShaderAttribute(programId, "UV2");
                    locations[8] = standardShaderAttribute(programId, "Normal");
                    cachedPrograms[cachedSlot] = programId;
                    nextProgramSlot = (nextProgramSlot + 1) % CACHED_PROGRAM_SLOTS;
                } else {
                    shaderAttributeCacheHitRecorder.run();
                }
                int[] locations = cachedExtendedLocations[cachedSlot];
                if (Arrays.equals(locations, boundExtendedLocations)) {
                    shaderAttributePrimedSkipRecorder.run();
                    return;
                }
                if (!ensureCompanionVaoBound()) {
                    shaderAttributeVaoBindFailureRecorder.run();
                    throw new IllegalStateException("Legacy OBJ Iris companion VAO unavailable for shader attributes");
                }
                int stride = format.getVertexSize();
                for (int i = 0; i < locations.length; i++) {
                    for (int j = 0; j < i; j++) {
                        if (locations[i] >= 0 && locations[i] == locations[j]) {
                            throw new IllegalStateException("Iris active attributes overlap at slot " + locations[i]);
                        }
                    }
                }
                validateIrisAttribute(locations[0], "iris_Entity");
                validateIrisAttribute(locations[1], "mc_midTexCoord");
                validateIrisAttribute(locations[2], "at_tangent");
                int previousArrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
                try {
                    GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vboId);
                    for (int oldLocation : boundExtendedLocations) {
                        if (oldLocation >= 0) {
                            GL20.glDisableVertexAttribArray(oldLocation);
                        }
                    }
                    // Upload primes NEW_ENTITY slots; a POSITION_COLOR/line shader can use fewer
                    // standard slots and legally place extended attributes inside the old 0..5 range.
                    for (int location = 0; location <= 5; location++) {
                        GL20.glDisableVertexAttribArray(location);
                    }
                    bindIrisAttributeAtLocation(locations[3], "Position", stride);
                    bindIrisAttributeAtLocation(locations[4], "Color", stride);
                    bindIrisAttributeAtLocation(locations[5], "UV0", stride);
                    bindIrisAttributeAtLocation(locations[6], "UV1", stride);
                    bindIrisAttributeAtLocation(locations[7], "UV2", stride);
                    bindIrisAttributeAtLocation(locations[8], "Normal", stride);
                    colorLocation = locations[4];
                    uv1Location = locations[6];
                    uv2Location = locations[7];
                    if (colorLocation >= 0 && !preserveVertexColors) {
                        GL20.glDisableVertexAttribArray(colorLocation);
                    }
                    if (uv1Location >= 0) {
                        GL20.glDisableVertexAttribArray(uv1Location);
                    }
                    if (uv2Location >= 0) {
                        GL20.glDisableVertexAttribArray(uv2Location);
                    }
                    bindIrisAttributeAtLocation(locations[0], "iris_Entity", stride);
                    bindIrisAttributeAtLocation(locations[1], "mc_midTexCoord", stride);
                    bindIrisAttributeAtLocation(locations[2], "at_tangent", stride);
                    System.arraycopy(locations, 0, boundExtendedLocations, 0, locations.length);
                } catch (RuntimeException exception) {
                    Arrays.fill(boundExtendedLocations, -2);
                    throw exception;
                } finally {
                    GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, previousArrayBuffer);
                }
            }

            private static int standardShaderAttribute(int programId, String name) {
                int location = GL20.glGetAttribLocation(programId, "iris_" + name);
                return location >= 0 ? location : GL20.glGetAttribLocation(programId, name);
            }

            private boolean invalidateShaderAttributeCache() {
                boolean hadCachedState = cachedProgramGeneration >= 0L;
                Arrays.fill(cachedPrograms, -1);
                cachedProgramGeneration = -1L;
                nextProgramSlot = 0;
                return hadCachedState;
            }


            private void applyDrawAttributes(int packedLight, int packedOverlay, int red, int green, int blue,
                    int alpha, boolean allowPerVertexLightmap) {
                applyDrawAttributes(packedLight, packedOverlay, red, green, blue, alpha, allowPerVertexLightmap, -1);
            }

            private void applyDrawAttributes(int packedLight, int packedOverlay, int red, int green, int blue,
                    int alpha, boolean allowPerVertexLightmap, int preparedLightmapSlot) {
                if (colorLocation >= 0) {
                    if (preserveVertexColors) {
                        GL20.glEnableVertexAttribArray(colorLocation);
                    } else {
                        HbmIrisRenderBatch.applyConstantColor(colorLocation, red, green, blue, alpha);
                    }
                }
                if (uv1Location >= 0) {
                    HbmIrisRenderBatch.applyConstantOverlay(uv1Location, packedOverlay);
                }
                if (uv2Location >= 0) {
                    if (allowPerVertexLightmap && preparedLightmapSlot >= 0) {
                        bindLightmapSlot(preparedLightmapSlot);
                    } else {
                        GL20.glDisableVertexAttribArray(uv2Location);
                        int constantLight = allowPerVertexLightmap && preparedLightmapSlot < -1
                                ? preparedLightmapSlot & Integer.MAX_VALUE : packedLight;
                        HbmIrisRenderBatch.applyConstantLightmap(uv2Location, constantLight);
                    }
                }
            }

            private int glDrawMode() {
                return glDrawMode;
            }

            private boolean linePrimitive() {
                return glDrawMode == GL11.GL_LINES;
            }

            private int preparePerVertexLightmapSlot(Matrix4f modelView, int packedLight,
                    boolean useSlicedLight) {
                return preparePerVertexLightmapSlot(modelView, packedLight, MIN_LIGHTMAP_SLOT_CAPACITY,
                        useSlicedLight);
            }

            private int preparePerVertexLightmapSlot(Matrix4f modelView, int packedLight, int requiredSlots,
                    boolean useSlicedLight) {
                return preparePerVertexLightmapSlot(samplePerVertexLightProbe(modelView, packedLight, useSlicedLight),
                        requiredSlots);
            }

            private LegacyRenderLighting.SlicedLightProbe samplePerVertexLightProbe(Matrix4f modelView,
                    int packedLight, boolean useSlicedLight) {
                if (packedLight == LightTexture.FULL_BRIGHT) {
                    return LegacyRenderLighting.SlicedLightProbe.uniform(packedLight);
                }
                if (useSlicedLight) {
                    return bounds.sampleSlicedLightProbe(modelView, lightSampleKey, packedLight);
                }
                return LegacyRenderLighting.SlicedLightProbe.from(bounds.sampleLightProbe(modelView, lightSampleKey,
                        packedLight));
            }

            private int preparePerVertexLightmapSlot(LegacyRenderLighting.SlicedLightProbe probe) {
                return preparePerVertexLightmapSlot(probe, MIN_LIGHTMAP_SLOT_CAPACITY);
            }

            private int preparePerVertexLightmapSlot(LegacyRenderLighting.SlicedLightProbe probe,
                    int requiredSlots) {
                if (uv2Location < 0 || vertexCount <= 0 || lightWeights.length < vertexCount * 3) {
                    return -1;
                }
                int uniformLight = finiteLightWeights ? uniformLightmapSlot(probe) : -1;
                if (uniformLight != -1) {
                    lightmapStorageFailure = false;
                    return uniformLight;
                }
                if (!ensureLightmapSlotStorage(requiredSlots)) {
                    lightmapStorageFailure = true;
                    return -1;
                }
                long allocation = allocateLightmapSlot(lightmapKey(probe), probe);
                int slot = (int) (allocation & 0xFFFF_FFFFL);
                boolean reused = (allocation >>> 32) != 0L;
                if (reused) {
                    lightmapSlotReuseRecorder.run();
                } else {
                    try {
                        uploadLightmapSlot(slot, probe);
                    } catch (RuntimeException exception) {
                        clearLightmapSlotCache(lightmapAllocatedSlots);
                        throw exception;
                    }
                    lightmapSlotUploadRecorder.run();
                }
                return slot;
            }

            private static boolean finiteLightmapWeights(float[] weights) {
                for (float weight : weights) {
                    if (!Float.isFinite(weight)) {
                        return false;
                    }
                }
                return true;
            }

            private static int uniformLightmapSlot(LegacyRenderLighting.SlicedLightProbe probe) {
                int packedLight = probe.probe(0);
                for (int i = 1; i < 16; i++) {
                    if (probe.probe(i) != packedLight) {
                        return -1;
                    }
                }
                // -1 remains unprepared; all other negative values carry a draw-owned constant.
                return Integer.MIN_VALUE | LightTexture.pack(
                        Math.max(0, Math.min(15, LightTexture.block(packedLight))),
                        Math.max(0, Math.min(15, LightTexture.sky(packedLight))));
            }

            private boolean ensureLightmapSlotStorage(int requiredSlots) {
                lightmapStorageFailure = false;
                int targetSlots = lightmapTargetSlotCapacity(requiredSlots, lightmapAllocatedSlots);
                if (lightmapAllocatedSlots >= targetSlots && lightmapVboId != 0
                        && (lightmapPersistentMapped ? lightmapMapped != null : lightmapScratch != null)) {
                    return true;
                }
                int perSlotBytes = vertexCount * 4;
                long totalBytes = (long) perSlotBytes * targetSlots;
                if (perSlotBytes <= 0 || totalBytes > Integer.MAX_VALUE) {
                    lightmapStorageFailure = true;
                    return false;
                }
                closeLightmapTargetBuffer();
                releaseLightmapScratch();
                closeLightmapStaging();
                lightmapStagingAvailable = false;
                lightmapStagingAttempted = false;
                int byteSize = (int) totalBytes;
                int previousArrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
                try {
                    lightmapVboId = GL15.glGenBuffers();
                    if (lightmapVboId == 0) {
                        lightmapStorageFailure = true;
                        resetLightmapSlotStorageAfterFailure();
                        return false;
                    }
                    GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, lightmapVboId);
                    if (canUsePersistentLightmapMapping()) {
                        try {
                            int storageFlags = GL44.GL_MAP_WRITE_BIT
                                    | GL44.GL_MAP_PERSISTENT_BIT
                                    | GL44.GL_MAP_COHERENT_BIT
                                    | GL44.GL_DYNAMIC_STORAGE_BIT;
                            GL44.glBufferStorage(GL15.GL_ARRAY_BUFFER, totalBytes, storageFlags);
                            int mapFlags = GL44.GL_MAP_WRITE_BIT
                                    | GL44.GL_MAP_PERSISTENT_BIT
                                    | GL44.GL_MAP_COHERENT_BIT;
                            lightmapMapped = GL30.glMapBufferRange(GL15.GL_ARRAY_BUFFER, 0L, totalBytes, mapFlags);
                            if (lightmapMapped != null) {
                                lightmapMapped.order(ByteOrder.nativeOrder());
                                lightmapShortView = lightmapMapped.asShortBuffer();
                                lightmapPersistentMapped = true;
                            }
                        } catch (Throwable ignored) {
                            lightmapMapped = null;
                            lightmapShortView = null;
                            lightmapPersistentMapped = false;
                        }
                    }
                    if (!lightmapPersistentMapped) {
                        closeLightmapTargetBuffer();
                        lightmapVboId = GL15.glGenBuffers();
                        if (lightmapVboId == 0) {
                            lightmapStorageFailure = true;
                            resetLightmapSlotStorageAfterFailure();
                            return false;
                        }
                        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, lightmapVboId);
                        if (lightmapScratch == null || lightmapScratch.capacity() < byteSize) {
                            releaseLightmapScratch();
                            try {
                                lightmapScratch = MemoryUtil.memAlloc(byteSize).order(ByteOrder.nativeOrder());
                                lightmapShortView = lightmapScratch.asShortBuffer();
                            } catch (Throwable allocationFailure) {
                                lightmapStorageFailure = true;
                                if (lightmapVboId != 0) {
                                    GL15.glDeleteBuffers(lightmapVboId);
                                    lightmapVboId = 0;
                                }
                                resetLightmapSlotStorageAfterFailure();
                                return false;
                            }
                        }
                        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, totalBytes, GL15.GL_STREAM_DRAW);
                        if (canUsePersistentLightmapMapping()) {
                            tryCreateLightmapStaging(totalBytes);
                        }
                    }
                } catch (Throwable allocationFailure) {
                    lightmapStorageFailure = true;
                    resetLightmapSlotStorageAfterFailure();
                    return false;
                } finally {
                    GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER,
                            previousArrayBuffer == lightmapVboId ? 0 : previousArrayBuffer);
                }
                lightmapAllocatedSlots = targetSlots;
                perVertexLightmapActive = false;
                lightmapCurrentSlot = -1;
                clearLightmapSlotCache(targetSlots);
                clearLightmapDirtyRange();
                lightmapPersistentDirty = false;
                return true;
            }

            private boolean consumeLightmapStorageFailureFlag() {
                boolean failure = lightmapStorageFailure;
                lightmapStorageFailure = false;
                return failure;
            }

            private void closeLightmapTargetBuffer() {
                int targetVbo = lightmapVboId;
                if (targetVbo != 0) {
                    GlObjectDeleteGuard guard = GlObjectDeleteGuard.snapshot();
                    try {
                        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, targetVbo);
                        if (lightmapPersistentMapped && lightmapMapped != null) {
                            GL15.glUnmapBuffer(GL15.GL_ARRAY_BUFFER);
                        }
                    } catch (Throwable ignored) {
                    } finally {
                        try {
                            GL15.glDeleteBuffers(targetVbo);
                        } catch (Throwable ignored) {
                        }
                        lightmapVboId = 0;
                        guard.restoreAfterDeleting(0, targetVbo);
                    }
                }
                lightmapMapped = null;
                lightmapPersistentMapped = false;
                lightmapShortView = null;
                perVertexLightmapActive = false;
                lightmapCurrentSlot = -1;
                HbmIrisRenderBatch.invalidateLightmapAttributeCache();
            }

            private void resetLightmapSlotStorageAfterFailure() {
                closeLightmapTargetBuffer();
                releaseLightmapScratch();
                closeLightmapStaging();
                lightmapAllocatedSlots = 0;
                perVertexLightmapActive = false;
                lightmapCurrentSlot = -1;
                clearLightmapSlotCache(0);
                clearLightmapDirtyRange();
                lightmapPersistentDirty = false;
                lightmapStagingAvailable = false;
                lightmapStagingAttempted = false;
            }

            private static int lightmapTargetSlotCapacity(int requiredSlots, int currentSlots) {
                int targetSlots = Math.max(MIN_LIGHTMAP_SLOT_CAPACITY,
                        currentSlots > 0 ? currentSlots : MIN_LIGHTMAP_SLOT_CAPACITY);
                int required = Math.max(MIN_LIGHTMAP_SLOT_CAPACITY, requiredSlots);
                while (targetSlots < required && targetSlots < (1 << 30)) {
                    targetSlots <<= 1;
                }
                return Math.max(targetSlots, required);
            }

            private void releaseLightmapScratch() {
                ByteBuffer scratch = lightmapScratch;
                lightmapScratch = null;
                if (!lightmapPersistentMapped) {
                    lightmapShortView = null;
                }
                if (scratch != null) {
                    MemoryUtil.memFree((Buffer) scratch);
                }
            }

            private static boolean canUsePersistentLightmapMapping() {
                try {
                    GLCapabilities capabilities = HbmInstancedGlCompat.currentCapabilities();
                    return capabilities != null && (capabilities.OpenGL44 || capabilities.GL_ARB_buffer_storage);
                } catch (Throwable ignored) {
                    return false;
                }
            }

            private void tryCreateLightmapStaging(long totalBytes) {
                lightmapStagingAttempted = true;
                try {
                    lightmapStagingVboId = GL15.glGenBuffers();
                    if (lightmapStagingVboId == 0) {
                        return;
                    }
                    GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, lightmapStagingVboId);
                    int storageFlags = GL44.GL_MAP_WRITE_BIT
                            | GL44.GL_MAP_PERSISTENT_BIT
                            | GL44.GL_DYNAMIC_STORAGE_BIT;
                    GL44.glBufferStorage(GL15.GL_ARRAY_BUFFER, totalBytes, storageFlags);
                    int mapFlags = GL44.GL_MAP_WRITE_BIT
                            | GL44.GL_MAP_PERSISTENT_BIT
                            | GL44.GL_MAP_FLUSH_EXPLICIT_BIT;
                    lightmapStagingMapped = GL30.glMapBufferRange(GL15.GL_ARRAY_BUFFER, 0L, totalBytes, mapFlags);
                    if (lightmapStagingMapped != null) {
                        lightmapStagingMapped.order(ByteOrder.nativeOrder());
                        lightmapStagingAvailable = true;
                    }
                } catch (Throwable ignored) {
                    closeLightmapStaging();
                }
            }

            private void clearLightmapSlotCache(int capacity) {
                lightmapSlotByKey.clear();
                lightmapSlotKeys = new long[capacity];
                lightmapSlotProbes = new LegacyRenderLighting.SlicedLightProbe[capacity];
                lightmapSlotNext = new int[capacity];
                Arrays.fill(lightmapSlotNext, -1);
                lightmapSlotCount = 0;
                lightmapEvictCursor = 0;
            }

            private boolean matchesLightmapSlot(int slot, LegacyRenderLighting.SlicedLightProbe probe) {
                if (slot < 0 || slot >= lightmapSlotCount) {
                    return false;
                }
                LegacyRenderLighting.SlicedLightProbe cached = lightmapSlotProbes[slot];
                if (cached == probe) {
                    return true;
                }
                if (cached == null || probe == null) {
                    return false;
                }
                for (int i = 0; i < 16; i++) {
                    if (cached.probe(i) != probe.probe(i)) {
                        return false;
                    }
                }
                return true;
            }

            private long allocateLightmapSlot(long lightmapKey, LegacyRenderLighting.SlicedLightProbe probe) {
                if (lightmapKey == 0L) {
                    lightmapKey = 1L;
                }
                int capacity = Math.max(MIN_LIGHTMAP_SLOT_CAPACITY, lightmapAllocatedSlots);
                for (int cachedSlot = lightmapSlotByKey.getOrDefault(lightmapKey, -1); cachedSlot >= 0;
                        cachedSlot = lightmapSlotNext[cachedSlot]) {
                    if (matchesLightmapSlot(cachedSlot, probe)) {
                        return (1L << 32) | (cachedSlot & 0xFFFF_FFFFL);
                    }
                }
                int slot;
                if (lightmapSlotCount < capacity) {
                    slot = lightmapSlotCount++;
                } else {
                    slot = lightmapEvictCursor++;
                    if (lightmapEvictCursor >= capacity) {
                        lightmapEvictCursor = 0;
                    }
                    long evictedKey = lightmapSlotKeys[slot];
                    int head = lightmapSlotByKey.getOrDefault(evictedKey, -1);
                    if (head == slot) {
                        if (lightmapSlotNext[slot] < 0) {
                            lightmapSlotByKey.remove(evictedKey);
                        } else {
                            lightmapSlotByKey.put(evictedKey, lightmapSlotNext[slot]);
                        }
                    } else {
                        for (int previous = head; previous >= 0; previous = lightmapSlotNext[previous]) {
                            if (lightmapSlotNext[previous] == slot) {
                                lightmapSlotNext[previous] = lightmapSlotNext[slot];
                                break;
                            }
                        }
                    }
                }
                lightmapSlotKeys[slot] = lightmapKey;
                lightmapSlotProbes[slot] = probe;
                lightmapSlotNext[slot] = lightmapSlotByKey.getOrDefault(lightmapKey, -1);
                lightmapSlotByKey.put(lightmapKey, slot);
                return slot & 0xFFFF_FFFFL;
            }

            private static long lightmapKey(LegacyRenderLighting.SlicedLightProbe probe) {
                long key = 1469598103934665603L;
                for (int i = 0; i < 16; i++) {
                    int packedLight = probe.probe(i);
                    key ^= packedLight & 0xFFFFFFFFL;
                    key *= 1099511628211L;
                }
                return key == 0L ? 1L : key;
            }

            private void uploadLightmapSlot(int slot, LegacyRenderLighting.SlicedLightProbe probe) {
                ShortBuffer slotShorts = lightmapShortView;
                if (slotShorts == null) {
                    return;
                }
                int requiredShorts = vertexCount * 2;
                if (requiredShorts <= 0) {
                    return;
                }
                int shortOffset = slot * requiredShorts;
                if (shortOffset < 0 || shortOffset + requiredShorts > slotShorts.capacity()) {
                    return;
                }
                if (lightmapSlotScratch.length < requiredShorts) {
                    lightmapSlotScratch = new short[requiredShorts];
                }
                for (int vertex = 0; vertex < vertexCount; vertex++) {
                    int offset = vertex * 3;
                    float x = lightWeights[offset];
                    float y = lightWeights[offset + 1];
                    float z = lightWeights[offset + 2];
                    int target = vertex * 2;
                    lightmapSlotScratch[target] = (short) interpolateBlockLight(probe, x, y, z);
                    lightmapSlotScratch[target + 1] = (short) interpolateSkyLight(probe, x, y, z);
                }
                ShortBuffer slotView = slotShorts.duplicate();
                slotView.position(shortOffset);
                slotView.put(lightmapSlotScratch, 0, requiredShorts);
                if (lightmapPersistentMapped) {
                    lightmapPersistentDirty = true;
                } else {
                    markLightmapSlotDirty(slot);
                }
            }

            private void markLightmapSlotDirty(int slot) {
                lightmapDirtyMinSlot = Math.min(lightmapDirtyMinSlot, slot);
                lightmapDirtyMaxSlot = Math.max(lightmapDirtyMaxSlot, slot);
            }

            private void finishPreparedLightmapWrites() {
                if (lightmapPersistentMapped) {
                    if (lightmapPersistentDirty) {
                        flushPersistentLightmapWrites();
                        lightmapPersistentDirty = false;
                    }
                    return;
                }
                if (lightmapDirtyMaxSlot < lightmapDirtyMinSlot || lightmapScratch == null || lightmapVboId == 0) {
                    return;
                }
                int perSlotBytes = vertexCount * 4;
                int firstSlot = lightmapDirtyMinSlot;
                int slotCount = lightmapDirtyMaxSlot - lightmapDirtyMinSlot + 1;
                int byteOffset = firstSlot * perSlotBytes;
                int byteSize = slotCount * perSlotBytes;
                if (byteOffset < 0 || byteOffset + byteSize > lightmapScratch.capacity()) {
                    clearLightmapDirtyRange();
                    lightmapScratch.clear();
                    return;
                }
                ByteBuffer rangeBytes = lightmapScratch.duplicate().order(ByteOrder.nativeOrder());
                rangeBytes.position(byteOffset);
                rangeBytes.limit(byteOffset + byteSize);
                rangeBytes = rangeBytes.slice().order(ByteOrder.nativeOrder());
                int previousArrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
                int previousCopyReadBuffer = GL11.glGetInteger(GL31.GL_COPY_READ_BUFFER);
                int previousCopyWriteBuffer = GL11.glGetInteger(GL31.GL_COPY_WRITE_BUFFER);
                try {
                    if (!uploadLightmapRangeViaStaging(byteOffset, byteSize, rangeBytes)) {
                        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, lightmapVboId);
                        GL15.glBufferSubData(GL15.GL_ARRAY_BUFFER, byteOffset, rangeBytes);
                    }
                } finally {
                    GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, previousArrayBuffer);
                    GL15.glBindBuffer(GL31.GL_COPY_READ_BUFFER, previousCopyReadBuffer);
                    GL15.glBindBuffer(GL31.GL_COPY_WRITE_BUFFER, previousCopyWriteBuffer);
                    lightmapScratch.clear();
                    clearLightmapDirtyRange();
                }
            }

            private void clearLightmapDirtyRange() {
                lightmapDirtyMinSlot = Integer.MAX_VALUE;
                lightmapDirtyMaxSlot = -1;
            }

            private boolean uploadLightmapRangeViaStaging(int byteOffset, int byteSize, ByteBuffer rangeBytes) {
                if (!lightmapStagingAvailable || lightmapStagingVboId == 0 || lightmapStagingMapped == null) {
                    if (lightmapStagingAttempted) {
                        lightmapStagingFallbackRecorder.run();
                    }
                    return false;
                }
                if (lightmapStagingFence != 0L) {
                    int wait = GL32.glClientWaitSync(lightmapStagingFence, 0, 0L);
                    if (wait == GL32.GL_TIMEOUT_EXPIRED) {
                        lightmapStagingFallbackRecorder.run();
                        return false;
                    }
                    GL32.glDeleteSync(lightmapStagingFence);
                    lightmapStagingFence = 0L;
                }
                try {
                    ByteBuffer source = rangeBytes.duplicate().order(ByteOrder.nativeOrder());
                    ByteBuffer staging = lightmapStagingMapped.duplicate().order(ByteOrder.nativeOrder());
                    staging.position(byteOffset);
                    staging.limit(byteOffset + byteSize);
                    staging.put(source);

                    GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, lightmapStagingVboId);
                    GL30.glFlushMappedBufferRange(GL15.GL_ARRAY_BUFFER, byteOffset, byteSize);
                    GL15.glBindBuffer(GL31.GL_COPY_READ_BUFFER, lightmapStagingVboId);
                    GL15.glBindBuffer(GL31.GL_COPY_WRITE_BUFFER, lightmapVboId);
                    GL31.glCopyBufferSubData(GL31.GL_COPY_READ_BUFFER, GL31.GL_COPY_WRITE_BUFFER,
                            byteOffset, byteOffset, byteSize);
                    lightmapStagingFence = GL32.glFenceSync(GL32.GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
                    return true;
                } catch (Throwable ignored) {
                    lightmapStagingFallbackRecorder.run();
                    return false;
                }
            }

            private static void flushPersistentLightmapWrites() {
                try {
                    GLCapabilities capabilities = HbmInstancedGlCompat.currentCapabilities();
                    if (capabilities != null && capabilities.OpenGL42) {
                        GL42.glMemoryBarrier(CLIENT_MAPPED_BUFFER_BARRIER_BIT);
                    }
                } catch (Throwable ignored) {
                }
            }

            private boolean activatePerVertexLightmap() {
                if (uv2Location < 0 || lightmapVboId == 0 || lightmapAllocatedSlots <= 0) {
                    return false;
                }
                if (!ensureCompanionVaoBound()) {
                    HbmNtm.LOGGER.warn("Legacy OBJ Iris companion mesh failed to bind VAO {} for lightmap slot",
                            vaoId);
                    return false;
                }
                if (perVertexLightmapActive) {
                    return true;
                }
                int previousArrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
                try {
                    GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, lightmapVboId);
                    GL30.glVertexAttribIPointer(uv2Location, 2, GL11.GL_UNSIGNED_SHORT, 4, 0L);
                    GL20.glEnableVertexAttribArray(uv2Location);
                } finally {
                    GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, previousArrayBuffer);
                }
                perVertexLightmapActive = true;
                lightmapCurrentSlot = 0;
                HbmIrisRenderBatch.invalidateLightmapAttributeCache();
                return true;
            }

            private void bindLightmapSlot(int slot) {
                if (uv2Location < 0 || slot < 0 || slot >= lightmapAllocatedSlots || lightmapVboId == 0) {
                    return;
                }
                if (!activatePerVertexLightmap()) {
                    return;
                }
                if (slot == lightmapCurrentSlot) {
                    return;
                }
                long byteOffset = (long) slot * vertexCount * 4L;
                int previousArrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
                try {
                    GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, lightmapVboId);
                    GL30.glVertexAttribIPointer(uv2Location, 2, GL11.GL_UNSIGNED_SHORT, 4, byteOffset);
                } finally {
                    GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, previousArrayBuffer);
                }
                lightmapCurrentSlot = slot;
                HbmIrisRenderBatch.invalidateLightmapAttributeCache();
            }

            private void restoreConstantLightmap() {
                if (uv2Location < 0 || !perVertexLightmapActive) {
                    return;
                }
                int previousVao = HbmGlVaoSafety.currentBinding();
                try {
                    if (ensureCompanionVaoBound()) {
                        GL20.glDisableVertexAttribArray(uv2Location);
                    } else {
                        HbmNtm.LOGGER.warn(
                                "Legacy OBJ Iris companion mesh failed to bind VAO {} for lightmap restore",
                                vaoId);
                    }
                } finally {
                    HbmGlVaoSafety.bindVertexArray(previousVao);
                    perVertexLightmapActive = false;
                    lightmapCurrentSlot = -1;
                    HbmIrisRenderBatch.invalidateLightmapAttributeCache();
                }
            }

            private static int interpolateBlockLight(LegacyRenderLighting.SlicedLightProbe probe, float x, float y,
                    float z) {
                return clampLight(Math.round(interpolateSlicedLight(probe, x, y, z, true) * 16.0F));
            }

            private static int interpolateSkyLight(LegacyRenderLighting.SlicedLightProbe probe, float x, float y,
                    float z) {
                return clampLight(Math.round(interpolateSlicedLight(probe, x, y, z, false) * 16.0F));
            }

            private static float interpolateSlicedLight(LegacyRenderLighting.SlicedLightProbe probe,
                    float x, float y, float z, boolean block) {
                float scaledY = clampUnit(y) * 3.0F;
                int slice0 = Math.max(0, Math.min(3, (int) Math.floor(scaledY)));
                int slice1 = Math.min(slice0 + 1, 3);
                float sliceWeight = clampUnit(scaledY - slice0);
                float v0 = interpolateSlicedLayer(probe, slice0, x, z, block);
                float v1 = interpolateSlicedLayer(probe, slice1, x, z, block);
                return v0 + (v1 - v0) * sliceWeight;
            }

            private static float interpolateSlicedLayer(LegacyRenderLighting.SlicedLightProbe probe,
                    int slice, float x, float z, boolean block) {
                int base = slice * 4;
                float c00 = lightComponent(probe.probe(base), block);
                float c10 = lightComponent(probe.probe(base + 1), block);
                float c01 = lightComponent(probe.probe(base + 2), block);
                float c11 = lightComponent(probe.probe(base + 3), block);
                float z0 = c00 + (c01 - c00) * clampUnit(z);
                float z1 = c10 + (c11 - c10) * clampUnit(z);
                return z0 + (z1 - z0) * clampUnit(x);
            }

            private static int lightComponent(int packedLight, boolean block) {
                return block ? LightTexture.block(packedLight) : LightTexture.sky(packedLight);
            }

            private static int clampLight(int value) {
                return Math.max(0, Math.min(240, value));
            }

            private static float clampUnit(float value) {
                return Math.max(0.0F, Math.min(1.0F, value));
            }

            private void bindIrisAttribute(int programId, String name, int stride) {
                Integer offset = elementOffsets.get(name);
                VertexFormatElement element = elementByName.get(name);
                if (offset == null || element == null) {
                    return;
                }
                if (vaoId <= 0 || vboId <= 0) {
                    shaderAttributeVaoBindFailureRecorder.run();
                    return;
                }
                if (!ensureCompanionVaoBound()) {
                    shaderAttributeVaoBindFailureRecorder.run();
                    HbmNtm.LOGGER.warn(
                            "Legacy OBJ Iris companion mesh failed to bind VAO {} for Iris attribute {}",
                            vaoId, name);
                    return;
                }
                GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vboId);
                int location = GL20.glGetAttribLocation(programId, name);
                if (location < 0) {
                    return;
                }
                bindIrisAttributeAtLocation(location, name, stride);
            }

            private void bindIrisAttributeAtLocation(int location, String name, int stride) {
                if (location < 0) {
                    return;
                }
                Integer offset = elementOffsets.get(name);
                VertexFormatElement element = elementByName.get(name);
                if (offset == null || element == null) {
                    return;
                }
                int type = element.getType().getGlType();
                int count = element.getCount();
                if (isIrisIntegerAttribute(name, element, type)) {
                    GL30.glVertexAttribIPointer(location, count, type, stride, offset);
                } else {
                    GL20.glVertexAttribPointer(location, count, type, shouldNormalizeIrisAttribute(name, element),
                            stride, offset);
                }
                GL20.glEnableVertexAttribArray(location);
            }

            private void validateIrisAttribute(int location, String name) {
                if (location >= 0 && (!elementOffsets.containsKey(name) || !elementByName.containsKey(name))) {
                    throw new IllegalStateException("Iris companion format lacks active attribute " + name);
                }
            }

            private static void bindStandardAttribute(int location, VertexFormatElement element, int stride,
                    int offset) {
                int type = element.getType().getGlType();
                int count = element.getCount();
                if (isStandardIntegerAttribute(element)) {
                    GL30.glVertexAttribIPointer(location, count, type, stride, offset);
                } else {
                    GL20.glVertexAttribPointer(location, count, type, shouldNormalize(element), stride, offset);
                }
                GL20.glEnableVertexAttribArray(location);
            }

            private static void bindAttribute(int location, VertexFormatElement element, int stride, int offset) {
                int type = element.getType().getGlType();
                int count = element.getCount();
                if (isIntegerAttribute(element, type)) {
                    GL30.glVertexAttribIPointer(location, count, type, stride, offset);
                } else {
                    GL20.glVertexAttribPointer(location, count, type, shouldNormalize(element), stride, offset);
                }
                GL20.glEnableVertexAttribArray(location);
            }

            private static boolean shouldNormalize(VertexFormatElement element) {
                return element.getUsage() == VertexFormatElement.Usage.COLOR
                        || element.getUsage() == VertexFormatElement.Usage.NORMAL;
            }

            private static boolean shouldNormalizeIrisAttribute(String name, VertexFormatElement element) {
                return "at_tangent".equals(name) || element.getUsage() == VertexFormatElement.Usage.NORMAL
                        || element.getUsage() == VertexFormatElement.Usage.COLOR;
            }

            private static boolean isStandardIntegerAttribute(VertexFormatElement element) {
                return element.getUsage() == VertexFormatElement.Usage.UV
                        && (element.getIndex() == 1 || element.getIndex() == 2);
            }

            private static boolean isIntegerAttribute(VertexFormatElement element, int type) {
                if (element.getUsage() == VertexFormatElement.Usage.UV
                        && (element.getIndex() == 1 || element.getIndex() == 2)) {
                    return true;
                }
                return type == GL11.GL_BYTE
                        || type == GL11.GL_UNSIGNED_BYTE
                        || type == GL11.GL_SHORT
                        || type == GL11.GL_UNSIGNED_SHORT
                        || type == GL11.GL_INT
                        || type == GL11.GL_UNSIGNED_INT;
            }

            private static boolean isIrisIntegerAttribute(String name, VertexFormatElement element, int type) {
                if ("at_tangent".equals(name) || element.getUsage() == VertexFormatElement.Usage.COLOR
                        || element.getUsage() == VertexFormatElement.Usage.NORMAL) {
                    return false;
                }
                return isIntegerAttribute(element, type);
            }

            private int vertexCount() {
                return vertexCount;
            }

            private long byteSize() {
                return byteSize + (quadIndexVboId == 0 ? 0L : (long) vertexCount * Integer.BYTES);
            }

            private void close() {
                if (closed) {
                    return;
                }
                closed = true;
                GlObjectDeleteGuard guard = GlObjectDeleteGuard.snapshot();
                int deletedVao = vaoId;
                int deletedVbo = vboId;
                int deletedLightmapVbo = lightmapVboId;
                int deletedStagingVbo = lightmapStagingVboId;
                int deletedQuadIndexVbo = quadIndexVboId;
                ByteBuffer scratchToFree = lightmapScratch;
                vaoId = 0;
                vboId = 0;
                quadIndexVboId = 0;
                lightmapScratch = null;
                lightmapShortView = null;
                Throwable failure = null;
                try {
                    if (lightmapVboId != 0) {
                        int targetLightmapVbo = lightmapVboId;
                        if (lightmapPersistentMapped) {
                            int previousArrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
                            try {
                                GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, targetLightmapVbo);
                                failure = GlObjectDeleteGuard.restoreStep(failure,
                                        () -> GL15.glUnmapBuffer(GL15.GL_ARRAY_BUFFER));
                            } finally {
                                int restoreArrayBuffer = previousArrayBuffer;
                                failure = GlObjectDeleteGuard.restoreStep(failure,
                                        () -> GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, restoreArrayBuffer));
                            }
                        }
                        failure = GlObjectDeleteGuard.restoreStep(failure,
                                () -> GL15.glDeleteBuffers(targetLightmapVbo));
                        lightmapVboId = 0;
                    }
                    failure = closeLightmapStaging(failure);
                    lightmapMapped = null;
                    lightmapPersistentMapped = false;
                    lightmapStagingAvailable = false;
                    lightmapAllocatedSlots = 0;
                    perVertexLightmapActive = false;
                    lightmapCurrentSlot = -1;
                    HbmIrisRenderBatch.invalidateLightmapAttributeCache();
                    clearLightmapSlotCache(0);
                    clearLightmapDirtyRange();
                    lightmapPersistentDirty = false;
                    if (deletedVbo != 0) {
                        failure = GlObjectDeleteGuard.restoreStep(failure, () -> GL15.glDeleteBuffers(deletedVbo));
                    }
                    if (deletedQuadIndexVbo != 0) {
                        failure = GlObjectDeleteGuard.restoreStep(failure,
                                () -> GL15.glDeleteBuffers(deletedQuadIndexVbo));
                    }
                    if (deletedVao != 0) {
                        failure = GlObjectDeleteGuard.restoreStep(failure,
                                () -> GL30.glDeleteVertexArrays(deletedVao));
                    }
                } finally {
                    guard.restoreAfterDeleting(deletedVao, deletedVbo, deletedLightmapVbo, deletedStagingVbo,
                            deletedQuadIndexVbo);
                    if (scratchToFree != null) {
                        MemoryUtil.memFree((Buffer) scratchToFree);
                    }
                }
                if (failure != null) {
                    throw new IllegalStateException("Legacy OBJ Iris companion mesh cleanup failed", failure);
                }
            }

            @Override
            public String toString() {
                return key.toString();
            }

            private void closeLightmapStaging() {
                Throwable failure = closeLightmapStaging(null);
                if (failure != null) {
                    throw new IllegalStateException("Legacy OBJ Iris companion lightmap staging cleanup failed",
                            failure);
                }
            }

            private Throwable closeLightmapStaging(Throwable failure) {
                if (lightmapStagingFence != 0L) {
                    long fence = lightmapStagingFence;
                    failure = GlObjectDeleteGuard.restoreStep(failure, () -> GL32.glDeleteSync(fence));
                    lightmapStagingFence = 0L;
                }
                if (lightmapStagingVboId != 0) {
                    GlObjectDeleteGuard guard = GlObjectDeleteGuard.snapshot();
                    int deletedStagingVbo = lightmapStagingVboId;
                    int previousArrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
                    try {
                        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, lightmapStagingVboId);
                        if (lightmapStagingMapped != null) {
                            failure = GlObjectDeleteGuard.restoreStep(failure,
                                    () -> GL15.glUnmapBuffer(GL15.GL_ARRAY_BUFFER));
                        }
                    } finally {
                        int restoreArrayBuffer = previousArrayBuffer;
                        failure = GlObjectDeleteGuard.restoreStep(failure,
                                () -> GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, restoreArrayBuffer));
                    }
                    try {
                        int targetStagingVbo = lightmapStagingVboId;
                        failure = GlObjectDeleteGuard.restoreStep(failure,
                                () -> GL15.glDeleteBuffers(targetStagingVbo));
                        lightmapStagingVboId = 0;
                    } finally {
                        guard.restoreAfterDeleting(0, deletedStagingVbo);
                    }
                }
                lightmapStagingMapped = null;
                lightmapStagingAvailable = false;
                return failure;
            }

        }

        private static int instancedTailPriority(LegacyTexturedRenderMode renderMode) {
            if (isInstancedNormalAlphaMode(renderMode)) {
                return 3;
            }
            if (isInstancedAdditiveMode(renderMode)) {
                return 2;
            }
            if (isGlintRenderMode(renderMode)) {
                return 1;
            }
            return 0;
        }
    }

    private static final class CpuPreparedRenderBackend implements RenderBackend {
        private static final RenderBackendCapabilities CAPABILITIES = new RenderBackendCapabilities(
                true,
                true,
                true,
                true,
                true,
                true,
                true,
                true,
                false,
                false);

        private final AtomicLong reloadClears = new AtomicLong();
        private final AtomicLong backendClears = new AtomicLong();
        private final AtomicLong clientDisconnectClears = new AtomicLong();
        private final AtomicLong shaderReloadClears = new AtomicLong();
        private final AtomicLong manualClears = new AtomicLong();
        private final AtomicLong backendClearGeneration = new AtomicLong();
        private volatile RenderBackendClearReason lastClearReason = RenderBackendClearReason.MANUAL;
        private final AtomicLong backendFlushes = new AtomicLong();
        private final AtomicLong afterBlockEntitiesFlushes = new AtomicLong();
        private final AtomicLong manualFlushes = new AtomicLong();
        private final AtomicLong backendFlushGeneration = new AtomicLong();
        private volatile RenderBackendFlushStage lastFlushStage = RenderBackendFlushStage.MANUAL;
        private long texturedBatches;
        private long texturedVertices;
        private long spriteBatches;
        private long spriteVertices;
        private long untexturedBatches;
        private long untexturedVertices;
        private long texturedDrawCalls;
        private long spriteDrawCalls;
        private long untexturedDrawCalls;
        private long textureSwitches;
        private long renderModeSwitches;
        private long texturedClippedFallbackBatches;
        private long texturedClippedFallbackVertices;
        private long untexturedClippedFallbackBatches;
        private long untexturedClippedFallbackVertices;
        private final AtomicLong frameGeneration = new AtomicLong();
        private long currentFrameTexturedBatches;
        private long currentFrameTexturedVertices;
        private long currentFrameSpriteBatches;
        private long currentFrameSpriteVertices;
        private long currentFrameUntexturedBatches;
        private long currentFrameUntexturedVertices;
        private long currentFrameCpuFallbackBatches;
        private long currentFrameCpuFallbackVertices;
        private long currentFrameBackendFlushes;
        private long currentFrameEstimatedDrawCalls;
        private long currentFrameTextureSwitches;
        private long lastFrameTexturedBatches;
        private long lastFrameTexturedVertices;
        private long lastFrameSpriteBatches;
        private long lastFrameSpriteVertices;
        private long lastFrameUntexturedBatches;
        private long lastFrameUntexturedVertices;
        private long lastFrameCpuFallbackBatches;
        private long lastFrameCpuFallbackVertices;
        private long lastFrameBackendFlushes;
        private long lastFrameEstimatedDrawCalls;
        private long lastFrameTextureSwitches;
        private volatile ResourceLocation lastTextureLocation;
        private volatile TextureAtlasSprite lastSprite;
        private volatile LegacyTexturedRenderMode lastRenderMode;
        private volatile RenderBackendFallbackReason lastFallbackReason = RenderBackendFallbackReason.NONE;

        @Override
        public boolean prepareTexturedCpuSequence(TexturedPreparedSequence sequence, PreparedBatch batch,
                ResourceLocation textureLocation, MultiBufferSource buffer, int packedLight, int packedOverlay,
                int red, int green, int blue, int alpha, boolean legacyShadow, boolean smoothing,
                LegacyTexturedRenderMode renderMode, UvTransform uvTransform,
                RenderBackendFallbackReason fallbackReason) {
            sequence.prepare(null, this, batch, textureLocation, buffer, packedLight, packedOverlay, red, green,
                    blue, alpha, legacyShadow, smoothing, renderMode, uvTransform, fallbackReason);
            return true;
        }

        @Override
        public void renderTextured(PreparedBatch batch, ResourceLocation textureLocation, PoseStack poseStack,
                MultiBufferSource buffer, int packedLight, int packedOverlay, int red, int green, int blue, int alpha,
                boolean legacyShadow, boolean smoothing, LegacyTexturedRenderMode renderMode, UvTransform uvTransform) {
            if (batch.empty()) {
                return;
            }
            VertexConsumer quadConsumer = null;
            VertexConsumer triangleConsumer = null;
            PoseStack.Pose pose = poseStack.last();
            Matrix4f position = pose.pose();
            Matrix3f normal = pose.normal();
            LegacyTexturedRenderMode alphaMode = renderModeForPose(renderMode, position).withAlpha(alpha);
            recordTexturedBatch(batch.vertexCount(), textureLocation, alphaMode);
            boolean consolidate = guiTriangleConsolidationAllowed(alphaMode, buffer);
            List<PreparedVertex> quadVertices = batch.quadVertices();
            if (!quadVertices.isEmpty()) {
                recordTexturedDrawCall();
                if (quadConsumer == null) {
                    quadConsumer = bufferedTexturedConsumer(alphaMode, textureLocation,
                            consolidate ? VertexFormat.Mode.TRIANGLES : VertexFormat.Mode.QUADS, buffer);
                }
                emitTexturedPreparedVertices(consolidate ? GUI_VERTEX_CACHE.get().triangles(quadVertices) : quadVertices,
                        quadConsumer, position, normal, packedLight, packedOverlay,
                        red, green, blue, alpha, legacyShadow, smoothing, uvTransform);
            }
            List<PreparedVertex> triangleVertices = batch.triangleVertices();
            if (!triangleVertices.isEmpty()) {
                recordTexturedDrawCall();
                if (triangleConsumer == null) {
                    triangleConsumer = bufferedTexturedConsumer(alphaMode, textureLocation, VertexFormat.Mode.TRIANGLES, buffer);
                }
                emitTexturedPreparedVertices(triangleVertices, triangleConsumer, position, normal, packedLight, packedOverlay,
                        red, green, blue, alpha, legacyShadow, smoothing, uvTransform);
            }
        }

        private void recordTexturedBatch(int vertexCount, ResourceLocation textureLocation,
                LegacyTexturedRenderMode renderMode) {
            texturedBatches++;
            texturedVertices += vertexCount;
            currentFrameTexturedBatches++;
            currentFrameTexturedVertices += vertexCount;
            recordTextureAndMode(textureLocation, renderMode);
        }

        private void recordUntexturedBatch(int vertexCount, LegacyTexturedRenderMode renderMode) {
            untexturedBatches++;
            untexturedVertices += vertexCount;
            currentFrameUntexturedBatches++;
            currentFrameUntexturedVertices += vertexCount;
            recordRenderMode(renderMode);
        }

        @Override
        public void renderSprite(PreparedBatch batch, TextureAtlasSprite sprite, PoseStack poseStack,
                MultiBufferSource buffer, int packedLight, int packedOverlay, int red, int green, int blue, int alpha,
                boolean legacyShadow, boolean partBrightness, LegacyTexturedRenderMode renderMode,
                UvTransform uvTransform) {
            if (batch.empty()) {
                return;
            }
            spriteBatches++;
            spriteVertices += batch.vertexCount();
            currentFrameSpriteBatches++;
            currentFrameSpriteVertices += batch.vertexCount();
            VertexConsumer quadConsumer = null;
            VertexConsumer triangleConsumer = null;
            PoseStack.Pose pose = poseStack.last();
            Matrix4f position = pose.pose();
            Matrix3f normal = pose.normal();
            LegacyTexturedRenderMode alphaMode = renderModeForPose(renderMode, position).withAlpha(alpha);
            recordSpriteAndMode(sprite, alphaMode);
            List<PreparedVertex> quadVertices = batch.quadVertices();
            if (!quadVertices.isEmpty()) {
                recordSpriteDrawCall();
                if (quadConsumer == null) {
                    quadConsumer = buffer.getBuffer(alphaMode.renderType(InventoryMenu.BLOCK_ATLAS, VertexFormat.Mode.QUADS));
                }
                emitPreparedVerticesWithSprite(quadVertices, sprite, quadConsumer, position, normal, packedLight,
                        packedOverlay, red, green, blue, alpha, legacyShadow, partBrightness, uvTransform);
            }
            List<PreparedVertex> triangleVertices = batch.triangleVertices();
            if (!triangleVertices.isEmpty()) {
                recordSpriteDrawCall();
                if (triangleConsumer == null) {
                    triangleConsumer = buffer.getBuffer(alphaMode.renderType(InventoryMenu.BLOCK_ATLAS, VertexFormat.Mode.TRIANGLES));
                }
                emitPreparedVerticesWithSprite(triangleVertices, sprite, triangleConsumer, position, normal, packedLight,
                        packedOverlay, red, green, blue, alpha, legacyShadow, partBrightness, uvTransform);
            }
        }

        @Override
        public void renderUntextured(PreparedBatch batch, PoseStack poseStack, MultiBufferSource buffer,
                int red, int green, int blue, int alpha, LegacyTexturedRenderMode renderMode) {
            if (batch.empty()) {
                return;
            }
            PoseStack.Pose pose = poseStack.last();
            Matrix4f position = pose.pose();
            LegacyTexturedRenderMode resolvedRenderMode = renderModeForPose(renderMode, position);
            recordUntexturedBatch(batch.vertexCount(), resolvedRenderMode);
            VertexConsumer quadConsumer = null;
            VertexConsumer triangleConsumer = null;
            List<PreparedVertex> quadVertices = batch.quadVertices();
            if (!quadVertices.isEmpty()) {
                recordUntexturedDrawCall();
                if (quadConsumer == null) {
                    quadConsumer = buffer.getBuffer(LegacyUntexturedQuadRenderer.type(resolvedRenderMode, alpha,
                            VertexFormat.Mode.QUADS));
                }
                emitPreparedVerticesUntextured(quadVertices, quadConsumer, position, red, green, blue, alpha);
            }
            List<PreparedVertex> triangleVertices = batch.triangleVertices();
            if (!triangleVertices.isEmpty()) {
                recordUntexturedDrawCall();
                if (triangleConsumer == null) {
                    triangleConsumer = buffer.getBuffer(LegacyUntexturedQuadRenderer.type(resolvedRenderMode, alpha,
                            VertexFormat.Mode.TRIANGLES));
                }
                emitPreparedVerticesUntextured(triangleVertices, triangleConsumer, position, red, green, blue, alpha);
            }
        }

        @Override
        public void clear(RenderBackendClearReason reason) {
            RenderBackendClearReason resolvedReason = reason == null ? RenderBackendClearReason.MANUAL : reason;
            backendClears.incrementAndGet();
            backendClearGeneration.incrementAndGet();
            lastClearReason = resolvedReason;
            switch (resolvedReason) {
                case RESOURCE_RELOAD -> reloadClears.incrementAndGet();
                case CLIENT_DISCONNECT -> clientDisconnectClears.incrementAndGet();
                case SHADER_RELOAD -> shaderReloadClears.incrementAndGet();
                case MANUAL -> manualClears.incrementAndGet();
            }
        }

        @Override
        public void flush(RenderBackendFlushStage stage) {
            RenderBackendFlushStage resolvedStage = stage == null ? RenderBackendFlushStage.MANUAL : stage;
            backendFlushes.incrementAndGet();
            backendFlushGeneration.incrementAndGet();
            currentFrameBackendFlushes++;
            lastFlushStage = resolvedStage;
            switch (resolvedStage) {
                case AFTER_BLOCK_ENTITIES -> afterBlockEntitiesFlushes.incrementAndGet();
                case AFTER_ENTITIES, MANUAL -> manualFlushes.incrementAndGet();
            }
        }

        @Override
        public void recordCpuFallback(RenderBackendFallbackReason fallback, int vertices) {
            if (vertices <= 0) {
                return;
            }
            RenderBackendFallbackReason resolvedFallback = fallback == null ? RenderBackendFallbackReason.NONE : fallback;
            lastFallbackReason = resolvedFallback;
            switch (resolvedFallback) {
                case TEXTURED_CLIPPED -> {
                    texturedClippedFallbackBatches++;
                    texturedClippedFallbackVertices += vertices;
                }
                case UNTEXTURED_CLIPPED -> {
                    untexturedClippedFallbackBatches++;
                    untexturedClippedFallbackVertices += vertices;
                }
                case NONE -> {
                }
            }
            currentFrameCpuFallbackBatches++;
            currentFrameCpuFallbackVertices += vertices;
        }

        private void recordTextureAndMode(ResourceLocation textureLocation, LegacyTexturedRenderMode renderMode) {
            ResourceLocation previousTexture = lastTextureLocation;
            if (previousTexture == null || !previousTexture.equals(textureLocation)) {
                textureSwitches++;
                currentFrameTextureSwitches++;
                lastTextureLocation = textureLocation;
            }
            recordRenderMode(renderMode);
        }

        private void recordSpriteAndMode(TextureAtlasSprite sprite, LegacyTexturedRenderMode renderMode) {
            TextureAtlasSprite previousSprite = lastSprite;
            if (previousSprite != sprite) {
                textureSwitches++;
                currentFrameTextureSwitches++;
                lastSprite = sprite;
            }
            recordRenderMode(renderMode);
        }

        private void recordRenderMode(LegacyTexturedRenderMode renderMode) {
            LegacyTexturedRenderMode previousRenderMode = lastRenderMode;
            if (previousRenderMode != renderMode) {
                renderModeSwitches++;
                lastRenderMode = renderMode;
            }
        }

        private void recordTexturedDrawCall() {
            texturedDrawCalls++;
            currentFrameEstimatedDrawCalls++;
        }

        private void recordSpriteDrawCall() {
            spriteDrawCalls++;
            currentFrameEstimatedDrawCalls++;
        }

        private void recordUntexturedDrawCall() {
            untexturedDrawCalls++;
            currentFrameEstimatedDrawCalls++;
        }

        @Override
        public void endFrame() {
            lastFrameTexturedBatches = currentFrameTexturedBatches;
            currentFrameTexturedBatches = 0L;
            lastFrameTexturedVertices = currentFrameTexturedVertices;
            currentFrameTexturedVertices = 0L;
            lastFrameSpriteBatches = currentFrameSpriteBatches;
            currentFrameSpriteBatches = 0L;
            lastFrameSpriteVertices = currentFrameSpriteVertices;
            currentFrameSpriteVertices = 0L;
            lastFrameUntexturedBatches = currentFrameUntexturedBatches;
            currentFrameUntexturedBatches = 0L;
            lastFrameUntexturedVertices = currentFrameUntexturedVertices;
            currentFrameUntexturedVertices = 0L;
            lastFrameCpuFallbackBatches = currentFrameCpuFallbackBatches;
            currentFrameCpuFallbackBatches = 0L;
            lastFrameCpuFallbackVertices = currentFrameCpuFallbackVertices;
            currentFrameCpuFallbackVertices = 0L;
            lastFrameBackendFlushes = currentFrameBackendFlushes;
            currentFrameBackendFlushes = 0L;
            lastFrameEstimatedDrawCalls = currentFrameEstimatedDrawCalls;
            currentFrameEstimatedDrawCalls = 0L;
            lastFrameTextureSwitches = currentFrameTextureSwitches;
            currentFrameTextureSwitches = 0L;
            frameGeneration.incrementAndGet();
        }

        @Override
        public RenderBackendSnapshot snapshot() {
            long texturedClippedBatches = texturedClippedFallbackBatches;
            long texturedClippedVertices = texturedClippedFallbackVertices;
            long untexturedClippedBatches = untexturedClippedFallbackBatches;
            long untexturedClippedVertices = untexturedClippedFallbackVertices;
            return new RenderBackendSnapshot(
                    "cpu_prepared_vertex_consumer",
                    false,
                    true,
                    CAPABILITIES,
                    modelCacheSnapshot(),
                    CACHE_METRICS.groupPreparedBuilds,
                    CACHE_METRICS.groupPreparedVertices,
                    CACHE_METRICS.allPreparedBatchBuilds,
                    CACHE_METRICS.selectionCacheHits,
                    CACHE_METRICS.selectionCacheMisses,
                    CACHE_METRICS.selectionCacheClears,
                    CACHE_METRICS.selectionCacheEmptyBuilds,
                    CACHE_METRICS.selectionCachePreparedBatchBuilds,
                    CACHE_METRICS.selectionHandleRefreshes,
                    CACHE_METRICS.selectionHandleEmptyBuilds,
                    CACHE_METRICS.selectionHandlePreparedBatchBuilds,
                    reloadClears.get(),
                    backendClears.get(),
                    clientDisconnectClears.get(),
                    shaderReloadClears.get(),
                    manualClears.get(),
                    backendClearGeneration.get(),
                    lastClearReason,
                    backendFlushes.get(),
                    afterBlockEntitiesFlushes.get(),
                    manualFlushes.get(),
                    backendFlushGeneration.get(),
                    lastFlushStage,
                    texturedBatches,
                    texturedVertices,
                    spriteBatches,
                    spriteVertices,
                    untexturedBatches,
                    untexturedVertices,
                    texturedDrawCalls + spriteDrawCalls + untexturedDrawCalls,
                    texturedDrawCalls,
                    spriteDrawCalls,
                    untexturedDrawCalls,
                    textureSwitches,
                    renderModeSwitches,
                    texturedClippedBatches + untexturedClippedBatches,
                    texturedClippedVertices + untexturedClippedVertices,
                    texturedClippedBatches,
                    texturedClippedVertices,
                    untexturedClippedBatches,
                    untexturedClippedVertices,
                    lastFallbackReason,
                    NO_FALLBACK_DETAIL,
                    frameGeneration.get(),
                    currentFrameTexturedBatches,
                    currentFrameTexturedVertices,
                    currentFrameSpriteBatches,
                    currentFrameSpriteVertices,
                    currentFrameUntexturedBatches,
                    currentFrameUntexturedVertices,
                    currentFrameCpuFallbackBatches,
                    currentFrameCpuFallbackVertices,
                    currentFrameBackendFlushes,
                    currentFrameEstimatedDrawCalls,
                    currentFrameTextureSwitches,
                    0,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    false,
                    false,
                    false,
                    false,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    0L,
                    lastFrameTexturedBatches,
                    lastFrameTexturedVertices,
                    lastFrameSpriteBatches,
                    lastFrameSpriteVertices,
                    lastFrameUntexturedBatches,
                    lastFrameUntexturedVertices,
                    lastFrameCpuFallbackBatches,
                    lastFrameCpuFallbackVertices,
                    lastFrameBackendFlushes,
                    lastFrameEstimatedDrawCalls,
                    lastFrameTextureSwitches);
        }
    }

    private static final class Group {
        private final String name;
        private final List<Face> faces;
        private List<PreparedVertex> quadVertices;
        private List<PreparedVertex> triangleVertices;

        private Group(String name, List<Face> faces) {
            this.name = name;
            this.faces = faces;
        }

        private String name() {
            return name;
        }

        private List<Face> faces() {
            return faces;
        }

        private List<PreparedVertex> quadVertices() {
            ensurePrepared();
            return quadVertices;
        }

        private List<PreparedVertex> triangleVertices() {
            ensurePrepared();
            return triangleVertices;
        }

        private void ensurePrepared() {
            if (quadVertices != null && triangleVertices != null) {
                return;
            }
            List<PreparedVertex> quads = new ArrayList<>();
            List<PreparedVertex> triangles = new ArrayList<>();
            for (Face face : faces) {
                prepareFace(face, quads, triangles);
            }
            quadVertices = List.copyOf(quads);
            triangleVertices = List.copyOf(triangles);
            CACHE_METRICS.recordGroupPrepared(quadVertices.size() + triangleVertices.size());
        }

        private static void prepareFace(Face face, List<PreparedVertex> quads, List<PreparedVertex> triangles) {
            int vertexCount = face.vertices().size();
            if (vertexCount < 3) {
                return;
            }
            if (vertexCount == 3) {
                addPrepared(face, triangles, 0);
                addPrepared(face, triangles, 1);
                addPrepared(face, triangles, 2);
                return;
            }
            if (vertexCount == 4) {
                addPrepared(face, quads, 0);
                addPrepared(face, quads, 1);
                addPrepared(face, quads, 2);
                addPrepared(face, quads, 3);
                return;
            }
            for (int i = 1; i + 1 < vertexCount; i++) {
                addPrepared(face, triangles, 0);
                addPrepared(face, triangles, i);
                addPrepared(face, triangles, i + 1);
            }
        }

        private static void addPrepared(Face face, List<PreparedVertex> target, int index) {
            Vector3f smoothNormal = index < face.normals().size() ? face.normals().get(index) : face.faceNormal();
            target.add(new PreparedVertex(face.vertices().get(index),
                    index < face.uvs().size() ? face.uvs().get(index) : UV.ZERO,
                    smoothNormal, face.faceNormal(), face.averageUv()));
        }
    }

    private record Face(List<Vector3f> vertices, List<UV> uvs, List<Vector3f> normals, Vector3f faceNormal,
                        UV averageUv) {
    }

    private record PreparedVertex(Vector3f position, UV uv, Vector3f smoothNormal, Vector3f faceNormal,
                                  UV averageUv) {
    }

    private record PreparedBatch(String stableKey, PreparedGeometryKey geometryKey,
                                 List<PreparedVertex> quadVertices,
                                 List<PreparedVertex> triangleVertices, OrderedLightDomain lightDomain) {
        private static final PreparedBatch EMPTY = of("empty", List.of(), List.of());

        private static PreparedBatch of(String stableKey, List<PreparedVertex> quads,
                List<PreparedVertex> triangles) {
            List<PreparedVertex> copiedQuads = List.copyOf(quads);
            List<PreparedVertex> copiedTriangles = List.copyOf(triangles);
            return new PreparedBatch(stableKey, new PreparedGeometryKey(copiedQuads, copiedTriangles),
                    copiedQuads, copiedTriangles, null);
        }

        private static PreparedBatch from(List<Group> groups, String stableKey) {
            if (groups.isEmpty()) {
                return EMPTY;
            }
            List<PreparedVertex> quads = new ArrayList<>();
            List<PreparedVertex> triangles = new ArrayList<>();
            for (Group group : groups) {
                quads.addAll(group.quadVertices());
                triangles.addAll(group.triangleVertices());
            }
            if (quads.isEmpty() && triangles.isEmpty()) {
                return EMPTY;
            }
            List<PreparedVertex> copiedQuads = List.copyOf(quads);
            List<PreparedVertex> copiedTriangles = List.copyOf(triangles);
            return of(stableKey, copiedQuads, copiedTriangles);
        }

        private static PreparedBatch clippedFrom(List<Group> groups, String stableKey,
                double clipX, double clipY, double clipZ, double clipD) {
            if (groups.isEmpty()) {
                return EMPTY;
            }
            List<PreparedVertex> quads = new ArrayList<>();
            List<PreparedVertex> triangles = new ArrayList<>();
            for (Group group : groups) {
                for (Face face : group.faces()) {
                    Face clipped = clipFace(face, clipX, clipY, clipZ, clipD);
                    if (clipped != null) {
                        Group.prepareFace(clipped, quads, triangles);
                    }
                }
            }
            if (quads.isEmpty() && triangles.isEmpty()) {
                return EMPTY;
            }
            List<PreparedVertex> copiedQuads = List.copyOf(quads);
            List<PreparedVertex> copiedTriangles = List.copyOf(triangles);
            return of(stableKey, copiedQuads, copiedTriangles);
        }

        private boolean empty() {
            return quadVertices.isEmpty() && triangleVertices.isEmpty();
        }

        private int vertexCount() {
            return quadVertices.size() + triangleVertices.size();
        }

        private int geometryHash() {
            return geometryKey.hashCode();
        }
    }

    /**
     * Exact immutable identity for the emitted OBJ vertex stream.
     *
     * <p>The cached 32-bit hash is only a map-bucket accelerator. Equality still compares every emitted corner in
     * order, including position, UV, smooth normal, face normal and average UV using the exact float bit pattern.
     * This prevents two clipped/selected batches with the same stable route and a Java hash collision from reusing
     * one another's VBO. The key retains the immutable prepared lists until the bounded GPU cache evicts the entry;
     * render-backend clear/reload then releases the key together with its mesh.</p>
     */
    private static final class PreparedGeometryKey {
        private final List<PreparedVertex> quads;
        private final List<PreparedVertex> triangles;
        private final long[] transientPayload;
        private final int hashCode;
        private final long lightSampleHash;
        private final OrderedLightDomain lightDomain;
        private InstancedMeshBounds plumeBounds;

        private boolean intersectsPlume(Matrix4f pose) {
            // Small and mixed primitives already get tested face by face by the mask consumer.
            if (quads.size() + triangles.size() <= 8 || (!quads.isEmpty() && !triangles.isEmpty())) return true;
            if (plumeBounds == null) plumeBounds = InstancedMeshBounds.of(quads.isEmpty() ? triangles : quads);
            return PlumeOcclusion.intersects(pose, plumeBounds.minX(), plumeBounds.minY(), plumeBounds.minZ(),
                    plumeBounds.maxX(), plumeBounds.maxY(), plumeBounds.maxZ());
        }

        private PreparedGeometryKey(List<PreparedVertex> quads, List<PreparedVertex> triangles) {
            this(quads, triangles, null);
        }

        private PreparedGeometryKey(List<PreparedVertex> quads, List<PreparedVertex> triangles, OrderedLightDomain lightDomain) {
            this.quads = quads;
            this.triangles = triangles;
            this.lightDomain = lightDomain;
            this.transientPayload = null;
            int hash = geometryHash(quads, triangles);
            this.hashCode = lightDomain == null ? hash : 31 * hash + lightDomain.original.geometryKey.hashCode();
            this.lightSampleHash = geometryLightSampleHash(quads, triangles);
        }

        private PreparedGeometryKey(long[] transientPayload) {
            this.quads = List.of();
            this.triangles = List.of();
            this.lightDomain = null;
            this.transientPayload = transientPayload.clone();
            this.hashCode = Arrays.hashCode(this.transientPayload);
            this.lightSampleHash = transientLightSampleHash(this.transientPayload);
        }

        private static PreparedGeometryKey fromLines(List<UntexturedLineTransient> lines) {
            long[] payload = new long[1 + lines.size() * 11];
            payload[0] = 0x4C494E45534CL;
            int index = 1;
            for (UntexturedLineTransient line : lines) {
                payload[index++] = Double.doubleToRawLongBits(line.x0());
                payload[index++] = Double.doubleToRawLongBits(line.y0());
                payload[index++] = Double.doubleToRawLongBits(line.z0());
                payload[index++] = Double.doubleToRawLongBits(line.x1());
                payload[index++] = Double.doubleToRawLongBits(line.y1());
                payload[index++] = Double.doubleToRawLongBits(line.z1());
                payload[index++] = line.color() & 0xFFFFFFFFL;
                payload[index++] = line.alpha() & 0xFFFFFFFFL;
                payload[index++] = Float.floatToRawIntBits(line.normalX()) & 0xFFFFFFFFL;
                payload[index++] = Float.floatToRawIntBits(line.normalY()) & 0xFFFFFFFFL;
                payload[index++] = Float.floatToRawIntBits(line.normalZ()) & 0xFFFFFFFFL;
            }
            return new PreparedGeometryKey(payload);
        }

        private static PreparedGeometryKey fromVertexColors(List<UntexturedVertexColor> vertices) {
            long[] payload = new long[1 + vertices.size() * 7];
            payload[0] = 0x56455254455843L;
            int index = 1;
            for (UntexturedVertexColor vertex : vertices) {
                payload[index++] = Double.doubleToRawLongBits(vertex.x());
                payload[index++] = Double.doubleToRawLongBits(vertex.y());
                payload[index++] = Double.doubleToRawLongBits(vertex.z());
                payload[index++] = vertex.red() & 0xFFFFFFFFL;
                payload[index++] = vertex.green() & 0xFFFFFFFFL;
                payload[index++] = vertex.blue() & 0xFFFFFFFFL;
                payload[index++] = vertex.alpha() & 0xFFFFFFFFL;
            }
            return new PreparedGeometryKey(payload);
        }

        @Override
        public int hashCode() {
            return hashCode;
        }

        @Override
        public boolean equals(Object object) {
            if (this == object) {
                return true;
            }
            if (!(object instanceof PreparedGeometryKey other) || hashCode != other.hashCode) {
                return false;
            }
            if (transientPayload != null || other.transientPayload != null) {
                return transientPayload != null && other.transientPayload != null
                        && Arrays.equals(transientPayload, other.transientPayload);
            }
            return sameVertexListBits(quads, other.quads)
                    && sameVertexListBits(triangles, other.triangles)
                    && (lightDomain == null ? other.lightDomain == null : other.lightDomain != null
                    && lightDomain.original.geometryKey.equals(other.lightDomain.original.geometryKey)
                    && lightDomain.original.stableKey.equals(other.lightDomain.original.stableKey)
                    && lightDomain.uniform == other.lightDomain.uniform && lightDomain.mode == other.lightDomain.mode);
        }

        private long lightSampleHash() {
            return lightSampleHash;
        }

        private static boolean sameVertexListBits(List<PreparedVertex> left, List<PreparedVertex> right) {
            if (left.size() != right.size()) {
                return false;
            }
            for (int index = 0; index < left.size(); index++) {
                if (!sameVertexBits(left.get(index), right.get(index))) {
                    return false;
                }
            }
            return true;
        }

        private static boolean sameVertexBits(PreparedVertex left, PreparedVertex right) {
            return sameVectorBits(left.position(), right.position())
                    && sameUvBits(left.uv(), right.uv())
                    && sameVectorBits(left.smoothNormal(), right.smoothNormal())
                    && sameVectorBits(left.faceNormal(), right.faceNormal())
                    && sameUvBits(left.averageUv(), right.averageUv());
        }

        private static boolean sameVectorBits(Vector3f left, Vector3f right) {
            return sameFloatBits(left.x(), right.x())
                    && sameFloatBits(left.y(), right.y())
                    && sameFloatBits(left.z(), right.z());
        }

        private static boolean sameUvBits(UV left, UV right) {
            return sameFloatBits(left.u(), right.u()) && sameFloatBits(left.v(), right.v());
        }

        private static boolean sameFloatBits(float left, float right) {
            return Float.floatToRawIntBits(left) == Float.floatToRawIntBits(right);
        }

        private static int geometryHash(List<PreparedVertex> quads, List<PreparedVertex> triangles) {
            int hash = 1;
            hash = mixVertexListHash(hash, quads);
            hash = mixVertexListHash(hash, triangles);
            return hash;
        }

        private static int mixVertexListHash(int hash, List<PreparedVertex> vertices) {
            hash = 31 * hash + vertices.size();
            for (PreparedVertex vertex : vertices) {
                hash = mixVectorHash(hash, vertex.position());
                hash = mixUvHash(hash, vertex.uv());
                hash = mixVectorHash(hash, vertex.smoothNormal());
                hash = mixVectorHash(hash, vertex.faceNormal());
                hash = mixUvHash(hash, vertex.averageUv());
            }
            return hash;
        }

        private static int mixVectorHash(int hash, Vector3f vector) {
            hash = 31 * hash + Float.floatToRawIntBits(vector.x());
            hash = 31 * hash + Float.floatToRawIntBits(vector.y());
            return 31 * hash + Float.floatToRawIntBits(vector.z());
        }

        private static int mixUvHash(int hash, UV uv) {
            hash = 31 * hash + Float.floatToRawIntBits(uv.u());
            return 31 * hash + Float.floatToRawIntBits(uv.v());
        }

        private static long geometryLightSampleHash(List<PreparedVertex> quads,
                List<PreparedVertex> triangles) {
            long hash = 0x6A09E667F3BCC909L;
            hash = mixGeometryLong(hash, 0x5155414453L);
            hash = mixGeometryVertices(hash, quads);
            hash = mixGeometryLong(hash, 0x545249414E474C45L);
            return mixGeometryVertices(hash, triangles);
        }

        private static long mixGeometryVertices(long hash, List<PreparedVertex> vertices) {
            hash = mixGeometryLong(hash, vertices.size());
            for (PreparedVertex vertex : vertices) {
                hash = mixGeometryVector(hash, vertex.position());
                hash = mixGeometryUv(hash, vertex.uv());
                hash = mixGeometryVector(hash, vertex.smoothNormal());
                hash = mixGeometryVector(hash, vertex.faceNormal());
                hash = mixGeometryUv(hash, vertex.averageUv());
            }
            return hash;
        }

        private static long mixGeometryVector(long hash, Vector3f vector) {
            hash = mixGeometryLong(hash, Float.floatToRawIntBits(vector.x()) & 0xFFFFFFFFL);
            hash = mixGeometryLong(hash, Float.floatToRawIntBits(vector.y()) & 0xFFFFFFFFL);
            return mixGeometryLong(hash, Float.floatToRawIntBits(vector.z()) & 0xFFFFFFFFL);
        }

        private static long mixGeometryUv(long hash, UV uv) {
            hash = mixGeometryLong(hash, Float.floatToRawIntBits(uv.u()) & 0xFFFFFFFFL);
            return mixGeometryLong(hash, Float.floatToRawIntBits(uv.v()) & 0xFFFFFFFFL);
        }

        private static long transientLightSampleHash(long[] payload) {
            long hash = 0xBB67AE8584CAA73BL;
            for (long word : payload) {
                hash = mixGeometryLong(hash, word);
            }
            return hash;
        }

        private static long mixGeometryLong(long hash, long value) {
            hash ^= value + 0x9E3779B97F4A7C15L + (hash << 6) + (hash >>> 2);
            hash ^= hash >>> 29;
            hash *= 0xBF58476D1CE4E5B9L;
            hash ^= hash >>> 32;
            return hash;
        }
    }

    private enum GpuMeshKind {
        TEXTURED,
        SPRITE,
        UNTEXTURED,
        INDEXED_RIGID
    }

    private static final class GlObjectDeleteGuard {
        private final int previousVao;
        private final int previousArrayBuffer;
        private final int previousElementArrayBuffer;
        private final int previousCopyReadBuffer;
        private final int previousCopyWriteBuffer;

        private GlObjectDeleteGuard() {
            this.previousVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
            this.previousArrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
            this.previousElementArrayBuffer = GL11.glGetInteger(GL15.GL_ELEMENT_ARRAY_BUFFER_BINDING);
            this.previousCopyReadBuffer = GL11.glGetInteger(GL31.GL_COPY_READ_BUFFER);
            this.previousCopyWriteBuffer = GL11.glGetInteger(GL31.GL_COPY_WRITE_BUFFER);
        }

        private static GlObjectDeleteGuard snapshot() {
            return new GlObjectDeleteGuard();
        }

        private void restoreAfterDeleting(int deletedVao, int... deletedBuffers) {
            Throwable failure = null;
            int restoredVao = previousVao == deletedVao ? 0 : previousVao;
            failure = restoreStep(failure, () -> GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER,
                    deletedBufferBinding(previousArrayBuffer, deletedBuffers)));
            failure = restoreStep(failure, () -> GL15.glBindBuffer(GL31.GL_COPY_READ_BUFFER,
                    deletedBufferBinding(previousCopyReadBuffer, deletedBuffers)));
            failure = restoreStep(failure, () -> GL15.glBindBuffer(GL31.GL_COPY_WRITE_BUFFER,
                    deletedBufferBinding(previousCopyWriteBuffer, deletedBuffers)));
            failure = restoreStep(failure, () -> HbmGlVaoSafety.bindVertexArray(restoredVao));
            int restoredElementArrayBuffer = previousVao == deletedVao
                    ? 0
                    : deletedBufferBinding(previousElementArrayBuffer, deletedBuffers);
            failure = restoreStep(failure,
                    () -> GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, restoredElementArrayBuffer));
            if (failure != null) {
                HbmNtm.LOGGER.error("Legacy OBJ GL object delete binding restore failed", failure);
            }
        }

        private static int deletedBufferBinding(int previousBinding, int... deletedBuffers) {
            for (int deletedBuffer : deletedBuffers) {
                if (deletedBuffer != 0 && previousBinding == deletedBuffer) {
                    return 0;
                }
            }
            return previousBinding;
        }

        private static Throwable restoreStep(Throwable failure, Runnable action) {
            try {
                action.run();
            } catch (Throwable throwable) {
                if (failure == null) {
                    return throwable;
                }
                failure.addSuppressed(throwable);
            }
            return failure;
        }
    }

    private record GpuMeshKey(GpuMeshKind kind, String stablePartKey, PreparedGeometryKey geometryKey,
                              TextureAtlasSprite sprite, int sourceVertices,
                              VertexFormat.Mode drawMode, int packedLight, int packedOverlay, int red, int green,
                              int blue, int alpha, UvTransform uvTransform, boolean smoothing) {
    }

    private record GpuMesh(VertexBuffer vertexBuffer, long byteSize, int arrayObjectId, int vertexBufferId, int indexBufferId,
                           AtomicBoolean closed) {
        private void close() {
            if (!closed.compareAndSet(false, true)) {
                return;
            }
            GlObjectDeleteGuard guard = GlObjectDeleteGuard.snapshot();
            Throwable failure = null;
            try {
                failure = GlObjectDeleteGuard.restoreStep(failure, vertexBuffer::close);
            } finally {
                guard.restoreAfterDeleting(arrayObjectId, vertexBufferId, indexBufferId);
            }
            if (failure != null) {
                throw new IllegalStateException("Legacy OBJ cached GPU mesh cleanup failed", failure);
            }
        }
    }

    private static long lightSampleKey(InstancedMeshKey key) {
        long hash = 0xD6E8FEB86659FD93L;
        hash = mixLightSampleKey(hash, key.kind().ordinal());
        hash = mixLightSampleKey(hash, key.stablePartKey() == null ? 0 : key.stablePartKey().hashCode());
        hash = mixLightSampleKey(hash, key.geometryKey().lightSampleHash());
        hash = mixLightSampleKey(hash, System.identityHashCode(key.sprite()));
        hash = mixLightSampleKey(hash, key.sourceVertices());
        hash = mixLightSampleKey(hash, key.sourceMode().ordinal());
        hash = mixLightSampleKey(hash, key.smoothing() ? 1 : 0);
        return hash == 0L ? 1L : hash;
    }

    private static long irisLightSampleKey(IrisCompanionMeshKey key) {
        OrderedLightDomain domain = key.geometryKey.lightDomain;
        return domain == null ? lightSampleKey(key) : lightSampleKey(new IrisCompanionMeshKey(key.kind,
                domain.original.stableKey, domain.original.geometryKey, key.sprite, domain.vertices().size(),
                domain.mode(), key.smoothing, key.uvTransform));
    }

    private static long lightSampleKey(IrisCompanionMeshKey key) {
        long hash = 0xA0761D6478BD642FL;
        hash = mixLightSampleKey(hash, key.kind().ordinal());
        hash = mixLightSampleKey(hash, key.stablePartKey() == null ? 0 : key.stablePartKey().hashCode());
        hash = mixLightSampleKey(hash, key.geometryKey().lightSampleHash());
        hash = mixLightSampleKey(hash, System.identityHashCode(key.sprite()));
        hash = mixLightSampleKey(hash, key.sourceVertices());
        hash = mixLightSampleKey(hash, key.sourceMode().ordinal());
        hash = mixLightSampleKey(hash, key.smoothing() ? 1 : 0);
        hash = mixLightSampleKey(hash, key.uvTransform().hashCode());
        return hash == 0L ? 1L : hash;
    }

    private static long mixLightSampleKey(long hash, long value) {
        hash ^= value + 0x9E3779B97F4A7C15L + (hash << 6) + (hash >>> 2);
        hash ^= hash >>> 33;
        hash *= 0xff51afd7ed558ccdL;
        hash ^= hash >>> 33;
        return hash;
    }

    private record IrisCompanionMeshKey(GpuMeshKind kind, String stablePartKey, PreparedGeometryKey geometryKey,
                                        TextureAtlasSprite sprite, int sourceVertices,
                                        VertexFormat.Mode sourceMode, boolean smoothing, UvTransform uvTransform) {
    }

    private record IrisRenderBatchKey(ResourceLocation textureLocation, LegacyTexturedRenderMode renderMode,
                                      boolean shadowPass, boolean linePrimitive) {
    }

    private record IrisCompanionQueueKey(GpuMeshKind kind, String stablePartKey, PreparedGeometryKey geometryKey,
                                         TextureAtlasSprite sprite, int sourceVertices,
                                         VertexFormat.Mode sourceMode, boolean smoothing, UvTransform uvTransform,
                                         ResourceLocation textureLocation, LegacyTexturedRenderMode renderMode) {
    }

    /** Bounded immutable query-key reuse; authoritative map equality/order remains unchanged. */
    private static final class IrisCompanionQueueKeyCache {
        private static final int QUERY_SETS = 128;
        private static final int QUERY_WAYS = 4;
        private final IrisCompanionQueueKey[] queryKeys = new IrisCompanionQueueKey[QUERY_SETS * QUERY_WAYS];
        private final byte[] nextQueryWays = new byte[QUERY_SETS];

        private IrisCompanionQueueKey keyFor(GpuMeshKind kind, String stablePartKey,
                PreparedGeometryKey geometryKey, TextureAtlasSprite sprite, int sourceVertices,
                VertexFormat.Mode sourceMode, boolean smoothing, UvTransform uvTransform,
                ResourceLocation textureLocation, LegacyTexturedRenderMode renderMode) {
            if ((uvTransform != null && !uvTransform.gpuMeshCacheable())
                    || (sprite != null && sprite.getClass() != TextureAtlasSprite.class)
                    || (textureLocation != null && textureLocation.getClass() != ResourceLocation.class)) {
                return new IrisCompanionQueueKey(kind, stablePartKey, geometryKey, sprite, sourceVertices,
                        sourceMode, smoothing, uvTransform, textureLocation, renderMode);
            }
            int hash = System.identityHashCode(geometryKey) ^ System.identityHashCode(textureLocation);
            int set = (hash ^ (hash >>> 16)) & (QUERY_SETS - 1);
            int first = set * QUERY_WAYS;
            int empty = -1;
            for (int way = 0; way < QUERY_WAYS; way++) {
                int slot = first + way;
                IrisCompanionQueueKey key = queryKeys[slot];
                if (key == null) {
                    if (empty < 0) empty = slot;
                } else if (key.kind() == kind && key.stablePartKey() == stablePartKey
                        && key.geometryKey() == geometryKey && key.sprite() == sprite
                        && key.sourceVertices() == sourceVertices && key.sourceMode() == sourceMode
                        && key.smoothing() == smoothing && key.uvTransform() == uvTransform
                        && key.textureLocation() == textureLocation && key.renderMode() == renderMode) {
                    return key;
                }
            }
            IrisCompanionQueueKey key = new IrisCompanionQueueKey(kind, stablePartKey, geometryKey, sprite,
                    sourceVertices, sourceMode, smoothing, uvTransform, textureLocation, renderMode);
            int slot = empty >= 0 ? empty : first + nextQueryWays[set];
            queryKeys[slot] = key;
            nextQueryWays[set] = (byte) ((slot - first + 1) % QUERY_WAYS);
            return key;
        }

        private void clear() {
            Arrays.fill(queryKeys, null);
            Arrays.fill(nextQueryWays, (byte) 0);
        }
    }

    private record InstancedMeshKey(GpuMeshKind kind, String stablePartKey, PreparedGeometryKey geometryKey,
                                    TextureAtlasSprite sprite, int sourceVertices, VertexFormat.Mode sourceMode,
                                    boolean smoothing) {
    }

    /** Bounded memo of immutable query keys; the mesh map still owns equality, LRU and mesh lifetime. */
    private static final class InstancedMeshKeyCache {
        private static final int SETS = 128;
        private static final int WAYS = 4;
        private final PreparedBatch[] batches = new PreparedBatch[SETS * WAYS];
        private final Object[] vertexLists = new Object[SETS * WAYS];
        private final InstancedMeshKey[] keys = new InstancedMeshKey[SETS * WAYS];
        private final byte[] nextWays = new byte[SETS];

        private InstancedMeshKey keyFor(PreparedBatch batch, VertexFormat.Mode sourceMode, boolean smoothing,
                GpuMeshKind kind, TextureAtlasSprite sprite, List<PreparedVertex> vertices) {
            int hash = System.identityHashCode(batch);
            int set = (hash ^ (hash >>> 16)) & (SETS - 1);
            int first = set * WAYS;
            int empty = -1;
            for (int way = 0; way < WAYS; way++) {
                int slot = first + way;
                InstancedMeshKey key = keys[slot];
                if (key == null) {
                    if (empty < 0) empty = slot;
                } else if (batches[slot] == batch && vertexLists[slot] == vertices
                        && key.kind() == kind && key.sprite() == sprite && key.sourceMode() == sourceMode
                        && key.smoothing() == smoothing && key.sourceVertices() == vertices.size()) {
                    return key;
                }
            }
            int slot = empty >= 0 ? empty : first + (nextWays[set]++ & (WAYS - 1));
            InstancedMeshKey key = new InstancedMeshKey(kind, batch.stableKey(), batch.geometryKey(), sprite,
                    vertices.size(), sourceMode, smoothing);
            batches[slot] = batch;
            vertexLists[slot] = vertices;
            keys[slot] = key;
            return key;
        }

        private void clear() {
            Arrays.fill(batches, null);
            Arrays.fill(vertexLists, null);
            Arrays.fill(keys, null);
            Arrays.fill(nextWays, (byte) 0);
        }
    }

    private record InstancedBatchKey(InstancedMeshKey meshKey, ResourceLocation textureLocation,
                                     LegacyTexturedRenderMode renderMode) {
    }

    private record MdiDrawGroupKey(GpuMeshKind kind, ResourceLocation textureLocation,
                                   LegacyTexturedRenderMode renderMode) {
    }

    private record MdiDrawGroups(MdiDrawGroup singleGroup,
                                 Map<MdiDrawGroupKey, MdiDrawGroup> groupedBatches) {
        private static final MdiDrawGroups EMPTY = new MdiDrawGroups(null, Map.of());

        private boolean isEmpty() {
            return singleGroup == null && groupedBatches.isEmpty();
        }

        private boolean isSingleGroup() {
            return singleGroup != null;
        }
    }

    private static final class MdiDrawGroup {
        private final List<InstancedBatch> ownedBatches = new ArrayList<>();
        private MdiDrawGroupKey key;
        private List<InstancedBatch> batches = ownedBatches;
        private int instances;

        private MdiDrawGroup() {
        }

        private MdiDrawGroup(MdiDrawGroupKey key) {
            reset(key);
        }

        private MdiDrawGroup(MdiDrawGroupKey key, List<InstancedBatch> batches, int instances) {
            resetBorrowed(key, batches, instances);
        }

        private void reset(MdiDrawGroupKey key) {
            this.key = key;
            this.batches = ownedBatches;
            this.ownedBatches.clear();
            this.instances = 0;
        }

        private void resetBorrowed(MdiDrawGroupKey key, List<InstancedBatch> batches, int instances) {
            this.key = key;
            this.batches = batches;
            this.instances = Math.max(0, instances);
        }

        private void clear() {
            key = null;
            instances = 0;
            if (batches == ownedBatches) {
                ownedBatches.clear();
            } else {
                batches = ownedBatches;
                ownedBatches.clear();
            }
        }

        private void add(InstancedBatch batch, int instances) {
            batches.add(batch);
            this.instances += Math.max(0, instances);
        }

        private void addAll(List<InstancedBatch> source, int fromIndex, int toIndex, int instances) {
            int from = Math.max(0, fromIndex);
            int to = Math.max(from, Math.min(toIndex, source.size()));
            for (int i = from; i < to; i++) {
                batches.add(source.get(i));
            }
            this.instances += Math.max(0, instances);
        }

        private MdiDrawGroupKey key() {
            return key;
        }

        private List<InstancedBatch> batches() {
            return batches;
        }

        private int instances() {
            return instances;
        }
    }

    private record MdiSubDraw(int commandIndex, InstancedMeshKey meshKey, int firstVertex, int vertexCount,
                              int baseInstance, int instanceCount, int firstIndex, int indexCount) {
    }

    private record MdiPreparedGroup(MdiDrawGroupKey key, List<InstancedBatch> batches, ByteBuffer instanceBytes,
                                    ByteBuffer commandBytes, int commandCount, int instanceCount,
                                    int atlasLayoutGeneration, List<MdiSubDraw> subDraws) {
        private static final int COMMAND_PACKED_BYTES = 20;
        private static final int COMMAND_STRIDE_BYTES = 32;

        private static void writeDrawElementsIndirectCommand(long address, int count, int primCount,
                int firstIndex, int baseVertex, int baseInstance) {
            MemoryUtil.memPutInt(address, count);
            MemoryUtil.memPutInt(address + 4L, primCount);
            MemoryUtil.memPutInt(address + 8L, firstIndex);
            MemoryUtil.memPutInt(address + 12L, baseVertex);
            MemoryUtil.memPutInt(address + 16L, baseInstance);
            MemoryUtil.memPutInt(address + COMMAND_PACKED_BYTES, 0);
            MemoryUtil.memPutLong(address + COMMAND_PACKED_BYTES + 4L, 0L);
        }
    }

    /** One flush's complete records and commands; material groups keep their original draw order. */
    private static final class MdiUploadWindow {
        private ByteBuffer instances;
        private ByteBuffer commands;
        private MdiPreparedGroup[] groups = new MdiPreparedGroup[0];
        private int[] commandOffsets = new int[0];
        private int count;
        private int generation;
        private boolean active;
        private boolean uploaded;

        private boolean begin(List<MdiPreparedGroup> source, int generation,
                long maxInstanceBytes, long maxCommandBytes) {
            if (active || source.size() <= 1) {
                return false;
            }
            long instanceBytes = 0L;
            long commandBytes = 0L;
            for (MdiPreparedGroup group : source) {
                if (group == null || group.atlasLayoutGeneration() != generation
                        || group.instanceBytes().position() != 0 || group.commandBytes().position() != 0
                        || group.instanceBytes().limit() != (long) group.instanceCount() * InstancedInstance.FLOATS * 4L
                        || group.commandBytes().limit() != (long) group.commandCount() * MdiPreparedGroup.COMMAND_STRIDE_BYTES) {
                    return false;
                }
                instanceBytes += group.instanceBytes().limit();
                commandBytes += group.commandBytes().limit();
            }
            if (instanceBytes > maxInstanceBytes || commandBytes > maxCommandBytes
                    || instanceBytes > Integer.MAX_VALUE || commandBytes > Integer.MAX_VALUE) {
                return false;
            }
            instances = ensureScratch(instances, (int) instanceBytes);
            commands = ensureScratch(commands, (int) commandBytes);
            if (groups.length < source.size()) {
                groups = new MdiPreparedGroup[source.size()];
                commandOffsets = new int[source.size()];
            }
            long instanceBase = MemoryUtil.memAddress(instances);
            long commandBase = MemoryUtil.memAddress(commands);
            int nextInstanceByte = 0;
            int nextCommandByte = 0;
            for (int i = 0; i < source.size(); i++) {
                MdiPreparedGroup group = source.get(i);
                groups[i] = group;
                commandOffsets[i] = nextCommandByte;
                MemoryUtil.memCopy(MemoryUtil.memAddress(group.instanceBytes()), instanceBase + nextInstanceByte,
                        group.instanceBytes().limit());
                MemoryUtil.memCopy(MemoryUtil.memAddress(group.commandBytes()), commandBase + nextCommandByte,
                        group.commandBytes().limit());
                int baseInstance = nextInstanceByte / (InstancedInstance.FLOATS * 4);
                for (int command = 0; command < group.commandCount(); command++) {
                    long address = commandBase + nextCommandByte
                            + (long) command * MdiPreparedGroup.COMMAND_STRIDE_BYTES + 16L;
                    MemoryUtil.memPutInt(address, MemoryUtil.memGetInt(address) + baseInstance);
                }
                nextInstanceByte += group.instanceBytes().limit();
                nextCommandByte += group.commandBytes().limit();
            }
            instances.position(0).limit(nextInstanceByte);
            commands.position(0).limit(nextCommandByte);
            this.generation = generation;
            count = source.size();
            uploaded = false;
            active = true;
            return true;
        }

        private int commandOffset(MdiPreparedGroup group, int currentGeneration) {
            if (active && generation == currentGeneration) {
                for (int i = 0; i < count; i++) {
                    if (groups[i] == group) {
                        return commandOffsets[i];
                    }
                }
            }
            return -1;
        }

        private static ByteBuffer ensureScratch(ByteBuffer scratch, int bytes) {
            if (scratch == null || scratch.capacity() < bytes) {
                ByteBuffer replacement = MemoryUtil.memAlloc(Math.max(bytes, 1)).order(ByteOrder.nativeOrder());
                if (scratch != null) {
                    MemoryUtil.memFree((Buffer) scratch);
                }
                return replacement;
            }
            scratch.clear();
            return scratch;
        }

        private void end() {
            Arrays.fill(groups, 0, count, null);
            count = 0;
            active = false;
            uploaded = false;
        }

        private void clear() {
            end();
            if (instances != null) MemoryUtil.memFree((Buffer) instances);
            if (commands != null) MemoryUtil.memFree((Buffer) commands);
            instances = null;
            commands = null;
            groups = new MdiPreparedGroup[0];
            commandOffsets = new int[0];
        }
    }

    private record MdiDrawResult(boolean drew, List<InstancedBatch> drawnBatches) {
        private static final MdiDrawResult FAILED = new MdiDrawResult(false, List.of());
    }

    private static final class MdiPreparedGroupDrawException extends RuntimeException {
        private final boolean drawSubmitted;
        private final int submittedCommandCount;

        private MdiPreparedGroupDrawException(RuntimeException cause, boolean drawSubmitted,
                int submittedCommandCount) {
            super(cause);
            this.drawSubmitted = drawSubmitted;
            this.submittedCommandCount = Math.max(0, submittedCommandCount);
        }

        private boolean drawSubmitted() {
            return drawSubmitted;
        }

        private int submittedCommandCount() {
            return submittedCommandCount;
        }
    }

    private static final class InstancedBatchDrawException extends RuntimeException {
        private final int fallbackStartIndex;

        private InstancedBatchDrawException(RuntimeException cause, int fallbackStartIndex) {
            super(cause);
            this.fallbackStartIndex = Math.max(0, fallbackStartIndex);
        }

        private int fallbackStartIndex() {
            return fallbackStartIndex;
        }
    }

    private static final class IrisCompanionQueuedBatchDrawException extends RuntimeException {
        private final int fallbackStartIndex;

        private IrisCompanionQueuedBatchDrawException(RuntimeException cause, int fallbackStartIndex) {
            super(cause);
            this.fallbackStartIndex = Math.max(0, fallbackStartIndex);
        }

        private int fallbackStartIndex() {
            return fallbackStartIndex;
        }
    }

    private static final class MdiPartialDrawException extends RuntimeException {
        private final List<InstancedBatch> suppressFallbackBatches;

        private MdiPartialDrawException(Throwable cause, List<InstancedBatch> suppressFallbackBatches) {
            super(cause);
            this.suppressFallbackBatches = List.copyOf(suppressFallbackBatches);
        }

        private List<InstancedBatch> suppressFallbackBatches() {
            return suppressFallbackBatches;
        }
    }

    private static <T> int removeDuplicateEntries(List<T> entries, Set<T> seen) {
        int size = entries.size();
        if (size <= 1) {
            return 0;
        }
        if (size <= 4) {
            return removeDuplicateEntriesSmall(entries);
        }
        seen.clear();
        int write = 0;
        int removed = 0;
        try {
            for (int read = 0; read < size; read++) {
                T entry = entries.get(read);
                if (seen.add(entry)) {
                    if (write != read) {
                        entries.set(write, entry);
                    }
                    write++;
                } else {
                    removed++;
                }
            }
            if (removed > 0) {
                entries.subList(write, size).clear();
            }
            return removed;
        } finally {
            seen.clear();
        }
    }

    private static <T> int removeDuplicateEntriesSmall(List<T> entries) {
        int size = entries.size();
        int write = 0;
        int removed = 0;
        for (int read = 0; read < size; read++) {
            T entry = entries.get(read);
            boolean duplicate = false;
            for (int i = 0; i < write; i++) {
                if (entry.equals(entries.get(i))) {
                    duplicate = true;
                    break;
                }
            }
            if (duplicate) {
                removed++;
                continue;
            }
            if (write != read) {
                entries.set(write, entry);
            }
            write++;
        }
        if (removed > 0) {
            entries.subList(write, size).clear();
        }
        return removed;
    }

    private static final class IrisCompanionQueuedBatch {
        private final IrisCompanionQueueKey key;
        private final List<PreparedVertex> sourceVertices;
        private final List<IrisCompanionQueuedInstance> instances = new ArrayList<>();
        // Separate ownership survives duplicate removal from the ordered draw list.
        private IrisCompanionQueuedInstance ownedInstances;

        private IrisCompanionQueuedBatch(IrisCompanionQueueKey key, List<PreparedVertex> sourceVertices) {
            this.key = key;
            this.sourceVertices = sourceVertices;
        }

        private IrisCompanionQueueKey key() {
            return key;
        }

        private List<PreparedVertex> sourceVertices() {
            return sourceVertices;
        }

        private List<IrisCompanionQueuedInstance> instances() {
            return instances;
        }

        private int removeDuplicateInstances(Set<IrisCompanionQueuedInstance> seen) {
            return removeDuplicateEntries(instances, seen);
        }
    }

    private static final class IrisCompanionInstancePool {
        private static final int MAX_RETAINED_INSTANCES = 2048;
        private final ArrayDeque<IrisCompanionQueuedInstance> available = new ArrayDeque<>();

        private void add(IrisCompanionQueuedBatch batch, PoseStack.Pose pose, MultiBufferSource buffer,
                int packedLight, int packedOverlay, int red, int green, int blue, int alpha, float fadeAlpha) {
            IrisCompanionQueuedInstance instance = available.pollFirst();
            if (instance == null) {
                instance = new IrisCompanionQueuedInstance();
            }
            instance.prepare(pose, buffer, packedLight, packedOverlay, red, green, blue, alpha, fadeAlpha);
            instance.nextOwned = batch.ownedInstances;
            batch.ownedInstances = instance;
            batch.instances().add(instance);
        }

        private void release(IrisCompanionQueuedBatch batch) {
            batch.instances().clear();
            IrisCompanionQueuedInstance instance = batch.ownedInstances;
            batch.ownedInstances = null;
            while (instance != null) {
                IrisCompanionQueuedInstance next = instance.nextOwned;
                instance.nextOwned = null;
                instance.buffer = null;
                instance.preparedLightProbe = null;
                if (available.size() < MAX_RETAINED_INSTANCES) {
                    available.addFirst(instance);
                }
                instance = next;
            }
        }

        private void clear() {
            // Only available objects belong to the pool; active flush batches retain ownership.
            available.clear();
        }
    }

    private static final class IrisCompanionQueuedInstance {
        private float p0;
        private float p1;
        private float p2;
        private float p3;
        private float p4;
        private float p5;
        private float p6;
        private float p7;
        private float p8;
        private float p9;
        private float p10;
        private float p11;
        private float p12;
        private float p13;
        private float p14;
        private float p15;
        private float n0;
        private float n1;
        private float n2;
        private float n3;
        private float n4;
        private float n5;
        private float n6;
        private float n7;
        private float n8;
        private MultiBufferSource buffer;
        private int packedLight;
        private int packedOverlay;
        private int red;
        private int green;
        private int blue;
        private int alpha;
        private float fadeAlpha;
        private int contentHash;
        private boolean contentHashComputed;
        private float sortDepthSq;
        private LegacyRenderLighting.SlicedLightProbe preparedLightProbe;

        private IrisCompanionQueuedInstance nextOwned;

        private void prepare(PoseStack.Pose pose, MultiBufferSource buffer, int packedLight,
                int packedOverlay, int red, int green, int blue, int alpha, float fadeAlpha) {
            contentHash = 0;
            contentHashComputed = false;
            preparedLightProbe = null;
            Matrix4f position = pose.pose();
            Matrix3f normal = pose.normal();
            this.p0 = position.m00();
            this.p1 = position.m01();
            this.p2 = position.m02();
            this.p3 = position.m03();
            this.p4 = position.m10();
            this.p5 = position.m11();
            this.p6 = position.m12();
            this.p7 = position.m13();
            this.p8 = position.m20();
            this.p9 = position.m21();
            this.p10 = position.m22();
            this.p11 = position.m23();
            this.p12 = position.m30();
            this.p13 = position.m31();
            this.p14 = position.m32();
            this.p15 = position.m33();
            this.n0 = normal.m00();
            this.n1 = normal.m01();
            this.n2 = normal.m02();
            this.n3 = normal.m10();
            this.n4 = normal.m11();
            this.n5 = normal.m12();
            this.n6 = normal.m20();
            this.n7 = normal.m21();
            this.n8 = normal.m22();
            this.buffer = buffer;
            this.packedLight = packedLight;
            this.packedOverlay = packedOverlay;
            this.red = red;
            this.green = green;
            this.blue = blue;
            this.alpha = alpha;
            this.fadeAlpha = Float.isFinite(fadeAlpha) ? Mth.clamp(fadeAlpha, 0.0F, 1.0F) : 1.0F;
            this.sortDepthSq = viewSortDepthSq(position);
        }

        private Matrix4f position() {
            return new Matrix4f(p0, p1, p2, p3, p4, p5, p6, p7,
                    p8, p9, p10, p11, p12, p13, p14, p15);
        }

        private Matrix4f writePosition(Matrix4f target) {
            return target.set(p0, p1, p2, p3, p4, p5, p6, p7,
                    p8, p9, p10, p11, p12, p13, p14, p15);
        }

        private Matrix3f normal() {
            return new Matrix3f(n0, n1, n2, n3, n4, n5, n6, n7, n8);
        }

        private MultiBufferSource buffer() {
            return buffer;
        }

        private int packedLight() {
            return packedLight;
        }

        private int packedOverlay() {
            return packedOverlay;
        }

        private int red() {
            return red;
        }

        private int green() {
            return green;
        }

        private int blue() {
            return blue;
        }

        private int alpha() {
            return alpha;
        }

        private float fadeAlpha() {
            return fadeAlpha;
        }

        private float sortDepthSq() {
            return sortDepthSq;
        }

        @Override
        public boolean equals(Object object) {
            if (this == object) {
                return true;
            }
            if (!(object instanceof IrisCompanionQueuedInstance other)) {
                return false;
            }
            return packedLight == other.packedLight
                    && packedOverlay == other.packedOverlay
                    && red == other.red
                    && green == other.green
                    && blue == other.blue
                    && alpha == other.alpha
                    && Float.floatToIntBits(fadeAlpha) == Float.floatToIntBits(other.fadeAlpha)
                    && same(p0, other.p0)
                    && same(p1, other.p1)
                    && same(p2, other.p2)
                    && same(p3, other.p3)
                    && same(p4, other.p4)
                    && same(p5, other.p5)
                    && same(p6, other.p6)
                    && same(p7, other.p7)
                    && same(p8, other.p8)
                    && same(p9, other.p9)
                    && same(p10, other.p10)
                    && same(p11, other.p11)
                    && same(p12, other.p12)
                    && same(p13, other.p13)
                    && same(p14, other.p14)
                    && same(p15, other.p15)
                    && same(n0, other.n0)
                    && same(n1, other.n1)
                    && same(n2, other.n2)
                    && same(n3, other.n3)
                    && same(n4, other.n4)
                    && same(n5, other.n5)
                    && same(n6, other.n6)
                    && same(n7, other.n7)
                    && same(n8, other.n8);
        }

        @Override
        public int hashCode() {
            if (!contentHashComputed) {
                contentHash = computeContentHash();
                contentHashComputed = true;
            }
            return contentHash;
        }

        private int computeContentHash() {
            int hash = matrix4Hash();
            hash = 31 * hash + matrix3Hash();
            hash = 31 * hash + packedLight;
            hash = 31 * hash + packedOverlay;
            hash = 31 * hash + red;
            hash = 31 * hash + green;
            hash = 31 * hash + blue;
            hash = 31 * hash + alpha;
            hash = 31 * hash + Float.floatToIntBits(fadeAlpha);
            return hash;
        }

        private int matrix4Hash() {
            int hash = Float.floatToIntBits(p0);
            hash = appendHash(hash, p1);
            hash = appendHash(hash, p2);
            hash = appendHash(hash, p3);
            hash = appendHash(hash, p4);
            hash = appendHash(hash, p5);
            hash = appendHash(hash, p6);
            hash = appendHash(hash, p7);
            hash = appendHash(hash, p8);
            hash = appendHash(hash, p9);
            hash = appendHash(hash, p10);
            hash = appendHash(hash, p11);
            hash = appendHash(hash, p12);
            hash = appendHash(hash, p13);
            hash = appendHash(hash, p14);
            hash = appendHash(hash, p15);
            return hash;
        }

        private int matrix3Hash() {
            int hash = Float.floatToIntBits(n0);
            hash = appendHash(hash, n1);
            hash = appendHash(hash, n2);
            hash = appendHash(hash, n3);
            hash = appendHash(hash, n4);
            hash = appendHash(hash, n5);
            hash = appendHash(hash, n6);
            hash = appendHash(hash, n7);
            hash = appendHash(hash, n8);
            return hash;
        }

        private static int appendHash(int hash, float value) {
            return 31 * hash + Float.floatToIntBits(value);
        }

        private static boolean same(float left, float right) {
            return Float.floatToIntBits(left) == Float.floatToIntBits(right);
        }
    }

    /** Reuses batch/list capacity; no pooled key may be mutated while the pending map owns it. */
    private static final class InstancedBatchArena {
        private static final int MAX_RETAINED_BATCHES = 512;
        private final ArrayList<InstancedBatch> batches = new ArrayList<>();
        private int used;

        private InstancedBatch add(InstancedMesh mesh, ResourceLocation textureLocation,
                LegacyTexturedRenderMode renderMode) {
            InstancedBatch batch;
            if (used < batches.size()) {
                batch = batches.get(used);
            } else {
                batch = new InstancedBatch();
                batches.add(batch);
            }
            used++;
            batch.prepare(mesh, textureLocation, renderMode);
            return batch;
        }

        private void release() {
            for (int i = 0; i < used; i++) {
                batches.get(i).reset();
            }
            used = 0;
            if (batches.size() > MAX_RETAINED_BATCHES) {
                batches.subList(MAX_RETAINED_BATCHES, batches.size()).clear();
                batches.trimToSize();
            }
        }

        private void clear() {
            release();
            batches.clear();
            batches.trimToSize();
        }
    }

    /** Transform signatures only reject equality; every duplicate still passes full instance equality. */
    private static final class InstancedDuplicateFilter {
        private static final int MAX_INSTANCES = 2048;
        private int[] firstIndices = new int[0];
        private int[] signatures = new int[0];
        private boolean[] duplicates = new boolean[0];

        private int tryRemove(List<InstancedInstance> entries) {
            return tryRemove(entries, true);
        }

        private int tryRemove(List<InstancedInstance> entries, boolean translationOnly) {
            int size = entries.size();
            if (size <= 4 || size > MAX_INSTANCES) {
                return -1;
            }
            int capacity = 1;
            while (capacity < size * 2) {
                capacity <<= 1;
            }
            if (firstIndices.length < capacity) {
                firstIndices = new int[capacity];
                signatures = new int[capacity];
            }
            if (duplicates.length < size) {
                duplicates = new boolean[size];
            }
            Arrays.fill(firstIndices, 0, capacity, 0);
            Arrays.fill(duplicates, 0, size, false);
            int removed = 0;
            for (int read = 0; read < size; read++) {
                InstancedInstance entry = entries.get(read);
                if (entry == null) {
                    return -1;
                }
                // Necessary equality components only; collisions still require full equality or original retry.
                int signature = 1;
                int firstComponent = translationOnly ? 12 : 0;
                int endComponent = translationOnly ? 15 : 16;
                for (int component = firstComponent; component < endComponent; component++) {
                    signature = 31 * signature + Float.floatToIntBits(entry.value(component));
                }
                int slot = it.unimi.dsi.fastutil.HashCommon.mix(signature) & (capacity - 1);
                while (firstIndices[slot] != 0 && signatures[slot] != signature) {
                    slot = (slot + 1) & (capacity - 1);
                }
                if (firstIndices[slot] == 0) {
                    firstIndices[slot] = read + 1;
                    signatures[slot] = signature;
                } else if (entry.equals(entries.get(firstIndices[slot] - 1))) {
                    duplicates[read] = true;
                    removed++;
                } else {
                    // No list writes have occurred; retain the original full-matrix prefilter for aliases.
                    return translationOnly ? tryRemove(entries, false) : -1;
                }
            }
            if (removed > 0) {
                int write = 0;
                for (int read = 0; read < size; read++) {
                    if (!duplicates[read]) {
                        if (write != read) {
                            entries.set(write, entries.get(read));
                        }
                        write++;
                    }
                }
                entries.subList(write, size).clear();
            }
            return removed;
        }

        private void clear() {
            firstIndices = new int[0];
            signatures = new int[0];
            duplicates = new boolean[0];
        }
    }

    private static final class InstancedBatch {
        private static final Hash.Strategy<InstancedBatch> KEY_STRATEGY = new Hash.Strategy<>() {
            @Override
            public int hashCode(InstancedBatch batch) {
                return batch == null ? 0 : batch.keyHash;
            }

            @Override
            public boolean equals(InstancedBatch left, InstancedBatch right) {
                return left == right || left != null && right != null
                        && left.mesh.key().equals(right.mesh.key())
                        && java.util.Objects.equals(left.textureLocation, right.textureLocation)
                        && left.renderMode == right.renderMode;
            }
        };
        private InstancedBatchKey key;
        private InstancedMesh mesh;
        private ResourceLocation textureLocation;
        private LegacyTexturedRenderMode renderMode;
        private int keyHash;
        private int peakInstances;
        private String hotPartKey;
        private final ArrayList<InstancedInstance> instances = new ArrayList<>();

        private void prepare(InstancedMesh mesh, ResourceLocation textureLocation,
                LegacyTexturedRenderMode renderMode) {
            this.mesh = mesh;
            this.textureLocation = textureLocation;
            this.renderMode = renderMode;
            this.keyHash = (31 * mesh.key().hashCode() + java.util.Objects.hashCode(textureLocation)) * 31
                    + java.util.Objects.hashCode(renderMode);
        }

        private void addInstance(InstancedInstance instance) {
            instances.add(instance);
            peakInstances = Math.max(peakInstances, instances.size());
        }

        private void reset() {
            // Only after this batch is detached from the pending map and all consumers have finished.
            instances.clear();
            if (peakInstances > 16384) {
                instances.trimToSize();
            }
            peakInstances = 0;
            hotPartKey = null;
            key = null;
            mesh = null;
            textureLocation = null;
            renderMode = null;
            keyHash = 0;
        }

        private InstancedBatchKey key() {
            if (key == null) {
                key = new InstancedBatchKey(mesh.key(), textureLocation, renderMode);
            }
            return key;
        }

        private String hotPartKey() {
            if (hotPartKey == null) {
                hotPartKey = ExperimentalGpuPreparedRenderBackend.instancedHotPartKey(mesh, textureLocation, renderMode);
            }
            return hotPartKey;
        }

        private InstancedMesh mesh() {
            return mesh;
        }

        private ResourceLocation textureLocation() {
            return textureLocation;
        }

        private LegacyTexturedRenderMode renderMode() {
            return renderMode;
        }

        private List<InstancedInstance> instances() {
            return instances;
        }

        private float maxSortDepthSq() {
            float max = 0.0F;
            for (InstancedInstance instance : instances) {
                max = Math.max(max, instance.sortDepthSq());
            }
            return max;
        }

        private void sortBackToFront() {
            if (instances.size() <= 1) {
                return;
            }
            instances.sort((left, right) -> Float.compare(right.sortDepthSq(), left.sortDepthSq()));
        }

        private int removeDuplicateInstances(Set<InstancedInstance> seen) {
            return removeDuplicateEntries(instances, seen);
        }

        private int removeDuplicateInstances(Set<InstancedInstance> seen, InstancedDuplicateFilter filter) {
            int removed = filter.tryRemove(instances);
            return removed >= 0 ? removed : removeDuplicateEntries(instances, seen);
        }
    }

    /** Modernized-style native stream, with reusable views for sorting and CPU fallback. */
    private static final class InstancedInstanceArena {
        private static final int MAX_RETAINED_RECORDS = 16384;
        private static final int RECORD_BYTES = (InstancedInstance.FLOATS + 9) * Float.BYTES;
        private final ArrayList<InstancedInstance> views = new ArrayList<>();
        private ByteBuffer records;
        private long baseAddress;
        private int capacity;
        private int used;

        private InstancedInstance add(PoseStack.Pose pose, MultiBufferSource buffer, int packedLight,
                int packedOverlay, int red, int green, int blue, int alpha, UvTransform uvTransform,
                float fadeAlpha, LegacyRenderLighting.InstanceLightProbe lightProbe, boolean unlit) {
            ensureCapacity(Math.addExact(used, 1));
            InstancedInstance instance;
            if (used < views.size()) {
                instance = views.get(used);
            } else {
                instance = new InstancedInstance(this, used);
                views.add(instance);
            }
            used++;
            instance.set(pose, buffer, packedLight, packedOverlay, red, green, blue, alpha,
                    uvTransform, fadeAlpha, lightProbe, unlit);
            return instance;
        }

        private void ensureCapacity(int required) {
            if (required <= capacity) {
                return;
            }
            int maximum = Integer.MAX_VALUE / RECORD_BYTES;
            if (required > maximum) {
                throw new IllegalStateException("OBJ instance stream exceeds native buffer capacity");
            }
            int nextCapacity = (int) Math.min(maximum, Math.max(required, Math.max(64L, capacity * 2L)));
            ByteBuffer replacement = MemoryUtil.memAlloc(nextCapacity * RECORD_BYTES).order(ByteOrder.nativeOrder());
            long replacementAddress = MemoryUtil.memAddress(replacement);
            if (records != null) {
                MemoryUtil.memCopy(baseAddress, replacementAddress, (long) used * RECORD_BYTES);
                MemoryUtil.memFree((Buffer) records);
            }
            records = replacement;
            baseAddress = replacementAddress;
            capacity = nextCapacity;
        }

        private long address(int index) {
            // Resolve after growth: views never retain pointers into a previous native allocation.
            return baseAddress + (long) index * RECORD_BYTES;
        }

        private void release() {
            for (int i = 0; i < used; i++) {
                views.get(i).clearReferences();
            }
            used = 0;
            if (views.size() > MAX_RETAINED_RECORDS) {
                views.subList(MAX_RETAINED_RECORDS, views.size()).clear();
                views.trimToSize();
            }
            if (capacity > MAX_RETAINED_RECORDS) {
                freeRecords();
            }
        }

        private void clear() {
            release();
            views.clear();
            freeRecords();
        }

        private void freeRecords() {
            if (records != null) {
                MemoryUtil.memFree((Buffer) records);
                records = null;
            }
            baseAddress = 0L;
            capacity = 0;
        }
    }

    private static final class InstancedInstance {
        private static final int FLOATS = 40;
        private final InstancedInstanceArena arena;
        private final int index;

        private InstancedInstance(InstancedInstanceArena arena, int index) {
            this.arena = arena;
            this.index = index;
        }

        private float value(int component) {
            return MemoryUtil.memGetFloat(arena.address(index) + (long) component * Float.BYTES);
        }

        private void clearReferences() {
            buffer = null;
            uvTransform = null;
        }

        private MultiBufferSource buffer;
        private int packedLight;
        private int packedOverlay;
        private int red;
        private int green;
        private int blue;
        private int alpha;
        private UvTransform uvTransform;
        private int dataHash;
        private boolean dataHashComputed;
        private float sortDepthSq;

        private void set(PoseStack.Pose pose, MultiBufferSource buffer, int packedLight,
                int packedOverlay, int red, int green, int blue, int alpha, UvTransform uvTransform,
                float fadeAlpha, LegacyRenderLighting.InstanceLightProbe lightProbe, boolean unlit) {
            long address = arena.address(index);
            dataHashComputed = false;
            Matrix4f modelView = pose.pose();
            Matrix3f normal = pose.normal();
            MemoryUtil.memPutFloat(address + 0L, finiteOrDefault(modelView.m00(), 1.0F));
            MemoryUtil.memPutFloat(address + 4L, finiteOrDefault(modelView.m01(), 0.0F));
            MemoryUtil.memPutFloat(address + 8L, finiteOrDefault(modelView.m02(), 0.0F));
            MemoryUtil.memPutFloat(address + 12L, finiteOrDefault(modelView.m03(), 0.0F));
            MemoryUtil.memPutFloat(address + 16L, finiteOrDefault(modelView.m10(), 0.0F));
            MemoryUtil.memPutFloat(address + 20L, finiteOrDefault(modelView.m11(), 1.0F));
            MemoryUtil.memPutFloat(address + 24L, finiteOrDefault(modelView.m12(), 0.0F));
            MemoryUtil.memPutFloat(address + 28L, finiteOrDefault(modelView.m13(), 0.0F));
            MemoryUtil.memPutFloat(address + 32L, finiteOrDefault(modelView.m20(), 0.0F));
            MemoryUtil.memPutFloat(address + 36L, finiteOrDefault(modelView.m21(), 0.0F));
            MemoryUtil.memPutFloat(address + 40L, finiteOrDefault(modelView.m22(), 1.0F));
            MemoryUtil.memPutFloat(address + 44L, finiteOrDefault(modelView.m23(), 0.0F));
            MemoryUtil.memPutFloat(address + 48L, finiteOrDefault(modelView.m30(), 0.0F));
            MemoryUtil.memPutFloat(address + 52L, finiteOrDefault(modelView.m31(), 0.0F));
            MemoryUtil.memPutFloat(address + 56L, finiteOrDefault(modelView.m32(), 0.0F));
            MemoryUtil.memPutFloat(address + 60L, finiteOrDefault(modelView.m33(), 1.0F));
            MemoryUtil.memPutFloat(address + 64L, packedLightFloat(lightProbe, 0));
            MemoryUtil.memPutFloat(address + 68L, packedLightFloat(lightProbe, 1));
            MemoryUtil.memPutFloat(address + 72L, packedLightFloat(lightProbe, 2));
            MemoryUtil.memPutFloat(address + 76L, packedLightFloat(lightProbe, 3));
            MemoryUtil.memPutFloat(address + 80L, packedLightFloat(lightProbe, 4));
            MemoryUtil.memPutFloat(address + 84L, packedLightFloat(lightProbe, 5));
            MemoryUtil.memPutFloat(address + 88L, packedLightFloat(lightProbe, 6));
            MemoryUtil.memPutFloat(address + 92L, packedLightFloat(lightProbe, 7));
            MemoryUtil.memPutFloat(address + 96L, packedLightFloat(lightProbe, 8));
            MemoryUtil.memPutFloat(address + 100L, packedLightFloat(lightProbe, 9));
            MemoryUtil.memPutFloat(address + 104L, packedLightFloat(lightProbe, 10));
            MemoryUtil.memPutFloat(address + 108L, packedLightFloat(lightProbe, 11));
            MemoryUtil.memPutFloat(address + 112L, packedLightFloat(lightProbe, 12));
            MemoryUtil.memPutFloat(address + 116L, packedLightFloat(lightProbe, 13));
            MemoryUtil.memPutFloat(address + 120L, packedLightFloat(lightProbe, 14));
            MemoryUtil.memPutFloat(address + 124L, packedLightFloat(lightProbe, 15));
            MemoryUtil.memPutFloat(address + 128L, red / 255.0F);
            MemoryUtil.memPutFloat(address + 132L, green / 255.0F);
            MemoryUtil.memPutFloat(address + 136L, blue / 255.0F);
            MemoryUtil.memPutFloat(address + 140L, alpha / 255.0F);
            MemoryUtil.memPutFloat(address + 144L, packedOverlay & 0xFFFF);
            MemoryUtil.memPutFloat(address + 148L, packedOverlay >>> 16 & 0xFFFF);
            MemoryUtil.memPutFloat(address + 152L, finiteClampedUnitOrDefault(fadeAlpha, 1.0F));
            MemoryUtil.memPutFloat(address + 156L, unlit ? 1.0F : 0.0F);
            MemoryUtil.memPutFloat(address + 160L, normal.m00());
            MemoryUtil.memPutFloat(address + 164L, normal.m01());
            MemoryUtil.memPutFloat(address + 168L, normal.m02());
            MemoryUtil.memPutFloat(address + 172L, normal.m10());
            MemoryUtil.memPutFloat(address + 176L, normal.m11());
            MemoryUtil.memPutFloat(address + 180L, normal.m12());
            MemoryUtil.memPutFloat(address + 184L, normal.m20());
            MemoryUtil.memPutFloat(address + 188L, normal.m21());
            MemoryUtil.memPutFloat(address + 192L, normal.m22());
            this.buffer = buffer;
            this.packedLight = packedLight;
            this.packedOverlay = packedOverlay;
            this.red = red;
            this.green = green;
            this.blue = blue;
            this.alpha = alpha;
            this.uvTransform = uvTransform;
            this.sortDepthSq = viewSortDepthSq(modelView);
        }

        private static float finiteOrDefault(float value, float fallback) {
            return Float.isFinite(value) ? value : fallback;
        }

        private static float finiteClampedUnitOrDefault(float value, float fallback) {
            if (!Float.isFinite(value)) {
                return fallback;
            }
            return Mth.clamp(value, 0.0F, 1.0F);
        }

        private static float packedLightFloat(LegacyRenderLighting.InstanceLightProbe lightProbe, int index) {
            int packedLight = lightProbe.probe(index);
            return LightTexture.block(packedLight) + LightTexture.sky(packedLight) * 16.0F;
        }

        private void write(long address) {
            MemoryUtil.memCopy(arena.address(index), address, (long) FLOATS * Float.BYTES);
        }

        private float sortDepthSq() {
            return sortDepthSq;
        }

        private Matrix4f position() {
            return new Matrix4f(value(0), value(1), value(2), value(3), value(4), value(5), value(6), value(7),
                    value(8), value(9), value(10), value(11), value(12), value(13), value(14), value(15));
        }

        private Matrix3f normal() {
            return new Matrix3f(value(40), value(41), value(42), value(43), value(44), value(45), value(46), value(47), value(48));
        }

        private MultiBufferSource buffer() {
            return buffer;
        }

        private int packedLight() {
            return packedLight;
        }

        private int packedOverlay() {
            return packedOverlay;
        }

        private int red() {
            return red;
        }

        private int green() {
            return green;
        }

        private int blue() {
            return blue;
        }

        private int alpha() {
            return alpha;
        }

        private UvTransform uvTransform() {
            return uvTransform;
        }

        private float fadeAlpha() {
            return value(38);
        }

        @Override
        public boolean equals(Object object) {
            if (this == object) {
                return true;
            }
            if (!(object instanceof InstancedInstance other)) {
                return false;
            }
            return same(value(0), other.value(0))
                    && same(value(1), other.value(1))
                    && same(value(2), other.value(2))
                    && same(value(3), other.value(3))
                    && same(value(4), other.value(4))
                    && same(value(5), other.value(5))
                    && same(value(6), other.value(6))
                    && same(value(7), other.value(7))
                    && same(value(8), other.value(8))
                    && same(value(9), other.value(9))
                    && same(value(10), other.value(10))
                    && same(value(11), other.value(11))
                    && same(value(12), other.value(12))
                    && same(value(13), other.value(13))
                    && same(value(14), other.value(14))
                    && same(value(15), other.value(15))
                    && same(value(16), other.value(16))
                    && same(value(17), other.value(17))
                    && same(value(18), other.value(18))
                    && same(value(19), other.value(19))
                    && same(value(20), other.value(20))
                    && same(value(21), other.value(21))
                    && same(value(22), other.value(22))
                    && same(value(23), other.value(23))
                    && same(value(24), other.value(24))
                    && same(value(25), other.value(25))
                    && same(value(26), other.value(26))
                    && same(value(27), other.value(27))
                    && same(value(28), other.value(28))
                    && same(value(29), other.value(29))
                    && same(value(30), other.value(30))
                    && same(value(31), other.value(31))
                    && same(value(32), other.value(32))
                    && same(value(33), other.value(33))
                    && same(value(34), other.value(34))
                    && same(value(35), other.value(35))
                    && same(value(36), other.value(36))
                    && same(value(37), other.value(37))
                    && same(value(38), other.value(38))
                    && same(value(39), other.value(39));
        }

        @Override
        public int hashCode() {
            if (!dataHashComputed) {
                dataHash = computeDataHash();
                dataHashComputed = true;
            }
            return dataHash;
        }

        private int computeDataHash() {
            int result = 1;
            result = appendHash(result, value(0));
            result = appendHash(result, value(1));
            result = appendHash(result, value(2));
            result = appendHash(result, value(3));
            result = appendHash(result, value(4));
            result = appendHash(result, value(5));
            result = appendHash(result, value(6));
            result = appendHash(result, value(7));
            result = appendHash(result, value(8));
            result = appendHash(result, value(9));
            result = appendHash(result, value(10));
            result = appendHash(result, value(11));
            result = appendHash(result, value(12));
            result = appendHash(result, value(13));
            result = appendHash(result, value(14));
            result = appendHash(result, value(15));
            result = appendHash(result, value(16));
            result = appendHash(result, value(17));
            result = appendHash(result, value(18));
            result = appendHash(result, value(19));
            result = appendHash(result, value(20));
            result = appendHash(result, value(21));
            result = appendHash(result, value(22));
            result = appendHash(result, value(23));
            result = appendHash(result, value(24));
            result = appendHash(result, value(25));
            result = appendHash(result, value(26));
            result = appendHash(result, value(27));
            result = appendHash(result, value(28));
            result = appendHash(result, value(29));
            result = appendHash(result, value(30));
            result = appendHash(result, value(31));
            result = appendHash(result, value(32));
            result = appendHash(result, value(33));
            result = appendHash(result, value(34));
            result = appendHash(result, value(35));
            result = appendHash(result, value(36));
            result = appendHash(result, value(37));
            result = appendHash(result, value(38));
            result = appendHash(result, value(39));
            return result;
        }

        private static int appendHash(int hash, float value) {
            return 31 * hash + Float.floatToIntBits(value);
        }

        private static boolean same(float left, float right) {
            return Float.floatToIntBits(left) == Float.floatToIntBits(right);
        }
    }

    private static float viewSortDepthSq(Matrix4f matrix) {
        float x = matrix.m30();
        float y = matrix.m31();
        float z = matrix.m32();
        return x * x + y * y + z * z;
    }

    /** Exact emitted-corner indexing. Mesh and atlas each own one reference to these native bytes. */
    private static final class IndexedInstancedGeometry implements AutoCloseable {
        private static final int VERTEX_BYTES = 44;
        private ByteBuffer vertices;
        private ByteBuffer indices;
        private int references = 1;

        private IndexedInstancedGeometry(ByteBuffer vertices, ByteBuffer indices) {
            this.vertices = vertices;
            this.indices = indices;
        }

        /** Preserve the expanded 0,1,2,2,3,0 corner stream using identical records in the existing VBO. */
        private static ByteBuffer expandedQuadReuseIndices(int vertexCount) {
            if (vertexCount < 0 || vertexCount % 6 != 0) {
                throw new IllegalArgumentException("Invalid expanded Iris quad count");
            }
            ByteBuffer indices = MemoryUtil.memAlloc(Math.multiplyExact(vertexCount, Integer.BYTES))
                    .order(ByteOrder.nativeOrder());
            for (int first = 0; first < vertexCount; first += 6) {
                indices.putInt(first).putInt(first + 1).putInt(first + 2);
                indices.putInt(first + 2).putInt(first + 4).putInt(first);
            }
            return indices.flip();
        }

        private static IndexedInstancedGeometry compact(ByteBuffer corners, boolean quads) {
            return compact(corners, quads, VERTEX_BYTES);
        }

        private static IndexedInstancedGeometry compact(ByteBuffer corners, boolean quads, int stride) {
            return compact(corners, quads, stride, false);
        }

        private static IndexedInstancedGeometry compact(ByteBuffer corners, boolean quads, int stride, boolean allowShort) {
            int cornerCount = corners.remaining() / stride;
            int indexCount = quads ? Math.multiplyExact(cornerCount / 4, 6) : cornerCount;
            int tableSize = 1;
            while (tableSize < cornerCount * 2L) {
                tableSize = Math.multiplyExact(tableSize, 2);
            }
            int[] table = new int[tableSize];
            int[] remap = new int[cornerCount];
            int uniqueCount = 0;
            for (int corner = 0; corner < cornerCount; corner++) {
                int sourceOffset = corner * stride;
                int bucket = vertexHash(corners, sourceOffset, stride) & (tableSize - 1);
                while (table[bucket] != 0
                        && !sameVertex(corners, sourceOffset, (table[bucket] - 1) * stride, stride)) {
                    bucket = (bucket + 1) & (tableSize - 1);
                }
                int sharedIndex = table[bucket] - 1;
                if (sharedIndex < 0) {
                    sharedIndex = uniqueCount++;
                    if (sharedIndex != corner) {
                        MemoryUtil.memCopy(MemoryUtil.memAddress(corners) + sourceOffset,
                                MemoryUtil.memAddress(corners) + (long) sharedIndex * stride, stride);
                    }
                    table[bucket] = sharedIndex + 1;
                }
                remap[corner] = sharedIndex;
            }
            ByteBuffer vertices = null;
            ByteBuffer indices = null;
            boolean transferred = false;
            try {
                vertices = MemoryUtil.memAlloc(Math.multiplyExact(uniqueCount, stride))
                        .order(ByteOrder.nativeOrder());
                if (vertices.remaining() > 0) {
                    MemoryUtil.memCopy(MemoryUtil.memAddress(corners), MemoryUtil.memAddress(vertices),
                            vertices.remaining());
                }
                // The largest referenced vertex determines the index width, not the
                // triangle count. Leave 0xffff unused and preserve uint32 for MDI.
                boolean shortIndices = allowShort && !quads && uniqueCount <= 0xffff;
                indices = MemoryUtil.memAlloc(Math.multiplyExact(indexCount, shortIndices ? Short.BYTES : Integer.BYTES))
                        .order(ByteOrder.nativeOrder());
                if (quads) {
                    for (int i = 0; i + 3 < cornerCount; i += 4) {
                        indices.putInt(remap[i]).putInt(remap[i + 1]).putInt(remap[i + 2]);
                        indices.putInt(remap[i + 2]).putInt(remap[i + 3]).putInt(remap[i]);
                    }
                } else if (shortIndices) {
                    for (int sharedIndex : remap) indices.putShort((short) sharedIndex);
                } else {
                    for (int sharedIndex : remap) indices.putInt(sharedIndex);
                }
                indices.flip();
                IndexedInstancedGeometry geometry = new IndexedInstancedGeometry(vertices, indices);
                transferred = true;
                return geometry;
            } finally {
                if (!transferred) {
                    if (vertices != null) MemoryUtil.memFree((Buffer) vertices);
                    if (indices != null) MemoryUtil.memFree((Buffer) indices);
                }
            }
        }

        private static int vertexHash(ByteBuffer corners, int offset, int stride) {
            int hash = 1;
            for (int word = 0; word < stride; word += Integer.BYTES) {
                hash = 31 * hash + corners.getInt(offset + word);
            }
            return hash ^ (hash >>> 16);
        }

        private static boolean sameVertex(ByteBuffer corners, int leftOffset, int rightOffset, int stride) {
            for (int word = 0; word < stride; word += Integer.BYTES) {
                if (corners.getInt(leftOffset + word) != corners.getInt(rightOffset + word)) {
                    return false;
                }
            }
            return true;
        }

        private synchronized IndexedInstancedGeometry retain() {
            if (references <= 0) throw new IllegalStateException("OBJ geometry already released");
            references = Math.addExact(references, 1);
            return this;
        }

        private ByteBuffer vertexBytes() {
            if (vertices == null) throw new IllegalStateException("OBJ vertices already released");
            return vertices.asReadOnlyBuffer().order(ByteOrder.nativeOrder());
        }

        private ByteBuffer indexBytes() {
            if (indices == null) throw new IllegalStateException("OBJ indices already released");
            return indices.asReadOnlyBuffer().order(ByteOrder.nativeOrder());
        }

        @Override
        public synchronized void close() {
            if (references <= 0 || --references > 0) return;
            MemoryUtil.memFree((Buffer) vertices);
            MemoryUtil.memFree((Buffer) indices);
            vertices = null;
            indices = null;
        }
    }

    private record InstancedMesh(InstancedMeshKey key, VertexFormat.Mode sourceMode,
                                 List<PreparedVertex> sourceVertices, InstancedMeshBounds bounds, IndexedInstancedGeometry geometry,
                                 long lightSampleKey, int vaoId, int vboId, int indexVboId, int instanceVboId,
                                 int vertexCount, int indexCount, long byteSize, AtomicInteger instanceCapacityBytes,
                                 AtomicBoolean closed) {
        private LegacyRenderLighting.LightProbe sampleLightProbe(Matrix4f modelView, int packedLight) {
            return bounds.sampleLightProbe(modelView, lightSampleKey, packedLight);
        }

        private LegacyRenderLighting.InstanceLightProbe sampleInstanceLightProbe(Matrix4f modelView, int packedLight,
                boolean useSlicedLight) {
            if (packedLight == LightTexture.FULL_BRIGHT) {
                return LegacyRenderLighting.SlicedLightProbe.uniform(packedLight);
            }
            if (useSlicedLight) {
                return bounds.sampleSlicedLightProbe(modelView, lightSampleKey, packedLight);
            }
            return bounds.sampleImmediateLightProbe(modelView, lightSampleKey, packedLight);
        }

        private void enableVertexAttribArraysOnBoundVao() {
            if (vaoId == 0) {
                return;
            }
            for (int attribute = 0; attribute <= 13; attribute++) {
                GL20.glEnableVertexAttribArray(attribute);
            }
        }

        private void close() {
            if (!closed.compareAndSet(false, true)) {
                return;
            }
            GlObjectDeleteGuard guard = GlObjectDeleteGuard.snapshot();
            Throwable failure = null;
            try {
                if (vaoId != 0) {
                    int targetVao = vaoId;
                    failure = GlObjectDeleteGuard.restoreStep(failure, () -> GL30.glDeleteVertexArrays(targetVao));
                }
                if (vboId != 0) {
                    int targetVbo = vboId;
                    failure = GlObjectDeleteGuard.restoreStep(failure, () -> GL15.glDeleteBuffers(targetVbo));
                }
                if (indexVboId != 0) {
                    int targetIndexVbo = indexVboId;
                    failure = GlObjectDeleteGuard.restoreStep(failure,
                            () -> GL15.glDeleteBuffers(targetIndexVbo));
                }
                if (instanceVboId != 0) {
                    int targetInstanceVbo = instanceVboId;
                    failure = GlObjectDeleteGuard.restoreStep(failure,
                            () -> GL15.glDeleteBuffers(targetInstanceVbo));
                }
            } finally {
                try {
                    guard.restoreAfterDeleting(vaoId, vboId, indexVboId, instanceVboId);
                } finally {
                    geometry.close();
                }
            }
            if (failure != null) {
                throw new IllegalStateException("Legacy OBJ instanced mesh cleanup failed", failure);
            }
        }
    }

    private record InstancedMeshBounds(float minX, float minY, float minZ,
                                       float maxX, float maxY, float maxZ,
                                       float invSizeX, float invSizeY, float invSizeZ) {
        private static final float MIN_EXTENT = 1.0E-5F;

        private static InstancedMeshBounds of(List<PreparedVertex> vertices) {
            float minX = Float.POSITIVE_INFINITY;
            float minY = Float.POSITIVE_INFINITY;
            float minZ = Float.POSITIVE_INFINITY;
            float maxX = Float.NEGATIVE_INFINITY;
            float maxY = Float.NEGATIVE_INFINITY;
            float maxZ = Float.NEGATIVE_INFINITY;
            for (PreparedVertex vertex : vertices) {
                Vector3f position = vertex.position();
                minX = Math.min(minX, position.x());
                minY = Math.min(minY, position.y());
                minZ = Math.min(minZ, position.z());
                maxX = Math.max(maxX, position.x());
                maxY = Math.max(maxY, position.y());
                maxZ = Math.max(maxZ, position.z());
            }
            if (!Float.isFinite(minX) || !Float.isFinite(minY) || !Float.isFinite(minZ)
                    || !Float.isFinite(maxX) || !Float.isFinite(maxY) || !Float.isFinite(maxZ)) {
                return new InstancedMeshBounds(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F,
                        0.0F, 0.0F, 0.0F);
            }
            return new InstancedMeshBounds(minX, minY, minZ, maxX, maxY, maxZ,
                    inverseExtent(maxX - minX),
                    inverseExtent(maxY - minY),
                    inverseExtent(maxZ - minZ));
        }

        private static InstancedMeshBounds ofLines(List<UntexturedLineTransient> lines) {
            float minX = Float.POSITIVE_INFINITY;
            float minY = Float.POSITIVE_INFINITY;
            float minZ = Float.POSITIVE_INFINITY;
            float maxX = Float.NEGATIVE_INFINITY;
            float maxY = Float.NEGATIVE_INFINITY;
            float maxZ = Float.NEGATIVE_INFINITY;
            for (UntexturedLineTransient line : lines) {
                minX = (float) Math.min(minX, Math.min(line.x0(), line.x1()));
                minY = (float) Math.min(minY, Math.min(line.y0(), line.y1()));
                minZ = (float) Math.min(minZ, Math.min(line.z0(), line.z1()));
                maxX = (float) Math.max(maxX, Math.max(line.x0(), line.x1()));
                maxY = (float) Math.max(maxY, Math.max(line.y0(), line.y1()));
                maxZ = (float) Math.max(maxZ, Math.max(line.z0(), line.z1()));
            }
            if (!Float.isFinite(minX) || !Float.isFinite(minY) || !Float.isFinite(minZ)
                    || !Float.isFinite(maxX) || !Float.isFinite(maxY) || !Float.isFinite(maxZ)) {
                return new InstancedMeshBounds(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F,
                        0.0F, 0.0F, 0.0F);
            }
            return new InstancedMeshBounds(minX, minY, minZ, maxX, maxY, maxZ,
                    inverseExtent(maxX - minX),
                    inverseExtent(maxY - minY),
                    inverseExtent(maxZ - minZ));
        }

        private static InstancedMeshBounds ofVertexColors(List<UntexturedVertexColor> vertices) {
            float minX = Float.POSITIVE_INFINITY;
            float minY = Float.POSITIVE_INFINITY;
            float minZ = Float.POSITIVE_INFINITY;
            float maxX = Float.NEGATIVE_INFINITY;
            float maxY = Float.NEGATIVE_INFINITY;
            float maxZ = Float.NEGATIVE_INFINITY;
            for (UntexturedVertexColor vertex : vertices) {
                minX = (float) Math.min(minX, vertex.x());
                minY = (float) Math.min(minY, vertex.y());
                minZ = (float) Math.min(minZ, vertex.z());
                maxX = (float) Math.max(maxX, vertex.x());
                maxY = (float) Math.max(maxY, vertex.y());
                maxZ = (float) Math.max(maxZ, vertex.z());
            }
            if (!Float.isFinite(minX) || !Float.isFinite(minY) || !Float.isFinite(minZ)
                    || !Float.isFinite(maxX) || !Float.isFinite(maxY) || !Float.isFinite(maxZ)) {
                return new InstancedMeshBounds(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F,
                        0.0F, 0.0F, 0.0F);
            }
            return new InstancedMeshBounds(minX, minY, minZ, maxX, maxY, maxZ,
                    inverseExtent(maxX - minX),
                    inverseExtent(maxY - minY),
                    inverseExtent(maxZ - minZ));
        }

        private LegacyRenderLighting.LightProbe sampleLightProbe(Matrix4f modelView, int packedLight) {
            return LegacyRenderLighting.sampleModelViewLight(modelView, minX, minY, minZ, maxX, maxY, maxZ,
                    packedLight);
        }

        private LegacyRenderLighting.LightProbe sampleLightProbe(Matrix4f modelView, long partIdentityHash,
                int packedLight) {
            return LegacyRenderLighting.sampleModelViewLight(modelView, partIdentityHash, minX, minY, minZ,
                    maxX, maxY, maxZ, packedLight);
        }

        private LegacyRenderLighting.InstanceLightProbe sampleImmediateLightProbe(Matrix4f modelView,
                long partIdentityHash, int packedLight) {
            return LegacyRenderLighting.sampleImmediateModelViewLight(modelView, partIdentityHash,
                    minX, minY, minZ, maxX, maxY, maxZ, packedLight);
        }

        private LegacyRenderLighting.SlicedLightProbe sampleSlicedLightProbe(Matrix4f modelView, long partIdentityHash,
                int packedLight) {
            return LegacyRenderLighting.sampleModelViewSlicedLight(modelView, partIdentityHash, minX, minY, minZ,
                    maxX, maxY, maxZ, packedLight);
        }

        private static float inverseExtent(float extent) {
            return Math.abs(extent) < MIN_EXTENT ? 0.0F : 1.0F / extent;
        }

        private float weightX(float x) {
            return clampUnit((x - minX) * invSizeX);
        }

        private float weightY(float y) {
            return clampUnit((y - minY) * invSizeY);
        }

        private float weightZ(float z) {
            return clampUnit((z - minZ) * invSizeZ);
        }

        private static float clampUnit(float value) {
            return Math.max(0.0F, Math.min(1.0F, value));
        }
    }

    private enum SelectionCacheMode {
        ONLY,
        ALL_EXCEPT,
        CALL_ORDER,
        LAST_GROUP
    }

    private record SelectionCacheKey(SelectionCacheMode mode, List<String> names) {
    }

    private static final class SelectionCacheEntry {
        private final List<Group> groups;
        private final String stableBatchKey;
        private PreparedBatch batch;

        private SelectionCacheEntry(List<Group> groups, String stableBatchKey) {
            this.groups = groups;
            this.stableBatchKey = stableBatchKey;
        }

        private List<Group> groups() {
            return groups;
        }

        private PreparedBatch batch() {
            if (groups.isEmpty()) {
                return null;
            }
            if (batch == null) {
                batch = PreparedBatch.from(groups, stableBatchKey);
                if (batch.empty()) {
                    CACHE_METRICS.recordSelectionCacheEmptyBuild();
                } else {
                    CACHE_METRICS.recordSelectionCachePreparedBatchBuild();
                }
            }
            return batch.empty() ? null : batch;
        }
    }

    public static final class SelectionHandle {
        private final SelectionCacheMode mode;
        private final List<String> requestedNames;
        private final List<String> normalizedNames;
        private final String[] rawNames;
        private LegacyWavefrontModel model;
        private int generation = Integer.MIN_VALUE;
        private List<Group> groups = List.of();
        private PreparedBatch batch;
        private PreparedBatch particleTriangles;
        private LegacyWavefrontModel warningModel;
        private int warningGeneration = Integer.MIN_VALUE;

        private SelectionHandle(SelectionCacheMode mode, List<String> requestedNames, List<String> normalizedNames,
                String[] rawNames) {
            this.mode = mode;
            this.requestedNames = requestedNames;
            this.normalizedNames = normalizedNames;
            this.rawNames = rawNames;
        }

        private List<Group> groups(LegacyWavefrontModel model) {
            if (this.model != model || generation != model.selectionGeneration) {
                particleTriangles = null;
                SelectionCacheKey key = new SelectionCacheKey(mode, normalizedNames);
                groups = model.createSelectedGroups(key);
                CACHE_METRICS.recordSelectionHandleRefresh();
                if (groups.isEmpty()) {
                    batch = PreparedBatch.EMPTY;
                    CACHE_METRICS.recordSelectionHandleEmptyBuild();
                } else {
                    batch = PreparedBatch.from(groups, model.stableSelectionBatchKey(key, groups));
                    if (batch.empty()) {
                        CACHE_METRICS.recordSelectionHandleEmptyBuild();
                        batch = PreparedBatch.EMPTY;
                    } else {
                        CACHE_METRICS.recordSelectionHandlePreparedBatchBuild();
                    }
                }
                this.model = model;
                generation = model.selectionGeneration;
            }
            return groups;
        }

        private PreparedBatch batch(LegacyWavefrontModel model) {
            groups(model);
            return batch;
        }

        private PreparedBatch particleTriangles(LegacyWavefrontModel model) {
            PreparedBatch source = batch(model);
            if (source.quadVertices().isEmpty()) return source;
            if (particleTriangles == null) {
                List<PreparedVertex> vertices = new ArrayList<>(source.vertexCount());
                for (var triangle : orderedTriangles(source)) {
                    vertices.add(triangle.v0);
                    vertices.add(triangle.v1);
                    vertices.add(triangle.v2);
                }
                particleTriangles = PreparedBatch.of(source.stableKey() + "|particles", List.of(), vertices);
            }
            return particleTriangles;
        }

        private void warnMissingNamedGroups(LegacyWavefrontModel model) {
            if (warningModel != model || warningGeneration != model.selectionGeneration) {
                model.warnMissingNamedGroups(rawNames);
                warningModel = model;
                warningGeneration = model.selectionGeneration;
            }
        }

        public List<String> requestedNames() {
            return requestedNames;
        }
    }

    private record ClippedVertex(Vector3f vertex, UV uv, Vector3f normal) {
        private ClippedVertex copy() {
            return new ClippedVertex(new Vector3f(vertex), uv, new Vector3f(normal));
        }
    }

    public record UvTransform(float uScale, float uFromV, float vFromU, float vScale,
            float uOffset, float vOffset, float textureOffset, boolean gpuMeshCacheable) {
        public static final UvTransform DEFAULT = new UvTransform(1.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F);

        public UvTransform(float uScale, float uFromV, float vFromU, float vScale,
                float uOffset, float vOffset, float textureOffset) {
            this(uScale, uFromV, vFromU, vScale, uOffset, vOffset, textureOffset, true);
        }

        public static UvTransform dynamic(float uScale, float uFromV, float vFromU, float vScale,
                float uOffset, float vOffset, float textureOffset) {
            return new UvTransform(uScale, uFromV, vFromU, vScale, uOffset, vOffset, textureOffset, false);
        }
    }

    public record UntexturedTransientQuad(
            double x0, double y0, double z0,
            double x1, double y1, double z1,
            double x2, double y2, double z2,
            double x3, double y3, double z3) {
    }

    public record UntexturedLineTransient(double x0, double y0, double z0,
                                          double x1, double y1, double z1,
                                          int color, int alpha,
                                          float normalX, float normalY, float normalZ) {
        public UntexturedLineTransient(double x0, double y0, double z0,
                double x1, double y1, double z1, int color, int alpha) {
            this(x0, y0, z0, x1, y1, z1, color & 0xFFFFFF, clampColor(alpha),
                    normalX(x0, y0, z0, x1, y1, z1),
                    normalY(x0, y0, z0, x1, y1, z1),
                    normalZ(x0, y0, z0, x1, y1, z1));
        }

        private static float normalX(double x0, double y0, double z0, double x1, double y1, double z1) {
            double length = length(x0, y0, z0, x1, y1, z1);
            return length <= 1.0E-6D ? 0.0F : (float) ((x1 - x0) / length);
        }

        private static float normalY(double x0, double y0, double z0, double x1, double y1, double z1) {
            double length = length(x0, y0, z0, x1, y1, z1);
            return length <= 1.0E-6D ? 1.0F : (float) ((y1 - y0) / length);
        }

        private static float normalZ(double x0, double y0, double z0, double x1, double y1, double z1) {
            double length = length(x0, y0, z0, x1, y1, z1);
            return length <= 1.0E-6D ? 0.0F : (float) ((z1 - z0) / length);
        }

        private static double length(double x0, double y0, double z0, double x1, double y1, double z1) {
            double dx = x1 - x0;
            double dy = y1 - y0;
            double dz = z1 - z0;
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }
    }

    private record UntexturedVertexColorTransientQuad(UntexturedVertexColor v0, UntexturedVertexColor v1,
                                                      UntexturedVertexColor v2, UntexturedVertexColor v3) {
        private int minimumAlpha() {
            return Math.min(Math.min(v0.alpha(), v1.alpha()), Math.min(v2.alpha(), v3.alpha()));
        }
    }

    private record UntexturedVertexColorTransientTriangle(UntexturedVertexColor v0, UntexturedVertexColor v1,
                                                          UntexturedVertexColor v2) {
        private int minimumAlpha() {
            return Math.min(v0.alpha(), Math.min(v1.alpha(), v2.alpha()));
        }
    }

    private record UntexturedVertexColor(double x, double y, double z, int red, int green, int blue, int alpha) {
    }

    private record UV(float u, float v) {
        private static final UV ZERO = new UV(0.0F, 0.0F);
    }
}
