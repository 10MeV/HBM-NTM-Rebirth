package com.hbm.ntm.client.obj;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.joml.Matrix4f;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** ColladaLoader/AnimatedModel's rigid-node scene and matrix animation, using the shared mesh backend. */
public final class LegacyColladaModel {
    private final ResourceLocation source;
    private final ResourceLocation texture;
    private final int clipLength;
    private volatile Scene scene;

    public LegacyColladaModel(ResourceLocation source, ResourceLocation texture, int clipLength) {
        this.source = source;
        this.texture = texture;
        this.clipLength = clipLength;
    }

    /** Prepare contains no live model mutation or GL calls. */
    public Prepared prepare(ResourceManager resources) throws IOException {
        try (InputStream stream = resources.open(source)) {
            return parse(stream);
        }
    }

    Prepared parse(InputStream stream) throws IOException {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            Element root = factory.newDocumentBuilder().parse(stream).getDocumentElement();
            Map<String, LegacyWavefrontModel.PreparedMesh> meshes = new LinkedHashMap<>();
            for (Element geometry : children(first(root, "library_geometries"), "geometry")) {
                Element mesh = first(geometry, "mesh");
                float[] positions = {}, normals = {}, uv = {};
                List<Integer> indices = new ArrayList<>();
                for (Element section : children(mesh, null)) {
                    String id = section.getAttribute("id");
                    if (id.endsWith("mesh-positions")) positions = floats(first(section, "float_array"));
                    else if (id.endsWith("mesh-normals")) normals = floats(first(section, "float_array"));
                    else if (id.endsWith("mesh-map-0")) uv = floats(first(section, "float_array"));
                    else if (section.getTagName().equals("triangles")) {
                        for (String token : words(first(section, "p"))) indices.add(Integer.parseInt(token));
                    }
                }
                if (positions.length != 0) meshes.put(geometry.getAttribute("id"),
                        LegacyWavefrontModel.prepareTriangleMesh(source, geometry.getAttribute("id"),
                                positions, normals, uv, indices.stream().mapToInt(Integer::intValue).toArray(), true));
            }
            List<SceneNode> nodes = new ArrayList<>();
            Element visualScene = children(first(root, "library_visual_scenes"), null).get(0);
            for (Element node : children(visualScene, null)) {
                if (node.getElementsByTagName("instance_geometry").getLength() > 0) nodes.add(node(node));
            }
            Map<String, Keyframe[]> animations = new LinkedHashMap<>();
            int frameCount = 0;
            for (Element animation : children(first(root, "library_animations"), "animation")) {
                Keyframe[] keys = null;
                for (Element track : children(animation, null)) {
                    String id = track.getAttribute("id");
                    if (id.endsWith("transform")) {
                        float[] matrices = output(track);
                        if (matrices.length % 16 != 0) throw new IOException("Invalid animation matrix count: " + id);
                        keys = new Keyframe[matrices.length / 16];
                        for (int i = 0; i < keys.length; i++) {
                            float[] matrix = java.util.Arrays.copyOfRange(matrices, i * 16, i * 16 + 16);
                            keys[i] = Keyframe.from(matrix);
                        }
                    } else if (id.endsWith("hide_viewport")) {
                        if (keys == null) throw new IOException("Hidden track before transform: " + id);
                        float[] hidden = output(track);
                        for (int i = 0; i < hidden.length; i++) keys[i].hidden = hidden[i] > 0;
                    }
                }
                if (keys != null) {
                    animations.put(animation.getAttribute("name"), keys);
                    frameCount = keys.length; // Source uses the last object's common frame count.
                }
            }
            if (nodes.isEmpty() || meshes.isEmpty() || frameCount == 0) throw new IOException("Incomplete Collada scene: " + source);
            return new Prepared(List.copyOf(nodes), Map.copyOf(meshes), Map.copyOf(animations), frameCount);
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("Unable to parse legacy Collada " + source, e);
        }
    }

    /** Called after the shared backend's reload invalidation. Meshes already contain prepared CPU triangles. */
    public void apply(Prepared prepared) {
        Map<String, LegacyWavefrontModel> meshes = new LinkedHashMap<>();
        prepared.meshes.forEach((id, mesh) -> meshes.put(id,
                LegacyWavefrontModel.fromPreparedMesh(source, texture, mesh)));
        scene = new Scene(prepared, Map.copyOf(meshes));
    }

    /** Source STAY/reverse sampling; elapsed time is clamped at the clip end. */
    public void renderAnimated(long elapsedMillis, boolean reverse, PoseStack pose, MultiBufferSource buffer,
            int light, int overlay) {
        Scene current = scene;
        if (current == null) return;
        long elapsed = Math.max(0, Math.min(clipLength, elapsedMillis));
        if (reverse) elapsed = clipLength - elapsed;
        float frame = (float) elapsed / clipLength * (current.data.frameCount - 1);
        int first = (int) frame;
        int next = Math.min(first + 1, current.data.frameCount - 1);
        for (SceneNode node : current.data.nodes) renderNode(node, current, first, next, frame - first, pose, buffer, light, overlay);
    }

    private void renderNode(SceneNode node, Scene current, int first, int next, float fraction,
            PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
        pose.pushPose();
        boolean hidden = false;
        if (node.transform != null) {
            Keyframe[] keys = current.data.animations.get(node.name);
            if (keys != null) {
                Keyframe from = keys[Math.min(first, keys.length - 1)];
                Keyframe to = keys[Math.min(next, keys.length - 1)];
                hidden = from.hidden;
                multiply(pose, from.interpolate(to, fraction));
            } else {
                multiply(pose, node.transform);
            }
        }
        LegacyWavefrontModel mesh = current.meshes.get(node.geometry);
        if (mesh != null && !hidden) mesh.renderAll(texture, pose, buffer, light, overlay,
                LegacyTexturedRenderMode.TRANSLUCENT_DEPTH_WRITE);
        // Hidden nodes do not hide children in the source AnimatedModel.
        for (SceneNode child : node.children) renderNode(child, current, first, next, fraction, pose, buffer, light, overlay);
        pose.popPose();
    }

    private static void multiply(PoseStack pose, Matrix4f transform) {
        pose.mulPoseMatrix(transform);
        pose.last().normal().mul(new Matrix3f(transform).invert().transpose());
    }

    private static SceneNode node(Element element) throws IOException {
        Matrix4f transform = null;
        String geometry = "";
        List<SceneNode> children = new ArrayList<>();
        for (Element child : children(element, null)) {
            if (child.getAttribute("sid").equals("transform")) {
                float[] values = floats(child);
                if (values.length != 16) throw new IOException("Invalid bind matrix");
                transform = new Matrix4f().set(values).transpose(); // ColladaLoader.flipMatrix.
            } else if (child.getTagName().equals("instance_geometry")) {
                geometry = child.getAttribute("url").substring(1);
            } else if (child.getElementsByTagName("instance_geometry").getLength() > 0) {
                children.add(node(child));
            }
        }
        return new SceneNode(element.getAttribute("name"), geometry, transform, List.copyOf(children));
    }

    private static float[] output(Element track) throws IOException {
        String id = null;
        for (Element input : children(first(track, "sampler"), null)) {
            if (input.getAttribute("semantic").equals("OUTPUT")) id = input.getAttribute("source").substring(1);
        }
        for (Element child : children(track, null)) {
            if (child.getAttribute("id").equals(id)) return floats(first(child, "float_array"));
        }
        throw new IOException("Missing animation OUTPUT: " + id);
    }

    private static Element first(Element parent, String tag) throws IOException {
        Node node = parent.getElementsByTagName(tag).item(0);
        if (!(node instanceof Element element)) throw new IOException("Missing Collada element " + tag);
        return element;
    }

    private static List<Element> children(Element parent, String tag) {
        List<Element> result = new ArrayList<>();
        for (Node child = parent.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child instanceof Element element && (tag == null || element.getTagName().equals(tag))) result.add(element);
        }
        return result;
    }

    private static String[] words(Element element) {
        String text = element.getTextContent().trim();
        return text.isEmpty() ? new String[0] : text.split("\\s+");
    }

    private static float[] floats(Element element) {
        String[] words = words(element);
        float[] values = new float[words.length];
        for (int i = 0; i < values.length; i++) values[i] = Float.parseFloat(words[i]);
        return values;
    }

    public record Prepared(List<SceneNode> nodes, Map<String, LegacyWavefrontModel.PreparedMesh> meshes,
            Map<String, Keyframe[]> animations, int frameCount) { }
    record SceneNode(String name, String geometry, Matrix4f transform, List<SceneNode> children) { }
    private record Scene(Prepared data, Map<String, LegacyWavefrontModel> meshes) { }

    static final class Keyframe {
        final Vector3f translation;
        final Vector3f scale;
        final Quaternionf rotation;
        boolean hidden;

        private Keyframe(Vector3f translation, Vector3f scale, Quaternionf rotation) {
            this.translation = translation;
            this.scale = scale;
            this.rotation = rotation;
        }

        static Keyframe from(float[] raw) {
            Vector3f scale = new Vector3f(length(raw, 0), length(raw, 4), length(raw, 8));
            for (int i = 0; i < 3; i++) {
                raw[i] /= scale.x;
                raw[i + 4] /= scale.y;
                raw[i + 8] /= scale.z;
            }
            Quaternionf rotation = LegacyColladaQuaternion.from(raw);
            return new Keyframe(new Vector3f(raw[3], raw[7], raw[11]), scale, rotation);
        }

        Matrix4f interpolate(Keyframe other, float fraction) {
            Vector3f translation = interpolate(this.translation, other.translation, fraction);
            Vector3f scale = interpolate(this.scale, other.scale, fraction);
            Quaternionf rotation = slerp(this.rotation, other.rotation, fraction);
            // Transform.scale scales rows, before the source overwrites the translation column.
            Matrix4f matrix = new Matrix4f().scaling(scale).rotate(rotation);
            return matrix.setTranslation(translation);
        }

        /** Preserve Transform.slerp, including its near-identical linear branch. */
        private static Quaternionf slerp(Quaternionf from, Quaternionf to, float fraction) {
            double dot = from.x * to.x + from.y * to.y + from.z * to.z + from.w * to.w;
            Quaternionf target = new Quaternionf(to);
            if (dot < 0) {
                target.mul(-1.0F);
                dot = -dot;
            }
            if (dot > 0.9999999D) {
                Quaternionf result = new Quaternionf(from.x + fraction * target.x, from.y + fraction * target.y,
                        from.z + fraction * target.z, from.w + fraction * target.w);
                float inverseLength = 1.0F / (float) Math.sqrt(result.x * result.x + result.y * result.y
                        + result.z * result.z + result.w * result.w);
                return result.mul(inverseLength);
            }
            double theta0 = Math.acos(dot);
            double theta = theta0 * fraction;
            double sinTheta = Math.sin(theta);
            double sinTheta0 = Math.sin(theta0);
            float left = (float) (Math.cos(theta) - dot * sinTheta / sinTheta0);
            float right = (float) (sinTheta / sinTheta0);
            return new Quaternionf(left * from.x + right * target.x, left * from.y + right * target.y,
                    left * from.z + right * target.z, left * from.w + right * target.w);
        }

        private static float length(float[] raw, int offset) {
            return (float) Math.sqrt((double) raw[offset] * raw[offset]
                    + (double) raw[offset + 1] * raw[offset + 1] + (double) raw[offset + 2] * raw[offset + 2]);
        }

        private static Vector3f interpolate(Vector3f from, Vector3f to, float fraction) {
            return new Vector3f((float) (from.x + ((double) to.x - from.x) * fraction),
                    (float) (from.y + ((double) to.y - from.y) * fraction),
                    (float) (from.z + ((double) to.z - from.z) * fraction));
        }
    }
}
