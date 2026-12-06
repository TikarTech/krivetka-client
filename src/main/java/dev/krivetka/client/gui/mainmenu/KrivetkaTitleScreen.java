package dev.krivetka.client.gui.mainmenu;

import dev.krivetka.client.KrivetkaClient;
import dev.krivetka.client.account.AccountManager;
import dev.krivetka.client.config.ConfigManager;
import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.gui.account.AccountScreen;
import dev.krivetka.client.gui.clickgui.ClickGuiScreen;
import dev.krivetka.client.gui.mods.ModsScreen;
import dev.krivetka.client.gui.widget.KButton;
import dev.krivetka.client.gui.widget.Paint;
import dev.krivetka.client.module.ui.MainMenuModule;
import dev.krivetka.client.util.Anim;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public final class KrivetkaTitleScreen extends Screen implements dev.krivetka.client.gui.KrivetkaScreen {
    public static final Identifier SHRIMP = Identifier.of(KrivetkaClient.MOD_ID, "textures/gui/shrimp.png");
    private static final int FLOATERS = 48;
    private static final float[] FX = new float[FLOATERS], FY = new float[FLOATERS], FS = new float[FLOATERS], FV = new float[FLOATERS];
    private static boolean floatersInit;
    private static boolean playedIntro;

    private final List<KButton> menu = new ArrayList<>();
    private final List<Integer> targetX = new ArrayList<>();
    private final Anim intro = new Anim(0);
    private long openedAt;
    private int profileX, profileY, profileW, profileH;

    public KrivetkaTitleScreen() { super(Text.literal("KRIVETKA CLIENT")); }

    @Override protected void init() {
        menu.clear(); targetX.clear();
        openedAt = System.currentTimeMillis();
        if (!MainMenuModule.INSTANCE.animations.on() || playedIntro) intro.set(1); else intro.set(0);
        playedIntro = true;
        int bw = Math.min(180, width / 3), bh = 22, gap = 5;
        MainMenuModule mmod = MainMenuModule.INSTANCE;
        boolean quick = mmod.lastServer.on() && !mmod.lastServerAddress.get().isBlank();
        int count = quick ? 7 : 6;
        // Footer: version line + utility buttons. On narrow windows the version line moves above the buttons.
        footerStacked = width < Render2D.width(versionLine()) + 390;
        int bottomLimit = height - (footerStacked ? 44 : 32);
        int total = count * bh + (count - 1) * gap;
        if (height / 2 - total / 2 + 24 + total > bottomLimit) { bh = 18; gap = 3; total = count * bh + (count - 1) * gap; }
        int top = Math.max(58, Math.min(height / 2 - total / 2 + 24, bottomLimit - total));
        String layout = MainMenuModule.INSTANCE.layout.get();
        int x = switch (layout) { case "Center" -> width / 2 - bw / 2; case "Right" -> width - bw - 40; default -> 40; };
        int row = 0;
        add("Singleplayer", x, top + row++ * (bh + gap), bw, bh, () -> client.setScreen(new SelectWorldScreen(this)));
        add("Multiplayer", x, top + row++ * (bh + gap), bw, bh, () -> client.setScreen(new MultiplayerScreen(this)));
        if (quick) {
            String addr = mmod.lastServerAddress.get();
            String nm = mmod.lastServerName.get().isBlank() ? addr : mmod.lastServerName.get();
            add("Quick join: " + Render2D.ellipsis(nm, bw - 90), x, top + row++ * (bh + gap), bw, bh, () -> {
                if (!net.minecraft.client.network.ServerAddress.isValid(addr)) { dev.krivetka.client.notification.Notifications.error("Quick join", "Saved address is not valid: " + addr); return; }
                net.minecraft.client.gui.screen.multiplayer.ConnectScreen.connect(this, client, net.minecraft.client.network.ServerAddress.parse(addr),
                        new net.minecraft.client.network.ServerInfo(nm, addr, net.minecraft.client.network.ServerInfo.ServerType.OTHER), false, null);
            });
        }
        add("Accounts", x, top + row++ * (bh + gap), bw, bh, () -> client.setScreen(new AccountScreen(this)));
        add("Settings", x, top + row++ * (bh + gap), bw, bh, () -> client.setScreen(new OptionsScreen(this, client.options)));
        add("Mods", x, top + row++ * (bh + gap), bw, bh, () -> client.setScreen(new dev.krivetka.client.gui.mods.ModManagerScreen(this)));
        add("Quit", x, top + row * (bh + gap), bw, bh, () -> client.scheduleStop());

        // Small utility buttons bottom-right
        addDrawableChild(new KButton(width - 92, height - 24, 86, 16, "Client settings", KButton.Style.SECONDARY,
                () -> client.setScreen(dev.krivetka.client.module.ui.ClickGuiModule.create(this))));
        addDrawableChild(new KButton(width - 92, height - 42, 86, 16, "Tools", KButton.Style.GHOST,
                () -> client.setScreen(new dev.krivetka.client.gui.tools.ToolsScreen(this))));
        addDrawableChild(new KButton(width - 184, height - 24, 86, 16, "Vanilla menu", KButton.Style.GHOST, () -> {
            MainMenuModule.INSTANCE.setEnabled(false);
            ConfigManager.markDirty();
            client.setScreen(new TitleScreen());
        }).hint("Switch back to the standard title screen. Re-enable in Client settings > Interface > Main Menu"));
        addDrawableChild(new KButton(width - 276, height - 24, 86, 16, "Layout: " + layout, KButton.Style.GHOST, () -> {
            MainMenuModule.INSTANCE.layout.cycle(1); ConfigManager.markDirty(); clearAndInit();
        }));
        addDrawableChild(new KButton(width - 368, height - 24, 86, 16, "Bg: " + MainMenuModule.INSTANCE.background.get(), KButton.Style.GHOST, () -> {
            MainMenuModule.INSTANCE.background.cycle(1);
            if (MainMenuModule.INSTANCE.background.is("Image") && MainMenuModule.INSTANCE.image.get().isBlank()) MainMenuModule.INSTANCE.background.cycle(1);
            ConfigManager.markDirty(); clearAndInit();
        }));
        addDrawableChild(new KButton(width - 184, height - 42, 86, 16, "Style: " + mmod.style.get(), KButton.Style.GHOST, () -> {
            mmod.style.cycle(1); ConfigManager.markDirty();
        }));
        // music controls (main menu only)
        int my0 = footerStacked ? height - 58 : height - 42;
        addDrawableChild(new KButton(6, my0, 70, 16, "\u266A Music...", KButton.Style.GHOST, () -> mmod.pickMusic.run())
                .hint("Choose an MP3, OGG or WAV file to play on the main menu"));
        if (mmod.music.on() && !mmod.musicFile.get().isBlank()) {
            addDrawableChild(new KButton(80, my0, 56, 16, dev.krivetka.client.sound.MenuMusic.paused() ? "Play" : "Pause", KButton.Style.GHOST, () -> {
                dev.krivetka.client.sound.MenuMusic.togglePause(); clearAndInit();
            }));
            addDrawableChild(new KButton(140, my0, 20, 16, "-", KButton.Style.GHOST, () -> { mmod.musicVolume.set(Math.max(0, mmod.musicVolume.get() - 10)); ConfigManager.markDirty(); }));
            addDrawableChild(new KButton(162, my0, 20, 16, "+", KButton.Style.GHOST, () -> { mmod.musicVolume.set(Math.min(100, mmod.musicVolume.get() + 10)); ConfigManager.markDirty(); }));
            addDrawableChild(new KButton(186, my0, 60, 16, "Default", KButton.Style.GHOST, () -> { mmod.defaultMusic.run(); clearAndInit(); })
                    .hint("Remove the custom track and use the vanilla menu music"));
        }
    }

    private boolean footerStacked;

    private static String versionLine() {
        return "KRIVETKA CLIENT " + KrivetkaClient.version() + "  \u2022  Minecraft " + SharedConstants.getGameVersion().name() + "  \u2022  Fabric";
    }

    private void add(String label, int x, int y, int w, int h, Runnable r) {
        KButton b = addDrawableChild(new KButton(x, y, w, h, label, KButton.Style.MENU, r));
        menu.add(b); targetX.add(x);
    }

    @Override public boolean shouldCloseOnEsc() { return false; }

    /** Notifications go below the profile card (bottom-right holds the utility buttons). */
    @Override public int notificationTop() { return profileY + profileH + 6; }

    @Override public void renderBackground(DrawContext ctx, int mx, int my, float delta) { drawMenuBackground(ctx, width, height); }

    /** Main-menu background, shared by client screens opened without a world. */
    public static void drawMenuBackground(DrawContext ctx, int width, int height) { drawMenuBackground(ctx, width, height, true); }

    public static void drawMenuBackground(DrawContext ctx, int width, int height, boolean particles) {
        MainMenuModule mm = MainMenuModule.INSTANCE;
        net.minecraft.client.MinecraftClient mc = net.minecraft.client.MinecraftClient.getInstance();
        int dimA = Math.round(255 * mm.dim.f() / 100f);
        switch (mm.background.get()) {
            case "Panorama" -> { mc.gameRenderer.getRotatingPanoramaRenderer().render(ctx, width, height, true); ctx.fillGradient(0, 0, width, height, ColorUtil.withAlpha(0, dimA / 2), ColorUtil.withAlpha(0x07070B, dimA)); }
            case "Solid" -> ctx.fill(0, 0, width, height, mm.bgBottom.argb() | 0xFF000000);
            case "Shader" -> {
                int[] c = mm.shaderColors();
                dev.krivetka.client.render.ProcBg.draw(ctx, 0, 0, width, height, dev.krivetka.client.render.ProcBg.index(mm.shader.get()), c[0], c[1], c[2],
                        mm.shScale.f(), mm.shSpeed.f(), mm.shLine.f(), mm.shIntensity.f());
            }
            case "Video" -> {
                ctx.fill(0, 0, width, height, 0xFF07070B);
                java.nio.file.Path vp = mm.videoPath();
                if (vp != null) {
                    var pl = dev.krivetka.client.media.VideoPlayer.open(vp, 960, true);
                    net.minecraft.util.Identifier tex = pl.texture();
                    if (tex != null) {
                        float s = Math.max(width / (float) pl.width(), height / (float) pl.height());
                        int dw = Math.round(pl.width() * s), dh = Math.round(pl.height() * s);
                        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, tex, (width - dw) / 2, (height - dh) / 2, 0, 0, dw, dh, pl.width(), pl.height(), pl.width(), pl.height(), 0xFFFFFFFF);
                    } else Render2D.centeredText(ctx, pl.error() != null ? pl.error() : "Loading video...", width / 2, height - 30, 0xFFB8B8C8, false);
                } else Render2D.centeredText(ctx, "Choose a video in Main Menu settings", width / 2, height - 30, 0xFFB8B8C8, false);
                ctx.fillGradient(0, 0, width, height, ColorUtil.withAlpha(0, dimA / 2), ColorUtil.withAlpha(0x07070B, dimA));
            }
            case "Image" -> {
                ctx.fill(0, 0, width, height, 0xFF07070B);
                dev.krivetka.client.util.ImageFiles.Img img = dev.krivetka.client.util.ImageFiles.get(mm.imagePath());
                if (img != null) {
                    float s = Math.max(width / (float) img.w(), height / (float) img.h());
                    int dw = Math.round(img.w() * s), dh = Math.round(img.h() * s);
                    ctx.drawTexture(RenderPipelines.GUI_TEXTURED, img.id(), (width - dw) / 2, (height - dh) / 2, 0, 0, dw, dh, img.w(), img.h(), img.w(), img.h(), 0xFFFFFFFF);
                }
                ctx.fillGradient(0, 0, width, height, ColorUtil.withAlpha(0, dimA / 2), ColorUtil.withAlpha(0x07070B, dimA));
            }
            case "Animated" -> {
                ctx.fillGradient(0, 0, width, height, mm.bgTop.argb() | 0xFF000000, mm.bgBottom.argb() | 0xFF000000);
                double time = System.currentTimeMillis() / 1000.0;
                for (int i = 0; i < 6; i++) {
                    double ph = i * 1.9;
                    float cx = (float) (width * (0.5 + 0.42 * Math.sin(time * 0.17 + ph)));
                    float cy = (float) (height * (0.5 + 0.40 * Math.cos(time * 0.13 + ph * 1.3)));
                    float r = Math.min(width, height) * (0.25f + 0.05f * i);
                    Render2D.glow(ctx, cx - r / 2, cy - r / 2, r, r, r / 2, r * 0.7f, ColorUtil.withAlpha(i % 2 == 0 ? Theme.accent() : Theme.accent2(), 38));
                }
                // slow waves along the bottom
                for (int x = 0; x < width; x += 3) {
                    double y1 = height * 0.78 + Math.sin(x / 60.0 + time * 0.8) * 10 + Math.sin(x / 23.0 + time * 1.3) * 4;
                    ctx.fill(x, (int) y1, x + 3, height, ColorUtil.withAlpha(Theme.accent(), 14));
                }
            }
            default -> {
                ctx.fillGradient(0, 0, width, height, mm.bgTop.argb() | 0xFF000000, mm.bgBottom.argb() | 0xFF000000);
                float t = (System.currentTimeMillis() % 12000L) / 12000f;
                int gx = (int) (width * (0.75 + 0.1 * Math.sin(t * Math.PI * 2)));
                for (int i = 0; i < 10; i++) {
                    int r = 30 + i * 18;
                    Render2D.roundRect(ctx, gx - r, height / 3 - r, r * 2, r * 2, 8, ColorUtil.withAlpha(Theme.accent(), 5));
                }
            }
        }
        if (particles && !mm.background.is("Video")) dev.krivetka.client.media.VideoPlayer.closeOthers(null);
        if (particles && mm.floaters.on()) drawFloaters(ctx, width, height);
    }

    private static long lastFloat = System.nanoTime();

    private static void drawFloaters(DrawContext ctx, int width, int height) {
        if (!floatersInit) {
            var rnd = new java.util.Random(7);
            for (int i = 0; i < FLOATERS; i++) { FX[i] = rnd.nextFloat(); FY[i] = rnd.nextFloat(); FS[i] = 1 + rnd.nextInt(2); FV[i] = 0.003f + rnd.nextFloat() * 0.009f; }
            floatersInit = true;
        }
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - lastFloat) / 1e9f);
        lastFloat = now;
        for (int i = 0; i < FLOATERS; i++) {
            FY[i] -= FV[i] * dt;
            if (FY[i] < -0.02f) { FY[i] = 1.02f; }
            int x = (int) (FX[i] * width), y = (int) (FY[i] * height), s = (int) FS[i];
            int a = 40 + (int) (60 * Math.abs(Math.sin((System.currentTimeMillis() / 1000.0) + i)));
            ctx.fill(x, y, x + s, y + s, ColorUtil.withAlpha(i % 3 == 0 ? Theme.accent2() : Theme.accent(), a));
        }
    }

    @Override public void render(DrawContext ctx, int mx, int my, float delta) {
        boolean anim = MainMenuModule.INSTANCE.animations.on();
        float p = anim ? intro.update(1, 3.5f) : 1f;
        long since = System.currentTimeMillis() - openedAt;

        // Buttons slide in with stagger.
        for (int i = 0; i < menu.size(); i++) {
            float local = anim ? Math.max(0, Math.min(1, (since - i * 55L) / 350f)) : 1f;
            float e = 1 - (1 - local) * (1 - local) * (1 - local);
            KButton b = menu.get(i);
            b.setRenderOffset(-Math.round((1 - e) * 30));
        }

        // Logo
        String layout = MainMenuModule.INSTANCE.layout.get();
        int bx = targetX.isEmpty() ? 40 : targetX.get(0);
        int bw = menu.isEmpty() ? 180 : menu.get(0).getWidth();
        float scale = width < 500 ? 2.2f : 3.2f;
        int lw = Paint.logoWidth(scale) + 30;
        int lx = switch (layout) { case "Center" -> width / 2 - lw / 2; case "Right" -> bx + bw - lw; default -> bx; };
        int ly = menu.isEmpty() ? 40 : menu.get(0).getY() - Math.round(10 * scale) - 26;
        int iconSize = Math.round(9 * scale);
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, SHRIMP, lx, ly - 2, 0, 0, iconSize + 4, iconSize + 4, 64, 64, 64, 64, ColorUtil.mulAlpha(Theme.accent(), p));
        Paint.logo(ctx, lx + iconSize + 10, ly + 2, scale, p);
        Render2D.text(ctx, "Visual client for Minecraft " + SharedConstants.getGameVersion().name(), lx + iconSize + 10, ly + Math.round(9 * scale) + 6,
                ColorUtil.mulAlpha(Theme.TEXT_DIM, p), false);

        super.render(ctx, mx, my, delta);

        drawProfile(ctx, mx, my);

        Render2D.text(ctx, versionLine(), 6, footerStacked ? height - 36 : height - 12, Theme.TEXT_FAINT, false);
        MainMenuModule mmod = MainMenuModule.INSTANCE;
        if (mmod.clock.on()) {
            String t = java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"));
            String d = java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("EEEE, d MMMM", java.util.Locale.forLanguageTag(client.options.language.replace('_', '-'))));
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().translate(width / 2f, 14);
            ctx.getMatrices().scale(2f, 2f);
            Render2D.centeredText(ctx, t, 0, 0, ColorUtil.withAlpha(Theme.TEXT, 220), true);
            ctx.getMatrices().popMatrix();
            Render2D.centeredText(ctx, d, width / 2, 34, Theme.TEXT_FAINT, false);
        }
        if (mmod.music.on() && !mmod.musicFile.get().isBlank()) {
            int my0 = footerStacked ? height - 58 : height - 42;
            String tn = dev.krivetka.client.sound.MenuMusic.trackName();
            String st = tn == null ? "Loading..." : (dev.krivetka.client.sound.MenuMusic.active() ? "\u266B " : "\u23F8 ") + tn + "  " + mmod.musicVolume.i() + "%";
            Render2D.text(ctx, Render2D.ellipsis(st, 260), 8, my0 - 11, Theme.TEXT_DIM, false);
            var clip = dev.krivetka.client.sound.MenuMusic.clip();
            if (clip != null && clip.playing()) {
                float[] b = clip.bands();
                for (int i = 0; i < b.length; i++) {
                    int bhh = 1 + Math.round(b[i] * 10);
                    ctx.fill(250 + i * 3, my0 + 14 - bhh, 252 + i * 3, my0 + 14, ColorUtil.withAlpha(Theme.accent(), 200));
                }
            }
        }

        for (var child : children()) {
            if (child instanceof KButton k && k.isHovered() && k.hint() != null) {
                int tw = Render2D.width(k.hint());
                int tx = Math.max(4, Math.min(width - tw - 12, mx - tw / 2));
                Render2D.roundRect(ctx, tx, k.getY() - 18, tw + 8, 14, 3, 0xF0141419);
                Render2D.text(ctx, k.hint(), tx + 4, k.getY() - 15, Theme.TEXT_DIM, false);
            }
        }
    }

    private void drawProfile(DrawContext ctx, int mx, int my) {
        String name = client.getSession().getUsername();
        String tag = AccountManager.usingOffline() ? "Offline profile" : "Launcher account";
        int w = Math.max(Render2D.width(name), Render2D.width(tag)) + 40;
        profileW = w; profileH = 28; profileX = width - w - 8; profileY = 8;
        boolean hov = Render2D.hovered(mx, my, profileX, profileY, profileW, profileH);
        Render2D.roundRect(ctx, profileX, profileY, w, profileH, Theme.radius(), hov ? 0xE624242F : 0xC8141419);
        var skin = DefaultSkinHelper.getSkinTextures(client.getSession().getUuidOrNull() == null
                ? net.minecraft.util.Uuids.getOfflinePlayerUuid(name) : client.getSession().getUuidOrNull());
        PlayerSkinDrawer.draw(ctx, skin, profileX + 6, profileY + 6, 16);
        Render2D.text(ctx, name, profileX + 28, profileY + 5, Theme.TEXT, false);
        Render2D.text(ctx, tag, profileX + 28, profileY + 16, hov ? Theme.accent() : Theme.TEXT_FAINT, false);
    }

    @Override public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() == 0 && Render2D.hovered(click.x(), click.y(), profileX, profileY, profileW, profileH)) {
            client.setScreen(new AccountScreen(this));
            return true;
        }
        return super.mouseClicked(click, doubled);
    }
}
