package dev.krivetka.client.cosmetic;

import dev.krivetka.client.KrivetkaClient;
import dev.krivetka.client.render.fx.FxDraw;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** World canvas: buffers quads per texture/blend during the frame and flushes them in a few draw calls. */
public final class WorldCanvas extends Canvas {
    private static final class Batch {
        final String tex; final boolean add;
        float[] data = new float[6 * 64];
        int n;
        Batch(String tex, boolean add) { this.tex = tex; this.add = add; }
        void put(float x, float y, float z, float u, float v, int c) {
            if (n + 6 > data.length) data = java.util.Arrays.copyOf(data, data.length * 2);
            data[n++] = x; data[n++] = y; data[n++] = z; data[n++] = u; data[n++] = v; data[n++] = Float.intBitsToFloat(c);
        }
    }

    private final Map<String, Batch> batches = new LinkedHashMap<>();
    private Vec3d cam = Vec3d.ZERO, right = new Vec3d(1, 0, 0), up = UP;
    private float td;

    /** Call at the start of world rendering. */
    public void begin(float tickDelta) {
        td = tickDelta;
        cam = FxDraw.cam();
        Quaternionf q = FxDraw.camRotation();
        Vector3f r = new Vector3f(1, 0, 0).rotate(q), u = new Vector3f(0, 1, 0).rotate(q);
        right = new Vec3d(r.x, r.y, r.z); up = new Vec3d(u.x, u.y, u.z);
        lastQuads = quads; quads = 0;
        for (Batch b : batches.values()) b.n = 0;
    }

    @Override public void quad(String tex, boolean add, Vec3d a, Vec3d b, Vec3d c, Vec3d d, int ca, int cb, int cc, int cd, float u0, float v0, float u1, float v1) {
        if (((ca | cb | cc | cd) >>> 24) == 0) return;
        Batch bt = batches.computeIfAbsent((add ? "+" : "-") + tex, k -> new Batch(tex, add));
        bt.put((float) (a.x - cam.x), (float) (a.y - cam.y), (float) (a.z - cam.z), u0, v0, ca);
        bt.put((float) (b.x - cam.x), (float) (b.y - cam.y), (float) (b.z - cam.z), u1, v0, cb);
        bt.put((float) (c.x - cam.x), (float) (c.y - cam.y), (float) (c.z - cam.z), u1, v1, cc);
        bt.put((float) (d.x - cam.x), (float) (d.y - cam.y), (float) (d.z - cam.z), u0, v1, cd);
        quads++;
    }

    @Override public Vec3d view(Vec3d at) {
        Vec3d d = at.subtract(cam);
        double l = d.length();
        return l < 1e-6 ? new Vec3d(0, 0, 1) : d.multiply(1 / l);
    }
    @Override public Vec3d camRight() { return right; }
    @Override public Vec3d camUp() { return up; }
    @Override public double now() { return (System.currentTimeMillis() % 3_600_000L) / 1000.0; }
    @Override public boolean gui() { return false; }
    @Override public double distance(Vec3d at) { return at.distanceTo(cam); }

    public void tick() { tickParticles(null); }

    /** Draw particles + pulses and flush every batch: solid / alpha layers first, additive glow last. */
    public void end() {
        try { renderPulses(); renderParticles(td); }
        catch (Throwable t) { KrivetkaClient.LOG.error("Cosmetic particles failed", t); particles.clear(); pulses.clear(); }
        for (int pass = 0; pass < 2; pass++) {
            for (Batch b : batches.values()) {
                if (b.n == 0 || b.add != (pass == 1)) continue;
                VertexConsumer vc = b.tex.startsWith("cape:")
                        ? FxDraw.begin(Identifier.of(KrivetkaClient.MOD_ID, "textures/cape/" + b.tex.substring(5) + ".png"), b.add)
                        : FxDraw.begin(b.tex, b.add, false);
                float[] d = b.data;
                for (int i = 0; i < b.n; i += 6) FxDraw.vertex(vc, d[i], d[i + 1], d[i + 2], d[i + 3], d[i + 4], Float.floatToRawIntBits(d[i + 5]));
                FxDraw.countQuads(b.n / 24);
                FxDraw.end();
            }
        }
    }
}
