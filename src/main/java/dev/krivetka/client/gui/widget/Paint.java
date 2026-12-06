package dev.krivetka.client.gui.widget;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import net.minecraft.client.gui.DrawContext;

/** Stateless painters for reusable controls. */
public final class Paint {
    private Paint() {}

    public static void panel(DrawContext ctx, int x, int y, int w, int h) {
        int r = Theme.radius();
        if (Theme.shadows()) Render2D.shadow(ctx, x, y, w, h, r, 10, Math.min(2.5f, Theme.shadowIntensity()));
        if (Theme.glow()) Render2D.glowGradient(ctx, x, y, w, h, r, 14, Theme.glowA(26), ColorUtil.withAlpha(Theme.accent2(), Math.round(Math.min(255, 26 * Theme.glowIntensity()))));
        int p = Theme.panel();
        if (Theme.glass()) {
            Render2D.roundGradient(ctx, x, y, w, h, r, ColorUtil.brighten(p, 0.05f), p);
            Render2D.roundOutline(ctx, x, y, w, h, r, 1f, 0x24FFFFFF);
            Render2D.roundRect(ctx, x + r, y, Math.max(0, w - 2 * r), 1, 0, 0x18FFFFFF); // light top edge
        } else {
            Render2D.roundRect(ctx, x, y, w, h, r, p);
            Render2D.roundOutline(ctx, x, y, w, h, r, 1f, 0x14FFFFFF);
        }
    }

    /** Toggle switch 18x10. t = animated 0..1. */
    public static void toggle(DrawContext ctx, int x, int y, float t) {
        String st = Theme.toggleStyle();
        int r = st.equals("Square") ? 2 : 5;
        if (t > 0.01f && Theme.glow()) Render2D.glow(ctx, x, y, 18, 10, r, 4, Theme.accentGlowA(Math.round(70 * t)));
        if (st.equals("Dot")) {
            Render2D.roundRect(ctx, x, y, 18, 10, 5, Theme.SURFACE_3);
            Render2D.circle(ctx, x + 9, y + 5, 2.2f + 1.6f * t, ColorUtil.lerp(Theme.TEXT_FAINT, Theme.accent(), t));
            return;
        }
        Render2D.roundRect(ctx, x, y, 18, 10, r, Theme.SURFACE_3);
        if (t > 0.01f) {
            if (Theme.gradients()) Render2D.roundGradientH(ctx, x, y, 18, 10, r, ColorUtil.mulAlpha(Theme.accent(), t), ColorUtil.mulAlpha(Theme.accent2(), t));
            else Render2D.roundRect(ctx, x, y, 18, 10, r, ColorUtil.mulAlpha(Theme.accent(), t));
        }
        float kx = x + 5 + 8 * t;
        if (st.equals("Square")) Render2D.roundRect(ctx, kx - 3.5f, y + 1.5f, 7, 7, 1.5f, 0xFFFFFFFF);
        else Render2D.circle(ctx, kx, y + 5, 3.6f, 0xFFFFFFFF);
    }

    public static void slider(DrawContext ctx, int x, int y, int w, double frac, boolean active) {
        Render2D.roundRect(ctx, x, y, w, 4, 2, Theme.SURFACE_3);
        float fw = (float) (w * Math.max(0, Math.min(1, frac)));
        if (fw > 0.5f) Render2D.roundGradientH(ctx, x, y, fw, 4, 2, Theme.accent(), Theme.gradients() ? Theme.accent2() : Theme.accent());
        float kx = x + fw;
        if (Theme.glow()) Render2D.circle(ctx, kx, y + 2, active ? 6.5f : 5.5f, Theme.glowA(60));
        Render2D.circle(ctx, kx, y + 2, active ? 4.2f : 3.6f, 0xFFFFFFFF);
    }

    public static void chip(DrawContext ctx, int x, int y, int w, int h, String text, boolean highlight) {
        Render2D.roundRect(ctx, x, y, w, h, Math.min(4, h / 2), highlight ? ColorUtil.withAlpha(Theme.accent(), 90) : Theme.SURFACE_2);
        Render2D.centeredText(ctx, text, x + w / 2, y + (h - 8) / 2, highlight ? 0xFFFFFFFF : Theme.TEXT_DIM, false);
    }

    /** Checkerboard to preview transparent colors. */
    public static void checker(DrawContext ctx, int x, int y, int w, int h) {
        for (int yy = 0; yy < h; yy += 3) for (int xx = 0; xx < w; xx += 3)
            ctx.fill(x + xx, y + yy, x + Math.min(w, xx + 3), y + Math.min(h, yy + 3), ((xx + yy) / 3) % 2 == 0 ? 0xFF888888 : 0xFFCCCCCC);
    }

    public static void logo(DrawContext ctx, int x, int y, float scale, float alpha) {
        String a = "KRIVETKA", b = " CLIENT";
        var m = ctx.getMatrices();
        m.pushMatrix();
        m.translate(x, y);
        m.scale(scale, scale);
        int cx = 0;
        for (int i = 0; i < a.length(); i++) {
            String ch = String.valueOf(a.charAt(i));
            int c = ColorUtil.lerp(Theme.accent(), Theme.accent2(), i / (float) (a.length() - 1));
            Render2D.boldText(ctx, ch, cx, 0, ColorUtil.mulAlpha(c, alpha));
            cx += Render2D.boldWidth(ch) + 1;
        }
        Render2D.text(ctx, b, cx, 0, ColorUtil.mulAlpha(Theme.TEXT, alpha), false);
        m.popMatrix();
    }

    public static int logoWidth(float scale) {
        int w = 0; for (char c : "KRIVETKA".toCharArray()) w += Render2D.boldWidth(String.valueOf(c)) + 1;
        return Math.round((w + Render2D.width(" CLIENT")) * scale);
    }
}
