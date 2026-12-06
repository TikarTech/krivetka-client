package dev.krivetka.client.gui.clickgui;

import dev.krivetka.client.config.ConfigManager;
import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.gui.kit.KitScreen;
import dev.krivetka.client.gui.mainmenu.KrivetkaTitleScreen;
import dev.krivetka.client.gui.widget.Paint;
import dev.krivetka.client.keybind.KeybindManager;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.module.ModuleManager;
import dev.krivetka.client.module.ui.ClickGuiModule;
import dev.krivetka.client.notification.Notifications;
import dev.krivetka.client.setting.Setting;
import dev.krivetka.client.sound.Sounds;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import java.util.*;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import org.lwjgl.glfw.GLFW;

/**
 * ClickGUI 2.0: navigation rail (favorites, recent, categories, tools), module tiles and a settings inspector.
 * Everything is immediate-mode (see KitScreen) so hit areas always match what is drawn.
 */
public final class ModernClickGuiScreen extends KitScreen {
    private static final String FAV = "fav", RECENT = "recent";
    private static String section = Category.COMBAT_VISUALS.name();
    private static String selectedId;
    private String query = "";

    public ModernClickGuiScreen(Screen parent) { super("KRIVETKA", parent); prefW = 720; prefH = 380; }

    public static void focus(Module m) { section = m.category().name(); selectedId = m.id(); }

    @Override protected boolean drawPanel() { return false; }

    @Override public void renderBackground(DrawContext ctx, int mx, int my, float delta) {
        if (parent != null && client.world == null) parent.renderBackground(ctx, mx, my, delta);
        else if (client.world == null) KrivetkaTitleScreen.drawMenuBackground(ctx, width, height);
        dev.krivetka.client.gui.KrivetkaScreen.backdrop(ctx, width, height, (float) (ClickGuiModule.INSTANCE.dim.get() / 100.0));
    }

    private ClickGuiModule cfg() { return ClickGuiModule.INSTANCE; }

    private final long openedAt = System.currentTimeMillis();
    public static final long OPEN_ANIM_MS = 950;

    /** Shrimp opening animation: a glowing shrimp swims across the menu leaving bubbles and a light sweep. */
    private void shrimpIntro(DrawContext ctx) {
        if (!cfg().openAnimation.is("Shrimp") || !Theme.animations()) return;
        float t = freezeIntroAt >= 0 ? freezeIntroAt : (System.currentTimeMillis() - openedAt) / (float) OPEN_ANIM_MS;
        if (t >= 1) return;
        float e = 1 - (1 - t) * (1 - t) * (1 - t);
        float sx = px - 40 + (pw + 80) * e, sy = py + ph * 0.42f + (float) Math.sin(t * Math.PI * 3) * ph * 0.08f;
        float fade = t < 0.8f ? 1 : (1 - t) / 0.2f;
        int acc = Theme.accent();
        // light sweep behind the shrimp
        int sw = Math.max(20, pw / 6);
        for (int i = 0; i < 6; i++) {
            int a = (int) (26 * fade * (1 - i / 6f));
            ctx.fill((int) sx - sw - i * 6, py + 2, (int) sx - i * 6, py + ph - 2, ColorUtil.withAlpha(acc, a));
        }
        // bubbles
        for (int i = 0; i < 9; i++) {
            float k = i / 9f, bx = sx - 18 - i * 14, by = sy + 8 - (float) Math.sin(t * 9 + i) * 6 - i * 2;
            if (bx < px) continue;
            Render2D.circle(ctx, bx, by, 1.5f + (i % 3), ColorUtil.withAlpha(0xFFFFFFFF, (int) (150 * fade * (1 - k))));
        }
        int size = 44;
        Render2D.glow(ctx, sx - size * 0.5f, sy - size * 0.5f, size, size, size * 0.4f, size * 0.6f, ColorUtil.withAlpha(acc, (int) (90 * fade)));
        var mat = ctx.getMatrices();
        mat.pushMatrix();
        mat.translate(sx, sy);
        mat.rotate((float) Math.sin(t * Math.PI * 3) * 0.25f);
        ctx.drawTexture(net.minecraft.client.gl.RenderPipelines.GUI_TEXTURED, dev.krivetka.client.module.ui.LoadingScreenModule.SHRIMP_GLOW, -size / 2, -size / 2, 0, 0, size, size, 512, 512, 512, 512, ColorUtil.withAlpha(ColorUtil.lerp(acc, 0xFFFFFFFF, 0.25f), (int) (255 * fade)));
        mat.popMatrix();
    }

    /** Test hook: draw the intro frozen at this progress (0..1), -1 = real time. */
    public static float freezeIntroAt = -1;
    public boolean introPlaying() { return cfg().openAnimation.is("Shrimp") && (freezeIntroAt >= 0 && freezeIntroAt < 1 || System.currentTimeMillis() - openedAt < OPEN_ANIM_MS); }

    @Override public void render(DrawContext ctx, int mx, int my, float delta) {
        if (cfg().openAnimation.is("Off")) skipOpenAnimation();
        super.render(ctx, mx, my, delta);
        shrimpIntro(ctx);
    }

    @Override protected void content(DrawContext ctx, int mx, int my, float delta) {
        Paint.panel(ctx, px, py, pw, ph);
        final int topH = 32;
        drawTabs(ctx, mx, my, px, py, pw, topH);
        int leftW = Math.max(108, Math.min(128, pw / 6));
        int rightW = pw >= 560 ? Math.min(176, pw / 4) : 0;
        int bodyY = py + topH + 2, bodyH = ph - topH - 8;
        int cx = px + leftW + 12, cw = pw - leftW - rightW - (rightW > 0 ? 12 : 4) - 12 - 4;
        boolean recent = section.equals(RECENT) && query.isEmpty();

        List<Module> list = modules();
        Module sel = selectedId == null ? null : ModuleManager.byId(selectedId);
        if (!recent && (sel == null || (!list.contains(sel) && query.isEmpty()))) sel = list.isEmpty() ? null : list.get(0);
        selectedId = sel == null ? null : sel.id();

        drawModuleList(ctx, mx, my, list, px + 6, bodyY, leftW, bodyH);
        if (recent) {
            drawRecent(ctx, mx, my, cx, bodyY + 2, pw - leftW - 24, bodyH - 18);
        } else if (sel != null) {
            drawCenter(ctx, mx, my, sel, cx, bodyY, cw, bodyH);
            if (rightW > 0) drawPreview(ctx, mx, my, sel, px + pw - rightW - 8, bodyY, rightW, bodyH);
        } else {
            String msg = section.equals(FAV) && query.isEmpty() ? "No favorites yet - click \u2605 on any module" : "Nothing matches \"" + query + "\"";
            Render2D.centeredText(ctx, msg, cx + cw / 2, bodyY + 40, Theme.TEXT_FAINT, false);
        }
        String status = !hint.isEmpty() && cfg().descriptions.on() ? hint
                : "Click selects  \u2022  toggle switches a module  \u2022  \u2605 favorite  \u2022  " + KeybindManager.keyName(cfg().key()) + " closes";
        hint = "";
        Render2D.text(ctx, Render2D.ellipsis(status, pw - leftW - 30), px + leftW + 12, py + ph - 12, Theme.TEXT_FAINT, false);
    }

    // ------------------------------------------------------------------ top tabs

    private record Tab(String id, String label) {}

    private void drawTabs(DrawContext ctx, int mx, int my, int x, int y, int w, int h) {
        List<Tab> tabs = new ArrayList<>();
        tabs.add(new Tab(FAV, "\u2605"));
        tabs.add(new Tab(RECENT, "\u27F2"));
        for (Category c : Category.values()) tabs.add(new Tab(c.name(), c.display()));
        int fw = Math.min(120, w / 6);
        int closeX = x + w - 8 - 18;
        int searchX = closeX - 6 - fw;
        int avail = searchX - (x + 14) - 8;
        int textSum = 0;
        for (Tab t : tabs) textSum += Render2D.width(t.label());
        int pad = Math.max(5, Math.min(11, (avail - textSum) / (tabs.size() * 2)));
        int tx = x + 14;
        for (Tab t : tabs) {
            int tw = Render2D.width(t.label());
            boolean sel = query.isEmpty() && section.equals(t.id());
            boolean hov = hover(mx, my, tx - pad, y + 4, tw + pad * 2, h - 6);
            float a = anim("tab" + t.id(), sel ? 1 : 0).update(sel ? 1 : 0, 14);
            int col = sel ? Theme.TEXT : hov ? Theme.TEXT : Theme.TEXT_DIM;
            Render2D.text(ctx, t.label(), tx, y + 11, col, false);
            if (a > 0.01f) {
                int uw = Math.round((tw + 4) * a);
                Render2D.roundRect(ctx, tx - 2 + (tw + 4 - uw) / 2, y + h - 4, uw, 2, 1, Theme.accent());
            }
            final String id = t.id();
            region(tx - pad, y + 4, tw + pad * 2, h - 6, b -> { Sounds.click(); section = id; query = ""; commitFocus(); resetScroll("mods"); selectedId = null; });
            tx += tw + pad * 2;
        }
        field(ctx, mx, my, "search", searchX, y + 8, fw, 16, query, "\u2315 Search", true, v -> { query = v; resetScroll("mods"); });
        ghostButton(ctx, mx, my, closeX, y + 8, 18, 16, "\u00D7", this::close);
        ctx.fill(x + 8, y + h, x + w - 8, y + h + 1, Theme.BORDER);
    }

    // ------------------------------------------------------------------ module list (left)

    private List<Module> modules() {
        List<Module> out = new ArrayList<>();
        if (!query.isEmpty()) {
            String q = query.toLowerCase(Locale.ROOT);
            for (Module m : ModuleManager.all()) if (matches(m, q)) out.add(m);
            return out;
        }
        if (section.equals(FAV)) return cfg().favoriteModules();
        try { return ModuleManager.inCategory(Category.valueOf(section)); }
        catch (IllegalArgumentException e) { section = Category.COMBAT_VISUALS.name(); return ModuleManager.inCategory(Category.COMBAT_VISUALS); }
    }

    static boolean matches(Module m, String q) {
        if (m.name().toLowerCase(Locale.ROOT).contains(q) || m.description().toLowerCase(Locale.ROOT).contains(q) || m.id().contains(q)) return true;
        for (Setting<?> s : m.settings()) if (s.isVisible() && s.name().toLowerCase(Locale.ROOT).contains(q)) return true;
        return false;
    }

    private String matchedSetting(Module m) {
        if (query.isEmpty()) return null;
        String q = query.toLowerCase(Locale.ROOT);
        if (m.name().toLowerCase(Locale.ROOT).contains(q)) return null;
        for (Setting<?> s : m.settings()) if (s.isVisible() && s.name().toLowerCase(Locale.ROOT).contains(q)) return s.name();
        return null;
    }

    private void drawModuleList(DrawContext ctx, int mx, int my, List<Module> mods, int x, int y, int w, int h) {
        String title = !query.isEmpty() ? "Search" : section.equals(FAV) ? "Favorites" : section.equals(RECENT) ? "Recent" : Category.valueOf(section).display();
        Render2D.text(ctx, Render2D.ellipsis(title, w - 8), x + 4, y + 4, Theme.TEXT_DIM, false);
        int footer = 56;
        int listY = y + 16, listH = h - 16 - footer;
        int cy = beginScroll(ctx, "mods", x - 2, listY, w + 4, listH);
        int rh = 26, gap = 4;
        if (section.equals(RECENT) && query.isEmpty()) {
            Render2D.text(ctx, "See the list on the right", x + 4, cy + 6, Theme.TEXT_FAINT, false);
            endScroll(ctx, cy + 20);
        } else {
            for (int i = 0; i < mods.size(); i++) {
                int ry = cy + i * (rh + gap);
                if (rowVisible(ry, rh)) moduleRow(ctx, mx, my, mods.get(i), x, ry, w, rh);
            }
            endScroll(ctx, cy + mods.size() * (rh + gap));
        }
        // footer
        int by = y + h - footer;
        int bw = (w - 4 * 4) / 5;
        ghostIcon(ctx, mx, my, x, by, bw, "\u25A6", "Tools", () -> client.setScreen(new dev.krivetka.client.gui.tools.ToolsScreen(this)));
        ghostIcon(ctx, mx, my, x + (bw + 4), by, bw, "\u25D0", "Theme Studio", () -> client.setScreen(new dev.krivetka.client.gui.theme.ThemeStudioScreen(this)));
        ghostIcon(ctx, mx, my, x + 2 * (bw + 4), by, bw, "\u2630", "Configs", () -> client.setScreen(new dev.krivetka.client.gui.config.ConfigScreen(this)));
        ghostIcon(ctx, mx, my, x + 3 * (bw + 4), by, bw, "H", "HUD editor (" + KeybindManager.keyName(dev.krivetka.client.module.ui.HudEditorModule.INSTANCE.key()) + ")", () -> client.setScreen(new dev.krivetka.client.gui.hud.HudEditorScreen(this)));
        ghostIcon(ctx, mx, my, x + 4 * (bw + 4), by, bw, "C", "Switch to the classic 1.x menu", () -> { cfg().style.set("Classic"); ConfigManager.markDirty(); client.setScreen(new ClickGuiScreen(parent)); });
        button(ctx, mx, my, x, by + 20, w, 15, "\u23FB  Disable all", 3, this::askDisableAll);
        if (hover(mx, my, x, by + 20, w, 15)) hint = "Turns every KRIVETKA function off and saves your settings";
        button(ctx, mx, my, x, by + 38, w, 15, "Self-Destruct", 2, this::askSelfDestruct);
        if (hover(mx, my, x, by + 38, w, 15)) hint = "Hides the whole client; a recovery code appears in your local chat";
    }

    private void askDisableAll() {
        confirm("Are you sure you want to turn off all KRIVETKA CLIENT functions?", "All modules, visual and cosmetic effects stop. Settings are kept, functions can be turned on again manually.", "Confirm", () -> {
            int n = dev.krivetka.client.ClientControl.disableAll();
            dev.krivetka.client.notification.Notifications.info("All functions disabled", n + " modules turned off, settings saved");
        });
    }

    private void askSelfDestruct() {
        confirm("Do you really want to disable KRIVETKA CLIENT?", "The client interface disappears. A recovery code is shown in your local chat \u2014 type it into chat to bring everything back.", "Confirm", dev.krivetka.client.ClientControl::selfDestruct);
    }

    private void ghostIcon(DrawContext ctx, int mx, int my, int x, int y, int w, String glyph, String tip, Runnable r) {
        boolean hov = hover(mx, my, x, y, w, 16);
        Render2D.roundRect(ctx, x, y, w, 16, 4, hov ? Theme.SURFACE_2 : Theme.SURFACE);
        Render2D.centeredText(ctx, glyph, x + w / 2, y + 4, hov ? Theme.TEXT : Theme.TEXT_DIM, false);
        if (hov) hint = tip;
        region(x, y, w, 16, b -> { if (b == 0) { Sounds.click(); r.run(); } });
    }

    private void moduleRow(DrawContext ctx, int mx, int my, Module m, int x, int y, int w, int h) {
        boolean hov = hover(mx, my, x, y, w, h);
        boolean sel = m.id().equals(selectedId);
        boolean on = m.isEnabled() && m.toggleable();
        float hv = anim("mh" + m.id(), 0).update(hov ? 1 : 0, 16);
        float ov = anim("mo" + m.id(), on ? 1 : 0).update(on ? 1 : 0, 14);
        int r = 7;
        int base = ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_2, Math.max(hv, sel ? 1f : 0f));
        Render2D.roundRect(ctx, x, y, w, h, r, base);
        if (ov > 0.01f) Render2D.roundRect(ctx, x + 3, y + 5, 2, h - 10, 1, ColorUtil.mulAlpha(Theme.accent(), ov));
        if (sel) {
            if (Theme.glow()) Render2D.glow(ctx, x, y, w, h, r, 4, Theme.accentGlowA(60));
            Render2D.roundOutline(ctx, x, y, w, h, r, 1, ColorUtil.withAlpha(Theme.accent(), 235));
        }
        int tw = w - 14 - (m.toggleable() ? 22 : 0);
        Render2D.text(ctx, Render2D.ellipsis(m.name(), tw), x + 10, y + 9, sel || on ? Theme.TEXT : Theme.TEXT_DIM, false);
        if (hov) hint = m.description();
        region(x, y, w, h, b -> {
            Sounds.click();
            if (b == 2) { cfg().toggleFavorite(m); return; }
            selectedId = m.id(); resetScroll("ins");
        });
        if (m.toggleable()) {
            int tx = x + w - 21, ty = y + (h - 10) / 2;
            Paint.toggle(ctx, tx, ty, ov);
            region(tx - 2, y + 2, 22, h - 4, b -> { if (b == 0) { m.toggle(); Sounds.toggle(m.isEnabled()); ConfigManager.markDirty(); } });
        }
    }

    // ------------------------------------------------------------------ centre: title + settings

    private void drawCenter(DrawContext ctx, int mx, int my, Module m, int x, int y, int w, int h) {
        // title row: big name, toggle, Bind chip
        float scale = 1.45f;
        int titleW = Math.round(Render2D.width(m.name()) * scale);
        var mat = ctx.getMatrices();
        mat.pushMatrix();
        mat.translate(x + 2, y + 6);
        mat.scale(scale, scale);
        Render2D.boldText(ctx, Render2D.ellipsis(m.name(), Math.round((w - 120) / scale)), 0, 0, Theme.TEXT);
        mat.popMatrix();
        int shown = Math.min(titleW, w - 120);
        if (m.toggleable()) {
            float on = anim("ct" + m.id(), m.isEnabled() ? 1 : 0).update(m.isEnabled() ? 1 : 0, 14);
            int tx = x + 2 + shown + 10;
            Paint.toggle(ctx, tx, y + 7, on);
            region(tx - 2, y + 4, 24, 16, b -> { if (b == 0) { m.toggle(); Sounds.toggle(m.isEnabled()); ConfigManager.markDirty(); } });
        }
        int kw = 62;
        keyChip(ctx, mx, my, "modkey", x + w - kw, y + 6, kw, 15, m.key(), k -> {
            Module other = k < 0 ? null : KeybindManager.moduleConflict(k, m);
            m.setKey(k);
            if (other != null) Notifications.warn("Key conflict", KeybindManager.keyName(k) + " is also bound to " + other.name());
        });
        boolean fav = cfg().isFavorite(m);
        button(ctx, mx, my, x + w - kw - 4 - 18, y + 6, 18, 15, fav ? "\u2605" : "\u2606", fav ? 4 : 1, () -> cfg().toggleFavorite(m));
        int ty = y + 30;
        for (String line : wrap(m.description(), w - 4)) { if (ty > y + 52) break; Render2D.text(ctx, line, x + 2, ty, Theme.DESC, false); ty += 10; }
        ty += 6;
        int sy = beginScroll(ctx, "ins", x - 2, ty, w + 4, y + h - 20 - ty);
        int end = settingRows(ctx, mx, my, m, x + 2, sy, w - 10);
        if (end == sy) { Render2D.text(ctx, "No settings", x + 2, sy + 4, Theme.TEXT_FAINT, false); end += 16; }
        endScroll(ctx, end + 4);
    }

    // ------------------------------------------------------------------ right: live preview

    private void drawPreview(DrawContext ctx, int mx, int my, Module m, int x, int y, int w, int h) {
        Render2D.roundRect(ctx, x, y, w, h, Theme.radius(), 0x30000000);
        Render2D.boldText(ctx, "Live preview", x + 10, y + 10, Theme.TEXT);
        int rx = x + w - 22;
        boolean rh = hover(mx, my, rx - 2, y + 6, 18, 16);
        Render2D.text(ctx, "\u21BB", rx + 3, y + 10, rh ? Theme.TEXT : Theme.TEXT_DIM, false);
        if (rh) hint = "Reset this module to defaults";
        region(rx - 2, y + 6, 18, 16, b -> confirm("Reset " + m.name() + "?", "All settings of this module return to defaults.", "Reset", () -> {
            boolean was = m.isEnabled(); int key = m.key();
            m.resetToDefaults(); m.setEnabled(was); m.setKey(key);
            ConfigManager.markDirty();
            Notifications.info(m.name(), "Settings reset");
        }));

        int bx = x + 8, bw = w - 16, by = y + 28, bh = Math.min(120, Math.max(70, h / 3));
        // sky + ground scene
        ctx.enableScissor(bx, by, bx + bw, by + bh);
        ctx.fillGradient(bx, by, bx + bw, by + bh, 0xFF2A3560, 0xFFE59A62);
        ctx.fill(bx, by + bh - 14, bx + bw, by + bh, 0xFF2F4A2A);
        ctx.fill(bx, by + bh - 14, bx + bw, by + bh - 12, 0xFF4F7A3A);
        double t = System.currentTimeMillis() / 1000.0;
        if (m instanceof dev.krivetka.client.module.world.AutumnModule a) previewAutumn(ctx, a, bx, by, bw, bh, t);
        else if (m instanceof dev.krivetka.client.module.animation.HoldMyItemsModule hm) previewHmi(ctx, hm, bx, by, bw, bh, t);
        else {
            for (int i = 0; i < 14; i++) {
                float px2 = bx + (float) ((i * 37 + t * 9) % bw), py2 = by + 6 + (float) ((i * 23 + Math.sin(t + i) * 6) % (bh - 24));
                Render2D.circle(ctx, px2, py2, 1.2f, 0x55FFFFFF);
            }
            Render2D.centeredText(ctx, Render2D.ellipsis(m.name(), bw - 8), bx + bw / 2, by + bh / 2 - 4, 0xCCFFFFFF, true);
        }
        ctx.disableScissor();
        Render2D.roundOutline(ctx, bx, by, bw, bh, 4, 1, Theme.BORDER);

        int ty = by + bh + 8;
        if (m.toggleable()) {
            int left = dev.krivetka.client.module.ModulePreview.secondsLeft(m);
            button(ctx, mx, my, bx, ty, bw, 16, left > 0 ? "\u25B6 Preview " + left + "s" : "\u25B6 Preview in world 10s", left > 0 ? 4 : 1, () -> {
                if (dev.krivetka.client.module.ModulePreview.active(m)) dev.krivetka.client.module.ModulePreview.stop(); else dev.krivetka.client.module.ModulePreview.start(m);
            });
            ty += 22;
        }
        for (String line : wrap("The preview above is a schematic. Use the button to try the module in your world.", bw)) {
            if (ty > y + h - 10) break;
            Render2D.text(ctx, line, bx, ty, Theme.TEXT_FAINT, false); ty += 10;
        }
    }

    private void previewAutumn(DrawContext ctx, dev.krivetka.client.module.world.AutumnModule a, int bx, int by, int bw, int bh, double t) {
        boolean shrimp = a.particle.is("Shrimps");
        int n = Math.max(8, Math.min(34, a.amount.i() / 60));
        float sz = (shrimp ? 13f : 11f) * a.size.f();
        double sp = a.speed.get();
        int ground = by + bh - 12;
        var mat = ctx.getMatrices();
        for (int i = 0; i < n; i++) {
            double fall = ((i * 53.0 + t * 26.0 * sp) % (bh + 16)) - 8;
            double sway = Math.sin(t * 1.7 * sp + i * 1.3) * 9 + Math.sin(i * 7.0) * bw * 0.04;
            float lx = bx + (float) (((i * 41.0) % bw) + sway), ly = by + (float) fall;
            if (ly > ground - 2) continue;
            float rot = (float) (t * 1.6 * sp + i);
            int col = ColorUtil.withAlpha(dev.krivetka.client.module.world.AutumnModule.previewColor(i, shrimp), Math.round(255 * Math.min(1f, a.clearance.f())));
            drawSprite(ctx, mat, dev.krivetka.client.module.world.AutumnModule.previewTexture(i, shrimp, a.shapes.on()), lx, ly, sz, rot, col);
        }
        int g = Math.min(14, a.groundLeaves.i() / 25);
        for (int i = 0; i < g; i++) {
            float lx = bx + 6 + (i * 29 % Math.max(1, bw - 12));
            int col = ColorUtil.withAlpha(dev.krivetka.client.module.world.AutumnModule.previewColor(i + 3, shrimp), 220);
            drawSprite(ctx, mat, dev.krivetka.client.module.world.AutumnModule.previewTexture(i + 3, shrimp, a.shapes.on()), lx, ground + 3 + (i % 3), sz * 0.75f, i * 1.1f, col);
        }
    }

    private static void drawSprite(DrawContext ctx, org.joml.Matrix3x2fStack mat, String tex, float cx, float cy, float size, float rot, int color) {
        int s = Math.max(4, Math.round(size));
        int texSize = tex.equals("shrimp") ? 64 : 128;
        Identifier id = Identifier.of("krivetka", "textures/fx/" + tex + ".png");
        mat.pushMatrix();
        mat.translate(cx, cy);
        mat.rotate(rot);
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, id, -s / 2, -s / 2, 0, 0, s, s, texSize, texSize, texSize, texSize, color);
        mat.popMatrix();
    }

    private void previewHmi(DrawContext ctx, dev.krivetka.client.module.animation.HoldMyItemsModule hm, int bx, int by, int bw, int bh, double t) {
        ItemStack[] bar = {new ItemStack(Items.NETHERITE_SWORD), new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.GOLDEN_APPLE), new ItemStack(Items.BOW)};
        int slot = (int) (t / 2.2) % bar.length;
        double sub = (t / 2.2) % 1.0;
        double swap = sub < 0.18 ? sub / 0.18 : 1.0;                 // raise animation
        double eased = hm.easeEquip.on() ? swap * swap * (3 - 2 * swap) : swap;
        float sway = hm.sway.f();
        double bob = hm.bob.f() * 1.2;
        var mat = ctx.getMatrices();
        mat.pushMatrix();
        mat.translate((float) (bx + bw * 0.68 + Math.sin(t * 1.4) * 4 * sway), (float) (by + bh * 0.62 + (1 - eased) * 26 + Math.abs(Math.sin(t * 3.0)) * 2 * bob));
        mat.rotate((float) (Math.sin(t * 1.4 - 0.6) * 0.14 * sway - 0.35));
        mat.scale(3.4f, 3.4f);
        ctx.drawItem(bar[slot], -8, -8);
        mat.popMatrix();
        int sw = 12, total = sw * 7, sx = bx + (bw - total) / 2, sy = by + bh - 13;
        for (int i = 0; i < 7; i++) {
            int xx = sx + i * sw;
            ctx.fill(xx, sy, xx + sw - 1, sy + 11, i == slot ? 0xCCFFFFFF : 0x66000000);
            ctx.fill(xx + 1, sy + 1, xx + sw - 2, sy + 10, 0xAA1A1A22);
            if (i < bar.length) {
                var m2 = ctx.getMatrices();
                m2.pushMatrix(); m2.translate(xx + 1, sy + 1); m2.scale(0.55f, 0.55f);
                ctx.drawItem(bar[i], 0, 0);
                m2.popMatrix();
            }
        }
    }

    // ------------------------------------------------------------------ recent

    private void drawRecent(DrawContext ctx, int mx, int my, int x, int y, int w, int h) {
        List<String> rec = cfg().recent();
        int cy = beginScroll(ctx, "tiles", x - 2, y, w + 4, h);
        if (rec.isEmpty()) Render2D.centeredText(ctx, "Settings you change will appear here", x + w / 2, cy + 30, Theme.TEXT_FAINT, false);
        for (String k : new ArrayList<>(rec)) {
            int slash = k.indexOf('/');
            if (slash < 0) continue;
            Module m = ModuleManager.byId(k.substring(0, slash));
            if (m == null) continue;
            Setting<?> st = null;
            for (Setting<?> s : m.settings()) if (s.id().equals(k.substring(slash + 1))) st = s;
            if (st == null) continue;
            boolean hov = hover(mx, my, x, cy, w, 24);
            Render2D.roundRect(ctx, x, cy, w, 24, 5, hov ? Theme.SURFACE_2 : Theme.SURFACE);
            Render2D.text(ctx, m.name() + "  \u203A  " + st.name(), x + 8, cy + 4, Theme.TEXT, false);
            Render2D.text(ctx, Render2D.ellipsis(m.category().display() + "  \u2022  " + valueOf(st), w - 16), x + 8, cy + 14, Theme.VALUE, false);
            region(x, cy, w, 24, b -> { Sounds.click(); section = m.category().name(); query = ""; selectedId = m.id(); resetScroll("ins"); resetScroll("mods"); });
            cy += 27;
        }
        endScroll(ctx, cy);
    }

    static String valueOf(Setting<?> s) {
        if (s instanceof dev.krivetka.client.setting.NumberSetting n) return n.display();
        if (s instanceof dev.krivetka.client.setting.BoolSetting b) return b.on() ? "On" : "Off";
        if (s instanceof dev.krivetka.client.setting.ColorSetting c) return ColorUtil.hex(c.argb());
        if (s instanceof dev.krivetka.client.setting.KeySetting k) return KeybindManager.keyName(k.key());
        return String.valueOf(s.get());
    }

    @Override protected boolean onKey(KeyInput input) {
        int k = input.key();
        if (k == cfg().key() && k >= 0) { close(); return true; }
        if (k == GLFW.GLFW_KEY_F && (input.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0) { focusId = null; return true; }
        return false;
    }

    @Override public void close() { super.close(); ConfigManager.saveAsync(); }
}
