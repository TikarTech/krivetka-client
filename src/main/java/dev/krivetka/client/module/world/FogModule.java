package dev.krivetka.client.module.world;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.*;

public final class FogModule extends Module {
    public static FogModule INSTANCE;
    public final NumberSetting distance = num("distance", "Fog distance", "Multiplies fog start and end distance", 1.5, 0.2, 10, 0.1, "x");
    public final BoolSetting sky = bool("sky", "Sky & cloud fog", "Also scale fog applied to the sky and clouds", true);
    public FogModule() {
        super("fog", "Fog", "Adjusts how far away fog starts", Category.WORLD, false);
        INSTANCE = this;
    }
}
