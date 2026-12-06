package dev.krivetka.client.render.font;

import dev.krivetka.client.KrivetkaClient;
import dev.krivetka.client.module.ui.UiFontsModule;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.*;
import net.minecraft.util.Identifier;

/**
 * Runtime font storages for the client interface:
 * krivetka:ui / ui_bold (menus), krivetka:hud / hud_bold (HUD default) and krivetka:fam_N / fam_N_b
 * (one per built-in family, used when a HUD element picks its own font).
 * Every storage = chosen TTF first, then the vanilla default providers as fallback for symbols.
 */
public final class UiFonts {
    private UiFonts() {}

    private record Built(String key, FontStorage storage, TrueTypeFont ttf) {}
    private static final Map<String, Built> BUILT = new HashMap<>();
    private static final Map<String, String> FAILED = new HashMap<>();
    private static int generation;
    public static long builds;

    /** Spec string (font|weight|size|oversample|shift) for one of our ids, or null if the id is not ours. */
    static String spec(String path) {
        UiFontsModule m = UiFontsModule.INSTANCE;
        if (m == null) return null;
        float os = m.oversample();
        return switch (path) {
            case "ui" -> m.menuFont.get() + "|" + m.menuW() + "|" + m.menuSize.get() + "|" + os + "|" + m.shift(m.menuSize.f());
            case "ui_bold" -> m.menuFont.get() + "|" + m.menuBoldW() + "|" + m.menuSize.get() + "|" + os + "|" + m.shift(m.menuSize.f());
            case "hud" -> m.hudFont.get() + "|" + m.hudW() + "|" + m.hudSize.get() + "|" + os + "|" + m.shift(m.hudSize.f());
            case "hud_bold" -> m.hudFont.get() + "|" + m.hudBoldW() + "|" + m.hudSize.get() + "|" + os + "|" + m.shift(m.hudSize.f());
            default -> {
                if (!path.startsWith("fam_")) yield null;
                boolean bold = path.endsWith("_b");
                String num = path.substring(4, bold ? path.length() - 2 : path.length());
                int i;
                try { i = Integer.parseInt(num); } catch (NumberFormatException e) { yield null; }
                if (i < 0 || i >= FontFamilies.BUILTIN.size()) yield null;
                yield FontFamilies.BUILTIN.get(i).name() + "|" + (bold ? m.hudBoldW() : m.hudW()) + "|" + m.hudSize.get() + "|" + os + "|" + m.shift(m.hudSize.f());
            }
        };
    }

    public static FontStorage storageFor(FontManager fm, Identifier id) {
        if (!KrivetkaClient.MOD_ID.equals(id.getNamespace())) return null;
        String path = id.getPath();
        String key = spec(path);
        if (key == null) return null;
        Built b = BUILT.get(path);
        if (b != null && b.key.equals(key)) return b.storage;
        if (key.equals(FAILED.get(path))) return null;
        close(path);
        try {
            String[] p = key.split("\\|");
            FontFamilies.Resolved r = FontFamilies.resolve(p[0], Integer.parseInt(p[1]));
            if (r == null) throw new IllegalStateException("font not found: " + p[0]);
            TrueTypeFont ttf = FontReplacer.load(r.bytes(), Float.parseFloat(p[2]), Float.parseFloat(p[3]), Float.parseFloat(p[4]), r.weight());
            List<Font.FontFilterPair> fonts = new ArrayList<>();
            fonts.add(new Font.FontFilterPair(ttf, FontFilterType.FilterMap.NO_FILTER));
            FontStorage vanilla = fm.fontStorages.get(MinecraftClient.DEFAULT_FONT_ID);
            if (vanilla != null) fonts.addAll(vanilla.allFonts);
            FontStorage st = new FontStorage(new GlyphBaker(fm.textureManager, Identifier.of(KrivetkaClient.MOD_ID, "uifont_" + path + "_" + (generation++))));
            st.setFonts(fonts, FontManager.getActiveFilters(MinecraftClient.getInstance().options));
            BUILT.put(path, new Built(key, st, ttf));
            FAILED.remove(path);
            builds++;
            return st;
        } catch (Throwable t) {
            FAILED.put(path, key);
            KrivetkaClient.LOG.error("Interface font {} failed ({}), falling back", path, key, t);
            return null;
        }
    }

    private static void close(String path) {
        Built b = BUILT.remove(path);
        if (b == null) return;
        try { b.storage.close(); } catch (Throwable ignored) { }
        try { b.ttf.close(); } catch (Throwable ignored) { }
    }

    /** Before a resource reload closes the vanilla fonts we reference. */
    public static void invalidate() {
        for (String k : new ArrayList<>(BUILT.keySet())) close(k);
        FAILED.clear();
    }

    public static int active() { return BUILT.size(); }
}
