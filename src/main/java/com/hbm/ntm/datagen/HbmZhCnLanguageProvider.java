package com.hbm.ntm.datagen;

import net.minecraft.data.PackOutput;
import net.minecraftforge.common.data.LanguageProvider;

/** Emits the reviewed, shipped language catalog without inventing fallback names. */
public final class HbmZhCnLanguageProvider extends LanguageProvider {
    private final String locale;

    public HbmZhCnLanguageProvider(PackOutput output, String modId, String locale) {
        super(output, modId, locale);
        this.locale = locale;
    }

    @Override
    protected void addTranslations() {
        HbmLanguageCatalog.addTranslations(locale, this::add);
    }
}
