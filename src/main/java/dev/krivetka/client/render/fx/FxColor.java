package dev.krivetka.client.render.fx;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.util.ColorUtil;

/** Animated colour schemes shared by all world effects. */
public final class FxColor {
    private FxColor() {}
    public static final String[] MODES = {"Theme", "Rainbow", "Astolfo", "Custom"};

    /** @param offset 0..1 position along the effect (gives gradients / waves). */
    public static int get(String mode, int custom, float offset) {
        double t = System.currentTimeMillis() / 1000.0;
        return switch (mode) {
            case "Rainbow" -> ColorUtil.fromHsv((float) ((t * 0.25 + offset) % 1.0), 0.6f, 1f, 255);
            case "Astolfo" -> {
                // pink → violet → cyan wave, like the classic "astolfo" scheme
                float w = (float) (0.5 + 0.5 * Math.sin((t * 0.8 + offset * 2.0) * Math.PI));
                yield ColorUtil.fromHsv(0.48f + 0.42f * w, 0.55f, 1f, 255);
            }
            case "Custom" -> custom | 0xFF000000;
            default -> {
                float w = (float) (0.5 + 0.5 * Math.sin((t * 1.2 + offset * 2.0) * Math.PI));
                yield ColorUtil.lerp(Theme.accent(), Theme.accent2(), w);
            }
        };
    }
}
