package dev.krivetka.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.krivetka.client.config.ConfigManager;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.module.ModuleManager;
import dev.krivetka.client.notification.Notifications;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/**
 * Self-Destruct and "Disable all functions".
 * <p>Self-Destruct turns every client function off, hides all client UI (menus, HUD, keybinds, custom title and
 * pause screens, sounds) and prints a locally generated recovery code into the LOCAL chat (never sent to the
 * server). Typing that code into chat is intercepted on the client and restores everything. The config on disk
 * is never touched while hidden, so all settings come back exactly as they were. Nothing is deleted.
 */
public final class ClientControl {
    private ClientControl() {}

    private static boolean destructed;
    private static String codeHash;
    private static String pendingCode;
    private static final List<String> restoreIds = new ArrayList<>();
    private static final char[] ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();

    public static boolean destructed() { return destructed; }

    private static Path file() { return ConfigManager.dir().resolve("selfdestruct.json"); }

    /** After the config is loaded: re-hide the client if it was self-destructed before a restart. */
    public static void init() {
        try {
            Path f = file();
            if (!Files.exists(f)) return;
            JsonObject o = ConfigManager.readJson(f);
            if (o == null || !o.has("hash")) return;
            codeHash = o.get("hash").getAsString();
            restoreIds.clear();
            if (o.has("modules")) for (var e : o.getAsJsonArray("modules")) restoreIds.add(e.getAsString());
            destructed = true;
            for (Module m : ModuleManager.all()) if (m.toggleable() && m.isEnabled()) m.setEnabled(false);
            KrivetkaClient.LOG.info("KRIVETKA CLIENT is hidden (self-destruct). Enter the recovery code in chat to restore.");
        } catch (Exception e) { KrivetkaClient.LOG.warn("Cannot read self-destruct state", e); }
    }

    /** Turns all modules off but keeps the client usable. Settings are saved (only on/off states change). */
    public static int disableAll() {
        List<String> was = new ArrayList<>();
        for (Module m : ModuleManager.all()) {
            if (!m.toggleable() || !m.isEnabled()) continue;
            was.add(m.id());
            try { m.setEnabled(false); } catch (Throwable t) { KrivetkaClient.LOG.warn("Cannot disable {}", m.id(), t); }
        }
        stopBackground();
        JsonArray a = new JsonArray();
        was.forEach(a::add);
        JsonObject o = new JsonObject();
        o.add("ids", a);
        dev.krivetka.client.config.DataStore.writeNow("last_disable_all", o);
        ConfigManager.saveNow();
        return was.size();
    }

    /** Modules turned off by the last "Disable all functions" (for the "turn them back on" button). */
    public static List<String> lastDisabled() {
        List<String> out = new ArrayList<>();
        JsonObject o = dev.krivetka.client.config.DataStore.read("last_disable_all");
        if (o != null && o.has("ids") && o.get("ids").isJsonArray()) for (var x : o.getAsJsonArray("ids")) out.add(x.getAsString());
        return out;
    }

    public static int reenableLast() {
        int n = 0;
        for (String id : lastDisabled()) { Module m = ModuleManager.byId(id); if (m != null && !m.isEnabled()) { m.setEnabled(true); n++; } }
        dev.krivetka.client.config.DataStore.writeNow("last_disable_all", new JsonObject());
        ConfigManager.saveNow();
        return n;
    }

    private static void stopBackground() {
        try { dev.krivetka.client.sound.MenuMusic.reload(); } catch (Throwable ignored) { }
        try { dev.krivetka.client.render.fx.FxParticles.clear(); } catch (Throwable ignored) { }
        try { dev.krivetka.client.media.MediaSession.stop(); } catch (Throwable ignored) { }
        try { dev.krivetka.client.media.VideoPlayer.stopAll(); } catch (Throwable ignored) { }
    }

    public static void selfDestruct() {
        MinecraftClient mc = MinecraftClient.getInstance();
        ConfigManager.saveNow(); // settings on disk stay exactly as they are now
        restoreIds.clear();
        for (Module m : ModuleManager.all()) if (m.toggleable() && m.isEnabled()) restoreIds.add(m.id());
        String code = newCode();
        codeHash = hash(code);
        destructed = true;
        for (Module m : ModuleManager.all()) if (m.toggleable() && m.isEnabled()) {
            try { m.setEnabled(false); } catch (Throwable t) { KrivetkaClient.LOG.warn("Cannot disable {}", m.id(), t); }
        }
        stopBackground();
        try {
            JsonObject o = new JsonObject();
            o.addProperty("hash", codeHash);
            JsonArray a = new JsonArray();
            restoreIds.forEach(a::add);
            o.add("modules", a);
            o.addProperty("note", "KRIVETKA CLIENT is hidden. Type the recovery code into chat, or delete this file to restore.");
            ConfigManager.writeAtomic(file(), ConfigManager.GSON.toJson(o));
        } catch (Exception e) { KrivetkaClient.LOG.warn("Cannot store self-destruct state", e); }
        mc.setScreen(null);
        dev.krivetka.client.render.font.FontReplacer.refreshCaches();
        if (mc.inGameHud != null && mc.world != null) showCode(code);
        else pendingCode = code;
    }

    /** Shows a code that was generated while no world was open (on the next tick in a world). */
    public static void tick(MinecraftClient mc) {
        if (pendingCode != null && mc.world != null && mc.inGameHud != null) { showCode(pendingCode); pendingCode = null; }
    }

    private static String lastShown;
    public static String lastCode() { return lastShown; }

    private static void showCode(String code) {
        lastShown = code;
        MinecraftClient mc = MinecraftClient.getInstance();
        boolean ru = dev.krivetka.client.util.Tr.russian();
        Text codeText = Text.literal(code).formatted(Formatting.GOLD, Formatting.BOLD)
                .styled(s -> s.withClickEvent(new ClickEvent.CopyToClipboard(code)).withHoverEvent(new HoverEvent.ShowText(Text.literal(ru ? "Нажмите, чтобы скопировать" : "Click to copy"))));
        Text msg = Text.literal(ru ? "[KRIVETKA] Клиент отключён. Код восстановления: " : "[KRIVETKA] Client disabled. Recovery code: ").formatted(Formatting.GRAY)
                .append(codeText)
                .append(Text.literal(ru ? "  \u2014 введите его в чат, чтобы вернуть клиент (сообщение видно только вам и не отправляется на сервер)."
                        : "  \u2014 type it into chat to bring the client back (only you see this; it is never sent to the server).").formatted(Formatting.GRAY));
        mc.inGameHud.getChatHud().addMessage(msg);
    }

    /** Called before a chat message is sent. Returns true if the message was consumed locally (never sent). */
    public static boolean onChat(String message) {
        if (!destructed || message == null) return false;
        String m = message.trim().toUpperCase(Locale.ROOT).replace(" ", "");
        if (!m.matches("KRV-?[A-Z0-9]{3}-?[A-Z0-9]{3}")) return false;
        m = m.replace("-", "");
        m = "KRV-" + m.substring(3, 6) + "-" + m.substring(6);
        MinecraftClient mc = MinecraftClient.getInstance();
        boolean ru = dev.krivetka.client.util.Tr.russian();
        if (!hash(m).equals(codeHash)) {
            if (mc.inGameHud != null) mc.inGameHud.getChatHud().addMessage(Text.literal(ru ? "[KRIVETKA] Неверный код восстановления." : "[KRIVETKA] Wrong recovery code.").formatted(Formatting.RED));
            return true; // a code-shaped message is never sent to the server
        }
        restore();
        if (mc.inGameHud != null) mc.inGameHud.getChatHud().addMessage(Text.literal(ru ? "[KRIVETKA] Клиент восстановлен. Все настройки на месте." : "[KRIVETKA] Client restored. All settings are back.").formatted(Formatting.GREEN));
        return true;
    }

    public static void restore() {
        destructed = false;
        for (String id : restoreIds) { Module m = ModuleManager.byId(id); if (m != null && !m.isEnabled()) m.setEnabled(true); }
        restoreIds.clear();
        codeHash = null; pendingCode = null;
        try { Files.deleteIfExists(file()); } catch (Exception ignored) { }
        ConfigManager.saveNow();
        dev.krivetka.client.render.font.FontReplacer.refreshCaches();
        Notifications.success("KRIVETKA CLIENT", "Client restored");
    }

    static String newCode() {
        SecureRandom r = new SecureRandom();
        StringBuilder b = new StringBuilder("KRV-");
        for (int i = 0; i < 6; i++) { if (i == 3) b.append('-'); b.append(ALPHABET[r.nextInt(ALPHABET.length)]); }
        return b.toString();
    }

    static String hash(String code) {
        try {
            MessageDigest d = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(d.digest(("krivetka:" + code).getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) { return code; }
    }

}
