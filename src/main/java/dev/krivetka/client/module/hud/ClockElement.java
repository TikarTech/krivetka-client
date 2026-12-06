package dev.krivetka.client.module.hud;

import dev.krivetka.client.setting.BoolSetting;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import net.minecraft.client.MinecraftClient;

public final class ClockElement extends TextElement {
    private static final DateTimeFormatter H24 = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter H12 = DateTimeFormatter.ofPattern("hh:mm a");
    private final BoolSetting twelve = bool("twelve_hour", "12-hour", "Use 12-hour format", false);
    private final BoolSetting gameTime = bool("game_time", "Game time", "Also show in-game time", true);
    public ClockElement() { super("hud_clock", "Clock", "Real and in-game time", false, 1.0, 0.1); }
    @Override protected boolean compute(MinecraftClient mc) {
        set(0, "Time", LocalTime.now().format(twelve.on() ? H12 : H24));
        if (gameTime.on()) {
            long t = Math.floorMod(mc.world.getTimeOfDay() + 6000L, 24000L);
            set(1, "Day " + (mc.world.getTimeOfDay() / 24000L + 1), String.format("%02d:%02d", t / 1000, (t % 1000) * 60 / 1000));
        }
        return true;
    }
    @Override protected void sample() { set(0, "Time", LocalTime.now().format(twelve.on() ? H12 : H24)); if (gameTime.on()) set(1, "Day 3", "08:30"); }
}
