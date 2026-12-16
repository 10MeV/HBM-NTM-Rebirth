package com.hbm.ntm.client.model;

import com.hbm.ntm.block.RBMKColumnBlock;
import com.hbm.ntm.blockentity.MultiblockDummyBlockEntity;
import com.hbm.ntm.client.renderer.RBMKColumnRenderer;
import com.hbm.ntm.multiblock.MultiblockHelper;
import com.hbm.ntm.neutron.RBMKStructureDimensions;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.ChunkRenderTypeSet;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

/** The 1.7.10 ISBRH layer; moving rods and Cherenkov remain in the core BER. */
public final class RBMKColumnStaticBakedModel extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<Segment> SEGMENT = new ModelProperty<>();
    private final Map<Segment, List<BakedQuad>> quads = new ConcurrentHashMap<>();
    private final boolean dummy;

    public RBMKColumnStaticBakedModel(BakedModel original, boolean dummy) {
        super(original);
        this.dummy = dummy;
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        BlockPos corePos = pos;
        BlockState coreState = state;
        if (dummy) {
            MultiblockHelper.CoreLookup core = null;
            if (level.getBlockEntity(pos) instanceof MultiblockDummyBlockEntity carrier
                    && carrier.getCorePos() != null) {
                core = MultiblockHelper.findCoreAt(level, carrier.getCorePos());
            } else {
                core = RBMKStructureDimensions.findVerticalColumnCore(level, pos);
            }
            if (core == null) return data.derive().with(SEGMENT, null).build();
            corePos = core.pos();
            coreState = core.state();
        }
        int height = RBMKStructureDimensions.columnHeightAboveCore(level);
        int segment = pos.getY() - corePos.getY();
        if (!(coreState.getBlock() instanceof RBMKColumnBlock) || pos.getX() != corePos.getX()
                || pos.getZ() != corePos.getZ() || segment < 0 || segment > height) {
            return data.derive().with(SEGMENT, null).build();
        }
        return data.derive().with(SEGMENT, new Segment(coreState, segment, height)).build();
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random,
            ModelData data, @Nullable RenderType type) {
        Segment segment = data.get(SEGMENT);
        // Raw block-model access is used by item previews and by the one-time geometry emitter.
        if (segment == null) return dummy ? List.of() : originalModel.getQuads(state, side, random, data, type);
        if (side != null || type != null && type != RenderType.cutout()) return List.of();
        return quads.computeIfAbsent(segment, key -> {
            LegacyStaticQuadCollector collector = new LegacyStaticQuadCollector();
            RBMKColumnRenderer.renderStaticSegment(Minecraft.getInstance().getBlockRenderer(), key.state(),
                    key.index(), key.height(), new PoseStack(), collector, 0);
            return collector.quads();
        });
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random) {
        return dummy ? List.of() : originalModel.getQuads(state, side, random);
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
        return ChunkRenderTypeSet.of(RenderType.cutout());
    }

    @Override public boolean useAmbientOcclusion() { return false; }
    @Override public boolean useAmbientOcclusion(BlockState state) { return false; }
    @Override public boolean useAmbientOcclusion(BlockState state, RenderType type) { return false; }

    private record Segment(BlockState state, int index, int height) { }
}
