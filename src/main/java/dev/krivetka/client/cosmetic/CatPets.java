package dev.krivetka.client.cosmetic;

import static dev.krivetka.client.cosmetic.CosParams.*;
import static dev.krivetka.client.cosmetic.CosmeticDef.*;

import dev.krivetka.client.cosmetic.CosmeticDef.Cat;
import dev.krivetka.client.cosmetic.CosmeticDef.Rarity;
import dev.krivetka.client.util.ColorUtil;
import java.util.function.Consumer;
import net.minecraft.util.math.Vec3d;

/** Animated companions (pets that follow you) and the KRIVETKA exclusive showcase effects. */
final class CatPets {
    private CatPets() {}

    static final int PET = P_BASE | P_DIST | P_ROT;

    /** Pet pose: smoothed position in the world, fixed beside the shoulder in previews. */
    record Pose(Vec3d o, Vec3d fwd, Vec3d up, Vec3d side, double bob) {}

    static Pose pose(Ctx x, double height) {
        double bob = Math.sin(x.t() * 2.2) * 0.08;
        double d = x.dist();
        Vec3d target = x.at(0.75 * d, height + bob, -0.35 * d);
        Ctx.State s = x.s;
        if (x.f.gui || s.pos == null || s.pos.squaredDistanceTo(target) > 64) {
            s.pos = target;
        } else {
            double dt = s.lastT < 0 ? 0 : Math.min(0.1, Math.max(0, x.time - s.lastT));
            double k = 1 - Math.exp(-dt * 4.5);
            s.pos = s.pos.add(target.subtract(s.pos).multiply(k));
        }
        s.lastT = x.time;
        Vec3d fwd = new Vec3d(x.f.f.x, 0, x.f.f.z);
        if (fwd.lengthSquared() < 1e-6) fwd = new Vec3d(0, 0, -1);
        fwd = fwd.normalize();
        if (!x.p.rotation.equals("Off")) {
            double sway = x.p.rotation.equals("Swing") ? Math.sin(x.t() * 1.3) * 0.6 : 0.25 * Math.sin(x.t() * 0.7);
            fwd = F.rot(fwd, Canvas.UP, sway);
        }
        Vec3d side = fwd.crossProduct(Canvas.UP).normalize().negate();
        return new Pose(s.pos, fwd, Canvas.UP, side, bob);
    }

    static Fx pet(double height, Consumer2 body) {
        return F.draw(x -> { Pose p = pose(x, height); body.draw(x, p); });
    }
    interface Consumer2 { void draw(Ctx x, Pose p); }

    static int solid(Ctx x, int c) { return ColorUtil.withAlpha(c, Math.round(255 * x.p.opacity)); }

    static void octa(Ctx x, Vec3d c, double r, double h, double ang, int col1, int col2) {
        Vec3d top = c.add(0, h, 0), bot = c.add(0, -h, 0);
        Vec3d[] eq = new Vec3d[4];
        for (int i = 0; i < 4; i++) { double a = ang + i * Math.PI / 2; eq[i] = c.add(Math.cos(a) * r, 0, Math.sin(a) * r); }
        for (int i = 0; i < 4; i++) {
            Vec3d a = eq[i], b = eq[(i + 1) % 4];
            for (int e = 0; e < 2; e++) {
                Vec3d tip = e == 0 ? top : bot;
                Vec3d n = a.subtract(tip).crossProduct(b.subtract(tip)).normalize();
                if (n.dotProduct(a.add(b).multiply(0.5).subtract(c)) < 0) n = n.negate();
                Vec3d mid = a.add(b).add(tip).multiply(1 / 3.0);
                if (!x.c.facing(mid, n)) continue;
                int cc = Canvas.shade(e == 0 ? col1 : col2, n);
                x.c.tri("white", false, a, b, tip, cc, cc, Canvas.shade(e == 0 ? ColorUtil.lerp(col1, 0xFFFFFFFF, 0.35f) : col2, n));
            }
        }
    }

    static void ball(Ctx x, Vec3d c, double r, int col, int segs) {
        // low-poly sphere made of latitude bands (camera-facing quads only)
        int la = Math.max(4, segs / 2), lo = segs;
        for (int i = 0; i < la; i++) {
            double t0 = Math.PI * i / la - Math.PI / 2, t1 = Math.PI * (i + 1) / la - Math.PI / 2;
            for (int j = 0; j < lo; j++) {
                double p0 = Math.PI * 2 * j / lo, p1 = Math.PI * 2 * (j + 1) / lo;
                Vec3d a = sph(c, r, t0, p0), b = sph(c, r, t0, p1), cc = sph(c, r, t1, p1), d = sph(c, r, t1, p0);
                Vec3d mid = a.add(b).add(cc).add(d).multiply(0.25);
                Vec3d n = mid.subtract(c).normalize();
                if (!x.c.facing(mid, n)) continue;
                int sc = Canvas.shade(col, n);
                x.c.quad("white", false, a, b, cc, d, sc);
            }
        }
    }
    static Vec3d sph(Vec3d c, double r, double th, double ph) { return c.add(Math.cos(th) * Math.cos(ph) * r, Math.sin(th) * r, Math.cos(th) * Math.sin(ph) * r); }

    static void sparkles(Ctx x, Vec3d at, double rate, String tex, float size) {
        int n = x.count(rate);
        for (int i = 0; i < n; i++) {
            x.emit(tex, at.add(Ctx.gauss() * 0.08, Ctx.gauss() * 0.08, Ctx.gauss() * 0.08), Ctx.gauss() * 0.004, -0.004, Ctx.gauss() * 0.004, 20 + Ctx.RND.nextInt(10),
                    size * x.sz(), x.col((float) Ctx.rnd())).twinkle();
        }
    }

    /** Tick helper: emits around the stored pet position. */
    static Fx petTick(double rate, String tex, float size) {
        return F.tick(x -> { if (x.s.pos != null) sparkles(x, x.s.pos, rate, tex, size); });
    }

    static void register() {
        // ================================================================== COMPANIONS
        Catalog.def("pet_shrimp", "Krevetych", Cat.PETS).desc("KRIVETKA exclusive: a little shrimp that swims after you").krivetka().slot("pet").uses(PET)
                .colors(0xFFFF8A5B, 0xFFE0203A).glow(false).variants(GOLD, OCEAN, VOID, NEON).parts("Shrimp", "Bubbles").focus(1.4f, 1.6f).cost(30)
                .fx(F.both(pet(1.5, (x, p) -> {
                    double sw = Math.sin(x.t() * 3) * 0.15;
                    Vec3d fwd = F.rot(p.fwd(), p.side(), sw * 0.3);
                    if (x.part(0)) CatWear.shrimp(x, p.o(), fwd, p.up(), p.side(), 0.9 * x.sz(), solid(x, x.p.c1), solid(x, x.p.c2), x.t(), x.add());
                }), F.tick(x -> {
                    if (x.part(1) && x.s.pos != null && x.count(0.25) > 0)
                        x.emit("bubble", x.s.pos.add(Ctx.gauss() * 0.1, 0, Ctx.gauss() * 0.1), 0, 0.012, 0, 30, 0.05f * x.sz(), 0xC0FFFFFF).wander(0.003f).add(false);
                }))).tags("shrimp", "pet", "krivetka");
        Catalog.def("pet_crystal", "Floating Crystal", Cat.PETS).desc("A spinning gem with a soft glow").rarity(Rarity.RARE).slot("pet").uses(PET)
                .colors(0xFF9FE8FF, 0xFF3A6BFF).variants(ROSE, TOXIC, VOID, GOLD, KRIVETKA).parts("Crystal", "Glow", "Sparkles").focus(1.4f, 1.6f).cost(14)
                .fx(F.both(pet(1.55, (x, p) -> {
                    double a = x.p.angle(x.t(), 1.4), s = x.sz();
                    if (x.part(0)) octa(x, p.o(), 0.12 * s, 0.2 * s, a, solid(x, x.p.c1), solid(x, x.p.c2));
                    if (x.part(1)) x.glow(p.o(), 0.55f * (float) s, x.col(0.3f, 0.4f * x.in()));
                }), petTick(0.3, "twinkle", 0.04f))).tags("gem");
        Catalog.def("pet_book", "Magic Book", Cat.PETS).desc("An open spellbook flipping its pages, runes floating above").rarity(Rarity.EPIC).slot("pet").uses(PET)
                .colors(0xFF8E4BFF, 0xFFFFD27A).variants(FIRE, TOXIC, OCEAN, KRIVETKA).parts("Book", "Runes").focus(1.4f, 1.6f).cost(24)
                .fx(pet(1.45, (x, p) -> {
                    double s = x.sz(), open = 0.55 + Math.sin(x.t() * 1.5) * 0.15;
                    Vec3d o = p.o(), f = p.fwd(), sd = p.side(), up = p.up();
                    int cover = solid(x, x.p.c1), page = solid(x, 0xFFF4EBD2);
                    if (x.part(0)) for (int k = -1; k <= 1; k += 2) {
                        double ang = k * open;
                        Vec3d dir = sd.multiply(Math.cos(ang) * k).add(up.multiply(Math.sin(Math.abs(ang)) * 0.6)).normalize();
                        Vec3d n = dir.crossProduct(f).normalize();
                        x.c.box(o.add(dir.multiply(0.12 * s)), dir.multiply(0.12 * s), n.multiply(0.012 * s), f.multiply(0.16 * s), cover);
                        x.c.box(o.add(dir.multiply(0.11 * s)).add(n.multiply(0.02 * s * (k > 0 ? 1 : 1))), dir.multiply(0.1 * s), n.multiply(0.01 * s), f.multiply(0.145 * s), page);
                    }
                    if (x.part(1)) for (int i = 0; i < 3; i++) {
                        double a = x.t() * 1.2 + i * 2.1;
                        Vec3d rp = o.add(0, 0.18 * s + Math.sin(a * 1.7) * 0.05, 0).add(f.multiply(Math.cos(a) * 0.12 * s)).add(sd.multiply(Math.sin(a) * 0.12 * s));
                        x.c.atlas("runes", true, rp, 0.08f * (float) s, 0, x.col(i / 3f, 0.85f), (i + (int) (x.t() * 0.5)) % 8, 4, 2);
                    }
                    x.glow(o.add(up.multiply(0.05)), 0.4f * (float) s, x.col(0.8f, 0.25f * x.in()));
                })).tags("magic");
        Catalog.def("pet_lantern", "Spirit Lantern", Cat.PETS).desc("A swinging lantern with a living flame").rarity(Rarity.RARE).slot("pet").uses(PET)
                .colors(0xFFFFC94F, 0xFFFF5A1F).variants(ICE, TOXIC, VOID, NEON).parts("Lantern", "Flame", "Embers").focus(1.4f, 1.6f).cost(16)
                .fx(F.both(pet(1.5, (x, p) -> {
                    double s = x.sz();
                    Vec3d o = p.o();
                    Vec3d sd = p.side(), f = p.fwd();
                    double sw = Math.sin(x.t() * 2) * 0.15;
                    Vec3d up = F.rot(Canvas.UP, f, sw);
                    int metal = solid(x, 0xFF3A3A44);
                    if (x.part(0)) {
                        x.c.box(o.add(up.multiply(0.13 * s)), sd.multiply(0.08 * s), up.multiply(0.015 * s), f.multiply(0.08 * s), metal);
                        x.c.box(o.add(up.multiply(-0.13 * s)), sd.multiply(0.085 * s), up.multiply(0.02 * s), f.multiply(0.085 * s), metal);
                        for (int i = 0; i < 4; i++) {
                            double a = i * Math.PI / 2 + Math.PI / 4;
                            Vec3d post = o.add(sd.multiply(Math.cos(a) * 0.1 * s)).add(f.multiply(Math.sin(a) * 0.1 * s));
                            x.c.box(post, sd.multiply(0.01 * s), up.multiply(0.12 * s), f.multiply(0.01 * s), metal);
                        }
                        x.c.line("beam", false, o.add(up.multiply(0.14 * s)), o.add(up.multiply(0.24 * s)), 0.012f, metal, metal);
                    }
                    if (x.part(1)) {
                        x.c.sprite("flame", true, o.add(up.multiply(0.01)), 0.15f * (float) s, (float) (Math.sin(x.t() * 9) * 0.1), x.col(0.2f));
                        x.glow(o, 0.7f * (float) s, x.col(0.5f, 0.45f * x.in()));
                    }
                }), F.tick(x -> { if (x.part(2) && x.s.pos != null && x.count(0.3) > 0) x.emit("ember", x.s.pos.add(0, 0.1, 0), Ctx.gauss() * 0.005, 0.02, Ctx.gauss() * 0.005, 25, 0.04f * x.sz(), x.col(0.7f)).phys(-0.0005f, 0.97f); }))).tags("fire");
        Catalog.def("pet_planet", "Mini Planet", Cat.PETS).desc("A tiny planet with its own ring and moon").rarity(Rarity.EPIC).slot("pet").uses(PET)
                .colors(0xFF5AB4FF, 0xFF3EDC7A).variants(FIRE, ROSE, VOID, GOLD, KRIVETKA).parts("Planet", "Ring", "Moon").focus(1.4f, 1.6f).cost(30)
                .fx(pet(1.6, (x, p) -> {
                    double s = x.sz(), a = x.p.angle(x.t(), 0.8);
                    Vec3d o = p.o();
                    if (x.part(0)) {
                        ball(x, o, 0.13 * s, solid(x, x.p.c1), x.lite ? 8 : 12);
                        // continents
                        for (int i = 0; i < 4; i++) {
                            double ph = a + i * 1.7, th = Math.sin(i * 2.3) * 0.6;
                            Vec3d pt = sph(o, 0.133 * s, th, ph);
                            Vec3d n = pt.subtract(o).normalize();
                            if (x.c.facing(pt, n)) x.c.box(pt, n.crossProduct(Canvas.UP).normalize().multiply(0.03 * s), n.multiply(0.004 * s), n.crossProduct(Canvas.UP).crossProduct(n).normalize().multiply(0.025 * s), solid(x, x.p.c2));
                        }
                        x.glow(o, 0.45f * (float) s, x.col(0.2f, 0.25f * x.in()));
                    }
                    Vec3d ru = F.rot(p.side(), p.fwd(), 0.4), rv = p.fwd();
                    if (x.part(1)) x.c.band("trail", true, o, ru, rv, 0.22 * s, 0.03 * s, x.segs(32), a, k -> x.col(k, 0.6f));
                    if (x.part(2)) x.c.sprite("orb", false, o.add(ru.multiply(Math.cos(a * 2) * 0.3 * s)).add(rv.multiply(Math.sin(a * 2) * 0.3 * s)), 0.05f * (float) s, 0, solid(x, 0xFFD8D8E0));
                })).tags("space");
        Catalog.def("pet_drone", "Hover Drone", Cat.PETS).desc("A quad-rotor drone with a scanning light").rarity(Rarity.RARE).slot("pet").uses(PET)
                .colors(0xFF2C2F38, 0xFF00E5FF).glow(true).variants(FIRE, TOXIC, ROSE, KRIVETKA).parts("Body", "Rotors", "Scanner").focus(1.4f, 1.6f).cost(22)
                .fx(pet(1.7, (x, p) -> {
                    double s = x.sz();
                    Vec3d o = p.o(), f = p.fwd(), sd = p.side(), up = p.up();
                    int body = solid(x, x.p.c1);
                    if (x.part(0)) {
                        x.c.box(o, sd.multiply(0.09 * s), up.multiply(0.035 * s), f.multiply(0.09 * s), body);
                        x.c.box(o.add(f.multiply(0.08 * s)), sd.multiply(0.03 * s), up.multiply(0.02 * s), f.multiply(0.015 * s), solid(x, x.p.c2));
                    }
                    for (int i = 0; i < 4; i++) {
                        double a = i * Math.PI / 2 + Math.PI / 4;
                        Vec3d arm = sd.multiply(Math.cos(a)).add(f.multiply(Math.sin(a)));
                        Vec3d hub = o.add(arm.multiply(0.17 * s)).add(up.multiply(0.03 * s));
                        if (x.part(0)) x.c.line("beam", false, o, hub, 0.02f * (float) s, body, body);
                        if (x.part(1)) x.c.disc("ring", false, hub.add(up.multiply(0.01)), sd, f, 0.09f * (float) s, x.time * 40 + i, ColorUtil.withAlpha(0xFFCCDDEE, 110));
                    }
                    if (x.part(2)) {
                        double sweep = Math.sin(x.t() * 1.5) * 0.6;
                        Vec3d dir = F.rot(f, up, sweep).multiply(0.9).add(0, -1, 0).normalize();
                        x.c.line("beam", true, o, o.add(dir.multiply(0.9 * s)), 0.15f * (float) s, x.col(0.8f, 0.45f * x.in()), x.col(0.8f, 0f));
                        x.glow(o.add(f.multiply(0.09 * s)), 0.2f * (float) s, x.col(0.8f, 0.7f));
                    }
                })).tags("tech", "cyber");
        Catalog.def("pet_fairy", "Pocket Fairy", Cat.PETS).desc("A glowing fairy that flutters around you and leaves sparkles").rarity(Rarity.EPIC).slot("pet").uses(PET)
                .colors(0xFFFFF4C2, 0xFFFF8BD8).variants(ICE, TOXIC, GOLD, VOID, KRIVETKA).parts("Fairy", "Wings", "Sparkles").focus(1.4f, 1.6f).cost(20)
                .fx(F.both(pet(1.6, (x, p) -> {
                    double s = x.sz();
                    Vec3d o = p.o().add(p.side().multiply(Math.sin(x.t() * 1.3) * 0.12)).add(0, Math.sin(x.t() * 3.1) * 0.05, 0);
                    x.s.vel = o;
                    if (x.part(0)) { x.c.sprite("orb", true, o, 0.09f * (float) s, 0, x.col(0)); x.glow(o, 0.4f * (float) s, x.col(0.5f, 0.5f * x.in())); }
                    if (x.part(1)) {
                        double flap = Math.sin(x.time * 22) * 0.7;
                        for (int k = -1; k <= 1; k += 2) {
                            Vec3d wd = F.rot(p.side().multiply(k), p.fwd(), flap * k).add(0, 0.4, 0).normalize();
                            Vec3d c = o.add(wd.multiply(0.08 * s)).subtract(p.fwd().multiply(0.02));
                            x.c.plane("butterfly", true, c, wd.multiply(0.08 * s), Canvas.UP.multiply(0.07 * s), x.col(0.6f, 0.75f));
                        }
                    }
                }), F.tick(x -> { if (x.part(2) && x.s.vel != null && x.s.vel != Vec3d.ZERO) sparkles(x, x.s.vel, 0.5, "twinkle", 0.035f); }))).tags("magic");
        Catalog.def("pet_cube", "Companion Cube", Cat.PETS).desc("A tumbling glowing cube with an energy core").slot("pet").uses(PET)
                .colors(0xFFB8C4D0, 0xFFFF5FA2).variants(ICE, TOXIC, FIRE, NEON, KRIVETKA).parts("Cube", "Core").focus(1.4f, 1.6f).cost(10)
                .fx(pet(1.55, (x, p) -> {
                    double s = x.sz(), a = x.p.angle(x.t(), 1.1);
                    Vec3d ax = F.rot(F.rot(new Vec3d(1, 0, 0), Canvas.UP, a), new Vec3d(0, 0, 1), 0.5), ay = F.rot(F.rot(Canvas.UP, Canvas.UP, a), new Vec3d(0, 0, 1), 0.5), az = ax.crossProduct(ay);
                    if (x.part(0)) x.c.box(p.o(), ax.multiply(0.1 * s), ay.multiply(0.1 * s), az.multiply(0.1 * s), solid(x, x.p.c1));
                    if (x.part(1)) { x.glow(p.o(), 0.45f * (float) s, x.col(0.9f, 0.5f * x.in())); x.c.sprite("heart", true, p.o().add(0, 0.2 * s, 0), 0.06f * (float) s, 0, x.col(1f, 0.8f)); }
                })).tags("cube");
        Catalog.def("pet_duck", "Rubber Duck", Cat.PETS).desc("A cheerful rubber duck bobbing along").slot("pet").uses(PET).glow(false)
                .colors(0xFFFFE04A, 0xFFFF8A1E).variants(ROSE, ICE, SHADOW, KRIVETKA).parts("Duck").focus(1.4f, 1.6f).cost(8)
                .fx(pet(1.45, (x, p) -> {
                    double s = x.sz();
                    Vec3d o = p.o(), f = p.fwd(), sd = p.side(), up = p.up();
                    double tilt = Math.sin(x.t() * 2.2) * 0.15;
                    f = F.rot(f, sd, tilt); up = F.rot(up, sd, tilt);
                    int b = solid(x, x.p.c1);
                    x.c.box(o, sd.multiply(0.09 * s), up.multiply(0.07 * s), f.multiply(0.12 * s), b);
                    x.c.box(o.add(f.multiply(-0.11 * s)).add(up.multiply(0.06 * s)), sd.multiply(0.05 * s), up.multiply(0.04 * s), f.multiply(0.03 * s), b);
                    Vec3d head = o.add(f.multiply(0.08 * s)).add(up.multiply(0.12 * s));
                    x.c.box(head, sd.multiply(0.065 * s), up.multiply(0.065 * s), f.multiply(0.065 * s), b);
                    x.c.box(head.add(f.multiply(0.085 * s)).add(up.multiply(-0.015 * s)), sd.multiply(0.04 * s), up.multiply(0.015 * s), f.multiply(0.025 * s), solid(x, x.p.c2));
                    for (int k = -1; k <= 1; k += 2) x.c.box(head.add(sd.multiply(k * 0.066 * s)).add(up.multiply(0.02 * s)).add(f.multiply(0.02 * s)), sd.multiply(0.004 * s), up.multiply(0.014 * s), f.multiply(0.014 * s), 0xFF101014);
                })).tags("funny");
        Catalog.def("pet_sun", "Mini Sun", Cat.PETS).desc("A blazing little sun with rotating rays").rarity(Rarity.LEGENDARY).slot("pet").uses(PET)
                .colors(0xFFFFF1A0, 0xFFFF7A1A).variants(ICE, VOID, ROSE, KRIVETKA).parts("Core", "Rays", "Corona").focus(1.4f, 1.6f).cost(26)
                .fx(pet(1.7, (x, p) -> {
                    double s = x.sz(), a = x.p.angle(x.t(), 0.9);
                    Vec3d o = p.o();
                    if (x.part(2)) { x.glow(o, 1.0f * (float) s, x.col(0.6f, 0.4f * x.in())); x.c.sprite("ring_glow", true, o, 0.45f * (float) s, (float) a, x.col(0.8f, 0.4f)); }
                    if (x.part(1)) {
                        int n = x.segs(12);
                        Vec3d cr = x.c.camRight(), cu = x.c.camUp();
                        for (int i = 0; i < n; i++) {
                            double ang = a + i * Math.PI * 2 / n;
                            Vec3d d = cr.multiply(Math.cos(ang)).add(cu.multiply(Math.sin(ang)));
                            double len = (i % 2 == 0 ? 0.3 : 0.22) * s * (1 + 0.1 * Math.sin(x.t() * 4 + i));
                            x.c.line("beam", true, o.add(d.multiply(0.1 * s)), o.add(d.multiply(len)), 0.05f * (float) s, x.col(0.3f, 0.9f), x.col(0.9f, 0f));
                        }
                    }
                    if (x.part(0)) { x.c.sprite("orb", true, o, 0.22f * (float) s, 0, x.col(0)); x.c.sprite("orb", true, o, 0.13f * (float) s, 0, 0xFFFFFFFF); }
                })).tags("fire", "space");
        Catalog.def("pet_ghost", "Friendly Ghost", Cat.PETS).desc("A shy little ghost that wobbles and blinks").rarity(Rarity.RARE).slot("pet").uses(PET).glow(false)
                .colors(0xFFF2F6FF, 0xFFB7C8FF).variants(TOXIC, VOID, ROSE, KRIVETKA).parts("Ghost", "Glow").focus(1.4f, 1.6f).cost(12)
                .fx(pet(1.55, (x, p) -> {
                    double s = x.sz();
                    Vec3d o = p.o(), f = p.fwd(), sd = p.side();
                    int body = ColorUtil.withAlpha(x.p.c1, Math.round(220 * x.p.opacity));
                    if (x.part(1)) x.glow(o, 0.5f * (float) s, x.col(0.6f, 0.3f * x.in()));
                    x.c.box(o.add(0, 0.05 * s, 0), sd.multiply(0.1 * s), Canvas.UP.multiply(0.1 * s), f.multiply(0.1 * s), body);
                    for (int i = -1; i <= 1; i++) {
                        double w = Math.sin(x.t() * 5 + i * 1.6) * 0.02;
                        x.c.box(o.add(sd.multiply(i * 0.066 * s)).add(0, (-0.08 - w) * s, 0), sd.multiply(0.033 * s), Canvas.UP.multiply((0.04 + w) * s), f.multiply(0.1 * s), body);
                    }
                    boolean blink = (x.t() % 3.0) < 0.12;
                    for (int k = -1; k <= 1; k += 2) x.c.box(o.add(sd.multiply(k * 0.04 * s)).add(0, 0.08 * s, 0).add(f.multiply(0.101 * s)), sd.multiply(0.018 * s), Canvas.UP.multiply((blink ? 0.004 : 0.025) * s), f.multiply(0.004 * s), 0xFF1A1A24);
                })).tags("spooky");
        Catalog.def("pet_jelly", "Jellyfish", Cat.PETS).desc("A translucent jellyfish pulsing through the air").rarity(Rarity.EPIC).slot("pet").uses(PET)
                .colors(0xFFFF9FE5, 0xFF7F6BFF).variants(OCEAN, TOXIC, FIRE, KRIVETKA).parts("Bell", "Tentacles").focus(1.4f, 1.6f).cost(24)
                .fx(pet(1.7, (x, p) -> {
                    double s = x.sz(), pulse = 1 + Math.sin(x.t() * 3) * 0.12;
                    Vec3d o = p.o();
                    Vec3d u = new Vec3d(1, 0, 0), v = new Vec3d(0, 0, 1);
                    if (x.part(0)) {
                        x.c.cone(o, o.add(0, 0.16 * s / pulse, 0), u, v, 0.14 * s * pulse, x.lite ? 8 : 14, ColorUtil.withAlpha(x.p.c1, Math.round(170 * x.p.opacity)), ColorUtil.withAlpha(ColorUtil.lerp(x.p.c1, 0xFFFFFFFF, 0.5f), Math.round(200 * x.p.opacity)), true);
                        x.glow(o.add(0, 0.06, 0), 0.5f * (float) s, x.col(0.4f, 0.35f * x.in()));
                    }
                    if (x.part(1)) {
                        int n = x.lite ? 5 : 8;
                        for (int i = 0; i < n; i++) {
                            double a = i * Math.PI * 2 / n;
                            Vec3d prev = o.add(Math.cos(a) * 0.1 * s * pulse, 0, Math.sin(a) * 0.1 * s * pulse);
                            for (int k = 1; k <= 5; k++) {
                                double kk = k / 5.0;
                                Vec3d pt = o.add(Math.cos(a) * 0.09 * s + Math.sin(x.t() * 3 + k + i) * 0.025 * s, -kk * 0.32 * s, Math.sin(a) * 0.09 * s + Math.cos(x.t() * 2.6 + k + i) * 0.025 * s);
                                x.c.line("beam", x.add(), prev, pt, 0.012f * (float) s, x.col((float) kk, 0.8f * (float) (1 - kk * 0.6)), x.col((float) kk, 0.8f * (float) (1 - kk * 0.7)));
                                prev = pt;
                            }
                        }
                    }
                })).tags("ocean", "water");
        Catalog.def("pet_wisp", "Will-o'-Wisp", Cat.PETS).desc("Three glowing wisps chasing each other around your shoulder").rarity(Rarity.RARE).slot("pet").uses(PET | P_RATE)
                .colors(0xFF8CFFE8, 0xFF2EA0FF).variants(FIRE, VOID, ROSE, KRIVETKA).parts("Wisps", "Trails").focus(1.4f, 1.6f).cost(18)
                .fx(pet(1.6, (x, p) -> {
                    double s = x.sz();
                    for (int i = 0; i < 3; i++) {
                        for (int k = 0; k < (x.part(1) ? 6 : 1); k++) {
                            double a = x.p.angle(x.t(), 2.4) + i * Math.PI * 2 / 3 - k * 0.12;
                            Vec3d pt = p.o().add(p.side().multiply(Math.cos(a) * 0.18 * s)).add(p.fwd().multiply(Math.sin(a) * 0.18 * s)).add(0, Math.sin(a * 2) * 0.05, 0);
                            float fade = 1 - k / 6f;
                            x.c.sprite("orb", true, pt, (float) (0.07 * s * fade), 0, x.col(i / 3f, fade));
                            if (k == 0) x.glow(pt, 0.22f * (float) s, x.col(i / 3f, 0.4f * x.in()));
                        }
                    }
                })).tags("magic");

        // ================================================================== KRIVETKA EXCLUSIVE
        Catalog.def("kr_storm", "Shrimp Storm", Cat.KRIVETKA).desc("A whirlwind of 3D shrimps circling you with bubbles").krivetka().zone("krivetka").uses(P_BASE | P_DIST | P_ROT | P_RATE)
                .colors(0xFFFF8A5B, 0xFFE0203A).glow(false).variants(GOLD, OCEAN, NEON, VOID).parts("Shrimps", "Bubbles", "Wind").focus(0.9f, 1f).cost(60)
                .fx(F.of(x -> {
                    double s = x.sz();
                    int n = x.lite ? 3 : 6;
                    for (int i = 0; i < n; i++) {
                        double a = x.p.angle(x.t(), 1.6) + i * Math.PI * 2 / n;
                        double y = 0.35 + (i % 3) * 0.55 + Math.sin(x.t() * 2 + i) * 0.1;
                        double R = (0.85 + 0.1 * Math.sin(x.t() + i)) * x.dist();
                        Vec3d pos = x.at(Math.cos(a) * R, y, Math.sin(a) * R);
                        Vec3d tan = x.f.dir(-Math.sin(a), 0, Math.cos(a)).multiply(x.p.dir() == 0 ? 1 : x.p.dir()).normalize();
                        Vec3d side = tan.crossProduct(Canvas.UP).normalize();
                        if (x.part(0)) CatWear.shrimp(x, pos, tan, Canvas.UP, side, 0.55 * s, solid(x, x.p.c1), solid(x, x.p.c2), x.t() + i, x.add());
                    }
                    if (x.part(2)) for (int r = 0; r < 2; r++)
                        x.c.band("trail", true, x.at(0, 0.5 + r * 0.7, 0), x.f.r, x.f.f, 0.9 * x.dist(), 0.06 * s, x.segs(32), x.p.angle(x.t(), 2.0) + r, k -> x.col(k, 0.25f));
                }, x -> {
                    if (!x.part(1)) return;
                    int n = x.count(0.6);
                    for (int i = 0; i < n; i++) x.emit("bubble", x.around(0.9 * x.dist(), Ctx.rnd() * 1.8), 0, 0.015, 0, 30, 0.05f * x.sz(), 0xC0FFFFFF).wander(0.004f).add(false);
                })).tags("shrimp", "krivetka");
        Catalog.def("kr_galaxy", "Krill Galaxy", Cat.KRIVETKA).desc("A spiral galaxy of glowing krill turning beneath your feet").krivetka().zone("ground").uses(P_BASE | P_DIST | P_ROT)
                .colors(0xFFFFB36B, 0xFFE0203A).variants(OCEAN, VOID, NEON, GOLD).parts("Krill", "Core", "Stars").focus(0.4f, 1f).cost(70)
                .fx(F.draw(x -> {
                    double s = x.sz(), R = 1.3 * x.dist() * s, rot = x.p.angle(x.t(), 0.6);
                    Vec3d c = x.at(0, 0.05, 0);
                    if (x.part(1)) { x.c.disc("bloom", true, c, x.f.r, x.f.f, (float) (0.9 * R), 0, x.col(0.9f, 0.35f * x.in())); }
                    int arms = 3, per = x.lite ? 8 : 16;
                    for (int a = 0; a < arms; a++) for (int i = 0; i < per; i++) {
                        double k = (i + 1) / (double) per;
                        double ang = rot + a * Math.PI * 2 / arms + k * 3.2;
                        Vec3d pt = c.add(x.f.r.multiply(Math.cos(ang) * R * k)).add(x.f.f.multiply(Math.sin(ang) * R * k)).add(0, 0.02 + Math.sin(x.t() * 3 + i) * 0.02, 0);
                        x.c.sprite("shrimp", x.add(), pt, (float) ((0.07 + 0.05 * (1 - k)) * s), (float) (ang + Math.PI / 2), x.col((float) k));
                        if (x.part(2) && i % 3 == 0) x.c.sprite("twinkle", true, pt.add(0, 0.12, 0), 0.04f * (float) s, 0, x.col((float) k, 0.8f));
                    }
                })).tags("shrimp", "space", "krivetka");
        Catalog.def("kr_idol", "Golden Shrimp Idol", Cat.KRIVETKA).desc("A huge golden shrimp idol floating above your head with holy rays").krivetka().slot("idol").uses(P_BASE | P_ROT)
                .colors(0xFFFFE27A, 0xFFD48A12).variants(KRIVETKA, ICE, VOID).parts("Idol", "Rays", "Halo").focus(2.3f, 1.4f).cost(40)
                .fx(F.draw(x -> {
                    double s = x.sz(), a = x.p.angle(x.t(), 0.8);
                    Vec3d o = x.at(0, 2.55 + Math.sin(x.t() * 1.8) * 0.06, 0);
                    Vec3d fwd = F.rot(x.f.f, Canvas.UP, a), side = fwd.crossProduct(Canvas.UP).normalize().negate();
                    if (x.part(1)) {
                        int n = x.segs(10);
                        for (int i = 0; i < n; i++) {
                            double ang = a * 0.5 + i * Math.PI * 2 / n;
                            Vec3d d = x.c.camRight().multiply(Math.cos(ang)).add(x.c.camUp().multiply(Math.sin(ang)));
                            x.c.line("beam", true, o, o.add(d.multiply(0.65 * s)), 0.08f * (float) s, x.col(0.2f, 0.45f * x.in()), x.col(0.2f, 0f));
                        }
                        x.glow(o, 1.0f * (float) s, x.col(0.3f, 0.35f * x.in()));
                    }
                    if (x.part(2)) x.c.disc("ring_glow", true, o.add(0, 0.28 * s, 0), x.f.r, x.f.f, 0.25f * (float) s, a, x.col(0.1f, 0.85f));
                    if (x.part(0)) CatWear.shrimp(x, o, fwd, Canvas.UP, side, 1.15 * s, solid(x, x.p.c1), solid(x, x.p.c2), x.t(), true);
                })).tags("shrimp", "gold", "krivetka");
        Catalog.def("kr_ascension", "Ember Ascension", Cat.KRIVETKA).desc("Orange-red embers spiral up into a burning pillar of light").krivetka().zone("aura").uses(P_BASE | P_DIST | P_RATE | P_ROT)
                .colors(0xFFFFB04A, 0xFFE0203A).variants(ICE, VOID, TOXIC, GOLD).parts("Pillar", "Embers", "Floor ring").focus(1.1f, 0.9f).cost(70)
                .fx(F.of(x -> {
                    double s = x.sz(), R = 0.65 * x.dist() * s;
                    if (x.part(0)) x.c.wall("pillar", true, x.at(0, 0, 0), x.f.u.multiply(2.6 * s), x.f.r, x.f.f, R, x.segs(28), x.p.angle(x.t(), 0.5), x.col(0f, 0.55f * x.in()), ColorUtil.withAlpha(x.col(1f), 0));
                    if (x.part(2)) {
                        x.c.disc("magic_circle", true, x.at(0, 0.03, 0), x.f.r, x.f.f, (float) (R * 1.6), x.p.angle(x.t(), 0.7), x.col(0.2f, 0.75f));
                        x.c.disc("bloom", true, x.at(0, 0.02, 0), x.f.r, x.f.f, (float) (R * 2), 0, x.col(0.8f, 0.3f * x.in()));
                    }
                }, x -> {
                    if (!x.part(1)) return;
                    int n = x.count(1.8);
                    for (int i = 0; i < n; i++) {
                        double a = Ctx.rnd() * Math.PI * 2, r = 0.6 * x.dist() * x.sz();
                        Vec3d p = x.at(Math.cos(a) * r, Ctx.rnd() * 0.3, Math.sin(a) * r);
                        Vec3d tan = x.f.dir(-Math.sin(a), 0, Math.cos(a)).multiply(0.03 * (x.p.dir() == 0 ? 1 : x.p.dir()));
                        x.emit("ember", p, tan.x, 0.05 + Ctx.rnd() * 0.03, tan.z, 40, 0.06f * x.sz(), x.col((float) Ctx.rnd())).phys(-0.001f, 0.97f).twinkle();
                    }
                })).tags("fire", "krivetka");
        Catalog.def("kr_redtide", "Red Tide", Cat.KRIVETKA).desc("Waves of orange-red water ripple out across the ground around you").krivetka().zone("ground").uses(P_BASE | P_DIST | P_RATE)
                .colors(0xFFFF7A3D, 0xFFB0102A).variants(OCEAN, TOXIC, VOID).parts("Waves", "Foam", "Shrimps").focus(0.3f, 0.9f).cost(40)
                .fx(F.of(x -> {
                    double s = x.sz();
                    int waves = x.lite ? 3 : 5;
                    for (int i = 0; i < waves; i++) {
                        double k = ((x.t() * 0.4 + i / (double) waves) % 1.0);
                        double R = (0.3 + k * 2.2) * x.dist() * s;
                        float al = (float) (Math.sin(Math.PI * k)) * x.in();
                        if (x.part(0)) x.c.band("ring", true, x.at(0, 0.04, 0), x.f.r, x.f.f, R, 0.12 * s * (1 - k * 0.5), x.segs(40), i, q -> x.col(q, 0.7f * al));
                        if (x.part(1)) x.c.disc("ring_glow", true, x.at(0, 0.045, 0), x.f.r, x.f.f, (float) (R * 1.04), i, ColorUtil.withAlpha(0xFFFFE0D0, Math.round(90 * al)));
                    }
                    if (x.part(2)) for (int i = 0; i < 4; i++) {
                        double a = x.t() * 0.7 + i * Math.PI / 2, R = 1.3 * x.dist() * s, hop = Math.max(0, Math.sin(x.t() * 2.5 + i * 1.3));
                        Vec3d p = x.at(Math.cos(a) * R, 0.06 + hop * 0.35, Math.sin(a) * R);
                        x.c.sprite("shrimp", false, p, 0.12f * (float) s, (float) (a + Math.PI / 2), solid(x, x.p.c1));
                    }
                }, x -> {
                    if (!x.part(1)) return;
                    int n = x.count(0.5);
                    for (int i = 0; i < n; i++) x.emit("bubble", x.around(Ctx.rnd(0.4, 2.0) * x.dist(), 0.05), 0, 0.01, 0, 18, 0.05f * x.sz(), 0xA0FFFFFF).add(false);
                })).tags("water", "krivetka");
        Catalog.def("kr_plasmacrown", "Plasma Crown", Cat.KRIVETKA).desc("A crown of living plasma arcs crackling around your head").krivetka().slot("hat").uses(P_BASE | P_ROT)
                .colors(0xFFFFC27A, 0xFFFF2A4A).variants(NEON, ICE, VOID, TOXIC).parts("Arcs", "Orbs", "Glow").focus(1.9f, 2f).cost(30)
                .fx(F.draw(x -> {
                    double s = x.sz(), a = x.p.angle(x.t(), 1.5);
                    Vec3d c = x.head(0, 0.62 * s + 0.08, 0);
                    int n = 6;
                    Vec3d[] pts = new Vec3d[n];
                    for (int i = 0; i < n; i++) {
                        double ang = a + i * Math.PI * 2 / n;
                        pts[i] = c.add(x.f.hr.multiply(Math.cos(ang) * 0.36 * s)).add(x.f.hf.multiply(Math.sin(ang) * 0.36 * s)).add(x.f.hu.multiply((i % 2 == 0 ? 0.18 : 0.05) * s));
                    }
                    long seed = (long) (x.time * 14);
                    if (x.part(0)) for (int i = 0; i < n; i++) x.c.bolt(true, pts[i], pts[(i + 1) % n], 4, 0.04 * s, 0.025f * (float) s, x.col(i / (float) n), seed + i);
                    if (x.part(1)) for (int i = 0; i < n; i++) x.c.sprite("orb", true, pts[i], (i % 2 == 0 ? 0.09f : 0.06f) * (float) s, 0, x.col(i / (float) n));
                    if (x.part(2)) x.glow(c, 0.9f * (float) s, x.col(0.5f, 0.35f * x.in()));
                })).tags("electric", "crown", "krivetka");
    }
}
