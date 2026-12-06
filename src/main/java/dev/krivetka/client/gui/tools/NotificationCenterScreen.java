package dev.krivetka.client.gui.tools;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.gui.kit.KitScreen;
import dev.krivetka.client.notification.Notifications;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import java.text.SimpleDateFormat;
import java.util.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

/** History of all notifications with category filters and clearing. */
public final class NotificationCenterScreen extends KitScreen {
    private static String filter = "All";
    private String query = "";
    private static final SimpleDateFormat TIME = new SimpleDateFormat("HH:mm:ss");

    public NotificationCenterScreen(Screen parent) { super("Notification Center", parent); prefW = 440; prefH = 300; }

    public static void open() { MinecraftClient mc = MinecraftClient.getInstance(); mc.send(() -> mc.setScreen(new NotificationCenterScreen(mc.currentScreen))); }

    @Override protected void init() { super.init(); Notifications.unread = 0; }

    @Override protected void content(DrawContext ctx, int mx, int my, float delta) {
        List<Notifications.Entry> all = Notifications.history();
        subtitle = all.size() + " in history";
        LinkedHashSet<String> cats = new LinkedHashSet<>();
        cats.add("All");
        for (Notifications.Entry e : all) cats.add(e.category());
        int x = px + 10, y = py + 34;
        for (String c : cats) {
            int n = 0;
            for (Notifications.Entry e : all) if (c.equals("All") || e.category().equals(c)) n++;
            String l = c + " " + n;
            int bw = buttonW(l);
            if (x + bw > px + pw - 150) break;
            chip(ctx, mx, my, x, y, bw, 16, l, filter.equals(c), () -> { filter = c; resetScroll("nc"); });
            x += bw + 3;
        }
        field(ctx, mx, my, "q", px + pw - 144, y, 80, 16, query, "Search", true, v -> query = v);
        button(ctx, mx, my, px + pw - 60, y, 50, 16, "Clear", 2, () -> confirm("Clear history?", "All notifications will be removed from the center.", "Clear", Notifications::clearHistory));
        int top = y + 22, h = py + ph - 16 - top;
        int cy = beginScroll(ctx, "nc", px + 8, top, pw - 16, h);
        int shown = 0;
        String q = query.toLowerCase(Locale.ROOT);
        for (int i = all.size() - 1; i >= 0; i--) {
            Notifications.Entry e = all.get(i);
            if (!filter.equals("All") && !e.category().equals(filter)) continue;
            if (!q.isEmpty() && !(e.title() + " " + e.body()).toLowerCase(Locale.ROOT).contains(q)) continue;
            shown++;
            int rh = 26;
            if (rowVisible(cy, rh)) {
                int col = switch (e.kind()) { case SUCCESS -> Theme.SUCCESS; case WARNING -> Theme.WARNING; case ERROR -> Theme.DANGER; default -> Theme.accent(); };
                Render2D.roundRect(ctx, px + 10, cy, pw - 22, rh - 3, 5, Theme.SURFACE_2);
                Render2D.roundRect(ctx, px + 10, cy + 5, 2, rh - 13, 1, col);
                String time = TIME.format(new Date(e.time()));
                Render2D.text(ctx, Render2D.ellipsis(e.title(), pw - 140), px + 18, cy + 3, Theme.TEXT, false);
                Render2D.text(ctx, Render2D.ellipsis(e.body(), pw - 60), px + 18, cy + 13, Theme.TEXT_DIM, false);
                String meta = e.category() + "  " + time;
                Render2D.text(ctx, meta, px + pw - 18 - Render2D.width(meta), cy + 3, ColorUtil.withAlpha(Theme.TEXT_FAINT, 255), false);
            }
            cy += rh;
        }
        if (shown == 0) { Render2D.centeredText(ctx, all.isEmpty() ? "No notifications yet" : "Nothing matches the filter", px + pw / 2, cy + 20, Theme.TEXT_FAINT, false); cy += 40; }
        endScroll(ctx, cy);
    }
}
