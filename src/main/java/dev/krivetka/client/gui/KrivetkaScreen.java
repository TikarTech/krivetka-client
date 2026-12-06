package dev.krivetka.client.gui;

import net.minecraft.client.gui.DrawContext;

/** Marker for client screens: enables the theme-controlled background blur. */
public interface KrivetkaScreen {
    /** Y where notifications start (stacking down from the top-right) on this screen, or -1 for the default bottom-right. */
    default int notificationTop() { return -1; }

    /** Blurs everything drawn so far (world / panorama / parent) and dims it. Safe to call more than once per frame. */
    static void backdrop(DrawContext ctx, int w, int h, float dim) {
        var tm = dev.krivetka.client.module.ui.ThemeModule.INSTANCE;
        boolean bgBlur = tm == null || tm.background.is("Blur") || (!tm.background.is("None") && tm.bgBlurWorld.on());
        if (Theme.blur() && bgBlur) {
            try { ctx.applyBlur(); } catch (IllegalStateException alreadyBlurred) { }
        }
        int a = Math.round(Math.max(0, Math.min(1, dim)) * 255);
        if (a > 0) ctx.fillGradient(0, 0, w, h, (Math.round(a * 0.8f) << 24) | 0x05050A, (a << 24) | 0x05050A);
        dev.krivetka.client.gui.clickgui.BackgroundFx.draw(ctx, w, h);
    }
}
