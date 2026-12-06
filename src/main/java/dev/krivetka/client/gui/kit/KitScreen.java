package dev.krivetka.client.gui.kit;

import dev.krivetka.client.config.ConfigManager;
import dev.krivetka.client.gui.KrivetkaScreen;
import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.gui.mainmenu.KrivetkaTitleScreen;
import dev.krivetka.client.gui.widget.Paint;
import dev.krivetka.client.sound.Sounds;
import dev.krivetka.client.util.Anim;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import java.util.*;
import java.util.function.*;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/**
 * Base for KRIVETKA tool screens. Immediate-mode widgets: every frame the content is drawn and each control
 * registers its hit region, so visuals and click areas always match. Provides buttons, toggles, sliders,
 * text fields, chips, colour picker, scroll areas, a confirmation dialog and a status/hint line.
 */
public abstract class KitScreen extends Screen implements KrivetkaScreen {
    protected final Screen parent;
    protected int px, py, pw, ph;
    protected int prefW = 440, prefH = 290;
    protected String subtitle = "";
    protected String hint = "";

    private record Region(int x, int y, int w, int h, int cx0, int cy0, int cx1, int cy1, IntConsumer click, DoubleConsumer drag, int dragX, int dragW) {}
    private final List<Region> regions = new ArrayList<>();
    private int clipX0 = Integer.MIN_VALUE, clipY0 = Integer.MIN_VALUE, clipX1 = Integer.MAX_VALUE, clipY1 = Integer.MAX_VALUE;
    private Region dragging;
    private final Map<String, Anim> anims = new HashMap<>();
    private final Anim open = new Anim(0);
    protected void skipOpenAnimation() { open.set(1); }

    // text input
    protected String focusId;
    private StringBuilder buf = new StringBuilder();
    private Consumer<String> commit;
    private boolean liveCommit;
    private int caretBlinkStart;

    // scroll areas
    private final Map<String, double[]> scrolls = new HashMap<>(); // id -> {target, anim, max, x, y, w, h}
    private String scrollId;
    private int scrollY0, scrollContentStart;

    // confirm dialog
    private String confirmTitle, confirmBody, confirmYes;
    private Runnable confirmAction;

    protected KitScreen(String title, Screen parent) { super(Text.literal(title)); this.parent = parent; }

    @Override protected void init() {
        pw = Math.min(prefW, width - 16); ph = Math.min(prefH, height - 16);
        px = (width - pw) / 2; py = (height - ph) / 2;
        layout();
    }

    /** Recompute layout dependent fields after a resize. */
    protected void layout() {}

    /** Draw the screen content inside the panel. Header occupies py..py+30. */
    protected abstract void content(DrawContext ctx, int mx, int my, float delta);

    protected boolean drawPanel() { return true; }

    @Override public boolean shouldPause() { return false; }

    @Override public void renderBackground(DrawContext ctx, int mx, int my, float delta) {
        if (parent != null && client.world == null) parent.renderBackground(ctx, mx, my, delta);
        else if (client.world == null) KrivetkaTitleScreen.drawMenuBackground(ctx, width, height);
        KrivetkaScreen.backdrop(ctx, width, height, Math.max(0.3f, Theme.dim()));
    }

    @Override public void render(DrawContext ctx, int mx, int my, float delta) {
        Theme.refresh();
        regions.clear(); hint = "";
        float o = Theme.animations() ? open.update(1, 9) : 1;
        var m = ctx.getMatrices();
        m.pushMatrix();
        float s = 0.97f + 0.03f * o;
        m.translate(width / 2f, height / 2f); m.scale(s, s); m.translate(-width / 2f, -height / 2f);
        if (drawPanel()) {
            Paint.panel(ctx, px, py, pw, ph);
            ctx.drawTexture(net.minecraft.client.gl.RenderPipelines.GUI_TEXTURED, KrivetkaTitleScreen.SHRIMP, px + 9, py + 8, 0, 0, 14, 14, 64, 64, 64, 64, Theme.accent());
            Render2D.boldText(ctx, getTitle().getString(), px + 28, py + 9, Theme.HEADING);
            if (!subtitle.isEmpty()) Render2D.text(ctx, Render2D.ellipsis(subtitle, pw - 60 - Render2D.boldWidth(getTitle().getString())), px + 34 + Render2D.boldWidth(getTitle().getString()), py + 9, Theme.TEXT_FAINT, false);
            ghostButton(ctx, mx, my, px + pw - 22, py + 6, 16, 16, "\u00D7", this::close);
            ctx.fill(px + 8, py + 27, px + pw - 8, py + 28, Theme.BORDER);
        }
        content(ctx, mx, my, delta);
        super.render(ctx, mx, my, delta);
        if (drawPanel() && !hint.isEmpty()) Render2D.text(ctx, Render2D.ellipsis(hint, pw - 20), px + 10, py + ph - 11, Theme.DESC, false);
        if (confirmTitle != null) drawConfirm(ctx, mx, my);
        m.popMatrix();
    }

    // ================================================================== region helpers

    protected Anim anim(String k, float init) { return anims.computeIfAbsent(k, x -> new Anim(init)); }

    protected boolean hover(double mx, double my, int x, int y, int w, int h) {
        return Render2D.hovered(mx, my, x, y, w, h) && mx >= clipX0 && mx < clipX1 && my >= clipY0 && my < clipY1 && confirmTitle == null;
    }

    protected void region(int x, int y, int w, int h, IntConsumer click) { regions.add(new Region(x, y, w, h, clipX0, clipY0, clipX1, clipY1, click, null, 0, 0)); }
    protected void dragRegion(int x, int y, int w, int h, int trackX, int trackW, DoubleConsumer onFrac) { regions.add(new Region(x, y, w, h, clipX0, clipY0, clipX1, clipY1, null, onFrac, trackX, trackW)); }

    protected void clip(DrawContext ctx, int x, int y, int w, int h) { clipX0 = x; clipY0 = y; clipX1 = x + w; clipY1 = y + h; ctx.enableScissor(x, y, x + w, y + h); }
    protected void unclip(DrawContext ctx) { clipX0 = clipY0 = Integer.MIN_VALUE; clipX1 = clipY1 = Integer.MAX_VALUE; ctx.disableScissor(); }

    // ================================================================== widgets

    /** style: 0 primary, 1 secondary, 2 danger, 3 ghost, 4 selected chip */
    protected void button(DrawContext ctx, int mx, int my, int x, int y, int w, int h, String label, int style, Runnable action) {
        boolean hov = hover(mx, my, x, y, w, h);
        float a = anim("btn" + x + "," + y + label, 0).update(hov ? 1 : 0, 16);
        int r = Math.min(Theme.radius(), h / 2);
        int tc = Theme.TEXT;
        switch (style) {
            case 0 -> {
                if (Theme.buttonStyle().equals("Outline")) { Render2D.roundRect(ctx, x, y, w, h, r, ColorUtil.withAlpha(Theme.accent(), 30 + Math.round(50 * a))); Render2D.roundOutline(ctx, x, y, w, h, r, 1, Theme.accent()); }
                else if (Theme.buttonStyle().equals("Flat") || !Theme.gradients()) Render2D.roundRect(ctx, x, y, w, h, r, ColorUtil.brighten(Theme.accent(), 0.12f * a));
                else Render2D.roundGradientH(ctx, x, y, w, h, r, ColorUtil.brighten(Theme.accent(), 0.12f * a), ColorUtil.brighten(Theme.accent2(), 0.12f * a));
                tc = 0xFFFFFFFF;
            }
            case 1 -> Render2D.roundRect(ctx, x, y, w, h, r, ColorUtil.lerp(Theme.SURFACE_2, Theme.SURFACE_3, a));
            case 2 -> { Render2D.roundRect(ctx, x, y, w, h, r, ColorUtil.lerp(0xFF3A1A20, Theme.DANGER, 0.3f + 0.4f * a)); tc = 0xFFFFE0E3; }
            case 3 -> { if (a > 0.01f) Render2D.roundRect(ctx, x, y, w, h, r, ColorUtil.withAlpha(Theme.LIGHT ? 0x000000 : 0xFFFFFF, Math.round(20 * a))); tc = ColorUtil.lerp(Theme.TEXT_DIM, Theme.TEXT, a); }
            case 4 -> { Render2D.roundRect(ctx, x, y, w, h, r, ColorUtil.withAlpha(Theme.accent(), 70 + Math.round(40 * a))); Render2D.roundOutline(ctx, x, y, w, h, r, 1, ColorUtil.withAlpha(Theme.accent(), 200)); tc = 0xFFFFFFFF; }
            default -> {}
        }
        String l = Render2D.ellipsis(label, w - 6);
        Render2D.text(ctx, l, x + (w - Render2D.width(l)) / 2, y + (h - 8) / 2, tc, false);
        if (action != null) region(x, y, w, h, b -> { if (b == 0) { Sounds.click(); action.run(); } });
    }

    protected void ghostButton(DrawContext ctx, int mx, int my, int x, int y, int w, int h, String label, Runnable action) { button(ctx, mx, my, x, y, w, h, label, 3, action); }

    protected int buttonW(String label) { return Render2D.width(label) + 14; }

    protected void toggle(DrawContext ctx, int mx, int my, int x, int y, String key, boolean on, Runnable flip) {
        Paint.toggle(ctx, x, y, anim("tg" + key, on ? 1 : 0).update(on ? 1 : 0, 16));
        region(x - 2, y - 3, 22, 16, b -> { if (b == 0) { Sounds.toggle(!on); flip.run(); ConfigManager.markDirty(); } });
    }

    /** Label on the left, toggle on the right, whole row clickable. */
    protected int toggleRow(DrawContext ctx, int mx, int my, int x, int y, int w, String label, String tip, boolean on, Runnable flip) {
        boolean hov = hover(mx, my, x, y, w, 16);
        if (hov && tip != null) hint = tip;
        Render2D.text(ctx, label, x, y + 4, hov ? Theme.TEXT : on ? Theme.TEXT : Theme.TEXT_DIM, false);
        Paint.toggle(ctx, x + w - 18, y + 3, anim("tr" + label + x, on ? 1 : 0).update(on ? 1 : 0, 16));
        region(x, y, w, 16, b -> { if (b == 0) { Sounds.toggle(!on); flip.run(); ConfigManager.markDirty(); } });
        return y + 18;
    }

    /** Slider row with label and value text. */
    protected int sliderRow(DrawContext ctx, int mx, int my, int x, int y, int w, String label, String value, double frac, DoubleConsumer setFrac) {
        Render2D.text(ctx, label, x, y + 2, Theme.TEXT_DIM, false);
        Render2D.text(ctx, value, x + w - Render2D.width(value), y + 2, Theme.VALUE, false);
        Paint.slider(ctx, x, y + 14, w, frac, dragging != null && dragging.drag == setFrac);
        dragRegion(x - 3, y, w + 6, 20, x, w, f -> { setFrac.accept(f); ConfigManager.markDirty(); });
        return y + 22;
    }

    protected void chip(DrawContext ctx, int mx, int my, int x, int y, int w, int h, String label, boolean selected, Runnable action) {
        button(ctx, mx, my, x, y, w, h, label, selected ? 4 : 1, action);
    }

    /** Single-line text field. commit is called on Enter/focus loss (or on every change when live). */
    protected void field(DrawContext ctx, int mx, int my, String id, int x, int y, int w, int h, String value, String placeholder, boolean live, Consumer<String> onCommit) {
        boolean focused = id.equals(focusId);
        boolean hov = hover(mx, my, x, y, w, h);
        Render2D.roundRect(ctx, x, y, w, h, Math.min(4, h / 2), focused ? Theme.SURFACE_3 : hov ? ColorUtil.lerp(Theme.SURFACE_2, Theme.SURFACE_3, 0.5f) : Theme.SURFACE_2);
        if (focused) Render2D.roundOutline(ctx, x, y, w, h, Math.min(4, h / 2), 1, ColorUtil.withAlpha(Theme.accent(), 200));
        String v = focused ? buf.toString() : value;
        String shown = v;
        int maxW = w - 10;
        while (Render2D.width(shown) > maxW && shown.length() > 1) shown = focused ? shown.substring(1) : shown.substring(0, shown.length() - 1);
        int ty = y + (h - 8) / 2;
        if (v.isEmpty() && !focused) Render2D.text(ctx, Render2D.ellipsis(placeholder, maxW), x + 5, ty, Theme.TEXT_FAINT, false);
        else Render2D.text(ctx, shown, x + 5, ty, Theme.TEXT, false);
        if (focused && ((System.currentTimeMillis() - caretBlinkStart) / 500) % 2 == 0) {
            int cx = x + 5 + Render2D.width(shown);
            ctx.fill(cx, ty - 1, cx + 1, ty + 9, Theme.accent());
        }
        region(x, y, w, h, b -> {
            if (!id.equals(focusId)) { commitFocus(); focusId = id; buf = new StringBuilder(value); commit = onCommit; liveCommit = live; caretBlinkStart = (int) System.currentTimeMillis(); }
            if (b == 1) { buf.setLength(0); if (liveCommit) commit.accept(""); }
        });
    }

    protected boolean focused(String id) { return id.equals(focusId); }

    protected void commitFocus() {
        if (focusId != null && commit != null) commit.accept(buf.toString());
        focusId = null; commit = null;
    }

    // ---- scroll area

    /** Begins a vertically scrolling area; returns the y to start drawing content at. */
    protected int beginScroll(DrawContext ctx, String id, int x, int y, int w, int h) {
        double[] s = scrolls.computeIfAbsent(id, k -> new double[7]);
        s[3] = x; s[4] = y; s[5] = w; s[6] = h;
        s[1] = Theme.animations() ? s[1] + (s[0] - s[1]) * 0.35 : s[0];
        scrollId = id; scrollY0 = y;
        clip(ctx, x, y, w, h);
        scrollContentStart = y - (int) Math.round(s[1]);
        return scrollContentStart;
    }

    /** Ends the scroll area. contentEndY = y after the last drawn row. */
    protected void endScroll(DrawContext ctx, int contentEndY) {
        double[] s = scrolls.get(scrollId);
        unclip(ctx);
        int contentH = contentEndY - scrollContentStart;
        s[2] = Math.max(0, contentH - s[6] + 4);
        if (s[0] > s[2]) s[0] = s[2];
        if (s[2] > 0) {
            int x = (int) (s[3] + s[5]) - 3, y = (int) s[4], h = (int) s[6];
            int barH = Math.max(14, (int) (h * h / (double) (contentH + 4)));
            int barY = y + (int) ((h - barH) * (s[1] / s[2]));
            Render2D.roundRect(ctx, x, Math.max(y, Math.min(y + h - barH, barY)), 2, barH, 1, 0x50FFFFFF);
        }
    }

    protected void resetScroll(String id) { double[] s = scrolls.get(id); if (s != null) { s[0] = 0; s[1] = 0; } }

    /** Whether row [y, y+h) is at least partly inside the active scroll area (skip drawing otherwise). */
    protected boolean rowVisible(int y, int h) { return y + h >= clipY0 && y <= clipY1; }

    // ---- colour picker (SV square + hue bar)

    protected void colorPicker(DrawContext ctx, int mx, int my, String key, int x, int y, int w, int h, int argb, IntConsumer set) {
        float[] hsv = ColorUtil.toHsv(argb);
        Anim hueMem = anim("hue" + key, hsv[0]);
        if (hsv[1] > 0.02f && hsv[2] > 0.02f) hueMem.set(hsv[0]);
        float hue = hueMem.get();
        int sq = w - 16;
        int pure = ColorUtil.fromHsv(hue, 1, 1, 255);
        Render2D.hGradient(ctx, x, y, sq, h, 0xFFFFFFFF, pure);
        ctx.fillGradient(x, y, x + sq, y + h, 0x00000000, 0xFF000000);
        int kx = x + Math.round(hsv[1] * sq), ky = y + Math.round((1 - hsv[2]) * h);
        Render2D.ring(ctx, kx, ky, 3.5f, 1.2f, 0xFFFFFFFF);
        int hx = x + sq + 6;
        for (int i = 0; i < h; i++) ctx.fill(hx, y + i, hx + 10, y + i + 1, ColorUtil.fromHsv(i / (float) h, 1, 1, 255));
        int hy = y + Math.round(hue * h);
        ctx.fill(hx - 1, hy - 1, hx + 11, hy + 1, 0xFFFFFFFF);
        dragRegion(x, y, sq, h, x, sq, f -> {
            float v = (float) Math.max(0, Math.min(1, 1 - (lastMy - y) / h));
            set.accept(ColorUtil.fromHsv(hueMem.get(), (float) f, v, 255));
        });
        dragRegion(hx - 2, y, 14, h, hx, 10, f -> {
            float nh = (float) Math.max(0, Math.min(0.999, (lastMy - y) / h));
            hueMem.set(nh);
            float[] cur = ColorUtil.toHsv(argb);
            set.accept(ColorUtil.fromHsv(nh, Math.max(0.05f, cur[1]), Math.max(0.05f, cur[2]), 255));
        });
    }

    /** Last mouse position seen by click/drag handlers (for 2D drags). */
    protected double lastMx, lastMy;

    // ---- confirmation dialog

    protected void confirm(String title, String body, String yes, Runnable action) { confirmTitle = title; confirmBody = body; confirmYes = yes; confirmAction = action; }

    private void drawConfirm(DrawContext ctx, int mx, int my) {
        ctx.fill(0, 0, width, height, 0x90000000);
        int cw = Math.max(240, Math.min(380, Math.max(Render2D.boldWidth(confirmTitle), Render2D.width(confirmBody)) + 30));
        List<String> lines = wrap(confirmBody, cw - 24);
        int nl = Math.min(4, lines.size());
        int chh = 64 + nl * 10, cx = (width - cw) / 2, cy = (height - chh) / 2;
        Paint.panel(ctx, cx, cy, cw, chh);
        Render2D.boldText(ctx, Render2D.ellipsis(confirmTitle, cw - 24), cx + 12, cy + 11, Theme.HEADING);
        for (int i = 0; i < nl; i++) Render2D.text(ctx, lines.get(i), cx + 12, cy + 27 + i * 10, Theme.DESC, false);
        String t = confirmTitle; confirmTitle = null; // allow hover in the dialog
        button(ctx, mx, my, cx + 12, cy + chh - 26, (cw - 34) / 2, 18, "Cancel", 1, () -> { });
        button(ctx, mx, my, cx + cw - 12 - (cw - 34) / 2, cy + chh - 26, (cw - 34) / 2, 18, confirmYes, 2, () -> { Runnable a = confirmAction; confirmAction = null; if (a != null) a.run(); });
        confirmTitle = t;
        confirmDialogRegions = 2;
    }
    private int confirmDialogRegions;


    // ---- key capture

    protected String keyCaptureId;
    private IntConsumer keyCapture;

    /** Key chip: click to capture the next key, right-click to unbind. */
    protected void keyChip(DrawContext ctx, int mx, int my, String id, int x, int y, int w, int h, int key, IntConsumer set) {
        boolean cap = id.equals(keyCaptureId);
        String l = cap ? "..." : dev.krivetka.client.keybind.KeybindManager.keyName(key);
        button(ctx, mx, my, x, y, w, h, l, cap ? 4 : 1, null);
        region(x, y, w, h, b -> {
            if (b == 1) { set.accept(-1); keyCaptureId = null; ConfigManager.markDirty(); return; }
            Sounds.click(); keyCaptureId = cap ? null : id; keyCapture = set;
        });
        if (hover(mx, my, x, y, w, h)) hint = "Click, then press a key  \u2022  Right-click unbinds  \u2022  Esc cancels";
    }

    // ---- generic module settings editor (used by tool screens and the Modern ClickGUI)

    private String openColorId;

    /** Draws editable rows for every visible setting of a module. Returns the y after the last row. */
    protected int settingRows(DrawContext ctx, int mx, int my, dev.krivetka.client.module.Module m, int x, int y, int w) {
        for (dev.krivetka.client.setting.Setting<?> st : m.settings()) {
            if (!st.isVisible()) continue;
            y = settingRow(ctx, mx, my, m, st, x, y, w);
        }
        return y;
    }

    protected int settingRow(DrawContext ctx, int mx, int my, dev.krivetka.client.module.Module m, dev.krivetka.client.setting.Setting<?> st, int x, int y, int w) {
        String key = m.id() + "." + st.id();
        String tip = st.description().isEmpty() ? null : st.description();
        int rowH = Math.round(18 * Theme.density());
        if (!rowVisible(y, rowH + 8)) {
            // still advance correctly for invisible rows
            if (st instanceof dev.krivetka.client.setting.NumberSetting) return y + 22;
            if (st instanceof dev.krivetka.client.setting.ColorSetting && key.equals(openColorId)) return y + rowH + 66;
            return y + rowH;
        }
        if (hover(mx, my, x, y, w, rowH) && tip != null) hint = tip;
        Runnable touched = () -> dev.krivetka.client.module.ui.ClickGuiModule.touch(m, st);
        if (st instanceof dev.krivetka.client.setting.BoolSetting b) {
            toggleRow(ctx, mx, my, x, y, w, b.name(), tip, b.on(), () -> { b.toggle(); touched.run(); });
            return y + rowH;
        }
        if (st instanceof dev.krivetka.client.setting.NumberSetting n) {
            return sliderRow(ctx, mx, my, x, y, w, n.name(), n.display(), n.fraction(), f -> { n.setFraction(f); touched.run(); });
        }
        int ty = y + (rowH - 8) / 2;
        Render2D.text(ctx, Render2D.ellipsis(st.name(), w / 2 - 4), x, ty, Theme.TEXT_DIM, false);
        int cw = Math.min(150, w / 2), cx = x + w - cw, ch = Math.min(14, rowH - 3), cy = y + (rowH - ch) / 2;
        if (st instanceof dev.krivetka.client.setting.ModeSetting md) {
            int total = 0;
            for (String o : md.modes()) total += Render2D.width(o) + 10;
            if (md.modes().size() <= 4 && total <= cw + 40) {
                int bx = x + w - total - 2 * (md.modes().size() - 1);
                for (String o : md.modes()) {
                    int bw = Render2D.width(o) + 10;
                    chip(ctx, mx, my, bx, cy, bw, ch, o, md.is(o), () -> { md.set(o); touched.run(); ConfigManager.markDirty(); });
                    bx += bw + 2;
                }
            } else {
                button(ctx, mx, my, cx, cy, cw, ch, "\u2039 " + md.get() + " \u203A", 1, null);
                region(cx, cy, cw, ch, b -> { Sounds.click(); md.cycle(b == 1 ? -1 : 1); touched.run(); ConfigManager.markDirty(); });
            }
            return y + rowH;
        }
        if (st instanceof dev.krivetka.client.setting.TextSetting ts) {
            field(ctx, mx, my, key, cx, cy, cw, ch, ts.get(), "\u2014", true, v -> { ts.set(v); touched.run(); ConfigManager.markDirty(); });
            return y + rowH;
        }
        if (st instanceof dev.krivetka.client.setting.KeySetting ks) {
            keyChip(ctx, mx, my, key, x + w - 70, cy, 70, ch, ks.key(), k -> { ks.set(k); touched.run(); });
            return y + rowH;
        }
        if (st instanceof dev.krivetka.client.setting.ActionSetting as) {
            int bw = Math.max(70, Render2D.width("Open") + 20);
            button(ctx, mx, my, x + w - bw, cy, bw, ch, "Open", 0, as::run);
            return y + rowH;
        }
        if (st instanceof dev.krivetka.client.setting.ColorSetting c) {
            int sx = x + w - 30;
            String hex = ColorUtil.hex(c.argb());
            Render2D.text(ctx, hex, sx - 6 - Render2D.width(hex), ty, Theme.VALUE, false);
            Paint.checker(ctx, sx, cy, 30, ch);
            Render2D.roundRect(ctx, sx, cy, 30, ch, 2, c.argb());
            Render2D.outline(ctx, sx, cy, 30, ch, 0x40FFFFFF);
            region(x + w / 2, y, w / 2, rowH, b -> { Sounds.click(); openColorId = key.equals(openColorId) ? null : key; });
            y += rowH;
            if (key.equals(openColorId)) {
                int a = ColorUtil.a(c.argb());
                colorPicker(ctx, mx, my, key, x, y + 2, Math.min(w, 200), 56, c.argb(), v -> { c.set(c.allowsAlpha() ? (v & 0xFFFFFF) | (a << 24) : v); touched.run(); });
                if (c.allowsAlpha()) {
                    int ax = x + Math.min(w, 200) + 8, aw = Math.max(40, w - Math.min(w, 200) - 8);
                    Render2D.text(ctx, "Alpha " + Math.round(a / 2.55f) + "%", ax, y + 4, Theme.TEXT_FAINT, false);
                    Paint.slider(ctx, ax, y + 18, aw, a / 255.0, false);
                    dragRegion(ax - 3, y + 12, aw + 6, 14, ax, aw, f -> { c.set((c.argb() & 0xFFFFFF) | ((int) Math.round(f * 255) << 24)); touched.run(); });
                }
                y += 64;
            }
            return y;
        }
        return y + rowH;
    }

    /** Small section caption. */
    protected int caption(DrawContext ctx, String text, int x, int y) {
        Render2D.text(ctx, text.toUpperCase(java.util.Locale.ROOT), x, y + 4, Theme.HEADING, false);
        return y + 16;
    }

    /** Wrapped paragraph of faint text. Returns y after it. */
    protected int paragraph(DrawContext ctx, String text, int x, int y, int w, int color) {
        for (String line : wrap(text, w)) { Render2D.text(ctx, line, x, y, color, false); y += 10; }
        return y;
    }

    public static List<String> wrap(String text, int w) {
        text = dev.krivetka.client.util.Tr.t(text);
        List<String> out = new ArrayList<>();
        for (String para : text.split("\n")) {
            StringBuilder cur = new StringBuilder();
            for (String word : para.split(" ")) {
                String t = cur.isEmpty() ? word : cur + " " + word;
                if (Render2D.width(t) > w && !cur.isEmpty()) { out.add(cur.toString()); cur = new StringBuilder(word); }
                else cur = new StringBuilder(t);
            }
            out.add(cur.toString());
        }
        return out;
    }

    // ================================================================== input

    @Override public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x(), my = click.y();
        int b = click.button();
        if (confirmTitle != null) {
            // only the last two regions (dialog buttons) are active
            for (int i = regions.size() - 1; i >= Math.max(0, regions.size() - confirmDialogRegions); i--) {
                Region r = regions.get(i);
                if (Render2D.hovered(mx, my, r.x, r.y, r.w, r.h)) { confirmTitle = null; r.click.accept(b); return true; }
            }
            return true;
        }
        String before = focusId;
        for (int i = regions.size() - 1; i >= 0; i--) {
            Region r = regions.get(i);
            if (!Render2D.hovered(mx, my, r.x, r.y, r.w, r.h) || mx < r.cx0 || mx >= r.cx1 || my < r.cy0 || my >= r.cy1) continue;
            if (r.drag != null) { if (b == 0) { dragging = r; applyDrag(mx, my); } return true; }
            if (r.click != null) {
                r.click.accept(b);
                if (before != null && before.equals(focusId) && focusId != null) { } // same field clicked
                else if (before != null && !before.equals(focusId)) { /* commit handled in field() */ }
                return true;
            }
            return true;
        }
        if (focusId != null) commitFocus();
        return onEmptyClick(mx, my, b) || super.mouseClicked(click, doubled);
    }

    /** Clicks that hit no widget. */
    protected boolean onEmptyClick(double mx, double my, int button) { return false; }

    private void applyDrag(double mx, double my) {
        Region r = dragging;
        lastMx = mx; lastMy = my;
        double f = r.dragW == 0 ? 0 : (mx - r.dragX) / r.dragW;
        r.drag.accept(Math.max(0, Math.min(1, f)));
    }

    @Override public boolean mouseDragged(Click click, double dx, double dy) {
        if (dragging != null) { applyDrag(click.x(), click.y()); return true; }
        return super.mouseDragged(click, dx, dy);
    }

    @Override public boolean mouseReleased(Click click) {
        if (dragging != null) { dragging = null; ConfigManager.markDirty(); return true; }
        return super.mouseReleased(click);
    }

    @Override public boolean mouseScrolled(double mx, double my, double h, double v) {
        for (var e : scrolls.entrySet()) {
            double[] s = e.getValue();
            if (Render2D.hovered(mx, my, (int) s[3], (int) s[4], (int) s[5], (int) s[6])) {
                s[0] = Math.max(0, Math.min(s[2], s[0] - v * 18));
                return true;
            }
        }
        return super.mouseScrolled(mx, my, h, v);
    }

    @Override public boolean keyPressed(KeyInput input) {
        int k = input.key();
        if (confirmTitle != null) { if (k == GLFW.GLFW_KEY_ESCAPE) confirmTitle = null; else if (k == GLFW.GLFW_KEY_ENTER) { confirmTitle = null; if (confirmAction != null) confirmAction.run(); } return true; }
        if (focusId != null) {
            boolean ctrl = (input.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0;
            switch (k) {
                case GLFW.GLFW_KEY_BACKSPACE -> { if (!buf.isEmpty()) { if (ctrl) buf.setLength(0); else buf.setLength(buf.length() - 1); live(); } }
                case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_TAB -> commitFocus();
                case GLFW.GLFW_KEY_ESCAPE -> { focusId = null; commit = null; }
                case GLFW.GLFW_KEY_V -> { if (ctrl) { buf.append(client.keyboard.getClipboard().replaceAll("[\\p{Cntrl}]", "")); live(); } }
                case GLFW.GLFW_KEY_C -> { if (ctrl) client.keyboard.setClipboard(buf.toString()); }
                default -> { }
            }
            return true;
        }
        if (keyCaptureId != null) {
            IntConsumer kc = keyCapture; keyCaptureId = null; keyCapture = null;
            if (k == GLFW.GLFW_KEY_ESCAPE) return true;
            int nk = (k == GLFW.GLFW_KEY_DELETE || k == GLFW.GLFW_KEY_BACKSPACE) ? -1 : k;
            if (kc != null) kc.accept(nk);
            ConfigManager.markDirty();
            return true;
        }
        if (onKey(input)) return true;
        return super.keyPressed(input);
    }

    /** Extra key handling for subclasses (no text field focused). */
    protected boolean onKey(KeyInput input) { return false; }

    private void live() { caretBlinkStart = (int) System.currentTimeMillis(); if (liveCommit && commit != null) commit.accept(buf.toString()); }

    @Override public boolean charTyped(CharInput input) {
        if (focusId != null && input.isValidChar()) {
            if (buf.length() < 256) buf.append(input.asString());
            live();
            return true;
        }
        return super.charTyped(input);
    }

    @Override public void close() {
        commitFocus();
        ConfigManager.markDirty();
        client.setScreen(parent);
    }
}
