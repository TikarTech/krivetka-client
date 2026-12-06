package dev.krivetka.client.render;

import dev.krivetka.client.render.gui.ProcBgState;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import org.joml.Matrix3x2f;

/** Animated procedural backgrounds rendered by one GLSL shader (menu, loading screen, previews). */
public final class ProcBg {
    private ProcBg() {}
    public static final String[] STYLES = {"Topography", "Topography Neon", "Flow Waves", "Aurora", "Nebula", "Galaxy",
            "Synthwave", "Shrimp Reef", "Plasma", "Hex Pulse", "Warp Stars", "Halftone", "Space Horizon", "Liquid Gradient"};
    /** Suggested colours per style: line/primary, secondary, background. */
    public static final int[][] DEFAULTS = {
            {0xFFE9E4DA, 0xFFFFB38A, 0xFF16181D}, {0xFFFF7A59, 0xFF8A5CFF, 0xFF07070C}, {0xFF5EE7FF, 0xFFB16CFF, 0xFF070A14},
            {0xFF3DFFB0, 0xFF8A5CFF, 0xFF040814}, {0xFFFF5FA2, 0xFF5B8CFF, 0xFF05040C}, {0xFF9FB6FF, 0xFFFF9A6B, 0xFF020208},
            {0xFFFF3EA5, 0xFFFFC94A, 0xFF120626}, {0xFF9CF6FF, 0xFFFF9A7A, 0xFF03283F}, {0xFFFF6B4A, 0xFF7A5CFF, 0xFF0B0618},
            {0xFFFF7A59, 0xFF4ADEFF, 0xFF090A10}, {0xFFFFFFFF, 0xFF8AD8FF, 0xFF020209}, {0xFFFF8A65, 0xFF7C6CFF, 0xFF0A0A10},
            {0xFF4FB8FF, 0xFF9AE6FF, 0xFF010208}, {0xFFFF6B8B, 0xFF6B8BFF, 0xFF0A0812}};
    private static final long START = System.nanoTime();

    public static int index(String name) {
        for (int i = 0; i < STYLES.length; i++) if (STYLES[i].equals(name)) return i;
        return 0;
    }

    public static float time() { return (float) (((System.nanoTime() - START) / 1e9) % 3600.0); }

    /**
     * @param scale  -1..1 (zoom, 0 = default), speed -1..1 (0 = default), line -1..1 (line thickness), intensity 0..3
     */
    public static void draw(DrawContext ctx, int x, int y, int w, int h, int style, int c1, int c2, int c3,
                            float scale, float speed, float line, float intensity) {
        if (w <= 0 || h <= 0) return;
        Matrix3x2f pose = new Matrix3x2f(ctx.getMatrices());
        ScreenRect scissor = ctx.scissorStack.peekLast();
        ScreenRect bounds = new ScreenRect(x, y, w, h).transformEachVertex(pose);
        if (scissor != null) { bounds = scissor.intersection(bounds); if (bounds == null) return; }
        float a = dev.krivetka.client.util.Render2D.alpha();
        if (a < 1f) c1 = ((Math.round((c1 >>> 24) * a)) << 24) | (c1 & 0xFFFFFF);
        ctx.state.addSimpleElement(new ProcBgState(pose, x, y, x + w, y + h, style, time(), c1, c2, c3, scale, speed, line, intensity, scissor, bounds));
    }
}
