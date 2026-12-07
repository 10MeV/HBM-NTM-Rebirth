package com.hbm.ntm.client.guide;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hbm.ntm.HbmNtm;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.item.ItemStack;

import java.io.Reader;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class JarTutorialLibrary implements ResourceManagerReloadListener {
    private static Map<String, Tutorial> tutorials = Map.of();
    private static Map<GuideStackResolver.Key, Tutorial> triggers = Map.of();
    public static Tutorial find(ItemStack stack) { return stack.isEmpty() ? null : triggers.get(GuideStackResolver.key(stack)); }
    public static Tutorial get(String title) { return tutorials.get(title); }
    public static Map<String, Tutorial> tutorials() { return tutorials; }

    @Override public void onResourceManagerReload(ResourceManager manager) {
        Map<String, Tutorial> next = new LinkedHashMap<>();
        Map<GuideStackResolver.Key, Tutorial> keys = new LinkedHashMap<>();
        int failures = 0;
        for (var entry : manager.listResources("tutorials", id -> id.getPath().endsWith(".json")
                && !id.getPath().endsWith("/source_hashes.json")).entrySet().stream().sorted(Map.Entry.comparingByKey()).toList()) {
            try (Reader reader = entry.getValue().openAsReader()) {
                JsonObject data = JsonParser.parseReader(reader).getAsJsonObject();
                String title = data.get("title").getAsString();
                Tutorial tutorial = new Tutorial(title, GuideStackResolver.resolve(data.getAsJsonObject("icon")),
                        data.getAsJsonArray("see_also").asList().stream().map(e -> e.getAsString()).toList(), data, entry.getKey());
                new JarTimeline(data); // Validate the declared world/scene carrier before publishing it.
                next.put(title, tutorial);
                for (var trigger : data.getAsJsonArray("triggers")) {
                    ItemStack stack = GuideStackResolver.resolve(trigger.getAsJsonObject());
                    var key = GuideStackResolver.key(stack);
                    keys.put(key, tutorial);
                    HbmNtm.LOGGER.debug("[WIAJ] Trigger {} -> {} meta={} title={}", trigger,
                            net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(stack.getItem()), key.meta(), title);
                }
            } catch (Exception ex) {
                failures++;
                HbmNtm.LOGGER.error("[WIAJ] Cannot load {}", entry.getKey(), ex);
            }
        }
        tutorials = Map.copyOf(next);
        triggers = Map.copyOf(keys);
        HbmNtm.LOGGER.info("[WIAJ] Loaded {} presentations, {} item triggers; {} failed resources", next.size(), keys.size(), failures);
    }
    public record Tutorial(String title, ItemStack icon, List<String> seeAlso, JsonObject data, ResourceLocation resource) { }
}
