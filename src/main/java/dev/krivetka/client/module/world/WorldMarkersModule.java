package dev.krivetka.client.module.world;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.notification.Notifications;
import dev.krivetka.client.render.Overlays;
import dev.krivetka.client.render.Projection;
import dev.krivetka.client.render.fx.FxDraw;
import dev.krivetka.client.render.fx.WorldFx;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import dev.krivetka.client.waypoint.Waypoints;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import org.lwjgl.glfw.GLFW;

/** World Markers: waypoints with beams and labels, per world and dimension. Manage them in Tools > World Markers. */
public final class WorldMarkersModule extends Module implements WorldFx.Renderer, Overlays.Overlay {
    public static WorldMarkersModule INSTANCE;
    public static final int[] PALETTE = {0xFFFF7A2E, 0xFFFF3B4E, 0xFFFFD23F, 0xFF5CE17A, 0xFF3EC5FF, 0xFF7A6BFF, 0xFFFF6BD5, 0xFFFFFFFF};
    public final KeySetting addKey = keySetting("add_key", "Add marker key", "Creates a marker at your position", GLFW.GLFW_KEY_B);
    private final BoolSetting beams = bool("beams", "Beams", "Light beam at each marker", true);
    private final NumberSetting beamHeight = num("beam_height", "Beam height", "", 64, 8, 256, 8, " b").visibleWhen(beams::on);
    private final BoolSetting labels = bool("labels", "Labels", "Name and distance on screen", true);
    private final BoolSetting deaths = bool("deaths", "Death markers", "Show death markers", true);
    private final NumberSetting maxDist = num("max_dist", "Max distance", "Hide markers further away (0 = unlimited)", 0, 0, 10000, 100, " m");
    private final NumberSetting labelScale = num("label_scale", "Label size", "", 1, 0.5, 2, 0.1, "x");
    private int nextColor;

    public WorldMarkersModule() { super("world_markers", "World Markers", "Waypoints with beams and distance labels", Category.WORLD, true); INSTANCE = this; }

    @Override public void onKeyBind(KeySetting k) {
        if (k != addKey) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        var p = Waypoints.add(Waypoints.freeName("Marker"), Math.floor(mc.player.getX()) + 0.5, Math.floor(mc.player.getY()), Math.floor(mc.player.getZ()) + 0.5, PALETTE[nextColor++ % PALETTE.length], "marker");
        Notifications.push("Marker added", p.name + "  " + (int) p.x + " " + (int) p.y + " " + (int) p.z, Notifications.Kind.SUCCESS, "Game");
    }

    private boolean show(Waypoints.Point p) {
        if (!p.visible || (p.death() && !deaths.on())) return false;
        MinecraftClient mc = MinecraftClient.getInstance();
        return maxDist.get() <= 0 || mc.player.squaredDistanceTo(p.x, p.y, p.z) < maxDist.get() * maxDist.get();
    }

    @Override public void renderWorld(float td) {
        if (!beams.on()) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        var vc = FxDraw.begin("white", true);
        for (Waypoints.Point p : Waypoints.here()) {
            if (!show(p)) continue;
            double d = Math.sqrt(mc.player.squaredDistanceTo(p.x, p.y, p.z));
            float r = (float) Math.max(0.12, Math.min(1.5, d / 80));
            int c = p.color;
            int a = (int) Math.max(40, Math.min(150, d * 3));
            FxDraw.wall(vc, p.x, p.y, p.y + beamHeight.get(), p.z, r, 8, 0, i -> ColorUtil.withAlpha(c, a), 0.2f);
        }
        FxDraw.end();
    }

    @Override public void renderOverlay(DrawContext ctx, float td, int sw, int sh) {
        if (!labels.on()) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        for (Waypoints.Point p : Waypoints.here()) {
            if (!show(p)) continue;
            float[] s = Projection.project(p.x, p.y + 1.2, p.z);
            if (s == null) continue;
            double d = Math.sqrt(mc.player.squaredDistanceTo(p.x, p.y, p.z));
            String t = (p.death() ? "\u2620 " : "\u2691 ") + p.name + "  " + (d < 1000 ? Math.round(d) + "m" : String.format("%.1fkm", d / 1000));
            float sc = labelScale.f();
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().translate(s[0], s[1]);
            ctx.getMatrices().scale(sc, sc);
            int w = Render2D.width(t);
            Render2D.roundRect(ctx, -w / 2f - 4, -6, w + 8, 13, 3, 0x9A000000);
            Render2D.roundRect(ctx, -w / 2f - 4, 6, w + 8, 1, 0, p.color);
            Render2D.text(ctx, t, -w / 2, -3, 0xFFFFFFFF, false);
            ctx.getMatrices().popMatrix();
        }
    }
}
