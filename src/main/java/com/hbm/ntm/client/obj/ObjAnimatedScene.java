package com.hbm.ntm.client.obj;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.hbm.ntm.client.anim.LegacyBusAnimation;
import com.hbm.ntm.client.anim.LegacyBusAnimationLoader;
import com.hbm.ntm.client.anim.LegacyBusAnimationSampler;
import com.hbm.ntm.client.anim.LegacyBusAnimationTransforms;
import com.mojang.blaze3d.vertex.PoseStack;
import java.io.Reader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/** Blender's companion visibility/material rails, on the existing BusAnimation and OBJ backend. */
public final class ObjAnimatedScene {
    private final LegacyWavefrontModel model;
    private final LegacyBusAnimationSampler animation;
    private final List<Part> parts;
    private final int duration;
    private final Geometry geometry;
    private final boolean hasTranslucency;

    private ObjAnimatedScene(LegacyWavefrontModel model, LegacyBusAnimation animation, List<Part> parts,
            Map<String, MaterialRail> materials, int duration, Geometry geometry) {
        this.model = model;
        this.animation = new LegacyBusAnimationSampler(animation);
        this.parts = List.copyOf(parts);
        this.hasTranslucency = materials.values().stream().anyMatch(MaterialRail::translucent);
        if (duration <= 0) throw new IllegalArgumentException("Nonpositive animation duration");
        this.duration = duration;
        this.geometry = geometry;
    }

    public static ObjAnimatedScene load(ResourceManager manager, ResourceLocation manifest) {
        return load(manager, manifest, null);
    }

    static ObjAnimatedScene load(ResourceManager manager, ResourceLocation manifest,
            LegacyWavefrontModel.PreparedReload modelReload) {
        try (Reader reader = manager.getResourceOrThrow(manifest).openAsReader()) {
            JsonObject json = new Gson().fromJson(reader, JsonObject.class);
            ResourceLocation modelId = new ResourceLocation(json.get("model").getAsString());
            LegacyWavefrontModel model = ObjAnimatedScenes.model(modelId);
            LegacyBusAnimation animation;
            try (Reader data = manager.getResourceOrThrow(
                    new ResourceLocation(json.get("animation").getAsString())).openAsReader()) {
                JsonObject timeline = new Gson().fromJson(data, JsonObject.class);
                expandSharedTracks(timeline);
                animation = LegacyBusAnimationLoader.load(timeline, 1).get("Cycle");
            }
            if (animation == null) throw new IllegalArgumentException("Missing Cycle animation: " + manifest);
            Map<String, MaterialRail> materials = new LinkedHashMap<>();
            json.getAsJsonObject("materials").entrySet().forEach(entry -> {
                JsonObject rail = entry.getValue().getAsJsonObject();
                List<Frame<Material>> frames = new ArrayList<>();
                ResourceLocation uvResource = rail.has("uv_frames")
                        ? new ResourceLocation(rail.get("uv_frames").getAsString()) : null;
                int frameIndex = 0;
                for (var frame : rail.getAsJsonArray("frames")) {
                    JsonArray pair = frame.getAsJsonArray();
                    frames.add(new Frame<>(pair.get(0).getAsInt(),
                            Material.read(pair.get(1).getAsJsonObject(), frameIndex++)));
                }
                Material interrupted = rail.has("interrupted")
                        ? Material.read(rail.getAsJsonObject("interrupted"), 0) : at(frames, 0);
                materials.put(entry.getKey(), new MaterialRail(List.copyOf(frames), interrupted, uvResource));
            });
            List<Part> parts = new ArrayList<>();
            for (var element : json.getAsJsonArray("parts")) {
                JsonObject part = element.getAsJsonObject();
                List<Frame<Boolean>> visible = new ArrayList<>();
                for (var frame : part.getAsJsonArray("visible")) {
                    JsonArray pair = frame.getAsJsonArray();
                    visible.add(new Frame<>(pair.get(0).getAsInt(), pair.get(1).getAsBoolean()));
                }
                List<Frame<Integer>> geometryFrames = new ArrayList<>();
                if (part.has("geometry_frames")) for (var frame : part.getAsJsonArray("geometry_frames")) {
                    JsonArray pair = frame.getAsJsonArray();
                    geometryFrames.add(new Frame<>(pair.get(0).getAsInt(), pair.get(1).getAsInt()));
                }
                String material = part.get("material").getAsString();
                if (!materials.containsKey(material)) throw new IllegalArgumentException("Unknown material " + material);
                MaterialRail rail = materials.get(material);
                String partName = part.get("name").getAsString();
                LegacyWavefrontModel.PreparedUvFrames uvFrames = null;
                if (rail.uvResource != null) {
                    if (!geometryFrames.isEmpty() || rail.translucent()
                            || !rail.interrupted.uv.equals(LegacyWavefrontModel.UvTransform.DEFAULT)
                            || rail.frames.stream()
                            .anyMatch(frame -> !frame.value.uv.equals(LegacyWavefrontModel.UvTransform.DEFAULT))) {
                        throw new IllegalArgumentException("UV frames require a static opaque OBJ part");
                    }
                    if (modelReload == null) {
                        modelReload = LegacyWavefrontModel.prepareSingleModel(manager, modelId);
                    }
                    uvFrames = AnimatedUvFrames.load(manager, rail.uvResource, modelId, partName,
                            modelReload, rail.frames.size());
                }
                parts.add(new Part(partName, part.get("bus").isJsonNull() ? null : part.get("bus").getAsString(),
                        rail, List.copyOf(visible), List.copyOf(geometryFrames), uvFrames));
            }
            Geometry geometry = null;
            if (json.has("geometry") && !json.get("geometry").isJsonNull()) {
                JsonObject description = json.getAsJsonObject("geometry");
                ResourceLocation resource = new ResourceLocation(description.get("resource").getAsString());
                try (var stream = manager.getResourceOrThrow(resource).open()) {
                    geometry = new Geometry(resource, MeshFrames.read(description, stream));
                }
            }
            return new ObjAnimatedScene(model, animation, parts, materials, json.get("duration_ms").getAsInt(), geometry);
        } catch (Exception error) {
            throw new IllegalStateException("Unable to load animated OBJ scene " + manifest, error);
        }
    }

    public void render(double millis, PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
        renderFrame((int) Math.floorMod((long) millis, duration), false, false, pose, buffer, light, overlay);
    }

    /** Reset all motion and visibility to the starting pose, using optional fault materials. */
    public void renderInterrupted(boolean lampLit, PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
        renderFrame(0, true, lampLit, pose, buffer, light, overlay);
    }

    private void renderFrame(int time, boolean interrupted, boolean lampLit, PoseStack pose,
            MultiBufferSource buffer, int light, int overlay) {
        OrderedAlphaCollector alpha = hasTranslucency ? new OrderedAlphaCollector() : null;
        for (Part part : parts) {
            if (!at(part.visible, time)) continue;
            // Only the emissive fault lamp returns to its unlit starting material. Other
            // fault overrides stay in effect, including the disabled green ready lamp.
            Material material = interrupted && (lampLit || !part.material.interrupted.emissive)
                    ? part.material.interrupted : part.material.sample(time);
            pose.pushPose();
            try {
                if (part.bus != null) LegacyBusAnimationTransforms.apply(pose,
                        animation.sample(part.bus, time));
                int packedLight = material.emissive ? LightTexture.FULL_BRIGHT : light;
                if (part.uvFrames != null) {
                    part.uvFrames.render(material.frameIndex, material.texture, pose, buffer, packedLight, overlay);
                } else if (!part.geometryFrames.isEmpty()) {
                    if (geometry == null) throw new IllegalStateException("Missing mesh frame resource");
                    var mesh = geometry.mesh(at(part.geometryFrames, time));
                    if (material.translucent) alpha.addMesh(mesh, pose, buffer, packedLight, overlay, material.texture);
                    else LegacyWavefrontModel.renderPreparedMeshCached(mesh,
                            material.texture, pose, buffer, packedLight, overlay, LegacyTexturedRenderMode.CUTOUT_NO_CULL,
                            material.uv);
                } else if (material.translucent) alpha.addPart(model, part.name, pose, buffer, packedLight, overlay, material.texture);
                else model.renderPart(part.name, material.texture, pose, buffer, packedLight, overlay,
                        255, 255, 255, 255, false,
                        LegacyTexturedRenderMode.CUTOUT_NO_CULL,
                        material.uv);
                if (!material.translucent && alpha != null) alpha.recordOpaque(pose, buffer, material.texture);
            } finally { pose.popPose(); }
        }
        if (alpha != null) alpha.submit();
    }

    private static <T> T at(List<Frame<T>> frames, int time) {
        int low = 0, high = frames.size() - 1;
        while (low < high) {
            int mid = (low + high + 1) >>> 1;
            if (frames.get(mid).time <= time) low = mid;
            else high = mid - 1;
        }
        return frames.get(low).value;
    }

    /** Expand shared Blender tracks once, before passing the ordinary key arrays to BusAnimation. */
    private static void expandSharedTracks(JsonObject timeline) {
        if (!timeline.has("tracks")) return;
        List<JsonArray> tracks = new ArrayList<>();
        for (var track : timeline.getAsJsonArray("tracks")) {
            if (track.isJsonArray()) {
                tracks.add(track.getAsJsonArray());
                continue;
            }
            JsonArray durations = track.getAsJsonObject().getAsJsonArray("ms");
            JsonArray deltas = track.getAsJsonObject().getAsJsonArray("delta_1e8");
            if (durations.size() != deltas.size()) throw new IllegalArgumentException("Invalid animation track");
            JsonArray keys = new JsonArray();
            long value = 0;
            for (int i = 0; i < durations.size(); i++) {
                value = Math.addExact(value, deltas.get(i).getAsLong());
                JsonArray key = new JsonArray();
                key.add(value / 100_000_000.0);
                key.add(durations.get(i));
                keys.add(key); // LINEAR, AUTO are the loader defaults.
            }
            tracks.add(keys);
        }
        var cycle = timeline.getAsJsonObject("anim").getAsJsonObject("Cycle");
        for (var bus : cycle.entrySet()) {
            for (var channel : bus.getValue().getAsJsonObject().entrySet()) {
                for (var axis : channel.getValue().getAsJsonObject().entrySet()) {
                    axis.setValue(tracks.get(axis.getValue().getAsInt()));
                }
            }
        }
    }

    /** Only prepared draw batches are evicted. Decoded frames live for the entire resource generation. */
    private static final class Geometry {
        private final ResourceLocation resource;
        private final MeshFrames.Frame[] states;
        private final Map<Integer, LegacyWavefrontModel.PreparedMesh> cache = new LinkedHashMap<>(32, .75F, true);

        Geometry(ResourceLocation resource, MeshFrames.Frame[] states) {
            this.resource = resource;
            this.states = states;
        }

        synchronized LegacyWavefrontModel.PreparedMesh mesh(int index) {
            var existing = cache.get(index);
            if (existing != null) return existing;
            MeshFrames.Frame frame = states[index];
            int count = frame.vertices();
            float[] positions = new float[count * 3], normals = new float[count * 3], uv = new float[count * 2];
            int[] indices = new int[count * 3];
            for (int v = 0; v < count; v++) {
                for (int axis = 0; axis < 3; axis++) positions[v * 3 + axis] = frame.get(v * 8 + axis);
                for (int axis = 0; axis < 3; axis++) normals[v * 3 + axis] = frame.get(v * 8 + 3 + axis);
                uv[v * 2] = frame.get(v * 8 + 6);
                uv[v * 2 + 1] = frame.get(v * 8 + 7);
                indices[v * 3] = indices[v * 3 + 1] = indices[v * 3 + 2] = v;
            }
            var mesh = LegacyWavefrontModel.prepareTriangleMesh(resource, "frame_" + index,
                    positions, normals, uv, indices, true);
            cache.put(index, mesh);
            if (cache.size() > 32) cache.remove(cache.keySet().iterator().next());
            return mesh;
        }
    }

    private record Frame<T>(int time, T value) { }
    private record Material(ResourceLocation texture, boolean emissive, boolean translucent, int frameIndex,
                            LegacyWavefrontModel.UvTransform uv) {
        static Material read(JsonObject state, int frameIndex) {
            var uv = LegacyWavefrontModel.UvTransform.DEFAULT;
            if (state.has("atlas_uv")) {
                JsonArray a = state.getAsJsonArray("atlas_uv");
                if (a.size() != 4 || state.get("translucent").getAsBoolean())
                    throw new IllegalArgumentException("Atlas animation requires an opaque material");
                uv = new LegacyWavefrontModel.UvTransform(a.get(0).getAsFloat(), 0, 0, a.get(1).getAsFloat(),
                        a.get(2).getAsFloat(), a.get(3).getAsFloat(), 0);
            }
            return new Material(new ResourceLocation(state.get("texture").getAsString()),
                    state.get("emissive").getAsBoolean(), state.get("translucent").getAsBoolean(), frameIndex, uv);
        }
    }
    private static final class MaterialRail {
        private final List<Frame<Material>> frames;
        private final Material interrupted;
        private final ResourceLocation uvResource;
        private int time = -1;
        private Material sampled;
        MaterialRail(List<Frame<Material>> frames, Material interrupted, ResourceLocation uvResource) {
            this.frames = frames;
            this.interrupted = interrupted;
            this.uvResource = uvResource;
        }
        Material sample(int nextTime) {
            if (sampled == null || time != nextTime) {
                sampled = at(frames, nextTime);
                time = nextTime;
            }
            return sampled;
        }
        boolean translucent() { return interrupted.translucent || frames.stream().anyMatch(frame -> frame.value.translucent); }
    }
    private record Part(String name, String bus, MaterialRail material, List<Frame<Boolean>> visible,
                        List<Frame<Integer>> geometryFrames, LegacyWavefrontModel.PreparedUvFrames uvFrames) { }

}
