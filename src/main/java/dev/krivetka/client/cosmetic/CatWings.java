package dev.krivetka.client.cosmetic;

import static dev.krivetka.client.cosmetic.CosParams.*;
import static dev.krivetka.client.cosmetic.CosmeticDef.*;

import dev.krivetka.client.cosmetic.CosmeticDef.Cat;
import dev.krivetka.client.cosmetic.CosmeticDef.Rarity;
import dev.krivetka.client.util.ColorUtil;
import net.minecraft.util.math.Vec3d;

/** Wings: one parametric wing engine with many shapes (feathers, membranes, lobes, energy, plates, pixels, bones, ribbons, coral). */
final class CatWings {
    private CatWings() {}

    enum Type { FEATHER, MEMBRANE, LOBES, LINES, PLATES, PIXEL, BONES, RIBBON, CORAL }

    static final class Style {
        Type type = Type.FEATHER;
        String tex = "feather", ptex;
        int blades = 9, layers = 2;
        double a0 = -50, a1 = 62, peak = 20, len = 1.0, width = 0.16, amp = 0.32, rate = 0.55, fold = 0.42, prate = 0;
        boolean additiveBody, flicker;
        float palStep = 0.06f;
        int pairs = 1;
        Style(Type t) { type = t; }
        Style tex(String t) { tex = t; return this; }
        Style blades(int n, int layers) { blades = n; this.layers = layers; return this; }
        Style angles(double a0, double a1, double peak) { this.a0 = a0; this.a1 = a1; this.peak = peak; return this; }
        Style len(double l) { len = l; return this; }
        Style width(double w) { width = w; return this; }
        Style flap(double amp, double rate, double fold) { this.amp = amp; this.rate = rate; this.fold = fold; return this; }
        Style particles(String tex, double rate) { ptex = tex; prate = rate; return this; }
        Style glowBody() { additiveBody = true; return this; }
        Style flicker() { flicker = true; return this; }
        Style pairs(int p) { pairs = p; return this; }
    }

    /** Wing plane basis for one side. */
    private static final class Plane {
        Vec3d B, S, U, back;
        double scale;
        Vec3d p(double thetaDeg, double l) {
            double th = Math.toRadians(thetaDeg);
            double L = l * scale;
            return B.add(S.multiply(Math.cos(th) * L)).add(U.multiply(Math.sin(th) * L)).add(back.multiply(L * L * 0.12));
        }
        Vec3d perp(double thetaDeg) { double th = Math.toRadians(thetaDeg); return S.multiply(-Math.sin(th)).add(U.multiply(Math.cos(th))); }
    }

    private static Plane plane(Ctx x, Style st, int side, double scaleMul, double yOff, double angleOff) {
        Frame f = x.f;
        double t = x.t();
        boolean spread = f.glide || f.fly;
        double phase = x.p.speed == 0 ? 0 : Math.sin(t * Math.PI * 2 * st.rate);
        if (st.flicker) phase = Math.sin(t * Math.PI * 2 * st.rate * 3);
        double phi = (spread ? 0.08 : st.fold) + st.amp * phase * (spread ? 0.6 : 1);
        Plane pl = new Plane();
        pl.B = x.at(side * 0.08, (f.sneak ? 1.12 : 1.3) + yOff, f.sneak ? -0.3 : -0.16);
        Vec3d S = f.r.multiply(side * Math.cos(phi)).subtract(f.f.multiply(Math.sin(phi)));
        double tilt = Math.toRadians(angleOff);
        pl.S = S.multiply(Math.cos(tilt)).add(f.u.multiply(Math.sin(tilt)));
        pl.U = f.u.multiply(Math.cos(tilt)).subtract(S.multiply(Math.sin(tilt))).subtract(f.f.multiply(0.12)).normalize();
        pl.back = f.f.negate();
        pl.scale = x.sz() * st.len * scaleMul;
        return pl;
    }

    static Fx wings(Style st) {
        return new Fx() {
            @Override public void draw(Ctx x) {
                for (int pr = 0; pr < st.pairs; pr++) {
                    double sc = st.pairs == 1 ? 1 : new double[]{1.0, 0.7, 0.55}[pr];
                    double yo = st.pairs == 1 ? 0 : new double[]{0, 0.32, -0.32}[pr];
                    double ao = st.pairs == 1 ? 0 : new double[]{0, 28, -30}[pr];
                    for (int side = -1; side <= 1; side += 2) one(x, st, plane(x, st, side, sc, yo, ao), side);
                }
            }
            @Override public void tick(Ctx x) {
                if (st.ptex == null || !x.part(2)) return;
                int n = x.count(st.prate);
                for (int i = 0; i < n; i++) {
                    int side = Ctx.RND.nextBoolean() ? 1 : -1;
                    Plane pl = plane(x, st, side, 1, 0, 0);
                    Vec3d p = pl.p(Ctx.rnd(st.a0, st.a1), Ctx.rnd(0.3, 1.0));
                    CParticle q = x.emit(st.ptex, p, Ctx.gauss() * 0.01, -0.01 + Ctx.rnd() * 0.02, Ctx.gauss() * 0.01, 20 + Ctx.RND.nextInt(20), 0.05f * x.sz() + (float) Ctx.rnd() * 0.04f, x.col((float) Ctx.rnd()));
                    switch (st.ptex) {
                        case "snow", "leaf", "petal", "feather" -> q.phys(0.002f, 0.95f).spin((float) Ctx.gauss() * 0.1f).wander(0.004f);
                        case "flame", "ember" -> { q.vy = 0.03 + Ctx.rnd() * 0.02; q.phys(-0.001f, 0.94f); }
                        case "bubble" -> { q.vy = 0.02; q.phys(-0.0015f, 0.95f).wander(0.006f); }
                        default -> q.twinkle().wander(0.003f);
                    }
                }
            }
        };
    }

    private static void one(Ctx x, Style st, Plane pl, int side) {
        Canvas c = x.c;
        boolean add = x.add();
        int n = st.blades;
        switch (st.type) {
            case FEATHER, LOBES -> {
                if (st.type == Type.LOBES) {
                    lobe(x, pl, 35, 1.0, 0.44, st.tex, 0f, st.additiveBody || add);
                    lobe(x, pl, -38, 0.72, 0.36, st.tex, 0.5f, st.additiveBody || add);
                    if (x.part(1)) { c.sprite("bloom", true, pl.p(35, 0.6), 0.25f * x.sz(), 0, x.col(0, 0.35f * x.in())); }
                    return;
                }
                for (int l = 0; l < st.layers; l++) {
                    double lenMul = 1 - 0.3 * l, rootOff = 0.04 + 0.05 * l;
                    for (int i = 0; i < n; i++) {
                        double k = n == 1 ? 0.5 : i / (double) (n - 1);
                        double th = st.a0 + (st.a1 - st.a0) * k;
                        double d = (th - st.peak) / Math.max(1, (st.a1 - st.a0));
                        double L = (1 - 1.6 * d * d) * lenMul;
                        if (L <= 0.05) continue;
                        Vec3d root = pl.p(th * 0.6 + 20, rootOff), tip = pl.p(th, L);
                        Vec3d P = pl.perp(th);
                        double w0 = st.width * 0.35 * pl.scale, w1 = st.width * pl.scale * (0.7 + 0.3 * L);
                        int col = x.col((float) (k * 0.7 + l * 0.2), l == 0 ? 0.95f : 0.85f);
                        int colRoot = ColorUtil.lerp(col, x.col(1f), 0.3f);
                        c.quad(st.tex, st.additiveBody || (add && l == 0 && st.tex.equals("shard")), root.subtract(P.multiply(w0)), tip.subtract(P.multiply(w1)), tip.add(P.multiply(w1)), root.add(P.multiply(w0)),
                                colRoot, col, col, colRoot);
                        if (x.part(1) && l == 0 && add && i % 2 == 0) c.sprite("bloom", true, tip, (float) (0.12 * pl.scale) * x.in(), 0, x.col((float) k, 0.4f));
                    }
                }
            }
            case LINES -> {
                for (int i = 0; i < n; i++) {
                    double k = i / (double) (n - 1);
                    double th = st.a0 + (st.a1 - st.a0) * k;
                    double d = (th - st.peak) / Math.max(1, (st.a1 - st.a0));
                    double L = 1 - 1.5 * d * d;
                    float fl = st.flicker ? (float) (0.7 + 0.3 * Math.sin(x.time * 20 + i)) : 1f;
                    Vec3d root = pl.p(th * 0.5 + 20, 0.05), tip = pl.p(th, L);
                    int col = x.col((float) k, fl);
                    c.line("beam", true, root, tip, 0.03f * x.sz(), ColorUtil.mulAlpha(col, 0.4f), col);
                    if (x.part(1)) c.sprite("bloom", true, tip, 0.1f * x.sz() * x.in(), 0, ColorUtil.mulAlpha(col, 0.6f));
                    if (i > 0) {
                        double th0 = st.a0 + (st.a1 - st.a0) * (i - 1) / (double) (n - 1);
                        double d0 = (th0 - st.peak) / Math.max(1, (st.a1 - st.a0));
                        c.line("beam", true, pl.p(th0, 1 - 1.5 * d0 * d0), tip, 0.02f * x.sz(), col, col);
                    }
                }
                if (st.tex != null && x.part(0)) {
                    for (int i = 0; i < n; i += 2) {
                        double k = i / (double) (n - 1), th = st.a0 + (st.a1 - st.a0) * k;
                        double d = (th - st.peak) / Math.max(1, (st.a1 - st.a0));
                        Vec3d root = pl.p(th * 0.5 + 20, 0.05), tip = pl.p(th, 1 - 1.5 * d * d);
                        Vec3d P = pl.perp(th).multiply(st.width * pl.scale);
                        c.quad(st.tex, true, root, tip.subtract(P), tip.add(P), root, x.col((float) k, 0.25f * x.in()), x.col((float) k, 0.25f * x.in()), x.col((float) k, 0.25f * x.in()), x.col((float) k, 0.25f * x.in()));
                    }
                }
            }
            case MEMBRANE, BONES -> {
                double[] fa = {58, 22, -12, -46};
                double[] fl = {0.62, 0.66, 0.55, 0.42};
                Vec3d W = pl.p(38, 0.42);
                Vec3d B2 = pl.B.subtract(pl.U.multiply(0.3 * pl.scale));
                Vec3d[] tips = new Vec3d[fa.length];
                for (int i = 0; i < fa.length; i++) {
                    double th = Math.toRadians(fa[i]);
                    double L = fl[i] * pl.scale;
                    tips[i] = W.add(pl.S.multiply(Math.cos(th) * L)).add(pl.U.multiply(Math.sin(th) * L)).add(pl.back.multiply(L * 0.15));
                }
                int mem = x.col(0.2f, st.type == Type.BONES ? 0 : 0.82f), bone = ColorUtil.withAlpha(ColorUtil.lerp(x.col(0.9f), 0xFF000000, st.type == Type.BONES ? 0 : 0.45f), Math.round(255 * x.p.opacity));
                if (st.type == Type.BONES) bone = x.col(0.1f);
                if (st.type == Type.MEMBRANE && x.part(0)) {
                    for (int i = 0; i + 1 < tips.length; i++) {
                        Vec3d mid = W.add(tips[i].add(tips[i + 1]).multiply(0.5).subtract(W).multiply(0.7));
                        int ci = x.col(i / 3f, 0.85f);
                        c.quad(st.tex, st.additiveBody, W, tips[i], mid, tips[i + 1], mem, ci, ci, ci);
                    }
                    Vec3d last = tips[tips.length - 1];
                    Vec3d mid = B2.add(last.subtract(B2).multiply(0.55)).add(pl.U.multiply(0.08 * pl.scale));
                    c.quad(st.tex, st.additiveBody, pl.B, W, last, mid, mem, mem, x.col(1f, 0.85f), mem);
                    c.tri(st.tex, st.additiveBody, pl.B, mid, B2, mem, mem, mem);
                }
                if (x.part(1)) {
                    float w = 0.022f * (float) pl.scale;
                    c.line("beam", false, pl.B, W, w * 1.4f, bone, bone);
                    for (Vec3d tp : tips) c.line("beam", false, W, tp, w, bone, ColorUtil.mulAlpha(bone, 0.8f));
                    c.sprite("orb", false, W, w * 2.2f, 0, bone);
                    if (st.type == Type.BONES) for (Vec3d tp : tips) c.sprite("orb", add, tp, w * 1.6f, 0, bone);
                    if (st.tex.equals("membrane") && add && x.part(1) && st.additiveBody) for (Vec3d tp : tips) c.sprite("bloom", true, tp, 0.08f, 0, x.col(0.5f, 0.5f));
                }
            }
            case PLATES -> {
                for (int i = 0; i < n; i++) {
                    double k = i / (double) (n - 1), th = st.a0 + (st.a1 - st.a0) * k;
                    double d = (th - st.peak) / Math.max(1, (st.a1 - st.a0));
                    double L = 1 - 1.4 * d * d;
                    Vec3d root = pl.p(th * 0.5 + 20, 0.08), tip = pl.p(th, L);
                    Vec3d axis = tip.subtract(root).multiply(0.5);
                    Vec3d P = pl.perp(th).multiply(st.width * 0.5 * pl.scale);
                    Vec3d N = pl.S.crossProduct(pl.U).normalize().multiply(0.018 * pl.scale);
                    c.box(root.add(axis), axis, P, N, ColorUtil.withAlpha(ColorUtil.lerp(0xFF2B2F3A, x.col((float) k), 0.25f), Math.round(255 * x.p.opacity)));
                    if (x.part(1)) c.line("beam", true, root.add(P), tip.add(P), 0.012f * (float) pl.scale, x.col((float) k), x.col((float) k));
                }
                if (x.part(1)) c.sprite("bloom", true, pl.p(20, 0.12), 0.12f * x.sz(), 0, x.col(0, 0.7f * x.in()));
            }
            case PIXEL -> {
                double cell = 0.085 * pl.scale;
                int rows = 6;
                for (int j = 0; j < rows; j++) {
                    int len = 8 - Math.abs(j - 3) * 2 + (j > 3 ? -1 : 0);
                    for (int i = 0; i < len; i++) {
                        Vec3d p = pl.B.add(pl.S.multiply(0.1 * pl.scale + i * cell * 1.05)).add(pl.U.multiply((j - 2.2) * cell * 1.05 + i * cell * 0.35)).add(pl.back.multiply(i * cell * 0.15));
                        int col = ColorUtil.withAlpha(x.col((float) i / 8), Math.round(255 * x.p.opacity));
                        Vec3d N = pl.S.crossProduct(pl.U).normalize();
                        c.box(p, pl.S.multiply(cell * 0.5), pl.U.multiply(cell * 0.5), N.multiply(cell * 0.3), col);
                    }
                }
            }
            case RIBBON -> {
                int ribbons = 4;
                for (int rb = 0; rb < ribbons; rb++) {
                    double th0 = 60 - rb * 32;
                    Vec3d prevA = null, prevB = null;
                    int segs = x.segs(12);
                    for (int i = 0; i <= segs; i++) {
                        double k = i / (double) segs;
                        double wave = Math.sin(x.t() * 3 - k * 5 + rb) * 0.18 * k;
                        Vec3d p = pl.p(th0 - k * 25, k * (1.05 - rb * 0.1)).add(pl.back.multiply(wave * pl.scale)).add(pl.U.multiply(wave * 0.5 * pl.scale));
                        double w = 0.07 * pl.scale * (1 - k * 0.6);
                        Vec3d A = p.add(pl.U.multiply(w)), Bq = p.subtract(pl.U.multiply(w));
                        if (prevA != null) {
                            int c0 = x.col((float) (k + rb * 0.2), (float) (1 - k * 0.5)), c1 = x.col((float) (k + rb * 0.2), (float) (1 - k * 0.5));
                            c.quad("ribbon", add, prevA, A, Bq, prevB, c0, c1, c1, c0);
                        }
                        prevA = A; prevB = Bq;
                    }
                }
            }
            case CORAL -> {
                long seed = 1234 + side;
                java.util.Random r = new java.util.Random(seed);
                branch(x, pl, r, 0, 0.05, 35, 0.5, 0.035, 0);
                branch(x, pl, r, 0, 0.05, -5, 0.45, 0.03, 0);
            }
        }
    }

    private static void branch(Ctx x, Plane pl, java.util.Random r, double depthUnused, double fromL, double th, double len, double w, int depth) {
        Vec3d a = pl.p(th, fromL);
        double sway = Math.sin(x.t() * 1.5 + depth) * 3;
        double end = fromL + len;
        Vec3d b = pl.p(th + sway, end);
        int col = x.col(depth / 4f);
        x.c.line("beam", false, a, b, (float) (w * pl.scale), col, ColorUtil.lerp(col, x.col(1f), 0.3f));
        if (depth >= 3 || end > 1.05) { if (x.part(1)) x.c.sprite("bloom", true, b, 0.06f * x.sz(), 0, x.col(1f, 0.7f)); return; }
        int kids = 2;
        for (int i = 0; i < kids; i++) {
            double nth = th + (i == 0 ? -1 : 1) * (18 + r.nextDouble() * 18);
            branch(x, pl, r, 0, end * 0.98, nth, len * 0.72, w * 0.72, depth + 1);
        }
    }

    private static void lobe(Ctx x, Plane pl, double th, double L, double w, String tex, float off, boolean add) {
        Vec3d root = pl.p(th, 0.02), tip = pl.p(th, L);
        Vec3d P = pl.perp(th).multiply(w * pl.scale);
        int col = x.col(off), col2 = x.col(off + 0.5f);
        x.c.quad(tex, add, root.subtract(P.multiply(0.3)), tip.subtract(P), tip.add(P), root.add(P.multiply(0.3)), col2, col, col, col2);
    }

    static void register() {
        String[] FP = {"Wings", "Glow", "Particles"};
        String[] MP = {"Membrane", "Bones", "Particles"};
        int U = P_BASE | P_RATE;
        Catalog.def("wings_angel", "Angel Wings", Cat.WINGS).desc("Layered white feathers with a warm glow").rarity(Rarity.EPIC).slot("wings").zone("back").parts(FP).uses(U)
                .colors(0xFFFFFFFF, 0xFFFFE3A0).variants(HOLY, GOLD, ICE, ROSE, SHADOW, RAINBOW).cost(40)
                .fx(wings(new Style(Type.FEATHER).tex("feather").blades(10, 2).particles("feather", 0.08))).tags("feather", "angel", "holy");
        Catalog.def("wings_demon", "Demon Wings", Cat.WINGS).desc("Leathery bat-like membrane with dark bones").rarity(Rarity.EPIC).slot("wings").zone("back").parts(MP).uses(U)
                .colors(0xFFB0101E, 0xFF2A0006).variants(SHADOW, VOID, FIRE, TOXIC).glow(false).cost(30)
                .fx(wings(new Style(Type.MEMBRANE).tex("membrane").flap(0.3, 0.45, 0.45).particles("ember", 0.15))).tags("bat", "devil");
        Catalog.def("wings_butterfly", "Butterfly Wings", Cat.WINGS).desc("Big patterned lobes that flutter").rarity(Rarity.RARE).slot("wings").zone("back").parts(FP).uses(U)
                .colors(0xFF6AD7FF, 0xFFB96CFF).variants(ROSE, GOLD, FIRE, NATURE, RAINBOW).cost(10)
                .fx(wings(new Style(Type.LOBES).tex("lobe").flap(0.45, 1.3, 0.35).particles("twinkle", 0.15)));
        Catalog.def("wings_dragon", "Dragon Wings", Cat.WINGS).desc("Huge slow membrane wings with heavy bones").rarity(Rarity.LEGENDARY).slot("wings").zone("back").parts(MP).uses(U)
                .colors(0xFF3E8F3A, 0xFF0F2A12).variants(FIRE, ICE, VOID, GOLD, SHADOW).size(1.35f).glow(false).cost(30)
                .fx(wings(new Style(Type.MEMBRANE).tex("membrane").len(1.25).flap(0.38, 0.32, 0.5).particles("smoke", 0.1)));
        Catalog.def("wings_energy", "Energy Wings", Cat.WINGS).desc("Pure light beams with flickering tips").rarity(Rarity.EPIC).slot("wings").zone("back").parts(FP).uses(U)
                .colors(0xFF39E1FF, 0xFF7A5CFF).variants(FIRE, TOXIC, NEON, GOLD, KRIVETKA).cost(30)
                .fx(wings(new Style(Type.LINES).tex("feather").blades(9, 1).flicker().flap(0.12, 0.25, 0.3).particles("spark", 0.2)));
        Catalog.def("wings_crystal", "Crystal Wings", Cat.WINGS).desc("Sharp translucent crystal shards").rarity(Rarity.LEGENDARY).slot("wings").zone("back").parts(FP).uses(U)
                .colors(0xFFB8F4FF, 0xFF7A8CFF).variants(ROSE, TOXIC, VOID, GOLD).cost(25)
                .fx(wings(new Style(Type.FEATHER).tex("shard").blades(8, 2).width(0.12).flap(0.18, 0.35, 0.35).particles("twinkle", 0.25)));
        Catalog.def("wings_mech", "Mech Wings", Cat.WINGS).desc("Metal plates with glowing edges").rarity(Rarity.EPIC).slot("wings").zone("back").parts("Plates", "Glow lines", "Particles").uses(U)
                .colors(0xFF39E1FF, 0xFF00FFB0).variants(FIRE, KRIVETKA, NEON, GOLD).cost(60)
                .fx(wings(new Style(Type.PLATES).blades(7, 1).width(0.14).flap(0.1, 0.3, 0.3).particles("spark", 0.15)));
        Catalog.def("wings_fairy", "Fairy Wings", Cat.WINGS).desc("Small glassy wings, fast flutter and dust").rarity(Rarity.RARE).slot("wings").zone("back").parts(FP).uses(U)
                .colors(0xFFDAF7FF, 0xFFFFB3F0).variants(NATURE, GOLD, ICE, RAINBOW).size(0.75f).cost(15)
                .fx(wings(new Style(Type.LOBES).tex("leaf").glowBody().flap(0.5, 2.2, 0.3).particles("twinkle", 0.35)));
        Catalog.def("wings_phoenix", "Phoenix Wings", Cat.WINGS).desc("Burning feathers that shed embers").rarity(Rarity.LEGENDARY).slot("wings").zone("back").parts(FP).uses(U)
                .colors(0xFFFFE05A, 0xFFFF3A12).variants(ICE, VOID, TOXIC, KRIVETKA).cost(45)
                .fx(wings(new Style(Type.FEATHER).tex("feather").blades(11, 2).glowBody().particles("flame", 0.6))).tags("fire");
        Catalog.def("wings_frost", "Frost Wings", Cat.WINGS).desc("Ice shards with falling snow").rarity(Rarity.EPIC).slot("wings").zone("back").parts(FP).uses(U)
                .colors(0xFFFFFFFF, 0xFF6CCBFF).variants(ROSE, VOID, TOXIC).cost(30)
                .fx(wings(new Style(Type.FEATHER).tex("shard").blades(9, 2).width(0.1).flap(0.15, 0.3, 0.35).particles("snow", 0.4))).tags("ice", "snow");
        Catalog.def("wings_void", "Void Wings", Cat.WINGS).desc("Dark membrane leaking violet particles").rarity(Rarity.LEGENDARY).slot("wings").zone("back").parts(MP).uses(U)
                .colors(0xFF2A0050, 0xFFB070FF).variants(SHADOW, FIRE, OCEAN).cost(30)
                .fx(wings(new Style(Type.MEMBRANE).tex("membrane").glowBody().flap(0.25, 0.4, 0.45).particles("orb", 0.4)));
        Catalog.def("wings_leaf", "Leaf Wings", Cat.WINGS).desc("Big leaves, autumn leaves fall from them").rarity(Rarity.RARE).slot("wings").zone("back").parts(FP).uses(U)
                .colors(0xFF8BE04E, 0xFF2E8B3A).variants(new Variant("Autumn", 0xFFFFC23D, 0xFFD2461E), ROSE, GOLD).glow(false).cost(20)
                .fx(wings(new Style(Type.FEATHER).tex("leaf").blades(7, 2).width(0.22).particles("leaf", 0.12))).tags("nature");
        Catalog.def("wings_skeleton", "Skeleton Wings", Cat.WINGS).desc("Bare bones, spooky").rarity(Rarity.RARE).slot("wings").zone("back").parts(MP).uses(U)
                .colors(0xFFEDE6D6, 0xFFB5AC98).variants(SHADOW, TOXIC, GOLD).glow(false).cost(15)
                .fx(wings(new Style(Type.BONES).tex("membrane").flap(0.3, 0.45, 0.45)));
        Catalog.def("wings_neon", "Neon Outline Wings", Cat.WINGS).desc("Glowing outlines only").rarity(Rarity.RARE).slot("wings").zone("back").parts(FP).uses(U)
                .colors(0xFFFF2EC8, 0xFF00FFE0).palette("Gradient").variants(KRIVETKA, TOXIC, GOLD, RAINBOW).cost(20)
                .fx(wings(new Style(Type.LINES).tex(null).blades(8, 1).flap(0.25, 0.5, 0.35)));
        Catalog.def("wings_pixel", "Pixel Wings", Cat.WINGS).desc("Retro voxel wings").rarity(Rarity.RARE).slot("wings").zone("back").parts(FP).uses(U)
                .colors(0xFFFFFFFF, 0xFF8AD8FF).variants(FIRE, TOXIC, VOID, RAINBOW).glow(false).cost(70)
                .fx(wings(new Style(Type.PIXEL).flap(0.22, 0.5, 0.35))).tags("voxel", "retro");
        Catalog.def("wings_ribbon", "Ribbon Wings", Cat.WINGS).desc("Silky ribbons flowing in the wind").rarity(Rarity.EPIC).slot("wings").zone("back").parts(FP).uses(U)
                .colors(0xFFFF7AB6, 0xFFFFD1E8).variants(GOLD, OCEAN, KRIVETKA, RAINBOW).cost(40)
                .fx(wings(new Style(Type.RIBBON).flap(0.1, 0.4, 0.3)));
        Catalog.def("wings_seraph", "Seraph Wings", Cat.WINGS).desc("Six radiant wings in three pairs").rarity(Rarity.LEGENDARY).slot("wings").zone("back").parts(FP).uses(U)
                .colors(0xFFFFFFFF, 0xFFFFD66B).variants(ICE, VOID, ROSE, KRIVETKA).cost(80)
                .fx(wings(new Style(Type.FEATHER).tex("feather").blades(9, 1).pairs(3).particles("twinkle", 0.3)));
        Catalog.def("wings_ember", "Krivetka Ember Wings", Cat.WINGS).desc("Signature KRIVETKA wings: orange-red energy feathers that drip embers").krivetka().slot("wings").zone("back").parts(FP).uses(U)
                .colors(0xFFFFB347, 0xFFE0203A).variants(GOLD, VOID, OCEAN).cost(45)
                .fx(wings(new Style(Type.FEATHER).tex("feather").blades(10, 2).glowBody().flap(0.28, 0.5, 0.38).particles("ember", 0.7)));
        Catalog.def("wings_shrimp", "Shrimp Fin Wings", Cat.WINGS).desc("KRIVETKA exclusive: translucent shrimp fins that ripple").krivetka().slot("wings").zone("back").parts(FP).uses(U)
                .colors(0xFFFF8A5B, 0xFFFF3A3A).variants(GOLD, OCEAN, VOID, ICE).cost(30)
                .fx(wings(new Style(Type.FEATHER).tex("fin").blades(5, 1).angles(-30, 55, 15).width(0.3).flap(0.35, 0.9, 0.35).particles("bubble", 0.25))).tags("shrimp", "krivetka");
        Catalog.def("wings_coral", "Coral Wings", Cat.WINGS).desc("KRIVETKA exclusive: branching glowing coral with bubbles").krivetka().slot("wings").zone("back").parts(FP).uses(U)
                .colors(0xFFFF6A4D, 0xFFFFC1A8).variants(OCEAN, TOXIC, VOID).cost(30)
                .fx(wings(new Style(Type.CORAL).flap(0.12, 0.35, 0.3).particles("bubble", 0.3))).tags("coral", "krivetka", "sea");
    }
}
