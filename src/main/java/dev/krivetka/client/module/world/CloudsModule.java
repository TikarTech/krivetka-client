package dev.krivetka.client.module.world;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.ModeSetting;
import net.minecraft.client.option.CloudRenderMode;

public final class CloudsModule extends Module {
    public static CloudsModule INSTANCE;
    public final ModeSetting mode = mode("mode", "Clouds", "Cloud rendering mode", "Off", "Off", "Fast", "Fancy");
    public CloudsModule() {
        super("clouds", "Clouds", "Overrides cloud rendering", Category.WORLD, false);
        INSTANCE = this;
    }
    public CloudRenderMode renderMode() {
        return switch (mode.get()) { case "Fast" -> CloudRenderMode.FAST; case "Fancy" -> CloudRenderMode.FANCY; default -> CloudRenderMode.OFF; };
    }
}
