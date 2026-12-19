/*
 * Adapted from the text Forge port of Waterfall.
 * Copyright Waterfall contributors. SPDX-License-Identifier: CC-BY-NC-SA-4.0
 */
package com.hbm.ntm.client.plume.waterfall;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.shaders.Uniform;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;

import static com.hbm.ntm.client.plume.waterfall.WaterfallConfig.*;

final class PlumeMaterial {
    enum Shader { SURFACE, VOLUME, CONES }
    enum Mode { DYNAMIC, DIRECTIONAL, ALPHA, DISTORTION, ADDITIVE, ECHO }

    final Shader shader;
    final Mode mode;
    final ResourceLocation texture;
    private final Map<String, Integer> indices = new LinkedHashMap<>();
    private final Map<String, Integer> counts = new LinkedHashMap<>();
    private final boolean randomized;
    private final long salt;
    private int size;
    private float[] defaults = new float[64];
    float[] values;
    private int seedIndex, brightnessIndex, countIndex, lengthIndex, stretchIndex;
    private Binding[] bindings;
    private ShaderInstance program;

    PlumeMaterial(JsonObject cfg, JsonObject raw, JsonObject model, JsonObject resources,
                  JsonObject allDefaults, long salt) {
        this.salt = salt;
        String type = value(cfg, "shader", "Waterfall/Additive (Dynamic)");
        shader = type.contains("Cones (Volumetric)") ? Shader.CONES
                : type.contains("(Volumetric)") ? Shader.VOLUME : Shader.SURFACE;
        mode = type.contains("Distortion") ? Mode.DISTORTION : type.contains("Alpha") ? Mode.ALPHA
                : type.equals("Waterfall/Additive Directional") ? Mode.DIRECTIONAL
                : type.equals("Waterfall/Additive") ? Mode.ADDITIVE : type.contains("Echo") ? Mode.ECHO : Mode.DYNAMIC;
        // Every optional surface value is initialized, even across two unrelated templates.
        for (String key : new String[]{"_DirAdjust", "_dirAdjust", "_ExpandOffset", "_ExpandLinear", "_ExpandSquare",
                "_ExpandBounded", "_FalloffStart", "_FadeIn", "_FadeOut", "_Symmetry", "_FresnelFadeIn"}) put(key, 0);
        put("_ClipBrightness", 50);
        put("_ExpandLength", 1);
        put("_SymmetryStrength", 1);
        boolean directional = mode == Mode.DIRECTIONAL || mode == Mode.ALPHA || mode == Mode.ADDITIVE;
        put("_PlumeDir", 0, directional ? 0 : 1, directional ? 1 : 0);
        if (allDefaults.has(type)) {
            for (var entry : allDefaults.getAsJsonObject(type).entrySet()) {
                String key = entry.getKey();
                if (entry.getValue().isJsonArray()) {
                    put(key, array(entry.getValue().getAsJsonArray(), key.equals("_PlumeDir") ? 3 : 4, 0));
                } else if (entry.getValue().getAsJsonPrimitive().isNumber()) put(key, entry.getValue().getAsFloat());
            }
        }
        for (var e : raw.getAsJsonObject("floats").entrySet()) put(e.getKey(), e.getValue().getAsFloat());
        for (var e : raw.getAsJsonObject("colors").entrySet()) put(e.getKey(), array(e.getValue().getAsJsonArray(), 4, 0));
        JsonObject slot = raw.getAsJsonObject("textures").getAsJsonObject("_MainTex");
        int index = slot.get("index").getAsInt();
        String image = index < 0 ? "waterfall_plumes:waterfall/textures/white.png"
                : resources.get("Waterfall/FX/" + model.getAsJsonArray("textures").get(index)
                        .getAsJsonObject().get("name").getAsString()).getAsString();
        float[] scale = array(slot.getAsJsonArray("scale"), 2, 1);
        float[] offset = array(slot.getAsJsonArray("offset"), 2, 0);
        for (JsonObject property : children(cfg, null)) {
            switch (property.get("type").getAsString()) {
                case "FLOAT" -> put(value(property, "floatName", ""), number(property, "value", 0));
                case "COLOR" -> put(value(property, "colorName", ""), numbers(value(property, "colorValue", ""), 4, 1));
                case "VECTOR" -> {
                    String key = value(property, "vectorName", "");
                    put(key, numbers(value(property, "vectorValue", ""), key.equals("_PlumeDir") ? 3 : 4, 0));
                }
                case "TEXTURE" -> {
                    String path = value(property, "texturePath", "");
                    if (resources.has(path)) image = resources.get(path).getAsString();
                    scale = numbers(value(property, "textureScale", "1,1"), 2, 1);
                    offset = numbers(value(property, "textureOffset", "0,0"), 2, 0);
                }
            }
        }
        put("TextureST", scale[0], scale[1], offset[0], offset[1]);
        texture = new ResourceLocation(image);
        randomized = Boolean.parseBoolean(value(cfg, "randomizeSeed", "true"));
        seedIndex = index("_Seed", 1);
    }

    int index(String key, int width) {
        Integer existing = indices.get(key);
        if (existing != null) return existing;
        int start = size;
        size += width;
        if (size > defaults.length) defaults = Arrays.copyOf(defaults, size * 2);
        indices.put(key, start);
        counts.put(key, width);
        if (width == 4) Arrays.fill(defaults, start, start + width, 1);
        return start;
    }

    private void put(String key, float... data) {
        int index = index(key, data.length);
        System.arraycopy(data, 0, defaults, index, data.length);
    }

    void finish() {
        brightnessIndex = switch (mode) {
            case DISTORTION -> indices.getOrDefault("_Strength", -1);
            case ALPHA -> indices.getOrDefault("_Intensity", -1);
            default -> indices.getOrDefault("_Brightness", -1);
        };
        countIndex = indices.getOrDefault("_Echos", -1);
        lengthIndex = indices.getOrDefault("_EchoLength", -1);
        stretchIndex = indices.getOrDefault("_Stretch", -1);
        defaults = Arrays.copyOf(defaults, size);
        values = new float[size];
    }

    void reset(long seed) {
        System.arraycopy(defaults, 0, values, 0, size);
        if (randomized) values[seedIndex] = random(seed ^ salt);
    }

    boolean visible() {
        return brightnessIndex < 0 || values[brightnessIndex] > 0.00001F;
    }

    int copies() {
        return mode == Mode.ECHO && countIndex >= 0 ? Math.max(1, Math.min(12, (int) values[countIndex])) : 1;
    }

    float length() { return lengthIndex < 0 ? 2 : values[lengthIndex]; }
    float stretch() { return stretchIndex < 0 ? 1 : (float) Math.pow(2, values[stretchIndex]); }

    private record Binding(Uniform uniform, int offset, int count) {
        void upload(float[] values) {
            if (count == 1) uniform.set(values[offset]);
            if (count == 3) uniform.set(values[offset], values[offset+1], values[offset+2]);
            if (count == 4) uniform.set(values[offset], values[offset+1], values[offset+2], values[offset+3]);
        }
    }

    void upload(ShaderInstance shader, float[] snapshot) {
        if (program != shader) {
            bindings = indices.entrySet().stream().filter(e -> shader.getUniform(e.getKey()) != null)
                    .map(e -> new Binding(shader.getUniform(e.getKey()), e.getValue(), counts.get(e.getKey())))
                    .toArray(Binding[]::new);
            program = shader;
        }
        for (Binding binding : bindings) binding.upload(snapshot);
    }
}
