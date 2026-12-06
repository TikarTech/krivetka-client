package dev.krivetka.client.module.ui;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.setting.*;

/**
 * Performance Mode: lowers the cost of the client's own heavy effects (blur passes, glows, shadows,
 * motion blur, custom particles, animations). Panels keep their shapes and colours, so the interface stays tidy.
 */
public final class PerformanceModule extends Module {
    public static PerformanceModule INSTANCE;
    public final ModeSetting level = mode("level", "Level", "Balanced: cheaper blur, no motion blur. Performance: no blur/glow, fewer particles. Maximum: also no animations/shadows",
            "Balanced", "Balanced", "Performance", "Maximum");
    public final BoolSetting noBlur = bool("no_blur", "Always disable blur", "Never run blur passes (menus and HUD)", false);
    public final BoolSetting noGlow = bool("no_glow", "Always disable glow", "Never draw glow halos", false);
    public final BoolSetting noMotionBlur = bool("no_motion_blur", "Disable motion blur", "Skip the motion blur pass", true);
    public final NumberSetting particleCap = num("particle_cap", "Particle limit", "Max custom particles at once in this mode", 600, 50, 2500, 50);
    public final BoolSetting reduceWorldFx = bool("reduce_world_fx", "Reduce world effects", "Halve trail length, ring segments and similar world effects", true);

    public PerformanceModule() {
        super("performance", "Performance Mode", "Cheaper visual effects: blur, glow, shadows, particles, animations", Category.INTERFACE, false);
        INSTANCE = this;
    }

    /** 0 = off, 1 = balanced, 2 = performance, 3 = maximum. */
    public static int level() { return INSTANCE == null || !INSTANCE.isEnabled() ? 0 : INSTANCE.level.index() + 1; }
    public static boolean allowBlur() { return level() < 2 && !(level() > 0 && INSTANCE.noBlur.on()); }
    public static boolean allowGlow() { return level() < 2 && !(level() > 0 && INSTANCE.noGlow.on()); }
    public static boolean allowMotionBlur() { return level() == 0 || !INSTANCE.noMotionBlur.on() && level() < 2; }
    public static int particleCap(int normal) { return level() == 0 ? normal : Math.min(normal, INSTANCE.particleCap.i() / (level() >= 3 ? 2 : 1)); }
    public static boolean reduceWorld() { return level() >= 1 && INSTANCE.reduceWorldFx.on(); }
}
