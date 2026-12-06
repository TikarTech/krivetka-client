package dev.krivetka.client.media;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.krivetka.client.KrivetkaClient;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Current system media (Spotify, Yandex Music, browsers, players...) from Windows System Media Transport Controls.
 * A hidden PowerShell process (bundled script, no extra software) streams JSON lines; play/pause/next/previous are
 * sent through a command file. On other systems the session reports "unsupported" and the widget stays hidden.
 */
public final class MediaSession {
    private MediaSession() {}

    public enum State { NONE, PLAYING, PAUSED, STOPPED, UNSUPPORTED, ERROR }

    public static volatile String title = "", artist = "", album = "", app = "", trackKey = "";
    public static volatile State state = State.NONE;
    public static volatile double position, duration;
    public static volatile long updatedAt;
    /** Path of the newest cover image written by the bridge (read on render thread). */
    public static volatile Path cover;
    public static volatile long trackChangedAt;
    public static volatile String status = "Not started";

    private static Process proc;
    private static Thread reader;
    private static long nextStart;
    private static Path cmdFile, coverBase;
    private static boolean wanted;

    public static boolean windows() { return System.getProperty("os.name", "").toLowerCase().contains("win"); }

    /** Called every tick while a media widget wants data; (re)starts the bridge with back-off. */
    public static synchronized void ensureRunning() {
        wanted = true;
        if (!windows()) { state = State.UNSUPPORTED; status = "Windows media controls are only available on Windows"; return; }
        if (proc != null && proc.isAlive()) return;
        long now = System.currentTimeMillis();
        if (now < nextStart) return;
        nextStart = now + 15000;
        try {
            Path dir = Path.of(System.getProperty("java.io.tmpdir"), "krivetka-media");
            Files.createDirectories(dir);
            Path script = dir.resolve("smtc.ps1");
            try (var in = MediaSession.class.getResourceAsStream("/assets/krivetka/media/smtc.ps1")) {
                if (in == null) throw new IllegalStateException("bridge script missing");
                Files.write(script, in.readAllBytes());
            }
            cmdFile = dir.resolve("cmd.txt");
            coverBase = dir.resolve("cover");
            Files.deleteIfExists(cmdFile);
            ProcessBuilder pb = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass",
                    "-WindowStyle", "Hidden", "-File", script.toString(), cmdFile.toString(), coverBase.toString());
            pb.redirectErrorStream(true);
            proc = pb.start();
            Process p = proc;
            status = "Connecting...";
            reader = new Thread(() -> {
                try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = r.readLine()) != null) feed(line);
                } catch (Exception ignored) { }
                if (state != State.UNSUPPORTED) status = "Media bridge stopped";
            }, "KRIVETKA media session");
            reader.setDaemon(true);
            reader.start();
        } catch (Exception e) {
            state = State.ERROR;
            status = "Cannot start media bridge: " + e.getMessage();
            KrivetkaClient.LOG.warn("Media session bridge failed", e);
        }
    }

    /** Parses one bridge line (also used by tests). */
    public static void feed(String line) {
        if (line == null || !line.startsWith("{")) return;
        try {
            JsonObject o = JsonParser.parseString(line).getAsJsonObject();
            if (o.has("error")) { state = State.UNSUPPORTED; status = o.get("error").getAsString(); return; }
            String st = str(o, "state");
            if (st.equals("none")) { state = State.NONE; status = "No media playing"; return; }
            if (st.equals("error")) return;
            String key = str(o, "key");
            if (!key.equals(trackKey)) { trackKey = key; trackChangedAt = System.currentTimeMillis(); }
            title = str(o, "title"); artist = str(o, "artist"); album = str(o, "album"); app = prettyApp(str(o, "app"));
            state = switch (st) { case "Playing" -> State.PLAYING; case "Paused" -> State.PAUSED; case "Stopped", "Closed" -> State.STOPPED; default -> State.PAUSED; };
            double pos = num(o, "pos"), age = num(o, "age");
            duration = num(o, "end");
            position = state == State.PLAYING && age > 0 && age < 3600 ? pos + age : pos;
            updatedAt = System.currentTimeMillis();
            String c = str(o, "cover");
            if (!c.isEmpty()) cover = Path.of(c);
            status = "Connected";
        } catch (Exception ignored) { }
    }

    private static String str(JsonObject o, String k) { return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : ""; }
    private static double num(JsonObject o, String k) { try { return o.has(k) ? o.get(k).getAsDouble() : 0; } catch (Exception e) { return 0; } }

    static String prettyApp(String id) {
        String s = id.toLowerCase();
        if (s.contains("spotify")) return "Spotify";
        if (s.contains("yandex")) return "Yandex Music";
        if (s.contains("chrome")) return "Chrome";
        if (s.contains("msedge")) return "Edge";
        if (s.contains("firefox")) return "Firefox";
        if (s.contains("opera")) return "Opera";
        if (s.contains("vlc")) return "VLC";
        if (s.contains("zune") || s.contains("media")) return "Media Player";
        if (s.contains("telegram")) return "Telegram";
        if (s.contains("discord")) return "Discord";
        if (s.contains("aimp")) return "AIMP";
        int i = Math.max(id.lastIndexOf('\\'), id.lastIndexOf('!'));
        String n = i >= 0 ? id.substring(i + 1) : id;
        return n.replace(".exe", "");
    }

    /** Live position in seconds (interpolated while playing). */
    public static double livePosition() {
        double p = position;
        if (state == State.PLAYING) p += (System.currentTimeMillis() - updatedAt) / 1000.0;
        return duration > 0 ? Math.min(duration, p) : p;
    }

    public static boolean active() { return (state == State.PLAYING || state == State.PAUSED) && !(title.isEmpty() && artist.isEmpty()); }

    public static void command(String c) {
        if (c.equals("toggle")) { // optimistic UI
            if (state == State.PLAYING) { position = livePosition(); updatedAt = System.currentTimeMillis(); state = State.PAUSED; }
            else if (state == State.PAUSED) { updatedAt = System.currentTimeMillis(); state = State.PLAYING; }
        }
        if (cmdFile == null || proc == null || !proc.isAlive()) return;
        try { Files.writeString(cmdFile, c); } catch (Exception ignored) { }
    }

    public static synchronized void stop() {
        wanted = false;
        if (proc != null) { proc.destroy(); proc = null; }
        state = State.NONE;
        status = "Stopped";
    }

    public static boolean running() { return proc != null && proc.isAlive(); }
    public static boolean wanted() { return wanted; }

    public static String fmt(double sec) {
        if (sec < 0 || Double.isNaN(sec)) sec = 0;
        int s = (int) sec;
        return s >= 3600 ? String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format("%d:%02d", s / 60, s % 60);
    }
}
