package dev.krivetka.client.module.hud;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.module.ModuleManager;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;

/**
 * Several HUD elements merged into one row, e.g. "FPS 144 | XYZ 10 64 -3".
 * The first visible member leads: its position, size and panel style are used for the whole group.
 */
public final class HudGroup {
    public final List<String> members = new ArrayList<>();
    public boolean separators = true;
    /** Separator style: Line, |, /, \u2022, Space or Custom. */
    public static final String[] SEP_STYLES = {"Line", "|", "/", "\u2022", "Space", "Custom"};
    public String sepStyle = "Line";
    public String customSep = "-";

    public String sepText() {
        if (!separators || sepStyle.equals("Space")) return null;
        return switch (sepStyle) { case "Line" -> null; case "Custom" -> customSep; default -> sepStyle; };
    }
    private int sepW() {
        if (!separators || sepStyle.equals("Space")) return GAP;
        String t = sepText();
        return t == null ? GAP * 2 + 1 : GAP * 2 + Render2D.width(t);
    }
    public void cycleSep() {
        int i = java.util.Arrays.asList(SEP_STYLES).indexOf(sepStyle);
        sepStyle = SEP_STYLES[(i + 1) % SEP_STYLES.length];
        separators = !sepStyle.equals("Space");
    }

    public HudGroup(List<String> ids) { members.addAll(ids); }

    /** Enabled member elements with content, in order. */
    public List<HudElement> visible(boolean preview) {
        List<HudElement> out = new ArrayList<>();
        for (String id : members) {
            Module m = ModuleManager.byId(id);
            if (m instanceof HudElement e && e.visible(preview)) out.add(e);
        }
        return out;
    }

    /** All existing member elements (enabled or not). */
    public List<HudElement> elements() {
        List<HudElement> out = new ArrayList<>();
        for (String id : members) if (ModuleManager.byId(id) instanceof HudElement e) out.add(e);
        return out;
    }

    public HudElement leader(boolean preview) {
        List<HudElement> v = visible(preview);
        return v.size() >= 2 ? v.get(0) : null;
    }

    public String title() {
        StringBuilder sb = new StringBuilder();
        for (HudElement e : elements()) { if (!sb.isEmpty()) sb.append(" | "); sb.append(e.name()); }
        return sb.toString();
    }

    private static final int GAP = 4;

    /** Lays out and draws the group at the leader's position. Returns false if it has fewer than 2 visible members. */
    boolean render(DrawContext ctx, int sw, int sh, boolean preview, int dx, int dy) {
        List<HudElement> v = visible(preview);
        if (v.size() < 2) return false;
        HudElement lead = v.get(0);
        // size from the members' last measured content
        int gw = 0, gh = 0;
        for (int i = 0; i < v.size(); i++) {
            HudElement e = v.get(i);
            gw += e.contentW() + (i > 0 ? sepW() : 0);
            gh = Math.max(gh, e.contentH());
        }
        lead.groupW = gw; lead.groupH = gh;
        int x = lead.screenX(sw) + dx, y = lead.screenY(sh) + dy;
        var m = ctx.getMatrices();
        m.pushMatrix();
        m.translate(x, y);
        m.scale(lead.eff(), lead.eff());
        long st = Render2D.pushStyle(lead.fontIndex(), lead.alpha.f() / 100f);
        try {
            lead.panel(ctx, 0, 0, gw, gh);
            int cx = 0;
            for (int i = 0; i < v.size(); i++) {
                HudElement e = v.get(i);
                if (i > 0) {
                    String st2 = sepText();
                    if (st2 != null) {
                        cx += GAP;
                        Render2D.text(ctx, st2, cx, (gh - 8) / 2, ColorUtil.withAlpha(Theme.accent(), 220), false);
                        cx += Render2D.width(st2) + GAP;
                    } else if (separators && !sepStyle.equals("Space")) {
                        cx += GAP;
                        Render2D.roundRect(ctx, cx, 4, 1, Math.max(2, gh - 8), 0, ColorUtil.withAlpha(Theme.accent(), 150));
                        cx += 1 + GAP;
                    } else cx += GAP;
                }
                m.pushMatrix();
                m.translate(cx, (gh - e.contentH()) / 2f);
                e.drawContent(ctx, preview);
                m.popMatrix();
                cx += e.contentW();
            }
        } finally {
            Render2D.restoreStyle(st);
            m.popMatrix();
        }
        return true;
    }

    public JsonObject toJson() {
        JsonObject o = new JsonObject();
        JsonArray a = new JsonArray();
        members.forEach(a::add);
        o.add("members", a);
        o.addProperty("separators", separators);
        o.addProperty("sep_style", sepStyle);
        o.addProperty("sep_custom", customSep);
        return o;
    }

    public static HudGroup fromJson(JsonElement e) {
        try {
            JsonObject o = e.getAsJsonObject();
            List<String> ids = new ArrayList<>();
            for (JsonElement m : o.getAsJsonArray("members")) {
                String id = m.getAsString();
                if (ModuleManager.byId(id) instanceof HudElement && !ids.contains(id)) ids.add(id);
            }
            if (ids.size() < 2) return null;
            HudGroup g = new HudGroup(ids);
            if (o.has("separators")) g.separators = o.get("separators").getAsBoolean();
            if (o.has("sep_style")) g.sepStyle = o.get("sep_style").getAsString(); else g.sepStyle = g.separators ? "Line" : "Space";
            if (o.has("sep_custom")) g.customSep = o.get("sep_custom").getAsString();
            return g;
        } catch (Exception ex) {
            return null;
        }
    }
}
