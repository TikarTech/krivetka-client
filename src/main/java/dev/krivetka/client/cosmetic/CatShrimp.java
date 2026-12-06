package dev.krivetka.client.cosmetic;

import static dev.krivetka.client.cosmetic.CosParams.*;
import static dev.krivetka.client.cosmetic.CosmeticDef.*;

import dev.krivetka.client.cosmetic.CosParams.Variant;
import dev.krivetka.client.cosmetic.CosmeticDef.Cat;
import dev.krivetka.client.cosmetic.CosmeticDef.Rarity;
import dev.krivetka.client.util.ColorUtil;
import java.util.List;
import net.minecraft.util.math.Vec3d;

/** KRIVETKA 2.2: the big shrimp collection (70 exclusive shrimp-themed cosmetics across every category). */
final class CatShrimp {
    private CatShrimp() {}

    static final int A = P_BASE | P_RATE | P_DIST, R = P_BASE | P_DIST | P_ROT, T = P_BASE | P_RATE, W = CatWear.W | P_SPEED, PET = CatPets.PET;
    static final int SH1 = 0xFFFF8A5B, SH2 = 0xFFE0203A;
    static final Variant COOKED = new Variant("Cooked", 0xFFFF9A6A, 0xFFFFE0C8), BLUE = new Variant("Blue lobster", 0xFF6FB8FF, 0xFF1A3BD8),
            GHOST = new Variant("Ghost", 0xFFEAF6FF, 0xFF9FB8D8), TIGER = new Variant("Tiger prawn", 0xFFFFB347, 0xFF3A2414);
    static final Variant[] SV = {GOLD, OCEAN, NEON, COOKED, BLUE, VOID, RAINBOW};

    static CosmeticDef def(String id, String name, Cat cat, String desc) {
        return Catalog.def("shr_" + id, name, cat).desc("KRIVETKA exclusive: " + desc).krivetka().colors(SH1, SH2).variants(SV).tags("shrimp", "krivetka", "2.2");
    }

    static float rotFor(Vec3d tangent, Ctx x) {
        Vec3d r = x.c.camRight(), u = x.c.camUp();
        return (float) Math.atan2(tangent.dotProduct(u), tangent.dotProduct(r));
    }

    /** Ring(s) of shrimp sprites orbiting the body. */
    static Fx orbit(int n, double radius, double y, double tilt, int rings, double helix, float size) {
        return F.draw(x -> {
            double R0 = radius * x.dist() * x.sz();
            for (int g = 0; g < rings; g++) {
                double tl = tilt + g * Math.PI / Math.max(1, rings);
                Vec3d axis = F.rot(Canvas.UP, x.f.r, tilt == 0 && rings == 1 ? 0 : tl);
                Vec3d u = F.rot(x.f.r, axis, g * 1.1), v = axis.crossProduct(u).normalize();
                Vec3d c = x.at(0, y + (helix > 0 ? 0 : 0), 0);
                for (int i = 0; i < n; i++) {
                    double a = x.p.angle(x.t(), 1.6 - g * 0.3) + i * Math.PI * 2 / n;
                    double hy = helix > 0 ? ((i / (double) n + x.t() * 0.15) % 1.0) * helix - helix / 2 : 0;
                    Vec3d p = c.add(u.multiply(Math.cos(a) * R0)).add(v.multiply(Math.sin(a) * R0)).add(0, hy, 0);
                    Vec3d tan = u.multiply(-Math.sin(a)).add(v.multiply(Math.cos(a)));
                    float k = i / (float) n;
                    x.c.sprite("shrimp", false, p, size * x.sz(), rotFor(tan, x), x.col(k, x.p.opacity));
                    if (x.add() && i % 2 == 0) x.glow(p, size * 2.2f * x.sz(), x.col(k, 0.25f * x.in()));
                }
            }
        });
    }

    /** Ambient emitter around the body (vy > 0 rises, < 0 falls from above). */
    static Fx ambient(String[] tex, double rate, double radius, double vy, int life, float size, boolean twinkle) {
        return F.tick(x -> {
            for (int i = x.count(rate); i > 0; i--) {
                double y = vy >= 0 ? Ctx.rnd(0, 0.6) : Ctx.rnd(2.0, 2.6);
                String t = tex[Ctx.RND.nextInt(tex.length)];
                CParticle q = x.emit(t, x.around(radius * x.dist() * (0.4 + Ctx.rnd() * 0.6), y), Ctx.gauss() * 0.003, vy, Ctx.gauss() * 0.003, life,
                        size * x.sz() * (float) (0.7 + Ctx.rnd() * 0.6), x.col((float) Ctx.rnd())).wander(0.002f).spin((float) (Ctx.gauss() * 0.05));
                if (twinkle) q.twinkle();
                if (t.equals("shrimp") || t.equals("bubble")) q.add(false);
            }
        });
    }

    /** Trail emitter while moving. */
    static Fx trail(String[] tex, double rate, double y, float size, int life, float grav) {
        return F.tick(x -> {
            if (!x.f.moving && !x.f.gui) return;
            for (int i = x.count(rate); i > 0; i--) {
                String t = tex[Ctx.RND.nextInt(tex.length)];
                CParticle q = x.emit(t, x.at(Ctx.gauss() * 0.15, y + Ctx.gauss() * 0.08, -0.25), Ctx.gauss() * 0.004, 0.002, Ctx.gauss() * 0.004, life,
                        size * x.sz(), x.col((float) Ctx.rnd())).phys(grav, 0.94f).spin((float) (Ctx.gauss() * 0.08));
                if (t.equals("shrimp") || t.equals("bubble")) q.add(false);
            }
        });
    }

    static Fx burstOn(Ev on, Ev also, String tex, int n, double speed, float size, int life, float grav, String ring) {
        return F.ev((x, e, at) -> {
            if (e != on && e != also) return;
            x.burst(at.add(0, on == Ev.HIT ? 0 : 0.1, 0), n, tex, speed, size * x.sz(), life, grav);
            if (ring != null) CatMotion.ringPulse(x, at.add(0, 0.05, 0), 0.1, 1.1 * x.sz(), 0.6, x.col(0), ring);
            if (!tex.equals("shrimp")) x.burst(at.add(0, 0.2, 0), Math.max(3, n / 3), "shrimp", speed * 0.8, 0.12f * x.sz(), life + 6, grav);
        });
    }

    static void shrimp3d(Ctx x, Vec3d o, Vec3d fwd, Vec3d side, double s, int c1, int c2) {
        CatWear.shrimp(x, o, fwd, Canvas.UP, side, s, c1, c2, x.t(), x.add());
    }

    static Vec3d side(Vec3d fwd) { return fwd.crossProduct(Canvas.UP).normalize().negate(); }

    static void register() {
        // ============================================================ RINGS (8)
        String[][] orbits = {
                {"carousel", "Shrimp Carousel", "six shrimps ride a merry-go-round at your waist"},
                {"twin", "Twin Shrimp Orbit", "two shrimps chase each other around you"},
                {"belt", "Shrimp Galaxy Belt", "a dense glowing belt of krill"},
                {"tilted", "Tilted Krill Ring", "a slanted ring of shrimps like a planet's ring"},
                {"atom", "Shrimp Atom", "three crossing shrimp orbits like an atom"},
                {"headorbit", "Shrimp Crown Orbit", "little shrimps circle just above your head"},
                {"helix", "Shrimp Tornado", "a rising helix of shrimps spins around you"},
                {"lazy", "Lazy Shrimp Loop", "a slow wide loop of sleepy shrimps"}};
        Fx[] orbitFx = {orbit(6, 0.75, 1.0, 0, 1, 0, 0.16f), orbit(2, 0.7, 1.2, 0, 1, 0, 0.2f), orbit(16, 0.85, 0.9, 0, 1, 0, 0.1f),
                orbit(10, 0.9, 1.1, 0.45, 1, 0, 0.12f), orbit(4, 0.7, 1.0, 0.9, 3, 0, 0.11f), orbit(7, 0.42, 2.15, 0, 1, 0, 0.09f),
                orbit(14, 0.6, 1.0, 0, 1, 2.0, 0.11f), orbit(5, 1.25, 0.8, 0, 1, 0, 0.15f)};
        for (int i = 0; i < orbits.length; i++)
            def(orbits[i][0], orbits[i][1], Cat.RINGS, orbits[i][2]).zone("orbit").uses(R).rarity(i % 3 == 2 ? Rarity.LEGENDARY : Rarity.EPIC)
                    .parts("Shrimps").cost(6 + i * 2).fx(orbitFx[i]);

        // ============================================================ PARTICLES (7)
        Object[][] amb = {
                {"rise", "Rising Shrimps", "tiny shrimps float up around you like bubbles", new String[]{"shrimp"}, 0.35, 0.8, 0.012, 40, 0.09f, false},
                {"snow", "Shrimp Snowfall", "shrimps gently snow down on you", new String[]{"shrimp", "snow"}, 0.4, 1.0, -0.01, 60, 0.08f, false},
                {"fountain", "Shrimp Bubble Fountain", "bubbles and shrimps bubble up from the ground", new String[]{"bubble", "bubble", "shrimp"}, 0.6, 0.5, 0.02, 30, 0.07f, false},
                {"sparkle", "Shrimp Sparkles", "orange sparkles and shrimps twinkle around you", new String[]{"twinkle", "shrimp"}, 0.5, 0.9, 0.004, 30, 0.06f, true},
                {"plankton", "Glowing Plankton", "glowing sea plankton drifts around you", new String[]{"orb", "twinkle"}, 0.7, 1.1, 0.002, 50, 0.04f, true},
                {"hearts", "Shrimp Love", "hearts and shrimps float up", new String[]{"heart", "shrimp"}, 0.3, 0.7, 0.01, 35, 0.08f, false},
                {"embers", "Spicy Shrimp Embers", "hot embers and grilled shrimps rise", new String[]{"ember", "shrimp", "flame"}, 0.5, 0.6, 0.015, 28, 0.07f, false}};
        for (Object[] a : amb)
            def((String) a[0], (String) a[1], Cat.PARTICLES, (String) a[2]).zone("ambient").uses(A).rarity(Rarity.RARE).parts("Particles").cost(15)
                    .fx(ambient((String[]) a[3], (double) a[4], (double) a[5], (double) a[6], (int) a[7], (float) a[8], (boolean) a[9]));

        // ============================================================ TRAILS (6)
        Object[][] tr = {
                {"trail_school", "Shrimp School Trail", "a school of shrimps swims in your wake", new String[]{"shrimp"}, 0.6, 0.6, 0.1f, 30, 0f},
                {"trail_bubbles", "Bubble Wake", "a stream of bubbles and shrimps behind you", new String[]{"bubble", "bubble", "shrimp"}, 0.9, 0.4, 0.07f, 25, -0.001f},
                {"trail_coral", "Coral Dust", "pink coral dust and shrimps follow your steps", new String[]{"petal", "shrimp"}, 0.7, 0.2, 0.07f, 30, 0.001f},
                {"trail_neon", "Neon Krill Trail", "glowing neon krill streak behind you", new String[]{"shrimp", "spark"}, 0.8, 0.8, 0.08f, 22, 0f},
                {"trail_stars", "Starry Shrimp Trail", "stars and shrimps sparkle where you walk", new String[]{"star", "shrimp", "twinkle"}, 0.7, 0.5, 0.07f, 28, 0f},
                {"trail_ink", "Ink Cloud Trail", "dark ink puffs with hiding shrimps", new String[]{"smoke", "shrimp"}, 0.5, 0.5, 0.14f, 35, -0.0005f}};
        for (Object[] a : tr)
            def((String) a[0], (String) a[1], Cat.TRAILS, (String) a[2]).zone("trail").uses(T).rarity(Rarity.RARE).parts("Particles").cost(12).move()
                    .fx(trail((String[]) a[3], (double) a[4], (double) a[5], (float) a[6], (int) a[7], (float) a[8]));

        // ============================================================ JUMP (5) / HIT (5) / SPAWN (3)
        def("jump_pop", "Shrimp Pop Jump", Cat.JUMP, "shrimps pop out when you jump").zone("ground").uses(T).cost(10).jump().fx(burstOn(Ev.JUMP, Ev.JUMP, "shrimp", 10, 0.16, 0.1f, 22, 0.012f, null));
        def("jump_ring", "Krill Ring Landing", Cat.JUMP, "a glowing ring and shrimps on landing").zone("ground").uses(T).cost(10).jump().fx(burstOn(Ev.LAND, Ev.LAND, "spark", 12, 0.14, 0.06f, 14, 0.02f, "ring_glow"));
        def("jump_bubble", "Bubble Bounce", Cat.JUMP, "a burst of bubbles on every jump and landing").zone("ground").uses(T).cost(10).jump().fx(burstOn(Ev.JUMP, Ev.LAND, "bubble", 14, 0.12, 0.07f, 20, -0.004f, null));
        def("jump_wave", "Tidal Landing", Cat.JUMP, "a water ring splashes out on landing").zone("ground").uses(T).cost(10).jump().fx(burstOn(Ev.LAND, Ev.LAND, "bubble", 8, 0.18, 0.06f, 18, 0.02f, "ring"));
        def("jump_rocket", "Shrimp Rocket", Cat.JUMP, "shrimp-shaped fire jets on jump").zone("ground").uses(T).cost(12).jump().rarity(Rarity.EPIC).fx(burstOn(Ev.JUMP, Ev.JUMP, "flame", 14, 0.12, 0.09f, 14, -0.01f, "ring_glow"));
        def("hit_claw", "Claw Strike", Cat.HIT, "claw slashes and shrimps burst from the target").zone("hit").uses(T).cost(10).hit().fx(F.both(burstOn(Ev.HIT, Ev.HIT, "slash", 3, 0.05, 0.4f, 8, 0f, null), burstOn(Ev.HIT, Ev.HIT, "spark", 8, 0.2, 0.05f, 10, 0.02f, null)));
        def("hit_bubbles", "Bubble Hit", Cat.HIT, "a cloud of bubbles bursts on hit").zone("hit").uses(T).cost(10).hit().fx(burstOn(Ev.HIT, Ev.HIT, "bubble", 14, 0.15, 0.07f, 18, -0.004f, null));
        def("hit_stars", "Seastar Hit", Cat.HIT, "stars and shrimps scatter from the target").zone("hit").uses(T).cost(10).hit().fx(burstOn(Ev.HIT, Ev.HIT, "star", 10, 0.2, 0.07f, 14, 0.015f, null));
        def("hit_ring", "Shockwave Shrimp", Cat.HIT, "a ring shockwave with shrimps on every hit").zone("hit").uses(T).cost(10).hit().fx(burstOn(Ev.HIT, Ev.HIT, "spark", 6, 0.2, 0.05f, 10, 0.02f, "ring_glow"));
        def("hit_heart", "Shrimp Kiss", Cat.HIT, "hearts and shrimps pop out of the target").zone("hit").uses(T).cost(10).hit().fx(burstOn(Ev.HIT, Ev.HIT, "heart", 8, 0.14, 0.08f, 20, 0.005f, null));
        def("spawn_swirl", "Shrimp Whirl Arrival", Cat.SPAWN, "a whirl of shrimps when you appear").zone("spawn").uses(T).cost(20).spawnFx().fx(burstOn(Ev.SPAWN, Ev.DESPAWN, "shrimp", 20, 0.2, 0.12f, 30, 0.004f, "ring_glow"));
        def("spawn_bubbles", "Deep Sea Arrival", Cat.SPAWN, "you appear in a column of bubbles").zone("spawn").uses(T).cost(20).spawnFx().fx(burstOn(Ev.SPAWN, Ev.DESPAWN, "bubble", 24, 0.12, 0.08f, 30, -0.008f, "ring"));
        def("spawn_gold", "Golden Shrimp Arrival", Cat.SPAWN, "golden sparks and shrimps herald you").zone("spawn").uses(T).cost(20).spawnFx().rarity(Rarity.LEGENDARY).colors(0xFFFFF0A0, 0xFFD69A1E).fx(burstOn(Ev.SPAWN, Ev.DESPAWN, "twinkle", 24, 0.2, 0.08f, 30, 0.002f, "ring_glow"));

        // ============================================================ HALOS (5)
        def("halo_ring", "Shrimp Halo", Cat.HALOS, "a halo made of glowing shrimps").slot("halo").uses(W | P_ROT | P_INT).cost(12).focus(1.95f, 2.2f).fx(F.draw(x -> {
            Vec3d c = x.head(0, 0.75, 0); double r = 0.32 * x.sz(), a0 = x.p.angle(x.t(), 1.2);
            x.c.ring(true, c, x.f.hr, x.f.hf, r, 0.03f * x.sz(), x.segs(28), a0, k -> x.col(k, 0.8f * x.in()));
            for (int i = 0; i < 6; i++) { double a = a0 + i * Math.PI / 3; x.c.sprite("shrimp", false, c.add(x.f.hr.multiply(Math.cos(a) * r)).add(x.f.hf.multiply(Math.sin(a) * r)), 0.08f * x.sz(), (float) a, x.col(i / 6f, x.p.opacity)); }
        }));
        def("halo_sun", "Shrimp Sun", Cat.HALOS, "a radiant sun disc with a shrimp at its heart behind your head").slot("halo").uses(W | P_ROT | P_INT).cost(10).rarity(Rarity.LEGENDARY).focus(1.8f, 2.0f).fx(F.draw(x -> {
            Vec3d c = x.head(0, 0.45, 0.32); Vec3d u = x.f.hr, v = x.f.hu;
            x.c.disc("ring_glow", true, c, u, v, 0.45f * x.sz(), x.p.angle(x.t(), 0.4), x.col(0, 0.7f * x.in()));
            x.c.disc("bloom", true, c, u, v, 0.35f * x.sz(), 0, x.col(0.5f, 0.4f * x.in()));
            x.c.sprite("shrimp", false, c.add(x.f.hf.multiply(0.02)), 0.18f * x.sz(), (float) Math.sin(x.t()) * 0.2f, x.c1());
        }));
        def("halo_star", "Shrimp Star", Cat.HALOS, "a spinning star with five shrimp points").slot("symbol").uses(W | P_ROT | P_INT).cost(8).focus(1.95f, 2.2f).fx(F.draw(x -> {
            Vec3d c = x.head(0, 0.95, 0); double a0 = x.p.angle(x.t(), 1.0);
            x.c.sprite("star", true, c, 0.25f * x.sz(), (float) a0, x.col(0, 0.9f * x.in()));
            for (int i = 0; i < 5; i++) { double a = a0 + i * Math.PI * 2 / 5; x.c.sprite("shrimp", false, c.add(x.c.camRight().multiply(Math.cos(a) * 0.22 * x.sz())).add(x.c.camUp().multiply(Math.sin(a) * 0.22 * x.sz())), 0.07f * x.sz(), (float) a, x.col(i / 5f, x.p.opacity)); }
        }));
        def("halo_double", "Double Krill Halo", Cat.HALOS, "two counter-rotating shrimp halos").slot("halo").uses(W | P_ROT | P_INT).cost(16).rarity(Rarity.EPIC).focus(1.95f, 2.2f).fx(F.draw(x -> {
            for (int g = 0; g < 2; g++) {
                Vec3d c = x.head(0, 0.72 + g * 0.1, 0); double r = (0.3 - g * 0.08) * x.sz(), a0 = x.p.angle(x.t(), g == 0 ? 1.2 : -1.8);
                x.c.ring(true, c, x.f.hr, x.f.hf, r, 0.02f * x.sz(), x.segs(24), a0, k -> x.col(k, 0.7f * x.in()));
                for (int i = 0; i < 4; i++) { double a = a0 + i * Math.PI / 2; x.c.sprite("shrimp", false, c.add(x.f.hr.multiply(Math.cos(a) * r)).add(x.f.hf.multiply(Math.sin(a) * r)), 0.06f * x.sz(), (float) a, x.col(g, x.p.opacity)); }
            }
        }));
        def("halo_bubble", "Bubble Crown", Cat.HALOS, "bubbles and a shrimp ring float over your head").slot("halo").uses(W | P_ROT | P_INT).cost(14).focus(1.95f, 2.2f).fx(F.of(x -> {
            Vec3d c = x.head(0, 0.75, 0); double a0 = x.p.angle(x.t(), 0.8);
            for (int i = 0; i < 8; i++) { double a = a0 + i * Math.PI / 4; x.c.sprite(i % 2 == 0 ? "bubble" : "shrimp", false, c.add(x.f.hr.multiply(Math.cos(a) * 0.3 * x.sz())).add(x.f.hf.multiply(Math.sin(a) * 0.3 * x.sz())).add(0, Math.sin(x.t() * 2 + i) * 0.03, 0), 0.07f * x.sz(), (float) a, x.col(i / 8f, x.p.opacity)); }
        }, x -> { if (x.count(0.2) > 0) x.emit("bubble", x.head(Ctx.gauss() * 0.2, 0.8, Ctx.gauss() * 0.2), 0, 0.01, 0, 25, 0.04f * x.sz(), 0xC0FFFFFF).add(false); }));

        // ============================================================ HEAD (4)
        def("hat_trio", "Shrimp Trio Crown", Cat.HEAD, "three little 3D shrimps sit in a circle on your head").slot("hat").uses(W).glow(false).cost(60).focus(1.95f, 2.0f).fx(F.draw(x -> {
            for (int i = 0; i < 3; i++) {
                double a = i * Math.PI * 2 / 3 + x.p.angle(x.t(), 0.3);
                Vec3d fwd = x.f.hr.multiply(-Math.sin(a)).add(x.f.hf.multiply(Math.cos(a))).normalize();
                shrimp3d(x, CatWear.hp(x, Math.cos(a) * 0.17, 0.66, Math.sin(a) * 0.17), fwd, side(fwd), 0.55 * x.sz(), CatPets.solid(x, x.p.c1), CatPets.solid(x, x.p.c2));
            }
        }));
        def("hat_giant", "Giant Shrimp Hat", Cat.HEAD, "an enormous shrimp balanced on your head").slot("hat").uses(W).glow(false).cost(45).rarity(Rarity.LEGENDARY).focus(2.1f, 1.6f)
                .fx(F.draw(x -> shrimp3d(x, CatWear.hp(x, 0, 0.82, 0), x.f.hf, x.f.hr, 2.0 * x.sz(), CatPets.solid(x, x.p.c1), CatPets.solid(x, x.p.c2))));
        def("hat_spin", "Shrimp Propeller", Cat.HEAD, "a shrimp spins on top of your head like a propeller").slot("hat").uses(W).glow(false).cost(40).focus(1.95f, 2.0f).fx(F.draw(x -> {
            double a = x.t() * 4; Vec3d fwd = x.f.hr.multiply(Math.cos(a)).add(x.f.hf.multiply(Math.sin(a))).normalize();
            shrimp3d(x, CatWear.hp(x, 0, 0.75, 0), fwd, side(fwd), 0.9 * x.sz(), CatPets.solid(x, x.p.c1), CatPets.solid(x, x.p.c2));
        }));
        def("hat_tiara", "Golden Shrimp Tiara", Cat.HEAD, "a golden band with a glowing shrimp gem").slot("hat").uses(W).cost(25).rarity(Rarity.EPIC).colors(0xFFFFE08A, 0xFFFF6A3D).focus(1.9f, 2.4f).fx(F.draw(x -> {
            Vec3d c = CatWear.hp(x, 0, 0.55, 0);
            x.c.ring(x.add(), c, x.f.hr, x.f.hf, 0.29 * x.sz(), 0.04f * x.sz(), x.segs(24), 0, k -> x.c1());
            Vec3d gem = CatWear.hp(x, 0, 0.62, -0.3);
            x.c.sprite("shrimp", false, gem, 0.12f * x.sz(), 0, x.c2());
            x.glow(gem, 0.3f * x.sz(), x.col(1, 0.4f));
        }));

        // ============================================================ PETS (6)
        def("pet_school", "Shrimp School", Cat.PETS, "three shrimps swim after you in formation").slot("pet").uses(PET).glow(false).cost(70).focus(1.4f, 1.4f)
                .fx(CatPets.pet(1.5, (x, p) -> { for (int i = 0; i < 3; i++) { Vec3d o = p.o().add(p.side().multiply((i - 1) * 0.28)).add(p.fwd().multiply(i == 1 ? 0.15 : -0.1)).add(0, Math.sin(x.t() * 3 + i) * 0.05, 0); shrimp3d(x, o, p.fwd(), p.side(), 0.5 * x.sz(), CatPets.solid(x, x.p.c1), CatPets.solid(x, x.p.c2)); } }));
        def("pet_baby", "Baby Shrimp", Cat.PETS, "a tiny baby shrimp bobbing beside you").slot("pet").uses(PET).glow(false).cost(25).focus(1.4f, 1.8f)
                .fx(CatPets.pet(1.3, (x, p) -> shrimp3d(x, p.o().add(0, Math.abs(Math.sin(x.t() * 4)) * 0.08, 0), p.fwd(), p.side(), 0.45 * x.sz(), CatPets.solid(x, x.p.c1), CatPets.solid(x, x.p.c2))));
        def("pet_golden", "Golden Shrimp", Cat.PETS, "a shining golden shrimp with sparkles").slot("pet").uses(PET).cost(40).rarity(Rarity.LEGENDARY).colors(0xFFFFF0A0, 0xFFD69A1E).focus(1.4f, 1.6f)
                .fx(F.both(CatPets.pet(1.55, (x, p) -> { shrimp3d(x, p.o(), p.fwd(), p.side(), 0.8 * x.sz(), CatPets.solid(x, x.p.c1), CatPets.solid(x, x.p.c2)); x.glow(p.o(), 0.7f * x.sz(), x.col(0, 0.35f * x.in())); }), CatPets.petTick(0.4, "twinkle", 0.04f)));
        def("pet_ghost", "Ghost Shrimp", Cat.PETS, "a see-through ghostly shrimp that drifts after you").slot("pet").uses(PET).cost(35).rarity(Rarity.EPIC).colors(0xFFEAF6FF, 0xFF9FB8D8).focus(1.4f, 1.6f)
                .fx(CatPets.pet(1.6, (x, p) -> { int a = Math.round(255 * x.p.opacity * 0.45f); shrimp3d(x, p.o(), p.fwd(), p.side(), 0.85 * x.sz(), ColorUtil.withAlpha(x.p.c1, a), ColorUtil.withAlpha(x.p.c2, a)); x.glow(p.o(), 0.6f * x.sz(), x.col(0, 0.25f)); }));
        def("pet_neon", "Neon Shrimp", Cat.PETS, "a glowing neon shrimp with light trails").slot("pet").uses(PET).cost(35).rarity(Rarity.EPIC).colors(0xFF00FFE0, 0xFFFF00C8).focus(1.4f, 1.6f)
                .fx(F.both(CatPets.pet(1.5, (x, p) -> { shrimp3d(x, p.o(), p.fwd(), p.side(), 0.8 * x.sz(), CatPets.solid(x, x.p.c1), CatPets.solid(x, x.p.c2)); x.glow(p.o(), 0.8f * x.sz(), x.col(0.5f, 0.45f * x.in())); }), CatPets.petTick(0.6, "spark", 0.03f)));
        def("pet_bubble", "Shrimp in a Bubble", Cat.PETS, "a shrimp floating inside a big soap bubble").slot("pet").uses(PET).glow(false).cost(40).focus(1.4f, 1.6f)
                .fx(CatPets.pet(1.6, (x, p) -> { shrimp3d(x, p.o(), F.rot(p.fwd(), Canvas.UP, x.t()), side(F.rot(p.fwd(), Canvas.UP, x.t())), 0.55 * x.sz(), CatPets.solid(x, x.p.c1), CatPets.solid(x, x.p.c2)); x.c.sprite("bubble", false, p.o(), 0.55f * x.sz(), 0, ColorUtil.withAlpha(0xFFFFFFFF, Math.round(200 * x.p.opacity))); }));

        // ============================================================ WINGS (4)
        String[] FP = {"Wings", "Glow", "Particles"};
        def("wings_coral", "Coral Wings", Cat.WINGS, "branching coral wings with drifting shrimps").slot("wings").zone("back").parts(FP).uses((P_BASE | P_RATE)).cost(40).rarity(Rarity.EPIC).colors(0xFFFF7AA8, 0xFFFF3A3A)
                .fx(CatWings.wings(new CatWings.Style(CatWings.Type.CORAL).tex("fin").particles("shrimp", 0.15)));
        def("wings_krill", "Krill Feather Wings", Cat.WINGS, "feathered wings shedding tiny shrimps").slot("wings").zone("back").parts(FP).uses((P_BASE | P_RATE)).cost(40).rarity(Rarity.LEGENDARY)
                .fx(CatWings.wings(new CatWings.Style(CatWings.Type.FEATHER).tex("fin").blades(9, 2).particles("shrimp", 0.12)));
        def("wings_shell", "Prawn Shell Wings", Cat.WINGS, "armoured shell plates like a prawn's back").slot("wings").zone("back").parts(FP).uses((P_BASE | P_RATE)).cost(30).rarity(Rarity.EPIC).glow(false)
                .fx(CatWings.wings(new CatWings.Style(CatWings.Type.PLATES).tex("fin").particles("bubble", 0.1)));
        def("wings_ribbon", "Shrimp Ribbon Wings", Cat.WINGS, "flowing ribbons that wave like shrimp legs").slot("wings").zone("back").parts(FP).uses((P_BASE | P_RATE)).cost(30).rarity(Rarity.RARE)
                .fx(CatWings.wings(new CatWings.Style(CatWings.Type.RIBBON).tex("ribbon").particles("shrimp", 0.08)));

        // ============================================================ MAGIC (5)
        def("sigil", "Shrimp Sigil", Cat.MAGIC, "a rotating runic circle with shrimps marching around it").zone("ground").uses(A | P_ROT).cost(18).rarity(Rarity.EPIC).fx(F.draw(x -> {
            double r = 1.0 * x.dist() * x.sz(), a = x.p.angle(x.t(), 0.5); Vec3d c = x.at(0, 0.03, 0);
            x.c.disc("magic_circle", true, c, x.f.r, x.f.f, (float) r, a, x.col(0, 0.85f * x.in()));
            for (int i = 0; i < 8; i++) { double b = -a * 1.5 + i * Math.PI / 4; Vec3d p = c.add(x.f.r.multiply(Math.cos(b) * r * 0.75)).add(x.f.f.multiply(Math.sin(b) * r * 0.75)).add(0, 0.12, 0); x.c.sprite("shrimp", false, p, 0.1f * x.sz(), (float) b, x.col(i / 8f, x.p.opacity)); }
        }));
        def("vortex", "Shrimp Vortex", Cat.MAGIC, "a swirling column of energy and shrimps").zone("aura").uses(R).cost(40).rarity(Rarity.LEGENDARY).fx(F.draw(x -> {
            int n = x.segs(20);
            for (int k = 0; k < n; k++) {
                double kk = k / (double) n, y = ((kk + x.t() * 0.3) % 1.0) * 2.2, a = x.p.angle(x.t(), 3) + kk * Math.PI * 6, r = (0.3 + y * 0.25) * x.dist() * x.sz();
                Vec3d p = x.at(Math.cos(a) * r, y, Math.sin(a) * r); float fade = (float) Math.sin(Math.PI * y / 2.2);
                if (k % 4 == 0) x.c.sprite("shrimp", false, p, 0.09f * x.sz(), (float) a, x.col((float) kk, fade * x.p.opacity));
                else x.c.sprite("orb", true, p, 0.05f * x.sz(), 0, x.col((float) kk, fade * x.in()));
            }
        }));
        def("portal", "Shrimp Portal", Cat.MAGIC, "a glowing ring portal behind you with shrimps swimming through").zone("back").uses(R).cost(25).rarity(Rarity.EPIC).fx(F.draw(x -> {
            Vec3d c = x.at(0, 1.2, 0.55); double r = 0.6 * x.sz(), a0 = x.p.angle(x.t(), 1);
            x.c.ring(true, c, x.f.r, Canvas.UP, r, 0.06f * x.sz(), x.segs(32), a0, k -> x.col(k, 0.9f * x.in()));
            x.c.disc("bloom", true, c, x.f.r, Canvas.UP, (float) r, 0, x.col(0.5f, 0.25f * x.in()));
            for (int i = 0; i < 3; i++) { double k = (x.t() * 0.4 + i / 3.0) % 1.0; x.c.sprite("shrimp", false, c.add(x.f.r.multiply((k - 0.5) * r * 1.6)).add(0, Math.sin(k * 6 + i) * 0.15, 0), 0.1f * x.sz(), 0, x.col(i / 3f, (float) Math.sin(Math.PI * k) * x.p.opacity)); }
        }));
        def("sphere", "Shrimp Energy Sphere", Cat.MAGIC, "a shimmering sphere of light around you with shrimps inside").zone("sphere").uses(R).cost(30).rarity(Rarity.LEGENDARY).fx(F.draw(x -> {
            Vec3d c = x.at(0, 1.0, 0); double r = 1.05 * x.dist() * x.sz(), a0 = x.p.angle(x.t(), 0.6);
            for (int g = 0; g < 3; g++) { Vec3d ax = F.rot(Canvas.UP, x.f.r, g * Math.PI / 3); Vec3d u = F.rot(x.f.f, ax, a0).normalize(), v = ax.crossProduct(u).normalize(); x.c.ring(true, c, u, v, r, 0.025f * x.sz(), x.segs(32), a0, k -> x.col(k, 0.5f * x.in())); }
            for (int i = 0; i < 5; i++) { double a = a0 * 2 + i * 1.256; x.c.sprite("shrimp", false, c.add(Math.cos(a) * r * 0.6, Math.sin(a * 1.3) * r * 0.4, Math.sin(a) * r * 0.6), 0.09f * x.sz(), (float) a, x.col(i / 5f, x.p.opacity)); }
        }));
        def("runes", "Shrimp Runes", Cat.MAGIC, "glowing shrimp runes circle your waist").zone("orbit").uses(R).cost(15).fx(F.draw(x -> {
            double r = 0.7 * x.dist() * x.sz(), a0 = x.p.angle(x.t(), 0.9);
            for (int i = 0; i < 8; i++) { double a = a0 + i * Math.PI / 4; Vec3d p = x.at(Math.cos(a) * r, 1.0 + Math.sin(x.t() * 2 + i) * 0.05, Math.sin(a) * r); x.c.atlas("runes", true, p, 0.12f * x.sz(), 0, x.col(i / 8f, 0.9f * x.in()), i % 8, 4, 2); if (i % 2 == 0) x.c.sprite("shrimp", false, p.add(0, 0.16, 0), 0.06f * x.sz(), 0, x.col(i / 8f, x.p.opacity)); }
        }));

        // ============================================================ HAND (3) / MOVEMENT (3)
        def("hand_sparks", "Shrimp Sparks", Cat.HAND, "your held item sheds shrimp sparks").zone("hand").uses(T).cost(8).focus(1.0f, 1.6f).fx(F.tick(x -> {
            for (int i = x.count(0.5); i > 0; i--) x.emit(Ctx.rnd() < 0.4 ? "shrimp" : "spark", x.f.itemTip().add(x.off()), Ctx.gauss() * 0.01, 0.01, Ctx.gauss() * 0.01, 18, 0.05f * x.sz(), x.col((float) Ctx.rnd())).phys(0.01f, 0.92f);
        }));
        def("hand_bubbles", "Bubble Hand", Cat.HAND, "bubbles rise from your hand").zone("hand").uses(T).cost(8).glow(false).focus(1.0f, 1.6f).fx(F.tick(x -> {
            for (int i = x.count(0.4); i > 0; i--) x.emit("bubble", x.f.hand().add(x.off()).add(Ctx.gauss() * 0.05, 0, Ctx.gauss() * 0.05), 0, 0.015, 0, 25, 0.05f * x.sz(), 0xD0FFFFFF).wander(0.002f).add(false);
        }));
        def("hand_glow", "Shrimp Charm", Cat.HAND, "a glowing shrimp charm floats by your hand").zone("hand").uses(T).cost(6).focus(1.0f, 1.6f).fx(F.draw(x -> {
            Vec3d h = x.f.hand().add(x.off()).add(0, 0.15 + Math.sin(x.t() * 3) * 0.04, 0);
            x.c.sprite("shrimp", false, h, 0.12f * x.sz(), (float) Math.sin(x.t() * 2) * 0.3f, x.c1());
            x.glow(h, 0.35f * x.sz(), x.col(0.5f, 0.35f * x.in()));
        }));
        def("move_steps", "Shrimp Footprints", Cat.MOVEMENT, "every step leaves a little shrimp print").zone("motion").uses(T).cost(6).move().glow(false).fx(F.tick(x -> {
            if (!(x.f.moving && x.f.ground) && !x.f.gui) return;
            if (x.count(0.15) > 0) { x.s.side = -x.s.side; x.emit("shrimp", x.at(0.12 * x.s.side, 0.03, 0), 0, 0, 0, 50, 0.15f * x.sz(), x.c1()).flat().add(false).rot((float) Math.atan2(x.f.f.x, x.f.f.z)); }
        }));
        def("move_sprint", "Sprint Krill", Cat.MOVEMENT, "shrimps streak behind you when sprinting").zone("motion").uses(T).cost(8).move().fx(F.tick(x -> {
            if (!x.f.sprint && !x.f.gui) return;
            for (int i = x.count(0.7); i > 0; i--) x.emit("shrimp", x.at(Ctx.gauss() * 0.25, 0.3 + Ctx.rnd() * 1.2, -0.3), x.f.f.multiply(-0.04), 18, 0.08f * x.sz(), x.col((float) Ctx.rnd())).add(false);
        }));
        def("move_swim", "Shrimp Swimmer", Cat.MOVEMENT, "shrimps swim along with you in water").zone("motion").uses(T).cost(8).move().glow(false).fx(F.tick(x -> {
            if (!x.f.water && !x.f.swim && !x.f.gui) return;
            for (int i = x.count(0.4); i > 0; i--) x.emit(Ctx.rnd() < 0.5 ? "shrimp" : "bubble", x.around(0.6, Ctx.rnd(0.2, 1.4)), Ctx.gauss() * 0.01, 0.004, Ctx.gauss() * 0.01, 30, 0.07f * x.sz(), x.col((float) Ctx.rnd())).wander(0.004f).add(false);
        }));

        // ============================================================ FACE (2)
        def("face_earrings", "Shrimp Earrings", Cat.FACE, "two little shrimps dangle from your ears").slot("ears").uses(W).cost(6).glow(false).focus(1.75f, 3.0f).fx(F.draw(x -> {
            for (int s = -1; s <= 1; s += 2) { Vec3d p = CatWear.hp(x, s * 0.27, 0.12 + Math.sin(x.t() * 3 + s) * 0.02, 0); x.c.sprite("shrimp", false, p, 0.09f * x.sz(), (float) (Math.sin(x.t() * 3 + s) * 0.4), x.c1()); }
        }));
        def("face_whiskers", "Shrimp Whiskers", Cat.FACE, "long shrimp antennae sprout from under your nose").slot("nose").uses(W | P_SPEED).cost(8).focus(1.75f, 3.0f).fx(F.draw(x -> {
            for (int s = -1; s <= 1; s += 2) {
                Vec3d prev = CatWear.hp(x, s * 0.05, 0.3, -0.27);
                for (int i = 1; i <= 8; i++) { double k = i / 8.0; Vec3d p = CatWear.hp(x, s * (0.05 + k * 0.45), 0.3 + Math.sin(x.t() * 2 + k * 3) * 0.05 * k - k * 0.1, -0.27 - k * 0.15); x.c.line("beam", x.add(), prev, p, 0.012f * x.sz(), x.c1(), x.c2()); prev = p; }
            }
        }));

        // ============================================================ KRIVETKA SHOWCASE (4)
        def("supernova", "Shrimp Supernova", Cat.KRIVETKA, "a pulsing star of light with shrimps blasting outward").zone("krivetka").uses(A | P_ROT).cost(50).rarity(Rarity.KRIVETKA).fx(F.both(F.draw(x -> {
            Vec3d c = x.at(0, 1.0, 0); float pulse = (float) (0.75 + 0.25 * Math.sin(x.t() * 3));
            x.glow(c, 2.2f * x.sz() * pulse, x.col(0, 0.25f * x.in()));
            for (int i = 0; i < 12; i++) { double a = i * Math.PI / 6 + x.p.angle(x.t(), 0.5), k = (x.t() * 0.5 + i / 12.0) % 1.0; Vec3d d = new Vec3d(Math.cos(a), Math.sin(a * 0.5) * 0.4, Math.sin(a)); x.c.sprite("shrimp", false, c.add(d.multiply(0.3 + k * 1.4 * x.dist())), 0.1f * x.sz(), (float) a, x.col((float) k, (float) (1 - k) * x.p.opacity)); }
        }), ambient(new String[]{"twinkle"}, 0.5, 1.0, 0.004, 25, 0.05f, true)));
        def("throne", "Shrimp Throne Aura", Cat.KRIVETKA, "a royal ring of golden shrimps and rays rises around you").zone("krivetka").uses(A | P_ROT).cost(45).rarity(Rarity.KRIVETKA).colors(0xFFFFE08A, 0xFFFF6A3D).fx(F.draw(x -> {
            double r = 0.9 * x.dist() * x.sz(), a0 = x.p.angle(x.t(), 0.4);
            for (int i = 0; i < 10; i++) { double a = a0 + i * Math.PI / 5; Vec3d b = x.at(Math.cos(a) * r, 0.05, Math.sin(a) * r); x.c.beamV("beam", true, b, b.add(0, 1.6 * x.sz(), 0), 0.05f * x.sz(), x.col(i / 10f, 0.5f * x.in()), ColorUtil.withAlpha(x.col(i / 10f), 0)); x.c.sprite("shrimp", false, b.add(0, 0.6 + Math.sin(x.t() * 2 + i) * 0.3, 0), 0.12f * x.sz(), 0, x.col(i / 10f, x.p.opacity)); }
        }));
        def("dome", "Ocean Dome", Cat.KRIVETKA, "a translucent underwater dome with bubbles and shrimps").zone("krivetka").uses(A).cost(45).rarity(Rarity.KRIVETKA).colors(0xFF7FF3FF, 0xFFFF8A5B).fx(F.both(F.draw(x -> {
            Vec3d c = x.at(0, 0.05, 0); double r = 1.3 * x.dist() * x.sz();
            for (int g = 0; g < 4; g++) { double y = g * 0.3 * r, rr = Math.sqrt(Math.max(0, r * r - y * y)); x.c.ring(true, c.add(0, y, 0), x.f.r, x.f.f, rr, 0.02f * x.sz(), x.segs(32), x.p.angle(x.t(), 0.3), k -> x.col(0, 0.35f * x.in())); }
        }), ambient(new String[]{"bubble", "shrimp", "bubble"}, 0.8, 1.1, 0.012, 40, 0.07f, false)));
        def("parade", "Shrimp Parade", Cat.KRIVETKA, "a marching line of 3D shrimps circles you").zone("krivetka").uses(R).glow(false).cost(80).rarity(Rarity.KRIVETKA).fx(F.draw(x -> {
            int n = x.lite ? 4 : 7; double r = 1.0 * x.dist() * x.sz();
            for (int i = 0; i < n; i++) { double a = x.p.angle(x.t(), 0.8) + i * Math.PI * 2 / n; Vec3d fwd = new Vec3d(-Math.sin(a), 0, Math.cos(a)); Vec3d p = x.at(Math.cos(a) * r, 0.25 + Math.abs(Math.sin(x.t() * 4 + i)) * 0.12, Math.sin(a) * r); shrimp3d(x, p, fwd, side(fwd), 0.45 * x.sz(), CatPets.solid(x, x.p.c1), CatPets.solid(x, x.p.c2)); }
        }));
    }

    static List<CosmeticDef> all() { java.util.ArrayList<CosmeticDef> o = new java.util.ArrayList<>(); for (CosmeticDef d : Catalog.all()) if (d.id.startsWith("shr_")) o.add(d); return o; }
}
