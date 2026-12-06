package dev.krivetka.client.sound;

import dev.krivetka.client.module.ui.MainMenuModule;
import dev.krivetka.client.notification.Notifications;
import java.nio.file.Path;
import net.minecraft.client.MinecraftClient;

/** Custom main-menu track. Plays only while no world is loaded; stops automatically on join. */
public final class MenuMusic {
    private static AudioClip clip;
    private static String loadedFile = "";
    private static String failedFile = "";
    private static boolean paused, wasPlaying;

    private MenuMusic() {}

    public static void reload() { MinecraftClient.getInstance().execute(() -> { release(); failedFile = ""; paused = false; }); }
    public static void togglePause() { paused = !paused; if (paused && clip != null) clip.stop(); }
    public static boolean paused() { return paused; }
    public static AudioClip clip() { return clip; }
    public static boolean active() { return clip != null && clip.playing(); }
    public static String trackName() { return clip == null ? null : clip.name; }

    private static void release() { if (clip != null) clip.close(); clip = null; loadedFile = ""; wasPlaying = false; }

    public static void tick(MinecraftClient mc) {
        MainMenuModule m = MainMenuModule.INSTANCE;
        boolean want = m != null && m.isEnabled() && m.music.on() && !m.musicFile.get().isBlank() && mc.world == null && !paused;
        if (!want) {
            if (clip != null && clip.playing()) clip.stop();
            if (mc.world != null || m == null || !m.music.on()) wasPlaying = false;
            return;
        }
        String file = m.musicFile.get();
        if (!file.equals(loadedFile)) {
            release();
            if (file.equals(failedFile)) return;
            try { clip = AudioClip.load(Path.of(file)); loadedFile = file; }
            catch (Exception e) {
                failedFile = file;
                Notifications.error("Menu music not loaded", e.getMessage() == null ? e.toString() : e.getMessage());
                return;
            }
        }
        float vol = m.musicVolume.f() / 100f;
        if (!clip.playing()) {
            if (!wasPlaying || m.musicLoop.on()) { clip.play(vol, m.musicLoop.on()); wasPlaying = true; }
        } else clip.setVolume(vol);
        // keep the vanilla menu music silent while the custom track plays
        if (clip.playing()) mc.getMusicTracker().stop();
    }
}
