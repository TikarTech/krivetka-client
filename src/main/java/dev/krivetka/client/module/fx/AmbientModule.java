package dev.krivetka.client.module.fx;

import dev.krivetka.client.module.Category;
import dev.krivetka.client.module.Module;
import dev.krivetka.client.render.fx.FxColor;
import dev.krivetka.client.render.fx.FxParticle;
import dev.krivetka.client.render.fx.FxParticles;
import dev.krivetka.client.setting.*;
import dev.krivetka.client.util.ColorUtil;
import net.minecraft.client.MinecraftClient;

/** Ambient glowing particles around you: fireflies, snowfall, stars, hearts. */
public final class AmbientModule extends Module implements dev.krivetka.client.render.fx.WorldFx.Renderer {
    public static AmbientModule INSTANCE;
    public final ModeSetting type = mode("type", "Type", "Particle type", "Fireflies", "Fireflies", "Neon Fireflies", "Fairies", "Glow Motes", "Snowfall", "Stars", "Hearts", "Aura");
    public final NumberSetting movers = num("movers", "Count", "How many fireflies / fairies fly around you", 14, 2, 40, 1).visibleWhen(() -> type.is("Neon Fireflies") || type.is("Fairies"));
    public final NumberSetting trail = num("trail", "Trail length", "Length of the glowing streaks", 12, 3, 30, 1).visibleWhen(() -> type.is("Neon Fireflies") || type.is("Fairies"));
    public final NumberSetting amount = num("amount", "Amount", "Particles spawned per tick", 2, 1, 10, 1);
    public final NumberSetting radius = num("radius", "Radius", "Spawn radius around you", 8, 2, 20, 1, " b");
    public final NumberSetting size = num("size", "Size", "Particle size", 0.1, 0.03, 0.4, 0.01);
    public final BoolSetting glow = bool("glow", "Glow", "Additive glowing blend", true);
    public final ModeSetting colorMode = mode("color_mode", "Color", "Colour scheme", "Theme", FxColor.MODES);
    public final ColorSetting custom = color("color", "Custom color", "Used with the Custom scheme", 0xFFFFE27A).visibleWhen(() -> colorMode.is("Custom"));

    public AmbientModule() {
        super("ambient", "Ambient Particles", "Fireflies, colourful streaks, fairies, glow motes, snowfall, stars or an aura", Category.PARTICLES, false);
        INSTANCE = this;
    }

    /** Flying light: position, velocity, phase. */
    private static final class Mover { double x, y, z, px, py, pz, vx, vy, vz; float hue, phase; }
    private final java.util.List<Mover> list = new java.util.ArrayList<>();

    private void tickMovers(net.minecraft.client.network.ClientPlayerEntity p, net.minecraft.util.math.random.Random r) {
        boolean fairy = type.is("Fairies");
        int want = movers.i();
        while (list.size() < want) {
            Mover m = new Mover();
            m.x = m.px = p.getX() + (r.nextDouble() * 2 - 1) * radius.f();
            m.y = m.py = p.getY() + 0.5 + r.nextDouble() * 2.5;
            m.z = m.pz = p.getZ() + (r.nextDouble() * 2 - 1) * radius.f();
            m.hue = r.nextFloat(); m.phase = r.nextFloat() * 6.28f;
            list.add(m);
        }
        while (list.size() > want) list.remove(list.size() - 1);
        double t = System.currentTimeMillis() / 1000.0;
        for (Mover m : list) {
            m.px = m.x; m.py = m.y; m.pz = m.z;
            double ax = Math.sin(t * 0.9 + m.phase * 3) * 0.012, az = Math.cos(t * 0.8 + m.phase * 2) * 0.012, ay = Math.sin(t * 1.3 + m.phase) * 0.006;
            // stay around the player
            double dx = p.getX() - m.x, dy = p.getY() + 1.6 - m.y, dz = p.getZ() - m.z;
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d > radius.f()) { ax += dx / d * 0.01; az += dz / d * 0.01; }
            ay += dy * 0.002;
            m.vx = (m.vx + ax) * 0.95; m.vy = (m.vy + ay) * 0.95; m.vz = (m.vz + az) * 0.95;
            double sp = fairy ? 0.16 : 0.1;
            double v = Math.sqrt(m.vx * m.vx + m.vy * m.vy + m.vz * m.vz);
            if (v > sp) { m.vx *= sp / v; m.vy *= sp / v; m.vz *= sp / v; }
            m.x += m.vx; m.y += m.vy; m.z += m.vz;
            int c = colorMode.is("Theme") && type.is("Neon Fireflies") ? ColorUtil.fromHsv((m.hue + (float) t * 0.05f) % 1f, 0.75f, 1f, 255) : FxColor.get(colorMode.get(), custom.argb(), m.hue);
            int life = trail.i();
            FxParticle tp = new FxParticle(fairy ? "twinkle" : "spark", m.x, m.y, m.z, 0, fairy ? -0.01 : 0, 0, life, size.f() * (fairy ? 0.55f : 0.7f), c)
                    .physics(0, 0.9f, false);
            tp.additive(true);
            FxParticles.add(tp);
            if (fairy && r.nextFloat() < 0.35f) {
                FxParticle dust = new FxParticle("star", m.x, m.y, m.z, (r.nextFloat() - 0.5f) * 0.02, -0.02, (r.nextFloat() - 0.5f) * 0.02, 25, size.f() * 0.35f, ColorUtil.lerp(c, 0xFFFFFFFF, 0.5f))
                        .physics(0.002f, 0.96f, false).spin(0.2f);
                dust.additive(true);
                FxParticles.add(dust);
            }
        }
    }

    @Override public void renderWorld(float td) {
        if (list.isEmpty() || !(type.is("Neon Fireflies") || type.is("Fairies"))) return;
        boolean fairy = type.is("Fairies");
        double t = System.currentTimeMillis() / 1000.0;
        var vc = dev.krivetka.client.render.fx.FxDraw.begin("bloom", true);
        for (Mover m : list) {
            double x = m.px + (m.x - m.px) * td, y = m.py + (m.y - m.py) * td, z = m.pz + (m.z - m.pz) * td;
            int c = colorMode.is("Theme") && !fairy ? ColorUtil.fromHsv((m.hue + (float) t * 0.05f) % 1f, 0.75f, 1f, 255) : FxColor.get(colorMode.get(), custom.argb(), m.hue);
            float pulse = 0.75f + 0.25f * (float) Math.sin(t * 6 + m.phase);
            dev.krivetka.client.render.fx.FxDraw.billboard(vc, x, y, z, size.f() * (fairy ? 3.2f : 2.4f) * pulse, 0, ColorUtil.mulAlpha(c, 0.8f));
            dev.krivetka.client.render.fx.FxDraw.billboard(vc, x, y, z, size.f() * 0.9f, 0, 0xFFFFFFFF);
            if (fairy) { // wings: two flickering soft lobes
                float flap = (float) Math.abs(Math.sin(t * 22 + m.phase));
                dev.krivetka.client.render.fx.FxDraw.billboard(vc, x + 0.08 * flap, y + 0.03, z, size.f() * 1.4f, 0.6f, ColorUtil.mulAlpha(0xFFFFFFFF, 0.35f));
                dev.krivetka.client.render.fx.FxDraw.billboard(vc, x - 0.08 * flap, y + 0.03, z, size.f() * 1.4f, -0.6f, ColorUtil.mulAlpha(0xFFFFFFFF, 0.35f));
            }
        }
        dev.krivetka.client.render.fx.FxDraw.end();
    }

    @Override protected void onDisable() { list.clear(); }

    @Override public void onTick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.world == null || mc.isPaused()) return;
        var p = mc.player;
        var r = FxParticles.rnd();
        float rad = radius.f();
        if (type.is("Neon Fireflies") || type.is("Fairies")) { tickMovers(p, r); return; }
        list.clear();
        for (int i = 0; i < amount.i(); i++) {
            int c = FxColor.get(colorMode.get(), custom.argb(), r.nextFloat());
            double ox = (r.nextDouble() * 2 - 1) * rad, oz = (r.nextDouble() * 2 - 1) * rad;
            FxParticle fp = switch (type.get()) {
                case "Snowfall" -> new FxParticle("snow", p.getX() + ox, p.getY() + 5 + r.nextDouble() * 3, p.getZ() + oz,
                        0, -0.03, 0, 140, size.f() * 1.2f, ColorUtil.lerp(c, 0xFFFFFFFF, 0.6f)).physics(0.0015f, 0.97f, true).spin((r.nextFloat() - .5f) * 0.1f).shrink(false);
                case "Stars" -> new FxParticle("star", p.getX() + ox, p.getY() + r.nextDouble() * 3, p.getZ() + oz,
                        0, 0.01, 0, 70, size.f(), c).physics(-0.0008f, 0.98f, false).spin((r.nextFloat() - .5f) * 0.08f);
                case "Glow Motes" -> new FxParticle("bloom", p.getX() + ox * 2, p.getY() + 2 + r.nextDouble() * 10, p.getZ() + oz * 2,
                        0, 0.004, 0, 120 + r.nextInt(80), size.f() * 1.6f, ColorUtil.withAlpha(c, 200)).physics(-0.0002f, 0.99f, false).wander(0.002f).shrink(false);
                case "Hearts" -> new FxParticle("heart", p.getX() + ox * 0.4, p.getY() + r.nextDouble() * 2, p.getZ() + oz * 0.4,
                        0, 0.02, 0, 50, size.f(), c).physics(-0.0005f, 0.97f, false).wander(0.004f);
                case "Aura" -> {
                    double a = r.nextDouble() * Math.PI * 2;
                    yield new FxParticle("orb", p.getX() + Math.cos(a) * 0.6, p.getY() + r.nextDouble() * 0.3, p.getZ() + Math.sin(a) * 0.6,
                            Math.cos(a) * 0.01, 0.04 + r.nextDouble() * 0.02, Math.sin(a) * 0.01, 35, size.f() * 0.8f, c).physics(0, 0.97f, false);
                }
                default -> new FxParticle("orb", p.getX() + ox, p.getY() + r.nextDouble() * 3, p.getZ() + oz,
                        0, 0, 0, 80 + r.nextInt(60), size.f(), c).physics(0, 0.94f, true).wander(0.01f).shrink(false);
            };
            fp.additive(glow.on());
            FxParticles.add(fp);
        }
    }
}
