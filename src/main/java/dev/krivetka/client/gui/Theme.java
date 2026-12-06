package dev.krivetka.client.gui;

import dev.krivetka.client.module.ui.PerformanceModule;
import dev.krivetka.client.module.ui.ThemeModule;
import dev.krivetka.client.util.ColorUtil;

/**
 * Theme values used by every client screen and the HUD. The colour "constants" are refreshed from
 * {@link ThemeModule} once per frame (cheap) so the Theme Editor changes everything live.
 */
public final class Theme {
    private Theme() {}
    public static int TEXT = 0xFFF2F2F7;
    public static int TEXT_DIM = 0xFF9A9AAE;
    public static int TEXT_FAINT = 0xFF5E5E70;
    public static int SURFACE = 0xFF1B1B24;
    public static int SURFACE_2 = 0xFF24242F;
    public static int SURFACE_3 = 0xFF2F2F3C;
    public static int BORDER = 0x22FFFFFF;
    /** Text colour types (Theme Tools → Text colours), contrast-guarded against the surfaces. */
    public static int HEADING = 0xFFFFB088, DESC = 0xFFC8C8D4, VALUE = 0xFFFFD2B8, ACTIVE = 0xFFFF9A66, INACTIVE = 0xFF8A8AA0;
    /** True when the palette is light (dark text on light surfaces). */
    public static boolean LIGHT;
    public static final int DANGER = 0xFFFF4D5E;
    public static final int SUCCESS = 0xFF5CE1A0;
    public static final int WARNING = 0xFFFFC25C;

    private static final ThemeModule T() { return ThemeModule.INSTANCE; }

    /** Recomputes the derived colours. Called each frame by the HUD renderer / screens. */
    public static void refresh() {
        ThemeModule t = T();
        if (t == null) return;
        long key = ((long) t.surface.argb() * 31 + t.panel.argb()) * 31 + t.textColor.argb();
        key = key * 31 + t.textHeading.argb(); key = key * 31 + t.textDesc.argb(); key = key * 31 + t.textValue.argb();
        key = key * 31 + t.textSecondary.argb(); key = key * 31 + t.textInactive.argb(); key = key * 31 + t.textActive.argb();
        key = key * 31 + (t.contrastGuard.on() ? 1 : 0);
        if (key == lastKey) return;
        lastKey = key;
        int s = t.surface.argb() | 0xFF000000;
        LIGHT = ColorUtil.luminance(s) > 0.45;
        if (LIGHT) { SURFACE = s; SURFACE_2 = ColorUtil.darken(s, 0.045f); SURFACE_3 = ColorUtil.darken(s, 0.09f); BORDER = 0x26000000; }
        else { SURFACE = s; SURFACE_2 = ColorUtil.brighten(s, 0.045f); SURFACE_3 = ColorUtil.brighten(s, 0.09f); BORDER = 0x22FFFFFF; }
        int panel = ColorUtil.lerp(s, t.panel.argb() | 0xFF000000, 0.85f);
        boolean g = t.contrastGuard.on();
        TEXT = fix(t.textColor.argb(), 4.5, g, panel);
        HEADING = fix(t.textHeading.argb(), 4.5, g, panel);
        DESC = fix(t.textDesc.argb(), 4.0, g, panel);
        VALUE = fix(t.textValue.argb(), 4.5, g, panel);
        TEXT_DIM = fix(t.textSecondary.argb(), 4.0, g, panel);
        INACTIVE = fix(t.textInactive.argb(), 3.0, g, panel);
        TEXT_FAINT = INACTIVE;
        ACTIVE = fix(t.textActive.argb(), 3.5, g, panel);
    }

    private static long lastKey = Long.MIN_VALUE;

    private static int fix(int c, double ratio, boolean guard, int panel) {
        c |= 0xFF000000;
        return guard ? ColorUtil.ensureContrast(c, ratio, SURFACE, SURFACE_3, panel) : c;
    }

    public static int accent() { return T() == null ? 0xFFFF7A59 : T().accent.argb() | 0xFF000000; }
    public static int accent2() { return T() == null ? 0xFFFF4D8D : T().accent2.argb() | 0xFF000000; }
    public static int glowColor() { return T() == null ? 0xFFFF6A50 : T().glowColor.argb() | 0xFF000000; }
    public static int panel() {
        if (T() == null) return 0xD8121218;
        int p = T().panel.argb();
        return T().glass.on() ? p : (p | 0xF0000000);
    }
    public static int radius() { return T() == null ? 8 : T().radius.i(); }
    public static float animSpeed() {
        if (T() == null) return 1f;
        if (!T().animations.on() || PerformanceModule.level() >= 3) return 20f; // effectively instant
        return T().animSpeed.f();
    }
    public static boolean animations() { return T() == null || (T().animations.on() && PerformanceModule.level() < 3); }
    public static boolean blur() { return (T() == null || T().blur.on()) && PerformanceModule.allowBlur(); }
    public static int blurStrength() { return T() == null ? 5 : PerformanceModule.level() >= 1 ? Math.min(3, T().blurStrength.i()) : T().blurStrength.i(); }
    public static float dim() { return T() == null ? 0.35f : T().dim.f() / 100f; }
    public static boolean glow() { return (T() == null || T().glow.on()) && PerformanceModule.allowGlow(); }
    public static float glowIntensity() { return T() == null ? 1f : T().glowIntensity.f() / 100f; }
    public static boolean shadows() { return (T() == null || T().shadows.on()) && PerformanceModule.level() < 3; }
    public static float shadowIntensity() { return T() == null ? 1f : T().shadowIntensity.f() / 100f; }
    public static boolean gradients() { return T() == null || T().gradients.on(); }
    public static boolean glass() { return T() == null || T().glass.on(); }
    public static float density() { return T() == null ? 1f : T().density.f() / 100f; }
    public static float uiScale() { return T() == null ? 1f : T().uiScale.f() / 100f; }
    public static float hudScale() { return T() == null ? 1f : T().hudScale.f() / 100f; }
    public static float textScale() { return T() == null ? 1f : T().textScale.f() / 100f; }
    public static String buttonStyle() { return T() == null ? "Gradient" : T().buttonStyle.get(); }
    public static String toggleStyle() { return T() == null ? "Pill" : T().toggleStyle.get(); }
    /** Glow colour with an alpha scaled by the glow intensity. */
    public static int glowA(int alpha) { return ColorUtil.withAlpha(glowColor(), Math.round(Math.min(255, alpha * glowIntensity()))); }
    /** Accent colour with alpha scaled by intensity (for accent-tinted glows). */
    public static int accentGlowA(int alpha) { return ColorUtil.withAlpha(accent(), Math.round(Math.min(255, alpha * glowIntensity()))); }
}
