package com.hbm.ntm.datagen;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.function.BiConsumer;

/** Shipped language resources are authoritative for reviewed localization text. */
final class HbmLanguageCatalog {
    private HbmLanguageCatalog() {
    }

    static void addTranslations(String locale, BiConsumer<String, String> add) {
        String path = "/assets/hbm_ntm_rebirth/lang/" + locale + ".json";
        var stream = HbmLanguageCatalog.class.getResourceAsStream(path);
        if (stream == null) {
            throw new IllegalStateException("Missing language catalog: " + path);
        }
        try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            for (Map.Entry<String, JsonElement> entry : JsonParser.parseReader(reader).getAsJsonObject().entrySet()) {
                add.accept(entry.getKey(), entry.getValue().getAsString());
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Cannot read language catalog: " + path, exception);
        }
    }
}
