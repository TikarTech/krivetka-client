package dev.krivetka.client.module.hud;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import net.minecraft.client.gui.DrawContext;

/**
 * A movable HUD element.
 * Position: either "Free" (fraction of the free screen space, survives resolution changes - the 1.1.0 format)
 * or anchored to one of 9 screen points with a pixel offset.
 * Style: size, colours, background/element opacity, frosted blur, font and border - all per element.
 */
public abstract class HudElement extends Module {
    public static final String[] ANCHORS = {"Free", "Top Left", "Top Center", "Top Right", "Center Left", "Center", "Center Right", "Bottom Left", "Bottom Center", "Bottom Right"};
    public static final String[] FONTS = fonts();
    private static String[] fonts() {
        java.util.List<String> l = new java.util.ArrayList<>(java.util.List.of("HUD font", "HUD bold", "Menu font", "Minecraft"));
        for (var f : dev.krivetka.client.render.font.FontFamilies.BUILTIN) { l.add(f.name()); l.add(f.name() + " Bold"); }
        return l.toArray(String[]::new);
    }

    public final NumberSetting scale = num("scale", "Size", "Element size", 1, 0.5, 2.5, 0.05, "x");
    public final ColorSetting textColor = color("text_color", "Text color", "Main text color", 0xFFF2F2F7);
    public final BoolSetting accentLabel = bool("accent_label", "Accent labels", "Color labels with the accent color", true);
    public final BoolSetting background = bool("background", "Background", "Draw a panel behind the element", true);
    public final ColorSetting bgColor = color("bg_color", "Background color", "Panel colour", 0xFF0E0E14).visibleWhen(() -> background.on());
    public final NumberSetting opacity = num("opacity", "Background opacity", "Panel transparency", 55, 0, 100, 1, "%").visibleWhen(() -> background.on());
    public final BoolSetting blur = bool("blur", "Blur", "Frosted-glass blur of the game behind the element", false);
    public final NumberSetting alpha = num("alpha", "Element opacity", "Opacity of the whole element (text and panel)", 100, 10, 100, 1, "%");
    public final NumberSetting radius = num("radius", "Corner radius", "Rounded corners of the panel", 4, 0, 10, 1, " px");
    public final BoolSetting border = bool("border", "Accent border", "Thin accent outline around the panel", false);
    public final ModeSetting font = mode("font", "Font", "Font of this element (HUD font = global HUD font from Interface Fonts)", "HUD font", FONTS);
    public final BoolSetting textShadow = bool("shadow", "Text shadow", "Draw text with a shadow (Minecraft font)", true);
    public final ModeSetting anchor = mode("anchor", "Anchor", "Screen point the element is attached to (Free = drag anywhere)", "Free", ANCHORS);
    public final NumberSetting posX;
    public final NumberSetting posY;
    public final NumberSetting offX = add(new NumberSetting("off_x", "Offset X", "", 0, -4000, 4000, 1)).visibleWhen(() -> false);
    public final NumberSetting offY = add(new NumberSetting("off_y", "Offset Y", "", 0, -4000, 4000, 1)).visibleWhen(() -> false);

    /** Last rendered size in unscaled GUI pixels (before element scale). */
    protected int w = 40, h = 12;
    /** Size of the group this element leads (0 = not a group leader). */
    int groupW, groupH;

    final double defX, defY;
    /** Y assigned by the default-layout stacker, or -1. Only used while the element sits at its default position. */
    int autoY = -1;
    /** X assigned by the default-layout packer, or -1. */
    int autoX = -1;
    /** Sizes used by the packer (only grow between re-layouts). */
    int packW, packH;

    protected HudElement(String id, String name, String desc, boolean on, double defX, double defY) {
        super(id, name, desc, Category.HUD, on);
        this.defX = defX; this.defY = defY;
        posX = add(new NumberSetting("pos_x", "X", "", defX, 0, 1, 0.0001)).visibleWhen(() -> false);
        posY = add(new NumberSetting("pos_y", "Y", "", defY, 0, 1, 0.0001)).visibleWhen(() -> false);
    }

    /** Draw content at (0,0) in local coordinates. Must set w/h. */
    protected abstract void draw(DrawContext ctx, boolean preview);

    /** Called 20x/s to refresh cached content. */
    public void update() {}

    public int contentW() { return w; }
    public int contentH() { return h; }
    int boxW() { return groupW > 0 ? groupW : w; }
    int boxH() { return groupH > 0 ? groupH : h; }
    public int scaledW() { return Math.round(boxW() * eff()); }
    public int scaledH() { return Math.round(boxH() * eff()); }

    /** Effective scale: element size x global HUD scale. */
    public float eff() { return scale.f() * Theme.hudScale(); }

    public boolean anchored() { return !anchor.is("Free"); }
    private int col() { int i = anchor.index() - 1; return i < 0 ? -1 : i % 3; }
    private int row() { int i = anchor.index() - 1; return i < 0 ? -1 : i / 3; }

    private int anchorX(int sw) { int c = col(); return c == 0 ? 0 : c == 1 ? (sw - scaledW()) / 2 : sw - scaledW(); }
    private int anchorY(int sh) { int r = row(); return r == 0 ? 0 : r == 1 ? (sh - scaledH()) / 2 : sh - scaledH(); }

    /** True until the user moves the element; such elements are auto-stacked so defaults never overlap. */
    public boolean isDefaultPos() { return !anchored() && posX.get() == defX && posY.get() == defY; }

    /** 1 = top-left column, 2 = top-right column, 0 = free. */
    int column() { return defY >= 0.5 ? 0 : defX == 0.0 ? 1 : defX == 1.0 ? 2 : 0; }

    public int screenX(int sw) {
        if (anchored()) return clamp(anchorX(sw) + offX.i(), sw - scaledW());
        if (autoX >= 0 && isDefaultPos()) return Math.min(autoX, Math.max(0, sw - scaledW()));
        return (int) Math.round(posX.get() * Math.max(0, sw - scaledW()));
    }
    /** Natural (un-packed) position of a default-placed element. */
    int naturalX(int sw) { return (int) Math.round(posX.get() * Math.max(0, sw - scaledW())); }
    int naturalY(int sh) { return (int) Math.round(posY.get() * Math.max(0, sh - scaledH())); }

    public int screenY(int sh) {
        if (anchored()) return clamp(anchorY(sh) + offY.i(), sh - scaledH());
        if (autoY >= 0 && isDefaultPos()) return Math.min(autoY, Math.max(0, sh - scaledH()));
        return (int) Math.round(posY.get() * Math.max(0, sh - scaledH()));
    }

    private static int clamp(int v, int max) { return Math.max(0, Math.min(Math.max(0, max), v)); }

    /** Moves the element to a screen position, keeping its anchor (offset is stored relative to it). */
    public void setScreenPos(int x, int y, int sw, int sh) {
        if (anchored()) {
            offX.set((double) (x - anchorX(sw)));
            offY.set((double) (y - anchorY(sh)));
            return;
        }
        int fw = Math.max(1, sw - scaledW()), fh = Math.max(1, sh - scaledH());
        posX.set(Math.max(0, Math.min(1, x / (double) fw)));
        posY.set(Math.max(0, Math.min(1, y / (double) fh)));
    }

    /** Attaches the element to an anchor with a small margin from the screen edge. */
    public void setAnchor(String a, int sw, int sh) {
        int x = screenX(sw), y = screenY(sh);
        anchor.set(a);
        if (!anchored()) { setScreenPos(x, y, sw, sh); return; }
        int c = col(), r = row();
        offX.set((double) (c == 0 ? 4 : c == 2 ? -4 : 0));
        offY.set((double) (r == 0 ? 4 : r == 2 ? -4 : 0));
    }

    public void resetPosition() { posX.reset(); posY.reset(); scale.reset(); anchor.reset(); offX.reset(); offY.reset(); }

    /** Whether the element has anything to show right now. */
    protected boolean hasContent(boolean preview) { return true; }
    public boolean visible(boolean preview) { return isEnabled() && hasContent(preview); }

    public int fontIndex() {
        String f = font.get();
        switch (f) {
            case "HUD font": return Render2D.F_HUD;
            case "HUD bold": return Render2D.F_HUD_BOLD;
            case "Menu font": return Render2D.F_MENU;
            case "Minecraft": return Render2D.F_MINECRAFT;
            default:
        }
        boolean b = f.endsWith(" Bold");
        int i = dev.krivetka.client.render.font.FontFamilies.index(b ? f.substring(0, f.length() - 5) : f);
        if (i < 0) return Render2D.F_HUD;
        return (b ? Render2D.F_FAMILY_BOLD : Render2D.F_FAMILY) + i;
    }

    public final void render(DrawContext ctx, int sw, int sh, boolean preview) { render(ctx, sw, sh, preview, 0, 0); }

    public final void render(DrawContext ctx, int sw, int sh, boolean preview, int dx, int dy) {
        if (!hasContent(preview)) return;
        int x = screenX(sw) + dx, y = screenY(sh) + dy;
        var m = ctx.getMatrices();
        m.pushMatrix();
        m.translate(x, y);
        m.scale(eff(), eff());
        long st = Render2D.pushStyle(fontIndex(), alpha.f() / 100f);
        try {
            panel(ctx, 0, 0, w, h);
            draw(ctx, preview);
        } finally {
            Render2D.restoreStyle(st);
            m.popMatrix();
        }
    }

    /** Draws this element's content only (no panel) at the current matrix origin - used by groups. */
    void drawContent(DrawContext ctx, boolean preview) {
        long st = Render2D.pushStyle(fontIndex(), Render2D.alpha());
        try { draw(ctx, preview); } finally { Render2D.restoreStyle(st); }
    }

    /** Background panel in this element's style. */
    void panel(DrawContext ctx, int x, int y, int pw, int ph) {
        int r = Math.min(radius.i(), Math.min(pw, ph) / 2);
        var hb = dev.krivetka.client.module.ui.HudBlurModule.INSTANCE;
        boolean all = dev.krivetka.client.module.ui.HudBlurModule.blurAll();
        if ((blur.on() || all) && dev.krivetka.client.module.ui.PerformanceModule.allowBlur()) Render2D.blurRect(ctx, x, y, pw, ph, r, 0xFFFFFFFF);
        if (all && !hb.background.is("Keep")) {
            if (hb.background.is("Tint") && hb.tintOpacity.get() > 0) {
                int a = (int) Math.round(hb.tintOpacity.get() * 2.55);
                Render2D.roundRect(ctx, x, y, pw, ph, r, (a << 24) | (Theme.SURFACE & 0xFFFFFF));
            }
            Render2D.roundOutline(ctx, x, y, pw, ph, r, 1, Theme.BORDER);
        } else if (background.on() && opacity.get() > 0) {
            int a = (int) Math.round(opacity.get() * 2.55);
            Render2D.roundRect(ctx, x, y, pw, ph, r, (a << 24) | bgColor.rgb());
        }
        if (border.on()) Render2D.roundOutline(ctx, x, y, pw, ph, r, 1, ColorUtil.withAlpha(Theme.accent(), 200));
    }

    protected int label() { return accentLabel.on() ? Theme.accent() : textColor.argb() | 0xFF000000; }
    protected int text() { return textColor.argb() | 0xFF000000; }

    /** Draws "label value" lines and sizes the element. */
    protected void drawLines(DrawContext ctx, String[] labels, String[] values, int count) {
        float ts = Theme.textScale();
        int maxW = 0;
        for (int i = 0; i < count; i++) {
            int lw = labels[i] == null || labels[i].isEmpty() ? 0 : Render2D.width(labels[i]) + 4;
            maxW = Math.max(maxW, lw + Render2D.width(values[i]));
        }
        w = (int) Math.ceil((maxW + 10) * ts);
        h = (int) Math.ceil((count * 11 + 6) * ts);
        var m = ctx.getMatrices();
        m.pushMatrix();
        m.scale(ts, ts);
        for (int i = 0; i < count; i++) {
            int y = 4 + i * 11;
            int x = 5;
            if (labels[i] != null && !labels[i].isEmpty()) {
                Render2D.text(ctx, labels[i], x, y, label(), textShadow.on());
                x += Render2D.width(labels[i]) + 4;
            }
            Render2D.text(ctx, values[i], x, y, text(), textShadow.on());
        }
        m.popMatrix();
    }

    @Override public void resetToDefaults() { super.resetToDefaults(); }
}
