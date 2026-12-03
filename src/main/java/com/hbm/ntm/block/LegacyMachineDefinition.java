package com.hbm.ntm.block;

import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.multiblock.LegacyMultiblockLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Predicate;

public record LegacyMachineDefinition(
        int[] legacyXrDimensions,
        int legacyOffset,
        int legacyHeightOffset,
        Function<Direction, Direction> placementFacingFactory,
        Function<Direction, LegacyMultiblockLayout> layoutFactory,
        ResourceLocation modelLocation,
        ResourceLocation textureLocation,
        Map<String, ResourceLocation> partTextures,
        Map<String, LegacyMachinePartRenderProperties> partRenderProperties,
        LegacyMachinePartRenderMode renderMode,
        boolean renderAll,
        List<String> renderParts,
        boolean itemRenderAll,
        List<String> itemRenderParts,
        Map<String, ResourceLocation> itemPartTextures,
        Map<String, LegacyMachinePartRenderProperties> itemPartRenderProperties,
        float itemFitSize,
        float legacyItemScale,
        Vec3 legacyInventoryTranslation,
        Function<Direction, Vec3> modelTranslationFactory,
        Function<Direction, Float> postModelYRotationFactory,
        float yRotationOffset,
        Function<Direction, Float> yRotationFactory,
        Function<BlockPos, AABB> renderBoundingBoxFactory,
        Function<BlockState, VoxelShape> collisionShapeFactory,
        Function<BlockState, VoxelShape> highlightShapeFactory,
        Function<BlockState, BlockState> particleStateFactory,
        LegacyMachineRenderProfile renderProfile) {

    public LegacyMultiblockLayout layout(BlockState state) {
        Direction facing = state.hasProperty(HorizontalMachineBlock.FACING)
                ? state.getValue(HorizontalMachineBlock.FACING)
                : Direction.SOUTH;
        return layoutFactory.apply(facing);
    }

    public Direction placementFacing(Direction facing) {
        return placementFacingFactory == null ? facing : placementFacingFactory.apply(facing);
    }

    public AABB renderBoundingBox(BlockState state, BlockPos corePos) {
        if (renderBoundingBoxFactory != null) {
            return renderBoundingBoxFactory.apply(corePos);
        }
        return layout(state).renderBoundingBox(corePos, 1.0D);
    }

    public AABB lightingBoundingBox(BlockState state, BlockPos corePos) {
        return layout(state).structureBoundingBox(corePos, 0.0D);
    }

    public float yRotation(BlockState state) {
        Direction facing = state.hasProperty(HorizontalMachineBlock.FACING)
                ? state.getValue(HorizontalMachineBlock.FACING)
                : Direction.SOUTH;
        if (yRotationFactory != null) {
            return yRotationFactory.apply(facing);
        }
        return yRotationOffset + facing.toYRot();
    }

    public Vec3 modelTranslation(BlockState state) {
        Direction facing = state.hasProperty(HorizontalMachineBlock.FACING)
                ? state.getValue(HorizontalMachineBlock.FACING)
                : Direction.SOUTH;
        return modelTranslationFactory == null ? Vec3.ZERO : modelTranslationFactory.apply(facing);
    }

    public float postModelYRotation(BlockState state) {
        Direction facing = state.hasProperty(HorizontalMachineBlock.FACING)
                ? state.getValue(HorizontalMachineBlock.FACING)
                : Direction.SOUTH;
        return postModelYRotationFactory == null ? 0.0F : postModelYRotationFactory.apply(facing);
    }

    public VoxelShape collisionShape(BlockState state) {
        if (collisionShapeFactory != null) {
            return collisionShapeFactory.apply(state);
        }
        return layout(state).shape(1.0D);
    }

    public boolean hasCollisionShapeFactory() {
        return collisionShapeFactory != null;
    }

    public VoxelShape highlightShape(BlockState state) {
        if (highlightShapeFactory != null) {
            return highlightShapeFactory.apply(state);
        }
        return collisionShape(state);
    }

    public BlockState particleState(BlockState state) {
        return particleStateFactory == null ? MultiblockHelper.steelParticleState() : particleStateFactory.apply(state);
    }

    /** Explicit immutable geometry; unknown Function callbacks remain uncached. */
    public static FixedRenderBounds fixedRenderBoundingBox(int minX, int minY, int minZ,
            int maxX, int maxY, int maxZ) {
        return new FixedRenderBounds(minX, minY, minZ, maxX, maxY, maxZ);
    }

    public static final class FixedRenderBounds implements Function<BlockPos, AABB> {
        private final int minX, minY, minZ, maxX, maxY, maxZ;

        private FixedRenderBounds(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
            this.minX = minX;
            this.minY = minY;
            this.minZ = minZ;
            this.maxX = maxX;
            this.maxY = maxY;
            this.maxZ = maxZ;
        }

        @Override
        public AABB apply(BlockPos pos) {
            return new AABB(pos.offset(minX, minY, minZ), pos.offset(maxX, maxY, maxZ));
        }
    }

    public static Builder builder(ResourceLocation modelLocation, ResourceLocation textureLocation) {
        return new Builder(modelLocation, textureLocation);
    }

    public static final class Builder {
        private final ResourceLocation modelLocation;
        private final ResourceLocation textureLocation;
        private int[] legacyXrDimensions = new int[] { 0, 0, 0, 0, 0, 0 };
        private int legacyOffset;
        private int legacyHeightOffset;
        private Function<Direction, Direction> placementFacingFactory;
        private Function<Direction, LegacyMultiblockLayout> layoutFactory;
        private Map<String, ResourceLocation> partTextures = Map.of();
        private Map<String, LegacyMachinePartRenderProperties> partRenderProperties = Map.of();
        private LegacyMachinePartRenderMode renderMode = LegacyMachinePartRenderMode.CUTOUT_NO_CULL;
        private boolean renderAll = true;
        private List<String> renderParts = List.of();
        private Boolean itemRenderAll;
        private List<String> itemRenderParts;
        private Map<String, ResourceLocation> itemPartTextures = Map.of();
        private Map<String, LegacyMachinePartRenderProperties> itemPartRenderProperties = Map.of();
        private float itemFitSize = 0.58F;
        private float legacyItemScale;
        private Vec3 legacyInventoryTranslation = Vec3.ZERO;
        private Function<Direction, Vec3> modelTranslationFactory;
        private Function<Direction, Float> postModelYRotationFactory;
        private float yRotationOffset = 90.0F;
        private Function<Direction, Float> yRotationFactory;
        private Function<BlockPos, AABB> renderBoundingBoxFactory;
        private Function<BlockState, VoxelShape> collisionShapeFactory;
        private Function<BlockState, VoxelShape> highlightShapeFactory;
        private Function<BlockState, BlockState> particleStateFactory;
        private LegacyMachineRenderProfile renderProfile = LegacyMachineRenderProfile.DEFAULT;

        private Builder(ResourceLocation modelLocation, ResourceLocation textureLocation) {
            this.modelLocation = modelLocation;
            this.textureLocation = textureLocation;
        }

        public Builder legacyXrDimensions(int... dimensions) {
            this.legacyXrDimensions = dimensions;
            return this;
        }

        public Builder legacyOffset(int legacyOffset) {
            this.legacyOffset = legacyOffset;
            return this;
        }

        public Builder legacyHeightOffset(int legacyHeightOffset) {
            this.legacyHeightOffset = legacyHeightOffset;
            return this;
        }

        public Builder placementFacing(Function<Direction, Direction> placementFacingFactory) {
            this.placementFacingFactory = placementFacingFactory;
            return this;
        }

        public Builder proxyPredicate(Predicate<BlockPos> proxyOffsets) {
            this.layoutFactory = facing -> LegacyMultiblockLayout.ofLegacyXrChecked(legacyXrDimensions, facing,
                    proxyOffsets);
            return this;
        }

        public Builder layout(Function<Direction, LegacyMultiblockLayout> layoutFactory) {
            this.layoutFactory = layoutFactory;
            return this;
        }

        public Builder partTextures(Map<String, ResourceLocation> partTextures) {
            this.partTextures = Map.copyOf(partTextures);
            return this;
        }

        public Builder partRenderProperties(Map<String, LegacyMachinePartRenderProperties> partRenderProperties) {
            this.partRenderProperties = Map.copyOf(partRenderProperties);
            return this;
        }

        public Builder partRenderProperty(String part, LegacyMachinePartRenderProperties properties) {
            Map<String, LegacyMachinePartRenderProperties> updated = new HashMap<>(partRenderProperties);
            updated.put(part, properties);
            this.partRenderProperties = Map.copyOf(updated);
            return this;
        }

        public Builder renderMode(LegacyMachinePartRenderMode renderMode) {
            this.renderMode = renderMode;
            return this;
        }

        public Builder translucentPart(String part, int color, int alpha) {
            return partRenderProperty(part, LegacyMachinePartRenderProperties.color(color, alpha,
                    LegacyMachinePartRenderMode.TRANSLUCENT_NO_DEPTH_WRITE));
        }

        public Builder translucentParts(String... parts) {
            Map<String, LegacyMachinePartRenderProperties> updated = new HashMap<>(partRenderProperties);
            for (String part : parts) {
                updated.put(part, LegacyMachinePartRenderProperties.mode(
                        LegacyMachinePartRenderMode.TRANSLUCENT_NO_DEPTH_WRITE));
            }
            this.partRenderProperties = Map.copyOf(updated);
            return this;
        }

        public Builder renderParts(String... renderParts) {
            this.renderAll = false;
            this.renderParts = List.of(renderParts);
            return this;
        }

        public Builder itemRenderParts(String... itemRenderParts) {
            this.itemRenderAll = false;
            this.itemRenderParts = List.of(itemRenderParts);
            return this;
        }

        public Builder itemPartTextures(Map<String, ResourceLocation> itemPartTextures) {
            this.itemPartTextures = Map.copyOf(itemPartTextures);
            return this;
        }

        public Builder itemPartRenderProperties(Map<String, LegacyMachinePartRenderProperties> itemPartRenderProperties) {
            this.itemPartRenderProperties = Map.copyOf(itemPartRenderProperties);
            return this;
        }

        public Builder itemPartRenderProperty(String part, LegacyMachinePartRenderProperties properties) {
            Map<String, LegacyMachinePartRenderProperties> updated = new HashMap<>(itemPartRenderProperties);
            updated.put(part, properties);
            this.itemPartRenderProperties = Map.copyOf(updated);
            return this;
        }

        public Builder itemFitSize(float itemFitSize) {
            this.itemFitSize = itemFitSize;
            return this;
        }

        public Builder legacyItemScale(float legacyItemScale) {
            this.legacyItemScale = legacyItemScale;
            return this;
        }

        public Builder legacyItemScale(double inventoryScale, double commonScale) {
            return legacyItemScale((float) (inventoryScale * commonScale));
        }

        public Builder legacyInventoryTranslation(double x, double y, double z) {
            this.legacyInventoryTranslation = new Vec3(x, y, z);
            return this;
        }

        public Builder modelTranslation(Function<Direction, Vec3> modelTranslationFactory) {
            this.modelTranslationFactory = modelTranslationFactory;
            return this;
        }

        public Builder modelTranslation(double x, double y, double z) {
            Vec3 translation = new Vec3(x, y, z);
            return modelTranslation(facing -> translation);
        }

        public Builder postModelYRotation(Function<Direction, Float> postModelYRotationFactory) {
            this.postModelYRotationFactory = postModelYRotationFactory;
            return this;
        }

        public Builder postModelYRotation(float postModelYRotation) {
            return postModelYRotation(facing -> postModelYRotation);
        }

        public Builder yRotationOffset(float yRotationOffset) {
            this.yRotationOffset = yRotationOffset;
            return this;
        }

        public Builder yRotation(Function<Direction, Float> yRotationFactory) {
            this.yRotationFactory = yRotationFactory;
            return this;
        }

        public Builder renderBoundingBox(Function<BlockPos, AABB> renderBoundingBoxFactory) {
            this.renderBoundingBoxFactory = renderBoundingBoxFactory;
            return this;
        }

        public Builder collisionShape(Function<BlockState, VoxelShape> collisionShapeFactory) {
            this.collisionShapeFactory = collisionShapeFactory;
            return this;
        }

        public Builder highlightShape(Function<BlockState, VoxelShape> highlightShapeFactory) {
            this.highlightShapeFactory = highlightShapeFactory;
            return this;
        }

        public Builder particleState(Function<BlockState, BlockState> particleStateFactory) {
            this.particleStateFactory = particleStateFactory;
            return this;
        }

        public Builder particleState(BlockState particleState) {
            return particleState(state -> particleState);
        }

        public Builder renderProfile(LegacyMachineRenderProfile renderProfile) {
            this.renderProfile = renderProfile;
            return this;
        }

        public LegacyMachineDefinition build() {
            Function<Direction, LegacyMultiblockLayout> uncachedLayout = layoutFactory != null
                    ? layoutFactory
                    : facing -> LegacyMultiblockLayout.ofLegacyXrChecked(legacyXrDimensions, facing);
            Map<Direction, LegacyMultiblockLayout> layoutsByFacing = new ConcurrentHashMap<>();
            Function<Direction, LegacyMultiblockLayout> resolvedLayout =
                    facing -> layoutsByFacing.computeIfAbsent(facing, uncachedLayout);
            boolean resolvedItemRenderAll = itemRenderAll == null ? renderAll : itemRenderAll;
            List<String> resolvedItemRenderParts = itemRenderParts == null ? renderParts : itemRenderParts;
            Map<String, LegacyMachinePartRenderProperties> resolvedItemPartRenderProperties =
                    itemPartRenderProperties.isEmpty() ? partRenderProperties : itemPartRenderProperties;
            return new LegacyMachineDefinition(legacyXrDimensions, legacyOffset, legacyHeightOffset,
                    placementFacingFactory, resolvedLayout, modelLocation, textureLocation, partTextures,
                    partRenderProperties, renderMode, renderAll, renderParts, resolvedItemRenderAll, resolvedItemRenderParts,
                    itemPartTextures, resolvedItemPartRenderProperties, itemFitSize,
                    legacyItemScale, legacyInventoryTranslation, modelTranslationFactory, postModelYRotationFactory, yRotationOffset,
                    yRotationFactory, renderBoundingBoxFactory, collisionShapeFactory, highlightShapeFactory,
                    particleStateFactory, renderProfile);
        }
    }
}
