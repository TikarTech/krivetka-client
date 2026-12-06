package dev.krivetka.client.render.fx;

/** A lightweight client particle with simple physics. All values in blocks / ticks. */
public final class FxParticle {
    public String texture;
    public double x, y, z, px, py, pz, vx, vy, vz;
    public int age, life;
    public float size, rot, prevRot, spin;
    public float gravity = 0.02f, drag = 0.96f, wander = 0f;
    public int color;
    public boolean collide = true, additive = true, shrink = true;
    boolean dead;

    public FxParticle(String texture, double x, double y, double z, double vx, double vy, double vz, int life, float size, int color) {
        this.texture = texture;
        this.x = px = x; this.y = py = y; this.z = pz = z;
        this.vx = vx; this.vy = vy; this.vz = vz;
        this.life = Math.max(1, life); this.size = size; this.color = color;
    }

    public FxParticle physics(float gravity, float drag, boolean collide) { this.gravity = gravity; this.drag = drag; this.collide = collide; return this; }
    public FxParticle spin(float spin) { this.spin = spin; return this; }
    public FxParticle additive(boolean a) { this.additive = a; return this; }
    public FxParticle wander(float w) { this.wander = w; return this; }
    public FxParticle shrink(boolean s) { this.shrink = s; return this; }
}
