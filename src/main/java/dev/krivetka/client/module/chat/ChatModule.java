package dev.krivetka.client.module.chat;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.krivetka.client.config.DataStore;
import dev.krivetka.client.events.GameEvents;
import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.mixin.ChatHudAccessor;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.sound.Sounds;
import dev.krivetka.client.util.Render2D;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;

/** Chat 2.0: tabs, filters, highlights, timestamps, anti-spam stacking and a saved history. */
public final class ChatModule extends Module {
    public static ChatModule INSTANCE;
    public static final String[] TABS = {"All", "Chat", "System", "Mentions", "Custom"};

    public final BoolSetting tabs = bool("tabs", "Tabs", "Tabs above the chat input: All / Chat / System / Mentions / Custom", true);
    public final TextSetting customTab = text("custom_tab", "Custom tab words", "Messages containing any of these words (comma separated) go to the Custom tab", "", 256).visibleWhen(tabs::on);
    public final BoolSetting timestamps = bool("timestamps", "Timestamps", "Time before each message", true);
    public final ModeSetting timeFormat = mode("time_format", "Time format", "", "HH:mm", "HH:mm", "HH:mm:ss", "hh:mm a").visibleWhen(timestamps::on);
    public final ColorSetting timeColor = color("time_color", "Timestamp colour", "", 0xFF8A8A9A).visibleWhen(timestamps::on);
    public final TextSetting hideWords = text("hide_words", "Hide messages with", "Comma separated words; matching messages are not shown", "", 512);
    public final BoolSetting hideJoins = bool("hide_joins", "Hide join/leave messages", "Hides 'joined the game' / 'left the game'", false);
    public final TextSetting highlightWords = text("highlight_words", "Highlight words", "Comma separated words to colour", "", 512);
    public final ColorSetting highlightColor = color("highlight_color", "Highlight colour", "", 0xFFFFD34D);
    public final BoolSetting mentions = bool("mentions", "Mention alerts", "Colour + sound when your name is mentioned", true);
    public final ColorSetting mentionColor = color("mention_color", "Mention colour", "", 0xFFFF7AB6).visibleWhen(mentions::on);
    public final BoolSetting stack = bool("stack", "Stack repeats", "Repeated identical messages are shown once with (x2), (x3)...", true);
    public final BoolSetting longHistory = bool("long_history", "Longer chat history", "Keep 1000 lines instead of 100 in the chat window", true);
    public final BoolSetting saveHistory = bool("save_history", "Save history", "Keep a searchable log of received messages and your sent messages across restarts", true);
    public final NumberSetting chatOpacity = num("opacity", "Text opacity", "Vanilla chat text opacity", 100, 10, 100, 1, "%");
    public final NumberSetting bgOpacity = num("bg_opacity", "Background opacity", "Vanilla chat background opacity", 50, 0, 100, 1, "%");
    public final NumberSetting chatScale = num("scale", "Chat scale", "Vanilla chat scale", 100, 30, 100, 1, "%");
    public final NumberSetting chatWidth = num("width", "Chat width", "Vanilla chat width", 320, 40, 320, 1, " px");

    public static int tab;
    private static final Map<Text, String> CATEGORY = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Set<Text> FROM_PLAYERS = Collections.newSetFromMap(Collections.synchronizedMap(new WeakHashMap<>()));
    private static final Pattern PLAIN_CHAT = Pattern.compile("^(?:\\[[^\\]]{1,24}\\] ?)*<([A-Za-z0-9_]{1,16})> (.*)$");
    private static final Pattern COLON_CHAT = Pattern.compile("^(?:\\[[^\\]]{1,24}\\] ?)*([A-Za-z0-9_]{3,16}) ?[:\u00BB>] (.*)$");
    private String lastPlain; private int repeat;
    private double[] applied = new double[4];

    public ChatModule() { super("chat", "Chat 2.0", "Chat tabs, filters, highlights, timestamps and history", Category.INTERFACE, true); INSTANCE = this; }

    public static boolean on() { return INSTANCE != null && INSTANCE.isEnabled(); }

    private static List<String> words(String csv) {
        List<String> out = new ArrayList<>();
        for (String s : csv.split(",")) { s = s.trim().toLowerCase(Locale.ROOT); if (!s.isEmpty()) out.add(s); }
        return out;
    }

    public static void registerEvents() {
        ClientReceiveMessageEvents.ALLOW_CHAT.register((msg, signed, sender, params, ts) -> {
            FROM_PLAYERS.add(msg);
            String body = signed != null ? signed.getContent().getString() : msg.getString();
            if (sender != null) GameEvents.chat(sender.id(), sender.name(), body);
            return !on() || !INSTANCE.hidden(msg.getString());
        });
        ClientReceiveMessageEvents.ALLOW_GAME.register((msg, overlay) -> {
            if (overlay) return true;
            String s = msg.getString();
            Matcher m = PLAIN_CHAT.matcher(s);
            if (m.matches()) {
                FROM_PLAYERS.add(msg);
                var mc = MinecraftClient.getInstance();
                var net = mc.getNetworkHandler();
                var e = net == null ? null : net.getPlayerListEntry(m.group(1));
                if (e != null) GameEvents.chat(e.getProfile().id(), m.group(1), m.group(2));
            }
            return !on() || !INSTANCE.hidden(s);
        });
        ClientSendMessageEvents.CHAT.register(msg -> { if (on() && INSTANCE.saveHistory.on()) INSTANCE.logSent(msg); });
        ClientSendMessageEvents.COMMAND.register(cmd -> { if (on() && INSTANCE.saveHistory.on()) INSTANCE.logSent("/" + cmd); });
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (!(screen instanceof ChatScreen)) return;
            ScreenEvents.afterRender(screen).register((s, ctx, mx, my, d) -> { if (on() && INSTANCE.tabs.on()) INSTANCE.renderTabs(ctx, s.width, s.height, mx, my); });
            ScreenMouseEvents.allowMouseClick(screen).register((s, click) -> !(on() && INSTANCE.tabs.on() && INSTANCE.clickTabs(click.x(), click.y(), s.width, s.height)));
            ScreenMouseEvents.allowMouseClick(screen).register((s, click) -> dev.krivetka.client.module.hud.DynamicIslandElement.INSTANCE == null || !dev.krivetka.client.module.hud.DynamicIslandElement.INSTANCE.click(click.x(), click.y(), s.width, s.height));
        });
    }

    boolean hidden(String s) {
        String l = s.toLowerCase(Locale.ROOT);
        for (String w : words(hideWords.get())) if (l.contains(w)) return true;
        if (hideJoins.on() && (l.endsWith(" joined the game") || l.endsWith(" left the game") || l.endsWith("\u0437\u0430\u0448\u0451\u043b \u0432 \u0438\u0433\u0440\u0443") || l.endsWith("\u043f\u043e\u043a\u0438\u043d\u0443\u043b \u0438\u0433\u0440\u0443"))) return true;
        return false;
    }

    private String myName() { var p = MinecraftClient.getInstance().player; return p == null ? MinecraftClient.getInstance().getSession().getUsername() : p.getName().getString(); }

    private String classify(Text t, String plain) {
        String l = plain.toLowerCase(Locale.ROOT);
        boolean player = FROM_PLAYERS.contains(t) || PLAIN_CHAT.matcher(plain).matches() || COLON_CHAT.matcher(plain).matches();
        String me = myName().toLowerCase(Locale.ROOT);
        if (player && !me.isEmpty()) {
            Matcher m = PLAIN_CHAT.matcher(plain);
            String body = m.matches() ? m.group(2).toLowerCase(Locale.ROOT) : l;
            if (body.contains(me) && !(m.matches() && m.group(1).equalsIgnoreCase(me))) return "Mentions";
        }
        return player ? "Chat" : "System";
    }

    /** Called by the chat mixin for every new message before it is stored. */
    public Text decorate(Text t) {
        String plain = t.getString();
        String cat = classify(t, plain);
        Text out = t;
        if (stack.on()) {
            if (plain.equals(lastPlain)) { repeat++; removeLast(plain); }
            else { lastPlain = plain; repeat = 1; }
        }
        out = highlight(out, cat);
        if (repeat > 1 && stack.on()) out = out.copy().append(Text.literal(" (x" + repeat + ")").setStyle(Style.EMPTY.withColor(0x8A8A9A)));
        if (timestamps.on()) {
            String ts = new SimpleDateFormat(timeFormat.get(), Locale.ROOT).format(new Date());
            out = Text.empty().append(Text.literal("[" + ts + "] ").setStyle(Style.EMPTY.withColor(TextColor.fromRgb(timeColor.argb() & 0xFFFFFF)))).append(out);
        }
        if (cat.equals("Mentions") && mentions.on()) Sounds.alert(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 1.6f);
        String custom = null;
        for (String w : words(customTab.get())) if (plain.toLowerCase(Locale.ROOT).contains(w)) custom = "Custom";
        CATEGORY.put(out, custom != null ? cat + "+Custom" : cat);
        if (saveHistory.on()) logReceived(plain, cat);
        return out;
    }

    private Text highlight(Text t, String cat) {
        List<String> ws = words(highlightWords.get());
        String me = myName();
        if (cat.equals("Mentions") && mentions.on() && !me.isEmpty()) ws.add(me.toLowerCase(Locale.ROOT));
        if (ws.isEmpty()) return t;
        MutableText out = Text.empty();
        boolean[] changed = {false};
        t.visit((style, str) -> {
            String low = str.toLowerCase(Locale.ROOT);
            int i = 0;
            while (i < str.length()) {
                int best = -1, len = 0;
                for (String w : ws) { int k = low.indexOf(w, i); if (k >= 0 && (best < 0 || k < best)) { best = k; len = w.length(); } }
                if (best < 0) { out.append(Text.literal(str.substring(i)).setStyle(style)); break; }
                if (best > i) out.append(Text.literal(str.substring(i, best)).setStyle(style));
                boolean mention = !me.isEmpty() && low.startsWith(me.toLowerCase(Locale.ROOT), best) && cat.equals("Mentions");
                int col = (mention ? mentionColor.argb() : highlightColor.argb()) & 0xFFFFFF;
                out.append(Text.literal(str.substring(best, best + len)).setStyle(style.withColor(col).withBold(true)));
                changed[0] = true;
                i = best + len;
            }
            return Optional.empty();
        }, Style.EMPTY);
        return changed[0] ? out : t;
    }

    private static void removeLast(String plain) {
        var acc = (ChatHudAccessor) MinecraftClient.getInstance().inGameHud.getChatHud();
        var l = acc.krivetka$messages();
        if (!l.isEmpty() && l.get(0).content().getString().contains(plain)) { l.remove(0); acc.krivetka$refresh(); }
    }

    /** Tab filter used by the chat mixin when building visible lines. */
    public static boolean accepts(Text content) {
        if (!on() || !INSTANCE.tabs.on() || tab == 0) return true;
        String c = CATEGORY.get(content);
        if (c == null) c = "System";
        return switch (tab) {
            case 1 -> c.startsWith("Chat") || c.startsWith("Mentions");
            case 2 -> c.startsWith("System");
            case 3 -> c.startsWith("Mentions");
            default -> c.endsWith("+Custom");
        };
    }

    public static void setTab(int t) {
        tab = t;
        ((ChatHudAccessor) MinecraftClient.getInstance().inGameHud.getChatHud()).krivetka$refresh();
    }

    // ---------------------------------------------------------------- tabs UI
    private int tabX(int i, int sw) { int w = 0; for (int k = 0; k < i; k++) w += Render2D.width(TABS[k]) + 14; return 2 + w; }

    private void renderTabs(DrawContext ctx, int sw, int sh, int mx, int my) {
        int y = sh - 28;
        for (int i = 0; i < TABS.length; i++) {
            if (i == 4 && customTab.get().isBlank()) continue;
            int x = tabX(i, sw), w = Render2D.width(TABS[i]) + 10;
            boolean hov = mx >= x && mx < x + w && my >= y && my < y + 12;
            Render2D.roundRect(ctx, x, y, w, 12, 3, tab == i ? Theme.accent() : hov ? 0xC0303040 : 0xA0101018);
            Render2D.text(ctx, TABS[i], x + 5, y + 2, tab == i ? 0xFFFFFFFF : Theme.TEXT_DIM, false);
        }
    }

    private boolean clickTabs(double mx, double my, int sw, int sh) {
        int y = sh - 28;
        if (my < y || my >= y + 12) return false;
        for (int i = 0; i < TABS.length; i++) {
            if (i == 4 && customTab.get().isBlank()) continue;
            int x = tabX(i, sw), w = Render2D.width(TABS[i]) + 10;
            if (mx >= x && mx < x + w) { setTab(i); Sounds.click(); return true; }
        }
        return false;
    }

    // ---------------------------------------------------------------- history
    private static final int MAX_LOG = 3000;
    private JsonArray received, sent;
    private long lastSave;
    private boolean restoredSent;

    private void loadLogs() {
        if (received != null) return;
        JsonObject o = DataStore.read("chat_history");
        received = o.has("received") ? o.getAsJsonArray("received") : new JsonArray();
        sent = o.has("sent") ? o.getAsJsonArray("sent") : new JsonArray();
    }
    void logReceived(String plain, String cat) {
        loadLogs();
        JsonObject e = new JsonObject();
        e.addProperty("t", System.currentTimeMillis()); e.addProperty("c", cat); e.addProperty("m", plain);
        var mc = MinecraftClient.getInstance();
        e.addProperty("s", mc.getCurrentServerEntry() != null ? mc.getCurrentServerEntry().address : mc.isInSingleplayer() ? "singleplayer" : "");
        received.add(e);
        while (received.size() > MAX_LOG) received.remove(0);
        dirty = true;
    }
    void logSent(String msg) {
        loadLogs();
        sent.add(msg);
        while (sent.size() > 300) sent.remove(0);
        dirty = true;
    }
    private boolean dirty;
    public List<JsonObject> history() {
        loadLogs();
        List<JsonObject> out = new ArrayList<>();
        for (var e : received) if (e.isJsonObject()) out.add(e.getAsJsonObject());
        return out;
    }
    public void clearHistory() { loadLogs(); received = new JsonArray(); sent = new JsonArray(); dirty = true; flush(); }
    public void flush() {
        if (!dirty || received == null) return;
        dirty = false; lastSave = System.currentTimeMillis();
        JsonObject o = new JsonObject(); o.add("received", received); o.add("sent", sent);
        DataStore.write("chat_history", o);
    }

    @Override public void onTick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (dirty && System.currentTimeMillis() - lastSave > 15000) flush();
        if (mc.player != null && !restoredSent && saveHistory.on()) {
            restoredSent = true;
            loadLogs();
            var hist = mc.inGameHud.getChatHud().getMessageHistory();
            if (hist.isEmpty()) for (var e : sent) hist.add(e.getAsString());
        }
        if (mc.player == null) restoredSent = false;
        var o = mc.options;
        double[] want = {chatOpacity.get() / 100.0, bgOpacity.get() / 100.0, chatScale.get() / 100.0, (chatWidth.get() - 40) / 280.0};
        for (int i = 0; i < 4; i++) {
            if (Math.abs(want[i] - applied[i]) < 1e-6) continue;
            applied[i] = want[i];
            switch (i) {
                case 0 -> o.getChatOpacity().setValue(want[i]);
                case 1 -> o.getTextBackgroundOpacity().setValue(want[i]);
                case 2 -> o.getChatScale().setValue(want[i]);
                default -> o.getChatWidth().setValue(want[i]);
            }
        }
    }

    @Override public void onEnable() { applied = new double[]{-1, -1, -1, -1}; }
    @Override public void onDisable() { flush(); if (tab != 0) setTab(0); }
}
