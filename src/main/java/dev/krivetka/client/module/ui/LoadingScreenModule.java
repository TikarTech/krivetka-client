package dev.krivetka.client.module.ui;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.gui.mainmenu.KrivetkaTitleScreen;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.ImageFiles;
import dev.krivetka.client.util.FileDialogs;
import dev.krivetka.client.util.Render2D;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.MessageScreen;
import net.minecraft.client.gui.screen.ProgressScreen;
import net.minecraft.client.gui.screen.ReconfiguringScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.world.LevelLoadingScreen;

/** Loading Screen Customizer: background, spinner and tips on world loading / connecting screens. */
public final class LoadingScreenModule extends Module {
    public static LoadingScreenModule INSTANCE;
    public final ModeSetting background = mode("background", "Background", "Loading screen look", "Shrimp Space", "Shrimp Space", "Menu", "Gradient", "Solid", "Image");
    public final ColorSetting glowColor = color("glow_color", "Glow colour", "Colour of the glowing shrimp and the planet horizon", 0xFF7FD4FF).visibleWhen(() -> background.is("Shrimp Space"));
    public final BoolSetting snowflake = bool("snowflake", "Glowing snowflake", "The shrimp holds a rotating glowing snowflake", true).visibleWhen(() -> background.is("Shrimp Space"));
    public final BoolSetting snow = bool("snow_particles", "Snow particles", "Slowly drifting glowing snow", true).visibleWhen(() -> background.is("Shrimp Space"));
    public final ColorSetting color = color("color", "Colour", "Solid / gradient colour", 0xFF0E0E16).visibleWhen(() -> background.is("Solid") || background.is("Gradient"));
    public final TextSetting image = text("image", "Image", "Background picture", "", 512).visibleWhen(() -> background.is("Image"));
    public final ActionSetting pick = action("pick", "Choose image...", "PNG / JPG background", () ->
            FileDialogs.openFile("Loading screen background", null, ImageFiles.PATTERNS, "Images", p -> { image.set(p.toString()); dev.krivetka.client.config.ConfigManager.markDirty(); })).visibleWhen(() -> background.is("Image"));
    public final NumberSetting dim = num("dim", "Darken", "Darken the background", 30, 0, 90, 5, "%");
    public final NumberSetting fpsCap = num("fps_cap", "Limit FPS while loading", "Caps the loading screen frame rate so the CPU spends its time loading the world (0 = off)", 30, 0, 120, 5, "fps");
    private static long lastFrame;
    public final BoolSetting spinner = bool("spinner", "Spinner", "Animated loading ring", true);
    public final BoolSetting tips = bool("tips", "Tips", "Show a random client tip", true);
    public final BoolSetting logo = bool("logo", "Logo", "Show the KRIVETKA logo", true);

    private static final String[] TIPS = {
            "Right Shift opens the ClickGUI - use the search box to find any module.",
            "Widget Studio lets you build your own HUD widgets with placeholders.",
            "HUD Presets switch your whole layout in one click.",
            "Config backups are created automatically before big changes.",
            "With World Markers on, press B to mark the spot where you stand.",
            "F6 toggles Photo Mode: free camera, filters and no HUD.",
            "F7 records a camera path, F8 replays it.",
            "Hold the Radial Menu key for quick actions and items.",
            "Quick Settings keep your favourite toggles one click away.",
            "Theme Editor: accent colours, glass, glow and roundness.",
            "The Mod Manager installs Fabric mods with dependency checks.",
            "Chat 2.0 has tabs, filters, highlights and a searchable history."};
    private int tip = (int) (Math.random() * TIPS.length);
    private Screen lastScreen;

    public LoadingScreenModule() {
        super("loading_screen", "Loading Screen", "Shrimp space loading screen with spinner and tips while loading worlds", Category.INTERFACE, true);
        INSTANCE = this;
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (!handles(screen)) return;
            ScreenEvents.afterRender(screen).register((s, ctx, mx, my, d) -> { if (isEnabled()) { overlay(ctx, s); throttle(); } });
        });
    }

    /** Sleeps the render thread so loading screens do not starve the integrated server (big win on weak / software-rendered machines). */
    private void throttle() {
        if (GAMETEST) return;
        int cap = fpsCap.get().intValue();
        long now = System.nanoTime();
        if (cap > 0) {
            long target = 1_000_000_000L / cap, el = now - lastFrame;
            if (el >= 0 && el < target) { try { Thread.sleep((target - el) / 1_000_000L); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); } now = System.nanoTime(); }
        }
        lastFrame = now;
    }

    public static boolean handles(Screen s) {
        return s instanceof LevelLoadingScreen || s instanceof ConnectScreen || s instanceof ProgressScreen || s instanceof ReconfiguringScreen || s instanceof MessageScreen;
    }

    /** Client gametests advance the integrated server only between frames of the start-up busy loop, so a heavy shader
     *  frame on a software renderer can starve it; in that one situation the test build draws the cheap gradient instead. */
    static final boolean GAMETEST = System.getProperty("fabric.client.gametest") != null;

    public static boolean drawBackground(DrawContext ctx, Screen s) {
        LoadingScreenModule m = INSTANCE;
        if (m == null || !m.isEnabled() || !handles(s)) return false;
        net.minecraft.client.MinecraftClient mcl = net.minecraft.client.MinecraftClient.getInstance();
        if (GAMETEST && mcl.world == null && (mcl.getServer() != null || mcl.getNetworkHandler() != null || s instanceof ConnectScreen)) {
            ctx.fillGradient(0, 0, s.width, s.height, 0xFF05060C, 0xFF101830);
            return true;
        }
        if (m.lastScreen != s) { m.lastScreen = s; m.tip = (int) (Math.random() * TIPS.length); }
        int w = s.width, h = s.height;
        switch (m.background.get()) {
            case "Solid" -> ctx.fill(0, 0, w, h, m.color.argb() | 0xFF000000);
            case "Gradient" -> ctx.fillGradient(0, 0, w, h, m.color.argb() | 0xFF000000, ColorUtil.lerp(m.color.argb() | 0xFF000000, Theme.accent(), 0.35f));
            case "Image" -> {
                ImageFiles.Img img = m.image.get().isBlank() ? null : ImageFiles.get(Path.of(m.image.get()));
                if (img == null) KrivetkaTitleScreen.drawMenuBackground(ctx, w, h);
                else {
                    float sc = Math.max(w / (float) img.w(), h / (float) img.h());
                    int dw = Math.round(img.w() * sc), dh = Math.round(img.h() * sc);
                    ctx.drawTexture(RenderPipelines.GUI_TEXTURED, img.id(), (w - dw) / 2, (h - dh) / 2, 0, 0, dw, dh, img.w(), img.h(), img.w(), img.h());
                }
            }
            case "Menu" -> KrivetkaTitleScreen.drawMenuBackground(ctx, w, h);
            default -> drawShrimpSpace(ctx, 0, 0, w, h);
        }
        if (m.dim.get() > 0) ctx.fill(0, 0, w, h, ColorUtil.withAlpha(0x000000, (int) (m.dim.get() * 2.55)));
        return true;
    }

    public static final net.minecraft.util.Identifier SHRIMP_GLOW = net.minecraft.util.Identifier.of("krivetka", "textures/gui/shrimp_glow.png");
    public static final net.minecraft.util.Identifier SNOWFLAKE = net.minecraft.util.Identifier.of("krivetka", "textures/gui/snowflake_glow.png");
    private static final float[] SX = new float[60], SY = new float[60], SV = new float[60];
    private static long lastSnow;

    /** Shrimp version of the "glowing hand holding a snowflake over the Earth" loading scene. */
    public static void drawShrimpSpace(DrawContext ctx, int x, int y, int w, int h) {
        LoadingScreenModule m = INSTANCE;
        int glow = m.glowColor.argb() | 0xFF000000;
        dev.krivetka.client.render.ProcBg.draw(ctx, x, y, w, h, 12, glow, ColorUtil.lerp(glow, 0xFFFFFFFF, 0.45f), 0xFF010208, 0, -0.4f, 0, 1.1f);
        double t = System.currentTimeMillis() / 1000.0;
        var mat = ctx.getMatrices();
        int size = Math.round(Math.min(w, h) * 0.62f);
        float bob = (float) Math.sin(t * 0.9) * h * 0.012f;
        float sx = x + w * 0.5f - size * 0.45f, sy = y + h * 0.40f - size * 0.5f + bob;
        int pulse = Math.round(200 + 55 * (float) Math.sin(t * 2.2));
        mat.pushMatrix();
        mat.translate(sx + size / 2f, sy + size / 2f);
        mat.rotate((float) Math.sin(t * 0.5) * 0.05f);
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, SHRIMP_GLOW, -size / 2, -size / 2, 0, 0, size, size, 512, 512, 512, 512, ColorUtil.withAlpha(glow, pulse));
        mat.popMatrix();
        if (m.snowflake.on()) {
            float fx = sx + size * 0.39f - size * 0.05f, fy = sy + size * 0.20f;
            int fs = Math.round(size * 0.24f * (1f + 0.06f * (float) Math.sin(t * 3)));
            Render2D.glow(ctx, fx - fs * 0.3f, fy - fs * 0.3f, fs * 0.6f, fs * 0.6f, fs * 0.3f, fs * 0.6f, ColorUtil.withAlpha(glow, 70));
            mat.pushMatrix();
            mat.translate(fx, fy);
            mat.rotate((float) (t * 0.6));
            ctx.drawTexture(RenderPipelines.GUI_TEXTURED, SNOWFLAKE, -fs / 2, -fs / 2, 0, 0, fs, fs, 256, 256, 256, 256, ColorUtil.lerp(glow, 0xFFFFFFFF, 0.6f));
            mat.popMatrix();
        }
        if (m.snow.on()) {
            long now = System.currentTimeMillis();
            float dt = lastSnow == 0 ? 0 : Math.min(0.1f, (now - lastSnow) / 1000f);
            lastSnow = now;
            for (int i = 0; i < SX.length; i++) {
                if (SV[i] == 0) { SX[i] = (float) Math.random(); SY[i] = (float) Math.random(); SV[i] = 0.01f + (float) Math.random() * 0.03f; }
                SY[i] += SV[i] * dt; SX[i] += (float) Math.sin(t * 0.7 + i) * 0.002f * dt;
                if (SY[i] > 1.02f) { SY[i] = -0.02f; SX[i] = (float) Math.random(); }
                float r = 0.6f + (i % 3) * 0.45f;
                Render2D.circle(ctx, x + SX[i] * w, y + SY[i] * h, r, ColorUtil.withAlpha(ColorUtil.lerp(glow, 0xFFFFFFFF, 0.7f), 90 + (i % 4) * 35));
            }
        }
    }

    private void overlay(DrawContext ctx, Screen s) {
        int w = s.width, h = s.height;
        if (logo.on()) {
            ctx.drawTexture(RenderPipelines.GUI_TEXTURED, KrivetkaTitleScreen.SHRIMP, 8, 8, 0, 0, 20, 20, 64, 64, 64, 64, Theme.accent());
            Render2D.boldText(ctx, "KRIVETKA", 32, 14, 0xFFFFFFFF);
        }
        if (spinner.on()) {
            float t = (System.currentTimeMillis() % 1200) / 1200f;
            int cx = w - 22, cy = h - 22;
            for (int i = 0; i < 10; i++) {
                double a = (t + i / 10.0) * Math.PI * 2;
                int al = 40 + i * 21;
                Render2D.circle(ctx, (float) (cx + Math.cos(a) * 8), (float) (cy + Math.sin(a) * 8), 1.6f + i * 0.08f, ColorUtil.withAlpha(Theme.accent(), Math.min(255, al)));
            }
        }
        if (tips.on()) {
            String t = TIPS[tip % TIPS.length];
            int tw = Render2D.width(t) + 16;
            Render2D.roundRect(ctx, w / 2 - tw / 2, h - 30, tw, 16, 6, 0xA0101018);
            Render2D.centeredText(ctx, t, w / 2, h - 26, Theme.TEXT_DIM, false);
        }
    }
}
