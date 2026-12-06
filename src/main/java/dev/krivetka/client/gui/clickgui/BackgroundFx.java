package dev.krivetka.client.gui.clickgui;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.module.ui.ThemeModule;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.ImageFiles;
import dev.krivetka.client.util.Render2D;
import java.nio.file.Path;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;

/** Background Customizer: gradient / animated / image backgrounds behind client menus (after the blur + dim). */
public final class BackgroundFx {
    private BackgroundFx() {}

    public static Path imagePath() {
        ThemeModule t = ThemeModule.INSTANCE;
        if (t == null || t.bgImage.get().isBlank()) return null;
        try {
            Path p = Path.of(t.bgImage.get());
            return p.isAbsolute() ? p : dev.krivetka.client.config.ConfigManager.dir().resolve("backgrounds").resolve(t.bgImage.get());
        } catch (Exception e) { return null; }
    }

    public static void draw(DrawContext ctx, int w, int h) {
        ThemeModule t = ThemeModule.INSTANCE;
        if (t == null) return;
        float op = t.bgOpacity.f() / 100f, in = t.bgIntensity.f() / 100f;
        switch (t.background.get()) {
            case "Gradient" -> {
                int a = Math.round(255 * op * (0.35f + 0.65f * in));
                ctx.fillGradient(0, 0, w, h, ColorUtil.withAlpha(Theme.accent(), Math.round(a * 0.55f)), ColorUtil.withAlpha(ColorUtil.lerp(Theme.accent2(), 0xFF000000, 0.5f), a));
            }
            case "Animated" -> {
                double time = System.currentTimeMillis() / 1000.0 * (0.3 + in);
                ctx.fill(0, 0, w, h, ColorUtil.withAlpha(0x06060A, Math.round(160 * op)));
                for (int i = 0; i < 5; i++) {
                    double ph = i * 1.7;
                    float cx = (float) (w * (0.5 + 0.38 * Math.sin(time * 0.31 + ph)));
                    float cy = (float) (h * (0.5 + 0.36 * Math.cos(time * 0.23 + ph * 1.3)));
                    float r = Math.min(w, h) * (0.22f + 0.06f * i);
                    int col = i % 2 == 0 ? Theme.accent() : Theme.accent2();
                    Render2D.glow(ctx, cx - r / 2, cy - r / 2, r, r, r / 2, r * 0.6f, ColorUtil.withAlpha(col, Math.round(70 * op * (0.4f + in))));
                }
            }
            case "Image" -> {
                Path p = imagePath();
                ImageFiles.Img img = ImageFiles.get(p);
                if (img == null) return;
                // cover the screen, keep aspect ratio
                float s = Math.max(w / (float) img.w(), h / (float) img.h());
                int dw = Math.round(img.w() * s), dh = Math.round(img.h() * s);
                int col = ColorUtil.withAlpha(0xFFFFFF, Math.round(255 * op));
                ctx.drawTexture(RenderPipelines.GUI_TEXTURED, img.id(), (w - dw) / 2, (h - dh) / 2, 0, 0, dw, dh, img.w(), img.h(), img.w(), img.h(), col);
            }
            default -> { }
        }
    }
}
