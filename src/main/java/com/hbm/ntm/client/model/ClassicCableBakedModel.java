package com.hbm.ntm.client.model;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.block.HbmEnergyNodeBlock;
import com.hbm.ntm.client.obj.LegacyClassicCableGeometry;
import com.hbm.ntm.client.obj.LegacyTexturedQuadRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.ChunkRenderTypeSet;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;

/** Six-neighbor RenderCableClassic geometry; cached for vanilla's chunk/item buffers. */
public final class ClassicCableBakedModel extends BakedModelWrapper<BakedModel> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(HbmNtm.MOD_ID,
            "block/legacy_blocks/red_cable_classic");
    private final boolean inventory;
    private final Map<Integer, List<BakedQuad>> quads = new ConcurrentHashMap<>();

    public ClassicCableBakedModel(BakedModel original, boolean inventory) {
        super(original);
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
        int mask = inventory ? 51 : state == null ? 0
                : (state.getValue(HbmEnergyNodeBlock.EAST) ? 32 : 0)
                | (state.getValue(HbmEnergyNodeBlock.WEST) ? 16 : 0)
                | (state.getValue(HbmEnergyNodeBlock.UP) ? 8 : 0)
                | (state.getValue(HbmEnergyNodeBlock.DOWN) ? 4 : 0)
                | (state.getValue(HbmEnergyNodeBlock.SOUTH) ? 2 : 0)
                | (state.getValue(HbmEnergyNodeBlock.NORTH) ? 1 : 0);
        return quads.computeIfAbsent(mask, key -> {
            var collector = new LegacyStaticQuadCollector(false, false);
            var pose = new PoseStack();
            if (inventory) {
                pose.translate(.5D, .5D, .5D);
                pose.scale(1.25F, 1.25F, 1.25F);
                pose.translate(-.5D, -.5D, -.5D);
            }
            LegacyClassicCableGeometry.render(key, inventory, LegacyTexturedQuadRenderer.blockSprite(TEXTURE),
                    pose, collector, 0, 0);
            return collector.quads();
        });
    }

    @Override public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean leftHand) {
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
