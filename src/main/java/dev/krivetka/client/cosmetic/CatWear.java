package dev.krivetka.client.cosmetic;

import static dev.krivetka.client.cosmetic.CosParams.*;
import static dev.krivetka.client.cosmetic.CosmeticDef.*;

import dev.krivetka.client.cosmetic.CosmeticDef.Cat;
import dev.krivetka.client.cosmetic.CosmeticDef.Rarity;
import dev.krivetka.client.util.ColorUtil;
import net.minecraft.util.math.Vec3d;

/** Head accessories, masks & decor, capes, halos & floating symbols. Built from shaded boxes, cones and cylinders. */
final class CatWear {
    private CatWear() {}
    static final int W = P_SIZE | P_OPACITY | P_OFFSET | P_COLOR | P_GLOW;

    // ------------------------------------------------------------------ head-space helpers (anchored at the top of the head)
    static Vec3d hp(Ctx x, double cx, double cy, double cz) { double s = x.sz(); return x.head(cx * s, 0.5 + (cy - 0.5) * s, cz * s); }
    /** Face-anchored point (scales around the face centre). */
    static Vec3d fp(Ctx x, double cx, double cy, double cz) { double s = x.sz(); return x.head(cx * s, 0.25 + (cy - 0.25) * s, 0.25 + (cz - 0.25) * s); }
    static void hbox(Ctx x, Vec3d c, double hx, double hy, double hz, int col) { double s = x.sz(); x.c.box(c, x.f.hr.multiply(hx * s), x.f.hu.multiply(hy * s), x.f.hf.multiply(hz * s), col); }
    static int solid(Ctx x, int c) { return ColorUtil.withAlpha(c, Math.round(255 * x.p.opacity)); }

    /** Generic round hat: crown cylinder + brim + band. */
    static Fx hat(double height, double radius, double brim, double bandH, boolean pompom) {
        return F.draw(x -> {
            double s = x.sz();
            int segs = x.segs(16);
            Vec3d base = hp(x, 0, 0.5, 0), top = hp(x, 0, 0.5 + height, 0);
            int main = solid(x, x.p.c1), band = solid(x, x.p.c2);
            if (x.part(1)) x.c.cylinder(base.subtract(x.f.hu.multiply(0.005)), base.add(x.f.hu.multiply(0.03 * s)), x.f.hr, x.f.hf, brim * s, segs, main, main);
            x.c.cylinder(base, top, x.f.hr, x.f.hf, radius * s, segs, main, ColorUtil.lerp(main, 0xFFFFFFFF, 0.08f));
            if (x.part(2) && bandH > 0) x.c.cylinder(base.add(x.f.hu.multiply(0.03 * s)), base.add(x.f.hu.multiply((0.03 + bandH) * s)), x.f.hr, x.f.hf, radius * s + 0.008, segs, band, band);
            if (pompom) x.c.sprite("orb", false, top.add(x.f.hu.multiply(0.05 * s)), (float) (0.07 * s), 0, band);
        });
    }

    /** Crown band with spikes and gems. */
    static void crown(Ctx x, double y0, double R, double bandH, double spikeH, int n, boolean gems) {
        double s = x.sz();
        int gold = solid(x, x.p.c1), gem = solid(x, x.p.c2);
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < n; i++) {
                double a0 = i * Math.PI * 2 / n, a1 = (i + 1) * Math.PI * 2 / n, am = (a0 + a1) / 2;
                Vec3d nrm = x.f.hdir(Math.cos(am), 0, Math.sin(am));
                Vec3d p0b = hp(x, Math.cos(a0) * R, y0, Math.sin(a0) * R), p1b = hp(x, Math.cos(a1) * R, y0, Math.sin(a1) * R);
                Vec3d up = x.f.hu.multiply(bandH * s);
                Vec3d mid = p0b.add(p1b).multiply(0.5).add(up.multiply(0.5));
                boolean front = x.c.facing(mid, nrm);
                if (front != (pass == 1)) continue;
                int col = Canvas.shade(front ? gold : ColorUtil.lerp(gold, 0xFF000000, 0.35f), front ? nrm : nrm.negate());
                Vec3d p0t = p0b.add(up), p1t = p1b.add(up);
                x.c.quad("white", false, p0b, p1b, p1t, p0t, col);
                Vec3d apex = hp(x, Math.cos(am) * R * 0.95, y0 + bandH + spikeH * (i % 2 == 0 ? 1 : 0.55), Math.sin(am) * R * 0.95);
                x.c.tri("white", false, p0t, p1t, apex, col, col, ColorUtil.lerp(col, 0xFFFFFFFF, 0.2f));
                if (gems && front && i % 2 == 0) {
                    Vec3d g = mid.add(nrm.multiply(0.01));
                    x.c.sprite("orb", false, g, (float) (0.03 * s), 0, gem);
                    if (x.add()) x.c.sprite("bloom", true, g, (float) (0.07 * s), 0, ColorUtil.mulAlpha(gem, 0.6f));
                }
            }
        }
    }

    /** Tapered curved horn as a chain of boxes. */
    static void horn(Ctx x, Vec3d base, Vec3d dir0, Vec3d bend, int segs, double len, double thick, int col0, int col1) {
        Vec3d p = base, d = dir0.normalize();
        double sl = len / segs;
        for (int i = 0; i < segs; i++) {
            double k = i / (double) segs;
            Vec3d nd = d.add(bend.multiply(0.35)).normalize();
            Vec3d q = p.add(nd.multiply(sl * x.sz()));
            Vec3d c = p.add(q).multiply(0.5);
            Vec3d side = nd.crossProduct(x.f.hf).normalize();
            if (side.lengthSquared() < 1e-6) side = x.f.hr;
            Vec3d other = nd.crossProduct(side).normalize();
            double th = thick * (1 - k * 0.8) * x.sz();
            x.c.box(c, nd.multiply(sl * x.sz() * 0.55), side.multiply(th), other.multiply(th), ColorUtil.lerp(col0, col1, (float) k));
            p = q; d = nd;
        }
    }

    /** 3D shrimp built from curved segments (hat, pet, backpack, idol). origin = centre, fwd = head direction. */
    static void shrimp(Ctx x, Vec3d o, Vec3d fwd, Vec3d up, Vec3d side, double scale, int c1, int c2, double t, boolean add) {
        int segs = x.lite ? 6 : 9;
        double R = 0.22 * scale;
        Vec3d prev = null;
        double flap = Math.sin(t * 5) * 0.12;
        for (int i = 0; i <= segs; i++) {
            double ph = i / (double) segs;
            double th = Math.toRadians(-15 + ph * (225 + flap * 40));
            Vec3d p = o.add(fwd.multiply(Math.cos(th) * R)).add(up.multiply(Math.sin(th) * R * 0.85));
            if (prev != null) {
                Vec3d tan = p.subtract(prev);
                double l = tan.length();
                Vec3d tn = tan.multiply(1 / l);
                Vec3d nrm = tn.crossProduct(side).normalize();
                double rr = 0.085 * scale * (1 - 0.6 * ph) + 0.01 * scale;
                int col = ColorUtil.lerp(c1, c2, (float) ph);
                if (i % 2 == 0) col = ColorUtil.lerp(col, 0xFFFFFFFF, 0.18f);
                x.c.box(prev.add(p).multiply(0.5), tn.multiply(l * 0.62), nrm.multiply(rr), side.multiply(rr * 0.95), col);
                if (i > 1 && i < segs - 2) x.c.line("beam", false, prev.add(p).multiply(0.5).subtract(nrm.multiply(rr)), prev.add(p).multiply(0.5).subtract(nrm.multiply(rr + 0.06 * scale)).add(fwd.multiply(0.02 * scale)), (float) (0.008 * scale), ColorUtil.lerp(col, 0xFF000000, 0.2f), col);
            }
            prev = p;
        }
        // tail fan
        Vec3d tail = prev;
        Vec3d tdir = fwd.multiply(0.4).add(up.multiply(-0.2)).normalize();
        for (int k = -1; k <= 1; k++) {
            Vec3d tip = tail.add(tdir.multiply(0.12 * scale)).add(side.multiply(k * 0.07 * scale)).add(up.multiply(-0.04 * scale));
            x.c.tri("white", false, tail, tip.add(side.multiply(0.03 * scale)), tip.subtract(side.multiply(0.03 * scale)), c2, c2, ColorUtil.lerp(c2, 0xFFFFFFFF, 0.3f));
        }
        // head: eyes, rostrum and antennae
        Vec3d head = o.add(fwd.multiply(Math.cos(Math.toRadians(-15)) * R)).add(up.multiply(Math.sin(Math.toRadians(-15)) * R * 0.85));
        x.c.box(head, fwd.multiply(0.075 * scale), up.multiply(0.075 * scale), side.multiply(0.08 * scale), c1);
        for (int sd = -1; sd <= 1; sd += 2) {
            Vec3d eye = head.add(up.multiply(0.07 * scale)).add(side.multiply(sd * 0.06 * scale)).add(fwd.multiply(0.02 * scale));
            x.c.box(eye, fwd.multiply(0.022 * scale), up.multiply(0.022 * scale), side.multiply(0.022 * scale), 0xFF101014);
            Vec3d a0 = head.add(fwd.multiply(0.07 * scale)).add(side.multiply(sd * 0.03 * scale));
            Vec3d prevA = a0;
            for (int k = 1; k <= 5; k++) {
                double kk = k / 5.0;
                Vec3d pa = a0.add(fwd.multiply(kk * 0.35 * scale)).add(up.multiply((kk * 0.25 - kk * kk * 0.15 + Math.sin(t * 3 + k + sd) * 0.02) * scale)).add(side.multiply(sd * kk * 0.12 * scale));
                x.c.line("beam", false, prevA, pa, (float) (0.008 * scale), c1, c1);
                prevA = pa;
            }
            if (add) x.c.sprite("bloom", true, prevA, (float) (0.05 * scale), 0, ColorUtil.mulAlpha(c1, 0.7f));
        }
        x.c.tri("white", false, head.add(up.multiply(0.03 * scale)).add(side.multiply(0.03 * scale)), head.add(up.multiply(0.03 * scale)).subtract(side.multiply(0.03 * scale)), head.add(fwd.multiply(0.18 * scale)).add(up.multiply(0.07 * scale)), c1, c1, c2);
    }

    static Fx symbol(int cell) {
        return F.draw(x -> {
            double bob = Math.sin(x.t() * 2) * 0.05;
            Vec3d p = hp(x, 0, 1.0 + bob, 0);
            float rot = (float) (x.p.rotation.equals("Off") ? 0 : Math.sin(x.t() * 1.2) * 0.25);
            if (x.part(1)) x.glow(p, 0.3f * x.sz(), x.col(0.5f, 0.45f * x.in()));
            x.c.atlas("symbols", x.add(), p, 0.17f * x.sz(), rot, x.col(0), cell, 4, 2);
        });
    }

    static Fx capeFx(String tex, int frames) {
        return F.draw(x -> {
            if (!x.f.mannequin) return;
            String t = frames > 0 ? tex + "_" + (int) ((x.t() * 8) % frames + frames) % frames : tex;
            double sw = 0.12 + (x.f.moving ? 0.35 : 0.05) + Math.sin(x.time * 2) * 0.03;
            Vec3d top = x.f.at(0, 1.5, -0.14), bottom = x.f.at(0, 0.48, -0.14 - sw);
            Vec3d r = x.f.r.multiply(0.3);
            x.c.quad("cape:" + t, false, top.subtract(r), top.add(r), bottom.add(r), bottom.subtract(r), 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 1 / 64f, 1 / 32f, 11 / 64f, 17 / 32f);
        });
    }

    static void register() {
        // ================================================================== HEAD
        Catalog.def("head_crown", "Royal Crown", Cat.HEAD).desc("A golden crown with sparkling gems").rarity(Rarity.LEGENDARY).slot("hat").uses(W).colors(0xFFFFC94A, 0xFFE0203A)
                .variants(new Variant("Silver", 0xFFE6E9F0, 0xFF39A1FF), new Variant("Emerald", 0xFFFFC94A, 0xFF2FD36B), new Variant("Obsidian", 0xFF2A2433, 0xFFB070FF)).parts("Crown", "Gems", "Sparkle")
                .focus(1.85f, 2.6f).cost(30)
                .fx(F.of(x -> { if (x.part(0)) crown(x, 0.5, 0.29, 0.09, 0.14, 10, x.part(1)); },
                        x -> { if (x.part(2)) for (int i = x.count(0.3); i > 0; i--) x.emit("twinkle", hp(x, Ctx.rnd(-0.3, 0.3), 0.6 + Ctx.rnd() * 0.2, Ctx.rnd(-0.3, 0.3)), 0, 0.005, 0, 10, 0.04f, 0xFFFFFFFF).twinkle(); }))
                .tags("king", "queen", "gold");
        Catalog.def("head_tophat", "Top Hat", Cat.HEAD).desc("A classy tall top hat").rarity(Rarity.RARE).slot("hat").uses(W).colors(0xFF1C1C22, 0xFFB0101E).glow(false)
                .variants(new Variant("White", 0xFFF2F2F2, 0xFF1C1C22), new Variant("Purple", 0xFF3A1F5C, 0xFFFFC94A)).parts("Hat", "Brim", "Band").focus(1.95f, 2.3f).cost(30)
                .fx(hat(0.42, 0.21, 0.37, 0.07, false));
        Catalog.def("head_cowboy", "Cowboy Hat", Cat.HEAD).desc("Wide brim, low crown, yee-haw").slot("hat").uses(W).colors(0xFF8A5A2B, 0xFF3A2414).glow(false)
                .variants(new Variant("Black", 0xFF222225, 0xFFC0C0C0), new Variant("Sand", 0xFFD8B98A, 0xFF8A5A2B)).parts("Hat", "Brim", "Band").focus(1.9f, 2.3f).cost(30)
                .fx(hat(0.2, 0.24, 0.5, 0.05, false));
        Catalog.def("head_beanie", "Pom Beanie", Cat.HEAD).desc("A cosy knitted beanie with a pompom").slot("hat").uses(W).colors(0xFFE0203A, 0xFFFFFFFF).glow(false)
                .variants(new Variant("Blue", 0xFF2F6FD8, 0xFFFFFFFF), new Variant("KRIVETKA", 0xFFFF6A3D, 0xFFFFE0C8)).parts("Hat", "Cuff", "Band").focus(1.9f, 2.4f).cost(25)
                .fx(F.draw(x -> {
                    double s = x.sz(); int segs = x.segs(14);
                    int c1 = solid(x, x.p.c1), c2 = solid(x, x.p.c2);
                    double[] ys = {0.44, 0.55, 0.62, 0.67}; double[] rs = {0.275, 0.27, 0.23, 0.15};
                    for (int i = 0; i < 3; i++) x.c.cylinder(hp(x, 0, ys[i], 0), hp(x, 0, ys[i + 1], 0), x.f.hr, x.f.hf, rs[i] * s, segs, i == 0 && x.part(1) ? c2 : c1, c1);
                    x.c.sprite("cloud", false, hp(x, 0, 0.73, 0), (float) (0.08 * s), 0, c2);
                }));
        Catalog.def("head_wizard", "Wizard Hat", Cat.HEAD).desc("A tall pointy hat with stars").rarity(Rarity.EPIC).slot("hat").uses(W).colors(0xFF3A1F8C, 0xFFFFD66B).glow(true)
                .variants(new Variant("Crimson", 0xFF8C1F2A, 0xFFFFD66B), new Variant("Forest", 0xFF1F5C3A, 0xFFE4FF7A), new Variant("Night", 0xFF141428, 0xFF9FD3FF)).parts("Hat", "Brim", "Stars").focus(2.0f, 1.9f).cost(30)
                .fx(F.of(x -> {
                    double s = x.sz(); int segs = x.segs(14);
                    int c1 = solid(x, x.p.c1);
                    if (x.part(1)) x.c.cylinder(hp(x, 0, 0.49, 0), hp(x, 0, 0.52, 0), x.f.hr, x.f.hf, 0.44 * s, segs, c1, c1);
                    x.c.cone(hp(x, 0, 0.52, 0), hp(x, 0.05, 1.25, -0.18), x.f.hr, x.f.hf, 0.3 * s, segs, c1, ColorUtil.lerp(c1, 0xFFFFFFFF, 0.15f), false);
                    if (x.part(2)) for (int i = 0; i < 4; i++) {
                        double k = 0.2 + i * 0.18, a = i * 1.9 + x.t() * 0.2;
                        Vec3d p = hp(x, 0.02 * k + Math.cos(a) * 0.3 * (1 - k) * 1.05, 0.52 + k * 0.73, -0.18 * k + Math.sin(a) * 0.3 * (1 - k) * 1.05);
                        x.c.sprite("star", x.add(), p, (float) (0.035 * s), (float) a, x.col(1));
                    }
                }, null)).tags("magic", "mage");
        Catalog.def("head_party", "Party Hat", Cat.HEAD).desc("Time to celebrate!").slot("hat").uses(W).colors(0xFFFF5FA2, 0xFFFFE05A).glow(false)
                .variants(new Variant("Cyan", 0xFF39E1FF, 0xFFFFFFFF), new Variant("KRIVETKA", 0xFFFF6A3D, 0xFFFFD23F)).parts("Hat", "Pompom").focus(1.95f, 2.2f).cost(15)
                .fx(F.draw(x -> {
                    double s = x.sz();
                    x.c.cone(hp(x, 0.05, 0.5, 0), hp(x, 0.1, 0.98, 0.02), F.rot(x.f.hr, x.f.hf, 0.2), x.f.hf, 0.17 * s, x.segs(12), solid(x, x.p.c1), solid(x, x.p.c2), true);
                    if (x.part(1)) x.c.sprite("cloud", false, hp(x, 0.1, 1.02, 0.02), (float) (0.06 * s), 0, solid(x, x.p.c2));
                }));
        Catalog.def("head_viking", "Viking Helmet", Cat.HEAD).desc("Iron helmet with mighty horns").rarity(Rarity.RARE).slot("hat").uses(W).colors(0xFF9AA0AA, 0xFFFFC94A).glow(false)
                .variants(new Variant("Dark", 0xFF3A3A44, 0xFFB0101E)).parts("Helmet", "Horns", "Rim").focus(1.9f, 2.1f).cost(40)
                .fx(F.draw(x -> {
                    int metal = solid(x, x.p.c1), rim = solid(x, x.p.c2), bone = solid(x, 0xFFEDE6D6);
                    if (x.part(0)) { hbox(x, hp(x, 0, 0.53, 0), 0.27, 0.06, 0.27, metal); hbox(x, hp(x, 0, 0.62, 0), 0.2, 0.04, 0.2, metal); }
                    if (x.part(2)) hbox(x, hp(x, 0, 0.47, 0), 0.272, 0.025, 0.272, rim);
                    if (x.part(1)) for (int sd = -1; sd <= 1; sd += 2) horn(x, hp(x, sd * 0.27, 0.55, 0), x.f.hr.multiply(sd), x.f.hu, 5, 0.32, 0.05, bone, ColorUtil.lerp(bone, 0xFF8A7A60, 0.5f));
                }));
        Catalog.def("head_catears", "Cat Ears", Cat.HEAD).desc("Fluffy cat ears").slot("ears").uses(W).colors(0xFF2A2A30, 0xFFFFB3C9).glow(false)
                .variants(new Variant("White", 0xFFF2F2F2, 0xFFFFB3C9), new Variant("Ginger", 0xFFE08A3A, 0xFFFFD1B3), new Variant("Neon", 0xFF00FFE0, 0xFFFF00C8)).parts("Ears", "Inner").focus(1.9f, 2.5f).cost(10)
                .fx(F.draw(x -> {
                    int o = solid(x, x.p.c1), in = solid(x, x.p.c2);
                    for (int sd = -1; sd <= 1; sd += 2) {
                        Vec3d a = hp(x, sd * 0.08, 0.49, 0.03), b = hp(x, sd * 0.25, 0.49, 0.03), apex = hp(x, sd * 0.2, 0.72, 0.0);
                        Vec3d back = x.f.hf.multiply(-0.04 * x.sz());
                        x.c.tri("white", false, a.add(back), b.add(back), apex.add(back), Canvas.shade(o, x.f.hf.negate()), Canvas.shade(o, x.f.hf.negate()), Canvas.shade(o, x.f.hf.negate()));
                        x.c.tri("white", false, a, b, apex, o, o, o);
                        if (x.part(1)) {
                            Vec3d c = a.add(b).add(apex).multiply(1 / 3.0).add(x.f.hf.multiply(0.004));
                            x.c.tri("white", false, a.add(c.subtract(a).multiply(0.35)), b.add(c.subtract(b).multiply(0.35)), apex.add(c.subtract(apex).multiply(0.35)), in, in, in);
                        }
                    }
                })).tags("neko", "kawaii");
        Catalog.def("head_bunny", "Bunny Ears", Cat.HEAD).desc("Long floppy bunny ears").slot("ears").uses(W).colors(0xFFF2F2F2, 0xFFFFB3C9).glow(false)
                .variants(new Variant("Brown", 0xFF8A6A4A, 0xFFFFD1B3), new Variant("Black", 0xFF222225, 0xFFFF5FA2)).parts("Ears", "Inner").focus(2.0f, 2.0f).cost(10)
                .fx(F.draw(x -> {
                    int o = solid(x, x.p.c1), in = solid(x, x.p.c2);
                    double flop = Math.sin(x.t() * 2) * 0.08;
                    for (int sd = -1; sd <= 1; sd += 2) {
                        Vec3d up = F.rot(x.f.hu, x.f.hf, -sd * (0.18 + flop * sd));
                        Vec3d base = hp(x, sd * 0.12, 0.5, 0);
                        Vec3d c = base.add(up.multiply(0.22 * x.sz()));
                        x.c.box(c, x.f.hr.multiply(0.055 * x.sz()), up.multiply(0.22 * x.sz()), x.f.hf.multiply(0.02 * x.sz()), o);
                        if (x.part(1)) x.c.plane("white", false, c.add(x.f.hf.multiply(0.021 * x.sz())), x.f.hr.multiply(0.03 * x.sz()), up.multiply(0.17 * x.sz()), in);
                    }
                }));
        Catalog.def("head_horns", "Devil Horns", Cat.HEAD).desc("Curved horns, a little bit evil").rarity(Rarity.RARE).slot("ears").uses(W).colors(0xFFB0101E, 0xFF2A0006).glow(false)
                .variants(new Variant("Bone", 0xFFEDE6D6, 0xFF8A7A60), VOID, GOLD).parts("Horns").focus(1.9f, 2.4f).cost(20)
                .fx(F.draw(x -> { for (int sd = -1; sd <= 1; sd += 2) horn(x, hp(x, sd * 0.17, 0.5, 0.08), x.f.hu.add(x.f.hr.multiply(sd * 0.4)), x.f.hf.multiply(0.3).add(x.f.hr.multiply(sd * 0.1)), 6, 0.3, 0.05, solid(x, x.p.c1), solid(x, x.p.c2)); })).tags("demon");
        Catalog.def("head_unicorn", "Unicorn Horn", Cat.HEAD).desc("A magical spiral horn with sparkles").rarity(Rarity.EPIC).slot("ears").uses(W).colors(0xFFFFD1F5, 0xFF9FE3FF).palette("Gradient")
                .variants(RAINBOW, GOLD, VOID).parts("Horn", "Sparkles").focus(1.8f, 2.4f).cost(15)
                .fx(F.of(x -> {
                    Vec3d base = fp(x, 0, 0.42, 0.25), tip = base.add(x.f.hf.multiply(0.22 * x.sz())).add(x.f.hu.multiply(0.3 * x.sz()));
                    x.c.cone(base, tip, x.f.hr, F.rot(x.f.hf, x.f.hr, 0.6), 0.06 * x.sz(), x.segs(10), x.col(0), x.col(1), true);
                    for (int i = 1; i < 4; i++) { Vec3d p = base.add(tip.subtract(base).multiply(i / 4.0)); x.c.ring(x.add(), p, x.f.hr, F.rot(x.f.hf, x.f.hr, 0.6), 0.06 * x.sz() * (1 - i / 4.0) + 0.004, 0.004f, 8, i, k -> x.col(1f)); }
                    if (x.add()) x.glow(tip, 0.08f * x.sz(), x.col(1, 0.8f));
                }, x -> { if (x.part(1)) for (int i = x.count(0.4); i > 0; i--) x.emit("twinkle", fp(x, 0, 0.6, 0.4).add(Ctx.gauss() * 0.1, Ctx.gauss() * 0.1, Ctx.gauss() * 0.1), 0, 0.01, 0, 14, 0.04f, x.col((float) Ctx.rnd())).twinkle(); }));
        Catalog.def("head_propeller", "Propeller Cap", Cat.HEAD).desc("A beanie cap with a spinning propeller").slot("hat").uses(W | P_SPEED | P_ROT).colors(0xFFE0203A, 0xFF2F6FD8).glow(false)
                .variants(new Variant("Rainbow", 0xFFFFD23F, 0xFF2FD36B), new Variant("KRIVETKA", 0xFFFF6A3D, 0xFF222225)).parts("Cap", "Propeller").focus(1.9f, 2.3f).cost(25)
                .fx(F.draw(x -> {
                    double s = x.sz(); int segs = x.segs(14);
                    int c1 = solid(x, x.p.c1), c2 = solid(x, x.p.c2);
                    if (x.part(0)) { x.c.cylinder(hp(x, 0, 0.48, 0), hp(x, 0, 0.56, 0), x.f.hr, x.f.hf, 0.275 * s, segs, c1, c1); x.c.cylinder(hp(x, 0, 0.56, 0), hp(x, 0, 0.6, 0), x.f.hr, x.f.hf, 0.2 * s, segs, c2, c1); hbox(x, hp(x, 0, 0.5, 0.3), 0.2, 0.012, 0.08, c2); }
                    if (x.part(1)) {
                        x.c.cylinder(hp(x, 0, 0.6, 0), hp(x, 0, 0.7, 0), x.f.hr, x.f.hf, 0.015 * s, 6, 0xFFC0C0C0, 0xFFC0C0C0);
                        double a = x.p.angle(x.t(), 25);
                        Vec3d d = x.f.hr.multiply(Math.cos(a)).add(x.f.hf.multiply(Math.sin(a)));
                        Vec3d perp = d.crossProduct(x.f.hu).normalize();
                        x.c.box(hp(x, 0, 0.71, 0), d.multiply(0.24 * s), x.f.hu.multiply(0.006 * s), perp.multiply(0.035 * s), c2);
                    }
                })).tags("funny");
        Catalog.def("head_flowers", "Flower Crown", Cat.HEAD).desc("A wreath of little flowers").rarity(Rarity.RARE).slot("hat").uses(W).colors(0xFFFFB3C9, 0xFFFFFFFF).glow(false)
                .variants(new Variant("Sunflower", 0xFFFFD23F, 0xFF8A5A2B), new Variant("Lavender", 0xFFB46CFF, 0xFFE6D1FF), RAINBOW).parts("Flowers", "Leaves").focus(1.85f, 2.6f).cost(30)
                .fx(F.draw(x -> {
                    int n = x.lite ? 6 : 10;
                    for (int i = 0; i < n; i++) {
                        double a = i * Math.PI * 2 / n;
                        Vec3d c = hp(x, Math.cos(a) * 0.29, 0.52, Math.sin(a) * 0.29);
                        if (x.part(1)) x.c.sprite("leaf", false, hp(x, Math.cos(a + 0.3) * 0.3, 0.5, Math.sin(a + 0.3) * 0.3), 0.05f * x.sz(), (float) a, solid(x, 0xFF3E9E44));
                        for (int k = 0; k < 5; k++) {
                            double pa = k * Math.PI * 2 / 5;
                            Vec3d off = x.c.camRight().multiply(Math.cos(pa) * 0.03 * x.sz()).add(x.c.camUp().multiply(Math.sin(pa) * 0.03 * x.sz()));
                            x.c.sprite("petal", false, c.add(off), 0.03f * x.sz(), (float) (pa - Math.PI / 2), x.col(i / (float) n));
                        }
                        x.c.sprite("orb", false, c, 0.015f * x.sz(), 0, solid(x, 0xFFFFD23F));
                    }
                })).tags("nature");
        Catalog.def("head_headphones", "Headphones", Cat.HEAD).desc("Big gamer headphones with glowing LEDs").rarity(Rarity.RARE).slot("headphones").uses(W).colors(0xFF222225, 0xFF39E1FF)
                .variants(new Variant("White", 0xFFF2F2F2, 0xFFFF5FA2), new Variant("KRIVETKA", 0xFF222225, 0xFFFF6A3D)).parts("Band", "Cups", "LEDs").focus(1.75f, 2.4f).cost(30)
                .fx(F.draw(x -> {
                    int c1 = solid(x, x.p.c1);
                    if (x.part(0)) for (int i = 0; i < 7; i++) {
                        double a0 = Math.PI * i / 7, a1 = Math.PI * (i + 1) / 7;
                        Vec3d p0 = hp(x, Math.cos(a0) * 0.29, 0.3 + Math.sin(a0) * 0.27, 0), p1 = hp(x, Math.cos(a1) * 0.29, 0.3 + Math.sin(a1) * 0.27, 0);
                        Vec3d d = p1.subtract(p0);
                        Vec3d n = d.crossProduct(x.f.hf).normalize();
                        x.c.box(p0.add(p1).multiply(0.5), d.multiply(0.55), n.multiply(0.025 * x.sz()), x.f.hf.multiply(0.05 * x.sz()), c1);
                    }
                    for (int sd = -1; sd <= 1; sd += 2) {
                        Vec3d cc = hp(x, sd * 0.29, 0.22, 0);
                        if (x.part(1)) x.c.cylinder(cc.subtract(x.f.hr.multiply(sd * 0.02)), cc.add(x.f.hr.multiply(sd * 0.07 * x.sz())), x.f.hu, x.f.hf, 0.12 * x.sz(), x.segs(12), c1, c1);
                        if (x.part(2)) { Vec3d led = cc.add(x.f.hr.multiply(sd * 0.075 * x.sz())); x.c.disc("ring_glow", true, led, x.f.hu, x.f.hf, 0.09f * x.sz(), x.t(), x.col(1)); }
                    }
                })).tags("music", "gamer");
        Catalog.def("head_antennae", "Shrimp Antennae", Cat.HEAD).desc("KRIVETKA exclusive: long swaying shrimp antennae with glowing tips").krivetka().slot("ears").uses(W | P_SPEED).colors(0xFFFF8A5B, 0xFFFFD23F)
                .variants(GOLD, OCEAN, VOID).parts("Antennae", "Glow tips").focus(2.0f, 1.8f).cost(10)
                .fx(F.draw(x -> {
                    for (int sd = -1; sd <= 1; sd += 2) {
                        Vec3d prev = hp(x, sd * 0.09, 0.5, 0.18);
                        for (int k = 1; k <= 8; k++) {
                            double kk = k / 8.0;
                            double sway = Math.sin(x.t() * 2.5 + kk * 3 + sd) * 0.08 * kk;
                            Vec3d p = hp(x, sd * (0.09 + kk * 0.28) + sway, 0.5 + kk * 0.55 - kk * kk * 0.2, 0.18 + kk * 0.35 - kk * kk * 0.5);
                            x.c.line("beam", false, prev, p, 0.014f * x.sz() * (float) (1 - kk * 0.6), x.col((float) kk), x.col((float) kk));
                            prev = p;
                        }
                        if (x.part(1)) { x.c.sprite("orb", true, prev, 0.03f * x.sz(), 0, x.col(1)); x.glow(prev, 0.09f * x.sz(), x.col(1, 0.6f)); }
                    }
                })).tags("shrimp", "krivetka");
        Catalog.def("head_shrimphat", "Shrimp Hat", Cat.HEAD).desc("KRIVETKA exclusive: a plump 3D shrimp sits on your head").krivetka().slot("hat").uses(W | P_SPEED).colors(0xFFFF7A4D, 0xFFE0203A).glow(false)
                .variants(GOLD, new Variant("Cooked", 0xFFFF9A6A, 0xFFFFE0C8), OCEAN).parts("Shrimp").focus(1.95f, 2.0f).cost(40)
                .fx(F.draw(x -> shrimp(x, hp(x, 0, 0.72, -0.02), x.f.hf, x.f.hu, x.f.hr, 1.25 * x.sz(), solid(x, x.p.c1), solid(x, x.p.c2), x.t(), x.add())))
                .tags("shrimp", "krivetka");

        // ================================================================== MASKS & DECOR
        Catalog.def("face_sunglasses", "Sunglasses", Cat.FACE).desc("Cool dark shades with a glint").slot("eyes").uses(W).colors(0xFF101014, 0xFFFFFFFF).glow(false)
                .variants(new Variant("Gold frame", 0xFF101014, 0xFFFFC94A), new Variant("Pink", 0xFFFF5FA2, 0xFFFFFFFF)).parts("Lenses", "Frame", "Glint").focus(1.75f, 3.2f).cost(15)
                .fx(F.draw(x -> {
                    int lens = solid(x, x.p.c1), frame = solid(x, ColorUtil.lerp(x.p.c1, 0xFF404048, 0.6f));
                    for (int sd = -1; sd <= 1; sd += 2) {
                        if (x.part(0)) hbox(x, fp(x, sd * 0.125, 0.22, 0.27), 0.095, 0.055, 0.012, lens);
                        if (x.part(1)) hbox(x, fp(x, sd * 0.262, 0.25, 0.13), 0.012, 0.012, 0.14, frame);
                        if (x.part(2)) x.c.line("beam", true, fp(x, sd * 0.125 - 0.05, 0.25, 0.285), fp(x, sd * 0.125 + 0.02, 0.2, 0.285), 0.006f, ColorUtil.mulAlpha(x.p.c2, 0.6f), ColorUtil.mulAlpha(x.p.c2, 0.1f));
                    }
                    if (x.part(1)) hbox(x, fp(x, 0, 0.24, 0.27), 0.04, 0.012, 0.01, frame);
                })).tags("glasses", "cool");
        Catalog.def("face_pixelshades", "Pixel Shades", Cat.FACE).desc("Deal with it.").slot("eyes").uses(W).colors(0xFF050505, 0xFFFFFFFF).glow(false).parts("Shades").focus(1.75f, 3.2f).cost(20)
                .fx(F.draw(x -> {
                    int c = solid(x, x.p.c1);
                    hbox(x, fp(x, 0, 0.27, 0.27), 0.27, 0.03, 0.012, c);
                    for (int sd = -1; sd <= 1; sd += 2) { hbox(x, fp(x, sd * 0.13, 0.21, 0.27), 0.11, 0.035, 0.012, c); hbox(x, fp(x, sd * 0.15, 0.16, 0.27), 0.07, 0.03, 0.012, c); }
                    hbox(x, fp(x, -0.17, 0.22, 0.285), 0.02, 0.02, 0.003, solid(x, x.p.c2));
                    hbox(x, fp(x, 0.09, 0.22, 0.285), 0.02, 0.02, 0.003, solid(x, x.p.c2));
                })).tags("glasses", "meme");
        Catalog.def("face_visor", "Cyber Visor", Cat.FACE).desc("A glowing sci-fi visor with a scan line").rarity(Rarity.EPIC).slot("eyes").uses(W | P_SPEED).colors(0xFF00FFE0, 0xFFFF2EC8)
                .variants(FIRE, KRIVETKA, TOXIC, GOLD).parts("Visor", "Scanline", "Frame").focus(1.75f, 3.0f).cost(15)
                .fx(F.draw(x -> {
                    if (x.part(2)) for (int sd = -1; sd <= 1; sd += 2) hbox(x, fp(x, sd * 0.265, 0.23, 0.1), 0.012, 0.06, 0.16, solid(x, 0xFF222228));
                    if (x.part(0)) { hbox(x, fp(x, 0, 0.23, 0.266), 0.27, 0.06, 0.01, ColorUtil.withAlpha(x.col(0), Math.round(200 * x.p.opacity))); x.c.plane("beam", true, fp(x, 0, 0.23, 0.28), x.f.hr.multiply(0.3 * x.sz()), x.f.hu.multiply(0.09 * x.sz()), x.col(0, 0.6f * x.in())); }
                    if (x.part(1)) { double k = (x.t() * 0.8) % 1.0; double y = 0.18 + k * 0.1; x.c.line("beam", true, fp(x, -0.27, y, 0.28), fp(x, 0.27, y, 0.28), 0.008f, x.col(1), x.col(1)); }
                })).tags("cyber", "neon");
        Catalog.def("face_eyes", "Glowing Eyes", Cat.FACE).desc("Your eyes burn with light").rarity(Rarity.RARE).slot("eyes").uses(W | P_INT).colors(0xFFFF2E2E, 0xFFFFB347)
                .variants(new Variant("Ender", 0xFFD58CFF, 0xFF7A2CFF), ICE, TOXIC, GOLD, KRIVETKA).parts("Eyes", "Flare").focus(1.75f, 3.2f).cost(10)
                .fx(F.draw(x -> {
                    float pulse = (float) (0.85 + 0.15 * Math.sin(x.t() * 3)) * x.in();
                    for (int sd = -1; sd <= 1; sd += 2) {
                        Vec3d e = fp(x, sd * 0.125, 0.22, 0.27);
                        x.c.sprite("orb", true, e, 0.04f * x.sz(), 0, x.col(0, pulse));
                        x.glow(e, 0.12f * x.sz(), x.col(1, 0.5f * pulse));
                        if (x.part(1)) x.c.line("beam", true, e.subtract(x.f.hr.multiply(0.12 * x.sz())), e.add(x.f.hr.multiply(0.12 * x.sz())), 0.01f, x.col(0, 0), x.col(0, 0.6f * pulse));
                    }
                })).tags("demon", "creepy");
        Catalog.def("face_monocle", "Monocle", Cat.FACE).desc("Rather distinguished, old chap").slot("eyes").uses(W).colors(0xFFFFC94A, 0xFFBFE8FF).glow(false)
                .variants(new Variant("Silver", 0xFFE6E9F0, 0xFFBFE8FF)).parts("Glass", "Chain").focus(1.6f, 2.6f).cost(15)
                .fx(F.draw(x -> {
                    Vec3d c = fp(x, -0.125, 0.22, 0.272);
                    x.c.ring(false, c, x.f.hr, x.f.hu, 0.07 * x.sz(), 0.008f, 16, 0, k -> solid(x, x.p.c1));
                    x.c.disc("orb", false, c, x.f.hr, x.f.hu, 0.065f * x.sz(), 0, ColorUtil.withAlpha(x.p.c2, 60));
                    if (x.part(1)) {
                        Vec3d prev = c.add(x.f.hu.multiply(-0.07 * x.sz()));
                        Vec3d end = x.at(-0.18, 1.3, 0.13);
                        for (int i = 1; i <= 6; i++) { double k = i / 6.0; Vec3d p = prev.add(end.subtract(c).multiply(1 / 6.0)).add(0, -Math.sin(k * Math.PI) * 0.02, 0); x.c.line("beam", false, prev, p, 0.005f, solid(x, x.p.c1), solid(x, x.p.c1)); prev = p; }
                    }
                })).tags("fancy");
        Catalog.def("face_ninja", "Ninja Mask", Cat.FACE).desc("A face mask with flowing tails").rarity(Rarity.RARE).slot("mask").uses(W | P_SPEED).colors(0xFF1C1C22, 0xFFB0101E).glow(false)
                .variants(new Variant("Red", 0xFFB0101E, 0xFF1C1C22), new Variant("White", 0xFFF2F2F2, 0xFF39A1FF), new Variant("KRIVETKA", 0xFFFF6A3D, 0xFF1C1C22)).parts("Mask", "Headband", "Tails").focus(1.6f, 2.3f).cost(25)
                .fx(F.draw(x -> {
                    int c1 = solid(x, x.p.c1), c2 = solid(x, x.p.c2);
                    if (x.part(0)) x.c.box(x.head(0, 0.1, 0), x.f.hr.multiply(0.265), x.f.hu.multiply(0.1), x.f.hf.multiply(0.265), c1);
                    if (x.part(1)) x.c.box(x.head(0, 0.37, 0), x.f.hr.multiply(0.268), x.f.hu.multiply(0.04), x.f.hf.multiply(0.268), c2);
                    if (x.part(2)) for (int sd = -1; sd <= 1; sd += 2) {
                        Vec3d prev = x.head(sd * 0.05, 0.37, -0.27);
                        for (int i = 1; i <= 6; i++) {
                            double k = i / 6.0;
                            Vec3d p = prev.add(x.f.f.multiply(-0.07)).add(0, -0.05 + Math.sin(x.t() * 5 - i + sd) * 0.03, 0).add(x.f.r.multiply(sd * 0.02));
                            x.c.line("beam", false, prev, p, 0.03f * (float) (1 - k * 0.5), c2, c2);
                            prev = p;
                        }
                    }
                }));
        Catalog.def("face_bowtie", "Bow Tie", Cat.FACE).desc("A dapper bow tie").slot("neck").uses(W).colors(0xFFB0101E, 0xFF5A0008).glow(false)
                .variants(new Variant("Black", 0xFF1C1C22, 0xFF000000), new Variant("Gold", 0xFFFFC94A, 0xFFB8860B), new Variant("Polka", 0xFF2F6FD8, 0xFF1A3A8A)).parts("Bow").focus(1.4f, 3.0f).cost(5)
                .fx(F.draw(x -> {
                    int c = solid(x, x.p.c1), k = solid(x, x.p.c2);
                    double s = x.sz();
                    Vec3d o = x.at(0, 1.42, 0.135);
                    for (int sd = -1; sd <= 1; sd += 2) x.c.tri("white", false, o, o.add(x.f.dir(sd * 0.13 * s, 0.06 * s, 0.01)), o.add(x.f.dir(sd * 0.13 * s, -0.06 * s, 0.01)), c, c, c);
                    x.c.box(o.add(x.f.f.multiply(0.012)), x.f.r.multiply(0.025 * s), x.f.u.multiply(0.03 * s), x.f.f.multiply(0.012), k);
                })).tags("fancy");
        Catalog.def("face_scarf", "Scarf", Cat.FACE).desc("A warm scarf with a tail blowing in the wind").slot("neck").uses(W | P_SPEED).colors(0xFFE0203A, 0xFFFFFFFF).glow(false)
                .variants(new Variant("Winter", 0xFF2F6FD8, 0xFFFFFFFF), new Variant("KRIVETKA", 0xFFFF6A3D, 0xFFE0203A), new Variant("Forest", 0xFF2F9E44, 0xFFFFD23F)).parts("Scarf", "Tail").focus(1.4f, 2.4f).cost(20)
                .fx(F.draw(x -> {
                    int c1 = solid(x, x.p.c1), c2 = solid(x, x.p.c2);
                    x.c.box(x.at(0, 1.46, 0), x.f.r.multiply(0.27), x.f.u.multiply(0.06), x.f.f.multiply(0.16), c1);
                    x.c.box(x.at(0, 1.46, 0), x.f.r.multiply(0.272), x.f.u.multiply(0.015), x.f.f.multiply(0.162), c2);
                    if (x.part(1)) {
                        Vec3d prev = x.at(0.15, 1.44, -0.16);
                        double wind = x.f.moving ? 0.09 : 0.03;
                        for (int i = 1; i <= 7; i++) {
                            double k = i / 7.0;
                            Vec3d p = prev.add(x.f.f.multiply(-wind)).add(0, -0.08 + wind * 0.5, 0).add(x.f.r.multiply(Math.sin(x.t() * 5 - i) * 0.02));
                            x.c.line("beam", false, prev, p, 0.06f, i % 2 == 0 ? c2 : c1, i % 2 == 0 ? c2 : c1);
                            prev = p;
                        }
                    }
                })).tags("winter");
        Catalog.def("face_backpack", "Adventure Backpack", Cat.FACE).desc("A sturdy backpack with straps").slot("back").uses(W).colors(0xFF8A5A2B, 0xFF3A2414).glow(false)
                .variants(new Variant("Blue", 0xFF2F6FD8, 0xFF1A3A8A), new Variant("Military", 0xFF4F5A3A, 0xFF2A301E), new Variant("KRIVETKA", 0xFFFF6A3D, 0xFF8A1A1A)).parts("Bag", "Flap", "Straps").focus(1.1f, 1.6f).cost(25)
                .fx(F.draw(x -> {
                    int c1 = solid(x, x.p.c1), c2 = solid(x, x.p.c2);
                    double s = x.sz();
                    if (x.part(0)) x.c.box(x.at(0, 1.05, -0.24 - 0.02 * s), x.f.r.multiply(0.2 * s), x.f.u.multiply(0.26 * s), x.f.f.multiply(0.1 * s), c1);
                    if (x.part(1)) x.c.box(x.at(0, 1.22, -0.25 - 0.04 * s), x.f.r.multiply(0.205 * s), x.f.u.multiply(0.1 * s), x.f.f.multiply(0.09 * s), c2);
                    if (x.part(2)) for (int sd = -1; sd <= 1; sd += 2) x.c.box(x.at(sd * 0.14, 1.15, 0.13), x.f.r.multiply(0.03), x.f.u.multiply(0.27), x.f.f.multiply(0.008), c2);
                }));
        Catalog.def("face_jetpack", "Jetpack", Cat.FACE).desc("Twin-tank jetpack, blasts flames when you fly or jump").rarity(Rarity.EPIC).slot("back").uses(W | P_RATE).colors(0xFFB0B8C8, 0xFFFF7A3D)
                .variants(new Variant("Gold", 0xFFFFC94A, 0xFF39E1FF), new Variant("Stealth", 0xFF2A2A30, 0xFF00FFE0)).parts("Tanks", "Flames").focus(1.0f, 1.5f).cost(35)
                .fx(F.of(x -> {
                    int c1 = solid(x, x.p.c1);
                    for (int sd = -1; sd <= 1; sd += 2) {
                        Vec3d b = x.at(sd * 0.11, 0.85, -0.25), t = x.at(sd * 0.11, 1.38, -0.25);
                        x.c.cylinder(b, t, x.f.r, x.f.f, 0.085 * x.sz(), x.segs(10), c1, ColorUtil.lerp(c1, 0xFFFFFFFF, 0.2f));
                        x.c.cone(b, b.subtract(0, 0.09, 0), x.f.r, x.f.f, 0.06 * x.sz(), 8, solid(x, 0xFF3A3A44), solid(x, 0xFF3A3A44), false);
                        if (x.part(1) && (x.f.fly || !x.f.ground || x.f.gui)) x.glow(b.subtract(0, 0.15, 0), 0.15f, x.col(1, 0.6f));
                    }
                }, x -> {
                    if (!x.part(1)) return;
                    boolean boost = x.f.fly || !x.f.ground || x.f.gui;
                    for (int sd = -1; sd <= 1; sd += 2) for (int i = x.count(boost ? 1.2 : 0.15); i > 0; i--)
                        x.emit("flame", x.at(sd * 0.11, 0.74, -0.25), Ctx.gauss() * 0.005, -0.08, Ctx.gauss() * 0.005, 8, 0.07f, x.col((float) Ctx.rnd() * 0.5f + 0.5f)).phys(0, 0.9f).add(true);
                })).tags("fly");
        Catalog.def("face_clownnose", "Clown Nose", Cat.FACE).desc("Honk!").slot("nose").uses(W).colors(0xFFE0203A, 0xFFFFFFFF).glow(false).parts("Nose").focus(1.7f, 3.2f).cost(2)
                .fx(F.draw(x -> { Vec3d n = fp(x, 0, 0.12, 0.3); x.c.sprite("orb", false, n, 0.06f * x.sz(), 0, solid(x, x.p.c1)); x.c.sprite("orb", false, n.add(x.c.camUp().multiply(0.02)).subtract(x.c.camRight().multiply(0.02)), 0.015f * x.sz(), 0, solid(x, x.p.c2)); })).tags("funny");
        Catalog.def("face_mustache", "Mustache", Cat.FACE).desc("A magnificent curly mustache").slot("nose").uses(W).colors(0xFF3A2414, 0xFF1C1C22).glow(false)
                .variants(new Variant("Blonde", 0xFFD8B98A, 0xFF8A6A4A), new Variant("Grey", 0xFFB0B0B8, 0xFF606070)).parts("Mustache").focus(1.7f, 3.2f).cost(6)
                .fx(F.draw(x -> {
                    int c = solid(x, x.p.c1);
                    hbox(x, fp(x, 0, 0.1, 0.27), 0.1, 0.025, 0.012, c);
                    for (int sd = -1; sd <= 1; sd += 2) { hbox(x, fp(x, sd * 0.13, 0.12, 0.27), 0.035, 0.02, 0.012, c); hbox(x, fp(x, sd * 0.165, 0.15, 0.27), 0.015, 0.025, 0.012, c); }
                })).tags("funny", "fancy");
        Catalog.def("face_shrimppack", "Shrimp Plush Backpack", Cat.FACE).desc("KRIVETKA exclusive: a huggable shrimp rides on your back").krivetka().slot("back").uses(W | P_SPEED).colors(0xFFFF7A4D, 0xFFE0203A).glow(false)
                .variants(GOLD, OCEAN, new Variant("Pastel", 0xFFFFB3A0, 0xFFFF7A9A)).parts("Shrimp").focus(1.1f, 1.5f).cost(40)
                .fx(F.draw(x -> shrimp(x, x.at(0, 1.05, -0.38), x.f.u, x.f.f.negate(), x.f.r.negate(), 1.7 * x.sz(), solid(x, x.p.c1), solid(x, x.p.c2), x.t(), x.add())))
                .tags("shrimp", "krivetka");

        // ================================================================== CAPES
        Object[][] capes = {
                {"krivetka", "KRIVETKA Classic", "The original orange-red KRIVETKA cape", Rarity.KRIVETKA},
                {"midnight", "Midnight", "Deep night blue with stars", Rarity.RARE}, {"aurora", "Aurora", "Northern lights gradient", Rarity.EPIC},
                {"crimson", "Crimson", "Rich dark red", Rarity.COMMON}, {"frost", "Frost", "Icy blue and white", Rarity.RARE}, {"royal", "Royal", "Purple and gold", Rarity.EPIC},
                {"ember", "Ember", "Glowing embers on hot orange", Rarity.RARE}, {"ocean", "Ocean", "Waves of blue", Rarity.RARE}, {"galaxy", "Galaxy", "Purple space full of stars", Rarity.EPIC},
                {"sakura", "Sakura", "Pink blossoms", Rarity.RARE}, {"emerald", "Emerald", "Green gemstone pattern", Rarity.RARE}, {"neon", "Neon Grid", "Cyan synthwave grid", Rarity.EPIC},
                {"sunset", "Sunset", "Gold to magenta", Rarity.COMMON}, {"void", "Void", "Black with violet sparks", Rarity.EPIC}, {"gold", "Golden", "Shiny gold stripes", Rarity.LEGENDARY},
                {"shrimp", "Shrimp Emblem", "KRIVETKA exclusive: the shrimp emblem on orange-red", Rarity.KRIVETKA}, {"krivetka_neon", "KRIVETKA Noir", "KRIVETKA exclusive: neon shrimp on black", Rarity.KRIVETKA}};
        for (Object[] c : capes) {
            CosmeticDef d = Catalog.def("cape_" + c[0], (String) c[1] + " Cape", Cat.CAPES).desc((String) c[2]).rarity((Rarity) c[3]).slot("cape").uses(0).parts().focus(1.0f, 1.3f).cost(1)
                    .fx(capeFx((String) c[0], 0));
            d.cape = (String) c[0];
            if (c[3] == Rarity.KRIVETKA) d.krivetka();
        }
        Object[][] anim = {{"anim_flame", "Living Flame Cape", "Animated: flowing fire", Rarity.LEGENDARY}, {"anim_galaxy", "Cosmic Cape", "Animated: drifting nebula", Rarity.LEGENDARY},
                {"anim_krivetka", "KRIVETKA Wave Cape", "KRIVETKA exclusive, animated: the shrimp swims on rolling waves", Rarity.KRIVETKA}};
        for (Object[] c : anim) {
            CosmeticDef d = Catalog.def("cape_" + c[0], (String) c[1], Cat.CAPES).desc((String) c[2]).rarity((Rarity) c[3]).slot("cape").uses(P_SPEED).parts().focus(1.0f, 1.3f).cost(1)
                    .fx(capeFx((String) c[0], 8));
            d.cape = (String) c[0]; d.capeFrames = 8;
            if (c[3] == Rarity.KRIVETKA) d.krivetka();
        }
        Catalog.def("cape_custom", "Custom Image Cape", Cat.CAPES).desc("Your own 64x32 cape PNG (pick it in Settings). Only shown to you.").rarity(Rarity.EPIC).slot("cape").uses(0).focus(1.0f, 1.3f).cost(1)
                .fx(capeFx("krivetka", 0)).cape = "custom";

        // ================================================================== HALOS & SYMBOLS
        Catalog.def("halo_classic", "Halo", Cat.HALOS).desc("A softly glowing ring above your head").slot("halo").uses(W | P_SPEED | P_ROT | P_INT).colors(0xFFFFF4C2, 0xFFFFD66B)
                .variants(ICE, ROSE, VOID, KRIVETKA, RAINBOW).parts("Ring", "Glow").focus(2.0f, 2.4f).cost(3)
                .fx(F.draw(x -> {
                    Vec3d c = x.head(0, 0.75 + Math.sin(x.t() * 2) * 0.03, 0);
                    x.c.disc("ring_glow", true, c, x.f.hr, x.f.hf, 0.32f * x.sz(), x.p.angle(x.t(), 0.8), x.col(0, x.in()));
                    if (x.part(1)) x.c.disc("bloom", true, c, x.f.hr, x.f.hf, 0.45f * x.sz(), 0, x.col(1, 0.25f * x.in()));
                })).tags("angel");
        Catalog.def("halo_double", "Double Halo", Cat.HALOS).desc("Two counter-rotating rings").rarity(Rarity.RARE).slot("halo").uses(W | P_SPEED | P_ROT | P_INT).colors(0xFF39E1FF, 0xFFB96CFF)
                .variants(GOLD, FIRE, TOXIC, KRIVETKA).parts("Upper", "Lower").focus(2.0f, 2.2f).cost(4)
                .fx(F.draw(x -> {
                    if (x.part(0)) x.c.disc("ring_glow", true, x.head(0, 0.82 + Math.sin(x.t() * 2) * 0.03, 0), x.f.hr, x.f.hf, 0.3f * x.sz(), x.p.angle(x.t(), 1), x.col(0, x.in()));
                    if (x.part(1)) x.c.disc("ring_glow", true, x.head(0, 0.7 + Math.sin(x.t() * 2 + 1) * 0.03, 0), x.f.hr, x.f.hf, 0.38f * x.sz(), -x.p.angle(x.t(), 1), x.col(1, x.in()));
                }));
        Catalog.def("halo_spiked", "Spiked Halo", Cat.HALOS).desc("A sun-like ring with rays").rarity(Rarity.EPIC).slot("halo").uses(W | P_SPEED | P_ROT | P_INT).colors(0xFFFFD66B, 0xFFFF7A3D)
                .variants(ICE, VOID, ROSE, KRIVETKA).parts("Ring", "Spikes").focus(2.0f, 2.2f).cost(10)
                .fx(F.draw(x -> {
                    Vec3d c = x.head(0, 0.78, 0);
                    double R0 = 0.3 * x.sz(), a = x.p.angle(x.t(), 0.6);
                    x.c.ring(true, c, x.f.hr, x.f.hf, R0, 0.02f * x.sz(), x.segs(28), a, k -> x.col(k));
                    if (x.part(1)) for (int i = 0; i < 12; i++) {
                        double b = a + i * Math.PI / 6;
                        Vec3d d = x.f.hr.multiply(Math.cos(b)).add(x.f.hf.multiply(Math.sin(b)));
                        x.c.line(true, c.add(d.multiply(R0)), c.add(d.multiply(R0 * (i % 2 == 0 ? 1.5 : 1.3))), 0.015f * x.sz(), x.col(i / 12f), x.col(i / 12f, 0));
                    }
                }));
        Catalog.def("halo_demon", "Broken Halo", Cat.HALOS).desc("A cracked crimson halo with small horns").rarity(Rarity.EPIC).slot("halo").uses(W | P_SPEED | P_ROT | P_INT).colors(0xFFFF2E3C, 0xFF5A0008)
                .variants(VOID, SHADOW, TOXIC).parts("Arcs", "Spikes").focus(2.0f, 2.2f).cost(10)
                .fx(F.draw(x -> {
                    Vec3d c = x.head(0, 0.78 + Math.sin(x.t() * 1.5) * 0.02, 0);
                    double R0 = 0.32 * x.sz(), a = x.p.angle(x.t(), 0.4);
                    for (int i = 0; i < 3; i++) x.c.arc(true, c, x.f.hr, x.f.hf, R0, 0.025f * x.sz(), 8, a + i * 2.09, a + i * 2.09 + 1.6, k -> x.col(k));
                    if (x.part(1)) for (int i = 0; i < 3; i++) {
                        double b = a + i * 2.09 + 0.8;
                        Vec3d p = c.add(x.f.hr.multiply(Math.cos(b) * R0)).add(x.f.hf.multiply(Math.sin(b) * R0));
                        x.c.line(true, p, p.add(x.f.hu.multiply(0.12 * x.sz())), 0.02f * x.sz(), x.col(0), x.col(1, 0));
                    }
                })).tags("demon");
        Catalog.def("halo_saint", "Saint Halo", Cat.HALOS).desc("A big radiant disc behind your head, like old paintings").rarity(Rarity.LEGENDARY).slot("halo").uses(W | P_SPEED | P_ROT | P_INT).colors(0xFFFFE6A0, 0xFFFFC94A)
                .variants(ICE, ROSE, KRIVETKA).parts("Disc", "Rays").focus(1.85f, 2.0f).cost(15)
                .fx(F.draw(x -> {
                    Vec3d c = x.head(0, 0.3, -0.38);
                    x.c.disc("ring_glow", true, c, x.f.hr, x.f.hu, 0.45f * x.sz(), 0, x.col(0, x.in()));
                    x.c.disc("bloom", true, c, x.f.hr, x.f.hu, 0.5f * x.sz(), 0, x.col(1, 0.25f * x.in()));
                    if (x.part(1)) for (int i = 0; i < 16; i++) {
                        double b = x.p.angle(x.t(), 0.3) + i * Math.PI / 8;
                        Vec3d d = x.f.hr.multiply(Math.cos(b)).add(x.f.hu.multiply(Math.sin(b)));
                        x.c.line(true, c.add(d.multiply(0.47 * x.sz())), c.add(d.multiply((0.62 + 0.06 * Math.sin(x.t() * 3 + i)) * x.sz())), 0.01f, x.col(0, 0.8f), x.col(0, 0));
                    }
                }));
        Catalog.def("halo_runes", "Rune Halo", Cat.HALOS).desc("Glowing runes circle above your head").rarity(Rarity.RARE).slot("halo").uses(W | P_SPEED | P_ROT).colors(0xFF7AFFD0, 0xFF39A1FF)
                .variants(FIRE, VOID, GOLD, KRIVETKA).parts("Runes", "Ring").focus(2.0f, 2.2f).cost(10)
                .fx(F.draw(x -> {
                    Vec3d c = x.head(0, 0.78, 0);
                    for (int i = 0; i < 8; i++) {
                        double a = x.p.angle(x.t(), 0.9) + i * Math.PI / 4;
                        x.c.atlas("runes", true, c.add(x.f.hr.multiply(Math.cos(a) * 0.36 * x.sz())).add(x.f.hf.multiply(Math.sin(a) * 0.36 * x.sz())), 0.06f * x.sz(), 0, x.col(i / 8f), i, 4, 2);
                    }
                    if (x.part(1)) x.c.disc("ring_glow", true, c, x.f.hr, x.f.hf, 0.36f * x.sz(), 0, x.col(0.5f, 0.4f));
                }));
        Catalog.def("halo_stars", "Star Halo", Cat.HALOS).desc("A circlet of tiny spinning stars").slot("halo").uses(W | P_SPEED | P_ROT).colors(0xFFFFF4C2, 0xFFFFB347)
                .variants(ICE, ROSE, RAINBOW).parts("Stars").focus(2.0f, 2.2f).cost(8)
                .fx(F.draw(x -> {
                    Vec3d c = x.head(0, 0.76, 0);
                    for (int i = 0; i < 7; i++) {
                        double a = x.p.angle(x.t(), 1.2) + i * Math.PI * 2 / 7;
                        x.c.sprite("star", x.add(), c.add(x.f.hr.multiply(Math.cos(a) * 0.3 * x.sz())).add(x.f.hf.multiply(Math.sin(a) * 0.3 * x.sz())).add(0, Math.sin(x.t() * 3 + i) * 0.03, 0), 0.05f * x.sz(), (float) (x.t() * 2 + i), x.col(i / 7f));
                    }
                }));
        Catalog.def("halo_krivetka", "KRIVETKA Halo", Cat.HALOS).desc("KRIVETKA exclusive: an orange-red halo with orbiting shrimps").krivetka().slot("halo").uses(W | P_SPEED | P_ROT | P_INT).colors(0xFFFF8A3D, 0xFFE0203A)
                .variants(GOLD, OCEAN, VOID).parts("Ring", "Shrimps", "Glow").focus(2.0f, 2.2f).cost(10)
                .fx(F.draw(x -> {
                    Vec3d c = x.head(0, 0.78 + Math.sin(x.t() * 2) * 0.03, 0);
                    if (x.part(0)) x.c.disc("ring_glow", true, c, x.f.hr, x.f.hf, 0.33f * x.sz(), 0, x.col(0, x.in()));
                    if (x.part(2)) x.c.disc("bloom", true, c, x.f.hr, x.f.hf, 0.5f * x.sz(), 0, x.col(1, 0.3f * x.in()));
                    if (x.part(1)) for (int i = 0; i < 3; i++) {
                        double a = x.p.angle(x.t(), 1.3) + i * 2.09;
                        x.c.sprite("shrimp", false, c.add(x.f.hr.multiply(Math.cos(a) * 0.33 * x.sz())).add(x.f.hf.multiply(Math.sin(a) * 0.33 * x.sz())).add(0, 0.04, 0), 0.08f * x.sz(), 0, x.col(i / 3f));
                    }
                })).tags("shrimp", "krivetka");
        String[][] sym = {{"star", "Floating Star", "0"}, {"heart", "Floating Heart", "1"}, {"crown", "Crown Icon", "2"}, {"diamond", "Diamond", "4"},
                {"quest", "Quest Marker", "5"}, {"note", "Music Note", "6"}, {"bolt", "Lightning Sign", "7"}};
        int[][] symCol = {{0xFFFFE05A, 0xFFFFB347}, {0xFFFF5F8F, 0xFFFFB3C9}, {0xFFFFC94A, 0xFFFFE6A0}, {0xFF7FF3FF, 0xFF3A8CFF}, {0xFFFFD23F, 0xFFFF7A3D}, {0xFF7AE0FF, 0xFFFF7AB6}, {0xFFB6F0FF, 0xFFFFE05A}};
        for (int i = 0; i < sym.length; i++) {
            Catalog.def("sym_" + sym[i][0], sym[i][1], Cat.HALOS).desc("A glowing symbol bobbing above your head").slot("symbol").uses(W | P_SPEED | P_INT | P_ROT).colors(symCol[i][0], symCol[i][1])
                    .variants(FIRE, ICE, VOID, RAINBOW, KRIVETKA).parts("Symbol", "Glow").focus(2.2f, 2.4f).cost(2).fx(symbol(Integer.parseInt(sym[i][2])));
        }
        Catalog.def("sym_shrimp", "Shrimp Sign", Cat.HALOS).desc("KRIVETKA exclusive: the shrimp emblem floats above your head").krivetka().slot("symbol").uses(W | P_SPEED | P_INT | P_ROT).colors(0xFFFF8A3D, 0xFFE0203A)
                .variants(GOLD, OCEAN).parts("Symbol", "Glow").focus(2.2f, 2.4f).cost(2).fx(symbol(3)).tags("shrimp", "krivetka");
    }
}
