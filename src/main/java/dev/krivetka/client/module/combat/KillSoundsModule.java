package dev.krivetka.client.module.combat;

import dev.krivetka.client.config.ConfigManager;
import dev.krivetka.client.events.GameEvents;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.notification.Notifications;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.sound.AudioClip;
import dev.krivetka.client.sound.Sounds;
import dev.krivetka.client.util.FileDialogs;
import java.nio.file.Path;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundEvents;

/** Kill Sounds: built-in or your own OGG/WAV file when an entity you hit recently dies. */
public final class KillSoundsModule extends Module implements GameEvents.Listener {
    private final ModeSetting sound = mode("sound", "Sound", "Sound to play", "Orb", "Orb", "Level up", "Anvil", "Bell", "Pling", "Custom file");
    private final TextSetting file = text("file", "Custom file", "MP3, OGG or WAV file", "", 512).visibleWhen(() -> sound.is("Custom file"));
    public final ActionSetting pick = action("pick", "Choose file...", "Select a custom kill sound", () ->
            FileDialogs.openFile("Kill sound", null, new String[]{"*.mp3", "*.ogg", "*.wav"}, "Audio (MP3, OGG, WAV)", p -> {
                file.set(p.toAbsolutePath().toString()); sound.set("Custom file"); ConfigManager.markDirty(); release(); test();
            }));
    private final NumberSetting volume = num("volume", "Volume", "", 80, 0, 100, 5, "%");
    private final NumberSetting pitch = num("pitch", "Pitch", "Pitch of built-in sounds", 1, 0.5, 2, 0.05);
    private final ModeSetting targets = mode("targets", "Targets", "Which kills play the sound", "All", "All", "Players", "Mobs");
    private final BoolSetting message = bool("message", "Notification", "Show a kill notification", false);
    public final ActionSetting testAction = action("test", "Test sound", "Play the selected sound", this::test);
    private AudioClip clip;
    private String clipFile = "";
    public int played;

    public KillSoundsModule() { super("kill_sounds", "Kill Sounds", "Plays a sound when you get a kill", Category.COMBAT_VISUALS, false); }

    private void release() { if (clip != null) clip.close(); clip = null; clipFile = ""; }
    @Override protected void onDisable() { release(); }

    @Override public void onKill(LivingEntity e) {
        boolean player = e instanceof PlayerEntity;
        if (targets.is("Players") && !player || targets.is("Mobs") && player) return;
        test();
        if (message.on()) Notifications.push("Kill", e.getName().getString(), Notifications.Kind.SUCCESS, "Combat");
    }

    public void test() {
        played++;
        float v = volume.f() / 100f;
        switch (sound.get()) {
            case "Custom file" -> {
                String f = file.get();
                if (f.isBlank()) { Notifications.warn("Kill sound", "Choose a sound file first"); return; }
                if (!f.equals(clipFile)) {
                    release();
                    try { clip = AudioClip.load(Path.of(f)); clipFile = f; }
                    catch (Exception ex) { Notifications.error("Kill sound not loaded", ex.getMessage()); sound.set("Orb"); return; }
                }
                clip.play(v, false);
            }
            case "Level up" -> Sounds.play(SoundEvents.ENTITY_PLAYER_LEVELUP, pitch.f(), v);
            case "Anvil" -> Sounds.play(SoundEvents.BLOCK_ANVIL_LAND, pitch.f(), v);
            case "Bell" -> Sounds.play(SoundEvents.BLOCK_BELL_USE, pitch.f(), v);
            case "Pling" -> Sounds.play(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), pitch.f(), v);
            default -> Sounds.play(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, pitch.f(), v);
        }
    }
}
