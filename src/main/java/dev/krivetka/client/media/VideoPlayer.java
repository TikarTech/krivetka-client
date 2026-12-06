package dev.krivetka.client.media;

import dev.krivetka.client.KrivetkaClient;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

/**
 * Video backgrounds (MP4, MKV, MOV, AVI, WEBM). Java has no built-in video decoder, so frames are decoded by the
 * user's own FFmpeg (found in PATH, config/krivetka/ffmpeg or common install folders) and streamed as raw RGBA into
 * a texture. Without FFmpeg a clear message is shown and nothing breaks.
 */
public final class VideoPlayer {
    private static final List<VideoPlayer> ALL = new ArrayList<>();
    private static String ffmpegCache;
    private static long ffmpegChecked;

    public final Path file;
    private final int vw, vh;
    private Process proc;
    private Thread thread;
    private volatile int[] frame;
    private volatile boolean fresh, ended;
    private volatile String error;
    private NativeImage img;
    private NativeImageBackedTexture tex;
    private Identifier id;
    private final boolean loop;

    public static final String[] PATTERNS = {"*.mp4", "*.mkv", "*.mov", "*.avi", "*.webm"};

    private VideoPlayer(Path file, int w, boolean loop) {
        this.file = file; this.vw = w; this.vh = Math.max(2, (w * 9 / 16) & ~1); this.loop = loop;
    }

    /** Path to an ffmpeg executable or null. */
    public static synchronized String ffmpeg() {
        if (System.currentTimeMillis() - ffmpegChecked < 30000) return ffmpegCache;
        ffmpegChecked = System.currentTimeMillis();
        ffmpegCache = null;
        boolean win = System.getProperty("os.name", "").toLowerCase().contains("win");
        String exe = win ? "ffmpeg.exe" : "ffmpeg";
        List<Path> c = new ArrayList<>();
        try { c.add(dev.krivetka.client.config.ConfigManager.dir().resolve("ffmpeg").resolve(exe)); c.add(dev.krivetka.client.config.ConfigManager.dir().resolve("ffmpeg").resolve("bin").resolve(exe)); } catch (Throwable ignored) { }
        String path = System.getenv("PATH");
        if (path != null) for (String d : path.split(java.io.File.pathSeparator)) if (!d.isBlank()) c.add(Path.of(d.trim(), exe));
        if (win) { c.add(Path.of("C:\\ffmpeg\\bin\\ffmpeg.exe")); c.add(Path.of("C:\\Program Files\\ffmpeg\\bin\\ffmpeg.exe")); }
        else { c.add(Path.of("/usr/bin/ffmpeg")); c.add(Path.of("/usr/local/bin/ffmpeg")); c.add(Path.of("/opt/homebrew/bin/ffmpeg")); }
        for (Path p : c) try { if (Files.isRegularFile(p) && Files.isExecutable(p)) { ffmpegCache = p.toString(); break; } } catch (Throwable ignored) { }
        return ffmpegCache;
    }

    public static String unavailableMessage() {
        return "Video needs FFmpeg: install it (ffmpeg.org) or put ffmpeg into config/krivetka/ffmpeg";
    }

    /** Opens (or reuses) a player for this file. */
    public static synchronized VideoPlayer open(Path file, int width, boolean loop) {
        for (VideoPlayer p : ALL) if (p.file.equals(file)) return p;
        VideoPlayer p = new VideoPlayer(file, Math.max(64, Math.min(1920, width & ~1)), loop);
        ALL.add(p);
        p.start();
        return p;
    }

    public static synchronized void stopAll() { for (VideoPlayer p : new ArrayList<>(ALL)) p.close(); ALL.clear(); }

    public static synchronized void closeOthers(Path keep) {
        for (VideoPlayer p : new ArrayList<>(ALL)) if (!p.file.equals(keep)) { p.close(); ALL.remove(p); }
    }

    private void start() {
        String ff = ffmpeg();
        if (ff == null) { error = unavailableMessage(); return; }
        if (!Files.isRegularFile(file)) { error = "File not found: " + file.getFileName(); return; }
        thread = new Thread(this::run, "KRIVETKA video");
        thread.setDaemon(true);
        thread.start();
    }

    private void run() {
        String ff = ffmpeg();
        do {
            try {
                List<String> cmd = new ArrayList<>(List.of(ff, "-loglevel", "error", "-re", "-i", file.toString(), "-an",
                        "-vf", "scale=" + vw + ":" + vh + ":force_original_aspect_ratio=increase,crop=" + vw + ":" + vh + ",fps=30",
                        "-f", "rawvideo", "-pix_fmt", "rgba", "pipe:1"));
                ProcessBuilder pb = new ProcessBuilder(cmd);
                pb.redirectError(ProcessBuilder.Redirect.DISCARD);
                proc = pb.start();
                byte[] buf = new byte[vw * vh * 4];
                int frames = 0;
                try (InputStream in = proc.getInputStream()) {
                    while (true) {
                        int off = 0;
                        while (off < buf.length) { int n = in.read(buf, off, buf.length - off); if (n < 0) break; off += n; }
                        if (off < buf.length) break;
                        int[] f = new int[vw * vh];
                        for (int i = 0, j = 0; i < f.length; i++, j += 4)
                            f[i] = ((buf[j + 3] & 255) << 24) | ((buf[j] & 255) << 16) | ((buf[j + 1] & 255) << 8) | (buf[j + 2] & 255);
                        frame = f; fresh = true; frames++;
                    }
                }
                int code = proc.waitFor();
                if (frames == 0) { error = code == 0 ? "The video has no frames" : "FFmpeg could not decode this video (code " + code + ")"; return; }
            } catch (Exception e) {
                if (proc == null || thread == null) return;
                error = "Video error: " + e.getMessage();
                KrivetkaClient.LOG.warn("Video playback failed", e);
                return;
            }
        } while (loop && thread != null);
        ended = true;
    }

    /** Uploads the newest frame (render thread) and returns the texture id, or null while nothing is decoded. */
    public Identifier texture() {
        if (fresh) {
            fresh = false;
            int[] f = frame;
            if (img == null) {
                img = new NativeImage(vw, vh, false);
                tex = new NativeImageBackedTexture(() -> "krivetka video", img);
                id = Identifier.of(KrivetkaClient.MOD_ID, "video_" + Integer.toHexString(System.identityHashCode(this)));
                MinecraftClient.getInstance().getTextureManager().registerTexture(id, tex);
            }
            for (int y = 0, i = 0; y < vh; y++) for (int x = 0; x < vw; x++, i++) img.setColorArgb(x, y, f[i]);
            tex.upload();
        }
        return id;
    }

    public int width() { return vw; }
    public int height() { return vh; }
    public String error() { return error; }
    public boolean ended() { return ended; }

    public void close() {
        Thread t = thread; thread = null;
        if (proc != null) proc.destroy();
        if (t != null) t.interrupt();
        if (id != null) { Identifier i = id; MinecraftClient.getInstance().execute(() -> MinecraftClient.getInstance().getTextureManager().destroyTexture(i)); id = null; img = null; tex = null; }
    }
}
