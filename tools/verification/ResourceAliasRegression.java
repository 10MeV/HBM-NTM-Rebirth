import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hbm.ntm.resources.ResourceAliasPack;
import com.hbm.ntm.resources.ObjModelViews;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipFile;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.MetadataSectionSerializer;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraftforge.resource.PathPackResources;

/** Exercises real Minecraft pack lookup, enumeration, metadata and override ordering against the release jar. */
public final class ResourceAliasRegression {
    private static int checks;
    private static void require(boolean value, String label) {
        if (!value) throw new AssertionError(label);
        checks++;
    }

    public static void main(String[] args) throws Exception {
        Path release = Path.of(args[0]), baseline = Path.of(args[1]);
        Set<String> deleted = new HashSet<>();
        for (var e : JsonParser.parseString(Files.readString(Path.of(args[2]))).getAsJsonArray()) {
            deleted.add(e.getAsJsonObject().get("path").getAsString());
        }
        try (var releaseFs = FileSystems.newFileSystem(release);
             var baselineFs = FileSystems.newFileSystem(baseline)) {
            Path base = releaseFs.getPath("/"), old = baselineFs.getPath("/");
            var index = ResourceAliasPack.readIndex(base.resolve(ResourceAliasPack.MANIFEST), base::resolve);
            var views = Files.isRegularFile(base.resolve(ObjModelViews.MANIFEST))
                    ? ObjModelViews.read(base.resolve(ObjModelViews.MANIFEST), base::resolve) : ObjModelViews.empty();
            int aliases = index.values().stream().mapToInt(java.util.Map::size).sum();
            for (var namespace : index.entrySet()) for (String path : namespace.getValue().keySet()) {
                require(!Files.exists(base.resolve("assets/" + namespace.getKey() + "/" + path)),
                        "Published aliases must be virtual: " + path);
            }
            try (var resources = new MultiPackResourceManager(PackType.CLIENT_RESOURCES, List.of(
                    new ResourceAliasPack("hbm_ntm_rebirth:resource_aliases", index, views),
                    new PathPackResources("mod_resources", true, base)))) {
                int files = 0;
                try (ZipFile original = new ZipFile(baseline.toFile())) {
                    for (var entry : java.util.Collections.list(original.entries())) {
                        String name = entry.getName();
                        if (entry.isDirectory() || !name.startsWith("assets/") || deleted.contains(name)) continue;
                        String[] parts = name.split("/", 3);
                        var id = new ResourceLocation(parts[1], parts[2]);
                        var resource = resources.getResource(id).orElseThrow(() -> new AssertionError("Missing: " + id));
                        try (var actual = resource.open(); var expected = original.getInputStream(entry)) {
                            require(Arrays.equals(expected.readAllBytes(), actual.readAllBytes()), "Resource bytes: " + id);
                        }
                        if (!name.endsWith(".mcmeta")) {
                            require(resources.getResourceStack(id).size() == 1, "Single built-in resource layer: " + id);
                        }
                        if (name.endsWith(".png")) {
                            Path metadata = old.resolve(name + ".mcmeta");
                            JsonObject expected = Files.isRegularFile(metadata)
                                    ? JsonParser.parseString(Files.readString(metadata)).getAsJsonObject() : new JsonObject();
                            for (String section : List.of("animation", "texture")) {
                                var actual = resource.metadata().getSection(serializer(section));
                                require(actual.equals(java.util.Optional.ofNullable(expected.get(section))),
                                        "PNG metadata must stay attached: " + id + " / " + section);
                            }
                        }
                        files++;
                    }
                }
                Set<String> roots = new HashSet<>();
                index.values().forEach(entries -> entries.keySet().forEach(path -> roots.add(path.split("/", 2)[0])));
                Set<ResourceLocation> listed = new HashSet<>();
                roots.forEach(path -> listed.addAll(resources.listResources(path, id -> true).keySet()));
                for (var namespace : index.entrySet()) for (String path : namespace.getValue().keySet()) {
                    require(listed.contains(new ResourceLocation(namespace.getKey(), path)), "Enumerated alias: " + path);
                }
                var textures = resources.listResources("textures", id -> id.getPath().endsWith(".png"));
                for (var namespace : index.entrySet()) for (String path : namespace.getValue().keySet()) {
                    if (path.startsWith("textures/") && path.endsWith(".png")) {
                        require(textures.containsKey(new ResourceLocation(namespace.getKey(), path)), "Atlas/direct texture: " + path);
                    }
                }
                for (String removed : deleted) {
                    String[] parts = removed.split("/", 3);
                    require(resources.getResource(new ResourceLocation(parts[1], parts[2])).isEmpty(), "Excluded manual removed");
                }
                verifyOverrides(base, index);
                require(resources.listResources("textures", id -> true).keySet().stream()
                        .noneMatch(id -> !id.getPath().startsWith("textures/")), "Prefix boundary");
                System.out.println("RELEASE_ALIAS_RESULT files=" + files + " aliases=" + aliases + " checks=" + checks);
            }
            // A reload recreates the pack but retains no opened streams or mutable resource state.
            for (int reload = 0; reload < 3; reload++) {
                try (var pack = new ResourceAliasPack("reload", index)) {
                    for (var namespace : index.entrySet()) for (var entry : namespace.getValue().entrySet()) {
                        var supplier = pack.getResource(PackType.CLIENT_RESOURCES,
                                new ResourceLocation(namespace.getKey(), entry.getKey()));
                        try (var first = supplier.get(); var second = supplier.get()) {
                            require(first != second && first.read() == second.read(), "Independent resource streams");
                        }
                    }
                }
            }
            try (ZipFile packed = new ZipFile(release.toFile())) {
                for (var entry : java.util.Collections.list(packed.entries())) {
                    if (!entry.getName().endsWith(".class")) continue;
                    byte[] bytes = packed.getInputStream(entry).readAllBytes();
                    String pool = new String(bytes, java.nio.charset.StandardCharsets.ISO_8859_1);
                    for (String dev : List.of("com/hbm/ntm/gametest/", "com/hbm/ntm/datagen/", "com/hbm/ntm/development/")) {
                        require(!entry.getName().startsWith(dev) && !pool.contains(dev), "No production linkage to " + dev);
                    }
                }
            }
            if (!Files.isRegularFile(base.resolve(ObjModelViews.MANIFEST))) {
                benchmark(old, base, index);
            }
        }
        System.out.println("RELEASE_ALIAS_REGRESSION PASS checks=" + checks);
    }

    private static MetadataSectionSerializer<com.google.gson.JsonElement> serializer(String section) {
        return new MetadataSectionSerializer<>() {
            public String getMetadataSectionName() { return section; }
            public com.google.gson.JsonElement fromJson(JsonObject json) { return json; }
        };
    }

    private static void verifyOverrides(Path base,
            java.util.Map<String, java.util.NavigableMap<String, Path>> index) throws Exception {
        var entry = index.get("hbm_ntm_rebirth").entrySet().stream()
                .filter(e -> e.getKey().endsWith(".png")).findFirst().orElseThrow();
        var aliasId = new ResourceLocation("hbm_ntm_rebirth", entry.getKey());
        String sourceName = base.relativize(entry.getValue()).toString().replace('\\', '/');
        var sourceId = new ResourceLocation(sourceName.split("/", 3)[1], sourceName.split("/", 3)[2]);
        Path override = Files.createTempDirectory("hbm-alias-resource-pack-");
        try {
            Path alias = override.resolve("assets/" + aliasId.getNamespace() + "/" + aliasId.getPath());
            Path canonical = override.resolve(sourceName);
            alias.getParent().toFile().mkdirs();
            canonical.getParent().toFile().mkdirs();
            Files.write(canonical, new byte[] {11, 22});
            try (var manager = new MultiPackResourceManager(PackType.CLIENT_RESOURCES, List.of(
                    new ResourceAliasPack("aliases", index), new PathPackResources("mod_resources", true, base),
                    new PathPackResources("user", false, override)))) {
                require(Arrays.equals(read(manager, aliasId), Files.readAllBytes(entry.getValue())),
                        "Overriding canonical does not change the independent alias");
                require(Arrays.equals(read(manager, sourceId), new byte[] {11, 22}), "Canonical override");
                Files.write(alias, new byte[] {33, 44});
                require(Arrays.equals(read(manager, aliasId), new byte[] {33, 44}), "User overrides original alias path");
                require(manager.getResourceStack(aliasId).size() == 2, "Alias override resource stack");
                require(manager.listResources("textures", id -> id.equals(aliasId)).containsKey(aliasId), "Override enumeration");
                Path metadata = alias.resolveSibling(alias.getFileName() + ".mcmeta");
                Files.writeString(metadata, "{\"texture\":{\"blur\":true,\"clamp\":true}}");
                require(manager.getResource(aliasId).orElseThrow().metadata().getSection(serializer("texture"))
                        .orElseThrow().getAsJsonObject().get("blur").getAsBoolean(), "User alias metadata override");
                Files.delete(alias);
                require(manager.getResource(aliasId).orElseThrow().metadata().getSection(serializer("texture"))
                        .orElseThrow().getAsJsonObject().get("clamp").getAsBoolean(), "Metadata-only user override");
            }
        } finally {
            try (var paths = Files.walk(override)) {
                for (Path p : paths.sorted(java.util.Comparator.reverseOrder()).toList()) Files.delete(p);
            }
        }
    }

    private static byte[] read(MultiPackResourceManager resources, ResourceLocation id) throws Exception {
        try (var stream = resources.getResource(id).orElseThrow().open()) { return stream.readAllBytes(); }
    }

    private static void benchmark(Path baseline, Path release,
            java.util.Map<String, java.util.NavigableMap<String, Path>> index) throws Exception {
        List<ResourceLocation> ids = index.entrySet().stream()
                .flatMap(ns -> ns.getValue().keySet().stream().map(path -> new ResourceLocation(ns.getKey(), path)))
                .sorted().toList();
        try (var before = new MultiPackResourceManager(PackType.CLIENT_RESOURCES,
                List.of(new PathPackResources("old", true, baseline)));
             var after = new MultiPackResourceManager(PackType.CLIENT_RESOURCES,
                List.of(new ResourceAliasPack("aliases", index), new PathPackResources("new", true, release)))) {
            long[] oldTimes = new long[7], newTimes = new long[7];
            for (int iteration = 0; iteration < 10; iteration++) {
                // Alternate order after warm-up so neither jar is always the
                // first reader of the filesystem cache.
                long first = readAll((iteration & 1) == 0 ? before : after, ids);
                long second = readAll((iteration & 1) == 0 ? after : before, ids);
                if (iteration >= 3) {
                    oldTimes[iteration - 3] = (iteration & 1) == 0 ? first : second;
                    newTimes[iteration - 3] = (iteration & 1) == 0 ? second : first;
                }
            }
            Arrays.sort(oldTimes);
            Arrays.sort(newTimes);
            System.out.println("RELEASE_ALIAS_READ_BENCHMARK resources=" + ids.size()
                    + " baselineMedianMs=" + oldTimes[3] / 1_000_000.0D
                    + " deduplicatedMedianMs=" + newTimes[3] / 1_000_000.0D);
        }
    }

    private static long readAll(MultiPackResourceManager resources, List<ResourceLocation> ids) throws Exception {
        long start = System.nanoTime(), total = 0;
        for (ResourceLocation id : ids) total += read(resources, id).length;
        require(total > 0, "Benchmark actually read bytes");
        return System.nanoTime() - start;
    }
}
