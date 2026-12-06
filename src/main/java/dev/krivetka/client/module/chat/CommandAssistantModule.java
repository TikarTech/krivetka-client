package dev.krivetka.client.module.chat;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.krivetka.client.config.DataStore;
import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.mixin.ChatScreenAccessor;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import java.util.*;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;

/** Command Assistant: aliases, frequently used / favourite commands panel in chat, per-server history. */
public final class CommandAssistantModule extends Module {
    public static CommandAssistantModule INSTANCE;
    public final TextSetting aliases = text("aliases", "Aliases", "alias=command pairs separated by ';', e.g. h=home;s=spawn;gm=gamemode creative", "h=home;s=spawn", 1000);
    public final BoolSetting panel = bool("panel", "Suggestions panel", "Show favourite and frequent commands while typing /", true);
    public final NumberSetting rows = num("rows", "Panel rows", "", 6, 3, 12, 1).visibleWhen(panel::on);
    private final Map<String, Integer> freq = new LinkedHashMap<>();
    private final List<String> favs = new ArrayList<>();
    private boolean loaded;
    private final List<int[]> rowsHit = new ArrayList<>();
    private final List<String> shown = new ArrayList<>();

    public CommandAssistantModule() {
        super("command_assistant", "Command Assistant", "Command aliases, favourites and a quick history panel", Category.UTILITY, false);
        INSTANCE = this;
        ClientSendMessageEvents.MODIFY_COMMAND.register(cmd -> isEnabled() ? expand(cmd) : cmd);
        ClientSendMessageEvents.COMMAND.register(cmd -> { if (isEnabled()) remember(cmd); });
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (!(screen instanceof ChatScreen cs)) return;
            ScreenEvents.afterRender(screen).register((s, ctx, mx, my, d) -> { if (isEnabled() && panel.on()) render(cs, ctx, mx, my); });
            ScreenMouseEvents.allowMouseClick(screen).register((s, click) -> !(isEnabled() && panel.on() && click(cs, click.x(), click.y(), click.button())));
        });
    }

    private Map<String, String> aliasMap() {
        Map<String, String> m = new LinkedHashMap<>();
        for (String p : aliases.get().split(";")) {
            int i = p.indexOf('=');
            if (i > 0) m.put(p.substring(0, i).trim().toLowerCase(Locale.ROOT).replaceFirst("^/", ""), p.substring(i + 1).trim().replaceFirst("^/", ""));
        }
        return m;
    }

    public String expand(String cmd) {
        String head = cmd.split(" ", 2)[0].toLowerCase(Locale.ROOT);
        String rest = cmd.contains(" ") ? cmd.substring(cmd.indexOf(' ')) : "";
        String to = aliasMap().get(head);
        return to == null ? cmd : to + rest;
    }

    private void load() {
        if (loaded) return;
        loaded = true;
        JsonObject o = DataStore.read("commands");
        if (o.has("freq")) for (var e : o.getAsJsonObject("freq").entrySet()) freq.put(e.getKey(), e.getValue().getAsInt());
        if (o.has("favs")) for (var e : o.getAsJsonArray("favs")) favs.add(e.getAsString());
    }
    private void save() {
        JsonObject o = new JsonObject(), f = new JsonObject();
        freq.forEach(f::addProperty);
        JsonArray a = new JsonArray(); favs.forEach(a::add);
        o.add("freq", f); o.add("favs", a);
        DataStore.write("commands", o);
    }
    private void remember(String cmd) {
        load();
        freq.merge(cmd.trim(), 1, Integer::sum);
        if (freq.size() > 300) { String least = Collections.min(freq.entrySet(), Map.Entry.comparingByValue()).getKey(); freq.remove(least); }
        save();
    }
    public void toggleFav(String cmd) { load(); if (!favs.remove(cmd)) favs.add(0, cmd); save(); }
    public List<String> favourites() { load(); return favs; }

    private List<String> suggestions(String typed) {
        load();
        String q = typed.startsWith("/") ? typed.substring(1).toLowerCase(Locale.ROOT) : typed.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String f : favs) if (f.toLowerCase(Locale.ROOT).startsWith(q)) out.add(f);
        freq.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).map(Map.Entry::getKey)
                .filter(c -> c.toLowerCase(Locale.ROOT).startsWith(q) && !out.contains(c)).forEach(out::add);
        for (var e : aliasMap().entrySet()) if (e.getKey().startsWith(q) && out.stream().noneMatch(s -> s.equals(e.getKey()))) out.add(e.getKey() + "  \u2192 /" + e.getValue());
        return out.size() > rows.i() ? out.subList(0, rows.i()) : out;
    }

    private int panelX(ChatScreen cs) { return cs.width - 182; }

    private void render(ChatScreen cs, DrawContext ctx, int mx, int my) {
        String typed = ((ChatScreenAccessor) cs).krivetka$field().getText();
        rowsHit.clear(); shown.clear();
        if (!typed.startsWith("/")) return;
        List<String> sug = suggestions(typed);
        if (sug.isEmpty()) return;
        int x = panelX(cs), h = sug.size() * 12 + 16, y = cs.height - 18 - h;
        Render2D.roundRect(ctx, x, y, 178, h, 5, 0xD0101018);
        Render2D.text(ctx, "Commands  (click = insert, \u2605 = favourite)", x + 5, y + 3, Theme.TEXT_FAINT, false);
        for (int i = 0; i < sug.size(); i++) {
            String c = sug.get(i);
            int ry = y + 14 + i * 12;
            boolean hov = mx >= x && mx < x + 178 && my >= ry && my < ry + 12;
            if (hov) Render2D.roundRect(ctx, x + 2, ry, 174, 12, 3, ColorUtil.withAlpha(Theme.accent(), 60));
            boolean fav = favs.contains(c);
            Render2D.text(ctx, fav ? "\u2605" : "\u2606", x + 5, ry + 2, fav ? 0xFFFFD34D : Theme.TEXT_FAINT, false);
            Render2D.text(ctx, Render2D.ellipsis("/" + c, 150), x + 16, ry + 2, 0xFFFFFFFF, false);
            rowsHit.add(new int[]{x, ry, 178, 12});
            shown.add(c);
        }
    }

    private boolean click(ChatScreen cs, double mx, double my, int button) {
        for (int i = 0; i < rowsHit.size(); i++) {
            int[] r = rowsHit.get(i);
            if (mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3]) {
                String c = shown.get(i);
                if (c.contains("  \u2192 /")) c = c.substring(0, c.indexOf("  \u2192 /"));
                if (mx < r[0] + 14) toggleFav(c);
                else { var f = ((ChatScreenAccessor) cs).krivetka$field(); f.setText("/" + c); f.setCursorToEnd(false); }
                return true;
            }
        }
        return false;
    }
}
