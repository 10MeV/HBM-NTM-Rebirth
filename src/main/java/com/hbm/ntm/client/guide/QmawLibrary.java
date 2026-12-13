package com.hbm.ntm.client.guide;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hbm.ntm.HbmNtm;
import com.hbm.ntm.recipe.LegacyMetaItemMappings;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.io.Reader;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Client resource-pack library; no filesystem/JAR scanning or server recipes are involved. */
public final class QmawLibrary implements ResourceManagerReloadListener {
    private static Map<String, Page> pages = Map.of();
    private static Map<GuideStackResolver.Key, Page> exact = Map.of();
    private static Map<Item, Page> wildcard = Map.of();
    private static long generation;

    public static Page page(String name) { return pages.get(name); }
    public static Map<String, Page> pages() { return pages; }
    public static long generation() { return generation; }
    public static Page find(ItemStack stack) {
        if (stack.isEmpty()) return null;
        Page result = exact.get(GuideStackResolver.key(stack));
        return result != null ? result : wildcard.get(stack.getItem());
    }

    @Override
    public void onResourceManagerReload(ResourceManager manager) {
        Map<String, Page> next = new LinkedHashMap<>();
        // Each path resolves through the ResourceManager's selected highest-priority pack.
        manager.listResources("manual", id -> id.getPath().endsWith(".json")).entrySet().stream()
                .sorted(Map.Entry.comparingByKey()).forEach(entry -> {
                    try (Reader reader = entry.getValue().openAsReader()) {
                        JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                        String name = json.get("name").getAsString();
                        Map<String, String> content = languages(json.getAsJsonObject("content"));
                        // The legacy fluidhandling.json is an empty draft with a duplicate page name.
                        if (content.values().stream().allMatch(String::isBlank)) return;
                        ItemStack icon = ItemStack.EMPTY;
                        if (json.has("icon")) {
                            try { icon = GuideStackResolver.resolve(json.getAsJsonArray("icon")); }
                            catch (RuntimeException ex) { HbmNtm.LOGGER.warn("[QMAW] Unresolved icon in {}: {}", entry.getKey(), ex.getMessage()); }
                        }
                        next.put(name, new Page(name, icon, languages(json.getAsJsonObject("title")), content,
                                json.has("noindex") && json.get("noindex").getAsBoolean(), json, entry.getKey()));
                    } catch (Exception ex) {
                        HbmNtm.LOGGER.error("[QMAW] Cannot load {}", entry.getKey(), ex);
                    }
                });
        Map<GuideStackResolver.Key, Page> nextExact = new LinkedHashMap<>();
        Map<Item, Page> nextWildcard = new LinkedHashMap<>();
        int unresolved = 0;
        for (Page page : next.values()) {
            if (!page.source().has("trigger")) continue;
            for (JsonElement element : page.source().getAsJsonArray("trigger")) {
                try {
                    var trigger = element.getAsJsonArray();
                    int meta = trigger.size() > 2 ? trigger.get(2).getAsInt() : 0;
                    if (meta == 32767) {
                        ResourceLocation id = GuideStackResolver.legacyId(trigger.get(0).getAsString());
                        var variants = LegacyMetaItemMappings.stacks(id, 1);
                        if (!variants.isEmpty()) {
                            for (ItemStack stack : variants) {
                                nextWildcard.put(stack.getItem(), page);
                                traceTrigger(page, element, stack, true);
                            }
                        } else {
                            var base = trigger.deepCopy();
                            base.set(2, new com.google.gson.JsonPrimitive(0));
                            ItemStack stack = GuideStackResolver.resolve(base);
                            nextWildcard.put(stack.getItem(), page);
                            traceTrigger(page, element, stack, true);
                        }
                    } else {
                        ItemStack stack = GuideStackResolver.resolve(trigger);
                        nextExact.put(GuideStackResolver.key(stack), page);
                        traceTrigger(page, element, stack, false);
                    }
                } catch (RuntimeException ex) {
                    unresolved++;
                    HbmNtm.LOGGER.warn("[QMAW] Unresolved trigger {} in {}: {}", element, page.resource(), ex.getMessage());
                }
            }
        }
        pages = Collections.unmodifiableMap(next);
        exact = Map.copyOf(nextExact);
        wildcard = Map.copyOf(nextWildcard);
        generation++;
        HbmNtm.LOGGER.info("[QMAW] Loaded {} pages, {} exact and {} wildcard item triggers; {} unresolved",
                pages.size(), exact.size(), wildcard.size(), unresolved);
    }

    private static void traceTrigger(Page page, JsonElement source, ItemStack stack, boolean wildcard) {
        HbmNtm.LOGGER.debug("[QMAW] Trigger {} in {} -> {} meta={} wildcard={} page={}", source, page.resource(),
                net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(stack.getItem()),
                GuideStackResolver.key(stack).meta(), wildcard, page.name());
    }

    private static Map<String, String> languages(JsonObject object) {
        Map<String, String> result = new LinkedHashMap<>();
        if (object != null) object.entrySet().forEach(e -> result.put(e.getKey().toLowerCase(Locale.ROOT), e.getValue().getAsString()));
        return Map.copyOf(result);
    }

    public record Page(String name, ItemStack icon, Map<String, String> titles, Map<String, String> contents,
                       boolean noIndex, JsonObject source, ResourceLocation resource) {
        public JarTutorialLibrary.Tutorial tutorial() {
            return source.has("tutorial") ? JarTutorialLibrary.get(source.get("tutorial").getAsString()) : null;
        }
        public String title(String language) { return titles.getOrDefault(language, titles.getOrDefault("en_us", name)); }
        public String content(String language) { return contents.getOrDefault(language, contents.getOrDefault("en_us",
                net.minecraft.network.chat.Component.translatable("gui.hbm_ntm_rebirth.guide.missing_localization").getString())); }
    }
}
