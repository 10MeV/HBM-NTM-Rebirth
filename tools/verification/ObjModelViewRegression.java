import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import com.hbm.ntm.resources.ObjModelViews;
import com.hbm.ntm.resources.ResourceAliasPack;
import java.io.InputStream;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipFile;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraftforge.resource.PathPackResources;

/** Actual Minecraft resource resolution against both production jars, including reload and overrides. */
public final class ObjModelViewRegression {
    private static int checks;
    private static volatile long consumed;
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
        checks++;
    }

    public static void main(String[] args) throws Exception {
        Path release = Path.of(args[0]), baseline = Path.of(args[1]);
        try (var currentFs = FileSystems.newFileSystem(release);
             var oldFs = FileSystems.newFileSystem(baseline)) {
            Path current = currentFs.getPath("/"), old = oldFs.getPath("/");
            var aliases = ResourceAliasPack.readIndex(current.resolve(ResourceAliasPack.MANIFEST), current::resolve);
            var views = ObjModelViews.read(current.resolve(ObjModelViews.MANIFEST), current::resolve);
            JsonArray definitions = JsonParser.parseString(Files.readString(current.resolve(ObjModelViews.MANIFEST)))
                    .getAsJsonObject().getAsJsonArray("views");
            List<ResourceLocation> ids = new ArrayList<>();
            try (var manager = new MultiPackResourceManager(PackType.CLIENT_RESOURCES, List.of(
                    new ResourceAliasPack("aliases", aliases, views), new PathPackResources("mod", true, current)))) {
                for (var element : definitions) {
                    var view = element.getAsJsonObject();
                    String name = view.get("resource").getAsString();
                    ResourceLocation id = id(name);
                    ids.add(id);
                    check(!Files.exists(current.resolve(name)), "Only canonical geometry is stored: " + name);
                    check(Arrays.equals(read(manager, id), Files.readAllBytes(old.resolve(name))), "All OBJ bytes match: " + name);
                    check(manager.getResourceStack(id).size() == 1, "Exactly one model resource layer");
                    check(manager.listResources("models/block", location -> location.equals(id)).containsKey(id), "Prefix enumeration");
                    check(!manager.listResources("models/bloc", location -> location.equals(id)).containsKey(id), "Prefix boundary");
                    try (InputStream a = manager.getResource(id).orElseThrow().open();
                         InputStream b = manager.getResource(id).orElseThrow().open()) {
                        check(a != b && Arrays.equals(a.readAllBytes(), b.readAllBytes()), "Independent model streams");
                    }
                    check(Arrays.equals(Files.readAllBytes(current.resolve(view.get("source").getAsString())),
                            Files.readAllBytes(old.resolve(view.get("source").getAsString()))), "Canonical model unchanged");
                }
                verifyOverrides(current, old, aliases, views, definitions);
            }
            for (int reload = 0; reload < 3; reload++) {
                var reloaded = ObjModelViews.read(current.resolve(ObjModelViews.MANIFEST), current::resolve);
                try (var manager = new MultiPackResourceManager(PackType.CLIENT_RESOURCES, List.of(
                        new ResourceAliasPack("reload", aliases, reloaded), new PathPackResources("mod", true, current)))) {
                    for (ResourceLocation id : ids) {
                        check(Arrays.equals(read(manager, id), Files.readAllBytes(old.resolve("assets/" + id.getNamespace() + "/" + id.getPath()))),
                                "Reload preserves model bytes " + id);
                    }
                }
            }
            verifyPortableSources(current, old, definitions);
            verifyConcurrentAndBoundedCache(current, old, definitions);
            benchmark(current, old, aliases, ids);
            System.out.println("OBJ_MODEL_VIEW_REGRESSION PASS views=" + ids.size() + " checks=" + checks);
        }
    }

    private static void verifyPortableSources(Path current, Path old, JsonArray definitions) throws Exception {
        Path fixture = Files.createTempDirectory("hbm-model-lf-checkout-");
        try {
            for (var element : definitions) {
                var view = element.getAsJsonObject();
                String name = view.get("source").getAsString();
                Path source = fixture.resolve(name);
                Files.createDirectories(source.getParent());
                Files.writeString(source, Files.readString(current.resolve(name)).replace("\r\n", "\n"));
            }
            var views = ObjModelViews.read(current.resolve(ObjModelViews.MANIFEST), fixture::resolve);
            for (var element : definitions) {
                String name = element.getAsJsonObject().get("resource").getAsString();
                ResourceLocation id = id(name);
                try (var stream = views.open(views.entries(id.getNamespace()).get(id.getPath()))) {
                    check(Arrays.equals(stream.readAllBytes(), Files.readAllBytes(old.resolve(name))),
                            "LF canonical checkout preserves complete view bytes " + name);
                }
            }
        } finally { removeFixture(fixture); }
    }

    private static void verifyConcurrentAndBoundedCache(Path current, Path old, JsonArray definitions) throws Exception {
        var views = ObjModelViews.read(current.resolve(ObjModelViews.MANIFEST), current::resolve);
        var executor = java.util.concurrent.Executors.newFixedThreadPool(8);
        try {
            List<java.util.concurrent.Callable<Boolean>> tasks = new ArrayList<>();
            for (int repetition = 0; repetition < 3; repetition++) for (var element : definitions) {
                String name = element.getAsJsonObject().get("resource").getAsString();
                ResourceLocation id = id(name);
                tasks.add(() -> {
                    try (var stream = views.open(views.entries(id.getNamespace()).get(id.getPath()))) {
                        return Arrays.equals(stream.readAllBytes(), Files.readAllBytes(old.resolve(name)));
                    }
                });
            }
            for (var result : executor.invokeAll(tasks)) check(result.get(), "Concurrent model preparation retains bytes");
        } finally { executor.shutdownNow(); }
        var largest = definitions.asList().stream().map(value -> value.getAsJsonObject())
                .max(Comparator.comparingInt(value -> value.get("bytes").getAsInt())).orElseThrow();
        JsonArray repeated = new JsonArray();
        long total = 0;
        for (int i = 0; total < 32L * 1024 * 1024; i++) {
            var value = largest.deepCopy();
            value.addProperty("resource", "assets/hbm_ntm_rebirth/models/block/cache_fixture_" + i + ".obj");
            repeated.add(value);
            total += value.get("bytes").getAsInt();
        }
        Path fixture = Files.createTempDirectory("hbm-model-cache-budget-");
        try {
            var json = new com.google.gson.JsonObject();
            json.addProperty("version", 1);
            json.add("views", repeated);
            Path manifest = fixture.resolve("views.json");
            Files.writeString(manifest, json.toString());
            var bounded = ObjModelViews.read(manifest, current::resolve);
            var entries = bounded.entries("hbm_ntm_rebirth");
            var first = entries.firstEntry();
            byte[] expected = Files.readAllBytes(old.resolve(largest.get("resource").getAsString()));
            try (var retained = bounded.open(first.getValue())) {
                for (var view : entries.values()) {
                    try (var stream = bounded.open(view)) {
                        check(Arrays.equals(stream.readAllBytes(), expected), "Cache eviction preserves view bytes");
                    }
                }
                check(Arrays.equals(retained.readAllBytes(), expected), "Eviction does not invalidate active streams");
                try (var reopened = bounded.open(first.getValue())) {
                    check(Arrays.equals(reopened.readAllBytes(), expected), "Evicted view can prepare again");
                }
            }
            var budget = ObjModelViews.class.getDeclaredField("cachedBytes");
            budget.setAccessible(true);
            check(budget.getInt(bounded) <= 16 * 1024 * 1024, "Prepared-model byte cache remains within 16 MiB");
        } finally { removeFixture(fixture); }
    }

    private static void removeFixture(Path fixture) throws Exception {
        try (var files = Files.walk(fixture)) {
            for (Path file : files.sorted(Comparator.reverseOrder()).toList()) Files.delete(file);
        }
    }

    private static void verifyOverrides(Path current, Path old,
            Map<String, java.util.NavigableMap<String, Path>> aliases, ObjModelViews views, JsonArray definitions) throws Exception {
        Path override = Files.createTempDirectory("hbm-model-view-overrides-");
        try {
            var definition = definitions.get(0).getAsJsonObject();
            String viewName = definition.get("resource").getAsString(), sourceName = definition.get("source").getAsString();
            Path source = override.resolve(sourceName), view = override.resolve(viewName);
            Files.createDirectories(source.getParent());
            Files.createDirectories(view.getParent());
            Files.writeString(source, "# user canonical override\n");
            try (var manager = new MultiPackResourceManager(PackType.CLIENT_RESOURCES, List.of(
                    new ResourceAliasPack("views", aliases, views), new PathPackResources("mod", true, current),
                    new PathPackResources("user", false, override)))) {
                check(new String(read(manager, id(sourceName))).contains("user canonical"), "Canonical user override applies");
                check(Arrays.equals(read(manager, id(viewName)), Files.readAllBytes(old.resolve(viewName))),
                        "Canonical override does not change independent block view");
                Files.writeString(view, "# user block override\n");
                check(new String(read(manager, id(viewName))).contains("user block"), "Block user override applies");
                check(manager.getResourceStack(id(viewName)).size() == 2, "Stack retains user and builtin model");
                check(manager.listResources("models", id -> id.equals(id(viewName))).containsKey(id(viewName)), "Override enumeration");
                Files.delete(source);
                check(Arrays.equals(read(manager, id(sourceName)), Files.readAllBytes(old.resolve(sourceName))),
                        "Block override does not change canonical model");
            }
        } finally {
            try (var files = Files.walk(override)) {
                for (Path file : files.sorted(Comparator.reverseOrder()).toList()) Files.delete(file);
            }
        }
    }

    private static void benchmark(Path current, Path old,
            Map<String, java.util.NavigableMap<String, Path>> aliases, List<ResourceLocation> ids) throws Exception {
        long[] before = new long[7], after = new long[7], coldBefore = new long[7], coldAfter = new long[7];
        for (int iteration = 0; iteration < 9; iteration++) {
            try (var original = new MultiPackResourceManager(PackType.CLIENT_RESOURCES,
                    List.of(new PathPackResources("old", true, old)));
                 var shared = new MultiPackResourceManager(PackType.CLIENT_RESOURCES,
                    List.of(new ResourceAliasPack("views", aliases,
                            ObjModelViews.read(current.resolve(ObjModelViews.MANIFEST), current::resolve)),
                            new PathPackResources("mod", true, current)))) {
                long a, b;
                if ((iteration & 1) == 0) { a = readAll(original, ids); b = readAll(shared, ids); }
                else { b = readAll(shared, ids); a = readAll(original, ids); }
                if (iteration >= 2) { coldBefore[iteration - 2] = a; coldAfter[iteration - 2] = b; }
                if ((iteration & 1) == 0) { a = readAll(original, ids); b = readAll(shared, ids); }
                else { b = readAll(shared, ids); a = readAll(original, ids); }
                if (iteration >= 2) { before[iteration - 2] = a; after[iteration - 2] = b; }
            }
        }
        for (long[] times : List.of(before, after, coldBefore, coldAfter)) Arrays.sort(times);
        System.out.println("OBJ_MODEL_READ_BENCHMARK views=" + ids.size()
                + " baselineColdMedianMs=" + coldBefore[3] / 1e6 + " sharedColdMedianMs=" + coldAfter[3] / 1e6
                + " baselineWarmMedianMs=" + before[3] / 1e6 + " sharedWarmMedianMs=" + after[3] / 1e6);
    }

    private static long readAll(MultiPackResourceManager manager, List<ResourceLocation> ids) throws Exception {
        long start = System.nanoTime(), bytes = 0;
        for (ResourceLocation id : ids) bytes += read(manager, id).length;
        consumed = bytes;
        return System.nanoTime() - start;
    }

    private static ResourceLocation id(String resource) {
        String[] parts = resource.split("/", 3);
        return new ResourceLocation(parts[1], parts[2]);
    }

    private static byte[] read(MultiPackResourceManager manager, ResourceLocation id) throws Exception {
        try (var stream = manager.getResource(id).orElseThrow().open()) { return stream.readAllBytes(); }
    }
}
