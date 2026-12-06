package dev.krivetka.client.gui.theme;

import com.google.gson.JsonObject;
import dev.krivetka.client.config.ConfigManager;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.module.ModuleManager;
import dev.krivetka.client.module.hud.HudElement;
import dev.krivetka.client.module.ui.ThemeModule;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The three ready-made client palettes. Applying one recolours the whole client at once: panels, cards,
 * buttons, toggles, sliders, outlines, glow, every text type and the HUD elements. A snapshot of the previous
 * look is kept so a preview can be reverted.
 */
public final class ClientPalettes {
    private ClientPalettes() {}

    public record Palette(String name, String tagline, int accent, int accent2, int glow, int panel, int surface,
                          int text, int heading, int desc, int value, int secondary, int inactive, int active,
                          int hudText, int hudBg) {}

    public static final List<Palette> ALL = List.of(
            new Palette("KRIVETKA ORIGINAL", "Signature orange-red, warm dark glass",
                    0xFFFF7A2E, 0xFFFF3B4E, 0xFFFF5A36, 0xD8160F12, 0xFF231A1D,
                    0xFFF7F0EE, 0xFFFFB088, 0xFFD9CBC7, 0xFFFFC9A8, 0xFFC9B8B3, 0xFF9E8C88, 0xFFFF8A4C,
                    0xFFF7F0EE, 0xFF1A1214),
            new Palette("DARK", "Deep graphite with a cool indigo accent",
                    0xFF6E7BFF, 0xFF9B6BFF, 0xFF7C83FF, 0xE00B0B0F, 0xFF16161C,
                    0xFFF2F2F6, 0xFFFFFFFF, 0xFFC6C6D2, 0xFFB9C2FF, 0xFFAFAFBD, 0xFF85858F, 0xFF9AA6FF,
                    0xFFF2F2F6, 0xFF0B0B0F),
            new Palette("LIGHT", "Bright paper surfaces with dark readable text",
                    0xFFE8590C, 0xFFD6336C, 0xFFFF8A50, 0xF2F6F4F3, 0xFFFFFFFF,
                    0xFF1C1A1F, 0xFF16131A, 0xFF4A4650, 0xFFB23E00, 0xFF55515C, 0xFF7E7984, 0xFFC2410C,
                    0xFF1C1A1F, 0xFFF4F1F0));

    public static Palette byName(String n) { for (Palette p : ALL) if (p.name().equals(n)) return p; return null; }

    private static JsonObject previous;
    private static String previousName;

    public static boolean hasPrevious() { return previous != null; }
    public static String previousName() { return previousName; }

    /** Snapshot of everything a palette changes. */
    public static JsonObject snapshot() {
        JsonObject o = new JsonObject();
        o.add("theme", ThemeModule.INSTANCE.toJson());
        JsonObject hud = new JsonObject();
        for (Module m : ModuleManager.all()) if (m instanceof HudElement e) {
            JsonObject h = new JsonObject();
            h.addProperty("text", e.textColor.argb());
            h.addProperty("bg", e.bgColor.argb());
            hud.add(e.id(), h);
        }
        o.add("hud", hud);
        return o;
    }

    public static void restore(JsonObject o) {
        if (o == null) return;
        JsonObject th = o.getAsJsonObject("theme").deepCopy();
        th.remove("enabled"); th.remove("key");
        ThemeModule.INSTANCE.fromJson(th);
        JsonObject hud = o.getAsJsonObject("hud");
        for (Module m : ModuleManager.all()) if (m instanceof HudElement e && hud.has(e.id())) {
            JsonObject h = hud.getAsJsonObject(e.id());
            e.textColor.set(h.get("text").getAsInt());
            e.bgColor.set(h.get("bg").getAsInt());
        }
        ConfigManager.markDirty();
    }

    /** Applies the palette; remembers the look before it (for "Revert"). */
    public static void apply(Palette p, boolean remember) {
        if (remember) { previous = snapshot(); previousName = ThemeModule.INSTANCE.palette.get(); }
        ThemeModule t = ThemeModule.INSTANCE;
        t.accent.set(p.accent()); t.accent2.set(p.accent2()); t.glowColor.set(p.glow());
        t.panel.set(p.panel()); t.surface.set(p.surface());
        t.textColor.set(p.text()); t.textHeading.set(p.heading()); t.textDesc.set(p.desc()); t.textValue.set(p.value());
        t.textSecondary.set(p.secondary()); t.textInactive.set(p.inactive()); t.textActive.set(p.active());
        t.palette.set(p.name());
        for (Module m : ModuleManager.all()) if (m instanceof HudElement e) { e.textColor.set(p.hudText()); e.bgColor.set(p.hudBg()); }
        ConfigManager.markDirty();
    }

    /** Back to the look before the last apply. */
    public static boolean revert() {
        if (previous == null) return false;
        JsonObject cur = snapshot();
        String curName = ThemeModule.INSTANCE.palette.get();
        restore(previous);
        previous = cur; previousName = curName;
        return true;
    }

    public static Map<String, Integer> swatches(Palette p) {
        Map<String, Integer> m = new LinkedHashMap<>();
        m.put("Accent", p.accent()); m.put("Accent 2", p.accent2()); m.put("Surface", p.surface()); m.put("Text", p.text()); m.put("Value", p.value());
        return m;
    }
}
