package dev.krivetka.client.module.ui;

import dev.krivetka.client.config.ConfigManager;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.notification.Notifications;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.sound.MenuMusic;
import dev.krivetka.client.util.FileDialogs;
import dev.krivetka.client.util.ImageFiles;
import java.nio.file.Path;

public final class MainMenuModule extends Module {
    public static MainMenuModule INSTANCE;
    public final ModeSetting background = mode("background", "Background", "Main menu background", "Shader", "Shader", "Gradient", "Animated", "Panorama", "Solid", "Image", "Video");
    public final ModeSetting shader = mode("shader", "Shader style", "Animated GLSL background", "Topography", dev.krivetka.client.render.ProcBg.STYLES).visibleWhen(() -> background.is("Shader"));
    public final ActionSetting gallery = action("gallery", "Background gallery...", "Pick a background with live previews", MainMenuModule::openGallery);
    public final BoolSetting styleColors = bool("style_colors", "Style colours", "Use the recommended colours of the style (off = your colours)", true).visibleWhen(() -> background.is("Shader"));
    public final ColorSetting shColor1 = color("sh_color1", "Line colour", "Main colour of lines / light", 0xFFE9E4DA).visibleWhen(() -> background.is("Shader") && !styleColors.on());
    public final ColorSetting shColor2 = color("sh_color2", "Second colour", "Second colour of the gradient", 0xFFFFB38A).visibleWhen(() -> background.is("Shader") && !styleColors.on());
    public final ColorSetting shColor3 = color("sh_color3", "Background colour", "Base colour behind the lines", 0xFF16181D).visibleWhen(() -> background.is("Shader") && !styleColors.on());
    public final NumberSetting shScale = num("sh_scale", "Scale", "Zoom of the pattern", 0, -1, 1, 0.05).visibleWhen(() -> background.is("Shader"));
    public final NumberSetting shSpeed = num("sh_speed", "Speed", "Animation speed", 0, -1, 1, 0.05).visibleWhen(() -> background.is("Shader"));
    public final NumberSetting shLine = num("sh_line", "Line width", "Thickness of lines", 0.15, 0, 1, 0.05).visibleWhen(() -> background.is("Shader"));
    public final NumberSetting shIntensity = num("sh_intensity", "Brightness", "Brightness of the effect", 1, 0.2, 2, 0.05).visibleWhen(() -> background.is("Shader"));
    public final TextSetting video = text("video", "Background video", "MP4 / MKV / MOV / AVI / WEBM file (needs FFmpeg)", "", 512).visibleWhen(() -> background.is("Video"));
    public final ActionSetting pickVideo = action("pick_video", "Choose video...", "Select a video for the menu background (decoded by FFmpeg)", () ->
            FileDialogs.openFile("Main menu video", null, dev.krivetka.client.media.VideoPlayer.PATTERNS, "Video (MP4, MKV, MOV, AVI, WEBM)", p -> {
                if (dev.krivetka.client.media.VideoPlayer.ffmpeg() == null) Notifications.error("FFmpeg not found", dev.krivetka.client.media.VideoPlayer.unavailableMessage());
                video.set(p.toAbsolutePath().toString()); background.set("Video"); ConfigManager.markDirty();
            })).visibleWhen(() -> background.is("Video"));
    public final ColorSetting bgTop = color("bg_top", "Gradient top", "Top background color", 0xFF1A1020);
    public final ColorSetting bgBottom = color("bg_bottom", "Gradient bottom", "Bottom background color", 0xFF07070B);
    public final TextSetting image = text("image", "Background image", "Image file used by the Image background (PNG/JPG/BMP/TGA/GIF)", "", 512);
    public final ActionSetting pickImage = action("pick_image", "Choose image...", "Select an image file for the menu background", () ->
            FileDialogs.openFile("Main menu background", null, ImageFiles.PATTERNS, "Images", p -> {
                String err = ImageFiles.check(p);
                if (err != null) { Notifications.error("Image not loaded", err); return; }
                image.set(p.toAbsolutePath().toString()); background.set("Image"); ConfigManager.markDirty();
            }));
    public final NumberSetting dim = num("dim", "Background dim", "Darkening over images and panorama", 45, 0, 90, 5, "%");
    public final ModeSetting layout = mode("layout", "Layout", "Button placement", "Left", "Left", "Center", "Right");
    public final ModeSetting style = mode("style", "Button style", "Look of the main buttons", "Cards", "Cards", "Minimal", "Classic");
    public final BoolSetting animations = bool("animations", "Animations", "Intro and hover animations", true);
    public final BoolSetting floaters = bool("floaters", "Ambient particles", "Floating light particles on the background", true);
    public final BoolSetting clock = bool("clock", "Clock", "Show the current time on the main menu", true);
    public final BoolSetting lastServer = bool("last_server", "Quick join", "Show a button to rejoin the last server", true);
    public final TextSetting lastServerAddress = add(new TextSetting("last_server_address", "Last server", "", "", 256)).visibleWhen(() -> false);
    public final TextSetting lastServerName = add(new TextSetting("last_server_name", "Last server name", "", "", 128)).visibleWhen(() -> false);

    public final BoolSetting music = bool("music", "Custom music", "Play your own track on the main menu instead of the vanilla music", false);
    public final TextSetting musicFile = text("music_file", "Music file", "MP3, OGG or WAV file played on the main menu", "", 512);
    public final ActionSetting pickMusic = action("pick_music", "Choose music...", "Select an MP3, OGG or WAV file", () ->
            FileDialogs.openFile("Main menu music", null, new String[]{"*.mp3", "*.ogg", "*.wav"}, "Audio (MP3, OGG, WAV)", p -> {
                musicFile.set(p.toAbsolutePath().toString()); music.set(true); ConfigManager.markDirty(); MenuMusic.reload();
            }));
    public final NumberSetting musicVolume = num("music_volume", "Music volume", "Volume of the custom menu track", 60, 0, 100, 5, "%");
    public final BoolSetting musicLoop = bool("music_loop", "Loop", "Repeat the track", true);
    public final ActionSetting stopMusic = action("stop_music", "Stop / play", "Pause or resume the custom track", MenuMusic::togglePause);
    public final ActionSetting defaultMusic = action("default_music", "Use default music", "Remove the custom track and return to vanilla menu music", () -> {
        music.set(false); musicFile.set(""); ConfigManager.markDirty(); MenuMusic.reload();
    });

    public MainMenuModule() {
        super("main_menu", "Main Menu", "KRIVETKA main menu with backgrounds and custom music. Disable to use the vanilla title screen", Category.INTERFACE, true);
        INSTANCE = this;
    }

    public int[] shaderColors() {
        if (styleColors.on()) return dev.krivetka.client.render.ProcBg.DEFAULTS[dev.krivetka.client.render.ProcBg.index(shader.get())];
        return new int[]{shColor1.argb() | 0xFF000000, shColor2.argb(), shColor3.argb()};
    }

    public static void openGallery() {
        MainMenuModule m = INSTANCE;
        var mc = net.minecraft.client.MinecraftClient.getInstance();
        java.util.List<String> opts = new java.util.ArrayList<>(java.util.List.of(dev.krivetka.client.render.ProcBg.STYLES));
        opts.addAll(java.util.List.of("Gradient", "Animated", "Panorama", "Solid", "Image", "Video"));
        dev.krivetka.client.gui.kit.GalleryScreen.open(new dev.krivetka.client.gui.kit.GalleryScreen("Menu backgrounds", mc.currentScreen, opts,
                () -> m.background.is("Shader") ? m.shader.get() : m.background.get(),
                o -> { if (java.util.Arrays.asList(dev.krivetka.client.render.ProcBg.STYLES).contains(o)) { m.background.set("Shader"); m.shader.set(o); } else m.background.set(o); },
                (ctx, o, x, y, w, h) -> {
                    int i = java.util.Arrays.asList(dev.krivetka.client.render.ProcBg.STYLES).indexOf(o);
                    if (i >= 0) {
                        int[] c = m.styleColors.on() || !(m.background.is("Shader") && m.shader.is(o)) ? dev.krivetka.client.render.ProcBg.DEFAULTS[i] : m.shaderColors();
                        dev.krivetka.client.render.ProcBg.draw(ctx, x, y, w, h, i, c[0], c[1], c[2], m.shScale.f() - 0.6f, m.shSpeed.f(), 0.1f, m.shIntensity.f());
                    } else {
                        String keep = m.background.get();
                        m.background.set(o);
                        ctx.enableScissor(x, y, x + w, y + h);
                        var mat = ctx.getMatrices(); mat.pushMatrix(); mat.translate(x, y); mat.scale(w / (float) Math.max(1, mc.getWindow().getScaledWidth()), h / (float) Math.max(1, mc.getWindow().getScaledHeight()));
                        try { dev.krivetka.client.gui.mainmenu.KrivetkaTitleScreen.drawMenuBackground(ctx, mc.getWindow().getScaledWidth(), mc.getWindow().getScaledHeight(), false); } finally { mat.popMatrix(); ctx.disableScissor(); m.background.set(keep); }
                    }
                }, m, null, "live GLSL backgrounds — click a tile to apply"));
    }

    public Path videoPath() {
        try { return video.get().isBlank() ? null : Path.of(video.get()); } catch (Exception e) { return null; }
    }

    public Path imagePath() {
        try { return image.get().isBlank() ? null : Path.of(image.get()); } catch (Exception e) { return null; }
    }
}
