package com.hbm.ntm.client.obj;

import com.hbm.ntm.HbmNtm;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import java.util.LinkedHashSet;
import java.util.Set;
import com.google.gson.Gson;
import com.google.gson.JsonObject;

/** Publish a complete generation after background prepare. Rendering never reads scene resources. */
public final class ObjAnimatedScenes {
    public static final ResourceLocation EUV = new ResourceLocation(HbmNtm.MOD_ID,
            "models/machines/euv_lithography.scene.json");
    public static final ResourceLocation M2 = new ResourceLocation(HbmNtm.MOD_ID, "models/weapons/m2_200.scene.json");
    public static final ResourceLocation BLACK_HOLE_COMPRESSOR_STATIC = new ResourceLocation(HbmNtm.MOD_ID,
            "models/machines/black_hole_compressor_static.scene.json");
    public static final ResourceLocation BLACK_HOLE_COMPRESSOR_WORK = new ResourceLocation(HbmNtm.MOD_ID,
            "models/machines/black_hole_compressor_work.scene.json");
    private static final Set<ResourceLocation> SCENES;
    static {
        Set<ResourceLocation> scenes = new LinkedHashSet<>();
        scenes.add(EUV);
        scenes.add(M2);
        scenes.add(BLACK_HOLE_COMPRESSOR_STATIC);
        scenes.add(BLACK_HOLE_COMPRESSOR_WORK);
        for (var kind : com.hbm.ntm.block.SemiconductorMachineKind.values()) scenes.add(kind.scene());
        SCENES = Set.copyOf(scenes);
    }
    private static volatile Map<ResourceLocation, ObjAnimatedScene> scenes = Map.of();
    private static final Map<ResourceLocation, LegacyWavefrontModel> MODELS = new ConcurrentHashMap<>();

    static LegacyWavefrontModel model(ResourceLocation id) {
        if (ObjWeaponModels.M2.modelLocation().equals(id)) return ObjWeaponModels.M2;
        return MODELS.computeIfAbsent(id, key -> new LegacyWavefrontModel(key).asVBO());
    }

    public static ObjAnimatedScene get(ResourceLocation id) {
        var scene = scenes.get(id);
        if (scene == null) throw new IllegalStateException("Animated scene was not prepared: " + id);
        return scene;
    }

    static Map<ResourceLocation, ObjAnimatedScene> prepare(ResourceManager manager,
            LegacyWavefrontModel.PreparedReload models) {
        var prepared = new java.util.LinkedHashMap<ResourceLocation, ObjAnimatedScene>();
        for (ResourceLocation id : SCENES) prepared.put(id, ObjAnimatedScene.load(manager, id, models));
        return Map.copyOf(prepared);
    }

    static void apply(Map<ResourceLocation, ObjAnimatedScene> prepared) { scenes = prepared; }

    /** Declare animated textures before the shared background decoder takes its snapshot. */
    static LegacyModelResources.Snapshot resources(ResourceManager manager) {
        Set<ResourceLocation> models = new LinkedHashSet<>();
        Set<ResourceLocation> textures = new LinkedHashSet<>();
        for (ResourceLocation scene : SCENES) try (var reader = manager.getResourceOrThrow(scene).openAsReader()) {
            JsonObject json = new Gson().fromJson(reader, JsonObject.class);
            models.add(new ResourceLocation(json.get("model").getAsString()));
            for (var entry : json.getAsJsonObject("materials").entrySet()) {
                JsonObject rail = entry.getValue().getAsJsonObject();
                for (var frame : rail.getAsJsonArray("frames"))
                    textures.add(new ResourceLocation(frame.getAsJsonArray().get(1).getAsJsonObject().get("texture").getAsString()));
                if (rail.has("interrupted"))
                    textures.add(new ResourceLocation(rail.getAsJsonObject("interrupted").get("texture").getAsString()));
            }
        } catch (Exception error) {
            throw new IllegalStateException("Unable to declare animated OBJ scene resources: " + scene, error);
        }
        return new LegacyModelResources.Snapshot(Set.copyOf(models), Set.copyOf(textures));
    }
    private ObjAnimatedScenes() { }
}
