package dev.krivetka.client.cosmetic;

/** Cosmetic particle (canvas space; life in ticks). */
public final class CParticle {
    public static final byte SPRITE = 0, FLAT = 1, STREAK = 2;
    public String tex;
    public double x, y, z, px, py, pz, vx, vy, vz;
    public int age, life;
    public float size, rot, prot, spin, grav, drag = 0.96f, wander, fadeIn = 3, streak = 3, seed;
    public int color;
    public boolean add = true, shrink = true, grow, fadeOut = true, twinkle, halo;
    public byte kind = SPRITE;
    public int cell = -1, cols = 1, rows = 1;

    public CParticle(String tex, double x, double y, double z, double vx, double vy, double vz, int life, float size, int color) {
        this.tex = tex; this.x = px = x; this.y = py = y; this.z = pz = z; this.vx = vx; this.vy = vy; this.vz = vz;
        this.life = Math.max(1, life); this.size = size; this.color = color; this.seed = (float) (Math.random() * 10);
    }
    public CParticle phys(float grav, float drag) { this.grav = grav; this.drag = drag; return this; }
    public CParticle spin(float s) { spin = s; return this; }
    public CParticle rot(float r) { rot = prot = r; return this; }
    public CParticle wander(float w) { wander = w; return this; }
    public CParticle add(boolean a) { add = a; return this; }
    public CParticle noShrink() { shrink = false; return this; }
    public CParticle grow() { shrink = false; grow = true; return this; }
    public CParticle twinkle() { twinkle = true; return this; }
    public CParticle halo() { halo = true; return this; }
    public CParticle flat() { kind = FLAT; return this; }
    public CParticle streak(float len) { kind = STREAK; streak = len; return this; }
    public CParticle cell(int cell, int cols, int rows) { this.cell = cell; this.cols = cols; this.rows = rows; return this; }
    public CParticle fade(float in) { fadeIn = in; return this; }
}
