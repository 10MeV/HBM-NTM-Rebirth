package com.hbm.ntm.client.model;

import com.hbm.ntm.client.renderer.FoundryRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.ChunkRenderTypeSet;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;

/** Source ISBRH faces captured once; molten surfaces remain in FoundryRenderer. */
public final class FoundryStaticBakedModel extends BakedModelWrapper<BakedModel> {
    private final String kind;
    private final boolean inventory;
    private final Map<BlockState, List<BakedQuad>> worldQuads = new ConcurrentHashMap<>();
    private volatile List<BakedQuad> itemQuads;

    public FoundryStaticBakedModel(BakedModel original, String kind, boolean inventory) {
        super(original);
        this.kind = kind;
        this.inventory = inventory;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random) {
        return getQuads(state, side, random, ModelData.EMPTY, null);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random,
            ModelData data, @Nullable RenderType type) {
        if (side != null || !inventory && type != null && type != RenderType.cutout()) return List.of();
        if (!inventory) return state == null ? List.of() : worldQuads.computeIfAbsent(state, this::capture);
        var cached = itemQuads;
        if (cached == null) itemQuads = cached = capture(null);
        return cached;
    }

    private List<BakedQuad> capture(BlockState state) {
        // These ISBRH faces already carry source directional colors.
        var collector = new LegacyStaticQuadCollector(false);
        FoundryRenderer.renderStaticShell(kind, state, inventory, new PoseStack(), collector);
        return collector.quads();
    }

    @Override
    public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean leftHand) {
        getTransforms().getTransform(context).apply(leftHand, pose);
        return this;
    }

    @Override public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) { return List.of(this); }
    @Override public boolean isCustomRenderer() { return false; }
    @Override public boolean useAmbientOcclusion() { return false; }
    @Override public boolean useAmbientOcclusion(BlockState state) { return false; }
    @Override public boolean useAmbientOcclusion(BlockState state, RenderType type) { return false; }
    @Override public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
        return ChunkRenderTypeSet.of(RenderType.cutout());
    }
}
