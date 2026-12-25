package com.hbm.ntm.client.anim;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hbm.ntm.client.obj.ObjAnimatedScene;
import com.hbm.ntm.resources.ResourceAliasPack;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.TreeSet;

/** Compare two local releases with the current production scene decoder and sampler. */
public final class CompareModelAnimation {
    private record Scene(String animationId, int duration, LegacyBusAnimation cycle) {}

    private static JsonObject read(Path root, ResourceAliasPack pack, ResourceLocation id) throws IOException {
        Path path = root.resolve("assets/" + id.getNamespace() + "/" + id.getPath());
        var virtual = pack.getResource(PackType.CLIENT_RESOURCES, id);
        if (Files.isRegularFile(path) == (virtual != null)) {
            throw new IOException("Missing or duplicated resource " + id);
        }
        try (var input = virtual == null ? Files.newInputStream(path) : virtual.get();
             var reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static Scene load(String jar, ResourceLocation sceneId) throws Exception {
        try (var fs = FileSystems.newFileSystem(Path.of(jar))) {
            Path root = fs.getPath("/");
            Path manifest = root.resolve(ResourceAliasPack.MANIFEST);
            try (var pack = new ResourceAliasPack("animation-check", Files.exists(manifest)
                    ? ResourceAliasPack.readIndex(manifest, root::resolve) : java.util.Map.of())) {
                var scene = read(root, pack, sceneId);
                String id = scene.get("animation").getAsString();
                var timeline = read(root, pack, new ResourceLocation(id));
                // Reuse the actual reload expansion without adding an API to the shipped mod.
                var expand = ObjAnimatedScene.class.getDeclaredMethod("expandSharedTracks", JsonObject.class);
                expand.setAccessible(true);
                expand.invoke(null, timeline);
                var cycle = LegacyBusAnimationLoader.load(timeline, 1).get("Cycle");
                if (cycle == null || cycle.getBusNames().isEmpty()) {
                    throw new IllegalArgumentException("No Cycle buses to sample in " + jar);
                }
                return new Scene(id, scene.get("duration_ms").getAsInt(), cycle);
            }
        }
    }

    private static void compare(double[] a, double[] b, String bus, int millis) {
        for (int i = 0; i < a.length; i++) {
            if (Double.doubleToRawLongBits(a[i]) != Double.doubleToRawLongBits(b[i])) {
                throw new AssertionError(bus + " at " + millis + " ms, component " + i + ": " + a[i] + " vs " + b[i]);
            }
        }
    }

    public static void main(String[] args) throws Exception {
        String[] parts = args[2].split("/", 3);
        if (parts.length != 3 || !parts[0].equals("assets")) {
            throw new IllegalArgumentException("Expected assets/<namespace>/<scene>.scene.json");
        }
        var id = new ResourceLocation(parts[1], parts[2]);
        var old = load(args[0], id);
        var next = load(args[1], id);
        var buses = List.copyOf(old.cycle.getBusNames());
        if (!old.animationId.equals(next.animationId) || old.duration != next.duration
                || old.duration <= 0 || old.duration == Integer.MAX_VALUE
                || old.cycle.getDuration() != next.cycle.getDuration()
                || !buses.equals(List.copyOf(next.cycle.getBusNames()))) {
            throw new AssertionError("Animation ID, scene/track duration or bus order changed");
        }
        var original = new LegacyBusAnimationSampler(old.cycle);
        var candidate = new LegacyBusAnimationSampler(next.cycle);
        double[] a = new double[LegacyBusAnimationTransforms.SIZE], b = a.clone();
        long poses = 0, boundaries = 0;
        for (String bus : buses) {
            var edges = new TreeSet<>(Arrays.asList(-1, 0, old.duration - 1, old.duration, old.duration + 1));
            for (int d = 0; d < LegacyBusAnimationSequence.Dimension.values().length; d++) {
                int t = 0;
                for (var key : old.cycle.getBus(bus).keyframesForSampler(d)) {
                    t = Math.addExact(t, key.duration);
                    if (key.duration == 0) {
                        edges.add(t - 1);
                        edges.add(t);
                        edges.add(Math.addExact(t, 1));
                    }
                }
            }
            for (int t = 0; t <= old.duration; t++) {
                original.sampleInto(bus, t, a);
                candidate.sampleInto(bus, t, b);
                compare(a, b, bus, t);
                poses++;
            }
            for (int t : edges) {
                original.sampleInto(bus, t, a);
                candidate.sampleInto(bus, t, b);
                compare(a, b, bus, t);
                compare(a, old.cycle.getTimedTransformation(bus, t), bus, t);
                compare(a, candidate.sample(bus, t), bus, t);
                compare(a, candidate.sample(bus, t), bus, t); // Repeat the timestamp to hit the cache.
                boundaries++;
            }
        }
        System.out.printf("PASS %s: %d buses, 0..%d ms, %,d poses, %,d raw double values, %,d boundary checks%n",
                old.animationId, buses.size(), old.duration, poses, poses * a.length, boundaries);
    }
}
