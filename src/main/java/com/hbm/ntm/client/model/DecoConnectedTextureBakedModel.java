package com.hbm.ntm.client.model;

import com.hbm.ntm.block.LegacyDecoCtBlock;
import com.hbm.ntm.block.LegacyNtmGlassBlock;
import com.hbm.ntm.block.RedWireCoatedCt;
import java.util.List;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.ChunkRenderTypeSet;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Source-layer chunk model using the shared legacy CT fragment baker, without a block entity. */
public final class DecoConnectedTextureBakedModel extends RedWireCoatedBakedModel {
    private static final ModelProperty<RedWireCoatedCt.Data> CONNECTIONS = new ModelProperty<>();
    private final RenderType renderType;

    public DecoConnectedTextureBakedModel(TextureAtlasSprite base, TextureAtlasSprite ct,
            TextureAtlasSprite particle, ItemTransforms transforms, ResourceLocation id, RenderType renderType) {
        super(base, ct, particle, transforms, CONNECTIONS, id);
        this.renderType = renderType;
    }

    @Override
    public @NotNull ModelData getModelData(@NotNull BlockAndTintGetter level, @NotNull BlockPos pos,
            @NotNull BlockState state, @NotNull ModelData data) {
        RedWireCoatedCt.Data connections = RedWireCoatedCt.compute(level, pos, state,
                (other, own) -> own.getBlock() instanceof LegacyDecoCtBlock deco ? deco.connectsTo(other)
                        : own.getBlock() instanceof LegacyNtmGlassBlock && other.is(own.getBlock()));
        // RenderBlocksCT uses the normal block face visibility rule, independently
        // of its texture connections (different opaque neighbors also hide faces).
        int visible = 0;
        for (Direction face : Direction.values()) {
            if (Block.shouldRenderFace(state, level, pos, face, pos.relative(face))) visible |= 1 << face.ordinal();
        }
        return data.derive().with(CONNECTIONS, new RedWireCoatedCt.Data(visible, connections.down(),
                connections.up(), connections.north(), connections.south(), connections.west(), connections.east())).build();
    }

    @Override
    public @NotNull List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side,
            @NotNull RandomSource random, @NotNull ModelData data, @Nullable RenderType type) {
        if (type != null && type != renderType) return List.of();
        return super.getQuads(state, side, random, data, null);
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(@NotNull BlockState state, @NotNull RandomSource random,
            @NotNull ModelData data) {
        return ChunkRenderTypeSet.of(renderType);
    }
}
