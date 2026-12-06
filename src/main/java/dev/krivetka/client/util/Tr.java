package dev.krivetka.client.util;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.krivetka.client.KrivetkaClient;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.MinecraftClient;

/**
 * Interface translation. Every client text goes through {@link #t}: in Russian mode the English UI string is looked
 * up in assets/krivetka/lang/ui_ru.json (exact match, then "prefix: rest" and "text (detail)" patterns).
 * Unknown strings stay English, so nothing can break.
 */
public final class Tr {
    private Tr() {}
    private static Map<String, String> ru;
    private static final Map<String, String> CACHE = new HashMap<>();
    private static int cacheGen = -1;

    /** Client language: Auto follows the Minecraft language. */
    public static boolean russian() {
        String mode = dev.krivetka.client.module.ui.ClickGuiModule.INSTANCE == null ? "Auto" : dev.krivetka.client.module.ui.ClickGuiModule.INSTANCE.language.get();
        if (mode.equals("English")) return false;
        if (mode.equals("Русский")) return true;
        try {
            String l = MinecraftClient.getInstance().options.language;
            return l != null && (l.startsWith("ru") || l.startsWith("uk") || l.startsWith("be"));
        } catch (Throwable t) { return false; }
    }

    private static Map<String, String> dict() {
        if (ru == null) {
            ru = new HashMap<>();
            try (var in = Tr.class.getResourceAsStream("/assets/krivetka/lang/ui_ru.json")) {
                if (in != null) {
                    JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                    for (var e : o.entrySet()) ru.put(e.getKey(), e.getValue().getAsString());
                }
            } catch (Exception e) { KrivetkaClient.LOG.warn("UI translation file unreadable", e); }
        }
        return ru;
    }

    public static int size() { return dict().size(); }
    public static boolean has(String en) { return dict().containsKey(en); }

    public static String t(String s) {
        if (s == null || s.isEmpty() || !russian()) return s;
        String c = CACHE.get(s);
        if (c != null) return c;
        String r = lookup(s);
        if (CACHE.size() > 20000) CACHE.clear();
        CACHE.put(s, r);
        return r;
    }

    private static String lookup(String s) {
        Map<String, String> d = dict();
        String v = d.get(s);
        if (v != null) return v;
        String trimmed = s.strip();
        if (!trimmed.equals(s)) {
            v = d.get(trimmed);
            if (v != null) return s.replace(trimmed, v);
        }
        // UPPERCASE captions
        String lower = d.get(capitalize(s.toLowerCase(java.util.Locale.ROOT)));
        if (lower != null && s.equals(s.toUpperCase(java.util.Locale.ROOT)) && s.chars().anyMatch(Character::isLetter)) return lower.toUpperCase(java.util.Locale.ROOT);
        // "Label: value" / "Label - value"
        for (String sep : new String[]{": ", " \u2014 ", " - ", "  \u2022  ", " \u2022 "}) {
            int i = s.indexOf(sep);
            if (i > 0) {
                String a = s.substring(0, i), b = s.substring(i + sep.length());
                String ta = d.getOrDefault(a, null), tb = d.getOrDefault(b, null);
                if (ta != null || tb != null) return (ta != null ? ta : lookupSoft(a)) + sep + (tb != null ? tb : lookupSoft(b));
            }
        }
        // leading icon / glyph ("\u2605  Favorites")
        int k = 0;
        while (k < s.length() && !Character.isLetterOrDigit(s.charAt(k))) k++;
        if (k > 0 && k < s.length()) {
            String rest = s.substring(k);
            String t = d.get(rest);
            if (t != null) return s.substring(0, k) + t;
        }
        // trailing ellipsis / colon ("Search modules...", "Volume:")
        for (String suf : new String[]{"...", "\u2026", ":", " >"}) {
            if (s.length() > suf.length() + 1 && s.endsWith(suf)) {
                String t = d.get(s.substring(0, s.length() - suf.length()));
                if (t != null) return t + suf;
            }
        }
        // number + unit suffix ("12 blocks", "5 ticks")
        // "N things" counts
        int sp = s.indexOf(' ');
        if (sp > 0 && s.substring(0, sp).chars().allMatch(ch -> Character.isDigit(ch) || ch == '.' || ch == '/')) {
            String t = d.get(s.substring(sp + 1));
            if (t != null) return s.substring(0, sp + 1) + t;
        }
        return s;
    }

    private static String lookupSoft(String s) { String v = dict().get(s); return v != null ? v : s; }
    private static String capitalize(String s) { return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1); }

    /** Clears the cache after the language setting changes. */
    public static void invalidate() { CACHE.clear(); }
}
