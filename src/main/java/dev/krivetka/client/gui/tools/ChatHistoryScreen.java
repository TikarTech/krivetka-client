package dev.krivetka.client.gui.tools;

import com.google.gson.JsonObject;
import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.gui.kit.KitScreen;
import dev.krivetka.client.module.chat.ChatModule;
import dev.krivetka.client.util.Render2D;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

/** Searchable saved chat history (Chat 2.0). */
public final class ChatHistoryScreen extends KitScreen {
    private static final String[] CATS = {"All", "Chat", "Mentions", "System"};
    private static int cat;
    private static String query = "";
    private static boolean thisServer;
    private List<JsonObject> cache;
    private long cacheAt;

    public ChatHistoryScreen(Screen parent) { super("Chat History", parent); prefW = 520; prefH = 320; }

    private static String server() {
        var mc = net.minecraft.client.MinecraftClient.getInstance();
        return mc.getCurrentServerEntry() != null ? mc.getCurrentServerEntry().address : mc.isInSingleplayer() ? "singleplayer" : "";
    }

    @Override protected void content(DrawContext ctx, int mx, int my, float delta) {
        ChatModule chat = ChatModule.INSTANCE;
        if (chat == null) return;
        if (cache == null || System.currentTimeMillis() - cacheAt > 1000) { cache = chat.history(); cacheAt = System.currentTimeMillis(); }
        int x = px + 10, y = py + 32;
        field(ctx, mx, my, "q", x, y, pw - 86, 16, query, "Search...", true, v -> query = v);
        button(ctx, mx, my, px + pw - 64, y, 54, 16, "Clear", 2, () -> confirm("Clear chat history?", "All saved messages will be deleted.", "Clear", () -> { chat.clearHistory(); cache = null; }));
        y += 20;
        int cx = x;
        int cw = Math.max(40, Math.min(58, (pw - 20 - 84) / CATS.length - 4));
        for (int i = 0; i < CATS.length; i++) { final int k = i; chip(ctx, mx, my, cx, y, cw, 16, CATS[i], cat == i, () -> cat = k); cx += cw + 4; }
        chip(ctx, mx, my, cx, y, 80, 16, thisServer ? "This server" : "All servers", thisServer, () -> thisServer = !thisServer);
        String q = query.toLowerCase(Locale.ROOT).trim();
        String srv = server();
        List<JsonObject> list = new ArrayList<>();
        for (int i = cache.size() - 1; i >= 0; i--) {
            JsonObject e = cache.get(i);
            String m = e.has("m") ? e.get("m").getAsString() : "";
            String c = e.has("c") ? e.get("c").getAsString() : "System";
            String s = e.has("s") ? e.get("s").getAsString() : "";
            if (cat > 0 && !c.equals(CATS[cat])) continue;
            if (thisServer && !s.equals(srv)) continue;
            if (!q.isEmpty() && !m.toLowerCase(Locale.ROOT).contains(q)) continue;
            list.add(e);
        }
        Render2D.text(ctx, list.size() + " / " + cache.size() + " messages" + (chat.isEnabled() ? "" : "  \u2022  Chat 2.0 is off: nothing new is saved"), x, y + 22, Theme.TEXT_FAINT, false);
        int top = y + 36;
        int ry = beginScroll(ctx, "hist", px + 8, top, pw - 16, py + ph - 12 - top);
        if (list.isEmpty()) { Render2D.text(ctx, cache.isEmpty() ? "History is empty. Messages appear here when Chat 2.0 \u2192 Save history is on." : "Nothing matches the filter.", px + 14, ry + 4, Theme.TEXT_FAINT, false); ry += 18; }
        SimpleDateFormat fmt = new SimpleDateFormat("dd.MM HH:mm", Locale.ROOT);
        int shown = 0;
        for (JsonObject e : list) {
            if (++shown > 600) break;
            String m = e.has("m") ? e.get("m").getAsString() : "";
            String c = e.has("c") ? e.get("c").getAsString() : "System";
            long t = e.has("t") ? e.get("t").getAsLong() : 0;
            List<String> lines = wrap(m, pw - 140);
            int rh = 6 + lines.size() * 10;
            if (rowVisible(ry, rh)) {
                Render2D.roundRect(ctx, px + 10, ry, pw - 22, rh - 1, 4, Theme.SURFACE_2);
                Render2D.text(ctx, fmt.format(new Date(t)), px + 14, ry + 3, Theme.TEXT_FAINT, false);
                int col = c.equals("Mentions") ? Theme.WARNING : c.equals("Chat") ? Theme.accent() : Theme.TEXT_DIM;
                Render2D.text(ctx, c, px + 80, ry + 3, col, false);
                int ly = ry + 3;
                for (String l : lines) { Render2D.text(ctx, l, px + 126, ly, Theme.TEXT, false); ly += 10; }
            }
            ry += rh + 2;
        }
        endScroll(ctx, ry);
    }
}
