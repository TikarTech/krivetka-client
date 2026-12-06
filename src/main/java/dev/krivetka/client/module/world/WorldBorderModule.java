package dev.krivetka.client.module.world;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.render.Overlays;
import dev.krivetka.client.render.fx.FxDraw;
import dev.krivetka.client.render.fx.WorldFx;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** World Border Visualizer: glowing grid wall near the border and a distance indicator. */
public final class WorldBorderModule extends Module implements WorldFx.Renderer, Overlays.Overlay {
    public final NumberSetting showWithin = num("within", "Show within", "Draw the wall when the border is closer than this", 48, 8, 256, 8, " m");
    public final ColorSetting color = color("color", "Colour", "", 0xFF4DA6FF);
    public final BoolSetting dangerColor = bool("danger", "Red when close", "Wall turns red near the border", true);
    public final BoolSetting distance = bool("distance", "Distance on screen", "Show the distance to the border", true);
    public final NumberSetting height = num("height", "Wall height", "", 12, 4, 48, 2, " b");

    public WorldBorderModule() { super("world_border", "World Border", "Visualise the world border and your distance to it", Category.WORLD, false); }

    private double dist() {
        var mc = MinecraftClient.getInstance();
        return mc.world.getWorldBorder().getDistanceInsideBorder(mc.player);
    }

    @Override public void renderWorld(float td) {
        var mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) return;
        var wb = mc.world.getWorldBorder();
        double d = dist();
        if (d > showWithin.get()) return;
        double px = mc.player.getX(), py = mc.player.getY(), pz = mc.player.getZ();
        float near = (float) Math.max(0, 1 - d / showWithin.get());
        int base = dangerColor.on() ? ColorUtil.lerp(color.argb() | 0xFF000000, 0xFFFF3B30, Math.max(0, 1 - (float) d / 12f)) : color.argb() | 0xFF000000;
        var vc = FxDraw.begin("white", true);
        double span = 24, y0 = py - height.get() / 2, y1 = py + height.get() / 2;
        double w = wb.getBoundWest(), e = wb.getBoundEast(), n = wb.getBoundNorth(), s = wb.getBoundSouth();
        double[][] walls = {{w, 0}, {e, 0}, {n, 1}, {s, 1}};
        for (double[] wl : walls) {
            boolean xWall = wl[1] == 0;
            double fixed = wl[0];
            double off = xWall ? Math.abs(px - fixed) : Math.abs(pz - fixed);
            if (off > showWithin.get()) continue;
            double c0 = (xWall ? pz : px) - span, c1 = (xWall ? pz : px) + span;
            if (xWall) { c0 = Math.max(c0, n); c1 = Math.min(c1, s); } else { c0 = Math.max(c0, w); c1 = Math.min(c1, e); }
            int a = (int) (40 + 120 * near);
            for (double c = Math.floor(c0); c < c1; c += 1) {
                for (double y = Math.floor(y0); y < y1; y += 1) {
                    boolean grid = ((int) c + (int) y) % 2 == 0;
                    int col = ColorUtil.withAlpha(base, grid ? a / 3 : a / 6);
                    double fade = 1 - Math.min(1, Math.hypot(c - (xWall ? pz : px), y - py) / span);
                    col = ColorUtil.mulAlpha(col, (float) fade);
                    if (xWall) FxDraw.quad(vc, fixed, y, c, fixed, y, c + 1, fixed, y + 1, c + 1, fixed, y + 1, c, col, col, col, col, 0, 1);
                    else FxDraw.quad(vc, c, y, fixed, c + 1, y, fixed, c + 1, y + 1, fixed, c, y + 1, fixed, col, col, col, col, 0, 1);
                }
            }
        }
        FxDraw.end();
    }

    @Override public void renderOverlay(DrawContext ctx, float td, int sw, int sh) {
        if (!distance.on()) return;
        double d = dist();
        if (d > showWithin.get() * 2) return;
        String t = String.format("World border: %.0f m", Math.max(0, d));
        int col = d < 12 ? 0xFFFF4D5E : 0xFFFFFFFF;
        int tw = Render2D.width(t) + 10;
        Render2D.roundRect(ctx, sw / 2f - tw / 2f, sh - 74, tw, 13, 4, 0x90000000);
        Render2D.centeredText(ctx, t, sw / 2, sh - 71, col, false);
    }
}
