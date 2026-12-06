package dev.krivetka.client.module.hud;

import dev.krivetka.client.gui.Theme;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import dev.krivetka.client.waypoint.Waypoints;
import net.minecraft.block.BlockState;
import net.minecraft.block.MapColor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

/**
 * MiniMap: top-down map rendered from the chunks the client has loaded (block map colours with height shading),
 * with players, mobs and world markers. Nothing is read from the server beyond normal chunk data.
 */
public final class MinimapElement extends HudElement {
    public static MinimapElement INSTANCE;
    private static final int N = 128;
    private final NumberSetting size = num("size", "Map size", "On-screen size", 90, 50, 200, 2, " px");
    private final NumberSetting zoom = num("zoom", "Range", "Blocks from the centre to the edge", 48, 16, 256, 8, " blocks");
    private final ModeSetting shape = mode("shape", "Shape", "", "Circle", "Circle", "Square");
    private final BoolSetting rotate = bool("rotate", "Rotate with view", "Off = north is always up", true);
    private final BoolSetting players = bool("players", "Players", "Show other players", true);
    private final BoolSetting mobs = bool("mobs", "Mobs", "Show hostile mobs", true);
    private final BoolSetting markers = bool("markers", "World markers", "Show World Markers and death points", true);
    private final BoolSetting coords = bool("coords", "Coordinates", "Coordinates under the map", true);
    private final ModeSetting rate = mode("rate", "Update rate", "How often the terrain is redrawn", "Normal", "Low", "Normal", "High");
    private final BoolSetting cave = bool("cave", "Cave mode underground", "Show the layer around you when you are underground or in the Nether", true);

    private NativeImage img;
    private NativeImageBackedTexture tex;
    private Identifier id;
    private double cx, cz, scale = 1;
    private int timer;
    private boolean drawn;

    public MinimapElement() { super("hud_minimap", "MiniMap", "Top-down map of loaded chunks with players and markers", false, 1.0, 0.0); INSTANCE = this; }

    private void ensure() {
        if (img != null) return;
        img = new NativeImage(N, N, false);
        tex = new NativeImageBackedTexture(() -> "krivetka minimap", img);
        id = Identifier.of("krivetka", "minimap");
        MinecraftClient.getInstance().getTextureManager().registerTexture(id, tex);
    }

    @Override protected void onDisable() {
        if (tex != null) { MinecraftClient.getInstance().getTextureManager().destroyTexture(id); tex = null; img = null; }
    }

    @Override public void update() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) return;
        int every = rate.is("Low") ? 10 : rate.is("High") ? 2 : 5;
        if (++timer < every && drawn) return;
        timer = 0;
        ensure();
        refresh(mc.world, mc.player);
        tex.upload();
        drawn = true;
    }

    private void refresh(World w, PlayerEntity p) {
        cx = p.getX(); cz = p.getZ();
        scale = zoom.get() * 2 / N;
        boolean ceiling = w.getDimension().hasCeiling();
        int py = p.getBlockY();
        boolean under = cave.on() && (ceiling || (!w.isSkyVisible(p.getBlockPos().up()) && py < w.getTopY(Heightmap.Type.WORLD_SURFACE, p.getBlockX(), p.getBlockZ()) - 4));
        BlockPos.Mutable m = new BlockPos.Mutable();
        boolean circle = shape.is("Circle");
        int[] prevH = new int[N];
        for (int iz = -1; iz < N; iz++) {
            for (int ix = 0; ix < N; ix++) {
                int bx = (int) Math.floor(cx + (ix - N / 2 + 0.5) * scale), bz = (int) Math.floor(cz + (iz - N / 2 + 0.5) * scale);
                int top;
                if (!w.getChunkManager().isChunkLoaded(bx >> 4, bz >> 4)) { if (iz >= 0) img.setColorArgb(ix, iz, 0); prevH[ix] = Integer.MIN_VALUE; continue; }
                if (under) {
                    top = Integer.MIN_VALUE;
                    for (int y = py + 2; y > py - 24; y--) {
                        m.set(bx, y, bz);
                        BlockState s = w.getBlockState(m);
                        if (!s.isAir() && w.getBlockState(m.up()).isAir()) { top = y; break; }
                    }
                } else top = w.getTopY(Heightmap.Type.WORLD_SURFACE, bx, bz) - 1;
                if (iz < 0) { prevH[ix] = top; continue; }
                int argb;
                if (top == Integer.MIN_VALUE) argb = 0xFF101014;
                else {
                    m.set(bx, top, bz);
                    BlockState s = w.getBlockState(m);
                    MapColor mc = s.getMapColor(w, m);
                    int rgb = mc == MapColor.CLEAR ? 0x303038 : mc.color;
                    float shade = 1f;
                    if (mc == MapColor.WATER_BLUE) {
                        int depth = 0;
                        for (int d = 1; d < 12; d++) { m.set(bx, top - d, bz); if (!w.getFluidState(m).isEmpty()) depth++; else break; }
                        shade = 1.05f - Math.min(0.45f, depth * 0.05f);
                    } else if (prevH[ix] != Integer.MIN_VALUE) {
                        shade = top > prevH[ix] ? 1.12f : top < prevH[ix] ? 0.82f : 1f;
                    }
                    int r = clamp(((rgb >> 16) & 255) * shade), g = clamp(((rgb >> 8) & 255) * shade), b = clamp((rgb & 255) * shade);
                    argb = 0xFF000000 | (r << 16) | (g << 8) | b;
                }
                if (circle) {
                    double dx = ix - N / 2 + 0.5, dz = iz - N / 2 + 0.5;
                    double d = Math.sqrt(dx * dx + dz * dz);
                    if (d > N / 2.0) argb = 0;
                    else if (d > N / 2.0 - 1.2) argb = (argb & 0xFFFFFF) | (Math.round((float) (N / 2.0 - d) / 1.2f * 255) << 24);
                }
                img.setColorArgb(ix, iz, argb);
                prevH[ix] = top;
            }
        }
    }

    private static int clamp(float v) { return Math.max(0, Math.min(255, Math.round(v))); }

    @Override protected void draw(DrawContext ctx, boolean preview) {
        MinecraftClient mc = MinecraftClient.getInstance();
        int s = size.i();
        w = s + 8; h = s + 8 + (coords.on() ? 11 : 0);
        int x0 = 4, y0 = 4;
        float c = s / 2f;
        boolean circle = shape.is("Circle");
        if (circle) Render2D.circle(ctx, x0 + c, y0 + c, c + 1.5f, ColorUtil.withAlpha(Theme.accent(), 200));
        else Render2D.roundRect(ctx, x0 - 1, y0 - 1, s + 2, s + 2, 3, ColorUtil.withAlpha(Theme.accent(), 200));
        if (mc.player == null || id == null || !drawn) {
            if (circle) Render2D.circle(ctx, x0 + c, y0 + c, c, 0xFF1C2A1C); else ctx.fill(x0, y0, x0 + s, y0 + s, 0xFF1C2A1C);
            Render2D.text(ctx, "N", x0 + (int) c - 2, y0 + 2, 0xFFFFFFFF, true);
            if (coords.on()) Render2D.text(ctx, "128 64 -256", x0, y0 + s + 3, text(), textShadow.on());
            return;
        }
        float td = mc.getRenderTickCounter().getTickProgress(true);
        double px = net.minecraft.util.math.MathHelper.lerp(td, mc.player.lastX, mc.player.getX());
        double pz = net.minecraft.util.math.MathHelper.lerp(td, mc.player.lastZ, mc.player.getZ());
        float yaw = mc.player.getYaw(td);
        float k = s / (float) N; // screen px per map px
        float rot = rotate.on() ? (float) Math.toRadians(180 - yaw) : 0;
        var m = ctx.getMatrices();
        if (!circle) ctx.enableScissor(x0, y0, x0 + s, y0 + s);
        m.pushMatrix();
        m.translate(x0 + c, y0 + c);
        m.rotate(rot);
        float offX = (float) ((cx - px) / scale * k), offZ = (float) ((cz - pz) / scale * k);
        m.translate(offX, offZ);
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, id, -Math.round(c), -Math.round(c), 0, 0, s, s, N, N, N, N);
        m.popMatrix();
        // entities and markers
        double range = zoom.get();
        if (markers.on()) for (Waypoints.Point wp : Waypoints.here()) {
            if (!wp.visible) continue;
            dot(ctx, x0, y0, c, rot, wp.x - px, wp.z - pz, range, wp.death() ? 0xFFFF4D5E : wp.color | 0xFF000000, 3, true, circle);
        }
        for (Entity e : mc.world.getEntities()) {
            if (e == mc.player) continue;
            boolean pl = e instanceof PlayerEntity, mob = e instanceof Monster;
            if (!(pl && players.on() || mob && mobs.on())) continue;
            double ex = net.minecraft.util.math.MathHelper.lerp(td, e.lastX, e.getX()) - px, ez = net.minecraft.util.math.MathHelper.lerp(td, e.lastZ, e.getZ()) - pz;
            dot(ctx, x0, y0, c, rot, ex, ez, range, pl ? 0xFFFFFFFF : 0xFFFF5050, pl ? 2 : 1.5f, false, circle);
        }
        // player arrow
        m.pushMatrix();
        m.translate(x0 + c, y0 + c);
        if (!rotate.on()) m.rotate((float) Math.toRadians(yaw + 180));
        Render2D.circle(ctx, 0, 0, 3f, 0xFF000000);
        Render2D.circle(ctx, 0, 0, 2.2f, Theme.accent());
        ctx.fill(-1, -6, 1, -2, 0xFFFFFFFF);
        m.popMatrix();
        if (!circle) ctx.disableScissor();
        // north marker
        double nAng = rot;
        float nx = (float) (x0 + c + Math.sin(-nAng) * 0 + Math.sin(nAng) * 0);
        float nr = c - 5;
        float nxp = x0 + c + (float) Math.sin(-rot + Math.PI) * -nr * 0, nyp;
        nxp = x0 + c - (float) Math.sin(rot) * nr * -1 * -1;
        nxp = x0 + c + (float) (-Math.sin(rot)) * -nr;
        nyp = y0 + c + (float) (-Math.cos(rot)) * nr;
        nxp = x0 + c + (float) Math.sin(rot) * nr * -1;
        Render2D.text(ctx, "N", Math.round(nxp) - 2, Math.round(nyp) - 4, 0xFFFFFFFF, true);
        if (coords.on()) {
            String t = mc.player.getBlockX() + " " + mc.player.getBlockY() + " " + mc.player.getBlockZ();
            Render2D.text(ctx, t, x0 + (s - Render2D.width(t)) / 2, y0 + s + 3, text(), textShadow.on());
        }
    }

    private void dot(DrawContext ctx, int x0, int y0, float c, float rot, double dx, double dz, double range, int color, float r, boolean clampEdge, boolean circle) {
        float sx = (float) (dx / range * c), sz = (float) (dz / range * c);
        double cs = Math.cos(rot), sn = Math.sin(rot);
        float rx = (float) (sx * cs - sz * sn), rz = (float) (sx * sn + sz * cs);
        float lim = c - 3;
        float d = circle ? (float) Math.sqrt(rx * rx + rz * rz) : Math.max(Math.abs(rx), Math.abs(rz));
        if (d > lim) { if (!clampEdge) return; rx *= lim / d; rz *= lim / d; }
        Render2D.circle(ctx, x0 + c + rx, y0 + c + rz, r + 0.8f, 0xC0000000);
        Render2D.circle(ctx, x0 + c + rx, y0 + c + rz, r, color);
    }
}
