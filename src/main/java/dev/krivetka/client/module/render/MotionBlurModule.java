package dev.krivetka.client.module.render;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.*;

/** Frame-accumulation motion blur (world and hand, not the HUD). */
public final class MotionBlurModule extends Module {
    public static MotionBlurModule INSTANCE;
    public final NumberSetting strength = num("strength", "Intensity", "How strong the blur trail is", 60, 5, 100, 1, "%");
    public final NumberSetting duration = num("duration", "Duration", "How long the trail lasts", 90, 20, 400, 5, " ms");
    public final ModeSetting quality = mode("quality", "Quality", "Trail buffer resolution (Low = fastest, softer trail)", "High", "Low", "Medium", "High");
    public final BoolSetting cameraOnly = bool("camera_only", "Only when turning", "Blur only while the camera rotates, the image stays sharp otherwise", true);

    public MotionBlurModule() {
        super("motion_blur", "Motion Blur", "Smooth cinematic motion blur", Category.WORLD, false);
        INSTANCE = this;
    }
}
