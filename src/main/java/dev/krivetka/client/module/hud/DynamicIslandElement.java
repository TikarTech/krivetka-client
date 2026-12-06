package dev.krivetka.client.module.hud;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.media.MediaSession;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.ImageFiles;
import dev.krivetka.client.util.Render2D;
import java.nio.file.Path;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;

/**
 * Dynamic Island: the music playing in Windows (Spotify, Yandex Music, browser, any SMTC player) as an animated
 * pill at the top of the screen. Compact = cover + title + equalizer, expanded = cover, title, artist, progress,
 * time and controls. Auto expands for a few seconds on track change / pause and while the chat is open.
 */
public final class DynamicIslandElement extends HudElement {
    public static DynamicIslandElement INSTANCE;
    public final ModeSetting view = mode("view", "View", "Compact, expanded or automatic", "Auto", "Auto", "Compact", "Expanded");
    public final NumberSetting widthS = num("width", "Width", "Width of the expanded island", 190, 140, 300, 5, " px");
    public final BoolSetting cover = bool("cover", "Album cover", "Show the album art", true);
    public final BoolSetting progress = bool("progress", "Progress bar", "Show track progress and time", true);
    public final BoolSetting showApp = bool("show_app", "Player name", "Show which app is playing", true);
    public final BoolSetting controls = bool("controls", "Controls", "Show previous / play-pause / next icons (use keybinds or click with chat open)", true);
    public final BoolSetting hideIdle = bool("hide_idle", "Hide when nothing plays", "Hide the island when there is no media", true);
    public final BoolSetting eq = bool("eq", "Equalizer", "Animated bars while playing", true);
    public final ColorSetting islandColor = colorA("island_color", "Island colour", "Background of the island", 0xF00A0A0F);
    public final NumberSetting anim = num("anim", "Animation speed", "Expand / collapse speed", 10, 2, 20, 1);
    public final KeySetting keyToggle = keySetting("key_toggle", "Play / Pause key", "Toggle playback", -1);
    public final KeySetting keyNext = keySetting("key_next", "Next track key", "Skip to next track", -1);
    public final KeySetting keyPrev = keySetting("key_prev", "Previous track key", "Previous track", -1);
    public final ActionSetting status = action("status", "Connection status", "Shows whether Windows media is connected", () ->
            dev.krivetka.client.notification.Notifications.info("Dynamic Island", MediaSession.status));

    private float curW = 80, curH = 18, expandT;
    private long lastFrame = System.nanoTime();
    private Path coverPath;
    private int hx0, hy0; // last screen position for clicks

    public DynamicIslandElement() {
        super("hud_island", "Dynamic Island", "Now playing from Spotify / Yandex Music / browser (Windows media controls)", false, 0.5, 0.012);
        INSTANCE = this;
    }

    @Override void panel(DrawContext ctx, int x, int y, int pw, int ph) { }

    @Override public void onKeyBind(KeySetting k) {
        if (k == keyToggle) MediaSession.command("toggle");
        else if (k == keyNext) MediaSession.command("next");
        else if (k == keyPrev) MediaSession.command("prev");
    }

    @Override public void onTick() { if (!dev.krivetka.client.ClientControl.destructed()) MediaSession.ensureRunning(); }
    @Override protected void onDisable() { MediaSession.stop(); }

    @Override protected boolean hasContent(boolean preview) { return preview || !hideIdle.on() || MediaSession.active(); }

    private boolean expandedNow(boolean preview) {
        if (view.is("Expanded")) return true;
        if (view.is("Compact")) return false;
        if (preview) return true;
        long since = System.currentTimeMillis() - MediaSession.trackChangedAt;
        MinecraftClient mc = MinecraftClient.getInstance();
        return since < 5000 || mc.currentScreen instanceof net.minecraft.client.gui.screen.ChatScreen || MediaSession.state == MediaSession.State.PAUSED && since < 15000;
    }

    @Override protected void draw(DrawContext ctx, boolean preview) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        boolean sample = preview && !MediaSession.active();
        String title = sample ? "Shrimp Dreams" : MediaSession.title;
        String artist = sample ? "KRIVETKA Orchestra" : MediaSession.artist;
        String app = sample ? "Spotify" : MediaSession.app;
        boolean playing = sample || MediaSession.state == MediaSession.State.PLAYING;
        boolean idle = !sample && !MediaSession.active();
        double pos = sample ? 74 + (System.currentTimeMillis() / 1000.0) % 60 : MediaSession.livePosition();
        double dur = sample ? 213 : MediaSession.duration;

        boolean ex = expandedNow(preview) && !idle;
        float k = 1f - (float) Math.exp(-anim.f() * dt);
        expandT += ((ex ? 1 : 0) - expandT) * k;
        float tw = ex ? widthS.f() : (idle ? 70 : Math.min(150, 44 + Render2D.width(Render2D.ellipsis(title, 90))));
        float th = ex ? (progress.on() ? 58 : 44) : 18;
        curW += (tw - curW) * k; curH += (th - curH) * k;
        w = Math.round(widthS.f()); h = Math.round(th + 2);
        float x0 = (w - curW) / 2f, y0 = 0;
        float r = Math.min(curH / 2f, 9 + 3 * expandT);
        if (dev.krivetka.client.module.ui.PerformanceModule.allowBlur() && (blur.on() || dev.krivetka.client.module.ui.HudBlurModule.blurAll())) Render2D.blurRect(ctx, x0, y0, curW, curH, r, 0xFFFFFFFF);
        Render2D.shadow(ctx, Math.round(x0), Math.round(y0), Math.round(curW), Math.round(curH), Math.round(r), 6, 0.5f);
        Render2D.roundRect(ctx, x0, y0, curW, curH, r, islandColor.argb());
        if (border.on()) Render2D.roundOutline(ctx, x0, y0, curW, curH, r, 1, ColorUtil.withAlpha(Theme.accent(), 180));
        ctx.enableScissor(Math.round(x0), Math.round(y0), Math.round(x0 + curW), Math.round(y0 + curH));
        try {
            if (idle) {
                Render2D.circle(ctx, x0 + 10, y0 + curH / 2, 3, ColorUtil.withAlpha(Theme.accent(), 200));
                Render2D.text(ctx, "No media", Math.round(x0 + 18), Math.round(y0 + curH / 2 - 4), 0xFFB8B8C8, false);
                return;
            }
            float cs = ex ? 30 : 12;
            float cx = x0 + (ex ? 8 : 4), cy = y0 + (ex ? 8 : 3);
            drawCover(ctx, cx, cy, cs, sample);
            if (expandT < 0.5f) {
                int a = Math.round(255 * (1 - expandT * 2));
                int tx = Math.round(cx + cs + 5);
                Render2D.text(ctx, Render2D.ellipsis(title, Math.round(curW - cs - 36)), tx, Math.round(y0 + curH / 2 - 4), ColorUtil.withAlpha(0xFFFFFF, a), false);
                if (eq.on()) drawEq(ctx, x0 + curW - 16, y0 + curH / 2 + 4, playing, a, 3);
            } else {
                int a = Math.round(255 * (expandT * 2 - 1));
                int tx = Math.round(cx + cs + 7), maxW = Math.round(curW - cs - 26 - (eq.on() ? 14 : 0));
                Render2D.boldText(ctx, Render2D.ellipsis(title, maxW), tx, Math.round(cy + 2), ColorUtil.withAlpha(0xFFFFFF, a));
                Render2D.text(ctx, Render2D.ellipsis(artist, maxW), tx, Math.round(cy + 13), ColorUtil.withAlpha(0xB8B8C8, a), false);
                if (showApp.on() && !app.isEmpty()) Render2D.scaledText(ctx, app, tx, cy + 24, 0.75f, ColorUtil.withAlpha(Theme.accent(), a), false);
                if (eq.on()) drawEq(ctx, x0 + curW - 18, cy + 10, playing, a, 4);
                if (progress.on()) {
                    float py = y0 + 44, px = x0 + 10, pw = curW - 20;
                    float f = dur > 0 ? (float) Math.min(1, pos / dur) : 0;
                    Render2D.roundRect(ctx, px, py, pw, 3, 1.5f, ColorUtil.withAlpha(0xFFFFFF, a / 5));
                    Render2D.roundGradientH(ctx, px, py, Math.max(3, pw * f), 3, 1.5f, ColorUtil.withAlpha(Theme.accent(), a), ColorUtil.withAlpha(Theme.accent2(), a));
                    Render2D.scaledText(ctx, MediaSession.fmt(pos), px, py + 5, 0.7f, ColorUtil.withAlpha(0xB8B8C8, a), false);
                    String d = dur > 0 ? MediaSession.fmt(dur) : "--:--";
                    Render2D.scaledText(ctx, d, px + pw - Render2D.width(d) * 0.7f, py + 5, 0.7f, ColorUtil.withAlpha(0xB8B8C8, a), false);
                    if (controls.on()) {
                        float mx = x0 + curW / 2;
                        int ic = ColorUtil.withAlpha(0xFFFFFF, a);
                        tri(ctx, mx - 22, py + 8.5f, -1, ic); bar(ctx, mx - 26, py + 5.5f, ic);
                        if (playing) { Render2D.roundRect(ctx, mx - 3.5f, py + 5, 2.5f, 7, 1, ic); Render2D.roundRect(ctx, mx + 1, py + 5, 2.5f, 7, 1, ic); }
                        else tri(ctx, mx - 2, py + 8.5f, 1, ic);
                        tri(ctx, mx + 19, py + 8.5f, 1, ic); bar(ctx, mx + 24, py + 5.5f, ic);
                        hx0 = Math.round(mx);
                    }
                }
            }
        } finally { ctx.disableScissor(); }
    }

    private static void tri(DrawContext ctx, float x, float y, int dir, int c) {
        for (int i = 0; i < 4; i++) { float hh = 3.5f - i; ctx.fill(Math.round(x + dir * i), Math.round(y - hh), Math.round(x + dir * i) + 1, Math.round(y + hh), c); }
    }
    private static void bar(DrawContext ctx, float x, float y, int c) { ctx.fill(Math.round(x), Math.round(y), Math.round(x) + 1, Math.round(y) + 6, c); }

    private void drawEq(DrawContext ctx, float x, float baseY, boolean playing, int a, int n) {
        double t = System.currentTimeMillis() / 1000.0;
        for (int i = 0; i < n; i++) {
            float hh = playing ? 2 + 6 * (float) Math.abs(Math.sin(t * (5 + i * 1.7) + i)) : 2;
            Render2D.roundRect(ctx, x + i * 3, baseY - hh, 2, hh, 1, ColorUtil.withAlpha(ColorUtil.lerp(Theme.accent(), Theme.accent2(), i / (float) n), a));
        }
    }

    private void drawCover(DrawContext ctx, float x, float y, float s, boolean sample) {
        if (!cover.on()) return;
        Path p = MediaSession.cover;
        ImageFiles.Img img = p != null && !sample ? ImageFiles.get(p) : null;
        if (p != null && !p.equals(coverPath)) {
            if (coverPath != null) try { java.nio.file.Files.deleteIfExists(coverPath); } catch (Exception ignored) { }
            coverPath = p;
        }
        if (img != null) {
            int sz = Math.round(s);
            int side = Math.min(img.w(), img.h());
            ctx.drawTexture(RenderPipelines.GUI_TEXTURED, img.id(), Math.round(x), Math.round(y), (img.w() - side) / 2f, (img.h() - side) / 2f, sz, sz, side, side, img.w(), img.h(), 0xFFFFFFFF);
            Render2D.roundOutline(ctx, x, y, s, s, 3, 1, 0x40FFFFFF);
        } else {
            Render2D.roundGradient(ctx, Math.round(x), Math.round(y), Math.round(s), Math.round(s), 3, Theme.accent(), Theme.accent2());
            Render2D.centeredText(ctx, "\u266B", Math.round(x + s / 2), Math.round(y + s / 2 - 4), 0xFFFFFFFF, false);
        }
    }

    /** Click handling while the chat is open (called from the chat screen mouse hook). */
    public boolean click(double mx, double my, int sw, int sh) {
        if (!isEnabled() || expandT < 0.6f || !controls.on() || !progress.on()) return false;
        float e = eff();
        float lx = (float) ((mx - screenX(sw)) / e), ly = (float) ((my - screenY(sh)) / e);
        if (ly < 46 || ly > 58) return false;
        float cxm = w / 2f;
        if (Math.abs(lx - (cxm - 24)) < 7) { MediaSession.command("prev"); return true; }
        if (Math.abs(lx - cxm) < 7) { MediaSession.command("toggle"); return true; }
        if (Math.abs(lx - (cxm + 21)) < 7) { MediaSession.command("next"); return true; }
        return false;
    }
}
