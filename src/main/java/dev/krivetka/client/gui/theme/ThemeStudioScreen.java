package dev.krivetka.client.gui.theme;

import com.google.gson.JsonObject;
import dev.krivetka.client.config.ConfigManager;
import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.gui.kit.KitScreen;
import dev.krivetka.client.gui.widget.Paint;
import dev.krivetka.client.module.ui.ThemeModule;
import dev.krivetka.client.notification.Notifications;
import dev.krivetka.client.setting.Setting;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

/**
 * Theme Studio = Accent Color Customizer + ClickGUI Theme Editor + Background Customizer + Interface Scaling.
 * Live preview on the right; themes are saved as JSON files in config/krivetka/themes.
 */
public final class ThemeStudioScreen extends KitScreen {
    private static final String[] TABS = {"Palette", "Text colours", "Theme", "Effects", "Background", "Scale", "Saved"};
    private static int tab;
    private String saveName = "";

    /** name, accent, accent2, glow */
    public static final Object[][] PALETTES = {
            {"KRIVETKA", ThemeModule.BRAND_ACCENT, ThemeModule.BRAND_ACCENT2, ThemeModule.BRAND_GLOW},
            {"Ocean", 0xFF3FA9FF, 0xFF2D5BFF, 0xFF4FC3FF},
            {"Violet", 0xFFB57BFF, 0xFF7B4DFF, 0xFFC08CFF},
            {"Mint", 0xFF5CE1A0, 0xFF22B3A6, 0xFF6CF0B0},
            {"Sakura", 0xFFFF7EB6, 0xFFFF4D8D, 0xFFFF9CC8},
            {"Gold", 0xFFFFC94D, 0xFFFF8A3D, 0xFFFFD66B},
            {"Crimson", 0xFFFF4D5E, 0xFFB3122E, 0xFFFF5A6E},
            {"Aqua", 0xFF3FE0E6, 0xFF2FA3FF, 0xFF5CF2F2},
            {"Lime", 0xFFB6F24D, 0xFF5CD13F, 0xFFC6FF6B},
            {"Mono", 0xFFE6E6EE, 0xFF8A8A99, 0xFFFFFFFF},
    };

    public ThemeStudioScreen(Screen parent) { super("Theme Studio", parent); prefW = 560; prefH = 320; subtitle = "colours \u2022 panels \u2022 effects \u2022 background \u2022 scale"; }

    public static void open() { MinecraftClient mc = MinecraftClient.getInstance(); mc.send(() -> mc.setScreen(new ThemeStudioScreen(mc.currentScreen))); }

    private ThemeModule t() { return ThemeModule.INSTANCE; }

    @Override protected void content(DrawContext ctx, int mx, int my, float delta) {
        int x = px + 10, y = py + 34;
        int tx = x;
        for (int i = 0; i < TABS.length; i++) {
            int bw = buttonW(TABS[i]) + 4; final int idx = i;
            chip(ctx, mx, my, tx, y, bw, 16, TABS[i], tab == i, () -> { tab = idx; resetScroll("ts"); });
            tx += bw + 3;
        }
        int bigW = Math.max(130, buttonW("Change client colour") + 16);
        button(ctx, mx, my, px + pw - 10 - bigW, y - 2, bigW, 20, "Change client colour", 0, PaletteScreen::open);
        if (Theme.glow()) Render2D.glow(ctx, px + pw - 10 - bigW, y - 2, bigW, 20, 5, 5, Theme.accentGlowA(60));
        int prevW = Math.min(190, pw / 3);
        int lw = pw - 30 - prevW;
        int top = y + 24, h = py + ph - 16 - top;
        int cy = beginScroll(ctx, "ts", x - 2, top, lw + 4, h);
        int end = switch (tab) {
            case 0 -> palette(ctx, mx, my, x, cy, lw - 6);
            case 1 -> textColours(ctx, mx, my, x, cy, lw - 6);
            case 2 -> rows(ctx, mx, my, x, cy, lw - 6, t().panel, t().surface, t().textColor, t().radius, t().font, t().buttonStyle, t().toggleStyle, t().glass, t().gradients);
            case 3 -> rows(ctx, mx, my, x, cy, lw - 6, t().glow, t().glowIntensity, t().shadows, t().shadowIntensity, t().blur, t().blurStrength, t().dim, t().animations, t().animSpeed);
            case 4 -> rows(ctx, mx, my, x, cy, lw - 6, t().background, t().pickBg, t().bgImage, t().bgOpacity, t().bgIntensity, t().bgBlurWorld);
            case 5 -> rows(ctx, mx, my, x, cy, lw - 6, t().uiScale, t().hudScale, t().textScale, t().density);
            default -> saved(ctx, mx, my, x, cy, lw - 6);
        };
        endScroll(ctx, end + 6);
        preview(ctx, mx, my, px + pw - 10 - prevW, top, prevW, h);
        if (tab == 5 && hint.isEmpty()) hint = "Menu scale applies when a menu is reopened";
    }

    private int rows(DrawContext ctx, int mx, int my, int x, int y, int w, Setting<?>... list) {
        for (Setting<?> s : list) if (s.isVisible()) y = settingRow(ctx, mx, my, t(), s, x, y, w);
        return y;
    }

    // ------------------------------------------------------------------ palette

    private int palette(DrawContext ctx, int mx, int my, int x, int y, int w) {
        y = caption(ctx, "Presets", x, y);
        int cols = Math.max(2, w / 64), bw = (w - (cols - 1) * 4) / cols;
        for (int i = 0; i < PALETTES.length; i++) {
            Object[] p = PALETTES[i];
            int bx = x + (i % cols) * (bw + 4), by = y + (i / cols) * 24;
            boolean cur = t().accent.argb() == (int) p[1] && t().accent2.argb() == (int) p[2];
            boolean hov = hover(mx, my, bx, by, bw, 20);
            Render2D.roundRect(ctx, bx, by, bw, 20, 5, hov ? Theme.SURFACE_3 : Theme.SURFACE_2);
            Render2D.roundGradientH(ctx, bx + 4, by + 4, 12, 12, 3, (int) p[1], (int) p[2]);
            Render2D.text(ctx, Render2D.ellipsis((String) p[0], bw - 24), bx + 20, by + 6, cur ? Theme.TEXT : Theme.TEXT_DIM, false);
            if (cur) Render2D.roundOutline(ctx, bx, by, bw, 20, 5, 1, Theme.accent());
            region(bx, by, bw, 20, b -> { t().accent.set((int) p[1]); t().accent2.set((int) p[2]); t().glowColor.set((int) p[3]); ConfigManager.markDirty(); });
        }
        y += ((PALETTES.length + cols - 1) / cols) * 24 + 4;
        y = caption(ctx, "Colours", x, y);
        int pwid = Math.min(150, (w - 8) / 3);
        String[] names = {"Primary", "Secondary", "Glow"};
        var sets = List.of(t().accent, t().accent2, t().glowColor);
        for (int i = 0; i < 3; i++) {
            int bx = x + i * (pwid + 4);
            var cs = sets.get(i);
            Render2D.text(ctx, names[i], bx, y, Theme.TEXT_DIM, false);
            String hex = ColorUtil.hex(cs.argb()).substring(3);
            field(ctx, mx, my, "hex" + i, bx + pwid - 54, y - 3, 54, 13, "#" + hex, "#RRGGBB", false, v -> {
                try { String s = v.replace("#", "").trim(); if (s.length() == 6) { cs.set(0xFF000000 | Integer.parseInt(s, 16)); ConfigManager.markDirty(); } } catch (NumberFormatException ignored) { }
            });
            colorPicker(ctx, mx, my, "pk" + i, bx, y + 13, pwid, 60, cs.argb(), v -> { cs.set(v); ConfigManager.markDirty(); });
        }
        y += 80;
        button(ctx, mx, my, x, y, 130, 16, "Reset to brand colours", 1, () -> { t().brandColors(); ConfigManager.markDirty(); Notifications.info("Theme", "Brand colours restored"); });
        button(ctx, mx, my, x + 134, y, 110, 16, "Swap primary/2nd", 1, () -> { int a = t().accent.argb(); t().accent.set(t().accent2.argb()); t().accent2.set(a); ConfigManager.markDirty(); });
        return y + 22;
    }

    // ------------------------------------------------------------------ text colours

    private int textColours(DrawContext ctx, int mx, int my, int x, int y, int w) {
        y = caption(ctx, "Text colours", x, y);
        y = paragraph(ctx, "Pick a colour for each type of text. Contrast protection keeps every colour readable on the current background.", x, y, w, Theme.DESC) + 4;
        y = rows(ctx, mx, my, x, y, w, t().contrastGuard, t().textColor, t().textHeading, t().textDesc, t().textValue, t().textSecondary, t().textInactive, t().textActive);
        y += 4;
        y = caption(ctx, "Sample", x, y);
        Render2D.roundRect(ctx, x, y, w, 76, 6, Theme.SURFACE_2);
        int sx = x + 8, sy = y + 6;
        Render2D.boldText(ctx, "Heading / Заголовок", sx, sy, Theme.HEADING); sy += 12;
        Render2D.text(ctx, "Main text of a menu", sx, sy, Theme.TEXT, false); sy += 11;
        Render2D.text(ctx, "Description of a function", sx, sy, Theme.DESC, false); sy += 11;
        Render2D.text(ctx, "Radius", sx, sy, Theme.TEXT_DIM, false);
        Render2D.text(ctx, "2.50 blocks", x + w - 8 - Render2D.width("2.50 blocks"), sy, Theme.VALUE, false); sy += 11;
        Render2D.text(ctx, "Enabled module", sx, sy, Theme.ACTIVE, false);
        Render2D.text(ctx, "Disabled module", sx + Render2D.width("Enabled module") + 14, sy, Theme.INACTIVE, false);
        y += 82;
        button(ctx, mx, my, x, y, 150, 16, "Reset text colours", 1, () -> {
            t().textColor.reset(); t().textHeading.reset(); t().textDesc.reset(); t().textValue.reset(); t().textSecondary.reset(); t().textInactive.reset(); t().textActive.reset();
            ConfigManager.markDirty();
        });
        return y + 22;
    }

    // ------------------------------------------------------------------ saved themes

    public static Path themesDir() { return ConfigManager.dir().resolve("themes"); }

    public static List<String> savedThemes() {
        List<String> out = new ArrayList<>();
        try (var s = Files.list(themesDir())) { s.filter(p -> p.toString().endsWith(".json")).forEach(p -> out.add(p.getFileName().toString().replaceFirst("\\.json$", ""))); }
        catch (Exception ignored) { }
        out.sort(String.CASE_INSENSITIVE_ORDER);
        return out;
    }

    public static boolean saveTheme(String name) {
        String n = ConfigManager.sanitize(name);
        if (n.isEmpty()) return false;
        try {
            Files.createDirectories(themesDir());
            JsonObject o = new JsonObject();
            o.addProperty("krivetka_theme", 1);
            o.add("theme", ThemeModule.INSTANCE.toJson());
            ConfigManager.writeAtomic(themesDir().resolve(n + ".json"), ConfigManager.GSON.toJson(o));
            return true;
        } catch (Exception e) { return false; }
    }

    public static boolean loadTheme(String name) {
        JsonObject o = ConfigManager.readJson(themesDir().resolve(name + ".json"));
        if (o == null || !o.has("theme") || !o.get("theme").isJsonObject()) return false;
        JsonObject th = o.getAsJsonObject("theme");
        th.remove("enabled"); th.remove("key");
        ThemeModule.INSTANCE.fromJson(th);
        ConfigManager.markDirty();
        return true;
    }

    private int saved(DrawContext ctx, int mx, int my, int x, int y, int w) {
        y = caption(ctx, "Save current theme", x, y);
        field(ctx, mx, my, "save", x, y, w - 84, 16, saveName, "Theme name", true, v -> saveName = v);
        button(ctx, mx, my, x + w - 80, y, 80, 16, "Save", 0, () -> {
            String n = ConfigManager.sanitize(saveName);
            if (n.isEmpty()) { Notifications.warn("Theme", "Enter a name first"); return; }
            Runnable doSave = () -> { if (saveTheme(n)) Notifications.success("Theme saved", n); else Notifications.error("Theme", "Could not save " + n); };
            if (savedThemes().contains(n)) confirm("Overwrite theme?", "\"" + n + "\" already exists.", "Overwrite", doSave); else doSave.run();
        });
        y += 24;
        y = caption(ctx, "Saved themes", x, y);
        List<String> list = savedThemes();
        if (list.isEmpty()) { Render2D.text(ctx, "No saved themes yet. Files live in config/krivetka/themes", x, y + 2, Theme.TEXT_FAINT, false); y += 14; }
        for (String n : list) {
            Render2D.roundRect(ctx, x, y, w, 20, 5, Theme.SURFACE_2);
            Render2D.text(ctx, Render2D.ellipsis(n, w - 130), x + 8, y + 6, Theme.TEXT, false);
            button(ctx, mx, my, x + w - 118, y + 2, 56, 16, "Apply", 0, () -> { if (loadTheme(n)) Notifications.success("Theme applied", n); else Notifications.error("Theme", "File is damaged: " + n); });
            button(ctx, mx, my, x + w - 58, y + 2, 56, 16, "Delete", 2, () -> confirm("Delete theme?", "\"" + n + "\" will be removed.", "Delete", () -> {
                try { Files.deleteIfExists(themesDir().resolve(n + ".json")); } catch (Exception ignored) { }
            }));
            y += 23;
        }
        y += 4;
        button(ctx, mx, my, x, y, 120, 16, "Open themes folder", 1, () -> { try { Files.createDirectories(themesDir()); } catch (Exception ignored) { } net.minecraft.util.Util.getOperatingSystem().open(themesDir()); });
        button(ctx, mx, my, x + 124, y, 120, 16, "Reset whole theme", 2, () -> confirm("Reset theme?", "All theme settings return to defaults.", "Reset", () -> { t().resetToDefaults(); ConfigManager.markDirty(); }));
        return y + 22;
    }

    // ------------------------------------------------------------------ preview

    private void preview(DrawContext ctx, int mx, int my, int x, int y, int w, int h) {
        Render2D.text(ctx, "Preview", x, y - 1, Theme.TEXT_FAINT, false);
        y += 10; h -= 10;
        Paint.panel(ctx, x, y, w, h);
        int ix = x + 10, iw = w - 20, cy = y + 10;
        Render2D.boldText(ctx, "KRIVETKA", ix, cy, Theme.TEXT);
        Render2D.text(ctx, "sample panel", ix + Render2D.boldWidth("KRIVETKA") + 6, cy, Theme.TEXT_FAINT, false);
        cy += 16;
        button(ctx, mx, my, ix, cy, iw / 2 - 2, 16, "Primary", 0, () -> { });
        button(ctx, mx, my, ix + iw / 2 + 2, cy, iw / 2 - 2, 16, "Secondary", 1, () -> { });
        cy += 22;
        Render2D.text(ctx, "Toggle on", ix, cy + 4, Theme.TEXT_DIM, false);
        Paint.toggle(ctx, ix + iw - 18, cy + 3, 1);
        cy += 16;
        Render2D.text(ctx, "Toggle off", ix, cy + 4, Theme.TEXT_DIM, false);
        Paint.toggle(ctx, ix + iw - 18, cy + 3, 0);
        cy += 18;
        Render2D.text(ctx, "Slider", ix, cy, Theme.TEXT_DIM, false);
        Paint.slider(ctx, ix, cy + 12, iw, 0.62, false);
        cy += 24;
        Paint.chip(ctx, ix, cy, 40, 12, "Chip", true);
        Paint.chip(ctx, ix + 44, cy, 40, 12, "Chip", false);
        cy += 18;
        int cardH = 26;
        Render2D.roundRect(ctx, ix, cy, iw, cardH, Math.min(Theme.radius(), 5), Theme.SURFACE_2);
        Render2D.roundRect(ctx, ix, cy + 6, 2, cardH - 12, 1, Theme.accent());
        Render2D.text(ctx, "Module card", ix + 8, cy + 5, Theme.TEXT, false);
        Render2D.text(ctx, "description text", ix + 8, cy + 15, Theme.TEXT_FAINT, false);
        cy += cardH + 6;
        if (cy + 20 < y + h) {
            Render2D.roundRect(ctx, ix, cy, iw, 18, 4, 0x8C0E0E14);
            Render2D.text(ctx, "FPS", ix + 5, cy + 5, Theme.accent(), true);
            Render2D.text(ctx, "144", ix + 8 + Render2D.width("FPS"), cy + 5, Theme.TEXT, true);
        }
    }
}
