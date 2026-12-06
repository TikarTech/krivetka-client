package dev.krivetka.client.render.font;

import dev.krivetka.client.KrivetkaClient;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Built-in font families (all SIL OFL 1.1 / Apache 2.0, Latin + Cyrillic) and user fonts from config/krivetka/fonts.
 * Variable fonts get any weight through FreeType; static families switch between their regular and bold files.
 */
public final class FontFamilies {
    private FontFamilies() {}

    public record Family(String name, String regular, String bold, int minW, int maxW, String note) {
        public boolean variable() { return bold == null; }
    }

    public static final String USER_PREFIX = "File: ";
    public static final String[] WEIGHTS = {"Light", "Regular", "Medium", "SemiBold", "Bold", "Black"};

    public static final List<Family> BUILTIN = List.of(
            new Family("Manrope", "families/manrope.ttf", null, 200, 800, "Modern geometric, very clean"),
            new Family("Onest", "families/onest.ttf", null, 100, 900, "Made for Cyrillic, calm and readable"),
            new Family("Golos Text", "families/golostext.ttf", null, 400, 900, "Interface font, great at small sizes"),
            new Family("Nunito", "families/nunito.ttf", null, 200, 1000, "Soft rounded letters"),
            new Family("Rubik", "families/rubik.ttf", null, 300, 900, "Slightly rounded, friendly"),
            new Family("Montserrat", "families/montserrat.ttf", null, 100, 900, "Wide geometric, bold headings"),
            new Family("Comfortaa", "families/comfortaa.ttf", null, 300, 700, "Rounded display style"),
            new Family("Exo 2", "families/exo2.ttf", null, 100, 900, "Techno / gaming style"),
            new Family("Unbounded", "families/unbounded.ttf", null, 200, 900, "Wide display, for big titles"),
            new Family("JetBrains Mono", "families/jetbrainsmono.ttf", null, 100, 800, "Monospace, numbers line up"),
            new Family("Noto Sans", "replace/noto_sans_variable.ttf", null, 100, 900, "Neutral, huge glyph coverage"),
            new Family("Inter", "inter_medium.ttf", "inter_bold.ttf", 500, 700, "Classic KRIVETKA 1.x font"),
            new Family("Liberation Sans", "replace/liberation_sans_regular.ttf", "replace/liberation_sans_bold.ttf", 400, 700, "Arial-like"),
            new Family("Liberation Serif", "replace/liberation_serif_regular.ttf", "replace/liberation_serif_bold.ttf", 400, 700, "Times-like serif"),
            new Family("Liberation Mono", "replace/liberation_mono_regular.ttf", "replace/liberation_mono_bold.ttf", 400, 700, "Courier-like mono"));

    public static List<String> names() {
        List<String> out = new ArrayList<>();
        for (Family f : BUILTIN) out.add(f.name());
        for (String u : FontReplacer.userFonts()) out.add(USER_PREFIX + u);
        return out;
    }

    public static Family get(String name) {
        for (Family f : BUILTIN) if (f.name().equals(name)) return f;
        return null;
    }

    public static int index(String name) {
        for (int i = 0; i < BUILTIN.size(); i++) if (BUILTIN.get(i).name().equals(name)) return i;
        return -1;
    }

    public static int weightValue(String w) {
        return switch (w) { case "Light" -> 300; case "Regular" -> 400; case "SemiBold" -> 600; case "Bold" -> 700; case "Black" -> 850; default -> 500; };
    }

    private static final Map<String, byte[]> CACHE = new HashMap<>();

    /** Font bytes for a family at a weight; returns {bytes, variableWeight(0 = none)} packed via holder. */
    public static Resolved resolve(String name, int weight) {
        try {
            if (name.startsWith(USER_PREFIX)) {
                var p = FontReplacer.userDir().resolve(name.substring(USER_PREFIX.length()));
                if (!Files.exists(p)) return null;
                byte[] b = CACHE.computeIfAbsent(p.toString(), k -> { try { return Files.readAllBytes(p); } catch (Exception e) { return null; } });
                return b == null ? null : new Resolved(b, weight);
            }
            Family f = get(name);
            if (f == null) f = BUILTIN.get(0);
            String file = f.variable() ? f.regular() : (weight >= 600 ? f.bold() : f.regular());
            byte[] b = CACHE.computeIfAbsent(file, FontFamilies::readAsset);
            if (b == null) return null;
            int w = f.variable() ? Math.max(f.minW(), Math.min(f.maxW(), weight)) : 0;
            return new Resolved(b, w);
        } catch (Exception e) {
            KrivetkaClient.LOG.warn("Cannot resolve font {}", name, e);
            return null;
        }
    }

    public record Resolved(byte[] bytes, int weight) {}

    public static byte[] readAsset(String file) {
        try {
            var c = FabricLoader.getInstance().getModContainer(KrivetkaClient.MOD_ID).orElseThrow();
            var p = c.findPath("assets/krivetka/font/" + file).orElse(null);
            return p == null ? null : Files.readAllBytes(p);
        } catch (Exception e) { return null; }
    }

    public static void forgetUser() { CACHE.keySet().removeIf(k -> !k.startsWith("families/") && !k.startsWith("replace/") && !k.startsWith("inter")); }
}
