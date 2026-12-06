package dev.krivetka.client.module.hud;

import dev.krivetka.client.setting.*;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import net.minecraft.client.MinecraftClient;

/** Clock & Weather: in-game day and time, weather, moon phase and real time. */
public final class WorldClockElement extends TextElement {
    private static final String[] MOON = {"Full moon", "Waning gibbous", "Last quarter", "Waning crescent", "New moon", "Waxing crescent", "First quarter", "Waxing gibbous"};
    private final BoolSetting day = bool("day", "Day", "In-game day number", true);
    private final BoolSetting time = bool("time", "Game time", "In-game time of day", true);
    private final BoolSetting weather = bool("weather", "Weather", "Clear / rain / thunder", true);
    private final BoolSetting moon = bool("moon", "Moon phase", "", false);
    private final BoolSetting real = bool("real", "Real time", "System clock", false);
    private final ModeSetting format = mode("format", "Time format", "", "24h", "24h", "12h");
    public WorldClockElement() { super("hud_world_clock", "Clock & Weather", "In-game time, day, weather and moon phase", false, 0.0, 0.0); }

    private String fmt(int h, int m) {
        if (format.is("12h")) return String.format("%d:%02d %s", h % 12 == 0 ? 12 : h % 12, m, h < 12 ? "AM" : "PM");
        return String.format("%02d:%02d", h, m);
    }

    @Override protected boolean compute(MinecraftClient mc) {
        long t = mc.world.getTimeOfDay();
        long dayTime = ((t % 24000) + 24000) % 24000;
        int hour = (int) ((dayTime / 1000 + 6) % 24), min = (int) (dayTime % 1000 * 60 / 1000);
        boolean noSky = !mc.world.getDimension().hasSkyLight() || mc.world.getDimension().hasCeiling();
        int i = 0;
        if (day.on()) set(i++, "Day", String.valueOf(t / 24000 + 1));
        if (time.on()) set(i++, "Time", noSky ? "\u2014" : fmt(hour, min) + (dayTime >= 13000 && dayTime < 23000 ? " \u263E" : " \u2600"));
        if (weather.on()) set(i++, "Weather", noSky ? "\u2014" : mc.world.isThundering() ? "Thunder" : mc.world.isRaining() ? "Rain" : "Clear");
        if (moon.on()) set(i++, "Moon", MOON[(int) ((t / 24000) % 8 + 8) % 8]);
        if (real.on()) set(i, "Real", LocalTime.now().format(DateTimeFormatter.ofPattern(format.is("12h") ? "h:mm a" : "HH:mm")));
        return i > 0 || real.on();
    }
    @Override protected void sample() { int i = 0; if (day.on()) set(i++, "Day", "42"); if (time.on()) set(i++, "Time", fmt(14, 30) + " \u2600"); if (weather.on()) set(i++, "Weather", "Rain"); if (moon.on()) set(i++, "Moon", MOON[0]); if (real.on()) set(i, "Real", "18:05"); }
}
