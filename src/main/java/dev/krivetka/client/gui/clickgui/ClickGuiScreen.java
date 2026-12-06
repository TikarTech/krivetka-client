package dev.krivetka.client.gui.clickgui;

import dev.krivetka.client.config.ConfigManager;
import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.gui.config.ConfigScreen;
import dev.krivetka.client.gui.hud.HudEditorScreen;
import dev.krivetka.client.gui.widget.KTextField;
import dev.krivetka.client.gui.widget.Paint;
import dev.krivetka.client.keybind.KeybindManager;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.module.ModuleManager;
import dev.krivetka.client.module.ui.ClickGuiModule;
import dev.krivetka.client.notification.Notifications;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.Anim;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import java.util.*;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/**
 * Module menu. Content is laid out by a single walk() routine that is used both for
 * drawing and for hit-testing, so the visuals and click areas can never drift apart.
 */
public final class ClickGuiScreen extends Screen implements dev.krivetka.client.gui.KrivetkaScreen {
    private static final int HEADER = 30, SIDEBAR = 120, PICKER_H = 62, STATUS = 14;
    private static int CARD_H = 26, ROW = 18;
    private static boolean favView;
    private KeySetting listeningKey;
    private Module curMod; private Setting<?> curSet;
    private static void density() { float d = Theme.density(); CARD_H = Math.round(26 * d); ROW = Math.round(18 * d); }
    private static Category lastCategory = Category.COMBAT_VISUALS;
    private static final Set<String> EXPANDED = new HashSet<>();

    private final Screen parent;
    private int wx, wy, ww, wh;
    private Category category = lastCategory;
    private KTextField search;
    private String query = "";
    private final Anim scrollAnim = new Anim(0);
    private double scrollTarget;
    private int contentHeight;
    private final Map<String, Anim> anims = new HashMap<>();
    private final Anim open = new Anim(0);
    private final Anim catIndicator = new Anim(0);

    // interaction state
    private boolean draggingWindow, resizing;
    private double dragOffX, dragOffY;
    private NumberSetting activeSlider; private int sliderX, sliderW;
    private ColorSetting activeColor; private int colorPart; private int cpX, cpY, cpW, cpH; // part: 1=SV 2=H 3=A
    private ColorSetting openPicker;
    private Module listening;
    private TextSetting editingText;
    private ModeSetting openDropdown; private int ddX, ddY, ddW;
    private String hint = "";

    // walk() click parameters
    private double cmx, cmy; private int cbutton = -1; private boolean handled;

    public ClickGuiScreen() { this(null); }

    /** Open the menu on a specific module's category with its settings expanded. */
    public static void focus(Module m) { lastCategory = m.category(); EXPANDED.add(m.id()); ModernClickGuiScreen.focus(m); }
    public ClickGuiScreen(Screen parent) { super(Text.literal("KRIVETKA ClickGUI")); this.parent = parent; }

    private ClickGuiModule cfg() { return ClickGuiModule.INSTANCE; }

    @Override protected void init() {
        ww = Math.min(Math.max(300, cfg().winW.i()), width - 10);
        wh = Math.min(Math.max(180, cfg().winH.i()), height - 10);
        wx = cfg().winX.get() < 0 ? (width - ww) / 2 : cfg().winX.i();
        wy = cfg().winY.get() < 0 ? (height - wh) / 2 : cfg().winY.i();
        clampWindow();
        search = addDrawableChild(new KTextField(textRenderer, 0, 0, 120, 16, "Search modules"));
        search.setText(query);
        search.setChangedListener(s -> { query = s; scrollTarget = 0; });
        layoutSearch();
    }

    private void layoutSearch() { search.setBox(wx + ww - 128 - 8, wy + 7, 128, 16); }

    private void clampWindow() {
        ww = Math.min(ww, width - 4); wh = Math.min(wh, height - 4);
        wx = Math.max(2, Math.min(wx, width - ww - 2));
        wy = Math.max(2, Math.min(wy, height - wh - 2));
    }

    /** Trims text to a pixel width, ending with an ellipsis when cut (full text is shown in the status bar on hover). */
    private static String fit(String s, int maxW) {
        if (Render2D.width(s) <= maxW) return s;
        String e = "\u2026";
        return Render2D.trim(s, Math.max(0, maxW - Render2D.width(e))).stripTrailing() + e;
    }

    private Anim anim(String key, float init) { return anims.computeIfAbsent(key, k -> new Anim(init)); }

    @Override public boolean shouldPause() { return false; }

    @Override public void renderBackground(DrawContext ctx, int mx, int my, float delta) {
        if (parent != null && client.world == null) parent.renderBackground(ctx, mx, my, delta);
        dev.krivetka.client.gui.KrivetkaScreen.backdrop(ctx, width, height, (float) (cfg().dim.get() / 100.0));
    }

    // ---------------------------------------------------------------- rendering

    @Override public void render(DrawContext ctx, int mx, int my, float delta) {
        float o = open.update(1, 10);
        density();
        hint = "";
        var m = ctx.getMatrices();
        m.pushMatrix();
        float s = 0.96f + 0.04f * o;
        m.translate(wx + ww / 2f, wy + wh / 2f); m.scale(s, s); m.translate(-(wx + ww / 2f), -(wy + wh / 2f));

        Paint.panel(ctx, wx, wy, ww, wh);
        // header
        Render2D.roundRect(ctx, wx, wy, ww, HEADER, Theme.radius(), 0x30000000);
        ctx.drawTexture(net.minecraft.client.gl.RenderPipelines.GUI_TEXTURED, dev.krivetka.client.gui.mainmenu.KrivetkaTitleScreen.SHRIMP,
                wx + 8, wy + 7, 0, 0, 16, 16, 64, 64, 64, 64, Theme.accent());
        Paint.logo(ctx, wx + 28, wy + 11, 1f, 1f);
        int hx = wx + 28 + Paint.logoWidth(1f) + 12;
        hx = headerButton(ctx, mx, my, hx, "HUD Editor", "Open the HUD editor (" + KeybindManager.keyName(dev.krivetka.client.module.ui.HudEditorModule.INSTANCE.key()) + ")");
        hx = headerButton(ctx, mx, my, hx, "Configs", "Create, load and delete configurations");
        hx = headerButton(ctx, mx, my, hx, "Tools", "All KRIVETKA tools: theme studio, crosshair, keybinds, notifications, mods ...");
        hx = headerButton(ctx, mx, my, hx, "Modern", "Switch to ClickGUI 2.0 (Interface > ClickGUI > Menu style)");
        if (hx + 60 < ww + wx - 140) Render2D.text(ctx, fit("Config: " + ConfigManager.active(), wx + ww - 140 - hx - 4), hx + 4, wy + 11, Theme.TEXT_FAINT, false);

        drawSidebar(ctx, mx, my);

        // content
        int cx = wx + SIDEBAR, cy = wy + HEADER, cw = ww - SIDEBAR, ch = wh - HEADER - STATUS;
        float sc = scrollAnim.update((float) scrollTarget, 14);
        ctx.enableScissor(cx, cy, cx + cw, cy + ch);
        contentHeight = walk(ctx, mx, my, cx + 8, cy + 6 - Math.round(sc), cw - 16, true);
        ctx.disableScissor();
        double maxScroll = Math.max(0, contentHeight - ch + 10);
        if (scrollTarget > maxScroll) scrollTarget = maxScroll;
        if (maxScroll > 0) {
            int barH = Math.max(16, (int) (ch * ch / (double) (contentHeight + 10)));
            int barY = cy + (int) ((ch - barH) * (sc / maxScroll));
            Render2D.roundRect(ctx, wx + ww - 4, Math.max(cy, Math.min(cy + ch - barH, barY)), 2, barH, 1, 0x50FFFFFF);
        }

        // status bar
        int sy = wy + wh - STATUS;
        ctx.fill(wx + SIDEBAR, sy, wx + ww - 1, sy + 1, Theme.BORDER);
        String status = listening != null ? "Press a key for " + listening.name() + "  \u2022  Esc cancel  \u2022  Del unbind"
                : (cfg().descriptions.on() && !hint.isEmpty() ? hint : "Right-click a module to expand  \u2022  " + KeybindManager.keyName(cfg().key()) + " opens this menu");
        Render2D.text(ctx, fit(status, ww - SIDEBAR - 24), wx + SIDEBAR + 8, sy + 3, listening != null ? Theme.accent() : Theme.TEXT_FAINT, false);
        // resize grip
        int gx = wx + ww - 8, gy = wy + wh - 8;
        for (int i = 0; i < 3; i++) ctx.fill(gx + i * 2, gy + 4 - i * 2, gx + i * 2 + 1, gy + 5 - i * 2 + i * 2, 0x60FFFFFF);

        super.render(ctx, mx, my, delta); // search field

        if (openDropdown != null) drawDropdown(ctx, mx, my);
        m.popMatrix();
    }

    private int headerButton(DrawContext ctx, int mx, int my, int x, String label, String tip) {
        int w = Render2D.width(label) + 12;
        boolean hov = Render2D.hovered(mx, my, x, wy + 7, w, 16);
        if (hov) hint = tip;
        Render2D.roundRect(ctx, x, wy + 7, w, 16, 4, hov ? Theme.SURFACE_3 : Theme.SURFACE_2);
        Render2D.text(ctx, label, x + 6, wy + 11, hov ? Theme.TEXT : Theme.TEXT_DIM, false);
        return x + w + 4;
    }

    private void drawSidebar(DrawContext ctx, int mx, int my) {
        int x = wx + 6, y = wy + HEADER + 6;
        Category[] cats = Category.values();
        int selIdx = favView ? cats.length : category.ordinal();
        float ind = catIndicator.update(selIdx, 16);
        boolean searching = !query.isEmpty();
        if (!searching) Render2D.roundRect(ctx, x, y + Math.round(ind * 20), SIDEBAR - 12, 18, 4, ColorUtil.withAlpha(Theme.accent(), 45));
        if (!searching) Render2D.roundRect(ctx, x, y + Math.round(ind * 20) + 4, 2, 10, 1, Theme.accent());
        for (int i = 0; i < cats.length; i++) {
            Category c = cats[i];
            int ry = y + i * 20;
            boolean hov = Render2D.hovered(mx, my, x, ry, SIDEBAR - 12, 18);
            int count = 0, on = 0;
            for (Module m : ModuleManager.inCategory(c)) { count++; if (m.isEnabled() && m.toggleable()) on++; }
            int col = (!searching && !favView && c == category) ? Theme.TEXT : hov ? 0xFFCFCFDC : Theme.TEXT_DIM;
            String n = on > 0 ? on + "/" + count : String.valueOf(count);
            Render2D.text(ctx, fit(c.display(), SIDEBAR - 32 - Render2D.width(n)), x + 8, ry + 5, col, false);
            Render2D.text(ctx, n, x + SIDEBAR - 16 - Render2D.width(n), ry + 5, on > 0 ? Theme.accent() : Theme.TEXT_FAINT, false);
        }
        {
            int ry = y + cats.length * 20;
            boolean hov = Render2D.hovered(mx, my, x, ry, SIDEBAR - 12, 18);
            int col = (!searching && favView) ? Theme.TEXT : hov ? 0xFFCFCFDC : Theme.TEXT_DIM;
            String n = String.valueOf(cfg().favoriteModules().size());
            Render2D.text(ctx, "\u2605 Favorites", x + 8, ry + 5, col, false);
            Render2D.text(ctx, n, x + SIDEBAR - 16 - Render2D.width(n), ry + 5, Theme.WARNING, false);
        }
        ctx.fill(wx + SIDEBAR - 1, wy + HEADER, wx + SIDEBAR, wy + wh - 4, Theme.BORDER);
    }

    private List<Module> visibleModules() {
        if (query.isEmpty()) return favView ? cfg().favoriteModules() : ModuleManager.inCategory(category);
        String q = query.toLowerCase(Locale.ROOT);
        List<Module> out = new ArrayList<>();
        for (Module m : ModuleManager.all())
            if (m.name().toLowerCase(Locale.ROOT).contains(q) || m.description().toLowerCase(Locale.ROOT).contains(q) || m.id().contains(q)) out.add(m);
        return out;
    }

    /**
     * Lays out the module list. When draw is true it renders; otherwise it hit-tests the
     * pending click (cmx/cmy/cbutton). Returns total content height.
     */
    private int walk(DrawContext ctx, double mx, double my, int x, int y0, int w, boolean draw) {
        int y = y0;
        int clipTop = wy + HEADER, clipBottom = wy + wh - STATUS;
        boolean inClip = my >= clipTop && my < clipBottom;
        List<Module> mods = visibleModules();
        if (mods.isEmpty() && draw) Render2D.centeredText(ctx, "No modules match \"" + query + "\"", x + w / 2, y + 20, Theme.TEXT_FAINT, false);
        for (Module mod : mods) {
            boolean expanded = EXPANDED.contains(mod.id());
            float ex = anim("exp:" + mod.id(), expanded ? 1 : 0).update(expanded ? 1 : 0, 16);
            int settingsH = settingsHeight(mod);
            int bodyH = Math.round(settingsH * ex);
            int cardH = CARD_H + bodyH;
            boolean hovCard = inClip && Render2D.hovered(mx, my, x, y, w, CARD_H);
            if (draw) {
                float hv = anim("hov:" + mod.id(), 0).update(hovCard ? 1 : 0, 18);
                Render2D.roundRect(ctx, x, y, w, cardH, Math.min(Theme.radius(), 5), ColorUtil.lerp(Theme.SURFACE, Theme.SURFACE_2, hv));
                float on = anim("on:" + mod.id(), mod.isEnabled() ? 1 : 0).update(mod.isEnabled() ? 1 : 0, 16);
                if (mod.toggleable() && on > 0.01f) Render2D.roundRect(ctx, x, y + 6, 2, CARD_H - 12, 1, ColorUtil.mulAlpha(Theme.accent(), on));
                Render2D.text(ctx, mod.name(), x + 10, y + 5, Theme.TEXT, false);
                String desc = fit(mod.description(), w - 166);
                Render2D.text(ctx, desc, x + 10, y + 15, Theme.TEXT_FAINT, false);
                if (!query.isEmpty()) Render2D.text(ctx, mod.category().display(), x + 14 + Render2D.width(mod.name()), y + 5, ColorUtil.withAlpha(Theme.accent(), 180), false);
                if (hovCard) hint = mod.description();
            }
            // right side controls: [key] [toggle] [arrow]
            int ax = x + w - 12;
            int tx = ax - 24;
            String keyLabel = listening == mod ? "..." : KeybindManager.keyName(mod.key());
            int kw = Math.max(28, Render2D.width(keyLabel) + 10);
            int kx = (mod.toggleable() ? tx : ax - 6) - 6 - kw;
            int stx = kx - 14;
            boolean fav = cfg().isFavorite(mod);
            if (draw) {
                Render2D.text(ctx, ex > 0.5f ? "\u25B4" : "\u25BE", ax, y + 9, Theme.TEXT_DIM, false);
                if (mod.toggleable()) Paint.toggle(ctx, tx, y + 8, anim("on:" + mod.id(), 0).get());
                Paint.chip(ctx, kx, y + 7, kw, 12, keyLabel, listening == mod);
                boolean sh = inClip && Render2D.hovered(mx, my, stx - 2, y + 6, 12, 14);
                Render2D.text(ctx, fav ? "\u2605" : "\u2606", stx, y + 9, fav ? Theme.WARNING : sh ? Theme.TEXT : Theme.TEXT_FAINT, false);
                if (sh) hint = fav ? "Remove from favorites" : "Add to favorites";
                if (inClip && Render2D.hovered(mx, my, kx, y + 7, kw, 12)) hint = "Click to bind a key. Right-click to unbind";
            } else if (!handled && inClip) {
                if (Render2D.hovered(mx, my, stx - 2, y + 6, 12, 14)) { cfg().toggleFavorite(mod); handled = true; }
                else if (Render2D.hovered(mx, my, kx, y + 7, kw, 12)) {
                    if (cbutton == 1) { mod.setKey(-1); listening = null; changed(); } else listening = mod;
                    handled = true;
                } else if (mod.toggleable() && cbutton == 0 && Render2D.hovered(mx, my, tx - 2, y + 4, 22, 18)) {
                    mod.toggle(); dev.krivetka.client.sound.Sounds.toggle(mod.isEnabled()); changed(); handled = true;
                } else if (hovCard) {
                    if (cbutton == 1 || Render2D.hovered(mx, my, ax - 4, y, 16, CARD_H) || !mod.toggleable()) toggleExpand(mod);
                    else if (cbutton == 0) { mod.toggle(); dev.krivetka.client.sound.Sounds.toggle(mod.isEnabled()); changed(); }
                    handled = true;
                }
            }
            if (bodyH > 0) {
                if (draw) ctx.enableScissor(x, Math.max(clipTop, y + CARD_H), x + w, Math.min(clipBottom, y + CARD_H + bodyH));
                walkSettings(ctx, mx, my, mod, x + 10, y + CARD_H, w - 20, draw, inClip && my < y + CARD_H + bodyH);
                if (draw) { ctx.disableScissor(); ctx.enableScissor(wx + SIDEBAR, clipTop, wx + ww, clipBottom); }
            }
            y += cardH + 4;
        }
        return y - y0;
    }

    private void toggleExpand(Module m) {
        if (!EXPANDED.remove(m.id())) EXPANDED.add(m.id());
        openDropdown = null;
    }

    private int settingsHeight(Module m) {
        int h = 4;
        for (Setting<?> s : m.settings()) {
            if (!s.isVisible()) continue;
            h += s instanceof NumberSetting ? ROW + 4 : ROW;
            if (s == openPicker) h += PICKER_H;
        }
        h += ROW; // reset row
        return h + 4;
    }

    private void walkSettings(DrawContext ctx, double mx, double my, Module mod, int x, int y, int w, boolean draw, boolean canHit) {
        y += 4;
        for (Setting<?> s : mod.settings()) {
            if (!s.isVisible()) continue;
            boolean hov = canHit && Render2D.hovered(mx, my, x, y, w, ROW);
            if (draw && hov && !s.description().isEmpty()) hint = s.description();
            if (!draw) { curMod = mod; curSet = s; }
            if (s instanceof BoolSetting b) {
                if (draw) {
                    Render2D.text(ctx, b.name(), x, y + 5, Theme.TEXT_DIM, false);
                    Paint.toggle(ctx, x + w - 18, y + 4, anim("b:" + mod.id() + b.id(), b.on() ? 1 : 0).update(b.on() ? 1 : 0, 16));
                } else if (!handled && hov) { b.toggle(); changed(); handled = true; }
                y += ROW;
            } else if (s instanceof NumberSetting n) {
                int trackX = x, trackW = w, trackY = y + 15;
                if (draw) {
                    Render2D.text(ctx, n.name(), x, y + 3, Theme.TEXT_DIM, false);
                    String v = n.display();
                    Render2D.text(ctx, v, x + w - Render2D.width(v), y + 3, Theme.TEXT, false);
                    Paint.slider(ctx, trackX, trackY, trackW, n.fraction(), activeSlider == n);
                } else if (!handled && canHit && Render2D.hovered(mx, my, x - 3, y, w + 6, ROW + 4)) {
                    activeSlider = n; sliderX = trackX; sliderW = trackW;
                    n.setFraction((mx - trackX) / trackW); changed(); handled = true;
                }
                y += ROW + 4;
            } else if (s instanceof ModeSetting md) {
                int bw = Math.min(110, w / 2), bx = x + w - bw;
                if (draw) {
                    Render2D.text(ctx, md.name(), x, y + 5, Theme.TEXT_DIM, false);
                    boolean bh = canHit && Render2D.hovered(mx, my, bx, y + 2, bw, 14);
                    Render2D.roundRect(ctx, bx, y + 2, bw, 14, 3, bh || openDropdown == md ? Theme.SURFACE_3 : Theme.SURFACE_2);
                    Render2D.text(ctx, md.get(), bx + 6, y + 5, Theme.TEXT, false);
                    Render2D.text(ctx, openDropdown == md ? "\u25B4" : "\u25BE", bx + bw - 10, y + 5, Theme.TEXT_DIM, false);
                } else if (!handled && canHit && Render2D.hovered(mx, my, bx, y + 2, bw, 14)) {
                    if (cbutton == 1) { md.cycle(1); changed(); }
                    else if (openDropdown == md) openDropdown = null;
                    else { openDropdown = md; ddX = bx; ddY = y + 17; ddW = bw; }
                    handled = true;
                }
                if (openDropdown == md) { ddX = bx; ddY = y + 17; ddW = bw; }
                y += ROW;
            } else if (s instanceof TextSetting ts) {
                int bw = Math.min(140, w * 3 / 5), bx = x + w - bw;
                boolean editing = editingText == ts;
                if (draw) {
                    Render2D.text(ctx, ts.name(), x, y + 5, Theme.TEXT_DIM, false);
                    boolean bh = canHit && Render2D.hovered(mx, my, bx, y + 2, bw, 14);
                    Render2D.roundRect(ctx, bx, y + 2, bw, 14, 3, editing || bh ? Theme.SURFACE_3 : Theme.SURFACE_2);
                    if (editing) Render2D.roundOutline(ctx, bx, y + 2, bw, 14, 3, 1, ColorUtil.withAlpha(Theme.accent(), 200));
                    String v = ts.get();
                    String shown = v.isEmpty() && !editing ? "\u2014" : v;
                    int maxW = bw - 12;
                    while (Render2D.width(shown) > maxW && shown.length() > 1) shown = shown.substring(1);
                    Render2D.text(ctx, shown, bx + 6, y + 5, v.isEmpty() && !editing ? Theme.TEXT_FAINT : Theme.TEXT, false);
                    if (editing && (System.currentTimeMillis() / 500) % 2 == 0) {
                        int cx = bx + 6 + Render2D.width(shown);
                        ctx.fill(cx, y + 4, cx + 1, y + 13, Theme.accent());
                    }
                } else if (!handled && canHit && Render2D.hovered(mx, my, bx, y + 2, bw, 14)) {
                    editingText = editing ? null : ts; handled = true;
                }
                y += ROW;
            } else if (s instanceof KeySetting ks) {
                String kl = listeningKey == ks ? "..." : KeybindManager.keyName(ks.key());
                int kw = Math.max(40, Render2D.width(kl) + 12), kx = x + w - kw;
                if (draw) {
                    Render2D.text(ctx, ks.name(), x, y + 5, Theme.TEXT_DIM, false);
                    Paint.chip(ctx, kx, y + 3, kw, 12, kl, listeningKey == ks);
                } else if (!handled && hov) {
                    if (cbutton == 1) { ks.set(-1); listeningKey = null; changed(); } else listeningKey = ks;
                    handled = true;
                }
                y += ROW;
            } else if (s instanceof ActionSetting as) {
                int bw = Math.min(w, Render2D.width(as.name()) + 16);
                boolean bh = canHit && Render2D.hovered(mx, my, x, y + 2, bw, 14);
                if (draw) {
                    Render2D.roundRect(ctx, x, y + 2, bw, 14, 3, bh ? ColorUtil.withAlpha(Theme.accent(), 120) : ColorUtil.withAlpha(Theme.accent(), 60));
                    Render2D.text(ctx, fit(as.name(), bw - 10), x + 8, y + 5, Theme.TEXT, false);
                } else if (!handled && bh) { handled = true; dev.krivetka.client.sound.Sounds.click(); as.run(); }
                y += ROW;
            } else if (s instanceof ColorSetting c) {
                int sx = x + w - 30;
                if (draw) {
                    Render2D.text(ctx, c.name(), x, y + 5, Theme.TEXT_DIM, false);
                    String hex = ColorUtil.hex(c.argb()).substring(c.allowsAlpha() ? 0 : 3);
                    if (!c.allowsAlpha()) hex = "#" + hex;
                    Render2D.text(ctx, hex, sx - 6 - Render2D.width(hex), y + 5, Theme.TEXT_FAINT, false);
                    Paint.checker(ctx, sx, y + 3, 30, 12);
                    Render2D.roundRect(ctx, sx, y + 3, 30, 12, 2, c.argb());
                    Render2D.outline(ctx, sx, y + 3, 30, 12, 0x40FFFFFF);
                } else if (!handled && hov) { openPicker = openPicker == c ? null : c; handled = true; }
                y += ROW;
                if (openPicker == c) { pickerWalk(ctx, mx, my, c, x, y, w, draw, canHit); y += PICKER_H; }
            }
        }
        // reset row
        int rw = Render2D.width("Reset module") + 12;
        boolean rh = canHit && Render2D.hovered(mx, my, x, y + 2, rw, 14);
        if (draw) {
            Render2D.roundRect(ctx, x, y + 2, rw, 14, 3, rh ? 0x40FF4D5E : Theme.SURFACE_2);
            Render2D.text(ctx, "Reset module", x + 6, y + 5, rh ? 0xFFFFB3BA : Theme.TEXT_FAINT, false);
        } else if (!handled && rh) {
            boolean was = mod.isEnabled();
            int key = mod.key();
            mod.resetToDefaults();
            mod.setEnabled(was); mod.setKey(key);
            changed(); handled = true;
            Notifications.info(mod.name(), "Settings reset");
        }
    }

    private static final int[] PRESETS = {0xFFFF7A59, 0xFFFF4D8D, 0xFFB57BFF, 0xFF5C9DFF, 0xFF3FD8E6, 0xFF5CE1A0, 0xFFFFD25C, 0xFFFFFFFF};

    private void pickerWalk(DrawContext ctx, double mx, double my, ColorSetting c, int x, int y, int w, boolean draw, boolean canHit) {
        int svW = Math.min(110, w - 90), svH = 50, py = y + 4;
        int hueX = x + svW + 6, alphaX = hueX + 12;
        float[] hsv = ColorUtil.toHsv(c.argb());
        int alpha = ColorUtil.a(c.argb());
        if (draw) {
            int cols = svW / 2;
            for (int i = 0; i < cols; i++) {
                int top = ColorUtil.fromHsv(hsv[0], i / (float) (cols - 1), 1f, 255);
                ctx.fillGradient(x + i * 2, py, x + i * 2 + 2, py + svH, top, 0xFF000000);
            }
            int kx = x + Math.round(hsv[1] * (svW - 1)), ky = py + Math.round((1 - hsv[2]) * (svH - 1));
            Render2D.outline(ctx, kx - 2, ky - 2, 5, 5, 0xFFFFFFFF);
            for (int i = 0; i < 10; i++) {
                ctx.fillGradient(hueX, py + i * svH / 10, hueX + 8, py + (i + 1) * svH / 10,
                        ColorUtil.fromHsv(i / 10f, 1, 1, 255), ColorUtil.fromHsv((i + 1) / 10f, 1, 1, 255));
            }
            ctx.fill(hueX - 1, py + Math.round(hsv[0] * (svH - 1)), hueX + 9, py + Math.round(hsv[0] * (svH - 1)) + 1, 0xFFFFFFFF);
            int px2 = hueX + 14;
            if (c.allowsAlpha()) {
                Paint.checker(ctx, alphaX, py, 8, svH);
                ctx.fillGradient(alphaX, py, alphaX + 8, py + svH, c.argb() | 0xFF000000, c.argb() & 0x00FFFFFF);
                int ay = py + Math.round((1 - alpha / 255f) * (svH - 1));
                ctx.fill(alphaX - 1, ay, alphaX + 9, ay + 1, 0xFFFFFFFF);
                px2 = alphaX + 14;
            }
            for (int i = 0; i < PRESETS.length; i++) {
                int sx = px2 + (i % 4) * 14, sy = py + (i / 4) * 14;
                Render2D.roundRect(ctx, sx, sy, 11, 11, 2, PRESETS[i]);
            }
            Render2D.text(ctx, "Theme accent", px2, py + 32, Render2D.hovered(mx, my, px2, py + 30, 60, 11) ? Theme.TEXT : Theme.TEXT_FAINT, false);
        } else if (!handled && canHit) {
            if (Render2D.hovered(mx, my, x, py, svW, svH)) { activeColor = c; colorPart = 1; cpX = x; cpY = py; cpW = svW; cpH = svH; applyColorDrag(mx, my); handled = true; }
            else if (Render2D.hovered(mx, my, hueX - 2, py, 12, svH)) { activeColor = c; colorPart = 2; cpX = hueX; cpY = py; cpW = 8; cpH = svH; applyColorDrag(mx, my); handled = true; }
            else if (c.allowsAlpha() && Render2D.hovered(mx, my, alphaX - 2, py, 12, svH)) { activeColor = c; colorPart = 3; cpX = alphaX; cpY = py; cpW = 8; cpH = svH; applyColorDrag(mx, my); handled = true; }
            else {
                int px2 = c.allowsAlpha() ? alphaX + 14 : hueX + 14;
                for (int i = 0; i < PRESETS.length; i++) {
                    int sx = px2 + (i % 4) * 14, sy = py + (i / 4) * 14;
                    if (Render2D.hovered(mx, my, sx, sy, 11, 11)) { c.set(ColorUtil.withAlpha(PRESETS[i], c.allowsAlpha() ? alpha : 255)); changed(); handled = true; return; }
                }
                if (Render2D.hovered(mx, my, px2, py + 30, 60, 11)) { c.set(ColorUtil.withAlpha(Theme.accent(), c.allowsAlpha() ? alpha : 255)); changed(); handled = true; }
            }
        }
    }

    private void applyColorDrag(double mx, double my) {
        ColorSetting c = activeColor;
        float[] hsv = ColorUtil.toHsv(c.argb());
        int alpha = ColorUtil.a(c.argb());
        float fx = (float) Math.max(0, Math.min(1, (mx - cpX) / (double) Math.max(1, cpW - 1)));
        float fy = (float) Math.max(0, Math.min(1, (my - cpY) / (double) Math.max(1, cpH - 1)));
        switch (colorPart) {
            case 1 -> c.set(ColorUtil.fromHsv(hsv[0], fx, 1 - fy, c.allowsAlpha() ? alpha : 255));
            case 2 -> c.set(ColorUtil.fromHsv(fy, Math.max(hsv[1], 0.01f), Math.max(hsv[2], 0.01f), c.allowsAlpha() ? alpha : 255));
            case 3 -> c.set(ColorUtil.withAlpha(c.argb(), Math.round((1 - fy) * 255)));
            default -> { }
        }
        changed();
    }

    private void drawDropdown(DrawContext ctx, int mx, int my) {
        ModeSetting md = openDropdown;
        int h = md.modes().size() * 14 + 4;
        int y = ddY;
        if (y + h > wy + wh) y = ddY - 17 - h - 2;
        Render2D.shadow(ctx, ddX, y, ddW, h, 3, 4, 1f);
        Render2D.roundRect(ctx, ddX, y, ddW, h, 3, 0xFF1E1E28);
        for (int i = 0; i < md.modes().size(); i++) {
            String opt = md.modes().get(i);
            int oy = y + 2 + i * 14;
            boolean hov = Render2D.hovered(mx, my, ddX, oy, ddW, 14);
            if (hov) Render2D.roundRect(ctx, ddX + 2, oy, ddW - 4, 14, 2, Theme.SURFACE_3);
            Render2D.text(ctx, opt, ddX + 6, oy + 3, md.is(opt) ? Theme.accent() : Theme.TEXT, false);
        }
    }

    private boolean clickDropdown(double mx, double my) {
        ModeSetting md = openDropdown;
        int h = md.modes().size() * 14 + 4;
        int y = ddY;
        if (y + h > wy + wh) y = ddY - 17 - h - 2;
        if (Render2D.hovered(mx, my, ddX, y, ddW, h)) {
            int i = (int) ((my - y - 2) / 14);
            if (i >= 0 && i < md.modes().size()) { md.set(md.modes().get(i)); changed(); }
            openDropdown = null;
            return true;
        }
        return false;
    }

    private void changed() { ConfigManager.markDirty(); if (curMod != null && curSet != null) ClickGuiModule.touch(curMod, curSet); }

    // ---------------------------------------------------------------- input

    @Override public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x(), my = click.y();
        if (listening != null || listeningKey != null) {
            // clicking anywhere else cancels listening
            listening = null; listeningKey = null;
        }
        TextSetting wasEditing = editingText;
        editingText = null;
        if (wasEditing != null) changed();
        if (openDropdown != null) {
            if (clickDropdown(mx, my)) return true;
            ModeSetting before = openDropdown;
            openDropdown = null;
            // fall through so clicking another dropdown opens it, but don't re-open the same one
            if (hitContent(mx, my, click.button()) && openDropdown == before) openDropdown = null;
            return true;
        }
        if (search.isMouseOver(mx, my) || Render2D.hovered(mx, my, wx + ww - 136, wy + 7, 128, 16)) {
            search.setFocused(true); setFocused(search);
            return super.mouseClicked(click, doubled);
        }
        search.setFocused(false);
        if (!Render2D.hovered(mx, my, wx, wy, ww, wh)) return false;
        // resize grip
        if (Render2D.hovered(mx, my, wx + ww - 10, wy + wh - 10, 10, 10)) { resizing = true; return true; }
        // header buttons
        if (my < wy + HEADER) {
            int hx = wx + 28 + Paint.logoWidth(1f) + 12;
            int w1 = Render2D.width("HUD Editor") + 12, w2 = Render2D.width("Configs") + 12, w3 = Render2D.width("Tools") + 12, w4 = Render2D.width("Modern") + 12;
            if (Render2D.hovered(mx, my, hx, wy + 7, w1, 16)) { client.setScreen(new HudEditorScreen(this)); return true; }
            if (Render2D.hovered(mx, my, hx + w1 + 4, wy + 7, w2, 16)) { client.setScreen(new ConfigScreen(this)); return true; }
            if (Render2D.hovered(mx, my, hx + w1 + w2 + 8, wy + 7, w3, 16)) { client.setScreen(new dev.krivetka.client.gui.tools.ToolsScreen(this)); return true; }
            if (Render2D.hovered(mx, my, hx + w1 + w2 + w3 + 12, wy + 7, w4, 16)) { cfg().style.set("Modern"); changed(); client.setScreen(new ModernClickGuiScreen(parent)); return true; }
            draggingWindow = true; dragOffX = mx - wx; dragOffY = my - wy;
            return true;
        }
        // sidebar
        if (mx < wx + SIDEBAR) {
            int y = wy + HEADER + 6;
            int i = (int) ((my - y) / 20);
            Category[] cats = Category.values();
            if (i == cats.length && my >= y) { favView = true; scrollTarget = 0; if (!query.isEmpty()) { query = ""; search.setText(""); } }
            if (i >= 0 && i < cats.length && my >= y) {
                favView = false;
                category = cats[i]; lastCategory = category; scrollTarget = 0;
                if (!query.isEmpty()) { query = ""; search.setText(""); }
            }
            return true;
        }
        hitContent(mx, my, click.button());
        return true;
    }

    private boolean hitContent(double mx, double my, int button) {
        density();
        cmx = mx; cmy = my; cbutton = button; handled = false; curMod = null; curSet = null;
        int cx = wx + SIDEBAR, cy = wy + HEADER, cw = ww - SIDEBAR;
        walk(null, mx, my, cx + 8, cy + 6 - Math.round(scrollAnim.get()), cw - 16, false);
        cbutton = -1;
        return handled;
    }

    @Override public boolean mouseDragged(Click click, double dx, double dy) {
        double mx = click.x(), my = click.y();
        if (draggingWindow) { wx = (int) (mx - dragOffX); wy = (int) (my - dragOffY); clampWindow(); layoutSearch(); return true; }
        if (resizing) { ww = Math.max(300, (int) (mx - wx)); wh = Math.max(180, (int) (my - wy)); clampWindow(); layoutSearch(); return true; }
        if (activeSlider != null) { activeSlider.setFraction((mx - sliderX) / sliderW); changed(); return true; }
        if (activeColor != null) { applyColorDrag(mx, my); return true; }
        return super.mouseDragged(click, dx, dy);
    }

    @Override public boolean mouseReleased(Click click) {
        if (draggingWindow || resizing) {
            cfg().winX.set((double) wx); cfg().winY.set((double) wy); cfg().winW.set((double) ww); cfg().winH.set((double) wh);
            changed();
        }
        draggingWindow = resizing = false; activeSlider = null; activeColor = null;
        return super.mouseReleased(click);
    }

    @Override public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (openDropdown != null) { openDropdown = null; }
        if (Render2D.hovered(mx, my, wx + SIDEBAR, wy + HEADER, ww - SIDEBAR, wh - HEADER)) {
            scrollTarget = Math.max(0, scrollTarget - v * 24);
            return true;
        }
        return false;
    }

    @Override public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (editingText != null) {
            String v = editingText.get();
            if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) { editingText = null; changed(); return true; }
            if (key == GLFW.GLFW_KEY_BACKSPACE) {
                if (!v.isEmpty()) editingText.set((input.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0 ? "" : v.substring(0, v.offsetByCodePoints(v.length(), -1)));
                changed(); return true;
            }
            if (key == GLFW.GLFW_KEY_V && (input.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0) {
                editingText.set(v + client.keyboard.getClipboard()); changed(); return true;
            }
            return true;
        }
        if (listeningKey != null) {
            if (key != GLFW.GLFW_KEY_ESCAPE) listeningKey.set(key == GLFW.GLFW_KEY_DELETE || key == GLFW.GLFW_KEY_BACKSPACE ? -1 : key);
            listeningKey = null; ConfigManager.markDirty();
            return true;
        }
        if (listening != null) {
            if (key == GLFW.GLFW_KEY_ESCAPE) { listening = null; return true; }
            if (key == GLFW.GLFW_KEY_DELETE || key == GLFW.GLFW_KEY_BACKSPACE) { listening.setKey(-1); listening = null; changed(); return true; }
            Module other = KeybindManager.moduleConflict(key, listening);
            String vanilla = KeybindManager.vanillaConflict(key);
            listening.setKey(key);
            if (other != null) Notifications.warn("Key conflict", KeybindManager.keyName(key) + " is also bound to " + other.name());
            else if (vanilla != null) Notifications.warn("Key also used by Minecraft", vanilla);
            else Notifications.success(listening.name(), "Bound to " + KeybindManager.keyName(key));
            listening = null; changed();
            return true;
        }
        if (openDropdown != null && key == GLFW.GLFW_KEY_ESCAPE) { openDropdown = null; return true; }
        if (!search.isFocused() && key == cfg().key() && key >= 0) { close(); return true; }
        if (key == GLFW.GLFW_KEY_F && (input.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0) { search.setFocused(true); setFocused(search); return true; }
        return super.keyPressed(input);
    }

    @Override public boolean charTyped(net.minecraft.client.input.CharInput input) {
        if (editingText != null) {
            if (input.isValidChar()) { editingText.set(editingText.get() + input.asString()); changed(); }
            return true;
        }
        return super.charTyped(input);
    }

    @Override public void close() {
        ConfigManager.saveAsync();
        client.setScreen(parent);
    }
}
