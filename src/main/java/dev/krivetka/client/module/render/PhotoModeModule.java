package dev.krivetka.client.module.render;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.notification.Notifications;
import dev.krivetka.client.render.camera.CameraOverride;
import dev.krivetka.client.setting.*;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

/** Photo Mode: hides the HUD, detaches a free camera (the player does not move) and applies colour filters. */
public final class PhotoModeModule extends Module {
    public static PhotoModeModule INSTANCE;
    public static final String[] FILTERS = {"None", "Grayscale", "Sepia", "Warm", "Cool", "Vivid", "Noir", "Dreamy"};
    public final BoolSetting freeCam = bool("free_cam", "Free camera", "Fly the camera with WASD, Space, Shift; Ctrl = faster", true);
    public final NumberSetting camSpeed = num("cam_speed", "Camera speed", "", 0.4, 0.05, 2, 0.05);
    public final NumberSetting smoothing = num("smoothing", "Camera smoothing", "Inertia of the free camera", 60, 0, 95, 5, "%");
    public final BoolSetting hideHud = bool("hide_hud", "Hide HUD", "Hide the HUD and hand while in photo mode", true);
    public final ModeSetting filter = mode("filter", "Filter", "Colour filter", "None", FILTERS);
    public final NumberSetting strength = num("strength", "Filter strength", "", 100, 0, 100, 5, "%");
    public final NumberSetting vignette = num("vignette", "Vignette", "Darken the screen edges", 0, 0, 100, 5, "%");
    public final NumberSetting fov = num("fov", "Photo FOV", "Field of view in photo mode (0 = normal)", 0, 0, 120, 1, "°");
    public final BoolSetting filterAlways = bool("filter_always", "Keep filter outside photo mode", "Apply the colour filter during normal play", false);
    private boolean prevHud;
    private boolean active;

    public PhotoModeModule() {
        super("photo_mode", "Photo Mode", "Hide HUD, free camera and colour filters for screenshots (press F2 to take one)", Category.ANIMATIONS, false);
        setKey(GLFW.GLFW_KEY_F6);
        INSTANCE = this;
    }

    public boolean active() { return active; }

    @Override protected void onEnable() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) { active = false; return; }
        active = true;
        prevHud = mc.options.hudHidden;
        if (hideHud.on()) mc.options.hudHidden = true;
        if (freeCam.on()) { CameraOverride.startFree(); CameraOverride.speed = camSpeed.get(); CameraOverride.smoothing = smoothing.get() / 100.0; }
        if (fov.get() > 0) CameraOverride.setFov(fov.f());
        Notifications.info("Photo Mode", "On. Press " + dev.krivetka.client.keybind.KeybindManager.keyName(key()) + " to exit, F2 for a screenshot");
    }

    @Override protected void onDisable() {
        if (!active) return;
        active = false;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (hideHud.on()) mc.options.hudHidden = prevHud;
        if (CameraOverride.free()) CameraOverride.stop();
    }

    @Override public void onTick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null) { setEnabled(false); return; }
        if (CameraOverride.free()) { CameraOverride.speed = camSpeed.get(); CameraOverride.smoothing = smoothing.get() / 100.0; if (fov.get() > 0) CameraOverride.setFov(fov.f()); }
    }

    /** {filter, strength, vignette} for PostFx, or null when nothing should be applied. */
    public float[] grade() {
        boolean on = (isEnabled() && active) || filterAlways.on();
        if (!on) return null;
        return new float[]{filter.index(), strength.f() / 100f, vignette.f() / 100f * 0.8f};
    }
}
