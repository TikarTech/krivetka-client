package dev.krivetka.client.gui.tools;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.gui.kit.KitScreen;
import dev.krivetka.client.module.world.WorldMarkersModule;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import dev.krivetka.client.waypoint.Waypoints;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

/** World Markers manager for the current world. */
public final class WaypointsScreen extends KitScreen {
    private static boolean allDims;
    public WaypointsScreen(Screen parent) { super("World Markers", parent); prefW = 480; prefH = 300; }

    @Override protected void content(DrawContext ctx, int mx, int my, float delta) {
        subtitle = Waypoints.worldKey().replaceFirst("^(sp|mp):", "") + "  \u2022  " + Waypoints.dim().replace("minecraft:", "");
        int x = px + 10, y = py + 32;
        button(ctx, mx, my, x, y, 90, 16, "+ Add here", 0, () -> {
            var pl = client.player;
            if (pl != null) Waypoints.add(Waypoints.freeName("Marker"), Math.floor(pl.getX()) + 0.5, Math.floor(pl.getY()), Math.floor(pl.getZ()) + 0.5, WorldMarkersModule.PALETTE[Waypoints.all().size() % WorldMarkersModule.PALETTE.length], "marker");
        });
        chip(ctx, mx, my, x + 96, y, 90, 16, allDims ? "All dimensions" : "This dimension", allDims, () -> allDims = !allDims);
        if (!WorldMarkersModule.INSTANCE.isEnabled()) button(ctx, mx, my, px + pw - 120, y, 110, 16, "Enable markers", 1, () -> WorldMarkersModule.INSTANCE.setEnabled(true));
        List<Waypoints.Point> list = new ArrayList<>(allDims ? Waypoints.all() : Waypoints.here());
        var pl = client.player;
        if (pl != null) list.sort(Comparator.comparingDouble(p -> pl.squaredDistanceTo(p.x, p.y, p.z)));
        int top = y + 22;
        int ry = beginScroll(ctx, "wp", px + 8, top, pw - 16, py + ph - 12 - top);
        if (list.isEmpty()) { Render2D.text(ctx, "No markers yet. Press " + dev.krivetka.client.keybind.KeybindManager.keyName(WorldMarkersModule.INSTANCE.addKey.key()) + " in game or use + Add here.", px + 14, ry + 6, Theme.TEXT_FAINT, false); ry += 20; }
        for (Waypoints.Point p : list) {
            int rh = 24;
            if (rowVisible(ry, rh)) {
                Render2D.roundRect(ctx, px + 10, ry, pw - 22, rh - 2, 5, Theme.SURFACE_2);
                Render2D.roundRect(ctx, px + 14, ry + 6, 10, 10, 3, p.color);
                region(px + 14, ry + 6, 10, 10, b -> { int i = 0; for (int k = 0; k < WorldMarkersModule.PALETTE.length; k++) if (WorldMarkersModule.PALETTE[k] == p.color) i = k; p.color = WorldMarkersModule.PALETTE[(i + 1) % WorldMarkersModule.PALETTE.length]; Waypoints.save(); });
                String id = "n" + System.identityHashCode(p);
                field(ctx, mx, my, id, px + 30, ry + 3, 120, 16, p.name, "Name", false, v -> { if (!v.isBlank()) { p.name = v.trim(); Waypoints.save(); } });
                String info = (int) p.x + " " + (int) p.y + " " + (int) p.z + (allDims ? "  " + p.dim.replace("minecraft:", "") : "");
                if (pl != null && p.dim.equals(Waypoints.dim())) info += "   " + Math.round(Math.sqrt(pl.squaredDistanceTo(p.x, p.y, p.z))) + " m";
                Render2D.text(ctx, info, px + 158, ry + 7, p.death() ? ColorUtil.lerp(Theme.DANGER, Theme.TEXT_DIM, 0.4f) : Theme.TEXT_DIM, false);
                toggle(ctx, mx, my, px + pw - 66, ry + 5, "v" + id, p.visible, () -> { p.visible = !p.visible; Waypoints.save(); });
                button(ctx, mx, my, px + pw - 38, ry + 3, 22, 16, "\u2716", 2, () -> Waypoints.remove(p));
            }
            ry += rh;
        }
        endScroll(ctx, ry);
    }
}
