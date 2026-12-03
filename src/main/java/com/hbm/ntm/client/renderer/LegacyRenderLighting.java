package com.hbm.ntm.client.renderer;

import com.hbm.ntm.block.LegacyMachineDefinition;
import com.hbm.ntm.multiblock.LegacyMultiblockLayout;
import com.hbm.ntm.multiblock.MultiblockCoreBlock;
import com.mojang.blaze3d.systems.RenderSystem;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayDeque;

public final class LegacyRenderLighting {
    private static final double INSIDE_EPSILON = 1.0E-4D;
    private static final double MAX_INTERPOLATED_EXTENT = 1.05D;
    private static final double MAX_AUTO_ANCHOR_LOCAL_TRANSLATION_SQ = 96.0D * 96.0D;
    private static final float MODEL_SAMPLE_INSET = 1.0F / 64.0F;
    private static final float MODEL_SAMPLE_SHELL = 0.55F;
    private static final long PROBE_CACHE_PRUNE_EVERY_FRAMES = 600L;
    private static final long PROBE_CACHE_STALE_AFTER_FRAMES = 600L;
    private static final int MODEL_VIEW_CONTEXT_POOL_LIMIT = 32;
    private static final int MAX_SAMPLE_SEQUENCES = 1024;
    private static int sampleSequenceCount;
    private static final ThreadLocal<LightProbe> CURRENT_INSTANCE_LIGHT_PROBE = new ThreadLocal<>();
    private static final ThreadLocal<ModelViewSamplingAnchor> CURRENT_MODEL_VIEW_ANCHOR = new ThreadLocal<>();
    private static final ThreadLocal<ModelViewSamplingContext> MODEL_VIEW_SAMPLING_CONTEXT = new ThreadLocal<>();
    private static final ThreadLocal<ModelLightScratch> MODEL_LIGHT_SCRATCH =
            ThreadLocal.withInitial(ModelLightScratch::new);
    private static final ThreadLocal<ArrayDeque<ModelViewSamplingContext>> MODEL_VIEW_CONTEXT_POOL =
            ThreadLocal.withInitial(ArrayDeque::new);
    private static final LightProbe[] UNIFORM_LIGHT_PROBE_CACHE = new LightProbe[256];
    private static final LightProbe[] INTERPOLATED_UNIFORM_LIGHT_PROBE_CACHE = new LightProbe[256];
    private static final SlicedLightProbe[] UNIFORM_SLICED_LIGHT_PROBE_CACHE = new SlicedLightProbe[256];
    private static final Long2ObjectOpenHashMap<CachedLightProbe> ANCHORED_PROBE_CACHE =
            new Long2ObjectOpenHashMap<>();
    private static final Long2ObjectOpenHashMap<CachedSlicedLightProbe> SLICED_ANCHORED_PROBE_CACHE =
            new Long2ObjectOpenHashMap<>();
    private static long frameGeneration;
    private static long anchoredProbeQueries;
    private static long anchoredProbeHits;
    private static long anchoredProbeMisses;
    private static long slicedProbeQueries;
    private static long slicedProbeHits;
    private static long slicedProbeMisses;
    private static long probeCachePruneRuns;
    private static long probeCachePrunedEntries;
    private static long currentFrameAnchoredProbeQueries;
    private static long currentFrameAnchoredProbeHits;
    private static long currentFrameAnchoredProbeMisses;
    private static long currentFrameSlicedProbeQueries;
    private static long currentFrameSlicedProbeHits;
    private static long currentFrameSlicedProbeMisses;
    private static long currentFrameProbeCachePruneRuns;
    private static long currentFrameProbeCachePrunedEntries;
    private static long lastFrameAnchoredProbeQueries;
    private static long lastFrameAnchoredProbeHits;
    private static long lastFrameAnchoredProbeMisses;
    private static long lastFrameSlicedProbeQueries;
    private static long lastFrameSlicedProbeHits;
    private static long lastFrameSlicedProbeMisses;
    private static long lastFrameProbeCachePruneRuns;
    private static long lastFrameProbeCachePrunedEntries;

    public static void beginFrame() {
        rollProbeCacheFrameStats();
        advanceFrameGeneration();
        clearCurrentProbe();
        MODEL_VIEW_SAMPLING_CONTEXT.remove();
    }

    public static void endBlockEntityPass() {
        advanceFrameGeneration();
        clearCurrentProbe();
        MODEL_VIEW_SAMPLING_CONTEXT.remove();
    }

    private static void advanceFrameGeneration() {
        frameGeneration++;
        if (frameGeneration % PROBE_CACHE_PRUNE_EVERY_FRAMES == 0L) {
            pruneProbeCaches();
        }
    }

    private static void rollProbeCacheFrameStats() {
        lastFrameAnchoredProbeQueries = currentFrameAnchoredProbeQueries;
        lastFrameAnchoredProbeHits = currentFrameAnchoredProbeHits;
        lastFrameAnchoredProbeMisses = currentFrameAnchoredProbeMisses;
        lastFrameSlicedProbeQueries = currentFrameSlicedProbeQueries;
        lastFrameSlicedProbeHits = currentFrameSlicedProbeHits;
        lastFrameSlicedProbeMisses = currentFrameSlicedProbeMisses;
        lastFrameProbeCachePruneRuns = currentFrameProbeCachePruneRuns;
        lastFrameProbeCachePrunedEntries = currentFrameProbeCachePrunedEntries;
        currentFrameAnchoredProbeQueries = 0L;
        currentFrameAnchoredProbeHits = 0L;
        currentFrameAnchoredProbeMisses = 0L;
        currentFrameSlicedProbeQueries = 0L;
        currentFrameSlicedProbeHits = 0L;
        currentFrameSlicedProbeMisses = 0L;
        currentFrameProbeCachePruneRuns = 0L;
        currentFrameProbeCachePrunedEntries = 0L;
    }

    public static void clearCurrentProbe() {
        CURRENT_INSTANCE_LIGHT_PROBE.remove();
        clearModelViewAnchor();
    }

    public static int resolveBlockEntityLight(BlockEntity blockEntity, int packedLight) {
        Level level = blockEntity.getLevel();
        if (level == null) {
            publishUniformProbe(packedLight);
            return packedLight;
        }
        BlockPos pos = blockEntity.getBlockPos();
        LightProbe probe = sampleBoundsProbe(level, new AABB(pos), packedLight, true);
        int resolved = brightest(packedLight,
                LegacyLightSampleCache.sample(level, pos),
                LegacyLightSampleCache.sample(level, pos.getX(), pos.getY() + 1, pos.getZ()),
                probe.c000(),
                probe.c100(),
                probe.c010(),
                probe.c110(),
                probe.c001(),
                probe.c101(),
                probe.c011(),
                probe.c111());
        publishProbe(blockEntity, probe.withResolvedLight(resolved));
        return resolved;
    }

    public static int resolveMultiblockLight(BlockEntity blockEntity, int packedLight) {
        Level level = blockEntity.getLevel();
        if (level == null) {
            publishUniformProbe(packedLight);
            return packedLight;
        }
        BlockState state = blockEntity.getBlockState();
        if (state.getBlock() instanceof MultiblockCoreBlock coreBlock) {
            BlockPos pos = blockEntity.getBlockPos();
            LegacyMultiblockLayout layout = coreBlock.getMultiblockLayout(state, level, pos);
            if (layout != null) {
                return resolveLayoutLight(blockEntity, layout, pos, packedLight);
            }
        }
        return resolveBlockEntityLight(blockEntity, packedLight);
    }

    public static int resolveMachineLight(BlockEntity blockEntity, BlockState state,
            LegacyMachineDefinition definition, int packedLight) {
        BlockPos pos = blockEntity.getBlockPos();
        return resolveLayoutLight(blockEntity, definition.layout(state), pos, packedLight);
    }

    private static int resolveLayoutLight(BlockEntity blockEntity, LegacyMultiblockLayout layout,
            BlockPos pos, int packedLight) {
        LegacyMultiblockLayout.LocalBounds bounds = layout.structureBounds();
        // Match LocalBounds.at: integer addition precedes widening, including overflow.
        double x0 = pos.getX() + bounds.minX();
        double y0 = pos.getY() + bounds.minY();
        double z0 = pos.getZ() + bounds.minZ();
        double x1 = pos.getX() + bounds.maxX();
        double y1 = pos.getY() + bounds.maxY();
        double z1 = pos.getZ() + bounds.maxZ();
        Level level = blockEntity.getLevel();
        if (level == null) {
            publishUniformProbe(packedLight);
            return packedLight;
        }
        // AABB normalizes each axis even when integer overflow reversed its endpoints.
        return resolveFiniteBoundsLight(blockEntity, level,
                Math.min(x0, x1), Math.min(y0, y1), Math.min(z0, z1),
                Math.max(x0, x1), Math.max(y0, y1), Math.max(z0, z1), packedLight);
    }

    public static int resolveBoundsLight(BlockEntity blockEntity, AABB bounds, int packedLight) {
        Level level = blockEntity.getLevel();
        if (level == null) {
            publishUniformProbe(packedLight);
            return packedLight;
        }
        if (!isFinite(bounds)) {
            return resolveBlockEntityLight(blockEntity, packedLight);
        }
        return resolveFiniteBoundsLight(blockEntity, level,
                bounds.minX, bounds.minY, bounds.minZ, bounds.maxX, bounds.maxY, bounds.maxZ, packedLight);
    }

    private static int resolveFiniteBoundsLight(BlockEntity blockEntity, Level level,
            double minX, double minY, double minZ, double maxX, double maxY, double maxZ, int packedLight) {
        BlockPos pos = blockEntity.getBlockPos();
        boolean interpolationSafe = maxX - minX <= MAX_INTERPOLATED_EXTENT
                && maxY - minY <= MAX_INTERPOLATED_EXTENT
                && maxZ - minZ <= MAX_INTERPOLATED_EXTENT;
        LightProbe probe = sampleBoundsProbe(level, minX, minY, minZ, maxX, maxY, maxZ,
                packedLight, interpolationSafe);
        double centerX = (minX + maxX) * 0.5D;
        double centerY = (minY + maxY) * 0.5D;
        double centerZ = (minZ + maxZ) * 0.5D;
        double sampleTopY = insideMax(maxY);

        int resolved = brightest(packedLight,
                LegacyLightSampleCache.sample(level, pos),
                LegacyLightSampleCache.sample(level, pos.getX(), pos.getY() + 1, pos.getZ()),
                LegacyLightSampleCache.sample(level, centerX, minY, centerZ),
                LegacyLightSampleCache.sample(level, centerX, centerY, centerZ),
                LegacyLightSampleCache.sample(level, centerX, sampleTopY, centerZ),
                probe.c000(),
                probe.c100(),
                probe.c010(),
                probe.c110(),
                probe.c001(),
                probe.c101(),
                probe.c011(),
                probe.c111());
        publishProbe(blockEntity, probe.withResolvedLight(resolved));
        return resolved;
    }

    public static LightProbe currentInstanceLightProbe(int packedLight) {
        if (packedLight == LightTexture.FULL_BRIGHT) {
            return LightProbe.uniform(packedLight);
        }
        LightProbe probe = CURRENT_INSTANCE_LIGHT_PROBE.get();
        if (probe != null && probe.resolvedLight() == packedLight) {
            return probe.interpolationSafe() ? probe : LightProbe.uniform(packedLight);
        }
        return LightProbe.uniform(packedLight);
    }

    public static LightProbe sampleModelViewLight(Matrix4f modelView, float minX, float minY, float minZ,
            float maxX, float maxY, float maxZ, int packedLight) {
        return sampleModelViewLight(modelView, 0L, minX, minY, minZ, maxX, maxY, maxZ, packedLight);
    }

    public static LightProbe sampleModelViewLight(Matrix4f modelView, long partIdentityHash,
            float minX, float minY, float minZ, float maxX, float maxY, float maxZ, int packedLight) {
        return (LightProbe) sampleModelViewLight(modelView, partIdentityHash,
                minX, minY, minZ, maxX, maxY, maxZ, packedLight, false);
    }

    /** The returned probe must be copied immediately, before another model light sample on this thread. */
    public static InstanceLightProbe sampleImmediateModelViewLight(Matrix4f modelView, long partIdentityHash,
            float minX, float minY, float minZ, float maxX, float maxY, float maxZ, int packedLight) {
        return sampleModelViewLight(modelView, partIdentityHash,
                minX, minY, minZ, maxX, maxY, maxZ, packedLight, true);
    }

    private static InstanceLightProbe sampleModelViewLight(Matrix4f modelView, long partIdentityHash,
            float minX, float minY, float minZ, float maxX, float maxY, float maxZ, int packedLight,
            boolean immediate) {
        if (packedLight == LightTexture.FULL_BRIGHT || modelView == null || !areFinite(minX, minY, minZ, maxX, maxY, maxZ)) {
            return LightProbe.uniform(packedLight);
        }
        Minecraft minecraft = Minecraft.getInstance();
        Level level = minecraft.level;
        if (level == null || minecraft.gameRenderer == null) {
            return currentInstanceLightProbe(packedLight);
        }
        ModelLightScratch scratch = MODEL_LIGHT_SCRATCH.get();
        ModelViewSamplingContext context = MODEL_VIEW_SAMPLING_CONTEXT.get();
        if (context != null && context.level() == level) {
            return sampleAnchoredModelViewLight(context, scratch, modelView, partIdentityHash,
                    minX, minY, minZ, maxX, maxY, maxZ, packedLight);
        }
        ModelViewSamplingAnchor anchor = CURRENT_MODEL_VIEW_ANCHOR.get();
        if (anchor != null && anchor.level() == level && anchor.resolvedLight() == packedLight) {
            return sampleBlockAnchoredModelViewLight(anchor.level(), anchor.blockPos(), scratch, modelView, partIdentityHash,
                    minX, minY, minZ, maxX, maxY, maxZ, packedLight);
        }
        Vec3 camera = minecraft.gameRenderer.getMainCamera().getPosition();
        scratch.inverseViewRotation.identity().set(RenderSystem.getInverseViewRotationMatrix());
        float insetX = boundedInset(minX, maxX);
        float insetY = boundedInset(minY, maxY);
        float insetZ = boundedInset(minZ, maxZ);
        float sampleMinX = minX + insetX;
        float sampleMinY = minY + insetY;
        float sampleMinZ = minZ + insetZ;
        float sampleMaxX = maxX - insetX;
        float sampleMaxY = maxY - insetY;
        float sampleMaxZ = maxZ - insetZ;

        int c000 = sampleModelCorner(level, camera, scratch, modelView,
                sampleMinX, sampleMinY, sampleMinZ,
                shellMin(sampleMinX), shellMin(sampleMinY), shellMin(sampleMinZ),
                packedLight);
        int c100 = sampleModelCorner(level, camera, scratch, modelView,
                sampleMaxX, sampleMinY, sampleMinZ,
                shellMax(sampleMaxX), shellMin(sampleMinY), shellMin(sampleMinZ),
                packedLight);
        int c010 = sampleModelCorner(level, camera, scratch, modelView,
                sampleMinX, sampleMaxY, sampleMinZ,
                shellMin(sampleMinX), shellMax(sampleMaxY), shellMin(sampleMinZ),
                packedLight);
        int c110 = sampleModelCorner(level, camera, scratch, modelView,
                sampleMaxX, sampleMaxY, sampleMinZ,
                shellMax(sampleMaxX), shellMax(sampleMaxY), shellMin(sampleMinZ),
                packedLight);
        int c001 = sampleModelCorner(level, camera, scratch, modelView,
                sampleMinX, sampleMinY, sampleMaxZ,
                shellMin(sampleMinX), shellMin(sampleMinY), shellMax(sampleMaxZ),
                packedLight);
        int c101 = sampleModelCorner(level, camera, scratch, modelView,
                sampleMaxX, sampleMinY, sampleMaxZ,
                shellMax(sampleMaxX), shellMin(sampleMinY), shellMax(sampleMaxZ),
                packedLight);
        int c011 = sampleModelCorner(level, camera, scratch, modelView,
                sampleMinX, sampleMaxY, sampleMaxZ,
                shellMin(sampleMinX), shellMax(sampleMaxY), shellMax(sampleMaxZ),
                packedLight);
        int c111 = sampleModelCorner(level, camera, scratch, modelView,
                sampleMaxX, sampleMaxY, sampleMaxZ,
                shellMax(sampleMaxX), shellMax(sampleMaxY), shellMax(sampleMaxZ),
                packedLight);
        int resolved = brightest(packedLight, c000, c100, c010, c110, c001, c101, c011, c111);
        if (immediate) {
            return scratch.immediateProbe.set(resolved, c000, c100, c010, c110, c001, c101, c011, c111);
        }
        return new LightProbe(resolved, c000, c100, c010, c110, c001, c101, c011, c111, true);
    }

    public static SlicedLightProbe sampleModelViewSlicedLight(Matrix4f modelView, long partIdentityHash,
            float minX, float minY, float minZ, float maxX, float maxY, float maxZ, int packedLight) {
        if (packedLight == LightTexture.FULL_BRIGHT || modelView == null || !areFinite(minX, minY, minZ, maxX, maxY, maxZ)) {
            return SlicedLightProbe.uniform(packedLight);
        }
        Minecraft minecraft = Minecraft.getInstance();
        Level level = minecraft.level;
        if (level == null || minecraft.gameRenderer == null) {
            return SlicedLightProbe.from(currentInstanceLightProbe(packedLight));
        }
        ModelLightScratch scratch = MODEL_LIGHT_SCRATCH.get();
        ModelViewSamplingContext context = MODEL_VIEW_SAMPLING_CONTEXT.get();
        if (context != null && context.level() == level) {
            scratch.localPose.set(context.inverseBaseModelView()).mul(modelView);
            return sampleAnchoredSlicedLocalPoseLight(context.level(), context.blockPos(), scratch, partIdentityHash,
                    minX, minY, minZ, maxX, maxY, maxZ, packedLight);
        }
        ModelViewSamplingAnchor anchor = CURRENT_MODEL_VIEW_ANCHOR.get();
        if (anchor != null && anchor.level() == level && anchor.resolvedLight() == packedLight) {
            Level anchorLevel = anchor.level();
            BlockPos blockPos = anchor.blockPos();
            Vec3 camera = minecraft.gameRenderer.getMainCamera().getPosition();
            scratch.inverseViewRotation.identity().set(RenderSystem.getInverseViewRotationMatrix());
            scratch.localPose.set(scratch.inverseViewRotation).mul(modelView);
            scratch.localPose.m30(scratch.localPose.m30() - (float) (blockPos.getX() - camera.x));
            scratch.localPose.m31(scratch.localPose.m31() - (float) (blockPos.getY() - camera.y));
            scratch.localPose.m32(scratch.localPose.m32() - (float) (blockPos.getZ() - camera.z));
            if (!isPlausibleAutoAnchorLocalPose(scratch.localPose)) {
                return SlicedLightProbe.from(currentInstanceLightProbe(packedLight));
            }
            return sampleAnchoredSlicedLocalPoseLight(anchorLevel, blockPos, scratch, partIdentityHash,
                    minX, minY, minZ, maxX, maxY, maxZ, packedLight);
        }
        Vec3 camera = minecraft.gameRenderer.getMainCamera().getPosition();
        scratch.inverseViewRotation.identity().set(RenderSystem.getInverseViewRotationMatrix());
        return sampleCameraSlicedModelViewLight(level, camera, scratch, modelView,
                minX, minY, minZ, maxX, maxY, maxZ, packedLight);
    }

    public static ModelViewSamplingScope pushModelViewSampling(BlockEntity blockEntity, Matrix4f baseModelView) {
        ModelViewSamplingContext previous = MODEL_VIEW_SAMPLING_CONTEXT.get();
        Level level = blockEntity.getLevel();
        ModelViewSamplingContext current = null;
        if (level != null && baseModelView != null) {
            current = acquireModelViewSamplingContext();
            current.set(level, blockEntity.getBlockPos(), baseModelView);
            MODEL_VIEW_SAMPLING_CONTEXT.set(current);
        }
        return new ModelViewSamplingScope(previous, current);
    }

    private static ModelViewSamplingContext acquireModelViewSamplingContext() {
        ModelViewSamplingContext context = MODEL_VIEW_CONTEXT_POOL.get().pollFirst();
        return context == null ? new ModelViewSamplingContext() : context;
    }

    private static void releaseModelViewSamplingContext(ModelViewSamplingContext context) {
        if (context == null) {
            return;
        }
        ArrayDeque<ModelViewSamplingContext> pool = MODEL_VIEW_CONTEXT_POOL.get();
        context.clear();
        if (pool.size() < MODEL_VIEW_CONTEXT_POOL_LIMIT) {
            pool.addFirst(context);
        }
    }

    private static LightProbe sampleAnchoredModelViewLight(ModelViewSamplingContext context,
            ModelLightScratch scratch, Matrix4f modelView, long partIdentityHash, float minX, float minY, float minZ,
            float maxX, float maxY, float maxZ, int packedLight) {
        scratch.localPose.set(context.inverseBaseModelView()).mul(modelView);
        return sampleAnchoredLocalPoseLight(context.level(), context.blockPos(), scratch, partIdentityHash,
                minX, minY, minZ, maxX, maxY, maxZ, packedLight);
    }

    private static LightProbe sampleBlockAnchoredModelViewLight(Level anchorLevel, BlockPos blockPos,
            ModelLightScratch scratch, Matrix4f modelView, long partIdentityHash, float minX, float minY, float minZ,
            float maxX, float maxY, float maxZ, int packedLight) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gameRenderer == null) {
            return currentInstanceLightProbe(packedLight);
        }
        Vec3 camera = minecraft.gameRenderer.getMainCamera().getPosition();
        scratch.inverseViewRotation.identity().set(RenderSystem.getInverseViewRotationMatrix());
        scratch.localPose.set(scratch.inverseViewRotation).mul(modelView);
        scratch.localPose.m30(scratch.localPose.m30() - (float) (blockPos.getX() - camera.x));
        scratch.localPose.m31(scratch.localPose.m31() - (float) (blockPos.getY() - camera.y));
        scratch.localPose.m32(scratch.localPose.m32() - (float) (blockPos.getZ() - camera.z));
        if (!isPlausibleAutoAnchorLocalPose(scratch.localPose)) {
            return currentInstanceLightProbe(packedLight);
        }
        return sampleAnchoredLocalPoseLight(anchorLevel, blockPos, scratch, partIdentityHash,
                minX, minY, minZ, maxX, maxY, maxZ, packedLight);
    }

    private static boolean isPlausibleAutoAnchorLocalPose(Matrix4f localPose) {
        double tx = localPose.m30();
        double ty = localPose.m31();
        double tz = localPose.m32();
        return Double.isFinite(tx) && Double.isFinite(ty) && Double.isFinite(tz)
                && tx * tx + ty * ty + tz * tz <= MAX_AUTO_ANCHOR_LOCAL_TRANSLATION_SQ;
    }

    private static LightProbe sampleAnchoredLocalPoseLight(Level level, BlockPos blockPos,
            ModelLightScratch scratch, long partIdentityHash, float minX, float minY, float minZ,
            float maxX, float maxY, float maxZ, int packedLight) {
        long cacheKey = 0L;
        CachedLightProbe cached = null;
        if (partIdentityHash != 0L) {
            recordAnchoredProbeQuery();
            cacheKey = anchoredProbeCacheKey(blockPos, partIdentityHash, packedLight, scratch.localPose);
            cached = ANCHORED_PROBE_CACHE.get(cacheKey);
            if (cached != null && cached.frame() == frameGeneration) {
                recordAnchoredProbeHit();
                return cached.probe();
            }
        }

        scratch.anchoredSamples = cached == null ? null : cached.sampleSequence();
        if (scratch.anchoredSamples != null) {
            scratch.anchoredSamples.reset();
        }
        try {
            float insetX = boundedInset(minX, maxX);
            float insetY = boundedInset(minY, maxY);
            float insetZ = boundedInset(minZ, maxZ);
            float sampleMinX = minX + insetX;
            float sampleMinY = minY + insetY;
            float sampleMinZ = minZ + insetZ;
            float sampleMaxX = maxX - insetX;
            float sampleMaxY = maxY - insetY;
            float sampleMaxZ = maxZ - insetZ;

            int c000 = sampleAnchoredModelCorner(level, blockPos, scratch,
                    sampleMinX, sampleMinY, sampleMinZ,
                    shellMin(sampleMinX), shellMin(sampleMinY), shellMin(sampleMinZ), packedLight);
            int c100 = sampleAnchoredModelCorner(level, blockPos, scratch,
                    sampleMaxX, sampleMinY, sampleMinZ,
                    shellMax(sampleMaxX), shellMin(sampleMinY), shellMin(sampleMinZ), packedLight);
            int c010 = sampleAnchoredModelCorner(level, blockPos, scratch,
                    sampleMinX, sampleMaxY, sampleMinZ,
                    shellMin(sampleMinX), shellMax(sampleMaxY), shellMin(sampleMinZ), packedLight);
            int c110 = sampleAnchoredModelCorner(level, blockPos, scratch,
                    sampleMaxX, sampleMaxY, sampleMinZ,
                    shellMax(sampleMaxX), shellMax(sampleMaxY), shellMin(sampleMinZ), packedLight);
            int c001 = sampleAnchoredModelCorner(level, blockPos, scratch,
                    sampleMinX, sampleMinY, sampleMaxZ,
                    shellMin(sampleMinX), shellMin(sampleMinY), shellMax(sampleMaxZ), packedLight);
            int c101 = sampleAnchoredModelCorner(level, blockPos, scratch,
                    sampleMaxX, sampleMinY, sampleMaxZ,
                    shellMax(sampleMaxX), shellMin(sampleMinY), shellMax(sampleMaxZ), packedLight);
            int c011 = sampleAnchoredModelCorner(level, blockPos, scratch,
                    sampleMinX, sampleMaxY, sampleMaxZ,
                    shellMin(sampleMinX), shellMax(sampleMaxY), shellMax(sampleMaxZ), packedLight);
            int c111 = sampleAnchoredModelCorner(level, blockPos, scratch,
                    sampleMaxX, sampleMaxY, sampleMaxZ,
                    shellMax(sampleMaxX), shellMax(sampleMaxY), shellMax(sampleMaxZ), packedLight);
            int resolved = brightest(packedLight, c000, c100, c010, c110, c001, c101, c011, c111);
            if (cacheKey != 0L) {
                if (cached == null) {
                    cached = new CachedLightProbe();
                    ANCHORED_PROBE_CACHE.put(cacheKey, cached);
                }
                LightProbe probe = cached.update(resolved, c000, c100, c010, c110,
                        c001, c101, c011, c111, frameGeneration);
                recordAnchoredProbeMiss();
                return probe;
            }
            return new LightProbe(resolved, c000, c100, c010, c110, c001, c101, c011, c111, true);
        } finally {
            scratch.anchoredSamples = null;
        }
    }

    private static SlicedLightProbe sampleAnchoredSlicedLocalPoseLight(Level level, BlockPos blockPos,
            ModelLightScratch scratch, long partIdentityHash, float minX, float minY, float minZ,
            float maxX, float maxY, float maxZ, int packedLight) {
        long cacheKey = 0L;
        CachedSlicedLightProbe cached = null;
        if (partIdentityHash != 0L) {
            recordSlicedProbeQuery();
            cacheKey = anchoredProbeCacheKey(blockPos, partIdentityHash ^ 0x2F4C7A9E3779B97FL,
                    packedLight, scratch.localPose);
            cached = SLICED_ANCHORED_PROBE_CACHE.get(cacheKey);
            if (cached != null && cached.frame() == frameGeneration) {
                recordSlicedProbeHit();
                return cached.probe();
            }
        }

        scratch.anchoredSamples = cached == null ? null : cached.sampleSequence();
        if (scratch.anchoredSamples != null) {
            scratch.anchoredSamples.reset();
        }
        try {
            float insetX = boundedInset(minX, maxX);
            float insetY = boundedInset(minY, maxY);
            float insetZ = boundedInset(minZ, maxZ);
            float sampleMinX = minX + insetX;
            float sampleMinY = minY + insetY;
            float sampleMinZ = minZ + insetZ;
            float sampleMaxX = maxX - insetX;
            float sampleMaxY = maxY - insetY;
            float sampleMaxZ = maxZ - insetZ;

            int[] probes = scratch.slicedProbes;
            int index = 0;
            for (int slice = 0; slice < 4; slice++) {
                float y = lerp(slice / 3.0F, sampleMinY, sampleMaxY);
                float shellY = shellYForSlice(slice, y, sampleMinY, sampleMaxY);
                probes[index++] = sampleAnchoredModelShellXZ(level, blockPos, scratch,
                        sampleMinX, y, sampleMinZ, shellMin(sampleMinX), shellY, shellMin(sampleMinZ), packedLight);
                probes[index++] = sampleAnchoredModelShellXZ(level, blockPos, scratch,
                        sampleMaxX, y, sampleMinZ, shellMax(sampleMaxX), shellY, shellMin(sampleMinZ), packedLight);
                probes[index++] = sampleAnchoredModelShellXZ(level, blockPos, scratch,
                        sampleMinX, y, sampleMaxZ, shellMin(sampleMinX), shellY, shellMax(sampleMaxZ), packedLight);
                probes[index++] = sampleAnchoredModelShellXZ(level, blockPos, scratch,
                        sampleMaxX, y, sampleMaxZ, shellMax(sampleMaxX), shellY, shellMax(sampleMaxZ), packedLight);
            }
            int resolved = brightest(packedLight, probes);
            if (cacheKey != 0L) {
                if (cached == null) {
                    cached = new CachedSlicedLightProbe();
                    SLICED_ANCHORED_PROBE_CACHE.put(cacheKey, cached);
                }
                SlicedLightProbe probe = cached.update(resolved, probes, frameGeneration);
                recordSlicedProbeMiss();
                return probe;
            }
            return SlicedLightProbe.trusted(resolved, probes);
        } finally {
            scratch.anchoredSamples = null;
        }
    }

    private static void pruneProbeCaches() {
        long frame = frameGeneration;
        int before = ANCHORED_PROBE_CACHE.size() + SLICED_ANCHORED_PROBE_CACHE.size();
        var anchoredEntries = ANCHORED_PROBE_CACHE.long2ObjectEntrySet().fastIterator();
        while (anchoredEntries.hasNext()) {
            CachedLightProbe entry = anchoredEntries.next().getValue();
            if (frame - entry.frame() > PROBE_CACHE_STALE_AFTER_FRAMES) {
                if (entry.samples != null) {
                    sampleSequenceCount--;
                }
                anchoredEntries.remove();
            }
        }
        var slicedEntries = SLICED_ANCHORED_PROBE_CACHE.long2ObjectEntrySet().fastIterator();
        while (slicedEntries.hasNext()) {
            CachedSlicedLightProbe entry = slicedEntries.next().getValue();
            if (frame - entry.frame() > PROBE_CACHE_STALE_AFTER_FRAMES) {
                if (entry.samples != null) {
                    sampleSequenceCount--;
                }
                slicedEntries.remove();
            }
        }
        int removed = before - ANCHORED_PROBE_CACHE.size() - SLICED_ANCHORED_PROBE_CACHE.size();
        recordProbeCachePrune(removed);
    }

    private static void recordAnchoredProbeQuery() {
        anchoredProbeQueries++;
        currentFrameAnchoredProbeQueries++;
    }

    private static void recordAnchoredProbeHit() {
        anchoredProbeHits++;
        currentFrameAnchoredProbeHits++;
    }

    private static void recordAnchoredProbeMiss() {
        anchoredProbeMisses++;
        currentFrameAnchoredProbeMisses++;
    }

    private static void recordSlicedProbeQuery() {
        slicedProbeQueries++;
        currentFrameSlicedProbeQueries++;
    }

    private static void recordSlicedProbeHit() {
        slicedProbeHits++;
        currentFrameSlicedProbeHits++;
    }

    private static void recordSlicedProbeMiss() {
        slicedProbeMisses++;
        currentFrameSlicedProbeMisses++;
    }

    private static void recordProbeCachePrune(int removed) {
        probeCachePruneRuns++;
        currentFrameProbeCachePruneRuns++;
        if (removed > 0) {
            probeCachePrunedEntries += removed;
            currentFrameProbeCachePrunedEntries += removed;
        }
    }

    public static ProbeCacheSnapshot probeCacheSnapshot() {
        return new ProbeCacheSnapshot(
                frameGeneration,
                ANCHORED_PROBE_CACHE.size(),
                SLICED_ANCHORED_PROBE_CACHE.size(),
                anchoredProbeQueries,
                anchoredProbeHits,
                anchoredProbeMisses,
                slicedProbeQueries,
                slicedProbeHits,
                slicedProbeMisses,
                probeCachePruneRuns,
                probeCachePrunedEntries,
                currentFrameAnchoredProbeQueries,
                currentFrameAnchoredProbeHits,
                currentFrameAnchoredProbeMisses,
                currentFrameSlicedProbeQueries,
                currentFrameSlicedProbeHits,
                currentFrameSlicedProbeMisses,
                currentFrameProbeCachePruneRuns,
                currentFrameProbeCachePrunedEntries,
                lastFrameAnchoredProbeQueries,
                lastFrameAnchoredProbeHits,
                lastFrameAnchoredProbeMisses,
                lastFrameSlicedProbeQueries,
                lastFrameSlicedProbeHits,
                lastFrameSlicedProbeMisses,
                lastFrameProbeCachePruneRuns,
                lastFrameProbeCachePrunedEntries);
    }

    private static SlicedLightProbe sampleCameraSlicedModelViewLight(Level level, Vec3 camera,
            ModelLightScratch scratch, Matrix4f modelView, float minX, float minY, float minZ,
            float maxX, float maxY, float maxZ, int packedLight) {
        float insetX = boundedInset(minX, maxX);
        float insetY = boundedInset(minY, maxY);
        float insetZ = boundedInset(minZ, maxZ);
        float sampleMinX = minX + insetX;
        float sampleMinY = minY + insetY;
        float sampleMinZ = minZ + insetZ;
        float sampleMaxX = maxX - insetX;
        float sampleMaxY = maxY - insetY;
        float sampleMaxZ = maxZ - insetZ;

        int[] probes = scratch.slicedProbes;
        int index = 0;
        for (int slice = 0; slice < 4; slice++) {
            float y = lerp(slice / 3.0F, sampleMinY, sampleMaxY);
            float shellY = shellYForSlice(slice, y, sampleMinY, sampleMaxY);
            probes[index++] = sampleModelShellXZ(level, camera, scratch, modelView,
                    sampleMinX, y, sampleMinZ, shellMin(sampleMinX), shellY, shellMin(sampleMinZ), packedLight);
            probes[index++] = sampleModelShellXZ(level, camera, scratch, modelView,
                    sampleMaxX, y, sampleMinZ, shellMax(sampleMaxX), shellY, shellMin(sampleMinZ), packedLight);
            probes[index++] = sampleModelShellXZ(level, camera, scratch, modelView,
                    sampleMinX, y, sampleMaxZ, shellMin(sampleMinX), shellY, shellMax(sampleMaxZ), packedLight);
            probes[index++] = sampleModelShellXZ(level, camera, scratch, modelView,
                    sampleMaxX, y, sampleMaxZ, shellMax(sampleMaxX), shellY, shellMax(sampleMaxZ), packedLight);
        }
        return SlicedLightProbe.trusted(brightest(packedLight, probes), probes);
    }

    private static long anchoredProbeCacheKey(BlockPos blockPos, long partIdentityHash, int packedLight,
            Matrix4f localPose) {
        long key = mix64(blockPos.asLong());
        key ^= mix64(partIdentityHash);
        key ^= mix64(packedLight & 0xFFFFFFFFL);
        key ^= matrixPoseHash(localPose);
        return key == 0L ? 1L : key;
    }

    private static long matrixPoseHash(Matrix4f matrix) {
        long hash = 0x9E3779B97F4A7C15L;
        hash = mixMatrixFloat(hash, matrix.m00());
        hash = mixMatrixFloat(hash, matrix.m01());
        hash = mixMatrixFloat(hash, matrix.m02());
        hash = mixMatrixFloat(hash, matrix.m03());
        hash = mixMatrixFloat(hash, matrix.m10());
        hash = mixMatrixFloat(hash, matrix.m11());
        hash = mixMatrixFloat(hash, matrix.m12());
        hash = mixMatrixFloat(hash, matrix.m13());
        hash = mixMatrixFloat(hash, matrix.m20());
        hash = mixMatrixFloat(hash, matrix.m21());
        hash = mixMatrixFloat(hash, matrix.m22());
        hash = mixMatrixFloat(hash, matrix.m23());
        hash = mixMatrixFloat(hash, matrix.m30());
        hash = mixMatrixFloat(hash, matrix.m31());
        hash = mixMatrixFloat(hash, matrix.m32());
        hash = mixMatrixFloat(hash, matrix.m33());
        return hash;
    }

    private static long mixMatrixFloat(long hash, float value) {
        return mix64(hash ^ (Float.floatToIntBits(value) & 0xFFFFFFFFL));
    }

    private static long mix64(long value) {
        value ^= value >>> 33;
        value *= 0xff51afd7ed558ccdL;
        value ^= value >>> 33;
        value *= 0xc4ceb9fe1a85ec53L;
        value ^= value >>> 33;
        return value;
    }

    public static int lightCornerDetailDistanceBlocksForDiagnostics() {
        // -1 means lighting has no separate distance cutoff. Model visibility
        // still follows the shared 512-block culling contract.
        return -1;
    }

    private static double insideMax(double max) {
        return Math.nextAfter(max, Double.NEGATIVE_INFINITY) - INSIDE_EPSILON;
    }

    private static float boundedInset(float min, float max) {
        return Math.min(MODEL_SAMPLE_INSET, Math.max(0.0F, (max - min) * 0.5F));
    }

    private static float shellMin(float value) {
        return value - MODEL_SAMPLE_SHELL;
    }

    private static float shellMax(float value) {
        return value + MODEL_SAMPLE_SHELL;
    }

    private static float shellYForSlice(int slice, float y, float minY, float maxY) {
        if (Math.abs(maxY - minY) <= MODEL_SAMPLE_INSET * 2.0F) {
            return shellMax(y);
        }
        if (slice == 0) {
            return shellMin(y);
        }
        if (slice == 3) {
            return shellMax(y);
        }
        return y;
    }

    private static int sampleModelCorner(Level level, Vec3 camera, ModelLightScratch scratch, Matrix4f modelView,
            float innerX, float innerY, float innerZ, float shellX, float shellY, float shellZ,
            int packedLightFallback) {
        int shellLight = sampleModelCornerAt(level, camera, scratch, modelView, shellX, shellY, shellZ,
                packedLightFallback);
        int innerLight = sampleModelCornerAt(level, camera, scratch, modelView, innerX, innerY, innerZ,
                packedLightFallback);
        return brightest(packedLightFallback, shellLight, innerLight);
    }

    private static int sampleModelCornerAt(Level level, Vec3 camera, ModelLightScratch scratch, Matrix4f modelView,
            float x, float y, float z, int packedLightFallback) {
        Vector3f corner = scratch.corner.set(x, y, z);
        modelView.transformPosition(corner);
        scratch.inverseViewRotation.transformPosition(corner);
        return LegacyLightSampleCache.sampleNonSolid(level,
                camera.x + corner.x(), camera.y + corner.y(), camera.z + corner.z(), packedLightFallback);
    }

    private static int sampleAnchoredModelCorner(Level level, BlockPos anchor, ModelLightScratch scratch,
            float innerX, float innerY, float innerZ, float shellX, float shellY, float shellZ,
            int packedLightFallback) {
        int shellLight = sampleAnchoredModelCornerAt(level, anchor, scratch, shellX, shellY, shellZ,
                packedLightFallback);
        int innerLight = sampleAnchoredModelCornerAt(level, anchor, scratch, innerX, innerY, innerZ,
                packedLightFallback);
        return brightest(packedLightFallback, shellLight, innerLight);
    }

    private static int sampleAnchoredModelCornerAt(Level level, BlockPos anchor, ModelLightScratch scratch,
            float x, float y, float z, int packedLightFallback) {
        Vector3f corner = scratch.corner.set(x, y, z);
        scratch.localPose.transformPosition(corner);
        return LegacyLightSampleCache.sampleNonSolid(level,
                anchor.getX() + corner.x(), anchor.getY() + corner.y(), anchor.getZ() + corner.z(),
                packedLightFallback, scratch.anchoredSamples);
    }

    private static int sampleModelShellXZ(Level level, Vec3 camera, ModelLightScratch scratch, Matrix4f modelView,
            float innerX, float y, float innerZ, float shellX, float shellY, float shellZ,
            int packedLightFallback) {
        int shellLight = sampleModelCornerAt(level, camera, scratch, modelView, shellX, y, shellZ,
                packedLightFallback);
        int verticalShellLight = sampleModelCornerAt(level, camera, scratch, modelView, shellX, shellY, shellZ,
                packedLightFallback);
        int innerLight = sampleModelCornerAt(level, camera, scratch, modelView, innerX, y, innerZ,
                packedLightFallback);
        return brightest(packedLightFallback, shellLight, verticalShellLight, innerLight);
    }

    private static int sampleAnchoredModelShellXZ(Level level, BlockPos anchor, ModelLightScratch scratch,
            float innerX, float y, float innerZ, float shellX, float shellY, float shellZ,
            int packedLightFallback) {
        int shellLight = sampleAnchoredModelCornerAt(level, anchor, scratch, shellX, y, shellZ,
                packedLightFallback);
        int verticalShellLight = sampleAnchoredModelCornerAt(level, anchor, scratch, shellX, shellY, shellZ,
                packedLightFallback);
        int innerLight = sampleAnchoredModelCornerAt(level, anchor, scratch, innerX, y, innerZ,
                packedLightFallback);
        return brightest(packedLightFallback, shellLight, verticalShellLight, innerLight);
    }

    private static LightProbe sampleBoundsProbe(Level level, AABB bounds, int packedLight, boolean interpolationSafe) {
        return sampleBoundsProbe(level, bounds.minX, bounds.minY, bounds.minZ,
                bounds.maxX, bounds.maxY, bounds.maxZ, packedLight, interpolationSafe);
    }

    private static LightProbe sampleBoundsProbe(Level level, double minX, double minY, double minZ,
            double boundMaxX, double boundMaxY, double boundMaxZ, int packedLight, boolean interpolationSafe) {
        double maxX = insideMax(boundMaxX);
        double maxY = insideMax(boundMaxY);
        double maxZ = insideMax(boundMaxZ);
        return boundsProbe(
                packedLight,
                LegacyLightSampleCache.sample(level, minX, minY, minZ),
                LegacyLightSampleCache.sample(level, maxX, minY, minZ),
                LegacyLightSampleCache.sample(level, minX, maxY, minZ),
                LegacyLightSampleCache.sample(level, maxX, maxY, minZ),
                LegacyLightSampleCache.sample(level, minX, minY, maxZ),
                LegacyLightSampleCache.sample(level, maxX, minY, maxZ),
                LegacyLightSampleCache.sample(level, minX, maxY, maxZ),
                LegacyLightSampleCache.sample(level, maxX, maxY, maxZ),
                interpolationSafe);
    }

    private static LightProbe boundsProbe(int packedLight, int c000, int c100, int c010, int c110,
            int c001, int c101, int c011, int c111, boolean interpolationSafe) {
        // All eight samples have already run; only equal immutable values share storage.
        if ((packedLight & ~LightTexture.FULL_BRIGHT) == 0
                && packedLight == c000 && packedLight == c100 && packedLight == c010 && packedLight == c110
                && packedLight == c001 && packedLight == c101 && packedLight == c011 && packedLight == c111) {
            int index = uniformLightCacheIndex(packedLight);
            if (index >= 0 && index < INTERPOLATED_UNIFORM_LIGHT_PROBE_CACHE.length) {
                if (!interpolationSafe) {
                    return cachedUniformLightProbe(packedLight);
                }
                LightProbe cached = INTERPOLATED_UNIFORM_LIGHT_PROBE_CACHE[index];
                if (cached == null) {
                    cached = new LightProbe(packedLight, c000, c100, c010, c110,
                            c001, c101, c011, c111, true);
                    INTERPOLATED_UNIFORM_LIGHT_PROBE_CACHE[index] = cached;
                }
                return cached;
            }
        }
        return new LightProbe(packedLight, c000, c100, c010, c110, c001, c101, c011, c111, interpolationSafe);
    }

    private static void publishUniformProbe(int packedLight) {
        publishProbe(LightProbe.uniform(packedLight));
    }

    private static void publishProbe(LightProbe probe) {
        CURRENT_INSTANCE_LIGHT_PROBE.set(probe);
        clearModelViewAnchor();
    }

    private static void publishProbe(BlockEntity blockEntity, LightProbe probe) {
        CURRENT_INSTANCE_LIGHT_PROBE.set(probe);
        Level level = blockEntity.getLevel();
        if (level == null) {
            clearModelViewAnchor();
        } else {
            BlockPos blockPos = blockEntity.getBlockPos();
            int resolvedLight = probe.resolvedLight();
            ModelViewSamplingAnchor anchor = MODEL_LIGHT_SCRATCH.get().anchor;
            anchor.set(level, blockPos, resolvedLight);
            CURRENT_MODEL_VIEW_ANCHOR.set(anchor);
        }
    }

    private static boolean isFinite(AABB bounds) {
        return Double.isFinite(bounds.minX) && Double.isFinite(bounds.minY) && Double.isFinite(bounds.minZ)
                && Double.isFinite(bounds.maxX) && Double.isFinite(bounds.maxY) && Double.isFinite(bounds.maxZ);
    }

    private static boolean areFinite(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
        return Float.isFinite(minX) && Float.isFinite(minY) && Float.isFinite(minZ)
                && Float.isFinite(maxX) && Float.isFinite(maxY) && Float.isFinite(maxZ);
    }

    private static boolean isInterpolationSafe(AABB bounds) {
        return bounds.getXsize() <= MAX_INTERPOLATED_EXTENT
                && bounds.getYsize() <= MAX_INTERPOLATED_EXTENT
                && bounds.getZsize() <= MAX_INTERPOLATED_EXTENT;
    }

    private static int brightest(int first, int c0, int c1) {
        int block = Math.max(Math.max(LightTexture.block(first), LightTexture.block(c0)), LightTexture.block(c1));
        int sky = Math.max(Math.max(LightTexture.sky(first), LightTexture.sky(c0)), LightTexture.sky(c1));
        return LightTexture.pack(block, sky);
    }

    private static int brightest(int first, int c0, int c1, int c2) {
        int block = Math.max(Math.max(Math.max(LightTexture.block(first), LightTexture.block(c0)), LightTexture.block(c1)), LightTexture.block(c2));
        int sky = Math.max(Math.max(Math.max(LightTexture.sky(first), LightTexture.sky(c0)), LightTexture.sky(c1)), LightTexture.sky(c2));
        return LightTexture.pack(block, sky);
    }

    private static int brightest(int first, int c0, int c1, int c2, int c3,
            int c4, int c5, int c6, int c7) {
        int block = LightTexture.block(first);
        int sky = LightTexture.sky(first);
        block = Math.max(block, LightTexture.block(c0));
        sky = Math.max(sky, LightTexture.sky(c0));
        block = Math.max(block, LightTexture.block(c1));
        sky = Math.max(sky, LightTexture.sky(c1));
        block = Math.max(block, LightTexture.block(c2));
        sky = Math.max(sky, LightTexture.sky(c2));
        block = Math.max(block, LightTexture.block(c3));
        sky = Math.max(sky, LightTexture.sky(c3));
        block = Math.max(block, LightTexture.block(c4));
        sky = Math.max(sky, LightTexture.sky(c4));
        block = Math.max(block, LightTexture.block(c5));
        sky = Math.max(sky, LightTexture.sky(c5));
        block = Math.max(block, LightTexture.block(c6));
        sky = Math.max(sky, LightTexture.sky(c6));
        block = Math.max(block, LightTexture.block(c7));
        sky = Math.max(sky, LightTexture.sky(c7));
        return LightTexture.pack(block, sky);
    }

    private static int brightest(int first, int c0, int c1, int c2, int c3, int c4,
            int c5, int c6, int c7, int c8, int c9) {
        int block = LightTexture.block(first);
        int sky = LightTexture.sky(first);
        block = Math.max(block, LightTexture.block(c0));
        sky = Math.max(sky, LightTexture.sky(c0));
        block = Math.max(block, LightTexture.block(c1));
        sky = Math.max(sky, LightTexture.sky(c1));
        block = Math.max(block, LightTexture.block(c2));
        sky = Math.max(sky, LightTexture.sky(c2));
        block = Math.max(block, LightTexture.block(c3));
        sky = Math.max(sky, LightTexture.sky(c3));
        block = Math.max(block, LightTexture.block(c4));
        sky = Math.max(sky, LightTexture.sky(c4));
        block = Math.max(block, LightTexture.block(c5));
        sky = Math.max(sky, LightTexture.sky(c5));
        block = Math.max(block, LightTexture.block(c6));
        sky = Math.max(sky, LightTexture.sky(c6));
        block = Math.max(block, LightTexture.block(c7));
        sky = Math.max(sky, LightTexture.sky(c7));
        block = Math.max(block, LightTexture.block(c8));
        sky = Math.max(sky, LightTexture.sky(c8));
        block = Math.max(block, LightTexture.block(c9));
        sky = Math.max(sky, LightTexture.sky(c9));
        return LightTexture.pack(block, sky);
    }

    private static int brightest(int first, int c0, int c1, int c2, int c3, int c4,
            int c5, int c6, int c7, int c8, int c9, int c10, int c11, int c12) {
        int block = LightTexture.block(first);
        int sky = LightTexture.sky(first);
        block = Math.max(block, LightTexture.block(c0));
        sky = Math.max(sky, LightTexture.sky(c0));
        block = Math.max(block, LightTexture.block(c1));
        sky = Math.max(sky, LightTexture.sky(c1));
        block = Math.max(block, LightTexture.block(c2));
        sky = Math.max(sky, LightTexture.sky(c2));
        block = Math.max(block, LightTexture.block(c3));
        sky = Math.max(sky, LightTexture.sky(c3));
        block = Math.max(block, LightTexture.block(c4));
        sky = Math.max(sky, LightTexture.sky(c4));
        block = Math.max(block, LightTexture.block(c5));
        sky = Math.max(sky, LightTexture.sky(c5));
        block = Math.max(block, LightTexture.block(c6));
        sky = Math.max(sky, LightTexture.sky(c6));
        block = Math.max(block, LightTexture.block(c7));
        sky = Math.max(sky, LightTexture.sky(c7));
        block = Math.max(block, LightTexture.block(c8));
        sky = Math.max(sky, LightTexture.sky(c8));
        block = Math.max(block, LightTexture.block(c9));
        sky = Math.max(sky, LightTexture.sky(c9));
        block = Math.max(block, LightTexture.block(c10));
        sky = Math.max(sky, LightTexture.sky(c10));
        block = Math.max(block, LightTexture.block(c11));
        sky = Math.max(sky, LightTexture.sky(c11));
        block = Math.max(block, LightTexture.block(c12));
        sky = Math.max(sky, LightTexture.sky(c12));
        return LightTexture.pack(block, sky);
    }


    private static int brightest(int first, int... candidates) {
        int sky = LightTexture.sky(first);
        int block = LightTexture.block(first);
        for (int candidate : candidates) {
            sky = Math.max(sky, LightTexture.sky(candidate));
            block = Math.max(block, LightTexture.block(candidate));
        }
        return LightTexture.pack(block, sky);
    }

    private static int uniformLightCacheIndex(int packedLight) {
        int block = LightTexture.block(packedLight);
        int sky = LightTexture.sky(packedLight);
        return LightTexture.pack(block, sky) == packedLight ? block | sky << 4 : -1;
    }

    private static LightProbe cachedUniformLightProbe(int packedLight) {
        int index = uniformLightCacheIndex(packedLight);
        if (index < 0) {
            return new LightProbe(packedLight, packedLight, packedLight, packedLight, packedLight,
                    packedLight, packedLight, packedLight, packedLight, false);
        }
        LightProbe cached = UNIFORM_LIGHT_PROBE_CACHE[index];
        if (cached == null) {
            cached = new LightProbe(packedLight, packedLight, packedLight, packedLight, packedLight,
                    packedLight, packedLight, packedLight, packedLight, false);
            UNIFORM_LIGHT_PROBE_CACHE[index] = cached;
        }
        return cached;
    }

    private static SlicedLightProbe cachedUniformSlicedLightProbe(int packedLight) {
        int index = uniformLightCacheIndex(packedLight);
        if (index < 0) {
            return SlicedLightProbe.uniformValues(packedLight);
        }
        SlicedLightProbe cached = UNIFORM_SLICED_LIGHT_PROBE_CACHE[index];
        if (cached == null) {
            cached = SlicedLightProbe.uniformValues(packedLight);
            UNIFORM_SLICED_LIGHT_PROBE_CACHE[index] = cached;
        }
        return cached;
    }

    private static float lerp(float delta, float min, float max) {
        return min + (max - min) * delta;
    }

    private static void clearModelViewAnchor() {
        MODEL_LIGHT_SCRATCH.get().anchor.clear();
        CURRENT_MODEL_VIEW_ANCHOR.remove();
    }

    private LegacyRenderLighting() {
    }

    private static final class ModelLightScratch {
        private final ModelViewSamplingAnchor anchor = new ModelViewSamplingAnchor();
        private final Matrix4f inverseViewRotation = new Matrix4f();
        private final Matrix4f localPose = new Matrix4f();
        private final Vector3f corner = new Vector3f();
        private final int[] slicedProbes = new int[16];
        private final ImmediateLightProbe immediateProbe = new ImmediateLightProbe();
        private LegacyLightSampleCache.SampleSequence anchoredSamples;
    }

    private static final class ModelViewSamplingContext {
        private Level level;
        private BlockPos blockPos;
        private final Matrix4f inverseBaseModelView = new Matrix4f();

        private void set(Level level, BlockPos blockPos, Matrix4f baseModelView) {
            this.level = level;
            this.blockPos = blockPos;
            this.inverseBaseModelView.set(baseModelView).invert();
        }

        private void clear() {
            level = null;
            blockPos = null;
            inverseBaseModelView.identity();
        }

        private Level level() {
            return level;
        }

        private BlockPos blockPos() {
            return blockPos;
        }

        private Matrix4f inverseBaseModelView() {
            return inverseBaseModelView;
        }
    }

    /** Private thread-owned storage. Sampling captures values before any reentrant call. */
    private static final class ModelViewSamplingAnchor {
        private Level level;
        private BlockPos blockPos;
        private int resolvedLight;

        private void set(Level level, BlockPos blockPos, int resolvedLight) {
            this.level = level;
            this.blockPos = blockPos;
            this.resolvedLight = resolvedLight;
        }

        private void clear() {
            level = null;
            blockPos = null;
            resolvedLight = 0;
        }

        private Level level() { return level; }
        private BlockPos blockPos() { return blockPos; }
        private int resolvedLight() { return resolvedLight; }
    }

    private static final class CachedLightProbe {
        private LightProbe probe;
        private long frame;
        private LegacyLightSampleCache.SampleSequence samples;

        private LegacyLightSampleCache.SampleSequence sampleSequence() {
            if (samples == null && sampleSequenceCount < MAX_SAMPLE_SEQUENCES) {
                samples = new LegacyLightSampleCache.SampleSequence(16);
                sampleSequenceCount++;
            }
            return samples;
        }

        // All current-frame samples have already been computed. Reusing an
        // equal immutable value never turns an old sample into a frame hit.
        private LightProbe update(int resolved, int c000, int c100, int c010, int c110,
                int c001, int c101, int c011, int c111, long frame) {
            if (probe == null || !probe.interpolationSafe()
                    || probe.resolvedLight() != resolved
                    || probe.c000() != c000 || probe.c100() != c100
                    || probe.c010() != c010 || probe.c110() != c110
                    || probe.c001() != c001 || probe.c101() != c101
                    || probe.c011() != c011 || probe.c111() != c111) {
                probe = new LightProbe(resolved, c000, c100, c010, c110,
                        c001, c101, c011, c111, true);
            }
            this.frame = frame;
            return probe;
        }

        private LightProbe probe() {
            return probe;
        }

        private long frame() {
            return frame;
        }
    }

    private static final class CachedSlicedLightProbe {
        private SlicedLightProbe probe;
        private long frame;
        private LegacyLightSampleCache.SampleSequence samples;

        private LegacyLightSampleCache.SampleSequence sampleSequence() {
            if (samples == null && sampleSequenceCount < MAX_SAMPLE_SEQUENCES) {
                samples = new LegacyLightSampleCache.SampleSequence(48);
                sampleSequenceCount++;
            }
            return samples;
        }

        private SlicedLightProbe update(int resolved, int[] samples, long frame) {
            if (probe == null || probe.resolvedLight() != resolved
                    || probe.p0 != samples[0] || probe.p1 != samples[1]
                    || probe.p2 != samples[2] || probe.p3 != samples[3]
                    || probe.p4 != samples[4] || probe.p5 != samples[5]
                    || probe.p6 != samples[6] || probe.p7 != samples[7]
                    || probe.p8 != samples[8] || probe.p9 != samples[9]
                    || probe.p10 != samples[10] || probe.p11 != samples[11]
                    || probe.p12 != samples[12] || probe.p13 != samples[13]
                    || probe.p14 != samples[14] || probe.p15 != samples[15]) {
                probe = SlicedLightProbe.trusted(resolved, samples);
            }
            this.frame = frame;
            return probe;
        }

        private SlicedLightProbe probe() {
            return probe;
        }

        private long frame() {
            return frame;
        }
    }

    public record ProbeCacheSnapshot(
            long frameGeneration,
            int anchoredCachedProbes,
            int slicedCachedProbes,
            long anchoredProbeQueries,
            long anchoredProbeHits,
            long anchoredProbeMisses,
            long slicedProbeQueries,
            long slicedProbeHits,
            long slicedProbeMisses,
            long probeCachePruneRuns,
            long probeCachePrunedEntries,
            long currentFrameAnchoredProbeQueries,
            long currentFrameAnchoredProbeHits,
            long currentFrameAnchoredProbeMisses,
            long currentFrameSlicedProbeQueries,
            long currentFrameSlicedProbeHits,
            long currentFrameSlicedProbeMisses,
            long currentFrameProbeCachePruneRuns,
            long currentFrameProbeCachePrunedEntries,
            long lastFrameAnchoredProbeQueries,
            long lastFrameAnchoredProbeHits,
            long lastFrameAnchoredProbeMisses,
            long lastFrameSlicedProbeQueries,
            long lastFrameSlicedProbeHits,
            long lastFrameSlicedProbeMisses,
            long lastFrameProbeCachePruneRuns,
            long lastFrameProbeCachePrunedEntries) {
    }

    public static final class ModelViewSamplingScope implements AutoCloseable {
        private final ModelViewSamplingContext previous;
        private final ModelViewSamplingContext current;
        private boolean closed;

        private ModelViewSamplingScope(ModelViewSamplingContext previous, ModelViewSamplingContext current) {
            this.previous = previous;
            this.current = current;
        }

        @Override
        public void close() {
            if (closed) {
                return;
            }
            closed = true;
            if (previous == null) {
                MODEL_VIEW_SAMPLING_CONTEXT.remove();
            } else {
                MODEL_VIEW_SAMPLING_CONTEXT.set(previous);
            }
            releaseModelViewSamplingContext(current);
        }
    }

    /** Immutable packed-light values consumed directly by the shared instance stream. */
    public interface InstanceLightProbe {
        int probe(int index);
    }

    private static final class ImmediateLightProbe implements InstanceLightProbe {
        private int resolvedLight;
        private int c000, c100, c010, c110, c001, c101, c011, c111;

        private ImmediateLightProbe set(int resolvedLight, int c000, int c100, int c010, int c110,
                int c001, int c101, int c011, int c111) {
            this.resolvedLight = resolvedLight;
            this.c000 = c000;
            this.c100 = c100;
            this.c010 = c010;
            this.c110 = c110;
            this.c001 = c001;
            this.c101 = c101;
            this.c011 = c011;
            this.c111 = c111;
            return this;
        }

        @Override
        public int probe(int index) {
            if (index >= 4 && index < 12 && resolvedLight == c000 && c000 == c100
                    && c000 == c010 && c000 == c110 && c000 == c001 && c000 == c101
                    && c000 == c011 && c000 == c111) {
                return resolvedLight;
            }
            return switch (index) {
                case 0 -> c000;
                case 1 -> c100;
                case 2 -> c001;
                case 3 -> c101;
                case 4 -> SlicedLightProbe.blend(c000, c010, 1.0F / 3.0F);
                case 5 -> SlicedLightProbe.blend(c100, c110, 1.0F / 3.0F);
                case 6 -> SlicedLightProbe.blend(c001, c011, 1.0F / 3.0F);
                case 7 -> SlicedLightProbe.blend(c101, c111, 1.0F / 3.0F);
                case 8 -> SlicedLightProbe.blend(c000, c010, 2.0F / 3.0F);
                case 9 -> SlicedLightProbe.blend(c100, c110, 2.0F / 3.0F);
                case 10 -> SlicedLightProbe.blend(c001, c011, 2.0F / 3.0F);
                case 11 -> SlicedLightProbe.blend(c101, c111, 2.0F / 3.0F);
                case 12 -> c010;
                case 13 -> c110;
                case 14 -> c011;
                case 15 -> c111;
                default -> throw new IndexOutOfBoundsException(index);
            };
        }
    }

    public record LightProbe(int resolvedLight, int c000, int c100, int c010, int c110,
                             int c001, int c101, int c011, int c111, boolean interpolationSafe)
            implements InstanceLightProbe {
        public static LightProbe uniform(int packedLight) {
            return cachedUniformLightProbe(packedLight);
        }

        private LightProbe withResolvedLight(int packedLight) {
            if (resolvedLight == packedLight) {
                return this;
            }
            return new LightProbe(packedLight, c000, c100, c010, c110, c001, c101, c011, c111,
                    interpolationSafe);
        }

        private boolean isUniform() {
            return resolvedLight == c000
                    && c000 == c100
                    && c000 == c010
                    && c000 == c110
                    && c000 == c001
                    && c000 == c101
                    && c000 == c011
                    && c000 == c111;
        }

        @Override
        public int probe(int index) {
            if (index >= 4 && index < 12 && isUniform()) {
                return resolvedLight;
            }
            return switch (index) {
                case 0 -> c000;
                case 1 -> c100;
                case 2 -> c001;
                case 3 -> c101;
                case 4 -> SlicedLightProbe.blend(c000, c010, 1.0F / 3.0F);
                case 5 -> SlicedLightProbe.blend(c100, c110, 1.0F / 3.0F);
                case 6 -> SlicedLightProbe.blend(c001, c011, 1.0F / 3.0F);
                case 7 -> SlicedLightProbe.blend(c101, c111, 1.0F / 3.0F);
                case 8 -> SlicedLightProbe.blend(c000, c010, 2.0F / 3.0F);
                case 9 -> SlicedLightProbe.blend(c100, c110, 2.0F / 3.0F);
                case 10 -> SlicedLightProbe.blend(c001, c011, 2.0F / 3.0F);
                case 11 -> SlicedLightProbe.blend(c101, c111, 2.0F / 3.0F);
                case 12 -> c010;
                case 13 -> c110;
                case 14 -> c011;
                case 15 -> c111;
                default -> throw new IndexOutOfBoundsException(index);
            };
        }
    }

    public static final class SlicedLightProbe implements InstanceLightProbe {
        private final int resolvedLight;
        private final int p0;
        private final int p1;
        private final int p2;
        private final int p3;
        private final int p4;
        private final int p5;
        private final int p6;
        private final int p7;
        private final int p8;
        private final int p9;
        private final int p10;
        private final int p11;
        private final int p12;
        private final int p13;
        private final int p14;
        private final int p15;

        public SlicedLightProbe(int resolvedLight, int[] probes) {
            this(resolvedLight, probes, false);
        }

        private SlicedLightProbe(int resolvedLight, int[] probes, boolean trusted) {
            if (probes.length != 16) {
                throw new IllegalArgumentException("Sliced light probe requires exactly 16 packed light values");
            }
            this.resolvedLight = resolvedLight;
            this.p0 = probes[0];
            this.p1 = probes[1];
            this.p2 = probes[2];
            this.p3 = probes[3];
            this.p4 = probes[4];
            this.p5 = probes[5];
            this.p6 = probes[6];
            this.p7 = probes[7];
            this.p8 = probes[8];
            this.p9 = probes[9];
            this.p10 = probes[10];
            this.p11 = probes[11];
            this.p12 = probes[12];
            this.p13 = probes[13];
            this.p14 = probes[14];
            this.p15 = probes[15];
        }

        private SlicedLightProbe(int resolvedLight, int p0, int p1, int p2, int p3,
                int p4, int p5, int p6, int p7, int p8, int p9, int p10, int p11,
                int p12, int p13, int p14, int p15) {
            this.resolvedLight = resolvedLight;
            this.p0 = p0;
            this.p1 = p1;
            this.p2 = p2;
            this.p3 = p3;
            this.p4 = p4;
            this.p5 = p5;
            this.p6 = p6;
            this.p7 = p7;
            this.p8 = p8;
            this.p9 = p9;
            this.p10 = p10;
            this.p11 = p11;
            this.p12 = p12;
            this.p13 = p13;
            this.p14 = p14;
            this.p15 = p15;
        }

        private static SlicedLightProbe trusted(int resolvedLight, int[] probes) {
            return new SlicedLightProbe(resolvedLight, probes, true);
        }

        private static SlicedLightProbe uniformValues(int packedLight) {
            return new SlicedLightProbe(packedLight,
                    packedLight, packedLight, packedLight, packedLight,
                    packedLight, packedLight, packedLight, packedLight,
                    packedLight, packedLight, packedLight, packedLight,
                    packedLight, packedLight, packedLight, packedLight);
        }

        public int resolvedLight() {
            return resolvedLight;
        }

        public static SlicedLightProbe uniform(int packedLight) {
            return cachedUniformSlicedLightProbe(packedLight);
        }

        public static SlicedLightProbe from(LightProbe probe) {
            if (probe.isUniform()) {
                return uniform(probe.resolvedLight());
            }
            return new SlicedLightProbe(probe.resolvedLight(),
                    probe.c000(),
                    probe.c100(),
                    probe.c001(),
                    probe.c101(),
                    blend(probe.c000(), probe.c010(), 1.0F / 3.0F),
                    blend(probe.c100(), probe.c110(), 1.0F / 3.0F),
                    blend(probe.c001(), probe.c011(), 1.0F / 3.0F),
                    blend(probe.c101(), probe.c111(), 1.0F / 3.0F),
                    blend(probe.c000(), probe.c010(), 2.0F / 3.0F),
                    blend(probe.c100(), probe.c110(), 2.0F / 3.0F),
                    blend(probe.c001(), probe.c011(), 2.0F / 3.0F),
                    blend(probe.c101(), probe.c111(), 2.0F / 3.0F),
                    probe.c010(),
                    probe.c110(),
                    probe.c011(),
                    probe.c111());
        }

        public int probe(int index) {
            return switch (index) {
                case 0 -> p0;
                case 1 -> p1;
                case 2 -> p2;
                case 3 -> p3;
                case 4 -> p4;
                case 5 -> p5;
                case 6 -> p6;
                case 7 -> p7;
                case 8 -> p8;
                case 9 -> p9;
                case 10 -> p10;
                case 11 -> p11;
                case 12 -> p12;
                case 13 -> p13;
                case 14 -> p14;
                case 15 -> p15;
                default -> throw new IndexOutOfBoundsException(index);
            };
        }

        public int[] probes() {
            return new int[] {
                    p0, p1, p2, p3,
                    p4, p5, p6, p7,
                    p8, p9, p10, p11,
                    p12, p13, p14, p15
            };
        }

        private static int blend(int min, int max, float delta) {
            int block = Math.round(LightTexture.block(min) + (LightTexture.block(max) - LightTexture.block(min)) * delta);
            int sky = Math.round(LightTexture.sky(min) + (LightTexture.sky(max) - LightTexture.sky(min)) * delta);
            return LightTexture.pack(block, sky);
        }
    }
}
