package com.hbm.ntm.resources;

import com.google.gson.JsonParser;
import com.hbm.ntm.internal.xz.SingleXZInputStream;
import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.AbstractPackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.IoSupplier;
import org.jetbrains.annotations.Nullable;

/** Original resource IDs backed by byte-identical files in this mod's own pack. */
public final class ResourceAliasPack extends AbstractPackResources {
    public static final String MANIFEST = "META-INF/hbm-resource-aliases.json";
    private static final String PACKED_ROOT = "META-INF/hbm-models/";
    private static final byte[] METADATA = ("{\"pack\":{\"pack_format\":15,"
            + "\"description\":{\"translate\":\"pack.hbm_ntm_rebirth.resource_aliases\"}}}").getBytes(StandardCharsets.UTF_8);
    private final Map<String, NavigableMap<String, Path>> namespaces;
    private final ObjModelViews modelViews;

    /** The resolver opens this mod's physical files, never another resource pack's override. */
    public ResourceAliasPack(String id, Map<String, NavigableMap<String, Path>> index) {
        this(id, index, ObjModelViews.empty());
    }

    public ResourceAliasPack(String id, Map<String, NavigableMap<String, Path>> index, ObjModelViews modelViews) {
        super(id, true);
        this.namespaces = index;
        this.modelViews = modelViews;
        for (String namespace : modelViews.namespaces()) {
            var aliases = index.get(namespace);
            if (aliases != null && modelViews.entries(namespace).keySet().stream().anyMatch(aliases::containsKey)) {
                throw new IllegalArgumentException("OBJ view and resource alias overlap");
            }
        }
    }

    public static Map<String, NavigableMap<String, Path>> readIndex(Path manifest,
            Function<String, Path> resolve) throws IOException {
        var root = JsonParser.parseString(Files.readString(manifest, StandardCharsets.UTF_8)).getAsJsonObject();
        if (root.get("version").getAsInt() != 1) {
            throw new IOException("Unsupported resource alias manifest: " + manifest);
        }
        Map<String, NavigableMap<String, Path>> index = new HashMap<>();
        Set<String> sources = new HashSet<>();
        Set<String> aliases = new HashSet<>();
        for (var element : root.getAsJsonArray("groups")) {
            var group = element.getAsJsonObject();
            String source = checkedName(group.get("source").getAsString());
            if (!sources.add(source)) {
                throw new IOException("Duplicate resource alias source: " + source);
            }
            Path file = resolve.apply(source);
            if (!Files.isRegularFile(file)) {
                throw new IOException("Missing resource alias source: " + source);
            }
            for (var entry : group.getAsJsonArray("aliases")) {
                String alias = checkedName(entry.getAsString());
                if (!aliases.add(alias) || alias.equals(source)) {
                    throw new IOException("Duplicate resource alias: " + alias);
                }
                String[] parts = alias.split("/", 3);
                index.computeIfAbsent(parts[1], ignored -> new TreeMap<>()).put(parts[2], file);
            }
        }
        if (root.has("packed")) for (var entry : root.getAsJsonArray("packed")) {
            String name = checkedName(entry.getAsString());
            Path file = resolve.apply(PACKED_ROOT + name + ".xz");
            if (!aliases.add(name) || !Files.isRegularFile(file)) {
                throw new IOException("Missing or duplicated packed model: " + name);
            }
            String[] parts = name.split("/", 3);
            index.computeIfAbsent(parts[1], ignored -> new TreeMap<>()).put(parts[2], file);
        }
        if (sources.stream().anyMatch(aliases::contains)) {
            throw new IOException("Resource alias chains are not supported");
        }
        Map<String, NavigableMap<String, Path>> immutable = new HashMap<>();
        index.forEach((namespace, entries) -> immutable.put(namespace,
                java.util.Collections.unmodifiableNavigableMap(entries)));
        return Map.copyOf(immutable);
    }

    private static String checkedName(String name) throws IOException {
        if (!name.matches("assets/[a-z0-9_.-]+/[a-z0-9_./-]+")
                || java.util.Arrays.stream(name.split("/", -1))
                        .anyMatch(part -> part.isEmpty() || part.equals(".") || part.equals(".."))) {
            throw new IOException("Invalid resource alias path: " + name);
        }
        return name;
    }

    // A fresh, bounded stream for each reader. Only our internal payloads use XZ.
    // The resource manager still selects overrides at the original OBJ/JSON ID.
    private static InputStream open(Path file, ResourceLocation id) throws IOException {
        if (!file.getFileName().toString().endsWith(".xz")
                || !file.endsWith(PACKED_ROOT + "assets/" + id.getNamespace() + "/" + id.getPath() + ".xz")) {
            return Files.newInputStream(file);
        }
        var source = new BufferedInputStream(Files.newInputStream(file));
        try {
            return new SingleXZInputStream(source, 1024);
        } catch (IOException | RuntimeException | Error failure) {
            source.close();
            throw failure;
        }
    }

    @Override
    @Nullable
    public IoSupplier<InputStream> getRootResource(String... elements) {
        return elements.length == 1 && PACK_META.equals(elements[0])
                ? () -> new ByteArrayInputStream(METADATA) : null;
    }

    @Override
    @Nullable
    public IoSupplier<InputStream> getResource(PackType type, ResourceLocation location) {
        if (type != PackType.CLIENT_RESOURCES) {
            return null;
        }
        var entries = namespaces.get(location.getNamespace());
        Path file = entries == null ? null : entries.get(location.getPath());
        if (file != null) return () -> open(file, location);
        var views = modelViews.entries(location.getNamespace());
        var view = views == null ? null : views.get(location.getPath());
        return view == null ? null : () -> modelViews.open(view);
    }

    @Override
    public void listResources(PackType type, String namespace, String path, ResourceOutput output) {
        if (type != PackType.CLIENT_RESOURCES) {
            return;
        }
        var entries = namespaces.get(namespace);
        String prefix = path.isEmpty() ? "" : path + "/";
        if (entries != null) {
            for (var entry : entries.tailMap(prefix, true).entrySet()) {
                if (!entry.getKey().startsWith(prefix)) break;
                ResourceLocation id = new ResourceLocation(namespace, entry.getKey());
                output.accept(id, () -> open(entry.getValue(), id));
            }
        }
        var views = modelViews.entries(namespace);
        if (views != null) {
            for (var entry : views.tailMap(prefix, true).entrySet()) {
                if (!entry.getKey().startsWith(prefix)) break;
                output.accept(new ResourceLocation(namespace, entry.getKey()), () -> modelViews.open(entry.getValue()));
            }
        }
    }

    @Override
    public Set<String> getNamespaces(PackType type) {
        if (type != PackType.CLIENT_RESOURCES) return Set.of();
        Set<String> result = new HashSet<>(namespaces.keySet());
        result.addAll(modelViews.namespaces());
        return Set.copyOf(result);
    }

    @Override
    public boolean isHidden() {
        return true;
    }

    @Override
    public void close() {
        // Each returned stream is independently owned by its caller; the mod owns the file system.
    }
}
