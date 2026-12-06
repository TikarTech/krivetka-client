package dev.krivetka.client.module.hud;

import dev.krivetka.client.notification.Notifications;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.sound.Sounds;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

/** Stopwatch & Timer with hotkeys. Timer counts down from the set length and alerts when finished. */
public final class StopwatchElement extends TextElement {
    private final ModeSetting kind = mode("kind", "Mode", "Stopwatch counts up, timer counts down", "Stopwatch", "Stopwatch", "Timer");
    private final NumberSetting minutes = num("minutes", "Timer length", "Countdown length", 5, 0.5, 120, 0.5, " min").visibleWhen(() -> kind.is("Timer"));
    private final BoolSetting millis = bool("millis", "Milliseconds", "Show tenths of a second", true);
    private final BoolSetting laps = bool("laps", "Laps", "Show the last lap", true);
    public final KeySetting startKey = keySetting("start_key", "Start / pause", "Starts or pauses", GLFW.GLFW_KEY_KP_ADD);
    public final KeySetting resetKey = keySetting("reset_key", "Reset", "Resets the stopwatch/timer", GLFW.GLFW_KEY_KP_SUBTRACT);
    public final KeySetting lapKey = keySetting("lap_key", "Lap", "Records a lap (stopwatch)", GLFW.GLFW_KEY_KP_MULTIPLY);
    public final ActionSetting startAction = action("start", "Start / pause", "Start or pause now", this::startPause);
    public final ActionSetting resetAction = action("reset", "Reset", "Reset now", this::reset);

    private long accumulated, startedAt = -1, lastLap = -1, prevLapTotal;
    private boolean alerted;

    public StopwatchElement() { super("hud_stopwatch", "Stopwatch & Timer", "Stopwatch and countdown timer with hotkeys", false, 0.0, 0.55); }

    @Override public void onKeyBind(KeySetting k) {
        if (k == startKey) startPause(); else if (k == resetKey) reset(); else if (k == lapKey) lap();
    }

    public boolean running() { return startedAt >= 0; }
    public long elapsed() { return accumulated + (running() ? System.currentTimeMillis() - startedAt : 0); }
    public void startPause() {
        if (running()) { accumulated += System.currentTimeMillis() - startedAt; startedAt = -1; }
        else { if (kind.is("Timer") && remaining() <= 0) reset(); startedAt = System.currentTimeMillis(); alerted = false; }
    }
    public void reset() { accumulated = 0; startedAt = -1; lastLap = -1; prevLapTotal = 0; alerted = false; }
    private void lap() { if (!running()) return; long e = elapsed(); lastLap = e - prevLapTotal; prevLapTotal = e; }
    private long remaining() { return Math.max(0, (long) (minutes.get() * 60000) - elapsed()); }

    @Override public void onTick() {
        if (kind.is("Timer") && running() && remaining() <= 0 && !alerted) {
            alerted = true; accumulated = (long) (minutes.get() * 60000); startedAt = -1;
            Notifications.push("Timer", "Time is up (" + minutes.display() + ")", Notifications.Kind.WARNING, "Game");
            Sounds.alert(net.minecraft.sound.SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), 1.2f);
        }
    }

    private String fmt(long ms) {
        long s = ms / 1000, m = s / 60, hh = m / 60;
        String base = hh > 0 ? String.format("%d:%02d:%02d", hh, m % 60, s % 60) : String.format("%02d:%02d", m, s % 60);
        return millis.on() ? base + "." + (ms / 100 % 10) : base;
    }

    @Override protected boolean compute(MinecraftClient mc) {
        boolean timer = kind.is("Timer");
        set(0, timer ? "Timer" : "Time", fmt(timer ? remaining() : elapsed()) + (running() ? "" : elapsed() > 0 ? "  paused" : ""));
        if (!timer && laps.on() && lastLap >= 0) set(1, "Lap", fmt(lastLap));
        return true;
    }
    @Override protected void sample() { set(0, kind.is("Timer") ? "Timer" : "Time", kind.is("Timer") ? "04:12.5" : "01:23.4"); if (laps.on() && kind.is("Stopwatch")) set(1, "Lap", "00:41.2"); }
}
