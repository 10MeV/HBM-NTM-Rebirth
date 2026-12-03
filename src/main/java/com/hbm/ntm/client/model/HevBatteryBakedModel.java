package com.hbm.ntm.client.model;

import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.client.obj.LegacyTexturedQuadRenderer;
import com.hbm.ntm.client.obj.ObjBlockModels;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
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

/** RenderBattery's complete source mesh, captured once for the normal chunk/item buffers. */
public final class HevBatteryBakedModel extends BakedModelWrapper<BakedModel> {
    private final boolean inventory;
    private volatile List<BakedQuad> quads;

    public HevBatteryBakedModel(BakedModel original, boolean inventory) {
        super(original);
        this.inventory = inventory;
    }

    @Override public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random) {
        return getQuads(state, side, random, ModelData.EMPTY, null);
    }

    @Override public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random,
            ModelData data, @Nullable RenderType type) {
        if (side != null || !inventory && type != null && type != RenderType.cutout()) return List.of();
        var cached = quads;
        if (cached == null) {
            var pose = new PoseStack();
            pose.translate(.5D, inventory ? -.125D : 0.0D, .5D);
            if (inventory) pose.scale(3.0F, 3.0F, 3.0F);
            var collector = new LegacyStaticQuadCollector(false, false);
            ObjBlockModels.HEV_BATTERY.renderWithSprite(
                    LegacyTexturedQuadRenderer.blockSprite(HbmNtm.MOD_ID, "block/hev_battery"),
                    pose, collector, 0, 0, 0, 0, 0, !inventory);
            quads = cached = collector.quads();
        }
        return cached;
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
