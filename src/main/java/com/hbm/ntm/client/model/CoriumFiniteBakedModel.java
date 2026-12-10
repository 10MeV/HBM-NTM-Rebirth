package com.hbm.ntm.client.model;

import com.hbm.ntm.block.LegacyCoriumFiniteBlock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.ChunkRenderTypeSet;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Forge 1.7.10 RenderBlockFluid geometry baked once into the normal solid chunk mesh. */
public final class CoriumFiniteBakedModel implements BakedModel {
    private static final ModelProperty<List<BakedQuad>> SURFACE = new ModelProperty<>();
    private static final float OFFSET = 0.001F;
    private final TextureAtlasSprite still;
    private final TextureAtlasSprite flowing;
    private final ItemTransforms transforms;

    public CoriumFiniteBakedModel(TextureAtlasSprite still, TextureAtlasSprite flowing, ItemTransforms transforms) {
        this.still = still;
        this.flowing = flowing;
        this.transforms = transforms;
    }

    @Override
    public @NotNull ModelData getModelData(@NotNull BlockAndTintGetter level, @NotNull BlockPos pos,
            @NotNull BlockState state, @NotNull ModelData data) {
        if (!(state.getBlock() instanceof LegacyCoriumFiniteBlock block)) return data;
        float center = block.getRenderHeight(level, pos);
        float nw = center, sw = center, se = center, ne = center;
        if (center != 1) {
            float w = block.getRenderHeight(level, pos.west());
            float e = block.getRenderHeight(level, pos.east());
            float n = block.getRenderHeight(level, pos.north());
            float s = block.getRenderHeight(level, pos.south());
            nw = LegacyCoriumFiniteBlock.averageRenderHeight(
                    block.getRenderHeight(level, pos.north().west()), w, n, center);
            sw = LegacyCoriumFiniteBlock.averageRenderHeight(
                    w, block.getRenderHeight(level, pos.south().west()), s, center);
            se = LegacyCoriumFiniteBlock.averageRenderHeight(
                    s, e, block.getRenderHeight(level, pos.south().east()), center);
            ne = LegacyCoriumFiniteBlock.averageRenderHeight(
                    n, block.getRenderHeight(level, pos.north().east()), e, center);
        }
        int visible = 0;
        for (Direction face : Direction.values()) {
            BlockState neighbor = level.getBlockState(pos.relative(face));
            if (!neighbor.is(block) && (face == Direction.UP || !neighbor.isSolidRender(level, pos.relative(face)))) {
                visible |= 1 << face.ordinal();
            }
        }
        var flow = block.getFlowVector(level, pos);
        float angle = flow.x == 0 && flow.z == 0 ? -1000F : (float) (Math.atan2(flow.z, flow.x) - Math.PI / 2);
        return data.derive().with(SURFACE, build(nw, sw, se, ne, visible, angle)).build();
    }

    private List<BakedQuad> build(float nw, float sw, float se, float ne, int visible, float angle) {
        List<BakedQuad> quads = new ArrayList<>(11);
        if ((visible & 1 << Direction.UP.ordinal()) != 0) {
            nw -= OFFSET; sw -= OFFSET; se -= OFFSET; ne -= OFFSET;
            TextureAtlasSprite sprite = angle < -999 ? still : flowing;
            float[] uv;
            if (angle < -999) uv = new float[]{0, 0, 0, 16, 16, 16, 16, 0};
            else {
                float x = (float) Math.sin(angle) * 4, z = (float) Math.cos(angle) * 4;
                uv = new float[]{8-z-x, 8-z+x, 8-z+x, 8+z+x, 8+z+x, 8+z-x, 8+z-x, 8-z-x};
            }
            add(quads, Direction.UP, sprite, new float[]{0,nw,0, 0,sw,1, 1,se,1, 1,ne,0}, uv, true);
        }
        if ((visible & 1 << Direction.DOWN.ordinal()) != 0) {
            add(quads, Direction.DOWN, still, new float[]{0,OFFSET,1, 0,OFFSET,0, 1,OFFSET,0, 1,OFFSET,1},
                    new float[]{0,16, 0,0, 16,0, 16,16}, false);
        }
        side(quads, visible, Direction.NORTH, 0,nw,OFFSET, 1,ne,OFFSET);
        side(quads, visible, Direction.SOUTH, 1,se,1-OFFSET, 0,sw,1-OFFSET);
        side(quads, visible, Direction.WEST, OFFSET,sw,1, OFFSET,nw,0);
        side(quads, visible, Direction.EAST, 1-OFFSET,ne,0, 1-OFFSET,se,1);
        return List.copyOf(quads);
    }

    private void side(List<BakedQuad> quads, int visible, Direction face,
            float x1, float y1, float z1, float x2, float y2, float z2) {
        if ((visible & 1 << face.ordinal()) == 0) return;
        add(quads, face, flowing, new float[]{x1,y1,z1, x2,y2,z2, x2,0,z2, x1,0,z1},
                new float[]{0,(1-y1)*8, 8,(1-y2)*8, 8,8, 0,8}, true);
    }

    private static void add(List<BakedQuad> quads, Direction face, TextureAtlasSprite sprite,
            float[] xyz, float[] uv, boolean doubleSided) {
        int[] vertices = new int[32];
        int normal = (face.getStepX() * 127 & 255) | (face.getStepY() * 127 & 255) << 8
                | (face.getStepZ() * 127 & 255) << 16;
        for (int i = 0; i < 4; i++) {
            int offset = i * 8;
            vertices[offset] = Float.floatToRawIntBits(xyz[i * 3]);
            vertices[offset + 1] = Float.floatToRawIntBits(xyz[i * 3 + 1]);
            vertices[offset + 2] = Float.floatToRawIntBits(xyz[i * 3 + 2]);
            vertices[offset + 3] = -1;
            vertices[offset + 4] = Float.floatToRawIntBits(sprite.getU(uv[i * 2]));
            vertices[offset + 5] = Float.floatToRawIntBits(sprite.getV(uv[i * 2 + 1]));
            vertices[offset + 7] = normal;
        }
        quads.add(new BakedQuad(vertices, -1, face, sprite, true));
        if (doubleSided) {
            int[] reverse = new int[32];
            for (int i = 0; i < 4; i++) System.arraycopy(vertices, ((4 - i) & 3) * 8, reverse, i * 8, 8);
            quads.add(new BakedQuad(reverse, -1, face, sprite, true));
        }
    }

    @Override
    public @NotNull List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side,
            @NotNull RandomSource random, @NotNull ModelData data, @Nullable RenderType type) {
        if (side != null || type != null && type != RenderType.solid()) return List.of();
        List<BakedQuad> quads = data.get(SURFACE);
        if (quads != null) return quads;
        float height = state == null ? 0.875F : (state.getValue(LegacyCoriumFiniteBlock.LEVEL) + 1) / 5F * 0.875F;
        return build(height, height, height, height, 63, -1000);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random) {
        return getQuads(state, side, random, ModelData.EMPTY, null);
    }

    @Override public boolean useAmbientOcclusion() { return false; }
    @Override public boolean isGui3d() { return false; }
    @Override public boolean usesBlockLight() { return true; }
    @Override public boolean isCustomRenderer() { return false; }
    @Override public TextureAtlasSprite getParticleIcon() { return still; }
    @Override public ItemTransforms getTransforms() { return transforms; }
    @Override public ItemOverrides getOverrides() { return ItemOverrides.EMPTY; }
    @Override public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
        return ChunkRenderTypeSet.of(RenderType.solid());
    }
}
