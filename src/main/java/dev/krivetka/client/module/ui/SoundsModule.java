package dev.krivetka.client.module.ui;

import dev.krivetka.client.config.ConfigManager;
import dev.krivetka.client.events.GameEvents;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.notification.Notifications;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.sound.AudioClip;
import dev.krivetka.client.sound.Sounds;
import dev.krivetka.client.util.FileDialogs;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;

/**
 * Sound Studio (2.2): every client event has its own sound (built-in or your own MP3 / OGG / WAV), volume, pitch, preview and reset.
 * Events are grouped in categories (Interface, Notifications, Combat, World) with a volume per category and a master volume.
 */
public final class SoundsModule extends Module implements GameEvents.Listener {
    public static SoundsModule INSTANCE;
    public static final String CUSTOM = "Custom file";
    public static final String[] SOUNDS = {"Click", "Soft click", "Pling", "Bell", "Chime", "Hat", "Bass", "Orb", "Amethyst", "Level up",
            "Harp", "Flute", "Xylophone", "Iron xylophone", "Cow bell", "Didgeridoo", "Banjo", "Bit", "Guitar", "Snare", "Bass drum",
            "Wood button", "Lever", "Pop", "Bubble", "Anvil", "Bell (big)", "Totem", "Shrimp chirp", CUSTOM};
    public static final String[] CATEGORIES = {"Interface", "Notifications", "Combat", "World"};

    /** One configurable sound event. */
    public final class SoundEvent {
        public final String key, name, category, defSound; public final double defPitch;
        public final BoolSetting on; public final ModeSetting sound; public final TextSetting file; public final NumberSetting volume, pitch;
        AudioClip clip; String clipFile = "";
        SoundEvent(String key, String name, String cat, String desc, String def, double defPitch, boolean enabled) {
            this.key = key; this.name = name; category = cat; defSound = def; this.defPitch = defPitch;
            java.util.function.BooleanSupplier vis = () -> edit.is(name);
            on = bool(key + "_on", name + ": enabled", desc, enabled).visibleWhen(vis);
            sound = mode(key + "_sound", name + ": sound", "Built-in sound or your own file", def, SOUNDS).visibleWhen(vis);
            file = text(key + "_file", name + ": file", "MP3, OGG or WAV file", "", 512).visibleWhen(() -> vis.getAsBoolean() && sound.is(CUSTOM));
            action(key + "_pick", name + ": choose file...", "Select an MP3, OGG or WAV file for this event", () -> pickFor(this)).visibleWhen(vis);
            volume = num(key + "_volume", name + ": volume", "", 100, 0, 200, 5, "%").visibleWhen(vis);
            pitch = num(key + "_pitch", name + ": pitch", "Pitch of built-in sounds", defPitch, 0.5, 2, 0.05).visibleWhen(vis);
            action(key + "_preview", name + ": preview", "Play this sound now", () -> Sounds.preview(this)).visibleWhen(vis);
            action(key + "_reset", name + ": reset", "Restore the default sound, volume and pitch", () -> reset(this)).visibleWhen(vis);
        }
        public AudioClip clip() {
            String f = file.get();
            if (f.isBlank()) return null;
            if (!f.equals(clipFile)) {
                release();
                try { clip = AudioClip.load(Path.of(f)); clipFile = f; }
                catch (Exception ex) { Notifications.error("Sound not loaded", name + ": " + ex.getMessage()); clipFile = f; clip = null; }
            }
            return clip;
        }
        void release() { if (clip != null) clip.close(); clip = null; clipFile = ""; }
        public NumberSetting categoryVolume() { return catVolume.get(category); }
    }

    public final NumberSetting master = num("master", "Master volume", "Volume of all client sounds", 70, 0, 100, 5, "%");
    public final Map<String, NumberSetting> catVolume = new LinkedHashMap<>();
    {
        for (String c : CATEGORIES) catVolume.put(c, num("vol_" + c.toLowerCase(java.util.Locale.ROOT), c + " volume", "Volume of the " + c.toLowerCase(java.util.Locale.ROOT) + " sound category", c.equals("World") ? 60 : 100, 0, 100, 5, "%"));
    }
    public final List<SoundEvent> events = new ArrayList<>();
    private static final String[] EVENT_NAMES = {"Interface click", "Menu open", "Module on", "Module off", "Info notification", "Warning notification",
            "Alert", "Hit", "Critical hit", "Totem pop", "Item pickup", "World join"};
    public final ModeSetting edit = mode("edit", "Edit sound for", "Pick an event to change its sound, volume and pitch", EVENT_NAMES[0], EVENT_NAMES);
    public final SoundEvent ui = ev("ui", EVENT_NAMES[0], "Interface", "Clicks on buttons and controls in client menus", "Soft click", 1.6, true);
    public final SoundEvent open = ev("open", EVENT_NAMES[1], "Interface", "Opening the ClickGUI and client screens", "Amethyst", 1.3, true);
    public final SoundEvent moduleOn = ev("module_on", EVENT_NAMES[2], "Interface", "A module is switched on", "Pling", 1.5, true);
    public final SoundEvent moduleOff = ev("module_off", EVENT_NAMES[3], "Interface", "A module is switched off", "Bass", 0.9, true);
    public final SoundEvent info = ev("info", EVENT_NAMES[4], "Notifications", "Client notifications", "Chime", 1.4, true);
    public final SoundEvent warn = ev("warn", EVENT_NAMES[5], "Notifications", "Warnings and errors", "Bell", 0.8, true);
    public final SoundEvent alert = ev("alert", EVENT_NAMES[6], "Notifications", "Low health, durability, TNT, projectile and similar warnings (Original = module's own sound)", "Pling", 1.0, true);
    public final SoundEvent hit = ev("hit", EVENT_NAMES[7], "Combat", "You hit an entity", "Hat", 1.2, false);
    public final SoundEvent crit = ev("crit", EVENT_NAMES[8], "Combat", "You land a critical hit", "Bit", 1.6, false);
    public final SoundEvent totem = ev("totem", EVENT_NAMES[9], "Combat", "Someone pops a totem of undying", "Bell (big)", 1.2, false);
    public final SoundEvent pickup = ev("pickup", EVENT_NAMES[10], "World", "You pick up an item", "Pop", 1.4, false);
    public final SoundEvent join = ev("join", EVENT_NAMES[11], "World", "You join a world or server", "Shrimp chirp", 1.0, false);
    public final BoolSetting alertOriginal = bool("alert_original", "Alerts keep their own sound", "Warning modules play their own sound; turn off to use the Alert sound above for all of them", true);
    public final ActionSetting importSound = action("import", "Import sound file...", "Copy an MP3 / OGG / WAV into the client sounds folder and use it for the selected event", this::importFile);
    public final ActionSetting openFolder = action("open_folder", "Open sounds folder", "", () -> net.minecraft.util.Util.getOperatingSystem().open(soundsDir()));
    public final ActionSetting resetAll = action("reset_all", "Reset all sounds", "Restore every event to its default sound", () -> { for (SoundEvent e : events) reset(e); Notifications.info("Sounds", "All sounds restored"); });
    public final ActionSetting test = action("test", "Play test sound", "", () -> Sounds.notify(false));

    public SoundsModule() {
        super("sounds", "Sound Studio", "Choose, preview and import a sound for every client event: interface, notifications, combat and world", Category.INTERFACE, true);
        INSTANCE = this;
    }

    private SoundEvent ev(String key, String name, String cat, String desc, String def, double pitch, boolean on) {
        SoundEvent e = new SoundEvent(key, name, cat, desc, def, pitch, on);
        events.add(e);
        return e;
    }

    public SoundEvent event(String key) { for (SoundEvent e : events) if (e.key.equals(key)) return e; return null; }
    public SoundEvent selected() { for (SoundEvent e : events) if (edit.is(e.name)) return e; return events.get(0); }

    public static Path soundsDir() { return FileDialogs.dir(ConfigManager.dir().resolve("sounds")); }

    void reset(SoundEvent e) {
        e.sound.set(e.defSound); e.volume.set(100.0); e.pitch.set(e.defPitch); e.file.set(""); e.release();
        ConfigManager.markDirty();
    }

    void pickFor(SoundEvent e) {
        FileDialogs.openFile(e.name + " sound", soundsDir(), new String[]{"*.mp3", "*.ogg", "*.wav"}, "Audio (MP3, OGG, WAV)", p -> assign(e, p, false));
    }

    private void importFile() {
        SoundEvent e = selected();
        FileDialogs.openFile("Import sound for " + e.name, null, new String[]{"*.mp3", "*.ogg", "*.wav"}, "Audio (MP3, OGG, WAV)", p -> assign(e, p, true));
    }

    /** Uses a file for an event; with copy = true the file is first copied into config/krivetka/sounds. */
    public boolean assign(SoundEvent e, Path p, boolean copy) {
        try {
            if (!AudioClip.supported(p.getFileName().toString())) throw new Exception("Use an MP3, OGG or WAV file");
            Path use = p;
            if (copy && !p.toAbsolutePath().startsWith(soundsDir().toAbsolutePath())) {
                use = soundsDir().resolve(p.getFileName().toString());
                Files.copy(p, use, StandardCopyOption.REPLACE_EXISTING);
            }
            e.file.set(use.toAbsolutePath().toString()); e.sound.set(CUSTOM); e.release();
            ConfigManager.markDirty();
            if (e.clip() == null) { e.sound.set(e.defSound); return false; }
            Sounds.preview(e);
            return true;
        } catch (Exception ex) {
            Notifications.error("Sound not imported", ex.getMessage() == null ? ex.toString() : ex.getMessage());
            return false;
        }
    }

    @Override protected void onDisable() { for (SoundEvent e : events) e.release(); }

    // ---- game events
    @Override public void onAttack(Entity target) { Sounds.fire(hit); }
    @Override public void onCrit(Entity target) { Sounds.fire(crit); }
    @Override public void onTotemPop(LivingEntity e, int count) { Sounds.fire(totem); }
    @Override public void onPickup(ItemStack stack, int count) { Sounds.fire(pickup); }
    @Override public void onWorldJoin() { Sounds.fire(join); }
}
