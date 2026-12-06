package dev.krivetka.client.module.animation;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.NumberSetting;

public final class CameraBobModule extends Module {
    public static CameraBobModule INSTANCE;
    public final NumberSetting intensity = num("intensity", "Intensity", "View bobbing strength (needs View Bobbing on)", 50, 0, 200, 5, "%");
    public final NumberSetting tilt = num("tilt", "Tilt", "Rotational part of the bobbing", 50, 0, 200, 5, "%");
    public CameraBobModule() {
        super("camera_bob", "Camera Bobbing", "Controls walking camera motion", Category.ANIMATIONS, false);
        INSTANCE = this;
    }
}
