package com.hbm.ntm.client.obj;

import com.google.gson.JsonObject;
import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.util.Objects;
import java.util.zip.InflaterInputStream;
import com.hbm.ntm.internal.xz.SingleXZInputStream;

/** Immutable triangle-loop attributes. All decompression and delta expansion runs during resource prepare. */
final class MeshFrames {
    private static final String FORMAT = "hbm-meshframes-v3";
    private static final String DEFLATE_FORMAT = "hbm-meshframes-v2";
    private static final String LEGACY = "zlib-le-float32-triangle-loops-pos3-normal3-uv2";
    private static final int XZ_MEMORY_LIMIT_KIB = 10 * 1024;

    // Each block shares an attribute-to-track lookup. Each state owns one row of decoded floats.
    record Frame(int[] indices, float[] values) {
        int vertices() { return indices.length / 8; }
        float get(int component) { return values[indices[component]]; }
    }

    static Frame[] read(JsonObject geometry, InputStream source) throws IOException {
        String format = geometry.has("format") ? geometry.get("format").getAsString() : LEGACY;
        if (LEGACY.equals(format)) return readLegacy(geometry, source.readAllBytes());
        boolean xz = FORMAT.equals(format);
        if ((!xz && !DEFLATE_FORMAT.equals(format))
                || new DataInputStream(source).readInt() != (xz ? 0x484d4633 : 0x484d4632))
            throw new IOException("Unsupported HBM mesh frames: " + format);
        try (InputStream stream = xz ? new SingleXZInputStream(new BufferedInputStream(source), XZ_MEMORY_LIMIT_KIB)
                : new InflaterInputStream(source)) {
            // v2 and v3 share the same index map, palette and ZigZag delta stream.
            var data = new MeshInput(stream);
            int total = data.readInt();
            if (total <= 0 || total > 1_000_000 || total != geometry.get("state_count").getAsInt())
                throw new IOException("Invalid mesh state count");
            Frame[] states = new Frame[total];
            for (int remaining = total; remaining > 0;) {
                int size = data.readInt();
                int vertices = data.readInt();
                int tracks = data.readInt();
                int colors = data.readInt();
                if (size <= 0 || size > Math.min(128, remaining) || vertices < 0 || vertices % 3 != 0
                        || (long) vertices * size * 32 > (16 << 20) || tracks < 0 || tracks > vertices * 8
                        || colors < 0 || colors > tracks * size)
                    throw new IOException("Invalid mesh block");
                int[] indices = new int[vertices * 8];
                float[][] rows = new float[size][tracks];
                for (float[] row : rows) {
                    int id = data.readInt();
                    if (id < 0 || id >= total || states[id] != null) throw new IOException("Invalid mesh state ID");
                    states[id] = new Frame(indices, row);
                }
                for (int component = 0; component < 8; component++) {
                    int track = 0;
                    for (int i = component; i < indices.length; i += 8) {
                        track += delta(data);
                        indices[i] = Objects.checkIndex(track, tracks);
                    }
                }
                float[] palette = new float[colors];
                int bits = 0;
                for (int i = 0; i < colors; i++) {
                    bits += delta(data); // Intentional uint32 wrap, including the sign bit of zero.
                    palette[i] = Float.intBitsToFloat(bits);
                }
                int[] first = new int[tracks];
                int rank = 0;
                for (int track = 0; track < tracks; track++) {
                    rank += delta(data);
                    first[track] = rank;
                    rows[0][track] = palette[rank];
                }
                for (int track = 0; track < tracks; track++) {
                    int value = first[track];
                    for (int i = 1; i < size; i++) {
                        value += delta(data);
                        rows[i][track] = palette[value];
                    }
                }
                remaining -= size;
            }
            if (data.read() != -1) throw new IOException("Trailing mesh data");
            return states;
        }
    }

    private static int readInt(DataInputStream data) throws IOException {
        return Integer.reverseBytes(data.readInt());
    }

    private static int delta(MeshInput data) throws IOException {
        int value = 0;
        for (int shift = 0; shift <= 28; shift += 7) {
            int next = data.readUnsignedByte();
            if (shift == 28 && next > 15) throw new IOException("Mesh delta overflow");
            value |= (next & 127) << shift;
            if (next < 128) return (value >>> 1) ^ -(value & 1);
        }
        throw new IOException("Invalid mesh delta");
    }

    /** Buffered byte reads for the varint-heavy stream on the resource worker. */
    private static final class MeshInput {
        private final InputStream source;
        private final byte[] buffer = new byte[32 * 1024];
        private int position;
        private int length;

        MeshInput(InputStream source) { this.source = source; }

        int read() throws IOException {
            if (position == length) {
                int count = source.read(buffer);
                if (count < 0) return -1;
                position = 0;
                length = count;
            }
            return buffer[position++] & 255;
        }

        int readUnsignedByte() throws IOException {
            int value = read();
            if (value < 0) throw new EOFException("Truncated mesh frame data");
            return value;
        }

        int readInt() throws IOException {
            return readUnsignedByte() | readUnsignedByte() << 8
                    | readUnsignedByte() << 16 | readUnsignedByte() << 24;
        }
    }

    private static Frame[] readLegacy(JsonObject geometry, byte[] bytes) throws IOException {
        var entries = geometry.getAsJsonArray("states");
        Frame[] states = new Frame[entries.size()];
        var identity = new java.util.HashMap<Integer, int[]>();
        for (int i = 0; i < states.length; i++) {
            var pair = entries.get(i).getAsJsonArray();
            int offset = pair.get(0).getAsInt(), size = pair.get(1).getAsInt();
            Objects.checkFromIndexSize(offset, size, bytes.length);
            try (var data = new DataInputStream(new BufferedInputStream(new InflaterInputStream(
                    new ByteArrayInputStream(bytes, offset, size))))) {
                int count = readInt(data);
                if (count < 0 || count % 3 != 0 || count > (16 << 20) / 32)
                    throw new IOException("Invalid legacy mesh frame " + i);
                float[] values = new float[count * 8];
                for (int j = 0; j < values.length; j++) values[j] = Float.intBitsToFloat(readInt(data));
                if (data.read() != -1) throw new IOException("Trailing legacy mesh data");
                states[i] = new Frame(identity.computeIfAbsent(values.length,
                        length -> java.util.stream.IntStream.range(0, length).toArray()), values);
            }
        }
        return states;
    }

    private MeshFrames() { }
}
