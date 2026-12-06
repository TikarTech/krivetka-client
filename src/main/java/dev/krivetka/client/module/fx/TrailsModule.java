package dev.krivetka.client.module.fx;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.render.fx.*;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.util.*;

/** Smooth gradient ribbon / glowing line / particle trail behind players. */
public final class TrailsModule extends Module implements WorldFx.Renderer {
    public static TrailsModule INSTANCE;
    public final ModeSetting type = mode("style", "Style", "Trail look", "Ribbon", "Ribbon", "Line", "Particles");
    public final NumberSetting length = num("length", "Length", "Trail length in ticks", 20, 4, 60, 1, " t");
    public final NumberSetting height = num("height", "Height", "Ribbon height (fraction of the player)", 0.4, 0.1, 1, 0.05);
    public final NumberSetting lineWidth = num("width", "Line width", "Line / particle size", 0.06, 0.02, 0.25, 0.01);
    public final NumberSetting opacity = num("opacity", "Opacity", "Trail opacity", 70, 10, 100, 5, "%");
    public final ModeSetting colorMode = mode("color_mode", "Color", "Colour scheme", "Theme", FxColor.MODES);
    public final ColorSetting custom = color("color", "Custom color", "Used with the Custom scheme", 0xFF7AD7FF).visibleWhen(() -> colorMode.is("Custom"));
    public final BoolSetting firstPerson = bool("first_person", "In first person", "Also draw your own trail in first person", false);
    public final BoolSetting others = bool("others", "Other players", "Draw trails for other players", false);

    private static final class Pt { final double x, y, z; final long tick; Pt(double x, double y, double z, long t) { this.x = x; this.y = y; this.z = z; tick = t; } }
    private final Map<Integer, ArrayDeque<Pt>> trails = new HashMap<>();
    private long ticks;

    public TrailsModule() {
        super("trails", "Trails", "Gradient ribbon or glowing line behind you while moving", Category.PLAYER, false);
        INSTANCE = this;
    }

    /** Points recorded for the local player (tests). */
    public int points() {
        var p = MinecraftClient.getInstance().player;
        var d = p == null ? null : trails.get(p.getId());
        return d == null ? 0 : d.size();
    }

    @Override protected void onDisable() { trails.clear(); }

    @Override public void onTick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null) { trails.clear(); return; }
        if (mc.isPaused()) return;
        ticks++;
        Set<Integer> alive = new HashSet<>();
        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p != mc.player && !others.on()) continue;
            if (p.isInvisible() || p.isSpectator()) continue;
            alive.add(p.getId());
            ArrayDeque<Pt> d = trails.computeIfAbsent(p.getId(), k -> new ArrayDeque<>());
            Pt last = d.peekLast();
            double dx = last == null ? 1 : p.getX() - last.x, dy = last == null ? 1 : p.getY() - last.y, dz = last == null ? 1 : p.getZ() - last.z;
            if (last != null && dx * dx + dy * dy + dz * dz > 16) d.clear(); // teleported: start a new trail
            if (dx * dx + dy * dy + dz * dz > 0.0004) {
                d.addLast(new Pt(p.getX(), p.getY(), p.getZ(), ticks));
                if (type.is("Particles")) spawnParticle(p, d.size());
            }
            while (!d.isEmpty() && ticks - d.peekFirst().tick > length.i()) d.removeFirst();
        }
        trails.keySet().retainAll(alive);
    }

    private void spawnParticle(PlayerEntity p, int i) {
        var r = FxParticles.rnd();
        int c = ColorUtil.mulAlpha(FxColor.get(colorMode.get(), custom.argb(), (ticks % 40) / 40f), opacity.f() / 100f);
        FxParticles.add(new FxParticle("orb", p.getX() + (r.nextFloat() - .5f) * .3, p.getY() + 0.1 + r.nextFloat() * p.getHeight() * height.f(),
                p.getZ() + (r.nextFloat() - .5f) * .3, 0, 0.005, 0, length.i(), lineWidth.f() * 1.6f, c).physics(0, 0.9f, false));
    }

    @Override public void renderWorld(float td) {
        if (type.is("Particles") || trails.isEmpty()) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        boolean line = type.is("Line");
        drawPass(mc, td, line, false);
        if (line) drawPass(mc, td, true, true);
        else drawEdge(mc, td);
    }

    private void drawPass(MinecraftClient mc, float td, boolean line, boolean glow) {
        var vc = FxDraw.begin(line ? "trail" : "white", glow);
        float op = opacity.f() / 100f;
        for (var e : trails.entrySet()) {
            var ent = mc.world.getEntityById(e.getKey());
            if (!(ent instanceof PlayerEntity p)) continue;
            if (p == mc.player && !firstPerson.on() && mc.options.getPerspective().isFirstPerson()) continue;
            List<Pt> pts = new ArrayList<>(e.getValue());
            Vec3d head = p.getLerpedPos(td);
            pts.add(new Pt(head.x, head.y, head.z, ticks + 1));
            int n = pts.size();
            if (n < 2) continue;
            double h = p.getHeight() * height.f();
            double now = ticks + td;
            for (int i = 0; i < n - 1; i++) {
                Pt a = pts.get(i), b = pts.get(i + 1);
                float fa = alpha(now - a.tick) * op, fb = alpha(now - b.tick) * op;
                int ca = FxColor.get(colorMode.get(), custom.argb(), i / (float) n), cb = FxColor.get(colorMode.get(), custom.argb(), (i + 1) / (float) n);
                if (line) {
                    double ly = h;
                    float lw = glow ? lineWidth.f() * 2.5f : lineWidth.f(), gm = glow ? 0.5f : 1f;
                    FxDraw.line(vc, new Vec3d(a.x, a.y + ly, a.z), new Vec3d(b.x, b.y + ly, b.z), lw, ColorUtil.mulAlpha(ca, fa * gm), ColorUtil.mulAlpha(cb, fb * gm));
                } else {
                    double base = 0.05;
                    FxDraw.quad(vc, a.x, a.y + base + h, a.z, b.x, b.y + base + h, b.z, b.x, b.y + base, b.z, a.x, a.y + base, a.z,
                            ColorUtil.mulAlpha(ca, fa), ColorUtil.mulAlpha(cb, fb), ColorUtil.mulAlpha(cb, fb * 0.08f), ColorUtil.mulAlpha(ca, fa * 0.08f), 0, 1);
                }
            }
        }
        FxDraw.end();
    }

    /** Bright edge along the top of the ribbon. */
    private void drawEdge(MinecraftClient mc, float td) {
        float op = opacity.f() / 100f;
        {
            var gv = FxDraw.begin("trail", false);
            for (var e : trails.entrySet()) {
                var ent = mc.world.getEntityById(e.getKey());
                if (!(ent instanceof PlayerEntity p)) continue;
                if (p == mc.player && !firstPerson.on() && mc.options.getPerspective().isFirstPerson()) continue;
                List<Pt> pts = new ArrayList<>(e.getValue());
                Vec3d head = p.getLerpedPos(td);
                pts.add(new Pt(head.x, head.y, head.z, ticks + 1));
                double h = p.getHeight() * height.f() + 0.05;
                double now = ticks + td;
                int n = pts.size();
                for (int i = 0; i < n - 1; i++) {
                    Pt a = pts.get(i), b = pts.get(i + 1);
                    int ca = ColorUtil.mulAlpha(FxColor.get(colorMode.get(), custom.argb(), i / (float) n), alpha(now - a.tick) * op);
                    int cb = ColorUtil.mulAlpha(FxColor.get(colorMode.get(), custom.argb(), (i + 1) / (float) n), alpha(now - b.tick) * op);
                    FxDraw.line(gv, new Vec3d(a.x, a.y + h, a.z), new Vec3d(b.x, b.y + h, b.z), 0.035f, ca, cb);
                }
            }
            FxDraw.end();
        }
    }

    private float alpha(double age) {
        float t = (float) Math.max(0, Math.min(1, age / length.f()));
        return 1 - t * t;
    }
}
