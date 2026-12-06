package dev.krivetka.client.module.hud;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.gui.mainmenu.KrivetkaTitleScreen;
import dev.krivetka.client.gui.widget.Paint;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;

/** Client logo (shrimp icon + KRIVETKA wordmark). */
public final class LogoElement extends HudElement {
    private final BoolSetting icon = bool("icon", "Icon", "Show the shrimp icon", true);
    private final BoolSetting wordmark = bool("wordmark", "Wordmark", "Show the KRIVETKA CLIENT text", true);
    private final ModeSetting iconColor = mode("icon_color", "Icon color", "Icon tint", "Accent", "Accent", "White", "Custom");
    private final ColorSetting custom = color("custom", "Custom color", "", 0xFFFF7A59).visibleWhen(() -> iconColor.is("Custom"));
    private final ModeSetting animation = mode("animation", "Animation", "Icon animation", "Pulse", "None", "Pulse", "Bob", "Spin");
    private final NumberSetting iconSize = num("icon_size", "Icon size", "", 16, 8, 48, 1, " px");

    public LogoElement() { super("hud_logo", "Logo", "Client logo with animation", false, 0.0, 0.04); background.set(false); }

    @Override public void resetToDefaults() { super.resetToDefaults(); background.set(false); }

    @Override protected void draw(DrawContext ctx, boolean preview) {
        int s = iconSize.i();
        int x = 4;
        int hh = Math.max(s, 10) + 8;
        if (icon.on()) {
            double t = System.currentTimeMillis() / 1000.0;
            float pulse = animation.is("Pulse") ? (float) (0.85 + 0.15 * Math.sin(t * 3)) : 1f;
            float bob = animation.is("Bob") ? (float) Math.sin(t * 2.5) * 1.5f : 0f;
            int tint = switch (iconColor.get()) { case "White" -> 0xFFFFFFFF; case "Custom" -> custom.argb() | 0xFF000000; default -> Theme.accent(); };
            tint = ColorUtil.mulAlpha(tint, pulse * Render2D.alpha());
            var m = ctx.getMatrices();
            m.pushMatrix();
            m.translate(x + s / 2f, hh / 2f + bob);
            if (animation.is("Spin")) m.rotate((float) ((t * 1.5) % (Math.PI * 2)));
            ctx.drawTexture(RenderPipelines.GUI_TEXTURED, KrivetkaTitleScreen.SHRIMP, -s / 2, -s / 2, 0, 0, s, s, 64, 64, 64, 64, tint);
            m.popMatrix();
            x += s + 4;
        }
        if (wordmark.on()) {
            Paint.logo(ctx, x, (hh - 8) / 2, 1f, Render2D.alpha());
            x += Paint.logoWidth(1f);
        }
        w = x + 4; h = hh;
    }
}
