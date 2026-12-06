package dev.krivetka.client.module.ui;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.mixin.PlayerListHudAccessor;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.text.Text;
import net.minecraft.world.GameMode;

/** Tab 2.0: restyled player list with heads, ping in ms, game modes, search-friendly columns and a header. */
public final class TabModule extends Module {
    public static TabModule INSTANCE;
    public final BoolSetting heads = bool("heads", "Heads", "Player heads", true);
    public final ModeSetting ping = mode("ping", "Ping", "", "Numbers", "Numbers", "Bars", "Off");
    public final BoolSetting gamemode = bool("gamemode", "Game mode", "Show spectator / creative tags", true);
    public final BoolSetting highlightSelf = bool("highlight_self", "Highlight me", "Accent background on your own row", true);
    public final BoolSetting headerFooter = bool("header", "Server header / footer", "", true);
    public final BoolSetting count = bool("count", "Player count", "Show online count and your ping", true);
    public final NumberSetting rows = num("rows", "Rows per column", "", 20, 8, 40, 1);
    public final NumberSetting opacity = num("opacity", "Background opacity", "", 75, 20, 100, 5, "%");
    public final ModeSetting sort = mode("sort", "Sort", "", "Server", "Server", "Name", "Ping");

    public TabModule() { super("tab", "Tab 2.0", "Modern player list with heads and ping in milliseconds", Category.INTERFACE, false); INSTANCE = this; }
    public static boolean active() { return INSTANCE != null && INSTANCE.isEnabled(); }

    private static int pingColor(int ms) { return ms < 0 ? 0xFF8A8A9A : ms < 80 ? 0xFF5CE17A : ms < 150 ? 0xFFB6E35C : ms < 250 ? 0xFFFFC25C : 0xFFFF4D5E; }

    public void render(DrawContext ctx, int sw, Scoreboard sb, ScoreboardObjective obj, PlayerListHudAccessor hud) {
        MinecraftClient mc = MinecraftClient.getInstance();
        List<PlayerListEntry> list = new ArrayList<>(hud.krivetka$entries());
        if (sort.is("Name")) list.sort((a, b) -> a.getProfile().name().compareToIgnoreCase(b.getProfile().name()));
        else if (sort.is("Ping")) list.sort((a, b) -> Integer.compare(a.getLatency(), b.getLatency()));
        var plh = mc.inGameHud.getPlayerListHud();
        int perCol = rows.i();
        int cols = Math.max(1, (list.size() + perCol - 1) / perCol);
        int nameW = 0;
        for (PlayerListEntry e : list) nameW = Math.max(nameW, mc.textRenderer.getWidth(plh.getPlayerName(e)));
        int cellW = Math.min((sw - 40) / cols, (heads.on() ? 12 : 0) + nameW + (ping.is("Off") ? 0 : 34) + (gamemode.on() ? 14 : 0) + 10);
        int rowsShown = Math.min(perCol, list.size());
        int totalW = Math.max(160, cols * cellW + 8);
        var tr = mc.textRenderer;
        List<net.minecraft.text.OrderedText> header = new ArrayList<>(), footer = new ArrayList<>();
        if (headerFooter.on()) {
            Text h = hud.krivetka$header(), f = hud.krivetka$footer();
            if (h != null && !h.getString().isEmpty()) header.addAll(tr.wrapLines(h, sw - 30));
            if (f != null && !f.getString().isEmpty()) footer.addAll(tr.wrapLines(f, sw - 30));
        }
        for (var l : header) totalW = Math.max(totalW, tr.getWidth(l) + 16);
        for (var l : footer) totalW = Math.max(totalW, tr.getWidth(l) + 16);
        totalW = Math.min(totalW, sw - 10);
        int top = 10, x0 = sw / 2 - totalW / 2;
        int hh = header.size() * 10 + (header.isEmpty() ? 0 : 4);
        int ch = 18 + hh + rowsShown * 11 + (footer.isEmpty() ? 0 : footer.size() * 10 + 6) + (count.on() ? 2 : 0);
        Render2D.roundRect(ctx, x0, top, totalW, ch, Theme.radius(), ColorUtil.withAlpha(0x0E0E14, (int) (opacity.get() * 2.55)));
        Render2D.roundOutline(ctx, x0, top, totalW, ch, Theme.radius(), 1, ColorUtil.withAlpha(Theme.accent(), 90));
        int y = top + 5;
        for (var l : header) { ctx.drawCenteredTextWithShadow(tr, l, sw / 2, y, 0xFFFFFFFF); y += 10; }
        if (!header.isEmpty()) y += 4;
        if (count.on()) {
            String c = list.size() + " online";
            var me = mc.getNetworkHandler() == null || mc.player == null ? null : mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
            Render2D.text(ctx, c, x0 + 6, y, Theme.accent(), false);
            if (me != null) { String p = "Your ping: " + me.getLatency() + " ms"; Render2D.text(ctx, p, x0 + totalW - 6 - Render2D.width(p), y, pingColor(me.getLatency()), false); }
        }
        y += 12;
        for (int i = 0; i < list.size() && i < perCol * cols; i++) {
            PlayerListEntry e = list.get(i);
            int cx = x0 + 4 + (i / perCol) * cellW, cy = y + (i % perCol) * 11;
            boolean self = mc.player != null && e.getProfile().id().equals(mc.player.getUuid());
            Render2D.roundRect(ctx, cx, cy, cellW - 2, 10, 2, self && highlightSelf.on() ? ColorUtil.withAlpha(Theme.accent(), 70) : 0x20FFFFFF);
            int tx = cx + 2;
            if (heads.on()) { PlayerSkinDrawer.draw(ctx, e.getSkinTextures(), cx + 1, cy + 1, 8); tx += 10; }
            boolean spec = e.getGameMode() == GameMode.SPECTATOR;
            int avail = cellW - (tx - cx) - (ping.is("Off") ? 4 : 36) - (gamemode.on() ? 12 : 0);
            var nm = net.minecraft.util.Language.getInstance().reorder(tr.trimToWidth(plh.getPlayerName(e), Math.max(10, avail)));
            ctx.drawTextWithShadow(tr, nm, tx, cy + 1, spec ? 0xFF8A8A9A : 0xFFFFFFFF);
            if (gamemode.on() && (spec || e.getGameMode() == GameMode.CREATIVE)) {
                String g = spec ? "S" : "C";
                Render2D.text(ctx, g, cx + cellW - (ping.is("Off") ? 10 : 44), cy + 1, spec ? 0xFF8A8A9A : 0xFFFFC25C, false);
            }
            int lat = e.getLatency();
            if (ping.is("Numbers")) { String p = lat + "ms"; Render2D.text(ctx, p, cx + cellW - 4 - Render2D.width(p), cy + 1, pingColor(lat), false); }
            else if (ping.is("Bars")) {
                int bars = lat < 0 ? 0 : lat < 150 ? 5 : lat < 300 ? 4 : lat < 600 ? 3 : lat < 1000 ? 2 : 1;
                for (int b = 0; b < 5; b++) ctx.fill(cx + cellW - 16 + b * 2, cy + 8 - b - 1, cx + cellW - 15 + b * 2, cy + 8, b < bars ? pingColor(lat) : 0x40FFFFFF);
            }
        }
        y += rowsShown * 11 + 4;
        for (var l : footer) { ctx.drawCenteredTextWithShadow(tr, l, sw / 2, y, 0xFFFFFFFF); y += 10; }
    }
}
