package dev.krivetka.client.cosmetic;

import dev.krivetka.client.util.ColorUtil;
import java.util.Random;
import net.minecraft.util.math.Vec3d;

/** Everything a cosmetic renderer needs for one wearer: canvas, frame, params, persistent state and timing helpers. */
public final class Ctx {
    public static final Random RND = new Random();
    public Canvas c;
    public Frame f;
    public CosParams p;
    public CosmeticDef d;
    public State s;
    public double time;
    public boolean lite;

    /** Persistent per wearer + cosmetic state. */
    public static final class State {
        public Vec3d pos, vel = Vec3d.ZERO;
        public double acc, lastT = -1, step, nextAuto, timer;
        public Vec3d lastStepPos;
        public int counter, side = 1;
        public Object data;
    }

    /** Animation time: wall clock × speed, offset per wearer. */
    public double t() { return time * p.speed + f.phase; }
    public int col(float off) { return p.color(off, time + f.phase); }
    public int col(float off, float alpha) { return ColorUtil.mulAlpha(col(off), alpha); }
    public int c1() { return ColorUtil.withAlpha(p.c1, Math.round(255 * p.opacity)); }
    public int c2() { return ColorUtil.withAlpha(p.c2, Math.round(255 * p.opacity)); }
    public boolean add() { return p.glow; }
    public float sz() { return p.size; }
    public float in() { return p.intensity; }
    public double dist() { return p.distance; }
    public boolean part(int i) { return p.part(i); }
    public int segs(int n) { return lite ? Math.max(6, n / 2) : n; }

    public Vec3d off() { return f.dir(p.ox, p.oy, p.oz); }
    public Vec3d at(double x, double y, double z) { return f.at(x + p.ox, y + p.oy, z + p.oz); }
    public Vec3d head(double x, double y, double z) { return f.head(x, y, z).add(off()); }

    /** Particles to spawn this tick for a base rate (per tick) scaled by frequency, intensity and lite mode. */
    public int count(double perTick) {
        s.acc += perTick * p.rate * (0.5 + 0.5 * p.intensity) * (lite ? 0.35 : 1);
        int n = (int) s.acc;
        s.acc -= n;
        return Math.min(n, 16);
    }
    public static double rnd() { return RND.nextDouble(); }
    public static double rnd(double a, double b) { return a + RND.nextDouble() * (b - a); }
    public static double gauss() { return RND.nextGaussian(); }

    public CParticle emit(String tex, Vec3d pos, double vx, double vy, double vz, int life, float size, int color) {
        CParticle q = new CParticle(tex, pos.x, pos.y, pos.z, vx, vy, vz, life, size, color);
        q.add = add();
        q.grav = 0; q.drag = 0.96f;
        c.spawn(q);
        return q;
    }
    public CParticle emit(String tex, Vec3d pos, Vec3d vel, int life, float size, int color) { return emit(tex, pos, vel.x, vel.y, vel.z, life, size, color); }

    /** Random point on a horizontal circle around the body. */
    public Vec3d around(double radius, double y) {
        double a = rnd() * Math.PI * 2;
        return at(Math.cos(a) * radius, y, Math.sin(a) * radius);
    }

    /** Spherical burst at a point. */
    public void burst(Vec3d at, int n, String tex, double speed, float size, int life, float grav) {
        int k = lite ? Math.max(2, n / 3) : n;
        for (int i = 0; i < k; i++) {
            double th = rnd() * Math.PI * 2, ph = Math.acos(2 * rnd() - 1), sp = speed * (0.5 + rnd() * 0.7);
            emit(tex, at, Math.sin(ph) * Math.cos(th) * sp, Math.cos(ph) * sp * 0.8 + speed * 0.3, Math.sin(ph) * Math.sin(th) * sp,
                    (int) (life * (0.7 + rnd() * 0.6)), size * (float) (0.7 + rnd() * 0.6), col((float) rnd())).phys(grav, 0.92f).spin((float) (gauss() * 0.2));
        }
    }

    public void glow(Vec3d at, float size, int color) { c.sprite("bloom", true, at, size, 0, color); }
}
