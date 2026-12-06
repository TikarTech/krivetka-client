package dev.krivetka.client.module.world;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.ModeSetting;

public final class WeatherModule extends Module {
    public static WeatherModule INSTANCE;
    public final ModeSetting weather = mode("weather", "Weather", "Weather you see on the client", "Clear", "Clear", "Rain", "Thunder");
    public WeatherModule() {
        super("weather", "Weather", "Overrides the visible weather (client only)", Category.WORLD, false);
        INSTANCE = this;
    }
    public float rain() { return weather.is("Clear") ? 0f : 1f; }
    public float thunder() { return weather.is("Thunder") ? 1f : 0f; }
}
