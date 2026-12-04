package com.hbm.ntm.client.obj;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/** Uses vanilla direct-texture decoding and upload, with PNG reads in the reload preparation stage. */
final class LegacyModelTexturePreload {
    private LegacyModelTexturePreload() { }

    static Map<ResourceLocation, PreparedTexture> prepare(ResourceManager resources,
            Iterable<ResourceLocation> locations) {
        Map<ResourceLocation, PreparedTexture> prepared = new LinkedHashMap<>();
        try {
            for (ResourceLocation location : locations) {
                // Some facades declare an unused default texture and override it at submission time.
                if (resources.getResource(location).isPresent()) {
                    prepared.put(location, new PreparedTexture(location, resources));
                }
            }
            return prepared;
        } catch (RuntimeException | Error failure) {
            discard(prepared);
            throw failure;
        }
    }

    static void apply(Map<ResourceLocation, PreparedTexture> prepared, TextureManager textures) {
        try {
            for (var entry : prepared.entrySet()) {
                // Existing textures have already participated in TextureManager's normal reload.
                // In particular, never replace another mod's custom/dynamic texture implementation.
                if (textures.getTexture(entry.getKey(), null) == null) {
                    textures.register(entry.getKey(), entry.getValue());
                }
            }
        } finally {
            discard(prepared);
        }
    }

    static void discard(Map<ResourceLocation, PreparedTexture> prepared) {
        for (PreparedTexture texture : prepared.values()) texture.discardImage();
    }

    static final class PreparedTexture extends SimpleTexture {
        private TextureImage preparedImage;

        private PreparedTexture(ResourceLocation location, ResourceManager resources) {
            super(location);
            this.preparedImage = TextureImage.load(resources, location);
        }

        @Override
        protected TextureImage getTextureImage(ResourceManager resources) {
            TextureImage image = preparedImage;
            preparedImage = null;
            return image != null ? image : super.getTextureImage(resources);
        }

        private void discardImage() {
            if (preparedImage != null) {
                preparedImage.close();
                preparedImage = null;
            }
        }
    }
}
