package dev.krivetka.client.module.combat;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.render.Overlays;
import dev.krivetka.client.render.Projection;
import dev.krivetka.client.render.fx.FxDraw;
import dev.krivetka.client.render.fx.WorldFx;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import dev.krivetka.client.util.Render2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.vehicle.TntMinecartEntity;
import net.minecraft.util.math.Vec3d;

/** TNT Timer: remaining fuse of primed TNT (and TNT minecarts / charging creepers) with an optional blast radius ring. */
public final class TntTimerModule extends Module implements Overlays.Overlay, WorldFx.Renderer {
    private final NumberSetting range = num("range", "Range", "Show within this distance", 32, 8, 96, 4, " m");
    private final BoolSetting creepers = bool("creepers", "Creepers", "Show creeper fuse progress", true);
    private final BoolSetting radius = bool("radius", "Blast radius", "Draw the explosion radius on the ground", true);
    private final BoolSetting ticks = bool("ticks", "Show ticks", "Show ticks instead of seconds", false);
    private final NumberSetting scale = num("scale", "Size", "Text size", 1.2, 0.6, 3, 0.1, "x");
    public int shown;

    public TntTimerModule() { super("tnt_timer", "TNT Timer", "Countdown above primed TNT", Category.WORLD, false); }

    private boolean inRange(Entity e) { return e.squaredDistanceTo(MinecraftClient.getInstance().player) < range.get() * range.get(); }

    @Override public void renderOverlay(DrawContext ctx, float td, int sw, int sh) {
        MinecraftClient mc = MinecraftClient.getInstance();
        shown = 0;
        for (Entity e : mc.world.getEntities()) {
            if (!inRange(e)) continue;
            String text; float frac;
            if (e instanceof TntEntity t) { int f = t.getFuse(); text = ticks.on() ? f + "t" : String.format("%.1fs", Math.max(0, f - td) / 20f); frac = Math.min(1, f / 80f); }
            else if (e instanceof TntMinecartEntity m && m.isPrimed()) { int f = m.getFuseTicks(); text = ticks.on() ? f + "t" : String.format("%.1fs", f / 20f); frac = Math.min(1, f / 80f); }
            else if (creepers.on() && e instanceof CreeperEntity c && c.getLerpedFuseTime(td) > 0) { float p = c.getLerpedFuseTime(td); text = Math.round(p * 100) + "%"; frac = 1 - p; }
            else continue;
            Vec3d p = e.getLerpedPos(td).add(0, e.getHeight() + 0.5, 0);
            float[] s = Projection.project(p.x, p.y, p.z);
            if (s == null) continue;
            shown++;
            int col = ColorUtil.lerp(0xFFFF2E2E, 0xFF5CE17A, frac);
            float sc = scale.f() * Math.max(0.6f, Math.min(1.8f, 8f / Math.max(1, s[2])));
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().translate(s[0], s[1]);
            ctx.getMatrices().scale(sc, sc);
            int w = Render2D.width(text);
            Render2D.roundRect(ctx, -w / 2f - 3, -6, w + 6, 12, 3, 0x90000000);
            Render2D.text(ctx, text, -w / 2, -4, col, false);
            ctx.getMatrices().popMatrix();
        }
    }

    @Override public void renderWorld(float td) {
        if (!radius.on()) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        var vc = FxDraw.begin("ring", true);
        for (Entity e : mc.world.getEntities()) {
            if (!inRange(e)) continue;
            float power;
            if (e instanceof TntEntity) power = 4f; else if (e instanceof TntMinecartEntity m && m.isPrimed()) power = 4f;
            else if (creepers.on() && e instanceof CreeperEntity c && c.getLerpedFuseTime(td) > 0) power = c.isCharged() ? 6f : 3f;
            else continue;
            Vec3d p = e.getLerpedPos(td);
            float pulse = (float) (0.6 + 0.4 * Math.sin(System.currentTimeMillis() / 120.0));
            FxDraw.flat(vc, p.x, p.y + 0.05, p.z, power * 1.6f, 0, ColorUtil.withAlpha(0xFF3B30, Math.round(140 * pulse)));
        }
        FxDraw.end();
    }
}
