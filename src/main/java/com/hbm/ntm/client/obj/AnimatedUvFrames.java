package com.hbm.ntm.client.obj;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.InflaterInputStream;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/** Decodes each shared tile and prepares every UV frame during resource reload. */
final class AnimatedUvFrames {
    private static final int TILE_SIZE = 32;
    private static final int MAX_FRAMES = 1024;
    private static final int MAX_TILES = 4096;
    private static final int MAX_FRAME_VERTICES = 100_000;
    private static final long MAX_VERTEX_REFERENCES = 4_000_000;

    static LegacyWavefrontModel.PreparedUvFrames load(ResourceManager manager, ResourceLocation resource,
            ResourceLocation model, String part, LegacyWavefrontModel.PreparedReload modelReload,
            int expectedFrames) throws IOException {
        try (var input = new DataInputStream(new BufferedInputStream(
                new InflaterInputStream(manager.getResourceOrThrow(resource).open())))) {
            if (input.readInt() != 0x48555631) throw new IOException("Unsupported UV frame format");
            int frames = input.readInt();
            int tiles = input.readInt();
            int width = input.readInt();
            int height = input.readInt();
            if (frames != expectedFrames || frames < 1 || frames > MAX_FRAMES || tiles < 1 || tiles > MAX_TILES
                    || width < 1 || width > 8192 || height < 1 || height > 8192) {
                throw new IOException("Invalid UV frame dimensions");
            }
            var placements = new ArrayList<List<LegacyWavefrontModel.UvTile.Placement>>(frames);
            for (int i = 0; i < frames; i++) placements.add(new ArrayList<>(tiles));
            int vertexCount = 0;
            for (int tile = 0; tile < tiles; tile++) {
                int vertices = input.readInt();
                if (vertices <= 0 || vertices % 3 != 0 || vertices > MAX_FRAME_VERTICES - vertexCount)
                    throw new IOException("Invalid tile mesh");
                vertexCount += vertices;
                if ((long) vertexCount * frames > MAX_VERTEX_REFERENCES)
                    throw new IOException("UV frame vertex budget exceeded");
                float[] attributes = new float[vertices * 8];
                for (int i = 0; i < attributes.length; i++) {
                    float value = input.readFloat();
                    if (!Float.isFinite(value) || i % 8 >= 6 && (value < 0 || value > TILE_SIZE))
                        throw new IOException("Invalid tile vertex");
                    attributes[i] = value;
                }
                LegacyWavefrontModel.UvTile mesh = new LegacyWavefrontModel.UvTile(attributes);
                int variants = input.readInt();
                if (variants < 1 || variants > frames) throw new IOException("Invalid tile variants");
                int[] frameIds = new int[frames];
                for (int i = 0; i < frames; i++) {
                    int id = input.readUnsignedShort();
                    if (id >= variants) throw new IOException("Unknown UV tile variant");
                    frameIds[i] = id;
                }
                var choices = new LegacyWavefrontModel.UvTile.Placement[variants];
                for (int i = 0; i < variants; i++) {
                    int x = input.readUnsignedShort();
                    int y = input.readUnsignedShort();
                    boolean solid = input.readBoolean();
                    int size = solid ? 1 : TILE_SIZE + 2;
                    if (x + size > width || y + size > height) throw new IOException("UV tile outside atlas");
                    choices[i] = mesh.place(x, y, width, height, solid);
                }
                for (int frame = 0; frame < frames; frame++) placements.get(frame).add(choices[frameIds[frame]]);
            }
            if (input.read() != -1) throw new IOException("Trailing UV frame data");
            var prepared = new LegacyWavefrontModel.PreparedUvFrames(model, part, modelReload, frames);
            for (int frame = 0; frame < frames; frame++) prepared.setFrame(frame, placements.get(frame));
            return prepared;
        }
    }

    private AnimatedUvFrames() { }
}
