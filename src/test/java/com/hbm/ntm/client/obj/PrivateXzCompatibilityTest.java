package com.hbm.ntm.client.obj;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.module.ModuleFinder;
import java.lang.module.ResolutionException;
import java.lang.reflect.InvocationTargetException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HashSet;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

/** Run main with before.jar, after.jar, gson.jar, output directory, and optional real DH jar. */
public final class PrivateXzCompatibilityTest {
    public static void main(String[] args) throws Exception {
        Path before = Path.of(args[0]), after = Path.of(args[1]), gson = Path.of(args[2]);
        Path output = Files.createDirectories(Path.of(args[3]));
        Path upstream = output.resolve("xz-1.10.jar");
        try (var archive = new JarFile(before.toFile())) {
            var nested = archive.stream().filter(e -> e.getName().startsWith("META-INF/jarjar/")
                    && e.getName().endsWith("/xz-1.10.jar")).findFirst().orElseThrow();
            try (var input = archive.getInputStream(nested)) {
                Files.copy(input, upstream, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        }
        try (var archive = new JarFile(after.toFile())) {
            var entries = archive.stream().toList();
            check(entries.stream().noneMatch(e -> e.getName().startsWith("org/tukaani/")), "public XZ package");
            check(entries.stream().noneMatch(e -> e.getName().startsWith("META-INF/jarjar/")), "nested module");
            check(entries.stream().anyMatch(e -> e.getName().equals(
                    "com/hbm/ntm/internal/xz/SingleXZInputStream.class")), "missing private decoder");
            for (var entry : entries) {
                if (!entry.getName().startsWith("com/hbm/ntm/internal/xz/") || !entry.getName().endsWith(".class")) continue;
                try (var input = archive.getInputStream(entry)) {
                    String constants = new String(input.readAllBytes(), java.nio.charset.StandardCharsets.ISO_8859_1);
                    check(!constants.contains("org/tukaani/xz") && !constants.contains("org.tukaani.xz."),
                            "unrelocated bytecode reference/property: " + entry.getName());
                }
            }
        }

        // A minimal representation of DH's public XZ package and an automatic
        // Fabric consumer reproduces the exact JPMS duplicate-supplier failure.
        Path dh = output.resolve("distant-horizons.jar");
        Path consumer = output.resolve("fabric-item-api.jar");
        try (var archive = new JarFile(upstream.toFile())) {
            try (var input = archive.getInputStream(archive.getJarEntry("org/tukaani/xz/XZ.class"))) {
                automaticJar(dh, "distanthorizons", "org/tukaani/xz/XZ.class", input.readAllBytes());
            }
        }
        automaticJar(consumer, "fabric_item_api_v1", null, null);
        boolean reproduced = false;
        try {
            resolve(upstream, dh, consumer);
        } catch (ResolutionException expected) {
            check(expected.getMessage().contains("org.tukaani.xz"), expected.toString());
            reproduced = true;
        }
        check(reproduced, "old split-package conflict was not reproduced");
        resolve(after, dh, consumer);
        // A second mod can also supply a standalone original XZ without HBM competing.
        resolve(after, upstream, consumer);
        System.out.println("PASS: old module conflict reproduced; private HBM resolves with DH or upstream XZ");
        if (args.length > 4) {
            Path realDh = Path.of(args[4]);
            boolean realConflict = false;
            try {
                resolve(upstream, realDh, consumer);
            } catch (ResolutionException expected) {
                check(expected.getMessage().contains("org.tukaani.xz"), expected.toString());
                realConflict = true;
            }
            check(realConflict, "real DH conflict was not reproduced");
            resolve(after, realDh, consumer);
            System.out.println("PASS: real " + realDh.getFileName() + " conflict reproduced and fixed");
        }

        long states = 0, vertices = 0;
        try (var oldLoader = loader(before, upstream, gson); var newLoader = loader(after, gson);
                var archive = new JarFile(after.toFile())) {
            for (String[] setting : new String[][]{
                    {"ArrayCache", "ArrayCache"}, {"MatchLengthFinder", "lz.MatchLength"}}) {
                String key = "org.tukaani.xz." + setting[0];
                String previous = System.setProperty(key, "unsupported-external-setting");
                try {
                    Class.forName("com.hbm.ntm.internal.xz." + setting[1], true, newLoader);
                } finally {
                    if (previous == null) System.clearProperty(key); else System.setProperty(key, previous);
                }
            }
            System.out.println("PASS: private XZ ignores external copies' ArrayCache/MatchLengthFinder settings");
            for (String machine : new String[]{"silicon_crystal_grower", "wafer_saw", "wafer_dicer"}) {
                String base = "assets/hbm_ntm_rebirth/models/machines/" + machine;
                byte[] scene, mesh;
                try (var input = archive.getInputStream(archive.getJarEntry(base + ".scene.json"))) {
                    scene = input.readAllBytes();
                }
                try (var input = archive.getInputStream(archive.getJarEntry(base + ".meshframes"))) {
                    mesh = input.readAllBytes();
                }
                byte[] compressed = Arrays.copyOfRange(mesh, 4, mesh.length);
                check(Arrays.equals(digest(oldLoader, "org.tukaani.xz", compressed, 10240),
                        digest(newLoader, "com.hbm.ntm.internal.xz", compressed, 10240)), "decoded bytes: " + machine);
                failureMatches(oldLoader, newLoader, compressed, 1); // memory limit retained
                byte[] truncated = Arrays.copyOf(compressed, compressed.length - 1);
                failureMatches(oldLoader, newLoader, truncated, 10240);
                byte[] corrupt = compressed.clone();
                corrupt[corrupt.length - 1] ^= 1;
                failureMatches(oldLoader, newLoader, corrupt, 10240);
                Object[] oldFrames = frames(oldLoader, scene, mesh), newFrames = frames(newLoader, scene, mesh);
                check(oldFrames.length == newFrames.length, "frame count");
                for (int i = 0; i < oldFrames.length; i++) {
                    int[] oldIndices = (int[]) component(oldFrames[i], "indices");
                    int[] newIndices = (int[]) component(newFrames[i], "indices");
                    check(Arrays.equals(oldIndices, newIndices), "frame indices");
                    float[] oldValues = (float[]) component(oldFrames[i], "values");
                    float[] newValues = (float[]) component(newFrames[i], "values");
                    check(oldValues.length == newValues.length, "track count");
                    for (int j = 0; j < oldValues.length; j++) {
                        check(Float.floatToRawIntBits(oldValues[j]) == Float.floatToRawIntBits(newValues[j]), "float32 bits");
                    }
                    vertices += oldIndices.length / 8;
                }
                states += oldFrames.length;
                System.out.println("PASS: " + machine + " frames=" + oldFrames.length + "; bytes/indices/float32 identical; invalid streams rejected");
            }
        }
        System.out.println("PASS: Java " + Runtime.version() + "; states=" + states + "; vertices=" + vertices);
    }

    private static Object[] frames(ClassLoader loader, byte[] scene, byte[] mesh) throws Exception {
        Class<?> json = loader.loadClass("com.google.gson.JsonObject");
        Object root = loader.loadClass("com.google.gson.JsonParser").getMethod("parseString", String.class)
                .invoke(null, new String(scene, java.nio.charset.StandardCharsets.UTF_8));
        Object geometry = json.getMethod("getAsJsonObject", String.class).invoke(root, "geometry");
        var read = loader.loadClass("com.hbm.ntm.client.obj.MeshFrames").getDeclaredMethod("read", json, InputStream.class);
        read.setAccessible(true);
        return (Object[]) read.invoke(null, geometry, new ByteArrayInputStream(mesh));
    }

    private static Object component(Object frame, String name) throws Exception {
        var method = frame.getClass().getDeclaredMethod(name);
        method.setAccessible(true);
        return method.invoke(frame);
    }

    private static byte[] digest(ClassLoader loader, String prefix, byte[] bytes, int limit) throws Exception {
        try {
            var constructor = loader.loadClass(prefix + ".SingleXZInputStream").getConstructor(InputStream.class, int.class);
            try (InputStream input = (InputStream) constructor.newInstance(new ByteArrayInputStream(bytes), limit)) {
                var digest = MessageDigest.getInstance("SHA-256");
                byte[] buffer = new byte[32768];
                for (int count; (count = input.read(buffer)) != -1;) digest.update(buffer, 0, count);
                return digest.digest();
            }
        } catch (InvocationTargetException wrapped) {
            if (wrapped.getCause() instanceof Exception cause) throw cause;
            throw wrapped;
        }
    }

    private static void failureMatches(ClassLoader before, ClassLoader after, byte[] bytes, int limit) throws Exception {
        String oldFailure = failure(before, "org.tukaani.xz", bytes, limit);
        String newFailure = failure(after, "com.hbm.ntm.internal.xz", bytes, limit);
        check(oldFailure.equals(newFailure), "error contract: " + oldFailure + " / " + newFailure);
    }

    private static String failure(ClassLoader loader, String prefix, byte[] bytes, int limit) throws Exception {
        try {
            digest(loader, prefix, bytes, limit);
        } catch (IOException expected) {
            return expected.getClass().getSimpleName() + ":" + expected.getMessage();
        }
        throw new AssertionError("invalid stream accepted");
    }

    private static URLClassLoader loader(Path... paths) throws Exception {
        URL[] urls = new URL[paths.length];
        for (int i = 0; i < paths.length; i++) urls[i] = paths[i].toUri().toURL();
        return new URLClassLoader(urls, ClassLoader.getPlatformClassLoader());
    }

    private static void resolve(Path... paths) {
        var finder = ModuleFinder.of(paths);
        var names = new HashSet<String>();
        finder.findAll().forEach(module -> names.add(module.descriptor().name()));
        ModuleLayer.boot().configuration().resolveAndBind(finder, ModuleFinder.of(), names);
    }

    private static void automaticJar(Path path, String module, String name, byte[] bytes) throws Exception {
        var manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        manifest.getMainAttributes().putValue("Automatic-Module-Name", module);
        try (var output = new JarOutputStream(Files.newOutputStream(path), manifest)) {
            if (name != null) {
                output.putNextEntry(new JarEntry(name));
                output.write(bytes);
                output.closeEntry();
            }
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
