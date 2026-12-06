package dev.krivetka.client.cosmetic;

import dev.krivetka.client.util.ColorUtil;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.math.Vec3d;

/**
 * Drawing target for cosmetics. The same cosmetic code renders into the world ({@link WorldCanvas}) and into GUI previews
 * ({@link GuiCanvas}); a canvas also owns its particle pool and short-lived "pulse" animations.
 */
public abstract class Canvas {
    public static final Vec3d UP = new Vec3d(0, 1, 0);
    private static final Vec3d LIGHT = new Vec3d(0.35, 1, 0.55).normalize();

    public boolean lite;
    protected final List<CParticle> particles = new ArrayList<>();
    protected final List<Pulse> pulses = new ArrayList<>();
    public int particleCap = 1200;
    /** Statistics for the current / last frame. */
    public int quads, lastQuads;

    // ------------------------------------------------------------------ backend
    /** Textured quad; uv: a=(u0,v0) b=(u1,v0) c=(u1,v1) d=(u0,v1). tex = fx texture name or "cape:name". */
    public abstract void quad(String tex, boolean add, Vec3d a, Vec3d b, Vec3d c, Vec3d d, int ca, int cb, int cc, int cd,
                              float u0, float v0, float u1, float v1);
    /** Unit direction from the camera towards a point. */
    public abstract Vec3d view(Vec3d at);
    public abstract Vec3d camRight();
    public abstract Vec3d camUp();
    /** Seconds (animation clock). */
    public abstract double now();
    public abstract boolean gui();
    /** Distance from the camera (LOD). */
    public double distance(Vec3d at) { return 0; }

    public final void quad(String tex, boolean add, Vec3d a, Vec3d b, Vec3d c, Vec3d d, int ca, int cb, int cc, int cd) { quad(tex, add, a, b, c, d, ca, cb, cc, cd, 0, 0, 1, 1); }
    public final void quad(String tex, boolean add, Vec3d a, Vec3d b, Vec3d c, Vec3d d, int col) { quad(tex, add, a, b, c, d, col, col, col, col, 0, 0, 1, 1); }

    // ------------------------------------------------------------------ primitives
    public void sprite(String tex, boolean add, Vec3d p, float size, float rot, int color) { sprite(tex, add, p, size, rot, color, 0, 0, 1, 1); }

    public void sprite(String tex, boolean add, Vec3d p, float size, float rot, int color, float u0, float v0, float u1, float v1) {
        if ((color >>> 24) == 0 || size <= 0) return;
        Vec3d R = camRight(), U = camUp();
        double c = Math.cos(rot), s = Math.sin(rot);
        Vec3d a = R.multiply(c * size).add(U.multiply(s * size)), b = R.multiply(-s * size).add(U.multiply(c * size));
        quad(tex, add, p.subtract(a).add(b), p.add(a).add(b), p.add(a).subtract(b), p.subtract(a).subtract(b), color, color, color, color, u0, v0, u1, v1);
    }

    /** Atlas sprite: cell index in a cols x rows atlas. */
    public void atlas(String tex, boolean add, Vec3d p, float size, float rot, int color, int cell, int cols, int rows) {
        float cw = 1f / cols, ch = 1f / rows;
        int cx = cell % cols, cy = (cell / cols) % rows;
        sprite(tex, add, p, size, rot, color, cx * cw, cy * ch, (cx + 1) * cw, (cy + 1) * ch);
    }

    /** Plane quad centred at c with half-axes u, v. */
    public void plane(String tex, boolean add, Vec3d c, Vec3d u, Vec3d v, int color) {
        quad(tex, add, c.subtract(u).subtract(v), c.add(u).subtract(v), c.add(u).add(v), c.subtract(u).add(v), color);
    }

    /** Disc sprite lying in the plane (u, v unit), rotated by rot inside the plane. */
    public void disc(String tex, boolean add, Vec3d c, Vec3d u, Vec3d v, float radius, double rot, int color) {
        double cs = Math.cos(rot), sn = Math.sin(rot);
        Vec3d a = u.multiply(cs * radius).add(v.multiply(sn * radius)), b = u.multiply(-sn * radius).add(v.multiply(cs * radius));
        plane(tex, add, c, a, b, color);
    }

    public void tri(String tex, boolean add, Vec3d a, Vec3d b, Vec3d c, int ca, int cb, int cc) { quad(tex, add, a, b, c, c, ca, cb, cc, cc); }

    /** Camera-facing glowing segment of half-width w. */
    public void line(String tex, boolean add, Vec3d a, Vec3d b, float w, int ca, int cb) {
        if (((ca | cb) >>> 24) == 0) return;
        Vec3d d = b.subtract(a);
        Vec3d v = view(a.add(b).multiply(0.5));
        Vec3d p = d.crossProduct(v);
        double len = p.length();
        if (len < 1e-7) return;
        p = p.multiply(w / len);
        quad(tex, add, a.subtract(p), b.subtract(p), b.add(p), a.add(p), ca, cb, cb, ca, 0, 0, 1, 1);
    }

    public void line(boolean add, Vec3d a, Vec3d b, float w, int ca, int cb) { line("beam", add, a, b, w, ca, cb); }

    /** Camera-facing strip whose texture v runs from a (v=0) to b (v=1): light pillars, flames, tapered beams. */
    public void beamV(String tex, boolean add, Vec3d a, Vec3d b, float w, int ca, int cb) {
        Vec3d d = b.subtract(a);
        Vec3d p = d.crossProduct(view(a.add(b).multiply(0.5)));
        double len = p.length();
        if (len < 1e-7) return;
        p = p.multiply(w / len);
        quad(tex, add, a.subtract(p), a.add(p), b.add(p), b.subtract(p), ca, ca, cb, cb, 0, 0, 1, 1);
    }

    /** Camera-facing sprite with separate horizontal / vertical scale (flapping butterflies, squashed sprites). */
    public void spriteXY(String tex, boolean add, Vec3d p, float sx, float sy, int color) {
        Vec3d a = camRight().multiply(sx), b = camUp().multiply(sy);
        quad(tex, add, p.subtract(a).add(b), p.add(a).add(b), p.add(a).subtract(b), p.subtract(a).subtract(b), color);
    }

    /** Ring of camera-facing segments in the plane spanned by unit vectors u, v. colorFn gets 0..1 around the ring. */
    public void ring(boolean add, Vec3d c, Vec3d u, Vec3d v, double radius, float w, int segs, double phase, ColorFn colorFn) {
        Vec3d prev = null; int pc = 0;
        for (int i = 0; i <= segs; i++) {
            double a = phase + i * Math.PI * 2 / segs;
            Vec3d p = c.add(u.multiply(Math.cos(a) * radius)).add(v.multiply(Math.sin(a) * radius));
            int col = colorFn.at(i / (float) segs);
            if (prev != null) line("beam", add, prev, p, w, pc, col);
            prev = p; pc = col;
        }
    }

    /** Partial arc (from a0 to a1 radians). */
    public void arc(boolean add, Vec3d c, Vec3d u, Vec3d v, double radius, float w, int segs, double a0, double a1, ColorFn colorFn) {
        Vec3d prev = null; int pc = 0;
        for (int i = 0; i <= segs; i++) {
            double a = a0 + (a1 - a0) * i / segs;
            Vec3d p = c.add(u.multiply(Math.cos(a) * radius)).add(v.multiply(Math.sin(a) * radius));
            int col = colorFn.at(i / (float) segs);
            if (prev != null) line("beam", add, prev, p, w, pc, col);
            prev = p; pc = col;
        }
    }

    /** Flat band in a plane (texture v across the band). */
    public void band(String tex, boolean add, Vec3d c, Vec3d u, Vec3d v, double radius, double halfW, int segs, double phase, ColorFn colorFn) {
        double ri = Math.max(0, radius - halfW), ro = radius + halfW;
        int prev = colorFn.at(0);
        for (int i = 0; i < segs; i++) {
            double a0 = phase + i * Math.PI * 2 / segs, a1 = phase + (i + 1) * Math.PI * 2 / segs;
            int next = colorFn.at((i + 1) / (float) segs);
            Vec3d d0 = u.multiply(Math.cos(a0)).add(v.multiply(Math.sin(a0))), d1 = u.multiply(Math.cos(a1)).add(v.multiply(Math.sin(a1)));
            quad(tex, add, c.add(d0.multiply(ri)), c.add(d1.multiply(ri)), c.add(d1.multiply(ro)), c.add(d0.multiply(ro)), prev, next, next, prev,
                    i / (float) segs, 0, (i + 1) / (float) segs, 1);
            prev = next;
        }
    }

    /** Vertical (along axis) translucent cylinder wall; texture v=0 at the base. */
    public void wall(String tex, boolean add, Vec3d base, Vec3d axis, Vec3d u, Vec3d v, double radius, int segs, double phase, int cBottom, int cTop) {
        for (int i = 0; i < segs; i++) {
            double a0 = phase + i * Math.PI * 2 / segs, a1 = phase + (i + 1) * Math.PI * 2 / segs;
            Vec3d d0 = u.multiply(Math.cos(a0) * radius).add(v.multiply(Math.sin(a0) * radius)), d1 = u.multiply(Math.cos(a1) * radius).add(v.multiply(Math.sin(a1) * radius));
            Vec3d p0 = base.add(d0), p1 = base.add(d1);
            quad(tex, add, p0, p1, p1.add(axis), p0.add(axis), cBottom, cBottom, cTop, cTop, i / (float) segs, 0, (i + 1) / (float) segs, 1);
        }
    }

    /** Jagged lightning bolt from a to b (deterministic for a given seed). */
    public void bolt(boolean add, Vec3d a, Vec3d b, int segs, double jitter, float w, int color, long seed) {
        java.util.Random r = new java.util.Random(seed);
        Vec3d d = b.subtract(a);
        Vec3d prev = a;
        for (int i = 1; i <= segs; i++) {
            Vec3d p = a.add(d.multiply(i / (double) segs));
            if (i < segs) p = p.add((r.nextDouble() - 0.5) * jitter * 2, (r.nextDouble() - 0.5) * jitter * 2, (r.nextDouble() - 0.5) * jitter * 2);
            line("beam", add, prev, p, w * 2.4f, ColorUtil.mulAlpha(color, 0.35f), ColorUtil.mulAlpha(color, 0.35f));
            line("beam", add, prev, p, w, color, color);
            prev = p;
        }
    }

    // ------------------------------------------------------------------ solid shaded geometry
    public static int shade(int color, Vec3d n) {
        double l = 0.58 + 0.42 * Math.max(0, n.dotProduct(LIGHT));
        int r = (int) (((color >> 16) & 255) * l), g = (int) (((color >> 8) & 255) * l), b = (int) ((color & 255) * l);
        return (color & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    /** True when a face with outward normal n at point p faces the camera. */
    public boolean facing(Vec3d p, Vec3d n) { return n.dotProduct(view(p)) < 0; }

    /** Oriented box: centre c, half-extent axes ax, ay, az. Back faces are culled, faces are shaded. */
    public void box(Vec3d c, Vec3d ax, Vec3d ay, Vec3d az, int color) { box("white", false, c, ax, ay, az, color); }

    public void box(String tex, boolean add, Vec3d c, Vec3d ax, Vec3d ay, Vec3d az, int color) {
        if ((color >>> 24) == 0) return;
        face(tex, add, c, ay, ax, az, color);
        face(tex, add, c, ay.negate(), az, ax, color);
        face(tex, add, c, ax, az, ay, color);
        face(tex, add, c, ax.negate(), ay, az, color);
        face(tex, add, c, az, ax, ay, color);
        face(tex, add, c, az.negate(), ay, ax, color);
    }

    private void face(String tex, boolean add, Vec3d c, Vec3d n, Vec3d s, Vec3d t, int color) {
        Vec3d fc = c.add(n);
        double len = n.length();
        if (len < 1e-6) return;
        Vec3d nn = n.multiply(1 / len);
        if (!facing(fc, nn)) return;
        int col = shade(color, nn);
        quad(tex, add, fc.subtract(s).subtract(t), fc.add(s).subtract(t), fc.add(s).add(t), fc.subtract(s).add(t), col);
    }

    /** Shaded cone from base circle (u, v unit) to apex; draws only camera-facing side facets plus the base when visible. */
    public void cone(Vec3d base, Vec3d apex, Vec3d u, Vec3d v, double radius, int segs, int color, int colorTip, boolean cap) {
        Vec3d axis = apex.subtract(base).normalize();
        for (int i = 0; i < segs; i++) {
            double a0 = i * Math.PI * 2 / segs, a1 = (i + 1) * Math.PI * 2 / segs, am = (a0 + a1) / 2;
            Vec3d p0 = base.add(u.multiply(Math.cos(a0) * radius)).add(v.multiply(Math.sin(a0) * radius));
            Vec3d p1 = base.add(u.multiply(Math.cos(a1) * radius)).add(v.multiply(Math.sin(a1) * radius));
            Vec3d out = u.multiply(Math.cos(am)).add(v.multiply(Math.sin(am)));
            Vec3d n = out.add(axis.multiply(radius / Math.max(0.01, apex.distanceTo(base)))).normalize();
            Vec3d mid = p0.add(p1).add(apex).multiply(1 / 3.0);
            if (!facing(mid, n)) continue;
            tri("white", false, p0, p1, apex, shade(color, n), shade(color, n), shade(colorTip, n));
        }
        if (cap && facing(base, axis.negate())) {
            int cc = shade(color, axis.negate());
            for (int i = 0; i < segs; i++) {
                double a0 = i * Math.PI * 2 / segs, a1 = (i + 1) * Math.PI * 2 / segs;
                tri("white", false, base, base.add(u.multiply(Math.cos(a0) * radius)).add(v.multiply(Math.sin(a0) * radius)),
                        base.add(u.multiply(Math.cos(a1) * radius)).add(v.multiply(Math.sin(a1) * radius)), cc, cc, cc);
            }
        }
    }

    /** Shaded closed cylinder. */
    public void cylinder(Vec3d base, Vec3d top, Vec3d u, Vec3d v, double radius, int segs, int side, int capColor) {
        Vec3d axis = top.subtract(base).normalize();
        for (int i = 0; i < segs; i++) {
            double a0 = i * Math.PI * 2 / segs, a1 = (i + 1) * Math.PI * 2 / segs, am = (a0 + a1) / 2;
            Vec3d d0 = u.multiply(Math.cos(a0) * radius).add(v.multiply(Math.sin(a0) * radius)), d1 = u.multiply(Math.cos(a1) * radius).add(v.multiply(Math.sin(a1) * radius));
            Vec3d n = u.multiply(Math.cos(am)).add(v.multiply(Math.sin(am)));
            Vec3d mid = base.add(top).multiply(0.5).add(n.multiply(radius));
            if (!facing(mid, n)) continue;
            int c = shade(side, n);
            quad("white", false, base.add(d0), base.add(d1), top.add(d1), top.add(d0), c);
        }
        for (int e = 0; e < 2; e++) {
            Vec3d cc = e == 0 ? top : base, n = e == 0 ? axis : axis.negate();
            if (!facing(cc, n)) continue;
            int c = shade(capColor, n);
            for (int i = 0; i < segs; i++) {
                double a0 = i * Math.PI * 2 / segs, a1 = (i + 1) * Math.PI * 2 / segs;
                tri("white", false, cc, cc.add(u.multiply(Math.cos(a0) * radius)).add(v.multiply(Math.sin(a0) * radius)),
                        cc.add(u.multiply(Math.cos(a1) * radius)).add(v.multiply(Math.sin(a1) * radius)), c, c, c);
            }
        }
    }

    /** Double-sided flat polygon fan (shaded by the side facing the camera). */
    public void fan(Vec3d center, Vec3d[] pts, int color) {
        if (pts.length < 2) return;
        Vec3d n = pts[0].subtract(center).crossProduct(pts[pts.length / 2].subtract(center)).normalize();
        if (!facing(center, n)) n = n.negate();
        int c = shade(color, n);
        for (int i = 0; i + 1 < pts.length; i++) tri("white", false, center, pts[i], pts[i + 1], c, c, c);
    }

    // ------------------------------------------------------------------ particles
    public CParticle spawn(CParticle p) {
        int cap = lite ? Math.min(particleCap, 300) : particleCap;
        while (particles.size() >= cap && !particles.isEmpty()) particles.remove(0);
        particles.add(p);
        return p;
    }
    public int particleCount() { return particles.size(); }
    public void clearParticles() { particles.clear(); pulses.clear(); }

    /** One simulation step (1/20 s). drift is added to every particle (GUI previews fake walking). */
    protected void tickParticles(Vec3d drift) {
        for (int i = particles.size() - 1; i >= 0; i--) {
            CParticle p = particles.get(i);
            p.px = p.x; p.py = p.y; p.pz = p.z; p.prot = p.rot;
            if (++p.age >= p.life) { particles.remove(i); continue; }
            p.vy -= p.grav;
            if (p.wander > 0) {
                p.vx += (Math.random() - 0.5) * p.wander; p.vy += (Math.random() - 0.5) * p.wander * 0.5; p.vz += (Math.random() - 0.5) * p.wander;
            }
            p.vx *= p.drag; p.vy *= p.drag; p.vz *= p.drag;
            p.rot += p.spin;
            p.x += p.vx; p.y += p.vy; p.z += p.vz;
            if (drift != null) { p.x += drift.x; p.y += drift.y; p.z += drift.z; p.px += drift.x; p.py += drift.y; p.pz += drift.z; }
        }
    }

    protected void renderParticles(float td) {
        for (CParticle p : particles) {
            float lt = Math.min(1f, (p.age + td) / p.life);
            float a = Math.min(1f, (p.age + td) / Math.max(1f, p.fadeIn)) * (p.fadeOut ? 1f - lt * lt : 1f);
            if (p.twinkle) a *= 0.45f + 0.55f * (float) Math.abs(Math.sin((p.age + td) * 0.45 + p.seed));
            float size = p.shrink ? p.size * (1f - 0.6f * lt) : p.grow ? p.size * (0.4f + 1.2f * lt) : p.size;
            int col = ColorUtil.mulAlpha(p.color, a);
            if ((col >>> 24) == 0) continue;
            Vec3d pos = new Vec3d(p.px + (p.x - p.px) * td, p.py + (p.y - p.py) * td, p.pz + (p.z - p.pz) * td);
            float rot = p.prot + (p.rot - p.prot) * td;
            switch (p.kind) {
                case CParticle.FLAT -> disc(p.tex, p.add, pos, new Vec3d(1, 0, 0), new Vec3d(0, 0, 1), size, rot, col);
                case CParticle.STREAK -> {
                    Vec3d tail = pos.subtract(new Vec3d(p.vx, p.vy, p.vz).multiply(p.streak));
                    line(p.tex, p.add, tail, pos, size, ColorUtil.mulAlpha(col, 0f), col);
                }
                default -> {
                    if (p.cell >= 0) atlas(p.tex, p.add, pos, size, rot, col, p.cell, p.cols, p.rows);
                    else sprite(p.tex, p.add, pos, size, rot, col);
                    if (p.halo) sprite("bloom", true, pos, size * 2.2f, 0, ColorUtil.mulAlpha(col, 0.35f));
                }
            }
        }
    }

    // ------------------------------------------------------------------ pulses (short animations: rings, slashes, pillars ...)
    public interface PulseFx { void draw(Canvas c, float k, double age); }
    public interface ColorFn { int at(float k); }

    public record Pulse(double start, double dur, PulseFx fx) {}

    public void pulse(double dur, PulseFx fx) {
        if (pulses.size() > (lite ? 24 : 96)) pulses.remove(0);
        pulses.add(new Pulse(now(), dur, fx));
    }

    protected void renderPulses() {
        double t = now();
        for (int i = pulses.size() - 1; i >= 0; i--) {
            Pulse p = pulses.get(i);
            double age = t - p.start;
            if (age >= p.dur || age < -1) { pulses.remove(i); continue; }
            p.fx.draw(this, (float) Math.max(0, age / p.dur), age);
        }
    }
    public int pulseCount() { return pulses.size(); }
}
