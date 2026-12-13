package com.hbm.ntm.client.render.culling;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.blockentity.LegacyMachineRenderBounds;
import com.hbm.ntm.client.render.shader.HbmShaderCompatibilityDetector;
import com.hbm.ntm.client.render.shader.HbmIrisExtendedShaderAccess;
import com.hbm.ntm.client.render.HbmRenderFrameFlags;
import com.hbm.ntm.config.HbmClientConfig;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * Per-render-frame culling context shared by current CPU renderers and future GPU batching.
 */
public final class HbmRenderFrameCulling {
    private static final TagKey<Block> NON_OCCLUDING_BLOCKS = TagKey.create(Registries.BLOCK,
            new ResourceLocation(HbmNtm.MOD_ID, "non_occluding"));
    private static final double OCCLUSION_NEAR_DISTANCE_SQ = 16.0D;
    private static final double OCCLUSION_CAMERA_REUSE_MAX_DIST_SQ = 0.25D;
    private static final int OCCLUSION_TTL_TICKS = 20;
    private static final int OCCLUSION_MAX_RAY_STEPS = 100;
    private static final int OCCLUSION_MAX_PLANE_CELLS = 64;
    private static final int OCCLUSION_MAX_CACHE_ENTRIES = 16384;
    private static final int OCCLUSION_MAX_KEEP_MANHATTAN_BLOCKS = 192;
    private static final long OCCLUSION_STALE_FRAME_TTL = 600L;
    private static final long HOT_PART_AUTO_SAMPLE_MACHINE_SUBMISSIONS = 32L;
    private static final long HOT_PART_AUTO_SAMPLE_INTERVAL_FRAMES = 600L;
    private static final long HOT_PART_AUTO_SAMPLE_RETENTION_FRAMES = 600L;
    private static final double MODEL_FADE_ZONE_BLOCKS = 16.0D;
    private static final AtomicLong FRAME_GENERATION = new AtomicLong();
    private static final Map<Long, OcclusionCacheEntry> OCCLUSION_CACHE = new LinkedHashMap<>(1024, 0.75F, true);
    private static Map<BlockEntity, VisibilityCacheEntry> VISIBILITY_CACHE = new IdentityHashMap<>();
    private static final int MAX_RETAINED_VISIBILITY_ENTRIES = 16384;
    private static final BlockPos.MutableBlockPos RAYCAST_POS = new BlockPos.MutableBlockPos();
    private static volatile Frustum blockEntityFrustum;
    private static volatile Vec3 cameraPosition = Vec3.ZERO;
    private static volatile boolean projectionCaptured;
    private static volatile long geometryStamp;
    private static volatile FrameStats currentStats = new FrameStats(0L);
    private static volatile Snapshot lastSnapshot = Snapshot.empty();
    private static volatile String lastAutoHotPartSummary = "none";
    private static volatile long lastAutoHotPartSummaryFrame;
    private static final ThreadLocal<MachineRendererSubmissionScope> MACHINE_RENDERER_SCOPE = new ThreadLocal<>();

    private HbmRenderFrameCulling() {
    }

    public static void beginFrame(Minecraft minecraft, RenderLevelStageEvent event) {
        long frame = FRAME_GENERATION.incrementAndGet();
        currentStats = new FrameStats(frame);
        cameraPosition = event.getCamera() == null ? minecraft.gameRenderer.getMainCamera().getPosition() : event.getCamera().getPosition();
        blockEntityFrustum = event.getFrustum();
        Matrix4f projection = event.getProjectionMatrix();
        projectionCaptured = projection != null;
        LegacyMachineRenderBounds.beginBlockEntityPass();
        pruneVisibilityEntries(frame);
        pruneOcclusionCache(minecraft);
    }

    public static void endFrame() {
        LegacyMachineRenderBounds.endBlockEntityPass();
        FrameStats stats = currentStats;
        lastSnapshot = snapshotOf(stats);
        stats.publishObjInstancedHotPartSample();
    }

    public static void clear() {
        LegacyMachineRenderBounds.endBlockEntityPass();
        blockEntityFrustum = null;
        cameraPosition = Vec3.ZERO;
        projectionCaptured = false;
        currentStats = new FrameStats(FRAME_GENERATION.get());
        lastSnapshot = Snapshot.empty();
        lastAutoHotPartSummary = "none";
        lastAutoHotPartSummaryFrame = 0L;
        VISIBILITY_CACHE.clear();
        clearOcclusionCache();
    }

    public static boolean shouldRender(AABB bounds, double maxDistanceSq) {
        return shouldRender(bounds, maxDistanceSq, null, HbmShaderCompatibilityDetector.isRenderingShadowPass());
    }

    private static boolean shouldRender(AABB bounds, double maxDistanceSq, BlockPos origin, boolean shadowPass) {
        if (bounds == null) {
            return true;
        }
        FrameStats stats = currentStats;
        stats.visibilityQueries++;
        if (shadowPass) {
            stats.shadowPassBypassQueries++;
            stats.visibleQueries++;
            return true;
        }
        // Keep BER/OBJ cutoff semantics identical to entity model culling: the
        // 512-block boundary itself is outside the renderable range.
        // Match the dispatcher and model fade. A changing stem or cable must not move the distance origin.
        if (maxDistanceSq > 0.0D && (origin == null ? distanceToCenterSq(bounds, cameraPosition)
                : origin.distToCenterSqr(cameraPosition)) >= maxDistanceSq) {
            stats.distanceCulledQueries++;
            return false;
        }
        Frustum frustum = blockEntityFrustum;
        if (frustum == null) {
            stats.noFrustumQueries++;
            stats.visibleQueries++;
            return true;
        }
        if (!frustum.isVisible(bounds)) {
            stats.frustumCulledQueries++;
            return false;
        }
        stats.visibleQueries++;
        return true;
    }

    /** Inclusive offsets below the top. A custom frustum may have holes between the endpoints. */
    public record VisibleLayers(int first, int last, Frustum perLayer) {
        public boolean includes(BlockPos position) {
            return perLayer == null || perLayer.isVisible(new AABB(position));
        }
    }

    public static VisibleLayers visibleLayers(BlockPos top, int layers) {
        int bottom = layers - 1;
        Frustum frustum = blockEntityFrustum;
        if (bottom <= 0 || frustum == null || HbmShaderCompatibilityDetector.isRenderingShadowPass()) {
            return new VisibleLayers(0, bottom, null);
        }
        if (frustum.getClass() != Frustum.class || layers < 5) {
            return new VisibleLayers(0, bottom, frustum);
        }
        // Vanilla tests a convex set of planes. For fixed X/Z each plane bounds Y from one
        // side, so the accepted unit boxes form one interval. Search prefixes and suffixes,
        // never the midpoint alone (both ends of a tall column can be outside).
        int first = 0;
        if (!intersects(frustum, top, 0, 0)) {
            int low = 1;
            int high = bottom;
            while (low < high) {
                int mid = (low + high) >>> 1;
                if (intersects(frustum, top, 0, mid)) high = mid;
                else low = mid + 1;
            }
            first = low;
            if (!intersects(frustum, top, first, first)) {
                return new VisibleLayers(0, -1, null);
            }
        }
        int last = bottom;
        if (first < bottom && !intersects(frustum, top, bottom, bottom)) {
            int low = first;
            int high = bottom - 1;
            while (low < high) {
                int mid = (low + high + 1) >>> 1;
                if (intersects(frustum, top, mid, bottom)) low = mid;
                else high = mid - 1;
            }
            last = low;
        }
        return new VisibleLayers(first, last, null);
    }

    private static boolean intersects(Frustum frustum, BlockPos top, int first, int last) {
        return frustum.isVisible(new AABB(top.getX(), top.getY() - last, top.getZ(),
                top.getX() + 1, top.getY() - first + 1, top.getZ() + 1));
    }

    public static boolean shouldRender(BlockEntity blockEntity, AABB bounds, double maxDistanceSq) {
        // A shadow view may precede beginFrame. Never read or populate the main camera cache there.
        if (HbmShaderCompatibilityDetector.isRenderingShadowPass()) {
            return shouldRender(bounds, maxDistanceSq, null, true);
        }
        FrameStats stats = currentStats;
        long frame = stats.frameGeneration;
        VisibilityCacheEntry cached = null;
        if (blockEntity != null && bounds != null) {
            cached = VISIBILITY_CACHE.get(blockEntity);
            if (cached != null && cached.matches(frame, bounds, maxDistanceSq)) {
                stats.visibilityCacheHits++;
                return cached.visible;
            }
            stats.visibilityCacheMisses++;
        }
        boolean visible = shouldRender(bounds, maxDistanceSq, blockEntity == null ? null : blockEntity.getBlockPos(), false)
                && shouldRenderOcclusion(blockEntity, bounds);
        if (blockEntity != null && bounds != null) {
            if (cached == null) {
                cached = new VisibilityCacheEntry();
                VISIBILITY_CACHE.put(blockEntity, cached);
            }
            cached.update(frame, bounds, maxDistanceSq, visible);
        }
        return visible;
    }

    public static void recordMachineRendererSubmission(BlockEntity blockEntity, int approximateVertices) {
        recordMachineRendererSubmission(blockEntity, approximateVertices, MachineRenderRoute.UNKNOWN, 0);
    }

    public static void recordMachineRendererSubmission(BlockEntity blockEntity, int approximateVertices,
            MachineRenderRoute route, int partRuns) {
        FrameStats stats = currentStats;
        stats.machineRendererSubmissions++;
        if (approximateVertices > 0) {
            stats.machineRendererVertices += approximateVertices;
        }
        if (partRuns > 0) {
            stats.machineRendererPartRuns += partRuns;
        }
        switch (route == null ? MachineRenderRoute.UNKNOWN : route) {
            case DEFAULT_RENDER_ALL -> stats.machineRendererDefaultRenderAll++;
            case DEFAULT_PARTS -> stats.machineRendererDefaultParts++;
            case PROFILE_DIRECT -> stats.machineRendererProfileDirect++;
            case PROFILE_FALLBACK_RENDER_ALL, PROFILE_FALLBACK_PARTS ->
                    stats.machineRendererProfileFallback++;
            case UNKNOWN -> {
            }
        }
    }

    public static MachineRendererSubmissionScope pushMachineRendererSubmissionScope(BlockEntity blockEntity) {
        return pushMachineRendererSubmissionScope(blockEntity, Float.NaN);
    }

    public static MachineRendererSubmissionScope pushMachineRendererSubmissionScope(BlockEntity blockEntity,
            float modelFadeOverride) {
        MachineRendererSubmissionScope previous = MACHINE_RENDERER_SCOPE.get();
        MachineRendererSubmissionScope scope =
                new MachineRendererSubmissionScope(blockEntity, modelFadeOverride, previous);
        MACHINE_RENDERER_SCOPE.set(scope);
        return scope;
    }

    public static MachineRendererSubmissionScope pushAnimatedMachineRendererSubmissionScope(BlockEntity blockEntity) {
        if (blockEntity == null) {
            return pushMachineRendererSubmissionScope(null, 1.0F);
        }
        MachineRendererSubmissionScope current = MACHINE_RENDERER_SCOPE.get();
        HbmRenderFrameFlags.Snapshot flags = HbmRenderFrameFlags.current();
        if (current != null && current.blockEntity() == blockEntity
                && flags.modelUpdateDistanceBlocks() == flags.modelStaticRenderDistanceBlocks()) {
            return MachineRendererSubmissionScope.noop();
        }
        float fade = current != null && current.blockEntity() == blockEntity
                ? current.currentAnimatedModelFade()
                : HbmRenderFrameCulling.animatedModelFade(blockEntity.getBlockPos());
        return pushMachineRendererSubmissionScope(blockEntity, fade);
    }

    public static Runnable captureMachineRendererSubmissionScope(Runnable task) {
        if (task == null) {
            return null;
        }
        MachineRendererSubmissionScope captured = MACHINE_RENDERER_SCOPE.get();
        if (captured == null) {
            return task;
        }
        return () -> runWithMachineRendererSubmissionScope(captured, task);
    }

    public static MachineRendererSubmissionScope currentMachineRendererSubmissionScope() {
        return MACHINE_RENDERER_SCOPE.get();
    }

    public static void runWithMachineRendererSubmissionScope(MachineRendererSubmissionScope captured, Runnable task) {
        if (task == null) {
            return;
        }
        if (captured == null) {
            task.run();
            return;
        }
        MachineRendererSubmissionScope previous = MACHINE_RENDERER_SCOPE.get();
        MACHINE_RENDERER_SCOPE.set(captured);
        int previousIrisEntityId = HbmIrisExtendedShaderAccess.pushMissingMachineEntityId();
        try {
            task.run();
        } finally {
            HbmIrisExtendedShaderAccess.restoreMissingMachineEntityId(previousIrisEntityId);
            if (previous == null) {
                MACHINE_RENDERER_SCOPE.set(null);
            } else {
                MACHINE_RENDERER_SCOPE.set(previous);
            }
        }
    }

    public static void recordObjInstancedQueue(int instances, boolean newBatch) {
        recordObjInstancedQueue(instances, newBatch, false);
    }

    public static void recordObjInstancedQueue(int instances, boolean newBatch, boolean faded) {
        int safeInstances = Math.max(0, instances);
        FrameStats stats = currentStats;
        stats.objInstancedQueueRecords++;
        stats.objInstancedQueuedInstances += safeInstances;
        if (newBatch) {
            stats.objInstancedQueuedBatches++;
        }
        if (faded) {
            stats.objInstancedFadedRecords++;
            stats.objInstancedFadedInstances += safeInstances;
            if (newBatch) {
                stats.objInstancedFadedBatches++;
            }
        }
        MachineRendererSubmissionScope scope = MACHINE_RENDERER_SCOPE.get();
        if (scope != null) {
            stats.objInstancedCullingScopedRecords++;
            stats.objInstancedCullingScopedInstances += safeInstances;
            if (newBatch) {
                stats.objInstancedCullingScopedBatches++;
            }
        } else {
            stats.objInstancedUnscopedRecords++;
            stats.objInstancedUnscopedInstances += safeInstances;
            if (newBatch) {
                stats.objInstancedUnscopedBatches++;
            }
        }
    }

    public static void recordObjInstancedQueue(String key, int sourceVertices, int instances,
            boolean newBatch, boolean faded) {
        recordObjInstancedQueue(instances, newBatch, faded);
        int safeInstances = Math.max(0, instances);
        if (safeInstances <= 0 || key == null || key.isBlank()) {
            return;
        }
        currentStats.recordObjInstancedHotPart(key, sourceVertices, safeInstances, newBatch);
    }

    public static boolean shouldRecordObjInstancedHotParts() {
        FrameStats stats = currentStats;
        return stats.hotPartDiagnosticsEnabled
                || (stats.autoHotPartSampleFrame
                        && stats.machineRendererSubmissions >= HOT_PART_AUTO_SAMPLE_MACHINE_SUBMISSIONS);
    }

    public static String currentObjInstancedHotPartSummary(int limit) {
        FrameStats stats = currentStats;
        String summary = stats.objInstancedHotPartSummary(limit);
        if (!"none".equals(summary) || HbmClientConfig.renderBackendDiagnostics()) {
            return summary;
        }
        long sampledFrame = lastAutoHotPartSummaryFrame;
        if (sampledFrame > 0L
                && stats.frameGeneration - sampledFrame <= HOT_PART_AUTO_SAMPLE_RETENTION_FRAMES) {
            return lastAutoHotPartSummary;
        }
        return "none";
    }

    public static float currentStaticModelFade() {
        MachineRendererSubmissionScope scope = MACHINE_RENDERER_SCOPE.get();
        if (scope == null || scope.blockEntity() == null) {
            return 1.0F;
        }
        return scope.currentStaticModelFade();
    }

    public static boolean inMachineRendererScope() {
        return MACHINE_RENDERER_SCOPE.get() != null;
    }

    public static float staticModelFade(BlockPos blockPos) {
        return modelFade(blockPos, HbmRenderFrameFlags.current().modelStaticRenderDistanceBlocks());
    }

    public static float animatedModelFade(BlockPos blockPos) {
        return modelFade(blockPos, HbmRenderFrameFlags.current().modelUpdateDistanceBlocks());
    }

    private static float modelFade(BlockPos blockPos, int maxBlocks) {
        if (blockPos == null || !projectionCaptured || HbmShaderCompatibilityDetector.isRenderingShadowPass()) {
            return 1.0F;
        }
        if (maxBlocks <= 0) {
            return -1.0F;
        }
        double dx = blockPos.getX() + 0.5D - cameraPosition.x;
        double dy = blockPos.getY() + 0.5D - cameraPosition.y;
        double dz = blockPos.getZ() + 0.5D - cameraPosition.z;
        double distanceSq = dx * dx + dy * dy + dz * dz;
        double maxDistanceSq = (double) maxBlocks * (double) maxBlocks;
        if (distanceSq >= maxDistanceSq) {
            return -1.0F;
        }
        double fadeStartBlocks = Math.max(0.0D, maxBlocks - MODEL_FADE_ZONE_BLOCKS);
        double fadeStartSq = fadeStartBlocks * fadeStartBlocks;
        if (distanceSq <= fadeStartSq) {
            return 1.0F;
        }
        double distance = Math.sqrt(distanceSq);
        return Mth.clamp((float) ((maxBlocks - distance) / MODEL_FADE_ZONE_BLOCKS), 0.0F, 1.0F);
    }

    public static Snapshot snapshot() {
        return lastSnapshot;
    }

    public static Snapshot currentSnapshot() {
        return snapshotOf(currentStats);
    }

    public static void noteClientGeometryChanged() {
        geometryStamp++;
        clearOcclusionCache();
    }

    public static void clearOcclusionCacheForShaderStateChange() {
        clearOcclusionCache();
    }

    private static boolean shouldRenderOcclusion(BlockEntity blockEntity, AABB bounds) {
        FrameStats stats = currentStats;
        stats.occlusionQueries++;
        if (!HbmRenderFrameFlags.current().occlusionCullingEnabled()) {
            stats.occlusionDisabledByConfigQueries++;
            return true;
        }
        stats.occlusionEnabledQueries++;
        if (blockEntity == null || bounds == null || blockEntity.getLevel() == null) {
            stats.occlusionNoLevelQueries++;
            return true;
        }
        double distSq = distanceToCenterSq(bounds, cameraPosition);
        if (distSq < OCCLUSION_NEAR_DISTANCE_SQ) {
            stats.occlusionNearBypassQueries++;
            return true;
        }
        BlockPos pos = blockEntity.getBlockPos();
        Level level = blockEntity.getLevel();
        long key = pos.asLong();
        long frame = FRAME_GENERATION.get();
        OcclusionCacheEntry cached = OCCLUSION_CACHE.get(key);
        if (cached != null && !cached.bounds.equals(bounds)) {
            cached = null;
        }
        if (cached != null && cached.frame == frame) {
            stats.occlusionCacheHits++;
            if (cached.visible) {
                stats.occlusionVisibleQueries++;
            } else {
                stats.occlusionCulledQueries++;
            }
            return cached.visible;
        }
        if (cached != null && canReuseOcclusion(cached, level)) {
            stats.occlusionCacheHits++;
            stats.occlusionCrossFrameReuses++;
            cached.frame = frame;
            if (cached.visible) {
                stats.occlusionVisibleQueries++;
            } else {
                stats.occlusionCulledQueries++;
            }
            return cached.visible;
        }
        stats.occlusionCacheMisses++;
        boolean visible = raycastVisible(level, bounds, stats);
        OCCLUSION_CACHE.put(key, new OcclusionCacheEntry(bounds, visible, frame, level.getGameTime(),
                cameraPosition.x, cameraPosition.y, cameraPosition.z, geometryStamp));
        trimOcclusionCache();
        if (visible) {
            stats.occlusionVisibleQueries++;
        } else {
            stats.occlusionCulledQueries++;
        }
        return visible;
    }

    private static double distanceToCenterSq(AABB bounds, Vec3 camera) {
        double dx = (bounds.minX + bounds.maxX) * 0.5D - camera.x;
        double dy = (bounds.minY + bounds.maxY) * 0.5D - camera.y;
        double dz = (bounds.minZ + bounds.maxZ) * 0.5D - camera.z;
        return dx * dx + dy * dy + dz * dz;
    }

    private static boolean canReuseOcclusion(OcclusionCacheEntry cached, Level level) {
        // Modernized disables cross-frame occlusion reuse while instanced batching is active
        // to avoid stale visibility causing batched BER flicker.
        if (HbmRenderFrameFlags.current().instancingEnabled()) {
            return false;
        }
        if (!cached.visible || cached.geometryStamp != geometryStamp) {
            return false;
        }
        long age = level.getGameTime() - cached.gameTime;
        if (age < 0L || age > OCCLUSION_TTL_TICKS) {
            return false;
        }
        double dx = cameraPosition.x - cached.cameraX;
        double dy = cameraPosition.y - cached.cameraY;
        double dz = cameraPosition.z - cached.cameraZ;
        return dx * dx + dy * dy + dz * dz <= OCCLUSION_CAMERA_REUSE_MAX_DIST_SQ;
    }

    private static boolean raycastVisible(Level level, AABB bounds, FrameStats stats) {
        double centerX = (bounds.minX + bounds.maxX) * 0.5D;
        double centerY = (bounds.minY + bounds.maxY) * 0.5D;
        double centerZ = (bounds.minZ + bounds.maxZ) * 0.5D;
        if (!Double.isFinite(centerX) || !Double.isFinite(centerY) || !Double.isFinite(centerZ)) {
            return true;
        }
        return !isRayOccluded(level, bounds, centerX, centerY, centerZ, stats);
    }

    private static boolean isRayOccluded(Level level, AABB bounds, double endX, double endY, double endZ,
            FrameStats stats) {
        stats.occlusionRayTests++;
        double startX = cameraPosition.x;
        double startY = cameraPosition.y;
        double startZ = cameraPosition.z;
        int currentX = Mth.floor(startX);
        int currentY = Mth.floor(startY);
        int currentZ = Mth.floor(startZ);
        int targetX = Mth.floor(endX);
        int targetY = Mth.floor(endY);
        int targetZ = Mth.floor(endZ);
        int stepX = Integer.signum(targetX - currentX);
        int stepY = Integer.signum(targetY - currentY);
        int stepZ = Integer.signum(targetZ - currentZ);
        if (stepX == 0 && stepY == 0 && stepZ == 0) {
            return false;
        }
        double dx = endX - startX;
        double dy = endY - startY;
        double dz = endZ - startZ;
        double deltaX = stepX == 0 ? Double.MAX_VALUE : Math.abs(1.0D / dx);
        double deltaY = stepY == 0 ? Double.MAX_VALUE : Math.abs(1.0D / dy);
        double deltaZ = stepZ == 0 ? Double.MAX_VALUE : Math.abs(1.0D / dz);
        double maxX = stepX == 0 ? Double.MAX_VALUE
                : (stepX > 0 ? (currentX + 1.0D - startX) * deltaX : (startX - currentX) * deltaX);
        double maxY = stepY == 0 ? Double.MAX_VALUE
                : (stepY > 0 ? (currentY + 1.0D - startY) * deltaY : (startY - currentY) * deltaY);
        double maxZ = stepZ == 0 ? Double.MAX_VALUE
                : (stepZ > 0 ? (currentZ + 1.0D - startZ) * deltaZ : (startZ - currentZ) * deltaZ);
        int startBlockX = currentX;
        int startBlockY = currentY;
        int startBlockZ = currentZ;
        for (int step = 0; step < OCCLUSION_MAX_RAY_STEPS; step++) {
            stats.occlusionRaySteps++;
            if (currentX == targetX && currentY == targetY && currentZ == targetZ) {
                return false;
            }
            if (currentX != startBlockX || currentY != startBlockY || currentZ != startBlockZ) {
                RAYCAST_POS.set(currentX, currentY, currentZ);
                if (intersectsBlock(bounds, currentX, currentY, currentZ)) {
                    return false;
                }
                if (isOccluder(level, RAYCAST_POS)) {
                    // A handful of blocked rays cannot prove that a stem, cable or machine
                    // is hidden through every gap. Require a continuous opaque cross-section.
                    if (Math.abs(dx) >= Math.abs(dy) && Math.abs(dx) >= Math.abs(dz)) {
                        return coveredPlane(level, Direction.Axis.X, currentX, startX, startY, startZ,
                                bounds.minX, bounds.maxX, bounds.minY, bounds.maxY, bounds.minZ, bounds.maxZ);
                    }
                    if (Math.abs(dy) >= Math.abs(dz)) {
                        return coveredPlane(level, Direction.Axis.Y, currentY, startY, startX, startZ,
                                bounds.minY, bounds.maxY, bounds.minX, bounds.maxX, bounds.minZ, bounds.maxZ);
                    }
                    return coveredPlane(level, Direction.Axis.Z, currentZ, startZ, startX, startY,
                            bounds.minZ, bounds.maxZ, bounds.minX, bounds.maxX, bounds.minY, bounds.maxY);
                }
            }
            if (maxX < maxY) {
                if (maxX < maxZ) {
                    currentX += stepX;
                    maxX += deltaX;
                } else {
                    currentZ += stepZ;
                    maxZ += deltaZ;
                }
            } else if (maxY < maxZ) {
                currentY += stepY;
                maxY += deltaY;
            } else {
                currentZ += stepZ;
                maxZ += deltaZ;
            }
        }
        return false;
    }

    // Project all eight box corners onto the middle of the candidate wall. Both depth
    // endpoints matter when the camera is off-axis. Any doubt or excessive work fails open.
    private static boolean coveredPlane(Level level, Direction.Axis axis, int slice,
            double camera, double cameraU, double cameraV, double min, double max,
            double minU, double maxU, double minV, double maxV) {
        double offset = slice + 0.5D - camera;
        if (Math.abs(offset) < 1.0D || !(offset > 0 ? slice + 1 <= min : slice >= max)) {
            return false;
        }
        double t0 = offset / (min - camera);
        double t1 = offset / (max - camera);
        int u0 = Mth.floor(cameraU + Math.min((minU - cameraU) * t0, (minU - cameraU) * t1) - 1.0E-6D);
        int u1 = Mth.floor(cameraU + Math.max((maxU - cameraU) * t0, (maxU - cameraU) * t1) + 1.0E-6D);
        int v0 = Mth.floor(cameraV + Math.min((minV - cameraV) * t0, (minV - cameraV) * t1) - 1.0E-6D);
        int v1 = Mth.floor(cameraV + Math.max((maxV - cameraV) * t0, (maxV - cameraV) * t1) + 1.0E-6D);
        if ((u1 - u0 + 1L) * (v1 - v0 + 1L) > OCCLUSION_MAX_PLANE_CELLS) {
            return false;
        }
        for (int u = u0; u <= u1; u++) {
            for (int v = v0; v <= v1; v++) {
                switch (axis) {
                    case X -> RAYCAST_POS.set(slice, u, v);
                    case Y -> RAYCAST_POS.set(u, slice, v);
                    case Z -> RAYCAST_POS.set(u, v, slice);
                }
                if (!isOccluder(level, RAYCAST_POS)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean intersectsBlock(AABB bounds, int x, int y, int z) {
        return x + 1.0D > bounds.minX && x < bounds.maxX
                && y + 1.0D > bounds.minY && y < bounds.maxY
                && z + 1.0D > bounds.minZ && z < bounds.maxZ;
    }

    private static boolean isOccluder(Level level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.is(NON_OCCLUDING_BLOCKS)) {
            return false;
        }
        return state.isSolidRender(level, pos);
    }

    private static void pruneOcclusionCache(Minecraft minecraft) {
        if (OCCLUSION_CACHE.isEmpty()) {
            return;
        }
        long frame = FRAME_GENERATION.get();
        if (minecraft.player != null) {
            BlockPos playerPos = minecraft.player.blockPosition();
            int px = playerPos.getX();
            int py = playerPos.getY();
            int pz = playerPos.getZ();
            OCCLUSION_CACHE.entrySet().removeIf(entry -> {
                // Bit 62 is part of signed X. Shadow views do not enter this cache.
                BlockPos pos = BlockPos.of(entry.getKey());
                int dist = Math.abs(pos.getX() - px) + Math.abs(pos.getY() - py) + Math.abs(pos.getZ() - pz);
                return dist > OCCLUSION_MAX_KEEP_MANHATTAN_BLOCKS
                        || frame - entry.getValue().frame > OCCLUSION_STALE_FRAME_TTL;
            });
            return;
        }
        OCCLUSION_CACHE.entrySet().removeIf(entry ->
                frame - entry.getValue().frame > OCCLUSION_STALE_FRAME_TTL);
    }

    private static void trimOcclusionCache() {
        int overflow = OCCLUSION_CACHE.size() - OCCLUSION_MAX_CACHE_ENTRIES;
        if (overflow <= 0) {
            return;
        }
        Iterator<Map.Entry<Long, OcclusionCacheEntry>> iterator = OCCLUSION_CACHE.entrySet().iterator();
        while (overflow-- > 0 && iterator.hasNext()) {
            iterator.next();
            iterator.remove();
        }
    }

    private static void clearOcclusionCache() {
        OCCLUSION_CACHE.clear();
    }

    private static Snapshot snapshotOf(FrameStats stats) {
        return new Snapshot(
                stats.frameGeneration,
                projectionCaptured,
                blockEntityFrustum != null,
                cameraPosition,
                stats.visibilityQueries,
                stats.visibilityCacheHits,
                stats.visibilityCacheMisses,
                stats.visibleQueries,
                stats.frustumCulledQueries,
                stats.distanceCulledQueries,
                stats.shadowPassBypassQueries,
                stats.noFrustumQueries,
                stats.machineRendererSubmissions,
                stats.machineRendererVertices,
                stats.machineRendererDefaultRenderAll,
                stats.machineRendererDefaultParts,
                stats.machineRendererProfileDirect,
                stats.machineRendererProfileFallback,
                stats.machineRendererPartRuns,
                stats.objInstancedQueueRecords,
                stats.objInstancedQueuedBatches,
                stats.objInstancedQueuedInstances,
                stats.objInstancedFadedRecords,
                stats.objInstancedFadedBatches,
                stats.objInstancedFadedInstances,
                stats.objInstancedCullingScopedRecords,
                stats.objInstancedCullingScopedBatches,
                stats.objInstancedCullingScopedInstances,
                stats.objInstancedUnscopedRecords,
                stats.objInstancedUnscopedBatches,
                stats.objInstancedUnscopedInstances,
                stats.occlusionQueries,
                stats.occlusionEnabledQueries,
                stats.occlusionDisabledByConfigQueries,
                stats.occlusionNoLevelQueries,
                stats.occlusionNearBypassQueries,
                stats.occlusionCacheHits,
                stats.occlusionCacheMisses,
                stats.occlusionCrossFrameReuses,
                stats.occlusionRayTests,
                stats.occlusionRaySteps,
                stats.occlusionVisibleQueries,
                stats.occlusionCulledQueries,
                OCCLUSION_CACHE.size(),
                geometryStamp);
    }

    private static final class FrameStats {
        private final long frameGeneration;
        private final boolean hotPartDiagnosticsEnabled;
        private final boolean autoHotPartSampleFrame;
        private long visibilityQueries;
        private long visibilityCacheHits;
        private long visibilityCacheMisses;
        private long visibleQueries;
        private long frustumCulledQueries;
        private long distanceCulledQueries;
        private long shadowPassBypassQueries;
        private long noFrustumQueries;
        private long machineRendererSubmissions;
        private long machineRendererVertices;
        private long machineRendererDefaultRenderAll;
        private long machineRendererDefaultParts;
        private long machineRendererProfileDirect;
        private long machineRendererProfileFallback;
        private long machineRendererPartRuns;
        private long objInstancedQueueRecords;
        private long objInstancedQueuedBatches;
        private long objInstancedQueuedInstances;
        private long objInstancedFadedRecords;
        private long objInstancedFadedBatches;
        private long objInstancedFadedInstances;
        private long objInstancedCullingScopedRecords;
        private long objInstancedCullingScopedBatches;
        private long objInstancedCullingScopedInstances;
        private long objInstancedUnscopedRecords;
        private long objInstancedUnscopedBatches;
        private long objInstancedUnscopedInstances;
        private long occlusionQueries;
        private long occlusionEnabledQueries;
        private long occlusionDisabledByConfigQueries;
        private long occlusionNoLevelQueries;
        private long occlusionNearBypassQueries;
        private long occlusionCacheHits;
        private long occlusionCacheMisses;
        private long occlusionCrossFrameReuses;
        private long occlusionRayTests;
        private long occlusionRaySteps;
        private long occlusionVisibleQueries;
        private long occlusionCulledQueries;
        private Map<String, ObjInstancedHotPartStats> objInstancedHotParts;

        private FrameStats(long frameGeneration) {
            this.frameGeneration = frameGeneration;
            this.hotPartDiagnosticsEnabled = frameGeneration > 0L && HbmClientConfig.renderBackendDiagnostics();
            this.autoHotPartSampleFrame = frameGeneration > 0L
                    && frameGeneration % HOT_PART_AUTO_SAMPLE_INTERVAL_FRAMES == 0L;
        }

        private void recordObjInstancedHotPart(String key, int sourceVertices, int instances, boolean newBatch) {
            if (objInstancedHotParts == null) {
                objInstancedHotParts = new LinkedHashMap<>();
            }
            ObjInstancedHotPartStats stats = objInstancedHotParts.get(key);
            if (stats == null) {
                stats = new ObjInstancedHotPartStats(sourceVertices);
                objInstancedHotParts.put(key, stats);
            }
            stats.record(sourceVertices, instances, newBatch);
        }

        private String objInstancedHotPartSummary(int limit) {
            int safeLimit = Math.max(1, limit);
            if (objInstancedHotParts == null || objInstancedHotParts.isEmpty()) {
                return "none";
            }
            String[] topKeys = new String[safeLimit];
            ObjInstancedHotPartStats[] topStats = new ObjInstancedHotPartStats[safeLimit];
            long[] topScores = new long[safeLimit];
            int topCount = 0;
            for (Map.Entry<String, ObjInstancedHotPartStats> entry : objInstancedHotParts.entrySet()) {
                long score = entry.getValue().estimatedVertices();
                int insert = topCount;
                while (insert > 0 && score > topScores[insert - 1]) {
                    insert--;
                }
                if (insert >= safeLimit) {
                    continue;
                }
                int moveCount = Math.min(topCount, safeLimit - 1) - insert;
                if (moveCount > 0) {
                    System.arraycopy(topKeys, insert, topKeys, insert + 1, moveCount);
                    System.arraycopy(topStats, insert, topStats, insert + 1, moveCount);
                    System.arraycopy(topScores, insert, topScores, insert + 1, moveCount);
                }
                topKeys[insert] = entry.getKey();
                topStats[insert] = entry.getValue();
                topScores[insert] = score;
                if (topCount < safeLimit) {
                    topCount++;
                }
            }
            if (topCount <= 0) {
                return "none";
            }
            StringBuilder summary = new StringBuilder(topCount * 48);
            for (int i = 0; i < topCount; i++) {
                ObjInstancedHotPartStats stats = topStats[i];
                if (i > 0) {
                    summary.append(';');
                }
                summary.append(compactHotPartKey(topKeys[i]))
                        .append("{i=").append(stats.instances())
                        .append(",b=").append(stats.batches())
                        .append(",v=").append(stats.estimatedVertices())
                        .append('}');
            }
            return summary.toString();
        }

        private void publishObjInstancedHotPartSample() {
            String summary = objInstancedHotPartSummary(5);
            if ("none".equals(summary)) {
                return;
            }
            lastAutoHotPartSummary = summary;
            lastAutoHotPartSummaryFrame = frameGeneration;
        }
    }

    private static String compactHotPartKey(String key) {
        String compact = key.replace('\n', ' ').replace('\r', ' ').replace('\t', ' ');
        return compact.length() <= 120 ? compact : compact.substring(0, 117) + "...";
    }

    private static final class ObjInstancedHotPartStats {
        private int sourceVertices;
        private long instances;
        private long batches;
        private long estimatedVertices;

        private ObjInstancedHotPartStats(int sourceVertices) {
            this.sourceVertices = Math.max(0, sourceVertices);
        }

        private void record(int sourceVertices, int instances, boolean newBatch) {
            int safeVertices = Math.max(0, sourceVertices);
            if (safeVertices > 0) {
                this.sourceVertices = safeVertices;
            }
            this.instances += Math.max(0, instances);
            if (newBatch) {
                this.batches++;
            }
            this.estimatedVertices += (long) Math.max(0, instances) * Math.max(0, this.sourceVertices);
        }

        private long instances() {
            return instances;
        }

        private long batches() {
            return batches;
        }

        private long estimatedVertices() {
            return estimatedVertices;
        }
    }

    public record Snapshot(
            long frameGeneration,
            boolean projectionCaptured,
            boolean frustumCaptured,
            Vec3 cameraPosition,
            long visibilityQueries,
            long visibilityCacheHits,
            long visibilityCacheMisses,
            long visibleQueries,
            long frustumCulledQueries,
            long distanceCulledQueries,
            long shadowPassBypassQueries,
            long noFrustumQueries,
            long machineRendererSubmissions,
            long machineRendererVertices,
            long machineRendererDefaultRenderAll,
            long machineRendererDefaultParts,
            long machineRendererProfileDirect,
            long machineRendererProfileFallback,
            long machineRendererPartRuns,
            long objInstancedQueueRecords,
            long objInstancedQueuedBatches,
            long objInstancedQueuedInstances,
            long objInstancedFadedRecords,
            long objInstancedFadedBatches,
            long objInstancedFadedInstances,
            long objInstancedCullingScopedRecords,
            long objInstancedCullingScopedBatches,
            long objInstancedCullingScopedInstances,
            long objInstancedUnscopedRecords,
            long objInstancedUnscopedBatches,
            long objInstancedUnscopedInstances,
            long occlusionQueries,
            long occlusionEnabledQueries,
            long occlusionDisabledByConfigQueries,
            long occlusionNoLevelQueries,
            long occlusionNearBypassQueries,
            long occlusionCacheHits,
            long occlusionCacheMisses,
            long occlusionCrossFrameReuses,
            long occlusionRayTests,
            long occlusionRaySteps,
            long occlusionVisibleQueries,
            long occlusionCulledQueries,
            int occlusionCacheEntries,
            long occlusionGeometryStamp) {
        private static Snapshot empty() {
            return new Snapshot(
                    0L, false, false, Vec3.ZERO,
                    0L, 0L, 0L,
                    0L, 0L, 0L, 0L, 0L, 0L,
                    0L, 0L, 0L, 0L, 0L, 0L, 0L,
                    0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L,
                    0L, 0L, 0L,
                    0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L, 0L,
                    0, 0L);
        }
    }

    public enum MachineRenderRoute {
        UNKNOWN,
        DEFAULT_RENDER_ALL,
        DEFAULT_PARTS,
        PROFILE_DIRECT,
        PROFILE_FALLBACK_RENDER_ALL,
        PROFILE_FALLBACK_PARTS
    }

    private static final class OcclusionCacheEntry {
        private final AABB bounds;
        private final boolean visible;
        private long frame;
        private final long gameTime;
        private final double cameraX;
        private final double cameraY;
        private final double cameraZ;
        private final long geometryStamp;

        private OcclusionCacheEntry(AABB bounds, boolean visible, long frame, long gameTime,
                double cameraX, double cameraY, double cameraZ, long geometryStamp) {
            this.bounds = bounds;
            this.visible = visible;
            this.frame = frame;
            this.gameTime = gameTime;
            this.cameraX = cameraX;
            this.cameraY = cameraY;
            this.cameraZ = cameraZ;
            this.geometryStamp = geometryStamp;
        }
    }

    private static void pruneVisibilityEntries(long frame) {
        // Reuse storage, never a prior frame's result. Removed/unseen entities are retained for at most one frame.
        if (VISIBILITY_CACHE.size() > MAX_RETAINED_VISIBILITY_ENTRIES) {
            VISIBILITY_CACHE = new IdentityHashMap<>();
            return;
        }
        var entries = VISIBILITY_CACHE.values().iterator();
        while (entries.hasNext()) {
            if (entries.next().frame < frame - 1L) {
                entries.remove();
            }
        }
    }

    private static final class VisibilityCacheEntry {
        private long frame;
        private double minX;
        private double minY;
        private double minZ;
        private double maxX;
        private double maxY;
        private double maxZ;
        private long maxDistanceSqBits;
        private boolean visible;

        private void update(long frame, AABB bounds, double maxDistanceSq, boolean visible) {
            this.frame = frame;
            this.minX = bounds.minX;
            this.minY = bounds.minY;
            this.minZ = bounds.minZ;
            this.maxX = bounds.maxX;
            this.maxY = bounds.maxY;
            this.maxZ = bounds.maxZ;
            this.maxDistanceSqBits = Double.doubleToLongBits(maxDistanceSq);
            this.visible = visible;
        }

        private boolean matches(long frame, AABB bounds, double maxDistanceSq) {
            return this.frame == frame
                    && maxDistanceSqBits == Double.doubleToLongBits(maxDistanceSq)
                    && minX == bounds.minX
                    && minY == bounds.minY
                    && minZ == bounds.minZ
                    && maxX == bounds.maxX
                    && maxY == bounds.maxY
                    && maxZ == bounds.maxZ;
        }
    }

    public static final class MachineRendererSubmissionScope implements AutoCloseable {
        private static final MachineRendererSubmissionScope NOOP =
                new MachineRendererSubmissionScope(null, 1.0F, null, false);

        private final BlockEntity blockEntity;
        private final float modelFadeOverride;
        private final MachineRendererSubmissionScope previous;
        private final boolean restorePrevious;
        private boolean closed;
        private boolean staticModelFadeCached;
        private float staticModelFade;
        private boolean animatedModelFadeCached;
        private float animatedModelFade;
        private final int previousIrisEntityId;

        private MachineRendererSubmissionScope(BlockEntity blockEntity, float modelFadeOverride,
                MachineRendererSubmissionScope previous) {
            this(blockEntity, modelFadeOverride, previous, true);
        }

        private MachineRendererSubmissionScope(BlockEntity blockEntity, float modelFadeOverride,
                MachineRendererSubmissionScope previous, boolean restorePrevious) {
            this.blockEntity = blockEntity;
            this.modelFadeOverride = modelFadeOverride;
            this.previous = previous;
            this.restorePrevious = restorePrevious;
            this.previousIrisEntityId = restorePrevious
                    ? HbmIrisExtendedShaderAccess.pushMissingMachineEntityId()
                    : Integer.MIN_VALUE;
        }

        private static MachineRendererSubmissionScope noop() {
            return NOOP;
        }

        private BlockEntity blockEntity() {
            return blockEntity;
        }

        private float currentStaticModelFade() {
            if (!Float.isNaN(modelFadeOverride)) {
                return modelFadeOverride;
            }
            if (!staticModelFadeCached) {
                staticModelFade = blockEntity == null
                        ? 1.0F
                        : HbmRenderFrameCulling.staticModelFade(blockEntity.getBlockPos());
                staticModelFadeCached = true;
            }
            return staticModelFade;
        }

        private float currentAnimatedModelFade() {
            if (!animatedModelFadeCached) {
                animatedModelFade = blockEntity == null
                        ? 1.0F
                        : HbmRenderFrameCulling.animatedModelFade(blockEntity.getBlockPos());
                animatedModelFadeCached = true;
            }
            return animatedModelFade;
        }

        @Override
        public void close() {
            if (closed) {
                return;
            }
            closed = true;
            if (!restorePrevious) {
                return;
            }
            HbmIrisExtendedShaderAccess.restoreMissingMachineEntityId(previousIrisEntityId);
            if (previous == null) {
                MACHINE_RENDERER_SCOPE.set(null);
            } else {
                MACHINE_RENDERER_SCOPE.set(previous);
            }
        }
    }
}
