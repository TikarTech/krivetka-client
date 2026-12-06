package dev.krivetka.client.util;

public final class ColorUtil {
    private ColorUtil() {}
    public static int a(int c) { return c >>> 24; }
    public static int r(int c) { return (c >> 16) & 0xFF; }
    public static int g(int c) { return (c >> 8) & 0xFF; }
    public static int b(int c) { return c & 0xFF; }
    public static int argb(int a, int r, int g, int b) {
        return (clamp(a) << 24) | (clamp(r) << 16) | (clamp(g) << 8) | clamp(b);
    }
    private static int clamp(int v) { return Math.max(0, Math.min(255, v)); }
    public static int withAlpha(int c, int alpha) { return (clamp(alpha) << 24) | (c & 0xFFFFFF); }
    public static int mulAlpha(int c, float f) { return withAlpha(c, Math.round(a(c) * Math.max(0, Math.min(1, f)))); }
    public static int lerp(int c1, int c2, float t) {
        t = Math.max(0, Math.min(1, t));
        return argb(Math.round(a(c1) + (a(c2) - a(c1)) * t), Math.round(r(c1) + (r(c2) - r(c1)) * t),
                Math.round(g(c1) + (g(c2) - g(c1)) * t), Math.round(b(c1) + (b(c2) - b(c1)) * t));
    }
    public static int brighten(int c, float f) {
        return argb(a(c), Math.round(r(c) + (255 - r(c)) * f), Math.round(g(c) + (255 - g(c)) * f), Math.round(b(c) + (255 - b(c)) * f));
    }
    public static float[] toHsv(int c) {
        float[] hsv = new float[3];
        java.awt.Color.RGBtoHSB(r(c), g(c), b(c), hsv);
        return hsv;
    }
    public static int fromHsv(float h, float s, float v, int alpha) {
        return withAlpha(java.awt.Color.HSBtoRGB(h, s, v), alpha);
    }
    public static String hex(int c) { return String.format("#%08X", c); }

    // ---------------------------------------------------------------- contrast (WCAG relative luminance)
    private static double lin(int c) { double v = c / 255.0; return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4); }
    public static double luminance(int c) { return 0.2126 * lin(r(c)) + 0.7152 * lin(g(c)) + 0.0722 * lin(b(c)); }
    public static double contrast(int a, int b) {
        double la = luminance(a), lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }
    /** Darkens or lightens fg (keeping its hue) until it reaches the contrast ratio against every background. */
    public static int ensureContrast(int fg, double ratio, int... bgs) {
        if (ok(fg, ratio, bgs)) return fg;
        double avg = 0;
        for (int bg : bgs) avg += luminance(bg);
        avg /= Math.max(1, bgs.length);
        int target = avg > 0.4 ? 0xFF000000 : 0xFFFFFFFF;
        for (int i = 1; i <= 20; i++) {
            int c = lerp(fg | 0xFF000000, target, i / 20f);
            if (ok(c, ratio, bgs)) return (fg & 0xFF000000) | (c & 0xFFFFFF);
        }
        return (fg & 0xFF000000) | (target & 0xFFFFFF);
    }
    private static boolean ok(int fg, double ratio, int[] bgs) {
        for (int bg : bgs) if (contrast(fg | 0xFF000000, bg | 0xFF000000) < ratio) return false;
        return true;
    }
    public static int darken(int c, float f) { return lerp(c, (c & 0xFF000000), f); }
}
