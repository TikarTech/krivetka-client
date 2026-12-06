package dev.krivetka.client.sound;

import dev.krivetka.client.module.ui.SoundsModule;
import dev.krivetka.client.module.ui.SoundsModule.SoundEvent;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;

/** Plays the client's sounds according to the Sound Studio. */
public final class Sounds {
    private Sounds() {}
    /** Counter for tests. */
    public static int played;
    public static String lastEvent = "";
    private static long lastClick;
    private static final java.util.Map<String, Long> LAST = new java.util.HashMap<>();

    private static SoundsModule m() { return SoundsModule.INSTANCE; }

    public static net.minecraft.sound.SoundEvent event(String name) {
        return switch (name) {
            case "Click" -> SoundEvents.UI_BUTTON_CLICK.value();
            case "Soft click", "Hat" -> SoundEvents.BLOCK_NOTE_BLOCK_HAT.value();
            case "Pling" -> SoundEvents.BLOCK_NOTE_BLOCK_PLING.value();
            case "Bell" -> SoundEvents.BLOCK_NOTE_BLOCK_BELL.value();
            case "Chime" -> SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value();
            case "Bass" -> SoundEvents.BLOCK_NOTE_BLOCK_BASS.value();
            case "Orb" -> SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP;
            case "Amethyst" -> SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME;
            case "Level up" -> SoundEvents.ENTITY_PLAYER_LEVELUP;
            case "Harp" -> SoundEvents.BLOCK_NOTE_BLOCK_HARP.value();
            case "Flute" -> SoundEvents.BLOCK_NOTE_BLOCK_FLUTE.value();
            case "Xylophone" -> SoundEvents.BLOCK_NOTE_BLOCK_XYLOPHONE.value();
            case "Iron xylophone" -> SoundEvents.BLOCK_NOTE_BLOCK_IRON_XYLOPHONE.value();
            case "Cow bell" -> SoundEvents.BLOCK_NOTE_BLOCK_COW_BELL.value();
            case "Didgeridoo" -> SoundEvents.BLOCK_NOTE_BLOCK_DIDGERIDOO.value();
            case "Banjo" -> SoundEvents.BLOCK_NOTE_BLOCK_BANJO.value();
            case "Bit" -> SoundEvents.BLOCK_NOTE_BLOCK_BIT.value();
            case "Guitar" -> SoundEvents.BLOCK_NOTE_BLOCK_GUITAR.value();
            case "Snare" -> SoundEvents.BLOCK_NOTE_BLOCK_SNARE.value();
            case "Bass drum" -> SoundEvents.BLOCK_NOTE_BLOCK_BASEDRUM.value();
            case "Wood button" -> SoundEvents.BLOCK_WOODEN_BUTTON_CLICK_ON;
            case "Lever" -> SoundEvents.BLOCK_LEVER_CLICK;
            case "Pop" -> SoundEvents.ENTITY_ITEM_PICKUP;
            case "Bubble" -> SoundEvents.BLOCK_BUBBLE_COLUMN_BUBBLE_POP;
            case "Anvil" -> SoundEvents.BLOCK_ANVIL_LAND;
            case "Bell (big)" -> SoundEvents.BLOCK_BELL_USE;
            case "Totem" -> SoundEvents.ITEM_TOTEM_USE;
            case "Shrimp chirp" -> SoundEvents.ENTITY_SALMON_FLOP;
            default -> SoundEvents.UI_BUTTON_CLICK.value();
        };
    }

    public static void play(net.minecraft.sound.SoundEvent e, float pitch, float volume) {
        if (volume <= 0.001f) return;
        try {
            MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.ui(e, pitch, Math.min(1f, volume)));
            played++;
        } catch (Throwable ignored) { }
    }

    private static float master() { return m() == null || !m().isEnabled() ? 0 : m().master.f() / 100f; }

    /** Effective volume of an event (master × category × event). */
    public static float volume(SoundEvent e) { return master() * e.categoryVolume().f() / 100f * e.volume.f() / 100f; }

    /** Plays an event if it is enabled (with a short anti-spam window). */
    public static void fire(SoundEvent e) { fire(e, 1f); }
    public static void fire(SoundEvent e, float gain) {
        if (e == null || m() == null || !m().isEnabled() || !e.on.on()) return;
        long now = System.currentTimeMillis();
        Long last = LAST.get(e.key);
        if (last != null && now - last < 45) return;
        LAST.put(e.key, now);
        emit(e, volume(e) * gain);
    }

    /** Plays an event regardless of its on/off switch (Preview button). */
    public static void preview(SoundEvent e) { emit(e, Math.max(0.25f, volume(e))); }

    private static void emit(SoundEvent e, float v) {
        lastEvent = e.key;
        if (e.sound.is(SoundsModule.CUSTOM)) {
            AudioClip c = e.clip();
            if (c != null) { c.stop(); c.play(v, false); played++; return; }
            play(event(e.defSound), e.pitch.f(), v * 0.5f);
            return;
        }
        play(event(e.sound.get()), e.pitch.f(), v * 0.5f);
    }

    /** Click on a client control. */
    public static void click() {
        if (m() == null) return;
        long now = System.currentTimeMillis();
        if (now - lastClick < 40) return;
        lastClick = now;
        fire(m().ui, 0.9f);
    }

    public static void openMenu() { if (m() != null) fire(m().open); }

    public static void toggle(boolean on) { if (m() != null) fire(on ? m().moduleOn : m().moduleOff); }

    public static void notify(boolean warning) { if (m() != null) fire(warning ? m().warn : m().info, 0.9f); }

    /** Alert from a warning module (low health, durability ...). */
    public static void alert(net.minecraft.sound.SoundEvent e, float pitch) {
        if (m() == null || !m().isEnabled() || !m().alert.on.on()) return;
        if (m().alertOriginal.on()) play(e, pitch, volume(m().alert));
        else fire(m().alert);
    }
}
