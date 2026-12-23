package com.hbm.ntm.development;

import com.hbm.ntm.internal.xz.LZMA2Options;
import com.hbm.ntm.internal.xz.SingleXZInputStream;
import com.hbm.ntm.internal.xz.XZOutputStream;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/** Release-only, using the same private XZ library as the Blender mesh reader. */
public final class PackModelResources {
    private PackModelResources() {}

    public static void main(String[] args) throws IOException {
        Path root = Path.of(args[0]);
        Path output = Path.of(args[1]).resolve("META-INF/hbm-models");
        LZMA2Options options = new LZMA2Options(6);
        options.setDictSize(512 * 1024);
        options.setLcLp(4, 0);
        options.setPb(1);
        for (int i = 2; i < args.length; i++) {
            byte[] source = Files.readAllBytes(root.resolve(args[i]));
            Path target = output.resolve(args[i] + ".xz");
            Files.createDirectories(target.getParent());
            try (var stream = new XZOutputStream(new BufferedOutputStream(Files.newOutputStream(target)), options)) {
                stream.write(source);
            }
            try (var file = new BufferedInputStream(Files.newInputStream(target));
                 var stream = new SingleXZInputStream(file, 1024)) {
                if (!Arrays.equals(source, stream.readAllBytes()) || file.read() != -1) {
                    throw new IOException("Model round trip failed: " + args[i]);
                }
            }
            System.out.println("Verified " + args[i] + " (" + source.length + " -> " + Files.size(target) + " bytes)");
        }
    }
}
