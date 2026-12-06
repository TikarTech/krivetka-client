package dev.krivetka.client.cosmetic;

import static dev.krivetka.client.cosmetic.CosParams.*;
import static dev.krivetka.client.cosmetic.CosmeticDef.*;

import dev.krivetka.client.cosmetic.CosmeticDef.Cat;
import dev.krivetka.client.cosmetic.CosmeticDef.Rarity;
import dev.krivetka.client.util.ColorUtil;
import net.minecraft.util.math.Vec3d;

/** Auras, rings & spheres, ambient particles and magic / energy effects. */
final class CatAura {
    private CatAura() {}

    static final int A = P_BASE | P_RATE | P_DIST;
    static final int R = P_BASE | P_DIST | P_ROT;

    // ------------------------------------------------------------------ shared helpers
    /** Particles rising around the body. */
    static Fx rising(String tex, double rate, double radius, double vy, int life, float size, boolean twinkle, float grav) {
        return F.tick(x -> {
            int n = x.count(rate);
            for (int i = 0; i < n; i++) {
                Vec3d p = x.around(radius * x.dist() * (0.6 + Ctx.rnd() * 0.5), Ctx.rnd() * 0.5);
                CParticle q = x.emit(tex, p, Ctx.gauss() * 0.004, vy * (0.7 + Ctx.rnd() * 0.6), Ctx.gauss() * 0.004, life + Ctx.RND.nextInt(life / 2 + 1),
                        size * x.sz() * (float) (0.7 + Ctx.rnd() * 0.6), x.col((float) Ctx.rnd())).phys(grav, 0.97f).wander(0.004f);
                if (twinkle) q.twinkle();
                if (tex.equals("smoke")) q.grow().spin((float) Ctx.gauss() * 0.05f);
            }
        });
    }

    static void flatRing(Ctx x, Vec3d c, double radius, double rot, int col) { x.c.disc("ring_glow", x.add(), c, x.f.r, x.f.f, (float) radius, rot, col); }

    static Vec3d orbit(Ctx x, double radius, double y, double ang) { return x.at(Math.cos(ang) * radius, y, Math.sin(ang) * radius); }

    static void bolt(Ctx x, Vec3d a, Vec3d b, int col, long seed, float w) { x.c.bolt(true, a, b, 6, 0.07 * a.distanceTo(b) + 0.02, w, col, seed); }

    static void register() {
        // ================================================================== AURAS
        Catalog.def("aura_sparkle", "Rising Sparkles", Cat.AURAS).desc("Twinkling stars float up around you").zone("aura").uses(A).colors(0xFFFFF4C2, 0xFFFFB3F0)
                .variants(GOLD, ICE, ROSE, RAINBOW).parts("Particles").cost(20).fx(rising("twinkle", 0.9, 0.45, 0.035, 30, 0.07f, true, -0.0005f));
        Catalog.def("aura_flame", "Flame Aura", Cat.AURAS).desc("Flames lick up from your feet").rarity(Rarity.RARE).zone("aura").uses(A).colors(0xFFFFE05A, 0xFFFF3A12)
                .variants(ICE, TOXIC, VOID, KRIVETKA).parts("Flames", "Floor glow").cost(30)
                .fx(F.both(rising("flame", 1.6, 0.4, 0.045, 16, 0.13f, false, -0.002f), F.draw(x -> {
                    if (x.part(1)) x.c.disc("bloom", true, x.at(0, 0.03, 0), x.f.r, x.f.f, 0.8f * (float) x.dist() * x.sz(), 0, x.col(0.6f, 0.35f * x.in()));
                }))).tags("fire");
        Catalog.def("aura_spiral", "Spiral Aura", Cat.AURAS).desc("Two glowing strands spiral up your body").rarity(Rarity.RARE).zone("aura").uses(R).colors(0xFF6AD7FF, 0xFFB96CFF)
                .variants(FIRE, TOXIC, GOLD, RAINBOW, KRIVETKA).parts("Strands", "Glow").cost(40)
                .fx(F.draw(x -> {
                    int n = x.segs(24);
                    for (int s = 0; s < 2; s++) for (int k = 0; k < n; k++) {
                        double kk = k / (double) n;
                        double y = ((kk + x.t() * 0.25) % 1.0) * 2.0;
                        double a = x.p.angle(x.t(), 2.5) + kk * Math.PI * 4 + s * Math.PI;
                        Vec3d p = orbit(x, 0.5 * x.dist() * x.sz(), y, a);
                        float fade = (float) Math.sin(Math.PI * y / 2.0);
                        x.c.sprite("orb", x.add(), p, 0.05f * x.sz(), 0, x.col((float) kk, fade));
                        if (x.part(1) && k % 3 == 0) x.glow(p, 0.13f * x.sz(), x.col((float) kk, 0.3f * fade * x.in()));
                    }
                }));
        Catalog.def("aura_pulse", "Pulse Aura", Cat.AURAS).desc("Rings of light pulse out from your feet").zone("ground").uses(A).colors(0xFF39E1FF, 0xFFFFFFFF)
                .variants(FIRE, ROSE, TOXIC, KRIVETKA).parts("Rings", "Core").cost(10)
                .fx(F.draw(x -> {
                    for (int i = 0; i < 3; i++) {
                        double k = (x.t() * 0.5 + i / 3.0) % 1.0;
                        flatRing(x, x.at(0, 0.03 + i * 0.002, 0), (0.2 + k * 1.1) * x.dist() * x.sz(), 0, x.col((float) k, (float) (1 - k) * x.in()));
                    }
                    if (x.part(1)) x.c.disc("bloom", true, x.at(0, 0.02, 0), x.f.r, x.f.f, 0.5f * x.sz(), 0, x.col(0, 0.4f));
                }));
        Catalog.def("aura_electric", "Electric Aura", Cat.AURAS).desc("Crackling arcs dance over your body").rarity(Rarity.EPIC).zone("aura").uses(A).colors(0xFFB6F0FF, 0xFF5A8CFF)
                .variants(FIRE, TOXIC, VOID, KRIVETKA).parts("Arcs", "Sparks").cost(40)
                .fx(F.of(x -> {
                    long seed = (long) (x.time * 12 * Math.max(0.3, x.p.speed));
                    int n = x.lite ? 2 : 4;
                    for (int i = 0; i < n; i++) {
                        java.util.Random r = new java.util.Random(seed * 31 + i + (x.f.key == null ? 0 : x.f.key.hashCode()));
                        if (r.nextFloat() > 0.65f * x.in()) continue;
                        double a0 = r.nextDouble() * 6.28, a1 = a0 + 0.8 + r.nextDouble();
                        Vec3d p0 = orbit(x, 0.38 * x.dist(), r.nextDouble() * 1.8, a0), p1 = orbit(x, 0.38 * x.dist(), r.nextDouble() * 1.8, a1);
                        bolt(x, p0, p1, x.col(r.nextFloat()), seed + i, 0.012f * x.sz());
                    }
                }, x -> {
                    if (!x.part(1)) return;
                    for (int i = x.count(0.4); i > 0; i--) x.emit("spark", x.around(0.4 * x.dist(), Ctx.rnd() * 1.8), Ctx.gauss() * 0.05, Ctx.gauss() * 0.05, Ctx.gauss() * 0.05, 6, 0.06f, x.col(0)).phys(0, 0.8f);
                }));
        Catalog.def("aura_shadow", "Shadow Aura", Cat.AURAS).desc("Dark smoke curls around you").rarity(Rarity.RARE).zone("aura").uses(A).colors(0xFF14101C, 0xFF3A2A50).glow(false)
                .variants(VOID, new Variant("Crimson", 0xFF3A0008, 0xFF140004), OCEAN).parts("Smoke").cost(25)
                .fx(rising("smoke", 0.7, 0.35, 0.012, 40, 0.22f, false, -0.0003f));
        Catalog.def("aura_love", "Love Aura", Cat.AURAS).desc("Hearts drift up around you").zone("aura").uses(A).colors(0xFFFF5F8F, 0xFFFFB3C9)
                .variants(new Variant("Violet", 0xFFB46CFF, 0xFFFFB3F0), GOLD, RAINBOW).parts("Hearts").cost(15)
                .fx(rising("heart", 0.35, 0.45, 0.025, 40, 0.07f, false, -0.0003f)).tags("heart");
        Catalog.def("aura_frost", "Frost Aura", Cat.AURAS).desc("Snowflakes and cold mist").rarity(Rarity.RARE).zone("aura").uses(A).colors(0xFFFFFFFF, 0xFF9FE3FF)
                .variants(ROSE, VOID, NATURE).parts("Snow", "Mist").cost(30)
                .fx(F.tick(x -> {
                    for (int i = x.count(0.8); i > 0; i--) x.emit("snow", x.around(0.6 * x.dist() * Ctx.rnd() + 0.2, 1.6 + Ctx.rnd() * 0.6), 0, -0.02, 0, 40, 0.05f * x.sz(), x.col((float) Ctx.rnd())).phys(0.0005f, 0.97f).spin(0.05f).wander(0.003f);
                    if (x.part(1)) for (int i = x.count(0.15); i > 0; i--) x.emit("smoke", x.around(0.4 * x.dist(), 0.1), 0, 0.003, 0, 40, 0.3f * x.sz(), x.col(1f, 0.25f)).grow().add(false);
                })).tags("ice", "snow");
        Catalog.def("aura_starfield", "Starfield", Cat.AURAS).desc("Tiny stars blink in the air around you").zone("aura").uses(A).colors(0xFFFFFFFF, 0xFFB6CCFF)
                .variants(GOLD, ROSE, RAINBOW).parts("Stars").cost(20)
                .fx(F.tick(x -> {
                    for (int i = x.count(0.7); i > 0; i--) {
                        double a = Ctx.rnd() * 6.28, r = (0.4 + Ctx.rnd() * 0.5) * x.dist();
                        x.emit(Ctx.RND.nextInt(3) == 0 ? "star" : "twinkle", x.at(Math.cos(a) * r, Ctx.rnd() * 2.1, Math.sin(a) * r), 0, 0, 0, 25, 0.045f * x.sz(), x.col((float) Ctx.rnd())).twinkle().noShrink().fade(6);
                    }
                }));
        Catalog.def("aura_bubbles", "Bubble Aura", Cat.AURAS).desc("Soap-like bubbles rise and wobble").zone("aura").uses(A).colors(0xFFBFF6FF, 0xFFFFC6F5).glow(false)
                .variants(OCEAN, TOXIC, KRIVETKA).parts("Bubbles").cost(15)
                .fx(rising("bubble", 0.5, 0.45, 0.025, 40, 0.07f, false, -0.0008f));
        Catalog.def("aura_toxic", "Toxic Aura", Cat.AURAS).desc("Bubbling green fumes").rarity(Rarity.RARE).zone("aura").uses(A).colors(0xFFB8FF4F, 0xFF1E9C3A)
                .variants(VOID, FIRE, OCEAN).parts("Fumes", "Bubbles").cost(30)
                .fx(F.tick(x -> {
                    for (int i = x.count(0.5); i > 0; i--) x.emit("smoke", x.around(0.4 * x.dist(), 0.05), 0, 0.01, 0, 35, 0.2f * x.sz(), x.col((float) Ctx.rnd(), 0.6f)).grow().wander(0.003f);
                    if (x.part(1)) for (int i = x.count(0.4); i > 0; i--) x.emit("bubble", x.around(0.5 * x.dist(), 0.1), 0, 0.03, 0, 25, 0.05f * x.sz(), x.col(0)).wander(0.005f);
                }));
        Catalog.def("aura_holy", "Holy Light", Cat.AURAS).desc("Soft beams of light rise around you").rarity(Rarity.EPIC).zone("aura").uses(A | P_ROT).colors(0xFFFFFFFF, 0xFFFFE6A0)
                .variants(GOLD, ICE, ROSE, KRIVETKA).parts("Beams", "Motes").cost(25)
                .fx(F.of(x -> {
                    int n = x.lite ? 4 : 7;
                    for (int i = 0; i < n; i++) {
                        double a = x.p.angle(x.t(), 0.4) + i * Math.PI * 2 / n;
                        double h = 1.4 + 0.5 * Math.sin(x.t() * 1.3 + i * 1.7);
                        Vec3d b = orbit(x, 0.55 * x.dist(), 0, a);
                        x.c.beamV("pillar", true, b, b.add(0, h * x.sz(), 0), 0.08f * x.sz(), x.col(i / (float) n, 0.55f * x.in()), x.col(i / (float) n, 0));
                    }
                }, x -> { if (x.part(1)) for (int i = x.count(0.5); i > 0; i--) x.emit("orb", x.around(0.5 * x.dist(), 0), 0, 0.04, 0, 30, 0.03f, x.col(0)).twinkle(); }));
        Catalog.def("aura_rainbow", "Rainbow Aura", Cat.AURAS).desc("Colour-shifting orbs float upward").zone("aura").uses(A).colors(0xFFFF5F5F, 0xFF5FA8FF).palette("Rainbow")
                .variants(KRIVETKA, ICE, GOLD).parts("Orbs").cost(20)
                .fx(rising("orb", 0.9, 0.45, 0.03, 30, 0.06f, false, -0.0004f));
        Catalog.def("aura_wind", "Wind Aura", Cat.AURAS).desc("Swirling gusts of air circle you").rarity(Rarity.RARE).zone("aura").uses(R).colors(0xFFFFFFFF, 0xFFBFE8FF)
                .variants(NATURE, FIRE, VOID).parts("Gusts").cost(20)
                .fx(F.draw(x -> {
                    for (int i = 0; i < 5; i++) {
                        double y = 0.2 + i * 0.38, a0 = x.p.angle(x.t(), 3 + i * 0.3) + i * 1.3;
                        float al = (float) (0.35 + 0.35 * Math.sin(x.t() * 2 + i)) * x.in();
                        x.c.arc(x.add(), x.at(0, y, 0), x.f.r, x.f.f, (0.5 + 0.08 * i) * x.dist() * x.sz(), 0.02f * x.sz(), 10, a0, a0 + 1.6, k -> x.col(k, al * (float) Math.sin(k * Math.PI)));
                    }
                }));
        Catalog.def("aura_midas", "Midas Aura", Cat.AURAS).desc("Gold glitter rains down around you").rarity(Rarity.EPIC).zone("aura").uses(A).colors(0xFFFFF0A0, 0xFFD69A1E)
                .variants(ICE, ROSE, KRIVETKA).parts("Glitter", "Sparkle").cost(25)
                .fx(F.tick(x -> {
                    for (int i = x.count(1.0); i > 0; i--) x.emit("pixel", x.around(0.55 * x.dist() * Ctx.rnd() + 0.15, 2.0 + Ctx.rnd() * 0.3), 0, -0.04, 0, 30, 0.025f * x.sz(), x.col((float) Ctx.rnd())).spin(0.3f).phys(0.001f, 0.98f);
                    if (x.part(1)) for (int i = x.count(0.3); i > 0; i--) x.emit("twinkle", x.around(0.5, Ctx.rnd() * 2), 0, 0, 0, 12, 0.06f, x.col(0)).twinkle();
                }));
        Catalog.def("aura_ember", "Krivetka Ember Aura", Cat.AURAS).desc("Signature KRIVETKA aura: orange-red energy flames, embers and a pulsing core").krivetka().zone("aura").uses(A)
                .colors(0xFFFFB347, 0xFFE0203A).variants(GOLD, VOID, OCEAN).parts("Flames", "Embers", "Core").cost(45)
                .fx(F.of(x -> {
                    if (!x.part(2)) return;
                    float pulse = (float) (0.6 + 0.4 * Math.sin(x.t() * 4));
                    x.c.disc("bloom", true, x.at(0, 0.03, 0), x.f.r, x.f.f, 0.9f * (float) x.dist() * x.sz(), 0, x.col(0.8f, 0.45f * pulse * x.in()));
                    x.c.disc("ring_glow", true, x.at(0, 0.04, 0), x.f.r, x.f.f, (0.55f + 0.1f * pulse) * (float) x.dist() * x.sz(), x.t() * 0.6, x.col(0.3f, 0.7f * x.in()));
                    x.glow(x.at(0, 1.0, 0), 0.9f * x.sz(), x.col(0.9f, 0.12f * pulse * x.in()));
                }, x -> {
                    if (x.part(0)) for (int i = x.count(1.4); i > 0; i--)
                        x.emit("flame", x.around(0.35 * x.dist() * (0.5 + Ctx.rnd()), 0.05), 0, 0.05 + Ctx.rnd() * 0.03, 0, 14, 0.12f * x.sz(), x.col((float) Ctx.rnd() * 0.6f)).phys(-0.002f, 0.93f);
                    if (x.part(1)) for (int i = x.count(0.8); i > 0; i--)
                        x.emit("ember", x.around(0.45 * x.dist(), Ctx.rnd() * 1.2), Ctx.gauss() * 0.01, 0.05, Ctx.gauss() * 0.01, 30, 0.04f * x.sz(), x.col((float) Ctx.rnd())).wander(0.01f).phys(-0.001f, 0.96f);
                })).tags("krivetka", "fire", "energy");
        Catalog.def("aura_plasma", "Krivetka Plasma Aura", Cat.AURAS).desc("KRIVETKA exclusive: orbiting plasma arcs inside a red energy shell").krivetka().zone("aura").uses(A | P_ROT)
                .colors(0xFFFF6A3D, 0xFFFF1F4F).variants(OCEAN, VOID, TOXIC).parts("Arcs", "Shell", "Sparks").cost(50)
                .fx(F.of(x -> {
                    long seed = (long) (x.time * 14);
                    if (x.part(0)) for (int i = 0; i < 3; i++) {
                        double a = x.p.angle(x.t(), 2.2) + i * 2.09;
                        Vec3d p0 = orbit(x, 0.55 * x.dist(), 0.3 + i * 0.5, a), p1 = orbit(x, 0.55 * x.dist(), 0.7 + i * 0.5, a + 1.2);
                        bolt(x, p0, p1, x.col(i / 3f), seed + i * 7, 0.014f * x.sz());
                    }
                    if (x.part(1)) {
                        x.glow(x.at(0, 0.95, 0), 1.25f * x.sz() * (float) x.dist(), x.col(0.5f, 0.14f * x.in()));
                        for (int i = 0; i < 2; i++) x.c.ring(true, x.at(0, 0.3 + i * 1.3, 0), x.f.r, x.f.f, 0.55 * x.dist() * x.sz(), 0.018f, x.segs(28), x.t() * (i == 0 ? 1 : -1), k -> x.col(k, 0.7f));
                    }
                }, x -> { if (x.part(2)) for (int i = x.count(0.7); i > 0; i--) x.emit("spark", x.around(0.55 * x.dist(), Ctx.rnd() * 1.9), Ctx.gauss() * 0.03, Ctx.gauss() * 0.03, Ctx.gauss() * 0.03, 8, 0.07f, x.col(0)).phys(0, 0.85f); }))
                .tags("krivetka", "energy");

        // ================================================================== RINGS & SPHERES
        Catalog.def("rings_spin", "Spinning Rings", Cat.RINGS).desc("Bands of light slide up and down your body").zone("orbit").uses(R).colors(0xFF39E1FF, 0xFFB96CFF)
                .variants(FIRE, GOLD, TOXIC, RAINBOW, KRIVETKA).parts("Ring 1", "Ring 2", "Ring 3").cost(15)
                .fx(F.draw(x -> {
                    for (int i = 0; i < 3; i++) {
                        if (!x.part(i)) continue;
                        double y = 1.8 * (0.1 + 0.8 * ((Math.sin(x.t() * 1.2 + i * 2.1) + 1) / 2));
                        final int idx = i;
                        x.c.band("ribbon", x.add(), x.at(0, y, 0), x.f.r, x.f.f, 0.6 * x.dist() * x.sz(), 0.04 * x.sz(), x.segs(32), x.p.angle(x.t(), 1.5) * (i % 2 == 0 ? 1 : -1), k -> x.col(k + idx * 0.3f));
                    }
                }));
        Catalog.def("rings_orbs", "Orbiting Orbs", Cat.RINGS).desc("Glowing orbs circle around you").zone("orbit").uses(R).colors(0xFFFF7AB6, 0xFF7A5CFF)
                .variants(FIRE, ICE, TOXIC, GOLD, KRIVETKA).parts("Orbs", "Trails").cost(15)
                .fx(F.draw(x -> {
                    int n = (int) Math.round(2 + 2.5 * x.in());
                    for (int i = 0; i < n; i++) {
                        double a = x.p.angle(x.t(), 2) + i * Math.PI * 2 / n;
                        double y = 1.0 + Math.sin(a * 2 + i) * 0.3;
                        Vec3d p = orbit(x, 0.8 * x.dist(), y, a);
                        x.c.sprite("orb", x.add(), p, 0.1f * x.sz(), 0, x.col(i / (float) n));
                        x.glow(p, 0.25f * x.sz(), x.col(i / (float) n, 0.3f));
                        if (x.part(1)) for (int k = 1; k < 6; k++) {
                            double b = a - k * 0.12 * x.p.dir();
                            x.c.sprite("orb", true, orbit(x, 0.8 * x.dist(), 1.0 + Math.sin(b * 2 + i) * 0.3, b), 0.07f * x.sz() * (1 - k / 7f), 0, x.col(i / (float) n, 0.5f * (1 - k / 6f)));
                        }
                    }
                }));
        Catalog.def("rings_atom", "Atom", Cat.RINGS).desc("Three tilted orbits with racing electrons").rarity(Rarity.RARE).zone("orbit").uses(R).colors(0xFF39E1FF, 0xFFFFFFFF)
                .variants(TOXIC, FIRE, VOID, KRIVETKA).parts("Orbits", "Electrons", "Nucleus").cost(40)
                .fx(F.draw(x -> {
                    Vec3d c = x.at(0, 1.0, 0);
                    double r = 0.75 * x.dist() * x.sz();
                    for (int i = 0; i < 3; i++) {
                        double tilt = Math.toRadians(65), az = i * Math.PI * 2 / 3 + x.p.angle(x.t(), 0.3);
                        Vec3d axis = F.rot(F.rot(x.f.u, x.f.r, tilt), x.f.u, az);
                        Vec3d u = axis.crossProduct(x.f.u).normalize(), v = axis.crossProduct(u).normalize();
                        if (x.part(0)) x.c.ring(x.add(), c, u, v, r, 0.012f * x.sz(), x.segs(36), 0, k -> x.col(k, 0.55f));
                        if (x.part(1)) {
                            double a = x.t() * (3 + i) + i;
                            Vec3d e = c.add(u.multiply(Math.cos(a) * r)).add(v.multiply(Math.sin(a) * r));
                            x.c.sprite("orb", true, e, 0.06f * x.sz(), 0, x.col(1f)); x.glow(e, 0.16f * x.sz(), x.col(1f, 0.5f));
                        }
                    }
                    if (x.part(2)) x.glow(c, 0.3f * x.sz(), x.col(0, 0.4f * x.in()));
                }));
        Catalog.def("rings_shield", "Shield Bubble", Cat.RINGS).desc("A rotating hex-energy sphere surrounds you").rarity(Rarity.EPIC).zone("sphere").uses(R).colors(0xFF39E1FF, 0xFF7AFFD0)
                .variants(FIRE, GOLD, VOID, KRIVETKA).parts("Grid", "Hex shimmer").cost(60)
                .fx(F.draw(x -> {
                    Vec3d c = x.at(0, 0.95, 0);
                    double R0 = 1.1 * x.dist() * x.sz();
                    double spin = x.p.angle(x.t(), 0.4);
                    if (x.part(0)) {
                        int lat = x.lite ? 3 : 5;
                        for (int i = 1; i < lat; i++) {
                            double phi = -Math.PI / 2 + i * Math.PI / lat;
                            x.c.ring(x.add(), c.add(x.f.u.multiply(Math.sin(phi) * R0)), x.f.r, x.f.f, Math.cos(phi) * R0, 0.01f, x.segs(32), 0, k -> x.col(k, 0.35f * x.in()));
                        }
                        int lon = x.lite ? 3 : 6;
                        for (int i = 0; i < lon; i++) {
                            double a = spin + i * Math.PI / lon;
                            Vec3d u = x.f.r.multiply(Math.cos(a)).add(x.f.f.multiply(Math.sin(a)));
                            x.c.ring(x.add(), c, u, x.f.u, R0, 0.01f, x.segs(32), 0, k -> x.col(k, 0.35f * x.in()));
                        }
                    }
                    if (x.part(1)) x.c.sprite("hex", true, c, (float) R0, (float) spin * 0.3f, x.col(0.5f, 0.12f * x.in()));
                    x.c.sprite("bubble", false, c, (float) R0 * 1.02f, 0, x.col(0.2f, 0.18f));
                }));
        Catalog.def("rings_saturn", "Saturn Ring", Cat.RINGS).desc("A wide tilted ring with drifting dust").rarity(Rarity.RARE).zone("orbit").uses(R).colors(0xFFFFE2B0, 0xFFB98A5A)
                .variants(ICE, VOID, KRIVETKA, RAINBOW).parts("Ring", "Dust").cost(25)
                .fx(F.draw(x -> {
                    Vec3d c = x.at(0, 1.0, 0);
                    Vec3d u = F.rot(x.f.r, x.f.f, 0.35), v = F.rot(x.f.f, x.f.r, -0.25);
                    double spin = x.p.angle(x.t(), 0.6);
                    x.c.band("trail", x.add(), c, u, v, 0.85 * x.dist() * x.sz(), 0.1 * x.sz(), x.segs(40), spin, k -> x.col(k, 0.75f));
                    x.c.band("trail", x.add(), c, u, v, 1.02 * x.dist() * x.sz(), 0.04 * x.sz(), x.segs(40), spin, k -> x.col(1 - k, 0.5f));
                    if (x.part(1)) for (int i = 0; i < (x.lite ? 6 : 14); i++) {
                        double a = spin * 1.3 + i * 0.45, rr = (0.8 + (i % 3) * 0.1) * x.dist() * x.sz();
                        x.c.sprite("orb", true, c.add(u.multiply(Math.cos(a) * rr)).add(v.multiply(Math.sin(a) * rr)), 0.02f, 0, x.col(i / 14f));
                    }
                }));
        Catalog.def("rings_gyro", "Gyroscope", Cat.RINGS).desc("Three nested rings spinning on different axes").rarity(Rarity.EPIC).zone("orbit").uses(R).colors(0xFFFFD66B, 0xFFFF7A3D)
                .variants(ICE, TOXIC, VOID, NEON).parts("Outer", "Middle", "Inner").cost(35)
                .fx(F.draw(x -> {
                    Vec3d c = x.at(0, 1.0, 0);
                    double t = x.p.angle(x.t(), 1);
                    for (int i = 0; i < 3; i++) {
                        if (!x.part(i)) continue;
                        double r = (0.95 - i * 0.2) * x.dist() * x.sz();
                        Vec3d axis = i == 0 ? F.rot(x.f.u, x.f.r, t * 0.7) : i == 1 ? F.rot(x.f.r, x.f.f, t * 1.1) : F.rot(x.f.f, x.f.u, t * 1.6);
                        Vec3d u = axis.crossProduct(Math.abs(axis.y) > 0.9 ? x.f.r : x.f.u).normalize(), v = axis.crossProduct(u).normalize();
                        final int ii = i;
                        x.c.ring(x.add(), c, u, v, r, 0.02f * x.sz(), x.segs(36), 0, k -> x.col(k + ii * 0.3f));
                    }
                }));
        Catalog.def("rings_helix", "Double Helix", Cat.RINGS).desc("DNA-like strands with glowing rungs").rarity(Rarity.RARE).zone("aura").uses(R).colors(0xFF39E1FF, 0xFFFF2EC8)
                .variants(TOXIC, GOLD, KRIVETKA).parts("Strands", "Rungs").cost(40)
                .fx(F.draw(x -> {
                    int n = x.segs(16);
                    double r = 0.55 * x.dist() * x.sz();
                    for (int k = 0; k < n; k++) {
                        double y = k / (double) n * 2.0;
                        double a = x.p.angle(x.t(), 1.5) + y * 3;
                        Vec3d p1 = orbit(x, r, y, a), p2 = orbit(x, r, y, a + Math.PI);
                        x.c.sprite("orb", x.add(), p1, 0.045f * x.sz(), 0, x.col(0));
                        x.c.sprite("orb", x.add(), p2, 0.045f * x.sz(), 0, x.col(1));
                        if (x.part(1) && k % 2 == 0) x.c.line(true, p1, p2, 0.008f, x.col(0, 0.5f), x.col(1, 0.5f));
                    }
                }));
        Catalog.def("rings_cubes", "Orbiting Cubes", Cat.RINGS).desc("Little tumbling cubes circle around you").zone("orbit").uses(R).colors(0xFF39E1FF, 0xFFB96CFF).glow(false)
                .variants(FIRE, GOLD, TOXIC, RAINBOW).parts("Cubes", "Glow").cost(30)
                .fx(F.draw(x -> {
                    int n = 4;
                    for (int i = 0; i < n; i++) {
                        double a = x.p.angle(x.t(), 1.2) + i * Math.PI * 2 / n;
                        Vec3d p = orbit(x, 0.85 * x.dist(), 1.1 + Math.sin(x.t() * 2 + i) * 0.2, a);
                        double s = 0.07 * x.sz(), sp = x.t() * 2 + i;
                        Vec3d ax = F.rot(F.X, F.Y, sp).multiply(s), ay = F.rot(F.Y, F.X, sp * 0.7).multiply(s);
                        Vec3d az = ax.crossProduct(ay).normalize().multiply(s);
                        ay = az.crossProduct(ax).normalize().multiply(s);
                        x.c.box(p, ax, ay, az, x.col(i / (float) n));
                        if (x.part(1)) x.glow(p, 0.2f * x.sz(), x.col(i / (float) n, 0.35f));
                    }
                }));
        Catalog.def("rings_stars", "Star Orbit", Cat.RINGS).desc("Stars circle at two heights").zone("orbit").uses(R).colors(0xFFFFF4C2, 0xFFFFB347)
                .variants(ICE, ROSE, RAINBOW).parts("Lower", "Upper").cost(20)
                .fx(F.draw(x -> {
                    for (int l = 0; l < 2; l++) {
                        if (!x.part(l)) continue;
                        int n = 6;
                        for (int i = 0; i < n; i++) {
                            double a = x.p.angle(x.t(), l == 0 ? 1.4 : -1.1) + i * Math.PI * 2 / n;
                            Vec3d p = orbit(x, (0.7 - l * 0.1) * x.dist(), 0.5 + l * 1.0, a);
                            x.c.sprite("star", x.add(), p, 0.06f * x.sz(), (float) (x.t() * 2 + i), x.col(i / (float) n));
                        }
                    }
                }));
        Catalog.def("rings_runebelt", "Rune Belt", Cat.RINGS).desc("Glowing runes orbit your waist").rarity(Rarity.RARE).zone("orbit").uses(R).colors(0xFF7AFFD0, 0xFF39A1FF)
                .variants(FIRE, VOID, GOLD, KRIVETKA).parts("Runes", "Band").cost(20)
                .fx(F.draw(x -> {
                    int n = 8;
                    double sp = x.p.angle(x.t(), 0.8);
                    for (int i = 0; i < n; i++) {
                        Vec3d p = orbit(x, 0.6 * x.dist() * x.sz(), 0.9, sp + i * Math.PI * 2 / n);
                        x.c.atlas("runes", true, p, 0.07f * x.sz(), 0, x.col(i / (float) n), i, 4, 2);
                    }
                    if (x.part(1)) x.c.band("trail", true, x.at(0, 0.9, 0), x.f.r, x.f.f, 0.6 * x.dist() * x.sz(), 0.03, x.segs(32), sp, k -> x.col(k, 0.4f));
                }));
        Catalog.def("rings_sphere", "Energy Sphere", Cat.RINGS).desc("A glowing energy sphere with rotating rings").rarity(Rarity.EPIC).zone("sphere").uses(R).colors(0xFFB96CFF, 0xFF39E1FF)
                .variants(FIRE, TOXIC, GOLD, KRIVETKA).parts("Sphere", "Rings", "Sparks").cost(30)
                .fx(F.of(x -> {
                    Vec3d c = x.at(0, 1.0, 0);
                    float pulse = (float) (0.85 + 0.15 * Math.sin(x.t() * 3));
                    if (x.part(0)) x.glow(c, 1.3f * x.sz() * pulse * (float) x.dist(), x.col(0.3f, 0.18f * x.in()));
                    if (x.part(1)) for (int i = 0; i < 2; i++) {
                        Vec3d axis = F.rot(x.f.u, x.f.r, 0.5 + i * 1.2);
                        axis = F.rot(axis, x.f.u, x.p.angle(x.t(), 0.8) + i);
                        Vec3d u = axis.crossProduct(x.f.u).normalize(), v = axis.crossProduct(u).normalize();
                        x.c.ring(true, c, u, v, 0.95 * x.dist() * x.sz(), 0.015f, x.segs(36), 0, k -> x.col(k));
                    }
                }, x -> { if (x.part(2)) for (int i = x.count(0.5); i > 0; i--) { Vec3d d = new Vec3d(Ctx.gauss(), Ctx.gauss(), Ctx.gauss()).normalize().multiply(0.9 * x.dist()); x.emit("twinkle", x.at(0, 1.0, 0).add(d), 0, 0, 0, 15, 0.05f, x.col(1)).twinkle(); } }));
        Catalog.def("rings_krill", "Krill Orbit", Cat.RINGS).desc("KRIVETKA exclusive: a school of tiny shrimps swims around you").krivetka().zone("orbit").uses(R).colors(0xFFFF8A5B, 0xFFFF3A3A)
                .variants(GOLD, OCEAN, VOID).parts("Shrimps", "Bubbles").cost(25)
                .fx(F.of(x -> {
                    int n = x.lite ? 5 : 9;
                    for (int i = 0; i < n; i++) {
                        double a = x.p.angle(x.t(), 1.1 + (i % 3) * 0.2) + i * Math.PI * 2 / n;
                        double y = 0.6 + (i % 3) * 0.45 + Math.sin(x.t() * 2 + i) * 0.08;
                        Vec3d p = orbit(x, (0.7 + (i % 2) * 0.15) * x.dist(), y, a);
                        x.c.sprite("shrimp", false, p, 0.09f * x.sz(), (float) (Math.sin(x.t() * 6 + i) * 0.25), x.col(i / (float) n));
                    }
                }, x -> { if (x.part(1)) for (int i = x.count(0.3); i > 0; i--) x.emit("bubble", x.around(0.75 * x.dist(), 0.5 + Ctx.rnd()), 0, 0.02, 0, 25, 0.03f, x.col(0.5f)).add(false).wander(0.004f); }))
                .tags("shrimp", "krivetka");

        // ================================================================== AMBIENT PARTICLES
        Catalog.def("amb_fireflies", "Fireflies", Cat.PARTICLES).desc("Little lights wander around you").zone("ambient").uses(A).colors(0xFFE4FF7A, 0xFFFFE05A)
                .variants(ICE, ROSE, KRIVETKA).parts("Fireflies").cost(15)
                .fx(F.tick(x -> { for (int i = x.count(0.25); i > 0; i--) x.emit("orb", x.around((0.5 + Ctx.rnd() * 0.7) * x.dist(), 0.3 + Ctx.rnd() * 1.6), 0, 0, 0, 70, 0.035f * x.sz(), x.col((float) Ctx.rnd())).wander(0.006f).phys(0, 0.9f).twinkle().halo().noShrink().fade(10); }));
        Catalog.def("amb_sparkles", "Sparkles", Cat.PARTICLES).desc("Tiny glints pop on your body").zone("ambient").uses(A).colors(0xFFFFFFFF, 0xFFFFE6A0)
                .variants(GOLD, ICE, ROSE, RAINBOW).parts("Sparkles").cost(10)
                .fx(F.tick(x -> { for (int i = x.count(0.6); i > 0; i--) x.emit("twinkle", x.at(Ctx.rnd(-0.35, 0.35), Ctx.rnd(0.1, 2.0), Ctx.rnd(-0.25, 0.25)), 0, 0, 0, 10, 0.06f * x.sz(), x.col((float) Ctx.rnd())).noShrink().fade(4); }));
        Catalog.def("amb_snowcloud", "Snow Cloud", Cat.PARTICLES).desc("A personal cloud that snows on you").rarity(Rarity.RARE).zone("overhead").uses(A).colors(0xFFFFFFFF, 0xFFDDEBFF).glow(false)
                .variants(new Variant("Night", 0xFF6A6F90, 0xFFB0B8E0), ROSE).parts("Cloud", "Snow").cost(25)
                .fx(F.of(x -> { if (x.part(0)) cloud(x, x.c1()); }, x -> { if (x.part(1)) for (int i = x.count(0.6); i > 0; i--) x.emit("snow", x.at(Ctx.rnd(-0.4, 0.4) * x.sz(), 2.55, Ctx.rnd(-0.3, 0.3) * x.sz()), 0, -0.025, 0, 34, 0.035f, x.col(1, 1)).spin(0.1f).wander(0.002f).add(false); }))
                .focus(1.6f, 1.1f).tags("snow", "winter");
        Catalog.def("amb_raincloud", "Rain Cloud", Cat.PARTICLES).desc("A grumpy little rain cloud above your head").rarity(Rarity.RARE).zone("overhead").uses(A).colors(0xFF8A93A8, 0xFF9FD3FF).glow(false)
                .variants(new Variant("Storm", 0xFF4A4F60, 0xFFB6F0FF), TOXIC).parts("Cloud", "Rain").cost(25)
                .fx(F.of(x -> { if (x.part(0)) cloud(x, x.c1()); }, x -> { if (x.part(1)) for (int i = x.count(1.2); i > 0; i--) x.emit("beam", x.at(Ctx.rnd(-0.4, 0.4) * x.sz(), 2.5, Ctx.rnd(-0.3, 0.3) * x.sz()), 0, -0.2, 0, 12, 0.008f, x.col(1, 0.8f)).streak(1.2f).add(false).phys(0.01f, 1f).noShrink(); }))
                .focus(1.6f, 1.1f).tags("rain");
        Catalog.def("amb_thunder", "Thunder Cloud", Cat.PARTICLES).desc("Storm cloud with lightning strikes").rarity(Rarity.EPIC).zone("overhead").uses(A).colors(0xFF3A3F50, 0xFFB6F0FF).glow(false)
                .variants(new Variant("Crimson", 0xFF40101A, 0xFFFF6A3D), VOID).parts("Cloud", "Rain", "Lightning").cost(35)
                .fx(F.of(x -> {
                    if (x.part(0)) cloud(x, x.c1());
                    double ph = (x.t() * 0.6) % 1.0;
                    if (x.part(2) && ph < 0.06) {
                        long seed = (long) (x.t() * 0.6);
                        Vec3d top = x.at(Math.sin(seed) * 0.2, 2.45, 0), bot = x.at(Math.cos(seed) * 0.6, 0, Math.sin(seed * 3.0) * 0.6);
                        x.c.bolt(true, top, bot, 8, 0.12, 0.02f, x.c2(), seed);
                    }
                }, x -> { if (x.part(1)) for (int i = x.count(1.4); i > 0; i--) x.emit("beam", x.at(Ctx.rnd(-0.4, 0.4) * x.sz(), 2.5, Ctx.rnd(-0.3, 0.3) * x.sz()), 0, -0.22, 0, 11, 0.008f, ColorUtil.withAlpha(0xFF9FD3FF, 200)).streak(1.2f).add(false).noShrink(); }))
                .focus(1.4f, 1.0f).tags("storm", "lightning");
        Catalog.def("amb_notes", "Music Notes", Cat.PARTICLES).desc("Notes float up from your head").zone("ambient").uses(A).colors(0xFF7AE0FF, 0xFFFF7AB6).palette("Rainbow")
                .variants(GOLD, KRIVETKA, ICE).parts("Notes").cost(10)
                .fx(F.tick(x -> { for (int i = x.count(0.18); i > 0; i--) x.emit("note", x.head(Ctx.rnd(-0.3, 0.3), 0.6, Ctx.rnd(-0.3, 0.3)), Ctx.gauss() * 0.01, 0.025, Ctx.gauss() * 0.01, 40, 0.08f * x.sz(), x.col((float) Ctx.rnd())).wander(0.004f).spin((float) Ctx.gauss() * 0.05f).noShrink(); }))
                .tags("music");
        Catalog.def("amb_sakura", "Sakura Petals", Cat.PARTICLES).desc("Cherry blossom petals drift down around you").rarity(Rarity.RARE).zone("ambient").uses(A).colors(0xFFFFD1E8, 0xFFFF7AB6).glow(false)
                .variants(new Variant("White", 0xFFFFFFFF, 0xFFFFE6F0), GOLD, ICE).parts("Petals").cost(15)
                .fx(F.tick(x -> { for (int i = x.count(0.5); i > 0; i--) x.emit("petal", x.around((0.3 + Ctx.rnd() * 0.9) * x.dist(), 2.4), 0.01, -0.018, 0, 60, 0.05f * x.sz(), x.col((float) Ctx.rnd())).spin((float) Ctx.gauss() * 0.12f).wander(0.004f).noShrink().add(false); }));
        Catalog.def("amb_leaves", "Autumn Leaves", Cat.PARTICLES).desc("Golden leaves tumble around you").zone("ambient").uses(A).colors(0xFFFFC23D, 0xFFD2461E).glow(false)
                .variants(NATURE, ROSE, VOID).parts("Leaves").cost(15)
                .fx(F.tick(x -> { for (int i = x.count(0.4); i > 0; i--) x.emit("leaf", x.around((0.3 + Ctx.rnd() * 0.9) * x.dist(), 2.3), 0.01, -0.02, 0, 55, 0.07f * x.sz(), x.col((float) Ctx.rnd())).spin((float) Ctx.gauss() * 0.15f).wander(0.005f).noShrink().add(false); }));
        Catalog.def("amb_soap", "Soap Bubbles", Cat.PARTICLES).desc("Big shiny bubbles float lazily").zone("ambient").uses(A).colors(0xFFE6FBFF, 0xFFFFD1F5).glow(false)
                .variants(OCEAN, KRIVETKA, RAINBOW).parts("Bubbles").cost(10)
                .fx(F.tick(x -> { for (int i = x.count(0.12); i > 0; i--) x.emit("bubble", x.around((0.5 + Ctx.rnd() * 0.5) * x.dist(), 0.8 + Ctx.rnd()), Ctx.gauss() * 0.005, 0.008, Ctx.gauss() * 0.005, 80, 0.12f * x.sz() * (float) (0.6 + Ctx.rnd() * 0.6), x.col((float) Ctx.rnd(), 0.8f)).wander(0.002f).noShrink().fade(8); }));
        Catalog.def("amb_embers", "Embers", Cat.PARTICLES).desc("Hot embers float up from the ground").zone("ambient").uses(A).colors(0xFFFFD23F, 0xFFFF3A1F)
                .variants(ICE, TOXIC, VOID, KRIVETKA).parts("Embers").cost(15)
                .fx(F.tick(x -> { for (int i = x.count(0.6); i > 0; i--) x.emit("ember", x.around((0.2 + Ctx.rnd() * 0.8) * x.dist(), 0.05), Ctx.gauss() * 0.01, 0.04 + Ctx.rnd() * 0.03, Ctx.gauss() * 0.01, 40, 0.035f * x.sz(), x.col((float) Ctx.rnd())).wander(0.012f).phys(-0.0005f, 0.97f); }));
        Catalog.def("amb_confetti", "Confetti", Cat.PARTICLES).desc("Party confetti falls everywhere").zone("ambient").uses(A).colors(0xFFFF5F5F, 0xFF5FA8FF).palette("Rainbow").glow(false)
                .variants(GOLD, KRIVETKA).parts("Confetti").cost(15)
                .fx(F.tick(x -> { for (int i = x.count(0.8); i > 0; i--) x.emit("pixel", x.around((0.2 + Ctx.rnd() * 0.9) * x.dist(), 2.5), Ctx.gauss() * 0.01, -0.03, Ctx.gauss() * 0.01, 50, 0.03f * x.sz(), x.col((float) Ctx.rnd())).spin((float) Ctx.gauss() * 0.4f).wander(0.004f).noShrink().add(false); }))
                .tags("party");
        Catalog.def("amb_dust", "Dust Motes", Cat.PARTICLES).desc("Soft floating dust catches the light").zone("ambient").uses(A).colors(0xFFFFF4E0, 0xFFE0D0B0)
                .variants(GOLD, ICE, VOID).parts("Motes").cost(10)
                .fx(F.tick(x -> { for (int i = x.count(0.5); i > 0; i--) x.emit("orb", x.around((0.3 + Ctx.rnd()) * x.dist(), Ctx.rnd() * 2), 0, 0.002, 0, 60, 0.015f * x.sz(), x.col((float) Ctx.rnd(), 0.6f)).wander(0.002f).noShrink().fade(15); }));
        Catalog.def("amb_butterflies", "Butterflies", Cat.PARTICLES).desc("Three butterflies flutter around you").rarity(Rarity.RARE).zone("ambient").uses(R).colors(0xFF6AD7FF, 0xFFFFB347).glow(false)
                .variants(ROSE, GOLD, RAINBOW, KRIVETKA).parts("Butterflies").cost(5)
                .fx(F.draw(x -> {
                    for (int i = 0; i < 3; i++) {
                        double t = x.t() * 0.7 + i * 2.1;
                        Vec3d p = x.at(Math.sin(t) * 0.9 * x.dist(), 1.2 + Math.sin(t * 1.7) * 0.5, Math.cos(t * 0.8) * 0.9 * x.dist());
                        float flap = (float) Math.abs(Math.sin(x.time * 14 + i));
                        x.c.spriteXY("butterfly", false, p, 0.09f * x.sz() * (0.25f + 0.75f * flap), 0.08f * x.sz(), x.col(i / 3f));
                    }
                }));
        Catalog.def("amb_shrimpbubbles", "Shrimp Bubbles", Cat.PARTICLES).desc("KRIVETKA exclusive: bubbles with tiny shrimps rise around you").krivetka().zone("ambient").uses(A).colors(0xFFFF8A5B, 0xFFBFF6FF)
                .variants(GOLD, OCEAN).parts("Shrimps", "Bubbles").cost(15)
                .fx(F.tick(x -> {
                    if (x.part(0)) for (int i = x.count(0.15); i > 0; i--) x.emit("shrimp", x.around(0.6 * x.dist(), 0.1), 0, 0.025, 0, 50, 0.07f * x.sz(), x.c1()).add(false).wander(0.003f).spin((float) Ctx.gauss() * 0.03f).noShrink();
                    if (x.part(1)) for (int i = x.count(0.5); i > 0; i--) x.emit("bubble", x.around(0.6 * x.dist(), 0.1), 0, 0.03, 0, 40, 0.04f * x.sz(), x.col(1f, 0.8f)).add(false).wander(0.004f);
                })).tags("shrimp", "krivetka");

        // ================================================================== MAGIC & ENERGY
        Catalog.def("magic_circle", "Magic Circle", Cat.MAGIC).desc("A rotating runic circle under your feet").rarity(Rarity.EPIC).zone("ground").uses(A | P_ROT).colors(0xFFB96CFF, 0xFF39E1FF)
                .variants(FIRE, TOXIC, GOLD, KRIVETKA).parts("Outer circle", "Inner circle", "Motes").cost(15)
                .fx(F.of(x -> {
                    double r = 1.0 * x.dist() * x.sz(), a = x.p.angle(x.t(), 0.5);
                    if (x.part(0)) x.c.disc("magic_circle", true, x.at(0, 0.03, 0), x.f.r, x.f.f, (float) r, a, x.col(0, 0.9f * x.in()));
                    if (x.part(1)) x.c.disc("magic_circle", true, x.at(0, 0.035, 0), x.f.r, x.f.f, (float) r * 0.5f, -a * 1.6, x.col(1, 0.8f * x.in()));
                }, x -> { if (x.part(2)) for (int i = x.count(0.6); i > 0; i--) x.emit("orb", x.around(1.0 * x.dist() * x.sz() * (0.4 + 0.6 * Ctx.rnd()), 0.05), 0, 0.03, 0, 25, 0.025f, x.col((float) Ctx.rnd())).twinkle(); }))
                .tags("rune", "arcane");
        Catalog.def("magic_spiral", "Energy Spiral", Cat.MAGIC).desc("Ribbons of energy coil up into the sky").rarity(Rarity.EPIC).zone("aura").uses(R).colors(0xFF39E1FF, 0xFFFFFFFF)
                .variants(FIRE, VOID, GOLD, KRIVETKA).parts("Ribbon", "Head glow").cost(40)
                .fx(F.draw(x -> {
                    for (int s = 0; s < 3; s++) {
                        Vec3d prev = null;
                        int n = x.segs(20);
                        for (int k = 0; k <= n; k++) {
                            double kk = k / (double) n;
                            double y = kk * 2.4, r = (0.6 - kk * 0.25) * x.dist() * x.sz();
                            double a = x.p.angle(x.t(), 2) + kk * 7 + s * 2.09;
                            Vec3d p = orbit(x, r, y, a);
                            if (prev != null) x.c.line(true, prev, p, 0.025f * x.sz() * (float) (1 - kk * 0.6), x.col((float) kk, (float) kk * 0.9f), x.col((float) kk, (float) kk));
                            prev = p;
                        }
                        if (x.part(1) && prev != null) x.glow(prev, 0.15f * x.sz(), x.col(1, 0.6f));
                    }
                }));
        Catalog.def("magic_lightcrown", "Lightning Crown", Cat.MAGIC).desc("Arcs of lightning crackle around your head").rarity(Rarity.LEGENDARY).zone("overhead").uses(A).colors(0xFFB6F0FF, 0xFF5A8CFF)
                .variants(FIRE, TOXIC, VOID, KRIVETKA).parts("Arcs", "Glow").cost(30)
                .fx(F.draw(x -> {
                    long seed = (long) (x.time * 14 * Math.max(0.3, x.p.speed));
                    int n = 6;
                    Vec3d c = x.head(0, 0.62, 0);
                    for (int i = 0; i < n; i++) {
                        double a0 = i * Math.PI * 2 / n + x.t() * 0.5, a1 = a0 + Math.PI * 2 / n;
                        double r = 0.36 * x.sz();
                        Vec3d p0 = c.add(x.f.hr.multiply(Math.cos(a0) * r)).add(x.f.hf.multiply(Math.sin(a0) * r)).add(x.f.hu.multiply(0.12));
                        Vec3d p1 = c.add(x.f.hr.multiply(Math.cos(a1) * r)).add(x.f.hf.multiply(Math.sin(a1) * r));
                        x.c.bolt(true, p0, p1, 4, 0.05, 0.01f * x.sz(), x.col(i / (float) n), seed + i);
                        if (x.part(1)) x.glow(p0, 0.08f, x.col(0, 0.6f));
                    }
                })).focus(1.7f, 1.8f);
        Catalog.def("magic_vortex", "Vortex", Cat.MAGIC).desc("Particles spiral into a swirling vortex at your feet").rarity(Rarity.EPIC).zone("ground").uses(R | P_RATE).colors(0xFF7A5CFF, 0xFF39E1FF)
                .variants(FIRE, TOXIC, SHADOW, KRIVETKA).parts("Arms", "Ring").cost(40)
                .fx(F.draw(x -> {
                    int arms = 3, n = x.segs(14);
                    double sp = x.p.angle(x.t(), 2.5);
                    for (int a = 0; a < arms; a++) for (int k = 0; k < n; k++) {
                        double kk = k / (double) n;
                        double r = (0.15 + kk * 1.0) * x.dist() * x.sz(), ang = sp + a * 2.09 + kk * 3.5;
                        x.c.sprite("orb", true, orbit(x, r, 0.05 + (1 - kk) * 0.4, ang), 0.04f * x.sz(), 0, x.col((float) kk, (float) (1 - kk * 0.7)));
                    }
                    if (x.part(1)) flatRing(x, x.at(0, 0.03, 0), 1.15 * x.dist() * x.sz(), sp, x.col(0.5f, 0.7f));
                }));
        Catalog.def("magic_arcane", "Arcane Orbs", Cat.MAGIC).desc("Three orbs linked by arcane threads").rarity(Rarity.RARE).zone("orbit").uses(R).colors(0xFFB96CFF, 0xFFFF7AB6)
                .variants(ICE, FIRE, TOXIC, GOLD).parts("Orbs", "Threads", "Runes").cost(25)
                .fx(F.draw(x -> {
                    Vec3d[] p = new Vec3d[3];
                    for (int i = 0; i < 3; i++) p[i] = orbit(x, 0.75 * x.dist(), 1.3 + Math.sin(x.t() * 1.5 + i * 2) * 0.15, x.p.angle(x.t(), 1) + i * 2.09);
                    for (int i = 0; i < 3; i++) {
                        x.c.sprite("orb", true, p[i], 0.08f * x.sz(), 0, x.col(i / 3f)); x.glow(p[i], 0.2f * x.sz(), x.col(i / 3f, 0.4f));
                        if (x.part(1)) x.c.line(true, p[i], p[(i + 1) % 3], 0.01f, x.col(i / 3f, 0.6f), x.col((i + 1) / 3f, 0.6f));
                        if (x.part(2)) x.c.atlas("runes", true, p[i].add(0, 0.15, 0), 0.05f, 0, x.col(i / 3f, 0.8f), i + 2, 4, 2);
                    }
                }));
        Catalog.def("magic_chakra", "Chakra Pillar", Cat.MAGIC).desc("A spinning pillar of energy with rising rings").rarity(Rarity.LEGENDARY).zone("aura").uses(R).colors(0xFF39E1FF, 0xFF7AFFD0)
                .variants(FIRE, GOLD, VOID, KRIVETKA).parts("Pillar", "Rings").cost(40)
                .fx(F.draw(x -> {
                    double r = 0.55 * x.dist() * x.sz();
                    if (x.part(0)) x.c.wall("pillar", true, x.at(0, 0, 0), x.f.u.multiply(2.3 * x.sz()), x.f.r, x.f.f, r, x.segs(24), x.p.angle(x.t(), 1), x.col(0, 0.5f * x.in()), x.col(1, 0.5f * x.in()));
                    if (x.part(1)) for (int i = 0; i < 3; i++) {
                        double k = (x.t() * 0.35 + i / 3.0) % 1.0;
                        flatRing(x, x.at(0, k * 2.3, 0), r * 1.2, 0, x.col((float) k, (float) Math.sin(k * Math.PI)));
                    }
                }));
        Catalog.def("magic_runepillar", "Rune Pillar", Cat.MAGIC).desc("Glowing runes spiral up and fade").rarity(Rarity.RARE).zone("aura").uses(R).colors(0xFFFFD66B, 0xFFFF7A3D)
                .variants(ICE, TOXIC, VOID, KRIVETKA).parts("Runes").cost(20)
                .fx(F.draw(x -> {
                    int n = x.lite ? 8 : 14;
                    for (int i = 0; i < n; i++) {
                        double k = (x.t() * 0.2 + i / (double) n) % 1.0;
                        Vec3d p = orbit(x, 0.6 * x.dist(), k * 2.4, x.p.angle(x.t(), 0.6) + i * 2.4);
                        x.c.atlas("runes", true, p, 0.07f * x.sz(), 0, x.col((float) k, (float) Math.sin(k * Math.PI)), i, 4, 2);
                    }
                }));
        Catalog.def("magic_clock", "Clockwork", Cat.MAGIC).desc("A glowing clock face ticks behind your back").rarity(Rarity.EPIC).zone("back").uses(R).colors(0xFFFFD66B, 0xFFFFFFFF)
                .variants(ICE, VOID, KRIVETKA).parts("Face", "Hands", "Ticks").cost(30)
                .fx(F.draw(x -> {
                    Vec3d c = x.at(0, 1.35, -0.55 * x.dist());
                    double R0 = 0.55 * x.sz();
                    if (x.part(0)) { x.c.ring(true, c, x.f.r, x.f.u, R0, 0.015f, x.segs(36), 0, k -> x.col(k)); x.c.ring(true, c, x.f.r, x.f.u, R0 * 0.85, 0.007f, x.segs(36), 0, k -> x.col(k, 0.6f)); }
                    if (x.part(2)) for (int i = 0; i < 12; i++) {
                        double a = i * Math.PI / 6;
                        Vec3d d = x.f.r.multiply(Math.cos(a)).add(x.f.u.multiply(Math.sin(a)));
                        x.c.line(true, c.add(d.multiply(R0 * 0.72)), c.add(d.multiply(R0 * 0.82)), 0.01f, x.col(0), x.col(0));
                    }
                    if (x.part(1)) {
                        double h = -x.p.angle(x.t(), 0.15) + Math.PI / 2, m = -x.p.angle(x.t(), 1.8) + Math.PI / 2;
                        x.c.line(true, c, c.add(x.f.r.multiply(Math.cos(h) * R0 * 0.45)).add(x.f.u.multiply(Math.sin(h) * R0 * 0.45)), 0.014f, x.col(1), x.col(1));
                        x.c.line(true, c, c.add(x.f.r.multiply(Math.cos(m) * R0 * 0.7)).add(x.f.u.multiply(Math.sin(m) * R0 * 0.7)), 0.01f, x.col(1), x.col(1));
                        x.glow(c, 0.08f, x.col(0));
                    }
                })).tags("time");
        Catalog.def("magic_blackhole", "Black Hole", Cat.MAGIC).desc("A tiny black hole with an accretion disk floats behind you").rarity(Rarity.LEGENDARY).zone("back").uses(R | P_RATE).colors(0xFFFFB347, 0xFFB96CFF)
                .variants(ICE, TOXIC, KRIVETKA).parts("Core", "Disk", "Infall").cost(35)
                .fx(F.of(x -> {
                    Vec3d c = x.at(0, 2.35, -0.5 * x.dist());
                    Vec3d u = F.rot(x.f.r, x.f.f, 0.3), v = F.rot(x.f.f, x.f.r, -0.5);
                    double sp = x.p.angle(x.t(), 1.5);
                    if (x.part(1)) { x.c.band("trail", true, c, u, v, 0.32 * x.sz(), 0.09 * x.sz(), x.segs(32), sp, k -> x.col(k)); x.glow(c, 0.5f * x.sz(), x.col(0, 0.35f)); }
                    if (x.part(0)) { x.c.sprite("orb", false, c, 0.17f * x.sz(), 0, 0xFF000000); x.c.sprite("ring_glow", true, c, 0.2f * x.sz(), 0, x.col(1, 0.6f)); }
                }, x -> {
                    if (!x.part(2)) return;
                    for (int i = x.count(0.6); i > 0; i--) {
                        Vec3d c = x.at(0, 2.35, -0.5 * x.dist());
                        Vec3d d = new Vec3d(Ctx.gauss(), Ctx.gauss() * 0.3, Ctx.gauss()).normalize().multiply(0.7 * x.sz());
                        x.emit("orb", c.add(d), d.multiply(-0.06), 16, 0.025f, x.col((float) Ctx.rnd())).phys(0, 1f);
                    }
                })).focus(1.5f, 1.0f);
        Catalog.def("magic_soulflames", "Soul Flames", Cat.MAGIC).desc("Blue spirit flames orbit you").rarity(Rarity.RARE).zone("orbit").uses(R | P_RATE).colors(0xFF7AE0FF, 0xFF2A6CFF)
                .variants(TOXIC, VOID, FIRE, KRIVETKA).parts("Flames", "Wisps").cost(25)
                .fx(F.of(x -> {
                    for (int i = 0; i < 3; i++) {
                        Vec3d p = orbit(x, 0.7 * x.dist(), 0.9 + Math.sin(x.t() * 2 + i * 2) * 0.3, x.p.angle(x.t(), 1.4) + i * 2.09);
                        float fl = (float) (0.85 + 0.15 * Math.sin(x.time * 17 + i * 3));
                        x.c.beamV("flame", true, p.subtract(0, 0.08, 0), p.add(0, 0.18 * x.sz() * fl, 0), 0.07f * x.sz(), x.col(0.3f), x.col(0.8f, 0.8f));
                        x.glow(p, 0.18f * x.sz(), x.col(0.5f, 0.35f));
                    }
                }, x -> {
                    if (!x.part(1)) return;
                    for (int i = 0; i < 3; i++) if (Ctx.rnd() < 0.4 * x.p.rate) {
                        Vec3d p = orbit(x, 0.7 * x.dist(), 0.9 + Math.sin(x.t() * 2 + i * 2) * 0.3, x.p.angle(x.t(), 1.4) + i * 2.09);
                        x.emit("flame", p, 0, 0.02, 0, 12, 0.05f, x.col(0.5f));
                    }
                }));
        Catalog.def("magic_portal", "Portal Ring", Cat.MAGIC).desc("A swirling portal opens behind your back").rarity(Rarity.EPIC).zone("back").uses(R | P_RATE).colors(0xFFB96CFF, 0xFFFF7AB6)
                .variants(TOXIC, FIRE, OCEAN, KRIVETKA).parts("Ring", "Swirl", "Particles").cost(30)
                .fx(F.of(x -> {
                    Vec3d c = x.at(0, 1.1, -0.6 * x.dist());
                    double R0 = 0.75 * x.sz(), sp = x.p.angle(x.t(), 1.5);
                    if (x.part(0)) x.c.band("trail", true, c, x.f.r, x.f.u, R0, 0.08 * x.sz(), x.segs(32), sp, k -> x.col(k));
                    if (x.part(1)) { x.c.disc("magic_circle", true, c, x.f.r, x.f.u, (float) R0 * 0.9f, -sp, x.col(0.5f, 0.5f)); x.c.disc("bloom", true, c, x.f.r, x.f.u, (float) R0, 0, x.col(1, 0.25f)); }
                }, x -> {
                    if (!x.part(2)) return;
                    for (int i = x.count(0.5); i > 0; i--) {
                        double a = Ctx.rnd() * 6.28;
                        Vec3d c = x.at(0, 1.1, -0.6 * x.dist());
                        Vec3d d = x.f.r.multiply(Math.cos(a)).add(x.f.u.multiply(Math.sin(a))).multiply(0.75 * x.sz());
                        x.emit("twinkle", c.add(d), d.multiply(-0.04), 20, 0.04f, x.col((float) Ctx.rnd())).phys(0, 1f);
                    }
                }));
    }

    /** Fluffy cloud above the head. */
    static void cloud(Ctx x, int color) {
        double s = x.sz();
        Vec3d base = x.at(0, 2.6 + Math.sin(x.t() * 1.5) * 0.03, 0);
        double[][] puffs = {{0, 0, 0, 0.32}, {-0.25, -0.03, 0.05, 0.24}, {0.27, -0.02, -0.04, 0.25}, {0.05, 0.1, -0.1, 0.22}, {-0.1, -0.05, -0.15, 0.2}};
        for (double[] p : puffs) x.c.sprite("cloud", false, base.add(x.f.dir(p[0] * s, p[1] * s, p[2] * s)), (float) (p[3] * s), 0, ColorUtil.lerp(color, 0xFF000000, (float) (p[1] < 0 ? 0.12 : 0)));
    }
}
