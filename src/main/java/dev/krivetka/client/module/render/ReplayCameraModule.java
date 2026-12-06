package dev.krivetka.client.module.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.krivetka.client.config.DataStore;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.notification.Notifications;
import dev.krivetka.client.render.camera.CameraOverride;
import dev.krivetka.client.setting.*;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

/**
 * Replay Camera: records your own camera path (position and view, 20 samples/s) and replays it as a smooth
 * cinematic camera. It does not record other entities or the world - it is a camera path tool.
 */
public final class ReplayCameraModule extends Module {
    public static ReplayCameraModule INSTANCE;
    public final KeySetting recordKey = keySetting("record_key", "Record key", "Start / stop recording", GLFW.GLFW_KEY_F7);
    public final KeySetting playKey = keySetting("play_key", "Play key", "Play / stop the last recording", GLFW.GLFW_KEY_F8);
    public final NumberSetting maxSeconds = num("max_seconds", "Max length", "Recording stops automatically", 60, 5, 600, 5, " s");
    public final NumberSetting speed = num("speed", "Playback speed", "", 1, 0.1, 4, 0.1, "x");
    public final BoolSetting loop = bool("loop", "Loop", "Repeat playback", false);
    public final NumberSetting orbit = num("orbit", "Orbit radius", "Circle around the path while playing (0 = off)", 0, 0, 12, 0.5, " b");
    public final BoolSetting hideHud = bool("hide_hud", "Hide HUD while playing", "", true);
    public record Recording(String name, long created, List<CameraOverride.Frame> frames) {}
    private static final List<Recording> RECS = new ArrayList<>();
    private static boolean loaded;
    private List<CameraOverride.Frame> current;
    private boolean prevHud, playing;

    public ReplayCameraModule() { super("replay_camera", "Replay Camera", "Record and replay smooth camera paths", Category.ANIMATIONS, true); INSTANCE = this; }

    @Override public boolean toggleable() { return true; }

    public static List<Recording> recordings() { load(); return RECS; }
    public boolean recording() { return current != null; }
    public boolean playing() { return playing; }
    public int recordedTicks() { return current == null ? 0 : current.size(); }

    private static void load() {
        if (loaded) return;
        loaded = true;
        JsonObject o = DataStore.read("replays");
        if (!o.has("list")) return;
        for (var e : o.getAsJsonArray("list")) {
            try {
                JsonObject j = e.getAsJsonObject();
                List<CameraOverride.Frame> fr = new ArrayList<>();
                for (var f : j.getAsJsonArray("frames")) {
                    JsonArray a = f.getAsJsonArray();
                    fr.add(new CameraOverride.Frame(a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble(), a.get(3).getAsFloat(), a.get(4).getAsFloat()));
                }
                RECS.add(new Recording(j.get("name").getAsString(), j.get("created").getAsLong(), fr));
            } catch (Exception ignored) { }
        }
    }
    public static void save() {
        JsonArray list = new JsonArray();
        for (Recording r : RECS) {
            JsonObject j = new JsonObject();
            j.addProperty("name", r.name); j.addProperty("created", r.created);
            JsonArray fr = new JsonArray();
            for (CameraOverride.Frame f : r.frames) {
                JsonArray a = new JsonArray();
                a.add(Math.round(f.x() * 1000) / 1000.0); a.add(Math.round(f.y() * 1000) / 1000.0); a.add(Math.round(f.z() * 1000) / 1000.0);
                a.add(Math.round(f.yaw() * 100) / 100.0); a.add(Math.round(f.pitch() * 100) / 100.0);
                fr.add(a);
            }
            j.add("frames", fr);
            list.add(j);
        }
        JsonObject o = new JsonObject(); o.add("list", list);
        DataStore.write("replays", o);
    }

    @Override public void onKeyBind(KeySetting k) {
        if (k == recordKey) { if (recording()) stopRecording(); else startRecording(); }
        else if (k == playKey) { if (playing) stopPlayback(); else if (!recordings().isEmpty()) play(recordings().get(recordings().size() - 1)); else Notifications.warn("Replay Camera", "Nothing recorded yet"); }
    }

    public void startRecording() {
        if (MinecraftClient.getInstance().player == null || playing) return;
        current = new ArrayList<>();
        Notifications.info("Replay Camera", "Recording... press " + dev.krivetka.client.keybind.KeybindManager.keyName(recordKey.key()) + " to stop");
    }

    public void stopRecording() {
        if (current == null) return;
        List<CameraOverride.Frame> fr = current;
        current = null;
        if (fr.size() < 10) { Notifications.warn("Replay Camera", "Recording too short"); return; }
        load();
        String name = "Path " + (RECS.size() + 1);
        RECS.add(new Recording(name, System.currentTimeMillis(), fr));
        while (RECS.size() > 20) RECS.remove(0);
        save();
        Notifications.success("Replay Camera", name + " saved (" + String.format("%.1f", fr.size() / 20f) + " s)");
    }

    public void play(Recording r) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || r.frames.size() < 2) return;
        if (recording()) stopRecording();
        playing = true;
        prevHud = mc.options.hudHidden;
        if (hideHud.on()) mc.options.hudHidden = true;
        CameraOverride.orbit = orbit.get();
        CameraOverride.startPath(r.frames, speed.get(), loop.on(), this::ended);
    }

    private void ended() {
        playing = false;
        CameraOverride.orbit = 0;
        if (hideHud.on()) MinecraftClient.getInstance().options.hudHidden = prevHud;
    }

    public void stopPlayback() { if (playing) { CameraOverride.stop(); ended(); } }

    @Override protected void onDisable() { stopPlayback(); current = null; }

    @Override public void onTick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) { current = null; if (playing) stopPlayback(); return; }
        if (playing && CameraOverride.mode() != CameraOverride.Mode.PATH) ended();
        if (current != null && !mc.isPaused()) {
            var p = mc.player;
            current.add(new CameraOverride.Frame(p.getX(), p.getEyeY(), p.getZ(), p.getYaw(), p.getPitch()));
            if (current.size() >= maxSeconds.get() * 20) stopRecording();
        }
    }
}
