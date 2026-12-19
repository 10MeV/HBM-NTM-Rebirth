/*
 * Adapted from the text Forge port of Waterfall.
 * Copyright Waterfall contributors. SPDX-License-Identifier: CC-BY-NC-SA-4.0
 */
package com.hbm.ntm.client.plume.waterfall;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferVertexConsumer;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.nio.Buffer;
import java.nio.ByteBuffer;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.system.MemoryUtil;

import static com.hbm.ntm.client.plume.waterfall.WaterfallConfig.array;

/** Geometry is shared by every template and nozzle, including the last uploaded skin. */
final class PlumeMesh implements AutoCloseable {
    final String[] bones;
    final Matrix4f[] bind;
    private final Matrix4f[] uploaded;
    private final int[] influences;
    private final int[] movingVertices;
    private final float[] movingWeights;
    private final Vector3f movingNormal = new Vector3f();
    private int movingMask, movingCount;
    private ByteBuffer vertices;
    private final VertexFormat.IndexType indexType;
    private final int indexCount;
    private int[] indices;
    private int indexBuffer;
    private final Vector3f scratch = new Vector3f();
    private final Vector3f[] positions, normals, posed, directions;
    private final float[][] uv, colors, weights;
    private final int[][] boneIndices;
    private VertexBuffer buffer;

    PlumeMesh(JsonObject mesh) {
        int size = mesh.getAsJsonArray("positions").size();
        JsonArray names = mesh.getAsJsonArray("bones");
        bones = new String[names == null ? 0 : names.size()];
        bind = new Matrix4f[bones.length];
        uploaded = new Matrix4f[bones.length];
        for (int i = 0; i < bones.length; i++) {
            bones[i] = names.get(i).getAsString();
            bind[i] = new Matrix4f().set(row(mesh, "bindPoses", i, 16, 0)).transpose();
            uploaded[i] = new Matrix4f();
        }
        positions = new Vector3f[size];
        normals = new Vector3f[size];
        uv = new float[size][];
        colors = new float[size][];
        boolean rigid = bones.length == 0;
        weights = new float[rigid ? 0 : size][];
        boneIndices = new int[weights.length][4];
        influences = new int[weights.length];
        boolean paired = !rigid && bones.length <= Integer.SIZE;
        posed = rigid ? positions : new Vector3f[size];
        directions = rigid ? normals : new Vector3f[size];
        for (int i = 0; i < size; i++) {
            positions[i] = new Vector3f(row(mesh, "positions", i, 3, 0));
            normals[i] = new Vector3f(row(mesh, "normals", i, 3, 0));
            uv[i] = row(mesh, "uv", i, 2, 0);
            colors[i] = row(mesh, "colors", i, 4, 1);
            if (!rigid) {
                posed[i] = new Vector3f();
                directions[i] = new Vector3f();
                JsonObject bone = mesh.getAsJsonArray("boneWeights").get(i).getAsJsonObject();
                weights[i] = array(bone.getAsJsonArray("weights"), 4, 0);
                int links = 0;
                for (int k = 0; k < 4; k++) {
                    int joint = bone.getAsJsonArray("indices").get(k).getAsInt();
                    boneIndices[i][k] = joint;
                    if (weights[i][k] > 0 && joint >= 0 && joint < bones.length) {
                        links++;
                        influences[i] |= 1 << joint;
                    }
                }
                paired &= links <= 2 && Integer.bitCount(influences[i]) == links;
            }
        }
        movingVertices = paired ? new int[size] : null;
        movingWeights = paired ? new float[size] : null;
        JsonArray parts = mesh.getAsJsonArray("submeshes");
        int count = 0;
        for (var part : parts) count += part.getAsJsonArray().size();
        indexType = VertexFormat.IndexType.least(size);
        indexCount = count;
        indices = new int[count];
        int cursor = 0;
        for (var part : parts) {
            for (var v : part.getAsJsonArray()) {
                int index = v.getAsInt();
                if (index < 0 || index >= size) throw new IllegalArgumentException("Invalid plume mesh index " + index);
                indices[cursor++] = index;
            }
        }
    }

    private static float[] row(JsonObject mesh, String field, int index, int size, float fallback) {
        JsonArray values = mesh.getAsJsonArray(field);
        return array(index < values.size() ? values.get(index).getAsJsonArray() : null, size, fallback);
    }

    private int changes(Matrix4f[] matrices) {
        int mask = 0;
        for (int i = 0; i < bones.length; i++) {
            if (!uploaded[i].equals(matrices[i])) mask |= 1 << i;
        }
        return mask;
    }

    private void skin(Matrix4f[] matrices, int changes) {
        Vector3f tmp = scratch;
        VertexFormat format = DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL;
        int stride = format.getVertexSize();
        int normal = format.getOffset(3);
        if (vertices != null && movingVertices != null && Integer.bitCount(changes) == 1) {
            int joint = Integer.numberOfTrailingZeros(changes);
            if (movingMask != changes) prepareMovingJoint(matrices, changes, joint);
            Matrix4f transform = matrices[joint];
            for (int v = 0; v < movingCount; v++) {
                int i = movingVertices[v];
                float weight = movingWeights[v];
                Vector3f p = transform.transformPosition(positions[i], tmp).mul(weight).add(posed[i]);
                Vector3f n = transform.transformDirection(normals[i], movingNormal).mul(weight).add(directions[i]);
                pack(i, p, n, stride, normal);
            }
            uploaded[joint].set(transform);
            return;
        }
        movingMask = 0;
        for (int i = 0; i < positions.length; i++) {
            // A change to a tail bone never alters vertices bound only to the throat.
            if (vertices != null && (influences[i] & changes) == 0) continue;
            Vector3f p = posed[i].zero();
            Vector3f n = directions[i].zero();
            boolean influenced = false;
            for (int k = 0; k < 4; k++) {
                float weight = weights[i][k];
                int index = boneIndices[i][k];
                if (weight <= 0 || index < 0 || index >= bones.length) continue;
                Matrix4f transform = matrices[index];
                p.add(transform.transformPosition(positions[i], tmp).mul(weight));
                // Unity uses the linear blend for directions. Authored shock bones can have zero thickness.
                n.add(transform.transformDirection(normals[i], tmp).mul(weight));
                influenced = true;
            }
            if (!influenced) p.set(positions[i]);
            pack(i, p, n, stride, normal);
        }
        for (int i = 0; i < bones.length; i++) uploaded[i].set(matrices[i]);
    }

    // At steady throttle only the random tail bone moves in K05. For one- and two-joint
    // vertices the other summand can be cached without changing any rounding or weights.
    // Reuse the first upload's scratch arrays. A throttle change invalidates this cache.
    private void prepareMovingJoint(Matrix4f[] matrices, int mask, int joint) {
        movingCount = 0;
        for (int i = 0; i < positions.length; i++) {
            if ((influences[i] & mask) == 0) continue;
            Vector3f fixedPosition = posed[i].zero();
            Vector3f fixedDirection = directions[i].zero();
            for (int k = 0; k < 4; k++) {
                float weight = weights[i][k];
                int bone = boneIndices[i][k];
                if (weight <= 0 || bone < 0 || bone >= bones.length) continue;
                if (bone == joint) {
                    movingVertices[movingCount] = i;
                    movingWeights[movingCount++] = weight;
                } else {
                    matrices[bone].transformPosition(positions[i], fixedPosition).mul(weight);
                    matrices[bone].transformDirection(normals[i], fixedDirection).mul(weight);
                }
            }
        }
        movingMask = mask;
    }

    private void pack(int i, Vector3f p, Vector3f n, int stride, int normal) {
        if (n.lengthSquared() > 1e-12F) n.normalize();
        else n.set(normals[i]);
        if (vertices == null) return;
        // Keep UVs, color and padding exactly as packed by the vanilla builder.
        int offset = stride * i;
        vertices.putFloat(offset, p.x).putFloat(offset + 4, p.y).putFloat(offset + 8, p.z);
        offset += normal;
        vertices.put(offset, BufferVertexConsumer.normalIntValue(n.x));
        vertices.put(offset + 1, BufferVertexConsumer.normalIntValue(n.y));
        vertices.put(offset + 2, BufferVertexConsumer.normalIntValue(n.z));
    }

    void bind(BufferBuilder builder, Matrix4f[] matrices) {
        boolean rigid = bones.length == 0;
        int dirty = indexBuffer == 0 ? -1 : changes(matrices);
        if (dirty == 0) {
            buffer.bind();
            return;
        }
        if (!rigid) skin(matrices, dirty);
        builder.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_TEX_COLOR_NORMAL);
        if (vertices != null) {
            builder.putBulkData(vertices.rewind());
        } else {
            // The source already distinguishes UV seams and hard normals. Keep every authored
            // vertex and the exact triangle order, even for skinned shock meshes.
            for (int i = 0; i < posed.length; i++) {
                Vector3f p = posed[i], n = directions[i];
                float[] c = colors[i], t = uv[i];
                builder.vertex(p.x, p.y, p.z).uv(t[0], t[1]).color(c[0], c[1], c[2], c[3])
                        .normal(n.x, n.y, n.z).endVertex();
            }
        }
        if (buffer == null) buffer = new VertexBuffer(rigid ? VertexBuffer.Usage.STATIC : VertexBuffer.Usage.DYNAMIC);
        buffer.bind();
        var rendered = builder.end();
        if (!rigid && vertices == null) {
            ByteBuffer bytes = rendered.vertexBuffer();
            vertices = BufferUtils.createByteBuffer(bytes.remaining()).put(bytes).flip();
        }
        buffer.upload(rendered);
        // VertexBuffer.upload may install vanilla sequential indices. Bind our immutable
        // element buffer to this mesh's VAO after any upload, never to the caller's VAO.
        if (indexBuffer == 0) uploadIndices();
        else GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, indexBuffer);
    }

    private void uploadIndices() {
        ByteBuffer bytes = MemoryUtil.memAlloc(indexCount * indexType.bytes);
        try {
            if (indexType == VertexFormat.IndexType.SHORT) {
                for (int index : indices) bytes.putShort((short) index);
            } else {
                for (int index : indices) bytes.putInt(index);
            }
            indexBuffer = GL15.glGenBuffers();
            if (indexBuffer == 0) throw new IllegalStateException("Cannot allocate plume mesh index buffer");
            GL15.glBindBuffer(GL15.GL_ELEMENT_ARRAY_BUFFER, indexBuffer);
            GL15.glBufferData(GL15.GL_ELEMENT_ARRAY_BUFFER, bytes.flip(), GL15.GL_STATIC_DRAW);
            indices = null;
        } finally {
            MemoryUtil.memFree((Buffer) bytes); // 1.20.1 ships LWJGL 3.3.1.
        }
    }

    void draw() {
        RenderSystem.drawElements(GL11.GL_TRIANGLES, indexCount, indexType.asGLType);
    }

    @Override
    public void close() {
        if (buffer != null) buffer.close();
        if (indexBuffer != 0) GL15.glDeleteBuffers(indexBuffer);
        buffer = null;
        vertices = null;
        indexBuffer = 0;
    }
}
