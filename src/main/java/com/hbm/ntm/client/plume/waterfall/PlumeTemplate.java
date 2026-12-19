/*
 * Adapted from the text Forge port of Waterfall.
 * Copyright Waterfall contributors. SPDX-License-Identifier: CC-BY-NC-SA-4.0
 */
package com.hbm.ntm.client.plume.waterfall;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import static com.hbm.ntm.client.plume.waterfall.WaterfallConfig.*;

/** Compiled effect trees, shared on the render thread. Only evaluated values enter the draw queue. */
final class PlumeTemplate {
    private static final String ROOT = "waterfall_plumes:waterfall/";
    private static final Map<String, PlumeTemplate> TEMPLATES = new HashMap<>();
    private static final Map<String, Model> MODELS = new HashMap<>();
    private static JsonObject defaults;
    private final Quaternionf direction = new Quaternionf();
    private final float unit;
    private final float flameExtent;
    private final Effect[] effects;
    private final Map<String, Input> inputs = new HashMap<>();
    private final Input throttle, atmosphere, ignition;
    private final Input[] noise;
    private final Matrix4f nozzle = new Matrix4f();

    static PlumeTemplate find(String code) throws IOException {
        PlumeTemplate cached = TEMPLATES.get(code);
        if (cached != null) return cached;
        // Nominal radii measured with source expansion modifiers at throttle = atmosphereDepth = 1.
        PlumeTemplate template = switch (code) {
            case "K13" -> new PlumeTemplate("kerolox-upper-2", .7F);
            // Full throttle at atmosphereDepth=1 (unit-length source cylinder).
            // K05 wisp: start 2 + length 15. H06 tailPlume: 22. Heat volumes are longer.
            case "K05" -> new PlumeTemplate("kerolox-lower-5", .55F, 17);
            case "K06" -> new PlumeTemplate("kerolox-lower-5-film-cooled", .55F);
            case "M01" -> new PlumeTemplate("methalox-lower-raptor-1", .5983F);
            case "M03" -> new PlumeTemplate("methalox-upper-raptor-1", .58F);
            case "M06" -> new PlumeTemplate("methalox-upper-2", .772F);
            case "H05" -> new PlumeTemplate("hydrolox-rs25-1", .6F);
            case "H06" -> new PlumeTemplate("hydrolox-rs25-2", .58F, 22);
            case "G01" -> new PlumeTemplate("hypergolic-udmh-nto-lower-1", .5983F);
            case "G05" -> new PlumeTemplate("hypergolic-irfna-udmh-upper-1", .636F);
            default -> throw new IllegalArgumentException("Unknown Waterfall template " + code);
        };
        TEMPLATES.put(code, template);
        return template;
    }

    static void close() {
        MODELS.values().forEach(m -> m.meshes.values().forEach(PlumeMesh::close));
        MODELS.clear();
        TEMPLATES.clear();
        defaults = null;
        stockAssets = true;
    }

    private PlumeTemplate(String name, float radius) throws IOException {
        this(name, radius, 0);
    }

    private PlumeTemplate(String name, float radius, float flameExtent) throws IOException {
        this.flameExtent = flameExtent;
        if (defaults == null) defaults = read(ROOT + "shader_defaults.json");
        JsonObject template = read(ROOT + "templates/waterfall-" + name + ".json");
        unit = .5F / radius;
        if (template.has("sourceExhaustDirection")) {
            float[] axis = array(template.getAsJsonArray("sourceExhaustDirection"), 3, 0);
            direction.rotationTo(new Vector3f(axis), new Vector3f(0, 0, 1));
        }
        throttle = input("throttle");
        atmosphere = input("atmosphereDepth");
        ignition = input("Ignition");
        for (JsonElement def : template.getAsJsonArray("controllerDefinitions")) {
            JsonObject node = def.getAsJsonObject();
            if (value(node, "linkedTo", "").equals("random")) input(value(node, "name", "")).configure(node);
        }
        List<Effect> list = new ArrayList<>();
        int index = 0;
        for (JsonObject effect : children(template.getAsJsonObject("root"), "EFFECT")) {
            JsonObject cfg = child(effect, "MODEL");
            String path = value(cfg, "path", "");
            // Diagnostic point lights in text never emit geometry or change world lighting.
            if (!path.isEmpty() && !path.endsWith("fx-point-light")) {
                String resource = template.getAsJsonObject("modelResources").get(path).getAsString();
                Model model = MODELS.get(resource);
                if (model == null) {
                    model = new Model(read(resource));
                    MODELS.put(resource, model);
                }
                list.add(new Effect(effect, cfg, model, path, template.getAsJsonObject("textureResources"), index));
            }
            index++;
        }
        effects = list.toArray(Effect[]::new);
        noise = inputs.values().stream().filter(i -> i != throttle && i != atmosphere && i != ignition)
                .toArray(Input[]::new);
    }

    private Input input(String name) {
        return inputs.computeIfAbsent(name, Input::new);
    }

    static float lengthScale(float power) {
        return 0.42F + 0.58F * power;
    }

    void evaluate(PlumeBatch batch, Matrix4f transform, float diameter, float power, float expansion,
                  float age, long seed, long frame, double seconds, float fullLength) {
        float width = diameter * unit;
        if (fullLength > 0 && flameExtent > 0 && expansion == 0) {
            // Preserve the lip diameter at every throttle. The native curves continue to
            // control light, shock spacing and turbulence inside this common envelope.
            float length = fullLength * lengthScale(power);
            nozzle.set(transform).scale(width, width, length / flameExtent).rotate(direction);
        } else {
            nozzle.set(transform).scale(width).rotate(direction);
        }
        throttle.value = power;
        atmosphere.value = 1 - expansion;
        ignition.value = Math.max(0, Math.min(1, 1 - age));
        for (Input i : noise) i.sample(seed, frame, seconds);
        for (Effect effect : effects) effect.submit(batch, seed);
    }

    private static final class Input {
        final int hash;
        boolean perlin, fixedSeed;
        float min, scale = 1, speed, seed, value;

        Input(String name) {
            hash = name.hashCode();
            // Host-module input domains recovered by text from the referenced curves.
            min = name.equals("Random2") || name.equals("Random4") ? -.5F : 0;
        }

        void configure(JsonObject node) {
            perlin = value(node, "noiseType", "random").equals("perlin");
            if (perlin) {
                fixedSeed = !Boolean.parseBoolean(value(node, "randomSeed", "true"));
                min = number(node, "minimum", 0);
                scale = number(node, "scale", 1) - min;
                speed = number(node, "speed", 1);
                seed = number(node, "seed", 0);
            } else {
                float[] range = numbers(value(node, "range", "-1,1"), 2, 0);
                min = range[0];
                scale = range[1] - min;
            }
        }

        void sample(long emitter, long frame, double seconds) {
            long base = emitter ^ hash;
            if (perlin) {
                float start = fixedSeed ? seed : random(base) * 1000;
                float angle = random(base + 3) * (float) Math.PI;
                value = perlin(start + (float) seconds * (float) Math.cos(angle) * speed,
                        start + (float) seconds * (float) Math.sin(angle) * speed) * scale + min;
            } else {
                value = min + scale * (random(base ^ frame * 0x9E3779B97F4A7C15L) * .5F + .5F);
            }
        }
    }

    private static final class Model {
        final JsonObject data;
        final Map<String, PlumeMesh> meshes = new HashMap<>();

        Model(JsonObject data) {
            this.data = data;
        }

        void collect(JsonObject json, Node parent, Map<String, Node> nodes) {
            String name = json.get("name").getAsString();
            Node node = new Node(json, parent);
            nodes.put(name, node);
            if (json.has("mesh")) {
                node.mesh = meshes.computeIfAbsent(name, k -> new PlumeMesh(json.getAsJsonObject("mesh")));
                node.raw = data.getAsJsonArray("materials").get(json.getAsJsonArray("materials").get(0).getAsInt()).getAsJsonObject();
            }
            for (JsonElement child : json.getAsJsonArray("children")) collect(child.getAsJsonObject(), node, nodes);
        }
    }

    private static final class Node {
        final Node parent;
        final Matrix4f world = new Matrix4f();
        final float[] parameters = new float[6];
        final float[] base = new float[6];
        Quaternionf rotation;
        PlumeMesh mesh;
        JsonObject raw;
        PlumeMaterial material;
        Node[] bones;

        Node(JsonObject data, Node parent) {
            this.parent = parent;
            System.arraycopy(array(data.getAsJsonArray("position"), 3, 0), 0, base, 0, 3);
            System.arraycopy(array(data.getAsJsonArray("scale"), 3, 1), 0, base, 3, 3);
            float[] q = array(data.getAsJsonArray("rotation"), 4, 0);
            rotation = new Quaternionf(q[0], q[1], q[2], q[3]);
        }

        void update() {
            if (parent == null) world.identity();
            else world.set(parent.world);
            world.translate(parameters[0], parameters[1], parameters[2]).rotate(rotation)
                    .scale(parameters[3], parameters[4], parameters[5]);
        }
    }

    private record Modifier(Input source, Input noise, float randomness, String operation,
                            Curve[] curves, float[] target, int offset) {
        void apply() {
            float jitter = noise == null ? 0 : noise.value * randomness;
            for (int i = 0; i < curves.length; i++) {
                int k = offset + i;
                target[k] = combine(target[k], curves[i].sample(source.value) + jitter, operation);
            }
        }
    }

    private final class Effect {
        final Node[] nodes;
        final Modifier[] modifiers;
        final Matrix4f inverse = new Matrix4f();

        Effect(JsonObject effect, JsonObject cfg, Model model, String path, JsonObject resources, int index) {
            Map<String, Node> tree = new LinkedHashMap<>();
            model.collect(model.data.getAsJsonObject("root"), null, tree);
            nodes = tree.values().toArray(Node[]::new);
            Node root = nodes[0];
            tree.put(path + "(Clone)", root);
            System.arraycopy(numbers(value(cfg, "positionOffset", ""), 3, 0), 0, root.base, 0, 3);
            System.arraycopy(numbers(value(cfg, "scaleOffset", ""), 3, 1), 0, root.base, 3, 3);
            root.rotation = unityEuler(numbers(value(cfg, "rotationOffset", ""), 3, 0));
            for (JsonObject mat : children(cfg, "MATERIAL")) {
                String target = value(mat, "transform", "");
                Node node = tree.get(target);
                node.material = new PlumeMaterial(mat, node.raw, model.data, resources, defaults,
                        ((long) index << 32) ^ target.hashCode());
                node.bones = new Node[node.mesh.bones.length];
                for (int i = 0; i < node.bones.length; i++) node.bones[i] = tree.get(node.mesh.bones[i]);
            }
            List<JsonObject> operations = children(effect, null);
            // Bind all curve destinations before allocating snapshots, including unused legacy properties.
            for (JsonObject mod : operations) {
                Node node = tree.get(value(mod, "transformName", ""));
                if (node == null || node.material == null) continue;
                switch (mod.get("type").getAsString()) {
                    case "FLOATMODIFIER" -> node.material.index(value(mod, "floatName", ""), 1);
                    case "COLORMODIFIER" -> node.material.index(value(mod, "colorName", ""), 4);
                }
            }
            for (Node node : nodes) if (node.material != null) node.material.finish();
            List<Modifier> changes = new ArrayList<>();
            for (JsonObject mod : operations) {
                String type = mod.get("type").getAsString();
                if (!type.endsWith("MODIFIER")) continue;
                Node node = tree.get(value(mod, "transformName", ""));
                if (node == null) continue;
                String[] names;
                int offset;
                switch (type) {
                    case "POSITIONMODIFIER", "SCALEMODIFIER" -> {
                        names = new String[]{"xCurve", "yCurve", "zCurve"};
                        offset = type.equals("POSITIONMODIFIER") ? 0 : 3;
                    }
                    case "FLOATMODIFIER" -> {
                        names = new String[]{"floatCurve"};
                        offset = node.material.index(value(mod, "floatName", ""), 1);
                    }
                    case "COLORMODIFIER" -> {
                        names = new String[]{"rCurve", "gCurve", "bCurve", "aCurve"};
                        offset = node.material.index(value(mod, "colorName", ""), 4);
                    }
                    default -> throw new IllegalArgumentException("Unsupported Waterfall modifier " + type);
                }
                Curve[] curves = new Curve[names.length];
                for (int i = 0; i < names.length; i++) curves[i] = Curve.parse(child(mod, names[i]));
                boolean jitter = Boolean.parseBoolean(value(mod, "useRandomness", "false"));
                float[] target = names.length == 3 ? node.parameters : node.material.values;
                changes.add(new Modifier(input(value(mod, "controllerName", "")),
                        jitter ? input(value(mod, "randomnessController", "random")) : null,
                        number(mod, "randomnessScale", 1), value(mod, "combinationType", "REPLACE"), curves,
                        target, offset));
            }
            modifiers = changes.toArray(Modifier[]::new);
        }

        void submit(PlumeBatch batch, long seed) {
            for (Node node : nodes) {
                System.arraycopy(node.base, 0, node.parameters, 0, 6);
                if (node.material != null) node.material.reset(seed);
            }
            for (Modifier mod : modifiers) mod.apply();
            for (Node node : nodes) node.update();
            for (Node node : nodes) {
                PlumeMaterial mat = node.material;
                if (mat == null || !mat.visible()) continue;
                if (node.bones.length != 0) {
                    if (node.world.determinant() == 0) continue;
                    inverse.set(node.world).invert();
                }
                int count = mat.copies();
                float offset = 0, length = mat.length(), stretch = count > 1 ? mat.stretch() : 1;
                for (int i = 0; i < count; i++) {
                    PlumeBatch.Draw draw = batch.enqueue(mat, node.mesh, nozzle, node.world, i, offset);
                    for (int b = 0; b < node.bones.length; b++) {
                        draw.skin[b].set(inverse).mul(node.bones[b].world).mul(node.mesh.bind[b]);
                    }
                    length *= stretch;
                    offset += length;
                }
            }
        }
    }
}
