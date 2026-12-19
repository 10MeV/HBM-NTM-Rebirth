/*
 * Adapted from Waterfall configuration, curves, modifiers and controller contracts.
 * Copyright Waterfall contributors. SPDX-License-Identifier: CC-BY-NC-SA-4.0
 */
package com.hbm.ntm.client.plume.waterfall;

import com.google.gson.*;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.joml.Quaternionf;
import java.io.*;
import java.util.*;

/** Lossless ConfigNode access and Unity Hermite interpolation. */
final class WaterfallConfig {
    private WaterfallConfig() {}
    // Only the supplied meshes, uniforms and profile curves have known clipping envelopes.
    static boolean stockAssets = true;

    static boolean bundled(String pack) {
        return "mod_resources".equals(pack) || ("mod:" + com.hbm.ntm.HbmNtm.MOD_ID).equals(pack);
    }

    public static JsonObject read(String resource) throws IOException {
        var file = Minecraft.getInstance().getResourceManager().getResourceOrThrow(new ResourceLocation(resource));
        stockAssets &= bundled(file.sourcePackId());
        try (Reader reader = file.openAsReader()) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
    public static String value(JsonObject n, String key, String fallback) {
        JsonObject values = n.getAsJsonObject("values");
        if (values == null || !values.has(key)) return fallback;
        JsonArray a = values.getAsJsonArray(key);
        return a.isEmpty() ? fallback : a.get(0).getAsString();
    }
    public static List<JsonObject> children(JsonObject n, String type) {
        List<JsonObject> result = new ArrayList<>();
        if (n.has("children")) for (JsonElement e : n.getAsJsonArray("children")) {
            JsonObject c = e.getAsJsonObject();
            if (type == null || c.get("type").getAsString().equals(type)) result.add(c);
        }
        return result;
    }
    public static JsonObject child(JsonObject n, String type) {
        return children(n,type).stream().findFirst().orElse(new JsonObject());
    }
    public static float[] numbers(String value, int size, float def) {
        float[] values = new float[size]; Arrays.fill(values, def);
        if (!value.isBlank()) {
            String[] parts = value.trim().split("[,\\s]+");
            for (int i=0;i<Math.min(parts.length,size);i++) try {
                values[i]=Float.parseFloat(parts[i]);
            } catch (NumberFormatException ignored) { }
        }
        return values;
    }
    public static float[] array(JsonArray a, int size, float def) {
        float[] v=new float[size];Arrays.fill(v,def);
        if(a!=null)for(int i=0;i<Math.min(size,a.size());i++)v[i]=a.get(i).getAsFloat();
        return v;
    }
    public static float number(JsonObject n,String name,float def) {
        return numbers(value(n,name,""),1,def)[0];
    }
    // Compile once at definition load. Render ticks never traverse a ConfigNode or split a number.
    record Curve(float[][] keys) {
        static Curve parse(JsonObject node) {
            JsonObject values = node.getAsJsonObject("values");
            List<float[]> keys = new ArrayList<>();
            if (values != null && values.has("key")) {
                for (JsonElement e : values.getAsJsonArray("key")) keys.add(numbers(e.getAsString(), 4, 0));
            }
            keys.sort(Comparator.comparingDouble(k -> k[0]));
            return new Curve(keys.toArray(float[][]::new));
        }

        float sample(float input) {
            if (keys.length == 0) return 0;
            if (input <= keys[0][0]) return keys[0][1];
            for (int i = 1; i < keys.length; i++) {
                float[] a = keys[i-1], b = keys[i];
                if (input > b[0]) continue;
                float w = b[0] - a[0];
                if (w <= 0) return b[1];
                if (!Float.isFinite(a[3]) || !Float.isFinite(b[2])) return a[1];
                float t = (input - a[0]) / w, t2 = t * t, t3 = t2 * t;
                return (2*t3-3*t2+1)*a[1] + (t3-2*t2+t)*a[3]*w
                        + (-2*t3+3*t2)*b[1] + (t3-t2)*b[2]*w;
            }
            return keys[keys.length-1][1];
        }
    }

    public static float combine(float base,float mod,String mode) {
        return switch(mode) {case "ADD"->base+mod;case "MULTIPLY"->base*mod;
            case "SUBTRACT"->base-mod;default->mod;};
    }
    public static Quaternionf unityEuler(float[] xyz) {
        float d=(float)(Math.PI/180.0);
        return new Quaternionf().rotationYXZ(xyz[1]*d,xyz[0]*d,xyz[2]*d);
    }
    public static float random(long seed) {
        seed^=seed>>>30;seed*=0xBF58476D1CE4E5B9L;seed^=seed>>>27;
        seed*=0x94D049BB133111EBL;seed^=seed>>>31;
        return ((seed>>>40)/8388607.5F)-1;
    }
    /** Deterministic coherent gradient noise, same 0..1 output contract as Unity PerlinNoise. */
    public static float perlin(float x,float y) {
        int ix=(int)Math.floor(x),iy=(int)Math.floor(y);float fx=x-ix,fy=y-iy;
        float u=fx*fx*fx*(fx*(fx*6-15)+10),v=fy*fy*fy*(fy*(fy*6-15)+10);
        float a=gradient(ix,iy,fx,fy),b=gradient(ix+1,iy,fx-1,fy);
        float c=gradient(ix,iy+1,fx,fy-1),d=gradient(ix+1,iy+1,fx-1,fy-1);
        return Math.max(0,Math.min(1,0.5F+0.5F*((a+(b-a)*u)*(1-v)+(c+(d-c)*u)*v)));
    }
    private static float gradient(int x,int y,float dx,float dy) {
        double angle=random(((long)x*73428767L)^((long)y*912931L))*Math.PI;
        return (float)(dx*Math.cos(angle)+dy*Math.sin(angle));
    }
}
