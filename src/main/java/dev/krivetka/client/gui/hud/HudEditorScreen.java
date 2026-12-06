package dev.krivetka.client.gui.hud;

import dev.krivetka.client.config.ConfigManager;
import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.gui.clickgui.ClickGuiScreen;
import dev.krivetka.client.gui.widget.Paint;
import dev.krivetka.client.module.hud.HudElement;
import dev.krivetka.client.module.hud.HudGroup;
import dev.krivetka.client.module.hud.HudModules;
import dev.krivetka.client.module.ui.HudEditorModule;
import dev.krivetka.client.notification.Notifications;
import dev.krivetka.client.setting.BoolSetting;
import dev.krivetka.client.setting.ColorSetting;
import dev.krivetka.client.setting.NumberSetting;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/**
 * HUD Editor 2.0.
 * Top-left: element & group list (toggle, select, Ctrl+click multi-select, group, reset).
 * Next to it: inspector for the selection (anchor, size, opacity, blur, font, colours, group order / split).
 * Canvas: drag to move (anchors keep their offset), drag the corner or scroll to resize, arrows to nudge.
 */
public final class HudEditorScreen extends Screen implements dev.krivetka.client.gui.KrivetkaScreen {
    public static final int LIST_W = 150, INS_W = 166, M = 6, ROW = 13;
    private static final int[] TEXT_COLORS = {0xFFF2F2F7, 0xFFFFD166, 0xFF7CFFB2, 0xFF6EC1FF, 0xFFFF6B8B, 0xFFB794FF, 0xFFFFA45C};
    private static final int[] BG_COLORS = {0xFF0E0E14, 0xFF000000, 0xFF1B1030, 0xFF0B1B2B, 0xFF2B0B14, 0xFF14261A, 0xFF3A3A48};

    private final Screen parent;
    /** Current selection: elements (ordered) and/or a group. */
    public final Set<HudElement> selection = new LinkedHashSet<>();
    public HudGroup selectedGroup;

    private HudElement dragging, resizing;
    private double grabX, grabY, startScale, startMx;
    private boolean snapX, snapY;
    public static boolean listOpen = true;
    /** List panel position (top-left by default); drag its header to move it for this session. */
    private static int listX = M, listY = M;
    private boolean draggingPanel;
    private double panelGrabX, panelGrabY;
    private int listScroll, insScroll, listContentH, insContentH;
    private NumberSetting dragSlider;
    private HudElement dragSliderOwner;
    private int sliderX, sliderW;

    private interface Act { void run(int button, double mx, double my); }
    private record Hit(int x, int y, int w, int h, Act act, NumberSetting slider, HudElement owner) {}
    private final List<Hit> hits = new ArrayList<>();
    /** Panel rectangles from the last frame (clicks inside never reach the canvas). */
    private final List<int[]> panels = new ArrayList<>();

    public HudEditorScreen(Screen parent) { super(Text.literal("HUD Editor")); this.parent = parent; }

    @Override public boolean shouldPause() { return false; }

    // ================================================================== rendering

    @Override public void renderBackground(DrawContext ctx, int mx, int my, float delta) {
        if (client.world == null) ctx.fillGradient(0, 0, width, height, 0xFF1A1020, 0xFF07070B);
        else ctx.fill(0, 0, width, height, 0x40000000);
        int g = 16;
        for (int x = 0; x < width; x += g) ctx.fill(x, 0, x + 1, height, 0x0CFFFFFF);
        for (int y = 0; y < height; y += g) ctx.fill(0, y, width, y + 1, 0x0CFFFFFF);
    }

    @Override public void render(DrawContext ctx, int mx, int my, float delta) {
        hits.clear(); panels.clear();
        if (snapX) ctx.fill(width / 2, 0, width / 2 + 1, height, ColorUtil.withAlpha(Theme.accent(), 160));
        if (snapY) ctx.fill(0, height / 2, width, height / 2 + 1, ColorUtil.withAlpha(Theme.accent(), 160));

        HudModules.renderAll(ctx, width, height, true);
        HudElement hovered = dragging == null && resizing == null && !overPanel(mx, my) ? boxAt(mx, my) : null;
        for (HudElement e : boxes()) {
            int x = e.screenX(width), y = e.screenY(height), w = e.scaledW(), h = e.scaledH();
            boolean sel = isSelectedBox(e);
            boolean active = e == hovered || e == dragging || e == resizing || sel;
            Render2D.outline(ctx, x - 1, y - 1, w + 2, h + 2, active ? Theme.accent() : 0x50FFFFFF);
            if (e.anchored()) drawAnchorLink(ctx, e, x, y, w, h, active);
            if (active) {
                ctx.fill(x + w - 3, y + h - 3, x + w + 2, y + h + 2, Theme.accent());
                HudGroup g = HudModules.groupOf(e);
                String label = (g != null && g.leader(true) == e ? "Group: " + g.title() : e.name()) + "  " + Math.round(e.scale.get() * 100) + "%";
                label = Render2D.ellipsis(label, Math.max(60, width - x - 8));
                int ly = y > 12 ? y - 11 : y + h + 3;
                Render2D.roundRect(ctx, x - 1, ly - 1, Render2D.width(label) + 6, 10, 2, 0xE0141419);
                Render2D.text(ctx, label, x + 2, ly, Theme.TEXT, false);
            }
        }

        float panelAlpha = dragging != null || resizing != null ? 0.35f : 1f;
        long st = Render2D.pushStyle(-1, panelAlpha);
        try {
            drawList(ctx, mx, my);
            drawInspector(ctx, mx, my);
        } finally { Render2D.restoreStyle(st); }

        String help = "Drag header: move panel \u2022 Drag to move \u2022 Corner/scroll: size \u2022 Ctrl+click: multi-select \u2022 Arrows: nudge \u2022 Del: hide \u2022 Esc: save";
        help = Render2D.ellipsis(help, width - 16);
        int hw = Render2D.width(help) + 12;
        Render2D.roundRect(ctx, (width - hw) / 2, height - 18, hw, 14, 4, 0xC0141419);
        Render2D.centeredText(ctx, help, width / 2, height - 15, Theme.TEXT_DIM, false);
        super.render(ctx, mx, my, delta);
    }

    private void drawAnchorLink(DrawContext ctx, HudElement e, int x, int y, int w, int h, boolean active) {
        int i = e.anchor.index() - 1;
        int c = i % 3, r = i / 3;
        int ax = c == 0 ? 0 : c == 1 ? width / 2 : width - 1;
        int ay = r == 0 ? 0 : r == 1 ? height / 2 : height - 1;
        int col = ColorUtil.withAlpha(Theme.accent(), active ? 200 : 70);
        Render2D.roundRect(ctx, ax - 2, ay - 2, 4, 4, 2, col);
        if (active) {
            int ex = c == 0 ? x : c == 1 ? x + w / 2 : x + w, ey = r == 0 ? y : r == 1 ? y + h / 2 : y + h;
            ctx.fill(Math.min(ax, ex), ay, Math.max(ax, ex) + 1, ay + 1, ColorUtil.withAlpha(col, 90));
            ctx.fill(ex, Math.min(ay, ey), ex + 1, Math.max(ay, ey) + 1, ColorUtil.withAlpha(col, 90));
        }
    }

    // ------------------------------------------------------------------ list panel (top-left)

    private void drawList(DrawContext ctx, int mx, int my) {
        listX = Math.max(0, Math.min(width - LIST_W, listX));
        listY = Math.max(0, Math.min(height - 40, listY));
        int x = listX, y = listY;
        int maxH = height - y - M - 20;
        int footer = 3 * 17 + 6;
        int bodyH = listOpen ? Math.min(listContentH, Math.max(40, maxH - 22 - footer)) : 0;
        int ph = listOpen ? 22 + bodyH + footer : 20;
        panels.add(new int[]{x, y, LIST_W, ph});
        Paint.panel(ctx, x, y, LIST_W, ph);
        Render2D.text(ctx, "HUD Editor", x + 8, y + 6, Theme.TEXT, false);
        String count = HudModules.groups().size() + " groups";
        Render2D.text(ctx, count, x + LIST_W - 26 - Render2D.width(count), y + 6, Theme.TEXT_FAINT, false);
        Render2D.text(ctx, listOpen ? "\u25B4" : "\u25BE", x + LIST_W - 14, y + 6, Theme.TEXT_DIM, false);
        hit(x, y, LIST_W - 18, 18, (b, a, c) -> { draggingPanel = true; panelGrabX = a - listX; panelGrabY = c - listY; });
        hit(x + LIST_W - 18, y, 18, 18, (b, a, c) -> listOpen = !listOpen);
        if (!listOpen) return;

        int top = y + 20, ry = top - listScroll;
        ctx.enableScissor(x + 2, top, x + LIST_W - 2, top + bodyH);
        int start = ry;
        List<HudGroup> groups = HudModules.groups();
        for (int gi = 0; gi < groups.size(); gi++) {
            HudGroup g = groups.get(gi);
            boolean gsel = g == selectedGroup;
            boolean vis = ry + ROW > top && ry < top + bodyH;
            if (vis) {
                if (gsel) Render2D.roundRect(ctx, x + 4, ry, LIST_W - 8, ROW, 3, ColorUtil.withAlpha(Theme.accent(), 70));
                else if (Render2D.hovered(mx, my, x + 4, ry, LIST_W - 8, ROW)) Render2D.roundRect(ctx, x + 4, ry, LIST_W - 8, ROW, 3, Theme.SURFACE_3);
                Render2D.text(ctx, "\u25A3", x + 8, ry + 2, Theme.accent(), false);
                Render2D.text(ctx, Render2D.ellipsis("Group " + (gi + 1) + " \u2022 " + g.members.size(), LIST_W - 30), x + 20, ry + 2, Theme.TEXT, false);
                final HudGroup fg = g;
                hitClip(x + 4, ry, LIST_W - 8, ROW, top, bodyH, (b, a, c) -> { selection.clear(); selectedGroup = fg; insScroll = 0; });
            }
            ry += ROW;
            for (HudElement e : g.elements()) { if (rowVisible(ry, top, bodyH)) elementRow(ctx, mx, my, e, x, 10, ry, top, bodyH); ry += ROW; }
            ry += 2;
        }
        for (HudElement e : HudModules.all()) {
            if (HudModules.groupOf(e) != null) continue;
            if (rowVisible(ry, top, bodyH)) elementRow(ctx, mx, my, e, x, 0, ry, top, bodyH);
            ry += ROW;
        }
        listContentH = ry - start + 2;
        ctx.disableScissor();
        if (listContentH > bodyH) {
            int track = bodyH - 4, th = Math.max(12, track * bodyH / listContentH);
            int ty = top + 2 + (int) ((track - th) * (listScroll / (double) Math.max(1, listContentH - bodyH)));
            Render2D.roundRect(ctx, x + LIST_W - 4, ty, 2, th, 1, ColorUtil.withAlpha(Theme.accent(), 120));
        }
        listScroll = Math.max(0, Math.min(listScroll, Math.max(0, listContentH - bodyH)));

        int fy = top + bodyH + 4;
        int bw = LIST_W - 12;
        boolean canGroup = selection.size() >= 2;
        button(ctx, mx, my, x + 6, fy, bw, canGroup ? "Group selected (" + selection.size() + ")" : "Group selected", canGroup ? 1 : 3,
                (b, a, c) -> { if (selection.size() >= 2) groupSelection(); else Notifications.info("HUD", "Ctrl+click 2+ elements to group them"); });
        button(ctx, mx, my, x + 6, fy + 17, bw, "Reset layout", 2, (b, a, c) -> resetLayout());
        button(ctx, mx, my, x + 6, fy + 34, bw, "Done", 0, (b, a, c) -> close());
    }

    private static boolean rowVisible(int ry, int top, int bodyH) { return ry + ROW > top && ry < top + bodyH; }

    private void elementRow(DrawContext ctx, int mx, int my, HudElement e, int px, int indent, int ry, int top, int bodyH) {
        int x = px + indent;
        int w = LIST_W - 8 - indent;
        boolean sel = selection.contains(e);
        if (sel) Render2D.roundRect(ctx, x + 4, ry, w, ROW, 3, ColorUtil.withAlpha(Theme.accent(), 55));
        else if (Render2D.hovered(mx, my, x + 4, ry, w, ROW)) Render2D.roundRect(ctx, x + 4, ry, w, ROW, 3, Theme.SURFACE_3);
        Render2D.roundRect(ctx, x + 8, ry + 3, 7, 7, 2, e.isEnabled() ? Theme.accent() : Theme.SURFACE_3);
        if (e.isEnabled()) ctx.fill(x + 10, ry + 5, x + 13, ry + 8, 0xFFFFFFFF);
        String n = e.name() + (e.anchored() ? "  \u2693" : "");
        Render2D.text(ctx, Render2D.ellipsis(n, w - 22), x + 20, ry + 2, e.isEnabled() ? Theme.TEXT : Theme.TEXT_FAINT, false);
        hitClip(x + 6, ry, 12, ROW, top, bodyH, (b, a, c) -> { e.toggle(); ConfigManager.markDirty(); });
        hitClip(x + 18, ry, w - 14, ROW, top, bodyH, (b, a, c) -> selectElement(e, ctrl()));
    }

    // ------------------------------------------------------------------ inspector

    private HudElement styleTarget() {
        if (selectedGroup != null) {
            HudElement lead = selectedGroup.leader(true);
            if (lead != null) return lead;
            List<HudElement> els = selectedGroup.elements();
            return els.isEmpty() ? null : els.get(0);
        }
        return selection.size() == 1 ? selection.iterator().next() : null;
    }

    private void drawInspector(DrawContext ctx, int mx, int my) {
        HudGroup group = selectedGroup;
        HudElement t = styleTarget();
        if (group == null && t != null) group = HudModules.groupOf(t);
        if (t == null && selection.size() < 2) { insContentH = 0; return; }

        int x = listX + LIST_W + 4, y = listY;
        if (x + INS_W > width - 2) x = listX - INS_W - 4;
        if (x < 0) { x = Math.max(0, Math.min(width - INS_W, listX)); y = listY + 24; }
        y = Math.max(M, Math.min(y, height - 20 - M - (insContentH + 8)));
        int maxH = height - y - M - 20;
        int ph = Math.min(maxH, insContentH + 8);
        panels.add(new int[]{x, y, INS_W, ph});
        Paint.panel(ctx, x, y, INS_W, ph);
        ctx.enableScissor(x + 1, y + 1, x + INS_W - 1, y + ph - 1);
        int cy = y + 6 - insScroll, start = cy;
        int ix = x + 8, iw = INS_W - 16;

        if (t == null) {
            // multi selection
            Render2D.text(ctx, selection.size() + " elements selected", ix, cy, Theme.accent(), false); cy += 14;
            button(ctx, mx, my, ix, cy, iw, "Group selected", 1, (b, a, c) -> groupSelection()); cy += 17;
            button(ctx, mx, my, ix, cy, iw, "Reset positions", 0, (b, a, c) -> { for (HudElement e : selection) e.resetPosition(); ConfigManager.markDirty(); }); cy += 17;
            button(ctx, mx, my, ix, cy, iw, "Hide selected", 2, (b, a, c) -> { for (HudElement e : selection) e.setEnabled(false); selection.clear(); ConfigManager.markDirty(); }); cy += 17;
        } else {
            String title = selectedGroup != null ? "Group " + (HudModules.groups().indexOf(selectedGroup) + 1) : t.name();
            Render2D.text(ctx, Render2D.ellipsis(title, iw), ix, cy, Theme.accent(), false);
            cy += 12;
            if (selectedGroup != null) { Render2D.text(ctx, "Style of the group = first member", ix, cy, Theme.TEXT_FAINT, false); cy += 11; }

            // Anchor
            Render2D.text(ctx, "Anchor", ix, cy + 6, Theme.TEXT_DIM, false);
            int gx = ix + iw - 3 * 13 - 34, gy = cy;
            for (int r = 0; r < 3; r++) for (int c = 0; c < 3; c++) {
                int idx = 1 + r * 3 + c;
                int cx0 = gx + c * 13, cy0 = gy + r * 8;
                boolean on = t.anchor.index() == idx;
                boolean hov = Render2D.hovered(mx, my, cx0, cy0, 12, 7);
                Render2D.roundRect(ctx, cx0, cy0, 12, 7, 2, on ? Theme.accent() : hov ? Theme.SURFACE_3 : Theme.SURFACE_2);
                final String a = HudElement.ANCHORS[idx];
                hit(cx0, cy0, 12, 7, (b, q, w) -> { t.setAnchor(a, width, height); ConfigManager.markDirty(); });
            }
            boolean free = !t.anchored();
            Paint.chip(ctx, gx + 3 * 13 + 2, gy, 30, 23, "Free", free);
            hit(gx + 3 * 13 + 2, gy, 30, 23, (b, q, w) -> { t.setAnchor("Free", width, height); ConfigManager.markDirty(); });
            cy += 28;

            cy = slider(ctx, mx, my, t, t.scale, "Size", ix, cy, iw);
            cy = slider(ctx, mx, my, t, t.opacity, "Background opacity", ix, cy, iw);
            cy = slider(ctx, mx, my, t, t.alpha, "Element opacity", ix, cy, iw);
            cy = slider(ctx, mx, my, t, t.radius, "Corner radius", ix, cy, iw);

            int hw = (iw - 3) / 2;
            toggleChip(ctx, ix, cy, hw, t.background, "Background"); toggleChip(ctx, ix + hw + 3, cy, iw - hw - 3, t.blur, "Blur"); cy += 15;
            toggleChip(ctx, ix, cy, hw, t.textShadow, "Shadow"); toggleChip(ctx, ix + hw + 3, cy, iw - hw - 3, t.border, "Border"); cy += 15;
            toggleChip(ctx, ix, cy, iw, t.accentLabel, "Accent labels"); cy += 17;

            String fl = "Font: " + t.font.get();
            Paint.chip(ctx, ix, cy, iw, 13, fl, false);
            hit(ix, cy, iw, 13, (b, q, w) -> { t.font.cycle(b == 1 ? -1 : 1); ConfigManager.markDirty(); });
            cy += 17;

            cy = swatches(ctx, mx, my, "Text", t.textColor, TEXT_COLORS, ix, cy, iw);
            cy = swatches(ctx, mx, my, "Panel", t.bgColor, BG_COLORS, ix, cy, iw);

            int tw = (iw - 6) / 3;
            button(ctx, mx, my, ix, cy, tw, "Settings", 0, (b, q, w) -> { ClickGuiScreen.focus(t); client.setScreen(dev.krivetka.client.module.ui.ClickGuiModule.create(this)); });
            button(ctx, mx, my, ix + tw + 3, cy, tw, "Reset", 0, (b, q, w) -> { t.resetPosition(); ConfigManager.markDirty(); });
            button(ctx, mx, my, ix + 2 * (tw + 3), cy, iw - 2 * (tw + 3), "Hide", 2, (b, q, w) -> { t.setEnabled(false); ConfigManager.markDirty(); });
            cy += 19;

            if (group != null) cy = groupSection(ctx, mx, my, group, ix, cy, iw);
        }
        insContentH = cy - start + 2;
        ctx.disableScissor();
        insScroll = Math.max(0, Math.min(insScroll, Math.max(0, insContentH + 8 - ph)));
    }

    private int groupSection(DrawContext ctx, int mx, int my, HudGroup g, int ix, int cy, int iw) {
        ctx.fill(ix, cy, ix + iw, cy + 1, 0x20FFFFFF);
        cy += 5;
        Render2D.text(ctx, "Group members", ix, cy, Theme.accent(), false);
        cy += 12;
        List<String> mem = g.members;
        for (int i = 0; i < mem.size(); i++) {
            final int idx = i;
            var mod = dev.krivetka.client.module.ModuleManager.byId(mem.get(i));
            String n = mod == null ? mem.get(i) : mod.name();
            boolean on = mod != null && mod.isEnabled();
            Render2D.text(ctx, (i + 1) + ".", ix, cy + 2, Theme.TEXT_FAINT, false);
            Render2D.text(ctx, Render2D.ellipsis(n, iw - 56), ix + 12, cy + 2, on ? Theme.TEXT : Theme.TEXT_FAINT, false);
            int bx = ix + iw - 42;
            smallBtn(ctx, mx, my, bx, cy, "\u25B2", i > 0, (b, q, w) -> moveMember(g, idx, -1));
            smallBtn(ctx, mx, my, bx + 14, cy, "\u25BC", i < mem.size() - 1, (b, q, w) -> moveMember(g, idx, 1));
            smallBtn(ctx, mx, my, bx + 28, cy, "\u2715", true, (b, q, w) -> removeMember(g, idx));
            cy += 13;
        }
        cy += 2;
        int hw = (iw - 3) / 2;
        Paint.chip(ctx, ix, cy, hw, 13, "Sep: " + (g.sepStyle.equals("Custom") ? g.customSep : g.sepStyle), g.separators);
        hit(ix, cy, hw, 13, (b, q, w) -> {
            if (b == 1 && g.sepStyle.equals("Custom")) {
                String[] opts = {"-", "\u00BB", "::", "~", "\u25C6", "\u00B7", "\u2016", "+", "\u2192"};
                int k = java.util.Arrays.asList(opts).indexOf(g.customSep);
                g.customSep = opts[(k + 1) % opts.length];
            } else g.cycleSep();
            ConfigManager.markDirty();
        });
        button(ctx, mx, my, ix + hw + 3, cy, iw - hw - 3, "Split group", 2, (b, q, w) -> splitGroup(g));
        cy += 17;
        return cy;
    }

    // ------------------------------------------------------------------ small widgets

    private int slider(DrawContext ctx, int mx, int my, HudElement owner, NumberSetting s, String label, int x, int y, int w) {
        Render2D.text(ctx, label, x, y, Theme.TEXT_DIM, false);
        String v = s.display();
        Render2D.text(ctx, v, x + w - Render2D.width(v), y, Theme.TEXT, false);
        Paint.slider(ctx, x + 3, y + 12, w - 6, s.fraction(), dragSlider == s);
        hits.add(new Hit(x, y + 8, w, 12, (b, q, ww) -> { }, s, owner));
        return y + 21;
    }

    private void toggleChip(DrawContext ctx, int x, int y, int w, BoolSetting s, String label) {
        Paint.chip(ctx, x, y, w, 13, label, s.on());
        hit(x, y, w, 13, (b, q, ww) -> { s.toggle(); ConfigManager.markDirty(); });
    }

    private int swatches(DrawContext ctx, int mx, int my, String label, ColorSetting s, int[] colors, int x, int y, int w) {
        Render2D.text(ctx, label, x, y + 2, Theme.TEXT_DIM, false);
        int sx = x + 32, size = 11, gap = 3;
        for (int c : colors) {
            boolean on = (s.argb() & 0xFFFFFF) == (c & 0xFFFFFF);
            if (on) Render2D.roundRect(ctx, sx - 1, y - 1, size + 2, size + 2, 3, Theme.accent());
            Render2D.roundRect(ctx, sx, y, size, size, 2, c | 0xFF000000);
            final int col = c;
            hit(sx, y, size, size, (b, q, ww) -> { s.set(col); ConfigManager.markDirty(); });
            sx += size + gap;
        }
        return y + 15;
    }

    /** kind: 0 normal, 1 primary, 2 danger, 3 disabled. */
    private void button(DrawContext ctx, int mx, int my, int x, int y, int w, String label, int kind, Act act) {
        boolean hov = Render2D.hovered(mx, my, x, y, w, 14);
        int bg = switch (kind) {
            case 1 -> ColorUtil.withAlpha(Theme.accent(), hov ? 200 : 150);
            case 2 -> hov ? 0x60FF4D5E : 0x30FF4D5E;
            case 3 -> Theme.SURFACE_2;
            default -> hov ? Theme.SURFACE_3 : Theme.SURFACE_2;
        };
        Render2D.roundRect(ctx, x, y, w, 14, 4, bg);
        Render2D.centeredText(ctx, Render2D.ellipsis(label, w - 6), x + w / 2, y + 3, kind == 3 ? Theme.TEXT_FAINT : Theme.TEXT, false);
        hit(x, y, w, 14, act);
    }

    private void smallBtn(DrawContext ctx, int mx, int my, int x, int y, String g, boolean enabled, Act act) {
        boolean hov = enabled && Render2D.hovered(mx, my, x, y, 12, 11);
        Render2D.roundRect(ctx, x, y, 12, 11, 3, hov ? Theme.SURFACE_3 : Theme.SURFACE_2);
        Render2D.centeredText(ctx, g, x + 6, y + 2, enabled ? Theme.TEXT : Theme.TEXT_FAINT, false);
        if (enabled) hit(x, y, 12, 11, act);
    }

    private void hit(int x, int y, int w, int h, Act a) { hits.add(new Hit(x, y, w, h, a, null, null)); }

    private void hitClip(int x, int y, int w, int h, int top, int bodyH, Act a) {
        int y0 = Math.max(y, top), y1 = Math.min(y + h, top + bodyH);
        if (y1 > y0) hits.add(new Hit(x, y0, w, y1 - y0, a, null, null));
    }

    // ================================================================== actions

    private boolean ctrl() {
        long win = client.getWindow().getHandle();
        return GLFW.glfwGetKey(win, GLFW.GLFW_KEY_LEFT_CONTROL) == GLFW.GLFW_PRESS || GLFW.glfwGetKey(win, GLFW.GLFW_KEY_RIGHT_CONTROL) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(win, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS;
    }

    public void selectElement(HudElement e, boolean multi) {
        selectedGroup = null;
        insScroll = 0;
        if (multi) { if (!selection.remove(e)) selection.add(e); }
        else { selection.clear(); selection.add(e); }
    }

    /** Merges the selected elements (in selection order) into a new group placed at the first element. */
    public HudGroup groupSelection() {
        if (selection.size() < 2) return null;
        List<HudElement> els = new ArrayList<>(selection);
        HudElement first = els.get(0);
        // the group box stays where the first element was
        int x = first.screenX(width), y = first.screenY(height);
        HudGroup old = HudModules.groupOf(first);
        if (old != null && old.leader(true) != null) { HudElement l = old.leader(true); x = l.screenX(width); y = l.screenY(height); if (l != first) copyPos(l, first); }
        List<String> ids = new ArrayList<>();
        for (HudElement e : els) { detach(e); ids.add(e.id()); if (!e.isEnabled()) e.setEnabled(true); }
        HudGroup g = new HudGroup(ids);
        HudEditorModule.INSTANCE.groups.add(g);
        if (old == null) first.setScreenPos(x, y, width, height);
        selection.clear(); selectedGroup = g;
        ConfigManager.markDirty();
        Notifications.success("HUD", "Grouped " + ids.size() + " elements");
        return g;
    }

    private void detach(HudElement e) {
        var gs = HudEditorModule.INSTANCE.groups;
        for (int i = gs.size() - 1; i >= 0; i--) {
            HudGroup g = gs.get(i);
            if (g.members.remove(e.id()) && g.members.size() < 2) { gs.remove(i); if (g == selectedGroup) selectedGroup = null; }
        }
    }

    private static void copyPos(HudElement from, HudElement to) {
        to.anchor.set(from.anchor.get());
        to.offX.set(from.offX.get()); to.offY.set(from.offY.get());
        to.posX.set(from.posX.get()); to.posY.set(from.posY.get());
        to.scale.set(from.scale.get());
    }

    public void moveMember(HudGroup g, int idx, int dir) {
        int j = idx + dir;
        if (j < 0 || j >= g.members.size()) return;
        HudElement oldLead = g.leader(true);
        java.util.Collections.swap(g.members, idx, j);
        HudElement newLead = g.leader(true);
        if (oldLead != null && newLead != null && oldLead != newLead) copyPos(oldLead, newLead);
        ConfigManager.markDirty();
    }

    public void removeMember(HudGroup g, int idx) {
        HudElement oldLead = g.leader(true);
        String id = g.members.remove(idx);
        var gs = HudEditorModule.INSTANCE.groups;
        HudElement removed = dev.krivetka.client.module.ModuleManager.byId(id) instanceof HudElement e ? e : null;
        if (g.members.size() < 2) { gs.remove(g); if (selectedGroup == g) selectedGroup = null; }
        else {
            HudElement newLead = g.leader(true);
            if (oldLead != null && newLead != null && oldLead != newLead) copyPos(oldLead, newLead);
        }
        if (removed != null && oldLead != null) {
            int x = oldLead.screenX(width), y = oldLead.screenY(height) + oldLead.scaledH() + 4;
            if (removed != oldLead) { removed.anchor.set("Free"); removed.setScreenPos(x, Math.min(height - 12, y), width, height); }
        }
        ConfigManager.markDirty();
    }

    /** Dissolves a group; members are stacked under the group's position so nothing overlaps. */
    public void splitGroup(HudGroup g) {
        HudElement lead = g.leader(true);
        int x = lead != null ? lead.screenX(width) : 4, y = lead != null ? lead.screenY(height) : 4;
        List<HudElement> els = g.elements();
        HudEditorModule.INSTANCE.groups.remove(g);
        if (selectedGroup == g) selectedGroup = null;
        HudModules.layoutDefaults(true);
        for (HudElement e : els) {
            if (e != lead) { e.anchor.set("Free"); e.setScreenPos(x, Math.min(height - e.scaledH(), y), width, height); }
            y += (e.isEnabled() ? e.scaledH() + 2 : 0);
        }
        selection.clear();
        ConfigManager.markDirty();
        Notifications.info("HUD", "Group split");
    }

    private void resetLayout() {
        for (HudElement e : HudModules.all()) e.resetPosition();
        HudEditorModule.INSTANCE.groups.clear();
        selection.clear(); selectedGroup = null;
        ConfigManager.markDirty();
        Notifications.info("HUD", "Layout reset to defaults");
    }

    // ================================================================== hit testing

    /** Draggable boxes: ungrouped visible elements and group leaders. */
    private List<HudElement> boxes() {
        List<HudElement> out = new ArrayList<>();
        for (HudElement e : HudModules.all()) if (e.visible(true) && !HudModules.hiddenInGroup(e, true)) out.add(e);
        return out;
    }

    private boolean isSelectedBox(HudElement e) {
        if (selection.contains(e)) return true;
        HudGroup g = HudModules.groupOf(e);
        return g != null && (g == selectedGroup || selection.stream().anyMatch(s -> g.members.contains(s.id())));
    }

    private HudElement boxAt(double mx, double my) {
        List<HudElement> b = boxes();
        for (int i = b.size() - 1; i >= 0; i--) {
            HudElement e = b.get(i);
            if (Render2D.hovered(mx, my, e.screenX(width) - 2, e.screenY(height) - 2, e.scaledW() + 5, e.scaledH() + 5)) return e;
        }
        return null;
    }

    private boolean overPanel(double mx, double my) {
        for (int[] p : panels) if (Render2D.hovered(mx, my, p[0], p[1], p[2], p[3])) return true;
        return false;
    }

    // ================================================================== input

    @Override public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x(), my = click.y();
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (!Render2D.hovered(mx, my, h.x(), h.y(), h.w(), h.h())) continue;
            if (h.slider() != null) {
                dragSlider = h.slider(); dragSliderOwner = h.owner(); sliderX = h.x() + 3; sliderW = h.w() - 6;
                applySlider(mx);
            } else h.act().run(click.button(), mx, my);
            return true;
        }
        if (overPanel(mx, my)) return true;
        HudElement e = boxAt(mx, my);
        if (e == null) { if (!ctrl()) { selection.clear(); selectedGroup = null; } return super.mouseClicked(click, doubled); }
        HudGroup g = HudModules.groupOf(e);
        if (ctrl()) { selectElement(e, true); return true; }
        if (g != null && g.leader(true) == e) { selection.clear(); selectedGroup = g; }
        else selectElement(e, false);
        insScroll = 0;
        if (click.button() == 1) return true;
        int x = e.screenX(width), y = e.screenY(height);
        if (Render2D.hovered(mx, my, x + e.scaledW() - 5, y + e.scaledH() - 5, 8, 8)) {
            resizing = e; startScale = e.scale.get(); startMx = mx;
        } else {
            dragging = e; grabX = mx - x; grabY = my - y;
        }
        return true;
    }

    private void applySlider(double mx) {
        if (dragSlider == null) return;
        HudElement o = dragSliderOwner;
        int x = o != null ? o.screenX(width) : 0, y = o != null ? o.screenY(height) : 0;
        dragSlider.setFraction((mx - sliderX) / Math.max(1, sliderW));
        if (o != null && dragSlider == o.scale) o.setScreenPos(x, y, width, height);
        ConfigManager.markDirty();
    }

    @Override public boolean mouseDragged(Click click, double dx, double dy) {
        double mx = click.x(), my = click.y();
        if (dragSlider != null) { applySlider(mx); return true; }
        if (draggingPanel) { listX = (int) Math.round(mx - panelGrabX); listY = (int) Math.round(my - panelGrabY); return true; }
        if (dragging != null) {
            int nx = (int) Math.round(mx - grabX), ny = (int) Math.round(my - grabY);
            HudEditorModule cfg = HudEditorModule.INSTANCE;
            boolean free = (click.modifiers() & GLFW.GLFW_MOD_SHIFT) != 0;
            if (cfg.snap.on() && !free) { int g = cfg.grid.i(); nx = Math.round(nx / (float) g) * g; ny = Math.round(ny / (float) g) * g; }
            int w = dragging.scaledW(), h = dragging.scaledH();
            snapX = Math.abs(nx + w / 2 - width / 2) < 4 && !free; if (snapX) nx = width / 2 - w / 2;
            snapY = Math.abs(ny + h / 2 - height / 2) < 4 && !free; if (snapY) ny = height / 2 - h / 2;
            nx = Math.max(0, Math.min(width - w, nx)); ny = Math.max(0, Math.min(height - h, ny));
            dragging.setScreenPos(nx, ny, width, height);
            return true;
        }
        if (resizing != null) {
            int x = resizing.screenX(width), y = resizing.screenY(height);
            double baseW = resizing.scaledW() / resizing.scale.get();
            resizing.scale.set(startScale + (mx - startMx) / Math.max(20, baseW));
            resizing.setScreenPos(x, y, width, height);
            return true;
        }
        return super.mouseDragged(click, dx, dy);
    }

    @Override public boolean mouseReleased(Click click) {
        if (dragging != null || resizing != null || dragSlider != null) ConfigManager.markDirty();
        dragging = null; resizing = null; dragSlider = null; dragSliderOwner = null; draggingPanel = false; snapX = snapY = false;
        return super.mouseReleased(click);
    }

    @Override public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (!panels.isEmpty()) {
            int[] lp = panels.get(0);
            if (Render2D.hovered(mx, my, lp[0], lp[1], lp[2], lp[3])) { listScroll -= (int) Math.round(v * 13); return true; }
        }
        if (overPanel(mx, my)) { insScroll -= (int) Math.round(v * 13); return true; }
        HudElement e = boxAt(mx, my);
        if (e != null) {
            int x = e.screenX(width), y = e.screenY(height);
            e.scale.set(e.scale.get() + Math.signum(v) * 0.05);
            e.setScreenPos(x, y, width, height);
            ConfigManager.markDirty();
            return true;
        }
        return false;
    }

    @Override public boolean keyPressed(KeyInput input) {
        int k = input.key();
        if (k == HudEditorModule.INSTANCE.key()) { close(); return true; }
        HudElement t = styleTarget();
        if (t != null && (k == GLFW.GLFW_KEY_LEFT || k == GLFW.GLFW_KEY_RIGHT || k == GLFW.GLFW_KEY_UP || k == GLFW.GLFW_KEY_DOWN)) {
            int step = (input.modifiers() & GLFW.GLFW_MOD_SHIFT) != 0 ? 5 : 1;
            int x = t.screenX(width), y = t.screenY(height);
            if (k == GLFW.GLFW_KEY_LEFT) x -= step; else if (k == GLFW.GLFW_KEY_RIGHT) x += step;
            else if (k == GLFW.GLFW_KEY_UP) y -= step; else y += step;
            t.setScreenPos(Math.max(0, x), Math.max(0, y), width, height);
            ConfigManager.markDirty();
            return true;
        }
        if (k == GLFW.GLFW_KEY_DELETE && !selection.isEmpty()) {
            for (HudElement e : selection) e.setEnabled(false);
            selection.clear(); ConfigManager.markDirty();
            return true;
        }
        if (k == GLFW.GLFW_KEY_G && (input.modifiers() & GLFW.GLFW_MOD_CONTROL) != 0) { groupSelection(); return true; }
        return super.keyPressed(input);
    }

    @Override public void close() {
        ConfigManager.saveAsync();
        client.setScreen(parent);
    }
}
