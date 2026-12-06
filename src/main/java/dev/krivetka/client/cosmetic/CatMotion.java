package dev.krivetka.client.cosmetic;

import static dev.krivetka.client.cosmetic.CosParams.*;
import static dev.krivetka.client.cosmetic.CosmeticDef.*;

import dev.krivetka.client.cosmetic.CosmeticDef.Cat;
import dev.krivetka.client.cosmetic.CosmeticDef.Ev;
import dev.krivetka.client.cosmetic.CosmeticDef.Rarity;
import dev.krivetka.client.util.ColorUtil;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.math.Vec3d;

/** Trails, movement, jump / landing, spawn / despawn, hit and weapon / item effects. */
final class CatMotion {
    private CatMotion() {}
    static final int T = P_BASE | P_RATE;

    static double ease(float k) { return 1 - (1 - k) * (1 - k); }

    /** Trail points: current feet position followed by history (skips teleports). */
    static List<Vec3d> pts(Ctx x, int max) {
        List<Vec3d> out = new ArrayList<>(max + 1);
        out.add(x.f.pos);
        Vec3d prev = x.f.pos;
        for (Vec3d h : x.f.history) {
            if (out.size() > max) break;
            if (h.distanceTo(prev) > 4) break;
            out.add(h); prev = h;
        }
        return out;
    }

    static void ribbon(Ctx x, String tex, double y0, double y1, int max, float offStep, float alpha, boolean add) { ribbon(x, tex, y0, y1, max, offStep, alpha, add, 0); }
    static void ribbon(Ctx x, String tex, double y0, double y1, int max, float offStep, float alpha, boolean add, float phase) {
        List<Vec3d> p = pts(x, x.lite ? max / 2 : max);
        int n = p.size();
        Vec3d off = x.off();
        for (int i = 0; i + 1 < n; i++) {
            float k0 = i / (float) (n - 1), k1 = (i + 1) / (float) (n - 1);
            Vec3d a = p.get(i).add(off), b = p.get(i + 1).add(off);
            if (a.squaredDistanceTo(b) < 1e-6) continue;
            int c0 = x.col(phase + k0 * offStep, alpha * (1 - k0)), c1 = x.col(phase + k1 * offStep, alpha * (1 - k1));
            double h0 = y0 * x.sz(), h1 = y1 * x.sz();
            x.c.quad(tex, add, a.add(0, h0, 0), b.add(0, h0, 0), b.add(0, h1, 0), a.add(0, h1, 0), c0, c1, c1, c0, 0, 0, 1, 1);
        }
    }

    static boolean moving(Ctx x) { return x.f.moving || x.f.gui; }

    static Vec3d behind(Ctx x, double y) { return x.at(Ctx.rnd(-0.2, 0.2), y, -0.25); }

    static Fx dropper(String tex, double rate, double y, int life, float size, float grav, boolean add) {
        return F.tick(x -> {
            if (!moving(x)) return;
            for (int i = x.count(rate); i > 0; i--) {
                CParticle q = x.emit(tex, behind(x, y * (0.6 + Ctx.rnd() * 0.8)), Ctx.gauss() * 0.005, 0.005, Ctx.gauss() * 0.005, life, size * x.sz(), x.col((float) Ctx.rnd())).phys(grav, 0.95f).add(add);
                if (tex.equals("smoke")) q.grow();
                if (tex.equals("star") || tex.equals("twinkle")) q.twinkle().spin(0.1f);
                if (tex.equals("pixel")) q.spin(0.3f);
            }
        });
    }

    static void ringPulse(Ctx x, Vec3d at, double r0, double r1, double dur, int col, String tex) {
        Vec3d u = x.f.r, v = x.f.f;
        x.c.pulse(dur, (c, k, a) -> c.disc(tex, true, at, u, v, (float) (r0 + (r1 - r0) * ease(k)), 0, ColorUtil.mulAlpha(col, 1 - k)));
    }

    static void viewRingPulse(Ctx x, Vec3d at, double r0, double r1, double dur, int col) {
        x.c.pulse(dur, (c, k, a) -> c.sprite("ring_glow", true, at, (float) (r0 + (r1 - r0) * ease(k)), 0, ColorUtil.mulAlpha(col, 1 - k)));
    }

    static void register() {
        // ================================================================== TRAILS
        Catalog.def("trail_ribbon", "Light Ribbon", Cat.TRAILS).desc("A glowing ribbon follows your path").zone("trail").uses(T).colors(0xFF39E1FF, 0xFFB96CFF)
                .variants(FIRE, TOXIC, GOLD, ROSE, KRIVETKA).parts("Ribbon").cost(30).move()
                .fx(F.draw(x -> ribbon(x, "beam", 0.1, 0.9, 30, 1f, 0.85f * x.in(), x.add())));
        Catalog.def("trail_rainbow", "Rainbow Trail", Cat.TRAILS).desc("Three stacked rainbow stripes").rarity(Rarity.RARE).zone("trail").uses(T).colors(0xFFFF5F5F, 0xFF5FA8FF).palette("Rainbow")
                .variants(KRIVETKA, ICE).parts("Stripes").cost(40).move()
                .fx(F.draw(x -> { for (int s = 0; s < 3; s++) { final int ss = s; ribbon(x, "beam", 0.25 + ss * 0.15, 0.4 + ss * 0.15, 30, 0.5f, 0.85f, x.add(), ss * 0.33f); } }));
        Catalog.def("trail_fire", "Fire Trail", Cat.TRAILS).desc("Flames burst from your footsteps").rarity(Rarity.RARE).zone("trail").uses(T).colors(0xFFFFE05A, 0xFFFF3A12)
                .variants(ICE, TOXIC, VOID, KRIVETKA).parts("Flames", "Embers").cost(30).move()
                .fx(F.both(dropper("flame", 1.4, 0.15, 14, 0.12f, -0.002f, true), F.tick(x -> { if (x.part(1) && moving(x)) for (int i = x.count(0.4); i > 0; i--) x.emit("ember", behind(x, 0.2), 0, 0.05, 0, 25, 0.03f, x.col(0)).wander(0.01f); }))).tags("fire");
        Catalog.def("trail_stars", "Star Trail", Cat.TRAILS).desc("You leave twinkling stars behind").zone("trail").uses(T).colors(0xFFFFF4C2, 0xFFFFB347)
                .variants(ICE, ROSE, RAINBOW).parts("Stars").cost(20).move().fx(dropper("star", 0.8, 0.8, 30, 0.07f, 0.001f, true));
        Catalog.def("trail_footprints", "Glowing Footprints", Cat.TRAILS).desc("Each step leaves a glowing footprint").rarity(Rarity.RARE).zone("ground").uses(T).colors(0xFF39E1FF, 0xFFB96CFF)
                .variants(FIRE, ROSE, GOLD, KRIVETKA).parts("Footprints").cost(10).move()
                .fx(F.tick(x -> {
                    if (!moving(x) || !x.f.ground) return;
                    x.s.step += x.f.gui ? 0.22 : x.f.speed;
                    if (x.s.step < 0.6) return;
                    x.s.step = 0; x.s.side = -x.s.side;
                    double b = Math.atan2(-x.f.f.x, x.f.f.z);
                    x.emit("footprint", x.at(0.13 * x.s.side, 0.02, 0), 0, 0, 0, 60, 0.11f * x.sz(), x.col(x.s.side > 0 ? 0 : 1)).flat().rot((float) (Math.PI + b)).noShrink().phys(0, 1f).fade(1);
                }));
        Catalog.def("trail_comet", "Comet Tail", Cat.TRAILS).desc("A bright comet head with a long tapering tail").rarity(Rarity.EPIC).zone("trail").uses(T).colors(0xFFFFFFFF, 0xFF39E1FF)
                .variants(FIRE, VOID, GOLD, KRIVETKA).parts("Tail", "Head").cost(30).move()
                .fx(F.draw(x -> {
                    List<Vec3d> p = pts(x, 26);
                    Vec3d up = new Vec3d(0, 0.9, 0).add(x.off());
                    for (int i = 0; i + 1 < p.size(); i++) {
                        float k = i / (float) (p.size() - 1);
                        x.c.line(true, p.get(i).add(up), p.get(i + 1).add(up), 0.12f * x.sz() * (1 - k), x.col(k, 1 - k), x.col(k, 1 - k));
                    }
                    if (x.part(1)) x.glow(x.f.pos.add(up).subtract(x.f.f.multiply(0.3)), 0.3f * x.sz(), x.col(0, 0.7f));
                }));
        Catalog.def("trail_lightning", "Lightning Trail", Cat.TRAILS).desc("Electric bolts zig-zag along your path").rarity(Rarity.EPIC).zone("trail").uses(T).colors(0xFFB6F0FF, 0xFF5A8CFF)
                .variants(FIRE, TOXIC, VOID, KRIVETKA).parts("Bolts").cost(25).move()
                .fx(F.draw(x -> {
                    List<Vec3d> p = pts(x, 24);
                    long seed = (long) (x.time * 15);
                    Vec3d up = new Vec3d(0, 0.5, 0).add(x.off());
                    for (int i = 0; i + 3 < p.size(); i += 3) {
                        float k = i / (float) p.size();
                        x.c.bolt(true, p.get(i).add(up), p.get(i + 3).add(up), 3, 0.12, 0.012f * x.sz(), x.col(k, 1 - k), seed + i);
                    }
                }));
        Catalog.def("trail_hearts", "Heart Trail", Cat.TRAILS).desc("Little hearts pop out behind you").zone("trail").uses(T).colors(0xFFFF5F8F, 0xFFFFB3C9)
                .variants(GOLD, VOID, RAINBOW).parts("Hearts").cost(15).move().fx(dropper("heart", 0.5, 0.9, 30, 0.07f, -0.002f, false));
        Catalog.def("trail_smoke", "Smoke Trail", Cat.TRAILS).desc("Puffs of smoke billow behind you").zone("trail").uses(T).colors(0xFFB0B0B8, 0xFF606070).glow(false)
                .variants(new Variant("Colored", 0xFFFF7AB6, 0xFF7A5CFF), TOXIC, FIRE).parts("Smoke").cost(20).move().fx(dropper("smoke", 0.7, 0.3, 40, 0.18f, -0.0005f, false));
        Catalog.def("trail_pixel", "Pixel Trail", Cat.TRAILS).desc("Retro pixels crumble behind you").zone("trail").uses(T).colors(0xFF39E1FF, 0xFFFF2EC8).glow(false)
                .variants(RAINBOW, GOLD, TOXIC).parts("Pixels").cost(20).move().fx(dropper("pixel", 1.2, 0.8, 30, 0.03f, 0.004f, false));
        Catalog.def("trail_music", "Melody Trail", Cat.TRAILS).desc("Music notes follow your steps").zone("trail").uses(T).colors(0xFF7AE0FF, 0xFFFF7AB6).palette("Rainbow")
                .variants(GOLD, KRIVETKA).parts("Notes").cost(15).move().fx(dropper("note", 0.4, 1.0, 35, 0.07f, -0.001f, false));
        Catalog.def("trail_glowpath", "Glow Path", Cat.TRAILS).desc("A glowing path is painted on the ground").zone("ground").uses(T).colors(0xFF39E1FF, 0xFF7AFFD0)
                .variants(FIRE, GOLD, VOID, KRIVETKA).parts("Path").cost(30).move()
                .fx(F.draw(x -> {
                    List<Vec3d> p = pts(x, 30);
                    for (int i = 0; i + 1 < p.size(); i++) {
                        float k0 = i / (float) (p.size() - 1), k1 = (i + 1) / (float) (p.size() - 1);
                        Vec3d a = p.get(i).add(0, 0.02, 0), b = p.get(i + 1).add(0, 0.02, 0);
                        Vec3d d = b.subtract(a);
                        if (d.lengthSquared() < 1e-6) continue;
                        Vec3d s = d.crossProduct(Canvas.UP).normalize().multiply(0.25 * x.sz());
                        x.c.quad("beam", true, a.subtract(s), b.subtract(s), b.add(s), a.add(s), x.col(k0, 1 - k0), x.col(k1, 1 - k1), x.col(k1, 1 - k1), x.col(k0, 1 - k0), 0, 0, 1, 1);
                    }
                }));
        Catalog.def("trail_redtide", "Red Tide Trail", Cat.TRAILS).desc("KRIVETKA signature trail: a wavy orange-red tide with bubbles").krivetka().zone("trail").uses(T).colors(0xFFFF8A3D, 0xFFE0203A)
                .variants(OCEAN, GOLD, VOID).parts("Tide", "Bubbles").cost(40).move()
                .fx(F.of(x -> {
                    List<Vec3d> p = pts(x, 30);
                    for (int layer = 0; layer < 2; layer++) {
                        for (int i = 0; i + 1 < p.size(); i++) {
                            float k0 = i / (float) (p.size() - 1), k1 = (i + 1) / (float) (p.size() - 1);
                            double w0 = Math.sin(x.t() * 4 - i * 0.5 + layer) * 0.1, w1 = Math.sin(x.t() * 4 - (i + 1) * 0.5 + layer) * 0.1;
                            Vec3d a = p.get(i).add(x.off()), b = p.get(i + 1).add(x.off());
                            if (a.squaredDistanceTo(b) < 1e-6) continue;
                            double base = 0.05 + layer * 0.25;
                            int c0 = x.col(k0 + layer * 0.5f, 0.8f * (1 - k0)), c1 = x.col(k1 + layer * 0.5f, 0.8f * (1 - k1));
                            x.c.quad("beam", true, a.add(0, base + w0, 0), b.add(0, base + w1, 0), b.add(0, base + 0.45 + w1, 0), a.add(0, base + 0.45 + w0, 0), c0, c1, c1, c0, 0, 0, 1, 1);
                        }
                    }
                }, x -> { if (x.part(1) && moving(x)) for (int i = x.count(0.5); i > 0; i--) x.emit("bubble", behind(x, 0.3), 0, 0.03, 0, 25, 0.04f, x.col(0.5f)).add(false).wander(0.004f); }))
                .tags("krivetka", "sea");
        Catalog.def("trail_krill", "Krill Trail", Cat.TRAILS).desc("KRIVETKA exclusive: a line of little shrimps follows you").krivetka().zone("trail").uses(T).colors(0xFFFF8A5B, 0xFFFF3A3A).glow(false)
                .variants(GOLD, OCEAN).parts("Shrimps").cost(10).move()
                .fx(F.draw(x -> {
                    List<Vec3d> p = pts(x, 30);
                    for (int i = 4; i < p.size(); i += 4) {
                        float k = i / (float) p.size();
                        double wig = Math.sin(x.t() * 8 + i) * 0.05;
                        x.c.sprite("shrimp", false, p.get(i).add(x.off()).add(0, 0.35 + wig, 0), 0.12f * x.sz() * (1 - k * 0.5f), (float) wig * 3, x.col(k, 1 - k * 0.7f));
                    }
                })).tags("shrimp", "krivetka");

        // ================================================================== MOVEMENT
        Catalog.def("move_speedlines", "Speed Lines", Cat.MOVEMENT).desc("Anime speed lines when you sprint").zone("motion").uses(T).colors(0xFFFFFFFF, 0xFFBFE8FF)
                .variants(FIRE, TOXIC, KRIVETKA).parts("Lines").cost(20).move()
                .fx(F.tick(x -> {
                    if (!(x.f.sprint || x.f.gui || x.f.speed > 0.25)) return;
                    for (int i = x.count(1.5); i > 0; i--) {
                        double a = Ctx.rnd() * 6.28;
                        Vec3d p = x.at(Math.cos(a) * 0.55, 0.9 + Math.sin(a) * 0.8, 0.6);
                        Vec3d v = x.f.f.multiply(-0.45);
                        x.emit("beam", p, v, 5, 0.012f, x.col((float) Ctx.rnd(), 0.8f)).streak(2.5f).noShrink().phys(0, 1f);
                    }
                }));
        Catalog.def("move_dust", "Dust Kick", Cat.MOVEMENT).desc("Dust puffs kick up from your feet").zone("motion").uses(T).colors(0xFFC8B08A, 0xFF8A7458).glow(false)
                .variants(new Variant("Snow", 0xFFFFFFFF, 0xFFDDEBFF), FIRE, VOID).parts("Dust").cost(15).move()
                .fx(F.tick(x -> {
                    if (!moving(x) || !x.f.ground) return;
                    for (int i = x.count(0.8); i > 0; i--) x.emit("smoke", x.at(Ctx.rnd(-0.2, 0.2), 0.05, -0.1), Ctx.gauss() * 0.01, 0.015, Ctx.gauss() * 0.01, 20, 0.1f * x.sz(), x.col((float) Ctx.rnd(), 0.7f)).grow().add(false);
                }));
        Catalog.def("move_sprintflames", "Sprint Flames", Cat.MOVEMENT).desc("Your feet catch fire when sprinting").rarity(Rarity.RARE).zone("motion").uses(T).colors(0xFFFFE05A, 0xFFFF3A12)
                .variants(ICE, VOID, TOXIC, KRIVETKA).parts("Flames").cost(20).move()
                .fx(F.tick(x -> {
                    if (!(x.f.sprint || x.f.gui)) return;
                    for (int i = x.count(1.5); i > 0; i--) x.emit("flame", x.at((Ctx.RND.nextBoolean() ? 0.12 : -0.12), 0.1, -0.05), 0, 0.03, 0, 10, 0.1f * x.sz(), x.col((float) Ctx.rnd())).phys(-0.002f, 0.92f);
                }));
        Catalog.def("move_swim", "Swim Bubbles", Cat.MOVEMENT).desc("Bubble streams while swimming or in water").zone("motion").uses(T).colors(0xFFBFF6FF, 0xFF7FD8FF).glow(false)
                .variants(KRIVETKA, TOXIC).parts("Bubbles").cost(15).move()
                .fx(F.tick(x -> {
                    if (!(x.f.water || x.f.swim || x.f.gui)) return;
                    for (int i = x.count(1.0); i > 0; i--) x.emit("bubble", x.f.gui ? x.head(Ctx.rnd(-0.2, 0.2), 0.2, 0.2) : behind(x, Ctx.rnd(0.2, 1.6)), 0, 0.03, 0, 30, 0.04f * x.sz(), x.col((float) Ctx.rnd())).wander(0.005f).add(false);
                }));
        Catalog.def("move_contrails", "Contrails", Cat.MOVEMENT).desc("Long vapour trails while flying or gliding").rarity(Rarity.RARE).zone("motion").uses(T).colors(0xFFFFFFFF, 0xFFBFE8FF)
                .variants(FIRE, KRIVETKA, RAINBOW).parts("Trails").cost(30).move()
                .fx(F.draw(x -> {
                    if (!(x.f.glide || x.f.fly || x.f.gui)) return;
                    List<Vec3d> p = pts(x, 30);
                    for (int s = -1; s <= 1; s += 2) for (int i = 0; i + 1 < p.size(); i++) {
                        float k = i / (float) (p.size() - 1);
                        Vec3d o = x.f.dir(s * 0.85 * x.sz(), 1.2, -0.1);
                        x.c.line(x.add(), p.get(i).add(o), p.get(i + 1).add(o), 0.03f * x.sz() * (1 - k * 0.5f), x.col(k, 0.7f * (1 - k)), x.col(k, 0.7f * (1 - k)));
                    }
                }));
        Catalog.def("move_afterimage", "Afterimage", Cat.MOVEMENT).desc("Glowing after-images of your body follow you").rarity(Rarity.EPIC).zone("trail").uses(T).colors(0xFF39E1FF, 0xFFB96CFF)
                .variants(FIRE, VOID, GOLD, KRIVETKA).parts("Images").cost(50).move()
                .fx(F.draw(x -> {
                    List<Vec3d> p = pts(x, 16);
                    if (!moving(x)) return;
                    for (int i = 5; i < p.size(); i += 5) {
                        float k = i / 16f;
                        if (p.get(i).squaredDistanceTo(x.f.pos) < 0.04) continue;
                        Vec3d base = p.get(i);
                        int c = x.col(k, 0.35f * (1 - k));
                        Vec3d X = x.f.r, Y = x.f.u, Z = x.f.f;
                        x.c.box("white", true, base.add(Y.multiply(1.125)), X.multiply(0.25), Y.multiply(0.375), Z.multiply(0.125), c);
                        x.c.box("white", true, base.add(Y.multiply(1.75)), X.multiply(0.25), Y.multiply(0.25), Z.multiply(0.25), c);
                        x.c.box("white", true, base.add(Y.multiply(0.375)), X.multiply(0.25), Y.multiply(0.375), Z.multiply(0.125), c);
                    }
                }));
        Catalog.def("move_ripples", "Ripples", Cat.MOVEMENT).desc("Water-like ripples spread from your steps").zone("ground").uses(T).colors(0xFF7FD8FF, 0xFFFFFFFF)
                .variants(FIRE, GOLD, KRIVETKA).parts("Ripples").cost(10).move()
                .fx(F.tick(x -> {
                    if (!moving(x) || !x.f.ground) return;
                    x.s.timer += 1;
                    if (x.s.timer < 8 / Math.max(0.2, x.p.rate)) return;
                    x.s.timer = 0;
                    ringPulse(x, x.f.pos.add(0, 0.02, 0).add(x.off()), 0.1, 0.9 * x.sz(), 1.0, x.col((float) Ctx.rnd()), "ring_glow");
                }));
        Catalog.def("move_wind", "Falling Wind", Cat.MOVEMENT).desc("Wind rushes past you while falling").zone("motion").uses(T).colors(0xFFFFFFFF, 0xFFBFE8FF)
                .variants(FIRE, VOID).parts("Wind").cost(15).move()
                .fx(F.tick(x -> {
                    if (!(x.f.vy < -0.4 || x.f.gui)) return;
                    for (int i = x.count(1.5); i > 0; i--) x.emit("beam", x.around(0.5, Ctx.rnd(-0.2, 1.6)), 0, 0.5, 0, 5, 0.01f, x.col((float) Ctx.rnd(), 0.7f)).streak(2.5f).noShrink().phys(0, 1f);
                }));

        // ================================================================== JUMP & LANDING
        Catalog.def("jump_ring", "Jump Ring", Cat.JUMP).desc("A ring of light where you jump and land").zone("ground").uses(T).colors(0xFF39E1FF, 0xFFFFFFFF)
                .variants(FIRE, ROSE, GOLD, KRIVETKA).parts("Jump", "Landing").cost(5).jump()
                .fx(F.ev((x, e, at) -> {
                    if (e == Ev.JUMP && x.part(0)) ringPulse(x, at, 0.1, 0.9 * x.sz(), 0.6, x.col(0), "ring_glow");
                    if (e == Ev.LAND && x.part(1)) ringPulse(x, at, 0.2, 1.3 * x.sz(), 0.7, x.col(1), "ring_glow");
                }));
        Catalog.def("jump_shockwave", "Landing Shockwave", Cat.JUMP).desc("Heavy landings send out a shockwave").rarity(Rarity.RARE).zone("ground").uses(T).colors(0xFFFFFFFF, 0xFF39E1FF)
                .variants(FIRE, VOID, KRIVETKA).parts("Wave", "Debris").cost(15).jump()
                .fx(F.ev((x, e, at) -> {
                    if (e != Ev.LAND) return;
                    ringPulse(x, at, 0.2, 2.2 * x.sz(), 0.55, x.col(0), "ring_glow");
                    ringPulse(x, at, 0.1, 1.4 * x.sz(), 0.4, x.col(1), "bloom");
                    if (x.part(1)) for (int i = 0; i < (x.lite ? 6 : 16); i++) {
                        double a = i / 16.0 * 6.28;
                        x.emit("smoke", at.add(0, 0.05, 0), Math.cos(a) * 0.15, 0.02, Math.sin(a) * 0.15, 18, 0.12f, x.col(1, 0.6f)).grow().add(false).phys(0, 0.85f);
                    }
                }));
        Catalog.def("jump_sparks", "Jump Sparks", Cat.JUMP).desc("Sparks fly from your feet on every jump").zone("ground").uses(T).colors(0xFFFFE05A, 0xFFFF7A3D)
                .variants(ICE, TOXIC, VOID).parts("Sparks").cost(10).jump()
                .fx(F.ev((x, e, at) -> { if (e == Ev.JUMP) x.burst(at, 14, "spark", 0.18, 0.07f, 12, 0.02f); else x.burst(at, 8, "spark", 0.12, 0.06f, 10, 0.02f); }));
        Catalog.def("jump_hearts", "Heart Hop", Cat.JUMP).desc("Hearts burst out when you jump").zone("ground").uses(T).colors(0xFFFF5F8F, 0xFFFFB3C9).glow(false)
                .variants(GOLD, RAINBOW).parts("Hearts").cost(10).jump()
                .fx(F.ev((x, e, at) -> { if (e == Ev.JUMP) x.burst(at.add(0, 0.3, 0), 8, "heart", 0.1, 0.07f, 25, 0.004f); }));
        Catalog.def("jump_starburst", "Star Landing", Cat.JUMP).desc("Stars explode where you land").zone("ground").uses(T).colors(0xFFFFF4C2, 0xFFFFB347)
                .variants(ICE, ROSE, RAINBOW, KRIVETKA).parts("Stars", "Flash").cost(10).jump()
                .fx(F.ev((x, e, at) -> {
                    if (e != Ev.LAND) return;
                    x.burst(at.add(0, 0.1, 0), 12, "star", 0.16, 0.08f, 22, 0.01f);
                    if (x.part(1)) { int c = x.col(0); x.c.pulse(0.3, (cv, k, a) -> cv.sprite("bloom", true, at.add(0, 0.2, 0), 0.8f * (1 + k), 0, ColorUtil.mulAlpha(c, 1 - k))); }
                }));
        Catalog.def("jump_cloud", "Cloud Jump", Cat.JUMP).desc("A puff of cloud under your feet, like a double jump").zone("ground").uses(T).colors(0xFFFFFFFF, 0xFFDDEBFF).glow(false)
                .variants(ROSE, GOLD, VOID).parts("Cloud").cost(10).jump()
                .fx(F.ev((x, e, at) -> {
                    if (e != Ev.JUMP) return;
                    for (int i = 0; i < (x.lite ? 4 : 10); i++) {
                        double a = i / 10.0 * 6.28;
                        x.emit("cloud", at.add(Math.cos(a) * 0.15, 0.05, Math.sin(a) * 0.15), Math.cos(a) * 0.04, -0.005, Math.sin(a) * 0.04, 20, 0.18f * x.sz(), x.col((float) Ctx.rnd(), 0.9f)).add(false).phys(0, 0.88f);
                    }
                }));
        Catalog.def("jump_runes", "Rune Landing", Cat.JUMP).desc("A magic circle flashes where you land").rarity(Rarity.EPIC).zone("ground").uses(T).colors(0xFFB96CFF, 0xFF39E1FF)
                .variants(FIRE, GOLD, TOXIC, KRIVETKA).parts("Circle").cost(5).jump()
                .fx(F.ev((x, e, at) -> {
                    if (e != Ev.LAND) return;
                    int c = x.col(0);
                    Vec3d u = x.f.r, v = x.f.f;
                    float sz = x.sz();
                    x.c.pulse(0.9, (cv, k, a) -> cv.disc("magic_circle", true, at.add(0, 0.03, 0), u, v, (float) (1.1 * sz * (0.6 + 0.4 * ease(Math.min(1, k * 3)))), a * 2, ColorUtil.mulAlpha(c, 1 - k * k)));
                }));
        Catalog.def("jump_splash", "Shrimp Splash", Cat.JUMP).desc("KRIVETKA exclusive: a water splash with a jumping shrimp on landing").krivetka().zone("ground").uses(T).colors(0xFF7FD8FF, 0xFFFF8A5B).glow(false)
                .variants(GOLD, VOID).parts("Splash", "Shrimp").cost(15).jump()
                .fx(F.ev((x, e, at) -> {
                    if (e != Ev.LAND) return;
                    ringPulse(x, at, 0.1, 1.0 * x.sz(), 0.6, x.col(0), "ring_glow");
                    for (int i = 0; i < (x.lite ? 6 : 16); i++) {
                        double a = Ctx.rnd() * 6.28, sp = 0.06 + Ctx.rnd() * 0.08;
                        x.emit("orb", at.add(0, 0.1, 0), Math.cos(a) * sp, 0.2 + Ctx.rnd() * 0.1, Math.sin(a) * sp, 22, 0.04f, x.col(0)).phys(0.03f, 0.98f).add(false);
                    }
                    if (x.part(1)) x.emit("shrimp", at.add(0, 0.2, 0), 0, 0.28, 0, 22, 0.13f * x.sz(), x.c2()).phys(0.03f, 0.98f).spin(0.25f).add(false).noShrink();
                })).tags("shrimp", "krivetka", "water");

        // ================================================================== SPAWN & DESPAWN
        Catalog.def("spawn_portal", "Portal Swirl", Cat.SPAWN).desc("A swirling portal when you (or others) appear and vanish").rarity(Rarity.RARE).zone("spawn").uses(T).colors(0xFFB96CFF, 0xFFFF7AB6)
                .variants(TOXIC, FIRE, OCEAN, KRIVETKA).parts("Swirl", "Ring").cost(20).spawnFx()
                .fx(F.ev((x, e, at) -> {
                    boolean in = e == Ev.SPAWN;
                    for (int i = 0; i < (x.lite ? 10 : 30); i++) {
                        double a = i / 30.0 * 6.28 * 3, h = i / 30.0 * 2;
                        Vec3d p = at.add(Math.cos(a) * 0.6, h, Math.sin(a) * 0.6);
                        Vec3d v = new Vec3d(-Math.sin(a) * 0.06, 0.02, Math.cos(a) * 0.06).add(in ? at.add(0, h, 0).subtract(p).multiply(0.05) : p.subtract(at.add(0, h, 0)).multiply(0.05));
                        x.emit("twinkle", p, v, 22, 0.06f, x.col(i / 30f)).phys(0, 0.95f);
                    }
                    if (x.part(1)) ringPulse(x, at.add(0, 0.03, 0), in ? 1.2 : 0.1, in ? 0.1 : 1.2, 0.8, x.col(0), "ring_glow");
                }));
        Catalog.def("spawn_pillar", "Light Pillar", Cat.SPAWN).desc("A pillar of light marks the spot").rarity(Rarity.EPIC).zone("spawn").uses(T).colors(0xFFFFFFFF, 0xFFFFE6A0)
                .variants(ICE, VOID, FIRE, KRIVETKA).parts("Pillar", "Ring").cost(10).spawnFx()
                .fx(F.ev((x, e, at) -> {
                    int c = x.col(0); float sz = x.sz();
                    x.c.pulse(1.2, (cv, k, a) -> {
                        float al = (float) Math.sin(k * Math.PI);
                        cv.beamV("pillar", true, at, at.add(0, 6 * sz, 0), 0.5f * sz * (1 - k * 0.5f), ColorUtil.mulAlpha(c, al), ColorUtil.mulAlpha(c, 0));
                        cv.beamV("pillar", true, at, at.add(0, 4 * sz, 0), 0.15f * sz, ColorUtil.mulAlpha(0xFFFFFFFF, al), 0);
                    });
                    if (x.part(1)) ringPulse(x, at.add(0, 0.03, 0), 0.2, 1.5, 0.9, x.col(1), "ring_glow");
                }));
        Catalog.def("spawn_smoke", "Smoke Puff", Cat.SPAWN).desc("Poof! A cloud of smoke").zone("spawn").uses(T).colors(0xFFDDDDE6, 0xFF8A8A9A).glow(false)
                .variants(new Variant("Pink", 0xFFFFD1E8, 0xFFFF7AB6), TOXIC, VOID).parts("Smoke").cost(15).spawnFx()
                .fx(F.ev((x, e, at) -> {
                    for (int i = 0; i < (x.lite ? 8 : 22); i++) {
                        Vec3d d = new Vec3d(Ctx.gauss(), Math.abs(Ctx.gauss()), Ctx.gauss()).normalize();
                        x.emit("smoke", at.add(0, 0.9, 0).add(d.multiply(0.3)), d.multiply(0.06), 30, 0.3f * x.sz(), x.col((float) Ctx.rnd(), 0.85f)).grow().add(false).phys(-0.001f, 0.9f);
                    }
                }));
        Catalog.def("spawn_starburst", "Starburst", Cat.SPAWN).desc("A flash and a shower of stars").zone("spawn").uses(T).colors(0xFFFFF4C2, 0xFFFFB347)
                .variants(ICE, ROSE, RAINBOW, KRIVETKA).parts("Stars", "Flash").cost(15).spawnFx()
                .fx(F.ev((x, e, at) -> {
                    x.burst(at.add(0, 1, 0), 20, "star", 0.2, 0.08f, 25, 0.01f);
                    if (x.part(1)) { int c = x.col(0); x.c.pulse(0.35, (cv, k, a) -> cv.sprite("bloom", true, at.add(0, 1, 0), 1.6f * (0.5f + k), 0, ColorUtil.mulAlpha(c, 1 - k))); }
                }));
        Catalog.def("spawn_pixels", "Pixel Dissolve", Cat.SPAWN).desc("You assemble from (and dissolve into) pixels").rarity(Rarity.RARE).zone("spawn").uses(T).colors(0xFF39E1FF, 0xFFFF2EC8).glow(false)
                .variants(RAINBOW, GOLD, TOXIC).parts("Pixels").cost(30).spawnFx()
                .fx(F.ev((x, e, at) -> {
                    boolean in = e == Ev.SPAWN;
                    for (int i = 0; i < (x.lite ? 15 : 45); i++) {
                        Vec3d p = at.add(Ctx.rnd(-0.3, 0.3), Ctx.rnd(0, 1.9), Ctx.rnd(-0.3, 0.3));
                        x.emit("pixel", p, Ctx.gauss() * 0.01, in ? -0.02 : 0.04, Ctx.gauss() * 0.01, 25 + Ctx.RND.nextInt(15), 0.035f * x.sz(), x.col((float) Ctx.rnd())).add(false).noShrink();
                    }
                }));
        Catalog.def("spawn_bubbles", "Bubble Pop", Cat.SPAWN).desc("A burst of bubbles").zone("spawn").uses(T).colors(0xFFBFF6FF, 0xFFFFC6F5).glow(false)
                .variants(OCEAN, KRIVETKA).parts("Bubbles").cost(15).spawnFx()
                .fx(F.ev((x, e, at) -> x.burst(at.add(0, 0.9, 0), 18, "bubble", 0.12, 0.07f, 30, -0.002f)));
        Catalog.def("spawn_lightning", "Lightning Strike", Cat.SPAWN).desc("A lightning bolt strikes from the sky").rarity(Rarity.EPIC).zone("spawn").uses(T).colors(0xFFB6F0FF, 0xFFFFFFFF)
                .variants(FIRE, VOID, KRIVETKA).parts("Bolt", "Flash").cost(10).spawnFx()
                .fx(F.ev((x, e, at) -> {
                    int c = x.col(0); long seed = (long) (Ctx.rnd() * 1e6);
                    boolean flash = x.part(1);
                    x.c.pulse(0.5, (cv, k, a) -> {
                        int cc = ColorUtil.mulAlpha(c, 1 - k);
                        cv.bolt(true, at.add(0, 8, 0), at, 10, 0.5, 0.05f, cc, seed + (long) (k * 4));
                        if (flash) cv.sprite("bloom", true, at.add(0, 0.5, 0), 2.5f, 0, ColorUtil.mulAlpha(c, (1 - k) * 0.6f));
                    });
                }));
        Catalog.def("spawn_shrimprain", "Shrimp Rain", Cat.SPAWN).desc("KRIVETKA exclusive: shrimps rain down when you appear").krivetka().zone("spawn").uses(T).colors(0xFFFF8A5B, 0xFFFF3A3A).glow(false)
                .variants(GOLD, OCEAN).parts("Shrimps", "Splash").cost(20).spawnFx()
                .fx(F.ev((x, e, at) -> {
                    for (int i = 0; i < (x.lite ? 6 : 16); i++)
                        x.emit("shrimp", at.add(Ctx.rnd(-1, 1), 2.5 + Ctx.rnd() * 1.5, Ctx.rnd(-1, 1)), 0, -0.05, 0, 35, 0.12f * x.sz(), x.col((float) Ctx.rnd())).phys(0.01f, 0.98f).spin((float) Ctx.gauss() * 0.3f).add(false).noShrink();
                    if (x.part(1)) ringPulse(x, at.add(0, 0.03, 0), 0.2, 1.4, 0.9, x.col(0), "ring_glow");
                })).tags("shrimp", "krivetka");

        // ================================================================== HIT EFFECTS
        Catalog.def("hit_slash", "Slash", Cat.HIT).desc("Crossed blade slashes on every hit").rarity(Rarity.RARE).zone("hit").uses(T).colors(0xFFFFFFFF, 0xFF39E1FF)
                .variants(FIRE, VOID, TOXIC, KRIVETKA).parts("Slashes").cost(5).hit()
                .fx(F.ev((x, e, at) -> {
                    if (e != Ev.HIT) return;
                    int c = x.col(0); float sz = x.sz(); double ang = Ctx.rnd() * Math.PI;
                    x.c.pulse(0.3, (cv, k, a) -> {
                        for (int i = 0; i < 2; i++) {
                            double an = ang + i * 1.6;
                            Vec3d A = cv.camRight().multiply(Math.cos(an)).add(cv.camUp().multiply(Math.sin(an))).multiply(0.7 * sz * (0.6 + 0.4 * ease(k)));
                            Vec3d Bv = A.crossProduct(cv.view(at)).normalize().multiply(0.12 * sz);
                            int cc = ColorUtil.mulAlpha(c, 1 - k);
                            cv.quad("slash", true, at.subtract(A).subtract(Bv), at.add(A).subtract(Bv), at.add(A).add(Bv), at.subtract(A).add(Bv), cc);
                        }
                    });
                }));
        Catalog.def("hit_starburst", "Star Hit", Cat.HIT).desc("Stars burst from whatever you hit").zone("hit").uses(T).colors(0xFFFFF4C2, 0xFFFFB347)
                .variants(ICE, ROSE, RAINBOW).parts("Stars").cost(10).hit()
                .fx(F.ev((x, e, at) -> { if (e == Ev.HIT) x.burst(at, 10, "star", 0.15, 0.07f, 16, 0.01f); }));
        Catalog.def("hit_sparkring", "Spark Ring", Cat.HIT).desc("A ring of sparks expands on impact").zone("hit").uses(T).colors(0xFFFFE05A, 0xFFFF7A3D)
                .variants(ICE, TOXIC, VOID, KRIVETKA).parts("Ring", "Sparks").cost(10).hit()
                .fx(F.ev((x, e, at) -> {
                    if (e != Ev.HIT) return;
                    viewRingPulse(x, at, 0.1, 0.8 * x.sz(), 0.35, x.col(0));
                    if (x.part(1)) x.burst(at, 10, "spark", 0.2, 0.06f, 8, 0.0f);
                }));
        Catalog.def("hit_shockwave", "Impact Wave", Cat.HIT).desc("A shockwave sphere on every hit").rarity(Rarity.RARE).zone("hit").uses(T).colors(0xFFFFFFFF, 0xFF7AE0FF)
                .variants(FIRE, VOID, KRIVETKA).parts("Wave").cost(5).hit()
                .fx(F.ev((x, e, at) -> { if (e == Ev.HIT) { viewRingPulse(x, at, 0.2, 1.5 * x.sz(), 0.4, x.col(0)); int c = x.col(1); x.c.pulse(0.25, (cv, k, a) -> cv.sprite("bloom", true, at, 0.9f * (0.5f + k), 0, ColorUtil.mulAlpha(c, 1 - k))); } }));
        Catalog.def("hit_hearts", "Love Hit", Cat.HIT).desc("Hit with love - hearts pop out").zone("hit").uses(T).colors(0xFFFF5F8F, 0xFFFFB3C9).glow(false)
                .variants(GOLD, VOID).parts("Hearts").cost(10).hit()
                .fx(F.ev((x, e, at) -> { if (e == Ev.HIT) x.burst(at, 7, "heart", 0.12, 0.08f, 22, 0.005f); }));
        Catalog.def("hit_lightning", "Crit Lightning", Cat.HIT).desc("A bolt of lightning strikes your target").rarity(Rarity.EPIC).zone("hit").uses(T).colors(0xFFB6F0FF, 0xFFFFFFFF)
                .variants(FIRE, VOID, KRIVETKA).parts("Bolt").cost(10).hit()
                .fx(F.ev((x, e, at) -> {
                    if (e != Ev.HIT) return;
                    int c = x.col(0); long seed = (long) (Ctx.rnd() * 1e6);
                    x.c.pulse(0.35, (cv, k, a) -> { cv.bolt(true, at.add(0, 3, 0), at, 7, 0.25, 0.03f, ColorUtil.mulAlpha(c, 1 - k), seed + (long) (k * 3)); cv.sprite("bloom", true, at, 0.8f, 0, ColorUtil.mulAlpha(c, (1 - k) * 0.6f)); });
                }));
        Catalog.def("hit_crystal", "Crystal Shatter", Cat.HIT).desc("Crystal shards shatter off the target").rarity(Rarity.RARE).zone("hit").uses(T).colors(0xFFB8F4FF, 0xFF7A8CFF)
                .variants(ROSE, TOXIC, GOLD).parts("Shards").cost(10).hit()
                .fx(F.ev((x, e, at) -> { if (e == Ev.HIT) x.burst(at, 10, "shard", 0.18, 0.09f, 18, 0.02f); }));
        Catalog.def("hit_pixel", "Pixel Pop", Cat.HIT).desc("Retro pixel explosion").zone("hit").uses(T).colors(0xFF39E1FF, 0xFFFF2EC8).glow(false)
                .variants(RAINBOW, GOLD).parts("Pixels").cost(10).hit()
                .fx(F.ev((x, e, at) -> { if (e == Ev.HIT) x.burst(at, 14, "pixel", 0.16, 0.035f, 20, 0.02f); }));
        Catalog.def("hit_shrimp", "Shrimp Burst", Cat.HIT).desc("KRIVETKA exclusive: shrimps and orange sparks burst from the target").krivetka().zone("hit").uses(T).colors(0xFFFF8A5B, 0xFFFFD23F)
                .variants(GOLD, OCEAN).parts("Shrimps", "Sparks").cost(15).hit()
                .fx(F.ev((x, e, at) -> {
                    if (e != Ev.HIT) return;
                    for (int i = 0; i < (x.lite ? 2 : 5); i++) x.emit("shrimp", at, Ctx.gauss() * 0.08, 0.12 + Ctx.rnd() * 0.08, Ctx.gauss() * 0.08, 22, 0.1f * x.sz(), x.c1()).phys(0.02f, 0.95f).spin((float) Ctx.gauss() * 0.3f).add(false).noShrink();
                    if (x.part(1)) x.burst(at, 10, "spark", 0.18, 0.06f, 9, 0f);
                })).tags("shrimp", "krivetka");

        // ================================================================== WEAPON & ITEM
        Catalog.def("hand_glow", "Hand Glow", Cat.HAND).desc("Your hand and held item glow softly").zone("hand").uses(T).colors(0xFF39E1FF, 0xFFB96CFF)
                .variants(FIRE, TOXIC, GOLD, KRIVETKA).parts("Hand", "Item").cost(5).focus(1.0f, 1.6f)
                .fx(F.draw(x -> {
                    Vec3d h = x.f.hand().add(x.off());
                    float pulse = (float) (0.8 + 0.2 * Math.sin(x.t() * 4));
                    if (x.part(0)) x.glow(h, 0.22f * x.sz() * pulse, x.col(0, 0.6f * x.in()));
                    if (x.part(1) && x.f.item) x.c.line(true, h, x.f.itemTip().add(x.off()), 0.05f * x.sz(), x.col(0, 0.5f * x.in()), x.col(1, 0.2f * x.in()));
                }));
        Catalog.def("hand_swing", "Swing Arc", Cat.HAND).desc("A glowing arc follows your weapon swings").rarity(Rarity.RARE).zone("hand").uses(T).colors(0xFFFFFFFF, 0xFF39E1FF)
                .variants(FIRE, VOID, GOLD, KRIVETKA).parts("Arc").cost(10).hit().focus(1.1f, 1.3f)
                .fx(F.draw(x -> {
                    float sw = x.f.swing;
                    if (sw <= 0) return;
                    int n = x.segs(12);
                    Vec3d prev = null;
                    for (int i = 0; i <= n; i++) {
                        double k = i / (double) n * sw;
                        double a = -1.2 + k * 2.6;
                        Vec3d p = x.at(0.35 - k * 0.7, 1.35 + Math.cos(a) * 0.5, 0.35 + Math.sin(a + 1.2) * 0.5);
                        if (prev != null) x.c.line(true, prev, p, 0.07f * x.sz() * (float) (i / (double) n), x.col((float) k, (1 - sw) * 0.9f), x.col((float) k, (1 - sw) * 0.9f));
                        prev = p;
                    }
                }));
        Catalog.def("hand_enchant", "Enchant Sparkle", Cat.HAND).desc("Enchantment glints swirl around your item").zone("hand").uses(T).colors(0xFFB96CFF, 0xFFFF7AB6)
                .variants(ICE, GOLD, TOXIC).parts("Glints").cost(10).focus(1.0f, 1.6f)
                .fx(F.tick(x -> { if (!x.f.item) return; for (int i = x.count(0.8); i > 0; i--) { Vec3d h = x.f.hand(), t = x.f.itemTip(); Vec3d p = h.add(t.subtract(h).multiply(Ctx.rnd())).add(Ctx.gauss() * 0.05, Ctx.gauss() * 0.05, Ctx.gauss() * 0.05).add(x.off()); x.emit("twinkle", p, 0, 0.01, 0, 12, 0.05f * x.sz(), x.col((float) Ctx.rnd())).twinkle(); } }));
        Catalog.def("hand_runes", "Hand Runes", Cat.HAND).desc("Runes circle your hand").rarity(Rarity.RARE).zone("hand").uses(T | P_ROT).colors(0xFF7AFFD0, 0xFF39A1FF)
                .variants(FIRE, VOID, GOLD, KRIVETKA).parts("Runes").cost(5).focus(1.0f, 1.6f)
                .fx(F.draw(x -> {
                    Vec3d h = x.f.hand().add(x.off());
                    for (int i = 0; i < 3; i++) {
                        double a = x.p.angle(x.t(), 2.5) + i * 2.09;
                        Vec3d p = h.add(x.f.f.multiply(Math.cos(a) * 0.22 * x.sz())).add(x.f.u.multiply(Math.sin(a) * 0.22 * x.sz()));
                        x.c.atlas("runes", true, p, 0.05f * x.sz(), 0, x.col(i / 3f), i * 2 + 1, 4, 2);
                    }
                }));
        Catalog.def("hand_flame", "Flame Blade", Cat.HAND).desc("Your held item burns with fire").rarity(Rarity.EPIC).zone("hand").uses(T).colors(0xFFFFE05A, 0xFFFF3A12)
                .variants(ICE, VOID, TOXIC, KRIVETKA).parts("Flames").cost(15).focus(1.0f, 1.6f)
                .fx(F.tick(x -> { if (!x.f.item) return; for (int i = x.count(1.4); i > 0; i--) { Vec3d h = x.f.hand(), t = x.f.itemTip(); x.emit("flame", h.add(t.subtract(h).multiply(0.2 + Ctx.rnd() * 0.8)).add(x.off()), 0, 0.03, 0, 9, 0.07f * x.sz(), x.col((float) Ctx.rnd())).phys(-0.002f, 0.9f); } })).tags("fire");
        Catalog.def("hand_frost", "Frost Blade", Cat.HAND).desc("Your held item is coated in frost").rarity(Rarity.EPIC).zone("hand").uses(T).colors(0xFFFFFFFF, 0xFF7FD8FF)
                .variants(ROSE, VOID, TOXIC).parts("Frost", "Glow").cost(15).focus(1.0f, 1.6f)
                .fx(F.of(x -> { if (x.part(1) && x.f.item) x.c.line(true, x.f.hand().add(x.off()), x.f.itemTip().add(x.off()), 0.06f * x.sz(), x.col(1, 0.4f), x.col(0, 0.3f)); },
                        x -> { if (!x.f.item || !x.part(0)) return; for (int i = x.count(0.8); i > 0; i--) { Vec3d h = x.f.hand(), t = x.f.itemTip(); x.emit("snow", h.add(t.subtract(h).multiply(Ctx.rnd())).add(x.off()), 0, -0.01, 0, 20, 0.04f * x.sz(), x.col((float) Ctx.rnd())).spin(0.1f).add(false); } }))
                .tags("ice");
        Catalog.def("hand_lightning", "Storm Hand", Cat.HAND).desc("Lightning crackles along your weapon").rarity(Rarity.EPIC).zone("hand").uses(T).colors(0xFFB6F0FF, 0xFF5A8CFF)
                .variants(FIRE, TOXIC, KRIVETKA).parts("Arcs").cost(10).focus(1.0f, 1.6f)
                .fx(F.draw(x -> { Vec3d h = x.f.hand().add(x.off()), t = (x.f.item ? x.f.itemTip() : x.f.hand().add(x.f.f.multiply(0.3))).add(x.off()); long seed = (long) (x.time * 16); for (int i = 0; i < 2; i++) x.c.bolt(true, h, t, 4, 0.06, 0.01f * x.sz(), x.col(i), seed + i * 13); }));
        Catalog.def("hand_void", "Void Grip", Cat.HAND).desc("Dark orbs of void energy orbit your hand").rarity(Rarity.RARE).zone("hand").uses(T | P_ROT).colors(0xFF2A0050, 0xFFB070FF)
                .variants(SHADOW, FIRE, OCEAN).parts("Orbs", "Particles").cost(10).focus(1.0f, 1.6f)
                .fx(F.of(x -> {
                    Vec3d h = x.f.hand().add(x.off());
                    for (int i = 0; i < 3; i++) {
                        double a = x.p.angle(x.t(), 3) + i * 2.09;
                        Vec3d p = h.add(x.f.r.multiply(Math.cos(a) * 0.18)).add(x.f.f.multiply(Math.sin(a) * 0.18)).add(0, Math.sin(a * 2) * 0.05, 0);
                        x.c.sprite("orb", false, p, 0.045f * x.sz(), 0, x.col(0)); x.glow(p, 0.1f, x.col(1, 0.5f));
                    }
                }, x -> { if (x.part(1)) for (int i = x.count(0.4); i > 0; i--) x.emit("orb", x.f.hand().add(x.off()), Ctx.gauss() * 0.01, 0.01, Ctx.gauss() * 0.01, 14, 0.03f, x.col(1)); }));
    }
}
