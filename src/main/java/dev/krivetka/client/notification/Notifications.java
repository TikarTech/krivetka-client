package dev.krivetka.client.notification;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.module.ui.NotificationsModule;
import dev.krivetka.client.util.Anim;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;

public final class Notifications {
    public enum Kind { INFO, SUCCESS, WARNING, ERROR }

    private static final class Toast {
        final String title, body; final Kind kind; final long created = System.currentTimeMillis();
        final Anim slide = new Anim(0); boolean leaving;
        Toast(String t, String b, Kind k) { title = t; body = b; kind = k; }
    }

    private static final List<Toast> TOASTS = new ArrayList<>();
    private Notifications() {}

    /** Notification Center history entry. */
    public record Entry(String title, String body, Kind kind, String category, long time) {}
    private static final List<Entry> HISTORY = new ArrayList<>();
    public static int unread;

    public static synchronized List<Entry> history() { return new ArrayList<>(HISTORY); }
    public static synchronized void clearHistory() { HISTORY.clear(); unread = 0; }

    public static void push(String title, String body, Kind kind) { push(title, body, kind, "Client"); }

    /** category: Modules, Configs, Durability, Game, Client ... (Notification Center filter). */
    public static synchronized void push(String title, String body, Kind kind, String category) {
        NotificationsModule m = NotificationsModule.INSTANCE;
        HISTORY.add(new Entry(title, body == null ? "" : body, kind, category, System.currentTimeMillis()));
        int cap = m == null ? 100 : m.historySize.i();
        while (HISTORY.size() > cap) HISTORY.remove(0);
        unread++;
        if (m != null && !m.isEnabled() && kind != Kind.ERROR) return;
        if (m != null && !m.allows(category)) return;
        int max = m == null ? 5 : m.maxVisible.i();
        while (TOASTS.size() >= max) TOASTS.remove(0);
        TOASTS.add(new Toast(title, body == null ? "" : body, kind));
        dev.krivetka.client.sound.Sounds.notify(kind == Kind.WARNING || kind == Kind.ERROR);
    }
    public static void info(String t, String b) { push(t, b, Kind.INFO); }
    public static void success(String t, String b) { push(t, b, Kind.SUCCESS); }
    public static void warn(String t, String b) { push(t, b, Kind.WARNING); }
    public static void error(String t, String b) { push(t, b, Kind.ERROR); }

    public static void module(Module m) {
        if (NotificationsModule.INSTANCE != null && !NotificationsModule.INSTANCE.toggles.on()) return;
        push(m.name(), m.isEnabled() ? "Enabled" : "Disabled", m.isEnabled() ? Kind.SUCCESS : Kind.INFO, "Modules");
    }

    /** Last rendered bounds (for tests/overlap checks): x, y, w, h. */
    public static int lastX = -1, lastY = -1, lastW, lastH;

    public static synchronized void render(DrawContext ctx, int sw, int sh) {
        if (dev.krivetka.client.ClientControl.destructed()) return;
        if (TOASTS.isEmpty()) { lastW = 0; lastH = 0; return; }
        long now = System.currentTimeMillis();
        NotificationsModule m = NotificationsModule.INSTANCE;
        long life = m == null ? 2500 : (long) (m.duration.get() * 1000);
        String pos = m == null ? "Auto" : m.position.get();
        if (pos.equals("Auto")) pos = autoCorner(sw, sh);
        boolean bottom = pos.startsWith("Bottom");
        boolean left = pos.endsWith("Left");
        int y = bottom ? sh - (net.minecraft.client.MinecraftClient.getInstance().currentScreen != null ? 2 : 6) : 6;
        if (m != null && m.position.is("Auto") && net.minecraft.client.MinecraftClient.getInstance().currentScreen instanceof dev.krivetka.client.gui.KrivetkaScreen ks && ks.notificationTop() >= 0) {
            bottom = false; left = false; y = ks.notificationTop();
        }
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, maxX = 0, maxY = 0;
        for (int i = TOASTS.size() - 1; i >= 0; i--) {
            Toast t = TOASTS.get(i);
            if (now - t.created > life) t.leaving = true;
            float p = t.slide.update(t.leaving ? 0 : 1, m == null ? 14 : 6 + 10 * m.animSpeed.f());
            if (t.leaving && p <= 0.01f) { TOASTS.remove(i); continue; }
            // Inside menus notifications are compact single lines in the bottom margin so they never cover panels/buttons.
            boolean compact = net.minecraft.client.MinecraftClient.getInstance().currentScreen != null;
            int bw = compact ? Render2D.width(t.title) + (t.body.isEmpty() ? 0 : Render2D.width(t.body) + 6) + 18
                    : Math.max(Render2D.width(t.title), Render2D.width(t.body)) + 22;
            int bh = compact ? 13 : t.body.isEmpty() ? 18 : 28;
            int margin = compact ? 2 : 6;
            String anim = m == null ? "Slide" : m.animation.get();
            float slideP = anim.equals("Slide") ? p : 1f;
            int x = left ? margin - Math.round((bw + margin) * (1 - slideP)) : sw - Math.round((bw + margin) * slideP);
            int ty = bottom ? y - bh : y;
            if (anim.equals("Drop")) ty += Math.round((bottom ? 1 : -1) * (1 - p) * (bh + 6));
            var mat = ctx.getMatrices();
            mat.pushMatrix();
            if (anim.equals("Scale")) { float sc = 0.6f + 0.4f * p; mat.translate(x + bw / 2f, ty + bh / 2f); mat.scale(sc, sc); mat.translate(-(x + bw / 2f), -(ty + bh / 2f)); }
            int rad = m == null ? 5 : Math.min(m.radius.i(), bh / 2);
            int bgc = m == null ? 0xF0141419 : ColorUtil.withAlpha(m.bgColor.rgb(), Math.round(m.opacity.f() * 2.55f));
            int c = switch (t.kind) { case SUCCESS -> Theme.SUCCESS; case WARNING -> 0xFFFFC24D; case ERROR -> Theme.DANGER; default -> m != null && m.customAccent.on() ? m.accentColor.argb() | 0xFF000000 : Theme.accent(); };
            if (Theme.shadows()) Render2D.shadow(ctx, x, ty, bw, bh, rad, 4, p);
            if (m != null && m.glowEdge.on() && Theme.glow()) Render2D.glow(ctx, x, ty, bw, bh, rad, 4, ColorUtil.withAlpha(c, Math.round(50 * p)));
            Render2D.roundRect(ctx, x, ty, bw, bh, compact ? Math.min(4, rad) : rad, ColorUtil.mulAlpha(bgc, p));
            Render2D.roundRect(ctx, x + 4, ty + (compact ? 3 : 5), 3, bh - (compact ? 6 : 10), 1, ColorUtil.mulAlpha(c, p));
            if (compact) {
                Render2D.text(ctx, t.title, x + 11, ty + 3, ColorUtil.mulAlpha(Theme.TEXT, Math.max(0.05f, p)), false);
                if (!t.body.isEmpty()) Render2D.text(ctx, t.body, x + 11 + Render2D.width(t.title) + 6, ty + 3, ColorUtil.mulAlpha(Theme.TEXT_DIM, Math.max(0.05f, p)), false);
            } else {
                Render2D.text(ctx, t.title, x + 12, ty + 5, ColorUtil.mulAlpha(Theme.TEXT, Math.max(0.05f, p)), false);
                if (!t.body.isEmpty()) Render2D.text(ctx, t.body, x + 12, ty + 16, ColorUtil.mulAlpha(Theme.TEXT_DIM, Math.max(0.05f, p)), false);
                float lifeLeft = 1f - Math.min(1f, (now - t.created) / (float) life);
                ctx.fill(x + 12, ty + bh - 2, x + 12 + Math.round((bw - 18) * lifeLeft), ty + bh - 1, ColorUtil.mulAlpha(c, 0.5f * p));
            }
            mat.popMatrix();
            minX = Math.min(minX, x); minY = Math.min(minY, ty); maxX = Math.max(maxX, x + bw); maxY = Math.max(maxY, ty + bh);
            int step = Math.round((bh + (compact ? 2 : 4)) * p);
            y += bottom ? -step : step;
        }
        if (maxX > 0) { lastX = minX; lastY = minY; lastW = maxX - minX; lastH = maxY - minY; }
    }

    /**
     * Auto placement: bottom-right in menus (top-right holds the Accounts/profile panels); in game the first corner
     * that is not covered by HUD elements, falling back to bottom-right.
     */
    private static String autoCorner(int sw, int sh) {
        var mc = net.minecraft.client.MinecraftClient.getInstance();
        if (mc.currentScreen != null || mc.world == null) return "Bottom Right";
        int w = 150, h = 70;
        if (!dev.krivetka.client.module.hud.HudModules.occupied(sw - w, sh - h - 6, w, h, sw, sh)) return "Bottom Right";
        int top = dev.krivetka.client.module.hud.HudModules.toastHeight();
        if (top == 0 && !dev.krivetka.client.module.hud.HudModules.occupied(sw - w, 0, w, h, sw, sh)) return "Top Right";
        return "Bottom Right";
    }

    public static synchronized int count() { return TOASTS.size(); }
}
