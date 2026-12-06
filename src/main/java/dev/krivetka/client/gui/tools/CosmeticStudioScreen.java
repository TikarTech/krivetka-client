package dev.krivetka.client.gui.tools;

import dev.krivetka.client.config.ConfigManager;
import dev.krivetka.client.cosmetic.*;
import dev.krivetka.client.cosmetic.CosmeticDef.Cat;
import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.gui.kit.KitScreen;
import dev.krivetka.client.module.fx.CosmeticsModule;
import dev.krivetka.client.notification.Notifications;
import dev.krivetka.client.setting.Setting;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import java.util.*;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.util.math.Vec3d;

/**
 * Cosmetic Studio 2.1: catalog with categories, search and live thumbnails, rotatable character preview,
 * favourites, per-cosmetic parameter editor, combination editor, ready kits and saved sets.
 */
public final class CosmeticStudioScreen extends KitScreen {
    private static final String[] TABS = {"Catalog", "My look", "Kits & sets", "Settings"};
    private static int tab;
    private static String filter = "all", query = "", selected, editId;
    private static float yaw = 0.5f, tilt = 0.1f, zoom = 1f;
    private static boolean walk, swing;

    private final GuiCanvas preview = new GuiCanvas();
    private final Map<String, GuiCanvas> thumbs = new HashMap<>();
    private final Map<String, List<Loadout.Entry>> thumbEntries = new HashMap<>();
    private String newSet = "";
    private boolean rotating;
    private int pvx, pvy, pvw, pvh;
    private List<Loadout.Entry> previewOverride;
    private String lastClickId; private long lastClickAt;
    private Loadout.Entry tryEntry;

    public CosmeticStudioScreen(Screen parent) { super("Cosmetic Studio", parent); prefW = 660; prefH = 372; }

    private static CosmeticsModule m() { return CosmeticsModule.INSTANCE; }

    @Override public void removed() { CosmeticsModule.previewCape = null; super.removed(); }

    // ================================================================== main
    @Override protected void content(DrawContext ctx, int mx, int my, float delta) {
        CosmeticsModule m = m();
        Catalog.load();
        subtitle = Catalog.all().size() + " cosmetics \u2022 client-side visuals";
        previewOverride = null;
        int x0 = px + 8, top = py + 32;
        int tx = x0;
        for (int i = 0; i < TABS.length; i++) {
            final int t = i;
            String label = i == 1 ? TABS[i] + " (" + m.loadout().size() + ")" : TABS[i];
            int w = Render2D.width(label) + 14;
            chip(ctx, mx, my, tx, top, w, 16, label, tab == i, () -> { tab = t; });
            tx += w + 4;
        }
        // master switch
        String on = m.isEnabled() ? "On" : "Off";
        int sw = Render2D.width("Cosmetics") + 28;
        Render2D.text(ctx, "Cosmetics", px + pw - 8 - sw, top + 4, Theme.TEXT_DIM, false);
        toggle(ctx, mx, my, px + pw - 26, top + 3, "master", m.isEnabled(), () -> { m.toggle(); ConfigManager.markDirty(); });
        if (hover(mx, my, px + pw - 8 - sw, top, sw, 16)) hint = "Master switch (" + on + ")";

        int by = top + 22, bb = py + ph - 14, bh = bb - by;
        pvw = Math.max(112, Math.min(200, Math.round(pw * 0.30f)));
        pvx = px + pw - 8 - pvw;
        int mw = pvx - 6 - x0;
        switch (tab) {
            case 0 -> catalog(ctx, mx, my, x0, by, mw, bh);
            case 1 -> myLook(ctx, mx, my, x0, by, mw, bh);
            case 2 -> kits(ctx, mx, my, x0, by, mw, bh);
            default -> settings(ctx, mx, my, x0, by, mw, bh);
        }
        int infoH = tab == 0 ? 58 : 20;
        pvy = by; pvh = bh - infoH;
        drawPreview(ctx, mx, my);
        if (tab == 0) selectedInfo(ctx, mx, my, pvx, pvy + pvh + 4, pvw);
        else previewControls(ctx, mx, my, pvx, pvy + pvh + 4, pvw);
    }

    // ================================================================== catalog
    private List<CosmeticDef> filtered() {
        CosmeticsModule m = m();
        List<CosmeticDef> out = new ArrayList<>();
        for (CosmeticDef d : Catalog.all()) {
            boolean in = switch (filter) {
                case "all" -> true;
                case "fav" -> m.isFav(d.id);
                case "active" -> m.loadout().has(d.id);
                case "excl" -> d.exclusive;
                default -> filter.equals("cat:" + d.cat.name());
            };
            if (in && d.matches(query)) out.add(d);
        }
        return out;
    }

    private int count(String f) {
        CosmeticsModule m = m();
        int n = 0;
        for (CosmeticDef d : Catalog.all()) {
            boolean in = switch (f) { case "all" -> true; case "fav" -> m.isFav(d.id); case "active" -> m.loadout().has(d.id); case "excl" -> d.exclusive; default -> f.equals("cat:" + d.cat.name()); };
            if (in) n++;
        }
        return n;
    }

    private void catalog(DrawContext ctx, int mx, int my, int x, int y, int w, int h) {
        int sbw = w < 330 ? 80 : 104;
        field(ctx, mx, my, "search", x, y, sbw, 16, query, "\u2315 Search", true, v -> { query = v; resetScroll("grid"); });
        int sy = beginScroll(ctx, "cats", x - 2, y + 20, sbw + 4, h - 20);
        List<String[]> rows = new ArrayList<>();
        rows.add(new String[]{"all", "\u25A6", "All"});
        rows.add(new String[]{"fav", "\u2605", "Favourites"});
        rows.add(new String[]{"active", "\u2714", "Wearing"});
        rows.add(new String[]{"excl", "\u2726", "KRIVETKA"});
        for (Cat c : Cat.values()) if (c != Cat.KRIVETKA) rows.add(new String[]{"cat:" + c.name(), c.icon, c.title});
        rows.add(new String[]{"cat:KRIVETKA", Cat.KRIVETKA.icon, "Showcase FX"});
        for (String[] r : rows) {
            if (rowVisible(sy, 14)) {
                boolean sel = filter.equals(r[0]);
                boolean hov = hover(mx, my, x, sy, sbw, 13);
                if (sel || hov) Render2D.roundRect(ctx, x, sy, sbw, 13, 3, sel ? ColorUtil.withAlpha(Theme.accent(), 60) : Theme.SURFACE_2);
                int ic = r[0].equals("excl") || r[0].equals("cat:KRIVETKA") ? 0xFFFF6A3C : sel ? Theme.accent() : Theme.TEXT_DIM;
                Render2D.text(ctx, r[1], x + 3, sy + 3, ic, false);
                String cnt = String.valueOf(count(r[0]));
                Render2D.text(ctx, Render2D.ellipsis(r[2], sbw - 18 - Render2D.width(cnt)), x + 13, sy + 3, sel ? Theme.TEXT : Theme.TEXT_DIM, false);
                Render2D.text(ctx, cnt, x + sbw - 3 - Render2D.width(cnt), sy + 3, Theme.TEXT_FAINT, false);
                final String f = r[0];
                region(x, sy, sbw, 13, b -> { filter = f; resetScroll("grid"); });
            }
            sy += 14;
        }
        endScroll(ctx, sy);

        int gx = x + sbw + 6, gw = w - sbw - 6;
        List<CosmeticDef> list = filtered();
        int cols = Math.max(3, (gw + 4) / 60);
        int cw = (gw - 6 - (cols - 1) * 4) / cols, thumbH = cw - 6, ch = thumbH + 16;
        int gy = beginScroll(ctx, "grid", gx - 2, y, gw + 2, h);
        if (list.isEmpty()) {
            Render2D.text(ctx, filter.equals("fav") ? "No favourites yet - press \u2605 on a cosmetic." : "Nothing found.", gx + 4, gy + 6, Theme.TEXT_FAINT, false);
            gy += 20;
        }
        for (int i = 0; i < list.size(); i++) {
            int cx = gx + (i % cols) * (cw + 4), cy = gy + (i / cols) * (ch + 4);
            if (rowVisible(cy, ch)) card(ctx, mx, my, list.get(i), cx, cy, cw, ch, thumbH);
        }
        gy += ((list.size() + cols - 1) / cols) * (ch + 4);
        endScroll(ctx, gy);
    }

    private void card(DrawContext ctx, int mx, int my, CosmeticDef d, int x, int y, int w, int h, int thumbH) {
        CosmeticsModule m = m();
        boolean worn = m.loadout().has(d.id), sel = d.id.equals(selected), hov = hover(mx, my, x, y, w, h);
        Render2D.roundRect(ctx, x, y, w, h, 5, hov ? Theme.SURFACE_3 : Theme.SURFACE_2);
        // rarity glow at the bottom of the thumbnail
        ctx.fillGradient(x + 1, y + thumbH - 14, x + w - 1, y + thumbH, 0x00000000, ColorUtil.withAlpha(d.rarity.color, 50));
        thumb(ctx, d, x + 1, y + 1, w - 2, thumbH - 1);
        ctx.fill(x + 3, y + thumbH, x + w - 3, y + thumbH + 1, ColorUtil.withAlpha(d.rarity.color, 200));
        Render2D.text(ctx, Render2D.ellipsis(d.name, w - 6), x + 3, y + thumbH + 4, worn ? Theme.TEXT : Theme.TEXT_DIM, false);
        if (sel) Render2D.roundOutline(ctx, x, y, w, h, 5, 1, Theme.accent());
        else if (worn) Render2D.roundOutline(ctx, x, y, w, h, 5, 1, ColorUtil.withAlpha(Theme.SUCCESS, 140));
        if (worn) Render2D.text(ctx, "\u2714", x + w - 9, y + 3, Theme.SUCCESS, true);
        boolean fav = m.isFav(d.id);
        if (fav || hov) Render2D.text(ctx, "\u2605", x + 3, y + 3, fav ? 0xFFFFC23D : 0x80FFFFFF, true);
        if (d.exclusive) Render2D.text(ctx, "K", x + w - 9, y + thumbH - 11, 0xFFFF6A3C, true);
        if (hov) hint = d.name + " \u2022 " + d.cat.title + " \u2022 " + d.rarity.title + (d.desc.isEmpty() ? "" : " - " + d.desc) + "  (double-click to wear)";
        region(x + 1, y + 1, 11, 11, b -> m.toggleFav(d.id));
        region(x, y, w, h, b -> {
            if (b == 1) { m.toggle(d); return; }
            long now = System.currentTimeMillis();
            boolean dbl = d.id.equals(lastClickId) && now - lastClickAt < 350;
            lastClickId = d.id; lastClickAt = now;
            if (dbl) { m.toggle(d); return; }
            selected = d.id; tryEntry = null;
        });
    }

    private void thumb(DrawContext ctx, CosmeticDef d, int x, int y, int w, int h) {
        GuiCanvas c = thumbs.computeIfAbsent(d.id, k -> new GuiCanvas());
        List<Loadout.Entry> es = thumbEntries.computeIfAbsent(d.id, k -> List.of(new Loadout.Entry(d, d.freshParams())));
        Loadout.Entry worn = m().loadout().find(d.id);
        List<Loadout.Entry> use = worn != null ? List.of(worn) : es;
        boolean back = d.cat == Cat.WINGS || d.cat == Cat.CAPES || "back".equals(d.slot);
        float scale = h / 2.3f * d.focusZoom;
        c.lite = true;
        Vec3d focus = d.cat == Cat.PETS ? new Vec3d(0.75, d.focusY, 0.35) : new Vec3d(0, d.focusY, 0);
        c.setup(x + w / 2f, y + h / 2f, scale, back ? (float) Math.PI - 0.55f : d.cat == Cat.PETS ? 0.9f : 0.55f, 0.18f, focus);
        ctx.enableScissor(x, y, x + w, y + h);
        try { c.render(ctx, use, null, scale, x, y, x + w, y + h); } finally { ctx.disableScissor(); }
    }

    private void selectedInfo(DrawContext ctx, int mx, int my, int x, int y, int w) {
        CosmeticsModule m = m();
        CosmeticDef d = Catalog.get(selected);
        if (d == null) { paragraph(ctx, "Select a cosmetic to try it on. Double-click or \"Wear\" adds it to your look.", x + 2, y + 2, w - 4, Theme.TEXT_FAINT); return; }
        Render2D.boldText(ctx, Render2D.ellipsis(d.name, w - 4), x + 2, y, d.rarity.color);
        Render2D.text(ctx, Render2D.ellipsis(d.cat.title + " \u2022 " + d.rarity.title, w - 4), x + 2, y + 11, Theme.TEXT_FAINT, false);
        Render2D.text(ctx, Render2D.ellipsis(d.desc, w - 4), x + 2, y + 21, Theme.TEXT_DIM, false);
        if (hover(mx, my, x, y + 20, w, 10) && !d.desc.isEmpty()) hint = d.desc;
        boolean worn = m.loadout().has(d.id);
        int bw = (w - 8) / 3, byy = y + 36;
        button(ctx, mx, my, x, byy, bw + 10, 16, worn ? "Remove" : "Wear", worn ? 2 : 0, () -> m.toggle(d));
        button(ctx, mx, my, x + bw + 14, byy, bw - 6, 16, m.isFav(d.id) ? "\u2605" : "\u2606", 1, () -> m.toggleFav(d.id));
        button(ctx, mx, my, x + 2 * bw + 12, byy, w - 2 * bw - 12, 16, "Edit", 1, () -> { if (!m.loadout().has(d.id)) m.wear(d); editId = d.id; tab = 1; });
        List<Loadout.Entry> conf = m.loadout().conflicts(d);
        if (!worn && !conf.isEmpty() && hover(mx, my, x, byy, bw + 10, 16)) hint = "Replaces " + conf.get(0).def.name + " (same slot: " + d.slot + ")";
    }

    // ================================================================== my look (combination editor)
    private void myLook(DrawContext ctx, int mx, int my, int x, int y, int w, int h) {
        CosmeticsModule m = m();
        Loadout l = m.loadout();
        int lw = Math.min(160, Math.max(110, (int) (w * 0.45)));
        int listH = h - 42;
        int sy = beginScroll(ctx, "look", x - 2, y, lw + 4, listH);
        if (l.isEmpty()) { sy = paragraph(ctx, "Nothing worn yet. Pick cosmetics in the Catalog or apply a kit.", x + 2, sy + 2, lw - 4, Theme.TEXT_FAINT); }
        if (editId == null || !l.has(editId)) editId = l.isEmpty() ? null : l.entries.get(0).def.id;
        for (int i = 0; i < l.entries.size(); i++) {
            Loadout.Entry e = l.entries.get(i);
            final int idx = i;
            if (rowVisible(sy, 18)) {
                boolean sel = e.def.id.equals(editId), hov = hover(mx, my, x, sy, lw, 17);
                Render2D.roundRect(ctx, x, sy, lw, 17, 4, sel ? ColorUtil.withAlpha(Theme.accent(), 55) : hov ? Theme.SURFACE_3 : Theme.SURFACE_2);
                ctx.fill(x, sy + 3, x + 2, sy + 14, e.def.rarity.color);
                Render2D.text(ctx, e.visible ? "\u25C9" : "\u25CB", x + 5, sy + 5, e.visible ? Theme.TEXT : Theme.TEXT_FAINT, false);
                if (hover(mx, my, x + 3, sy, 11, 17)) hint = e.visible ? "Hide (keeps it in your look)" : "Show";
                region(x + 3, sy, 11, 17, b -> { e.visible = !e.visible; m.save(); });
                boolean warn = !l.overlaps(e.def).isEmpty();
                int nameW = lw - 58 - (warn ? 8 : 0);
                Render2D.text(ctx, Render2D.ellipsis(e.def.name, nameW), x + 16, sy + 5, e.visible ? Theme.TEXT : Theme.TEXT_FAINT, false);
                if (warn) {
                    Render2D.text(ctx, "!", x + 16 + nameW + 3, sy + 5, Theme.WARNING, false);
                    if (hover(mx, my, x + 14 + nameW, sy, 10, 17)) hint = "May overlap with " + l.overlaps(e.def).get(0).def.name + " (both use the " + e.def.zone + " area)";
                }
                icon(ctx, mx, my, x + lw - 40, sy + 1, "\u2191", "Move up (drawn earlier)", () -> { l.move(idx, -1); m.save(); });
                icon(ctx, mx, my, x + lw - 27, sy + 1, "\u2193", "Move down (drawn later)", () -> { l.move(idx, 1); m.save(); });
                icon(ctx, mx, my, x + lw - 14, sy + 1, "\u00D7", "Remove", () -> m.takeOff(e.def.id));
                region(x, sy, lw, 17, b -> editId = e.def.id);
                if (hov && hint.isEmpty()) hint = "Render order: top is drawn first \u2022 " + e.def.cat.title + (e.def.slot != null ? " \u2022 slot " + e.def.slot : "");
            }
            sy += 19;
        }
        endScroll(ctx, sy);
        int fy = y + listH + 4;
        field(ctx, mx, my, "lookset", x, fy, lw - 44, 16, newSet, "Set name", true, v -> newSet = v);
        button(ctx, mx, my, x + lw - 40, fy, 40, 16, "Save", 0, this::saveSet);
        button(ctx, mx, my, x, fy + 20, lw / 2 - 2, 16, "Clear all", 2, () -> { if (!l.isEmpty()) confirm("Remove everything?", "Your current look will be cleared.", "Clear", m::clearAll); });
        button(ctx, mx, my, x + lw / 2 + 2, fy + 20, lw - lw / 2 - 2, 16, "Catalog", 1, () -> tab = 0);

        int ex = x + lw + 8, ew = w - lw - 8;
        Loadout.Entry e = editId == null ? null : l.find(editId);
        int ey = beginScroll(ctx, "edit", ex - 2, y, ew + 4, h);
        if (e == null) ey = paragraph(ctx, "Select a worn cosmetic to edit its colours, size, speed and parts.", ex, ey + 2, ew, Theme.TEXT_FAINT);
        else ey = editor(ctx, mx, my, e, ex, ey, ew);
        endScroll(ctx, ey);
    }

    private void icon(DrawContext ctx, int mx, int my, int x, int y, String glyph, String tip, Runnable r) {
        boolean hov = hover(mx, my, x, y, 12, 15);
        if (hov) { Render2D.roundRect(ctx, x, y, 12, 15, 3, 0x30FFFFFF); hint = tip; }
        Render2D.centeredText(ctx, glyph, x + 6, y + 4, hov ? Theme.TEXT : Theme.TEXT_DIM, false);
        region(x, y, 12, 15, b -> { if (b == 0) r.run(); });
    }

    private void saveSet() {
        String n = newSet.trim();
        if (n.isEmpty()) { Notifications.warn("Cosmetics", "Enter a name for the set"); return; }
        if (m().loadout().isEmpty()) { Notifications.warn("Cosmetics", "Wear something first"); return; }
        m().saveCombo(n); newSet = "";
        Notifications.success("Cosmetics", "Set \"" + n + "\" saved");
    }

    interface FGet { float get(); }
    interface FSet { void set(float v); }

    private int slider(DrawContext ctx, int mx, int my, int x, int y, int w, String label, float min, float max, FGet g, FSet s, String fmt) {
        float v = g.get();
        String val = fmt.equals("%") ? Math.round(v * 100) + "%" : fmt.equals("x") ? String.format(Locale.ROOT, "%.2fx", v) : String.format(Locale.ROOT, "%+.2f", v);
        return sliderRow(ctx, mx, my, x, y, w, label, val, (v - min) / (max - min), f -> {
            float nv = (float) (min + f * (max - min));
            nv = Math.round(nv * 100) / 100f;
            s.set(nv); m().save();
        });
    }

    private int chips(DrawContext ctx, int mx, int my, int x, int y, int w, String[] labels, int sel, java.util.function.IntConsumer pick) {
        int cx = x;
        for (int i = 0; i < labels.length; i++) {
            int bw = Render2D.width(labels[i]) + 10;
            if (cx + bw > x + w && cx > x) { cx = x; y += 17; }
            final int k = i;
            chip(ctx, mx, my, cx, y, bw, 14, labels[i], i == sel, () -> { pick.accept(k); m().save(); });
            cx += bw + 3;
        }
        return y + 18;
    }

    private int editor(DrawContext ctx, int mx, int my, Loadout.Entry e, int x, int y, int w) {
        CosmeticDef d = e.def;
        CosParams p = e.params;
        Render2D.boldText(ctx, Render2D.ellipsis(d.name, w - 50), x, y + 2, d.rarity.color);
        button(ctx, mx, my, x + w - 44, y, 44, 14, "Reset", 3, () -> { e.params = d.freshParams(); m().save(); });
        y += 13;
        Render2D.text(ctx, Render2D.ellipsis(d.cat.title + " \u2022 " + d.rarity.title + (d.slot != null ? " \u2022 slot: " + d.slot : ""), w), x, y + 2, Theme.TEXT_FAINT, false);
        y += 13;
        if (!d.desc.isEmpty()) y = paragraph(ctx, d.desc, x, y, w, Theme.TEXT_DIM) + 2;
        int u = d.uses;
        if ((u & CosmeticDef.P_COLOR) != 0) {
            y = caption(ctx, "Colours", x, y);
            List<CosParams.Variant> vs = d.allVariants();
            String[] vn = new String[vs.size()];
            for (int i = 0; i < vn.length; i++) vn[i] = vs.get(i).name();
            y = chips(ctx, mx, my, x, y, w, vn, p.variant, k -> { CosParams.Variant v = vs.get(k); p.c1 = v.c1(); p.c2 = v.c2(); p.palette = v.palette(); p.variant = k; });
            y = chips(ctx, mx, my, x, y, w, CosParams.PALETTES, Arrays.asList(CosParams.PALETTES).indexOf(p.palette), k -> p.palette = CosParams.PALETTES[k]);
            if (rowVisible(y, 60)) {
                int pw2 = (w - 6) / 2;
                Render2D.text(ctx, "Colour 1", x, y, Theme.TEXT_FAINT, false);
                Render2D.text(ctx, "Colour 2", x + pw2 + 6, y, Theme.TEXT_FAINT, false);
                colorPicker(ctx, mx, my, "c1" + d.id, x, y + 10, pw2, 44, p.c1, c -> { p.c1 = c | 0xFF000000; m().save(); });
                colorPicker(ctx, mx, my, "c2" + d.id, x + pw2 + 6, y + 10, pw2, 44, p.c2, c -> { p.c2 = c | 0xFF000000; m().save(); });
            }
            y += 60;
        }
        if (d.cape != null && (u & CosmeticDef.P_SPEED) == 0) {
            y = paragraph(ctx, d.cape.equals("custom") ? "Pick your own 64x32 PNG in Settings \u2192 Choose cape image." : "Capes use the vanilla cape model, so they follow your body and elytra.", x, y, w, Theme.TEXT_FAINT) + 2;
        }
        y = caption(ctx, "Shape & motion", x, y);
        if ((u & CosmeticDef.P_SIZE) != 0) y = slider(ctx, mx, my, x, y, w, "Size", 0.3f, 2.5f, () -> p.size, v -> p.size = v, "x");
        if ((u & CosmeticDef.P_SPEED) != 0) y = slider(ctx, mx, my, x, y, w, "Speed", 0, 3, () -> p.speed, v -> p.speed = v, "x");
        if ((u & CosmeticDef.P_INT) != 0) y = slider(ctx, mx, my, x, y, w, "Intensity", 0.2f, 2, () -> p.intensity, v -> p.intensity = v, "x");
        if ((u & CosmeticDef.P_OPACITY) != 0) y = slider(ctx, mx, my, x, y, w, "Opacity", 0.1f, 1, () -> p.opacity, v -> p.opacity = v, "%");
        if ((u & CosmeticDef.P_DIST) != 0) y = slider(ctx, mx, my, x, y, w, "Distance / radius", 0.5f, 2, () -> p.distance, v -> p.distance = v, "x");
        if ((u & CosmeticDef.P_RATE) != 0) y = slider(ctx, mx, my, x, y, w, "Frequency", 0, 3, () -> p.rate, v -> p.rate = v, "x");
        if ((u & CosmeticDef.P_OFFSET) != 0) {
            y = slider(ctx, mx, my, x, y, w, "Offset X (side)", -1, 1, () -> p.ox, v -> p.ox = v, "+");
            y = slider(ctx, mx, my, x, y, w, "Offset Y (height)", -1, 1, () -> p.oy, v -> p.oy = v, "+");
            y = slider(ctx, mx, my, x, y, w, "Offset Z (front/back)", -1, 1, () -> p.oz, v -> p.oz = v, "+");
        }
        if ((u & CosmeticDef.P_ROT) != 0) {
            Render2D.text(ctx, "Rotation", x, y + 2, Theme.TEXT_DIM, false);
            y = chips(ctx, mx, my, x, y + 12, w, CosParams.ROTATIONS, Arrays.asList(CosParams.ROTATIONS).indexOf(p.rotation), k -> p.rotation = CosParams.ROTATIONS[k]);
        }
        if ((u & CosmeticDef.P_GLOW) != 0) y = toggleRow(ctx, mx, my, x, y, w, "Glow (additive light)", "Bright glowing blend; off = solid colours", p.glow, () -> { p.glow = !p.glow; m().save(); });
        if (d.parts.length > 0) {
            y = caption(ctx, "Parts", x, y);
            for (int i = 0; i < d.parts.length; i++) {
                final int k = i;
                y = toggleRow(ctx, mx, my, x, y, w, d.parts[i], "Show or hide this part", p.part(i), () -> { p.togglePart(k); m().save(); });
            }
        }
        y = toggleRow(ctx, mx, my, x, y, w, "Visible", "Hide without removing it from your look", e.visible, () -> { e.visible = !e.visible; m().save(); });
        return y + 4;
    }

    // ================================================================== kits & sets
    private void kits(DrawContext ctx, int mx, int my, int x, int y, int w, int h) {
        CosmeticsModule m = m();
        int sy = beginScroll(ctx, "kits", x - 2, y, w + 4, h);
        sy = caption(ctx, "Ready-made kits", x, sy);
        int cols = Math.max(2, (w + 4) / 104), cw = (w - 6 - (cols - 1) * 4) / cols, thumbH = 64, ch = thumbH + 38;
        List<Catalog.Kit> ks = Catalog.KITS;
        for (int i = 0; i < ks.size(); i++) {
            Catalog.Kit k = ks.get(i);
            int cx = x + (i % cols) * (cw + 4), cy = sy + (i / cols) * (ch + 4);
            if (!rowVisible(cy, ch)) continue;
            boolean hov = hover(mx, my, cx, cy, cw, ch);
            Render2D.roundRect(ctx, cx, cy, cw, ch, 5, hov ? Theme.SURFACE_3 : Theme.SURFACE_2);
            if (k.krivetka()) Render2D.roundOutline(ctx, cx, cy, cw, ch, 5, 1, ColorUtil.withAlpha(0xFFFF5A3C, 160));
            GuiCanvas c = thumbs.computeIfAbsent("kit:" + k.id(), q -> new GuiCanvas());
            List<Loadout.Entry> es = thumbEntries.computeIfAbsent("kit:" + k.id(), q -> Catalog.loadout(k).entries);
            float scale = thumbH / 2.6f;
            c.lite = true;
            c.setup(cx + cw / 2f, cy + 1 + thumbH / 2f, scale, 0.6f, 0.15f, new Vec3d(0, 1.1, 0));
            ctx.enableScissor(cx + 1, cy + 1, cx + cw - 1, cy + thumbH);
            try { c.render(ctx, es, null, scale, cx + 1, cy + 1, cx + cw - 1, cy + thumbH); } finally { ctx.disableScissor(); }
            Render2D.text(ctx, Render2D.ellipsis(k.name(), cw - 6), cx + 4, cy + thumbH + 3, k.krivetka() ? 0xFFFF7A4A : Theme.TEXT, false);
            Render2D.text(ctx, Render2D.ellipsis(k.items().length + " items", cw - 6), cx + 4, cy + thumbH + 12, Theme.TEXT_FAINT, false);
            int bw = (cw - 10) / 2;
            button(ctx, mx, my, cx + 3, cy + ch - 17, bw, 14, "Apply", 0, () -> { m.applyKit(k, false); Notifications.success("Cosmetics", "Kit \"" + k.name() + "\" applied"); });
            button(ctx, mx, my, cx + 7 + bw, cy + ch - 17, cw - 10 - bw, 14, "+ Add", 1, () -> { m.applyKit(k, true); Notifications.success("Cosmetics", "Kit \"" + k.name() + "\" added to your look"); });
            if (hov) { previewOverride = es; hint = k.desc() + " - Apply replaces your look, + Add merges it"; }
        }
        sy += ((ks.size() + cols - 1) / cols) * (ch + 4) + 4;
        sy = caption(ctx, "My sets", x, sy);
        field(ctx, mx, my, "newset", x, sy, w - 100, 16, newSet, "Set name", true, v -> newSet = v);
        button(ctx, mx, my, x + w - 96, sy, 96, 16, "Save current look", 0, this::saveSet);
        sy += 22;
        Map<String, Loadout> user = CosmeticsModule.combos();
        if (user.isEmpty()) { Render2D.text(ctx, "No saved sets yet.", x, sy + 2, Theme.TEXT_FAINT, false); sy += 14; }
        for (var e : user.entrySet()) {
            if (rowVisible(sy, 20)) {
                boolean hov = hover(mx, my, x, sy, w, 18);
                Render2D.roundRect(ctx, x, sy, w, 18, 4, hov ? Theme.SURFACE_3 : Theme.SURFACE_2);
                Render2D.text(ctx, Render2D.ellipsis(e.getKey() + "  \u2022 " + e.getValue().size() + " items", w - 150), x + 6, sy + 5, Theme.TEXT, false);
                button(ctx, mx, my, x + w - 140, sy + 1, 50, 16, "Apply", 0, () -> { m.setLoadout(e.getValue(), false); Notifications.success("Cosmetics", "Set \"" + e.getKey() + "\" applied"); });
                button(ctx, mx, my, x + w - 86, sy + 1, 54, 16, "+ Add", 1, () -> m.setLoadout(e.getValue(), true));
                button(ctx, mx, my, x + w - 28, sy + 1, 24, 16, "\u2716", 2, () -> confirm("Delete set?", e.getKey(), "Delete", () -> CosmeticsModule.deleteCombo(e.getKey())));
                if (hov) previewOverride = e.getValue().entries;
            }
            sy += 20;
        }
        endScroll(ctx, sy);
    }

    // ================================================================== settings
    private void settings(DrawContext ctx, int mx, int my, int x, int y, int w, int h) {
        CosmeticsModule m = m();
        int sy = beginScroll(ctx, "cset", x - 2, y, w + 4, h);
        for (Setting<?> st : m.settings()) {
            if (!st.isVisible()) continue;
            sy = settingRow(ctx, mx, my, m, st, x, sy, w);
        }
        sy += 4;
        sy = caption(ctx, "Performance", x, sy);
        sy = paragraph(ctx, m.stats() + " \u2022 " + m.wearerCount() + " wearers", x, sy, w, Theme.TEXT_DIM) + 4;
        sy = caption(ctx, "Who can see this?", x, sy);
        sy = paragraph(ctx, "Everything here is drawn by KRIVETKA on your screen only. Other players see your cosmetics only if they also run a compatible "
                + "cosmetics component - KRIVETKA 2.1 has no cosmetics server, so on normal servers nobody else sees them. "
                + "\"Mirror mine\" just draws your look on other players locally. Cosmetics never change hitboxes, movement or combat.", x, sy, w, Theme.TEXT_FAINT);
        endScroll(ctx, sy + 4);
    }

    // ================================================================== preview
    private List<Loadout.Entry> previewEntries() {
        if (previewOverride != null) return previewOverride;
        CosmeticsModule m = m();
        List<Loadout.Entry> out = new ArrayList<>();
        CosmeticDef sel = tab == 0 ? Catalog.get(selected) : null;
        Loadout l = m.loadout();
        if (sel != null && !l.has(sel.id)) {
            if (tryEntry == null || tryEntry.def != sel) tryEntry = new Loadout.Entry(sel, m.paramsFor(sel));
            for (Loadout.Entry e : l.entries) {
                if (!e.visible) continue;
                if (sel.slot != null && sel.slot.equals(e.def.slot)) continue;
                out.add(e);
            }
            out.add(tryEntry);
        } else for (Loadout.Entry e : l.entries) if (e.visible) out.add(e);
        return out;
    }

    private void drawPreview(DrawContext ctx, int mx, int my) {
        int x = pvx, y = pvy, w = pvw, h = pvh;
        Render2D.roundRect(ctx, x, y, w, h, 6, 0xFF14141B);
        ctx.fillGradient(x + 1, y + h / 2, x + w - 1, y + h - 1, 0x00000000, ColorUtil.withAlpha(Theme.accent(), 26));
        List<Loadout.Entry> es = previewEntries();
        // cape preview for the real player model
        String cape = "none";
        for (Loadout.Entry e : es) if (e.def.cape != null) { cape = e.def.id.substring(5); break; }
        CosmeticsModule.previewCape = cape;
        float scale = h / 3.0f * zoom;
        float focusY = 1.1f;
        CosmeticDef sel = tab == 0 ? Catalog.get(selected) : null;
        if (zoom > 1.3f && sel != null) focusY = Math.min(1.6f, Math.max(0.5f, sel.focusY));
        preview.setup(x + w / 2f, y + h / 2f + 4, scale, yaw, tilt, new Vec3d(0, focusY, 0));
        preview.demoMove = walk; preview.demoSwing = swing;
        EntityRenderState st = playerState();
        ctx.enableScissor(x + 1, y + 1, x + w - 1, y + h - 1);
        try { preview.render(ctx, es, st, scale, x + 1, y + 1, x + w - 1, y + h - 1); }
        finally { ctx.disableScissor(); }
        if (hover(mx, my, x, y, w, h)) hint = "Drag to rotate \u2022 scroll to zoom \u2022 " + es.size() + " effects \u2022 " + preview.lastQuads + " quads";
        Render2D.text(ctx, "\u21BB", x + 4, y + 4, rotating ? Theme.accent() : Theme.TEXT_FAINT, false);
    }

    private EntityRenderState playerState() {
        ClientPlayerEntity p = client.player;
        if (p == null) return null;
        try {
            EntityRenderer<? super ClientPlayerEntity, ?> r = client.getEntityRenderDispatcher().getRenderer(p);
            EntityRenderState st = r.getAndUpdateRenderState(p, 1f);
            st.light = 15728880;
            st.shadowPieces.clear();
            st.outlineColor = 0;
            if (st instanceof LivingEntityRenderState ls) {
                ls.bodyYaw = 180; ls.relativeHeadYaw = 0; ls.pitch = 0;
                ls.width /= ls.baseScale; ls.height /= ls.baseScale; ls.baseScale = 1;
            }
            return st;
        } catch (Throwable t) { return null; }
    }

    private void previewControls(DrawContext ctx, int mx, int my, int x, int y, int w) {
        int bw = (w - 8) / 3;
        chip(ctx, mx, my, x, y, bw, 15, "Walk", walk, () -> walk = !walk);
        chip(ctx, mx, my, x + bw + 4, y, bw, 15, "Swing", swing, () -> swing = !swing);
        button(ctx, mx, my, x + 2 * bw + 8, y, w - 2 * bw - 8, 15, "Front", 1, () -> { yaw = yaw == 0.5f ? (float) Math.PI + 0.5f : 0.5f; tilt = 0.1f; zoom = 1; });
    }

    @Override protected boolean onEmptyClick(double mx, double my, int button) {
        if (button == 0 && Render2D.hovered(mx, my, pvx, pvy, pvw, pvh)) { rotating = true; return true; }
        return false;
    }

    @Override public boolean mouseDragged(Click click, double dx, double dy) {
        if (rotating) {
            yaw += (float) dx * 0.025f;
            tilt = Math.max(-0.6f, Math.min(0.8f, tilt + (float) dy * 0.012f));
            return true;
        }
        return super.mouseDragged(click, dx, dy);
    }

    @Override public boolean mouseReleased(Click click) {
        if (rotating) { rotating = false; return true; }
        return super.mouseReleased(click);
    }

    @Override public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (Render2D.hovered(mx, my, pvx, pvy, pvw, pvh)) { zoom = Math.max(0.6f, Math.min(2.6f, zoom + (float) v * 0.15f)); return true; }
        return super.mouseScrolled(mx, my, h, v);
    }

    // ---- test hooks
    public static void testState(int t, String f, String q, String sel) { tab = t; filter = f; query = q; selected = sel; }
    public static void testView(float y, float z) { yaw = y; zoom = z; }
    public int previewQuads() { return preview.lastQuads; }
    public int thumbCount() { return thumbs.size(); }
}
