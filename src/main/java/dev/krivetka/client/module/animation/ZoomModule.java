package dev.krivetka.client.module.animation;

import dev.krivetka.client.keybind.KeybindManager;
import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.*;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

/** Hold the module key to smoothly zoom the camera; scroll while zooming to adjust. */
public final class ZoomModule extends Module {
    public static ZoomModule INSTANCE;
    public final NumberSetting factor = num("factor", "Zoom", "Zoom factor", 4, 1.5, 10, 0.5, "x");
    public final BoolSetting smooth = bool("smooth", "Smooth", "Animate zoom in/out", true);
    public final NumberSetting speed = num("speed", "Speed", "Zoom animation speed", 12, 2, 30, 1).visibleWhen(() -> smooth.on());
    public final NumberSetting smoothness = num("smoothness", "Smoothness", "Easing of the zoom motion (0 = linear)", 60, 0, 100, 5, "%").visibleWhen(() -> smooth.on());
    public final BoolSetting scroll = bool("scroll", "Scroll to adjust", "Mouse wheel changes the zoom while the key is held", true);
    public final NumberSetting scrollStep = num("scroll_step", "Scroll step", "Zoom change per wheel notch", 0.5, 0.1, 2, 0.1, "x").visibleWhen(() -> scroll.on());
    public final BoolSetting sensitivity = bool("sensitivity", "Lower sensitivity", "Reduce mouse sensitivity proportionally while zoomed", true);
    public final BoolSetting resetScroll = bool("reset_scroll", "Reset on release", "Forget the scrolled zoom when the key is released", true).visibleWhen(() -> scroll.on());

    private float progress, level = 1f, extra = 0f;
    private long last = System.nanoTime();

    public ZoomModule() {
        super("zoom", "Zoom", "Hold the bound key (default C) to zoom", Category.ANIMATIONS, true);
        setKey(GLFW.GLFW_KEY_C);
        INSTANCE = this;
    }

    @Override public boolean toggleable() { return true; }

    public boolean held() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return isEnabled() && mc.currentScreen == null && KeybindManager.isHeld(key());
    }

    /** Target zoom including the scrolled offset. */
    public float targetZoom() { return Math.max(1.1f, Math.min(50f, factor.f() + extra)); }
    /** Current effective zoom (1 = none). */
    public float currentZoom() { return 1f + (level - 1f) * easedProgress(); }

    private float easedProgress() {
        float t = progress;
        float s = t * t * (3 - 2 * t);
        return t + (s - t) * (smoothness.f() / 100f);
    }

    public float applyFov(float fov) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - last) / 1e9f);
        last = now;
        boolean h = held();
        if (!h && resetScroll.on() && progress <= 0.001f) extra = 0;
        float target = h ? 1 : 0;
        if (!smooth.on()) { progress = target; level = targetZoom(); }
        else {
            float step = dt * speed.f() / 3f;
            progress = target > progress ? Math.min(target, progress + step) : Math.max(target, progress - step);
            float k = 1f - (float) Math.exp(-speed.f() * dt);
            level += (targetZoom() - level) * k;
        }
        float z = currentZoom();
        return z <= 1.0001f ? fov : fov / z;
    }

    /** @return true if the scroll was consumed by the zoom. */
    public boolean onScroll(double v) {
        if (!scroll.on() || !held() || v == 0) return false;
        extra += (float) Math.signum(v) * scrollStep.f();
        float max = 50f - factor.f(), min = 1.1f - factor.f();
        extra = Math.max(min, Math.min(max, extra));
        return true;
    }

    /** Mouse sensitivity multiplier while zoomed. */
    public double sensitivityFactor() {
        if (!sensitivity.on() || !isEnabled()) return 1;
        float z = currentZoom();
        return z <= 1.001f ? 1 : 1 / z;
    }

    @Override public void resetToDefaults() { super.resetToDefaults(); setKey(GLFW.GLFW_KEY_C); }
}
