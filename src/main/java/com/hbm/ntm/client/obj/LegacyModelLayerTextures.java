package com.hbm.ntm.client.obj;

import com.hbm.ntm.HbmNtm;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/** Cached source texture layers avoid drawing competing coplanar surfaces. */
public final class LegacyModelLayerTextures {
    private static final ResourceLocation INFECTION = ObjEntityModels.texture("glyphid_infestation");
    private static final Map<ResourceLocation, ResourceLocation> TEXTURES = textures();
    public static final ResourceLocation RADGEN_GLASS_UNDERLAY =
            new ResourceLocation(HbmNtm.MOD_ID, "dynamic/layers/radgen_glass_underlay");

    private LegacyModelLayerTextures() { }

    private static Map<ResourceLocation, ResourceLocation> textures() {
        Map<ResourceLocation, ResourceLocation> result = new LinkedHashMap<>();
        for (String suffix : new String[] {"", "_scout", "_digger", "_brawler", "_bombardier",
                "_blaster", "_behemoth", "_brenda", "_nuclear"}) {
            result.put(ObjEntityModels.texture("glyphid" + suffix), new ResourceLocation(HbmNtm.MOD_ID,
                    "dynamic/glyphid_infected/glyphid" + suffix));
        }
        return Map.copyOf(result);
    }

    public static ResourceLocation infectedGlyphid(ResourceLocation skin) {
        return TEXTURES.getOrDefault(skin, skin);
    }

    static void register(TextureManager manager) {
        TEXTURES.forEach((skin, location) -> {
            // TextureManager reloads these SimpleTextures from the current resource packs.
            if (!(manager.getTexture(location, null) instanceof LayerTexture)) {
                manager.register(location, new LayerTexture(skin, INFECTION));
            }
        });
        if (!(manager.getTexture(RADGEN_GLASS_UNDERLAY, null) instanceof LayerTexture)) {
            manager.register(RADGEN_GLASS_UNDERLAY, new LayerTexture(ObjMachineModels.machineTexture("radgen"), null));
        }
    }

    private static final class LayerTexture extends SimpleTexture {
        private final ResourceLocation overlay;

        private LayerTexture(ResourceLocation skin, ResourceLocation overlay) {
            super(skin);
            this.overlay = overlay;
        }

        @Override
        protected TextureImage getTextureImage(ResourceManager resources) {
            TextureImage base = TextureImage.load(resources, location);
            TextureImage decal = overlay == null ? null : TextureImage.load(resources, overlay);
            try {
                NativeImage pixels = base.getImage();
                NativeImage topPixels = decal == null ? null : decal.getImage();
                int width = pixels.getWidth();
                int height = pixels.getHeight();
                for (int y = 0; y < height; y++) {
                    for (int x = 0; x < width; x++) {
                        // Nearest UV sampling also supports packs with different image resolutions.
                        int color = pixels.getPixelRGBA(x, y);
                        if (topPixels == null) {
                            // RenderRadGen draws blue glass first, then its cutout frame.
                            // Omit the tint where that later frame masks it completely.
                            pixels.setPixelRGBA(x, y, (color >>> 24) < 26 ? 0xFFFFFFFF : 0x00FFFFFF);
                        } else {
                            int top = topPixels.getPixelRGBA(x * topPixels.getWidth() / width,
                                    y * topPixels.getHeight() / height);
                            pixels.setPixelRGBA(x, y, composite(color, top));
                        }
                    }
                }
                return base;
            } catch (IOException | RuntimeException failure) {
                base.close();
                return new TextureImage(new IOException("Unable to compose model texture layers " + location,
                        failure));
            } finally {
                if (decal != null) decal.close();
            }
        }
    }

    /** NativeImage uses ABGR. Keep the base cutout mask; the decal must not fill empty UVs. */
    static int composite(int base, int decal) {
        int alpha = decal >>> 24;
        int inverse = 255 - alpha;
        int result = base & 0xFF000000;
        for (int shift = 0; shift < 24; shift += 8) {
            int channel = (((base >>> shift) & 255) * inverse + ((decal >>> shift) & 255) * alpha + 127) / 255;
            result |= channel << shift;
        }
        return result;
    }
}
