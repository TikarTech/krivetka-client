package dev.krivetka.client.gui.tools;

import dev.krivetka.client.config.ConfigManager;
import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.gui.kit.KitScreen;
import dev.krivetka.client.module.ui.FontModule;
import dev.krivetka.client.module.ui.UiFontsModule;
import dev.krivetka.client.notification.Notifications;
import dev.krivetka.client.render.font.FontFamilies;
import dev.krivetka.client.render.font.FontPreview;
import dev.krivetka.client.render.font.FontReplacer;
import dev.krivetka.client.setting.ModeSetting;
import dev.krivetka.client.setting.NumberSetting;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.FileDialogs;
import dev.krivetka.client.util.Render2D;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

/** Font picker: menu font, HUD font and whole-game font replacement with live previews, weights and sizes. */
public final class FontsScreen extends KitScreen {
    private static final String SAMPLE = "Привет, мир! Hello 0123 KRIVETKA";
    private static String tab = "Menu";
    private final Map<String, byte[]> bytes = new HashMap<>();

    public FontsScreen(Screen parent) { super("Fonts", parent); prefW = 540; prefH = 330; }

    public static void open() { MinecraftClient mc = MinecraftClient.getInstance(); mc.send(() -> mc.setScreen(new FontsScreen(mc.currentScreen))); }

    private byte[] read(String mode) {
        return bytes.computeIfAbsent(mode, k -> { var r = FontFamilies.resolve(k, 500); return r == null ? null : r.bytes(); });
    }

    private ModeSetting fontSetting() {
        UiFontsModule u = UiFontsModule.INSTANCE;
        return switch (tab) { case "HUD" -> u.hudFont; case "Game" -> FontModule.INSTANCE.font; default -> u.menuFont; };
    }

    @Override protected void content(DrawContext ctx, int mx, int my, float delta) {
        UiFontsModule u = UiFontsModule.INSTANCE;
        FontModule g = FontModule.INSTANCE;
        subtitle = "Menu: " + u.menuFont.get() + "  \u2022  HUD: " + u.hudFont.get() + "  \u2022  Game: " + (g.isEnabled() ? g.font.get() : "Minecraft");
        int x = px + 10, y = py + 30;
        int cx = x;
        for (String[] t : new String[][]{{"Menu", "Client menus"}, {"HUD", "HUD elements"}, {"Game", "Whole game (chat, items...)"}}) {
            int bw = buttonW(t[1]) + 4;
            chip(ctx, mx, my, cx, y, bw, 16, t[1], tab.equals(t[0]), () -> { tab = t[0]; resetScroll("fonts"); });
            cx += bw + 4;
        }
        button(ctx, mx, my, px + pw - 194, y, 90, 16, "Import font...", 0, this::importFont);
        button(ctx, mx, my, px + pw - 100, y, 90, 16, "Open folder", 3, () -> net.minecraft.util.Util.getOperatingSystem().open(FontReplacer.userDir()));
        y += 22;
        if (tab.equals("Game")) {
            toggle(ctx, mx, my, x, y + 1, "fon", g.isEnabled(), () -> { g.toggle(); ConfigManager.markDirty(); });
            Render2D.text(ctx, "Replace the Minecraft font everywhere (chat, inventory, tooltips, tab list)", x + 26, y + 3, Theme.TEXT, false);
            y += 18;
        }
        ModeSetting fs = fontSetting();
        int listW = pw - 214;
        int top = y, h = py + ph - 12 - top;
        int ry = beginScroll(ctx, "fonts", x - 2, top, listW + 4, h);
        for (String mode : fs.modes()) {
            boolean user = mode.startsWith(FontFamilies.USER_PREFIX);
            int rh = 38;
            if (rowVisible(ry, rh)) {
                boolean sel = fs.is(mode);
                Render2D.roundRect(ctx, x, ry, listW, rh - 3, 6, sel ? ColorUtil.withAlpha(Theme.accent(), 60) : Theme.SURFACE_2);
                if (sel) Render2D.roundOutline(ctx, x, ry, listW, rh - 3, 6, 1, ColorUtil.withAlpha(Theme.accent(), 200));
                FontFamilies.Family fam = FontFamilies.get(mode);
                String name = user ? mode.substring(FontFamilies.USER_PREFIX.length()) : mode;
                Render2D.boldText(ctx, Render2D.ellipsis(name, listW - 150), x + 6, ry + 4, Theme.TEXT);
                String tag = fam != null ? fam.note() : "your file";
                Render2D.text(ctx, Render2D.ellipsis(tag, 140), x + listW - 8 - Math.min(140, Render2D.width(tag)) - (user ? 18 : 0), ry + 4, Theme.TEXT_DIM, false);
                int fi = FontFamilies.index(mode);
                if (fi >= 0) {
                    long st = Render2D.pushStyle(Render2D.F_FAMILY + fi, 1f);
                    Render2D.text(ctx, Render2D.ellipsis(SAMPLE, listW - 12), x + 6, ry + 20, Theme.TEXT, false);
                    Render2D.restoreStyle(st);
                } else {
                    byte[] b = read(mode);
                    FontPreview.Info info = FontPreview.info(mode, b);
                    FontPreview.Tex t = info.valid() ? FontPreview.preview(mode, b, SAMPLE, 18) : null;
                    if (t != null) {
                        int dw = Math.min(t.w() / 2, listW - 12), dh = t.h() / 2;
                        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, t.id(), x + 6, ry + 17, 0, 0, dw, dh, dw * 2, t.h(), t.w(), t.h(), Theme.TEXT);
                    } else Render2D.text(ctx, info.valid() ? "" : info.error(), x + 6, ry + 20, Theme.DANGER, false);
                    button(ctx, mx, my, x + listW - 18, ry + 2, 14, 12, "\u00d7", 2, () -> confirm("Remove font?", "The file will be deleted from config/krivetka/fonts.", "Remove", () -> remove(mode)));
                }
                region(x, ry, listW - 20, rh - 3, btn -> { fs.set(mode); if (tab.equals("Game") && !g.isEnabled()) g.setEnabled(true); ConfigManager.markDirty(); });
            }
            ry += rh;
        }
        endScroll(ctx, ry);
        // ---- settings column
        int sx = px + pw - 196, sw = 186, sy = top;
        sy = caption(ctx, "Size & weight", sx, sy);
        NumberSetting size = tab.equals("HUD") ? u.hudSize : tab.equals("Game") ? g.size : u.menuSize;
        sy = sliderRow(ctx, mx, my, sx, sy, sw, "Size", size.display(), size.fraction(), f -> { size.setFraction(f); ConfigManager.markDirty(); });
        ModeSetting w1 = tab.equals("HUD") ? u.hudWeight : tab.equals("Game") ? g.weight : u.menuWeight;
        sy = weights(ctx, mx, my, sx, sy, sw, tab.equals("Game") ? "Weight" : "Text", w1);
        if (!tab.equals("Game")) sy = weights(ctx, mx, my, sx, sy, sw, "Bold", tab.equals("HUD") ? u.hudBold : u.menuBold);
        Render2D.text(ctx, "Smoothing", sx, sy + 3, Theme.TEXT_DIM, false);
        ModeSetting sm = tab.equals("Game") ? g.antialias : u.smoothing;
        int wx = sx + 58;
        for (String w : sm.modes()) { int bw = buttonW(w) - 4; chip(ctx, mx, my, wx, sy, bw, 14, w, sm.is(w), () -> { sm.set(w); ConfigManager.markDirty(); }); wx += bw + 2; }
        sy += 20;
        // live preview card
        sy = caption(ctx, "Live preview", sx, sy);
        int ch = 70;
        Render2D.roundRect(ctx, sx, sy, sw, ch, 6, ColorUtil.withAlpha(0xFF000000, 120));
        long st = Render2D.pushStyle(tab.equals("HUD") ? Render2D.F_HUD : tab.equals("Game") ? Render2D.F_MINECRAFT : Render2D.F_MENU, 1f);
        if (tab.equals("HUD")) {
            Render2D.roundRect(ctx, sx + 6, sy + 6, 74, 16, 4, ColorUtil.withAlpha(Theme.SURFACE, 220));
            Render2D.text(ctx, "FPS", sx + 11, sy + 10, Theme.TEXT_DIM, false);
            Render2D.boldText(ctx, "144", sx + 11 + Render2D.width("FPS "), sy + 10, Theme.accent());
            Render2D.roundRect(ctx, sx + 6, sy + 26, sw - 12, 16, 4, ColorUtil.withAlpha(Theme.SURFACE, 220));
            Render2D.text(ctx, "XYZ  128  64  -512", sx + 11, sy + 30, Theme.TEXT, false);
            Render2D.text(ctx, "Скорость 4.3 м/с  •  Пинг 23", sx + 8, sy + 50, Theme.TEXT_DIM, false);
        } else {
            Render2D.boldText(ctx, "Заголовок / Heading", sx + 8, sy + 7, Theme.TEXT);
            Render2D.text(ctx, "Основной текст меню клиента", sx + 8, sy + 21, Theme.TEXT, false);
            Render2D.text(ctx, "Описание: плавный шрифт 0123", sx + 8, sy + 35, Theme.TEXT_DIM, false);
            Render2D.text(ctx, "АБВГДЕЁЖЗ abcdefg !?@#%", sx + 8, sy + 49, Theme.TEXT_DIM, false);
        }
        Render2D.restoreStyle(st);
        sy += ch + 6;
        paragraph(ctx, tab.equals("HUD") ? "Each HUD element can pick its own font in the HUD editor (element settings \u2192 Font)." : tab.equals("Game") ? "Missing glyphs fall back to the Minecraft font automatically." : "Menus keep one visual style: headings use the bold weight of the same family.", sx, sy, sw, Theme.TEXT_DIM);
        button(ctx, mx, my, sx, py + ph - 30, sw, 16, "Reset this tab", 3, () -> {
            if (tab.equals("HUD")) { u.hudFont.reset(); u.hudSize.reset(); u.hudWeight.reset(); u.hudBold.reset(); }
            else if (tab.equals("Game")) { g.font.reset(); g.size.reset(); g.weight.reset(); g.antialias.reset(); g.shiftY.reset(); }
            else { u.menuFont.reset(); u.menuSize.reset(); u.menuWeight.reset(); u.menuBold.reset(); u.smoothing.reset(); }
            ConfigManager.markDirty();
        });
    }

    private int weights(DrawContext ctx, int mx, int my, int sx, int sy, int sw, String label, ModeSetting w) {
        Render2D.text(ctx, label, sx, sy + 3, Theme.TEXT_DIM, false);
        int wx = sx + 34, row = 0;
        for (String m : w.modes()) {
            int bw = buttonW(m) - 6;
            if (wx + bw > sx + sw) { wx = sx + 34; sy += 16; row++; }
            chip(ctx, mx, my, wx, sy, bw, 14, m, w.is(m), () -> { w.set(m); ConfigManager.markDirty(); });
            wx += bw + 2;
        }
        return sy + 20;
    }

    private void importFont() {
        FileDialogs.openFile("Import font", null, new String[]{"*.ttf", "*.otf"}, "Fonts (TTF, OTF)", p -> {
            try {
                String n = p.getFileName().toString();
                String low = n.toLowerCase(Locale.ROOT);
                if (!low.endsWith(".ttf") && !low.endsWith(".otf")) { Notifications.error("Font not imported", "Only .ttf and .otf files are supported"); return; }
                if (Files.size(p) > 40L * 1024 * 1024) { Notifications.error("Font not imported", "File is larger than 40 MB"); return; }
                byte[] b = Files.readAllBytes(p);
                FontPreview.Info info = FontPreview.analyse(b);
                if (!info.valid()) { Notifications.error("Font not imported", info.error()); return; }
                Files.createDirectories(FontReplacer.userDir());
                Path dest = FontReplacer.userDir().resolve(n.replaceAll("[\\\\/:*?\"<>|]", "_"));
                Files.write(dest, b);
                String mode = FontFamilies.USER_PREFIX + dest.getFileName();
                FontModule.INSTANCE.font.addMode(mode);
                UiFontsModule.INSTANCE.addUserFont(mode);
                bytes.remove(mode); FontPreview.forget(mode); FontFamilies.forgetUser();
                Notifications.success("Font imported", dest.getFileName() + (info.cyrillic() ? " - Cyrillic supported" : " - " + info.missing() + " Cyrillic glyphs missing, Minecraft font is used for them"));
            } catch (Exception e) { Notifications.error("Font not imported", e.getMessage()); }
        });
    }

    private void remove(String mode) {
        try { Files.deleteIfExists(FontReplacer.userDir().resolve(mode.substring(FontFamilies.USER_PREFIX.length()))); } catch (Exception e) { Notifications.error("Font", e.getMessage()); return; }
        FontModule.INSTANCE.font.removeMode(mode);
        UiFontsModule.INSTANCE.removeUserFont(mode);
        bytes.remove(mode); FontPreview.forget(mode); FontFamilies.forgetUser();
        ConfigManager.markDirty();
    }
}
