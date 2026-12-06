package dev.krivetka.client.module.world;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.*;

public final class TimeChangerModule extends Module {
    public static TimeChangerModule INSTANCE;
    public final ModeSetting preset = mode("preset", "Preset", "Quick time presets", "Custom", "Custom", "Sunrise", "Noon", "Sunset", "Midnight");
    public final NumberSetting time = num("time", "Time", "Client-side time of day in ticks", 6000, 0, 23999, 100);
    public final BoolSetting cycle = bool("cycle", "Animate", "Let client time move forward", false);
    public final NumberSetting speed = num("speed", "Cycle speed", "Ticks per tick when animating", 1, 0.1, 50, 0.1, "x");
    private double animated = -1;

    public TimeChangerModule() {
        super("time_changer", "Time Changer", "Changes the time of day you see (client only)", Category.WORLD, false);
        INSTANCE = this;
    }

    @Override public void onTick() {
        if (cycle.on()) {
            if (animated < 0) animated = base();
            animated = (animated + speed.get()) % 24000;
        } else animated = -1;
    }

    private double base() {
        return switch (preset.get()) {
            case "Sunrise" -> 23000; case "Noon" -> 6000; case "Sunset" -> 12500; case "Midnight" -> 18000;
            default -> time.get();
        };
    }

    public long timeOfDay(long real) {
        long day = Math.floorDiv(real, 24000L) * 24000L;
        return day + (long) (animated >= 0 ? animated : base());
    }
}
