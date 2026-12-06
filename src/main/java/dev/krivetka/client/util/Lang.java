package dev.krivetka.client.util;

import net.minecraft.client.resource.language.I18n;

/** Translation helper: uses lang files when a key exists, otherwise the English fallback. */
public final class Lang {
    private Lang() {}
    public static String t(String key, String fallback) {
        return I18n.hasTranslation(key) ? I18n.translate(key) : fallback;
    }
}
