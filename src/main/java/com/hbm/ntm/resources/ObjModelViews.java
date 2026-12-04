package com.hbm.ntm.resources;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;

/** Source-backed OBJ views. The existing renderers receive their unchanged OBJ input. */
public final class ObjModelViews {
    public static final String MANIFEST = "META-INF/hbm-obj-model-views.json";
    private static final int CACHE_LIMIT = 16 * 1024 * 1024;
    private final Map<String, NavigableMap<String, View>> namespaces;
    private final Map<View, byte[]> cached = new LinkedHashMap<>(256, 0.75F, true);
    private int cachedBytes;

    private ObjModelViews(Map<String, NavigableMap<String, View>> namespaces) {
        this.namespaces = Map.copyOf(namespaces);
    }

    public static ObjModelViews empty() {
        return new ObjModelViews(Map.of());
    }

    /** Resolves physical files from this mod, preserving independent resource-pack overrides. */
    public static ObjModelViews read(Path manifest, Function<String, Path> resolve) throws IOException {
        try (var reader = Files.newBufferedReader(manifest, StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            if (root.get("version").getAsInt() != 1) throw new IOException("Unsupported OBJ views version");
            Map<String, NavigableMap<String, View>> namespaces = new HashMap<>();
            Set<String> resources = new HashSet<>(), sources = new HashSet<>();
            for (var element : root.getAsJsonArray("views")) {
                JsonObject json = element.getAsJsonObject();
                String resource = checkedName(json.get("resource").getAsString());
                String source = checkedName(json.get("source").getAsString());
                if (!resources.add(resource) || resource.equals(source)) throw new IOException("Duplicate OBJ view " + resource);
                sources.add(source);
                Path file = resolve.apply(source);
                if (!Files.isRegularFile(file)) throw new IOException("Missing OBJ view source " + source);
                String[] parts = resource.split("/", 3);
                namespaces.computeIfAbsent(parts[1], ignored -> new TreeMap<>())
                        .put(parts[2], new View(json, file));
            }
            if (sources.stream().anyMatch(resources::contains)) throw new IOException("OBJ view chains are forbidden");
            namespaces.replaceAll((namespace, entries) -> java.util.Collections.unmodifiableNavigableMap(entries));
            return new ObjModelViews(namespaces);
        } catch (IOException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new IOException("Invalid OBJ views manifest " + manifest, exception);
        }
    }

    private static String checkedName(String name) throws IOException {
        if (!name.matches("assets/[a-z0-9_.-]+/models/[a-z0-9_./-]+\\.obj")
                || Arrays.stream(name.split("/", -1)).anyMatch(p -> p.isEmpty() || p.equals(".") || p.equals(".."))) {
            throw new IOException("Invalid OBJ view path " + name);
        }
        return name;
    }

    public Set<String> namespaces() {
        return namespaces.keySet();
    }

    public NavigableMap<String, View> entries(String namespace) {
        return namespaces.get(namespace);
    }

    public boolean contains(String namespace, String path) {
        var entries = namespaces.get(namespace);
        return entries != null && entries.containsKey(path);
    }

    /** Cache is bounded and contains only this installed jar's immutable bytes, never user overrides. */
    public InputStream open(View view) throws IOException {
        byte[] bytes;
        synchronized (cached) { bytes = cached.get(view); }
        if (bytes == null) {
            // Independent models can prepare concurrently. A second caller of
            // this model rechecks its cache after the first preparation finishes.
            synchronized (view) {
                synchronized (cached) { bytes = cached.get(view); }
                if (bytes == null) {
                    bytes = view.project(false);
                    synchronized (cached) {
                        while (cachedBytes + bytes.length > CACHE_LIMIT && !cached.isEmpty()) {
                            var iterator = cached.entrySet().iterator();
                            var eldest = iterator.next();
                            cachedBytes -= eldest.getValue().length;
                            iterator.remove();
                        }
                        cached.put(view, bytes);
                        cachedBytes += bytes.length;
                    }
                }
            }
        }
        return new ByteArrayInputStream(bytes);
    }

    /** Each command references source geometry; literals are restricted to OBJ metadata. */
    public static final class View {
        private final String resource;
        private final Path source;
        private final String sourceHash, outputHash;
        private final int size;
        private final int normalizedSize;
        private final boolean crlf;
        private final Map<Integer, Boolean> endingOverrides;
        private final BigDecimal[] offset;
        private final String vertexFormat;
        private final List<Step> steps;

        private View(JsonObject json, Path source) throws IOException {
            resource = json.get("resource").getAsString();
            this.source = source;
            sourceHash = json.get("source_sha256").getAsString();
            outputHash = json.get("sha256").getAsString();
            if (!sourceHash.matches("[a-f0-9]{64}") || !outputHash.matches("[a-f0-9]{64}")) {
                throw new IOException("Invalid OBJ view hash " + resource);
            }
            size = json.get("bytes").getAsInt();
            if (size < 0 || size > CACHE_LIMIT) throw new IOException("OBJ view size is out of bounds " + resource);
            normalizedSize = json.get("normalized_bytes").getAsInt();
            if (normalizedSize < 0 || normalizedSize > size) throw new IOException("Invalid normalized model size");
            crlf = checkedEnding(json.get("line_ending").getAsString()).length == 2;
            Map<Integer, Boolean> endings = new HashMap<>();
            if (json.has("line_ending_overrides")) {
                for (var element : json.getAsJsonArray("line_ending_overrides")) {
                    var pair = element.getAsJsonArray();
                    int line = pair.get(0).getAsInt();
                    if (line < 0 || endings.put(line, checkedEnding(pair.get(1).getAsString()).length == 2) != null) {
                        throw new IOException("Invalid OBJ line ending override");
                    }
                }
            }
            endingOverrides = Map.copyOf(endings);
            vertexFormat = json.has("vertex_format") ? json.get("vertex_format").getAsString() : "";
            offset = new BigDecimal[3];
            if (!vertexFormat.isEmpty()) {
                if (!Set.of("plain", "fixed6").contains(vertexFormat)
                        || json.getAsJsonArray("vertex_offset").size() != 3) throw new IOException("Invalid vertex view " + resource);
                for (int i = 0; i < 3; i++) offset[i] = new BigDecimal(json.getAsJsonArray("vertex_offset").get(i).getAsString());
            }
            List<Step> commands = new ArrayList<>();
            for (var element : json.getAsJsonArray("steps")) commands.add(Step.read(element.getAsJsonArray()));
            steps = List.copyOf(commands);
        }

        private byte[] project(boolean verify) throws IOException {
            byte[] original = normalizeEndings(Files.readAllBytes(source));
            if (verify && !hash(original).equals(sourceHash)) throw new IOException("OBJ source changed " + source);
            byte[] output = new byte[normalizedSize];
            int cursor = 0;
            for (Step step : steps) {
                if (step.op == 0) {
                    cursor = copy(original, step.first, step.second, output, cursor);
                } else if (step.op == 1) {
                    cursor = copy(step.literal, 0, step.literal.length, output, cursor);
                } else if (step.op == 2) {
                    checkRange(original.length, step.first, step.second);
                    if (vertexFormat.isEmpty() || original[step.first] != 'v' || original[step.first + 1] != ' ') {
                        throw new IOException("Vertex view has no source vertex/transform");
                    }
                    String[] vertex = new String(original, step.first, step.second, StandardCharsets.UTF_8).split(" ");
                    StringBuilder transformed = new StringBuilder("v");
                    for (int i = 0; i < 3; i++) {
                        BigDecimal number = new BigDecimal(vertex[i + 1]).add(offset[i]);
                        String text = vertexFormat.equals("fixed6")
                                ? number.setScale(6, RoundingMode.HALF_EVEN).toPlainString()
                                : number.stripTrailingZeros().toPlainString();
                        transformed.append(' ').append(text);
                    }
                    byte[] value = transformed.toString().getBytes(StandardCharsets.UTF_8);
                    cursor = copy(value, 0, value.length, output, cursor);
                    cursor = copy(step.literal, 0, step.literal.length, output, cursor);
                } else {
                    checkRange(output.length, cursor, 1);
                    output[cursor++] = 'f';
                    for (int i = 0; i < step.ranges.length; i += 2) {
                        checkRange(output.length, cursor, 1);
                        output[cursor++] = ' ';
                        cursor = copy(original, step.ranges[i], step.ranges[i + 1], output, cursor);
                    }
                    cursor = copy(step.literal, 0, step.literal.length, output, cursor);
                }
            }
            if (cursor != normalizedSize) throw new IOException("Normalized model size mismatch " + resource);
            if (size != normalizedSize || !endingOverrides.isEmpty()) {
                byte[] formatted = new byte[size];
                cursor = 0;
                int line = 0, start = 0;
                for (int i = 0; i < output.length; i++) {
                    if (output[i] != '\n') continue;
                    cursor = copy(output, start, i - start, formatted, cursor);
                    if (endingOverrides.getOrDefault(line++, crlf)) {
                        checkRange(formatted.length, cursor, 1);
                        formatted[cursor++] = '\r';
                    }
                    checkRange(formatted.length, cursor, 1);
                    formatted[cursor++] = '\n';
                    start = i + 1;
                }
                cursor = copy(output, start, output.length - start, formatted, cursor);
                if (cursor != size) throw new IOException("Formatted model size mismatch " + resource);
                output = formatted;
            }
            if (verify && !hash(output).equals(outputHash)) {
                throw new IOException("OBJ view differs from recorded model " + resource);
            }
            return output;
        }
    }

    private static void checkRange(int size, int start, int count) throws IOException {
        if (start < 0 || count < 0 || start > size - count) throw new IOException("OBJ source/output byte range out of bounds");
    }

    private static byte[] normalizeEndings(byte[] bytes) {
        int removed = 0;
        for (int i = 0; i + 1 < bytes.length; i++) if (bytes[i] == '\r' && bytes[i + 1] == '\n') removed++;
        if (removed == 0) return bytes;
        byte[] normalized = new byte[bytes.length - removed];
        int cursor = 0;
        for (int i = 0; i < bytes.length; i++) {
            if (bytes[i] != '\r' || i + 1 == bytes.length || bytes[i + 1] != '\n') normalized[cursor++] = bytes[i];
        }
        return normalized;
    }

    private static int copy(byte[] source, int start, int count, byte[] output, int cursor) throws IOException {
        checkRange(source.length, start, count);
        checkRange(output.length, cursor, count);
        System.arraycopy(source, start, output, cursor, count);
        return cursor + count;
    }

    private static byte[] checkedEnding(String value) throws IOException {
        if (!Set.of("", "\n", "\r\n").contains(value)) throw new IOException("Invalid OBJ line ending");
        return value.getBytes(StandardCharsets.UTF_8);
    }

    private record Step(int op, int first, int second, int[] ranges, byte[] literal) {
        static Step read(JsonArray json) throws IOException {
            String command = json.get(0).getAsString();
            return switch (command) {
                case "bytes" -> new Step(0, json.get(1).getAsInt(), json.get(2).getAsInt(), null, null);
                case "text" -> {
                    String text = json.get(1).getAsString();
                    for (String line : text.split("\\r?\\n", -1)) {
                        String value = line.replace("\ufeff", "").trim();
                        if (!(value.isEmpty() || value.startsWith("#")
                                || Set.of("mtllib", "usemtl", "o", "g", "s").contains(value.split("\\s+")[0]))) {
                            throw new IOException("Literal OBJ geometry is forbidden in model views");
                        }
                    }
                    yield new Step(1, 0, 0, null, text.getBytes(StandardCharsets.UTF_8));
                }
                case "vertex_bytes" -> new Step(2, json.get(1).getAsInt(), json.get(2).getAsInt(), null,
                        checkedEnding(json.get(3).getAsString()));
                case "face_bytes" -> {
                    JsonArray pairs = json.get(1).getAsJsonArray();
                    if (pairs.size() < 3) throw new IOException("OBJ face view has fewer than three corners");
                    int[] ranges = new int[pairs.size() * 2];
                    for (int i = 0; i < pairs.size(); i++) {
                        JsonArray pair = pairs.get(i).getAsJsonArray();
                        if (pair.size() != 2) throw new IOException("Invalid OBJ corner byte range");
                        ranges[2 * i] = pair.get(0).getAsInt();
                        ranges[2 * i + 1] = pair.get(1).getAsInt();
                    }
                    yield new Step(3, 0, 0, ranges, checkedEnding(json.get(2).getAsString()));
                }
                default -> throw new IOException("Unknown OBJ view command " + command);
            };
        }
    }

    private static String hash(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new AssertionError(exception);
        }
    }

    /** Gradle materialization uses the same implementation and also verifies both complete hashes. */
    public static void main(String[] args) throws IOException {
        if (args.length != 3) throw new IllegalArgumentException("Expected manifest, resources root, output directory");
        Path root = Path.of(args[1]).toAbsolutePath().normalize();
        Path output = Path.of(args[2]).toAbsolutePath().normalize();
        ObjModelViews views = read(Path.of(args[0]), name -> root.resolve(name).normalize());
        int count = 0;
        for (var entries : views.namespaces.values()) {
            for (View view : entries.values()) {
                Path target = output.resolve(view.resource).normalize();
                if (!target.startsWith(output)) throw new IOException("OBJ output escapes directory");
                Files.createDirectories(target.getParent());
                Files.write(target, view.project(true));
                count++;
            }
        }
        System.out.println("Verified and materialized " + count + " byte-identical OBJ views.");
    }
}
